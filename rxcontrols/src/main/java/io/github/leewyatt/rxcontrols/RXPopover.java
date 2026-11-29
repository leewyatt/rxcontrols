package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXPopoverEvent;
import io.github.leewyatt.rxcontrols.internal.popup.RXPopupSupport;
import io.github.leewyatt.rxcontrols.internal.popup.RXPopupWidthMode;
import io.github.leewyatt.rxcontrols.utils.RXTreeShowingProperty;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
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
import javafx.collections.ObservableList;
import javafx.event.EventHandler;
import javafx.event.EventType;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.TextInputControl;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Background;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;
import javafx.scene.transform.Scale;
import javafx.util.Duration;

import java.util.Objects;

/**
 * A floating card anchored to a node that takes the keyboard focus while it is
 * open: filter panels, quick forms, color or emoji panels, confirmations. The
 * content is any node; the card draws the background, outline, corners and
 * shadow around it and clips it to the rounded card.
 *
 * <pre>{@code
 * RXPopover popover = new RXPopover(filterPanel);
 * button.setOnAction(e -> popover.toggle(button));
 * }</pre>
 *
 * <p>{@code RXPopover} is a plain object, not a {@code Node} and not a
 * {@code Window}: it cannot be added to a layout and cannot own other windows. A
 * nested popover is anchored to a node inside this one's content. It needs no
 * disposal; a hidden popover keeps no listener on the anchor or its window and is
 * collected like any other object once the application drops it.
 *
 * <h2>Opening and closing</h2>
 * {@link #show(Node)} opens the popover against an anchor; it does nothing when
 * the anchor is {@code null}, disabled, or not in a showing window.
 * {@link #toggle(Node)} closes an open popover and otherwise opens it. Showing on
 * a different anchor while open first closes the popover, firing
 * {@code onHidden} with {@link CloseReason#PROGRAMMATIC}, then opens it on the
 * new anchor, so {@code onShown} and {@code onHidden} always come in pairs.
 *
 * <p>The popover closes when:
 * <ul>
 *   <li>Escape is pressed and the content does not use it
 *       ({@link CloseReason#ESCAPE}). A drop-down list inside the content closes
 *       first; the next Escape closes the popover;</li>
 *   <li>the mouse is pressed outside the popover ({@link CloseReason#OUTSIDE}).
 *       The press still reaches whatever was clicked;</li>
 *   <li>{@link #hide()} is called, the popover is shown on another anchor, or
 *       the anchor is disabled ({@link CloseReason#PROGRAMMATIC});</li>
 *   <li>the anchor leaves the scene, is hidden (itself or an ancestor), or its
 *       window closes ({@link CloseReason#OWNER_DETACHED}).</li>
 * </ul>
 *
 * <p>A press on the anchor or inside it does not count as outside, so a trigger
 * button that is the anchor toggles the popover. If the trigger is outside the
 * anchor, the press closes the popover first and the trigger's action then opens
 * it again.
 *
 * <h2>Focus and keys</h2>
 * When the popover opens, the focus moves to the first visible, enabled,
 * focus-traversable node of the content, every time; to focus another node,
 * request it in {@code onShown}. Tab and Shift+Tab cycle inside the content.
 *
 * <p>While the focus is in the popover, keys the content does not use stay out of
 * the anchor's window: Enter does not fire its default button, Space does not
 * toggle the trigger, arrows do not move its focus, and letters do not land in
 * its text fields. Accelerators registered on the anchor's scene, menu shortcuts
 * included, still run when they use Ctrl, Alt or Cmd, or a function key; other
 * accelerators, such as a default button's Enter, do not. Content with nothing
 * focusable leaves the keys to the anchor's window.
 *
 * <p>After Escape, {@link #hide()} or a disabled anchor, the focus returns to the
 * anchor if the popover held it. After a press outside, it stays where the press
 * put it. Showing on another anchor does not return the focus to the previous
 * one.
 *
 * <p>In a text field with a {@code TextFormatter}, Escape first restores the
 * committed text; when there is nothing to restore, it closes the popover.
 *
 * <h2>Content</h2>
 * A node has only one parent at a time. If the application moves the content
 * node elsewhere, the popover shows an empty card and does not take the node
 * back. Do not use the root of a scene as the content.
 *
 * <h2>Styling</h2>
 * The card has the style class {@code rx-popover} ({@link #getStyleClass()}),
 * which carries the shadow and the entrance animation; its child
 * {@code .rx-popover > .container} carries the background, outline, corner radii
 * and padding, and clips the content to its outer corner radius. To draw the
 * popover entirely in the content node, clear the card for one popover:
 *
 * <pre>{@code
 * .my-popover {
 *     -fx-effect: null;
 * }
 * .my-popover > .container {
 *     -fx-background-color: transparent;
 *     -fx-padding: 0;
 * }
 * }</pre>
 *
 * <h2>Input method</h2>
 * Before JavaFX 24, text fields inside a popup window cannot compose text with
 * an input method (pinyin and other composed input); plain typing and
 * shortcuts work. This is a JavaFX defect (JDK-8288893), fixed in JavaFX 24.
 *
 * <p>Not thread-safe; use on the JavaFX Application Thread.
 */
