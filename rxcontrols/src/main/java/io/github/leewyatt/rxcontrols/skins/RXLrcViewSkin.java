package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXLrcView;
import io.github.leewyatt.rxcontrols.event.RXLrcLineEvent;
import io.github.leewyatt.rxcontrols.lrc.LrcDocument;
import io.github.leewyatt.rxcontrols.lrc.LrcLine;
import io.github.leewyatt.rxcontrols.utils.RXMath;
import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.value.ChangeListener;
import javafx.css.PseudoClass;
import javafx.event.EventHandler;
import javafx.geometry.HPos;
import javafx.geometry.VPos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;

/**
 * Skin for {@link RXLrcView}.
 */
public class RXLrcViewSkin extends RXSkinBase<RXLrcView> {

    // ==================== Constants ====================

    private static final int NO_LINE_INDEX = -1;
    private static final int SEEK_JUMP_THRESHOLD = 1;
    private static final double DEFAULT_PREF_WIDTH = 280.0;
    private static final double DEFAULT_PREF_HEIGHT = 360.0;
    private static final double BOUNDARY_RESISTANCE = 0.35;
    private static final double CLICK_SUPPRESSION_DISTANCE = 3.0;
    private static final double EMPHASIS_EPSILON = 0.001;
    private static final double GEOMETRY_EPSILON = 0.25;
    private static final Duration REBOUND_DURATION = Duration.millis(180.0);
    private static final Interpolator INTERPOLATOR =
            Interpolator.SPLINE(0.25, 0.1, 0.25, 1.0);
    private static final PseudoClass CURRENT_PSEUDO_CLASS =
            PseudoClass.getPseudoClass("current");

    // ==================== Nodes ====================

    private final Pane viewport = new ManualPane();
    private final Pane content = new ManualPane();
    private final Rectangle clip = new Rectangle();
    private final List<LineNode> lineNodes = new ArrayList<>();

    // ==================== Geometry ====================

    private double[] lineTops = new double[0];
    private double[] lineHeights = new double[0];
    private double contentTotalHeight;
    private boolean metricsDirty = true;
    private boolean snapPendingLayout = true;
    private long lastLineTimeMillis = Long.MIN_VALUE;

    // ==================== Animation ====================

    private final DoubleProperty autoTranslateY = new SimpleDoubleProperty();
    private final DoubleProperty manualOffsetY = new SimpleDoubleProperty();
    private final Timeline scrollAnim = new Timeline();
    private final Timeline emphasisAnim = new Timeline();
    private final Timeline reboundAnim = new Timeline();
    private final Timeline recoverAnim = new Timeline();
    private final PauseTransition recoverPause = new PauseTransition();

    // ==================== Manual Browse ====================

    private double dragStartY;
    private double dragStartManualOffsetY;
    private boolean dragging;
    private boolean manualBrowsing;
    private boolean suppressNextClick;

    // ==================== Listeners ====================

    private final ChangeListener<Number> currentLineIndexListener =
            (observable, oldValue, newValue) -> onCurrentLineIndexChanged(
                    oldValue.intValue(), newValue.intValue());
    private final ChangeListener<LrcDocument> documentListener =
            (observable, oldValue, newValue) -> onDocumentChanged();
    private final ChangeListener<Node> placeholderListener =
            (observable, oldValue, newValue) -> onPlaceholderChanged(oldValue, newValue);
    private final Runnable metricsInvalidationAction = () -> {
        metricsDirty = true;
        getSkinnable().requestLayout();
    };
    private final Runnable scaleInvalidationAction =
            () -> snapEmphasis(getSkinnable().getCurrentLineIndex());
    private final Runnable dragBrowseEnabledInvalidationAction = () -> {
        if (!getSkinnable().isDragBrowseEnabled()) {
            stopDraggingAndRecover();
        }
    };
    private final Runnable translateInvalidationAction = this::applyDisplayTranslate;
    private final EventHandler<MouseEvent> lineClickHandler = this::onLineClicked;
    private final EventHandler<MouseEvent> browseMousePressedHandler = this::onBrowseMousePressed;
    private final EventHandler<MouseEvent> browseMouseDraggedHandler = this::onBrowseMouseDragged;
    private final EventHandler<MouseEvent> browseMouseReleasedHandler = this::onBrowseMouseReleased;
    private final EventHandler<MouseEvent> browseMouseClickedHandler = this::onBrowseMouseClicked;
    private final EventHandler<ScrollEvent> browseScrollHandler = this::onBrowseScroll;

