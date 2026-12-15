package view;

import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import model.Parking;
import model.Reservation;
import model.Vehicule;
import utils.FormatUtil;
import utils.FormModalDialog;
import utils.UiIcons;
import org.kordamp.ikonli.fontawesome5.FontAwesomeSolid;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

public class ClientReservationView {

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
    private TableColumn<Reservation, String> colVehicule;
    private TableColumn<Reservation, String> colDateDebut;
    private TableColumn<Reservation, String> colDateFin;
    private TableColumn<Reservation, String> colDateDemande;
    private TableColumn<Reservation, String> colStatut;
    private TableColumn<Reservation, String> colLieux;
    private TableColumn<Reservation, Void> colActions;

    // ===== COMPOSANTS POUR NOUVELLE RÉSERVATION =====
    private VBox reservationFormContainer;
    private ComboBox<Vehicule> vehiculeComboBox;
    private DatePicker dateDebutPicker;
    private DatePicker dateFinPicker;
    private Label availabilityMessageLabel;
    private Button applySuggestedDatesButton;
    private Map<Integer, Boolean> vehicleAvailability = Map.of();
    private boolean checkingVehicleAvailability;

    // ===== CHANGEMENT : ComboBox<Parking> au lieu de TextField =====
    private ComboBox<Parking> lieuPriseEnChargeComboBox;
    private ComboBox<Parking> lieuRetourComboBox;

    private Button submitReservationButton;
    private Button cancelReservationButton;
    private Label formErrorLabel;
    private Label estimatedAmountLabel;
    private Dialog<Void> reservationDialog;

    // ===== FORMATTEUR =====
    private DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    // ===== INTERFACE DE CALLBACK =====
    public interface ReservationCallback {
        void onSearch(String keyword);
        void onFilter(String statut);
        void onRefresh();
        void onAnnuler(Reservation reservation);
        void onCreerReservation(int idVehicule, LocalDateTime dateDebut, LocalDateTime dateFin,
                                String lieuPriseEnCharge, String lieuRetour);
    }

    private ReservationCallback callback;
    private Map<Integer, Integer> placesDisponiblesParParking = Map.of();

    public ClientReservationView() {
        initUI();
    }

