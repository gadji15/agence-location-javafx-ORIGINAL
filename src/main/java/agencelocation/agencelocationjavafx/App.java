package agencelocation.agencelocationjavafx;

import Controller.MainController;
import javafx.application.Application;
import javafx.stage.Stage;
import utils.DatabaseConnection;
import utils.SessionManager;

import java.sql.SQLException;

public class App extends Application {

    @Override
    public void start(Stage primaryStage) {
        System.out.println("🚀 Lancement de l'application...");

        try (var connection = DatabaseConnection.getInstance().getConnection()) {
            System.out.println("✅ Connexion à la base de données réussie !");
        } catch (SQLException e) {
            throw new IllegalStateException("Connexion à la base de données impossible.", e);
        }

        // Créer un compte admin par défaut si nécessaire
        SessionManager.getInstance().createDefaultAdmin();

        // Démarrer avec le contrôleur principal (qui gère la navigation)
        MainController mainController = new MainController(primaryStage);
    }

    public static void main(String[] args) {
        launch(args);
    }
}