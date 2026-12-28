package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXTableCellEditEvent;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyDoubleProperty;
import javafx.beans.property.ReadOnlyDoubleWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.beans.value.ObservableValue;
import javafx.beans.value.WritableValue;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.ObservableSet;
import javafx.css.CssMetaData;
import javafx.css.PseudoClass;
import javafx.css.Styleable;
import javafx.event.EventHandler;
import javafx.scene.Node;
import javafx.util.Callback;
import javafx.util.StringConverter;
import java.text.Collator;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/**
 * A column of an {@link RXTableView}. A column is a model object, not a node: it holds
 * the header text, the width limits and the factories that turn a row item into cell
 * content. Columns nest: a column with child {@link #getColumns() columns} is a group
 * whose header spans its children, and only the leaf columns (those without children)
 * show cells.
 *
 * <p>The property names follow JavaFX's {@code TableColumn}, so moving a table over is
 * mostly a matter of changing the class names.
 *
 * @param <S> the row item type of the owning table
 * @param <T> the type of the values in this column's cells
 */
public class RXTableColumn<S, T> implements Styleable {

    private static final String DEFAULT_STYLE_CLASS = "rx-table-column";

    private static final double DEFAULT_MIN_WIDTH = 10.0;
    private static final double DEFAULT_PREF_WIDTH = 80.0;
    private static final double DEFAULT_MAX_WIDTH = 5000.0;

    // Nulls first; values of one class in their natural order, strings with the collator
    // of the default locale at the time of the comparison; anything else by its string
    // form.
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static final Comparator<Object> DEFAULT_COMPARATOR = (a, b) -> {
        if (a == null || b == null) {
            return a == null ? (b == null ? 0 : -1) : 1;
        }
        if (a instanceof String x && b instanceof String y) {
            return Collator.getInstance().compare(x, y);
        }
        if (a instanceof Comparable && a.getClass().isAssignableFrom(b.getClass())) {
            return ((Comparable) a).compareTo(b);
        }
        return Collator.getInstance().compare(a.toString(), b.toString());
    };

    // ==================== Constructors ====================

    /**
     * Creates a column without header text.
     */
    public RXTableColumn() {
        this("");
    }

    /**
     * Creates a column with the given header text.
     *
     * @param text the header text
     */
    public RXTableColumn(String text) {
        setText(text);
        styleClass.add(DEFAULT_STYLE_CLASS);
        columns.addListener((ListChangeListener<RXTableColumn<S, ?>>) this::onChildrenChanged);
    }

    // ==================== Text ====================

    private final StringProperty text = new SimpleStringProperty(this, "text", "");

    /**
     * The text shown in this column's header.
     *
     * @return the text property
     */
    public final StringProperty textProperty() {
        return text;
    }

    /**
     * Returns the header text.
     *
     * @return the header text, possibly {@code null}
     */
    public final String getText() {
        return text.get();
    }

    /**
     * Sets the header text.
     *
     * @param value the header text
     */
    public final void setText(String value) {
        text.set(value);
    }

    // ==================== Graphic ====================

    private final ObjectProperty<Node> graphic = new SimpleObjectProperty<>(this, "graphic");

    /**
     * A node shown in this column's header next to the text.
     *
     * @return the graphic property
     */
    public final ObjectProperty<Node> graphicProperty() {
        return graphic;
    }

    /**
     * Returns the header graphic.
     *
     * @return the header graphic, or {@code null}
     */
    public final Node getGraphic() {
        return graphic.get();
    }

    /**
     * Sets the header graphic.
     *
     * @param value the header graphic, or {@code null} for none
     */
    public final void setGraphic(Node value) {
        graphic.set(value);
    }

    // ==================== Child columns ====================

    private final ObservableList<RXTableColumn<S, ?>> columns = FXCollections.observableArrayList();

    /**
     * The child columns. A column with children is a group: its header spans the headers
     * of its visible children and it shows no cells of its own.
     *
     * @return the child columns, never {@code null}
     */
    public final ObservableList<RXTableColumn<S, ?>> getColumns() {
        return columns;
    }

    private void onChildrenChanged(ListChangeListener.Change<? extends RXTableColumn<S, ?>> change) {
        while (change.next()) {
            for (RXTableColumn<S, ?> removed : change.getRemoved()) {
                // A column moved within the list is reported as removed and added.
                if (removed.getParentColumn() == this && !columns.contains(removed)) {
                    removed.setParentColumn(null);
                    removed.setTableView(null);
                }
            }
            for (RXTableColumn<S, ?> added : change.getAddedSubList()) {
                added.setParentColumn(this);
                added.setTableView(getTableView());
            }
        }
    }

    // ==================== Parent column (read-only) ====================

