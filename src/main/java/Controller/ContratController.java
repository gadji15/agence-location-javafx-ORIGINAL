package Controller;

import dao.ClientDao;
import dao.ContratDAO;
import dao.ReservationDAO;
import dao.ParkingDAO;
import dao.VehiculeDAO;
import javafx.scene.control.*;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.geometry.Insets;
import javafx.stage.Screen;
import model.Client;
import model.Contrat;
import model.Reservation;
import model.Vehicule;
import model.Parking;
import utils.AsyncDataLoader;
import utils.FormatUtil;
import utils.FormModalDialog;
import utils.NotificationManager;
import utils.PDFGenerator;
import utils.PDFSaveDialog;
import view.ContratManagementView;

import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.nio.file.Path;

public class ContratController {

    private ContratManagementView view;
    private ContratDAO contratDAO;
    private ReservationDAO reservationDAO;
    private ClientDao clientDAO;
    private VehiculeDAO vehiculeDAO;
    private ParkingDAO parkingDAO;

    public ContratController(ContratManagementView view) {
        this.view = view;
        this.contratDAO = new ContratDAO();
        this.reservationDAO = new ReservationDAO();
        this.clientDAO = new ClientDao();
        this.vehiculeDAO = new VehiculeDAO();
        this.parkingDAO = new ParkingDAO();

        view.setCallback(new ContratManagementView.ContratCallback() {
            @Override
            public void onCloturer(Contrat contrat) {
                showCloturerDialog(contrat);
            }

            @Override
            public void onGenererFacture(Contrat contrat) {
                genererFacture(contrat);
            }

            @Override
            public void onDelete(Contrat contrat) {
                deleteContrat(contrat);
            }
        });

        initEventHandlers();
        loadContrats();
    }

    private void initEventHandlers() {
        view.getSearchButton().setOnAction(e -> searchContrats());
        view.getSearchField().setOnAction(e -> searchContrats());

        view.getRefreshButton().setOnAction(e -> {
            System.out.println("🔄 Rafraîchissement des contrats...");
            loadContrats();
        });

        view.getFilterComboBox().setOnAction(e -> filterContrats());
    }

    private void loadContrats() {
        AsyncDataLoader.loadTable(view.getContratTable(), contratDAO::getAll, contrats -> {
            view.refreshTable(contrats);
            System.out.println("📄 " + contrats.size() + " contrats chargés");
        }, "Aucun contrat à afficher.");
    }

    private void searchContrats() {
        String keyword = view.getSearchField().getText().trim();
        if (keyword.isEmpty()) {
            loadContrats();
        } else {
            AsyncDataLoader.loadTable(view.getContratTable(), () -> contratDAO.search(keyword),
                    view::refreshTable, "Aucun contrat trouvé.");
        }
    }

    private void filterContrats() {
        String filter = view.getFilterComboBox().getValue();
        AsyncDataLoader.loadTable(view.getContratTable(), () -> {
            if (filter == null || "Tous".equals(filter)) return contratDAO.getAll();
            if ("En cours".equals(filter)) return contratDAO.getByStatut(Contrat.STATUT_EN_COURS);
            if ("Terminés".equals(filter)) return contratDAO.getByStatut(Contrat.STATUT_TERMINE);
            if ("Résiliés".equals(filter)) return contratDAO.getByStatut(Contrat.STATUT_RESILIE);
            return contratDAO.getAll();
        }, view::refreshTable, "Aucun contrat à afficher.");
    }

    // ===== CLÔTURE DU CONTRAT AVEC GÉNÉRATION AUTO FACTURE + SANCTION =====
    private void showCloturerDialog(Contrat contrat) {
        Reservation reservation = reservationDAO.getById(contrat.getIdReservation());
        if (reservation == null) {
            NotificationManager.showError("Clôture impossible",
                    "La réservation liée à ce contrat est introuvable.");
            return;
        }
        Vehicule vehicule = vehiculeDAO.getById(reservation.getIdVehicule());
        if (vehicule == null) {
            NotificationManager.showError("Clôture impossible",
                    "Le véhicule lié à ce contrat est introuvable.");
            return;
        }

        int dernierKilometrageEnregistre = vehicule.getKilometrage();
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(20));
        grid.setStyle("-fx-background-color: #f8f9fa; -fx-background-radius: 8; "
                + "-fx-border-color: #e0e5ec; -fx-border-radius: 8; -fx-border-width: 1;");

