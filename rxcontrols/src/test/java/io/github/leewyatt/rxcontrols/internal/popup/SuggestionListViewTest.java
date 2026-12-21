package io.github.leewyatt.rxcontrols.internal.popup;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.PopupControl;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.Window;
import io.github.leewyatt.rxcontrols.RXListView;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the data model, filtered-view stability, keyboard bridge, and list
 * height of {@link SuggestionListView}. Only the height tests show the list in a popup
 * window, as its owners do (tagged {@code "ui"}, so a headless CI can exclude
 * them); the visual show / animation paths are left to real-machine checks.
 */
public class SuggestionListViewTest {

    /**
     * Starts the JavaFX toolkit before constructing controls.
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
        // The height tests close their stages; closing the last one must not end the toolkit.
        Platform.setImplicitExit(false);
    }

    @Test
    public void filteredReflectsSuggestionsAndPredicate() throws InterruptedException {
        runOnFx(() -> {
            SuggestionListView<String> list = new SuggestionListView<>();
            list.observeSuggestions(FXCollections.observableArrayList("apple", "banana", "berry"));
            assertEquals(3, list.getFilteredSuggestions().size(), "all pass with no predicate");
            list.applyFilter(s -> s.startsWith("b"));
            assertEquals(2, list.getFilteredSuggestions().size(), "predicate narrows the view");
            assertTrue(list.getFilteredSuggestions().containsAll(FXCollections.observableArrayList("banana", "berry")));
        });
    }

    @Test
    public void replacingSourceDetachesThePreviousList() throws InterruptedException {
        runOnFx(() -> {
            SuggestionListView<String> list = new SuggestionListView<>();
            ObservableList<String> previous = FXCollections.observableArrayList("a", "b");
            ObservableList<String> current = FXCollections.observableArrayList("a", "b");
            list.observeSuggestions(previous);
            list.observeSuggestions(current);
            list.moveHighlight(1);
            previous.clear();
            assertEquals(List.of("a", "b"), list.getFilteredSuggestions());
            assertEquals("a", list.highlightedItem());
            current.add("c");
            assertEquals(List.of("a", "b", "c"), list.getFilteredSuggestions());
        });
    }

    @Test
    public void reusingSourceAndFilterKeepsManualHighlightUntilTheSourceChanges() throws InterruptedException {
        runOnFx(() -> {
            SuggestionListView<String> list = new SuggestionListView<>();
            ObservableList<String> source = FXCollections.observableArrayList("a", "b");
            Predicate<String> acceptAll = item -> true;
            list.setAutoHighlightFirst(true, false);
            list.observeSuggestions(source);
            list.applyFilter(acceptAll);
            list.moveHighlight(1);
            assertEquals("b", list.highlightedItem());
            list.observeSuggestions(source);
            list.applyFilter(acceptAll);
            assertEquals("b", list.highlightedItem());
            source.add(0, "c");
            assertEquals("c", list.highlightedItem());
        });
    }

    @Test
    public void nullSuggestionsTreatedAsEmpty() throws InterruptedException {
        runOnFx(() -> {
            SuggestionListView<String> list = new SuggestionListView<>();
            list.observeSuggestions(FXCollections.observableArrayList("a", "b"));
            list.observeSuggestions(null);
            assertEquals(0, list.getFilteredSuggestions().size(), "null source is treated as empty");
        });
    }

    @Test
    public void filteredViewReferenceStableAcrossSourceSwap() throws InterruptedException {
        runOnFx(() -> {
            SuggestionListView<String> list = new SuggestionListView<>();
            ObservableList<String> before = list.getFilteredSuggestions();
            list.observeSuggestions(FXCollections.observableArrayList("x", "y"));
            ObservableList<String> after = list.getFilteredSuggestions();
            assertSame(before, after, "filtered view reference is stable across source swaps");
            assertEquals(2, after.size(), "and it reflects the new source");
        });
    }

    @Test
    public void filteredViewIsUnmodifiable() throws InterruptedException {
        runOnFx(() -> {
            SuggestionListView<String> list = new SuggestionListView<>();
            assertThrows(UnsupportedOperationException.class,
                    () -> list.getFilteredSuggestions().add("nope"));
        });
    }

    @Test
    public void sourceListMutationIsMirrored() throws InterruptedException {
        runOnFx(() -> {
            SuggestionListView<String> list = new SuggestionListView<>();
            ObservableList<String> source = FXCollections.observableArrayList("a");
            list.observeSuggestions(source);
            source.add("b");
            assertEquals(2, list.getFilteredSuggestions().size(), "mutating the source updates the backing");
        });
    }

    @Test
    public void moveHighlightSelectsClampsAndReturnsItem() throws InterruptedException {
        runOnFx(() -> {
            SuggestionListView<String> list = new SuggestionListView<>();
            list.observeSuggestions(FXCollections.observableArrayList("a", "b", "c"));
            assertNull(list.highlightedItem(), "nothing highlighted initially");
            list.moveHighlight(1);
            assertEquals("a", list.highlightedItem(), "first down highlights the first item");
            list.moveHighlight(1);
            list.moveHighlight(1);
            assertEquals("c", list.highlightedItem());
            list.moveHighlight(1);
            assertEquals("c", list.highlightedItem(), "clamped at the last item");
            list.moveHighlight(-1);
            assertEquals("b", list.highlightedItem(), "up moves the highlight back");
        });
    }

    @Test
    public void selectHighlightedFiresCallback() throws InterruptedException {
        AtomicReference<String> committed = new AtomicReference<>();
        runOnFx(() -> {
            SuggestionListView<String> list = new SuggestionListView<>();
            list.setOnSuggestionSelected(committed::set);
            list.observeSuggestions(FXCollections.observableArrayList("a", "b"));
            list.moveHighlight(1);
            String result = list.selectHighlighted();
            assertEquals("a", result, "returns the committed item");
        });
        assertEquals("a", committed.get(), "callback receives the committed item");
    }

    @Test
    public void filterChangeResetsHighlight() throws InterruptedException {
        runOnFx(() -> {
            SuggestionListView<String> list = new SuggestionListView<>();
            list.observeSuggestions(FXCollections.observableArrayList("apple", "banana", "berry"));
            list.moveHighlight(1);
            assertEquals("apple", list.highlightedItem());
            list.applyFilter(s -> s.startsWith("b"));
            assertNull(list.highlightedItem(), "changing the filter clears the highlight");
        });
    }

    @Test
    public void moveHighlightSkipsDisabledItems() throws InterruptedException {
        runOnFx(() -> {
            SuggestionListView<String> list = new SuggestionListView<>();
            list.observeSuggestions(FXCollections.observableArrayList("a", "b", "c", "d"));
            list.setDisabledPredicate(s -> s.equals("b") || s.equals("c"));

            list.moveHighlight(1);
            assertEquals("a", list.highlightedItem(), "first down lands on the first enabled item");
            list.moveHighlight(1);
            assertEquals("d", list.highlightedItem(), "down skips the disabled b and c");
            list.moveHighlight(1);
            assertEquals("d", list.highlightedItem(), "no enabled item past d: highlight stays");
            list.moveHighlight(-1);
            assertEquals("a", list.highlightedItem(), "up skips c and b back to a");
        });
    }

    @Test
    public void allDisabledYieldsNoHighlightNorCommit() throws InterruptedException {
        AtomicReference<String> committed = new AtomicReference<>();
        runOnFx(() -> {
            SuggestionListView<String> list = new SuggestionListView<>();
            list.setOnSuggestionSelected(committed::set);
            list.observeSuggestions(FXCollections.observableArrayList("a", "b"));
            list.setDisabledPredicate(s -> true);

            list.moveHighlight(1);
            assertNull(list.highlightedItem(), "no selectable item can be highlighted");
            assertNull(list.selectHighlighted(), "nothing to commit");
        });
        assertNull(committed.get(), "no callback for an all-disabled list");
    }

    @Test
    public void nullDisabledPredicateSelectsEveryItem() throws InterruptedException {
        runOnFx(() -> {
            SuggestionListView<String> list = new SuggestionListView<>();
            list.observeSuggestions(FXCollections.observableArrayList("a", "b", "c"));

            list.moveHighlight(1);
            assertEquals("a", list.highlightedItem());
            list.moveHighlight(1);
            assertEquals("b", list.highlightedItem(), "with no disabled predicate nothing is skipped");
        });
    }

    @Test
    public void autoHighlightFirstHighlightsTopOnEachFilter() throws InterruptedException {
        runOnFx(() -> {
            SuggestionListView<String> list = new SuggestionListView<>();
            list.setAutoHighlightFirst(true, false);
            list.observeSuggestions(FXCollections.observableArrayList("apple", "banana", "berry"));
            assertEquals("apple", list.highlightedItem(), "first selectable row is highlighted on load");
            list.applyFilter(s -> s.startsWith("b"));
            assertEquals("banana", list.highlightedItem(), "refilter re-highlights the new top row");
        });
    }

    @Test
    public void autoHighlightFirstSkipsDisabledTop() throws InterruptedException {
        runOnFx(() -> {
            SuggestionListView<String> list = new SuggestionListView<>();
            list.setAutoHighlightFirst(true, false);
            list.setDisabledPredicate(s -> s.equals("a"));
            list.observeSuggestions(FXCollections.observableArrayList("a", "b", "c"));
            assertEquals("b", list.highlightedItem(), "auto-highlight lands on the first selectable row");
        });
    }

    @Test
    public void enablingAutoHighlightFirstHighlightsAtOnceOnlyWhenAsked() throws InterruptedException {
        runOnFx(() -> {
            SuggestionListView<String> list = new SuggestionListView<>();
            list.observeSuggestions(FXCollections.observableArrayList("apple", "banana"));
            list.setAutoHighlightFirst(true, false);
            assertNull(list.highlightedItem(), "nothing is highlighted until the next refilter");
            list.setAutoHighlightFirst(false, false);
            list.setAutoHighlightFirst(true, true);
            assertEquals("apple", list.highlightedItem(), "the first row is highlighted at once");
        });
    }

    @Test
    public void disposeStopsFollowingTheSourceAndIsIdempotent() throws InterruptedException {
        runOnFx(() -> {
            SuggestionListView<String> list = new SuggestionListView<>();
            ObservableList<String> source = FXCollections.observableArrayList("a");
            list.observeSuggestions(source);
            list.dispose();
            list.dispose();
            source.add("b");
            assertEquals(1, list.getFilteredSuggestions().size(), "a disposed list no longer mirrors the source");
        });
    }

    @Test
    @Tag("ui")
    public void firstShowSizesTheListForItsCssPadding() throws InterruptedException {
        runOnFx(() -> {
            SuggestionListView<String> suggestions = new SuggestionListView<>();
            PopupSupport popup = popupFor(suggestions);
            suggestions.observeSuggestions(FXCollections.observableArrayList("a", "b", "c"));
            Stage stage = shownStage(".rx-suggestion-popup .rx-list-view { -fx-padding: 10 0; }");
            try {
                popup.show(stage.getScene().getRoot().getChildrenUnmodifiable().get(0));
                RXListView<?> list = popupList();
                assertEquals(20.0, list.snappedTopInset() + list.snappedBottomInset(),
                        "precondition: the stylesheet padding applies");
                assertEquals(3 * list.getFixedCellSize() + 20.0, list.getHeight(), 1e-6,
                        "the first show counts the list's CSS padding");
            } finally {
                suggestions.dispose();
                popup.dispose();
                stage.hide();
            }
        });
    }

    @Test
    @Tag("ui")
    public void listFollowsARowHeightSetInCss() throws InterruptedException {
        runOnFx(() -> {
            SuggestionListView<String> suggestions = new SuggestionListView<>();
            PopupSupport popup = popupFor(suggestions);
            suggestions.observeSuggestions(FXCollections.observableArrayList("a", "b", "c"));
            Stage stage = shownStage(".rx-suggestion-popup .rx-list-view { -fx-fixed-cell-size: 40; }");
            try {
                for (int open = 0; open < 2; open++) {
                    popup.show(stage.getScene().getRoot().getChildrenUnmodifiable().get(0));
                    RXListView<?> list = popupList();
                    assertEquals(40.0, list.getFixedCellSize(), "precondition: the stylesheet row height applies");
                    assertEquals(3 * 40.0 + list.snappedTopInset() + list.snappedBottomInset(), list.getHeight(),
                            1e-6, "show " + open + " sizes the list for three 40px rows");
                    popup.hide();
                }
            } finally {
                suggestions.dispose();
                popup.dispose();
                stage.hide();
            }
        });
    }

    @Test
    @Tag("ui")
    public void listKeepsAHeightSetInCssWhileFiltering() throws InterruptedException {
        runOnFx(() -> {
            SuggestionListView<String> suggestions = new SuggestionListView<>();
            PopupSupport popup = popupFor(suggestions);
            suggestions.observeSuggestions(FXCollections.observableArrayList("apple", "banana", "cherry"));
            Stage stage = shownStage(".rx-suggestion-popup .rx-list-view { -fx-pref-height: 150; }");
            try {
                popup.show(stage.getScene().getRoot().getChildrenUnmodifiable().get(0));
                assertEquals(150.0, popupList().getHeight(), 1e-6, "the stylesheet height applies on show");
                suggestions.applyFilter(s -> s.contains("an"));
                assertEquals(150.0, popupList().getHeight(), 1e-6,
                        "filtering does not override the stylesheet height");
            } finally {
                suggestions.dispose();
                popup.dispose();
                stage.hide();
            }
        });
    }

    @Test
    public void aListStylesheetGivesTheRowsNoCheckBoxes() throws InterruptedException {
        runOnFx(() -> {
            SuggestionListView<String> list = new SuggestionListView<>();
            list.observeSuggestions(FXCollections.observableArrayList("a", "b", "c"));
            Scene scene = new Scene(new StackPane(list), 320, 220);
            scene.getStylesheets().add("data:text/css;base64,"
                    + Base64.getEncoder().encodeToString(".rx-list-view { -rx-selection-visual-mode: checkbox; }".getBytes(StandardCharsets.UTF_8)));
            list.moveHighlight(1);
            scene.getRoot().applyCss();
            scene.getRoot().layout();
            assertEquals(RXListView.SelectionVisualMode.ROW, list.getSelectionVisualMode());
            assertNull(list.lookup(".selection-indicator > .check-box"));
            list.dispose();
        });
    }

    private static PopupSupport popupFor(SuggestionListView<?> list) {
        PopupSupport popup = new PopupSupport(list);
        popup.setPopupStyleClass(SuggestionListView.POPUP_STYLE_CLASS);
        return popup;
    }

    private static Stage shownStage(String css) {
        Stage stage = new Stage();
        Scene scene = new Scene(new StackPane(new Button("anchor")), 320, 220);
        scene.getStylesheets().add("data:text/css;base64,"
                + Base64.getEncoder().encodeToString(css.getBytes(StandardCharsets.UTF_8)));
        stage.setScene(scene);
        stage.show();
        return stage;
    }

    private static RXListView<?> popupList() {
        for (Window window : Window.getWindows()) {
            if (window instanceof PopupControl
                    && ((PopupControl) window).getStyleClass().contains(SuggestionListView.POPUP_STYLE_CLASS)) {
                Parent root = window.getScene().getRoot();
                root.applyCss();
                root.layout();
                return (RXListView<?>) root.lookup(".rx-list-view");
            }
        }
        throw new AssertionError("suggestion popup window not found");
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
        if (!latch.await(10, TimeUnit.SECONDS)) {
            throw new AssertionError("FX task did not complete");
        }
        Throwable t = error.get();
        if (t instanceof AssertionError) {
            throw (AssertionError) t;
        }
        if (t != null) {
            throw new AssertionError("FX task failed", t);
        }
    }
}