    private final ReadOnlyObjectWrapper<RXTableColumn<S, ?>> parentColumn =
            new ReadOnlyObjectWrapper<>(this, "parentColumn");

    /**
     * The group column this column is a child of, or {@code null} for a root column.
     *
     * @return the read-only parent-column property
     */
    public final ReadOnlyObjectProperty<RXTableColumn<S, ?>> parentColumnProperty() {
        return parentColumn.getReadOnlyProperty();
    }

    /**
     * Returns the group column this column is a child of.
     *
     * @return the parent column, or {@code null} for a root column
     */
    public final RXTableColumn<S, ?> getParentColumn() {
        return parentColumn.get();
    }

    void setParentColumn(RXTableColumn<S, ?> value) {
        parentColumn.set(value);
    }

    // ==================== Table view (read-only) ====================

    private final ReadOnlyObjectWrapper<RXTableView<S>> tableView = new ReadOnlyObjectWrapper<>(this, "tableView");

    /**
     * The table this column belongs to, directly or through its group columns.
     *
     * @return the read-only table-view property
     */
    public final ReadOnlyObjectProperty<RXTableView<S>> tableViewProperty() {
        return tableView.getReadOnlyProperty();
    }

    /**
     * Returns the table this column belongs to.
     *
     * @return the owning table, or {@code null} while the column is not in a table
     */
    public final RXTableView<S> getTableView() {
        return tableView.get();
    }

    // Attaches the whole subtree to the table, moving the table's structure listener
    // with it so the table notices changes anywhere in its column tree.
    void setTableView(RXTableView<S> value) {
        RXTableView<S> old = tableView.get();
        if (old == value) {
            return;
        }
        if (old != null) {
            columns.removeListener(old.columnStructureListener);
            visible.removeListener(old.columnStructureListener);
            frozenSide.removeListener(old.columnStructureListener);
            sortable.removeListener(old.columnSortListener);
            sortType.removeListener(old.columnSortListener);
            comparator.removeListener(old.columnSortListener);
        }
        tableView.set(value);
        if (value != null) {
            columns.addListener(value.columnStructureListener);
            visible.addListener(value.columnStructureListener);
            frozenSide.addListener(value.columnStructureListener);
            sortable.addListener(value.columnSortListener);
            sortType.addListener(value.columnSortListener);
            comparator.addListener(value.columnSortListener);
        }
        for (RXTableColumn<S, ?> child : columns) {
            child.setTableView(value);
        }
    }

    // ==================== Visible ====================

    private final BooleanProperty visible = new SimpleBooleanProperty(this, "visible", true);

    /**
     * Whether this column is shown. Hiding a group hides all of its children.
     *
     * @return the visible property
     */
    public final BooleanProperty visibleProperty() {
        return visible;
    }

    /**
     * Returns whether this column is shown.
     *
     * @return {@code true} if the column is shown
     */
    public final boolean isVisible() {
        return visible.get();
    }

    /**
     * Sets whether this column is shown.
     *
     * @param value {@code true} to show the column
     */
    public final void setVisible(boolean value) {
        visible.set(value);
    }

    // ==================== Frozen Side ====================

    private final ObjectProperty<FrozenSide> frozenSide =
            new SimpleObjectProperty<>(this, "frozenSide", FrozenSide.NONE);

    /**
     * Which edge of the table this column stays at while the other columns scroll
     * sideways. Only root columns can be frozen; a frozen group keeps all of its children
     * together, and the value of a nested column is ignored. Frozen columns are shown at
     * their edge in the order of the root columns, before ({@code START}) or after
     * ({@code END}) the scrolling ones. {@code null} means {@code NONE}.
     *
     * <p>When the frozen columns would leave no room for the scrolling ones, the table
     * scrolls the {@code END} columns with the others, and if that is not enough, the
     * {@code START} columns too; it freezes them again once there is room. The property
     * keeps its value either way.
     *
     * @return the frozen side property
     */
    public final ObjectProperty<FrozenSide> frozenSideProperty() {
        return frozenSide;
    }

    /**
     * Returns the edge this column is frozen at.
     *
     * @return the frozen side, possibly {@code null}
     */
    public final FrozenSide getFrozenSide() {
        return frozenSide.get();
    }

    /**
     * Sets the edge this column is frozen at.
     *
     * @param value the frozen side; {@code null} means {@code NONE}
     */
    public final void setFrozenSide(FrozenSide value) {
        frozenSide.set(value);
    }

    // ==================== Min Width ====================

    private final DoubleProperty minWidth = new SimpleDoubleProperty(this, "minWidth", DEFAULT_MIN_WIDTH);