    private void initUI() {
        root = new VBox();
        root.setSpacing(15);
        root.setPadding(new Insets(10));

        Label titleLabel = new Label("Mes Réservations");
        UiIcons.apply(titleLabel, FontAwesomeSolid.CALENDAR_ALT, "#2878a5", 18);
        titleLabel.setStyle("-fx-font-size: 18; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        FlowPane searchBar = createSearchBar();
        createReservationForm();
        createTable();
        statsBar = createStatsBar();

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
        searchField.setPromptText("Véhicule, lieu...");
        searchField.setPrefWidth(200);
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
        statutFilterComboBox.setPrefWidth(120);
        statutFilterComboBox.getStyleClass().add("input-field");

        Button nouvelleReservationBtn = new Button("Nouvelle réservation");
        UiIcons.apply(nouvelleReservationBtn, FontAwesomeSolid.CALENDAR_PLUS, "#ffffff", 14);
        nouvelleReservationBtn.setStyle("-fx-background-color: #2980b9; -fx-text-fill: white; -fx-pref-height: 32; -fx-padding: 0 15; -fx-background-radius: 4; -fx-cursor: hand; -fx-font-weight: bold;");
        nouvelleReservationBtn.setOnAction(e -> showReservationDialog());

        searchBar.getChildren().addAll(
                searchLabel, searchField, searchButton, refreshButton,
                filterLabel, statutFilterComboBox, nouvelleReservationBtn
        );
        return searchBar;
    }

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

        // ===== VÉHICULE =====
        Label vehiculeLabel = new Label("Véhicule *");
        vehiculeLabel.setStyle("-fx-font-weight: 600; -fx-text-fill: #34495e;");
        vehiculeComboBox = new ComboBox<>();
        vehiculeComboBox.setPromptText("Sélectionner un véhicule...");
        vehiculeComboBox.setPrefWidth(250);
        vehiculeComboBox.getStyleClass().add("input-field");
        configureVehicleCells();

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

        row++;
        availabilityMessageLabel = new Label("Choisissez un véhicule et des dates pour vérifier la disponibilité.");
        availabilityMessageLabel.setWrapText(true);
        availabilityMessageLabel.setMaxWidth(Double.MAX_VALUE);
        availabilityMessageLabel.setStyle("-fx-text-fill: #64748b; -fx-font-size: 12; -fx-font-style: italic;");
        applySuggestedDatesButton = new Button("Appliquer");
        applySuggestedDatesButton.setVisible(false);
        applySuggestedDatesButton.setManaged(false);
        applySuggestedDatesButton.setAccessibleText("Appliquer le prochain créneau disponible");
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
        lieuPriseEnChargeComboBox.setDisable(true);
        lieuPriseEnChargeComboBox.setPromptText("Déterminé selon le véhicule");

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
        cancelReservationButton.setOnAction(e -> closeReservationDialog());

        buttonBox.getChildren().addAll(cancelReservationButton, submitReservationButton);

        estimatedAmountLabel = new Label();
        estimatedAmountLabel.setStyle("-fx-text-fill: #2c3e50; -fx-font-size: 13; -fx-font-weight: bold;");
        updateEstimatedAmount();

        vehiculeComboBox.valueProperty().addListener((obs, oldValue, newValue) -> updateEstimatedAmount());
        dateDebutPicker.valueProperty().addListener((obs, oldValue, newValue) -> updateEstimatedAmount());
        dateFinPicker.valueProperty().addListener((obs, oldValue, newValue) -> updateEstimatedAmount());

        reservationFormContainer.getChildren().addAll(
                formTitle, formGrid, estimatedAmountLabel, formErrorLabel, buttonBox
        );
        return reservationFormContainer;
    }

    public void showReservationDialog() {
        clearForm();
        openReservationDialog();
    }

    private void clearForm() {
        vehiculeComboBox.setValue(null);
        dateDebutPicker.setValue(null);
        dateFinPicker.setValue(null);
        lieuPriseEnChargeComboBox.setValue(null);
        lieuRetourComboBox.setValue(null);
        formErrorLabel.setVisible(false);
        formErrorLabel.setManaged(false);
        formErrorLabel.setText("");
        setAvailabilityMessage("Choisissez un véhicule et des dates pour vérifier la disponibilité.", false, false);
        updateEstimatedAmount();
    }

    public boolean showReservationDialogFor(Vehicule vehicule) {
        clearForm();
        if (vehicule == null) {
            return false;
        }

        Vehicule availableVehicule = vehiculeComboBox.getItems().stream()
                .filter(option -> option.getIdVehicule() == vehicule.getIdVehicule())
                .findFirst()
                .orElse(null);
        if (availableVehicule == null) {
            return false;
        }

        vehiculeComboBox.setValue(availableVehicule);
        openReservationDialog();
        return true;
    }

    private void openReservationDialog() {
        if (reservationDialog != null && reservationDialog.isShowing()) {
            return;
        }

        // Le formulaire était masqué lorsqu'il vivait dans la page. Il faut le
        // réactiver avant de l'utiliser comme contenu de la fenêtre modale.
        reservationFormContainer.setVisible(true);
        reservationFormContainer.setManaged(true);
        reservationDialog = FormModalDialog.create(root, reservationFormContainer, 820);
        reservationDialog.setTitle("Nouvelle réservation");
        reservationDialog.setOnShown(event -> dateDebutPicker.requestFocus());
        reservationDialog.setOnHidden(event -> {
            Dialog<Void> closedDialog = reservationDialog;
            if (closedDialog != null) {
                closedDialog.getDialogPane().setContent(null);
            }
            clearForm();
            reservationDialog = null;
        });
        reservationDialog.showAndWait();
    }

