package com.ticketrush.common.ratelimit;

import com.ticketrush.common.exception.RateLimitExceededException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class RateLimitService {

    private final ConcurrentHashMap<String, Deque<Instant>> hits = new ConcurrentHashMap<>();
    private final Clock clock;

    public RateLimitService(Clock clock) {
        this.clock = clock;
    }

    public void require(String key, int limit, Duration window) {
        Instant now = clock.instant();
        Instant cutoff = now.minus(window);
        hits.compute(key, (ignored, timestamps) -> {
            Deque<Instant> bucket = timestamps == null ? new ArrayDeque<>() : timestamps;
            while (!bucket.isEmpty() && bucket.peekFirst().isBefore(cutoff)) {
                bucket.pollFirst();
            }
            if (bucket.size() >= limit) {
                throw new RateLimitExceededException("Too many requests; please try again shortly");
            }
            bucket.addLast(now);
            return bucket;
        });
    }
}
