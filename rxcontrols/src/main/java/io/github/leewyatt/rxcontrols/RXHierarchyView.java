package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXHierarchyViewActionEvent;
import io.github.leewyatt.rxcontrols.internal.HierarchyViewAccess;
import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.internal.tree.TreeRows;
import io.github.leewyatt.rxcontrols.internal.tree.TreeSelectionModel;
import io.github.leewyatt.rxcontrols.skins.RXHierarchyViewSkin;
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
import javafx.css.PseudoClass;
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

/**
 * A hierarchy of {@link TreeItem}s drawn as cards that are connected by lines, such as an
 * organization chart. An existing tree of items is shown as it is:
 *
 * <pre>{@code
 * TreeItem<String> root = new TreeItem<>("Anna");
 * root.getChildren().add(new TreeItem<>("Ben"));
 * root.getChildren().add(new TreeItem<>("Clara"));
 * RXHierarchyView<String> view = new RXHierarchyView<>(root);
 * }</pre>
 *
 * <p>Each item is one card, an {@link RXHierarchyCell} from the
 * {@link #cellFactoryProperty() cellFactory}. A card is as large as its content asks for, and the
 * cards of one view can have different sizes. The built-in default card shows the text of the
 * {@link #converterProperty() converter} and the {@link TreeItem#graphicProperty() graphic} of the
 * item. A graphic is a node and can only be in one place, so two views cannot share items that
 * have one; create the icons in a cell factory then.
 *
 * <p>The hierarchy grows in one of four {@linkplain #directionProperty() directions}, which can
 * be changed at any time. The cards of one level line up, with the
 * {@link #levelAlignmentProperty() levelAlignment} at the edge that faces the root, in the middle or
 * at the opposite edge. Siblings stay in the order of {@link TreeItem#getChildren()}.
 *
 * <p>Everything is shown by default. Set {@link #collapsibleProperty() collapsible} to let the user
 * collapse branches; which of them are open is then kept by {@link TreeItem#expandedProperty()}.
 * As the items of JavaFX start out collapsed, so does the view:
 *
 * <pre>{@code
 * view.setCollapsible(true);
 * view.expandToLevel(2);
 * }</pre>
 *
 * <p>The view is as large as the hierarchy and does not scroll or zoom by itself. Put it into a
 * {@link javafx.scene.control.ScrollPane}, or into an {@link RXZoomPane} to pan and zoom it as
 * well:
 *
 * <pre>{@code
 * ScrollPane scrollPane = new ScrollPane(view);
 * scrollPane.setFitToWidth(true);
 * scrollPane.setFitToHeight(true);
 * scrollPane.setPannable(true);
 * view.scrollTo(view.getRoot(), RXScrollAlignment.CENTER);
 * }</pre>
 *
 * <p>In either of them a branch that is collapsed or expanded stays where it is on the screen, and
 * the card the user goes to with the keyboard is scrolled into view. A zoom pane that shows the
 * whole hierarchy fits it into view again instead. Dragging the mouse on the view moves a pannable
 * scroll pane and a zoom pane. Call {@code scrollTo} as above to start a large hierarchy at its
 * root instead of at its top left corner. A zoom pane starts with the whole hierarchy; also set its
 * {@link RXZoomPane#initialZoomProperty() initialZoom} to {@code 1} if that would be too small to read.
 *
 * <p>Selection is held by a {@link #selectionModelProperty() selectionModel}, for a single
 * item by default. A click selects a card; in multiple selection mode a click with {@code Shift} or
 * {@code Shortcut} adds or removes one. A click next to the cards clears the selection. When a
 * selected item is removed, its next sibling takes over, else the previous one, else the parent;
 * when it is hidden by a collapsed branch, that branch does.
 *
 * <p>The view is a single Tab stop. The arrow keys go to the parent, to a child or to the neighbor
 * on the same level, depending on where these are on the screen; the arrow that leads to the
 * children expands a collapsed branch first. {@code Home} goes to the first card and {@code End}
 * to the last one. With {@code Shift} the card is added to the selection, with {@code Shortcut}
 * only the cursor moves. {@code Space} toggles the selection of the card, {@code Shortcut+A}
 * selects every shown item, {@code Enter} activates the card, and {@code +}, {@code -} and
 * {@code *} expand it, collapse it, and expand it together with its siblings. There is no property
 * to switch the keyboard handling off; to disable a key, add a consuming filter for
 * {@link javafx.scene.input.KeyEvent#KEY_PRESSED}.
 *
 * <p>Every item has one parent, as {@link TreeItem} allows no more: a network, in which a card is
 * below several others, cannot be shown. The view is not virtualized either, every shown item has
 * a live card. It is meant for some hundred cards at a time; keep the branches of a larger
 * hierarchy collapsed.
 *
 * @param <T> the value type of the tree items
 */
