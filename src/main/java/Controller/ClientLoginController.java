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
import view.ClientDashboardView;
import view.ClientLoginView;

public class ClientLoginController {

    private ClientLoginView view;
    private SessionManager sessionManager;
    private MainController mainController;

    public ClientLoginController(ClientLoginView view, MainController mainController) {
        this.view = view;
        this.mainController = mainController;
        this.sessionManager = SessionManager.getInstance();
        System.out.println("✅ ClientLoginController créé");
        initEventHandlers();
    }

    public ClientLoginController(ClientLoginView view) {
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

        view.getRegisterLink().setOnAction(new EventHandler<ActionEvent>() {
            @Override
            public void handle(ActionEvent event) {
                System.out.println("📝 Redirection vers l'inscription");
                view.clearError();
                if (mainController != null) {
                    mainController.showClientRegister();
                }
            }
        });

        view.getAdminLink().setOnAction(new EventHandler<ActionEvent>() {
            @Override
            public void handle(ActionEvent event) {
                System.out.println("🔑 Redirection vers l'espace admin");
                view.clearError();
                if (mainController != null) {
                    mainController.showAdminLogin();
                }
            }
        });
    }

    private void handleLogin() {
        String email = InputValidator.normalizeEmail(view.getEmailField().getText());
        String password = view.getPasswordField().getText();

        System.out.println("========================================");
        System.out.println("🔐 TENTATIVE DE CONNEXION CLIENT");
        System.out.println("   Email : " + email);
        System.out.println("========================================");

        // Validation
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

        SessionManager.AuthenticationResult authenticationResult =
                sessionManager.authenticateDetailed(email, password);

        if (authenticationResult == SessionManager.AuthenticationResult.AUTHENTICATED) {
            if (sessionManager.isClient()) {
                System.out.println("✅ Connexion CLIENT réussie !");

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
                view.showError("Accès client uniquement. Veuillez utiliser l'espace admin.");
                view.getPasswordField().clear();
                view.getPasswordField().requestFocus();
            }
        } else {
            System.out.println("❌ ÉCHEC DE CONNEXION CLIENT");
            String errorMessage = switch (authenticationResult) {
                case CLIENT_DISABLED -> "Votre compte client est désactivé. Contactez l'agence.";
                case CLIENT_PROFILE_MISSING -> "Votre compte n'est pas associé à un profil client. Contactez l'agence.";
                case ACCOUNT_DISABLED -> "Votre compte est désactivé. Contactez l'administration.";
                case ACCOUNT_LOCKED -> "Votre compte est temporairement bloqué après plusieurs tentatives. Réessayez dans 15 minutes.";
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
        System.out.println("📊 Redirection vers le dashboard client");
        Stage currentStage = view.getStage();
        ClientDashboardView dashboardView = new ClientDashboardView(currentStage);
        ClientDashboardController dashboardController = new ClientDashboardController(dashboardView, mainController);
        currentStage.setScene(dashboardView.getScene());
        currentStage.setTitle("Agence de Location - Tableau de Bord Client");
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
