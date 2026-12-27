package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXItemsJustify;
import io.github.leewyatt.rxcontrols.RXScrollAlignment;
import io.github.leewyatt.rxcontrols.RXIndexedSelectionModel;
import io.github.leewyatt.rxcontrols.RXTileCell;
import io.github.leewyatt.rxcontrols.RXTileSectionHeaderCell;
import io.github.leewyatt.rxcontrols.RXTileView;
import io.github.leewyatt.rxcontrols.event.RXTileViewActionEvent;
import io.github.leewyatt.rxcontrols.internal.PixelGrid;
import io.github.leewyatt.rxcontrols.internal.IndexedSelectionMutationGuard;
import io.github.leewyatt.rxcontrols.internal.RenderScaleWatch;
import io.github.leewyatt.rxcontrols.internal.TileViewAccess;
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
import javafx.geometry.NodeOrientation;
import javafx.geometry.Point2D;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.SelectionMode;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

import java.util.List;

/**
 * Skin for {@link RXTileView}. It hosts a virtualizing viewport, resolves the column count from {@code prefTileWidth}, the
 * available content width and the measured vertical scroll-bar breadth, drives
 * the placeholder and the {@code :empty} state, consumes pending scroll requests
 * and publishes the read-only layout
 * metrics ({@code actualColumnCount}, {@code rowCount}, {@code visibleRange},
 * {@code visibleSection}) after every pass.
 *
 * <p>Grouping is supplied by the control's width-independent
 * {@link RXTileView#sectionsProperty() sections}; the skin builds a row plan
 * (header rows interleaved with data rows), caches stable
 * plans across repeated parent layouts, and shares the resolved plan with the
 * viewport. A flat view (no section-key factory) is the degenerate plan with no
 * header rows.
 *
 * @param <T> the item type
 */
public class RXTileViewSkin<T> extends RXSkinBase<RXTileView<T>> {

    private static final PseudoClass EMPTY_PSEUDO_CLASS = PseudoClass.getPseudoClass("empty");
    // Defensive ceiling so a tiny prefTileWidth cannot explode the column count.
    // The tile family does not depend on MasonryColumns, so this is an independent
    // constant kept deliberately equal to MasonryColumns.MAX_RESOLVED_COLUMNS.
    private static final int MAX_RESOLVED_COLUMNS = 4096;
    private static final int DEFAULT_VISIBLE_ROWS = 4;
    private static final double MIN_VIEWPORT_CONTENT_WIDTH = 2.0;
    // Bounds how often one layout pass lays the content out again for listeners of the
    // published properties that keep changing the items.
    private static final int MAX_CONTENT_LAYOUTS = 8;

    private static final double MARQUEE_START_THRESHOLD = 4.0;
    private static final double MARQUEE_AUTO_SCROLL_EDGE = 32.0;
    private static final double MARQUEE_AUTO_SCROLL_MAX_STEP = 24.0;
    private static final Duration MARQUEE_AUTO_SCROLL_INTERVAL = Duration.millis(16.0);

    // Key for the shift-range selection anchor, stashed in the control's property
    // map (mirrors ListView's CellBehaviorBase anchor) so it needs no new API.
    private static final String ANCHOR_KEY = "rx-tile-view-selection-anchor";

    private final TileViewport<T> viewport;
    private final StackPane placeholderRegion;
    private final Rectangle selectionRectangle;
    private final Timeline marqueeAutoScroll;

    private final InvalidationListener itemsSwapListener = obs -> onItemsListSwapped();
    // The items list may outlive the view (an application-held list); a strong listener
    // would keep this skin, the control and its scene reachable from it.
    private final ListChangeListener<T> itemsContentListener = change -> onItemsContentChanged();
    private final WeakListChangeListener<T> weakItemsContentListener =
            new WeakListChangeListener<>(itemsContentListener);
    private ObservableList<T> observedItems;
    private int rowPlanRevision;
    private RowPlanKey primaryRowPlanKey;
    private TileRowPlan primaryRowPlan;
    private RowPlanKey secondaryRowPlanKey;
    private TileRowPlan secondaryRowPlan;

