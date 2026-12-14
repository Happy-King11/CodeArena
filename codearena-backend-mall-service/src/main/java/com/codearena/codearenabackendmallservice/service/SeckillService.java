package com.codearena.codearenabackendmallservice.service;

import com.codearena.codearenabackendcommon.common.*;
import com.codearena.codearenabackendcommon.exception.*;
import com.codearena.codearenabackendmodel.model.entity.*;
import com.codearena.codearenabackendmodel.model.vo.*;
import com.codearena.codearenabackendserviceclient.service.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.redis.core.StringRedisTemplate;
import javax.annotation.Resource;
import java.time.*;
import java.util.*;
import lombok.extern.slf4j.Slf4j;
import static com.codearena.codearenabackendcommon.exception.ThrowUtils.throwIf;
import static com.codearena.codearenabackendcommon.common.ErrorCode.*;
import com.codearena.codearenabackendmallservice.manager.RedisFunctionManager;
import com.codearena.codearenabackendserviceclient.manager.CacheManager;
import com.codearena.codearenabackendmodel.model.dto.mall.SeckillAddRequest;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.data.redis.connection.stream.*;
import org.springframework.data.redis.core.StreamOperations;
import org.springframework.data.domain.Range;
import org.redisson.api.RedissonClient;
import org.redisson.api.RLock;

@Service
@Slf4j
public class SeckillService {

    private static final String GROUP = "codearena-orders";
    private final String consumer = UUID.randomUUID().toString();

    @Resource
    private JdbcTemplate db;

    @Resource
    private StringRedisTemplate redis;

    @Resource
    private RedisFunctionManager functions;

    @Resource
    private PointService pointService;

    @Resource
    private TransactionTemplate tx;

    @Resource
    private CacheManager cache;
    @org.springframework.context.annotation.Lazy
    @Resource
    private RedissonClient redisson;

    @Transactional(rollbackFor = Exception.class)
    public long create(SeckillAddRequest request) {
        throwIf(request.getPrice() <= 0 || request.getStock() <= 0 || request.getEndAt() <= request.getStartAt()
                || request.getEndAt() <= System.currentTimeMillis(), PARAMS_ERROR);
        throwIf(db.update("UPDATE mall_product SET stock=stock-? WHERE id=? AND stock>=? AND onSale=1",
                request.getStock(), request.getProductId(), request.getStock()) != 1, OPERATION_ERROR);
        long id = IdWorker.getId();
        db.update("INSERT INTO mall_seckill(id,productId,price,stock,total,startAt,endAt) VALUES(?,?,?,?,?,?,?)",
                id, request.getProductId(), request.getPrice(), request.getStock(), request.getStock(),
                request.getStartAt(), request.getEndAt());
        cache.invalidate("codearena:product:" + request.getProductId());
        return id;
    }

    public List<Map<String, Object>> activities() {
        return db.queryForList("SELECT * FROM mall_seckill WHERE state<>'ENDED' ORDER BY startAt");
    }

    private String prefix(long activity) {
        return "codearena:seckill:{" + activity + "}:";
    }

    /** 预热与重建仅在没有在途消息时允许。已成交的资格始终从数据库恢复。 */
    public boolean warm(long id) {
        throwIf(!functions.available(), OPERATION_ERROR, "秒杀函数未部署");
        String key = prefix(id);
        RLock lock = redisson.getLock(key + "worker");
        throwIf(!lock.tryLock(), OPERATION_ERROR, "活动处理中，请重试");
        try {
            Map<String, Object> row = db.queryForMap("SELECT * FROM mall_seckill WHERE id=?", id);
            throwIf(!Set.of("NEW", "PAUSED").contains(row.get("state")), OPERATION_ERROR);
            throwIf(Boolean.TRUE.equals(redis.hasKey(key + "stream")) && redis.opsForStream().size(key + "stream") > 0,
                    OPERATION_ERROR, "请先处理未完成消息");
            redis.delete(List.of(key + "users", key + "orders", key + "stream", key + "config"));
            redis.opsForStream().createGroup(key + "stream", ReadOffset.from("0-0"), GROUP);
            redis.opsForValue().set(key + "stock", row.get("stock").toString());
            db.query("SELECT id,userId FROM mall_seckill_order WHERE activityId=? AND status='SUCCESS'",
                    (org.springframework.jdbc.core.RowCallbackHandler) rs -> {
                        redis.opsForHash().put(key + "users", rs.getString(2), rs.getString(1));
                        redis.opsForHash().put(key + "orders", rs.getString(1), "SUCCESS:" + rs.getString(2));
                    }, id);
            Map<String, String> config = new HashMap<>();
            for (String attr : List.of("startAt", "endAt", "price", "productId")) {
                config.put(attr, row.get(attr).toString());
            }
            config.put("state", "ACTIVE");
            db.update("UPDATE mall_seckill SET state='ACTIVE' WHERE id=?", id);
            redis.opsForHash().putAll(key + "config", config);
            return true;
        } finally {
            lock.unlock();
        }
    }

