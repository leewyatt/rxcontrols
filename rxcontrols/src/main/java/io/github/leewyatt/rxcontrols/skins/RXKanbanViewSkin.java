package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXItemsJustify;
import io.github.leewyatt.rxcontrols.RXKanbanCardCell;
import io.github.leewyatt.rxcontrols.RXKanbanColumn;
import io.github.leewyatt.rxcontrols.RXKanbanView;
import io.github.leewyatt.rxcontrols.RXSmoothScrollOptions;
import io.github.leewyatt.rxcontrols.RXScrollAlignment;
import io.github.leewyatt.rxcontrols.RXScrollAxis;
import io.github.leewyatt.rxcontrols.RXScrollBoundaryPolicy;
import io.github.leewyatt.rxcontrols.event.RXKanbanCardActionEvent;
import io.github.leewyatt.rxcontrols.internal.PixelGrid;
import io.github.leewyatt.rxcontrols.internal.RenderScaleWatch;
import io.github.leewyatt.rxcontrols.internal.smooth.SmoothScrollEngine;
import io.github.leewyatt.rxcontrols.internal.smooth.SmoothScrollable;
import io.github.leewyatt.rxcontrols.utils.RXMath;
import javafx.animation.Interpolator;
import javafx.beans.value.ChangeListener;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.WeakListChangeListener;
import javafx.event.EventTarget;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Orientation;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ScrollBar;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Default skin for {@link RXKanbanView}. It orchestrates the row of columns, the
 * board-level horizontal scrolling, the board placeholder, the drag overlay and the
 * board-level selection and focus.
 *
 * <p>Each {@code .column} virtualizes its cards with its own vertical scrolling. The
 * columns are laid out left to right inside the clipped {@code .columns} host, sized
 * from {@code prefColumnWidth}, {@code minColumnWidth}, {@code maxColumnWidth} and
 * {@code columnsJustify}; horizontal overflow is scrolled with a board-level
 * horizontal {@link ScrollBar}.
 *
 * @param <T> the card type
 */
public class RXKanbanViewSkin<T> extends RXSkinBase<RXKanbanView<T>> {

    // Cards per column a board shows at its preferred height, when it is given no
    // height of its own (a VBox without vgrow, a ScrollPane).
    private static final int DEFAULT_VISIBLE_CARD_COUNT = 4;

    private static final double SCROLL_BAR_SYNC_EPSILON = 1.0e-4;

    private final Pane columns = new Pane();
    private final Rectangle columnsClip = new Rectangle();
    private final StackPane placeholderRegion = new StackPane();
    private final ScrollBar hbar = new ScrollBar();

    private final List<KanbanColumnBox<T>> boxes = new ArrayList<>();
    private final KanbanCardDragSupport<T> dragSupport;
    private final SmoothScrollEngine boardSmoothScrollEngine =
            new SmoothScrollEngine(new BoardSmoothScrollable());

    private double boardScrollX;
    private double cachedMaxBoardScrollX;
    private boolean adjustingHbar;

    // Column geometry captured on the last layout pass, so keyboard navigation can
    // scroll a column into horizontal view without recomputing the whole layout.
    // Per-column because hidden columns collapse to zero width, shown ones to full.
    private double[] cachedColumnX = new double[0];
    private double[] cachedColumnW = new double[0];
    private double cachedBoardWidth;

    // Leading offset and inter-column gap the last layout pass resolved from
    // columnsJustify (spare width may push the block right or widen the gaps). The
    // reorder-gap layout reuses them so the make-way slot stays aligned with the rest.
    private double layoutColumnStartX;
    private double layoutColumnGap;

    // Column reorder: FLIP the boxes from their pre-reorder visual x to the new layout
    // x. Populated by the column drag support on commit, consumed by the next layout.
    private final Map<KanbanColumnBox<T>, Double> pendingColumnFlipFromX = new IdentityHashMap<>();
    private final ViewportReorderAnimator columnAnimator = new ViewportReorderAnimator(this::animationEnabled);
    private final KanbanColumnDragSupport<T> columnDragSupport;

    // Live make-way preview while a column header is being dragged: the dragged column
    // floats at the pointer while the others open a column-wide gap at the hover index.
    // -1 when no column drag is in progress.
    private int reorderDraggedIndex = -1;
    private int reorderPreviewIndex = -1;

    private final ListChangeListener<RXKanbanColumn<T>> columnsListListener = change -> reconcileColumns();
    private final WeakListChangeListener<RXKanbanColumn<T>> weakColumnsListListener =
            new WeakListChangeListener<>(columnsListListener);
    private ObservableList<RXKanbanColumn<T>> observedColumns;

