package Controller;


import dao.ClientDao;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import model.Client;
import utils.AsyncDataLoader;
import utils.InputValidator;
import view.ClientManagementView;

import java.util.List;
import java.util.Optional;

public class ClientController {

    private ClientManagementView view;
    private ClientDao clientDAO;

    public ClientController(ClientManagementView view) {
        this.view = view;
        this.clientDAO = new ClientDao();

        view.setDeleteCallback(new ClientManagementView.DeleteCallback() {
            @Override
            public void onDelete(Client client) {
                view.getClientTable().getSelectionModel().select(client);
                view.showEditForm(client);
                deleteClient();
            }
        });

        initEventHandlers();
        loadClients();
    }

    private void initEventHandlers() {
        view.getSearchButton().setOnAction(e -> searchClients());
        view.getSearchField().setOnAction(e -> searchClients());
        view.getRefreshButton().setOnAction(e -> loadClients());
        view.getSaveButton().setOnAction(e -> saveClient());
        view.getCancelButton().setOnAction(e -> view.hideForm());
        view.getDeleteButton().setOnAction(e -> deleteClient());
    }

    private void loadClients() {
        AsyncDataLoader.loadTable(view.getClientTable(), clientDAO::getAll,
                view::refreshTable, "Aucun client à afficher.");
    }

    private void searchClients() {
        String keyword = view.getSearchField().getText().trim();
        if (keyword.isEmpty()) {
            loadClients();
        } else {
            AsyncDataLoader.loadTable(view.getClientTable(), () -> clientDAO.search(keyword),
                    view::refreshTable, "Aucun client trouvé.");
        }
    }

    private void saveClient() {
        String nom = view.getNomField().getText().trim();
        String prenom = view.getPrenomField().getText().trim();
        String email = InputValidator.normalizeEmail(view.getEmailField().getText());
        String telephone = view.getTelephoneField().getText().trim();
        String adresse = view.getAdresseArea().getText().trim();
        String permisConduire = view.getPermisConduireField().getText().trim();
        boolean actif = view.getActifCheckBox().isSelected();

        // Validation des champs obligatoires
        if (nom.isEmpty() || prenom.isEmpty()
                || email.isEmpty() || telephone.isEmpty()
                || permisConduire.isEmpty()) {
            view.showError(
                    "Les champs Nom, Prénom, Email, Téléphone et Permis de conduire sont obligatoires."
            );
            return;
        }

        if (!InputValidator.isValidEmail(email)) {
            view.showError("Format d'email invalide.");
            return;
        }

        if (!InputValidator.isValidPhone(telephone)) {
            view.showError("Format de téléphone invalide. Saisissez 9 ou 10 chiffres, ou un numéro international.");
            return;
        }

        view.clearError();

        Client selected = view.getSelectedClient();

        if (selected == null) {
            // Ajout
            if (clientDAO.emailExists(email)) {
                view.showError("Cet email est déjà utilisé par un autre client !");
                return;
            }

            Client newClient = new Client(
                    nom, prenom, email, telephone, adresse, permisConduire, actif);

            if (clientDAO.create(newClient)) {
                showSuccess("Client ajouté avec succès !");
                view.hideForm();
                loadClients();
            } else {
                view.showError("Erreur lors de l'ajout du client.");
            }
        } else {
            // Modification
            if (clientDAO.emailExistsExcept(email, selected.getIdClient())) {
                view.showError("Cet email est déjà utilisé par un autre client !");
                return;
            }

            selected.setNom(nom);
            selected.setPrenom(prenom);
            selected.setEmail(email);
            selected.setTelephone(telephone);
            selected.setAdresse(adresse);
            selected.setPermisConduire(permisConduire);
            selected.setActif(actif);

            if (clientDAO.update(selected)) {
                showSuccess("Client modifié avec succès !");
                view.hideForm();
                loadClients();
            } else {
                view.showError("Erreur lors de la modification du client.");
            }
        }
    }

    private void deleteClient() {
        Client client = view.getSelectedClient();
        if (client == null) {
            Client selected = view.getClientTable().getSelectionModel().getSelectedItem();
            if (selected != null) {
                client = selected;
                view.showEditForm(client);
            } else {
                view.showError("Veuillez sélectionner un client dans le tableau !");
                return;
            }
        }

        String message = client.isActif()
                ? "Cette action marquera le client comme inactif.\nVoulez-vous continuer ?"
                : "Ce client est déjà inactif.\nVoulez-vous le supprimer définitivement ?\n\nCette action est irréversible !";

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Confirmation de suppression");
        alert.setHeaderText("Supprimer le client " + client.getFullName() + " ?");
        alert.setContentText(message);

        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            boolean success;
            if (client.isActif()) {
                success = clientDAO.delete(client.getIdClient());
                if (success) {
                    showSuccess("Client désactivé avec succès !");
                }
            } else {
                success = clientDAO.deletePermanently(client.getIdClient());
                if (success) {
                    showSuccess("Client supprimé définitivement !");
                }
            }

            if (success) {
                view.hideForm();
                loadClients();
            } else if (!client.isActif()) {
                view.showError("Suppression définitive refusée : ce client est lié à une réservation, " +
                        "une sanction ou un compte utilisateur. Gardez-le inactif pour préserver l'historique.");
            } else {
                view.showError("Erreur lors de la suppression.");
            }
        }
    }

    private void showSuccess(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Succès");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
