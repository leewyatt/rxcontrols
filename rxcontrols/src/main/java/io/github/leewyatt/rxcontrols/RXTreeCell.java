package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.TreeViewAccess;
import io.github.leewyatt.rxcontrols.internal.tree.TreeRow;
import io.github.leewyatt.rxcontrols.internal.tree.TreeRows;
import io.github.leewyatt.rxcontrols.skins.RXTreeCellSkin;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.css.CssMetaData;
import javafx.css.PseudoClass;
import javafx.css.Styleable;
import javafx.css.StyleableBooleanProperty;
import javafx.css.StyleableDoubleProperty;
import javafx.css.StyleableObjectProperty;
import javafx.css.StyleableProperty;
import javafx.css.converter.BooleanConverter;
import javafx.css.converter.PaintConverter;
import javafx.css.converter.SizeConverter;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.control.IndexedCell;
import javafx.scene.control.Labeled;
import javafx.scene.control.Skin;
import javafx.scene.control.TreeItem;
import javafx.scene.paint.Paint;
import javafx.util.StringConverter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Cell for an {@link RXTreeView}. One cell renders one row; the tree view recycles a small
 * pool of cells across the visible rows, so the item and the index of a cell change as the
 * view scrolls or a branch opens.
 *
 * <p>Content follows the standard {@link javafx.scene.control.Cell} contract: override
 * {@link #updateItem(Object, boolean)}, call {@code super.updateItem(item, empty)} first,
 * clear {@code text} and {@code graphic} on the empty branch and render them otherwise.
 * {@link #getTreeItem()} is up to date by then. Sub-nodes must be cached fields:
 * {@code updateItem} runs on every re-bind, not once per row.
 *
 * <pre>{@code
 * treeView.setCellFactory(view -> new RXTreeCell<Employee>() {
 *     private final Circle dot = new Circle(4);
 *
 *     @Override
 *     protected void updateItem(Employee item, boolean empty) {
 *         super.updateItem(item, empty);
 *         if (empty) {
 *             setText(null);
 *             setGraphic(null);
 *         } else {
 *             setText(primaryText(item));
 *             setGraphic(dot);
 *         }
 *     }
 * });
 * }</pre>
 *
 * <p>A bare {@code RXTreeCell} renders nothing; the default cells of the tree view show the
 * text and the graphic of the item. The indent and the arrow in front of the content belong to
 * the skin and need no wiring. The arrow is {@code .arrow-button > .arrow}; the cell is
 * {@code :branch} while its item can be opened, {@code :expanded} while it is open, and
 * {@code :loading} while the {@link RXTreeView#loadingGraphicFactoryProperty() loading graphic}
 * shows in place of the arrow because the first children are on their way.
 *
 * <p>The tree view owns the position and the visibility of its cells: it lays them out through
 * {@code layoutX}/{@code layoutY} and hides parked ones through {@code visible}. Do not bind
 * those properties, and do not change the view's state or settings from listeners on them.
 *
 * @param <T> the value type of the tree items
 */
public class RXTreeCell<T> extends IndexedCell<T> {

    private static final PseudoClass BRANCH_PSEUDO_CLASS = PseudoClass.getPseudoClass("branch");
    private static final PseudoClass EXPANDED_PSEUDO_CLASS = PseudoClass.getPseudoClass("expanded");
    private static final PseudoClass LOADING_PSEUDO_CLASS = PseudoClass.getPseudoClass("loading");

    /**
     * Default distance each level is indented by, in pixels.
     */
    public static final double DEFAULT_INDENT = 18.0;

    // What the last update found, to lay the cell out again only when it changed.
    private int depth;
    private boolean branch;
    private boolean expanded;

    /**
     * Creates an empty tree cell.
     */
    public RXTreeCell() {
        getStyleClass().add("rx-tree-cell");
        setAccessibleRole(AccessibleRole.TREE_ITEM);
        // Cells are not Tab stops: the tree view is the single focus owner.
        setFocusTraversable(false);
    }

    // ==================== Accessibility ====================

    /**
     * Answers for the row as {@link javafx.scene.control.TreeCell} does. Only rows in the
     * viewport have a cell, so a parent or a child that is scrolled out of view is reported as
     * {@code null}.
     *
     * @param attribute  the requested accessible attribute
     * @param parameters optional attribute parameters
     * @return the attribute value
     */
    @Override
    public Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
        RXTreeView<T> view = getTreeView();
        TreeItem<T> item = getTreeItem();
        return switch (attribute) {
            case TREE_ITEM_PARENT -> item == null ? null : rowOf(item.getParent());
            case TREE_ITEM_COUNT -> shownChildren().size();
            case TREE_ITEM_AT_INDEX -> {
                List<TreeItem<T>> children = shownChildren();
                int index = parameters.length > 0 && parameters[0] instanceof Integer number ? number : -1;
                yield index >= 0 && index < children.size() ? rowOf(children.get(index)) : null;
            }
            case LEAF -> !branch;
            case EXPANDED -> expanded;
            case INDEX -> getIndex();
            case SELECTED -> isSelected();
            case DISCLOSURE_LEVEL -> view == null ? 0 : TreeViewAccess.rows(view).levelOf(item);
            default -> super.queryAccessibleAttribute(attribute, parameters);
        };
    }

    private List<TreeItem<T>> shownChildren() {
        return expanded ? TreeViewAccess.rows(getTreeView()).shownChildren(getTreeItem()) : List.of();
    }

    private Object rowOf(TreeItem<T> item) {
        RXTreeView<T> view = getTreeView();
        int index = view == null ? -1 : TreeViewAccess.rows(view).indexOf(item);
        return index < 0 ? null : view.queryAccessibleAttribute(AccessibleAttribute.ROW_AT_INDEX, index);
    }

    /**
     * Expands or collapses the item, or moves the keyboard cursor of the tree view to it; other
     * actions defer to the superclass.
     *
     * @param action     the action to execute
     * @param parameters optional action parameters
     */
    @Override
    public void executeAccessibleAction(AccessibleAction action, Object... parameters) {
        RXTreeView<T> view = getTreeView();
        TreeItem<T> item = getTreeItem();
        switch (action) {
            case EXPAND, COLLAPSE -> {
                if (item != null) {
                    TreeViewAccess.rows(view).setOpen(item, action == AccessibleAction.EXPAND);
                }
            }
            case REQUEST_FOCUS -> {
                if (item != null) {
                    TreeViewAccess.setFocusedItem(view, item);
                }
            }
            default -> super.executeAccessibleAction(action, parameters);
        }
    }

    // ==================== Tree View ====================

    private final ReadOnlyObjectWrapper<RXTreeView<T>> treeView = new ReadOnlyObjectWrapper<>(this, "treeView");

    /**
     * The tree view that owns this cell.
     *
     * @return the read-only tree-view property
     */
    public final ReadOnlyObjectProperty<RXTreeView<T>> treeViewProperty() {
        return treeView.getReadOnlyProperty();
    }

    /**
     * Returns the tree view that owns this cell.
     *
     * @return the owning tree view, or {@code null} if not attached
     */
    public final RXTreeView<T> getTreeView() {
        return treeView.get();
    }

    /**
     * Updates the owning tree view. Intended for the skin that hosts this cell, not for
     * application code. Called once when the cell is created.
     *
     * @param treeView the owning tree view
     */
    public final void updateTreeView(RXTreeView<T> treeView) {
        this.treeView.set(treeView);
    }

    // ==================== Tree Item ====================

    private final ReadOnlyObjectWrapper<TreeItem<T>> treeItem = new ReadOnlyObjectWrapper<>(this, "treeItem");

    /**
     * The tree item this cell currently renders, or {@code null} while the cell is empty. Its
     * value is the {@link #itemProperty() item} of the cell.
     *
     * @return the read-only tree-item property
     */
    public final ReadOnlyObjectProperty<TreeItem<T>> treeItemProperty() {
        return treeItem.getReadOnlyProperty();
    }

    /**
     * Returns the tree item this cell currently renders.
     *
     * @return the tree item, or {@code null} while the cell is empty
     */
    public final TreeItem<T> getTreeItem() {
        return treeItem.get();
    }

    // ==================== Indent ====================

    private final DoubleProperty indent = new StyleableDoubleProperty(DEFAULT_INDENT) {
        @Override
        protected void invalidated() {
            requestLayout();
        }

        @Override
        public CssMetaData<? extends Styleable, Number> getCssMetaData() {
            return StyleableProperties.INDENT;
        }

        @Override
        public Object getBean() {
            return RXTreeCell.this;
        }

        @Override
        public String getName() {
            return "indent";
        }
    };

    /**
     * The distance each level is indented by. A negative or non-finite value is treated as
     * {@link #DEFAULT_INDENT}. Styleable via {@code -fx-indent}.
     *
     * @return the indent property
     */
    public final DoubleProperty indentProperty() {
        return indent;
    }

    /**
     * Returns the indent per level.
     *
     * @return the indent
     */
    public final double getIndent() {
        return indent.get();
    }

    /**
     * Sets the indent per level.
     *
     * @param value the indent
     */
    public final void setIndent(double value) {
        indent.set(value);
    }

    // ==================== Ripple Fill ====================

    private final ObjectProperty<Paint> rippleFill =
            new StyleableObjectProperty<>(RXRipplePane.DEFAULT_RIPPLE_FILL) {
                @Override
                public CssMetaData<? extends Styleable, Paint> getCssMetaData() {
                    return StyleableProperties.RIPPLE_FILL;
                }

                @Override
                public Object getBean() {
                    return RXTreeCell.this;
                }

                @Override
                public String getName() {
                    return "rippleFill";
                }
            };

    /**
     * Fill used for the press ripple and the hover state overlay. Initial value is
     * {@link RXRipplePane#DEFAULT_RIPPLE_FILL}; the user-agent stylesheet points it
     * at the {@code -rx-state-overlay-color} token.
     *
     * @return the ripple-fill property
     */
    public final ObjectProperty<Paint> rippleFillProperty() {
        return rippleFill;
    }

    /**
     * Returns the ripple fill.
     *
     * @return the ripple fill, or {@code null}
     */
    public final Paint getRippleFill() {
        return rippleFill.get();
    }

    /**
     * Sets the ripple fill.
     *
     * @param value the ripple fill, or {@code null} for no fill
     */
    public final void setRippleFill(Paint value) {
        rippleFill.set(value);
    }

    // ==================== Ripple Opacity ====================

    private final DoubleProperty rippleOpacity =
            new StyleableDoubleProperty(RXRipplePane.DEFAULT_RIPPLE_OPACITY) {
                @Override
                public CssMetaData<? extends Styleable, Number> getCssMetaData() {
                    return StyleableProperties.RIPPLE_OPACITY;
                }

                @Override
                public Object getBean() {
                    return RXTreeCell.this;
                }

                @Override
                public String getName() {
                    return "rippleOpacity";
                }
            };

    /**
     * Peak opacity for the press ripple and state overlay. Initial value is
     * {@link RXRipplePane#DEFAULT_RIPPLE_OPACITY}.
     *
     * @return the ripple-opacity property
     */
    public final DoubleProperty rippleOpacityProperty() {
        return rippleOpacity;
    }

    /**
     * Returns the ripple opacity.
     *
     * @return the ripple opacity
     */
    public final double getRippleOpacity() {
        return rippleOpacity.get();
    }

    /**
     * Sets the ripple opacity.
     *
     * @param value the ripple opacity
     */
    public final void setRippleOpacity(double value) {
        rippleOpacity.set(value);
    }

    // ==================== Ripple Enabled ====================

    private final BooleanProperty rippleEnabled =
            new StyleableBooleanProperty(RXRipplePane.DEFAULT_RIPPLE_ENABLED) {
                @Override
                public CssMetaData<? extends Styleable, Boolean> getCssMetaData() {
                    return StyleableProperties.RIPPLE_ENABLED;
                }

                @Override
                public Object getBean() {
                    return RXTreeCell.this;
                }

                @Override
                public String getName() {
                    return "rippleEnabled";
                }
            };

    /**
     * Whether pressing the row creates a ripple. Initial value is
     * {@link RXRipplePane#DEFAULT_RIPPLE_ENABLED}.
     *
     * @return the ripple-enabled property
     */
    public final BooleanProperty rippleEnabledProperty() {
        return rippleEnabled;
    }

    /**
     * Returns whether ripple interaction is enabled.
     *
     * @return whether ripple interaction is enabled
     */
    public final boolean isRippleEnabled() {
        return rippleEnabled.get();
    }

    /**
     * Sets whether ripple interaction is enabled.
     *
     * @param value {@code true} to enable ripple interaction
     */
    public final void setRippleEnabled(boolean value) {
        rippleEnabled.set(value);
    }

    // ==================== State Overlay Enabled ====================

    private final BooleanProperty stateOverlayEnabled =
            new StyleableBooleanProperty(RXRipplePane.DEFAULT_STATE_OVERLAY_ENABLED) {
                @Override
                public CssMetaData<? extends Styleable, Boolean> getCssMetaData() {
                    return StyleableProperties.STATE_OVERLAY_ENABLED;
                }

                @Override
                public Object getBean() {
                    return RXTreeCell.this;
                }

                @Override
                public String getName() {
                    return "stateOverlayEnabled";
                }
            };

    /**
     * Whether the low-opacity state overlay shows while the pointer is inside the
     * row. Initial value is {@link RXRipplePane#DEFAULT_STATE_OVERLAY_ENABLED}.
     *
     * @return the state-overlay-enabled property
     */
    public final BooleanProperty stateOverlayEnabledProperty() {
        return stateOverlayEnabled;
    }

    /**
     * Returns whether the state overlay may show.
     *
     * @return whether the state overlay may show
     */
    public final boolean isStateOverlayEnabled() {
        return stateOverlayEnabled.get();
    }

    /**
     * Sets whether the state overlay may show.
     *
     * @param value {@code true} to allow the state overlay
     */
    public final void setStateOverlayEnabled(boolean value) {
        stateOverlayEnabled.set(value);
    }

    // ==================== Item resolution ====================

    /**
     * {@inheritDoc}
     *
     * <p>Resolves the tree item from the row of the owning tree view at index {@code i} and
     * pushes its value through {@link #updateItem(Object, boolean)}.
     */
    @Override
    public void updateIndex(int i) {
        super.updateIndex(i);
        RXTreeView<T> view = getTreeView();
        TreeRows<T> rows = view == null ? null : TreeViewAccess.rows(view);
        TreeRow<T> row = rows == null ? null : rows.get(i);
        TreeItem<T> shown = rows == null ? null : rows.itemAt(i);
        TreeItem<T> before = getTreeItem();
        if (before != null && before != shown && getGraphic() == before.getGraphic()) {
            // Another cell may show it by now, and a change of the text would take it back.
            setGraphic(null);
        }
        treeItem.set(shown);
        updateRow(row == null ? 0 : row.depth(), shown != null && rows.isBranch(shown),
                shown != null && rows.isBranch(shown) && rows.isOpen(shown));
        pseudoClassStateChanged(LOADING_PSEUDO_CLASS, shown != null && rows.isLoadingAtArrow(shown)
                && rows.loads().indicatorDelayOf(shown) <= 0.0);
        updateItem(shown == null ? null : shown.getValue(), shown == null);
    }

    private void updateRow(int newDepth, boolean newBranch, boolean newExpanded) {
        if (depth != newDepth || branch != newBranch) {
            depth = newDepth;
            branch = newBranch;
            pseudoClassStateChanged(BRANCH_PSEUDO_CLASS, newBranch);
            requestLayout();
        }
        if (expanded != newExpanded) {
            expanded = newExpanded;
            pseudoClassStateChanged(EXPANDED_PSEUDO_CLASS, newExpanded);
            notifyAccessibleAttributeChanged(AccessibleAttribute.EXPANDED);
        }
    }

    /**
     * {@inheritDoc}
     *
     * <p>The standard customization point, per the {@link javafx.scene.control.Cell} contract;
     * see the class description. This base implementation never touches text or graphic.
     */
    @Override
    protected void updateItem(T item, boolean empty) {
        super.updateItem(item, empty);
        if (empty) {
            // The viewport selects a re-bound cell right after updateIndex.
            updateSelected(false);
        }
    }

    /**
     * Resolves the text for {@code item} through the tree view's converter, falling back to
     * {@code item.toString()} (and the empty string for a {@code null} item) when no converter
     * is set. For use by subclasses overriding {@link #updateItem(Object, boolean)}.
     *
     * @param item the value of the tree item to render
     * @return the text, never {@code null}
     */
    protected final String primaryText(T item) {
        RXTreeView<T> view = getTreeView();
        StringConverter<T> converter = view == null ? null : view.getConverter();
        if (converter != null) {
            String text = converter.toString(item);
            return text == null ? "" : text;
        }
        return item == null ? "" : item.toString();
    }

    /** {@inheritDoc} */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXTreeCellSkin<>(this);
    }

    // ==================== CSS Metadata ====================

    private static final class StyleableProperties {

        private static final CssMetaData<RXTreeCell<?>, Number> INDENT =
                new CssMetaData<>("-fx-indent", SizeConverter.getInstance(), DEFAULT_INDENT) {
                    @Override
                    public boolean isSettable(RXTreeCell<?> cell) {
                        return !cell.indent.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXTreeCell<?> cell) {
                        return (StyleableProperty<Number>) cell.indentProperty();
                    }
                };

        private static final CssMetaData<RXTreeCell<?>, Paint> RIPPLE_FILL =
                new CssMetaData<>("-rx-ripple-fill",
                        PaintConverter.getInstance(), RXRipplePane.DEFAULT_RIPPLE_FILL) {
                    @Override
                    public boolean isSettable(RXTreeCell<?> cell) {
                        return !cell.rippleFill.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Paint> getStyleableProperty(RXTreeCell<?> cell) {
                        return (StyleableProperty<Paint>) cell.rippleFillProperty();
                    }
                };

        private static final CssMetaData<RXTreeCell<?>, Number> RIPPLE_OPACITY =
                new CssMetaData<>("-rx-ripple-opacity",
                        SizeConverter.getInstance(), RXRipplePane.DEFAULT_RIPPLE_OPACITY) {
                    @Override
                    public boolean isSettable(RXTreeCell<?> cell) {
                        return !cell.rippleOpacity.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXTreeCell<?> cell) {
                        return (StyleableProperty<Number>) cell.rippleOpacityProperty();
                    }
                };

        private static final CssMetaData<RXTreeCell<?>, Boolean> RIPPLE_ENABLED =
                new CssMetaData<>("-rx-ripple-enabled",
                        BooleanConverter.getInstance(), RXRipplePane.DEFAULT_RIPPLE_ENABLED) {
                    @Override
                    public boolean isSettable(RXTreeCell<?> cell) {
                        return !cell.rippleEnabled.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXTreeCell<?> cell) {
                        return (StyleableProperty<Boolean>) cell.rippleEnabledProperty();
                    }
                };

        private static final CssMetaData<RXTreeCell<?>, Boolean> STATE_OVERLAY_ENABLED =
                new CssMetaData<>("-rx-state-overlay-enabled",
                        BooleanConverter.getInstance(), RXRipplePane.DEFAULT_STATE_OVERLAY_ENABLED) {
                    @Override
                    public boolean isSettable(RXTreeCell<?> cell) {
                        return !cell.stateOverlayEnabled.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXTreeCell<?> cell) {
                        return (StyleableProperty<Boolean>) cell.stateOverlayEnabledProperty();
                    }
                };

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static {
            List<CssMetaData<? extends Styleable, ?>> styleables =
                    new ArrayList<>(Labeled.getClassCssMetaData());
            Collections.addAll(styleables, INDENT, RIPPLE_FILL, RIPPLE_OPACITY, RIPPLE_ENABLED,
                    STATE_OVERLAY_ENABLED);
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
