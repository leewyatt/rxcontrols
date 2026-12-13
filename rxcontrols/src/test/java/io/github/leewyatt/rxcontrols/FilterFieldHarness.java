package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.popup.SearchRows.HistoryRow;
import io.github.leewyatt.rxcontrols.internal.popup.SearchRows.Row;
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
import javafx.scene.layout.VBox;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

/**
 * Test helper for the RXFilterField behavior tests: a field whose focus the test sets
 * directly, shown in a stage beside a default and a cancel button; keys, presses and
 * input method events fired at the field; and the rows and highlight read from its
 * popup window.
 */
final class FilterFieldHarness {

    // Node focus needs OS window focus, which a test JVM may not get; the popup opens
    // only for a focused field, so the test sets the focus directly.
    static final class FocusableField extends RXFilterField {

        void focusInPlace() {
            requestFocus();
            setFocused(true);
        }

        /** What a window losing focus does: the scene's focus owner stays the field. */
        void blurInPlace() {
            setFocused(false);
        }
    }

    final FocusableField field = new FocusableField();
    final Button ok = new Button("OK");
    final Button cancel = new Button("Cancel");
    final VBox root = new VBox(8, field, ok, cancel);
    final Stage stage = new Stage();
    final List<String> texts = new ArrayList<>();
    int actions;
    int defaults;
    int cancels;
    int pressesOnField;
    private int keysPastFilter;

    FilterFieldHarness() {
        field.textProperty().addListener((obs, oldText, text) -> texts.add(text));
        field.addEventHandler(ActionEvent.ACTION, event -> actions++);
        // The behavior's own key filter is the field's only filter: a key that reaches
        // a handler on the field was not consumed by it.
        field.addEventHandler(KeyEvent.KEY_PRESSED, event -> keysPastFilter++);
        field.addEventHandler(MouseEvent.MOUSE_PRESSED, event -> pressesOnField++);
        ok.setDefaultButton(true);
        ok.setOnAction(event -> defaults++);
        cancel.setCancelButton(true);
        cancel.setOnAction(event -> cancels++);
        stage.setScene(new Scene(root, 360, 260));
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

    // ==================== Input ====================

    /**
     * Fires a key press at the field.
     *
     * @return whether the filter field consumed it
     */
    boolean key(KeyCode code) {
        return key(code, false);
    }

    boolean key(KeyCode code, boolean shift) {
        int before = keysPastFilter;
        field.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, shift, false, false, false));
        return keysPastFilter == before;
    }

    /** Fires a key press with Control, Alt or Meta held; returns whether the filter field consumed it. */
    boolean modifiedKey(KeyCode code, boolean control, boolean alt, boolean meta) {
        int before = keysPastFilter;
        field.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, control, alt, meta));
        return keysPastFilter == before;
    }

    void pressInField() {
        field.fireEvent(mouse(MouseEvent.MOUSE_PRESSED, MouseButton.PRIMARY, true));
        field.fireEvent(mouse(MouseEvent.MOUSE_RELEASED, MouseButton.PRIMARY, false));
    }

    void compose(String composed) {
        field.fireEvent(new InputMethodEvent(InputMethodEvent.INPUT_METHOD_TEXT_CHANGED,
                List.of(new InputMethodTextRun(composed, InputMethodHighlight.UNSELECTED_RAW)), "",
                composed.length()));
    }

    void commit(String committed) {
        field.fireEvent(new InputMethodEvent(InputMethodEvent.INPUT_METHOD_TEXT_CHANGED, List.of(), committed, 0));
    }

    Node historyButton() {
        return field.lookup(".history-button");
    }

    static void click(Node node) {
        click(node, MouseButton.PRIMARY);
    }

    static void click(Node node, MouseButton button) {
        node.fireEvent(mouse(MouseEvent.MOUSE_PRESSED, button, true));
        node.fireEvent(mouse(MouseEvent.MOUSE_RELEASED, button, false));
        node.fireEvent(mouse(MouseEvent.MOUSE_CLICKED, button, false));
    }

    private static MouseEvent mouse(EventType<MouseEvent> type, MouseButton button, boolean down) {
        return new MouseEvent(type, 1, 1, 0, 0, button, 1,
                false, false, false, false, down && button == MouseButton.PRIMARY, false,
                down && button == MouseButton.SECONDARY, true, false, true, null);
    }

    // ==================== Popup ====================

    PopupControl popupWindow() {
        List<PopupControl> popups = new ArrayList<>();
        for (Window window : Window.getWindows()) {
            if (window instanceof PopupControl popup && popup.isShowing() && popup.getOwnerNode() == field
                    && popup.getStyleClass().contains("rx-filter-field-popup")) {
                popups.add(popup);
            }
        }
        if (popups.size() > 1) {
            throw new AssertionError("more than one history popup is showing");
        }
        return popups.isEmpty() ? null : popups.get(0);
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
    RXListView<Row<String>> list() {
        PopupControl popup = popupWindow();
        if (popup == null) {
            throw new AssertionError("the popup is not showing");
        }
        Parent popupRoot = popup.getScene().getRoot();
        popupRoot.applyCss();
        popupRoot.layout();
        return (RXListView<Row<String>>) popupRoot.lookup(".rx-list-view");
    }

    /** The texts of the rows; every row of this popup is a history entry. */
    List<String> rows() {
        return list().getItems().stream()
                .map(row -> row instanceof HistoryRow<String> history ? history.text() : "?" + row)
                .collect(Collectors.toList());
    }

    int highlight() {
        return list().getSelectionModel().getSelectedIndex();
    }

    RXListCell<?> cell(int index) {
        RXListView<Row<String>> list = list();
        list.scrollTo(index);
        list.layout();
        return list.lookupAll(".rx-list-cell").stream()
                .filter(node -> node instanceof RXListCell<?> cell && cell.getListView() == list
                        && cell.isVisible() && !cell.isEmpty() && cell.getIndex() == index)
                .map(node -> (RXListCell<?>) node)
                .findFirst()
                .orElseThrow(() -> new AssertionError("no cell shows row " + index));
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
