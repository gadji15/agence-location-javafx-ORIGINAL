package Controller;

import dao.*;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import model.*;
import utils.AsyncDataLoader;
import utils.NotificationManager;
import view.ReservationManagementView;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

public class ReservationController {

    private ReservationManagementView view;
    private ReservationDAO reservationDAO;
    private VehiculeDAO vehiculeDAO;
    private ClientDao clientDAO;
    private ContratDAO contratDAO;

    public ReservationController(ReservationManagementView view) {
        this.view = view;
        this.reservationDAO = new ReservationDAO();
        this.vehiculeDAO = new VehiculeDAO();
        this.clientDAO = new ClientDao();
        this.contratDAO = new ContratDAO();

        view.setCallback(new ReservationManagementView.ReservationCallback() {
            @Override
            public void onAccept(Reservation reservation) {
                acceptReservation(reservation);
            }

            @Override
            public void onRefuse(Reservation reservation) {
                refuseReservation(reservation);
            }

            @Override
            public void onCancel(Reservation reservation) {
                cancelReservation(reservation);
            }

            @Override
            public void onDelete(Reservation reservation) {
                deleteReservation(reservation);
            }

            @Override
            public void onCreateReservation(int clientId, int vehiculeId, LocalDateTime dateDebut,
                                            LocalDateTime dateFin, String lieuPriseEnCharge, String lieuRetour) {
                creerReservation(clientId, vehiculeId, dateDebut, dateFin, lieuPriseEnCharge, lieuRetour);
            }

            @Override
            public void onCreateClient(String nom, String prenom, String email, String telephone, String adresse) {
                creerNouveauClient(nom, prenom, email, telephone, adresse);
            }
        });

        initEventHandlers();
        loadReservations();
    }

    private void initEventHandlers() {
        view.getSearchButton().setOnAction(e -> searchReservations());
        view.getSearchField().setOnAction(e -> searchReservations());
        view.getRefreshButton().setOnAction(e -> loadReservations());
        view.getStatutFilterComboBox().setOnAction(e -> filterByStatut());
        view.getSubmitReservationButton().setOnAction(e -> handleCreateReservation());
        view.getSaveNewClientButton().setOnAction(e -> handleCreateNewClient());
        view.getCancelNewClientButton().setOnAction(e -> view.hideNewClientForm());
    }

    private void loadReservations() {
        AsyncDataLoader.loadTable(view.getReservationTable(), reservationDAO::getAll, reservations -> {
            view.refreshTable(reservations);
            updateStats(reservations);
        }, "Aucune réservation à afficher.");
    }

    private void searchReservations() {
        String keyword = view.getSearchField().getText().trim();
        if (keyword.isEmpty()) {
            loadReservations();
        } else {
            AsyncDataLoader.loadTable(view.getReservationTable(), () -> reservationDAO.search(keyword), reservations -> {
                view.refreshTable(reservations);
                updateStats(reservations);
            }, "Aucune réservation trouvée.");
        }
    }

    private void filterByStatut() {
        String statut = view.getStatutFilterComboBox().getValue();
        AsyncDataLoader.loadTable(view.getReservationTable(),
                () -> statut == null || "Tous".equals(statut)
                        ? reservationDAO.getAll()
                        : reservationDAO.getByStatut(statut), reservations -> {
                    view.refreshTable(reservations);
                    updateStats(reservations);
                }, "Aucune réservation à afficher.");
    }

    // ===== CRÉATION D'UN NOUVEAU CLIENT (WALK-IN) =====
    private void handleCreateNewClient() {
        String nom = view.getNewNomField().getText().trim();
        String prenom = view.getNewPrenomField().getText().trim();
        String email = view.getNewEmailField().getText().trim();
        String telephone = view.getNewTelephoneField().getText().trim();
        String adresse = view.getNewAdresseField().getText().trim();

        if (nom.isEmpty() || prenom.isEmpty() || email.isEmpty() || telephone.isEmpty()) {
            view.showNewClientError("Les champs Nom, Prénom, Email et Téléphone sont obligatoires !");
            return;
        }

        if (!email.matches("^[A-Za-z0-9+_.-]+@(.+)$")) {
            view.showNewClientError("Format d'email invalide !");
            return;
        }

        if (!telephone.matches("^[0-9]{9,10}$")) {
            view.showNewClientError("Format de téléphone invalide (9-10 chiffres) !");
            return;
        }

        if (clientDAO.emailExists(email)) {
            view.showNewClientError("Cet email est déjà utilisé !");
            return;
        }

        view.clearNewClientError();

        Client newClient = new Client(nom, prenom, email, telephone, adresse, true);

        if (clientDAO.create(newClient)) {
            // Ajouter directement le client inséré évite de recharger et de
            // réinitialiser les autres choix déjà saisis dans la réservation.
            view.hideNewClientForm();
            view.addAndSelectClient(newClient);
            NotificationManager.showSuccess("Client créé",
                    "Le client " + prenom + " " + nom + " a été créé !");
        } else {
            view.showNewClientError("Erreur lors de la création du client.");
        }
    }

