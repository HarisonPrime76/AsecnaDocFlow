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
import com.mycompany.asecnadocflow.util.DateUtil;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import java.awt.Color;
import java.io.File;
import java.io.IOException;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

public class PdfExportService {

    private static final DecimalFormat FORMAT_PRIX = creerFormateurPrix();

    private static DecimalFormat creerFormateurPrix() {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.FRANCE);
        symbols.setGroupingSeparator(' ');
        symbols.setDecimalSeparator('.');
        return new DecimalFormat("#,##0.00", symbols);
    }

    public void genererFicheReceptionFacture(List<Product> articles, File fichierDestination) throws IOException {
        if (articles == null || articles.isEmpty()) {
            throw new IllegalArgumentException("Aucun article à exporter pour cette facture.");
        }

        Product entete = articles.get(0);

        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);

            PDType1Font fontBold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            PDType1Font fontRegular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);

            float margin = 50;
            float pageWidth = page.getMediaBox().getWidth();
            float tableWidth = pageWidth - 2 * margin;
            float y = page.getMediaBox().getHeight() - margin;

            PDPageContentStream cs = new PDPageContentStream(document, page);

            try {
                // --- En-tête bleu ASECNA ---
                cs.setNonStrokingColor(new Color(0, 99, 177));
                cs.addRect(margin, y - 45, tableWidth, 45);
                cs.fill();

                cs.beginText();
                cs.setNonStrokingColor(Color.WHITE);
                cs.setFont(fontBold, 16);
                cs.newLineAtOffset(margin + 15, y - 28);
                cs.showText("ASECNA DOCFLOW - FICHE DE RECEPTION");
                cs.endText();

                y -= 75;

                // --- Informations générales de la facture ---
                cs.setNonStrokingColor(Color.DARK_GRAY);
                y = ecrireLigneInfo(cs, fontBold, fontRegular, margin, y, "N° Facture :", nettoyerTexte(entete.getNumFacture()));
                y = ecrireLigneInfo(cs, fontBold, fontRegular, margin, y, "Fournisseur :", nettoyerTexte(entete.getFournisseur()));
                y = ecrireLigneInfo(cs, fontBold, fontRegular, margin, y, "Date de réception :", DateUtil.formatFr(entete.getDateReception()));
                y = ecrireLigneInfo(cs, fontBold, fontRegular, margin, y, "Lieu de réception :", nettoyerTexte(entete.getLieuReception()));
                y = ecrireLigneInfo(cs, fontBold, fontRegular, margin, y, "Nombre d'articles :", String.valueOf(articles.size()));

                y -= 20;

                // --- En-tête du tableau ---
                y = dessinerEnteteTableau(cs, fontBold, margin, y, tableWidth);

                // --- Lignes de tous les articles ---
                double totalGeneral = 0.0;
                float rowHeight = 26;

                for (int i = 0; i < articles.size(); i++) {
                    Product item = articles.get(i);
                    totalGeneral += item.getPrixTotal();

                    // Saut de page automatique si on atteint le bas de la feuille
                    if (y - rowHeight < 110) {
                        ecrirePiedDePage(cs, fontRegular, margin, document.getNumberOfPages());
                        cs.close();

                        page = new PDPage(PDRectangle.A4);
                        document.addPage(page);
                        cs = new PDPageContentStream(document, page);
                        y = page.getMediaBox().getHeight() - margin;
                        y = dessinerEnteteTableau(cs, fontBold, margin, y, tableWidth);
                    }

                    // Fond alterné léger pour la lisibilité
                    if (i % 2 == 1) {
                        cs.setNonStrokingColor(new Color(248, 250, 252));
                        cs.addRect(margin, y - rowHeight, tableWidth, rowHeight);
                        cs.fill();
                    }

                    cs.setStrokingColor(new Color(203, 213, 225));
                    cs.addRect(margin, y - rowHeight, tableWidth, rowHeight);
                    cs.stroke();

                    cs.setNonStrokingColor(Color.BLACK);
                    cs.setFont(fontRegular, 9.5f);
                    ecrireTexte(cs, margin + 8, y - 17, tronquer(nettoyerTexte(item.getDesignation()), 42));
                    ecrireTexte(cs, margin + 260, y - 17, String.valueOf(item.getQuantite()));
                    ecrireTexte(cs, margin + 315, y - 17, FORMAT_PRIX.format(item.getPrixUnitaire()) + " Ar");

                    cs.setFont(fontBold, 9.5f);
                    ecrireTexte(cs, margin + 410, y - 17, FORMAT_PRIX.format(item.getPrixTotal()) + " Ar");

                    y -= rowHeight;
                }

                // --- Ligne du Total Général ---
                cs.setNonStrokingColor(new Color(226, 232, 240));
                cs.addRect(margin, y - 30, tableWidth, 30);
                cs.fill();

                cs.setStrokingColor(new Color(148, 163, 184));
                cs.addRect(margin, y - 30, tableWidth, 30);
                cs.stroke();

                cs.setNonStrokingColor(new Color(0, 99, 177));
                cs.setFont(fontBold, 11);
                ecrireTexte(cs, margin + 240, y - 19, "TOTAL GENERAL :");
                ecrireTexte(cs, margin + 395, y - 19, FORMAT_PRIX.format(totalGeneral) + " Ar");

                y -= 65;

                // --- Zone de signature ---
                cs.setNonStrokingColor(Color.BLACK);
                cs.setFont(fontBold, 10);
                ecrireTexte(cs, margin, y, "Le Responsable de Réception");
                ecrireTexte(cs, pageWidth - margin - 140, y, "Cachet et Signature");

                ecrirePiedDePage(cs, fontRegular, margin, document.getNumberOfPages());
            } finally {
                cs.close();
            }

            document.save(fichierDestination);
        }
    }

    private float dessinerEnteteTableau(PDPageContentStream cs, PDType1Font fontBold, float margin, float y, float tableWidth) throws IOException {
        cs.setNonStrokingColor(new Color(241, 245, 249));
        cs.addRect(margin, y - 25, tableWidth, 25);
        cs.fill();

        cs.setStrokingColor(new Color(203, 213, 225));
        cs.addRect(margin, y - 25, tableWidth, 25);
        cs.stroke();

        cs.setNonStrokingColor(Color.BLACK);
        cs.setFont(fontBold, 10);
        ecrireTexte(cs, margin + 8, y - 17, "Designation");
        ecrireTexte(cs, margin + 260, y - 17, "Qte");
        ecrireTexte(cs, margin + 315, y - 17, "Prix Unitaire");
        ecrireTexte(cs, margin + 410, y - 17, "Prix Total");
        return y - 25;
    }

    private void ecrirePiedDePage(PDPageContentStream cs, PDType1Font fontRegular, float margin, int numPage) throws IOException {
        cs.setFont(fontRegular, 8);
        cs.setNonStrokingColor(Color.GRAY);
        ecrireTexte(cs, margin, 35, "Document généré automatiquement par ASECNA DocFlow le "
                + DateUtil.formatFr(LocalDate.now()) + "  -  Page " + numPage);
    }

    private float ecrireLigneInfo(PDPageContentStream cs, PDType1Font fontBold, PDType1Font fontRegular,
                                  float x, float y, String label, String valeur) throws IOException {
        cs.setFont(fontBold, 11);
        ecrireTexte(cs, x, y, label);
        cs.setFont(fontRegular, 11);
        ecrireTexte(cs, x + 135, y, valeur);
        return y - 19;
    }

    private void ecrireTexte(PDPageContentStream cs, float x, float y, String texte) throws IOException {
        cs.beginText();
        cs.newLineAtOffset(x, y);
        cs.showText(texte);
        cs.endText();
    }

    private String nettoyerTexte(String texte) {
        if (texte == null) return "-";
        return texte.replace('\u00A0', ' ').replace('\u202F', ' ').trim();
    }

    private String tronquer(String texte, int maxLen) {
        return texte.length() > maxLen ? texte.substring(0, maxLen - 3) + "..." : texte;
    }
}
