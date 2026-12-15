package Controller;

import javafx.animation.PauseTransition;
import javafx.scene.input.KeyCode;
import javafx.stage.Stage;
import javafx.util.Duration;
import utils.InputValidator;
import utils.SessionManager;
import view.AdminDashboardView;
import view.ClientDashboardView;
import view.LoginView;

public class LoginController {

    private final LoginView view;
    private final MainController mainController;
    private final SessionManager sessionManager;
    private boolean redirectPending;

    public LoginController(LoginView view, MainController mainController) {
        this.view = view;
        this.mainController = mainController;
        this.sessionManager = SessionManager.getInstance();
        initEventHandlers();
    }

    private void initEventHandlers() {
        view.getLoginButton().setOnAction(event -> handleLogin());
        view.getEmailField().setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) {
                handleLogin();
                event.consume();
            }
        });
        view.getPasswordField().setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) {
                handleLogin();
                event.consume();
            }
        });
        view.getRegisterLink().setOnAction(event -> {
            view.clearError();
            mainController.showClientRegister();
        });
    }

    private void handleLogin() {
        if (redirectPending) {
            return;
        }
        String email = InputValidator.normalizeEmail(view.getEmailField().getText());
        String password = view.getPasswordField().getText();

        if (email.isEmpty()) {
            view.showError("Veuillez saisir votre adresse e-mail.");
            view.getEmailField().requestFocus();
            return;
        }
        if (password == null || password.isBlank()) {
            view.showError("Veuillez saisir votre mot de passe.");
            view.getPasswordField().requestFocus();
            return;
        }
        if (!InputValidator.isValidEmail(email)) {
            view.showError("Format d'e-mail invalide.");
            view.getEmailField().requestFocus();
            return;
        }

        view.clearError();
        SessionManager.AuthenticationResult result = sessionManager.authenticateDetailed(email, password);
        if (result != SessionManager.AuthenticationResult.AUTHENTICATED) {
            showAuthenticationError(result);
            return;
        }

        if (sessionManager.isAdmin()) {
            showSuccessAndRedirect(true);
        } else if (sessionManager.isClient()) {
            showSuccessAndRedirect(false);
        } else {
            sessionManager.logout();
            view.showError("Le rôle de ce compte ne permet pas d'ouvrir un espace.");
        }
    }

    private void showAuthenticationError(SessionManager.AuthenticationResult result) {
        String message = switch (result) {
            case INVALID_CREDENTIALS -> "E-mail ou mot de passe incorrect.";
            case ACCOUNT_DISABLED -> "Ce compte est désactivé. Contactez l'administration.";
            case CLIENT_DISABLED -> "Votre profil client est désactivé. Contactez l'agence.";
            case CLIENT_PROFILE_MISSING -> "Ce compte client n'est associé à aucun profil client.";
            case ACCOUNT_LOCKED -> "Ce compte est temporairement bloqué après plusieurs tentatives. Réessayez dans 15 minutes.";
            case DATABASE_ERROR -> "La connexion ne peut pas être vérifiée pour le moment. Réessayez plus tard.";
            case AUTHENTICATED -> "";
        };
        view.showError(message);
        view.getPasswordField().requestFocus();
        view.getPasswordField().selectAll();
    }

    private void showSuccessAndRedirect(boolean administrator) {
        redirectPending = true;
        view.showSuccess(administrator
                ? "Connexion réussie. Ouverture de l'espace administrateur..."
                : "Connexion réussie. Ouverture de l'espace client...");
        view.getLoginButton().setDisable(true);

        PauseTransition delay = new PauseTransition(Duration.seconds(0.7));
        delay.setOnFinished(event -> {
            if (administrator) {
                openAdminDashboard();
            } else {
                openClientDashboard();
            }
        });
        delay.play();
    }

    public void reset() {
        redirectPending = false;
    }

    private void openClientDashboard() {
        Stage stage = view.getStage();
        ClientDashboardView dashboardView = new ClientDashboardView(stage);
        new ClientDashboardController(dashboardView, mainController);
        stage.setScene(dashboardView.getScene());
        stage.setTitle("Agence de Location - Tableau de Bord Client");
        stage.show();
        sessionManager.startInactivityMonitor(dashboardView.getScene(), mainController::showLogin);
    }

    private void openAdminDashboard() {
        Stage stage = view.getStage();
        AdminDashboardView dashboardView = new AdminDashboardView(stage);
        new AdminDashboardController(dashboardView, mainController);
        stage.setScene(dashboardView.getScene());
        stage.setTitle("Agence de Location - Tableau de Bord Admin");
        stage.show();
        sessionManager.startInactivityMonitor(dashboardView.getScene(), mainController::showLogin);
    }
}
