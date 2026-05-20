package com.health.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.health.model.HealthEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Service;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Kafka Consumer Service
 *
 * Optimized for high throughput:
 * - 10 concurrent consumers (configured in KafkaConfig)
 * - Manual acknowledgment for better control
 * - Batch processing support
 * - Idempotent processing (events with same userId+eventId are handled safely)
 */
@Service
public class EventConsumerService {

    private static final Logger log = LoggerFactory.getLogger(EventConsumerService.class);

    private final StorageService storageService;
    private final ObjectMapper objectMapper;

    private final AtomicLong processedCount = new AtomicLong(0);

    public EventConsumerService(StorageService storageService, ObjectMapper objectMapper) {
        this.storageService = storageService;
        this.objectMapper = objectMapper;
    }

    /**
     * Consume health events from Kafka
     * Process and store in Redis + DynamoDB
     */
    @KafkaListener(
            topics = "${app.kafka.topic}",
            groupId = "${spring.kafka.consumer.group-id}",
            concurrency = "10"
    )
    public void consumeEvent(
            @Payload String eventJson,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset,
            Acknowledgment acknowledgment
    ) {
        try {
            // Deserialize event
            HealthEvent event = objectMapper.readValue(eventJson, HealthEvent.class);

            log.debug("Consuming event: userId={}, eventId={}, partition={}, offset={}",
                    event.getUserId(), event.getEventId(), partition, offset);

            // Process event: Store in DynamoDB and cache in Redis
            storageService.saveEvent(event);

            // Manual acknowledgment after successful processing
            acknowledgment.acknowledge();

            long count = processedCount.incrementAndGet();
            if (count % 1000 == 0) {
                log.info("Processed {} events so far", count);
            }

        } catch (Exception e) {
            log.error("Error processing event from partition={}, offset={}", partition, offset, e);
            // In production, consider dead-letter queue (DLQ) for failed messages
            acknowledgment.acknowledge(); // Acknowledge to move forward
        }
    }

    public long getProcessedCount() {
        return processedCount.get();
    }
}