        int row = 0;

        Label contratLabel = clotureLabel("Contrat #" + contrat.getIdContrat()
                + " — " + vehicule.getFullName());
        contratLabel.setStyle("-fx-font-size: 15; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
        grid.add(contratLabel, 0, row, 2, 1);

        row++;
        ComboBox<Parking> parkingRetourCombo = new ComboBox<>();
        List<Parking> parkingsActifs = parkingDAO.getActiveParkings();
        parkingRetourCombo.getItems().setAll(parkingsActifs);
        parkingRetourCombo.setMaxWidth(Double.MAX_VALUE);
        parkingRetourCombo.setPromptText("Choisir le parking où le véhicule est rendu");
        Map<Integer, Integer> placesDisponibles = new HashMap<>();
        for (Parking parking : parkingsActifs) {
            placesDisponibles.put(parking.getIdParking(), parkingDAO.getAvailableSpaces(parking.getIdParking()));
        }
        parkingRetourCombo.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(Parking parking, boolean empty) {
                super.updateItem(parking, empty);
                if (empty || parking == null) {
                    setText(null);
                    setDisable(false);
                } else {
                    int places = placesDisponibles.getOrDefault(parking.getIdParking(), 0);
                    boolean dejaAffecte = vehicule.getIdParking() != null
                            && vehicule.getIdParking() == parking.getIdParking();
                    setText(parking.getNom() + " — " + (dejaAffecte
                            ? "parking actuel du véhicule" : places == 0 ? "complet" : places + " place(s) libre(s)"));
                    setDisable(places == 0 && !dejaAffecte);
                }
            }
        });
        Parking parkingRetourPrevu = parkingDAO.getActiveUniqueByName(reservation.getLieuRetour());
        if (parkingRetourPrevu != null) {
            for (Parking parking : parkingsActifs) {
                if (parking.getIdParking() == parkingRetourPrevu.getIdParking()
                        && (placesDisponibles.getOrDefault(parking.getIdParking(), 0) > 0
                        || (vehicule.getIdParking() != null && vehicule.getIdParking() == parking.getIdParking()))) {
                    parkingRetourCombo.setValue(parking);
                    break;
                }
            }
        }
        grid.add(clotureLabel("Parking de retour * :"), 0, row);
        grid.add(parkingRetourCombo, 1, row);
        Label parkingHelp = clotureLabel("Le véhicule sera affecté à ce parking après validation de la clôture.");
        parkingHelp.setStyle("-fx-font-size: 11; -fx-text-fill: #526773;");
        grid.add(parkingHelp, 0, row + 1, 2, 1);
        parkingRetourCombo.valueProperty().addListener((obs, oldParking, newParking) -> {
            if (newParking == null) {
                parkingHelp.setText("Sélectionnez le lieu où le véhicule est physiquement rendu.");
                return;
            }
            parkingHelp.setText("Places libres actuellement : "
                    + placesDisponibles.getOrDefault(newParking.getIdParking(), 0)
                    + ". L’enregistrement revérifiera la capacité.");
        });

        row += 2;
        VBox kilometrageReference = new VBox(5);
        kilometrageReference.setPadding(new Insets(11));
        kilometrageReference.setStyle("-fx-background-color: #eef6fb; -fx-background-radius: 6; "
                + "-fx-border-color: #c9e2f2; -fx-border-radius: 6;");
        Label referenceLabel = clotureLabel("Dernier relevé enregistré : "
                + formatKilometrage(dernierKilometrageEnregistre) + " km");
        referenceLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #245b78;");
        Label referenceHelp = clotureLabel("Repère issu de la fiche véhicule. Relevez le compteur physique au retour.");
        referenceHelp.setWrapText(true);
        referenceHelp.setStyle("-fx-font-size: 11; -fx-text-fill: #526773;");
        kilometrageReference.getChildren().addAll(referenceLabel, referenceHelp);
        grid.add(kilometrageReference, 0, row, 2, 1);

        row++;
        ComboBox<String> etatRetourCombo = new ComboBox<>();
        etatRetourCombo.getItems().addAll("BON", "MOYEN", "MAUVAIS");
        etatRetourCombo.setValue("BON");
        grid.add(clotureLabel("État du retour * :"), 0, row);
        grid.add(etatRetourCombo, 1, row);

        row++;
        TextField kilometrageField = new TextField();
        kilometrageField.setPromptText("Lecture réelle du compteur (km)");
        kilometrageField.setPrefWidth(250);
        grid.add(clotureLabel("Kilométrage au retour * :"), 0, row);
        grid.add(kilometrageField, 1, row);

        row++;
        Label kilometrageEcartLabel = clotureLabel("Écart avec le dernier relevé : à saisir");
        kilometrageEcartLabel.setStyle("-fx-font-size: 11; -fx-text-fill: #64748b;");
        grid.add(kilometrageEcartLabel, 0, row, 2, 1);

        kilometrageField.textProperty().addListener((obs, oldValue, newValue) -> {
            try {
                int kilometrageRetour = Integer.parseInt(newValue.trim());
                if (kilometrageRetour < dernierKilometrageEnregistre) {
                    kilometrageEcartLabel.setText("La valeur doit être au moins égale au dernier relevé ("
                            + formatKilometrage(dernierKilometrageEnregistre) + " km).");
                    kilometrageEcartLabel.setStyle("-fx-font-size: 11; -fx-text-fill: #c0392b;");
                } else {
                    kilometrageEcartLabel.setText("Écart avec le dernier relevé : "
                            + formatKilometrage(kilometrageRetour - dernierKilometrageEnregistre) + " km");
                    kilometrageEcartLabel.setStyle("-fx-font-size: 11; -fx-text-fill: #64748b;");
                }
            } catch (NumberFormatException e) {
                kilometrageEcartLabel.setText("Saisissez la valeur lue sur le compteur du véhicule.");
                kilometrageEcartLabel.setStyle("-fx-font-size: 11; -fx-text-fill: #64748b;");
            }
        });

        row++;
        int nombreJours = (int) java.time.Duration.between(
                contrat.getDateDebutEffective(),
                contrat.getDateFinEffective()
        ).toDays() + 1;
        Label nombreJoursLabel = clotureLabel(nombreJours + " jour(s)");
        nombreJoursLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #34495e;");
        grid.add(clotureLabel("Nombre de jours :"), 0, row);
        grid.add(nombreJoursLabel, 1, row);

        row++;
        TextField prixJournalierField = new TextField(String.valueOf((int) contrat.getPrixJournalier()));
        grid.add(clotureLabel("Prix journalier :"), 0, row);
        grid.add(prixJournalierField, 1, row);

        row++;
        grid.add(new Separator(), 0, row, 2, 1);

        row++;
        Label montantProvisoireLabel = clotureLabel("MONTANT PROVISOIRE (à la réservation)");
        montantProvisoireLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #3498db; -fx-font-size: 13;");
        grid.add(montantProvisoireLabel, 0, row, 2, 1);

        row++;
        Label montantProvisoireValue = clotureLabel(FormatUtil.formatFCFA(contrat.getMontantProvisoire()));
        montantProvisoireValue.setStyle("-fx-font-weight: bold; -fx-text-fill: #2c3e50; -fx-font-size: 14;");
        grid.add(clotureLabel("Montant initial :"), 0, row);
        grid.add(montantProvisoireValue, 1, row);

        row++;
        grid.add(new Separator(), 0, row, 2, 1);

        row++;
        Label fraisLabel = clotureLabel("FRAIS SUPPLÉMENTAIRES (FCFA)");
        fraisLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #e74c3c; -fx-font-size: 13;");
        grid.add(fraisLabel, 0, row, 2, 1);

        TextField fraisRetourField = new TextField("0");
        TextField fraisCarburantField = new TextField("0");
        TextField fraisRetardField = new TextField("0");
        TextField fraisDegradationField = new TextField("0");
        TextField remiseField = new TextField("0");

        row++;
        GridPane fraisGrid = new GridPane();
        fraisGrid.setHgap(10);
        fraisGrid.setVgap(8);
        fraisGrid.add(clotureLabel("Retour différé :"), 0, 0);
        fraisGrid.add(fraisRetourField, 1, 0);
        fraisGrid.add(clotureLabel("Carburant :"), 2, 0);
        fraisGrid.add(fraisCarburantField, 3, 0);
        fraisGrid.add(clotureLabel("Retard :"), 0, 1);
        fraisGrid.add(fraisRetardField, 1, 1);
        fraisGrid.add(clotureLabel("Dégradation :"), 2, 1);
        fraisGrid.add(fraisDegradationField, 3, 1);
        fraisGrid.add(clotureLabel("Remise :"), 0, 2);
        fraisGrid.add(remiseField, 1, 2);
        GridPane.setHgrow(fraisRetourField, Priority.ALWAYS);
        GridPane.setHgrow(fraisCarburantField, Priority.ALWAYS);
        GridPane.setHgrow(fraisRetardField, Priority.ALWAYS);
        GridPane.setHgrow(fraisDegradationField, Priority.ALWAYS);
        GridPane.setHgrow(remiseField, Priority.ALWAYS);
        fraisGrid.getColumnConstraints().addAll(
                new ColumnConstraints(105), new ColumnConstraints(120),
                new ColumnConstraints(95), new ColumnConstraints(120));
        grid.add(fraisGrid, 0, row, 2, 1);

        row++;
        grid.add(new Separator(), 0, row, 2, 1);

        row++;
        Label recapLabel = clotureLabel("RÉCAPITULATIF");
        recapLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #2c3e50; -fx-font-size: 14;");
        grid.add(recapLabel, 0, row, 2, 1);

        row++;
        Label montantTotalLabel = new Label("0 FCFA");
        montantTotalLabel.setStyle("-fx-font-weight: bold; -fx-text-fill: #2ecc71; -fx-font-size: 18;");
        grid.add(clotureLabel("MONTANT FINAL :"), 0, row);
        grid.add(montantTotalLabel, 1, row);

        row++;
        Label variationLabel = clotureLabel("");
        variationLabel.setStyle("-fx-text-fill: #7f8c8d; -fx-font-size: 12; -fx-font-style: italic;");
        grid.add(variationLabel, 0, row, 2, 1);

        double montantProvisoire = contrat.getMontantProvisoire();

        Runnable calculerMontant = () -> {
            try {
                double prix = parseDouble(prixJournalierField.getText());
                double fraisRetour = parseDouble(fraisRetourField.getText());
                double fraisCarburant = parseDouble(fraisCarburantField.getText());
                double fraisRetard = parseDouble(fraisRetardField.getText());
                double fraisDegradation = parseDouble(fraisDegradationField.getText());
                double remise = parseDouble(remiseField.getText());

                double sousTotal = prix * nombreJours;
                double montantTotal = sousTotal + fraisRetour + fraisCarburant +
                        fraisRetard + fraisDegradation - remise;

                montantTotalLabel.setText(FormatUtil.formatFCFA(montantTotal));

                double variation = montantTotal - montantProvisoire;
                if (variation > 0) {
                    variationLabel.setText("+" + FormatUtil.formatFCFA(variation) + " (frais supplémentaires)");
                    variationLabel.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 12; -fx-font-style: italic;");
                } else if (variation < 0) {
                    variationLabel.setText(FormatUtil.formatFCFA(variation) + " (remise appliquée)");
                    variationLabel.setStyle("-fx-text-fill: #2ecc71; -fx-font-size: 12; -fx-font-style: italic;");
                } else {
                    variationLabel.setText("Aucun changement");
                    variationLabel.setStyle("-fx-text-fill: #7f8c8d; -fx-font-size: 12; -fx-font-style: italic;");
                }
            } catch (Exception e) {
                // Ignorer
            }
        };

        prixJournalierField.textProperty().addListener((obs, old, val) -> calculerMontant.run());
        fraisRetourField.textProperty().addListener((obs, old, val) -> calculerMontant.run());
        fraisCarburantField.textProperty().addListener((obs, old, val) -> calculerMontant.run());
        fraisRetardField.textProperty().addListener((obs, old, val) -> calculerMontant.run());
        fraisDegradationField.textProperty().addListener((obs, old, val) -> calculerMontant.run());
        remiseField.textProperty().addListener((obs, old, val) -> calculerMontant.run());

        calculerMontant.run();

        javafx.stage.Window owner = view.getRoot().getScene() == null
                ? null : view.getRoot().getScene().getWindow();
        Screen screen = owner == null
                ? Screen.getPrimary()
                : Screen.getScreensForRectangle(owner.getX(), owner.getY(), owner.getWidth(), owner.getHeight())
                        .stream().findFirst().orElse(Screen.getPrimary());
        double screenWidth = screen.getVisualBounds().getWidth();
        double screenHeight = screen.getVisualBounds().getHeight();
        ScrollPane scrollPane = new ScrollPane(grid);
        scrollPane.setFitToWidth(true);
        scrollPane.setFitToHeight(false);
        scrollPane.setPannable(true);
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scrollPane.setMinViewportHeight(0);
        scrollPane.setPrefViewportHeight(Math.min(620, screenHeight * 0.68));

        Dialog<ButtonType> dialog = FormModalDialog.createActionDialog(view.getRoot(), scrollPane,
                Math.min(780, screenWidth * 0.9), ButtonType.OK, ButtonType.CANCEL);
        dialog.setTitle("Clôture du contrat");
        DialogPane dialogPane = dialog.getDialogPane();
        dialogPane.setMaxHeight(screenHeight * 0.88);

        Optional<ButtonType> result = dialog.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            Parking parkingRetour = parkingRetourCombo.getValue();
            if (parkingRetour == null) {
                NotificationManager.showError("Parking requis", "Sélectionnez un parking de retour actif.");
                return;
            }
            String etatRetour = etatRetourCombo.getValue();
            String kmStr = kilometrageField.getText().trim();

            if (etatRetour == null || kmStr.isEmpty()) {
                NotificationManager.showError("Erreur", "Tous les champs sont obligatoires !");
                return;
            }

            int kilometrageFinal;
            try {
                kilometrageFinal = Integer.parseInt(kmStr);
            } catch (NumberFormatException e) {
                NotificationManager.showError("Erreur", "Le kilométrage doit être un nombre valide !");
                return;
            }

            final double prix;
            final double fraisRetour;
            final double fraisCarburant;
            final double fraisRetard;
            final double fraisDegradation;
            final double remise;
            try {
                prix = parseDouble(prixJournalierField.getText());
                fraisRetour = parseDouble(fraisRetourField.getText());
                fraisCarburant = parseDouble(fraisCarburantField.getText());
                fraisRetard = parseDouble(fraisRetardField.getText());
                fraisDegradation = parseDouble(fraisDegradationField.getText());
                remise = parseDouble(remiseField.getText());
            } catch (NumberFormatException e) {
                NotificationManager.showError("Montant invalide",
                        "Saisissez un nombre valide dans chaque champ de montant.");
                return;
            }

            double montantTotal = prix * nombreJours + fraisRetour + fraisCarburant
                    + fraisRetard + fraisDegradation - remise;
            if (!Double.isFinite(montantTotal) || prix < 0 || fraisRetour < 0
                    || fraisCarburant < 0 || fraisRetard < 0 || fraisDegradation < 0
                    || remise < 0 || montantTotal < 0) {
                NotificationManager.showError("Montant invalide",
                        "Les montants doivent être positifs ou nuls et le total ne peut pas être négatif.");
                return;
            }

            ContratDAO.ClotureResultat cloture = contratDAO.cloturerAvecFacture(
                    contrat.getIdContrat(), etatRetour, kilometrageFinal, nombreJours, prix,
                    fraisRetour, fraisCarburant, fraisRetard, fraisDegradation, remise,
                    parkingRetour.getIdParking());
            switch (cloture) {
                case SUCCES -> {
                    NotificationManager.showSuccess("Contrat clôturé",
                            "Contrat #" + contrat.getIdContrat() + " clôturé.\n"
                                    + "Montant total : " + FormatUtil.formatFCFA(montantTotal) + "\n"
                                    + "Facture générée automatiquement"
                                    + (fraisDegradation > 0 ? "\nSanction créée pour dégradation" : ""));
                    loadContrats();
                }
                case CONTRAT_INTROUVABLE -> NotificationManager.showError("Clôture impossible",
                        "Le contrat n’existe plus. Actualisez la liste puis réessayez.");
                case CONTRAT_DEJA_CLOTURE -> NotificationManager.showError("Clôture impossible",
                        "Ce contrat n’est plus en cours. Actualisez la liste.");
                case FACTURE_EXISTANTE -> NotificationManager.showError("Clôture impossible",
                        "Une facture existe déjà pour ce contrat. Aucune modification n’a été appliquée.");
                case KILOMETRAGE_INVALIDE -> NotificationManager.showError("Kilométrage invalide",
                        "Le kilométrage final doit être supérieur ou égal au kilométrage actuel du véhicule.");
                case MONTANT_INVALIDE -> NotificationManager.showError("Montant invalide",
                        "Vérifiez les montants, la durée et le kilométrage saisis.");
                case PARKING_INTROUVABLE -> NotificationManager.showError("Parking introuvable",
                        "Le parking sélectionné n’existe plus. Actualisez puis recommencez.");
                case PARKING_INACTIF -> NotificationManager.showError("Parking inactif",
                        "Choisissez un parking actuellement actif.");
                case PARKING_COMPLET -> {
                    NotificationManager.showError("Parking complet",
                            "Ce parking n’a plus de place disponible. Choisissez un autre parking pour terminer la clôture.");
                    showCloturerDialog(contrat);
                }
                default -> NotificationManager.showError("Clôture échouée",
                        "La clôture complète n’a pas abouti. Aucune confirmation ne peut être affichée.");
            }
        }
    }

    private Label clotureLabel(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-text-fill: #34495e;");
        return label;
    }

    // ===== LIBÉRATION DU VÉHICULE APRÈS CLÔTURE =====
    private void libererVehiculeApresCloture(int reservationId) {
        Reservation reservation = reservationDAO.getById(reservationId);
        if (reservation == null) return;

        Vehicule vehicule = vehiculeDAO.getById(reservation.getIdVehicule());
        if (vehicule != null) {
            System.out.println("🔍 Libération véhicule #" + vehicule.getIdVehicule());
            System.out.println("   Statut actuel : " + vehicule.getStatut());

            if ("RESERVE".equals(vehicule.getStatut()) || "LOUE".equals(vehicule.getStatut())) {
                boolean success = vehiculeDAO.updateStatut(vehicule.getIdVehicule(), "DISPONIBLE");
                if (success) {
                    System.out.println("   ✅ Véhicule #" + vehicule.getIdVehicule() + " → DISPONIBLE");
                }
            }
        }
    }

    // ===== GÉNÉRATION MANUELLE DE FACTURE =====
    private void genererFacture(Contrat contrat) {
        Reservation reservation = reservationDAO.getById(contrat.getIdReservation());
        if (reservation == null) {
            NotificationManager.showError("Erreur", "Réservation non trouvée !");
            return;
        }

        Client client = clientDAO.getById(reservation.getIdClient());
        Vehicule vehicule = vehiculeDAO.getById(reservation.getIdVehicule());

        if (client == null || vehicule == null) {
            NotificationManager.showError("Erreur", "Client ou véhicule non trouvé !");
            return;
        }

        try {
            Optional<Path> outputPath = PDFSaveDialog.choosePath(view.getRoot(),
                    "contrat_" + contrat.getIdContrat() + ".pdf");
            if (outputPath.isEmpty()) return;

            String pdfPath = PDFGenerator.generateContratPDF(contrat, client, vehicule, outputPath.get());
            NotificationManager.showInformation("PDF enregistré",
                    "Le contrat #" + contrat.getIdContrat() + " a été généré en PDF.\n" +
                            "Montant : " + FormatUtil.formatFCFA(contrat.getMontantTotal()) +
                            "\nEnregistré à : " + pdfPath);
        } catch (java.io.IOException | RuntimeException e) {
            NotificationManager.showErrorMessage("Erreur", "Impossible de générer le PDF : " + e.getMessage());
        }
    }

    private void deleteContrat(Contrat contrat) {
        if (contrat == null) return;

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Confirmation de suppression");
        alert.setHeaderText("Supprimer le contrat #" + contrat.getIdContrat() + " ?");
        alert.setContentText("Seul un contrat résilié sans facture ni sanction peut être supprimé. " +
                "La réservation liée sera conservée.");

        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            if (contratDAO.delete(contrat.getIdContrat())) {
                libererVehiculeApresCloture(contrat.getIdReservation());
                NotificationManager.showSuccess("Supprimé",
                        "Contrat #" + contrat.getIdContrat() + " supprimé !");
                loadContrats();
            } else {
                NotificationManager.showError("Suppression refusée",
                        "Le contrat doit être résilié et ne pas avoir de facture ou de sanction liée.");
            }
        }
    }

    private double parseDouble(String value) {
        if (value == null || value.isBlank()) throw new NumberFormatException("Montant vide");
        return Double.parseDouble(value.trim());
    }

    private String formatKilometrage(int kilometrage) {
        return java.text.NumberFormat.getIntegerInstance(java.util.Locale.FRANCE).format(kilometrage);
    }
}
