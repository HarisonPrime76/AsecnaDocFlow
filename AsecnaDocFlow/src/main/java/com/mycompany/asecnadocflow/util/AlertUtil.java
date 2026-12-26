/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.mycompany.asecnadocflow.util;

/**
 *
 * @author Ivan Elric
 */

import io.github.palexdev.materialfx.controls.MFXButton;
import io.github.palexdev.materialfx.dialogs.MFXStageDialog;
import io.github.palexdev.materialfx.enums.ScrimPriority;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;
import org.kordamp.ikonli.javafx.FontIcon;

import java.util.concurrent.atomic.AtomicBoolean;

public class AlertUtil {
    
    public static void showWarning(Node ownerNode, String titre, String message) {
        afficherMessage(ownerNode, titre, message, "fas-exclamation-circle", "#F59E0B");
    }


    public static void showInfo(Node ownerNode, String titre, String message) {
        afficherMessage(ownerNode, titre, message, "fas-info-circle", "#0063B1");
    }

    public static void showError(Node ownerNode, String titre, String message) {
        afficherMessage(ownerNode, titre, message, "fas-exclamation-triangle", "#EF4444");
    }

    public static boolean showConfirm(Node ownerNode, String titre, String message) {
        AtomicBoolean confirme = new AtomicBoolean(false);

        Label texte = new Label(message);
        texte.setWrapText(true);
        texte.setStyle("-fx-text-fill: #475569; -fx-font-size: 13px;");

        MFXButton btnAnnuler = new MFXButton("Annuler");
        btnAnnuler.getStyleClass().add("secondary-btn");

        MFXButton btnConfirmer = new MFXButton("Confirmer");
        btnConfirmer.getStyleClass().add("btn-danger");

        MFXStageDialog dialog = creerModaleCard(
                ownerNode, "fas-question-circle", "#F59E0B", titre, texte, btnAnnuler, btnConfirmer
        );

        btnAnnuler.setOnAction(e -> dialog.close());
        btnConfirmer.setOnAction(e -> {
            confirme.set(true);
            dialog.close();
        });

        afficherAvecFlou(ownerNode, dialog);
        return confirme.get();
    }

    public static MFXStageDialog creerModaleCard(Node ownerNode, String iconCode, String iconColor,
                                                  String titre, Node bodyContent, Node... actionButtons) {
        if (ownerNode == null || ownerNode.getScene() == null) {
            return null;
        }
        Stage owner = (Stage) ownerNode.getScene().getWindow();

        FontIcon icon = new FontIcon(iconCode);
        icon.setIconSize(20);
        icon.setIconColor(Color.web(iconColor));

        Label titleLabel = new Label(titre);
        titleLabel.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #0F172A;");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox header = new HBox(10, icon, titleLabel, spacer);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setStyle("-fx-padding: 0 0 12 0; -fx-border-color: transparent transparent #F1F5F9 transparent;");

        HBox footer = new HBox(10, actionButtons);
        footer.setAlignment(Pos.CENTER_RIGHT);
        footer.setStyle("-fx-padding: 14 0 0 0; -fx-border-color: #F1F5F9 transparent transparent transparent;");

        VBox card = new VBox(14, header, bodyContent, footer);
        card.setPadding(new Insets(20));
        card.setMinWidth(420);
        card.setStyle("-fx-background-color: #FFFFFF; -fx-background-radius: 14; -fx-border-color: #E2E8F0; -fx-border-radius: 14;");

        Scene scene = new Scene(card);
        scene.setFill(Color.TRANSPARENT);
        scene.getStylesheets().addAll(owner.getScene().getStylesheets());

        MFXStageDialog dialog = new MFXStageDialog();
        dialog.initStyle(StageStyle.TRANSPARENT);
        dialog.initOwner(owner);
        dialog.initModality(Modality.APPLICATION_MODAL);
        dialog.setTitle(titre);
        dialog.setScene(scene);

        if (owner.getScene().getRoot() instanceof Pane rootPane) {
            dialog.setOwnerNode(rootPane);
            dialog.setScrimPriority(ScrimPriority.WINDOW);
            dialog.setScrimOwner(true);
        }

        return dialog;
    }

    public static void afficherAvecFlou(Node ownerNode, MFXStageDialog dialog) {
        if (ownerNode == null || ownerNode.getScene() == null || dialog == null) {
            return;
        }
        Stage owner = (Stage) ownerNode.getScene().getWindow();
        Parent root = owner.getScene().getRoot();

        GaussianBlur blur = new GaussianBlur(0.0);
        root.setEffect(blur);

        Timeline fadeInBlur = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(blur.radiusProperty(), 0.0)),
                new KeyFrame(Duration.millis(180), new KeyValue(blur.radiusProperty(), 8.0))
        );
        fadeInBlur.play();

        try {
            dialog.centerOnScreen();
            dialog.showAndWait();
        } finally {
            fadeInBlur.stop();
            root.setEffect(null);
        }
    }

    private static void afficherMessage(Node ownerNode, String titre, String message, String iconCode, String colorHex) {
        Label texte = new Label(message);
        texte.setWrapText(true);
        texte.setMaxWidth(380);
        texte.setStyle("-fx-text-fill: #475569; -fx-font-size: 13px;");

        MFXButton btnOk = new MFXButton("OK");
        btnOk.getStyleClass().add("btn-primary");

        MFXStageDialog dialog = creerModaleCard(ownerNode, iconCode, colorHex, titre, texte, btnOk);
        btnOk.setOnAction(e -> dialog.close());

        afficherAvecFlou(ownerNode, dialog);
    }
}
