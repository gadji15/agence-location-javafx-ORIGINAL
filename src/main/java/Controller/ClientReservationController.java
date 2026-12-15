package Controller;

import dao.ParkingDAO;
import dao.ReservationDAO;
import dao.VehiculeDAO;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import model.Parking;
import model.Reservation;
import model.Vehicule;
import utils.AsyncDataLoader;
import utils.EmailSender;
import utils.NotificationManager;
import utils.SessionManager;
import view.ClientReservationView;

import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.Map;
import java.util.ArrayList;
import java.util.HashMap;

public class ClientReservationController {

    private ClientReservationView view;
    private ReservationDAO reservationDAO;
    private VehiculeDAO vehiculeDAO;
    private ParkingDAO parkingDAO;  // ← AJOUTÉ
    private int clientId;
    private long availabilityRequestVersion;
    private LocalDateTime suggestedStart;
    private LocalDateTime suggestedEnd;
    private List<Parking> parkingsActifs = List.of();
    private Map<Integer, Integer> placesDisponibles = Map.of();

    public ClientReservationController(ClientReservationView view) {
        this.view = view;
        this.reservationDAO = new ReservationDAO();
        this.vehiculeDAO = new VehiculeDAO();
        this.parkingDAO = new ParkingDAO();  // ← AJOUTÉ
        this.clientId = SessionManager.getInstance().getCurrentClientId();

        System.out.println("✅ ClientReservationController créé pour client ID: " + clientId);

        initEventHandlers();
        loadInitialReservations();
        loadInitialVehicules();
        loadInitialParkings();
    }

    private void initEventHandlers() {
        view.getSearchButton().setOnAction(e -> searchReservations());
        view.getSearchField().setOnAction(e -> searchReservations());
        view.getRefreshButton().setOnAction(e -> loadReservations());
        view.getStatutFilterComboBox().setOnAction(e -> filterByStatut());
        view.getSubmitReservationButton().setOnAction(e -> creerReservation());
        view.getVehiculeComboBox().valueProperty().addListener((obs, oldValue, newValue) -> {
            actualiserLieuxPourVehicule();
            refreshVehicleAvailability();
        });
        view.getDateDebutPicker().valueProperty().addListener((obs, oldValue, newValue) -> refreshVehicleAvailability());
        view.getDateFinPicker().valueProperty().addListener((obs, oldValue, newValue) -> refreshVehicleAvailability());
        view.getApplySuggestedDatesButton().setOnAction(e -> applySuggestedDates());

        view.setCallback(new ClientReservationView.ReservationCallback() {
            @Override
            public void onSearch(String keyword) {
                searchReservations();
            }

            @Override
            public void onFilter(String statut) {
                filterByStatut();
            }

            @Override
            public void onRefresh() {
                loadReservations();
            }

            @Override
            public void onAnnuler(Reservation reservation) {
                annulerReservation(reservation);
            }

            @Override
            public void onCreerReservation(int idVehicule, LocalDateTime dateDebut, LocalDateTime dateFin,
                                           String lieuPriseEnCharge, String lieuRetour) {
                // Non utilisé
            }
        });
    }

    private void loadReservations() {
        AsyncDataLoader.loadTable(view.getReservationTable(), () -> reservationDAO.getByClient(clientId), reservations -> {
            view.refreshTable(reservations);
            updateStats(reservations);
            System.out.println("📋 " + reservations.size() + " réservations chargées pour le client " + clientId);
        }, "Aucune réservation à afficher.");
    }

    private void loadInitialReservations() {
        loadReservations();
    }

    private void searchReservations() {
        String keyword = view.getSearchField().getText().trim();
        if (keyword.isEmpty()) {
            loadReservations();
        } else {
            AsyncDataLoader.loadTable(view.getReservationTable(), () -> {
                List<Reservation> reservations = reservationDAO.search(keyword);
                reservations.removeIf(reservation -> reservation.getIdClient() != clientId);
                return reservations;
            }, reservations -> {
                view.refreshTable(reservations);
                updateStats(reservations);
            }, "Aucune réservation trouvée.");
        }
    }

