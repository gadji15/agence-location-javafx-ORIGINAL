package Controller;


import dao.ContratDAO;
import model.Contrat;
import utils.AsyncDataLoader;
import utils.SessionManager;
import view.ClientContratView;

import java.util.List;

public class ClientContratController {

    private ClientContratView view;
    private ContratDAO contratDAO;
    private int clientId;

    public ClientContratController(ClientContratView view) {
        this.view = view;
        this.contratDAO = new ContratDAO();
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
        });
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
