package com.health.config;

import com.health.model.HealthEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;
import software.amazon.awssdk.http.apache.ApacheHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;

import java.net.URI;
import java.time.Duration;

@Configuration
public class DynamoDBConfig {

    @Value("${aws.dynamodb.endpoint}")
    private String endpoint;

    @Value("${aws.dynamodb.region}")
    private String region;

    @Value("${aws.dynamodb.access-key}")
    private String accessKey;

    @Value("${aws.dynamodb.secret-key}")
    private String secretKey;

    @Bean
    public DynamoDbClient dynamoDbClient() {
        return DynamoDbClient.builder()
                .endpointOverride(URI.create(endpoint))
                .region(Region.of(region))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(accessKey, secretKey)))
                .httpClientBuilder(ApacheHttpClient.builder()
                        .connectionTimeout(Duration.ofSeconds(3))
                        .socketTimeout(Duration.ofSeconds(5)))
                .build();
    }

    @Bean
    public DynamoDbEnhancedClient dynamoDbEnhancedClient(DynamoDbClient dynamoDbClient) {
        return DynamoDbEnhancedClient.builder()
                .dynamoDbClient(dynamoDbClient)
                .build();
    }

    @Bean
    public DynamoDbTable<HealthEvent> healthEventTable(DynamoDbEnhancedClient enhancedClient,
                                                       DynamoDbClient dynamoDbClient) {
        DynamoDbTable<HealthEvent> table = enhancedClient.table("HealthEvents",
                TableSchema.fromBean(HealthEvent.class));

        try {
            // Check if table exists
            dynamoDbClient.describeTable(
                    DescribeTableRequest.builder().tableName("HealthEvents").build());
        } catch (ResourceNotFoundException e) {
            // Create it
            try {
                table.createTable(builder -> builder
                        .provisionedThroughput(b -> b
                                .readCapacityUnits(10L)
                                .writeCapacityUnits(10L)
                                .build()));
                Thread.sleep(1000);
            } catch (Exception ex) {
                // log but don't fail startup
                System.err.println("Warning: could not create DynamoDB table: " + ex.getMessage());
            }
        } catch (Exception e) {
            System.err.println("Warning: DynamoDB not reachable at startup: " + e.getMessage());
        }

        return table;
    }
}

