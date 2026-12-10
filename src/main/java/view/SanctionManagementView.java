package view;

import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.StringConverter;
import model.Client;
import model.Sanction;
import utils.FormModalDialog;
import utils.FormatUtil;
import utils.UiIcons;
import org.kordamp.ikonli.fontawesome5.FontAwesomeSolid;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public class SanctionManagementView {

    private VBox root;
    private HBox statsBar;

    // Composants de recherche
    private TextField searchField;
    private Button searchButton;
    private Button refreshButton;
    private ComboBox<String> statutFilterComboBox;

    // Tableau des sanctions
    private TableView<Sanction> sanctionTable;
    private TableColumn<Sanction, String> colId;
    private TableColumn<Sanction, String> colClient;
    private TableColumn<Sanction, String> colContrat;
    private TableColumn<Sanction, String> colType;
    private TableColumn<Sanction, String> colMontant;
    private TableColumn<Sanction, String> colDescription;
    private TableColumn<Sanction, String> colDate;
    private TableColumn<Sanction, String> colStatut;
    private TableColumn<Sanction, Void> colActions;

    // Composants du formulaire
    private ComboBox<Client> clientComboBox;
    private List<Client> availableClients = new ArrayList<>();
    private boolean updatingClientChoices;
    private String referenceDataError;
    private ComboBox<String> typeComboBox;
    private TextField montantField;
    private TextArea descriptionArea;
    private ComboBox<String> statutComboBox;

    private Button saveButton;
    private Button cancelButton;
    private Button deleteButton;

    private Label formTitleLabel;
    private Label errorLabel;
    private VBox formContainer;
    private Dialog<Void> formDialog;
    private GridPane formGrid;

    // Formatteur de date
    private DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    // Sanction sélectionnée
    private Sanction selectedSanction;

    // Interface de callback pour les actions
    public interface SanctionCallback {
        void onSave(Sanction sanction);
        void onUpdate(Sanction sanction);
        void onDelete(Sanction sanction);
        void onLever(Sanction sanction);
        void onReduire(Sanction sanction);
    }

    private SanctionCallback callback;

    public SanctionManagementView() {
        initUI();
    }

    private void initUI() {
        root = new VBox();
        root.setSpacing(15);
        root.setPadding(new Insets(10));

        // Titre
        Label titleLabel = new Label("Gestion des Sanctions");
        UiIcons.apply(titleLabel, FontAwesomeSolid.GAVEL, "#2878a5", 18);
        titleLabel.setStyle("-fx-font-size: 18; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        // Barre de recherche
        FlowPane searchBar = createSearchBar();

        // Tableau des sanctions
        createTable();

        // Formulaire
        createForm();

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
        searchField.setPromptText("Client, type ou description...");
        searchField.setPrefWidth(250);
        searchField.getStyleClass().add("input-field");

        searchButton = new Button("Rechercher");
        UiIcons.apply(searchButton, FontAwesomeSolid.SEARCH, "#ffffff", 14);
        searchButton.getStyleClass().add("action-button");
        searchButton.setStyle("-fx-background-color: #3498db; -fx-text-fill: white; " +
                "-fx-pref-height: 32; -fx-padding: 0 15; -fx-background-radius: 4; -fx-cursor: hand;");

        refreshButton = new Button("Rafraîchir");
        UiIcons.apply(refreshButton, FontAwesomeSolid.SYNC_ALT, "#ffffff", 14);
        refreshButton.getStyleClass().add("action-button");
        refreshButton.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white; " +
                "-fx-pref-height: 32; -fx-padding: 0 15; -fx-background-radius: 4; -fx-cursor: hand;");

        // Filtre par statut
        Label filterLabel = new Label("Filtrer :");
        filterLabel.setStyle("-fx-font-weight: 600; -fx-text-fill: #34495e;");

        statutFilterComboBox = new ComboBox<>();
        statutFilterComboBox.getItems().addAll("Tous", "ACTIVE", "LEVEE", "REDUITE");
        statutFilterComboBox.setValue("Tous");
        statutFilterComboBox.setPrefWidth(120);
        statutFilterComboBox.getStyleClass().add("input-field");

        Button addButton = new Button("Ajouter une sanction");
        UiIcons.apply(addButton, FontAwesomeSolid.PLUS, "#ffffff", 14);
        addButton.getStyleClass().add("action-button");
        addButton.setStyle("-fx-background-color: #2980b9; -fx-text-fill: white; " +
                "-fx-pref-height: 32; -fx-padding: 0 20; -fx-background-radius: 4; " +
                "-fx-cursor: hand; -fx-font-weight: bold;");
        addButton.setOnAction(e -> showAddForm());

        searchBar.getChildren().addAll(searchLabel, searchField, searchButton, refreshButton,
                filterLabel, statutFilterComboBox, addButton);
        return searchBar;
    }

    private HBox createStatsBar() {
        HBox statsBar = new HBox();
        statsBar.setSpacing(20);
        statsBar.setAlignment(Pos.CENTER_LEFT);
        statsBar.setPadding(new Insets(5, 0, 10, 0));

        Label statsLabel = new Label("Statistiques :");
        UiIcons.apply(statsLabel, FontAwesomeSolid.CHART_BAR, "#2878a5", 15);
        statsLabel.setStyle("-fx-font-weight: 600; -fx-text-fill: #34495e;");

        Label totalLabel = new Label("Total: 0");
        totalLabel.setStyle("-fx-text-fill: #2c3e50;");
        totalLabel.setId("totalLabel");

        Label activeLabel = new Label("Actives: 0");
        UiIcons.apply(activeLabel, FontAwesomeSolid.EXCLAMATION_TRIANGLE, "#dc2626", 13);
        activeLabel.setStyle("-fx-text-fill: #e74c3c;");
        activeLabel.setId("activeLabel");

        Label leveeLabel = new Label("Clôturées: 0");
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

    private void createTable() {
        sanctionTable = new TableView<>();
        sanctionTable.setPlaceholder(new Label("Aucune sanction à afficher."));
        sanctionTable.setPrefHeight(250);
        sanctionTable.getStyleClass().add("table-view");

        // Colonne ID
        colId = new TableColumn<>("ID");
        colId.setCellValueFactory(data -> new SimpleStringProperty(
                String.valueOf(data.getValue().getIdSanction())));
        colId.setPrefWidth(50);

        // Colonne Client
        colClient = new TableColumn<>("Client");
        colClient.setCellValueFactory(data -> new SimpleStringProperty(
                String.valueOf(data.getValue().getIdClient())));
        colClient.setPrefWidth(80);

        // Colonne Contrat
        colContrat = new TableColumn<>("Contrat");
        colContrat.setCellValueFactory(data -> {
            Integer idContrat = data.getValue().getIdContrat();
            return new SimpleStringProperty(idContrat != null ? "#" + idContrat : "N/A");
        });
        colContrat.setPrefWidth(80);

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
        colType.setPrefWidth(150);

        // Colonne Montant (en FCFA)
        colMontant = new TableColumn<>("Montant");
        colMontant.setCellValueFactory(data -> new SimpleStringProperty(
                FormatUtil.formatFCFA(data.getValue().getMontant())
        ));
        colMontant.setPrefWidth(110);

        // Colonne Description
        colDescription = new TableColumn<>("Description");
        colDescription.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().getDescription()));
        colDescription.setPrefWidth(180);

        // Colonne Date
        colDate = new TableColumn<>("Date");
        colDate.setCellValueFactory(data -> {
            if (data.getValue().getDateEnregistrement() != null) {
                return new SimpleStringProperty(
                        data.getValue().getDateEnregistrement().format(dateFormatter));
            }
            return new SimpleStringProperty("");
        });
        colDate.setPrefWidth(140);

        // Colonne Statut : affiche "CLÔTURÉE" quand LEVEE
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
        colStatut.setPrefWidth(140);

        // Colonne Actions
        // ✅ RÈGLES MÉTIER :
        //   - ACTIVE  : Modifier + Lever + Réduire + Supprimer
        //   - REDUITE : Modifier + Lever + Supprimer
        //   - LEVEE   : Modifier + Supprimer  ← Supprimer reste visible
        colActions = new TableColumn<>("Actions");
        colActions.setPrefWidth(320);
        colActions.setCellFactory(param -> new TableCell<Sanction, Void>() {
            private final Button editBtn = new Button("Modifier");
            private final Button leverBtn = new Button("Lever");
            private final Button reduireBtn = new Button("Réduire");
            private final Button deleteBtn = new Button();
            private final HBox actionBox = new HBox(5, editBtn, leverBtn, reduireBtn, deleteBtn);

            {
                editBtn.setStyle("-fx-background-color: #f39c12; -fx-text-fill: white; " +
                        "-fx-cursor: hand; -fx-padding: 4 8; -fx-background-radius: 3; -fx-font-size: 10;");
                leverBtn.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white; " +
                        "-fx-cursor: hand; -fx-padding: 4 8; -fx-background-radius: 3; -fx-font-size: 10;");
                reduireBtn.setStyle("-fx-background-color: #f39c12; -fx-text-fill: white; " +
                        "-fx-cursor: hand; -fx-padding: 4 8; -fx-background-radius: 3; -fx-font-size: 10;");
                deleteBtn.setStyle("-fx-background-color: #e74c3c; -fx-text-fill: white; " +
                        "-fx-cursor: hand; -fx-padding: 4 8; -fx-background-radius: 3; -fx-font-size: 10;");
                UiIcons.apply(editBtn, FontAwesomeSolid.EDIT, "#ffffff", 12);
                UiIcons.apply(leverBtn, FontAwesomeSolid.CHECK, "#ffffff", 12);
                UiIcons.apply(reduireBtn, FontAwesomeSolid.MINUS_CIRCLE, "#ffffff", 12);
                UiIcons.apply(deleteBtn, FontAwesomeSolid.TRASH_ALT, "#ffffff", 12);
                deleteBtn.setAccessibleText("Supprimer la sanction");
                deleteBtn.setTooltip(new Tooltip("Supprimer la sanction"));
                actionBox.setAlignment(Pos.CENTER);
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setGraphic(null);
                } else {
                    Sanction sanction = getTableView().getItems().get(getIndex());
                    String statut = sanction.getStatut();

                    editBtn.setVisible(true);
                    leverBtn.setVisible("ACTIVE".equals(statut) || "REDUITE".equals(statut));
                    reduireBtn.setVisible("ACTIVE".equals(statut));
                    deleteBtn.setVisible(true);   // ✅ Toujours visible

                    editBtn.setOnAction(e -> {
                        try {
                            if (sanction != null) showEditForm(sanction);
                        } catch (Exception ex) {
                            System.err.println("❌ Erreur bouton Modifier :");
                            ex.printStackTrace();
                        }
                    });
                    leverBtn.setOnAction(e -> {
                        try {
                            if (callback != null && sanction != null) callback.onLever(sanction);
                        } catch (Exception ex) {
                            System.err.println("❌ Erreur bouton Lever :");
                            ex.printStackTrace();
                        }
                    });
                    reduireBtn.setOnAction(e -> {
                        try {
                            if (callback != null && sanction != null) callback.onReduire(sanction);
                        } catch (Exception ex) {
                            System.err.println("❌ Erreur bouton Réduire :");
                            ex.printStackTrace();
                        }
                    });
                    deleteBtn.setOnAction(e -> {
                        try {
                            if (callback != null && sanction != null) callback.onDelete(sanction);
                        } catch (Exception ex) {
                            System.err.println("❌ Erreur bouton Supprimer :");
                            ex.printStackTrace();
                        }
                    });

                    setGraphic(actionBox);
                }
            }
        });

        sanctionTable.getColumns().addAll(colId, colClient, colContrat, colType, colMontant,
                colDescription, colDate, colStatut, colActions);
        TableViewSupport.configureResponsive(sanctionTable);
    }

    private void createForm() {
        formContainer = new VBox();
        formContainer.setSpacing(12);
        formContainer.setPadding(new Insets(15));
        formContainer.setStyle("-fx-background-color: #f8f9fa; -fx-background-radius: 8; " +
                "-fx-border-color: #e0e5ec; -fx-border-radius: 8; -fx-border-width: 1;");
        formContainer.setVisible(false);
        formContainer.setManaged(false);

        formTitleLabel = new Label("Nouvelle sanction");
        formTitleLabel.setStyle("-fx-font-size: 16; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        formGrid = new GridPane();
        formGrid.setHgap(15);
        formGrid.setVgap(10);
        formGrid.setPadding(new Insets(10, 0, 10, 0));

        int row = 0;

        // Recherche client par nom, e-mail, téléphone ou identifiant.
        Label clientLabel = new Label("Client *");
        clientLabel.setStyle("-fx-font-weight: 600; -fx-text-fill: #34495e;");
        clientComboBox = new ComboBox<>();
        clientComboBox.setEditable(true);
        clientComboBox.setPromptText("Rechercher un client (nom, e-mail ou ID)...");
        clientComboBox.setPrefWidth(430);
        clientComboBox.setMaxWidth(Double.MAX_VALUE);
        clientComboBox.getStyleClass().add("input-field");
        clientComboBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(Client client) {
                return client == null ? "" : formatClientChoice(client);
            }

            @Override
            public Client fromString(String value) {
                return findClientByDisplay(value);
            }
        });
        clientComboBox.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(Client client, boolean empty) {
                super.updateItem(client, empty);
                setText(empty || client == null ? null : formatClientChoice(client));
            }
        });
        clientComboBox.getEditor().textProperty().addListener((obs, oldText, newText) -> {
            if (updatingClientChoices) return;
            Client selected = clientComboBox.getValue();
            if (selected != null && !formatClientChoice(selected).equals(newText)) {
                updatingClientChoices = true;
                clientComboBox.setValue(null);
                updatingClientChoices = false;
            }
            filterClientChoices(newText);
        });
        clientComboBox.valueProperty().addListener((obs, oldClient, newClient) -> {
            if (updatingClientChoices || newClient == null) return;
            updatingClientChoices = true;
            clientComboBox.getEditor().setText(formatClientChoice(newClient));
            updatingClientChoices = false;
        });
        formGrid.add(clientLabel, 0, row);
        formGrid.add(clientComboBox, 1, row);

        // Type
        row++;
        Label typeLabel = new Label("Type *");
        typeLabel.setStyle("-fx-font-weight: 600; -fx-text-fill: #34495e;");
        typeComboBox = new ComboBox<>();
        typeComboBox.getItems().addAll("RETARD", "DEGRADATION", "AUTRE");
        typeComboBox.setPromptText("Sélectionner...");
        typeComboBox.setPrefWidth(150);
        typeComboBox.getStyleClass().add("input-field");

        formGrid.add(typeLabel, 0, row);
        formGrid.add(typeComboBox, 1, row);

        // Montant
        row++;
        Label montantLabel = new Label("Montant (FCFA) *");
        montantLabel.setStyle("-fx-font-weight: 600; -fx-text-fill: #34495e;");
        montantField = new TextField();
        montantField.setPromptText("Ex: 5000");
        montantField.setPrefWidth(150);
        montantField.getStyleClass().add("input-field");

        formGrid.add(montantLabel, 0, row);
        formGrid.add(montantField, 1, row);

        // Description
        row++;
        Label descriptionLabel = new Label("Description *");
        descriptionLabel.setStyle("-fx-font-weight: 600; -fx-text-fill: #34495e;");
        descriptionArea = new TextArea();
        descriptionArea.setPromptText("Description de la sanction...");
        descriptionArea.setPrefWidth(400);
        descriptionArea.setPrefHeight(60);
        descriptionArea.setWrapText(true);
        descriptionArea.getStyleClass().add("input-field");

        formGrid.add(descriptionLabel, 0, row);
        formGrid.add(descriptionArea, 1, row);

        // Statut
        row++;
        Label statutLabel = new Label("Statut *");
        statutLabel.setStyle("-fx-font-weight: 600; -fx-text-fill: #34495e;");
        statutComboBox = new ComboBox<>();
        statutComboBox.getItems().addAll("ACTIVE", "LEVEE", "REDUITE");
        statutComboBox.setValue("ACTIVE");
        statutComboBox.setPrefWidth(150);
        statutComboBox.getStyleClass().add("input-field");

        formGrid.add(statutLabel, 0, row);
        formGrid.add(statutComboBox, 1, row);

        // Message d'erreur
        errorLabel = new Label();
        errorLabel.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 12; -fx-padding: 5 0 0 0;");
        errorLabel.setVisible(false);

        // Boutons
        HBox buttonBox = new HBox();
        buttonBox.setSpacing(10);
        buttonBox.setAlignment(Pos.CENTER_RIGHT);

        saveButton = new Button("Enregistrer");
        saveButton.setDisable(true);
        UiIcons.apply(saveButton, FontAwesomeSolid.SAVE, "#ffffff", 14);
        saveButton.getStyleClass().add("action-button");
        saveButton.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white; " +
                "-fx-pref-height: 36; -fx-padding: 0 25; -fx-background-radius: 4; " +
                "-fx-cursor: hand; -fx-font-weight: bold;");

        cancelButton = new Button("Annuler");
        UiIcons.apply(cancelButton, FontAwesomeSolid.TIMES, "#ffffff", 14);
        cancelButton.getStyleClass().add("action-button");
        cancelButton.setStyle("-fx-background-color: #95a5a6; -fx-text-fill: white; " +
                "-fx-pref-height: 36; -fx-padding: 0 25; -fx-background-radius: 4; -fx-cursor: hand;");
        cancelButton.setOnAction(e -> hideForm());

        deleteButton = new Button("Supprimer");
        UiIcons.apply(deleteButton, FontAwesomeSolid.TRASH_ALT, "#ffffff", 14);
        deleteButton.getStyleClass().add("action-button");
        deleteButton.setStyle("-fx-background-color: #e74c3c; -fx-text-fill: white; " +
                "-fx-pref-height: 36; -fx-padding: 0 20; -fx-background-radius: 4; " +
                "-fx-cursor: hand; -fx-font-weight: bold;");
        deleteButton.setVisible(false);
        deleteButton.setManaged(false);

        buttonBox.getChildren().addAll(deleteButton, cancelButton, saveButton);

        formContainer.getChildren().addAll(formTitleLabel, formGrid, errorLabel, buttonBox);
    }

    // ===== MÉTHODES D'AFFICHAGE =====

    public void showAddForm() {
        clearForm();
        formTitleLabel.setText("Nouvelle sanction");
        UiIcons.apply(formTitleLabel, FontAwesomeSolid.PLUS, "#2878a5", 16);
        selectedSanction = null;
        deleteButton.setVisible(false);
        deleteButton.setManaged(false);
        showForm();
    }

    public void showEditForm(Sanction sanction) {
        if (sanction == null) return;

        selectedSanction = sanction;
        formTitleLabel.setText("Modifier la sanction #" + sanction.getIdSanction());
        UiIcons.apply(formTitleLabel, FontAwesomeSolid.EDIT, "#2878a5", 16);

        Client sanctionClient = findClientById(sanction.getIdClient());
        if (sanctionClient != null) selectClient(sanctionClient);
        typeComboBox.setValue(sanction.getType());
        montantField.setText(String.valueOf((long) sanction.getMontant()));
        descriptionArea.setText(sanction.getDescription());
        statutComboBox.setValue(sanction.getStatut());

        // ✅ Supprimer reste visible même si clôturée
        deleteButton.setVisible(true);
        deleteButton.setManaged(true);
        showForm();
    }

    private void showForm() {
        formContainer.setVisible(true);
        formContainer.setManaged(true);
        if (formDialog == null) {
            formDialog = FormModalDialog.create(root, formContainer, 600);
            formDialog.setOnHidden(event -> resetForm());
        }
        formDialog.setTitle(formTitleLabel.getText());
        if (referenceDataError != null) {
            errorLabel.setText(referenceDataError);
            errorLabel.setVisible(true);
        }
        if (!formDialog.isShowing()) {
            formDialog.show();
        }
    }

    public void hideForm() {
        if (formDialog != null && formDialog.isShowing()) {
            formDialog.close();
        } else {
            resetForm();
        }
    }

    private void resetForm() {
        formContainer.setVisible(false);
        formContainer.setManaged(false);
        clearForm();
    }

    private void clearForm() {
        updatingClientChoices = true;
        clientComboBox.setValue(null);
        clientComboBox.getEditor().clear();
        clientComboBox.getItems().setAll(availableClients);
        updatingClientChoices = false;
        typeComboBox.setValue(null);
        montantField.clear();
        descriptionArea.clear();
        statutComboBox.setValue("ACTIVE");
        errorLabel.setVisible(false);
        errorLabel.setText("");
        selectedSanction = null;
    }

    public void showError(String message) {
        if (formDialog == null || !formDialog.isShowing()) {
            FormModalDialog.showError(root, message);
            return;
        }
        errorLabel.setText(message);
        errorLabel.setVisible(true);
    }

    public void clearError() {
        errorLabel.setText("");
        errorLabel.setVisible(false);
    }

    public void setReferenceData(List<Client> clients) {
        referenceDataError = null;
        availableClients = clients == null ? new ArrayList<>() : new ArrayList<>(clients);
        saveButton.setDisable(false);
        updatingClientChoices = true;
        clientComboBox.getItems().setAll(availableClients);
        updatingClientChoices = false;
        if (selectedSanction != null) {
            Client sanctionClient = findClientById(selectedSanction.getIdClient());
            if (sanctionClient != null) selectClient(sanctionClient);
        }
    }

    public void setReferenceDataError(String message) {
        referenceDataError = message == null || message.isBlank()
                ? "Impossible de charger les clients." : message;
        if (formDialog != null && formDialog.isShowing()) {
            errorLabel.setText(referenceDataError);
            errorLabel.setVisible(true);
        }
    }

    private void filterClientChoices(String query) {
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<Client> matches = availableClients.stream()
                .filter(client -> needle.isEmpty()
                        || formatClientChoice(client).toLowerCase(Locale.ROOT).contains(needle)
                        || String.valueOf(client.getIdClient()).contains(needle))
                .collect(Collectors.toList());
        updatingClientChoices = true;
        clientComboBox.getItems().setAll(matches);
        clientComboBox.getEditor().setText(query == null ? "" : query);
        updatingClientChoices = false;
        if (!needle.isEmpty() && !matches.isEmpty() && !clientComboBox.isShowing()) {
            clientComboBox.show();
        }
    }

    private void selectClient(Client client) {
        if (client == null) return;
        updatingClientChoices = true;
        clientComboBox.getItems().setAll(availableClients);
        clientComboBox.setValue(client);
        clientComboBox.getEditor().setText(formatClientChoice(client));
        updatingClientChoices = false;
    }

    private Client findClientByDisplay(String display) {
        if (display == null) return null;
        return availableClients.stream()
                .filter(client -> formatClientChoice(client).equals(display))
                .findFirst().orElse(null);
    }

    private Client findClientById(int clientId) {
        return availableClients.stream()
                .filter(client -> client.getIdClient() == clientId)
                .findFirst().orElse(null);
    }

    private static String formatClientChoice(Client client) {
        String name = client.getFullName() == null ? "Client" : client.getFullName().trim();
        String email = client.getEmail() == null || client.getEmail().isBlank() ? "sans e-mail" : client.getEmail();
        return name + " — " + email + " — ID " + client.getIdClient();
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
                        case "leveeLabel" -> label.setText("Clôturées: " + levees);
                        case "reduiteLabel" -> label.setText("Réduites: " + reduites);
                    }
                }
            }
        }
    }

    public void setCallback(SanctionCallback callback) {
        this.callback = callback;
    }

    // ===== GETTERS =====
    public VBox getRoot() { return root; }
    public TextField getSearchField() { return searchField; }
    public Button getSearchButton() { return searchButton; }
    public Button getRefreshButton() { return refreshButton; }
    public ComboBox<String> getStatutFilterComboBox() { return statutFilterComboBox; }
    public TableView<Sanction> getSanctionTable() { return sanctionTable; }
    public Sanction getSelectedSanction() { return selectedSanction; }
    public Client getSelectedClient() { return clientComboBox.getValue(); }
    public ComboBox<String> getTypeComboBox() { return typeComboBox; }
    public TextField getMontantField() { return montantField; }
    public TextArea getDescriptionArea() { return descriptionArea; }
    public ComboBox<String> getStatutComboBox() { return statutComboBox; }
    public Button getSaveButton() { return saveButton; }
    public Button getCancelButton() { return cancelButton; }
    public Button getDeleteButton() { return deleteButton; }
}
