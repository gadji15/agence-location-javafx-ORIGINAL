package Controller;


import dao.ContratDAO;
import dao.ParkingDAO;
import dao.ReservationDAO;
import dao.VehiculeDAO;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import model.Contrat;
import model.Parking;
import model.Reservation;
import model.Vehicule;
import utils.AsyncDataLoader;
import utils.FormModalDialog;
import utils.NotificationManager;
import utils.SessionManager;
import view.ClientContratView;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public class ClientContratController {

    private ClientContratView view;
    private ContratDAO contratDAO;
    private ReservationDAO reservationDAO;
    private VehiculeDAO vehiculeDAO;
    private ParkingDAO parkingDAO;
    private int clientId;

    public ClientContratController(ClientContratView view) {
        this.view = view;
        this.contratDAO = new ContratDAO();
        this.reservationDAO = new ReservationDAO();
        this.vehiculeDAO = new VehiculeDAO();
        this.parkingDAO = new ParkingDAO();
        this.clientId = SessionManager.getInstance().getCurrentClientId();

        System.out.println("✅ ClientContratController créé pour client ID: " + clientId);

        initEventHandlers();
        loadContrats();
    }

    private void initEventHandlers() {
        // Recherche
        view.getSearchButton().setOnAction(e -> searchContrats());
        view.getSearchField().setOnAction(e -> searchContrats());

        // Rafraîchir
        view.getRefreshButton().setOnAction(e -> loadContrats());

        // Filtre par statut
        view.getStatutFilterComboBox().setOnAction(e -> filterByStatut());

        // Callback
        view.setCallback(new ClientContratView.ContratCallback() {
            @Override
            public void onSearch(String keyword) {
                searchContrats();
            }

            @Override
            public void onFilter(String statut) {
                filterByStatut();
            }

            @Override
            public void onRefresh() {
                loadContrats();
            }

            @Override
            public void onChooseReturnParking(Contrat contrat) {
                choisirParkingRetour(contrat);
            }
        });
    }

    private void choisirParkingRetour(Contrat contrat) {
        if (contrat == null) return;
        Reservation reservation = reservationDAO.getById(contrat.getIdReservation());
        Vehicule vehicule = reservation == null ? null : vehiculeDAO.getById(reservation.getIdVehicule());
        if (reservation == null || vehicule == null) {
            NotificationManager.showError("Choix impossible", "La réservation ou le véhicule est introuvable.");
            return;
        }

        List<Parking> parkingsActifs = parkingDAO.getActiveParkings();
        Map<Integer, Integer> places = parkingDAO.getAvailableSpacesForAll();
        List<Parking> choixPossibles = parkingsActifs.stream()
                .filter(parking -> places.getOrDefault(parking.getIdParking(), 0) > 0)
                .toList();
        if (choixPossibles.isEmpty()) {
            NotificationManager.showError("Aucun parking disponible",
                    "Aucun parking actif n’a de place selon sa capacité actuelle. Contactez l’agence.");
            return;
        }

        ComboBox<Parking> parkingCombo = new ComboBox<>();
        parkingCombo.getItems().setAll(choixPossibles);
        parkingCombo.setMaxWidth(Double.MAX_VALUE);
        parkingCombo.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(Parking parking, boolean empty) {
                super.updateItem(parking, empty);
                if (empty || parking == null) setText(null);
                else setText(parking.getNom() + " — " + places.getOrDefault(parking.getIdParking(), 0) + " place(s) libre(s)");
            }
        });
        Parking retourPrevu = parkingDAO.getActiveUniqueByName(reservation.getLieuRetour());
        if (retourPrevu != null) {
            choixPossibles.stream().filter(p -> p.getIdParking() == retourPrevu.getIdParking())
                    .findFirst().ifPresent(parkingCombo::setValue);
        }
        if (parkingCombo.getValue() == null) parkingCombo.getSelectionModel().selectFirst();

        VBox content = new VBox(10,
                new Label("Choisissez le parking où vous souhaitez rendre le véhicule."),
                new Label("Les parkings complets sont masqués. Le choix sera vérifié de nouveau lors de la clôture."),
                parkingCombo);
        content.setPadding(new Insets(15));
        Dialog<ButtonType> dialog = FormModalDialog.createActionDialog(
                view.getRoot(), content, 480, ButtonType.OK, ButtonType.CANCEL);
        dialog.setTitle("Choisir le parking de retour");
        Optional<ButtonType> result = dialog.showAndWait();
        if (result.isEmpty() || result.get() != ButtonType.OK || parkingCombo.getValue() == null) return;

        ReservationDAO.ChoixRetourResult choix = reservationDAO.choisirParkingRetourClient(
                contrat.getIdContrat(), clientId, parkingCombo.getValue().getIdParking());
        switch (choix) {
            case SUCCES -> {
                NotificationManager.showSuccess("Parking de retour enregistré",
                        "Vous pourrez rendre le véhicule à " + parkingCombo.getValue().getNom()
                                + ". L’agence vérifiera le retour lors de la clôture.");
                loadContrats();
            }
            case PARKING_COMPLET -> NotificationManager.showError("Parking complet",
                    "Ce parking a atteint sa capacité entre-temps. Choisissez-en un autre.");
            case CONTRAT_CLOTURE -> NotificationManager.showError("Contrat terminé",
                    "Le lieu de retour ne peut plus être modifié après la clôture.");
            case CONTRAT_INTROUVABLE -> NotificationManager.showError("Contrat introuvable",
                    "Ce contrat ne vous appartient pas ou n’existe plus.");
            case PARKING_INACTIF, PARKING_INTROUVABLE -> NotificationManager.showError("Parking indisponible",
                    "Ce parking n’est plus actif. Actualisez et choisissez un autre lieu.");
            case ECHEC -> NotificationManager.showError("Enregistrement impossible",
                    "Le choix n’a pas été enregistré. Réessayez.");
        }
    }

    private void loadContrats() {
        AsyncDataLoader.loadTable(view.getContratTable(), () -> contratDAO.getByClient(clientId), contrats -> {
            view.refreshTable(contrats);
            updateStats(contrats);
            System.out.println("📄 " + contrats.size() + " contrats chargés pour le client " + clientId);
        }, "Aucun contrat à afficher.");
    }

    private void searchContrats() {
        String keyword = view.getSearchField().getText().trim();
        if (keyword.isEmpty()) {
            loadContrats();
        } else {
            AsyncDataLoader.loadTable(view.getContratTable(),
                    () -> contratDAO.searchByClient(keyword, clientId), contrats -> {
                        view.refreshTable(contrats);
                        updateStats(contrats);
                    }, "Aucun contrat trouvé.");
        }
    }

    private void filterByStatut() {
        String statut = view.getStatutFilterComboBox().getValue();
        String statutModele = switch (statut == null ? "Tous" : statut) {
            case "En cours" -> Contrat.STATUT_EN_COURS;
            case "Terminés" -> Contrat.STATUT_TERMINE;
            case "Résiliés" -> Contrat.STATUT_RESILIE;
            default -> null;
        };
        AsyncDataLoader.loadTable(view.getContratTable(),
                () -> statutModele == null
                        ? contratDAO.getByClient(clientId)
                        : contratDAO.getByClientAndStatut(clientId, statutModele), contrats -> {
                    view.refreshTable(contrats);
                    updateStats(contrats);
                }, "Aucun contrat à afficher.");
    }

    private void updateStats(List<Contrat> contrats) {
        int total = contrats.size();
        int enCours = 0, termines = 0, resilies = 0;

        for (Contrat c : contrats) {
            switch (c.getStatut()) {
                case Contrat.STATUT_EN_COURS -> enCours++;
                case Contrat.STATUT_TERMINE -> termines++;
                case Contrat.STATUT_RESILIE -> resilies++;
            }
        }

        view.updateStats(total, enCours, termines, resilies);
    }
}
