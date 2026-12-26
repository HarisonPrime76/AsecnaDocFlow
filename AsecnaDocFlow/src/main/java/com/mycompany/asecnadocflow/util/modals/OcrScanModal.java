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
import com.mycompany.asecnadocflow.service.ocr.InvoiceParserOcr;
import com.mycompany.asecnadocflow.service.OcrService;
import com.mycompany.asecnadocflow.service.ocr.OcrSubprocessRunner;
import com.mycompany.asecnadocflow.service.ocr.ResultatExecutionOcr;
import com.mycompany.asecnadocflow.util.AlertUtil;
import com.mycompany.asecnadocflow.util.Task.TaskExecutorManager;
import io.github.palexdev.materialfx.controls.MFXButton;
import io.github.palexdev.materialfx.dialogs.MFXStageDialog;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import org.kordamp.ikonli.javafx.FontIcon;

import java.io.File;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

public final class OcrScanModal {

    private OcrScanModal() {}

    public static void ouvrirModalOcr(Node ownerNode, Consumer<List<Product>> onManualCheck) {
        if (ownerNode == null || ownerNode.getScene() == null) {
            return;
        }
        Node racineFenetre = ownerNode.getScene().getRoot();
        InvoiceParserOcr parserService = new InvoiceParserOcr();
        AtomicReference<Task<ResultatExecutionOcr>> tacheActive = new AtomicReference<>();

        VBox content = new VBox(16);
        content.setAlignment(Pos.CENTER);
        content.setPadding(new Insets(10, 0, 10, 0));
        content.setPrefWidth(480);

        Label subtitle = new Label("Importez un bordereau PDF ou une photo de facture. L'algorithme redresse et extrait automatiquement les articles.");
        subtitle.setStyle("-fx-text-fill: #64748B; -fx-text-alignment: center; -fx-font-size: 12px;");
        subtitle.setWrapText(true);

        VBox dropZone = new VBox(10);
        dropZone.setAlignment(Pos.CENTER);
        dropZone.getStyleClass().add("ocr-dropzone");

        FontIcon uploadIcon = new FontIcon("fas-cloud-upload-alt");
        uploadIcon.setIconSize(34);
        uploadIcon.setIconColor(Color.web("#0063B1"));

        Label dropTitle = new Label("Déposez votre facture ici ou cliquez pour parcourir");
        dropTitle.setStyle("-fx-font-size: 13.5px; -fx-font-weight: bold; -fx-text-fill: #1E293B;");

        Label dropHint = new Label("Formats acceptés : PDF, PNG, JPG, JPEG");
        dropHint.setStyle("-fx-font-size: 11px; -fx-text-fill: #94A3B8;");
        dropZone.getChildren().addAll(uploadIcon, dropTitle, dropHint);

        Label statusLabel = new Label("");
        statusLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #E65100;");
        content.getChildren().addAll(subtitle, dropZone, statusLabel);

        MFXButton btnAnnuler = new MFXButton("Annuler");
        btnAnnuler.getStyleClass().add("secondary-btn");

        FontIcon folderIcon = new FontIcon("fas-folder-open");
        folderIcon.setIconSize(14);
        folderIcon.setIconColor(Color.WHITE);

        MFXButton btnParcourir = new MFXButton(" Parcourir");
        btnParcourir.setGraphic(folderIcon);
        btnParcourir.getStyleClass().add("btn-primary");

        MFXStageDialog dialog = AlertUtil.creerModaleCard(
                racineFenetre, "fas-expand", "#0063B1", "Numérisation OCR de Document", content, btnAnnuler, btnParcourir
        );
        if (dialog == null) {
            return;
        }

        Runnable reactiverControles = () -> {
            dropZone.setDisable(false);
            btnParcourir.setDisable(false);
        };

        Consumer<File> lancerAnalyse = fichier -> {
            if (fichier == null) {
                return;
            }
            String nom = fichier.getName().toLowerCase(Locale.ROOT);
            if (!nom.endsWith(".pdf") && !nom.endsWith(".png") && !nom.endsWith(".jpg") && !nom.endsWith(".jpeg")) {
                statusLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #EF4444;");
                statusLabel.setText("Format non supporté. Utilisez PDF, PNG ou JPG.");
                return;
            }

            dropZone.setDisable(true);
            btnParcourir.setDisable(true);
            statusLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #E65100;");
            statusLabel.setText("Analyse OCR en cours sur « " + fichier.getName() + " »...");

            Task<ResultatExecutionOcr> ocrTask = new Task<>() {
                @Override
                protected ResultatExecutionOcr call() {
                    return OcrSubprocessRunner.executer(fichier);
                }
            };
            tacheActive.set(ocrTask);

            ocrTask.setOnSucceeded(e -> {
                tacheActive.compareAndSet(ocrTask, null);
                reactiverControles.run();

                ResultatExecutionOcr execution = ocrTask.getValue();
                if (execution == null) {
                    return;
                }
                switch (execution) {
                    case ResultatExecutionOcr.Succes s -> {
                        OcrService.ResultatOcrDocument doc = s.document();
                        if (doc.texteGlobal().isBlank() && doc.lignesTableau().isEmpty()) {
                            statusLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #EF4444;");
                            statusLabel.setText("Aucun texte lisible n'a pu être extrait.");
                            return;
                        }

                        List<Product> articles = List.copyOf(parserService.analyserFacture(doc));
                        boolean aucunArticleValide = articles.size() == 1
                                && "N/A".equalsIgnoreCase(articles.getFirst().getDesignation());
                        dialog.close();

                        Platform.runLater(() -> {
                            AlertUtil.showInfo(
                                    racineFenetre,
                                    aucunArticleValide ? "Scan partiel" : "Scan OCR réussi",
                                    aucunArticleValide
                                            ? "En-tête extrait. Complétez la désignation dans le formulaire."
                                            : articles.size() + " article(s) détecté(s) pour vérification."
                            );
                            if (onManualCheck != null) {
                                onManualCheck.accept(articles);
                            }
                        });
                    }
                    case ResultatExecutionOcr.Annule a -> {
                        statusLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #64748B;");
                        statusLabel.setText("Analyse OCR annulée.");
                    }
                    case ResultatExecutionOcr.Echec err -> {
                        statusLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #EF4444;");
                        statusLabel.setText(err.raison());
                    }
                }
            });

            ocrTask.setOnFailed(e -> {
                tacheActive.compareAndSet(ocrTask, null);
                reactiverControles.run();
                statusLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #EF4444;");
                statusLabel.setText("Erreur technique pendant l'analyse OCR.");
            });

            TaskExecutorManager.executerTacheOcr(ocrTask);
        };

        Runnable ouvrirFileChooser = () -> {
            FileChooser fc = new FileChooser();
            fc.setTitle("Sélectionner une facture (Image ou PDF)");
            fc.getExtensionFilters().addAll(
                    new FileChooser.ExtensionFilter("Documents compatibles", "*.pdf", "*.png", "*.jpg", "*.jpeg"),
                    new FileChooser.ExtensionFilter("Fichiers PDF", "*.pdf"),
                    new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg")
            );
            File f = fc.showOpenDialog(dialog.getOwner());
            if (f != null) {
                lancerAnalyse.accept(f);
            }
        };

        btnAnnuler.setOnAction(e -> {
            OcrSubprocessRunner.annulerEnCours();
            Task<ResultatExecutionOcr> enCours = tacheActive.getAndSet(null);
            if (enCours != null && enCours.isRunning()) {
                enCours.cancel(true);
            }
            dialog.close();
        });
        btnParcourir.setOnAction(e -> ouvrirFileChooser.run());
        dropZone.setOnMouseClicked(e -> ouvrirFileChooser.run());

        dropZone.setOnDragOver(event -> {
            if (event.getGestureSource() != dropZone && event.getDragboard().hasFiles()) {
                event.acceptTransferModes(TransferMode.COPY);
            }
            event.consume();
        });

        dropZone.setOnDragDropped(event -> {
            Dragboard db = event.getDragboard();
            if (db.hasFiles() && !db.getFiles().isEmpty()) {
                lancerAnalyse.accept(db.getFiles().getFirst());
            }
            event.setDropCompleted(true);
            event.consume();
        });

        AlertUtil.afficherAvecFlou(racineFenetre, dialog);
    }
}
