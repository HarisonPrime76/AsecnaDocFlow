/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.mycompany.asecnadocflow.service.pdfService;

/**
 *
 * @author Ivan Elric
 */

import java.io.File;
import java.util.Objects;

public sealed interface ResultatExportPdf
        permits ResultatExportPdf.Succes, ResultatExportPdf.Echec {

    record Succes(File fichier) implements ResultatExportPdf {
        public Succes {
            Objects.requireNonNull(fichier, "Le fichier PDF généré ne peut pas être null");
        }
    }

    record Echec(String detailTechnique) implements ResultatExportPdf {
        public Echec {
            detailTechnique = Objects.requireNonNullElse(detailTechnique, "Erreur inconnue");
        }
    }
}
