package view;

import Controller.*;
import dao.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import model.*;
import utils.FormatUtil;
import utils.SessionManager;
import utils.UiIcons;
import org.kordamp.ikonli.fontawesome5.FontAwesomeSolid;
import org.kordamp.ikonli.javafx.FontIcon;

import java.time.format.DateTimeFormatter;
import java.util.List;

public class ClientDashboardView {

    private Stage stage;
    private Scene scene;
    private BorderPane root;

    // Composants de la sidebar
    private VBox sidebar;
    private VBox menuContainer;
    private Button logoutButton;

    // Composants du contenu principal
    private Label pageTitleLabel;
    private VBox contentArea;
    private ScrollPane mainScrollPane;

    // Éléments du menu
    private HBox menuAccueil;
    private HBox menuReservations;
    private HBox menuVehicules;
    private HBox menuContrats;
    private HBox menuFactures;
    private HBox menuSanctions;
    private HBox menuProfil;

    // ===== VUES MISES EN CACHE =====
    private VBox cachedHomeContent;
    private VBox cachedReservationContent;
    private VBox cachedVehiculeContent;
    private VBox cachedContratContent;
    private VBox cachedFactureContent;
    private VBox cachedSanctionContent;
    private VBox cachedProfilContent;

    // ===== CONTROLEURS MIS EN CACHE =====
    private ClientReservationView clientReservationView;
    private ClientReservationController clientReservationController;
    private ClientVehiculeView clientVehiculeView;
    private ClientVehiculeController clientVehiculeController;
    private ClientContratView clientContratView;
    private ClientContratController clientContratController;
    private ClientFactureView clientFactureView;
    private ClientFactureController clientFactureController;
    private ClientSanctionView clientSanctionView;
    private ClientSanctionController clientSanctionController;
    private ClientProfilView clientProfilView;
    private ClientProfilController clientProfilController;

    // DAO pour les statistiques
    private ReservationDAO reservationDAO;
    private ContratDAO contratDAO;
    private FactureDAO factureDAO;
    private SanctionDAO sanctionDAO;
    private VehiculeDAO vehiculeDAO;
    private ClientDao clientDAO;
    private int clientId;

    // Labels des statistiques
    private Label totalReservationsLabel;
    private Label enAttenteLabel;
    private Label valideesLabel;
    private Label totalContratsLabel;
    private Label totalFacturesLabel;
    private Label totalSanctionsLabel;

    // Tableaux
    private TableView<DossierSuivi> dossierSuiviTable;

    // Formatteur de date
    private DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public ClientDashboardView(Stage stage) {
        this.stage = stage;

        this.reservationDAO = new ReservationDAO();
        this.contratDAO = new ContratDAO();
        this.factureDAO = new FactureDAO();
        this.sanctionDAO = new SanctionDAO();
        this.vehiculeDAO = new VehiculeDAO();
        this.clientDAO = new ClientDao();
        this.clientId = SessionManager.getInstance().getCurrentClientId();

        initUI();
    }

    private void initUI() {
        root = new BorderPane();
        root.getStyleClass().add("root");

        createSidebar();

        mainScrollPane = new ScrollPane();
        mainScrollPane.setFitToWidth(true);
        mainScrollPane.setFitToHeight(false);
        mainScrollPane.setStyle("-fx-background: transparent; -fx-background-color: transparent; -fx-border-color: transparent;");
        mainScrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        mainScrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);

        VBox mainContent = createMainContent();

        root.setLeft(sidebar);
        root.setCenter(mainContent);

        scene = new Scene(root, 1100, 700);

        try {
            String cssPath = getClass().getResource("/css/client-dashboard.css").toExternalForm();
            scene.getStylesheets().add(cssPath);
        } catch (Exception e) {
            System.err.println("⚠️ CSS client-dashboard.css non trouvé");
        }

        stage.setTitle("Agence de Location - Espace Client");
        stage.setScene(scene);
        stage.setResizable(true);
        stage.setMinWidth(900);
        stage.setMinHeight(600);
        stage.setMaxWidth(1920);
        stage.setMaxHeight(1080);

