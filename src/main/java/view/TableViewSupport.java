package view;

import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.text.Text;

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

            if (column.getCellFactory() == null) {
                configureTextCell((TableColumn) column);
            }
        }
    }

    private static <S, T> void configureTextCell(TableColumn<S, T> column) {
        column.setCellFactory(ignored -> new TableCell<>() {
            private final Tooltip fullValueTooltip = new Tooltip();
            private String fullValue;

            {
                widthProperty().addListener((obs, oldWidth, newWidth) -> updateOverflowTooltip());
                fontProperty().addListener((obs, oldFont, newFont) -> updateOverflowTooltip());
                paddingProperty().addListener((obs, oldPadding, newPadding) -> updateOverflowTooltip());
            }

            @Override
            protected void updateItem(T item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    fullValue = null;
                    setText(null);
                    setTooltip(null);
                    return;
                }

                fullValue = String.valueOf(item);
                setText(fullValue);
                updateOverflowTooltip();
            }

            private void updateOverflowTooltip() {
                if (isEmpty() || fullValue == null || getWidth() <= 0) {
                    setTooltip(null);
                    return;
                }

                Text measuredText = new Text(fullValue);
                measuredText.setFont(getFont());
                double availableWidth = getWidth() - getPadding().getLeft() - getPadding().getRight();
                if (measuredText.getLayoutBounds().getWidth() > availableWidth + 1) {
                    fullValueTooltip.setText(fullValue);
                    setTooltip(fullValueTooltip);
                } else {
                    setTooltip(null);
                }
            }
        });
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
