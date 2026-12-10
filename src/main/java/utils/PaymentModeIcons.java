package utils;

import javafx.geometry.Pos;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import org.kordamp.ikonli.javafx.FontIcon;
import org.kordamp.ikonli.fontawesome5.FontAwesomeSolid;

import java.net.URL;
import java.util.HashMap;
import java.util.Map;

public final class PaymentModeIcons {
    private static final Map<String, String> BRAND_LOGO_PATHS = Map.of(
            "WAVE", "/images/payment/wave-mark.png",
            "ORANGE_MONEY", "/images/payment/orange-money-mark.png",
            "FREE_MONEY", "/images/payment/free-money-wordmark.png"
    );
    private static final Map<String, String> PAYMENT_ILLUSTRATION_PATHS = Map.of(
            "ESPECE", "/images/payment/especes.png",
            "CARTE", "/images/payment/carte-bancaire.png",
            "VIREMENT", "/images/payment/virement.png",
            "CHEQUE", "/images/payment/cheque.png"
    );
    private static final Map<String, Image> BRAND_LOGO_CACHE = new HashMap<>();
    private static final Map<String, Image> PAYMENT_ILLUSTRATION_CACHE = new HashMap<>();

    private PaymentModeIcons() {
    }

    public static Node graphic(String mode) {
        Node brandLogo = brandLogo(mode);
        if (brandLogo != null) {
            return brandLogo;
        }

        Node paymentIllustration = paymentIllustration(mode);
        if (paymentIllustration != null) {
            return paymentIllustration;
        }

        FontIcon icon = new FontIcon(iconFor(mode));
        icon.setIconSize(16);
        icon.setIconColor(javafx.scene.paint.Color.web(colorFor(mode)));

        Label label = new Label(labelFor(mode));
        label.setStyle("-fx-text-fill: #34495e; -fx-font-weight: bold;");

        HBox graphic = new HBox(8, icon, label);
        graphic.setAlignment(Pos.CENTER_LEFT);
        return graphic;
    }

    private static Node paymentIllustration(String mode) {
        String path = mode == null ? null : PAYMENT_ILLUSTRATION_PATHS.get(mode);
        if (path == null) {
            return null;
        }

        Image image = PAYMENT_ILLUSTRATION_CACHE.get(mode);
        if (image == null && !PAYMENT_ILLUSTRATION_CACHE.containsKey(mode)) {
            URL resource = PaymentModeIcons.class.getResource(path);
            if (resource == null) {
                System.err.println("Icône de paiement introuvable : " + path);
                PAYMENT_ILLUSTRATION_CACHE.put(mode, null);
                return null;
            }

            image = new Image(resource.toExternalForm());
            if (image.isError()) {
                System.err.println("Impossible de charger l’icône de paiement : " + path);
                PAYMENT_ILLUSTRATION_CACHE.put(mode, null);
                return null;
            }
            PAYMENT_ILLUSTRATION_CACHE.put(mode, image);
        }

        if (image == null) {
            return null;
        }

        ImageView imageView = new ImageView(image);
        imageView.setFitWidth(24);
        imageView.setFitHeight(24);
        imageView.setPreserveRatio(true);
        imageView.setSmooth(true);
        imageView.setAccessibleText(labelFor(mode));

        Label label = new Label(labelFor(mode));
        label.setStyle("-fx-text-fill: #34495e; -fx-font-weight: bold; -fx-font-size: 12px;");

        HBox graphic = new HBox(6, imageView, label);
        graphic.setAlignment(Pos.CENTER_LEFT);
        graphic.setAccessibleText(labelFor(mode));
        return graphic;
    }

    private static Node brandLogo(String mode) {
        String path = mode == null ? null : BRAND_LOGO_PATHS.get(mode);
        if (path == null) {
            return null;
        }

        Image image = BRAND_LOGO_CACHE.get(mode);
        if (image == null && !BRAND_LOGO_CACHE.containsKey(mode)) {
            URL resource = PaymentModeIcons.class.getResource(path);
            if (resource == null) {
                System.err.println("Logo de paiement introuvable : " + path);
                BRAND_LOGO_CACHE.put(mode, null);
                return null;
            }

            image = new Image(resource.toExternalForm());
            if (image.isError()) {
                System.err.println("Impossible de charger le logo de paiement : " + path);
                BRAND_LOGO_CACHE.put(mode, null);
                return null;
            }
            BRAND_LOGO_CACHE.put(mode, image);
        }

        if (image == null) {
            return null;
        }

        ImageView imageView = new ImageView(image);
        boolean showBrandName = "WAVE".equals(mode) || "ORANGE_MONEY".equals(mode);
        boolean freeMoneyWordmark = "FREE_MONEY".equals(mode);
        imageView.setFitWidth(freeMoneyWordmark ? 58 : showBrandName ? 30 : 28);
        imageView.setFitHeight(28);
        imageView.setPreserveRatio(true);
        imageView.setSmooth(true);
        imageView.setAccessibleText(labelFor(mode));

        if (showBrandName) {
            Label brandName = new Label(labelFor(mode));
            brandName.setStyle("-fx-text-fill: #34495e; -fx-font-weight: bold; -fx-font-size: 12px;");
            HBox graphic = new HBox(6, imageView, brandName);
            graphic.setAlignment(Pos.CENTER_LEFT);
            graphic.setAccessibleText(labelFor(mode));
            return graphic;
        }

        imageView.setAccessibleText(labelFor(mode));
        return imageView;
    }

    public static FontAwesomeSolid iconFor(String mode) {
        if (mode == null) {
            return FontAwesomeSolid.MONEY_BILL_ALT;
        }
        return switch (mode) {
            case "ESPECE" -> FontAwesomeSolid.MONEY_BILL_ALT;
            case "CARTE" -> FontAwesomeSolid.CREDIT_CARD;
            case "VIREMENT" -> FontAwesomeSolid.UNIVERSITY;
            case "CHEQUE" -> FontAwesomeSolid.FILE_ALT;
            case "MOBILE_MONEY", "WAVE", "ORANGE_MONEY", "FREE_MONEY" -> FontAwesomeSolid.MOBILE_ALT;
            default -> FontAwesomeSolid.MONEY_BILL_ALT;
        };
    }

    public static String labelFor(String mode) {
        if (mode == null) {
            return "Autre";
        }
        return switch (mode) {
            case "ESPECE" -> "Espèces";
            case "CARTE" -> "Carte bancaire";
            case "VIREMENT" -> "Virement";
            case "CHEQUE" -> "Chèque";
            case "MOBILE_MONEY" -> "Paiement mobile";
            case "WAVE" -> "Wave";
            case "ORANGE_MONEY" -> "Orange Money";
            case "FREE_MONEY" -> "Free Money";
            default -> mode.replace('_', ' ');
        };
    }

    private static String colorFor(String mode) {
        if (mode == null) {
            return "#64748b";
        }
        return switch (mode) {
            case "ESPECE" -> "#2e8b57";
            case "CARTE" -> "#2563eb";
            case "VIREMENT" -> "#64748b";
            case "CHEQUE" -> "#8b5cf6";
            case "WAVE" -> "#1d4ed8";
            case "ORANGE_MONEY" -> "#ea580c";
            case "FREE_MONEY" -> "#dc2626";
            case "MOBILE_MONEY" -> "#0891b2";
            default -> "#64748b";
        };
    }
}