        // Précharger les vues
        preloadViews();
    }

    private void preloadViews() {
        System.out.println("📦 Préchargement des vues client...");

        // Créer toutes les vues au démarrage
        getHomeContent();
        getReservationContent();
        getVehiculeContent();
        getContratContent();
        getFactureContent();
        getSanctionContent();
        getProfilContent();

        System.out.println("✅ Toutes les vues sont préchargées !");
    }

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
        menuReservations = createMenuItem(FontAwesomeSolid.CALENDAR_ALT, "Mes Réservations", false);
        menuVehicules = createMenuItem(FontAwesomeSolid.CAR, "Véhicules", false);
        menuContrats = createMenuItem(FontAwesomeSolid.FILE_CONTRACT, "Mes Contrats", false);
        menuFactures = createMenuItem(FontAwesomeSolid.FILE_INVOICE, "Mes Factures", false);
        menuSanctions = createMenuItem(FontAwesomeSolid.GAVEL, "Mes Sanctions", false);
        menuProfil = createMenuItem(FontAwesomeSolid.USER, "Mon Profil", false);

        menuContainer.getChildren().addAll(
                menuAccueil,
                menuReservations,
                menuVehicules,
                menuContrats,
                menuFactures,
                menuSanctions,
                menuProfil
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

        FontIcon userIcon = UiIcons.icon(FontAwesomeSolid.USER_CIRCLE, "#2ecc71", 40);
        userIcon.getStyleClass().add("sidebar-logo");

        Label title = new Label("Agence Auto");
        title.getStyleClass().add("sidebar-title");

        Label subtitle = new Label("Espace Client");
        subtitle.getStyleClass().add("sidebar-subtitle");

        header.getChildren().addAll(userIcon, title, subtitle);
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

    private VBox createMainContent() {
        VBox mainContent = new VBox();
        mainContent.getStyleClass().add("main-content");
        mainContent.setSpacing(15);
        mainContent.setPadding(new Insets(10, 15, 15, 15));
        HBox topBar = createTopBar();

        contentArea = new VBox();
        contentArea.getStyleClass().add("content-area");
        contentArea.setSpacing(15);
        contentArea.getChildren().add(getHomeContent());

        mainScrollPane.setContent(contentArea);
        mainContent.getChildren().addAll(topBar, mainScrollPane);
        VBox.setVgrow(mainScrollPane, Priority.ALWAYS);

        return mainContent;
    }

    private HBox createTopBar() {
        HBox topBar = new HBox();
        topBar.getStyleClass().add("top-bar");

        pageTitleLabel = new Label("Tableau de bord");
        UiIcons.apply(pageTitleLabel, FontAwesomeSolid.TACHOMETER_ALT, "#2ecc71", 18);
        pageTitleLabel.getStyleClass().add("page-title");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        VBox clientInfo = new VBox();
        clientInfo.getStyleClass().add("client-info");
        clientInfo.setAlignment(Pos.CENTER_RIGHT);
        clientInfo.setSpacing(2);

        SessionManager session = SessionManager.getInstance();

        String clientName = session.getCurrentUserFullName();
        if (clientName == null || clientName.trim().isEmpty()) {
            clientName = "Client";
        }

        String clientEmail = session.getCurrentUserEmail();
        if (clientEmail == null) {
            clientEmail = "client@email.com";
        }

        Label clientNameLabel = new Label(clientName);
        clientNameLabel.getStyleClass().add("client-name");

        Label clientEmailLabel = new Label(clientEmail);
        UiIcons.apply(clientEmailLabel, FontAwesomeSolid.ENVELOPE, "#64748b", 14);
        clientEmailLabel.getStyleClass().add("client-email");

        clientInfo.getChildren().addAll(clientNameLabel, clientEmailLabel);

        topBar.getChildren().addAll(pageTitleLabel, spacer, clientInfo);
        return topBar;
    }

    // ===== CONTENU ACCUEIL (AVEC MISE EN CACHE) =====

    private VBox getHomeContent() {
        if (cachedHomeContent == null) {
            System.out.println("🔄 Création de la vue Accueil");
            cachedHomeContent = createHomeContent();
        }
        return cachedHomeContent;
    }

    private VBox createHomeContent() {
        VBox homeContent = new VBox();
        homeContent.setSpacing(15);

        Label welcomeLabel = new Label("Bienvenue sur votre espace client !");
        UiIcons.apply(welcomeLabel, FontAwesomeSolid.USER_CIRCLE, "#2ecc71", 20);
        welcomeLabel.setStyle("-fx-font-size: 20; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        Label infoLabel = new Label("Voici un résumé de vos activités : réservations, contrats et factures.");
        UiIcons.apply(infoLabel, FontAwesomeSolid.INFO_CIRCLE, "#3498db", 14);
        infoLabel.setStyle("-fx-font-size: 13; -fx-text-fill: #7f8c8d; -fx-wrap-text: true;");

        GridPane statsGrid = createStatsGrid();
        VBox dossierSuivi = createDossierSuiviTable();
        FlowPane shortcuts = createHomeShortcuts();

        homeContent.getChildren().addAll(
                welcomeLabel, infoLabel, statsGrid, dossierSuivi, shortcuts
        );
        return homeContent;
    }

    private VBox createDossierSuiviTable() {
        VBox container = new VBox(8);
        Label title = new Label("Mes dossiers récents");
        UiIcons.apply(title, FontAwesomeSolid.CLIPBOARD_LIST, "#2878a5", 16);
        title.setStyle("-fx-font-size: 15; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        Label stages = new Label("Vos 5 dossiers les plus récents · Réservation → Contrat → Facture → Paiement");
        stages.setWrapText(true);
        stages.setStyle("-fx-text-fill: #7f8c8d;");

        dossierSuiviTable = new TableView<>();
        dossierSuiviTable.setPrefHeight(220);
        dossierSuiviTable.setMinHeight(150);
        dossierSuiviTable.setMinWidth(0);
        dossierSuiviTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);
        dossierSuiviTable.getStyleClass().add("table-view");
        dossierSuiviTable.setPlaceholder(new Label("Aucun dossier pour le moment."));

        TableColumn<DossierSuivi, String> colDossier = new TableColumn<>("Dossier");
        colDossier.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty("#" + data.getValue().reservation.getIdReservation()));
        colDossier.setPrefWidth(50);

        TableColumn<DossierSuivi, String> colVehicule = new TableColumn<>("Véhicule");
        colVehicule.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(getVehiculeName(data.getValue().reservation.getIdVehicule())));
        colVehicule.setPrefWidth(100);

        TableColumn<DossierSuivi, String> colEtape = new TableColumn<>("Étape actuelle");
        colEtape.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(data.getValue().etape));
        colEtape.setPrefWidth(145);

        TableColumn<DossierSuivi, String> colProchaineAction = new TableColumn<>("Prochaine action");
        colProchaineAction.setCellValueFactory(data ->
                new javafx.beans.property.SimpleStringProperty(data.getValue().prochaineAction));
        colProchaineAction.setPrefWidth(205);

        TableColumn<DossierSuivi, Void> colAction = new TableColumn<>("Action");
        colAction.setPrefWidth(70);
        colAction.setCellFactory(param -> new TableCell<DossierSuivi, Void>() {
            private final Button actionButton = new Button("Voir");

            {
                actionButton.getStyleClass().add("action-button");
                actionButton.setOnAction(event -> {
                    DossierSuivi dossier = getTableView().getItems().get(getIndex());
                    switch (dossier.page) {
                        case RESERVATIONS -> showReservations();
                        case VEHICULES -> showVehicules();
                        case CONTRATS -> showContrats();
                        case FACTURES -> showFactures();
                    }
                });
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : actionButton);
            }
        });

        dossierSuiviTable.getColumns().addAll(
                colDossier, colVehicule, colEtape, colProchaineAction, colAction
        );
        loadDossierSuivi();
        container.getChildren().addAll(title, stages, dossierSuiviTable);
        return container;
    }

    private void loadDossierSuivi() {
        if (dossierSuiviTable == null) return;

        List<DossierSuivi> dossiers = new java.util.ArrayList<>();
        List<Reservation> reservations = reservationDAO.getByClient(clientId);
        for (Reservation reservation : reservations.subList(0, Math.min(5, reservations.size()))) {
            Contrat contrat = contratDAO.getByReservation(reservation.getIdReservation());
            Facture facture = contrat != null ? factureDAO.getByContrat(contrat.getIdContrat()) : null;
            dossiers.add(createDossierSuivi(reservation, contrat, facture));
        }
        dossierSuiviTable.getItems().setAll(dossiers);
    }

    private DossierSuivi createDossierSuivi(Reservation reservation, Contrat contrat, Facture facture) {
        String etape;
        String prochaineAction;
        DossierPage page;

        switch (reservation.getStatut()) {
            case Reservation.STATUT_EN_ATTENTE -> {
                etape = "Réservation en attente";
                prochaineAction = "L’agence doit valider votre demande.";
                page = DossierPage.RESERVATIONS;
            }
            case Reservation.STATUT_REFUSEE -> {
                etape = "Réservation refusée";
                prochaineAction = "Choisir un autre véhicule.";
                page = DossierPage.VEHICULES;
            }
            case Reservation.STATUT_ANNULEE -> {
                etape = "Réservation annulée";
                prochaineAction = "Nouvelle réservation possible.";
                page = DossierPage.RESERVATIONS;
            }
            default -> {
                if (contrat == null) {
                    etape = "Réservation acceptée";
                    prochaineAction = "Contrat en préparation.";
                    page = DossierPage.CONTRATS;
                } else if (Contrat.STATUT_EN_COURS.equals(contrat.getStatut())) {
                    etape = "Contrat actif";
                    prochaineAction = "Préparer le retour du véhicule.";
                    page = DossierPage.CONTRATS;
                } else if (facture == null) {
                    etape = "Contrat clôturé";
                    prochaineAction = "Facture en attente de création.";
                    page = DossierPage.FACTURES;
                } else if (!Facture.STATUT_PAYEE.equals(facture.getStatut())) {
                    double solde = facture.getResteAPayer();
                    if (solde <= 0) {
                        solde = Math.max(0, facture.getMontantTotal() - facture.getMontantPaye());
                    }
                    etape = "Facture à régler";
                    prochaineAction = "À payer : " + FormatUtil.formatFCFA(solde) + ". Voir l'agence.";
                    page = DossierPage.FACTURES;
                } else {
                    etape = "Dossier terminé";
                    prochaineAction = "Dossier réglé. Aucune action requise.";
                    page = DossierPage.FACTURES;
                }
            }
        }

        return new DossierSuivi(reservation, etape, prochaineAction, page);
    }

    private FlowPane createHomeShortcuts() {
        FlowPane shortcuts = new FlowPane();
        shortcuts.setMaxWidth(Double.MAX_VALUE);
        shortcuts.setHgap(8);
        shortcuts.setVgap(8);
        shortcuts.setAlignment(Pos.CENTER_LEFT);

        Button reservationsButton = new Button("Voir mes réservations");
        UiIcons.apply(reservationsButton, FontAwesomeSolid.CALENDAR_ALT, "#ffffff", 13);
        reservationsButton.getStyleClass().add("action-button");
        reservationsButton.setOnAction(event -> showReservations());

        Button contratsButton = new Button("Voir mes contrats");
        UiIcons.apply(contratsButton, FontAwesomeSolid.FILE_CONTRACT, "#ffffff", 13);
        contratsButton.getStyleClass().add("action-button");
        contratsButton.setOnAction(event -> showContrats());

        Button facturesButton = new Button("Voir mes factures");
        UiIcons.apply(facturesButton, FontAwesomeSolid.FILE_INVOICE, "#ffffff", 13);
        facturesButton.getStyleClass().add("action-button");
        facturesButton.setOnAction(event -> showFactures());

        shortcuts.getChildren().addAll(reservationsButton, contratsButton, facturesButton);
        return shortcuts;
    }

    private enum DossierPage {
        RESERVATIONS, VEHICULES, CONTRATS, FACTURES
    }

    private static class DossierSuivi {
        private final Reservation reservation;
        private final String etape;
        private final String prochaineAction;
        private final DossierPage page;

        private DossierSuivi(Reservation reservation, String etape, String prochaineAction, DossierPage page) {
            this.reservation = reservation;
            this.etape = etape;
            this.prochaineAction = prochaineAction;
            this.page = page;
        }
    }

    private GridPane createStatsGrid() {
        GridPane grid = new GridPane();
        grid.setHgap(15);
        grid.setVgap(12);
        grid.setAlignment(Pos.CENTER);
        grid.setPadding(new Insets(5, 0, 10, 0));
        for (int i = 0; i < 3; i++) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(100.0 / 3);
            column.setHgrow(Priority.ALWAYS);
            column.setMinWidth(0);
            grid.getColumnConstraints().add(column);
        }

        List<Reservation> reservations = reservationDAO.getByClient(clientId);
        List<Contrat> contrats = getClientContrats();
        List<Facture> factures = getClientFactures();
        List<Sanction> sanctions = sanctionDAO.getByClient(clientId);

        int totalRes = reservations.size();
        int enAttente = 0, validees = 0;
        for (Reservation r : reservations) {
            if (Reservation.STATUT_EN_ATTENTE.equals(r.getStatut())) enAttente++;
            if (Reservation.STATUT_VALIDE.equals(r.getStatut())) validees++;
        }

        totalReservationsLabel = createStatCard(grid, FontAwesomeSolid.CALENDAR_ALT, String.valueOf(totalRes), "Mes réservations", "blue");
        enAttenteLabel = createStatCard(grid, FontAwesomeSolid.CLOCK, String.valueOf(enAttente), "En attente", "orange");
        valideesLabel = createStatCard(grid, FontAwesomeSolid.CHECK_CIRCLE, String.valueOf(validees), "Validées", "green");
        totalContratsLabel = createStatCard(grid, FontAwesomeSolid.FILE_CONTRACT, String.valueOf(contrats.size()), "Mes contrats", "purple");
        totalFacturesLabel = createStatCard(grid, FontAwesomeSolid.FILE_INVOICE, String.valueOf(factures.size()), "Mes factures", "red");
        totalSanctionsLabel = createStatCard(grid, FontAwesomeSolid.GAVEL, String.valueOf(sanctions.size()), "Sanctions", "gray");

        return grid;
    }

    private Label createStatCard(GridPane grid, FontAwesomeSolid icon, String number, String label, String colorClass) {
        VBox card = new VBox();
        card.setAlignment(Pos.CENTER);
        card.setSpacing(2);
        card.setPadding(new Insets(12, 15, 12, 15));
        card.setMinWidth(120);
        card.setPrefHeight(75);
        card.setMaxWidth(Double.MAX_VALUE);
        card.setStyle("-fx-background-color: white; -fx-background-radius: 8; -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.06), 6, 0, 0, 2); -fx-border-color: " + getColorForClass(colorClass) + "; -fx-border-width: 0 0 3 0; -fx-border-style: solid;");

        FontIcon iconLabel = UiIcons.icon(icon, getColorForClass(colorClass), 18);

        Label numberLabel = new Label(number);
        numberLabel.setStyle("-fx-font-size: 20; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        Label labelLabel = new Label(label);
        labelLabel.setStyle("-fx-font-size: 11; -fx-text-fill: #7f8c8d;");

        card.getChildren().addAll(iconLabel, numberLabel, labelLabel);
        int index = grid.getChildren().size();
        GridPane.setHgrow(card, Priority.ALWAYS);
        grid.add(card, index % 3, index / 3);

        return numberLabel;
    }

    private String getColorForClass(String colorClass) {
        return switch (colorClass) {
            case "blue" -> "#3498db";
            case "green" -> "#2ecc71";
            case "orange" -> "#f39c12";
            case "purple" -> "#9b59b6";
            case "red" -> "#e74c3c";
            case "gray" -> "#95a5a6";
            default -> "#3498db";
        };
    }

    // ===== MÉTHODES UTILITAIRES =====

    private String getVehiculeName(int vehiculeId) {
        Vehicule vehicule = vehiculeDAO.getById(vehiculeId);
        return vehicule != null ? vehicule.getMarque() + " " + vehicule.getModele() : "Véhicule #" + vehiculeId;
    }

    private List<Contrat> getClientContrats() {
        List<Reservation> reservations = reservationDAO.getByClient(clientId);
        List<Contrat> contrats = new java.util.ArrayList<>();
        for (Reservation r : reservations) {
            Contrat contrat = contratDAO.getByReservation(r.getIdReservation());
            if (contrat != null) {
                contrats.add(contrat);
            }
        }
        return contrats;
    }

    private List<Facture> getClientFactures() {
        List<Reservation> reservations = reservationDAO.getByClient(clientId);
        List<Facture> factures = new java.util.ArrayList<>();
        for (Reservation r : reservations) {
            Contrat contrat = contratDAO.getByReservation(r.getIdReservation());
            if (contrat != null) {
                Facture facture = factureDAO.getByContrat(contrat.getIdContrat());
                if (facture != null) {
                    factures.add(facture);
                }
            }
        }
        return factures;
    }

    public void refreshHomeStats() {
        if (totalReservationsLabel != null) {
            List<Reservation> reservations = reservationDAO.getByClient(clientId);
            int enAttente = 0, validees = 0;
            for (Reservation r : reservations) {
                if (Reservation.STATUT_EN_ATTENTE.equals(r.getStatut())) enAttente++;
                if (Reservation.STATUT_VALIDE.equals(r.getStatut())) validees++;
            }
            totalReservationsLabel.setText(String.valueOf(reservations.size()));
            enAttenteLabel.setText(String.valueOf(enAttente));
            valideesLabel.setText(String.valueOf(validees));
            totalContratsLabel.setText(String.valueOf(getClientContrats().size()));
            totalFacturesLabel.setText(String.valueOf(getClientFactures().size()));
            totalSanctionsLabel.setText(String.valueOf(sanctionDAO.getByClient(clientId).size()));

            loadDossierSuivi();
        }
    }

    // ===== CRÉATION DES CONTENUS DES PAGES (AVEC MISE EN CACHE) =====

    private VBox getReservationContent() {
        if (cachedReservationContent == null) {
            System.out.println("🔄 Création de la vue Réservations");
            clientReservationView = new ClientReservationView();
            clientReservationController = new ClientReservationController(clientReservationView);
            cachedReservationContent = clientReservationView.getRoot();
        }
        return cachedReservationContent;
    }

    private VBox getVehiculeContent() {
        if (cachedVehiculeContent == null) {
            System.out.println("🔄 Création de la vue Véhicules");
            clientVehiculeView = new ClientVehiculeView();
            clientVehiculeController = new ClientVehiculeController(
                    clientVehiculeView,
                    this::ouvrirReservationPour
            );
            cachedVehiculeContent = clientVehiculeView.getRoot();
        }
        return cachedVehiculeContent;
    }

    private void ouvrirReservationPour(Vehicule vehicule) {
        showReservations();
        clientReservationController.preparerFormulairePour(vehicule);
    }

    private VBox getContratContent() {
        if (cachedContratContent == null) {
            System.out.println("🔄 Création de la vue Contrats");
            clientContratView = new ClientContratView();
            clientContratController = new ClientContratController(clientContratView);
            cachedContratContent = clientContratView.getRoot();
        }
        return cachedContratContent;
    }

    private VBox getFactureContent() {
        if (cachedFactureContent == null) {
            System.out.println("🔄 Création de la vue Factures");
            clientFactureView = new ClientFactureView();
            clientFactureController = new ClientFactureController(clientFactureView);
            cachedFactureContent = clientFactureView.getRoot();
        }
        return cachedFactureContent;
    }

    private VBox getSanctionContent() {
        if (cachedSanctionContent == null) {
            System.out.println("🔄 Création de la vue Sanctions");
            clientSanctionView = new ClientSanctionView();
            clientSanctionController = new ClientSanctionController(clientSanctionView);
            cachedSanctionContent = clientSanctionView.getRoot();
        }
        return cachedSanctionContent;
    }

    private VBox getProfilContent() {
        if (cachedProfilContent == null) {
            System.out.println("🔄 Création de la vue Profil");
            clientProfilView = new ClientProfilView();
            clientProfilController = new ClientProfilController(clientProfilView);
            cachedProfilContent = clientProfilView.getRoot();
        }
        return cachedProfilContent;
    }

    // ===== MÉTHODES DE NAVIGATION (AVEC MISE EN CACHE) =====

    public void showHome() {
        setActiveMenuItem(menuAccueil);
        setPageTitle("Tableau de bord", FontAwesomeSolid.TACHOMETER_ALT);
        contentArea.getChildren().clear();
        contentArea.getChildren().add(getHomeContent());
        mainScrollPane.setVvalue(0);
        refreshHomeStats();
    }

    public void showReservations() {
        setActiveMenuItem(menuReservations);
        setPageTitle("Mes Réservations", FontAwesomeSolid.CALENDAR_ALT);
        contentArea.getChildren().clear();
        contentArea.getChildren().add(getReservationContent());
        mainScrollPane.setVvalue(0);
    }

    public void showVehicules() {
        setActiveMenuItem(menuVehicules);
        setPageTitle("Véhicules disponibles", FontAwesomeSolid.CAR);
        contentArea.getChildren().clear();
        contentArea.getChildren().add(getVehiculeContent());
        mainScrollPane.setVvalue(0);
    }

    public void showContrats() {
        setActiveMenuItem(menuContrats);
        setPageTitle("Mes Contrats", FontAwesomeSolid.FILE_CONTRACT);
        contentArea.getChildren().clear();
        contentArea.getChildren().add(getContratContent());
        mainScrollPane.setVvalue(0);
    }

    public void showFactures() {
        setActiveMenuItem(menuFactures);
        setPageTitle("Mes Factures", FontAwesomeSolid.FILE_INVOICE);
        contentArea.getChildren().clear();
        contentArea.getChildren().add(getFactureContent());
        mainScrollPane.setVvalue(0);
    }

    public void showSanctions() {
        setActiveMenuItem(menuSanctions);
        setPageTitle("Mes Sanctions", FontAwesomeSolid.GAVEL);
        contentArea.getChildren().clear();
        contentArea.getChildren().add(getSanctionContent());
        mainScrollPane.setVvalue(0);
    }

    public void showProfil() {
        setActiveMenuItem(menuProfil);
        setPageTitle("Mon Profil", FontAwesomeSolid.USER);
        contentArea.getChildren().clear();
        contentArea.getChildren().add(getProfilContent());
        mainScrollPane.setVvalue(0);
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
        UiIcons.apply(pageTitleLabel, icon, "#2ecc71", 18);
    }

    // ===== GETTERS =====

    public Scene getScene() { return scene; }
    public Stage getStage() { return stage; }
    public void show() { stage.show(); }
    public void close() { stage.close(); }

    public HBox getMenuAccueil() { return menuAccueil; }
    public HBox getMenuReservations() { return menuReservations; }
    public HBox getMenuVehicules() { return menuVehicules; }
    public HBox getMenuContrats() { return menuContrats; }
    public HBox getMenuFactures() { return menuFactures; }
    public HBox getMenuSanctions() { return menuSanctions; }
    public HBox getMenuProfil() { return menuProfil; }
    public Button getLogoutButton() { return logoutButton; }
}