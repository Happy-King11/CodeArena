package com.codearena.codearenabackendserviceclient.manager;

import cn.hutool.json.JSONUtil;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RedissonClient;
import org.redisson.api.RLock;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.annotation.Resource;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

@Component
@Slf4j
public class CacheManager {

    @Resource
    private StringRedisTemplate redis;

    @Lazy
    @Resource
    private RedissonClient redissonClient;

    /** 事务提交后刷新派生缓存，不影响已提交的主业务。 */
    public static void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    runQuietly(action);
                }
            });
        } else {
            runQuietly(action);
        }
    }

    private static void runQuietly(Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            log.warn("缓存或通知更新失败", e);
        }
    }

    public void invalidate(String key) {
        afterCommit(() -> redis.delete(key));
    }

    /** 热点逻辑过期，抢锁失败时返回旧值。不存在的对象只缓存 30 秒。 */
    public <T> T get(String key, Class<T> type, Supplier<T> loader) {
        try {
            String data = redis.opsForValue().get(key);
            if ("-".equals(data)) {
                return null;
            }
            T stale = null;
            if (data != null) {
                int split = data.indexOf(':');
                stale = JSONUtil.toBean(data.substring(split + 1), type);
                if (Long.parseLong(data.substring(0, split)) > System.currentTimeMillis()) {
                    return stale;
                }
            }
            RLock lock = redissonClient.getLock(key + ":lock");
            if (!lock.tryLock()) {
                return stale != null ? stale : loader.get();
            }
            try {
                T value = loader.get();
                if (value == null) {
                    redis.opsForValue().set(key, "-", 30, TimeUnit.SECONDS);
                } else {
                    String payload = (System.currentTimeMillis() + 60000) + ":" + JSONUtil.toJsonStr(value);
                    redis.opsForValue().set(key, payload, 300 + ThreadLocalRandom.current().nextInt(60), TimeUnit.SECONDS);
                }
                return value;
            } finally {
                lock.unlock();
            }
        } catch (org.springframework.data.redis.RedisConnectionFailureException | org.redisson.client.RedisException e) {
            log.warn("缓存不可用 {}", key);
            return loader.get();
        }
    }
}
