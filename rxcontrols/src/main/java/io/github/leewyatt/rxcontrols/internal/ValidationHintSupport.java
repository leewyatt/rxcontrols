package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXPlacement;
import io.github.leewyatt.rxcontrols.internal.popup.MorphCard;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback.HintCardTrigger;
import javafx.animation.Animation;
import javafx.animation.PauseTransition;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;
import javafx.event.EventHandler;
import javafx.geometry.Bounds;
import javafx.geometry.Dimension2D;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.util.Duration;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * A single hint card follows the focus or the pointer across a form.
 * It glides between fields with messages and goes away when the selected
 * field has nothing to say or is scrolled out of sight. The card lies
 * in a hint layer of the nearest {@code RXOverlayPane} above the field, in the
 * field's own window; without one no card is shown.
 *
 * <p>By default the card goes below the field, its leading edge on the
 * field's, and above it when there is no room below in the part of the window
 * the field is seen in, such as the viewport of a scroll pane. Another
 * {@link RXPlacement} puts it above the field or beside it. Beside the field
 * it may leave that part of the window, and goes to the other side when there
 * is no room in the layer, or below the field when there is room on neither
 * side. The card keeps clear of the field's icon.</p>
 *
 * <p>Following the focus, it also tells the form when the focus has left one
 * of its fields for another node of the same window.</p>
 */
public final class ValidationHintSupport {

    /**
     * What the card says, given by the form.
     */
    public interface Source {

        /**
         * Returns the field of the form that holds a node.
         *
         * @param node a node, usually the focus owner
         * @return the field, or {@code null} if no field holds the node
         */
        Node fieldAt(Node node);

        /**
         * Returns the lines the card shows for a field.
         *
         * @param field a field of the form
         * @return the lines, empty when the card has nothing to say
         */
        List<ValidationMessages.Line> linesOf(Node field);

        /**
         * Returns where the icon of a field lies in a layer; the card keeps
         * clear of it.
         *
         * @param field a field of the form
         * @param layer the layer the card lies in
         * @return the icon's bounds in the layer, or {@code null} when the
         *         field has no icon there
         */
        Rectangle2D iconBoundsOf(Node field, ValidationHintLayer layer);

        /**
         * Called when a field has something to say but no overlay pane to
         * show it in.
         */
        void hostMissing();

        /**
         * Called when the focus owner of a window has moved from inside a
         * field to a node outside it.
         *
         * @param field the field the focus left
         */
        void focusLeft(Node field);

        /**
         * Called when the card starts showing another field, or stops showing
         * any.
         *
         * @param field the field the card shows now, or {@code null}
         */
        void shownChanged(Node field);
    }

    // ==================== Constants ====================

    // Space between the field and the tip of the arrow.
    private static final double GAP = 2.0;
    // Space kept between the card and the edges of the window it is placed in.
    private static final double MARGIN = 4.0;
    // How far the arrow stays away from the card's corners.
    private static final double ARROW_INSET = 14.0;
    // How far in from the edge of the field the card lines up with the arrow
    // points.
    private static final double ARROW_OFFSET = 18.0;

    // ==================== Internal State ====================

    private final Source source;
    private final MorphCard card = new MorphCard();
    private final Map<Node, Scene> fieldScenes = new IdentityHashMap<>();
    private final Map<Scene, Integer> sceneUsers = new IdentityHashMap<>();
    private final Map<Node, ValidationMessages> contents = new IdentityHashMap<>();
    // Change listeners, not invalidation listeners: the scene transform of a
    // node is computed lazily and reports nothing more until it is read again.
    private final ChangeListener<Object> fieldMoved = (observable, before, now) -> follow();
    private final ChangeListener<Node> focusMoved = this::focusMoved;
    private final ChangeListener<Scene> fieldSceneChanged = this::fieldSceneChanged;
    private final EventHandler<MouseEvent> pointer = this::handlePointer;
    private final EventHandler<KeyEvent> keyPressed = event -> pointAt(null);
    private HintCardTrigger trigger = HintCardTrigger.FOCUS;
    private Duration showDelay = Duration.ZERO;
    private PauseTransition hoverPause;
    private Node hovered;
    private RXPlacement placement = RXPlacement.BOTTOM_START;
    private Node tracked;
    private ValidationHintLayer trackedLayer;
    private Node shown;
    private Dimension2D shownSize;
    private boolean disposed;