public class RXPopover {

    /**
     * Why an {@link RXPopover} closed.
     */
    public enum CloseReason {
        /** The Escape key was pressed and the content did not use it. */
        ESCAPE,
        /** The mouse was pressed outside the popover while the anchor was still showing. */
        OUTSIDE,
        /** {@link RXPopover#hide()}, a show on another anchor, or the anchor was disabled. */
        PROGRAMMATIC,
        /** The anchor left the scene, was hidden (it or an ancestor), or its window closed. */
        OWNER_DETACHED
    }

    // ==================== Constants ====================

    private static final RXPlacement DEFAULT_PLACEMENT = RXPlacement.BOTTOM_START;
    private static final double DEFAULT_GAP = 4.0;
    private static final double ENTRANCE_START_SCALE = 0.95;
    private static final double ENTRANCE_START_OPACITY = 0.5;
    private static final Duration ENTRANCE_DURATION = Duration.millis(100);

    // ==================== Structure ====================

    // The shadow and the entrance live on the surface and the clip on the
    // container: an effect renders before the clip of the same node, so a shared
    // node would clip its own shadow away.
    private final StackPane container = new StackPane();
    private final StackPane surface = new StackPane(container);
    private final Rectangle contentClip = new Rectangle();
    private final Scale entranceScale = new Scale(1.0, 1.0);
    private final RXPopupSupport support = new RXPopupSupport(surface);

    // ==================== State ====================

    private final ReadOnlyBooleanWrapper showing = new ReadOnlyBooleanWrapper(this, "showing", false);
    private final InvalidationListener anchorDisabledListener = obs -> closeIfAnchorDisabled();
    private final EventHandler<KeyEvent> escapeHandler = this::onPopupEscape;
    private final EventHandler<KeyEvent> unchangedFieldEscapeFilter = this::onPopupEscapeInUnchangedField;
    private final EventHandler<KeyEvent> leakedKeyFilter = this::onKeyLeaked;
    private final ChangeListener<Boolean> windowShowingListener = (obs, wasShowing, nowShowing) -> {
        if (!nowShowing) {
            onWindowHidden();
        }
    };

    private Node anchor;
    private CloseReason pendingReason;
    private Scene popupScene;
    private Scene anchorScene;
    private boolean switchingAnchor;
    private Timeline entrance;

    // ==================== Constructors ====================

    /**
     * Creates a popover with no content.
     */
    public RXPopover() {
        surface.getStyleClass().add("rx-popover");
        surface.getTransforms().add(entranceScale);
        container.getStyleClass().add("container");
        container.setClip(contentClip);
        container.widthProperty().addListener(obs -> updateContentClip());
        container.heightProperty().addListener(obs -> updateContentClip());
        container.backgroundProperty().addListener(obs -> updateContentClip());
        support.setPopupStyleClass("rx-popover-popup");
        support.setWidthMode(RXPopupWidthMode.PREF_CONTENT);
        // Escape gets a close reason here, after the content had its chance.
        support.setHideOnEscape(false);
        applyPlacement();
    }

    /**
     * Creates a popover showing the given content.
     *
     * @param content the content node, or {@code null} for an empty card
     */
    public RXPopover(Node content) {
        this();
        setContent(content);
    }

    // ==================== Content ====================

    private final ObjectProperty<Node> content = new SimpleObjectProperty<>(this, "content") {
        @Override
        protected void invalidated() {
            Node node = get();
            if (node == null) {
                container.getChildren().clear();
            } else {
                container.getChildren().setAll(node);
            }
        }
    };

    /**
     * The node shown in the card. It can be replaced while the popover is open;
     * the popover then resizes and repositions. {@code null} shows an empty card.
     *
     * @return the content property
     */
    public final ObjectProperty<Node> contentProperty() {
        return content;
    }

