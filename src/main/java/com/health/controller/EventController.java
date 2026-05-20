package com.health.controller;

import com.health.model.EventRequest;
import com.health.model.HealthEvent;
import com.health.service.EventProducerService;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * REST API for creating and publishing health events
 */
@RestController
@RequestMapping("/api/events")
@CrossOrigin(origins = "*")
public class EventController {
    
    private static final Logger log = LoggerFactory.getLogger(EventController.class);

    private final EventProducerService producerService;
    
    public EventController(EventProducerService producerService) {
        this.producerService = producerService;
    }

    /**
     * Create and publish a new health event
     */
    @PostMapping
    public ResponseEntity<Map<String, Object>> createEvent(@Valid @RequestBody EventRequest request) {
        try {
            // Generate event ID (timestamp-based for sorting)
            String eventId = System.currentTimeMillis() + "-" + UUID.randomUUID().toString();
            
            // Build health event
            HealthEvent event = HealthEvent.builder()
                    .userId(request.getUserId())
                    .eventId(eventId)
                    .eventType(request.getEventType())
                    .patientId(request.getPatientId())
                    .prescriptionId(request.getPrescriptionId())
                    .metadata(request.getMetadata())
                    .timestamp(LocalDateTime.now())
                    .data(request.getPrescriptionDetails())
                    .build();
            
            // Publish to Kafka
            producerService.publishEvent(event);
            
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("eventId", eventId);
            response.put("message", "Event published to Kafka successfully");
            response.put("event", event);
            
            log.info("Event created and published: {}", eventId);
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            log.error("Error creating event", e);
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "Error: " + e.getMessage());
            return ResponseEntity.internalServerError().body(response);
        }
    }
    
    /**
     * Health check endpoint
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        Map<String, String> response = new HashMap<>();
        response.put("status", "UP");
        response.put("timestamp", LocalDateTime.now().toString());
        return ResponseEntity.ok(response);
    }
}