    /**
     * The smallest width the table lays this column out at, in pixels. Initial value is
     * {@code 10}. Only leaf columns use it; a group is as wide as its visible children.
     *
     * @return the min-width property
     */
    public final DoubleProperty minWidthProperty() {
        return minWidth;
    }

    /**
     * Returns the minimum width.
     *
     * @return the minimum width
     */
    public final double getMinWidth() {
        return minWidth.get();
    }

    /**
     * Sets the minimum width.
     *
     * @param value the minimum width
     */
    public final void setMinWidth(double value) {
        minWidth.set(value);
    }

    // ==================== Pref Width ====================

    private final DoubleProperty prefWidth = new SimpleDoubleProperty(this, "prefWidth", DEFAULT_PREF_WIDTH);

    /**
     * The width the table lays this column out at before any extra space is shared out
     * by {@link #flexGrowProperty() flexGrow}, in pixels, kept within
     * {@link #minWidthProperty() minWidth} and {@link #maxWidthProperty() maxWidth}.
     * Initial value is {@code 80}. Only leaf columns use it. Resizing the column by its
     * header edge, or fitting it to its content, writes this property; while it is bound,
     * the column cannot be resized or fitted.
     *
     * @return the pref-width property
     */
    public final DoubleProperty prefWidthProperty() {
        return prefWidth;
    }

    /**
     * Returns the preferred width.
     *
     * @return the preferred width
     */
    public final double getPrefWidth() {
        return prefWidth.get();
    }

    /**
     * Sets the preferred width.
     *
     * @param value the preferred width
     */
    public final void setPrefWidth(double value) {
        prefWidth.set(value);
    }

    // ==================== Max Width ====================

    private final DoubleProperty maxWidth = new SimpleDoubleProperty(this, "maxWidth", DEFAULT_MAX_WIDTH);

    /**
     * The largest width the table lays this column out at, in pixels. Initial value is
     * {@code 5000}. Only leaf columns use it.
     *
     * @return the max-width property
     */
    public final DoubleProperty maxWidthProperty() {
        return maxWidth;
    }

    /**
     * Returns the maximum width.
     *
     * @return the maximum width
     */
    public final double getMaxWidth() {
        return maxWidth.get();
    }

    /**
     * Sets the maximum width.
     *
     * @param value the maximum width
     */
    public final void setMaxWidth(double value) {
        maxWidth.set(value);
    }

    // ==================== Flex Grow ====================

    private final DoubleProperty flexGrow = new SimpleDoubleProperty(this, "flexGrow", 0.0);

    /**
     * This column's share of the width left over when the leaf columns together are
     * narrower than the table, with the meaning of CSS {@code flex-grow}: the space is
     * shared out among the columns with a positive value in proportion to it, and a
     * column that reaches its {@link #maxWidthProperty() maxWidth} hands the rest on to
     * the others. Initial value is {@code 0}: the column keeps its preferred width.
     * When the columns are wider than the table nothing shrinks; a horizontal scroll
     * bar appears instead. Only leaf columns use it. Once the user resizes the column or
     * fits it to its content, it takes the width it was given and this property is set to
     * {@code 0}, so the column stops growing with the table; set it again to make the
     * column grow. While it is bound, the column cannot be resized or fitted.
     *
     * @return the flex-grow property
     */
    public final DoubleProperty flexGrowProperty() {
        return flexGrow;
    }

    /**
     * Returns the flex-grow share.
     *
     * @return the flex-grow share
     */
    public final double getFlexGrow() {
        return flexGrow.get();
    }

    /**
     * Sets the flex-grow share.
     *
     * @param value the flex-grow share; {@code 0} or less does not grow
     */
    public final void setFlexGrow(double value) {
        flexGrow.set(value);
    }

    // ==================== Width (read-only) ====================

    private final ReadOnlyDoubleWrapper width = new ReadOnlyDoubleWrapper(this, "width", 0.0);

    /**
     * The width the table last laid this column out at, in pixels: a leaf column's own
     * width, or for a group the sum of its visible children. {@code 0} until the column
     * has been laid out; a column that is hidden or removed keeps its last width.
     *
     * @return the read-only width property
     */
    public final ReadOnlyDoubleProperty widthProperty() {
        return width.getReadOnlyProperty();
    }

    /**
     * Returns the width the table last laid this column out at.
     *
     * @return the laid-out width
     */
    public final double getWidth() {
        return width.get();
    }

    void setWidth(double value) {
        width.set(value);
    }

    // ==================== Resizable ====================

    private final BooleanProperty resizable = new SimpleBooleanProperty(this, "resizable", true);

