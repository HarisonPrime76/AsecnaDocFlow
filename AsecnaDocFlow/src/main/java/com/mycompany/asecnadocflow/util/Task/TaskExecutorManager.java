/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.mycompany.asecnadocflow.util.Task;


import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

/**
 *
 * @author Ivan Elric
 */

public final class TaskExecutorManager {

    public sealed interface TypeExecutor permits TypeExecutor.IoVirtuel, TypeExecutor.NatifUnique {
        record IoVirtuel() implements TypeExecutor {}
        record NatifUnique() implements TypeExecutor {}
    }

    public sealed interface StatutSoumission permits StatutSoumission.Soumise, StatutSoumission.Rejetee {
        record Soumise(TypeExecutor type) implements StatutSoumission {}
        record Rejetee(String raison) implements StatutSoumission {}
    }

    private static final ExecutorService VIRTUAL_IO_EXECUTOR =
            Executors.newVirtualThreadPerTaskExecutor();

    private static final ExecutorService HEAVY_NATIVE_EXECUTOR =
            Executors.newSingleThreadExecutor(r -> {
                Thread t = new Thread(r, "ASECNA-Native-OCR-Worker");
                t.setDaemon(true);
                return t;
            });

    private static final AtomicBoolean ARRET_DEMANDE = new AtomicBoolean(false);

    private TaskExecutorManager() {}

    public static StatutSoumission executer(TypeExecutor type, Runnable tache) {
        Objects.requireNonNull(type, "type ne peut pas être null");
        Objects.requireNonNull(tache, "tache ne peut pas être null");

        if (ARRET_DEMANDE.get()) {
            return new StatutSoumission.Rejetee("Exécuteur en cours d'arrêt.");
        }

        try {
            switch (type) {
                case TypeExecutor.IoVirtuel io -> VIRTUAL_IO_EXECUTOR.submit(tache);
                case TypeExecutor.NatifUnique natif -> HEAVY_NATIVE_EXECUTOR.submit(tache);
            }
            return new StatutSoumission.Soumise(type);
        } catch (RejectedExecutionException ex) {
            return new StatutSoumission.Rejetee("Tâche refusée : pool déjà fermé.");
        }
    }

    public static StatutSoumission executerTacheOcr(Runnable tache) {
        return executer(new TypeExecutor.NatifUnique(), tache);
    }

    public static StatutSoumission executerTacheIO(Runnable tache) {
        return executer(new TypeExecutor.IoVirtuel(), tache);
    }

    public static <T> CompletableFuture<T> executerAsync(Supplier<T> tacheIO) {
        Objects.requireNonNull(tacheIO, "tacheIO ne peut pas être null");
        if (ARRET_DEMANDE.get()) {
            return CompletableFuture.failedFuture(new CancellationException("Application en cours de fermeture."));
        }
        try {
            return CompletableFuture.supplyAsync(tacheIO, VIRTUAL_IO_EXECUTOR);
        } catch (RejectedExecutionException ex) {
            return CompletableFuture.failedFuture(ex);
        }
    }

    public static Executor getIoExecutor() {
        return VIRTUAL_IO_EXECUTOR;
    }

    public static void verifierNonAnnule() {
        if (Thread.currentThread().isInterrupted()) {
            throw new CancellationException("Tâche annulée par l'utilisateur.");
        }
    }

    public static void shutdownAll() {
        if (!ARRET_DEMANDE.compareAndSet(false, true)) {
            return;
        }
        fermerProprement(VIRTUAL_IO_EXECUTOR);
        fermerProprement(HEAVY_NATIVE_EXECUTOR);
    }

    private static void fermerProprement(ExecutorService executor) {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(800, TimeUnit.MILLISECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
