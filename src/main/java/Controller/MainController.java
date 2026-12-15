package Controller;

import javafx.stage.Stage;
import view.ClientRegisterView;
import view.LoginView;

public class MainController {

    private Stage primaryStage;
    private LoginView loginView;
    private LoginController loginController;
    private ClientRegisterView clientRegisterView;
    private ClientRegisterController clientRegisterController;

    private double windowWidth;
    private double windowHeight;
    private double windowX;
    private double windowY;
    private boolean isMaximized;
    private boolean isFullScreen;

    public MainController(Stage primaryStage) {
        this.primaryStage = primaryStage;
        System.out.println("🚀 MainController initialisé");

        setupWindowListeners();
        showLogin();
    }

    private void setupWindowListeners() {
        primaryStage.widthProperty().addListener((obs, oldVal, newVal) -> {
            windowWidth = newVal.doubleValue();
        });

        primaryStage.heightProperty().addListener((obs, oldVal, newVal) -> {
            windowHeight = newVal.doubleValue();
        });

        primaryStage.xProperty().addListener((obs, oldVal, newVal) -> {
            windowX = newVal.doubleValue();
        });

        primaryStage.yProperty().addListener((obs, oldVal, newVal) -> {
            windowY = newVal.doubleValue();
        });

        primaryStage.maximizedProperty().addListener((obs, oldVal, newVal) -> {
            isMaximized = newVal;
        });

        primaryStage.fullScreenProperty().addListener((obs, oldVal, newVal) -> {
            isFullScreen = newVal;
        });

        System.out.println("👂 Écouteurs de fenêtre installés");
    }

    private void saveWindowState() {
        windowWidth = primaryStage.getWidth();
        windowHeight = primaryStage.getHeight();
        windowX = primaryStage.getX();
        windowY = primaryStage.getY();
        isMaximized = primaryStage.isMaximized();
        isFullScreen = primaryStage.isFullScreen();
    }

    private void restoreWindowState() {
        if (isFullScreen) {
            primaryStage.setFullScreen(true);
        } else if (isMaximized) {
            primaryStage.setMaximized(true);
        } else {
            primaryStage.setWidth(windowWidth);
            primaryStage.setHeight(windowHeight);
            primaryStage.setX(windowX);
            primaryStage.setY(windowY);
        }
    }

    // ===== AFFICHER L'UNIQUE ÉCRAN DE CONNEXION =====
    public void showLogin() {
        saveWindowState();

        if (loginView == null) {
            loginView = new LoginView(primaryStage);
            loginController = new LoginController(loginView, this);
        }

        loginController.reset();
        loginView.clearFields();

        primaryStage.setScene(loginView.getScene());
        primaryStage.setTitle("Agence de Location - Connexion");
        restoreWindowState();
        primaryStage.show();
    }

    // ===== AFFICHER L'INSCRIPTION CLIENT AVEC NETTOYAGE =====
    public void showClientRegister() {
        System.out.println("📝 showClientRegister() appelée");
        saveWindowState();

        if (clientRegisterView == null) {
            System.out.println("   Création de ClientRegisterView");
            clientRegisterView = new ClientRegisterView(primaryStage);
            clientRegisterController = new ClientRegisterController(clientRegisterView, this);
        }

        // ===== NETTOYER LES CHAMPS =====
        clientRegisterView.clearFields();

        primaryStage.setScene(clientRegisterView.getScene());
        primaryStage.setTitle("Agence de Location - Inscription Client");
        restoreWindowState();
        primaryStage.show();
    }

}
