package io.github.leewyatt.rxcontrols;

import com.sun.javafx.scene.SceneHelper;
import io.github.leewyatt.rxcontrols.internal.CommandPaletteModel.Row;
import javafx.event.EventType;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.input.InputMethodEvent;
import javafx.scene.input.InputMethodHighlight;
import javafx.scene.input.InputMethodTextRun;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.layout.StackPane;

import java.util.ArrayList;
import java.util.List;

/**
 * A palette over a window content with one button, driven by the events a user causes.
 * The handlers of the commands add their text to {@link #log}.
 */
final class CommandPaletteTestSupport {

    final List<String> log = new ArrayList<>();
    final RXCommandPalette palette = new RXCommandPalette();
    final Button owner = new Button("Commands");
    final RXOverlayPane root = new RXOverlayPane(new StackPane(owner));
    final Scene scene = new Scene(root, 900.0, 700.0);

    RXCommand add(String text) {
        RXCommand command = command(text);
        palette.getCommands().add(command);
        return command;
    }

    RXCommand command(String text) {
        return new RXCommand(text, event -> log.add(text));
    }

    void show() {
        owner.requestFocus();
        palette.show(owner);
        layout();
    }

    void layout() {
        root.applyCss();
        root.layout();
    }

    // ==================== Nodes ====================

    TextField field() {
        return (TextField) palette.lookup(".query-field");
    }

    Button backButton() {
        return (Button) palette.lookup(".back-button");
    }

    @SuppressWarnings("unchecked")
    RXListView<Row> list() {
        return (RXListView<Row>) palette.lookup(".rx-list-view");
    }

    RXDialog<?> dialog() {
        Node node = palette;
        while (!(node instanceof RXDialog<?>)) {
            node = node.getParent();
        }
        return (RXDialog<?>) node;
    }

    Node card() {
        return dialog().lookup(".panel");
    }

    List<String> texts() {
        return list().getItems().stream().map(row -> row.command().getText()).toList();
    }

    /** The text of the row shown as active, or {@code null}. */
    String active() {
        Row row = list().getSelectionModel().getSelectedItem();
        return row == null ? null : row.command().getText();
    }

    RXListCell<?> cell(String text) {
        for (int i = 0; i < list().getItems().size(); i++) {
            if (text.equals(list().getItems().get(i).command().getText())) {
                return (RXListCell<?>) list().queryAccessibleAttribute(AccessibleAttribute.ITEM_AT_INDEX, i);
            }
        }
        return null;
    }

    // ==================== Input ====================

    void type(String text) {
        field().setText(text);
        layout();
    }

    void key(KeyCode code) {
        press(scene.getFocusOwner(), code);
    }

    void press(Node target, KeyCode code) {
        target.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
        layout();
    }

    /** An input method shows this text in the field, not committed yet. */
    void compose(String composed) {
        List<InputMethodTextRun> runs = composed.isEmpty()
                ? List.of() : List.of(new InputMethodTextRun(composed, InputMethodHighlight.UNSELECTED_RAW));
        field().fireEvent(new InputMethodEvent(
                InputMethodEvent.INPUT_METHOD_TEXT_CHANGED, runs, "", composed.length()));
        layout();
    }

    void commit(String text) {
        field().fireEvent(new InputMethodEvent(
                InputMethodEvent.INPUT_METHOD_TEXT_CHANGED, List.of(), text, text.length()));
        layout();
    }

    /** The pointer at the center of a node: the scene picks the target itself. */
    void pointer(Node node, EventType<MouseEvent> type, MouseButton button) {
        Bounds bounds = node.getLayoutBounds();
        Point2D at = node.localToScene(bounds.getCenterX(), bounds.getCenterY());
        boolean down = type == MouseEvent.MOUSE_PRESSED;
        SceneHelper.processMouseEvent(scene, new MouseEvent(type, at.getX(), at.getY(), at.getX(), at.getY(),
                button, button == MouseButton.NONE ? 0 : 1, false, false, false, false,
                down && button == MouseButton.PRIMARY, false, down && button == MouseButton.SECONDARY,
                false, false, false, null));
    }

    void pointerClick(Node node, MouseButton button) {
        pointer(node, MouseEvent.MOUSE_PRESSED, button);
        pointer(node, MouseEvent.MOUSE_RELEASED, button);
        layout();
    }

    void click(Node node) {
        mouse(node, MouseEvent.MOUSE_PRESSED, MouseButton.PRIMARY, 1);
        mouse(node, MouseEvent.MOUSE_RELEASED, MouseButton.PRIMARY, 1);
        mouse(node, MouseEvent.MOUSE_CLICKED, MouseButton.PRIMARY, 1);
        layout();
    }

    static void mouse(Node node, EventType<MouseEvent> type, MouseButton button, int clicks) {
        Bounds bounds = node.getBoundsInLocal();
        double x = bounds.getCenterX();
        double y = bounds.getCenterY();
        node.fireEvent(new MouseEvent(type, x, y, x, y, button, clicks, false, false, false, false,
                button == MouseButton.PRIMARY && type == MouseEvent.MOUSE_PRESSED, false, false, false, false, true,
                new PickResult(node, x, y)));
    }
}
