package view;

import Controller.*;
import dao.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import model.Client;
import model.Contrat;
import model.Facture;
import model.Reservation;
import model.Vehicule;
import utils.SessionManager;
import utils.UiIcons;
import utils.AsyncDataLoader;
import org.kordamp.ikonli.fontawesome5.FontAwesomeSolid;
import org.kordamp.ikonli.javafx.FontIcon;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Supplier;

public class AdminDashboardView {

    private Stage stage;
    private Scene scene;
    private BorderPane root;

    // ===== SIDEBAR =====
    private VBox sidebar;
    private VBox menuContainer;
    private Button logoutButton;

    // ===== CONTENU PRINCIPAL =====
    private Label pageTitleLabel;
    private VBox contentArea;
    private ScrollPane mainScrollPane;

    // ===== ÉLÉMENTS DU MENU =====
    private HBox menuAccueil;
    private HBox menuClients;
    private HBox menuVehicules;
    private HBox menuParkings;
    private HBox menuReservations;
    private HBox menuContrats;
    private HBox menuFactures;
    private HBox menuPaiements;
    private HBox menuSanctions;
    private HBox menuStatistiques;

    // ===== VUES MISES EN CACHE =====
    private VBox cachedHomeContent;
    private VBox cachedClientContent;
    private VBox cachedVehiculeContent;
    private VBox cachedParkingContent;
    private VBox cachedReservationContent;
    private VBox cachedContratContent;
    private VBox cachedFactureContent;
    private VBox cachedPaiementContent;
    private VBox cachedSanctionContent;
    private VBox cachedStatistiqueContent;

    // ===== CONTRÔLEURS =====
    private ClientManagementView clientManagementView;
    private ClientController clientController;
    private VehiculeManagementView vehiculeManagementView;
    private VehiculeController vehiculeController;
    private ParkingManagementView parkingManagementView;
    private ParkingController parkingController;
    private ReservationManagementView reservationManagementView;
    private ReservationController reservationController;
    private ContratManagementView contratManagementView;
    private ContratController contratController;
    private FactureManagementView factureManagementView;
    private FactureController factureController;
    private PaiementManagementView paiementManagementView;
    private PaiementController paiementController;
    private SanctionManagementView sanctionManagementView;
    private SanctionController sanctionController;
    private StatistiqueView statistiqueView;
    private StatistiqueController statistiqueController;

    // ===== DAO =====
    private ClientDao clientDAO;
    private ReservationDAO reservationDAO;
    private VehiculeDAO vehiculeDAO;
    private SanctionDAO sanctionDAO;
    private FactureDAO factureDAO;
    private ContratDAO contratDAO;

    // ===== LABELS STATS =====
    private Label demandesTotalesLabel;
    private Label demandesTraiteesLabel;
    private Label demandesEnAttenteLabel;
    private Label demandesRejeteesLabel;
    private Label vehiculesDisponiblesLabel;

    // ===== TABLEAU =====
    private TableView<Reservation> reservationTable;
    private Label pendingReservationsAction;
    private Label contractsToCloseAction;
    private Label unpaidInvoicesAction;

    private DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private int homeLoadGeneration;

    private static final class AdminHomeSnapshot {
        private final int totalReservations;
        private final int pendingReservations;
        private final int validatedReservations;
        private final int refusedReservations;
        private final int availableVehicles;
        private final long contractsToClose;
        private final long unpaidInvoices;
        private final List<Reservation> recentReservations;

        private AdminHomeSnapshot(int totalReservations, int pendingReservations, int validatedReservations,
                                  int refusedReservations, int availableVehicles, long contractsToClose,
                                  long unpaidInvoices, List<Reservation> recentReservations) {
            this.totalReservations = totalReservations;
            this.pendingReservations = pendingReservations;
            this.validatedReservations = validatedReservations;
            this.refusedReservations = refusedReservations;
            this.availableVehicles = availableVehicles;
            this.contractsToClose = contractsToClose;
            this.unpaidInvoices = unpaidInvoices;
            this.recentReservations = recentReservations;
        }
    }

