package Controller;

import dao.*;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import model.*;
import utils.AsyncDataLoader;
import utils.FormatUtil;
import utils.NotificationManager;
import utils.PDFGenerator;
import utils.PDFSaveDialog;
import view.FactureManagementView;
import view.PaiementDialog;

import java.time.LocalDateTime;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

public class FactureController {

    private FactureManagementView view;
    private FactureDAO factureDAO;
    private ContratDAO contratDAO;
    private ReservationDAO reservationDAO;
    private ClientDao clientDAO;
    private VehiculeDAO vehiculeDAO;
    private PaiementDAO paiementDAO;

    public FactureController(FactureManagementView view) {
        this.view = view;
        this.factureDAO = new FactureDAO();
        this.contratDAO = new ContratDAO();
        this.reservationDAO = new ReservationDAO();
        this.clientDAO = new ClientDao();
        this.vehiculeDAO = new VehiculeDAO();
        this.paiementDAO = new PaiementDAO();

        view.setCallback(new FactureManagementView.FactureCallback() {
            @Override
            public void onMarquerPayee(Facture facture) {
                ouvrirDialoguePaiement(facture);
            }

            @Override
            public void onAnnulerPaiements(Facture facture) {
                annulerPaiements(facture);
            }

            @Override
            public void onTelechargerPDF(Facture facture) {
                telechargerPDF(facture);
            }

            @Override
            public void onDelete(Facture facture) {
                deleteFacture(facture);
            }
        });

        initEventHandlers();
        loadFactures();
    }

    private void initEventHandlers() {
        view.getSearchButton().setOnAction(e -> searchFactures());
        view.getSearchField().setOnAction(e -> searchFactures());
        view.getRefreshButton().setOnAction(e -> loadFactures());
        view.getStatutFilterComboBox().setOnAction(e -> filterByStatut());
    }

    private void loadFactures() {
        AsyncDataLoader.loadTable(view.getFactureTable(), factureDAO::getAll, factures -> {
            view.refreshTable(factures);
            updateStats(factures);
        }, "Aucune facture à afficher.");
    }

    private void searchFactures() {
        String keyword = view.getSearchField().getText().trim();
        if (keyword.isEmpty()) {
            loadFactures();
        } else {
            AsyncDataLoader.loadTable(view.getFactureTable(), () -> factureDAO.search(keyword), factures -> {
                view.refreshTable(factures);
                updateStats(factures);
            }, "Aucune facture trouvée.");
        }
    }

    private void filterByStatut() {
        String statut = view.getStatutFilterComboBox().getValue();
        AsyncDataLoader.loadTable(view.getFactureTable(),
                () -> statut == null || "Tous".equals(statut)
                        ? factureDAO.getAll()
                        : factureDAO.getByStatut(statut), factures -> {
                    view.refreshTable(factures);
                    updateStats(factures);
                }, "Aucune facture à afficher.");
    }

