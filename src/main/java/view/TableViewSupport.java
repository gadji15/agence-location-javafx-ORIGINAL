package view;

import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.text.Text;
import javafx.util.Callback;

import java.util.Locale;

/** Shared sizing and overflow behavior for data tables. */
public final class TableViewSupport {
    private static final double DEFAULT_MIN_COLUMN_WIDTH = 44;
    private static final double ACTION_MIN_COLUMN_WIDTH = 145;
    private TableViewSupport() {
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void configureResponsive(TableView<?> table) {
        table.setMinWidth(0);
        table.setMinHeight(0);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);

        for (TableColumn<?, ?> column : table.getColumns()) {
            double preferredWidth = column.getPrefWidth();
            String heading = column.getText() == null ? ""
                    : column.getText().trim().toLowerCase(Locale.ROOT);
            double minimumWidth = heading.contains("action")
                    ? Math.min(preferredWidth, ACTION_MIN_COLUMN_WIDTH)
                    : Math.min(preferredWidth, DEFAULT_MIN_COLUMN_WIDTH);
            column.setMinWidth(Math.max(32, minimumWidth));

            if (!heading.contains("action")) {
                configureOverflowTooltips((TableColumn) column);
            }
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static <S, T> void configureOverflowTooltips(TableColumn<S, T> column) {
        Callback<TableColumn<S, T>, TableCell<S, T>> originalFactory = column.getCellFactory();
        if (originalFactory == null) {
            originalFactory = ignored -> new TableCell<>() {
                @Override
                protected void updateItem(T item, boolean empty) {
                    super.updateItem(item, empty);
                    setText(empty || item == null ? null : String.valueOf(item));
                    setGraphic(null);
                }
            };
        }

        Callback<TableColumn<S, T>, TableCell<S, T>> factoryToWrap = originalFactory;
        column.setCellFactory(tableColumn -> {
            TableCell<S, T> cell = factoryToWrap.call(tableColumn);
            Tooltip fullValueTooltip = new Tooltip();
            cell.itemProperty().addListener((obs, oldValue, newValue) -> updateOverflowTooltip(cell, fullValueTooltip));
            cell.textProperty().addListener((obs, oldValue, newValue) -> updateOverflowTooltip(cell, fullValueTooltip));
            cell.graphicProperty().addListener((obs, oldValue, newValue) -> updateOverflowTooltip(cell, fullValueTooltip));
            cell.widthProperty().addListener((obs, oldValue, newValue) -> updateOverflowTooltip(cell, fullValueTooltip));
            cell.fontProperty().addListener((obs, oldValue, newValue) -> updateOverflowTooltip(cell, fullValueTooltip));
            cell.paddingProperty().addListener((obs, oldValue, newValue) -> updateOverflowTooltip(cell, fullValueTooltip));
            return cell;
        });
    }

    private static void updateOverflowTooltip(TableCell<?, ?> cell, Tooltip tooltip) {
        Object value = cell.getItem();
        if (cell.isEmpty() || value == null || cell.getWidth() <= 0) {
            if (cell.getTooltip() == tooltip) cell.setTooltip(null);
            return;
        }

        // The observable item keeps the complete value even when a custom cell
        // renders it as an icon plus a label (for example a status).
        String fullValue = String.valueOf(value);
        Text measuredText = new Text(fullValue);
        measuredText.setFont(cell.getFont());
        double availableWidth = cell.getWidth() - cell.getPadding().getLeft() - cell.getPadding().getRight();
        if (measuredText.getLayoutBounds().getWidth() > availableWidth + 1) {
            tooltip.setText(fullValue);
            cell.setTooltip(tooltip);
        } else if (cell.getTooltip() == tooltip) {
            cell.setTooltip(null);
        }
    }

    /** Adds a descriptive tooltip to custom cells that display an icon instead of their text value. */
    public static void setTooltipText(TableCell<?, ?> cell, String text) {
        if (cell == null || text == null || text.isBlank()) {
            if (cell != null) cell.setTooltip(null);
            return;
        }
        Tooltip tooltip = cell.getTooltip();
        if (tooltip == null) {
            tooltip = new Tooltip();
            cell.setTooltip(tooltip);
        }
        tooltip.setText(text);
    }
}
