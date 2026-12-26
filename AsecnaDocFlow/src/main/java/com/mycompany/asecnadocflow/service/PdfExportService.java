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
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

import java.awt.Color;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class PdfExportService {

    private static final float MARGIN_LEFT = 45f;
    private static final float MARGIN_RIGHT = 45f;
    private static final float PAGE_WIDTH = PDRectangle.A4.getWidth();
    private static final float PAGE_HEIGHT = PDRectangle.A4.getHeight();
    private static final float CONTENT_WIDTH = PAGE_WIDTH - MARGIN_LEFT - MARGIN_RIGHT;
    private static final String DESTINATAIRE = "Monsieur LE CHARGE DE MAINTENACE IRE ET INFORMATIQUE";

    private static final Color COULEUR_ENTETE_TABLE = new Color(224, 224, 224);
    private static final Color COULEUR_BORDURE = new Color(110, 110, 110);
    private static final Color COULEUR_TEXTE_GRIS = new Color(65, 65, 65);
    private static final DecimalFormat FORMAT_MONTANT = creerFormatMontant();

    private static final String[] UNITES = {
        "", "un", "deux", "trois", "quatre", "cinq", "six", "sept", "huit", "neuf",
        "dix", "onze", "douze", "treize", "quatorze", "quinze", "seize", "dix-sept", "dix-huit", "dix-neuf"
    };
    private static final String[] DIZAINES = {
        "", "", "vingt", "trente", "quarante", "cinquante", "soixante", "soixante", "quatre-vingt", "quatre-vingt"
    };

    private record EntetePdf(
            String numFacture,
            String dateBordereau,
            String origine,
            String reference,
            String observation,
            String poids,
            String colisage
    ) {
        static EntetePdf depuis(Product p) {
            return new EntetePdf(
                    valeurOuDefaut(p.getNumFacture(), "N/A"),
                    DateUtil.formatFr(p.getDateBordereau()),
                    valeurOuDefaut(p.getOrigine(), "N/A"),
                    valeurOuDefaut(p.getReference(), "N/A"),
                    valeurOuDefaut(p.getObservation(), "N/A"),
                    valeurOuDefaut(p.getPoids(), "N/A"),
                    valeurOuDefaut(p.getColisage(), "N/A")
            );
        }
    }

    private static DecimalFormat creerFormatMontant() {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.FRANCE);
        symbols.setGroupingSeparator(' ');
        symbols.setDecimalSeparator(',');
        return new DecimalFormat("#,##0.##", symbols);
    }

    public void genererFicheReceptionFacture(List<Product> articles, File fichierSortie) throws IOException {
        if (articles == null || articles.isEmpty()) {
            throw new IllegalArgumentException("La liste des articles de la facture est vide.");
        }

        List<Product> lignes = List.copyOf(articles);
        EntetePdf entete = EntetePdf.depuis(lignes.getFirst());

        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);

            PDFont fontRegular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDFont fontBold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);

            try (PDPageContentStream cs = new PDPageContentStream(document, page)) {
                float y = PAGE_HEIGHT - 45f;

                dessinerLogoAsecna(document, cs, MARGIN_LEFT + 55f, y - 42f, 42f, 42f);
                float yGauche = y - 56f;
                ecrireTexteCentre(cs, fontBold, 7.5f, Color.BLACK, "REPRESENTATION DE MADAGASCAR B.P 46", MARGIN_LEFT + 76f, yGauche);
                ecrireTexteCentre(cs, fontBold, 7.5f, Color.BLACK, "IVATO - AEROPORT", MARGIN_LEFT + 76f, yGauche - 10f);
                ecrireTexteCentre(cs, fontBold, 7.5f, COULEUR_TEXTE_GRIS, "DGRP/MA/ACC", MARGIN_LEFT + 76f, yGauche - 22f);
                ecrireTexteCentre(cs, fontRegular, 8.5f, COULEUR_TEXTE_GRIS, "Unité Transit et Gestion de Stocks", MARGIN_LEFT + 76f, yGauche - 34f);

                float xDroite = MARGIN_LEFT + 255f;
                float yDroite = y - 10f;
                ecrireTexteCentre(cs, fontBold, 8.5f, Color.BLACK, "BORDEREAU D'EXPEDITION DE MATERIEL", xDroite + 110f, yDroite);
                ecrireTexteCentre(cs, fontBold, 8.5f, Color.BLACK, "A TITRE GRATUIT", xDroite + 110f, yDroite - 11f);
                ecrireTexte(cs, fontBold, 10.5f, Color.BLACK, "FACTURE N° " + entete.numFacture(), xDroite + 18f, yDroite - 33f);
                ecrireTexte(cs, fontRegular, 8.5f, COULEUR_TEXTE_GRIS, DESTINATAIRE, xDroite + 18f, yDroite - 53f);
                ecrireTexte(cs, fontRegular, 8.5f, COULEUR_TEXTE_GRIS, "S/C Monsieur LE REPRESENTANT DE L'ASECNA B. P.", xDroite + 18f, yDroite - 64f);
                ecrireTexte(cs, fontRegular, 8.5f, COULEUR_TEXTE_GRIS, "46 IVATO AEROPORT", xDroite + 18f, yDroite - 75f);

                y = (yDroite - 75f) - 36f;
                ecrireTexte(cs, fontBold, 9f, Color.BLACK, "Date bordereau:", MARGIN_LEFT, y);
                ecrireTexte(cs, fontRegular, 9f, COULEUR_TEXTE_GRIS, entete.dateBordereau(), MARGIN_LEFT + 82f, y);
                ecrireTexte(cs, fontBold, 9f, Color.BLACK, "Origine:", xDroite + 42f, y);
                ecrireTexte(cs, fontRegular, 9f, COULEUR_TEXTE_GRIS, entete.origine().toUpperCase(Locale.ROOT), xDroite + 84f, y);

                y -= 16f;
                ecrireTexte(cs, fontBold, 9f, Color.BLACK, "Références:", MARGIN_LEFT, y);
                ecrireTexte(cs, fontRegular, 9f, COULEUR_TEXTE_GRIS, entete.reference().toUpperCase(Locale.ROOT), MARGIN_LEFT + 82f, y);

                y -= 24f;
                float col1W = CONTENT_WIDTH * 0.58f;
                float col2W = CONTENT_WIDTH * 0.10f;
                float col3W = CONTENT_WIDTH * 0.15f;
                float col4W = CONTENT_WIDTH * 0.17f;
                float rowHeight = 22f;

                cs.setNonStrokingColor(COULEUR_ENTETE_TABLE);
                cs.addRect(MARGIN_LEFT, y - rowHeight, CONTENT_WIDTH, rowHeight);
                cs.fill();
                dessinerBorduresLigneTableau(cs, MARGIN_LEFT, y, rowHeight, col1W, col2W, col3W, col4W);

                float textYHeader = y - 14.5f;
                ecrireTexteCentre(cs, fontBold, 9f, Color.BLACK, "Désignation", MARGIN_LEFT + col1W / 2f, textYHeader);
                ecrireTexteCentre(cs, fontBold, 9f, Color.BLACK, "Qté", MARGIN_LEFT + col1W + col2W / 2f, textYHeader);
                ecrireTexteCentre(cs, fontBold, 9f, Color.BLACK, "P U", MARGIN_LEFT + col1W + col2W + col3W / 2f, textYHeader);
                ecrireTexteCentre(cs, fontBold, 9f, Color.BLACK, "Prix total", MARGIN_LEFT + col1W + col2W + col3W + col4W / 2f, textYHeader);

                y -= rowHeight;
                long grandTotal = 0L;
                for (Product p : lignes) {
                    dessinerBorduresLigneTableau(cs, MARGIN_LEFT, y, rowHeight, col1W, col2W, col3W, col4W);
                    float textY = y - 14.5f;
                    ecrireTexte(cs, fontRegular, 8.5f, COULEUR_TEXTE_GRIS,
                            tronquerTexte(fontRegular, 8.5f, p.getDesignation(), col1W - 12f), MARGIN_LEFT + 6f, textY);
                    ecrireTexteDroite(cs, fontRegular, 8.5f, COULEUR_TEXTE_GRIS,
                            String.valueOf(p.getQuantite()), MARGIN_LEFT + col1W + col2W - 6f, textY);
                    ecrireTexteDroite(cs, fontRegular, 8.5f, COULEUR_TEXTE_GRIS,
                            FORMAT_MONTANT.format(p.getPrixUnitaire()) + " Ar", MARGIN_LEFT + col1W + col2W + col3W - 6f, textY);
                    ecrireTexteDroite(cs, fontRegular, 8.5f, COULEUR_TEXTE_GRIS,
                            FORMAT_MONTANT.format(p.getPrixTotal()) + " Ar", MARGIN_LEFT + CONTENT_WIDTH - 6f, textY);
                    grandTotal += p.getPrixTotal();
                    y -= rowHeight;
                }

                y -= 18f;
                ecrireTexteDroite(cs, fontBold, 9.5f, Color.BLACK,
                        "Total arrêté à la somme de " + convertirNombreEnLettres(grandTotal) + " Ariary",
                        MARGIN_LEFT + CONTENT_WIDTH, y);

                y -= 24f;
                float boxObsHeight = 24f;
                cs.setStrokingColor(COULEUR_BORDURE);
                cs.setLineWidth(0.7f);
                cs.addRect(MARGIN_LEFT, y - boxObsHeight, CONTENT_WIDTH, boxObsHeight);
                cs.stroke();

                ecrireTexte(cs, fontBold, 9f, Color.BLACK, "Observation :", MARGIN_LEFT + 6f, y - 15.5f);
                if (!entete.observation().isEmpty()) {
                    ecrireTexte(cs, fontRegular, 8.5f, COULEUR_TEXTE_GRIS,
                            tronquerTexte(fontRegular, 8.5f, entete.observation().toUpperCase(Locale.ROOT), CONTENT_WIDTH - 85f),
                            MARGIN_LEFT + 76f, y - 15.5f);
                }

                y -= (boxObsHeight + 24f);
                float xValCol = MARGIN_LEFT + 68f;
                ecrireTexte(cs, fontBold, 8.5f, Color.BLACK, "Transport :", MARGIN_LEFT + 6f, y);
                ecrireTexte(cs, fontRegular, 8.5f, COULEUR_TEXTE_GRIS, "REMISE DIRECTE", xValCol, y);
                ecrireTexte(cs, fontRegular, 8.5f, COULEUR_TEXTE_GRIS, "Ivato le,  " + entete.dateBordereau(), xDroite + 45f, y);

                y -= 16f;
                ecrireTexte(cs, fontBold, 8.5f, Color.BLACK, "Poids :", MARGIN_LEFT + 6f, y);
                ecrireTexte(cs, fontRegular, 8.5f, COULEUR_TEXTE_GRIS, entete.poids(), xValCol, y);

                y -= 16f;
                ecrireTexte(cs, fontBold, 8.5f, Color.BLACK, "Colisage :", MARGIN_LEFT + 6f, y);
                ecrireTexte(cs, fontRegular, 8.5f, COULEUR_TEXTE_GRIS, entete.colisage(), xValCol, y);
                ecrireTexte(cs, fontBold, 8.5f, Color.BLACK, "Le Chef Unité TGS", xDroite + 52f, y);

                y -= 22f;
                ecrireTexte(cs, fontBold, 8.5f, Color.BLACK, "Reçu le :", MARGIN_LEFT + 6f, y);

                y -= 18f;
                ecrireTexte(cs, fontBold, 8.5f, Color.BLACK, "à :", MARGIN_LEFT + 6f, y);

                cs.setStrokingColor(COULEUR_BORDURE);
                cs.moveTo(xDroite + 42f, y + 3f);
                cs.lineTo(xDroite + 145f, y + 3f);
                cs.stroke();
                ecrireTexte(cs, fontRegular, 8f, COULEUR_TEXTE_GRIS, "RAHENINTSOA YVES", xDroite + 48f, y - 9f);

                ecrireTexte(cs, fontRegular, 8f, COULEUR_TEXTE_GRIS, "DGRP/MA/ACC/TGS", MARGIN_LEFT, 42f);
                ecrireTexteDroite(cs, fontRegular, 8f, COULEUR_TEXTE_GRIS, "Page 1 sur 1", MARGIN_LEFT + CONTENT_WIDTH, 42f);
            }

            document.save(fichierSortie);
        }
    }

    private void dessinerLogoAsecna(PDDocument doc, PDPageContentStream cs, float x, float y, float w, float h) {
        try (InputStream is = getClass().getResourceAsStream("/com/mycompany/asecnadocflow/Asset/logo-asecna-2022.png")) {
            if (is != null) {
                PDImageXObject logo = PDImageXObject.createFromByteArray(doc, is.readAllBytes(), "logo-asecna");
                cs.drawImage(logo, x, y, w, h);
            }
        } catch (Exception ignored) {}
    }

    private void dessinerBorduresLigneTableau(PDPageContentStream cs, float x, float yTop, float height,
                                              float w1, float w2, float w3, float w4) throws IOException {
        cs.setStrokingColor(COULEUR_BORDURE);
        cs.setLineWidth(0.7f);
        float yBottom = yTop - height;
        cs.addRect(x, yBottom, w1 + w2 + w3 + w4, height);
        cs.stroke();

        float x1 = x + w1;
        float x2 = x1 + w2;
        float x3 = x2 + w3;
        cs.moveTo(x1, yTop); cs.lineTo(x1, yBottom);
        cs.moveTo(x2, yTop); cs.lineTo(x2, yBottom);
        cs.moveTo(x3, yTop); cs.lineTo(x3, yBottom);
        cs.stroke();
    }

    private void ecrireTexte(PDPageContentStream cs, PDFont font, float size, Color color, String text, float x, float y) throws IOException {
        cs.beginText();
        cs.setFont(font, size);
        cs.setNonStrokingColor(color);
        cs.newLineAtOffset(x, y);
        cs.showText(Objects.requireNonNullElse(text, ""));
        cs.endText();
    }

    private void ecrireTexteCentre(PDPageContentStream cs, PDFont font, float size, Color color, String text, float centerX, float y) throws IOException {
        String safe = Objects.requireNonNullElse(text, "");
        float textWidth = font.getStringWidth(safe) / 1000f * size;
        ecrireTexte(cs, font, size, color, safe, centerX - (textWidth / 2f), y);
    }

    private void ecrireTexteDroite(PDPageContentStream cs, PDFont font, float size, Color color, String text, float rightX, float y) throws IOException {
        String safe = Objects.requireNonNullElse(text, "");
        float textWidth = font.getStringWidth(safe) / 1000f * size;
        ecrireTexte(cs, font, size, color, safe, rightX - textWidth, y);
    }

    private String tronquerTexte(PDFont font, float size, String text, float maxWidth) throws IOException {
        if (text == null) return "";
        if (font.getStringWidth(text) / 1000f * size <= maxWidth) return text;
        for (int i = text.length() - 1; i > 0; i--) {
            String sub = text.substring(0, i) + "...";
            if (font.getStringWidth(sub) / 1000f * size <= maxWidth) return sub;
        }
        return text;
    }

    private static String valeurOuDefaut(String val, String defaut) {
        return (val != null && !val.isBlank()) ? val.strip() : defaut;
    }

    public static String convertirNombreEnLettres(long nombre) {
        if (nombre == 0) return "zéro";
        if (nombre < 0) return "moins " + convertirNombreEnLettres(-nombre);

        StringBuilder sb = new StringBuilder();
        if (nombre >= 1_000_000_000) {
            long milliards = nombre / 1_000_000_000;
            sb.append(convertirMoinsDeMille((int) milliards)).append(milliards > 1 ? " milliards " : " milliard ");
            nombre %= 1_000_000_000;
        }
        if (nombre >= 1_000_000) {
            long millions = nombre / 1_000_000;
            sb.append(convertirMoinsDeMille((int) millions)).append(millions > 1 ? " millions " : " million ");
            nombre %= 1_000_000;
        }
        if (nombre >= 1_000) {
            long milliers = nombre / 1_000;
            sb.append(milliers == 1 ? "mille " : convertirMoinsDeMille((int) milliers) + " mille ");
            nombre %= 1_000;
        }
        if (nombre > 0) sb.append(convertirMoinsDeMille((int) nombre));
        return sb.toString().strip().replaceAll("\\s+", " ");
    }

    private static String convertirMoinsDeMille(int n) {
        StringBuilder sb = new StringBuilder();
        int centaines = n / 100;
        int reste = n % 100;

        if (centaines > 0) {
            sb.append(centaines == 1 ? "cent" : UNITES[centaines] + (reste == 0 ? " cents" : " cent"));
            if (reste > 0) sb.append(' ');
        }
        if (reste > 0) {
            if (reste < 20) {
                sb.append(UNITES[reste]);
            } else {
                int d = reste / 10;
                int u = reste % 10;
                if (d == 7 || d == 9) {
                    sb.append(DIZAINES[d]).append('-').append(UNITES[10 + u]);
                } else {
                    sb.append(DIZAINES[d]);
                    if (u == 1 && d != 8) sb.append(" et un");
                    else if (u > 0) sb.append('-').append(UNITES[u]);
                    else if (d == 8) sb.append('s');
                }
            }
        }
        return sb.toString();
    }
}
