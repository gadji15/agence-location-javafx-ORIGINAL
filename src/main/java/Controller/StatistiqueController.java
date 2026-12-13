package Controller;

import dao.StatistiqueDAO;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import utils.AsyncDataLoader;
import utils.FormatUtil;
import view.StatistiqueView;
import view.TableViewSupport;

import java.sql.SQLException;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class StatistiqueController {

    private static final String[] MONTH_LABELS = {
            "Jan", "Fév", "Mar", "Avr", "Mai", "Juin",
            "Juil", "Aoû", "Sep", "Oct", "Nov", "Déc"
    };

    private final StatistiqueView view;
    private final StatistiqueDAO statistiqueDAO;
    private final NumberFormat numberFormat;
    private int requestGeneration;

    private static final class StatsSnapshot {
        private final Map<String, Object> generalStats;
        private final List<Map<String, Object>> monthlyEvolution;
        private final Map<String, Integer> statusDistribution;
        private final List<Map<String, Object>> topVehicles;
        private final List<Map<String, Object>> topClients;

        private StatsSnapshot(Map<String, Object> generalStats, List<Map<String, Object>> monthlyEvolution,
                              Map<String, Integer> statusDistribution, List<Map<String, Object>> topVehicles,
                              List<Map<String, Object>> topClients) {
            this.generalStats = generalStats;
            this.monthlyEvolution = monthlyEvolution;
            this.statusDistribution = statusDistribution;
            this.topVehicles = topVehicles;
            this.topClients = topClients;
        }
    }

    public StatistiqueController(StatistiqueView view) {
        this.view = view;
        this.statistiqueDAO = new StatistiqueDAO();
        this.numberFormat = NumberFormat.getNumberInstance(Locale.FRANCE);
        initEventHandlers();
        loadStats();
    }

    private void initEventHandlers() {
        view.getActualiserButton().setOnAction(e -> loadStats());
        view.getAnneeComboBox().setOnAction(e -> loadStats());
        view.getMoisComboBox().setOnAction(e -> loadStats());
    }

    private void loadStats() {
        Integer yearSelection = view.getAnneeComboBox().getValue();
        int year = yearSelection == null ? java.time.Year.now().getValue() : yearSelection;
        Integer month = selectedMonth();
        int generation = ++requestGeneration;
        view.setDataStatus("Chargement des statistiques…", false);

        AsyncDataLoader.load(() -> queryStats(year, month), snapshot -> {
            if (generation != requestGeneration) return;
            loadGeneralStats(snapshot.generalStats);
            loadMonthlyChart(snapshot.monthlyEvolution, year, month);
            loadPieChart(snapshot.statusDistribution);
            loadTopVehicules(snapshot.topVehicles);
            loadTopClients(snapshot.topClients);
            view.setDataStatus("", false);
        }, exception -> {
            if (generation != requestGeneration) return;
            clearDashboard();
            view.setDataStatus("Impossible de charger les statistiques : " + exception.getMessage(), true);
        });
    }

    private StatsSnapshot queryStats(int year, Integer month) {
        try {
            Map<String, Object> generalStats = statistiqueDAO.getGeneralStats(year, month);
            List<Map<String, Object>> monthlyEvolution = statistiqueDAO.getMonthlyEvolution(year, month);
            Map<String, Integer> statusDistribution =
                    statistiqueDAO.getReservationStatusDistribution(year, month);
            List<Map<String, Object>> topVehicles = statistiqueDAO.getTopVehicules(year, month);
            List<Map<String, Object>> topClients = statistiqueDAO.getTopClients(year, month);
            return new StatsSnapshot(generalStats, monthlyEvolution, statusDistribution, topVehicles, topClients);
        } catch (SQLException exception) {
            throw new IllegalStateException("Échec de lecture des statistiques.", exception);
        }
    }

    private Integer selectedMonth() {
        int selectionIndex = view.getMoisComboBox().getSelectionModel().getSelectedIndex();
        return selectionIndex <= 0 ? null : selectionIndex;
    }

    private void loadGeneralStats(Map<String, Object> stats) {
        double revenue = ((Number) stats.get("caTotal")).doubleValue();
        int clients = ((Number) stats.get("totalClients")).intValue();
        int vehicles = ((Number) stats.get("totalVehicules")).intValue();
        int reservations = ((Number) stats.get("totalReservations")).intValue();

        view.getCaTotalLabel().setText(FormatUtil.formatFCFA(revenue));
        view.getTotalClientsLabel().setText(numberFormat.format(clients));
        view.getTotalVehiculesLabel().setText(numberFormat.format(vehicles));
        view.getTotalReservationsLabel().setText(numberFormat.format(reservations));
    }

    private void loadMonthlyChart(List<Map<String, Object>> evolution, int year, Integer month) {
        BarChart<String, Number> chart = view.getMonthlyChart();
        view.setMonthlyChartYear(year);
        chart.getData().clear();
        XYChart.Series<String, Number> reservations = new XYChart.Series<>();
        reservations.setName("Réservations");
        int[] totalsByMonth = new int[12];

        for (Map<String, Object> row : evolution) {
            int monthNumber = ((Number) row.get("mois")).intValue();
            int total = ((Number) row.get("total")).intValue();
            if (monthNumber >= 1 && monthNumber <= 12) {
                totalsByMonth[monthNumber - 1] = Math.max(0, total);
            }
        }

        int firstMonth = month == null ? 1 : month;
        int lastMonth = month == null ? 12 : month;
        int maximum = 0;
        int totalForPeriod = 0;
        for (int monthNumber = firstMonth; monthNumber <= lastMonth; monthNumber++) {
            int total = totalsByMonth[monthNumber - 1];
            reservations.getData().add(new XYChart.Data<>(MONTH_LABELS[monthNumber - 1], total));
            maximum = Math.max(maximum, total);
            totalForPeriod += total;
        }

        chart.getData().add(reservations);
        view.configureMonthlyYAxis(maximum);
        view.refreshMonthlyAxisLabels();
        view.setMonthlyChartEmpty(totalForPeriod == 0);
        String period = month == null ? "Année " + year : view.getMoisComboBox().getValue() + " " + year;
        chart.setTitle("Réservations — " + period);
    }

    private void loadPieChart(Map<String, Integer> distribution) {
        PieChart pieChart = view.getStatusPieChart();
        List<Map.Entry<String, Integer>> orderedEntries = distribution.entrySet().stream()
                .filter(entry -> entry.getValue() != null && entry.getValue() > 0)
                .sorted(java.util.Comparator
                        .comparingInt((Map.Entry<String, Integer> entry) -> statusOrder(entry.getKey()))
                        .thenComparing(Map.Entry::getKey))
                .toList();

        List<PieChart.Data> chartData = new java.util.ArrayList<>();
        List<String> legendLabels = new java.util.ArrayList<>();
        int total = orderedEntries.stream().mapToInt(Map.Entry::getValue).sum();
        NumberFormat percentFormat = NumberFormat.getNumberInstance(Locale.FRANCE);
        percentFormat.setMinimumFractionDigits(1);
        percentFormat.setMaximumFractionDigits(1);
        for (Map.Entry<String, Integer> entry : orderedEntries) {
            String label = statusLabel(entry.getKey());
            int count = entry.getValue();
            double share = total == 0 ? 0 : count * 100.0 / total;
            String percent = percentFormat.format(share);

            PieChart.Data slice = new PieChart.Data(label, count);
            Tooltip tooltip = new Tooltip(label + " : " + count + " réservation(s) sur "
                    + total + " (" + percent + " %)");
            slice.nodeProperty().addListener((observable, oldNode, newNode) -> {
                if (newNode != null) Tooltip.install(newNode, tooltip);
            });
            chartData.add(slice);
            legendLabels.add(label + " : " + percent + " %");
        }

        // Remplacer le jeu complet en une seule opération évite les états
        // transitoires où PieChart tente de repositionner ses étiquettes.
        pieChart.setData(FXCollections.observableArrayList(chartData));
        view.setStatusLegend(legendLabels, total);
        pieChart.setTitle(pieChart.getData().isEmpty()
                ? "Aucune réservation pour la période sélectionnée"
                : "Réservations par statut");
    }

    private int statusOrder(String status) {
        return switch (status) {
            case "VALIDE" -> 0;
            case "EN_ATTENTE" -> 1;
            case "REFUSEE" -> 2;
            case "ANNULEE" -> 3;
            default -> 4;
        };
    }

    private String statusLabel(String status) {
        return switch (status) {
            case "EN_ATTENTE" -> "En attente";
            case "VALIDE" -> "Validée";
            case "REFUSEE" -> "Refusée";
            case "ANNULEE" -> "Annulée";
            default -> status.replace('_', ' ');
        };
    }

    private void loadTopVehicules(List<Map<String, Object>> topVehicules) {
        TableView<Map<String, Object>> table = view.getTopVehiculesTable();
        table.getItems().setAll(topVehicules);
        table.getColumns().clear();

        TableColumn<Map<String, Object>, Object> makeColumn = column("Marque", "marque", 120);
        TableColumn<Map<String, Object>, Object> modelColumn = column("Modèle", "modele", 120);
        TableColumn<Map<String, Object>, Object> plateColumn =
                column("Immatriculation", "immatriculation", 130);
        TableColumn<Map<String, Object>, Object> rentalsColumn =
                column("Locations", "nb_locations", 100);
        table.getColumns().addAll(makeColumn, modelColumn, plateColumn, rentalsColumn);
        TableViewSupport.configureResponsive(table);
    }

    private void loadTopClients(List<Map<String, Object>> topClients) {
        TableView<Map<String, Object>> table = view.getTopClientsTable();
        table.getItems().setAll(topClients);
        table.getColumns().clear();

        TableColumn<Map<String, Object>, Object> nameColumn = column("Nom", "nom", 120);
        TableColumn<Map<String, Object>, Object> firstNameColumn = column("Prénom", "prenom", 120);
        TableColumn<Map<String, Object>, Object> emailColumn = column("Email", "email", 180);
        TableColumn<Map<String, Object>, Object> reservationsColumn =
                column("Réservations", "nb_reservations", 100);
        table.getColumns().addAll(nameColumn, firstNameColumn, emailColumn, reservationsColumn);
        TableViewSupport.configureResponsive(table);
    }

    private TableColumn<Map<String, Object>, Object> column(String title, String key, double width) {
        TableColumn<Map<String, Object>, Object> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new SimpleObjectProperty<>(
                cell.getValue().getOrDefault(key, "")));
        column.setPrefWidth(width);
        return column;
    }

    private void clearDashboard() {
        Label[] labels = {
                view.getCaTotalLabel(), view.getTotalClientsLabel(),
                view.getTotalVehiculesLabel(), view.getTotalReservationsLabel()
        };
        for (Label label : labels) {
            label.setText("—");
        }
        view.getMonthlyChart().getData().clear();
        view.getMonthlyChart().setTitle("Données indisponibles");
        view.getStatusPieChart().getData().clear();
        view.getStatusPieChart().setTitle("Données indisponibles");
        view.setStatusLegend(List.of(), 0);
        view.getTopVehiculesTable().getItems().clear();
        view.getTopClientsTable().getItems().clear();
    }
}