    /**
     * Creates the skin.
     *
     * @param control the kanban view
     */
    public RXKanbanViewSkin(RXKanbanView<T> control) {
        super(control);
        columns.getStyleClass().add("columns");
        columns.setManaged(false);
        columns.setClip(columnsClip);
        placeholderRegion.getStyleClass().add("placeholder");
        placeholderRegion.setManaged(false);
        placeholderRegion.setVisible(false);
        hbar.setOrientation(Orientation.HORIZONTAL);
        hbar.setManaged(false);
        hbar.setVisible(false);
        hbar.setMin(0.0);
        dragSupport = new KanbanCardDragSupport<>(this, control);
        columnDragSupport = new KanbanColumnDragSupport<>(this, control);
        // The drag overlay sits above every column (and their clips) so the ghost is
        // never clipped by a column.
        getChildren().addAll(columns, placeholderRegion, hbar, dragSupport.getOverlay());

        disposer.registerListener(hbar.valueProperty(), this::onHbarValue);

        attachColumns(control.getColumns());
        disposer.registerListener(control.columnsProperty(), this::onColumnsPropertyChanged);
        disposer.registerListener(control.placeholderProperty(), this::onPlaceholderChanged);
        disposer.registerListener(control.columnHeaderFactoryProperty(), this::onHeaderFactoryChanged);
        disposer.registerListener(control.columnFooterFactoryProperty(), this::onFooterFactoryChanged);
        disposer.registerListener(control.emptyColumnPlaceholderFactoryProperty(), this::onPlaceholderFactoryChanged);
        disposer.registerListener(control.cardCellFactoryProperty(), this::onCardCellFactoryChanged);
        disposer.registerListener(control.converterProperty(), this::onConverterChanged);
        disposer.registerListener(control.prefColumnWidthProperty(), this::requestLayout);
        disposer.registerListener(control.minColumnWidthProperty(), this::requestLayout);
        disposer.registerListener(control.maxColumnWidthProperty(), this::requestLayout);
        disposer.registerListener(control.columnsJustifyProperty(), this::requestLayout);
        disposer.registerListener(control.columnSpacingProperty(), this::requestLayout);
        disposer.registerListener(control.prefCardHeightProperty(), this::onCardMetricsChanged);
        disposer.registerListener(control.cardSpacingProperty(), this::onCardMetricsChanged);
        disposer.registerListener(control.columnContentPaddingProperty(), this::onColumnContentPaddingChanged);
        disposer.registerListener(control.animatedProperty(), this::onAnimationSettingsChanged);
        disposer.registerListener(control.animationDurationProperty(), this::onAnimationSettingsChanged);
        disposer.registerListener(control.smoothScrollingProperty(), this::stopSmoothScrolling);
        disposer.registerListener(control.smoothScrollModeProperty(), this::resetSmoothScrolling);
        // The cards show the selection and focus however they change: by the user, by the
        // application through select / focus, or by following their card.
        ChangeListener<Object> cellStateListener = (obs, oldValue, newValue) -> refreshCellStates();
        disposer.registerListener(control.selectedColumnProperty(), cellStateListener);
        disposer.registerListener(control.selectedCardIndexProperty(), cellStateListener);
        disposer.registerListener(control.focusedColumnProperty(), cellStateListener);
        disposer.registerListener(control.focusedCardIndexProperty(), cellStateListener);
        disposer.registerEventFilter(control, ScrollEvent.SCROLL, this::onBoardScrollFilter);
        // The columns hold their own scrolls still on a press; this holds the board's.
        disposer.registerEventFilter(control, MouseEvent.MOUSE_PRESSED, event -> boardSmoothScrollEngine.holdStill());
        disposer.registerEventHandler(control, ScrollEvent.SCROLL, this::onBoardScroll);
        disposer.registerEventHandler(control, MouseEvent.MOUSE_PRESSED, this::onMousePressed);
        disposer.registerEventHandler(control, MouseEvent.MOUSE_PRESSED, dragSupport::onMousePressed);
        disposer.registerEventHandler(control, MouseEvent.MOUSE_PRESSED, columnDragSupport::onMousePressed);
        disposer.registerEventHandler(control, MouseEvent.MOUSE_DRAGGED, dragSupport::onMouseDragged);
        disposer.registerEventHandler(control, MouseEvent.MOUSE_DRAGGED, columnDragSupport::onMouseDragged);
        disposer.registerEventHandler(control, MouseEvent.MOUSE_RELEASED, dragSupport::onMouseReleased);
        disposer.registerEventHandler(control, MouseEvent.MOUSE_RELEASED, columnDragSupport::onMouseReleased);
        disposer.registerEventHandler(control, MouseEvent.MOUSE_CLICKED, this::onMouseClicked);
        disposer.registerEventHandler(control, KeyEvent.KEY_PRESSED, this::onKeyPressed);
        disposer.registerDisposeTask(this::detachColumns);
        // Region lays nothing out when the render scale changes: the scroll bars would keep
        // the breadth they measured at the old one, and the columns its pixel grid.
        RenderScaleWatch scaleWatch = new RenderScaleWatch(control, this::onRenderScaleChanged);
        disposer.registerDisposeTask(scaleWatch::dispose);

        onPlaceholderChanged();
        reconcileColumns();
    }

    private void requestLayout() {
        getSkinnable().requestLayout();
    }

    // The row stride (cardHeight + cardSpacing) is consumed inside each column viewport's
    // layoutChildren, which the pulse skips while the viewport's own size is unchanged.
    // Dirty every viewport explicitly so a stride change takes effect immediately, rather
    // than waiting for another property (e.g. column width) to resize the boxes.
    private void onCardMetricsChanged() {
        for (KanbanColumnBox<T> box : boxes) {
            box.getViewport().requestLayout();
        }
        getSkinnable().requestLayout();
    }

    // Cards take their converter text when a column viewport binds them in its layout pass,
    // which the pulse skips while the viewport's size is unchanged.
    private void onConverterChanged() {
        for (KanbanColumnBox<T> box : boxes) {
            box.getViewport().requestLayout();
        }
    }

    // The content area is placed by each column box's layoutChildren, which the pulse skips
    // while the box's own size is unchanged; dirty every box so the new padding applies.
    private void onColumnContentPaddingChanged() {
        for (KanbanColumnBox<T> box : boxes) {
            box.requestLayout();
        }
        getSkinnable().requestLayout();
    }

    // A column box and its viewport are skipped by the pulse while their own size does
    // not change, so each is asked to lay out again along with the board.
    private void onRenderScaleChanged() {
        VirtualViewportBase.requestLayoutBranch(hbar);
        for (KanbanColumnBox<T> box : boxes) {
            box.getViewport().remeasureScrollBar();
            box.getViewport().requestLayout();
            box.requestLayout();
        }
        getSkinnable().requestLayout();
    }

    // ==================== Sizing helpers ====================

    static double prefCardHeightOrDefault(RXKanbanView<?> control) {
        return finitePositiveOrDefault(control.getPrefCardHeight(), RXKanbanView.DEFAULT_PREF_CARD_HEIGHT);
    }

    static double cardSpacingOrDefault(RXKanbanView<?> control) {
        double value = control.getCardSpacing();
        return Double.isFinite(value) ? Math.max(0.0, value) : RXKanbanView.DEFAULT_CARD_SPACING;
    }

    static Insets columnContentPaddingOrDefault(RXKanbanView<?> control) {
        Insets value = control.getColumnContentPadding();
        if (value == null) {
            return RXKanbanView.DEFAULT_COLUMN_CONTENT_PADDING;
        }
        // Runs on every column layout pass (scroll, drag, hide animation): reuse a valid
        // value instead of allocating a sanitized copy.
        if (isFiniteNonNegative(value.getTop()) && isFiniteNonNegative(value.getRight())
                && isFiniteNonNegative(value.getBottom()) && isFiniteNonNegative(value.getLeft())) {
            return value;
        }
        return new Insets(finiteNonNegative(value.getTop()), finiteNonNegative(value.getRight()),
                finiteNonNegative(value.getBottom()), finiteNonNegative(value.getLeft()));
    }

    private static boolean isFiniteNonNegative(double value) {
        return Double.isFinite(value) && value >= 0.0;
    }

    private static double finiteNonNegative(double value) {
        return Double.isFinite(value) ? Math.max(0.0, value) : 0.0;
    }

    static double prefColumnWidthOrDefault(RXKanbanView<?> control) {
        return finitePositiveOrDefault(control.getPrefColumnWidth(), RXKanbanView.DEFAULT_PREF_COLUMN_WIDTH);
    }

    static double columnSpacingOrDefault(RXKanbanView<?> control) {
        double value = control.getColumnSpacing();
        return Double.isFinite(value) ? Math.max(0.0, value) : RXKanbanView.DEFAULT_COLUMN_SPACING;
    }

    static RXItemsJustify justifyOrDefault(RXKanbanView<?> control) {
        RXItemsJustify value = control.getColumnsJustify();
        return value != null ? value : RXKanbanView.DEFAULT_COLUMNS_JUSTIFY;
    }

