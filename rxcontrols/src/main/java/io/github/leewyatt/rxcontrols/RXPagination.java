package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.skins.RXPaginationSkin;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.CssMetaData;
import javafx.css.PseudoClass;
import javafx.css.Styleable;
import javafx.css.StyleableBooleanProperty;
import javafx.css.StyleableIntegerProperty;
import javafx.css.StyleableObjectProperty;
import javafx.css.StyleableProperty;
import javafx.css.converter.BooleanConverter;
import javafx.css.converter.EnumConverter;
import javafx.css.converter.SizeConverter;
import javafx.scene.control.Control;
import javafx.scene.control.Skin;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * A pagination bar: previous and next buttons around the pages, with an optional total, page
 * size selector and page jumper. The bar shows no content; a list or table shows the items of
 * the current page.
 *
 * <p>The paging state lives in a {@link RXPaginationModel}. The bar's {@code totalItems},
 * {@code pageSize}, {@code pageCount} and {@code currentPageIndex} properties are the model's
 * properties, so a single bar can be used without touching the model. Bars that show the same
 * pages, for example one above and one below a table, share one model:</p>
 * <pre>{@code
 * RXPaginationModel model = new RXPaginationModel();
 * RXPagination top = new RXPagination(model);
 * RXPagination bottom = new RXPagination(model);
 * bottom.setDisplayMode(RXPagination.DisplayMode.COMPACT_EDITABLE);
 * }</pre>
 *
 * <p>For a local list, bind {@code totalItems} to the list size and show the sublist of the
 * current page. For pages loaded from a server, an {@link RXPageLoader} watches the model and
 * loads the current page.</p>
 *
 * <p>{@link #displayModeProperty() displayMode} chooses between numbered page buttons and a
 * compact {@code 2 / 5} form, which can also be edited. Each part of the bar that is not shown
 * is not created, so a compact bar is as light as it looks. The bar does not switch modes on its
 * own when it gets narrow: its minimum width is reported to the parent, and an application that
 * needs a narrow bar sets the compact mode, in code or in CSS ({@code -rx-display-mode}).</p>
 *
 * <p>Texts are English by default and are not localized. Every text property and text factory
 * treats {@code null} as "use the default"; an empty text shows no text.</p>
 *
 * <p>In FXML the bar is built with its own model; bars that share a model are built in code.</p>
 */
public class RXPagination extends Control {

    // ==================== Nested types ====================

    /**
     * How the bar shows the pages.
     */
    public enum DisplayMode {
        /** Numbered page buttons, with gaps for the pages left out. */
        FULL,
        /** The current page and the page count as text: {@code 2 / 5}. */
        COMPACT,
        /** The current page in an input, followed by the page count: {@code [2] / 5}. */
        COMPACT_EDITABLE
    }

    /**
     * The items on the current page, for the total text.
     *
     * @param from  the one-based position of the first item on the page; 0 when there are no items
     * @param to    the one-based position of the last item on the page; 0 when there are no items
     * @param total the number of items in the whole result
     */
    public record ItemRange(int from, int to, int total) {
    }

    // ==================== Constants ====================

    private static final String DEFAULT_STYLE_CLASS = "rx-pagination";

    private static final PseudoClass FULL_PSEUDO_CLASS = PseudoClass.getPseudoClass("full");
    private static final PseudoClass COMPACT_PSEUDO_CLASS = PseudoClass.getPseudoClass("compact");
    private static final PseudoClass COMPACT_EDITABLE_PSEUDO_CLASS = PseudoClass.getPseudoClass("compact-editable");

    /** The display mode used when {@link #displayModeProperty() displayMode} is {@code null}. */
    public static final DisplayMode DEFAULT_DISPLAY_MODE = DisplayMode.FULL;

    private static final int DEFAULT_SIBLING_COUNT = 1;
    private static final int DEFAULT_BOUNDARY_COUNT = 1;

    /** The default accessible name of the previous button. */
    public static final String DEFAULT_PREVIOUS_BUTTON_TEXT = "Previous page";

    /** The default accessible name of the next button. */
    public static final String DEFAULT_NEXT_BUTTON_TEXT = "Next page";

    /** The default text around the jumper's input; {@code {0}} marks where the input goes. */
    public static final String DEFAULT_PAGE_JUMPER_TEXT = "Go to {0}";

    /** The default accessible name of a page input. */
    public static final String DEFAULT_PAGE_FIELD_ACCESSIBLE_TEXT = "Page";

    /** The default total text: {@code Total 1 item}, {@code Total 1,234 items}. */
    public static final Function<ItemRange, String> DEFAULT_TOTAL_TEXT_FACTORY =
            range -> range.total() == 1 ? "Total 1 item" : String.format("Total %,d items", range.total());

    /** The default text of a page size option: {@code 10 / page}. */
    public static final Function<Integer, String> DEFAULT_PAGE_SIZE_TEXT_FACTORY = size -> size + " / page";

    /** The default accessible name of a page: {@code Page 5}, for the one-based page number. */
    public static final Function<Integer, String> DEFAULT_PAGE_TEXT_FACTORY = page -> "Page " + page;

    // ==================== Constructors ====================

    private final RXPaginationModel model;

    /**
     * Creates a pagination bar with a model of its own.
     */
    public RXPagination() {
        this(new RXPaginationModel());
    }

    /**
     * Creates a pagination bar that shows the given model. Bars given the same model show the
     * same page, page size and total; each keeps its own display mode, parts and texts.
     *
     * @param model the paging state to show
     * @throws NullPointerException if {@code model} is {@code null}
     */
    public RXPagination(RXPaginationModel model) {
        this.model = Objects.requireNonNull(model, "model");
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        updateDisplayModePseudoClasses();
    }

    /**
     * Returns the paging state this bar shows.
     *
     * @return the model, never {@code null}
     */
    public final RXPaginationModel getModel() {
        return model;
    }

    /** {@inheritDoc} */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXPaginationSkin(this);
    }

    /** {@inheritDoc} */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }

    // ==================== Paging state ====================

    /**
     * The number of items in the whole result; the model's
     * {@link RXPaginationModel#totalItemsProperty() totalItems}.
     *
     * @return the total items property
     */
    public final IntegerProperty totalItemsProperty() {
        return model.totalItemsProperty();
    }

    /**
     * Returns the number of items in the whole result.
     *
     * @return the total number of items
     */
    public final int getTotalItems() {
        return model.getTotalItems();
    }

    /**
     * Sets the number of items in the whole result.
     *
     * @param value the total number of items, not negative
     */
    public final void setTotalItems(int value) {
        model.setTotalItems(value);
    }

    /**
     * The number of items on a page; the model's
     * {@link RXPaginationModel#pageSizeProperty() pageSize}.
     *
     * @return the page size property
     */
    public final IntegerProperty pageSizeProperty() {
        return model.pageSizeProperty();
    }

    /**
     * Returns the number of items on a page.
     *
     * @return the page size
     */
    public final int getPageSize() {
        return model.getPageSize();
    }

    /**
     * Sets the number of items on a page.
     *
     * @param value the page size, at least 1
     */
    public final void setPageSize(int value) {
        model.setPageSize(value);
    }

    /**
     * The number of pages; the model's {@link RXPaginationModel#pageCountProperty() pageCount}.
     *
     * @return the read-only page count property
     */
    public final ReadOnlyIntegerProperty pageCountProperty() {
        return model.pageCountProperty();
    }

    /**
     * Returns the number of pages.
     *
     * @return the page count, at least 1
     */
    public final int getPageCount() {
        return model.getPageCount();
    }

    /**
     * The zero-based current page; the model's
     * {@link RXPaginationModel#currentPageIndexProperty() currentPageIndex}. It supports only
     * bidirectional binding.
     *
     * @return the current page index property
     */
    public final IntegerProperty currentPageIndexProperty() {
        return model.currentPageIndexProperty();
    }

    /**
     * Returns the zero-based current page.
     *
     * @return the current page index
     */
    public final int getCurrentPageIndex() {
        return model.getCurrentPageIndex();
    }

    /**
     * Sets the zero-based current page.
     *
     * @param value the page index; clamped into {@code [0, pageCount - 1]}
     */
    public final void setCurrentPageIndex(int value) {
        model.setCurrentPageIndex(value);
    }

    // ==================== Display mode ====================

    private final ObjectProperty<DisplayMode> displayMode = new StyleableObjectProperty<>(DEFAULT_DISPLAY_MODE) {
        @Override
        protected void invalidated() {
            updateDisplayModePseudoClasses();
        }

        @Override
        public CssMetaData<? extends Styleable, DisplayMode> getCssMetaData() {
            return StyleableProperties.DISPLAY_MODE;
        }

        @Override
        public Object getBean() {
            return RXPagination.this;
        }

        @Override
        public String getName() {
            return "displayMode";
        }
    };

    /**
     * How the bar shows the pages. The initial value is {@link #DEFAULT_DISPLAY_MODE}, and
     * {@code null} counts as that default. The root carries one pseudo-class for the mode in
     * effect: {@code :full}, {@code :compact} or {@code :compact-editable}. Settable in CSS as
     * {@code -rx-display-mode}.
     *
     * <p>A page typed into the compact input but not yet committed is discarded when the mode
     * changes.</p>
     *
     * @return the display mode property
     */
    public final ObjectProperty<DisplayMode> displayModeProperty() {
        return displayMode;
    }

    /**
     * Returns how the bar shows the pages.
     *
     * @return the display mode, or {@code null}
     */
    public final DisplayMode getDisplayMode() {
        return displayMode.get();
    }

    /**
     * Sets how the bar shows the pages.
     *
     * @param value the display mode, or {@code null} for the default
     */
    public final void setDisplayMode(DisplayMode value) {
        displayMode.set(value);
    }

    private void updateDisplayModePseudoClasses() {
        DisplayMode mode = getDisplayMode() == null ? DEFAULT_DISPLAY_MODE : getDisplayMode();
        pseudoClassStateChanged(FULL_PSEUDO_CLASS, mode == DisplayMode.FULL);
        pseudoClassStateChanged(COMPACT_PSEUDO_CLASS, mode == DisplayMode.COMPACT);
        pseudoClassStateChanged(COMPACT_EDITABLE_PSEUDO_CLASS, mode == DisplayMode.COMPACT_EDITABLE);
    }

    // ==================== Sibling count ====================

    private final IntegerProperty siblingCount = new StyleableIntegerProperty(DEFAULT_SIBLING_COUNT) {
        @Override
        public CssMetaData<? extends Styleable, Number> getCssMetaData() {
            return StyleableProperties.SIBLING_COUNT;
        }

        @Override
        public Object getBean() {
            return RXPagination.this;
        }

        @Override
        public String getName() {
            return "siblingCount";
        }
    };

    /**
     * How many pages the full mode always shows on each side of the current page. The initial
     * value is {@code 1}; a negative value counts as {@code 0}. Settable in CSS as
     * {@code -rx-sibling-count}.
     *
     * @return the sibling count property
     */
    public final IntegerProperty siblingCountProperty() {
        return siblingCount;
    }

    /**
     * Returns how many pages are always shown on each side of the current page.
     *
     * @return the sibling count
     */
    public final int getSiblingCount() {
        return siblingCount.get();
    }

    /**
     * Sets how many pages are always shown on each side of the current page.
     *
     * @param value the sibling count
     */
    public final void setSiblingCount(int value) {
        siblingCount.set(value);
    }

    // ==================== Boundary count ====================

    private final IntegerProperty boundaryCount = new StyleableIntegerProperty(DEFAULT_BOUNDARY_COUNT) {
        @Override
        public CssMetaData<? extends Styleable, Number> getCssMetaData() {
            return StyleableProperties.BOUNDARY_COUNT;
        }

        @Override
        public Object getBean() {
            return RXPagination.this;
        }

        @Override
        public String getName() {
            return "boundaryCount";
        }
    };

    /**
     * How many pages the full mode always shows at the start and at the end. The initial value
     * is {@code 1}; a value below {@code 1} counts as {@code 1}. Settable in CSS as
     * {@code -rx-boundary-count}.
     *
     * @return the boundary count property
     */
    public final IntegerProperty boundaryCountProperty() {
        return boundaryCount;
    }

    /**
     * Returns how many pages are always shown at the start and at the end.
     *
     * @return the boundary count
     */
    public final int getBoundaryCount() {
        return boundaryCount.get();
    }

    /**
     * Sets how many pages are always shown at the start and at the end.
     *
     * @param value the boundary count
     */
    public final void setBoundaryCount(int value) {
        boundaryCount.set(value);
    }

    // ==================== Total visible ====================

    private final BooleanProperty totalVisible = new StyleableBooleanProperty(false) {
        @Override
        public CssMetaData<? extends Styleable, Boolean> getCssMetaData() {
            return StyleableProperties.TOTAL_VISIBLE;
        }

        @Override
        public Object getBean() {
            return RXPagination.this;
        }

        @Override
        public String getName() {
            return "totalVisible";
        }
    };

    /**
     * Whether the bar starts with the total, written by the
     * {@link #totalTextFactoryProperty() totalTextFactory}. The initial value is {@code false}.
     * Settable in CSS as {@code -rx-total-visible}.
     *
     * @return the total visible property
     */
    public final BooleanProperty totalVisibleProperty() {
        return totalVisible;
    }

    /**
     * Returns whether the total is shown.
     *
     * @return whether the total is shown
     */
    public final boolean isTotalVisible() {
        return totalVisible.get();
    }

    /**
     * Sets whether the total is shown.
     *
     * @param value whether the total is shown
     */
    public final void setTotalVisible(boolean value) {
        totalVisible.set(value);
    }

    // ==================== Page size selector visible ====================

    private final BooleanProperty pageSizeSelectorVisible = new StyleableBooleanProperty(false) {
        @Override
        public CssMetaData<? extends Styleable, Boolean> getCssMetaData() {
            return StyleableProperties.PAGE_SIZE_SELECTOR_VISIBLE;
        }

        @Override
        public Object getBean() {
            return RXPagination.this;
        }

        @Override
        public String getName() {
            return "pageSizeSelectorVisible";
        }
    };

    /**
     * Whether the bar shows a selector for the page size, with the
     * {@link #getPageSizeOptions() page size options}. The initial value is {@code false}.
     * Settable in CSS as {@code -rx-page-size-selector-visible}.
     *
     * @return the page size selector visible property
     */
    public final BooleanProperty pageSizeSelectorVisibleProperty() {
        return pageSizeSelectorVisible;
    }

    /**
     * Returns whether the page size selector is shown.
     *
     * @return whether the page size selector is shown
     */
    public final boolean isPageSizeSelectorVisible() {
        return pageSizeSelectorVisible.get();
    }

    /**
     * Sets whether the page size selector is shown.
     *
     * @param value whether the page size selector is shown
     */
    public final void setPageSizeSelectorVisible(boolean value) {
        pageSizeSelectorVisible.set(value);
    }

    // ==================== Page jumper visible ====================

    private final BooleanProperty pageJumperVisible = new StyleableBooleanProperty(false) {
        @Override
        public CssMetaData<? extends Styleable, Boolean> getCssMetaData() {
            return StyleableProperties.PAGE_JUMPER_VISIBLE;
        }

        @Override
        public Object getBean() {
            return RXPagination.this;
        }

        @Override
        public String getName() {
            return "pageJumperVisible";
        }
    };

    /**
     * Whether the bar ends with an input that goes to the page typed into it, labelled by the
     * {@link #pageJumperTextProperty() pageJumperText}. The initial value is {@code false}.
     * Settable in CSS as {@code -rx-page-jumper-visible}.
     *
     * @return the page jumper visible property
     */
    public final BooleanProperty pageJumperVisibleProperty() {
        return pageJumperVisible;
    }

    /**
     * Returns whether the page jumper is shown.
     *
     * @return whether the page jumper is shown
     */
    public final boolean isPageJumperVisible() {
        return pageJumperVisible.get();
    }

    /**
     * Sets whether the page jumper is shown.
     *
     * @param value whether the page jumper is shown
     */
    public final void setPageJumperVisible(boolean value) {
        pageJumperVisible.set(value);
    }

    // ==================== Page size options ====================

    private final ObservableList<Integer> pageSizeOptions = FXCollections.observableArrayList(10, 20, 50, 100);

    /**
     * Returns the page sizes the page size selector offers, initially 10, 20, 50 and 100. The
     * selector writes the chosen size to {@code pageSize}. A page size that is not in this list
     * is still shown as the selected one; the list is not changed.
     *
     * @return the page size options, modifiable
     */
    public final ObservableList<Integer> getPageSizeOptions() {
        return pageSizeOptions;
    }

    // ==================== Previous button text ====================

    private final StringProperty previousButtonText =
            new SimpleStringProperty(this, "previousButtonText", DEFAULT_PREVIOUS_BUTTON_TEXT);

    /**
     * The accessible name of the previous button, which shows only an arrow. The initial value
     * is {@link #DEFAULT_PREVIOUS_BUTTON_TEXT}; {@code null} and an empty text use that default,
     * since the button needs a name.
     *
     * @return the previous button text property
     */
    public final StringProperty previousButtonTextProperty() {
        return previousButtonText;
    }

    /**
     * Returns the accessible name of the previous button.
     *
     * @return the previous button text, or {@code null}
     */
    public final String getPreviousButtonText() {
        return previousButtonText.get();
    }

    /**
     * Sets the accessible name of the previous button.
     *
     * @param value the previous button text, or {@code null} for the default
     */
    public final void setPreviousButtonText(String value) {
        previousButtonText.set(value);
    }

    // ==================== Next button text ====================

    private final StringProperty nextButtonText =
            new SimpleStringProperty(this, "nextButtonText", DEFAULT_NEXT_BUTTON_TEXT);

    /**
     * The accessible name of the next button, which shows only an arrow. The initial value is
     * {@link #DEFAULT_NEXT_BUTTON_TEXT}; {@code null} and an empty text use that default, since
     * the button needs a name.
     *
     * @return the next button text property
     */
    public final StringProperty nextButtonTextProperty() {
        return nextButtonText;
    }

    /**
     * Returns the accessible name of the next button.
     *
     * @return the next button text, or {@code null}
     */
    public final String getNextButtonText() {
        return nextButtonText.get();
    }

    /**
     * Sets the accessible name of the next button.
     *
     * @param value the next button text, or {@code null} for the default
     */
    public final void setNextButtonText(String value) {
        nextButtonText.set(value);
    }

    // ==================== Page jumper text ====================

    private final StringProperty pageJumperText =
            new SimpleStringProperty(this, "pageJumperText", DEFAULT_PAGE_JUMPER_TEXT);

    /**
     * The text around the page jumper's input. {@code {0}} marks where the input goes: the text
     * before it is shown before the input and the text after it after the input, so each
     * language can place the input where it reads naturally ({@code "Go to {0}"},
     * {@code "跳至 {0} 页"}). Without {@code {0}} the whole text comes before the input. The
     * initial value is {@link #DEFAULT_PAGE_JUMPER_TEXT}; {@code null} uses that default, and an
     * empty text shows the input alone.
     *
     * @return the page jumper text property
     */
    public final StringProperty pageJumperTextProperty() {
        return pageJumperText;
    }

    /**
     * Returns the text around the page jumper's input.
     *
     * @return the page jumper text, or {@code null}
     */
    public final String getPageJumperText() {
        return pageJumperText.get();
    }

    /**
     * Sets the text around the page jumper's input.
     *
     * @param value the page jumper text, or {@code null} for the default
     */
    public final void setPageJumperText(String value) {
        pageJumperText.set(value);
    }

    // ==================== Page field accessible text ====================

    private final StringProperty pageFieldAccessibleText =
            new SimpleStringProperty(this, "pageFieldAccessibleText", DEFAULT_PAGE_FIELD_ACCESSIBLE_TEXT);

    /**
     * The accessible name of the inputs that take a page number, in the compact editable mode
     * and in the page jumper. The initial value is {@link #DEFAULT_PAGE_FIELD_ACCESSIBLE_TEXT};
     * {@code null} and an empty text use that default, since an input needs a name.
     *
     * @return the page field accessible text property
     */
    public final StringProperty pageFieldAccessibleTextProperty() {
        return pageFieldAccessibleText;
    }

    /**
     * Returns the accessible name of the page inputs.
     *
     * @return the page field accessible text, or {@code null}
     */
    public final String getPageFieldAccessibleText() {
        return pageFieldAccessibleText.get();
    }

    /**
     * Sets the accessible name of the page inputs.
     *
     * @param value the page field accessible text, or {@code null} for the default
     */
    public final void setPageFieldAccessibleText(String value) {
        pageFieldAccessibleText.set(value);
    }

    // ==================== Total text factory ====================

    private final ObjectProperty<Function<ItemRange, String>> totalTextFactory =
            new SimpleObjectProperty<>(this, "totalTextFactory", DEFAULT_TOTAL_TEXT_FACTORY);

    /**
     * Writes the total from the items on the current page, for example
     * {@code range -> range.from() + "–" + range.to() + " of " + range.total()}. The factory
     * decides plurals and number formats. The initial value is
     * {@link #DEFAULT_TOTAL_TEXT_FACTORY}; {@code null} uses that default.
     *
     * @return the total text factory property
     */
    public final ObjectProperty<Function<ItemRange, String>> totalTextFactoryProperty() {
        return totalTextFactory;
    }

    /**
     * Returns the factory that writes the total.
     *
     * @return the total text factory, or {@code null}
     */
    public final Function<ItemRange, String> getTotalTextFactory() {
        return totalTextFactory.get();
    }

    /**
     * Sets the factory that writes the total.
     *
     * @param value the total text factory, or {@code null} for the default
     */
    public final void setTotalTextFactory(Function<ItemRange, String> value) {
        totalTextFactory.set(value);
    }

    // ==================== Page size text factory ====================

    private final ObjectProperty<Function<Integer, String>> pageSizeTextFactory =
            new SimpleObjectProperty<>(this, "pageSizeTextFactory", DEFAULT_PAGE_SIZE_TEXT_FACTORY);

    /**
     * Writes the text of a page size option; the option itself stays the number. The initial
     * value is {@link #DEFAULT_PAGE_SIZE_TEXT_FACTORY}; {@code null} uses that default.
     *
     * @return the page size text factory property
     */
    public final ObjectProperty<Function<Integer, String>> pageSizeTextFactoryProperty() {
        return pageSizeTextFactory;
    }

    /**
     * Returns the factory that writes the page size options.
     *
     * @return the page size text factory, or {@code null}
     */
    public final Function<Integer, String> getPageSizeTextFactory() {
        return pageSizeTextFactory.get();
    }

    /**
     * Sets the factory that writes the page size options.
     *
     * @param value the page size text factory, or {@code null} for the default
     */
    public final void setPageSizeTextFactory(Function<Integer, String> value) {
        pageSizeTextFactory.set(value);
    }

    // ==================== Page text factory ====================

    private final ObjectProperty<Function<Integer, String>> pageTextFactory =
            new SimpleObjectProperty<>(this, "pageTextFactory", DEFAULT_PAGE_TEXT_FACTORY);

    /**
     * Writes the accessible name of a page from its one-based number, for the page buttons and
     * the compact page text. The buttons themselves show the plain number. The initial value is
     * {@link #DEFAULT_PAGE_TEXT_FACTORY}; {@code null} uses that default.
     *
     * @return the page text factory property
     */
    public final ObjectProperty<Function<Integer, String>> pageTextFactoryProperty() {
        return pageTextFactory;
    }

    /**
     * Returns the factory that writes the accessible name of a page.
     *
     * @return the page text factory, or {@code null}
     */
    public final Function<Integer, String> getPageTextFactory() {
        return pageTextFactory.get();
    }

    /**
     * Sets the factory that writes the accessible name of a page.
     *
     * @param value the page text factory, or {@code null} for the default
     */
    public final void setPageTextFactory(Function<Integer, String> value) {
        pageTextFactory.set(value);
    }

    // ==================== CSS Metadata ====================

    private static class StyleableProperties {

        private static final CssMetaData<RXPagination, DisplayMode> DISPLAY_MODE =
                new CssMetaData<>("-rx-display-mode",
                        new EnumConverter<>(DisplayMode.class), DEFAULT_DISPLAY_MODE) {
                    @Override
                    public boolean isSettable(RXPagination pagination) {
                        return !pagination.displayMode.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<DisplayMode> getStyleableProperty(RXPagination pagination) {
                        return (StyleableProperty<DisplayMode>) pagination.displayModeProperty();
                    }
                };

        private static final CssMetaData<RXPagination, Number> SIBLING_COUNT =
                new CssMetaData<>("-rx-sibling-count", SizeConverter.getInstance(), DEFAULT_SIBLING_COUNT) {
                    @Override
                    public boolean isSettable(RXPagination pagination) {
                        return !pagination.siblingCount.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXPagination pagination) {
                        return (StyleableProperty<Number>) pagination.siblingCountProperty();
                    }
                };

        private static final CssMetaData<RXPagination, Number> BOUNDARY_COUNT =
                new CssMetaData<>("-rx-boundary-count", SizeConverter.getInstance(), DEFAULT_BOUNDARY_COUNT) {
                    @Override
                    public boolean isSettable(RXPagination pagination) {
                        return !pagination.boundaryCount.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXPagination pagination) {
                        return (StyleableProperty<Number>) pagination.boundaryCountProperty();
                    }
                };

        private static final CssMetaData<RXPagination, Boolean> TOTAL_VISIBLE =
                new CssMetaData<>("-rx-total-visible", BooleanConverter.getInstance(), false) {
                    @Override
                    public boolean isSettable(RXPagination pagination) {
                        return !pagination.totalVisible.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXPagination pagination) {
                        return (StyleableProperty<Boolean>) pagination.totalVisibleProperty();
                    }
                };

        private static final CssMetaData<RXPagination, Boolean> PAGE_SIZE_SELECTOR_VISIBLE =
                new CssMetaData<>("-rx-page-size-selector-visible", BooleanConverter.getInstance(), false) {
                    @Override
                    public boolean isSettable(RXPagination pagination) {
                        return !pagination.pageSizeSelectorVisible.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXPagination pagination) {
                        return (StyleableProperty<Boolean>) pagination.pageSizeSelectorVisibleProperty();
                    }
                };

        private static final CssMetaData<RXPagination, Boolean> PAGE_JUMPER_VISIBLE =
                new CssMetaData<>("-rx-page-jumper-visible", BooleanConverter.getInstance(), false) {
                    @Override
                    public boolean isSettable(RXPagination pagination) {
                        return !pagination.pageJumperVisible.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXPagination pagination) {
                        return (StyleableProperty<Boolean>) pagination.pageJumperVisibleProperty();
                    }
                };

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static {
            List<CssMetaData<? extends Styleable, ?>> styleables = new ArrayList<>(Control.getClassCssMetaData());
            styleables.add(DISPLAY_MODE);
            styleables.add(SIBLING_COUNT);
            styleables.add(BOUNDARY_COUNT);
            styleables.add(TOTAL_VISIBLE);
            styleables.add(PAGE_SIZE_SELECTOR_VISIBLE);
            styleables.add(PAGE_JUMPER_VISIBLE);
            STYLEABLES = Collections.unmodifiableList(styleables);
        }
    }

    /**
     * Returns the CSS metadata of this class: the inherited {@link Control} metadata plus the
     * bar's own properties.
     *
     * @return the CSS metadata list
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