    /**
     * Whether the user can change this column's width by dragging the edge of its
     * header, or fit it to its content by double-clicking that edge. Dragging the edge of
     * a group resizes the group's outermost leaf on that side. Either gesture sets the
     * {@link #prefWidthProperty() prefWidth} and clears the
     * {@link #flexGrowProperty() flexGrow} of the column; set it to {@code false} for a
     * column whose width the user must not change. A column whose {@code prefWidth} or
     * {@code flexGrow} is bound cannot be resized either. Only leaf columns use it.
     *
     * @return the resizable property
     */
    public final BooleanProperty resizableProperty() {
        return resizable;
    }

    /**
     * Returns whether the user can resize this column.
     *
     * @return {@code true} if the column can be resized
     */
    public final boolean isResizable() {
        return resizable.get();
    }

    /**
     * Sets whether the user can resize this column.
     *
     * @param value {@code true} to let the user resize the column
     */
    public final void setResizable(boolean value) {
        resizable.set(value);
    }

    // ==================== Reorderable ====================

    private final BooleanProperty reorderable = new SimpleBooleanProperty(this, "reorderable", true);

    /**
     * Whether the user can move this column by dragging its header. A column moves only
     * among its siblings: a root column among the root columns frozen at the same
     * {@link #frozenSideProperty() side}, a nested column within its group, and a group
     * with all of its children. Dropping a column reorders the list that holds it, the
     * table's {@link RXTableView#getColumns() columns} or the group's
     * {@link #getColumns() columns}; changing those lists in code works either way. Other
     * columns can still be dropped on either side of a column that is not reorderable.
     *
     * @return the reorderable property
     */
    public final BooleanProperty reorderableProperty() {
        return reorderable;
    }

    /**
     * Returns whether the user can move this column by dragging its header.
     *
     * @return {@code true} if the column can be reordered
     */
    public final boolean isReorderable() {
        return reorderable.get();
    }

    /**
     * Sets whether the user can move this column by dragging its header.
     *
     * @param value {@code true} to let the user reorder the column
     */
    public final void setReorderable(boolean value) {
        reorderable.set(value);
    }

    // ==================== Sortable ====================

    private final BooleanProperty sortable = new SimpleBooleanProperty(this, "sortable", true);

    /**
     * Whether this column takes part in sorting. Clicking the header of a sortable leaf
     * column sorts the table by it; a column that is not sortable is skipped while it is
     * in the table's {@link RXTableView#getSortOrder() sort order}.
     *
     * @return the sortable property
     */
    public final BooleanProperty sortableProperty() {
        return sortable;
    }

    /**
     * Returns whether this column takes part in sorting.
     *
     * @return {@code true} if the column is sortable
     */
    public final boolean isSortable() {
        return sortable.get();
    }

    /**
     * Sets whether this column takes part in sorting.
     *
     * @param value {@code true} to let the column sort the table
     */
    public final void setSortable(boolean value) {
        sortable.set(value);
    }

    // ==================== Sort Type ====================

    private final ObjectProperty<SortType> sortType =
            new SimpleObjectProperty<>(this, "sortType", SortType.ASCENDING);

    /**
     * The direction this column sorts in while it is in the table's
     * {@link RXTableView#getSortOrder() sort order}. Initial value is
     * {@code ASCENDING}; {@code null} means {@code ASCENDING}.
     *
     * @return the sort type property
     */
    public final ObjectProperty<SortType> sortTypeProperty() {
        return sortType;
    }

    /**
     * Returns the sort direction.
     *
     * @return the sort direction, possibly {@code null}
     */
    public final SortType getSortType() {
        return sortType.get();
    }

    /**
     * Sets the sort direction.
     *
     * @param value the sort direction; {@code null} means {@code ASCENDING}
     */
    public final void setSortType(SortType value) {
        sortType.set(value);
    }

    // ==================== Comparator ====================

    private final ObjectProperty<Comparator<T>> comparator =
            new SimpleObjectProperty<>(this, "comparator", defaultComparator());

    /**
     * Compares two cell values of this column when the table sorts by it. The initial
     * comparator puts {@code null} first, compares values of the same class in their
     * natural order (strings with the collator of the default locale) and anything else
     * by its string form. A {@code null} comparator leaves the column out of sorting, as
     * if it were not sortable.
     *
     * @return the comparator property
     */
    public final ObjectProperty<Comparator<T>> comparatorProperty() {
        return comparator;
    }

    /**
     * Returns the comparator.
     *
     * @return the comparator, or {@code null}
     */
    public final Comparator<T> getComparator() {
        return comparator.get();
    }

    /**
     * Sets the comparator.
     *
     * @param value the comparator, or {@code null} to leave the column out of sorting
     */
    public final void setComparator(Comparator<T> value) {
        comparator.set(value);
    }

    @SuppressWarnings("unchecked")
    private static <T> Comparator<T> defaultComparator() {
        return (Comparator<T>) DEFAULT_COMPARATOR;
    }