    // ==================== Constructors ====================

    /**
     * Creates the hint card of a form.
     *
     * @param source what the card says
     * @throws NullPointerException if {@code source} is {@code null}
     */
    public ValidationHintSupport(Source source) {
        this.source = Objects.requireNonNull(source, "source");
        card.setOnContentResized(this::update);
        // The card never takes the mouse, so a field it lies over stays usable;
        // the icons in the same layer do take it.
        card.setMouseTransparent(true);
    }

    // ==================== Configuration ====================

    /**
     * Sets where the card goes next to a field when there is room there.
     *
     * @param value the placement
     */
    public void setPlacement(RXPlacement value) {
        placement = value;
        update();
    }

    /**
     * Changes how the card chooses a field. Focus tracking also reveals checks
     * on blur, so it stays active even when only the pointer drives the card.
     *
     * @param value the trigger
     * @param delay the hover delay
     */
    public void configureTrigger(HintCardTrigger value, Duration delay) {
        if (disposed) {
            return;
        }
        boolean delayChanged = !showDelay.equals(delay);
        showDelay = delay;
        if (trigger != value) {
            for (Node field : fieldScenes.keySet()) {
                unwatchPointer(field);
            }
            trigger = value;
            for (Node field : fieldScenes.keySet()) {
                watchPointer(field);
            }
        } else if (delayChanged && waitingForHover()) {
            resetHover(hovered);
        }
        update();
    }

    // ==================== Fields ====================

    /**
     * Starts following the focus in the window of a field.
     *
     * @param field a field of the form
     */
    public void watch(Node field) {
        if (disposed || fieldScenes.containsKey(field)) {
            return;
        }
        fieldScenes.put(field, null);
        field.sceneProperty().addListener(fieldSceneChanged);
        moveField(field, field.getScene());
        watchPointer(field);
    }

    /**
     * Updates the card after what a field says has changed.
     *
     * @param field the field
     */
    public void fieldChanged(Node field) {
        if (field == shown || field == tracked || field == hovered || field == focusedField()) {
            update();
        }
    }

    // ==================== Hover ====================

    private void watchPointer(Node field) {
        if (trigger == HintCardTrigger.FOCUS) {
            return;
        }
        field.addEventFilter(MouseEvent.MOUSE_ENTERED, pointer);
        field.addEventFilter(MouseEvent.MOUSE_EXITED, pointer);
        if (trigger == HintCardTrigger.FOCUS_OR_HOVER) {
            // After a keystroke the pointer can move again without leaving the field.
            field.addEventFilter(MouseEvent.MOUSE_MOVED, pointer);
            field.addEventFilter(KeyEvent.KEY_PRESSED, keyPressed);
        }
        if (field.isHover() && field.getScene() != null) {
            // When enabling hover, the pointer can already be over both a group
            // and a field inside it. Keep the inner field in either watch order.
            for (Node node = hovered; node != null; node = node.getParent()) {
                if (node == field) {
                    return;
                }
            }
            pointAt(field);
        }
    }

    private void unwatchPointer(Node field) {
        if (trigger != HintCardTrigger.FOCUS) {
            field.removeEventFilter(MouseEvent.MOUSE_ENTERED, pointer);
            field.removeEventFilter(MouseEvent.MOUSE_EXITED, pointer);
        }
        if (trigger == HintCardTrigger.FOCUS_OR_HOVER) {
            field.removeEventFilter(MouseEvent.MOUSE_MOVED, pointer);
            field.removeEventFilter(KeyEvent.KEY_PRESSED, keyPressed);
        }
        if (hovered == field) {
            resetHover(null);
        }
    }

