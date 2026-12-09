#!/usr/bin/env bash
# Build and run locally:  ./build.sh   then open http://localhost:8080
set -e
mvn -q package
java -jar target/saccotracker.jar
