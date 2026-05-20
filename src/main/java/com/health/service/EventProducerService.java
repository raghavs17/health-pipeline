package com.health.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.health.model.HealthEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

/**
 * Kafka Producer Service for publishing health events
 */
@Service
public class EventProducerService {
    
    private static final Logger log = LoggerFactory.getLogger(EventProducerService.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    
    @Value("${app.kafka.topic}")
    private String topicName;
    
    public EventProducerService(KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    /**
     * Publish event to Kafka
     * Uses userId as key for partition assignment - ensures events for same user go to same partition
     */
    public CompletableFuture<SendResult<String, String>> publishEvent(HealthEvent event) {
        try {
            String eventJson = objectMapper.writeValueAsString(event);
            
            // Use userId as key for partition assignment
            CompletableFuture<SendResult<String, String>> future = 
                    kafkaTemplate.send(topicName, event.getUserId(), eventJson);
            
            future.whenComplete((result, ex) -> {
                if (ex == null) {
                    log.info("Published event to Kafka: userId={}, eventId={}, partition={}", 
                            event.getUserId(), event.getEventId(), 
                            result.getRecordMetadata().partition());
                } else {
                    log.error("Failed to publish event to Kafka: userId={}, eventId={}", 
                            event.getUserId(), event.getEventId(), ex);
                }
            });
            
            return future;
        } catch (Exception e) {
            log.error("Error publishing event", e);
            return CompletableFuture.failedFuture(e);
        }
    }
}

