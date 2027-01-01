package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXDialogEvent;
import io.github.leewyatt.rxcontrols.internal.DialogAccess;
import io.github.leewyatt.rxcontrols.internal.DialogLayer;
import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.skins.RXDialogSkin;

import javafx.animation.Interpolator;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ObjectPropertyBase;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.value.WritableValue;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.CssMetaData;
import javafx.css.PseudoClass;
import javafx.css.Styleable;
import javafx.css.StyleableBooleanProperty;
import javafx.css.StyleableDoubleProperty;
import javafx.css.StyleableObjectProperty;
import javafx.css.StyleableProperty;
import javafx.css.converter.BooleanConverter;
import javafx.css.converter.DurationConverter;
import javafx.css.converter.EnumConverter;
import javafx.css.converter.SizeConverter;
import javafx.event.EventHandler;
import javafx.event.EventType;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Control;
import javafx.scene.control.Skin;
import javafx.scene.layout.Region;
import javafx.util.Callback;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/**
 * An in-scene, modal-by-default overlay dialog. {@code RXDialog} is not added to
 * the scene graph by the application; it is shown through {@link #show(Node)},
 * which puts it into the nearest {@link RXOverlayPane} above the given node, as a
 * centered card on a dimmed backdrop that covers that pane. Showing state is the
 * read-only source of truth {@link #showingProperty() showing}, driven by
 * {@code show*} / {@code close*}.
 *
 * <p>The card hosts the {@link #contentProperty() content} node (often an
 * {@link RXDialogContent}, or any bare {@code Node}) above an action bar the skin
 * builds from {@link #getButtonTypes() buttonTypes}. Clicking an action button,
 * pressing ESC, clicking the backdrop, or pressing the optional
 * {@link #closeButtonVisibleProperty() close (X) button} all flow
 * through one vetoable gate: a {@code CLOSE_REQUEST}
 * {@link RXDialogEvent} fires first (consume it to keep the dialog open); if not
 * vetoed, the {@link #resultProperty() result} is computed from the candidate
 * {@link ButtonType} via {@link #resultConverterProperty() resultConverter}, a
 * {@code HIDING} event fires, the close transition plays, and only after
 * {@code HIDDEN} is the result delivered to {@link #resultHandlerProperty() resultHandler}.</p>
 *
 * <pre>{@code
 * RXDialog<ButtonType> dialog = new RXDialog<>();
 * dialog.setContent(new RXDialogContent("Delete file?", "This cannot be undone."));
 * dialog.getButtonTypes().setAll(ButtonType.CANCEL, ButtonType.OK);
 * dialog.setResultHandler(result -> { if (result == ButtonType.OK) delete(); });
 * dialog.show(anyNodeInTheScene);
 * }</pre>
 *
 * <p>The result is delivered asynchronously through {@code resultHandler}; there is
 * no blocking {@code showAndWait()}.</p>
 *
 * @param <R> the result type produced by {@link #resultConverterProperty() resultConverter}
 */
public class RXDialog<R> extends Control {

    // ==================== Close Reason ====================

    /**
     * Why an {@code RXDialog} close was
     * requested. Carried on the {@code CLOSE_REQUEST} / {@code HIDING} /
     * {@code HIDDEN}
     * {@link RXDialogEvent} so a
     * handler can tell an explicit button choice apart from a dismissal.
     */
    public enum CloseReason {

        /**
         * The user clicked one of the dialog's action buttons (built from a
         * {@code ButtonType}). The candidate button type is that button's type.
         */
        ACTION_BUTTON,

        /**
         * The user pressed ESC. The candidate button type is the cancel-type button
         * in {@code buttonTypes}, if any, else {@code null}.
         */
        ESCAPE,

        /**
         * The user clicked the dimmed backdrop outside the card. The candidate button
         * type is the cancel-type button in {@code buttonTypes}, if any, else
         * {@code null}.
         */
        BACKDROP,

        /**
         * The user pressed the card's close (X) button, with the mouse, the keyboard or
         * assistive technology. The candidate button type is the cancel-type button in
         * {@code buttonTypes}, if any, else {@code null}.
         */
        CLOSE_BUTTON,

        /**
         * The application called {@code close()} or {@code close(ButtonType)}. The
         * candidate button type is whatever was passed (or {@code null}).
         */
        PROGRAMMATIC
    }

    // ==================== Nested Types ====================

    /**
     * How the dialog lays out the action buttons it builds from its
     * {@code buttonTypes}.
     */
    public enum ActionsLayout {

        /**
         * A plain {@link io.github.leewyatt.rxcontrols.layout.RXBox RXBox} row of buttons in
         * {@code buttonTypes} order, fully styled by CSS on the {@code .actions}
         * sub-structure: alignment ({@code -fx-alignment}), spacing ({@code -fx-spacing}),
         * and axis ({@code -fx-orientation}, e.g. a vertical full-width stack). For
         * equal-width buttons, give them an explicit {@code -fx-pref-width} in CSS. The
         * default; the theme aligns it to the trailing edge.
         */
        BOX,

        /**
         * Native {@code ButtonBar}: buttons are ordered per the OS convention
         * (e.g. Windows {@code OK|Cancel}, macOS {@code Cancel|OK}) and aligned to the
         * trailing edge.
         */
        PLATFORM
    }

    /**
     * Where the dialog card appears from when it opens; closing plays the same motion
     * in reverse. {@link #CENTER} scales the card up from a slightly smaller size, and
     * the four edge values slide it in from that edge. Every origin also fades the card.
     */
    public enum TransitionOrigin {

        /**
         * The card scales up from a slightly smaller size while fading in (and the
         * reverse on close). The default.
         */
        CENTER,

        /**
         * The card slides in from the left edge (by its own width) while fading in.
         */
        LEFT,

        /**
         * The card slides in from the right edge (by its own width) while fading in.
         */
        RIGHT,

        /**
         * The card slides in from the top edge (by its own height) while fading in.
         */
        TOP,

        /**
         * The card slides in from the bottom edge (by its own height) while fading in.
         */
        BOTTOM
    }

    // ==================== Constants ====================

    /**
     * Default transition origin: the card scales and fades in from the center.
     */
    public static final TransitionOrigin DEFAULT_TRANSITION_ORIGIN = TransitionOrigin.CENTER;

    /**
     * Default action-button layout (a CSS-styled {@code RXBox} row).
     */
    public static final ActionsLayout DEFAULT_ACTIONS_LAYOUT = ActionsLayout.BOX;

    /**
     * Default show/hide animation enabled state.
     */
    private static final boolean DEFAULT_ANIMATED = true;

    /**
     * Default show/hide animation duration.
     */
    private static final Duration DEFAULT_ANIMATION_DURATION = Duration.millis(250.0);

    /**
     * Default show/hide animation interpolator, also the {@code null} fallback.
     */
    public static final Interpolator DEFAULT_ANIMATION_INTERPOLATOR = Interpolator.EASE_BOTH;

    private static final boolean DEFAULT_MODAL = true;
    private static final boolean DEFAULT_CLOSE_ON_ESCAPE = true;
    private static final boolean DEFAULT_CLOSE_ON_BACKDROP_CLICK = true;
    private static final boolean DEFAULT_CLOSE_BUTTON_VISIBLE = false;
    private static final boolean DEFAULT_RESIZE_ENABLED = false;
    private static final boolean DEFAULT_DRAG_ENABLED = false;

