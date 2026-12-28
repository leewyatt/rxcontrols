package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXMasonryViewActionEvent;
import io.github.leewyatt.rxcontrols.internal.MasonryViewAccess;
import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.layout.RXBreakpoint;
import io.github.leewyatt.rxcontrols.layout.RXBreakpointProfile;
import io.github.leewyatt.rxcontrols.skins.RXMasonryViewSkin;
import javafx.animation.Interpolator;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ObjectPropertyBase;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.ObservableMap;
import javafx.css.CssMetaData;
import javafx.css.PseudoClass;
import javafx.css.Styleable;
import javafx.css.StyleableBooleanProperty;
import javafx.css.StyleableDoubleProperty;
import javafx.css.StyleableIntegerProperty;
import javafx.css.StyleableObjectProperty;
import javafx.css.StyleableProperty;
import javafx.css.converter.BooleanConverter;
import javafx.css.converter.DurationConverter;
import javafx.css.converter.EnumConverter;
import javafx.css.converter.SizeConverter;
import javafx.event.EventHandler;
import javafx.geometry.Pos;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.control.Control;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.Skin;
import javafx.util.Callback;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A virtualized, responsive masonry (waterfall) grid of items: items flow into
 * equal-width columns, each placed in the currently shortest column, so cells of
 * different heights tile without row alignment. Built on a self-contained viewport
 * (not {@code VirtualFlow}), it virtualizes by vertical range so only the cells
 * intersecting the viewport hold live cells. It is to a waterfall layout what
 * {@link RXTileView} is to a uniform grid.
 *
 * <p>Cell height is the design's primary contract. Set a
 * {@link #cellHeightProviderProperty() cellHeightProvider} to give each item's exact
 * height from its data (an image gallery returns {@code cellWidth / aspectRatio});
 * the layout is then exact and never jumps. With no provider the view seeds each item
 * at the {@link #estimatedCellHeightProperty() estimatedCellHeight}, then measures each
 * cell as it is realized and re-packs to converge on the real heights. A cell whose
 * content grows after it is shown (an image that finishes loading) is measured again
 * only when the view next fills that area, for example after a scroll; until then it
 * keeps the height it was measured at. For such content, give the heights with a
 * {@code cellHeightProvider}, or show a placeholder of the final height while it loads.
 *
 * <p>The column count is derived from {@link #columnWidthProperty() columnWidth} and
 * the available width, or forced by {@link #columnCountProperty() columnCount} or by
 * mobile-first {@link #setBreakpointColumns(RXBreakpoint, Integer) breakpoint overrides};
 * {@link #fillWidthProperty() fillWidth} stretches columns to fill the width. An item
 * may span several columns via a {@link #columnSpanFactoryProperty() columnSpanFactory}.
 * The view publishes read-only metrics after each layout —
 * {@link #actualColumnCountProperty() actualColumnCount},
 * {@link #activeBreakpointProperty() activeBreakpoint},
 * {@link #visibleBoundsProperty() visibleBounds} (with the individual
 * {@link #firstVisibleIndexProperty() firstVisibleIndex} and
 * {@link #lastVisibleIndexProperty() lastVisibleIndex}) — and can scroll to an item via
 * the {@code scrollTo} methods.
 *
 * <p>Selection is held by a {@link #selectionModelProperty() selectionModel}
 * (single by default). The view is a single Tab stop; once focused it navigates with
 * the arrow keys, {@code Home}/{@code End} and {@code Page Up}/{@code Down}, extends a
 * range with {@code Shift}, moves focus without selecting with {@code Shortcut},
 * toggles with {@code Space} (in multiple-selection mode; in single selection
 * {@code Space} re-selects and never empties), selects all with {@code Shortcut+A}
 * (in multiple-selection mode), and activates the focused item — firing
 * {@link #onActionProperty() onAction} — with {@code Enter} or a double-click.
 * In multiple-selection mode, dragging from blank space draws a marquee that selects
 * the intersected cells; {@code Escape} ends it, and the cells it already selected
 * stay selected. There is no property to switch
 * the keyboard handling off; to disable a key (or all of them), add a consuming
 * filter, e.g. {@code masonryView.addEventFilter(KeyEvent.KEY_PRESSED, KeyEvent::consume)}.
 *
 * @param <T> the item type
 */
public class RXMasonryView<T> extends Control {

    // ==================== Constants ====================

    /**
     * Breakpoint override sentinel: setting a breakpoint's column count to this value
     * breaks the mobile-first cascade and restores {@link #columnWidthProperty()
     * columnWidth} auto-calculation from that breakpoint up.
     */
    public static final int AUTO_COLUMNS = 0;

    /**
     * Default column width, in pixels.
     */
    public static final double DEFAULT_COLUMN_WIDTH = 260.0;

    /**
     * Default horizontal gap between columns, in pixels.
     */
    public static final double DEFAULT_HGAP = 8.0;

    /**
     * Default vertical gap between cells in a column, in pixels.
     */
    public static final double DEFAULT_VGAP = 8.0;

    /**
     * Default alignment of the columns, {@code TOP_LEFT}.
     */
    public static final Pos DEFAULT_ALIGNMENT = Pos.TOP_LEFT;

    /**
     * Default breakpoint profile, {@link RXBreakpointProfile#GRID_24_XXXL}.
     */
    public static final RXBreakpointProfile DEFAULT_BREAKPOINT_PROFILE = RXBreakpointProfile.GRID_24_XXXL;

    /**
     * Default height estimate for an unmeasured cell, in pixels.
     */
    public static final double DEFAULT_ESTIMATED_CELL_HEIGHT = 200.0;

    /**
     * Default interpolator of the layout animation, {@code EASE_BOTH}.
     */
    public static final Interpolator DEFAULT_ANIMATION_INTERPOLATOR = Interpolator.EASE_BOTH;

    private static final int DEFAULT_COLUMN_COUNT = 0;
    private static final int DEFAULT_PREF_COLUMNS = 3;
    private static final int DEFAULT_MAX_COLUMNS = 0;
    private static final boolean DEFAULT_FILL_WIDTH = true;
    private static final boolean DEFAULT_SMOOTH_SCROLLING = true;
    private static final RXSmoothScrollMode DEFAULT_SMOOTH_SCROLL_MODE = RXSmoothScrollOptions.DEFAULT_MODE;
    private static final boolean DEFAULT_ANIMATED = true;
    private static final Duration DEFAULT_ANIMATION_DURATION = Duration.millis(200.0);

    private static final String DEFAULT_STYLE_CLASS = "rx-masonry-view";

    static {
        MasonryViewAccess.install(new MasonryViewAccess.Bridge() {
            @Override
            public void setActiveBreakpoint(RXMasonryView<?> view, RXBreakpoint breakpoint) {
                view.setActiveBreakpoint(breakpoint);
            }

            @Override
            public void setActualColumnCount(RXMasonryView<?> view, int count) {
                view.setActualColumnCount(count);
            }

            @Override
            public void setFocusedIndex(RXMasonryView<?> view, int index) {
                view.setFocusedIndex(index);
            }

            @Override
            public void setVisibleBounds(RXMasonryView<?> view, VisibleBounds bounds) {
                view.setVisibleBounds(bounds);
            }

            @Override
            public void setFirstVisibleIndex(RXMasonryView<?> view, int index) {
                view.setFirstVisibleIndex(index);
            }

            @Override
            public void setLastVisibleIndex(RXMasonryView<?> view, int index) {
                view.setLastVisibleIndex(index);
            }

            @Override
            public boolean hasPendingScroll(RXMasonryView<?> view) {
                return view.pendingScroll;
            }

            @Override
            public int pendingScrollIndexOf(RXMasonryView<?> view) {
                return view.pendingScrollIndex;
            }

            @Override
            public double pendingScrollDeltaOf(RXMasonryView<?> view) {
                return view.pendingScrollDelta;
            }

            @Override
            public RXScrollAlignment pendingScrollAlignmentOf(RXMasonryView<?> view) {
                return view.pendingScrollAlignment;
            }

            @Override
            public void clearPendingScroll(RXMasonryView<?> view) {
                view.clearPendingScroll();
            }
        });
    }

    // ==================== Constructors ====================

    /**
     * Creates an empty masonry view.
     */
    public RXMasonryView() {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        setAccessibleRole(AccessibleRole.LIST_VIEW);
        setAccessibleRoleDescription(Translations.text("RXMasonryView.roleDescription"));
        // The control is a single Tab stop; cells are not focus-traversable.
        setFocusTraversable(true);
    }

    /**
     * Creates a masonry view backed by the given items.
     *
     * @param items the items to display; may be {@code null}
     */
    public RXMasonryView(ObservableList<T> items) {
        this();
        setItems(items);
    }

    /** {@inheritDoc} */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXMasonryViewSkin<>(this);
    }

    /**
     * Reports whether this view allows multiple selection to assistive technologies
     * (mirroring {@code ListView}); other attributes defer to the superclass. The
     * per-item index and selected state are reported by {@link RXMasonryCell}.
     *
     * @param attribute  the requested accessible attribute
     * @param parameters optional attribute parameters
     * @return the attribute value
     */
    @Override
    public Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
        return switch (attribute) {
            case MULTIPLE_SELECTION -> getSelectionMode() == SelectionMode.MULTIPLE;
            default -> super.queryAccessibleAttribute(attribute, parameters);
        };
    }

    /** {@inheritDoc} */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }

    // ==================== Nested Types ====================

    /**
     * Supplies the exact pixel height of each masonry cell, given its item and the
     * effective width of its slot. This is the primary, precise height contract of
     * {@link RXMasonryView}: when set, the view places every item without ever
     * measuring a live cell, so scrolling, the scroll bar and hit-testing are exact and
     * the layout never jumps. When {@code null}, the view seeds each item at the
     * {@link RXMasonryView#estimatedCellHeightProperty() estimatedCellHeight} and then
     * measures each realized cell, re-packing to converge on the real heights.
     *
     * @param <T> the item type
     */
    @FunctionalInterface
    public interface CellHeightProvider<T> {

        /**
         * Returns the pixel height the cell for the given context should occupy.
         *
         * @param context the item, its index and its resolved slot width
         * @return the cell height in pixels; non-finite or negative values are resolved
         *         to the estimated cell height at layout time
         */
        double computeHeight(CellHeightContext<T> context);
    }

    /**
     * Context handed to a {@link CellHeightProvider} so it can return the pixel height a
     * masonry cell needs for its slot.
     *
     * <p>{@link #cellWidth()} is the width the item is laid out at, span-aware: it runs
     * from the left edge of the item's first column to the right edge of its last, gaps
     * included. The height is asked after the item's columns are chosen, so this width is
     * exact. An image gallery typically returns {@code cellWidth() / aspectRatio}.</p>
     *
     * @param <T>         the item type
     * @param item        the item whose height is requested, possibly {@code null}
     * @param index       the item's index in the items list
     * @param cellWidth   the width the item is laid out at, spanning its columns
     * @param columnSpan  the number of columns the item spans, at least one
     * @param trackWidth  the width of a single column track
     * @param columnCount the resolved number of columns this layout pass
     */
    public record CellHeightContext<T>(T item, int index, double cellWidth, int columnSpan,
                                       double trackWidth, int columnCount) {
    }

    /**
     * Immutable snapshot of the visible index bounds of a {@link RXMasonryView}
     * viewport, published through {@link RXMasonryView#visibleBoundsProperty()}
     * when the realized bounds change.
     *
     * <p>Indices are inclusive positions in {@link RXMasonryView#getItems()}. The
     * pair is a <em>bound</em>, not a contiguous range: because tall items in one
     * column can span the viewport while shorter columns advance further, indices
     * between {@link #firstIndex()} and {@link #lastIndex()} are not necessarily
     * visible. {@link #EMPTY} represents "nothing visible" (no items, or not yet
     * laid out).
     *
     * <p>This object is immutable and replaced when the bounds change, so a
     * listener always sees a consistent pair and never a torn read.
     *
     * @param firstIndex index of the first visible item, or {@code -1} when empty
     * @param lastIndex  index of the last visible item, or {@code -1} when empty
     */
    public record VisibleBounds(int firstIndex, int lastIndex) {

        /** The empty bounds: nothing visible. */
        public static final VisibleBounds EMPTY = new VisibleBounds(-1, -1);

        /**
         * Whether the bounds contain no items.
         *
         * @return {@code true} if nothing is visible
         */
        public boolean isEmpty() {
            return firstIndex < 0;
        }
    }

    // ==================== Items ====================

    private final ObjectProperty<ObservableList<T>> items =
            new SimpleObjectProperty<>(this, "items", FXCollections.observableArrayList());

    /**
     * The items shown by the view. A {@code null} list is treated as empty.
     *
     * @return the items property
     */
    public final ObjectProperty<ObservableList<T>> itemsProperty() {
        return items;
    }

    /**
     * Returns the items shown by the view.
     *
     * @return the items list, or {@code null}
     */
    public final ObservableList<T> getItems() {
        return items.get();
    }

    /**
     * Sets the items shown by the view.
     *
     * @param value the items list, or {@code null} for an empty view
     */
    public final void setItems(ObservableList<T> value) {
        items.set(value);
    }

    // ==================== Cell Factory ====================

    private final ObjectProperty<Callback<RXMasonryView<T>, RXMasonryCell<T>>> cellFactory =
            new SimpleObjectProperty<>(this, "cellFactory");

    /**
     * Factory that creates the cells rendering each item. When {@code null}, the view
     * uses a default factory that shows {@code item.toString()}.
     *
     * @return the cell-factory property
     */
    public final ObjectProperty<Callback<RXMasonryView<T>, RXMasonryCell<T>>> cellFactoryProperty() {
        return cellFactory;
    }

    /**
     * Returns the cell factory.
     *
     * @return the cell factory, or {@code null} for the default
     */
    public final Callback<RXMasonryView<T>, RXMasonryCell<T>> getCellFactory() {
        return cellFactory.get();
    }

    /**
     * Sets the cell factory.
     *
     * @param value the cell factory, or {@code null} for the default
     */
    public final void setCellFactory(Callback<RXMasonryView<T>, RXMasonryCell<T>> value) {
        cellFactory.set(value);
    }

    // ==================== Cell Height Provider ====================

    private final ObjectProperty<CellHeightProvider<T>> cellHeightProvider =
            new SimpleObjectProperty<>(this, "cellHeightProvider");

    /**
     * Supplies each cell's exact height from its item and resolved slot width. This
     * is the primary, precise height path: when set, the view never measures a live
     * cell, so scrolling and the scroll bar are exact and the layout never jumps. When
     * {@code null} (the default), the view seeds each item at
     * {@link #estimatedCellHeightProperty() estimatedCellHeight}, then measures each
     * realized cell and re-packs to converge on the real heights; content that grows
     * after its cell is shown, such as an image that loads later, is measured again
     * only when the view next fills that area. Content that loads asynchronously is
     * best given its height here.
     *
     * @return the cell-height-provider property
     */
    public final ObjectProperty<CellHeightProvider<T>> cellHeightProviderProperty() {
        return cellHeightProvider;
    }

    /**
     * Returns the cell-height provider.
     *
     * @return the cell-height provider, or {@code null}
     */
    public final CellHeightProvider<T> getCellHeightProvider() {
        return cellHeightProvider.get();
    }

    /**
     * Sets the cell-height provider.
     *
     * @param value the provider, or {@code null} to use the estimated height
     */
    public final void setCellHeightProvider(CellHeightProvider<T> value) {
        cellHeightProvider.set(value);
    }

    // ==================== Estimated Cell Height ====================

    private final DoubleProperty estimatedCellHeight =
            new SimpleDoubleProperty(this, "estimatedCellHeight", DEFAULT_ESTIMATED_CELL_HEIGHT);

    /**
     * Placeholder height for an item before its cell has been measured, used when no
     * {@link #cellHeightProviderProperty() cellHeightProvider} is set. With no provider
     * the view seeds each item at this height, then measures each cell as it is realized
     * and re-packs to converge on the real heights (so the layout settles as cells are
     * measured rather than staying at the estimate). A non-positive or non-finite value
     * is accepted but resolved to the default at layout time.
     *
     * @return the estimated-cell-height property
     */
    public final DoubleProperty estimatedCellHeightProperty() {
        return estimatedCellHeight;
    }

    /**
     * Returns the estimated cell height.
     *
     * @return the estimated cell height
     */
    public final double getEstimatedCellHeight() {
        return estimatedCellHeight.get();
    }

    /**
     * Sets the estimated cell height.
     *
     * @param value the estimated cell height
     */
    public final void setEstimatedCellHeight(double value) {
        estimatedCellHeight.set(value);
    }

    // ==================== Column Span Factory ====================

    private final ObjectProperty<Callback<T, Integer>> columnSpanFactory =
            new SimpleObjectProperty<>(this, "columnSpanFactory");

    /**
     * Factory deriving how many columns each item spans. {@code null} (the default) or
     * a value below one means a single column; a value larger than the resolved column
     * count is clamped to the full row. The items are not reordered.
     *
     * @return the column-span-factory property
     */
    public final ObjectProperty<Callback<T, Integer>> columnSpanFactoryProperty() {
        return columnSpanFactory;
    }

    /**
     * Returns the column-span factory.
     *
     * @return the column-span factory, or {@code null} for single-column items
     */
    public final Callback<T, Integer> getColumnSpanFactory() {
        return columnSpanFactory.get();
    }

    /**
     * Sets the column-span factory.
     *
     * @param value the column-span factory, or {@code null} for single-column items
     */
    public final void setColumnSpanFactory(Callback<T, Integer> value) {
        columnSpanFactory.set(value);
    }

    // ==================== Column Width ====================

    private final DoubleProperty columnWidth = new StyleableDoubleProperty(DEFAULT_COLUMN_WIDTH) {
        @Override
        public CssMetaData<RXMasonryView<?>, Number> getCssMetaData() {
            return StyleableProperties.COLUMN_WIDTH;
        }

        @Override
        public Object getBean() {
            return RXMasonryView.this;
        }

        @Override
        public String getName() {
            return "columnWidth";
        }
    };

    /**
     * Target width of each column, in pixels, used to derive the column count when no
     * count is forced. Lenient: a non-positive or non-finite value is accepted but
     * resolved to the default at layout time.
     *
     * @return the column-width property
     */
    public final DoubleProperty columnWidthProperty() {
        return columnWidth;
    }

    /**
     * Returns the target column width.
     *
     * @return the target column width
     */
    public final double getColumnWidth() {
        return columnWidth.get();
    }

    /**
     * Sets the target column width.
     *
     * @param value the target column width
     */
    public final void setColumnWidth(double value) {
        columnWidth.set(value);
    }

    // ==================== Column Count ====================

    private final IntegerProperty columnCount = new StyleableIntegerProperty(DEFAULT_COLUMN_COUNT) {
        @Override
        public CssMetaData<RXMasonryView<?>, Number> getCssMetaData() {
            return StyleableProperties.COLUMN_COUNT;
        }

        @Override
        public Object getBean() {
            return RXMasonryView.this;
        }

        @Override
        public String getName() {
            return "columnCount";
        }
    };

    /**
     * Forced column count. A value of one or more overrides the
     * {@link #columnWidthProperty() columnWidth} auto-calculation and any breakpoint
     * overrides; a non-positive value (the default {@code 0}) means automatic.
     *
     * @return the column-count property
     */
    public final IntegerProperty columnCountProperty() {
        return columnCount;
    }

    /**
     * Returns the forced column count.
     *
     * @return the forced column count, or {@code 0} (or any non-positive value) for automatic
     */
    public final int getColumnCount() {
        return columnCount.get();
    }

    /**
     * Sets the forced column count.
     *
     * @param value a positive forced count, or {@code 0} for automatic
     */
    public final void setColumnCount(int value) {
        columnCount.set(value);
    }

    // ==================== Pref Columns ====================

    private final IntegerProperty prefColumns = new StyleableIntegerProperty(DEFAULT_PREF_COLUMNS) {
        @Override
        public CssMetaData<RXMasonryView<?>, Number> getCssMetaData() {
            return StyleableProperties.PREF_COLUMNS;
        }

        @Override
        public Object getBean() {
            return RXMasonryView.this;
        }

        @Override
        public String getName() {
            return "prefColumns";
        }
    };

    /**
     * Preferred number of columns, used only to compute the preferred width when the
     * view has no width constraint. Does not affect the actual column count used
     * during layout, and is ignored while a positive {@link #columnCountProperty()
     * columnCount} is forced (the forced count then drives the preferred width too).
     *
     * @return the pref-columns property
     */
    public final IntegerProperty prefColumnsProperty() {
        return prefColumns;
    }

    /**
     * Returns the preferred column count.
     *
     * @return the preferred column count
     */
    public final int getPrefColumns() {
        return prefColumns.get();
    }

    /**
     * Sets the preferred column count.
     *
     * @param value the preferred column count
     */
    public final void setPrefColumns(int value) {
        prefColumns.set(value);
    }

    // ==================== Max Columns ====================

    private final IntegerProperty maxColumns = new StyleableIntegerProperty(DEFAULT_MAX_COLUMNS) {
        @Override
        public CssMetaData<RXMasonryView<?>, Number> getCssMetaData() {
            return StyleableProperties.MAX_COLUMNS;
        }

        @Override
        public Object getBean() {
            return RXMasonryView.this;
        }

        @Override
        public String getName() {
            return "maxColumns";
        }
    };

    /**
     * Upper bound on the resolved column count. Any value {@code <= 0} means no upper
     * bound.
     *
     * @return the max-columns property
     */
    public final IntegerProperty maxColumnsProperty() {
        return maxColumns;
    }

    /**
     * Returns the maximum column count.
     *
     * @return the maximum column count, or {@code <= 0} for unbounded
     */
    public final int getMaxColumns() {
        return maxColumns.get();
    }

    /**
     * Sets the maximum column count.
     *
     * @param value a positive bound, or {@code <= 0} for unbounded
     */
    public final void setMaxColumns(int value) {
        maxColumns.set(value);
    }

    // ==================== Fill Width ====================

    private final BooleanProperty fillWidth = new StyleableBooleanProperty(DEFAULT_FILL_WIDTH) {
        @Override
        public CssMetaData<RXMasonryView<?>, Boolean> getCssMetaData() {
            return StyleableProperties.FILL_WIDTH;
        }

        @Override
        public Object getBean() {
            return RXMasonryView.this;
        }

        @Override
        public String getName() {
            return "fillWidth";
        }
    };

    /**
     * Whether columns stretch to fill the available width ({@code true}, the default)
     * or stay at {@link #columnWidthProperty() columnWidth} with spare width left over.
     *
     * @return the fill-width property
     */
    public final BooleanProperty fillWidthProperty() {
        return fillWidth;
    }

    /**
     * Returns whether columns fill the available width.
     *
     * @return whether columns fill the available width
     */
    public final boolean isFillWidth() {
        return fillWidth.get();
    }

    /**
     * Sets whether columns fill the available width.
     *
     * @param value whether columns fill the available width
     */
    public final void setFillWidth(boolean value) {
        fillWidth.set(value);
    }

    // ==================== Alignment ====================

    private final ObjectProperty<Pos> alignment = new StyleableObjectProperty<>(DEFAULT_ALIGNMENT) {
        @Override
        public CssMetaData<RXMasonryView<?>, Pos> getCssMetaData() {
            return StyleableProperties.ALIGNMENT;
        }

        @Override
        public Object getBean() {
            return RXMasonryView.this;
        }

        @Override
        public String getName() {
            return "alignment";
        }
    };

    /**
     * How the block of columns is positioned within a wider viewport. Only the
     * horizontal component is honored; the vertical component is ignored because a
     * scrolling viewport always starts at the top. A {@code null} value is treated as
     * {@link Pos#TOP_LEFT}.
     *
     * @return the alignment property
     */
    public final ObjectProperty<Pos> alignmentProperty() {
        return alignment;
    }

    /**
     * Returns the alignment.
     *
     * @return the alignment, possibly {@code null}
     */
    public final Pos getAlignment() {
        return alignment.get();
    }

    /**
     * Sets the alignment.
     *
     * @param value the alignment, or {@code null} for the default
     */
    public final void setAlignment(Pos value) {
        alignment.set(value);
    }

    // ==================== Hgap ====================

    private final DoubleProperty hgap = new StyleableDoubleProperty(DEFAULT_HGAP) {
        @Override
        public CssMetaData<RXMasonryView<?>, Number> getCssMetaData() {
            return StyleableProperties.HGAP;
        }

        @Override
        public Object getBean() {
            return RXMasonryView.this;
        }

        @Override
        public String getName() {
            return "hgap";
        }
    };

    /**
     * Horizontal gap between columns. A non-finite value is resolved to the default at
     * layout time; a negative value overlaps columns.
     *
     * @return the hgap property
     */
    public final DoubleProperty hgapProperty() {
        return hgap;
    }

    /**
     * Returns the horizontal gap between columns.
     *
     * @return the hgap
     */
    public final double getHgap() {
        return hgap.get();
    }

    /**
     * Sets the horizontal gap between columns.
     *
     * @param value the hgap
     */
    public final void setHgap(double value) {
        hgap.set(value);
    }

    // ==================== Vgap ====================

    private final DoubleProperty vgap = new StyleableDoubleProperty(DEFAULT_VGAP) {
        @Override
        public CssMetaData<RXMasonryView<?>, Number> getCssMetaData() {
            return StyleableProperties.VGAP;
        }

        @Override
        public Object getBean() {
            return RXMasonryView.this;
        }

        @Override
        public String getName() {
            return "vgap";
        }
    };

    /**
     * Vertical gap between stacked items within a column. A non-finite value is
     * resolved to the default at layout time; a negative value is clamped to zero —
     * unlike the node-based {@code RXMasonryPane}, the virtualized view stacks items
     * without overlap, because its visible-window query requires monotonic stacking.
     *
     * @return the vgap property
     */
    public final DoubleProperty vgapProperty() {
        return vgap;
    }

    /**
     * Returns the vertical gap between items.
     *
     * @return the vgap
     */
    public final double getVgap() {
        return vgap.get();
    }

    /**
     * Sets the vertical gap between items.
     *
     * @param value the vgap
     */
    public final void setVgap(double value) {
        vgap.set(value);
    }

    // ==================== Breakpoint Profile ====================

    private final ObservableMap<RXBreakpoint, Integer> breakpointColumns = FXCollections.observableHashMap();
    private final ObservableMap<RXBreakpoint, Integer> breakpointColumnsView =
            FXCollections.unmodifiableObservableMap(breakpointColumns);

    private final ObjectProperty<RXBreakpointProfile> breakpointProfile =
            new SimpleObjectProperty<>(this, "breakpointProfile", DEFAULT_BREAKPOINT_PROFILE);

    /**
     * Breakpoint profile used to resolve the active breakpoint from the view's content
     * width. Only the profile's breakpoint set and {@code resolve} are used; its grid
     * column count is ignored. A {@code null} value is not rejected; it resolves to the
     * default at the use site.
     *
     * @return the breakpoint-profile property
     */
    public final ObjectProperty<RXBreakpointProfile> breakpointProfileProperty() {
        return breakpointProfile;
    }

    /**
     * Returns the breakpoint profile.
     *
     * @return the breakpoint profile
     */
    public final RXBreakpointProfile getBreakpointProfile() {
        return breakpointProfile.get();
    }

    /**
     * Sets the breakpoint profile.
     *
     * @param value the breakpoint profile, or {@code null} to fall back to the default
     */
    public final void setBreakpointProfile(RXBreakpointProfile value) {
        breakpointProfile.set(value);
    }

    // ==================== Breakpoint Columns ====================

    /**
     * Sets the column count for a named breakpoint, overriding the
     * {@link #columnWidthProperty() columnWidth} auto-calculation. Overrides are
     * mobile-first: a value set at one breakpoint stays in effect for wider breakpoints
     * until another override replaces it. Passing {@link #AUTO_COLUMNS} sets an explicit
     * auto override that breaks the cascade and restores columnWidth auto-calculation
     * from that breakpoint up, until a wider breakpoint sets a positive count again.
     * Setting {@code null} clears the override entirely so the breakpoint inherits.
     *
     * @param breakpoint the breakpoint tier (e.g. {@link RXBreakpoint#MD})
     * @param columns    a positive column count, {@link #AUTO_COLUMNS} for explicit
     *                   auto, or {@code null} to clear
     * @throws NullPointerException     if {@code breakpoint} is {@code null}
     * @throws IllegalArgumentException if {@code columns} is negative
     */
    public final void setBreakpointColumns(RXBreakpoint breakpoint, Integer columns) {
        if (breakpoint == null) {
            throw new NullPointerException("breakpoint cannot be null");
        }
        if (columns != null && columns < 0) {
            throw new IllegalArgumentException("columns cannot be negative");
        }
        if (columns == null) {
            breakpointColumns.remove(breakpoint);
        } else {
            breakpointColumns.put(breakpoint, columns);
        }
        // The map is observable; the skin relays out and re-fills in response.
    }

    /**
     * Returns the column count override for a breakpoint tier.
     *
     * @param breakpoint the breakpoint tier
     * @return the override, or {@code null} if none is set
     */
    public final Integer getBreakpointColumns(RXBreakpoint breakpoint) {
        return breakpointColumns.get(breakpoint);
    }

    /**
     * Returns an unmodifiable, observable view of all breakpoint column overrides,
     * keyed by breakpoint tier. The skin observes it to re-resolve the column count
     * when an override changes.
     *
     * @return the breakpoint column overrides
     */
    public final ObservableMap<RXBreakpoint, Integer> getBreakpointColumnOverrides() {
        return breakpointColumnsView;
    }

    /**
     * Sets the {@code xs} breakpoint column count.
     *
     * @param columns the column count, {@link #AUTO_COLUMNS} for explicit auto, or {@code null} to clear
     */
    public final void setXs(Integer columns) {
        setBreakpointColumns(RXBreakpoint.XS, columns);
    }

    /**
     * Returns the {@code xs} breakpoint column count.
     *
     * @return the column count, or {@code null} if none is set
     */
    public final Integer getXs() {
        return getBreakpointColumns(RXBreakpoint.XS);
    }

    /**
     * Sets the {@code sm} breakpoint column count.
     *
     * @param columns the column count, {@link #AUTO_COLUMNS} for explicit auto, or {@code null} to clear
     */
    public final void setSm(Integer columns) {
        setBreakpointColumns(RXBreakpoint.SM, columns);
    }

    /**
     * Returns the {@code sm} breakpoint column count.
     *
     * @return the column count, or {@code null} if none is set
     */
    public final Integer getSm() {
        return getBreakpointColumns(RXBreakpoint.SM);
    }

    /**
     * Sets the {@code md} breakpoint column count.
     *
     * @param columns the column count, {@link #AUTO_COLUMNS} for explicit auto, or {@code null} to clear
     */
    public final void setMd(Integer columns) {
        setBreakpointColumns(RXBreakpoint.MD, columns);
    }

    /**
     * Returns the {@code md} breakpoint column count.
     *
     * @return the column count, or {@code null} if none is set
     */
    public final Integer getMd() {
        return getBreakpointColumns(RXBreakpoint.MD);
    }

    /**
     * Sets the {@code lg} breakpoint column count.
     *
     * @param columns the column count, {@link #AUTO_COLUMNS} for explicit auto, or {@code null} to clear
     */
    public final void setLg(Integer columns) {
        setBreakpointColumns(RXBreakpoint.LG, columns);
    }

    /**
     * Returns the {@code lg} breakpoint column count.
     *
     * @return the column count, or {@code null} if none is set
     */
    public final Integer getLg() {
        return getBreakpointColumns(RXBreakpoint.LG);
    }

    /**
     * Sets the {@code xl} breakpoint column count.
     *
     * @param columns the column count, {@link #AUTO_COLUMNS} for explicit auto, or {@code null} to clear
     */
    public final void setXl(Integer columns) {
        setBreakpointColumns(RXBreakpoint.XL, columns);
    }

    /**
     * Returns the {@code xl} breakpoint column count.
     *
     * @return the column count, or {@code null} if none is set
     */
    public final Integer getXl() {
        return getBreakpointColumns(RXBreakpoint.XL);
    }

    /**
     * Sets the {@code xxl} breakpoint column count.
     *
     * @param columns the column count, {@link #AUTO_COLUMNS} for explicit auto, or {@code null} to clear
     */
    public final void setXxl(Integer columns) {
        setBreakpointColumns(RXBreakpoint.XXL, columns);
    }

    /**
     * Returns the {@code xxl} breakpoint column count.
     *
     * @return the column count, or {@code null} if none is set
     */
    public final Integer getXxl() {
        return getBreakpointColumns(RXBreakpoint.XXL);
    }

    /**
     * Sets the {@code xxxl} breakpoint column count.
     *
     * @param columns the column count, {@link #AUTO_COLUMNS} for explicit auto, or {@code null} to clear
     */
    public final void setXxxl(Integer columns) {
        setBreakpointColumns(RXBreakpoint.XXXL, columns);
    }

    /**
     * Returns the {@code xxxl} breakpoint column count.
     *
     * @return the column count, or {@code null} if none is set
     */
    public final Integer getXxxl() {
        return getBreakpointColumns(RXBreakpoint.XXXL);
    }

    // ==================== Active Breakpoint (read-only) ====================

    private PseudoClass activeBreakpointPseudoClass;

    private final ReadOnlyObjectWrapper<RXBreakpoint> activeBreakpoint =
            new ReadOnlyObjectWrapper<>(this, "activeBreakpoint") {
                @Override
                protected void invalidated() {
                    updateActiveBreakpointPseudoClass(get());
                }
            };

    /**
     * Breakpoint resolved from the view's current content width, or {@code null}
     * before the view is laid out. Updated by the skin each layout pass, and drives
     * the {@code :<name>} pseudo-class.
     *
     * @return the read-only active-breakpoint property
     */
    public final ReadOnlyObjectProperty<RXBreakpoint> activeBreakpointProperty() {
        return activeBreakpoint.getReadOnlyProperty();
    }

    /**
     * Returns the active breakpoint.
     *
     * @return the active breakpoint, or {@code null} before the view is laid out
     */
    public final RXBreakpoint getActiveBreakpoint() {
        return activeBreakpoint.get();
    }

    private void setActiveBreakpoint(RXBreakpoint value) {
        activeBreakpoint.set(value);
    }

    private void updateActiveBreakpointPseudoClass(RXBreakpoint value) {
        PseudoClass next = value == null ? null : PseudoClass.getPseudoClass(value.cssName());
        if (next == activeBreakpointPseudoClass) {
            return;
        }
        if (activeBreakpointPseudoClass != null) {
            pseudoClassStateChanged(activeBreakpointPseudoClass, false);
        }
        if (next != null) {
            pseudoClassStateChanged(next, true);
        }
        activeBreakpointPseudoClass = next;
    }

    // ==================== Smooth Scrolling ====================

    private final BooleanProperty smoothScrolling = new StyleableBooleanProperty(DEFAULT_SMOOTH_SCROLLING) {
        @Override
        public CssMetaData<RXMasonryView<?>, Boolean> getCssMetaData() {
            return StyleableProperties.SMOOTH_SCROLLING;
        }

        @Override
        public Object getBean() {
            return RXMasonryView.this;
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
     * can turn it off, for example to reduce motion.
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
                public CssMetaData<RXMasonryView<?>, RXSmoothScrollMode> getCssMetaData() {
                    return StyleableProperties.SMOOTH_SCROLL_MODE;
                }

                @Override
                public Object getBean() {
                    return RXMasonryView.this;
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
                public CssMetaData<RXMasonryView<?>, Number> getCssMetaData() {
                    return StyleableProperties.WHEEL_MULTIPLIER;
                }

                @Override
                public Object getBean() {
                    return RXMasonryView.this;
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
        public CssMetaData<? extends Styleable, Boolean> getCssMetaData() {
            return StyleableProperties.ANIMATED;
        }

        @Override
        public Object getBean() {
            return RXMasonryView.this;
        }

        @Override
        public String getName() {
            return "animated";
        }
    };

    /**
     * Whether cells glide to their new positions when a change in the column count
     * reflows the grid. On by default; turning it off while a reflow is in flight
     * snaps every cell to its final position. Without a
     * {@link #cellHeightProviderProperty() cellHeightProvider} the view measures the
     * cells again at the new column width; when the heights it measures differ from
     * the ones it placed, the cells move straight to their final slots instead of
     * gliding. While a glide runs, the skin drives the affected cells'
     * {@code translateX} / {@code translateY}.
     *
     * @return the animated property
     */
    public final BooleanProperty animatedProperty() {
        return animated;
    }

    /**
     * Returns whether reflow animation is enabled.
     *
     * @return whether reflow animation is enabled
     */
    public final boolean isAnimated() {
        return animated.get();
    }

    /**
     * Sets whether reflow animation is enabled.
     *
     * @param value whether reflow animation is enabled
     */
    public final void setAnimated(boolean value) {
        animated.set(value);
    }

    // ==================== Animation Duration ====================

    private final ObjectProperty<Duration> animationDuration =
            new StyleableObjectProperty<>(DEFAULT_ANIMATION_DURATION) {
                @Override
                public CssMetaData<? extends Styleable, Duration> getCssMetaData() {
                    return StyleableProperties.ANIMATION_DURATION;
                }

                @Override
                public Object getBean() {
                    return RXMasonryView.this;
                }

                @Override
                public String getName() {
                    return "animationDuration";
                }
            };

    /**
     * Duration of a single reflow glide. A {@code null}, non-positive, unknown or
     * indefinite value is accepted and disables animation, exactly like
     * {@code animated=false}.
     *
     * @return the animation-duration property
     */
    public final ObjectProperty<Duration> animationDurationProperty() {
        return animationDuration;
    }

    /**
     * Returns the reflow-animation duration.
     *
     * @return the animation duration
     */
    public final Duration getAnimationDuration() {
        return animationDuration.get();
    }

    /**
     * Sets the reflow-animation duration.
     *
     * @param value the duration; {@code null} or any non-positive value disables animation
     */
    public final void setAnimationDuration(Duration value) {
        animationDuration.set(value);
    }

    // ==================== Animation Interpolator ====================

    private final ObjectProperty<Interpolator> animationInterpolator =
            new SimpleObjectProperty<>(this, "animationInterpolator", DEFAULT_ANIMATION_INTERPOLATOR);

    /**
     * Interpolator for the reflow glide. {@code null} falls back to
     * {@link Interpolator#EASE_BOTH}. Not styleable (no stable CSS converter).
     *
     * @return the animation-interpolator property
     */
    public final ObjectProperty<Interpolator> animationInterpolatorProperty() {
        return animationInterpolator;
    }

    /**
     * Returns the animation interpolator.
     *
     * @return the animation interpolator
     */
    public final Interpolator getAnimationInterpolator() {
        return animationInterpolator.get();
    }

    /**
     * Sets the animation interpolator.
     *
     * @param value the interpolator, or {@code null} for the default
     */
    public final void setAnimationInterpolator(Interpolator value) {
        animationInterpolator.set(value);
    }

    // ==================== Placeholder ====================

    private final ObjectProperty<Node> placeholder = new SimpleObjectProperty<>(this, "placeholder");

    /**
     * Node shown when the view has no items. {@code null} shows nothing.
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

    private ObjectProperty<EventHandler<RXMasonryViewActionEvent<T>>> onAction;

    /**
     * Handler invoked when a cell is activated — by pressing {@code Enter} on the
     * focused cell or double-clicking it.
     *
     * @return the on-action property
     */
    public final ObjectProperty<EventHandler<RXMasonryViewActionEvent<T>>> onActionProperty() {
        if (onAction == null) {
            onAction = new ObjectPropertyBase<>() {
                @Override
                protected void invalidated() {
                    setEventHandler(RXMasonryViewActionEvent.actionType(), get());
                }

                @Override
                public Object getBean() {
                    return RXMasonryView.this;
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
    public final EventHandler<RXMasonryViewActionEvent<T>> getOnAction() {
        return onAction == null ? null : onAction.get();
    }

    /**
     * Sets the activation handler.
     *
     * @param value the activation handler, or {@code null} for none
     */
    public final void setOnAction(EventHandler<RXMasonryViewActionEvent<T>> value) {
        onActionProperty().set(value);
    }

    // ==================== Selection Model ====================

    private final ObjectProperty<MultipleSelectionModel<T>> selectionModel =
            new SimpleObjectProperty<>(this, "selectionModel", new RXIndexedSelectionModel<>(itemsProperty()));

    /**
     * The selection model. Defaults to a non-null {@link RXIndexedSelectionModel} in
     * single-selection mode; switch to multiple selection via
     * {@link #setSelectionMode(SelectionMode) setSelectionMode(SelectionMode.MULTIPLE)}.
     *
     * @return the selection-model property
     */
    public final ObjectProperty<MultipleSelectionModel<T>> selectionModelProperty() {
        return selectionModel;
    }

    /**
     * Returns the selection model.
     *
     * @return the selection model, possibly {@code null} if explicitly cleared
     */
    public final MultipleSelectionModel<T> getSelectionModel() {
        return selectionModel.get();
    }

    /**
     * Sets the selection model.
     *
     * @param value the selection model, or {@code null} to disable selection
     *              (keyboard navigation, Enter activation and double-click
     *              activation stay live; only selection updates stop)
     */
    public final void setSelectionModel(MultipleSelectionModel<T> value) {
        selectionModel.set(value);
    }

    // ==================== Selection cardinality (delegating, no own property) ====================

    /**
     * Convenience pass-through to the current selection model's selection mode;
     * the cardinality axis lives solely on the selection model (no control-level
     * property), mirroring the native {@code ListView} idiom.
     *
     * @return the current selection mode, or {@code null} if there is no model
     */
    public final SelectionMode getSelectionMode() {
        MultipleSelectionModel<T> sm = getSelectionModel();
        return sm == null ? null : sm.getSelectionMode();
    }

    /**
     * Convenience pass-through to the current selection model's selection mode.
     * Does nothing when there is no selection model.
     *
     * @param value the selection mode to set
     */
    public final void setSelectionMode(SelectionMode value) {
        MultipleSelectionModel<T> sm = getSelectionModel();
        if (sm != null) {
            sm.setSelectionMode(value);
        }
    }

    // ==================== Actual Column Count (read-only) ====================

    private final ReadOnlyIntegerWrapper actualColumnCount =
            new ReadOnlyIntegerWrapper(this, "actualColumnCount", 0);

    /**
     * The column count resolved by the most recent layout.
     *
     * @return the read-only actual-column-count property
     */
    public final ReadOnlyIntegerProperty actualColumnCountProperty() {
        return actualColumnCount.getReadOnlyProperty();
    }

    /**
     * Returns the column count resolved by the most recent layout.
     *
     * @return the actual column count
     */
    public final int getActualColumnCount() {
        return actualColumnCount.get();
    }

    private void setActualColumnCount(int value) {
        actualColumnCount.set(value);
    }

    // ==================== Focused Index (read-only) ====================

    private final ReadOnlyIntegerWrapper focusedIndex = new ReadOnlyIntegerWrapper(this, "focusedIndex", -1);

    /**
     * The index of the item holding the keyboard focus cursor (the item the arrow
     * keys move and {@code Enter} activates), or {@code -1} when none. The cursor
     * is skin-driven and read-only here; it resets when the skin is replaced.
     *
     * @return the read-only focused-index property
     */
    public final ReadOnlyIntegerProperty focusedIndexProperty() {
        return focusedIndex.getReadOnlyProperty();
    }

    /**
     * Returns the index of the item holding the keyboard focus cursor.
     *
     * @return the focused index, or {@code -1} when none
     */
    public final int getFocusedIndex() {
        return focusedIndex.get();
    }

    private void setFocusedIndex(int value) {
        focusedIndex.set(value);
    }

    // ==================== Visible Index Bounds (read-only) ====================

    private final ReadOnlyObjectWrapper<VisibleBounds> visibleBounds =
            new ReadOnlyObjectWrapper<>(this, "visibleBounds", VisibleBounds.EMPTY);

    /**
     * Immutable snapshot of the visible index bounds, replaced as a whole when the
     * realized bounds change — a listener always sees a consistent pair, unlike
     * observing {@link #firstVisibleIndexProperty() firstVisibleIndex} and
     * {@link #lastVisibleIndexProperty() lastVisibleIndex} separately, where one
     * may briefly lag the other within a layout pass. Never {@code null};
     * {@link VisibleBounds#EMPTY} when nothing is visible.
     *
     * @return the read-only visible-bounds property
     */
    public final ReadOnlyObjectProperty<VisibleBounds> visibleBoundsProperty() {
        return visibleBounds.getReadOnlyProperty();
    }

    /**
     * Returns the current visible index bounds snapshot.
     *
     * @return the visible bounds, never {@code null}
     */
    public final VisibleBounds getVisibleBounds() {
        return visibleBounds.get();
    }

    private void setVisibleBounds(VisibleBounds value) {
        visibleBounds.set(value);
    }

    private final ReadOnlyIntegerWrapper firstVisibleIndex =
            new ReadOnlyIntegerWrapper(this, "firstVisibleIndex", -1);

    /**
     * The lowest item index currently realized in the viewport, or {@code -1} when
     * nothing is visible. Together with {@link #lastVisibleIndexProperty()
     * lastVisibleIndex} this is a bound, not a contiguous range: because tall items
     * make a column's visible items lag its neighbors, indices between the two are not
     * guaranteed visible. The two indices update one after the other within a layout
     * pass; to read the pair atomically, observe {@link #visibleBoundsProperty()
     * visibleBounds} instead.
     *
     * @return the read-only first-visible-index property
     */
    public final ReadOnlyIntegerProperty firstVisibleIndexProperty() {
        return firstVisibleIndex.getReadOnlyProperty();
    }

    /**
     * Returns the lowest realized item index.
     *
     * @return the first visible index, or {@code -1} when nothing is visible
     */
    public final int getFirstVisibleIndex() {
        return firstVisibleIndex.get();
    }

    private void setFirstVisibleIndex(int value) {
        firstVisibleIndex.set(value);
    }

    private final ReadOnlyIntegerWrapper lastVisibleIndex =
            new ReadOnlyIntegerWrapper(this, "lastVisibleIndex", -1);

    /**
     * The highest item index currently realized in the viewport, or {@code -1} when
     * nothing is visible. See {@link #firstVisibleIndexProperty() firstVisibleIndex}
     * for why this pair is a bound, not a contiguous range, and
     * {@link #visibleBoundsProperty() visibleBounds} for reading the pair atomically.
     *
     * @return the read-only last-visible-index property
     */
    public final ReadOnlyIntegerProperty lastVisibleIndexProperty() {
        return lastVisibleIndex.getReadOnlyProperty();
    }

    /**
     * Returns the highest realized item index.
     *
     * @return the last visible index, or {@code -1} when nothing is visible
     */
    public final int getLastVisibleIndex() {
        return lastVisibleIndex.get();
    }

    private void setLastVisibleIndex(int value) {
        lastVisibleIndex.set(value);
    }

    // ==================== Scrolling ====================

    private boolean pendingScroll;
    // >= 0 : scroll the item at this index per pendingScrollAlignment.
    // -1   : relative scroll by pendingScrollDelta pixels.
    private int pendingScrollIndex = -1;
    private double pendingScrollDelta;
    private RXScrollAlignment pendingScrollAlignment = RXScrollAlignment.NEAREST;

    /**
     * Scrolls the minimum distance needed so the item at {@code index} is visible
     * ({@link RXScrollAlignment#NEAREST}); does nothing if it is already fully
     * visible. Pass {@link RXScrollAlignment#START} to pin the item to the top.
     *
     * @param index the item index; out-of-range values are clamped during layout
     */
    public final void scrollTo(int index) {
        scrollTo(index, RXScrollAlignment.NEAREST);
    }

    /**
     * Scrolls so the item at {@code index} is visible with the given alignment. The
     * request is applied on the next layout pass. Without a
     * {@link #cellHeightProviderProperty() cellHeightProvider}, a target far outside
     * the current window is positioned from provisional (estimated) heights and may
     * land approximately until its neighborhood has been measured.
     *
     * @param index     the item index; out-of-range values are clamped during layout
     * @param alignment where the target should land; {@code null} is treated as
     *                  {@link RXScrollAlignment#NEAREST}, matching the
     *                  single-argument overload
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
     * Scrolls the minimum distance needed so the given item is visible
     * ({@link RXScrollAlignment#NEAREST}). Does nothing if the item is not in the
     * list or already fully visible.
     *
     * @param item the item to scroll to
     */
    public final void scrollTo(T item) {
        scrollTo(item, RXScrollAlignment.NEAREST);
    }

    /**
     * Scrolls so the given item is visible with the given alignment. Does nothing if
     * the item is not in the list.
     *
     * @param item      the item to scroll to
     * @param alignment where the target should land; {@code null} is treated as
     *                  {@link RXScrollAlignment#NEAREST}, matching the
     *                  single-argument overload
     */
    public final void scrollTo(T item, RXScrollAlignment alignment) {
        ObservableList<T> list = getItems();
        if (list == null) {
            return;
        }
        int index = list.indexOf(item);
        if (index >= 0) {
            scrollTo(index, alignment);
        }
    }

    /**
     * Scrolls the viewport by a relative pixel delta (positive scrolls down,
     * negative up), clamped to the scrollable range on the next layout pass.
     * Multiple calls before a layout pass accumulate.
     *
     * @param deltaY the signed pixel delta
     */
    public final void scrollBy(double deltaY) {
        if (!Double.isFinite(deltaY)) {
            // A NaN / infinite delta would poison the accumulated request and, once
            // applied, the scroll offset itself; drop it (lenient policy).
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

    private static final class StyleableProperties {

        private static final CssMetaData<RXMasonryView<?>, Number> COLUMN_WIDTH =
                new CssMetaData<>("-rx-column-width", SizeConverter.getInstance(), DEFAULT_COLUMN_WIDTH) {
                    @Override
                    public boolean isSettable(RXMasonryView<?> node) {
                        return !node.columnWidth.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXMasonryView<?> node) {
                        return (StyleableProperty<Number>) node.columnWidthProperty();
                    }
                };

        private static final CssMetaData<RXMasonryView<?>, Number> HGAP =
                new CssMetaData<>("-fx-hgap", SizeConverter.getInstance(), DEFAULT_HGAP) {
                    @Override
                    public boolean isSettable(RXMasonryView<?> node) {
                        return !node.hgap.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXMasonryView<?> node) {
                        return (StyleableProperty<Number>) node.hgapProperty();
                    }
                };

        private static final CssMetaData<RXMasonryView<?>, Number> VGAP =
                new CssMetaData<>("-fx-vgap", SizeConverter.getInstance(), DEFAULT_VGAP) {
                    @Override
                    public boolean isSettable(RXMasonryView<?> node) {
                        return !node.vgap.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXMasonryView<?> node) {
                        return (StyleableProperty<Number>) node.vgapProperty();
                    }
                };

        private static final CssMetaData<RXMasonryView<?>, Number> COLUMN_COUNT =
                new CssMetaData<>("-rx-column-count", SizeConverter.getInstance(), DEFAULT_COLUMN_COUNT) {
                    @Override
                    public boolean isSettable(RXMasonryView<?> node) {
                        return !node.columnCount.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXMasonryView<?> node) {
                        return (StyleableProperty<Number>) node.columnCountProperty();
                    }
                };

        private static final CssMetaData<RXMasonryView<?>, Number> PREF_COLUMNS =
                new CssMetaData<>("-fx-pref-columns", SizeConverter.getInstance(), DEFAULT_PREF_COLUMNS) {
                    @Override
                    public boolean isSettable(RXMasonryView<?> node) {
                        return !node.prefColumns.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXMasonryView<?> node) {
                        return (StyleableProperty<Number>) node.prefColumnsProperty();
                    }
                };

        private static final CssMetaData<RXMasonryView<?>, Number> MAX_COLUMNS =
                new CssMetaData<>("-rx-max-columns", SizeConverter.getInstance(), DEFAULT_MAX_COLUMNS) {
                    @Override
                    public boolean isSettable(RXMasonryView<?> node) {
                        return !node.maxColumns.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXMasonryView<?> node) {
                        return (StyleableProperty<Number>) node.maxColumnsProperty();
                    }
                };

        private static final CssMetaData<RXMasonryView<?>, Boolean> FILL_WIDTH =
                new CssMetaData<>("-rx-fill-width", BooleanConverter.getInstance(), DEFAULT_FILL_WIDTH) {
                    @Override
                    public boolean isSettable(RXMasonryView<?> node) {
                        return !node.fillWidth.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXMasonryView<?> node) {
                        return (StyleableProperty<Boolean>) node.fillWidthProperty();
                    }
                };

        private static final CssMetaData<RXMasonryView<?>, Pos> ALIGNMENT =
                new CssMetaData<>("-rx-alignment", new EnumConverter<>(Pos.class), DEFAULT_ALIGNMENT) {
                    @Override
                    public boolean isSettable(RXMasonryView<?> node) {
                        return !node.alignment.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Pos> getStyleableProperty(RXMasonryView<?> node) {
                        return (StyleableProperty<Pos>) node.alignmentProperty();
                    }
                };

        private static final CssMetaData<RXMasonryView<?>, Boolean> ANIMATED =
                new CssMetaData<>("-fx-animated", BooleanConverter.getInstance(), DEFAULT_ANIMATED) {
                    @Override
                    public boolean isSettable(RXMasonryView<?> node) {
                        return !node.animated.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXMasonryView<?> node) {
                        return (StyleableProperty<Boolean>) node.animatedProperty();
                    }
                };

        private static final CssMetaData<RXMasonryView<?>, Duration> ANIMATION_DURATION =
                new CssMetaData<>("-rx-animation-duration", DurationConverter.getInstance(),
                        DEFAULT_ANIMATION_DURATION) {
                    @Override
                    public boolean isSettable(RXMasonryView<?> node) {
                        return !node.animationDuration.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Duration> getStyleableProperty(RXMasonryView<?> node) {
                        return (StyleableProperty<Duration>) node.animationDurationProperty();
                    }
                };

        private static final CssMetaData<RXMasonryView<?>, Boolean> SMOOTH_SCROLLING =
                new CssMetaData<>("-rx-smooth-scrolling", BooleanConverter.getInstance(),
                        DEFAULT_SMOOTH_SCROLLING) {
                    @Override
                    public boolean isSettable(RXMasonryView<?> node) {
                        return !node.smoothScrolling.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXMasonryView<?> node) {
                        return (StyleableProperty<Boolean>) node.smoothScrollingProperty();
                    }
                };

        private static final CssMetaData<RXMasonryView<?>, RXSmoothScrollMode> SMOOTH_SCROLL_MODE =
                new CssMetaData<>("-rx-smooth-scroll-mode", new EnumConverter<>(RXSmoothScrollMode.class),
                        DEFAULT_SMOOTH_SCROLL_MODE) {
                    @Override
                    public boolean isSettable(RXMasonryView<?> node) {
                        return !node.smoothScrollMode.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<RXSmoothScrollMode> getStyleableProperty(RXMasonryView<?> node) {
                        return (StyleableProperty<RXSmoothScrollMode>) node.smoothScrollModeProperty();
                    }
                };

        private static final CssMetaData<RXMasonryView<?>, Number> WHEEL_MULTIPLIER =
                new CssMetaData<>("-rx-wheel-multiplier", SizeConverter.getInstance(),
                        RXSmoothScrollOptions.DEFAULT_WHEEL_MULTIPLIER) {
                    @Override
                    public boolean isSettable(RXMasonryView<?> node) {
                        return !node.wheelMultiplier.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXMasonryView<?> node) {
                        return (StyleableProperty<Number>) node.wheelMultiplierProperty();
                    }
                };

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static {
            List<CssMetaData<? extends Styleable, ?>> styleables =
                    new ArrayList<>(Control.getClassCssMetaData());
            Collections.addAll(styleables, COLUMN_WIDTH, HGAP, VGAP, COLUMN_COUNT, PREF_COLUMNS, MAX_COLUMNS,
                    FILL_WIDTH, ALIGNMENT, ANIMATED, ANIMATION_DURATION, SMOOTH_SCROLLING,
                    SMOOTH_SCROLL_MODE, WHEEL_MULTIPLIER);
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