    private void filterByStatut() {
        String statut = view.getStatutFilterComboBox().getValue();
        AsyncDataLoader.loadTable(view.getReservationTable(), () -> {
            if (statut == null || "Tous".equals(statut)) return reservationDAO.getByClient(clientId);
            List<Reservation> reservations = reservationDAO.getByStatut(statut);
            reservations.removeIf(reservation -> reservation.getIdClient() != clientId);
            return reservations;
        }, reservations -> {
            view.refreshTable(reservations);
            updateStats(reservations);
        }, "Aucune réservation à afficher.");
    }

    private void loadVehicules() {
        List<Vehicule> vehicules = vehiculeDAO.getVehiculesActifs();
        view.loadVehicules(vehicules);
        System.out.println("🚗 " + vehicules.size() + " véhicules disponibles chargés");
    }

    private void loadInitialVehicules() {
        view.getVehiculeComboBox().setPromptText("Chargement des véhicules…");
        AsyncDataLoader.load(vehiculeDAO::getVehiculesActifs, vehicules -> {
            view.loadVehicules(vehicules);
            view.getVehiculeComboBox().setPromptText("Sélectionner un véhicule...");
            System.out.println("🚗 " + vehicules.size() + " véhicules réservables chargés");
            refreshVehicleAvailability();
        }, exception -> view.getVehiculeComboBox().setPromptText("Erreur de chargement. Réessayez."));
    }

    public void preparerFormulairePour(Vehicule vehicule) {
        loadVehicules();
        if (!view.showReservationDialogFor(vehicule)) {
            NotificationManager.showError("Véhicule indisponible",
                    "Ce véhicule n'est plus disponible. Actualisez la liste et choisissez-en un autre.");
        }
    }

    // ===== NOUVELLE MÉTHODE : CHARGER LES PARKINGS =====
    private void loadParkings() {
        parkingsActifs = parkingDAO.getActiveParkings();
        placesDisponibles = parkingDAO.getAvailableSpacesForAll();
        actualiserLieuxPourVehicule();
    }

    private void loadInitialParkings() {
        view.getLieuPriseEnChargeComboBox().setPromptText("Chargement des parkings…");
        view.getLieuRetourComboBox().setPromptText("Chargement des parkings…");
        AsyncDataLoader.load(() -> new ParkingOptions(parkingDAO.getActiveParkings(),
                parkingDAO.getAvailableSpacesForAll()), options -> {
            parkingsActifs = options.parkings;
            placesDisponibles = options.placesDisponibles;
            actualiserLieuxPourVehicule();
            view.getLieuPriseEnChargeComboBox().setPromptText("Sélectionner un parking...");
            view.getLieuRetourComboBox().setPromptText("Sélectionner un parking...");
            System.out.println("🅿️ " + parkingsActifs.size() + " parkings actifs chargés");
        }, exception -> {
            view.getLieuPriseEnChargeComboBox().setPromptText("Erreur de chargement. Réessayez.");
            view.getLieuRetourComboBox().setPromptText("Erreur de chargement. Réessayez.");
        });
    }

    private void actualiserLieuxPourVehicule() {
        Vehicule vehicule = view.getVehiculeComboBox().getValue();
        view.loadParkings(parkingsActifs, placesDisponibles,
                vehicule == null ? null : vehicule.getIdParking());
    }

    private static final class ParkingOptions {
        private final List<Parking> parkings;
        private final Map<Integer, Integer> placesDisponibles;
        private ParkingOptions(List<Parking> parkings, Map<Integer, Integer> placesDisponibles) {
            this.parkings = parkings;
            this.placesDisponibles = placesDisponibles;
        }
    }

