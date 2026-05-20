package com.health.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.health.model.HealthEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * Redis Cache Service with optimized key strategy for high-volume health data
 * 
 * Key Strategy:
 * 1. Individual Events: health:event:{userId}:{eventId} - Fast lookup by user and event
 * 2. User Latest: health:user:{userId}:latest - Quick access to most recent user event
 * 3. Recent Events: health:events:recent - Sorted set of recent events (last 1000)
 * 4. User Event Index: health:user:{userId}:events - Set of all event IDs for a user
 */
@Service
public class CacheService {
    
    private static final Logger log = LoggerFactory.getLogger(CacheService.class);
    
    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;
    
    @Value("${app.cache.ttl-seconds}")
    private long ttlSeconds;
    
    private static final String EVENT_KEY_PREFIX = "health:event:";
    private static final String USER_LATEST_PREFIX = "health:user:";
    private static final String RECENT_EVENTS_KEY = "health:events:recent";
    private static final String USER_EVENTS_PREFIX = "health:user:";
    private static final int MAX_RECENT_EVENTS = 1000;
    
    public CacheService(RedisTemplate<String, Object> redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    /**
     * Cache a health event with multiple access patterns
     */
    public void cacheEvent(HealthEvent event) {
        try {
            String eventKey = buildEventKey(event.getUserId(), event.getEventId());
            String userLatestKey = buildUserLatestKey(event.getUserId());
            String userEventsKey = buildUserEventsKey(event.getUserId());
            
            // 1. Store individual event with TTL
            redisTemplate.opsForValue().set(eventKey, event, Duration.ofSeconds(ttlSeconds));
            
            // 2. Update user's latest event (hot data - frequently accessed)
            redisTemplate.opsForValue().set(userLatestKey, event, Duration.ofSeconds(ttlSeconds));
            
            // 3. Add to user's event index
            redisTemplate.opsForSet().add(userEventsKey, event.getEventId());
            redisTemplate.expire(userEventsKey, ttlSeconds, TimeUnit.SECONDS);
            
            // 4. Add to recent events sorted set (sorted by timestamp)
            java.time.LocalDateTime ts = event.timestampAsLocalDateTime();
            double score = (ts != null)
                    ? ts.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                    : System.currentTimeMillis();
            redisTemplate.opsForZSet().add(RECENT_EVENTS_KEY, eventKey, score);
            
            // 5. Trim recent events to keep only last MAX_RECENT_EVENTS
            redisTemplate.opsForZSet().removeRange(RECENT_EVENTS_KEY, 0, 
                    -(MAX_RECENT_EVENTS + 1));
            
            log.info("Cached event: userId={}, eventId={}", event.getUserId(), event.getEventId());
        } catch (Exception e) {
            log.error("Failed to cache event", e);
        }
    }
    
    /**
     * Get an event from cache
     */
    public Optional<HealthEvent> getEvent(String userId, String eventId) {
        try {
            String key = buildEventKey(userId, eventId);
            Object value = redisTemplate.opsForValue().get(key);
            if (value != null) {
                return Optional.of(objectMapper.convertValue(value, HealthEvent.class));
            }
        } catch (Exception e) {
            log.error("Failed to get event from cache", e);
        }
        return Optional.empty();
    }
    
    /**
     * Get latest event for a user (hot data)
     */
    public Optional<HealthEvent> getUserLatestEvent(String userId) {
        try {
            String key = buildUserLatestKey(userId);
            Object value = redisTemplate.opsForValue().get(key);
            if (value != null) {
                return Optional.of(objectMapper.convertValue(value, HealthEvent.class));
            }
        } catch (Exception e) {
            log.error("Failed to get user latest event from cache", e);
        }
        return Optional.empty();
    }
    
    /**
     * Get recent events (sorted by timestamp)
     */
    public List<HealthEvent> getRecentEvents(int limit) {
        try {
            Set<Object> eventKeys = redisTemplate.opsForZSet()
                    .reverseRange(RECENT_EVENTS_KEY, 0, limit - 1);
            
            if (eventKeys != null && !eventKeys.isEmpty()) {
                List<Object> events = redisTemplate.opsForValue().multiGet(
                        eventKeys.stream().map(Object::toString).collect(Collectors.toList())
                );
                
                if (events != null) {
                    return events.stream()
                            .filter(Objects::nonNull)
                            .map(event -> objectMapper.convertValue(event, HealthEvent.class))
                            .collect(Collectors.toList());
                }
            }
        } catch (Exception e) {
            log.error("Failed to get recent events from cache", e);
        }
        return Collections.emptyList();
    }
    
    /**
     * Get all events for a user
     */
    public List<HealthEvent> getUserEvents(String userId) {
        try {
            String userEventsKey = buildUserEventsKey(userId);
            Set<Object> eventIds = redisTemplate.opsForSet().members(userEventsKey);
            
            if (eventIds != null && !eventIds.isEmpty()) {
                List<String> keys = eventIds.stream()
                        .map(id -> buildEventKey(userId, id.toString()))
                        .collect(Collectors.toList());
                
                List<Object> events = redisTemplate.opsForValue().multiGet(keys);
                if (events != null) {
                    return events.stream()
                            .filter(Objects::nonNull)
                            .map(event -> objectMapper.convertValue(event, HealthEvent.class))
                            .collect(Collectors.toList());
                }
            }
        } catch (Exception e) {
            log.error("Failed to get user events from cache", e);
        }
        return Collections.emptyList();
    }
    
    // Key building methods
    private String buildEventKey(String userId, String eventId) {
        return EVENT_KEY_PREFIX + userId + ":" + eventId;
    }
    
    private String buildUserLatestKey(String userId) {
        return USER_LATEST_PREFIX + userId + ":latest";
    }
    
    private String buildUserEventsKey(String userId) {
        return USER_EVENTS_PREFIX + userId + ":events";
    }
}

