package com.mycompany.asecnadocflow.controller;

import io.github.palexdev.materialfx.controls.MFXButton;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ContentDisplay;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import org.kordamp.ikonli.javafx.FontIcon;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

public class MainLayoutController {

    private static final String VUE_DASHBOARD = "/com/mycompany/asecnadocflow/views/dashboard-view.fxml";
    private static final String VUE_FACTURES = "/com/mycompany/asecnadocflow/views/factures-view.fxml";
    private static final String VUE_AJOUT = "/com/mycompany/asecnadocflow/views/ajout-document-view.fxml";

    @FXML private VBox sidebarContainer;
    @FXML private VBox brandTextBox;
    @FXML private MFXButton navDashboardBtn;
    @FXML private MFXButton navFacturesBtn;
    @FXML private MFXButton navAjoutBtn;
    @FXML private MFXButton btnToggleSidebar;
    @FXML private FontIcon toggleSidebarIcon;
    @FXML private StackPane viewContainer;

    private final Map<String, Node> cacheVues = new ConcurrentHashMap<>();
    private final Map<String, Object> cacheControleurs = new ConcurrentHashMap<>();
    private final AtomicInteger navigationSeq = new AtomicInteger(0);
    private boolean sidebarEtendue = false;

    @FXML
    public void initialize() {
        ouvrirDashboard();
    }

    @FXML
    public void basculerSidebar() {
        sidebarEtendue = !sidebarEtendue;
        double cibleLargeur = sidebarEtendue ? 215.0 : 72.0;

        new Timeline(
                new KeyFrame(Duration.millis(180),
                        new KeyValue(sidebarContainer.prefWidthProperty(), cibleLargeur),
                        new KeyValue(sidebarContainer.minWidthProperty(), cibleLargeur),
                        new KeyValue(sidebarContainer.maxWidthProperty(), cibleLargeur)
                )
        ).play();

        brandTextBox.setVisible(sidebarEtendue);
        brandTextBox.setManaged(sidebarEtendue);
        toggleSidebarIcon.setIconLiteral(sidebarEtendue ? "fas-chevron-left" : "fas-chevron-right");

        ContentDisplay affichage = sidebarEtendue ? ContentDisplay.LEFT : ContentDisplay.GRAPHIC_ONLY;
        Pos alignement = sidebarEtendue ? Pos.CENTER_LEFT : Pos.CENTER;

        for (MFXButton btn : List.of(navDashboardBtn, navFacturesBtn, navAjoutBtn, btnToggleSidebar)) {
            if (btn != null) {
                btn.setContentDisplay(affichage);
                btn.setAlignment(alignement);
                btn.setGraphicTextGap(12.0);
            }
        }
    }

    @FXML
    public void ouvrirDashboard() {
        chargerVue(VUE_DASHBOARD, navDashboardBtn, controller -> {
            if (controller instanceof DashboardController dc) {
                dc.setMainController(this);
                dc.rafraichirStatistiques();
            }
        });
    }

    @FXML
    public void ouvrirFactures() {
        chargerVue(VUE_FACTURES, navFacturesBtn, controller -> {
            if (controller instanceof FacturesController fc) {
                fc.rafraichirDonnees();
            }
        });
    }

    @FXML
    public void ouvrirAjoutDocument() {
        chargerVue(VUE_AJOUT, navAjoutBtn, controller -> {
            if (controller instanceof AjoutDocumentController adc) {
                adc.setMainController(this);
            }
        });
    }

    public void ouvrirFacturesAvecRecherche(String motCle) {
        chargerVue(VUE_FACTURES, navFacturesBtn, controller -> {
            if (controller instanceof FacturesController fc) {
                fc.filtrerParMotCle(motCle);
            }
        });
    }

    private void chargerVue(String cheminFxml, MFXButton boutonActif, Consumer<Object> onReady) {
        int ticket = navigationSeq.incrementAndGet();

        for (MFXButton btn : List.of(navDashboardBtn, navFacturesBtn, navAjoutBtn)) {
            if (btn != null) {
                btn.getStyleClass().removeAll("modern-nav-item-active");
            }
        }
        if (boutonActif != null && !boutonActif.getStyleClass().contains("modern-nav-item-active")) {
            boutonActif.getStyleClass().add("modern-nav-item-active");
        }

        Platform.runLater(() -> {
            if (ticket != navigationSeq.get()) return;
            try {
                Node vue = cacheVues.get(cheminFxml);
                Object controller = cacheControleurs.get(cheminFxml);
                if (vue == null) {
                    FXMLLoader loader = new FXMLLoader(getClass().getResource(cheminFxml));
                    vue = loader.load();
                    controller = loader.getController();
                    cacheVues.put(cheminFxml, vue);
                    cacheControleurs.put(cheminFxml, controller);
                }
                afficherVueEtDonnees(vue, controller, onReady);
            } catch (IOException e) {
                e.printStackTrace();
            }
        });
    }

    private void afficherVueEtDonnees(Node vue, Object controller, Consumer<Object> onReady) {
        if (vue == null) return;
        if (!viewContainer.getChildren().contains(vue)) {
            viewContainer.getChildren().add(vue);
        }
        for (Node enfant : viewContainer.getChildren()) {
            boolean active = (enfant == vue);
            enfant.setVisible(active);
            enfant.setManaged(active);
        }
        if (onReady != null) {
            onReady.accept(controller);
        }
    }
}
