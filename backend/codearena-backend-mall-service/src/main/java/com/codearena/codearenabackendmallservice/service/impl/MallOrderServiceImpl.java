package com.codearena.codearenabackendmallservice.service.impl;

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
import javax.annotation.Resource;
import java.time.*;
import java.util.*;
import lombok.extern.slf4j.Slf4j;
import static com.codearena.codearenabackendcommon.exception.ThrowUtils.throwIf;
import static com.codearena.codearenabackendcommon.common.ErrorCode.*;
import com.codearena.codearenabackendmallservice.service.*;
import com.codearena.codearenabackendmodel.model.dto.mall.*;
import com.codearena.codearenabackendmallservice.mapper.MallOrderMapper;
import com.codearena.codearenabackendserviceclient.manager.CacheManager;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import org.apache.commons.lang3.StringUtils;

@Service
@Slf4j
public class MallOrderServiceImpl extends ServiceImpl<MallOrderMapper, MallOrder> implements MallOrderService {

    @Resource
    private ProductService productService;

    @Resource
    private PointService pointService;

    @Resource
    private JdbcTemplate db;

    @Resource
    private CacheManager cache;

    @Resource
    private UserFeignClient userFeignClient;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public long exchange(OrderAddRequest request, long uid) {
        throwIf(request.getRequestId() == null || !request.getRequestId().matches("[a-zA-Z0-9_-]{1,64}"), PARAMS_ERROR);
        long balance = pointService.lockAccount(uid);
        MallOrder old = lambdaQuery().eq(MallOrder::getUserId, uid).eq(MallOrder::getRequestId, request.getRequestId()).one();
        if (old != null) {
            throwIf(request.getProductId() != null && !old.getProductId().equals(request.getProductId()), PARAMS_ERROR);
            return old.getId();
        }
        Map<Long, Integer> items = new TreeMap<>();
        boolean cart = Boolean.TRUE.equals(request.getFromCart());
        if (cart) {
            db.query("SELECT productId,quantity FROM mall_cart WHERE userId=? ORDER BY productId FOR UPDATE",
                    (org.springframework.jdbc.core.RowCallbackHandler) rs -> items.put(rs.getLong(1), rs.getInt(2)), uid);
        } else {
            throwIf(request.getProductId() == null, PARAMS_ERROR);
            items.put(request.getProductId(), Optional.ofNullable(request.getQuantity()).orElse(1));
        }
        throwIf(items.isEmpty(), PARAMS_ERROR, "购物车为空");
        MallOrder order = new MallOrder();
        order.setId(IdWorker.getId());
        order.setUserId(uid);
        order.setRequestId(request.getRequestId());
        order.setStatus("PENDING");
        long total = 0;
        boolean physical = false;
        for (Map.Entry<Long, Integer> item : items.entrySet()) {
            long id = item.getKey();
            int quantity = item.getValue();
            throwIf(quantity <= 0 || quantity > 99, PARAMS_ERROR);
            throwIf(db.update("UPDATE mall_product SET stock=stock-? WHERE id=? AND stock>=? AND onSale=1",
                    quantity, id, quantity) != 1, OPERATION_ERROR, "库存不足或商品下架");
            MallProduct product = productService.getById(id);
            physical |= product.getPhysical();
            total += (long) product.getPrice() * quantity;
            throwIf(total > balance || total > Integer.MAX_VALUE, OPERATION_ERROR, "积分不足或订单金额过大");
            if (order.getProductId() == null) {
                order.setProductId(id);
                order.setProductName(product.getName());
            }
            db.update("INSERT INTO mall_order_detail(orderId,productId,productName,price,quantity) VALUES(?,?,?,?,?)",
                    order.getId(), id, product.getName(), product.getPrice(), quantity);
            cache.invalidate("codearena:product:" + id);
        }
        if (physical) {
            List<String> addresses = db.queryForList("SELECT CONCAT_WS(' ',contact,phone,address) FROM mall_address WHERE id=? AND userId=?",
                    String.class, request.getAddressId(), uid);
            throwIf(addresses.isEmpty(), PARAMS_ERROR, "请选择收货地址");
            order.setAddress(addresses.get(0));
        }
        order.setPrice((int) total);
        throwIf(!save(order), OPERATION_ERROR);
        pointService.changePoints(uid, "EXCHANGE", order.getId().toString(), -order.getPrice());
        if (cart) {
            productService.clear(uid);
        }
        return order.getId();
    }

    @Override
    public List<Map<String, Object>> details(long id, long uid) {
        MallOrder order = getById(id);
        throwIf(order == null || order.getUserId() != uid, NO_AUTH_ERROR);
        return items(id);
    }

    @Override
    public Map<String, Object> adminDetail(long id) {
        MallOrder order = getById(id);
        throwIf(order == null, NOT_FOUND_ERROR);
        return Map.of("order", order, "items", items(id));
    }

    private List<Map<String, Object>> items(long id) {
        return db.queryForList("SELECT * FROM mall_order_detail WHERE orderId=? ORDER BY productId", id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean cancel(long id, long uid) {
        pointService.lockAccount(uid);
        throwIf(db.update("UPDATE mall_order SET status='CANCELLED',notified=0 WHERE id=? AND userId=? " +
                "AND status IN ('PENDING','READY') AND activityId IS NULL", id, uid) != 1, OPERATION_ERROR);
        for (Map<String, Object> item : details(id, uid)) {
            throwIf(db.update("UPDATE mall_product SET stock=stock+? WHERE id=?", item.get("quantity"),
                    item.get("productId")) != 1, OPERATION_ERROR);
            cache.invalidate("codearena:product:" + item.get("productId"));
        }
        pointService.changePoints(uid, "REFUND", Long.toString(id), getById(id).getPrice());
        return true;
    }

    @Override
    public boolean process(long id, String tracking) {
        if (StringUtils.isNotBlank(tracking)) {
            return db.update("UPDATE mall_order SET status='SHIPPED',tracking=?,notified=0 WHERE id=? AND status='READY'",
                    tracking, id) == 1;
        }
        return db.update("UPDATE mall_order SET status=IF(address IS NULL,'COMPLETED','READY'),notified=0 " +
                "WHERE id=? AND status='PENDING'", id) == 1;
    }

    @Override
    public boolean complete(long id, long uid) {
        return db.update("UPDATE mall_order SET status='COMPLETED',notified=0 WHERE id=? AND userId=? AND status='SHIPPED'",
                id, uid) == 1;
    }

    @Scheduled(fixedDelay = 5000)
    public void notifyOrders() {
        for (MallOrder order : query().eq("notified", 0).last("LIMIT 50").list()) {
            String key = "order:" + order.getId() + ":" + order.getStatus();
            if (userFeignClient.notifyUser(order.getUserId(), key, "兑换订单 " + order.getId() + " " + order.getStatus())) {
                db.update("UPDATE mall_order SET notified=1 WHERE id=? AND status=?", order.getId(), order.getStatus());
            }
        }
    }
}
