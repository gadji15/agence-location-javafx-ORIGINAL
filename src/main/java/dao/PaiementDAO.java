package dao;

import model.Paiement;
import utils.DatabaseConnection;

import java.sql.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class PaiementDAO {

    public enum EnregistrementResultat {
        SUCCES,
        FACTURE_INTROUVABLE,
        MONTANT_INVALIDE,
        DEPASSEMENT_SOLDE,
        ECHEC
    }

    public enum AnnulationResultat {
        SUCCES,
        FACTURE_INTROUVABLE,
        AUCUN_PAIEMENT_VALIDE,
        ECHEC
    }

    public EnregistrementResultat enregistrerPaiement(Paiement paiement) {
        if (paiement == null || paiement.getMode() == null || paiement.getMode().isBlank()
                || paiement.getDatePaiement() == null
                || !Double.isFinite(paiement.getMontantPaye()) || paiement.getMontantPaye() <= 0) {
            return EnregistrementResultat.MONTANT_INVALIDE;
        }

        BigDecimal montant = BigDecimal.valueOf(paiement.getMontantPaye())
                .setScale(2, RoundingMode.HALF_UP);
        if (montant.signum() <= 0) {
            return EnregistrementResultat.MONTANT_INVALIDE;
        }

        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            boolean autoCommit = conn.getAutoCommit();
            try {
                conn.setAutoCommit(false);
                BigDecimal montantTotal = lockInvoiceTotal(conn, paiement.getIdFacture());
                if (montantTotal == null) {
                    conn.rollback();
                    return EnregistrementResultat.FACTURE_INTROUVABLE;
                }

                BigDecimal montantDejaPaye = getValidatedTotal(conn, paiement.getIdFacture());
                BigDecimal solde = montantTotal.subtract(montantDejaPaye);
                if (solde.signum() <= 0 || montant.compareTo(solde) > 0) {
                    conn.rollback();
                    return EnregistrementResultat.DEPASSEMENT_SOLDE;
                }

                String insertSql = "INSERT INTO paiement (idFacture, mode, statut, montantPaye, devise, " +
                        "datePaiement, referenceTransaction, notes) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
                int idPaiement;
                try (PreparedStatement stmt = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
                    stmt.setInt(1, paiement.getIdFacture());
                    stmt.setString(2, paiement.getMode());
                    stmt.setString(3, Paiement.STATUT_VALIDE);
                    stmt.setBigDecimal(4, montant);
                    stmt.setString(5, paiement.getDevise() != null ? paiement.getDevise() : "XOF");
                    stmt.setTimestamp(6, Timestamp.valueOf(paiement.getDatePaiement()));
                    stmt.setString(7, paiement.getReferenceTransaction());
                    stmt.setString(8, paiement.getNotes());
                    if (stmt.executeUpdate() != 1) {
                        conn.rollback();
                        return EnregistrementResultat.ECHEC;
                    }
                    try (ResultSet keys = stmt.getGeneratedKeys()) {
                        if (!keys.next()) {
                            conn.rollback();
                            return EnregistrementResultat.ECHEC;
                        }
                        idPaiement = keys.getInt(1);
                    }
                }

                BigDecimal nouveauMontantPaye = montantDejaPaye.add(montant);
                BigDecimal nouveauSolde = montantTotal.subtract(nouveauMontantPaye);
                boolean facturePayee = nouveauSolde.signum() == 0;
                String updateSql = "UPDATE facture SET montantPaye = ?, resteAPayer = ?, statut = ?, " +
                        "datePaiement = ? WHERE idFacture = ?";
                try (PreparedStatement stmt = conn.prepareStatement(updateSql)) {
                    stmt.setBigDecimal(1, nouveauMontantPaye);
                    stmt.setBigDecimal(2, nouveauSolde);
                    stmt.setString(3, facturePayee ? model.Facture.STATUT_PAYEE : model.Facture.STATUT_NON_PAYEE);
                    if (facturePayee) {
                        stmt.setTimestamp(4, Timestamp.valueOf(LocalDateTime.now()));
                    } else {
                        stmt.setNull(4, Types.TIMESTAMP);
                    }
                    stmt.setInt(5, paiement.getIdFacture());
                    if (stmt.executeUpdate() != 1) {
                        conn.rollback();
                        return EnregistrementResultat.ECHEC;
                    }
                }

                if (facturePayee) {
                    leverSanctions(conn, paiement.getIdFacture());
                }

                conn.commit();
                paiement.setIdPaiement(idPaiement);
                paiement.setMontantPaye(montant.doubleValue());
                paiement.setStatut(Paiement.STATUT_VALIDE);
                return EnregistrementResultat.SUCCES;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(autoCommit);
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return EnregistrementResultat.ECHEC;
        }
    }

    public AnnulationResultat annulerPaiementsPourFacture(int factureId) {
        try (Connection conn = DatabaseConnection.getInstance().getConnection()) {
            boolean autoCommit = conn.getAutoCommit();
            try {
                conn.setAutoCommit(false);
                BigDecimal montantTotal = lockInvoiceTotal(conn, factureId);
                if (montantTotal == null) {
                    conn.rollback();
                    return AnnulationResultat.FACTURE_INTROUVABLE;
                }

                String cancelSql = "UPDATE paiement SET statut = ? WHERE idFacture = ? AND statut = ?";
                int annules;
                try (PreparedStatement stmt = conn.prepareStatement(cancelSql)) {
                    stmt.setString(1, Paiement.STATUT_ANNULEE);
                    stmt.setInt(2, factureId);
                    stmt.setString(3, Paiement.STATUT_VALIDE);
                    annules = stmt.executeUpdate();
                }
                if (annules == 0) {
                    conn.rollback();
                    return AnnulationResultat.AUCUN_PAIEMENT_VALIDE;
                }

                updateInvoiceFromLedger(conn, factureId, montantTotal);
                reactiverSanctions(conn, factureId);
                conn.commit();
                return AnnulationResultat.SUCCES;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(autoCommit);
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return AnnulationResultat.ECHEC;
        }
    }

    private BigDecimal lockInvoiceTotal(Connection conn, int factureId) throws SQLException {
        String sql = "SELECT montantTotal FROM facture WHERE idFacture = ? FOR UPDATE";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, factureId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getBigDecimal("montantTotal") : null;
            }
        }
    }

    private BigDecimal getValidatedTotal(Connection conn, int factureId) throws SQLException {
        String sql = "SELECT COALESCE(SUM(montantPaye), 0) FROM paiement " +
                "WHERE idFacture = ? AND statut = ?";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, factureId);
            stmt.setString(2, Paiement.STATUT_VALIDE);
            try (ResultSet rs = stmt.executeQuery()) {
                rs.next();
                return rs.getBigDecimal(1).setScale(2, RoundingMode.HALF_UP);
            }
        }
    }

    private void updateInvoiceFromLedger(Connection conn, int factureId, BigDecimal montantTotal)
            throws SQLException {
        BigDecimal montantPaye = getValidatedTotal(conn, factureId);
        BigDecimal reste = montantTotal.subtract(montantPaye);
        if (reste.signum() < 0) {
            throw new SQLException("Le total des paiements valides dépasse le montant de la facture.");
        }

        boolean payee = reste.signum() == 0;
        String sql = "UPDATE facture SET montantPaye = ?, resteAPayer = ?, statut = ?, " +
                "datePaiement = ? WHERE idFacture = ?";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setBigDecimal(1, montantPaye);
            stmt.setBigDecimal(2, reste);
            stmt.setString(3, payee ? model.Facture.STATUT_PAYEE : model.Facture.STATUT_NON_PAYEE);
            if (payee) {
                stmt.setTimestamp(4, Timestamp.valueOf(LocalDateTime.now()));
            } else {
                stmt.setNull(4, Types.TIMESTAMP);
            }
            stmt.setInt(5, factureId);
            if (stmt.executeUpdate() != 1) {
                throw new SQLException("La facture n'a pas pu être recalculée après l'annulation.");
            }
        }
    }

    private void leverSanctions(Connection conn, int factureId) throws SQLException {
        String sql = "UPDATE sanction SET statut = 'LEVEE' WHERE idFacture = ? AND statut <> 'LEVEE'";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, factureId);
            stmt.executeUpdate();
        }
    }

    private void reactiverSanctions(Connection conn, int factureId) throws SQLException {
        String sql = "UPDATE sanction SET statut = 'ACTIVE' WHERE idFacture = ? AND statut = 'LEVEE'";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, factureId);
            stmt.executeUpdate();
        }
    }

    // ===== READ =====
    /**
     * Récupère un paiement par son ID
     */
    public Paiement getById(int id) {
        String sql = "SELECT * FROM paiement WHERE idPaiement = ?";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, id);
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return mapResultSetToPaiement(rs);
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    /**
     * Récupère les paiements d'une facture
     */
    public List<Paiement> getByFacture(int factureId) {
        List<Paiement> paiements = new ArrayList<>();
        String sql = "SELECT * FROM paiement WHERE idFacture = ? ORDER BY datePaiement DESC";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, factureId);
            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {
                paiements.add(mapResultSetToPaiement(rs));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return paiements;
    }

    /**
     * Récupère tous les paiements
     */
    public List<Paiement> getAll() {
        List<Paiement> paiements = new ArrayList<>();
        String sql = "SELECT * FROM paiement ORDER BY datePaiement DESC";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                paiements.add(mapResultSetToPaiement(rs));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return paiements;
    }

    // ===== UTILITAIRES =====
    /**
     * Calcule le montant total payé pour une facture
     * Utile pour vérifier si la facture est totalement payée
     */
    public double getTotalPayeByFacture(int factureId) {
        String sql = "SELECT COALESCE(SUM(montantPaye), 0) FROM paiement " +
                "WHERE idFacture = ? AND statut = ?";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, factureId);
            stmt.setString(2, Paiement.STATUT_VALIDE);
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return rs.getDouble(1);
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0.0;
    }

    /**
     * Vérifie si une facture a déjà un paiement
     */
    public boolean factureHasPaiement(int factureId) {
        String sql = "SELECT COUNT(*) FROM paiement WHERE idFacture = ?";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, factureId);
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return rs.getInt(1) > 0;
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    /**
     * Compte le nombre total de paiements
     */
    public int count() {
        String sql = "SELECT COUNT(*) FROM paiement";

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

    /**
     * Compte les paiements par mode
     */
    public int countByMode(String mode) {
        String sql = "SELECT COUNT(*) FROM paiement WHERE mode = ? AND statut = ?";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, mode);
            stmt.setString(2, Paiement.STATUT_VALIDE);
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return rs.getInt(1);
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }

    // ===== MAPPING =====
    /**
     * Convertit un ResultSet en objet Paiement
     */
    private Paiement mapResultSetToPaiement(ResultSet rs) throws SQLException {
        Paiement paiement = new Paiement();
        paiement.setIdPaiement(rs.getInt("idPaiement"));
        paiement.setIdFacture(rs.getInt("idFacture"));
        paiement.setMode(rs.getString("mode"));
        paiement.setStatut(rs.getString("statut"));
        paiement.setMontantPaye(rs.getDouble("montantPaye"));
        paiement.setDevise(rs.getString("devise"));

        Timestamp timestamp = rs.getTimestamp("datePaiement");
        if (timestamp != null) {
            paiement.setDatePaiement(timestamp.toLocalDateTime());
        }

        paiement.setReferenceTransaction(rs.getString("referenceTransaction"));
        paiement.setNotes(rs.getString("notes"));
        return paiement;
    }
}