    // ==================== Constructors ====================

    /**
     * Creates the skin for the given control.
     *
     * @param control the control
     */
    public RXLrcViewSkin(RXLrcView control) {
        super(control);

        viewport.getStyleClass().add("viewport");
        content.getStyleClass().add("content");
        viewport.setClip(clip);
        viewport.getChildren().add(content);
        installPlaceholder(control.getPlaceholder());
        getChildren().setAll(viewport);

        scrollAnim.setCycleCount(1);
        emphasisAnim.setCycleCount(1);
        reboundAnim.setCycleCount(1);
        reboundAnim.setOnFinished(event -> onReboundFinished());
        recoverAnim.setCycleCount(1);
        recoverAnim.setOnFinished(event -> onRecoverFinished());
        recoverPause.setOnFinished(event -> startRecoverAnimation());

        disposer.registerListener(control.currentLineIndexProperty(), currentLineIndexListener);
        disposer.registerListener(control.documentProperty(), documentListener);
        disposer.registerListener(control.placeholderProperty(), placeholderListener);
        disposer.registerListener(control.lineSpacingProperty(), metricsInvalidationAction);
        disposer.registerListener(control.currentLinePositionProperty(), metricsInvalidationAction);
        disposer.registerListener(control.currentLineScaleProperty(), scaleInvalidationAction);
        disposer.registerListener(control.dragBrowseEnabledProperty(), dragBrowseEnabledInvalidationAction);
        disposer.registerListener(autoTranslateY, translateInvalidationAction);
        disposer.registerListener(manualOffsetY, translateInvalidationAction);
        disposer.registerEventHandler(content, MouseEvent.MOUSE_CLICKED, lineClickHandler);
        disposer.registerEventHandler(viewport, MouseEvent.MOUSE_PRESSED, browseMousePressedHandler);
        disposer.registerEventHandler(viewport, MouseEvent.MOUSE_DRAGGED, browseMouseDraggedHandler);
        disposer.registerEventHandler(viewport, MouseEvent.MOUSE_RELEASED, browseMouseReleasedHandler);
        disposer.registerEventHandler(viewport, MouseEvent.MOUSE_CLICKED, browseMouseClickedHandler);
        disposer.registerEventHandler(viewport, ScrollEvent.SCROLL, browseScrollHandler);
        disposer.registerDisposeTask(scrollAnim::stop);
        disposer.registerDisposeTask(emphasisAnim::stop);
        disposer.registerDisposeTask(reboundAnim::stop);
        disposer.registerDisposeTask(recoverAnim::stop);
        disposer.registerDisposeTask(recoverPause::stop);
        disposer.registerDisposeTask(() -> viewport.setClip(null));

        rebuildLineNodes();
        syncCurrentLineState();
        updatePlaceholderState();
    }

    // ==================== Layout ====================

