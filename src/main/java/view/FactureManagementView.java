package view;

import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import model.Facture;
import utils.FormatUtil;
import utils.UiIcons;
import org.kordamp.ikonli.fontawesome5.FontAwesomeSolid;

import java.time.format.DateTimeFormatter;
import java.util.List;

public class FactureManagementView {

    private VBox root;
    private HBox statsBar;

    // ===== COMPOSANTS DE RECHERCHE =====
    private TextField searchField;
    private Button searchButton;
    private Button refreshButton;
    private ComboBox<String> statutFilterComboBox;

    // ===== TABLEAU DES FACTURES =====
    private TableView<Facture> factureTable;
    private TableColumn<Facture, String> colId;
    private TableColumn<Facture, String> colContrat;
    private TableColumn<Facture, String> colDateEmission;
    private TableColumn<Facture, String> colMontant;
    private TableColumn<Facture, String> colMontantPaye;
    private TableColumn<Facture, String> colReste;
    private TableColumn<Facture, String> colStatut;
    private TableColumn<Facture, String> colDatePaiement;
    private TableColumn<Facture, Void> colActions;

    // ===== FORMATTEUR =====
    private DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    // ===== INTERFACE DE CALLBACK =====
    public interface FactureCallback {
        void onMarquerPayee(Facture facture);
        void onAnnulerPaiements(Facture facture);
        void onTelechargerPDF(Facture facture);
        void onDelete(Facture facture);
    }

    private FactureCallback callback;

    public FactureManagementView() {
        initUI();
    }

    private void initUI() {
        root = new VBox();
        root.setSpacing(15);
        root.setPadding(new Insets(10));

        // Titre
        Label titleLabel = new Label("Gestion des Factures");
        UiIcons.apply(titleLabel, FontAwesomeSolid.FILE_INVOICE, "#2878a5", 18);
        titleLabel.setStyle("-fx-font-size: 18; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        // Barre de recherche
        FlowPane searchBar = createSearchBar();

        // Statistiques
        statsBar = createStatsBar();

        // Tableau des factures
        createTable();

        // Assemblage
        root.getChildren().addAll(
                titleLabel,
                searchBar,
                statsBar,
                factureTable
        );

        VBox.setVgrow(factureTable, Priority.ALWAYS);
    }

    private FlowPane createSearchBar() {
        FlowPane searchBar = new FlowPane();
        searchBar.setMaxWidth(Double.MAX_VALUE);
        searchBar.setHgap(10);
        searchBar.setVgap(8);
        searchBar.setAlignment(Pos.CENTER_LEFT);
        searchBar.setPadding(new Insets(5, 0, 10, 0));

        Label searchLabel = new Label("Rechercher :");
        UiIcons.apply(searchLabel, FontAwesomeSolid.SEARCH, "#64748b", 14);
        searchLabel.setStyle("-fx-font-weight: 600; -fx-text-fill: #34495e;");

        searchField = new TextField();
        searchField.setPromptText("Client, véhicule ou immatriculation...");
        searchField.setPrefWidth(250);
        searchField.getStyleClass().add("input-field");

        searchButton = new Button("Rechercher");
        UiIcons.apply(searchButton, FontAwesomeSolid.SEARCH, "#ffffff", 14);
        searchButton.setStyle("-fx-background-color: #3498db; -fx-text-fill: white; " +
                "-fx-pref-height: 32; -fx-padding: 0 15; -fx-background-radius: 4; " +
                "-fx-cursor: hand;");

        refreshButton = new Button("Rafraîchir");
        UiIcons.apply(refreshButton, FontAwesomeSolid.SYNC_ALT, "#ffffff", 14);
        refreshButton.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white; " +
                "-fx-pref-height: 32; -fx-padding: 0 15; -fx-background-radius: 4; " +
                "-fx-cursor: hand;");

        // Filtre par statut
        Label filterLabel = new Label("Filtrer :");
        filterLabel.setStyle("-fx-font-weight: 600; -fx-text-fill: #34495e;");

        statutFilterComboBox = new ComboBox<>();
        statutFilterComboBox.getItems().addAll(
                "Tous", Facture.STATUT_PAYEE, "PARTIELLE", Facture.STATUT_NON_PAYEE
        );
        statutFilterComboBox.setValue("Tous");
        statutFilterComboBox.setPrefWidth(130);
        statutFilterComboBox.getStyleClass().add("input-field");

        searchBar.getChildren().addAll(
                searchLabel, searchField, searchButton, refreshButton,
                filterLabel, statutFilterComboBox
        );
        return searchBar;
    }

