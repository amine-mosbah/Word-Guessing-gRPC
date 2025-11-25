# Word Guess gRPC - Lab Project

A distributed multiplayer word-guessing game built with **gRPC**, **Protocol Buffers**, and **Java 17**.

## 📋 Project Overview

### Game Concept
- **10 rounds** of word guessing (60 seconds each)
- **10x10 matrix** where each row contains a hidden word
- Players receive **hints** and try to guess the word
- **Scoring**: 10 points for each correct guess
- **Real-time updates** via gRPC server streaming

### Words to Guess
1. ORDINATEUR (Computer)
2. ALGORITHME (Algorithm)
3. PROGRAMME (Program)
4. RESEAU (Network)
5. SERVEUR (Server)
6. CLIENT (Client)
7. PROTOCOLE (Protocol)
8. DONNEES (Data)
9. SYSTEME (System)
10. INTERFACE (Interface)

## 🏗️ Architecture

### gRPC Service Definition (`wordguess.proto`)

**Unary RPCs:**
- `RegisterPlayer`: Register a new player and get a session ID
- `GetMatrix`: Retrieve the current game matrix
- `SubmitGuess`: Submit a word guess for the current round
- `GetScores`: Get current player scores

**Server Streaming RPC:**
- `StreamGameUpdates`: Receive real-time game updates (new rounds, results, game end)

### Components

1. **Server** (`WordGuessServer.java`)
   - Manages game state and rounds
   - Broadcasts updates to all connected clients
   - Runs on port `50051`

2. **Service Implementation** (`WordGuessServiceImpl.java`)
   - Implements all gRPC service methods
   - Manages player sessions
   - Controls game flow (60s rounds, scoring, matrix updates)

3. **Client** (`WordGuessClient.java`)
   - Console-based interactive client
   - Displays matrix and hints
   - Allows players to submit guesses
   - Shows real-time scores and rankings

## 🚀 Quick Start

### Prerequisites
- **Java 17** (already installed on your system)
- **Maven** (for building and running)

### Build the Project

```bash
export JAVA_HOME=/usr/lib64/jvm/java-17-openjdk-17
mvn clean compile
```

### Run the Server

**Option 1: Using the script**
```bash
./run-server.sh
```

**Option 2: Manual command**
```bash
export JAVA_HOME=/usr/lib64/jvm/java-17-openjdk-17
mvn exec:java -Dexec.mainClass="com.wordguess.grpc.server.WordGuessServer"
```

The server will start on port `50051` and wait for players to connect.

### Run the Client(s)

**Option 1: Using the script**
```bash
./run-client.sh
```

**Option 2: Manual command**
```bash
export JAVA_HOME=/usr/lib64/jvm/java-17-openjdk-17
mvn exec:java -Dexec.mainClass="com.wordguess.grpc.client.WordGuessClient"
```

You can run **multiple clients** in different terminals to play with multiple players!

## 🎮 How to Play

1. **Start the server** in one terminal
2. **Start one or more clients** in separate terminals
3. When prompted, **enter your pseudo** (player name)
4. The game starts automatically when the first player connects
5. For each round:
   - You'll see a **hint** and the **matrix** with asterisks
   - You have **60 seconds** to type your guess
   - Submit your answer by pressing Enter
6. After each round:
   - The correct word is revealed
   - Winners are announced
   - Current scores are displayed
7. After 10 rounds, final rankings are shown with medals 🥇🥈🥉

## 📁 Project Structure

```
word-guess-grpc/
├── src/main/
│   ├── java/com/wordguess/grpc/
│   │   ├── client/
│   │   │   └── WordGuessClient.java       # Client application
│   │   └── server/
│   │       ├── WordGuessServer.java       # Server main class
│   │       ├── WordGuessServiceImpl.java  # gRPC service implementation
│   │       └── PlayerSession.java         # Player session data
│   ├── proto/
│   │   └── wordguess.proto                # Protocol Buffers definition
│   └── resources/
│       ├── words.txt                      # List of 10 words
│       └── indications.txt                # List of 10 hints
├── pom.xml                                # Maven configuration
├── run-server.sh                          # Server startup script
├── run-client.sh                          # Client startup script
└── README.md                              # This file
```

## 🔧 Technical Details

### Technologies Used
- **gRPC 1.58.0**: High-performance RPC framework
- **Protocol Buffers 3.24.0**: Data serialization
- **Java 17**: Modern Java features (switch expressions, lambda)
- **Maven**: Build and dependency management

### Key Features Implemented

1. **Player Registration**
   - UUID-based session management
   - Concurrent player support

2. **Game Flow Management**
   - Automatic round progression (60s per round)
   - ScheduledExecutorService for timing
   - Thread-safe state management

3. **Real-time Communication**
   - Server streaming for live updates
   - Broadcast mechanism for all connected clients
   - Asynchronous event handling

4. **Scoring System**
   - 10 points per correct guess
   - Sorted leaderboard
   - Winner tracking per round

5. **Matrix Display**
   - Initial state: asterisks for word positions
   - Final state: revealed words with (C) or (S) suffix
     - **(C)**: Correct - someone guessed it
     - **(S)**: Skip - nobody guessed it

## 🐛 Troubleshooting

### Java Version Issues
If you get compilation errors, ensure Java 17 is being used:
```bash
export JAVA_HOME=/usr/lib64/jvm/java-17-openjdk-17
java -version  # Should show version 17
```

### Port Already in Use
If port 50051 is already in use, you can change it in:
- `WordGuessServer.java` (line 14)
- `WordGuessClient.java` (line 278)

### Connection Refused
Make sure the server is running before starting clients.

## 📚 Learning Objectives

This lab project demonstrates:
- ✅ gRPC service definition with Protocol Buffers
- ✅ Unary and Server Streaming RPCs
- ✅ Client-server communication patterns
- ✅ Concurrent programming in Java
- ✅ Real-time distributed systems
- ✅ Session management
- ✅ Event-driven architecture

## 🎯 Game Example

```
MANCHE 1
Indice : Machine électronique pour traiter l'information

Matrice (manche 1) :
 1 | * * * * * * * * * *
 2 | * * * * * * * * * *
 3 | * * * * * * * * *  
 4 | * * * * * *        
 5 | * * * * * * *      
 6 | * * * * * *        
 7 | * * * * * * * * *  
 8 | * * * * * * *      
 9 | * * * * * * *      
10 | * * * * * * * * *  

Votre proposition : ORDINATEUR
Bravo, bonne réponse !
Votre score actuel : 10

----- FIN DE LA MANCHE 1 -----
Mot : ORDINATEUR (C)
Gagnant(s) : Alice, Bob

CLASSEMENT :
 1. Alice            10 pts 🥇
 2. Bob              10 pts 🥈
 3. Charlie           0 pts 🥉
```

## 📝 Notes

- The game starts automatically when the first player connects
- All players see the same matrix and hints
- Multiple correct guesses in one round are allowed
- The server manages all game logic centrally
- Clients are lightweight and handle only display/input

---

**Enjoy the game! 🎮**