    /**
     * {@inheritDoc}
     */
    @Override
    protected void layoutChildren(double x, double y, double w, double h) {
        double width = Math.max(0.0, w);
        double height = Math.max(0.0, h);
        viewport.resizeRelocate(x, y, width, height);
        clip.setX(0.0);
        clip.setY(0.0);
        clip.setWidth(width);
        clip.setHeight(height);

        boolean geometryChanged = measureLines(width, height);

        content.resizeRelocate(0.0, 0.0, width, contentTotalHeight);
        for (int i = 0; i < lineNodes.size(); i++) {
            lineNodes.get(i).resizeRelocate(0.0, lineTops[i], width, lineHeights[i]);
        }

        // The :current font-weight toggle changes the text node's layout bounds,
        // which force-marks this control NEEDS_LAYOUT one pulse after every line
        // change (Node#doNotifyLayoutBoundsChanged -> Parent#requestLayout(true)).
        // Snapping unconditionally here would kill the scroll and emphasis
        // animations right after they start, so snap only when the vertical
        // geometry really changed or a snap was explicitly requested.
        if (geometryChanged || snapPendingLayout) {
            snapPendingLayout = false;
            updateTranslateAfterLayout();
        }
        layoutPlaceholder(width, height);
        applyDisplayTranslate();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return leftInset + DEFAULT_PREF_WIDTH + rightInset;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset,
                                       double bottomInset, double leftInset) {
        return topInset + DEFAULT_PREF_HEIGHT + bottomInset;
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

    // ==================== Document ====================

    private void onDocumentChanged() {
        resetManualBrowseState();
        rebuildLineNodes();
        metricsDirty = true;
        snapPendingLayout = true;
        lastLineTimeMillis = Long.MIN_VALUE;
        syncCurrentLineState();
        updatePlaceholderState();
        getSkinnable().requestLayout();
    }

    private void rebuildLineNodes() {
        lineNodes.clear();
        LrcDocument document = getSkinnable().getDocument();
        if (document != null) {
            for (LrcLine line : document.lines()) {
                lineNodes.add(new LineNode(line));
            }
        }
        content.getChildren().setAll(lineNodes);
        lineTops = new double[lineNodes.size()];
        lineHeights = new double[lineNodes.size()];
        metricsDirty = true;
    }

    // ==================== Placeholder ====================

    private void onPlaceholderChanged(Node oldValue, Node newValue) {
        if (oldValue != null) {
            viewport.getChildren().remove(oldValue);
        }
        installPlaceholder(newValue);
        updatePlaceholderState();
        getSkinnable().requestLayout();
    }

    private void installPlaceholder(Node placeholder) {
        if (placeholder == null) {
            return;
        }
        if (!placeholder.getStyleClass().contains("placeholder")) {
            placeholder.getStyleClass().add("placeholder");
        }
        placeholder.setTranslateY(manualOffsetY.get());
        if (!viewport.getChildren().contains(placeholder)) {
            viewport.getChildren().add(placeholder);
        }
    }

    private void updatePlaceholderState() {
        Node placeholder = getSkinnable().getPlaceholder();
        boolean empty = isDocumentEmpty();
        if (placeholder != null) {
            placeholder.setVisible(empty);
            placeholder.setManaged(empty);
        }
        content.setVisible(!empty);
        content.setManaged(!empty);
    }

    private void layoutPlaceholder(double width, double height) {
        Node placeholder = getSkinnable().getPlaceholder();
        if (placeholder == null || !placeholder.isVisible()) {
            return;
        }
        layoutInArea(placeholder, 0.0, 0.0, width, height, 0.0, HPos.CENTER, VPos.CENTER);
    }

    private boolean isDocumentEmpty() {
        LrcDocument document = getSkinnable().getDocument();
        return document == null || document.isEmpty();
    }

    // ==================== Current Line ====================

    private void onCurrentLineIndexChanged(int oldIndex, int newIndex) {
        applyCurrentPseudo(oldIndex, false);
        applyCurrentPseudo(newIndex, true);

        if (metricsDirty || lineTops.length != lineNodes.size()) {
            snapPendingLayout = true;
            getSkinnable().requestLayout();
            updateLastLineTime(newIndex);
            return;
        }

        boolean snap = shouldSnap(oldIndex, newIndex) || !isPositiveFiniteAnimationDuration();
        if (snap) {
            snapEmphasis(newIndex);
        } else {
            playEmphasis(newIndex);
        }

        double target = targetTranslateY(newIndex, viewport.getHeight());
        if (manualBrowsing) {
            double displayedTranslate = displayTranslateY();
            boolean reboundRunning = reboundAnim.getStatus() == Animation.Status.RUNNING;
            boolean recoverRunning = recoverAnim.getStatus() == Animation.Status.RUNNING;
            scrollAnim.stop();
            reboundAnim.stop();
            recoverAnim.stop();
            shiftDragStart(autoTranslateY.get() - target);
            autoTranslateY.set(target);
            manualOffsetY.set(displayedTranslate - target);
            if (reboundRunning) {
                startReboundThenRecover();
            } else if (recoverRunning) {
                startRecoverAnimation();
            }
            updateLastLineTime(newIndex);
            return;
        }

        applyScroll(snap, target);
        updateLastLineTime(newIndex);
    }

    private void syncCurrentLineState() {
        emphasisAnim.stop();
        emphasisAnim.getKeyFrames().clear();
        for (LineNode lineNode : lineNodes) {
            lineNode.pseudoClassStateChanged(CURRENT_PSEUDO_CLASS, false);
            lineNode.setScaleX(1.0);
            lineNode.setScaleY(1.0);
            lineNode.setTranslateY(0.0);
        }
        applyCurrentPseudo(getSkinnable().getCurrentLineIndex(), true);
        updateLastLineTime(getSkinnable().getCurrentLineIndex());
    }

    private void applyCurrentPseudo(int index, boolean current) {
        if (index < 0 || index >= lineNodes.size()) {
            return;
        }
        lineNodes.get(index).pseudoClassStateChanged(CURRENT_PSEUDO_CLASS, current);
    }

    // ==================== Emphasis ====================

    private void snapEmphasis(int currentIndex) {
        emphasisAnim.stop();
        if (metricsDirty || lineHeights.length != lineNodes.size()) {
            // Metrics are stale; force the pending layout pass to re-snap with
            // fresh heights even when the geometry turns out unchanged.
            snapPendingLayout = true;
            return;
        }
        double scale = effectiveScale();
        double expansion = gapExpansion(currentIndex);
        for (int i = 0; i < lineNodes.size(); i++) {
            LineNode node = lineNodes.get(i);
            double targetScale = i == currentIndex ? scale : 1.0;
            node.setScaleX(targetScale);
            node.setScaleY(targetScale);
            node.setTranslateY(shiftTargetFor(i, currentIndex, expansion));
        }
    }

    private void playEmphasis(int currentIndex) {
        emphasisAnim.stop();
        if (metricsDirty || lineHeights.length != lineNodes.size()) {
            return;
        }
        double scale = effectiveScale();
        double expansion = gapExpansion(currentIndex);
        List<KeyValue> keyValues = new ArrayList<>();
        for (int i = 0; i < lineNodes.size(); i++) {
            LineNode node = lineNodes.get(i);
            double targetScale = i == currentIndex ? scale : 1.0;
            if (Math.abs(node.getScaleX() - targetScale) > EMPHASIS_EPSILON
                    || Math.abs(node.getScaleY() - targetScale) > EMPHASIS_EPSILON) {
                keyValues.add(new KeyValue(node.scaleXProperty(), targetScale, INTERPOLATOR));
                keyValues.add(new KeyValue(node.scaleYProperty(), targetScale, INTERPOLATOR));
            }
            double targetShift = shiftTargetFor(i, currentIndex, expansion);
            if (Math.abs(node.getTranslateY() - targetShift) > EMPHASIS_EPSILON) {
                keyValues.add(new KeyValue(node.translateYProperty(), targetShift, INTERPOLATOR));
            }
        }
        if (keyValues.isEmpty()) {
            return;
        }
        emphasisAnim.getKeyFrames().setAll(new KeyFrame(
                getSkinnable().getAnimationDuration(),
                keyValues.toArray(new KeyValue[0])));
        emphasisAnim.playFromStart();
    }

    private double effectiveScale() {
        double scale = getSkinnable().getCurrentLineScale();
        if (!Double.isFinite(scale) || scale <= 0.0) {
            return 1.0;
        }
        return scale;
    }

    // Half the extra height the scaled current line paints beyond its layout bounds;
    // neighbours shift away by this amount so the visual gap stays equal to lineSpacing.
    private double gapExpansion(int currentIndex) {
        if (currentIndex < 0 || currentIndex >= lineHeights.length) {
            return 0.0;
        }
        return (effectiveScale() - 1.0) * lineHeights[currentIndex] / 2.0;
    }

    private static double shiftTargetFor(int index, int currentIndex, double expansion) {
        if (currentIndex < 0 || index == currentIndex) {
            return 0.0;
        }
        return index < currentIndex ? -expansion : expansion;
    }

    // ==================== Geometry ====================

    private boolean measureLines(double width, double height) {
        double position = RXMath.clampFinite(getSkinnable().getCurrentLinePosition(),
                0.0, 1.0, 0.0);
        double spacing = Math.max(0.0, getSkinnable().getLineSpacing());
        double y = height * position;
        boolean changed = false;

        for (int i = 0; i < lineNodes.size(); i++) {
            LineNode line = lineNodes.get(i);
            double lineHeight = Math.max(0.0, line.prefHeight(width));
            if (Math.abs(lineTops[i] - y) > GEOMETRY_EPSILON
                    || Math.abs(lineHeights[i] - lineHeight) > GEOMETRY_EPSILON) {
                changed = true;
            }
            lineTops[i] = y;
            lineHeights[i] = lineHeight;
            y += lineHeight + spacing;
        }
        if (!lineNodes.isEmpty()) {
            y -= spacing;
        }
        double totalHeight = y + height * (1.0 - position);
        if (Math.abs(contentTotalHeight - totalHeight) > GEOMETRY_EPSILON) {
            changed = true;
        }
        contentTotalHeight = totalHeight;
        metricsDirty = false;
        return changed;
    }

    private double targetTranslateY(int index, double viewportHeight) {
        if (index < 0 || index >= lineNodes.size()) {
            return 0.0;
        }
        double position = RXMath.clampFinite(getSkinnable().getCurrentLinePosition(),
                0.0, 1.0, 0.0);
        double anchorY = viewportHeight * position;
        int currentIndex = getSkinnable().getCurrentLineIndex();
        double shift = shiftTargetFor(index, currentIndex, gapExpansion(currentIndex));
        return anchorY - (lineTops[index] + lineHeights[index] / 2.0 + shift);
    }

    private void updateTranslateAfterLayout() {
        scrollAnim.stop();
        snapEmphasis(getSkinnable().getCurrentLineIndex());
        if (isDocumentEmpty()) {
            autoTranslateY.set(0.0);
            if (!manualBrowsing) {
                manualOffsetY.set(0.0);
            }
            return;
        }

        double displayedTranslate = displayTranslateY();
        double target = targetTranslateY(getSkinnable().getCurrentLineIndex(), viewport.getHeight());
        if (manualBrowsing) {
            shiftDragStart(autoTranslateY.get() - target);
        }
        autoTranslateY.set(target);
        if (manualBrowsing) {
            double preservedManualOffset = displayedTranslate - target;
            if (dragging) {
                manualOffsetY.set(applyBoundaryResistance(preservedManualOffset));
            } else {
                manualOffsetY.set(clampManualOffset(preservedManualOffset));
            }
        } else {
            manualOffsetY.set(0.0);
        }
    }

    // The manual offset absorbs a change of the automatic translate so the
    // lyrics stay put; a drag in progress measures from the same shifted start,
    // or its next event would jump by that change.
    private void shiftDragStart(double autoTranslateChange) {
        dragStartManualOffsetY += autoTranslateChange;
    }

    private void applyDisplayTranslate() {
        content.setTranslateY(displayTranslateY());
        Node placeholder = getSkinnable().getPlaceholder();
        if (placeholder != null) {
            placeholder.setTranslateY(manualOffsetY.get());
        }
    }

    private double displayTranslateY() {
        return autoTranslateY.get() + manualOffsetY.get();
    }

    private double applyBoundaryResistance(double rawOffset) {
        if (!Double.isFinite(rawOffset)) {
            return 0.0;
        }
        if (isDocumentEmpty()) {
            return rawOffset * BOUNDARY_RESISTANCE;
        }
        double min = minManualOffset();
        double max = maxManualOffset();
        if (rawOffset < min) {
            return min + (rawOffset - min) * BOUNDARY_RESISTANCE;
        }
        if (rawOffset > max) {
            return max + (rawOffset - max) * BOUNDARY_RESISTANCE;
        }
        return rawOffset;
    }

    private double clampManualOffset(double offset) {
        if (!Double.isFinite(offset) || isDocumentEmpty()) {
            return 0.0;
        }
        return RXMath.clamp(offset, minManualOffset(), maxManualOffset());
    }

    private double minManualOffset() {
        if (lineNodes.isEmpty()) {
            return 0.0;
        }
        return targetTranslateY(lineNodes.size() - 1, viewport.getHeight()) - autoTranslateY.get();
    }

    private double maxManualOffset() {
        if (lineNodes.isEmpty()) {
            return 0.0;
        }
        return targetTranslateY(0, viewport.getHeight()) - autoTranslateY.get();
    }

    // ==================== Animation ====================

    private void applyScroll(boolean snap, double target) {
        stopManualAnimations();
        // A press that has not moved yet is left as it is: it still browses once it drags.
        manualBrowsing = false;
        manualOffsetY.set(0.0);
        scrollAnim.stop();
        if (snap) {
            autoTranslateY.set(target);
            return;
        }

        scrollAnim.getKeyFrames().setAll(new KeyFrame(
                getSkinnable().getAnimationDuration(),
                new KeyValue(autoTranslateY, target, INTERPOLATOR)));
        scrollAnim.playFromStart();
    }

    private boolean shouldSnap(int oldIndex, int newIndex) {
        if (oldIndex == NO_LINE_INDEX || newIndex == NO_LINE_INDEX) {
            return true;
        }
        if (Math.abs(newIndex - oldIndex) > SEEK_JUMP_THRESHOLD) {
            return true;
        }
        long newTimeMillis = lineTimeMillis(newIndex);
        return newTimeMillis < lastLineTimeMillis;
    }

    private boolean isPositiveFiniteAnimationDuration() {
        if (!getSkinnable().isAnimated()) {
            return false;
        }
        Duration duration = getSkinnable().getAnimationDuration();
        return duration != null
                && !duration.isUnknown()
                && !duration.isIndefinite()
                && duration.greaterThan(Duration.ZERO)
                && Double.isFinite(duration.toMillis());
    }

    private void startReboundThenRecover() {
        scrollAnim.stop();
        recoverAnim.stop();
        recoverPause.stop();

        double target = clampManualOffset(manualOffsetY.get());
        if (Math.abs(manualOffsetY.get() - target) < 0.5) {
            manualOffsetY.set(target);
            onReboundFinished();
            return;
        }
        if (!getSkinnable().isAnimated()) {
            manualOffsetY.set(target);
            onReboundFinished();
            return;
        }

        reboundAnim.stop();
        reboundAnim.getKeyFrames().setAll(new KeyFrame(
                REBOUND_DURATION,
                new KeyValue(manualOffsetY, target, Interpolator.EASE_OUT)));
        reboundAnim.playFromStart();
    }

    private void onReboundFinished() {
        if (isDocumentEmpty()) {
            manualOffsetY.set(0.0);
            manualBrowsing = false;
            return;
        }
        scheduleRecover();
    }

    private void scheduleRecover() {
        scrollAnim.stop();
        reboundAnim.stop();
        recoverAnim.stop();
        recoverPause.stop();

        Duration delay = browseRecoverDelayOrDefault();
        if (delay.lessThanOrEqualTo(Duration.ZERO)) {
            startRecoverAnimation();
            return;
        }
        recoverPause.setDuration(delay);
        recoverPause.playFromStart();
    }

    private void startRecoverAnimation() {
        scrollAnim.stop();
        reboundAnim.stop();
        recoverAnim.stop();
        recoverPause.stop();

        if (isDocumentEmpty()) {
            manualOffsetY.set(0.0);
            manualBrowsing = false;
            return;
        }

        double displayedTranslate = displayTranslateY();
        double target = targetTranslateY(getSkinnable().getCurrentLineIndex(), viewport.getHeight());
        autoTranslateY.set(target);
        manualOffsetY.set(displayedTranslate - target);
        if (Math.abs(manualOffsetY.get()) < 0.5 || !isPositiveFiniteAnimationDuration()) {
            manualOffsetY.set(0.0);
            manualBrowsing = false;
            return;
        }

        recoverAnim.getKeyFrames().setAll(new KeyFrame(
                getSkinnable().getAnimationDuration(),
                new KeyValue(manualOffsetY, 0.0, INTERPOLATOR)));
        recoverAnim.playFromStart();
    }

    private void onRecoverFinished() {
        manualOffsetY.set(0.0);
        manualBrowsing = false;
    }

    private Duration browseRecoverDelayOrDefault() {
        Duration delay = getSkinnable().getBrowseRecoverDelay();
        if (delay == null
                || delay.isUnknown()
                || delay.isIndefinite()
                || !Double.isFinite(delay.toMillis())) {
            return RXLrcView.DEFAULT_BROWSE_RECOVER_DELAY;
        }
        return delay;
    }

    private void stopDraggingAndRecover() {
        dragging = false;
        if (manualBrowsing) {
            startRecoverAnimation();
        }
    }

    private void resetManualBrowseState() {
        stopAllAnimations();
        dragging = false;
        manualBrowsing = false;
        suppressNextClick = false;
        autoTranslateY.set(0.0);
        manualOffsetY.set(0.0);
    }

    private void stopAllAnimations() {
        scrollAnim.stop();
        emphasisAnim.stop();
        stopManualAnimations();
    }

    private void stopManualAnimations() {
        reboundAnim.stop();
        recoverAnim.stop();
        recoverPause.stop();
    }

    private long lineTimeMillis(int index) {
        if (index < 0 || index >= lineNodes.size()) {
            return Long.MIN_VALUE;
        }
        return Math.round(lineNodes.get(index).getLine().time().toMillis());
    }

    private void updateLastLineTime(int index) {
        if (index >= 0 && index < lineNodes.size()) {
            lastLineTimeMillis = lineTimeMillis(index);
        }
    }

    // ==================== Events ====================

    private void onBrowseMousePressed(MouseEvent event) {
        if (!getSkinnable().isDragBrowseEnabled()) {
            return;
        }
        stopManualAnimations();
        dragging = true;
        dragStartY = event.getY();
        dragStartManualOffsetY = manualOffsetY.get();
        suppressNextClick = false;
    }

    private void onBrowseMouseDragged(MouseEvent event) {
        if (!dragging || !getSkinnable().isDragBrowseEnabled()) {
            return;
        }
        scrollAnim.stop();
        double deltaY = event.getY() - dragStartY;
        if (Math.abs(deltaY) > CLICK_SUPPRESSION_DISTANCE) {
            suppressNextClick = true;
        }
        manualBrowsing = true;
        manualOffsetY.set(applyBoundaryResistance(dragStartManualOffsetY + deltaY));
        event.consume();
    }

    private void onBrowseMouseReleased(MouseEvent event) {
        if (!dragging) {
            return;
        }
        dragging = false;
        if (!manualBrowsing) {
            return;
        }
        startReboundThenRecover();
        if (suppressNextClick) {
            event.consume();
        }
    }

    private void onBrowseMouseClicked(MouseEvent event) {
        if (suppressNextClick) {
            suppressNextClick = false;
            event.consume();
        }
    }

    private void onBrowseScroll(ScrollEvent event) {
        if (!getSkinnable().isWheelBrowseEnabled() || isDocumentEmpty()) {
            return;
        }
        // Like ScrollPane, use only input that can still move the lyrics: at the first or
        // last line the event is left for an enclosing scroll container. The wheel stops
        // at the boundary; the rubber band stays a drag-only effect. A relayout re-derives
        // the offset with rounding, so a hair inside a boundary still counts as on it.
        double deltaY = event.getDeltaY();
        double offset = manualOffsetY.get();
        double max = maxManualOffset();
        double min = minManualOffset();
        if (!(deltaY > 0.0 && offset < max - GEOMETRY_EPSILON)
                && !(deltaY < 0.0 && offset > min + GEOMETRY_EPSILON)) {
            return;
        }
        // As with a drag, browsing takes over the scroll only; a line emphasis still
        // running from the last line change is left to finish.
        scrollAnim.stop();
        stopManualAnimations();
        dragging = false;
        manualBrowsing = true;
        manualOffsetY.set(deltaY > 0.0 ? Math.min(offset + deltaY, max) : Math.max(offset + deltaY, min));
        startReboundThenRecover();
        event.consume();
    }

    private void onLineClicked(MouseEvent event) {
        if (suppressNextClick) {
            suppressNextClick = false;
            event.consume();
            return;
        }
        LineNode lineNode = findLineNode(event.getTarget());
        if (lineNode == null) {
            return;
        }
        LrcLine line = lineNode.getLine();
        getSkinnable().fireEvent(new RXLrcLineEvent(
                getSkinnable(),
                RXLrcLineEvent.LINE_CLICKED,
                line,
                line.index(),
                line.time()));
    }

    private LineNode findLineNode(Object target) {
        if (!(target instanceof Node node)) {
            return null;
        }
        while (node != null && node != content) {
            if (node instanceof LineNode lineNode) {
                return lineNode;
            }
            Parent parent = node.getParent();
            node = parent;
        }
        return null;
    }

    // ==================== Dispose ====================

    /**
     * {@inheritDoc}
     */
    @Override
    protected void disposeSkin() {
        stopAllAnimations();
        lineNodes.clear();
        content.getChildren().clear();
        viewport.getChildren().clear();
    }

    // ==================== Manual Pane ====================

    private static final class ManualPane extends Pane {

        @Override
        protected void layoutChildren() {
        }
    }

    // ==================== Line Node ====================

    private static final class LineNode extends Region {

        private final LrcLine line;
        private final Label text = new Label();

        private LineNode(LrcLine line) {
            this.line = line;
            getStyleClass().add("line");
            text.setText(line.text());
            text.setWrapText(true);
            getChildren().add(text);
        }

        private LrcLine getLine() {
            return line;
        }

        @Override
        protected void layoutChildren() {
            text.resizeRelocate(0.0, 0.0, getWidth(), getHeight());
        }

        @Override
        protected double computeMinWidth(double height) {
            return 0.0;
        }

        @Override
        protected double computeMinHeight(double width) {
            return 0.0;
        }

        @Override
        protected double computePrefWidth(double height) {
            return text.prefWidth(height);
        }

        @Override
        protected double computePrefHeight(double width) {
            return text.prefHeight(width);
        }
    }
}
