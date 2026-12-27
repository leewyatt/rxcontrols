package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXIndexedSelectionModel;
import io.github.leewyatt.rxcontrols.RXMasonryCell;
import io.github.leewyatt.rxcontrols.RXMasonryView;
import io.github.leewyatt.rxcontrols.RXScrollAlignment;
import io.github.leewyatt.rxcontrols.event.RXMasonryViewActionEvent;
import io.github.leewyatt.rxcontrols.internal.MasonryColumns;
import io.github.leewyatt.rxcontrols.internal.MasonryColumns.Resolution;
import io.github.leewyatt.rxcontrols.internal.MasonryLayoutEngine;
import io.github.leewyatt.rxcontrols.internal.IndexedSelectionMutationGuard;
import io.github.leewyatt.rxcontrols.internal.MasonryViewAccess;
import io.github.leewyatt.rxcontrols.internal.RenderScaleWatch;
import io.github.leewyatt.rxcontrols.layout.RXBreakpoint;
import io.github.leewyatt.rxcontrols.layout.RXBreakpointProfile;
import io.github.leewyatt.rxcontrols.utils.RXMath;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.InvalidationListener;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.WeakChangeListener;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.WeakListChangeListener;
import javafx.css.PseudoClass;
import javafx.event.EventTarget;
import javafx.geometry.HPos;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.SelectionMode;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;
import javafx.stage.Window;
import javafx.util.Callback;
import javafx.util.Duration;

import java.util.List;
import java.util.Map;

/**
 * Skin for {@link RXMasonryView}. It hosts a virtualizing viewport and a placeholder
 * layer, places the items into columns each pass (resolving the column count and track
 * width, then each item's exact or estimated height), publishes the read-only metrics, and owns the keyboard / mouse / marquee
 * interaction and the internal focus model.
 *
 * <p>It distinguishes two widths so the responsive decision stays stable: the active
 * breakpoint and the breakpoint column cascade always read the pre-scrollbar content
 * width, while the {@code columnWidth} auto floor and the track width read the width
 * actually available this pass. When the content overflows, a second pass re-resolves
 * against the width minus the scroll bar, exactly as the tile view does.</p>
 *
 * <p>Vertical arrow navigation is geometric (masonry has no row grid): up / down move
 * to the item whose horizontal range is nearest the held navigation x, then the
 * smallest vertical gap. Left / right step by source index.</p>
 *
 * @param <T> the item type
 */
public class RXMasonryViewSkin<T> extends RXSkinBase<RXMasonryView<T>> {

    private static final PseudoClass EMPTY_PSEUDO_CLASS = PseudoClass.getPseudoClass("empty");

    private static final int DEFAULT_VISIBLE_ROWS = 3;
    private static final double MIN_VIEWPORT_CONTENT_WIDTH = 2.0;

    private static final double MARQUEE_START_THRESHOLD = 4.0;
    private static final double MARQUEE_AUTO_SCROLL_EDGE = 32.0;
    private static final double MARQUEE_AUTO_SCROLL_MAX_STEP = 24.0;
    private static final Duration MARQUEE_AUTO_SCROLL_INTERVAL = Duration.millis(16.0);

    // Key for the shift-range selection anchor, stashed in the control's property map
    // (mirrors ListView's CellBehaviorBase anchor) so it needs no new API.
    private static final String ANCHOR_KEY = "rx-masonry-view-selection-anchor";

    // Safety net: cap consecutive re-pack iterations that make NO progress (no newly
    // measured item — only known heights re-flipping) so a pathological non-deterministic-
    // height cell can never spin layout forever. An iteration that measures new items
    // resets it, so a genuine multi-step convergence (a deep scrollTo cascade) is not cut
    // short.
    private static final int MAX_STALLED_REPACK_PASSES = 8;
    // Bounds how often one layout pass lays the content out again for listeners of the
    // published properties that keep changing the items.
    private static final int MAX_CONTENT_LAYOUTS = 8;

    private final MasonryViewport<T> viewport;
    private final StackPane placeholderRegion;
    private final Rectangle selectionRectangle;
    private final Timeline marqueeAutoScroll;

    // Persistent estimated-path height state (unused on the precise provider path).
    private final IndexedHeightCache heightCache = new IndexedHeightCache();
    private boolean heightsDirty;
    // The column count the cached measured heights were taken at; a change re-widths every
    // card and invalidates them (the height cache itself is column-agnostic).
    private int lastMeasuredColumns = -1;

    // Placement cache: a pure scroll changes only scrollY, not the placement geometry, so
    // the (otherwise per-frame O(N)) placement is reused. Any geometry input change routes
    // through requestRelayout() and flips placementDirty; a resize is caught by the content
    // size compare; an estimated-path measurement updates the cache from convergeEstimated-
    // Heights. The viewport still re-fills every pass (O(visible)). The scroll-bar breadth
    // (the overflow track width input) is compared too — it changes with no property event
    // when a runtime stylesheet swap re-widths the scroll bar without rebuilding the skin.
    private PlacementResult cachedPlacement;
    private double cachedContentWidth = -1.0;
    private double cachedContentHeight = -1.0;
    private double cachedScrollBarBreadth = -1.0;
    // The placement holds pixel-snapped column edges, so a new device grid (a move to a
    // screen with another render scale, or toggling snapToPixel) must rebuild it.
    private double cachedSnapScale = -1.0;
    private boolean placementDirty = true;

    // A screen reader asked for the focus item while the focused item had no cell (a
    // keyboard move scrolls it into view only on the next layout pass); that pass tells
    // it again.
    private boolean focusItemUnrealized;

    private final InvalidationListener itemsSwapListener = obs -> onItemsListSwapped();
    // The items list may outlive the view (an application-held list); a strong listener
    // would keep this skin, the control and its scene reachable from it.
    private final ListChangeListener<T> itemsContentListener = this::onItemsContentChanged;
    private final WeakListChangeListener<T> weakItemsContentListener =
            new WeakListChangeListener<>(itemsContentListener);
    private ObservableList<T> observedItems;

    private final IndexedFocusModel<T> focusModel;
    private MultipleSelectionModel<T> observedSelectionModel;
    private final ListChangeListener<Integer> selectionListener = change -> onSelectionChanged();
    private final ChangeListener<Number> selectedIndexListener =
            (obs, oldIndex, newIndex) -> onSelectedIndexChanged(newIndex.intValue());
    // True while a gesture changes the selection without moving the focus (see keepingFocus).
    private boolean keepFocus;
    private final ChangeListener<SelectionMode> selectionModeListener = (obs, oldM, newM) -> onSelectionModeChanged();
    // Weak, because the model can belong to the application and outlive the control.
    private final WeakListChangeListener<Integer> weakSelectionListener =
            new WeakListChangeListener<>(selectionListener);
    private final WeakChangeListener<Number> weakSelectedIndexListener =
            new WeakChangeListener<>(selectedIndexListener);
    private final WeakChangeListener<SelectionMode> weakSelectionModeListener =
            new WeakChangeListener<>(selectionModeListener);

    // The content-space x to hold while moving up / down so the focus does not drift
    // sideways through items of varying width; NaN means "use the focused item's own
    // center on the next vertical move".
    private double preferredNavX = Double.NaN;

    private boolean marqueeArmed;
    private boolean marqueeActive;
    private double marqueePressX;
    private double marqueePressY;
    private double marqueeAnchorX;
    private double marqueeAnchorContentY;
    private double marqueeLastX;
    private double marqueeLastY;

    private record PlacementResult(MasonryPlacement placement, RXBreakpoint activeBreakpoint) {
    }