    private void handlePointer(MouseEvent event) {
        if (event.getEventType() == MouseEvent.MOUSE_EXITED) {
            if (event.getTarget() == hovered) {
                // JavaFX sends outer exits first. A group still under the pointer
                // gets no new enter event when the pointer leaves its children.
                Node group = source.fieldAt(hovered.getParent());
                while (group != null && !group.isHover()) {
                    group = source.fieldAt(group.getParent());
                }
                pointAt(group);
            }
        } else if (hovered == null || event.getEventType() == MouseEvent.MOUSE_ENTERED) {
            pointAt(source.fieldAt((Node) event.getTarget()));
        }
    }

    private void pointAt(Node field) {
        if (field == hovered) {
            return;
        }
        resetHover(field);
        update();
    }

    private void resetHover(Node field) {
        hovered = field;
        if (hoverPause != null) {
            hoverPause.stop();
        }
        if (field != null && showDelay.greaterThan(Duration.ZERO)) {
            if (hoverPause == null) {
                hoverPause = new PauseTransition();
                hoverPause.setOnFinished(event -> update());
            }
            hoverPause.setDuration(showDelay);
            hoverPause.playFromStart();
        }
    }

    private boolean waitingForHover() {
        return hoverPause != null && hoverPause.getStatus() == Animation.Status.RUNNING;
    }

    // ==================== Showing ====================

    /**
     * Brings the card up to date with the current field and its messages.
     */
    public void update() {
        if (disposed) {
            return;
        }
        Node field = waitingForHover() ? null : hovered;
        List<ValidationMessages.Line> lines = field == null ? List.of() : source.linesOf(field);
        if (lines.isEmpty() && trigger != HintCardTrigger.HOVER) {
            field = focusedField();
            lines = field == null ? List.of() : source.linesOf(field);
        }
        if (lines.isEmpty()) {
            track(null, null);
            hide();
            return;
        }
        RXOverlayPane host = ValidationFeedbackAccess.hostOf(field);
        if (host == null) {
            track(null, null);
            hide();
            // A field that is being taken out of the page, with the focus still
            // on it, has lost its pane, not missed it.
            if (connected(field)) {
                source.hostMissing();
            }
            return;
        }
        ValidationHintLayer layer = ValidationFeedbackAccess.layerFor(host, field);
        track(field, layer);
        if (!isInSight(field, layer)) {
            hide();
            return;
        }
        if (card.getParent() != layer) {
            takeOut();
            layer.getChildren().add(card);
        }
        ValidationMessages content = contents.computeIfAbsent(field, key -> new ValidationMessages());
        content.show(lines);
        card.setContentOrientation(field.getEffectiveNodeOrientation());
        Dimension2D size = card.measure(content);
        Placement placement = placement(field, layer, size);
        card.show(content, placement.bounds(), placement.tip(), true);
        shownSize = size;
        setShown(field);
    }

    private void follow() {
        if (tracked == null) {
            return;
        }
        if (shown == tracked && card.getParent() == trackedLayer && isInSight(tracked, trackedLayer)) {
            card.setContentOrientation(tracked.getEffectiveNodeOrientation());
            Placement placement = placement(tracked, trackedLayer, shownSize);
            card.steer(placement.bounds(), placement.tip(), null);
        } else {
            update();
        }
    }

    private void hide() {
        if (shown == null) {
            return;
        }
        shownSize = null;
        setShown(null);
        card.hide(true, () -> {
            if (card.getParent() instanceof ValidationHintLayer layer) {
                layer.getChildren().remove(card);
            }
        });
    }

    // Takes the card out of its layer at once, as when it moves to another one.
    private void takeOut() {
        shownSize = null;
        setShown(null);
        card.hide(false, null);
        if (card.getParent() instanceof ValidationHintLayer layer) {
            layer.getChildren().remove(card);
        }
    }

