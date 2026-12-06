package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXIndexedSelectionModel;
import io.github.leewyatt.rxcontrols.RXScrollAlignment;
import io.github.leewyatt.rxcontrols.RXTableColumn;
import io.github.leewyatt.rxcontrols.RXTableRow;
import io.github.leewyatt.rxcontrols.RXTableView;
import io.github.leewyatt.rxcontrols.event.RXTableViewActionEvent;
import io.github.leewyatt.rxcontrols.internal.IndexedSelectionMutationGuard;
import io.github.leewyatt.rxcontrols.internal.RenderScaleWatch;
import io.github.leewyatt.rxcontrols.internal.TableViewAccess;
import io.github.leewyatt.rxcontrols.utils.RXMath;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.beans.value.ChangeListener;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.WeakListChangeListener;
import javafx.css.PseudoClass;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Orientation;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.SelectionMode;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import java.util.ArrayList;
import java.util.List;

/**
 * Default skin of {@link RXTableView}: the header, the scrolling body, the horizontal
 * scroll bar at the bottom and the placeholder. The header and every row share one
 * column plan and one horizontal offset, so the columns line up by construction.
 *
 * <p>Both scroll bars are decided in the same layout pass, in two rounds as
 * {@code ScrollPaneSkin} does: the horizontal bar takes height from the body, which may
 * call for the vertical bar, and the vertical bar takes width from the columns, which
 * may call for the horizontal bar.
 *
 * @param <S> the row item type
 */
public class RXTableViewSkin<S> extends RXSkinBase<RXTableView<S>> {

    private static final PseudoClass EMPTY_PSEUDO_CLASS = PseudoClass.getPseudoClass("empty");

    // Rows the preferred height makes room for below the header, as in the list.
    private static final int DEFAULT_VISIBLE_ROWS = 10;

    // Key for the Shift-range selection anchor, kept in the control's property map so it
    // needs no API.
    private static final String ANCHOR_KEY = "rx-table-view-selection-anchor";

    private final TableViewport<S> viewport;
    private final TableHeader header;
    private final ScrollBar hbar = new ScrollBar();
    private final StackPane placeholderRegion = new StackPane();
    // Drawn along the inner edge of each frozen segment while columns scroll under it.
    private final Region startFrozenShadow = new Region();
    private final Region endFrozenShadow = new Region();
    private boolean adjustingHbar;

    // Column geometry: the structure is rebuilt when the column tree or a cell factory
    // changes, the plan when a width input changes.
    private ColumnPlan.Structure structure;
    private ColumnPlan plan;
    private boolean planDirty = true;
    private ColumnPlan publishedPlan;

    // The items list may outlive the table; a strong listener would keep the skin and
    // the scene reachable from it.
    private final ListChangeListener<S> itemsContentListener = change -> onItemsContentChanged();
    private final WeakListChangeListener<S> weakItemsContentListener =
            new WeakListChangeListener<>(itemsContentListener);
    private ObservableList<S> observedItems;

    // The leaf columns whose width inputs and factories this skin observes; re-pointed
    // whenever the column tree changes.
    private final List<RXTableColumn<S, ?>> observedColumns = new ArrayList<>();
    private final InvalidationListener columnWidthListener = observable -> onColumnWidthChanged();
    private final InvalidationListener columnFactoryListener = observable -> onColumnStructureChanged();
    private final InvalidationListener columnValueListener = observable -> onColumnValueChanged();

    private IndexedFocusModel<S> focusModel;
    private MultipleSelectionModel<S> observedSelectionModel;
    private final ListChangeListener<Integer> selectionListener = change -> onSelectionChanged();
    private final ChangeListener<Number> selectedIndexListener =
            (observable, oldIndex, newIndex) -> onSelectedIndexChanged(newIndex.intValue());
    private final InvalidationListener selectionModeListener = observable -> resetAnchor();
    // True while a gesture changes the selection without moving the focus.
    private boolean keepFocus;
    // The keyboard's own scroll-into-view request (see scrollCursorIntoView).
    private boolean cursorScrollPending;
    // A screen reader asked for the focus item while the cursor's row had no node; the
    // next layout pass tells it again.
    private boolean focusItemUnrealized;

    private final InvalidationListener skinListener = observable -> activate();
    private boolean activated;
    private boolean disposed;

