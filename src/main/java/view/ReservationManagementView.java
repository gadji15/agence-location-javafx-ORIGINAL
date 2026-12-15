package view;

import dao.ClientDao;
import dao.ParkingDAO;
import dao.ReservationDAO;
import dao.VehiculeDAO;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import model.Client;
import model.Parking;
import model.Reservation;
import model.Vehicule;
import org.kordamp.ikonli.fontawesome5.FontAwesomeSolid;
import utils.AsyncDataLoader;
import utils.FormModalDialog;
import utils.UiIcons;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ReservationManagementView {

    private VBox root;
    private HBox statsBar;

    // ===== COMPOSANTS DE RECHERCHE =====
    private TextField searchField;
    private Button searchButton;
    private Button refreshButton;
    private ComboBox<String> statutFilterComboBox;

    // ===== TABLEAU DES RÉSERVATIONS =====
    private TableView<Reservation> reservationTable;
    private TableColumn<Reservation, String> colId;
    private TableColumn<Reservation, String> colClient;
    private TableColumn<Reservation, String> colVehicule;
    private TableColumn<Reservation, String> colImmatriculation;
    private TableColumn<Reservation, String> colDateDebut;
    private TableColumn<Reservation, String> colDateFin;
    private TableColumn<Reservation, String> colStatut;
    private TableColumn<Reservation, String> colLieux;
    private TableColumn<Reservation, Void> colActions;

    // ===== FORMULAIRE DE RÉSERVATION =====
    private VBox reservationFormContainer;
    private VBox reservationModalContent;
    private Dialog<Void> reservationDialog;
    private Dialog<Void> newClientDialog;
    private ComboBox<Client> clientComboBox;
    private Button nouveauClientBtn;
    private ComboBox<Vehicule> vehiculeComboBox;
    private DatePicker dateDebutPicker;
    private DatePicker dateFinPicker;
    private Label availabilityMessageLabel;
    private Button applySuggestedDatesButton;
    private ComboBox<Parking> lieuPriseEnChargeComboBox;  // ← CHANGÉ EN ComboBox
    private ComboBox<Parking> lieuRetourComboBox;          // ← CHANGÉ EN ComboBox
    private Button submitReservationButton;
    private Button cancelReservationButton;
    private Label formErrorLabel;

    // ===== FORMULAIRE NOUVEAU CLIENT (WALK-IN) =====
    private VBox newClientFormContainer;
    private TextField newNomField;
    private TextField newPrenomField;
    private TextField newEmailField;
    private TextField newTelephoneField;
    private TextField newAdresseField;
    private Button saveNewClientButton;
    private Button cancelNewClientButton;
    private Label newClientErrorLabel;

    // ===== DAO =====
    private ClientDao clientDAO;
    private VehiculeDAO vehiculeDAO;
    private ParkingDAO parkingDAO;
    private ReservationDAO reservationDAO;

    private final Map<Integer, VehicleAvailability> vehicleAvailability = new HashMap<>();
    private Map<Integer, Integer> placesDisponiblesParParking = Map.of();
    private long availabilityRequestVersion;
    private boolean vehicleOptionsLoaded;
    private boolean availabilityCheckRunning;
    private boolean availabilityCheckFailed;
    private boolean suppressAvailabilityRefresh;
    private DateRange suggestedDates;

    // ===== FORMATTEUR DE DATE =====
    private DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    // ===== RÉSERVATION SÉLECTIONNÉE =====
    private Reservation selectedReservation;

    // ===== INTERFACE DE CALLBACK =====
    public interface ReservationCallback {
        void onAccept(Reservation reservation);
        void onRefuse(Reservation reservation);
        void onCancel(Reservation reservation);
        void onDelete(Reservation reservation);
        void onCreateReservation(int clientId, int vehiculeId, java.time.LocalDateTime dateDebut,
                                 java.time.LocalDateTime dateFin, String lieuPriseEnCharge, String lieuRetour);
        void onCreateClient(String nom, String prenom, String email, String telephone, String adresse);
    }

    private ReservationCallback callback;

    public ReservationManagementView() {
        this.clientDAO = new ClientDao();
        this.vehiculeDAO = new VehiculeDAO();
        this.parkingDAO = new ParkingDAO();
        this.reservationDAO = new ReservationDAO();
        initUI();
    }

    private void initUI() {
        root = new VBox();
        root.setSpacing(15);
        root.setPadding(new Insets(10));

        Label titleLabel = new Label("Gestion des Réservations");
        UiIcons.apply(titleLabel, FontAwesomeSolid.CALENDAR_ALT, "#2878a5", 18);
        titleLabel.setStyle("-fx-font-size: 18; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        FlowPane searchBar = createSearchBar();
        VBox formSection = createReservationForm();
        createNewClientForm();
        statsBar = createStatsBar();
        createTable();

        // Le formulaire walk-in s'ouvre dans une fenêtre dédiée afin que le
        // contenu de la réservation ne grandisse pas hors de sa zone visible.
        reservationModalContent = new VBox(12, formSection);
        reservationModalContent.setPadding(new Insets(8));

        root.getChildren().addAll(
                titleLabel,
                searchBar,
                statsBar,
                reservationTable
        );

        VBox.setVgrow(reservationTable, Priority.ALWAYS);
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
        searchButton.setStyle("-fx-background-color: #3498db; -fx-text-fill: white; -fx-pref-height: 32; -fx-padding: 0 15; -fx-background-radius: 4; -fx-cursor: hand;");

        refreshButton = new Button("Rafraîchir");
        UiIcons.apply(refreshButton, FontAwesomeSolid.SYNC_ALT, "#ffffff", 14);
        refreshButton.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white; -fx-pref-height: 32; -fx-padding: 0 15; -fx-background-radius: 4; -fx-cursor: hand;");

        Label filterLabel = new Label("Filtrer :");
        filterLabel.setStyle("-fx-font-weight: 600; -fx-text-fill: #34495e;");

        statutFilterComboBox = new ComboBox<>();
        statutFilterComboBox.getItems().addAll(
                "Tous", Reservation.STATUT_EN_ATTENTE, Reservation.STATUT_VALIDE,
                Reservation.STATUT_REFUSEE, Reservation.STATUT_ANNULEE
        );
        statutFilterComboBox.setValue("Tous");
        statutFilterComboBox.setPrefWidth(130);
        statutFilterComboBox.getStyleClass().add("input-field");

        Button nouvelleReservationBtn = new Button("Nouvelle réservation");
        UiIcons.apply(nouvelleReservationBtn, FontAwesomeSolid.PLUS, "#ffffff", 14);
        nouvelleReservationBtn.setStyle("-fx-background-color: #2980b9; -fx-text-fill: white; -fx-pref-height: 32; -fx-padding: 0 20; -fx-background-radius: 4; -fx-cursor: hand; -fx-font-weight: bold;");
        nouvelleReservationBtn.setOnAction(e -> showReservationForm());

        searchBar.getChildren().addAll(
                searchLabel, searchField, searchButton, refreshButton,
                filterLabel, statutFilterComboBox, nouvelleReservationBtn
        );
        return searchBar;
    }

    // ===== FORMULAIRE DE RÉSERVATION AVEC COMBOBOX PARKINGS =====
    private VBox createReservationForm() {
        reservationFormContainer = new VBox();
        reservationFormContainer.setSpacing(12);
        reservationFormContainer.setPadding(new Insets(15));
        reservationFormContainer.setStyle("-fx-background-color: #f8f9fa; -fx-background-radius: 8; -fx-border-color: #e0e5ec; -fx-border-radius: 8; -fx-border-width: 1;");
        reservationFormContainer.setVisible(false);
        reservationFormContainer.setManaged(false);

        Label formTitle = new Label("Nouvelle réservation");
        UiIcons.apply(formTitle, FontAwesomeSolid.CALENDAR_PLUS, "#2878a5", 16);
        formTitle.setStyle("-fx-font-size: 16; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        GridPane formGrid = new GridPane();
        formGrid.setHgap(15);
        formGrid.setVgap(10);
        formGrid.setPadding(new Insets(10, 0, 10, 0));

        int row = 0;

        // ===== CLIENT =====
        Label clientLabel = new Label("Client *");
        clientLabel.setStyle("-fx-font-weight: 600; -fx-text-fill: #34495e;");
        clientComboBox = new ComboBox<>();
        clientComboBox.setPromptText("Sélectionner un client existant...");
        clientComboBox.setPrefWidth(250);
        clientComboBox.getStyleClass().add("input-field");

        nouveauClientBtn = new Button("Nouveau client (walk-in)");
        UiIcons.apply(nouveauClientBtn, FontAwesomeSolid.USER_PLUS, "#ffffff", 13);
        nouveauClientBtn.setStyle("-fx-background-color: #f39c12; -fx-text-fill: white; -fx-pref-height: 32; -fx-padding: 0 15; -fx-background-radius: 4; -fx-cursor: hand; -fx-font-weight: bold;");
        nouveauClientBtn.setOnAction(e -> showNewClientForm());

        HBox clientRow = new HBox(10);
        clientRow.setAlignment(Pos.CENTER_LEFT);
        clientRow.getChildren().addAll(clientComboBox, nouveauClientBtn);

        formGrid.add(clientLabel, 0, row);
        formGrid.add(clientRow, 1, row, 3, 1);

        // ===== VÉHICULE =====
        row++;
        Label vehiculeLabel = new Label("Véhicule *");
        vehiculeLabel.setStyle("-fx-font-weight: 600; -fx-text-fill: #34495e;");
        vehiculeComboBox = new ComboBox<>();
        vehiculeComboBox.setPromptText("Sélectionner un véhicule...");
        vehiculeComboBox.setPrefWidth(250);
        vehiculeComboBox.getStyleClass().add("input-field");
        configureVehicleCells();
        vehiculeComboBox.valueProperty().addListener((obs, oldValue, newValue) -> {
            if (newValue != null && newValue.getIdParking() != null) {
                lieuPriseEnChargeComboBox.getItems().stream()
                        .filter(parking -> parking.getIdParking() == newValue.getIdParking())
                        .findFirst().ifPresentOrElse(lieuPriseEnChargeComboBox::setValue,
                                () -> lieuPriseEnChargeComboBox.setValue(null));
            } else {
                lieuPriseEnChargeComboBox.setValue(null);
            }
            if (!suppressAvailabilityRefresh) {
                clearFormError();
                updateAvailabilityMessage();
            }
        });

        formGrid.add(vehiculeLabel, 0, row);
        formGrid.add(vehiculeComboBox, 1, row);

        // ===== DATES =====
        row++;
        Label dateDebutLabel = new Label("Date de début *");
        dateDebutLabel.setStyle("-fx-font-weight: 600; -fx-text-fill: #34495e;");
        dateDebutPicker = new DatePicker();
        dateDebutPicker.setPromptText("jj/mm/aaaa");
        dateDebutPicker.setPrefWidth(200);
        dateDebutPicker.getStyleClass().add("input-field");

        Label dateFinLabel = new Label("Date de fin *");
        dateFinLabel.setStyle("-fx-font-weight: 600; -fx-text-fill: #34495e;");
        dateFinPicker = new DatePicker();
        dateFinPicker.setPromptText("jj/mm/aaaa");
        dateFinPicker.setPrefWidth(200);
        dateFinPicker.getStyleClass().add("input-field");

        formGrid.add(dateDebutLabel, 0, row);
        formGrid.add(dateDebutPicker, 1, row);
        formGrid.add(dateFinLabel, 2, row);
        formGrid.add(dateFinPicker, 3, row);
        dateDebutPicker.valueProperty().addListener((obs, oldValue, newValue) -> {
            if (!suppressAvailabilityRefresh) {
                clearFormError();
                refreshVehicleAvailability();
            }
        });
        dateFinPicker.valueProperty().addListener((obs, oldValue, newValue) -> {
            if (!suppressAvailabilityRefresh) {
                clearFormError();
                refreshVehicleAvailability();
            }
        });

        // Le statut apparaît immédiatement sous les dates et reste lisible
        // même lorsque le véhicule choisi n'est pas disponible.
        row++;
        availabilityMessageLabel = new Label("Choisissez les dates pour vérifier la disponibilité.");
        availabilityMessageLabel.setWrapText(true);
        availabilityMessageLabel.setMaxWidth(Double.MAX_VALUE);
        availabilityMessageLabel.setStyle("-fx-text-fill: #64748b; -fx-font-size: 12; -fx-font-style: italic;");

        applySuggestedDatesButton = new Button("Appliquer");
        applySuggestedDatesButton.setPrefWidth(86);
        applySuggestedDatesButton.setAccessibleText("Appliquer la période proposée");
        applySuggestedDatesButton.setStyle("-fx-background-color: #2878a5; -fx-text-fill: white; "
                + "-fx-padding: 6 12; -fx-background-radius: 4; -fx-cursor: hand; -fx-font-weight: bold;");
        applySuggestedDatesButton.setVisible(false);
        applySuggestedDatesButton.setManaged(false);
        applySuggestedDatesButton.setOnAction(event -> applySuggestedDates());

        HBox availabilityRow = new HBox(10, availabilityMessageLabel, applySuggestedDatesButton);
        availabilityRow.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(availabilityMessageLabel, Priority.ALWAYS);
        formGrid.add(availabilityRow, 1, row, 3, 1);

        // ===== LIEUX : COMBOBOX PARKINGS =====
        row++;
        Label lieuPriseLabel = new Label("Lieu de prise en charge *");
        lieuPriseLabel.setStyle("-fx-font-weight: 600; -fx-text-fill: #34495e;");
        lieuPriseEnChargeComboBox = new ComboBox<>();
        lieuPriseEnChargeComboBox.setPromptText("Sélectionner un parking...");
        lieuPriseEnChargeComboBox.setPrefWidth(200);
        lieuPriseEnChargeComboBox.getStyleClass().add("input-field");

        Label lieuRetourLabel = new Label("Lieu de retour *");
        lieuRetourLabel.setStyle("-fx-font-weight: 600; -fx-text-fill: #34495e;");
        lieuRetourComboBox = new ComboBox<>();
        lieuRetourComboBox.setPromptText("Sélectionner un parking...");
        lieuRetourComboBox.setPrefWidth(200);
        lieuRetourComboBox.getStyleClass().add("input-field");

        formGrid.add(lieuPriseLabel, 0, row);
        formGrid.add(lieuPriseEnChargeComboBox, 1, row);
        formGrid.add(lieuRetourLabel, 2, row);
        formGrid.add(lieuRetourComboBox, 3, row);

        // ===== CONVERTISSEUR POUR AFFICHER LE NOM DU PARKING =====
        javafx.util.StringConverter<Parking> parkingConverter = new javafx.util.StringConverter<Parking>() {
            @Override
            public String toString(Parking p) {
                return p != null ? p.getNom() + " (" + p.getAdresse() + ")" : "";
            }
            @Override
            public Parking fromString(String string) {
                return null;
            }
        };
        lieuPriseEnChargeComboBox.setConverter(parkingConverter);
        lieuRetourComboBox.setConverter(parkingConverter);
        lieuRetourComboBox.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(Parking parking, boolean empty) {
                super.updateItem(parking, empty);
                setText(empty || parking == null ? null : parking.getNom() + " — "
                        + placesDisponiblesParParking.getOrDefault(parking.getIdParking(), 0) + " place(s) libre(s)");
            }
        });
        lieuRetourComboBox.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(Parking parking, boolean empty) {
                super.updateItem(parking, empty);
                setText(empty || parking == null ? null : parking.getNom() + " — "
                        + placesDisponiblesParParking.getOrDefault(parking.getIdParking(), 0) + " place(s) libre(s)");
            }
        });

        // ===== MESSAGE D'ERREUR =====
        formErrorLabel = new Label();
        formErrorLabel.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 12; -fx-padding: 5 0 0 0; -fx-font-weight: 600;");
        formErrorLabel.setManaged(false);
        formErrorLabel.setVisible(false);

        // ===== BOUTONS =====
        HBox buttonBox = new HBox();
        buttonBox.setSpacing(10);
        buttonBox.setAlignment(Pos.CENTER_RIGHT);

        submitReservationButton = new Button("Confirmer la réservation");
        UiIcons.apply(submitReservationButton, FontAwesomeSolid.CHECK, "#ffffff", 14);
        submitReservationButton.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white; -fx-pref-height: 36; -fx-padding: 0 20; -fx-background-radius: 4; -fx-cursor: hand; -fx-font-weight: bold;");

        cancelReservationButton = new Button("Annuler");
        UiIcons.apply(cancelReservationButton, FontAwesomeSolid.TIMES, "#ffffff", 14);
        cancelReservationButton.setStyle("-fx-background-color: #95a5a6; -fx-text-fill: white; -fx-pref-height: 36; -fx-padding: 0 20; -fx-background-radius: 4; -fx-cursor: hand;");
        cancelReservationButton.setOnAction(e -> hideReservationForm());

        buttonBox.getChildren().addAll(cancelReservationButton, submitReservationButton);

        reservationFormContainer.getChildren().addAll(formTitle, formGrid, formErrorLabel, buttonBox);
        return reservationFormContainer;
    }

    private void configureVehicleCells() {
        vehiculeComboBox.setCellFactory(list -> createVehicleCell());
        vehiculeComboBox.setButtonCell(createVehicleCell());
    }

    private ListCell<Vehicule> createVehicleCell() {
        return new ListCell<>() {
            @Override
            protected void updateItem(Vehicule vehicule, boolean empty) {
                super.updateItem(vehicule, empty);
                if (empty || vehicule == null) {
                    setText(null);
                    setTextFill(Color.web("#34495e"));
                    setStyle("");
                    return;
                }

                VehicleAvailability availability = vehicleAvailability.get(vehicule.getIdVehicule());
                if (availabilityCheckRunning && hasValidDateRange()) {
                    setVehicleCell("Vérification… · " + vehicleLabel(vehicule), "#64748b");
                } else if (availability != null) {
                    setVehicleCell((availability.isAvailable ? "Disponible · " : "Indisponible · ")
                            + vehicleLabel(vehicule), availability.isAvailable ? "#16834a" : "#c0392b");
                } else {
                    setVehicleCell(vehicleLabel(vehicule), "#34495e");
                }
            }

            private void setVehicleCell(String text, String color) {
                setText(text);
                setTextFill(Color.web(color));
                // Les règles CSS globales des ComboBox écrasent setTextFill.
                // Un style local garde l'état vert/rouge dans la liste et la valeur sélectionnée.
                setStyle("-fx-text-fill: " + color + ";");
            }
        };
    }

    private String vehicleLabel(Vehicule vehicule) {
        return vehicule.getMarque() + " " + vehicule.getModele() + " - " + vehicule.getImmatriculation();
    }

    private boolean hasValidDateRange() {
        LocalDate debut = dateDebutPicker.getValue();
        LocalDate fin = dateFinPicker.getValue();
        return debut != null && fin != null && fin.isAfter(debut);
    }

    /** Met à jour les états sans bloquer l'interface pendant la lecture SQL. */
    public void refreshVehicleAvailability() {
        long requestVersion = ++availabilityRequestVersion;
        vehicleAvailability.clear();
        suggestedDates = null;
        availabilityCheckRunning = false;
        availabilityCheckFailed = false;
        configureVehicleCells();

        LocalDate dateDebut = dateDebutPicker.getValue();
        LocalDate dateFin = dateFinPicker.getValue();
        if (dateDebut == null || dateFin == null) {
            updateAvailabilityMessage();
            updateSubmitAvailabilityState();
            return;
        }
        if (!dateFin.isAfter(dateDebut)) {
            availabilityMessageLabel.setText("La date de fin doit être postérieure à la date de début.");
            availabilityMessageLabel.setTextFill(Color.web("#c0392b"));
            applySuggestedDatesButton.setVisible(false);
            applySuggestedDatesButton.setManaged(false);
            updateSubmitAvailabilityState();
            return;
        }
        if (!vehicleOptionsLoaded) {
            availabilityMessageLabel.setText("Chargement des véhicules avant vérification…");
            availabilityMessageLabel.setTextFill(Color.web("#64748b"));
            updateSubmitAvailabilityState();
            return;
        }
        if (vehiculeComboBox.getItems().isEmpty()) {
            availabilityMessageLabel.setText("Aucun véhicule actif à vérifier.");
            availabilityMessageLabel.setTextFill(Color.web("#64748b"));
            updateSubmitAvailabilityState();
            return;
        }

        DateRange requested = new DateRange(dateDebut.atTime(10, 0), dateFin.atTime(10, 0));
        List<Integer> vehicleIds = vehiculeComboBox.getItems().stream()
                .map(Vehicule::getIdVehicule)
                .toList();
        availabilityCheckRunning = true;
        updateAvailabilityMessage();
        updateSubmitAvailabilityState();
        configureVehicleCells();

        AsyncDataLoader.load(
                () -> reservationDAO.getReservationsBloquantes(vehicleIds, requested.start),
                reservations -> {
                    if (requestVersion != availabilityRequestVersion || !isCurrentDateRange(requested)) {
                        return;
                    }

                    Map<Integer, List<Reservation>> reservationsByVehicle = new HashMap<>();
                    for (Reservation reservation : reservations) {
                        reservationsByVehicle.computeIfAbsent(reservation.getIdVehicule(), key -> new ArrayList<>())
                                .add(reservation);
                    }

                    for (Vehicule vehicule : vehiculeComboBox.getItems()) {
                        List<Reservation> periods = reservationsByVehicle
                                .getOrDefault(vehicule.getIdVehicule(), List.of());
                        List<Reservation> conflicts = periods.stream()
                                .filter(reservation -> overlaps(reservation, requested))
                                .toList();
                        DateRange nextPeriod = conflicts.isEmpty()
                                ? null
                                : findNextCompatiblePeriod(requested, periods);
                        vehicleAvailability.put(vehicule.getIdVehicule(), new VehicleAvailability(
                                conflicts.isEmpty(), conflicts, nextPeriod,
                                ChronoUnit.DAYS.between(dateDebut, dateFin) + 1));
                    }

                    availabilityCheckRunning = false;
                    availabilityCheckFailed = false;
                    configureVehicleCells();
                    updateAvailabilityMessage();
                    updateSubmitAvailabilityState();
                },
                exception -> {
                    if (requestVersion != availabilityRequestVersion) {
                        return;
                    }
                    availabilityCheckRunning = false;
                    availabilityCheckFailed = true;
                    configureVehicleCells();
                    updateAvailabilityMessage();
                    updateSubmitAvailabilityState();
                }
        );
    }

    private boolean isCurrentDateRange(DateRange requested) {
        return hasValidDateRange()
                && dateDebutPicker.getValue().atTime(10, 0).equals(requested.start)
                && dateFinPicker.getValue().atTime(10, 0).equals(requested.end);
    }

    private boolean overlaps(Reservation reservation, DateRange period) {
        return !reservation.getDateDebut().isAfter(period.end)
                && !reservation.getDateFin().isBefore(period.start);
    }

    private DateRange findNextCompatiblePeriod(DateRange requested, List<Reservation> periods) {
        long durationDays = ChronoUnit.DAYS.between(requested.start.toLocalDate(), requested.end.toLocalDate()) + 1;
        LocalDateTime candidateStart = requested.start;
        try {
            for (Reservation reservation : periods) {
                if (reservation.getDateFin().isBefore(candidateStart)) {
                    continue;
                }

                LocalDateTime candidateEnd = candidateStart.plusDays(durationDays - 1);
                if (reservation.getDateDebut().isAfter(candidateEnd)) {
                    return new DateRange(candidateStart, candidateEnd);
                }

                if (!reservation.getDateDebut().isAfter(candidateEnd)
                        && !reservation.getDateFin().isBefore(candidateStart)) {
                    LocalDateTime sameDayPickup = reservation.getDateFin().toLocalDate().atTime(10, 0);
                    candidateStart = sameDayPickup.isAfter(reservation.getDateFin())
                            ? sameDayPickup
                            : sameDayPickup.plusDays(1);
                }
            }
            return new DateRange(candidateStart, candidateStart.plusDays(durationDays - 1));
        } catch (DateTimeException | ArithmeticException exception) {
            return null;
        }
    }

    private void updateAvailabilityMessage() {
        if (availabilityMessageLabel == null) {
            return;
        }
        suggestedDates = null;
        availabilityMessageLabel.setTooltip(null);
        applySuggestedDatesButton.setVisible(false);
        applySuggestedDatesButton.setManaged(false);

        if (dateDebutPicker.getValue() == null || dateFinPicker.getValue() == null) {
            availabilityMessageLabel.setText("Choisissez les dates pour vérifier la disponibilité.");
            availabilityMessageLabel.setTextFill(Color.web("#64748b"));
            updateSubmitAvailabilityState();
            return;
        }
        if (!hasValidDateRange()) {
            availabilityMessageLabel.setText("La date de fin doit être postérieure à la date de début.");
            availabilityMessageLabel.setTextFill(Color.web("#c0392b"));
            updateSubmitAvailabilityState();
            return;
        }
        if (!vehicleOptionsLoaded) {
            availabilityMessageLabel.setText("Chargement des véhicules avant vérification…");
            availabilityMessageLabel.setTextFill(Color.web("#64748b"));
            updateSubmitAvailabilityState();
            return;
        }
        if (availabilityCheckRunning) {
            availabilityMessageLabel.setText("Vérification des disponibilités pour ces dates…");
            availabilityMessageLabel.setTextFill(Color.web("#64748b"));
            updateSubmitAvailabilityState();
            return;
        }
        if (availabilityCheckFailed) {
            availabilityMessageLabel.setText("Vérification indisponible. La disponibilité sera contrôlée à la confirmation.");
            availabilityMessageLabel.setTextFill(Color.web("#b7791f"));
            updateSubmitAvailabilityState();
            return;
        }

        Vehicule selectedVehicle = vehiculeComboBox.getValue();
        VehicleAvailability selectedAvailability = selectedVehicle == null
                ? null : vehicleAvailability.get(selectedVehicle.getIdVehicule());
        if (selectedVehicle != null && selectedAvailability != null) {
            if (selectedAvailability.isAvailable) {
                availabilityMessageLabel.setText("Ce véhicule est disponible pour la période choisie.");
                availabilityMessageLabel.setTextFill(Color.web("#16834a"));
            } else {
                if (selectedAvailability.nextPeriod != null) {
                    String message = "Indisponible · prochain créneau ("
                            + selectedAvailability.durationDays + " j) : "
                            + formatAvailabilityRange(selectedAvailability.nextPeriod);
                    availabilityMessageLabel.setText(message);
                    suggestedDates = selectedAvailability.nextPeriod;
                    applySuggestedDatesButton.setVisible(true);
                    applySuggestedDatesButton.setManaged(true);
                } else {
                    availabilityMessageLabel.setText("Indisponible · aucun créneau compatible calculé.");
                }
                availabilityMessageLabel.setTextFill(Color.web("#c0392b"));
                availabilityMessageLabel.setTooltip(createAvailabilityTooltip(selectedAvailability));
            }
            updateSubmitAvailabilityState();
            return;
        }

        long availableCount = vehicleAvailability.values().stream().filter(info -> info.isAvailable).count();
        int totalCount = vehicleAvailability.size();
        if (availableCount == 0) {
            availabilityMessageLabel.setText("Aucun véhicule disponible · 0/" + totalCount);
        } else {
            availabilityMessageLabel.setText("Disponibles : " + availableCount + "/" + totalCount + " véhicules");
        }
        availabilityMessageLabel.setTextFill(availableCount == 0 ? Color.web("#c0392b") : Color.web("#34495e"));
        Tooltip help = new Tooltip("Les véhicules indisponibles restent visibles. Sélectionnez-en un "
                + "pour consulter les réservations qui bloquent et le prochain créneau compatible.");
        help.setWrapText(true);
        help.setMaxWidth(340);
        availabilityMessageLabel.setTooltip(help);
        updateSubmitAvailabilityState();
    }

    private String formatAvailabilityDate(LocalDateTime date) {
        return date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    }

    private String formatAvailabilityRange(DateRange period) {
        LocalDate start = period.start.toLocalDate();
        LocalDate end = period.end.toLocalDate();
        if (start.getYear() == end.getYear()) {
            return start.format(DateTimeFormatter.ofPattern("dd/MM")) + "–"
                    + end.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        }
        return formatAvailabilityDate(period.start) + "–" + formatAvailabilityDate(period.end);
    }

    private Tooltip createAvailabilityTooltip(VehicleAvailability availability) {
        StringBuilder details = new StringBuilder();
        if (availability.conflicts.size() == 1) {
            Reservation conflict = availability.conflicts.get(0);
            details.append("Réservation bloquante : du ")
                    .append(formatAvailabilityDate(conflict.getDateDebut()))
                    .append(" au ").append(formatAvailabilityDate(conflict.getDateFin()));
        } else {
            details.append("Réservations qui bloquent la période :");
            for (Reservation conflict : availability.conflicts) {
                details.append("\n• du ")
                        .append(formatAvailabilityDate(conflict.getDateDebut()))
                        .append(" au ").append(formatAvailabilityDate(conflict.getDateFin()));
            }
        }
        if (availability.nextPeriod != null) {
            details.append("\n\nProchaine période compatible pour ")
                    .append(availability.durationDays).append(" jour(s) : ")
                    .append(formatAvailabilityRange(availability.nextPeriod));
        }

        Tooltip tooltip = new Tooltip(details.toString());
        tooltip.setWrapText(true);
        tooltip.setMaxWidth(380);
        return tooltip;
    }

    private void updateSubmitAvailabilityState() {
        if (submitReservationButton == null || vehiculeComboBox == null) {
            return;
        }
        Vehicule selectedVehicle = vehiculeComboBox.getValue();
        VehicleAvailability selectedAvailability = selectedVehicle == null
                ? null : vehicleAvailability.get(selectedVehicle.getIdVehicule());
        boolean selectedVehicleIsBeingChecked = selectedVehicle != null
                && availabilityCheckRunning && hasValidDateRange();
        submitReservationButton.setDisable(selectedVehicleIsBeingChecked
                || (selectedAvailability != null && !selectedAvailability.isAvailable));
    }

    private void applySuggestedDates() {
        if (suggestedDates == null) {
            return;
        }
        suppressAvailabilityRefresh = true;
        try {
            dateDebutPicker.setValue(suggestedDates.start.toLocalDate());
            dateFinPicker.setValue(suggestedDates.end.toLocalDate());
        } finally {
            suppressAvailabilityRefresh = false;
        }
        suggestedDates = null;
        clearFormError();
        refreshVehicleAvailability();
    }

    private static final class DateRange {
        private final LocalDateTime start;
        private final LocalDateTime end;

        private DateRange(LocalDateTime start, LocalDateTime end) {
            this.start = start;
            this.end = end;
        }
    }

    private static final class VehicleAvailability {
        private final boolean isAvailable;
        private final List<Reservation> conflicts;
        private final DateRange nextPeriod;
        private final long durationDays;

        private VehicleAvailability(boolean isAvailable, List<Reservation> conflicts,
                                    DateRange nextPeriod, long durationDays) {
            this.isAvailable = isAvailable;
            this.conflicts = conflicts;
            this.nextPeriod = nextPeriod;
            this.durationDays = durationDays;
        }
    }

    // ===== FORMULAIRE NOUVEAU CLIENT =====
    private VBox createNewClientForm() {
        newClientFormContainer = new VBox();
        newClientFormContainer.setSpacing(12);
        newClientFormContainer.setPadding(new Insets(15));
        newClientFormContainer.setStyle("-fx-background-color: #fef9e7; -fx-background-radius: 8; -fx-border-color: #f39c12; -fx-border-radius: 8; -fx-border-width: 1;");
        newClientFormContainer.setVisible(false);
        newClientFormContainer.setManaged(false);

        Label formTitle = new Label("Nouveau client (sans compte)");
        UiIcons.apply(formTitle, FontAwesomeSolid.USER_PLUS, "#2878a5", 16);
        formTitle.setStyle("-fx-font-size: 16; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        Label infoLabel = new Label("Ce client n'aura pas de compte. Il pourra être associé à une réservation.");
        UiIcons.apply(infoLabel, FontAwesomeSolid.INFO_CIRCLE, "#64748b", 12);
        infoLabel.setStyle("-fx-font-size: 12; -fx-text-fill: #7f8c8d; -fx-font-style: italic;");

        GridPane formGrid = new GridPane();
        formGrid.setHgap(15);
        formGrid.setVgap(10);
        formGrid.setPadding(new Insets(10, 0, 10, 0));

        int row = 0;

        Label nomLabel = new Label("Nom *");
        nomLabel.setStyle("-fx-font-weight: 600; -fx-text-fill: #34495e;");
        newNomField = new TextField();
        newNomField.setPromptText("Dupont");
        newNomField.setPrefWidth(200);
        newNomField.getStyleClass().add("input-field");

        Label prenomLabel = new Label("Prénom *");
        prenomLabel.setStyle("-fx-font-weight: 600; -fx-text-fill: #34495e;");
        newPrenomField = new TextField();
        newPrenomField.setPromptText("Jean");
        newPrenomField.setPrefWidth(200);
        newPrenomField.getStyleClass().add("input-field");

        formGrid.add(nomLabel, 0, row);
        formGrid.add(newNomField, 1, row);
        formGrid.add(prenomLabel, 2, row);
        formGrid.add(newPrenomField, 3, row);

        row++;
        Label emailLabel = new Label("Email *");
        emailLabel.setStyle("-fx-font-weight: 600; -fx-text-fill: #34495e;");
        newEmailField = new TextField();
        newEmailField.setPromptText("jean.dupont@email.com");
        newEmailField.setPrefWidth(250);
        newEmailField.getStyleClass().add("input-field");

        Label telephoneLabel = new Label("Téléphone *");
        telephoneLabel.setStyle("-fx-font-weight: 600; -fx-text-fill: #34495e;");
        newTelephoneField = new TextField();
        newTelephoneField.setPromptText("771234567");
        newTelephoneField.setPrefWidth(200);
        newTelephoneField.getStyleClass().add("input-field");

        formGrid.add(emailLabel, 0, row);
        formGrid.add(newEmailField, 1, row);
        formGrid.add(telephoneLabel, 2, row);
        formGrid.add(newTelephoneField, 3, row);

        row++;
        Label adresseLabel = new Label("Adresse");
        adresseLabel.setStyle("-fx-font-weight: 600; -fx-text-fill: #34495e;");
        newAdresseField = new TextField();
        newAdresseField.setPromptText("12 Rue de Paris, Dakar");
        newAdresseField.setPrefWidth(400);
        newAdresseField.getStyleClass().add("input-field");

        formGrid.add(adresseLabel, 0, row);
        formGrid.add(newAdresseField, 1, row, 3, 1);

        newClientErrorLabel = new Label();
        newClientErrorLabel.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 12; -fx-padding: 5 0 0 0; -fx-font-weight: 600;");
        newClientErrorLabel.setManaged(false);
        newClientErrorLabel.setVisible(false);

        HBox buttonBox = new HBox();
        buttonBox.setSpacing(10);
        buttonBox.setAlignment(Pos.CENTER_RIGHT);

        saveNewClientButton = new Button("Créer le client");
        UiIcons.apply(saveNewClientButton, FontAwesomeSolid.SAVE, "#ffffff", 14);
        saveNewClientButton.setStyle("-fx-background-color: #f39c12; -fx-text-fill: white; -fx-pref-height: 36; -fx-padding: 0 20; -fx-background-radius: 4; -fx-cursor: hand; -fx-font-weight: bold;");

        cancelNewClientButton = new Button("Annuler");
        UiIcons.apply(cancelNewClientButton, FontAwesomeSolid.TIMES, "#ffffff", 14);
        cancelNewClientButton.setStyle("-fx-background-color: #95a5a6; -fx-text-fill: white; -fx-pref-height: 36; -fx-padding: 0 20; -fx-background-radius: 4; -fx-cursor: hand;");
        cancelNewClientButton.setOnAction(e -> hideNewClientForm());

        buttonBox.getChildren().addAll(cancelNewClientButton, saveNewClientButton);

        newClientFormContainer.getChildren().addAll(formTitle, infoLabel, formGrid, newClientErrorLabel, buttonBox);
        return newClientFormContainer;
    }

    // ===== AFFICHAGE DU FORMULAIRE NOUVEAU CLIENT =====
    public void showNewClientForm() {
        if (reservationDialog == null || !reservationDialog.isShowing()
                || (newClientDialog != null && newClientDialog.isShowing())) {
            return;
        }

        newClientFormContainer.setVisible(true);
        newClientFormContainer.setManaged(true);
        clearNewClientForm();

        if (newClientDialog == null) {
            ScrollPane clientFormScrollPane = new ScrollPane(newClientFormContainer);
            clientFormScrollPane.setFitToWidth(true);
            clientFormScrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            clientFormScrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
            clientFormScrollPane.setPrefViewportHeight(320);
            clientFormScrollPane.setMaxHeight(420);

            newClientDialog = FormModalDialog.create(nouveauClientBtn, clientFormScrollPane, 740);
            newClientDialog.setTitle("Nouveau client (walk-in)");
            newClientDialog.setOnShown(event -> newNomField.requestFocus());
            newClientDialog.setOnHidden(event -> {
                newClientFormContainer.setVisible(false);
                newClientFormContainer.setManaged(false);
                clearNewClientForm();
            });
        }

        newClientDialog.show();
    }

    public void hideNewClientForm() {
        if (newClientDialog != null && newClientDialog.isShowing()) {
            newClientDialog.close();
            return;
        }
        newClientFormContainer.setVisible(false);
        newClientFormContainer.setManaged(false);
        clearNewClientForm();
    }

    private void clearNewClientForm() {
        newNomField.clear();
        newPrenomField.clear();
        newEmailField.clear();
        newTelephoneField.clear();
        newAdresseField.clear();
        newClientErrorLabel.setVisible(false);
        newClientErrorLabel.setManaged(false);
        newClientErrorLabel.setText("");
    }

    public void showNewClientError(String message) {
        newClientErrorLabel.setText(message);
        newClientErrorLabel.setManaged(true);
        newClientErrorLabel.setVisible(true);
    }

    public void clearNewClientError() {
        newClientErrorLabel.setText("");
        newClientErrorLabel.setManaged(false);
        newClientErrorLabel.setVisible(false);
    }

    // ===== GESTION DU FORMULAIRE DE RÉSERVATION =====
    public void showReservationForm() {
        if (reservationDialog != null && reservationDialog.isShowing()) {
            return;
        }

        clearForm();
        hideNewClientForm();
        loadClientsVehiculesParkings();
        reservationFormContainer.setVisible(true);
        reservationFormContainer.setManaged(true);

        if (reservationDialog == null) {
            reservationDialog = FormModalDialog.create(root, reservationModalContent, 850);
            reservationDialog.setOnHidden(event -> resetReservationModal());
        }
        reservationDialog.setTitle("Nouvelle réservation");
        reservationDialog.show();
    }

    public void hideReservationForm() {
        if (reservationDialog != null && reservationDialog.isShowing()) {
            reservationDialog.close();
        } else {
            resetReservationModal();
        }
    }

    private void resetReservationModal() {
        reservationFormContainer.setVisible(false);
        reservationFormContainer.setManaged(false);
        hideNewClientForm();
        clearForm();
    }

    private void clearForm() {
        suppressAvailabilityRefresh = true;
        try {
            clientComboBox.setValue(null);
            vehiculeComboBox.setValue(null);
            dateDebutPicker.setValue(null);
            dateFinPicker.setValue(null);
            lieuPriseEnChargeComboBox.setValue(null);
            lieuRetourComboBox.setValue(null);
        } finally {
            suppressAvailabilityRefresh = false;
        }
        formErrorLabel.setVisible(false);
        formErrorLabel.setManaged(false);
        formErrorLabel.setText("");
        refreshVehicleAvailability();
    }

    // ===== CHARGER CLIENTS + VÉHICULES + PARKINGS =====
    private void loadClientsVehiculesParkings() {
        vehicleOptionsLoaded = false;
        refreshVehicleAvailability();
        clientComboBox.setConverter(new javafx.util.StringConverter<Client>() {
            @Override
            public String toString(Client c) {
                return c != null ? c.getPrenom() + " " + c.getNom() + " (" + c.getEmail() + ")" : "";
            }
            @Override
            public Client fromString(String string) {
                return null;
            }
        });

        vehiculeComboBox.setConverter(new javafx.util.StringConverter<Vehicule>() {
            @Override
            public String toString(Vehicule v) {
                return v != null ? v.getMarque() + " " + v.getModele() + " - " + v.getImmatriculation() : "";
            }
            @Override
            public Vehicule fromString(String string) {
                return null;
            }
        });

        clientComboBox.setPromptText("Chargement des clients…");
        vehiculeComboBox.setPromptText("Chargement des véhicules…");
        lieuPriseEnChargeComboBox.setPromptText("Chargement des parkings…");
        lieuRetourComboBox.setPromptText("Chargement des parkings…");

        AsyncDataLoader.load(() -> new ReservationFormOptions(
                clientDAO.getAll(), vehiculeDAO.getVehiculesActifs(), parkingDAO.getActiveParkings(),
                parkingDAO.getAvailableSpacesForAll()), options -> {
            clientComboBox.getItems().setAll(options.clients);
            vehiculeComboBox.getItems().setAll(options.vehicules);
            placesDisponiblesParParking = options.placesDisponibles;
            lieuPriseEnChargeComboBox.getItems().setAll(options.parkings);
            lieuRetourComboBox.getItems().setAll(options.parkings.stream()
                    .filter(parking -> placesDisponiblesParParking.getOrDefault(parking.getIdParking(), 0) > 0)
                    .toList());
            vehicleOptionsLoaded = true;
            configureVehicleCells();
            clientComboBox.setPromptText("Sélectionner un client...");
            vehiculeComboBox.setPromptText("Sélectionner un véhicule...");
            lieuPriseEnChargeComboBox.setPromptText("Sélectionner un parking...");
            lieuRetourComboBox.setPromptText("Sélectionner un parking...");
            System.out.println("📋 " + options.clients.size() + " clients chargés");
            System.out.println("🚗 " + options.vehicules.size() + " véhicules actifs chargés");
            System.out.println("🅿️ " + options.parkings.size() + " parkings actifs chargés");
            refreshVehicleAvailability();
        }, exception -> {
            vehicleOptionsLoaded = false;
            clientComboBox.setPromptText("Erreur de chargement. Réessayez.");
            vehiculeComboBox.setPromptText("Erreur de chargement. Réessayez.");
            lieuPriseEnChargeComboBox.setPromptText("Erreur de chargement. Réessayez.");
            lieuRetourComboBox.setPromptText("Erreur de chargement. Réessayez.");
            updateAvailabilityMessage();
        });
    }

    public void refreshReservationOptions() {
        loadClientsVehiculesParkings();
    }

    public void addAndSelectClient(Client client) {
        if (client == null) {
            return;
        }
        clientComboBox.getItems().removeIf(existing -> existing.getIdClient() == client.getIdClient());
        clientComboBox.getItems().add(client);
        clientComboBox.setValue(client);
    }

    private static final class ReservationFormOptions {
        private final List<Client> clients;
        private final List<Vehicule> vehicules;
        private final List<Parking> parkings;
        private final Map<Integer, Integer> placesDisponibles;

        private ReservationFormOptions(List<Client> clients, List<Vehicule> vehicules, List<Parking> parkings,
                                       Map<Integer, Integer> placesDisponibles) {
            this.clients = clients;
            this.vehicules = vehicules;
            this.parkings = parkings;
            this.placesDisponibles = placesDisponibles;
        }
    }

    public void showFormError(String message) {
        formErrorLabel.setText(message);
        formErrorLabel.setManaged(true);
        formErrorLabel.setVisible(true);
    }

    public void clearFormError() {
        formErrorLabel.setText("");
        formErrorLabel.setManaged(false);
        formErrorLabel.setVisible(false);
    }

    // ===== TABLEAU =====
    private void createTable() {
        reservationTable = new TableView<>();
        reservationTable.setPlaceholder(new Label("Aucune réservation à afficher."));
        reservationTable.setPrefHeight(300);
        reservationTable.getStyleClass().add("table-view");

        colId = new TableColumn<>("ID");
        colId.setCellValueFactory(data -> new SimpleStringProperty(String.valueOf(data.getValue().getIdReservation())));
        colId.setPrefWidth(50);

        colClient = new TableColumn<>("Client");
        colClient.setCellValueFactory(data -> new SimpleStringProperty(
                displayValue(data.getValue().getNomClientAffichage(), "Client #" + data.getValue().getIdClient())));
        colClient.setPrefWidth(150);

        colVehicule = new TableColumn<>("Véhicule");
        colVehicule.setCellValueFactory(data -> new SimpleStringProperty(
                displayValue(data.getValue().getVehiculeAffichage(), "Véhicule #" + data.getValue().getIdVehicule())));
        colVehicule.setPrefWidth(150);

        colImmatriculation = new TableColumn<>("Immatriculation");
        colImmatriculation.setCellValueFactory(data -> new SimpleStringProperty(
                displayValue(data.getValue().getImmatriculationAffichage(), "N/A")));
        colImmatriculation.setPrefWidth(120);

        colDateDebut = new TableColumn<>("Date début");
        colDateDebut.setCellValueFactory(data -> {
            if (data.getValue().getDateDebut() != null) {
                return new SimpleStringProperty(data.getValue().getDateDebut().format(dateFormatter));
            }
            return new SimpleStringProperty("");
        });
        colDateDebut.setPrefWidth(140);

        colDateFin = new TableColumn<>("Date fin");
        colDateFin.setCellValueFactory(data -> {
            if (data.getValue().getDateFin() != null) {
                return new SimpleStringProperty(data.getValue().getDateFin().format(dateFormatter));
            }
            return new SimpleStringProperty("");
        });
        colDateFin.setPrefWidth(140);

        colStatut = new TableColumn<>("Statut");
        colStatut.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getStatut()));
        colStatut.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(String statut, boolean empty) {
                super.updateItem(statut, empty);
                setText(null);
                setGraphic(empty ? null : UiIcons.reservationStatus(statut));
            }
        });
        colStatut.setPrefWidth(140);

        colLieux = new TableColumn<>("Lieux");
        colLieux.setCellValueFactory(data -> new SimpleStringProperty(
                data.getValue().getLieuPriseEnCharge() + " → " + data.getValue().getLieuRetour()
        ));
        colLieux.setPrefWidth(220);

        colActions = new TableColumn<>("Actions");
        colActions.setPrefWidth(220);
        colActions.setCellFactory(param -> new TableCell<Reservation, Void>() {
            private final Button acceptBtn = new Button();
            private final Button refuseBtn = new Button();
            private final Button cancelBtn = new Button();
            private final Button deleteBtn = new Button();
            private final HBox actionBox = new HBox(5, acceptBtn, refuseBtn, cancelBtn, deleteBtn);

            {
                acceptBtn.setStyle("-fx-background-color: #2ecc71; -fx-text-fill: white; -fx-cursor: hand; -fx-padding: 4 8; -fx-background-radius: 3; -fx-font-size: 11;");
                refuseBtn.setStyle("-fx-background-color: #e74c3c; -fx-text-fill: white; -fx-cursor: hand; -fx-padding: 4 8; -fx-background-radius: 3; -fx-font-size: 11;");
                cancelBtn.setStyle("-fx-background-color: #f39c12; -fx-text-fill: white; -fx-cursor: hand; -fx-padding: 4 8; -fx-background-radius: 3; -fx-font-size: 11;");
                deleteBtn.setStyle("-fx-background-color: #95a5a6; -fx-text-fill: white; -fx-cursor: hand; -fx-padding: 4 8; -fx-background-radius: 3; -fx-font-size: 11;");
                UiIcons.apply(acceptBtn, FontAwesomeSolid.CHECK, "#ffffff", 12);
                UiIcons.apply(refuseBtn, FontAwesomeSolid.TIMES, "#ffffff", 12);
                UiIcons.apply(cancelBtn, FontAwesomeSolid.BAN, "#ffffff", 12);
                UiIcons.apply(deleteBtn, FontAwesomeSolid.TRASH_ALT, "#ffffff", 12);
                acceptBtn.setAccessibleText("Accepter la réservation");
                acceptBtn.setTooltip(new Tooltip("Accepter la réservation"));
                refuseBtn.setAccessibleText("Refuser la réservation");
                refuseBtn.setTooltip(new Tooltip("Refuser la réservation"));
                cancelBtn.setAccessibleText("Annuler la réservation");
                cancelBtn.setTooltip(new Tooltip("Annuler la réservation"));
                deleteBtn.setAccessibleText("Supprimer la réservation");
                deleteBtn.setTooltip(new Tooltip("Supprimer la réservation"));
                actionBox.setAlignment(Pos.CENTER);
            }

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setGraphic(null);
                } else {
                    Reservation reservation = getTableView().getItems().get(getIndex());

                    String statut = reservation.getStatut();
                    acceptBtn.setVisible(Reservation.STATUT_EN_ATTENTE.equals(statut));
                    refuseBtn.setVisible(Reservation.STATUT_EN_ATTENTE.equals(statut));
                    cancelBtn.setVisible(Reservation.STATUT_EN_ATTENTE.equals(statut)
                            || Reservation.STATUT_VALIDE.equals(statut));
                    deleteBtn.setVisible(true);

                    acceptBtn.setOnAction(e -> {
                        if (callback != null) callback.onAccept(reservation);
                    });
                    refuseBtn.setOnAction(e -> {
                        if (callback != null) callback.onRefuse(reservation);
                    });
                    cancelBtn.setOnAction(e -> {
                        if (callback != null) callback.onCancel(reservation);
                    });
                    deleteBtn.setOnAction(e -> {
                        if (callback != null) callback.onDelete(reservation);
                    });

                    setGraphic(actionBox);
                }
            }
        });

        reservationTable.getColumns().addAll(
                colId, colClient, colVehicule, colImmatriculation,
                colDateDebut, colDateFin, colStatut, colLieux, colActions
        );
        TableViewSupport.configureResponsive(reservationTable);
    }

    private String displayValue(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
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

        Label enAttenteLabel = new Label("En attente: 0");
        UiIcons.apply(enAttenteLabel, FontAwesomeSolid.CLOCK, "#d97706", 13);
        enAttenteLabel.setStyle("-fx-text-fill: #f39c12;");
        enAttenteLabel.setId("enAttenteLabel");

        Label accepteeLabel = new Label("Validées: 0");
        UiIcons.apply(accepteeLabel, FontAwesomeSolid.CHECK_CIRCLE, "#16a34a", 13);
        accepteeLabel.setStyle("-fx-text-fill: #2ecc71;");
        accepteeLabel.setId("accepteeLabel");

        Label refuseeLabel = new Label("Refusées: 0");
        UiIcons.apply(refuseeLabel, FontAwesomeSolid.TIMES_CIRCLE, "#dc2626", 13);
        refuseeLabel.setStyle("-fx-text-fill: #e74c3c;");
        refuseeLabel.setId("refuseeLabel");

        Label annuleeLabel = new Label("Annulées: 0");
        UiIcons.apply(annuleeLabel, FontAwesomeSolid.BAN, "#64748b", 13);
        annuleeLabel.setStyle("-fx-text-fill: #95a5a6;");
        annuleeLabel.setId("annuleeLabel");

        statsBar.getChildren().addAll(
                statsLabel, totalLabel, enAttenteLabel, accepteeLabel, refuseeLabel, annuleeLabel
        );
        return statsBar;
    }

    public void setCallback(ReservationCallback callback) {
        this.callback = callback;
    }

    public void refreshTable(List<Reservation> reservations) {
        reservationTable.getItems().setAll(reservations == null ? List.of() : reservations);
    }

    public void updateStats(int total, int enAttente, int acceptees, int refusees, int annulees) {
        for (javafx.scene.Node node : statsBar.getChildren()) {
            if (node instanceof Label) {
                Label label = (Label) node;
                String id = label.getId();
                if (id != null) {
                    switch (id) {
                        case "totalLabel" -> label.setText("Total: " + total);
                        case "enAttenteLabel" -> label.setText("En attente: " + enAttente);
                        case "accepteeLabel" -> label.setText("Validées: " + acceptees);
                        case "refuseeLabel" -> label.setText("Refusées: " + refusees);
                        case "annuleeLabel" -> label.setText("Annulées: " + annulees);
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
    public TableView<Reservation> getReservationTable() { return reservationTable; }
    public Reservation getSelectedReservation() { return reservationTable.getSelectionModel().getSelectedItem(); }
    public ComboBox<Client> getClientComboBox() { return clientComboBox; }
    public Button getNouveauClientBtn() { return nouveauClientBtn; }
    public ComboBox<Vehicule> getVehiculeComboBox() { return vehiculeComboBox; }
    public DatePicker getDateDebutPicker() { return dateDebutPicker; }
    public DatePicker getDateFinPicker() { return dateFinPicker; }
    public ComboBox<Parking> getLieuPriseEnChargeComboBox() { return lieuPriseEnChargeComboBox; }
    public ComboBox<Parking> getLieuRetourComboBox() { return lieuRetourComboBox; }
    public Button getSubmitReservationButton() { return submitReservationButton; }
    public Button getCancelReservationButton() { return cancelReservationButton; }
    public VBox getNewClientFormContainer() { return newClientFormContainer; }
    public TextField getNewNomField() { return newNomField; }
    public TextField getNewPrenomField() { return newPrenomField; }
    public TextField getNewEmailField() { return newEmailField; }
    public TextField getNewTelephoneField() { return newTelephoneField; }
    public TextField getNewAdresseField() { return newAdresseField; }
    public Button getSaveNewClientButton() { return saveNewClientButton; }
    public Button getCancelNewClientButton() { return cancelNewClientButton; }
}