    /**
     * Creates a skin for the given masonry view.
     *
     * @param control the masonry view
     */
    public RXMasonryViewSkin(RXMasonryView<T> control) {
        super(control);

        viewport = new MasonryViewport<>(control);
        // This skin places the cells and the viewport lays them out; both must snap, or
        // not snap, alike, so the viewport follows the control's setting.
        disposer.registerBinding(viewport.snapToPixelProperty(), control.snapToPixelProperty());
        getChildren().add(viewport);

        placeholderRegion = new StackPane();
        placeholderRegion.getStyleClass().add("placeholder");
        placeholderRegion.setManaged(false);
        getChildren().add(placeholderRegion);

        selectionRectangle = new Rectangle();
        selectionRectangle.getStyleClass().add("selection-rectangle");
        selectionRectangle.setManaged(false);
        selectionRectangle.setMouseTransparent(true);
        selectionRectangle.setVisible(false);
        viewport.addOverlay(selectionRectangle);

        marqueeAutoScroll = new Timeline(new KeyFrame(MARQUEE_AUTO_SCROLL_INTERVAL,
                event -> onMarqueeAutoScroll()));
        marqueeAutoScroll.setCycleCount(Animation.INDEFINITE);

        // The control is the single Tab stop, so keys arrive on it; cells are not
        // focusable. The focus model reads the lead through the live selection model.
        focusModel = new IndexedFocusModel<>(control.itemsProperty(), control::getSelectionModel);
        viewport.setFocusModel(focusModel);
        viewport.setHeightSink(this::recordMeasuredHeight);
        // Mirror the keyboard cursor into the control's read-only focusedIndex;
        // it is skin-driven, so it resets when the skin is replaced.
        // No initial push: the control defaults to -1, a replaced skin's dispose
        // task resets it, and a fresh focus model always starts at -1 — pushing
        // here would clobber live state on the same-class setSkin short-circuit
        // (which constructs but never installs the new skin).
        disposer.registerListener(focusModel.focusedIndexProperty(),
                () -> MasonryViewAccess.setFocusedIndex(control, focusModel.getFocusedIndex()));
        disposer.registerDisposeTask(() -> MasonryViewAccess.setFocusedIndex(control, -1));

        registerListeners(control);
        attachItems(control.getItems());
        updatePlaceholder();
        attachSelectionModel(control.getSelectionModel());
        focusModel.moveItemsObserversToEnd();
        focusModel.syncSelectionLeadState();
        disposer.registerDisposeTask(this::detachItems);
        disposer.registerDisposeTask(this::detachSelectionModel);
    }

    private void registerListeners(RXMasonryView<T> control) {
        control.itemsProperty().addListener(itemsSwapListener);
        disposer.registerDisposeTask(() -> control.itemsProperty().removeListener(itemsSwapListener));
        disposer.registerListener(control.placeholderProperty(), this::onPlaceholderChanged);
        disposer.registerListener(control.cellFactoryProperty(), this::onCellFactoryChanged);

        // Every property that changes the placement geometry asks for a relayout; the
        // control's plain (no-invalidated) styleable properties rely on this.
        disposer.registerListener(control.columnWidthProperty(), this::requestRelayout);
        disposer.registerListener(control.hgapProperty(), this::requestRelayout);
        disposer.registerListener(control.vgapProperty(), this::requestRelayout);
        disposer.registerListener(control.columnCountProperty(), this::requestRelayout);
        disposer.registerListener(control.maxColumnsProperty(), this::requestRelayout);
        disposer.registerListener(control.fillWidthProperty(), this::requestRelayout);
        disposer.registerListener(control.alignmentProperty(), this::requestRelayout);
        disposer.registerListener(control.breakpointProfileProperty(), this::requestRelayout);
        disposer.registerListener(control.estimatedCellHeightProperty(), this::requestRelayout);
        // Region only re-lays out the parent on a snapToPixel change, and the control keeps
        // its size, so without this the column edges would stay on the old grid.
        disposer.registerListener(control.snapToPixelProperty(), this::requestRelayout);
        // Nor does it lay anything out when the render scale changes, which moves the grid
        // and the snapped sizes the preferred width adds up, the scroll bar's breadth too.
        RenderScaleWatch scaleWatch = new RenderScaleWatch(control, this::onRenderScaleChanged);
        disposer.registerDisposeTask(scaleWatch::dispose);
        // Switching the height source (provider <-> estimated, or a different provider)
        // makes the persistent cache stale; drop it.
        disposer.registerListener(control.cellHeightProviderProperty(), this::onHeightSourceChanged);
        disposer.registerListener(control.columnSpanFactoryProperty(), this::onSpanFactoryChanged);
        // Breakpoint overrides live in an observable map, not a property, but change the
        // resolved column count just the same.
        disposer.registerListener(control.getBreakpointColumnOverrides(), this::requestRelayout);
        // Reorder animation: snap any in-flight glide when it is turned off mid-flight.
        disposer.registerListener(control.animatedProperty(), viewport::onAnimationSettingsChanged);
        disposer.registerListener(control.animationDurationProperty(), viewport::onAnimationSettingsChanged);
        disposer.registerListener(control.smoothScrollingProperty(), viewport::stopSmoothScrolling);
        disposer.registerListener(control.smoothScrollModeProperty(), viewport::resetSmoothScrolling);
        // prefColumns only feeds computePrefWidth (a parent size hint), not the
        // placement, so it relays out the control rather than re-filling the viewport.
        disposer.registerListener(control.prefColumnsProperty(), () -> getSkinnable().requestLayout());

        // Selection / focus / interaction: re-apply the per-cell state on change; re-wire
        // on a selection-model swap; install keyboard and mouse handlers on the control.
        // Control-level mouse handling lets padding act as marquee-start whitespace.
        disposer.registerListener(focusModel.focusedIndexProperty(), this::refreshSelectionAndFocus);
        disposer.registerListener(focusModel.focusedIndexProperty(),
                () -> control.notifyAccessibleAttributeChanged(AccessibleAttribute.FOCUS_ITEM));
        disposer.registerListener(control.selectionModelProperty(), this::onSelectionModelSwapped);
        disposer.registerEventHandler(control, KeyEvent.KEY_PRESSED, this::onKeyPressed);
        disposer.registerEventHandler(control, MouseEvent.MOUSE_PRESSED, this::onMousePressed);
        disposer.registerEventHandler(control, MouseEvent.MOUSE_DRAGGED, this::onMouseDragged);
        disposer.registerEventHandler(control, MouseEvent.MOUSE_RELEASED, this::onMouseReleased);
        disposer.registerEventHandler(control, MouseEvent.MOUSE_CLICKED, this::onMouseClicked);
    }

    // Dirties the viewport (forcing a re-fill) and, by propagation, the control (so the
    // skin re-runs buildPlacement and republishes metrics). Every geometry input change
    // funnels through here, so it is also where the placement cache is invalidated.
    private void requestRelayout() {
        placementDirty = true;
        viewport.requestLayout();
    }

    private void onRenderScaleChanged() {
        viewport.remeasureScrollBar();
        requestRelayout();
    }

    // Drops the height cache and the column-reflow tracking together; a column change after
    // this re-wipes (a no-op on the now-empty cache) and re-seeds the tracking.
    private void clearHeightCache() {
        heightCache.clear();
        lastMeasuredColumns = -1;
    }

    // ==================== Items / Placeholder / :empty ====================

    private void onItemsListSwapped() {
        finishMarquee();
        // An in-flight glide targets slots of the old list; snap it before the
        // rebuild, like convergeEstimatedHeights does before re-filling.
        viewport.snapReorderGlides();
        attachItems(getSkinnable().getItems());
        // Both anchors referred to the previous list; drop them so a later fill /
        // Shift-action starts fresh instead of off a stale origin.
        viewport.resetAnchor();
        resetAnchor();
        resetPreferredNav();
        // Every index meaning is gone with the old list.
        clearHeightCache();
        updatePlaceholder();
        requestRelayout();
    }