    /**
     * Creates the skin for the given table.
     *
     * @param control the table this skin is attached to
     */
    public RXTableViewSkin(RXTableView<S> control) {
        super(control);
        viewport = new TableViewport<>(control);
        header = new TableHeader(control.getSortOrder());
        hbar.setOrientation(Orientation.HORIZONTAL);
        hbar.setManaged(false);
        hbar.setVisible(false);
        placeholderRegion.getStyleClass().add("placeholder");
        placeholderRegion.setVisible(false);
        startFrozenShadow.getStyleClass().addAll("frozen-shadow", "start");
        endFrozenShadow.getStyleClass().addAll("frozen-shadow", "end");
        for (Region shadow : List.of(startFrozenShadow, endFrozenShadow)) {
            shadow.setManaged(false);
            shadow.setMouseTransparent(true);
            shadow.setVisible(false);
        }
        // Weak: setSkin drops a second skin of the installed class without disposing it,
        // and nothing may keep such a skin reachable from the table.
        WeakInvalidationListener weakSkinListener = new WeakInvalidationListener(skinListener);
        control.skinProperty().addListener(weakSkinListener);
        disposer.registerDisposeTask(() -> control.skinProperty().removeListener(weakSkinListener));
    }

    // ==================== Activation ====================

    // A skin is built before setSkin installs it, and setSkin ignores a second skin of
    // the installed class. Taking the table over only once installed keeps a skin that
    // never gets installed from adding nodes, observing the table or answering its input.
    private void activate() {
        RXTableView<S> control = getSkinnable();
        if (activated || disposed || control == null || control.getSkin() != this) {
            return;
        }
        activated = true;
        disposer.registerBinding(viewport.snapToPixelProperty(), control.snapToPixelProperty());
        disposer.registerBinding(header.snapToPixelProperty(), control.snapToPixelProperty());
        getChildren().addAll(viewport, placeholderRegion, header, startFrozenShadow, endFrozenShadow, hbar);

        focusModel = new IndexedFocusModel<>(control.itemsProperty(), control::getSelectionModel);
        viewport.setFocusModel(focusModel);
        // No initial push: the control starts at -1, a replaced skin's dispose task resets
        // it, and a new focus model starts at -1.
        disposer.registerListener(focusModel.focusedIndexProperty(),
                () -> TableViewAccess.setFocusedIndex(control, focusModel.getFocusedIndex()));
        disposer.registerDisposeTask(() -> TableViewAccess.setFocusedIndex(control, -1));

        attachItems(control.getItems());
        observeColumns();
        updatePlaceholder();
        registerListeners(control);
        attachSelectionModel(control.getSelectionModel());
        focusModel.moveItemsObserversToEnd();
        focusModel.syncSelectionLeadState();
        disposer.registerDisposeTask(this::detachSelectionModel);
        disposer.registerDisposeTask(this::detachItems);
        disposer.registerDisposeTask(this::unobserveColumns);
    }

    private void registerListeners(RXTableView<S> control) {
        disposer.registerListener(control.itemsProperty(), this::onItemsListSwapped);
        disposer.registerListener(control.getVisibleLeafColumns(), this::onColumnStructureChanged);
        disposer.registerListener(control.rowFactoryProperty(), viewport::recreateCells);
        disposer.registerListener(control.fixedCellSizeProperty(), viewport::requestLayout);
        disposer.registerListener(control.snapToPixelProperty(), this::onPixelGridChanged);
        RenderScaleWatch scaleWatch = new RenderScaleWatch(control, this::onRenderScaleChanged);
        disposer.registerDisposeTask(scaleWatch::dispose);
        disposer.registerListener(control.smoothScrollingProperty(), viewport::stopSmoothScrolling);
        disposer.registerListener(control.smoothScrollModeProperty(), viewport::resetSmoothScrolling);
        disposer.registerListener(control.placeholderProperty(), this::updatePlaceholder);
        disposer.registerListener(hbar.valueProperty(), this::onHbarValueChanged);
        disposer.registerListener(control.getSortOrder(), header::updateSortIndicators);
        disposer.registerListener(control.comparatorProperty(), header::updateSortIndicators);
        // The wheel and the trackpad scroll the body from anywhere in the table.
        disposer.registerEventHandler(header, ScrollEvent.SCROLL, viewport::handleOutsideScroll);
        disposer.registerEventHandler(placeholderRegion, ScrollEvent.SCROLL, viewport::handleOutsideScroll);
        disposer.registerListener(focusModel.focusedIndexProperty(), this::onFocusedIndexChanged);
        disposer.registerListener(control.selectionModelProperty(), this::onSelectionModelSwapped);
        disposer.registerEventHandler(control, KeyEvent.KEY_PRESSED, this::onKeyPressed);
        disposer.registerEventHandler(control, MouseEvent.MOUSE_PRESSED, this::onMousePressed);
        disposer.registerEventHandler(control, MouseEvent.MOUSE_CLICKED, this::onMouseClicked);
    }

