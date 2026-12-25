package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXDialog.CloseReason;
import io.github.leewyatt.rxcontrols.RXBackdrop;
import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXDialog;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.event.RXDialogEvent;
import io.github.leewyatt.rxcontrols.internal.DialogAccess;
import io.github.leewyatt.rxcontrols.internal.DialogLayer;
import io.github.leewyatt.rxcontrols.internal.EscapeCloseSupport;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.layout.RXBox;
import io.github.leewyatt.rxcontrols.utils.RXMath;
import io.github.leewyatt.rxcontrols.utils.RXSizing;

import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.collections.ListChangeListener;
import javafx.event.ActionEvent;
import javafx.event.EventTarget;
import javafx.event.EventType;
import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextInputControl;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;

/**
 * Skin for {@link RXDialog}. Centers the content-sized card in the hosting
 * {@link RXOverlayPane}. The modal backdrop covers that pane, which may
 * occupy only part of the scene.
 *
 * <p>The {@code CENTER} transition origin scales and fades the card; the four edge
 * origins slide it in by its own size while fading. A close that interrupts an
 * opening runs back smoothly from the current pose; a show during a closing settles
 * that close first. The card is never clipped, so its elevation shadow stays
 * visible; its rounded corners come from the background radius alone.</p>
 *
 * <p>The control owns the close gate and lifecycle bookkeeping. This skin fires
 * {@code SHOWING} / {@code SHOWN} at the show transition's start / end and tells
 * the dialog when the hide transition finishes; the control fires
 * {@code CLOSE_REQUEST} / {@code HIDING} / {@code HIDDEN} and delivers the
 * result.</p>
 */
public class RXDialogSkin extends RXSkinBase<RXDialog<?>> {

    // Card scale at progress 0 for the CENTER transition (scales up to 1.0 at open).
    private static final double CLOSED_SCALE = 0.8;

    // Height of the top "title band" within which a press starts a move drag. Presses on
    // interactive header nodes (close X, focusable controls) inside the band are excluded
    // so they keep working.
    private static final double DRAG_BAND_HEIGHT = 48.0;

    // Width (in card-local px) of the border band that begins an edge / corner resize.
    private static final double RESIZE_EDGE = 8.0;
    // Resize-edge bitmask (combined into corners).
    private static final int EDGE_WEST = 1;
    private static final int EDGE_EAST = 1 << 1;
    private static final int EDGE_NORTH = 1 << 2;
    private static final int EDGE_SOUTH = 1 << 3;

    private final RXBackdrop backdrop = new RXBackdrop();
    // The visible card. A VBox so it lays out the content (vgrow) above the action bar directly,
    // with the background / shadow / size on the same node — no extra wrapper.
    private final VBox panel = new VBox();
    private final StackPane contentWrapper = new StackPane();
    // Dialog chrome: an optional close (X) overlaid at the content's trailing top corner,
    // shown only while closeButtonVisible is set. Works over any content (see updateContent).
    private final Button closeButton = createCloseButton();
    // The action bar (a ButtonBar for PLATFORM, else an RXBox), rebuilt when buttonTypes
    // or actionsLayout change; null when there are no buttons.
    private Region actions;

    private Timeline animation;
    // Guard lifecycle firing: SHOWN fires only when a show transition is in flight,
    // hideCompleted only when a hide transition is in flight.
    private boolean openInFlight;
    private boolean closeInFlight;
    // Focus owner captured when the dialog took focus on show, restored when it hides.
    private Node prevFocusOwner;

    // True while a modal dialog is stacked above this one in the shared layer (showing, or still
    // playing its close). Only a modal dialog that no modal dialog covers paints its backdrop, so
    // N stacked modal dialogs show one merged backdrop rather than N composited ones, and a
    // non-modal dialog stacked on top leaves the backdrop with the modal dialog below it.
    private boolean coveredByModal;
    private Parent observedParent;
    private final ListChangeListener<Node> stackListener = change -> refreshCoverage();
    // True for a transition that opens / closes on top of a modal stack that already has a backdrop: the
    // merged backdrop is continuous, so this dialog's backdrop holds full opacity instead of fading
    // with the card — otherwise the swap between the lower (hidden) and this (fading) backdrop
    // flashes the scene through. Recomputed at each transition start.
    private boolean backdropSteady;
    // Origin of the card's current motion; applyPose reads this, never the property, so a
    // transitionOrigin change cannot redirect a card mid-transition.
    private RXDialog.TransitionOrigin motionOrigin = RXDialog.DEFAULT_TRANSITION_ORIGIN;

    // Single scalar [0,1]: 0 = fully closed pose, 1 = fully open pose. Its change
    // re-applies the pose, so the Timeline only has to tween this one value.
    private final DoubleProperty progress = new SimpleDoubleProperty(this, "progress", 0.0) {
        @Override
        protected void invalidated() {
            applyPose(get());
        }
    };

    // ==================== Drag / resize state ====================

    // Persistent, raw (un-clamped) layout offset added to the centered card every layout
    // pass, then clamped into the scene for that frame only (the raw value is kept so a
    // window that shrinks then grows restores the dragged position). Reset to 0 only when
    // the dialog has fully hidden (finalizeClose / resetCardGeometry).
    private double dragOffsetX;
    private double dragOffsetY;

    // User-chosen card size from a resize gesture; null = automatic (content-driven). Reset
    // to null only when the dialog has fully hidden (resetCardGeometry).
    private Double userWidth;
    private Double userHeight;

    // Available content area cached from the last layoutChildren pass, so a live resize can
    // clamp against the same bounds layoutChildren uses. MAX_VALUE until the first layout.
    private double availContentWidth = Double.MAX_VALUE;
    private double availContentHeight = Double.MAX_VALUE;

    // True while a press-drag-release move / resize gesture is active.
    private boolean dragActive;
    private boolean resizeActive;
    // Which edges the active resize is dragging (corners set two).
    private boolean resizeWest;
    private boolean resizeEast;
    private boolean resizeNorth;
    private boolean resizeSouth;

    // Gesture anchor captured on press (pointer in the dialog's own coordinates + the drag
    // offsets and, for resize, the card size at press time), shared by drag and resize since
    // only one runs at a time.
    private double gestureStartX;
    private double gestureStartY;
    private double gestureStartOffsetX;
    private double gestureStartOffsetY;
    private double gestureStartW;
    private double gestureStartH;

