/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.mycompany.asecnadocflow.service.ocr;

import com.mycompany.asecnadocflow.service.OcrService;
import com.mycompany.asecnadocflow.model.Product;
import com.mycompany.asecnadocflow.util.DateUtil;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 *
 * @author Ivan Elric
 */



public class InvoiceParserOcr {

    private static final DateTimeFormatter HEURE_FALLBACK = DateTimeFormatter.ofPattern("HHmmss");

    private static final Pattern PATTERN_NUM_FACTURE = Pattern.compile(
            "(?:N[°o]?\\s*(?:de\\s*)?)?FACTURE\\s*(?:N[°o]?|NUM[ÉE]RO|R[ÉE]F)?\\s*[:\\-#]?\\s*([A-Z0-9][A-Z0-9\\-_/]{1,30})",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern PATTERN_DATE = Pattern.compile(
            "(?:Date\\s*(?:bordereau|facture|[ée]mission|r[ée]ception)|Date|[ÉE]mis\\s*le|Ivato\\s*le)\\s*[:,\\-]?\\s*(\\d{1,2}[/\\-]\\d{1,2}[/\\-]\\d{2,4})",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern PATTERN_ORIGINE = Pattern.compile(
            "(?:Origine|Lieu\\s*(?:de\\s*r[ée]ception|d'arriv[ée]e)?|Destination|Agence|Site)\\s*[:\\-]?\\s*([A-ZÀ-Ÿ0-9\\-]+)",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern PATTERN_REFERENCE = Pattern.compile("R[ée]f[ée]rences\\s*[:\\-]?[ \\t]*([^\\r\\n]*)", Pattern.CASE_INSENSITIVE);
    private static final Pattern PATTERN_OBSERVATION = Pattern.compile("Observation\\s*[:\\-]?[ \\t]*([^\\r\\n]*?)(?:\\s*(?:Transport|Poids)|$)", Pattern.CASE_INSENSITIVE);
    private static final Pattern PATTERN_POIDS = Pattern.compile("Poids\\s*[:\\-]?[ \\t]*([^\\r\\n]*?)(?:\\s*(?:Ivato|Colisage|Le\\s*Chef)|$)", Pattern.CASE_INSENSITIVE);
    private static final Pattern PATTERN_COLISAGE = Pattern.compile("Colisage\\s*[:\\-]?[ \\t]*([^\\r\\n]*?)(?:\\s*(?:Le\\s*Chef|Re[çc]u)|$)", Pattern.CASE_INSENSITIVE);
    private static final Pattern PATTERN_DEBUT_TABLEAU = Pattern.compile("(?:Prix\\s*total|D[ée]signation|R[ée]f[ée]rences\\s*[:\\-]?[^\\r\\n]*)\\s*\\r?\\n", Pattern.CASE_INSENSITIVE);
    private static final Pattern PATTERN_FIN_TABLEAU = Pattern.compile("\\b(?:Total\\s*arr[ée]t[ée]?|Total\\s*(?:g[ée]n[ée]ral|TTC|HT)|Observation)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern PATTERN_NOUVEL_ARTICLE = Pattern.compile("^(?:\\d{4,6}|H\\.?\\s*N|[A-ZÀ-Ÿ]{3,})\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern PATTERN_LIGNE_COMPLETE = Pattern.compile(
            "^(.+?)(?:\\s+([0-9OoIl|+]{1,4}))?\\s+([0-9OoIlL.,\\s]{1,18}?)\\s*Ar\\s+([0-9OoIlLC.,\\s]{1,18}?)\\s*Ar\\s*$",
            Pattern.CASE_INSENSITIVE
    );

    private record EnteteBordereau(
            String numFacture,
            LocalDate dateBordereau,
            String origine,
            String reference,
            String observation,
            String poids,
            String colisage
    ) {}

    public List<Product> analyserFacture(OcrService.ResultatOcrDocument doc) {
        if (doc == null) return List.of();

        String texteNettoye = doc.texteGlobal().replace("\r\n", "\n");
        List<String[]> cellules = doc.lignesTableau();
        if (!cellules.isEmpty()) {
            EnteteBordereau entete = extraireEntete(texteNettoye);
            List<Product> articles = new ArrayList<>();

            for (String[] col : cellules) {
                if (col == null || col.length < 3) continue;
                String designation = nettoyerDesignation(col[0]);
                if (designation.length() < 3 || estLigneIgnorable(designation)) continue;

                int qte = parserQuantite(col[1]);
                int pu = convertirMontantEntier(col[2]);
                if (qte == 0 && pu == 0 && !PATTERN_NOUVEL_ARTICLE.matcher(designation).find()) continue;
                if (qte == 0 && !col[1].isBlank()) qte = 1;

                articles.add(creerProduitOcr(entete, designation, qte, pu));
            }
            if (!articles.isEmpty()) return List.copyOf(articles);
        }
        return analyserFacture(doc.texteGlobal());
    }

    public List<Product> analyserFacture(String texteBrut) {
        if (texteBrut == null || texteBrut.isBlank()) return List.of();

        String texteNettoye = texteBrut.replace("\r\n", "\n");
        EnteteBordereau entete = extraireEntete(texteNettoye);
        List<Product> articles = new ArrayList<>();

        String zoneTableau = extraireZoneTableau(texteNettoye);
        if (!zoneTableau.isBlank()) {
            for (String ligne : decouperLignesArticles(zoneTableau)) {
                Product p = analyserLigneArticle(ligne, entete);
                if (p != null) articles.add(p);
            }
        }
        return articles.isEmpty() ? List.of(creerProduitOcr(entete, "N/A", 0, 0)) : List.copyOf(articles);
    }

    private EnteteBordereau extraireEntete(String texte) {
        String num = extraireChamp(PATTERN_NUM_FACTURE, texte, "N/A");
        if ("N/A".equalsIgnoreCase(num)) {
            num = "N/A-" + LocalTime.now().format(HEURE_FALLBACK);
        }
        return new EnteteBordereau(
                num,
                DateUtil.parseFlexible(extraireChamp(PATTERN_DATE, texte, "N/A")),
                extraireChamp(PATTERN_ORIGINE, texte, "N/A"),
                nettoyerValeurEntete(extraireChamp(PATTERN_REFERENCE, texte, "N/A")),
                nettoyerValeurEntete(extraireChamp(PATTERN_OBSERVATION, texte, "N/A")),
                nettoyerValeurEntete(extraireChamp(PATTERN_POIDS, texte, "N/A")),
                nettoyerValeurEntete(extraireChamp(PATTERN_COLISAGE, texte, "N/A"))
        );
    }

    private int[] reconcilierValeursNumeriques(int qte, int pu, int totalLu) {
        if (pu > 0 && totalLu > 0 && qte * pu != totalLu) {
            if (totalLu % pu == 0) {
                qte = totalLu / pu;
            } else if (qte > 0 && totalLu % qte == 0) {
                pu = totalLu / qte;
            } else if (qte >= 10) {
                String sQte = String.valueOf(qte);
                int qteCorrigee = Integer.parseInt(sQte.substring(0, sQte.length() - 1));
                int puCorrige = Integer.parseInt(sQte.substring(sQte.length() - 1) + pu);
                if (qteCorrigee * puCorrige == totalLu) {
                    qte = qteCorrigee;
                    pu = puCorrige;
                }
            }
        } else if (qte > 0 && totalLu > 0 && pu == 0 && totalLu % qte == 0) {
            pu = totalLu / qte;
        }
        return new int[]{qte, pu};
    }

    private List<String> decouperLignesArticles(String zoneTableau) {
        List<String> resultat = new ArrayList<>();
        StringBuilder tampon = new StringBuilder();

        for (String ligneBrute : zoneTableau.split("\\r?\\n")) {
            String propre = ligneBrute.replaceAll("[|\\[\\]{}_~—–\\uFFFD]", " ").replaceAll("\\s+", " ").strip();
            if (propre.isEmpty() || estLigneIgnorable(propre)) continue;

            if (!tampon.isEmpty() && (tampon.toString().matches("(?i).*Ar\\s*$")
                    || (PATTERN_NOUVEL_ARTICLE.matcher(propre).find() && !tampon.toString().endsWith("(")))) {
                resultat.add(tampon.toString().strip());
                tampon.setLength(0);
            }
            if (!tampon.isEmpty()) tampon.append(' ');
            tampon.append(propre);

            if (propre.matches("(?i).*Ar\\s*$")) {
                resultat.add(tampon.toString().strip());
                tampon.setLength(0);
            }
        }
        if (!tampon.isEmpty()) resultat.add(tampon.toString().strip());
        return resultat;
    }

    private Product analyserLigneArticle(String ligne, EnteteBordereau entete) {
        Matcher m = PATTERN_LIGNE_COMPLETE.matcher(ligne);
        if (!m.find()) return null;

        String designation = nettoyerDesignation(m.group(1));
        if (designation.length() < 3 || estLigneIgnorable(designation)) return null;

        int[] corr = reconcilierValeursNumeriques(
                parserQuantite(m.group(2)),
                convertirMontantEntier(m.group(3)),
                convertirMontantEntier(m.group(4))
        );
        return creerProduitOcr(entete, designation, corr[0], corr[1]);
    }

    private String nettoyerDesignation(String brut) {
        return Objects.requireNonNullElse(brut, "")
                .replaceAll("^[^A-Za-z0-9À-Ÿ]+", "")
                .replaceAll("[^A-Za-z0-9À-Ÿ)\"'>]+$", "")
                .replaceFirst("^(\\d{4,6})([A-ZÀ-Ÿ])", "$1 $2")
                .replaceAll("([A-ZÀ-Ÿ]{3,})(\\d+[A-ZÀ-Ÿ]*)", "$1 $2")
                .replaceAll("\\s+", " ")
                .strip();
    }

    private String nettoyerValeurEntete(String valeur) {
        if (valeur == null || valeur.isBlank()) return "N/A";
        String propre = valeur.replaceAll("[|\\[\\]_]", " ").replaceAll("\\s+", " ").strip();
        return (propre.isEmpty()
                || propre.equalsIgnoreCase("Transport :")
                || propre.equalsIgnoreCase("Poids :")
                || propre.equalsIgnoreCase("Colisage :")
                || propre.equalsIgnoreCase("Désignation")) ? "N/A" : propre;
    }

    private boolean estLigneIgnorable(String texte) {
        String u = texte.strip().toUpperCase(Locale.ROOT);
        return u.contains("DESIGNATION") || u.contains("DÉSIGNATION") || u.contains("PRIX TOTAL")
                || u.contains("TOTAL ARR") || u.startsWith("TOTAL") || u.startsWith("SOUS-TOTAL")
                || u.startsWith("SOUS TOTAL") || u.startsWith("OBSERVATION") || u.startsWith("TRANSPORT")
                || u.startsWith("POIDS") || u.startsWith("COLISAGE") || u.startsWith("REÇU LE")
                || u.startsWith("LE CHEF") || u.equals("QTE") || u.equals("QTÉ") || u.equals("P U") || u.equals("PU");
    }
    private int parserQuantite(String qteBrute) {
        if (qteBrute == null || qteBrute.isBlank()) return 0;
        if ("+".equals(qteBrute)) return 1;
        String normalise = qteBrute.replace('O', '0').replace('o', '0')
                .replace('I', '1').replace('l', '1').replace('|', '1')
                .replaceAll("[^0-9]", "");
        if (normalise.isEmpty()) return 0;
        try {
            return Integer.parseInt(normalise);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private int convertirMontantEntier(String valeur) {
        if (valeur == null || valeur.isBlank()) return 0;
        try {
            String propre = valeur.replace('O', '0').replace('o', '0')
                    .replace('S', '5').replace('s', '5').replace('B', '8')
                    .replace('I', '1').replace('l', '1').replace('L', '1')
                    .replace("C", "").replaceAll("\\s+", "");

            if (propre.contains(",") && propre.contains(".")) {
                propre = propre.lastIndexOf(',') > propre.lastIndexOf('.')
                        ? propre.replace(".", "").replace(",", ".")
                        : propre.replace(",", "");
            } else if (propre.contains(",")) {
                propre = propre.indexOf(',') != propre.lastIndexOf(',')
                        ? propre.replace(",", "")
                        : propre.replace(",", ".");
            }
            propre = propre.replaceAll("[^0-9.]", "");
            return propre.isEmpty() ? 0 : (int) Math.round(Double.parseDouble(propre));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private String extraireZoneTableau(String texte) {
        Matcher debut = PATTERN_DEBUT_TABLEAU.matcher(texte);
        if (!debut.find()) return texte.strip();
        String sousTexte = texte.substring(debut.end());
        Matcher fin = PATTERN_FIN_TABLEAU.matcher(sousTexte);
        return (fin.find() ? sousTexte.substring(0, fin.start()) : sousTexte).strip();
    }

    private String extraireChamp(Pattern pattern, String texte, String defaut) {
        Matcher matcher = pattern.matcher(texte);
        if (matcher.find()) {
            String res = matcher.group(1).strip();
            return res.isEmpty() ? defaut : res;
        }
        return defaut;
    }

    private Product creerProduitOcr(EnteteBordereau e, String designation, int quantite, int prixUnitaire) {
        Product p = new Product(0, 0, designation, quantite, prixUnitaire, e.observation(), e.poids(), e.colisage());
        p.setNumFacture(e.numFacture());
        p.setDateBordereau(e.dateBordereau());
        p.setOrigine(e.origine());
        p.setReference(e.reference());
        p.setOcr(true);
        return p;
    }
}