    /**
     * Returns the content node.
     *
     * @return the content node, or {@code null}
     */
    public final Node getContent() {
        return content.get();
    }

    /**
     * Sets the content node.
     *
     * @param value the content node, or {@code null} for an empty card
     */
    public final void setContent(Node value) {
        content.set(value);
    }

    // ==================== Placement ====================

    private final ObjectProperty<RXPlacement> placement =
            new SimpleObjectProperty<>(this, "placement", DEFAULT_PLACEMENT) {
                @Override
                protected void invalidated() {
                    applyPlacement();
                }
            };

    /**
     * The preferred side of the anchor and the alignment along it. The popover
     * flips to the opposite side and shifts along the edge when it does not fit
     * on the screen. Initial value is {@code BOTTOM_START}; {@code null} is
     * treated as {@code BOTTOM_START}. A change while open repositions the
     * popover.
     *
     * @return the placement property
     */
    public final ObjectProperty<RXPlacement> placementProperty() {
        return placement;
    }

    /**
     * Returns the preferred placement.
     *
     * @return the placement, or {@code null}
     */
    public final RXPlacement getPlacement() {
        return placement.get();
    }

    /**
     * Sets the preferred placement.
     *
     * @param value the placement; {@code null} means {@code BOTTOM_START}
     */
    public final void setPlacement(RXPlacement value) {
        placement.set(value);
    }

    // ==================== Gap ====================

    private final DoubleProperty gap = new SimpleDoubleProperty(this, "gap", DEFAULT_GAP) {
        @Override
        protected void invalidated() {
            applyPlacement();
        }
    };

    /**
     * The distance in pixels between the anchor and the nearest visible edge of the
     * popover, on the side the popover opens. Initial value is {@code 4}. A
     * negative value makes the popover overlap the anchor. A change while open
     * repositions the popover.
     *
     * @return the gap property
     */
    public final DoubleProperty gapProperty() {
        return gap;
    }

    /**
     * Returns the gap between the anchor and the popover.
     *
     * @return the gap in pixels
     */
    public final double getGap() {
        return gap.get();
    }

    /**
     * Sets the gap between the anchor and the popover.
     *
     * @param value the gap in pixels
     */
    public final void setGap(double value) {
        gap.set(value);
    }

    // ==================== Animated ====================

    private final BooleanProperty animated = new SimpleBooleanProperty(this, "animated", true);

    /**
     * Whether the card grows and fades in when the popover opens. There is no
     * closing animation. Initial value is {@code true}; read on each open.
     *
     * @return the animated property
     */
    public final BooleanProperty animatedProperty() {
        return animated;
    }

    /**
     * Returns whether the opening animation plays.
     *
     * @return {@code true} if the popover animates on open
     */
    public final boolean isAnimated() {
        return animated.get();
    }

    /**
     * Sets whether the opening animation plays.
     *
     * @param value {@code true} to animate on open
     */
    public final void setAnimated(boolean value) {
        animated.set(value);
    }

    // ==================== Show / hide ====================

    /**
     * Opens the popover against the anchor. Does nothing when the anchor is
     * {@code null}, disabled, or not in a showing window, or when the popover is
     * already open on this anchor. When it is open on another anchor, it first
     * closes ({@link CloseReason#PROGRAMMATIC}) and then opens on this one.
     *
     * @param anchor the node to anchor to
     */
    public void show(Node anchor) {
        if (!canShowOn(anchor)) {
            return;
        }
        if (showing.get()) {
            if (anchor == this.anchor) {
                return;
            }
            // The user is now working with the new anchor: handing the focus back to
            // the old one would pull it away from there.
            switchingAnchor = true;
            try {
                close(CloseReason.PROGRAMMATIC);
            } finally {
                switchingAnchor = false;
            }
            // An onHidden handler may have opened the popover again; its call wins.
            if (showing.get() || !canShowOn(anchor)) {
                return;
            }
        }
        open(anchor);
    }

    /**
     * Closes the popover if it is open, and otherwise opens it against the anchor.
     *
     * @param anchor the node to anchor to when opening
     */
    public void toggle(Node anchor) {
        if (showing.get()) {
            hide();
        } else {
            show(anchor);
        }
    }

    /**
     * Closes the popover with {@link CloseReason#PROGRAMMATIC}. Does nothing when
     * it is not open.
     */
    public void hide() {
        close(CloseReason.PROGRAMMATIC);
    }

