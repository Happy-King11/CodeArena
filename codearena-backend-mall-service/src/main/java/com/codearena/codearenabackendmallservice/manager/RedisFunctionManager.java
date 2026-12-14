package com.codearena.codearenabackendmallservice.manager;

import io.lettuce.core.api.async.RedisAsyncCommands;
import io.lettuce.core.codec.ByteArrayCodec;
import io.lettuce.core.output.ValueOutput;
import io.lettuce.core.protocol.CommandArgs;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import javax.annotation.PostConstruct;
import javax.annotation.Resource;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import static com.codearena.codearenabackendcommon.common.ErrorCode.OPERATION_ERROR;
import static com.codearena.codearenabackendcommon.exception.ThrowUtils.throwIf;

@Component
@Slf4j
public class RedisFunctionManager {
    @Resource
    private StringRedisTemplate redis;

    private volatile boolean ready;

    private enum Command implements io.lettuce.core.protocol.ProtocolKeyword {
        FCALL;

        @Override
        public byte[] getBytes() {
            return name().getBytes(StandardCharsets.US_ASCII);
        }
    }

    @PostConstruct
    @Scheduled(fixedDelay = 30000)
    public void check() {
        try {
            // 无效活动只做只读的前置校验，检查三个 FCALL 的可调用性。
            for (String action : new String[]{"reserve", "confirm", "cancel"}) {
                dispatch("codearena:probe:{0}:", action, 0, 0, null);
            }
            ready = true;
        } catch (RuntimeException e) {
            ready = false;
            log.warn("秒杀入口关闭，请检查 codearena_seckill_v1 函数库 {}", e.getMessage());
        }
    }

    public boolean available() {
        return ready;
    }

    public String call(String prefix, String action, long uid, long id) {
        throwIf(!ready, OPERATION_ERROR, "秒杀暂不可用");
        return dispatch(prefix, action, uid, id, null);
    }

    public String reserve(String prefix, long uid, long id, Long addressId) {
        throwIf(!ready, OPERATION_ERROR, "秒杀暂不可用");
        return dispatch(prefix, "reserve", uid, id, addressId);
    }

    @SuppressWarnings("unchecked")
    private String dispatch(String prefix, String action, long uid, long id, Long addressId) {
        return redis.execute((RedisCallback<String>) connection -> {
            RedisAsyncCommands<byte[], byte[]> commands =
                    (RedisAsyncCommands<byte[], byte[]>) connection.getNativeConnection();
            CommandArgs<byte[], byte[]> args = new CommandArgs<>(ByteArrayCodec.INSTANCE);
            args.add("codearena_seckill_" + action + "_v1").add(5);
            for (String suffix : new String[]{"stock", "users", "config", "orders", "stream"}) {
                args.addKey((prefix + suffix).getBytes(StandardCharsets.UTF_8));
            }
            args.add(Long.toString(uid)).add(Long.toString(id));
            if (addressId != null) {
                args.add(Long.toString(addressId));
            }
            try {
                byte[] response = commands.dispatch(Command.FCALL,
                        new ValueOutput<>(ByteArrayCodec.INSTANCE), args).get(3, TimeUnit.SECONDS);
                return new String(response, StandardCharsets.UTF_8);
            } catch (Exception e) {
                throw new IllegalStateException("FCALL " + action + " failed", e);
            }
        });
    }
}