@DefaultProperty("root")
public class RXHierarchyView<T> extends Control {

    private static final String DEFAULT_STYLE_CLASS = "rx-hierarchy-view";

    private static final PseudoClass TOP_TO_BOTTOM_PSEUDO_CLASS = PseudoClass.getPseudoClass("top-to-bottom");
    private static final PseudoClass BOTTOM_TO_TOP_PSEUDO_CLASS = PseudoClass.getPseudoClass("bottom-to-top");
    private static final PseudoClass LEFT_TO_RIGHT_PSEUDO_CLASS = PseudoClass.getPseudoClass("left-to-right");
    private static final PseudoClass RIGHT_TO_LEFT_PSEUDO_CLASS = PseudoClass.getPseudoClass("right-to-left");
    private static final PseudoClass COLLAPSIBLE_PSEUDO_CLASS = PseudoClass.getPseudoClass("collapsible");

    /**
     * Default direction the hierarchy grows in.
     */
    public static final Direction DEFAULT_DIRECTION = Direction.TOP_TO_BOTTOM;

    /**
     * Default place of the cards on their level.
     */
    public static final LevelAlignment DEFAULT_LEVEL_ALIGNMENT = LevelAlignment.ROOT_SIDE;

    private static final boolean DEFAULT_SHOW_ROOT = true;
    private static final double DEFAULT_SIBLING_GAP = 24.0;
    private static final double DEFAULT_BRANCH_GAP = 40.0;
    private static final double DEFAULT_LEVEL_GAP = 48.0;
    private static final double DEFAULT_CONNECTOR_RADIUS = 6.0;
    private static final boolean DEFAULT_COLLAPSIBLE = false;
    private static final boolean DEFAULT_ANIMATED = true;
    private static final Duration DEFAULT_ANIMATION_DURATION = Duration.millis(300.0);

    static {
        HierarchyViewAccess.install(new HierarchyViewAccess.Bridge() {
            @Override
            public <T> TreeRows<T> rows(RXHierarchyView<T> view) {
                return view.rows;
            }

            @Override
            public <T> void setFocusedItem(RXHierarchyView<T> view, TreeItem<T> item) {
                view.setFocusedItem(item);
            }

            @Override
            public <T> TreeItem<T> pendingScrollItemOf(RXHierarchyView<T> view) {
                return view.pendingScrollItem;
            }

            @Override
            public RXScrollAlignment pendingScrollAlignmentOf(RXHierarchyView<?> view) {
                return view.pendingScrollAlignment;
            }

            @Override
            public void clearPendingScroll(RXHierarchyView<?> view) {
                view.pendingScrollItem = null;
            }

            @Override
            public <T> void attach(RXHierarchyCell<T> cell, RXHierarchyView<T> view) {
                cell.attach(view);
            }

            @Override
            public void place(RXHierarchyCell<?> cell, int index, boolean branch, boolean expanded) {
                cell.place(index, branch, expanded);
            }

            @Override
            public <T> void show(RXHierarchyCell<T> cell, TreeItem<T> item) {
                cell.show(item);
            }
        });
    }

    private final TreeRows<T> rows = new TreeRows<>();

    // ==================== Nested Types ====================

    /**
     * The direction a hierarchy grows in, from the root to the leaves. These are directions on the
     * screen, also in a right-to-left orientation.
     */
    public enum Direction {

        /** The root is at the top. */
        TOP_TO_BOTTOM,

        /** The root is at the bottom. */
        BOTTOM_TO_TOP,

