package io.github.leewyatt.rxcontrols.internal.popup;

import io.github.leewyatt.rxcontrols.RXPlacement;
import io.github.leewyatt.rxcontrols.internal.RXResources;
import io.github.leewyatt.rxcontrols.skins.SkinDisposer;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import io.github.leewyatt.rxcontrols.utils.RXTreeShowingProperty;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.InvalidationListener;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyDoubleProperty;
import javafx.beans.property.ReadOnlyDoubleWrapper;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.collections.ObservableList;
import javafx.css.CssMetaData;
import javafx.css.PseudoClass;
import javafx.css.SimpleStyleableBooleanProperty;
import javafx.css.SimpleStyleableObjectProperty;
import javafx.css.Styleable;
import javafx.css.StyleableProperty;
import javafx.css.converter.BooleanConverter;
import javafx.css.converter.DurationConverter;
import javafx.event.EventHandler;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.PopupControl;
import javafx.scene.control.Skin;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.stage.PopupWindow;
import javafx.stage.Screen;
import javafx.stage.Window;
import javafx.stage.WindowEvent;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Composition-based positioning and lifecycle helper for an anchored popup. Wraps
 * a single {@link PopupControl} whose content is a fixed {@link Region}, anchors
 * it to a (rebindable) {@link Node}, and keeps it glued on-screen as the anchor
 * moves, resizes, or its window moves. Content-agnostic: the data model lives in
 * consumers (e.g. a cascader view or a suggestion list).
 *
 * <p>Extracted from {@code RXCascaderSkin} so the cascader and future anchored
 * popups (autocomplete, tag input, pickers) share one positioning + lifecycle
 * implementation. Positioning uses only public {@link Screen} API and the pure
 * {@link RXPopupGeometry} resolver; it never touches {@code com.sun.*} or popup
 * skin internals.
 *
 * <h2>Lifecycle</h2>
 * The support keeps its own logical {@link #showingProperty() showing} state,
 * distinct from {@code PopupWindow.showing}: during an anchor rebind it hides and
 * re-shows the underlying window while reporting a stable {@code true}. Two
 * {@link SkinDisposer}s are held because {@code SkinDisposer} has no per-item
 * unregister: {@code lifecycleDisposer} owns anchor-independent registrations,
 * and {@code anchorDisposer} owns everything bound to the current anchor and is
 * rebuilt on rebind.
 *
 * <h2>Sizing</h2>
 * The popup window follows its scene root's <em>preferred</em> size
 * ({@code PopupControl}'s own min/pref/max properties have no layout consumer),
 * so the resolved width and max-height are applied to an internal shell pane
 * wrapped around the content — never to the content itself, whose min/pref/max
 * stay under user / CSS control. The shell also draws the popup card (style class
 * {@code rx-popup}: fill, outline, radius, shadow) around the content, inside its
 * padding, so every popup looks the same; the content inside should be transparent.
 * Positioning measures the shell around the content, padding included. Apart from
 * the fixed width of
 * {@link RXPopupWidthMode#MATCH_ANCHOR_WIDTH}, the shell gets only bounds (a
 * minimum width, a maximum height), so the window follows the content's size as
 * it grows and shrinks. Positioning measures the content's preferred size
 * bounded by its own min/max — the size the shell actually gives it.
 *
 * <h2>Content bounds contract</h2>
 * {@code PopupWindow} natively tracks the scene root's {@code boundsInLocal}:
 * every invalidation immediately resizes and repositions the OS window. The
 * content subtree must therefore never leak child bounds outside itself, even
 * transiently — an un-laid-out skin created mid-event (a fresh {@code ListView}
 * exposes its placeholder at negative y and default-sized scroll bars), an
 * unbounded halo, or an animated transform all show up as a visible
 * native-window jump. Consumers that rebuild content mid-event must clip the
 * offending node or settle it ({@code applyCss()} + {@code layout()}) before
 * returning to the event loop. Bounds-affecting animations on the content are the
 * deliberate exception, and every popup here leans on the same guarantee to make
 * them safe: {@code PopupControl} anchors at {@code CONTENT_TOP_LEFT} (never
 * overridden), so the window movement caused by the content's own bounds changing
 * is cancelled out and the content's layout origin stays put. That covers only
 * that one source of movement — the framework autofix near a screen edge, and any
 * gap between the measured preferred size and the actual one, still shift the
 * popup. What differs per consumer is whether the window resize is the intended
 * effect (a dropdown unfolding out of its anchor) or a tolerated side effect (a
 * grow entrance, whose surface shrinks inside the unscaled shell, so only its
 * shadow reaches the window at all).
 *
 * <p>The optional {@link #setArrowVisible(boolean) arrow} is the shell's own
 * unmanaged child outside the card, the same kind of extent as the shadow: it
 * grows the window through {@code boundsInLocal} but not the layout bounds, so the
 * card stays where positioning puts it.
 *
 * <h2>Entrance</h2>
 * The popup window shows at once by default. With {@code -rx-animated: true} on
 * the card it fades in when it opens, over the card's
 * {@code -rx-animation-duration} (150 ms by default); a duration of zero or less
 * shows it at once. The fade runs on the window's opacity, not on the content,
 * so it leaves the content's bounds, and with them the OS window's size and
 * position, alone. There is no exit animation: the window hides at once. A
 * rebind while showing re-shows the window without the fade, and an owner that
 * closes the popup and opens it elsewhere in one step can skip it with
 * {@link #suppressNextEntrance()}.
 *
 * <h2>Showing again while hiding</h2>
 * JavaFX goes on working on a hidden window after {@code WINDOW_HIDDEN} and the
 * window's showing listeners: it releases the scene and the native window, then
 * the owner listeners. A show asked for in between, such as from the
 * {@link #setOnHidden(Runnable) hidden callback}, is logically showing at once,
 * and the window opens as soon as that hide is over, before the call that hid the
 * window returns. A popup whose anchor is in another popup opens on the next turn
 * of the event loop instead: that popup may be hiding its child popups one by
 * one. A {@link #hide()} before then cancels the show and runs the hidden
 * callback.
 *
 * <p>Not thread-safe; use on the JavaFX Application Thread.
 */
public final class RXPopupSupport {

    // ==================== Constants ====================

    private static final RXPlacement DEFAULT_PLACEMENT = RXPlacement.BOTTOM_START;
    private static final RXPopupWidthMode DEFAULT_WIDTH_MODE = RXPopupWidthMode.PREFER_ANCHOR_WIDTH;
    private static final boolean DEFAULT_ANIMATED = false;
    private static final Duration DEFAULT_ANIMATION_DURATION = Duration.millis(150);

    // ==================== Fields ====================

    private final Region content;
    // Resolved geometry lands on this wrapper (see the class-level Sizing note).
    private final PopupShell shell;
    // Every hide, whoever starts it (a press outside, the owner going away, a
    // parent popup, this support), goes through hide(); when super.hide()
    // returns, JavaFX has finished with the window.
    private final PopupControl popup = new PopupControl() {
        @Override
        public void hide() {
            boolean nested = windowHiding;
            windowHiding = true;
            try {
                super.hide();
            } finally {
                windowHiding = nested;
            }
            // A rebind's own hide is followed by its own show on the new anchor.
            if (!nested && !suppressOnHidden) {
                openPending();
            }
        }
    };
    private final EventHandler<WindowEvent> popupHiddenHandler = this::handlePopupHidden;

    /** Anchor-independent cleanup (WINDOW_HIDDEN handler, popup skin, content-size listeners). */
    private final SkinDisposer lifecycleDisposer = new SkinDisposer();
    /** Cleanup bound to the current anchor; rebuilt on each rebind. */
    private SkinDisposer anchorDisposer;

    private Node anchor;
    // Window-move reposition is tracked separately from the anchor listeners: the
    // anchor node's window can change without an anchor rebind, and SkinDisposer has
    // no per-item unregister, so a stable listener + the tracked window are used.
    private final InvalidationListener repositionListener = observable -> requestReposition();
    private Window listenerWindow;

    private RXPlacement placement = DEFAULT_PLACEMENT;
    private RXPopupWidthMode widthMode = DEFAULT_WIDTH_MODE;
    private double offsetX;
    private double offsetY;

    // Screen-point (context-menu) mode: the popup anchors to a point instead of the
    // owner's bounds, modeled as a zero-size degenerate anchor rectangle. The point
    // is kept in the owner's local coordinates, so it moves with the owner and its
    // window like a node anchor does; null when the owner could not map it.
    private boolean pointMode;
    private Point2D pointInOwner;

    private Runnable onHidden;
    private boolean suppressOnHidden;
    private boolean disposed;

    // Set while the popup window's hide() runs; a show made then would be torn
    // down by the rest of the hide.
    private boolean windowHiding;
    // A show asked for while the window was being hidden, opened once it is done.
    private boolean showPending;

    // The fade-in of the window; null when none is running.
    private Timeline entrance;
    // The next opening of the window shows at full opacity at once.
    private boolean entranceSuppressed;

    private final ReadOnlyBooleanWrapper showing = new ReadOnlyBooleanWrapper(this, "showing", false);
    private final ReadOnlyBooleanWrapper hover = new ReadOnlyBooleanWrapper(this, "hover", false);
    private final ReadOnlyBooleanWrapper openAbove = new ReadOnlyBooleanWrapper(this, "openAbove", false);
    private final ReadOnlyDoubleWrapper pivotX = new ReadOnlyDoubleWrapper(this, "pivotX", 0.0);
    private final ReadOnlyDoubleWrapper pivotY = new ReadOnlyDoubleWrapper(this, "pivotY", 0.0);

    // ==================== Constructor ====================

    /**
     * Creates a popup support hosting the given content region.
     *
     * @param content the popup content; must not be {@code null}
     * @throws NullPointerException if {@code content} is {@code null}
     */
    public RXPopupSupport(Region content) {
        this.content = Objects.requireNonNull(content, "content");
        this.shell = new PopupShell(content);
        // Backstop only: reconfigure() already clamps the content into the anchor
        // node's screen visual bounds using preferred sizes; the framework autofix
        // re-clamps with the window's actual bounds against the anchor point's
        // screen. On the normal path it is a no-op — it steps in when the actual
        // size differs from the measured prefs (or a fullscreen stage changes the
        // screen-bounds source). Its anchor rewrite does not feed back into
        // reconfigure, so the two clamps cannot oscillate.
        popup.setAutoFix(true);
        popup.setAutoHide(true);
        popup.setHideOnEscape(true);
        popup.setConsumeAutoHidingEvents(false);
        popup.setSkin(new ContentPopupSkin(popup, shell));
        popup.addEventHandler(WindowEvent.WINDOW_HIDDEN, popupHiddenHandler);
        lifecycleDisposer.registerDisposeTask(
                () -> popup.removeEventHandler(WindowEvent.WINDOW_HIDDEN, popupHiddenHandler));
        lifecycleDisposer.registerDisposeTask(() -> popup.setSkin(null));
        lifecycleDisposer.registerDisposeTask(() -> shell.getChildren().remove(content));
        // The popup tracks the content's size; a size change means re-clamp / re-flip.
        lifecycleDisposer.registerListener(content.widthProperty(), this::requestReposition);
        lifecycleDisposer.registerListener(content.heightProperty(), this::requestReposition);
        // The scene itself is entered and exited only where the pointer crosses the
        // window's edge; moves between the nodes inside, or onto the shadow where
        // no node is under it, keep it entered.
        Scene popupScene = popup.getScene();
        EventHandler<MouseEvent> entered = event -> hover.set(true);
        EventHandler<MouseEvent> exited = event -> hover.set(false);
        popupScene.addEventHandler(MouseEvent.MOUSE_ENTERED, entered);
        popupScene.addEventHandler(MouseEvent.MOUSE_EXITED, exited);
        lifecycleDisposer.registerDisposeTask(() -> {
            popupScene.removeEventHandler(MouseEvent.MOUSE_ENTERED, entered);
            popupScene.removeEventHandler(MouseEvent.MOUSE_EXITED, exited);
        });
    }

    // ==================== Lifecycle ====================

    /**
     * Binds the anchor (installing reposition + auto-close tracking) and shows the
     * popup. When already showing on a different anchor this behaves like
     * {@link #setAnchor(Node)} (hide + re-show with the new owner). A {@code null}
     * anchor is ignored.
     *
     * @param anchor the node to anchor to
     */
    public void show(Node anchor) {
        if (disposed || anchor == null) {
            return;
        }
        pointMode = false;
        if (anchor != this.anchor && showing.get() && popup.isShowing()) {
            // The framework ownerNode (CSS parent chain, auto-hide owner exemption,
            // tree-showing tracking) has no public setter: migrating anchors while
            // showing must go through the rebind's hide + re-show.
            setAnchor(anchor);
            return;
        }
        bindAnchor(anchor);
        showInternal();
    }

    /**
     * Shows the popup at a screen point (context-menu placement), owned by
     * {@code owner}. The point is treated as a zero-size degenerate anchor
     * rectangle: flip / shift / collision and RTL still apply. It is kept relative
     * to the owner, so the popup follows when the owner or its window moves. The
     * owner is bound for scene / window / tree-showing auto-close / auto-hide
     * exemption. A {@code null} owner is ignored. A popup showing on this owner
     * stays at its current point when the owner cannot map the new one (its
     * transform is scaled to zero, for example).
     *
     * @param owner   the node whose window hosts and owns the popup
     * @param screenX the anchor x in screen coordinates
     * @param screenY the anchor y in screen coordinates
     */
    public void show(Node owner, double screenX, double screenY) {
        if (disposed || owner == null) {
            return;
        }
        Point2D point = owner.screenToLocal(screenX, screenY);
        if (point == null && owner == anchor && showing.get() && popup.isShowing()) {
            // The move cannot happen; closing for it would report a close nobody asked for.
            return;
        }
        pointMode = true;
        pointInOwner = point;
        if (owner != this.anchor && showing.get() && popup.isShowing()) {
            // Same owner-migration constraint as show(Node): rebind via hide + re-show.
            suppressOnHidden = true;
            try {
                popup.hide();
            } finally {
                suppressOnHidden = false;
            }
            // The show below opens the window again, on the new owner.
            showPending = false;
            entranceSuppressed = true;
        }
        bindAnchor(owner);
        showInternal();
    }

    /**
     * Rebinds to a new anchor. A move of the same node is handled by the
     * reposition listeners and is not a rebind. Rebinding a different node while
     * showing hides and re-shows the popup with the new owner (the framework's
     * {@code ownerNode} has no public setter and drives the CSS parent chain and
     * the auto-hide owner exemption), keeping logical {@code showing} true across
     * the transition.
     *
     * @param newAnchor the new anchor node
     */
    public void setAnchor(Node newAnchor) {
        if (disposed || newAnchor == anchor) {
            return;
        }
        boolean wasShowing = showing.get() && popup.isShowing();
        if (wasShowing) {
            suppressOnHidden = true;
            try {
                popup.hide();
            } finally {
                // A hide listener that throws must not leave the flag stuck,
                // which would silently swallow every future onHidden.
                suppressOnHidden = false;
            }
            // The show below opens the window again, on the new anchor.
            showPending = false;
        }
        bindAnchor(newAnchor);
        if (wasShowing) {
            // The popup has been on screen all along: no second entrance.
            entranceSuppressed = true;
            showInternal();
        }
    }

    /**
     * Hides the popup. Logical {@code showing} becomes {@code false} and, unless
     * suppressed, the {@code onHidden} callback runs via the window's
     * {@code WINDOW_HIDDEN} event. A show still waiting for an earlier hide to end
     * is cancelled, and the callback runs at once.
     */
    public void hide() {
        if (disposed) {
            return;
        }
        showing.set(false);
        if (showPending && !popup.isShowing()) {
            // The window has not opened again yet; the host still hears of the close.
            showPending = false;
            notifyHidden();
            return;
        }
        showPending = false;
        if (popup.isShowing()) {
            popup.hide();
        }
    }

    /**
     * Makes the next opening of the popup window skip the entrance fade, for an
     * owner that closes the popup and opens it again elsewhere in one step, such
     * as a popover moving to another anchor. Used up by the next show.
     */
    public void suppressNextEntrance() {
        entranceSuppressed = true;
    }

    /**
     * Returns the logical showing state.
     *
     * @return {@code true} if the popup is logically showing
     */
    public boolean isShowing() {
        return showing.get();
    }

    /**
     * Returns the logical showing state as a read-only property. This is the
     * support's own state, not a direct mirror of {@code PopupWindow.showing};
     * an anchor rebind does not surface a transient {@code false}.
     *
     * @return the read-only showing property
     */
    public ReadOnlyBooleanProperty showingProperty() {
        return showing.getReadOnlyProperty();
    }

    /**
     * Returns whether the pointer is over the popup window.
     *
     * @return {@code true} while the pointer is over the popup window
     * @see #hoverProperty()
     */
    public boolean isHover() {
        return hover.get();
    }

    /**
     * Whether the pointer is over the popup window, its shadow and arrow included.
     * The window holds the pixels its shadow paints, so the pointer there leaves
     * whatever lies under it in the owner window, even with no node of the popup
     * under it. Turns {@code false} when the window hides, which sends no exit.
     *
     * @return the read-only hover property
     */
    public ReadOnlyBooleanProperty hoverProperty() {
        return hover.getReadOnlyProperty();
    }

    /**
     * Recomputes the popup position and size for the current anchor. A no-op when
     * not showing.
     */
    public void requestReposition() {
        reconfigure();
    }

    /**
     * Returns whether the last resolved geometry placed a vertical-family popup
     * above the anchor (the flip case); {@code false} for below or the side
     * family. Consumers use it for direction-aware visuals (e.g. the suggestion
     * popup's entrance pivot). Updated on every reposition; keeps its last value
     * while hidden.
     *
     * @return {@code true} when the popup opens above the anchor
     */
    public boolean isOpenAbove() {
        return openAbove.get();
    }

    /**
     * Returns the {@link #isOpenAbove() open-above} state as a read-only property.
     *
     * @return the read-only open-above property
     */
    public ReadOnlyBooleanProperty openAboveProperty() {
        return openAbove.getReadOnlyProperty();
    }

    /**
     * Returns the horizontal transform origin for a grow entrance, in the card's
     * local coordinates (the shell around the content, padding included): the
     * anchor's alignment edge (or center, under center
     * alignment) projected onto the popup and clamped into {@code [0, width]}.
     * Consumers use it together with {@link #getPivotY()} so the popup grows out of
     * the point nearest its trigger for every placement, orientation, flip, and
     * screen clamp. Updated on every reposition; keeps its last value while hidden.
     *
     * @return the entrance pivot x
     */
    public double getPivotX() {
        return pivotX.get();
    }

    /**
     * Returns the {@link #getPivotX() entrance pivot x} as a read-only property.
     *
     * @return the read-only pivot-x property
     */
    public ReadOnlyDoubleProperty pivotXProperty() {
        return pivotX.getReadOnlyProperty();
    }

    /**
     * Returns the vertical transform origin for a grow entrance, in the card's
     * local coordinates (the shell around the content, padding included): the
     * anchor edge nearest the popup (for the vertical
     * family) or the alignment edge (for the side family), projected onto the popup
     * and clamped into {@code [0, height]}. Because it comes from the resolved
     * geometry rather than the laid-out node, it is already correct for a menu
     * capped to the available height, whose cap only reaches the node one layout
     * pass later. Updated on every reposition; keeps its last value while hidden.
     *
     * @return the entrance pivot y
     */
    public double getPivotY() {
        return pivotY.get();
    }

    /**
     * Returns the {@link #getPivotY() entrance pivot y} as a read-only property.
     *
     * @return the read-only pivot-y property
     */
    public ReadOnlyDoubleProperty pivotYProperty() {
        return pivotY.getReadOnlyProperty();
    }

    /**
     * Releases all resources. Unbinds the hidden callback first so hiding the
     * window does not call back into the host, then hides the popup, then disposes
     * the anchor and lifecycle registrations (the latter clears the popup skin).
     *
     * <p>The logical {@link #showingProperty() showing} state is deliberately
     * <em>not</em> flipped to {@code false}: a disposed support fires no further
     * callbacks, and a host being replaced (skin swap) keeps its control-level
     * showing state so the next skin can re-open the popup from it. A host that
     * mirrors this property into its own state must reset that mirror itself
     * (see {@code RXChipInputSkin}).
     */
    public void dispose() {
        if (disposed) {
            return;
        }
        disposed = true;
        onHidden = null;
        suppressOnHidden = true;
        showPending = false;
        if (popup.isShowing()) {
            popup.hide();
        }
        if (anchorDisposer != null) {
            anchorDisposer.dispose();
            anchorDisposer = null;
        }
        detachWindowListeners();
        lifecycleDisposer.dispose();
        anchor = null;
    }

    // ==================== Positioning config ====================

    /**
     * Sets the preferred placement (default {@code BOTTOM_START}). {@code null}
     * restores the default.
     *
     * @param placement the preferred placement
     */
    public void setPlacement(RXPlacement placement) {
        this.placement = (placement == null) ? DEFAULT_PLACEMENT : placement;
        requestReposition();
    }

    /**
     * Sets the gap from the anchor. For the vertical placement family the gap is
     * {@code offsetY} (with {@code offsetX} a horizontal nudge); for the side
     * family the roles swap. With the arrow shown, the gap runs from the anchor to
     * the arrow's tip.
     *
     * @param offsetX horizontal offset
     * @param offsetY vertical offset
     */
    public void setOffset(double offsetX, double offsetY) {
        this.offsetX = offsetX;
        this.offsetY = offsetY;
        requestReposition();
    }

    /**
     * Sets the width strategy (default {@code PREFER_ANCHOR_WIDTH}). {@code null}
     * restores the default.
     *
     * @param mode the width mode
     */
    public void setWidthMode(RXPopupWidthMode mode) {
        this.widthMode = (mode == null) ? DEFAULT_WIDTH_MODE : mode;
        requestReposition();
    }

    // ==================== Close semantics ====================

    /**
     * Sets whether the popup auto-hides on outside interaction (default
     * {@code true}).
     *
     * @param value auto-hide flag
     */
    public void setAutoHide(boolean value) {
        popup.setAutoHide(value);
    }

    /**
     * Sets whether Escape hides the popup (default {@code true}).
     *
     * @param value hide-on-escape flag
     */
    public void setHideOnEscape(boolean value) {
        popup.setHideOnEscape(value);
    }

    /**
     * Sets whether auto-hiding events are consumed (default {@code false}, so the
     * closing click still reaches the underlying content, matching combo box /
     * context menu behavior).
     *
     * @param value consume flag
     */
    public void setConsumeAutoHidingEvents(boolean value) {
        popup.setConsumeAutoHidingEvents(value);
    }

    /**
     * Sets the callback invoked on every hide path (auto-hide, Escape, programmatic
     * hide, owner detach), driven by the window's {@code WINDOW_HIDDEN} event, and
     * by a {@link #hide()} that cancels a show still waiting for a hide to end. The
     * host uses it to pull its own showing state back.
     *
     * @param callback the hidden callback, or {@code null}
     */
    public void setOnHidden(Runnable callback) {
        this.onHidden = callback;
    }

    // ==================== Appearance ====================

    /**
     * Adds a style class to the popup window (e.g. {@code "rx-suggestion-popup"}),
     * an ancestor of the shell and the content for per-popup styling.
     *
     * @param styleClass the popup style class; {@code null} is ignored
     */
    public void setPopupStyleClass(String styleClass) {
        if (styleClass != null && !popup.getStyleClass().contains(styleClass)) {
            popup.getStyleClass().add(styleClass);
        }
    }

    /**
     * Returns the style classes of the popup window, the list
     * {@link #setPopupStyleClass(String)} adds to. The window is the parent of the
     * shell, so a class here can restyle one popup's card
     * ({@code .my-popup > .rx-popup}).
     *
     * @return the modifiable style class list of the popup window
     */
    public ObservableList<String> getPopupStyleClass() {
        return popup.getStyleClass();
    }

    /**
     * Sets whether the card shows an arrow pointing at the anchor (default
     * {@code false}). The arrow ({@code .rx-popup > .arrow}) sits outside the card
     * on the edge facing the anchor and points at the middle of the stretch where
     * the anchor and the card overlap, clear of the card's corners. The shell
     * carries {@code :arrow-top}, {@code :arrow-bottom}, {@code :arrow-left} or
     * {@code :arrow-right} for that edge, as seen on the screen. While the arrow
     * is shown the popup's root node is not mirrored under a right-to-left owner;
     * the content keeps the anchor's orientation. While off, the shell has no
     * arrow node and no arrow pseudo-class, and the popup sits where it would
     * without this switch.
     *
     * @param value whether to show the arrow
     */
    public void setArrowVisible(boolean value) {
        if (disposed || value == shell.isArrowShown()) {
            return;
        }
        if (value && shell.arrow == null) {
            // CSS sizes the arrow, possibly only after the first positioning, and
            // may resize it while open. The depth sets the card's distance from the
            // anchor, and the arrow is a layout root of its own (unmanaged), so a
            // new size reaches neither without a nudge: repositioning aims the
            // arrow again, which lays the shell out.
            Region arrow = shell.createArrow();
            lifecycleDisposer.registerListener(arrow.prefWidthProperty(), this::requestReposition);
            lifecycleDisposer.registerListener(arrow.prefHeightProperty(), this::requestReposition);
        }
        // A right-to-left popup scene mirrors its root about the window's center,
        // which moves the card whenever the window reaches further out on one side
        // than the other, as it does with the arrow on a side edge. The content
        // carries the anchor's orientation itself, so the root can stay
        // left-to-right. Pinned on the root, not the scene: a scene orientation
        // change applies CSS at once, before the popup has an owner to resolve the
        // card's colors through.
        popup.getScene().getRoot().setNodeOrientation(value ? NodeOrientation.LEFT_TO_RIGHT : NodeOrientation.INHERIT);
        shell.setArrowShown(value);
        requestReposition();
    }

    // ==================== Internal ====================

    private void bindAnchor(Node newAnchor) {
        if (newAnchor == anchor && anchorDisposer != null) {
            return;
        }
        if (anchorDisposer != null) {
            anchorDisposer.dispose();
        }
        detachWindowListeners();
        anchorDisposer = new SkinDisposer();
        anchor = newAnchor;
        if (newAnchor == null) {
            return;
        }
        // Keep the popup glued to the anchor as it moves / resizes within its scene
        // (boundsInParent covers own position + size; localToSceneTransform covers
        // ancestor-driven moves). Window x/y/size are tracked separately at show time.
        // Both properties are lazy: they notify only while valid and become valid
        // again only when read. Nothing else reads them (reconfigure uses
        // localToScreen), so an invalidation listener would fire once and then go
        // silent; a change listener reads the new value on every invalidation.
        anchorDisposer.registerListener(newAnchor.boundsInParentProperty(),
                (obs, oldValue, newValue) -> requestReposition());
        anchorDisposer.registerListener(newAnchor.localToSceneTransformProperty(),
                (obs, oldValue, newValue) -> requestReposition());
        // Auto-close when the anchor leaves the scene / its window hides. Explicit
        // ownership (new + dispose), not the shared RXTreeShowingProperty.of(node).
        RXTreeShowingProperty tracker = new RXTreeShowingProperty(newAnchor);
        anchorDisposer.registerListener(tracker, () -> {
            if (!tracker.get()) {
                hide();
            }
        });
        anchorDisposer.registerDisposeTask(tracker::dispose);
    }

    private void showInternal() {
        boolean fade = !entranceSuppressed;
        entranceSuppressed = false;
        if (anchor == null) {
            // Reached when a rebind cleared the anchor while showing (the window
            // hide was suppressed): roll the host back explicitly so logical
            // showing and onHidden stay consistent with the other failure paths.
            notifyHidden();
            return;
        }
        Scene scene = anchor.getScene();
        // The isShowing check matters: PopupWindow.showImpl silently refuses to
        // show against a non-showing root window, which would leave logical
        // showing stuck at true (localToScreen is non-null there, just NaN).
        if (scene == null || scene.getWindow() == null || !scene.getWindow().isShowing()
                || anchorScreenBounds() == null) {
            if (popup.isShowing()) {
                // Already on screen, such as a move to a point the owner cannot map
                // (a non-invertible transform): close the window like any hide, so
                // it does not stay up after logical showing has turned false.
                hide();
                return;
            }
            // Cannot show: roll the host back via onHidden.
            notifyHidden();
            return;
        }
        // Flip logical showing on only once the show will actually proceed, so a
        // failed show does not surface a transient true->false on showingProperty().
        showing.set(true);
        // A showing listener may have hidden or disposed the popup, or rebound it to
        // no anchor; this show is then over.
        if (disposed || !showing.get() || anchor == null) {
            return;
        }
        if (windowHiding) {
            showPending = true;
            // The entrance is decided when the window opens.
            entranceSuppressed = !fade;
            return;
        }
        showPending = false;
        // Mirror the anchor's effective orientation so START/END and content flip under RTL.
        content.setNodeOrientation(anchor.getEffectiveNodeOrientation());
        boolean opening = !popup.isShowing();
        if (opening) {
            // Transparent from the start, so the first frame does not flash before
            // the fade; also overwrites whatever a stopped fade left behind.
            popup.setOpacity(fade ? 0.0 : 1.0);
            Bounds anchorScreen = anchorScreenBounds();
            // Provisional anchor below the node; reconfigure once the popup is measured.
            popup.show(anchor, anchorScreen.getMinX(), anchorScreen.getMaxY());
        }
        installWindowListeners(scene.getWindow());
        reconfigure();
        if (opening && fade) {
            playEntrance();
        }
    }

    // Showing the window ran a CSS pass, so the duration is the styled one.
    private void playEntrance() {
        Duration duration = shell.getAnimationDuration();
        if (!shell.isAnimated() || duration == null || duration.isUnknown() || duration.isIndefinite()
                || !duration.greaterThan(Duration.ZERO)) {
            popup.setOpacity(1.0);
            return;
        }
        // A fade stopped in this frame can still get this frame's pulse and write
        // into, or finish over, a window that has since been hidden and shown again.
        // It drives its own level, which reaches the window only while it is current.
        DoubleProperty level = new SimpleDoubleProperty(0.0);
        Timeline fade = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(level, 0.0)),
                new KeyFrame(duration, new KeyValue(level, 1.0, Interpolator.EASE_OUT)));
        level.addListener((obs, oldValue, newValue) -> {
            if (entrance == fade) {
                popup.setOpacity(newValue.doubleValue());
            }
        });
        fade.setOnFinished(event -> {
            if (entrance == fade) {
                entrance = null;
            }
        });
        entrance = fade;
        fade.play();
    }

    private void stopEntrance() {
        if (entrance != null) {
            entrance.stop();
            entrance = null;
        }
        popup.setOpacity(1.0);
    }

    private void reconfigure() {
        if (disposed || !showing.get() || anchor == null || !popup.isShowing()) {
            return;
        }
        Bounds anchorScreen = anchorScreenBounds();
        if (anchorScreen == null) {
            return;
        }
        Screen screen = screenFor(anchorScreen);
        Rectangle2D visual = screen.getVisualBounds();
        // Measure the size the shell will actually give the content (its pref bounded
        // by its own min / max, as StackPane does), so the visible content, not just
        // the window, lands on the anchor when the content's max is below its pref.
        // The shell's padding (the card edge) is part of the popup's size.
        double insetW = shell.snappedLeftInset() + shell.snappedRightInset();
        double insetH = shell.snappedTopInset() + shell.snappedBottomInset();
        double naturalW = insetW + bounded(content.minWidth(-1), content.prefWidth(-1), content.maxWidth(-1));
        // Measure height at the width the popup will actually take, so width-dependent
        // (wrapping) content still yields a correct flip / max-height decision.
        double resolvedWidth = RXPopupGeometry.resolveWidth(widthMode, anchorScreen.getWidth(), naturalW);
        double contentWidth = Math.max(0.0, resolvedWidth - insetW);
        double naturalH = insetH + bounded(content.minHeight(contentWidth), content.prefHeight(contentWidth),
                content.maxHeight(contentWidth));
        boolean rtl = anchor.getEffectiveNodeOrientation() == NodeOrientation.RIGHT_TO_LEFT;
        // The arrow stands out of the card by its depth; the card moves away by as
        // much, so the gap still ends at the arrow's tip.
        double gapX = offsetX;
        double gapY = offsetY;
        if (shell.isArrowShown()) {
            double depth = shell.arrowDepth(facingEdge(placement));
            if (placement.isVertical()) {
                gapY += depth;
            } else {
                gapX += depth;
            }
        }
        RXPopupGeometry.Result result = RXPopupGeometry.resolve(
                anchorScreen.getMinX(), anchorScreen.getMinY(),
                anchorScreen.getWidth(), anchorScreen.getHeight(),
                naturalW, naturalH,
                visual.getMinX(), visual.getMinY(), visual.getMaxX(), visual.getMaxY(),
                placement, widthMode, gapX, gapY, rtl,
                screen.getOutputScaleX(), screen.getOutputScaleY());
        applyWidth(result.width, anchorScreen.getWidth());
        // The cap is a bound, not a fixed size: the window follows the shell's
        // computed pref height, bounded by this max, so it shrinks again when the
        // content does. RXPopupGeometry.USE_COMPUTED_SIZE == Region.USE_COMPUTED_SIZE
        // (-1), so an uncapped result clears the bound.
        shell.setMaxHeight(result.maxHeight);
        popup.setAnchorX(result.anchorX);
        popup.setAnchorY(result.anchorY);
        openAbove.set(placement.isVertical() && !result.after);
        pivotX.set(result.pivotX);
        pivotY.set(result.pivotY);
        if (shell.isArrowShown()) {
            if (placement.isVertical()) {
                shell.aimArrow(opposite(result.side), anchorScreen.getMinX() - result.anchorX, anchorScreen.getWidth());
            } else {
                shell.aimArrow(opposite(result.side), anchorScreen.getMinY() - result.anchorY,
                        anchorScreen.getHeight());
            }
        }
    }

    // The card edge facing the anchor when the popup opens on its preferred side.
    private static Side facingEdge(RXPlacement placement) {
        if (placement.isVertical()) {
            return placement.prefersAfter() ? Side.TOP : Side.BOTTOM;
        }
        return placement.prefersAfter() ? Side.LEFT : Side.RIGHT;
    }

    private static Side opposite(Side side) {
        switch (side) {
            case TOP:
                return Side.BOTTOM;
            case BOTTOM:
                return Side.TOP;
            case LEFT:
                return Side.RIGHT;
            case RIGHT:
            default:
                return Side.LEFT;
        }
    }

    private static double bounded(double min, double pref, double max) {
        return Math.min(Math.max(pref, min), Math.max(min, max));
    }

    private void applyWidth(double width, double anchorWidth) {
        switch (widthMode) {
            case MATCH_ANCHOR_WIDTH:
                shell.setMinWidth(width);
                shell.setPrefWidth(width);
                shell.setMaxWidth(width);
                break;
            case PREFER_ANCHOR_WIDTH:
                // Floor at the anchor width, not at the resolved width: a floor at
                // max(anchor, content) would hold the window wide after the content
                // shrinks. The popup root's pref computation bounds the shell's pref
                // by its min, so the floor reaches the window size.
                shell.setMinWidth(anchorWidth);
                shell.setPrefWidth(Region.USE_COMPUTED_SIZE);
                shell.setMaxWidth(Region.USE_COMPUTED_SIZE);
                break;
            case PREF_CONTENT:
            default:
                shell.setMinWidth(Region.USE_COMPUTED_SIZE);
                shell.setPrefWidth(Region.USE_COMPUTED_SIZE);
                shell.setMaxWidth(Region.USE_COMPUTED_SIZE);
                break;
        }
    }

    private void installWindowListeners(Window window) {
        if (window == listenerWindow) {
            return;
        }
        detachWindowListeners();
        listenerWindow = window;
        if (window != null) {
            window.xProperty().addListener(repositionListener);
            window.yProperty().addListener(repositionListener);
            window.widthProperty().addListener(repositionListener);
            window.heightProperty().addListener(repositionListener);
        }
    }

    private void detachWindowListeners() {
        if (listenerWindow != null) {
            listenerWindow.xProperty().removeListener(repositionListener);
            listenerWindow.yProperty().removeListener(repositionListener);
            listenerWindow.widthProperty().removeListener(repositionListener);
            listenerWindow.heightProperty().removeListener(repositionListener);
            listenerWindow = null;
        }
    }

    private void openPending() {
        if (!showPending) {
            return;
        }
        Window window = anchor == null || anchor.getScene() == null ? null : anchor.getScene().getWindow();
        if (window instanceof PopupWindow) {
            // That popup may be hiding its child popups one by one, and showing
            // this one again now would add to the list it is going through.
            Platform.runLater(this::openPendingNow);
            return;
        }
        openPendingNow();
    }

    private void openPendingNow() {
        if (!showPending) {
            return;
        }
        showPending = false;
        if (!disposed && showing.get()) {
            showInternal();
        }
    }

    private void handlePopupHidden(WindowEvent event) {
        // Every hide path converges here; drop the owner-window listeners before
        // the suppress check so even a rebind's hide releases the window and a
        // hidden popup never pins this object island to a long-lived window
        // (showInternal reinstalls them on the next show).
        detachWindowListeners();
        // A window that closes under the pointer sends no exit.
        hover.set(false);
        stopEntrance();
        if (suppressOnHidden) {
            return;
        }
        notifyHidden();
    }

    private void notifyHidden() {
        showing.set(false);
        if (onHidden != null) {
            onHidden.run();
        }
    }

    private Bounds anchorScreenBounds() {
        if (pointMode) {
            // Zero-size degenerate anchor rect at the point, mapped from the owner.
            Point2D screen = pointInOwner == null ? null : anchor.localToScreen(pointInOwner);
            return screen == null ? null : new BoundingBox(screen.getX(), screen.getY(), 0.0, 0.0);
        }
        return anchor.localToScreen(anchor.getBoundsInLocal());
    }

    private static Screen screenFor(Bounds anchorScreen) {
        List<Screen> screens = Screen.getScreensForRectangle(
                anchorScreen.getMinX(), anchorScreen.getMinY(),
                Math.max(1.0, anchorScreen.getWidth()),
                Math.max(1.0, anchorScreen.getHeight()));
        return screens.isEmpty() ? Screen.getPrimary() : screens.get(0);
    }

    // ==================== Popup shell ====================

    /**
     * Popup shell that draws the popup card and supplies the RxControls stylesheet as
     * a user-agent stylesheet, so the popup's own containers are styled without it
     * entering the cascade at author origin — an author-origin copy would override
     * colors the application set in code on controls inside the popup.
     *
     * <p>It also lays out the optional arrow. The arrow is styled pointing up, as on
     * the card's top edge: its width is the base along the edge and its height the
     * depth. CSS rotates it about its center for the other edges, so the placement
     * here moves the rotated box, not the styled one, onto the edge. The base sits
     * on the inner side of the card's padding (the card's edge band), so the
     * arrow's fill covers that stretch of the outline and its stroke joins it.
     */
    private static final class PopupShell extends StackPane {

        private static final PseudoClass ARROW_TOP = PseudoClass.getPseudoClass("arrow-top");
        private static final PseudoClass ARROW_BOTTOM = PseudoClass.getPseudoClass("arrow-bottom");
        private static final PseudoClass ARROW_LEFT = PseudoClass.getPseudoClass("arrow-left");
        private static final PseudoClass ARROW_RIGHT = PseudoClass.getPseudoClass("arrow-right");

        // Created on first use: popups without an arrow never get the node.
        private Region arrow;
        // The card edge facing the anchor; null until aimed.
        private Side arrowEdge;
        // The anchor along that edge, measured from the card's start.
        private double arrowAnchorStart;
        private double arrowAnchorExtent;

        private static final CssMetaData<PopupShell, Boolean> ANIMATED =
                new CssMetaData<>("-rx-animated", BooleanConverter.getInstance(), DEFAULT_ANIMATED) {
                    @Override
                    public boolean isSettable(PopupShell node) {
                        return !node.animated.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(PopupShell node) {
                        return (StyleableProperty<Boolean>) node.animated;
                    }
                };

        private static final CssMetaData<PopupShell, Duration> ANIMATION_DURATION =
                new CssMetaData<>("-rx-animation-duration", DurationConverter.getInstance(),
                        DEFAULT_ANIMATION_DURATION) {
                    @Override
                    public boolean isSettable(PopupShell node) {
                        return !node.animationDuration.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Duration> getStyleableProperty(PopupShell node) {
                        return (StyleableProperty<Duration>) node.animationDuration;
                    }
                };

        private static final List<CssMetaData<? extends Styleable, ?>> CSS_META_DATA;

        static {
            List<CssMetaData<? extends Styleable, ?>> list = new ArrayList<>(StackPane.getClassCssMetaData());
            list.add(ANIMATED);
            list.add(ANIMATION_DURATION);
            CSS_META_DATA = Collections.unmodifiableList(list);
        }

        // Whether the window fades in when the popup opens, and over how long.
        private final BooleanProperty animated = new SimpleStyleableBooleanProperty(
                ANIMATED, this, "animated", DEFAULT_ANIMATED);
        private final ObjectProperty<Duration> animationDuration = new SimpleStyleableObjectProperty<>(
                ANIMATION_DURATION, this, "animationDuration", DEFAULT_ANIMATION_DURATION);

        private PopupShell(Region content) {
            super(content);
            // Also a token root: a popup may hang off any node, one with no RX
            // control around it to define the card's colors.
            getStyleClass().add("rx-popup");
        }

        @Override
        public String getUserAgentStylesheet() {
            return RXResources.USER_AGENT_STYLESHEET;
        }

        @Override
        public List<CssMetaData<? extends Styleable, ?>> getCssMetaData() {
            return CSS_META_DATA;
        }

        private boolean isAnimated() {
            return animated.get();
        }

        private Duration getAnimationDuration() {
            return animationDuration.get();
        }

        private boolean isArrowShown() {
            return arrow != null && arrow.getParent() == this;
        }

        private Region createArrow() {
            arrow = RXSizing.lockToPrefSize(new Region());
            arrow.getStyleClass().add("arrow");
            arrow.setManaged(false);
            return arrow;
        }

        private void setArrowShown(boolean shown) {
            if (shown == isArrowShown()) {
                return;
            }
            if (shown) {
                getChildren().add(arrow);
            } else {
                getChildren().remove(arrow);
                aimArrow(null, 0.0, 0.0);
            }
        }

        // How far the arrow stands out of the card on the given edge.
        private double arrowDepth(Side edge) {
            return Math.max(0.0, snapSizeY(arrow.prefHeight(-1)) - edgeBand(edge));
        }

        private void aimArrow(Side edge, double anchorStart, double anchorExtent) {
            arrowEdge = edge;
            arrowAnchorStart = anchorStart;
            arrowAnchorExtent = anchorExtent;
            pseudoClassStateChanged(ARROW_TOP, edge == Side.TOP);
            pseudoClassStateChanged(ARROW_BOTTOM, edge == Side.BOTTOM);
            pseudoClassStateChanged(ARROW_LEFT, edge == Side.LEFT);
            pseudoClassStateChanged(ARROW_RIGHT, edge == Side.RIGHT);
            requestLayout();
        }

        @Override
        protected void layoutChildren() {
            super.layoutChildren();
            if (isArrowShown() && arrowEdge != null) {
                layoutArrow();
            }
        }

        private void layoutArrow() {
            double base = snapSizeX(arrow.prefWidth(-1));
            double depth = snapSizeY(arrow.prefHeight(-1));
            arrow.resize(base, depth);
            Side edge = arrowEdge;
            boolean across = edge == Side.TOP || edge == Side.BOTTOM;
            double length = across ? getWidth() : getHeight();
            double center = RXPopupGeometry.arrowCenter(arrowAnchorStart, arrowAnchorExtent, 0.0, length,
                    cornerRadius(edge) + base / 2.0);
            center = across ? snapPositionX(center) : snapPositionY(center);
            double band = edgeBand(edge);
            switch (edge) {
                case TOP:
                    arrow.relocate(center - base / 2.0, band - depth);
                    break;
                case BOTTOM:
                    arrow.relocate(center - base / 2.0, getHeight() - band);
                    break;
                case LEFT:
                    arrow.relocate(band - (depth + base) / 2.0, center - depth / 2.0);
                    break;
                case RIGHT:
                default:
                    arrow.relocate(getWidth() - band + (depth - base) / 2.0, center - depth / 2.0);
                    break;
            }
        }

        // The card's padding on that edge, rounded up to whole device pixels: the
        // outline is drawn unsnapped, so at a fractional scale it partly covers one
        // more row of pixels, which the arrow's fill has to cover too.
        private double edgeBand(Side edge) {
            switch (edge) {
                case TOP:
                    return snapSizeY(getInsets().getTop());
                case BOTTOM:
                    return snapSizeY(getInsets().getBottom());
                case LEFT:
                    return snapSizeX(getInsets().getLeft());
                case RIGHT:
                default:
                    return snapSizeX(getInsets().getRight());
            }
        }

        // The larger corner radius at the two ends of the edge, over every
        // background layer. Percentage radii make an elliptical card with no
        // straight stretch for the arrow, so they are read as pixels.
        private double cornerRadius(Side edge) {
            Background background = getBackground();
            double radius = 0.0;
            if (background == null) {
                return radius;
            }
            for (BackgroundFill fill : background.getFills()) {
                CornerRadii r = fill.getRadii();
                switch (edge) {
                    case TOP:
                        radius = Math.max(radius,
                                Math.max(r.getTopLeftHorizontalRadius(), r.getTopRightHorizontalRadius()));
                        break;
                    case BOTTOM:
                        radius = Math.max(radius,
                                Math.max(r.getBottomLeftHorizontalRadius(), r.getBottomRightHorizontalRadius()));
                        break;
                    case LEFT:
                        radius = Math.max(radius,
                                Math.max(r.getTopLeftVerticalRadius(), r.getBottomLeftVerticalRadius()));
                        break;
                    case RIGHT:
                    default:
                        radius = Math.max(radius,
                                Math.max(r.getTopRightVerticalRadius(), r.getBottomRightVerticalRadius()));
                        break;
                }
            }
            return radius;
        }
    }

    // ==================== Popup skin ====================

    private static final class ContentPopupSkin implements Skin<PopupControl> {

        private PopupControl popup;
        private Region node;

        private ContentPopupSkin(PopupControl popup, Region node) {
            this.popup = popup;
            this.node = node;
        }

        @Override
        public PopupControl getSkinnable() {
            return popup;
        }

        @Override
        public Node getNode() {
            return node;
        }

        @Override
        public void dispose() {
            popup = null;
            node = null;
        }
    }
}
