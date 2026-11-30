package io.github.leewyatt.rxcontrols.internal.popup;

import io.github.leewyatt.rxcontrols.internal.RXResources;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.css.Styleable;
import javafx.geometry.Dimension2D;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

import java.util.Objects;

/**
 * A popup card that lives in the scene and changes its content, position and
 * size in place: moving to another place and another content makes the card
 * slide and resize there while the old content fades out and the new one fades
 * and slides in, and the arrow follows. It draws the same card and arrow as the
 * popup windows ({@code .rx-popup}, {@code .rx-popup > .arrow}).
 *
 * <p>The card knows nothing about what it is anchored to. The caller computes
 * the card's bounds and the point the arrow points at, both in the coordinates
 * of the card's parent, and passes them in; {@link #measure(Node)} and
 * {@link #arrowDepth(Side)} give it what it needs for that computation. The
 * card measures content only while it is in a scene, so the caller adds it to
 * its parent first.</p>
 *
 * <p>The card is unmanaged and changes its own position and size on every frame
 * of a change. Its parent should be a layout root, such as an unmanaged layer:
 * a managed parent would be asked for a new layout on every frame, and with it
 * every container above it.</p>
 *
 * <p>Inside, a viewport with rounded corners clips at most two contents, each in
 * a wrapper of its own ({@code .viewport > .content}). The animations move and
 * fade only the card and the wrappers, never the content nodes. A content node
 * is taken out of its wrapper when it is no longer shown, unless the
 * application has moved it elsewhere in the meantime, which the card leaves
 * alone.</p>
 */
public final class MorphCard extends Region {

    // ==================== Constants ====================

    private static final Duration MORPH_DURATION = Duration.millis(260.0);
    private static final Duration RESIZE_DURATION = Duration.millis(160.0);
    private static final Duration OPEN_DURATION = Duration.millis(150.0);
    private static final Duration CLOSE_DURATION = Duration.millis(120.0);
    private static final Interpolator GEOMETRY_CURVE = Interpolator.SPLINE(0.22, 1.0, 0.36, 1.0);
    // Within a morph, as fractions of its duration: the old content is gone by
    // the first, the new one starts to come in at the second.
    private static final double FADE_OUT_END = 1.0 / 3.0;
    private static final double FADE_IN_START = 1.0 / 6.0;
    private static final double SLIDE_DISTANCE = 40.0;
    // A move shorter than this is a cross-fade without a slide.
    private static final double MIN_SLIDE_MOVE = 1.0;
    private static final double OPEN_SHIFT = 6.0;

    // ==================== Internal State ====================

    private final Slot slotA = new Slot();
    private final Slot slotB = new Slot();
    private final Viewport viewport = new Viewport(slotA, slotB);
    private final Rectangle clip = new Rectangle();
    // Created on first use: a card without an arrow never gets the node.
    private Region arrow;
    private Side arrowEdge;

    // The slot of the content shown last, and the one fading out of a morph.
    private Slot current;
    private Slot outgoing;
    private Node shownContent;
    private boolean hiding;
    private Runnable hideAction;

    // The geometry of the current frame, in the parent's coordinates.
    private double frameX;
    private double frameY;
    private double frameWidth;
    private double frameHeight;
    private double tipX;
    private double tipY;

    // The running change; every run drives a progress of its own and writes
    // only while it is this one, because a stopped timeline can still get one
    // more pulse in the frame it was stopped in.
    private Timeline timeline;
    private Run run;

    private Styleable styleOwner;
    private Runnable onContentResized;

    // ==================== Constructors ====================

