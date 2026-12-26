package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXIndexedSelectionModel;
import io.github.leewyatt.rxcontrols.RXScrollAlignment;
import io.github.leewyatt.rxcontrols.RXTableCell;
import io.github.leewyatt.rxcontrols.RXTableColumn;
import io.github.leewyatt.rxcontrols.RXTableRow;
import io.github.leewyatt.rxcontrols.RXTableView;
import io.github.leewyatt.rxcontrols.event.RXTableViewActionEvent;
import io.github.leewyatt.rxcontrols.internal.IndexedSelectionMutationGuard;
import io.github.leewyatt.rxcontrols.internal.RenderScaleWatch;
import io.github.leewyatt.rxcontrols.internal.TableViewAccess;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.utils.RXMath;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.beans.property.ObjectProperty;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.WeakChangeListener;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.WeakListChangeListener;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Orientation;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.CheckBox;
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
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Default skin of {@link RXTableView}: the header, the rows pinned above the scrolling
 * body, the body, the rows pinned below it, the summary row, the horizontal scroll bar at
 * the bottom, the placeholder, and the shadows at the edges of frozen columns. The header
 * and every row share one column plan and one horizontal offset, so the columns line up
 * by construction.
 *
 * <p>Both scroll bars are decided in the same layout pass, in two rounds as
 * {@code ScrollPaneSkin} does: the horizontal bar takes height from the body, which may
 * call for the vertical bar, and the vertical bar takes width from the columns, which
 * may call for the horizontal bar.
 *
 * <p>The row number and selection columns are columns of this skin, placed before the
 * table's own columns and frozen at the start. Each is as wide as the wider of its header
 * and a hidden sample cell, which the theme styles like the others: the row number
 * sample shows the largest row number.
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
    // Fixed areas above and below the body: the pinned rows and the summary row. Laid
    // out by hand and unmanaged: SkinBase takes its min height from where its managed
    // children sit, and an empty area at the bottom edge would make the table grow.
    private final PinnedRows<S> topPinnedRows;
    private final PinnedRows<S> bottomPinnedRows;
    private final SummaryRow<S> summaryRow;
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
    private final InvalidationListener selectionModeListener = observable -> onSelectionModeChanged();
    // Weak, because the model can belong to the application and outlive the control.
    private final WeakListChangeListener<Integer> weakSelectionListener =
            new WeakListChangeListener<>(selectionListener);
    private final WeakChangeListener<Number> weakSelectedIndexListener =
            new WeakChangeListener<>(selectedIndexListener);
    private final WeakInvalidationListener weakSelectionModeListener =
            new WeakInvalidationListener(selectionModeListener);
    // True while a gesture changes the selection without moving the focus.
    private boolean keepFocus;
    // The keyboard's own scroll-into-view requests (see scrollCursorIntoView).
    private boolean cursorScrollPending;
    private boolean cursorColumnScrollPending;
    // A screen reader asked for the focus item while the cursor's row or cell had no node;
    // the next layout pass tells it again.
    private boolean focusItemUnrealized;

    // The table's own columns: shown before the application's, frozen at the start.
    private final RXTableColumn<S, Object> rowNumberColumn = builtInColumn("row-number-column", RowNumberCell::new);
    private final RXTableColumn<S, Object> selectionColumn = builtInColumn("selection-column", SelectionCell::new);
    // Hidden sample cells that size the two columns; never laid out or shown.
    private final RowNumberCell<S> rowNumberSample = new RowNumberCell<>();
    private final SelectionCell<S> selectionSample = new SelectionCell<>();
    // Digits need not be equally wide: "106" can be wider than "111". The row numbers are
    // sized for the widest digit of their font, measured again when the font changes.
    private final Text digitProbe = new Text();
    private Font digitFont;
    private char widestDigit = '0';
    // The selection column's header under multiple selection.
    private final CheckBox selectAll = new CheckBox();

    // The edit in progress: its cell, its row item, and the scene whose focus owner is
    // watched while it lasts.
    private ObjectProperty<RXTableView.EditingCell<S>> editRequest;
    private RXTableCell<S, ?> editingNode;
    private S editingItem;
    private Scene editingScene;
    private final ChangeListener<Node> focusOwnerListener =
            (observable, oldOwner, newOwner) -> onFocusOwnerChanged(newOwner);
    // True while this skin moves the editing cell's index along with its row item.
    private boolean relocatingEdit;
    // The requested cell has no node yet: the next layout pass scrolls to it.
    private boolean editScrollPending;
    // Set when a cell starts editing, for a gesture that needs to know whether one did.
    private boolean editStarted;
    // Where the editing cell's row is now; the cell itself learns it in its next layout.
    private int editingIndex = -1;
    // Counts the changes of the items, to tell whether a commit made any.
    private int itemsRevision;
    // The row of the press in progress, where the items have it after the commit that
    // press made.
    private int pressedIndex = -1;
    // The first press of a click sequence began an edit, so its double-click does not
    // begin another: a cell that commits at once would toggle twice.
    private boolean editedOnPress;
    // The row of the edit that ended last, for its commit; a handler of that commit may
    // have started the next edit by then.
    private EndedEdit<S> endedEdit;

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
        topPinnedRows = new PinnedRows<>(control, RXTableRow.PinnedSide.TOP);
        bottomPinnedRows = new PinnedRows<>(control, RXTableRow.PinnedSide.BOTTOM);
        summaryRow = new SummaryRow<>(control);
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
        rowNumberSample.updateTableColumn(rowNumberColumn);
        selectionSample.updateTableColumn(selectionColumn);
        selectionSample.showUnbound();
        for (RXTableCell<?, ?> sample : List.of(rowNumberSample, selectionSample)) {
            sample.setManaged(false);
            sample.setVisible(false);
        }
        selectAll.setFocusTraversable(false);
        selectAll.setAccessibleText(Translations.text("RXTableView.selectAll"));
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
        getChildren().addAll(viewport, placeholderRegion, topPinnedRows, bottomPinnedRows, summaryRow, header,
                startFrozenShadow, endFrozenShadow, hbar, rowNumberSample, selectionSample);

        focusModel = new IndexedFocusModel<>(control.itemsProperty(), control::getSelectionModel);
        viewport.setFocusModel(focusModel);
        // No initial push: the control starts at -1, a replaced skin's dispose task resets
        // it, and a new focus model starts at -1.
        disposer.registerListener(focusModel.focusedIndexProperty(),
                () -> TableViewAccess.setFocusedIndex(control, focusModel.getFocusedIndex()));
        disposer.registerDisposeTask(() -> TableViewAccess.setFocusedIndex(control, -1));
        disposer.registerDisposeTask(() -> TableViewAccess.setFocusedColumn(control, null));

        attachItems(control.getItems());
        observeColumns();
        updatePlaceholder();
        registerListeners(control);
        attachSelectionModel(control.getSelectionModel());
        focusModel.moveItemsObserversToEnd();
        focusModel.syncSelectionLeadState();
        updateSelectAll();
        disposer.registerDisposeTask(this::detachSelectionModel);
        disposer.registerDisposeTask(this::detachItems);
        disposer.registerDisposeTask(this::unobserveColumns);
    }

    private void registerListeners(RXTableView<S> control) {
        disposer.registerListener(control.itemsProperty(), this::onItemsListSwapped);
        disposer.registerListener(control.getVisibleLeafColumns(), this::onColumnStructureChanged);
        disposer.registerListener(control.rowNumberColumnVisibleProperty(), this::onColumnStructureChanged);
        disposer.registerListener(control.selectionColumnVisibleProperty(), this::onColumnStructureChanged);
        disposer.registerEventHandler(selectAll, ActionEvent.ACTION, event -> onSelectAllAction());
        disposer.registerListener(control.rowFactoryProperty(), this::onRowFactoryChanged);
        disposer.registerListener(control.fixedCellSizeProperty(), viewport::requestLayout);
        disposer.registerListener(control.getPinnedTopItems(), topPinnedRows::rebind);
        disposer.registerListener(control.getPinnedBottomItems(), bottomPinnedRows::rebind);
        disposer.registerListener(control.summaryRowVisibleProperty(), control::requestLayout);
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
        for (Region area : List.of(topPinnedRows, bottomPinnedRows, summaryRow)) {
            disposer.registerEventHandler(area, ScrollEvent.SCROLL, viewport::handleOutsideScroll);
        }
        disposer.registerListener(focusModel.focusedIndexProperty(), this::onFocusedIndexChanged);
        disposer.registerListener(control.selectionModelProperty(), this::onSelectionModelSwapped);
        disposer.registerEventHandler(control, KeyEvent.KEY_PRESSED, this::onKeyPressed);
        disposer.registerEventHandler(control, MouseEvent.MOUSE_PRESSED, this::onMousePressed);
        disposer.registerEventHandler(control, MouseEvent.MOUSE_CLICKED, this::onMouseClicked);
        registerEditListeners(control);
    }

    private void registerEditListeners(RXTableView<S> control) {
        editRequest = TableViewAccess.editRequestProperty(control);
        disposer.registerListener(editRequest, () -> startRequestedEdit(false));
        disposer.registerListener(control.editingCellProperty(), this::onEditingCellChanged);
        // Cells may show whether they can be edited.
        disposer.registerListener(control.editableProperty(), this::onColumnValueChanged);
        disposer.registerListener(control.sceneProperty(), this::onSceneChanged);
        // Not from the edit events: an application handler may consume them, or run after
        // this skin's.
        disposer.registerListener(TableViewAccess.handledCommitsProperty(control), this::onEditCommitted);
        // In the capturing phase: the header and the controls in cells consume their presses.
        disposer.registerEventFilter(control, MouseEvent.MOUSE_PRESSED, this::commitEditOnPress);
        disposer.registerEventFilter(control, KeyEvent.KEY_PRESSED, this::revealEditingCell);
        // A request made before this skin was installed.
        if (editRequest.get() != null) {
            editScrollPending = true;
        }
    }

    private void onRowFactoryChanged() {
        commitEdit();
        viewport.recreateCells();
        topPinnedRows.recreateRows();
        bottomPinnedRows.recreateRows();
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
        itemsRevision++;
        relocateEdit();
        resetAnchor();
        updatePlaceholder();
        updateSelectAll();
        summaryRow.markDirty();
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
        // The cells are about to be rebuilt.
        commitEdit();
        structure = null;
        planDirty = true;
        // Before the observed columns move on: they are still the columns as shown before.
        repairCursorColumn();
        observeColumns();
        getSkinnable().requestLayout();
    }

    private void onColumnValueChanged() {
        viewport.rebindAll();
        topPinnedRows.rebind();
        bottomPinnedRows.rebind();
        summaryRow.markDirty();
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
            column.editableProperty().addListener(columnValueListener);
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
            column.editableProperty().removeListener(columnValueListener);
        }
        observedColumns.clear();
    }

    private ColumnPlan.Structure currentStructure() {
        if (structure == null) {
            RXTableView<S> control = getSkinnable();
            List<RXTableColumn<?, ?>> roots = new ArrayList<>(control.getColumns().size() + 2);
            if (control.isRowNumberColumnVisible()) {
                roots.add(rowNumberColumn);
            }
            if (control.isSelectionColumnVisible()) {
                roots.add(selectionColumn);
            }
            roots.addAll(control.getColumns());
            structure = ColumnPlan.Structure.of(roots);
            header.setStructure(structure);
        }
        return structure;
    }

    // ==================== Built-in columns ====================

    private static <S> RXTableColumn<S, Object> builtInColumn(String styleClass,
                                                             Supplier<RXTableCell<S, Object>> cells) {
        RXTableColumn<S, Object> column = new RXTableColumn<>();
        column.getStyleClass().add(styleClass);
        column.setSortable(false);
        column.setResizable(false);
        column.setReorderable(false);
        column.setEditable(false);
        column.setMinWidth(0.0);
        column.setFrozenSide(RXTableColumn.FrozenSide.START);
        column.setCellFactory(c -> cells.get());
        return column;
    }

    // Sizes the shown built-in columns to the wider of their header and sample cell.
    private void sizeBuiltInColumns() {
        RXTableView<S> control = getSkinnable();
        if (control.isRowNumberColumnVisible()) {
            if (rowNumberSample.getSkin() == null) {
                rowNumberSample.applyCss();
            }
            int digits = Integer.toString(Math.max(1, itemCount())).length();
            rowNumberSample.setText(String.valueOf(widestDigit()).repeat(digits));
            fitBuiltInColumn(rowNumberColumn, rowNumberSample);
        }
        if (control.isSelectionColumnVisible()) {
            fitBuiltInColumn(selectionColumn, selectionSample);
        }
    }

    private char widestDigit() {
        Font font = rowNumberSample.getFont();
        if (!Objects.equals(font, digitFont)) {
            digitFont = font;
            digitProbe.setFont(font);
            double widest = -1.0;
            for (char digit = '0'; digit <= '9'; digit++) {
                digitProbe.setText(String.valueOf(digit));
                double width = digitProbe.getLayoutBounds().getWidth();
                if (width > widest) {
                    widest = width;
                    widestDigit = digit;
                }
            }
        }
        return widestDigit;
    }

    private void fitBuiltInColumn(RXTableColumn<S, Object> column, RXTableCell<S, Object> sample) {
        if (sample.getSkin() == null) {
            sample.applyCss();
        }
        double width = snapSizeX(Math.max(sample.prefWidth(-1), header.fitWidthOf(column)));
        if (width != column.getPrefWidth()) {
            column.setPrefWidth(width);
            planDirty = true;
        }
    }

    // Under multiple selection the selection column's header is a check box that shows
    // whether no row, some rows or all rows are selected.
    private void updateSelectAll() {
        MultipleSelectionModel<S> sm = getSkinnable().getSelectionModel();
        boolean multiple = sm != null && sm.getSelectionMode() == SelectionMode.MULTIPLE;
        selectionColumn.setGraphic(multiple ? selectAll : null);
        int count = itemCount();
        int selected = multiple ? sm.getSelectedIndices().size() : 0;
        boolean all = count > 0 && selected >= count;
        selectAll.setSelected(all);
        selectAll.setIndeterminate(selected > 0 && !all);
    }

    // Selects every row unless all are selected, then none; the cursor stays.
    private void onSelectAllAction() {
        MultipleSelectionModel<S> sm = getSkinnable().getSelectionModel();
        if (sm != null && sm.getSelectionMode() == SelectionMode.MULTIPLE) {
            int count = itemCount();
            if (count > 0 && sm.getSelectedIndices().size() >= count) {
                keepingFocus(sm::clearSelection);
            } else {
                keepingFocus(sm::selectAll);
            }
            focusModel.syncSelectionLeadState();
        }
        updateSelectAll();
    }

    // Where a selection column shows check boxes, a plain click or arrow key does what it
    // does in a list of check boxes: the click checks or unchecks one row and the arrow
    // only moves the cursor.
    private boolean checksRows() {
        RXTableView<S> control = getSkinnable();
        MultipleSelectionModel<S> sm = control.getSelectionModel();
        return control.isSelectionColumnVisible() && sm != null && sm.getSelectionMode() == SelectionMode.MULTIPLE;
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
        sizeBuiltInColumns();
        double headerHeight = snapSizeY(header.prefHeight(-1));
        double topHeight = areaHeight(topPinnedRows, rowHeight);
        double bottomHeight = areaHeight(bottomPinnedRows, rowHeight);
        boolean summaryShown = control.isSummaryRowVisible();
        double summaryHeight = summaryShown ? snapSizeY(summaryRow.heightFor(rowHeight)) : 0.0;
        double fixedHeight = headerHeight + topHeight + bottomHeight + summaryHeight;
        // Before the auto fit, which measures the summary cells.
        summaryRow.setStructure(summaryShown ? current : ColumnPlan.Structure.EMPTY);
        applyPendingAutoFit(control, current, rowHeight, contentHeight - fixedHeight);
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
            needV = rowsHeight > bodyHeight(contentHeight, fixedHeight, needH ? hbarHeight : 0.0);
            needH = baseWidth > contentWidth - (needV ? vbarWidth : 0.0);
        }
        double bodyHeight = bodyHeight(contentHeight, fixedHeight, needH ? hbarHeight : 0.0);
        double columnsWidth = Math.max(0.0, contentWidth - (needV ? vbarWidth : 0.0));
        ColumnPlan columnPlan = planFor(current, columnsWidth);
        viewport.setPlan(columnPlan, rowHeight);

        double rightInset = Math.max(0.0, control.getWidth() - contentX - contentWidth);
        double bottomInset = Math.max(0.0, control.getHeight() - contentY - contentHeight);
        // The body's scroll bar reaches into the bottom padding only when nothing is below it.
        boolean bodyAtBottom = !needH && bottomHeight + summaryHeight == 0.0;
        viewport.setChromeInsets(contentX, 0.0, rightInset, bodyAtBottom ? bottomInset : 0.0);
        double bodyY = contentY + headerHeight + topHeight;
        double bottomY = bodyY + bodyHeight;
        double summaryY = bottomY + bottomHeight;
        header.resizeRelocate(contentX, contentY, contentWidth, headerHeight);
        layoutArea(topPinnedRows, contentX, contentY + headerHeight, contentWidth, topHeight);
        viewport.resizeRelocate(contentX, bodyY, contentWidth, bodyHeight);
        placeholderRegion.resizeRelocate(contentX, bodyY, contentWidth, bodyHeight);
        layoutArea(bottomPinnedRows, contentX, bottomY, contentWidth, bottomHeight);
        layoutArea(summaryRow, contentX, summaryY, contentWidth, summaryHeight);
        consumePendingScroll(columnPlan);
        // Lay the rows out now, so the header and the fixed areas below use this pass's
        // offset and columns.
        viewport.layout();
        double scrollX = viewport.placedScrollX();
        int centerFirst = viewport.centerFirst();
        int centerLast = viewport.centerLast();
        // The shadows and the feedback of a column drag end with the last row; with an
        // area below the body they run down through it.
        double columnsHeight = bottomHeight + summaryHeight > 0.0
                ? summaryY + summaryHeight - contentY
                : headerHeight + topHeight + Math.min(bodyHeight, rowsHeight);
        header.layoutColumns(columnPlan, scrollX, centerFirst, centerLast, columnsWidth, needV ? vbarWidth : 0.0,
                columnsHeight);
        topPinnedRows.layoutRows(columnPlan, scrollX, centerFirst, centerLast, columnsWidth, rowHeight);
        bottomPinnedRows.layoutRows(columnPlan, scrollX, centerFirst, centerLast, columnsWidth, rowHeight);
        if (summaryShown) {
            summaryRow.layoutCells(columnPlan, scrollX, centerFirst, centerLast, columnsWidth, rowHeight);
        }
        layoutHbar(columnPlan, contentX, summaryY + summaryHeight, columnsWidth, hbarHeight, needH);
        layoutFrozenShadows(columnPlan, contentX, contentY, columnsWidth, columnsHeight);
        publishColumnWidths(columnPlan);
        if (editRequest.get() != null) {
            startRequestedEdit(true);
        }
        if (focusItemUnrealized) {
            focusItemUnrealized = false;
            RXTableRow<S> cursorRow = viewport.realizedCell(focusModel.getFocusedIndex());
            if (cursorRow != null && (control.getFocusedColumn() == null || cursorCell(cursorRow) != null)) {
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
                double summary = summaryRow.fitWidthOf(column);
                double width = snapSizeX(Math.max(header.fitWidthOf(column), Math.max(cells, summary)));
                // As a drag does: preferred width first, so the column does not jump.
                column.setPrefWidth(ColumnPlan.clampWidth(column, width));
                column.setFlexGrow(0.0);
            }
        }
    }

    private double bodyHeight(double contentHeight, double fixedHeight, double hbarHeight) {
        return snapSizeY(Math.max(0.0, contentHeight - fixedHeight - hbarHeight));
    }

    private double areaHeight(PinnedRows<S> area, double rowHeight) {
        return area.hasRows() ? snapSizeY(area.heightFor(rowHeight)) : 0.0;
    }

    private static void layoutArea(Region area, double x, double y, double width, double height) {
        area.setVisible(height > 0.0);
        area.resizeRelocate(x, y, width, height);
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
        // The built-in columns are otherwise sized only by the table's own layout pass,
        // after a parent has already asked for this width.
        sizeBuiltInColumns();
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
        double rowHeight = fixedCellSizeOrDefault(getSkinnable());
        return topInset + heightOutsideBody(rowHeight) + DEFAULT_VISIBLE_ROWS * rowHeight + bottomInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinHeight(double width, double topInset, double rightInset, double bottomInset,
                                      double leftInset) {
        if (!activated || disposed) {
            return super.computeMinHeight(width, topInset, rightInset, bottomInset, leftInset);
        }
        // Room for one body row: a body squeezed to nothing would leave the fixed areas
        // drawn below the table and the columns without a horizontal state.
        double rowHeight = fixedCellSizeOrDefault(getSkinnable());
        return topInset + heightOutsideBody(rowHeight) + rowHeight + bottomInset;
    }

    // The header, the pinned rows and the summary row.
    private double heightOutsideBody(double rowHeight) {
        currentStructure();
        double summaryHeight = getSkinnable().isSummaryRowVisible() ? snapSizeY(summaryRow.heightFor(rowHeight)) : 0.0;
        return snapSizeY(header.prefHeight(-1)) + areaHeight(topPinnedRows, rowHeight)
                + areaHeight(bottomPinnedRows, rowHeight) + summaryHeight;
    }

    // ==================== Scrolling ====================

    // The keyboard scrolls the cursor into view through these skin-internal requests,
    // the cursor cell's column too once the cursor is on a cell. Setting them drops
    // earlier control requests, so a control request still pending at layout time was
    // made later and wins.
    private void scrollCursorIntoView() {
        RXTableView<S> control = getSkinnable();
        TableViewAccess.clearPendingScroll(control);
        cursorScrollPending = true;
        if (control.getFocusedColumn() != null) {
            TableViewAccess.clearPendingColumnScroll(control);
            cursorColumnScrollPending = true;
        }
        control.requestLayout();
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
        scrollToRequestedEdit(columnPlan);
        RXTableColumn<?, ?> column = TableViewAccess.pendingScrollColumnOf(control);
        if (column != null) {
            cursorColumnScrollPending = false;
            ColumnPlan.HeaderSpan span = columnPlan.structure.spanOf(column);
            if (span == null || viewport.scrollToLeaves(span.firstLeaf(), span.lastLeaf())) {
                TableViewAccess.clearPendingColumnScroll(control);
            }
        } else if (cursorColumnScrollPending) {
            RXTableColumn<S, ?> cursorColumn = control.getFocusedColumn();
            ColumnPlan.HeaderSpan span = cursorColumn == null ? null : columnPlan.structure.spanOf(cursorColumn);
            if (span == null || viewport.scrollToLeaves(span.firstLeaf(), span.lastLeaf())) {
                cursorColumnScrollPending = false;
            }
        }
    }

    // ==================== Disposal ====================

    /** {@inheritDoc} */
    @Override
    protected void disposeSkin() {
        if (activated) {
            // While the listeners are still attached: the editing cell is cancelled
            // through them.
            cancelEdit();
        }
        disposed = true;
        viewport.dispose();
        header.dispose();
        topPinnedRows.dispose();
        bottomPinnedRows.dispose();
        summaryRow.dispose();
        placeholderRegion.getChildren().clear();
        // JavaFX does not remove a replaced skin's nodes, and a replacement skin has
        // already added its own: remove exactly ours.
        getChildren().removeAll(viewport, placeholderRegion, topPinnedRows, bottomPinnedRows, summaryRow, header,
                startFrozenShadow, endFrozenShadow, hbar, rowNumberSample, selectionSample);
        selectionColumn.setGraphic(null);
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
                        Node item = rowItem(viewport.realizedCell(index));
                        if (item != null) {
                            selected.add(item);
                        }
                    }
                }
                return selected;
            }
            case ROW_AT_INDEX:
                return parameters.length > 0 && parameters[0] instanceof Integer index
                        ? viewport.realizedCell(index) : null;
            case CELL_AT_ROW_COLUMN: {
                if (parameters.length < 2 || !(parameters[0] instanceof Integer rowIndex)
                        || !(parameters[1] instanceof Integer columnIndex)) {
                    return null;
                }
                return cellAt(viewport.realizedCell(rowIndex), columnIndex);
            }
            case COLUMN_AT_INDEX: {
                List<RXTableColumn<S, ?>> leaves = getSkinnable().getVisibleLeafColumns();
                if (parameters.length > 0 && parameters[0] instanceof Integer index
                        && index >= 0 && index < leaves.size()) {
                    return header.cellOf(leaves.get(index));
                }
                return null;
            }
            case HEADER:
                return header;
            default:
                return super.queryAccessibleAttribute(attribute, parameters);
        }
    }

    // As in JavaFX's TableView, a row stands for itself through its cell in the first
    // column; the row when that cell is out of view. The built-in columns are not counted.
    private Node rowItem(RXTableRow<S> row) {
        Node cell = cellAt(row, 0);
        return cell != null ? cell : row;
    }

    private Node cellAt(RXTableRow<S> row, int columnIndex) {
        List<RXTableColumn<S, ?>> leaves = getSkinnable().getVisibleLeafColumns();
        if (row == null || columnIndex < 0 || columnIndex >= leaves.size()
                || !(row.getSkin() instanceof RXTableRowSkin<?> rowSkin)) {
            return null;
        }
        return rowSkin.cellFor(leaves.get(columnIndex));
    }

    // The cell holding the keyboard cursor, else the cell standing in for the cursor row;
    // without a cursor, the placeholder while it shows, else the first row's.
    private Node accessibleFocusItem() {
        int focus = focusModel.getFocusedIndex();
        if (focus >= 0) {
            RXTableRow<S> row = viewport.realizedCell(focus);
            Node cell = cursorCell(row);
            if (row == null || (cell == null && getSkinnable().getFocusedColumn() != null)) {
                focusItemUnrealized = true;
            }
            return cell != null ? cell : rowItem(row);
        }
        if (placeholderRegion.isVisible() && !placeholderRegion.getChildren().isEmpty()) {
            return placeholderRegion.getChildren().get(0);
        }
        return rowItem(viewport.realizedCell(0));
    }

    // The row's cell of the cursor column, or null without one or while it is out of view.
    private Node cursorCell(RXTableRow<S> row) {
        RXTableColumn<S, ?> column = getSkinnable().getFocusedColumn();
        if (column == null || row == null || !(row.getSkin() instanceof RXTableRowSkin<?> rowSkin)) {
            return null;
        }
        return rowSkin.cellFor(column);
    }

    private void onFocusedIndexChanged() {
        viewport.refreshSelectionAndFocus();
        getSkinnable().notifyAccessibleAttributeChanged(AccessibleAttribute.FOCUS_ITEM);
    }

    // ==================== Selection model wiring ====================

    private void onSelectionChanged() {
        syncFocusSelectionLead();
        viewport.refreshSelectionAndFocus();
        updateSelectAll();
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

    private void onSelectionModeChanged() {
        resetAnchor();
        updateSelectAll();
    }

    private void onSelectionModelSwapped() {
        resetAnchor();
        updateSelectAll();
        attachSelectionModel(getSkinnable().getSelectionModel());
        focusModel.moveItemsObserversToEnd();
        focusModel.syncSelectionLeadState();
        viewport.refreshSelectionAndFocus();
    }

    private void attachSelectionModel(MultipleSelectionModel<S> model) {
        detachSelectionModel();
        observedSelectionModel = model;
        if (model != null) {
            model.getSelectedIndices().addListener(weakSelectionListener);
            model.selectedIndexProperty().addListener(weakSelectedIndexListener);
            model.selectionModeProperty().addListener(weakSelectionModeListener);
        }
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

    private void resetAnchor() {
        getSkinnable().getProperties().remove(ANCHOR_KEY);
    }

    // The Shift-range origin: the stored anchor, else the focused row.
    private int rangeAnchor() {
        Object anchor = getSkinnable().getProperties().get(ANCHOR_KEY);
        int index = anchor instanceof Integer value ? value : focusModel.getFocusedIndex();
        return RXMath.clamp(index, 0, itemCount() - 1);
    }

    // ==================== Cursor column ====================

    // Puts the keyboard cursor on the cell of the column in the cursor row, or on the
    // whole row for null.
    private void setCursorColumn(RXTableColumn<S, ?> column) {
        RXTableView<S> control = getSkinnable();
        if (column == control.getFocusedColumn()) {
            return;
        }
        TableViewAccess.setFocusedColumn(control, column);
        viewport.refreshSelectionAndFocus();
        control.notifyAccessibleAttributeChanged(AccessibleAttribute.FOCUS_ITEM);
    }

    // A cursor column that is no longer shown hands the cursor to the next column after it
    // that is still shown, else to the column now at its position, or the last column; one
    // that only moved keeps it. The observed columns are the columns as shown before the
    // change.
    private void repairCursorColumn() {
        RXTableView<S> control = getSkinnable();
        RXTableColumn<S, ?> column = control.getFocusedColumn();
        List<RXTableColumn<S, ?>> leaves = control.getVisibleLeafColumns();
        if (column == null || leaves.contains(column)) {
            return;
        }
        if (leaves.isEmpty()) {
            setCursorColumn(null);
            return;
        }
        Set<RXTableColumn<S, ?>> shown = new HashSet<>(leaves);
        int was = Math.max(0, observedColumns.indexOf(column));
        for (int i = was + 1; i < observedColumns.size(); i++) {
            if (shown.contains(observedColumns.get(i))) {
                setCursorColumn(observedColumns.get(i));
                return;
            }
        }
        setCursorColumn(leaves.get(Math.min(was, leaves.size() - 1)));
    }

    // Moves the cursor to the next cell of the columns as shown, frozen ones included, and
    // stops at either end. Without a cursor column, the first press puts the cursor on the
    // first column in view.
    private void moveCursorColumn(int direction) {
        List<RXTableColumn<S, ?>> leaves = getSkinnable().getVisibleLeafColumns();
        int index = leaves.indexOf(getSkinnable().getFocusedColumn());
        int target = index < 0 ? firstColumnInView(leaves) : RXMath.clamp(index + direction, 0, leaves.size() - 1);
        setCursorColumn(leaves.get(target));
        scrollCursorIntoView();
    }

    // The first column, as shown, whose cells start in view: a frozen one, else a center
    // one not scrolled partly out, else the first center one in view.
    private int firstColumnInView(List<RXTableColumn<S, ?>> leaves) {
        ColumnPlan current = plan;
        if (current == null || current.structure != structure) {
            return 0;
        }
        int partlyInView = -1;
        for (int leaf = 0; leaf < current.leafCount(); leaf++) {
            int index = leaves.indexOf(current.structure.leaves.get(leaf));
            // The built-in columns are not among the leaves.
            if (index < 0) {
                continue;
            }
            if (!current.isCenterLeaf(leaf)) {
                return index;
            }
            if (leaf < viewport.centerFirst() || leaf > viewport.centerLast()) {
                continue;
            }
            if (current.offsets[leaf] >= viewport.placedScrollX()) {
                return index;
            }
            if (partlyInView < 0) {
                partlyInView = index;
            }
        }
        return Math.max(0, partlyInView);
    }

    // The application column of the cell a press landed in, or null for a built-in
    // column's cell or for no cell.
    @SuppressWarnings("unchecked")
    private RXTableColumn<S, ?> dataColumnAt(Object target, RXTableRow<S> row) {
        Node node = target instanceof Node n ? n : null;
        while (node != null && node != row) {
            if (node instanceof RXTableCell<?, ?> cell && cell.getTableRow() == row) {
                RXTableColumn<?, ?> column = cell.getTableColumn();
                return getSkinnable().getVisibleLeafColumns().contains(column) ? (RXTableColumn<S, ?>) column : null;
            }
            node = node.getParent();
        }
        return null;
    }

    // ==================== Editing ====================

    // Asks the table to edit the cell, as a gesture on it does, and tells whether an edit
    // began, is in progress, or waits for the layout pass that gives the cell a node.
    private boolean requestEdit(int index, RXTableColumn<S, ?> column) {
        if (column == null) {
            return false;
        }
        RXTableView<S> control = getSkinnable();
        editStarted = false;
        control.edit(index, column);
        return editStarted || editRequest.get() != null || control.getEditingCell() != null;
    }

    // Starts the cell the table asked for. A row waiting to be bound again shows another
    // item, and a cell out of view has no node: the request then stays, and the layout
    // pass scrolls to the cell and comes back here, with laidOut set.
    private void startRequestedEdit(boolean laidOut) {
        RXTableView.EditingCell<S> request = editRequest.get();
        if (request == null) {
            return;
        }
        RXTableCell<S, ?> cell = cellOf(request);
        if (cell != null && (laidOut || showsItemAt(cell.getTableRow(), request.index()))) {
            editRequest.set(null);
            editStarted = false;
            cell.startEdit();
            if (editStarted && request.index() < itemCount()) {
                // The keys continue from the cell that was edited.
                setCursorColumn(request.column());
                focusModel.focus(request.index());
                focusModel.syncSelectionLeadState();
            }
        } else if (!laidOut) {
            editScrollPending = true;
            getSkinnable().requestLayout();
        } else if (!editScrollPending) {
            // Scrolled to and laid out, and still without a cell. A table without a size
            // could not scroll, and keeps the request.
            editRequest.set(null);
        }
    }

    private void scrollToRequestedEdit(ColumnPlan columnPlan) {
        if (!editScrollPending) {
            return;
        }
        RXTableView.EditingCell<S> request = editRequest.get();
        if (request == null || request.index() >= itemCount()) {
            editScrollPending = false;
            return;
        }
        ColumnPlan.HeaderSpan span = columnPlan.structure.spanOf(request.column());
        boolean rowShown = viewport.scrollToIndex(request.index(), RXScrollAlignment.NEAREST);
        boolean columnShown = span == null || viewport.scrollToLeaves(span.firstLeaf(), span.lastLeaf());
        if (rowShown && columnShown) {
            editScrollPending = false;
        }
    }

    private boolean showsItemAt(RXTableRow<S> row, int index) {
        ObservableList<S> items = getSkinnable().getItems();
        return items != null && index < items.size() && row.getItem() == items.get(index);
    }

    @SuppressWarnings("unchecked")
    private RXTableCell<S, ?> cellOf(RXTableView.EditingCell<S> position) {
        RXTableRow<S> row = viewport.realizedCell(position.index());
        if (row != null && row.getSkin() instanceof RXTableRowSkin<?> skin) {
            return (RXTableCell<S, ?>) skin.cellFor(position.column());
        }
        return null;
    }

    // The table's editing cell is set by the cell that starts editing and cleared by the
    // cell that ends, or by the table to cancel.
    private void onEditingCellChanged() {
        RXTableView.EditingCell<S> position = getSkinnable().getEditingCell();
        if (relocatingEdit) {
            return;
        }
        RXTableCell<S, ?> ended = editingNode;
        if (ended != null) {
            endedEdit = endedEditOf();
            releaseEdit();
            if (ended.isEditing()) {
                ended.cancelEdit();
            }
        }
        if (position == null) {
            return;
        }
        editStarted = true;
        RXTableCell<S, ?> cell = cellOf(position);
        if (cell == null || !cell.isEditing()) {
            return;
        }
        editingNode = cell;
        editingIndex = position.index();
        editingItem = cell.getTableRow().getItem();
        viewport.setEditingRow(cell.getTableRow());
        editingScene = getSkinnable().getScene();
        if (editingScene != null) {
            editingScene.focusOwnerProperty().addListener(focusOwnerListener);
        }
    }

    private void releaseEdit() {
        editingNode = null;
        editingIndex = -1;
        editingItem = null;
        if (editingScene != null) {
            editingScene.focusOwnerProperty().removeListener(focusOwnerListener);
            editingScene = null;
        }
        viewport.setEditingRow(null);
    }

    // The focus moving to another node of the window ends the edit with what was typed.
    // A window that loses the focus keeps its focus owner, and a popup of the editor has
    // a scene of its own, so neither ends it.
    private void onFocusOwnerChanged(Node owner) {
        if (editingNode != null && !isInside(editingNode, owner)) {
            editingNode.commitValue();
        }
    }

    // Ends the edit in progress with what its editor holds, before the table acts on
    // something else.
    private void commitEdit() {
        if (editingNode != null) {
            editingNode.commitValue();
        }
    }

    // A press anywhere in the table but in the editing cell ends the edit first. The
    // table's scroll bars scroll and leave the edit alone.
    private void commitEditOnPress(MouseEvent event) {
        RXTableRow<S> row = viewport.cellAt(event.getTarget());
        int index = row == null ? -1 : row.getIndex();
        if (editingNode != null && !isInside(editingNode, event.getTarget()) && !isOnScrollBar(event.getTarget())) {
            int revision = itemsRevision;
            S previous = index > 0 && index <= itemCount() ? getSkinnable().getItems().get(index - 1) : null;
            S next = index >= 0 && index + 1 < itemCount() ? getSkinnable().getItems().get(index + 1) : null;
            commitEdit();
            if (index >= 0 && itemsRevision != revision) {
                index = indexAfterCommit(row.getItem(), index, previous, next);
            }
        }
        pressedIndex = index;
        TableViewAccess.setPressedIndex(getSkinnable(), index);
    }

    // Where a pressed row is once the commit that press made has changed the items; the
    // rows are bound again only at the next layout pass. The row is where its item is
    // now, or where it was when the commit put a new item in its place. A neighbour in
    // that place means that the item left or that its replacement went elsewhere, as in
    // a sorted list: the press is then on no row.
    private int indexAfterCommit(S item, int index, S previous, S next) {
        int moved = indexOfItem(item, index);
        if (moved >= 0) {
            return moved;
        }
        if (index >= itemCount()) {
            return -1;
        }
        S replacement = getSkinnable().getItems().get(index);
        boolean neighbour = (previous != null && replacement == previous) || (next != null && replacement == next);
        return neighbour ? -1 : index;
    }

    // A scroll bar inside a row belongs to a cell, not to the table.
    private boolean isOnScrollBar(Object target) {
        Node node = target instanceof Node n ? n : null;
        while (node != null && node != getSkinnable() && !(node instanceof RXTableRow<?>)) {
            if (node instanceof ScrollBar) {
                return true;
            }
            node = node.getParent();
        }
        return false;
    }

    private EndedEdit<S> endedEditOf() {
        RXTableView<S> control = getSkinnable();
        int index = editingIndex;
        ObservableList<S> items = control.getItems();
        int count = items == null ? 0 : items.size();
        MultipleSelectionModel<S> sm = control.getSelectionModel();
        return new EndedEdit<>(index, editingItem, index > 0 && index <= count ? items.get(index - 1) : null,
                index >= 0 && index + 1 < count ? items.get(index + 1) : null, count,
                sm != null && sm.isSelected(index), control.getFocusedIndex() == index);
    }

    // The column's handler has stored the value: the rows and the summary read the model
    // again, whether or not its values are observable.
    private void onEditCommitted() {
        EndedEdit<S> ended = endedEdit;
        endedEdit = null;
        if (ended != null) {
            restoreReplacedRow(ended);
        }
        onColumnValueChanged();
    }

    // A handler that stores the value by putting a new row item in the place of the old
    // one, as rows of records do, keeps the row selected and under the cursor: the
    // selection and the cursor let a replaced item go. Other neighbours mean that the
    // new item went elsewhere, as in a sorted list, or that the rows were loaded again:
    // the selection is then the handler's.
    private void restoreReplacedRow(EndedEdit<S> ended) {
        RXTableView<S> control = getSkinnable();
        ObservableList<S> items = control.getItems();
        int index = ended.index();
        if (items == null || items.size() != ended.count() || index < 0 || index >= items.size()) {
            return;
        }
        S item = items.get(index);
        if (item == ended.item()
                || (index > 0 && items.get(index - 1) != ended.previous())
                || (index + 1 < items.size() && items.get(index + 1) != ended.next())) {
            return;
        }
        MultipleSelectionModel<S> sm = control.getSelectionModel();
        if (ended.selected() && sm != null && !sm.isSelected(index)
                && (sm.getSelectionMode() == SelectionMode.MULTIPLE || sm.isEmpty())) {
            if (control.getFocusedIndex() >= 0) {
                // The handler has put the cursor elsewhere, on the next cell it edits.
                keepingFocus(() -> sm.select(index));
            } else {
                sm.select(index);
            }
        }
        if (ended.focused() && control.getFocusedIndex() < 0) {
            focusModel.focus(index);
        }
        focusModel.syncSelectionLeadState();
    }

    private void cancelEdit() {
        getSkinnable().edit(-1, null);
    }

    // An edit does not move to another scene with the table.
    private void onSceneChanged() {
        if (editingNode != null) {
            cancelEdit();
        }
    }

    // The edit stays with its row item while rows are added, removed or sorted, and is
    // cancelled when the item has left the items.
    private void relocateEdit() {
        RXTableView<S> control = getSkinnable();
        RXTableView.EditingCell<S> position = control.getEditingCell();
        if (editingNode == null || position == null) {
            return;
        }
        int index = indexOfItem(editingItem, position.index());
        if (index < 0) {
            cancelEdit();
        } else if (index != position.index()) {
            relocatingEdit = true;
            try {
                TableViewAccess.setEditingCell(control, new RXTableView.EditingCell<>(index, position.column()));
            } finally {
                relocatingEdit = false;
            }
            editingIndex = index;
            viewport.moveEditingRow(index);
        }
    }

    // The index of this very item, looked for at the index it had first; -1 when it is
    // no longer among the items.
    private int indexOfItem(S item, int index) {
        ObservableList<S> items = getSkinnable().getItems();
        if (items == null) {
            return -1;
        }
        if (index >= 0 && index < items.size() && items.get(index) == item) {
            return index;
        }
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i) == item) {
                return i;
            }
        }
        return -1;
    }

    // A key typed into an editor that was scrolled out of view brings it back.
    private void revealEditingCell(KeyEvent event) {
        RXTableView.EditingCell<S> position = getSkinnable().getEditingCell();
        ColumnPlan current = plan;
        if (editingNode == null || position == null || current == null || current.structure != structure
                || event.getCode().isModifierKey() || !isInside(editingNode, event.getTarget())) {
            return;
        }
        viewport.scrollToIndex(position.index(), RXScrollAlignment.NEAREST);
        ColumnPlan.HeaderSpan span = current.structure.spanOf(position.column());
        // A column wider than the area stays where the user scrolled it while it fills
        // the area: going back to its start at every key would hide what is being typed.
        if (span != null && !viewport.fillsCenter(span.firstLeaf())) {
            viewport.scrollToLeaves(span.firstLeaf(), span.lastLeaf());
        }
    }

    private static boolean isInside(Node ancestor, Object target) {
        Node node = target instanceof Node n ? n : null;
        while (node != null && node != ancestor) {
            node = node.getParent();
        }
        return node != null;
    }

    private record EndedEdit<S>(int index, S item, S previous, S next, int count, boolean selected,
                                boolean focused) {
    }

    // ==================== Keyboard ====================

    private void onKeyPressed(KeyEvent event) {
        RXTableView<S> control = getSkinnable();
        KeyCode code = event.getCode();
        if (code == KeyCode.ESCAPE && (control.getEditingCell() != null || editRequest.get() != null)) {
            cancelEdit();
            event.consume();
            return;
        }
        // The other keys an editor lets through are not the table's. The arrow keys among
        // them stop here: the scene would move the focus to another control with them,
        // which ends the edit.
        if (editingNode != null && isInside(editingNode, event.getTarget())) {
            if (code.isArrowKey()) {
                event.consume();
            }
            return;
        }
        if (code == KeyCode.LEFT || code == KeyCode.KP_LEFT || code == KeyCode.RIGHT || code == KeyCode.KP_RIGHT) {
            // The side arrows move the cursor from cell to cell in the cursor row; without
            // a cursor row they scroll the columns. The layout is mirrored right-to-left,
            // and so are the keys.
            boolean left = code == KeyCode.LEFT || code == KeyCode.KP_LEFT;
            boolean rtl = control.getEffectiveNodeOrientation() == NodeOrientation.RIGHT_TO_LEFT;
            int direction = left != rtl ? -1 : 1;
            int cursor = focusModel.getFocusedIndex();
            if (cursor >= 0 && cursor < itemCount() && !control.getVisibleLeafColumns().isEmpty()) {
                moveCursorColumn(direction);
            } else {
                viewport.stepColumn(direction);
            }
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
        if (shortcut && code == KeyCode.C) {
            control.copy();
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
                    if (!requestEdit(focus, control.getFocusedColumn())) {
                        activate(focus);
                    }
                    event.consume();
                }
            }
            case F2 -> {
                if (focus >= 0 && requestEdit(focus, control.getFocusedColumn())) {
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
    // selection; a plain move selects the target row, or only moves the cursor where the
    // selection column checks rows, so the checks stay.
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
        } else if (checksRows()) {
            setAnchor(target);
        } else {
            setAnchor(target);
            sm.clearAndSelect(target);
        }
        focusModel.syncSelectionLeadState();
        scrollCursorIntoView();
    }

    // A screen reader's press on a row's check box does what a press on the row does
    // where a plain press checks rows: the cursor moves to the row, which then toggles.
    void pressRowCheckBox(int index) {
        if (!activated || disposed || index < 0 || index >= itemCount()
                || getSkinnable().getSelectionModel() == null) {
            return;
        }
        focusModel.focus(index);
        toggleFocused(index);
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
        if (event.getClickCount() == 1) {
            editedOnPress = false;
        }
        if (editingNode != null && isInside(editingNode, event.getTarget())) {
            // A press in the editing cell beside its editor leaves the edit alone.
            return;
        }
        RXTableRow<S> row = viewport.cellAt(event.getTarget());
        int index = pressedIndex;
        if (control.isFocusTraversable()) {
            control.requestFocus();
        }
        if (index < 0) {
            return;
        }
        MultipleSelectionModel<S> sm = control.getSelectionModel();
        boolean checks = checksRows();
        // A press in an application column's cell puts the cursor on that cell; a press in
        // a built-in column's cell keeps the cursor column.
        RXTableColumn<S, ?> pressedColumn = dataColumnAt(event.getTarget(), row);
        // Where a plain press checks a row, a secondary press leaves the checks alone, as a
        // CheckBox does, and only moves the cursor to the row.
        if (secondary && checks) {
            if (pressedColumn != null) {
                setCursorColumn(pressedColumn);
            }
            focusModel.focus(index);
            setAnchor(index);
            focusModel.syncSelectionLeadState();
            return;
        }
        // As in TableView, a secondary press on a selected row keeps the selection, so a
        // context menu acts on all of it; on any other row it is a plain press.
        if (secondary && sm != null && sm.isSelected(index)) {
            return;
        }
        int anchor = rangeAnchor();
        if (pressedColumn != null) {
            setCursorColumn(pressedColumn);
        }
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
        } else if (checks) {
            toggleAt(sm, index);
            setAnchor(index);
        } else {
            // As in TableView, a plain click on a cell of a row that is already selected
            // edits the cell.
            boolean edit = !secondary && event.getClickCount() == 1 && sm.isSelected(index);
            setAnchor(index);
            sm.clearAndSelect(index);
            if (edit) {
                focusModel.syncSelectionLeadState();
                editedOnPress = requestEdit(index, pressedColumn);
                return;
            }
        }
        focusModel.syncSelectionLeadState();
    }

    private void onMouseClicked(MouseEvent event) {
        if (event.getButton() != MouseButton.PRIMARY || event.getClickCount() != 2 || editedOnPress
                || editingNode != null && isInside(editingNode, event.getTarget())) {
            return;
        }
        RXTableRow<S> row = viewport.cellAt(event.getTarget());
        if (row != null && !requestEdit(row.getIndex(), dataColumnAt(event.getTarget(), row))) {
            activate(row.getIndex());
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
