#!/bin/bash

echo "================================================"
echo "  🏥 Health Data Processor - Startup Script   "
echo "================================================"
echo ""

# Colors for output
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
RED='\033[0;31m'
NC='\033[0m' # No Color

# Check if Docker is running
if ! docker info > /dev/null 2>&1; then
    echo -e "${RED}❌ Error: Docker is not running. Please start Docker first.${NC}"
    exit 1
fi

echo -e "${YELLOW}📦 Step 1: Starting infrastructure services (Kafka, Redis, DynamoDB)...${NC}"
docker-compose up -d

# Wait for services to be ready
echo -e "${YELLOW}⏳ Waiting for services to be ready...${NC}"
sleep 10

# Check service health
echo -e "${YELLOW}🔍 Checking service health...${NC}"
docker-compose ps

# Check if Kafka is ready
echo -e "${YELLOW}⏳ Waiting for Kafka to be ready...${NC}"
until docker exec kafka kafka-topics --bootstrap-server localhost:9092 --list > /dev/null 2>&1; do
    echo "   Kafka is not ready yet..."
    sleep 2
done
echo -e "${GREEN}✅ Kafka is ready${NC}"

# Check if Redis is ready
echo -e "${YELLOW}⏳ Waiting for Redis to be ready...${NC}"
until docker exec redis redis-cli ping > /dev/null 2>&1; do
    echo "   Redis is not ready yet..."
    sleep 2
done
echo -e "${GREEN}✅ Redis is ready${NC}"

echo ""
echo -e "${YELLOW}📦 Step 2: Building the application...${NC}"
mvn clean package -DskipTests

if [ $? -ne 0 ]; then
    echo -e "${RED}❌ Build failed. Please check the errors above.${NC}"
    exit 1
fi

echo -e "${GREEN}✅ Build successful${NC}"
echo ""

echo -e "${YELLOW}🚀 Step 3: Starting the Health Data Processor application...${NC}"
echo ""
echo "================================================"
echo "  Application is starting...                   "
echo "================================================"
echo ""
echo "  📝 Event Creator: http://localhost:8080/"
echo "  📊 Data Viewer:   http://localhost:8080/viewer.html"
echo "  🔍 Health Check:  http://localhost:8080/api/events/health"
echo ""
echo "================================================"
echo ""
echo -e "${YELLOW}Press Ctrl+C to stop the application${NC}"
echo ""

mvn spring-boot:run

