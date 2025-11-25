# 🎮 Word Guess gRPC - Quick Start Guide

## ✅ Project Status
- ✅ **Java 17 installed** at `/usr/lib64/jvm/java-17-openjdk-17`
- ✅ **Project compiled successfully**
- ✅ **Scripts created** for easy execution

---

## 🚀 How to Run

### Step 1: Start the Server

Open a terminal and run:

```bash
cd /home/hama/Desktop/TP_SysReparties/TP6/word-guess-grpc
./run-server.sh
```

You should see:
```
Serveur gRPC démarré sur le port 50051
```

**Keep this terminal open!** The server needs to stay running.

---

### Step 2: Start Client(s)

Open **another terminal** (or multiple terminals for multiple players) and run:

```bash
cd /home/hama/Desktop/TP_SysReparties/TP6/word-guess-grpc
./run-client.sh
```

When prompted, enter your player name (pseudo).

---

## 🎯 Game Flow

1. **First player connects** → Game starts automatically
2. **Round 1 begins** (60 seconds)
   - You see a hint and a matrix with asterisks
   - Type your guess and press Enter
3. **After 60 seconds** → Round ends
   - Correct word is revealed
   - Winners are announced
   - Scores are displayed
4. **Repeat** for 10 rounds
5. **Final rankings** with medals 🥇🥈🥉

---

## 📋 Example Session

### Server Terminal:
```
Serveur gRPC démarré sur le port 50051
Nouveau joueur: Alice (sessionId=abc-123...)
Démarrage du jeu...
Nouvelle manche: 1
```

### Client Terminal:
```
Entrez votre pseudo: Alice
Inscription réussie. Session ID = abc-123...

Matrice (manche 1) :
 1 | * * * * * * * * * *
 2 | * * * * * * * * * *
 ...

MANCHE 1
Indice : Machine électronique pour traiter l'information

Votre proposition: ORDINATEUR
Bravo, bonne réponse !
Votre score actuel : 10
```

---

## 🔧 Alternative Commands (Manual)

If the scripts don't work, use these commands:

### Server:
```bash
export JAVA_HOME=/usr/lib64/jvm/java-17-openjdk-17
mvn exec:java -Dexec.mainClass="com.wordguess.grpc.server.WordGuessServer"
```

### Client:
```bash
export JAVA_HOME=/usr/lib64/jvm/java-17-openjdk-17
mvn exec:java -Dexec.mainClass="com.wordguess.grpc.client.WordGuessClient"
```

---

## 🐛 Troubleshooting

### "Address already in use" error
A server is already running. Kill it first:
```bash
lsof -i :50051  # Find the PID
kill <PID>      # Replace <PID> with the actual process ID
```

### "Java version" error
Make sure Java 17 is being used:
```bash
export JAVA_HOME=/usr/lib64/jvm/java-17-openjdk-17
java -version   # Should show 17.x.x
```

### Client can't connect
Make sure the server is running first!

---

## 📚 Project Structure Summary

```
📁 word-guess-grpc/
├── 🔧 run-server.sh          ← Start server with this
├── 🔧 run-client.sh          ← Start client with this
├── 📖 README.md              ← Full documentation
├── 📄 pom.xml                ← Maven config (Java 17)
├── 📁 src/main/
│   ├── 📁 proto/
│   │   └── wordguess.proto   ← gRPC service definition
│   ├── 📁 java/com/wordguess/grpc/
│   │   ├── 📁 server/
│   │   │   ├── WordGuessServer.java
│   │   │   ├── WordGuessServiceImpl.java
│   │   │   └── PlayerSession.java
│   │   └── 📁 client/
│   │       └── WordGuessClient.java
│   └── 📁 resources/
│       ├── words.txt         ← 10 words to guess
│       └── indications.txt   ← 10 hints
```

---

## 🎓 What This Project Demonstrates

✅ **gRPC Communication**
- Unary RPCs (request-response)
- Server Streaming (real-time updates)

✅ **Protocol Buffers**
- Message serialization
- Service definitions

✅ **Distributed Systems**
- Client-server architecture
- Session management
- Concurrent players

✅ **Java 17 Features**
- Switch expressions
- Lambda expressions
- Modern concurrency

---

## 🎮 The 10 Words

1. **ORDINATEUR** - Computer
2. **ALGORITHME** - Algorithm
3. **PROGRAMME** - Program
4. **RESEAU** - Network
5. **SERVEUR** - Server
6. **CLIENT** - Client
7. **PROTOCOLE** - Protocol
8. **DONNEES** - Data
9. **SYSTEME** - System
10. **INTERFACE** - Interface

---

## 💡 Tips

- Run **multiple clients** to play with friends!
- Each round is **60 seconds** - be quick!
- **10 points** per correct answer
- The game **auto-starts** when the first player joins
- Watch the **real-time updates** as other players guess

---

**Have fun! 🚀**