    // ===== CRÉATION DE RÉSERVATION (DIRECTEMENT ACCEPTÉE) =====
    private void handleCreateReservation() {
        Client client = view.getClientComboBox().getValue();
        Vehicule vehicule = view.getVehiculeComboBox().getValue();
        LocalDateTime dateDebut = view.getDateDebutPicker().getValue() != null
                ? view.getDateDebutPicker().getValue().atTime(LocalTime.of(10, 0))
                : null;
        LocalDateTime dateFin = view.getDateFinPicker().getValue() != null
                ? view.getDateFinPicker().getValue().atTime(LocalTime.of(10, 0))
                : null;

        Parking parkingPrise = view.getLieuPriseEnChargeComboBox().getValue();
        Parking parkingRetour = view.getLieuRetourComboBox().getValue();

        if (client == null) {
            view.showFormError("Veuillez sélectionner un client !");
            return;
        }

        if (vehicule == null) {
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

        if (parkingPrise == null) {
            view.showFormError("Veuillez sélectionner un lieu de prise en charge !");
            return;
        }

        if (parkingRetour == null) {
            view.showFormError("Veuillez sélectionner un lieu de retour !");
            return;
        }

        view.clearFormError();

        String lieuPriseEnCharge = parkingPrise.getNom();
        String lieuRetour = parkingRetour.getNom();

        // ===== CRÉATION AVEC STATUT VALIDE DIRECTEMENT =====
        Reservation reservation = new Reservation(
                client.getIdClient(),
                vehicule.getIdVehicule(),
                dateDebut,
                dateFin,
                Reservation.STATUT_VALIDE,
                lieuPriseEnCharge,
                lieuRetour
        );

        ReservationDAO.ValidationResult creation = reservationDAO.creerValideeAvecContrat(reservation);
        switch (creation) {
            case VALIDEE -> {
                view.hideReservationForm();
                loadReservations();
                NotificationManager.showSuccess("Réservation validée",
                        "La réservation N°" + reservation.getIdReservation() + " a été créée et validée pour " +
                                client.getPrenom() + " " + client.getNom() + ". Le contrat a été créé.");
            }
            case VEHICULE_INACTIF -> view.showFormError("Ce véhicule a été désactivé. La réservation n'a pas été créée.");
            case VEHICULE_NON_RESERVABLE -> view.showFormError("Ce véhicule est en maintenance ou à nettoyer; la réservation n'a pas été créée.");
            case VEHICULE_INDISPONIBLE -> {
                view.showFormError("Ce véhicule vient d'être réservé sur cette période. Vérifiez sa disponibilité.");
                view.refreshVehicleAvailability();
            }
            default -> view.showFormError("La réservation n'a pas été créée. Vérifiez les données puis réessayez.");
        }
    }

    private void creerReservation(int clientId, int vehiculeId, LocalDateTime dateDebut,
                                  LocalDateTime dateFin, String lieuPriseEnCharge, String lieuRetour) {
        Reservation reservation = new Reservation(
                clientId, vehiculeId, dateDebut, dateFin, Reservation.STATUT_VALIDE,
                lieuPriseEnCharge, lieuRetour
        );

        ReservationDAO.ValidationResult creation = reservationDAO.creerValideeAvecContrat(reservation);
        if (creation == ReservationDAO.ValidationResult.VALIDEE) {
            NotificationManager.showSuccess("Réservation créée",
                    "La réservation N°" + reservation.getIdReservation() + " a été créée avec son contrat.");
            loadReservations();
        } else if (creation == ReservationDAO.ValidationResult.VEHICULE_INDISPONIBLE) {
            NotificationManager.showError("Période indisponible",
                    "Le véhicule a déjà une réservation sur cette période.");
        } else if (creation == ReservationDAO.ValidationResult.VEHICULE_INACTIF) {
            NotificationManager.showError("Véhicule indisponible",
                    "Ce véhicule est désactivé. La réservation n'a pas été créée.");
        } else if (creation == ReservationDAO.ValidationResult.VEHICULE_NON_RESERVABLE) {
            NotificationManager.showError("Véhicule non réservable",
                    "Ce véhicule est en maintenance ou à nettoyer.");
        } else {
            NotificationManager.showError("Échec de création",
                    "La réservation n'a pas été créée. Vérifiez les données puis réessayez.");
        }
    }

    private void creerNouveauClient(String nom, String prenom, String email, String telephone, String adresse) {
        if (clientDAO.emailExists(email)) {
            view.showNewClientError("Cet email est déjà utilisé !");
            return;
        }

        Client newClient = new Client(nom, prenom, email, telephone, adresse, true);

        if (clientDAO.create(newClient)) {
            NotificationManager.showSuccess("Client créé",
                    "Le client " + prenom + " " + nom + " a été créé !");
            view.hideNewClientForm();
            view.addAndSelectClient(newClient);
        } else {
            view.showNewClientError("Erreur lors de la création du client.");
        }
    }

    private void loadClientsVehiculesParkings() {
        view.refreshReservationOptions();
    }

    // ===== ACCEPTER UNE RÉSERVATION + CRÉATION AUTOMATIQUE DU CONTRAT =====
    private void acceptReservation(Reservation reservation) {
        if (reservation == null) return;

        Vehicule vehicule = vehiculeDAO.getById(reservation.getIdVehicule());
        if (vehicule == null) {
            NotificationManager.showError("Erreur", "Véhicule non trouvé !");
            return;
        }

        if (!reservationDAO.isVehiculeAvailableExcept(
                reservation.getIdVehicule(),
                reservation.getDateDebut(),
                reservation.getDateFin(),
                reservation.getIdReservation())) {
            NotificationManager.showError("Erreur",
                    "Ce véhicule a déjà une autre réservation sur cette période !");
            return;
        }

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Confirmation");
        alert.setHeaderText("Valider la réservation #" + reservation.getIdReservation() + " ?");
        alert.setContentText(
                "Véhicule : " + vehicule.getMarque() + " " + vehicule.getModele() + "\n" +
                        "Période : " + reservation.getDateDebut().toLocalDate() +
                        " → " + reservation.getDateFin().toLocalDate() + "\n\n" +
                        "Un contrat sera automatiquement créé."
        );

        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            ReservationDAO.ValidationResult validation =
                    reservationDAO.validerAvecContrat(reservation.getIdReservation());
            switch (validation) {
                case VALIDEE -> {
                    NotificationManager.showSuccess("Validée",
                            "Réservation #" + reservation.getIdReservation() + " validée.\n" +
                                    "Le véhicule est réservé et le contrat a été créé.");
                    loadReservations();
                }
                case DEJA_TRAITEE -> NotificationManager.showError("Réservation déjà traitée",
                        "Cette réservation n'est plus en attente. Actualisez la liste.");
                case VEHICULE_INACTIF -> NotificationManager.showError("Véhicule indisponible",
                        "Ce véhicule a été désactivé. La réservation n'a pas été validée.");
                case VEHICULE_NON_RESERVABLE -> NotificationManager.showError("Véhicule non réservable",
                        "Le véhicule est en maintenance ou à nettoyer. La réservation n'a pas été validée.");
                case VEHICULE_INDISPONIBLE -> NotificationManager.showError("Période indisponible",
                        "Une autre réservation recouvre cette période. La réservation n'a pas été validée.");
                case ECHEC -> NotificationManager.showError("Échec de validation",
                        "Aucune modification n'a été conservée. Vérifiez la base puis réessayez.");
            }
        }
    }