    public AdminDashboardView(Stage stage) {
        this.stage = stage;

        this.clientDAO = new ClientDao();
        this.reservationDAO = new ReservationDAO();
        this.vehiculeDAO = new VehiculeDAO();
        this.sanctionDAO = new SanctionDAO();
        this.factureDAO = new FactureDAO();
        this.contratDAO = new ContratDAO();

        initUI();
    }

    private void initUI() {
        root = new BorderPane();
        root.getStyleClass().add("root");

        // Background
        try {
            java.io.InputStream inputStream = getClass().getResourceAsStream("/images/background.jpg");
            if (inputStream != null) {
                Image backgroundImage = new Image(inputStream);
                BackgroundImage bgImage = new BackgroundImage(
                        backgroundImage,
                        BackgroundRepeat.NO_REPEAT,
                        BackgroundRepeat.NO_REPEAT,
                        BackgroundPosition.CENTER,
                        new BackgroundSize(BackgroundSize.AUTO, BackgroundSize.AUTO, false, false, true, true)
                );
                root.setBackground(new Background(bgImage));
            } else {
                root.setStyle("-fx-background-color: #f0f2f5;");
            }
        } catch (Exception e) {
            root.setStyle("-fx-background-color: #f0f2f5;");
        }

        createSidebar();

        mainScrollPane = new ScrollPane();
        mainScrollPane.setFitToWidth(true);
        // Ne pas forcer la hauteur du contenu : les pages longues doivent
        // conserver leur hauteur préférée pour que le défilement vertical fonctionne.
        mainScrollPane.setFitToHeight(false);
        mainScrollPane.setStyle("-fx-background: transparent; -fx-background-color: transparent; -fx-border-color: transparent;");
        mainScrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        mainScrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);

        VBox mainContent = createMainContent();

        root.setLeft(sidebar);
        root.setCenter(mainContent);

        scene = new Scene(root, 1100, 700);

        try {
            String cssPath = getClass().getResource("/css/admin-dashboard.css").toExternalForm();
            scene.getStylesheets().add(cssPath);
        } catch (Exception e) {
            System.err.println("⚠️ CSS admin-dashboard.css non trouvé");
        }

        stage.setTitle("Agence de Location - Tableau de Bord");
        stage.setScene(scene);
        stage.setResizable(true);
        stage.setMinWidth(900);
        stage.setMinHeight(600);
        stage.setMaxWidth(1920);
        stage.setMaxHeight(1080);