    private HBox createStatsBar() {
        HBox statsBar = new HBox();
        statsBar.setSpacing(15);
        statsBar.setAlignment(Pos.CENTER_LEFT);
        statsBar.setPadding(new Insets(5, 0, 10, 0));

        Label statsLabel = new Label("Statistiques :");
        UiIcons.apply(statsLabel, FontAwesomeSolid.CHART_BAR, "#2878a5", 15);
        statsLabel.setStyle("-fx-font-weight: 600; -fx-text-fill: #34495e;");

        Label totalLabel = new Label("Total: 0");
        totalLabel.setStyle("-fx-text-fill: #2c3e50;");
        totalLabel.setId("totalLabel");

        Label payeeLabel = new Label("Payées: 0");
        UiIcons.apply(payeeLabel, FontAwesomeSolid.CHECK_CIRCLE, "#16a34a", 13);
        payeeLabel.setStyle("-fx-text-fill: #2ecc71;");
        payeeLabel.setId("payeeLabel");

        Label partielleLabel = new Label("Partielles: 0");
        UiIcons.apply(partielleLabel, FontAwesomeSolid.EXCLAMATION_CIRCLE, "#d97706", 13);
        partielleLabel.setStyle("-fx-text-fill: #f39c12;");
        partielleLabel.setId("partielleLabel");

        Label impayeeLabel = new Label("Non payées: 0");
        UiIcons.apply(impayeeLabel, FontAwesomeSolid.EXCLAMATION_TRIANGLE, "#dc2626", 13);
        impayeeLabel.setStyle("-fx-text-fill: #e74c3c;");
        impayeeLabel.setId("impayeeLabel");

        Separator separator = new Separator(Orientation.VERTICAL);
        separator.setPadding(new Insets(0, 5, 0, 5));

        Label montantLabel = new Label("Total: 0 FCFA");
        UiIcons.apply(montantLabel, FontAwesomeSolid.MONEY_BILL_ALT, "#64748b", 13);
        montantLabel.setStyle("-fx-text-fill: #2c3e50; -fx-font-weight: bold;");
        montantLabel.setId("montantLabel");

        Label payeLabel = new Label("Payé: 0 FCFA");
        UiIcons.apply(payeLabel, FontAwesomeSolid.CHECK_CIRCLE, "#16a34a", 13);
        payeLabel.setStyle("-fx-text-fill: #2ecc71; -fx-font-weight: bold;");
        payeLabel.setId("payeLabel");

        Label resteLabel = new Label("Reste: 0 FCFA");
        UiIcons.apply(resteLabel, FontAwesomeSolid.CLOCK, "#d97706", 13);
        resteLabel.setStyle("-fx-text-fill: #e74c3c; -fx-font-weight: bold;");
        resteLabel.setId("resteLabel");

        statsBar.getChildren().addAll(
                statsLabel, totalLabel, payeeLabel, partielleLabel, impayeeLabel,
                separator,
                montantLabel, payeLabel, resteLabel
        );
        return statsBar;
    }

