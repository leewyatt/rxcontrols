package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import io.github.leewyatt.rxcontrols.utils.RXTreeShowingProperty;
import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.RotateTransition;
import javafx.beans.InvalidationListener;
import javafx.beans.binding.Bindings;
import javafx.css.PseudoClass;
import javafx.event.EventHandler;
import javafx.geometry.Bounds;
import javafx.geometry.HPos;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * The icons of one form: a small mark on a chosen point of every field that
 * reports an error or a warning, waits for an answer, or passes where that is
 * to be shown, with the field's messages in a tooltip. Each kind has a shape
 * of its own, so the kinds are told apart without their colors: a disc with
 * an exclamation mark for an error, a triangle with one for a warning, a
 * turning arc while the field waits, and a disc with a check mark when it
 * passes. Pressing an icon gives its field the focus. An icon lies in the same hint
 * layer of the nearest {@code RXOverlayPane} as the hint card would, below
 * the card, and is placed again after every layout pass of its window, so it
 * follows its field as the field moves, scrolls or is resized. It is hidden
 * while its point is out of sight, and what reaches past the part of the
 * window the field is seen in, such as the viewport of a scroll pane, is cut
 * off. A field without such a pane has no icon, and the form is told so.
 */
public final class ValidationIconSupport {

    /**
     * What an icon shows.
     */
    public enum Kind {

        /** An error. */
        ERROR,

        /** A warning. */
        WARNING,

        /** The field waits for the answer of an asynchronous rule. */
        PENDING,

        /** The field passes. */
        VALID
    }

    // ==================== Constants ====================

    private static final PseudoClass WARNING = PseudoClass.getPseudoClass("warning");
    private static final PseudoClass PENDING = PseudoClass.getPseudoClass("pending");
    private static final PseudoClass VALID = PseudoClass.getPseudoClass("valid");
    // The icon is there to be pointed at: its tooltip comes sooner than the
    // usual second, and stays while the pointer does.
    private static final Duration SHOW_DELAY = Duration.millis(300.0);
    // How far a point on the far edge of the visible part may lie and still
    // count as in sight.
    private static final double EDGE_TOLERANCE = 0.5;

    // ==================== Internal State ====================

    private final Map<Node, ValidationIcon> icons = new IdentityHashMap<>();
    private final Set<Scene> hookedScenes = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Runnable placeAll = this::placeAll;
    private final Runnable hostMissing;
    private Pos position = Pos.TOP_RIGHT;
    private double offsetX;
    private double offsetY;
    private Node quietField;
    private boolean disposed;

    // ==================== Constructors ====================

    /**
     * Creates the icons of a form.
     *
     * @param hostMissing called when a field in a page has no overlay pane
     *                    above it to show its icon in
     * @throws NullPointerException if {@code hostMissing} is {@code null}
     */
    public ValidationIconSupport(Runnable hostMissing) {
        this.hostMissing = Objects.requireNonNull(hostMissing, "hostMissing");
    }

    // ==================== Configuration ====================

    /**
     * Sets the point of a field an icon is centered on; left and right swap
     * in a right-to-left field.
     *
     * @param value the point
     * @throws NullPointerException if {@code value} is {@code null}
     */
    public void setPosition(Pos value) {
        position = Objects.requireNonNull(value, "value");
        placeAll();
    }

    /**
     * Sets how far an icon is moved from its point: a positive {@code x}
     * toward the field's trailing edge, a positive {@code y} down.
     *
     * @param x the horizontal offset
     * @param y the vertical offset
     */
    public void setOffset(double x, double y) {
        offsetX = x;
        offsetY = y;
        placeAll();
    }

    /**
     * Sets the field whose messages the hint card shows. Its icon has no
     * tooltip while the card says the same.
     *
     * @param field the field, or {@code null}
     */
    public void setQuietField(Node field) {
        if (quietField == field) {
            return;
        }
        Node before = quietField;
        quietField = field;
        updateTooltip(icons.get(before));
        updateTooltip(icons.get(field));
    }

    // ==================== Icons ====================

    /**
     * Shows, changes or takes away the icon of a field.
     *
     * @param field the field
     * @param kind  the icon to show, or {@code null} for no icon
     * @param lines the lines of the tooltip; none for no tooltip
     */
    public void update(Node field, Kind kind, List<ValidationMessages.Line> lines) {
        if (disposed) {
            return;
        }
        ValidationIcon icon = icons.get(field);
        if (kind == null) {
            if (icon != null) {
                icons.remove(field);
                icon.release();
                rehook();
            }
            return;
        }
        if (icon == null) {
            icon = new ValidationIcon(field);
            icons.put(field, icon);
            rehook();
        }
        icon.setKind(kind);
        icon.messages.show(lines);
        updateTooltip(icon);
        place(icon);
    }