        navigateToPage(menuAccueil, "Tableau de bord", FontAwesomeSolid.TACHOMETER_ALT,
                "Tableau de bord", this::getHomeContent);
    }

    // ===== SIDEBAR =====
    private void createSidebar() {
        sidebar = new VBox();
        sidebar.getStyleClass().add("sidebar");
        sidebar.setPrefWidth(200);
        sidebar.setMinWidth(200);
        sidebar.setMaxWidth(200);

        VBox header = createSidebarHeader();

        menuContainer = new VBox();
        menuContainer.getStyleClass().add("sidebar-menu");
        menuContainer.setSpacing(1);

        menuAccueil = createMenuItem(FontAwesomeSolid.HOME, "Accueil", true);
        menuClients = createMenuItem(FontAwesomeSolid.USERS, "Clients", false);
        menuVehicules = createMenuItem(FontAwesomeSolid.CAR, "Véhicules", false);
        menuParkings = createMenuItem(FontAwesomeSolid.PARKING, "Parkings", false);
        menuReservations = createMenuItem(FontAwesomeSolid.CALENDAR_ALT, "Réservations", false);
        menuContrats = createMenuItem(FontAwesomeSolid.FILE_CONTRACT, "Contrats", false);
        menuFactures = createMenuItem(FontAwesomeSolid.FILE_INVOICE, "Factures", false);
        menuPaiements = createMenuItem(FontAwesomeSolid.CREDIT_CARD, "Paiements", false);
        menuSanctions = createMenuItem(FontAwesomeSolid.GAVEL, "Sanctions", false);
        menuStatistiques = createMenuItem(FontAwesomeSolid.CHART_BAR, "Statistiques", false);

        menuContainer.getChildren().addAll(
                menuAccueil,
                menuClients,
                menuVehicules,
                menuParkings,
                menuReservations,
                menuContrats,
                menuFactures,
                menuPaiements,
                menuSanctions,
                menuStatistiques
        );

        VBox footer = createSidebarFooter();

        sidebar.getChildren().addAll(header, menuContainer, footer);
        VBox.setVgrow(menuContainer, Priority.ALWAYS);
    }

    private VBox createSidebarHeader() {
        VBox header = new VBox();
        header.getStyleClass().add("sidebar-header");
        header.setAlignment(Pos.CENTER);
        header.setSpacing(5);

        FontIcon logo = UiIcons.icon(FontAwesomeSolid.USER_CIRCLE, "#5dade2", 40);
        logo.getStyleClass().add("sidebar-logo");

        Label title = new Label("Agence Auto");
        title.getStyleClass().add("sidebar-title");

        Label subtitle = new Label("Administration");
        subtitle.getStyleClass().add("sidebar-subtitle");

        header.getChildren().addAll(logo, title, subtitle);
        return header;
    }

    private HBox createMenuItem(FontAwesomeSolid icon, String text, boolean active) {
        HBox item = new HBox();
        item.getStyleClass().add("sidebar-menu-item");
        if (active) {
            item.getStyleClass().add("active");
        }
        item.setAlignment(Pos.CENTER_LEFT);
        item.setSpacing(10);

        FontIcon iconLabel = UiIcons.icon(icon, "#c8d6e5", 16);
        iconLabel.getStyleClass().add("icon-label");
        StackPane iconSlot = new StackPane(iconLabel);
        iconSlot.setMinWidth(24);
        iconSlot.setPrefWidth(24);
        iconSlot.setMaxWidth(24);

        Label textLabel = new Label(text);
        textLabel.getStyleClass().add("text-label");

        item.getChildren().addAll(iconSlot, textLabel);
        return item;
    }

    private VBox createSidebarFooter() {
        VBox footer = new VBox();
        footer.getStyleClass().add("sidebar-footer");
        footer.setAlignment(Pos.CENTER);

        logoutButton = new Button("Déconnexion");
        UiIcons.apply(logoutButton, FontAwesomeSolid.SIGN_OUT_ALT, "#ffffff", 15);
        logoutButton.getStyleClass().add("logout-button");
        logoutButton.setMaxWidth(Double.MAX_VALUE);

        footer.getChildren().add(logoutButton);
        return footer;
    }

    // ===== CONTENU PRINCIPAL =====
    private VBox createMainContent() {
        VBox mainContent = new VBox();
        mainContent.getStyleClass().add("main-content");
        mainContent.setSpacing(15);
        mainContent.setPadding(new Insets(10, 15, 15, 15));

        HBox topBar = createTopBar();

        contentArea = new VBox();
        contentArea.getStyleClass().add("content-area");
        contentArea.setSpacing(15);
        contentArea.setFillWidth(true);

        mainScrollPane.setContent(contentArea);
        // Les pages courtes remplissent le viewport; les pages longues gardent
        // leur hauteur préférée et restent accessibles par le défilement.
        contentArea.minHeightProperty().bind(javafx.beans.binding.Bindings.createDoubleBinding(
                () -> mainScrollPane.getViewportBounds().getHeight(),
                mainScrollPane.viewportBoundsProperty()));
        mainContent.getChildren().addAll(topBar, mainScrollPane);
        VBox.setVgrow(mainScrollPane, Priority.ALWAYS);

        return mainContent;
    }

    private HBox createTopBar() {
        HBox topBar = new HBox();
        topBar.getStyleClass().add("top-bar");

        pageTitleLabel = new Label("Tableau de bord");
        pageTitleLabel.getStyleClass().add("page-title");
        UiIcons.apply(pageTitleLabel, FontAwesomeSolid.TACHOMETER_ALT, "#3498db", 18);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        VBox adminInfo = new VBox();
        adminInfo.getStyleClass().add("admin-info");
        adminInfo.setAlignment(Pos.CENTER_RIGHT);
        adminInfo.setSpacing(2);

        SessionManager session = SessionManager.getInstance();

        String adminName = session.getCurrentUserFullName();
        if (adminName == null || adminName.trim().isEmpty()) {
            adminName = "Administrateur";
        }

        String adminEmail = session.getCurrentUserEmail();
        if (adminEmail == null) {
            adminEmail = "admin@agence.com";
        }

        Label adminNameLabel = new Label(adminName);
        adminNameLabel.setStyle("-fx-font-size: 13; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        Label adminEmailLabel = new Label(adminEmail);
        UiIcons.apply(adminEmailLabel, FontAwesomeSolid.ENVELOPE, "#64748b", 14);
        adminEmailLabel.setStyle("-fx-font-size: 11; -fx-text-fill: #7f8c8d;");

        Label adminRole = new Label(session.isAdmin() ? "Admin" : "Utilisateur");
        UiIcons.apply(adminRole, session.isAdmin() ? FontAwesomeSolid.USER_SHIELD : FontAwesomeSolid.USER,
                "#3498db", 12);
        adminRole.setStyle("-fx-font-size: 10; -fx-text-fill: #3498db; -fx-font-weight: 600;");

        adminInfo.getChildren().addAll(adminNameLabel, adminEmailLabel, adminRole);

        topBar.getChildren().addAll(pageTitleLabel, spacer, adminInfo);
        return topBar;
    }

    // ===== CONTENU ACCUEIL =====
    private VBox getHomeContent() {
        if (cachedHomeContent == null) {
            cachedHomeContent = createHomeContent();
        }
        return cachedHomeContent;
    }

    private VBox createHomeContent() {
        VBox homeContent = new VBox();
        homeContent.setSpacing(15);

        Label title = new Label("Vue d'ensemble");
        UiIcons.apply(title, FontAwesomeSolid.CHART_BAR, "#2878a5", 18);
        title.setStyle("-fx-font-size: 16; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        GridPane statsGrid = createStatsGrid();
        VBox workflowActions = createWorkflowActions();
        VBox recentTable = createRecentTable();

        homeContent.getChildren().addAll(title, statsGrid, workflowActions, recentTable);
        refreshStats();
        return homeContent;
    }

    private VBox createWorkflowActions() {
        VBox container = new VBox(8);
        container.setPadding(new Insets(14));
        container.setStyle("-fx-background-color: white; -fx-background-radius: 8;");

        Label title = new Label("Prochaines actions");
        UiIcons.apply(title, FontAwesomeSolid.ARROW_RIGHT, "#2878a5", 16);
        title.setStyle("-fx-font-size: 15; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        pendingReservationsAction = new Label();
        pendingReservationsAction.getStyleClass().add("workflow-action-label");
        contractsToCloseAction = new Label();
        contractsToCloseAction.getStyleClass().add("workflow-action-label");
        unpaidInvoicesAction = new Label();
        unpaidInvoicesAction.getStyleClass().add("workflow-action-label");

        Button reservationsButton = new Button("Ouvrir les réservations");
        UiIcons.apply(reservationsButton, FontAwesomeSolid.CALENDAR_ALT, "#3498db", 14);
        reservationsButton.getStyleClass().add("action-button");
        reservationsButton.setPrefWidth(185);
        reservationsButton.setOnAction(e -> showReservations());
        Button contractsButton = new Button("Ouvrir les contrats");
        UiIcons.apply(contractsButton, FontAwesomeSolid.FILE_CONTRACT, "#3498db", 14);
        contractsButton.getStyleClass().add("action-button");
        contractsButton.setPrefWidth(185);
        contractsButton.setOnAction(e -> showContrats());
        Button invoicesButton = new Button("Ouvrir les factures");
        UiIcons.apply(invoicesButton, FontAwesomeSolid.FILE_INVOICE, "#3498db", 14);
        invoicesButton.getStyleClass().add("action-button");
        invoicesButton.setPrefWidth(185);
        invoicesButton.setOnAction(e -> showFactures());

        container.getChildren().addAll(
                title,
                createWorkflowActionRow(pendingReservationsAction, reservationsButton),
                createWorkflowActionRow(contractsToCloseAction, contractsButton),
                createWorkflowActionRow(unpaidInvoicesAction, invoicesButton)
        );
        return container;
    }

    private HBox createWorkflowActionRow(Label description, Button button) {
        HBox row = new HBox(10, description, button);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setMaxWidth(Double.MAX_VALUE);
        description.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(description, Priority.ALWAYS);
        return row;
    }

    private void refreshWorkflowActions() {
        if (pendingReservationsAction == null) return;
        pendingReservationsAction.setText("Réservations à valider : chargement…");
        contractsToCloseAction.setText("Contrats à clôturer : chargement…");
        unpaidInvoicesAction.setText("Factures à encaisser : chargement…");
    }

    private GridPane createStatsGrid() {
        GridPane grid = new GridPane();
        grid.getStyleClass().add("stats-grid");
        grid.setHgap(15);
        grid.setVgap(15);
        grid.setAlignment(Pos.CENTER);
        for (int i = 0; i < 3; i++) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(100.0 / 3);
            column.setHgrow(Priority.ALWAYS);
            column.setMinWidth(0);
            grid.getColumnConstraints().add(column);
        }

        demandesTotalesLabel = createStatCard(grid, FontAwesomeSolid.CLIPBOARD_LIST, "…", "Demandes totales", "blue");
        demandesTraiteesLabel = createStatCard(grid, FontAwesomeSolid.CHECK_CIRCLE, "…", "Demandes traitées", "green");
        demandesEnAttenteLabel = createStatCard(grid, FontAwesomeSolid.CLOCK, "…", "En attente", "orange");
        demandesRejeteesLabel = createStatCard(grid, FontAwesomeSolid.TIMES_CIRCLE, "…", "Rejetées", "red");
        vehiculesDisponiblesLabel = createStatCard(grid, FontAwesomeSolid.CAR, "…", "Véhicules disponibles", "purple");

        return grid;
    }

    private Label createStatCard(GridPane grid, FontAwesomeSolid icon, String number, String label, String colorClass) {
        VBox card = new VBox();
        card.getStyleClass().addAll("stat-card", colorClass);
        card.setAlignment(Pos.CENTER);
        card.setSpacing(2);
        card.setMaxWidth(Double.MAX_VALUE);

        FontIcon iconLabel = UiIcons.icon(icon, UiIcons.cardColor(colorClass), 24);
        iconLabel.getStyleClass().add("stat-icon");

        Label numberLabel = new Label(number);
        numberLabel.getStyleClass().add("stat-number");

        Label labelLabel = new Label(label);
        labelLabel.getStyleClass().add("stat-label");

        card.getChildren().addAll(iconLabel, numberLabel, labelLabel);
        int index = grid.getChildren().size();
        GridPane.setHgrow(card, Priority.ALWAYS);
        grid.add(card, index % 3, index / 3);

        return numberLabel;
    }

    private VBox createRecentTable() {
        VBox container = new VBox();
        container.setSpacing(8);

        Label title = new Label("Dernières réservations");
        UiIcons.apply(title, FontAwesomeSolid.CALENDAR_ALT, "#2878a5", 16);
        title.getStyleClass().add("table-title");

        reservationTable = new TableView<>();
        reservationTable.setPlaceholder(new Label("Chargement des réservations…"));
        reservationTable.setPrefHeight(250);
        reservationTable.getStyleClass().add("table-view");

        TableColumn<Reservation, String> colId = new TableColumn<>("ID");
        colId.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(String.valueOf(data.getValue().getIdReservation())));
        colId.setPrefWidth(50);

        TableColumn<Reservation, String> colClient = new TableColumn<>("Client");
        colClient.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(
                displayValue(data.getValue().getNomClientAffichage(), "Client #" + data.getValue().getIdClient())));
        colClient.setPrefWidth(150);

        TableColumn<Reservation, String> colVehicule = new TableColumn<>("Véhicule");
        colVehicule.setCellValueFactory(data -> new javafx.beans.property.SimpleStringProperty(
                displayValue(data.getValue().getVehiculeAffichage(), "Véhicule #" + data.getValue().getIdVehicule())));
        colVehicule.setPrefWidth(150);

        TableColumn<Reservation, String> colDateDebut = new TableColumn<>("Date début");
        colDateDebut.setCellValueFactory(data -> {
            if (data.getValue().getDateDebut() != null) {
                return new javafx.beans.property.SimpleStringProperty(data.getValue().getDateDebut().format(dateFormatter));
            }
            return new javafx.beans.property.SimpleStringProperty("");
        });
        colDateDebut.setPrefWidth(140);

        TableColumn<Reservation, String> colStatut = new TableColumn<>("Statut");
        colStatut.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(data.getValue().getStatut()));
        colStatut.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(String statut, boolean empty) {
                super.updateItem(statut, empty);
                setText(null);
                setGraphic(empty ? null : UiIcons.reservationStatus(statut));
            }
        });
        colStatut.setPrefWidth(120);

        reservationTable.getColumns().addAll(colId, colClient, colVehicule, colDateDebut, colStatut);
        TableViewSupport.configureResponsive(reservationTable);

        container.getChildren().addAll(title, reservationTable);
        return container;
    }

    private String displayValue(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    public void refreshStats() {
        if (demandesTotalesLabel == null || reservationTable == null) return;
        int generation = ++homeLoadGeneration;
        reservationTable.setPlaceholder(new Label("Chargement des réservations…"));
        refreshWorkflowActions();

        AsyncDataLoader.load(() -> {
            int totalReservations = reservationDAO.count();
            int pendingReservations = reservationDAO.countByStatut("EN_ATTENTE");
            int validatedReservations = reservationDAO.countByStatut(Reservation.STATUT_VALIDE);
            int refusedReservations = reservationDAO.countByStatut("REFUSEE");
            int availableVehicles = vehiculeDAO.countAvailable();
            long contractsToClose = contratDAO.getContratsEnCours().stream()
                    .filter(contrat -> contrat.getDateFinEffective() != null
                            && !contrat.getDateFinEffective().toLocalDate().isAfter(LocalDate.now()))
                    .count();
            long unpaidInvoices = factureDAO.getAll().stream()
                    .filter(facture -> facture.getResteAPayer() > 0)
                    .count();
            List<Reservation> recentReservations = reservationDAO.getAll();
            if (recentReservations.size() > 10) {
                recentReservations = recentReservations.subList(0, 10);
            }
            return new AdminHomeSnapshot(totalReservations, pendingReservations, validatedReservations,
                    refusedReservations, availableVehicles, contractsToClose, unpaidInvoices, recentReservations);
        }, snapshot -> {
            if (generation != homeLoadGeneration) return;
            demandesTotalesLabel.setText(String.valueOf(snapshot.totalReservations));
            demandesTraiteesLabel.setText(String.valueOf(snapshot.validatedReservations));
            demandesEnAttenteLabel.setText(String.valueOf(snapshot.pendingReservations));
            demandesRejeteesLabel.setText(String.valueOf(snapshot.refusedReservations));
            vehiculesDisponiblesLabel.setText(String.valueOf(snapshot.availableVehicles));
            pendingReservationsAction.setText("Réservations à valider : " + snapshot.pendingReservations);
            contractsToCloseAction.setText("Contrats à clôturer (échéance atteinte) : " + snapshot.contractsToClose);
            unpaidInvoicesAction.setText("Factures avec un solde à encaisser : " + snapshot.unpaidInvoices);
            reservationTable.getItems().setAll(snapshot.recentReservations);
            reservationTable.setPlaceholder(new Label("Aucune réservation récente."));
        }, exception -> {
            if (generation != homeLoadGeneration) return;
            System.err.println("Impossible de charger le tableau de bord administrateur.");
            demandesTotalesLabel.setText("—");
            demandesTraiteesLabel.setText("—");
            demandesEnAttenteLabel.setText("—");
            demandesRejeteesLabel.setText("—");
            vehiculesDisponiblesLabel.setText("—");
            pendingReservationsAction.setText("Réservations à valider : indisponible");
            contractsToCloseAction.setText("Contrats à clôturer : indisponible");
            unpaidInvoicesAction.setText("Factures à encaisser : indisponible");
            reservationTable.setPlaceholder(new Label("Impossible de charger les réservations. Réessayez."));
        });
    }

    // ===== CRÉATION DES CONTENUS =====
    private VBox getClientContent() {
        if (cachedClientContent == null) {
            clientManagementView = new ClientManagementView();
            clientController = new ClientController(clientManagementView);
            cachedClientContent = clientManagementView.getRoot();
        }
        return cachedClientContent;
    }

    private VBox getVehiculeContent() {
        if (cachedVehiculeContent == null) {
            vehiculeManagementView = new VehiculeManagementView();
            vehiculeController = new VehiculeController(vehiculeManagementView);
            cachedVehiculeContent = vehiculeManagementView.getRoot();
        }
        return cachedVehiculeContent;
    }

    private VBox getParkingContent() {
        if (cachedParkingContent == null) {
            parkingManagementView = new ParkingManagementView();
            parkingController = new ParkingController(parkingManagementView);
            cachedParkingContent = parkingManagementView.getRoot();
        }
        return cachedParkingContent;
    }

    private VBox getReservationContent() {
        if (cachedReservationContent == null) {
            reservationManagementView = new ReservationManagementView();
            reservationController = new ReservationController(reservationManagementView);
            cachedReservationContent = reservationManagementView.getRoot();
        }
        return cachedReservationContent;
    }

    private VBox getContratContent() {
        if (cachedContratContent == null) {
            contratManagementView = new ContratManagementView();
            contratController = new ContratController(contratManagementView);
            cachedContratContent = contratManagementView.getRoot();
        }
        return cachedContratContent;
    }

    private VBox getFactureContent() {
        if (cachedFactureContent == null) {
            factureManagementView = new FactureManagementView();
            factureController = new FactureController(factureManagementView);
            cachedFactureContent = factureManagementView.getRoot();
        }
        return cachedFactureContent;
    }

    private VBox getPaiementContent() {
        if (cachedPaiementContent == null) {
            paiementManagementView = new PaiementManagementView();
            paiementController = new PaiementController(paiementManagementView);
            cachedPaiementContent = paiementManagementView.getRoot();
        }
        return cachedPaiementContent;
    }

    private VBox getSanctionContent() {
        if (cachedSanctionContent == null) {
            sanctionManagementView = new SanctionManagementView();
            sanctionController = new SanctionController(sanctionManagementView);
            cachedSanctionContent = sanctionManagementView.getRoot();
        }
        return cachedSanctionContent;
    }

    private VBox getStatistiqueContent() {
        if (cachedStatistiqueContent == null) {
            statistiqueView = new StatistiqueView();
            statistiqueController = new StatistiqueController(statistiqueView);
            cachedStatistiqueContent = statistiqueView.getRoot();
        }
        return cachedStatistiqueContent;
    }

    // ===== MÉTHODES DE NAVIGATION =====
    public void showHome() {
        if (navigateToPage(menuAccueil, "Tableau de bord", FontAwesomeSolid.TACHOMETER_ALT,
                "Tableau de bord", this::getHomeContent)) {
            refreshStats();
        }
    }

    public void showClients() {
        navigateToPage(menuClients, "Gestion des Clients", FontAwesomeSolid.USERS,
                "Clients", this::getClientContent);
    }

    public void showVehicules() {
        navigateToPage(menuVehicules, "Gestion des Véhicules", FontAwesomeSolid.CAR,
                "Véhicules", this::getVehiculeContent);
    }

    public void showParkings() {
        navigateToPage(menuParkings, "Gestion des Parkings", FontAwesomeSolid.PARKING,
                "Parkings", this::getParkingContent);
    }

    public void showReservations() {
        navigateToPage(menuReservations, "Gestion des Réservations", FontAwesomeSolid.CALENDAR_ALT,
                "Réservations", this::getReservationContent);
    }

    public void showContrats() {
        navigateToPage(menuContrats, "Gestion des Contrats", FontAwesomeSolid.FILE_CONTRACT,
                "Contrats", this::getContratContent);
    }

    public void showFactures() {
        navigateToPage(menuFactures, "Gestion des Factures", FontAwesomeSolid.FILE_INVOICE,
                "Factures", this::getFactureContent);
    }

    public void showPaiements() {
        navigateToPage(menuPaiements, "Historique des Paiements", FontAwesomeSolid.CREDIT_CARD,
                "Paiements", this::getPaiementContent);
    }

    public void showSanctions() {
        navigateToPage(menuSanctions, "Gestion des Sanctions", FontAwesomeSolid.GAVEL,
                "Sanctions", this::getSanctionContent);
    }

    public void showStatistiques() {
        navigateToPage(menuStatistiques, "Statistiques", FontAwesomeSolid.CHART_BAR,
                "Statistiques", this::getStatistiqueContent);
    }

    private boolean navigateToPage(HBox menuItem, String title, FontAwesomeSolid icon,
                                   String pageName, Supplier<VBox> pageFactory) {
        VBox pageContent;
        boolean loaded = true;
        try {
            pageContent = pageFactory.get();
            if (pageContent == null) {
                throw new IllegalStateException("La vue " + pageName + " n'a pas été créée.");
            }
        } catch (RuntimeException | LinkageError exception) {
            loaded = false;
            System.err.println("Impossible de charger la page admin : " + pageName);
            exception.printStackTrace();
            String errorMessage = exception instanceof LinkageError
                    ? "Un composant Java requis est introuvable. Fermez l’application, reconstruisez le projet, puis redémarrez-la."
                    : "Le chargement a échoué. Vérifiez la connexion à la base de données, puis réessayez.";
            pageContent = createNavigationErrorPage(pageName, errorMessage,
                    () -> navigateToPage(menuItem, title, icon, pageName, pageFactory));
        }

        setActiveMenuItem(menuItem);
        setPageTitle(title, icon);
        pageContent.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        VBox.setVgrow(pageContent, Priority.ALWAYS);
        contentArea.getChildren().setAll(pageContent);
        mainScrollPane.setVvalue(0);
        return loaded;
    }

    private VBox createNavigationErrorPage(String pageName, String messageText, Runnable retryAction) {
        VBox errorPage = new VBox(10);
        errorPage.setAlignment(Pos.CENTER);
        errorPage.setPadding(new Insets(30));

        Label title = new Label("Impossible d’ouvrir « " + pageName + " »");
        title.setStyle("-fx-font-size: 16; -fx-font-weight: bold; -fx-text-fill: #b91c1c;");

        Label message = new Label(messageText);
        message.setWrapText(true);

        Button retryButton = new Button("Réessayer");
        retryButton.setOnAction(event -> retryAction.run());
        errorPage.getChildren().addAll(title, message, retryButton);
        return errorPage;
    }

    private void setActiveMenuItem(HBox activeItem) {
        for (javafx.scene.Node node : menuContainer.getChildren()) {
            if (node instanceof HBox) {
                ((HBox) node).getStyleClass().remove("active");
            }
        }
        activeItem.getStyleClass().add("active");
    }

    private void setPageTitle(String text, FontAwesomeSolid icon) {
        pageTitleLabel.setText(text);
        UiIcons.apply(pageTitleLabel, icon, "#3498db", 18);
    }

    // ===== GETTERS =====
    public Scene getScene() { return scene; }
    public Stage getStage() { return stage; }
    public void show() { stage.show(); }
    public void close() { stage.close(); }

    public HBox getMenuAccueil() { return menuAccueil; }
    public HBox getMenuClients() { return menuClients; }
    public HBox getMenuVehicules() { return menuVehicules; }
    public HBox getMenuParkings() { return menuParkings; }
    public HBox getMenuReservations() { return menuReservations; }
    public HBox getMenuContrats() { return menuContrats; }
    public HBox getMenuFactures() { return menuFactures; }
    public HBox getMenuPaiements() { return menuPaiements; }
    public HBox getMenuSanctions() { return menuSanctions; }
    public HBox getMenuStatistiques() { return menuStatistiques; }
    public Button getLogoutButton() { return logoutButton; }
}
