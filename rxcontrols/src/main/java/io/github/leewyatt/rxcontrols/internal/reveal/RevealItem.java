package io.github.leewyatt.rxcontrols.internal.reveal;

import io.github.leewyatt.rxcontrols.RXReveal;
import javafx.animation.Interpolator;
import javafx.css.StyleOrigin;
import javafx.css.StyleableProperty;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.shape.Rectangle;
import javafx.scene.transform.Affine;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * One node of an {@link RXReveal}: where it is between hidden and shown, and what it has
 * lent out on the way.
 *
 * <p>The movement is one transform of our own at the end of the node's list, there only
 * while the node moves. The opacity is multiplied after layout, for the picture of the
 * frame, and given back before the next pass of CSS, so that style sheets and the
 * application always find the node's own value. CSS would take any other for the value to
 * return to when a rule no longer applies. This needs a frame after every frame, so a node
 * that rests out of sight has a clip that shows nothing instead.</p>
 */
public final class RevealItem {

    private static final Interpolator ENTER_CURVE = Interpolator.SPLINE(0.25, 0.1, 0.25, 1.0);
    private static final Interpolator EXIT_CURVE = Interpolator.SPLINE(0.4, 0.0, 1.0, 1.0);
    private static final RXReveal.Pose REST = new RXReveal.Pose(1.0, 0.0, 0.0, 1.0, 0.0);

    private final Node node;
    private final Affine affine = new Affine();

    // ==================== Constructors ====================

    /**
     * Creates the item of a node, at rest as the node is now.
     *
     * @param node the node
     */
    public RevealItem(Node node) {
        this.node = node;
        refresh();
    }

    /**
     * Returns the node.
     *
     * @return the node
     */
    public Node node() {
        return node;
    }

    // ==================== State ====================

    // The end the node rests at or is heading for, and how far it has come: 0 hidden, 1 shown.
    private boolean shown;
    private double presence;
    private RXReveal.Pose pose = REST;

    private boolean moving;
    // Whether the hidden end is invisible for good, or only out of sight until the next entrance.
    private boolean invisibleAtEnd;
    private double delay;
    private double elapsed;
    private double span;
    private double startPresence;
    private RXReveal.Pose startPose = REST;
    private RXReveal.Pose endPose = REST;

    /**
     * Takes over what the application has done to the visibility of a node at rest.
     */
    public void refresh() {
        if (!moving && !veiled) {
            shown = node.isVisible();
            presence = shown ? 1.0 : 0.0;
        }
    }

    /**
     * Returns whether the node rests at the given end or is heading for it.
     *
     * @param end {@code true} for shown, {@code false} for hidden and invisible
     * @return {@code true} if there is nothing to do
     */
    public boolean isBoundFor(boolean end) {
        return end ? shown : !shown && (moving ? invisibleAtEnd : !veiled);
    }

    /**
     * Returns whether the node already looks as it does at the given end.
     *
     * @param end {@code true} for shown, {@code false} for hidden
     * @return {@code true} if there is no way to go
     */
    public boolean looksLike(boolean end) {
        return end ? presence >= 1.0 : presence <= 0.0;
    }

    /**
     * Returns whether a motion is playing or waiting for its turn.
     *
     * @return {@code true} until the node has arrived
     */
    public boolean isMoving() {
        return moving;
    }

    // ==================== Motion ====================

    /**
     * Sends the node to its shown end, from the given pose if it is hidden and from where
     * it is otherwise.
     *
     * @param from     the pose of the hidden end
     * @param duration the time of the whole way, in milliseconds
     * @param wait     the time before the start, in milliseconds
     */
    public void enter(RXReveal.Pose from, double duration, double wait) {
        if (presence <= 0.0) {
            pose = from;
        }
        shown = true;
        setVisible(true);
        start(REST, duration * (1.0 - presence), wait);
    }

    /**
     * Sends the node to its hidden end from where it is.
     *
     * @param to        the pose of the hidden end
     * @param duration  the time of the whole way, in milliseconds
     * @param wait      the time before the start, in milliseconds
     * @param invisible whether the node is invisible at the end, or veiled
     */
    public void exit(RXReveal.Pose to, double duration, double wait, boolean invisible) {
        shown = false;
        invisibleAtEnd = invisible;
        start(to, duration * presence, wait);
    }

