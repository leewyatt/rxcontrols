package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXTreeViewActionEvent;
import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.internal.TreeViewAccess;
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
import javafx.scene.control.TreeItem;
import javafx.util.Callback;
import javafx.util.StringConverter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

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
 * {@code Shortcut+A} selects every shown item, {@code *} expands the branch and its siblings,
 * and {@code Enter} does what a double-click does. There is no property to switch the keyboard
 * handling off; to disable a key, add a consuming filter for
 * {@link javafx.scene.input.KeyEvent#KEY_PRESSED}.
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
    private static final boolean DEFAULT_SMOOTH_SCROLLING = true;
    private static final RXSmoothScrollMode DEFAULT_SMOOTH_SCROLL_MODE = RXSmoothScrollOptions.DEFAULT_MODE;

    static {
        TreeViewAccess.install(new TreeViewAccess.Bridge() {
            @Override
            public <T> TreeRows<T> rows(RXTreeView<T> view) {
                return view.rows;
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
            rows.setRoot(get(), isShowRoot());
        }
    };

    /**
     * The root of the tree, or {@code null} for an empty view. Another root starts without a
     * selection.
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
     * Whether the root has a row. A hidden root is expanded, and its children are the first
     * level of the tree. The default is {@code true}.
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
     * {@code Enter} activates, or {@code null} when there is none. It follows the
     * keyboard, the pointer and a selection made from code.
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

    // ==================== Items ====================

    /**
     * Returns whether an item has a row, that is whether it is in the tree and not hidden by a
     * collapsed ancestor. The row may be scrolled out of view.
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
     * Nothing happens for an item that is not in the tree.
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

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static {
            List<CssMetaData<? extends Styleable, ?>> styleables =
                    new ArrayList<>(Control.getClassCssMetaData());
            Collections.addAll(styleables, FIXED_CELL_SIZE, SMOOTH_SCROLLING, SMOOTH_SCROLL_MODE,
                    WHEEL_MULTIPLIER);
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
