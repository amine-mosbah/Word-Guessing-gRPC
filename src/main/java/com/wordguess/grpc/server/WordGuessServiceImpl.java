package com.wordguess.grpc.server;

import com.wordguess.grpc.*;
import io.grpc.stub.StreamObserver;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/**
 * Implémentation du service gRPC WordGuessService.
 *
 * Logique directement inspirée de l’énoncé du TP.
 */
public class WordGuessServiceImpl extends WordGuessServiceGrpc.WordGuessServiceImplBase {

    // ---------------- Données du jeu ----------------

    // Liste de 10 mots (ORDINATEUR, ALGORITHME, ...)
    private final List<String> words = new ArrayList<>();

    // Liste de 10 indices correspondants
    private final List<String> hints = new ArrayList<>();

    // Matrice 10x10 de caractères stockés sous forme de chaînes d'un caractère
    private final String[][] matrix = new String[10][10];

    // ---------------- Gestion des joueurs ----------------

    // sessionId -> PlayerSession
    private final Map<String, PlayerSession> players = new ConcurrentHashMap<>();

    // sessionId -> StreamObserver pour les mises à jour
    private final Map<String, StreamObserver<GameUpdate>> observers = new ConcurrentHashMap<>();

    // ---------------- État du jeu ----------------

    // Manche courante (0..9). -1 signifie "pas encore commencé".
    private int currentRound = -1;

    // sessionId -> proposition lors de la manche courante
    private final Map<String, String> currentGuesses = new ConcurrentHashMap<>();

    private ScheduledExecutorService scheduler;
    private volatile boolean gameStarted = false;

    public WordGuessServiceImpl() {
        try {
            loadWords();
            loadHints();
            initializeMatrix();
        } catch (IOException e) {
            throw new RuntimeException("Erreur de chargement des ressources", e);
        }
    }

    // -------------- Méthodes utilitaires de chargement --------------

    /**
     * Méthode loadWords :
     *  - Lire le fichier words.txt
     *  - Stocker les mots en majuscules dans la liste
     */
    private void loadWords() throws IOException {
        List<String> lines = readResourceLines("words.txt");
        for (String line : lines) {
            if (!line.isBlank()) {
                words.add(line.trim().toUpperCase(Locale.ROOT));
            }
        }
        if (words.size() != 10) {
            System.err.println("ATTENTION: words.txt ne contient pas exactement 10 mots (" + words.size() + ")");
        }
    }

    /**
     * Méthode loadHints :
     *  - Lire le fichier indications.txt
     *  - Stocker les indices dans la liste
     */
    private void loadHints() throws IOException {
        List<String> lines = readResourceLines("indications.txt");
        hints.addAll(lines);
        if (hints.size() != 10) {
            System.err.println("ATTENTION: indications.txt ne contient pas exactement 10 indices (" + hints.size() + ")");
        }
    }