    /**
     * Creates the skin, assembles the backdrop and card layers, and registers all
     * listeners with the disposer.
     *
     * @param control the dialog this skin is attached to
     */
    public RXDialogSkin(RXDialog<?> control) {
        super(control);

        panel.getStyleClass().add("panel");
        contentWrapper.getStyleClass().add("content-wrapper");

        // Pick by the card's painted geometry (its opaque background), not by its
        // bounds: the drop shadow inflates boundsInLocal, and bounds picking would
        // swallow backdrop clicks in the shadow ring around the card. The full-bleed
        // background still catches every click on the card itself.
        panel.setPickOnBounds(false);
        // Last-resort focus target when modal and nothing inside is focusable. It must
        // stay a Tab stop: the only way for the keyboard, and so for Escape, into a
        // non-modal card with nothing focusable in it.
        panel.setFocusTraversable(true);

        // The card lays out the content (filling the free space) above the action bar; the
        // action bar is appended after contentWrapper by rebuildActions when there are buttons.
        VBox.setVgrow(contentWrapper, Priority.ALWAYS);
        panel.getChildren().setAll(contentWrapper);

        getChildren().setAll(backdrop, panel);

        updateContent();
        rebuildActions();
        snapToShowing();

        // Backdrop click -> close (only while modal + open; the backdrop is pickable only then).
        disposer.registerEventHandler(backdrop, MouseEvent.MOUSE_CLICKED, event -> {
            RXDialog<?> dialog = getSkinnable();
            if (dialog.isModal() && dialog.isCloseOnBackdropClick() && dialog.isShowing()) {
                dialog.requestClose(null, CloseReason.BACKDROP);
                event.consume();
            }
        });

        // Close (X) button: shown only while closeButtonVisible is set; a click, a key press or
        // a screen reader's press closes through the vetoable gate (reason CLOSE_BUTTON).
        disposer.registerBinding(closeButton.visibleProperty(), control.closeButtonVisibleProperty());
        disposer.registerBinding(closeButton.managedProperty(), control.closeButtonVisibleProperty());
        disposer.registerListener(closeButton.visibleProperty(), () -> {
            if (!closeButton.isVisible()) {
                refocusAfterRemoval(closeButton);
            }
        });
        disposer.registerEventHandler(closeButton, ActionEvent.ACTION,
                event -> getSkinnable().requestClose(null, CloseReason.CLOSE_BUTTON));

        // ESC in the dialog subtree requests a close once the focused control has
        // no use for it: an open drop-down closes and an edit is reverted first.
        EscapeCloseSupport escape = new EscapeCloseSupport(
                event -> getSkinnable().isCloseOnEscape() && getSkinnable().isShowing()
                        && !belongsToNestedDialog(event),
                () -> getSkinnable().requestClose(null, CloseReason.ESCAPE));
        disposer.registerEventFilter(control, KeyEvent.KEY_PRESSED, escape.getFilter());
        disposer.registerEventHandler(control, KeyEvent.KEY_PRESSED, escape.getHandler());

        // Tab stays inside the card for as long as the backdrop blocks the page.
        disposer.registerEventFilter(control, KeyEvent.KEY_PRESSED, this::handleTabTrap);

        disposer.registerListener(control.showingProperty(),
                (obs, wasShowing, isShowing) -> handleShowingChanged(isShowing));
        disposer.registerListener(control.contentProperty(), this::updateContent);
        disposer.registerListener(control.getButtonTypes(), this::rebuildActions);
        disposer.registerListener(control.actionsLayoutProperty(), this::rebuildActions);
        disposer.registerListener(control.modalProperty(), this::onModalChanged);
        // Track the dialogs stacked above, so only the top-most modal dialog shows its backdrop.
        // The dialog's parent is the shared DialogLayer (a StackPane) whose children stack bottom
        // to top; observe the parent and its child list to follow that position.
        disposer.registerListener(control.parentProperty(), (obs, oldParent, newParent) -> {
            onParentChanged(newParent);
            // A show during the close transition takes the dialog out of its layer first:
            // settle that close now, so it still fires HIDDEN and delivers its result.
            if (newParent == null && closeInFlight) {
                stopAnimation();
                finalizeClose();
            }
        });
        disposer.registerDisposeTask(this::detachStackListener);
        onParentChanged(control.getParent());
        // transition / animated / animationDuration / animationInterpolator are read
        // at play time, so a change applies to the next transition.

        // Move / resize gestures on the card. Handlers (not filters) so they run on the
        // bubbling phase after interactive children; a gesture only starts (and consumes)
        // over a non-interactive part of the card.
        disposer.registerEventHandler(panel, MouseEvent.MOUSE_MOVED, this::onCardMouseMoved);
        disposer.registerEventHandler(panel, MouseEvent.MOUSE_PRESSED, this::onCardMousePressed);
        disposer.registerEventHandler(panel, MouseEvent.MOUSE_DRAGGED, this::onCardMouseDragged);
        disposer.registerEventHandler(panel, MouseEvent.MOUSE_RELEASED, this::onCardMouseReleased);
        disposer.registerEventHandler(panel, MouseEvent.MOUSE_EXITED, this::onCardMouseExited);
        disposer.registerListener(control.dragEnabledProperty(), this::onGestureEnablementChanged);
        disposer.registerListener(control.resizeEnabledProperty(), this::onGestureEnablementChanged);

        // Drive the card's own min / pref / max size from the control's card-bounds properties,
        // so a resize is clamped to them and the card opens at the pref — the existing
        // RXMath.clamp and layoutInArea both read these card size properties, so binding
        // keeps them consistent. (These are the card's bounds, not the control's Region min/max,
        // which must stay unbounded so the control fills the scene to back the backdrop.)
        disposer.registerBinding(panel.minWidthProperty(), control.minCardWidthProperty());
        disposer.registerBinding(panel.prefWidthProperty(), control.prefCardWidthProperty());
        disposer.registerBinding(panel.maxWidthProperty(), control.maxCardWidthProperty());
        disposer.registerBinding(panel.minHeightProperty(), control.minCardHeightProperty());
        disposer.registerBinding(panel.prefHeightProperty(), control.prefCardHeightProperty());
        disposer.registerBinding(panel.maxHeightProperty(), control.maxCardHeightProperty());
    }

    // ==================== Slots ====================

