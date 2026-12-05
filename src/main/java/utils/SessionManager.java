package utils;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.event.EventHandler;
import javafx.scene.Scene;
import javafx.scene.input.InputEvent;
import javafx.util.Duration;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

public class SessionManager {
    private static final int INACTIVITY_MINUTES = 60;
    private static final String DEFAULT_ADMIN_PASSWORD = "admin123";

    private static SessionManager instance;
    private final Map<String, Object> sessionData = new HashMap<>();
    private final Map<Integer, LoginAttemptPolicy.State> loginAttemptStates = new HashMap<>();
    private boolean isLoggedIn;
    private String currentUserEmail;
    private String currentUserRole;
    private Integer currentUserId;
    private Integer currentClientId;
    private LocalDateTime loginTime;
    private LocalDateTime lastActivity;
    private Timeline inactivityMonitor;
    private Scene monitoredScene;
    private EventHandler<InputEvent> activityHandler;

    private SessionManager() {}

    public static SessionManager getInstance() {
        if (instance == null) {
            instance = new SessionManager();
        }
        return instance;
    }

    public synchronized boolean authenticate(String email, String password) {
        clearSession();
        if (email == null || password == null) {
            return false;
        }

        String sql = "SELECT u.idUtilisateur, u.email, u.role, u.idClient, u.motDePasseHash, u.actif, "
                + "c.idClient AS linkedClientId, c.actif AS clientActif "
                + "FROM utilisateur u LEFT JOIN client c ON u.idClient = c.idClient "
                + "WHERE u.email = ?";
        LocalDateTime now = LocalDateTime.now();

        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            boolean previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                int userId;
                String authenticatedEmail;
                String role;
                String storedPassword;
                Integer linkedClientId = null;
                boolean clientActive = false;
                boolean accountActive;

                try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setString(1, InputValidator.normalizeEmail(email));
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return false;
                        }
                        userId = rs.getInt("idUtilisateur");
                        authenticatedEmail = rs.getString("email");
                        role = rs.getString("role");
                        storedPassword = rs.getString("motDePasseHash");
                        accountActive = rs.getBoolean("actif");