    private void onHbarValueChanged() {
        if (!adjustingHbar) {
            viewport.stopSmoothScrolling();
            viewport.setHorizontalScrollOffset(hbar.getValue());
        }
    }

    private void onPixelGridChanged() {
        planDirty = true;
        viewport.requestLayout();
    }

    private void onRenderScaleChanged() {
        viewport.remeasureScrollBar();
        VirtualViewportBase.requestLayoutBranch(hbar);
        onPixelGridChanged();
    }

    // ==================== Items ====================

    private void onItemsListSwapped() {
        attachItems(getSkinnable().getItems());
        onItemsContentChanged();
    }

    private void onItemsContentChanged() {
        resetAnchor();
        updatePlaceholder();
        viewport.rebindAll();
    }

    private void attachItems(ObservableList<S> items) {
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

    // ==================== Columns ====================

    private void onColumnStructureChanged() {
        structure = null;
        planDirty = true;
        observeColumns();
        getSkinnable().requestLayout();
    }

    private void onColumnValueChanged() {
        viewport.rebindAll();
    }

    private void onColumnWidthChanged() {
        planDirty = true;
        getSkinnable().requestLayout();
    }

    private void observeColumns() {
        unobserveColumns();
        for (RXTableColumn<S, ?> column : getSkinnable().getVisibleLeafColumns()) {
            observedColumns.add(column);
            column.minWidthProperty().addListener(columnWidthListener);
            column.prefWidthProperty().addListener(columnWidthListener);
            column.maxWidthProperty().addListener(columnWidthListener);
            column.flexGrowProperty().addListener(columnWidthListener);
            column.cellFactoryProperty().addListener(columnFactoryListener);
            column.cellValueFactoryProperty().addListener(columnValueListener);
            column.converterProperty().addListener(columnValueListener);
        }
    }

    private void unobserveColumns() {
        for (RXTableColumn<S, ?> column : observedColumns) {
            column.minWidthProperty().removeListener(columnWidthListener);
            column.prefWidthProperty().removeListener(columnWidthListener);
            column.maxWidthProperty().removeListener(columnWidthListener);
            column.flexGrowProperty().removeListener(columnWidthListener);
            column.cellFactoryProperty().removeListener(columnFactoryListener);
            column.cellValueFactoryProperty().removeListener(columnValueListener);
            column.converterProperty().removeListener(columnValueListener);
        }
        observedColumns.clear();
    }

    private ColumnPlan.Structure currentStructure() {
        if (structure == null) {
            structure = ColumnPlan.Structure.of(getSkinnable().getColumns());
            header.setStructure(structure);
        }
        return structure;
    }

    private ColumnPlan planFor(ColumnPlan.Structure current, double width) {
        if (planDirty || plan == null || plan.structure != current || !plan.fits(width)) {
            plan = ColumnPlan.build(current, width, this::snapPositionX);
            planDirty = false;
        }
        return plan;
    }

    // Tells the columns the widths they were laid out at, once per new plan.
    private void publishColumnWidths(ColumnPlan current) {
        if (current == publishedPlan) {
            return;
        }
        publishedPlan = current;
        for (ColumnPlan.HeaderSpan span : current.structure.spans) {
            TableViewAccess.setColumnWidth(span.column(), current.spanWidth(span));
        }
    }

    // ==================== Placeholder / :empty ====================

    private void updatePlaceholder() {
        RXTableView<S> control = getSkinnable();
        boolean empty = itemCount() == 0;
        control.pseudoClassStateChanged(EMPTY_PSEUDO_CLASS, empty);
        Node placeholder = control.getPlaceholder();
        boolean show = empty && placeholder != null;
        if (show) {
            placeholderRegion.getChildren().setAll(placeholder);
        } else {
            placeholderRegion.getChildren().clear();
        }
        placeholderRegion.setVisible(show);
    }

    // ==================== Layout ====================

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren(double contentX, double contentY, double contentWidth, double contentHeight) {
        if (!activated || disposed) {
            return;
        }
        RXTableView<S> control = getSkinnable();
        double rowHeight = fixedCellSizeOrDefault(control);
        ColumnPlan.Structure current = currentStructure();
        double headerHeight = snapSizeY(header.prefHeight(-1));
        applyPendingAutoFit(control, current, rowHeight, contentHeight - headerHeight);
        double hbarHeight = snapSizeY(hbar.prefHeight(-1));
        double vbarWidth = viewport.scrollBarBreadth();
        double rowsHeight = itemCount() * rowHeight;
        // The base width does not depend on the available width: a valid plan of this
        // structure answers it whatever width it was built for.
        boolean planValid = !planDirty && plan != null && plan.structure == current;
        double baseWidth = (planValid ? plan : planFor(current, contentWidth)).baseWidth;
        boolean needV = false;
        boolean needH = false;
        for (int round = 0; round < 2; round++) {
            needV = rowsHeight > bodyHeight(contentHeight, headerHeight, needH ? hbarHeight : 0.0);
            needH = baseWidth > contentWidth - (needV ? vbarWidth : 0.0);
        }
        double bodyHeight = bodyHeight(contentHeight, headerHeight, needH ? hbarHeight : 0.0);
        double columnsWidth = Math.max(0.0, contentWidth - (needV ? vbarWidth : 0.0));
        ColumnPlan columnPlan = planFor(current, columnsWidth);
        viewport.setPlan(columnPlan, rowHeight);

        double rightInset = Math.max(0.0, control.getWidth() - contentX - contentWidth);
        double bottomInset = Math.max(0.0, control.getHeight() - contentY - contentHeight);
        viewport.setChromeInsets(contentX, 0.0, rightInset, needH ? 0.0 : bottomInset);
        double bodyY = contentY + headerHeight;
        header.resizeRelocate(contentX, contentY, contentWidth, headerHeight);
        viewport.resizeRelocate(contentX, bodyY, contentWidth, bodyHeight);
        placeholderRegion.resizeRelocate(contentX, bodyY, contentWidth, bodyHeight);
        consumePendingScroll(columnPlan);
        // Lay the rows out now, so the header below uses this pass's offset and columns.
        viewport.layout();
        header.layoutColumns(columnPlan, viewport.placedScrollX(), viewport.centerFirst(), viewport.centerLast(),
                columnsWidth, needV ? vbarWidth : 0.0);
        layoutHbar(columnPlan, contentX, bodyY + bodyHeight, columnsWidth, hbarHeight, needH);
        layoutFrozenShadows(columnPlan, contentX, contentY, columnsWidth,
                headerHeight + Math.min(bodyHeight, rowsHeight));
        publishColumnWidths(columnPlan);
        if (focusItemUnrealized) {
            focusItemUnrealized = false;
            if (viewport.realizedCell(focusModel.getFocusedIndex()) != null) {
                control.notifyAccessibleAttributeChanged(AccessibleAttribute.FOCUS_ITEM);
            }
        }
    }

    // Fits the requested columns before the plan is built, so this pass lays them out at
    // their new width. The rows measured are the ones in view at the current offset, kept
    // within the current rows, as if the body had no scroll bar: the rows in view on the
    // last pass may be gone, or the items may have been replaced since. A table that has
    // rows but no height keeps the request for a pass that shows them.
    @SuppressWarnings("unchecked")
    private void applyPendingAutoFit(RXTableView<S> control, ColumnPlan.Structure current, double rowHeight,
                                     double bodyHeight) {
        List<RXTableColumn<?, ?>> pending = TableViewAccess.pendingAutoFitColumnsOf(control);
        if (pending.isEmpty()) {
            return;
        }
        int count = itemCount();
        if (count > 0 && bodyHeight <= 0.0) {
            return;
        }
        TableViewAccess.clearPendingAutoFit(control);
        double height = Math.max(0.0, bodyHeight);
        double offset = RXMath.clamp(viewport.scrollOffset(), 0.0, Math.max(0.0, count * rowHeight - height));
        int first = (int) Math.floor(offset / rowHeight);
        int last = Math.min(count, (int) Math.ceil((offset + height) / rowHeight)) - 1;
        for (RXTableColumn<?, ?> column : pending) {
            if (current.leaves.contains(column) && ColumnPlan.widthSettable(column)) {
                double cells = viewport.measureCells((RXTableColumn<S, ?>) column, first, last);
                double width = snapSizeX(Math.max(header.fitWidthOf(column), cells));
                // As a drag does: preferred width first, so the column does not jump.
                column.setPrefWidth(ColumnPlan.clampWidth(column, width));
                column.setFlexGrow(0.0);
            }
        }
    }

    private double bodyHeight(double contentHeight, double headerHeight, double hbarHeight) {
        return snapSizeY(Math.max(0.0, contentHeight - headerHeight - hbarHeight));
    }

    // A frozen segment casts its shadow only while columns are hidden under it; one the
    // plan scrolls with the others casts none.
    private void layoutFrozenShadows(ColumnPlan columnPlan, double x, double y, double width, double height) {
        double scrollX = viewport.placedScrollX();
        boolean start = columnPlan.startCount > 0 && scrollX > 0.0;
        boolean end = columnPlan.endCount > 0 && scrollX < viewport.maxHorizontalScrollOffset();
        startFrozenShadow.setVisible(start);
        endFrozenShadow.setVisible(end);
        if (start) {
            double shadowWidth = snapSizeX(startFrozenShadow.prefWidth(-1));
            startFrozenShadow.resizeRelocate(x + columnPlan.startWidth, y, shadowWidth, height);
        }
        if (end) {
            double shadowWidth = snapSizeX(endFrozenShadow.prefWidth(-1));
            endFrozenShadow.resizeRelocate(x + width - columnPlan.endWidth - shadowWidth, y, shadowWidth, height);
        }
    }

    private void layoutHbar(ColumnPlan columnPlan, double x, double y, double width, double height, boolean need) {
        if (!need) {
            hbar.setVisible(false);
            return;
        }
        double centerWidth = Math.max(0.0, width - columnPlan.startWidth - columnPlan.endWidth);
        double max = viewport.maxHorizontalScrollOffset();
        adjustingHbar = true;
        hbar.setMax(max);
        // The thumb spans the visible share of the center columns (see the vertical bar).
        hbar.setVisibleAmount(max * centerWidth / Math.max(1.0, centerWidth + max));
        hbar.setUnitIncrement(viewport.horizontalUnitIncrement());
        hbar.setBlockIncrement(centerWidth);
        if (hbar.getValue() != viewport.scrollX()) {
            hbar.setValue(viewport.scrollX());
        }
        adjustingHbar = false;
        hbar.resizeRelocate(x, y, width, height);
        hbar.setVisible(true);
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset, double bottomInset,
                                      double leftInset) {
        if (!activated || disposed) {
            return super.computePrefWidth(height, topInset, rightInset, bottomInset, leftInset);
        }
        ColumnPlan.Structure current = currentStructure();
        double columns = ColumnPlan.build(current, 0.0, this::snapPositionX).baseWidth;
        return leftInset + columns + viewport.scrollBarBreadth() + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset, double bottomInset,
                                       double leftInset) {
        if (!activated || disposed) {
            return super.computePrefHeight(width, topInset, rightInset, bottomInset, leftInset);
        }
        currentStructure();
        return topInset + snapSizeY(header.prefHeight(-1))
                + DEFAULT_VISIBLE_ROWS * fixedCellSizeOrDefault(getSkinnable()) + bottomInset;
    }

    // ==================== Scrolling ====================

    // The keyboard scrolls the cursor into view through this skin-internal request.
    // Setting it drops an earlier control request, so a control request still pending at
    // layout time was made later and wins.
    private void scrollCursorIntoView() {
        TableViewAccess.clearPendingScroll(getSkinnable());
        cursorScrollPending = true;
        getSkinnable().requestLayout();
    }

    private void consumePendingScroll(ColumnPlan columnPlan) {
        RXTableView<S> control = getSkinnable();
        if (TableViewAccess.hasPendingScroll(control)) {
            cursorScrollPending = false;
            int count = itemCount();
            int index = TableViewAccess.pendingScrollIndexOf(control);
            boolean applied;
            if (count == 0) {
                applied = true;
            } else if (index >= 0) {
                applied = viewport.scrollToIndex(RXMath.clamp(index, 0, count - 1),
                        TableViewAccess.pendingScrollAlignmentOf(control));
            } else {
                applied = viewport.scrollByPixels(TableViewAccess.pendingScrollDeltaOf(control));
            }
            if (applied) {
                TableViewAccess.clearPendingScroll(control);
            }
        } else if (cursorScrollPending) {
            int focus = focusModel.getFocusedIndex();
            if (focus < 0 || focus >= itemCount() || viewport.scrollToIndex(focus, RXScrollAlignment.NEAREST)) {
                cursorScrollPending = false;
            }
        }
        RXTableColumn<?, ?> column = TableViewAccess.pendingScrollColumnOf(control);
        if (column != null) {
            ColumnPlan.HeaderSpan span = columnPlan.structure.spanOf(column);
            if (span == null || viewport.scrollToLeaves(span.firstLeaf(), span.lastLeaf())) {
                TableViewAccess.clearPendingColumnScroll(control);
            }
        }
    }

    // ==================== Disposal ====================

    /** {@inheritDoc} */
    @Override
    protected void disposeSkin() {
        disposed = true;
        viewport.dispose();
        header.dispose();
        placeholderRegion.getChildren().clear();
        // JavaFX does not remove a replaced skin's nodes, and a replacement skin has
        // already added its own: remove exactly ours.
        getChildren().removeAll(viewport, placeholderRegion, header, startFrozenShadow, endFrozenShadow, hbar);
    }

    // ==================== Accessibility ====================

    /**
     * {@inheritDoc}
     * <p>
     * Only rows that have a node are reported: the focus item, or a selected row, without
     * one is {@code null} or left out.
     */
    @Override
    protected Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
        if (!activated || disposed) {
            return super.queryAccessibleAttribute(attribute, parameters);
        }
        switch (attribute) {
            case FOCUS_ITEM:
                return accessibleFocusItem();
            case SELECTED_ITEMS: {
                MultipleSelectionModel<S> sm = getSkinnable().getSelectionModel();
                ObservableList<Node> selected = FXCollections.observableArrayList();
                if (sm != null) {
                    for (int index : sm.getSelectedIndices()) {
                        RXTableRow<S> row = viewport.realizedCell(index);
                        if (row != null) {
                            selected.add(row);
                        }
                    }
                }
                return selected;
            }
            default:
                return super.queryAccessibleAttribute(attribute, parameters);
        }
    }