    private void onItemsContentChanged(ListChangeListener.Change<? extends T> change) {
        finishMarquee();
        // An in-flight glide targets slots of the old contents; snap it so gliding
        // cells cannot linger on removed items or drag stale translate onto new ones.
        viewport.snapReorderGlides();
        viewport.resetAnchor();
        resetAnchor();
        resetPreferredNav();
        applyHeightCacheChange(change);
        updatePlaceholder();
        requestRelayout();
    }

    private void onHeightSourceChanged() {
        clearHeightCache();
        requestRelayout();
    }

    private void onCellFactoryChanged() {
        // New cells produce new heights, so every cached measured height is stale; this
        // also changes the estimated-path placement, so invalidate the placement cache.
        // (recreateCells dirties the viewport but does not route through requestRelayout.)
        clearHeightCache();
        placementDirty = true;
        viewport.recreateCells();
    }

    private void onSpanFactoryChanged() {
        // A span change alters each item's effective cell width, so its measured height
        // (taken at the old width) no longer applies.
        clearHeightCache();
        requestRelayout();
    }

    // Keep the estimated-path cache index-aligned with the list (mirrors the index shift
    // in the selection / focus models); a no-op on the precise path.
    private void applyHeightCacheChange(ListChangeListener.Change<? extends T> change) {
        if (!estimatedPath()) {
            return;
        }
        double estimated = estimatedCellHeightOrDefault(getSkinnable());
        while (change.next()) {
            if (change.wasPermutated()) {
                // Reordered (a sort): each height still describes its item, so it moves along.
                heightCache.permute(change.getFrom(), change.getTo(), change::getPermutation);
            } else if (change.wasUpdated()) {
                // Changed in place: the stored heights no longer describe the range, so drop
                // them and re-measure.
                heightCache.invalidateRange(change.getFrom(), change.getTo(), estimated);
            } else {
                heightCache.shift(change.getFrom(), change.getRemovedSize(), change.getAddedSize(), estimated);
            }
        }
    }

    private boolean estimatedPath() {
        return getSkinnable().getCellHeightProvider() == null;
    }

    private void attachItems(ObservableList<T> items) {
        if (observedItems != null) {
            observedItems.removeListener(weakItemsContentListener);
        }
        observedItems = items;
        if (items != null) {
            items.addListener(weakItemsContentListener);
        }
    }

    private void detachItems() {
        if (observedItems != null) {
            observedItems.removeListener(weakItemsContentListener);
            observedItems = null;
        }
    }

    private void onPlaceholderChanged() {
        // A binding may change the placeholder before selection has processed the new items.
        if (itemCount() == 0) {
            updatePlaceholder();
        }
    }

    private void updatePlaceholder() {
        RXMasonryView<T> control = getSkinnable();
        boolean empty = itemCount() == 0;
        control.pseudoClassStateChanged(EMPTY_PSEUDO_CLASS, empty);

        Node placeholder = control.getPlaceholder();
        boolean showPlaceholder = empty && placeholder != null;
        Node oldPlaceholder = !empty && !placeholderRegion.getChildren().isEmpty()
                ? placeholderRegion.getChildren().get(0) : null;
        if (showPlaceholder) {
            placeholderRegion.getChildren().setAll(placeholder);
        } else {
            placeholderRegion.getChildren().clear();
        }
        placeholderRegion.setVisible(showPlaceholder);
        viewport.setVisible(!showPlaceholder);

        // A detached retry button can still own focus until the next scene pulse.
        if (oldPlaceholder != null && oldPlaceholder.getScene() == null && control.isFocusTraversable()
                && control.getScene() != null) {
            for (Node node = control.getScene().getFocusOwner(); node != null; node = node.getParent()) {
                if (node == oldPlaceholder) {
                    control.requestFocus();
                    break;
                }
            }
        }
    }

    private int itemCount() {
        ObservableList<T> items = getSkinnable().getItems();
        return items == null ? 0 : items.size();
    }

    // ==================== Selection model wiring ====================

    private void refreshSelectionAndFocus() {
        viewport.refreshSelectionAndFocus();
    }

    private void onSelectionChanged() {
        syncFocusSelectionLead();
        refreshSelectionAndFocus();
    }

    private void syncFocusSelectionLead() {
        if (!IndexedSelectionMutationGuard.isActive(observedSelectionModel)) {
            focusModel.syncSelectionLeadState();
        }
    }

    // As in JavaFX's ListView, selecting an item from code moves the keyboard focus to it,
    // so the next arrow key continues from there. The skin's own gestures place the focus
    // themselves, and an items change leaves it to the focus model's own repair.
    private void onSelectedIndexChanged(int lead) {
        if (lead >= 0 && !keepFocus && !IndexedSelectionMutationGuard.isActive(observedSelectionModel)) {
            focusModel.focus(lead);
        }
        syncFocusSelectionLead();
    }

    // Runs a selection change from a gesture that leaves the focus where it is: toggling
    // an item off or selecting everything moves the selection lead, not the focus.
    private void keepingFocus(Runnable selectionChange) {
        keepFocus = true;
        try {
            selectionChange.run();
        } finally {
            keepFocus = false;
        }
    }

    private void onSelectionModelSwapped() {
        finishMarquee();
        resetAnchor();
        resetPreferredNav();
        RXMasonryView<T> control = getSkinnable();
        attachSelectionModel(control.getSelectionModel());
        // Let the new model process additions before the placeholder gives up focus, even after a list swap.
        control.itemsProperty().removeListener(itemsSwapListener);
        control.itemsProperty().addListener(itemsSwapListener);
        attachItems(control.getItems());
        focusModel.moveItemsObserversToEnd();
        focusModel.syncSelectionLeadState();
        refreshSelectionAndFocus();
        control.requestLayout();
    }

    private void attachSelectionModel(MultipleSelectionModel<T> model) {
        detachSelectionModel();
        observedSelectionModel = model;
        if (model != null) {
            model.getSelectedIndices().addListener(weakSelectionListener);
            model.selectedIndexProperty().addListener(weakSelectedIndexListener);
            model.selectionModeProperty().addListener(weakSelectionModeListener);
        }
    }

    private void onSelectionModeChanged() {
        finishMarquee();
        resetAnchor();
    }

    private void detachSelectionModel() {
        if (observedSelectionModel != null) {
            observedSelectionModel.getSelectedIndices().removeListener(weakSelectionListener);
            observedSelectionModel.selectedIndexProperty().removeListener(weakSelectedIndexListener);
            observedSelectionModel.selectionModeProperty().removeListener(weakSelectionModeListener);
            observedSelectionModel = null;
        }
    }

    // ==================== Anchor / preferred nav x ====================

    private void setAnchor(int index) {
        getSkinnable().getProperties().put(ANCHOR_KEY, index);
    }

    private int getAnchor() {
        Object anchor = getSkinnable().getProperties().get(ANCHOR_KEY);
        return anchor instanceof Integer value ? value : focusModel.getFocusedIndex();
    }

    private void resetAnchor() {
        getSkinnable().getProperties().remove(ANCHOR_KEY);
    }

    private void resetPreferredNav() {
        preferredNavX = Double.NaN;
    }

    // ==================== Keyboard ====================

