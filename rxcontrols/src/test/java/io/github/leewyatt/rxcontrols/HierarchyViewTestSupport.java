package io.github.leewyatt.rxcontrols;

import com.sun.javafx.scene.SceneHelper;
import io.github.leewyatt.rxcontrols.TreeViewTestSupport.Held;
import io.github.leewyatt.rxcontrols.internal.tree.TreeTestItems;
import javafx.application.Application;
import javafx.css.PseudoClass;
import javafx.event.EventType;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TreeItem;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Path;

import java.util.List;
import java.util.Map;

/**
 * A hierarchy view in a scene, driven by the events a user causes. The cards have the sizes given
 * for their texts, or 100 x 40, and nothing is animated unless a test asks for it.
 */
final class HierarchyViewTestSupport {

    final RXHierarchyView<String> view;
    final StackPane root;
    final Scene scene;

    HierarchyViewTestSupport(TreeItem<String> treeRoot) {
        this(treeRoot, Map.of());
    }

    HierarchyViewTestSupport(TreeItem<String> treeRoot, Map<String, double[]> sizes) {
        view = new RXHierarchyView<>(treeRoot);
        view.setAnimated(false);
        view.setCellFactory(owner -> new SizedCell(sizes));
        root = new StackPane(view);
        scene = new Scene(root, 1200.0, 900.0);
        layout();
    }

    static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
        PulseTestSupport.runFx(() -> Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA));
    }

    /** A card of a size that depends on its text only. */
    private static final class SizedCell extends RXHierarchyCell<String> {

        private final Map<String, double[]> sizes;

        private SizedCell(Map<String, double[]> sizes) {
            this.sizes = sizes;
        }

        @Override
        protected void updateItem(String item, boolean empty) {
            super.updateItem(item, empty);
            double[] size = empty ? new double[]{0.0, 0.0} : sizes.getOrDefault(item, new double[]{100.0, 40.0});
            setText(empty ? null : item);
            setPrefSize(size[0], size[1]);
        }
    }

    /** R -> [A -> [A1, A2], B -> [B1, B2]] */
    static TreeItem<String> twoLevels() {
        return TreeTestItems.open("R",
                TreeTestItems.open("A", TreeTestItems.item("A1"), TreeTestItems.item("A2")),
                TreeTestItems.open("B", TreeTestItems.item("B1"), TreeTestItems.item("B2")));
    }

    void layout() {
        root.applyCss();
        root.layout();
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
        return TreeViewTestSupport.texts(selection().getSelectedItems());
    }

    String focused() {
        TreeItem<String> item = view.getFocusedItem();
        return item == null ? null : item.getValue();
    }

    Parent content() {
        return (Parent) view.lookup(".content");
    }

    /** The cells in the order they are in the scene. */
    @SuppressWarnings("unchecked")
    List<RXHierarchyCell<String>> cells() {
        return content().getChildrenUnmodifiable().stream().filter(RXHierarchyCell.class::isInstance)
                .map(node -> (RXHierarchyCell<String>) node).toList();
    }

    /** The texts of the cells, in the order they are in the scene. */
    String shown() {
        return String.join(" ", cells().stream().map(RXHierarchyCell::getItem).toList());
    }

    RXHierarchyCell<String> cell(String text) {
        return cells().stream().filter(cell -> text.equals(cell.getItem())).findFirst().orElse(null);
    }

    Node arrow(String text) {
        return cell(text).lookup(".arrow-button");
    }

    /** Where a card is in the content, without the button that sticks out of it. */
    Bounds card(String text) {
        RXHierarchyCell<String> cell = cell(text);
        return new BoundingBox(cell.getLayoutX(), cell.getLayoutY(), cell.getWidth(), cell.getHeight());
    }

    /** The lines that can be seen. */
    List<Path> connectors() {
        return content().lookupAll(".connector").stream().filter(Node::isVisible).map(node -> (Path) node).toList();
    }

    /** Whether a line passes a place in the content, up to a pixel beside it. */
    boolean isLineAt(double x, double y) {
        for (Path connector : connectors()) {
            for (double shift = -1.0; shift <= 1.0; shift += 0.5) {
                // Not intersects, which only looks at the bounds.
                if (connector.contains(x + shift, y) || connector.contains(x, y + shift)) {
                    return true;
                }
            }
        }
        return false;
    }

    static boolean is(Node node, String pseudoClass) {
        return node.getPseudoClassStates().contains(PseudoClass.getPseudoClass(pseudoClass));
    }

    // ==================== Input ====================

    void key(KeyCode code, Held... held) {
        view.fireEvent(TreeViewTestSupport.keyEvent(code, "", held));
        layout();
    }

    void click(String text, Held... held) {
        click(cell(text), MouseButton.PRIMARY, 1, held);
    }

    void click(Node node, MouseButton button, int clicks, Held... held) {
        Bounds bounds = node.getLayoutBounds();
        Point2D at = node.localToScene(bounds.getCenterX(), bounds.getCenterY());
        clickAt(at, button, clicks, held);
    }

    void clickAt(Point2D at, MouseButton button, int clicks, Held... held) {
        mouse(MouseEvent.MOUSE_MOVED, at, MouseButton.NONE, 0, held);
        mouse(MouseEvent.MOUSE_PRESSED, at, button, clicks, held);
        // The scene makes the click event itself.
        mouse(MouseEvent.MOUSE_RELEASED, at, button, clicks, held);
        layout();
    }

    void drag(String text, double x, double y) {
        RXHierarchyCell<String> cell = cell(text);
        dragFrom(cell.localToScene(cell.getWidth() / 2.0, cell.getHeight() / 2.0), x, y);
    }

    void dragFrom(Point2D from, double x, double y) {
        mouse(MouseEvent.MOUSE_MOVED, from, MouseButton.NONE, 0);
        mouse(MouseEvent.MOUSE_PRESSED, from, MouseButton.PRIMARY, 1);
        mouse(MouseEvent.MOUSE_DRAGGED, from.add(x, y), MouseButton.PRIMARY, 1);
        layout();
        mouse(MouseEvent.MOUSE_RELEASED, from.add(x, y), MouseButton.PRIMARY, 1);
        layout();
    }

    /** The scene picks the target itself. */
    void mouse(EventType<MouseEvent> type, Point2D at, MouseButton button, int clicks, Held... held) {
        List<Held> keys = List.of(held);
        boolean shortcut = keys.contains(Held.SHORTCUT);
        boolean mac = System.getProperty("os.name").startsWith("Mac");
        boolean down = type == MouseEvent.MOUSE_PRESSED || type == MouseEvent.MOUSE_DRAGGED;
        SceneHelper.processMouseEvent(scene, new MouseEvent(type, at.getX(), at.getY(), at.getX(), at.getY(),
                button, clicks, keys.contains(Held.SHIFT), shortcut && !mac, keys.contains(Held.ALT), shortcut && mac,
                down && button == MouseButton.PRIMARY, false, down && button == MouseButton.SECONDARY, false,
                button == MouseButton.SECONDARY, type != MouseEvent.MOUSE_DRAGGED, null));
    }
}