    // ===== OUVRIR LE DIALOGUE DE PAIEMENT =====
    private void ouvrirDialoguePaiement(Facture facture) {
        if (facture == null) return;

        if (Facture.STATUT_PAYEE.equals(facture.getStatut())) {
            NotificationManager.showInfo("ℹ️ Information", "Cette facture est déjà payée !");
            return;
        }

        try {
            PaiementDialog dialog = new PaiementDialog(facture);
            dialog.showAndWait();

            if (!dialog.isValide()) return;

            Paiement paiement = dialog.getPaiement();
            PaiementDAO.EnregistrementResultat resultat = paiementDAO.enregistrerPaiement(paiement);
            if (resultat != PaiementDAO.EnregistrementResultat.SUCCES) {
                String message = switch (resultat) {
                    case FACTURE_INTROUVABLE -> "La facture n'existe plus.";
                    case MONTANT_INVALIDE -> "Le montant du paiement est invalide.";
                    case DEPASSEMENT_SOLDE -> "Le paiement dépasse le solde restant de la facture.";
                    default -> "Le paiement n'a pas pu être enregistré. Aucune modification partielle n'a été conservée.";
                };
                NotificationManager.showError("Paiement non enregistré", message);
                return;
            }

            Facture factureUpdated = factureDAO.getById(facture.getIdFacture());
            if (factureUpdated == null) {
                NotificationManager.showError("Erreur", "Paiement enregistré, mais la facture n'a pas pu être relue.");
                loadFactures();
                return;
            }
            String statut = factureUpdated.getStatut();
            String message = "Paiement enregistré avec succès !\n" +
                    "Montant : " + FormatUtil.formatFCFA(paiement.getMontantPaye()) + "\n" +
                    "Mode : " + paiement.getMode() + "\n" +
                    "Statut facture : " + statut;

            NotificationManager.showSuccess("Paiement enregistré", message);
            loadFactures();

        } catch (Exception ex) {
            System.err.println("❌ EXCEPTION dans ouvrirDialoguePaiement :");
            ex.printStackTrace();
            NotificationManager.showError("Exception",
                    ex.getClass().getSimpleName() + " : " + ex.getMessage());
        }
    }
    private void annulerPaiements(Facture facture) {
        if (facture == null) return;

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Confirmation");
        alert.setHeaderText("Annuler les paiements de la facture #" + facture.getIdFacture() + " ?");
        alert.setContentText("Les paiements seront conservés dans l'historique avec le statut ANNULEE.");

        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            PaiementDAO.AnnulationResultat resultat =
                    paiementDAO.annulerPaiementsPourFacture(facture.getIdFacture());
            switch (resultat) {
                case SUCCES -> {
                    NotificationManager.showInfo("Paiements annulés",
                            "L'historique est conservé et le solde de la facture a été recalculé.");
                    loadFactures();
                }
                case AUCUN_PAIEMENT_VALIDE -> NotificationManager.showInfo("Aucun paiement à annuler",
                        "Cette facture ne contient aucun paiement validé.");
                case FACTURE_INTROUVABLE -> NotificationManager.showError("Erreur",
                        "La facture n'existe plus.");
                case ECHEC -> NotificationManager.showError("Erreur",
                        "Les paiements n'ont pas pu être annulés. Aucune modification partielle n'a été conservée.");
            }
        }
    }

    private void telechargerPDF(Facture facture) {
        if (facture == null) return;

        Contrat contrat = contratDAO.getById(facture.getIdContrat());
        if (contrat == null) {
            NotificationManager.showError("Erreur", "Contrat non trouvé !");
            return;
        }

        Reservation reservation = reservationDAO.getById(contrat.getIdReservation());
        if (reservation == null) {
            NotificationManager.showError("Erreur", "Réservation associée au contrat non trouvée !");
            return;
        }

        Client client = clientDAO.getById(reservation.getIdClient());
        Vehicule vehicule = vehiculeDAO.getById(reservation.getIdVehicule());
        if (client == null || vehicule == null) {
            NotificationManager.showError("Erreur", "Client ou véhicule associé à la facture non trouvé !");
            return;
        }

        try {
            Optional<Path> outputPath = PDFSaveDialog.choosePath(view.getRoot(),
                    "facture_" + facture.getIdFacture() + ".pdf");
            if (outputPath.isEmpty()) return;

            String pdfPath = PDFGenerator.generateFacturePDF(facture, contrat, client, vehicule, outputPath.get());
            NotificationManager.showInformation("PDF enregistré",
                    "Facture #" + facture.getIdFacture() + " générée !\n" +
                            "Montant : " + FormatUtil.formatFCFA(facture.getMontantTotal()) +
                            "\nEnregistrée à : " + pdfPath);
        } catch (java.io.IOException | RuntimeException e) {
            NotificationManager.showErrorMessage("Erreur", "Impossible de générer le PDF : " + e.getMessage());
        }
    }

    private void deleteFacture(Facture facture) {
        if (facture == null) return;

        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.setTitle("Confirmation de suppression");
        alert.setHeaderText("Supprimer la facture #" + facture.getIdFacture() + " ?");
        alert.setContentText("Une facture ayant un paiement ou une sanction liée ne peut pas être supprimée.");

        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            if (factureDAO.delete(facture.getIdFacture())) {
                NotificationManager.showSuccess("Supprimée",
                        "Facture #" + facture.getIdFacture() + " supprimée !");
                loadFactures();
            } else {
                NotificationManager.showError("Suppression refusée",
                        "La facture est liée à un paiement ou à une sanction, ou une erreur SQL est survenue. " +
                                "Son historique est conservé.");
            }
        }
    }

    private void updateStats(List<Facture> factures) {
        int total = factures.size();
        int payees = 0, partielles = 0, impayees = 0;
        double montantTotal = 0, montantPaye = 0, resteAPayer = 0;

        for (Facture f : factures) {
            montantTotal += f.getMontantTotal();
            montantPaye += f.getMontantPaye();
            resteAPayer += f.getResteAPayer();

            switch (f.getStatut()) {
                case Facture.STATUT_PAYEE -> payees++;
                default -> {
                    if (f.isPartiellementPayee()) {
                        partielles++;
                    } else {
                        impayees++;
                    }
                }
            }
        }

        view.updateStats(total, payees, partielles, impayees,
                montantTotal, montantPaye, resteAPayer);
    }
}