    // ===== CRÉATION AVEC COMBOBOX PARKINGS =====
    private void creerReservation() {
        Vehicule selectedVehicule = view.getVehiculeComboBox().getValue();
        LocalDateTime dateDebut = view.getDateDebutPicker().getValue() != null
                ? view.getDateDebutPicker().getValue().atTime(LocalTime.of(10, 0))
                : null;
        LocalDateTime dateFin = view.getDateFinPicker().getValue() != null
                ? view.getDateFinPicker().getValue().atTime(LocalTime.of(10, 0))
                : null;

        // ===== RÉCUPÉRATION DES PARKINGS =====
        Parking parkingPrise = view.getLieuPriseEnChargeComboBox().getValue();
        Parking parkingRetour = view.getLieuRetourComboBox().getValue();

        if (selectedVehicule == null) {
            view.showFormError("Veuillez sélectionner un véhicule !");
            return;
        }

        if (dateDebut == null || dateFin == null) {
            view.showFormError("Veuillez sélectionner les dates !");
            return;
        }

        if (dateFin.isBefore(dateDebut) || dateFin.isEqual(dateDebut)) {
            view.showFormError("La date de fin doit être postérieure à la date de début !");
            return;
        }

        // ===== VÉRIFICATION DES PARKINGS =====
        if (parkingPrise == null) {
            view.showFormError("Veuillez sélectionner un lieu de prise en charge !");
            return;
        }

        if (parkingRetour == null) {
            view.showFormError("Veuillez sélectionner un lieu de retour !");
            return;
        }

        view.clearFormError();

        // ===== UTILISATION DES NOMS DES PARKINGS =====
        String lieuPriseEnCharge = parkingPrise.getNom();
        String lieuRetour = parkingRetour.getNom();

        Reservation reservation = new Reservation(
                clientId,
                selectedVehicule.getIdVehicule(),
                dateDebut,
                dateFin,
                "EN_ATTENTE",
                lieuPriseEnCharge,
                lieuRetour
        );

        ReservationDAO.ValidationResult creation = reservationDAO.creerEnAttenteSiDisponible(reservation);
        if (creation == ReservationDAO.ValidationResult.VALIDEE) {
            NotificationManager.notifyReservationCreated(reservation.getIdReservation());

            String clientName = SessionManager.getInstance().getCurrentUserFullName();
            String clientEmail = SessionManager.getInstance().getCurrentUserEmail();
            if (clientEmail != null && !clientEmail.isEmpty()) {
                EmailSender.sendReservationConfirmation(clientEmail, clientName, reservation.getIdReservation());
            }

            view.closeReservationDialog();
            loadReservations();
            loadVehicules();
        } else if (creation == ReservationDAO.ValidationResult.VEHICULE_INDISPONIBLE) {
            view.showFormError("Ce véhicule vient d'être réservé sur cette période. Choisissez un autre créneau.");
            refreshVehicleAvailability();
        } else if (creation == ReservationDAO.ValidationResult.VEHICULE_NON_RESERVABLE) {
            view.showFormError("Ce véhicule est en maintenance ou à nettoyer; il ne peut pas être réservé.");
        } else if (creation == ReservationDAO.ValidationResult.VEHICULE_INACTIF) {
            view.showFormError("Ce véhicule n'est plus actif. Actualisez la liste et réessayez.");
            loadVehicules();
        } else if (creation == ReservationDAO.ValidationResult.LIEU_PRISE_EN_CHARGE_INCOHERENT) {
            view.showFormError("Le véhicule n’est pas affecté à ce parking. Choisissez un autre véhicule ou contactez l’agence pour organiser son transfert.");
        } else {
            view.showFormError("Erreur lors de la création de la réservation. Vérifiez les données puis réessayez.");
        }
    }

