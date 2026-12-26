/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.mycompany.asecnadocflow.model;
/**
 *
 * @author Ivan Elric
 */

import java.time.LocalDate;

public class Product {
    private int id;
    private int bordereauId;
    private String designation;
    private int quantite;
    private int prixUnitaire;
    private int prixTotal;
    private String observation;
    private String poids;
    private String colisage;
    private String numFacture;
    private LocalDate dateBordereau;
    private String reference;
    private String origine;
    private boolean isOcr;
    private String sourceType = "MANUEL";
    private boolean estRecent = true;

    public Product() {}

    public Product(int id, int bordereauId, String designation, int quantite, int prixUnitaire,
                   String observation, String poids, String colisage) {
        this.id = id;
        this.bordereauId = bordereauId;
        this.designation = designation;
        this.quantite = quantite;
        this.prixUnitaire = prixUnitaire;
        this.prixTotal = quantite * prixUnitaire;
        this.observation = observation;
        this.poids = poids;
        this.colisage = colisage;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getBordereauId() { return bordereauId; }
    public void setBordereauId(int bordereauId) { this.bordereauId = bordereauId; }

    public String getDesignation() { return designation; }
    public void setDesignation(String designation) { this.designation = designation; }

    public int getQuantite() { return quantite; }
    public void setQuantite(int quantite) {
        this.quantite = quantite;
        this.prixTotal = this.quantite * this.prixUnitaire;
    }

    public int getPrixUnitaire() { return prixUnitaire; }
    public void setPrixUnitaire(int prixUnitaire) {
        this.prixUnitaire = prixUnitaire;
        this.prixTotal = this.quantite * this.prixUnitaire;
    }

    public int getPrixTotal() { return prixTotal; }
    public void setPrixTotal(int prixTotal) { this.prixTotal = prixTotal; }

    public String getObservation() { return observation; }
    public void setObservation(String observation) { this.observation = observation; }

    public String getPoids() { return poids; }
    public void setPoids(String poids) { this.poids = poids; }

    public String getColisage() { return colisage; }
    public void setColisage(String colisage) { this.colisage = colisage; }

    public String getNumFacture() { return numFacture; }
    public void setNumFacture(String numFacture) { this.numFacture = numFacture; }

    public LocalDate getDateBordereau() { return dateBordereau; }
    public void setDateBordereau(LocalDate dateBordereau) { this.dateBordereau = dateBordereau; }

    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }

    public String getOrigine() { return origine; }
    public void setOrigine(String origine) { this.origine = origine; }

    public boolean isOcr() { return isOcr; }
    public void setOcr(boolean ocr) { isOcr = ocr; }

    public String getSourceType() {
        return sourceType != null ? sourceType : (isOcr ? "IMAGE" : "MANUEL");
    }

    public void setSourceType(String sourceType) { this.sourceType = sourceType; }

    public boolean isEstRecent() { return estRecent; }
    public void setEstRecent(boolean estRecent) { this.estRecent = estRecent; }
}
