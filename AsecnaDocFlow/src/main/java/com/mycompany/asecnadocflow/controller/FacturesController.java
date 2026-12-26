/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.mycompany.asecnadocflow.controller;

import com.mycompany.asecnadocflow.model.Product;
import com.mycompany.asecnadocflow.service.ProductService;
import com.mycompany.asecnadocflow.util.AlertUtil;
import com.mycompany.asecnadocflow.util.DateUtil;
import com.mycompany.asecnadocflow.util.Task.QueryCacheManager;
import com.mycompany.asecnadocflow.util.TableColumnUtil;
import com.mycompany.asecnadocflow.util.Task.TaskExecutorManager;
import com.mycompany.asecnadocflow.util.modals.OcrScanModal;
import com.mycompany.asecnadocflow.util.modals.PdfExportModal;
import com.mycompany.asecnadocflow.util.modals.ProductFormModal;
import com.mycompany.asecnadocflow.service.FiltreRecherche;
import io.github.palexdev.materialfx.controls.MFXButton;
import io.github.palexdev.materialfx.controls.MFXCheckbox;
import io.github.palexdev.materialfx.controls.MFXComboBox;
import io.github.palexdev.materialfx.controls.MFXTextField;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.util.Duration;
import org.kordamp.ikonli.javafx.FontIcon;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

/**
 *
 * @author Ivan Elric
 */



public class FacturesController {

    private static final int LIGNES_PAR_PAGE = 50;
    private static final long TTL_CACHE_MS = 30_000L;

    @FXML private TableView<Product> factureTable;
    @FXML private TableColumn<Product, Boolean> colSelect;
    @FXML private TableColumn<Product, String> colNumFacture;
    @FXML private TableColumn<Product, String> colDesignation;
    @FXML private TableColumn<Product, Integer> colQuantite;
    @FXML private TableColumn<Product, Integer> colPrixUnitaire;
    @FXML private TableColumn<Product, Integer> colPrixTotal;
    @FXML private TableColumn<Product, String> colDateReception;
    @FXML private TableColumn<Product, String> colLieuReception;
    @FXML private TableColumn<Product, Void> colAction;
    @FXML private Pagination pagination;
    @FXML private TableColumn<Product, String> colReference;
    @FXML private TableColumn<Product, Boolean> colSource;

    @FXML private Label compteurResultatsLabel;
    @FXML private MFXCheckbox selectAllCheckBox;
    @FXML private MFXButton deleteGroupBtn;
    @FXML private MFXComboBox<String> filterCategoryCombo;
    @FXML private MFXTextField searchField;

    private final ProductService productService = new ProductService();
    private final AtomicInteger pageLoadSeq = new AtomicInteger(0);
    private final PauseTransition debounceRecherche = new PauseTransition(Duration.millis(200));
    private final Set<Integer> idsSelectionnes = new HashSet<>();
    private final VBox placeholderPage = new VBox();

    private String filtreRechercheActuel = "";
    private List<Product> donneesPageActuelle = List.of();
    private int totalPagesCache = 1;

    private record PageResult(int totalPages, int numeroPage, List<Product> lignes) {
        PageResult {
            lignes = (lignes == null) ? List.of() : List.copyOf(lignes);
        }
    }

    @FXML
    public void initialize() {
        initialiserColonnesTableau();
        configurerDoubleClicEdition();
        configurerPagination();
        configurerBarreRechercheDynamique();
    }

    public void filtrerParMotCle(String motCle) {
        filtreRechercheActuel = Objects.requireNonNullElse(motCle, "").strip();
        if (searchField != null) {
            searchField.setText(filtreRechercheActuel);
        }
        rafraichirDonnees();
    }

    @FXML
    private void handleOuvrirExportFacture() {
        Product selection = factureTable.getSelectionModel().getSelectedItem();
        PdfExportModal.ouvrirModalExport(factureTable, selection != null ? selection.getNumFacture() : null);
    }

