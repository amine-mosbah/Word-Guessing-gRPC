package com.wordguess.grpc.client;

import com.wordguess.grpc.*;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.stub.StreamObserver;
import org.apache.commons.lang3.StringUtils;

import java.util.List;
import java.util.Scanner;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Client console pour le jeu de devinettes de mots.
 *
 * Le flux principal appelle play(), qui gère :
 *  - inscription du joueur
 *  - affichage de la matrice
 *  - écoute des GameUpdate en streaming
 *  - saisie des propositions
 */
public class WordGuessClient {

    private final ManagedChannel channel;
    private final WordGuessServiceGrpc.WordGuessServiceBlockingStub blockingStub;
    private final WordGuessServiceGrpc.WordGuessServiceStub asyncStub;

    private String sessionId;
    private String pseudo;
    private int currentRound = 0;

    private final Scanner scanner = new Scanner(System.in);

    public WordGuessClient(String host, int port) {
        // Constructeur :
        //  - Créer le channel vers le serveur
        //  - Initialiser blockingStub (pour appels synchrones)
        //  - Initialiser asyncStub (pour streaming)
        this.channel = ManagedChannelBuilder.forAddress(host, port)
                .usePlaintext()
                .build();

        this.blockingStub = WordGuessServiceGrpc.newBlockingStub(channel);
        this.asyncStub = WordGuessServiceGrpc.newStub(channel);
    }

    public void shutdown() throws InterruptedException {
        channel.shutdown().awaitTermination(5, TimeUnit.SECONDS);
    }

    // -------------- play() --------------

    /**
     * Méthode play :
     *  - Demander le pseudo à l’utilisateur
     *  - Appeler registerPlayer
     *  - Afficher la matrice initiale
     *  - Démarrer le stream des mises à jour
     *  - Attendre indéfiniment (le jeu continue)
     */
    public void play() throws InterruptedException {
        System.out.print("Entrez votre pseudo: ");
        pseudo = scanner.nextLine().trim();

        RegisterRequest req = RegisterRequest.newBuilder()
                .setPseudo(pseudo)
                .build();

        RegisterResponse resp = blockingStub.registerPlayer(req);
        if (!resp.getSuccess()) {
            System.err.println("Inscription refusée: " + resp.getMessage());
            return;
        }

        sessionId = resp.getSessionId();
        System.out.println("Inscription réussie. Session ID = " + sessionId);

        // Afficher matrice initiale
        MatrixResponse matrixResponse = blockingStub.getMatrix(
                MatrixRequest.newBuilder().setSessionId(sessionId).build()
        );
        currentRound = matrixResponse.getRound();
        displayMatrix(matrixResponse.getRowsList(), currentRound);

        // Démarrer le flux de GameUpdate
        CountDownLatch latch = new CountDownLatch(1);
        startGameStream(latch);

        // Attendre la fin du jeu
        latch.await();
    }

    // -------------- startGameStream() --------------

    /**
     * Méthode startGameStream :
     *  - Créer StreamRequest avec sessionId
     *  - Appeler asyncStub.streamGameUpdates
     *  - Implémenter StreamObserver<GameUpdate>
     *  - Gérer onNext, onError, onCompleted
     */
    private void startGameStream(CountDownLatch latch) {
        StreamRequest request = StreamRequest.newBuilder()
                .setSessionId(sessionId)
                .build();

        asyncStub.streamGameUpdates(request, new StreamObserver<GameUpdate>() {
            @Override
            public void onNext(GameUpdate value) {
                handleGameUpdate(value);
            }

            @Override
            public void onError(Throwable t) {
                System.err.println("Erreur du flux: " + t.getMessage());
                latch.countDown();
            }

            @Override
            public void onCompleted() {
                System.out.println("Flux terminé.");
                latch.countDown();
            }
        });
    }

    // -------------- handleGameUpdate() --------------

    /**
     * Méthode handleGameUpdate :
     *  - Switch sur update.getType()
     *  - Appeler handleNewRound, handleRoundResult ou handleGameEnd
     */
    private void handleGameUpdate(GameUpdate update) {
        switch (update.getType()) {
            case NEW_ROUND -> handleNewRound(update);
            case ROUND_RESULT -> handleRoundResult(update);
            case GAME_END -> handleGameEnd(update);
            default -> System.out.println("Update inconnue: " + update.getType());
        }
    }

