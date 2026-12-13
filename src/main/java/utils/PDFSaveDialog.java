package utils;

import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.stage.FileChooser;
import javafx.stage.Window;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;

/** Shared native "Save as" dialog for generated PDF documents. */
public final class PDFSaveDialog {
    private static Path lastUsedDirectory;

    private PDFSaveDialog() {
    }

    public static Optional<Path> choosePath(Node ownerNode, String suggestedFileName) {
        Scene scene = ownerNode == null ? null : ownerNode.getScene();
        Window owner = scene == null ? null : scene.getWindow();
        if (owner == null) {
            throw new IllegalStateException("La fenêtre d’enregistrement doit être rattachée à une fenêtre active.");
        }

        FileChooser chooser = new FileChooser();
        chooser.setTitle("Enregistrer le PDF");
        FileChooser.ExtensionFilter pdfFilter =
                new FileChooser.ExtensionFilter("Fichier PDF (*.pdf)", "*.pdf");
        chooser.getExtensionFilters().add(pdfFilter);
        chooser.setSelectedExtensionFilter(pdfFilter);
        chooser.setInitialFileName(ensurePdfExtension(suggestedFileName).toString());

        Path initialDirectory = usableDirectory(lastUsedDirectory)
                ? lastUsedDirectory : defaultDirectory();
        if (usableDirectory(initialDirectory)) {
            chooser.setInitialDirectory(initialDirectory.toFile());
        }

        File selectedFile = chooser.showSaveDialog(owner);
        if (selectedFile == null) {
            return Optional.empty();
        }

        Path selectedPath = ensurePdfExtension(selectedFile.toPath());
        Path parent = selectedPath.toAbsolutePath().normalize().getParent();
        if (usableDirectory(parent)) {
            lastUsedDirectory = parent;
        }
        return Optional.of(selectedPath);
    }

    private static Path ensurePdfExtension(String fileName) {
        String normalizedName = fileName == null || fileName.isBlank() ? "document.pdf" : fileName.trim();
        if (!normalizedName.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            normalizedName += ".pdf";
        }
        return Path.of(normalizedName);
    }

    private static Path ensurePdfExtension(Path path) {
        String fileName = path.getFileName() == null ? "document" : path.getFileName().toString();
        if (!fileName.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            return path.resolveSibling(fileName + ".pdf");
        }
        return path;
    }

    private static Path defaultDirectory() {
        Path home = Path.of(System.getProperty("user.home", ".")).toAbsolutePath().normalize();
        Path documents = home.resolve("Documents");
        return usableDirectory(documents) ? documents : home;
    }

    private static boolean usableDirectory(Path directory) {
        return directory != null && Files.isDirectory(directory);
    }
}
