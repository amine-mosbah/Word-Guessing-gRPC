package com.wordguess.grpc.server;

import io.grpc.Server;
import io.grpc.ServerBuilder;

import java.io.IOException;

/**
 * Classe principale du serveur WordGuessServer.
 */
public class WordGuessServer {

    private Server server;
    private static final int PORT = 50051;

    /**
     * Démarrer le serveur gRPC.
     */
    public void start() throws IOException {
        server = ServerBuilder.forPort(PORT)
                .addService(new WordGuessServiceImpl())
                .build()
                .start();

        System.out.println("Serveur gRPC démarré sur le port " + PORT);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("Arrêt du serveur gRPC...");
            WordGuessServer.this.stop();
            System.out.println("Serveur arrêté.");
        }));
    }

    /**
     * Arrêter le serveur.
     */
    public void stop() {
        if (server != null) {
            server.shutdown();
        }
    }

    /**
     * Attendre jusqu'à l'arrêt.
     */
    public void blockUntilShutdown() throws InterruptedException {
        if (server != null) {
            server.awaitTermination();
        }
    }

    /**
     * Point d'entrée.
     */
    public static void main(String[] args) throws IOException, InterruptedException {
        WordGuessServer server = new WordGuessServer();
        server.start();
        server.blockUntilShutdown();
    }
}