    /**
     * Whether the popover is open. It turns {@code true} once the popover is on
     * the screen, before {@code onShown}, and {@code false} before
     * {@code onHidden}.
     *
     * @return the read-only showing property
     */
    public final ReadOnlyBooleanProperty showingProperty() {
        return showing.getReadOnlyProperty();
    }

    /**
     * Returns whether the popover is open.
     *
     * @return {@code true} if open
     */
    public final boolean isShowing() {
        return showing.get();
    }

    /**
     * Returns the node the popover is anchored to while it is open. Inside
     * {@code onHidden} this is already {@code null}; use
     * {@link RXPopoverEvent#getAnchor()} there.
     *
     * @return the current anchor, or {@code null} when not open
     */
    public final Node getAnchor() {
        return anchor;
    }

    // ==================== Lifecycle callbacks ====================

    private final ObjectProperty<EventHandler<RXPopoverEvent>> onShown =
            new SimpleObjectProperty<>(this, "onShown");

    /**
     * Handler called once the popover is open. {@link #isShowing()} is already
     * {@code true}.
     *
     * @return the on-shown property
     */
    public final ObjectProperty<EventHandler<RXPopoverEvent>> onShownProperty() {
        return onShown;
    }

    /**
     * Returns the on-shown handler.
     *
     * @return the handler, or {@code null}
     */
    public final EventHandler<RXPopoverEvent> getOnShown() {
        return onShown.get();
    }

    /**
     * Sets the on-shown handler.
     *
     * @param value the handler, or {@code null}
     */
    public final void setOnShown(EventHandler<RXPopoverEvent> value) {
        onShown.set(value);
    }

    private final ObjectProperty<EventHandler<RXPopoverEvent>> onHidden =
            new SimpleObjectProperty<>(this, "onHidden");

    /**
     * Handler called once the popover has closed, with the
     * {@link RXPopoverEvent#getReason() reason} and the anchor it was open on.
     * {@link #isShowing()} is already {@code false} and {@link #getAnchor()}
     * {@code null}.
     *
     * @return the on-hidden property
     */
    public final ObjectProperty<EventHandler<RXPopoverEvent>> onHiddenProperty() {
        return onHidden;
    }

    /**
     * Returns the on-hidden handler.
     *
     * @return the handler, or {@code null}
     */
    public final EventHandler<RXPopoverEvent> getOnHidden() {
        return onHidden.get();
    }

    /**
     * Sets the on-hidden handler.
     *
     * @param value the handler, or {@code null}
     */
    public final void setOnHidden(EventHandler<RXPopoverEvent> value) {
        onHidden.set(value);
    }

    // ==================== Style ====================

    /**
     * Returns the style classes of the card. Initially {@code rx-popover}.
     *
     * @return the modifiable style class list
     */
    public final ObservableList<String> getStyleClass() {
        return surface.getStyleClass();
    }

    // ==================== Open / close ====================

    private void open(Node newAnchor) {
        anchor = newAnchor;
        support.show(newAnchor);
        if (!support.isShowing()) {
            // Nothing was announced; only drop what the support bound to the anchor.
            support.setAnchor(null);
            anchor = null;
            return;
        }
        if (popupScene == null) {
            // The popup window and its scene live as long as this popover.
            popupScene = surface.getScene();
            popupScene.addEventFilter(KeyEvent.KEY_PRESSED, unchangedFieldEscapeFilter);
            popupScene.addEventHandler(KeyEvent.KEY_PRESSED, escapeHandler);
            popupScene.getWindow().showingProperty().addListener(windowShowingListener);
        }
        newAnchor.disabledProperty().addListener(anchorDisabledListener);
        anchorScene = newAnchor.getScene();
        anchorScene.addEventFilter(KeyEvent.ANY, leakedKeyFilter);
        showing.set(true);
        playEntrance();
        // Synchronously: the window has done its CSS and layout, and a later focus
        // request would override the one an onShown handler makes.
        Node first = firstFocusTarget(getContent());
        if (first != null) {
            first.requestFocus();
        }
        fire(getOnShown(), RXPopoverEvent.POPOVER_SHOWN, newAnchor, null);
    }

    private void close(CloseReason reason) {
        if (!showing.get()) {
            return;
        }
        pendingReason = reason;
        support.hide();
    }

