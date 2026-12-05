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
        Scene scene = ownerNode.getScene();
        if (scene == null || scene.getWindow() == null) {
            throw new IllegalStateException("Le formulaire doit être rattaché à une fenêtre avant son ouverture.");
        }

        Dialog<Void> dialog = new Dialog<>();
        dialog.initOwner(scene.getWindow());
        dialog.initModality(Modality.WINDOW_MODAL);
        dialog.setResizable(true);

        DialogPane dialogPane = dialog.getDialogPane();
        dialogPane.setHeader(null);
        dialogPane.setContent(content);
        dialogPane.getButtonTypes().add(ButtonType.CANCEL);
        Node cancelButton = dialogPane.lookupButton(ButtonType.CANCEL);
        cancelButton.setVisible(false);
        cancelButton.setManaged(false);
        dialogPane.setPrefWidth(preferredWidth);
        dialogPane.setStyle("-fx-background-color: #ffffff; -fx-padding: 10;");
        dialogPane.getStylesheets().addAll(scene.getStylesheets());
        return dialog;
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