    private List<String> readResourceLines(String name) throws IOException {
        InputStream is = getClass().getClassLoader().getResourceAsStream(name);
        if (is == null) {
            throw new IOException("Ressource introuvable: " + name);
        }
        List<String> result = new ArrayList<>();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                result.add(line);
            }
        }
        return result;
    }

    /**
     * Méthode initializeMatrix :
     *  - Initialiser la matrice 10x10
     *  - Remplir avec des astérisques (*) selon la longueur des mots
     *  - Remplir avec des espaces pour les positions vides
     */
    private void initializeMatrix() {
        for (int row = 0; row < 10; row++) {
            String word = row < words.size() ? words.get(row) : "";
            int len = word.length();
            for (int col = 0; col < 10; col++) {
                if (col < len) {
                    matrix[row][col] = "*";
                } else {
                    matrix[row][col] = " ";
                }
            }
        }
    }

    // -------------- RPC : RegisterPlayer --------------

    /**
     * Méthode registerPlayer :
     *  - Générer un ID de session unique (UUID)
     *  - Créer un objet PlayerSession
     *  - Stocker le joueur dans la Map players
     *  - Retourner RegisterResponse avec succès
     *  - Si c'est le premier joueur, démarrer le jeu
     */
    @Override
    public void registerPlayer(RegisterRequest request, StreamObserver<RegisterResponse> responseObserver) {
        String pseudo = request.getPseudo().trim();
        if (pseudo.isEmpty()) {
            RegisterResponse resp = RegisterResponse.newBuilder()
                    .setSuccess(false)
                    .setMessage("Pseudo invalide")
                    .build();
            responseObserver.onNext(resp);
            responseObserver.onCompleted();
            return;
        }

        String sessionId = UUID.randomUUID().toString();
        PlayerSession session = new PlayerSession(sessionId, pseudo);
        players.put(sessionId, session);

        System.out.println("Nouveau joueur: " + pseudo + " (sessionId=" + sessionId + ")");

        RegisterResponse resp = RegisterResponse.newBuilder()
                .setSuccess(true)
                .setSessionId(sessionId)
                .setMessage("Inscription réussie")
                .build();
        responseObserver.onNext(resp);
        responseObserver.onCompleted();

        // Si c’est le premier joueur, démarrer le jeu
        if (!gameStarted) {
            synchronized (this) {
                if (!gameStarted) {
                    gameStarted = true;
                    startGame();
                }
            }
        }
    }

    // -------------- RPC : GetMatrix --------------

    /**
     * Méthode getMatrix :
     *  - Convertir la matrice en liste de chaînes
     *  - Retourner MatrixResponse avec les lignes et le numéro de manche
     */
    @Override
    public void getMatrix(MatrixRequest request, StreamObserver<MatrixResponse> responseObserver) {
        MatrixResponse.Builder builder = MatrixResponse.newBuilder()
                .setRound(currentRound + 1);

        for (int row = 0; row < 10; row++) {
            StringBuilder sb = new StringBuilder();
            for (int col = 0; col < 10; col++) {
                sb.append(matrix[row][col]);
            }
            builder.addRows(sb.toString());
        }

        responseObserver.onNext(builder.build());
        responseObserver.onCompleted();
    }

    // -------------- RPC : StreamGameUpdates (Server streaming) --------------

    /**
     * Méthode streamGameUpdates :
     *  - Stocker le StreamObserver pour ce client
     *  - Permettre l’envoi de mises à jour au client
     */
    @Override
    public void streamGameUpdates(StreamRequest request, StreamObserver<GameUpdate> responseObserver) {
        String sessionId = request.getSessionId();
        observers.put(sessionId, responseObserver);
        System.out.println("Client abonné au stream: " + sessionId);

        // Optionnel : envoyer l’état actuel
        if (currentRound >= 0) {
            GameUpdate update = buildMatrixUpdate(UpdateType.NEW_ROUND, currentRound,
                    hints.get(currentRound), getMatrixRows(), Collections.emptyList(), null);
            responseObserver.onNext(update);
        }
    }

    // -------------- RPC : SubmitGuess --------------

    /**
     * Méthode submitGuess :
     *  - Vérifier que la manche est correcte
     *  - Comparer le mot proposé avec le mot correct
     *  - Si correct : ajouter 10 points et enregistrer la proposition
     *  - Retourner GuessResponse avec le résultat
     */
    @Override
    public void submitGuess(GuessRequest request, StreamObserver<GuessResponse> responseObserver) {
        String sessionId = request.getSessionId();
        PlayerSession session = players.get(sessionId);

        if (session == null) {
            GuessResponse resp = GuessResponse.newBuilder()
                    .setCorrect(false)
                    .setScore(0)
                    .setMessage("Session inconnue")
                    .build();
            responseObserver.onNext(resp);
            responseObserver.onCompleted();
            return;
        }

        int roundFromClient = request.getRound() - 1; // client envoie 1..10
        if (roundFromClient != currentRound) {
            GuessResponse resp = GuessResponse.newBuilder()
                    .setCorrect(false)
                    .setScore(session.getScore())
                    .setMessage("Mauvaise manche")
                    .build();
            responseObserver.onNext(resp);
            responseObserver.onCompleted();
            return;
        }

        String guess = request.getGuess().trim().toUpperCase(Locale.ROOT);
        String correctWord = words.get(currentRound);

        boolean correct = correctWord.equals(guess);
        if (correct) {
            // +10 points
            session.addScore(10);
            currentGuesses.put(sessionId, guess);
        }

        GuessResponse resp = GuessResponse.newBuilder()
                .setCorrect(correct)
                .setScore(session.getScore())
                .setMessage(correct ? "Bravo, bonne réponse !" : "Mauvaise réponse")
                .build();
        responseObserver.onNext(resp);
        responseObserver.onCompleted();
    }

    // -------------- RPC : GetScores --------------

    /**
     * Méthode getScores :
     *  - Récupérer tous les scores des joueurs
     *  - Trier par score décroissant
     *  - Retourner ScoreResponse
     */
    @Override
    public void getScores(ScoreRequest request, StreamObserver<ScoreResponse> responseObserver) {
        ScoreResponse resp = buildScoreResponse();
        responseObserver.onNext(resp);
        responseObserver.onCompleted();
    }

    // -------------- Gestion des manches --------------

    /**
     * Question 2.2 : Gestion des Manches
     *
     * a) startGame :
     *  - Utiliser ScheduledExecutorService
     *  - Programmer une nouvelle manche toutes les 60 secondes
     *  - Appeler startNewRound ou endGame selon currentRound
     */
    private void startGame() {
        System.out.println("Démarrage du jeu...");
        scheduler = Executors.newSingleThreadScheduledExecutor();
        // On démarre immédiatement la première manche
        scheduler.execute(this::startNewRound);
    }

    /**
     * b) startNewRound :
     *  - Incrémenter currentRound
     *  - Vider currentGuesses
     *  - Récupérer l’indice correspondant
     *  - Créer un GameUpdate de type NEW_ROUND
     *  - Broadcast l’update à tous les clients connectés
     *  - Programmer la fin de la manche après 60 secondes
     */
    private void startNewRound() {
        currentRound++;

        if (currentRound >= words.size()) {
            // Plus de manches, terminer le jeu
            endGame();
            return;
        }

        System.out.println("Nouvelle manche: " + (currentRound + 1));

        currentGuesses.clear();

        String hint = hints.get(currentRound);

        GameUpdate update = buildMatrixUpdate(
                UpdateType.NEW_ROUND,
                currentRound,
                hint,
                getMatrixRows(),
                Collections.emptyList(),
                null
        );
        broadcastUpdate(update);

        // Fin de la manche dans 60 secondes
        scheduler.schedule(this::endRound, 60, TimeUnit.SECONDS);
    }

    /**
     * c) endRound :
     *  - Vérifier si quelqu’un a trouvé le mot
     *  - Révéler le mot dans la matrice
     *  - Ajouter le suffixe (C) ou (S)
     *  - Récupérer la liste des gagnants
     *  - Créer un GameUpdate de type ROUND_RESULT
     *  - Broadcast l’update
     */
    private void endRound() {
        if (currentRound < 0 || currentRound >= words.size()) {
            return;
        }

        String correctWord = words.get(currentRound);
        // Révéler le mot dans la matrice
        for (int col = 0; col < 10; col++) {
            if (col < correctWord.length()) {
                matrix[currentRound][col] = String.valueOf(correctWord.charAt(col));
            } else {
                matrix[currentRound][col] = " ";
            }
        }

        List<String> winners = new ArrayList<>();
        for (Map.Entry<String, String> e : currentGuesses.entrySet()) {
            if (correctWord.equals(e.getValue())) {
                PlayerSession s = players.get(e.getKey());
                if (s != null) {
                    winners.add(s.getPseudo());
                }
            }
        }

        String suffix = winners.isEmpty() ? " (S)" : " (C)";
        String revealedWord = correctWord + suffix;

        GameUpdate update = buildMatrixUpdate(
                UpdateType.ROUND_RESULT,
                currentRound,
                hints.get(currentRound),
                getMatrixRows(),
                winners,
                revealedWord
        );
        broadcastUpdate(update);

        // Manche suivante ou fin du jeu
        if (currentRound >= words.size() - 1) {
            // dernière manche -> fin du jeu dans 5s
            scheduler.schedule(this::endGame, 5, TimeUnit.SECONDS);
        } else {
            scheduler.schedule(this::startNewRound, 5, TimeUnit.SECONDS);
        }
    }

    /**
     * d) endGame :
     *  - Arrêter le scheduler
     *  - Calculer les scores finaux triés
     *  - Créer un GameUpdate de type GAME_END
     *  - Broadcast l’update
     *  - Fermer tous les streams (onCompleted)
     */
    private void endGame() {
        System.out.println("Fin du jeu.");

        if (scheduler != null && !scheduler.isShutdown()) {
            scheduler.shutdownNow();
        }

        ScoreResponse scores = buildScoreResponse();

        GameUpdate update = GameUpdate.newBuilder()
                .setType(UpdateType.GAME_END)
                .setRound(currentRound + 1)
                .addAllScores(scores.getScoresList())
                .build();

        // broadcast + fermeture des streams
        for (Map.Entry<String, StreamObserver<GameUpdate>> entry : observers.entrySet()) {
            try {
                entry.getValue().onNext(update);
                entry.getValue().onCompleted();
            } catch (Exception e) {
                // ignore
            }
        }
        observers.clear();
    }

    // -------------- Helper de broadcast --------------

    /**
     * c) broadcastUpdate :
     *  - Parcourir tous les observers
     *  - Envoyer l’update via observer.onNext()
     *  - Gérer les exceptions
     */
    private void broadcastUpdate(GameUpdate update) {
        for (Iterator<Map.Entry<String, StreamObserver<GameUpdate>>> it = observers.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<String, StreamObserver<GameUpdate>> entry = it.next();
            try {
                entry.getValue().onNext(update);
            } catch (Exception e) {
                // Si erreur réseau, on supprime l’observer
                it.remove();
            }
        }
    }

    private GameUpdate buildMatrixUpdate(
            UpdateType type,
            int roundIndex,
            String hint,
            List<String> rows,
            List<String> winners,
            String wordWithSuffix
    ) {
        GameUpdate.Builder builder = GameUpdate.newBuilder()
                .setType(type)
                .setRound(roundIndex + 1);

        if (hint != null) {
            builder.setHint(hint);
        }
        if (rows != null) {
            builder.addAllRows(rows);
        }
        if (winners != null) {
            builder.addAllWinners(winners);
        }
        if (wordWithSuffix != null) {
            builder.setWord(wordWithSuffix);
        }

        // Ajout des scores actuels
        ScoreResponse scores = buildScoreResponse();
        builder.addAllScores(scores.getScoresList());

        return builder.build();
    }

    private List<String> getMatrixRows() {
        List<String> rows = new ArrayList<>(10);
        for (int row = 0; row < 10; row++) {
            StringBuilder sb = new StringBuilder();
            for (int col = 0; col < 10; col++) {
                sb.append(matrix[row][col]);
            }
            rows.add(sb.toString());
        }
        return rows;
    }

    private ScoreResponse buildScoreResponse() {
        // Trier les joueurs par score décroissant
        List<PlayerSession> sessions = new ArrayList<>(players.values());
        sessions.sort(Comparator.comparingInt(PlayerSession::getScore).reversed());

        ScoreResponse.Builder builder = ScoreResponse.newBuilder();
        for (PlayerSession s : sessions) {
            PlayerScore ps = PlayerScore.newBuilder()
                    .setPseudo(s.getPseudo())
                    .setScore(s.getScore())
                    .build();
            builder.addScores(ps);
        }
        return builder.build();
    }
}