                        int clientId = rs.getInt("linkedClientId");
                        if (!rs.wasNull()) {
                            linkedClientId = clientId;
                        }
                        clientActive = rs.getBoolean("clientActif");
                    }
                }

                LoginAttemptPolicy.State loginState = loginAttemptStates.getOrDefault(
                        userId, new LoginAttemptPolicy.State(0, null));
                if (!accountActive || LoginAttemptPolicy.isLocked(loginState, now)) {
                    conn.rollback();
                    return false;
                }
                if ("CLIENT".equals(role) && (linkedClientId == null || !clientActive)) {
                    conn.rollback();
                    return false;
                }

                if (!PasswordUtil.matches(password, storedPassword)) {
                    LoginAttemptPolicy.State nextState = LoginAttemptPolicy.recordFailure(loginState, now);
                    conn.commit();
                    loginAttemptStates.put(userId, nextState);
                    return false;
                }

                String passwordToStore = PasswordUtil.needsRehash(storedPassword)
                        ? PasswordUtil.hash(password) : storedPassword;
                try (PreparedStatement update = conn.prepareStatement(
                        "UPDATE utilisateur SET motDePasseHash = ?, dernierAcces = NOW() "
                                + "WHERE idUtilisateur = ?")) {
                    update.setString(1, passwordToStore);
                    update.setInt(2, userId);
                    if (update.executeUpdate() != 1) {
                        throw new SQLException("Le compte utilisateur n'a pas pu être mis à jour.");
                    }
                }
                conn.commit();
                loginAttemptStates.remove(userId);

                currentUserId = userId;
                currentUserEmail = authenticatedEmail;
                currentUserRole = role;
                currentClientId = linkedClientId;
                loginTime = now;
                lastActivity = now;
                isLoggedIn = true;
                return true;
            } catch (SQLException | RuntimeException e) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }
                throw e;
            } finally {
                conn.setAutoCommit(previousAutoCommit);
            }
        } catch (SQLException e) {
            System.err.println("Échec de l'authentification en base de données.");
            e.printStackTrace();
            return false;
        }
    }

    public boolean isLoggedIn() {
        return isLoggedIn;
    }

    public String getCurrentUserEmail() {
        return currentUserEmail;
    }

    public void setCurrentUserEmail(String email) {
        if (!isClient()) {
            throw new IllegalStateException("Seul un client connecté peut modifier son adresse de connexion.");
        }
        currentUserEmail = InputValidator.normalizeEmail(email);
    }

    public String getCurrentUserRole() {
        return currentUserRole;
    }

    public Integer getCurrentUserId() {
        return currentUserId;
    }

    public Integer getCurrentClientId() {
        return currentClientId;
    }

    public LocalDateTime getLoginTime() {
        return loginTime;
    }

    public boolean isAdmin() {
        return isLoggedIn && "ADMIN".equals(currentUserRole);
    }

    public boolean isClient() {
        return isLoggedIn && "CLIENT".equals(currentUserRole) && currentClientId != null;
    }

    public void startInactivityMonitor(Scene scene, Runnable onTimeout) {
        stopInactivityMonitor();
        if (!isLoggedIn || scene == null || onTimeout == null) {
            throw new IllegalStateException("Une session active et une scène sont requises.");
        }

        lastActivity = LocalDateTime.now();
        monitoredScene = scene;
        activityHandler = event -> lastActivity = LocalDateTime.now();
        monitoredScene.addEventFilter(InputEvent.ANY, activityHandler);
        inactivityMonitor = new Timeline(new KeyFrame(Duration.seconds(30), event -> {
            if (isLoggedIn && lastActivity.plusMinutes(INACTIVITY_MINUTES).isBefore(LocalDateTime.now())) {
                logout();
                onTimeout.run();
            }
        }));
        inactivityMonitor.setCycleCount(Animation.INDEFINITE);
        inactivityMonitor.play();
    }

    private void stopInactivityMonitor() {
        if (inactivityMonitor != null) {
            inactivityMonitor.stop();
            inactivityMonitor = null;
        }
        if (monitoredScene != null && activityHandler != null) {
            monitoredScene.removeEventFilter(InputEvent.ANY, activityHandler);
        }
        monitoredScene = null;
        activityHandler = null;
    }

    public void setAttribute(String key, Object value) {
        sessionData.put(key, value);
    }

    public Object getAttribute(String key) {
        return sessionData.get(key);
    }

    public void removeAttribute(String key) {
        sessionData.remove(key);
    }

    public void clearSession() {
        stopInactivityMonitor();
        sessionData.clear();
        isLoggedIn = false;
        currentUserEmail = null;
        currentUserRole = null;
        currentUserId = null;
        currentClientId = null;
        loginTime = null;
        lastActivity = null;
    }

    public void logout() {
        clearSession();
    }

    public void createDefaultAdmin() {
        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            boolean previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement check = conn.prepareStatement(
                        "SELECT 1 FROM utilisateur WHERE role = 'ADMIN' LIMIT 1");
                     ResultSet rs = check.executeQuery()) {
                    if (rs.next()) {
                        conn.commit();
                        return;
                    }
                }

                String email = "admin@agence.com";
                try (PreparedStatement check = conn.prepareStatement(
                        "SELECT 1 FROM utilisateur WHERE email = ? LIMIT 1")) {
                    check.setString(1, email);
                    try (ResultSet rs = check.executeQuery()) {
                        if (rs.next()) {
                            throw new SQLException("L'adresse admin@agence.com est déjà associée à un compte.");
                        }
                    }
                }

                Integer clientId = null;
                try (PreparedStatement findClient = conn.prepareStatement(
                        "SELECT idClient FROM client WHERE email = ? FOR UPDATE")) {
                    findClient.setString(1, email);
                    try (ResultSet rs = findClient.executeQuery()) {
                        if (rs.next()) {
                            clientId = rs.getInt("idClient");
                        }
                    }
                }
                if (clientId == null) {
                    try (PreparedStatement insertClient = conn.prepareStatement(
                            "INSERT INTO client (nom, prenom, email, telephone, adresse, actif) "
                                    + "VALUES ('Admin', 'System', ?, '0102030405', 'Agence principale', TRUE)",
                            java.sql.Statement.RETURN_GENERATED_KEYS)) {
                        insertClient.setString(1, email);
                        insertClient.executeUpdate();
                        try (ResultSet keys = insertClient.getGeneratedKeys()) {
                            if (!keys.next()) {
                                throw new SQLException("La création du profil administrateur a échoué.");
                            }
                            clientId = keys.getInt(1);
                        }
                    }
                }

                try (PreparedStatement insertUser = conn.prepareStatement(
                        "INSERT INTO utilisateur (email, motDePasseHash, role, idClient, actif) "
                                + "VALUES (?, ?, 'ADMIN', ?, TRUE)")) {
                    insertUser.setString(1, email);
                    insertUser.setString(2, PasswordUtil.hash(DEFAULT_ADMIN_PASSWORD));
                    insertUser.setInt(3, clientId);
                    insertUser.executeUpdate();
                }
                conn.commit();
            } catch (SQLException | RuntimeException e) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }
                throw e;
            } finally {
                conn.setAutoCommit(previousAutoCommit);
            }
        } catch (SQLException e) {
            System.err.println("Impossible de créer le compte administrateur initial.");
            e.printStackTrace();
        }
    }

    public void setCurrentUserFullName(String fullName) {
        sessionData.put("userFullName", fullName);
    }

    public String getCurrentUserFullName() {
        if (sessionData.containsKey("userFullName")) {
            return (String) sessionData.get("userFullName");
        }
        if (currentUserId == null) {
            return "Utilisateur";
        }

        String sql = "SELECT c.nom, c.prenom FROM client c "
                + "INNER JOIN utilisateur u ON u.idClient = c.idClient WHERE u.idUtilisateur = ?";
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, currentUserId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    String fullName = rs.getString("prenom") + " " + rs.getString("nom");
                    sessionData.put("userFullName", fullName);
                    return fullName;
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return "Utilisateur";
    }

    public String getCurrentClientFullName() {
        if (currentClientId == null) {
            return "Client";
        }

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "SELECT nom, prenom FROM client WHERE idClient = ?")) {
            stmt.setInt(1, currentClientId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("prenom") + " " + rs.getString("nom");
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return "Client";
    }
}