    private void configurerDoubleClicEdition() {
        factureTable.setRowFactory(tv -> {
            TableRow<Product> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) {
                    ProductFormModal.ouvrirModalEdition(factureTable, row.getItem(), this::rafraichirDonnees);
                }
            });
            return row;
        });
    }

    private void initialiserColonnesTableau() {
        colNumFacture.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getNumFacture()));
        colDesignation.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDesignation()));
        colQuantite.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getQuantite()));
        colPrixUnitaire.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getPrixUnitaire()));
        colPrixTotal.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().getPrixTotal()));
        colReference.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getReference()));
        colLieuReception.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getOrigine()));
        colDateReception.setCellValueFactory(c -> new SimpleStringProperty(DateUtil.formatFr(c.getValue().getDateBordereau())));
        colSource.setCellValueFactory(c -> new SimpleObjectProperty<>(c.getValue().isOcr()));

        configurerColonneSelection();
        appliquerSurlignageEtBadges(colNumFacture, "N° Facture");
        appliquerSurlignageEtBadges(colDesignation, "Désignation");
        appliquerSurlignageEtBadges(colReference, "Références");
        appliquerSurlignageEtBadges(colLieuReception, "Origine");

        colSource.setCellFactory(tc -> new TableCell<>() {
            @Override
            protected void updateItem(Boolean isOcr, boolean empty) {
                super.updateItem(isOcr, empty);
                setAlignment(Pos.CENTER);
                if (empty || isOcr == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                Label badge = new Label(isOcr ? "OCR" : "Manuel");
                badge.setStyle(isOcr
                        ? "-fx-background-color: #DBEAFE; -fx-text-fill: #1D4ED8; -fx-font-weight: bold; -fx-font-size: 10.5px; -fx-padding: 2 7 2 7; -fx-background-radius: 5;"
                        : "-fx-background-color: #F1F5F9; -fx-text-fill: #64748B; -fx-font-weight: bold; -fx-font-size: 10.5px; -fx-padding: 2 7 2 7; -fx-background-radius: 5;");
                setText(null);
                setGraphic(badge);
            }
        });

        colQuantite.setStyle("-fx-alignment: CENTER;");
        TableColumnUtil.appliquerFormatMonetaire(colPrixUnitaire);
        TableColumnUtil.appliquerFormatMonetaire(colPrixTotal);
        colDateReception.setStyle("-fx-alignment: CENTER;");
        configurerColonneActions();
    }

    private void appliquerSurlignageEtBadges(TableColumn<Product, String> colonne, String nomCategorie) {
        colonne.setCellFactory(tc -> new TableCell<>() {
            @Override
            protected void updateItem(String texteCellule, boolean empty) {
                super.updateItem(texteCellule, empty);
                setAlignment(Pos.CENTER_LEFT);
                if (empty || texteCellule == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }

                String catActive = Objects.requireNonNullElse(filterCategoryCombo.getSelectedItem(), "Tout");
                boolean colonneConcernee = "Tout".equals(catActive) || nomCategorie.equals(catActive);
                String minTexte = texteCellule.toLowerCase(Locale.ROOT);
                String minCle = filtreRechercheActuel.toLowerCase(Locale.ROOT);
                int idx = (!filtreRechercheActuel.isEmpty() && colonneConcernee) ? minTexte.indexOf(minCle) : -1;

                if (idx == -1) {
                    setGraphic(null);
                    setText(texteCellule);
                    return;
                }

                HBox wrapper = new HBox(0);
                wrapper.setAlignment(Pos.CENTER_LEFT);
                int pos = 0;
                while (idx != -1) {
                    if (idx > pos) {
                        Label normal = new Label(texteCellule.substring(pos, idx));
                        normal.setStyle("-fx-text-fill: #334155; -fx-font-size: 12.5px;");
                        wrapper.getChildren().add(normal);
                    }
                    int fin = idx + filtreRechercheActuel.length();
                    Label hl = new Label(texteCellule.substring(idx, fin));
                    hl.getStyleClass().add("search-highlight");
                    wrapper.getChildren().add(hl);
                    pos = fin;
                    idx = minTexte.indexOf(minCle, pos);
                }
                if (pos < texteCellule.length()) {
                    Label reste = new Label(texteCellule.substring(pos));
                    reste.setStyle("-fx-text-fill: #334155; -fx-font-size: 12.5px;");
                    wrapper.getChildren().add(reste);
                }
                setText(null);
                setGraphic(wrapper);
            }
        });
    }

    private void configurerColonneSelection() {
        colSelect.setCellFactory(tc -> new TableCell<>() {
            private final MFXCheckbox cb = new MFXCheckbox("");
            {
                setAlignment(Pos.CENTER);
                cb.setOnAction(e -> {
                    Product p = getTableRow().getItem();
                    if (p != null) {
                        if (cb.isSelected()) idsSelectionnes.add(p.getId());
                        else idsSelectionnes.remove(p.getId());
                        majEtatSelectionGroupee();
                    }
                });
            }

            @Override
            protected void updateItem(Boolean item, boolean empty) {
                super.updateItem(item, empty);
                Product p = getTableRow() != null ? getTableRow().getItem() : null;
                if (empty || p == null) {
                    setGraphic(null);
                } else {
                    cb.setSelected(idsSelectionnes.contains(p.getId()));
                    setGraphic(cb);
                }
            }
        });

        selectAllCheckBox.setOnAction(e -> {
            if (selectAllCheckBox.isSelected()) {
                factureTable.getItems().forEach(p -> idsSelectionnes.add(p.getId()));
            } else {
                idsSelectionnes.clear();
            }
            factureTable.refresh();
            majEtatSelectionGroupee();
        });

        deleteGroupBtn.setOnAction(e -> traiterSuppressionGroupee());
    }

    private void configurerColonneActions() {
        colAction.setCellFactory(param -> new TableCell<>() {
            private final MFXButton btnEdit = creerBoutonIcone("fas-edit", "#0063B1", "modern-action-edit", "Modifier dans la modale");
            private final HBox box = new HBox(8, btnEdit);
            {
                box.setAlignment(Pos.CENTER);
                btnEdit.setOnAction(e -> {
                    Product p = getTableRow().getItem();
                    if (p != null) {
                        ProductFormModal.ouvrirModalEdition(factureTable, p, FacturesController.this::rafraichirDonnees);
                    }
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty || getTableRow() == null || getTableRow().getItem() == null ? null : box);
            }
        });
    }

    private MFXButton creerBoutonIcone(String iconLiteral, String hexColor, String styleClass, String tooltip) {
        FontIcon icone = new FontIcon(iconLiteral);
        icone.setIconSize(13);
        icone.setIconColor(Color.web(hexColor));
        MFXButton btn = new MFXButton("");
        btn.setGraphic(icone);
        btn.getStyleClass().add(styleClass);
        btn.setTooltip(new Tooltip(tooltip));
        return btn;
    }

    private void configurerPagination() {
        pagination.setPageCount(1);
        pagination.setPageFactory(pageIndex -> {
            chargerPageProduits(pageIndex + 1);
            return placeholderPage;
        });
    }

    public void rafraichirDonnees() {
        chargerPageProduits(Math.max(1, pagination.getCurrentPageIndex() + 1));
    }

    private void chargerPageProduits(int numeroPageDemandee) {
        int ticket = pageLoadSeq.incrementAndGet();
        QueryCacheManager
                .getOrLoadAsync("factures:page:" + numeroPageDemandee, TTL_CACHE_MS, () -> {
                    int total = productService.compterTotal("");
                    int totalPages = Math.max(1, (int) Math.ceil((double) total / LIGNES_PAR_PAGE));
                    int pageValide = Math.min(numeroPageDemandee, totalPages);
                    return new PageResult(totalPages, pageValide, productService.rechercherOuListerPage("", pageValide, LIGNES_PAR_PAGE));
                })
                .thenAcceptAsync(res -> {
                    if (ticket != pageLoadSeq.get() || res == null) return;
                    totalPagesCache = res.totalPages();
                    donneesPageActuelle = res.lignes();
                    executerRecherche();
                    majEtatSelectionGroupee();
                }, Platform::runLater)
                .exceptionally(ex -> {
                    ex.printStackTrace();
                    return null;
                });
    }

    private void configurerBarreRechercheDynamique() {
        filterCategoryCombo.setItems(FXCollections.observableArrayList("Tout", "N° Facture", "Désignation", "Origine"));
        filterCategoryCombo.selectFirst();
        filterCategoryCombo.selectedItemProperty().addListener((obs, o, n) -> {
            if (!filtreRechercheActuel.isEmpty()) executerRecherche();
        });

        debounceRecherche.setOnFinished(e -> {
            filtreRechercheActuel = Objects.requireNonNullElse(searchField.getText(), "").strip();
            executerRecherche();
        });

        searchField.textProperty().addListener((obs, o, n) -> debounceRecherche.playFromStart());
        searchField.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                searchField.clear();
                filtreRechercheActuel = "";
                executerRecherche();
            }
        });
    }

       private void executerRecherche() {
        FiltreRecherche filtre = FiltreRecherche.depuisSaisie(
                filtreRechercheActuel,
                filterCategoryCombo.getSelectedItem()
        );

        List<Product> resultats = donneesPageActuelle.stream()
                .filter(p -> FiltreRecherche.correspond(p, filtre))
                .toList();

        switch (filtre) {
            case FiltreRecherche.Tous t -> {
                if (pagination.getPageCount() != totalPagesCache) {
                    pagination.setPageCount(totalPagesCache);
                }
                factureTable.getItems().setAll(resultats);
                compteurResultatsLabel.setText(resultats.size() + " article(s) affiché(s) sur cette page");
            }
            case FiltreRecherche.AnomaliesOcr a -> {
                pagination.setPageCount(1);
                pagination.setCurrentPageIndex(0);
                factureTable.getItems().setAll(resultats);
                compteurResultatsLabel.setText(resultats.size() + " produit(s) OCR à vérifier (Appuyez sur Échap dans la recherche pour tout afficher)");
            }
            case FiltreRecherche.ParMotCle pmc -> {
                pagination.setPageCount(1);
                pagination.setCurrentPageIndex(0);
                factureTable.getItems().setAll(resultats);
                compteurResultatsLabel.setText(resultats.size() + " résultat(s) trouvé(s) pour « " + filtreRechercheActuel + " »");
            }
        }
    }


    private void majEtatSelectionGroupee() {
        deleteGroupBtn.setDisable(idsSelectionnes.isEmpty());
        boolean toutCoche = !factureTable.getItems().isEmpty()
                && factureTable.getItems().stream().allMatch(p -> idsSelectionnes.contains(p.getId()));
        selectAllCheckBox.setSelected(toutCoche);
    }

    private void traiterSuppressionGroupee() {
        if (idsSelectionnes.isEmpty()) return;
        if (AlertUtil.showConfirm(factureTable, "Suppression multiple",
                "Supprimer les " + idsSelectionnes.size() + " ligne(s) sélectionnée(s) ?")) {
            List<Integer> aSupprimer = List.copyOf(idsSelectionnes);
            TaskExecutorManager
                    .executerAsync(() -> {
                        int count = 0;
                        for (int id : aSupprimer) {
                            if (productService.supprimer(id)) count++;
                        }
                        return count;
                    })
                    .thenAcceptAsync(count -> {
                        idsSelectionnes.clear();
                        majEtatSelectionGroupee();
                        AlertUtil.showInfo(factureTable, "Succès", count + " ligne(s) supprimée(s).");
                        rafraichirDonnees();
                    }, Platform::runLater);
        }
    }
}