    public String reserve(long activity, long uid, Long addressId) {
        throwIf(activity <= 0, PARAMS_ERROR);
        long id = IdWorker.getId();
        String key = prefix(activity);
        String result = functions.reserve(key, uid, id, addressId);
        throwIf(!result.matches("[0-9]+"), OPERATION_ERROR, result);
        return result;
    }

    public Map<String, Object> result(long activity, long id, long uid) {
        List<Map<String, Object>> rows = db.queryForList("SELECT id,status,reason,orderId FROM mall_seckill_order " +
                "WHERE id=? AND activityId=? AND userId=?", id, activity, uid);
        if (!rows.isEmpty()) {
            return rows.get(0);
        }
        Object state = redis.opsForHash().get(prefix(activity) + "orders", String.valueOf(id));
        throwIf(!("QUEUED:" + uid).equals(state), NOT_FOUND_ERROR);
        return Map.of("id", id, "status", "QUEUED");
    }

    /** 同一活动串行结算。锁定账户、活动后再次检查预约，重投只重放结算结果。 */
    private String settle(long activity, long uid, long id, String addressId) {
        long balance = pointService.lockAccount(uid);
        Map<String, Object> row = db.queryForMap("SELECT * FROM mall_seckill WHERE id=? FOR UPDATE", activity);
        List<String> done = db.queryForList("SELECT status FROM mall_seckill_order WHERE id=?", String.class, id);
        if (!done.isEmpty()) {
            return done.get(0);
        }
        int price = (int) row.get("price");
        long productId = (long) row.get("productId");
        Map<String, Object> product = db.queryForMap("SELECT * FROM mall_product WHERE id=?", productId);
        String address = null;
        String reason = null;
        if ((int) product.get("physical") == 1) {
            List<String> addresses = db.queryForList("SELECT CONCAT_WS(' ',contact,phone,address) FROM mall_address " +
                    "WHERE id=? AND userId=?", String.class, addressId, uid);
            if (addresses.isEmpty()) {
                reason = "收货地址无效";
            } else {
                address = addresses.get(0);
            }
        }
        if (balance < price) {
            reason = "积分不足";
        } else if ((int) row.get("stock") <= 0 || (int) product.get("onSale") == 0 || !"ACTIVE".equals(row.get("state"))) {
            reason = "库存不足或活动暂停";
        } else if (db.queryForObject("SELECT COUNT(*) FROM mall_order WHERE userId=? AND activityId=?",
                Integer.class, uid, activity) > 0) {
            reason = "重复兑换";
        }
        if (reason != null) {
            db.update("INSERT INTO mall_seckill_order(id,userId,activityId,status,reason) VALUES(?,?,?,'FAILED',?)",
                    id, uid, activity, reason);
            return "FAILED";
        }
        throwIf(db.update("UPDATE mall_seckill SET stock=stock-1 WHERE id=? AND stock>0", activity) != 1, OPERATION_ERROR);
        db.update("INSERT INTO mall_order(id,userId,productId,productName,price,requestId,status,address,activityId) " +
                "VALUES(?,?,?,?,?,?,?,?,?)", id, uid, productId, product.get("name"), price, "sale:" + id,
                address == null ? "COMPLETED" : "READY", address, activity);
        db.update("INSERT INTO mall_order_detail(orderId,productId,productName,price,quantity) VALUES(?,?,?,?,1)",
                id, productId, product.get("name"), price);
        pointService.changePoints(uid, "EXCHANGE", String.valueOf(id), -price);
        db.update("INSERT INTO mall_seckill_order(id,userId,activityId,status,orderId) VALUES(?,?,?,'SUCCESS',?)",
                id, uid, activity, id);
        return "SUCCESS";
    }

