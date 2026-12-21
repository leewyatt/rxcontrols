package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXListViewActionEvent;
import io.github.leewyatt.rxcontrols.internal.ListViewAccess;
import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.skins.RXListViewSkin;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ObjectPropertyBase;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.beans.property.ReadOnlyListProperty;
import javafx.beans.property.ReadOnlyListWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.ObservableSet;
import javafx.collections.WeakListChangeListener;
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
import javafx.util.Callback;
import javafx.util.StringConverter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

/**
 * A virtualized, single-column list of items with selection, keyboard navigation
 * and type-ahead, built on a self-contained viewport (not {@code VirtualFlow}).
 *
 * <p>{@code RXListView} lays a flat {@link #itemsProperty() items} list out as a
 * uniform single column and virtualizes by row, so only the visible rows hold
 * live cells. Each item is rendered by an {@link RXListCell} produced by the
 * {@link #cellFactoryProperty() cellFactory}; the built-in default cell renders
 * the item's primary text via the {@link #converterProperty() converter}. A
 * {@code null} item is a legal value — empty cells are decided by the index, not
 * by a {@code null} item.
 *
 * <p>Selection is held by a {@link #selectionModelProperty() selectionModel}
 * (single by default; switch with {@link #setSelectionMode(SelectionMode)}). The
 * view is a single Tab stop; once focused it navigates with the arrow keys,
 * {@code Home}/{@code End} and {@code Page Up}/{@code Down}, extends a range with
 * {@code Shift}, moves focus without selecting with {@code Shortcut}, toggles
 * with {@code Space} (in multiple-selection mode; in single selection {@code Space}
 * re-selects and never empties), selects all with {@code Shortcut+A} (in
 * multiple-selection mode), jumps to an item by first-letter type-ahead, and activates the focused
 * item — firing {@link #onActionProperty() onAction} — with {@code Enter} or a
 * double-click. Under multiple selection a plain click toggles the clicked row and
 * a plain arrow only moves the cursor, whatever the
 * {@link #selectionVisualModeProperty() selectionVisualMode}: a plain click never
 * replaces the selection as it does in {@link javafx.scene.control.ListView}.
 * Unlike {@link RXTileView} and {@link RXMasonryView}, there is no
 * marquee (drag-rectangle) selection. There is no property to switch the keyboard
 * handling off; to disable a key (or all of them), add a consuming filter, e.g.
 * {@code listView.addEventFilter(KeyEvent.KEY_PRESSED, KeyEvent::consume)}.
 *
 * <p>Adjacent items can be grouped into sections with headers
 * ({@link #sectionKeyFactoryProperty() sectionKeyFactory}), and with
 * {@link #collapsibleSectionsProperty() collapsibleSections} each section can be
 * collapsed to its header. The keyboard cursor then also rests on header rows: the
 * arrow keys move through headers and shown items, {@code Space} / {@code Enter} on
 * a header toggles it, {@code Left} collapses the header's section (on an item it
 * moves to the item's header) and {@code Right} expands it (on an expanded section
 * it moves to the first item); left and right swap in a right-to-left orientation.
 *
 * @param <T> the item type
 */
public class RXListView<T> extends Control {

    private static final String DEFAULT_STYLE_CLASS = "rx-list-view";

    /**
     * Default fixed row height, in pixels.
     */
    public static final double DEFAULT_FIXED_CELL_SIZE = 28.0;

    /**
     * Default estimate for an unmeasured row in variable-height mode, in pixels.
     */
    public static final double DEFAULT_ESTIMATED_CELL_SIZE = 48.0;

    /**
     * Default section-header row height, in pixels.
     */
    public static final double DEFAULT_SECTION_HEADER_HEIGHT = 32.0;

    /**
     * Default extra spacing inserted before each section after the first, in pixels.
     */
    private static final double DEFAULT_SECTION_SPACING = 0.0;

    /**
     * Default for {@link #sectionHeadersVisibleProperty()}.
     */
    private static final boolean DEFAULT_SECTION_HEADERS_VISIBLE = true;

    /**
     * Default for {@link #stickySectionHeaderProperty()}.
     */
    private static final boolean DEFAULT_STICKY_SECTION_HEADER = true;

    private static final SelectionVisualMode DEFAULT_SELECTION_VISUAL_MODE = SelectionVisualMode.AUTO;

    private static final boolean DEFAULT_COLLAPSIBLE_SECTIONS = false;

    private static final boolean DEFAULT_SMOOTH_SCROLLING = true;
    private static final RXSmoothScrollMode DEFAULT_SMOOTH_SCROLL_MODE = RXSmoothScrollOptions.DEFAULT_MODE;

    static {
        ListViewAccess.install(new ListViewAccess.Bridge() {
            @Override
            public void setFocusedIndex(RXListView<?> view, int index) {
                view.setFocusedIndex(index);
            }

            @Override
            public void setRowCount(RXListView<?> view, int count) {
                view.setRowCount(count);
            }

            @Override
            public void setVisibleRange(RXListView<?> view, VisibleRange range) {
                view.setVisibleRange(range);
            }

            @Override
            public void setVisibleSection(RXListView<?> view, RXListSection section) {
                view.setVisibleSection(section);
            }

            @Override
            public boolean hasPendingScroll(RXListView<?> view) {
                return view.pendingScroll;
            }

            @Override
            public int pendingScrollIndexOf(RXListView<?> view) {
                return view.pendingScrollIndex;
            }

            @Override
            public int pendingScrollSectionIndexOf(RXListView<?> view) {
                return view.pendingScrollSectionIndex;
            }

            @Override
            public double pendingScrollDeltaOf(RXListView<?> view) {
                return view.pendingScrollDelta;
            }

            @Override
            public RXScrollAlignment pendingScrollAlignmentOf(RXListView<?> view) {
                return view.pendingScrollAlignment;
            }

            @Override
            public void clearPendingScroll(RXListView<?> view) {
                view.clearPendingScroll();
            }
        });
    }

    // ==================== Constructors ====================

    /**
     * Creates an empty list view.
     */
    public RXListView() {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        setAccessibleRole(AccessibleRole.LIST_VIEW);
        // The control is a single Tab stop; cells are not focus-traversable.
        setFocusTraversable(true);
        // The field initializer installs the default items list without firing the
        // property's invalidated(), so observe that initial list here.
        observedSectionItems = getItems();
        if (observedSectionItems != null) {
            observedSectionItems.addListener(weakItemsSectionListener);
        }
    }

