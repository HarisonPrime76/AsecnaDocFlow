/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.mycompany.asecnadocflow.util.modals;

/**
 *
 * @author Ivan Elric
 */

import com.mycompany.asecnadocflow.model.Product;
import com.mycompany.asecnadocflow.service.PdfExportService;
import com.mycompany.asecnadocflow.service.ProductService;
import com.mycompany.asecnadocflow.util.AlertUtil;
import com.mycompany.asecnadocflow.util.Task.MemoryManager;
import com.mycompany.asecnadocflow.util.TableColumnUtil;
import com.mycompany.asecnadocflow.util.Task.TaskExecutorManager;
import com.mycompany.asecnadocflow.service.pdfService.ResultatExportPdf;
import io.github.palexdev.materialfx.controls.MFXButton;
import io.github.palexdev.materialfx.controls.MFXComboBox;
import io.github.palexdev.materialfx.dialogs.MFXStageDialog;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Objects;

public class PdfExportModal {

    public static void ouvrirModalExport(Node ownerNode, String facturePreselection) {
        ProductService productService = new ProductService();
        List<String> numeros = productService.listerNumerosFactures();

        if (numeros.isEmpty()) {
            AlertUtil.showError(ownerNode, "Aucune facture", "Aucune facture n'est enregistrée dans la base de données.");
            return;
        }

        VBox contenu = new VBox(12);
        contenu.setPadding(new Insets(10, 0, 10, 0));
        contenu.setPrefWidth(380);

        MFXComboBox<String> combo = new MFXComboBox<>(FXCollections.observableArrayList(numeros));
        combo.setFloatingText("Numéro de facture");
        combo.setMaxWidth(Double.MAX_VALUE);
        combo.getStyleClass().add("mfx-custom-field");

        if (facturePreselection != null && numeros.contains(facturePreselection)) {
            combo.selectItem(facturePreselection);
        } else {
            combo.selectFirst();
        }

        Label info = new Label();
        info.setStyle("-fx-text-fill: #0063B1; -fx-font-weight: bold; -fx-font-size: 12.5px;");

        Runnable majApercu = () -> {
            String num = combo.getSelectedItem();
            if (num != null) {
                List<Product> lignes = productService.listerParFacture(num);
                long total = lignes.stream().mapToLong(Product::getPrixTotal).sum();
                info.setText(lignes.size() + " article(s) — Total : " + TableColumnUtil.formaterMontant(total));
            }
        };
        majApercu.run();
        combo.selectedItemProperty().addListener((obs, o, n) -> majApercu.run());

        contenu.getChildren().addAll(combo, info);

        MFXButton btnAnnuler = new MFXButton("Annuler");
        btnAnnuler.getStyleClass().add("secondary-btn");

        MFXButton btnExporter = new MFXButton("Exporter en PDF");
        btnExporter.getStyleClass().add("btn-primary");

        MFXStageDialog dialog = AlertUtil.creerModaleCard(
                ownerNode, "fas-file-pdf", "#0063B1", "Exporter un bordereau PDF", contenu, btnAnnuler, btnExporter
        );

        btnAnnuler.setOnAction(e -> dialog.close());
        btnExporter.setOnAction(e -> {
            String choix = combo.getSelectedItem();
            dialog.close();
            if (choix != null) {
                Platform.runLater(() -> genererEtOuvrirPdf(ownerNode, productService, choix));
            }
        });

        AlertUtil.afficherAvecFlou(ownerNode, dialog);
    }

    private static void genererEtOuvrirPdf(Node ownerNode, ProductService productService, String numFacture) {
        List<Product> articles = List.copyOf(productService.listerParFacture(numFacture));
        if (articles.isEmpty()) {
            AlertUtil.showError(ownerNode, "Erreur", "Aucun article trouvé pour la facture " + numFacture);
            return;
        }

        FileChooser fc = new FileChooser();
        fc.setTitle("Enregistrer le bordereau PDF");
        fc.setInitialFileName("Facture_" + numFacture.replaceAll("[^a-zA-Z0-9\\-]", "_") + ".pdf");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Fichier PDF", "*.pdf"));

        File fichier = fc.showSaveDialog(ownerNode.getScene().getWindow());
        if (fichier == null) return;

               TaskExecutorManager
                .<ResultatExportPdf>executerAsync(() -> {
                    try (MemoryManager.MemoryScope scope = MemoryManager.openScope()) {
                        new PdfExportService().genererFicheReceptionFacture(articles, fichier);
                        return new ResultatExportPdf.Succes(fichier);
                    } catch (Throwable t) {
                        return new ResultatExportPdf.Echec(
                                t.getClass().getSimpleName() + " : " + Objects.requireNonNullElse(t.getMessage(), "sans détail")
                        );
                    }
                })
                .thenAcceptAsync(resultat -> {
                    switch (resultat) {
                        case ResultatExportPdf.Succes s -> {
                            AlertUtil.showInfo(ownerNode, "Export PDF réussi",
                                    "La facture " + numFacture + " a été exportée en PDF.");
                            if (Desktop.isDesktopSupported()) {
                                try {
                                    Desktop.getDesktop().open(s.fichier());
                                } catch (IOException ignored) {}
                            }
                        }
                        case ResultatExportPdf.Echec e ->
                            AlertUtil.showError(ownerNode, "Erreur PDF",
                                    "Impossible de générer le fichier PDF (" + e.detailTechnique() + ").");
                    }
                }, Platform::runLater);

    }
}