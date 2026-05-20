package com.health.controller;

import com.health.model.HealthEvent;
import com.health.service.CacheService;
import com.health.service.EventConsumerService;
import com.health.service.StorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * REST API for querying and viewing stored health data
 */
@RestController
@RequestMapping("/api/data")
@CrossOrigin(origins = "*")
public class DataViewController {
    
    private static final Logger log = LoggerFactory.getLogger(DataViewController.class);

    private final StorageService storageService;
    private final CacheService cacheService;
    private final EventConsumerService consumerService;
    
    public DataViewController(StorageService storageService, CacheService cacheService, EventConsumerService consumerService) {
        this.storageService = storageService;
        this.cacheService = cacheService;
        this.consumerService = consumerService;
    }

    /**
     * Get all events (limited for performance)
     */
    @GetMapping("/events")
    public ResponseEntity<Map<String, Object>> getAllEvents(
            @RequestParam(defaultValue = "100") int limit) {
        try {
            List<HealthEvent> events = storageService.getAllEvents(limit);
            
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("count", events.size());
            response.put("events", events);
            response.put("limit", limit);
            
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error getting all events", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "Error: " + e.getMessage());
            return ResponseEntity.internalServerError().body(response);
        }
    }
    
    /**
     * Get events for a specific user
     */
    @GetMapping("/events/user/{userId}")
    public ResponseEntity<Map<String, Object>> getUserEvents(@PathVariable String userId) {
        try {
            List<HealthEvent> events = storageService.getUserEvents(userId);
            
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("userId", userId);
            response.put("count", events.size());
            response.put("events", events);
            
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error getting user events", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "Error: " + e.getMessage());
            return ResponseEntity.internalServerError().body(response);
        }
    }
    
    /**
     * Get a specific event
     */
    @GetMapping("/events/{userId}/{eventId}")
    public ResponseEntity<Map<String, Object>> getEvent(
            @PathVariable String userId,
            @PathVariable String eventId) {
        try {
            return storageService.getEvent(userId, eventId)
                    .map(event -> {
                        Map<String, Object> response = new HashMap<>();
                        response.put("success", true);
                        response.put("event", event);
                        return ResponseEntity.ok(response);
                    })
                    .orElseGet(() -> {
                        Map<String, Object> response = new HashMap<>();
                        response.put("success", false);
                        response.put("message", "Event not found");
                        return ResponseEntity.notFound().build();
                    });
        } catch (Exception e) {
            log.error("Error getting event", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "Error: " + e.getMessage());
            return ResponseEntity.internalServerError().body(response);
        }
    }
    
    /**
     * Get recent events from cache (fast access)
     */
    @GetMapping("/events/recent")
    public ResponseEntity<Map<String, Object>> getRecentEvents(
            @RequestParam(defaultValue = "50") int limit) {
        try {
            List<HealthEvent> events = cacheService.getRecentEvents(limit);
            
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("count", events.size());
            response.put("events", events);
            response.put("source", "cache");
            
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error getting recent events from cache", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "Error: " + e.getMessage());
            return ResponseEntity.internalServerError().body(response);
        }
    }
    
    /**
     * Get statistics
     */
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("processedEvents", consumerService.getProcessedCount());
        stats.put("timestamp", java.time.LocalDateTime.now().toString());
        return ResponseEntity.ok(stats);
    }
}