    private void onKeyPressed(KeyEvent event) {
        if (event.getCode() == KeyCode.ESCAPE && (marqueeArmed || marqueeActive)) {
            finishMarquee();
            event.consume();
            return;
        }
        RXMasonryView<T> control = getSkinnable();
        // A null selection model disables selection, not the keyboard: navigation
        // and Enter activation still run (selection updates are skipped at their
        // use sites), mirroring the mouse side where double-click stays live.
        MultipleSelectionModel<T> sm = control.getSelectionModel();
        int itemCount = itemCount();
        if (itemCount == 0) {
            return;
        }
        int focus = focusModel.getFocusedIndex();
        boolean shift = event.isShiftDown();
        boolean shortcut = event.isShortcutDown();
        // The arrows follow what the user sees: right-to-left mirrors the items.
        int rightStep = isRightToLeft() ? -1 : 1;
        switch (event.getCode()) {
            case LEFT, KP_LEFT -> consume(event, () -> horizontalArrow(focus, -rightStep, shift, shortcut));
            case RIGHT, KP_RIGHT -> consume(event, () -> horizontalArrow(focus, rightStep, shift, shortcut));
            case UP, KP_UP -> consume(event, () -> verticalArrow(focus, -1, shift, shortcut));
            case DOWN, KP_DOWN -> consume(event, () -> verticalArrow(focus, 1, shift, shortcut));
            case HOME -> consume(event, () -> moveToAndResetNav(0, shift, shortcut));
            case END -> consume(event, () -> moveToAndResetNav(itemCount - 1, shift, shortcut));
            case PAGE_UP -> consume(event, () -> page(-1, shift, shortcut));
            case PAGE_DOWN -> consume(event, () -> page(1, shift, shortcut));
            case SPACE -> {
                if (focus >= 0) {
                    toggleFocused(focus);
                    event.consume();
                }
            }
            case ENTER -> {
                if (focus >= 0) {
                    activate(focus);
                    event.consume();
                }
            }
            case A -> {
                if (shortcut) {
                    if (sm != null) {
                        keepingFocus(sm::selectAll);
                        focusModel.syncSelectionLeadState();
                    }
                    event.consume();
                }
            }
            default -> {
            }
        }
    }

    private boolean isRightToLeft() {
        return getSkinnable().getEffectiveNodeOrientation() == NodeOrientation.RIGHT_TO_LEFT;
    }

    private static void consume(KeyEvent event, Runnable action) {
        action.run();
        event.consume();
    }

    private void horizontalArrow(int focus, int delta, boolean shift, boolean shortcut) {
        int itemCount = itemCount();
        int target;
        if (focus < 0) {
            target = delta > 0 ? 0 : itemCount - 1;
        } else {
            target = clampIndex(focus + delta, itemCount);
            if (target == focus) {
                return;
            }
        }
        moveToAndResetNav(target, shift, shortcut);
    }

    private void verticalArrow(int focus, int direction, boolean shift, boolean shortcut) {
        int itemCount = itemCount();
        if (focus < 0) {
            moveToAndResetNav(direction > 0 ? 0 : itemCount - 1, shift, shortcut);
            return;
        }
        if (Double.isNaN(preferredNavX)) {
            preferredNavX = viewport.itemCenterX(focus);
        }
        int target = viewport.verticalNeighbor(focus, direction, preferredNavX);
        if (target < 0) {
            return;
        }
        moveTo(target, shift, shortcut);
    }

    // Masonry has no rows: a page walks the geometric neighbor downward / upward until a
    // viewport-height of content has been crossed (or the edge is reached), keeping the
    // held navigation x so the focus stays in the same column band.
    private void page(int direction, boolean shift, boolean shortcut) {
        int itemCount = itemCount();
        int focus = focusModel.getFocusedIndex();
        if (focus < 0) {
            moveToAndResetNav(direction > 0 ? 0 : itemCount - 1, shift, shortcut);
            return;
        }
        if (Double.isNaN(preferredNavX)) {
            preferredNavX = viewport.itemCenterX(focus);
        }
        double viewportHeight = viewport.getHeight();
        double startTop = viewport.itemTop(focus);
        int target = focus;
        while (true) {
            int next = viewport.verticalNeighbor(target, direction, preferredNavX);
            if (next < 0) {
                break;
            }
            target = next;
            double targetTop = viewport.itemTop(target);
            // A single step always counts; stop once a viewport-height is crossed. On an
            // unsized viewport or unavailable tops take a single step only, so a stray
            // page on a not-yet-laid-out control does not leap to the edge.
            if (viewportHeight <= 0.0 || Double.isNaN(startTop) || Double.isNaN(targetTop)) {
                break;
            }
            if (Math.abs(targetTop - startTop) >= viewportHeight) {
                break;
            }
        }
        if (target == focus) {
            return;
        }
        moveTo(target, shift, shortcut);
    }

    private void moveToAndResetNav(int target, boolean shift, boolean shortcut) {
        moveTo(target, shift, shortcut);
        resetPreferredNav();
    }

    private void moveTo(int target, boolean shift, boolean shortcut) {
        MultipleSelectionModel<T> sm = getSkinnable().getSelectionModel();
        // Before the cursor moves: the latest request wins, and a listener may scroll in
        // answer to the move.
        getSkinnable().scrollTo(target, RXScrollAlignment.NEAREST);
        // Without a selection model navigation still moves the keyboard focus and
        // scrolls; only the selection updates are skipped.
        if (sm == null) {
            focusModel.focus(target);
            setAnchor(target);
            return;
        }
        // Capture the range anchor from the CURRENT focus before moving it.
        // getAnchor() falls back to the focused index, so reading it after
        // focus(target) would collapse a Shift-extend to a single item whenever no
        // explicit anchor is stored (mirrors CellBehaviorBase, which records the
        // anchor before fm.focus).
        int anchor = clampIndex(getAnchor(), itemCount());
        focusModel.focus(target);
        if (shortcut) {
            // Ctrl/Cmd + navigation moves focus only; selection is unchanged.
            setAnchor(target);
        } else if (shift && sm.getSelectionMode() == SelectionMode.MULTIPLE) {
            // Persist the fallback anchor so consecutive Shift-extends keep growing
            // from the same origin (mirrors ListViewBehavior.alsoSelectNextRow).
            setAnchor(anchor);
            clearAndSelectRange(sm, anchor, target);
        } else {
            setAnchor(target);
            sm.clearAndSelect(target);
        }
        focusModel.syncSelectionLeadState();
    }

    private void toggleFocused(int focus) {
        if (focus < 0) {
            return;
        }
        MultipleSelectionModel<T> sm = getSkinnable().getSelectionModel();
        if (sm == null) {
            return;
        }
        if (sm.getSelectionMode() == SelectionMode.MULTIPLE) {
            if (sm.isSelected(focus)) {
                keepingFocus(() -> sm.clearSelection(focus));
            } else {
                sm.select(focus);
            }
        } else {
            sm.clearAndSelect(focus);
        }
        setAnchor(focus);
        focusModel.syncSelectionLeadState();
    }

    private void activate(int index) {
        RXMasonryView<T> control = getSkinnable();
        if (index < 0 || index >= itemCount()) {
            return;
        }
        T item = control.getItems().get(index);
        control.fireEvent(new RXMasonryViewActionEvent<>(control, item, index));
    }

    // ==================== Mouse ====================

    private void onMousePressed(MouseEvent event) {
        // A secondary press made while the primary button is held belongs to that gesture.
        boolean secondary = event.getButton() == MouseButton.SECONDARY && !event.isPrimaryButtonDown();
        if (event.getButton() != MouseButton.PRIMARY && !secondary) {
            return;
        }
        RXMasonryView<T> control = getSkinnable();
        if (control.isFocusTraversable()) {
            control.requestFocus();
        }
        MultipleSelectionModel<T> sm = control.getSelectionModel();
        RXMasonryCell<T> cell = viewport.cellAt(event.getTarget());
        // As in ListView, a secondary press on a selected item keeps the selection, so a
        // context menu acts on all of it; on any other item it is a plain press. Off the
        // items it starts no marquee.
        if (secondary && (cell == null || sm != null && sm.isSelected(cell.getIndex()))) {
            return;
        }
        if (cell == null) {
            if (sm == null) {
                return;
            }
            Point2D point = viewportPoint(event);
            if (canStartMarquee(event, sm, point)) {
                armMarquee(point);
                event.consume();
            }
            return;
        }
        finishMarquee();
        int index = cell.getIndex();
        // Capture the range anchor from the current focus before moving it (see moveTo).
        int anchor = clampIndex(getAnchor(), itemCount());
        focusModel.focus(index);
        resetPreferredNav();
        // Without a selection model the press still moves the focus cursor (like
        // the keyboard path); only the selection updates are skipped.
        if (sm == null) {
            setAnchor(index);
            return;
        }
        if (event.isShortcutDown()) {
            if (sm.isSelected(index)) {
                keepingFocus(() -> sm.clearSelection(index));
            } else {
                sm.select(index);
            }
            setAnchor(index);
        } else if (event.isShiftDown() && sm.getSelectionMode() == SelectionMode.MULTIPLE) {
            setAnchor(anchor);
            clearAndSelectRange(sm, anchor, index);
        } else {
            setAnchor(index);
            sm.clearAndSelect(index);
        }
        focusModel.syncSelectionLeadState();
    }

