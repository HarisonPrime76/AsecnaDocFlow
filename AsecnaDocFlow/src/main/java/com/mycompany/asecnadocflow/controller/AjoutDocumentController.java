package com.mycompany.asecnadocflow.controller;

import com.mycompany.asecnadocflow.model.Product;
import com.mycompany.asecnadocflow.service.ProductService;
import com.mycompany.asecnadocflow.service.ocr.InvoiceParserOcr;
import com.mycompany.asecnadocflow.service.ocr.OcrScanner;
import com.mycompany.asecnadocflow.service.ocr.OcrSubprocessRunner;
import com.mycompany.asecnadocflow.util.AlertUtil;
import com.mycompany.asecnadocflow.util.Task.TaskExecutorManager;
import com.mycompany.asecnadocflow.service.pdfService.ResultatEnregistrementLot;
import com.mycompany.asecnadocflow.service.ocr.ResultatScan;
import io.github.palexdev.materialfx.controls.MFXButton;
import io.github.palexdev.materialfx.controls.MFXCheckbox;
import io.github.palexdev.materialfx.controls.MFXTextField;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.control.cell.TextFieldTableCell;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.util.converter.IntegerStringConverter;
import com.mycompany.asecnadocflow.service.ocr.ResultatExecutionOcr;


import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public class AjoutDocumentController {

    private static final NumberFormat MONTANT_FORMATTER = NumberFormat.getInstance(Locale.FRANCE);

    @FXML private Label sourceBadgeLabel;
    @FXML private MFXTextField numFactureField;
    @FXML private DatePicker dateBordereauPicker;
    @FXML private MFXTextField origineField;
    @FXML private MFXTextField referenceField;
    @FXML private MFXTextField observationField;
    @FXML private MFXTextField poidsField;
    @FXML private MFXTextField colisageField;

    @FXML private MFXCheckbox selectAllCheckBox;
    @FXML private MFXButton deleteGroupBtn;
    @FXML private Label compteurArticlesLabel;

    @FXML private TableView<Product> articlesTable;
    @FXML private TableColumn<Product, Boolean> colSelect;
    @FXML private TableColumn<Product, String> colDesignation;
    @FXML private TableColumn<Product, Integer> colQuantite;
    @FXML private TableColumn<Product, Integer> colPrixUnitaire;
    @FXML private TableColumn<Product, Integer> colPrixTotal;

    @FXML private Label totalGeneralLabel;
    @FXML private MFXButton btnEnregistrerLot;
    @FXML private VBox loaderOverlay;
    @FXML private Label loaderTextLabel;

    private final ObservableList<Product> listeArticles = FXCollections.observableArrayList();
    private final Map<Product, BooleanProperty> selectionMap = new HashMap<>();
    private final InvoiceParserOcr parserService = new InvoiceParserOcr();
    private final ProductService productService = new ProductService();

    private OcrScanner scannerService;
    private Task<List<Product>> tacheOcrEnCours;
    private MainLayoutController mainController;
    private boolean modeOcr = false;
    private String typeSourceActuel = "MANUEL";


    private record LotEnregistrement(String numFacture, List<Product> articles) {
        LotEnregistrement {
            articles = List.copyOf(articles);
        }
    }


    public void setMainController(MainLayoutController mainController) {
        this.mainController = mainController;
    }

    private OcrScanner getScannerService() {
        if (scannerService == null) {
            scannerService = new OcrScanner();
        }
        return scannerService;
    }

    @FXML
    public void initialize() {
        configurerTableauEditable();
        configurerSelectionGroupee();
        reinitialiserFormulaire();
    }
    

    private void configurerTableauEditable() {
        articlesTable.setItems(listeArticles);

        colSelect.setCellValueFactory(cell -> selectionMap.computeIfAbsent(cell.getValue(), p -> {
            BooleanProperty prop = new SimpleBooleanProperty(false);
            prop.addListener((obs, oldV, newV) -> mettreAJourEtatSelection());
            return prop;
        }));
        colSelect.setCellFactory(col -> new TableCell<>() {
            private final CheckBox checkBox = new CheckBox();
            {
                checkBox.setOnAction(e -> {
                    Product item = getTableView().getItems().get(getIndex());
                    if (item != null) {
                        selectionMap.get(item).set(checkBox.isSelected());
                    }
                });
            }

            @Override
            protected void updateItem(Boolean selected, boolean empty) {
                super.updateItem(selected, empty);
                if (empty) {
                    setGraphic(null);
                } else {
                    checkBox.setSelected(Boolean.TRUE.equals(selected));
                    setGraphic(checkBox);
                    setAlignment(Pos.CENTER);
                }
            }
        });

        colDesignation.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getDesignation()));
        colDesignation.setCellFactory(TextFieldTableCell.forTableColumn());
        colDesignation.setOnEditCommit(e -> {
            e.getRowValue().setDesignation(Objects.requireNonNullElse(e.getNewValue(), "").strip());
            articlesTable.refresh();
        });

        colQuantite.setCellValueFactory(cell -> new SimpleIntegerProperty(cell.getValue().getQuantite()).asObject());
        colQuantite.setCellFactory(TextFieldTableCell.forTableColumn(new IntegerStringConverter()));
        colQuantite.setOnEditCommit(e -> {
            e.getRowValue().setQuantite(e.getNewValue() != null && e.getNewValue() >= 0 ? e.getNewValue() : 0);
            articlesTable.refresh();
            mettreAJourTotaux();
        });

        colPrixUnitaire.setCellValueFactory(cell -> new SimpleIntegerProperty(cell.getValue().getPrixUnitaire()).asObject());
        colPrixUnitaire.setCellFactory(TextFieldTableCell.forTableColumn(new IntegerStringConverter()));
        colPrixUnitaire.setOnEditCommit(e -> {
            e.getRowValue().setPrixUnitaire(e.getNewValue() != null && e.getNewValue() >= 0 ? e.getNewValue() : 0);
            articlesTable.refresh();
            mettreAJourTotaux();
        });

        colPrixTotal.setCellValueFactory(cell -> {
            Product p = cell.getValue();
            return new SimpleIntegerProperty(p.getQuantite() * p.getPrixUnitaire()).asObject();
        });
    }

    private void configurerSelectionGroupee() {
        selectAllCheckBox.setOnAction(e -> {
            boolean toutCocher = selectAllCheckBox.isSelected();
            for (Product p : listeArticles) {
                selectionMap.computeIfAbsent(p, k -> new SimpleBooleanProperty(false)).set(toutCocher);
            }
            articlesTable.refresh();
            mettreAJourEtatSelection();
        });
    }

    private void mettreAJourEtatSelection() {
        boolean estVide = listeArticles.isEmpty();
        selectAllCheckBox.setDisable(estVide);
        if (estVide) {
            selectAllCheckBox.setSelected(false);
            deleteGroupBtn.setDisable(true);
            return;
        }
        long nbSelectionnes = listeArticles.stream()
                .filter(p -> selectionMap.containsKey(p) && selectionMap.get(p).get())
                .count();
        deleteGroupBtn.setDisable(nbSelectionnes == 0);
        selectAllCheckBox.setSelected(nbSelectionnes == listeArticles.size());
    }

    @FXML
    public void supprimerLignesSelectionnees() {
        List<Product> aSupprimer = listeArticles.stream()
                .filter(p -> selectionMap.containsKey(p) && selectionMap.get(p).get())
                .toList();
        listeArticles.removeAll(aSupprimer);
        aSupprimer.forEach(selectionMap::remove);
        selectAllCheckBox.setSelected(false);
        mettreAJourEtatSelection();
        mettreAJourTotaux();
    }

    @FXML
    public void handleImporterFichier() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Importer un document");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Documents (PDF, JPG, PNG)", "*.pdf", "*.jpg", "*.jpeg", "*.png")
        );
        File fichier = chooser.showOpenDialog(articlesTable.getScene().getWindow());
        if (fichier != null) {
            lancerExtractionOcr(fichier);
        }
    }

    @FXML
    public void handleScannerImprimante() {
        Task<ResultatScan> scanTask = new Task<>() {
            @Override
            protected ResultatScan call() {
                return getScannerService().numeriserAvecDialogueWindows();
            }
        };

        scanTask.setOnSucceeded(ev -> {
            ResultatScan resultat = scanTask.getValue();
            if (resultat == null) {
                return;
            }
            switch (resultat) {
                case ResultatScan.Succes s -> {
                    if (s.fichier().exists()) {
                        this.typeSourceActuel = "IMAGE";
                        lancerExtractionOcr(s.fichier());
                    }
                }
                case ResultatScan.Annule a -> {
                    // Fermeture volontaire de la fenêtre Windows WIA : aucune alerte
                }
                case ResultatScan.AucunScanner aucun ->
                    AlertUtil.showWarning(articlesTable, "Aucune imprimante détectée", aucun.message());
                case ResultatScan.ErreurTechnique err ->
                    AlertUtil.showError(articlesTable, "Erreur de numérisation", err.raison());
            }
        });

        scanTask.setOnFailed(ev -> AlertUtil.showError(
                articlesTable,
                "Erreur de numérisation",
                "Impossible d'ouvrir l'interface de numérisation Windows."
        ));

        TaskExecutorManager.executerTacheOcr(scanTask);
    }

   
    private void lancerExtractionOcr(File fichier) {
        loaderOverlay.setVisible(true);
        loaderOverlay.setManaged(true);
        loaderTextLabel.setText("Extraction OCR en cours sur « " + fichier.getName() + " »...");

        tacheOcrEnCours = new Task<>() {
            @Override
            protected List<Product> call() {
                try {
                    ResultatExecutionOcr execution = OcrSubprocessRunner.executer(fichier);
                    return switch (execution) {
                        case ResultatExecutionOcr.Succes s -> List.copyOf(parserService.analyserFacture(s.document()));
                        case ResultatExecutionOcr.Annule a -> {
                            cancel(false);
                            yield List.of();
                        }
                        case ResultatExecutionOcr.Echec e -> throw new IllegalStateException(e.raison());
                    };
                } finally {
                    supprimerSiTemporaireScan(fichier);
                }
            }
        };

        tacheOcrEnCours.setOnSucceeded(e -> {
            Task<List<Product>> terminee = tacheOcrEnCours;
            tacheOcrEnCours = null;
            masquerLoader();
            if (terminee != null && !terminee.isCancelled()) {
                this.modeOcr = true;
                this.typeSourceActuel = fichier.getName().toLowerCase(Locale.ROOT).endsWith(".pdf") ? "PDF" : "IMAGE";
                sourceBadgeLabel.setText("OCR : " + fichier.getName());
                remplirFormulaireDepuisResultats(terminee.getValue());
            }
        });

        tacheOcrEnCours.setOnCancelled(e -> {
            tacheOcrEnCours = null;
            masquerLoader();
            AlertUtil.showWarning(articlesTable, "Analyse annulée", "L'extraction OCR a été interrompue.");
        });

        tacheOcrEnCours.setOnFailed(e -> {
            Throwable ex = tacheOcrEnCours != null ? tacheOcrEnCours.getException() : null;
            tacheOcrEnCours = null;
            masquerLoader();
            AlertUtil.showError(
                    articlesTable,
                    "Erreur OCR",
                    ex != null && ex.getMessage() != null ? ex.getMessage() : "Impossible d'analyser ce document."
            );
        });

        TaskExecutorManager.executerTacheOcr(tacheOcrEnCours);
    }


    private void supprimerSiTemporaireScan(File fichier) {
        if (fichier == null) return;
        try {
            Path cheminFichier = fichier.toPath().toAbsolutePath().normalize();
            Path dossierTemp = Path.of(System.getProperty("java.io.tmpdir")).toAbsolutePath().normalize();
            if (cheminFichier.startsWith(dossierTemp)
                    && fichier.getName().startsWith("asecna_scan_")
                    && fichier.getName().endsWith(".png")) {
                Files.deleteIfExists(cheminFichier);
            }
        } catch (Exception ignored) {}
    }

    @FXML
    public void annulerExtractionOcr() {
        if (tacheOcrEnCours != null && tacheOcrEnCours.isRunning()) {
            tacheOcrEnCours.cancel(true);
        }
        TaskExecutorManager.verifierNonAnnule();
        tacheOcrEnCours = null;
        masquerLoader();
    }

    private void masquerLoader() {
        loaderOverlay.setVisible(false);
        loaderOverlay.setManaged(false);
    }

    private void remplirFormulaireDepuisResultats(List<Product> produits) {
        listeArticles.clear();
        selectionMap.clear();
        if (produits == null || produits.isEmpty()) {
            mettreAJourTotaux();
            return;
        }

        Product premier = produits.getFirst();
        numFactureField.setText(Objects.requireNonNullElse(premier.getNumFacture(), ""));
        dateBordereauPicker.setValue(Objects.requireNonNullElseGet(premier.getDateBordereau(), LocalDate::now));
        origineField.setText(Objects.requireNonNullElse(premier.getOrigine(), ""));
        referenceField.setText(Objects.requireNonNullElse(premier.getReference(), ""));
        observationField.setText(Objects.requireNonNullElse(premier.getObservation(), ""));
        poidsField.setText(Objects.requireNonNullElse(premier.getPoids(), ""));
        colisageField.setText(Objects.requireNonNullElse(premier.getColisage(), ""));

        produits.stream()
                .filter(p -> !"N/A".equalsIgnoreCase(p.getDesignation()))
                .forEach(listeArticles::add);
        mettreAJourEtatSelection();
        mettreAJourTotaux();
    }

    @FXML
    public void ajouterLigneVide() {
        Product nouveau = new Product(0, 0, "", 0, 0, "", "", "");
        nouveau.setOcr(this.modeOcr);
        listeArticles.add(nouveau);

        int indexNouvelleLigne = listeArticles.size() - 1;
        articlesTable.getSelectionModel().clearAndSelect(indexNouvelleLigne);
        articlesTable.scrollTo(indexNouvelleLigne);
        Platform.runLater(() -> {
            articlesTable.requestFocus();
            articlesTable.edit(indexNouvelleLigne, colDesignation);
        });

        mettreAJourEtatSelection();
        mettreAJourTotaux();
    }

    private void mettreAJourTotaux() {
        compteurArticlesLabel.setText("Articles (" + listeArticles.size() + ")");
        long somme = listeArticles.stream()
                .mapToLong(p -> (long) p.getQuantite() * p.getPrixUnitaire())
                .sum();
        totalGeneralLabel.setText("Total général : " + MONTANT_FORMATTER.format(somme) + " Ar");
    }

    private static String texteOuDefaut(MFXTextField field, String defaut) {
        String val = field.getText();
        return (val == null || val.isBlank()) ? defaut : val.strip();
    }

    @FXML
    public void enregistrerFactureComplete() {
        String numFacture = texteOuDefaut(numFactureField, "");
        LocalDate date = Objects.requireNonNullElseGet(dateBordereauPicker.getValue(), LocalDate::now);
        String origine = texteOuDefaut(origineField, "IVATO");
        String ref = texteOuDefaut(referenceField, "");
        String obs = texteOuDefaut(observationField, "");
        String poids = texteOuDefaut(poidsField, "N/A");
        String colis = texteOuDefaut(colisageField, "N/A");
        boolean estOcr = this.modeOcr;
        String sourceType = this.typeSourceActuel;

        List<Product> copies = listeArticles.stream()
                .map(src -> {
                    Product copie = new Product(
                            src.getId(), src.getBordereauId(), src.getDesignation(),
                            src.getQuantite(), src.getPrixUnitaire(), obs, poids, colis
                    );
                    copie.setNumFacture(numFacture);
                    copie.setDateBordereau(date);
                    copie.setOrigine(origine);
                    copie.setReference(ref);
                    copie.setOcr(estOcr);
                    copie.setSourceType(sourceType);
                    return copie;
                })
                .toList();
        LotEnregistrement lot = new LotEnregistrement(numFacture, copies);

        btnEnregistrerLot.setDisable(true);
        TaskExecutorManager
                .executerAsync(() -> productService.enregistrerFactureComplete(lot.numFacture(), lot.articles()))
                .thenAcceptAsync(resultat -> {
                    btnEnregistrerLot.setDisable(false);
                    switch (resultat) {
                        case ResultatEnregistrementLot.Succes s -> {
                            AlertUtil.showInfo(
                                    btnEnregistrerLot,
                                    "Succès",
                                    s.nbInseres() + " article(s) enregistré(s) pour la facture « " + s.numFacture() + " »."
                            );
                            reinitialiserFormulaire();
                        }
                        case ResultatEnregistrementLot.Doublon d -> {
                            AlertUtil.showError(
                                    btnEnregistrerLot,
                                    "Facture déjà existante",
                                    "La facture « " + d.numFacture() + " » est déjà enregistrée dans la base de données."
                            );
                            numFactureField.requestFocus();
                        }
                        case ResultatEnregistrementLot.Invalide inv -> {
                            AlertUtil.showWarning(btnEnregistrerLot, "Validation", inv.message());
                            numFactureField.requestFocus();
                        }
                        case ResultatEnregistrementLot.EchecTechnique err ->
                            AlertUtil.showError(btnEnregistrerLot, "Erreur", err.raison());
                    }
                }, Platform::runLater)
                .exceptionally(ex -> {
                    Platform.runLater(() -> {
                        btnEnregistrerLot.setDisable(false);
                        AlertUtil.showError(btnEnregistrerLot, "Erreur", "Échec de l'enregistrement en base H2.");
                    });
                    return null;
                });
    }

    @FXML
    public void reinitialiserFormulaire() {
        this.modeOcr = false;
        this.typeSourceActuel = "MANUEL";
        sourceBadgeLabel.setText("Saisie manuelle");
        numFactureField.clear();
        dateBordereauPicker.setValue(LocalDate.now());
        origineField.clear();
        referenceField.clear();
        observationField.clear();
        poidsField.clear();
        colisageField.clear();
        listeArticles.clear();
        selectionMap.clear();
        selectAllCheckBox.setSelected(false);
        mettreAJourEtatSelection();
        mettreAJourTotaux();
    }
}