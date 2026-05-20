package com.health;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.annotation.EnableKafka;

@SpringBootApplication
@EnableKafka
public class HealthDataProcessorApplication {

    public static void main(String[] args) {
        SpringApplication.run(HealthDataProcessorApplication.class, args);
        System.out.println("\n" +
                "===========================================\n" +
                "Health Data Processor Application Started!\n" +
                "===========================================\n" +
                "Event Creation UI: http://localhost:9090/\n" +
                "Data Viewer UI: http://localhost:9090/viewer.html\n" +
                "API Documentation: http://localhost:9090/api/events/health\n" +
                "===========================================\n");
    }

    @Bean
    public ObjectMapper objectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        return mapper;
    }
}

