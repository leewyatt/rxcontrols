package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.internal.popup.MorphCard;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;
import javafx.css.PseudoClass;
import javafx.geometry.Bounds;
import javafx.geometry.Dimension2D;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The hint card of one form: a single card that follows the keyboard focus.
 * It stands next to the focused field when the field has something to say,
 * glides to the next such field when the focus moves, and goes away when the
 * focused field has nothing to say or is scrolled out of sight. The card lies
 * in a hint layer of the nearest {@code RXOverlayPane} above the field, in the
 * field's own window; without one no card is shown.
 *
 * <p>The card goes below the field, its leading edge on the field's, and
 * above it when there is no room below in the part of the window the field is
 * seen in, such as the viewport of a scroll pane. It can prefer the top
 * instead.</p>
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
        List<Line> linesOf(Node field);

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
    }

    /**
     * What a line of the card is.
     */
    public enum Kind {

        /** An error. */
        ERROR,

        /** A warning. */
        WARNING,

        /** The text shown while a check waits for an answer. */
        PENDING
    }

    /**
     * One line of the card.
     *
     * @param text the text
     * @param kind what the line is
     */
    public record Line(String text, Kind kind) {

        /**
         * Creates a line.
         *
         * @param text the text
         * @param kind what the line is
         * @throws NullPointerException if an argument is {@code null}
         */
        public Line {
            Objects.requireNonNull(text, "text");
            Objects.requireNonNull(kind, "kind");
        }
    }

    // ==================== Constants ====================

    private static final PseudoClass ERROR = PseudoClass.getPseudoClass("error");
    private static final PseudoClass WARNING = PseudoClass.getPseudoClass("warning");
    private static final PseudoClass PENDING = PseudoClass.getPseudoClass("pending");

    // Space between the field and the tip of the arrow.
    private static final double GAP = 2.0;
    // Space kept between the card and the edges of the window it is placed in.
    private static final double MARGIN = 4.0;
    // How far the arrow stays away from the card's corners.
    private static final double ARROW_INSET = 14.0;
    // How far from the field's leading edge the arrow points.
    private static final double ARROW_OFFSET = 18.0;

    // ==================== Internal State ====================

    private final Source source;
    private final MorphCard card = new MorphCard();
    private final Map<Node, Scene> fieldScenes = new IdentityHashMap<>();
    private final Map<Scene, Integer> sceneUsers = new IdentityHashMap<>();
    private final Map<Node, Messages> contents = new IdentityHashMap<>();
    // Change listeners, not invalidation listeners: the scene transform of a
    // node is computed lazily and reports nothing more until it is read again.
    private final ChangeListener<Object> fieldMoved = (observable, before, now) -> follow();
    private final ChangeListener<Node> focusMoved = this::focusMoved;
    private final ChangeListener<Scene> fieldSceneChanged = this::fieldSceneChanged;
    private Side preferredSide = Side.BOTTOM;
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
    }

    // ==================== Configuration ====================

    /**
     * Sets the side of a field the card goes to when there is room on both.
     *
     * @param side {@link Side#TOP} or {@link Side#BOTTOM}
     */
    public void setPreferredSide(Side side) {
        preferredSide = side;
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
    }

    /**
     * Updates the card after what a field says has changed.
     *
     * @param field the field
     */
    public void fieldChanged(Node field) {
        if (field == shown || field == tracked || field == focusedField()) {
            update();
        }
    }

    // ==================== Showing ====================

    /**
     * Brings the card up to date with the focus and what the focused field
     * says.
     */
    public void update() {
        if (disposed) {
            return;
        }
        Node field = focusedField();
        List<Line> lines = field == null ? List.of() : source.linesOf(field);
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
        Messages content = contents.computeIfAbsent(field, key -> new Messages());
        content.show(lines);
        Dimension2D size = card.measure(content);
        Placement placement = placement(field, layer, size);
        card.show(content, placement.bounds(), placement.tip(), true);
        shown = field;
        shownSize = size;
    }

    private void follow() {
        if (tracked == null) {
            return;
        }
        if (shown == tracked && card.getParent() == trackedLayer && isInSight(tracked, trackedLayer)) {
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
        shown = null;
        shownSize = null;
        card.hide(true, () -> {
            if (card.getParent() instanceof ValidationHintLayer layer) {
                layer.getChildren().remove(card);
            }
        });
    }

    // Takes the card out of its layer at once, as when it moves to another one.
    private void takeOut() {
        shown = null;
        shownSize = null;
        card.hide(false, null);
        if (card.getParent() instanceof ValidationHintLayer layer) {
            layer.getChildren().remove(card);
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
    private static boolean connected(Node node) {
        Node top = node;
        while (top.getParent() != null) {
            top = top.getParent();
        }
        Scene scene = top.getScene();
        return scene != null && scene.getRoot() == top;
    }

    private void focusMoved(ObservableValue<? extends Node> observable, Node before, Node now) {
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
    private static Rectangle2D windowOf(Node field, ValidationHintLayer layer) {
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

    // On the preferred side, the card's leading edge on the field's. The card
    // goes to the other side when it would leave the window the field is seen
    // in, so the card of the last field in a scroll pane does not lie over what
    // is below the scroll pane.
    private Placement placement(Node field, ValidationHintLayer layer, Dimension2D size) {
        Bounds anchor = layer.sceneToLocal(field.localToScene(field.getLayoutBounds()));
        Rectangle2D window = windowOf(field, layer);
        double depth = card.arrowDepth(Side.TOP);
        double width = size.getWidth();
        double height = size.getHeight();
        double x = clamp(anchor.getMinX(), MARGIN, layer.getWidth() - width - MARGIN);
        double below = anchor.getMaxY() + GAP + depth;
        double above = anchor.getMinY() - GAP - depth - height;
        boolean fitsBelow = below + height <= window.getMaxY() - MARGIN;
        boolean fitsAbove = above >= window.getMinY() + MARGIN;
        boolean goesAbove;
        if (preferredSide == Side.TOP) {
            goesAbove = fitsAbove || (!fitsBelow && above >= MARGIN);
        } else {
            goesAbove = !fitsBelow && (fitsAbove || below + height > layer.getHeight() - MARGIN);
        }
        double y = goesAbove ? above : below;
        double tipX = clamp(anchor.getMinX() + Math.min(ARROW_OFFSET, anchor.getWidth() / 2.0),
                x + ARROW_INSET, x + width - ARROW_INSET);
        double tipY = goesAbove ? anchor.getMinY() - GAP : anchor.getMaxY() + GAP;
        Rectangle2D bounds = new Rectangle2D(layer.snapPositionX(x), layer.snapPositionY(y), width, height);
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
            field.sceneProperty().removeListener(fieldSceneChanged);
            moveField(field, null);
        }
        fieldScenes.clear();
        track(null, null);
        card.setOnContentResized(null);
        takeOut();
        contents.clear();
    }

    // ==================== Content ====================

    /**
     * What the card shows for one field: a line per message. The lines are
     * kept and reused as the messages change.
     */
    private static final class Messages extends VBox {

        private final List<MessageLine> rows = new ArrayList<>();

        private Messages() {
            getStyleClass().add("messages");
        }

        private void show(List<Line> lines) {
            while (rows.size() < lines.size()) {
                rows.add(new MessageLine());
            }
            for (int i = 0; i < lines.size(); i++) {
                rows.get(i).show(lines.get(i));
            }
            if (getChildren().size() != lines.size()) {
                getChildren().setAll(rows.subList(0, lines.size()));
            }
        }
    }

    /**
     * One line: an icon for its kind and the text.
     */
    private static final class MessageLine extends HBox {

        private final Label message = new Label();

        private MessageLine() {
            getStyleClass().add("message-line");
            Region icon = new Region();
            icon.getStyleClass().add("icon");
            RXSizing.lockToPrefSize(icon);
            message.getStyleClass().add("message");
            message.setWrapText(true);
            getChildren().addAll(icon, message);
        }

        private void show(Line line) {
            message.setText(line.text());
            pseudoClassStateChanged(ERROR, line.kind() == Kind.ERROR);
            pseudoClassStateChanged(WARNING, line.kind() == Kind.WARNING);
            pseudoClassStateChanged(PENDING, line.kind() == Kind.PENDING);
        }
    }
}
