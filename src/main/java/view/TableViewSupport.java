package view;

import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;

import java.util.Locale;

/** Shared sizing and overflow behavior for data tables. */
public final class TableViewSupport {
    private static final double DEFAULT_MIN_COLUMN_WIDTH = 44;
    private static final double ACTION_MIN_COLUMN_WIDTH = 145;
    private static final int TOOLTIP_THRESHOLD = 18;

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

            @Override
            protected void updateItem(T item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setTooltip(null);
                    return;
                }

                String value = String.valueOf(item);
                setText(value);
                if (value.length() >= TOOLTIP_THRESHOLD) {
                    fullValueTooltip.setText(value);
                    setTooltip(fullValueTooltip);
                } else {
                    setTooltip(null);
                }
            }
        });
    }
}
