/**
 * Copyright (c) 2013, 2019 ControlsFX
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *     * Redistributions of source code must retain the above copyright
 * notice, this list of conditions and the following disclaimer.
 *     * Redistributions in binary form must reproduce the above copyright
 * notice, this list of conditions and the following disclaimer in the
 * documentation and/or other materials provided with the distribution.
 *     * Neither the name of ControlsFX, any associated website, nor the
 * names of its contributors may be used to endorse or promote products
 * derived from this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL CONTROLSFX BE LIABLE FOR ANY
 * DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 *
 * Modifications and additions Copyright (c) 2026 leewyatt (rxcontrols project).
 */
package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.utils.RXMath;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.event.Event;
import javafx.event.EventHandler;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Skin;
import javafx.scene.control.TextField;
import javafx.scene.control.skin.TextFieldSkin;
import javafx.scene.layout.StackPane;
import javafx.scene.text.HitInfo;

/**
 * A {@link TextField} skin that renders a leading and a trailing node beside the
 * editor text. It can be installed directly on any {@code TextField}, or
 * subclassed. The skin reads the leading node, the trailing node and the text
 * padding from the three {@link ObservableValue}s it is given, so a subclass can
 * layer defaults on top of the user's selection without writing back to the
 * control's own properties.
 * <pre>{@code
 * ObjectProperty<Node> leading = new SimpleObjectProperty<>(searchIcon);
 * ObjectProperty<Node> trailing = new SimpleObjectProperty<>();
 * ObjectProperty<Insets> padding = new SimpleObjectProperty<>(new Insets(0, 6, 0, 6));
 * textField.setSkin(new RXFieldBaseSkin(textField, leading, trailing, padding));
 * }</pre>
 * <p>
 * Contract for the supplied observables: {@code effectiveLeading} and
 * {@code effectiveTrailing} should not resolve to the same {@link Node} instance
 * at the same time. {@link io.github.leewyatt.rxcontrols.RXTextField}
 * enforces this for its own setters by clearing the opposite slot when the
 * same node is moved across — see its slot migration semantics. Subclasses
 * that bypass {@code RXTextField}'s setters (or feed in custom effective
 * observables) are responsible for the same uniqueness; if both observables
 * resolve to the same node, the slot assigned last keeps it (JavaFX reparents
 * the node) and the other slot renders empty until the node is free again.
 * <p>
 * Each slot is laid out at its preferred width. When the field is narrower than
 * that needs, the slots give up width in proportion to the room between their
 * preferred and minimum widths, never shrinking below the minimum, so the
 * field's minimum width is honored.
 * <p>
 * On JavaFX 17, {@code setSkin} ignores a new skin of the same class as the
 * installed one after its constructor has run. This skin fills the slots only
 * once it is installed, so such a skin leaves the slot nodes where they are,
 * but the text nodes that the JavaFX {@code TextFieldSkin} constructor adds stay
 * in the control. To change the slots or the padding, change the values of the
 * observables given here instead of installing another instance.
 * <p>
 * JavaFX 17's {@link TextFieldSkin} also leaves text and selection listeners
 * attached after disposal. Install a custom skin before the first CSS pass.
 * Use CSS for theme changes and create a new field to switch skin classes.
 * <p>
 * {@code effectiveTextPadding} resolves to the active text-editor inner
 * padding. A {@code null} value is treated as {@link Insets#EMPTY}, and a
 * negative or non-finite side as {@code 0}.
 * Horizontal values are the exact gap between a present slot and the text;
 * vertical values stack on top of the control's own vertical padding and feed
 * into the pref/min height computation.
 */
public class RXFieldBaseSkin extends TextFieldSkin {

    private static final PseudoClass HAS_LEADING = PseudoClass.getPseudoClass("has-leading");
    private static final PseudoClass HAS_TRAILING = PseudoClass.getPseudoClass("has-trailing");
    private static final PseudoClass HAS_NO_SLOTS = PseudoClass.getPseudoClass("has-no-slots");