    // Shrink floor: a negative value (USE_COMPUTED_SIZE) or a non-finite value disables
    // shrinking (floor == pref); 0 is a real floor (shrink to nothing). Never above pref,
    // since min is a lower bound.
    static double minColumnWidthOrPref(RXKanbanView<?> control, double pref) {
        double value = control.getMinColumnWidth();
        if (!Double.isFinite(value) || value < 0.0) {
            return pref;
        }
        return Math.min(value, pref);
    }

    // STRETCH growth cap: a negative value (USE_COMPUTED_SIZE) or a non-finite value means
    // unbounded (returned as 0 — the caller's "no cap" sentinel); otherwise the cap, never
    // below prefColumnWidth (a smaller cap is degenerate).
    static double maxColumnWidthOrUnbounded(RXKanbanView<?> control, double pref) {
        double value = control.getMaxColumnWidth();
        if (!Double.isFinite(value) || value < 0.0) {
            return 0.0;
        }
        return Math.max(value, pref);
    }

    private static double finitePositiveOrDefault(double value, double fallback) {
        return Double.isFinite(value) && value > 0.0 ? value : fallback;
    }

    // ==================== Columns wiring ====================

    private void onColumnsPropertyChanged() {
        detachColumns();
        attachColumns(getSkinnable().getColumns());
        reconcileColumns();
    }

    private void attachColumns(ObservableList<RXKanbanColumn<T>> modelColumns) {
        observedColumns = modelColumns;
        if (modelColumns != null) {
            modelColumns.addListener(weakColumnsListListener);
        }
    }

    private void detachColumns() {
        if (observedColumns != null) {
            observedColumns.removeListener(weakColumnsListListener);
            observedColumns = null;
        }
    }

    private void reconcileColumns() {
        Map<RXKanbanColumn<T>, KanbanColumnBox<T>> existing = new IdentityHashMap<>();
        for (KanbanColumnBox<T> box : boxes) {
            existing.put(box.getColumn(), box);
        }
        List<KanbanColumnBox<T>> rebuilt = new ArrayList<>();
        ObservableList<RXKanbanColumn<T>> modelColumns = getSkinnable().getColumns();
        if (modelColumns != null) {
            for (RXKanbanColumn<T> column : modelColumns) {
                KanbanColumnBox<T> box = existing.remove(column);
                if (box == null) {
                    box = new KanbanColumnBox<>(getSkinnable(), column);
                }
                rebuilt.add(box);
            }
        }
        for (KanbanColumnBox<T> stale : existing.values()) {
            stale.dispose();
        }
        boxes.clear();
        boxes.addAll(rebuilt);
        for (KanbanColumnBox<T> box : rebuilt) {
            box.setCardsChangeHandler(change -> onCardsChanged(box.getColumn(), change));
            box.setBoardRelayout(this::requestLayout);
        }
        columns.getChildren().setAll(rebuilt);
        reconcileSelectionFocus();
        updatePlaceholderVisibility();
        getSkinnable().requestLayout();
    }

    private void onHeaderFactoryChanged() {
        for (KanbanColumnBox<T> box : boxes) {
            box.rebuildHeader();
        }
        getSkinnable().requestLayout();
    }

    private void onFooterFactoryChanged() {
        for (KanbanColumnBox<T> box : boxes) {
            box.rebuildFooter();
        }
        getSkinnable().requestLayout();
    }

    private void onPlaceholderFactoryChanged() {
        for (KanbanColumnBox<T> box : boxes) {
            box.rebuildPlaceholder();
        }
        getSkinnable().requestLayout();
    }

    private void onCardCellFactoryChanged() {
        for (KanbanColumnBox<T> box : boxes) {
            box.rebuildCells();
        }
    }

    // ==================== Placeholder ====================

    private void onPlaceholderChanged() {
        Node placeholder = getSkinnable().getPlaceholder();
        if (placeholder == null) {
            placeholderRegion.getChildren().clear();
        } else if (placeholderRegion.getChildren().size() != 1 || placeholderRegion.getChildren().get(0) != placeholder) {
            placeholderRegion.getChildren().setAll(placeholder);
        }
        updatePlaceholderVisibility();
    }

    private boolean isBoardEmpty() {
        return boxes.isEmpty();
    }

    private void updatePlaceholderVisibility() {
        boolean showPlaceholder = isBoardEmpty() && getSkinnable().getPlaceholder() != null;
        placeholderRegion.setVisible(showPlaceholder);
        columns.setVisible(!isBoardEmpty());
    }

    // ==================== Horizontal scroll ====================

    private void onHbarValue() {
        if (adjustingHbar) {
            return;
        }
        stopBoardSmoothScrolling();
        setBoardScrollX(hbar.getValue());
    }

    private void onBoardScrollFilter(ScrollEvent event) {
        if (event.isShiftDown()) {
            onBoardScroll(event);
        }
    }

    private void onBoardScroll(ScrollEvent event) {
        if (event.isConsumed()) {
            return;
        }
        RXKanbanView<T> control = getSkinnable();
        // A touch drag follows the finger; only wheel and trackpad distances are scaled.
        double multiplier = event.isDirect() ? 1.0 : control.getWheelMultiplier();
        boolean consume = boardSmoothScrollEngine.handleScroll(event, RXScrollAxis.HORIZONTAL,
                RXSmoothScrollOptions.DEFAULT_DURATION, RXSmoothScrollOptions.DEFAULT_INTERPOLATOR,
                multiplier, control.getSmoothScrollMode(),
                RXScrollBoundaryPolicy.CHAIN, true, false,
                control.isSmoothScrolling() && !event.isDirect(), true);
        if (consume) {
            event.consume();
        }
    }

    private boolean setBoardScrollX(double value) {
        double target = RXMath.clamp(value, 0.0, cachedMaxBoardScrollX);
        if (target != boardScrollX) {
            boardScrollX = target;
            getSkinnable().requestLayout();
            return true;
        }
        return false;
    }

    private void stopBoardSmoothScrolling() {
        boardSmoothScrollEngine.stop();
    }

    private void stopSmoothScrolling() {
        stopBoardSmoothScrolling();
        for (KanbanColumnBox<T> box : boxes) {
            box.getViewport().stopSmoothScrolling();
        }
    }

    private void resetSmoothScrolling() {
        boardSmoothScrollEngine.stop();
        boardSmoothScrollEngine.snapToCurrentOffsets();
        for (KanbanColumnBox<T> box : boxes) {
            box.getViewport().resetSmoothScrolling();
        }
    }

    private final class BoardSmoothScrollable implements SmoothScrollable {

        /** {@inheritDoc} */
        @Override
        public Node eventNode() {
            return getSkinnable();
        }

        /** {@inheritDoc} */
        @Override
        public double getOffsetX() {
            return boardScrollX;
        }