    private void refreshVehicleAvailability() {
        long requestVersion = ++availabilityRequestVersion;
        suggestedStart = null;
        suggestedEnd = null;

        Vehicule vehicule = view.getVehiculeComboBox().getValue();
        LocalDate debut = view.getDateDebutPicker().getValue();
        LocalDate fin = view.getDateFinPicker().getValue();
        if (debut == null || fin == null) {
            view.updateVehicleAvailability(Map.of(), false);
            view.setAvailabilityMessage("Choisissez des dates pour vérifier la disponibilité des véhicules.", false, false);
            view.setSubmitDisabled(true);
            return;
        }
        if (!fin.isAfter(debut)) {
            view.updateVehicleAvailability(Map.of(), false);
            view.setAvailabilityMessage("La date de fin doit être postérieure à la date de début.", false, false);
            view.setSubmitDisabled(true);
            return;
        }

        List<Vehicule> vehicules = List.copyOf(view.getVehiculeComboBox().getItems());
        if (vehicules.isEmpty()) {
            view.updateVehicleAvailability(Map.of(), false);
            view.setAvailabilityMessage("Aucun véhicule actif à vérifier.", false, false);
            view.setSubmitDisabled(true);
            return;
        }

        LocalDateTime start = debut.atTime(10, 0);
        LocalDateTime end = fin.atTime(10, 0);
        List<Integer> vehicleIds = vehicules.stream().map(Vehicule::getIdVehicule).toList();
        view.updateVehicleAvailability(Map.of(), true);
        view.setAvailabilityMessage("Vérification des disponibilités pour ces dates…", false, false);
        view.setSubmitDisabled(true);

        AsyncDataLoader.load(
                () -> reservationDAO.getReservationsBloquantes(vehicleIds, start),
                reservations -> {
                    if (requestVersion != availabilityRequestVersion
                            || !isCurrentAvailabilityRequest(start, end)) {
                        return;
                    }

                    Map<Integer, List<Reservation>> reservationsByVehicle = new HashMap<>();
                    for (Reservation reservation : reservations) {
                        reservationsByVehicle.computeIfAbsent(reservation.getIdVehicule(), key -> new ArrayList<>())
                                .add(reservation);
                    }
                    Map<Integer, Boolean> availability = new HashMap<>();
                    for (Vehicule option : vehicules) {
                        boolean hasConflict = reservationsByVehicle
                                .getOrDefault(option.getIdVehicule(), List.of()).stream()
                                .anyMatch(r -> !r.getDateDebut().isAfter(end) && !r.getDateFin().isBefore(start));
                        availability.put(option.getIdVehicule(), !hasConflict);
                    }
                    view.updateVehicleAvailability(availability, false);

                    if (vehicule == null) {
                        long availableCount = availability.values().stream().filter(Boolean::booleanValue).count();
                        if (availableCount == 0) {
                            view.setAvailabilityMessage("Aucun véhicule disponible pour cette période (0/"
                                    + availability.size() + ").", false, false);
                        } else {
                            view.setAvailabilityMessage("Disponibles : " + availableCount + "/"
                                    + availability.size() + " véhicules pour cette période.", true, false);
                        }
                        view.setSubmitDisabled(true);
                        return;
                    }

                    List<Reservation> periods = reservationsByVehicle
                            .getOrDefault(vehicule.getIdVehicule(), List.of());
                    List<Reservation> conflicts = periods.stream()
                            .filter(r -> !r.getDateDebut().isAfter(end) && !r.getDateFin().isBefore(start))
                            .toList();
                    if (conflicts.isEmpty()) {
                        view.setAvailabilityMessage("Véhicule disponible pour la période choisie.", true, false);
                        view.setSubmitDisabled(false);
                    } else {
                        LocalDateTime[] next = findNextCompatiblePeriod(start, end, periods);
                        if (next != null) {
                            suggestedStart = next[0];
                            suggestedEnd = next[1];
                            view.setAvailabilityMessage("Indisponible pour ces dates · prochain créneau compatible : "
                                    + formatDate(next[0]) + "–" + formatDate(next[1]), false, true);
                        } else {
                            view.setAvailabilityMessage("Véhicule indisponible pour cette période.", false, false);
                        }
                        view.setSubmitDisabled(true);
                    }
                },
                exception -> {
                    if (requestVersion != availabilityRequestVersion || !isCurrentAvailabilityRequest(start, end)) return;
                    view.updateVehicleAvailability(Map.of(), false);
                    view.setAvailabilityMessage("Vérification impossible. Réessayez avant de confirmer.", false, false);
                    view.setSubmitDisabled(true);
                }
        );
    }

    private boolean isCurrentAvailabilityRequest(LocalDateTime start, LocalDateTime end) {
        return view.getDateDebutPicker().getValue() != null
                && view.getDateFinPicker().getValue() != null
                && view.getDateDebutPicker().getValue().atTime(10, 0).equals(start)
                && view.getDateFinPicker().getValue().atTime(10, 0).equals(end);
    }