    private void onMouseClicked(MouseEvent event) {
        if (event.getButton() == MouseButton.PRIMARY && event.getClickCount() == 2) {
            RXMasonryCell<T> cell = viewport.cellAt(event.getTarget());
            if (cell != null) {
                activate(cell.getIndex());
            }
        }
    }

    private void onMouseDragged(MouseEvent event) {
        if (!marqueeArmed && !marqueeActive) {
            return;
        }
        if (!event.isPrimaryButtonDown()) {
            finishMarquee();
            return;
        }
        Point2D point = viewportPoint(event);
        marqueeLastX = point.getX();
        marqueeLastY = point.getY();
        if (!marqueeActive) {
            double dx = marqueeLastX - marqueePressX;
            double dy = marqueeLastY - marqueePressY;
            if (Math.hypot(dx, dy) < MARQUEE_START_THRESHOLD) {
                return;
            }
            marqueeActive = true;
            selectionRectangle.setVisible(true);
        }
        updateMarqueeSelection();
        updateMarqueeAutoScroll();
        event.consume();
    }

    private void onMouseReleased(MouseEvent event) {
        if (!marqueeArmed && !marqueeActive) {
            return;
        }
        if (marqueeActive) {
            Point2D point = viewportPoint(event);
            marqueeLastX = point.getX();
            marqueeLastY = point.getY();
            updateMarqueeSelection();
        }
        finishMarquee();
        event.consume();
    }

    private void clearAndSelectRange(MultipleSelectionModel<T> selectionModel, int anchor, int target) {
        int end = target >= anchor ? target + 1 : target - 1;
        if (selectionModel instanceof RXIndexedSelectionModel<?> rxSelectionModel) {
            @SuppressWarnings("unchecked")
            RXIndexedSelectionModel<T> typedModel = (RXIndexedSelectionModel<T>) rxSelectionModel;
            typedModel.clearAndSelectRange(anchor, end);
        } else {
            selectionModel.clearSelection();
            selectionModel.selectRange(anchor, end);
        }
    }

    private void clearAndSelectIndices(MultipleSelectionModel<T> selectionModel, List<Integer> indices, int lead) {
        if (selectionModel instanceof RXIndexedSelectionModel<?> rxSelectionModel) {
            @SuppressWarnings("unchecked")
            RXIndexedSelectionModel<T> typedModel = (RXIndexedSelectionModel<T>) rxSelectionModel;
            typedModel.clearAndSelectIndices(indices, lead);
            return;
        }
        selectionModel.clearSelection();
        if (indices.isEmpty()) {
            return;
        }
        int[] rest = new int[indices.size() - 1];
        for (int i = 1; i < indices.size(); i++) {
            rest[i - 1] = indices.get(i);
        }
        selectionModel.selectIndices(indices.get(0), rest);
        if (lead >= 0) {
            selectionModel.select(lead);
        }
    }

    // ==================== Marquee ====================

    private boolean canStartMarquee(MouseEvent event, MultipleSelectionModel<T> selectionModel, Point2D point) {
        return selectionModel.getSelectionMode() == SelectionMode.MULTIPLE
                && itemCount() > 0
                && !hasModifier(event)
                && isMarqueeStartTarget(event.getTarget(), point);
    }

    private boolean isMarqueeStartTarget(EventTarget target, Point2D point) {
        if (viewport.cellAt(target) != null || targetIsInside(target, ScrollBar.class)) {
            return false;
        }
        if (isInsideViewport(point)) {
            return viewport.isSelectableBlankPoint(point.getX(), point.getY());
        }
        return viewport.getWidth() > 0.0 && viewport.getHeight() > 0.0 && viewport.contentWidth() > 0.0;
    }

    private boolean isInsideViewport(Point2D point) {
        return point.getX() >= 0.0 && point.getX() <= viewport.getWidth()
                && point.getY() >= 0.0 && point.getY() <= viewport.getHeight();
    }

    private boolean targetIsInside(EventTarget target, Class<?> type) {
        Node node = target instanceof Node ? (Node) target : null;
        while (node != null && node != getSkinnable()) {
            if (type.isInstance(node)) {
                return true;
            }
            node = node.getParent();
        }
        return false;
    }

    private void armMarquee(Point2D point) {
        finishMarquee();
        marqueeArmed = true;
        marqueePressX = point.getX();
        marqueePressY = point.getY();
        marqueeAnchorX = point.getX();
        marqueeAnchorContentY = point.getY() + viewport.scrollOffset();
        marqueeLastX = point.getX();
        marqueeLastY = point.getY();
    }

    private void updateMarqueeSelection() {
        MultipleSelectionModel<T> selectionModel = getSkinnable().getSelectionModel();
        if (selectionModel == null) {
            return;
        }
        double currentContentY = marqueeLastY + viewport.scrollOffset();
        List<Integer> indices = viewport.itemIndicesIntersectingContentRect(
                marqueeAnchorX, marqueeAnchorContentY, marqueeLastX, currentContentY);
        int lead = marqueeLead(indices, currentContentY);
        clearAndSelectIndices(selectionModel, indices, lead);
        if (lead >= 0) {
            focusModel.focus(lead);
            resetPreferredNav();
            setAnchor(lead);
        }
        focusModel.syncSelectionLeadState();
        layoutMarqueeRectangle();
    }

    private int marqueeLead(List<Integer> indices, double currentContentY) {
        if (indices.isEmpty()) {
            return -1;
        }
        int direct = viewport.itemIndexAtContentPoint(marqueeLastX, currentContentY);
        if (indices.contains(direct)) {
            return direct;
        }
        if (currentContentY > marqueeAnchorContentY
                || (currentContentY == marqueeAnchorContentY && marqueeLastX >= marqueeAnchorX)) {
            return indices.get(indices.size() - 1);
        }
        return indices.get(0);
    }

    private void updateMarqueeAutoScroll() {
        double delta = marqueeAutoScrollDelta();
        if (delta == 0.0) {
            marqueeAutoScroll.stop();
        } else if (marqueeAutoScroll.getStatus() != Animation.Status.RUNNING) {
            marqueeAutoScroll.play();
        }
    }

    private void onMarqueeAutoScroll() {
        if (!marqueeActive) {
            marqueeAutoScroll.stop();
            return;
        }
        double delta = marqueeAutoScrollDelta();
        if (delta == 0.0) {
            marqueeAutoScroll.stop();
            return;
        }
        if (!viewport.scrollByPixels(delta)) {
            marqueeAutoScroll.stop();
            return;
        }
        viewport.layout();
        // Cells this fill measured are re-packed by the next layout pass, which would
        // otherwise drop the flag on entry and reuse the placement as it is.
        if (heightsDirty) {
            requestRelayout();
        }
        publishVisibleBounds();
        updateMarqueeSelection();
    }