    // ==================== Filter Button Visible ====================

    private final BooleanProperty filterButtonVisible = new SimpleBooleanProperty(this, "filterButtonVisible");

    /**
     * Whether the header of this column shows a filter button. Clicking it fires the
     * table's {@link RXTableView#onFilterActionProperty() onFilterAction}; the table has
     * no filter of its own. Only leaf columns show it.
     *
     * @return the filter-button-visible property
     */
    public final BooleanProperty filterButtonVisibleProperty() {
        return filterButtonVisible;
    }

    /**
     * Returns whether the header shows a filter button.
     *
     * @return {@code true} if the filter button is shown
     */
    public final boolean isFilterButtonVisible() {
        return filterButtonVisible.get();
    }

    /**
     * Sets whether the header shows a filter button.
     *
     * @param value {@code true} to show the filter button
     */
    public final void setFilterButtonVisible(boolean value) {
        filterButtonVisible.set(value);
    }

    // ==================== Filtered ====================

    private final BooleanProperty filtered = new SimpleBooleanProperty(this, "filtered");

    /**
     * Whether the application currently filters the rows by this column. The table only
     * shows it: the filter button has the {@code :filtered} pseudo-class while it is
     * {@code true}.
     *
     * @return the filtered property
     */
    public final BooleanProperty filteredProperty() {
        return filtered;
    }

    /**
     * Returns whether the rows are filtered by this column.
     *
     * @return {@code true} if the column is marked as filtered
     */
    public final boolean isFiltered() {
        return filtered.get();
    }

    /**
     * Sets whether the rows are filtered by this column.
     *
     * @param value {@code true} to mark the column as filtered
     */
    public final void setFiltered(boolean value) {
        filtered.set(value);
    }

    // ==================== Cell Value Factory ====================

    private final ObjectProperty<Callback<CellDataFeatures<S, T>, ObservableValue<T>>> cellValueFactory =
            new SimpleObjectProperty<>(this, "cellValueFactory");

    /**
     * Turns a row item into the value shown in this column, as an observable value so
     * the cell follows later changes. Typical forms are
     * {@code features -> features.getValue().nameProperty()} or, for a plain getter,
     * {@code features -> new ReadOnlyObjectWrapper<>(features.getValue().getName())}.
     * When {@code null}, the cells of this column are empty.
     *
     * @return the cell-value-factory property
     */
    public final ObjectProperty<Callback<CellDataFeatures<S, T>, ObservableValue<T>>> cellValueFactoryProperty() {
        return cellValueFactory;
    }

    /**
     * Returns the cell value factory.
     *
     * @return the cell value factory, or {@code null}
     */
    public final Callback<CellDataFeatures<S, T>, ObservableValue<T>> getCellValueFactory() {
        return cellValueFactory.get();
    }

    /**
     * Sets the cell value factory.
     *
     * @param value the cell value factory, or {@code null} for empty cells
     */
    public final void setCellValueFactory(Callback<CellDataFeatures<S, T>, ObservableValue<T>> value) {
        cellValueFactory.set(value);
    }

    // ==================== Cell Factory ====================

    private final ObjectProperty<Callback<RXTableColumn<S, T>, RXTableCell<S, T>>> cellFactory =
            new SimpleObjectProperty<>(this, "cellFactory");

    /**
     * Creates the cells of this column. When {@code null}, the table uses its default
     * cell, which shows the value as text through the {@link #converterProperty()
     * converter}, or shows the value itself when it is a {@link Node}.
     *
     * <p>A cell made by this factory stays with this column: the table drops it when
     * the column scrolls out of view and asks the factory again when it comes back, so
     * a cell may keep a reference to its column. Default cells are reused across
     * columns.
     *
     * @return the cell-factory property
     */
    public final ObjectProperty<Callback<RXTableColumn<S, T>, RXTableCell<S, T>>> cellFactoryProperty() {
        return cellFactory;
    }

    /**
     * Returns the cell factory.
     *
     * @return the cell factory, or {@code null} for the default cell
     */
    public final Callback<RXTableColumn<S, T>, RXTableCell<S, T>> getCellFactory() {
        return cellFactory.get();
    }

    /**
     * Sets the cell factory.
     *
     * @param value the cell factory, or {@code null} for the default cell
     */
    public final void setCellFactory(Callback<RXTableColumn<S, T>, RXTableCell<S, T>> value) {
        cellFactory.set(value);
    }

    // ==================== Converter ====================

    private final ObjectProperty<StringConverter<T>> converter = new SimpleObjectProperty<>(this, "converter");

