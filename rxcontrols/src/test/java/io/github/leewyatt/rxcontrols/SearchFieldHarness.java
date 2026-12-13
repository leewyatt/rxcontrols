package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXSearchEvent;
import io.github.leewyatt.rxcontrols.internal.popup.SearchRows.HistoryRow;
import io.github.leewyatt.rxcontrols.internal.popup.SearchRows.Row;
import io.github.leewyatt.rxcontrols.internal.popup.SearchRows.SuggestionRow;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.event.EventType;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.PopupControl;
import javafx.scene.input.InputMethodEvent;
import javafx.scene.input.InputMethodHighlight;
import javafx.scene.input.InputMethodTextRun;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Test helper for the RXSearchField behavior tests: a field whose focus the test sets
 * directly, shown in a stage beside a cancel button; keys, presses and input method
 * events fired at the field; and the rows and highlight read from its popup window.
 *
 * @param <T> the suggestion type
 */
final class SearchFieldHarness<T> {

    /** A book: two editions share a title and differ in the ISBN. */
    record Book(String title, String isbn) {
        @Override
        public boolean equals(Object other) {
            return other instanceof Book book && isbn.equals(book.isbn);
        }

        @Override
        public int hashCode() {
            return isbn.hashCode();
        }
    }

    // Node focus needs OS window focus, which a test JVM may not get; the popup opens
    // only for a focused field, so the test sets the focus directly.
    static final class FocusableField<T> extends RXSearchField<T> {

        void focusInPlace() {
            requestFocus();
            setFocused(true);
        }

        void blurInPlace() {
            setFocused(false);
        }
    }

    final FocusableField<T> field = new FocusableField<>();
    final Button cancel = new Button("Cancel");
    final Stage stage = new Stage();
    final List<String> queries = new ArrayList<>();
    final List<CompletableFuture<List<T>>> futures = new ArrayList<>();
    final List<RXSearchEvent<T>> submitted = new ArrayList<>();
    int actions;
    int cancels;
    private int keysPastFilter;

    SearchFieldHarness() {
        field.setRequestDelay(Duration.ZERO);
        field.setOnSubmitted(submitted::add);
        field.addEventHandler(ActionEvent.ACTION, event -> actions++);
        // The behavior's own key filter is the field's only filter: a key that reaches
        // a handler on the field was not consumed by it.
        field.addEventHandler(KeyEvent.KEY_PRESSED, event -> keysPastFilter++);
        cancel.setCancelButton(true);
        cancel.setOnAction(event -> cancels++);
        stage.setScene(new Scene(new VBox(8, field, cancel), 360, 220));
        Rectangle2D screen = Screen.getPrimary().getVisualBounds();
        stage.setX(screen.getMinX() + 60);
        stage.setY(screen.getMinY() + 60);
        stage.show();
        settle(field);
        field.focusInPlace();
    }

    void close() {
        stage.hide();
    }

    // ==================== Suggestion sources ====================

    /** Every request gets a future of its own, which the test completes. */
    void useFutures() {
        field.setSuggestionFactory(query -> {
            queries.add(query);
            CompletableFuture<List<T>> future = new CompletableFuture<>();
            futures.add(future);
            return future;
        });
    }

    /** Every request is answered at once. */
    void useAnswers(Function<String, List<T>> answers) {
        field.setSuggestionFactory(query -> {
            queries.add(query);
            return CompletableFuture.completedFuture(answers.apply(query));
        });
    }

    CompletableFuture<List<T>> lastFuture() {
        return futures.get(futures.size() - 1);
    }

    // ==================== Input ====================

    /**
     * Fires a key press at the field.
     *
     * @return whether the search field consumed it
     */
    boolean key(KeyCode code) {
        return key(code, false);
    }

