package view;

import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import model.Contrat;
import javafx.scene.control.cell.PropertyValueFactory;
import utils.FormatUtil;
import utils.UiIcons;
import org.kordamp.ikonli.fontawesome5.FontAwesomeSolid;

import java.time.format.DateTimeFormatter;
import java.util.List;

public class ClientContratView {

    private VBox root;
    private HBox statsBar;

    // ===== COMPOSANTS DE RECHERCHE =====
    private TextField searchField;
    private Button searchButton;
    private Button refreshButton;
    private ComboBox<String> statutFilterComboBox;

    // ===== TABLEAU DES CONTRATS =====
    private TableView<Contrat> contratTable;
    private TableColumn<Contrat, String> colId;
    private TableColumn<Contrat, String> colReservation;
    private TableColumn<Contrat, String> colVehicule;
    private TableColumn<Contrat, String> colDateSignature;
    private TableColumn<Contrat, String> colDateDebut;
    private TableColumn<Contrat, String> colDateFin;
    private TableColumn<Contrat, String> colMontantProvisoire;   // ← NOUVEAU
    private TableColumn<Contrat, String> colMontantFinal;        // ← NOUVEAU
    private TableColumn<Contrat, String> colEtatRetour;
    private TableColumn<Contrat, String> colKilometrage;
    private TableColumn<Contrat, String> colStatut;
    private TableColumn<Contrat, Void> colActions;

    // ===== FORMATTEUR DE DATE =====
    private DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    // Interface de callback
    public interface ContratCallback {
        void onSearch(String keyword);
        void onFilter(String statut);
        void onRefresh();
        void onChooseReturnParking(Contrat contrat);
    }

    private ContratCallback callback;

    public ClientContratView() {
        initUI();
    }