    private final IndexedFocusModel<T> focusModel;
    private MultipleSelectionModel<T> observedSelectionModel;
    private final ListChangeListener<Integer> selectionListener = change -> onSelectionChanged();
    private final ChangeListener<Number> selectedIndexListener =
            (obs, oldIndex, newIndex) -> onSelectedIndexChanged(newIndex.intValue());
    // True while a gesture changes the selection without moving the focus (see keepingFocus).
    private boolean keepFocus;
    private final ChangeListener<SelectionMode> selectionModeListener = (obs, oldMode, newMode) -> onSelectionModeChanged();
    // Weak, because the model can belong to the application and outlive the control.
    private final WeakListChangeListener<Integer> weakSelectionListener =
            new WeakListChangeListener<>(selectionListener);
    private final WeakChangeListener<Number> weakSelectedIndexListener =
            new WeakChangeListener<>(selectedIndexListener);
    private final WeakChangeListener<SelectionMode> weakSelectionModeListener =
            new WeakChangeListener<>(selectionModeListener);

    private int preferredVerticalColumn = -1;
    private int preferredColumnDataRow = -1;
    private int preferredColumnActualColumn = -1;
    private int preferredColumnPlanColumns = -1;

    // A screen reader asked for the focus item while the focused item had no cell (a
    // keyboard move scrolls it into view only on the next layout pass); that pass tells
    // it again.
    private boolean focusItemUnrealized;

    private boolean marqueeArmed;
    private boolean marqueeActive;
    private double marqueePressX;
    private double marqueePressY;
    private double marqueeAnchorX;
    private double marqueeAnchorContentY;
    private double marqueeLastX;
    private double marqueeLastY;

    private record RowPlanKey(int revision, boolean showHeaders, int columns,
                              double headerHeight, double dataSlotHeight,
                              int itemCount, double sectionSpacing) {
    }

    /**
     * Creates the skin for the given tile view.
     *
     * @param control the tile view this skin is attached to
     */
    public RXTileViewSkin(RXTileView<T> control) {
        super(control);

        viewport = new TileViewport<>(control);
        // The viewport places the tiles and this skin counts the columns; both must snap,
        // or not snap, alike, so the viewport follows the control's setting.
        disposer.registerBinding(viewport.snapToPixelProperty(), control.snapToPixelProperty());
        getChildren().add(viewport);

        placeholderRegion = new StackPane();
        placeholderRegion.getStyleClass().add("placeholder");
        placeholderRegion.setVisible(false);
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

        focusModel = new IndexedFocusModel<>(control.itemsProperty(), control::getSelectionModel);
        viewport.setFocusModel(focusModel);
        // Mirror the keyboard cursor into the control's read-only focusedIndex;
        // it is skin-driven, so it resets when the skin is replaced.
        // No initial push: the control defaults to -1, a replaced skin's dispose
        // task resets it, and a fresh focus model always starts at -1 — pushing
        // here would clobber live state on the same-class setSkin short-circuit
        // (which constructs but never installs the new skin).
        disposer.registerListener(focusModel.focusedIndexProperty(),
                () -> TileViewAccess.setFocusedIndex(control, focusModel.getFocusedIndex()));
        disposer.registerDisposeTask(() -> TileViewAccess.setFocusedIndex(control, -1));

        attachItems(control.getItems());
        updatePlaceholder();
        registerListeners(control);
        // Initial sync: the property listener only fires on change, so honor a value
        // set before the skin existed (FXML / builder). Done after the marquee overlay
        // is installed so the sticky lands above it in the overlay z-order.
        viewport.setStickyEnabled(control.isStickySectionHeader());
        attachSelectionModel(control.getSelectionModel());
        focusModel.moveItemsObserversToEnd();
        focusModel.syncSelectionLeadState();
        disposer.registerDisposeTask(this::detachSelectionModel);
    }

