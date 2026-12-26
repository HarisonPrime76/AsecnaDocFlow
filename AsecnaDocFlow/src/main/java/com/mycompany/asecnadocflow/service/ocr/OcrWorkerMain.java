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
import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;

public final class OcrWorkerMain {

    private record ArgumentsWorker(File document, File sortie) {}

    private OcrWorkerMain() {}

    public static void main(String[] args) {
        Optional<ArgumentsWorker> parsed = parserArguments(args);
        if (parsed.isEmpty()) {
            System.exit(2);
            return;
        }

        ArgumentsWorker config = parsed.get();
        try {
            OcrService.ResultatOcrDocument doc =
                    OcrService.getInstance().analyserDocumentComplet(config.document());
            ecrireResultat(config.sortie(), doc);
            System.exit(0);
        } catch (Throwable t) {
            t.printStackTrace(System.err);
            System.exit(1);
        }
    }

    private static Optional<ArgumentsWorker> parserArguments(String[] args) {
        if (args == null || args.length < 2 || args[0].isBlank() || args[1].isBlank()) {
            return Optional.empty();
        }
        return Optional.of(new ArgumentsWorker(new File(args[0]), new File(args[1])));
    }

    private static void ecrireResultat(File cible, OcrService.ResultatOcrDocument doc) throws Exception {
        try (DataOutputStream out = new DataOutputStream(
                new BufferedOutputStream(new FileOutputStream(cible)))) {
            ecrireStringUtf8(out, doc != null ? doc.texteGlobal() : "");

            var lignes = (doc != null) ? doc.lignesTableau() : java.util.List.<String[]>of();
            out.writeInt(lignes.size());
            for (String[] col : lignes) {
                String[] colonnesSures = (col != null) ? col : new String[0];
                out.writeInt(colonnesSures.length);
                for (String cellule : Arrays.stream(colonnesSures)
                        .map(c -> Objects.requireNonNullElse(c, ""))
                        .toList()) {
                    ecrireStringUtf8(out, cellule);
                }
            }
        }
    }

    private static void ecrireStringUtf8(DataOutputStream out, String valeur) throws Exception {
        byte[] bytes = valeur.getBytes(StandardCharsets.UTF_8);
        out.writeInt(bytes.length);
        out.write(bytes);
    }
}