    private void start(RXReveal.Pose end, double time, double wait) {
        startPresence = presence;
        startPose = pose;
        endPose = end;
        span = time;
        delay = wait;
        elapsed = 0.0;
        moving = true;
        veiled = false;
        uncover();
    }

    /**
     * Moves the node on. Called before CSS and layout, after {@link #giveBackOpacity()}.
     *
     * @param millis the time since the last call
     */
    public void advance(double millis) {
        if (!moving) {
            return;
        }
        delay -= millis;
        if (delay > 0.0 && node.getScene() != null) {
            return;
        }
        elapsed += Math.min(millis, -delay);
        delay = 0.0;
        if (elapsed >= span || node.getScene() == null) {
            if (shown || invisibleAtEnd || !node.isVisible()) {
                finish();
            } else {
                veil();
            }
            return;
        }
        double eased = (shown ? ENTER_CURVE : EXIT_CURVE).interpolate(0.0, 1.0, elapsed / span);
        presence = mix(startPresence, shown ? 1.0 : 0.0, eased);
        pose = new RXReveal.Pose(mix(startPose.opacity(), endPose.opacity(), eased),
                mix(startPose.translateX(), endPose.translateX(), eased),
                mix(startPose.translateY(), endPose.translateY(), eased),
                mix(startPose.scale(), endPose.scale(), eased),
                mix(startPose.rotate(), endPose.rotate(), eased));
        applyTransform();
    }

    private static double mix(double start, double end, double fraction) {
        return start + (end - start) * fraction;
    }

    private void applyTransform() {
        Bounds bounds = node.getLayoutBounds();
        double centerX = bounds.getMinX() + bounds.getWidth() / 2.0;
        double centerY = bounds.getMinY() + bounds.getHeight() / 2.0;
        affine.setToTransform(1.0, 0.0, pose.translateX(), 0.0, 1.0, pose.translateY());
        affine.appendRotation(pose.rotate(), centerX, centerY);
        affine.appendScale(pose.scale(), pose.scale(), centerX, centerY);
        if (!node.getTransforms().contains(affine)) {
            node.getTransforms().add(affine);
        }
    }

    /**
     * Ends a motion where it was heading for, and shows a node that is veiled or on its way
     * to be. A node that the application has made invisible in the meantime stays so.
     */
    public void finish() {
        if (!moving && !veiled) {
            return;
        }
        if (!node.isVisible() || moving && !shown && invisibleAtEnd) {
            hide();
        } else {
            show();
        }
    }

    /**
     * Shows the node at once and gives everything back.
     */
    public void show() {
        rest(true);
        setVisible(true);
        // A transition of the opacity that style sheets started on the way was cancelled by
        // our writes; this brings the node to the value they want.
        if (node.getScene() != null) {
            // It may reach other nodes on their way, and must find their own values too.
            List<RevealItem> others = List.copyOf(PAINTED);
            others.forEach(RevealItem::giveBackOpacity);
            node.applyCss();
            others.forEach(RevealItem::paint);
        }
    }

    /**
     * Makes the node invisible at once and gives everything back.
     */
    public void hide() {
        rest(false);
        setVisible(false);
    }

    private void rest(boolean end) {
        giveBackOpacity();
        uncover();
        node.getTransforms().remove(affine);
        shown = end;
        presence = end ? 1.0 : 0.0;
        pose = REST;
        moving = false;
        veiled = false;
    }

    // A bound property refuses even the value it has.
    private void setVisible(boolean value) {
        if (node.isVisible() != value) {
            node.setVisible(value);
        }
    }

    // ==================== Veil ====================

    private static final double COVER_REACH = 100_000.0;

    // Out of sight but visible: the node waits for its entrance and can still take the focus.
    private boolean veiled;
    private Rectangle cover;
    // What has the cover for its clip, the node or the node's own clip, and what it had before.
    private Node covered;
    private Node clipBefore;

    /**
     * Returns whether the node is out of sight until its next entrance.
     *
     * @return {@code true} while it is
     */
    public boolean isVeiled() {
        return veiled;
    }

    /**
     * Takes the node out of sight until its next entrance, from the next {@link #paint()} on.
     */
    public void veil() {
        rest(false);
        setVisible(true);
        veiled = true;
    }

