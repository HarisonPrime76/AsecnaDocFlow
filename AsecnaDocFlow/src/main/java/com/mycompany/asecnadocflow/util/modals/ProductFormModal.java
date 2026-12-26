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
import com.mycompany.asecnadocflow.service.ProductService;
import com.mycompany.asecnadocflow.util.AlertUtil;
import com.mycompany.asecnadocflow.util.Task.TaskExecutorManager;
import io.github.palexdev.materialfx.controls.MFXButton;
import io.github.palexdev.materialfx.controls.MFXDatePicker;
import io.github.palexdev.materialfx.controls.MFXTextField;
import io.github.palexdev.materialfx.dialogs.MFXStageDialog;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.TextFormatter;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;

import java.time.LocalDate;
import java.util.Objects;
import java.util.function.UnaryOperator;

public final class ProductFormModal {

    private ProductFormModal() {}

    public static void ouvrirModalEdition(Node ownerNode, Product produitExistant, Runnable onSaved) {
        if (produitExistant == null || produitExistant.getId() <= 0 || ownerNode == null || ownerNode.getScene() == null) {
            return;
        }

        Node racineFenetre = ownerNode.getScene().getRoot();
        ProductService productService = new ProductService();

        MFXTextField numFactureField = creerChamp("N° Facture *", "2026-MG-2339", produitExistant.getNumFacture());
        MFXDatePicker datePicker = new MFXDatePicker();
        datePicker.setFloatingText("Date Bordereau");
        datePicker.setValue(Objects.requireNonNullElseGet(produitExistant.getDateBordereau(), LocalDate::now));
        datePicker.setMaxWidth(Double.MAX_VALUE);
        datePicker.getStyleClass().add("mfx-custom-field");

        MFXTextField origineField = creerChamp("Origine", "IVATO", produitExistant.getOrigine());
        MFXTextField referenceField = creerChamp("Références", "MATERIELS ET FOURNITURES...", produitExistant.getReference());
        MFXTextField designationField = creerChamp("Désignation *", "34333 CHAMOISINE", produitExistant.getDesignation());
        MFXTextField quantiteField = creerChamp("Quantité *", "1", String.valueOf(produitExistant.getQuantite()));
        MFXTextField puField = creerChamp("Prix Unitaire (Ar) *", "0", String.valueOf(produitExistant.getPrixUnitaire()));
        MFXTextField poidsField = creerChamp("Poids", "N/A", produitExistant.getPoids());
        MFXTextField colisageField = creerChamp("Colisage", "N/A", produitExistant.getColisage());
        MFXTextField observationField = creerChamp("Observation", "DEMANDE DE MATERIELS...", produitExistant.getObservation());

        UnaryOperator<TextFormatter.Change> filtreEntier = c -> c.getControlNewText().matches("\\d*") ? c : null;
        quantiteField.delegateSetTextFormatter(new TextFormatter<>(filtreEntier));
        puField.delegateSetTextFormatter(new TextFormatter<>(filtreEntier));

        GridPane grille = new GridPane();
        grille.setHgap(12);
        grille.setVgap(12);
        grille.setPadding(new Insets(8, 0, 8, 0));
        grille.setPrefWidth(560);

        ColumnConstraints col1 = new ColumnConstraints();
        col1.setPercentWidth(50);
        ColumnConstraints col2 = new ColumnConstraints();
        col2.setPercentWidth(50);
        grille.getColumnConstraints().addAll(col1, col2);

        grille.add(numFactureField, 0, 0);
        grille.add(datePicker, 1, 0);
        grille.add(origineField, 0, 1);
        grille.add(referenceField, 1, 1);
        grille.add(designationField, 0, 2, 2, 1);
        grille.add(quantiteField, 0, 3);
        grille.add(puField, 1, 3);
        grille.add(poidsField, 0, 4);
        grille.add(colisageField, 1, 4);
        grille.add(observationField, 0, 5, 2, 1);

        MFXButton btnAnnuler = new MFXButton("Annuler");
        btnAnnuler.getStyleClass().add("secondary-btn");

        MFXButton btnEnregistrer = new MFXButton("Mettre à jour");
        btnEnregistrer.getStyleClass().add("btn-primary");

        MFXStageDialog dialog = AlertUtil.creerModaleCard(
                racineFenetre, "fas-edit", "#0063B1", "Modifier l'article", grille, btnAnnuler, btnEnregistrer
        );
        if (dialog == null) {
            return;
        }

        btnAnnuler.setOnAction(e -> dialog.close());
        btnEnregistrer.setOnAction(e -> {
            Product modifie = construireProduitModifie(
                    btnEnregistrer, produitExistant,
                    numFactureField, datePicker, origineField, referenceField,
                    designationField, quantiteField, puField, poidsField, colisageField, observationField
            );
            if (modifie == null) {
                return;
            }

            btnEnregistrer.setDisable(true);
            TaskExecutorManager
                    .executerAsync(() -> productService.enregistrerOuModifier(modifie))
                    .thenAcceptAsync(ok -> {
                        btnEnregistrer.setDisable(false);
                        if (Boolean.TRUE.equals(ok)) {
                            dialog.close();
                            Platform.runLater(() -> {
                                if (onSaved != null) {
                                    onSaved.run();
                                }
                                AlertUtil.showInfo(racineFenetre, "Succès", "Article mis à jour.");
                            });
                        } else {
                            AlertUtil.showError(btnEnregistrer, "Erreur", "Échec de la mise à jour en base H2.");
                        }
                    }, Platform::runLater)
                    .exceptionally(ex -> {
                        Platform.runLater(() -> {
                            btnEnregistrer.setDisable(false);
                            AlertUtil.showError(btnEnregistrer, "Erreur", "Échec de la mise à jour en base H2.");
                        });
                        return null;
                    });
        });

        AlertUtil.afficherAvecFlou(racineFenetre, dialog);
    }

