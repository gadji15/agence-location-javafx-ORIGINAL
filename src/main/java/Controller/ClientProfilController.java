package Controller;

import dao.ClientDao;
import dao.UtilisateurDAO;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import model.Client;
import utils.AsyncDataLoader;
import utils.InputValidator;
import utils.SessionManager;
import view.ClientProfilView;

import java.util.Optional;

public class ClientProfilController {

    private ClientProfilView view;
    private ClientDao clientDAO;
    private UtilisateurDAO utilisateurDAO;
    private int clientId;

    public ClientProfilController(ClientProfilView view) {
        this.view = view;
        this.clientDAO = new ClientDao();
        this.utilisateurDAO = new UtilisateurDAO();
        this.clientId = SessionManager.getInstance().getCurrentClientId();

        System.out.println("✅ ClientProfilController créé pour client ID: " + clientId);

        initEventHandlers();
        loadInitialProfil();
    }

    private void initEventHandlers() {
        view.setCallback(new ClientProfilView.ProfilCallback() {
            @Override
            public void onModifier() {
                startEditing();
            }

            @Override
            public void onSave(Client client) {
                saveProfil(client);
            }

            @Override
            public void onCancel() {
                cancelEditing();
            }

            @Override
            public void onChangePassword(String currentPassword, String newPassword) {
                changePassword(currentPassword, newPassword);
            }
        });
    }

    private void loadProfil() {
        System.out.println("📋 Chargement du profil pour client ID: " + clientId);

        if (clientId <= 0) {
            view.showError("Erreur: Client non connecté !");
            return;
        }

        Client client = clientDAO.getById(clientId);
        if (client != null) {
            view.displayClient(client);
            view.setEditingMode(false);
            view.clearError();
            System.out.println("👤 Profil chargé pour: " + client.getPrenom() + " " + client.getNom());
        } else {
            view.showError("Erreur lors du chargement du profil.");
            System.out.println("❌ Client non trouvé pour l'ID: " + clientId);
        }
    }

    private void loadInitialProfil() {
        if (clientId <= 0) {
            view.showError("Erreur : aucun client n'est connecté.");
            return;
        }

        view.setProfileLoading(true);
        AsyncDataLoader.load(() -> clientDAO.getById(clientId), client -> {
            view.setProfileLoading(false);
            if (client != null) {
                view.displayClient(client);
                view.setEditingMode(false);
                view.clearError();
            } else {
                view.showError("Erreur lors du chargement du profil.");
            }
        }, exception -> {
            view.setProfileLoading(false);
            view.showError("Erreur lors du chargement du profil. Vérifiez la connexion puis réessayez.");
        });
    }

    private void startEditing() {
        view.setEditingMode(true);
        view.clearError();
        view.openProfileDialog();
    }

    private void saveProfil(Client client) {
        if (client == null) return;

        String email = InputValidator.normalizeEmail(client.getEmail());
        if (!InputValidator.isValidEmail(email)) {
            view.showError("Format d'email invalide.");
            return;
        }
        if (!InputValidator.isValidPhone(client.getTelephone())) {
            view.showError("Format de téléphone invalide.");
            return;
        }
        if (clientDAO.emailExistsExcept(email, clientId)) {
            view.showError("Cet email est déjà utilisé par un autre compte !");
            return;
        }

        Client existingClient = clientDAO.getById(clientId);
        if (existingClient == null) {
            view.showError("Client non trouvé !");
            return;
        }

        existingClient.setNom(client.getNom());
        existingClient.setPrenom(client.getPrenom());
        existingClient.setEmail(email);
        existingClient.setTelephone(client.getTelephone());
        existingClient.setAdresse(client.getAdresse());

        if (clientDAO.update(existingClient)) {
            SessionManager.getInstance().setCurrentUserEmail(email);
            SessionManager.getInstance().setCurrentUserFullName(
                    existingClient.getPrenom() + " " + existingClient.getNom());
            view.displayClient(existingClient);
            view.setEditingMode(false);
            view.closeProfileDialog();
            view.showSuccess("Profil mis à jour avec succès !");
        } else {
            view.showError("Erreur lors de la mise à jour du profil.");
        }
    }

    private void cancelEditing() {
        loadProfil();
        view.setEditingMode(false);
        view.clearError();
        view.closeProfileDialog();
    }

    private void changePassword(String currentPassword, String newPassword) {
        Integer userId = SessionManager.getInstance().getCurrentUserId();
        if (userId == null || !utilisateurDAO.verifyPassword(userId, currentPassword)) {
            view.showPasswordError("Le mot de passe actuel est incorrect !");
            return;
        }

        if (newPassword == null || newPassword.length() < 6) {
            view.showPasswordError("Le nouveau mot de passe doit contenir au moins 6 caractères !");
            return;
        }

        if (utilisateurDAO.updatePassword(userId, newPassword)) {
            Alert alert = new Alert(Alert.AlertType.INFORMATION);
            alert.setTitle("Succès");
            alert.setHeaderText(null);
            alert.setContentText("Mot de passe modifié avec succès !");
            alert.showAndWait();

            view.clearPasswordFields();
            view.closePasswordDialog();
            view.showSuccess("Mot de passe modifié avec succès !");
        } else {
            view.showPasswordError("Erreur lors du changement de mot de passe.");
        }
    }
}
