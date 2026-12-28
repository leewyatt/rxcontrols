package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXColorPresetGroup;
import io.github.leewyatt.rxcontrols.RXTitledPane;
import io.github.leewyatt.rxcontrols.internal.color.ColorMath;
import io.github.leewyatt.rxcontrols.internal.color.ColorSwatch;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.collections.ObservableList;
import javafx.css.PseudoClass;
import javafx.geometry.Bounds;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Orientation;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * The preset section of a color view: a scroll pane of preset groups, each a
 * flow of swatches, under a collapsible {@link RXTitledPane} header when the
 * group has a label.
 *
 * <p>Each group's swatches are one Tab stop with a keyboard cursor (the
 * {@code :focused} pseudo-class on a swatch). It shows on the selected swatch,
 * or the first, when the group gets the focus other than by a click; after a
 * click it shows from the first navigation key. The arrow keys move it, Home /
 * End jump to the ends, Enter / Space pick. A click picks the swatch under the
 * pointer. Group nodes are reused while the same
 * group instance stays in the list, so a group keeps its expanded state; input
 * handlers sit on the section's container, never on the rebuilt nodes.
 */
final class ColorPresetSection extends ScrollPane {

    // ==================== Host ====================

    /** What the section needs from the view's skin. */
    interface Host {

        /** Whether the skin has been disposed. */
        boolean disposed();

        /** The current value, or {@code null}. */
        Color value();

        /** Whether the opacity is edited; when not, selection ignores it. */
        boolean alphaEnabled();

        /** Picks a preset color as one complete user edit. */
        void pick(Color color);
    }

    // ==================== Constants ====================

    private static final PseudoClass CURSOR = PseudoClass.getPseudoClass("focused");
    private static final double SWATCH_SIZE = 24.0;
    private static final double MAX_HEIGHT = 240.0;

    // ==================== Nodes ====================

    private final Host host;
    private final VBox groups = new VBox();
    private final Map<RXColorPresetGroup, GroupNode> cache = new IdentityHashMap<>();
    private final List<GroupNode> shown = new ArrayList<>();

    ColorPresetSection(Host host) {
        this.host = host;
        groups.getStyleClass().add("groups");
        getStyleClass().add("preset-section");
        setContent(groups);
        setFitToWidth(true);
        setHbarPolicy(ScrollBarPolicy.NEVER);
        setVbarPolicy(ScrollBarPolicy.AS_NEEDED);
        setFocusTraversable(false);
        setMaxHeight(MAX_HEIGHT);
        // The swatches wrap to the width the panel gives them and never widen it: a
        // horizontal FlowPane asks for at least its prefWrapLength (400 by default).
        setPrefWidth(0.0);
        setVisible(false);
        setManaged(false);
    }

    // Fitted to its width with no horizontal bar, so its height depends on its width;
    // ScrollPane does not say so itself, and parents would ask for its height at the
    // FlowPane's default wrap length instead of the width it gets.
    @Override
    public Orientation getContentBias() {
        return Orientation.HORIZONTAL;
    }

    // Never takes the focus: the scroll pane's behavior requests it on every press,
    // which would pull it off the swatch group the press has just focused, and the
    // arrow keys would then scroll the section instead of moving the cursor.
    @Override
    public void requestFocus() {
    }

    /** Wires input and the preset list; everything is released when the disposer runs. */
    void install(RXSkinDisposer disposer, ObservableList<RXColorPresetGroup> presets) {
        // Filters: a labeled group sits in a titled pane, and a skinned control
        // consumes the mouse events that reach it, so they never bubble up here.
        disposer.registerEventFilter(groups, MouseEvent.MOUSE_PRESSED, this::onPressed);
        disposer.registerEventFilter(groups, MouseEvent.MOUSE_CLICKED, this::onClicked);
        disposer.registerEventHandler(groups, KeyEvent.KEY_PRESSED, this::onKey);
        // A listener removed while the list is notifying still gets that notification,
        // so an earlier list listener that replaced the skin would reach this one after dispose.
        disposer.registerListener(presets, () -> {
            if (!host.disposed()) {
                rebuild(presets);
            }
        });
        disposer.registerDisposeTask(() -> {
            groups.getChildren().clear();
            cache.clear();
            shown.clear();
        });
        rebuild(presets);
    }

    // ==================== Build ====================