    // Every close path (hide, Escape, outside press, anchor gone) ends here. It
    // runs once the window is fully hidden: WINDOW_HIDDEN, which drives the
    // support's own hidden callback, comes before JavaFX releases the window's
    // scene, and showing the window again from there breaks it. From here an
    // onHidden or showing listener can open the popover again.
    private void onWindowHidden() {
        if (!showing.get()) {
            return;
        }
        Node closedAnchor = anchor;
        CloseReason pending = pendingReason;
        pendingReason = null;
        stopEntrance();
        closedAnchor.disabledProperty().removeListener(anchorDisabledListener);
        if (anchorScene != null) {
            anchorScene.removeEventFilter(KeyEvent.ANY, leakedKeyFilter);
            anchorScene = null;
        }
        // Without an explicit reason the support auto-hid: a hidden anchor is still
        // in its scene, so "still in a showing window" is not enough to call it OUTSIDE.
        CloseReason reason;
        if (pending != null) {
            reason = pending;
        } else if (RXTreeShowingProperty.isTreeShowing(closedAnchor)) {
            reason = CloseReason.OUTSIDE;
        } else {
            reason = CloseReason.OWNER_DETACHED;
        }
        // The support is no longer showing, so this only drops its anchor listeners.
        support.setAnchor(null);
        anchor = null;
        // The focus goes back only when the popover held it at the moment it closed:
        // content with nothing focusable never took it, and the popup scene keeps the
        // node of an earlier open without a fresh focus change, so a flag set on
        // focus changes would be stale. An outside press has put the focus where the
        // user pressed, and a detached anchor cannot take it.
        boolean returnFocus = popupScene.getFocusOwner() != null && !switchingAnchor
                && (reason == CloseReason.ESCAPE || reason == CloseReason.PROGRAMMATIC);
        showing.set(false);
        // A showing listener may have opened the popover again; the focus stays there.
        if (returnFocus && !showing.get()) {
            closedAnchor.requestFocus();
        }
        fire(getOnHidden(), RXPopoverEvent.POPOVER_HIDDEN, closedAnchor, reason);
    }

    private void onPopupEscape(KeyEvent event) {
        if (event.getCode() == KeyCode.ESCAPE && showing.get()) {
            event.consume();
            close(CloseReason.ESCAPE);
        }
    }

    // A text field with a TextFormatter consumes every Escape, whether or not it
    // has an edit to revert, so the popover could never close from it. Close
    // before it when there is nothing to revert; otherwise let it revert first.
    private void onPopupEscapeInUnchangedField(KeyEvent event) {
        if (event.getCode() == KeyCode.ESCAPE && showing.get() && nothingToRevert(popupScene.getFocusOwner())) {
            event.consume();
            close(CloseReason.ESCAPE);
        }
    }

    // Keys the popup did not use come back to the anchor's window, where Enter
    // fires the default button, Space the trigger, arrows move the focus and
    // letters land in a text field. Stop them while the popover holds the focus;
    // application shortcuts still run, and Escape belongs to the popup.
    private void onKeyLeaked(KeyEvent event) {
        if (popupScene == null || popupScene.getFocusOwner() == null || event.getCode() == KeyCode.ESCAPE) {
            return;
        }
        if (event.getEventType() == KeyEvent.KEY_PRESSED && isApplicationShortcut(event)) {
            return;
        }
        event.consume();
    }

    // A default or cancel button registers plain Enter / Escape as a scene
    // accelerator, so "registered" alone would let Enter fire the default button.
    // Only presses with Ctrl, Alt or Meta, and function keys, count as shortcuts.
    private boolean isApplicationShortcut(KeyEvent event) {
        boolean modified = event.isControlDown() || event.isAltDown() || event.isMetaDown();
        if (!modified && !event.getCode().isFunctionKey()) {
            return false;
        }
        for (KeyCombination accelerator : anchorScene.getAccelerators().keySet()) {
            if (accelerator.match(event)) {
                return true;
            }
        }
        return false;
    }

    private static boolean nothingToRevert(Node node) {
        if (!(node instanceof TextInputControl)) {
            return false;
        }
        TextInputControl field = (TextInputControl) node;
        TextFormatter<?> formatter = field.getTextFormatter();
        if (formatter == null) {
            return false;
        }
        return formatter.getValueConverter() == null || Objects.equals(committedText(formatter), field.getText());
    }

    private static <V> String committedText(TextFormatter<V> formatter) {
        return formatter.getValueConverter().toString(formatter.getValue());
    }