    boolean key(KeyCode code, boolean shift) {
        int before = keysPastFilter;
        field.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, shift, false, false, false));
        return keysPastFilter == before;
    }

    /** Fires a key press with Control, Alt or Meta held; returns whether the search field consumed it. */
    boolean modifiedKey(KeyCode code, boolean control, boolean alt, boolean meta) {
        int before = keysPastFilter;
        field.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, control, alt, meta));
        return keysPastFilter == before;
    }

    void pressInField() {
        field.fireEvent(mouse(MouseEvent.MOUSE_PRESSED, true));
        field.fireEvent(mouse(MouseEvent.MOUSE_RELEASED, false));
    }

    void compose(String composed) {
        field.fireEvent(new InputMethodEvent(InputMethodEvent.INPUT_METHOD_TEXT_CHANGED,
                List.of(new InputMethodTextRun(composed, InputMethodHighlight.UNSELECTED_RAW)), "",
                composed.length()));
    }

    void commit(String committed) {
        field.fireEvent(new InputMethodEvent(InputMethodEvent.INPUT_METHOD_TEXT_CHANGED, List.of(), committed, 0));
    }

    static void click(Node node) {
        node.fireEvent(mouse(MouseEvent.MOUSE_PRESSED, true));
        node.fireEvent(mouse(MouseEvent.MOUSE_RELEASED, false));
        node.fireEvent(mouse(MouseEvent.MOUSE_CLICKED, false));
    }

    private static MouseEvent mouse(EventType<MouseEvent> type, boolean primaryDown) {
        return new MouseEvent(type, 1, 1, 0, 0, MouseButton.PRIMARY, 1,
                false, false, false, false, primaryDown, false, false, true, false, true, null);
    }

    // ==================== Popup ====================

    PopupControl popupWindow() {
        for (Window window : Window.getWindows()) {
            if (window instanceof PopupControl popup && popup.isShowing() && popup.getOwnerNode() == field
                    && popup.getStyleClass().contains("rx-search-field-popup")) {
                return popup;
            }
        }
        return null;
    }

    /** The distance on screen from the bottom of the field to the top of the popup's content. */
    double popupGap() {
        Node content = list().getParent();
        return content.localToScreen(content.getBoundsInLocal()).getMinY()
                - field.localToScreen(field.getBoundsInLocal()).getMaxY();
    }

    boolean popupOpen() {
        return popupWindow() != null;
    }

    @SuppressWarnings("unchecked")
    RXListView<Row<T>> list() {
        PopupControl popup = popupWindow();
        if (popup == null) {
            throw new AssertionError("the popup is not showing");
        }
        Parent root = popup.getScene().getRoot();
        root.applyCss();
        root.layout();
        return (RXListView<Row<T>>) root.lookup(".rx-list-view");
    }

    /**
     * The rows: {@code h:} a recent search, {@code s:} a suggestion; then {@code !}
     * when the status area under the rows shows.
     */
    List<String> rows() {
        List<String> rows = list().getItems().stream().map(SearchFieldHarness::describe)
                .collect(Collectors.toCollection(ArrayList::new));
        if (statusSlot().isVisible()) {
            rows.add("!");
        }
        return rows;
    }

    /** The area under the rows that shows the failure message or the application's node. */
    Region statusSlot() {
        return (Region) list().getParent().lookup(".status-slot");
    }

    int highlight() {
        return list().getSelectionModel().getSelectedIndex();
    }

    RXListCell<?> cell(int index) {
        RXListView<Row<T>> list = list();
        list.scrollTo(index);
        list.layout();
        return list.lookupAll(".rx-list-cell").stream()
                .filter(node -> node instanceof RXListCell<?> cell && cell.getListView() == list
                        && cell.isVisible() && !cell.isEmpty() && cell.getIndex() == index)
                .map(node -> (RXListCell<?>) node)
                .findFirst()
                .orElseThrow(() -> new AssertionError("no cell shows row " + index));
    }

    private static String describe(Row<?> row) {
        if (row instanceof HistoryRow<?> history) {
            return "h:" + history.text();
        }
        if (row instanceof SuggestionRow<?> suggestion) {
            return "s:" + suggestion.item();
        }
        throw new AssertionError("unknown row " + row);
    }

    // ==================== FX thread ====================

    static void settle(Node node) {
        node.getScene().getRoot().applyCss();
        node.getScene().getRoot().layout();
    }

    static void startToolkit() throws InterruptedException {
        // Each test closes its stage; the toolkit must outlive the last one.
        Platform.setImplicitExit(false);
        CountDownLatch latch = new CountDownLatch(1);
        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException alreadyRunning) {
            latch.countDown();
        }
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("JavaFX toolkit did not start");
        }
    }

    static void runOnFx(Runnable action) throws InterruptedException {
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
        if (t instanceof AssertionError assertion) {
            throw assertion;
        }
        if (t instanceof RuntimeException runtime) {
            throw runtime;
        }
        if (t != null) {
            throw new AssertionError(t);
        }
    }
}
