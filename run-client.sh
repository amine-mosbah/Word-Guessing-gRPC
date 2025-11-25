#!/bin/bash
# Script to run the Word Guess gRPC Client with Java 17

export JAVA_HOME=/usr/lib64/jvm/java-17-openjdk-17
export PATH=$JAVA_HOME/bin:$PATH

echo "Starting Word Guess gRPC Client..."
echo "Java version:"
java -version
echo ""

mvn exec:java -Dexec.mainClass="com.wordguess.grpc.client.WordGuessClient"
