/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.mycompany.asecnadocflow.service;

/**
 *
 * @author Ivan Elric
 */

import com.mycompany.asecnadocflow.model.Product;

import java.util.Locale;
import java.util.Objects;
import java.util.stream.Stream;

public sealed interface FiltreRecherche
        permits FiltreRecherche.Tous,
                FiltreRecherche.AnomaliesOcr,
                FiltreRecherche.ParMotCle {

    record Tous() implements FiltreRecherche {}

    record AnomaliesOcr() implements FiltreRecherche {}

    record ParMotCle(String motCle, String categorie) implements FiltreRecherche {
        public ParMotCle {
            motCle = Objects.requireNonNullElse(motCle, "").strip().toLowerCase(Locale.ROOT);
            categorie = Objects.requireNonNullElse(categorie, "Tout");
        }
    }

    static FiltreRecherche depuisSaisie(String saisieBrute, String categorie) {
        String propre = Objects.requireNonNullElse(saisieBrute, "").strip();
        if (propre.isEmpty()) {
            return new Tous();
        }
        if ("__ANOMALIES_OCR__".equals(propre)) {
            return new AnomaliesOcr();
        }
        return new ParMotCle(propre, categorie);
    }

    static boolean correspond(Product p, FiltreRecherche filtre) {
        return switch (filtre) {
            case Tous t -> true;
            case AnomaliesOcr a -> ProductService.contientAnomalieOcr(p);
            case ParMotCle pmc -> switch (pmc.categorie()) {
                case "N° Facture" -> contient(p.getNumFacture(), pmc.motCle());
                case "Désignation" -> contient(p.getDesignation(), pmc.motCle());
                case "Références" -> contient(p.getReference(), pmc.motCle());
                case "Origine" -> contient(p.getOrigine(), pmc.motCle());
                default -> Stream.of(
                        p.getNumFacture(), p.getDesignation(),
                        p.getReference(), p.getOrigine()
                ).anyMatch(val -> contient(val, pmc.motCle()));
            };
        };
    }

    private static boolean contient(String valeur, String motCleMinuscule) {
        return valeur != null && valeur.toLowerCase(Locale.ROOT).contains(motCleMinuscule);
    }
}
