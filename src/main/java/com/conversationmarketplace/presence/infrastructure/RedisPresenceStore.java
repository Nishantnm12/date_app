package com.conversationmarketplace.presence.infrastructure;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Ephemeral Redis presence store with server-controlled TTL; never authoritative for reservations. */
@Component
public class RedisPresenceStore {
    private static final String KEY_PREFIX = "presence:listener:";

    private final StringRedisTemplate redisTemplate;
    private final Duration presenceTtl;

    public RedisPresenceStore(
            StringRedisTemplate redisTemplate,
            @Value("${marketplace.presence.ttl-seconds:45}") long ttlSeconds) {
        this.redisTemplate = redisTemplate;
        this.presenceTtl = Duration.ofSeconds(Math.max(ttlSeconds, 1));
    }

    public void markOnline(UUID listenerId, long statusVersion, Instant serverNow) {
        String key = key(listenerId);
        redisTemplate.opsForHash().putAll(key, Map.of(
                "statusVersion", Long.toString(statusVersion),
                "lastHeartbeatAt", serverNow.toString()
        ));
        redisTemplate.expire(key, presenceTtl);
    }

    public void markOffline(UUID listenerId) {
        redisTemplate.delete(key(listenerId));
    }

    public boolean isOnline(UUID listenerId) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(key(listenerId)));
    }

    private static String key(UUID listenerId) {
        return KEY_PREFIX + listenerId;
    }
}
