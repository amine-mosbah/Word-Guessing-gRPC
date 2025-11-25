# 🏗️ Word Guess gRPC - Architecture Overview

## System Architecture

```
┌─────────────────────────────────────────────────────────────────┐
│                         gRPC Server                              │
│                    (Port 50051)                                  │
│                                                                   │
│  ┌────────────────────────────────────────────────────────┐    │
│  │         WordGuessServiceImpl                            │    │
│  │                                                          │    │
│  │  • Player Management (ConcurrentHashMap)                │    │
│  │  • Game State (currentRound, matrix, scores)            │    │
│  │  • Round Scheduler (ScheduledExecutorService)           │    │
│  │  • Stream Observers (broadcast to all clients)          │    │
│  └────────────────────────────────────────────────────────┘    │
│                                                                   │
│  Game Resources:                                                 │
│  • words.txt (10 words)                                          │
│  • indications.txt (10 hints)                                    │
│  • 10x10 character matrix                                        │
└─────────────────────────────────────────────────────────────────┘
                              │
                              │ gRPC Communication
                              │ (Protocol Buffers)
                              │
        ┌─────────────────────┼─────────────────────┐
        │                     │                     │
        ▼                     ▼                     ▼
┌──────────────┐      ┌──────────────┐      ┌──────────────┐
│   Client 1   │      │   Client 2   │      │   Client 3   │
│              │      │              │      │              │
│  Player:     │      │  Player:     │      │  Player:     │
│  "Alice"     │      │  "Bob"       │      │  "Charlie"   │
│              │      │              │      │              │
│  Score: 30   │      │  Score: 20   │      │  Score: 10   │
└──────────────┘      └──────────────┘      └──────────────┘
```

---

## gRPC Service Methods

### 📤 Unary RPCs (Request → Response)

```
┌─────────────────────────────────────────────────────────────┐
│ 1. RegisterPlayer                                            │
│    Client → Server: RegisterRequest {pseudo}                 │
│    Server → Client: RegisterResponse {success, sessionId}    │
├─────────────────────────────────────────────────────────────┤
│ 2. GetMatrix                                                 │
│    Client → Server: MatrixRequest {sessionId}                │
│    Server → Client: MatrixResponse {rows[], round}           │
├─────────────────────────────────────────────────────────────┤
│ 3. SubmitGuess                                               │
│    Client → Server: GuessRequest {sessionId, round, guess}   │
│    Server → Client: GuessResponse {correct, score, message}  │
├─────────────────────────────────────────────────────────────┤
│ 4. GetScores                                                 │
│    Client → Server: ScoreRequest {}                          │
│    Server → Client: ScoreResponse {scores[]}                 │
└─────────────────────────────────────────────────────────────┘
```

### 📡 Server Streaming RPC (Request → Stream of Responses)

```
┌─────────────────────────────────────────────────────────────┐
│ StreamGameUpdates                                            │
│                                                              │
│ Client → Server: StreamRequest {sessionId}                   │
│                                                              │
│ Server → Client: GameUpdate (NEW_ROUND)                      │
│                  ├─ round, hint, matrix                      │
│                                                              │
│ Server → Client: GameUpdate (ROUND_RESULT)                   │
│                  ├─ word, winners[], scores[]                │
│                                                              │
│ Server → Client: GameUpdate (GAME_END)                       │
│                  ├─ final scores[], rankings                 │
│                                                              │
│ Server → Client: onCompleted()                               │
└─────────────────────────────────────────────────────────────┘
```

---

## Game Flow Timeline

```
Time    Server                          Clients
────────────────────────────────────────────────────────────
0:00    Server starts                   
        Waiting for players...          
                                        
0:05                                    Client 1 connects
        Player "Alice" registered       → "Entrez votre pseudo: Alice"
        Game starts!                    → Shows initial matrix
        
0:10                                    Client 2 connects
        Player "Bob" registered         → "Entrez votre pseudo: Bob"
                                        → Shows initial matrix
        
0:15    Round 1 starts (60s)            
        Broadcast: NEW_ROUND            → MANCHE 1
        ├─ Hint: "Machine..."           → Indice: Machine...
        └─ Matrix with asterisks        → Matrix displayed
        
0:30                                    Alice types: ORDINATEUR
        Receives guess from Alice       → "Bravo! Score: 10"
        
0:45                                    Bob types: COMPUTER
        Receives guess from Bob         → "Mauvaise réponse"
        
1:15    Round 1 ends                    
        Reveal word: ORDINATEUR (C)     
        Broadcast: ROUND_RESULT         → Shows word + winners
        ├─ Winners: [Alice]             → "Gagnant: Alice"
        └─ Scores: Alice=10, Bob=0      → Rankings displayed
        
1:20    Round 2 starts (60s)            
        Broadcast: NEW_ROUND            → MANCHE 2
        ├─ Hint: "Suite d'opérations"   → New hint
        └─ Updated matrix               → New matrix
        
...     (Rounds 3-10 continue)          
        
10:00   Game ends                       
        Broadcast: GAME_END             → Final rankings
        ├─ Final scores                 → 🥇🥈🥉 medals
        └─ onCompleted()                → "Merci d'avoir joué!"
        
        Streams closed                  Clients disconnect
```

