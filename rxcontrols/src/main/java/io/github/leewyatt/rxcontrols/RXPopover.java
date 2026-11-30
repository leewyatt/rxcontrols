package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXPopoverEvent;
import io.github.leewyatt.rxcontrols.internal.popup.RXPopupSupport;
import io.github.leewyatt.rxcontrols.internal.popup.RXPopupWidthMode;
import io.github.leewyatt.rxcontrols.utils.RXTreeShowingProperty;
import javafx.animation.PauseTransition;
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
import javafx.event.Event;
import javafx.event.EventDispatcher;
import javafx.event.EventHandler;
import javafx.event.EventType;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.TextInputControl;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

import java.util.List;
import java.util.Objects;

/**
 * A floating card anchored to a node that takes the keyboard focus while it is
 * open: filter panels, quick forms, color or emoji panels, confirmations. The
 * content is any node; it sits in the same card as the library's other popups
 * (menus, pickers), padded and clipped to the card's rounded corners. An arrow on
 * the card points at the anchor.
 *
 * <pre>{@code
 * RXPopover popover = new RXPopover(filterPanel);
 * button.setOnAction(e -> popover.toggle(button));
 * }</pre>
 *
 * <p>{@code RXPopover} is a plain object, not a {@code Node} and not a
 * {@code Window}: it cannot be added to a layout and cannot own other windows. A
 * nested popover is anchored to a node inside this one's content. It needs no
 * disposal; a hidden popover keeps no listener on the anchor or its window, apart
 * from the handlers {@link #installHover(Node)} puts on an anchor, and is
 * collected like any other object once the application drops it. A nested
 * popover is collected only once the popover it hangs off has closed too:
 * JavaFX keeps a popup window's child windows until the parent hides.
 *
 * <h2>Opening and closing</h2>
 * {@link #show(Node)} opens the popover against an anchor; it does nothing when
 * the anchor is {@code null}, disabled, or not in a showing window.
 * {@link #toggle(Node)} closes an open popover and otherwise opens it. Showing on
 * a different anchor while open first closes the popover, firing
 * {@code onHidden} with {@link CloseReason#PROGRAMMATIC}, then opens it on the
 * new anchor, so {@code onShown} and {@code onHidden} always come in pairs.
 * {@link #showAt(Node, double, double)} points the popover at a point on the
 * screen, such as a click in a chart, with a node as its owner; the owner then
 * counts as the anchor in everything below.
 *
 * <p>The popover closes when:
 * <ul>
 *   <li>Escape is pressed and the content does not use it
 *       ({@link CloseReason#ESCAPE}), unless {@link #hideOnEscapeProperty()
 *       hideOnEscape} is off. A drop-down list inside the content closes first;
 *       the next Escape closes the popover;</li>
 *   <li>the mouse is pressed or the wheel is scrolled outside the popover, or a
 *       shortcut or the application moves the focus of the anchor's window to a
 *       node outside the anchor ({@link CloseReason#OUTSIDE}), unless
 *       {@link #autoHideProperty() autoHide} is off. The press or the scroll still
 *       reaches whatever is under the pointer, and the focus stays where it was
 *       moved;</li>
 *   <li>{@link #hide()} is called, the popover is shown on another anchor, the
 *       anchor is disabled, or the pointer has left a popover opened on hover
 *       ({@link CloseReason#PROGRAMMATIC});</li>
 *   <li>the anchor leaves the scene, is hidden (itself or an ancestor), or its
 *       window closes ({@link CloseReason#OWNER_DETACHED}).</li>
 * </ul>
 *
 * <p>A press or a scroll on the anchor or inside it does not count as outside, so
 * a trigger button that is the anchor toggles the popover, and scrolling the page
 * with the pointer on the anchor keeps the popover open, moving with the anchor.
 * If the trigger is outside the anchor, the press closes the popover first and the
 * trigger's action then opens it again.
 *
 * <h2>Opening on hover</h2>
 * {@link #installHover(Node)} opens the popover while the pointer rests on an
 * anchor and closes it once the pointer has left both the anchor and the popover.
 * Such an opening leaves the keyboard alone: the focus stays where it was and the
 * keys keep going to the anchor's window, except Escape, which closes it unless
 * {@link #hideOnEscapeProperty() hideOnEscape} is off. A press
 * inside the popover, or {@link #show(Node)} on its anchor, turns it into a
 * regular opening.
 *
 * <h2>Staying open</h2>
 * With {@link #autoHideProperty() autoHide} off, the popover stays open while the
 * user works in the anchor's window: a press outside or the focus moving there
 * makes it step back. Its content gives up the focus, and every key, Escape
 * included, goes to the anchor's window. A press inside the popover, or
 * {@link #show(Node)} on its anchor, brings it back. Give such a popover a way to
 * close, such as a button that calls {@link #hide()}.
 *
 * <h2>Focus and keys</h2>
 * When the popover opens, other than on hover, the focus moves to the first
 * visible, enabled, focus-traversable node of the content, every time, unless a
 * listener on {@link #showingProperty()} has meanwhile made it step back; to focus
 * another node, request it in {@code onShown}. Tab and Shift+Tab cycle inside the
 * content.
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
 * anchor if the popover held it and the anchor can take it; a disabled anchor
 * cannot. After a press outside, it stays where the press put it. Showing on
 * another anchor does not return the focus to the previous one.
 *
 * <p>In a text field with a {@code TextFormatter}, Escape first restores the
 * committed text; when there is nothing to restore, it closes the popover. That
 * close comes before the field's own event filters, so a filter on such a field
 * does not see an Escape that closes the popover.
 *
 * <h2>Content</h2>
 * A node has only one parent at a time. If the application moves the content
 * node elsewhere, the popover shows an empty card and does not take the node
 * back. Do not use the root of a scene as the content.
 *
 * <h2>Styling</h2>
 * {@link #getStyleClass()} holds the style classes of the popover's window,
 * initially {@code rx-popover}. Its child {@code .rx-popover > .rx-popup} is the
 * card shared by all popups (background, outline, corner radii, shadow), and
 * {@code .rx-popover > .rx-popup > .container} holds the content with its
 * padding and clips it to the card's inner corners. The arrow is
 * {@code .rx-popover > .rx-popup > .arrow}, styled pointing up; the card carries
 * {@code :arrow-top}, {@code :arrow-bottom}, {@code :arrow-left} or
 * {@code :arrow-right} for the edge it is on, and the arrow is rotated to match.
 * The arrow's placement and the content's clip expect a card with the same
 * padding on every side and one corner radius, in pixels, for all four corners;
 * with other shapes the arrow can sit off its gap or on a corner, and the content
 * can cover a corner. To draw one popover entirely in its content node, turn off its
 * {@link #arrowVisibleProperty() arrow} and clear its card:
 *
 * <pre>{@code
 * .my-popover > .rx-popup {
 *     -fx-background-color: null;
 *     -fx-padding: 0;
 *     -fx-effect: null;
 * }
 * .my-popover > .rx-popup > .container {
 *     -fx-padding: 0;
 * }
 * }</pre>
 *
 * <p>Like every popup, the popover shows at once by default. With
 * {@code -rx-animated: true} on its card it fades in when it opens, over the
 * card's {@code -rx-animation-duration} (150 ms by default). Set it on
 * {@code .my-popover > .rx-popup} for one popover, or on {@code .rx-popup} for
 * every popup opened from the scene that has the stylesheet. Moving to another
 * anchor shows the popover there at once.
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
        /**
         * The mouse was pressed or the wheel scrolled outside the popover, or the
         * anchor's window moved its focus to a node outside the anchor, while the
         * anchor was still showing.
         */
        OUTSIDE,
        /**
         * {@link RXPopover#hide()}, a show on another anchor, the anchor was
         * disabled, or the pointer left a popover opened on hover.
         */
        PROGRAMMATIC,
        /** The anchor left the scene, was hidden (it or an ancestor), or its window closed. */
        OWNER_DETACHED
    }

    // ==================== Constants ====================

    private static final RXPlacement DEFAULT_PLACEMENT = RXPlacement.BOTTOM_START;
    private static final double DEFAULT_GAP = 4.0;
    private static final Duration DEFAULT_HOVER_OPEN_DELAY = Duration.millis(300.0);
    private static final Duration DEFAULT_HOVER_CLOSE_DELAY = Duration.millis(200.0);
    // The key of a hover install in an anchor's properties; the value is the popover.
    private static final Object HOVER_KEY = new Object();

    // ==================== Structure ====================

    private final StackPane container = new StackPane();
    private final Rectangle contentClip = new Rectangle();
    private final RXPopupSupport support = new RXPopupSupport(container);

    // ==================== State ====================

    private final ReadOnlyBooleanWrapper showing = new ReadOnlyBooleanWrapper(this, "showing", false);
    private final InvalidationListener anchorDisabledListener = obs -> closeIfAnchorDisabled();
    private final EventHandler<KeyEvent> escapeHandler = this::onPopupEscape;
    private final EventHandler<KeyEvent> unchangedFieldEscapeFilter = this::onPopupEscapeInUnchangedField;
    private final EventHandler<KeyEvent> leakedKeyFilter = this::onKeyLeaked;
    private final ChangeListener<Node> anchorFocusListener = (obs, oldOwner, newOwner) ->
            onAnchorWindowFocusMoved(oldOwner, newOwner);
    private final EventHandler<MouseEvent> anchorWindowPressFilter = event -> onAnchorWindowPressed();
    private final ChangeListener<Boolean> windowShowingListener = (obs, wasShowing, nowShowing) -> {
        if (nowShowing) {
            windowPending = false;
        } else {
            onWindowHidden();
        }
    };

    private final EventHandler<MouseEvent> hoverEnteredHandler = this::onHoverAnchorEntered;
    private final EventHandler<MouseEvent> hoverExitedHandler = this::onHoverAnchorExited;
    private final EventHandler<MouseEvent> cardPressFilter = event -> engage(false);
    private final PauseTransition hoverOpenTimer = new PauseTransition();
    private final PauseTransition hoverCloseTimer = new PauseTransition();

    private Node anchor;
    private CloseReason pendingReason;
    private Scene popupScene;
    private Scene anchorScene;
    private boolean switchingAnchor;
    // The anchor with a hover install of this popover that the pointer is on.
    private Node hoveredAnchor;
    // The popover was opened on hover and has not been turned into a regular opening.
    private boolean hoverOpened;
    // Without auto-hide, the user went back to the anchor's window and the
    // popover stepped back until a press inside or show() on its anchor.
    private boolean steppedBack;
    // The screen point the popover points at, or null when it points at its anchor.
    private Point2D point;
    // Opened while the window was still hiding from the last close: the support
    // opens the window once that is over. A close before then hides no window and
    // comes through the support's hidden callback.
    private boolean windowPending;

    // ==================== Constructors ====================

    /**
     * Creates a popover with no content.
     */
    public RXPopover() {
        container.getStyleClass().add("container");
        container.setClip(contentClip);
        container.widthProperty().addListener(obs -> updateContentClip());
        container.heightProperty().addListener(obs -> updateContentClip());
        card().backgroundProperty().addListener(obs -> updateContentClip());
        support.setPopupStyleClass("rx-popover");
        support.setWidthMode(RXPopupWidthMode.PREF_CONTENT);
        // Escape gets a close reason here, after the content had its chance.
        support.setHideOnEscape(false);
        support.setArrowVisible(isArrowVisible());
        support.hoverProperty().addListener((obs, wasOver, nowOver) -> onPopupHoverChanged(nowOver));
        support.setOnHidden(() -> {
            if (windowPending) {
                onWindowHidden();
            }
        });
        card().addEventFilter(MouseEvent.MOUSE_PRESSED, cardPressFilter);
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
     * popover, on the side the popover opens: the tip of the arrow, or the card's
     * edge when the arrow is off. Initial value is {@code 4}. A negative value makes
     * the popover overlap the anchor. A change while open repositions the popover.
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

    // ==================== Arrow ====================

    private final BooleanProperty arrowVisible =
            new SimpleBooleanProperty(this, "arrowVisible", true) {
                @Override
                protected void invalidated() {
                    support.setArrowVisible(get());
                }
            };

    /**
     * Whether the card shows an arrow pointing at the anchor. The arrow sits on
     * the card's edge facing the anchor, at the middle of the part of the edge
     * that lies alongside the anchor, and stays clear of the card's corners: when
     * the card had to shift to fit the screen, it points as near the anchor as the
     * corners allow. Initial value is {@code true}. A change while open
     * repositions the popover.
     *
     * @return the arrow-visible property
     */
    public final BooleanProperty arrowVisibleProperty() {
        return arrowVisible;
    }

    /**
     * Returns whether the card shows an arrow pointing at the anchor.
     *
     * @return {@code true} if the arrow is shown
     */
    public final boolean isArrowVisible() {
        return arrowVisible.get();
    }

    /**
     * Sets whether the card shows an arrow pointing at the anchor.
     *
     * @param value {@code true} to show the arrow
     */
    public final void setArrowVisible(boolean value) {
        arrowVisible.set(value);
    }

    // ==================== Auto hide ====================

    private final BooleanProperty autoHide = new SimpleBooleanProperty(this, "autoHide", true) {
        @Override
        protected void invalidated() {
            support.setAutoHide(get());
        }
    };

    /**
     * Whether the popover closes ({@link CloseReason#OUTSIDE}) when the mouse is
     * pressed or the wheel is scrolled outside it, or when a shortcut or the
     * application moves the focus of the anchor's window to a node outside the
     * anchor. Initial value is {@code true}. With {@code false} the popover never
     * closes as {@code OUTSIDE}; it steps back instead: its content gives up the
     * focus and every key, Escape included, goes to the anchor's window, until a
     * press inside the popover or {@link #show(Node)} on its anchor brings it back.
     * A change while open applies from the next press or focus change.
     *
     * @return the auto-hide property
     */
    public final BooleanProperty autoHideProperty() {
        return autoHide;
    }

    /**
     * Returns whether a press or a scroll outside, or the focus leaving, closes the
     * popover.
     *
     * @return {@code true} if the popover hides automatically
     */
    public final boolean isAutoHide() {
        return autoHide.get();
    }

    /**
     * Sets whether a press or a scroll outside, or the focus leaving, closes the
     * popover.
     *
     * @param value {@code true} to hide automatically
     */
    public final void setAutoHide(boolean value) {
        autoHide.set(value);
    }

    // ==================== Hide on escape ====================

    private final BooleanProperty hideOnEscape = new SimpleBooleanProperty(this, "hideOnEscape", true);

    /**
     * Whether Escape closes the popover ({@link CloseReason#ESCAPE}) when the
     * content does not use it. Initial value is {@code true}. With {@code false},
     * an Escape the content does not use goes nowhere while the popover holds the
     * focus, so it cannot fire a cancel button behind the popover; without the
     * focus, it goes to the anchor's window.
     *
     * @return the hide-on-escape property
     */
    public final BooleanProperty hideOnEscapeProperty() {
        return hideOnEscape;
    }

    /**
     * Returns whether Escape closes the popover.
     *
     * @return {@code true} if Escape closes the popover
     */
    public final boolean isHideOnEscape() {
        return hideOnEscape.get();
    }

    /**
     * Sets whether Escape closes the popover.
     *
     * @param value {@code true} to close on Escape
     */
    public final void setHideOnEscape(boolean value) {
        hideOnEscape.set(value);
    }

    // ==================== Show / hide ====================

    /**
     * Opens the popover against the anchor. Does nothing when the anchor is
     * {@code null}, disabled, or not in a showing window, or when the popover is
     * already open on this anchor, except that an opening on hover there turns
     * into a regular one (see {@link #installHover(Node)}) and a popover that
     * stepped back (see {@link #autoHideProperty()}) comes back; either way the
     * focus moves into the content as on any opening. When it is open on
     * another anchor, it first closes ({@link CloseReason#PROGRAMMATIC}) and then
     * opens on this one. When it is open on this anchor pointing at a screen point
     * (see {@link #showAt(Node, double, double)}), it moves to the anchor.
     *
     * @param anchor the node to anchor to
     */
    public void show(Node anchor) {
        show(anchor, null, false);
    }

    /**
     * Opens the popover pointing at a point on the screen, such as where the user
     * clicked in a chart, a canvas or a table, instead of at a whole node. The
     * owner stands in for the anchor in everything else: the popover opens only
     * under the same conditions as {@link #show(Node)}, the
     * {@link #placementProperty() placement} applies to the point, a press or a
     * scroll on the owner does not count as outside, the focus returns to it, and
     * the popover closes when it leaves the scene. When the popover is already open
     * on this owner, it moves to the new point; on another anchor, it first closes
     * ({@link CloseReason#PROGRAMMATIC}). A point the owner cannot map (an owner
     * scaled to zero, for example) leaves a popover open on this owner where it
     * is, and opens none otherwise.
     *
     * <p>The point is kept relative to the owner: when the owner or its window
     * moves, the popover moves with it.
     *
     * @param owner   the node that owns the popover
     * @param screenX the x of the point in screen coordinates
     * @param screenY the y of the point in screen coordinates
     */
    public void showAt(Node owner, double screenX, double screenY) {
        show(owner, new Point2D(screenX, screenY), false);
    }

    private void show(Node newAnchor, Point2D newPoint, boolean onHover) {
        if (!canShowOn(newAnchor)) {
            return;
        }
        if (showing.get()) {
            if (newAnchor == anchor) {
                if (!onHover) {
                    if (newPoint != null || point != null) {
                        attach(newAnchor, newPoint);
                    }
                    engage(true);
                }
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
            if (showing.get() || !canShowOn(newAnchor)) {
                return;
            }
            // The card moves to the new anchor; it does not fade in again.
            support.suppressNextEntrance();
        }
        open(newAnchor, newPoint, onHover);
    }

    /**
     * Closes the popover if it is open, opened on hover included, and otherwise
     * opens it against the anchor.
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
     * {@code onHidden}. To open or close the popover in response, use
     * {@code onShown} or {@code onHidden}: a show or hide from a listener on this
     * property runs before the current one has finished, and the event that
     * follows can then report a state that no longer holds.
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
     * {@code onHidden} this is already {@code null}, unless a listener on
     * {@link #showingProperty()} has opened the popover again; there,
     * {@link RXPopoverEvent#getAnchor()} gives the anchor it closed on.
     *
     * @return the current anchor, or {@code null} when not open
     */
    public final Node getAnchor() {
        return anchor;
    }

    // ==================== Hover ====================

    /**
     * Opens the popover on the anchor while the pointer rests on it. Once the
     * pointer has been on the anchor for {@link #hoverOpenDelayProperty()
     * hoverOpenDelay}, the popover opens there; it stays open while the pointer is
     * on the anchor or on the popover, its shadow included, and closes
     * ({@link CloseReason#PROGRAMMATIC}) {@link #hoverCloseDelayProperty()
     * hoverCloseDelay} after the pointer has left both. Moving from one anchor of
     * this popover to another moves it there at once. Touch input does not open it.
     *
     * <p>An opening on hover leaves the keyboard alone: the focus does not move
     * into the content, the keys keep going to the anchor's window, and closing does
     * not move the focus back. Escape still closes it ({@link CloseReason#ESCAPE}).
     * A press inside the popover, or {@link #show(Node)} on the anchor it is open
     * on, turns it into a regular opening: it no longer closes when the pointer
     * leaves, takes the keys, and closes as any open popover does. After
     * {@code show}, the focus moves into the content as on any opening; after a
     * press, the pressed node takes it as usual. {@link #toggle(Node)} closes it.
     * Clicks on the anchor are left to the application.
     *
     * <p>A popover can be installed on several anchors, and an anchor holds one
     * popover: installing another replaces it. The anchor keeps the popover alive
     * until {@link #uninstallHover(Node)}. Does nothing when the anchor is
     * {@code null} or this popover is already installed on it.
     *
     * @param anchor the node to open the popover on
     */
    public void installHover(Node anchor) {
        if (anchor == null) {
            return;
        }
        Object installed = anchor.getProperties().get(HOVER_KEY);
        if (installed == this) {
            return;
        }
        if (installed instanceof RXPopover) {
            ((RXPopover) installed).uninstallHover(anchor);
        }
        anchor.addEventHandler(MouseEvent.MOUSE_ENTERED, hoverEnteredHandler);
        anchor.addEventHandler(MouseEvent.MOUSE_EXITED, hoverExitedHandler);
        anchor.getProperties().put(HOVER_KEY, this);
    }

    /**
     * Undoes {@link #installHover(Node)} on the anchor: removes the handlers and
     * the anchor's reference to this popover, drops an opening still waiting for
     * its delay, and closes the popover ({@link CloseReason#PROGRAMMATIC}) if it is
     * open there on hover. A regular opening there stays open. Does nothing when
     * the anchor is {@code null} or this popover is not installed on it.
     *
     * @param anchor the node to stop opening the popover on
     */
    public void uninstallHover(Node anchor) {
        if (anchor == null || anchor.getProperties().get(HOVER_KEY) != this) {
            return;
        }
        anchor.removeEventHandler(MouseEvent.MOUSE_ENTERED, hoverEnteredHandler);
        anchor.removeEventHandler(MouseEvent.MOUSE_EXITED, hoverExitedHandler);
        anchor.getProperties().remove(HOVER_KEY);
        if (hoveredAnchor == anchor) {
            hoveredAnchor = null;
            hoverOpenTimer.stop();
        }
        if (hoverOpened && this.anchor == anchor) {
            close(CloseReason.PROGRAMMATIC);
        }
    }

    // ==================== Hover open delay ====================

    private final ObjectProperty<Duration> hoverOpenDelay =
            new SimpleObjectProperty<>(this, "hoverOpenDelay", DEFAULT_HOVER_OPEN_DELAY);

    /**
     * How long the pointer rests on an anchor set up with
     * {@link #installHover(Node)} before the popover opens. Initial value is
     * 300 ms; {@code null} means 300 ms, zero or less opens at once, and
     * {@link Duration#INDEFINITE} never opens. A change applies from the next time
     * the pointer enters an anchor.
     *
     * @return the hover open delay property
     */
    public final ObjectProperty<Duration> hoverOpenDelayProperty() {
        return hoverOpenDelay;
    }

    /**
     * Returns the hover open delay.
     *
     * @return the delay, or {@code null}
     */
    public final Duration getHoverOpenDelay() {
        return hoverOpenDelay.get();
    }

    /**
     * Sets the hover open delay.
     *
     * @param value the delay; {@code null} means 300 ms
     */
    public final void setHoverOpenDelay(Duration value) {
        hoverOpenDelay.set(value);
    }

    // ==================== Hover close delay ====================

    private final ObjectProperty<Duration> hoverCloseDelay =
            new SimpleObjectProperty<>(this, "hoverCloseDelay", DEFAULT_HOVER_CLOSE_DELAY);

    /**
     * How long a popover opened on hover stays open after the pointer has left
     * both the anchor and the popover; coming back within it keeps the popover
     * open. Initial value is 200 ms; {@code null} means 200 ms, zero or less
     * closes at once, and {@link Duration#INDEFINITE} keeps it open until it is
     * closed another way. A change applies from the next time the pointer leaves.
     *
     * <p>The delay also covers the pointer passing from the anchor's window to the
     * popover's own window, which includes the card's shadow. With the initial
     * value this works. With zero, the popover closes as soon as the pointer
     * crosses the gap toward the card, and where the shadow reaches over the
     * anchor, the popover can close and open again in a loop. A zero delay needs
     * a {@link #gapProperty() gap} wide enough that the shadow stays clear of the
     * anchor.
     *
     * @return the hover close delay property
     */
    public final ObjectProperty<Duration> hoverCloseDelayProperty() {
        return hoverCloseDelay;
    }

    /**
     * Returns the hover close delay.
     *
     * @return the delay, or {@code null}
     */
    public final Duration getHoverCloseDelay() {
        return hoverCloseDelay.get();
    }

    /**
     * Sets the hover close delay.
     *
     * @param value the delay; {@code null} means 200 ms
     */
    public final void setHoverCloseDelay(Duration value) {
        hoverCloseDelay.set(value);
    }

    // ==================== Lifecycle callbacks ====================

    private final ObjectProperty<EventHandler<RXPopoverEvent>> onShown =
            new SimpleObjectProperty<>(this, "onShown");

    /**
     * Handler called once the popover is open. {@link #isShowing()} is already
     * {@code true}, unless a listener on {@link #showingProperty()} has closed the
     * popover again.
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
     * {@code null}, unless a listener on {@link #showingProperty()} has opened the
     * popover again.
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
     * Returns the style classes of the popover's window, the parent of its card.
     * Initially {@code rx-popover}.
     *
     * @return the modifiable style class list
     */
    public final ObservableList<String> getStyleClass() {
        return support.getPopupStyleClass();
    }

    // ==================== Open / close ====================

    private void open(Node newAnchor, Point2D newPoint, boolean onHover) {
        hoverOpenTimer.stop();
        anchor = newAnchor;
        attach(newAnchor, newPoint);
        if (!support.isShowing()) {
            // Nothing was announced; only drop what the support bound to the anchor.
            support.setAnchor(null);
            anchor = null;
            point = null;
            return;
        }
        if (popupScene == null) {
            // The popup window and its scene live as long as this popover.
            popupScene = container.getScene();
            EventDispatcher sceneDispatcher = popupScene.getEventDispatcher();
            popupScene.setEventDispatcher((event, tail) -> event instanceof KeyEvent && !ownsKeys()
                    ? onKeyNotOwned((KeyEvent) event)
                    : sceneDispatcher.dispatchEvent(event, tail));
            popupScene.addEventFilter(KeyEvent.KEY_PRESSED, unchangedFieldEscapeFilter);
            popupScene.addEventHandler(KeyEvent.KEY_PRESSED, escapeHandler);
            popupScene.getWindow().showingProperty().addListener(windowShowingListener);
        }
        newAnchor.disabledProperty().addListener(anchorDisabledListener);
        anchorScene = newAnchor.getScene();
        anchorScene.addEventFilter(KeyEvent.ANY, leakedKeyFilter);
        anchorScene.focusOwnerProperty().addListener(anchorFocusListener);
        anchorScene.addEventFilter(MouseEvent.MOUSE_PRESSED, anchorWindowPressFilter);
        windowPending = !popupScene.getWindow().isShowing();
        hoverOpened = onHover;
        steppedBack = false;
        showing.set(true);
        // Synchronously: the window has done its CSS and layout, and a later focus
        // request would override the one an onShown handler makes.
        if (onHover) {
            // JavaFX focuses the first node of a popup scene that has no focus
            // owner, and a later opening finds the node of the one before: either
            // would take the keys meant for the anchor's window. The container
            // uses none of them.
            container.requestFocus();
        } else if (!steppedBack) {
            // A showing listener that moved the focus of the anchor's window has
            // already made the popover step back.
            focusContent();
        }
        fire(getOnShown(), RXPopoverEvent.POPOVER_SHOWN, newAnchor, null);
    }

    // Shows the window, or moves it while it is open.
    private void attach(Node newAnchor, Point2D newPoint) {
        point = newPoint;
        if (newPoint == null) {
            support.show(newAnchor);
        } else {
            support.show(newAnchor, newPoint.getX(), newPoint.getY());
        }
    }

    private void focusContent() {
        // Content the application has moved elsewhere is not the popover's to focus.
        Node content = getContent();
        Node first = content != null && content.getParent() == container ? firstFocusTarget(content) : null;
        if (first != null) {
            first.requestFocus();
        }
    }

    // The content holds the focus; the container only parks it for an opening
    // on hover, and an earlier opening may have left it there.
    private boolean holdsFocus() {
        Node owner = popupScene.getFocusOwner();
        return owner != null && owner != container;
    }

    private void close(CloseReason reason) {
        if (!showing.get()) {
            return;
        }
        pendingReason = reason;
        support.hide();
    }

    // Every close path (hide, Escape, outside press, anchor gone) ends here: from
    // the window's showing listener once the window has hidden, or from the
    // support's hidden callback for an opening whose window never opened. An
    // onHidden or showing listener can open the popover again from here; the
    // support opens the window once JavaFX has finished hiding it.
    private void onWindowHidden() {
        if (!showing.get()) {
            return;
        }
        windowPending = false;
        Node closedAnchor = anchor;
        CloseReason pending = pendingReason;
        pendingReason = null;
        boolean openedOnHover = hoverOpened;
        boolean wasSteppedBack = steppedBack;
        hoverOpened = false;
        steppedBack = false;
        hoverCloseTimer.stop();
        closedAnchor.disabledProperty().removeListener(anchorDisabledListener);
        if (anchorScene != null) {
            anchorScene.removeEventFilter(KeyEvent.ANY, leakedKeyFilter);
            anchorScene.focusOwnerProperty().removeListener(anchorFocusListener);
            anchorScene.removeEventFilter(MouseEvent.MOUSE_PRESSED, anchorWindowPressFilter);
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
        point = null;
        // The focus goes back only when the popover held it at the moment it closed:
        // content with nothing focusable never took it, and the popup scene keeps the
        // node of an earlier open without a fresh focus change, so a flag set on
        // focus changes would be stale. An outside press has put the focus where the
        // user pressed, and a detached anchor cannot take it. An opening on hover,
        // or a popover that stepped back, never held it, whatever the application
        // focused in the content.
        boolean returnFocus = holdsFocus() && !switchingAnchor && !openedOnHover && !wasSteppedBack
                && (reason == CloseReason.ESCAPE || reason == CloseReason.PROGRAMMATIC);
        showing.set(false);
        // A showing listener may have opened the popover again; the focus stays there.
        if (returnFocus && !showing.get()) {
            closedAnchor.requestFocus();
        }
        fire(getOnHidden(), RXPopoverEvent.POPOVER_HIDDEN, closedAnchor, reason);
    }

    private boolean ownsKeys() {
        return !showing.get() || (!hoverOpened && !steppedBack);
    }

    // JavaFX hands the popup scene a copy of every key the anchor's window gets,
    // and the scene acts on some of them itself: a default button there takes
    // Enter, and Tab moves the focus off the parked container. While the popover
    // leaves the keys to the anchor's window, the copy goes back untouched, so
    // the window gets the key; only an Escape that closes the popover stops here.
    private Event onKeyNotOwned(KeyEvent event) {
        if (event.getEventType() == KeyEvent.KEY_PRESSED && event.getCode() == KeyCode.ESCAPE && closesOnEscape()) {
            close(CloseReason.ESCAPE);
            return null;
        }
        return event;
    }

    private void onPopupEscape(KeyEvent event) {
        if (event.getCode() == KeyCode.ESCAPE && closesOnEscape()) {
            event.consume();
            close(CloseReason.ESCAPE);
        }
    }

    // A text field with a TextFormatter consumes every Escape, whether or not it
    // has an edit to revert, so the popover could never close from it. Close
    // before it when there is nothing to revert; otherwise let it revert first.
    private void onPopupEscapeInUnchangedField(KeyEvent event) {
        if (event.getCode() == KeyCode.ESCAPE && closesOnEscape() && nothingToRevert(popupScene.getFocusOwner())) {
            event.consume();
            close(CloseReason.ESCAPE);
        }
    }

    // Keys the popup did not use come back to the anchor's window, where Enter
    // fires the default button, Space the trigger, arrows move the focus and
    // letters land in a text field. Stop them while the popover holds the focus;
    // application shortcuts still run, and an Escape that closes the popover
    // belongs to it. An opening on hover, or a popover that stepped back, leaves
    // them to the anchor's window.
    private void onKeyLeaked(KeyEvent event) {
        if (hoverOpened || steppedBack || !holdsFocus()
                || (event.getCode() == KeyCode.ESCAPE && isHideOnEscape())) {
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

    // JavaFX shows a converter's null as an empty field; compare the same way.
    private static <V> String committedText(TextFormatter<V> formatter) {
        String text = formatter.getValueConverter().toString(formatter.getValue());
        return text == null ? "" : text;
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

    // A shortcut or the application moved the focus of the anchor's window to
    // another node: the user has left, and the keys must reach that node, which
    // the open popover would otherwise take first. Moving into the anchor is not
    // leaving (a popover opened on a press sees its button take the focus after).
    // A change from or to no focus owner is JavaFX settling the focus itself
    // (initial focus, a focused node removed or disabled), not the user leaving.
    // An opening on hover takes no keys, so the focus is free to move.
    private void onAnchorWindowFocusMoved(Node oldOwner, Node newOwner) {
        if (!showing.get() || hoverOpened || oldOwner == null || newOwner == null) {
            return;
        }
        for (Node node = newOwner; node != null; node = node.getParent()) {
            if (node == anchor) {
                return;
            }
        }
        if (isAutoHide()) {
            close(CloseReason.OUTSIDE);
        } else {
            stepBack();
        }
    }

    // With auto-hide the popup window closes on this press by itself.
    private void onAnchorWindowPressed() {
        if (showing.get() && !hoverOpened && !isAutoHide()) {
            stepBack();
        }
    }

    // The popover stays open, but the user works in the anchor's window: every
    // key that arrives there is offered to the popup first, so its content must
    // let go of the focus or it would take the typing. The container uses no keys.
    private void stepBack() {
        steppedBack = true;
        container.requestFocus();
    }

    private boolean closesOnEscape() {
        return showing.get() && isHideOnEscape() && !steppedBack;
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

    // ==================== Hover tracking ====================

    private void onHoverAnchorEntered(MouseEvent event) {
        // A touch also sends mouse events; a tap is not a hover.
        if (event.isSynthesized()) {
            return;
        }
        Node entered = (Node) event.getSource();
        hoveredAnchor = entered;
        if (!showing.get()) {
            schedule(hoverOpenTimer, getHoverOpenDelay(), DEFAULT_HOVER_OPEN_DELAY, this::openOnHoveredAnchor);
        } else if (hoverOpened) {
            if (entered == anchor) {
                hoverCloseTimer.stop();
            } else {
                show(entered, null, true);
            }
        }
    }

    private void onHoverAnchorExited(MouseEvent event) {
        if (hoveredAnchor == event.getSource()) {
            hoveredAnchor = null;
            hoverOpenTimer.stop();
        }
        scheduleHoverClose();
    }

    // The popup window also holds the card's shadow, which can reach over the
    // anchor: there the pointer leaves the anchor for the popup window. Counting
    // the window as part of the hover keeps the popover from closing, uncovering
    // the anchor under the pointer and opening again, over and over.
    private void onPopupHoverChanged(boolean pointerOver) {
        if (pointerOver) {
            hoverCloseTimer.stop();
        } else {
            scheduleHoverClose();
        }
    }

    private void openOnHoveredAnchor() {
        if (hoveredAnchor != null && !showing.get()) {
            show(hoveredAnchor, null, true);
        }
    }

    private void scheduleHoverClose() {
        if (pointerLeftHoverOpening()) {
            schedule(hoverCloseTimer, getHoverCloseDelay(), DEFAULT_HOVER_CLOSE_DELAY, this::closeIfPointerLeft);
        }
    }

    private void closeIfPointerLeft() {
        if (pointerLeftHoverOpening()) {
            close(CloseReason.PROGRAMMATIC);
        }
    }

    private boolean pointerLeftHoverOpening() {
        return showing.get() && hoverOpened && hoveredAnchor != anchor && !support.isHover();
    }

    // A press on the card, or show() on the same anchor, means the user is working
    // with the popover: an opening on hover becomes a regular one, and a popover
    // that stepped back takes the keys again.
    private void engage(boolean focusContent) {
        if (!hoverOpened && !steppedBack) {
            return;
        }
        hoverOpened = false;
        steppedBack = false;
        hoverCloseTimer.stop();
        if (focusContent) {
            focusContent();
        }
    }

    // Runs the action after the delay: null or unknown means the default, zero or
    // less runs it at once, and an indefinite delay never runs it (a pause that
    // never ends would keep the animation pulse running).
    private static void schedule(PauseTransition timer, Duration delay, Duration fallback, Runnable action) {
        timer.stop();
        Duration value = delay == null || delay.isUnknown() ? fallback : delay;
        if (value.isIndefinite()) {
            return;
        }
        if (value.lessThanOrEqualTo(Duration.ZERO)) {
            action.run();
            return;
        }
        timer.setDuration(value);
        timer.setOnFinished(event -> action.run());
        timer.playFromStart();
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

    // The support's shell, which draws the card; fixed for the popover's life.
    private Region card() {
        return (Region) container.getParent();
    }

    // The card is drawn around the container, inside the shell's padding, which
    // matches the inset of the card's innermost fill. The clip takes that fill's
    // corners, so CSS that changes the radius reshapes the clip too, nothing in
    // the content paints over the card's outline, and a cleared card leaves a
    // plain rectangle for custom drawing.
    private void updateContentClip() {
        double width = container.getWidth();
        double height = container.getHeight();
        double radiusX = 0.0;
        double radiusY = 0.0;
        Background background = card().getBackground();
        if (background != null && !background.getFills().isEmpty()) {
            List<BackgroundFill> fills = background.getFills();
            CornerRadii radii = fills.get(fills.size() - 1).getRadii();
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
}
