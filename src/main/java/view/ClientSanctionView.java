package view;

import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import model.Sanction;
import utils.FormatUtil;
import utils.UiIcons;
import org.kordamp.ikonli.fontawesome5.FontAwesomeSolid;

import java.time.format.DateTimeFormatter;
import java.util.List;

public class ClientSanctionView {

    private VBox root;
    private HBox statsBar;

    // ===== COMPOSANTS DE RECHERCHE =====
    private TextField searchField;
    private Button searchButton;
    private Button refreshButton;
    private ComboBox<String> statutFilterComboBox;

    // ===== TABLEAU DES SANCTIONS =====
    private TableView<Sanction> sanctionTable;
    private TableColumn<Sanction, String> colId;
    private TableColumn<Sanction, String> colType;
    private TableColumn<Sanction, String> colMontant;
    private TableColumn<Sanction, String> colDescription;
    private TableColumn<Sanction, String> colDate;
    private TableColumn<Sanction, String> colStatut;

    // ===== FORMATTEUR DE DATE =====
    private DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    // Interface de callback
    public interface SanctionCallback {
        void onSearch(String keyword);
        void onFilter(String statut);
        void onRefresh();
    }

    private SanctionCallback callback;

    public ClientSanctionView() {
        initUI();
    }

    private void initUI() {
        root = new VBox();
        root.setSpacing(15);
        root.setPadding(new Insets(10));

        // Titre
        Label titleLabel = new Label("Mes Sanctions");
        UiIcons.apply(titleLabel, FontAwesomeSolid.GAVEL, "#2878a5", 18);
        titleLabel.setStyle("-fx-font-size: 18; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        // Barre de recherche
        FlowPane searchBar = createSearchBar();

        // Tableau des sanctions
        createTable();

        // Statistiques
        statsBar = createStatsBar();

        // Assemblage
        root.getChildren().addAll(
                titleLabel,
                searchBar,
                statsBar,
                sanctionTable
        );

        VBox.setVgrow(sanctionTable, Priority.ALWAYS);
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
        searchField.setPromptText("Type, description...");
        searchField.setPrefWidth(200);
        searchField.getStyleClass().add("input-field");

        searchButton = new Button("Rechercher");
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
        statutFilterComboBox.getItems().addAll("Tous", "ACTIVE", "LEVEE", "REDUITE");
        statutFilterComboBox.setValue("Tous");
        statutFilterComboBox.setPrefWidth(120);
        statutFilterComboBox.getStyleClass().add("input-field");

        searchBar.getChildren().addAll(searchLabel, searchField, searchButton, refreshButton,
                filterLabel, statutFilterComboBox);
        return searchBar;
    }

    private void createTable() {
        sanctionTable = new TableView<>();
        sanctionTable.setPlaceholder(new Label("Aucune sanction à afficher."));
        sanctionTable.setPrefHeight(350);
        sanctionTable.getStyleClass().add("table-view");

        // Colonne ID
        colId = new TableColumn<>("ID");
        colId.setCellValueFactory(data -> new SimpleStringProperty(String.valueOf(data.getValue().getIdSanction())));
        colId.setPrefWidth(50);

        // Colonne Type
        colType = new TableColumn<>("Type");
        colType.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getType()));
        colType.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(String type, boolean empty) {
                super.updateItem(type, empty);
                setText(null);
                setGraphic(empty ? null : UiIcons.sanctionType(type));
            }
        });
        colType.setPrefWidth(140);

        // Colonne Montant
        colMontant = new TableColumn<>("Montant");
        colMontant.setCellValueFactory(data -> new SimpleStringProperty(
                FormatUtil.formatFCFA(data.getValue().getMontant())));
        colMontant.setPrefWidth(100);

        // Colonne Description
        colDescription = new TableColumn<>("Description");
        colDescription.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getDescription()));
        colDescription.setPrefWidth(250);

        // Colonne Date
        colDate = new TableColumn<>("Date");
        colDate.setCellValueFactory(data -> {
            if (data.getValue().getDateEnregistrement() != null) {
                return new SimpleStringProperty(data.getValue().getDateEnregistrement().format(dateFormatter));
            }
            return new SimpleStringProperty("");
        });
        colDate.setPrefWidth(150);

        // Colonne Statut
        colStatut = new TableColumn<>("Statut");
        colStatut.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getStatut()));
        colStatut.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(String statut, boolean empty) {
                super.updateItem(statut, empty);
                setText(null);
                setGraphic(empty ? null : UiIcons.sanctionStatus(statut));
            }
        });
        colStatut.setPrefWidth(130);

        sanctionTable.getColumns().addAll(colId, colType, colMontant, colDescription, colDate, colStatut);
        TableViewSupport.configureResponsive(sanctionTable);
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

        Label activeLabel = new Label("Actives: 0");
        UiIcons.apply(activeLabel, FontAwesomeSolid.EXCLAMATION_TRIANGLE, "#dc2626", 13);
        activeLabel.setStyle("-fx-text-fill: #e74c3c;");
        activeLabel.setId("activeLabel");

        Label leveeLabel = new Label("Levées: 0");
        UiIcons.apply(leveeLabel, FontAwesomeSolid.CHECK_CIRCLE, "#16a34a", 13);
        leveeLabel.setStyle("-fx-text-fill: #2ecc71;");
        leveeLabel.setId("leveeLabel");

        Label reduiteLabel = new Label("Réduites: 0");
        UiIcons.apply(reduiteLabel, FontAwesomeSolid.MINUS_CIRCLE, "#d97706", 13);
        reduiteLabel.setStyle("-fx-text-fill: #f39c12;");
        reduiteLabel.setId("reduiteLabel");

        statsBar.getChildren().addAll(statsLabel, totalLabel, activeLabel, leveeLabel, reduiteLabel);
        return statsBar;
    }

    public void setCallback(SanctionCallback callback) {
        this.callback = callback;
    }

    public void refreshTable(List<Sanction> sanctions) {
        sanctionTable.getItems().setAll(sanctions == null ? List.of() : sanctions);
    }

    public void updateStats(int total, int actives, int levees, int reduites) {
        for (javafx.scene.Node node : statsBar.getChildren()) {
            if (node instanceof Label) {
                Label label = (Label) node;
                String id = label.getId();
                if (id != null) {
                    switch (id) {
                        case "totalLabel" -> label.setText("Total: " + total);
                        case "activeLabel" -> label.setText("Actives: " + actives);
                        case "leveeLabel" -> label.setText("Levées: " + levees);
                        case "reduiteLabel" -> label.setText("Réduites: " + reduites);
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
    public TableView<Sanction> getSanctionTable() { return sanctionTable; }
}
