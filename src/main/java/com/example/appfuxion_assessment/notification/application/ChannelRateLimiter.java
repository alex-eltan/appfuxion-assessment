package com.example.appfuxion_assessment.notification.application;

import com.example.appfuxion_assessment.campaign.domain.Channel;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.Refill;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Component
@Slf4j
public class ChannelRateLimiter {

    @Value("${notification.provider.rate-limit.email:100}")
    private int emailLimit;

    @Value("${notification.provider.rate-limit.sms:100}")
    private int smsLimit;

    @Value("${notification.provider.rate-limit.push:100}")
    private int pushLimit;

    private final ConcurrentMap<Channel, Bucket> buckets = new ConcurrentHashMap<>();

    public void acquire(Channel channel) throws InterruptedException {
        getBucket(channel).asBlocking().consume(1);

        log.info("rate token consumed channel={} remaining={}", channel, availableTokens(channel));
    }

    public boolean tryAcquire(Channel channel) throws InterruptedException {
        boolean acquired = getBucket(channel).tryConsume(1);

        if (!acquired) {
            log.info("rate limit reached channel={} - request throttled", channel);
        }

        return acquired;
    }

    public long availableTokens(Channel channel) {
        return getBucket(channel).getAvailableTokens();
    }

    private Bucket getBucket(Channel channel) {
        return buckets.computeIfAbsent(channel, c -> {
            int limit = limitFor(c);

            Bandwidth bandwidth = Bandwidth.classic(limit, Refill.greedy(limit, Duration.ofMinutes(1)));

            log.info("created rate limiter bucket channel={} limit={}/min", c, limit);

            return Bucket.builder().addLimit(bandwidth).build();
        });
    }

    private int limitFor(Channel channel) {
        return switch (channel) {
            case EMAIL -> emailLimit;
            case SMS -> smsLimit;
            case PUSH -> pushLimit;
        };
    }

}