    private double marqueeAutoScrollDelta() {
        double height = viewport.getHeight();
        if (height <= 0.0) {
            return 0.0;
        }
        if (marqueeLastY < MARQUEE_AUTO_SCROLL_EDGE) {
            return -marqueeAutoScrollStep(MARQUEE_AUTO_SCROLL_EDGE - marqueeLastY);
        }
        if (marqueeLastY > height - MARQUEE_AUTO_SCROLL_EDGE) {
            return marqueeAutoScrollStep(marqueeLastY - (height - MARQUEE_AUTO_SCROLL_EDGE));
        }
        return 0.0;
    }

    private static double marqueeAutoScrollStep(double distance) {
        if (distance <= 0.0) {
            return 0.0;
        }
        double ratio = Math.min(1.0, distance / MARQUEE_AUTO_SCROLL_EDGE);
        return Math.max(1.0, ratio * MARQUEE_AUTO_SCROLL_MAX_STEP);
    }

    private void layoutMarqueeRectangle() {
        if (!marqueeActive) {
            selectionRectangle.setVisible(false);
            return;
        }
        RXMasonryView<T> control = getSkinnable();
        double anchorY = marqueeAnchorContentY - viewport.scrollOffset();
        double minX = RXMath.clamp(Math.min(marqueeAnchorX, marqueeLastX),
                -viewport.getLayoutX(), control.getWidth() - viewport.getLayoutX());
        double maxX = RXMath.clamp(Math.max(marqueeAnchorX, marqueeLastX),
                -viewport.getLayoutX(), control.getWidth() - viewport.getLayoutX());
        double minY = RXMath.clamp(Math.min(anchorY, marqueeLastY),
                -viewport.getLayoutY(), control.getHeight() - viewport.getLayoutY());
        double maxY = RXMath.clamp(Math.max(anchorY, marqueeLastY),
                -viewport.getLayoutY(), control.getHeight() - viewport.getLayoutY());
        selectionRectangle.setX(minX);
        selectionRectangle.setY(minY);
        selectionRectangle.setWidth(maxX - minX);
        selectionRectangle.setHeight(maxY - minY);
        selectionRectangle.setVisible((maxX - minX) > 0.0 && (maxY - minY) > 0.0);
    }

    private void finishMarquee() {
        marqueeAutoScroll.stop();
        marqueeArmed = false;
        marqueeActive = false;
        selectionRectangle.setVisible(false);
    }

    private Point2D viewportPoint(MouseEvent event) {
        return viewport.sceneToLocal(event.getSceneX(), event.getSceneY());
    }

    private static boolean hasModifier(MouseEvent event) {
        return event.isShiftDown() || event.isShortcutDown() || event.isControlDown()
                || event.isAltDown() || event.isMetaDown();
    }

    private static int clampIndex(int index, int itemCount) {
        if (index < 0) {
            return 0;
        }
        return Math.min(index, itemCount - 1);
    }

    // ==================== Layout ====================

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren(double contentX, double contentY, double contentWidth, double contentHeight) {
        RXMasonryView<T> control = getSkinnable();
        double rightInset = Math.max(0.0, control.getWidth() - contentX - contentWidth);
        double bottomInset = Math.max(0.0, control.getHeight() - contentY - contentHeight);
        viewport.setChromeInsets(contentX, contentY, rightInset, bottomInset);
        // A listener of a published property may change the items, for example to load the
        // next page once the last item shows. The layout that change asks for is not taken
        // while this pass runs, so lay the content out again with the new items.
        for (int pass = 0; pass < MAX_CONTENT_LAYOUTS; pass++) {
            layoutContent(contentX, contentY, contentWidth, contentHeight);
            if (!placementDirty) {
                break;
            }
        }
        layoutMarqueeRectangle();
        if (focusItemUnrealized) {
            focusItemUnrealized = false;
            if (viewport.realizedCell(focusModel.getFocusedIndex()) != null) {
                control.notifyAccessibleAttributeChanged(AccessibleAttribute.FOCUS_ITEM);
            }
        }
    }

    private void layoutContent(double contentX, double contentY, double contentWidth, double contentHeight) {
        RXMasonryView<T> control = getSkinnable();
        double barBreadth = viewport.scrollBarBreadth();
        double snapScale = snapScaleX();
        PlacementResult result;
        if (placementDirty || cachedPlacement == null
                || contentWidth != cachedContentWidth || contentHeight != cachedContentHeight
                || barBreadth != cachedScrollBarBreadth || snapScale != cachedSnapScale) {
            if (snapScale != cachedSnapScale) {
                // A new device grid is the one geometry input that does not route through
                // requestRelayout, and the viewport keeps its size, so dirty it here or the
                // cells would keep the edges of the previous grid.
                viewport.requestLayout();
            }
            result = buildPlacement(contentWidth, contentHeight);
            cachedPlacement = result;
            cachedContentWidth = contentWidth;
            cachedContentHeight = contentHeight;
            cachedScrollBarBreadth = barBreadth;
            cachedSnapScale = snapScale;
            placementDirty = false;
        } else {
            // Pure scroll (geometry inputs unchanged): reuse the placement and only re-fill
            // the viewport (O(visible)) below, instead of rebuilding it O(N) every frame.
            result = cachedPlacement;
        }
        int newColumns = result.placement().columns();
        if (newColumns != control.getActualColumnCount()) {
            // A column-count reflow shifts every column's x; drop the held navigation x
            // so the next vertical move re-seeds it from the focused item's fresh center.
            resetPreferredNav();
        }
        viewport.setPlacement(result.placement());
        MasonryViewAccess.setActualColumnCount(control, newColumns);
        MasonryViewAccess.setActiveBreakpoint(control, result.activeBreakpoint());

        viewport.resizeRelocate(contentX, contentY, contentWidth, contentHeight);
        placeholderRegion.resizeRelocate(contentX, contentY, contentWidth, contentHeight);
        consumePendingScroll();
        // Realize the cells now so the scroll request and the published bounds reflect this
        // pass. On the estimated path, also measure each realized cell; re-measuring an
        // already-measured cell is a no-op (record() returns false within an epsilon).
        viewport.setMeasureGate(estimatedPath());
        heightsDirty = false;
        viewport.layout();
        if (estimatedPath()) {
            convergeEstimatedHeights(contentWidth, contentHeight);
        }
        publishVisibleBounds();
    }

    // A measured height differing from the placed (cached) one re-packs the layout. Rather
    // than rely on a fragile cross-pulse re-layout (a requestLayout issued from inside
    // layoutChildren is not reliably honored), converge WITHIN this pass: rebuild the
    // placement from the updated cache, re-fill and re-measure, looping until nothing
    // changes. A pass that measures a NEW item is progress (resets the stall counter), so a
    // genuine multi-step convergence (a deep scrollTo cascade) runs to completion; a pass
    // that only re-flips known heights counts toward the cap so a non-deterministic cell
    // cannot spin forever. The anchor pin keeps the top visible item put across the snap.
    private void convergeEstimatedHeights(double contentWidth, double contentHeight) {
        if (!heightsDirty) {
            // No measurement changed this pass (the common case — e.g. a pure scroll whose
            // visible cells are already measured): nothing to re-pack, and no glide can be
            // in flight without a column change (which would have dirtied heights).
            return;
        }
        // A column-count change fires a reorder glide AND (by wiping measured heights)
        // this re-pack; the non-reorder converge re-fill would otherwise re-bind the
        // gliding cells. The glide's target is unstable across the re-pack anyway, so drop
        // it and let the cells settle to their converged slots.
        viewport.snapReorderGlides();
        int lastMeasured = heightCache.measuredCount();
        int stalled = 0;
        PlacementResult converged = null;
        while (heightsDirty && stalled < MAX_STALLED_REPACK_PASSES) {
            heightsDirty = false;
            converged = buildPlacement(contentWidth, contentHeight);
            viewport.setPlacement(converged.placement());
            viewport.requestLayout();
            viewport.layout();
            int measured = heightCache.measuredCount();
            stalled = measured > lastMeasured ? 0 : stalled + 1;
            lastMeasured = measured;
        }
        if (converged != null) {
            // The cache holds the pre-converge placement from layoutChildren; replace it
            // with the settled one so a later pure scroll reuses the converged geometry
            // (otherwise the next frame would re-pack from a stale placement every time).
            cachedPlacement = converged;
            cachedContentWidth = contentWidth;
            cachedContentHeight = contentHeight;
            cachedScrollBarBreadth = viewport.scrollBarBreadth();
            cachedSnapScale = snapScaleX();
            placementDirty = false;
        }
    }