    /**
     * Turns a cell value into the text the default cell shows. When {@code null}, the
     * value's {@code toString()} is used and a {@code null} value shows no text.
     * {@link RXTextFieldTableCell} shows the same text and turns the edited text back
     * into a value with {@code fromString}; nothing else calls {@code fromString}.
     *
     * @return the converter property
     */
    public final ObjectProperty<StringConverter<T>> converterProperty() {
        return converter;
    }

    /**
     * Returns the converter.
     *
     * @return the converter, or {@code null}
     */
    public final StringConverter<T> getConverter() {
        return converter.get();
    }

    /**
     * Sets the converter.
     *
     * @param value the converter, or {@code null} to use {@code toString()}
     */
    public final void setConverter(StringConverter<T> value) {
        converter.set(value);
    }

    // ==================== Editable ====================

    private final BooleanProperty editable = new SimpleBooleanProperty(this, "editable", true);

    /**
     * Whether the cells of this column can be edited, once the table is
     * {@link RXTableView#editableProperty() editable}. The column also needs a cell
     * factory whose cells edit, such as {@link RXTextFieldTableCell}. Defaults to
     * {@code true}.
     *
     * @return the editable property
     */
    public final BooleanProperty editableProperty() {
        return editable;
    }

    /**
     * Returns whether the cells of this column can be edited.
     *
     * @return {@code true} if they can
     */
    public final boolean isEditable() {
        return editable.get();
    }

    /**
     * Sets whether the cells of this column can be edited.
     *
     * @param value {@code true} to allow editing
     */
    public final void setEditable(boolean value) {
        editable.set(value);
    }

    // ==================== On Edit Start ====================

    private final ObjectProperty<EventHandler<RXTableCellEditEvent<S, T>>> onEditStart =
            new SimpleObjectProperty<>(this, "onEditStart");

    /**
     * Handler invoked when a cell of this column starts being edited. The column is not
     * an event target: the cell calls the handler directly, and then fires the event on
     * the table.
     *
     * @return the on-edit-start property
     */
    public final ObjectProperty<EventHandler<RXTableCellEditEvent<S, T>>> onEditStartProperty() {
        return onEditStart;
    }

    /**
     * Returns the edit start handler.
     *
     * @return the handler, or {@code null}
     */
    public final EventHandler<RXTableCellEditEvent<S, T>> getOnEditStart() {
        return onEditStart.get();
    }

    /**
     * Sets the edit start handler.
     *
     * @param value the handler, or {@code null} for none
     */
    public final void setOnEditStart(EventHandler<RXTableCellEditEvent<S, T>> value) {
        onEditStart.set(value);
    }

    // ==================== On Edit Commit ====================

    // Stores the value where the cell value factory returned something writable.
    private final EventHandler<RXTableCellEditEvent<S, T>> defaultEditCommitHandler = event -> {
        ObservableValue<T> value = getCellObservableValue(event.getRowValue());
        if (value instanceof WritableValue<?>) {
            @SuppressWarnings("unchecked")
            WritableValue<T> writable = (WritableValue<T>) value;
            writable.setValue(event.getNewValue());
        }
    };

    private final ObjectProperty<EventHandler<RXTableCellEditEvent<S, T>>> onEditCommit =
            new SimpleObjectProperty<>(this, "onEditCommit", defaultEditCommitHandler);

    /**
     * Handler invoked when an edit of a cell of this column is committed; it stores
     * {@link RXTableCellEditEvent#getNewValue() the new value} in
     * {@link RXTableCellEditEvent#getRowValue() the row item}. The initial handler writes
     * the value to what the {@link #cellValueFactoryProperty() cell value factory}
     * returns for the row item when that is a {@link WritableValue}, such as a property
     * of the item, and does nothing otherwise. A handler set here replaces it, as in
     * JavaFX's {@code TableColumn}: rows that are records or have no properties need
     * their own handler. After the handler returns, the rows in view read their values
     * again, so the table shows what the model holds.
     *
     * <p>A handler may store the value by putting a new row item in the place of the old
     * one ({@code items.set(event.getIndex(), changed)}): the row stays selected and under
     * the keyboard cursor, and a click that ended the edit acts on it, when that is the
     * only change the handler makes to the items. The index of the event counts the rows
     * of the table: where the table shows a sorted or filtered list, the item has another
     * index in the list that stores it. A new item that a sorted list puts at another
     * index, the rows of a list that the handler loads again, and a row replaced by a
     * handler that adds, removes or replaces other rows as well, are new rows to the
     * selection; the handler selects the row when the selection is to follow. A handler
     * may also start the next edit with {@link RXTableView#edit(int, RXTableColumn)}, for
     * an {@code Enter} that moves down.
     *
     * @return the on-edit-commit property
     */
    public final ObjectProperty<EventHandler<RXTableCellEditEvent<S, T>>> onEditCommitProperty() {
        return onEditCommit;
    }