    private void rebuild(List<RXColorPresetGroup> presets) {
        shown.clear();
        Map<RXColorPresetGroup, GroupNode> kept = new IdentityHashMap<>();
        for (RXColorPresetGroup group : presets) {
            if (group == null || kept.containsKey(group)) {
                continue;
            }
            GroupNode node = cache.get(group);
            if (node == null) {
                node = new GroupNode(group);
            }
            kept.put(group, node);
            shown.add(node);
        }
        cache.clear();
        cache.putAll(kept);
        List<Node> roots = new ArrayList<>(shown.size());
        for (GroupNode node : shown) {
            roots.add(node.root);
        }
        groups.getChildren().setAll(roots);
        boolean any = !shown.isEmpty();
        setVisible(any);
        setManaged(any);
        refresh();
    }

    // ==================== Selection ====================

    /** Marks the swatches equal to the value on the 8-bit grid. */
    void refresh() {
        Color value = host.value();
        boolean ignoreOpacity = !host.alphaEnabled();
        for (GroupNode node : shown) {
            for (ColorSwatch swatch : node.swatchList) {
                swatch.markSelected(ColorMath.sameOnGrid(swatch.getColor(), value, ignoreOpacity));
            }
        }
    }

    // ==================== Input ====================

    private void onPressed(MouseEvent event) {
        GroupNode node = groupOf(event.getTarget());
        if (node != null && event.getButton() == MouseButton.PRIMARY && swatchOf(event.getTarget()) != null) {
            // Focus first: a field being edited finishes before the pick.
            node.pointerFocus = true;
            node.swatches.requestFocus();
        }
    }

