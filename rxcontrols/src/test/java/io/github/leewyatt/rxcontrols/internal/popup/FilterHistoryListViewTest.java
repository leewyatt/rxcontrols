package io.github.leewyatt.rxcontrols.internal.popup;

import io.github.leewyatt.rxcontrols.RXListCell;
import io.github.leewyatt.rxcontrols.RXListView;
import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Tests of {@link FilterHistoryListView} that need real layout pulses: the highlight is reported to its
 * listener again once the highlighted row has a cell. Everything else of the list is tested through
 * the filter field.
 */
public class FilterHistoryListViewTest {

    /**
     * Starts the JavaFX toolkit.
     *
     * @throws InterruptedException if the startup wait is interrupted
     */
    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException alreadyRunning) {
            latch.countDown();
        }
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("JavaFX toolkit did not start");
        }
        Platform.setImplicitExit(false);
    }

    @Test
    public void aHighlightWithoutACellYetIsReportedAgainOnceItHasOne() throws InterruptedException {
        List<String> reported = new ArrayList<>();
        AtomicReference<FilterHistoryListView> list = new AtomicReference<>();
        AtomicReference<PopupSupport> popup = new AtomicReference<>();
        AtomicReference<Stage> stage = new AtomicReference<>();
        runOnFx(() -> {
            TextField field = new TextField();
            Stage window = new Stage();
            window.setScene(new Scene(new VBox(field), 320, 120));
            window.show();
            stage.set(window);
            FilterHistoryListView result = new FilterHistoryListView();
            list.set(result);
            result.setOnHighlightChanged(() -> {
                Node cell = result.highlightedCell();
                reported.add(cell == null ? "none" : String.valueOf(((RXListCell<?>) cell).getItem()));
            });
            result.setVisibleRowCount(5);
            result.setEntries(IntStream.range(0, 30).mapToObj(i -> "java " + i).collect(Collectors.toList()));
            PopupSupport host = new PopupSupport(result);
            host.setPopupStyleClass("rx-filter-field-popup");
            host.show(field);
            popup.set(host);
        });
        pulses(3);
        runOnFx(() -> {
            list.get().highlight(20);
            assertEquals(List.of("none"), reported, "the row is not laid out when the highlight moves");
        });
        pulses(3);
        runOnFx(() -> {
            assertEquals(List.of("none", "java 20"), reported, "reported again after the layout");
            list.get().highlight(19);
            assertEquals(List.of("none", "java 20", "java 19"), reported, "a row that has its cell is reported once");
        });
        pulses(3);
        runOnFx(() -> {
            assertEquals(3, reported.size());
            popup.get().dispose();
            list.get().dispose();
            stage.get().hide();
        });
    }

    @Test
    public void aListStylesheetGivesTheRowsNoCheckBoxes() throws InterruptedException {
        runOnFx(() -> {
            FilterHistoryListView list = new FilterHistoryListView();
            list.getItems().setAll("alpha", "beta");
            Scene scene = new Scene(new VBox(list), 320, 220);
            scene.getStylesheets().add("data:text/css;base64,"
                    + Base64.getEncoder().encodeToString(".rx-list-view { -rx-selection-visual-mode: checkbox; }".getBytes(StandardCharsets.UTF_8)));
            scene.getRoot().applyCss();
            scene.getRoot().layout();
            assertEquals(RXListView.SelectionVisualMode.ROW, list.getSelectionVisualMode());
            assertNull(list.lookup(".selection-indicator > .check-box"));
            list.dispose();
        });
    }

    private static void pulses(int count) throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> new AnimationTimer() {
            private int frames;

            @Override
            public void handle(long now) {
                frames++;
                if (frames >= count) {
                    stop();
                    latch.countDown();
                }
            }
        }.start());
        if (!latch.await(10, TimeUnit.SECONDS)) {
            throw new AssertionError("pulses did not run");
        }
    }

    private static void runOnFx(Runnable action) throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> error = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable t) {
                error.set(t);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(20, TimeUnit.SECONDS)) {
            throw new AssertionError("FX task did not complete");
        }
        if (error.get() != null) {
            throw new AssertionError(error.get());
        }
    }
}
