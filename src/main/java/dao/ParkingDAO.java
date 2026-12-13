package dao;

import model.Parking;
import utils.DatabaseConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.Map;

public class ParkingDAO {

    public enum TransfertResultat {
        SUCCES, PARKING_INTROUVABLE, PARKING_INACTIF, VEHICULE_INTROUVABLE,
        VEHICULE_EN_COURS_DE_LOCATION, PARKING_COMPLET, ECHEC
    }

    // ===== CRUD =====

    // CREATE - Ajouter un parking
    public boolean create(Parking parking) {
        String sql = "INSERT INTO parking (nom, adresse, capacite, actif) VALUES (?, ?, ?, ?)";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            stmt.setString(1, parking.getNom());
            stmt.setString(2, parking.getAdresse());
            stmt.setInt(3, parking.getCapacite());
            stmt.setBoolean(4, parking.isActif());

            int affectedRows = stmt.executeUpdate();

            if (affectedRows > 0) {
                try (ResultSet rs = stmt.getGeneratedKeys()) {
                    if (rs.next()) {
                        parking.setIdParking(rs.getInt(1));
                    }
                }
                return true;
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    // READ - Récupérer un parking par ID
    public Parking getById(int id) {
        String sql = "SELECT * FROM parking WHERE idParking = ?";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, id);
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return mapResultSetToParking(rs);
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    // READ - Récupérer tous les parkings
    public List<Parking> getAll() {
        List<Parking> parkings = new ArrayList<>();
        String sql = "SELECT * FROM parking ORDER BY nom";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                parkings.add(mapResultSetToParking(rs));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return parkings;
    }

    // READ - Récupérer les parkings actifs
    public List<Parking> getActiveParkings() {
        List<Parking> parkings = new ArrayList<>();
        String sql = "SELECT * FROM parking WHERE actif = TRUE ORDER BY nom";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                parkings.add(mapResultSetToParking(rs));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return parkings;
    }

    // READ - Rechercher des parkings
    public List<Parking> search(String keyword) {
        List<Parking> parkings = new ArrayList<>();
        String sql = "SELECT * FROM parking WHERE nom LIKE ? OR adresse LIKE ?";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            String searchTerm = "%" + keyword + "%";
            stmt.setString(1, searchTerm);
            stmt.setString(2, searchTerm);

            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {
                parkings.add(mapResultSetToParking(rs));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return parkings;
    }

    // UPDATE - Modifier un parking
    public boolean update(Parking parking) {
        String sql = "UPDATE parking SET nom = ?, adresse = ?, capacite = ?, actif = ? WHERE idParking = ?";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, parking.getNom());
            stmt.setString(2, parking.getAdresse());
            stmt.setInt(3, parking.getCapacite());
            stmt.setBoolean(4, parking.isActif());
            stmt.setInt(5, parking.getIdParking());

            int affectedRows = stmt.executeUpdate();
            return affectedRows > 0;

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    // DELETE - Soft delete
    public boolean delete(int id) {
        String sql = "UPDATE parking SET actif = FALSE WHERE idParking = ?";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, id);
            int affectedRows = stmt.executeUpdate();
            return affectedRows > 0;

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    // DELETE - Hard delete
    public boolean deletePermanently(int id) {
        String sql = "DELETE FROM parking WHERE idParking = ?";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, id);
            int affectedRows = stmt.executeUpdate();
            return affectedRows > 0;

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    // ===== MÉTHODES UTILITAIRES =====

    // Vérifier si un nom de parking existe déjà
    public boolean nomExists(String nom) {
        String sql = "SELECT COUNT(*) FROM parking WHERE nom = ?";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, nom);
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return rs.getInt(1) > 0;
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    // Vérifier si un nom de parking existe déjà (sauf pour un ID donné)
    public boolean nomExistsExcept(String nom, int id) {
        String sql = "SELECT COUNT(*) FROM parking WHERE nom = ? AND idParking != ?";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, nom);
            stmt.setInt(2, id);
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return rs.getInt(1) > 0;
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    // Compter le nombre total de parkings
    public int count() {
        String sql = "SELECT COUNT(*) FROM parking";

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

    // Compter le nombre de places disponibles dans un parking
    public int getAvailableSpaces(int parkingId) {
        String sql = "SELECT p.capacite - (SELECT COUNT(*) FROM vehicule v "
                + "WHERE v.idParking = p.idParking AND v.actif = TRUE "
                + "AND NOT EXISTS (SELECT 1 FROM reservation r JOIN contratlocation c "
                + "ON c.idReservation = r.idReservation WHERE r.idVehicule = v.idVehicule "
                + "AND c.statut = 'EN_COURS' AND c.dateDebutEffective <= CURRENT_TIMESTAMP)) AS places_disponibles "
                + "FROM parking p WHERE p.idParking = ? AND p.actif = TRUE";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, parkingId);
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return Math.max(0, rs.getInt("places_disponibles"));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }

    /** Instantané des places libres, en comptant seulement les véhicules physiquement présents. */
    public Map<Integer, Integer> getAvailableSpacesForAll() {
        Map<Integer, Integer> result = new HashMap<>();
        String sql = "SELECT p.idParking, CASE WHEN p.actif = FALSE THEN NULL ELSE "
                + "GREATEST(0, p.capacite - COUNT(v.idVehicule)) END AS places_disponibles "
                + "FROM parking p LEFT JOIN vehicule v ON v.idParking = p.idParking AND v.actif = TRUE "
                + "AND NOT EXISTS (SELECT 1 FROM reservation r JOIN contratlocation c "
                + "ON c.idReservation = r.idReservation WHERE r.idVehicule = v.idVehicule "
                + "AND c.statut = 'EN_COURS' AND c.dateDebutEffective <= CURRENT_TIMESTAMP) "
                + "GROUP BY p.idParking, p.capacite, p.actif";
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                int id = rs.getInt("idParking");
                int places = rs.getInt("places_disponibles");
                result.put(id, rs.wasNull() ? -1 : places);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return result;
    }

    /** Le modèle UML conserve les lieux sous forme de noms; un nom ambigu est refusé. */
    public Parking getActiveUniqueByName(String nom) {
        if (nom == null || nom.isBlank()) return null;
        String sql = "SELECT * FROM parking WHERE actif = TRUE AND LOWER(TRIM(nom)) = LOWER(TRIM(?)) LIMIT 2";
        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, nom.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) return null;
                Parking parking = mapResultSetToParking(rs);
                if (rs.next()) return null;
                return parking;
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return null;
        }
    }

    /** Transfert physique confirmé par l'admin, protégé contre les locations actives et la saturation. */
    public TransfertResultat transfererVehicule(int vehiculeId, int parkingId) {
        String lockVehicle = "SELECT actif FROM vehicule WHERE idVehicule = ? FOR UPDATE";
        String lockParking = "SELECT capacite, actif FROM parking WHERE idParking = ? FOR UPDATE";
        String rented = "SELECT 1 FROM reservation r JOIN contratlocation c ON c.idReservation = r.idReservation "
                + "WHERE r.idVehicule = ? AND c.statut = 'EN_COURS' "
                + "AND c.dateDebutEffective <= CURRENT_TIMESTAMP LIMIT 1";
        String occupancy = "SELECT COUNT(*) AS occupation FROM vehicule v WHERE v.idParking = ? "
                + "AND v.actif = TRUE AND v.idVehicule <> ? AND NOT EXISTS ("
                + "SELECT 1 FROM reservation r JOIN contratlocation c ON c.idReservation = r.idReservation "
                + "WHERE r.idVehicule = v.idVehicule AND c.statut = 'EN_COURS' "
                + "AND c.dateDebutEffective <= CURRENT_TIMESTAMP)";
        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            boolean oldAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement stmt = conn.prepareStatement(lockVehicle)) {
                    stmt.setInt(1, vehiculeId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (!rs.next() || !rs.getBoolean("actif")) { conn.rollback(); return TransfertResultat.VEHICULE_INTROUVABLE; }
                    }
                }
                int capacity;
                try (PreparedStatement stmt = conn.prepareStatement(lockParking)) {
                    stmt.setInt(1, parkingId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (!rs.next()) { conn.rollback(); return TransfertResultat.PARKING_INTROUVABLE; }
                        if (!rs.getBoolean("actif")) { conn.rollback(); return TransfertResultat.PARKING_INACTIF; }
                        capacity = rs.getInt("capacite");
                    }
                }
                try (PreparedStatement stmt = conn.prepareStatement(rented)) {
                    stmt.setInt(1, vehiculeId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (rs.next()) { conn.rollback(); return TransfertResultat.VEHICULE_EN_COURS_DE_LOCATION; }
                    }
                }
                try (PreparedStatement stmt = conn.prepareStatement(occupancy)) {
                    stmt.setInt(1, parkingId);
                    stmt.setInt(2, vehiculeId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (rs.next() && rs.getInt("occupation") >= capacity) {
                            conn.rollback(); return TransfertResultat.PARKING_COMPLET;
                        }
                    }
                }
                try (PreparedStatement stmt = conn.prepareStatement("UPDATE vehicule SET idParking = ? WHERE idVehicule = ? AND actif = TRUE")) {
                    stmt.setInt(1, parkingId);
                    stmt.setInt(2, vehiculeId);
                    if (stmt.executeUpdate() != 1) throw new SQLException("Le transfert du véhicule a échoué.");
                }
                conn.commit();
                return TransfertResultat.SUCCES;
            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            } finally { conn.setAutoCommit(oldAutoCommit); }
        } catch (SQLException | RuntimeException e) {
            e.printStackTrace();
            return TransfertResultat.ECHEC;
        }
    }

    // ===== MÉTHODE DE MAPPAGE =====

    private Parking mapResultSetToParking(ResultSet rs) throws SQLException {
        Parking parking = new Parking();
        parking.setIdParking(rs.getInt("idParking"));
        parking.setNom(rs.getString("nom"));
        parking.setAdresse(rs.getString("adresse"));
        parking.setCapacite(rs.getInt("capacite"));
        parking.setActif(rs.getBoolean("actif"));
        return parking;
    }
}