    private void initUI() {
        root = new VBox();
        root.setSpacing(15);
        root.setPadding(new Insets(10));

        // Titre
        Label titleLabel = new Label("Mes Contrats");
        UiIcons.apply(titleLabel, FontAwesomeSolid.FILE_CONTRACT, "#2878a5", 18);
        titleLabel.setStyle("-fx-font-size: 18; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        // Barre de recherche
        FlowPane searchBar = createSearchBar();

        // Tableau des contrats
        createTable();

        // Statistiques
        statsBar = createStatsBar();

        // Assemblage
        root.getChildren().addAll(
                titleLabel,
                searchBar,
                statsBar,
                contratTable
        );

        VBox.setVgrow(contratTable, Priority.ALWAYS);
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
        searchField.setPromptText("Véhicule, lieu...");
        searchField.setPrefWidth(200);
        searchField.getStyleClass().add("input-field");

        searchButton = new Button("Rechercher");
        UiIcons.apply(searchButton, FontAwesomeSolid.SEARCH, "#ffffff", 14);
        searchButton.setStyle("-fx-background-color: #3498db; -fx-text-fill: white; -fx-pref-height: 32; -fx-padding: 0 15; -fx-background-radius: 4; -fx-cursor: hand;");

        refreshButton = new Button("Rafraîchir");
        UiIcons.apply(refreshButton, FontAwesomeSolid.SYNC_ALT, "#ffffff", 14);
        refreshButton.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white; -fx-pref-height: 32; -fx-padding: 0 15; -fx-background-radius: 4; -fx-cursor: hand;");

        // Filtre par statut
        Label filterLabel = new Label("Filtrer :");
        filterLabel.setStyle("-fx-font-weight: 600; -fx-text-fill: #34495e;");

        statutFilterComboBox = new ComboBox<>();
        statutFilterComboBox.getItems().addAll(
                "Tous", "En cours", "Terminés", "Résiliés"
        );
        statutFilterComboBox.setValue("Tous");
        statutFilterComboBox.setPrefWidth(120);
        statutFilterComboBox.getStyleClass().add("input-field");

        searchBar.getChildren().addAll(searchLabel, searchField, searchButton, refreshButton,
                filterLabel, statutFilterComboBox);
        return searchBar;
    }

    private void createTable() {
        contratTable = new TableView<>();
        contratTable.setPlaceholder(new Label("Aucun contrat à afficher."));
        contratTable.setPrefHeight(350);
        contratTable.getStyleClass().add("table-view");

        // Colonne ID
        colId = new TableColumn<>("ID");
        colId.setCellValueFactory(data -> new SimpleStringProperty(String.valueOf(data.getValue().getIdContrat())));
        colId.setPrefWidth(50);

        // Colonne Réservation
        colReservation = new TableColumn<>("Réservation");
        colReservation.setCellValueFactory(data -> new SimpleStringProperty("#" + data.getValue().getIdReservation()));
        colReservation.setPrefWidth(90);

        // ===== COLONNE VÉHICULE (avec marque + modèle) =====
        colVehicule = new TableColumn<>("Véhicule");
        colVehicule.setCellValueFactory(data -> new SimpleStringProperty(
                displayValue(data.getValue().getVehiculeAffichage(), "N/A")));
        colVehicule.setPrefWidth(150);

        // Colonne Date signature
        colDateSignature = new TableColumn<>("Signature");
        colDateSignature.setCellValueFactory(data -> {
            if (data.getValue().getDateSignature() != null) {
                return new SimpleStringProperty(data.getValue().getDateSignature().format(dateFormatter));
            }
            return new SimpleStringProperty("");
        });
        colDateSignature.setPrefWidth(150);

        // Colonne Date début
        colDateDebut = new TableColumn<>("Début");
        colDateDebut.setCellValueFactory(data -> {
            if (data.getValue().getDateDebutEffective() != null) {
                return new SimpleStringProperty(data.getValue().getDateDebutEffective().format(dateFormatter));
            }
            return new SimpleStringProperty("");
        });
        colDateDebut.setPrefWidth(150);

        // Colonne Date fin
        colDateFin = new TableColumn<>("Fin");
        colDateFin.setCellValueFactory(data -> {
            if (data.getValue().getDateFinEffective() != null) {
                return new SimpleStringProperty(data.getValue().getDateFinEffective().format(dateFormatter));
            }
            return new SimpleStringProperty("");
        });
        colDateFin.setPrefWidth(150);

        // ===== NOUVELLE COLONNE : MONTANT PROVISOIRE =====
        colMontantProvisoire = new TableColumn<>("Montant initial");
        colMontantProvisoire.setCellValueFactory(data -> new SimpleStringProperty(
                FormatUtil.formatFCFA(data.getValue().getMontantProvisoire())
        ));
        colMontantProvisoire.setPrefWidth(130);

        // ===== NOUVELLE COLONNE : MONTANT FINAL =====
        colMontantFinal = new TableColumn<>("Montant final");
        colMontantFinal.setCellValueFactory(data -> {
            Contrat c = data.getValue();
            if (Contrat.STATUT_EN_COURS.equals(c.getStatut())) {
                return new SimpleStringProperty("⏳ En attente");
            } else if (Contrat.STATUT_RESILIE.equals(c.getStatut())) {
                return new SimpleStringProperty("Résilié");
            } else {
                return new SimpleStringProperty(FormatUtil.formatFCFA(c.getMontantTotal()));
            }
        });
        colMontantFinal.setPrefWidth(130);

        // Colonne État retour
        colEtatRetour = new TableColumn<>("Retour");
        colEtatRetour.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().getEtatRetour() == null || data.getValue().getEtatRetour().isEmpty()
                        ? "Non retourné" : data.getValue().getEtatRetour()));
        colEtatRetour.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(String etat, boolean empty) {
                super.updateItem(etat, empty);
                if (empty) {
                    setText(null);
                    setGraphic(null);
                } else if ("Non retourné".equals(etat)) {
                    setText(etat);
                    setGraphic(null);
                } else {
                    setText(null);
                    setGraphic(UiIcons.returnCondition(etat));
                }
            }
        });
        colEtatRetour.setPrefWidth(120);

        // Colonne Kilométrage
        colKilometrage = new TableColumn<>("Km final");
        colKilometrage.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().getKilometrageFinal() > 0 ? String.valueOf(data.getValue().getKilometrageFinal()) : "N/A"
        ));
        colKilometrage.setPrefWidth(90);

        // Colonne Statut
        colStatut = new TableColumn<>("Statut");
        colStatut.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getStatut()));
        colStatut.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(String statut, boolean empty) {
                super.updateItem(statut, empty);
                setText(null);
                setGraphic(empty ? null : UiIcons.contractStatus(statut));
            }
        });
        colStatut.setPrefWidth(120);

        colActions = new TableColumn<>("Retour");
        colActions.setPrefWidth(150);
        colActions.setCellFactory(column -> new TableCell<>() {
            private final Button chooseButton = new Button("Choisir le parking");
            {
                chooseButton.setStyle("-fx-background-color: #2878a5; -fx-text-fill: white; "
                        + "-fx-padding: 5 10; -fx-background-radius: 4; -fx-cursor: hand;");
                chooseButton.setOnAction(event -> {
                    Contrat contrat = getTableView().getItems().get(getIndex());
                    if (callback != null && contrat != null) callback.onChooseReturnParking(contrat);
                });
            }
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setGraphic(null);
                } else {
                    Contrat contrat = getTableView().getItems().get(getIndex());
                    boolean enCours = contrat != null && Contrat.STATUT_EN_COURS.equals(contrat.getStatut());
                    chooseButton.setDisable(!enCours);
                    chooseButton.setVisible(enCours);
                    chooseButton.setManaged(enCours);
                    setGraphic(enCours ? chooseButton : null);
                }
            }
        });

        contratTable.getColumns().addAll(
                colId, colReservation, colVehicule,
                colDateSignature, colDateDebut, colDateFin,
                colMontantProvisoire, colMontantFinal,
                colEtatRetour, colKilometrage, colStatut, colActions
        );
        TableViewSupport.configureResponsive(contratTable);
    }

    private String displayValue(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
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

        Label actifLabel = new Label("En cours: 0");
        UiIcons.apply(actifLabel, FontAwesomeSolid.CLOCK, "#d97706", 13);
        actifLabel.setStyle("-fx-text-fill: #2ecc71;");
        actifLabel.setId("actifLabel");

        Label clotureLabel = new Label("Terminés: 0");
        UiIcons.apply(clotureLabel, FontAwesomeSolid.CHECK_CIRCLE, "#16a34a", 13);
        clotureLabel.setStyle("-fx-text-fill: #95a5a6;");
        clotureLabel.setId("clotureLabel");

        Label resilieLabel = new Label("Résiliés: 0");
        UiIcons.apply(resilieLabel, FontAwesomeSolid.BAN, "#64748b", 13);
        resilieLabel.setStyle("-fx-text-fill: #e74c3c;");
        resilieLabel.setId("resilieLabel");

        statsBar.getChildren().addAll(statsLabel, totalLabel, actifLabel, clotureLabel, resilieLabel);
        return statsBar;
    }

    public void setCallback(ContratCallback callback) {
        this.callback = callback;
    }

    public void refreshTable(List<Contrat> contrats) {
        contratTable.getItems().setAll(contrats == null ? List.of() : contrats);
    }

    public void updateStats(int total, int enCours, int termines, int resilies) {
        for (javafx.scene.Node node : statsBar.getChildren()) {
            if (node instanceof Label) {
                Label label = (Label) node;
                String id = label.getId();
                if (id != null) {
                    switch (id) {
                        case "totalLabel" -> label.setText("Total: " + total);
                        case "actifLabel" -> label.setText("En cours: " + enCours);
                        case "clotureLabel" -> label.setText("Terminés: " + termines);
                        case "resilieLabel" -> label.setText("Résiliés: " + resilies);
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
    public TableView<Contrat> getContratTable() { return contratTable; }
}
