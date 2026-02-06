#!/bin/bash
# Quick build and run script

set -e

echo "Building BusyBee..."
./gradlew clean build -q

echo "Running BusyBee with config.properties..."
java -jar build/libs/*.jar config.properties