        /** {@inheritDoc} */
        @Override
        public double getOffsetY() {
            return 0.0;
        }

        /** {@inheritDoc} */
        @Override
        public void setOffsetX(double value, boolean smoothFrame) {
            setBoardScrollX(value);
        }

        /** {@inheritDoc} */
        @Override
        public void setOffsetY(double value, boolean smoothFrame) {
        }

        /** {@inheritDoc} */
        @Override
        public double getMaxOffsetX() {
            return cachedMaxBoardScrollX;
        }

        /** {@inheritDoc} */
        @Override
        public double getMaxOffsetY() {
            return 0.0;
        }

        /** {@inheritDoc} */
        @Override
        public double getViewportWidth() {
            return cachedBoardWidth;
        }

        /** {@inheritDoc} */
        @Override
        public double getViewportHeight() {
            return getSkinnable().getHeight();
        }

        /** {@inheritDoc} */
        @Override
        public double getHorizontalUnitIncrement() {
            return Math.max(1.0, snapSizeX(prefColumnWidthOrDefault(getSkinnable())
                    + columnSpacingOrDefault(getSkinnable())));
        }

        /** {@inheritDoc} */
        @Override
        public double getVerticalUnitIncrement() {
            return getHorizontalUnitIncrement();
        }

        /** {@inheritDoc} */
        @Override
        public boolean isHorizontalWritable() {
            return cachedMaxBoardScrollX > 0.0;
        }

        /** {@inheritDoc} */
        @Override
        public boolean isVerticalWritable() {
            return false;
        }
    }

    // ==================== Selection / focus ====================

    private void onMousePressed(MouseEvent event) {
        // A secondary press made while the primary button is held belongs to that gesture.
        boolean secondary = event.getButton() == MouseButton.SECONDARY && !event.isPrimaryButtonDown();
        if (event.getButton() != MouseButton.PRIMARY && !secondary) {
            return;
        }
        RXKanbanView<T> control = getSkinnable();
        if (control.isFocusTraversable()) {
            control.requestFocus();
        }
        RXKanbanCardCell<T> cell = cardCellAt(event.getTarget());
        if (cell == null) {
            return;
        }
        // As in ListView, a secondary press on the selected card keeps the selection and
        // focus, so a context menu acts on it; on any other card it is a plain press.
        if (secondary && control.getSelectedColumn() == cell.getColumn()
                && control.getSelectedCardIndex() == cell.getIndex()) {
            return;
        }
        selectAndFocus(cell.getColumn(), cell.getIndex());
    }

    private void onMouseClicked(MouseEvent event) {
        if (event.getButton() == MouseButton.PRIMARY && event.getClickCount() == 2) {
            RXKanbanCardCell<T> cell = cardCellAt(event.getTarget());
            if (cell != null) {
                fireCardAction(cell.getColumn(), cell.getIndex());
            }
        }
    }

    private void onKeyPressed(KeyEvent event) {
        RXKanbanView<T> control = getSkinnable();
        boolean handled = true;
        switch (event.getCode()) {
            case UP -> moveFocusInColumn(-1);
            case DOWN -> moveFocusInColumn(1);
            // The arrows follow what the user sees: right-to-left mirrors the columns.
            case LEFT -> moveFocusToAdjacentColumn(isRightToLeft() ? 1 : -1);
            case RIGHT -> moveFocusToAdjacentColumn(isRightToLeft() ? -1 : 1);
            case HOME -> focusEdgeOfColumn(true);
            case END -> focusEdgeOfColumn(false);
            case PAGE_UP -> pageFocus(-1);
            case PAGE_DOWN -> pageFocus(1);
            case ENTER -> fireCardAction(control.getFocusedColumn(), control.getFocusedCardIndex());
            case SPACE -> selectFocused();
            case ESCAPE -> {
                if (dragSupport.isDragging()) {
                    dragSupport.cancel();
                } else if (columnDragSupport.isDragging()) {
                    columnDragSupport.cancel();
                } else {
                    handled = false;
                }
            }
            default -> handled = false;
        }
        if (handled) {
            event.consume();
        }
    }

    private boolean isRightToLeft() {
        return getSkinnable().getEffectiveNodeOrientation() == NodeOrientation.RIGHT_TO_LEFT;
    }

    private void selectAndFocus(RXKanbanColumn<T> column, int index) {
        getSkinnable().select(column, index);
        getSkinnable().focus(column, index);
    }

    private void selectFocused() {
        RXKanbanView<T> control = getSkinnable();
        RXKanbanColumn<T> column = control.getFocusedColumn();
        if (column == null || !column.isVisible()) {
            return;
        }
        control.select(column, control.getFocusedCardIndex());
    }

    private void moveFocusInColumn(int delta) {
        RXKanbanView<T> control = getSkinnable();
        RXKanbanColumn<T> column = control.getFocusedColumn();
        if (column == null || !column.isVisible()) {
            // No focus, or the focused column was hidden after it was focused: recover onto
            // a visible column instead of moving focus within an invisible one.
            focusFirstAvailable();
            return;
        }
        int size = column.getCards().size();
        if (size == 0) {
            return;
        }
        int idx = control.getFocusedCardIndex();
        int newIdx = idx < 0 ? (delta > 0 ? 0 : size - 1) : RXMath.clamp(idx + delta, 0, size - 1);
        control.focus(column, newIdx);
        scrollFocusedIntoView();
    }

    private void focusEdgeOfColumn(boolean first) {
        RXKanbanView<T> control = getSkinnable();
        RXKanbanColumn<T> column = control.getFocusedColumn();
        if (column == null || !column.isVisible()) {
            focusFirstAvailable();
            return;
        }
        int size = column.getCards().size();
        if (size == 0) {
            return;
        }
        control.focus(column, first ? 0 : size - 1);
        scrollFocusedIntoView();
    }

    private void pageFocus(int direction) {
        RXKanbanView<T> control = getSkinnable();
        KanbanColumnBox<T> box = boxFor(control.getFocusedColumn());
        if (box == null) {
            focusFirstAvailable();
            return;
        }
        KanbanColumnViewport<T> viewport = box.getViewport();
        double stride = viewport.rowStride();
        int page = stride > 0.0 ? Math.max(1, (int) Math.floor(viewport.getHeight() / stride)) : 1;
        moveFocusInColumn(direction * page);
    }

