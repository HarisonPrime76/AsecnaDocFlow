/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.mycompany.asecnadocflow.service.ocr;

/**
 *
 * @author Ivan Elric
 */

import java.io.File;
import java.util.Objects;

public sealed interface ResultatScan
        permits ResultatScan.Succes,
                ResultatScan.Annule,
                ResultatScan.AucunScanner,
                ResultatScan.ErreurTechnique {

    record Succes(File fichier) implements ResultatScan {
        public Succes {
            Objects.requireNonNull(fichier, "Le fichier numérisé ne peut pas être null");
        }
    }

    record Annule() implements ResultatScan {}

    record AucunScanner(String message) implements ResultatScan {
        public AucunScanner {
            message = Objects.requireNonNullElse(
                    message,
                    "Aucune imprimante avec scanner WIA n'a été détectée."
            );
        }
    }

    record ErreurTechnique(String raison) implements ResultatScan {
        public ErreurTechnique {
            raison = Objects.requireNonNullElse(
                    raison,
                    "Impossible d'ouvrir l'interface de numérisation Windows."
            );
        }
    }
}
