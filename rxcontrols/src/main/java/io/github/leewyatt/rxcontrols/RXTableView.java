package io.github.leewyatt.rxcontrols;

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
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.css.CssMetaData;
import javafx.css.Styleable;
import javafx.css.StyleableDoubleProperty;
import javafx.css.StyleableProperty;
import javafx.css.converter.SizeConverter;
import javafx.event.EventHandler;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.control.Control;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.Skin;
import javafx.util.Callback;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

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
 * fires {@link #onActionProperty() onAction}.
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
            public void setColumnWidth(RXTableColumn<?, ?> column, double width) {
                column.setWidth(width);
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
            new SimpleObjectProperty<>(this, "items", FXCollections.observableArrayList());

    /**
     * The row items. A {@code null} list is treated as empty.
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

    // Frozen root columns come first (START) and last (END), whatever their place in
    // the list, the way they are shown.
    private void updateVisibleLeafColumns() {
        List<RXTableColumn<S, ?>> start = new ArrayList<>();
        List<RXTableColumn<S, ?>> center = new ArrayList<>();
        List<RXTableColumn<S, ?>> end = new ArrayList<>();
        for (RXTableColumn<S, ?> root : columns) {
            RXTableColumn.FrozenSide side = root.getFrozenSide();
            List<RXTableColumn<S, ?>> target = side == RXTableColumn.FrozenSide.START ? start
                    : side == RXTableColumn.FrozenSide.END ? end : center;
            collectVisibleLeaves(root, true, target);
        }
        start.addAll(center);
        start.addAll(end);
        visibleLeafColumns.setAll(start);
    }

    // Reads every column's visible flag, shown or not, so each one keeps notifying the
    // structure listener on its next change.
    private static <S> void collectVisibleLeaves(RXTableColumn<S, ?> column, boolean shown,
                                                 List<RXTableColumn<S, ?>> leaves) {
        boolean columnShown = column.isVisible() && shown;
        if (column.getColumns().isEmpty()) {
            if (columnShown) {
                leaves.add(column);
            }
        } else {
            for (RXTableColumn<S, ?> child : column.getColumns()) {
                collectVisibleLeaves(child, columnShown, leaves);
            }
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
     * {@link #DEFAULT_FIXED_CELL_SIZE}; a value that is not positive or not finite is
     * treated as that default. Styleable via {@code -fx-fixed-cell-size}, the same CSS
     * property as on JavaFX's {@code TableView}.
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

    // ==================== Smooth Scrolling ====================

    private final BooleanProperty smoothScrolling =
            new SimpleBooleanProperty(this, "smoothScrolling", DEFAULT_SMOOTH_SCROLLING);

    /**
     * Whether indirect wheel and trackpad input scrolls with a short smooth animation, in
     * both directions. When disabled, the input is applied immediately.
     * {@link #smoothScrollModeProperty() smoothScrollMode} and
     * {@link #wheelMultiplierProperty() wheelMultiplier} tune the scrolling.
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
            new SimpleObjectProperty<>(this, "smoothScrollMode", RXSmoothScrollOptions.DEFAULT_MODE);

    /**
     * Smooth animation mode used while smooth scrolling is enabled. A {@code null} value
     * is treated as {@link RXSmoothScrollOptions#DEFAULT_MODE}.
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
            new SimpleDoubleProperty(this, "wheelMultiplier", RXSmoothScrollOptions.DEFAULT_WHEEL_MULTIPLIER);

    /**
     * Multiplier applied to the distance of each wheel or trackpad scroll: {@code 2}
     * scrolls twice as far, {@code 0.5} half as far. A touch-screen drag is not scaled,
     * so the content stays under the finger. A non-finite value is treated as
     * {@link RXSmoothScrollOptions#DEFAULT_WHEEL_MULTIPLIER}.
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
     * The index of the row holding the keyboard cursor (the row the arrow keys move and
     * {@code Enter} activates), or {@code -1} when none. The cursor belongs to the skin
     * and resets when the skin is replaced.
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

    // ==================== On Action ====================

    private ObjectProperty<EventHandler<RXTableViewActionEvent<S>>> onAction;

    /**
     * Handler invoked when a row is activated: by pressing {@code Enter} on the focused
     * row or by double-clicking a row.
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

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static {
            List<CssMetaData<? extends Styleable, ?>> styleables = new ArrayList<>(Control.getClassCssMetaData());
            styleables.add(FIXED_CELL_SIZE);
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
