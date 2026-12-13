package view;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Bounds;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.*;
import javafx.scene.Node;
import javafx.scene.shape.Circle;
import javafx.scene.layout.*;
import javafx.scene.text.Text;
import org.kordamp.ikonli.fontawesome5.FontAwesomeSolid;
import org.kordamp.ikonli.javafx.FontIcon;

import java.time.Year;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class StatistiqueView {

    private VBox root;
    private VBox contentContainer;
    private GridPane chartsRow;
    private VBox monthlySection;
    private VBox pieChartSection;
    private Boolean chartsSideBySide;

    // Filtres
    private ComboBox<Integer> anneeComboBox;
    private ComboBox<String> moisComboBox;
    private Button actualiserButton;

    // Composants d'affichage
    private GridPane cardsGrid;
    private BarChart<String, Number> monthlyChart;
    private CategoryAxis monthlyXAxis;
    private NumberAxis monthlyYAxis;
    private StackPane monthlyChartContainer;
    private Label monthlyEmptyLabel;
    private PieChart statusPieChart;
    private VBox statusLegend;
    private TableView<Map<String, Object>> topVehiculesTable;
    private TableView<Map<String, Object>> topClientsTable;

    private Label caTotalLabel;
    private Label totalClientsLabel;
    private Label totalVehiculesLabel;
    private Label totalReservationsLabel;
    private Label dataStatusLabel;

    public StatistiqueView() {
        initUI();
    }

    private void initUI() {
        root = new VBox();
        root.setSpacing(15);
        root.setPadding(new Insets(10));
        root.setFillWidth(true);

        contentContainer = new VBox();
        contentContainer.setSpacing(20);
        contentContainer.setPadding(new Insets(10));
        contentContainer.setFillWidth(true);

        // Titre
        Label titleLabel = new Label("Tableau de bord statistique");
        titleLabel.setGraphic(icon(FontAwesomeSolid.CHART_BAR, "#2878a5", 18));
        titleLabel.setStyle("-fx-font-size: 18; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        // Barre de filtres
        FlowPane filterBar = createFilterBar();
        dataStatusLabel = new Label();
        dataStatusLabel.setWrapText(true);
        dataStatusLabel.setStyle("-fx-text-fill: #b42318; -fx-font-weight: bold;");
        dataStatusLabel.setManaged(false);
        dataStatusLabel.setVisible(false);

        // Cartes statistiques
        cardsGrid = createCardsGrid();

        // Graphique d'évolution mensuelle
        monthlySection = createMonthlyChartSection();

        // Graphique circulaire
        pieChartSection = createPieChartSection();

        // Top véhicules
        VBox topVehiculesSection = createTopVehiculesSection();

        // Top clients
        VBox topClientsSection = createTopClientsSection();

        // Assemblage
        contentContainer.getChildren().addAll(
                titleLabel,
                filterBar,
                dataStatusLabel,
                cardsGrid,
                chartsRow = createChartsRow(),
                topVehiculesSection,
                topClientsSection
        );

        root.getChildren().add(contentContainer);
        VBox.setVgrow(contentContainer, Priority.ALWAYS);
        contentContainer.widthProperty().addListener((observable, oldWidth, newWidth) ->
                configureChartsRow(newWidth.doubleValue()));
        configureChartsRow(0);
    }

    private GridPane createChartsRow() {
        GridPane row = new GridPane();
        row.setHgap(15);
        row.setVgap(15);
        row.setMaxWidth(Double.MAX_VALUE);
        return row;
    }

    private void configureChartsRow(double availableWidth) {
        if (chartsRow == null || monthlySection == null || pieChartSection == null) return;

        boolean sideBySide = availableWidth >= 1050;
        if (chartsSideBySide != null && chartsSideBySide == sideBySide) return;
        chartsSideBySide = sideBySide;

        chartsRow.getChildren().clear();
        chartsRow.getColumnConstraints().clear();
        if (sideBySide) {
            ColumnConstraints monthlyColumn = new ColumnConstraints();
            monthlyColumn.setPercentWidth(64);
            monthlyColumn.setHgrow(Priority.ALWAYS);
            monthlyColumn.setFillWidth(true);
            ColumnConstraints pieColumn = new ColumnConstraints();
            pieColumn.setPercentWidth(36);
            pieColumn.setHgrow(Priority.ALWAYS);
            pieColumn.setFillWidth(true);
            chartsRow.getColumnConstraints().addAll(monthlyColumn, pieColumn);
            chartsRow.add(monthlySection, 0, 0);
            chartsRow.add(pieChartSection, 1, 0);
        } else {
            ColumnConstraints fullWidthColumn = new ColumnConstraints();
            fullWidthColumn.setPercentWidth(100);
            fullWidthColumn.setHgrow(Priority.ALWAYS);
            fullWidthColumn.setFillWidth(true);
            chartsRow.getColumnConstraints().add(fullWidthColumn);
            chartsRow.add(monthlySection, 0, 0);
            chartsRow.add(pieChartSection, 0, 1);
        }
        GridPane.setHgrow(monthlySection, Priority.ALWAYS);
        GridPane.setHgrow(pieChartSection, Priority.ALWAYS);
    }

    private FlowPane createFilterBar() {
        FlowPane filterBar = new FlowPane();
        filterBar.setMaxWidth(Double.MAX_VALUE);
        filterBar.setHgap(15);
        filterBar.setVgap(8);
        filterBar.setAlignment(Pos.CENTER_LEFT);
        filterBar.setPadding(new Insets(5, 0, 10, 0));

        Label filterLabel = new Label("Filtres :");
        filterLabel.setStyle("-fx-font-weight: 600; -fx-text-fill: #34495e;");

        // Année
        Label anneeLabel = new Label("Année :");
        anneeLabel.setStyle("-fx-font-weight: 600; -fx-text-fill: #34495e;");

        anneeComboBox = new ComboBox<>();
        for (int i = 2020; i <= Year.now().getValue(); i++) {
            anneeComboBox.getItems().add(i);
        }
        anneeComboBox.setValue(Year.now().getValue());
        anneeComboBox.setMinWidth(115);
        anneeComboBox.setPrefWidth(115);
        anneeComboBox.setMaxWidth(115);
        anneeComboBox.getStyleClass().add("input-field");

        // Mois
        Label moisLabel = new Label("Mois :");
        moisLabel.setStyle("-fx-font-weight: 600; -fx-text-fill: #34495e;");

        moisComboBox = new ComboBox<>();
        moisComboBox.getItems().addAll("Tous", "Janvier", "Février", "Mars", "Avril", "Mai", "Juin",
                "Juillet", "Août", "Septembre", "Octobre", "Novembre", "Décembre");
        moisComboBox.setValue("Tous");
        moisComboBox.setMinWidth(180);
        moisComboBox.setPrefWidth(180);
        moisComboBox.setMaxWidth(180);
        moisComboBox.getStyleClass().add("input-field");

        actualiserButton = new Button("Actualiser");
        actualiserButton.setGraphic(icon(FontAwesomeSolid.SYNC_ALT, "#ffffff", 13));
        actualiserButton.getStyleClass().add("action-button");
        actualiserButton.setStyle("-fx-background-color: #3498db; -fx-text-fill: white; -fx-pref-height: 32; -fx-padding: 0 20; -fx-background-radius: 4; -fx-cursor: hand; -fx-font-weight: bold;");

        filterBar.getChildren().addAll(filterLabel, anneeLabel, anneeComboBox, moisLabel, moisComboBox, actualiserButton);
        return filterBar;
    }

    private GridPane createCardsGrid() {
        GridPane grid = new GridPane();
        grid.setHgap(15);
        grid.setVgap(15);
        grid.setPadding(new Insets(10));
        grid.setAlignment(Pos.CENTER);

        // Création des cartes
        caTotalLabel = createStatCard(grid, "Chiffre d'affaires encaissé", FontAwesomeSolid.MONEY_BILL_ALT, "0 FCFA", 0, 0, 2);
        totalClientsLabel = createStatCard(grid, "Clients", FontAwesomeSolid.USERS, "0", 0, 2, 1);
        totalVehiculesLabel = createStatCard(grid, "Véhicules", FontAwesomeSolid.CAR, "0", 1, 0, 1);
        totalReservationsLabel = createStatCard(grid, "Réservations (période)", FontAwesomeSolid.CALENDAR_ALT, "0", 1, 2, 1);

        return grid;
    }

    private Label createStatCard(GridPane grid, String title, FontAwesomeSolid icon,
                                 String value, int row, int col, int colspan) {
        VBox card = new VBox();
        card.setAlignment(Pos.CENTER);
        card.setSpacing(5);
        card.setPadding(new Insets(15));
        card.setStyle("-fx-background-color: white; -fx-background-radius: 8; -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.08), 8, 0, 0, 2);");
        card.setMinWidth(180);
        card.setMinHeight(80);
        card.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(card, Priority.ALWAYS);

        Label titleLabel = new Label(title);
        titleLabel.setGraphic(icon(icon, "#64748b", 14));
        titleLabel.setStyle("-fx-font-size: 13; -fx-text-fill: #7f8c8d;");

        Label valueLabel = new Label(value);
        valueLabel.setStyle("-fx-font-size: 22; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
        valueLabel.setId("value_" + title.replaceAll(" ", "_"));

        card.getChildren().addAll(titleLabel, valueLabel);
        grid.add(card, col, row, colspan, 1);
        GridPane.setHgrow(card, Priority.ALWAYS);

        return valueLabel;
    }

    private VBox createMonthlyChartSection() {
        VBox section = new VBox();
        section.setSpacing(10);
        section.setPadding(new Insets(15));
        section.setMinWidth(0);
        section.setMaxWidth(Double.MAX_VALUE);
        section.setStyle("-fx-background-color: white; -fx-background-radius: 8; -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.08), 8, 0, 0, 2);");

        Label title = new Label("Évolution mensuelle des réservations");
        title.setGraphic(icon(FontAwesomeSolid.CHART_LINE, "#2878a5", 15));
        title.setStyle("-fx-font-size: 15; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        // Création du graphique
        monthlyXAxis = new CategoryAxis();
        monthlyXAxis.setSide(javafx.geometry.Side.BOTTOM);
        monthlyXAxis.setLabel("Mois");
        monthlyXAxis.setTickMarkVisible(true);
        monthlyXAxis.setTickLabelsVisible(true);
        monthlyXAxis.setTickLabelFill(Color.web("#334155"));
        monthlyXAxis.setTickLabelFont(Font.font("System", 12));
        monthlyXAxis.setTickLabelGap(4);
        monthlyXAxis.setMinHeight(58);
        monthlyXAxis.setPrefHeight(58);

        monthlyYAxis = new NumberAxis();
        monthlyYAxis.setLabel("Nombre de réservations");
        monthlyYAxis.setLowerBound(0);
        monthlyYAxis.setUpperBound(1);
        monthlyYAxis.setTickUnit(1);
        monthlyYAxis.setMinorTickVisible(false);
        monthlyYAxis.setTickLabelsVisible(true);
        monthlyYAxis.setTickLabelFill(Color.web("#475569"));
        monthlyYAxis.setTickLabelFormatter(new NumberAxis.DefaultFormatter(monthlyYAxis) {
            @Override
            public String toString(Number value) {
                return Integer.toString(value.intValue());
            }
        });

        monthlyChart = new LabeledReservationsBarChart(monthlyXAxis, monthlyYAxis);
        // BarChart peut appliquer ses réglages de skin pendant sa construction;
        // réaffirmer ces propriétés ici garde les libellés de catégories visibles.
        monthlyXAxis.setTickLabelsVisible(true);
        monthlyYAxis.setTickLabelsVisible(true);
        monthlyXAxis.setStyle("-fx-tick-label-fill: #334155; -fx-tick-label-font-size: 12px;");
        monthlyChart.setTitle("Réservations par mois");
        monthlyChart.setPrefHeight(320);
        monthlyChart.setMaxWidth(Double.MAX_VALUE);
        monthlyChart.setLegendVisible(false);
        monthlyChart.setAnimated(false);
        monthlyChart.getStyleClass().add("monthly-reservations-chart");

        monthlyEmptyLabel = new Label("Aucune réservation pour la période sélectionnée");
        monthlyEmptyLabel.setWrapText(true);
        monthlyEmptyLabel.setStyle("-fx-text-fill: #64748b; -fx-font-size: 14; -fx-font-weight: 600;");
        monthlyEmptyLabel.setAlignment(Pos.CENTER);
        monthlyEmptyLabel.setMaxWidth(420);

        monthlyChartContainer = new StackPane(monthlyChart, monthlyEmptyLabel);
        monthlyChartContainer.setMinHeight(320);
        monthlyChartContainer.setPrefHeight(320);
        monthlyChartContainer.setMaxWidth(Double.MAX_VALUE);
        monthlyChart.setManaged(false);
        monthlyChart.setVisible(false);

        section.getChildren().addAll(title, monthlyChartContainer);
        VBox.setVgrow(monthlyChartContainer, Priority.ALWAYS);
        return section;
    }

    public void configureMonthlyYAxis(int maximumValue) {
        int safeMaximum = Math.max(0, maximumValue);
        int tickUnit = calculateIntegerTickUnit(safeMaximum);
        double upperBound = Math.max(tickUnit,
                (Math.ceil(safeMaximum / (double) tickUnit) + 1) * tickUnit);
        monthlyYAxis.setAutoRanging(false);
        monthlyYAxis.setLowerBound(0);
        monthlyYAxis.setUpperBound(upperBound);
        monthlyYAxis.setTickUnit(tickUnit);
    }

    public void setMonthlyChartYear(int year) {
        ((LabeledReservationsBarChart) monthlyChart).setYear(year);
    }

    public void refreshMonthlyAxisLabels() {
        monthlyXAxis.setTickLabelsVisible(true);
        monthlyXAxis.setTickLabelFill(Color.web("#334155"));
        monthlyXAxis.setMinHeight(58);
        monthlyXAxis.setPrefHeight(58);
        monthlyChart.requestLayout();
    }

    private int calculateIntegerTickUnit(int maximumValue) {
        double roughUnit = Math.max(1, maximumValue / 5.0);
        int magnitude = (int) Math.pow(10, Math.floor(Math.log10(roughUnit)));
        double normalized = roughUnit / magnitude;
        int multiplier = normalized <= 1 ? 1 : normalized <= 2 ? 2 : normalized <= 5 ? 5 : 10;
        return Math.max(1, multiplier * magnitude);
    }

    public void setMonthlyChartEmpty(boolean empty) {
        monthlyChart.setManaged(!empty);
        monthlyChart.setVisible(!empty);
        monthlyEmptyLabel.setManaged(empty);
        monthlyEmptyLabel.setVisible(empty);
    }

    private static final class LabeledReservationsBarChart extends BarChart<String, Number> {
        private final Map<XYChart.Data<String, Number>, Label> dataLabels = new IdentityHashMap<>();
        private final Map<XYChart.Data<String, Number>, double[]> dataLabelSizes = new IdentityHashMap<>();
        private final Map<XYChart.Data<String, Number>, Node> barsByData = new IdentityHashMap<>();
        private final Map<XYChart.Data<String, Number>, Tooltip> tooltipsByData = new IdentityHashMap<>();
        private int year = Year.now().getValue();

        private LabeledReservationsBarChart(CategoryAxis xAxis, NumberAxis yAxis) {
            super(xAxis, yAxis);
        }

        private void setYear(int year) {
            this.year = year;
        }

        @Override
        protected void layoutPlotChildren() {
            super.layoutPlotChildren();
            Set<XYChart.Data<String, Number>> currentData =
                    Collections.newSetFromMap(new IdentityHashMap<>());
            for (XYChart.Series<String, Number> series : getData()) {
                for (XYChart.Data<String, Number> data : series.getData()) {
                    currentData.add(data);
                    Node bar = data.getNode();
                    if (bar == null || data.getYValue() == null) continue;

                    Bounds bounds = bar.getBoundsInParent();
                    if (bounds.getWidth() <= 0) continue;

                    int value = data.getYValue().intValue();
                    Label label = dataLabels.computeIfAbsent(data, item -> createDataLabel());
                    String labelText = Integer.toString(value);
                    if (!labelText.equals(label.getText())) {
                        label.setText(labelText);
                        updateDataLabelSize(data, label);
                    }

                    Node previousBar = barsByData.put(data, bar);
                    if (previousBar != bar) {
                        Tooltip previousTooltip = tooltipsByData.remove(data);
                        if (previousBar != null && previousTooltip != null) {
                            Tooltip.uninstall(previousBar, previousTooltip);
                        }
                        Tooltip tooltip = new Tooltip();
                        tooltipsByData.put(data, tooltip);
                        Tooltip.install(bar, tooltip);
                    }
                    Tooltip tooltip = tooltipsByData.get(data);
                    String tooltipText = fullMonthName(data.getXValue()) + " "
                            + year + " : " + value + " réservation(s)";
                    if (!tooltipText.equals(tooltip.getText())) tooltip.setText(tooltipText);

                    double[] size = dataLabelSizes.get(data);
                    double width = size[0];
                    double height = size[1];
                    double x = bounds.getMinX() + (bounds.getWidth() - width) / 2;
                    double y = Math.max(2, bounds.getMinY() - height - 4);
                    if (Math.abs(label.getLayoutX() - x) > 0.5
                            || Math.abs(label.getLayoutY() - y) > 0.5
                            || Math.abs(label.getWidth() - width) > 0.5
                            || Math.abs(label.getHeight() - height) > 0.5) {
                        label.resizeRelocate(x, y, width, height);
                    }
                }
            }

            Iterator<Map.Entry<XYChart.Data<String, Number>, Label>> iterator =
                    dataLabels.entrySet().iterator();
            while (iterator.hasNext()) {
                Map.Entry<XYChart.Data<String, Number>, Label> entry = iterator.next();
                if (currentData.contains(entry.getKey())) continue;

                getPlotChildren().remove(entry.getValue());
                dataLabelSizes.remove(entry.getKey());
                Node bar = barsByData.remove(entry.getKey());
                Tooltip tooltip = tooltipsByData.remove(entry.getKey());
                if (bar != null && tooltip != null) Tooltip.uninstall(bar, tooltip);
                iterator.remove();
            }
        }

        private Label createDataLabel() {
            Label label = new Label();
            label.getStyleClass().add("monthly-bar-value");
            label.setMouseTransparent(true);
            getPlotChildren().add(label);
            label.applyCss();
            return label;
        }

        private void updateDataLabelSize(XYChart.Data<String, Number> data, Label label) {
            label.applyCss();
            label.autosize();
            dataLabelSizes.put(data, new double[]{label.getWidth(), label.getHeight()});
        }

        private String fullMonthName(String abbreviation) {
            return switch (abbreviation) {
                case "Jan" -> "Janvier";
                case "Fév" -> "Février";
                case "Mar" -> "Mars";
                case "Avr" -> "Avril";
                case "Mai" -> "Mai";
                case "Juin" -> "Juin";
                case "Juil" -> "Juillet";
                case "Aoû" -> "Août";
                case "Sep" -> "Septembre";
                case "Oct" -> "Octobre";
                case "Nov" -> "Novembre";
                case "Déc" -> "Décembre";
                default -> abbreviation;
            };
        }
    }

    private VBox createPieChartSection() {
        VBox section = new VBox();
        section.setSpacing(10);
        section.setPadding(new Insets(15));
        section.setMinWidth(0);
        section.setMaxWidth(Double.MAX_VALUE);
        section.setStyle("-fx-background-color: white; -fx-background-radius: 8; -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.08), 8, 0, 0, 2);");

        Label title = new Label("Répartition des réservations par statut");
        title.setGraphic(icon(FontAwesomeSolid.CHART_PIE, "#2878a5", 15));
        title.setStyle("-fx-font-size: 15; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        statusPieChart = new PieChart();
        statusPieChart.setTitle("Statut des réservations");
        statusPieChart.setPrefSize(620, 320);
        statusPieChart.setMinSize(220, 260);
        statusPieChart.setMaxWidth(Double.MAX_VALUE);
        statusPieChart.getStyleClass().add("status-pie-chart");
        statusPieChart.setLabelsVisible(false);
        statusPieChart.setLegendVisible(false);
        statusPieChart.setClockwise(true);
        statusPieChart.setAnimated(false);

        statusLegend = new VBox(14);
        statusLegend.setAlignment(Pos.CENTER_LEFT);
        statusLegend.setPrefWidth(205);
        statusLegend.setMinWidth(175);
        statusLegend.setPadding(new Insets(10));

        HBox pieContainer = new HBox(12);
        pieContainer.setAlignment(Pos.CENTER);
        pieContainer.setMinHeight(320);
        HBox.setHgrow(statusPieChart, Priority.ALWAYS);
        pieContainer.getChildren().addAll(statusPieChart, statusLegend);

        section.getChildren().addAll(title, pieContainer);
        return section;
    }

    private VBox createTopVehiculesSection() {
        VBox section = new VBox();
        section.setSpacing(10);
        section.setPadding(new Insets(15));
        section.setStyle("-fx-background-color: white; -fx-background-radius: 8; -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.08), 8, 0, 0, 2);");

        Label title = new Label("Top 5 des véhicules loués");
        title.setGraphic(icon(FontAwesomeSolid.CAR, "#2878a5", 15));
        title.setStyle("-fx-font-size: 15; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        topVehiculesTable = new TableView<>();
        topVehiculesTable.setPrefHeight(200);
        topVehiculesTable.getStyleClass().add("table-view");
        topVehiculesTable.setPlaceholder(new Label("Aucune location contractualisée pour cette période."));

        section.getChildren().addAll(title, topVehiculesTable);
        return section;
    }

    private VBox createTopClientsSection() {
        VBox section = new VBox();
        section.setSpacing(10);
        section.setPadding(new Insets(15));
        section.setStyle("-fx-background-color: white; -fx-background-radius: 8; -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.08), 8, 0, 0, 2);");

        Label title = new Label("Top 5 des clients les plus actifs");
        title.setGraphic(icon(FontAwesomeSolid.USERS, "#2878a5", 15));
        title.setStyle("-fx-font-size: 15; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        topClientsTable = new TableView<>();
        topClientsTable.setPrefHeight(200);
        topClientsTable.getStyleClass().add("table-view");
        topClientsTable.setPlaceholder(new Label("Aucune réservation pour cette période."));

        section.getChildren().addAll(title, topClientsTable);
        return section;
    }

    // ===== GETTERS =====

    public VBox getRoot() {
        return root;
    }

    public ComboBox<Integer> getAnneeComboBox() {
        return anneeComboBox;
    }

    public ComboBox<String> getMoisComboBox() {
        return moisComboBox;
    }

    public Button getActualiserButton() {
        return actualiserButton;
    }

    public BarChart<String, Number> getMonthlyChart() {
        return monthlyChart;
    }

    public PieChart getStatusPieChart() {
        return statusPieChart;
    }

    /** Displays an explicit legend outside the chart's automatic label layout. */
    public void setStatusLegend(List<String> labels, int total) {
        statusLegend.getChildren().clear();
        if (labels == null) return;

        Label totalLabel = new Label(total == 0
                ? "Aucune réservation sur cette période"
                : "Total : " + total + " réservation(s)");
        totalLabel.setStyle("-fx-text-fill: #64748b; -fx-font-size: 12px; -fx-font-weight: bold;");
        totalLabel.setWrapText(true);
        statusLegend.getChildren().add(totalLabel);

        String[] colors = {"#16a34a", "#d97706", "#dc2626", "#64748b"};
        for (int index = 0; index < labels.size(); index++) {
            Circle marker = new Circle(6, javafx.scene.paint.Color.web(colors[index % colors.length]));
            Label label = new Label(labels.get(index));
            label.setWrapText(true);
            label.setStyle("-fx-text-fill: #34495e; -fx-font-size: 13px;");
            HBox item = new HBox(10, marker, label);
            item.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(label, Priority.ALWAYS);
            statusLegend.getChildren().add(item);
        }
    }

    public TableView<Map<String, Object>> getTopVehiculesTable() {
        return topVehiculesTable;
    }

    public TableView<Map<String, Object>> getTopClientsTable() {
        return topClientsTable;
    }

    public Label getCaTotalLabel() {
        return caTotalLabel;
    }

    public Label getTotalClientsLabel() {
        return totalClientsLabel;
    }

    public Label getTotalVehiculesLabel() {
        return totalVehiculesLabel;
    }

    public Label getTotalReservationsLabel() {
        return totalReservationsLabel;
    }

    public void setDataStatus(String message, boolean error) {
        dataStatusLabel.setText(message);
        dataStatusLabel.setVisible(error && message != null && !message.isBlank());
        dataStatusLabel.setManaged(dataStatusLabel.isVisible());
    }

    private FontIcon icon(FontAwesomeSolid code, String color, int size) {
        FontIcon icon = new FontIcon(code);
        icon.setIconColor(javafx.scene.paint.Color.web(color));
        icon.setIconSize(size);
        return icon;
    }
}
