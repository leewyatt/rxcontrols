package io.github.leewyatt.rxcontrols.internal.popup;

import io.github.leewyatt.rxcontrols.internal.Resources;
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
import javafx.geometry.Pos;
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
import java.util.function.Consumer;

/**
 * A popup card that lives in the scene and changes its content, position and
 * size in place: moving to another place and another content makes the card
 * slide and resize there while the old content slides and fades out and the new
 * one slides and fades in, and the arrow follows. It draws the same card and
 * arrow as the popup windows: the theme lists {@code .rx-tour > .morph-card} and
 * {@code .rx-navigation-menu > .morph-card} next to {@code .popup-card}.
 *
 * <p>The card knows nothing about what it is anchored to. The caller computes
 * the card's bounds and the point the arrow points at, both in the coordinates
 * of the card's parent, and passes them in; the card keeps its parent's
 * orientation, so a right-to-left parent does not mirror it against those
 * coordinates. {@link #measure(Node)} and {@link #arrowDepth(Side)} give it
 * what it needs for that computation. The card measures content only while it
 * is in a scene, so the caller adds it to its parent first.</p>
 *
 * <p>The card is unmanaged and changes its own position and size on every frame
 * of a change. Its parent should be a layout root, such as an unmanaged layer:
 * a managed parent would be asked for a new layout on every frame, and with it
 * every container above it.</p>
 *
 * <p>Inside, a viewport with rounded corners clips at most two contents, each in
 * a wrapper of its own ({@code .viewport > .content-wrapper}). The animations move and
 * fade only the card and the wrappers, never the content nodes. A content node
 * is taken out of its wrapper when it is no longer shown, unless the
 * application has moved it elsewhere in the meantime, which the card leaves
 * alone.</p>
 *
 * <p>A caller can give the card a linked rectangle: a second rectangle that
 * moves with the card but is not drawn by it. On every frame the card writes,
 * it also moves the linked rectangle from where it is towards its own target,
 * at the same progress and on the same curve, and tells the caller through
 * {@link #setOnLinkedMoved(Consumer)}. Something the caller draws from it
 * therefore moves on the same frames as the card, and an interrupted change
 * goes on from the current value of both.</p>
 */
public final class MorphCard extends Region {

    // ==================== Constants ====================

    private static final Duration MORPH_DURATION = Duration.millis(350.0);
    private static final Duration RESIZE_DURATION = Duration.millis(160.0);
    private static final Duration OPEN_DURATION = Duration.millis(150.0);
    private static final Duration CLOSE_DURATION = Duration.millis(120.0);
    private static final Interpolator GEOMETRY_CURVE = Interpolator.SPLINE(0.22, 1.0, 0.36, 1.0);
    // The CSS "ease" curve.
    private static final Interpolator FADE_CURVE = Interpolator.SPLINE(0.25, 0.1, 0.25, 1.0);
    // Within a morph, as a fraction of its duration: the two contents
    // cross-fade over the first half and slide over the whole of it. A slide
    // far enough to see keeps them apart while both are visible.
    private static final double FADE_END = 0.5;
    // How far a content slides, as a fraction of its own size.
    private static final double SLIDE_FRACTION = 0.5;
    // A move shorter than this is a cross-fade without a slide.
    private static final double MIN_SLIDE_MOVE = 1.0;
    private static final double OPEN_SHIFT = 6.0;

    // ==================== Internal State ====================

    private final ContentWrapper wrapperA = new ContentWrapper();
    private final ContentWrapper wrapperB = new ContentWrapper();
    private final Viewport viewport = new Viewport(wrapperA, wrapperB);
    private final Rectangle clip = new Rectangle();
    // Created on first use: a card without an arrow never gets the node.
    private Region arrow;
    private Side arrowEdge;

