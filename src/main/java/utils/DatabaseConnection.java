package utils;


import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DatabaseConnection {

    private static final DatabaseConnection INSTANCE = new DatabaseConnection();

    // Configuration de la base de données
    // Valeurs par défaut adaptées à XAMPP ; surchargeables via les variables
    // d'environnement DB_URL, DB_USER et DB_PASSWORD (ex. pour Docker).
    private static final String URL = config("DB_URL", "jdbc:mysql://localhost:3306/agence_location");
    private static final String USER = config("DB_USER", "root");
    private static final String PASSWORD = config("DB_PASSWORD", ""); // Sous XAMPP, le mot de passe est vide par défaut

    private static String config(String key, String defaultValue) {
        String value = System.getenv(key);
        return (value != null && !value.isBlank()) ? value : defaultValue;
    }

    // Singleton de configuration ; chaque opération reçoit sa propre connexion JDBC.
    private DatabaseConnection() {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("Driver MySQL non trouvé.", e);
        }
    }

    public static DatabaseConnection getInstance() {
        return INSTANCE;
    }

    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }

    public boolean testConnection() {
        try (Connection ignored = getConnection()) {
            return true;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }
}