package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.internal.TransferViewAccess;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.internal.transfer.TransferModel;
import io.github.leewyatt.rxcontrols.skins.RXTransferViewSkin;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.css.CssMetaData;
import javafx.css.PseudoClass;
import javafx.css.Styleable;
import javafx.css.StyleableObjectProperty;
import javafx.css.StyleableProperty;
import javafx.css.converter.EnumConverter;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.control.Control;
import javafx.scene.control.Skin;
import javafx.util.Callback;
import javafx.util.StringConverter;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Assigns items from a complete local catalog to an ordered target list.
 * Items are identified by stable keys, so two equal items may be assigned
 * independently. Only the target keys need to be saved.
 *
 * <pre>{@code
 * RXTransferView<String, String> fields = new RXTransferView<>(Function.identity());
 * fields.load(List.of("name", "email", "city"), List.of("email", "name"));
 * fields.setSourceReorderable(false);
 * }</pre>
 *
 * <p>Click or press Space to mark rows. When select all is enabled, clicking
 * a header check box or its title marks or unmarks all matches on that side,
 * including those outside the viewport. A row that no longer matches loses
 * its mark. Single arrows transfer marked rows and double arrows transfer all
 * matches, except for rows a validator refuses. Enter transfers the focused
 * row. Double-click transfer is opt-in through
 * {@link #transferOnDoubleClickProperty()}.
 * Additions follow the current source order at the end of the target.
 * Removed items go back to their positions in the current catalog.
 *
 * <p>Each side can independently move marked rows to the top, up, down or
 * to the bottom. Reordering preserves the relative order of marked rows.
 * A nonblank search suspends reordering on that side only. Alt+Up and
 * Alt+Down move each marked block by one position.
 *
 * <p>An {@link #addValidatorProperty() add} or {@link #removeValidatorProperty()
 * remove} validator keeps the items it refuses on their side, where the default
 * cell shows a lock beside them. Such a row can still be marked and reordered.
 * On a side that cannot be reordered it cannot be marked.
 *
 * <p>Rows show check boxes. A stylesheet can show a checkmark or only the row
 * fill instead, through the lists'
 * {@link RXListView#selectionVisualModeProperty() selectionVisualMode}; marking
 * works the same way in every mode:
 * <pre>{@code
 * .rx-transfer-view > .container > .side > .content > .rx-list-view {
 *     -rx-selection-visual-mode: checkmark;
 * }
 * }</pre>
 *
 * <p>Observe {@link #targetKeysProperty()} for a complete result after each
 * change. Searching, marking and focusing do not change it. For an editor,
 * retain the saved keys separately and commit only on confirmation:
 * <pre>{@code
 * RXTransferView<Member, Long> members = new RXTransferView<>(Member::id);
 * members.setAddValidator(Member::eligible);
 * members.setRemoveValidator(member -> !member.owner());
 * members.load(directory, saved);
 * save.setOnAction(event -> store(members.getTargetKeys()));
 * cancel.setOnAction(event -> members.replaceTargetKeys(saved));
 * }</pre>
 *
 * <p>Invoke commands on the JavaFX application thread. A skin is not required
 * to load or read the assignment. Replacing the skin resets temporary searches
 * and marks. Requesting focus for the control focuses the first usable control
 * of the source side. The default style class is {@code rx-transfer-view}.
 *
 * @param <T> item type
 * @param <K> immutable key type with consistent equality and hash code
 */
public class RXTransferView<T, K> extends Control {

    private static final String DEFAULT_STYLE_CLASS = "rx-transfer-view";
    private static final PseudoClass HORIZONTAL = PseudoClass.getPseudoClass("horizontal");
    private static final PseudoClass VERTICAL = PseudoClass.getPseudoClass("vertical");

    /** The layout used initially and when orientation is null. */
    public static final Orientation DEFAULT_ORIENTATION = Orientation.HORIZONTAL;

    /** The role of a list, independent of layout and reading direction. */
    public enum Side {
        /** Available items in catalog order. */
        SOURCE,
        /** Assigned items in user order. */
        TARGET
    }

    static {
        TransferViewAccess.install(RXTransferView::model);
    }

    private final TransferModel<T, K> model;

    private TransferModel<T, K> model() {
        return model;
    }

    /**
     * Creates an empty assignment with a fixed key extractor.
     * @param keyFactory extracts a unique, stable, non-null key for each item
     * @throws NullPointerException if the extractor is null
     */
    public RXTransferView(Function<? super T, ? extends K> keyFactory) {
        model = new TransferModel<>(this, keyFactory);
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        setFocusTraversable(false);
        updateOrientation();
    }

    /** {@inheritDoc} */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXTransferViewSkin<>(this);
    }

    /** {@inheritDoc} */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }

    // ==================== Assignment ====================

    /**
     * Replaces the complete catalog and the assignment together. Both collections
     * are copied in iteration order. Items are shared, not observed for changes:
     * call this method again to refresh them. A successful load clears searches
     * and marks even if the assignment is unchanged. Validation failure leaves
     * the previous state intact. User movement restrictions do not apply.
     *
     * @param items all items including the assigned ones
     * @param targetKeys assigned keys in display and export order
     * @throws NullPointerException for a null collection, item or key
     * @throws IllegalArgumentException for duplicate keys in either collection
     *         or a target key missing from the new catalog
     */
    public final void load(Collection<? extends T> items, Collection<? extends K> targetKeys) {
        model.load(items, targetKeys);
    }

    /**
     * Restores an assignment without changing the catalog or searches. A successful
     * replacement clears all marks, even when the order is unchanged. The two
     * user movement validators do not restrict this command.
     * @param keys assigned keys in iteration order, empty to clear
     * @throws NullPointerException for a null collection or key
     * @throws IllegalArgumentException for a duplicate or unknown key
     */
    public final void replaceTargetKeys(Collection<? extends K> keys) {
        model.replaceTargetKeys(keys);
    }

    /**
     * Publishes an immutable ordered snapshot only when its contents or order change.
     * @return the read-only result property, initially holding an empty list
     */
    public final ReadOnlyObjectProperty<List<K>> targetKeysProperty() {
        return model.targetKeysProperty();
    }

    /**
     * Returns the immutable assignment in target order.
     *
     * @return the immutable assignment in target order
     */
    public final List<K> getTargetKeys() {
        return model.targetKeys();
    }

    /**
     * Returns the available items in their current order, including those a search
     * hides. Reordering them does not change the target keys, so an application that
     * keeps this order has to read it here.
     * @return an immutable snapshot that later changes do not affect
     */
    public final List<T> getSourceItems() {
        return model.sourceItems();
    }

    /**
     * Returns the assigned items in target order, including those a search hides.
     * They match {@link #getTargetKeys()} one by one.
     * @return an immutable snapshot that later changes do not affect
     */
    public final List<T> getTargetItems() {
        return model.targetItems();
    }

    // ==================== Add Validator ====================

    private final ObjectProperty<Predicate<T>> addValidator =
            new SimpleObjectProperty<>(this, "addValidator");

    /**
     * Allows a source item to be added when the predicate returns true. Initially null,
     * allowing every item. A refused item can be marked only to reorder it, while the
     * source is {@link #sourceReorderableProperty() reorderable}.
     * @return the addValidator property
     */
    public final ObjectProperty<Predicate<T>> addValidatorProperty() {
        return addValidator;
    }

    /**
     * Returns the add validator.
     *
     * @return the add validator
     */
    public final Predicate<T> getAddValidator() {
        return addValidator.get();
    }

    /**
     * Sets the add validator.
     *
     * @param value the add validator
     */
    public final void setAddValidator(Predicate<T> value) {
        addValidator.set(value);
    }

    // ==================== Remove Validator ====================

    private final ObjectProperty<Predicate<T>> removeValidator =
            new SimpleObjectProperty<>(this, "removeValidator");

    /**
     * Allows a target item to be removed when the predicate returns true. Initially null,
     * allowing every item. A refused item can be marked only to reorder it, while the
     * target is {@link #targetReorderableProperty() reorderable}.
     * @return the removeValidator property
     */
    public final ObjectProperty<Predicate<T>> removeValidatorProperty() {
        return removeValidator;
    }

    /**
     * Returns the remove validator.
     *
     * @return the remove validator
     */
    public final Predicate<T> getRemoveValidator() {
        return removeValidator.get();
    }

    /**
     * Sets the remove validator.
     *
     * @param value the remove validator
     */
    public final void setRemoveValidator(Predicate<T> value) {
        removeValidator.set(value);
    }

    // ==================== Converter ====================

    private final ObjectProperty<StringConverter<T>> converter =
            new SimpleObjectProperty<>(this, "converter");

    /**
     * Converts items to text for default rendering and search. Only {@code toString} is
     * used. A null result displays as empty text. The initial null converter uses the
     * item's own text.
     * @return the converter property
     */
    public final ObjectProperty<StringConverter<T>> converterProperty() {
        return converter;
    }

    /**
     * Returns the item converter.
     *
     * @return the item converter
     */
    public final StringConverter<T> getConverter() {
        return converter.get();
    }

    /**
     * Sets the item converter.
     *
     * @param value the item converter
     */
    public final void setConverter(StringConverter<T> value) {
        converter.set(value);
    }

    // ==================== Filter Factory ====================

    private final ObjectProperty<Function<String, Predicate<T>>> filterFactory =
            new SimpleObjectProperty<>(this, "filterFactory");

    /**
     * Builds a matcher for each side's nonblank query with surrounding whitespace removed.
     * A missing factory (the default) or null predicate uses case-insensitive containment in
     * the text from the {@link #converterProperty() converter} or the item's {@code toString()}.
     * A blank query shows all items on that side without calling the factory.
     * <pre>{@code
     * fields.setFilterFactory(term -> field -> Integer.toString(field.id()).endsWith(term));
     * }</pre>
     * @return the filterFactory property
     */
    public final ObjectProperty<Function<String, Predicate<T>>> filterFactoryProperty() {
        return filterFactory;
    }

    /**
     * Returns the filter factory.
     *
     * @return the filter factory
     */
    public final Function<String, Predicate<T>> getFilterFactory() {
        return filterFactory.get();
    }

    /**
     * Sets the filter factory.
     *
     * @param value the filter factory
     */
    public final void setFilterFactory(Function<String, Predicate<T>> value) {
        filterFactory.set(value);
    }

    // ==================== Cell Factory ====================

    private final ObjectProperty<Callback<Side, RXListCell<T>>> cellFactory =
            new SimpleObjectProperty<>(this, "cellFactory");

    /**
     * Creates a fresh reusable display cell for the requested side. A null factory (the
     * default) or null result uses a text cell. Cells must not alter the list, items or
     * selection model. Interactive children must handle their own input. A row that its
     * validator refuses has the {@code :restricted} pseudo-class, whichever cell shows it,
     * and {@code :unmarkable} as well if it cannot be marked. Only the default text cell
     * shows a lock. The shown cells are updated again when a validator changes.
     * @return the cellFactory property
     */
    public final ObjectProperty<Callback<Side, RXListCell<T>>> cellFactoryProperty() {
        return cellFactory;
    }

    /**
     * Returns the cell factory.
     *
     * @return the cell factory
     */
    public final Callback<Side, RXListCell<T>> getCellFactory() {
        return cellFactory.get();
    }

    /**
     * Sets the cell factory.
     *
     * @param value the cell factory
     */
    public final void setCellFactory(Callback<Side, RXListCell<T>> value) {
        cellFactory.set(value);
    }

    // ==================== Searchable ====================

    private final BooleanProperty searchable =
            new SimpleBooleanProperty(this, "searchable", true);

    /**
     * Shows both search fields by default. Turning search off clears both queries without
     * restoring previously hidden marks.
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
     * @param value whether searching is enabled
     */
    public final void setSearchable(boolean value) {
        searchable.set(value);
    }

    // ==================== Search Prompt Text ====================

    private final StringProperty searchPromptText =
            new SimpleStringProperty(this, "searchPromptText", Translations.text("RXTransferView.search"));

    /**
     * Text shown in both empty search fields, such as what the
     * {@link #filterFactoryProperty() filter} matches. Initially localized. Null shows none.
     * @return the searchPromptText property
     */
    public final StringProperty searchPromptTextProperty() {
        return searchPromptText;
    }

    /**
     * Returns the search prompt text, or {@code null}.
     *
     * @return the search prompt text, or {@code null}
     */
    public final String getSearchPromptText() {
        return searchPromptText.get();
    }

    /**
     * Sets the search prompt text.
     *
     * @param value the search prompt text, or {@code null} for none
     */
    public final void setSearchPromptText(String value) {
        searchPromptText.set(value);
    }

    // ==================== Select All Enabled ====================

    private final BooleanProperty selectAllEnabled =
            new SimpleBooleanProperty(this, "selectAllEnabled", true);

    /**
     * Enables the header check boxes, clickable titles and list select-all shortcut on both
     * sides. Initially true. Turning this off preserves existing marks, individual
     * and range selection, text selection in searches and the transfer-all buttons.
     * @return the selectAllEnabled property
     */
    public final BooleanProperty selectAllEnabledProperty() {
        return selectAllEnabled;
    }

    /**
     * Returns whether selecting all matches is enabled.
     *
     * @return whether selecting all matches is enabled
     */
    public final boolean isSelectAllEnabled() {
        return selectAllEnabled.get();
    }

    /**
     * Sets whether selecting all matches is enabled.
     *
     * @param value whether selecting all matches is enabled
     */
    public final void setSelectAllEnabled(boolean value) {
        selectAllEnabled.set(value);
    }

    // ==================== Transfer On Double Click ====================

    private final BooleanProperty transferOnDoubleClick =
            new SimpleBooleanProperty(this, "transferOnDoubleClick", false);

    /**
     * Whether double-clicking an eligible row transfers just that row to the other side.
     * Initially false. This setting does not affect Enter or the transfer buttons.
     * @return the transferOnDoubleClick property
     */
    public final BooleanProperty transferOnDoubleClickProperty() {
        return transferOnDoubleClick;
    }

    /**
     * Returns whether a double-click transfers a row.
     *
     * @return whether a double-click transfers a row
     */
    public final boolean isTransferOnDoubleClick() {
        return transferOnDoubleClick.get();
    }

    /**
     * Sets whether a double-click transfers a row.
     *
     * @param value whether a double-click transfers a row
     */
    public final void setTransferOnDoubleClick(boolean value) {
        transferOnDoubleClick.set(value);
    }

    // ==================== Source Reorderable ====================

    private final BooleanProperty sourceReorderable =
            new SimpleBooleanProperty(this, "sourceReorderable", true);

    /**
     * Enables source ordering, initially true. Reordering changes the available
     * items' catalog positions while keeping assigned positions intact. It leaves
     * the target keys unchanged. {@link #getSourceItems()} returns the new order,
     * and loading a catalog resets it.
     * @return the sourceReorderable property
     */
    public final BooleanProperty sourceReorderableProperty() {
        return sourceReorderable;
    }

    /**
     * Returns whether source ordering is enabled.
     *
     * @return whether source ordering is enabled
     */
    public final boolean isSourceReorderable() {
        return sourceReorderable.get();
    }

    /**
     * Sets whether source ordering is enabled.
     *
     * @param value whether source ordering is enabled
     */
    public final void setSourceReorderable(boolean value) {
        sourceReorderable.set(value);
    }

    // ==================== Target Reorderable ====================

    private final BooleanProperty targetReorderable =
            new SimpleBooleanProperty(this, "targetReorderable", true);

    /**
     * Enables target ordering, initially true. Turning it off preserves the
     * current order. Each change of order publishes one new target snapshot.
     * @return the targetReorderable property
     */
    public final BooleanProperty targetReorderableProperty() {
        return targetReorderable;
    }

    /**
     * Returns whether target ordering is enabled.
     *
     * @return whether target ordering is enabled
     */
    public final boolean isTargetReorderable() {
        return targetReorderable.get();
    }

    /**
     * Sets whether target ordering is enabled.
     *
     * @param value whether target ordering is enabled
     */
    public final void setTargetReorderable(boolean value) {
        targetReorderable.set(value);
    }

    // ==================== Source Header Text ====================

    private final StringProperty sourceHeaderText =
            new SimpleStringProperty(this, "sourceHeaderText", Translations.text("RXTransferView.source"));

    /**
     * Title for available items. Initially localized. Null or an empty string hides
     * the text but keeps any {@link #sourceHeaderGraphicProperty() graphic}.
     * @return the sourceHeaderText property
     */
    public final StringProperty sourceHeaderTextProperty() {
        return sourceHeaderText;
    }

    /**
     * Returns the source title.
     *
     * @return the source title
     */
    public final String getSourceHeaderText() {
        return sourceHeaderText.get();
    }

    /**
     * Sets the source title.
     *
     * @param value the source title
     */
    public final void setSourceHeaderText(String value) {
        sourceHeaderText.set(value);
    }

    // ==================== Source Header Graphic ====================

    private final ObjectProperty<Node> sourceHeaderGraphic = new SimpleObjectProperty<>(this, "sourceHeaderGraphic");

    /**
     * Graphic beside the source title. Initially null. Use a separate node for each header.
     * @return the sourceHeaderGraphic property
     */
    public final ObjectProperty<Node> sourceHeaderGraphicProperty() {
        return sourceHeaderGraphic;
    }

    /**
     * Returns the source title graphic, or {@code null} if absent.
     *
     * @return the source title graphic, or {@code null} if absent
     */
    public final Node getSourceHeaderGraphic() {
        return sourceHeaderGraphic.get();
    }

    /**
     * Sets the source title graphic.
     *
     * @param value the source title graphic, or {@code null} to remove it
     */
    public final void setSourceHeaderGraphic(Node value) {
        sourceHeaderGraphic.set(value);
    }

    // ==================== Target Header Text ====================

    private final StringProperty targetHeaderText =
            new SimpleStringProperty(this, "targetHeaderText", Translations.text("RXTransferView.target"));

    /**
     * Title for assigned items. Initially localized. Null or an empty string hides
     * the text but keeps any {@link #targetHeaderGraphicProperty() graphic}.
     * @return the targetHeaderText property
     */
    public final StringProperty targetHeaderTextProperty() {
        return targetHeaderText;
    }

    /**
     * Returns the target title.
     *
     * @return the target title
     */
    public final String getTargetHeaderText() {
        return targetHeaderText.get();
    }

    /**
     * Sets the target title.
     *
     * @param value the target title
     */
    public final void setTargetHeaderText(String value) {
        targetHeaderText.set(value);
    }

    // ==================== Target Header Graphic ====================

    private final ObjectProperty<Node> targetHeaderGraphic = new SimpleObjectProperty<>(this, "targetHeaderGraphic");

    /**
     * Graphic beside the target title. Initially null. Use a separate node for each header.
     * @return the targetHeaderGraphic property
     */
    public final ObjectProperty<Node> targetHeaderGraphicProperty() {
        return targetHeaderGraphic;
    }

    /**
     * Returns the target title graphic, or {@code null} if absent.
     *
     * @return the target title graphic, or {@code null} if absent
     */
    public final Node getTargetHeaderGraphic() {
        return targetHeaderGraphic.get();
    }

    /**
     * Sets the target title graphic.
     *
     * @param value the target title graphic, or {@code null} to remove it
     */
    public final void setTargetHeaderGraphic(Node value) {
        targetHeaderGraphic.set(value);
    }

    // ==================== Summary Visible ====================

    private final BooleanProperty summaryVisible = new SimpleBooleanProperty(this, "summaryVisible", true);

    /**
     * Shows the number of marked rows and of matches that can be marked in both headers.
     * Initially true. Hiding the counts leaves searches and selections unchanged.
     * @return the summaryVisible property
     */
    public final BooleanProperty summaryVisibleProperty() {
        return summaryVisible;
    }

    /**
     * Returns whether both headers show their counts.
     *
     * @return whether both headers show their counts
     */
    public final boolean isSummaryVisible() {
        return summaryVisible.get();
    }

    /**
     * Sets whether to show the counts in both headers.
     *
     * @param value whether to show the counts in both headers
     */
    public final void setSummaryVisible(boolean value) {
        summaryVisible.set(value);
    }

    // ==================== Source Placeholder ====================

    private final ObjectProperty<Node> sourcePlaceholder = new SimpleObjectProperty<>(this, "sourcePlaceholder");

    /**
     * Node shown when the source list is empty, including when no items match its search.
     * The default, {@code null}, leaves the list blank.
     * Use a separate node for each side since both lists can be empty at once.
     * @return the sourcePlaceholder property
     */
    public final ObjectProperty<Node> sourcePlaceholderProperty() {
        return sourcePlaceholder;
    }

    /**
     * Returns the source placeholder, or {@code null} if absent.
     *
     * @return the source placeholder, or {@code null} if absent
     */
    public final Node getSourcePlaceholder() {
        return sourcePlaceholder.get();
    }

    /**
     * Sets the source placeholder.
     *
     * @param value the source placeholder, or {@code null} to remove it
     */
    public final void setSourcePlaceholder(Node value) {
        sourcePlaceholder.set(value);
    }

    // ==================== Target Placeholder ====================

    private final ObjectProperty<Node> targetPlaceholder = new SimpleObjectProperty<>(this, "targetPlaceholder");

    /**
     * Node shown when the target list is empty, including when no items match its search.
     * The default, {@code null}, leaves the list blank.
     * Use a separate node for each side since both lists can be empty at once.
     * @return the targetPlaceholder property
     */
    public final ObjectProperty<Node> targetPlaceholderProperty() {
        return targetPlaceholder;
    }

    /**
     * Returns the target placeholder, or {@code null} if absent.
     *
     * @return the target placeholder, or {@code null} if absent
     */
    public final Node getTargetPlaceholder() {
        return targetPlaceholder.get();
    }

    /**
     * Sets the target placeholder.
     *
     * @param value the target placeholder, or {@code null} to remove it
     */
    public final void setTargetPlaceholder(Node value) {
        targetPlaceholder.set(value);
    }

    // ==================== Orientation ====================

    private final ObjectProperty<Orientation> orientation = new StyleableObjectProperty<>(DEFAULT_ORIENTATION) {
        @Override
        protected void invalidated() {
            updateOrientation();
        }

        /** {@inheritDoc} */
        @Override
        public Object getBean() {
            return RXTransferView.this;
        }

        /** {@inheritDoc} */
        @Override
        public String getName() {
            return "orientation";
        }

        /** {@inheritDoc} */
        @Override
        public CssMetaData<RXTransferView<?, ?>, Orientation> getCssMetaData() {
            return StyleableProperties.ORIENTATION;
        }
    };

    /**
     * Arranges the lists side by side or one above the other.
     * Null renders as {@link #DEFAULT_ORIENTATION}.
     * @return the orientation property
     */
    public final ObjectProperty<Orientation> orientationProperty() {
        return orientation;
    }

    /**
     * Returns the requested orientation.
     *
     * @return the requested orientation
     */
    public final Orientation getOrientation() {
        return orientation.get();
    }

    /**
     * Sets the requested orientation.
     *
     * @param value the requested orientation
     */
    public final void setOrientation(Orientation value) {
        orientation.set(value);
    }

    private void updateOrientation() {
        boolean vertical = getOrientation() == Orientation.VERTICAL;
        pseudoClassStateChanged(VERTICAL, vertical);
        pseudoClassStateChanged(HORIZONTAL, !vertical);
    }

    // ==================== CSS metadata ====================

    private static final class StyleableProperties {
        private static final CssMetaData<RXTransferView<?, ?>, Orientation> ORIENTATION =
                new CssMetaData<>("-fx-orientation", new EnumConverter<>(Orientation.class), DEFAULT_ORIENTATION) {
                    /** {@inheritDoc} */
                    @Override
                    public boolean isSettable(RXTransferView<?, ?> view) {
                        return view.orientation == null || !view.orientation.isBound();
                    }

                    /** {@inheritDoc} */
                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Orientation> getStyleableProperty(RXTransferView<?, ?> view) {
                        return (StyleableProperty<Orientation>) view.orientationProperty();
                    }
                };

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static {
            List<CssMetaData<? extends Styleable, ?>> properties = new ArrayList<>(Control.getClassCssMetaData());
            properties.add(ORIENTATION);
            STYLEABLES = List.copyOf(properties);
        }
    }

    /**
     * Returns the CSS metadata for transfer views.
     *
     * @return the CSS metadata for transfer views
     */
    public static List<CssMetaData<? extends Styleable, ?>> getClassCssMetaData() {
        return StyleableProperties.STYLEABLES;
    }

    /** {@inheritDoc} */
    @Override
    protected List<CssMetaData<? extends Styleable, ?>> getControlCssMetaData() {
        return getClassCssMetaData();
    }
}