    /**
     * Returns the edit commit handler.
     *
     * @return the handler, or {@code null}
     */
    public final EventHandler<RXTableCellEditEvent<S, T>> getOnEditCommit() {
        return onEditCommit.get();
    }

    /**
     * Sets the edit commit handler.
     *
     * @param value the handler, or {@code null} to store nothing
     */
    public final void setOnEditCommit(EventHandler<RXTableCellEditEvent<S, T>> value) {
        onEditCommit.set(value);
    }

    // ==================== On Edit Cancel ====================

    private final ObjectProperty<EventHandler<RXTableCellEditEvent<S, T>>> onEditCancel =
            new SimpleObjectProperty<>(this, "onEditCancel");

    /**
     * Handler invoked when an edit of a cell of this column is cancelled.
     *
     * @return the on-edit-cancel property
     */
    public final ObjectProperty<EventHandler<RXTableCellEditEvent<S, T>>> onEditCancelProperty() {
        return onEditCancel;
    }

    /**
     * Returns the edit cancel handler.
     *
     * @return the handler, or {@code null}
     */
    public final EventHandler<RXTableCellEditEvent<S, T>> getOnEditCancel() {
        return onEditCancel.get();
    }

    /**
     * Sets the edit cancel handler.
     *
     * @param value the handler, or {@code null} for none
     */
    public final void setOnEditCancel(EventHandler<RXTableCellEditEvent<S, T>> value) {
        onEditCancel.set(value);
    }

    // ==================== Summary Factory ====================

    private final ObjectProperty<Function<List<S>, String>> summaryFactory =
            new SimpleObjectProperty<>(this, "summaryFactory");

    /**
     * Computes the text of this column's cell in the table's
     * {@link RXTableView#summaryRowVisibleProperty() summary row} from the table's items
     * (a read-only view; the current, filtered or sorted list when {@code items} is one).
     * The pinned items are not included, and the list may be empty, for example when a
     * filter leaves no rows. When {@code null}, the cell is empty; a factory that throws
     * is reported to the current thread's uncaught exception handler and leaves the cell
     * empty. The table calls it again, at most once per layout pass, after the items
     * change, are replaced, or report an update, and after the factory changes. A change
     * of an item's property that the list does not report leaves the text as it is: give
     * the list an extractor to follow such changes. To format a number as the column
     * does, call the {@link #converterProperty() converter} inside the factory. The
     * factory reads the whole list each time; for a large list that changes often, keep
     * the total in the model and return it from the factory.
     *
     * @return the summary factory property
     */
    public final ObjectProperty<Function<List<S>, String>> summaryFactoryProperty() {
        return summaryFactory;
    }

    /**
     * Returns the summary factory.
     *
     * @return the summary factory, or {@code null}
     */
    public final Function<List<S>, String> getSummaryFactory() {
        return summaryFactory.get();
    }

    /**
     * Sets the summary factory.
     *
     * @param value the summary factory, or {@code null} for an empty summary cell
     */
    public final void setSummaryFactory(Function<List<S>, String> value) {
        summaryFactory.set(value);
    }

    // ==================== Cell data ====================

    /**
     * Returns the observable value this column shows for the row at {@code index} of the
     * table's items. A pinned row's index is {@code -1}: use
     * {@link #getCellObservableValue(Object)} with its item.
     *
     * @param index the row index in the table's items
     * @return the observable value, or {@code null} when the index is out of range, the
     *         column is not in a table or there is no cell value factory
     */
    public final ObservableValue<T> getCellObservableValue(int index) {
        RXTableView<S> table = getTableView();
        ObservableList<S> items = table == null ? null : table.getItems();
        if (items == null || index < 0 || index >= items.size()) {
            return null;
        }
        return getCellObservableValue(items.get(index));
    }

    /**
     * Returns the observable value this column shows for the given row item. Unlike
     * {@link #getCellObservableValue(int)} it does not need the item to be in the table's
     * items, so it also serves the pinned rows.
     *
     * @param item the row item
     * @return the observable value, or {@code null} when there is no cell value factory
     */
    public final ObservableValue<T> getCellObservableValue(S item) {
        Callback<CellDataFeatures<S, T>, ObservableValue<T>> factory = getCellValueFactory();
        if (factory == null) {
            return null;
        }
        return factory.call(new CellDataFeatures<>(getTableView(), this, item));
    }

    /**
     * Returns the value this column shows for the row at {@code index} of the table's
     * items. A pinned row's index is {@code -1}: use {@link #getCellData(Object)} with
     * its item.
     *
     * @param index the row index in the table's items
     * @return the value, or {@code null} when there is none
     */
    public final T getCellData(int index) {
        ObservableValue<T> value = getCellObservableValue(index);
        return value == null ? null : value.getValue();
    }