    private void publishVisibleBounds() {
        RXMasonryView<T> control = getSkinnable();
        int first = viewport.getVisibleFirstIndex();
        int last = viewport.getVisibleLastIndex();
        // The record goes first so a listener on either int property already sees
        // the new consistent snapshot through getVisibleBounds().
        RXMasonryView.VisibleBounds bounds = first < 0 || last < 0
                ? RXMasonryView.VisibleBounds.EMPTY
                : new RXMasonryView.VisibleBounds(first, last);
        if (!bounds.equals(control.getVisibleBounds())) {
            MasonryViewAccess.setVisibleBounds(control, bounds);
        }
        MasonryViewAccess.setFirstVisibleIndex(control, first);
        MasonryViewAccess.setLastVisibleIndex(control, last);
    }

    private void consumePendingScroll() {
        RXMasonryView<T> control = getSkinnable();
        if (!MasonryViewAccess.hasPendingScroll(control)) {
            return;
        }
        int itemCount = itemCount();
        if (itemCount == 0) {
            MasonryViewAccess.clearPendingScroll(control);
            return;
        }
        int index = MasonryViewAccess.pendingScrollIndexOf(control);
        if (index >= 0) {
            int clamped = RXMath.clamp(index, 0, itemCount - 1);
            // Clear only when the request was actually applied. On a zero-height pass
            // scrollToIndex cannot compute geometry and returns false; keeping the request
            // armed lets the first sized pass honor it.
            if (viewport.scrollToIndex(clamped, MasonryViewAccess.pendingScrollAlignmentOf(control))) {
                MasonryViewAccess.clearPendingScroll(control);
            }
            return;
        }
        if (viewport.applyPendingScrollDelta(MasonryViewAccess.pendingScrollDeltaOf(control))) {
            MasonryViewAccess.clearPendingScroll(control);
        }
    }

    // The breakpoint-driving width is the pre-scrollbar content width, so the active
    // breakpoint never flips when the bar appears; the track-driving width drops the
    // bar breadth on the overflow pass.
    private PlacementResult buildPlacement(double breakpointWidth, double availableHeight) {
        RXMasonryView<T> control = getSkinnable();
        double snappedColumnWidth = snapSizeX(columnWidthOrDefault(control));
        double snappedHgap = snapSpaceX(gapOrDefault(control.getHgap(), RXMasonryView.DEFAULT_HGAP));
        // Clamp to zero: the per-column binary-search visibility query requires items
        // to stack monotonically, so the virtualized view does not overlap.
        double snappedVgap = Math.max(0.0, snapSpaceY(gapOrDefault(control.getVgap(), RXMasonryView.DEFAULT_VGAP)));
        RXBreakpointProfile profile = breakpointProfileOrDefault(control);
        Map<RXBreakpoint, Integer> overrides = control.getBreakpointColumnOverrides();

        double snapScale = snapScaleX();
        Resolution first = MasonryColumns.resolve(breakpointWidth, breakpointWidth, control.getColumnCount(),
                snappedColumnWidth, snappedHgap, control.getMaxColumns(), control.isFillWidth(), profile, overrides,
                snapScale);
        // The overflow decision needs a content height. On the estimated path that build
        // must NOT drive the cache (it is at the pre-scrollbar width and may be discarded);
        // only the chosen, settled-width placement below writes the cache.
        boolean estimated = estimatedPath();
        MasonryPlacement firstPlacement = placementFor(first, breakpointWidth, snappedVgap, !estimated);
        if (firstPlacement.contentHeight() <= availableHeight) {
            MasonryPlacement finalPlacement = estimated
                    ? placementFor(first, breakpointWidth, snappedVgap, true)
                    : firstPlacement;
            return new PlacementResult(finalPlacement, first.activeBreakpoint());
        }

        // Overflow: a vertical bar is needed, so re-resolve the columns / track against
        // the narrower width. The active breakpoint is unchanged (it ignores layoutWidth).
        double layoutWidth = Math.max(0.0, breakpointWidth - viewport.scrollBarBreadth());
        Resolution second = MasonryColumns.resolve(breakpointWidth, layoutWidth, control.getColumnCount(),
                snappedColumnWidth, snappedHgap, control.getMaxColumns(), control.isFillWidth(), profile, overrides,
                snapScale);
        MasonryPlacement secondPlacement = placementFor(second, layoutWidth, snappedVgap, true);
        return new PlacementResult(secondPlacement, second.activeBreakpoint());
    }

    // driveCache: only the final, settled-width placement writes the persistent cache
    // (commits columns, fires the geometry-change invalidation). The overflow probe
    // builds at the pre-scrollbar width with driveCache=false, so the two widths in one
    // pass do not thrash the cache and drop every measured height.
    private MasonryPlacement placementFor(Resolution resolution, double layoutWidth,
                                            double snappedVgap, boolean driveCache) {
        RXMasonryView<T> control = getSkinnable();
        ObservableList<T> items = control.getItems();
        int count = items == null ? 0 : items.size();
        int columns = resolution.columns();
        double track = resolution.trackWidth();
        // Filled tracks already span the layout width, so the alignment has no slack to
        // place; the few sub-pixel leftovers of the floored width stay at the trailing edge.
        double startX = resolution.fillWidth()
                ? 0.0
                : horizontalAlignmentOffset(control, layoutWidth, resolution.usedWidth());
        double estimated = estimatedCellHeightOrDefault(control);
        Callback<T, Integer> spanFactory = control.getColumnSpanFactory();

        double[] heights = new double[count];
        int[] spans = new int[count];
        RXMasonryView.CellHeightProvider<T> provider = control.getCellHeightProvider();

        if (provider != null) {
            // Precise path: exact height from the provider, immutable shortest-column
            // placement rebuilt each pass. The persistent cache is never touched.
            for (int i = 0; i < count; i++) {
                spans[i] = resolveSpan(spanFactory, items.get(i), columns);
            }
            // The column choice ignores the item's own height, so each height is asked
            // once its columns are known, at the width it is laid out at; the placement
            // below re-runs the same deterministic fold over these heights.
            MasonryLayoutEngine.place(columns, snappedVgap, spans,
                    (index, startColumn, span) -> {
                        double cellWidth = resolution.spanWidth(startX, startColumn, span);
                        double provided = provider.computeHeight(new RXMasonryView.CellHeightContext<>(
                                items.get(index), index, cellWidth, spans[index], track, columns));
                        heights[index] = snapSizeY(Double.isFinite(provided) && provided >= 0.0
                                ? provided : estimated);
                        return heights[index];
                    });
            return new MasonryPlacement(resolution, snappedVgap, startX, heights, spans);
        }

        // Estimated path: heights come from the persistent cache (measured or estimated);
        // the columns are re-derived by the same shortest-column placement as the precise
        // path. Columns are re-derived each pass: a fixed assignment lets the column bottoms
        // drift apart over thousands of items. A below-fold measurement only re-routes later
        // items, which are off-screen.
        if (driveCache) {
            // A column-count change re-widths every card, so its measured height no longer
            // applies; drop all measured heights (the cache itself is column-agnostic).
            if (columns != lastMeasuredColumns) {
                heightCache.invalidateAllMeasured();
                lastMeasuredColumns = columns;
            }
            heightCache.ensureCapacity(count, estimated);
        }
        for (int i = 0; i < count; i++) {
            int span = resolveSpan(spanFactory, items.get(i), columns);
            spans[i] = span;
            heights[i] = snapSizeY(heightCache.heightAt(i, estimated));
        }
        return new MasonryPlacement(resolution, snappedVgap, startX, heights, spans);
    }

