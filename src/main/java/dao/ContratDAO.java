package dao;

import model.Contrat;
import utils.DatabaseConnection;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class ContratDAO {
    public enum ClotureResultat {
        SUCCES,
        CONTRAT_INTROUVABLE,
        CONTRAT_DEJA_CLOTURE,
        FACTURE_EXISTANTE,
        KILOMETRAGE_INVALIDE,
        MONTANT_INVALIDE,
        PARKING_INTROUVABLE,
        PARKING_INACTIF,
        PARKING_COMPLET,
        ECHEC
    }

    private static final String SELECT_CONTRATS_AVEC_AFFICHAGE =
            "SELECT c.*, CONCAT_WS(' ', cl.prenom, cl.nom) AS nomClientAffichage, " +
            "CONCAT_WS(' ', v.marque, v.modele) AS vehiculeAffichage " +
            "FROM contratlocation c " +
            "LEFT JOIN reservation r ON r.idReservation = c.idReservation " +
            "LEFT JOIN client cl ON cl.idClient = r.idClient " +
            "LEFT JOIN vehicule v ON v.idVehicule = r.idVehicule ";

    // ===== CRUD =====

    public boolean create(Contrat contrat) {
        String sql = "INSERT INTO contratlocation (idReservation, dateSignature, dateDebutEffective, " +
                "dateFinEffective, etatRetour, kilometrageFinal, montantTotal, montantProvisoire, statut, " +
                "nombreJours, prixJournalier, sousTotal, fraisRetourDiffere, fraisCarburant, " +
                "fraisRetard, fraisDegradation, remise) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            stmt.setInt(1, contrat.getIdReservation());
            stmt.setTimestamp(2, Timestamp.valueOf(contrat.getDateSignature()));
            stmt.setTimestamp(3, Timestamp.valueOf(contrat.getDateDebutEffective()));
            stmt.setTimestamp(4, Timestamp.valueOf(contrat.getDateFinEffective()));
            stmt.setString(5, contrat.getEtatRetour());
            stmt.setInt(6, contrat.getKilometrageFinal());
            stmt.setDouble(7, contrat.getMontantTotal());
            stmt.setDouble(8, contrat.getMontantProvisoire());  // ← NOUVEAU
            stmt.setString(9, contrat.getStatut());
            stmt.setInt(10, contrat.getNombreJours());
            stmt.setDouble(11, contrat.getPrixJournalier());
            stmt.setDouble(12, contrat.getSousTotal());
            stmt.setDouble(13, contrat.getFraisRetourDiffere());
            stmt.setDouble(14, contrat.getFraisCarburant());
            stmt.setDouble(15, contrat.getFraisRetard());
            stmt.setDouble(16, contrat.getFraisDegradation());
            stmt.setDouble(17, contrat.getRemise());

            int affectedRows = stmt.executeUpdate();

            if (affectedRows > 0) {
                try (ResultSet rs = stmt.getGeneratedKeys()) {
                    if (rs.next()) {
                        contrat.setIdContrat(rs.getInt(1));
                    }
                }
                return true;
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    public Contrat getById(int id) {
        String sql = "SELECT * FROM contratlocation WHERE idContrat = ?";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, id);
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return mapResultSetToContrat(rs);
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public Contrat getByReservation(int reservationId) {
        String sql = "SELECT * FROM contratlocation WHERE idReservation = ?";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, reservationId);
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return mapResultSetToContrat(rs);
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public List<Contrat> getAll() {
        List<Contrat> contrats = new ArrayList<>();
        String sql = SELECT_CONTRATS_AVEC_AFFICHAGE + "ORDER BY c.dateSignature DESC";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                contrats.add(mapResultSetToContratAvecAffichage(rs));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return contrats;
    }

    public List<Contrat> getByStatut(String statut) {
        List<Contrat> contrats = new ArrayList<>();
        String sql = SELECT_CONTRATS_AVEC_AFFICHAGE + "WHERE c.statut = ? ORDER BY c.dateSignature DESC";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, statut);
            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {
                contrats.add(mapResultSetToContratAvecAffichage(rs));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return contrats;
    }

    public List<Contrat> getContratsEnCours() {
        return getByStatut(Contrat.STATUT_EN_COURS);
    }

    public List<Contrat> search(String keyword) {
        List<Contrat> contrats = new ArrayList<>();
        String sql = SELECT_CONTRATS_AVEC_AFFICHAGE +
                "WHERE cl.nom LIKE ? OR cl.prenom LIKE ? OR v.marque LIKE ? " +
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
                contrats.add(mapResultSetToContratAvecAffichage(rs));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return contrats;
    }

    public List<Contrat> getByClient(int clientId) {
        List<Contrat> contrats = new ArrayList<>();
        String sql = SELECT_CONTRATS_AVEC_AFFICHAGE +
                "WHERE r.idClient = ? ORDER BY c.dateSignature DESC";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, clientId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    contrats.add(mapResultSetToContratAvecAffichage(rs));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return contrats;
    }

    public List<Contrat> searchByClient(String keyword, int clientId) {
        List<Contrat> contrats = new ArrayList<>();
        String sql = SELECT_CONTRATS_AVEC_AFFICHAGE +
                "WHERE r.idClient = ? AND (cl.nom LIKE ? OR cl.prenom LIKE ? OR v.marque LIKE ? " +
                "OR v.modele LIKE ? OR v.immatriculation LIKE ?) ORDER BY c.dateSignature DESC";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            String searchTerm = "%" + keyword + "%";
            stmt.setInt(1, clientId);
            for (int index = 2; index <= 6; index++) {
                stmt.setString(index, searchTerm);
            }
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    contrats.add(mapResultSetToContratAvecAffichage(rs));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return contrats;
    }

    public List<Contrat> getByClientAndStatut(int clientId, String statut) {
        List<Contrat> contrats = new ArrayList<>();
        String sql = SELECT_CONTRATS_AVEC_AFFICHAGE +
                "WHERE r.idClient = ? AND c.statut = ? ORDER BY c.dateSignature DESC";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, clientId);
            stmt.setString(2, statut);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    contrats.add(mapResultSetToContratAvecAffichage(rs));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return contrats;
    }

    public boolean update(Contrat contrat) {
        String sql = "UPDATE contratlocation SET idReservation = ?, dateSignature = ?, " +
                "dateDebutEffective = ?, dateFinEffective = ?, etatRetour = ?, " +
                "kilometrageFinal = ?, montantTotal = ?, montantProvisoire = ?, statut = ?, " +
                "nombreJours = ?, prixJournalier = ?, sousTotal = ?, " +
                "fraisRetourDiffere = ?, fraisCarburant = ?, fraisRetard = ?, " +
                "fraisDegradation = ?, remise = ? WHERE idContrat = ?";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, contrat.getIdReservation());
            stmt.setTimestamp(2, Timestamp.valueOf(contrat.getDateSignature()));
            stmt.setTimestamp(3, Timestamp.valueOf(contrat.getDateDebutEffective()));
            stmt.setTimestamp(4, Timestamp.valueOf(contrat.getDateFinEffective()));
            stmt.setString(5, contrat.getEtatRetour());
            stmt.setInt(6, contrat.getKilometrageFinal());
            stmt.setDouble(7, contrat.getMontantTotal());
            stmt.setDouble(8, contrat.getMontantProvisoire());  // ← NOUVEAU
            stmt.setString(9, contrat.getStatut());
            stmt.setInt(10, contrat.getNombreJours());
            stmt.setDouble(11, contrat.getPrixJournalier());
            stmt.setDouble(12, contrat.getSousTotal());
            stmt.setDouble(13, contrat.getFraisRetourDiffere());
            stmt.setDouble(14, contrat.getFraisCarburant());
            stmt.setDouble(15, contrat.getFraisRetard());
            stmt.setDouble(16, contrat.getFraisDegradation());
            stmt.setDouble(17, contrat.getRemise());
            stmt.setInt(18, contrat.getIdContrat());

            int affectedRows = stmt.executeUpdate();
            return affectedRows > 0;

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    /** Clôture le contrat et crée les écritures associées dans une seule transaction. */
    public ClotureResultat cloturerAvecFacture(int contratId, String etatRetour, int kilometrageFinal,
                                               int nombreJours, double prixJournalier,
                                               double fraisRetourDiffere, double fraisCarburant,
                                               double fraisRetard, double fraisDegradation, double remise,
                                               int parkingRetourId) {
        double[] montants = {prixJournalier, fraisRetourDiffere, fraisCarburant,
                fraisRetard, fraisDegradation, remise};
        for (double montant : montants) {
            if (!Double.isFinite(montant) || montant < 0) return ClotureResultat.MONTANT_INVALIDE;
        }
        if (!("BON".equals(etatRetour) || "MOYEN".equals(etatRetour) || "MAUVAIS".equals(etatRetour))
                || kilometrageFinal < 0 || nombreJours <= 0) {
            return ClotureResultat.MONTANT_INVALIDE;
        }

        double sousTotal = prixJournalier * nombreJours;
        double montantTotal = sousTotal + fraisRetourDiffere + fraisCarburant
                + fraisRetard + fraisDegradation - remise;
        if (!Double.isFinite(montantTotal) || montantTotal < 0) return ClotureResultat.MONTANT_INVALIDE;

        String lockSql = "SELECT c.idReservation, c.statut, r.idClient, r.idVehicule "
                + "FROM contratlocation c JOIN reservation r ON r.idReservation = c.idReservation "
                + "WHERE c.idContrat = ? FOR UPDATE";
        String lockVehicleSql = "SELECT kilometrage FROM vehicule WHERE idVehicule = ? FOR UPDATE";
        String lockParkingSql = "SELECT capacite, actif FROM parking WHERE idParking = ? FOR UPDATE";
        String occupancySql = "SELECT COUNT(*) AS occupation FROM vehicule v WHERE v.idParking = ? "
                + "AND v.actif = TRUE AND v.idVehicule <> ? AND NOT EXISTS ("
                + "SELECT 1 FROM reservation r JOIN contratlocation c ON c.idReservation = r.idReservation "
                + "WHERE r.idVehicule = v.idVehicule AND c.statut = 'EN_COURS' "
                + "AND c.dateDebutEffective <= CURRENT_TIMESTAMP)";
        String invoiceExistsSql = "SELECT 1 FROM facture WHERE idContrat = ? LIMIT 1";
        String closeSql = "UPDATE contratlocation SET etatRetour = ?, kilometrageFinal = ?, nombreJours = ?, "
                + "prixJournalier = ?, sousTotal = ?, fraisRetourDiffere = ?, fraisCarburant = ?, "
                + "fraisRetard = ?, fraisDegradation = ?, remise = ?, montantTotal = ?, statut = ? "
                + "WHERE idContrat = ? AND statut = ?";
        String invoiceSql = "INSERT INTO facture (idContrat, dateEmission, montantTotal, montantPaye, "
                + "resteAPayer, statut, pdfPath, datePaiement) VALUES (?, ?, ?, 0, ?, ?, NULL, NULL)";
        String sanctionSql = "INSERT INTO sanction (idClient, idContrat, idFacture, type, montant, "
                + "description, dateEnregistrement, statut) VALUES (?, ?, ?, 'DEGRADATION', ?, ?, ?, 'ACTIVE')";
        String vehicleStatusSql = "UPDATE vehicule v SET v.kilometrage = ?, v.idParking = ?, v.statut = CASE "
                + "WHEN v.actif = FALSE THEN v.statut "
                + "WHEN EXISTS (SELECT 1 FROM reservation r WHERE r.idVehicule = v.idVehicule "
                + "AND r.idReservation <> ? AND r.statut = 'VALIDE') THEN 'RESERVE' "
                + "ELSE 'DISPONIBLE' END WHERE v.idVehicule = ?";

        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            boolean previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                int reservationId;
                int clientId;
                int vehiculeId;
                try (PreparedStatement stmt = conn.prepareStatement(lockSql)) {
                    stmt.setInt(1, contratId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return ClotureResultat.CONTRAT_INTROUVABLE;
                        }
                        if (!Contrat.STATUT_EN_COURS.equals(rs.getString("statut"))) {
                            conn.rollback();
                            return ClotureResultat.CONTRAT_DEJA_CLOTURE;
                        }
                        reservationId = rs.getInt("idReservation");
                        clientId = rs.getInt("idClient");
                        vehiculeId = rs.getInt("idVehicule");
                    }
                }

                try (PreparedStatement stmt = conn.prepareStatement(lockVehicleSql)) {
                    stmt.setInt(1, vehiculeId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (!rs.next()) throw new SQLException("Véhicule associé au contrat introuvable.");
                        if (kilometrageFinal < rs.getInt("kilometrage")) {
                            conn.rollback();
                            return ClotureResultat.KILOMETRAGE_INVALIDE;
                        }
                    }
                }

                int capacite;
                try (PreparedStatement stmt = conn.prepareStatement(lockParkingSql)) {
                    stmt.setInt(1, parkingRetourId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (!rs.next()) { conn.rollback(); return ClotureResultat.PARKING_INTROUVABLE; }
                        if (!rs.getBoolean("actif")) { conn.rollback(); return ClotureResultat.PARKING_INACTIF; }
                        capacite = rs.getInt("capacite");
                    }
                }
                try (PreparedStatement stmt = conn.prepareStatement(occupancySql)) {
                    stmt.setInt(1, parkingRetourId);
                    stmt.setInt(2, vehiculeId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (rs.next() && rs.getInt("occupation") >= capacite) {
                            conn.rollback();
                            return ClotureResultat.PARKING_COMPLET;
                        }
                    }
                }

                try (PreparedStatement stmt = conn.prepareStatement(invoiceExistsSql)) {
                    stmt.setInt(1, contratId);
                    try (ResultSet rs = stmt.executeQuery()) {
                        if (rs.next()) {
                            conn.rollback();
                            return ClotureResultat.FACTURE_EXISTANTE;
                        }
                    }
                }

                try (PreparedStatement stmt = conn.prepareStatement(closeSql)) {
                    stmt.setString(1, etatRetour);
                    stmt.setInt(2, kilometrageFinal);
                    stmt.setInt(3, nombreJours);
                    stmt.setDouble(4, prixJournalier);
                    stmt.setDouble(5, sousTotal);
                    stmt.setDouble(6, fraisRetourDiffere);
                    stmt.setDouble(7, fraisCarburant);
                    stmt.setDouble(8, fraisRetard);
                    stmt.setDouble(9, fraisDegradation);
                    stmt.setDouble(10, remise);
                    stmt.setDouble(11, montantTotal);
                    stmt.setString(12, Contrat.STATUT_TERMINE);
                    stmt.setInt(13, contratId);
                    stmt.setString(14, Contrat.STATUT_EN_COURS);
                    if (stmt.executeUpdate() != 1) throw new SQLException("Le contrat n'a pas pu être clôturé.");
                }

                int factureId;
                try (PreparedStatement stmt = conn.prepareStatement(invoiceSql, Statement.RETURN_GENERATED_KEYS)) {
                    stmt.setInt(1, contratId);
                    stmt.setTimestamp(2, Timestamp.valueOf(LocalDateTime.now()));
                    stmt.setDouble(3, montantTotal);
                    stmt.setDouble(4, montantTotal);
                    stmt.setString(5, model.Facture.STATUT_NON_PAYEE);
                    if (stmt.executeUpdate() != 1) throw new SQLException("La facture n'a pas été créée.");
                    try (ResultSet keys = stmt.getGeneratedKeys()) {
                        if (!keys.next()) throw new SQLException("L'identifiant de la facture n'a pas été généré.");
                        factureId = keys.getInt(1);
                    }
                }

                if (fraisDegradation > 0) {
                    try (PreparedStatement stmt = conn.prepareStatement(sanctionSql)) {
                        stmt.setInt(1, clientId);
                        stmt.setInt(2, contratId);
                        stmt.setInt(3, factureId);
                        stmt.setDouble(4, fraisDegradation);
                        stmt.setString(5, "Frais de dégradation constatés au retour du véhicule. État : " + etatRetour);
                        stmt.setTimestamp(6, Timestamp.valueOf(LocalDateTime.now()));
                        if (stmt.executeUpdate() != 1) throw new SQLException("La sanction n'a pas été créée.");
                    }
                }

                try (PreparedStatement stmt = conn.prepareStatement(vehicleStatusSql)) {
                    stmt.setInt(1, kilometrageFinal);
                    stmt.setInt(2, parkingRetourId);
                    stmt.setInt(3, reservationId);
                    stmt.setInt(4, vehiculeId);
                    // L'UPDATE peut légitimement laisser le véhicule à RESERVE si une autre
                    // réservation validée existe ; le véhicule a déjà été verrouillé et trouvé.
                    stmt.executeUpdate();
                }

                conn.commit();
                return ClotureResultat.SUCCES;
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
            return ClotureResultat.ECHEC;
        }
    }

    public boolean delete(int id) {
        String sql = "DELETE FROM contratlocation WHERE idContrat = ? AND statut = 'RESILIE' " +
                "AND NOT EXISTS (SELECT 1 FROM facture WHERE idContrat = ?) " +
                "AND NOT EXISTS (SELECT 1 FROM sanction WHERE idContrat = ?)";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, id);
            stmt.setInt(2, id);
            stmt.setInt(3, id);
            int affectedRows = stmt.executeUpdate();
            return affectedRows > 0;

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    // ===== MÉTHODES UTILITAIRES =====

    public int count() {
        String sql = "SELECT COUNT(*) FROM contratlocation";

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
        String sql = "SELECT COUNT(*) FROM contratlocation WHERE statut = ?";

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

    public int countEnCours() {
        return countByStatut(Contrat.STATUT_EN_COURS);
    }

    public boolean reservationHasContrat(int reservationId) {
        String sql = "SELECT COUNT(*) FROM contratlocation WHERE idReservation = ?";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, reservationId);
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return rs.getInt(1) > 0;
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    // ===== MÉTHODE DE MAPPAGE =====
    private Contrat mapResultSetToContrat(ResultSet rs) throws SQLException {
        Contrat contrat = new Contrat();
        contrat.setIdContrat(rs.getInt("idContrat"));
        contrat.setIdReservation(rs.getInt("idReservation"));

        Timestamp timestampSignature = rs.getTimestamp("dateSignature");
        if (timestampSignature != null) {
            contrat.setDateSignature(timestampSignature.toLocalDateTime());
        }

        Timestamp timestampDebut = rs.getTimestamp("dateDebutEffective");
        if (timestampDebut != null) {
            contrat.setDateDebutEffective(timestampDebut.toLocalDateTime());
        }

        Timestamp timestampFin = rs.getTimestamp("dateFinEffective");
        if (timestampFin != null) {
            contrat.setDateFinEffective(timestampFin.toLocalDateTime());
        }

        contrat.setEtatRetour(rs.getString("etatRetour"));
        contrat.setKilometrageFinal(rs.getInt("kilometrageFinal"));
        contrat.setMontantTotal(rs.getDouble("montantTotal"));
        contrat.setMontantProvisoire(rs.getDouble("montantProvisoire"));  // ← NOUVEAU
        contrat.setStatut(rs.getString("statut"));

        contrat.setNombreJours(rs.getInt("nombreJours"));
        contrat.setPrixJournalier(rs.getDouble("prixJournalier"));
        contrat.setSousTotal(rs.getDouble("sousTotal"));
        contrat.setFraisRetourDiffere(rs.getDouble("fraisRetourDiffere"));
        contrat.setFraisCarburant(rs.getDouble("fraisCarburant"));
        contrat.setFraisRetard(rs.getDouble("fraisRetard"));
        contrat.setFraisDegradation(rs.getDouble("fraisDegradation"));
        contrat.setRemise(rs.getDouble("remise"));

        return contrat;
    }

    private Contrat mapResultSetToContratAvecAffichage(ResultSet rs) throws SQLException {
        Contrat contrat = mapResultSetToContrat(rs);
        contrat.setNomClientAffichage(rs.getString("nomClientAffichage"));
        contrat.setVehiculeAffichage(rs.getString("vehiculeAffichage"));
        return contrat;
    }
}
