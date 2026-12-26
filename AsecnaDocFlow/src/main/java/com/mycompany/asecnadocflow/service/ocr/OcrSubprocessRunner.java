/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.mycompany.asecnadocflow.service.ocr;

/**
 *
 * @author Ivan Elric
 */

import com.mycompany.asecnadocflow.service.OcrService;
import com.mycompany.asecnadocflow.util.Task.MemoryManager;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

public final class OcrSubprocessRunner {

    private static final AtomicReference<Process> PROCESSUS_ACTIF = new AtomicReference<>();

    private OcrSubprocessRunner() {}

    public static ResultatExecutionOcr executer(File fichierDocument) {
        if (fichierDocument == null || !fichierDocument.exists()) {
            return new ResultatExecutionOcr.Echec("Le fichier sélectionné est introuvable.");
        }

        annulerEnCours();

        Path sortieBinaire = null;
        Process process = null;
        try {
            sortieBinaire = Files.createTempFile("asecna_ocr_res_", ".bin");
            List<String> commande = List.of(
                    resoudreJavaExecutable(),
                    "-Xmx384m",
                    "-XX:TieredStopAtLevel=1",
                    "-Dfile.encoding=UTF-8",
                    "-cp", resoudreClassPath(),
                    OcrWorkerMain.class.getName(),
                    fichierDocument.getAbsolutePath(),
                    sortieBinaire.toAbsolutePath().toString()
            );

            ProcessBuilder pb = new ProcessBuilder(commande);
            pb.redirectErrorStream(true);
            pb.redirectOutput(ProcessBuilder.Redirect.DISCARD);

            process = pb.start();
            PROCESSUS_ACTIF.set(process);

            int exitCode = process.waitFor();
            if (Thread.currentThread().isInterrupted()) {
                return new ResultatExecutionOcr.Annule();
            }
            if (exitCode != 0 || Files.notExists(sortieBinaire) || Files.size(sortieBinaire) == 0) {
                return new ResultatExecutionOcr.Echec("Échec du processus OCR (code " + exitCode + ").");
            }
            return new ResultatExecutionOcr.Succes(lireResultat(sortieBinaire.toFile()));
        } catch (InterruptedException e) {
            tuerProcessus(process);
            Thread.currentThread().interrupt();
            return new ResultatExecutionOcr.Annule();
        } catch (Throwable t) {
            return new ResultatExecutionOcr.Echec(t.getMessage());
        } finally {
            if (process != null) {
                PROCESSUS_ACTIF.compareAndSet(process, null);
                tuerProcessus(process);
            }
            if (sortieBinaire != null) {
                try {
                    Files.deleteIfExists(sortieBinaire);
                } catch (Exception ignored) {}
            }
            MemoryManager.libererApresTacheLourde();
        }
    }

    public static void annulerEnCours() {
        tuerProcessus(PROCESSUS_ACTIF.getAndSet(null));
    }

    private static void tuerProcessus(Process process) {
        if (process == null) {
            return;
        }
        try {
            process.descendants().forEach(ProcessHandle::destroyForcibly);
        } catch (Throwable ignored) {}
        try {
            if (process.isAlive()) {
                process.destroyForcibly();
            }
        } catch (Throwable ignored) {}
    }

    private static Optional<Path> dossierInstallation() {
        return ProcessHandle.current().info().command()
                .filter(cmd -> !cmd.isBlank())
                .map(cmd -> Path.of(cmd).toAbsolutePath().getParent());
    }

    private static String resoudreJavaExecutable() {
        Optional<Path> depuisJavaHome = Optional.ofNullable(System.getProperty("java.home"))
                .filter(h -> !h.isBlank())
                .map(h -> Path.of(h, "bin", "java.exe"));

        Optional<Path> depuisJpackage = dossierInstallation()
                .map(parent -> parent.resolve("runtime").resolve("bin").resolve("java.exe"));

        return Stream.of(depuisJavaHome, depuisJpackage)
                .flatMap(Optional::stream)
                .filter(Files::exists)
                .map(Path::toString)
                .findFirst()
                .orElse("java");
    }

    private static String resoudreClassPath() {
        String cp = System.getProperty("java.class.path", "");
        if (!cp.isBlank()) {
            return cp;
        }
        return dossierInstallation()
                .map(parent -> parent.resolve("app"))
                .filter(Files::isDirectory)
                .map(dir -> dir.toAbsolutePath() + File.separator + "*")
                .orElse("");
    }

    private static OcrService.ResultatOcrDocument lireResultat(File source) throws Exception {
        try (DataInputStream in = new DataInputStream(
                new BufferedInputStream(new FileInputStream(source)))) {
            String texteGlobal = lireStringUtf8(in);
            int nbLignes = in.readInt();
            List<String[]> lignes = new ArrayList<>(Math.max(0, nbLignes));
            for (int i = 0; i < nbLignes; i++) {
                int nbCols = in.readInt();
                String[] cols = new String[nbCols];
                for (int j = 0; j < nbCols; j++) {
                    cols[j] = lireStringUtf8(in);
                }
                lignes.add(cols);
            }
            return new OcrService.ResultatOcrDocument(texteGlobal, List.copyOf(lignes));
        }
    }

    private static String lireStringUtf8(DataInputStream in) throws Exception {
        int len = in.readInt();
        return new String(in.readNBytes(len), StandardCharsets.UTF_8);
    }
}