    // The row holding the keyboard cursor; without a cursor, the placeholder while it
    // shows, else the first row.
    private Node accessibleFocusItem() {
        int focus = focusModel.getFocusedIndex();
        if (focus >= 0) {
            Node row = viewport.realizedCell(focus);
            if (row == null) {
                focusItemUnrealized = true;
            }
            return row;
        }
        if (placeholderRegion.isVisible() && !placeholderRegion.getChildren().isEmpty()) {
            return placeholderRegion.getChildren().get(0);
        }
        return viewport.realizedCell(0);
    }

    private void onFocusedIndexChanged() {
        viewport.refreshSelectionAndFocus();
        getSkinnable().notifyAccessibleAttributeChanged(AccessibleAttribute.FOCUS_ITEM);
    }

    // ==================== Selection model wiring ====================

    private void onSelectionChanged() {
        syncFocusSelectionLead();
        viewport.refreshSelectionAndFocus();
    }

    private void syncFocusSelectionLead() {
        if (!IndexedSelectionMutationGuard.isActive(observedSelectionModel)) {
            focusModel.syncSelectionLeadState();
        }
    }

    // As in JavaFX's TableView, selecting a row from code moves the keyboard cursor to
    // it. The skin's own gestures place the cursor themselves, and an items change leaves
    // it to the focus model's own repair.
    private void onSelectedIndexChanged(int lead) {
        if (lead >= 0 && !keepFocus && !IndexedSelectionMutationGuard.isActive(observedSelectionModel)) {
            focusModel.focus(lead);
        }
        syncFocusSelectionLead();
    }