    private static final String LEADING_SLOT_CLASS = "leading-slot";
    private static final String TRAILING_SLOT_CLASS = "trailing-slot";

    /**
     * Single cleanup channel for this skin and its subclasses. Subclasses
     * register their own listeners / handlers here too, so the whole chain
     * tears down through this base class's {@link #dispose()} in LIFO order
     * (subclass-registered tasks first, then base, then {@code super}).
     */
    protected final RXSkinDisposer disposer = new RXSkinDisposer();

    private final TextField control;
    private final ObservableValue<Node> effectiveLeading;
    private final ObservableValue<Node> effectiveTrailing;
    private final ObservableValue<Insets> effectiveTextPadding;

    private StackPane leadingSlot;
    private StackPane trailingSlot;

    /** Pending hook that fills the slots once this skin actually attaches. */
    private ChangeListener<Skin<?>> pendingAttachListener;

    private final ChangeListener<Boolean> slotNeedsLayoutListener = (obs, oldVal, newVal) -> {
        if (Boolean.TRUE.equals(newVal)) {
            getSkinnable().requestLayout();
        }
    };

    // A button in a slot fires its ActionEvent through the field, whose onAction
    // would take it for the user pressing Enter (submitting a form, say). The
    // event stops at the slot, after the button's own handlers have run.
    private final EventHandler<ActionEvent> slotActionStopper = Event::consume;

    /**
     * Creates the skin.
     *
     * @param control              the text field being skinned
     * @param effectiveLeading     the node to show in the leading slot, or {@code null}
     * @param effectiveTrailing    the node to show in the trailing slot, or {@code null}
     * @param effectiveTextPadding the padding between the slots and the editor text;
     *                             {@code null} means {@link Insets#EMPTY}
     */
    public RXFieldBaseSkin(TextField control,
                           ObservableValue<Node> effectiveLeading,
                           ObservableValue<Node> effectiveTrailing,
                           ObservableValue<Insets> effectiveTextPadding) {
        super(control);
        this.control = control;
        this.effectiveLeading = effectiveLeading;
        this.effectiveTrailing = effectiveTrailing;
        this.effectiveTextPadding = effectiveTextPadding;

        disposer.registerListener(effectiveLeading, (obs, oldVal, newVal) -> updateLeading());
        disposer.registerListener(effectiveTrailing, (obs, oldVal, newVal) -> updateTrailing());
        disposer.registerListener(effectiveTextPadding,
                (obs, oldVal, newVal) -> getSkinnable().requestLayout());
        // Wrappers are rebuilt over the skin's lifetime, so the disposer reads
        // the live fields at dispose time instead of capturing a stale slot.
        // JFX17's SkinBase / TextFieldSkin dispose() do NOT remove children from
        // the control, so every skin must detach its own nodes — otherwise on
        // skin replacement the old slots linger in the children as ghosts.
        disposer.registerDisposeTask(() -> {
            leadingSlot = releaseSlot(leadingSlot);
            trailingSlot = releaseSlot(trailingSlot);
        });
        // The replacement skin is built before this one is disposed, so the slot
        // pseudo-classes are cleared only when the replacement does not set them.
        disposer.registerDisposeTask(() -> {
            if (!(control.getSkin() instanceof RXFieldBaseSkin)) {
                control.pseudoClassStateChanged(HAS_LEADING, false);
                control.pseudoClassStateChanged(HAS_TRAILING, false);
                control.pseudoClassStateChanged(HAS_NO_SLOTS, false);
            }
        });

        // The slots take the user's nodes only once this skin attaches: JFX17's
        // setSkin ignores a new skin of the installed class after its constructor
        // has run, and taking the nodes here would pull them out of the installed
        // skin's slots.
        pendingAttachListener = (obs, oldSkin, newSkin) -> {
            if (newSkin == this) {
                control.skinProperty().removeListener(pendingAttachListener);
                pendingAttachListener = null;
                updateLeading();
                updateTrailing();
            } else if (newSkin != null) {
                // Another skin won; this instance will never attach.
                control.skinProperty().removeListener(pendingAttachListener);
                pendingAttachListener = null;
            }
        };
        control.skinProperty().addListener(pendingAttachListener);
        disposer.registerDisposeTask(() -> {
            if (pendingAttachListener != null) {
                control.skinProperty().removeListener(pendingAttachListener);
                pendingAttachListener = null;
            }
        });
    }

