## 🚀 Quick Start Guide

### Step-by-Step Setup

#### 1. Start Infrastructure Services (Kafka, Redis, DynamoDB)
```bash
cd /Users/raghav.singal/Documents/GitHub/untitled4
docker-compose up -d
```

Wait ~10 seconds for services to start.

#### 2. Download Dependencies and Build
```bash
mvn clean install
```

This will:
- Download all required dependencies
- Compile the application
- Run tests (if any)

#### 3. Start the Application

**Option A: Using the startup script (Recommended)**
```bash
./start.sh
```

**Option B: Manual start**
```bash
mvn spring-boot:run
```

#### 4. Access the Application

Once you see "Started HealthDataProcessorApplication" in the logs:

- 🎨 **Event Creator**: http://localhost:8080/
- 📊 **Data Viewer**: http://localhost:8080/viewer.html
- ✅ **Health Check**: http://localhost:8080/api/events/health

### Testing the Application

#### Test 1: Create an Event

1. Go to http://localhost:8080/
2. Fill in the form (User ID and Patient ID are pre-populated)
3. Select an event type (e.g., "Prescription Updated")
4. Add prescription details and metadata
5. Click "Publish Event to Kafka"

You should see a success message with the event details.

#### Test 2: View Data

1. Go to http://localhost:8080/viewer.html
2. Select "All Events" or "Recent Events (Cache)"
3. Click "Load Data"
4. You should see the events you created

#### Test 3: API Testing with cURL

```bash
# Create an event
curl -X POST http://localhost:8080/api/events \
  -H "Content-Type: application/json" \
  -d '{
    "userId": "test-user-001",
    "patientId": "test-patient-001",
    "eventType": "PRESCRIPTION_UPDATED",
    "prescriptionId": "rx-12345",
    "prescriptionDetails": "Amoxicillin 500mg, 3x daily for 7 days",
    "metadata": {
      "doctor": "Dr. Smith",
      "department": "Cardiology"
    }
  }'

# View all events
curl http://localhost:8080/api/data/events?limit=10

# View recent events from cache
curl http://localhost:8080/api/data/events/recent?limit=10

# View statistics
curl http://localhost:8080/api/data/stats
```

### Architecture Flow

1. **Event Creation** → User submits form via UI
2. **API Layer** → REST controller receives request
3. **Kafka Producer** → Publishes event to Kafka topic
4. **Kafka Consumer** → 10 concurrent consumers process events
5. **Storage Layer** → Events saved to DynamoDB (persistent)
6. **Cache Layer** → Events cached in Redis (fast access)
7. **Data Viewer** → UI queries both Redis (cache) and DynamoDB

### Monitoring

#### Check Service Status
```bash
# Docker services
docker-compose ps

# Application health
curl http://localhost:8080/api/events/health

# Statistics
curl http://localhost:8080/api/data/stats
```

#### View Logs
```bash
# Kafka logs
docker logs kafka

# Redis logs
docker logs redis

# DynamoDB logs
docker logs dynamodb-local
```

#### Verify Kafka Topics
```bash
# List topics
docker exec kafka kafka-topics --bootstrap-server localhost:9092 --list

# Check consumer group
docker exec kafka kafka-consumer-groups --bootstrap-server localhost:9092 \
  --group health-data-consumer-group --describe
```

#### Check Redis Keys
```bash
# Connect to Redis
docker exec -it redis redis-cli

# List all health-related keys
KEYS health:*

# Get recent events count
ZCARD health:events:recent

# View a specific event
GET health:event:user-123:event-456
```

#### Query DynamoDB
```bash
# Install AWS CLI first if not installed
# brew install awscli

# List tables
aws dynamodb list-tables --endpoint-url http://localhost:8000

# Scan table (limit 10)
aws dynamodb scan --table-name HealthEvents --max-items 10 --endpoint-url http://localhost:8000

# Query by userId
aws dynamodb query --table-name HealthEvents \
  --key-condition-expression "userId = :uid" \
  --expression-attribute-values '{":uid":{"S":"user-123"}}' \
  --endpoint-url http://localhost:8000
```

### Load Testing

#### Generate 100 Events
```bash
for i in {1..100}; do
  curl -X POST http://localhost:8080/api/events \
    -H "Content-Type: application/json" \
    -d "{
      \"userId\": \"user-$i\",
      \"patientId\": \"patient-$i\",
      \"eventType\": \"PRESCRIPTION_UPDATED\",
      \"prescriptionId\": \"rx-$i\",
      \"prescriptionDetails\": \"Test prescription $i\"
    }" &
done
wait
echo "Created 100 events!"
```

#### Verify Processing
```bash
# Check stats
curl http://localhost:8080/api/data/stats

# Should show 100+ processed events
```

### Stopping the Application

```bash
# Stop the application (Ctrl+C in the terminal where it's running)

# Or use the stop script
./stop.sh

# This will stop both the application and all Docker services
```

### Troubleshooting

#### Port Already in Use
```bash
# Check what's using port 8080
lsof -ti:8080

# Kill the process
kill -9 $(lsof -ti:8080)
```

#### Kafka Not Ready
```bash
# Restart Kafka
docker-compose restart kafka

# Wait 10 seconds
sleep 10
```

#### Redis Connection Failed
```bash
# Restart Redis
docker-compose restart redis
```

#### Clean Start (Reset All Data)
```bash
# Stop everything
docker-compose down -v

# Start fresh
docker-compose up -d

# Wait for services
sleep 10

# Restart application
mvn spring-boot:run
```

### Performance Tuning

For handling billions of events:

1. **Increase Kafka Consumers**
   - Edit `application.yml`: Change `concurrency: 10` to `concurrency: 20`
   - Increase Kafka partitions to match

2. **Scale Redis**
   - Use Redis Cluster for horizontal scaling
   - Increase memory allocation

3. **Optimize DynamoDB**
   - Enable auto-scaling
   - Use on-demand billing for variable workloads
   - Add GSIs for additional query patterns

### Next Steps

1. ✅ Create events via UI
2. ✅ View data in Data Viewer
3. ✅ Test APIs with cURL
4. ✅ Monitor Kafka consumer lag
5. ✅ Check Redis cache hit rates
6. ✅ Verify DynamoDB storage
7. 📚 Read KEY_STRATEGY.md for detailed architecture
8. 🚀 Run load tests
9. 📊 Add monitoring (Prometheus/Grafana)
10. 🔐 Add authentication/authorization for production

