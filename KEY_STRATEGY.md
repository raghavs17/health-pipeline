# KEY STRATEGY DOCUMENTATION

## Overview
This document details the key strategy used across Redis, DynamoDB, and Kafka for optimal performance when handling billions of health events per day.

## 1. DynamoDB Key Strategy

### Primary Key Design
```
Partition Key: userId (String)
Sort Key: eventId (String, timestamp-based)
```

### Rationale

#### Partition Key: userId
- **Even Distribution**: Users are naturally distributed, preventing hot partitions
- **Query Patterns**: Most queries are user-centric (get all events for a user)
- **Scalability**: As user base grows, data naturally spreads across partitions

#### Sort Key: eventId (timestamp-based)
- **Format**: `{timestamp}-{uuid}` (e.g., `1716192000000-abc-123`)
- **Time-based Queries**: Easily query events within time ranges
- **Natural Ordering**: Events are automatically sorted by creation time
- **Uniqueness**: Timestamp + UUID ensures no collisions

### Example Queries

```java
// Get all events for a user
QueryConditional.keyEqualTo(Key.builder().partitionValue(userId).build())

// Get events in time range
QueryConditional.sortBetween(
    Key.builder().partitionValue(userId).sortValue(startEventId).build(),
    Key.builder().partitionValue(userId).sortValue(endEventId).build()
)
```

### Capacity Planning

For billions of events per day:
- **Write Capacity**: Auto-scaling recommended, start with 1000 WCU
- **Read Capacity**: Depends on query patterns, start with 500 RCU
- **Item Size**: ~1KB average per event
- **Storage**: Unlimited, pay per GB

### Access Patterns Supported
1. ✅ Get all events for a user
2. ✅ Get events for a user in time range
3. ✅ Get most recent events for a user
4. ✅ Get specific event by userId + eventId
5. ❌ Get all events by event type (requires GSI)
6. ❌ Get all events by patient (requires GSI)

### Global Secondary Index (GSI) Recommendations

For additional query patterns, consider these GSIs:

```
GSI-1: EventType-Timestamp Index
  Partition Key: eventType
  Sort Key: timestamp
  Use Case: Get all prescription updates in last hour

GSI-2: PatientId-Timestamp Index
  Partition Key: patientId
  Sort Key: timestamp
  Use Case: Get all events for a patient
```

## 2. Redis Key Strategy

### Key Patterns

#### 1. Individual Events
```
Pattern: health:event:{userId}:{eventId}
Type: String (JSON)
TTL: 1 hour
Example: health:event:user-123:1716192000000-abc
```

**Purpose**: Fast retrieval of specific events
**Usage**: Cache frequently accessed events

#### 2. User's Latest Event
```
Pattern: health:user:{userId}:latest
Type: String (JSON)
TTL: 1 hour
Example: health:user:user-123:latest
```

**Purpose**: Instant access to most recent user event
**Usage**: Dashboard, real-time monitoring
**Why**: Latest event is hot data, accessed frequently

#### 3. Recent Events (Global)
```
Pattern: health:events:recent
Type: Sorted Set
Score: Timestamp (epoch millis)
Max Size: 1000 events
No TTL (trimmed on insert)
```

**Purpose**: Quick access to system-wide recent events
**Usage**: Admin dashboard, monitoring
**Implementation**:
```java
// Add with score as timestamp
redisTemplate.opsForZSet().add(RECENT_EVENTS_KEY, eventKey, timestamp);

// Keep only last 1000
redisTemplate.opsForZSet().removeRange(RECENT_EVENTS_KEY, 0, -1001);

// Get recent events
redisTemplate.opsForZSet().reverseRange(RECENT_EVENTS_KEY, 0, limit-1);
```

#### 4. User Event Index
```
Pattern: health:user:{userId}:events
Type: Set
Elements: eventId values
TTL: 1 hour
Example: health:user:user-123:events
```

**Purpose**: Track all event IDs for a user
**Usage**: List all user events, pagination
**Benefits**: O(1) membership tests, fast retrieval

### Cache Invalidation Strategy

#### Time-based (TTL)
- All keys have 1-hour TTL
- Balances freshness with cache hit rate
- For billions of events per day: 1 hour = ~40 million events cached

#### Event-based
- New event for user → Update `health:user:{userId}:latest`
- New event → Add to `health:events:recent`
- Cache-aside pattern: Check cache → If miss, query DynamoDB → Update cache

### Memory Estimation

For 40 million events in cache (1 hour at billions per day):

```
Per event: ~1KB JSON
Individual events: 40M * 1KB = 40GB
User latest: 10M users * 1KB = 10GB
Recent events: 1000 * 1KB = 1MB
User indexes: 10M users * 100 events * 32 bytes = 32GB

Total: ~82GB memory needed

Recommendation: Redis cluster with 100GB+ memory
```

### Key Prefix Benefits
- **Namespace isolation**: `health:` prefix separates from other apps
- **Easy cleanup**: Delete all keys with pattern `health:*`
- **Monitoring**: Track metrics by prefix
- **Organization**: Clear structure for different data types

## 3. Kafka Key Strategy

### Message Key Design

```
Key: userId
Value: JSON serialized HealthEvent
```

### Rationale