    private LocalDateTime[] findNextCompatiblePeriod(LocalDateTime requestedStart, LocalDateTime requestedEnd,
                                                       List<Reservation> periods) {
        try {
            long durationDays = ChronoUnit.DAYS.between(requestedStart.toLocalDate(), requestedEnd.toLocalDate()) + 1;
            LocalDateTime candidateStart = requestedStart;
            for (Reservation period : periods) {
                if (period.getDateFin().isBefore(candidateStart)) continue;
                LocalDateTime candidateEnd = candidateStart.plusDays(durationDays - 1);
                if (period.getDateDebut().isAfter(candidateEnd)) break;
                if (!period.getDateDebut().isAfter(candidateEnd) && !period.getDateFin().isBefore(candidateStart)) {
                    candidateStart = period.getDateFin().toLocalDate().plusDays(1).atTime(10, 0);
                }
            }
            LocalDateTime candidateEnd = candidateStart.plusDays(durationDays - 1);
            return new LocalDateTime[]{candidateStart, candidateEnd};
        } catch (java.time.DateTimeException | ArithmeticException exception) {
            return null;
        }
    }

    private String formatDate(LocalDateTime date) {
        return date.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    }

    private void applySuggestedDates() {
        if (suggestedStart == null || suggestedEnd == null) return;
        view.getDateDebutPicker().setValue(suggestedStart.toLocalDate());
        view.getDateFinPicker().setValue(suggestedEnd.toLocalDate());
        view.clearFormError();
        refreshVehicleAvailability();
    }

    // ===== VÉRIFIER SI LA RÉSERVATION PEUT ÊTRE ANNULÉE =====
    private boolean peutEtreAnnulee(Reservation reservation) {
        if (reservation == null) return false;

        String statut = reservation.getStatut();

        if (!Reservation.STATUT_EN_ATTENTE.equals(statut) && !Reservation.STATUT_VALIDE.equals(statut)) {
            return false;
        }

        if (reservation.getDateDebut() != null &&
                reservation.getDateDebut().isBefore(LocalDateTime.now())) {
            return false;
        }

        return true;
    }

    // ===== ANNULATION DE RÉSERVATION =====
    private void annulerReservation(Reservation reservation) {
        if (reservation == null) return;

        if (!peutEtreAnnulee(reservation)) {
            NotificationManager.showError("Impossible",
                    "Cette réservation ne peut plus être annulée.\n" +
                            "Statut : " + reservation.getStatut());
            return;
        }

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Confirmation d'annulation");
        alert.setHeaderText("Annuler la réservation #" + reservation.getIdReservation() + " ?");
        alert.setContentText("Êtes-vous sûr de vouloir annuler cette réservation ?\n"
                + (Reservation.STATUT_VALIDE.equals(reservation.getStatut())
                ? "Le contrat associé sera marqué comme résilié.\n"
                : "")
                + "Cette action est irréversible.");

        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            if (reservationDAO.annulerAvecResiliationContrat(reservation.getIdReservation())) {
                NotificationManager.notifyReservationCancelled(reservation.getIdReservation());
                loadReservations();
                loadVehicules();
            } else {
                view.showError("Erreur lors de l'annulation de la réservation.");
            }
        }
    }

    private void updateStats(List<Reservation> reservations) {
        int total = reservations.size();
        int enAttente = 0, acceptees = 0, refusees = 0, annulees = 0;

        for (Reservation r : reservations) {
            switch (r.getStatut()) {
                case Reservation.STATUT_EN_ATTENTE -> enAttente++;
                case Reservation.STATUT_VALIDE -> acceptees++;
                case Reservation.STATUT_REFUSEE -> refusees++;
                case Reservation.STATUT_ANNULEE -> annulees++;
            }
        }

        view.updateStats(total, enAttente, acceptees, refusees, annulees);
    }

    public void showSuccess(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Succès");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    public void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Erreur");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    public void handleAnnuler(Reservation reservation) {
        annulerReservation(reservation);
    }
}