    private void setShown(Node field) {
        if (shown != field) {
            shown = field;
            source.shownChanged(field);
        }
    }

    private void track(Node field, ValidationHintLayer layer) {
        if (tracked != field) {
            if (tracked != null) {
                tracked.localToSceneTransformProperty().removeListener(fieldMoved);
                tracked.layoutBoundsProperty().removeListener(fieldMoved);
            }
            tracked = field;
            if (tracked != null) {
                tracked.localToSceneTransformProperty().addListener(fieldMoved);
                tracked.layoutBoundsProperty().addListener(fieldMoved);
            }
        }
        if (trackedLayer != layer) {
            if (trackedLayer != null) {
                trackedLayer.widthProperty().removeListener(fieldMoved);
                trackedLayer.heightProperty().removeListener(fieldMoved);
            }
            trackedLayer = layer;
            if (trackedLayer != null) {
                trackedLayer.widthProperty().addListener(fieldMoved);
                trackedLayer.heightProperty().addListener(fieldMoved);
            }
        }
    }

    // While a node is taken out of its parent it keeps its scene for a moment,
    // but its parents no longer lead to the scene's root. The root of a
    // sub-scene does not lead there either.
    static boolean connected(Node node) {
        Node top = node;
        while (top.getParent() != null) {
            top = top.getParent();
        }
        Scene scene = top.getScene();
        return scene != null && scene.getRoot() == top;
    }

    private void focusMoved(ObservableValue<? extends Node> observable, Node before, Node now) {
        if (trigger == HintCardTrigger.FOCUS_OR_HOVER) {
            resetHover(null);
        }
        Node left = before == null ? null : source.fieldAt(before);
        if (left != null && left != (now == null ? null : source.fieldAt(now))) {
            source.focusLeft(left);
        }
        update();
    }

    // The field that holds the focus owner. With fields in several windows, the
    // focused window comes first.
    private Node focusedField() {
        Node fallback = null;
        for (Scene scene : sceneUsers.keySet()) {
            Node owner = scene.getFocusOwner();
            Node field = owner == null ? null : source.fieldAt(owner);
            if (field != null) {
                if (scene.getWindow() != null && scene.getWindow().isFocused()) {
                    return field;
                }
                if (fallback == null) {
                    fallback = field;
                }
            }
        }
        return fallback;
    }

    private void fieldSceneChanged(ObservableValue<? extends Scene> observable, Scene before, Scene now) {
        for (Map.Entry<Node, Scene> entry : fieldScenes.entrySet()) {
            if (entry.getKey().sceneProperty() == observable) {
                moveField(entry.getKey(), now);
                break;
            }
        }
        update();
    }

    private void moveField(Node field, Scene now) {
        Scene before = fieldScenes.get(field);
        if (before == now) {
            return;
        }
        if (field == hovered) {
            resetHover(null);
        }
        fieldScenes.put(field, now);
        if (before != null) {
            int users = sceneUsers.get(before) - 1;
            if (users == 0) {
                sceneUsers.remove(before);
                before.focusOwnerProperty().removeListener(focusMoved);
            } else {
                sceneUsers.put(before, users);
            }
        }
        if (now != null) {
            Integer users = sceneUsers.get(now);
            if (users == null) {
                sceneUsers.put(now, 1);
                now.focusOwnerProperty().addListener(focusMoved);
            } else {
                sceneUsers.put(now, users + 1);
            }
        }
    }

    // ==================== Geometry ====================

    // A field is in sight when it is visible and no part of it is cut off.
    private static boolean isInSight(Node field, ValidationHintLayer layer) {
        Rectangle2D visible = new TargetTracker(layer).visibleBounds(field);
        if (visible == null) {
            return false;
        }
        Bounds whole = layer.sceneToLocal(field.localToScene(field.getLayoutBounds()));
        return visible.getWidth() >= whole.getWidth() - 1.0 && visible.getHeight() >= whole.getHeight() - 1.0;
    }