    private static MFXTextField creerChamp(String floatingText, String promptText, String valeurInitiale) {
        MFXTextField field = new MFXTextField();
        field.setFloatingText(floatingText);
        field.setPromptText(promptText);
        field.setText(Objects.requireNonNullElse(valeurInitiale, ""));
        field.setMaxWidth(Double.MAX_VALUE);
        field.getStyleClass().add("mfx-custom-field");
        return field;
    }

    private static String texteOuDefaut(MFXTextField field, String defaut) {
        String val = field.getText();
        return (val == null || val.isBlank()) ? defaut : val.strip();
    }

    private static Product construireProduitModifie(Node modalNode, Product source,
                                                    MFXTextField numField, MFXDatePicker datePicker,
                                                    MFXTextField origineField, MFXTextField refField,
                                                    MFXTextField desField, MFXTextField qteField,
                                                    MFXTextField puField, MFXTextField poidsField,
                                                    MFXTextField colisField, MFXTextField obsField) {
        String qteTxt = texteOuDefaut(qteField, "");
        String puTxt = texteOuDefaut(puField, "");
        if (qteTxt.isEmpty() || puTxt.isEmpty()) {
            AlertUtil.showError(modalNode, "Champs obligatoires",
                    "Veuillez remplir le N° Facture, la désignation, la quantité et le prix unitaire.");
            return null;
        }

        try {
            Product modifie = new Product(
                    source.getId(),
                    source.getBordereauId(),
                    texteOuDefaut(desField, ""),
                    Integer.parseInt(qteTxt),
                    Integer.parseInt(puTxt),
                    texteOuDefaut(obsField, ""),
                    texteOuDefaut(poidsField, "N/A"),
                    texteOuDefaut(colisField, "N/A")
            );
            modifie.setNumFacture(texteOuDefaut(numField, ""));
            modifie.setDateBordereau(Objects.requireNonNullElseGet(datePicker.getValue(), LocalDate::now));
            modifie.setOrigine(texteOuDefaut(origineField, "IVATO"));
            modifie.setReference(texteOuDefaut(refField, ""));
            modifie.setOcr(source.isOcr());
            modifie.setSourceType(source.getSourceType());

            var erreur = ProductService.valider(modifie);
            if (erreur.isPresent()) {
                AlertUtil.showError(modalNode, "Validation", erreur.get());
                return null;
            }
            return modifie;
        } catch (NumberFormatException ex) {
            AlertUtil.showError(modalNode, "Format invalide",
                    "La quantité et le prix unitaire doivent être des nombres entiers.");
            return null;
        }
    }
}