    /**
     * Default card minimum width (the lower bound of a width resize). A fixed floor —
     * wrapped content reflows horizontally, so this prevents a sliver-narrow card without
     * risking overflow.
     */
    public static final double DEFAULT_MIN_CARD_WIDTH = 280.0;
    private static final boolean DEFAULT_SHOWING = false;

    private static final String DEFAULT_STYLE_CLASS = "rx-dialog";

    private static final PseudoClass SHOWING_PSEUDO_CLASS = PseudoClass.getPseudoClass("showing");
    private static final PseudoClass HAS_CLOSE_BUTTON_PSEUDO_CLASS = PseudoClass.getPseudoClass("has-close-button");

    static {
        DialogAccess.install(new DialogAccess.Bridge() {
            @Override
            public void hideCompleted(RXDialog<?> dialog) {
                dialog.hideCompleted();
            }
        });
    }

    // ==================== Close gate context ====================

    // Captured when a non-vetoed close starts (requestClose) and replayed once the
    // close transition completes (hideCompleted), so HIDDEN carries the same payload
    // and resultHandler receives the result computed at close time.
    private ButtonType pendingButtonType;
    private CloseReason pendingCloseReason;
    private R pendingResult;
    // True between a non-vetoed requestClose and the matching hideCompleted: a
    // second close request in between is ignored, and hideCompleted acts only on
    // a close in flight.
    private boolean hideInProgress;
    // True while a requestClose pass is on the stack, so a re-entrant close()/requestClose()
    // from a CLOSE_REQUEST / HIDING handler or a result listener is a no-op (no recursion,
    // no second close sequence).
    private boolean closeGateActive;

    // ==================== Constructors ====================

