/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.mycompany.asecnadocflow.util.Task;

/**
 *
 * @author Ivan Elric
 */


import org.bytedeco.javacpp.Pointer;

import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.ref.Cleaner;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;

public final class MemoryManager {

    private static final List<String> PREFIXES_TEMPORAIRES = List.of(
            "asecna_scan_",
            "asecna_raw_",
            "asecna_ocr_res_"
    );
    private static final long AGE_MAX_TEMP_MS = 3_600_000L;
    private static final AtomicBoolean PURGE_NATIVE_EN_COURS = new AtomicBoolean(false);

    public sealed interface ModePortee permits ModePortee.Legere, ModePortee.Lourde {
        record Legere() implements ModePortee {}
        record Lourde() implements ModePortee {}
    }

    public record RapportNettoyage(int ressourcesFermees, int imagesLiberees, boolean purgeNativeEffectuee) {}

    private static final Cleaner CLEANER = Cleaner.create(r -> {
        Thread t = new Thread(r, "ASECNA-Memory-Cleaner");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });

    private MemoryManager() {}

    public static final class MemoryScope implements AutoCloseable {
        private final Object verrou = new Object();
        private final AtomicBoolean ferme = new AtomicBoolean(false);
        private final List<AutoCloseable> ressources = new ArrayList<>();
        private final List<BufferedImage> images = new ArrayList<>();
        private final ModePortee mode;

        private MemoryScope(ModePortee mode) {
            this.mode = Objects.requireNonNull(mode, "mode ne peut pas être null");
        }

        public <T extends AutoCloseable> T track(T ressource) {
            if (ressource == null) {
                return null;
            }
            boolean dejaFerme;
            synchronized (verrou) {
                dejaFerme = ferme.get();
                if (!dejaFerme) {
                    ressources.add(ressource);
                }
            }
            if (dejaFerme) {
                fermerSilencieusement(ressource);
            }
            return ressource;
        }

        public BufferedImage track(BufferedImage image) {
            if (image == null) {
                return null;
            }
            boolean dejaFerme;
            synchronized (verrou) {
                dejaFerme = ferme.get();
                if (!dejaFerme) {
                    images.add(image);
                }
            }
            if (dejaFerme) {
                libererImage(image);
            }
            return image;
        }

        public RapportNettoyage fermerAvecRapport() {
            if (!ferme.compareAndSet(false, true)) {
                return new RapportNettoyage(0, 0, false);
            }

            List<BufferedImage> imagesAFermer;
            List<AutoCloseable> ressourcesAFermer;
            synchronized (verrou) {
                imagesAFermer = List.copyOf(images);
                ressourcesAFermer = List.copyOf(ressources);
                images.clear();
                ressources.clear();
            }

            for (int i = imagesAFermer.size() - 1; i >= 0; i--) {
                libererImage(imagesAFermer.get(i));
            }
            for (int i = ressourcesAFermer.size() - 1; i >= 0; i--) {
                fermerSilencieusement(ressourcesAFermer.get(i));
            }

            boolean purgeNative = switch (mode) {
                case ModePortee.Legere l -> false;
                case ModePortee.Lourde h -> {
                    libererApresTacheLourde();
                    yield true;
                }
            };
            return new RapportNettoyage(ressourcesAFermer.size(), imagesAFermer.size(), purgeNative);
        }

        @Override
        public void close() {
            fermerAvecRapport();
        }
    }

    public static MemoryScope openScope() {
        return new MemoryScope(new ModePortee.Legere());
    }

    public static MemoryScope openHeavyScope() {
        return new MemoryScope(new ModePortee.Lourde());
    }

    public static Cleaner.Cleanable register(Object owner, Runnable cleanupAction) {
        Objects.requireNonNull(owner, "owner ne peut pas être null");
        Objects.requireNonNull(cleanupAction, "cleanupAction ne peut pas être null");
        return CLEANER.register(owner, cleanupAction);
    }

    public static void libererImage(BufferedImage image) {
        if (image != null) {
            try {
                image.flush();
            } catch (Throwable ignored) {}
        }
    }

    public static void fermerSilencieusement(AutoCloseable... ressources) {
        if (ressources == null) {
            return;
        }
        for (AutoCloseable r : ressources) {
            if (r != null) {
                try {
                    r.close();
                } catch (Throwable ignored) {}
            }
        }
    }

    public static void libererApresTacheLourde() {
        if (!PURGE_NATIVE_EN_COURS.compareAndSet(false, true)) {
            return;
        }
        try {
            Pointer.deallocateReferences();
        } catch (Throwable ignored) {
        } finally {
            PURGE_NATIVE_EN_COURS.set(false);
        }
    }

    public static void nettoyerFichiersTemporairesAnciens() {
        try {
            Path tempDir = Path.of(System.getProperty("java.io.tmpdir"));
            long seuilMs = System.currentTimeMillis() - AGE_MAX_TEMP_MS;
            try (Stream<Path> stream = Files.list(tempDir)) {
                stream.filter(MemoryManager::estFichierTemporaireAsecna)
                        .map(Path::toFile)
                        .filter(f -> f.isFile() && f.lastModified() < seuilMs)
                        .forEach(File::delete);
            }
        } catch (Throwable ignored) {}
    }

    private static boolean estFichierTemporaireAsecna(Path chemin) {
        String nom = chemin.getFileName().toString();
        return PREFIXES_TEMPORAIRES.stream().anyMatch(nom::startsWith);
    }
}
