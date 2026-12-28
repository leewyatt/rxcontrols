package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXTableFilterActionEvent;
import io.github.leewyatt.rxcontrols.event.RXTableViewActionEvent;
import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.internal.TableViewAccess;
import io.github.leewyatt.rxcontrols.skins.RXTableViewSkin;
import javafx.beans.InvalidationListener;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ObjectPropertyBase;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.WeakListChangeListener;
import javafx.collections.transformation.SortedList;
import javafx.css.CssMetaData;
import javafx.css.Styleable;
import javafx.css.StyleableBooleanProperty;
import javafx.css.StyleableDoubleProperty;
import javafx.css.StyleableObjectProperty;
import javafx.css.StyleableProperty;
import javafx.css.converter.BooleanConverter;
import javafx.css.converter.EnumConverter;
import javafx.css.converter.SizeConverter;
import javafx.event.EventHandler;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.control.Control;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.Skin;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.util.Callback;
import javafx.util.StringConverter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * A virtualized table: rows of items, shown in columns that can be nested into groups
 * under a multi-level header. Only the rows and the columns in view have nodes, so a
 * table of a hundred thousand rows and hundreds of columns scrolls as fast as a small
 * one. Rows scroll vertically and the columns horizontally, both with the wheel, the
 * trackpad (Shift with the wheel scrolls sideways), the scroll bars and the keyboard.
 *
 * <p>Rows have one height, {@link #fixedCellSizeProperty() fixedCellSize}. Selection
 * works on rows through a {@link MultipleSelectionModel}; the keyboard moves a cursor
 * row ({@link #focusedIndexProperty() focusedIndex}) and {@code Enter} or a double-click
 * fires {@link #onActionProperty() onAction}. Within the cursor row, the left and right
 * arrow keys move the cursor from cell to cell ({@link #focusedColumnProperty()
 * focusedColumn}).
 *
 * <p>Clicking a column header sorts the table by that column, in place or through a
 * {@link SortedList} (see {@link #sortPolicyProperty() sortPolicy}); Shift-click adds
 * more columns to the {@link #getSortOrder() sort order}. Dragging the edge of a header
 * resizes the column, and double-clicking it fits the column to the rows in view.
 * Dragging a header elsewhere moves the column among its siblings (see
 * {@link RXTableColumn#reorderableProperty() reorderable}). A column can show a filter
 * button, which fires
 * {@link #onFilterActionProperty() onFilterAction}: the filtering itself belongs to the
 * application.
 *
 * <p>Columns can be frozen at either edge (see {@link RXTableColumn#frozenSideProperty()
 * frozenSide}), and the table can show its own row number and check-box selection
 * columns. Items can be pinned above or below the scrolling body
 * ({@link #getPinnedTopItems()}, {@link #getPinnedBottomItems()}), and a
 * {@link #summaryRowVisibleProperty() summary row} at the bottom shows a text per column
 * computed from the items.
 *
 * <p>Cells can be edited in an {@link #editableProperty() editable} table whose columns
 * have a cell factory with cells that edit, such as {@link RXTextFieldTableCell}: by a
 * double-click, {@code F2} or {@code Enter} on the cursor cell, or a click on a cell of
 * a row that is already selected. {@code Enter} commits and {@code Escape} cancels. An
 * edit is also committed when the focus moves to another node of the window or the mouse
 * is pressed elsewhere in the table, and it stays open, with what was typed, while its
 * row is scrolled out of view. The column's
 * {@link RXTableColumn#onEditCommitProperty() onEditCommit} handler stores the value.
 * A handler that reads the items without taking the focus from the editor, such as a
 * menu item's, calls {@link #commitEdit()} first.
 *
 * <pre>{@code
 * RXTableView<Order> table = new RXTableView<>(orders);
 * RXTableColumn<Order, String> number = new RXTableColumn<>("Order");
 * number.setCellValueFactory(features -> features.getValue().numberProperty());
 * RXTableColumn<Order, String> customer = new RXTableColumn<>("Customer");
 * customer.setCellValueFactory(features -> features.getValue().customerProperty());
 * customer.setFlexGrow(1);
 * table.getColumns().addAll(number, customer);
 * }</pre>
 *
 * <p>The property names follow JavaFX's {@code TableView} where both have the same
 * feature.
 *
 * @param <S> the row item type
 */
public class RXTableView<S> extends Control {

    private static final String DEFAULT_STYLE_CLASS = "rx-table-view";

    /**
     * Default row height, in pixels.
     */
    public static final double DEFAULT_FIXED_CELL_SIZE = 28.0;

    private static final boolean DEFAULT_SMOOTH_SCROLLING = true;

    static {
        TableViewAccess.install(new TableViewAccess.Bridge() {
            @Override
            public void setFocusedIndex(RXTableView<?> view, int index) {
                view.setFocusedIndex(index);
            }

            @Override
            @SuppressWarnings({"unchecked", "rawtypes"})
            public void setFocusedColumn(RXTableView<?> view, RXTableColumn<?, ?> column) {
                ((RXTableView) view).setFocusedColumn(column);
            }

            @Override
            public void setColumnWidth(RXTableColumn<?, ?> column, double width) {
                column.setWidth(width);
            }

            @Override
            public <S> void updatePinnedRow(RXTableRow<S> row, RXTableRow.PinnedSide side, S item) {
                row.updatePinned(side, item);
            }

            @Override
            public boolean hasPendingScroll(RXTableView<?> view) {
                return view.pendingScroll;
            }

            @Override
            public int pendingScrollIndexOf(RXTableView<?> view) {
                return view.pendingScrollIndex;
            }

            @Override
            public double pendingScrollDeltaOf(RXTableView<?> view) {
                return view.pendingScrollDelta;
            }

            @Override
            public RXScrollAlignment pendingScrollAlignmentOf(RXTableView<?> view) {
                return view.pendingScrollAlignment;
            }

            @Override
            public void clearPendingScroll(RXTableView<?> view) {
                view.clearPendingScroll();
            }

            @Override
            public RXTableColumn<?, ?> pendingScrollColumnOf(RXTableView<?> view) {
                return view.pendingScrollColumn;
            }

            @Override
            public void clearPendingColumnScroll(RXTableView<?> view) {
                view.pendingScrollColumn = null;
            }

            @Override
            public List<RXTableColumn<?, ?>> pendingAutoFitColumnsOf(RXTableView<?> view) {
                return new ArrayList<>(view.pendingAutoFit);
            }

            @Override
            public void clearPendingAutoFit(RXTableView<?> view) {
                view.pendingAutoFit.clear();
            }

            @Override
            public <S> ObjectProperty<EditingCell<S>> editRequestProperty(RXTableView<S> view) {
                return view.editRequest;
            }

            @Override
            public <S> void setEditingCell(RXTableView<S> view, EditingCell<S> cell) {
                view.setEditingCell(cell);
            }

            @Override
            public <S> ReadOnlyIntegerProperty handledCommitsProperty(RXTableView<S> view) {
                return view.handledCommits;
            }

            @Override
            public <S> void setPressedRow(RXTableView<S> view, RXTableRow<S> row) {
                view.setPressedRow(row);
            }

            @Override
            public void rowsBound(RXTableView<?> view) {
                view.rowsBound();
            }

            @Override
            public boolean areRowsBound(RXTableView<?> view) {
                return view.areRowsBound();
            }

            @Override
            public int pressedIndexOf(RXTableView<?> view) {
                return view.pressedIndex();
            }

            @Override
            public <S> int replacementIndexOf(RXTableView<S> view, S item) {
                return view.replacementIndexOf(item);
            }
        });
    }

    // ==================== Constructors ====================

    /**
     * Creates an empty table.
     */
    public RXTableView() {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        setAccessibleRole(AccessibleRole.TABLE_VIEW);
        // The table is a single Tab stop; rows and cells are not focus-traversable.
        setFocusTraversable(true);
        columns.addListener(this::onRootColumnsChanged);
        sortOrder.addListener((ListChangeListener<RXTableColumn<S, ?>>) change -> doSort());
        getItems().addListener(weakItemsListener);
    }

    /**
     * Creates a table showing the given items.
     *
     * @param items the row items; may be {@code null}
     */
    public RXTableView(ObservableList<S> items) {
        this();
        setItems(items);
    }

    /** {@inheritDoc} */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXTableViewSkin<>(this);
    }

    /** {@inheritDoc} */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }

    /**
     * Reports the row and column counts and whether the table allows multiple
     * selection, as JavaFX's {@code TableView} does; other attributes defer to the
     * superclass and the skin.
     *
     * @param attribute  the requested accessible attribute
     * @param parameters optional attribute parameters
     * @return the attribute value
     */
    @Override
    public Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
        return switch (attribute) {
            case COLUMN_COUNT -> getVisibleLeafColumns().size();
            case ROW_COUNT -> getItems() == null ? 0 : getItems().size();
            case MULTIPLE_SELECTION -> getSelectionModel() != null
                    && getSelectionModel().getSelectionMode() == SelectionMode.MULTIPLE;
            default -> super.queryAccessibleAttribute(attribute, parameters);
        };
    }

    // ==================== Items ====================

    private final ObjectProperty<ObservableList<S>> items =
            new SimpleObjectProperty<>(this, "items", FXCollections.observableArrayList()) {
                // A bound property reports an invalidation even when the list stays.
                private ObservableList<S> current = get();

                @Override
                protected void invalidated() {
                    ObservableList<S> value = get();
                    if (value != current) {
                        if (current != null) {
                            current.removeListener(weakItemsListener);
                        }
                        current = value;
                        if (value != null) {
                            value.addListener(weakItemsListener);
                        }
                        onItemsChanged(null);
                        if (!(value instanceof SortedList)) {
                            sortOrder.clear();
                        }
                    }
                }
            };

    /**
     * The row items. A {@code null} list is treated as empty. A new list clears the
     * {@link #getSortOrder() sort order}, which would not describe its order, unless it
     * is a {@link SortedList}.
     *
     * @return the items property
     */
    public final ObjectProperty<ObservableList<S>> itemsProperty() {
        return items;
    }

    /**
     * Returns the row items.
     *
     * @return the items list, or {@code null}
     */
    public final ObservableList<S> getItems() {
        return items.get();
    }

    /**
     * Sets the row items.
     *
     * @param value the items list, or {@code null} for an empty table
     */
    public final void setItems(ObservableList<S> value) {
        items.set(value);
    }

    // ==================== Columns ====================

    private final ObservableList<RXTableColumn<S, ?>> columns = FXCollections.observableArrayList();
    private final ObservableList<RXTableColumn<S, ?>> visibleLeafColumns = FXCollections.observableArrayList();
    private final ObservableList<RXTableColumn<S, ?>> unmodifiableVisibleLeafColumns =
            FXCollections.unmodifiableObservableList(visibleLeafColumns);

    // Moved along the column tree by RXTableColumn.setTableView, so a change to any
    // column's children or visibility reaches the table.
    final InvalidationListener columnStructureListener = observable -> updateVisibleLeafColumns();

    /**
     * The root columns, in display order. A column may hold child columns, which nest
     * under it in the header.
     *
     * @return the root columns, never {@code null}
     */
    public final ObservableList<RXTableColumn<S, ?>> getColumns() {
        return columns;
    }

    /**
     * The leaf columns that are shown, in display order: the columns without children
     * whose own and whose groups' {@code visible} is {@code true}. A group whose
     * children are all hidden is not shown. The leaves of root columns frozen at the
     * start come first and those frozen at the end come last (see
     * {@link RXTableColumn#frozenSideProperty()}). The list is updated whenever the
     * column tree changes.
     *
     * @return an unmodifiable view of the shown leaf columns
     */
    public final ObservableList<RXTableColumn<S, ?>> getVisibleLeafColumns() {
        return unmodifiableVisibleLeafColumns;
    }

    private void onRootColumnsChanged(ListChangeListener.Change<? extends RXTableColumn<S, ?>> change) {
        while (change.next()) {
            for (RXTableColumn<S, ?> removed : change.getRemoved()) {
                // A column moved within the list is reported as removed and added.
                if (removed.getTableView() == this && removed.getParentColumn() == null
                        && !columns.contains(removed)) {
                    removed.setTableView(null);
                }
            }
            for (RXTableColumn<S, ?> added : change.getAddedSubList()) {
                added.setParentColumn(null);
                added.setTableView(this);
            }
        }
        updateVisibleLeafColumns();
    }

    // Every column in the tree, shown or not. A group's own listener updates the table
    // links of its children after the table hears of the change, so the tree itself
    // decides which columns still belong to the table.
    private final Set<RXTableColumn<S, ?>> columnsInTree = Collections.newSetFromMap(new IdentityHashMap<>());

    // Frozen root columns come first (START) and last (END), whatever their place in
    // the list, the way they are shown.
    private void updateVisibleLeafColumns() {
        List<RXTableColumn<S, ?>> start = new ArrayList<>();
        List<RXTableColumn<S, ?>> center = new ArrayList<>();
        List<RXTableColumn<S, ?>> end = new ArrayList<>();
        columnsInTree.clear();
        for (RXTableColumn<S, ?> root : columns) {
            RXTableColumn.FrozenSide side = root.getFrozenSide();
            List<RXTableColumn<S, ?>> target = side == RXTableColumn.FrozenSide.START ? start
                    : side == RXTableColumn.FrozenSide.END ? end : center;
            collectVisibleLeaves(root, true, target, columnsInTree);
        }
        start.addAll(center);
        start.addAll(end);
        visibleLeafColumns.setAll(start);
        List<RXTableColumn<S, ?>> gone = new ArrayList<>();
        for (RXTableColumn<S, ?> column : sortOrder) {
            if (!columnsInTree.contains(column)) {
                gone.add(column);
            }
        }
        if (!gone.isEmpty()) {
            sortOrder.removeAll(gone);
        }
    }

    // Reads every column's visible flag, shown or not, so each one keeps notifying the
    // structure listener on its next change.
    private static <S> void collectVisibleLeaves(RXTableColumn<S, ?> column, boolean shown,
                                                 List<RXTableColumn<S, ?>> leaves, Set<RXTableColumn<S, ?>> all) {
        all.add(column);
        boolean columnShown = column.isVisible() && shown;
        if (column.getColumns().isEmpty()) {
            if (columnShown) {
                leaves.add(column);
            }
        } else {
            for (RXTableColumn<S, ?> child : column.getColumns()) {
                collectVisibleLeaves(child, columnShown, leaves, all);
            }
        }
    }

    // ==================== Sort Order ====================

    private final ObservableList<RXTableColumn<S, ?>> sortOrder = FXCollections.observableArrayList();

    // Moved along the column tree by RXTableColumn.setTableView: a change to the sort
    // settings of a column in the sort order sorts again.
    final InvalidationListener columnSortListener = observable -> {
        // Reading the value lets the next change notify again.
        ((ReadOnlyProperty<?>) observable).getValue();
        if (sortOrder.contains(((ReadOnlyProperty<?>) observable).getBean())) {
            doSort();
        }
    };

    /**
     * The columns the table is sorted by, most significant first: rows that compare
     * equal by the first column are ordered by the second, and so on. An empty list
     * leaves the items in their current order. Every change sorts the table again, and
     * so does a change to the {@code sortable}, {@code sortType} or {@code comparator} of
     * a column in the list. Clicking a column header puts only that column in the list;
     * Shift-clicking adds it. A column removed from the table leaves the list.
     *
     * @return the sort order, never {@code null}
     */
    public final ObservableList<RXTableColumn<S, ?>> getSortOrder() {
        return sortOrder;
    }

    // ==================== Comparator (read-only) ====================

    private final ReadOnlyObjectWrapper<Comparator<S>> comparator = new ReadOnlyObjectWrapper<>(this, "comparator");

    /**
     * The comparator the table sorts with, built from the {@link #getSortOrder() sort
     * order} and replaced on every sort; {@code null} while the sort order is empty. To
     * show a {@link SortedList}, bind its comparator to this one and pass it as the
     * items: {@code sorted.comparatorProperty().bind(table.comparatorProperty())}.
     *
     * @return the read-only comparator property
     */
    public final ReadOnlyObjectProperty<Comparator<S>> comparatorProperty() {
        return comparator.getReadOnlyProperty();
    }

    /**
     * Returns the comparator the table sorts with.
     *
     * @return the comparator, or {@code null} while nothing is sorted
     */
    public final Comparator<S> getComparator() {
        return comparator.get();
    }

    private void setComparator(Comparator<S> value) {
        comparator.set(value);
    }

    // ==================== Sort Policy ====================

    private final ObjectProperty<Callback<RXTableView<S>, Boolean>> sortPolicy =
            new SimpleObjectProperty<>(this, "sortPolicy", RXTableView::sortItems) {
                @Override
                protected void invalidated() {
                    doSort();
                }
            };

    /**
     * Sorts the items after the {@link #comparatorProperty() comparator} has been built;
     * returns whether it succeeded. The initial policy sorts the items in place with the
     * comparator, which keeps the selection on the same items. When the items are a
     * {@link SortedList}, it leaves the sorting to the list and only succeeds if the
     * list's comparator is the table's. When a policy returns {@code false} or
     * {@code null}, the sort order and the sort types of its columns go back to how they
     * were after the last sort that succeeded. A {@code null} policy only builds the
     * comparator. Changing the policy sorts again.
     *
     * @return the sort policy property
     */
    public final ObjectProperty<Callback<RXTableView<S>, Boolean>> sortPolicyProperty() {
        return sortPolicy;
    }

    /**
     * Returns the sort policy.
     *
     * @return the sort policy, or {@code null}
     */
    public final Callback<RXTableView<S>, Boolean> getSortPolicy() {
        return sortPolicy.get();
    }

    /**
     * Sets the sort policy.
     *
     * @param value the sort policy, or {@code null} to only build the comparator
     */
    public final void setSortPolicy(Callback<RXTableView<S>, Boolean> value) {
        sortPolicy.set(value);
    }

    // ==================== Sorting ====================

    // The sort order and its directions after the last sort that succeeded, to go back
    // to when a sort fails.
    private final List<RXTableColumn<S, ?>> sortedColumns = new ArrayList<>();
    private final List<RXTableColumn.SortType> sortedTypes = new ArrayList<>();
    private boolean restoringSortOrder;

    /**
     * Builds the comparator from the sort order and runs the sort policy. The table
     * does this by itself whenever the sort order or the sort settings of a column in it
     * change; call it to sort again after the items changed.
     */
    public final void sort() {
        Comparator<S> previous = getComparator();
        setComparator(sortOrder.isEmpty() ? null : new ColumnComparator<>(sortOrder));
        Callback<RXTableView<S>, Boolean> policy = getSortPolicy();
        Boolean sorted = policy == null ? Boolean.TRUE : policy.call(this);
        if (Boolean.TRUE.equals(sorted)) {
            sortedColumns.clear();
            sortedTypes.clear();
            for (RXTableColumn<S, ?> column : sortOrder) {
                sortedColumns.add(column);
                sortedTypes.add(column.getSortType());
            }
        } else {
            restoreSortOrder(previous);
        }
    }

    private void doSort() {
        if (!restoringSortOrder) {
            sort();
        }
    }

    private void restoreSortOrder(Comparator<S> previous) {
        restoringSortOrder = true;
        try {
            List<RXTableColumn<S, ?>> restored = new ArrayList<>();
            for (int i = 0; i < sortedColumns.size(); i++) {
                RXTableColumn<S, ?> column = sortedColumns.get(i);
                if (columnsInTree.contains(column)) {
                    column.setSortType(sortedTypes.get(i));
                    restored.add(column);
                }
            }
            sortOrder.setAll(restored);
            setComparator(previous);
        } finally {
            restoringSortOrder = false;
        }
    }

    private static <S> Boolean sortItems(RXTableView<S> table) {
        ObservableList<S> list = table.getItems();
        if (list instanceof SortedList<S> sortedList) {
            return Objects.equals(sortedList.getComparator(), table.getComparator());
        }
        Comparator<S> order = table.getComparator();
        if (list == null || list.size() < 2 || order == null) {
            return true;
        }
        try {
            FXCollections.sort(list, order);
            return true;
        } catch (UnsupportedOperationException e) {
            return false;
        }
    }

    // The sort order as it was when the comparator was built: the sortable columns with
    // a comparator, each with its direction.
    private static final class ColumnComparator<S> implements Comparator<S> {

        private final List<RXTableColumn<S, ?>> columns = new ArrayList<>();
        private final List<Comparator<Object>> comparators = new ArrayList<>();
        private final List<Boolean> descending = new ArrayList<>();

        @SuppressWarnings("unchecked")
        ColumnComparator(List<RXTableColumn<S, ?>> order) {
            for (RXTableColumn<S, ?> column : order) {
                Comparator<?> columnComparator = column.getComparator();
                if (column.isSortable() && columnComparator != null) {
                    columns.add(column);
                    comparators.add((Comparator<Object>) columnComparator);
                    descending.add(column.getSortType() == RXTableColumn.SortType.DESCENDING);
                }
            }
        }

        @Override
        public int compare(S a, S b) {
            for (int i = 0; i < columns.size(); i++) {
                RXTableColumn<S, ?> column = columns.get(i);
                int result = comparators.get(i).compare(column.getCellData(a), column.getCellData(b));
                if (result != 0) {
                    return descending.get(i) ? -Integer.signum(result) : result;
                }
            }
            return 0;
        }
    }

    // ==================== Row Factory ====================

    private final ObjectProperty<Callback<RXTableView<S>, RXTableRow<S>>> rowFactory =
            new SimpleObjectProperty<>(this, "rowFactory");

    /**
     * Creates the rows. When {@code null}, the table uses a plain {@link RXTableRow}. A
     * custom row must keep {@code RXTableRowSkin} or a subclass of it as its skin: that
     * skin places the row's cells.
     *
     * @return the row-factory property
     */
    public final ObjectProperty<Callback<RXTableView<S>, RXTableRow<S>>> rowFactoryProperty() {
        return rowFactory;
    }

    /**
     * Returns the row factory.
     *
     * @return the row factory, or {@code null} for plain rows
     */
    public final Callback<RXTableView<S>, RXTableRow<S>> getRowFactory() {
        return rowFactory.get();
    }

    /**
     * Sets the row factory.
     *
     * @param value the row factory, or {@code null} for plain rows
     */
    public final void setRowFactory(Callback<RXTableView<S>, RXTableRow<S>> value) {
        rowFactory.set(value);
    }

    // ==================== Selection Model ====================

    private final ObjectProperty<MultipleSelectionModel<S>> selectionModel =
            new SimpleObjectProperty<>(this, "selectionModel", new RXIndexedSelectionModel<>(itemsProperty()));

    /**
     * The row selection model. Defaults to an {@link RXIndexedSelectionModel} in
     * single-selection mode; call {@code getSelectionModel().setSelectionMode(...)} for
     * multiple selection.
     *
     * @return the selection-model property
     */
    public final ObjectProperty<MultipleSelectionModel<S>> selectionModelProperty() {
        return selectionModel;
    }

    /**
     * Returns the selection model.
     *
     * @return the selection model, or {@code null} if it was cleared
     */
    public final MultipleSelectionModel<S> getSelectionModel() {
        return selectionModel.get();
    }

    /**
     * Sets the selection model.
     *
     * @param value the selection model, or {@code null} to turn selection off
     *              (the keyboard cursor and row activation keep working)
     */
    public final void setSelectionModel(MultipleSelectionModel<S> value) {
        selectionModel.set(value);
    }

    // ==================== Fixed Cell Size ====================

    private final DoubleProperty fixedCellSize = new StyleableDoubleProperty(DEFAULT_FIXED_CELL_SIZE) {
        @Override
        public CssMetaData<RXTableView<?>, Number> getCssMetaData() {
            return StyleableProperties.FIXED_CELL_SIZE;
        }

        @Override
        public Object getBean() {
            return RXTableView.this;
        }

        @Override
        public String getName() {
            return "fixedCellSize";
        }
    };

    /**
     * The height of every row, in pixels. Initial value is
     * {@link #DEFAULT_FIXED_CELL_SIZE}. A value that is not positive or not finite is
     * reserved for rows sized to their content, as on {@link RXListView}; rows of that
     * height are not supported yet, and such a value is treated as the default for now.
     * Styleable via {@code -fx-fixed-cell-size}, the same CSS property as on JavaFX's
     * {@code TableView}.
     *
     * @return the fixed-cell-size property
     */
    public final DoubleProperty fixedCellSizeProperty() {
        return fixedCellSize;
    }

    /**
     * Returns the row height.
     *
     * @return the row height
     */
    public final double getFixedCellSize() {
        return fixedCellSize.get();
    }

    /**
     * Sets the row height.
     *
     * @param value the row height
     */
    public final void setFixedCellSize(double value) {
        fixedCellSize.set(value);
    }

    // ==================== Placeholder ====================

    private final ObjectProperty<Node> placeholder = new SimpleObjectProperty<>(this, "placeholder");

    /**
     * Node shown below the header when the table has no items. {@code null} shows
     * nothing.
     *
     * @return the placeholder property
     */
    public final ObjectProperty<Node> placeholderProperty() {
        return placeholder;
    }

    /**
     * Returns the placeholder node.
     *
     * @return the placeholder node, or {@code null}
     */
    public final Node getPlaceholder() {
        return placeholder.get();
    }

    /**
     * Sets the placeholder node.
     *
     * @param value the placeholder node, or {@code null} for none
     */
    public final void setPlaceholder(Node value) {
        placeholder.set(value);
    }

    // ==================== Row Number Column ====================

    private final BooleanProperty rowNumberColumnVisible = new SimpleBooleanProperty(this, "rowNumberColumnVisible");

    /**
     * Whether a column of row numbers ({@code index + 1}) is shown before every other
     * column. It belongs to the table, not to {@link #getColumns()}: it stays frozen at the
     * start, and it is wide enough for the largest number. It is not sorted, resized,
     * copied or counted among the {@link #getVisibleLeafColumns() visible leaf columns}.
     * Its width is measured with the styles of the column; styles that come from the row,
     * such as those of a row factory or of a row style class, are not taken into account.
     * Defaults to {@code false}.
     *
     * @return the row-number-column-visible property
     */
    public final BooleanProperty rowNumberColumnVisibleProperty() {
        return rowNumberColumnVisible;
    }

    /**
     * Returns whether the row number column is shown.
     *
     * @return {@code true} if the row number column is shown
     */
    public final boolean isRowNumberColumnVisible() {
        return rowNumberColumnVisible.get();
    }

    /**
     * Sets whether the row number column is shown.
     *
     * @param value {@code true} to show the row number column
     */
    public final void setRowNumberColumnVisible(boolean value) {
        rowNumberColumnVisible.set(value);
    }

    // ==================== Selection Column ====================

    private final BooleanProperty selectionColumnVisible = new SimpleBooleanProperty(this, "selectionColumnVisible");

    /**
     * Whether a column of check boxes showing the row selection is shown, after the row
     * number column and before every other column. Like the row number column it belongs
     * to the table and stays frozen at the start. Under multiple selection its header has
     * a check box that selects all rows or none, and a plain click on a row checks or
     * unchecks that row only, as Space does, while the arrow keys move the cursor without
     * changing the selection. Under single selection the header is empty and a click
     * selects the row as usual. Defaults to {@code false}.
     *
     * @return the selection-column-visible property
     */
    public final BooleanProperty selectionColumnVisibleProperty() {
        return selectionColumnVisible;
    }

    /**
     * Returns whether the selection column is shown.
     *
     * @return {@code true} if the selection column is shown
     */
    public final boolean isSelectionColumnVisible() {
        return selectionColumnVisible.get();
    }

    /**
     * Sets whether the selection column is shown.
     *
     * @param value {@code true} to show the selection column
     */
    public final void setSelectionColumnVisible(boolean value) {
        selectionColumnVisible.set(value);
    }

    // ==================== Pinned Rows ====================

    private final ObservableList<S> pinnedTopItems = FXCollections.observableArrayList();

    /**
     * Items shown in rows pinned above the scrolling body, in this order. They are kept
     * apart from {@link #getItems()}: sorting and changes of the items leave them where
     * they are, and they are never selected or activated. Their rows come from the same
     * {@link #rowFactoryProperty() row factory} and column cell factories as the body,
     * and scroll sideways with it. A pinned row and its cells have the index {@code -1}:
     * read the item with {@code getItem()} or {@code getTableRow().getItem()}, and a
     * cell value with {@link RXTableColumn#getCellData(Object)}. To pin the first rows
     * of a list, move those items here. Every pinned row has its nodes, whether or not
     * the table is tall enough to show it: pin a few rows, not thousands.
     *
     * @return the pinned top items
     */
    public final ObservableList<S> getPinnedTopItems() {
        return pinnedTopItems;
    }

    private final ObservableList<S> pinnedBottomItems = FXCollections.observableArrayList();

    /**
     * Items shown in rows pinned below the scrolling body, above the
     * {@link #summaryRowVisibleProperty() summary row}, in this order. They behave as the
     * {@link #getPinnedTopItems() pinned top items} do.
     *
     * @return the pinned bottom items
     */
    public final ObservableList<S> getPinnedBottomItems() {
        return pinnedBottomItems;
    }

    // ==================== Summary Row ====================

    private final BooleanProperty summaryRowVisible = new SimpleBooleanProperty(this, "summaryRowVisible");

    /**
     * Whether a summary row is shown at the bottom of the table, below the pinned bottom
     * rows. Each column's cell in it shows the text its
     * {@link RXTableColumn#summaryFactoryProperty() summary factory} computes from the
     * items; it is empty for a column without one. Defaults to {@code false}.
     *
     * @return the summary-row-visible property
     */
    public final BooleanProperty summaryRowVisibleProperty() {
        return summaryRowVisible;
    }

    /**
     * Returns whether the summary row is shown.
     *
     * @return {@code true} if the summary row is shown
     */
    public final boolean isSummaryRowVisible() {
        return summaryRowVisible.get();
    }

    /**
     * Sets whether the summary row is shown.
     *
     * @param value {@code true} to show the summary row
     */
    public final void setSummaryRowVisible(boolean value) {
        summaryRowVisible.set(value);
    }

    // ==================== Smooth Scrolling ====================

    private final BooleanProperty smoothScrolling = new StyleableBooleanProperty(DEFAULT_SMOOTH_SCROLLING) {
        @Override
        public CssMetaData<RXTableView<?>, Boolean> getCssMetaData() {
            return StyleableProperties.SMOOTH_SCROLLING;
        }

        @Override
        public Object getBean() {
            return RXTableView.this;
        }

        @Override
        public String getName() {
            return "smoothScrolling";
        }
    };

    /**
     * Whether indirect wheel and trackpad input scrolls with a short smooth animation, in
     * both directions. When disabled, the input is applied immediately; inertia that the
     * platform sends after a trackpad flick still scrolls.
     * {@link #smoothScrollModeProperty() smoothScrollMode} and
     * {@link #wheelMultiplierProperty() wheelMultiplier} tune the scrolling. Styleable
     * via {@code -rx-smooth-scrolling}, so a stylesheet can turn it off, for example to
     * reduce motion.
     *
     * @return the smooth-scrolling property
     */
    public final BooleanProperty smoothScrollingProperty() {
        return smoothScrolling;
    }

    /**
     * Returns whether smooth scrolling is enabled.
     *
     * @return {@code true} when smooth scrolling is enabled
     */
    public final boolean isSmoothScrolling() {
        return smoothScrolling.get();
    }

    /**
     * Sets whether smooth scrolling is enabled.
     *
     * @param value {@code true} to enable smooth scrolling
     */
    public final void setSmoothScrolling(boolean value) {
        smoothScrolling.set(value);
    }

    // ==================== Smooth Scroll Mode ====================

    private final ObjectProperty<RXSmoothScrollMode> smoothScrollMode =
            new StyleableObjectProperty<>(RXSmoothScrollOptions.DEFAULT_MODE) {
                @Override
                public CssMetaData<RXTableView<?>, RXSmoothScrollMode> getCssMetaData() {
                    return StyleableProperties.SMOOTH_SCROLL_MODE;
                }

                @Override
                public Object getBean() {
                    return RXTableView.this;
                }

                @Override
                public String getName() {
                    return "smoothScrollMode";
                }
            };

    /**
     * Smooth animation mode used while smooth scrolling is enabled. A {@code null} value
     * is treated as {@link RXSmoothScrollOptions#DEFAULT_MODE}. Styleable via
     * {@code -rx-smooth-scroll-mode} ({@code momentum} or {@code target}).
     *
     * @return the smooth-scroll mode property
     */
    public final ObjectProperty<RXSmoothScrollMode> smoothScrollModeProperty() {
        return smoothScrollMode;
    }

    /**
     * Returns the smooth scroll mode.
     *
     * @return the smooth scroll mode, possibly {@code null}
     */
    public final RXSmoothScrollMode getSmoothScrollMode() {
        return smoothScrollMode.get();
    }

    /**
     * Sets the smooth scroll mode.
     *
     * @param value the mode, or {@code null} for the default
     */
    public final void setSmoothScrollMode(RXSmoothScrollMode value) {
        smoothScrollMode.set(value);
    }

    // ==================== Wheel Multiplier ====================

    private final DoubleProperty wheelMultiplier =
            new StyleableDoubleProperty(RXSmoothScrollOptions.DEFAULT_WHEEL_MULTIPLIER) {
                @Override
                public CssMetaData<RXTableView<?>, Number> getCssMetaData() {
                    return StyleableProperties.WHEEL_MULTIPLIER;
                }

                @Override
                public Object getBean() {
                    return RXTableView.this;
                }

                @Override
                public String getName() {
                    return "wheelMultiplier";
                }
            };

    /**
     * Multiplier applied to the distance of each wheel or trackpad scroll: {@code 2}
     * scrolls twice as far, {@code 0.5} half as far. A touch-screen drag is not scaled,
     * so the content stays under the finger. A non-finite value is treated as
     * {@link RXSmoothScrollOptions#DEFAULT_WHEEL_MULTIPLIER}. Styleable via
     * {@code -rx-wheel-multiplier}; write a plain number such as {@code 1.5}.
     *
     * @return the wheel-multiplier property
     */
    public final DoubleProperty wheelMultiplierProperty() {
        return wheelMultiplier;
    }

    /**
     * Returns the wheel multiplier.
     *
     * @return the wheel multiplier
     */
    public final double getWheelMultiplier() {
        return wheelMultiplier.get();
    }

    /**
     * Sets the wheel multiplier.
     *
     * @param value the wheel multiplier
     */
    public final void setWheelMultiplier(double value) {
        wheelMultiplier.set(value);
    }

    // ==================== Focused Index (read-only) ====================

    private final ReadOnlyIntegerWrapper focusedIndex = new ReadOnlyIntegerWrapper(this, "focusedIndex", -1);

    /**
     * The index of the row holding the keyboard cursor (the row the up and down arrow
     * keys move and {@code Enter} activates), or {@code -1} when none. The cursor belongs
     * to the skin and resets when the skin is replaced.
     *
     * @return the read-only focused-index property
     */
    public final ReadOnlyIntegerProperty focusedIndexProperty() {
        return focusedIndex.getReadOnlyProperty();
    }

    /**
     * Returns the index of the row holding the keyboard cursor.
     *
     * @return the focused index, or {@code -1} when none
     */
    public final int getFocusedIndex() {
        return focusedIndex.get();
    }

    private void setFocusedIndex(int value) {
        focusedIndex.set(value);
    }

    // ==================== Focused Column (read-only) ====================

    private final ReadOnlyObjectWrapper<RXTableColumn<S, ?>> focusedColumn =
            new ReadOnlyObjectWrapper<>(this, "focusedColumn");

    /**
     * The column of the cell holding the keyboard cursor in the
     * {@link #focusedIndexProperty() focused} row, or {@code null} while the cursor is on
     * the whole row. A click on a cell, or the left or right arrow key, puts the cursor on
     * a cell; the up and down keys keep its column. The arrow keys follow the columns as
     * they are shown, frozen ones included, and scroll the cell into view. It is one of the
     * {@link #getVisibleLeafColumns() visible leaf columns}, never the row number or
     * selection column. When it is hidden or removed, the cursor moves to the next column
     * after it that is still shown, else to the column now at its position, or the last
     * column. It is kept while no row holds the cursor. The cursor belongs to the skin
     * and resets when the skin is replaced.
     *
     * @return the read-only focused-column property
     */
    public final ReadOnlyObjectProperty<RXTableColumn<S, ?>> focusedColumnProperty() {
        return focusedColumn.getReadOnlyProperty();
    }

    /**
     * Returns the column of the cell holding the keyboard cursor.
     *
     * @return the focused column, or {@code null} while the cursor is on the whole row
     */
    public final RXTableColumn<S, ?> getFocusedColumn() {
        return focusedColumn.get();
    }

    private void setFocusedColumn(RXTableColumn<S, ?> value) {
        focusedColumn.set(value);
    }

    // ==================== Editable ====================

    private final BooleanProperty editable = new SimpleBooleanProperty(this, "editable", false) {
        @Override
        protected void invalidated() {
            if (!get()) {
                edit(-1, null);
            }
        }
    };

    /**
     * Whether cells of this table can be edited. A cell is edited only when this, its
     * column's {@link RXTableColumn#editableProperty() editable}, and the {@code editable}
     * of the cell and of its row are all {@code true}. The cells of a column without a
     * cell factory do not edit: give the column one whose cells do, such as
     * {@link RXTextFieldTableCell#forTableColumn()}. The pinned rows and the summary row
     * are never edited. Turning this off cancels an edit in progress. Defaults to
     * {@code false}.
     *
     * @return the editable property
     */
    public final BooleanProperty editableProperty() {
        return editable;
    }

    /**
     * Returns whether cells of this table can be edited.
     *
     * @return {@code true} if they can
     */
    public final boolean isEditable() {
        return editable.get();
    }

    /**
     * Sets whether cells of this table can be edited.
     *
     * @param value {@code true} to allow editing
     */
    public final void setEditable(boolean value) {
        editable.set(value);
    }

    // ==================== Editing Cell (read-only) ====================

    /**
     * The position of a cell being edited.
     *
     * @param index  the row index of the cell
     * @param column the column of the cell
     * @param <S>    the row item type
     */
    public record EditingCell<S>(int index, RXTableColumn<S, ?> column) {
    }

    private final ReadOnlyObjectWrapper<EditingCell<S>> editingCell =
            new ReadOnlyObjectWrapper<>(this, "editingCell");

    // The cell the skin is asked to start editing. It stays until the skin has taken it,
    // which is a layout pass later when the cell had no node yet.
    private final ObjectProperty<EditingCell<S>> editRequest = new SimpleObjectProperty<>(this, "editRequest");

    /**
     * The cell being edited, or {@code null} when none is. It is set once the cell has
     * started editing and cleared when the edit is committed or cancelled. While rows are
     * added, removed or sorted, the edit stays with its row item and the index here
     * follows it; when the item leaves the items the edit is cancelled.
     *
     * @return the read-only editing-cell property
     */
    public final ReadOnlyObjectProperty<EditingCell<S>> editingCellProperty() {
        return editingCell.getReadOnlyProperty();
    }

    /**
     * Returns the cell being edited.
     *
     * @return the position of the cell, or {@code null} when none is being edited
     */
    public final EditingCell<S> getEditingCell() {
        return editingCell.get();
    }

    // The cell that is editing, for commitEdit().
    private RXTableCell<S, ?> editingNode;

    // For the cells, which report the start and the end of their own edit.
    void setEditingCell(EditingCell<S> value, RXTableCell<S, ?> cell) {
        editingNode = cell;
        setEditingCell(value);
    }

    // For the cell whose edit ends: clears the position, and answers where the row is
    // then, or -1 when it has left. A listener of the position may change the items, such
    // as one that adds the rows it held back during the edit.
    int endEditing(int index, S item) {
        TrackedRow<S> row = new TrackedRow<>(item, index, itemsVersion);
        setEditingCell(null, null);
        return indexOf(row);
    }

    private void setEditingCell(EditingCell<S> value) {
        if (!Objects.equals(value, editingCell.get())) {
            editingCell.set(value);
        }
    }

    /**
     * Starts editing the cell of {@code column} in the row at {@code index}, as a
     * double-click on the cell does; {@code edit(-1, null)} cancels the edit in progress.
     * An edit of another cell in progress is cancelled first, and the keyboard cursor
     * moves to the cell that starts editing. Nothing starts when the table or the column
     * is not editable, the index is not a row of the items, the column is not among the
     * {@link #getVisibleLeafColumns() visible leaf columns}, or the cell itself declines.
     * A cell out of view is scrolled into view and starts editing in the next layout
     * pass; so does any cell while the table has not laid out a change of the items, such
     * as a row added in the same pulse. {@link #getEditingCell()} then still answers
     * {@code null} right after this call. Until that pass the request stays with the row
     * item that was at {@code index}: it follows the item when rows are added, removed or
     * sorted, and is dropped when the item leaves the items.
     *
     * @param index  the row index, or a negative value to cancel
     * @param column the column, or {@code null} to cancel
     */
    public void edit(int index, RXTableColumn<S, ?> column) {
        if (index < 0 || column == null) {
            editRequest.set(null);
            cancelEditing();
            return;
        }
        ObservableList<S> rows = getItems();
        if (!isEditable() || !column.isEditable() || rows == null || index >= rows.size()
                || !getVisibleLeafColumns().contains(column)) {
            return;
        }
        EditingCell<S> position = new EditingCell<>(index, column);
        if (position.equals(editingCell.get()) || position.equals(editRequest.get())) {
            return;
        }
        // Remembered before the edit in progress is cancelled: its handler may change
        // the items.
        TrackedRow<S> row = new TrackedRow<>(rows.get(index), index, itemsVersion);
        cancelEditing();
        requestEdit(row, column);
    }

    // Asks for the cell where its row is now, or for none when the row has left.
    private void requestEdit(TrackedRow<S> row, RXTableColumn<S, ?> column) {
        int index = indexOf(row);
        requestedRow = index < 0 ? null : new TrackedRow<>(getItems().get(index), index, itemsVersion);
        EditingCell<S> request = index < 0 ? null : new EditingCell<>(index, column);
        if (!Objects.equals(request, editRequest.get())) {
            editRequest.set(request);
        }
    }

    // Through the cell, which reports the position it ends at and clears it.
    private void cancelEditing() {
        if (editingNode != null && editingNode.isEditing()) {
            editingNode.cancelEdit();
        }
        editingCell.set(null);
    }

    // Counts the commits whose handlers have run, for the skin to show what they stored.
    private final ReadOnlyIntegerWrapper handledCommits = new ReadOnlyIntegerWrapper(this, "handledCommits");

    void commitHandled() {
        handledCommits.set(handledCommits.get() + 1);
    }

    /**
     * Ends the edit in progress with the value its editor holds, as the focus leaving
     * the editor does; does nothing when no cell is editing. For a handler that reads the
     * items without taking the focus from the editor: a menu item, a key combination, a
     * tool bar button that is not focus traversable.
     */
    public final void commitEdit() {
        if (editingNode != null && editingNode.isEditing()) {
            editingNode.commitValue();
        }
    }

    // ==================== Row Tracking ====================

    // The items list may outlive the table; a strong listener would keep the table
    // reachable from it.
    private final ListChangeListener<S> itemsListener = this::onItemsChanged;
    private final WeakListChangeListener<S> weakItemsListener = new WeakListChangeListener<>(itemsListener);
    // Counts the changes of the items. A row remembered at one count is at its index
    // while the count stands, and where its item is after that.
    private int itemsVersion;
    // The count at which the rows in view were bound: they show the items as they were
    // then, until the layout pass after a change binds them again.
    private int rowsVersion;
    // The commit whose handlers are running: the row of its edit, and how many changes
    // of the items they have made.
    private int committingIndex = -1;
    private S committingItem;
    private int commitChanges;
    // Set when the last commit made one change to the items, which put a new item in
    // the place of the edited row's: a handler that stores the value by replacing the
    // row item, as rows of records do. After more changes than that one, the rows may
    // have been loaded again and the item in that place may be another record.
    private Replacement<S> replacement;
    // The row of the press in progress, or of a control in a cell fired without one.
    private TrackedRow<S> pressedRow;
    // The row of the edit request, which follows its item.
    private TrackedRow<S> requestedRow;

    // A change of the items, or another list for null.
    private void onItemsChanged(ListChangeListener.Change<? extends S> change) {
        itemsVersion++;
        if (committingIndex >= 0) {
            replacement = ++commitChanges == 1 && change != null ? replacementIn(change) : null;
        }
        EditingCell<S> request = editRequest.get();
        if (request != null) {
            requestEdit(requestedRow, request.column());
        }
    }

    private Replacement<S> replacementIn(ListChangeListener.Change<? extends S> change) {
        if (!change.next() || !change.wasReplaced() || change.getFrom() != committingIndex
                || change.getRemovedSize() != 1 || change.getAddedSize() != 1
                || change.getRemoved().get(0) != committingItem) {
            return null;
        }
        S added = change.getAddedSubList().get(0);
        return change.next() ? null : new Replacement<>(committingItem, added, committingIndex);
    }

    // For the cell, around the handlers of its commit.
    void commitStarted(int index, S item) {
        committingIndex = index;
        committingItem = item;
        commitChanges = 0;
        replacement = null;
    }

    void commitEnded() {
        committingIndex = -1;
        committingItem = null;
    }

    // Remembers the row a press or a fired control acts on, or null for no row. Called
    // before anything that runs application code and may so change the items: ending
    // the edit of another cell, taking the focus.
    void setPressedRow(RXTableRow<S> row) {
        pressedRow = row == null || row.getIndex() < 0 ? null
                : new TrackedRow<>(row.getItem(), row.getIndex(), rowsVersion);
    }

    // For the skin, when a layout pass has bound the rows in view to the items.
    void rowsBound() {
        rowsVersion = itemsVersion;
    }

    // Whether the items have not changed since that pass.
    boolean areRowsBound() {
        return rowsVersion == itemsVersion;
    }

    // Where the pressed row is now, or -1 for no row.
    int pressedIndex() {
        return indexOf(pressedRow);
    }

    // Where a remembered row is now: its item, or the item a commit has put in its
    // place; -1 when it has left the items.
    private int indexOf(TrackedRow<S> row) {
        ObservableList<S> rows = getItems();
        if (row == null || rows == null) {
            return -1;
        }
        if (row.version() == itemsVersion) {
            return row.index();
        }
        int index = indexOfItem(rows, row.item(), row.index());
        return index >= 0 ? index : replacementIndexOf(row.item());
    }

    // Where the item is that the last commit put in the place of the given one, or -1
    // when that commit did not replace it.
    int replacementIndexOf(S item) {
        ObservableList<S> rows = getItems();
        if (rows == null || replacement == null || replacement.removed() != item) {
            return -1;
        }
        return indexOfItem(rows, replacement.added(), replacement.index());
    }

    // The index of this very item, looked for at the given index first.
    private static <S> int indexOfItem(List<S> rows, S item, int index) {
        if (index >= 0 && index < rows.size() && rows.get(index) == item) {
            return index;
        }
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i) == item) {
                return i;
            }
        }
        return -1;
    }

    // A row as a press or a request found it: its item, its index, and the count of the
    // changes of the items at which it had them.
    private record TrackedRow<S>(S item, int index, int version) {
    }

    private record Replacement<S>(S removed, S added, int index) {
    }

    // ==================== On Action ====================

    private ObjectProperty<EventHandler<RXTableViewActionEvent<S>>> onAction;

    /**
     * Handler invoked when a row is activated: by pressing {@code Enter} on the focused
     * row or by double-clicking a row. Where the cell under the cursor or the pointer can
     * be edited, {@code Enter} and the double-click start the edit instead.
     *
     * @return the on-action property
     */
    public final ObjectProperty<EventHandler<RXTableViewActionEvent<S>>> onActionProperty() {
        if (onAction == null) {
            onAction = new ObjectPropertyBase<>() {
                @Override
                protected void invalidated() {
                    setEventHandler(RXTableViewActionEvent.actionType(), get());
                }

                @Override
                public Object getBean() {
                    return RXTableView.this;
                }

                @Override
                public String getName() {
                    return "onAction";
                }
            };
        }
        return onAction;
    }

    /**
     * Returns the activation handler.
     *
     * @return the activation handler, or {@code null}
     */
    public final EventHandler<RXTableViewActionEvent<S>> getOnAction() {
        return onAction == null ? null : onAction.get();
    }

    /**
     * Sets the activation handler.
     *
     * @param value the activation handler, or {@code null} for none
     */
    public final void setOnAction(EventHandler<RXTableViewActionEvent<S>> value) {
        onActionProperty().set(value);
    }

    // ==================== On Filter Action ====================

    private ObjectProperty<EventHandler<RXTableFilterActionEvent<S>>> onFilterAction;

    /**
     * Handler invoked when the filter button in a column header is clicked (see
     * {@link RXTableColumn#filterButtonVisibleProperty()}). The event names the column
     * and the button, to anchor the application's filter to.
     *
     * @return the on-filter-action property
     */
    public final ObjectProperty<EventHandler<RXTableFilterActionEvent<S>>> onFilterActionProperty() {
        if (onFilterAction == null) {
            onFilterAction = new ObjectPropertyBase<>() {
                @Override
                protected void invalidated() {
                    setEventHandler(RXTableFilterActionEvent.filterActionType(), get());
                }

                @Override
                public Object getBean() {
                    return RXTableView.this;
                }

                @Override
                public String getName() {
                    return "onFilterAction";
                }
            };
        }
        return onFilterAction;
    }

    /**
     * Returns the filter button handler.
     *
     * @return the filter button handler, or {@code null}
     */
    public final EventHandler<RXTableFilterActionEvent<S>> getOnFilterAction() {
        return onFilterAction == null ? null : onFilterAction.get();
    }

    /**
     * Sets the filter button handler.
     *
     * @param value the filter button handler, or {@code null} for none
     */
    public final void setOnFilterAction(EventHandler<RXTableFilterActionEvent<S>> value) {
        onFilterActionProperty().set(value);
    }

    // ==================== Scrolling ====================

    private boolean pendingScroll;
    // >= 0 : scroll the row at this index per pendingScrollAlignment.
    // -1   : relative scroll by pendingScrollDelta pixels.
    private int pendingScrollIndex = -1;
    private double pendingScrollDelta;
    private RXScrollAlignment pendingScrollAlignment = RXScrollAlignment.NEAREST;
    private RXTableColumn<?, ?> pendingScrollColumn;

    /**
     * Scrolls the minimum distance needed to show the row at {@code index}; does nothing
     * if it is fully visible already.
     *
     * @param index the row index; out-of-range values are clamped during layout
     */
    public final void scrollTo(int index) {
        scrollTo(index, RXScrollAlignment.NEAREST);
    }

    /**
     * Scrolls so the row at {@code index} lands with the given alignment. The request is
     * applied on the next layout pass and replaces an earlier vertical request.
     *
     * @param index     the row index; out-of-range values are clamped during layout
     * @param alignment where the row should land; {@code null} is treated as
     *                  {@link RXScrollAlignment#NEAREST}
     */
    public final void scrollTo(int index, RXScrollAlignment alignment) {
        pendingScroll = true;
        // Clamp negatives at entry: -1 is the relative-delta sentinel, not a target.
        pendingScrollIndex = Math.max(0, index);
        pendingScrollDelta = 0.0;
        pendingScrollAlignment = alignment == null ? RXScrollAlignment.NEAREST : alignment;
        requestLayout();
    }

    /**
     * Scrolls the minimum distance needed to show the row of {@code item}. Does nothing
     * when the item is not in the items list.
     *
     * @param item the row item
     */
    public final void scrollTo(S item) {
        ObservableList<S> list = getItems();
        int index = list == null ? -1 : list.indexOf(item);
        if (index >= 0) {
            scrollTo(index);
        }
    }

    /**
     * Scrolls horizontally the minimum distance needed to show {@code column}; for a
     * group, its children. A column wider than the visible area is aligned to its start.
     * Does nothing when the column is not shown. The request is applied on the next
     * layout pass.
     *
     * @param column the column to show
     */
    public final void scrollToColumn(RXTableColumn<S, ?> column) {
        pendingScrollColumn = column;
        requestLayout();
    }

    /**
     * Scrolls the rows by a relative pixel delta (positive scrolls down), clamped to the
     * scrollable range on the next layout pass. Calls before a layout pass add up.
     *
     * @param deltaY the signed pixel delta
     */
    public final void scrollBy(double deltaY) {
        if (!Double.isFinite(deltaY)) {
            return;
        }
        pendingScroll = true;
        pendingScrollIndex = -1;
        pendingScrollDelta += deltaY;
        requestLayout();
    }

    private void clearPendingScroll() {
        pendingScroll = false;
        pendingScrollIndex = -1;
        pendingScrollDelta = 0.0;
    }

    // ==================== Column auto fit ====================

    private final List<RXTableColumn<S, ?>> pendingAutoFit = new ArrayList<>();

    /**
     * Fits the width of a shown leaf column to its header, with room for its sort arrow,
     * and to its cells in the rows in view at the current scroll position, the pinned
     * rows and the summary row, on the next layout pass. Body rows out of view are not
     * measured; a scroll requested before the same pass is applied after the measuring,
     * so the rows measured are those in view before it. A table that has rows but no
     * height yet fits the column on the first pass that shows them. Like a drag of the
     * column's edge, it sets the column's {@code prefWidth} (within its {@code minWidth}
     * and {@code maxWidth}) and sets its {@code flexGrow} to {@code 0}. It does not
     * check {@code resizable}, which only limits the user. Does nothing for a group, a
     * column that is not shown, or a column whose {@code prefWidth} or {@code flexGrow}
     * is bound.
     *
     * <p>The cells are measured with the styles of their column; styles that come from
     * the row, such as those of a row factory or of a row style class, are not taken into
     * account. A cell of a {@link RXTableColumn#cellFactoryProperty() cell factory} is
     * measured by binding a spare cell of the factory to each row: a cell that shows a
     * node taken from the row item, rather than a node of its own, loses that node from
     * the cell in view.
     *
     * @param column the column to fit
     */
    public final void autoFitColumn(RXTableColumn<S, ?> column) {
        if (column != null && !pendingAutoFit.contains(column)) {
            pendingAutoFit.add(column);
            requestLayout();
        }
    }

    // ==================== Copy ====================

    /**
     * Copies the selected rows to the clipboard as tab-separated text, the way the
     * shortcut ({@code Ctrl+C}, {@code Cmd+C} on macOS) does: one line per row, top to
     * bottom, and one field per {@link #getVisibleLeafColumns() visible leaf column}, in
     * the order shown, without the header. A field is the cell value through the
     * column's {@link RXTableColumn#converterProperty() converter}, or its
     * {@code toString()}; a {@code null} value or a node is an empty field. A field with
     * a tab, a line break or a double quote is put in double quotes, with its quotes
     * doubled, as spreadsheets expect. Does nothing while no row is selected. Give a
     * column whose value is not meant as text, such as a column of action buttons that
     * takes the row item as its value, a converter that returns an empty string.
     */
    public final void copy() {
        MultipleSelectionModel<S> sm = getSelectionModel();
        ObservableList<S> list = getItems();
        if (sm == null || list == null || sm.getSelectedIndices().isEmpty()) {
            return;
        }
        List<Integer> rows = new ArrayList<>(sm.getSelectedIndices());
        Collections.sort(rows);
        StringBuilder text = new StringBuilder();
        boolean firstRow = true;
        for (int index : rows) {
            if (index < 0 || index >= list.size()) {
                continue;
            }
            // Not the text length: a row whose fields are all empty adds nothing to it.
            if (!firstRow) {
                text.append('\n');
            }
            firstRow = false;
            S item = list.get(index);
            for (int c = 0; c < visibleLeafColumns.size(); c++) {
                if (c > 0) {
                    text.append('\t');
                }
                text.append(field(visibleLeafColumns.get(c), item));
            }
        }
        ClipboardContent content = new ClipboardContent();
        content.putString(text.toString());
        Clipboard.getSystemClipboard().setContent(content);
    }

    private static <S, T> String field(RXTableColumn<S, T> column, S item) {
        T value = column.getCellData(item);
        if (value == null || value instanceof Node) {
            return "";
        }
        StringConverter<T> converter = column.getConverter();
        String text = converter != null ? converter.toString(value) : value.toString();
        if (text == null) {
            return "";
        }
        if (text.indexOf('\t') >= 0 || text.indexOf('\n') >= 0 || text.indexOf('\r') >= 0 || text.indexOf('"') >= 0) {
            return '"' + text.replace("\"", "\"\"") + '"';
        }
        return text;
    }

    // ==================== CSS Metadata ====================

    private static class StyleableProperties {

        private static final CssMetaData<RXTableView<?>, Number> FIXED_CELL_SIZE =
                new CssMetaData<>("-fx-fixed-cell-size", SizeConverter.getInstance(), DEFAULT_FIXED_CELL_SIZE) {
                    @Override
                    public boolean isSettable(RXTableView<?> node) {
                        return !node.fixedCellSize.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXTableView<?> node) {
                        return (StyleableProperty<Number>) node.fixedCellSizeProperty();
                    }
                };

        private static final CssMetaData<RXTableView<?>, Boolean> SMOOTH_SCROLLING =
                new CssMetaData<>("-rx-smooth-scrolling", BooleanConverter.getInstance(), DEFAULT_SMOOTH_SCROLLING) {
                    @Override
                    public boolean isSettable(RXTableView<?> node) {
                        return !node.smoothScrolling.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXTableView<?> node) {
                        return (StyleableProperty<Boolean>) node.smoothScrollingProperty();
                    }
                };

        private static final CssMetaData<RXTableView<?>, RXSmoothScrollMode> SMOOTH_SCROLL_MODE =
                new CssMetaData<>("-rx-smooth-scroll-mode", new EnumConverter<>(RXSmoothScrollMode.class),
                        RXSmoothScrollOptions.DEFAULT_MODE) {
                    @Override
                    public boolean isSettable(RXTableView<?> node) {
                        return !node.smoothScrollMode.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<RXSmoothScrollMode> getStyleableProperty(RXTableView<?> node) {
                        return (StyleableProperty<RXSmoothScrollMode>) node.smoothScrollModeProperty();
                    }
                };

        private static final CssMetaData<RXTableView<?>, Number> WHEEL_MULTIPLIER =
                new CssMetaData<>("-rx-wheel-multiplier", SizeConverter.getInstance(),
                        RXSmoothScrollOptions.DEFAULT_WHEEL_MULTIPLIER) {
                    @Override
                    public boolean isSettable(RXTableView<?> node) {
                        return !node.wheelMultiplier.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXTableView<?> node) {
                        return (StyleableProperty<Number>) node.wheelMultiplierProperty();
                    }
                };

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static {
            List<CssMetaData<? extends Styleable, ?>> styleables = new ArrayList<>(Control.getClassCssMetaData());
            Collections.addAll(styleables, FIXED_CELL_SIZE, SMOOTH_SCROLLING, SMOOTH_SCROLL_MODE, WHEEL_MULTIPLIER);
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

    /** {@inheritDoc} */
    @Override
    public List<CssMetaData<? extends Styleable, ?>> getControlCssMetaData() {
        return getClassCssMetaData();
    }
}
