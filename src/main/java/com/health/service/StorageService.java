package com.health.service;

import com.health.model.HealthEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;
import software.amazon.awssdk.enhanced.dynamodb.model.PageIterable;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryConditional;
import software.amazon.awssdk.enhanced.dynamodb.model.QueryEnhancedRequest;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * DynamoDB Storage Service for persistent health event storage
 * 
 * Data Model:
 * - Partition Key: userId - Ensures efficient querying by user
 * - Sort Key: eventId (timestamp-based) - Allows time-range queries
 * - GSI potential: eventType + timestamp for analytics
 */
@Service
public class StorageService {
    
    private static final Logger log = LoggerFactory.getLogger(StorageService.class);

    private final DynamoDbTable<HealthEvent> healthEventTable;
    private final CacheService cacheService;
    
    public StorageService(DynamoDbTable<HealthEvent> healthEventTable, CacheService cacheService) {
        this.healthEventTable = healthEventTable;
        this.cacheService = cacheService;
    }

    /**
     * Save event to DynamoDB and update cache
     */
    public void saveEvent(HealthEvent event) {
        try {
            // Save to DynamoDB
            healthEventTable.putItem(event);
            log.info("Saved event to DynamoDB: userId={}, eventId={}", 
                    event.getUserId(), event.getEventId());
            
            // Update cache for fast access
            cacheService.cacheEvent(event);
            
        } catch (Exception e) {
            log.error("Failed to save event to DynamoDB", e);
            throw new RuntimeException("Failed to save event", e);
        }
    }
    
    /**
     * Get event by userId and eventId (tries cache first, then DynamoDB)
     */
    public Optional<HealthEvent> getEvent(String userId, String eventId) {
        // Try cache first
        Optional<HealthEvent> cached = cacheService.getEvent(userId, eventId);
        if (cached.isPresent()) {
            log.debug("Cache hit for event: userId={}, eventId={}", userId, eventId);
            return cached;
        }
        
        // Cache miss - fetch from DynamoDB
        log.debug("Cache miss - fetching from DynamoDB: userId={}, eventId={}", userId, eventId);
        try {
            Key key = Key.builder()
                    .partitionValue(userId)
                    .sortValue(eventId)
                    .build();
            
            HealthEvent event = healthEventTable.getItem(key);
            if (event != null) {
                // Update cache
                cacheService.cacheEvent(event);
                return Optional.of(event);
            }
        } catch (Exception e) {
            log.error("Failed to get event from DynamoDB", e);
        }
        
        return Optional.empty();
    }
    
    /**
     * Get all events for a user
     */
    public List<HealthEvent> getUserEvents(String userId) {
        try {
            QueryConditional queryConditional = QueryConditional
                    .keyEqualTo(Key.builder().partitionValue(userId).build());
            
            QueryEnhancedRequest queryRequest = QueryEnhancedRequest.builder()
                    .queryConditional(queryConditional)
                    .build();
            
            PageIterable<HealthEvent> results = healthEventTable.query(queryRequest);
            
            return results.items().stream().collect(Collectors.toList());
        } catch (Exception e) {
            log.error("Failed to get user events from DynamoDB", e);
            return new ArrayList<>();
        }
    }
    
    /**
     * Get all events (for admin/monitoring - use with caution on large datasets)
     */
    public List<HealthEvent> getAllEvents(int limit) {
        try {
            return healthEventTable.scan().items().stream()
                    .limit(limit)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("Failed to scan events from DynamoDB", e);
            return new ArrayList<>();
        }
    }
}