    private void createTable() {
        factureTable = new TableView<>();
        factureTable.setPlaceholder(new Label("Aucune facture à afficher."));
        factureTable.setPrefHeight(350);
        factureTable.getStyleClass().add("table-view");

        // Colonne ID
        colId = new TableColumn<>("ID");
        colId.setCellValueFactory(data -> new SimpleStringProperty(
                String.valueOf(data.getValue().getIdFacture())));
        colId.setPrefWidth(50);

        // Colonne Contrat
        colContrat = new TableColumn<>("Contrat");
        colContrat.setCellValueFactory(data -> new SimpleStringProperty(
                "#" + data.getValue().getIdContrat()));
        colContrat.setPrefWidth(80);

        // Colonne Date émission
        colDateEmission = new TableColumn<>("Émise le");
        colDateEmission.setCellValueFactory(data -> {
            if (data.getValue().getDateEmission() != null) {
                return new SimpleStringProperty(data.getValue().getDateEmission().format(dateFormatter));
            }
            return new SimpleStringProperty("");
        });
        colDateEmission.setPrefWidth(140);

        // Colonne Montant total
        colMontant = new TableColumn<>("Montant");
        colMontant.setCellValueFactory(data -> new SimpleStringProperty(
                FormatUtil.formatFCFA(data.getValue().getMontantTotal())
        ));
        colMontant.setPrefWidth(130);

        // Colonne Montant payé
        colMontantPaye = new TableColumn<>("Payé");
        colMontantPaye.setCellValueFactory(data -> new SimpleStringProperty(
                FormatUtil.formatFCFA(data.getValue().getMontantPaye())
        ));
        colMontantPaye.setPrefWidth(130);

        // Colonne Reste à payer
        colReste = new TableColumn<>("Reste");
        colReste.setCellValueFactory(data -> new SimpleStringProperty(
                FormatUtil.formatFCFA(data.getValue().getResteAPayer())
        ));
        colReste.setPrefWidth(130);

        // Colonne Statut
        colStatut = new TableColumn<>("Statut");
        colStatut.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getStatut()));
        colStatut.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(String statut, boolean empty) {
                super.updateItem(statut, empty);
                setText(null);
                if (empty) {
                    setGraphic(null);
                } else {
                    Facture facture = getTableView().getItems().get(getIndex());
                    setGraphic(UiIcons.invoiceStatus(facture));
                }
            }
        });
        colStatut.setPrefWidth(140);

        // Colonne Date paiement
        colDatePaiement = new TableColumn<>("Payée le");
        colDatePaiement.setCellValueFactory(data -> {
            if (data.getValue().getDatePaiement() != null) {
                return new SimpleStringProperty(data.getValue().getDatePaiement().format(dateFormatter));
            }
            return new SimpleStringProperty("N/A");
        });
        colDatePaiement.setPrefWidth(140);

        // Colonne Actions
        colActions = new TableColumn<>("Actions");
        colActions.setPrefWidth(280);
        colActions.setCellFactory(param -> new TableCell<Facture, Void>() {
            private final Button payerBtn = new Button("Payer");
            private final Button impayerBtn = new Button("Annuler");
            private final Button pdfBtn = new Button("PDF");
            private final Button deleteBtn = new Button();
            private final HBox actionBox = new HBox(5, payerBtn, impayerBtn, pdfBtn, deleteBtn);

            {
                payerBtn.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white; " +
                        "-fx-cursor: hand; -fx-padding: 4 10; -fx-background-radius: 3; -fx-font-size: 11;");
                impayerBtn.setStyle("-fx-background-color: #e74c3c; -fx-text-fill: white; " +
                        "-fx-cursor: hand; -fx-padding: 4 10; -fx-background-radius: 3; -fx-font-size: 11;");
                impayerBtn.setTooltip(new Tooltip("Annuler les paiements validés et conserver leur historique"));
                pdfBtn.setStyle("-fx-background-color: #3498db; -fx-text-fill: white; " +
                        "-fx-cursor: hand; -fx-padding: 4 10; -fx-background-radius: 3; -fx-font-size: 11;");
                deleteBtn.setStyle("-fx-background-color: #95a5a6; -fx-text-fill: white; " +
                        "-fx-cursor: hand; -fx-padding: 4 10; -fx-background-radius: 3; -fx-font-size: 11;");
                UiIcons.apply(payerBtn, FontAwesomeSolid.CREDIT_CARD, "#ffffff", 13);
                UiIcons.apply(impayerBtn, FontAwesomeSolid.UNDO, "#ffffff", 13);
                UiIcons.apply(pdfBtn, FontAwesomeSolid.FILE_PDF, "#ffffff", 13);
                UiIcons.apply(deleteBtn, FontAwesomeSolid.TRASH_ALT, "#ffffff", 13);
                deleteBtn.setAccessibleText("Supprimer la facture");
                deleteBtn.setTooltip(new Tooltip("Supprimer la facture"));
                actionBox.setAlignment(Pos.CENTER);
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setGraphic(null);
                } else {
                    Facture facture = getTableView().getItems().get(getIndex());

                    boolean payee = Facture.STATUT_PAYEE.equals(facture.getStatut());
                    payerBtn.setVisible(!payee);
                    impayerBtn.setVisible(payee || facture.getMontantPaye() > 0);
                    pdfBtn.setVisible(true);
                    deleteBtn.setVisible(true);

                    // ✅ TRY/CATCH pour révéler les exceptions silencieuses
                    payerBtn.setOnAction(e -> {
                        try {
                            if (callback != null) callback.onMarquerPayee(facture);
                        } catch (Exception ex) {
                            System.err.println("❌ Erreur bouton Payer :");
                            ex.printStackTrace();
                        }
                    });

                    impayerBtn.setOnAction(e -> {
                        try {
                            if (callback != null) callback.onAnnulerPaiements(facture);
                        } catch (Exception ex) {
                            System.err.println("❌ Erreur bouton Non payée :");
                            ex.printStackTrace();
                        }
                    });

                    pdfBtn.setOnAction(e -> {
                        try {
                            if (callback != null) callback.onTelechargerPDF(facture);
                        } catch (Exception ex) {
                            System.err.println("❌ Erreur bouton PDF :");
                            ex.printStackTrace();
                        }
                    });

                    deleteBtn.setOnAction(e -> {
                        try {
                            if (callback != null) callback.onDelete(facture);
                        } catch (Exception ex) {
                            System.err.println("❌ Erreur bouton Supprimer :");
                            ex.printStackTrace();
                        }
                    });

                    setGraphic(actionBox);
                }
            }
        });

        factureTable.getColumns().addAll(
                colId, colContrat, colDateEmission,
                colMontant, colMontantPaye, colReste,
                colStatut, colDatePaiement, colActions
        );
        TableViewSupport.configureResponsive(factureTable);
    }

    public void setCallback(FactureCallback callback) {
        this.callback = callback;
    }

    public void refreshTable(List<Facture> factures) {
        factureTable.getItems().setAll(factures == null ? List.of() : factures);
    }

    // ===== MISE À JOUR DES STATISTIQUES =====
    public void updateStats(int total, int payees, int partielles, int impayees,
                            double montantTotal, double montantPaye, double resteAPayer) {
        for (javafx.scene.Node node : statsBar.getChildren()) {
            if (node instanceof Label) {
                Label label = (Label) node;
                String id = label.getId();
                if (id != null) {
                    switch (id) {
                        case "totalLabel" -> label.setText("Total: " + total);
                        case "payeeLabel" -> label.setText("Payées: " + payees);
                        case "partielleLabel" -> label.setText("Partielles: " + partielles);
                        case "impayeeLabel" -> label.setText("Non payées: " + impayees);
                        case "montantLabel" -> label.setText("Total: " + FormatUtil.formatFCFA(montantTotal));
                        case "payeLabel" -> label.setText("Payé: " + FormatUtil.formatFCFA(montantPaye));
                        case "resteLabel" -> label.setText("Reste: " + FormatUtil.formatFCFA(resteAPayer));
                    }
                }
            }
        }
    }

    // ===== GETTERS =====
    public VBox getRoot() { return root; }
    public TextField getSearchField() { return searchField; }
    public Button getSearchButton() { return searchButton; }
    public Button getRefreshButton() { return refreshButton; }
    public ComboBox<String> getStatutFilterComboBox() { return statutFilterComboBox; }
    public TableView<Facture> getFactureTable() { return factureTable; }
}
