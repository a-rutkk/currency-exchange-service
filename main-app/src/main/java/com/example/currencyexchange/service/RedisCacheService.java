package com.example.currencyexchange.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Service for Redis cache operations.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RedisCacheService {

    private static final String RATE_KEY_PREFIX = "rate:";
    
    private final RedisTemplate<String, BigDecimal> redisTemplate;

    public void saveRate(String from, String to, BigDecimal rate) {
        String key = buildKey(from, to);
        redisTemplate.opsForValue().set(key, rate);
        log.debug("Saved rate to Redis: {} = {}", key, rate);
    }

    public Optional<BigDecimal> getRate(String from, String to) {
        String key = buildKey(from, to);
        BigDecimal rate = redisTemplate.opsForValue().get(key);
        log.debug("Retrieved rate from Redis: {} = {}", key, rate);
        return Optional.ofNullable(rate);
    }

    public void deleteRate(String from, String to) {
        String key = buildKey(from, to);
        redisTemplate.delete(key);
        log.debug("Deleted rate from Redis: {}", key);
    }

    private String buildKey(String from, String to) {
        return RATE_KEY_PREFIX + from + ":" + to;
    }
}