    // The wrapper of the content shown last, and the one fading out of a morph.
    private ContentWrapper current;
    private ContentWrapper outgoing;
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
    // A rectangle that moves with the card, written on the same frames and on
    // the same curve, but not drawn by it. Null when the caller passes none.
    private Rectangle2D linked;
    private Consumer<Rectangle2D> onLinkedMoved;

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
        // Styled only under its hosts; its looked-up colors come from the host, or
        // from the style owner when the card lives in another layer.
        getStyleClass().add("morph-card");
        setManaged(false);
        // The empty parts (the shadow) let the mouse through.
        setPickOnBounds(false);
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
        return Resources.USER_AGENT_STYLESHEET;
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
     * selectors such as {@code .owner > .morph-card} match it, and it inherits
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
     * The card itself keeps its parent's orientation.
     *
     * @param value the orientation of the content
     */
    public void setContentOrientation(NodeOrientation value) {
        wrapperA.setNodeOrientation(value);
        wrapperB.setNodeOrientation(value);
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

    /**
     * Sets what runs when the linked rectangle moves, on the frame the card
     * moves on. It does not run when the rectangle is cleared.
     *
     * @param action the action, or {@code null}
     */
    public void setOnLinkedMoved(Consumer<Rectangle2D> action) {
        onLinkedMoved = action;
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
        ContentWrapper wrapper = prepare(content);
        applyCss();
        double width = bounded(wrapper.minWidth(-1), wrapper.prefWidth(-1), wrapper.maxWidth(-1));
        double height = bounded(wrapper.minHeight(width), wrapper.prefHeight(width), wrapper.maxHeight(width));
        wrapper.measuredWidth = width;
        wrapper.measuredHeight = height;
        wrapper.reportedWidth = width;
        wrapper.reportedHeight = height;
        wrapper.measured = true;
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
        show(content, bounds, arrowTip, null, animated);
    }

    /**
     * Shows the content as {@link #show(Node, Rectangle2D, Point2D, boolean)}
     * does, and moves the linked rectangle with the card: it goes on from where
     * it is and arrives with the card. Where the card is placed at once, so is
     * the rectangle.
     *
     * @param content      the content to show
     * @param bounds       the card's layout bounds, without arrow and shadow
     * @param arrowTip     where the arrow points, or {@code null} for no arrow
     * @param linkedBounds where the linked rectangle goes, or {@code null} for none
     * @param animated     whether to animate; otherwise the change is immediate
     */
    public void show(Node content, Rectangle2D bounds, Point2D arrowTip, Rectangle2D linkedBounds,
                     boolean animated) {
        Objects.requireNonNull(content, "content");
        Objects.requireNonNull(bounds, "bounds");
        boolean wasHiding = hiding;
        boolean wasEmpty = shownContent == null && !wasHiding;
        boolean sameContent = content == shownContent;
        hiding = false;
        hideAction = null;
        ContentWrapper previous = current;
        ContentWrapper wrapper = prepare(content);
        if (!wrapper.measured) {
            measure(content);
        }
        boolean fresh = wrapper.fresh;
        if (!sameContent) {
            ContentWrapper leaving = null;
            if (previous != null && previous != wrapper && previous.isOccupied()) {
                leaving = previous;
            } else if (outgoing != null && outgoing != wrapper && outgoing.isOccupied()) {
                leaving = outgoing;
            }
            outgoing = leaving;
        } else if (outgoing == wrapper) {
            outgoing = null;
        }
        current = wrapper;
        shownContent = content;
        wrapper.setMouseTransparent(false);
        if (outgoing != null) {
            outgoing.setMouseTransparent(true);
        }
        aim(bounds, arrowTip);
        fitWrapper(wrapper, bounds.getHeight());
        // Without an arrow the tip is the card's center: the slide of a later
        // morph follows the move of the one or the other.
        Point2D tip = tipOrCenter(bounds, arrowTip);

        if (!animated) {
            stopRun();
            settle(bounds, tip, linkedBounds);
            return;
        }
        if (wasEmpty) {
            stopRun();
            setFrame(bounds, tip, linkedBounds);
            wrapper.setOpacity(1.0);
            wrapper.setTranslateX(0.0);
            wrapper.setTranslateY(0.0);
            setOpacity(0.0);
            setTranslateX(arrowEdge == Side.LEFT ? -OPEN_SHIFT : arrowEdge == Side.RIGHT ? OPEN_SHIFT : 0.0);
            setTranslateY(arrowEdge == Side.TOP ? -OPEN_SHIFT : arrowEdge == Side.BOTTOM ? OPEN_SHIFT : 0.0);
            startRun(OPEN_DURATION, null, null, null, 1.0, 1.0, null);
            return;
        }
        if (sameContent) {
            if (!wasHiding && run == null && outgoing == null && isAt(bounds, tip, linkedBounds)) {
                return;
            }
            startRun(wasHiding ? OPEN_DURATION : RESIZE_DURATION, bounds, tip, linkedBounds, 1.0, 1.0, null);
            return;
        }
        // The slide follows the main axis of the tip's move.
        double dx = tip.getX() - tipX;
        double dy = tip.getY() - tipY;
        double directionX = 0.0;
        double directionY = 0.0;
        if (Math.max(Math.abs(dx), Math.abs(dy)) >= MIN_SLIDE_MOVE) {
            if (Math.abs(dx) >= Math.abs(dy)) {
                directionX = Math.signum(dx);
            } else {
                directionY = Math.signum(dy);
            }
        }
        if (fresh) {
            wrapper.setTranslateX(directionX * SLIDE_FRACTION * wrapper.measuredWidth);
            wrapper.setTranslateY(directionY * SLIDE_FRACTION * wrapper.fitHeight);
        }
        if (outgoing != null) {
            outgoing.exitX = -directionX * SLIDE_FRACTION * outgoing.measuredWidth;
            outgoing.exitY = -directionY * SLIDE_FRACTION * outgoing.fitHeight;
        }
        startRun(MORPH_DURATION, bounds, tip, linkedBounds, 1.0, FADE_END, null);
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
        place(bounds, arrowTip, null);
    }

    /**
     * Moves the card and the linked rectangle at once, as
     * {@link #place(Rectangle2D, Point2D)} does.
     *
     * @param bounds       the card's layout bounds, without arrow and shadow
     * @param arrowTip     where the arrow points, or {@code null} for no arrow
     * @param linkedBounds where the linked rectangle goes, or {@code null} for none
     */
    public void place(Rectangle2D bounds, Point2D arrowTip, Rectangle2D linkedBounds) {
        Objects.requireNonNull(bounds, "bounds");
        if (shownContent == null) {
            return;
        }
        if (run != null) {
            run.target = null;
        }
        aim(bounds, arrowTip);
        if (current != null) {
            fitWrapper(current, bounds.getHeight());
        }
        setFrame(bounds, tipOrCenter(bounds, arrowTip), linkedBounds);
    }

    /**
     * Changes where the card is going. While a change moves the card, it now
     * ends at the given bounds, in the time and on the curve it has left, and
     * the current frame is written again at once; otherwise the card goes
     * there at once, as with {@link #place(Rectangle2D, Point2D, Rectangle2D)}.
     *
     * @param bounds       the card's layout bounds, without arrow and shadow
     * @param arrowTip     where the arrow points, or {@code null} for no arrow
     * @param linkedBounds where the linked rectangle goes, or {@code null} for none
     */
    public void steer(Rectangle2D bounds, Point2D arrowTip, Rectangle2D linkedBounds) {
        Objects.requireNonNull(bounds, "bounds");
        if (run == null || run.target == null) {
            place(bounds, arrowTip, linkedBounds);
            return;
        }
        aim(bounds, arrowTip);
        if (current != null) {
            fitWrapper(current, bounds.getHeight());
        }
        Point2D tip = tipOrCenter(bounds, arrowTip);
        run.target = bounds;
        run.toTipX = tip.getX();
        run.toTipY = tip.getY();
        run.toLinked = linkedBounds;
        run.apply(run.progress.get());
    }

    /**
     * Hides the card: it fades out, then the contents are taken out of it and
     * the action runs. A {@link #show} before the end cancels the hide, and
     * the action does not run; a later hide replaces the action. The card itself
     * stays in its parent, empty, and still takes the mouse where it draws: remove
     * it from its parent in the action.
     *
     * @param animated whether to fade out; otherwise the contents are taken out at once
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
        startRun(CLOSE_DURATION, null, null, null, 0.0, 1.0, this::finishHide);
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
        ContentWrapper wrapper = current;
        Node content = shownContent;
        if (wrapper == null || hiding || onContentResized == null || !wrapper.holds(content)) {
            return;
        }
        double width = bounded(wrapper.minWidth(-1), wrapper.prefWidth(-1), wrapper.maxWidth(-1));
        double height = bounded(wrapper.minHeight(width), wrapper.prefHeight(width), wrapper.maxHeight(width));
        boolean changed = width != wrapper.measuredWidth || height != wrapper.measuredHeight;
        boolean reported = width == wrapper.reportedWidth && height == wrapper.reportedHeight;
        if (!changed || reported) {
            return;
        }
        wrapper.reportedWidth = width;
        wrapper.reportedHeight = height;
        Platform.runLater(() -> {
            if (current == wrapper && shownContent == content && !hiding && wrapper.holds(content)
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
        private Rectangle2D fromLinked;
        private Rectangle2D toLinked;
        private double fromOpacity;
        private double toOpacity;
        private double opacityEnd;
        private double fromShiftX;
        private double fromShiftY;
        private ContentWrapper entering;
        private double enterOpacity;
        private double enterX;
        private double enterY;
        private ContentWrapper leaving;
        private double leaveOpacity;
        private double leaveX;
        private double leaveY;
        private Runnable onFinished;

        private void apply(double p) {
            if (target != null) {
                double g = GEOMETRY_CURVE.interpolate(0.0, 1.0, p);
                setFrame(lerp(fromX, target.getMinX(), g), lerp(fromY, target.getMinY(), g),
                        lerp(fromWidth, target.getWidth(), g), lerp(fromHeight, target.getHeight(), g),
                        lerp(fromTipX, toTipX, g), lerp(fromTipY, toTipY, g), lerp(fromLinked, toLinked, g));
            }
            setOpacity(lerp(fromOpacity, toOpacity, segment(p, 0.0, opacityEnd)));
            double shift = GEOMETRY_CURVE.interpolate(0.0, 1.0, p);
            setTranslateX(lerp(fromShiftX, 0.0, shift));
            setTranslateY(lerp(fromShiftY, 0.0, shift));
            double fade = FADE_CURVE.interpolate(0.0, 1.0, segment(p, 0.0, FADE_END));
            if (entering != null) {
                entering.setOpacity(lerp(enterOpacity, 1.0, fade));
                entering.setTranslateX(lerp(enterX, 0.0, shift));
                entering.setTranslateY(lerp(enterY, 0.0, shift));
            }
            if (leaving != null) {
                leaving.setOpacity(lerp(leaveOpacity, 0.0, fade));
                leaving.setTranslateX(lerp(leaveX, leaving.exitX, shift));
                leaving.setTranslateY(lerp(leaveY, leaving.exitY, shift));
            }
        }
    }

    // Starts a change from the current frame: the card, the shown content and
    // a content fading out all go on from where they are, so an interrupted
    // change never jumps.
    private void startRun(Duration duration, Rectangle2D target, Point2D tip, Rectangle2D linkedTarget,
                          double toOpacity, double opacityEnd, Runnable onFinished) {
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
        next.fromLinked = linked;
        next.toLinked = linkedTarget;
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

    private boolean isAt(Rectangle2D bounds, Point2D tip, Rectangle2D linkedBounds) {
        return frameX == bounds.getMinX() && frameY == bounds.getMinY() && frameWidth == bounds.getWidth()
                && frameHeight == bounds.getHeight() && tipX == tip.getX() && tipY == tip.getY()
                && Objects.equals(linked, linkedBounds)
                && getOpacity() == 1.0 && getTranslateX() == 0.0 && getTranslateY() == 0.0;
    }

    // The final state of a show, written at once.
    private void settle(Rectangle2D bounds, Point2D tip, Rectangle2D linkedBounds) {
        releaseOutgoing();
        current.setOpacity(1.0);
        current.setTranslateX(0.0);
        current.setTranslateY(0.0);
        setOpacity(1.0);
        setTranslateX(0.0);
        setTranslateY(0.0);
        setFrame(bounds, tip, linkedBounds);
    }

    // Finds or makes the wrapper for the content. A new one starts invisible.
    private ContentWrapper prepare(Node content) {
        if (wrapperA.holds(content)) {
            return wrapperA;
        }
        if (wrapperB.holds(content)) {
            return wrapperB;
        }
        ContentWrapper free;
        if (!wrapperA.isOccupied() && wrapperA != current) {
            free = wrapperA;
        } else if (!wrapperB.isOccupied() && wrapperB != current) {
            free = wrapperB;
        } else if (!wrapperA.isOccupied()) {
            free = wrapperA;
        } else if (!wrapperB.isOccupied()) {
            free = wrapperB;
        } else {
            // Both in use: the less visible one goes now, the other stays to
            // fade out.
            free = wrapperA.getOpacity() >= wrapperB.getOpacity() ? wrapperB : wrapperA;
            ContentWrapper kept = free == wrapperA ? wrapperB : wrapperA;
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
        wrapperA.clear();
        wrapperB.clear();
        current = null;
        outgoing = null;
        shownContent = null;
        linked = null;
        setTranslateX(0.0);
        setTranslateY(0.0);
    }

    // The content is laid out at its measured size, capped to the room the
    // card gets, and keeps that size while the card changes around it.
    private void fitWrapper(ContentWrapper wrapper, double cardHeight) {
        double room = Math.max(0.0, cardHeight - verticalChrome());
        wrapper.fitHeight = Math.min(wrapper.measuredHeight, room);
        wrapper.fresh = false;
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

    private void setFrame(Rectangle2D bounds, Point2D tip, Rectangle2D linkedBounds) {
        setFrame(bounds.getMinX(), bounds.getMinY(), bounds.getWidth(), bounds.getHeight(), tip.getX(), tip.getY(),
                linkedBounds);
    }

    private void setFrame(double x, double y, double width, double height, double arrowTipX, double arrowTipY,
                          Rectangle2D linkedBounds) {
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
        if (!Objects.equals(linked, linkedBounds)) {
            linked = linkedBounds;
            if (linkedBounds != null && onLinkedMoved != null) {
                onLinkedMoved.accept(linkedBounds);
            }
        }
    }

    private static Point2D tipOrCenter(Rectangle2D bounds, Point2D arrowTip) {
        return arrowTip != null ? arrowTip
                : new Point2D(bounds.getMinX() + bounds.getWidth() / 2.0, bounds.getMinY() + bounds.getHeight() / 2.0);
    }

    private static Rectangle2D lerp(Rectangle2D from, Rectangle2D to, double f) {
        if (from == null || to == null) {
            return to;
        }
        return new Rectangle2D(lerp(from.getMinX(), to.getMinX(), f), lerp(from.getMinY(), to.getMinY(), f),
                lerp(from.getWidth(), to.getWidth(), f), lerp(from.getHeight(), to.getHeight(), f));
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

        private Viewport(ContentWrapper first, ContentWrapper second) {
            getChildren().addAll(first, second);
        }

        @Override
        protected void layoutChildren() {
            double left = snappedLeftInset();
            double top = snappedTopInset();
            for (Node child : getChildren()) {
                if (child instanceof ContentWrapper wrapper) {
                    wrapper.resizeRelocate(left, top, wrapper.measuredWidth, wrapper.fitHeight);
                }
            }
        }
    }

    private static final class ContentWrapper extends StackPane {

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

        private ContentWrapper() {
            getStyleClass().add("content-wrapper");
            // A content that cannot shrink to the room the card gets is cut
            // off at the bottom, not at both ends.
            setAlignment(Pos.TOP_LEFT);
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