    // ==================== Children / pseudo-class wiring ====================

    private void updateLeading() {
        if (control.getSkin() != this) {
            return;
        }
        leadingSlot = updateSlot(leadingSlot, effectiveLeading.getValue(),
                Pos.CENTER_LEFT, LEADING_SLOT_CLASS);
        reclaimOrphan(trailingSlot, effectiveTrailing.getValue());
        updateSlotState();
    }

    private void updateTrailing() {
        if (control.getSkin() != this) {
            return;
        }
        trailingSlot = updateSlot(trailingSlot, effectiveTrailing.getValue(),
                Pos.CENTER_RIGHT, TRAILING_SLOT_CLASS);
        reclaimOrphan(leadingSlot, effectiveLeading.getValue());
        updateSlotState();
    }

    // Only the changed side is touched: the other slot's node stays attached, so
    // it keeps its CSS and interaction state.
    private StackPane updateSlot(StackPane slot, Node content, Pos alignment, String styleClass) {
        if (content == null) {
            return releaseSlot(slot);
        }
        if (slot == null) {
            return createSlot(content, alignment, styleClass);
        }
        slot.getChildren().setAll(content);
        return slot;
    }

    // While both slots resolve to the same node, the slot assigned last holds it.
    // When that slot lets go, the node is left without a parent; give it back.
    private void reclaimOrphan(StackPane slot, Node content) {
        if (slot != null && content != null && content.getParent() == null) {
            slot.getChildren().setAll(content);
        }
    }

    private void updateSlotState() {
        control.pseudoClassStateChanged(HAS_LEADING, leadingSlot != null);
        control.pseudoClassStateChanged(HAS_TRAILING, trailingSlot != null);
        control.pseudoClassStateChanged(HAS_NO_SLOTS, leadingSlot == null && trailingSlot == null);
        // Adding or removing an unmanaged child does not invalidate the skin's
        // layout on its own, so the text would keep its previous left offset
        // until something else triggered a layout pass.
        control.requestLayout();
    }

    private StackPane createSlot(Node content, Pos alignment, String styleClass) {
        StackPane slot = new StackPane(content);
        // Unmanaged: we size/position it manually in layoutChildren. The
        // downside is that the slot's requestLayout() does not walk up to
        // the skin — see needsLayoutProperty listener below for the bridge.
        slot.setManaged(false);
        slot.setAlignment(alignment);
        slot.getStyleClass().add(styleClass);
        // CSS pseudo-class changes on the slot (e.g. :hover bumping padding)
        // flip its needsLayout flag. Without this bridge the skin would not
        // re-run layoutChildren and the slot's outer bounds would stay
        // stale until something else invalidated the control.
        slot.needsLayoutProperty().addListener(slotNeedsLayoutListener);
        slot.addEventHandler(ActionEvent.ACTION, slotActionStopper);
        getChildren().add(slot);
        return slot;
    }

    private StackPane releaseSlot(StackPane slot) {
        if (slot != null) {
            slot.needsLayoutProperty().removeListener(slotNeedsLayoutListener);
            slot.removeEventHandler(ActionEvent.ACTION, slotActionStopper);
            slot.getChildren().clear();
            getChildren().remove(slot);
        }
        return null;
    }

    // ==================== Layout ====================