    private void registerListeners(RXTileView<T> control) {
        control.itemsProperty().addListener(itemsSwapListener);
        disposer.registerDisposeTask(() -> control.itemsProperty().removeListener(itemsSwapListener));
        disposer.registerListener(control.cellFactoryProperty(), this::onCellFactoryChanged);
        disposer.registerListener(control.prefTileWidthProperty(), this::requestLayoutPass);
        disposer.registerListener(control.maxTileWidthProperty(), this::requestLayoutPass);
        disposer.registerListener(control.hgapProperty(), this::requestLayoutPass);
        disposer.registerListener(control.maxColumnsProperty(), this::requestLayoutPass);
        // prefColumns only feeds computePrefWidth (a parent size hint), not the
        // placement, so it relays out the control rather than re-filling the viewport.
        disposer.registerListener(control.prefColumnsProperty(), () -> getSkinnable().requestLayout());
        disposer.registerListener(control.prefTileHeightProperty(), this::requestLayoutPass);
        // The columns, the preferred width and the places of the tiles add up sizes
        // snapped to the render scale. Region re-lays out only the parent when snapToPixel
        // changes, and nothing when the scale does: the viewport, whose size need not
        // change, would leave the tiles where they were, and the control would keep its
        // cached preferred width on the old grid. A layout request on the viewport places
        // the tiles again and, reaching the control, clears that width. A new scale also
        // has the scroll bar measure its breadth again.
        disposer.registerListener(control.snapToPixelProperty(), this::requestLayoutPass);
        RenderScaleWatch scaleWatch = new RenderScaleWatch(control, this::onRenderScaleChanged);
        disposer.registerDisposeTask(scaleWatch::dispose);
        disposer.registerListener(control.vgapProperty(), this::requestLayoutPass);
        disposer.registerListener(control.itemsJustifyProperty(), this::requestLayoutPass);
        disposer.registerListener(control.placeholderProperty(), this::onPlaceholderChanged);
        // Sections are derived on the control; the skin relayouts to rebuild the
        // row plan whenever the derived list, the header toggle or the header
        // height change. (sectionKeyFactory changes flow through sectionsProperty.)
        disposer.registerListener(control.sectionsProperty(), this::onSectionsChanged);
        disposer.registerListener(control.sectionHeadersVisibleProperty(), this::requestLayoutPass);
        disposer.registerListener(control.sectionHeaderHeightProperty(), this::requestLayoutPass);
        disposer.registerListener(control.sectionSpacingProperty(), this::requestLayoutPass);
        disposer.registerListener(control.sectionHeaderFactoryProperty(), this::onSectionHeaderFactoryChanged);
        disposer.registerListener(control.stickySectionHeaderProperty(), this::onStickyChanged);
        disposer.registerListener(control.smoothScrollingProperty(), viewport::stopSmoothScrolling);
        disposer.registerListener(control.smoothScrollModeProperty(), viewport::resetSmoothScrolling);
        // Reorder animation: snap any in-flight glide when it is turned off mid-flight.
        disposer.registerListener(control.animatedProperty(), viewport::onAnimationSettingsChanged);
        disposer.registerListener(control.animationDurationProperty(), viewport::onAnimationSettingsChanged);
        // Selection / focus: re-apply the per-cell state on change; re-wire on a
        // selection-model swap; install keyboard and mouse handlers on the control.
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
        disposer.registerDisposeTask(this::detachItems);
    }

    // Dirties the viewport (forcing a re-fill) and, by propagation, the control
    // (so the skin re-runs updateColumns + publishes the visible range). Calling
    // requestLayout on the control alone would not re-run the viewport's layout.
    private void requestLayoutPass() {
        viewport.requestLayout();
    }

    private void onRenderScaleChanged() {
        viewport.remeasureScrollBar();
        requestLayoutPass();
    }

    private void onSectionsChanged() {
        rowPlanRevision++;
        requestLayoutPass();
    }

    // ==================== Items ====================

    private void onItemsListSwapped() {
        finishMarquee();
        // An in-flight glide targets slots of the old list; snap it before the
        // rebuild, like setStickyEnabled / recreateHeaders / dispose do.
        viewport.snapReorderAnimation();
        rowPlanRevision++;
        attachItems(getSkinnable().getItems());
        // The shift-range anchor referred to the previous list; drop it so a later
        // Shift+arrow / Shift+click starts a fresh range instead of a stale origin.
        resetAnchor();
        updatePlaceholder();
        viewport.requestLayout();
    }

    private void onItemsContentChanged() {
        finishMarquee();
        // An in-flight glide targets slots of the old contents; snap it so gliding
        // cells cannot linger on removed items or drag stale translate onto new ones.
        viewport.snapReorderAnimation();
        rowPlanRevision++;
        resetAnchor();
        updatePlaceholder();
        viewport.requestLayout();
    }