    @Scheduled(fixedDelay = 500)
    public void consume() {
        for (long activity : db.queryForList("SELECT id FROM mall_seckill WHERE state='ACTIVE'", Long.class)) {
            String key = prefix(activity);
            RLock lock = redisson.getLock(key + "worker");
            if (!lock.tryLock()) {
                continue;
            }
            try {
                process(activity, key);
            } catch (RuntimeException e) {
                log.error("活动处理失败 {}", activity, e);
            } finally {
                lock.unlock();
            }
        }
    }

    private void process(long activity, String key) {
        StreamOperations<String, String, String> streams = redis.opsForStream();
        String stream = key + "stream";
        if (!Boolean.TRUE.equals(redis.hasKey(stream)) || !Boolean.TRUE.equals(redis.hasKey(key + "stock"))
                || !Boolean.TRUE.equals(redis.hasKey(key + "config"))) {
            pause(activity, key);
            return;
        }
        List<MapRecord<String, String, String>> batch = new ArrayList<>();
        for (PendingMessage pending : streams.pending(stream, GROUP, Range.unbounded(), 100)) {
            if (pending.getElapsedTimeSinceLastDelivery().getSeconds() >= 10) {
                batch.addAll(streams.claim(stream, GROUP, consumer, Duration.ofSeconds(10), pending.getId()));
            }
        }
        batch.addAll(streams.read(Consumer.from(GROUP, consumer), StreamReadOptions.empty().count(100),
                StreamOffset.create(stream, ReadOffset.lastConsumed())));
        for (MapRecord<String, String, String> record : batch) {
            try {
                long uid = Long.parseLong(record.getValue().get("uid"));
                long id = Long.parseLong(record.getValue().get("id"));
                String address = record.getValue().get("address");
                String status = tx.execute(t -> settle(activity, uid, id, address));
                String action = "SUCCESS".equals(status) ? "confirm" : "cancel";
                throwIf(!"OK".equals(functions.call(key, action, uid, id)), OPERATION_ERROR);
                streams.acknowledge(stream, GROUP, record.getId());
                streams.delete(stream, record.getId());

            } catch (RuntimeException e) {
                log.error("预约消息处理失败 {}", record.getId(), e);
                if (redis.opsForHash().increment(key + "retries", record.getId().getValue(), 1) == 5) {
                    streams.add(key + "dead", record.getValue());
                    log.error("消息已复制到异常队列，保留原消息等待恢复 {}", record.getId());
                }
            }
        }
        if (batch.isEmpty() && streams.size(stream) == 0) {
            Map<String, Object> row = db.queryForMap("SELECT stock,endAt,productId FROM mall_seckill WHERE id=?", activity);
            if ((long) row.get("endAt") <= System.currentTimeMillis()) {
                // 先关闭入口再复查，防止最后一条预约与返还库存并发。
                redis.opsForHash().put(key + "config", "state", "CLOSING");
                if (streams.size(stream) > 0) {
                    return;
                }
                tx.executeWithoutResult(t -> {
                    if (db.update("UPDATE mall_seckill SET state='ENDED',stock=0 WHERE id=? AND state='ACTIVE'", activity) == 1) {
                        db.update("UPDATE mall_product SET stock=stock+? WHERE id=?", row.get("stock"), row.get("productId"));
                        cache.invalidate("codearena:product:" + row.get("productId"));
                    }
                });
                redis.opsForHash().put(key + "config", "state", "ENDED");
            } else if (!row.get("stock").toString().equals(redis.opsForValue().get(key + "stock"))
                    && streams.size(stream) == 0) {
                pause(activity, key);
            }
        }
    }

    private void pause(long activity, String key) {
        redis.opsForHash().put(key + "config", "state", "PAUSED");
        db.update("UPDATE mall_seckill SET state='PAUSED' WHERE id=?", activity);
        log.error("秒杀库存或队列异常，暂停活动 {}", activity);
    }
}
