package Controller;

import dao.ClientDao;
import javafx.animation.PauseTransition;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.util.Duration;
import model.Client;
import utils.InputValidator;
import utils.PasswordUtil;
import view.ClientRegisterView;

import java.sql.SQLException;

public class ClientRegisterController {

    private ClientRegisterView view;
    private ClientDao clientDAO;
    private MainController mainController;

    public ClientRegisterController(ClientRegisterView view, MainController mainController) {
        this.view = view;
        this.mainController = mainController;
        this.clientDAO = new ClientDao();
        System.out.println("✅ ClientRegisterController créé");
        initEventHandlers();
    }

    public ClientRegisterController(ClientRegisterView view) {
        this.view = view;
        this.clientDAO = new ClientDao();
        initEventHandlers();
    }

    private void initEventHandlers() {
        view.getRegisterButton().setOnAction(new EventHandler<ActionEvent>() {
            @Override
            public void handle(ActionEvent event) {
                handleRegister();
            }
        });

        view.getNomField().setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ENTER) handleRegister(); });
        view.getPrenomField().setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ENTER) handleRegister(); });
        view.getEmailField().setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ENTER) handleRegister(); });
        view.getTelephoneField().setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ENTER) handleRegister(); });
        view.getPasswordField().setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ENTER) handleRegister(); });
        view.getConfirmPasswordField().setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ENTER) handleRegister(); });

        view.getLoginLink().setOnAction(new EventHandler<ActionEvent>() {
            @Override
            public void handle(ActionEvent event) {
                System.out.println("🔑 Retour vers la connexion");
                view.clearError();
                if (mainController != null) {
                    mainController.showClientLogin();
                }
            }
        });
    }

    private void handleRegister() {
        String nom = view.getNomField().getText().trim();
        String prenom = view.getPrenomField().getText().trim();
        String email = InputValidator.normalizeEmail(view.getEmailField().getText());
        String telephone = view.getTelephoneField().getText().trim();
        String adresse = view.getAdresseField().getText().trim();
        String permisConduire = view.getPermisConduireField().getText().trim();
        String password = view.getPasswordField().getText();
        String confirmPassword = view.getConfirmPasswordField().getText();

        System.out.println("========================================");
        System.out.println("📝 TENTATIVE D'INSCRIPTION");
        System.out.println("   Email : " + email);
        System.out.println("========================================");

        // Validation des champs obligatoires
        if (nom.isEmpty() || prenom.isEmpty() || email.isEmpty() || telephone.isEmpty()
                || permisConduire.isEmpty() || password.isBlank()) {
            view.showError(
                    "Veuillez remplir tous les champs obligatoires.");
            return;
        }

        // Validation email
        if (!InputValidator.isValidEmail(email)) {
            view.showError("Format d'email invalide !");
            return;
        }

        // Validation téléphone
        if (!InputValidator.isValidPhone(telephone)) {
            view.showError("Format de téléphone invalide. Saisissez 9 ou 10 chiffres, ou un numéro international.");
            return;
        }

        // Validation mot de passe
        if (!password.equals(confirmPassword)) {
            view.showError("Les mots de passe ne correspondent pas !");
            return;
        }

        if (password.length() < 6) {
            view.showError("Le mot de passe doit contenir au moins 6 caractères !");
            return;
        }

        view.clearError();

        // Créer le client
        Client newClient = new Client(nom, prenom, email, telephone, adresse, permisConduire, true);

        try {
            clientDAO.createAccount(newClient, PasswordUtil.hash(password));
            System.out.println("✅ Inscription réussie pour : " + email);

            view.showSuccess("Inscription réussie ! Redirection vers la connexion...");
            view.getRegisterButton().setDisable(true);

            PauseTransition delay = new PauseTransition(Duration.seconds(1.5));
            delay.setOnFinished(new EventHandler<ActionEvent>() {
                @Override
                public void handle(ActionEvent event) {
                    if (mainController != null) {
                        mainController.showClientLogin();
                    }
                }
            });
            delay.play();
        } catch (ClientDao.EmailDejaUtiliseException e) {
            view.showError("Cet email est déjà utilisé.");
            view.getRegisterButton().setDisable(false);
        } catch (SQLException e) {
            System.err.println("Échec de la création du compte client.");
            e.printStackTrace();
            view.showError("Erreur lors de l'inscription. Veuillez réessayer.");
            view.getRegisterButton().setDisable(false);
        }
    }
}