    /**
     * Creates a list view backed by the given items.
     *
     * @param items the items to display; may be {@code null}
     */
    public RXListView(ObservableList<T> items) {
        this();
        setItems(items);
    }

    /** {@inheritDoc} */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXListViewSkin<>(this);
    }

    /**
     * Reports whether this list allows multiple selection to assistive technologies
     * (mirroring {@code ListView}); other attributes defer to the superclass. The
     * per-item index and selected state are reported by {@link RXListCell}.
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
     * How an {@link RXListView} renders its selection. This is purely the visual
     * affordance — there is a single selection state (the
     * {@link RXListView#selectionModelProperty() selectionModel}); every mode shows
     * that same state, so switching modes never loses or duplicates it. The
     * cardinality (single / multiple) lives on the selection model, independent of
     * this axis.
     *
     * <ul>
     *   <li>{@link #ROW} — full-row highlight (plain list look).</li>
     *   <li>{@link #CHECKMARK} — a lightweight leading tick on each selected row.</li>
     *   <li>{@link #CHECKBOX} — a leading checkbox reflecting the selected state
     *       (the checkbox is a display-only indicator).</li>
     *   <li>{@link #AUTO} — derives from the cardinality.</li>
     * </ul>
     *
     * <p>The mode changes only the look. What a click does follows the cardinality:
     * under multiple selection a plain click toggles that one row in every mode;
     * under single selection it replaces the selection with the clicked row.</p>
     */
    public enum SelectionVisualMode {

        /** Derived: {@code SINGLE} resolves to {@link #ROW}, {@code MULTIPLE} to {@link #CHECKBOX}. */
        AUTO,

        /** Full-row highlight of the selected rows. */
        ROW,

        /** A lightweight leading checkmark on each selected row. */
        CHECKMARK,

        /** A leading checkbox per row, checked when the row is selected. */
        CHECKBOX;

        /**
         * Resolves the effective visual mode from a configured mode and the current
         * cardinality: {@code null} or {@link #AUTO} derives from {@code selectionMode}
         * ({@code MULTIPLE} → {@link #CHECKBOX}, otherwise {@link #ROW}); any explicit
         * mode (including {@link #CHECKBOX} under single selection) is honored as-is.
         *
         * @param configured    the configured visual mode, or {@code null}
         * @param selectionMode the current selection cardinality, or {@code null}
         * @return the resolved, concrete visual mode (never {@code AUTO})
         */
        public static SelectionVisualMode resolve(SelectionVisualMode configured, SelectionMode selectionMode) {
            SelectionVisualMode mode = configured == null ? AUTO : configured;
            if (mode == AUTO) {
                mode = selectionMode == SelectionMode.MULTIPLE ? CHECKBOX : ROW;
            }
            return mode;
        }
    }

    /**
     * Immutable snapshot of the item and row range currently realized in a
     * {@link RXListView} viewport, published through
     * {@link RXListView#visibleRangeProperty()} when the realized range changes.
     *
     * <p>Item indices are inclusive and refer to item positions in
     * {@link RXListView#getItems()}. They are the <em>bounds</em> of the visible items:
     * when a collapsed section (see {@link RXListView#collapsibleSectionsProperty()}) lies
     * on screen between two visible items, its hidden items fall inside the bounds
     * without being visible. Rows are the shown data rows — one per visible item,
     * skipping section headers and the items of collapsed sections — numbered
     * contiguously, so {@code lastRow - firstRow + 1 == visibleRowCount}. With nothing
     * collapsed a row number equals the item index. {@link #EMPTY} represents "no item
     * row in the window" (no items, not yet laid out, or only section headers in view —
     * for example every section collapsed) and reports {@link #isEmpty()} {@code true}
     * with a {@link #size()} of {@code 0}.
     *
     * <p>This object is immutable and replaced when the realized range changes, so a
     * listener always sees a consistent pair of bounds and never a torn read.
     *
     * @param firstIndex      index of the first visible item, or {@code -1} when empty
     * @param lastIndex       index of the last visible item, or {@code -1} when empty
     * @param firstRow        shown data-row number of the first visible item, or
     *                        {@code -1} when empty
     * @param lastRow         shown data-row number of the last visible item, or
     *                        {@code -1} when empty
     * @param visibleRowCount number of visible items (shown data rows) in the realized window
     */
    public record VisibleRange(int firstIndex, int lastIndex,
                               int firstRow, int lastRow, int visibleRowCount) {

        /** The empty range: nothing visible. */
        public static final VisibleRange EMPTY = new VisibleRange(-1, -1, -1, -1, 0);

        /**
         * Whether the range contains no items.
         *
         * @return {@code true} if nothing is visible
         */
        public boolean isEmpty() {
            return firstIndex < 0;
        }

        /**
         * Number of visible items in the range — {@link #visibleRowCount()}. Items hidden
         * in a collapsed section between the bounds are not counted; with nothing
         * collapsed this equals {@code lastIndex - firstIndex + 1}.
         *
         * @return the visible item count, or {@code 0} when empty
         */
        public int size() {
            return isEmpty() ? 0 : visibleRowCount;
        }
    }

    // ==================== Items ====================

    // Section derivation is width-independent, so it lives on the control, not the
    // skin. The control observes its items list directly; the listener is re-pointed
    // on every list swap (detach old, attach new) by the items property's invalidated().
    private final ListChangeListener<T> itemsSectionListener = change -> recomputeSections();
    private final WeakListChangeListener<T> weakItemsSectionListener =
            new WeakListChangeListener<>(itemsSectionListener);
    private ObservableList<T> observedSectionItems;

    private final ObjectProperty<ObservableList<T>> items =
            new SimpleObjectProperty<>(this, "items", FXCollections.observableArrayList()) {
                @Override
                protected void invalidated() {
                    if (observedSectionItems != null) {
                        observedSectionItems.removeListener(weakItemsSectionListener);
                    }
                    observedSectionItems = get();
                    if (observedSectionItems != null) {
                        observedSectionItems.addListener(weakItemsSectionListener);
                    }
                    recomputeSections();
                }
            };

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

    private final ObjectProperty<Callback<RXListView<T>, RXListCell<T>>> cellFactory =
            new SimpleObjectProperty<>(this, "cellFactory");

    /**
     * Factory that creates the cells rendering each item. When {@code null}, the
     * view uses a default factory that renders the item's primary text via the
     * {@link #converterProperty() converter}.
     *
     * @return the cell-factory property
     */
    public final ObjectProperty<Callback<RXListView<T>, RXListCell<T>>> cellFactoryProperty() {
        return cellFactory;
    }

    /**
     * Returns the cell factory.
     *
     * @return the cell factory, or {@code null} for the default
     */
    public final Callback<RXListView<T>, RXListCell<T>> getCellFactory() {
        return cellFactory.get();
    }

    /**
     * Sets the cell factory.
     *
     * @param value the cell factory, or {@code null} for the default
     */
    public final void setCellFactory(Callback<RXListView<T>, RXListCell<T>> value) {
        cellFactory.set(value);
    }

    // ==================== Converter ====================

    private final ObjectProperty<StringConverter<T>> converter =
            new SimpleObjectProperty<>(this, "converter");

    /**
     * Converter supplying the primary text of the built-in default cell. When
     * {@code null}, the default cell falls back to {@code item.toString()} (and
     * the empty string for a {@code null} item). A custom
     * {@link #cellFactoryProperty() cellFactory} renders its own content and may
     * ignore this property. The converter also supplies the text that first-letter
     * type-ahead matches, whatever the cells render; set it when {@code toString()}
     * is not the displayed text.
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

    private final ObjectProperty<MultipleSelectionModel<T>> selectionModel =
            new SimpleObjectProperty<>(this, "selectionModel", new RXIndexedSelectionModel<>(itemsProperty()));

    /**
     * The selection model. Defaults to a non-null {@link RXIndexedSelectionModel}
     * in single-selection mode; switch to multiple selection via
     * {@link #setSelectionMode(SelectionMode)} or
     * {@code getSelectionModel().setSelectionMode(...)}.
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

    // ==================== Selection Visual Mode ====================

    private final ObjectProperty<SelectionVisualMode> selectionVisualMode =
            new StyleableObjectProperty<>(DEFAULT_SELECTION_VISUAL_MODE) {
                @Override
                public CssMetaData<RXListView<?>, SelectionVisualMode> getCssMetaData() {
                    return StyleableProperties.SELECTION_VISUAL_MODE;
                }

                @Override
                public Object getBean() {
                    return RXListView.this;
                }

                @Override
                public String getName() {
                    return "selectionVisualMode";
                }
            };

    /**
     * The visual affordance used to express selection (the "how it looks" axis,
     * orthogonal to the cardinality on the selection model). {@code AUTO} (the
     * default) derives from the cardinality: single selection looks like
     * {@link SelectionVisualMode#ROW ROW}, multiple like
     * {@link SelectionVisualMode#CHECKBOX CHECKBOX}. A {@code null} value is
     * treated as {@code AUTO}. The mode changes only the look: switching it keeps
     * the selection and what a click does. Styleable via
     * {@code -rx-selection-visual-mode} ({@code auto}, {@code row}, {@code checkmark}
     * or {@code checkbox}), so a stylesheet can also change the lists inside another
     * control.
     *
     * @return the selection-visual-mode property
     */
    public final ObjectProperty<SelectionVisualMode> selectionVisualModeProperty() {
        return selectionVisualMode;
    }

    /**
     * Returns the selection visual mode.
     *
     * @return the selection visual mode, possibly {@code null}
     */
    public final SelectionVisualMode getSelectionVisualMode() {
        return selectionVisualMode.get();
    }

    /**
     * Sets the selection visual mode.
     *
     * @param value the selection visual mode, or {@code null} for {@code AUTO}
     */
    public final void setSelectionVisualMode(SelectionVisualMode value) {
        selectionVisualMode.set(value);
    }

    // ==================== Fixed Cell Size ====================

    private final DoubleProperty fixedCellSize = new StyleableDoubleProperty(DEFAULT_FIXED_CELL_SIZE) {
        @Override
        public CssMetaData<RXListView<?>, Number> getCssMetaData() {
            return StyleableProperties.FIXED_CELL_SIZE;
        }

        @Override
        public Object getBean() {
            return RXListView.this;
        }

        @Override
        public String getName() {
            return "fixedCellSize";
        }
    };

    /**
     * Fixed height of every row, in pixels (the cell fills it). A positive, finite
     * value enables the uniform fixed-height fast path. A non-positive or non-finite
     * value (for example {@link javafx.scene.layout.Region#USE_COMPUTED_SIZE}) instead
     * enables variable-height mode, where each row is sized to its content's preferred
     * height — matching the {@code <= 0} sentinel of {@link javafx.scene.control.ListView}.
     * In that mode unmeasured rows are sized from {@link #estimatedCellSizeProperty()
     * estimatedCellSize} until they scroll into view and are measured. A row whose
     * content grows after it is shown (an image that finishes loading) is measured
     * again only when the list next fills that area, for example after a scroll; until
     * then it keeps the height it was measured at. For such content, use a fixed row
     * height, or give the cell a placeholder of the final height while it loads.
     * Styleable via {@code -fx-fixed-cell-size}, the same CSS property as on
     * {@link javafx.scene.control.ListView}.
     *
     * @return the fixed-cell-size property
     */
    public final DoubleProperty fixedCellSizeProperty() {
        return fixedCellSize;
    }

    /**
     * Returns the fixed row height.
     *
     * @return the fixed row height
     */
    public final double getFixedCellSize() {
        return fixedCellSize.get();
    }

    /**
     * Sets the fixed row height.
     *
     * @param value the fixed row height
     */
    public final void setFixedCellSize(double value) {
        fixedCellSize.set(value);
    }

    // ==================== Estimated Cell Size ====================

    private final DoubleProperty estimatedCellSize =
            new SimpleDoubleProperty(this, "estimatedCellSize", DEFAULT_ESTIMATED_CELL_SIZE);

    /**
     * Provisional height of a not-yet-measured row in variable-height mode (when
     * {@link #fixedCellSizeProperty() fixedCellSize} is non-positive). It seeds the
     * total content height and the scroll bar before the rows scroll into view and are
     * measured, so a value close to the typical row height keeps the scroll thumb
     * steady; it has no effect on the fixed-height fast path. A non-positive or
     * non-finite value is accepted and resolved to {@link #DEFAULT_ESTIMATED_CELL_SIZE}
     * at layout time.
     *
     * @return the estimated-cell-size property
     */
    public final DoubleProperty estimatedCellSizeProperty() {
        return estimatedCellSize;
    }

    /**
     * Returns the estimated row height used for unmeasured rows in variable-height mode.
     *
     * @return the estimated row height
     */
    public final double getEstimatedCellSize() {
        return estimatedCellSize.get();
    }

    /**
     * Sets the estimated row height used for unmeasured rows in variable-height mode.
     *
     * @param value the estimated row height
     */
    public final void setEstimatedCellSize(double value) {
        estimatedCellSize.set(value);
    }

    // ==================== Smooth Scrolling ====================

    private final BooleanProperty smoothScrolling = new StyleableBooleanProperty(DEFAULT_SMOOTH_SCROLLING) {
        @Override
        public CssMetaData<RXListView<?>, Boolean> getCssMetaData() {
            return StyleableProperties.SMOOTH_SCROLLING;
        }

        @Override
        public Object getBean() {
            return RXListView.this;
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
     * can also turn it off for the lists inside other controls, for example to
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
                public CssMetaData<RXListView<?>, RXSmoothScrollMode> getCssMetaData() {
                    return StyleableProperties.SMOOTH_SCROLL_MODE;
                }

                @Override
                public Object getBean() {
                    return RXListView.this;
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
                public CssMetaData<RXListView<?>, Number> getCssMetaData() {
                    return StyleableProperties.WHEEL_MULTIPLIER;
                }

                @Override
                public Object getBean() {
                    return RXListView.this;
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

    private ObjectProperty<EventHandler<RXListViewActionEvent<T>>> onAction;

    /**
     * Handler invoked when an item is activated — by pressing {@code Enter} on the
     * focused row or double-clicking it.
     *
     * @return the on-action property
     */
    public final ObjectProperty<EventHandler<RXListViewActionEvent<T>>> onActionProperty() {
        if (onAction == null) {
            onAction = new ObjectPropertyBase<>() {
                @Override
                protected void invalidated() {
                    setEventHandler(RXListViewActionEvent.actionType(), get());
                }

                @Override
                public Object getBean() {
                    return RXListView.this;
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
    public final EventHandler<RXListViewActionEvent<T>> getOnAction() {
        return onAction == null ? null : onAction.get();
    }

    /**
     * Sets the activation handler.
     *
     * @param value the activation handler, or {@code null} for none
     */
    public final void setOnAction(EventHandler<RXListViewActionEvent<T>> value) {
        onActionProperty().set(value);
    }

    // ==================== Sections ====================

    private final ObjectProperty<Callback<T, Object>> sectionKeyFactory =
            new SimpleObjectProperty<>(this, "sectionKeyFactory") {
                // A bound factory invalidates whenever its binding does, even when it
                // re-evaluates to the same instance; only a different factory clears.
                private Callback<T, Object> lastFactory;

                @Override
                protected void invalidated() {
                    Callback<T, Object> factory = get();
                    if (factory != lastFactory) {
                        lastFactory = factory;
                        // The recorded keys belong to the old factory's key space.
                        collapsedSectionKeys.clear();
                    }
                    recomputeSections();
                }
            };

    /**
     * Groups adjacent items that map to the same key into sections, deriving the
     * read-only {@link #sectionsProperty() sections} and enabling section headers.
     * When {@code null} (the default) the view is flat. The items are not
     * reordered, so two non-adjacent runs of the same key form two sections —
     * pass a {@code SortedList} to aggregate scattered keys. Changing the factory
     * clears {@link #getCollapsedSectionKeys() collapsedSectionKeys}, because the
     * recorded keys belong to the old factory; set the factory first, then the
     * collapsed state.
     *
     * @return the section-key-factory property
     */
    public final ObjectProperty<Callback<T, Object>> sectionKeyFactoryProperty() {
        return sectionKeyFactory;
    }

    /**
     * Returns the section key factory.
     *
     * @return the section key factory, or {@code null} for a flat view
     */
    public final Callback<T, Object> getSectionKeyFactory() {
        return sectionKeyFactory.get();
    }

    /**
     * Sets the section key factory.
     *
     * @param value the section key factory, or {@code null} for a flat view
     */
    public final void setSectionKeyFactory(Callback<T, Object> value) {
        sectionKeyFactory.set(value);
    }

    private final ObjectProperty<Callback<RXListView<T>, RXListSectionHeaderCell>> sectionHeaderFactory =
            new SimpleObjectProperty<>(this, "sectionHeaderFactory");

    /**
     * Factory that creates the section-header cells. When {@code null}, the view
     * uses a default factory that renders the section key as text. With
     * {@link #collapsibleSectionsProperty() collapsibleSections} a press anywhere on
     * a header toggles its section; interactive nodes placed in a custom header keep
     * their own presses as long as they consume them, which the standard controls
     * ({@code Button}, {@code CheckBox}, text inputs, ...) do.
     *
     * @return the section-header-factory property
     */
    public final ObjectProperty<Callback<RXListView<T>, RXListSectionHeaderCell>> sectionHeaderFactoryProperty() {
        return sectionHeaderFactory;
    }

    /**
     * Returns the section header factory.
     *
     * @return the section header factory, or {@code null} for the default
     */
    public final Callback<RXListView<T>, RXListSectionHeaderCell> getSectionHeaderFactory() {
        return sectionHeaderFactory.get();
    }

    /**
     * Sets the section header factory.
     *
     * @param value the section header factory, or {@code null} for the default
     */
    public final void setSectionHeaderFactory(Callback<RXListView<T>, RXListSectionHeaderCell> value) {
        sectionHeaderFactory.set(value);
    }

    private final BooleanProperty sectionHeadersVisible =
            new SimpleBooleanProperty(this, "sectionHeadersVisible", DEFAULT_SECTION_HEADERS_VISIBLE);

    /**
     * Whether section-header rows are rendered. Combined with the
     * {@link #sectionKeyFactoryProperty() sectionKeyFactory}: with no factory the
     * view is flat (no headers); with a factory and {@code true} (the default)
     * headers are rendered; with a factory and {@code false} sections are still
     * computed (so {@link #scrollToSection(Object) scrollToSection} and
     * {@link #visibleSectionProperty() visibleSection} work) but no header rows
     * appear.
     *
     * @return the section-headers-visible property
     */
    public final BooleanProperty sectionHeadersVisibleProperty() {
        return sectionHeadersVisible;
    }

    /**
     * Returns whether section headers are rendered.
     *
     * @return {@code true} if section headers are rendered
     */
    public final boolean isSectionHeadersVisible() {
        return sectionHeadersVisible.get();
    }

    /**
     * Sets whether section headers are rendered.
     *
     * @param value {@code true} to render section headers
     */
    public final void setSectionHeadersVisible(boolean value) {
        sectionHeadersVisible.set(value);
    }

    private final DoubleProperty sectionHeaderHeight = new StyleableDoubleProperty(DEFAULT_SECTION_HEADER_HEIGHT) {
        @Override
        public CssMetaData<RXListView<?>, Number> getCssMetaData() {
            return StyleableProperties.SECTION_HEADER_HEIGHT;
        }

        @Override
        public Object getBean() {
            return RXListView.this;
        }

        @Override
        public String getName() {
            return "sectionHeaderHeight";
        }
    };

    /**
     * Fixed height of every section-header row, in pixels. A non-positive or
     * non-finite value is accepted and resolved to
     * {@link #DEFAULT_SECTION_HEADER_HEIGHT} at layout time. Styleable via
     * {@code -rx-section-header-height}, matching {@link RXTileView}.
     *
     * @return the section-header-height property
     */
    public final DoubleProperty sectionHeaderHeightProperty() {
        return sectionHeaderHeight;
    }

    /**
     * Returns the section-header row height.
     *
     * @return the section-header row height
     */
    public final double getSectionHeaderHeight() {
        return sectionHeaderHeight.get();
    }

    /**
     * Sets the section-header row height.
     *
     * @param value the section-header row height
     */
    public final void setSectionHeaderHeight(double value) {
        sectionHeaderHeight.set(value);
    }

    private final DoubleProperty sectionSpacing = new StyleableDoubleProperty(DEFAULT_SECTION_SPACING) {
        @Override
        public CssMetaData<RXListView<?>, Number> getCssMetaData() {
            return StyleableProperties.SECTION_SPACING;
        }

        @Override
        public Object getBean() {
            return RXListView.this;
        }

        @Override
        public String getName() {
            return "sectionSpacing";
        }
    };

    /**
     * Extra blank space inserted before each section after the first, in pixels. A
     * non-positive or non-finite value is treated as zero at layout time. It only
     * has a visible effect with two or more sections. Styleable via
     * {@code -rx-section-spacing}.
     *
     * @return the section-spacing property
     */
    public final DoubleProperty sectionSpacingProperty() {
        return sectionSpacing;
    }

    /**
     * Returns the inter-section spacing.
     *
     * @return the inter-section spacing
     */
    public final double getSectionSpacing() {
        return sectionSpacing.get();
    }

    /**
     * Sets the inter-section spacing.
     *
     * @param value the inter-section spacing
     */
    public final void setSectionSpacing(double value) {
        sectionSpacing.set(value);
    }

    private final BooleanProperty stickySectionHeader = new StyleableBooleanProperty(DEFAULT_STICKY_SECTION_HEADER) {
        @Override
        public CssMetaData<RXListView<?>, Boolean> getCssMetaData() {
            return StyleableProperties.STICKY_SECTION_HEADER;
        }

        @Override
        public Object getBean() {
            return RXListView.this;
        }

        @Override
        public String getName() {
            return "stickySectionHeader";
        }
    };

    /**
     * Whether the current section's header pins to the top of the viewport as its
     * items scroll under it, handing off to the next header as that section rises
     * into view. On by default, like the whole view family. Only has an effect
     * when sections are grouped and {@link #sectionHeadersVisibleProperty()
     * sectionHeadersVisible} is {@code true}. Styleable via
     * {@code -rx-sticky-section-header}.
     *
     * @return the sticky-section-header property
     */
    public final BooleanProperty stickySectionHeaderProperty() {
        return stickySectionHeader;
    }

    /**
     * Returns whether the section header is sticky.
     *
     * @return {@code true} if the section header pins to the top
     */
    public final boolean isStickySectionHeader() {
        return stickySectionHeader.get();
    }

    /**
     * Sets whether the section header is sticky.
     *
     * @param value {@code true} to pin the current section's header to the top
     */
    public final void setStickySectionHeader(boolean value) {
        stickySectionHeader.set(value);
    }

    private final ObservableList<RXListSection> sectionsBacking = FXCollections.observableArrayList();

    private final ReadOnlyListWrapper<RXListSection> sections = new ReadOnlyListWrapper<>(
            this, "sections", FXCollections.unmodifiableObservableList(sectionsBacking));

    /**
     * The sections derived from the items and the
     * {@link #sectionKeyFactoryProperty() sectionKeyFactory}, in item order. Empty
     * when the view is flat. Every section has at least one item.
     *
     * @return the read-only sections property
     */
    public final ReadOnlyListProperty<RXListSection> sectionsProperty() {
        return sections.getReadOnlyProperty();
    }

    /**
     * Returns the derived sections.
     *
     * @return the sections, never {@code null}
     */
    public final ObservableList<RXListSection> getSections() {
        return sections.get();
    }

    // Adjacent items mapping to the same key (by equals) form one section; a
    // non-adjacent run of the same key yields a second section. With no factory (or
    // no items) the view is flat and the section list is empty.
    private void recomputeSections() {
        Callback<T, Object> factory = getSectionKeyFactory();
        ObservableList<T> list = getItems();
        if (factory == null || list == null || list.isEmpty()) {
            if (!sectionsBacking.isEmpty()) {
                sectionsBacking.clear();
            }
            return;
        }
        List<RXListSection> built = new ArrayList<>();
        int size = list.size();
        int runStart = 0;
        Object runKey = factory.call(list.get(0));
        int sectionIndex = 0;
        for (int i = 1; i < size; i++) {
            Object key = factory.call(list.get(i));
            if (!Objects.equals(key, runKey)) {
                built.add(new RXListSection(runKey, sectionIndex++, runStart, i - runStart));
                runStart = i;
                runKey = key;
            }
        }
        built.add(new RXListSection(runKey, sectionIndex, runStart, size - runStart));
        sectionsBacking.setAll(built);
    }

    private final ReadOnlyObjectWrapper<RXListSection> visibleSection =
            new ReadOnlyObjectWrapper<>(this, "visibleSection");

    /**
     * The section at the top of the viewport, or {@code null} when the view is flat
     * or empty. Refreshed after each layout pass.
     *
     * @return the read-only visible-section property
     */
    public final ReadOnlyObjectProperty<RXListSection> visibleSectionProperty() {
        return visibleSection.getReadOnlyProperty();
    }

    /**
     * Returns the section at the top of the viewport.
     *
     * @return the visible section, or {@code null}
     */
    public final RXListSection getVisibleSection() {
        return visibleSection.get();
    }

    private void setVisibleSection(RXListSection value) {
        visibleSection.set(value);
    }

    // ==================== Collapsible Sections ====================

    private final BooleanProperty collapsibleSections =
            new SimpleBooleanProperty(this, "collapsibleSections", DEFAULT_COLLAPSIBLE_SECTIONS);

    /**
     * Whether section headers act as expand / collapse toggles. Off by default. While
     * on — and while the view is grouped with {@link #sectionHeadersVisibleProperty()
     * sectionHeadersVisible} {@code true} — a section whose key is in
     * {@link #getCollapsedSectionKeys() collapsedSectionKeys} shows only its header
     * row; its items stay in the items list and in the selection model, they just
     * get no row. A press on a header (in-flow or sticky) toggles its section, and
     * the keyboard cursor can rest on header rows (see the class description); a
     * collapsing section that holds the cursor hands it to its header. Turning this
     * off (or hiding the headers) lays every section out expanded without forgetting
     * the recorded state, which applies again once both are back on. Not styleable:
     * it decides which items are visible and how the keyboard moves, which a theme
     * must not change.
     *
     * @return the collapsible-sections property
     */
    public final BooleanProperty collapsibleSectionsProperty() {
        return collapsibleSections;
    }

    /**
     * Returns whether section headers act as expand / collapse toggles.
     *
     * @return {@code true} if sections are collapsible
     */
    public final boolean isCollapsibleSections() {
        return collapsibleSections.get();
    }

    /**
     * Sets whether section headers act as expand / collapse toggles.
     *
     * @param value {@code true} to make sections collapsible
     */
    public final void setCollapsibleSections(boolean value) {
        collapsibleSections.set(value);
    }

    private final ObservableSet<Object> collapsedSectionKeys = FXCollections.observableSet(new HashSet<>());

    /**
     * The keys of the collapsed sections — the single source of the collapsed state,
     * kept by key so it survives filtering, sorting and item changes. A key absent
     * from the set is expanded, so a section with a new key starts expanded; a key
     * that leaves the items keeps its entry and is collapsed again when it returns.
     * All sections with an equal key (by {@code equals}, including the {@code null}
     * key) share one state, so non-adjacent runs of the same key collapse together.
     * Keys therefore need a stable {@code equals} / {@code hashCode}, like map keys.
     *
     * <p>The set is modifiable (add a key to collapse, remove it to expand, save and
     * restore it as a whole) and is recorded whether or not
     * {@link #collapsibleSectionsProperty() collapsibleSections} is on; it only
     * affects the layout while that is on and headers are shown. It is cleared when
     * the {@link #sectionKeyFactoryProperty() sectionKeyFactory} changes.
     *
     * @return the modifiable set of collapsed section keys, never {@code null}
     */
    public final ObservableSet<Object> getCollapsedSectionKeys() {
        return collapsedSectionKeys;
    }

    /**
     * Returns whether the sections with the given key are recorded as expanded, that
     * is, whether the key is absent from {@link #getCollapsedSectionKeys()}. This is
     * the recorded state; the layout only collapses a section while
     * {@link #collapsibleSectionsProperty() collapsibleSections} is on and headers
     * are shown.
     *
     * @param sectionKey the section key, possibly {@code null}
     * @return {@code true} unless the key is recorded as collapsed
     */
    public final boolean isSectionExpanded(Object sectionKey) {
        return !collapsedSectionKeys.contains(sectionKey);
    }

    /**
     * Expands or collapses the sections with the given key by removing it from or
     * adding it to {@link #getCollapsedSectionKeys()}. Recorded even while
     * {@link #collapsibleSectionsProperty() collapsibleSections} is off.
     *
     * @param sectionKey the section key, possibly {@code null}
     * @param expanded   {@code true} to expand, {@code false} to collapse
     */
    public final void setSectionExpanded(Object sectionKey, boolean expanded) {
        if (expanded) {
            collapsedSectionKeys.remove(sectionKey);
        } else {
            collapsedSectionKeys.add(sectionKey);
        }
    }

    /**
     * Expands every section by clearing {@link #getCollapsedSectionKeys()} —
     * including the keys of sections that are currently filtered out, so they come
     * back expanded too.
     */
    public final void expandAllSections() {
        collapsedSectionKeys.clear();
    }

    /**
     * Collapses every current section by adding the key of each section in
     * {@link #getSections()} to {@link #getCollapsedSectionKeys()}. Keys that are not
     * present now cannot be known, so a section that appears later starts expanded.
     */
    public final void collapseAllSections() {
        List<Object> keys = new ArrayList<>(getSections().size());
        for (RXListSection section : getSections()) {
            keys.add(section.key());
        }
        collapsedSectionKeys.addAll(keys);
    }

    // ==================== Focused Index (read-only) ====================

    private final ReadOnlyIntegerWrapper focusedIndex = new ReadOnlyIntegerWrapper(this, "focusedIndex", -1);

    /**
     * The index of the item holding the keyboard focus cursor (the row the arrow
     * keys move and {@code Enter} activates), or {@code -1} when none — including
     * while the cursor rests on a section header, which collapsible sections allow
     * (see {@link #collapsibleSectionsProperty()}). The cursor is skin-driven and
     * read-only here; it resets when the skin is replaced.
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

    // ==================== Row Count (read-only) ====================

    private final ReadOnlyIntegerWrapper rowCount = new ReadOnlyIntegerWrapper(this, "rowCount", 0);

    /**
     * The number of visual rows laid out by the most recent layout: one row per
     * shown item plus, when grouping with headers shown, one row per section header
     * — the same metric as {@link RXTileView#rowCountProperty()}. The items of a
     * collapsed section (see {@link #collapsibleSectionsProperty()}) get no row and
     * are not counted. For a flat list it equals the item count.
     *
     * @return the read-only row-count property
     */
    public final ReadOnlyIntegerProperty rowCountProperty() {
        return rowCount.getReadOnlyProperty();
    }

    /**
     * Returns the number of visual rows resolved by the most recent layout.
     *
     * @return the row count
     */
    public final int getRowCount() {
        return rowCount.get();
    }

    private void setRowCount(int value) {
        rowCount.set(value);
    }

    // ==================== Visible Range (read-only) ====================

    private final ReadOnlyObjectWrapper<VisibleRange> visibleRange =
            new ReadOnlyObjectWrapper<>(this, "visibleRange", VisibleRange.EMPTY);

    /**
     * The item / row range currently realized in the viewport, refreshed when the
     * realized range changes. Immutable snapshots keep listeners from seeing torn
     * reads. With collapsed sections the item bounds may enclose hidden items; see
     * {@link VisibleRange} for what each field counts.
     *
     * @return the read-only visible-range property
     */
    public final ReadOnlyObjectProperty<VisibleRange> visibleRangeProperty() {
        return visibleRange.getReadOnlyProperty();
    }

    /**
     * Returns the current visible range.
     *
     * @return the visible range, never {@code null}
     */
    public final VisibleRange getVisibleRange() {
        return visibleRange.get();
    }

    private void setVisibleRange(VisibleRange value) {
        visibleRange.set(value);
    }

    // ==================== Scrolling ====================

    private boolean pendingScroll;
    // >= 0 : scroll the row at this index per pendingScrollAlignment.
    // -1   : relative scroll by pendingScrollDelta pixels.
    private int pendingScrollIndex = -1;
    // >= 0 : the pending request targets this section (takes priority over the index).
    private int pendingScrollSectionIndex = -1;
    private double pendingScrollDelta;
    private RXScrollAlignment pendingScrollAlignment = RXScrollAlignment.NEAREST;

    /**
     * Scrolls the minimum distance needed to make the item at {@code index}
     * visible ({@link RXScrollAlignment#NEAREST}); does nothing if it is already
     * fully visible. Pass {@link RXScrollAlignment#START} to pin the row to the top.
     * An item hidden in a collapsed section is revealed by expanding its section
     * first (see {@link #scrollTo(int, RXScrollAlignment)}).
     *
     * @param index the item index; out-of-range values are clamped during layout
     */
    public final void scrollTo(int index) {
        scrollTo(index, RXScrollAlignment.NEAREST);
    }

    /**
     * Scrolls so the item at {@code index} is visible with the given alignment.
     * The request is applied on the next layout pass. In variable-height mode
     * (see {@link #fixedCellSizeProperty() fixedCellSize}) a target far outside the
     * current window is positioned from provisional row heights (estimated, or measured
     * at a previous width) and refined as the surrounding rows are measured, so
     * {@code CENTER} / {@code END} may land approximately until then.
     *
     * <p>When the item is hidden in a collapsed section (see
     * {@link #collapsibleSectionsProperty()}), its section key is expanded right away
     * so the item gets a row to scroll to. Selecting an item does not expand anything,
     * and neither does the keyboard: it never moves onto a hidden item.
     *
     * @param index     the item index; out-of-range values are clamped during layout
     * @param alignment where the target row should land; {@code null} is treated
     *                  as {@link RXScrollAlignment#NEAREST}, matching the
     *                  single-argument overload
     */
    public final void scrollTo(int index, RXScrollAlignment alignment) {
        revealItem(index);
        pendingScroll = true;
        // Clamp negatives at entry: -1 is the relative-delta sentinel, not a target.
        pendingScrollIndex = Math.max(0, index);
        pendingScrollSectionIndex = -1;
        pendingScrollDelta = 0.0;
        pendingScrollAlignment = alignment == null ? RXScrollAlignment.NEAREST : alignment;
        requestLayout();
    }

    /**
     * Scrolls the minimum distance needed to make the given item visible
     * ({@link RXScrollAlignment#NEAREST}). Does nothing if the item is not in the
     * list or already fully visible. An item hidden in a collapsed section is
     * revealed by expanding its section first.
     *
     * @param item the item to scroll to
     */
    public final void scrollTo(T item) {
        scrollTo(item, RXScrollAlignment.NEAREST);
    }

    /**
     * Scrolls so the given item is visible with the given alignment. Does nothing
     * if the item is not in the list (matched by {@code equals}; the first match
     * is used). An item hidden in a collapsed section is revealed by expanding its
     * section first.
     *
     * @param item      the item to scroll to
     * @param alignment where the target row should land; {@code null} is treated
     *                  as {@link RXScrollAlignment#NEAREST}, matching the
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
     * Scrolls so the first section with the given key is visible
     * ({@link RXScrollAlignment#START}). Does nothing if no section matches or the
     * view is flat. A collapsed section is not expanded — its header is the
     * target, and it is always shown.
     *
     * @param sectionKey the section key to scroll to, matched by
     *                   {@link Objects#equals(Object, Object)}
     */
    public final void scrollToSection(Object sectionKey) {
        scrollToSection(sectionKey, RXScrollAlignment.START);
    }

    /**
     * Scrolls so the first section with the given key is visible with the given
     * alignment. Does nothing if no section matches or the view is flat.
     *
     * @param sectionKey the section key to scroll to, matched by
     *                   {@link Objects#equals(Object, Object)}
     * @param alignment  where the target should land; {@code null} is treated as
     *                   {@link RXScrollAlignment#START}
     */
    public final void scrollToSection(Object sectionKey, RXScrollAlignment alignment) {
        for (RXListSection section : getSections()) {
            if (Objects.equals(section.key(), sectionKey)) {
                requestSectionScroll(section, alignment);
                return;
            }
        }
    }

    /**
     * Scrolls so the section at the given index (handling duplicate keys) is
     * visible ({@link RXScrollAlignment#START}). Does nothing if the index is out of
     * range. A collapsed section is not expanded.
     *
     * @param sectionIndex the section index in {@link #getSections()}
     */
    public final void scrollToSectionIndex(int sectionIndex) {
        scrollToSectionIndex(sectionIndex, RXScrollAlignment.START);
    }

    /**
     * Scrolls so the section at the given index is visible with the given
     * alignment. Does nothing if the index is out of range.
     *
     * @param sectionIndex the section index in {@link #getSections()}
     * @param alignment    where the target should land; {@code null} is treated as
     *                     {@link RXScrollAlignment#START}
     */
    public final void scrollToSectionIndex(int sectionIndex, RXScrollAlignment alignment) {
        List<RXListSection> list = getSections();
        if (sectionIndex >= 0 && sectionIndex < list.size()) {
            requestSectionScroll(list.get(sectionIndex), alignment);
        }
    }

    // Expands the key of the section holding the (clamped) index when that section
    // is laid out collapsed, so the item has a row to scroll to.
    private void revealItem(int index) {
        ObservableList<T> list = getItems();
        List<RXListSection> all = getSections();
        if (!isCollapsibleSections() || !isSectionHeadersVisible() || all.isEmpty()
                || list == null || list.isEmpty() || collapsedSectionKeys.isEmpty()) {
            return;
        }
        int clamped = Math.max(0, Math.min(index, list.size() - 1));
        int lo = 0;
        int hi = all.size() - 1;
        int found = 0;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            if (all.get(mid).firstItemIndex() <= clamped) {
                found = mid;
                lo = mid + 1;
            } else {
                hi = mid - 1;
            }
        }
        setSectionExpanded(all.get(found).key(), true);
    }

    private void requestSectionScroll(RXListSection section, RXScrollAlignment alignment) {
        pendingScroll = true;
        pendingScrollIndex = section.firstItemIndex();
        pendingScrollSectionIndex = section.sectionIndex();
        pendingScrollDelta = 0.0;
        pendingScrollAlignment = alignment == null ? RXScrollAlignment.START : alignment;
        requestLayout();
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
        pendingScrollSectionIndex = -1;
        pendingScrollDelta += deltaY;
        requestLayout();
    }

    private void clearPendingScroll() {
        pendingScroll = false;
        pendingScrollIndex = -1;
        pendingScrollSectionIndex = -1;
        pendingScrollDelta = 0.0;
    }

    // ==================== CSS Metadata ====================

    private static class StyleableProperties {

        private static final CssMetaData<RXListView<?>, Number> FIXED_CELL_SIZE =
                new CssMetaData<>("-fx-fixed-cell-size", SizeConverter.getInstance(),
                        DEFAULT_FIXED_CELL_SIZE) {
                    @Override
                    public boolean isSettable(RXListView<?> node) {
                        return !node.fixedCellSize.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXListView<?> node) {
                        return (StyleableProperty<Number>) node.fixedCellSizeProperty();
                    }
                };

        private static final CssMetaData<RXListView<?>, Number> SECTION_HEADER_HEIGHT =
                new CssMetaData<>("-rx-section-header-height", SizeConverter.getInstance(),
                        DEFAULT_SECTION_HEADER_HEIGHT) {
                    @Override
                    public boolean isSettable(RXListView<?> node) {
                        return !node.sectionHeaderHeight.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXListView<?> node) {
                        return (StyleableProperty<Number>) node.sectionHeaderHeightProperty();
                    }
                };

        private static final CssMetaData<RXListView<?>, Number> SECTION_SPACING =
                new CssMetaData<>("-rx-section-spacing", SizeConverter.getInstance(),
                        DEFAULT_SECTION_SPACING) {
                    @Override
                    public boolean isSettable(RXListView<?> node) {
                        return !node.sectionSpacing.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXListView<?> node) {
                        return (StyleableProperty<Number>) node.sectionSpacingProperty();
                    }
                };

        private static final CssMetaData<RXListView<?>, Boolean> STICKY_SECTION_HEADER =
                new CssMetaData<>("-rx-sticky-section-header", BooleanConverter.getInstance(),
                        DEFAULT_STICKY_SECTION_HEADER) {
                    @Override
                    public boolean isSettable(RXListView<?> node) {
                        return !node.stickySectionHeader.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXListView<?> node) {
                        return (StyleableProperty<Boolean>) node.stickySectionHeaderProperty();
                    }
                };

        private static final CssMetaData<RXListView<?>, SelectionVisualMode> SELECTION_VISUAL_MODE =
                new CssMetaData<>("-rx-selection-visual-mode", new EnumConverter<>(SelectionVisualMode.class),
                        DEFAULT_SELECTION_VISUAL_MODE) {
                    @Override
                    public boolean isSettable(RXListView<?> node) {
                        return !node.selectionVisualMode.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<SelectionVisualMode> getStyleableProperty(RXListView<?> node) {
                        return (StyleableProperty<SelectionVisualMode>) node.selectionVisualModeProperty();
                    }
                };

        private static final CssMetaData<RXListView<?>, Boolean> SMOOTH_SCROLLING =
                new CssMetaData<>("-rx-smooth-scrolling", BooleanConverter.getInstance(),
                        DEFAULT_SMOOTH_SCROLLING) {
                    @Override
                    public boolean isSettable(RXListView<?> node) {
                        return !node.smoothScrolling.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXListView<?> node) {
                        return (StyleableProperty<Boolean>) node.smoothScrollingProperty();
                    }
                };

        private static final CssMetaData<RXListView<?>, RXSmoothScrollMode> SMOOTH_SCROLL_MODE =
                new CssMetaData<>("-rx-smooth-scroll-mode", new EnumConverter<>(RXSmoothScrollMode.class),
                        DEFAULT_SMOOTH_SCROLL_MODE) {
                    @Override
                    public boolean isSettable(RXListView<?> node) {
                        return !node.smoothScrollMode.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<RXSmoothScrollMode> getStyleableProperty(RXListView<?> node) {
                        return (StyleableProperty<RXSmoothScrollMode>) node.smoothScrollModeProperty();
                    }
                };

        private static final CssMetaData<RXListView<?>, Number> WHEEL_MULTIPLIER =
                new CssMetaData<>("-rx-wheel-multiplier", SizeConverter.getInstance(),
                        RXSmoothScrollOptions.DEFAULT_WHEEL_MULTIPLIER) {
                    @Override
                    public boolean isSettable(RXListView<?> node) {
                        return !node.wheelMultiplier.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXListView<?> node) {
                        return (StyleableProperty<Number>) node.wheelMultiplierProperty();
                    }
                };

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static {
            List<CssMetaData<? extends Styleable, ?>> styleables =
                    new ArrayList<>(Control.getClassCssMetaData());
            Collections.addAll(styleables, SELECTION_VISUAL_MODE, FIXED_CELL_SIZE, SECTION_HEADER_HEIGHT,
                    SECTION_SPACING, STICKY_SECTION_HEADER, SMOOTH_SCROLLING, SMOOTH_SCROLL_MODE,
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