    private void onClicked(MouseEvent event) {
        ColorSwatch swatch = swatchOf(event.getTarget());
        GroupNode node = groupOf(event.getTarget());
        if (swatch == null || node == null || event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        event.consume();
        node.pick(swatch);
    }

    private void onKey(KeyEvent event) {
        GroupNode node = groupOf(event.getTarget());
        if (node == null || event.getTarget() != node.swatches || node.swatchList.isEmpty()) {
            return;
        }
        int last = node.swatchList.size() - 1;
        int current = node.cursor >= 0 ? node.cursor : node.initialIndex();
        int columns = node.columns();
        // The flow is mirrored right to left, so the arrows follow what the user sees.
        int forward = node.swatches.getEffectiveNodeOrientation() == NodeOrientation.RIGHT_TO_LEFT ? -1 : 1;
        int next;
        switch (event.getCode()) {
            case LEFT:
                next = current - forward;
                break;
            case RIGHT:
                next = current + forward;
                break;
            case UP:
                next = current < columns ? current : current - columns;
                break;
            case DOWN:
                // Stays on the last row; from the row above a shorter last row it still
                // reaches the last swatch (clamped below).
                next = current / columns == last / columns ? current : current + columns;
                break;
            case HOME:
                next = 0;
                break;
            case END:
                next = last;
                break;
            case ENTER:
            case SPACE:
                event.consume();
                if (node.cursor >= 0) {
                    host.pick(node.swatchList.get(node.cursor).getColor());
                }
                return;
            default:
                return;
        }
        event.consume();
        if (node.cursor < 0) {
            // The first navigation key shows the cursor before it moves it.
            next = current;
        }
        node.pointerFocus = false;
        node.moveCursor(Math.max(0, Math.min(last, next)), true);
        reveal(node.swatchList.get(node.cursor));
    }

    /** Scrolls the section, if it must, so that the swatch is in view. */
    private void reveal(Node swatch) {
        double viewportHeight = getViewportBounds().getHeight();
        double scrollable = groups.getLayoutBounds().getHeight() - viewportHeight;
        if (scrollable <= 0.0 || swatch.getScene() == null) {
            return;
        }
        Bounds bounds = groups.sceneToLocal(swatch.localToScene(swatch.getLayoutBounds()));
        double range = getVmax() - getVmin();
        double top = (getVvalue() - getVmin()) / range * scrollable;
        double target = top;
        if (bounds.getMinY() < top) {
            target = bounds.getMinY();
        } else if (bounds.getMaxY() > top + viewportHeight) {
            target = bounds.getMaxY() - viewportHeight;
        }
        if (target != top) {
            setVvalue(getVmin() + target / scrollable * range);
        }
    }

    private GroupNode groupOf(Object target) {
        Node node = target instanceof Node ? (Node) target : null;
        while (node != null && node != groups) {
            for (GroupNode group : shown) {
                if (group.swatches == node) {
                    return group;
                }
            }
            node = node.getParent();
        }
        return null;
    }

    private static ColorSwatch swatchOf(Object target) {
        Node node = target instanceof Node ? (Node) target : null;
        while (node != null) {
            if (node instanceof ColorSwatch) {
                return (ColorSwatch) node;
            }
            node = node.getParent();
        }
        return null;
    }

    // ==================== Group node ====================

    private final class GroupNode {

        private final FlowPane swatches = new FlowPane();
        private final Node root;
        private final List<ColorSwatch> swatchList = new ArrayList<>();
        /** The keyboard cursor index, or -1 for none; it may be set and hidden. */
        private int cursor = -1;
        /** Whether the focus came from a press on a swatch, with no key pressed since. */
        private boolean pointerFocus;

        private GroupNode(RXColorPresetGroup group) {
            swatches.getStyleClass().add("swatches");
            swatches.setFocusTraversable(true);
            swatches.setAccessibleRole(AccessibleRole.LIST_VIEW);
            for (Color color : group.colors()) {
                // Not a Tab stop (the group is), so it stays a region and handles the
                // assistive press itself, as a click does.
                ColorSwatch swatch = new ColorSwatch("preset") {
                    @Override
                    public void executeAccessibleAction(AccessibleAction action, Object... parameters) {
                        if (action == AccessibleAction.FIRE) {
                            pick(this);
                        } else {
                            super.executeAccessibleAction(action, parameters);
                        }
                    }
                };
                swatch.setPrefSize(SWATCH_SIZE, SWATCH_SIZE);
                swatch.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
                swatch.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
                swatch.setAccessibleRole(AccessibleRole.TOGGLE_BUTTON);
                Region check = new Region();
                check.getStyleClass().add("check");
                RXSizing.lockToPrefSize(check);
                swatch.addDecoration(check);
                swatch.showColor(color);
                swatchList.add(swatch);
            }
            swatches.getChildren().addAll(swatchList);
            swatches.focusedProperty().addListener(observable -> {
                if (swatches.isFocused()) {
                    // A click picks what it shows; focus from the keyboard or code needs
                    // to show where it is, and Enter / Space then pick at once.
                    if (!pointerFocus) {
                        moveCursor(cursor >= 0 ? cursor : initialIndex(), true);
                        if (cursor >= 0) {
                            reveal(swatchList.get(cursor));
                        }
                    }
                } else {
                    moveCursor(cursor, false);
                    // A deactivated window keeps the grid as its focus owner: the cursor
                    // and how the focus came are kept for when the window comes back.
                    if (!isFocusOwner()) {
                        cursor = -1;
                        pointerFocus = false;
                    }
                }
            });
            String label = group.label();
            if (label == null || label.isBlank()) {
                swatches.getStyleClass().add("group");
                swatches.setAccessibleText(Translations.text("RXColorView.presets"));
                root = swatches;
            } else {
                RXTitledPane pane = new RXTitledPane(label, swatches);
                pane.getStyleClass().add("group");
                pane.setExpanded(group.defaultExpanded());
                swatches.setAccessibleText(label);
                root = pane;
            }
        }

        /** Picks a swatch's color as a click does; the cursor stays hidden. */
        private void pick(ColorSwatch swatch) {
            moveCursor(swatchList.indexOf(swatch), false);
            host.pick(swatch.getColor());
        }

        /** Where the cursor starts: the first selected swatch, else the first one; -1 when empty. */
        private int initialIndex() {
            for (int i = 0; i < swatchList.size(); i++) {
                if (swatchList.get(i).isSelected()) {
                    return i;
                }
            }
            return swatchList.isEmpty() ? -1 : 0;
        }

        private boolean isFocusOwner() {
            Scene scene = swatches.getScene();
            return scene != null && scene.getFocusOwner() == swatches;
        }

        private void moveCursor(int index, boolean visible) {
            for (int i = 0; i < swatchList.size(); i++) {
                swatchList.get(i).pseudoClassStateChanged(CURSOR, visible && i == index);
            }
            cursor = index;
        }

        /** Swatches per row: those laid out on the first row's line. */
        private int columns() {
            if (swatchList.isEmpty()) {
                return 1;
            }
            double firstY = swatchList.get(0).getLayoutY();
            int count = 0;
            for (ColorSwatch swatch : swatchList) {
                if (swatch.getLayoutY() != firstY) {
                    break;
                }
                count++;
            }
            return Math.max(1, count);
        }
    }
}
