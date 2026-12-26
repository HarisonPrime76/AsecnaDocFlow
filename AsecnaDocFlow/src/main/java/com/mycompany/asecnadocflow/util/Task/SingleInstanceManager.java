/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.mycompany.asecnadocflow.util.Task;

/**
 *
 * @author Ivan Elric
 */

import javafx.application.Platform;
import javafx.stage.Stage;

import java.io.File;
import java.io.RandomAccessFile;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.Files;
import java.nio.file.Path;

public final class SingleInstanceManager {

    private static final int PORT_VERROU = 54321;
    private static FileLock fileLock;
    private static FileChannel fileChannel;
    private static ServerSocket serverSocket;

    private SingleInstanceManager() {}

    /**
     * Tente de verrouiller l'application.
     * @return true si c'est la première instance, false si l'application tourne déjà (et lui envoie le focus).
     */
    public static boolean acquerirVerrou(Stage primaryStage) {
        try {
            Path dir = Path.of(System.getProperty("user.home"), ".asecnadocflow");
            Files.createDirectories(dir);
            File lockFile = dir.resolve("app.lock").toFile();

            RandomAccessFile raf = new RandomAccessFile(lockFile, "rw");
            fileChannel = raf.getChannel();
            fileLock = fileChannel.tryLock();

            if (fileLock == null) {
                // Une instance est déjà ouverte : on lui demande de s'afficher au premier plan
                notifierInstanceExistante();
                return false;
            }

            // Première instance : on écoute les futures tentatives d'ouverture sur localhost
            demarrerEcouteurFocus(primaryStage);
            return true;

        } catch (Exception e) {
            notifierInstanceExistante();
            return false;
        }
    }

    private static void notifierInstanceExistante() {
        try (Socket socket = new Socket(InetAddress.getLoopbackAddress(), PORT_VERROU)) {
            socket.getOutputStream().write("FOCUS".getBytes());
            socket.getOutputStream().flush();
        } catch (Exception ignored) {}
    }

    private static void demarrerEcouteurFocus(Stage stage) {
        Thread.ofVirtual().name("ASECNA-SingleInstance-Listener").start(() -> {
            try {
                serverSocket = new ServerSocket(PORT_VERROU, 5, InetAddress.getLoopbackAddress());
                while (!serverSocket.isClosed()) {
                    try (Socket client = serverSocket.accept()) {
                        Platform.runLater(() -> {
                            if (stage != null) {
                                if (stage.isIconified()) {
                                    stage.setIconified(false);
                                }
                                stage.show();
                                stage.toFront();
                                stage.requestFocus();
                            }
                        });
                    }
                }
            } catch (Exception ignored) {}
        });
    }

    /**
     * Libère proprement le verrou à la fermeture de l'application.
     */
    public static void libererVerrou() {
        try {
            if (serverSocket != null && !serverSocket.isClosed()) serverSocket.close();
            if (fileLock != null && fileLock.isValid()) fileLock.release();
            if (fileChannel != null && fileChannel.isOpen()) fileChannel.close();
        } catch (Exception ignored) {}
    }
}
