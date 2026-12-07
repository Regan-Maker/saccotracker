#!/usr/bin/env bash
# Compile and run locally:  ./build.sh   then open http://localhost:8080
set -e
mkdir -p out
javac -d out src/saccotracker/*.java
java -cp out saccotracker.Main