    private Insets getEffectiveTextPadding() {
        Insets padding = effectiveTextPadding.getValue();
        if (padding == null) {
            return Insets.EMPTY;
        }
        double top = RXMath.sanitizeFiniteNonNegative(padding.getTop());
        double right = RXMath.sanitizeFiniteNonNegative(padding.getRight());
        double bottom = RXMath.sanitizeFiniteNonNegative(padding.getBottom());
        double left = RXMath.sanitizeFiniteNonNegative(padding.getLeft());
        if (top == padding.getTop() && right == padding.getRight()
                && bottom == padding.getBottom() && left == padding.getLeft()) {
            return padding;
        }
        return new Insets(top, right, bottom, left);
    }

    private double resolveLeadingAdjust(double leftInset, double leadingWidth) {
        Insets tp = getEffectiveTextPadding();
        double tpLeft = snapSizeX(tp.getLeft());
        if (leadingSlot == null) {
            return tpLeft;
        }
        return leadingWidth + tpLeft - leftInset;
    }

    private double resolveTrailingAdjust(double rightInset, double trailingWidth) {
        Insets tp = getEffectiveTextPadding();
        double tpRight = snapSizeX(tp.getRight());
        if (trailingSlot == null) {
            return tpRight;
        }
        return trailingWidth + tpRight - rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren(double x, double y, double w, double h) {
        final double topInset = snappedTopInset();
        final double bottomInset = snappedBottomInset();
        final double leftInset = snappedLeftInset();
        final double rightInset = snappedRightInset();
        final double fullH = h + topInset + bottomInset;

        final double leadingPref = leadingSlot == null
                ? 0.0 : snapSizeX(leadingSlot.prefWidth(fullH));
        final double trailingPref = trailingSlot == null
                ? 0.0 : snapSizeX(trailingSlot.prefWidth(fullH));
        double leadingWidth = leadingPref;
        double trailingWidth = trailingPref;
        // Width the slots must give up so the editor keeps its own minimum width.
        final double editorMin = super.computeMinWidth(-1, topInset, rightInset, bottomInset, leftInset)
                - leftInset - rightInset;
        final double deficit = editorMin + resolveLeadingAdjust(leftInset, leadingPref)
                + resolveTrailingAdjust(rightInset, trailingPref) - w;
        if (deficit > 0.0) {
            final double leadingSlack = slotSlack(leadingSlot, leadingPref, fullH);
            final double trailingSlack = slotSlack(trailingSlot, trailingPref, fullH);
            final double slack = leadingSlack + trailingSlack;
            if (slack > 0.0) {
                final double shrink = Math.min(deficit, slack);
                leadingWidth = snapSizeX(leadingPref - shrink * leadingSlack / slack);
                trailingWidth = snapSizeX(trailingPref - shrink * trailingSlack / slack);
            }
        }

        final Insets tp = getEffectiveTextPadding();
        final double tpTop = snapSizeY(tp.getTop());
        final double tpBottom = snapSizeY(tp.getBottom());

        final double leadingAdjust = resolveLeadingAdjust(leftInset, leadingWidth);
        final double trailingAdjust = resolveTrailingAdjust(rightInset, trailingWidth);

        final double innerWidth = Math.max(0.0, w - leadingAdjust - trailingAdjust);
        final double innerHeight = Math.max(0.0, h - tpTop - tpBottom);

        layoutEditor(() -> super.layoutChildren(x + leadingAdjust, y + tpTop, innerWidth, innerHeight));

        // Wrappers sit flush against the control's outer bounds and span the
        // full control height — independent of -fx-padding and -rx-text-padding.
        if (leadingSlot != null) {
            leadingSlot.resizeRelocate(x - leftInset, y - topInset, leadingWidth, fullH);
        }
        if (trailingSlot != null) {
            trailingSlot.resizeRelocate(x + w + rightInset - trailingWidth, y - topInset, trailingWidth, fullH);
        }
    }

    private double slotSlack(StackPane slot, double prefWidth, double height) {
        if (slot == null) {
            return 0.0;
        }
        return Math.max(0.0, prefWidth - snapSizeX(slot.minWidth(height)));
    }

    /**
     * Runs the {@code TextFieldSkin} layout of the editor area. Subclasses that swap
     * the displayed text outside TextFieldSkin's knowledge (password reveal) wrap the
     * call to fix up its text placement; the default simply runs it.
     *
     * @param editorLayout the call into {@code TextFieldSkin.layoutChildren}
     */
    protected void layoutEditor(Runnable editorLayout) {
        editorLayout.run();
    }

    /**
     * Horizontal offset, within the content area, from its left edge to where
     * the text editor begins — past any left slot and the left text padding.
     * Reflects the most recent {@link #layoutChildren} pass (it reads the
     * laid-out leading-slot width), so call it after {@code super.layoutChildren}.
     * Subclasses that position content which must line up with the editor text
     * (for example a floating label) use this so they track the editor exactly
     * in both the slot-present and slot-absent cases.
     *
     * @return the editor's left offset within the content area
     */
    protected final double editorLeadingOffset() {
        final double leftInset = snappedLeftInset();
        final double leadingWidth = leadingSlot == null ? 0.0 : leadingSlot.getWidth();
        return resolveLeadingAdjust(leftInset, leadingWidth);
    }

    /**
     * Trailing-side counterpart of {@link #editorLeadingOffset()}: the horizontal
     * offset, within the content area, from its right edge back to where the
     * text editor ends — past any right slot and the right text padding.
     * Reflects the most recent {@link #layoutChildren} pass, so call it after
     * {@code super.layoutChildren}.
     *
     * @return the editor's right offset within the content area
     */
    protected final double editorTrailingOffset() {
        final double rightInset = snappedRightInset();
        final double trailingWidth = trailingSlot == null ? 0.0 : trailingSlot.getWidth();
        return resolveTrailingAdjust(rightInset, trailingWidth);
    }

    /** {@inheritDoc} */
    @Override
    public HitInfo getIndex(double x, double y) {
        // Use the last-laid-out slot width rather than prefWidth: a CSS
        // state change (e.g. :hover bumping padding) can shift prefWidth before
        // relayout, which makes hit-testing drift by a few pixels.
        final double leftInset = snappedLeftInset();
        final double leadingWidth = leadingSlot == null ? 0.0 : leadingSlot.getWidth();
        final double leadingAdjust = resolveLeadingAdjust(leftInset, leadingWidth);
        // layoutChildren shifts the inner editor by +tpTop; getIndex must
        // subtract the same offset so click / drag-select hit-tests land on
        // the visible glyph instead of tpTop pixels above it.
        final Insets tp = getEffectiveTextPadding();
        final double tpTop = snapSizeY(tp.getTop());
        return super.getIndex(x - leadingAdjust, y - tpTop);
    }

    /** {@inheritDoc} */
    @Override
    public double computeBaselineOffset(double topInset, double rightInset, double bottomInset, double leftInset) {
        return topInset + editorBaseline(baselineContentHeight(topInset, bottomInset));
    }

    /**
     * Content height (the control height minus the vertical insets) the baseline is
     * measured against: the laid-out height, or the preferred height before the
     * first layout.
     *
     * @param topInset    the top inset
     * @param bottomInset the bottom inset
     * @return the content height
     */
    protected final double baselineContentHeight(double topInset, double bottomInset) {
        double height = getSkinnable().getHeight();
        if (!(height > 0.0)) {
            height = getSkinnable().prefHeight(-1);
        }
        return Math.max(0.0, height - topInset - bottomInset);
    }

    /**
     * Baseline of the editor text, measured from the top of an editor band of the
     * given height. The text is placed the way TextFieldSkin places it: shifted down
     * by the top text padding, then aligned by the field's vertical alignment in the
     * band left after the text padding. TextFieldSkin's own baseline assumes that
     * band is exactly as tall as the text, which stops holding once a taller slot
     * stretches the field.
     *
     * @param editorHeight height of the band the editor is laid out in
     * @return the text baseline offset within that band
     */
    protected final double editorBaseline(double editorHeight) {
        final Insets tp = getEffectiveTextPadding();
        final double tpTop = snapSizeY(tp.getTop());
        final double tpBottom = snapSizeY(tp.getBottom());
        final double groupHeight = Math.max(0.0, editorHeight - tpTop - tpBottom);
        final double ascent = super.computeBaselineOffset(0.0, 0.0, 0.0, 0.0);
        final double descent = super.computePrefHeight(-1, 0.0, 0.0, 0.0, 0.0) - ascent;
        final double textY;
        switch (getSkinnable().getAlignment().getVpos()) {
            case TOP:
                textY = ascent;
                break;
            case CENTER:
                textY = (ascent + groupHeight - descent) / 2.0;
                break;
            case BOTTOM:
            default:
                textY = groupHeight - descent;
                break;
        }
        return tpTop + textY;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double h, double topInset, double rightInset, double bottomInset, double leftInset) {
        final double pw = super.computePrefWidth(h, topInset, rightInset, bottomInset, leftInset);
        final double leadingWidth = leadingSlot == null ? 0.0 : snapSizeX(leadingSlot.prefWidth(h));
        final double trailingWidth = trailingSlot == null ? 0.0 : snapSizeX(trailingSlot.prefWidth(h));
        final double leadingAdjust = resolveLeadingAdjust(leftInset, leadingWidth);
        final double trailingAdjust = resolveTrailingAdjust(rightInset, trailingWidth);
        return pw + leadingAdjust + trailingAdjust;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double w, double topInset, double rightInset, double bottomInset, double leftInset) {
        final double ph = super.computePrefHeight(w, topInset, rightInset, bottomInset, leftInset);
        final double leadingHeight = leadingSlot == null ? 0.0 : snapSizeY(leadingSlot.prefHeight(-1));
        final double trailingHeight = trailingSlot == null ? 0.0 : snapSizeY(trailingSlot.prefHeight(-1));
        final Insets tp = getEffectiveTextPadding();
        final double tpTop = snapSizeY(tp.getTop());
        final double tpBottom = snapSizeY(tp.getBottom());
        // Wrappers span the full control height (resizeRelocate uses fullH),
        // so bare slot heights already represent the slot region without
        // needing the vertical insets added back. textPadding adds height to
        // the text-editor region only — it stacks on ph but not on sidesH.
        final double sidesH = Math.max(leadingHeight, trailingHeight);
        return Math.max(ph + tpTop + tpBottom, sidesH);
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinWidth(double h, double topInset, double rightInset, double bottomInset, double leftInset) {
        final double mw = super.computeMinWidth(h, topInset, rightInset, bottomInset, leftInset);
        final double leadingWidth = leadingSlot == null ? 0.0 : snapSizeX(leadingSlot.minWidth(h));
        final double trailingWidth = trailingSlot == null ? 0.0 : snapSizeX(trailingSlot.minWidth(h));
        final double leadingAdjust = resolveLeadingAdjust(leftInset, leadingWidth);
        final double trailingAdjust = resolveTrailingAdjust(rightInset, trailingWidth);
        return mw + leadingAdjust + trailingAdjust;
    }

    // computeMinHeight is deliberately not overridden: TextFieldSkin implements
    // it as `return computePrefHeight(...)` — a virtual call that already lands
    // on the most-derived, padding-inclusive override above. Re-adding the
    // vertical text padding (or subclass bands) here would double-count it and
    // break the min <= pref invariant, pushing every managed parent to lay the
    // control out taller than its pref.

    // ==================== Lifecycle ====================

    /** {@inheritDoc} */
    @Override
    public void dispose() {
        // Runs all registered cleanup (this skin's and any subclass's) in LIFO
        // order, then lets TextFieldSkin tear down its own nodes.
        RXSkinDisposer.disposeInOrder(disposer::dispose, super::dispose);
    }
}