    // Unlike a scale of zero, a clip leaves the coordinates alone with which a scroll pane
    // finds the node that gets the focus. Nodes ask for their own clip whenever they are laid
    // out, to change its size, so it stays where it is and is covered in its turn.
    private void cover() {
        if (cover == null) {
            // Wide, for the bounds of the node end at its clip, but nothing that the mouse could
            // hit.
            cover = new Rectangle(-COVER_REACH, -COVER_REACH, 2.0 * COVER_REACH, 2.0 * COVER_REACH) {
                @Override
                public boolean contains(double localX, double localY) {
                    return false;
                }
            };
            cover.setOpacity(0.0);
        }
        Node clip = node.getClip();
        Node host = clip == null || clip == cover ? node : clip;
        // Before the first layout nothing is drawn, and the node may create its own clip there.
        if (host.getClip() != cover && !host.clipProperty().isBound() && NodeSight.isOnDisplay(node)) {
            uncover();
            covered = host;
            clipBefore = host.getClip();
            host.setClip(cover);
        }
    }

    private void uncover() {
        if (covered != null && covered.getClip() == cover) {
            covered.setClip(clipBefore);
        }
        covered = null;
        clipBefore = null;
    }

    // ==================== View ====================

    private boolean armed;
    private boolean inView;

    /**
     * Returns whether the node plays an entrance when it comes into view.
     *
     * @return {@code true} if it does
     */
    public boolean isArmed() {
        return armed;
    }

    /**
     * Sets whether the node plays an entrance when it comes into view.
     *
     * @param value {@code true} if it does
     */
    public void setArmed(boolean value) {
        armed = value;
    }

    /**
     * Returns whether the node has come into view and not left it since.
     *
     * @return {@code true} if it is in view
     */
    public boolean isInView() {
        return inView;
    }

    /**
     * Sets whether the node is in view.
     *
     * @param value {@code true} if it is
     */
    public void setInView(boolean value) {
        inView = value;
    }

    /**
     * Returns whether a node is this one or inside it.
     *
     * @param other the node to look for, or {@code null}
     * @return {@code true} if it is
     */
    public boolean contains(Node other) {
        if (other == node) {
            return true;
        }
        Parent parent = other == null ? null : other.getParent();
        while (parent != null && parent != node) {
            parent = parent.getParent();
        }
        return parent != null;
    }

    // ==================== Opacity ====================

    // The nodes of all instances that have the opacity of the last frame.
    private static final Set<RevealItem> PAINTED = Collections.newSetFromMap(new IdentityHashMap<>());

    private boolean painted;
    private double paintedOpacity;
    private double ownOpacity;
    private StyleOrigin ownOrigin;

    /**
     * Gives the node the look of this frame. Called after CSS and layout.
     */
    public void paint() {
        if (veiled) {
            // The node may have got a clip of its own since.
            cover();
        }
        if (!moving || node.opacityProperty().isBound()) {
            return;
        }
        double factor = presence <= 0.0 ? 0.0 : pose.opacity();
        if (!painted && factor >= 1.0) {
            return;
        }
        if (painted && node.getOpacity() == paintedOpacity && paintedOpacity == ownOpacity * factor) {
            return;
        }
        giveBackOpacity();
        ownOpacity = node.getOpacity();
        ownOrigin = opacity().getStyleOrigin();
        paintedOpacity = ownOpacity * factor;
        painted = true;
        PAINTED.add(this);
        node.setOpacity(paintedOpacity);
        // A rule that is taken away before the next frame resets only values that are its own.
        opacity().applyStyle(ownOrigin, paintedOpacity);
    }

    /**
     * Gives the node its own opacity back, until the next {@link #paint()}.
     */
    public void giveBackOpacity() {
        // Any other value was written by someone else in the meantime and stays.
        if (painted && !node.opacityProperty().isBound() && node.getOpacity() == paintedOpacity) {
            // Setting the value first ends a transition that a style sheet may have started.
            node.setOpacity(ownOpacity);
            opacity().applyStyle(ownOrigin, ownOpacity);
        }
        painted = false;
        PAINTED.remove(this);
    }

    @SuppressWarnings("unchecked")
    private StyleableProperty<Number> opacity() {
        return (StyleableProperty<Number>) node.opacityProperty();
    }
}