    private void updateContent() {
        Node owner = attachedFocusOwner();
        Node content = getSkinnable().getContent();
        // The close (X) stays on top of the content (last child), so it overlays whatever
        // content node is set and Tab reaches it after the content, before the actions; it
        // only paints / picks / takes focus while closeButtonVisible is set.
        if (content == null) {
            contentWrapper.getChildren().setAll(closeButton);
        } else {
            contentWrapper.getChildren().setAll(content, closeButton);
        }
        refocusAfterRemoval(owner);
    }

    // The close (X): a Button, so Tab reaches it and a screen reader can press it, aligned to
    // the content's trailing top corner. It is never the initial focus target: firstFocusTarget
    // looks only in the actions and the content. Sized by the stylesheet: a button with no text
    // is still as tall as a line of text, which would make its round hover fill an upright oval.
    private Button createCloseButton() {
        Region icon = RXSizing.lockToPrefSize(new Region());
        icon.getStyleClass().add("icon");
        icon.setMouseTransparent(true);
        Button closeButton = RXSizing.lockToPrefSize(new Button());
        closeButton.getStyleClass().add("close-button");
        closeButton.setGraphic(icon);
        closeButton.setAccessibleText(Translations.text("RXDialog.closeButton"));
        StackPane.setAlignment(closeButton, Pos.TOP_RIGHT);
        StackPane.setMargin(closeButton, new Insets(8, 8, 0, 0));
        return closeButton;
    }

    private void rebuildActions() {
        Node owner = attachedFocusOwner();
        if (actions != null) {
            panel.getChildren().remove(actions);
            actions = null;
        }
        List<RXButton> buttons = new ArrayList<>();
        for (ButtonType buttonType : getSkinnable().getButtonTypes()) {
            if (buttonType != null) {
                buttons.add(createActionButton(buttonType));
            }
        }
        if (!buttons.isEmpty()) {
            actions = buildActionsContainer(buttons);
            actions.getStyleClass().add("actions");
            panel.getChildren().add(actions);
        }
        refocusAfterRemoval(owner);
    }

    // PLATFORM keeps the native ButtonBar (OS order, trailing-aligned). BOX (default) is a
    // plain RXBox row in buttonTypes order, fully styled by CSS on .actions (alignment /
    // spacing / orientation); there is no per-layout geometry code on purpose.
    private Region buildActionsContainer(List<RXButton> buttons) {
        if (actionsLayoutOrDefault() == RXDialog.ActionsLayout.PLATFORM) {
            ButtonBar bar = new ButtonBar();
            bar.getButtons().setAll(buttons);
            return bar;
        }
        RXBox row = new RXBox();
        row.getChildren().setAll(buttons);
        return row;
    }

    private RXDialog.ActionsLayout actionsLayoutOrDefault() {
        RXDialog.ActionsLayout value = getSkinnable().getActionsLayout();
        return value == null ? RXDialog.DEFAULT_ACTIONS_LAYOUT : value;
    }

    private RXButton createActionButton(ButtonType buttonType) {
        RXButton button = new RXButton(buttonType.getText());
        ButtonData data = buttonType.getButtonData();
        if (data != null) {
            ButtonBar.setButtonData(button, data);
            // Default button drives ENTER; the cancel/ESC path is owned by the
            // dialog's closeOnEscape handler, so the cancel flag is intentionally not set
            // here (it would double-fire on ESC).
            button.setDefaultButton(data.isDefaultButton());
        }
        button.setOnAction((ActionEvent event) ->
                getSkinnable().requestClose(buttonType, CloseReason.ACTION_BUTTON));
        return button;
    }

    // ==================== Layout ====================

    /**
     * {@inheritDoc}
     */
    @Override
    protected void layoutChildren(double contentX, double contentY,
                                  double contentWidth, double contentHeight) {
        layoutInArea(backdrop, contentX, contentY, contentWidth, contentHeight, 0, HPos.LEFT, VPos.TOP);

        // Remember the available area so a live resize clamps against the same bounds.
        availContentWidth = contentWidth;
        availContentHeight = contentHeight;

        // A user resize size wins over the content's preferred size; both are clamped the
        // same way (clampCardWidth/Height), so resize feeds the identical math layout uses.
        double targetW = userWidth != null ? userWidth : panel.prefWidth(-1);
        double cardW = clampCardWidth(targetW, contentWidth);
        double targetH = userHeight != null ? userHeight : panel.prefHeight(cardW);
        double cardH = clampCardHeight(targetH, cardW, contentHeight);
        double cardX = contentX + (contentWidth - cardW) / 2.0 + dragOffsetX;
        double cardY = contentY + (contentHeight - cardH) / 2.0 + dragOffsetY;
        // Clamp the (possibly dragged) card fully inside the content area for this frame
        // only; dragOffset itself stays raw. maxX >= contentX because cardW <= contentWidth.
        double maxX = contentX + contentWidth - cardW;
        double maxY = contentY + contentHeight - cardH;
        cardX = RXMath.clamp(cardX, contentX, maxX);
        cardY = RXMath.clamp(cardY, contentY, maxY);
        layoutInArea(panel, cardX, cardY, cardW, cardH, 0, HPos.CENTER, VPos.CENTER);
    }

    // The card's width: clamp the target (user size or pref) into the card's [min, max],
    // then cap at the available content width. RXMath.clamp keeps the same max/min
    // semantics used here before: min wins when min > max.
    private double clampCardWidth(double targetWidth, double availWidth) {
        return Math.min(availWidth,
                RXMath.clamp(targetWidth, panel.minWidth(-1), panel.maxWidth(-1)));
    }