    // The part of the layer the field can be seen in: the layer cut down by the
    // clip of every node above the field, such as the viewport of a scroll pane.
    // The icons cut themselves to it too.
    static Rectangle2D windowOf(Node field, ValidationHintLayer layer) {
        double minX = 0.0;
        double minY = 0.0;
        double maxX = layer.getWidth();
        double maxY = layer.getHeight();
        Node host = layer.getParent();
        for (Node node = field.getParent(); node != null && node != host; node = node.getParent()) {
            Node clip = node.getClip();
            if (clip != null) {
                Bounds window = layer.sceneToLocal(node.localToScene(clip.getBoundsInParent()));
                minX = Math.max(minX, window.getMinX());
                minY = Math.max(minY, window.getMinY());
                maxX = Math.min(maxX, window.getMaxX());
                maxY = Math.min(maxY, window.getMaxY());
            }
        }
        return new Rectangle2D(minX, minY, Math.max(0.0, maxX - minX), Math.max(0.0, maxY - minY));
    }

    // The card keeps clear of the field and its icon, and lines up with the
    // field and points at it. Beside the field, with no room on either side,
    // it goes below.
    private Placement placement(Node field, ValidationHintLayer layer, Dimension2D size) {
        Bounds anchor = layer.sceneToLocal(field.localToScene(field.getLayoutBounds()));
        Rectangle2D clear = new Rectangle2D(anchor.getMinX(), anchor.getMinY(), anchor.getWidth(),
                anchor.getHeight());
        Rectangle2D icon = source.iconBoundsOf(field, layer);
        if (icon != null) {
            double minX = Math.min(clear.getMinX(), icon.getMinX());
            double minY = Math.min(clear.getMinY(), icon.getMinY());
            clear = new Rectangle2D(minX, minY, Math.max(clear.getMaxX(), icon.getMaxX()) - minX,
                    Math.max(clear.getMaxY(), icon.getMaxY()) - minY);
        }
        if (!placement.isVertical()) {
            Placement beside = beside(layer, anchor, clear, size);
            if (beside != null) {
                return beside;
            }
            return aboveOrBelow(field, layer, anchor, clear, size, RXPlacement.BOTTOM_START);
        }
        return aboveOrBelow(field, layer, anchor, clear, size, placement);
    }

    // The card goes to the other side when it would leave the window the field
    // is seen in, so the card of the last field in a scroll pane does not lie
    // over what is below the scroll pane.
    private Placement aboveOrBelow(Node field, ValidationHintLayer layer, Bounds anchor, Rectangle2D clear,
                                   Dimension2D size, RXPlacement wanted) {
        Rectangle2D window = windowOf(field, layer);
        double depth = card.arrowDepth(Side.TOP);
        double width = size.getWidth();
        double height = size.getHeight();
        double below = clear.getMaxY() + GAP + depth;
        double above = clear.getMinY() - GAP - depth - height;
        boolean fitsBelow = below + height <= window.getMaxY() - MARGIN;
        boolean fitsAbove = above >= window.getMinY() + MARGIN;
        boolean goesAbove;
        if (wanted.prefersAfter()) {
            goesAbove = !fitsBelow && (fitsAbove || below + height > layer.getHeight() - MARGIN);
        } else {
            goesAbove = fitsAbove || (!fitsBelow && above >= MARGIN);
        }
        // Start and end follow the field's orientation. The layer's x runs the
        // other way from the field's when only one of them is laid out from
        // right to left; the field's leading edge is then at the layer's
        // larger x.
        boolean mirrored = field.getEffectiveNodeOrientation() != layer.getEffectiveNodeOrientation();
        int sign = mirrored ? -wanted.alignSign() : wanted.alignSign();
        double x = clamp(lineUp(sign, anchor.getMinX(), anchor.getWidth(), width),
                MARGIN, layer.getWidth() - width - MARGIN);
        double tipX = clamp(aim(sign, anchor.getMinX(), anchor.getWidth()), x + ARROW_INSET,
                x + width - ARROW_INSET);
        double tipY = goesAbove ? clear.getMinY() - GAP : clear.getMaxY() + GAP;
        return placed(layer, x, goesAbove ? above : below, size, tipX, tipY);
    }