    /**
     * Creates an empty dialog with default settings (centered, modal, animated).
     */
    public RXDialog() {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        // The card takes the focus, not the dialog.
        ((StyleableProperty<Boolean>) (WritableValue<Boolean>) focusTraversableProperty())
                .applyStyle(null, Boolean.FALSE);
        setAccessibleRole(AccessibleRole.DIALOG);
        // Region's constructor flips pickOnBounds to TRUE (unlike Node's false), so
        // this scene-filling control would swallow every mouse event even when
        // non-modal. With it off, picking falls back to geometry — the control
        // paints no background, so blocking is owned by the parts that should own
        // it: the backdrop (mouse-transparent unless the top-most modal dialog's) and the card.
        setPickOnBounds(false);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXDialogSkin(this);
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
     * <p>The card takes the focus, not the dialog, so the dialog is not focus
     * traversable.</p>
     */
    @Override
    protected Boolean getInitialFocusTraversable() {
        return Boolean.FALSE;
    }

    // ==================== Content ====================

    // The RXDialogAware content currently holding our back-reference, so it can be
    // cleared when the content changes.
    private RXDialogAware awareContent;

    private final ObjectProperty<Node> content = new SimpleObjectProperty<>(this, "content") {
        @Override
        protected void invalidated() {
            // Inject this dialog into RXDialogAware content (clearing the previous one) so the
            // content — e.g. an RXDialogContent header close button — can drive the dialog.
            // The tracked field is updated before each updateDialog notification so a re-entrant
            // setContent (from a dialogProperty listener) always observes a consistent state.
            RXDialogAware previous = awareContent;
            awareContent = null;
            if (previous != null) {
                previous.updateDialog(null);
            }
            if (get() instanceof RXDialogAware aware) {
                // A node lives in one place: if it is another dialog's tracked content, release
                // it from that dialog so the prior owner never later nulls this injection.
                RXDialog<?> prior = aware.getDialog();
                if (prior != null && prior != RXDialog.this) {
                    prior.releaseAwareContent(aware);
                }
                awareContent = aware;
                aware.updateDialog(RXDialog.this);
            }
        }
    };

    // Invoked by another dialog that is taking over this aware node as its content, so this
    // dialog stops tracking it and never later clears the new owner's injection.
    private void releaseAwareContent(RXDialogAware aware) {
        if (awareContent == aware) {
            awareContent = null;
        }
    }

    /**
     * The card's main content node — an {@link RXDialogContent} or any bare
     * {@code Node}. May be {@code null} for an empty card. The skin renders
     * the content above the action bar built from {@link #getButtonTypes() buttonTypes}.
     * {@code RXDialogContent} supplies standard padding and leaves room for
     * the optional close button. A bare node controls its own spacing.
     *
     * <p>If the content implements {@link RXDialogAware} (as {@link RXDialogContent}
     * does), this dialog injects itself into it while it is the content, so the
     * content can drive the dialog.</p>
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
     * @param value the content node, or {@code null}
     */
    public final void setContent(Node value) {
        content.set(value);
    }

    // ==================== Result ====================

    private final ObjectProperty<R> result = new SimpleObjectProperty<>(this, "result");

    /**
     * The dialog's result. Set by the close gate from the candidate
     * {@link ButtonType} via {@link #resultConverterProperty() resultConverter}, or
     * pre-set by the application. Unlike the native {@code Dialog}, setting it does
     * <strong>not</strong> close the dialog — closing is always explicit (an action
     * button, ESC, backdrop, close button, or {@code close*}).
     *
     * @return the result property
     */
    public final ObjectProperty<R> resultProperty() {
        return result;
    }

    /**
     * Returns the current result.
     *
     * @return the result, or {@code null}
     */
    public final R getResult() {
        return result.get();
    }

    /**
     * Sets the result without closing the dialog.
     *
     * @param value the result, or {@code null}
     */
    public final void setResult(R value) {
        result.set(value);
    }

    // ==================== Result Converter ====================

    private final ObjectProperty<Callback<ButtonType, R>> resultConverter =
            new SimpleObjectProperty<>(this, "resultConverter");

    /**
     * Maps the candidate {@link ButtonType} of a close to the dialog's result. When
     * {@code null}, the candidate button type is used as the result directly (an
     * unchecked cast, valid when {@code R} is {@code ButtonType} / {@code Object}).
     * The candidate may be {@code null} (ESC / backdrop / programmatic close with no
     * cancel button), in which case the converter receives {@code null}.
     *
     * @return the result converter property
     */
    public final ObjectProperty<Callback<ButtonType, R>> resultConverterProperty() {
        return resultConverter;
    }

    /**
     * Returns the result converter.
     *
     * @return the result converter, or {@code null}
     */
    public final Callback<ButtonType, R> getResultConverter() {
        return resultConverter.get();
    }

    /**
     * Sets the result converter.
     *
     * @param value the result converter, or {@code null}
     */
    public final void setResultConverter(Callback<ButtonType, R> value) {
        resultConverter.set(value);
    }

    // ==================== On Result ====================

    private final ObjectProperty<Consumer<R>> resultHandler = new SimpleObjectProperty<>(this, "resultHandler");

    /**
     * Called once with the result after the dialog has fully hidden ({@code HIDDEN}
     * has fired). Never called for a vetoed close. This is the asynchronous
     * replacement for a blocking {@code showAndWait()}.
     *
     * @return the result-handler property
     */
    public final ObjectProperty<Consumer<R>> resultHandlerProperty() {
        return resultHandler;
    }

    /**
     * Returns the result handler.
     *
     * @return the result handler, or {@code null}
     */
    public final Consumer<R> getResultHandler() {
        return resultHandler.get();
    }

    /**
     * Sets the result handler.
     *
     * @param value the result handler, or {@code null}
     */
    public final void setResultHandler(Consumer<R> value) {
        resultHandler.set(value);
    }

    // ==================== Button Types ====================

    private final ObservableList<ButtonType> buttonTypes = FXCollections.observableArrayList();

    /**
     * The button types the skin renders as an action bar at the bottom of the card,
     * laid out per {@link #actionsLayoutProperty() actionsLayout}. Empty means no
     * action bar; put a custom action row inside {@link #contentProperty() content}
     * instead.
     *
     * @return the live, modifiable list of button types
     */
    public final ObservableList<ButtonType> getButtonTypes() {
        return buttonTypes;
    }

    // ==================== Actions Layout ====================

    private final ObjectProperty<ActionsLayout> actionsLayout =
            new StyleableObjectProperty<>(DEFAULT_ACTIONS_LAYOUT) {
                @Override
                public CssMetaData<? extends Styleable, ActionsLayout> getCssMetaData() {
                    return StyleableProperties.ACTIONS_LAYOUT;
                }

                @Override
                public Object getBean() {
                    return RXDialog.this;
                }

                @Override
                public String getName() {
                    return "actionsLayout";
                }
            };

    /**
     * How the action buttons built from {@link #getButtonTypes() buttonTypes} are laid
     * out. {@link ActionsLayout#BOX} (default) is a CSS-styled {@code RXBox} row
     * in {@code buttonTypes} order; {@link ActionsLayout#PLATFORM} uses the native
     * {@code ButtonBar} (OS order, trailing-aligned). A {@code null} value resolves to
     * {@link #DEFAULT_ACTIONS_LAYOUT} at the use site.
     *
     * @return the actions-layout property
     */
    public final ObjectProperty<ActionsLayout> actionsLayoutProperty() {
        return actionsLayout;
    }

    /**
     * Returns the action-button layout.
     *
     * @return the action-button layout
     */
    public final ActionsLayout getActionsLayout() {
        return actionsLayout.get();
    }

    /**
     * Sets the action-button layout.
     *
     * @param value the action-button layout, or {@code null} to fall back to the default
     */
    public final void setActionsLayout(ActionsLayout value) {
        actionsLayout.set(value);
    }

    // ==================== Showing ====================

    private final ReadOnlyBooleanWrapper showing =
            new ReadOnlyBooleanWrapper(this, "showing", DEFAULT_SHOWING) {
                @Override
                protected void invalidated() {
                    pseudoClassStateChanged(SHOWING_PSEUDO_CLASS, get());
                }
            };

    /**
     * Whether the dialog is shown ({@code true}) or hidden ({@code false}). The
     * read-only, committed source of truth, driven through {@code show*} /
     * {@code close*}, not written directly. The skin observes it to run the
     * transition and the {@code :showing} pseudo-class tracks it.
     *
     * @return the read-only showing property
     */
    public final ReadOnlyBooleanProperty showingProperty() {
        return showing.getReadOnlyProperty();
    }

    /**
     * Returns whether the dialog is shown.
     *
     * @return {@code true} if the dialog is shown
     */
    public final boolean isShowing() {
        return showing.get();
    }

    // ==================== Owner ====================

    private final ObjectProperty<Node> owner = new SimpleObjectProperty<>(this, "owner");

    /**
     * The node the dialog is shown for: it shows in the nearest {@link RXOverlayPane}
     * above this node. Set automatically by {@link #show(Node)}; may also be set ahead
     * of a no-arg {@link #show()}.
     *
     * @return the owner property
     */
    public final ObjectProperty<Node> ownerProperty() {
        return owner;
    }

    /**
     * Returns the owner node.
     *
     * @return the owner node, or {@code null}
     */
    public final Node getOwner() {
        return owner.get();
    }

    /**
     * Sets the owner node.
     *
     * @param value the owner node, or {@code null}
     */
    public final void setOwner(Node value) {
        owner.set(value);
    }

    // ==================== Modal ====================

    private final BooleanProperty modal = new SimpleBooleanProperty(this, "modal", DEFAULT_MODAL);

    /**
     * Whether the dialog is modal. A modal dialog shows the dimmed, input-blocking
     * backdrop, traps focus, and steals focus on show / restores it on hide; focus that
     * has moved outside the dialog's {@link RXOverlayPane} by then stays where it is,
     * unless it went into a {@code SubScene}. A non-modal dialog shows no backdrop and
     * leaves the content below it interactive.
     *
     * <p>Among dialogs stacked in one pane, only the top-most modal dialog shows the
     * backdrop. A non-modal dialog shown above a modal one floats over that backdrop: it
     * takes focus on show and gives it back on hide, and Tab stays in whichever card holds
     * focus.</p>
     *
     * <p>When a modal dialog contains another {@code RXOverlayPane} with its own
     * modal dialog, Tab and Shift+Tab stay in the inner card while it has focus.
     * From the outer card, traversal skips controls behind the inner backdrop
     * and can enter the foreground card. These guarantees apply only when the
     * focused node and both dialogs are connected by ordinary parent links
     * without an intervening {@code SubScene}.</p>
     *
     * @return the modal property
     */
    public final BooleanProperty modalProperty() {
        return modal;
    }

    /**
     * Returns whether the dialog is modal.
     *
     * @return whether the dialog is modal
     */
    public final boolean isModal() {
        return modal.get();
    }

    /**
     * Sets whether the dialog is modal.
     *
     * @param value whether the dialog is modal
     */
    public final void setModal(boolean value) {
        modal.set(value);
    }

    // ==================== Close On Escape ====================

    private final BooleanProperty closeOnEscape =
            new SimpleBooleanProperty(this, "closeOnEscape", DEFAULT_CLOSE_ON_ESCAPE);

    /**
     * Whether pressing ESC while the dialog is shown requests a close
     * ({@link CloseReason#ESCAPE}). The focused control comes first: an ESC it
     * uses, for example to close its open drop-down or to clear a text
     * selection, does not close the dialog. In a text field with a
     * {@code TextFormatter}, ESC first closes the field's own drop-down, such as
     * autocomplete suggestions, then restores the committed text; when there is
     * neither, it requests the close, before the field's own event filters see
     * it. A list or tree, an editable table, and a menu button whose
     * menu is closed are treated the same way. While a cell is edited, ESC first
     * cancels the edit, also from a formatted text field in the cell.
     *
     * <p>In a number field of this library, such as {@link RXDecimalField} or
     * {@link RXNumberSpinner}, the filters and handlers of the field come before
     * the close, unless the field is in a JavaFX list, tree or editable table.</p>
     *
     * <p>When several dialogs are on the focused node's parent chain, only the
     * innermost one can close on ESC. Disabling ESC there leaves the enclosing
     * dialogs open. This lookup stops at a {@code SubScene} boundary.</p>
     *
     * @return the close-on-escape property
     */
    public final BooleanProperty closeOnEscapeProperty() {
        return closeOnEscape;
    }

    /**
     * Returns whether ESC requests a close.
     *
     * @return whether ESC closes the dialog
     */
    public final boolean isCloseOnEscape() {
        return closeOnEscape.get();
    }

    /**
     * Sets whether ESC requests a close.
     *
     * @param value whether ESC closes the dialog
     */
    public final void setCloseOnEscape(boolean value) {
        closeOnEscape.set(value);
    }

    // ==================== Close On Backdrop Click ====================

    private final BooleanProperty closeOnBackdropClick =
            new SimpleBooleanProperty(this, "closeOnBackdropClick", DEFAULT_CLOSE_ON_BACKDROP_CLICK);

    /**
     * Whether clicking the backdrop (the dimmed area outside the card) requests a
     * close. Only effective while modal (a non-modal dialog has no backdrop). With stacked
     * dialogs, the setting of the dialog that shows the backdrop decides.
     *
     * @return the close-on-backdrop-click property
     */
    public final BooleanProperty closeOnBackdropClickProperty() {
        return closeOnBackdropClick;
    }

    /**
     * Returns whether a backdrop click requests a close.
     *
     * @return whether a backdrop click closes the dialog
     */
    public final boolean isCloseOnBackdropClick() {
        return closeOnBackdropClick.get();
    }

    /**
     * Sets whether a backdrop click requests a close.
     *
     * @param value whether a backdrop click closes the dialog
     */
    public final void setCloseOnBackdropClick(boolean value) {
        closeOnBackdropClick.set(value);
    }

    // ==================== Close Button Visible ====================

    private final BooleanProperty closeButtonVisible = new StyleableBooleanProperty(DEFAULT_CLOSE_BUTTON_VISIBLE) {
        @Override
        protected void invalidated() {
            pseudoClassStateChanged(HAS_CLOSE_BUTTON_PSEUDO_CLASS, get());
        }

        @Override
        public CssMetaData<? extends Styleable, Boolean> getCssMetaData() {
            return StyleableProperties.CLOSE_BUTTON_VISIBLE;
        }

        @Override
        public Object getBean() {
            return RXDialog.this;
        }

        @Override
        public String getName() {
            return "closeButtonVisible";
        }
    };

    /**
     * Whether the skin overlays a close (X) button at the card's trailing top corner.
     * Default {@code false}. The button is dialog chrome — it works over any content
     * (a bare node or an {@link RXDialogContent}) and closes the dialog through the
     * vetoable gate (reason {@link CloseReason#CLOSE_BUTTON}). It is a regular button:
     * Tab reaches it after the content and before the action buttons, and it never takes
     * the initial focus when the dialog opens. For a custom close
     * affordance, hide this and place your own node in a content's trailing slot (for
     * example {@link RXDialogContent#headerTrailingProperty() RXDialogContent.headerTrailing}).
     *
     * @return the close-button-visible property
     */
    public final BooleanProperty closeButtonVisibleProperty() {
        return closeButtonVisible;
    }

    /**
     * Returns whether the close (X) button is shown.
     *
     * @return whether the close button is shown
     */
    public final boolean isCloseButtonVisible() {
        return closeButtonVisible.get();
    }

    /**
     * Sets whether the close (X) button is shown.
     *
     * @param value whether the close button is shown
     */
    public final void setCloseButtonVisible(boolean value) {
        closeButtonVisible.set(value);
    }

    // ==================== Resize Enabled ====================

    // Named resizeEnabled, not resizable: Node.isResizable() is an existing layout-contract
    // method (Region returns true so the DialogLayer can stretch this control to fill the
    // overlay pane). Overriding it with a user-gesture flag would collapse the backdrop, so the
    // end-user-resize capability gets its own name.
    private final BooleanProperty resizeEnabled =
            new SimpleBooleanProperty(this, "resizeEnabled", DEFAULT_RESIZE_ENABLED);

    /**
     * Whether the user can resize the card by dragging its edges and corners
     * ({@code false} by default). The skin shows the eight resize cursors over the
     * border zones and grows / shrinks the card within its
     * {@link #minCardWidthProperty() card size bounds} ({@code minCardWidth} /
     * {@code maxCardWidth} / {@code minCardHeight} / {@code maxCardHeight}) and the
     * available scene; the elevation shadow is never clipped. Only effective while the
     * dialog is shown and not animating. Turning it
     * off cancels an in-progress resize and stops new ones, but keeps the card at its
     * current size; the size resets to automatic only when the dialog has fully hidden.
     *
     * @return the user-resizable property
     */
    public final BooleanProperty resizeEnabledProperty() {
        return resizeEnabled;
    }

    /**
     * Returns whether the card is user-resizable.
     *
     * @return whether the card is user-resizable
     */
    public final boolean isResizeEnabled() {
        return resizeEnabled.get();
    }

    /**
     * Sets whether the card is user-resizable.
     *
     * @param value whether the card is user-resizable
     */
    public final void setResizeEnabled(boolean value) {
        resizeEnabled.set(value);
    }

    // ==================== Drag Enabled ====================

    private final BooleanProperty dragEnabled =
            new SimpleBooleanProperty(this, "dragEnabled", DEFAULT_DRAG_ENABLED);

    /**
     * Whether the user can move the card by dragging its top (title) band
     * ({@code false} by default). The skin clamps the card so it always stays within
     * the overlay pane; presses on the close (X) button or other interactive header nodes
     * are excluded so they keep working. Only effective while the dialog is shown and
     * not animating. Turning it off cancels an in-progress drag and stops new ones,
     * but keeps the card at its current position; the position recenters only when the
     * dialog has fully hidden.
     *
     * @return the user-draggable property
     */
    public final BooleanProperty dragEnabledProperty() {
        return dragEnabled;
    }

    /**
     * Returns whether the card is user-draggable.
     *
     * @return whether the card is user-draggable
     */
    public final boolean isDragEnabled() {
        return dragEnabled.get();
    }

    /**
     * Sets whether the card is user-draggable.
     *
     * @param value whether the card is user-draggable
     */
    public final void setDragEnabled(boolean value) {
        dragEnabled.set(value);
    }

    // ==================== Card size bounds ====================

    // These six properties drive the dialog card's own min / pref / max width and height
    // (the skin binds the card's size properties to them), so they bound an interactive
    // resize and set the card's initial size. They are the card's bounds, deliberately NOT
    // the control's Region min/max (the control fills its overlay pane to back the backdrop). A value
    // of USE_COMPUTED_SIZE (-1) means "compute from content" (pref) / "no bound" (max); the
    // skin clamps with the same boundedSize contract used for layout, so an inverted
    // min > max never throws (min wins).

    private final DoubleProperty minCardWidth = new StyleableDoubleProperty(DEFAULT_MIN_CARD_WIDTH) {
        @Override
        protected void invalidated() {
            requestLayout();
        }

        @Override
        public CssMetaData<? extends Styleable, Number> getCssMetaData() {
            return StyleableProperties.MIN_CARD_WIDTH;
        }

        @Override
        public Object getBean() {
            return RXDialog.this;
        }

        @Override
        public String getName() {
            return "minCardWidth";
        }
    };

    /**
     * The card's minimum width — the lower bound when the user shrinks the card by
     * dragging. Defaults to {@link #DEFAULT_MIN_CARD_WIDTH}. {@code USE_COMPUTED_SIZE}
     * ({@code -1}) lets the content drive the minimum.
     *
     * @return the card minimum-width property
     */
    public final DoubleProperty minCardWidthProperty() {
        return minCardWidth;
    }

    /**
     * Returns the card minimum width.
     *
     * @return the card minimum width
     */
    public final double getMinCardWidth() {
        return minCardWidth.get();
    }

    /**
     * Sets the card minimum width.
     *
     * @param value the card minimum width, or {@code USE_COMPUTED_SIZE} to compute from content
     */
    public final void setMinCardWidth(double value) {
        minCardWidth.set(value);
    }

    private final DoubleProperty prefCardWidth = new StyleableDoubleProperty(Region.USE_COMPUTED_SIZE) {
        @Override
        protected void invalidated() {
            requestLayout();
        }

        @Override
        public CssMetaData<? extends Styleable, Number> getCssMetaData() {
            return StyleableProperties.PREF_CARD_WIDTH;
        }

        @Override
        public Object getBean() {
            return RXDialog.this;
        }

        @Override
        public String getName() {
            return "prefCardWidth";
        }
    };

    /**
     * The card's preferred (initial) width before any resize. Defaults to
     * {@code USE_COMPUTED_SIZE} ({@code -1}), which sizes the card to its content.
     *
     * @return the card preferred-width property
     */
    public final DoubleProperty prefCardWidthProperty() {
        return prefCardWidth;
    }

    /**
     * Returns the card preferred width.
     *
     * @return the card preferred width
     */
    public final double getPrefCardWidth() {
        return prefCardWidth.get();
    }

    /**
     * Sets the card preferred width.
     *
     * @param value the card preferred width, or {@code USE_COMPUTED_SIZE} to size to content
     */
    public final void setPrefCardWidth(double value) {
        prefCardWidth.set(value);
    }

    private final DoubleProperty maxCardWidth = new StyleableDoubleProperty(Region.USE_COMPUTED_SIZE) {
        @Override
        protected void invalidated() {
            requestLayout();
        }

        @Override
        public CssMetaData<? extends Styleable, Number> getCssMetaData() {
            return StyleableProperties.MAX_CARD_WIDTH;
        }

        @Override
        public Object getBean() {
            return RXDialog.this;
        }

        @Override
        public String getName() {
            return "maxCardWidth";
        }
    };

    /**
     * The card's maximum width — the upper bound when the user grows the card by dragging.
     * Defaults to {@code USE_COMPUTED_SIZE} ({@code -1}), i.e. no bound beyond the available
     * scene.
     *
     * @return the card maximum-width property
     */
    public final DoubleProperty maxCardWidthProperty() {
        return maxCardWidth;
    }

    /**
     * Returns the card maximum width.
     *
     * @return the card maximum width
     */
    public final double getMaxCardWidth() {
        return maxCardWidth.get();
    }

    /**
     * Sets the card maximum width.
     *
     * @param value the card maximum width, or {@code USE_COMPUTED_SIZE} for no bound
     */
    public final void setMaxCardWidth(double value) {
        maxCardWidth.set(value);
    }

    private final DoubleProperty minCardHeight = new StyleableDoubleProperty(Region.USE_COMPUTED_SIZE) {
        @Override
        protected void invalidated() {
            requestLayout();
        }

        @Override
        public CssMetaData<? extends Styleable, Number> getCssMetaData() {
            return StyleableProperties.MIN_CARD_HEIGHT;
        }

        @Override
        public Object getBean() {
            return RXDialog.this;
        }

        @Override
        public String getName() {
            return "minCardHeight";
        }
    };

    /**
     * The card's minimum height — the lower bound when the user shrinks the card by
     * dragging. Defaults to {@code USE_COMPUTED_SIZE} ({@code -1}): the content drives the
     * minimum, so the card never shrinks below the height its content needs and the action
     * bar can't be pushed outside the card. (Unlike width, content height can't reflow, so a
     * fixed floor below the content would overflow.) Set a positive value for a taller floor.
     *
     * @return the card minimum-height property
     */
    public final DoubleProperty minCardHeightProperty() {
        return minCardHeight;
    }

    /**
     * Returns the card minimum height.
     *
     * @return the card minimum height
     */
    public final double getMinCardHeight() {
        return minCardHeight.get();
    }

    /**
     * Sets the card minimum height.
     *
     * @param value the card minimum height, or {@code USE_COMPUTED_SIZE} to compute from content
     */
    public final void setMinCardHeight(double value) {
        minCardHeight.set(value);
    }

    private final DoubleProperty prefCardHeight = new StyleableDoubleProperty(Region.USE_COMPUTED_SIZE) {
        @Override
        protected void invalidated() {
            requestLayout();
        }

        @Override
        public CssMetaData<? extends Styleable, Number> getCssMetaData() {
            return StyleableProperties.PREF_CARD_HEIGHT;
        }

        @Override
        public Object getBean() {
            return RXDialog.this;
        }

        @Override
        public String getName() {
            return "prefCardHeight";
        }
    };

    /**
     * The card's preferred (initial) height before any resize. Defaults to
     * {@code USE_COMPUTED_SIZE} ({@code -1}), which sizes the card to its content.
     *
     * @return the card preferred-height property
     */
    public final DoubleProperty prefCardHeightProperty() {
        return prefCardHeight;
    }

    /**
     * Returns the card preferred height.
     *
     * @return the card preferred height
     */
    public final double getPrefCardHeight() {
        return prefCardHeight.get();
    }

    /**
     * Sets the card preferred height.
     *
     * @param value the card preferred height, or {@code USE_COMPUTED_SIZE} to size to content
     */
    public final void setPrefCardHeight(double value) {
        prefCardHeight.set(value);
    }

    private final DoubleProperty maxCardHeight = new StyleableDoubleProperty(Region.USE_COMPUTED_SIZE) {
        @Override
        protected void invalidated() {
            requestLayout();
        }

        @Override
        public CssMetaData<? extends Styleable, Number> getCssMetaData() {
            return StyleableProperties.MAX_CARD_HEIGHT;
        }

        @Override
        public Object getBean() {
            return RXDialog.this;
        }

        @Override
        public String getName() {
            return "maxCardHeight";
        }
    };

    /**
     * The card's maximum height — the upper bound when the user grows the card by dragging.
     * Defaults to {@code USE_COMPUTED_SIZE} ({@code -1}), i.e. no bound beyond the available
     * scene.
     *
     * @return the card maximum-height property
     */
    public final DoubleProperty maxCardHeightProperty() {
        return maxCardHeight;
    }

    /**
     * Returns the card maximum height.
     *
     * @return the card maximum height
     */
    public final double getMaxCardHeight() {
        return maxCardHeight.get();
    }

    /**
     * Sets the card maximum height.
     *
     * @param value the card maximum height, or {@code USE_COMPUTED_SIZE} for no bound
     */
    public final void setMaxCardHeight(double value) {
        maxCardHeight.set(value);
    }

    // ==================== Transition Origin ====================

    private final ObjectProperty<TransitionOrigin> transitionOrigin =
            new StyleableObjectProperty<>(DEFAULT_TRANSITION_ORIGIN) {
                @Override
                public CssMetaData<? extends Styleable, TransitionOrigin> getCssMetaData() {
                    return StyleableProperties.TRANSITION_ORIGIN;
                }

                @Override
                public Object getBean() {
                    return RXDialog.this;
                }

                @Override
                public String getName() {
                    return "transitionOrigin";
                }
            };

    /**
     * Where the card appears from when the dialog opens, and leaves to when it
     * closes. A {@code null} value is not rejected; it resolves to
     * {@link #DEFAULT_TRANSITION_ORIGIN} at the use site. Read when the card starts
     * moving from rest. A close that interrupts an opening retraces its path with the
     * origin in use; a show during a closing first completes that close (HIDDEN fires and
     * the result is delivered) and then opens from rest with the current origin. A change
     * made mid-transition therefore applies from the next show / close that starts at
     * rest.
     *
     * @return the transition origin property
     */
    public final ObjectProperty<TransitionOrigin> transitionOriginProperty() {
        return transitionOrigin;
    }

    /**
     * Returns the transition origin.
     *
     * @return the transition origin
     */
    public final TransitionOrigin getTransitionOrigin() {
        return transitionOrigin.get();
    }

    /**
     * Sets the transition origin.
     *
     * @param value the transition origin, or {@code null} to fall back to the default
     */
    public final void setTransitionOrigin(TransitionOrigin value) {
        transitionOrigin.set(value);
    }

    // ==================== Animated ====================

    private final BooleanProperty animated = new StyleableBooleanProperty(DEFAULT_ANIMATED) {
        @Override
        public CssMetaData<? extends Styleable, Boolean> getCssMetaData() {
            return StyleableProperties.ANIMATED;
        }

        @Override
        public Object getBean() {
            return RXDialog.this;
        }

        @Override
        public String getName() {
            return "animated";
        }
    };

    /**
     * Whether show / hide transitions animate. When {@code false}, transitions snap
     * to their final state.
     *
     * @return the animated property
     */
    public final BooleanProperty animatedProperty() {
        return animated;
    }

    /**
     * Returns whether transitions animate.
     *
     * @return whether transitions animate
     */
    public final boolean isAnimated() {
        return animated.get();
    }

    /**
     * Sets whether transitions animate.
     *
     * @param value whether transitions animate
     */
    public final void setAnimated(boolean value) {
        animated.set(value);
    }

    // ==================== Animation Duration ====================

    private final ObjectProperty<Duration> animationDuration =
            new StyleableObjectProperty<>(DEFAULT_ANIMATION_DURATION) {
                @Override
                public CssMetaData<? extends Styleable, Duration> getCssMetaData() {
                    return StyleableProperties.ANIMATION_DURATION;
                }

                @Override
                public Object getBean() {
                    return RXDialog.this;
                }

                @Override
                public String getName() {
                    return "animationDuration";
                }
            };

    /**
     * Duration of a single show / hide transition. A {@code null}, non-positive,
     * unknown, or indefinite value is not rejected; it disables animation (the
     * transition snaps), like {@code animated=false}.
     *
     * @return the animation duration property
     */
    public final ObjectProperty<Duration> animationDurationProperty() {
        return animationDuration;
    }

    /**
     * Returns the animation duration.
     *
     * @return the animation duration
     */
    public final Duration getAnimationDuration() {
        return animationDuration.get();
    }

    /**
     * Sets the animation duration.
     *
     * @param value the animation duration; {@code null} or non-positive disables animation
     */
    public final void setAnimationDuration(Duration value) {
        animationDuration.set(value);
    }

    // ==================== Animation Interpolator ====================

    private final ObjectProperty<Interpolator> animationInterpolator =
            new SimpleObjectProperty<>(this, "animationInterpolator", DEFAULT_ANIMATION_INTERPOLATOR);

    /**
     * Interpolator for show / hide transitions. Accepts {@code null}, which the skin
     * treats as {@link #DEFAULT_ANIMATION_INTERPOLATOR}. Not styleable: there is no
     * stable public CSS converter for an arbitrary {@link Interpolator}.
     *
     * @return the animation interpolator property
     */
    public final ObjectProperty<Interpolator> animationInterpolatorProperty() {
        return animationInterpolator;
    }

    /**
     * Returns the animation interpolator.
     *
     * @return the animation interpolator, possibly {@code null}
     */
    public final Interpolator getAnimationInterpolator() {
        return animationInterpolator.get();
    }

    /**
     * Sets the animation interpolator.
     *
     * @param value the animation interpolator, or {@code null} for the default
     */
    public final void setAnimationInterpolator(Interpolator value) {
        animationInterpolator.set(value);
    }

    // ==================== Stacking ====================

    /**
     * Moves this dialog to the front, keeping its validation hints directly above it.
     */
    @Override
    public void toFront() {
        if (getParent() instanceof DialogLayer layer && layer.moveWithHints(this, true)) {
            return;
        }
        super.toFront();
    }

    /**
     * Moves this dialog to the back, keeping its validation hints directly above it.
     */
    @Override
    public void toBack() {
        if (getParent() instanceof DialogLayer layer && layer.moveWithHints(this, false)) {
            return;
        }
        super.toBack();
    }

    // ==================== Show ====================

    /**
     * Shows the dialog in the nearest {@link RXOverlayPane} above the previously set
     * {@link #ownerProperty() owner}, covering that pane. A no-op when already shown.
     * Called during the close transition, it first completes that close (HIDDEN fires
     * and the result is delivered), then opens from rest.
     *
     * @throws IllegalStateException if no owner is set, there is no overlay pane above
     *                               the owner, or that pane is not in a scene
     */
    public final void show() {
        if (isShowing()) {
            return;
        }
        doShow();
    }

    /**
     * Sets the owner and shows the dialog in the nearest {@link RXOverlayPane} above
     * it, covering that pane. A no-op when already shown. Called during the close
     * transition, it first completes that close (HIDDEN fires and the result is
     * delivered), then opens from rest.
     *
     * @param owner a node inside the target overlay pane, or the pane itself; if
     *              {@code null}, the current owner is used instead
     * @throws IllegalStateException if no owner is set, there is no overlay pane above
     *                               the owner, or that pane is not in a scene
     */
    public final void show(Node owner) {
        if (isShowing()) {
            return;
        }
        if (owner != null) {
            setOwner(owner);
        }
        doShow();
    }

    private void doShow() {
        // Resolve the pane before touching anything, so a failed show changes nothing.
        // Then attach to its dialog layer and force a CSS pass so the skin exists and
        // observes the showing flip below (which plays the transition).
        resolveOverlayPane().ensureDialogLayer().attach(this);
        applyCss();
        // A fresh show supersedes any close still being bookkept (e.g. re-show during a
        // close transition), so the hideInProgress guard stays honest.
        clearPendingClose();
        showing.set(true);
    }

    private RXOverlayPane resolveOverlayPane() {
        Node node = getOwner();
        if (node == null) {
            throw new IllegalStateException("RXDialog.show requires an owner node");
        }
        RXOverlayPane pane = RXOverlayPane.nearest(node, true);
        if (pane == null) {
            throw new IllegalStateException(node.getScene() == null
                    ? "RXDialog.show requires an owner already attached to a Scene"
                    : RXOverlayPane.missingPaneMessage("RXDialog.show", "owner"));
        }
        if (pane.getScene() == null) {
            throw new IllegalStateException(
                    "RXDialog.show: the RXOverlayPane above the owner node is not in a Scene");
        }
        return pane;
    }

    // ==================== Close ====================

    /**
     * Requests a programmatic close with no candidate button type. Flows through the
     * {@code CLOSE_REQUEST} veto. A no-op when already hidden.
     *
     * <p>A focused editor can still receive input while the dialog closes.
     * Removing the editor or its containing form during the closing transition
     * is unsupported. Register an {@link #onHiddenProperty() onHidden} handler
     * before requesting the close and remove the nodes in that handler.</p>
     */
    public final void close() {
        requestClose(null, CloseReason.PROGRAMMATIC);
    }

    /**
     * Requests a programmatic close attributing the given button type as the result
     * candidate. Flows through the {@code CLOSE_REQUEST} veto. A no-op when already
     * hidden. See {@link #close()} for when to remove a focused editor.
     *
     * @param buttonType the candidate button type, or {@code null}
     */
    public final void close(ButtonType buttonType) {
        requestClose(buttonType, CloseReason.PROGRAMMATIC);
    }

    /**
     * The single close gate every dismissal path flows through. Resolves the
     * candidate button type, fires a vetoable {@code CLOSE_REQUEST}, and — if not
     * vetoed — computes and sets the result, fires {@code HIDING}, and starts the
     * hide transition (the result is delivered to {@code resultHandler} only after the
     * dialog has fully hidden). A no-op when already hidden.
     *
     * <p>For ESC / backdrop / close-button reasons with a {@code null} candidate, the
     * cancel-type button in {@link #getButtonTypes() buttonTypes} (if any) becomes
     * the candidate. Used by the skin to attribute each dismissal path; applications
     * normally call {@link #close()} / {@link #close(ButtonType)} instead.</p>
     *
     * @param candidate the explicit candidate button type, or {@code null} to derive one
     * @param reason    why the close was requested; {@code null} is treated as
     *                  {@link CloseReason#PROGRAMMATIC}
     */
    public final void requestClose(ButtonType candidate, CloseReason reason) {
        // closeGateActive blocks a re-entrant close()/requestClose() from a CLOSE_REQUEST /
        // HIDING handler or a result listener, so a single dismissal yields exactly one
        // CLOSE_REQUEST -> HIDING -> HIDDEN sequence and can never recurse.
        if (!isShowing() || hideInProgress || closeGateActive) {
            return;
        }
        closeGateActive = true;
        try {
            CloseReason effectiveReason = reason == null ? CloseReason.PROGRAMMATIC : reason;
            ButtonType effective = candidate;
            if (effective == null && isDismissReason(effectiveReason)) {
                effective = findCancelButtonType();
            }

            RXDialogEvent request = new RXDialogEvent(RXDialogEvent.CLOSE_REQUEST, this, effective, effectiveReason);
            fireEvent(request);
            if (request.isConsumed()) {
                return;
            }

            hideInProgress = true;
            R computed = convertResult(effective);
            pendingButtonType = effective;
            pendingCloseReason = effectiveReason;
            pendingResult = computed;
            setResult(computed);

            fireEvent(new RXDialogEvent(RXDialogEvent.HIDING, this, effective, effectiveReason));
            showing.set(false);
        } finally {
            closeGateActive = false;
        }
    }

    // Called by the skin when the hide transition has fully completed: fires HIDDEN
    // with the close payload, delivers the result to resultHandler, and detaches the
    // dialog from its overlay layer.
    private void hideCompleted() {
        if (!hideInProgress) {
            return;
        }
        ButtonType bt = pendingButtonType;
        CloseReason reason = pendingCloseReason;
        R delivered = pendingResult;
        clearPendingClose();

        // Detach (fully commit the close) BEFORE notifying, so a re-show triggered
        // from a HIDDEN handler or the resultHandler callback (dialog chaining) re-attaches
        // cleanly and is not undone by a trailing detach.
        DialogLayer.detach(this);
        fireEvent(new RXDialogEvent(RXDialogEvent.HIDDEN, this, bt, reason));
        Consumer<R> callback = getResultHandler();
        if (callback != null) {
            callback.accept(delivered);
        }
    }

    private void clearPendingClose() {
        hideInProgress = false;
        pendingButtonType = null;
        pendingCloseReason = null;
        pendingResult = null;
    }

    private static boolean isDismissReason(CloseReason reason) {
        return reason == CloseReason.ESCAPE || reason == CloseReason.BACKDROP || reason == CloseReason.CLOSE_BUTTON;
    }

    private ButtonType findCancelButtonType() {
        for (ButtonType buttonType : buttonTypes) {
            if (buttonType != null && buttonType.getButtonData() != null
                    && buttonType.getButtonData().isCancelButton()) {
                return buttonType;
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private R convertResult(ButtonType candidate) {
        Callback<ButtonType, R> converter = getResultConverter();
        if (converter != null) {
            return converter.call(candidate);
        }
        // Mirror the native Dialog's behaviour when no converter is set.
        return (R) candidate;
    }

    // ==================== Events ====================

    private ObjectProperty<EventHandler<RXDialogEvent>> onShowing;

    /**
     * Handler called when a show transition starts.
     *
     * @return the onShowing property
     */
    public final ObjectProperty<EventHandler<RXDialogEvent>> onShowingProperty() {
        if (onShowing == null) {
            onShowing = newHandlerProperty("onShowing", RXDialogEvent.SHOWING);
        }
        return onShowing;
    }

    /**
     * Returns the onShowing handler.
     *
     * @return the onShowing handler, or {@code null}
     */
    public final EventHandler<RXDialogEvent> getOnShowing() {
        return onShowing == null ? null : onShowing.get();
    }

    /**
     * Sets the onShowing handler.
     *
     * @param value the handler, or {@code null} to clear
     */
    public final void setOnShowing(EventHandler<RXDialogEvent> value) {
        onShowingProperty().set(value);
    }

    private ObjectProperty<EventHandler<RXDialogEvent>> onShown;

    /**
     * Handler called when a show transition has fully completed.
     *
     * @return the onShown property
     */
    public final ObjectProperty<EventHandler<RXDialogEvent>> onShownProperty() {
        if (onShown == null) {
            onShown = newHandlerProperty("onShown", RXDialogEvent.SHOWN);
        }
        return onShown;
    }

    /**
     * Returns the onShown handler.
     *
     * @return the onShown handler, or {@code null}
     */
    public final EventHandler<RXDialogEvent> getOnShown() {
        return onShown == null ? null : onShown.get();
    }

    /**
     * Sets the onShown handler.
     *
     * @param value the handler, or {@code null} to clear
     */
    public final void setOnShown(EventHandler<RXDialogEvent> value) {
        onShownProperty().set(value);
    }

    private ObjectProperty<EventHandler<RXDialogEvent>> onCloseRequest;

    /**
     * Handler called before any close proceeds; {@link javafx.event.Event#consume()
     * consuming} the event keeps the dialog open.
     *
     * @return the onCloseRequest property
     */
    public final ObjectProperty<EventHandler<RXDialogEvent>> onCloseRequestProperty() {
        if (onCloseRequest == null) {
            onCloseRequest = newHandlerProperty("onCloseRequest", RXDialogEvent.CLOSE_REQUEST);
        }
        return onCloseRequest;
    }

    /**
     * Returns the onCloseRequest handler.
     *
     * @return the onCloseRequest handler, or {@code null}
     */
    public final EventHandler<RXDialogEvent> getOnCloseRequest() {
        return onCloseRequest == null ? null : onCloseRequest.get();
    }

    /**
     * Sets the onCloseRequest handler.
     *
     * @param value the handler, or {@code null} to clear
     */
    public final void setOnCloseRequest(EventHandler<RXDialogEvent> value) {
        onCloseRequestProperty().set(value);
    }

    private ObjectProperty<EventHandler<RXDialogEvent>> onHiding;

    /**
     * Handler called when a close transition starts (the close was not vetoed).
     *
     * @return the onHiding property
     */
    public final ObjectProperty<EventHandler<RXDialogEvent>> onHidingProperty() {
        if (onHiding == null) {
            onHiding = newHandlerProperty("onHiding", RXDialogEvent.HIDING);
        }
        return onHiding;
    }

    /**
     * Returns the onHiding handler.
     *
     * @return the onHiding handler, or {@code null}
     */
    public final EventHandler<RXDialogEvent> getOnHiding() {
        return onHiding == null ? null : onHiding.get();
    }

    /**
     * Sets the onHiding handler.
     *
     * @param value the handler, or {@code null} to clear
     */
    public final void setOnHiding(EventHandler<RXDialogEvent> value) {
        onHidingProperty().set(value);
    }

    private ObjectProperty<EventHandler<RXDialogEvent>> onHidden;

    /**
     * Handler called when a close transition has fully completed, just before the
     * result is delivered to {@link #resultHandlerProperty() resultHandler}.
     *
     * @return the onHidden property
     */
    public final ObjectProperty<EventHandler<RXDialogEvent>> onHiddenProperty() {
        if (onHidden == null) {
            onHidden = newHandlerProperty("onHidden", RXDialogEvent.HIDDEN);
        }
        return onHidden;
    }

    /**
     * Returns the onHidden handler.
     *
     * @return the onHidden handler, or {@code null}
     */
    public final EventHandler<RXDialogEvent> getOnHidden() {
        return onHidden == null ? null : onHidden.get();
    }

    /**
     * Sets the onHidden handler.
     *
     * @param value the handler, or {@code null} to clear
     */
    public final void setOnHidden(EventHandler<RXDialogEvent> value) {
        onHiddenProperty().set(value);
    }

    private ObjectProperty<EventHandler<RXDialogEvent>> newHandlerProperty(String name,
                                                                          EventType<RXDialogEvent> type) {
        return new ObjectPropertyBase<>() {
            @Override
            protected void invalidated() {
                setEventHandler(type, get());
            }

            @Override
            public Object getBean() {
                return RXDialog.this;
            }

            @Override
            public String getName() {
                return name;
            }
        };
    }

    // ==================== CSS ====================

    private static class StyleableProperties {

        private static final CssMetaData<RXDialog<?>, TransitionOrigin> TRANSITION_ORIGIN =
                new CssMetaData<>("-rx-transition-origin",
                        new EnumConverter<>(TransitionOrigin.class), DEFAULT_TRANSITION_ORIGIN) {
                    @Override
                    public boolean isSettable(RXDialog<?> node) {
                        return !node.transitionOrigin.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<TransitionOrigin> getStyleableProperty(RXDialog<?> node) {
                        return (StyleableProperty<TransitionOrigin>) node.transitionOriginProperty();
                    }
                };

        private static final CssMetaData<RXDialog<?>, ActionsLayout> ACTIONS_LAYOUT =
                new CssMetaData<>("-rx-actions-layout",
                        new EnumConverter<>(ActionsLayout.class), DEFAULT_ACTIONS_LAYOUT) {
                    @Override
                    public boolean isSettable(RXDialog<?> node) {
                        return !node.actionsLayout.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<ActionsLayout> getStyleableProperty(RXDialog<?> node) {
                        return (StyleableProperty<ActionsLayout>) node.actionsLayoutProperty();
                    }
                };

        private static final CssMetaData<RXDialog<?>, Boolean> ANIMATED =
                new CssMetaData<>("-fx-animated", BooleanConverter.getInstance(), DEFAULT_ANIMATED) {
                    @Override
                    public boolean isSettable(RXDialog<?> node) {
                        return !node.animated.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXDialog<?> node) {
                        return (StyleableProperty<Boolean>) node.animatedProperty();
                    }
                };

        private static final CssMetaData<RXDialog<?>, Boolean> CLOSE_BUTTON_VISIBLE =
                new CssMetaData<>("-rx-close-button-visible",
                        BooleanConverter.getInstance(), DEFAULT_CLOSE_BUTTON_VISIBLE) {
                    @Override
                    public boolean isSettable(RXDialog<?> node) {
                        return !node.closeButtonVisible.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXDialog<?> node) {
                        return (StyleableProperty<Boolean>) node.closeButtonVisibleProperty();
                    }
                };

        private static final CssMetaData<RXDialog<?>, Duration> ANIMATION_DURATION =
                new CssMetaData<>("-rx-animation-duration",
                        DurationConverter.getInstance(), DEFAULT_ANIMATION_DURATION) {
                    @Override
                    public boolean isSettable(RXDialog<?> node) {
                        return !node.animationDuration.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Duration> getStyleableProperty(RXDialog<?> node) {
                        return (StyleableProperty<Duration>) node.animationDurationProperty();
                    }
                };

        private static final CssMetaData<RXDialog<?>, Number> MIN_CARD_WIDTH =
                new CssMetaData<>("-rx-min-card-width", SizeConverter.getInstance(), DEFAULT_MIN_CARD_WIDTH) {
                    @Override
                    public boolean isSettable(RXDialog<?> node) {
                        return !node.minCardWidth.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXDialog<?> node) {
                        return (StyleableProperty<Number>) node.minCardWidthProperty();
                    }
                };

        private static final CssMetaData<RXDialog<?>, Number> PREF_CARD_WIDTH =
                new CssMetaData<>("-rx-pref-card-width", SizeConverter.getInstance(), Region.USE_COMPUTED_SIZE) {
                    @Override
                    public boolean isSettable(RXDialog<?> node) {
                        return !node.prefCardWidth.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXDialog<?> node) {
                        return (StyleableProperty<Number>) node.prefCardWidthProperty();
                    }
                };

        private static final CssMetaData<RXDialog<?>, Number> MAX_CARD_WIDTH =
                new CssMetaData<>("-rx-max-card-width", SizeConverter.getInstance(), Region.USE_COMPUTED_SIZE) {
                    @Override
                    public boolean isSettable(RXDialog<?> node) {
                        return !node.maxCardWidth.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXDialog<?> node) {
                        return (StyleableProperty<Number>) node.maxCardWidthProperty();
                    }
                };

        private static final CssMetaData<RXDialog<?>, Number> MIN_CARD_HEIGHT =
                new CssMetaData<>("-rx-min-card-height", SizeConverter.getInstance(), Region.USE_COMPUTED_SIZE) {
                    @Override
                    public boolean isSettable(RXDialog<?> node) {
                        return !node.minCardHeight.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXDialog<?> node) {
                        return (StyleableProperty<Number>) node.minCardHeightProperty();
                    }
                };

        private static final CssMetaData<RXDialog<?>, Number> PREF_CARD_HEIGHT =
                new CssMetaData<>("-rx-pref-card-height", SizeConverter.getInstance(), Region.USE_COMPUTED_SIZE) {
                    @Override
                    public boolean isSettable(RXDialog<?> node) {
                        return !node.prefCardHeight.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXDialog<?> node) {
                        return (StyleableProperty<Number>) node.prefCardHeightProperty();
                    }
                };

        private static final CssMetaData<RXDialog<?>, Number> MAX_CARD_HEIGHT =
                new CssMetaData<>("-rx-max-card-height", SizeConverter.getInstance(), Region.USE_COMPUTED_SIZE) {
                    @Override
                    public boolean isSettable(RXDialog<?> node) {
                        return !node.maxCardHeight.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXDialog<?> node) {
                        return (StyleableProperty<Number>) node.maxCardHeightProperty();
                    }
                };

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static {
            List<CssMetaData<? extends Styleable, ?>> styleables =
                    new ArrayList<>(Control.getClassCssMetaData());
            styleables.add(TRANSITION_ORIGIN);
            styleables.add(ACTIONS_LAYOUT);
            styleables.add(ANIMATED);
            styleables.add(CLOSE_BUTTON_VISIBLE);
            styleables.add(ANIMATION_DURATION);
            styleables.add(MIN_CARD_WIDTH);
            styleables.add(PREF_CARD_WIDTH);
            styleables.add(MAX_CARD_WIDTH);
            styleables.add(MIN_CARD_HEIGHT);
            styleables.add(PREF_CARD_HEIGHT);
            styleables.add(MAX_CARD_HEIGHT);
            STYLEABLES = Collections.unmodifiableList(styleables);
        }
    }

    /**
     * Returns the CSS metadata associated with this class.
     *
     * @return the CSS metadata
     */
    public static List<CssMetaData<? extends Styleable, ?>> getClassCssMetaData() {
        return StyleableProperties.STYLEABLES;
    }

    /**
     * Returns the CSS metadata associated with this instance.
     *
     * @return the CSS metadata
     */
    @Override
    protected List<CssMetaData<? extends Styleable, ?>> getControlCssMetaData() {
        return getClassCssMetaData();
    }
}
