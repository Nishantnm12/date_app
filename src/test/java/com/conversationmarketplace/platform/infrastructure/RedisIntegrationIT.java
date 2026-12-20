package com.conversationmarketplace.platform.infrastructure;

import com.conversationmarketplace.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.stream.IntStream;
import static org.assertj.core.api.Assertions.*;
import static org.awaitility.Awaitility.await;

@SpringBootTest
class RedisIntegrationIT extends IntegrationTestSupport {
    @Autowired StringRedisTemplate redis;

    @Test void ephemeralPresenceExpiresWithoutPersistedOnlineTruth() {
        String key = "foundation:ttl:" + UUID.randomUUID();
        redis.opsForValue().set(key, "online", Duration.ofMillis(250));
        assertThat(redis.opsForValue().get(key)).isEqualTo("online");
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(redis.hasKey(key)).isFalse());
    }
    @Test void competingCoordinationAttemptsHaveOneWinner() throws Exception {
        String key = "foundation:coordination:" + UUID.randomUUID();
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
            var futures = IntStream.range(0, 8).mapToObj(i -> pool.submit(() -> {
                start.await(); return redis.opsForValue().setIfAbsent(key, "candidate-" + i, Duration.ofSeconds(10));
            })).toList();
            start.countDown();
            int winners = 0;
            for (var future : futures) if (Boolean.TRUE.equals(future.get(5, TimeUnit.SECONDS))) winners++;
            assertThat(winners).isEqualTo(1);
        } finally { redis.delete(key); }
    }
}
