/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.mycompany.asecnadocflow.controller;

/**
 *
 * @author Ivan Elric
 */

import com.mycompany.asecnadocflow.model.Product;
import com.mycompany.asecnadocflow.service.ProductService;
import com.mycompany.asecnadocflow.util.Task.QueryCacheManager;
import com.mycompany.asecnadocflow.util.TableColumnUtil;
import com.mycompany.asecnadocflow.util.modals.PdfExportModal;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import org.kordamp.ikonli.javafx.FontIcon;

import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;

public class DashboardController {

    private static final long TTL_CACHE_MS = 30_000L;
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final NumberFormat MONTANT_FORMATTER = NumberFormat.getInstance(Locale.FRANCE);

    @FXML private Label statMontantTotalLabel;
    @FXML private Label statTotalFacturesLabel;
    @FXML private Label statTotalArticlesLabel;
    @FXML private HBox ocrAlertBanner;
    @FXML private Label ocrAlertTitleLabel;
    @FXML private Label titreRecentsLabel;
    @FXML private VBox listeRecentsContainer;
    @FXML private Label titreAnciensLabel;
    @FXML private VBox listeAnciensContainer;

    private final ProductService productService = new ProductService();
    private final AtomicInteger refreshSeq = new AtomicInteger(0);
    private MainLayoutController mainController;

    private record SnapshotDashboard(
            long montantTotal,
            int nbFactures,
            int nbArticles,
            int anomalies,
            List<Product> bordereauxGroupes
    ) {
        SnapshotDashboard {
            bordereauxGroupes = (bordereauxGroupes == null) ? List.of() : List.copyOf(bordereauxGroupes);
        }
    }

    public void setMainController(MainLayoutController mainController) {
        this.mainController = mainController;
    }

    @FXML
    public void initialize() {
        rafraichirStatistiques();
    }

    public void rafraichirStatistiques() {
        int ticket = refreshSeq.incrementAndGet();

        QueryCacheManager
                .getOrLoadAsync("dashboard:snapshot", TTL_CACHE_MS, () -> new SnapshotDashboard(
                        productService.calculerMontantGlobal(),
                        productService.compterFacturesDistinctes(),
                        productService.compterTotal(""),
                        productService.compterAnomaliesOcr(),
                        productService.listerDernieresFactures(100)
                ))
                .thenAcceptAsync(snap -> {
                    if (ticket != refreshSeq.get() || snap == null) return;
                    statMontantTotalLabel.setText(TableColumnUtil.formaterMontant(snap.montantTotal()));
                    statTotalFacturesLabel.setText(snap.nbFactures() + (snap.nbFactures() > 1 ? " Factures" : " Facture"));
                    statTotalArticlesLabel.setText(snap.nbArticles() + (snap.nbArticles() > 1 ? " articles au total" : " article au total"));
                    chargerHistoriqueGroupe(snap.bordereauxGroupes());

                    if (ocrAlertBanner != null) {
                        boolean afficher = snap.anomalies() > 0;
                        ocrAlertBanner.setVisible(afficher);
                        ocrAlertBanner.setManaged(afficher);
                        if (afficher) {
                            ocrAlertTitleLabel.setText(snap.anomalies() + (snap.anomalies() > 1
                                    ? " produits scannés nécessitent une vérification"
                                    : " produit scanné nécessite une vérification"));
                        }
                    }
                }, Platform::runLater)
                .exceptionally(ex -> {
                    ex.printStackTrace();
                    return null;
                });
    }

    private void chargerHistoriqueGroupe(List<Product> bordereaux) {
        if (listeRecentsContainer == null || listeAnciensContainer == null) return;

        List<Product> recents = bordereaux.stream().filter(Product::isEstRecent).toList();
        List<Product> anciens = bordereaux.stream().filter(b -> !b.isEstRecent()).toList();

        titreRecentsLabel.setText("Récents (" + recents.size() + ")");
        titreAnciensLabel.setText("Plus anciens (" + anciens.size() + ")");

        remplirSection(listeRecentsContainer, recents, "Aucun bordereau enregistré au cours du dernier mois.");
        remplirSection(listeAnciensContainer, anciens, "Aucun bordereau datant de plus d'un mois.");
    }

