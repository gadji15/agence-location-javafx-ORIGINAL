package Controller;

import javafx.animation.PauseTransition;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.stage.Stage;
import javafx.util.Duration;
import utils.InputValidator;
import utils.SessionManager;
import view.AdminDashboardView;
import view.AdminLoginView;

public class AdminLoginController {

    private AdminLoginView view;
    private SessionManager sessionManager;
    private MainController mainController;

    public AdminLoginController(AdminLoginView view, MainController mainController) {
        this.view = view;
        this.mainController = mainController;
        this.sessionManager = SessionManager.getInstance();
        System.out.println("✅ AdminLoginController créé");
        initEventHandlers();
    }

    public AdminLoginController(AdminLoginView view) {
        this.view = view;
        this.sessionManager = SessionManager.getInstance();
        initEventHandlers();
    }

    private void initEventHandlers() {
        view.getLoginButton().setOnAction(new EventHandler<ActionEvent>() {
            @Override
            public void handle(ActionEvent event) {
                handleLogin();
            }
        });

        view.getEmailField().setOnKeyPressed(new EventHandler<KeyEvent>() {
            @Override
            public void handle(KeyEvent event) {
                if (event.getCode() == KeyCode.ENTER) {
                    handleLogin();
                    event.consume();
                }
            }
        });

        view.getPasswordField().setOnKeyPressed(new EventHandler<KeyEvent>() {
            @Override
            public void handle(KeyEvent event) {
                if (event.getCode() == KeyCode.ENTER) {
                    handleLogin();
                    event.consume();
                }
            }
        });

        view.getClientLink().setOnAction(new EventHandler<ActionEvent>() {
            @Override
            public void handle(ActionEvent event) {
                System.out.println("👤 Retour vers l'espace client");
                view.clearError();
                if (mainController != null) {
                    mainController.showClientLogin();
                }
            }
        });
    }

    private void handleLogin() {
        String email = InputValidator.normalizeEmail(view.getEmailField().getText());
        String password = view.getPasswordField().getText();

        System.out.println("========================================");
        System.out.println("🔐 TENTATIVE DE CONNEXION ADMIN");
        System.out.println("   Email : " + email);
        System.out.println("========================================");

        // Validation des champs
        if (email.isEmpty() && password.isBlank()) {
            view.showError("Saisissez votre adresse e-mail et votre mot de passe.");
            view.getEmailField().requestFocus();
            return;
        }

        if (email.isEmpty()) {
            view.showError("Veuillez saisir votre adresse e-mail.");
            view.getEmailField().requestFocus();
            return;
        }

        if (password.isBlank()) {
            view.showError("Veuillez saisir votre mot de passe.");
            view.getPasswordField().requestFocus();
            return;
        }

        if (!InputValidator.isValidEmail(email)) {
            view.showError("Format d'email invalide");
            return;
        }

        view.clearError();

        // Authentification
        SessionManager.AuthenticationResult authenticationResult =
                sessionManager.authenticateDetailed(email, password);

        if (authenticationResult == SessionManager.AuthenticationResult.AUTHENTICATED) {
            if (sessionManager.isAdmin()) {
                System.out.println("✅ Connexion ADMIN réussie !");

                // ===== MESSAGE DE SUCCÈS EN VERT =====
                view.showSuccess("Connexion réussie ! Redirection...");

                view.getLoginButton().setDisable(true);

                PauseTransition delay = new PauseTransition(Duration.seconds(1));
                delay.setOnFinished(new EventHandler<ActionEvent>() {
                    @Override
                    public void handle(ActionEvent event) {
                        redirectToDashboard();
                    }
                });
                delay.play();
            } else {
                sessionManager.logout();
                // ===== MESSAGE D'ERREUR EN ROUGE =====
                view.showError("Accès administrateur uniquement.");
                view.getPasswordField().clear();
                view.getPasswordField().requestFocus();
            }
        } else {
            System.out.println("❌ ÉCHEC DE CONNEXION ADMIN");
            String errorMessage = switch (authenticationResult) {
                case ACCOUNT_DISABLED -> "Votre compte administrateur est désactivé. Contactez l'administration.";
                case ACCOUNT_LOCKED -> "Votre compte est temporairement bloqué après plusieurs tentatives. Réessayez dans 15 minutes.";
                case CLIENT_DISABLED, CLIENT_PROFILE_MISSING -> "Ce compte n'a pas accès à l'espace administrateur.";
                case DATABASE_ERROR -> "La connexion ne peut pas être vérifiée pour le moment. Réessayez plus tard.";
                case INVALID_CREDENTIALS -> "Email ou mot de passe incorrect";
                case AUTHENTICATED -> "";
            };
            view.showError(errorMessage);
            view.getPasswordField().requestFocus();
            view.getPasswordField().selectAll();
        }
    }

    private void redirectToDashboard() {
        System.out.println("📊 Redirection vers le dashboard admin");
        Stage currentStage = view.getStage();
        AdminDashboardView dashboardView = new AdminDashboardView(currentStage);
        AdminDashboardController dashboardController = new AdminDashboardController(dashboardView, mainController);
        currentStage.setScene(dashboardView.getScene());
        currentStage.setTitle("Agence de Location - Tableau de Bord Admin");
        currentStage.show();
        sessionManager.startInactivityMonitor(dashboardView.getScene(), () -> {
            if (mainController != null) {
                mainController.showClientLogin();
            }
        });
    }

    public static void returnToLogin(Stage currentStage, MainController mainController) {
        if (mainController != null) {
            mainController.showClientLogin();
        }
    }
}