    private void attachItems(ObservableList<T> items) {
        detachItems();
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

    // ==================== Refresh paths ====================

    private void onCellFactoryChanged() {
        // recreateCells() discards the pool and requests a viewport layout.
        viewport.recreateCells();
    }

    private void onSectionHeaderFactoryChanged() {
        // recreateHeaders() discards the header pool and requests a viewport layout.
        viewport.recreateHeaders();
    }

    private void onStickyChanged() {
        // Adds or removes the pinned sticky header and requests a viewport layout.
        viewport.setStickyEnabled(getSkinnable().isStickySectionHeader());
    }

    private void onPlaceholderChanged() {
        // A binding may change the placeholder before selection has processed the new items.
        if (itemCount() == 0) {
            updatePlaceholder();
        }
        viewport.requestLayout();
    }

    // ==================== Column derivation ====================

    private void updateColumns(double availableWidth, double availableHeight) {
        RXTileView<T> control = getSkinnable();
        // Resolve the column count and the scroll-bar presence together in one
        // pass (VirtualFlow's 2-iteration approach): assume no bar, build the row
        // plan, and if its content (header rows included) overflows, re-derive with
        // the bar's breadth subtracted. Done here, not via a fragile cross-pass
        // "bar appeared -> relayout" dependency (requestLayout from within a layout
        // pass is suppressed). The plan is shared with the viewport so the two
        // never disagree on geometry.
        int columns = computeColumns(availableWidth);
        TileRowPlan plan = buildPlan(columns);
        if (plan.contentHeight() > availableHeight) {
            columns = computeColumns(availableWidth - viewport.scrollBarBreadth());
            plan = buildPlan(columns);
        }
        if (control.getActualColumnCount() != columns) {
            TileViewAccess.setActualColumnCount(control, columns);
        }
        int visualRows = plan.totalVisualRows();
        if (control.getRowCount() != visualRows) {
            TileViewAccess.setRowCount(control, visualRows);
        }
        viewport.setRowPlan(plan);
        syncPreferredColumnWithFocusedCell();
    }

    private TileRowPlan buildPlan(int columns) {
        RXTileView<T> control = getSkinnable();
        RowPlanKey key = new RowPlanKey(rowPlanRevision, control.isSectionHeadersVisible(), columns,
                snapSizeY(sectionHeaderHeightOrDefault(control)), viewport.slotHeight(), itemCount(),
                snapSizeY(gapOrZero(control.getSectionSpacing())));
        if (key.equals(primaryRowPlanKey)) {
            return primaryRowPlan;
        }
        if (key.equals(secondaryRowPlanKey)) {
            RowPlanKey oldPrimaryKey = primaryRowPlanKey;
            TileRowPlan oldPrimaryPlan = primaryRowPlan;
            primaryRowPlanKey = secondaryRowPlanKey;
            primaryRowPlan = secondaryRowPlan;
            secondaryRowPlanKey = oldPrimaryKey;
            secondaryRowPlan = oldPrimaryPlan;
            return primaryRowPlan;
        }
        TileRowPlan plan = new TileRowPlan(control.getSections(), control.isSectionHeadersVisible(), columns,
                key.headerHeight(), key.dataSlotHeight(), key.itemCount(), key.sectionSpacing());
        secondaryRowPlanKey = primaryRowPlanKey;
        secondaryRowPlan = primaryRowPlan;
        primaryRowPlanKey = key;
        primaryRowPlan = plan;
        return plan;
    }

    private int computeColumns(double availableWidth) {
        RXTileView<T> control = getSkinnable();
        double track = snapSizeX(prefTileWidthOrDefault(control));
        double gap = snapSpaceX(gapOrZero(control.getHgap()));
        if (!(availableWidth > 0.0) || !(track > 0.0)) {
            return 1;
        }
        int max = control.getMaxColumns();
        int limit = max > 0 ? Math.min(max, MAX_RESOLVED_COLUMNS) : MAX_RESOLVED_COLUMNS;
        // Capped while still a double: the ratio of a tiny tile can exceed any int.
        double fit = Math.floor((availableWidth + gap) / (track + gap));
        int columns = (int) Math.max(1.0, Math.min(fit, limit));
        // The division carries floating-point noise at a fractional render scale: a row
        // that exactly fits must keep its last column, and one a fraction of a pixel too
        // wide must still lose it. The candidate rows are summed like computePrefWidth.
        if (columns < limit && !PixelGrid.exceedsX(control, rowWidth(columns + 1, track, gap), availableWidth)) {
            columns++;
        } else if (columns > 1 && PixelGrid.exceedsX(control, rowWidth(columns, track, gap), availableWidth)) {
            columns--;
        }
        return columns;
    }

    // ==================== Visible range ====================

    private void updateVisibleRange() {
        RXTileView<T> control = getSkinnable();
        int firstIndex = viewport.getVisibleFirstIndex();
        int lastIndex = viewport.getVisibleLastIndex();
        if (firstIndex < 0 || lastIndex < 0) {
            setVisibleRangeIfChanged(control, RXTileView.VisibleRange.EMPTY);
            return;
        }
        // firstRow / lastRow are DATA-row indices (header rows excluded), distinct
        // from the visual rowCount which counts header rows too.
        setVisibleRangeIfChanged(control, new RXTileView.VisibleRange(firstIndex, lastIndex,
                viewport.getVisibleFirstRow(), viewport.getVisibleLastRow(),
                control.getActualColumnCount()));
    }

    private void setVisibleRangeIfChanged(RXTileView<T> control, RXTileView.VisibleRange range) {
        if (!range.equals(control.getVisibleRange())) {
            TileViewAccess.setVisibleRange(control, range);
        }
    }

    private void updateVisibleSection() {
        // The viewport reports the section at the top of the window (null when flat).
        TileViewAccess.setVisibleSection(getSkinnable(), viewport.getTopSection());
    }

    // ==================== Placeholder / :empty ====================

    private void updatePlaceholder() {
        RXTileView<T> control = getSkinnable();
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

    // ==================== Scrolling ====================

    private void consumePendingScroll() {
        RXTileView<T> control = getSkinnable();
        if (!TileViewAccess.hasPendingScroll(control)) {
            return;
        }
        int itemCount = itemCount();
        if (itemCount == 0) {
            TileViewAccess.clearPendingScroll(control);
            return;
        }
        int sectionIndex = TileViewAccess.pendingScrollSectionIndexOf(control);
        if (sectionIndex >= 0) {
            if (sectionIndex >= control.getSections().size()
                    || viewport.scrollToSectionIndex(sectionIndex, TileViewAccess.pendingScrollAlignmentOf(control))) {
                TileViewAccess.clearPendingScroll(control);
            }
            return;
        }
        int index = TileViewAccess.pendingScrollIndexOf(control);
        if (index >= 0) {
            int clamped = RXMath.clamp(index, 0, itemCount - 1);
            // Clear only when the request was actually applied. On a zero-height pass
            // scrollToIndex cannot compute geometry and returns false; keeping the
            // request armed lets the first sized pass honor it.
            if (viewport.scrollToIndex(clamped, TileViewAccess.pendingScrollAlignmentOf(control))) {
                TileViewAccess.clearPendingScroll(control);
            }
            return;
        }
        if (viewport.applyPendingScrollDelta(TileViewAccess.pendingScrollDeltaOf(control))) {
            TileViewAccess.clearPendingScroll(control);
        }
    }

    // ==================== Layout ====================

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren(double contentX, double contentY, double contentWidth, double contentHeight) {
        RXTileView<T> control = getSkinnable();
        double rightInset = Math.max(0.0, control.getWidth() - contentX - contentWidth);
        double bottomInset = Math.max(0.0, control.getHeight() - contentY - contentHeight);
        viewport.setChromeInsets(contentX, contentY, rightInset, bottomInset);
        // A listener of a published property may change the items, for example to load the
        // next page once the last item shows. The layout that change asks for is not taken
        // while this pass runs, so lay the content out again with the new items.
        for (int pass = 0; pass < MAX_CONTENT_LAYOUTS; pass++) {
            int revision = rowPlanRevision;
            layoutContent(contentX, contentY, contentWidth, contentHeight);
            if (rowPlanRevision == revision) {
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
        updateColumns(contentWidth, contentHeight);
        viewport.resizeRelocate(contentX, contentY, contentWidth, contentHeight);
        placeholderRegion.resizeRelocate(contentX, contentY, contentWidth, contentHeight);
        consumePendingScroll();
        // Force the viewport to realize cells now so the scroll request and the
        // published visible range reflect this pass, not the previous one.
        viewport.layout();
        updateVisibleRange();
        updateVisibleSection();
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        RXTileView<T> control = getSkinnable();
        // Snapped as computeColumns and the viewport snap them, so a view at its preferred
        // width shows its preferred columns at a fractional render scale too.
        double tileWidth = snapSizeX(prefTileWidthOrDefault(control));
        double gap = snapSpaceX(gapOrZero(control.getHgap()));
        double content = rowWidth(prefWidthColumns(control), tileWidth, gap);
        return leftInset + content
                + viewport.scrollBarBreadth() + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset,
                                       double bottomInset, double leftInset) {
        RXTileView<T> control = getSkinnable();
        double slot = prefTileHeightOrDefault(control) + gapOrZero(control.getVgap());
        return topInset + DEFAULT_VISIBLE_ROWS * slot + bottomInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinWidth(double height, double topInset, double rightInset,
                                     double bottomInset, double leftInset) {
        return leftInset + MIN_VIEWPORT_CONTENT_WIDTH + viewport.scrollBarBreadth() + rightInset;
    }

    private int prefWidthColumns(RXTileView<?> control) {
        return capColumns(control.getPrefColumns(), control.getMaxColumns());
    }

    private static int capColumns(int columns, int maxColumns) {
        int capped = Math.max(1, columns);
        if (maxColumns > 0 && capped > maxColumns) {
            capped = maxColumns;
        }
        return Math.min(capped, MAX_RESOLVED_COLUMNS);
    }

    private static double rowWidth(int columns, double tileWidth, double hgap) {
        return columns * tileWidth + (columns - 1) * hgap;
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
                        RXTileCell<T> cell = viewport.realizedCell(index);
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
            RXTileCell<T> cell = viewport.realizedCell(focused);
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

    // ==================== Selection model wiring ====================

    // Routes through the viewport; defined as a method so field initializers and
    // listeners can reference it before the viewport field is assigned.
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
        RXTileView<T> control = getSkinnable();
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

    // ==================== Anchor ====================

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

    // ==================== Preferred vertical column ====================

    private int preferredColumnForVerticalNavigation(int focus) {
        TileRowPlan.ItemPosition position = viewport.itemPositionOf(focus);
        if (!position.valid()) {
            clearPreferredColumn();
            return -1;
        }
        int planColumns = viewport.columnCount();
        if (preferredVerticalColumn < 0
                || preferredColumnDataRow != position.dataRow()
                || preferredColumnActualColumn != position.column()
                || preferredColumnPlanColumns != planColumns) {
            resetPreferredColumn(position.column(), position);
        }
        return preferredVerticalColumn;
    }

    private void resetPreferredColumnToItem(int index) {
        TileRowPlan.ItemPosition position = viewport.itemPositionOf(index);
        if (position.valid()) {
            resetPreferredColumn(position.column(), position);
        } else {
            clearPreferredColumn();
        }
    }

    private void preservePreferredColumnForItem(int index, int column) {
        TileRowPlan.ItemPosition position = viewport.itemPositionOf(index);
        if (position.valid()) {
            rememberPreferredColumn(column, position);
        } else {
            clearPreferredColumn();
        }
    }

    private void syncPreferredColumnWithFocusedCell() {
        int focus = focusModel.getFocusedIndex();
        if (focus < 0 || focus >= itemCount()) {
            clearPreferredColumn();
            return;
        }
        preferredColumnForVerticalNavigation(focus);
    }

    private void resetPreferredColumn(int preferredColumn, TileRowPlan.ItemPosition position) {
        rememberPreferredColumn(preferredColumn, position);
    }

    private void rememberPreferredColumn(int preferredColumn, TileRowPlan.ItemPosition position) {
        preferredVerticalColumn = preferredColumn;
        preferredColumnDataRow = position.dataRow();
        preferredColumnActualColumn = position.column();
        preferredColumnPlanColumns = viewport.columnCount();
    }

    private void clearPreferredColumn() {
        preferredVerticalColumn = -1;
        preferredColumnDataRow = -1;
        preferredColumnActualColumn = -1;
        preferredColumnPlanColumns = -1;
    }

    // ==================== Keyboard ====================

    private void onKeyPressed(KeyEvent event) {
        if (event.getCode() == KeyCode.ESCAPE && (marqueeArmed || marqueeActive)) {
            finishMarquee();
            event.consume();
            return;
        }
        RXTileView<T> control = getSkinnable();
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
            case HOME -> consume(event, () -> moveToAndResetPreferredColumn(0, shift, shortcut));
            case END -> consume(event, () -> moveToAndResetPreferredColumn(itemCount - 1, shift, shortcut));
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
            default -> { }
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
            // No focus yet: the first arrow lands on the leading / trailing item.
            target = delta > 0 ? 0 : itemCount - 1;
        } else {
            target = clampIndex(focus + delta, itemCount);
            if (target == focus) {
                return;
            }
        }
        moveToAndResetPreferredColumn(target, shift, shortcut);
    }

    private void verticalArrow(int focus, int direction, boolean shift, boolean shortcut) {
        int itemCount = itemCount();
        int target;
        if (focus < 0) {
            target = direction > 0 ? 0 : itemCount - 1;
            moveToAndResetPreferredColumn(target, shift, shortcut);
        } else {
            int preferredColumn = preferredColumnForVerticalNavigation(focus);
            target = viewport.verticalNeighborOf(focus, direction, preferredColumn);
            if (target < 0) {
                return;
            }
            moveTo(target, shift, shortcut);
            preservePreferredColumnForItem(target, preferredColumn);
        }
    }

    // PageUp/Down follow ListView's "sink then page": the first press moves the focus
    // to the item at the viewport's bottom (PageDown) / top (PageUp) visible data row,
    // keeping the current column and without scrolling; only once the focus already
    // sits on that edge does a press page by a viewport-height of rows. Walking
    // verticalNeighborOf keeps the column and honors section boundaries / short rows,
    // so the focus advances along visible rows instead of leaping a page off-screen.
    private void page(int direction, boolean shift, boolean shortcut) {
        int itemCount = itemCount();
        int focus = focusModel.getFocusedIndex();
        if (focus < 0) {
            moveToAndResetPreferredColumn(direction > 0 ? 0 : itemCount - 1, shift, shortcut);
            return;
        }
        int preferredColumn = preferredColumnForVerticalNavigation(focus);
        int rows = pageRowsToTravel(focus, direction);
        int target = focus;
        for (int i = 0; i < rows; i++) {
            int next = viewport.verticalNeighborOf(target, direction, preferredColumn);
            if (next < 0) {
                break;
            }
            target = next;
        }
        if (target == focus) {
            return;
        }
        moveTo(target, shift, shortcut);
        preservePreferredColumnForItem(target, preferredColumn);
    }

    // The number of data rows a single PageUp/Down travels: enough to reach the current
    // viewport edge ("sink"), or a viewport-height of rows when the focus already sits
    // on that edge ("page", overlapping one row like ListView).
    private int pageRowsToTravel(int focus, int direction) {
        RXTileView.VisibleRange range = getSkinnable().getVisibleRange();
        int visibleRows = range.isEmpty() ? 1 : Math.max(1, range.lastRow() - range.firstRow() + 1);
        int pageStep = Math.max(1, visibleRows - 1);
        TileRowPlan.ItemPosition position = viewport.itemPositionOf(focus);
        if (!position.valid() || range.isEmpty()) {
            return pageStep;
        }
        int focusRow = position.dataRow();
        if (direction > 0) {
            int bottom = range.lastRow();
            return focusRow < bottom ? bottom - focusRow : pageStep;
        }
        int top = range.firstRow();
        return focusRow > top ? focusRow - top : pageStep;
    }

    private void moveToAndResetPreferredColumn(int target, boolean shift, boolean shortcut) {
        moveTo(target, shift, shortcut);
        resetPreferredColumnToItem(target);
    }

    // Navigation works on item indices, never visual rows, so it naturally skips
    // section-header rows (a header occupies a visual row but no item index).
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
        RXTileView<T> control = getSkinnable();
        if (index < 0 || index >= itemCount()) {
            return;
        }
        T item = control.getItems().get(index);
        control.fireEvent(new RXTileViewActionEvent<>(control, item, index));
    }

    // ==================== Mouse ====================

    private void onMousePressed(MouseEvent event) {
        // A secondary press made while the primary button is held belongs to that gesture.
        boolean secondary = event.getButton() == MouseButton.SECONDARY && !event.isPrimaryButtonDown();
        if (event.getButton() != MouseButton.PRIMARY && !secondary) {
            return;
        }
        RXTileView<T> control = getSkinnable();
        if (control.isFocusTraversable()) {
            control.requestFocus();
        }
        MultipleSelectionModel<T> sm = control.getSelectionModel();
        RXTileCell<T> cell = viewport.cellAt(event.getTarget());
        // As in ListView, a secondary press on a selected tile keeps the selection, so a
        // context menu acts on all of it; on any other tile it is a plain press. Off the
        // tiles it starts no marquee.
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
        resetPreferredColumnToItem(index);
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
            RXTileCell<T> cell = viewport.cellAt(event.getTarget());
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

    private boolean canStartMarquee(MouseEvent event, MultipleSelectionModel<T> selectionModel, Point2D point) {
        return selectionModel.getSelectionMode() == SelectionMode.MULTIPLE
                && itemCount() > 0
                && !hasModifier(event)
                && isMarqueeStartTarget(event.getTarget(), point);
    }

    private boolean isMarqueeStartTarget(EventTarget target, Point2D point) {
        if (viewport.cellAt(target) != null
                || targetIsInside(target, RXTileSectionHeaderCell.class)
                || targetIsInside(target, ScrollBar.class)) {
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
            resetPreferredColumnToItem(lead);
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
        updateVisibleRange();
        updateVisibleSection();
        updateMarqueeSelection();
    }

    private double marqueeAutoScrollDelta() {
        double height = viewport.getHeight();
        if (height <= 0.0) {
            return 0.0;
        }
        double distance;
        if (marqueeLastY < MARQUEE_AUTO_SCROLL_EDGE) {
            distance = MARQUEE_AUTO_SCROLL_EDGE - marqueeLastY;
            return -marqueeAutoScrollStep(distance);
        }
        if (marqueeLastY > height - MARQUEE_AUTO_SCROLL_EDGE) {
            distance = marqueeLastY - (height - MARQUEE_AUTO_SCROLL_EDGE);
            return marqueeAutoScrollStep(distance);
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
        RXTileView<T> control = getSkinnable();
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
        return event.isShiftDown()
                || event.isShortcutDown()
                || event.isControlDown()
                || event.isAltDown()
                || event.isMetaDown();
    }

    private static int clampIndex(int index, int itemCount) {
        if (index < 0) {
            return 0;
        }
        if (index >= itemCount) {
            return itemCount - 1;
        }
        return index;
    }

    // ==================== Shared helpers ====================

    private int itemCount() {
        ObservableList<T> items = getSkinnable().getItems();
        return items == null ? 0 : items.size();
    }

    static double prefTileWidthOrDefault(RXTileView<?> control) {
        return finitePositiveOrDefault(control.getPrefTileWidth(), RXTileView.DEFAULT_PREF_TILE_WIDTH);
    }

    static double prefTileHeightOrDefault(RXTileView<?> control) {
        return finitePositiveOrDefault(control.getPrefTileHeight(), RXTileView.DEFAULT_PREF_TILE_HEIGHT);
    }

    static double sectionHeaderHeightOrDefault(RXTileView<?> control) {
        return finitePositiveOrDefault(control.getSectionHeaderHeight(), RXTileView.DEFAULT_SECTION_HEADER_HEIGHT);
    }

    static double gapOrZero(double value) {
        return Double.isFinite(value) && value > 0.0 ? value : 0.0;
    }

    static double finitePositiveOrDefault(double value, double fallback) {
        return Double.isFinite(value) && value > 0.0 ? value : fallback;
    }

    static RXItemsJustify justifyOrDefault(RXItemsJustify justify) {
        return justify == null ? RXTileView.DEFAULT_ITEMS_JUSTIFY : justify;
    }
}