    // The card's height for a given width (the card is height-for-width: a wrapped body
    // reflows as the width changes), capped at the available content height.
    private double clampCardHeight(double targetHeight, double width, double availHeight) {
        return Math.min(availHeight,
                RXMath.clamp(targetHeight, panel.minHeight(width), panel.maxHeight(width)));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computeMinWidth(double height, double topInset, double rightInset,
                                     double bottomInset, double leftInset) {
        return leftInset + rightInset;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computeMinHeight(double width, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return topInset + bottomInset;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return leftInset + panel.prefWidth(-1) + rightInset;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset,
                                       double bottomInset, double leftInset) {
        return topInset + panel.prefHeight(-1) + bottomInset;
    }

    /**
     * {@inheritDoc}
     *
     * <p>The unbounded maximum width lets the dialog stretch across its
     * {@code DialogLayer} so the backdrop spans the hosting {@link RXOverlayPane}.</p>
     */
    @Override
    protected double computeMaxWidth(double height, double topInset, double rightInset,
                                     double bottomInset, double leftInset) {
        return Double.MAX_VALUE;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computeMaxHeight(double width, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return Double.MAX_VALUE;
    }

    // ==================== Show / hide transition ====================

    private void handleShowingChanged(boolean showing) {
        // A starting transition disables gestures (gesturesEnabled() is false while
        // animating); cancel any in-flight one so its drag events stop fighting the
        // animation. Geometry is preserved here and reset only in finalizeClose.
        cancelGestures();
        // A lower modal dialog already paints the backdrop => keep this backdrop steady (full) so
        // the merged backdrop never flashes the scene through during the stacked open / close.
        backdropSteady = hasModalDialogBelow(false);
        if (showing) {
            openInFlight = true;
            closeInFlight = false;
            panel.setVisible(true);
            panel.setMouseTransparent(false);
            prepareBackdropForOpen();
            moveFocusIntoDialog();
            fireLifecycle(RXDialogEvent.SHOWING);
            latchMotionOrigin();
            playOpen();
        } else {
            closeInFlight = true;
            openInFlight = false;
            latchMotionOrigin();
            playClose();
        }
    }

    // Reads the origin only when the card starts moving from rest. A close that interrupts
    // an opening keeps the origin in use, so the card retraces its path instead of jumping
    // to the other side. A show during a closing never gets here mid-flight: leaving the
    // layer settles that close first.
    private void latchMotionOrigin() {
        if (animation == null) {
            motionOrigin = transitionOriginOrDefault();
        }
    }

    private void fireLifecycle(EventType<RXDialogEvent> type) {
        getSkinnable().fireEvent(new RXDialogEvent(type, getSkinnable()));
    }

    private void playOpen() {
        stopAnimation();
        if (!animationsActive()) {
            finalizeOpen();
            return;
        }
        Timeline timeline = buildTimeline(1.0, this::finalizeOpen);
        animation = timeline;
        timeline.play();
    }

    private void playClose() {
        stopAnimation();
        if (!animationsActive()) {
            finalizeClose();
            return;
        }
        Timeline timeline = buildTimeline(0.0, this::finalizeClose);
        animation = timeline;
        timeline.play();
        // HIDING may have cleared the form. Keep initial traversal off the covered page.
        if (inFrontOfBackdrop(true) && eligibleFocusOwner() == null) {
            panel.requestFocus();
        }
    }

    private Timeline buildTimeline(double target, Runnable onFinish) {
        Timeline timeline = new Timeline(new KeyFrame(getSkinnable().getAnimationDuration(),
                new KeyValue(progress, target, interpolatorOrDefault())));
        timeline.setOnFinished(event -> {
            if (animation == timeline) {
                animation = null;
            }
            onFinish.run();
        });
        return timeline;
    }

    private void finalizeOpen() {
        progress.set(1.0);
        applyBackdropRest(true);
        if (openInFlight) {
            openInFlight = false;
            fireLifecycle(RXDialogEvent.SHOWN);
        }
    }

    private void finalizeClose() {
        progress.set(0.0);
        applyBackdropRest(false);
        panel.setVisible(false);
        panel.setMouseTransparent(true);
        restoreFocus();
        // Reset drag / resize geometry now that the hide animation is done, and before
        // hideCompleted so a re-show chained from a HIDDEN / resultHandler
        // handler starts centered and auto-sized rather than at the last dragged pose.
        resetCardGeometry();
        if (closeInFlight) {
            closeInFlight = false;
            // Last action: fires HIDDEN, delivers the result, and detaches from the
            // layer (which removes this control from the scene).
            DialogAccess.hideCompleted(getSkinnable());
        }
    }

    private void stopAnimation() {
        if (animation != null) {
            animation.stop();
            animation = null;
        }
    }

    // ==================== Pose ====================

    private void applyPose(double rawProgress) {
        double p = clamp01(rawProgress);
        panel.setOpacity(p);
        boolean backdropOn = backdropActive();
        // A continuous (stacked) backdrop stays full; a solo backdrop fades in / out with the card.
        backdrop.setOpacity(backdropOn ? (backdropSteady ? 1.0 : p) : 0.0);
        // An inactive backdrop (non-modal, or covered by a modal dialog above) must not swallow clicks
        // even while a transition still has it visible: opacity alone does not block picking.
        backdrop.setMouseTransparent(!backdropOn);

        RXDialog.TransitionOrigin origin = motionOrigin;
        if (origin == RXDialog.TransitionOrigin.CENTER) {
            double scale = CLOSED_SCALE + (1.0 - CLOSED_SCALE) * p;
            panel.setScaleX(scale);
            panel.setScaleY(scale);
            panel.setTranslateX(0.0);
            panel.setTranslateY(0.0);
        } else {
            panel.setScaleX(1.0);
            panel.setScaleY(1.0);
            double offset = (1.0 - p) * slideOffset(origin);
            double tx = 0.0;
            double ty = 0.0;
            switch (origin) {
                case LEFT -> tx = -offset;
                case RIGHT -> tx = offset;
                case TOP -> ty = -offset;
                case BOTTOM -> ty = offset;
                default -> {
                    // CENTER handled above.
                }
            }
            panel.setTranslateX(tx);
            panel.setTranslateY(ty);
        }
    }

    // The card's own size along the slide axis: the card slides by its own size, not by
    // the whole scene. Uses the laid-out size when available, else the preferred size.
    private double slideOffset(RXDialog.TransitionOrigin origin) {
        boolean horizontal = origin == RXDialog.TransitionOrigin.LEFT
                || origin == RXDialog.TransitionOrigin.RIGHT;
        if (horizontal) {
            return panel.getWidth() > 0 ? panel.getWidth() : panel.prefWidth(-1);
        }
        return panel.getHeight() > 0 ? panel.getHeight() : panel.prefHeight(-1);
    }

    private void snapToShowing() {
        boolean open = getSkinnable().isShowing();
        progress.set(open ? 1.0 : 0.0);
        panel.setVisible(open);
        panel.setMouseTransparent(!open);
        applyBackdropRest(open);
    }

    private void prepareBackdropForOpen() {
        if (backdropActive()) {
            backdrop.show(false);
            if (backdropSteady) {
                // Continuous backdrop: start at full so the open animation's first frame doesn't
                // flash a gap between the just-hidden lower backdrop and this one.
                backdrop.setOpacity(1.0);
            } else {
                backdrop.setOpacity(clamp01(progress.get()));
            }
        } else {
            applyBackdropRest(false);
        }
    }

    private void applyBackdropRest(boolean open) {
        if (open && backdropActive()) {
            backdrop.show(false);
        } else {
            backdrop.hide(false);
        }
    }

    private void onModalChanged() {
        if (!isAnimationRunning()) {
            applyBackdropRest(getSkinnable().isShowing());
        }
        // Whether this dialog is modal decides whether the dialogs below it are covered.
        for (RXDialogSkin sibling : siblingSkins()) {
            sibling.refreshCoverage();
        }
        Scene scene = panel.getScene();
        if (getSkinnable().isShowing() && backdropActive() && scene != null) {
            Node owner = eligibleFocusOwner();
            if (!isOutsideCoveredPane(owner) && !isOnOrAboveCard(owner, this)) {
                moveFocusIntoDialog();
            }
        }
    }

    private boolean backdropActive() {
        return getSkinnable().isModal() && !coveredByModal;
    }

    // Whether this dialog sits in front of the backdrop: it paints the backdrop itself, or it is
    // a non-modal dialog above a showing modal one. Such a dialog takes focus on show and keeps
    // Tab inside its card, so focus never reaches the content the backdrop blocks.
    private boolean inFrontOfBackdrop(boolean includeClosing) {
        return !coveredByModal && (getSkinnable().isModal() || hasModalDialogBelow(includeClosing));
    }

    // Whether a lower sibling in the shared layer is a modal dialog that is currently showing —
    // i.e. the merged backdrop already exists below this dialog, so this one's backdrop transitions
    // must be instant (steady) rather than fading, to keep the backdrop continuous.
    private boolean hasModalDialogBelow(boolean includeClosing) {
        Parent parent = getSkinnable().getParent();
        if (parent == null) {
            return false;
        }
        List<Node> siblings = parent.getChildrenUnmodifiable();
        int index = siblings.indexOf(getSkinnable());
        for (int i = 0; i < index; i++) {
            if (siblings.get(i) instanceof RXDialog<?> below && below.isModal()) {
                if (below.isShowing() || (includeClosing && below.getSkin() instanceof RXDialogSkin skin
                        && skin.closeInFlight && skin.backdrop.isVisible() && !skin.backdrop.isMouseTransparent())) {
                    return true;
                }
            }
        }
        return false;
    }

    // ==================== Stacking ====================

    private void onParentChanged(Parent newParent) {
        detachStackListener();
        if (newParent != null) {
            observedParent = newParent;
            newParent.getChildrenUnmodifiable().addListener(stackListener);
        }
        refreshCoverage();
    }

    private void detachStackListener() {
        if (observedParent != null) {
            observedParent.getChildrenUnmodifiable().removeListener(stackListener);
            observedParent = null;
        }
    }

    private void refreshCoverage() {
        boolean covered = computeCoveredByModal();
        if (covered == coveredByModal) {
            return;
        }
        coveredByModal = covered;
        // Re-settle the backdrop for the new stacking position. While an animation owns the
        // backdrop, applyPose already re-reads backdropActive() each frame.
        if (!isAnimationRunning()) {
            applyBackdropRest(getSkinnable().isShowing());
        }
    }

    private boolean computeCoveredByModal() {
        Parent parent = getSkinnable().getParent();
        if (parent == null) {
            return false;
        }
        List<Node> siblings = parent.getChildrenUnmodifiable();
        for (int i = siblings.indexOf(getSkinnable()) + 1; i < siblings.size(); i++) {
            if (siblings.get(i) instanceof RXDialog<?> above && above.isModal()) {
                return true;
            }
        }
        return false;
    }

    private List<RXDialogSkin> siblingSkins() {
        List<RXDialogSkin> skins = new ArrayList<>();
        Parent parent = getSkinnable().getParent();
        if (parent != null) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                if (child != getSkinnable() && child instanceof RXDialog<?> other
                        && other.getSkin() instanceof RXDialogSkin skin) {
                    skins.add(skin);
                }
            }
        }
        return skins;
    }

    // ==================== Focus (a11y) ====================

    private void moveFocusIntoDialog() {
        if (!inFrontOfBackdrop(false)) {
            return;
        }
        Scene scene = getSkinnable().getScene();
        if (scene == null) {
            return;
        }
        prevFocusOwner = eligibleFocusOwner();
        firstFocusTarget().requestFocus();
    }

    // A form can be disabled or hidden just before replacement. Its field is still
    // the scene's focus owner, even inside a SubScene whose parent chain ends early.
    private Node attachedFocusOwner() {
        Scene scene = panel.getScene();
        Node owner = scene == null ? null : scene.getFocusOwner();
        return owner != null && owner.getScene() == scene ? owner : null;
    }

    private Node eligibleFocusOwner() {
        Scene scene = panel.getScene();
        Node owner = scene == null ? null : scene.getFocusOwner();
        return canFocus(owner, scene) ? owner : null;
    }

    private void refocusAfterRemoval(Node owner) {
        Scene scene = panel.getScene();
        if (owner == null || scene == null || owner != scene.getFocusOwner()) {
            return;
        }
        boolean removed = owner.getScene() != scene || (owner == closeButton && !closeButton.isVisible());
        if (removed && panel.isVisible() && inFrontOfBackdrop(true)) {
            firstFocusTarget().requestFocus();
        }
    }

    private void restoreFocus() {
        Node target = prevFocusOwner;
        prevFocusOwner = null;
        Scene scene = panel.getScene();
        if (scene == null) {
            return;
        }
        // This card is still in the layer. Derive the remaining modal boundary without it.
        RXDialogSkin modal = null;
        RXDialogSkin top = null;
        for (RXDialogSkin sibling : siblingSkins()) {
            if (isInside(sibling.prevFocusOwner, getSkinnable())) {
                sibling.prevFocusOwner = target;
            }
            if (sibling.panel.isVisible()) {
                top = sibling;
                if (sibling.getSkinnable().isModal()) {
                    modal = sibling;
                }
            }
        }
        Node owner = scene.getFocusOwner();
        // A SubScene's parent chain stops at its own root, even inside the closing card.
        if (canFocus(owner, scene) && !isInside(owner, getSkinnable())
                && (modal == null ? isInside(owner, scene.getRoot())
                                  : isOutsideCoveredPane(owner) || isOnOrAboveCard(owner, modal))) {
            return;
        }
        if (canFocus(target, scene) && !isInside(target, getSkinnable())
                && (modal == null || isOutsideCoveredPane(target) || isOnOrAboveCard(target, modal))) {
            target.requestFocus();
        }
        if (modal != null && scene.getFocusOwner() == owner && top.panel.getScene() == scene) {
            top.firstFocusTarget().requestFocus();
        }
    }

    private static boolean canFocus(Node node, Scene scene) {
        if (node == null || node.getScene() != scene || node.isDisabled()) {
            return false;
        }
        for (Node n = node; n != null; n = n.getParent()) {
            if (!n.isVisible()) {
                return false;
            }
        }
        return true;
    }

    private static boolean isOnOrAboveCard(Node node, RXDialogSkin modal) {
        Parent layer = modal.getSkinnable().getParent();
        if (layer == null) {
            return false;
        }
        List<Node> cards = layer.getChildrenUnmodifiable();
        for (Node n = node; n != null; n = n.getParent()) {
            if (n.getParent() == layer) {
                return cards.indexOf(n) >= cards.indexOf(modal.getSkinnable());
            }
        }
        return false;
    }

    private static boolean isInside(Node node, Node ancestor) {
        for (Node current = node; current != null; current = current.getParent()) {
            if (current == ancestor) {
                return true;
            }
        }
        return false;
    }

    // The dialog's layer fills the overlay pane, so that pane is the parent of the layer.
    // A node counts as outside only when its parents lead to the scene root without passing
    // the pane. A chain that ends earlier has reached the root of a sub-scene, which may
    // sit inside the pane or the dialog itself, and focus is then given back.
    private boolean isOutsideCoveredPane(Node node) {
        Parent layer = getSkinnable().getParent();
        Parent pane = layer == null ? null : layer.getParent();
        if (node == null || pane == null) {
            return false;
        }
        Node top = node;
        while (top != pane && top.getParent() != null) {
            top = top.getParent();
        }
        return top != pane && top.getScene() != null && top == top.getScene().getRoot();
    }

    private Node firstFocusTarget() {
        // Discovery order: first action button -> first focusable in content -> the card.
        Node inActions = firstFocusableIn(actions);
        if (inActions != null) {
            return inActions;
        }
        Node inContent = firstFocusableIn(getSkinnable().getContent());
        if (inContent != null) {
            return inContent;
        }
        return panel;
    }

    private static Node firstFocusableIn(Node root) {
        if (root == null || !root.isVisible() || root.isDisabled()) {
            return null;
        }
        if (root.isFocusTraversable()) {
            return root;
        }
        if (root instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                Node found = firstFocusableIn(child);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private boolean trapsTab() {
        return (getSkinnable().isShowing() || closeInFlight) && inFrontOfBackdrop(true);
    }

    // The outer filter runs first. Escape belongs to the innermost dialog even when it
    // ignores the key. Only a card with its own focus trap takes over Tab traversal.
    private boolean belongsToNestedDialog(KeyEvent event) {
        if (!(event.getTarget() instanceof Node target)) {
            return false;
        }
        for (Node node = target; node != null && node != getSkinnable(); node = node.getParent()) {
            if (!(node instanceof RXDialog<?> dialog)) {
                continue;
            }
            if (event.getCode() == KeyCode.ESCAPE
                    || (dialog.getSkin() instanceof RXDialogSkin skin && skin.trapsTab())) {
                return true;
            }
        }
        return false;
    }

    private void handleTabTrap(KeyEvent event) {
        if (event.getCode() != KeyCode.TAB || !trapsTab()) {
            return;
        }
        Scene scene = getSkinnable().getScene();
        if (scene == null) {
            return;
        }
        // Ctrl / Alt / Meta + Tab belong to the focused control (TabPane switches tabs). A text
        // input is the exception: JavaFX binds Ctrl+Tab there to focus traversal (a text area's
        // plain Tab inserts a tab character), so it is trapped like a plain Tab. The target, not
        // the focus owner, is checked: an editable ComboBox, DatePicker or Spinner forwards the
        // key to its editor as a copy targeted at the editor, which passes this filter too.
        boolean textInputTraversal = event.isControlDown() && !event.isAltDown() && !event.isMetaDown()
                && event.getTarget() instanceof TextInputControl;
        if ((event.isControlDown() || event.isAltDown() || event.isMetaDown()) && !textInputTraversal) {
            return;
        }
        if (belongsToNestedDialog(event)) {
            return;
        }
        List<Node> focusables = new ArrayList<>();
        collectCardFocusables(focusables);
        // Take over traversal entirely so focus can never reach the content behind the backdrop.
        event.consume();
        if (focusables.isEmpty()) {
            return;
        }
        int index = focusables.indexOf(scene.getFocusOwner());
        int next;
        if (event.isShiftDown()) {
            next = index <= 0 ? focusables.size() - 1 : index - 1;
        } else {
            next = (index < 0 || index >= focusables.size() - 1) ? 0 : index + 1;
        }
        focusables.get(next).requestFocus();
    }

    private void collectCardFocusables(List<Node> out) {
        for (Node child : panel.getChildrenUnmodifiable()) {
            collectFocusable(child, out);
        }
    }

    private static RXDialogSkin foregroundCard(RXOverlayPane pane) {
        for (Node overlay : pane.getChildrenUnmodifiable()) {
            if (!(overlay instanceof DialogLayer layer)) {
                continue;
            }
            List<Node> cards = layer.getChildrenUnmodifiable();
            for (int i = cards.size() - 1; i >= 0; i--) {
                if (cards.get(i) instanceof RXDialog<?> dialog && dialog.isVisible()
                        && dialog.getSkin() instanceof RXDialogSkin skin && skin.trapsTab()) {
                    return skin;
                }
            }
        }
        return null;
    }

    private static void collectFocusable(Node node, List<Node> out) {
        if (node == null || !node.isVisible() || node.isDisabled()) {
            return;
        }
        RXDialogSkin front = node instanceof RXOverlayPane pane ? foregroundCard(pane) : null;
        if (front != null) {
            // From outside the local backdrop, enter the card at its first or last stop.
            if (!front.panel.isDisabled()) {
                int start = out.size();
                front.collectCardFocusables(out);
                if (out.size() == start) {
                    out.add(front.panel);
                }
            }
            return;
        }
        if (node.isFocusTraversable()) {
            out.add(node);
        }
        // JavaFX traversal does not enter a Spinner: its editor is focus traversable when the
        // Spinner is editable, but hands focus straight back to the Spinner.
        if (node instanceof Spinner<?>) {
            return;
        }
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                collectFocusable(child, out);
            }
        }
    }

    // ==================== Animation gating ====================

    private boolean animationsActive() {
        return getSkinnable().isAnimated()
                && getSkinnable().getScene() != null
                && isAnimationDurationPositive();
    }

    private boolean isAnimationDurationPositive() {
        Duration duration = getSkinnable().getAnimationDuration();
        return duration != null && !duration.isUnknown() && !duration.isIndefinite()
                && duration.greaterThan(Duration.ZERO);
    }

    private boolean isAnimationRunning() {
        return animation != null && animation.getStatus() == Animation.Status.RUNNING;
    }

    private Interpolator interpolatorOrDefault() {
        Interpolator value = getSkinnable().getAnimationInterpolator();
        return value == null ? RXDialog.DEFAULT_ANIMATION_INTERPOLATOR : value;
    }

    private RXDialog.TransitionOrigin transitionOriginOrDefault() {
        RXDialog.TransitionOrigin value = getSkinnable().getTransitionOrigin();
        return value == null ? RXDialog.DEFAULT_TRANSITION_ORIGIN : value;
    }

    private static double clamp01(double value) {
        if (value < 0.0) {
            return 0.0;
        }
        return Math.min(value, 1.0);
    }

    // ==================== Drag / resize gestures ====================

    // Gestures are live only while the dialog is shown and not animating.
    private boolean gesturesEnabled() {
        return getSkinnable().isShowing() && !isAnimationRunning();
    }

    private boolean gestureInProgress() {
        return dragActive || resizeActive;
    }

    private void onCardMouseMoved(MouseEvent event) {
        panel.setCursor(resolveHoverCursor(event));
    }

    // The cursor for a hover at the event's position: one of the eight resize cursors over a
    // border zone (priority), else MOVE over the draggable title band (away from interactive
    // header nodes), else null so the node's own / inherited cursor shows.
    private Cursor resolveHoverCursor(MouseEvent event) {
        if (!gesturesEnabled()) {
            return null;
        }
        Point2D local = panel.sceneToLocal(event.getSceneX(), event.getSceneY());
        if (getSkinnable().isResizeEnabled()) {
            Cursor resize = resizeCursorOnScreen(hitResizeEdges(local));
            if (resize != null) {
                return resize;
            }
        }
        if (getSkinnable().isDragEnabled() && inDragBand(local) && !isInteractiveTarget(event.getTarget())) {
            return Cursor.MOVE;
        }
        return null;
    }

    private boolean inDragBand(Point2D local) {
        return local.getX() >= 0.0 && local.getX() <= panel.getWidth()
                && local.getY() >= 0.0 && local.getY() <= DRAG_BAND_HEIGHT;
    }

    // Bitmask of the resize edges hit at a card-local point (0 = none / outside the card).
    // West/East and North/South are mutually exclusive (else-if), so a card narrower than
    // 2*RESIZE_EDGE never reports both sides and the resize math stays well-defined.
    private int hitResizeEdges(Point2D local) {
        double w = panel.getWidth();
        double h = panel.getHeight();
        if (local.getX() < 0.0 || local.getX() > w || local.getY() < 0.0 || local.getY() > h) {
            return 0;
        }
        int edges = 0;
        if (local.getX() <= RESIZE_EDGE) {
            edges |= EDGE_WEST;
        } else if (local.getX() >= w - RESIZE_EDGE) {
            edges |= EDGE_EAST;
        }
        if (local.getY() <= RESIZE_EDGE) {
            edges |= EDGE_NORTH;
        } else if (local.getY() >= h - RESIZE_EDGE) {
            edges |= EDGE_SOUTH;
        }
        return edges;
    }

    // Edges are hit in card-local coordinates, which run mirrored to the screen under RTL;
    // the cursor names the screen direction.
    private Cursor resizeCursorOnScreen(int edges) {
        int horizontal = edges & (EDGE_WEST | EDGE_EAST);
        if (horizontal != 0 && panel.getEffectiveNodeOrientation() == NodeOrientation.RIGHT_TO_LEFT) {
            edges ^= EDGE_WEST | EDGE_EAST;
        }
        return resizeCursor(edges);
    }

    // Maps an edge bitmask to its resize cursor (corners take priority over single edges);
    // null when no edge is set.
    private static Cursor resizeCursor(int edges) {
        boolean west = (edges & EDGE_WEST) != 0;
        boolean east = (edges & EDGE_EAST) != 0;
        boolean north = (edges & EDGE_NORTH) != 0;
        boolean south = (edges & EDGE_SOUTH) != 0;
        if (north && west) {
            return Cursor.NW_RESIZE;
        }
        if (north && east) {
            return Cursor.NE_RESIZE;
        }
        if (south && west) {
            return Cursor.SW_RESIZE;
        }
        if (south && east) {
            return Cursor.SE_RESIZE;
        }
        if (west) {
            return Cursor.W_RESIZE;
        }
        if (east) {
            return Cursor.E_RESIZE;
        }
        if (north) {
            return Cursor.N_RESIZE;
        }
        if (south) {
            return Cursor.S_RESIZE;
        }
        return null;
    }

    private void onCardMousePressed(MouseEvent event) {
        // Only the primary button starts a gesture; never while animating / hidden.
        if (event.getButton() != MouseButton.PRIMARY || !gesturesEnabled()) {
            return;
        }
        Point2D local = panel.sceneToLocal(event.getSceneX(), event.getSceneY());
        // Resize wins over drag (so the top border band resizes north rather than dragging),
        // and corners win over edges inside resizeCursor / beginResize.
        if (getSkinnable().isResizeEnabled()) {
            int edges = hitResizeEdges(local);
            if (edges != 0) {
                beginResize(edges, event);
                event.consume();
                return;
            }
        }
        if (getSkinnable().isDragEnabled() && inDragBand(local) && !isInteractiveTarget(event.getTarget())) {
            beginDrag(event);
            event.consume();
        }
    }

    private void beginDrag(MouseEvent event) {
        // Start from a fully-cleared state so drag and resize are never both active.
        clearGestureFlags();
        dragActive = true;
        Point2D start = pointerInDialog(event);
        gestureStartX = start.getX();
        gestureStartY = start.getY();
        gestureStartOffsetX = dragOffsetX;
        gestureStartOffsetY = dragOffsetY;
        panel.setCursor(Cursor.MOVE);
    }

    private void beginResize(int edges, MouseEvent event) {
        clearGestureFlags();
        resizeActive = true;
        resizeWest = (edges & EDGE_WEST) != 0;
        resizeEast = (edges & EDGE_EAST) != 0;
        resizeNorth = (edges & EDGE_NORTH) != 0;
        resizeSouth = (edges & EDGE_SOUTH) != 0;
        Point2D start = pointerInDialog(event);
        gestureStartX = start.getX();
        gestureStartY = start.getY();
        gestureStartOffsetX = dragOffsetX;
        gestureStartOffsetY = dragOffsetY;
        gestureStartW = panel.getWidth();
        gestureStartH = panel.getHeight();
        panel.setCursor(resizeCursorOnScreen(edges));
    }

    // The card is laid out in the dialog's own coordinates, which run mirrored to the scene
    // under RTL, so pointer deltas are taken there rather than in the scene.
    private Point2D pointerInDialog(MouseEvent event) {
        return getSkinnable().sceneToLocal(event.getSceneX(), event.getSceneY());
    }

    private void onCardMouseDragged(MouseEvent event) {
        if (!event.isPrimaryButtonDown()) {
            return;
        }
        if (resizeActive) {
            updateResize(event);
            event.consume();
        } else if (dragActive) {
            // Accumulate the raw offset; layoutChildren clamps it into the scene per frame.
            Point2D pointer = pointerInDialog(event);
            dragOffsetX = gestureStartOffsetX + (pointer.getX() - gestureStartX);
            dragOffsetY = gestureStartOffsetY + (pointer.getY() - gestureStartY);
            // The offset is consumed by the control's layoutChildren, so relayout the control.
            getSkinnable().requestLayout();
            event.consume();
        }
    }

    // Center-anchored resize: the grabbed edge follows the pointer while the opposite edge
    // mirrors it, so the card grows / shrinks symmetrically about its current centre, which
    // stays fixed (the centred card's centre = scene centre + dragOffset, independent of the
    // card size, and dragOffset is left untouched — so a centred dialog stays centred and a
    // dragged-off-centre card scales about wherever it is). The grabbed edge moves by the
    // pointer delta, so the size changes by twice it. The per-frame scene clamp in
    // layoutChildren still pins the card on-screen, so growing near an edge can't push it out
    // (no clip needed).
    private void updateResize(MouseEvent event) {
        Point2D pointer = pointerInDialog(event);
        double dx = pointer.getX() - gestureStartX;
        double dy = pointer.getY() - gestureStartY;
        if (resizeEast || resizeWest) {
            double edgeDelta = resizeEast ? dx : -dx;
            userWidth = clampCardWidth(gestureStartW + 2.0 * edgeDelta, availContentWidth);
        }
        if (resizeNorth || resizeSouth) {
            double edgeDelta = resizeSouth ? dy : -dy;
            // Height is for-width: use the (possibly just-updated) card width so the clamp
            // matches what layoutChildren will compute for this frame.
            double widthForHeight = userWidth != null
                    ? clampCardWidth(userWidth, availContentWidth) : panel.getWidth();
            userHeight = clampCardHeight(gestureStartH + 2.0 * edgeDelta, widthForHeight, availContentHeight);
        }
        getSkinnable().requestLayout();
    }

    private void onCardMouseReleased(MouseEvent event) {
        if (gestureInProgress()) {
            // End whichever gesture was active (drag OR resize), then recompute the hover
            // cursor for where the pointer ended up. Geometry is left untouched.
            clearGestureFlags();
            panel.setCursor(resolveHoverCursor(event));
            event.consume();
        }
    }

    private void onCardMouseExited(MouseEvent event) {
        // Don't clear the cursor mid-gesture: drag events keep targeting the card while the
        // pointer roams outside it, and the release handler refreshes the cursor.
        if (!gestureInProgress()) {
            panel.setCursor(null);
        }
    }

    // Walks the pick chain from the event target up to (not including) the card; true if any
    // node is a button (the close (X) included) or a focus-traversable control — those keep
    // their own click handling, so a press on them never starts a drag.
    private boolean isInteractiveTarget(EventTarget target) {
        if (!(target instanceof Node node)) {
            return false;
        }
        while (node != null && node != panel) {
            if (node instanceof ButtonBase || node.isFocusTraversable()) {
                return true;
            }
            node = node.getParent();
        }
        return false;
    }

    // Disabling dragEnabled / resizeEnabled cancels the matching in-flight gesture and stops
    // new ones, but keeps geometry; the cursor is cleared so the next hover recomputes it.
    private void onGestureEnablementChanged() {
        if (!getSkinnable().isDragEnabled()) {
            dragActive = false;
        }
        if (!getSkinnable().isResizeEnabled()) {
            resizeActive = false;
        }
        panel.setCursor(null);
    }

    // Clears every active-gesture flag (drag, resize, and the resize edge set) without
    // touching geometry or the cursor. The single place gesture state ends.
    private void clearGestureFlags() {
        dragActive = false;
        resizeActive = false;
        resizeWest = false;
        resizeEast = false;
        resizeNorth = false;
        resizeSouth = false;
    }

    // Ends any in-flight gesture without touching geometry (called when a transition starts).
    private void cancelGestures() {
        clearGestureFlags();
        panel.setCursor(null);
    }

    // Recenters and drops the user size + drag offset after the dialog has fully hidden, so a
    // re-show starts centered and auto-sized.
    private void resetCardGeometry() {
        cancelGestures();
        dragOffsetX = 0.0;
        dragOffsetY = 0.0;
        userWidth = null;
        userHeight = null;
    }

    // ==================== Dispose ====================

    /**
     * {@inheritDoc}
     */
    @Override
    protected void disposeSkin() {
        // The repeatedly-rebuilt animation field is stopped here explicitly rather
        // than via the disposer, which would hold a stale Timeline reference.
        stopAnimation();
        prevFocusOwner = null;
    }
}
