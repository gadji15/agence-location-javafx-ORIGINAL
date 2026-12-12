package utils;

import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.stage.Modality;

public final class FormModalDialog {
    private FormModalDialog() {
    }

    public static Dialog<Void> create(Node ownerNode, Node content, double preferredWidth) {
        Dialog<Void> dialog = new Dialog<>();
        configure(dialog, ownerNode, content, preferredWidth);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CANCEL);
        Node cancelButton = dialog.getDialogPane().lookupButton(ButtonType.CANCEL);
        cancelButton.setVisible(false);
        cancelButton.setManaged(false);
        return dialog;
    }

    public static Dialog<ButtonType> createActionDialog(Node ownerNode, Node content,
                                                         double preferredWidth, ButtonType... buttonTypes) {
        Dialog<ButtonType> dialog = new Dialog<>();
        configure(dialog, ownerNode, content, preferredWidth);
        if (buttonTypes != null && buttonTypes.length > 0) {
            dialog.getDialogPane().getButtonTypes().addAll(buttonTypes);
        }
        return dialog;
    }

    private static void configure(Dialog<?> dialog, Node ownerNode, Node content, double preferredWidth) {
        Scene scene = ownerNode.getScene();
        if (scene == null || scene.getWindow() == null) {
            throw new IllegalStateException("Le formulaire doit être rattaché à une fenêtre avant son ouverture.");
        }

        dialog.initOwner(scene.getWindow());
        dialog.initModality(Modality.WINDOW_MODAL);
        dialog.setResizable(true);

        DialogPane dialogPane = dialog.getDialogPane();
        dialogPane.setHeader(null);
        dialogPane.setContent(content);
        dialogPane.setPrefWidth(preferredWidth);
        dialogPane.setStyle("-fx-background-color: #ffffff; -fx-padding: 10;");
        dialogPane.getStylesheets().addAll(scene.getStylesheets());
    }

    public static void showError(Node ownerNode, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Erreur");
        alert.setHeaderText(null);
        alert.setContentText(message);

        Scene scene = ownerNode.getScene();
        if (scene != null && scene.getWindow() != null) {
            alert.initOwner(scene.getWindow());
        }
        alert.showAndWait();
    }
}