    /**
     * Creates an empty card.
     */
    public MorphCard() {
        // Also a token root: the card resolves its colors wherever it is.
        getStyleClass().add("rx-popup");
        setManaged(false);
        // The empty parts (the shadow) let the mouse through.
        setPickOnBounds(false);
        // Geometry is physical; the content takes its own orientation.
        setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        clip.setManaged(false);
        viewport.setClip(clip);
        viewport.getStyleClass().add("viewport");
        getChildren().add(viewport);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getUserAgentStylesheet() {
        return RXResources.USER_AGENT_STYLESHEET;
    }

    /**
     * {@inheritDoc}
     *
     * @return the style owner set with {@link #setStyleOwner(Styleable)}, or
     *         else the parent
     */
    @Override
    public Styleable getStyleableParent() {
        return styleOwner != null ? styleOwner : super.getStyleableParent();
    }

    // ==================== Configuration ====================

    /**
     * Sets what the card takes its styles from, as if it were its parent:
     * selectors such as {@code .owner > .rx-popup} match it, and it inherits
     * fonts and looked-up colors from there. Style sheets are still taken from
     * the parent in the scene graph.
     *
     * @param owner the styleable parent, or {@code null} for the parent node
     */
    public void setStyleOwner(Styleable owner) {
        styleOwner = owner;
    }

    /**
     * Sets the orientation of the content wrappers; the content follows it.
     * The card itself stays left-to-right.
     *
     * @param value the orientation of the content
     */
    public void setContentOrientation(NodeOrientation value) {
        slotA.setNodeOrientation(value);
        slotB.setNodeOrientation(value);
    }

    /**
     * Sets what runs when the preferred size of the shown content changes while
     * the card shows it. It runs after the layout pass that noticed the change,
     * so the caller can measure again and show the same content at its new size.
     *
     * @param action the action, or {@code null}
     */
    public void setOnContentResized(Runnable action) {
        onContentResized = action;
    }

    // ==================== Measuring ====================

    /**
     * Puts the content into a wrapper of the card, without showing it yet, and
     * returns the size the card needs to show it: the content's preferred
     * width, bounded by its minimum and maximum, and its preferred height at
     * that width, plus the card's and the wrapper's padding. The card must be
     * in a scene. When both wrappers are in use, the content that is less
     * visible is taken out at once to make room.
     *
     * @param content the content to show next
     * @return the size of the card around the content
     */
    public Dimension2D measure(Node content) {
        Objects.requireNonNull(content, "content");
        Slot slot = prepare(content);
        applyCss();
        double width = bounded(slot.minWidth(-1), slot.prefWidth(-1), slot.maxWidth(-1));
        double height = bounded(slot.minHeight(width), slot.prefHeight(width), slot.maxHeight(width));
        slot.measuredWidth = width;
        slot.measuredHeight = height;
        slot.reportedWidth = width;
        slot.reportedHeight = height;
        slot.measured = true;
        return new Dimension2D(snapSizeX(width + horizontalChrome()), snapSizeY(height + verticalChrome()));
    }

    /**
     * Returns how far the arrow stands out of the card on the given edge. The
     * first call creates the arrow and applies its styles, so the card must be
     * in a scene.
     *
     * @param edge the card edge that will carry the arrow
     * @return the arrow's depth beyond the card's bounds
     */
    public double arrowDepth(Side edge) {
        Objects.requireNonNull(edge, "edge");
        showArrow(true);
        applyCss();
        return PopupArrow.depth(this, arrow, edge);
    }

    // ==================== Showing ====================

    /**
     * Shows the content at the given bounds. When the card shows nothing, it
     * appears there, fading in; when it shows another content or is fading
     * out, it morphs from where it is now. A content the card shows already
     * keeps its place and the card only resizes and moves.
     *
     * @param content  the content to show
     * @param bounds   the card's layout bounds, without arrow and shadow
     * @param arrowTip where the arrow points, or {@code null} for no arrow; the
     *                 arrow is on the edge the point lies beyond
     * @param animated whether to animate; otherwise the change is immediate
     */
    public void show(Node content, Rectangle2D bounds, Point2D arrowTip, boolean animated) {
        Objects.requireNonNull(content, "content");
        Objects.requireNonNull(bounds, "bounds");
        boolean wasHiding = hiding;
        boolean wasEmpty = shownContent == null && !wasHiding;
        boolean sameContent = content == shownContent;
        hiding = false;
        hideAction = null;
        Slot previous = current;
        Slot slot = prepare(content);
        if (!slot.measured) {
            measure(content);
        }
        boolean fresh = slot.fresh;
        if (!sameContent) {
            Slot leaving = null;
            if (previous != null && previous != slot && previous.isOccupied()) {
                leaving = previous;
            } else if (outgoing != null && outgoing != slot && outgoing.isOccupied()) {
                leaving = outgoing;
            }
            outgoing = leaving;
        } else if (outgoing == slot) {
            outgoing = null;
        }
        current = slot;
        shownContent = content;
        slot.setMouseTransparent(false);
        if (outgoing != null) {
            outgoing.setMouseTransparent(true);
        }
        aim(bounds, arrowTip);
        fitSlot(slot, bounds.getHeight());
        // Without an arrow the tip is the card's center: the slide of a later
        // morph follows the move of the one or the other.
        Point2D tip = arrowTip != null ? arrowTip
                : new Point2D(bounds.getMinX() + bounds.getWidth() / 2.0, bounds.getMinY() + bounds.getHeight() / 2.0);

        if (!animated) {
            stopRun();
            settle(bounds, tip);
            return;
        }
        if (wasEmpty) {
            stopRun();
            setFrame(bounds, tip);
            slot.setOpacity(1.0);
            slot.setTranslateX(0.0);
            slot.setTranslateY(0.0);
            setOpacity(0.0);
            setTranslateX(arrowEdge == Side.LEFT ? -OPEN_SHIFT : arrowEdge == Side.RIGHT ? OPEN_SHIFT : 0.0);
            setTranslateY(arrowEdge == Side.TOP ? -OPEN_SHIFT : arrowEdge == Side.BOTTOM ? OPEN_SHIFT : 0.0);
            startRun(OPEN_DURATION, null, null, 1.0, 1.0, null);
            return;
        }
        if (sameContent) {
            if (!wasHiding && run == null && outgoing == null && isAt(bounds, tip)) {
                return;
            }
            startRun(wasHiding ? OPEN_DURATION : RESIZE_DURATION, bounds, tip, 1.0, 1.0, null);
            return;
        }
        // The slide follows the main axis of the tip's move.
        double dx = tip.getX() - tipX;
        double dy = tip.getY() - tipY;
        double slideX = 0.0;
        double slideY = 0.0;
        if (Math.max(Math.abs(dx), Math.abs(dy)) >= MIN_SLIDE_MOVE) {
            if (Math.abs(dx) >= Math.abs(dy)) {
                slideX = Math.signum(dx) * SLIDE_DISTANCE;
            } else {
                slideY = Math.signum(dy) * SLIDE_DISTANCE;
            }
        }
        if (fresh) {
            slot.setTranslateX(slideX);
            slot.setTranslateY(slideY);
        }
        if (outgoing != null) {
            outgoing.exitX = -slideX;
            outgoing.exitY = -slideY;
        }
        startRun(MORPH_DURATION, bounds, tip, 1.0, FADE_OUT_END, null);
    }

    /**
     * Moves the card to the given bounds at once, without animating. A morph
     * in progress keeps fading its contents, but no longer moves the card.
     * Does nothing while the card shows nothing.
     *
     * @param bounds   the card's layout bounds, without arrow and shadow
     * @param arrowTip where the arrow points, or {@code null} for no arrow
     */
    public void place(Rectangle2D bounds, Point2D arrowTip) {
        Objects.requireNonNull(bounds, "bounds");
        if (shownContent == null) {
            return;
        }
        if (run != null) {
            run.target = null;
        }
        aim(bounds, arrowTip);
        if (current != null) {
            fitSlot(current, bounds.getHeight());
        }
        setFrame(bounds, arrowTip != null ? arrowTip
                : new Point2D(bounds.getMinX() + bounds.getWidth() / 2.0, bounds.getMinY() + bounds.getHeight() / 2.0));
    }

    /**
     * Hides the card: it fades out, then the contents are taken out of it and
     * the action runs. A {@link #show} before the end cancels the hide, and
     * the action does not run; a later hide replaces the action.
     *
     * @param animated whether to fade out; otherwise the card hides at once
     * @param onHidden what to run once the card shows nothing, or {@code null}
     */
    public void hide(boolean animated, Runnable onHidden) {
        hideAction = onHidden;
        if (hiding && animated) {
            return;
        }
        if (!animated || shownContent == null) {
            stopRun();
            finishHide();
            return;
        }
        hiding = true;
        startRun(CLOSE_DURATION, null, null, 0.0, 1.0, this::finishHide);
    }

    private void finishHide() {
        hiding = false;
        release();
        Runnable action = hideAction;
        hideAction = null;
        if (action != null) {
            action.run();
        }
    }

    // ==================== Layout ====================

    @Override
    protected void layoutChildren() {
        double top = snappedTopInset();
        double left = snappedLeftInset();
        double width = Math.max(0.0, getWidth() - left - snappedRightInset());
        double height = Math.max(0.0, getHeight() - top - snappedBottomInset());
        viewport.resizeRelocate(left, top, width, height);
        double arc = 2.0 * Math.max(0.0, outerRadius() - top);
        clip.setWidth(width);
        clip.setHeight(height);
        clip.setArcWidth(arc);
        clip.setArcHeight(arc);
        if (arrow != null && arrow.getParent() == this && arrowEdge != null) {
            boolean across = arrowEdge == Side.TOP || arrowEdge == Side.BOTTOM;
            PopupArrow.layout(this, arrow, arrowEdge, across ? tipX - frameX : tipY - frameY, 0.0);
        }
        checkContentSize();
    }

    // The content asks for a new layout when its size changes, and the request
    // reaches the card through its wrapper and the viewport. Moving the card
    // in the middle of its own layout could loop, so the caller hears of it
    // after the pass, and once per new size.
    private void checkContentSize() {
        Slot slot = current;
        Node content = shownContent;
        if (slot == null || hiding || onContentResized == null || !slot.holds(content)) {
            return;
        }
        double width = bounded(slot.minWidth(-1), slot.prefWidth(-1), slot.maxWidth(-1));
        double height = bounded(slot.minHeight(width), slot.prefHeight(width), slot.maxHeight(width));
        boolean changed = width != slot.measuredWidth || height != slot.measuredHeight;
        boolean reported = width == slot.reportedWidth && height == slot.reportedHeight;
        if (!changed || reported) {
            return;
        }
        slot.reportedWidth = width;
        slot.reportedHeight = height;
        Platform.runLater(() -> {
            if (current == slot && shownContent == content && !hiding && slot.holds(content)
                    && onContentResized != null) {
                onContentResized.run();
            }
        });
    }

    // ==================== Runs ====================

    private final class Run {
        private final DoubleProperty progress = new SimpleDoubleProperty(0.0);
        // Null once place() has taken the geometry over.
        private Rectangle2D target;
        private double fromX;
        private double fromY;
        private double fromWidth;
        private double fromHeight;
        private double fromTipX;
        private double fromTipY;
        private double toTipX;
        private double toTipY;
        private double fromOpacity;
        private double toOpacity;
        private double opacityEnd;
        private double fromShiftX;
        private double fromShiftY;
        private Slot entering;
        private double enterOpacity;
        private double enterX;
        private double enterY;
        private Slot leaving;
        private double leaveOpacity;
        private double leaveX;
        private double leaveY;
        private Runnable onFinished;

        private void apply(double p) {
            if (target != null) {
                double g = GEOMETRY_CURVE.interpolate(0.0, 1.0, p);
                setFrame(lerp(fromX, target.getMinX(), g), lerp(fromY, target.getMinY(), g),
                        lerp(fromWidth, target.getWidth(), g), lerp(fromHeight, target.getHeight(), g),
                        lerp(fromTipX, toTipX, g), lerp(fromTipY, toTipY, g));
            }
            setOpacity(lerp(fromOpacity, toOpacity, segment(p, 0.0, opacityEnd)));
            double shift = GEOMETRY_CURVE.interpolate(0.0, 1.0, p);
            setTranslateX(lerp(fromShiftX, 0.0, shift));
            setTranslateY(lerp(fromShiftY, 0.0, shift));
            if (entering != null) {
                double f = segment(p, FADE_IN_START, 1.0);
                double g = GEOMETRY_CURVE.interpolate(0.0, 1.0, f);
                entering.setOpacity(lerp(enterOpacity, 1.0, f));
                entering.setTranslateX(lerp(enterX, 0.0, g));
                entering.setTranslateY(lerp(enterY, 0.0, g));
            }
            if (leaving != null) {
                double f = segment(p, 0.0, FADE_OUT_END);
                double g = GEOMETRY_CURVE.interpolate(0.0, 1.0, f);
                leaving.setOpacity(lerp(leaveOpacity, 0.0, f));
                leaving.setTranslateX(lerp(leaveX, leaving.exitX, g));
                leaving.setTranslateY(lerp(leaveY, leaving.exitY, g));
            }
        }
    }

    // Starts a change from the current frame: the card, the shown content and
    // a content fading out all go on from where they are, so an interrupted
    // change never jumps.
    private void startRun(Duration duration, Rectangle2D target, Point2D tip, double toOpacity, double opacityEnd,
                          Runnable onFinished) {
        stopRun();
        Run next = new Run();
        next.target = target;
        next.fromX = frameX;
        next.fromY = frameY;
        next.fromWidth = frameWidth;
        next.fromHeight = frameHeight;
        next.fromTipX = tipX;
        next.fromTipY = tipY;
        if (tip != null) {
            next.toTipX = tip.getX();
            next.toTipY = tip.getY();
        }
        next.fromOpacity = getOpacity();
        next.toOpacity = toOpacity;
        next.opacityEnd = opacityEnd;
        next.fromShiftX = getTranslateX();
        next.fromShiftY = getTranslateY();
        if (current != null && current.isOccupied()) {
            next.entering = current;
            next.enterOpacity = current.getOpacity();
            next.enterX = current.getTranslateX();
            next.enterY = current.getTranslateY();
        }
        if (outgoing != null) {
            next.leaving = outgoing;
            next.leaveOpacity = outgoing.getOpacity();
            next.leaveX = outgoing.getTranslateX();
            next.leaveY = outgoing.getTranslateY();
        }
        next.onFinished = onFinished;

        Timeline animation = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(next.progress, 0.0)),
                new KeyFrame(duration, new KeyValue(next.progress, 1.0)));
        next.progress.addListener((obs, oldValue, newValue) -> {
            if (timeline == animation) {
                next.apply(newValue.doubleValue());
            }
        });
        animation.setOnFinished(event -> {
            if (timeline != animation) {
                return;
            }
            timeline = null;
            run = null;
            next.apply(1.0);
            releaseOutgoing();
            if (next.onFinished != null) {
                next.onFinished.run();
            }
        });
        timeline = animation;
        run = next;
        next.apply(0.0);
        animation.play();
    }

    private void stopRun() {
        if (timeline != null) {
            timeline.stop();
            timeline = null;
        }
        run = null;
    }

    // ==================== Helpers ====================

    private boolean isAt(Rectangle2D bounds, Point2D tip) {
        return frameX == bounds.getMinX() && frameY == bounds.getMinY() && frameWidth == bounds.getWidth()
                && frameHeight == bounds.getHeight() && tipX == tip.getX() && tipY == tip.getY()
                && getOpacity() == 1.0 && getTranslateX() == 0.0 && getTranslateY() == 0.0;
    }

    // The final state of a show, written at once.
    private void settle(Rectangle2D bounds, Point2D tip) {
        releaseOutgoing();
        current.setOpacity(1.0);
        current.setTranslateX(0.0);
        current.setTranslateY(0.0);
        setOpacity(1.0);
        setTranslateX(0.0);
        setTranslateY(0.0);
        setFrame(bounds, tip);
    }

    // Finds or makes the wrapper for the content. A new one starts invisible.
    private Slot prepare(Node content) {
        if (slotA.holds(content)) {
            return slotA;
        }
        if (slotB.holds(content)) {
            return slotB;
        }
        Slot free;
        if (!slotA.isOccupied() && slotA != current) {
            free = slotA;
        } else if (!slotB.isOccupied() && slotB != current) {
            free = slotB;
        } else if (!slotA.isOccupied()) {
            free = slotA;
        } else if (!slotB.isOccupied()) {
            free = slotB;
        } else {
            // Both in use: the less visible one goes now, the other stays to
            // fade out.
            free = slotA.getOpacity() >= slotB.getOpacity() ? slotB : slotA;
            Slot kept = free == slotA ? slotB : slotA;
            if (free == current) {
                current = kept;
            }
            if (free == outgoing) {
                outgoing = null;
            }
        }
        if (free == outgoing) {
            outgoing = null;
        }
        free.put(content);
        return free;
    }

    private void releaseOutgoing() {
        if (outgoing != null) {
            outgoing.clear();
            outgoing = null;
        }
    }

    private void release() {
        slotA.clear();
        slotB.clear();
        current = null;
        outgoing = null;
        shownContent = null;
        setTranslateX(0.0);
        setTranslateY(0.0);
    }

    // The content is laid out at its measured size, capped to the room the
    // card gets, and keeps that size while the card changes around it.
    private void fitSlot(Slot slot, double cardHeight) {
        double room = Math.max(0.0, cardHeight - verticalChrome());
        slot.fitHeight = Math.min(slot.measuredHeight, room);
        slot.fresh = false;
        viewport.requestLayout();
    }

    private void aim(Rectangle2D bounds, Point2D arrowTip) {
        Side edge = edgeFor(bounds, arrowTip);
        showArrow(edge != null);
        arrowEdge = edge;
        PopupArrow.aim(this, edge);
    }

    private void showArrow(boolean shown) {
        if (shown) {
            if (arrow == null) {
                arrow = PopupArrow.create();
            }
            if (arrow.getParent() != this) {
                getChildren().add(arrow);
            }
        } else if (arrow != null) {
            getChildren().remove(arrow);
        }
    }

    private void setFrame(Rectangle2D bounds, Point2D tip) {
        setFrame(bounds.getMinX(), bounds.getMinY(), bounds.getWidth(), bounds.getHeight(), tip.getX(), tip.getY());
    }

    private void setFrame(double x, double y, double width, double height, double arrowTipX, double arrowTipY) {
        frameX = x;
        frameY = y;
        frameWidth = width;
        frameHeight = height;
        tipX = arrowTipX;
        tipY = arrowTipY;
        resize(width, height);
        relocate(x, y);
        // The arrow sits relative to the card: a move alone shifts it too.
        requestLayout();
    }

    private double horizontalChrome() {
        return snappedLeftInset() + snappedRightInset() + viewport.snappedLeftInset() + viewport.snappedRightInset();
    }

    private double verticalChrome() {
        return snappedTopInset() + snappedBottomInset() + viewport.snappedTopInset() + viewport.snappedBottomInset();
    }

    // The largest top-left radius over the card's fills; the viewport's corners
    // follow the card's inner edge.
    private double outerRadius() {
        Background background = getBackground();
        double radius = 0.0;
        if (background != null) {
            for (BackgroundFill fill : background.getFills()) {
                radius = Math.max(radius, fill.getRadii().getTopLeftHorizontalRadius());
            }
        }
        return radius;
    }

    private static Side edgeFor(Rectangle2D bounds, Point2D tip) {
        if (tip == null) {
            return null;
        }
        if (tip.getY() <= bounds.getMinY()) {
            return Side.TOP;
        }
        if (tip.getY() >= bounds.getMaxY()) {
            return Side.BOTTOM;
        }
        if (tip.getX() <= bounds.getMinX()) {
            return Side.LEFT;
        }
        if (tip.getX() >= bounds.getMaxX()) {
            return Side.RIGHT;
        }
        return null;
    }

    private static double segment(double p, double start, double end) {
        if (end <= start) {
            return 1.0;
        }
        return Math.max(0.0, Math.min(1.0, (p - start) / (end - start)));
    }

    private static double lerp(double from, double to, double f) {
        return from + (to - from) * f;
    }

    private static double bounded(double min, double pref, double max) {
        return Math.min(Math.max(pref, min), Math.max(min, max));
    }

    // ==================== Nodes ====================

    // Lays the wrappers out at the top left, each at its own size, whatever
    // the size of the viewport: the card resizing never lays the content out.
    private static final class Viewport extends Region {

        private Viewport(Slot first, Slot second) {
            getChildren().addAll(first, second);
        }

        @Override
        protected void layoutChildren() {
            double left = snappedLeftInset();
            double top = snappedTopInset();
            for (Node child : getChildren()) {
                if (child instanceof Slot slot) {
                    slot.resizeRelocate(left, top, slot.measuredWidth, slot.fitHeight);
                }
            }
        }
    }

    private static final class Slot extends StackPane {

        private Node content;
        private boolean measured;
        // Placed by measure and not shown yet.
        private boolean fresh;
        private double measuredWidth;
        private double measuredHeight;
        private double reportedWidth;
        private double reportedHeight;
        private double fitHeight;
        // Where a content fading out slides to.
        private double exitX;
        private double exitY;

        private Slot() {
            getStyleClass().add("content");
            setOpacity(0.0);
            setMouseTransparent(true);
        }

        private boolean isOccupied() {
            return content != null && content.getParent() == this;
        }

        private boolean holds(Node node) {
            return node != null && content == node && node.getParent() == this;
        }

        private void put(Node node) {
            clear();
            content = node;
            fresh = true;
            getChildren().setAll(node);
        }

        // Takes the content out unless the application has moved it already.
        private void clear() {
            if (content != null) {
                getChildren().remove(content);
            }
            content = null;
            measured = false;
            fresh = false;
            measuredWidth = 0.0;
            measuredHeight = 0.0;
            reportedWidth = 0.0;
            reportedHeight = 0.0;
            fitHeight = 0.0;
            exitX = 0.0;
            exitY = 0.0;
            setOpacity(0.0);
            setTranslateX(0.0);
            setTranslateY(0.0);
            setMouseTransparent(true);
        }
    }
}