    /**
     * Returns where the icon of a field lies in a layer, worked out from where
     * the field is now, so it holds before the icon is placed again.
     *
     * @param field the field
     * @param layer the layer
     * @return the icon's bounds in the layer, or {@code null} when the field
     *         has no icon there
     */
    public Rectangle2D boundsOf(Node field, ValidationHintLayer layer) {
        ValidationIcon icon = icons.get(field);
        if (icon == null || icon.getParent() != layer) {
            return null;
        }
        return boundsAt(icon, layer, pointOf(field, layer));
    }

    private void updateTooltip(ValidationIcon icon) {
        if (icon != null) {
            icon.setTooltipInstalled(icon.hasLines() && icon.field != quietField);
        }
    }

    // Every scene with an icon places its icons again after each layout pass.
    private void rehook() {
        Set<Scene> wanted = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Node field : icons.keySet()) {
            if (field.getScene() != null) {
                wanted.add(field.getScene());
            }
        }
        for (Scene scene : List.copyOf(hookedScenes)) {
            if (!wanted.contains(scene)) {
                scene.removePostLayoutPulseListener(placeAll);
                hookedScenes.remove(scene);
            }
        }
        for (Scene scene : wanted) {
            if (hookedScenes.add(scene)) {
                scene.addPostLayoutPulseListener(placeAll);
            }
        }
    }

    private void placeAll() {
        for (ValidationIcon icon : new ArrayList<>(icons.values())) {
            place(icon);
        }
    }

    private void place(ValidationIcon icon) {
        Node field = icon.field;
        RXOverlayPane host = field.getScene() == null ? null : ValidationFeedbackAccess.hostOf(field);
        if (host == null) {
            icon.detach();
            // A field that is being taken out of the page has lost its pane,
            // not missed it.
            if (field.getScene() != null && ValidationHintSupport.connected(field)) {
                hostMissing.run();
            }
            return;
        }
        ValidationHintLayer layer = ValidationFeedbackAccess.layerFor(host, field);
        if (icon.getParent() != layer) {
            icon.detach();
            // Below the hint card, which is added after it.
            layer.getChildren().add(0, icon);
            icon.applyCss();
        }
        Rectangle2D visible = new TargetTracker(layer).visibleBounds(field);
        Point2D point = pointOf(field, layer);
        if (visible == null || point.getX() < visible.getMinX() - EDGE_TOLERANCE
                || point.getX() > visible.getMaxX() + EDGE_TOLERANCE
                || point.getY() < visible.getMinY() - EDGE_TOLERANCE
                || point.getY() > visible.getMaxY() + EDGE_TOLERANCE) {
            icon.setVisible(false);
            return;
        }
        Rectangle2D bounds = boundsAt(icon, layer, point);
        icon.resizeRelocate(bounds.getMinX(), bounds.getMinY(), bounds.getWidth(), bounds.getHeight());
        Rectangle2D window = ValidationHintSupport.windowOf(field, layer);
        icon.cutTo(window.getMinX() - bounds.getMinX(), window.getMinY() - bounds.getMinY(), window.getWidth(),
                window.getHeight());
        icon.setVisible(true);
    }

    // The point of the field the icon is centered on, before the offset.
    private Point2D pointOf(Node field, ValidationHintLayer layer) {
        Bounds whole = layer.sceneToLocal(field.localToScene(field.getLayoutBounds()));
        HPos hpos = position.getHpos();
        if (mirrored(field, layer) && hpos != HPos.CENTER) {
            hpos = hpos == HPos.LEFT ? HPos.RIGHT : HPos.LEFT;
        }
        double x = switch (hpos) {
            case LEFT -> whole.getMinX();
            case CENTER -> whole.getCenterX();
            case RIGHT -> whole.getMaxX();
        };
        double y = switch (position.getVpos()) {
            case TOP -> whole.getMinY();
            case CENTER -> whole.getCenterY();
            case BASELINE -> whole.getMinY() + field.getBaselineOffset();
            case BOTTOM -> whole.getMaxY();
        };
        return new Point2D(x, y);
    }

    private Rectangle2D boundsAt(ValidationIcon icon, ValidationHintLayer layer, Point2D point) {
        double width = icon.prefWidth(-1);
        double height = icon.prefHeight(-1);
        double left = layer.snapPositionX(point.getX() - width / 2.0
                + (mirrored(icon.field, layer) ? -offsetX : offsetX));
        double top = layer.snapPositionY(point.getY() - height / 2.0 + offsetY);
        return new Rectangle2D(left, top, width, height);
    }

    // Left and right follow the field's orientation. The layer of a page laid
    // out from right to left is mirrored already; they swap only when the
    // field and the layer run in opposite directions.
    private static boolean mirrored(Node field, ValidationHintLayer layer) {
        return field.getEffectiveNodeOrientation() != layer.getEffectiveNodeOrientation();
    }

    // ==================== Disposal ====================

    /**
     * Takes every icon away at once.
     */
    public void dispose() {
        if (disposed) {
            return;
        }
        disposed = true;
        for (ValidationIcon icon : icons.values()) {
            icon.release();
        }
        icons.clear();
        for (Scene scene : hookedScenes) {
            scene.removePostLayoutPulseListener(placeAll);
        }
        hookedScenes.clear();
    }

    /**
     * The icon of one field: a disc or a triangle with a mark in it, or a
     * turning arc, and the tooltip with the field's messages.
     */
    private final class ValidationIcon extends StackPane {

        private final Node field;
        private final Region mark = new Region();
        // Made the first time the field waits for an answer. It turns only
        // while it is seen: not while the field has its answer, nor while the
        // icon is out of sight or its window is hidden.
        private Region arc;
        private RXTreeShowingProperty arcShowing;
        private RotateTransition spin;
        private final InvalidationListener arcShowingChanged = observable -> updateSpin();
        private final Tooltip tooltip = new Tooltip();
        private final ValidationMessages messages = new ValidationMessages();
        private final Rectangle cut = new Rectangle();
        private final InvalidationListener sceneChanged = observable -> {
            rehook();
            place(this);
        };
        private final EventHandler<MouseEvent> pressed = this::onPressed;
        private boolean tooltipInstalled;

        private ValidationIcon(Node field) {
            this.field = field;
            getStyleClass().add("validation-icon");
            setManaged(false);
            // The whole disc points to the tooltip, not only the painted mark.
            setPickOnBounds(true);
            mark.getStyleClass().add("mark");
            mark.setMouseTransparent(true);
            RXSizing.lockToPrefSize(mark);
            getChildren().add(mark);
            RXSizing.lockToPrefSize(this);
            setClip(cut);
            // The messages take the tooltip's font, as its own text does. From the
            // style sheet they would get Modena's smaller tooltip size twice: it
            // applies to the tooltip and again to the label inside it.
            messages.styleProperty().bind(Bindings.createStringBinding(
                    () -> "-fx-font-size: " + tooltip.getFont().getSize() + "px;", tooltip.fontProperty()));
            tooltip.setGraphic(messages);
            tooltip.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            tooltip.setShowDelay(SHOW_DELAY);
            tooltip.setShowDuration(Duration.INDEFINITE);
            addEventHandler(MouseEvent.MOUSE_PRESSED, pressed);
            field.sceneProperty().addListener(sceneChanged);
        }

        private void onPressed(MouseEvent event) {
            if (event.getButton() == MouseButton.PRIMARY) {
                field.requestFocus();
                event.consume();
            }
        }

        private boolean hasLines() {
            return !messages.getChildren().isEmpty();
        }

        private void setKind(Kind kind) {
            pseudoClassStateChanged(WARNING, kind == Kind.WARNING);
            pseudoClassStateChanged(PENDING, kind == Kind.PENDING);
            pseudoClassStateChanged(VALID, kind == Kind.VALID);
            boolean waiting = kind == Kind.PENDING;
            if (waiting && arc == null) {
                arc = new Region();
                arc.getStyleClass().add("arc");
                arc.setMouseTransparent(true);
                RXSizing.lockToPrefSize(arc);
                getChildren().add(arc);
                arcShowing = new RXTreeShowingProperty(arc);
                arcShowing.addListener(arcShowingChanged);
            }
            mark.setVisible(!waiting);
            if (arc != null) {
                arc.setVisible(waiting);
            }
            updateSpin();
        }

        private void updateSpin() {
            if (arcShowing != null && arcShowing.get()) {
                if (spin == null) {
                    spin = new RotateTransition(Duration.seconds(1.0), arc);
                    spin.setFromAngle(0.0);
                    spin.setToAngle(360.0);
                    spin.setCycleCount(Animation.INDEFINITE);
                    spin.setInterpolator(Interpolator.LINEAR);
                }
                if (spin.getStatus() != Animation.Status.RUNNING) {
                    spin.playFromStart();
                }
            } else if (spin != null && spin.getStatus() != Animation.Status.STOPPED) {
                spin.stop();
                arc.setRotate(0.0);
            }
        }

        private void setTooltipInstalled(boolean value) {
            if (value != tooltipInstalled) {
                tooltipInstalled = value;
                if (value) {
                    Tooltip.install(this, tooltip);
                } else {
                    Tooltip.uninstall(this, tooltip);
                }
            }
        }

        private void cutTo(double x, double y, double width, double height) {
            cut.setX(x);
            cut.setY(y);
            cut.setWidth(width);
            cut.setHeight(height);
        }

        private void detach() {
            if (getParent() instanceof ValidationHintLayer layer) {
                layer.getChildren().remove(this);
            }
        }

        private void release() {
            if (arcShowing != null) {
                arcShowing.removeListener(arcShowingChanged);
                arcShowing.dispose();
            }
            if (spin != null) {
                spin.stop();
            }
            field.sceneProperty().removeListener(sceneChanged);
            setTooltipInstalled(false);
            detach();
        }
    }
}