    // Runs a selection change from a gesture that leaves the cursor where it is.
    private void keepingFocus(Runnable selectionChange) {
        keepFocus = true;
        try {
            selectionChange.run();
        } finally {
            keepFocus = false;
        }
    }

    private void onSelectionModelSwapped() {
        resetAnchor();
        attachSelectionModel(getSkinnable().getSelectionModel());
        focusModel.moveItemsObserversToEnd();
        focusModel.syncSelectionLeadState();
        viewport.refreshSelectionAndFocus();
    }

    private void attachSelectionModel(MultipleSelectionModel<S> model) {
        detachSelectionModel();
        observedSelectionModel = model;
        if (model != null) {
            model.getSelectedIndices().addListener(selectionListener);
            model.selectedIndexProperty().addListener(selectedIndexListener);
            model.selectionModeProperty().addListener(selectionModeListener);
        }
    }

    private void detachSelectionModel() {
        if (observedSelectionModel != null) {
            observedSelectionModel.getSelectedIndices().removeListener(selectionListener);
            observedSelectionModel.selectedIndexProperty().removeListener(selectedIndexListener);
            observedSelectionModel.selectionModeProperty().removeListener(selectionModeListener);
            observedSelectionModel = null;
        }
    }

    // ==================== Anchor ====================