    private void remplirSection(VBox container, List<Product> items, String messageVide) {
        if (items.isEmpty()) {
            Label empty = new Label(messageVide);
            empty.setStyle("-fx-text-fill: #94A3B8; -fx-font-size: 12px; -fx-padding: 6 4 6 4;");
            container.getChildren().setAll(empty);
            return;
        }
        container.getChildren().setAll(items.stream().map(this::creerCarteFactureHistorique).toList());
    }

    private HBox creerCarteFactureHistorique(Product bordereau) {
        HBox row = new HBox(12);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("history-row");
        row.setOnMouseClicked(e -> {
            if (mainController != null && bordereau.getNumFacture() != null) {
                mainController.ouvrirFacturesAvecRecherche(bordereau.getNumFacture());
            }
        });

        Label numBadge = new Label(Objects.requireNonNullElse(bordereau.getNumFacture(), "N/A"));
        numBadge.getStyleClass().add("invoice-pill");

        String titre = (bordereau.getDesignation() != null && !bordereau.getDesignation().isBlank())
                ? bordereau.getDesignation()
                : Objects.requireNonNullElse(bordereau.getReference(), "");
        Label titreLabel = new Label(titre);
        titreLabel.setStyle("-fx-text-fill: #1E293B; -fx-font-size: 12.5px;");
        titreLabel.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(titreLabel, Priority.ALWAYS);

        String dateStr = (bordereau.getDateBordereau() != null)
                ? bordereau.getDateBordereau().format(DATE_FORMATTER) : "";
        Label dateLabel = new Label(dateStr);
        dateLabel.setStyle("-fx-text-fill: #64748B; -fx-font-size: 11.5px;");

        Label montantLabel = new Label(MONTANT_FORMATTER.format(bordereau.getPrixTotal()) + " Ar");
        montantLabel.setStyle("-fx-text-fill: #0F172A; -fx-font-size: 13px; -fx-min-width: 90px; -fx-alignment: CENTER-RIGHT;");

        row.getChildren().addAll(creerIconeTypeDocument(bordereau), numBadge, titreLabel, dateLabel, montantLabel);
        return row;
    }

    private FontIcon creerIconeTypeDocument(Product p) {
        FontIcon icon = new FontIcon();
        icon.setIconSize(16);
        switch (Objects.requireNonNullElse(p.getSourceType(), "MANUEL").toUpperCase(Locale.ROOT)) {
            case "PDF" -> {
                icon.setIconLiteral("fas-file-pdf");
                icon.setIconColor(Color.web("#EF4444"));
            }
            case "IMAGE" -> {
                icon.setIconLiteral("fas-file-image");
                icon.setIconColor(Color.web("#0063B1"));
            }
            default -> {
                icon.setIconLiteral("fas-keyboard");
                icon.setIconColor(Color.web("#10B981"));
            }
        }
        return icon;
    }

    @FXML
    private void allerVerifierAnomalies() {
        if (mainController != null) mainController.ouvrirFacturesAvecRecherche("__ANOMALIES_OCR__");
    }

    @FXML
    private void allerAuxFactures() {
        if (mainController != null) mainController.ouvrirFactures();
    }

    @FXML
    public void handleOuvrirAjoutDocument() {
        if (mainController != null) mainController.ouvrirAjoutDocument();
    }

    @FXML
    private void allerAjouterFacture() {
        handleOuvrirAjoutDocument();
    }

    @FXML
    private void allerExporterPdf() {
        PdfExportModal.ouvrirModalExport(statMontantTotalLabel, null);
    }
}
