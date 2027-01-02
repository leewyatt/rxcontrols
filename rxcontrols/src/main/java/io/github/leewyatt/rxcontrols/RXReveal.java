package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.reveal.NodeSight;
import io.github.leewyatt.rxcontrols.internal.reveal.RevealItem;
import io.github.leewyatt.rxcontrols.utils.RXMath;
import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import javafx.beans.InvalidationListener;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.value.ChangeListener;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Shows and hides nodes that are already in the scene graph with a short motion: they rise
 * and fade in one after the other, and go the other way when they are hidden. The nodes
 * stay where they are; no container has to be replaced.
 *
 * <pre>{@code
 * new RXReveal(row.getChildren());
 * }</pre>
 *
 * <p>That is enough for nodes that enter the first time they come into view: when the page
 * opens, or when they are scrolled to. The {@linkplain #showTriggerProperty() trigger}
 * decides whether they do so again, leave as well, or move only by command:
 *
 * <pre>{@code
 * RXReveal details = new RXReveal(detailsCard);
 * details.setShowTrigger(RXReveal.ShowTrigger.MANUAL);
 * button.setOnAction(event -> details.toggle());
 * }</pre>
 *
 * <p>A command that arrives on the way turns the nodes round from the picture of the
 * moment. Nodes that were still waiting for their turn stay where they are, and nodes at
 * rest follow in order.
 *
 * <p><b>Hidden nodes.</b> A hidden node is invisible but keeps its place in the layout: it
 * cannot be clicked and Tab passes over it. If the focus is inside a node that is hidden,
 * JavaFX moves it to the next node that takes it, which may scroll the page; move the focus
 * first if it should go elsewhere. To give the place away as well, bind {@code managed} of
 * the node to its {@code visible} property.
 *
 * <p><b>The nodes stay yours.</b> On the way the opacity of a node is multiplied and one
 * transform is added to its {@linkplain Node#getTransforms() list}. A node that waits to
 * come into view or for its page has a clip that shows nothing; if it has a clip of its
 * own, that one stays and has such a clip itself. All of this is gone when the node has
 * arrived. Translation, scale, rotation, style sheets and layout animations of the node
 * keep working meanwhile. A node whose opacity is bound moves without fading, and one
 * whose clip is bound to {@code null} can be seen while it waits. The visibility of a node
 * is set by this class and must not be bound; a node that the application makes invisible
 * on the way or while it waits stays invisible. A node belongs to one {@code RXReveal} at a
 * time: adding it to another takes it out of the first.
 *
 * <p>Use this class on the JavaFX Application Thread.
 */
public final class RXReveal {

    // ==================== Constants ====================

    /** Default {@link #enterFromProperty() start of an entrance}: 16 pixels below, transparent. */
    public static final Pose DEFAULT_ENTER_FROM = Pose.below(16.0);

    /** Default {@link #enterDurationProperty() duration} of the entrance of one node. */
    public static final Duration DEFAULT_ENTER_DURATION = Duration.millis(350.0);

    /** Default {@link #enterDelayProperty() delay} before the first node enters: none. */
    public static final Duration DEFAULT_ENTER_DELAY = Duration.ZERO;

    /** Default {@link #exitDurationProperty() duration} of the exit of one node. */
    public static final Duration DEFAULT_EXIT_DURATION = Duration.millis(250.0);

    /** Default {@link #staggerDelayProperty() delay} between the starts of two nodes. */
    public static final Duration DEFAULT_STAGGER_DELAY = Duration.millis(60.0);

    /** Default {@link #showTriggerProperty() trigger}: each node enters once, when it comes into view. */
    public static final ShowTrigger DEFAULT_SHOW_TRIGGER = ShowTrigger.ONCE_IN_VIEW;

    /** Default {@link #viewThresholdProperty() part of a node} that has to be in view. */
    public static final double DEFAULT_VIEW_THRESHOLD = 0.3;

    private static final Object OWNER_KEY = new Object();
    private static final double NANOS_PER_MILLI = 1_000_000.0;

    // A slow frame must not swallow the start of a motion.
    private static final double LONGEST_STEP = 50.0;

    // However many nodes there are, the last one starts after this many delays.
    private static final int LONGEST_STAGGER = 8;

    // A node leaves the view later than it enters, or it would flicker at the edge. Both are
    // parts of the threshold; rounded positions may keep a little of a node out of view.
    private static final double ENTER_RATIO = 0.99;
    private static final double LEAVE_RATIO = 0.6;

    // ==================== State ====================

    private List<RevealItem> items = List.of();

    // playEntrance() has been called and no node has started yet: with commands only they wait
    // until they are on display, with a view trigger until the first ones come into view.
    private boolean entrancePending;

    // The end the last command still has to report, or null.
    private Boolean commandedEnd;

    // The nodes it waits for. Each drops out when it comes to rest for the first time: what a
    // view trigger does with it from then on is not part of the command.
    private final List<RevealItem> awaited = new ArrayList<>();

    private final InvalidationListener nodeSceneListener = observable -> onNodeSceneChanged();
    private final Runnable pulseListener = this::onLayoutDone;
    // A node without a style for its focus can get it without a pulse.
    private final ChangeListener<Node> focusListener =
            (observable, before, focused) -> Platform.requestNextPulse();
    private Scene pulseScene;

    private final AnimationTimer timer = new AnimationTimer() {
        @Override
        public void handle(long now) {
            onFrame(now);
        }
    };
    private boolean running;
    private long lastFrame;

    // ==================== Constructors ====================

    /**
     * Creates an instance without nodes.
     */
    public RXReveal() {
        nodes.addListener((ListChangeListener<Node>) change -> syncNodes());
    }

    /**
     * Creates an instance for the given nodes, in this order.
     *
     * @param nodes the nodes
     * @throws NullPointerException if a node is {@code null}
     */
    public RXReveal(Node... nodes) {
        this(Arrays.asList(nodes));
    }

    /**
     * Creates an instance for the given nodes, in this order. The nodes are copied: later
     * changes to the collection have no effect.
     *
     * @param nodes the nodes, such as the children of a pane
     * @throws NullPointerException if a node is {@code null}
     */
    public RXReveal(Collection<? extends Node> nodes) {
        this();
        this.nodes.addAll(nodes);
    }

    // ==================== Nodes ====================

    private final ObservableList<Node> nodes = new NonNullObservableList<>("node");

    /**
     * Returns the nodes, in the order in which they enter. A node that is listed twice
     * counts once. Nodes that are added while the others are hidden are hidden too; nodes
     * that are removed are released as the last command wants them, shown or hidden. Nodes
     * in different scenes need an instance each.
     *
     * @return the modifiable list; it does not accept {@code null}
     */
    public ObservableList<Node> getNodes() {
        return nodes;
    }

    private void syncNodes() {
        boolean first = items.isEmpty() && !commanded;
        Map<Node, RevealItem> before = new IdentityHashMap<>();
        items.forEach(item -> before.put(item.node(), item));
        Map<Node, RevealItem> after = new LinkedHashMap<>();
        List<RevealItem> added = new ArrayList<>();
        for (Node node : nodes) {
            if (!after.containsKey(node)) {
                RevealItem item = before.remove(node);
                if (item == null) {
                    item = new RevealItem(node);
                    added.add(item);
                }
                after.put(node, item);
            }
        }
        items = List.copyOf(after.values());
        before.values().forEach(this::release);
        added.forEach(this::adopt);
        if (first && !items.isEmpty()) {
            showing.set(items.stream().anyMatch(item -> item.node().isVisible()));
        } else if (!isShowing()) {
            added.forEach(RevealItem::hide);
        } else if (entrancePending && !isByView()) {
            added.forEach(RevealItem::veil);
        }
        if (items.isEmpty()) {
            commandedEnd = null;
        }
        updateFromOutside();
    }

    private void adopt(RevealItem item) {
        Node node = item.node();
        if (node.getProperties().get(OWNER_KEY) instanceof RXReveal owner) {
            // In one change: with only its hidden nodes left, the owner would report the end
            // of an exit that is taken over.
            owner.nodes.removeAll(nodes);
        }
        node.getProperties().put(OWNER_KEY, this);
        node.sceneProperty().addListener(nodeSceneListener);
        item.refresh();
        item.setArmed(isByView());
    }

    private void release(RevealItem item) {
        item.node().sceneProperty().removeListener(nodeSceneListener);
        item.node().getProperties().remove(OWNER_KEY, this);
        item.finish();
    }

    // ==================== Showing ====================

    private final ReadOnlyBooleanWrapper showing = new ReadOnlyBooleanWrapper(this, "showing", true);
    private boolean commanded;

    /**
     * Whether the nodes are to be shown, as the last command says. It changes when the
     * command is given, not when the motion ends, and a {@link #showTriggerProperty() view
     * trigger} does not change it. Before the first command it is {@code true} if one of
     * the nodes is visible.
     *
     * @return the read-only showing property
     */
    public ReadOnlyBooleanProperty showingProperty() {
        return showing.getReadOnlyProperty();
    }

    /**
     * Returns whether the nodes are to be shown.
     *
     * @return {@code true} unless the nodes are hidden or on their way out
     */
    public boolean isShowing() {
        return showing.get();
    }

    // ==================== Commands ====================

    /**
     * Shows the hidden nodes one after the other. Nodes on their way out turn round at
     * once. Nodes that are shown or on their way in are left alone.
     *
     * <p>Nodes in view go first; those that are scrolled out of view start with the last of
     * them. Nodes that are not on display in a window are shown at once.
     */
    public void show() {
        // Nodes that wait for their page are on their way in already.
        if (!entrancePending || isByView() && isOnDisplay()) {
            command(true);
        }
    }

    /**
     * Hides the nodes one after the other. Nodes on their way in turn round at once.
     *
     * <p>Nodes in view go first; those that are scrolled out of view start with the last of
     * them. Nodes that are not on display in a window are hidden at once. A
     * {@link #showTriggerProperty() view trigger} rests until the next {@link #show()} or
     * {@link #playEntrance()}.
     */
    public void hide() {
        entrancePending = false;
        command(false);
    }

    /**
     * Hides the nodes if they are {@link #showingProperty() showing}, shows them otherwise.
     */
    public void toggle() {
        if (isShowing()) {
            hide();
        } else {
            show();
        }
    }

    /**
     * Plays the entrance again, from the start, whether the nodes are shown or not. While
     * the nodes are not on display, it waits until they are; call it whenever a page is
     * about to be shown.
     *
     * <p>With a {@link #showTriggerProperty() view trigger}, nodes in view enter now and the
     * others when they come into view.
     */
    public void playEntrance() {
        commanded = true;
        entrancePending = isAnimated() && enterMillis() > 0.0 && !items.isEmpty();
        if (entrancePending) {
            for (RevealItem item : items) {
                item.veil();
                item.setArmed(isByView());
                item.setInView(false);
            }
        } else {
            items.forEach(RevealItem::show);
        }
        commandedEnd = Boolean.TRUE;
        awaited.clear();
        showing.set(true);
        updateFromOutside();
    }

    /**
     * Releases all nodes. Each is left as the last command wants it, shown or hidden, with
     * everything of its own back in place, and no handler is called. The same as clearing
     * the {@link #getNodes() list}.
     */
    public void dispose() {
        nodes.clear();
    }

    private void command(boolean show) {
        commanded = true;
        items.forEach(RevealItem::refresh);
        boolean changed = startWave(items, show, true);
        // Also without nodes, so that an application can go on when the event comes.
        if (changed || show != isShowing()) {
            entrancePending = false;
            commandedEnd = show;
            awaited.clear();
            awaited.addAll(items);
        }
        if (changed && show) {
            disarmInSight();
        }
        showing.set(show);
        update();
    }

    // ==================== Motion ====================

    // Returns whether there was anything to do.
    private boolean startWave(List<RevealItem> chosen, boolean show, boolean invisibleAtEnd) {
        if (chosen.isEmpty()) {
            return false;
        }
        List<RevealItem> wave = new ArrayList<>();
        Set<RevealItem> queue = new HashSet<>();
        boolean changed = false;
        boolean animates = isAnimated() && (show ? enterMillis() : exitMillis()) > 0.0;
        for (RevealItem item : chosen) {
            if (item.isBoundFor(show)) {
                continue;
            }
            changed = true;
            if (animates && !item.looksLike(show) && NodeSight.isOnDisplay(item.node())) {
                wave.add(item);
                if (item.looksLike(!show)) {
                    queue.add(item);
                }
            } else if (show) {
                item.show();
            } else if (invisibleAtEnd) {
                item.hide();
            } else {
                item.veil();
            }
        }
        if (!show && isExitReversed()) {
            Collections.reverse(wave);
        }
        // Those at rest follow the ones that turn round, if there are any.
        int turn = queue.size() < wave.size() ? 1 : 0;
        // A pause would tear a group apart of which some nodes are already moving.
        double start = show && turn == 0 ? millis(getEnterDelay(), DEFAULT_ENTER_DELAY) : 0.0;
        // Nobody should wait for nodes that are scrolled out of view. If all are, the page is
        // most likely sliding in.
        if (queue.stream().anyMatch(item -> NodeSight.visiblePart(item.node()) > 0.0)) {
            queue.removeIf(item -> NodeSight.visiblePart(item.node()) <= 0.0);
        }
        int last = Math.max(0, turn + queue.size() - 1);
        double gap = millis(getStaggerDelay(), DEFAULT_STAGGER_DELAY)
                * Math.min(1.0, (double) LONGEST_STAGGER / Math.max(1, last));
        for (RevealItem item : wave) {
            double wait = 0.0;
            if (queue.contains(item)) {
                wait = start + gap * turn++;
            } else if (item.looksLike(!show)) {
                wait = start + gap * last;
            }
            if (show) {
                item.enter(enterFromOrDefault(), enterMillis(), wait);
            } else {
                item.exit(getExitTo() == null ? enterFromOrDefault() : getExitTo(), exitMillis(), wait, invisibleAtEnd);
            }
        }
        return changed;
    }

    private void onFrame(long now) {
        // A timer that another one stops is still called once in the same frame.
        if (!running) {
            return;
        }
        double step = RXMath.clamp((now - lastFrame) / NANOS_PER_MILLI, 0.0, LONGEST_STEP);
        lastFrame = now;
        // All of them before the first one arrives: an arrival takes the opacity off every node
        // that still has it and puts it back on, which adds up when many arrive together.
        items.forEach(RevealItem::giveBackOpacity);
        items.forEach(item -> item.advance(step));
        update();
    }

    // A window in which nothing happens has no pulse that would notice the change.
    private void updateFromOutside() {
        update();
        if (pulseScene != null) {
            Platform.requestNextPulse();
        }
    }

    private void update() {
        boolean moving = items.stream().anyMatch(RevealItem::isMoving);
        if (moving != running) {
            running = moving;
            if (moving) {
                lastFrame = System.nanoTime();
                timer.start();
            } else {
                timer.stop();
            }
        }
        entrancePending &= !items.isEmpty();
        updatePulseListener();
        awaited.removeIf(item -> !item.isMoving());
        if (awaited.isEmpty() && !entrancePending && commandedEnd != null) {
            EventHandler<ActionEvent> handler = commandedEnd ? getOnShown() : getOnHidden();
            commandedEnd = null;
            if (handler != null) {
                handler.handle(new ActionEvent(this, null));
            }
        }
    }

    // ==================== After layout ====================

    // No frame is left that could see a node out of view once it has left the scene.
    private void onNodeSceneChanged() {
        for (RevealItem item : items) {
            if (item.node().getScene() == null) {
                item.setInView(false);
                item.setArmed(item.isArmed() || entersAgain());
            }
        }
        updatePulseListener();
    }

    private boolean entersAgain() {
        ShowTrigger trigger = triggerOrDefault();
        return trigger == ShowTrigger.EACH_TIME_IN_VIEW || trigger == ShowTrigger.WHILE_IN_VIEW;
    }

    private void updatePulseListener() {
        Scene scene = null;
        if (running || entrancePending || isWatchingView()) {
            for (RevealItem item : items) {
                if (item.node().getScene() != null) {
                    scene = item.node().getScene();
                    break;
                }
            }
        }
        if (scene == pulseScene) {
            return;
        }
        if (pulseScene != null) {
            pulseScene.removePostLayoutPulseListener(pulseListener);
            pulseScene.focusOwnerProperty().removeListener(focusListener);
        }
        pulseScene = scene;
        if (scene != null) {
            scene.addPostLayoutPulseListener(pulseListener);
            scene.focusOwnerProperty().addListener(focusListener);
        }
    }

    private void onLayoutDone() {
        if (entrancePending && !isByView() && isOnDisplay()) {
            entrancePending = false;
            // What the application has made invisible while the nodes waited stays so.
            items.stream().filter(item -> !item.node().isVisible()).forEach(RevealItem::finish);
            startWave(items.stream().filter(RevealItem::isVeiled).toList(), true, true);
            awaited.addAll(items);
            update();
        } else if (isWatchingView()) {
            followView();
            update();
        }
        items.forEach(RevealItem::paint);
    }

    private boolean isOnDisplay() {
        return items.stream().anyMatch(item -> NodeSight.isOnDisplay(item.node()));
    }

    private boolean isWatchingView() {
        ShowTrigger trigger = triggerOrDefault();
        return isByView() && isAnimated() && isShowing()
                && (trigger != ShowTrigger.ONCE_IN_VIEW || items.stream().anyMatch(RevealItem::isArmed));
    }

    private void followView() {
        ShowTrigger trigger = triggerOrDefault();
        double threshold = RXMath.clamp(getViewThreshold(), 0.0, 1.0);
        Node focusOwner = pulseScene.getFocusOwner();
        List<RevealItem> arriving = new ArrayList<>();
        List<RevealItem> leaving = new ArrayList<>();
        for (RevealItem item : items) {
            if (!item.node().isVisible()) {
                if (item.isVeiled()) {
                    item.finish();
                }
                continue;
            }
            // A node that has entered for good need not be measured again.
            if (trigger == ShowTrigger.ONCE_IN_VIEW && !item.isArmed() && !item.isVeiled()) {
                continue;
            }
            double sight = NodeSight.visiblePart(item.node());
            boolean inView = sight > 0.0 && (item.contains(focusOwner)
                    || (item.isInView() ? sight > threshold * LEAVE_RATIO : sight >= threshold * ENTER_RATIO));
            if (inView && !item.isInView() && item.isArmed()) {
                item.setArmed(false);
                if (!item.isMoving()) {
                    item.veil();
                }
                arriving.add(item);
            } else if (!inView && item.isInView() && sight > 0.0 && trigger == ShowTrigger.WHILE_IN_VIEW) {
                item.setArmed(true);
                leaving.add(item);
            } else if (sight <= 0.0 && entersAgain()) {
                item.setArmed(true);
                // Nobody sees the rest of the way, and back at the edge it has to be covered.
                item.finish();
            }
            item.setInView(inView);
            // Out of view a node keeps all its own values; it is only veiled at the edge.
            if (!item.isMoving() && !arriving.contains(item) && !leaving.contains(item)) {
                boolean atEdge = item.isArmed() && sight > 0.0;
                if (atEdge && !item.isVeiled()) {
                    item.veil();
                } else if (!atEdge && item.isVeiled()) {
                    item.finish();
                }
            }
        }
        if (entrancePending && !arriving.isEmpty()) {
            entrancePending = false;
            awaited.addAll(arriving);
        }
        startWave(arriving, true, false);
        startWave(leaving, false, false);
    }

    // What can be seen now has been shown by other means and needs no entrance.
    private void disarmInSight() {
        for (RevealItem item : items) {
            item.setInView(false);
            if (item.isArmed() && NodeSight.visiblePart(item.node()) > 0.0) {
                item.setArmed(false);
            }
        }
    }

    // ==================== Enter from ====================

    private final ObjectProperty<Pose> enterFrom = new SimpleObjectProperty<>(this, "enterFrom", DEFAULT_ENTER_FROM);

    /**
     * The pose from which a hidden node enters. Applies from the next command on.
     *
     * <p>Initial value: 16 pixels below and transparent. {@code null} uses the initial value.
     *
     * @return the enter-from property
     */
    public ObjectProperty<Pose> enterFromProperty() {
        return enterFrom;
    }

    /**
     * Returns the pose from which a hidden node enters.
     *
     * @return the pose, may be {@code null}
     */
    public Pose getEnterFrom() {
        return enterFrom.get();
    }

    /**
     * Sets the pose from which a hidden node enters.
     *
     * @param value the pose
     */
    public void setEnterFrom(Pose value) {
        enterFrom.set(value);
    }

    private Pose enterFromOrDefault() {
        Pose pose = getEnterFrom();
        return pose == null ? DEFAULT_ENTER_FROM : pose;
    }

    // ==================== Exit to ====================

    private final ObjectProperty<Pose> exitTo = new SimpleObjectProperty<>(this, "exitTo");

    /**
     * The pose to which a node goes before it is hidden. Applies from the next command on.
     *
     * <p>Initial value: {@code null}, which takes the node back to where it
     * {@linkplain #enterFromProperty() came from}.
     *
     * @return the exit-to property
     */
    public ObjectProperty<Pose> exitToProperty() {
        return exitTo;
    }

    /**
     * Returns the pose to which a node goes before it is hidden.
     *
     * @return the pose, or {@code null} for the way back
     */
    public Pose getExitTo() {
        return exitTo.get();
    }

    /**
     * Sets the pose to which a node goes before it is hidden.
     *
     * @param value the pose, or {@code null} for the way back
     */
    public void setExitTo(Pose value) {
        exitTo.set(value);
    }

    // ==================== Enter duration ====================

    private final ObjectProperty<Duration> enterDuration =
            new SimpleObjectProperty<>(this, "enterDuration", DEFAULT_ENTER_DURATION);

    /**
     * The time one node takes to enter. A node that turns round on the way takes the part
     * of it that is left. Zero shows the nodes at once.
     *
     * <p>Initial value: 350 milliseconds. {@code null}, an unknown or an indefinite duration
     * uses the initial value.
     *
     * @return the enter-duration property
     */
    public ObjectProperty<Duration> enterDurationProperty() {
        return enterDuration;
    }

    /**
     * Returns the time one node takes to enter.
     *
     * @return the duration, may be {@code null}
     */
    public Duration getEnterDuration() {
        return enterDuration.get();
    }

    /**
     * Sets the time one node takes to enter.
     *
     * @param value the duration
     */
    public void setEnterDuration(Duration value) {
        enterDuration.set(value);
    }

    private double enterMillis() {
        return millis(getEnterDuration(), DEFAULT_ENTER_DURATION);
    }

    private static double millis(Duration value, Duration fallback) {
        Duration used = value == null || value.isUnknown() || value.isIndefinite() ? fallback : value;
        return Math.max(0.0, used.toMillis());
    }

    // ==================== Enter delay ====================

    private final ObjectProperty<Duration> enterDelay =
            new SimpleObjectProperty<>(this, "enterDelay", DEFAULT_ENTER_DELAY);

    /**
     * The time before the first node starts to enter, for example to let the transition of
     * a page end first. The others follow with the {@linkplain #staggerDelayProperty()
     * delay between neighbors}.
     *
     * <p>Applies to every entrance, by command or by a {@link #showTriggerProperty() view
     * trigger}, and with a view trigger to each group of nodes that comes into view
     * together. There is no delay when nodes turn round on their way out, nor before an
     * exit.
     *
     * <p>Initial value: zero. {@code null}, an unknown or an indefinite duration uses the
     * initial value.
     *
     * @return the enter-delay property
     */
    public ObjectProperty<Duration> enterDelayProperty() {
        return enterDelay;
    }

    /**
     * Returns the time before the first node starts to enter.
     *
     * @return the delay, may be {@code null}
     */
    public Duration getEnterDelay() {
        return enterDelay.get();
    }

    /**
     * Sets the time before the first node starts to enter.
     *
     * @param value the delay
     */
    public void setEnterDelay(Duration value) {
        enterDelay.set(value);
    }

    // ==================== Exit duration ====================

    private final ObjectProperty<Duration> exitDuration =
            new SimpleObjectProperty<>(this, "exitDuration", DEFAULT_EXIT_DURATION);

    /**
     * The time one node takes to leave. Zero hides the nodes at once, for an effect that
     * only plays on the way in.
     *
     * <p>Initial value: 250 milliseconds. {@code null}, an unknown or an indefinite duration
     * uses the initial value.
     *
     * @return the exit-duration property
     */
    public ObjectProperty<Duration> exitDurationProperty() {
        return exitDuration;
    }

    /**
     * Returns the time one node takes to leave.
     *
     * @return the duration, may be {@code null}
     */
    public Duration getExitDuration() {
        return exitDuration.get();
    }

    /**
     * Sets the time one node takes to leave.
     *
     * @param value the duration
     */
    public void setExitDuration(Duration value) {
        exitDuration.set(value);
    }

    private double exitMillis() {
        return millis(getExitDuration(), DEFAULT_EXIT_DURATION);
    }

    // ==================== Stagger ====================

    private final ObjectProperty<Duration> staggerDelay =
            new SimpleObjectProperty<>(this, "staggerDelay", DEFAULT_STAGGER_DELAY);

    /**
     * The delay between the starts of two neighbors. Zero starts all nodes together. With
     * more than nine nodes the delay gets shorter, so that the last one never starts later
     * than eight delays after the first.
     *
     * <p>Initial value: 60 milliseconds. {@code null}, an unknown or an indefinite duration
     * uses the initial value.
     *
     * @return the stagger-delay property
     */
    public ObjectProperty<Duration> staggerDelayProperty() {
        return staggerDelay;
    }

    /**
     * Returns the delay between the starts of two neighbors.
     *
     * @return the delay, may be {@code null}
     */
    public Duration getStaggerDelay() {
        return staggerDelay.get();
    }

    /**
     * Sets the delay between the starts of two neighbors.
     *
     * @param value the delay
     */
    public void setStaggerDelay(Duration value) {
        staggerDelay.set(value);
    }

    private final BooleanProperty exitReversed = new SimpleBooleanProperty(this, "exitReversed", true);

    /**
     * Whether the last node leaves first. Nodes always enter in the order of the
     * {@link #getNodes() list}.
     *
     * <p>Initial value: {@code true}.
     *
     * @return the exit-reversed property
     */
    public BooleanProperty exitReversedProperty() {
        return exitReversed;
    }

    /**
     * Returns whether the last node leaves first.
     *
     * @return {@code true} if the exit runs backwards through the list
     */
    public boolean isExitReversed() {
        return exitReversed.get();
    }

    /**
     * Sets whether the last node leaves first.
     *
     * @param value {@code true} for an exit that runs backwards through the list
     */
    public void setExitReversed(boolean value) {
        exitReversed.set(value);
    }

    // ==================== Animated ====================

    private final BooleanProperty animated = new SimpleBooleanProperty(this, "animated", true) {
        @Override
        protected void invalidated() {
            if (get()) {
                disarmInSight();
            } else {
                entrancePending = false;
                items.forEach(RevealItem::finish);
            }
            updateFromOutside();
        }
    };

    /**
     * Whether the nodes move and fade. If not, commands take effect at once and a
     * {@link #showTriggerProperty() view trigger} leaves the nodes alone. Turning it off
     * ends a running motion where it was heading for.
     *
     * <p>Initial value: {@code true}. Bind it to the setting with which your application
     * reduces motion.
     *
     * @return the animated property
     */
    public BooleanProperty animatedProperty() {
        return animated;
    }

    /**
     * Returns whether the nodes move and fade.
     *
     * @return {@code true} if they do
     */
    public boolean isAnimated() {
        return animated.get();
    }

    /**
     * Sets whether the nodes move and fade.
     *
     * @param value {@code true} if they do
     */
    public void setAnimated(boolean value) {
        animated.set(value);
    }

    // ==================== Show trigger ====================

    private final ObjectProperty<ShowTrigger> showTrigger =
            new SimpleObjectProperty<>(this, "showTrigger", DEFAULT_SHOW_TRIGGER) {
                @Override
                protected void invalidated() {
                    boolean byView = isByView();
                    for (RevealItem item : items) {
                        item.setArmed(byView);
                        item.setInView(false);
                        boolean leftToView = !item.isBoundFor(true) && !item.isBoundFor(false);
                        if (!byView && !entrancePending && leftToView) {
                            item.finish();
                        }
                    }
                    updateFromOutside();
                }
            };

    /**
     * What makes the nodes enter besides the commands. With a view trigger, which is any but
     * {@link ShowTrigger#MANUAL}, every node enters when enough of it can be seen, in any
     * scroll pane, however deeply nested, and in the window. Nodes that come into view
     * together enter one after the other, and so do nodes that are on display already when
     * they are added.
     *
     * <p>Commands win: after {@link #hide()} the nodes stay hidden however the page is
     * scrolled, until {@link #show()} or {@link #playEntrance()}. Nodes that the
     * application has made invisible are left alone.
     *
     * <p>A node out of view keeps all its own values, and one that holds the focus counts as
     * in view. What counts is the place the layout gives a node, without the motion. A
     * {@link javafx.scene.Group} changes its size with the motion of its children: in one, only
     * {@link ShowTrigger#ONCE_IN_VIEW} and {@link ShowTrigger#MANUAL} are supported. In a
     * {@link javafx.scene.SubScene} the nodes are in view as soon as their page is on display.
     *
     * <p>Initial value: {@link ShowTrigger#ONCE_IN_VIEW}. {@code null} uses the initial value.
     *
     * @return the show-trigger property
     */
    public ObjectProperty<ShowTrigger> showTriggerProperty() {
        return showTrigger;
    }

    /**
     * Returns what makes the nodes enter besides the commands.
     *
     * @return the trigger, may be {@code null}
     */
    public ShowTrigger getShowTrigger() {
        return showTrigger.get();
    }

    /**
     * Sets what makes the nodes enter besides the commands.
     *
     * @param value the trigger
     */
    public void setShowTrigger(ShowTrigger value) {
        showTrigger.set(value);
    }

    private ShowTrigger triggerOrDefault() {
        ShowTrigger trigger = getShowTrigger();
        return trigger == null ? DEFAULT_SHOW_TRIGGER : trigger;
    }

    private boolean isByView() {
        return triggerOrDefault() != ShowTrigger.MANUAL;
    }

    // ==================== View threshold ====================

    private final DoubleProperty viewThreshold =
            new SimpleDoubleProperty(this, "viewThreshold", DEFAULT_VIEW_THRESHOLD) {
                @Override
                protected void invalidated() {
                    updateFromOutside();
                }
            };

    /**
     * The part of a node that has to be in view before it enters, from 0 to 1. A node that
     * is larger than the viewport is measured against the viewport. With
     * {@link ShowTrigger#WHILE_IN_VIEW} a node leaves when less than six tenths of this part
     * is left.
     *
     * <p>Initial value: 0.3. Values out of range are treated as the nearest bound.
     *
     * @return the view-threshold property
     */
    public DoubleProperty viewThresholdProperty() {
        return viewThreshold;
    }

    /**
     * Returns the part of a node that has to be in view before it enters.
     *
     * @return the part, from 0 to 1
     */
    public double getViewThreshold() {
        return viewThreshold.get();
    }

    /**
     * Sets the part of a node that has to be in view before it enters.
     *
     * @param value the part, from 0 to 1
     */
    public void setViewThreshold(double value) {
        viewThreshold.set(value);
    }

    // ==================== Handlers ====================

    private final ObjectProperty<EventHandler<ActionEvent>> onShown = new SimpleObjectProperty<>(this, "onShown");

    /**
     * Called when all nodes have arrived after {@link #show()} or {@link #playEntrance()};
     * before the command returns if there is nothing to animate. With a
     * {@link #showTriggerProperty() view trigger}, {@code playEntrance()} is reported once,
     * when the nodes that come into view first have arrived; entrances that the trigger plays
     * without a command are not reported. Nor is a command that is overtaken by the opposite
     * one. The source of the event is this object.
     *
     * @return the on-shown property
     */
    public ObjectProperty<EventHandler<ActionEvent>> onShownProperty() {
        return onShown;
    }

    /**
     * Returns the handler called when all nodes have arrived.
     *
     * @return the handler, or {@code null}
     */
    public EventHandler<ActionEvent> getOnShown() {
        return onShown.get();
    }

    /**
     * Sets the handler called when all nodes have arrived.
     *
     * @param value the handler, or {@code null}
     */
    public void setOnShown(EventHandler<ActionEvent> value) {
        onShown.set(value);
    }

    private final ObjectProperty<EventHandler<ActionEvent>> onHidden = new SimpleObjectProperty<>(this, "onHidden");

    /**
     * Called when all nodes are hidden after {@link #hide()}, for example to replace them;
     * before the command returns if there is nothing to animate. A command that is overtaken
     * by the opposite one is not reported. The source of the event is this object.
     *
     * <p>Like the handlers of an animation it must not wait for a dialog: use {@code show()}
     * there, not {@code showAndWait()}.
     *
     * @return the on-hidden property
     */
    public ObjectProperty<EventHandler<ActionEvent>> onHiddenProperty() {
        return onHidden;
    }

    /**
     * Returns the handler called when all nodes are hidden.
     *
     * @return the handler, or {@code null}
     */
    public EventHandler<ActionEvent> getOnHidden() {
        return onHidden.get();
    }

    /**
     * Sets the handler called when all nodes are hidden.
     *
     * @param value the handler, or {@code null}
     */
    public void setOnHidden(EventHandler<ActionEvent> value) {
        onHidden.set(value);
    }

    // ==================== ShowTrigger ====================

    /**
     * What makes the nodes of an {@link RXReveal} enter.
     */
    public enum ShowTrigger {

        /**
         * Only commands. For nodes that a button shows and hides.
         */
        MANUAL,

        /**
         * Each node enters the first time it comes into view and stays from then on. To play
         * the entrance again on a page that is kept, call {@link RXReveal#playEntrance()}.
         */
        ONCE_IN_VIEW,

        /**
         * Each node enters every time it comes into view. It does not play an exit, and is
         * ready for the next entrance once it is out of view completely or has left the
         * scene. For a window or popup that is closed and opened again, call
         * {@link RXReveal#playEntrance()}.
         */
        EACH_TIME_IN_VIEW,

        /**
         * Each node enters when it comes into view and leaves while the last part of it can
         * still be seen, at whichever edge that is.
         */
        WHILE_IN_VIEW
    }

    // ==================== Pose ====================

    /**
     * How a node differs from its usual look at the hidden end of a motion. All values are
     * relative: a node that is half transparent by itself stays so when it has arrived.
     *
     * @param opacity    the factor of the opacity, from 0 to 1
     * @param translateX the offset in the direction in which the node reads, in pixels
     * @param translateY the offset downwards, in pixels
     * @param scale      the factor of the size, around the center
     * @param rotate     the angle around the center, in degrees
     */
    public record Pose(double opacity, double translateX, double translateY, double scale, double rotate) {

        /** Transparent, in place. */
        public static final Pose FADE = offset(0.0, 0.0);

        /**
         * Returns a transparent pose at an offset.
         *
         * @param x the offset in the direction in which the node reads, in pixels
         * @param y the offset downwards, in pixels
         * @return the pose
         */
        public static Pose offset(double x, double y) {
            return new Pose(0.0, x, y, 1.0, 0.0);
        }

        /**
         * Returns a transparent pose below the place of the node.
         *
         * @param distance the distance in pixels
         * @return the pose
         */
        public static Pose below(double distance) {
            return offset(0.0, distance);
        }

        /**
         * Returns a transparent pose above the place of the node.
         *
         * @param distance the distance in pixels
         * @return the pose
         */
        public static Pose above(double distance) {
            return offset(0.0, -distance);
        }

        /**
         * Returns this pose with another opacity.
         *
         * @param opacity the factor of the opacity, from 0 to 1
         * @return the new pose
         */
        public Pose withOpacity(double opacity) {
            return new Pose(opacity, translateX, translateY, scale, rotate);
        }

        /**
         * Returns this pose with another scale.
         *
         * @param scale the factor of the size
         * @return the new pose
         */
        public Pose withScale(double scale) {
            return new Pose(opacity, translateX, translateY, scale, rotate);
        }

        /**
         * Returns this pose with another rotation.
         *
         * @param rotate the angle in degrees
         * @return the new pose
         */
        public Pose withRotate(double rotate) {
            return new Pose(opacity, translateX, translateY, scale, rotate);
        }
    }
}
