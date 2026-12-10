package Controller;


import dao.ClientDao;
import dao.SanctionDAO;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import model.Client;
import model.Sanction;
import utils.AsyncDataLoader;
import view.SanctionManagementView;

import java.util.List;
import java.util.Optional;

public class SanctionController {

    private SanctionManagementView view;
    private SanctionDAO sanctionDAO;
    private ClientDao clientDAO;

    public SanctionController(SanctionManagementView view) {
        this.view = view;
        this.sanctionDAO = new SanctionDAO();
        this.clientDAO = new ClientDao();

        // Configurer les callbacks
        view.setCallback(new SanctionManagementView.SanctionCallback() {
            @Override
            public void onSave(Sanction sanction) {
                saveSanction(sanction);
            }

            @Override
            public void onUpdate(Sanction sanction) {
                updateSanction(sanction);
            }

            @Override
            public void onDelete(Sanction sanction) {
                deleteSanction(sanction);
            }

            @Override
            public void onLever(Sanction sanction) {
                leverSanction(sanction);
            }

            @Override
            public void onReduire(Sanction sanction) {
                reduireSanction(sanction);
            }
        });

        initEventHandlers();
        loadSanctions();
        loadFormReferenceData();
    }

    private void initEventHandlers() {
        // Recherche
        view.getSearchButton().setOnAction(e -> searchSanctions());
        view.getSearchField().setOnAction(e -> searchSanctions());

        // Rafraîchir
        view.getRefreshButton().setOnAction(e -> loadSanctions());

        // Filtre par statut
        view.getStatutFilterComboBox().setOnAction(e -> filterByStatut());

        // Enregistrer (Ajout/Modification)
        view.getSaveButton().setOnAction(e -> saveOrUpdateSanction());

        // Annuler
        view.getCancelButton().setOnAction(e -> view.hideForm());

        // Supprimer
        view.getDeleteButton().setOnAction(e -> {
            Sanction selected = view.getSelectedSanction();
            if (selected != null) deleteSanction(selected);
        });
    }

    private void loadSanctions() {
        AsyncDataLoader.loadTable(view.getSanctionTable(), sanctionDAO::getAll, sanctions -> {
            view.refreshTable(sanctions);
            updateStats(sanctions);
        }, "Aucune sanction à afficher.");
    }

    private void loadFormReferenceData() {
        AsyncDataLoader.load(clientDAO::getAll, clients -> {
            view.setReferenceData(clients);
        }, exception -> {
            exception.printStackTrace();
            view.setReferenceDataError("Impossible de charger les clients. Actualisez la page et réessayez.");
        });
    }

    private void searchSanctions() {
        String keyword = view.getSearchField().getText().trim();
        if (keyword.isEmpty()) {
            loadSanctions();
        } else {
            AsyncDataLoader.loadTable(view.getSanctionTable(), () -> sanctionDAO.search(keyword), sanctions -> {
                view.refreshTable(sanctions);
                updateStats(sanctions);
            }, "Aucune sanction trouvée.");
        }
    }

    private void filterByStatut() {
        String statut = view.getStatutFilterComboBox().getValue();
        AsyncDataLoader.loadTable(view.getSanctionTable(),
                () -> statut == null || "Tous".equals(statut)
                        ? sanctionDAO.getAll()
                        : sanctionDAO.getByStatut(statut), sanctions -> {
                    view.refreshTable(sanctions);
                    updateStats(sanctions);
                }, "Aucune sanction à afficher.");
    }

    private void saveOrUpdateSanction() {
        Sanction selected = view.getSelectedSanction();

        if (selected == null) {
            // Ajout d'une nouvelle sanction
            Sanction newSanction = getSanctionFromForm();
            if (newSanction != null) {
                saveSanction(newSanction);
            }
        } else {
            // Modification d'une sanction existante
            Sanction updatedSanction = getSanctionFromForm();
            if (updatedSanction != null) {
                updatedSanction.setIdSanction(selected.getIdSanction());
                updateSanction(updatedSanction);
            }
        }
    }

