package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXTreeViewActionEvent;
import io.github.leewyatt.rxcontrols.event.RXTreeViewMoveEvent;
import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.internal.TreeViewAccess;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.internal.tree.TreeMoves;
import io.github.leewyatt.rxcontrols.internal.tree.TreeRows;
import io.github.leewyatt.rxcontrols.internal.tree.TreeSelectionModel;
import io.github.leewyatt.rxcontrols.skins.RXTreeViewSkin;
import javafx.beans.DefaultProperty;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ObjectPropertyBase;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.css.CssMetaData;
import javafx.css.Styleable;
import javafx.css.StyleableBooleanProperty;
import javafx.css.StyleableDoubleProperty;
import javafx.css.StyleableObjectProperty;
import javafx.css.StyleableProperty;
import javafx.css.converter.BooleanConverter;
import javafx.css.converter.DurationConverter;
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
import javafx.scene.control.TreeItem;
import javafx.util.Callback;
import javafx.util.Duration;
import javafx.util.StringConverter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * A virtualized tree of {@link TreeItem}s. An existing tree of items is shown as it is:
 *
 * <pre>{@code
 * RXTreeView<Path> tree = new RXTreeView<>(root);
 * tree.setConverter(fileNameConverter);
 * }</pre>
 *
 * <p>Each shown item is one row, rendered by an {@link RXTreeCell} from the
 * {@link #cellFactoryProperty() cellFactory}; only the visible rows hold live cells. The
 * built-in default cell shows the text of the {@link #converterProperty() converter} and
 * the {@link TreeItem#graphicProperty() graphic} of the item. A graphic is a node and can
 * only be in one place, so two views cannot share items that have one; create the icons in a
 * cell factory then.
 *
 * <p>Which branches are open is kept by {@link TreeItem#expandedProperty()}. Rows that come
 * or go above the visible ones do not move them, and the selection and the keyboard cursor
 * stay on their items: when a selected item is removed, its next sibling takes over, else
 * the previous one, else the parent; when it is hidden by a collapsed branch, that branch
 * does.
 *
 * <p>A {@link #filterProperty() filter} shows only the items that match, with their ancestors.
 * It leaves the items alone: once it is cleared, the same branches are open and the same rows
 * are in view as before.
 *
 * <p>The children of a branch can come later, page by page, from a
 * {@link #childrenLoaderProperty() childrenLoader}:
 *
 * <pre>{@code
 * tree.setChildrenLoader(request -> api
 *         .employees(request.getParent().getValue().id(), (String) request.getCursor())
 *         .thenApply(reply -> new RXTreeView.Page<>(
 *                 reply.items().stream().map(TreeItem::new).toList(), reply.nextCursor())));
 * tree.setBranchFilter(item -> item.getValue().isDepartment());
 * }</pre>
 *
 * <p>A branch asks for its first page when it is expanded, and for the next one when its end
 * comes close to the visible rows. Every branch loads, fails and is tried again on its own. An
 * open branch that is not complete ends in a status row, which says that children are on their
 * way, or offers to load more or to try again; the arrow keys stop at it, but it is never
 * selected and has no {@link RXTreeCell}. Row numbers count it. What it says can be changed, for
 * example with {@link #loadMoreButtonTextProperty() loadMoreButtonText}, and what shows that
 * children are on their way with a {@link #loadingGraphicFactoryProperty() loadingGraphicFactory}.
 *
 * <p>With {@link #itemDragEnabledProperty() itemDragEnabled} the user can move an item to another
 * place, with the pointer or with the keyboard. The view makes the move at once; to save it, and
 * to take it back if that fails:
 *
 * <pre>{@code
 * tree.setItemDragEnabled(true);
 * tree.setOnItemMoved(event -> {
 *     RXTreeView.ItemMove<Category> move = event.getMove();
 *     save(move).whenComplete((done, error) -> Platform.runLater(() -> {
 *         if (error != null && !move.undo()) {
 *             tree.reload(move.getOldParent());
 *             tree.reload(move.getNewParent());
 *         }
 *     }));
 * });
 * }</pre>
 *
 * <p>Selection is held by a {@link #selectionModelProperty() selectionModel}, for a single
 * item by default. A click replaces the selection; in multiple selection mode a click with
 * {@code Shortcut} toggles one row and a click with {@code Shift} selects a range. A click on
 * the arrow only expands or collapses, a double-click on a branch does so and activates it.
 *
 * <p>The view is a single Tab stop. {@code Up}, {@code Down}, {@code Home}, {@code End},
 * {@code Page Up} and {@code Page Down} select another row, extend the selection with
 * {@code Shift}, and with {@code Shortcut} only move the cursor. {@code Right} expands a
 * branch or goes to its first child, {@code Left} collapses it or goes to the parent; the two
 * swap in a right-to-left orientation. {@code Space} toggles the selection of the row,
 * {@code Shortcut+A} selects every shown item, {@code *} expands the branch and its siblings
 * as far as they are loaded, and {@code Enter} does what a double-click does. On a status row
 * {@code Enter} and {@code Space} load more or try again. While items can be dragged,
 * {@code Alt+Shift+Up} and {@code Alt+Shift+Down} move the item of the row among its siblings,
 * {@code Alt+Shift+Left} moves it out of its parent and {@code Alt+Shift+Right} into the sibling
 * above it. There is no property to switch the keyboard handling off; to disable a key, add a
 * consuming filter for {@link javafx.scene.input.KeyEvent#KEY_PRESSED}.
 *
 * <p>All rows have the same height and are as wide as the view: there is no horizontal scroll
 * bar, a longer text ends in an ellipsis. Editing in place is not supported.
 *
 * @param <T> the value type of the tree items
 */
@DefaultProperty("root")
public class RXTreeView<T> extends Control {

    private static final String DEFAULT_STYLE_CLASS = "rx-tree-view";

    /**
     * Default height of every row, in pixels.
     */
    public static final double DEFAULT_FIXED_CELL_SIZE = 28.0;

    private static final boolean DEFAULT_SHOW_ROOT = true;
    private static final boolean DEFAULT_AUTO_LOAD_MORE = true;
    private static final boolean DEFAULT_SMOOTH_SCROLLING = true;
    private static final RXSmoothScrollMode DEFAULT_SMOOTH_SCROLL_MODE = RXSmoothScrollOptions.DEFAULT_MODE;
    private static final boolean DEFAULT_ANIMATED = true;
    private static final Duration DEFAULT_ANIMATION_DURATION = Duration.millis(180.0);

    static {
        TreeViewAccess.install(new TreeViewAccess.Bridge() {
            @Override
            public <T> TreeRows<T> rows(RXTreeView<T> view) {
                return view.rows;
            }

            @Override
            public <T> TreeMoves<T> moves(RXTreeView<T> view) {
                return view.moves;
            }

            @Override
            public <T> void setFocusedItem(RXTreeView<T> view, TreeItem<T> item) {
                view.setFocusedItem(item);
            }

            @Override
            public <T> TreeItem<T> pendingScrollItemOf(RXTreeView<T> view) {
                return view.pendingScrollItem;
            }

            @Override
            public RXScrollAlignment pendingScrollAlignmentOf(RXTreeView<?> view) {
                return view.pendingScrollAlignment;
            }

            @Override
            public void clearPendingScroll(RXTreeView<?> view) {
                view.pendingScrollItem = null;
            }
        });
    }

    private final TreeRows<T> rows = new TreeRows<>();
    private final TreeMoves<T> moves = new TreeMoves<>(rows,
            move -> fireEvent(new RXTreeViewMoveEvent<>(RXTreeViewMoveEvent.movedType(), this, move)));

    // ==================== Nested Types ====================

    /**
     * How far the children of an item are loaded, see {@link RXTreeView#getLoadState(TreeItem)}.
     */
    public enum LoadState {

        /** The first page has not been asked for. */
        NOT_LOADED,

        /** A page is on its way. */
        LOADING,

        /**
         * Nothing is on its way and nothing failed. There may be more pages, see
         * {@link RXTreeView#hasMore(TreeItem)}.
         */
        LOADED,

        /** The last request failed; see {@link RXTreeView#getLoadError(TreeItem)}. */
        FAILED
    }

    /**
     * What a {@link RXTreeView#childrenLoaderProperty() childrenLoader} is asked for: one page of
     * the children of one item.
     *
     * @param <T> the value type of the tree items
     */
    public static final class LoadRequest<T> {

        private final TreeItem<T> parent;
        private final Object cursor;
        private final int loadedCount;

        /**
         * Creates a request.
         *
         * @param parent      the item whose children are asked for
         * @param cursor      where the page starts, or {@code null} for the first page
         * @param loadedCount the number of children loaded before this page
         */
        public LoadRequest(TreeItem<T> parent, Object cursor, int loadedCount) {
            this.parent = parent;
            this.cursor = cursor;
            this.loadedCount = loadedCount;
        }

        /**
         * Returns the item whose children are asked for.
         *
         * @return the parent item
         */
        public TreeItem<T> getParent() {
            return parent;
        }

        /**
         * Returns where the page starts: the {@linkplain Page#getNextCursor() next cursor} of the
         * page before it.
         *
         * @return the cursor, or {@code null} for the first page
         */
        public Object getCursor() {
            return cursor;
        }

        /**
         * Returns the number of children the parent has when this page is asked for.
         *
         * @return the number of children, {@code 0} for the first page
         */
        public int getLoadedCount() {
            return loadedCount;
        }
    }

    /**
     * One page of children, the answer of a
     * {@link RXTreeView#childrenLoaderProperty() childrenLoader}.
     *
     * @param <T> the value type of the tree items
     */
    public static final class Page<T> {

        private final List<TreeItem<T>> items;
        private final Object nextCursor;

        /**
         * Creates a page.
         *
         * @param items      the new children, in order; without {@code null} elements
         * @param nextCursor where the next page starts, or {@code null} if this is the last page.
         *                   The view only hands it back in the next request: it can be a token of
         *                   a server, or the offset of the next page. After items were added,
         *                   removed or moved on the server an offset can skip or repeat some, so
         *                   {@linkplain RXTreeView#reload(TreeItem) reload} the parent then
         * @throws NullPointerException if the list or one of its elements is {@code null}
         */
        public Page(List<? extends TreeItem<T>> items, Object nextCursor) {
            this.items = List.copyOf(items);
            this.nextCursor = nextCursor;
        }

        /**
         * Returns the new children.
         *
         * @return the items, unmodifiable
         */
        public List<TreeItem<T>> getItems() {
            return items;
        }

        /**
         * Returns where the next page starts.
         *
         * @return the cursor, or {@code null} if this is the last page
         */
        public Object getNextCursor() {
            return nextCursor;
        }
    }

    /**
     * Where a moved item goes, seen from the {@linkplain ItemMove#getTarget() target} of the move.
     */
    public enum DropPosition {

        /** Next to the target, above it. */
        BEFORE,

        /** Below the target as its last child. */
        INSIDE,

        /** Next to the target, below it. */
        AFTER
    }

    /**
     * A move of one item to another place in the tree. The view hands it to the
     * {@link RXTreeView#dropValidatorProperty() dropValidator} and to the handlers of the
     * {@link RXTreeViewMoveEvent}s; applications do not implement it.
     *
     * <p>The place is described by {@linkplain #getTarget() the item next to it}, which still
     * holds after other items were added, removed or loaded. This is also what a server can be told
     * safely; an {@linkplain #getIndex() index} can be out of date there.</p>
     *
     * @param <T> the value type of the tree items
     */
    public interface ItemMove<T> {

        /**
         * Returns the item that moves.
         *
         * @return the item
         */
        TreeItem<T> getItem();

        /**
         * Returns the parent the item is taken from.
         *
         * @return the parent before the move
         */
        TreeItem<T> getOldParent();

        /**
         * Returns the parent the item gets: the target itself, or the parent the target had when
         * the move was asked for. It is the old parent when the item only changes its place among
         * its siblings.
         *
         * @return the parent after the move
         */
        TreeItem<T> getNewParent();

        /**
         * Returns the item the place is described by.
         *
         * @return the item to go next to or into
         */
        TreeItem<T> getTarget();

        /**
         * Returns where to go, seen from the target.
         *
         * @return the position
         */
        DropPosition getPosition();

        /**
         * Returns the index of the item among the children of the new parent, as it is after the
         * item has left its old place: in {@code [A, B, C, D]} moving {@code A} behind {@code C}
         * gives {@code 2}. Items hidden by a filter count.
         *
         * @return the index at this moment, or {@code -1} if the target, or after the move the
         *         item, is not a child of the new parent anymore
         */
        int getIndex();

        /**
         * Returns whether the index is the one the item has in the complete list. It is not for an
         * item put into a parent that {@linkplain RXTreeView#hasMore(TreeItem) has more children},
         * not even once they are loaded: where its end is, only the server knows. As such an item
         * stays in front of the pages that come later, reload the parent before relying on the
         * index of another move in it.
         *
         * @return {@code true} if the index can be relied on
         */
        boolean isIndexFinal();

        /**
         * Makes the move, for an application that consumed the
         * {@linkplain RXTreeViewMoveEvent#MOVE_REQUEST request} and has its confirmation now. The
         * place next to the target is looked up again. The {@link RXTreeView#onItemMovedProperty()
         * onItemMoved} handler is called as usual, the validator is not asked again.
         *
         * @return {@code false} if nothing was moved: the item was moved again since, it, its
         *         target or the new parent is gone, or it would end up below itself. Reload both
         *         parents then
         */
        boolean apply();

        /**
         * Puts the item back next to its old neighbors, wherever they are now. What was changed
         * since at the item or below it stays. No event is fired.
         *
         * @return {@code false} if nothing was moved: this is not the last move of the item, the
         *         item was removed, its old parent is gone, or, without an
         *         {@link RXTreeView#itemKeyFactoryProperty() itemKeyFactory}, one of the two
         *         parents is being reloaded. Reload both parents then
         */
        boolean undo();
    }

    // ==================== Constructors ====================

    /**
     * Creates an empty tree view.
     */
    public RXTreeView() {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        setAccessibleRole(AccessibleRole.TREE_VIEW);
        // The control is a single Tab stop; cells are not focus-traversable.
        setFocusTraversable(true);
    }

    /**
     * Creates a tree view that shows a tree.
     *
     * @param root the root of the tree; may be {@code null}
     */
    public RXTreeView(TreeItem<T> root) {
        this();
        setRoot(root);
    }

    /** {@inheritDoc} */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXTreeViewSkin<>(this);
    }

    /** {@inheritDoc} */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }

    /**
     * Reports the number of rows and whether several of them can be selected to assistive
     * technologies; other attributes defer to the superclass.
     *
     * @param attribute  the requested accessible attribute
     * @param parameters optional attribute parameters
     * @return the attribute value
     */
    @Override
    public Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
        return switch (attribute) {
            case MULTIPLE_SELECTION -> {
                MultipleSelectionModel<TreeItem<T>> model = getSelectionModel();
                yield model != null && model.getSelectionMode() == SelectionMode.MULTIPLE;
            }
            case ROW_COUNT -> rows.size();
            default -> super.queryAccessibleAttribute(attribute, parameters);
        };
    }

    // ==================== Root ====================

    private final ObjectProperty<TreeItem<T>> root = new SimpleObjectProperty<>(this, "root") {
        @Override
        protected void invalidated() {
            selectedBeforeFilter.clear();
            rows.setRoot(get(), isShowRoot());
        }
    };

    /**
     * The root of the tree, or {@code null} for an empty view. Another root starts without a
     * selection, and requests for children of the old one are cancelled. When an old root is set
     * again, its items still know how far they were loaded. Two views that load children must not
     * share a root; when the items outlive the view, set its root to {@code null} before another
     * view shows them.
     *
     * @return the root property
     */
    public final ObjectProperty<TreeItem<T>> rootProperty() {
        return root;
    }

    /**
     * Returns the root of the tree.
     *
     * @return the root, or {@code null}
     */
    public final TreeItem<T> getRoot() {
        return root.get();
    }

    /**
     * Sets the root of the tree.
     *
     * @param value the root, or {@code null} for an empty view
     */
    public final void setRoot(TreeItem<T> value) {
        root.set(value);
    }

    // ==================== Show Root ====================

    private final BooleanProperty showRoot = new SimpleBooleanProperty(this, "showRoot", DEFAULT_SHOW_ROOT) {
        @Override
        protected void invalidated() {
            rows.setRoot(getRoot(), get());
        }
    };

    /**
     * Whether the root has a row. A hidden root is expanded, unless its {@code expanded} is bound.
     * In either case its first page is loaded at once, and its children are the first level of the
     * tree. The default is {@code true}.
     *
     * @return the show-root property
     */
    public final BooleanProperty showRootProperty() {
        return showRoot;
    }

    /**
     * Returns whether the root has a row.
     *
     * @return {@code true} if the root is shown
     */
    public final boolean isShowRoot() {
        return showRoot.get();
    }

    /**
     * Sets whether the root has a row.
     *
     * @param value {@code true} to show the root
     */
    public final void setShowRoot(boolean value) {
        showRoot.set(value);
    }

    // ==================== Cell Factory ====================

    private final ObjectProperty<Callback<RXTreeView<T>, RXTreeCell<T>>> cellFactory =
            new SimpleObjectProperty<>(this, "cellFactory");

    /**
     * Factory that creates the cells rendering the items. When {@code null}, the view uses
     * cells that show the text of the {@link #converterProperty() converter} and the graphic
     * of the {@link TreeItem}.
     *
     * @return the cell-factory property
     */
    public final ObjectProperty<Callback<RXTreeView<T>, RXTreeCell<T>>> cellFactoryProperty() {
        return cellFactory;
    }

    /**
     * Returns the cell factory.
     *
     * @return the cell factory, or {@code null} for the default
     */
    public final Callback<RXTreeView<T>, RXTreeCell<T>> getCellFactory() {
        return cellFactory.get();
    }

    /**
     * Sets the cell factory.
     *
     * @param value the cell factory, or {@code null} for the default
     */
    public final void setCellFactory(Callback<RXTreeView<T>, RXTreeCell<T>> value) {
        cellFactory.set(value);
    }

    // ==================== Converter ====================

    private final ObjectProperty<StringConverter<T>> converter = new SimpleObjectProperty<>(this, "converter");

    /**
     * Converter supplying the text of the built-in default cell. When {@code null}, the text
     * is {@code toString()} of the value, and empty for a {@code null} value. Only
     * {@code toString} is used; {@code fromString} is never called.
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
     * @param value the converter, or {@code null} for the {@code toString()} fallback
     */
    public final void setConverter(StringConverter<T> value) {
        converter.set(value);
    }

    // ==================== Selection Model ====================

    private final ObjectProperty<MultipleSelectionModel<TreeItem<T>>> selectionModel =
            new SimpleObjectProperty<>(this, "selectionModel", new TreeSelectionModel<>(rows));

    /**
     * The selection model. The default one is in single selection mode and keeps track of the
     * selected items themselves, so a change of the rows above them only changes their
     * indices. An index is a row number, the same as {@link RXTreeCell#getIndex()}.
     *
     * <p>Selecting an item that is not shown expands its ancestors; an item that is not in the
     * tree cannot be selected. The selected indices are in ascending order, the selected items
     * in the order they were selected.
     *
     * <p>A selected item that the {@link #filterProperty() filter} hides stays selected without
     * an index. What the user selects next replaces it, also with {@code Shift} or
     * {@code Shortcut}; until then, an action on the selection should leave out the items that are
     * not {@linkplain #isItemVisible(TreeItem) visible}. Going from multiple to single selection
     * mode while the filter hides the last selected item clears the selection.
     *
     * @return the selection-model property
     */
    public final ObjectProperty<MultipleSelectionModel<TreeItem<T>>> selectionModelProperty() {
        return selectionModel;
    }

    /**
     * Returns the selection model.
     *
     * @return the selection model, or {@code null} if selection is disabled
     */
    public final MultipleSelectionModel<TreeItem<T>> getSelectionModel() {
        return selectionModel.get();
    }

    /**
     * Sets the selection model.
     *
     * @param value the selection model, or {@code null} to disable selection; the keyboard
     *              cursor and activation stay live
     */
    public final void setSelectionModel(MultipleSelectionModel<TreeItem<T>> value) {
        selectionModel.set(value);
    }

    // ==================== Focused Item (read-only) ====================

    private final ReadOnlyObjectWrapper<TreeItem<T>> focusedItem = new ReadOnlyObjectWrapper<>(this, "focusedItem");

    /**
     * The item holding the keyboard cursor, that is the row the arrow keys start from and
     * {@code Enter} activates, or {@code null} when there is none or it is on the status row of
     * a branch. It follows the keyboard, the pointer and a selection made from code. An item that
     * the {@link #filterProperty() filter} hides stays focused; the arrow keys then start from the
     * first or the last row.
     *
     * <p>What the user goes to is selected after the listeners of this property have run. To select
     * another item instead, listen to the selected item of the
     * {@link #selectionModelProperty() selection model}.
     *
     * @return the read-only focused-item property
     */
    public final ReadOnlyObjectProperty<TreeItem<T>> focusedItemProperty() {
        return focusedItem.getReadOnlyProperty();
    }

    /**
     * Returns the item holding the keyboard cursor.
     *
     * @return the focused item, or {@code null}
     */
    public final TreeItem<T> getFocusedItem() {
        return focusedItem.get();
    }

    private void setFocusedItem(TreeItem<T> value) {
        focusedItem.set(value);
    }

    // ==================== Fixed Cell Size ====================

    private final DoubleProperty fixedCellSize = new StyleableDoubleProperty(DEFAULT_FIXED_CELL_SIZE) {
        @Override
        public CssMetaData<RXTreeView<?>, Number> getCssMetaData() {
            return StyleableProperties.FIXED_CELL_SIZE;
        }

        @Override
        public Object getBean() {
            return RXTreeView.this;
        }

        @Override
        public String getName() {
            return "fixedCellSize";
        }
    };

    /**
     * Height of every row, in pixels. A value that is not positive or not finite is treated as
     * {@link #DEFAULT_FIXED_CELL_SIZE}: rows of different heights are not supported. Styleable
     * via {@code -fx-fixed-cell-size}, the same CSS property as on
     * {@link javafx.scene.control.TreeView}.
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

    // ==================== Smooth Scrolling ====================

    private final BooleanProperty smoothScrolling = new StyleableBooleanProperty(DEFAULT_SMOOTH_SCROLLING) {
        @Override
        public CssMetaData<RXTreeView<?>, Boolean> getCssMetaData() {
            return StyleableProperties.SMOOTH_SCROLLING;
        }

        @Override
        public Object getBean() {
            return RXTreeView.this;
        }

        @Override
        public String getName() {
            return "smoothScrolling";
        }
    };

    /**
     * Whether indirect wheel input scrolls with a smooth animation. When disabled,
     * wheel input is applied immediately while keeping the same boundary chaining
     * behavior; inertia that the platform sends after a trackpad flick still
     * scrolls. {@link #smoothScrollModeProperty() smoothScrollMode} chooses how the
     * animation moves and {@link #wheelMultiplierProperty() wheelMultiplier} how far
     * each scroll goes. Styleable via {@code -rx-smooth-scrolling}, so a stylesheet
     * can also turn it off for the trees inside other controls, for example to
     * reduce motion.
     *
     * @return the smooth-scrolling property
     */
    public final BooleanProperty smoothScrollingProperty() {
        return smoothScrolling;
    }

    /**
     * Returns whether smooth wheel scrolling is enabled.
     *
     * @return {@code true} when smooth scrolling is enabled
     */
    public final boolean isSmoothScrolling() {
        return smoothScrolling.get();
    }

    /**
     * Sets whether smooth wheel scrolling is enabled.
     *
     * @param value {@code true} to enable smooth wheel scrolling
     */
    public final void setSmoothScrolling(boolean value) {
        smoothScrolling.set(value);
    }

    // ==================== Smooth Scroll Mode ====================

    private final ObjectProperty<RXSmoothScrollMode> smoothScrollMode =
            new StyleableObjectProperty<>(DEFAULT_SMOOTH_SCROLL_MODE) {
                @Override
                public CssMetaData<RXTreeView<?>, RXSmoothScrollMode> getCssMetaData() {
                    return StyleableProperties.SMOOTH_SCROLL_MODE;
                }

                @Override
                public Object getBean() {
                    return RXTreeView.this;
                }

                @Override
                public String getName() {
                    return "smoothScrollMode";
                }
            };

    /**
     * Smooth animation mode used while smooth scrolling is enabled.
     * {@link RXSmoothScrollMode#MOMENTUM MOMENTUM}, the default, turns wheel input
     * into velocity that decays; {@link RXSmoothScrollMode#TARGET TARGET} animates to
     * the target offset over {@code 200ms} with {@code EASE_OUT}. A {@code null} value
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
                public CssMetaData<RXTreeView<?>, Number> getCssMetaData() {
                    return StyleableProperties.WHEEL_MULTIPLIER;
                }

                @Override
                public Object getBean() {
                    return RXTreeView.this;
                }

                @Override
                public String getName() {
                    return "wheelMultiplier";
                }
            };

    /**
     * Multiplier applied to the distance of each wheel or trackpad scroll:
     * {@code 2} scrolls twice as far, {@code 0.5} half as far. It applies with smooth
     * scrolling on or off, from the next scroll on; a scroll already moving keeps its
     * distance. A touch-screen drag is not scaled, so the content stays under the
     * finger. A non-finite value is treated as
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

    // ==================== Animated ====================

    private final BooleanProperty animated = new StyleableBooleanProperty(DEFAULT_ANIMATED) {
        @Override
        public CssMetaData<RXTreeView<?>, Boolean> getCssMetaData() {
            return StyleableProperties.ANIMATED;
        }

        @Override
        public Object getBean() {
            return RXTreeView.this;
        }

        @Override
        public String getName() {
            return "animated";
        }
    };

    /**
     * Whether a branch opens and closes with an animation; {@code true} by default. The rows,
     * the selection and the events of the items never wait for it, and another change of the rows
     * or a scroll ends it. A page that was loaded and the results of a filter always show at
     * once. Styleable as {@code -fx-animated}.
     *
     * @return the animated property
     */
    public final BooleanProperty animatedProperty() {
        return animated;
    }

    /**
     * Returns whether a branch opens and closes with an animation.
     *
     * @return {@code true} if it does
     */
    public final boolean isAnimated() {
        return animated.get();
    }

    /**
     * Sets whether a branch opens and closes with an animation.
     *
     * @param value {@code true} to animate; {@code false} also ends a running animation
     */
    public final void setAnimated(boolean value) {
        animated.set(value);
    }

    // ==================== Animation Duration ====================

    private final ObjectProperty<Duration> animationDuration =
            new StyleableObjectProperty<>(DEFAULT_ANIMATION_DURATION) {
                @Override
                public CssMetaData<RXTreeView<?>, Duration> getCssMetaData() {
                    return StyleableProperties.ANIMATION_DURATION;
                }

                @Override
                public Object getBean() {
                    return RXTreeView.this;
                }

                @Override
                public String getName() {
                    return "animationDuration";
                }
            };

    /**
     * How long a branch takes to open or close, 180 ms by default. {@code null} or a
     * non-positive duration disables the animation. A new value applies from the next time on.
     * Styleable as {@code -rx-animation-duration}.
     *
     * @return the animation-duration property
     */
    public final ObjectProperty<Duration> animationDurationProperty() {
        return animationDuration;
    }

    /**
     * Returns how long a branch takes to open or close.
     *
     * @return the duration, possibly {@code null}
     */
    public final Duration getAnimationDuration() {
        return animationDuration.get();
    }

    /**
     * Sets how long a branch takes to open or close.
     *
     * @param value the duration; {@code null} or non-positive disables the animation
     */
    public final void setAnimationDuration(Duration value) {
        animationDuration.set(value);
    }

    // ==================== Placeholder ====================

    private final ObjectProperty<Node> placeholder = new SimpleObjectProperty<>(this, "placeholder");

    /**
     * Node shown when the tree has no rows. {@code null} shows nothing.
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

    // ==================== On Action ====================

    private ObjectProperty<EventHandler<RXTreeViewActionEvent<T>>> onAction;

    /**
     * Handler invoked when an item is activated — by pressing {@code Enter} on the focused row
     * or double-clicking it. A branch has been expanded or collapsed by then.
     *
     * @return the on-action property
     */
    public final ObjectProperty<EventHandler<RXTreeViewActionEvent<T>>> onActionProperty() {
        if (onAction == null) {
            onAction = new ObjectPropertyBase<>() {
                @Override
                protected void invalidated() {
                    setEventHandler(RXTreeViewActionEvent.actionType(), get());
                }

                @Override
                public Object getBean() {
                    return RXTreeView.this;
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
    public final EventHandler<RXTreeViewActionEvent<T>> getOnAction() {
        return onAction == null ? null : onAction.get();
    }

    /**
     * Sets the activation handler.
     *
     * @param value the activation handler, or {@code null} for none
     */
    public final void setOnAction(EventHandler<RXTreeViewActionEvent<T>> value) {
        onActionProperty().set(value);
    }

    // ==================== Filter ====================

    // Weak, as an item may leave the tree meanwhile. Tree items are equal by identity.
    private final Set<TreeItem<T>> selectedBeforeFilter = Collections.newSetFromMap(new WeakHashMap<>());

    private final ObjectProperty<Predicate<? super TreeItem<T>>> filter = new SimpleObjectProperty<>(this, "filter") {
        @Override
        protected void invalidated() {
            Predicate<? super TreeItem<T>> value = get();
            boolean filtered = rows.isFiltered();
            if (value != null && !filtered) {
                selectedBeforeFilter.addAll(selectedItems());
            }
            TreeItem<T> picked = value == null && filtered ? expandToPickedItems() : null;
            rows.setFilter(value);
            if (picked != null) {
                scrollTo(picked);
            }
        }
    };

    /**
     * Decides which items are shown: those for which it returns {@code true}, and the ancestors
     * that lead to them. {@code null}, the default, shows everything. A hidden root is not
     * tested.
     *
     * <p>An item with matches below it is open and shows only what leads to them; one that
     * matches without any below it is closed and shows all its children once the user opens it.
     * What the user opens and closes in the results stays that way under the next filter as well.
     * It does not change {@link TreeItem#expandedProperty()} and is forgotten when the filter is
     * cleared. The view then shows what it showed before, unless something else was selected in
     * the results: that is expanded to and scrolled to.
     *
     * <p>Only what is loaded is searched, and no further pages are loaded meanwhile unless the
     * user asks for one. An item whose {@code getChildren()} creates the children on demand is
     * made to create all of them, so use a {@link #childrenLoaderProperty() childrenLoader} for
     * large or slow trees.
     *
     * <p>An item is tested again when its value, its ancestors or something below it changes.
     * When anything else the condition depends on changes, set a new predicate; setting the same
     * instance again changes nothing. The predicate must not throw and must not modify the tree.
     *
     * @return the filter property
     */
    public final ObjectProperty<Predicate<? super TreeItem<T>>> filterProperty() {
        return filter;
    }

    /**
     * Returns the filter.
     *
     * @return the filter, or {@code null} while everything is shown
     */
    public final Predicate<? super TreeItem<T>> getFilter() {
        return filter.get();
    }

    /**
     * Sets the filter.
     *
     * @param value the filter, or {@code null} to show everything
     */
    public final void setFilter(Predicate<? super TreeItem<T>> value) {
        filter.set(value);
    }

    private List<TreeItem<T>> selectedItems() {
        MultipleSelectionModel<TreeItem<T>> model = getSelectionModel();
        return model == null ? List.of() : new ArrayList<>(model.getSelectedItems());
    }

    // Before the filter goes: an item in a collapsed branch would lose the selection to it.
    // Returns the last selected item if it was selected under the filter.
    private TreeItem<T> expandToPickedItems() {
        TreeItem<T> lead = getSelectionModel() == null ? null : getSelectionModel().getSelectedItem();
        TreeItem<T> picked = null;
        for (TreeItem<T> item : selectedItems()) {
            if (!selectedBeforeFilter.contains(item) && rows.isInTree(item)) {
                rows.expandAncestors(item);
                if (item == lead) {
                    picked = item;
                }
            }
        }
        selectedBeforeFilter.clear();
        return picked;
    }

    // ==================== Children Loader ====================

    private final ObjectProperty<Function<LoadRequest<T>, CompletionStage<Page<T>>>> childrenLoader =
            new SimpleObjectProperty<>(this, "childrenLoader") {
                @Override
                protected void invalidated() {
                    rows.loads().setLoader(get());
                }
            };

    /**
     * Loads one page of the children of an item. It is called on the JavaFX thread and must not
     * block; the stage it returns may complete on any thread. {@code null}, the default, loads
     * nothing.
     *
     * <p>An item without children counts as not loaded unless the
     * {@link #branchFilterProperty() branchFilter} says that it has none; children the
     * application added are never asked for. A stage that completes exceptionally or with
     * {@code null}, a loader that throws or returns {@code null}, and a future the application
     * cancels itself are failures: the branch stays open and offers to try again. The view never
     * does so on its own, but expanding a branch whose first page failed once more does.
     *
     * <p>A request that is no longer wanted, because the branch is {@link #reload(TreeItem)
     * reloaded} or the root or the loader is replaced, is cancelled if the stage is a
     * {@link CompletableFuture}, and its answer is ignored in any case. The answer for an item
     * that was moved to another parent meanwhile is still accepted; for one that left the tree
     * it is not.
     *
     * <p>Another loader keeps what is loaded, and open branches that wait for their first page
     * ask the new one. For another source of data set another root as well.
     *
     * @return the children-loader property
     */
    public final ObjectProperty<Function<LoadRequest<T>, CompletionStage<Page<T>>>> childrenLoaderProperty() {
        return childrenLoader;
    }

    /**
     * Returns the children loader.
     *
     * @return the children loader, or {@code null}
     */
    public final Function<LoadRequest<T>, CompletionStage<Page<T>>> getChildrenLoader() {
        return childrenLoader.get();
    }

    /**
     * Sets the children loader.
     *
     * @param value the children loader, or {@code null} to load nothing
     */
    public final void setChildrenLoader(Function<LoadRequest<T>, CompletionStage<Page<T>>> value) {
        childrenLoader.set(value);
    }

    // ==================== Children Load Error Handler ====================

    private final ObjectProperty<BiConsumer<TreeItem<T>, Throwable>> childrenLoadErrorHandler =
            new SimpleObjectProperty<>(this, "childrenLoadErrorHandler") {
                @Override
                protected void invalidated() {
                    rows.loads().setErrorHandler(get());
                }
            };

    /**
     * Callback invoked on the JavaFX thread when loading children fails, with the item and the
     * cause, for example to log it or to show a message. A failure wrapped in a
     * {@link CompletionException} is unwrapped. The branch offers to try again whether there is
     * a handler or not.
     *
     * @return the children-load-error-handler property
     */
    public final ObjectProperty<BiConsumer<TreeItem<T>, Throwable>> childrenLoadErrorHandlerProperty() {
        return childrenLoadErrorHandler;
    }

    /**
     * Returns the children-load-error handler.
     *
     * @return the handler, or {@code null}
     */
    public final BiConsumer<TreeItem<T>, Throwable> getChildrenLoadErrorHandler() {
        return childrenLoadErrorHandler.get();
    }

    /**
     * Sets the children-load-error handler.
     *
     * @param value the handler, or {@code null} for none
     */
    public final void setChildrenLoadErrorHandler(BiConsumer<TreeItem<T>, Throwable> value) {
        childrenLoadErrorHandler.set(value);
    }

    // ==================== Branch Filter ====================

    private final ObjectProperty<Predicate<TreeItem<T>>> branchFilter =
            new SimpleObjectProperty<>(this, "branchFilter") {
                @Override
                protected void invalidated() {
                    rows.loads().setBranchFilter(get());
                }
            };

    /**
     * Decides which items without children may get some: they have an arrow, and expanding them
     * asks the {@link #childrenLoaderProperty() childrenLoader}. Without a loader the filter has
     * no effect on the arrows. It is only asked about items without children, and not about a
     * hidden root. {@code null}, the default, stands for not known: every item has an arrow until
     * its first page turns out to be empty.
     *
     * <p>The filter is called often and must be fast. For items of a class that overrides
     * {@link TreeItem#isLeaf()}, {@code item -> !item.isLeaf()} keeps the answer of the class.
     *
     * @return the branch-filter property
     */
    public final ObjectProperty<Predicate<TreeItem<T>>> branchFilterProperty() {
        return branchFilter;
    }

    /**
     * Returns the branch filter.
     *
     * @return the branch filter, or {@code null}
     */
    public final Predicate<TreeItem<T>> getBranchFilter() {
        return branchFilter.get();
    }

    /**
     * Sets the branch filter.
     *
     * @param value the branch filter, or {@code null} if it is not known which items have children
     */
    public final void setBranchFilter(Predicate<TreeItem<T>> value) {
        branchFilter.set(value);
    }

    // ==================== Item Key Factory ====================

    private final ObjectProperty<Function<T, Object>> itemKeyFactory =
            new SimpleObjectProperty<>(this, "itemKeyFactory") {
                @Override
                protected void invalidated() {
                    rows.loads().setKeyFactory(get());
                }
            };

    /**
     * Returns the key by which a loaded value is recognized as one that is there already, for
     * example an id. With a key, {@link #reload(TreeItem) reloading} a branch keeps the items that
     * are still there, and with them what is selected, expanded and loaded below them; only their
     * value is replaced. A later page that brings an item the branch already has does not show it
     * twice; the item stays where it is. Keys are only compared among the children of one parent,
     * where each has to be another one; an item whose key is {@code null} is never taken for
     * another. Without a factory, the default, nothing is merged.
     *
     * @return the item-key-factory property
     */
    public final ObjectProperty<Function<T, Object>> itemKeyFactoryProperty() {
        return itemKeyFactory;
    }

    /**
     * Returns the item-key factory.
     *
     * @return the key factory, or {@code null}
     */
    public final Function<T, Object> getItemKeyFactory() {
        return itemKeyFactory.get();
    }

    /**
     * Sets the item-key factory.
     *
     * @param value the key factory, or {@code null} to merge nothing
     */
    public final void setItemKeyFactory(Function<T, Object> value) {
        itemKeyFactory.set(value);
    }

    // ==================== Auto Load More ====================

    private final BooleanProperty autoLoadMore =
            new SimpleBooleanProperty(this, "autoLoadMore", DEFAULT_AUTO_LOAD_MORE);

    /**
     * Whether an open branch asks for its next page when its end comes close to the visible rows.
     * Otherwise its last row offers to load more. After a failure or an empty page the user is
     * asked in any case. The default is {@code true}.
     *
     * @return the auto-load-more property
     */
    public final BooleanProperty autoLoadMoreProperty() {
        return autoLoadMore;
    }

    /**
     * Returns whether the next page is asked for automatically.
     *
     * @return {@code true} if scrolling loads more
     */
    public final boolean isAutoLoadMore() {
        return autoLoadMore.get();
    }

    /**
     * Sets whether the next page is asked for automatically.
     *
     * @param value {@code true} to load more while scrolling
     */
    public final void setAutoLoadMore(boolean value) {
        autoLoadMore.set(value);
    }

    // ==================== Loading Graphic Factory ====================

    private final ObjectProperty<Supplier<Node>> loadingGraphicFactory =
            new SimpleObjectProperty<>(this, "loadingGraphicFactory");

    /**
     * Factory for the graphic that shows that children are on their way, in place of the arrow
     * for the first page of a branch and in its last row for the next ones. A hidden root, and a
     * first page that is tried again after a failure, show it in the last row as well. When
     * {@code null} (the default) it is an {@link RXCircularProgressIndicator}, which also stands
     * in for a {@code null} result. Three small dots that jump:
     *
     * <pre>{@code
     * tree.setLoadingGraphicFactory(() -> {
     *     RXDotPulse dots = new RXDotPulse();
     *     dots.setDotSize(3);
     *     dots.setDotGap(2);
     *     dots.setStyle("-rx-dot-fill: -fx-text-background-color;");
     *     return dots;
     * });
     * }</pre>
     *
     * <p>Branches load at the same time, so every call must return a new node. A row keeps its
     * node and shows it again when it loads the next time. The node
     * <ul>
     *   <li>gets its preferred size. There is room for about 16 pixels in width at a font size of
     *       12 pixels before it touches the text, and for the height of a row;</li>
     *   <li>takes its color from {@code -fx-text-background-color} if it is to be seen on a
     *       selected row as well, where the accent color can be the color of the row;</li>
     *   <li>does not receive mouse input, and should not be focusable;</li>
     *   <li>has to pause an endless animation of its own while it is hidden, or the animation
     *       keeps running and holds on to the view.
     *       {@link io.github.leewyatt.rxcontrols.utils.RXTreeShowingProperty} tells when it is;
     *       {@link RXDotPulse} and {@link RXBarSpinner} do it by themselves.</li>
     * </ul>
     *
     * @return the loading graphic factory property
     */
    public final ObjectProperty<Supplier<Node>> loadingGraphicFactoryProperty() {
        return loadingGraphicFactory;
    }

    /**
     * Returns the loading graphic factory.
     *
     * @return the loading graphic factory, or {@code null}
     */
    public final Supplier<Node> getLoadingGraphicFactory() {
        return loadingGraphicFactory.get();
    }

    /**
     * Sets the loading graphic factory.
     *
     * @param value the loading graphic factory, or {@code null} for the default indicator
     */
    public final void setLoadingGraphicFactory(Supplier<Node> value) {
        loadingGraphicFactory.set(value);
    }

    // ==================== Status Row Texts ====================

    private final StringProperty loadingText =
            new SimpleStringProperty(this, "loadingText", Translations.text("RXTreeView.loading"));

    /**
     * What the last row of a branch says while the next page is on its way, next to the graphic
     * of the {@link #loadingGraphicFactoryProperty() loadingGraphicFactory}. The first page
     * shows only the graphic, in place of the arrow, unless the branch is a hidden root or is
     * tried again after a failure. The initial value is {@code "Loading…"}, translated for the
     * default locale when the view is created; {@code null} and an empty text leave the graphic
     * alone.
     *
     * @return the loading text property
     */
    public final StringProperty loadingTextProperty() {
        return loadingText;
    }

    /**
     * Returns the loading text.
     *
     * @return the loading text, or {@code null}
     */
    public final String getLoadingText() {
        return loadingText.get();
    }

    /**
     * Sets the loading text.
     *
     * @param value the loading text, or {@code null} for the graphic alone
     */
    public final void setLoadingText(String value) {
        loadingText.set(value);
    }

    private final StringProperty loadFailedText =
            new SimpleStringProperty(this, "loadFailedText", Translations.text("RXTreeView.loadFailed"));

    /**
     * What the last row of a branch says after loading failed, in front of the
     * {@link #retryButtonTextProperty() retryButtonText}. All branches share the text; the cause
     * goes to the {@link #childrenLoadErrorHandlerProperty() childrenLoadErrorHandler}. The
     * initial value is {@code "Couldn't load"}, translated for the default locale when the view
     * is created; {@code null} and an empty text show no message.
     *
     * @return the load-failed text property
     */
    public final StringProperty loadFailedTextProperty() {
        return loadFailedText;
    }

    /**
     * Returns the load-failed text.
     *
     * @return the load-failed text, or {@code null}
     */
    public final String getLoadFailedText() {
        return loadFailedText.get();
    }

    /**
     * Sets the load-failed text.
     *
     * @param value the load-failed text, or {@code null} for no message
     */
    public final void setLoadFailedText(String value) {
        loadFailedText.set(value);
    }

    private final StringProperty retryButtonText =
            new SimpleStringProperty(this, "retryButtonText", Translations.text("RXTreeView.retryButton"));

    /**
     * What the last row of a branch offers after loading failed. The initial value is the default
     * text, {@code "Retry"} translated for the default locale when the view is created;
     * {@code null} and an empty text use the default text, since the row has to say what a click
     * does.
     *
     * @return the retry button text property
     */
    public final StringProperty retryButtonTextProperty() {
        return retryButtonText;
    }

    /**
     * Returns the retry button text.
     *
     * @return the retry button text, or {@code null}
     */
    public final String getRetryButtonText() {
        return retryButtonText.get();
    }

    /**
     * Sets the retry button text.
     *
     * @param value the retry button text, or {@code null} for the default
     */
    public final void setRetryButtonText(String value) {
        retryButtonText.set(value);
    }

    private final StringProperty loadMoreButtonText =
            new SimpleStringProperty(this, "loadMoreButtonText", Translations.text("RXTreeView.loadMoreButton"));

    /**
     * What the last row of a branch offers when there is another page that is not asked for by
     * itself, see {@link #autoLoadMoreProperty() autoLoadMore}. The initial value is the default
     * text, {@code "Load more"} translated for the default locale when the view is created;
     * {@code null} and an empty text use the default text, since the row has to say what a click
     * does.
     *
     * @return the load-more button text property
     */
    public final StringProperty loadMoreButtonTextProperty() {
        return loadMoreButtonText;
    }

    /**
     * Returns the load-more button text.
     *
     * @return the load-more button text, or {@code null}
     */
    public final String getLoadMoreButtonText() {
        return loadMoreButtonText.get();
    }

    /**
     * Sets the load-more button text.
     *
     * @param value the load-more button text, or {@code null} for the default
     */
    public final void setLoadMoreButtonText(String value) {
        loadMoreButtonText.set(value);
    }

    // ==================== Loading ====================

    /**
     * Loads more children of an item: the first page if there is none yet, without expanding the
     * item, else the next one, or the page that failed. While a page is on its way nothing new is
     * asked for.
     *
     * <p>The returned stage completes on the JavaFX thread once the answer is in the tree, with
     * the state the item has then. It never completes exceptionally: after a failure the state is
     * {@link LoadState#FAILED}. If the request is replaced by a {@link #reload(TreeItem)}, the
     * stage waits for that one; if the item leaves the tree or the root is replaced, the state is
     * {@link LoadState#NOT_LOADED}. It is complete already when there is nothing to load.
     *
     * @param item the item; nothing happens if it is not in the tree
     * @return completes with the state after loading
     */
    public final CompletionStage<LoadState> loadMore(TreeItem<T> item) {
        return rows.isInTree(item) ? rows.loads().loadMore(item) : notInTree();
    }

    /**
     * Loads the children of an item again, from the first page. The present ones stay until the
     * answer is there and are replaced by it then; pages after the first are loaded again when
     * they are needed. With an {@link #itemKeyFactoryProperty() itemKeyFactory} items that are
     * still there are kept, and what is loaded below them is not loaded again. When the selected
     * item is not on the first page and there are more, the branch is selected in its place.
     *
     * @param item the item; nothing happens if it is not in the tree or there is no
     *             {@link #childrenLoaderProperty() childrenLoader}
     * @return completes like that of {@link #loadMore(TreeItem)}
     */
    public final CompletionStage<LoadState> reload(TreeItem<T> item) {
        return rows.isInTree(item) ? rows.loads().reload(item) : notInTree();
    }

    private static CompletionStage<LoadState> notInTree() {
        return CompletableFuture.completedStage(LoadState.NOT_LOADED);
    }

    /**
     * Returns how far the children of an item are loaded. An item whose children the application
     * added, or that cannot have any, is {@link LoadState#LOADED}.
     *
     * @param item the item
     * @return the state, {@link LoadState#NOT_LOADED} for an item that is not in the tree
     */
    public final LoadState getLoadState(TreeItem<T> item) {
        return rows.isInTree(item) ? rows.loads().stateOf(item) : LoadState.NOT_LOADED;
    }

    /**
     * Returns why the last request for children of an item failed.
     *
     * @param item the item
     * @return the cause, or {@code null} unless the state is {@link LoadState#FAILED}
     */
    public final Throwable getLoadError(TreeItem<T> item) {
        return rows.isInTree(item) ? rows.loads().errorOf(item) : null;
    }

    /**
     * Returns whether an item may have children that are not in the tree yet: its first page has
     * not been asked for, a request is on its way or failed, or there is a next page.
     *
     * @param item the item
     * @return {@code true} if {@link #loadMore(TreeItem)} may bring more children
     */
    public final boolean hasMore(TreeItem<T> item) {
        return rows.isInTree(item) && rows.loads().hasMore(item);
    }

    // ==================== Item Drag Enabled ====================

    private final BooleanProperty itemDragEnabled = new SimpleBooleanProperty(this, "itemDragEnabled");

    /**
     * Whether the user can move items: by dragging a row, or with {@code Alt+Shift} and the arrow
     * keys. A line shows where the item would go, a frame which item would take it in. Holding the
     * pointer over a closed branch opens it, {@code Esc} cancels. Only the pressed item moves, also
     * while several are selected; the root stays where it is. A touch scrolls the view instead.
     *
     * <p>The default is {@code false}, as moving changes the tree.
     * {@link #moveItem(TreeItem, TreeItem, int)} works in any case.
     *
     * @return the item-drag-enabled property
     */
    public final BooleanProperty itemDragEnabledProperty() {
        return itemDragEnabled;
    }

    /**
     * Returns whether the user can move items.
     *
     * @return {@code true} if items can be moved
     */
    public final boolean isItemDragEnabled() {
        return itemDragEnabled.get();
    }

    /**
     * Sets whether the user can move items.
     *
     * @param value {@code true} to let the user move items
     */
    public final void setItemDragEnabled(boolean value) {
        itemDragEnabled.set(value);
    }

    // ==================== Drop Validator ====================

    private final ObjectProperty<Predicate<ItemMove<T>>> dropValidator =
            new SimpleObjectProperty<>(this, "dropValidator") {
                @Override
                protected void invalidated() {
                    moves.setValidator(get());
                }
            };

    /**
     * Decides whether the user may make a move, for example which kinds of items can contain which
     * others. A row does not take an item in where it returns {@code false} for
     * {@link DropPosition#INSIDE}, and then stands for the places before and after it only.
     * {@code null}, the default, allows every move that keeps the tree a tree.
     *
     * <p>It is asked again and again during a drag: it must be fast and must not change the tree.
     * An item the {@link #branchFilterProperty() branchFilter} calls a leaf takes nothing in
     * anyway. Without an {@link #itemKeyFactoryProperty() itemKeyFactory} neither does a parent
     * that is not completely loaded: a moved item could not be recognized in a page that comes
     * later.
     *
     * @return the drop-validator property
     */
    public final ObjectProperty<Predicate<ItemMove<T>>> dropValidatorProperty() {
        return dropValidator;
    }

    /**
     * Returns the drop validator.
     *
     * @return the drop validator, or {@code null}
     */
    public final Predicate<ItemMove<T>> getDropValidator() {
        return dropValidator.get();
    }

    /**
     * Sets the drop validator.
     *
     * @param value the drop validator, or {@code null} to allow every possible move
     */
    public final void setDropValidator(Predicate<ItemMove<T>> value) {
        dropValidator.set(value);
    }

    // ==================== On Item Move Request ====================

    private ObjectProperty<EventHandler<RXTreeViewMoveEvent<T>>> onItemMoveRequest;

    /**
     * Handler invoked before the user moves an item. Consuming the event keeps the item where it
     * is, for good or until the application {@linkplain ItemMove#apply() applies} the move:
     *
     * <pre>{@code
     * tree.setOnItemMoveRequest(event -> {
     *     event.consume();
     *     save(event.getMove()).thenRun(() -> Platform.runLater(event.getMove()::apply));
     * });
     * }</pre>
     *
     * @return the on-item-move-request property
     */
    public final ObjectProperty<EventHandler<RXTreeViewMoveEvent<T>>> onItemMoveRequestProperty() {
        if (onItemMoveRequest == null) {
            onItemMoveRequest = new ObjectPropertyBase<>() {
                @Override
                protected void invalidated() {
                    setEventHandler(RXTreeViewMoveEvent.moveRequestType(), get());
                }

                @Override
                public Object getBean() {
                    return RXTreeView.this;
                }

                @Override
                public String getName() {
                    return "onItemMoveRequest";
                }
            };
        }
        return onItemMoveRequest;
    }

    /**
     * Returns the move-request handler.
     *
     * @return the move-request handler, or {@code null}
     */
    public final EventHandler<RXTreeViewMoveEvent<T>> getOnItemMoveRequest() {
        return onItemMoveRequest == null ? null : onItemMoveRequest.get();
    }

    /**
     * Sets the move-request handler.
     *
     * @param value the move-request handler, or {@code null} for none
     */
    public final void setOnItemMoveRequest(EventHandler<RXTreeViewMoveEvent<T>> value) {
        onItemMoveRequestProperty().set(value);
    }

    // ==================== On Item Moved ====================

    private ObjectProperty<EventHandler<RXTreeViewMoveEvent<T>>> onItemMoved;

    /**
     * Handler invoked after the user moved an item, or after a move was
     * {@linkplain ItemMove#apply() applied}. {@link #moveItem(TreeItem, TreeItem, int)} and
     * {@link ItemMove#undo()} do not invoke it.
     *
     * @return the on-item-moved property
     */
    public final ObjectProperty<EventHandler<RXTreeViewMoveEvent<T>>> onItemMovedProperty() {
        if (onItemMoved == null) {
            onItemMoved = new ObjectPropertyBase<>() {
                @Override
                protected void invalidated() {
                    setEventHandler(RXTreeViewMoveEvent.movedType(), get());
                }

                @Override
                public Object getBean() {
                    return RXTreeView.this;
                }

                @Override
                public String getName() {
                    return "onItemMoved";
                }
            };
        }
        return onItemMoved;
    }

    /**
     * Returns the item-moved handler.
     *
     * @return the item-moved handler, or {@code null}
     */
    public final EventHandler<RXTreeViewMoveEvent<T>> getOnItemMoved() {
        return onItemMoved == null ? null : onItemMoved.get();
    }

    /**
     * Sets the item-moved handler.
     *
     * @param value the item-moved handler, or {@code null} for none
     */
    public final void setOnItemMoved(EventHandler<RXTreeViewMoveEvent<T>> value) {
        onItemMovedProperty().set(value);
    }

    // ==================== Items ====================

    /**
     * Moves an item to another parent or to another place below its own one, for example because
     * the server says so. Unlike removing and adding it, this keeps what is selected and loaded at
     * the item and below it, and an answer that is still on its way for one of the parents does
     * not bring it back to its old place. When the new parent is collapsed, it takes over the
     * selection of the item.
     *
     * <p>Neither the {@link #dropValidatorProperty() dropValidator} is asked nor an event fired.
     *
     * @param item   the item
     * @param parent the new parent
     * @param index  the index among the children of the parent once the item has left its old
     *               place, see {@link ItemMove#getIndex()}; an index out of range stands for the
     *               nearest end
     * @return {@code true} if the item was moved; {@code false} if it is there already, if it is
     *         the root, if one of the two is not in the tree, if the parent is the item or below
     *         it, or, without an {@link #itemKeyFactoryProperty() itemKeyFactory}, if the parent
     *         is not completely loaded or the old one is being reloaded
     */
    public final boolean moveItem(TreeItem<T> item, TreeItem<T> parent, int index) {
        return moves.move(item, parent, index);
    }

    /**
     * Returns whether an item has a row, that is whether it is in the tree and neither a
     * collapsed ancestor nor the {@link #filterProperty() filter} hides it. The row may be
     * scrolled out of view.
     *
     * @param item the item, or {@code null}
     * @return {@code true} if the item has a row
     */
    public final boolean isItemVisible(TreeItem<T> item) {
        return rows.rowOf(item) != null;
    }

    // ==================== Scrolling ====================

    // The item the next layout pass scrolls to.
    private TreeItem<T> pendingScrollItem;
    private RXScrollAlignment pendingScrollAlignment = RXScrollAlignment.NEAREST;

    /**
     * Scrolls the minimum distance that makes an item visible
     * ({@link RXScrollAlignment#NEAREST}); see {@link #scrollTo(TreeItem, RXScrollAlignment)}.
     *
     * @param item the item
     */
    public final void scrollTo(TreeItem<T> item) {
        scrollTo(item, RXScrollAlignment.NEAREST);
    }

    /**
     * Expands the collapsed ancestors of an item and scrolls to it on the next layout pass.
     * Nothing happens for an item that is not in the tree or hidden by the
     * {@link #filterProperty() filter}.
     *
     * @param item      the item
     * @param alignment where the row should land; {@code null} is treated as
     *                  {@link RXScrollAlignment#NEAREST}
     */
    public final void scrollTo(TreeItem<T> item, RXScrollAlignment alignment) {
        if (item == null || !rows.isInTree(item)) {
            return;
        }
        rows.openAncestors(item);
        if (rows.rowOf(item) == null) {
            return;
        }
        pendingScrollItem = item;
        pendingScrollAlignment = alignment == null ? RXScrollAlignment.NEAREST : alignment;
        requestLayout();
    }

    // ==================== CSS Metadata ====================

    private static final class StyleableProperties {

        private static final CssMetaData<RXTreeView<?>, Number> FIXED_CELL_SIZE =
                new CssMetaData<>("-fx-fixed-cell-size", SizeConverter.getInstance(),
                        DEFAULT_FIXED_CELL_SIZE) {
                    @Override
                    public boolean isSettable(RXTreeView<?> node) {
                        return !node.fixedCellSize.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXTreeView<?> node) {
                        return (StyleableProperty<Number>) node.fixedCellSizeProperty();
                    }
                };

        private static final CssMetaData<RXTreeView<?>, Boolean> SMOOTH_SCROLLING =
                new CssMetaData<>("-rx-smooth-scrolling", BooleanConverter.getInstance(),
                        DEFAULT_SMOOTH_SCROLLING) {
                    @Override
                    public boolean isSettable(RXTreeView<?> node) {
                        return !node.smoothScrolling.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXTreeView<?> node) {
                        return (StyleableProperty<Boolean>) node.smoothScrollingProperty();
                    }
                };

        private static final CssMetaData<RXTreeView<?>, RXSmoothScrollMode> SMOOTH_SCROLL_MODE =
                new CssMetaData<>("-rx-smooth-scroll-mode", new EnumConverter<>(RXSmoothScrollMode.class),
                        DEFAULT_SMOOTH_SCROLL_MODE) {
                    @Override
                    public boolean isSettable(RXTreeView<?> node) {
                        return !node.smoothScrollMode.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<RXSmoothScrollMode> getStyleableProperty(RXTreeView<?> node) {
                        return (StyleableProperty<RXSmoothScrollMode>) node.smoothScrollModeProperty();
                    }
                };

        private static final CssMetaData<RXTreeView<?>, Number> WHEEL_MULTIPLIER =
                new CssMetaData<>("-rx-wheel-multiplier", SizeConverter.getInstance(),
                        RXSmoothScrollOptions.DEFAULT_WHEEL_MULTIPLIER) {
                    @Override
                    public boolean isSettable(RXTreeView<?> node) {
                        return !node.wheelMultiplier.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXTreeView<?> node) {
                        return (StyleableProperty<Number>) node.wheelMultiplierProperty();
                    }
                };

        private static final CssMetaData<RXTreeView<?>, Boolean> ANIMATED =
                new CssMetaData<>("-fx-animated", BooleanConverter.getInstance(), DEFAULT_ANIMATED) {
                    @Override
                    public boolean isSettable(RXTreeView<?> node) {
                        return !node.animated.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXTreeView<?> node) {
                        return (StyleableProperty<Boolean>) node.animatedProperty();
                    }
                };

        private static final CssMetaData<RXTreeView<?>, Duration> ANIMATION_DURATION =
                new CssMetaData<>("-rx-animation-duration", DurationConverter.getInstance(),
                        DEFAULT_ANIMATION_DURATION) {
                    @Override
                    public boolean isSettable(RXTreeView<?> node) {
                        return !node.animationDuration.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Duration> getStyleableProperty(RXTreeView<?> node) {
                        return (StyleableProperty<Duration>) node.animationDurationProperty();
                    }
                };

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static {
            List<CssMetaData<? extends Styleable, ?>> styleables =
                    new ArrayList<>(Control.getClassCssMetaData());
            Collections.addAll(styleables, FIXED_CELL_SIZE, SMOOTH_SCROLLING, SMOOTH_SCROLL_MODE,
                    WHEEL_MULTIPLIER, ANIMATED, ANIMATION_DURATION);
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