    // Left and right are the screen's, as in every placement of the library;
    // the layer's x runs from right to left on the screen when the layer is
    // laid out from right to left. Beside the field the card lies over what is
    // beside the form, outside a scroll pane too, so only the layer limits it.
    private Placement beside(ValidationHintLayer layer, Bounds anchor, Rectangle2D clear, Dimension2D size) {
        double depth = card.arrowDepth(Side.LEFT);
        double width = size.getWidth();
        double height = size.getHeight();
        double after = clear.getMaxX() + GAP + depth;
        double before = clear.getMinX() - GAP - depth - width;
        boolean fitsAfter = after + width <= layer.getWidth() - MARGIN;
        boolean fitsBefore = before >= MARGIN;
        boolean rightIsAfter = layer.getEffectiveNodeOrientation() == NodeOrientation.LEFT_TO_RIGHT;
        boolean prefersAfter = placement.prefersAfter() == rightIsAfter;
        boolean goesAfter;
        if (fitsAfter && (prefersAfter || !fitsBefore)) {
            goesAfter = true;
        } else if (fitsBefore) {
            goesAfter = false;
        } else {
            return null;
        }
        int sign = placement.alignSign();
        double y = clamp(lineUp(sign, anchor.getMinY(), anchor.getHeight(), height),
                MARGIN, layer.getHeight() - height - MARGIN);
        double tipX = goesAfter ? clear.getMaxX() + GAP : clear.getMinX() - GAP;
        double tipY = clamp(aim(sign, anchor.getMinY(), anchor.getHeight()), y + ARROW_INSET,
                y + height - ARROW_INSET);
        return placed(layer, goesAfter ? after : before, y, size, tipX, tipY);
    }

    // Where a card of the given extent starts when it lines up with the start
    // of the field (sign -1), its middle (0) or its end (+1).
    private static double lineUp(int sign, double start, double extent, double size) {
        if (sign < 0) {
            return start;
        }
        if (sign > 0) {
            return start + extent - size;
        }
        return start + (extent - size) / 2.0;
    }

    // Where the arrow points along the field: in from the edge the card lines
    // up with, or at the middle.
    private static double aim(int sign, double start, double extent) {
        double reach = Math.min(ARROW_OFFSET, extent / 2.0);
        if (sign < 0) {
            return start + reach;
        }
        if (sign > 0) {
            return start + extent - reach;
        }
        return start + extent / 2.0;
    }

    private static Placement placed(ValidationHintLayer layer, double x, double y, Dimension2D size,
                                    double tipX, double tipY) {
        Rectangle2D bounds = new Rectangle2D(layer.snapPositionX(x), layer.snapPositionY(y), size.getWidth(),
                size.getHeight());
        return new Placement(bounds, new Point2D(layer.snapPositionX(tipX), layer.snapPositionY(tipY)));
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(value, Math.max(min, max)));
    }

    private record Placement(Rectangle2D bounds, Point2D tip) {
    }

    // ==================== Disposal ====================

    /**
     * Stops following the focus and takes the card away at once.
     */
    public void dispose() {
        if (disposed) {
            return;
        }
        disposed = true;
        for (Node field : List.copyOf(fieldScenes.keySet())) {
            unwatchPointer(field);
            field.sceneProperty().removeListener(fieldSceneChanged);
            moveField(field, null);
        }
        fieldScenes.clear();
        track(null, null);
        card.setOnContentResized(null);
        takeOut();
        contents.clear();
    }
}
