package Controller;

import javafx.animation.PauseTransition;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.geometry.Insets;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.layout.GridPane;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.stage.Stage;
import javafx.util.Duration;
import dao.UtilisateurDAO;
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
                }
            }
        });

        view.getPasswordField().setOnKeyPressed(new EventHandler<KeyEvent>() {
            @Override
            public void handle(KeyEvent event) {
                if (event.getCode() == KeyCode.ENTER) {
                    handleLogin();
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
        if (email.isEmpty() || password.isBlank()) {
            view.showError("Veuillez remplir tous les champs");
            return;
        }

        if (!InputValidator.isValidEmail(email)) {
            view.showError("Format d'email invalide");
            return;
        }

        view.clearError();

        // Authentification
        boolean authenticated = sessionManager.authenticate(email, password);

        if (authenticated) {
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
            // ===== MESSAGE D'ERREUR EN ROUGE =====
            view.showError("Email ou mot de passe incorrect");
            view.getPasswordField().clear();
            view.getPasswordField().requestFocus();
        }
    }

    private void redirectToDashboard() {
        System.out.println("📊 Redirection vers le dashboard admin");
        Stage currentStage = view.getStage();
        if (sessionManager.mustChangeDefaultAdminPassword() && !changeDefaultAdminPassword(currentStage)) {
            sessionManager.logout();
            if (mainController != null) {
                mainController.showAdminLogin();
            }
            return;
        }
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

    private boolean changeDefaultAdminPassword(Stage owner) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("Sécurisation du compte administrateur");
        dialog.setHeaderText("Le mot de passe initial doit être remplacé avant de continuer.");

        PasswordField newPassword = new PasswordField();
        newPassword.setPromptText("Nouveau mot de passe (6 caractères minimum)");
        PasswordField confirmation = new PasswordField();
        confirmation.setPromptText("Confirmer le nouveau mot de passe");
        Label error = new Label();
        error.setStyle("-fx-text-fill: #c0392b;");

        GridPane content = new GridPane();
        content.setHgap(10);
        content.setVgap(10);
        content.setPadding(new Insets(10));
        content.add(new Label("Nouveau mot de passe"), 0, 0);
        content.add(newPassword, 1, 0);
        content.add(new Label("Confirmation"), 0, 1);
        content.add(confirmation, 1, 1);
        content.add(error, 0, 2, 2, 1);
        dialog.getDialogPane().setContent(content);

        ButtonType changeButton = new ButtonType("Modifier", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(changeButton, ButtonType.CANCEL);
        dialog.getDialogPane().lookupButton(changeButton).addEventFilter(ActionEvent.ACTION, event -> {
            String candidate = newPassword.getText();
            if (candidate.isBlank() || candidate.length() < 6) {
                error.setText("Le mot de passe doit contenir au moins 6 caractères.");
                event.consume();
            } else if (sessionManager.isDefaultAdminPassword(candidate)) {
                error.setText("Choisissez un mot de passe différent du mot de passe initial.");
                event.consume();
            } else if (!candidate.equals(confirmation.getText())) {
                error.setText("Les mots de passe ne correspondent pas.");
                event.consume();
            } else if (!new UtilisateurDAO().updatePassword(sessionManager.getCurrentUserId(), candidate)) {
                error.setText("La mise à jour a échoué. Vérifiez la base de données et réessayez.");
                event.consume();
            } else {
                sessionManager.markDefaultAdminPasswordChanged();
            }
        });

        return dialog.showAndWait().filter(changeButton::equals).isPresent();
    }

    public static void returnToLogin(Stage currentStage, MainController mainController) {
        if (mainController != null) {
            mainController.showClientLogin();
        }
    }
}