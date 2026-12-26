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
import java.util.List;

public class Bordereau {
    private int id;
    private String numFacture;
    private LocalDate dateBordereau;
    private String reference;
    private String origine;
    private boolean isOcr;
    private List<Product> produits = List.of();
    private String sourceType;

    public Bordereau(int id, String numFacture, LocalDate dateBordereau, String reference,
                     String origine, boolean isOcr, String sourceType) {
        this.id = id;
        this.numFacture = numFacture;
        this.dateBordereau = dateBordereau;
        this.reference = reference;
        this.origine = origine;
        this.isOcr = isOcr;
        this.sourceType = (sourceType != null && !sourceType.isBlank()) ? sourceType : (isOcr ? "IMAGE" : "MANUEL");
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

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

    public List<Product> getProduits() { return produits; }
    public void setProduits(List<Product> produits) {
        this.produits = (produits == null) ? List.of() : List.copyOf(produits);
    }

    public int getMontantTotalBordereau() {
        return produits.stream().mapToInt(Product::getPrixTotal).sum();
    }

    public String getSourceType() {
        return sourceType != null ? sourceType : (isOcr ? "IMAGE" : "MANUEL");
    }

    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
}