    private void setAnchor(int index) {
        getSkinnable().getProperties().put(ANCHOR_KEY, index);
    }

    private void resetAnchor() {
        getSkinnable().getProperties().remove(ANCHOR_KEY);
    }

    // The Shift-range origin: the stored anchor, else the focused row.
    private int rangeAnchor() {
        Object anchor = getSkinnable().getProperties().get(ANCHOR_KEY);
        int index = anchor instanceof Integer value ? value : focusModel.getFocusedIndex();
        return RXMath.clamp(index, 0, itemCount() - 1);
    }

    // ==================== Keyboard ====================

    private void onKeyPressed(KeyEvent event) {
        RXTableView<S> control = getSkinnable();
        KeyCode code = event.getCode();
        if (code == KeyCode.LEFT || code == KeyCode.KP_LEFT || code == KeyCode.RIGHT || code == KeyCode.KP_RIGHT) {
            // Row selection has no cell cursor, so the side arrows scroll the columns. The
            // layout is mirrored right-to-left, and so are the keys.
            boolean left = code == KeyCode.LEFT || code == KeyCode.KP_LEFT;
            boolean rtl = control.getEffectiveNodeOrientation() == NodeOrientation.RIGHT_TO_LEFT;
            viewport.stepColumn(left != rtl ? -1 : 1);
            event.consume();
            return;
        }
        int itemCount = itemCount();
        if (itemCount == 0) {
            return;
        }
        // A null selection model turns selection off, not the keyboard: navigation and
        // Enter still work, and the selection updates are skipped where they happen.
        MultipleSelectionModel<S> sm = control.getSelectionModel();
        int focus = focusModel.getFocusedIndex();
        boolean shift = event.isShiftDown();
        boolean shortcut = event.isShortcutDown();
        if (shortcut && code == KeyCode.A) {
            if (sm != null) {
                keepingFocus(sm::selectAll);
                focusModel.syncSelectionLeadState();
            }
            event.consume();
            return;
        }
        switch (code) {
            case UP, KP_UP -> consume(event, () -> verticalArrow(focus, -1, shift, shortcut));
            case DOWN, KP_DOWN -> consume(event, () -> verticalArrow(focus, 1, shift, shortcut));
            case HOME -> consume(event, () -> moveTo(0, shift, shortcut));
            case END -> consume(event, () -> moveTo(itemCount - 1, shift, shortcut));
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
            default -> {
            }
        }
    }

