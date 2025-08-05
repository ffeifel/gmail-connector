#!/bin/bash

# Quick start script for Gmail Connector

echo "🚀 Starting Gmail Connector..."

# Check if Java is installed
if ! command -v java &> /dev/null; then
    echo "❌ Java is not installed or not in PATH"
    echo "Please install Java 21 or later"
    exit 1
fi

# Check Java version
java_version=$(java -version 2>&1 | head -n 1 | cut -d'"' -f2 | cut -d'.' -f1)
if [ "$java_version" -lt 21 ]; then
    echo "❌ Java 21 or later is required"
    echo "Current version: $(java -version 2>&1 | head -n 1)"
    exit 1
fi

# Check if environment variables are set
if [ -z "$GOOGLE_CLIENT_ID" ] || [ -z "$GOOGLE_CLIENT_SECRET" ]; then
    if [ ! -f .env ]; then
        echo "⚠️  No environment variables found"
        echo "Please either:"
        echo "1. Copy env.example to .env and fill in your credentials"
        echo "2. Set GOOGLE_CLIENT_ID and GOOGLE_CLIENT_SECRET environment variables"
        exit 1
    fi
    
    # Load environment variables from .env
    export $(cat .env | grep -v '^#' | xargs)
fi

# Build the project
echo "📦 Building project..."
./mvnw clean package -DskipTests

if [ $? -ne 0 ]; then
    echo "❌ Build failed"
    exit 1
fi

echo "✅ Build successful"

# Start the application
echo "🏃 Starting application..."
echo "📧 Gmail Connector will be available at http://localhost:8080"
echo "📋 API documentation available at http://localhost:8080/q/swagger-ui"
echo ""
echo "To stop the application, press Ctrl+C"
echo ""

java -jar target/quarkus-app/quarkus-run.jar