---

## Data Flow Diagram

```
┌──────────────────────────────────────────────────────────────┐
│                    Protocol Buffers                           │
│                    (wordguess.proto)                          │
│                                                               │
│  Messages:                        Services:                   │
│  • RegisterRequest/Response       • WordGuessService          │
│  • MatrixRequest/Response         ├─ RegisterPlayer           │
│  • GuessRequest/Response          ├─ GetMatrix                │
│  • GameUpdate                     ├─ StreamGameUpdates        │
│  • PlayerScore                    ├─ SubmitGuess              │
│                                   └─ GetScores                │
└──────────────────────────────────────────────────────────────┘
                    │
                    │ Compiled to Java classes
                    ▼
┌──────────────────────────────────────────────────────────────┐
│          Generated gRPC Stubs (target/generated-sources)      │
│                                                               │
│  • WordGuessServiceGrpc                                       │
│  • WordGuessServiceImplBase                                   │
│  • All message classes (RegisterRequest, etc.)                │
└──────────────────────────────────────────────────────────────┘
                    │
        ┌───────────┴───────────┐
        ▼                       ▼
┌──────────────┐        ┌──────────────┐
│   Server     │        │   Client     │
│              │        │              │
│ Extends:     │        │ Uses:        │
│ ImplBase     │        │ Stubs        │
│              │        │              │
│ Implements:  │        │ • Blocking   │
│ • register   │        │ • Async      │
│ • getMatrix  │        │              │
│ • stream...  │        │              │
│ • submit...  │        │              │
│ • getScores  │        │              │
└──────────────┘        └──────────────┘
```

---

## Thread Model

### Server Side

```
Main Thread
    └─ Starts gRPC Server
       └─ Creates ScheduledExecutorService
          │
          ├─ Game Timer Thread
          │  ├─ startNewRound() every 60s
          │  ├─ endRound() after 60s
          │  └─ endGame() after round 10
          │
          └─ gRPC Worker Threads (pool)
             ├─ Handle registerPlayer()
             ├─ Handle getMatrix()
             ├─ Handle submitGuess()
             └─ Handle getScores()
```

### Client Side

```
Main Thread
    ├─ User Input (Scanner)
    │  └─ Read player guesses
    │
    ├─ Blocking RPC Calls
    │  ├─ registerPlayer()
    │  ├─ getMatrix()
    │  └─ submitGuess()
    │
    └─ Async Stream Listener
       └─ StreamObserver<GameUpdate>
          ├─ onNext() → handleGameUpdate()
          ├─ onError() → show error
          └─ onCompleted() → end game
```

---

## Concurrency & Thread Safety

### Server Synchronization

```java
// Thread-safe collections
ConcurrentHashMap<String, PlayerSession> players
ConcurrentHashMap<String, StreamObserver> observers
ConcurrentHashMap<String, String> currentGuesses

// Synchronized game start
synchronized (this) {
    if (!gameStarted) {
        gameStarted = true;
        startGame();
    }
}

// Atomic operations
volatile boolean gameStarted
```

---

## Matrix State Transitions

```
Initial State (Round 1):
┌────────────────────────────────┐
│ * * * * * * * * * *            │  ← ORDINATEUR (10 chars)
│ * * * * * * * * * *            │  ← ALGORITHME (10 chars)
│ * * * * * * * * *              │  ← PROGRAMME (9 chars)
│ * * * * * *                    │  ← RESEAU (6 chars)
│ ...                            │
└────────────────────────────────┘

After Round 1 (word found):
┌────────────────────────────────┐
│ O R D I N A T E U R            │  ← Revealed (C)
│ * * * * * * * * * *            │
│ * * * * * * * * *              │
│ * * * * * *                    │
│ ...                            │
└────────────────────────────────┘

After Round 2 (word not found):
┌────────────────────────────────┐
│ O R D I N A T E U R            │  ← (C)
│ A L G O R I T H M E            │  ← Revealed (S)
│ * * * * * * * * *              │
│ * * * * * *                    │
│ ...                            │
└────────────────────────────────┘
```

---

## Key Design Patterns

1. **Observer Pattern**
   - Server maintains list of StreamObservers
   - Broadcasts updates to all observers

2. **Session Management**
   - UUID-based session IDs
   - PlayerSession objects store state

3. **Scheduled Execution**
   - ScheduledExecutorService for timing
   - Automatic round progression

4. **RPC Patterns**
   - Unary: Simple request-response
   - Server Streaming: One request, multiple responses

---

This architecture ensures:
✅ Real-time communication
✅ Thread safety
✅ Scalability (multiple clients)
✅ Clean separation of concerns
✅ Fault tolerance (error handling)