    private static void consume(KeyEvent event, Runnable action) {
        action.run();
        event.consume();
    }

    private void verticalArrow(int focus, int direction, boolean shift, boolean shortcut) {
        int itemCount = itemCount();
        if (focus < 0) {
            moveTo(direction > 0 ? 0 : itemCount - 1, shift, shortcut);
            return;
        }
        int target = RXMath.clamp(focus + direction, 0, itemCount - 1);
        if (target != focus) {
            moveTo(target, shift, shortcut);
        }
    }

    // PageUp / PageDown first move the cursor to the row at the bottom (top) edge of the
    // view; once it is on that edge, they move it by a view of rows.
    private void page(int direction, boolean shift, boolean shortcut) {
        int itemCount = itemCount();
        int focus = focusModel.getFocusedIndex();
        if (focus < 0) {
            moveTo(direction > 0 ? 0 : itemCount - 1, shift, shortcut);
            return;
        }
        int first = viewport.getVisibleFirstIndex();
        int last = viewport.getVisibleLastIndex();
        boolean shown = first >= 0 && last >= 0;
        int pageStep = Math.max(1, (shown ? last - first + 1 : 1) - 1);
        int target;
        if (direction > 0) {
            int bottom = shown ? last : focus;
            target = focus < bottom ? bottom : Math.min(itemCount - 1, focus + pageStep);
        } else {
            int top = shown ? first : focus;
            target = focus > top ? top : Math.max(0, focus - pageStep);
        }
        if (target != focus) {
            moveTo(target, shift, shortcut);
        }
    }