        /** The root is on the left. */
        LEFT_TO_RIGHT,

        /** The root is on the right. */
        RIGHT_TO_LEFT
    }

    /**
     * Where the cards lie on their level, which is as long as the longest card on it. The sides are
     * seen from the level, so they turn with the {@link Direction}.
     */
    public enum LevelAlignment {

        /**
         * At the edge that faces the root. In a hierarchy that grows from top to bottom, the top
         * edges of the cards line up.
         */
        ROOT_SIDE,

        /** In the middle of the level. */
        CENTER,

        /**
         * At the edge that faces the leaves. In a hierarchy that grows from top to bottom, the
         * bottom edges of the cards line up.
         */
        LEAF_SIDE
    }

    // ==================== Constructors ====================

    /**
     * Creates an empty hierarchy view.
     */
    public RXHierarchyView() {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        setAccessibleRole(AccessibleRole.TREE_VIEW);
        // The control is a single Tab stop; cells are not focus-traversable.
        setFocusTraversable(true);
        rows.setAllOpen(!DEFAULT_COLLAPSIBLE);
        updateDirectionPseudoClasses();
    }

    /**
     * Creates a hierarchy view that shows a tree.
     *
     * @param root the root of the tree; may be {@code null}
     */
    public RXHierarchyView(TreeItem<T> root) {
        this();
        setRoot(root);
    }

