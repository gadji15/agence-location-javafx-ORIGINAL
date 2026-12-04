package dao;

import utils.DatabaseConnection;
import utils.PasswordUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class UtilisateurDAO {

    /**
     * Vérifie si le mot de passe correspond à l'utilisateur
     */
    public boolean verifyPassword(int userId, String password) {
        String sql = "SELECT motDePasseHash FROM utilisateur WHERE idUtilisateur = ? AND actif = TRUE";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, userId);
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                String storedPassword = rs.getString("motDePasseHash");
                boolean matches = PasswordUtil.matches(password, storedPassword);
                if (matches && PasswordUtil.needsRehash(storedPassword)) {
                    return updatePassword(userId, password);
                }
                return matches;
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    /**
     * Met à jour le mot de passe d'un utilisateur
     */
    public boolean updatePassword(int userId, String newPassword) {
        String sql = "UPDATE utilisateur SET motDePasseHash = ? WHERE idUtilisateur = ?";

        try (Connection conn = DatabaseConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, PasswordUtil.hash(newPassword));
            stmt.setInt(2, userId);

            return stmt.executeUpdate() > 0;

        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }
}