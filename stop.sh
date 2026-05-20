#!/bin/bash

echo "🛑 Stopping Health Data Processor..."

# Stop Spring Boot application (if running in background)
pkill -f "spring-boot:run"

# Stop Docker services
echo "🐳 Stopping Docker services..."
docker-compose down

echo "✅ All services stopped"