    private void moveFocusToAdjacentColumn(int direction) {
        RXKanbanView<T> control = getSkinnable();
        ObservableList<RXKanbanColumn<T>> modelColumns = control.getColumns();
        if (modelColumns == null || modelColumns.isEmpty()) {
            return;
        }
        RXKanbanColumn<T> column = control.getFocusedColumn();
        int columnIndex = column == null ? -1 : modelColumns.indexOf(column);
        if (columnIndex < 0) {
            focusFirstAvailable();
            return;
        }
        int targetIndex = columnIndex + direction;
        while (targetIndex >= 0 && targetIndex < modelColumns.size() && !modelColumns.get(targetIndex).isVisible()) {
            // Skip hidden columns: they have no on-board presence, so focus jumps over them.
            targetIndex += direction;
        }
        if (targetIndex < 0 || targetIndex >= modelColumns.size()) {
            return;
        }
        RXKanbanColumn<T> target = modelColumns.get(targetIndex);
        int size = target.getCards().size();
        int newIdx = size == 0 ? -1 : RXMath.clamp(control.getFocusedCardIndex(), 0, size - 1);
        control.focus(target, newIdx);
        scrollFocusedIntoView();
        scrollColumnIntoView(targetIndex);
    }

    private void focusFirstAvailable() {
        RXKanbanView<T> control = getSkinnable();
        ObservableList<RXKanbanColumn<T>> modelColumns = control.getColumns();
        if (modelColumns == null || modelColumns.isEmpty()) {
            return;
        }
        RXKanbanColumn<T> firstVisible = null;
        for (RXKanbanColumn<T> column : modelColumns) {
            if (!column.isVisible()) {
                continue;
            }
            if (firstVisible == null) {
                firstVisible = column;
            }
            if (!column.getCards().isEmpty()) {
                control.focus(column, 0);
                scrollFocusedIntoView();
                return;
            }
        }
        if (firstVisible != null) {
            control.focus(firstVisible, -1);
        }
    }

    private void fireCardAction(RXKanbanColumn<T> column, int index) {
        if (column == null || !column.isVisible() || index < 0 || index >= column.getCards().size()) {
            return;
        }
        T card = column.getCards().get(index);
        getSkinnable().fireEvent(new RXKanbanCardActionEvent<>(getSkinnable(), column, card, index));
    }

    // As in ListView, the selection and the focus stay on their card when cards are added,
    // removed or reordered in its column; a removed card hands them to the card before it
    // (the first card when it was first). A replace that puts the same card back (setAll with
    // the cards in a new order) follows it to its new index; a card replaced by another
    // keeps the index.
    private void onCardsChanged(RXKanbanColumn<T> column, ListChangeListener.Change<? extends T> change) {
        RXKanbanView<T> control = getSkinnable();
        int size = column.getCards().size();
        if (control.getSelectedColumn() == column) {
            control.select(column, followCard(control.getSelectedCardIndex(), change, size));
        }
        if (control.getFocusedColumn() == column) {
            change.reset();
            control.focus(column, followCard(control.getFocusedCardIndex(), change, size));
        }
    }

    private static int followCard(int index, ListChangeListener.Change<?> change, int size) {
        if (index < 0) {
            return index;
        }
        while (change.next()) {
            int from = change.getFrom();
            if (change.wasPermutated()) {
                if (index >= from && index < change.getTo()) {
                    index = change.getPermutation(index);
                }
            } else if (!change.wasUpdated()) {
                int removed = change.getRemovedSize();
                if (index >= from + removed) {
                    index += change.getAddedSize() - removed;
                } else if (index >= from && change.getAddedSize() == 0) {
                    index = Math.max(from - 1, 0);
                } else if (index >= from) {
                    Object card = change.getRemoved().get(index - from);
                    List<?> added = change.getAddedSubList();
                    for (int i = 0; i < added.size(); i++) {
                        if (added.get(i) == card) {
                            index = from + i;
                            break;
                        }
                    }
                }
            }
        }
        return size == 0 ? -1 : Math.min(index, size - 1);
    }

    private void reconcileSelectionFocus() {
        RXKanbanView<T> control = getSkinnable();
        ObservableList<RXKanbanColumn<T>> modelColumns = control.getColumns();
        RXKanbanColumn<T> focused = control.getFocusedColumn();
        if (focused != null) {
            if (modelColumns == null || !modelColumns.contains(focused)) {
                control.focus(null, -1);
            } else {
                int size = focused.getCards().size();
                int idx = control.getFocusedCardIndex();
                control.focus(focused, idx >= size ? size - 1 : idx);
            }
        }
        RXKanbanColumn<T> selected = control.getSelectedColumn();
        if (selected != null) {
            if (modelColumns == null || !modelColumns.contains(selected)) {
                control.select(null, -1);
            } else {
                int size = selected.getCards().size();
                int idx = control.getSelectedCardIndex();
                control.select(selected, idx >= size ? size - 1 : idx);
            }
        }
    }

    private void refreshCellStates() {
        for (KanbanColumnBox<T> box : boxes) {
            box.getViewport().refreshSelectionAndFocus();
        }
    }

    List<KanbanColumnBox<T>> columnBoxes() {
        return boxes;
    }

    // Center x of a column's slot in the model-order layout, in the columns host's
    // coordinates, or NaN before a layout has sized it. The reorder preview glides the
    // boxes but never moves these slots.
    double columnSlotCenterX(int index) {
        if (index < 0 || index >= cachedColumnX.length) {
            return Double.NaN;
        }
        return cachedColumnX[index] + cachedColumnW[index] / 2.0 - boardScrollX;
    }

    // Stops a column's reorder glide and resets its translate, so a drag that grabs it
    // mid-glide is the only writer of that translate.
    void stopColumnGlide(KanbanColumnBox<T> box) {
        columnAnimator.cancel(box);
    }

    // The column box whose header contains the target, when column reordering is
    // enabled — the arm point for a column drag. Returns null for a card / body press.
    KanbanColumnBox<T> headerBoxAt(EventTarget target) {
        if (!getSkinnable().isColumnReorderEnabled()) {
            return null;
        }
        Node node = target instanceof Node ? (Node) target : null;
        while (node != null) {
            Node parent = node.getParent();
            if (parent instanceof KanbanColumnBox<?> box) {
                @SuppressWarnings("unchecked")
                KanbanColumnBox<T> typed = (KanbanColumnBox<T>) box;
                return typed.isHeaderNode(node) ? typed : null;
            }
            node = parent;
        }
        return null;
    }

    // Captures every box's current visual x so the next layout can FLIP them from there
    // into the reordered layout positions.
    void beginColumnFlip() {
        pendingColumnFlipFromX.clear();
        for (KanbanColumnBox<T> box : boxes) {
            pendingColumnFlipFromX.put(box, box.getLayoutX() + box.getTranslateX());
        }
    }

    // Scene bounds of the card area (the columns host), excluding the horizontal scroll bar
    // strip below it. getLayoutBounds() is the resized contentWidth x columnsAreaHeight rect,
    // independent of children / clip / drag translation — the correct board rectangle for
    // drop hit-testing and auto-scroll edge detection.
    Bounds getColumnsAreaBounds() {
        return columns.localToScene(columns.getLayoutBounds());
    }

