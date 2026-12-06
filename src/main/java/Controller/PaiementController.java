package Controller;


import dao.PaiementDAO;
import model.Paiement;
import utils.AsyncDataLoader;
import view.PaiementManagementView;

import java.util.List;

public class PaiementController {

    private PaiementManagementView view;
    private PaiementDAO paiementDAO;

    public PaiementController(PaiementManagementView view) {
        this.view = view;
        this.paiementDAO = new PaiementDAO();

        initEventHandlers();
        loadPaiements();
    }

    private void initEventHandlers() {
        view.getSearchButton().setOnAction(e -> searchPaiements());
        view.getSearchField().setOnAction(e -> searchPaiements());
        view.getRefreshButton().setOnAction(e -> loadPaiements());
        view.getModeFilterComboBox().setOnAction(e -> filterByMode());
    }

    private void loadPaiements() {
        AsyncDataLoader.loadTable(view.getPaiementTable(), paiementDAO::getAll, paiements -> {
            view.refreshTable(paiements);
            updateStats(paiements);
        }, "Aucun paiement à afficher.");
    }

    private void searchPaiements() {
        String keyword = view.getSearchField().getText().trim();
        if (keyword.isEmpty()) {
            loadPaiements();
        } else {
            AsyncDataLoader.loadTable(view.getPaiementTable(), () -> {
                List<Paiement> paiements = paiementDAO.getAll();
                String normalizedKeyword = keyword.toLowerCase(java.util.Locale.ROOT);
                paiements.removeIf(paiement ->
                        (paiement.getReferenceTransaction() == null
                                || !paiement.getReferenceTransaction().toLowerCase(java.util.Locale.ROOT)
                                .contains(normalizedKeyword))
                                && (paiement.getNotes() == null
                                || !paiement.getNotes().toLowerCase(java.util.Locale.ROOT)
                                .contains(normalizedKeyword)));
                return paiements;
            }, paiements -> {
                view.refreshTable(paiements);
                updateStats(paiements);
            }, "Aucun paiement trouvé.");
        }
    }

    private void filterByMode() {
        String mode = view.getModeFilterComboBox().getValue();
        AsyncDataLoader.loadTable(view.getPaiementTable(), () -> {
            List<Paiement> paiements = paiementDAO.getAll();
            if (mode != null && !"Tous".equals(mode)) {
                paiements.removeIf(paiement -> !mode.equals(paiement.getMode()));
            }
            return paiements;
        }, paiements -> {
            view.refreshTable(paiements);
            updateStats(paiements);
        }, "Aucun paiement à afficher.");
    }

    private void updateStats(List<Paiement> paiements) {
        int total = paiements.size();
        double montantTotal = 0;
        int especes = 0, mobiles = 0;

        for (Paiement p : paiements) {
            if (!Paiement.STATUT_VALIDE.equals(p.getStatut())) {
                continue;
            }
            montantTotal += p.getMontantPaye();

            if ("ESPECE".equals(p.getMode())) {
                especes++;
            } else if ("WAVE".equals(p.getMode()) || "ORANGE_MONEY".equals(p.getMode()) ||
                    "FREE_MONEY".equals(p.getMode()) || "MOBILE_MONEY".equals(p.getMode())) {
                mobiles++;
            }
        }

        view.updateStats(total, montantTotal, especes, mobiles);
    }
}
