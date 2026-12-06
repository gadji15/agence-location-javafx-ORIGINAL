package view;

import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import model.Facture;
import utils.FormatUtil;
import utils.UiIcons;
import org.kordamp.ikonli.fontawesome5.FontAwesomeSolid;

import java.time.format.DateTimeFormatter;
import java.util.List;

public class ClientFactureView {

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
    private TableColumn<Facture, String> colResteAPayer;
    private TableColumn<Facture, String> colStatut;
    private TableColumn<Facture, String> colDatePaiement;
    private TableColumn<Facture, Void> colActions;

    // ===== FORMATTEUR DE DATE =====
    private DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    // Interface de callback
    public interface FactureCallback {
        void onSearch(String keyword);
        void onFilter(String statut);
        void onRefresh();
        void onTelechargerPDF(Facture facture);
    }

    private FactureCallback callback;

    public ClientFactureView() {
        initUI();
    }

    private void initUI() {
        root = new VBox();
        root.setSpacing(15);
        root.setPadding(new Insets(10));

        // Titre
        Label titleLabel = new Label("Mes Factures");
        UiIcons.apply(titleLabel, FontAwesomeSolid.FILE_INVOICE, "#2878a5", 18);
        titleLabel.setStyle("-fx-font-size: 18; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        // Barre de recherche
        FlowPane searchBar = createSearchBar();

        // Tableau des factures
        createTable();

        // Statistiques
        statsBar = createStatsBar();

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
        searchField.setPromptText("Contrat, montant...");
        searchField.setPrefWidth(200);
        searchField.getStyleClass().add("input-field");

        searchButton = new Button("Rechercher");
        UiIcons.apply(searchButton, FontAwesomeSolid.SEARCH, "#ffffff", 14);
        searchButton.getStyleClass().add("action-button");
        searchButton.setStyle("-fx-background-color: #3498db; -fx-text-fill: white; -fx-pref-height: 32; -fx-padding: 0 15; -fx-background-radius: 4; -fx-cursor: hand;");

        refreshButton = new Button("Rafraîchir");
        UiIcons.apply(refreshButton, FontAwesomeSolid.SYNC_ALT, "#ffffff", 14);
        refreshButton.getStyleClass().add("action-button");
        refreshButton.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white; -fx-pref-height: 32; -fx-padding: 0 15; -fx-background-radius: 4; -fx-cursor: hand;");

        // Filtre par statut
        Label filterLabel = new Label("Filtrer :");
        filterLabel.setStyle("-fx-font-weight: 600; -fx-text-fill: #34495e;");

        statutFilterComboBox = new ComboBox<>();
        statutFilterComboBox.getItems().addAll(
                "Tous", Facture.STATUT_PAYEE, "PARTIELLE", Facture.STATUT_NON_PAYEE
        );
        statutFilterComboBox.setValue("Tous");
        statutFilterComboBox.setPrefWidth(140);
        statutFilterComboBox.getStyleClass().add("input-field");

        searchBar.getChildren().addAll(searchLabel, searchField, searchButton, refreshButton,
                filterLabel, statutFilterComboBox);
        return searchBar;
    }

    private void createTable() {
        factureTable = new TableView<>();
        factureTable.setPlaceholder(new Label("Aucune facture à afficher."));
        factureTable.setPrefHeight(350);
        factureTable.getStyleClass().add("table-view");

        // Colonne ID
        colId = new TableColumn<>("ID");
        colId.setCellValueFactory(data -> new SimpleStringProperty(String.valueOf(data.getValue().getIdFacture())));
        colId.setPrefWidth(50);

        // Colonne Contrat
        colContrat = new TableColumn<>("Contrat");
        colContrat.setCellValueFactory(data -> new SimpleStringProperty("#" + data.getValue().getIdContrat()));
        colContrat.setPrefWidth(100);

        // Colonne Date émission
        colDateEmission = new TableColumn<>("Émise le");
        colDateEmission.setCellValueFactory(data -> {
            if (data.getValue().getDateEmission() != null) {
                return new SimpleStringProperty(data.getValue().getDateEmission().format(dateFormatter));
            }
            return new SimpleStringProperty("");
        });
        colDateEmission.setPrefWidth(150);

        // Colonne Montant
        colMontant = new TableColumn<>("Montant");
        colMontant.setCellValueFactory(data ->
                new SimpleStringProperty(FormatUtil.formatFCFA(data.getValue().getMontantTotal())));
        colMontant.setPrefWidth(130);

        colResteAPayer = new TableColumn<>("Reste à payer");
        colResteAPayer.setCellValueFactory(data ->
                new SimpleStringProperty(FormatUtil.formatFCFA(data.getValue().getResteAPayer())));
        colResteAPayer.setPrefWidth(130);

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
        colStatut.setPrefWidth(130);

        // Colonne Date paiement
        colDatePaiement = new TableColumn<>("Payée le");
        colDatePaiement.setCellValueFactory(data -> {
            if (data.getValue().getDatePaiement() != null) {
                return new SimpleStringProperty(data.getValue().getDatePaiement().format(dateFormatter));
            }
            return new SimpleStringProperty("N/A");
        });
        colDatePaiement.setPrefWidth(150);

        // Colonne Actions
        colActions = new TableColumn<>("Actions");
        colActions.setPrefWidth(150);
        colActions.setCellFactory(param -> new TableCell<Facture, Void>() {
            private final Button pdfBtn = new Button("PDF");
            private final HBox actionBox = new HBox(5, pdfBtn);

            {
                pdfBtn.setStyle("-fx-background-color: #3498db; -fx-text-fill: white; -fx-cursor: hand; -fx-padding: 4 12; -fx-background-radius: 3; -fx-font-size: 11;");
                UiIcons.apply(pdfBtn, FontAwesomeSolid.FILE_PDF, "#ffffff", 14);
                actionBox.setAlignment(Pos.CENTER);
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setGraphic(null);
                } else {
                    Facture facture = getTableView().getItems().get(getIndex());

                    pdfBtn.setOnAction(e -> {
                        if (callback != null && facture != null) {
                            callback.onTelechargerPDF(facture);
                        }
                    });

                    setGraphic(actionBox);
                }
            }
        });

        factureTable.getColumns().addAll(colId, colContrat, colDateEmission, colMontant,
                colResteAPayer, colStatut, colDatePaiement, colActions);
        TableViewSupport.configureResponsive(factureTable);
    }

