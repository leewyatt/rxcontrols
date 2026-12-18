package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.skins.RXSelectBoxSkin;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.CssMetaData;
import javafx.css.Styleable;
import javafx.css.StyleableBooleanProperty;
import javafx.css.StyleableDoubleProperty;
import javafx.css.StyleableObjectProperty;
import javafx.css.StyleableProperty;
import javafx.css.converter.BooleanConverter;
import javafx.css.converter.PaintConverter;
import javafx.css.converter.SizeConverter;
import javafx.scene.Node;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.control.Control;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.Skin;
import javafx.scene.paint.Paint;
import javafx.util.Callback;
import javafx.util.StringConverter;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * A single- or multiple-selection, searchable, virtualized drop-down selector.
 *
 * <p>The control shows a summary of the current selection in a collapsible
 * display area; activating it opens an anchored popup that hosts a virtualized
 * {@link RXListView} (only visible rows are realized, so tens of thousands of
 * items stay cheap). A source-index bridge keeps the authoritative selection on
 * the unfiltered {@code items} while the popup list renders a filtered view, so
 * selecting or searching never loses picks. The authoritative selection lives in
 * an {@link RXIndexedSelectionModel} over {@link #itemsProperty() items}; the
 * popup list carries its own single-selection cursor for keyboard navigation.</p>
 *
 * <p>Selection cardinality is chosen by {@link #selectionModeProperty()}: in
 * {@link SelectionMode#SINGLE} the display shows the chosen item and picking
 * closes the popup (see {@link #hideOnSelectProperty()}); in
 * {@link SelectionMode#MULTIPLE} each row carries a checkbox, picking toggles the
 * item and the popup stays open. The default summary shows one item by name
 * or a count for several items. Use {@link #selectedItemsConverterProperty()}
 * to format any non-empty multiple selection.</p>
 *
 * <p>This is a select box, not an editable combo box: the optional search
 * field filters the visible items, it never commits free text as a value.</p>
 *
 * <p><b>Size.</b> As with a {@code ComboBox}, the box keeps to its preferred width: a
 * parent stretches it only once its maximum width is raised (for example to
 * {@code Double.MAX_VALUE}). The default preferred width is a fixed 150 pixels rather
 * than the summary's width, so the box keeps its width while the selection changes and
 * a summary that does not fit is cut short with an ellipsis; set a preferred width to
 * give it more room.</p>
 *
 * @param <T> the item type
 */
public class RXSelectBox<T> extends Control {

    private static final String DEFAULT_STYLE_CLASS = "rx-select-box";

    /** Default {@link #visibleRowCountProperty() visible row count} of the popup. */
    public static final int DEFAULT_VISIBLE_ROW_COUNT = 8;

    // ==================== Constructors ====================

    /**
     * Creates an empty select box in single-selection mode.
     */
    public RXSelectBox() {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        setFocusTraversable(true);
        setAccessibleRole(AccessibleRole.COMBO_BOX);
        // Align the authoritative model's cardinality with selectionMode up front; the
        // selectionMode / selectionModel invalidated() blocks keep them in step after.
        getSelectionModel().setSelectionMode(effectiveSelectionMode());
    }

    /**
     * Creates a select box over the given items in single-selection mode.
     *
     * @param items the items, or {@code null} for none
     */
    public RXSelectBox(ObservableList<T> items) {
        this();
        setItems(items);
    }

    /** {@inheritDoc} */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXSelectBoxSkin<>(this);
    }

    /** {@inheritDoc} */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }

    // ==================== Items ====================

    private final ObjectProperty<ObservableList<T>> items =
            new SimpleObjectProperty<>(this, "items", FXCollections.observableArrayList());

    /**
     * The items the user can select from. Never treated as {@code null} by the
     * skin (a {@code null} value renders as an empty list).
     *
     * <p>With the default model, removing options keeps the remaining selections.
     * If all selected options are removed, the selection becomes empty.
     * Replacing the list or replacing its entire contents with {@code setAll}
     * retains at most the lead item, if it is still present. To restore multiple
     * choices, save a copy of the selected items before the replacement and
     * call {@link #clearAndSelectItems(Collection)} afterwards.</p>
     *
     * @return the items property
     */
    public final ObjectProperty<ObservableList<T>> itemsProperty() {
        return items;
    }

    /**
     * Returns the items.
     *
     * @return the items, or {@code null}
     */
    public final ObservableList<T> getItems() {
        return items.get();
    }

    /**
     * Sets the items.
     *
     * @param value the items, or {@code null} for none
     */
    public final void setItems(ObservableList<T> value) {
        items.set(value);
    }

    // ==================== Selection Model ====================

    private final ObjectProperty<MultipleSelectionModel<T>> selectionModel =
            new SimpleObjectProperty<>(this, "selectionModel", new RXIndexedSelectionModel<>(itemsProperty(), false)) {
                @Override
                protected void invalidated() {
                    MultipleSelectionModel<T> model = get();
                    if (model != null) {
                        model.setSelectionMode(effectiveSelectionMode());
                    }
                }
            };

    /**
     * Resolves the effective selection mode, coercing a {@code null} mode to
     * {@link SelectionMode#SINGLE}. Shared by both one-way syncs into the model so
     * the model never stores {@code null}.
     */
    private SelectionMode effectiveSelectionMode() {
        SelectionMode mode = getSelectionMode();
        return mode == null ? SelectionMode.SINGLE : mode;
    }

    /**
     * The authoritative selection model over {@link #itemsProperty() items}
     * (source indices, not the filtered popup view). Defaults to a non-null
     * {@link RXIndexedSelectionModel} that leaves the selection empty when
     * the last selected option is removed. A replacement model controls its
     * own removal behavior. The selection mode is copied from
     * {@link #selectionModeProperty()} whenever either property changes. Set the mode
     * through {@code selectionModeProperty()}; changing the mode on the model directly
     * is not supported.
     *
     * @return the selection model property
     */
    public final ObjectProperty<MultipleSelectionModel<T>> selectionModelProperty() {
        return selectionModel;
    }

    /**
     * Returns the selection model.
     *
     * @return the selection model, or {@code null}
     */
    public final MultipleSelectionModel<T> getSelectionModel() {
        return selectionModel.get();
    }

    /**
     * Sets the selection model.
     *
     * @param value the selection model, or {@code null}
     */
    public final void setSelectionModel(MultipleSelectionModel<T> value) {
        selectionModel.set(value);
    }

    // ==================== Selection Mode ====================

    private final ObjectProperty<SelectionMode> selectionMode =
            new SimpleObjectProperty<>(this, "selectionMode", SelectionMode.SINGLE) {
                @Override
                protected void invalidated() {
                    MultipleSelectionModel<T> model = getSelectionModel();
                    if (model != null) {
                        model.setSelectionMode(effectiveSelectionMode());
                    }
                }
            };

    /**
     * Whether one or many items may be selected. Drives the popup indicator
     * (checkmark for single, checkbox for multiple) and the {@code :single} /
     * {@code :multiple} pseudo-classes. A {@code null} value is treated as
     * {@link SelectionMode#SINGLE} by the model. This property is the only source of
     * the mode: it is copied into the selection model, never read back from it.
     *
     * @return the selection mode property
     */
    public final ObjectProperty<SelectionMode> selectionModeProperty() {
        return selectionMode;
    }

    /**
     * Returns the selection mode.
     *
     * @return the selection mode
     */
    public final SelectionMode getSelectionMode() {
        return selectionMode.get();
    }

    /**
     * Sets the selection mode.
     *
     * @param value the selection mode
     */
    public final void setSelectionMode(SelectionMode value) {
        selectionMode.set(value);
    }

    // ==================== Prompt Text ====================

    private final StringProperty promptText = new SimpleStringProperty(this, "promptText");

    /**
     * The text shown in the display area when nothing is selected.
     *
     * @return the prompt text property
     */
    public final StringProperty promptTextProperty() {
        return promptText;
    }

    /**
     * Returns the prompt text.
     *
     * @return the prompt text, or {@code null}
     */
    public final String getPromptText() {
        return promptText.get();
    }

    /**
     * Sets the prompt text.
     *
     * @param value the prompt text, or {@code null}
     */
    public final void setPromptText(String value) {
        promptText.set(value);
    }

    // ==================== Graphic ====================

    private final ObjectProperty<Node> graphic = new SimpleObjectProperty<>(this, "graphic");

    /**
     * An optional graphic shown in the display area, before the selection
     * summary.
     *
     * @return the graphic property
     */
    public final ObjectProperty<Node> graphicProperty() {
        return graphic;
    }

    /**
     * Returns the graphic.
     *
     * @return the graphic, or {@code null}
     */
    public final Node getGraphic() {
        return graphic.get();
    }

    /**
     * Sets the graphic.
     *
     * @param value the graphic, or {@code null}
     */
    public final void setGraphic(Node value) {
        graphic.set(value);
    }

    // ==================== Converter ====================

    private final ObjectProperty<StringConverter<T>> converter = new SimpleObjectProperty<>(this, "converter");

    /**
     * Converts an item to text for the popup, the default search filter and
     * the default summary when one item is selected. When {@code null},
     * {@code item.toString()} is used. Only {@code toString} is used.
     * {@code fromString} is never called.
     *
     * @return the converter property
     */
    public final ObjectProperty<StringConverter<T>> converterProperty() {
        return converter;
    }

    /**
     * Returns the item converter.
     *
     * @return the converter, or {@code null}
     */
    public final StringConverter<T> getConverter() {
        return converter.get();
    }

    /**
     * Sets the item converter.
     *
     * @param value the converter, or {@code null}
     */
    public final void setConverter(StringConverter<T> value) {
        converter.set(value);
    }

    // ==================== Selected Items Converter ====================

    private final ObjectProperty<StringConverter<List<T>>> selectedItemsConverter =
            new SimpleObjectProperty<>(this, "selectedItemsConverter");

    /**
     * Formats every non-empty selection in {@link SelectionMode#MULTIPLE},
     * including a list of one item. An empty selection always shows
     * {@link #promptTextProperty() promptText}. Single-selection mode always
     * uses the item converter for the selected item.
     *
     * <p>When {@code null}, the default summary uses {@link #converterProperty()}
     * for one item and the localized count ({@code "N selected"}) for several.
     * Only {@code toString} is used. {@code fromString} is never called.</p>
     *
     * @return the selected-items converter property
     */
    public final ObjectProperty<StringConverter<List<T>>> selectedItemsConverterProperty() {
        return selectedItemsConverter;
    }

    /**
     * Returns the selected-items converter.
     *
     * @return the converter, or {@code null}
     */
    public final StringConverter<List<T>> getSelectedItemsConverter() {
        return selectedItemsConverter.get();
    }

    /**
     * Sets the selected-items converter.
     *
     * @param value the converter, or {@code null}
     */
    public final void setSelectedItemsConverter(StringConverter<List<T>> value) {
        selectedItemsConverter.set(value);
    }

    // ==================== Searchable ====================

    private final BooleanProperty searchable = new SimpleBooleanProperty(this, "searchable", true);

    /**
     * Whether a search field is shown at the top of the popup to filter items.
     * Drives the {@code :searchable} pseudo-class.
     *
     * @return the searchable property
     */
    public final BooleanProperty searchableProperty() {
        return searchable;
    }

    /**
     * Returns whether searching is enabled.
     *
     * @return whether searching is enabled
     */
    public final boolean isSearchable() {
        return searchable.get();
    }

    /**
     * Sets whether searching is enabled.
     *
     * @param value {@code true} to show the search field
     */
    public final void setSearchable(boolean value) {
        searchable.set(value);
    }

    // ==================== Search Text ====================

    private final StringProperty searchText = new SimpleStringProperty(this, "searchText", "");

    /**
     * The current search query. Empty (or blank) shows all items. Drives the
     * {@code :filtered} pseudo-class.
     *
     * @return the search text property
     */
    public final StringProperty searchTextProperty() {
        return searchText;
    }

    /**
     * Returns the search text.
     *
     * @return the search text (never {@code null} unless set so)
     */
    public final String getSearchText() {
        return searchText.get();
    }

    /**
     * Sets the search text.
     *
     * @param value the search text
     */
    public final void setSearchText(String value) {
        searchText.set(value);
    }

    // ==================== Search Prompt Text ====================

    private final StringProperty searchPromptText = new SimpleStringProperty(this, "searchPromptText");

    /**
     * The prompt text shown in the empty search field.
     *
     * @return the search prompt text property
     */
    public final StringProperty searchPromptTextProperty() {
        return searchPromptText;
    }

    /**
     * Returns the search prompt text.
     *
     * @return the search prompt text, or {@code null}
     */
    public final String getSearchPromptText() {
        return searchPromptText.get();
    }

    /**
     * Sets the search prompt text.
     *
     * @param value the search prompt text, or {@code null}
     */
    public final void setSearchPromptText(String value) {
        searchPromptText.set(value);
    }

    // ==================== Filter Factory ====================

    private final ObjectProperty<Function<String, Predicate<T>>> filterFactory =
            new SimpleObjectProperty<>(this, "filterFactory");

    /**
     * Maps the search query to a predicate selecting the matching items. The query
     * is trimmed and never blank; a blank query shows every item without consulting
     * the factory. When {@code null} (or when it returns {@code null}), an item
     * matches when its display text contains the query, ignoring case.
     *
     * @return the filter-factory property
     */
    public final ObjectProperty<Function<String, Predicate<T>>> filterFactoryProperty() {
        return filterFactory;
    }

    /**
     * Returns the filter factory.
     *
     * @return the filter factory, or {@code null}
     */
    public final Function<String, Predicate<T>> getFilterFactory() {
        return filterFactory.get();
    }

    /**
     * Sets the filter factory.
     *
     * @param value the filter factory, or {@code null} for the default
     */
    public final void setFilterFactory(Function<String, Predicate<T>> value) {
        filterFactory.set(value);
    }

    // ==================== Clear Search On Hide ====================

    private final BooleanProperty clearSearchOnHide = new SimpleBooleanProperty(this, "clearSearchOnHide", true);

    /**
     * Whether the search query is cleared when the popup hides.
     *
     * @return the clear-search-on-hide property
     */
    public final BooleanProperty clearSearchOnHideProperty() {
        return clearSearchOnHide;
    }

    /**
     * Returns whether the search query is cleared on hide.
     *
     * @return whether the search query is cleared on hide
     */
    public final boolean isClearSearchOnHide() {
        return clearSearchOnHide.get();
    }

    /**
     * Sets whether the search query is cleared on hide.
     *
     * @param value {@code true} to clear on hide
     */
    public final void setClearSearchOnHide(boolean value) {
        clearSearchOnHide.set(value);
    }

    // ==================== Placeholder ====================

    private final ObjectProperty<Node> placeholder = new SimpleObjectProperty<>(this, "placeholder");

    /**
     * The node shown in the popup when there are no items to display (for
     * instance, when the search query matches nothing).
     *
     * @return the placeholder property
     */
    public final ObjectProperty<Node> placeholderProperty() {
        return placeholder;
    }

    /**
     * Returns the placeholder.
     *
     * @return the placeholder, or {@code null}
     */
    public final Node getPlaceholder() {
        return placeholder.get();
    }

    /**
     * Sets the placeholder.
     *
     * @param value the placeholder, or {@code null}
     */
    public final void setPlaceholder(Node value) {
        placeholder.set(value);
    }

    // ==================== Section Key Factory ====================

    private final ObjectProperty<Callback<T, Object>> sectionKeyFactory =
            new SimpleObjectProperty<>(this, "sectionKeyFactory");

    /**
     * An optional grouping key extractor. When set, adjacent items with equal
     * keys are grouped under a section header in the popup list. When
     * {@code null}, the list is flat.
     *
     * @return the section key factory property
     */
    public final ObjectProperty<Callback<T, Object>> sectionKeyFactoryProperty() {
        return sectionKeyFactory;
    }

    /**
     * Returns the section key factory.
     *
     * @return the section key factory, or {@code null}
     */
    public final Callback<T, Object> getSectionKeyFactory() {
        return sectionKeyFactory.get();
    }

    /**
     * Sets the section key factory.
     *
     * @param value the section key factory, or {@code null}
     */
    public final void setSectionKeyFactory(Callback<T, Object> value) {
        sectionKeyFactory.set(value);
    }

    // ==================== Read Only ====================

    private final BooleanProperty readOnly = new SimpleBooleanProperty(this, "readOnly", false);

    /**
     * Whether the control is read-only: the current selection is still shown but
     * the popup cannot be opened and the selection cannot be changed through the
     * UI. The control stays focusable. Drives the {@code :readonly} pseudo-class.
     *
     * @return the read-only property
     */
    public final BooleanProperty readOnlyProperty() {
        return readOnly;
    }

    /**
     * Returns whether the control is read-only.
     *
     * @return whether the control is read-only
     */
    public final boolean isReadOnly() {
        return readOnly.get();
    }

    /**
     * Sets whether the control is read-only.
     *
     * @param value {@code true} for read-only
     */
    public final void setReadOnly(boolean value) {
        readOnly.set(value);
    }

    // ==================== Hide On Select ====================

    private final BooleanProperty hideOnSelect = new SimpleBooleanProperty(this, "hideOnSelect", true);

    /**
     * Whether picking an item in {@link SelectionMode#SINGLE} hides the popup.
     * Has no effect in {@link SelectionMode#MULTIPLE}, where toggling items keeps
     * the popup open.
     *
     * @return the hide-on-select property
     */
    public final BooleanProperty hideOnSelectProperty() {
        return hideOnSelect;
    }

    /**
     * Returns whether picking hides the popup in single-selection mode.
     *
     * @return whether picking hides the popup in single-selection mode
     */
    public final boolean isHideOnSelect() {
        return hideOnSelect.get();
    }

    /**
     * Sets whether picking hides the popup in single-selection mode.
     *
     * @param value {@code true} to hide on pick
     */
    public final void setHideOnSelect(boolean value) {
        hideOnSelect.set(value);
    }

    // ==================== Visible Row Count ====================

    private final IntegerProperty visibleRowCount =
            new SimpleIntegerProperty(this, "visibleRowCount", DEFAULT_VISIBLE_ROW_COUNT);

    /**
     * The maximum number of rows shown before the popup list scrolls. A section
     * header counts as a row. Default {@value #DEFAULT_VISIBLE_ROW_COUNT}; values
     * below 1 are rendered as 1.
     *
     * @return the visible-row-count property
     */
    public final IntegerProperty visibleRowCountProperty() {
        return visibleRowCount;
    }

    /**
     * Returns the visible row count.
     *
     * @return the visible row count
     */
    public final int getVisibleRowCount() {
        return visibleRowCount.get();
    }

    /**
     * Sets the visible row count.
     *
     * @param value the visible row count
     */
    public final void setVisibleRowCount(int value) {
        visibleRowCount.set(value);
    }

    // ==================== Popup Header ====================

    private final ObjectProperty<Node> popupHeader = new SimpleObjectProperty<>(this, "popupHeader");

    /**
     * An optional node placed at the top of the popup, below the search field.
     *
     * @return the popup header property
     */
    public final ObjectProperty<Node> popupHeaderProperty() {
        return popupHeader;
    }

    /**
     * Returns the popup header.
     *
     * @return the popup header, or {@code null}
     */
    public final Node getPopupHeader() {
        return popupHeader.get();
    }

    /**
     * Sets the popup header.
     *
     * @param value the popup header, or {@code null}
     */
    public final void setPopupHeader(Node value) {
        popupHeader.set(value);
    }

    // ==================== Popup Footer ====================

    private final ObjectProperty<Node> popupFooter = new SimpleObjectProperty<>(this, "popupFooter");

    /**
     * An optional node placed at the bottom of the popup, below the built-in
     * action buttons.
     *
     * @return the popup footer property
     */
    public final ObjectProperty<Node> popupFooterProperty() {
        return popupFooter;
    }

    /**
     * Returns the popup footer.
     *
     * @return the popup footer, or {@code null}
     */
    public final Node getPopupFooter() {
        return popupFooter.get();
    }

    /**
     * Sets the popup footer.
     *
     * @param value the popup footer, or {@code null}
     */
    public final void setPopupFooter(Node value) {
        popupFooter.set(value);
    }

    // ==================== Clear Button Visible ====================

    private final BooleanProperty clearButtonVisible = new SimpleBooleanProperty(this, "clearButtonVisible", false);

    /**
     * Whether a Clear button is shown in the popup footer. The button clears the
     * whole selection, including items an active search hides.
     *
     * @return the clear-button-visible property
     */
    public final BooleanProperty clearButtonVisibleProperty() {
        return clearButtonVisible;
    }

    /**
     * Returns whether the Clear button is shown.
     *
     * @return whether the Clear button is shown
     */
    public final boolean isClearButtonVisible() {
        return clearButtonVisible.get();
    }

    /**
     * Sets whether the Clear button is shown.
     *
     * @param value {@code true} to show the Clear button
     */
    public final void setClearButtonVisible(boolean value) {
        clearButtonVisible.set(value);
    }

    // ==================== Select All Button Visible ====================

    private final BooleanProperty selectAllButtonVisible = new SimpleBooleanProperty(this, "selectAllButtonVisible", false);

    /**
     * Whether a Select All button is shown in the popup footer. Only effective in
     * {@link SelectionMode#MULTIPLE}. The button adds the items the popup currently
     * shows to the selection: all items, or only the matches of an active search.
     *
     * @return the select-all-button-visible property
     */
    public final BooleanProperty selectAllButtonVisibleProperty() {
        return selectAllButtonVisible;
    }

    /**
     * Returns whether the Select All button is shown.
     *
     * @return whether the Select All button is shown
     */
    public final boolean isSelectAllButtonVisible() {
        return selectAllButtonVisible.get();
    }

    /**
     * Sets whether the Select All button is shown.
     *
     * @param value {@code true} to show the Select All button
     */
    public final void setSelectAllButtonVisible(boolean value) {
        selectAllButtonVisible.set(value);
    }

    // ==================== Clear Button Text ====================

    private final StringProperty clearButtonText =
            new SimpleStringProperty(this, "clearButtonText", Translations.text("RXSelectBox.clearButton"));

    /**
     * The caption of the Clear button. The initial value is {@code "Clear"}, translated for the
     * default locale when the box is created.
     *
     * @return the clear button text property
     */
    public final StringProperty clearButtonTextProperty() {
        return clearButtonText;
    }

    /**
     * Returns the Clear button caption.
     *
     * @return the Clear button caption
     */
    public final String getClearButtonText() {
        return clearButtonText.get();
    }

    /**
     * Sets the Clear button caption.
     *
     * @param value the Clear button caption
     */
    public final void setClearButtonText(String value) {
        clearButtonText.set(value);
    }

    // ==================== Select All Button Text ====================

    private final StringProperty selectAllButtonText =
            new SimpleStringProperty(this, "selectAllButtonText", Translations.text("RXSelectBox.selectAllButton"));

    /**
     * The caption of the Select All button. The initial value is {@code "Select All"}, translated
     * for the default locale when the box is created.
     *
     * @return the select all button text property
     */
    public final StringProperty selectAllButtonTextProperty() {
        return selectAllButtonText;
    }

    /**
     * Returns the Select All button caption.
     *
     * @return the Select All button caption
     */
    public final String getSelectAllButtonText() {
        return selectAllButtonText.get();
    }

    /**
     * Sets the Select All button caption.
     *
     * @param value the Select All button caption
     */
    public final void setSelectAllButtonText(String value) {
        selectAllButtonText.set(value);
    }

    // ==================== Showing (read-only) ====================

    private final ReadOnlyBooleanWrapper showing = new ReadOnlyBooleanWrapper(this, "showing", false) {
        @Override
        protected void invalidated() {
            notifyAccessibleAttributeChanged(AccessibleAttribute.EXPANDED);
        }
    };

    /**
     * Whether the popup is currently showing. The single source of truth for the
     * popup lifecycle; {@link #show()} / {@link #hide()} flip it and the skin
     * observes it.
     *
     * @return the read-only showing property
     */
    public final ReadOnlyBooleanProperty showingProperty() {
        return showing.getReadOnlyProperty();
    }

    /**
     * Returns whether the popup is showing.
     *
     * @return whether the popup is showing
     */
    public final boolean isShowing() {
        return showing.get();
    }

    // ==================== Public API ====================

    /**
     * Shows the popup. No effect when the control is disabled or
     * {@link #isReadOnly() read-only}.
     */
    public final void show() {
        if (isDisabled() || isReadOnly()) {
            return;
        }
        showing.set(true);
    }

    /**
     * Hides the popup.
     */
    public final void hide() {
        showing.set(false);
    }

    /**
     * {@inheritDoc}
     *
     * <p>{@code TEXT} is the {@link #accessibleTextProperty() accessible text} when the
     * application set one, otherwise the selection summary the box shows.</p>
     */
    @Override
    public Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
        if (attribute == AccessibleAttribute.EXPANDED) {
            return isShowing();
        }
        if (attribute == AccessibleAttribute.TEXT) {
            String text = getAccessibleText();
            if (text != null && !text.isEmpty()) {
                return text;
            }
        }
        return super.queryAccessibleAttribute(attribute, parameters);
    }

    /** {@inheritDoc} */
    @Override
    public void executeAccessibleAction(AccessibleAction action, Object... parameters) {
        if (action == AccessibleAction.EXPAND) {
            show();
        } else if (action == AccessibleAction.COLLAPSE) {
            hide();
        } else {
            super.executeAccessibleAction(action, parameters);
        }
    }

    // ==================== Selection ====================

    /**
     * Clears the current selection.
     */
    public final void clearSelection() {
        MultipleSelectionModel<T> model = getSelectionModel();
        if (model != null) {
            model.clearSelection();
        }
    }

    /**
     * Replaces the selection by value, matching the first equal occurrence of
     * each value in the full source list even when the popup is filtered.
     * The last matching value in iteration order becomes the lead and is the
     * only item selected in {@link SelectionMode#SINGLE} mode.
     *
     * <p>Call this after loading the options. Missing values are ignored and
     * never selected later. If no values match, the selection is cleared.</p>
     *
     * <p>The default model reports at most one change to {@link #getSelectedItems()}
     * and keeps that list in source order. Other models control their own
     * notifications. A {@code null} model leaves this operation without effect.</p>
     *
     * @param values the items to select, or {@code null} to clear the selection
     */
    public final void clearAndSelectItems(Collection<? extends T> values) {
        MultipleSelectionModel<T> model = getSelectionModel();
        if (model == null) {
            return;
        }
        List<Integer> indices = matchingIndices(values);
        if (indices.isEmpty()) {
            model.clearSelection();
            return;
        }
        int lead = indices.get(indices.size() - 1);
        if (model instanceof RXIndexedSelectionModel<?> indexed) {
            indexed.clearAndSelectIndices(indices, lead);
        } else if (indices.size() == 1 || effectiveSelectionMode() == SelectionMode.SINGLE) {
            model.clearAndSelect(lead);
        } else {
            int[] rest = indices.stream().skip(1).mapToInt(Integer::intValue).toArray();
            model.clearSelection();
            model.selectIndices(indices.get(0), rest);
        }
    }

    private List<Integer> matchingIndices(Collection<? extends T> values) {
        ObservableList<T> source = getItems();
        if (source == null || values == null || values.isEmpty()) {
            return List.of();
        }
        // Keep the last request for each value in order, then scan the source
        // once. The input may itself be the live selected-items list.
        Map<T, Integer> matches = new LinkedHashMap<>();
        for (T value : values) {
            matches.remove(value);
            matches.put(value, null);
        }
        int index = 0;
        for (T item : source) {
            matches.replace(item, null, index++);
        }
        matches.values().removeIf(Objects::isNull);
        return new ArrayList<>(matches.values());
    }

    /**
     * Selects all items. No effect in {@link SelectionMode#SINGLE}.
     */
    public final void selectAll() {
        MultipleSelectionModel<T> model = getSelectionModel();
        if (model != null) {
            model.selectAll();
        }
    }

    /**
     * Returns the selected item, or the lead item in
     * {@link SelectionMode#MULTIPLE}.
     *
     * @return the selected item, or {@code null}
     */
    public final T getSelectedItem() {
        MultipleSelectionModel<T> model = getSelectionModel();
        return model == null ? null : model.getSelectedItem();
    }

    /**
     * Returns the selected items in source order (unmodifiable). Empty when the
     * model is {@code null}.
     *
     * @return the selected items
     */
    public final ObservableList<T> getSelectedItems() {
        MultipleSelectionModel<T> model = getSelectionModel();
        return model == null ? FXCollections.emptyObservableList() : model.getSelectedItems();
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
                    return RXSelectBox.this;
                }

                @Override
                public String getName() {
                    return "rippleFill";
                }
            };

    /**
     * Fill used for the display-area press ripple. Initial value is
     * {@link RXRipplePane#DEFAULT_RIPPLE_FILL}; setting {@code null} renders no
     * fill (transparent) per the JavaFX {@code Shape.setFill} convention.
     *
     * @return the ripple fill property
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
     * @param value the ripple fill, or {@code null}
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
                    return RXSelectBox.this;
                }

                @Override
                public String getName() {
                    return "rippleOpacity";
                }
            };

    /**
     * Peak opacity for the display-area press ripple. Initial value is
     * {@link RXRipplePane#DEFAULT_RIPPLE_OPACITY}.
     *
     * @return the ripple opacity property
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
                    return RXSelectBox.this;
                }

                @Override
                public String getName() {
                    return "rippleEnabled";
                }
            };

    /**
     * Whether the display area shows a press ripple. Turning this off clears any
     * running ripple.
     *
     * @return the ripple-enabled property
     */
    public final BooleanProperty rippleEnabledProperty() {
        return rippleEnabled;
    }

    /**
     * Returns whether the display-area ripple is enabled.
     *
     * @return whether the display-area ripple is enabled
     */
    public final boolean isRippleEnabled() {
        return rippleEnabled.get();
    }

    /**
     * Sets whether the display-area ripple is enabled.
     *
     * @param value {@code true} to enable the ripple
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
                    return RXSelectBox.this;
                }

                @Override
                public String getName() {
                    return "stateOverlayEnabled";
                }
            };

    /**
     * Whether the low-opacity hover/press state overlay tints the display area.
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

    // ==================== CSS Metadata ====================

    private static class StyleableProperties {

        private static final CssMetaData<RXSelectBox<?>, Paint> RIPPLE_FILL =
                new CssMetaData<>("-rx-ripple-fill",
                        PaintConverter.getInstance(), RXRipplePane.DEFAULT_RIPPLE_FILL) {
                    @Override
                    public boolean isSettable(RXSelectBox<?> box) {
                        return !box.rippleFill.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Paint> getStyleableProperty(RXSelectBox<?> box) {
                        return (StyleableProperty<Paint>) box.rippleFillProperty();
                    }
                };

        private static final CssMetaData<RXSelectBox<?>, Number> RIPPLE_OPACITY =
                new CssMetaData<>("-rx-ripple-opacity",
                        SizeConverter.getInstance(), RXRipplePane.DEFAULT_RIPPLE_OPACITY) {
                    @Override
                    public boolean isSettable(RXSelectBox<?> box) {
                        return !box.rippleOpacity.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXSelectBox<?> box) {
                        return (StyleableProperty<Number>) box.rippleOpacityProperty();
                    }
                };

        private static final CssMetaData<RXSelectBox<?>, Boolean> RIPPLE_ENABLED =
                new CssMetaData<>("-rx-ripple-enabled",
                        BooleanConverter.getInstance(), RXRipplePane.DEFAULT_RIPPLE_ENABLED) {
                    @Override
                    public boolean isSettable(RXSelectBox<?> box) {
                        return !box.rippleEnabled.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXSelectBox<?> box) {
                        return (StyleableProperty<Boolean>) box.rippleEnabledProperty();
                    }
                };

        private static final CssMetaData<RXSelectBox<?>, Boolean> STATE_OVERLAY_ENABLED =
                new CssMetaData<>("-rx-state-overlay-enabled",
                        BooleanConverter.getInstance(), RXRipplePane.DEFAULT_STATE_OVERLAY_ENABLED) {
                    @Override
                    public boolean isSettable(RXSelectBox<?> box) {
                        return !box.stateOverlayEnabled.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXSelectBox<?> box) {
                        return (StyleableProperty<Boolean>) box.stateOverlayEnabledProperty();
                    }
                };

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static {
            List<CssMetaData<? extends Styleable, ?>> styleables =
                    new ArrayList<>(Control.getClassCssMetaData());
            styleables.add(RIPPLE_FILL);
            styleables.add(RIPPLE_OPACITY);
            styleables.add(RIPPLE_ENABLED);
            styleables.add(STATE_OVERLAY_ENABLED);
            STYLEABLES = Collections.unmodifiableList(styleables);
        }
    }

    /**
     * Returns the CSS metadata associated with this class.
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
