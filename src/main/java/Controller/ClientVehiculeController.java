package Controller;

import dao.VehiculeDAO;
import model.Vehicule;
import utils.AsyncDataLoader;
import view.ClientVehiculeView;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

public class ClientVehiculeController {

    private ClientVehiculeView view;
    private VehiculeDAO vehiculeDAO;
    private final Consumer<Vehicule> onReservationRequested;

    public ClientVehiculeController(ClientVehiculeView view, Consumer<Vehicule> onReservationRequested) {
        this.view = view;
        this.vehiculeDAO = new VehiculeDAO();
        this.onReservationRequested = Objects.requireNonNull(onReservationRequested, "onReservationRequested");

        System.out.println("✅ ClientVehiculeController créé");

        initEventHandlers();
        loadVehicules();
    }

    private void initEventHandlers() {
        // Recherche
        view.getSearchButton().setOnAction(e -> searchVehicules());
        view.getSearchField().setOnAction(e -> searchVehicules());

        // Rafraîchir
        view.getRefreshButton().setOnAction(e -> loadVehicules());

        // Filtre par statut
        view.getStatutFilterComboBox().setOnAction(e -> filterByStatut());

        // Callback pour réserver
        view.setCallback(new ClientVehiculeView.VehiculeCallback() {
            @Override
            public void onSearch(String keyword) {
                searchVehicules();
            }

            @Override
            public void onFilter(String statut) {
                filterByStatut();
            }

            @Override
            public void onRefresh() {
                loadVehicules();
            }

            @Override
            public void onReserver(Vehicule vehicule) {
                handleReserver(vehicule);
            }
        });
    }

    private void loadVehicules() {
        AsyncDataLoader.loadTable(view.getVehiculeTable(), vehiculeDAO::getAll, vehicules -> {
            view.refreshTable(vehicules);
            updateStats(vehicules);
            System.out.println("🚗 " + vehicules.size() + " véhicules chargés");
        }, "Aucun véhicule à afficher.");
    }

    private void searchVehicules() {
        String keyword = view.getSearchField().getText().trim();
        if (keyword.isEmpty()) {
            loadVehicules();
        } else {
            AsyncDataLoader.loadTable(view.getVehiculeTable(), () -> vehiculeDAO.search(keyword), vehicules -> {
                view.refreshTable(vehicules);
                updateStats(vehicules);
            }, "Aucun véhicule trouvé.");
        }
    }

    private void filterByStatut() {
        String statut = view.getStatutFilterComboBox().getValue();
        AsyncDataLoader.loadTable(view.getVehiculeTable(), () -> {
            List<Vehicule> vehicules = vehiculeDAO.getAll();
            if (statut != null && !"Tous".equals(statut)) {
                vehicules.removeIf(vehicule -> !vehicule.getStatut().equals(statut));
            }
            return vehicules;
        }, vehicules -> {
            view.refreshTable(vehicules);
            updateStats(vehicules);
        }, "Aucun véhicule à afficher.");
    }

    private void updateStats(List<Vehicule> vehicules) {
        int total = vehicules.size();
        int disponibles = 0, loues = 0, maintenance = 0;

        for (Vehicule v : vehicules) {
            switch (v.getStatut()) {
                case "DISPONIBLE" -> disponibles++;
                case "LOUE" -> loues++;
                case "MAINTENANCE" -> maintenance++;
                default -> {}
            }
        }

        view.updateStats(total, disponibles, loues, maintenance);
    }

    private void handleReserver(Vehicule vehicule) {
        if (vehicule != null) {
            onReservationRequested.accept(vehicule);
        }
    }
}
