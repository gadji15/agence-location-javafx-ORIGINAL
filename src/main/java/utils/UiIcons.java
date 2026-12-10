package utils;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Labeled;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import model.Contrat;
import model.Facture;
import model.Reservation;
import org.kordamp.ikonli.fontawesome5.FontAwesomeSolid;
import org.kordamp.ikonli.javafx.FontIcon;

public final class UiIcons {

    private UiIcons() {
    }

    public static FontIcon icon(FontAwesomeSolid glyph, String color, int size) {
        FontIcon icon = new FontIcon(glyph);
        icon.setIconColor(javafx.scene.paint.Color.web(color));
        icon.setIconSize(size);
        return icon;
    }

    public static void apply(Labeled control, FontAwesomeSolid glyph, String color, int size) {
        control.setGraphic(icon(glyph, color, size));
        control.setGraphicTextGap(8);
    }

    public static String cardColor(String colorClass) {
        return switch (colorClass) {
            case "green" -> "#2ecc71";
            case "orange" -> "#f39c12";
            case "purple" -> "#9b59b6";
            case "red" -> "#e74c3c";
            case "gray" -> "#95a5a6";
            default -> "#3498db";
        };
    }

    public static Node reservationStatus(String status) {
        String value = text(status);
        return switch (value) {
            case Reservation.STATUT_EN_ATTENTE -> status("En attente", FontAwesomeSolid.CLOCK, "#d97706");
            case Reservation.STATUT_VALIDE -> status("Validée", FontAwesomeSolid.CHECK_CIRCLE, "#16a34a");
            case Reservation.STATUT_REFUSEE -> status("Refusée", FontAwesomeSolid.TIMES_CIRCLE, "#dc2626");
            case Reservation.STATUT_ANNULEE -> status("Annulée", FontAwesomeSolid.BAN, "#64748b");
            default -> status(value, FontAwesomeSolid.QUESTION_CIRCLE, "#64748b");
        };
    }

    public static Node invoiceStatus(Facture facture) {
        if (facture == null) {
            return status("", FontAwesomeSolid.QUESTION_CIRCLE, "#64748b");
        }
        if (Facture.STATUT_PAYEE.equals(facture.getStatut())) {
            return status("PAYÉE", FontAwesomeSolid.CHECK_CIRCLE, "#16a34a");
        }
        if (facture.isPartiellementPayee()) {
            return status("PARTIELLE", FontAwesomeSolid.EXCLAMATION_CIRCLE, "#d97706");
        }
        return status("NON PAYÉE", FontAwesomeSolid.EXCLAMATION_TRIANGLE, "#dc2626");
    }

    public static Node vehicleStatus(String status) {
        String value = text(status);
        return switch (value) {
            case "DISPONIBLE" -> status("Disponible", FontAwesomeSolid.CHECK_CIRCLE, "#16a34a");
            case "LOUE" -> status("Loué", FontAwesomeSolid.CAR, "#dc2626");
            case "MAINTENANCE" -> status("En maintenance", FontAwesomeSolid.WRENCH, "#d97706");
            case "NETTOYAGE" -> status("À nettoyer", FontAwesomeSolid.BROOM, "#2563eb");
            case "RESERVE" -> status("Réservé", FontAwesomeSolid.CALENDAR_CHECK, "#7c3aed");
            default -> status(value, FontAwesomeSolid.QUESTION_CIRCLE, "#64748b");
        };
    }

    public static Node returnCondition(String condition) {
        String value = text(condition);
        return switch (value) {
            case "BON" -> status("Bon", FontAwesomeSolid.CHECK_CIRCLE, "#16a34a");
            case "MOYEN" -> status("Moyen", FontAwesomeSolid.EXCLAMATION_TRIANGLE, "#d97706");
            case "MAUVAIS" -> status("Mauvais", FontAwesomeSolid.TIMES_CIRCLE, "#dc2626");
            default -> status(value, FontAwesomeSolid.QUESTION_CIRCLE, "#64748b");
        };
    }

    public static Node contractStatus(String status) {
        String value = text(status);
        return switch (value) {
            case Contrat.STATUT_EN_COURS -> status("En cours", FontAwesomeSolid.CLOCK, "#2563eb");
            case Contrat.STATUT_TERMINE -> status("Terminé", FontAwesomeSolid.CHECK_CIRCLE, "#16a34a");
            case Contrat.STATUT_RESILIE -> status("Résilié", FontAwesomeSolid.BAN, "#64748b");
            default -> status(value, FontAwesomeSolid.QUESTION_CIRCLE, "#64748b");
        };
    }

    public static Node sanctionType(String type) {
        String value = text(type);
        return switch (value) {
            case "RETARD" -> status(value, FontAwesomeSolid.CLOCK, "#d97706");
            case "DEGRADATION" -> status(value, FontAwesomeSolid.WRENCH, "#dc2626");
            default -> status(value, FontAwesomeSolid.TAG, "#64748b");
        };
    }

    public static Node sanctionStatus(String status) {
        String value = text(status);
        return switch (value) {
            case "ACTIVE" -> status("Active", FontAwesomeSolid.EXCLAMATION_TRIANGLE, "#dc2626");
            case "LEVEE" -> status("CLÔTURÉE", FontAwesomeSolid.CHECK_CIRCLE, "#16a34a");
            case "REDUITE" -> status("Réduite", FontAwesomeSolid.MINUS_CIRCLE, "#d97706");
            default -> status(value, FontAwesomeSolid.QUESTION_CIRCLE, "#64748b");
        };
    }

    public static Node activeStatus(boolean active) {
        return active
                ? status("Actif", FontAwesomeSolid.CHECK_CIRCLE, "#16a34a")
                : status("Inactif", FontAwesomeSolid.TIMES_CIRCLE, "#64748b");
    }

    private static String text(String value) {
        return value == null ? "" : value;
    }

    private static Node status(String text, FontAwesomeSolid glyph, String color) {
        HBox graphic = new HBox(6, icon(glyph, color, 14), new Label(text));
        graphic.setAlignment(Pos.CENTER_LEFT);
        Label label = (Label) graphic.getChildren().get(1);
        label.setStyle("-fx-text-fill: " + statusTextColor(color) + "; -fx-font-weight: 600;");
        return graphic;
    }

    private static String statusTextColor(String iconColor) {
        return switch (iconColor) {
            case "#d97706" -> "#92400e";
            case "#dc2626" -> "#b91c1c";
            case "#16a34a" -> "#166534";
            case "#2563eb" -> "#1d4ed8";
            case "#7c3aed" -> "#6b21a8";
            case "#64748b" -> "#475569";
            default -> iconColor;
        };
    }
}
