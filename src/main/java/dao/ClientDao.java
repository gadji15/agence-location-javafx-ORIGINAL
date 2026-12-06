package dao;


import model.Client;
import utils.DatabaseConnection;
import utils.InputValidator;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class ClientDao {

    private static final String NON_ADMIN_CLIENT_PREDICATE =
            "NOT EXISTS (SELECT 1 FROM utilisateur u WHERE u.role = 'ADMIN' "
                    + "AND (u.email = c.email OR u.idClient = c.idClient))";

    public static class EmailDejaUtiliseException extends RuntimeException {
        public EmailDejaUtiliseException() {
            super("Cette adresse email est déjà utilisée.");
        }
    }

    // ===== CRUD =====

    // CREATE - Ajouter un client
    public boolean create(Client client) {
        String sql = "INSERT INTO client "
                + "(nom, prenom, email, telephone, adresse, permisConduire, actif) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            stmt.setString(1, client.getNom());
            stmt.setString(2, client.getPrenom());
            stmt.setString(3, client.getEmail());
            stmt.setString(4, client.getTelephone());
            stmt.setString(5, client.getAdresse());
            stmt.setString(6, client.getPermisConduire());
            stmt.setBoolean(7, client.isActif());

            int affectedRows = stmt.executeUpdate();

            if (affectedRows > 0) {
                try (ResultSet rs = stmt.getGeneratedKeys()) {
                    if (rs.next()) {
                        client.setIdClient(rs.getInt(1));
                    }
                }
                return true;
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    public void createAccount(Client client, String passwordHash) throws SQLException {
        String email = InputValidator.normalizeEmail(client.getEmail());
        String insertClient = "INSERT INTO client "
                + "(nom, prenom, email, telephone, adresse, permisConduire, actif) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        String insertUser = "INSERT INTO utilisateur "
                + "(email, motDePasseHash, role, idClient, actif) VALUES (?, ?, 'CLIENT', ?, TRUE)";

        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            boolean previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                if (emailExists(conn, email)) {
                    throw new EmailDejaUtiliseException();
                }

                int clientId;
                try (PreparedStatement stmt = conn.prepareStatement(insertClient, Statement.RETURN_GENERATED_KEYS)) {
                    stmt.setString(1, client.getNom());
                    stmt.setString(2, client.getPrenom());
                    stmt.setString(3, email);
                    stmt.setString(4, client.getTelephone());
                    stmt.setString(5, client.getAdresse());
                    stmt.setString(6, client.getPermisConduire());
                    stmt.setBoolean(7, client.isActif());
                    stmt.executeUpdate();
                    try (ResultSet keys = stmt.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("La création du client n'a retourné aucun identifiant.");
                        }
                        clientId = keys.getInt(1);
                    }
                }

                try (PreparedStatement stmt = conn.prepareStatement(insertUser)) {
                    stmt.setString(1, email);
                    stmt.setString(2, passwordHash);
                    stmt.setInt(3, clientId);
                    stmt.executeUpdate();
                }

                conn.commit();
                client.setIdClient(clientId);
                client.setEmail(email);
            } catch (SQLException | RuntimeException e) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }
                if (e instanceof SQLException sqlException && sqlException.getErrorCode() == 1062) {
                    throw new EmailDejaUtiliseException();
                }
                throw e;
            } finally {
                conn.setAutoCommit(previousAutoCommit);
            }
        }
    }

    // READ - Récupérer un client par ID
    public Client getById(int id) {
        String sql = "SELECT * FROM client WHERE idClient = ?";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, id);
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return mapResultSetToClient(rs);
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    // READ - Récupérer tous les clients
    public List<Client> getAll() {
        List<Client> clients = new ArrayList<>();
        String sql = "SELECT c.* FROM client c WHERE " + NON_ADMIN_CLIENT_PREDICATE
                + " ORDER BY c.dateInscription DESC";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                clients.add(mapResultSetToClient(rs));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return clients;
    }

    // READ - Récupérer les clients actifs uniquement
    public List<Client> getActiveClients() {
        List<Client> clients = new ArrayList<>();
        String sql = "SELECT c.* FROM client c WHERE c.actif = TRUE AND "
                + NON_ADMIN_CLIENT_PREDICATE + " ORDER BY c.dateInscription DESC";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                clients.add(mapResultSetToClient(rs));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return clients;
    }

    // READ - Rechercher des clients par nom ou email
    public List<Client> search(String keyword) {
        List<Client> clients = new ArrayList<>();
        String sql = "SELECT c.* FROM client c WHERE "
                + "(c.nom LIKE ? OR c.prenom LIKE ? OR c.email LIKE ? OR c.telephone LIKE ?) AND "
                + NON_ADMIN_CLIENT_PREDICATE;

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            String searchTerm = "%" + keyword + "%";
            stmt.setString(1, searchTerm);
            stmt.setString(2, searchTerm);
            stmt.setString(3, searchTerm);
            stmt.setString(4, searchTerm);

            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {
                clients.add(mapResultSetToClient(rs));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return clients;
    }

    // UPDATE - Modifier un client
    public boolean update(Client client) {
        String sql = "UPDATE client SET nom = ?, prenom = ?, email = ?, "
                + "telephone = ?, adresse = ?, permisConduire = ?, "
                + "actif = ? WHERE idClient = ?";
        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            boolean previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                if (emailExistsExcept(conn, client.getEmail(), client.getIdClient())) {
                    conn.rollback();
                    return false;
                }

                int affectedRows;
                try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setString(1, client.getNom());
                    stmt.setString(2, client.getPrenom());
                    stmt.setString(3, InputValidator.normalizeEmail(client.getEmail()));
                    stmt.setString(4, client.getTelephone());
                    stmt.setString(5, client.getAdresse());
                    stmt.setString(6, client.getPermisConduire());
                    stmt.setBoolean(7, client.isActif());
                    stmt.setInt(8, client.getIdClient());
                    affectedRows = stmt.executeUpdate();
                }
                if (affectedRows == 0) {
                    conn.rollback();
                    return false;
                }

                try (PreparedStatement stmt = conn.prepareStatement(
                        "UPDATE utilisateur SET email = ?, "
                                + "actif = CASE WHEN role = 'CLIENT' THEN ? ELSE actif END "
                                + "WHERE idClient = ?")) {
                    stmt.setString(1, InputValidator.normalizeEmail(client.getEmail()));
                    stmt.setBoolean(2, client.isActif());
                    stmt.setInt(3, client.getIdClient());
                    stmt.executeUpdate();
                }

                conn.commit();
                return true;
            } catch (SQLException e) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }
                e.printStackTrace();
                return false;
            } finally {
                conn.setAutoCommit(previousAutoCommit);
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    // DELETE - Supprimer un client (soft delete)
    public boolean delete(int id) {
        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            boolean previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try (PreparedStatement clientStmt = conn.prepareStatement(
                         "UPDATE client SET actif = FALSE WHERE idClient = ?");
                 PreparedStatement userStmt = conn.prepareStatement(
                         "UPDATE utilisateur SET actif = FALSE WHERE idClient = ? AND role = 'CLIENT'")) {
                clientStmt.setInt(1, id);
                int affectedRows = clientStmt.executeUpdate();
                if (affectedRows == 0) {
                    conn.rollback();
                    return false;
                }
                userStmt.setInt(1, id);
                userStmt.executeUpdate();
                conn.commit();
                return true;
            } catch (SQLException e) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }
                e.printStackTrace();
                return false;
            } finally {
                conn.setAutoCommit(previousAutoCommit);
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    // DELETE - Supprimer définitivement un client (hard delete)
    public boolean deletePermanently(int id) {
        String sql = "DELETE FROM client WHERE idClient = ? " +
                "AND NOT EXISTS (SELECT 1 FROM reservation WHERE idClient = ?) " +
                "AND NOT EXISTS (SELECT 1 FROM sanction WHERE idClient = ?) " +
                "AND NOT EXISTS (SELECT 1 FROM utilisateur WHERE idClient = ?)";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, id);
            stmt.setInt(2, id);
            stmt.setInt(3, id);
            stmt.setInt(4, id);
            int affectedRows = stmt.executeUpdate();
            return affectedRows > 0;

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    // ===== MÉTHODES UTILITAIRES =====

    // Vérifier si un email existe déjà
    public boolean emailExists(String email) {
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "SELECT 1 FROM client WHERE email = ? "
                             + "UNION ALL SELECT 1 FROM utilisateur WHERE email = ? LIMIT 1")) {
            String normalizedEmail = InputValidator.normalizeEmail(email);
            stmt.setString(1, normalizedEmail);
            stmt.setString(2, normalizedEmail);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    // Vérifier si un email existe déjà (sauf pour un ID donné)
    public boolean emailExistsExcept(String email, int id) {
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "SELECT 1 FROM client WHERE email = ? AND idClient <> ? "
                             + "UNION ALL SELECT 1 FROM utilisateur "
                             + "WHERE email = ? AND (idClient IS NULL OR idClient <> ?) "
                             + "LIMIT 1")) {
            String normalizedEmail = InputValidator.normalizeEmail(email);
            stmt.setString(1, normalizedEmail);
            stmt.setInt(2, id);
            stmt.setString(3, normalizedEmail);
            stmt.setInt(4, id);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    private boolean emailExists(Connection conn, String email) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(
                "SELECT 1 FROM client WHERE email = ? "
                        + "UNION ALL SELECT 1 FROM utilisateur WHERE email = ? LIMIT 1")) {
            stmt.setString(1, email);
            stmt.setString(2, email);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    private boolean emailExistsExcept(Connection conn, String email, int id) throws SQLException {
        try (PreparedStatement stmt = conn.prepareStatement(
                "SELECT 1 FROM client WHERE email = ? AND idClient <> ? "
                        + "UNION ALL SELECT 1 FROM utilisateur "
                        + "WHERE email = ? AND (idClient IS NULL OR idClient <> ?) "
                        + "LIMIT 1")) {
            String normalizedEmail = InputValidator.normalizeEmail(email);
            stmt.setString(1, normalizedEmail);
            stmt.setInt(2, id);
            stmt.setString(3, normalizedEmail);
            stmt.setInt(4, id);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    // Compter le nombre total de clients
    public int count() {
        String sql = "SELECT COUNT(*) FROM client c WHERE " + NON_ADMIN_CLIENT_PREDICATE;

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            if (rs.next()) {
                return rs.getInt(1);
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }

    // ===== MÉTHODE DE MAPPAGE =====

    private Client mapResultSetToClient(ResultSet rs) throws SQLException {
        Client client = new Client();
        client.setIdClient(rs.getInt("idClient"));
        client.setNom(rs.getString("nom"));
        client.setPrenom(rs.getString("prenom"));
        client.setEmail(rs.getString("email"));
        client.setTelephone(rs.getString("telephone"));
        client.setAdresse(rs.getString("adresse"));
        client.setPermisConduire(rs.getString("permisConduire"));

        Timestamp timestamp = rs.getTimestamp("dateInscription");
        if (timestamp != null) {
            client.setDateInscription(timestamp.toLocalDateTime());
        }

        client.setActif(rs.getBoolean("actif"));
        return client;
    }
}