    // ===== REFUSER UNE RÉSERVATION =====
    private void refuseReservation(Reservation reservation) {
        if (reservation == null) return;

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Confirmation");
        alert.setHeaderText("Refuser la réservation #" + reservation.getIdReservation() + " ?");
        alert.setContentText("Voulez-vous refuser cette demande de réservation ?");

        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            int vehiculeId = reservation.getIdVehicule();

            if (reservationDAO.updateStatut(reservation.getIdReservation(), "REFUSEE")) {
                libererVehiculeAutomatiquement(vehiculeId);

                NotificationManager.showSuccess("Refusée",
                        "Réservation #" + reservation.getIdReservation() + " refusée.");
                loadReservations();
            } else {
                NotificationManager.showError("Erreur", "Erreur lors du refus.");
            }
        }
    }

    // ===== ANNULER UNE RÉSERVATION =====
    private void cancelReservation(Reservation reservation) {
        if (reservation == null) return;

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Confirmation");
        alert.setHeaderText("Annuler la réservation #" + reservation.getIdReservation() + " ?");
        alert.setContentText("Voulez-vous annuler cette réservation ?"
                + (Reservation.STATUT_VALIDE.equals(reservation.getStatut())
                ? "\nLe contrat associé sera marqué comme résilié."
                : ""));

        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            int vehiculeId = reservation.getIdVehicule();

            if (reservationDAO.annulerAvecResiliationContrat(reservation.getIdReservation())) {
                libererVehiculeAutomatiquement(vehiculeId);

                NotificationManager.showSuccess("Annulée",
                        "Réservation #" + reservation.getIdReservation() + " annulée.");
                loadReservations();
            } else {
                NotificationManager.showError("Erreur", "Erreur lors de l'annulation.");
            }
        }
    }

    // ===== SUPPRIMER UNE RÉSERVATION (LIBÉRATION APRÈS SUPPRESSION) =====
    private void deleteReservation(Reservation reservation) {
        if (reservation == null) return;

        if (contratDAO.reservationHasContrat(reservation.getIdReservation())) {
            NotificationManager.showError("Suppression impossible",
                    "Cette réservation possède un contrat et ne peut pas être supprimée. " +
                            "Annulez-la pour conserver l'historique et résilier le contrat.");
            return;
        }

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Confirmation de suppression");
        alert.setHeaderText("Supprimer la réservation #" + reservation.getIdReservation() + " ?");
        alert.setContentText("Seule une réservation sans contrat associé peut être supprimée.");

        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            int vehiculeId = reservation.getIdVehicule();

            // ===== SUPPRIMER D'ABORD LA RÉSERVATION =====
            if (reservationDAO.delete(reservation.getIdReservation())) {
                System.out.println("🗑️ Réservation #" + reservation.getIdReservation() + " supprimée");

                // ===== PUIS LIBÉRER LE VÉHICULE =====
                libererVehiculeAutomatiquement(vehiculeId);

                NotificationManager.showSuccess("Supprimée",
                        "Réservation #" + reservation.getIdReservation() + " supprimée.\n" +
                                "Le véhicule est maintenant disponible.");
                loadReservations();
            } else {
                NotificationManager.showError("Suppression impossible",
                        "Cette réservation est liée à un contrat ou une erreur SQL est survenue. " +
                                "L'historique a été conservé.");
            }
        }
    }

    // ===== LIBÉRATION AUTOMATIQUE DU VÉHICULE =====
    private void libererVehiculeAutomatiquement(int vehiculeId) {
        System.out.println("🔍 Vérification du véhicule #" + vehiculeId);

        List<Reservation> reservations = reservationDAO.getByVehicule(vehiculeId);

        System.out.println("   Réservations restantes : " + reservations.size());

        boolean hasActiveReservation = false;
        for (Reservation r : reservations) {
            System.out.println("   - Réservation #" + r.getIdReservation() + " : " + r.getStatut());
            if (Reservation.STATUT_VALIDE.equals(r.getStatut())
                    || Reservation.STATUT_EN_ATTENTE.equals(r.getStatut())) {
                hasActiveReservation = true;
                break;
            }
        }

        if (!hasActiveReservation) {
            Vehicule vehicule = vehiculeDAO.getById(vehiculeId);
            if (vehicule != null) {
                System.out.println("   Statut actuel : " + vehicule.getStatut());

                if ("RESERVE".equals(vehicule.getStatut()) || "LOUE".equals(vehicule.getStatut())) {
                    boolean success = vehiculeDAO.updateStatut(vehiculeId, "DISPONIBLE");
                    if (success) {
                        System.out.println("   ✅ Véhicule #" + vehiculeId + " → DISPONIBLE");
                    } else {
                        System.out.println("   ❌ Échec de la mise à jour");
                    }
                } else {
                    System.out.println("   ℹ️ Véhicule déjà DISPONIBLE ou autre statut");
                }
            } else {
                System.out.println("   ❌ Véhicule #" + vehiculeId + " non trouvé !");
            }
        } else {
            System.out.println("   ℹ️ Véhicule #" + vehiculeId + " a encore des réservations actives");
        }
    }

    private void updateStats(List<Reservation> reservations) {
        int total = reservations.size();
        int enAttente = 0, acceptees = 0, refusees = 0, annulees = 0;

        for (Reservation r : reservations) {
            switch (r.getStatut()) {
                case "EN_ATTENTE" -> enAttente++;
                case Reservation.STATUT_VALIDE -> acceptees++;
                case "REFUSEE" -> refusees++;
                case "ANNULEE" -> annulees++;
            }
        }

        view.updateStats(total, enAttente, acceptees, refusees, annulees);
    }
}