    public void closeReservationDialog() {
        if (reservationDialog != null) {
            reservationDialog.close();
        } else {
            clearForm();
        }
    }

    private void updateEstimatedAmount() {
        Vehicule vehicule = vehiculeComboBox.getValue();
        LocalDate dateDebut = dateDebutPicker.getValue();
        LocalDate dateFin = dateFinPicker.getValue();

        if (vehicule == null || dateDebut == null || dateFin == null || !dateFin.isAfter(dateDebut)) {
            estimatedAmountLabel.setText("Estimation provisoire : sélectionnez le véhicule et des dates valides.");
            return;
        }

        long nombreJours = ChronoUnit.DAYS.between(dateDebut, dateFin) + 1;
        double montantEstime = vehicule.getPrixJournalier() * nombreJours;
        estimatedAmountLabel.setText("Estimation provisoire (" + nombreJours + " jour(s)) : "
                + FormatUtil.formatFCFA(montantEstime));
    }

    private void createTable() {
        reservationTable = new TableView<>();
        reservationTable.setPlaceholder(new Label("Aucune réservation à afficher."));
        reservationTable.setPrefHeight(300);
        reservationTable.getStyleClass().add("table-view");

        colId = new TableColumn<>("ID");
        colId.setCellValueFactory(data -> new SimpleStringProperty(String.valueOf(data.getValue().getIdReservation())));
        colId.setPrefWidth(50);

        colVehicule = new TableColumn<>("Véhicule");
        colVehicule.setCellValueFactory(data -> new SimpleStringProperty("Véhicule #" + data.getValue().getIdVehicule()));
        colVehicule.setPrefWidth(120);

        colDateDebut = new TableColumn<>("Date début");
        colDateDebut.setCellValueFactory(data -> {
            if (data.getValue().getDateDebut() != null) {
                return new SimpleStringProperty(data.getValue().getDateDebut().format(dateFormatter));
            }
            return new SimpleStringProperty("");
        });
        colDateDebut.setPrefWidth(150);

        colDateFin = new TableColumn<>("Date fin");
        colDateFin.setCellValueFactory(data -> {
            if (data.getValue().getDateFin() != null) {
                return new SimpleStringProperty(data.getValue().getDateFin().format(dateFormatter));
            }
            return new SimpleStringProperty("");
        });
        colDateFin.setPrefWidth(150);

        colDateDemande = new TableColumn<>("Demandée le");
        colDateDemande.setCellValueFactory(data -> {
            if (data.getValue().getDateDemande() != null) {
                return new SimpleStringProperty(data.getValue().getDateDemande().format(dateFormatter));
            }
            return new SimpleStringProperty("");
        });
        colDateDemande.setPrefWidth(150);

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
        colLieux.setPrefWidth(200);

        // ===== COLONNE ACTIONS =====
        colActions = new TableColumn<>("Actions");
        colActions.setPrefWidth(180);
        colActions.setCellFactory(param -> new TableCell<Reservation, Void>() {
            private final Button annulerBtn = new Button();
            private final HBox actionBox = new HBox();

            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setGraphic(null);
                } else {
                    Reservation reservation = getTableView().getItems().get(getIndex());

                    String statut = reservation.getStatut();

                    boolean datePassee = reservation.getDateDebut() != null &&
                            reservation.getDateDebut().isBefore(LocalDateTime.now());

                    boolean peutAnnuler = (Reservation.STATUT_EN_ATTENTE.equals(statut)
                            || Reservation.STATUT_VALIDE.equals(statut))
                            && !datePassee;

                    if (peutAnnuler) {
                        annulerBtn.setText("Annuler");
                        UiIcons.apply(annulerBtn, FontAwesomeSolid.BAN, "#ffffff", 13);
                        annulerBtn.setStyle("-fx-background-color: #e74c3c; -fx-text-fill: white; -fx-cursor: hand; -fx-padding: 6 15; -fx-background-radius: 4; -fx-font-size: 12; -fx-font-weight: bold;");
                        annulerBtn.setDisable(false);

                        annulerBtn.setOnAction(e -> {
                            if (callback != null) {
                                callback.onAnnuler(reservation);
                            }
                        });
                    } else {
                        if ("REFUSEE".equals(statut)) {
                            annulerBtn.setText("Refusée");
                            UiIcons.apply(annulerBtn, FontAwesomeSolid.TIMES_CIRCLE, "#7f8c8d", 13);
                            annulerBtn.setStyle("-fx-background-color: #bdc3c7; -fx-text-fill: #7f8c8d; -fx-padding: 6 15; -fx-background-radius: 4; -fx-font-size: 12;");
                        } else if ("ANNULEE".equals(statut)) {
                            annulerBtn.setText("Annulée");
                            UiIcons.apply(annulerBtn, FontAwesomeSolid.BAN, "#7f8c8d", 13);
                            annulerBtn.setStyle("-fx-background-color: #bdc3c7; -fx-text-fill: #7f8c8d; -fx-padding: 6 15; -fx-background-radius: 4; -fx-font-size: 12;");
                        } else {
                            annulerBtn.setText("Trop tard");
                            UiIcons.apply(annulerBtn, FontAwesomeSolid.LOCK, "#7f8c8d", 13);
                            annulerBtn.setStyle("-fx-background-color: #bdc3c7; -fx-text-fill: #7f8c8d; -fx-padding: 6 15; -fx-background-radius: 4; -fx-font-size: 12;");
                        }
                        annulerBtn.setDisable(true);
                    }

                    actionBox.setAlignment(Pos.CENTER);
                    actionBox.getChildren().setAll(annulerBtn);
                    setGraphic(actionBox);
                }
            }
        });

        reservationTable.getColumns().addAll(
                colId, colVehicule, colDateDebut, colDateFin,
                colDateDemande, colStatut, colLieux, colActions
        );
        TableViewSupport.configureResponsive(reservationTable);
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

        statsBar.getChildren().addAll(statsLabel, totalLabel, enAttenteLabel, accepteeLabel, refuseeLabel, annuleeLabel);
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
                        case "enAttenteLabel" -> label.setText("⏳ En attente: " + enAttente);
                        case "accepteeLabel" -> label.setText("Validées: " + acceptees);
                        case "refuseeLabel" -> label.setText("Refusées: " + refusees);
                        case "annuleeLabel" -> label.setText("Annulées: " + annulees);
                    }
                }
            }
        }
    }

    public void showError(String message) {
        formErrorLabel.setText(message);
        formErrorLabel.setManaged(true);
        formErrorLabel.setVisible(true);
    }

    public void clearError() {
        formErrorLabel.setText("");
        formErrorLabel.setManaged(false);
        formErrorLabel.setVisible(false);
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

    public void setAvailabilityMessage(String message, boolean available, boolean showApplyDates) {
        availabilityMessageLabel.setText(message);
        String color = available ? "#16834a"
                : message != null && (message.startsWith("Indisponible")
                || message.startsWith("La date") || message.startsWith("Véhicule indisponible")
                || message.startsWith("Aucun véhicule disponible"))
                ? "#c0392b" : "#64748b";
        availabilityMessageLabel.setStyle("-fx-text-fill: "
                + color
                + "; -fx-font-size: 12; -fx-font-style: italic;");
        applySuggestedDatesButton.setVisible(showApplyDates);
        applySuggestedDatesButton.setManaged(showApplyDates);
    }

    public void setSubmitDisabled(boolean disabled) {
        submitReservationButton.setDisable(disabled);
    }

    public void loadVehicules(List<Vehicule> vehicules) {
        vehiculeComboBox.getItems().clear();
        vehicleAvailability = Map.of();
        if (vehicules != null) {
            vehiculeComboBox.getItems().addAll(vehicules);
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
        }
        configureVehicleCells();
    }

    /** Affiche l'état de chaque véhicule selon la période actuellement choisie. */
    public void updateVehicleAvailability(Map<Integer, Boolean> availability, boolean checking) {
        vehicleAvailability = availability == null ? Map.of() : Map.copyOf(availability);
        checkingVehicleAvailability = checking;
        configureVehicleCells();
    }

    private void configureVehicleCells() {
        if (vehiculeComboBox == null) return;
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
                    setStyle("");
                    return;
                }

                String label = vehicule.getMarque() + " " + vehicule.getModele()
                        + " - " + vehicule.getImmatriculation();
                Boolean available = vehicleAvailability.get(vehicule.getIdVehicule());
                String color = "#34495e";
                if (checkingVehicleAvailability) {
                    label = "Vérification… · " + label;
                    color = "#64748b";
                } else if (available != null) {
                    label = (available ? "Disponible · " : "Indisponible · ") + label;
                    color = available ? "#16834a" : "#c0392b";
                }
                setText(label);
                // Le style local prévaut sur les couleurs génériques des ComboBox.
                setTextFill(Color.web(color));
                setStyle("-fx-text-fill: " + color + ";");
            }
        };
    }

    // ===== NOUVELLE MÉTHODE : CHARGER LES PARKINGS =====
    public void loadParkings(List<Parking> parkings) {
        if (parkings != null) {
            lieuPriseEnChargeComboBox.getItems().clear();
            lieuPriseEnChargeComboBox.getItems().addAll(parkings);

            lieuRetourComboBox.getItems().clear();
            lieuRetourComboBox.getItems().addAll(parkings);
        }
    }

    public void loadParkings(List<Parking> parkings, Map<Integer, Integer> placesDisponibles,
                             Integer parkingActuelVehicule) {
        if (parkings == null) return;
        placesDisponiblesParParking = placesDisponibles == null ? Map.of() : Map.copyOf(placesDisponibles);
        lieuPriseEnChargeComboBox.getItems().setAll(parkings);
        lieuPriseEnChargeComboBox.setValue(parkingActuelVehicule == null ? null : parkings.stream()
                .filter(p -> p.getIdParking() == parkingActuelVehicule).findFirst().orElse(null));
        List<Parking> lieuxRetourPossibles = parkings.stream()
                .filter(p -> placesDisponiblesParParking.getOrDefault(p.getIdParking(), 0) > 0)
                .toList();
        lieuRetourComboBox.getItems().setAll(lieuxRetourPossibles);
        lieuRetourComboBox.setValue(null);
    }

    // ===== GETTERS =====
    public VBox getRoot() { return root; }
    public TextField getSearchField() { return searchField; }
    public Button getSearchButton() { return searchButton; }
    public Button getRefreshButton() { return refreshButton; }
    public ComboBox<String> getStatutFilterComboBox() { return statutFilterComboBox; }
    public TableView<Reservation> getReservationTable() { return reservationTable; }
    public ComboBox<Vehicule> getVehiculeComboBox() { return vehiculeComboBox; }
    public DatePicker getDateDebutPicker() { return dateDebutPicker; }
    public DatePicker getDateFinPicker() { return dateFinPicker; }
    public Button getApplySuggestedDatesButton() { return applySuggestedDatesButton; }
    public ComboBox<Parking> getLieuPriseEnChargeComboBox() { return lieuPriseEnChargeComboBox; }
    public ComboBox<Parking> getLieuRetourComboBox() { return lieuRetourComboBox; }
    public Button getSubmitReservationButton() { return submitReservationButton; }
    public Button getCancelReservationButton() { return cancelReservationButton; }
}