    private void onAnimationSettingsChanged() {
        for (KanbanColumnBox<T> box : boxes) {
            box.getViewport().onAnimationSettingsChanged();
        }
        if (!animationEnabled()) {
            columnAnimator.snapAll();
            pendingColumnFlipFromX.clear();
        }
    }

    void scrollBoardBy(double deltaX) {
        stopBoardSmoothScrolling();
        setBoardScrollX(boardScrollX + deltaX);
    }

    private void scrollFocusedIntoView() {
        RXKanbanView<T> control = getSkinnable();
        KanbanColumnBox<T> box = boxFor(control.getFocusedColumn());
        int idx = control.getFocusedCardIndex();
        if (box != null && idx >= 0) {
            box.getViewport().scrollToCard(idx, RXScrollAlignment.NEAREST);
        }
    }

    private void scrollColumnIntoView(int columnIndex) {
        if (columnIndex < 0 || columnIndex >= cachedColumnX.length || cachedBoardWidth <= 0.0) {
            return;
        }
        double x = cachedColumnX[columnIndex];
        double width = cachedColumnW[columnIndex];
        double target = boardScrollX;
        if (x < boardScrollX) {
            target = x;
        } else if (x + width > boardScrollX + cachedBoardWidth) {
            target = x + width - cachedBoardWidth;
        }
        target = RXMath.clamp(target, 0.0, cachedMaxBoardScrollX);
        if (target != boardScrollX) {
            stopBoardSmoothScrolling();
            setBoardScrollX(target);
        }
    }