    private Sanction getSanctionFromForm() {
        Client selectedClient = view.getSelectedClient();
        String type = view.getTypeComboBox().getValue();
        String montantStr = view.getMontantField().getText().trim();
        String description = view.getDescriptionArea().getText().trim();
        String statut = view.getStatutComboBox().getValue();

        // Validation
        if (selectedClient == null || type == null || montantStr.isEmpty() || description.isEmpty() || statut == null) {
            view.showError(selectedClient == null
                    ? "Sélectionnez un client dans les résultats de recherche."
                    : "Tous les champs obligatoires doivent être renseignés.");
            return null;
        }

        Client client = clientDAO.getById(selectedClient.getIdClient());
        if (client == null) {
            view.showError("Le client sélectionné n'existe plus. Actualisez la page et réessayez.");
            return null;
        }

        double montant;
        try {
            montant = Double.parseDouble(montantStr);
            if (montant < 0) {
                view.showError("Le montant ne peut pas être négatif !");
                return null;
            }
        } catch (NumberFormatException e) {
            view.showError("Le montant doit être un nombre valide !");
            return null;
        }

        view.clearError();

        Sanction existing = view.getSelectedSanction();
        Integer idContrat = existing == null ? null : existing.getIdContrat();
        Sanction sanction = new Sanction(client.getIdClient(), idContrat, type, montant, description, statut);
        if (existing != null) {
            // Le formulaire n'édite pas les liens comptables : les préserver lors d'une modification.
            sanction.setIdFacture(existing.getIdFacture());
        }
        return sanction;
    }

    private void saveSanction(Sanction sanction) {
        if (sanction == null) return;

        if (sanctionDAO.create(sanction)) {
            showSuccess("Sanction ajoutée avec succès !");
            view.hideForm();
            loadSanctions();
        } else {
            view.showError("Erreur lors de l'ajout de la sanction.");
        }
    }

    private void updateSanction(Sanction sanction) {
        if (sanction == null) return;

        // Vérifier si le client existe
        Client client = clientDAO.getById(sanction.getIdClient());
        if (client == null) {
            view.showError("Client non trouvé !");
            return;
        }

        if (sanctionDAO.update(sanction)) {
            showSuccess("Sanction modifiée avec succès !");
            view.hideForm();
            loadSanctions();
        } else {
            view.showError("Erreur lors de la modification de la sanction.");
        }
    }

    private void deleteSanction(Sanction sanction) {
        if (sanction == null) return;

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Confirmation de suppression");
        alert.setHeaderText("Supprimer la sanction #" + sanction.getIdSanction() + " ?");
        alert.setContentText("Cette action est définitive et irréversible !");

        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            if (sanctionDAO.delete(sanction.getIdSanction())) {
                showSuccess("Sanction supprimée !");
                view.hideForm();
                loadSanctions();
            } else {
                view.showError("Erreur lors de la suppression.");
            }
        }
    }

    private void leverSanction(Sanction sanction) {
        if (sanction == null) return;

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Confirmation");
        alert.setHeaderText("Lever la sanction #" + sanction.getIdSanction() + " ?");
        alert.setContentText("Cette action marquera la sanction comme levée.");

        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            if (sanctionDAO.updateStatut(sanction.getIdSanction(), "LEVEE")) {
                showSuccess("Sanction levée avec succès !");
                loadSanctions();
            } else {
                view.showError("Erreur lors du levage de la sanction.");
            }
        }
    }

    private void reduireSanction(Sanction sanction) {
        if (sanction == null) return;

        // Demander le nouveau montant
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Confirmation");
        alert.setHeaderText("Réduire la sanction #" + sanction.getIdSanction() + " ?");
        alert.setContentText("Le montant de la sanction sera réduit. Voulez-vous continuer ?");

        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            if (sanctionDAO.updateStatut(sanction.getIdSanction(), "REDUITE")) {
                showSuccess("Sanction réduite avec succès !");
                loadSanctions();
            } else {
                view.showError("Erreur lors de la réduction de la sanction.");
            }
        }
    }

    private void updateStats(List<Sanction> sanctions) {
        int total = sanctions.size();
        int actives = 0, levees = 0, reduites = 0;

        for (Sanction s : sanctions) {
            switch (s.getStatut()) {
                case "ACTIVE" -> actives++;
                case "LEVEE" -> levees++;
                case "REDUITE" -> reduites++;
            }
        }

        view.updateStats(total, actives, levees, reduites);
    }

    private void showSuccess(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Succès");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

}