    // The estimated-path measure sink (installed on the viewport): a changed measured
    // height marks the cache dirty so layoutChildren re-packs on the next pass.
    private void recordMeasuredHeight(int index, double measuredHeight) {
        if (!estimatedPath() || !Double.isFinite(measuredHeight) || measuredHeight < 0.0) {
            return;
        }
        // The viewport reports only a height that differs on the current grid from the one
        // placed, so the cache takes it as it is: compared unsnapped with the stored height,
        // a change that crosses a pixel boundary can be small enough to be dropped.
        if (heightCache.record(index, measuredHeight, 0.0)) {
            heightsDirty = true;
        }
    }

    private static int resolveSpan(Callback<?, Integer> spanFactory, Object item, int columns) {
        int span = 1;
        if (spanFactory != null) {
            @SuppressWarnings("unchecked")
            Callback<Object, Integer> typed = (Callback<Object, Integer>) spanFactory;
            Integer value = typed.call(item);
            if (value != null) {
                span = value;
            }
        }
        if (span < 1) {
            return 1;
        }
        return Math.min(span, columns);
    }

    private static double horizontalAlignmentOffset(RXMasonryView<?> control, double layoutWidth,
                                                    double usedWidth) {
        double slack = Math.max(0.0, layoutWidth - usedWidth);
        HPos hpos = alignmentOrDefault(control).getHpos();
        return switch (hpos) {
            case CENTER -> slack / 2.0;
            case RIGHT -> slack;
            default -> 0.0;
        };
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        RXMasonryView<T> control = getSkinnable();
        double columnWidth = snapSizeX(columnWidthOrDefault(control));
        double gap = snapSpaceX(gapOrDefault(control.getHgap(), RXMasonryView.DEFAULT_HGAP));
        // A forced columnCount takes priority over prefColumns, mirroring both the
        // layout resolution and RXMasonryPane, so under a forced count the view
        // never reports a pref width its own layout would then split into a
        // different number of columns. (Breakpoint overrides stay out of the pref
        // math on purpose: they are width-dependent, so folding them in would be
        // circular.)
        int forced = control.getColumnCount();
        int columns = capColumns(forced >= 1 ? forced : control.getPrefColumns(), control.getMaxColumns());
        double content = columns * columnWidth + (columns - 1) * gap;
        return leftInset + content + viewport.scrollBarBreadth() + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset,
                                       double bottomInset, double leftInset) {
        RXMasonryView<T> control = getSkinnable();
        double slot = estimatedCellHeightOrDefault(control) + gapOrDefault(control.getVgap(), RXMasonryView.DEFAULT_VGAP);
        return topInset + DEFAULT_VISIBLE_ROWS * slot + bottomInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinWidth(double height, double topInset, double rightInset,
                                     double bottomInset, double leftInset) {
        return leftInset + MIN_VIEWPORT_CONTENT_WIDTH + viewport.scrollBarBreadth() + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinHeight(double width, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return topInset + bottomInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMaxWidth(double height, double topInset, double rightInset,
                                     double bottomInset, double leftInset) {
        return Double.MAX_VALUE;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMaxHeight(double width, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return Double.MAX_VALUE;
    }

    /** {@inheritDoc} */
    @Override
    protected void disposeSkin() {
        // detachItems / detachSelectionModel run via the disposer (registerDisposeTask).
        finishMarquee();
        viewport.dispose();
        placeholderRegion.getChildren().clear();
        // JFX does not remove a replaced SkinBase skin's nodes, and a replacement skin
        // has already added its own: remove exactly ours, or the old viewport stays in
        // the control and keeps laying out (and re-creating cells) under the new one.
        getChildren().removeAll(viewport, placeholderRegion);
    }

    // ==================== Accessibility ====================

    /**
     * {@inheritDoc}
     * <p>
     * Answers the list attributes as JavaFX's ListView does, except that only items with
     * a realized cell are reported: the viewport keeps no cells outside its window, so
     * the focus item, an item at an index or a selected item without a cell is
     * {@code null} or left out.
     */
    @Override
    protected Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
        switch (attribute) {
            case FOCUS_ITEM:
                return accessibleFocusItem();
            case ITEM_COUNT:
                return itemCount();
            case ITEM_AT_INDEX:
                return parameters.length > 0 && parameters[0] instanceof Integer index
                        ? viewport.realizedCell(index) : null;
            case SELECTED_ITEMS: {
                MultipleSelectionModel<T> sm = getSkinnable().getSelectionModel();
                ObservableList<Node> selected = FXCollections.observableArrayList();
                if (sm != null) {
                    for (int index : sm.getSelectedIndices()) {
                        RXMasonryCell<T> cell = viewport.realizedCell(index);
                        if (cell != null) {
                            selected.add(cell);
                        }
                    }
                }
                return selected;
            }
            default:
                return super.queryAccessibleAttribute(attribute, parameters);
        }
    }

    // The focused item's cell. Without a focused item, the placeholder while it shows,
    // else the first item.
    private Node accessibleFocusItem() {
        int focused = focusModel.getFocusedIndex();
        if (focused >= 0) {
            RXMasonryCell<T> cell = viewport.realizedCell(focused);
            if (cell == null) {
                focusItemUnrealized = true;
            }
            return cell;
        }
        if (placeholderRegion.isVisible() && !placeholderRegion.getChildren().isEmpty()) {
            return placeholderRegion.getChildren().get(0);
        }
        return viewport.realizedCell(0);
    }

    // The render scale column edges snap to: the window's, 1 before the view is in a
    // window, or 0 when it does not snap to pixels.
    private double snapScaleX() {
        RXMasonryView<T> control = getSkinnable();
        if (!control.isSnapToPixel()) {
            return 0.0;
        }
        Scene scene = control.getScene();
        Window window = scene == null ? null : scene.getWindow();
        double scale = window == null ? 1.0 : window.getRenderScaleX();
        return Double.isFinite(scale) && scale > 0.0 ? scale : 1.0;
    }

    // ==================== Lenient value helpers ====================

    static double columnWidthOrDefault(RXMasonryView<?> control) {
        double value = control.getColumnWidth();
        return Double.isFinite(value) && value > 0.0 ? value : RXMasonryView.DEFAULT_COLUMN_WIDTH;
    }

    static double estimatedCellHeightOrDefault(RXMasonryView<?> control) {
        double value = control.getEstimatedCellHeight();
        return Double.isFinite(value) && value > 0.0 ? value : RXMasonryView.DEFAULT_ESTIMATED_CELL_HEIGHT;
    }

    static double gapOrDefault(double value, double fallback) {
        return Double.isFinite(value) ? value : fallback;
    }

    private static Pos alignmentOrDefault(RXMasonryView<?> control) {
        Pos value = control.getAlignment();
        return value == null ? RXMasonryView.DEFAULT_ALIGNMENT : value;
    }

    private static RXBreakpointProfile breakpointProfileOrDefault(RXMasonryView<?> control) {
        RXBreakpointProfile value = control.getBreakpointProfile();
        return value == null ? RXMasonryView.DEFAULT_BREAKPOINT_PROFILE : value;
    }

    private static int capColumns(int columns, int maxColumns) {
        int capped = Math.max(1, columns);
        if (maxColumns > 0 && capped > maxColumns) {
            capped = maxColumns;
        }
        return Math.min(capped, MasonryColumns.MAX_RESOLVED_COLUMNS);
    }
}
