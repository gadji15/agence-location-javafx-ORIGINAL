package dao;


import model.Reservation;
import utils.DatabaseConnection;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class ReservationDAO {
    public enum ValidationResult {
        VALIDEE,
        DEJA_TRAITEE,
        VEHICULE_INACTIF,
        VEHICULE_NON_RESERVABLE,
        VEHICULE_INDISPONIBLE,
        LIEU_PRISE_EN_CHARGE_INCOHERENT,
        ECHEC
    }

    public enum ChoixRetourResult { SUCCES, CONTRAT_INTROUVABLE, CONTRAT_CLOTURE, PARKING_INTROUVABLE, PARKING_INACTIF, PARKING_COMPLET, ECHEC }

    private static final String SELECT_RESERVATIONS_AVEC_AFFICHAGE =
            "SELECT r.*, CONCAT_WS(' ', c.prenom, c.nom) AS nomClientAffichage, " +
            "CONCAT_WS(' ', v.marque, v.modele) AS vehiculeAffichage, " +
            "v.immatriculation AS immatriculationAffichage " +
            "FROM reservation r " +
            "LEFT JOIN client c ON c.idClient = r.idClient " +
            "LEFT JOIN vehicule v ON v.idVehicule = r.idVehicule ";

    // ===== CRUD =====

    public boolean create(Reservation reservation) {
        String sql = "INSERT INTO reservation (idClient, idVehicule, dateDebut, dateFin, " +
                "statut, lieuPriseEnCharge, lieuRetour) VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            stmt.setInt(1, reservation.getIdClient());
            stmt.setInt(2, reservation.getIdVehicule());
            stmt.setTimestamp(3, Timestamp.valueOf(reservation.getDateDebut()));
            stmt.setTimestamp(4, Timestamp.valueOf(reservation.getDateFin()));
            stmt.setString(5, reservation.getStatut());
            stmt.setString(6, reservation.getLieuPriseEnCharge());
            stmt.setString(7, reservation.getLieuRetour());

            int affectedRows = stmt.executeUpdate();

            if (affectedRows > 0) {
                try (ResultSet rs = stmt.getGeneratedKeys()) {
                    if (rs.next()) {
                        reservation.setIdReservation(rs.getInt(1));
                    }
                }
                return true;
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    /** Crée une demande client après avoir revérifié l'état et le créneau sous verrou. */
    public ValidationResult creerEnAttenteSiDisponible(Reservation reservation) {
        if (reservation == null || reservation.getDateDebut() == null || reservation.getDateFin() == null
                || !reservation.getDateFin().isAfter(reservation.getDateDebut())) {
            return ValidationResult.ECHEC;
        }

        String vehicleSql = "SELECT actif, statut, idParking FROM vehicule WHERE idVehicule = ? FOR UPDATE";
        String overlapSql = "SELECT 1 FROM reservation WHERE idVehicule = ? "
                + "AND statut NOT IN ('REFUSEE', 'ANNULEE') AND dateDebut <= ? AND dateFin >= ? LIMIT 1";
        String insertSql = "INSERT INTO reservation (idClient, idVehicule, dateDebut, dateFin, "
                + "statut, lieuPriseEnCharge, lieuRetour) VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            boolean previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement stmt = conn.prepareStatement(vehicleSql)) {
                    stmt.setInt(1, reservation.getIdVehicule());
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (!rs.next() || !rs.getBoolean("actif")) {
                            conn.rollback();
                            return ValidationResult.VEHICULE_INACTIF;
                        }
                        String statut = rs.getString("statut");
                        if (!"DISPONIBLE".equals(statut) && !"RESERVE".equals(statut)
                                && !"LOUE".equals(statut)) {
                            conn.rollback();
                            return ValidationResult.VEHICULE_NON_RESERVABLE;
                        }
                        int lieuParkingId = resolveActiveParkingId(conn, reservation.getLieuPriseEnCharge());
                        int currentParkingId = rs.getInt("idParking");
                        if (lieuParkingId <= 0 || rs.wasNull() || lieuParkingId != currentParkingId) {
                            conn.rollback();
                            return ValidationResult.LIEU_PRISE_EN_CHARGE_INCOHERENT;
                        }
                    }
                }

                try (PreparedStatement stmt = conn.prepareStatement(overlapSql)) {
                    stmt.setInt(1, reservation.getIdVehicule());
                    stmt.setTimestamp(2, Timestamp.valueOf(reservation.getDateFin()));
                    stmt.setTimestamp(3, Timestamp.valueOf(reservation.getDateDebut()));
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (rs.next()) {
                            conn.rollback();
                            return ValidationResult.VEHICULE_INDISPONIBLE;
                        }
                    }
                }

                try (PreparedStatement stmt = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
                    stmt.setInt(1, reservation.getIdClient());
                    stmt.setInt(2, reservation.getIdVehicule());
                    stmt.setTimestamp(3, Timestamp.valueOf(reservation.getDateDebut()));
                    stmt.setTimestamp(4, Timestamp.valueOf(reservation.getDateFin()));
                    stmt.setString(5, Reservation.STATUT_EN_ATTENTE);
                    stmt.setString(6, reservation.getLieuPriseEnCharge());
                    stmt.setString(7, reservation.getLieuRetour());
                    if (stmt.executeUpdate() != 1) {
                        throw new SQLException("La demande de réservation n'a pas été créée.");
                    }
                    try (ResultSet keys = stmt.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("L'identifiant de la réservation n'a pas été généré.");
                        }
                        reservation.setIdReservation(keys.getInt(1));
                    }
                }

                conn.commit();
                reservation.setStatut(Reservation.STATUT_EN_ATTENTE);
                return ValidationResult.VALIDEE;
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
        } catch (SQLException | RuntimeException e) {
            e.printStackTrace();
            return ValidationResult.ECHEC;
        }
    }

    public Reservation getById(int id) {
        String sql = "SELECT * FROM reservation WHERE idReservation = ?";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, id);
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return mapResultSetToReservation(rs);
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public List<Reservation> getAll() {
        List<Reservation> reservations = new ArrayList<>();
        String sql = SELECT_RESERVATIONS_AVEC_AFFICHAGE + "ORDER BY r.dateDemande DESC";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                reservations.add(mapResultSetToReservationAvecAffichage(rs));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return reservations;
    }

    public List<Reservation> getByClient(int clientId) {
        List<Reservation> reservations = new ArrayList<>();
        String sql = SELECT_RESERVATIONS_AVEC_AFFICHAGE + "WHERE r.idClient = ? ORDER BY r.dateDemande DESC";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, clientId);
            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {
                reservations.add(mapResultSetToReservationAvecAffichage(rs));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return reservations;
    }

    public List<Reservation> getByVehicule(int vehiculeId) {
        List<Reservation> reservations = new ArrayList<>();
        String sql = SELECT_RESERVATIONS_AVEC_AFFICHAGE + "WHERE r.idVehicule = ? ORDER BY r.dateDemande DESC";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, vehiculeId);
            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {
                reservations.add(mapResultSetToReservationAvecAffichage(rs));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return reservations;
    }

    public List<Reservation> getByStatut(String statut) {
        List<Reservation> reservations = new ArrayList<>();
        String sql = SELECT_RESERVATIONS_AVEC_AFFICHAGE + "WHERE r.statut = ? ORDER BY r.dateDemande DESC";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, statut);
            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {
                reservations.add(mapResultSetToReservationAvecAffichage(rs));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return reservations;
    }

    public List<Reservation> search(String keyword) {
        List<Reservation> reservations = new ArrayList<>();
        String sql = SELECT_RESERVATIONS_AVEC_AFFICHAGE +
                "WHERE c.nom LIKE ? OR c.prenom LIKE ? OR v.marque LIKE ? " +
                "OR v.modele LIKE ? OR v.immatriculation LIKE ?";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            String searchTerm = "%" + keyword + "%";
            stmt.setString(1, searchTerm);
            stmt.setString(2, searchTerm);
            stmt.setString(3, searchTerm);
            stmt.setString(4, searchTerm);
            stmt.setString(5, searchTerm);

            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {
                reservations.add(mapResultSetToReservationAvecAffichage(rs));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return reservations;
    }

    public boolean update(Reservation reservation) {
        String sql = "UPDATE reservation SET idClient = ?, idVehicule = ?, dateDebut = ?, dateFin = ?, " +
                "statut = ?, lieuPriseEnCharge = ?, lieuRetour = ? WHERE idReservation = ?";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, reservation.getIdClient());
            stmt.setInt(2, reservation.getIdVehicule());
            stmt.setTimestamp(3, Timestamp.valueOf(reservation.getDateDebut()));
            stmt.setTimestamp(4, Timestamp.valueOf(reservation.getDateFin()));
            stmt.setString(5, reservation.getStatut());
            stmt.setString(6, reservation.getLieuPriseEnCharge());
            stmt.setString(7, reservation.getLieuRetour());
            stmt.setInt(8, reservation.getIdReservation());

            int affectedRows = stmt.executeUpdate();
            return affectedRows > 0;

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    /** Le client choisit un parking de retour actif; seul le nom est persiste, conformément au modèle existant. */
    public ChoixRetourResult choisirParkingRetourClient(int contratId, int clientId, int parkingId) {
        String contractSql = "SELECT c.statut, r.idReservation, r.idVehicule "
                + "FROM contratlocation c JOIN reservation r ON r.idReservation = c.idReservation "
                + "JOIN vehicule v ON v.idVehicule = r.idVehicule "
                + "WHERE c.idContrat = ? AND r.idClient = ? FOR UPDATE";
        String parkingSql = "SELECT nom, capacite, actif FROM parking WHERE idParking = ? FOR UPDATE";
        String occupancySql = "SELECT COUNT(*) AS occupation FROM vehicule v WHERE v.idParking = ? "
                + "AND v.actif = TRUE AND v.idVehicule <> ? AND NOT EXISTS ("
                + "SELECT 1 FROM reservation r JOIN contratlocation c ON c.idReservation = r.idReservation "
                + "WHERE r.idVehicule = v.idVehicule AND c.statut = 'EN_COURS' "
                + "AND c.dateDebutEffective <= CURRENT_TIMESTAMP)";
        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            boolean oldAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                int reservationId;
                int vehiculeId;
                String statutContrat;
                try (PreparedStatement stmt = conn.prepareStatement(contractSql)) {
                    stmt.setInt(1, contratId);
                    stmt.setInt(2, clientId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (!rs.next()) { conn.rollback(); return ChoixRetourResult.CONTRAT_INTROUVABLE; }
                        statutContrat = rs.getString("statut");
                        reservationId = rs.getInt("idReservation");
                        vehiculeId = rs.getInt("idVehicule");
                    }
                }
                if (!model.Contrat.STATUT_EN_COURS.equals(statutContrat)) {
                    conn.rollback();
                    return ChoixRetourResult.CONTRAT_CLOTURE;
                }
                String nomParking;
                int capacite;
                try (PreparedStatement stmt = conn.prepareStatement(parkingSql)) {
                    stmt.setInt(1, parkingId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (!rs.next()) { conn.rollback(); return ChoixRetourResult.PARKING_INTROUVABLE; }
                        if (!rs.getBoolean("actif")) { conn.rollback(); return ChoixRetourResult.PARKING_INACTIF; }
                        nomParking = rs.getString("nom");
                        capacite = rs.getInt("capacite");
                    }
                }
                try (PreparedStatement stmt = conn.prepareStatement(occupancySql)) {
                    stmt.setInt(1, parkingId);
                    stmt.setInt(2, vehiculeId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (rs.next() && rs.getInt("occupation") >= capacite) {
                            conn.rollback();
                            return ChoixRetourResult.PARKING_COMPLET;
                        }
                    }
                }
                try (PreparedStatement stmt = conn.prepareStatement(
                        "UPDATE reservation SET lieuRetour = ? WHERE idReservation = ? AND idClient = ?")) {
                    stmt.setString(1, nomParking);
                    stmt.setInt(2, reservationId);
                    stmt.setInt(3, clientId);
                    if (stmt.executeUpdate() != 1) throw new SQLException("Le lieu de retour n'a pas été enregistré.");
                }
                conn.commit();
                return ChoixRetourResult.SUCCES;
            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            } finally { conn.setAutoCommit(oldAutoCommit); }
        } catch (SQLException | RuntimeException e) {
            e.printStackTrace();
            return ChoixRetourResult.ECHEC;
        }
    }

    public boolean updateStatut(int reservationId, String statut) {
        String sql = "UPDATE reservation SET statut = ? WHERE idReservation = ?";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, statut);
            stmt.setInt(2, reservationId);

            int affectedRows = stmt.executeUpdate();
            return affectedRows > 0;

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    /** Valide une demande, réserve le véhicule et crée son contrat dans une seule transaction. */
    public ValidationResult validerAvecContrat(int reservationId) {
        String reservationSql = "SELECT idVehicule, dateDebut, dateFin, statut, lieuPriseEnCharge FROM reservation "
                + "WHERE idReservation = ? FOR UPDATE";
        String vehicleSql = "SELECT prixJournalier, actif, statut, idParking FROM vehicule WHERE idVehicule = ? FOR UPDATE";
        String overlapSql = "SELECT 1 FROM reservation WHERE idVehicule = ? AND idReservation <> ? "
                + "AND statut NOT IN ('REFUSEE', 'ANNULEE') AND dateDebut <= ? AND dateFin >= ? LIMIT 1";
        String updateReservationSql = "UPDATE reservation SET statut = ? "
                + "WHERE idReservation = ? AND statut = ?";
        String updateVehicleSql = "UPDATE vehicule SET statut = 'RESERVE' WHERE idVehicule = ?";
        String contractSql = "INSERT INTO contratlocation (idReservation, dateSignature, dateDebutEffective, "
                + "dateFinEffective, etatRetour, kilometrageFinal, montantTotal, montantProvisoire, statut, "
                + "nombreJours, prixJournalier, sousTotal, fraisRetourDiffere, fraisCarburant, "
                + "fraisRetard, fraisDegradation, remise) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            boolean previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                int vehiculeId;
                LocalDateTime dateDebut;
                LocalDateTime dateFin;
                String lieuPriseEnCharge;
                try (PreparedStatement stmt = conn.prepareStatement(reservationSql)) {
                    stmt.setInt(1, reservationId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (!rs.next() || !Reservation.STATUT_EN_ATTENTE.equals(rs.getString("statut"))) {
                            conn.rollback();
                            return ValidationResult.DEJA_TRAITEE;
                        }
                        vehiculeId = rs.getInt("idVehicule");
                        dateDebut = rs.getTimestamp("dateDebut").toLocalDateTime();
                        dateFin = rs.getTimestamp("dateFin").toLocalDateTime();
                        lieuPriseEnCharge = rs.getString("lieuPriseEnCharge");
                    }
                }

                double prixJournalier;
                try (PreparedStatement stmt = conn.prepareStatement(vehicleSql)) {
                    stmt.setInt(1, vehiculeId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (!rs.next() || !rs.getBoolean("actif")) {
                            conn.rollback();
                            return ValidationResult.VEHICULE_INACTIF;
                        }
                        String statut = rs.getString("statut");
                        if (!"DISPONIBLE".equals(statut) && !"RESERVE".equals(statut)
                                && !"LOUE".equals(statut)) {
                            conn.rollback();
                            return ValidationResult.VEHICULE_NON_RESERVABLE;
                        }
                        prixJournalier = rs.getDouble("prixJournalier");
                        int currentParkingId = rs.getInt("idParking");
                        if (rs.wasNull() || resolveActiveParkingId(conn, lieuPriseEnCharge) != currentParkingId) {
                            conn.rollback();
                            return ValidationResult.LIEU_PRISE_EN_CHARGE_INCOHERENT;
                        }
                    }
                }

                // Le verrou sur la ligne véhicule sérialise les validations concurrentes du même véhicule.
                try (PreparedStatement stmt = conn.prepareStatement(overlapSql)) {
                    stmt.setInt(1, vehiculeId);
                    stmt.setInt(2, reservationId);
                    stmt.setTimestamp(3, Timestamp.valueOf(dateFin));
                    stmt.setTimestamp(4, Timestamp.valueOf(dateDebut));
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (rs.next()) {
                            conn.rollback();
                            return ValidationResult.VEHICULE_INDISPONIBLE;
                        }
                    }
                }

                try (PreparedStatement stmt = conn.prepareStatement(updateReservationSql)) {
                    stmt.setString(1, Reservation.STATUT_VALIDE);
                    stmt.setInt(2, reservationId);
                    stmt.setString(3, Reservation.STATUT_EN_ATTENTE);
                    if (stmt.executeUpdate() != 1) {
                        conn.rollback();
                        return ValidationResult.DEJA_TRAITEE;
                    }
                }
                try (PreparedStatement stmt = conn.prepareStatement(updateVehicleSql)) {
                    stmt.setInt(1, vehiculeId);
                    stmt.executeUpdate();
                }

                int nombreJours = Math.max(1, (int) java.time.Duration.between(dateDebut, dateFin).toDays() + 1);
                double montantProvisoire = prixJournalier * nombreJours;
                try (PreparedStatement stmt = conn.prepareStatement(contractSql)) {
                    stmt.setInt(1, reservationId);
                    stmt.setTimestamp(2, Timestamp.valueOf(LocalDateTime.now()));
                    stmt.setTimestamp(3, Timestamp.valueOf(dateDebut));
                    stmt.setTimestamp(4, Timestamp.valueOf(dateFin));
                    stmt.setString(5, "BON");
                    stmt.setInt(6, 0);
                    stmt.setDouble(7, montantProvisoire);
                    stmt.setDouble(8, montantProvisoire);
                    stmt.setString(9, model.Contrat.STATUT_EN_COURS);
                    stmt.setInt(10, nombreJours);
                    stmt.setDouble(11, prixJournalier);
                    stmt.setDouble(12, montantProvisoire);
                    stmt.setDouble(13, 0);
                    stmt.setDouble(14, 0);
                    stmt.setDouble(15, 0);
                    stmt.setDouble(16, 0);
                    stmt.setDouble(17, 0);
                    if (stmt.executeUpdate() != 1) {
                        throw new SQLException("Le contrat n'a pas été créé.");
                    }
                }

                conn.commit();
                return ValidationResult.VALIDEE;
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
        } catch (SQLException | RuntimeException e) {
            e.printStackTrace();
            return ValidationResult.ECHEC;
        }
    }

    /** Crée une réservation validée au comptoir avec son véhicule et son contrat, atomiquement. */
    public ValidationResult creerValideeAvecContrat(Reservation reservation) {
        if (reservation == null || reservation.getDateDebut() == null || reservation.getDateFin() == null
                || !reservation.getDateFin().isAfter(reservation.getDateDebut())) {
            return ValidationResult.ECHEC;
        }

        String vehicleSql = "SELECT prixJournalier, actif, statut, idParking FROM vehicule WHERE idVehicule = ? FOR UPDATE";
        String overlapSql = "SELECT 1 FROM reservation WHERE idVehicule = ? "
                + "AND statut NOT IN ('REFUSEE', 'ANNULEE') AND dateDebut <= ? AND dateFin >= ? LIMIT 1";
        String insertReservationSql = "INSERT INTO reservation (idClient, idVehicule, dateDebut, dateFin, "
                + "statut, lieuPriseEnCharge, lieuRetour) VALUES (?, ?, ?, ?, ?, ?, ?)";
        String updateVehicleSql = "UPDATE vehicule SET statut = 'RESERVE' WHERE idVehicule = ?";
        String contractSql = "INSERT INTO contratlocation (idReservation, dateSignature, dateDebutEffective, "
                + "dateFinEffective, etatRetour, kilometrageFinal, montantTotal, montantProvisoire, statut, "
                + "nombreJours, prixJournalier, sousTotal, fraisRetourDiffere, fraisCarburant, "
                + "fraisRetard, fraisDegradation, remise) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            boolean previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                double prixJournalier;
                try (PreparedStatement stmt = conn.prepareStatement(vehicleSql)) {
                    stmt.setInt(1, reservation.getIdVehicule());
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (!rs.next() || !rs.getBoolean("actif")) {
                            conn.rollback();
                            return ValidationResult.VEHICULE_INACTIF;
                        }
                        String statut = rs.getString("statut");
                        if (!"DISPONIBLE".equals(statut) && !"RESERVE".equals(statut)
                                && !"LOUE".equals(statut)) {
                            conn.rollback();
                            return ValidationResult.VEHICULE_NON_RESERVABLE;
                        }
                        prixJournalier = rs.getDouble("prixJournalier");
                        int currentParkingId = rs.getInt("idParking");
                        if (rs.wasNull() || resolveActiveParkingId(conn, reservation.getLieuPriseEnCharge()) != currentParkingId) {
                            conn.rollback();
                            return ValidationResult.LIEU_PRISE_EN_CHARGE_INCOHERENT;
                        }
                    }
                }

                // Toutes les créations et validations verrouillent le véhicule avant de vérifier les dates.
                try (PreparedStatement stmt = conn.prepareStatement(overlapSql)) {
                    stmt.setInt(1, reservation.getIdVehicule());
                    stmt.setTimestamp(2, Timestamp.valueOf(reservation.getDateFin()));
                    stmt.setTimestamp(3, Timestamp.valueOf(reservation.getDateDebut()));
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (rs.next()) {
                            conn.rollback();
                            return ValidationResult.VEHICULE_INDISPONIBLE;
                        }
                    }
                }

                try (PreparedStatement stmt = conn.prepareStatement(insertReservationSql, Statement.RETURN_GENERATED_KEYS)) {
                    stmt.setInt(1, reservation.getIdClient());
                    stmt.setInt(2, reservation.getIdVehicule());
                    stmt.setTimestamp(3, Timestamp.valueOf(reservation.getDateDebut()));
                    stmt.setTimestamp(4, Timestamp.valueOf(reservation.getDateFin()));
                    stmt.setString(5, Reservation.STATUT_VALIDE);
                    stmt.setString(6, reservation.getLieuPriseEnCharge());
                    stmt.setString(7, reservation.getLieuRetour());
                    if (stmt.executeUpdate() != 1) {
                        throw new SQLException("La réservation n'a pas été créée.");
                    }
                    try (ResultSet keys = stmt.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("L'identifiant de la réservation n'a pas été généré.");
                        }
                        reservation.setIdReservation(keys.getInt(1));
                    }
                }

                try (PreparedStatement stmt = conn.prepareStatement(updateVehicleSql)) {
                    stmt.setInt(1, reservation.getIdVehicule());
                    stmt.executeUpdate();
                }

                int nombreJours = Math.max(1, (int) java.time.Duration.between(
                        reservation.getDateDebut(), reservation.getDateFin()).toDays() + 1);
                double montantProvisoire = prixJournalier * nombreJours;
                try (PreparedStatement stmt = conn.prepareStatement(contractSql)) {
                    stmt.setInt(1, reservation.getIdReservation());
                    stmt.setTimestamp(2, Timestamp.valueOf(LocalDateTime.now()));
                    stmt.setTimestamp(3, Timestamp.valueOf(reservation.getDateDebut()));
                    stmt.setTimestamp(4, Timestamp.valueOf(reservation.getDateFin()));
                    stmt.setString(5, "BON");
                    stmt.setInt(6, 0);
                    stmt.setDouble(7, montantProvisoire);
                    stmt.setDouble(8, montantProvisoire);
                    stmt.setString(9, model.Contrat.STATUT_EN_COURS);
                    stmt.setInt(10, nombreJours);
                    stmt.setDouble(11, prixJournalier);
                    stmt.setDouble(12, montantProvisoire);
                    for (int index = 13; index <= 17; index++) {
                        stmt.setDouble(index, 0);
                    }
                    if (stmt.executeUpdate() != 1) {
                        throw new SQLException("Le contrat n'a pas été créé.");
                    }
                }

                conn.commit();
                reservation.setStatut(Reservation.STATUT_VALIDE);
                return ValidationResult.VALIDEE;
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
        } catch (SQLException | RuntimeException e) {
            e.printStackTrace();
            return ValidationResult.ECHEC;
        }
    }

    public boolean annulerAvecResiliationContrat(int reservationId) {
        String annulerReservation = "UPDATE reservation SET statut = 'ANNULEE' " +
                "WHERE idReservation = ? AND statut IN ('EN_ATTENTE', 'VALIDE')";
        String resilierContrat = "UPDATE contratlocation SET statut = 'RESILIE' " +
                "WHERE idReservation = ? AND statut = 'EN_COURS'";

        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            boolean autoCommit = conn.getAutoCommit();
            try {
                conn.setAutoCommit(false);

                try (PreparedStatement reservationStmt = conn.prepareStatement(annulerReservation)) {
                    reservationStmt.setInt(1, reservationId);
                    if (reservationStmt.executeUpdate() == 0) {
                        conn.rollback();
                        return false;
                    }
                }

                try (PreparedStatement contratStmt = conn.prepareStatement(resilierContrat)) {
                    contratStmt.setInt(1, reservationId);
                    contratStmt.executeUpdate();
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
                try {
                    conn.setAutoCommit(autoCommit);
                } catch (SQLException e) {
                    e.printStackTrace();
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean delete(int id) {
        String sql = "DELETE FROM reservation WHERE idReservation = ? " +
                "AND NOT EXISTS (SELECT 1 FROM contratlocation WHERE idReservation = ?)";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, id);
            stmt.setInt(2, id);
            int affectedRows = stmt.executeUpdate();
            return affectedRows > 0;

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    // ===== MÉTHODES UTILITAIRES =====

    public boolean isVehiculeAvailable(int vehiculeId, LocalDateTime dateDebut, LocalDateTime dateFin) {
        String sql = "SELECT COUNT(*) FROM reservation WHERE idVehicule = ? AND statut NOT IN ('REFUSEE', 'ANNULEE') " +
                "AND ((dateDebut <= ? AND dateFin >= ?) OR (dateDebut <= ? AND dateFin >= ?) " +
                "OR (dateDebut >= ? AND dateFin <= ?))";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, vehiculeId);
            stmt.setTimestamp(2, Timestamp.valueOf(dateFin));
            stmt.setTimestamp(3, Timestamp.valueOf(dateDebut));
            stmt.setTimestamp(4, Timestamp.valueOf(dateDebut));
            stmt.setTimestamp(5, Timestamp.valueOf(dateDebut));
            stmt.setTimestamp(6, Timestamp.valueOf(dateDebut));
            stmt.setTimestamp(7, Timestamp.valueOf(dateFin));

            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return rs.getInt(1) == 0;
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    /** Charge les périodes qui bloquent les véhicules à partir d'une date donnée. */
    public List<Reservation> getReservationsBloquantes(List<Integer> vehiculeIds, LocalDateTime aPartirDe) {
        List<Reservation> reservations = new ArrayList<>();
        if (vehiculeIds == null || vehiculeIds.isEmpty() || aPartirDe == null) {
            return reservations;
        }

        String placeholders = String.join(",", java.util.Collections.nCopies(vehiculeIds.size(), "?"));
        String sql = "SELECT idReservation, idVehicule, dateDebut, dateFin, statut FROM reservation "
                + "WHERE idVehicule IN (" + placeholders + ") "
                + "AND statut NOT IN ('REFUSEE', 'ANNULEE') AND dateFin >= ? "
                + "ORDER BY idVehicule, dateDebut, dateFin";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            int index = 1;
            for (Integer vehiculeId : vehiculeIds) {
                stmt.setInt(index++, vehiculeId);
            }
            stmt.setTimestamp(index, Timestamp.valueOf(aPartirDe));

            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    Reservation reservation = new Reservation();
                    reservation.setIdReservation(rs.getInt("idReservation"));
                    reservation.setIdVehicule(rs.getInt("idVehicule"));
                    reservation.setDateDebut(rs.getTimestamp("dateDebut").toLocalDateTime());
                    reservation.setDateFin(rs.getTimestamp("dateFin").toLocalDateTime());
                    reservation.setStatut(rs.getString("statut"));
                    reservations.add(reservation);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Impossible de vérifier les disponibilités des véhicules.", e);
        }
        return reservations;
    }

    public boolean isVehiculeAvailableExcept(int vehiculeId, LocalDateTime dateDebut, LocalDateTime dateFin, int excludeReservationId) {
        String sql = "SELECT COUNT(*) FROM reservation WHERE idVehicule = ? AND idReservation != ? " +
                "AND statut NOT IN ('REFUSEE', 'ANNULEE') " +
                "AND ((dateDebut <= ? AND dateFin >= ?) OR (dateDebut <= ? AND dateFin >= ?) " +
                "OR (dateDebut >= ? AND dateFin <= ?))";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, vehiculeId);
            stmt.setInt(2, excludeReservationId);
            stmt.setTimestamp(3, Timestamp.valueOf(dateFin));
            stmt.setTimestamp(4, Timestamp.valueOf(dateDebut));
            stmt.setTimestamp(5, Timestamp.valueOf(dateDebut));
            stmt.setTimestamp(6, Timestamp.valueOf(dateDebut));
            stmt.setTimestamp(7, Timestamp.valueOf(dateDebut));
            stmt.setTimestamp(8, Timestamp.valueOf(dateFin));

            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return rs.getInt(1) == 0;
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    public int count() {
        String sql = "SELECT COUNT(*) FROM reservation";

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

    public int countByStatut(String statut) {
        String sql = "SELECT COUNT(*) FROM reservation WHERE statut = ?";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, statut);
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return rs.getInt(1);
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }

    private int resolveActiveParkingId(Connection conn, String nomParking) throws SQLException {
        if (nomParking == null || nomParking.isBlank()) return -1;
        String sql = "SELECT idParking FROM parking WHERE actif = TRUE "
                + "AND LOWER(TRIM(nom)) = LOWER(TRIM(?)) LIMIT 2";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, nomParking.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) return -1;
                int id = rs.getInt("idParking");
                return rs.next() ? -1 : id;
            }
        }
    }

    private Reservation mapResultSetToReservation(ResultSet rs) throws SQLException {
        Reservation reservation = new Reservation();
        reservation.setIdReservation(rs.getInt("idReservation"));
        reservation.setIdClient(rs.getInt("idClient"));
        reservation.setIdVehicule(rs.getInt("idVehicule"));

        Timestamp timestampDebut = rs.getTimestamp("dateDebut");
        if (timestampDebut != null) {
            reservation.setDateDebut(timestampDebut.toLocalDateTime());
        }

        Timestamp timestampFin = rs.getTimestamp("dateFin");
        if (timestampFin != null) {
            reservation.setDateFin(timestampFin.toLocalDateTime());
        }

        Timestamp timestampDemande = rs.getTimestamp("dateDemande");
        if (timestampDemande != null) {
            reservation.setDateDemande(timestampDemande.toLocalDateTime());
        }

        reservation.setStatut(rs.getString("statut"));
        reservation.setLieuPriseEnCharge(rs.getString("lieuPriseEnCharge"));
        reservation.setLieuRetour(rs.getString("lieuRetour"));
        return reservation;
    }

    private Reservation mapResultSetToReservationAvecAffichage(ResultSet rs) throws SQLException {
        Reservation reservation = mapResultSetToReservation(rs);
        reservation.setNomClientAffichage(rs.getString("nomClientAffichage"));
        reservation.setVehiculeAffichage(rs.getString("vehiculeAffichage"));
        reservation.setImmatriculationAffichage(rs.getString("immatriculationAffichage"));
        return reservation;
    }
}