    private HBox createStatsBar() {
        HBox statsBar = new HBox();
        statsBar.setSpacing(20);
        statsBar.setAlignment(Pos.CENTER_LEFT);
        statsBar.setPadding(new Insets(5, 0, 10, 0));

        Label statsLabel = new Label("Mes statistiques :");
        UiIcons.apply(statsLabel, FontAwesomeSolid.CHART_BAR, "#2878a5", 15);
        statsLabel.setStyle("-fx-font-weight: 600; -fx-text-fill: #34495e;");

        Label totalLabel = new Label("Total: 0");
        totalLabel.setStyle("-fx-text-fill: #2c3e50;");
        totalLabel.setId("totalLabel");

        Label payeeLabel = new Label("Payées: 0");
        UiIcons.apply(payeeLabel, FontAwesomeSolid.CHECK_CIRCLE, "#16a34a", 13);
        payeeLabel.setStyle("-fx-text-fill: #2ecc71;");
        payeeLabel.setId("payeeLabel");

        Label impayeeLabel = new Label("À régler: 0");
        UiIcons.apply(impayeeLabel, FontAwesomeSolid.EXCLAMATION_TRIANGLE, "#dc2626", 13);
        impayeeLabel.setStyle("-fx-text-fill: #e74c3c;");
        impayeeLabel.setId("impayeeLabel");

        statsBar.getChildren().addAll(statsLabel, totalLabel, payeeLabel, impayeeLabel);
        return statsBar;
    }

    public void setCallback(FactureCallback callback) {
        this.callback = callback;
    }

    public void refreshTable(List<Facture> factures) {
        factureTable.getItems().setAll(factures == null ? List.of() : factures);
    }

    public void updateStats(int total, int payees, int impayees) {
        for (javafx.scene.Node node : statsBar.getChildren()) {
            if (node instanceof Label) {
                Label label = (Label) node;
                String id = label.getId();
                if (id != null) {
                    switch (id) {
                        case "totalLabel" -> label.setText("Total: " + total);
                        case "payeeLabel" -> label.setText("Payées: " + payees);
                        case "impayeeLabel" -> label.setText("À régler: " + impayees);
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
