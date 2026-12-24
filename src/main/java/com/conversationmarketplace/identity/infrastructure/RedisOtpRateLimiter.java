package com.conversationmarketplace.identity.infrastructure;

import com.conversationmarketplace.platform.contracts.ApiProblemException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class RedisOtpRateLimiter {
    private final StringRedisTemplate redisTemplate;
    private final long cooldownSeconds;
    private final long maxPerHour;

    public RedisOtpRateLimiter(
            StringRedisTemplate redisTemplate,
            @Value("${marketplace.security.otp.cooldown-seconds:30}") long cooldownSeconds,
            @Value("${marketplace.security.otp.max-per-hour:5}") long maxPerHour) {
        this.redisTemplate = redisTemplate;
        this.cooldownSeconds = cooldownSeconds;
        this.maxPerHour = maxPerHour;
    }

    public void checkAndRecord(String phoneLookupDigest) {
        String cooldownKey = "otp:cooldown:" + phoneLookupDigest;
        Boolean acquired = redisTemplate.opsForValue()
                .setIfAbsent(cooldownKey, "1", Duration.ofSeconds(cooldownSeconds));
        if (!Boolean.TRUE.equals(acquired)) {
            throw new ApiProblemException(429, "OTP_THROTTLED",
                    "Please wait before requesting another OTP.", cooldownSeconds);
        }
        String hourlyKey = "otp:hourly:" + phoneLookupDigest;
        Long count = redisTemplate.opsForValue().increment(hourlyKey);
        if (count != null && count == 1L) {
            redisTemplate.expire(hourlyKey, Duration.ofHours(1));
        }
        if (count != null && count > maxPerHour) {
            throw new ApiProblemException(429, "OTP_THROTTLED",
                    "Too many OTP requests. Please try again later.", 3600L);
        }
    }
}
