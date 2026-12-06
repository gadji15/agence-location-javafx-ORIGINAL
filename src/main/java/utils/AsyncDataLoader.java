package utils;

import javafx.application.Platform;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Runs initial database reads away from the JavaFX application thread. */
public final class AsyncDataLoader {
    private static final AtomicInteger THREAD_SEQUENCE = new AtomicInteger();
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(3, runnable -> {
        Thread thread = new Thread(runnable, "agence-data-loader-" + THREAD_SEQUENCE.incrementAndGet());
        thread.setDaemon(true);
        return thread;
    });
    private static final Map<TableView<?>, Integer> TABLE_VERSIONS = new WeakHashMap<>();

    private AsyncDataLoader() {
    }

    public static <T> void loadTable(TableView<?> table, Supplier<T> query,
                                     Consumer<T> onSuccess, String emptyMessage) {
        int version = nextVersion(table);
        table.setPlaceholder(new Label("Chargement des données…"));

        EXECUTOR.execute(() -> {
            try {
                T result = query.get();
                Platform.runLater(() -> {
                    if (!isCurrentVersion(table, version)) {
                        return;
                    }
                    try {
                        onSuccess.accept(result);
                        table.setPlaceholder(new Label(emptyMessage));
                    } catch (RuntimeException exception) {
                        exception.printStackTrace();
                        table.setPlaceholder(new Label("L’affichage a échoué. Cliquez sur « Rafraîchir »."));
                    }
                });
            } catch (RuntimeException exception) {
                exception.printStackTrace();
                Platform.runLater(() -> {
                    if (isCurrentVersion(table, version)) {
                        table.setPlaceholder(new Label("Le chargement a échoué. Cliquez sur « Rafraîchir »."));
                    }
                });
            }
        });
    }

    public static <T> void load(Supplier<T> query, Consumer<T> onSuccess,
                                Consumer<RuntimeException> onFailure) {
        EXECUTOR.execute(() -> {
            try {
                T result = query.get();
                Platform.runLater(() -> onSuccess.accept(result));
            } catch (RuntimeException exception) {
                exception.printStackTrace();
                Platform.runLater(() -> onFailure.accept(exception));
            }
        });
    }

    private static synchronized int nextVersion(TableView<?> table) {
        int next = TABLE_VERSIONS.getOrDefault(table, 0) + 1;
        TABLE_VERSIONS.put(table, next);
        return next;
    }

    private static synchronized boolean isCurrentVersion(TableView<?> table, int version) {
        return TABLE_VERSIONS.getOrDefault(table, 0) == version;
    }
}
