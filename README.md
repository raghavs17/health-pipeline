# 🏥 Health Data Processor

A high-throughput health data processing application designed to handle billions of events per day. This system uses Kafka for event streaming, Redis for caching, and DynamoDB for persistent storage.

## 🎯 Features

- **Event Streaming**: Kafka-based event processing with 10 concurrent consumers
- **High-Performance Caching**: Redis with optimized key strategy for hot data
- **Persistent Storage**: DynamoDB with efficient partition key design
- **Real-time Processing**: Events are processed and stored as soon as they arrive
- **Web UI**: Two intuitive web interfaces for event creation and data viewing
- **Scalable Architecture**: Designed to handle billions of events per day

## 🏗️ Architecture

```
┌─────────────┐     ┌─────────────┐     ┌─────────────┐
│   Web UI    │────▶│   Backend   │────▶│    Kafka    │
│  (Create)   │     │   Service   │     │  (Stream)   │
└─────────────┘     └─────────────┘     └─────────────┘
                                              │
                                              ▼
                    ┌─────────────────────────────────┐
                    │    Kafka Consumer Service      │
                    │   (10 concurrent consumers)     │
                    └─────────────────────────────────┘
                              │           │
                              ▼           ▼
                    ┌──────────────┐  ┌──────────────┐
                    │    Redis     │  │  DynamoDB    │
                    │   (Cache)    │  │  (Storage)   │
                    └──────────────┘  └──────────────┘
                              │           │
                              └─────┬─────┘
                                    ▼
                            ┌────────────────┐
                            │    Web UI      │
                            │   (Viewer)     │
                            └────────────────┘
```

## 🔑 Key Strategy

### DynamoDB Schema
- **Partition Key**: `userId` - Ensures all events for a user are co-located
- **Sort Key**: `eventId` (timestamp-based) - Enables time-range queries
- **Benefits**: Efficient querying, natural sharding by user

### Redis Key Patterns
1. **Individual Events**: `health:event:{userId}:{eventId}` - Fast lookup
2. **User Latest**: `health:user:{userId}:latest` - Quick access to most recent event
3. **Recent Events**: `health:events:recent` - Sorted set of last 1000 events
4. **User Event Index**: `health:user:{userId}:events` - Set of all event IDs for a user

### Kafka Partitioning
- **Key**: `userId` - Ensures events for the same user go to the same partition
- **Partitions**: 10 partitions for parallel processing
- **Consumers**: 10 concurrent consumers for high throughput

## 📋 Prerequisites

- Java 17 or higher
- Maven 3.6+
- Docker and Docker Compose

## 🚀 Quick Start

### 1. Start Infrastructure Services

```bash
# Start Kafka, Zookeeper, Redis, and DynamoDB Local
docker-compose up -d

# Verify all services are running
docker-compose ps
```

### 2. Build and Run the Application

```bash
# Build the application
mvn clean package

# Run the application
mvn spring-boot:run
```

Or use the startup script:

```bash
./start.sh
```

### 3. Access the Application

- **Event Creator UI**: http://localhost:8080/
- **Data Viewer UI**: http://localhost:8080/viewer.html
- **API Health Check**: http://localhost:8080/api/events/health

## 📊 API Endpoints

### Event Creation

```bash
POST /api/events
Content-Type: application/json

{
  "userId": "user-12345",
  "patientId": "patient-67890",
  "eventType": "PRESCRIPTION_UPDATED",
  "prescriptionId": "rx-abc123",
  "prescriptionDetails": "Amoxicillin 500mg, 3x daily",
  "metadata": {
    "doctor": "Dr. Smith",
    "department": "Cardiology"
  }
}
```

### Data Retrieval

```bash
# Get all events (limited)
GET /api/data/events?limit=100

# Get recent events from cache
GET /api/data/events/recent?limit=50

# Get events for specific user
GET /api/data/events/user/{userId}

# Get specific event
GET /api/data/events/{userId}/{eventId}

# Get statistics
GET /api/data/stats
```

## 🎨 Event Types

- `USER_CREATED` - New user registration
- `USER_UPDATED` - User information update
- `PRESCRIPTION_CREATED` - New prescription issued
- `PRESCRIPTION_UPDATED` - Prescription modification
- `METADATA_UPDATED` - Metadata or configuration update

## 🔧 Configuration

Configuration is in `src/main/resources/application.yml`:

```yaml
# Kafka settings
spring.kafka.consumer.concurrency: 10  # Number of concurrent consumers
app.kafka.topic: health-events         # Topic name

# Redis settings
app.cache.ttl-seconds: 3600            # Cache TTL (1 hour)

# DynamoDB settings
aws.dynamodb.endpoint: http://localhost:8000  # Local DynamoDB
```

## 📈 Performance Optimization

### For High Throughput

1. **Increase Kafka Consumers**:
   - Adjust `concurrency` in `application.yml`
   - Add more partitions to Kafka topic

2. **Optimize Redis**:
   - Increase connection pool size
   - Adjust TTL based on access patterns

3. **DynamoDB Tuning**:
   - Increase provisioned throughput
   - Consider on-demand billing for variable workloads

### Monitoring

```bash
# Check processed events count
curl http://localhost:8080/api/data/stats

# View Kafka consumer lag
docker exec kafka kafka-consumer-groups --bootstrap-server localhost:9092 \
  --group health-data-consumer-group --describe
```

## 🧪 Testing

### Create Sample Events

Use the web UI at http://localhost:8080/ or run:

```bash
# Create a test event
curl -X POST http://localhost:8080/api/events \
  -H "Content-Type: application/json" \
  -d '{
    "userId": "test-user-001",
    "patientId": "test-patient-001",
    "eventType": "PRESCRIPTION_CREATED",
    "prescriptionId": "rx-test-001",
    "prescriptionDetails": "Test prescription",
    "metadata": {"test": true}
  }'
```

### Load Testing

```bash
# Generate multiple events
for i in {1..100}; do
  curl -X POST http://localhost:8080/api/events \
    -H "Content-Type: application/json" \
    -d "{\"userId\":\"user-$i\",\"patientId\":\"patient-$i\",\"eventType\":\"PRESCRIPTION_UPDATED\"}" &
done
```

## 🐳 Docker Services

### Service Ports
- Kafka: `9092`
- Zookeeper: `2181`
- Redis: `6379`
- DynamoDB Local: `8000`
- Application: `8080`

### Useful Commands

```bash
# Stop all services
docker-compose down

# View logs
docker-compose logs -f

# Reset all data
docker-compose down -v
docker-compose up -d
```

## 🔍 Troubleshooting

### Kafka Connection Issues
```bash
# Check Kafka is running
docker logs kafka

# Verify topic exists
docker exec kafka kafka-topics --bootstrap-server localhost:9092 --list
```

### Redis Connection Issues
```bash
# Test Redis connection
docker exec redis redis-cli ping

# View cached keys
docker exec redis redis-cli KEYS "health:*"
```

### DynamoDB Issues
```bash
# List tables
aws dynamodb list-tables --endpoint-url http://localhost:8000

# Scan table
aws dynamodb scan --table-name HealthEvents --endpoint-url http://localhost:8000
```

## 📝 Data Model

### HealthEvent
```json
{
  "userId": "user-12345",
  "eventId": "1716192000000-abc-123",
  "eventType": "PRESCRIPTION_UPDATED",
  "patientId": "patient-67890",
  "prescriptionId": "rx-abc123",
  "timestamp": "2026-05-20T10:30:00",
  "data": "Prescription details",
  "metadata": {
    "doctor": "Dr. Smith",
    "department": "Cardiology"
  }
}
```

## 🎯 Design Decisions

### Why Kafka?
- High throughput (millions of messages/sec)
- Fault tolerance and durability
- Natural fit for event streaming

### Why Redis?
- Sub-millisecond latency for hot data
- Sorted sets for time-based queries
- Flexible data structures

### Why DynamoDB?
- Automatic scaling
- Consistent performance at any scale
- Flexible schema for evolving data models

### Partition Key Strategy
Using `userId` as partition key because:
1. **Even distribution**: Users are evenly distributed
2. **Query patterns**: Most queries are user-specific
3. **Hot partition avoidance**: No single user generates excessive load

## 📚 Additional Resources

- [Spring Kafka Documentation](https://spring.io/projects/spring-kafka)
- [Redis Best Practices](https://redis.io/topics/optimization)
- [DynamoDB Best Practices](https://docs.aws.amazon.com/amazondynamodb/latest/developerguide/best-practices.html)

## 🤝 Contributing

This is a demonstration project. For production use, consider:
- Adding authentication/authorization
- Implementing dead-letter queues
- Adding comprehensive monitoring (Prometheus, Grafana)
- Setting up alerting
- Implementing data retention policies

## 📄 License

MIT License - feel free to use for learning and demonstration purposes.