    KanbanColumnBox<T> boxFor(RXKanbanColumn<T> column) {
        if (column == null) {
            return null;
        }
        for (KanbanColumnBox<T> box : boxes) {
            if (box.getColumn() == column) {
                return box;
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    RXKanbanCardCell<T> cardCellAt(EventTarget target) {
        Node node = target instanceof Node ? (Node) target : null;
        while (node != null) {
            if (node instanceof RXKanbanCardCell<?> cell) {
                return (!cell.isEmpty() && cell.getIndex() >= 0) ? (RXKanbanCardCell<T>) cell : null;
            }
            node = node.getParent();
        }
        return null;
    }

    // ==================== Preferred size ====================

    // The shown columns side by side at their preferred width; an empty board is as wide
    // as one column, so its placeholder has room.
    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        RXKanbanView<T> control = getSkinnable();
        int shown = Math.max(1, shownColumnCount());
        double columnsWidth = shown * snapSizeX(prefColumnWidthOrDefault(control))
                + (shown - 1) * snapSizeX(columnSpacingOrDefault(control));
        return leftInset + columnsWidth + rightInset;
    }

    // The tallest column chrome plus a card area that shows a few cards.
    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset,
                                       double bottomInset, double leftInset) {
        RXKanbanView<T> control = getSkinnable();
        double columnWidth = snapSizeX(prefColumnWidthOrDefault(control));
        double chrome = 0.0;
        for (KanbanColumnBox<T> box : boxes) {
            if (box.getColumn().isVisible()) {
                chrome = Math.max(chrome, box.chromeHeight(columnWidth));
            }
        }
        Insets padding = columnContentPaddingOrDefault(control);
        double cards = DEFAULT_VISIBLE_CARD_COUNT * snapSizeY(prefCardHeightOrDefault(control))
                + (DEFAULT_VISIBLE_CARD_COUNT - 1) * snapSizeY(cardSpacingOrDefault(control));
        return topInset + chrome + snapSpaceY(padding.getTop()) + cards + snapSpaceY(padding.getBottom())
                + bottomInset;
    }

    private int shownColumnCount() {
        int count = 0;
        for (KanbanColumnBox<T> box : boxes) {
            if (box.getColumn().isVisible()) {
                count++;
            }
        }
        return count;
    }

    // ==================== Layout ====================

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren(double contentX, double contentY, double contentWidth, double contentHeight) {
        placeholderRegion.resizeRelocate(contentX, contentY, contentWidth, contentHeight);
        dragSupport.layoutOverlay(contentX, contentY, contentWidth, contentHeight);
        if (isBoardEmpty()) {
            columns.setVisible(false);
            hbar.setVisible(false);
            stopBoardSmoothScrolling();
            boardScrollX = 0.0;
            cachedMaxBoardScrollX = 0.0;
            return;
        }
        columns.setVisible(true);

        double pref = snapSizeX(prefColumnWidthOrDefault(getSkinnable()));
        double baseGap = snapSizeX(columnSpacingOrDefault(getSkinnable()));
        int columnCount = boxes.size();

        if (cachedColumnX.length != columnCount) {
            cachedColumnX = new double[columnCount];
            cachedColumnW = new double[columnCount];
        }

        // A gap sits between a column and the next SHOWN column, so it counts only to
        // the degree that some later column is shown. shownAfter[i] = the largest shown
        // fraction among columns after i; without it, hiding the LAST column would leave
        // a phantom trailing gap (its left neighbor's gap never collapses).
        double[] shownAfter = new double[columnCount];
        double maxAfter = 0.0;
        for (int i = columnCount - 1; i >= 0; i--) {
            shownAfter[i] = maxAfter;
            maxAfter = Math.max(maxAfter, 1.0 - boxes.get(i).getHideProgress());
        }

        // Effective column / gap counts, weighted by each column's shown fraction: a
        // hiding column shrinks its width AND its trailing gap toward zero, so a fully
        // hidden column leaves no footprint and the board reflows to fill the gap.
        double sumWeight = 0.0;      // sum of (1 - hideProgress): the effective column count
        double sumGapWeight = 0.0;   // sum of gapWeight(weight_i, shownAfter[i]): the effective gap count
        int shownCount = 0;          // columns not fully hidden — justify denominators
        for (int i = 0; i < columnCount; i++) {
            double weight = 1.0 - boxes.get(i).getHideProgress();
            sumWeight += weight;
            sumGapWeight += gapWeight(weight, shownAfter[i]);
            if (weight > 0.0) {
                shownCount++;
            }
        }

        // Responsive base width: grow to fill spare width (STRETCH, capped by
        // maxColumnWidth) or, when the board is too narrow, shrink toward
        // minColumnWidth; columnsJustify positions or spreads any remaining spare width.
        RXItemsJustify justify = justifyOrDefault(getSkinnable());
        double minWidth = minColumnWidthOrPref(getSkinnable(), pref);
        double maxCap = maxColumnWidthOrUnbounded(getSkinnable(), pref);
        double baseWidth = pref;
        double startX = 0.0;
        double extraGap = 0.0;
        boolean overflow = false;
        boolean capped = false;
        if (sumWeight > 0.0) {
            double fill = (contentWidth - baseGap * sumGapWeight) / sumWeight;
            if (fill >= pref) {
                if (justify == RXItemsJustify.STRETCH) {
                    capped = maxCap > 0.0 && fill > maxCap;
                    baseWidth = capped ? maxCap : Math.max(0.0, fill);
                }
            } else {
                // Shrink to fit, no thinner than minColumnWidth; below that, scroll.
                baseWidth = Math.max(fill, minWidth);
                overflow = fill < minWidth - SCROLL_BAR_SYNC_EPSILON;
            }
            // A width that must fit the board floors to the pixel grid: ceiling it (snapSizeX)
            // overruns the board by up to a pixel per column, and the columns clip then cuts
            // the last column's trailing edge. Only an overflowing (scrolling) board ceils.
            baseWidth = overflow ? snapSizeX(baseWidth) : PixelGrid.floorX(getSkinnable(), baseWidth);
            // The slack comes from the actual per-column widths: a column mid hide / show
            // has a fractional weight and its width snaps on its own, so the continuous
            // baseWidth * sumWeight would miss the pixels that snapping drops.
            double usedWidth = 0.0;
            for (int i = 0; i < columnCount; i++) {
                double weight = 1.0 - boxes.get(i).getHideProgress();
                double width = overflow ? snapSizeX(baseWidth * weight) : PixelGrid.floorX(getSkinnable(), baseWidth * weight);
                cachedColumnW[i] = width;
                usedWidth += width;
            }
            double slack = Math.max(0.0, contentWidth - (usedWidth + baseGap * sumGapWeight));
            if (justify == RXItemsJustify.STRETCH) {
                if (capped) {
                    // A capped stretch centers the filled block.
                    startX = slack / 2.0;
                } else if (sumGapWeight > 0.0) {
                    // The floored width leaves a few spare pixels; they go into the gaps,
                    // so the columns stay equal and still fill the board edge to edge.
                    extraGap = slack / sumGapWeight;
                }
            } else {
                switch (justify) {
                    case CENTER -> startX = slack / 2.0;
                    case END -> startX = slack;
                    case SPACE_BETWEEN -> extraGap = shownCount > 1 ? slack / (shownCount - 1) : 0.0;
                    case SPACE_AROUND -> {
                        extraGap = shownCount > 0 ? slack / shownCount : 0.0;
                        startX = shownCount > 0 ? slack / (2.0 * shownCount) : 0.0;
                    }
                    case SPACE_EVENLY -> {
                        extraGap = slack / (shownCount + 1);
                        startX = slack / (shownCount + 1);
                    }
                    default -> {
                        // START: the columns hug the leading edge; trailing space stays empty.
                    }
                }
            }
        }

        double effectiveGap = baseGap + extraGap;
        double cursorX = startX;
        for (int i = 0; i < columnCount; i++) {
            double weight = 1.0 - boxes.get(i).getHideProgress();
            // Widths were snapped per column above; with every column hidden there are none.
            double width = sumWeight > 0.0 ? cachedColumnW[i] : 0.0;
            cachedColumnX[i] = cursorX;
            cachedColumnW[i] = width;
            cursorX += width;
            // The trailing gap fades with this column AND collapses once nothing later
            // is shown (shownAfter[last] == 0), so the last visible column hugs the edge.
            cursorX += effectiveGap * gapWeight(weight, shownAfter[i]);
        }
        layoutColumnStartX = startX;
        layoutColumnGap = effectiveGap;

        // Only genuine overflow (columns cannot fit even at minColumnWidth) scrolls. The
        // scroll range comes from the laid-out extent (an overflowing board has no justify
        // start or spread), not the continuous width * weight sum, which falls short of
        // the per-column snapped widths. At full scroll the last column then sits at
        // contentWidth - its width, on the pixel grid, so it ends exactly at the clip.
        double packedWidth = cursorX;
        boolean needHbar = overflow;
        double hbarBreadth = needHbar ? snapSizeY(hbar.prefHeight(-1)) : 0.0;
        double columnsAreaHeight = Math.max(0.0, contentHeight - hbarBreadth);

        cachedMaxBoardScrollX = needHbar ? Math.max(0.0, packedWidth - contentWidth) : 0.0;
        double correctedBoardScrollX = RXMath.clamp(boardScrollX, 0.0, cachedMaxBoardScrollX);
        double boardScrollCorrection = correctedBoardScrollX - boardScrollX;
        boardScrollX = correctedBoardScrollX;
        if (boardScrollCorrection != 0.0) {
            boardSmoothScrollEngine.shiftHorizontalBy(boardScrollCorrection);
        }
        cachedBoardWidth = contentWidth;

        columns.resizeRelocate(contentX, contentY, contentWidth, columnsAreaHeight);
        columnsClip.setX(0.0);
        columnsClip.setY(0.0);
        columnsClip.setWidth(contentWidth);
        columnsClip.setHeight(columnsAreaHeight);

        if (reorderDraggedIndex >= 0 && reorderDraggedIndex < columnCount) {
            layoutColumnsWithReorderGap(columnCount, columnsAreaHeight);
        } else {
            layoutColumnsNormally(columnCount, columnsAreaHeight);
        }

        if (needHbar) {
            adjustingHbar = true;
            hbar.setMax(cachedMaxBoardScrollX);
            // The visible share of the board scaled to the scroll range, as the
            // thumb spans visibleAmount / (max - min) of the track.
            hbar.setVisibleAmount(cachedMaxBoardScrollX * contentWidth / (contentWidth + cachedMaxBoardScrollX));
            hbar.setUnitIncrement(pref + baseGap);
            hbar.setBlockIncrement(contentWidth);
            if (Math.abs(hbar.getValue() - boardScrollX) > SCROLL_BAR_SYNC_EPSILON) {
                hbar.setValue(boardScrollX);
            }
            adjustingHbar = false;
            hbar.resizeRelocate(contentX, contentY + columnsAreaHeight, contentWidth, hbarBreadth);
            hbar.setVisible(true);
        } else {
            hbar.setVisible(false);
        }
    }

    // FLIP one column box: glide it from its pre-reorder visual x (captured at commit)
    // to its new layout x. Only invoked when animation is enabled (so the duration is
    // guaranteed non-null and positive).
    private void applyColumnFlip(KanbanColumnBox<T> box, double newLayoutX) {
        Double fromX = pendingColumnFlipFromX.get(box);
        if (fromX == null) {
            return;
        }
        Interpolator interpolator = getSkinnable().getAnimationInterpolator();
        columnAnimator.animate(box, fromX - newLayoutX, 0.0, getSkinnable().getAnimationDuration(),
                interpolator == null ? RXKanbanView.DEFAULT_ANIMATION_INTERPOLATOR : interpolator, node -> { });
    }

    // Column glides are enabled only when the control opts in, is attached to a scene
    // and has a positive, concrete duration (a null / zero / indefinite duration means
    // "no animation" — mirrors KanbanColumnViewport's own settle gate).
    private boolean animationEnabled() {
        RXKanbanView<T> control = getSkinnable();
        Duration duration = control.getAnimationDuration();
        return control.isAnimated() && control.getScene() != null
                && duration != null && !duration.isUnknown() && !duration.isIndefinite()
                && duration.greaterThan(Duration.ZERO);
    }

    // Normal column layout: each box at its natural cumulative x, honoring any pending
    // post-commit FLIP.
    private void layoutColumnsNormally(int columnCount, double height) {
        boolean hasPending = !pendingColumnFlipFromX.isEmpty();
        boolean flip = hasPending && animationEnabled();
        for (int i = 0; i < columnCount; i++) {
            KanbanColumnBox<T> box = boxes.get(i);
            double x = snapPositionX(cachedColumnX[i] - boardScrollX);
            // A fully hidden column is invisible outright (no rendering, no hit target);
            // it becomes visible again the moment it starts to show.
            box.setVisible(box.getHideProgress() < 1.0);
            box.resizeRelocate(x, 0.0, cachedColumnW[i], height);
            if (flip) {
                applyColumnFlip(box, x);
            } else if (hasPending) {
                // Animation off / disabled: snap straight to the reordered position.
                box.setTranslateX(0.0);
            }
        }
        if (hasPending) {
            pendingColumnFlipFromX.clear();
        }
    }

    // The share of a column's trailing gap: it fades with the column and collapses once
    // nothing later is shown. min (not the product) keeps the total over a row equal to
    // sum(weights) - max(weight) in ANY order, so a reorder preview spans the same width
    // as the normal layout even while several columns hide or show at once.
    private static double gapWeight(double weight, double shownAfter) {
        return Math.min(weight, shownAfter);
    }

    // Live reorder preview: the dragged column stays at its natural slot (its translate
    // follows the pointer) while every other visible column is repositioned to open a
    // column-wide gap at the hover index, so neighbours glide aside to make way. The
    // preview is the normal layout of the previewed order: same widths, same weighted
    // gaps (a column mid hide / show contributes only its shown fraction), and the gap
    // total does not depend on the order, so it spans exactly the normal layout's extent
    // and stays inside the board.
    private void layoutColumnsWithReorderGap(int columnCount, double height) {
        int dragged = reorderDraggedIndex;
        double gap = layoutColumnGap;
        boolean flip = !pendingColumnFlipFromX.isEmpty() && animationEnabled();

        // The other columns in model order, with the dragged one inserted before the
        // visible column at reorderPreviewIndex (counted over visible, non-dragged columns).
        int[] order = new int[columnCount];
        int count = 0;
        int slot = 0;
        boolean placed = false;
        for (int i = 0; i < columnCount; i++) {
            if (i == dragged) {
                continue;
            }
            if (boxes.get(i).getHideProgress() < 1.0) {
                if (!placed && slot == reorderPreviewIndex) {
                    order[count++] = dragged;
                    placed = true;
                }
                slot++;
            }
            order[count++] = i;
        }
        if (!placed) {
            order[count++] = dragged;
        }

        // A gap counts only to the degree a later column (in the previewed order) is shown.
        double[] shownAfter = new double[columnCount];
        double maxAfter = 0.0;
        for (int k = columnCount - 1; k >= 0; k--) {
            shownAfter[k] = maxAfter;
            maxAfter = Math.max(maxAfter, 1.0 - boxes.get(order[k]).getHideProgress());
        }

        double cursor = layoutColumnStartX;
        for (int k = 0; k < columnCount; k++) {
            int i = order[k];
            KanbanColumnBox<T> box = boxes.get(i);
            double weight = 1.0 - box.getHideProgress();
            if (i == dragged) {
                // Kept at its natural slot; the drag support's translate offsets it to the
                // pointer, so this layout x must stay fixed for that offset to hold.
                box.setVisible(true);
                box.resizeRelocate(snapPositionX(cachedColumnX[i] - boardScrollX), 0.0,
                        cachedColumnW[i], height);
            } else {
                box.setVisible(weight > 0.0);
                double x = snapPositionX(cursor - boardScrollX);
                box.resizeRelocate(x, 0.0, cachedColumnW[i], height);
                if (box.isVisible()) {
                    if (flip) {
                        applyColumnFlip(box, x);
                    } else {
                        box.setTranslateX(0.0);
                    }
                }
            }
            cursor += cachedColumnW[i] + gap * gapWeight(weight, shownAfter[k]);
        }
        if (!pendingColumnFlipFromX.isEmpty()) {
            pendingColumnFlipFromX.clear();
        }
    }

    // Called each column-drag frame: opens (and glides neighbours to) a gap at the hover
    // insertion index. previewIndex is in the visible-non-dragged coordinate system, to
    // match the gap loop and computeTargetIndex.
    void setColumnReorderPreview(int draggedIndex, int previewIndex) {
        if (draggedIndex == reorderDraggedIndex && previewIndex == reorderPreviewIndex) {
            return;
        }
        // Capture the non-dragged columns' current x so they glide to the new gap layout.
        pendingColumnFlipFromX.clear();
        for (int i = 0; i < boxes.size(); i++) {
            if (i == draggedIndex) {
                continue;
            }
            KanbanColumnBox<T> box = boxes.get(i);
            pendingColumnFlipFromX.put(box, box.getLayoutX() + box.getTranslateX());
        }
        reorderDraggedIndex = draggedIndex;
        reorderPreviewIndex = previewIndex;
        getSkinnable().requestLayout();
    }

    void clearColumnReorderPreview() {
        reorderDraggedIndex = -1;
        reorderPreviewIndex = -1;
    }

    // ==================== Dispose ====================

    /** {@inheritDoc} */
    @Override
    protected void disposeSkin() {
        boardSmoothScrollEngine.dispose();
        dragSupport.dispose();
        columnDragSupport.dispose();
        columnAnimator.snapAll();
        pendingColumnFlipFromX.clear();
        clearColumnReorderPreview();
        for (KanbanColumnBox<T> box : boxes) {
            box.dispose();
        }
        boxes.clear();
        columns.getChildren().clear();
        placeholderRegion.getChildren().clear();
        // JFX does not remove a replaced SkinBase skin's nodes, and a replacement skin
        // has already added its own: remove exactly ours, or the old columns and scroll
        // bar stay in the board and keep showing under the new skin.
        getChildren().removeAll(columns, placeholderRegion, hbar, dragSupport.getOverlay());
    }

    // ==================== Accessibility ====================

    /**
     * {@inheritDoc}
     * <p>
     * The board holds the keyboard focus, so its focus item is the focused card, as
     * the focused column's card list reports it.
     */
    @Override
    protected Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
        if (attribute == AccessibleAttribute.FOCUS_ITEM) {
            KanbanColumnBox<T> box = boxFor(getSkinnable().getFocusedColumn());
            return box == null ? null : box.getViewport().queryAccessibleAttribute(attribute, parameters);
        }
        return super.queryAccessibleAttribute(attribute, parameters);
    }
}