    // -------------- handleNewRound() --------------

    /**
     * Méthode handleNewRound :
     *  - Afficher le numéro de manche
     *  - Afficher l’indice
     *  - Afficher la matrice actuelle
     *  - Créer un thread pour lire l’input utilisateur
     *  - Appeler submitGuess avec la proposition
     */
    private void handleNewRound(GameUpdate update) {
        currentRound = update.getRound();
        System.out.println();
        printSeparator();
        System.out.println("MANCHE " + currentRound);
        System.out.println("Indice : " + update.getHint());
        displayMatrix(update.getRowsList(), currentRound);

        Thread inputThread = new Thread(() -> {
            System.out.print("Votre proposition : ");
            String guess = scanner.nextLine();
            submitGuess(guess);
        });
        inputThread.setDaemon(true);
        inputThread.start();
    }

    // -------------- submitGuess() --------------

    /**
     * Méthode submitGuess :
     *  - Créer GuessRequest
     *  - Appeler blockingStub.submitGuess
     *  - Afficher si correct ou incorrect
     *  - Afficher le score actuel
     */
    private void submitGuess(String guess) {
        GuessRequest req = GuessRequest.newBuilder()
                .setSessionId(sessionId)
                .setRound(currentRound)
                .setGuess(guess)
                .build();

        GuessResponse resp = blockingStub.submitGuess(req);
        System.out.println(resp.getMessage());
        System.out.println("Votre score actuel : " + resp.getScore());
    }

    // -------------- handleRoundResult() --------------

    /**
     * Méthode handleRoundResult :
     *  - Afficher le mot révélé
     *  - Afficher si trouvé et par qui
     *  - Afficher les scores actuels
     */
    private void handleRoundResult(GameUpdate update) {
        System.out.println();
        System.out.println("----- FIN DE LA MANCHE " + update.getRound() + " -----");
        if (!update.getWord().isEmpty()) {
            System.out.println("Mot : " + update.getWord());
        }

        List<String> winners = update.getWinnersList();
        if (winners.isEmpty()) {
            System.out.println("Personne n'a trouvé le mot.");
        } else {
            System.out.println("Gagnant(s) : " + String.join(", ", winners));
        }

        displayScores(update.getScoresList());
    }

    // -------------- handleGameEnd() --------------

    /**
     * Méthode handleGameEnd :
     *  - Afficher le classement final
     *  - Afficher les médailles
     *  - Terminer le programme
     */
    private void handleGameEnd(GameUpdate update) {
        System.out.println();
        System.out.println("===== FIN DU JEU =====");
        displayScores(update.getScoresList());
        System.out.println("Merci d'avoir joué, " + pseudo + " !");
    }

    // -------------- Méthodes d’affichage --------------

    /**
     * displayMatrix : afficher la matrice formatée.
     */
    private void displayMatrix(List<String> rows, int round) {
        System.out.println();
        System.out.println("Matrice (manche " + round + ") :");
        for (int i = 0; i < rows.size(); i++) {
            String row = rows.get(i);
            // ajout d'espaces entre les caractères pour mieux voir
            String spaced = StringUtils.join(row.split(""), " ");
            System.out.printf("%2d | %s%n", i + 1, spaced);
        }
    }

    /**
     * printSeparator : afficher avec des bordures.
     */
    private void printSeparator() {
        System.out.println("------------------------------------------");
    }

    /**
     * displayScores : afficher les scores de tous les joueurs.
     */
    private void displayScores(List<PlayerScore> scores) {
        System.out.println();
        System.out.println("CLASSEMENT :");
        int rank = 1;
        for (PlayerScore ps : scores) {
            String medal = switch (rank) {
                case 1 -> "🥇";
                case 2 -> "🥈";
                case 3 -> "🥉";
                default -> " ";
            };
            System.out.printf("%2d. %-15s %3d pts %s%n",
                    rank, ps.getPseudo(), ps.getScore(), medal);
            rank++;
        }
    }

    // -------------- main() du client --------------

    public static void main(String[] args) throws InterruptedException {
        WordGuessClient client = new WordGuessClient("localhost", 50051);
        try {
            client.play();
        } finally {
            client.shutdown();
        }
    }
}
