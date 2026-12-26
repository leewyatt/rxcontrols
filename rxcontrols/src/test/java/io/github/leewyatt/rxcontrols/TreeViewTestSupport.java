package io.github.leewyatt.rxcontrols;

import com.sun.javafx.scene.SceneHelper;
import io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems;
import javafx.application.Application;
import javafx.css.PseudoClass;
import javafx.event.EventType;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TreeItem;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * A tree view in a scene, driven by the events a user causes. The view is 300 pixels wide and
 * shows ten rows of 28 pixels.
 */
final class TreeViewTestSupport {

    static final double ROW = RXTreeView.DEFAULT_FIXED_CELL_SIZE;

    /** Keys held during an event. {@code SHORTCUT} is the one of the platform. */
    enum Held { SHIFT, SHORTCUT, ALT }

    final RXTreeView<String> view;
    final StackPane root;
    final Scene scene;

    TreeViewTestSupport(TreeItem<String> treeRoot) {
        this(new RXTreeView<>(treeRoot));
    }

    TreeViewTestSupport(RXTreeView<String> view) {
        this.view = view;
        root = new StackPane(view);
        // One pixel of padding on either side of the rows.
        scene = new Scene(root, 300.0, 10 * ROW + 2.0);
        layout();
    }

    static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
        PulseTestSupport.runFx(() -> Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA));
    }

    /** A root with items named {@code <prefix>0}, {@code <prefix>1} ... below it, expanded. */
    static TreeItem<String> numbered(String rootText, String prefix, int count) {
        TreeItem<String> parent = TreeTestItems.open(rootText);
        parent.getChildren().addAll(items(prefix, count));
        return parent;
    }

    static List<TreeItem<String>> items(String prefix, int count) {
        return IntStream.range(0, count).mapToObj(i -> new TreeItem<>(prefix + i)).toList();
    }

    void layout() {
        root.applyCss();
        root.layout();
    }

    /** Lets the requests a layout pass asks for be made and shown; call on the test thread. */
    void settle() throws InterruptedException {
        for (int i = 0; i < 3; i++) {
            PulseTestSupport.runFx(this::layout);
        }
    }

    // ==================== What is shown ====================

    TreeItem<String> item(String text) {
        return TreeTestItems.find(view.getRoot(), text);
    }

    MultipleSelectionModel<TreeItem<String>> selection() {
        return view.getSelectionModel();
    }

    void multiple() {
        selection().setSelectionMode(SelectionMode.MULTIPLE);
    }

    String selected() {
        return texts(selection().getSelectedItems());
    }

    String focused() {
        TreeItem<String> item = view.getFocusedItem();
        return item == null ? null : item.getValue();
    }

    static String texts(List<TreeItem<String>> items) {
        return String.join(" ", items.stream().map(TreeItem::getValue).toList());
    }

    /** The cells in the viewport, from the top. */
    @SuppressWarnings("unchecked")
    List<RXTreeCell<String>> cells() {
        Set<Node> nodes = view.lookupAll(".rx-tree-cell");
        return nodes.stream().filter(Node::isVisible).map(node -> (RXTreeCell<String>) node)
                .sorted(Comparator.comparingDouble(Node::getLayoutY)).toList();
    }

    /** The texts of the rows in the viewport, from the top. */
    String shown() {
        return String.join(" ", cells().stream().map(RXTreeCell::getText).toList());
    }

    /** The status rows in the viewport, from the top. */
    List<Node> statusRows() {
        return view.lookupAll(".status-row").stream().filter(Node::isVisible)
                .sorted(Comparator.comparingDouble(Node::getLayoutY)).toList();
    }

    Node statusRow() {
        List<Node> nodes = statusRows();
        return nodes.isEmpty() ? null : nodes.get(0);
    }

    /** What the status rows in the viewport say, from the top. */
    String said() {
        return String.join(" | ", statusRows().stream().map(Node::getAccessibleText).toList());
    }

    static boolean is(Node node, String pseudoClass) {
        return node.getPseudoClassStates().contains(PseudoClass.getPseudoClass(pseudoClass));
    }

    RXTreeCell<String> cell(String text) {
        return cells().stream().filter(cell -> text.equals(cell.getText())).findFirst().orElse(null);
    }

    Node arrow(String text) {
        return cell(text).lookup(".arrow-button");
    }

    /** Where the row of an item is in the viewport. */
    double top(String text) {
        return cell(text).getLayoutY();
    }

    ScrollBar scrollBar() {
        return (ScrollBar) view.lookup(".scroll-bar");
    }

    void scrollToOffset(double offset) {
        scrollBar().setValue(offset);
        layout();
    }

    // ==================== Input ====================

    void key(KeyCode code, Held... held) {
        keyText(code, "", held);
    }

    void keyText(KeyCode code, String text, Held... held) {
        view.fireEvent(keyEvent(code, text, held));
        layout();
    }

    static KeyEvent keyEvent(KeyCode code, String text, Held... held) {
        List<Held> keys = List.of(held);
        boolean shortcut = keys.contains(Held.SHORTCUT);
        return new KeyEvent(KeyEvent.KEY_PRESSED, text, text, code, keys.contains(Held.SHIFT),
                shortcut && !isMac(), keys.contains(Held.ALT), shortcut && isMac());
    }

    private static boolean isMac() {
        return System.getProperty("os.name").startsWith("Mac");
    }

    void click(String text, Held... held) {
        click(cell(text), MouseButton.PRIMARY, 1, held);
    }

    void doubleClick(String text) {
        click(cell(text), MouseButton.PRIMARY, 1);
        click(cell(text), MouseButton.PRIMARY, 2);
    }

    void click(Node node, MouseButton button, int clicks, Held... held) {
        Bounds bounds = node.getLayoutBounds();
        Point2D at = node.localToScene(bounds.getCenterX(), bounds.getCenterY());
        mouse(MouseEvent.MOUSE_MOVED, at, MouseButton.NONE, 0, held);
        mouse(MouseEvent.MOUSE_PRESSED, at, button, clicks, held);
        // The scene makes the click event itself.
        mouse(MouseEvent.MOUSE_RELEASED, at, button, clicks, held);
        layout();
    }

    /** The scene picks the target itself. */
    void mouse(EventType<MouseEvent> type, Point2D at, MouseButton button, int clicks, Held... held) {
        List<Held> keys = List.of(held);
        boolean shortcut = keys.contains(Held.SHORTCUT);
        boolean down = type == MouseEvent.MOUSE_PRESSED || type == MouseEvent.MOUSE_DRAGGED;
        SceneHelper.processMouseEvent(scene, new MouseEvent(type, at.getX(), at.getY(), at.getX(), at.getY(),
                button, clicks, keys.contains(Held.SHIFT), shortcut && !isMac(), keys.contains(Held.ALT),
                shortcut && isMac(), down && button == MouseButton.PRIMARY, false,
                down && button == MouseButton.SECONDARY, false, button == MouseButton.SECONDARY, true, null));
    }
}