    /** {@inheritDoc} */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXHierarchyViewSkin<>(this);
    }

    /** {@inheritDoc} */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }

    /**
     * Reports the number of cards and whether several of them can be selected to assistive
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
     * Whether the root has a card. Without one, its children are the first level: several
     * hierarchies next to each other, which no line connects. The default is {@code true}.
     *
     * <p>The children of a hidden root are shown whether it is expanded or not. While branches are
     * {@linkplain #collapsibleProperty() collapsible}, hiding the root or setting another one also
     * expands it, unless its {@code expanded} is bound. Making them collapsible later does not.
     *
     * @return the show-root property
     */
    public final BooleanProperty showRootProperty() {
        return showRoot;
    }

    /**
     * Returns whether the root has a card.
     *
     * @return {@code true} if the root is shown
     */
    public final boolean isShowRoot() {
        return showRoot.get();
    }

    /**
     * Sets whether the root has a card.
     *
     * @param value {@code true} to show the root
     */
    public final void setShowRoot(boolean value) {
        showRoot.set(value);
    }

    // ==================== Cell Factory ====================

    private final ObjectProperty<Callback<RXHierarchyView<T>, RXHierarchyCell<T>>> cellFactory =
            new SimpleObjectProperty<>(this, "cellFactory");

    /**
     * Factory that creates the cards rendering the items. When {@code null}, the view uses
     * cards that show the text of the {@link #converterProperty() converter} and the graphic
     * of the {@link TreeItem}.
     *
     * @return the cell-factory property
     */
    public final ObjectProperty<Callback<RXHierarchyView<T>, RXHierarchyCell<T>>> cellFactoryProperty() {
        return cellFactory;
    }

    /**
     * Returns the cell factory.
     *
     * @return the cell factory, or {@code null} for the default
     */
    public final Callback<RXHierarchyView<T>, RXHierarchyCell<T>> getCellFactory() {
        return cellFactory.get();
    }

    /**
     * Sets the cell factory.
     *
     * @param value the cell factory, or {@code null} for the default
     */
    public final void setCellFactory(Callback<RXHierarchyView<T>, RXHierarchyCell<T>> value) {
        cellFactory.set(value);
    }

    // ==================== Converter ====================

    private final ObjectProperty<StringConverter<T>> converter = new SimpleObjectProperty<>(this, "converter");

    /**
     * Converter supplying the text of the built-in default card. When {@code null}, the text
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

    // ==================== Direction ====================

    private final ObjectProperty<Direction> direction = new StyleableObjectProperty<>(DEFAULT_DIRECTION) {
        @Override
        protected void invalidated() {
            updateDirectionPseudoClasses();
        }

        @Override
        public CssMetaData<RXHierarchyView<?>, Direction> getCssMetaData() {
            return StyleableProperties.DIRECTION;
        }

        @Override
        public Object getBean() {
            return RXHierarchyView.this;
        }

        @Override
        public String getName() {
            return "direction";
        }
    };

    /**
     * The direction the hierarchy grows in, from the root to the leaves. The view is
     * {@code :top-to-bottom}, {@code :bottom-to-top}, {@code :left-to-right} or
     * {@code :right-to-left} for it. {@code null} is treated as {@link #DEFAULT_DIRECTION}.
     * Styleable via {@code -rx-direction}.
     *
     * <p>The direction is the one on the screen and does not change in a right-to-left
     * orientation. Siblings next to each other do run from right to left there.
     *
     * @return the direction property
     */
    public final ObjectProperty<Direction> directionProperty() {
        return direction;
    }

    /**
     * Returns the direction the hierarchy grows in.
     *
     * @return the direction, or {@code null} for the default
     */
    public final Direction getDirection() {
        return direction.get();
    }

    /**
     * Sets the direction the hierarchy grows in.
     *
     * @param value the direction, or {@code null} for the default
     */
    public final void setDirection(Direction value) {
        direction.set(value);
    }

    private void updateDirectionPseudoClasses() {
        Direction current = getDirection() == null ? DEFAULT_DIRECTION : getDirection();
        pseudoClassStateChanged(TOP_TO_BOTTOM_PSEUDO_CLASS, current == Direction.TOP_TO_BOTTOM);
        pseudoClassStateChanged(BOTTOM_TO_TOP_PSEUDO_CLASS, current == Direction.BOTTOM_TO_TOP);
        pseudoClassStateChanged(LEFT_TO_RIGHT_PSEUDO_CLASS, current == Direction.LEFT_TO_RIGHT);
        pseudoClassStateChanged(RIGHT_TO_LEFT_PSEUDO_CLASS, current == Direction.RIGHT_TO_LEFT);
    }

    // ==================== Sibling Gap ====================

    private final DoubleProperty siblingGap = new StyleableDoubleProperty(DEFAULT_SIBLING_GAP) {
        @Override
        public CssMetaData<RXHierarchyView<?>, Number> getCssMetaData() {
            return StyleableProperties.SIBLING_GAP;
        }

        @Override
        public Object getBean() {
            return RXHierarchyView.this;
        }

        @Override
        public String getName() {
            return "siblingGap";
        }
    };

    /**
     * The smallest distance between two neighbors on the same level that have the same parent. They
     * are further apart if what is below them needs more room. The initial value is {@code 24}. A
     * negative or non-finite value is treated as {@code 0}. Styleable via {@code -rx-sibling-gap}.
     *
     * @return the sibling-gap property
     */
    public final DoubleProperty siblingGapProperty() {
        return siblingGap;
    }

    /**
     * Returns the gap between siblings.
     *
     * @return the gap between siblings
     */
    public final double getSiblingGap() {
        return siblingGap.get();
    }

    /**
     * Sets the gap between siblings.
     *
     * @param value the gap between siblings
     */
    public final void setSiblingGap(double value) {
        siblingGap.set(value);
    }

    // ==================== Branch Gap ====================

    private final DoubleProperty branchGap = new StyleableDoubleProperty(DEFAULT_BRANCH_GAP) {
        @Override
        public CssMetaData<RXHierarchyView<?>, Number> getCssMetaData() {
            return StyleableProperties.BRANCH_GAP;
        }

        @Override
        public Object getBean() {
            return RXHierarchyView.this;
        }

        @Override
        public String getName() {
            return "branchGap";
        }
    };

    /**
     * The smallest distance between two neighbors on the same level that have different parents.
     * Larger than the {@link #siblingGapProperty() siblingGap}, it shows which cards belong
     * together. The initial value is {@code 40}. A negative or non-finite value is treated as
     * {@code 0}. Styleable via {@code -rx-branch-gap}.
     *
     * @return the branch-gap property
     */
    public final DoubleProperty branchGapProperty() {
        return branchGap;
    }

    /**
     * Returns the gap between branches.
     *
     * @return the gap between branches
     */
    public final double getBranchGap() {
        return branchGap.get();
    }

    /**
     * Sets the gap between branches.
     *
     * @param value the gap between branches
     */
    public final void setBranchGap(double value) {
        branchGap.set(value);
    }

    // ==================== Level Gap ====================

    private final DoubleProperty levelGap = new StyleableDoubleProperty(DEFAULT_LEVEL_GAP) {
        @Override
        public CssMetaData<RXHierarchyView<?>, Number> getCssMetaData() {
            return StyleableProperties.LEVEL_GAP;
        }

        @Override
        public Object getBean() {
            return RXHierarchyView.this;
        }

        @Override
        public String getName() {
            return "levelGap";
        }
    };

    /**
     * The distance between two levels, from the longest card of one to the cards of the next. The
     * connecting lines run through it. The initial value is {@code 48}. A negative or non-finite
     * value is treated as {@code 0}. Styleable via {@code -rx-level-gap}.
     *
     * @return the level-gap property
     */
    public final DoubleProperty levelGapProperty() {
        return levelGap;
    }

    /**
     * Returns the gap between levels.
     *
     * @return the gap between levels
     */
    public final double getLevelGap() {
        return levelGap.get();
    }

    /**
     * Sets the gap between levels.
     *
     * @param value the gap between levels
     */
    public final void setLevelGap(double value) {
        levelGap.set(value);
    }

    // ==================== Level Alignment ====================

    private final ObjectProperty<LevelAlignment> levelAlignment =
            new StyleableObjectProperty<>(DEFAULT_LEVEL_ALIGNMENT) {
                @Override
                public CssMetaData<RXHierarchyView<?>, LevelAlignment> getCssMetaData() {
                    return StyleableProperties.LEVEL_ALIGNMENT;
                }

                @Override
                public Object getBean() {
                    return RXHierarchyView.this;
                }

                @Override
                public String getName() {
                    return "levelAlignment";
                }
            };

    /**
     * Where the cards lie on their level if they differ in height, or in width if the hierarchy
     * grows to a side. {@code null} is treated as {@link #DEFAULT_LEVEL_ALIGNMENT}. Styleable via
     * {@code -rx-level-alignment}.
     *
     * @return the level-alignment property
     */
    public final ObjectProperty<LevelAlignment> levelAlignmentProperty() {
        return levelAlignment;
    }

    /**
     * Returns where the cards lie on their level.
     *
     * @return the alignment, or {@code null} for the default
     */
    public final LevelAlignment getLevelAlignment() {
        return levelAlignment.get();
    }

    /**
     * Sets where the cards lie on their level.
     *
     * @param value the alignment, or {@code null} for the default
     */
    public final void setLevelAlignment(LevelAlignment value) {
        levelAlignment.set(value);
    }

    // ==================== Connector Radius ====================

    private final DoubleProperty connectorRadius = new StyleableDoubleProperty(DEFAULT_CONNECTOR_RADIUS) {
        @Override
        public CssMetaData<RXHierarchyView<?>, Number> getCssMetaData() {
            return StyleableProperties.CONNECTOR_RADIUS;
        }

        @Override
        public Object getBean() {
            return RXHierarchyView.this;
        }

        @Override
        public String getName() {
            return "connectorRadius";
        }
    };

    /**
     * The radius of the two outer corners where the line of a parent turns to its first and last
     * child. It is smaller where there is less room. The initial value is {@code 6}. A negative or
     * non-finite value is treated as {@code 0}, a sharp corner. Styleable via
     * {@code -rx-connector-radius}. The color, the width and the dashes of the lines are those of
     * {@code .connector}, a {@link javafx.scene.shape.Path}.
     *
     * @return the connector-radius property
     */
    public final DoubleProperty connectorRadiusProperty() {
        return connectorRadius;
    }

    /**
     * Returns the corner radius of the connecting lines.
     *
     * @return the corner radius of the connecting lines
     */
    public final double getConnectorRadius() {
        return connectorRadius.get();
    }

    /**
     * Sets the corner radius of the connecting lines.
     *
     * @param value the corner radius of the connecting lines
     */
    public final void setConnectorRadius(double value) {
        connectorRadius.set(value);
    }

    // ==================== Collapsible ====================

    private final BooleanProperty collapsible = new SimpleBooleanProperty(this, "collapsible", DEFAULT_COLLAPSIBLE) {
        @Override
        protected void invalidated() {
            pseudoClassStateChanged(COLLAPSIBLE_PSEUDO_CLASS, get());
            rows.setAllOpen(!get());
        }
    };

    /**
     * Whether branches can be collapsed. If so, a card with children has a button that collapses
     * and expands it, and only the children of {@linkplain TreeItem#expandedProperty() expanded}
     * items are shown. If not, every item is shown whether it is expanded or not. The default is
     * {@code false}.
     *
     * @return the collapsible property
     */
    public final BooleanProperty collapsibleProperty() {
        return collapsible;
    }

    /**
     * Returns whether branches can be collapsed.
     *
     * @return {@code true} if branches can be collapsed
     */
    public final boolean isCollapsible() {
        return collapsible.get();
    }

    /**
     * Sets whether branches can be collapsed.
     *
     * @param value {@code true} to let branches be collapsed
     */
    public final void setCollapsible(boolean value) {
        collapsible.set(value);
    }

    /**
     * Expands every item that has children. The hierarchy changes in one step. In a tree that
     * creates children when they are asked for, this creates all of them.
     */
    public final void expandAll() {
        expandToLevel(Integer.MAX_VALUE);
    }

    /**
     * Collapses every shown item, so that only the root is left, or the first level if the root is
     * not {@linkplain #showRootProperty() shown}. What is inside a branch that is collapsed already
     * stays as it is.
     */
    public final void collapseAll() {
        expandToLevel(0);
    }

    /**
     * Expands the items above a level and collapses the others. What is inside a branch that is
     * collapsed already, and stays so, is not changed. The hierarchy changes in one step. This sets
     * {@link TreeItem#expandedProperty()} and can only be seen while the view is
     * {@link #collapsibleProperty() collapsible}.
     *
     * @param level the deepest level to show. The root is on level {@code 0} whether or not it is
     *              {@linkplain #showRootProperty() shown}, its children are on level {@code 1}
     */
    public final void expandToLevel(int level) {
        rows.openToLevel(level);
    }

    // ==================== Selection Model ====================

    private final ObjectProperty<MultipleSelectionModel<TreeItem<T>>> selectionModel =
            new SimpleObjectProperty<>(this, "selectionModel", new TreeSelectionModel<>(rows));

    /**
     * The selection model. The default one is in single selection mode and keeps track of the
     * selected items themselves, so a change of the hierarchy only changes their indices. An index
     * counts the shown items depth first, the same as {@link RXHierarchyCell#getIndex()}.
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
     * The item holding the keyboard cursor, that is the card the arrow keys start from and
     * {@code Enter} activates, or {@code null} when there is none. It follows the keyboard, the
     * pointer and a selection made from code.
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

    // ==================== Animated ====================

    private final BooleanProperty animated = new StyleableBooleanProperty(DEFAULT_ANIMATED) {
        @Override
        public CssMetaData<RXHierarchyView<?>, Boolean> getCssMetaData() {
            return StyleableProperties.ANIMATED;
        }

        @Override
        public Object getBean() {
            return RXHierarchyView.this;
        }

        @Override
        public String getName() {
            return "animated";
        }
    };

    /**
     * Whether the cards move to their new places when a branch is expanded or collapsed, when items
     * are added, removed or reordered, and when the {@link #directionProperty() direction} or the
     * {@link #levelAlignmentProperty() levelAlignment} changes. Cards that come and go fade in and
     * out. When off, all of this is immediate; a change during an animation ends it. The initial
     * value is {@code true}. Styleable via {@code -fx-animated}.
     *
     * @return the animated property
     */
    public final BooleanProperty animatedProperty() {
        return animated;
    }

    /**
     * Returns whether changes are animated.
     *
     * @return {@code true} if changes are animated
     */
    public final boolean isAnimated() {
        return animated.get();
    }

    /**
     * Sets whether changes are animated.
     *
     * @param value {@code true} to animate changes
     */
    public final void setAnimated(boolean value) {
        animated.set(value);
    }

    // ==================== Animation Duration ====================

    private final ObjectProperty<Duration> animationDuration =
            new StyleableObjectProperty<>(DEFAULT_ANIMATION_DURATION) {
                @Override
                public CssMetaData<RXHierarchyView<?>, Duration> getCssMetaData() {
                    return StyleableProperties.ANIMATION_DURATION;
                }

                @Override
                public Object getBean() {
                    return RXHierarchyView.this;
                }

                @Override
                public String getName() {
                    return "animationDuration";
                }
            };

    /**
     * How long the cards take to move to their new places. A {@code null}, indefinite or
     * non-positive value makes changes immediate. The initial value is 300 ms. Styleable via
     * {@code -rx-animation-duration}.
     *
     * @return the animation-duration property
     */
    public final ObjectProperty<Duration> animationDurationProperty() {
        return animationDuration;
    }

    /**
     * Returns the animation duration.
     *
     * @return the animation duration, or {@code null}
     */
    public final Duration getAnimationDuration() {
        return animationDuration.get();
    }

    /**
     * Sets the animation duration.
     *
     * @param value the animation duration, or {@code null} for no animation
     */
    public final void setAnimationDuration(Duration value) {
        animationDuration.set(value);
    }

    // ==================== Placeholder ====================

    private final ObjectProperty<Node> placeholder = new SimpleObjectProperty<>(this, "placeholder");

    /**
     * Node shown when there is no card. {@code null} shows nothing.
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

    private ObjectProperty<EventHandler<RXHierarchyViewActionEvent<T>>> onAction;

    /**
     * Handler invoked when a card is activated — by pressing {@code Enter} on the focused card
     * or double-clicking it.
     *
     * @return the on-action property
     */
    public final ObjectProperty<EventHandler<RXHierarchyViewActionEvent<T>>> onActionProperty() {
        if (onAction == null) {
            onAction = new ObjectPropertyBase<>() {
                @Override
                protected void invalidated() {
                    setEventHandler(RXHierarchyViewActionEvent.actionType(), get());
                }

                @Override
                public Object getBean() {
                    return RXHierarchyView.this;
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
    public final EventHandler<RXHierarchyViewActionEvent<T>> getOnAction() {
        return onAction == null ? null : onAction.get();
    }

    /**
     * Sets the activation handler.
     *
     * @param value the activation handler, or {@code null} for none
     */
    public final void setOnAction(EventHandler<RXHierarchyViewActionEvent<T>> value) {
        onActionProperty().set(value);
    }

    // ==================== Refresh ====================

    /**
     * Shows the value of every item again. Another value or graphic of a {@link TreeItem} is shown
     * by itself; call this after something inside of the values has changed.
     */
    public final void refresh() {
        rows.refresh();
    }

    // ==================== Scrolling ====================

    // The item the next layout pass scrolls to.
    private TreeItem<T> pendingScrollItem;
    private RXScrollAlignment pendingScrollAlignment = RXScrollAlignment.NEAREST;

    /**
     * Returns whether an item has a card, that is whether it is in the tree and no collapsed
     * ancestor hides it. The card may be scrolled out of view.
     *
     * @param item the item, or {@code null}
     * @return {@code true} if the item has a card
     */
    public final boolean isItemVisible(TreeItem<T> item) {
        return rows.rowOf(item) != null;
    }

    /**
     * Scrolls the minimum distance that makes the card of an item visible
     * ({@link RXScrollAlignment#NEAREST}); see {@link #scrollTo(TreeItem, RXScrollAlignment)}.
     *
     * @param item the item
     */
    public final void scrollTo(TreeItem<T> item) {
        scrollTo(item, RXScrollAlignment.NEAREST);
    }

    /**
     * Expands the collapsed ancestors of an item and brings its card into view on the next layout
     * pass. As the view does not scroll by itself, this moves the
     * {@link javafx.scene.control.ScrollPane} or {@link RXZoomPane} closest around it. Without one
     * the ancestors are expanded and nothing else happens. An item that is not in the tree is
     * ignored.
     *
     * @param item      the item
     * @param alignment where the card should land, in both dimensions; {@code null} is treated as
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

        private static final CssMetaData<RXHierarchyView<?>, Direction> DIRECTION =
                new CssMetaData<>("-rx-direction", new EnumConverter<>(Direction.class), DEFAULT_DIRECTION) {
                    @Override
                    public boolean isSettable(RXHierarchyView<?> node) {
                        return !node.direction.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Direction> getStyleableProperty(RXHierarchyView<?> node) {
                        return (StyleableProperty<Direction>) node.directionProperty();
                    }
                };

        private static final CssMetaData<RXHierarchyView<?>, Number> SIBLING_GAP =
                new CssMetaData<>("-rx-sibling-gap", SizeConverter.getInstance(), DEFAULT_SIBLING_GAP) {
                    @Override
                    public boolean isSettable(RXHierarchyView<?> node) {
                        return !node.siblingGap.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXHierarchyView<?> node) {
                        return (StyleableProperty<Number>) node.siblingGapProperty();
                    }
                };

        private static final CssMetaData<RXHierarchyView<?>, Number> BRANCH_GAP =
                new CssMetaData<>("-rx-branch-gap", SizeConverter.getInstance(), DEFAULT_BRANCH_GAP) {
                    @Override
                    public boolean isSettable(RXHierarchyView<?> node) {
                        return !node.branchGap.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXHierarchyView<?> node) {
                        return (StyleableProperty<Number>) node.branchGapProperty();
                    }
                };

        private static final CssMetaData<RXHierarchyView<?>, Number> LEVEL_GAP =
                new CssMetaData<>("-rx-level-gap", SizeConverter.getInstance(), DEFAULT_LEVEL_GAP) {
                    @Override
                    public boolean isSettable(RXHierarchyView<?> node) {
                        return !node.levelGap.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXHierarchyView<?> node) {
                        return (StyleableProperty<Number>) node.levelGapProperty();
                    }
                };

        private static final CssMetaData<RXHierarchyView<?>, LevelAlignment> LEVEL_ALIGNMENT =
                new CssMetaData<>("-rx-level-alignment", new EnumConverter<>(LevelAlignment.class),
                        DEFAULT_LEVEL_ALIGNMENT) {
                    @Override
                    public boolean isSettable(RXHierarchyView<?> node) {
                        return !node.levelAlignment.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<LevelAlignment> getStyleableProperty(RXHierarchyView<?> node) {
                        return (StyleableProperty<LevelAlignment>) node.levelAlignmentProperty();
                    }
                };

        private static final CssMetaData<RXHierarchyView<?>, Number> CONNECTOR_RADIUS =
                new CssMetaData<>("-rx-connector-radius", SizeConverter.getInstance(), DEFAULT_CONNECTOR_RADIUS) {
                    @Override
                    public boolean isSettable(RXHierarchyView<?> node) {
                        return !node.connectorRadius.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXHierarchyView<?> node) {
                        return (StyleableProperty<Number>) node.connectorRadiusProperty();
                    }
                };

        private static final CssMetaData<RXHierarchyView<?>, Boolean> ANIMATED =
                new CssMetaData<>("-fx-animated", BooleanConverter.getInstance(), DEFAULT_ANIMATED) {
                    @Override
                    public boolean isSettable(RXHierarchyView<?> node) {
                        return !node.animated.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXHierarchyView<?> node) {
                        return (StyleableProperty<Boolean>) node.animatedProperty();
                    }
                };

        private static final CssMetaData<RXHierarchyView<?>, Duration> ANIMATION_DURATION =
                new CssMetaData<>("-rx-animation-duration", DurationConverter.getInstance(),
                        DEFAULT_ANIMATION_DURATION) {
                    @Override
                    public boolean isSettable(RXHierarchyView<?> node) {
                        return !node.animationDuration.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Duration> getStyleableProperty(RXHierarchyView<?> node) {
                        return (StyleableProperty<Duration>) node.animationDurationProperty();
                    }
                };

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static {
            List<CssMetaData<? extends Styleable, ?>> styleables =
                    new ArrayList<>(Control.getClassCssMetaData());
            Collections.addAll(styleables, DIRECTION, SIBLING_GAP, BRANCH_GAP, LEVEL_GAP, LEVEL_ALIGNMENT,
                    CONNECTOR_RADIUS, ANIMATED, ANIMATION_DURATION);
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