#### Why userId as Key?

1. **Ordered Processing Per User**
   - All events for a user go to same partition
   - Events for same user are processed in order
   - Critical for consistency (e.g., user updated after user created)

2. **Load Distribution**
   - Users are evenly distributed
   - Natural sharding across partitions
   - No hot partitions (assuming no celebrity users)

3. **Consumer Affinity**
   - Same consumer always processes same users
   - Enables consumer-side caching
   - Reduces database queries

### Partition Strategy

```yaml
Topic: health-events
Partitions: 10
Replication Factor: 1 (3 in production)
```

#### Partition Count Considerations

For billions of events per day:
```
1 billion events/day = 11,574 events/second
10 partitions = ~1,157 events/sec per partition
With 10 consumers = 1 consumer per partition

Each consumer handles: ~1,157 events/sec
With average processing time of 10ms: Load = ~11.5%
```

**Scaling Options**:
- Increase partitions to 20-50 for higher throughput
- Keep consumers = partitions for optimal parallelism
- Monitor consumer lag and partition distribution

### Message Format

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
    "source": "mobile-app",
    "version": "2.1.0"
  }
}
```

### Consumer Configuration

```yaml
Group ID: health-data-consumer-group
Concurrency: 10 (matches partition count)
Auto-offset-reset: earliest
Enable-auto-commit: false (manual ack for guaranteed processing)
Max-poll-records: 500 (batch processing)
```

### Offset Management

- **Manual Acknowledgment**: Ensures event is stored before committing offset
- **At-least-once Delivery**: Events may be reprocessed on consumer failure
- **Idempotency**: Using `userId + eventId` as unique key ensures duplicates are handled

### Monitoring Key Metrics

```bash
# Consumer lag (events behind)
kafka-consumer-groups --describe --group health-data-consumer-group

# Messages per partition
kafka-topics --describe --topic health-events

# Key distribution (check for hot keys)
kafka-consumer-groups --describe --members
```

## 4. Cross-System Key Consistency

### Unified Identifier: eventId

The `eventId` is used consistently across all systems:

```
Kafka Message Key: userId
Kafka Message Value: {..., "eventId": "1716192000000-abc"}
DynamoDB Sort Key: eventId
Redis Key Component: health:event:{userId}:{eventId}
```

### Benefits
- **Traceability**: Track event across entire pipeline
- **Deduplication**: Identify duplicate events
- **Debugging**: Easy to follow event from creation to storage

## 5. Performance Optimizations

### Write Path Optimization
1. **Kafka Write**: O(1), ~1ms latency
2. **Parallel Processing**: 10 concurrent consumers
3. **Redis Write**: O(1), <1ms latency (pipelined)
4. **DynamoDB Write**: O(1), ~10ms latency (batched)

**Total latency**: ~50-100ms from Kafka to storage

### Read Path Optimization
1. **Cache First**: Check Redis (sub-millisecond)
2. **DynamoDB Query**: If cache miss (~10-20ms)
3. **Update Cache**: Write-back to Redis

**Cache hit rate target**: >80% for hot data

### Batch Processing
```java
// Process events in batches
@KafkaListener(...)
void consumeBatch(List<ConsumerRecord<String, String>> records) {
    // Batch write to DynamoDB
    batchWriter.writeAll(records);
    
    // Batch write to Redis (pipeline)
    redisTemplate.executePipelined(...);
}
```

## 6. Failure Scenarios

### Kafka Consumer Failure
- **Detection**: Consumer lag monitoring
- **Recovery**: Consumer rebalancing, offset replay
- **Impact**: Temporary processing delay

### Redis Failure
- **Detection**: Connection timeout
- **Recovery**: Skip cache, query DynamoDB directly
- **Impact**: Increased DynamoDB load, higher latency

### DynamoDB Throttling
- **Detection**: ProvisionedThroughputExceededException
- **Recovery**: Exponential backoff, retry
- **Prevention**: Auto-scaling, adequate provisioning

## 7. Testing Key Strategy

### Unit Tests
```java
@Test
void testKeyGeneration() {
    String eventKey = buildEventKey("user-123", "event-456");
    assertEquals("health:event:user-123:event-456", eventKey);
}
```

### Load Tests
```bash
# Verify even distribution
for i in {1..10000}; do
  echo "user-$i" | kafka-console-producer --topic health-events ...
done

# Check partition distribution
kafka-consumer-groups --describe --group health-data-consumer-group
```

### Validation
- ✅ No hot partitions (max variance < 10%)
- ✅ Cache hit rate > 80%
- ✅ Average latency < 100ms
- ✅ Zero data loss

## Summary

| System | Key Type | Purpose | Pattern |
|--------|----------|---------|---------|
| DynamoDB | Partition Key | Data distribution | userId |
| DynamoDB | Sort Key | Ordering, range queries | eventId (timestamp) |
| Redis | String Key | Individual events | health:event:{userId}:{eventId} |
| Redis | Sorted Set | Recent events | health:events:recent (scored by time) |
| Kafka | Message Key | Partitioning | userId |

This strategy provides:
- ✅ Even load distribution
- ✅ Efficient queries
- ✅ High cache hit rates
- ✅ Ordered processing per user
- ✅ Horizontal scalability