    /**
     * Returns the value this column shows for the given row item.
     *
     * @param item the row item
     * @return the value, or {@code null} when there is none
     */
    public final T getCellData(S item) {
        ObservableValue<T> value = getCellObservableValue(item);
        return value == null ? null : value.getValue();
    }

    // ==================== Styleable ====================

    private final StringProperty id = new SimpleStringProperty(this, "id");

    /**
     * The id of this column. The column's header takes it, so {@code lookup("#id")} and
     * an {@code #id} selector find the header; the cells do not take it, since every
     * cell of the column would share it.
     *
     * @return the id property
     */
    public final StringProperty idProperty() {
        return id;
    }

    /**
     * Returns the id of this column.
     *
     * @return the id, or {@code null}
     */
    @Override
    public final String getId() {
        return id.get();
    }

    /**
     * Sets the id of this column.
     *
     * @param value the id
     */
    public final void setId(String value) {
        id.set(value);
    }

    private final StringProperty style = new SimpleStringProperty(this, "style", "");

    /**
     * An inline style for this column. The column's header, its cells (including those
     * of pinned rows) and its summary cell take it, so
     * {@code setStyle("-fx-alignment: center-right;")} aligns the column's values. A cell
     * whose own style is set or bound elsewhere, for example by a cell factory, keeps that
     * style.
     *
     * @return the style property
     */
    public final StringProperty styleProperty() {
        return style;
    }

    /**
     * Returns the inline style.
     *
     * @return the inline style
     */
    @Override
    public final String getStyle() {
        return style.get();
    }

    /**
     * Sets the inline style.
     *
     * @param value the inline style
     */
    public final void setStyle(String value) {
        style.set(value);
    }

    private final ObservableList<String> styleClass = FXCollections.observableArrayList();

    /**
     * The style classes of this column. They are also added to the column's header, to
     * its cells and to its summary cell, so {@code .price} in a stylesheet can style a
     * whole column.
     *
     * @return the style classes
     */
    @Override
    public final ObservableList<String> getStyleClass() {
        return styleClass;
    }

    /**
     * Returns {@code "RXTableColumn"}.
     *
     * @return the CSS type selector
     */
    @Override
    public String getTypeSelector() {
        return "RXTableColumn";
    }

    /**
     * Returns the owning table, which is the styleable parent of a column.
     *
     * @return the owning table, or {@code null}
     */
    @Override
    public Styleable getStyleableParent() {
        return getTableView();
    }

    /**
     * Returns the CSS metadata of this column; a column has no styleable properties of
     * its own.
     *
     * @return an empty list
     */
    @Override
    public List<CssMetaData<? extends Styleable, ?>> getCssMetaData() {
        return Collections.emptyList();
    }

    /**
     * Returns the pseudo-class states of this column; a column has none.
     *
     * @return an empty set
     */
    @Override
    public ObservableSet<PseudoClass> getPseudoClassStates() {
        return FXCollections.emptyObservableSet();
    }

    // ==================== Nested types ====================

    /**
     * The edge of the table a root column is frozen at. {@code START} and {@code END}
     * follow the reading direction: in a right-to-left table, {@code START} is the right
     * edge.
     */
    public enum FrozenSide {

        /** The column scrolls with the others. */
        NONE,

        /** The column stays at the start edge. */
        START,

        /** The column stays at the end edge. */
        END
    }

    /**
     * The direction a column sorts in.
     */
    public enum SortType {

        /** Smallest value first. */
        ASCENDING,

        /** Largest value first. */
        DESCENDING
    }

    /**
     * What a cell value factory receives: the table, the column and the row item.
     *
     * @param <S> the row item type
     * @param <T> the cell value type
     */
    public static class CellDataFeatures<S, T> {

        private final RXTableView<S> tableView;
        private final RXTableColumn<S, T> tableColumn;
        private final S value;

        /**
         * Creates the features passed to a cell value factory.
         *
         * @param tableView   the table, possibly {@code null}
         * @param tableColumn the column
         * @param value       the row item
         */
        public CellDataFeatures(RXTableView<S> tableView, RXTableColumn<S, T> tableColumn, S value) {
            this.tableView = tableView;
            this.tableColumn = tableColumn;
            this.value = value;
        }

        /**
         * Returns the row item.
         *
         * @return the row item
         */
        public S getValue() {
            return value;
        }

        /**
         * Returns the column whose cell value is requested.
         *
         * @return the column
         */
        public RXTableColumn<S, T> getTableColumn() {
            return tableColumn;
        }

        /**
         * Returns the table the column belongs to.
         *
         * @return the table, or {@code null} when the column is not in a table
         */
        public RXTableView<S> getTableView() {
            return tableView;
        }
    }
}
