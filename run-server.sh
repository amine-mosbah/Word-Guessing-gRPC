#!/bin/bash
# Script to run the Word Guess gRPC Server with Java 17

export JAVA_HOME=/usr/lib64/jvm/java-17-openjdk-17
export PATH=$JAVA_HOME/bin:$PATH

echo "Starting Word Guess gRPC Server..."
echo "Java version:"
java -version
echo ""

mvn exec:java -Dexec.mainClass="com.wordguess.grpc.server.WordGuessServer"