    // Shortcut moves only the cursor; Shift extends a range from the anchor in multiple
    // selection; a plain move selects the target row.
    private void moveTo(int target, boolean shift, boolean shortcut) {
        MultipleSelectionModel<S> sm = getSkinnable().getSelectionModel();
        if (sm == null) {
            focusModel.focus(target);
            setAnchor(target);
            scrollCursorIntoView();
            return;
        }
        // Read the anchor before the cursor moves: it falls back to the focused row.
        int anchor = rangeAnchor();
        focusModel.focus(target);
        if (shortcut) {
            setAnchor(target);
        } else if (shift && sm.getSelectionMode() == SelectionMode.MULTIPLE) {
            setAnchor(anchor);
            clearAndSelectRange(sm, anchor, target);
        } else {
            setAnchor(target);
            sm.clearAndSelect(target);
        }
        focusModel.syncSelectionLeadState();
        scrollCursorIntoView();
    }

    // Space toggles the cursor row in multiple selection; in single selection it selects
    // the row and never empties the selection.
    private void toggleFocused(int focus) {
        MultipleSelectionModel<S> sm = getSkinnable().getSelectionModel();
        if (sm == null) {
            return;
        }
        if (sm.getSelectionMode() == SelectionMode.SINGLE) {
            sm.clearAndSelect(focus);
        } else {
            toggleAt(sm, focus);
        }
        setAnchor(focus);
        focusModel.syncSelectionLeadState();
    }

    private void activate(int index) {
        RXTableView<S> control = getSkinnable();
        if (index < 0 || index >= itemCount()) {
            return;
        }
        control.fireEvent(new RXTableViewActionEvent<>(control, control.getItems().get(index), index));
    }

    // ==================== Mouse ====================

    private void onMousePressed(MouseEvent event) {
        // A secondary press made while the primary button is held belongs to that gesture.
        boolean secondary = event.getButton() == MouseButton.SECONDARY && !event.isPrimaryButtonDown();
        if (event.getButton() != MouseButton.PRIMARY && !secondary) {
            return;
        }
        RXTableView<S> control = getSkinnable();
        if (control.isFocusTraversable()) {
            control.requestFocus();
        }
        RXTableRow<S> row = viewport.cellAt(event.getTarget());
        if (row == null) {
            return;
        }
        int index = row.getIndex();
        MultipleSelectionModel<S> sm = control.getSelectionModel();
        // As in TableView, a secondary press on a selected row keeps the selection, so a
        // context menu acts on all of it; on any other row it is a plain press.
        if (secondary && sm != null && sm.isSelected(index)) {
            return;
        }
        int anchor = rangeAnchor();
        focusModel.focus(index);
        if (sm == null) {
            setAnchor(index);
            return;
        }
        if (event.isShortcutDown()) {
            toggleAt(sm, index);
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
            RXTableRow<S> row = viewport.cellAt(event.getTarget());
            if (row != null) {
                activate(row.getIndex());
            }
        }
    }

    private void toggleAt(MultipleSelectionModel<S> sm, int index) {
        if (sm.isSelected(index)) {
            keepingFocus(() -> sm.clearSelection(index));
        } else {
            // In single selection, select() replaces, as clearAndSelect does.
            sm.select(index);
        }
    }

    private static <S> void clearAndSelectRange(MultipleSelectionModel<S> sm, int anchor, int target) {
        int end = target >= anchor ? target + 1 : target - 1;
        if (sm instanceof RXIndexedSelectionModel<S> rxModel) {
            rxModel.clearAndSelectRange(anchor, end);
        } else {
            sm.clearSelection();
            sm.selectRange(anchor, end);
        }
    }

    // ==================== Shared helpers ====================

    private int itemCount() {
        ObservableList<S> items = getSkinnable().getItems();
        return items == null ? 0 : items.size();
    }

    private static double fixedCellSizeOrDefault(RXTableView<?> control) {
        double value = control.getFixedCellSize();
        return Double.isFinite(value) && value > 0.0 ? value : RXTableView.DEFAULT_FIXED_CELL_SIZE;
    }
}
