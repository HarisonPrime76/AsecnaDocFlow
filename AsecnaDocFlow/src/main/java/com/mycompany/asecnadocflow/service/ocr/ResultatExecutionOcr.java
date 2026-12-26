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
import java.util.Objects;

public sealed interface ResultatExecutionOcr
        permits ResultatExecutionOcr.Succes,
                ResultatExecutionOcr.Annule,
                ResultatExecutionOcr.Echec {

    record Succes(OcrService.ResultatOcrDocument document) implements ResultatExecutionOcr {
        public Succes {
            Objects.requireNonNull(document, "Le document OCR ne peut pas être null");
        }
    }

    record Annule() implements ResultatExecutionOcr {}

    record Echec(String raison) implements ResultatExecutionOcr {
        public Echec {
            raison = Objects.requireNonNullElse(raison, "Impossible d'analyser ce document.");
        }
    }
}