    // The first visible, enabled, focus-traversable node in tree order.
    private static Node firstFocusTarget(Node node) {
        if (node == null || !node.isVisible() || node.isDisabled()) {
            return null;
        }
        if (node.isFocusTraversable()) {
            return node;
        }
        if (node instanceof Parent) {
            for (Node child : ((Parent) node).getChildrenUnmodifiable()) {
                Node found = firstFocusTarget(child);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private void closeIfAnchorDisabled() {
        if (showing.get() && anchor != null && anchor.isDisabled()) {
            close(CloseReason.PROGRAMMATIC);
        }
    }

    private static boolean canShowOn(Node node) {
        return node != null
                && !node.isDisabled()
                && node.getScene() != null
                && node.getScene().getWindow() != null
                && node.getScene().getWindow().isShowing();
    }

    private void fire(EventHandler<RXPopoverEvent> handler, EventType<RXPopoverEvent> type, Node eventAnchor,
                      CloseReason reason) {
        if (handler != null) {
            handler.handle(new RXPopoverEvent(type, eventAnchor, reason));
        }
    }

    // ==================== Placement and clip ====================

    private void applyPlacement() {
        RXPlacement value = getPlacement() == null ? DEFAULT_PLACEMENT : getPlacement();
        support.setPlacement(value);
        // The support's offset is (nudge, gap) for the vertical family and
        // (gap, nudge) for the side family; flips keep it pointing away from the anchor.
        if (value.isVertical()) {
            support.setOffset(0.0, getGap());
        } else {
            support.setOffset(getGap(), 0.0);
        }
    }

    // The clip follows the card's outer corners, so CSS that changes the radius
    // reshapes the clip too, and nothing in the content paints outside the card.
    private void updateContentClip() {
        double width = container.getWidth();
        double height = container.getHeight();
        double radiusX = 0.0;
        double radiusY = 0.0;
        Background background = container.getBackground();
        if (background != null && !background.getFills().isEmpty()) {
            CornerRadii radii = background.getFills().get(0).getRadii();
            radiusX = radii.getTopLeftHorizontalRadius();
            radiusY = radii.getTopLeftVerticalRadius();
            if (radii.isTopLeftHorizontalRadiusAsPercentage()) {
                radiusX *= width;
            }
            if (radii.isTopLeftVerticalRadiusAsPercentage()) {
                radiusY *= height;
            }
        }
        contentClip.setWidth(width);
        contentClip.setHeight(height);
        contentClip.setArcWidth(2.0 * radiusX);
        contentClip.setArcHeight(2.0 * radiusY);
    }

    // ==================== Entrance animation ====================

    // Grows the card from the point nearest the anchor while fading it in. The
    // pivot comes from the resolved geometry, so it is right for every placement,
    // flip, screen clamp and orientation.
    private void playEntrance() {
        // Also the reset for the skipped path: the card never keeps a half-grown,
        // half-faded pose from an earlier open.
        stopEntrance();
        if (!isAnimated()) {
            return;
        }
        entranceScale.setPivotX(support.getPivotX());
        entranceScale.setPivotY(support.getPivotY());
        // The window is already on the screen; set the first pose now, since the
        // timeline reaches it only on the next pulse.
        entranceScale.setX(ENTRANCE_START_SCALE);
        entranceScale.setY(ENTRANCE_START_SCALE);
        surface.setOpacity(ENTRANCE_START_OPACITY);
        Interpolator interpolator = Interpolator.EASE_OUT;
        entrance = new Timeline(
                new KeyFrame(Duration.ZERO,
                        new KeyValue(entranceScale.xProperty(), ENTRANCE_START_SCALE, interpolator),
                        new KeyValue(entranceScale.yProperty(), ENTRANCE_START_SCALE, interpolator),
                        new KeyValue(surface.opacityProperty(), ENTRANCE_START_OPACITY, interpolator)),
                new KeyFrame(ENTRANCE_DURATION,
                        new KeyValue(entranceScale.xProperty(), 1.0, interpolator),
                        new KeyValue(entranceScale.yProperty(), 1.0, interpolator),
                        new KeyValue(surface.opacityProperty(), 1.0, interpolator)));
        entrance.playFromStart();
    }

    // The timeline is rebuilt on every open, so it is stopped through the live field.
    private void stopEntrance() {
        if (entrance != null) {
            entrance.stop();
            entrance = null;
        }
        entranceScale.setX(1.0);
        entranceScale.setY(1.0);
        surface.setOpacity(1.0);
    }
}
