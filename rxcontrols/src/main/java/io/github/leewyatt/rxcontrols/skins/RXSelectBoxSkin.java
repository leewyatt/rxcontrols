package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXListCell;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.RXSelectBox;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.RXScrollAlignment;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.internal.popup.AnchorFocusWatch;
import io.github.leewyatt.rxcontrols.internal.popup.PopupSupport;
import io.github.leewyatt.rxcontrols.internal.ripple.RippleDecoration;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.application.Platform;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.WeakListChangeListener;
import javafx.collections.transformation.FilteredList;
import javafx.css.PseudoClass;
import javafx.event.EventTarget;
import javafx.geometry.Orientation;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.SelectionMode;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Callback;
import javafx.util.StringConverter;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Default skin for {@link RXSelectBox}.
 *
 * <p>Renders the collapsed display area (graphic, selection summary, drop
 * arrow), a display-area press ripple, and an anchored popup hosting a
 * virtualized {@link RXListView}. The authoritative selection lives in the
 * control's {@link RXSelectBox#getSelectionModel() model} over the source
 * {@code items}; the popup list carries its own single-selection cursor for
 * keyboard navigation, and a {@link FilteredList} bridges the filtered view back
 * to source indices. Because the cursor never writes the authoritative model and
 * the cells only read it, there is no bidirectional sync loop.</p>
 *
 * <p>When searchable, opening the popup moves key focus into the editable search
 * field (a real {@link RXTextField} bidirectionally bound to {@code searchText}, so
 * it shows a caret and takes typed input natively); {@code Up}/{@code Down} move the
 * list cursor, {@code Enter} activates it, and {@code Escape} closes, all intercepted
 * on the field before its text behavior. When not searchable the popup has no
 * focusable content, so focus stays on the control and the same navigation runs from
 * the control's own key handler.</p>
 *
 * @param <T> the item type
 */
public class RXSelectBoxSkin<T> extends RXSkinBase<RXSelectBox<T>> {

    private static final double DEFAULT_PREF_WIDTH = 150.0;
    private static final double POPUP_CELL_SIZE = 34.0;
    private static final double POPUP_VERTICAL_GAP = 4.0;

    private static final PseudoClass EMPTY = PseudoClass.getPseudoClass("empty");
    private static final PseudoClass SHOWING = PseudoClass.getPseudoClass("showing");
    private static final PseudoClass SINGLE = PseudoClass.getPseudoClass("single");
    private static final PseudoClass MULTIPLE = PseudoClass.getPseudoClass("multiple");
    private static final PseudoClass READONLY = PseudoClass.getPseudoClass("readonly");
    private static final PseudoClass SEARCHABLE = PseudoClass.getPseudoClass("searchable");
    private static final PseudoClass FILTERED = PseudoClass.getPseudoClass("filtered");

    // ==================== Display nodes ====================

    private final HBox display = new HBox();
    private final StackPane graphicSlot = new StackPane();
    private final Label summaryLabel = new Label();
    private final StackPane arrowButton = new StackPane();
    private final Region arrow = new Region();
    private final RippleDecoration ripple;

    // ==================== Popup nodes ====================

    private final VBox container = new VBox();
    private final RXTextField searchField = new RXTextField();
    private final StackPane headerSlot = new StackPane();
    // Sized when layout asks, as the native combo box list is, so the CSS padding,
    // border and row height in effect at that moment are what count.
    private final RXListView<T> popupList = new RXListView<>() {
        // The popup takes the trigger's width, or more if its header, footer or action
        // buttons need it. A virtualized list measures no items, so its default width
        // would only widen the popup past the trigger.
        @Override
        protected double computePrefWidth(double height) {
            return minWidth(height);
        }

        // An empty list takes its placeholder's height, so when that height follows the
        // width (wrapping text), the list's does too and parents measure it at its width.
        @Override
        public Orientation getContentBias() {
            Node placeholder = getPlaceholder();
            return placeholder == null ? null : placeholder.getContentBias();
        }

        @Override
        protected double computePrefHeight(double width) {
            return popupListPrefHeight(width);
        }
    };
    private final HBox actions = new HBox();
    private final RXButton clearButton = new RXButton();
    private final RXButton selectAllButton = new RXButton();
    private final StackPane footerSlot = new StackPane();
    private final PopupSupport popupSupport;
    private final AnchorFocusWatch focusWatch = new AnchorFocusWatch(this::closeForFocusMove);

    // ==================== Data bridge ====================

    private final ObservableList<T> backing = FXCollections.observableArrayList();
    private final FilteredList<T> filtered = new FilteredList<>(backing);

    private ObservableList<T> observedItems;
    private final ListChangeListener<T> itemsContentListener = this::applyItemsChange;
    private final WeakListChangeListener<T> weakItemsContentListener =
            new WeakListChangeListener<>(itemsContentListener);

    private MultipleSelectionModel<T> observedModel;
    private final InvalidationListener selectionContentListener = obs -> updateDisplay();
    private final WeakInvalidationListener weakSelectionContentListener =
            new WeakInvalidationListener(selectionContentListener);

    private final ListChangeListener<T> filteredListener = change -> invalidatePopupHeight();
    private final WeakListChangeListener<T> weakFilteredListener =
            new WeakListChangeListener<>(filteredListener);

    private boolean popupWasShowing;
    /** Set while the popup closes because the focus of the control's window moved on. */
    private boolean focusMovedAway;

    // ==================== Construction ====================

    /**
     * Creates the skin.
     *
     * @param control the select box
     */
    public RXSelectBoxSkin(RXSelectBox<T> control) {
        super(control);

        buildDisplay(control);
        buildPopup();

        ripple = new RippleDecoration(display, control.rippleEnabledProperty(),
                control.stateOverlayEnabledProperty(), control.rippleFillProperty(),
                control::getRippleOpacity, null, null);
        ripple.getLayer().setManaged(false);
        display.getChildren().add(0, ripple.getLayer());

        popupSupport = new PopupSupport(container);
        popupSupport.setPopupStyleClass("rx-select-box-popup");
        popupSupport.setOffset(0.0, POPUP_VERTICAL_GAP);
        // The popup's own Escape auto-hide leaves the key event unconsumed, so it would go
        // on to fire a dialog's cancel button; the control closes and consumes it instead.
        popupSupport.setHideOnEscape(false);
        popupSupport.setOnHidden(this::onPopupHidden);

        getChildren().setAll(display);

        registerListeners(control);

        rebindItems();
        rebindModel();
        updateGraphic();
        updateDisplay();
        updateHeader();
        updateFooter();
        updateActions();
        updateFilter();
        updatePseudoClasses();
        syncPopupShowing();
    }

    private void buildDisplay(RXSelectBox<T> control) {
        display.getStyleClass().add("display");
        display.setAlignment(Pos.CENTER_LEFT);

        graphicSlot.getStyleClass().add("graphic-slot");

        summaryLabel.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(summaryLabel, Priority.ALWAYS);

        arrow.getStyleClass().add("arrow");
        RXSizing.lockToPrefSize(arrow);
        arrow.setMouseTransparent(true);
        arrowButton.getStyleClass().add("arrow-button");
        arrowButton.setMouseTransparent(true);
        arrowButton.getChildren().add(arrow);

        display.getChildren().addAll(graphicSlot, summaryLabel, arrowButton);
    }

    private void buildPopup() {
        container.getStyleClass().add("container");

        Region searchIcon = new Region();
        searchIcon.getStyleClass().add("search-icon");
        RXSizing.lockToPrefSize(searchIcon);
        searchIcon.setMouseTransparent(true);
        searchField.setLeading(searchIcon);
        // Like the list, the search field should not widen the popup past the trigger:
        // the default twelve columns would.
        searchField.setPrefColumnCount(1);

        headerSlot.getStyleClass().add("header-slot");
        footerSlot.getStyleClass().add("footer-slot");

        popupList.setFocusTraversable(false);
        popupList.setFixedCellSize(POPUP_CELL_SIZE);
        popupList.setItems(filtered);
        popupList.setSelectionMode(SelectionMode.SINGLE);
        // The list's selection only follows the keyboard cursor; the cells mark what the
        // select box has selected. Bound, so a stylesheet cannot give the list marks of
        // its own that contradict the cells.
        disposer.registerBinding(popupList.selectionVisualModeProperty(),
                Bindings.createObjectBinding(() -> RXListView.SelectionVisualMode.ROW));
        VBox.setVgrow(popupList, Priority.ALWAYS);

        clearButton.getStyleClass().add("clear-button");
        clearButton.setFocusTraversable(false);
        selectAllButton.getStyleClass().add("select-all-button");
        selectAllButton.setFocusTraversable(false);
        actions.getStyleClass().add("actions");
        actions.getChildren().addAll(clearButton, selectAllButton);

        container.getChildren().addAll(searchField, headerSlot, popupList, actions, footerSlot);
    }

    // ==================== Listener wiring ====================

    private void registerListeners(RXSelectBox<T> control) {
        disposer.registerListener(control.showingProperty(), this::syncPopupShowing);
        disposer.registerListener(control.itemsProperty(), this::rebindItems);
        disposer.registerListener(control.selectionModelProperty(), this::rebindModel);
        disposer.registerListener(control.selectionModeProperty(), this::onModeChanged);
        disposer.registerListener(control.searchTextProperty(), this::onSearchChanged);
        disposer.registerListener(control.filterFactoryProperty(), this::updateFilter);
        disposer.registerListener(control.searchableProperty(), this::onSearchableChanged);
        disposer.registerListener(control.readOnlyProperty(), this::onReadOnlyChanged);
        disposer.registerListener(control.promptTextProperty(), this::updateDisplay);
        disposer.registerListener(control.converterProperty(), this::onConverterChanged);
        disposer.registerListener(control.selectedItemsConverterProperty(), this::updateDisplay);
        disposer.registerListener(control.graphicProperty(), this::updateGraphic);
        disposer.registerListener(control.popupHeaderProperty(), this::updateHeader);
        disposer.registerListener(control.popupFooterProperty(), this::updateFooter);
        disposer.registerListener(control.visibleRowCountProperty(), this::invalidatePopupHeight);
        disposer.registerListener(control.clearButtonVisibleProperty(), this::updateActions);
        disposer.registerListener(control.selectAllButtonVisibleProperty(), this::updateActions);
        disposer.registerListener(control.disabledProperty(), this::onDisabledChanged);
        disposer.registerListener(control.sectionKeyFactoryProperty(), this::invalidatePopupHeight);
        disposer.registerListener(popupList.sectionHeadersVisibleProperty(), this::invalidatePopupHeight);
        disposer.registerListener(popupList.sectionHeaderHeightProperty(), this::invalidatePopupHeight);
        disposer.registerListener(popupList.sectionSpacingProperty(), this::invalidatePopupHeight);
        disposer.registerListener(popupList.fixedCellSizeProperty(), this::invalidatePopupHeight);

        filtered.addListener(weakFilteredListener);

        disposer.registerBinding(popupList.converterProperty(), control.converterProperty());
        disposer.registerBinding(popupList.placeholderProperty(), control.placeholderProperty());
        disposer.registerBinding(popupList.sectionKeyFactoryProperty(), control.sectionKeyFactoryProperty());
        // The search field is the editable source of the query: bind bidirectionally so
        // both typing and a programmatic setSearchText() stay in sync.
        searchField.textProperty().bindBidirectional(control.searchTextProperty());
        disposer.registerDisposeTask(
                () -> searchField.textProperty().unbindBidirectional(control.searchTextProperty()));
        disposer.registerBinding(searchField.promptTextProperty(), control.searchPromptTextProperty());
        disposer.registerBinding(searchField.visibleProperty(), control.searchableProperty());
        disposer.registerBinding(searchField.managedProperty(), control.searchableProperty());
        disposer.registerBinding(clearButton.textProperty(), control.clearButtonTextProperty());
        disposer.registerBinding(selectAllButton.textProperty(), control.selectAllButtonTextProperty());

        clearButton.setOnAction(event -> control.clearSelection());
        selectAllButton.setOnAction(event -> selectVisibleItems());

        disposer.registerEventHandler(display, MouseEvent.MOUSE_CLICKED, this::onDisplayClicked);
        disposer.registerEventHandler(display, MouseEvent.MOUSE_PRESSED, this::onDisplayPressed);
        disposer.registerEventHandler(display, MouseEvent.MOUSE_RELEASED, event -> ripple.release());
        disposer.registerEventHandler(control, KeyEvent.KEY_PRESSED, this::onKeyPressed);
        disposer.registerEventFilter(searchField, KeyEvent.KEY_PRESSED, this::onSearchFieldKeyPressed);
        disposer.registerEventHandler(popupList, MouseEvent.MOUSE_CLICKED, this::onListClicked);

        disposer.registerDisposeTask(popupSupport::dispose);
        disposer.registerDisposeTask(focusWatch::stop);
        disposer.registerDisposeTask(this::disposeRipple);
        disposer.registerDisposeTask(() -> filtered.removeListener(weakFilteredListener));
        disposer.registerDisposeTask(this::detachItems);
        disposer.registerDisposeTask(this::detachModel);
    }

    private void disposeRipple() {
        ripple.dispose();
        display.getChildren().remove(ripple.getLayer());
    }

    // ==================== Items / backing sync ====================

    private void rebindItems() {
        detachItems();
        observedItems = getSkinnable().getItems();
        if (observedItems != null) {
            observedItems.addListener(weakItemsContentListener);
        }
        syncBacking();
    }

    private void detachItems() {
        if (observedItems != null) {
            observedItems.removeListener(weakItemsContentListener);
            observedItems = null;
        }
    }

    private void syncBacking() {
        ObservableList<T> source = getSkinnable().getItems();
        if (source == null) {
            backing.clear();
        } else {
            backing.setAll(source);
        }
    }

    /**
     * Mirrors one items change into {@code backing} range by range, so the filtered view
     * and the popup list see only what changed instead of a whole-list replacement.
     */
    private void applyItemsChange(ListChangeListener.Change<? extends T> change) {
        while (change.next()) {
            int from = change.getFrom();
            int to = change.getTo();
            if (change.wasPermutated() || change.wasUpdated()) {
                // Updated items are re-set so the filter re-tests them.
                for (int i = from; i < to; i++) {
                    backing.set(i, change.getList().get(i));
                }
            } else {
                if (change.wasRemoved()) {
                    backing.remove(from, from + change.getRemovedSize());
                }
                if (change.wasAdded()) {
                    backing.addAll(from, change.getAddedSubList());
                }
            }
        }
    }

    // ==================== Selection model attach ====================

    private void rebindModel() {
        detachModel();
        observedModel = getSkinnable().getSelectionModel();
        if (observedModel != null) {
            // Coerce null -> SINGLE like the control's own sync paths, so this
            // attach/swap path never leaves the model with a null (MULTIPLE-behaving) mode.
            SelectionMode mode = getSkinnable().getSelectionMode();
            observedModel.setSelectionMode(mode == null ? SelectionMode.SINGLE : mode);
            observedModel.getSelectedItems().addListener(weakSelectionContentListener);
        }
        // Rebuild cells so their per-cell listeners re-attach to the new model.
        popupList.setCellFactory(view -> new SelectionCell<>(getSkinnable(), filtered));
        updateDisplay();
        updateActions();
    }

    private void detachModel() {
        if (observedModel != null) {
            observedModel.getSelectedItems().removeListener(weakSelectionContentListener);
            observedModel = null;
        }
    }

    // ==================== Property reactions ====================

    private void onModeChanged() {
        updatePseudoClasses();
        updateActions();
        updateDisplay();
    }

    private void onConverterChanged() {
        updateDisplay();
        // The default filter matches the converter's text, so the visible rows change too.
        updateFilter();
    }

    private void onSearchChanged() {
        updateFilter();
        updatePseudoClasses();
    }

    private void onSearchableChanged() {
        RXSelectBox<T> control = getSkinnable();
        if (!control.isSearchable()) {
            // Turning search off must not leave a stale filter that the user can no
            // longer reach (the search field is hidden): clear the query.
            control.setSearchText("");
            // The search field (which may hold key focus) is now hidden; hand focus to
            // the control so the non-searchable keyboard-navigation path stays reachable.
            if (control.isShowing()) {
                control.requestFocus();
            }
        }
        updatePseudoClasses();
    }

    private void onDisabledChanged() {
        if (getSkinnable().isDisabled()) {
            getSkinnable().hide();
        }
    }

    private void onReadOnlyChanged() {
        // A control turned read-only while its popup is open must close it, so no
        // further UI interaction can change the selection (mirrors the disabled path).
        if (getSkinnable().isReadOnly()) {
            getSkinnable().hide();
        }
        updatePseudoClasses();
    }

    private void updateGraphic() {
        Node graphic = getSkinnable().getGraphic();
        if (graphic == null) {
            graphicSlot.getChildren().clear();
            graphicSlot.setVisible(false);
            graphicSlot.setManaged(false);
        } else {
            graphicSlot.getChildren().setAll(graphic);
            graphicSlot.setVisible(true);
            graphicSlot.setManaged(true);
        }
    }

    private void updateHeader() {
        Node header = getSkinnable().getPopupHeader();
        if (header == null) {
            headerSlot.getChildren().clear();
            headerSlot.setVisible(false);
            headerSlot.setManaged(false);
        } else {
            headerSlot.getChildren().setAll(header);
            headerSlot.setVisible(true);
            headerSlot.setManaged(true);
        }
    }

    private void updateFooter() {
        Node footer = getSkinnable().getPopupFooter();
        if (footer == null) {
            footerSlot.getChildren().clear();
            footerSlot.setVisible(false);
            footerSlot.setManaged(false);
        } else {
            footerSlot.getChildren().setAll(footer);
            footerSlot.setVisible(true);
            footerSlot.setManaged(true);
        }
    }

    private void updateActions() {
        RXSelectBox<T> control = getSkinnable();
        boolean multiple = control.getSelectionMode() == SelectionMode.MULTIPLE;
        boolean showClear = control.isClearButtonVisible();
        boolean showSelectAll = control.isSelectAllButtonVisible() && multiple;
        setVisibleManaged(clearButton, showClear);
        setVisibleManaged(selectAllButton, showSelectAll);
        setVisibleManaged(actions, showClear || showSelectAll);
    }

    /**
     * Adds the rows the popup currently shows to the selection: every item, or only
     * the matches of an active search, so hidden items are never picked unseen.
     */
    private void selectVisibleItems() {
        MultipleSelectionModel<T> model = getSkinnable().getSelectionModel();
        int count = filtered.size();
        if (model == null || model.getSelectionMode() != SelectionMode.MULTIPLE || count == 0) {
            return;
        }
        int[] rest = new int[count - 1];
        for (int i = 1; i < count; i++) {
            rest[i - 1] = filtered.getSourceIndex(i);
        }
        model.selectIndices(filtered.getSourceIndex(0), rest);
    }

    private static void setVisibleManaged(Node node, boolean value) {
        node.setVisible(value);
        node.setManaged(value);
    }

    private void updateDisplay() {
        RXSelectBox<T> control = getSkinnable();
        List<T> selected = control.getSelectedItems();
        int count = selected.size();
        StringConverter<List<T>> converter = control.getSelectedItemsConverter();
        String text;
        if (count == 0) {
            String prompt = control.getPromptText();
            text = prompt == null ? "" : prompt;
        } else if (control.getSelectionMode() == SelectionMode.MULTIPLE && converter != null) {
            text = nullToEmpty(converter.toString(selected));
        } else if (count == 1) {
            text = textOf(selected.get(0));
        } else {
            text = Translations.format("RXSelectBox.selectedCount", String.valueOf(count));
        }
        // The summary is the box's accessible TEXT unless the application set its own;
        // tell a screen reader when it changes.
        boolean changed = !Objects.equals(text, summaryLabel.getText());
        summaryLabel.setText(text);
        if (changed) {
            control.notifyAccessibleAttributeChanged(AccessibleAttribute.TEXT);
        }
        control.pseudoClassStateChanged(EMPTY, count == 0);
    }

    private void updatePseudoClasses() {
        RXSelectBox<T> control = getSkinnable();
        boolean multiple = control.getSelectionMode() == SelectionMode.MULTIPLE;
        control.pseudoClassStateChanged(SHOWING, control.isShowing());
        control.pseudoClassStateChanged(SINGLE, !multiple);
        control.pseudoClassStateChanged(MULTIPLE, multiple);
        control.pseudoClassStateChanged(READONLY, control.isReadOnly());
        control.pseudoClassStateChanged(SEARCHABLE, control.isSearchable());
        String query = control.getSearchText();
        control.pseudoClassStateChanged(FILTERED, query != null && !query.isBlank());
    }

    // ==================== Filtering ====================

    private void updateFilter() {
        RXSelectBox<T> control = getSkinnable();
        String query = control.getSearchText();
        if (query == null || query.isBlank()) {
            filtered.setPredicate(null);
        } else {
            String trimmed = query.trim();
            Function<String, Predicate<T>> factory = control.getFilterFactory();
            Predicate<T> predicate = factory == null ? null : factory.apply(trimmed);
            if (predicate == null) {
                String needle = trimmed.toLowerCase(Locale.ROOT);
                predicate = item -> textOf(item).toLowerCase(Locale.ROOT).contains(needle);
            }
            filtered.setPredicate(predicate);
        }
        resetCursorAfterFilter();
    }

    private void resetCursorAfterFilter() {
        MultipleSelectionModel<T> cursor = popupList.getSelectionModel();
        if (cursor == null) {
            return;
        }
        cursor.clearSelection();
        String query = getSkinnable().getSearchText();
        if (query != null && !query.isBlank() && !filtered.isEmpty()) {
            cursor.select(0);
            popupList.scrollTo(0);
        }
    }

    private void invalidatePopupHeight() {
        popupList.requestLayout();
    }

    private double popupListPrefHeight(double width) {
        double insets = popupList.snappedTopInset() + popupList.snappedBottomInset();
        RXSelectBox<T> control = getSkinnable();
        if (control == null) {
            return insets;
        }
        double cellSize = popupList.getFixedCellSize();
        if (!(cellSize > 0.0)) {
            cellSize = RXListView.DEFAULT_FIXED_CELL_SIZE;
        }
        if (filtered.isEmpty()) {
            // At least a row; the placeholder's own height when it needs more.
            return Math.max(cellSize, placeholderHeight(width)) + insets;
        }
        return visibleRowsExtent(control, cellSize) + insets;
    }

    // The list shows its placeholder across its content area, so a placeholder whose
    // height follows its width is measured at that width. Never narrower than the
    // trigger: the popup is at least that wide, but the popup window is sized at its
    // content's preferred width, which is narrower because the list asks for none.
    private double placeholderHeight(double listWidth) {
        Node placeholder = popupList.getPlaceholder();
        RXSelectBox<T> control = getSkinnable();
        if (placeholder == null || control == null) {
            return 0.0;
        }
        double width = -1.0;
        double outerWidth = Math.max(listWidth, control.getWidth());
        if (placeholder.getContentBias() == Orientation.HORIZONTAL && outerWidth > 0.0) {
            width = Math.max(0.0, outerWidth - popupList.snappedLeftInset() - popupList.snappedRightInset());
        }
        return popupList.snapSizeY(Math.max(placeholder.minHeight(width), placeholder.prefHeight(width)));
    }

    /**
     * Height of the first {@code visibleRowCount} rows. A section header counts as
     * a row, as the native combo box counts every row it shows, so headers never
     * make the popup taller than the row count.
     */
    private double visibleRowsExtent(RXSelectBox<T> control, double cellSize) {
        int maxRows = Math.max(1, control.getVisibleRowCount());
        Callback<T, Object> keyFactory = popupList.isSectionHeadersVisible() ? control.getSectionKeyFactory() : null;
        double extent = 0.0;
        int rows = 0;
        Object previousKey = null;
        for (int i = 0; i < filtered.size() && rows < maxRows; i++) {
            if (keyFactory != null) {
                Object key = keyFactory.call(filtered.get(i));
                if (i == 0 || !Objects.equals(key, previousKey)) {
                    // Spacing goes before every section but the first.
                    extent += (i == 0 ? 0.0 : popupList.getSectionSpacing()) + popupList.getSectionHeaderHeight();
                    rows++;
                    if (rows == maxRows) {
                        break;
                    }
                }
                previousKey = key;
            }
            extent += cellSize;
            rows++;
        }
        return extent;
    }

    // ==================== Popup show / hide ====================

    private void syncPopupShowing() {
        RXSelectBox<T> control = getSkinnable();
        boolean showing = control.isShowing();
        if (showing) {
            prepareForShow();
            popupSupport.show(control);
            if (popupSupport.isShowing()) {
                focusWatch.watch(control);
                if (control.isSearchable()) {
                    // Move focus into the editable search field so it shows a caret and
                    // takes typed input directly. The popup window legitimately holds key
                    // focus; runLater lets the popup window realize first.
                    Platform.runLater(searchField::requestFocus);
                }
            }
        } else {
            // If focus was inside the popup (search field), hand it back to the control
            // so keyboard interaction continues; an outside auto-hide leaves it alone.
            boolean popupHadFocus = searchField.isFocused() && !focusMovedAway;
            popupSupport.hide();
            // Only a real open -> closed transition clears the query; the initial sync at
            // skin installation must keep a search text the application set beforehand.
            if (popupWasShowing && control.isClearSearchOnHide()) {
                control.setSearchText("");
            }
            if (popupHadFocus) {
                control.requestFocus();
            }
        }
        popupWasShowing = showing;
        updatePseudoClasses();
    }

    private void prepareForShow() {
        MultipleSelectionModel<T> model = getSkinnable().getSelectionModel();
        MultipleSelectionModel<T> cursor = popupList.getSelectionModel();
        if (cursor == null) {
            return;
        }
        // Reveal the lead selection by its exact source index (handles duplicate
        // values correctly), mapped through the filter to a view row.
        int sourceIndex = model == null ? -1 : model.getSelectedIndex();
        int viewIndex = sourceIndex < 0 ? -1 : filtered.getViewIndex(sourceIndex);
        if (viewIndex >= 0) {
            cursor.select(viewIndex);
            popupList.scrollTo(viewIndex, RXScrollAlignment.CENTER);
        } else {
            cursor.clearSelection();
        }
    }

    private void onPopupHidden() {
        focusWatch.stop();
        getSkinnable().hide();
    }

    // Closes the way a press outside does and leaves the focus where it was moved.
    // The search field still reads as focused here: a popup window counts as
    // unfocused only after its hidden event.
    private void closeForFocusMove() {
        focusMovedAway = true;
        try {
            popupSupport.hide();
        } finally {
            focusMovedAway = false;
        }
    }

    // ==================== Mouse ====================

    private void onDisplayClicked(MouseEvent event) {
        RXSelectBox<T> control = getSkinnable();
        if (event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        control.requestFocus();
        if (control.isReadOnly()) {
            event.consume();
            return;
        }
        if (control.isShowing()) {
            control.hide();
        } else {
            control.show();
        }
        event.consume();
    }

    private void onDisplayPressed(MouseEvent event) {
        RXSelectBox<T> control = getSkinnable();
        if (event.getButton() != MouseButton.PRIMARY
                || !control.isRippleEnabled() || control.isDisabled() || control.isReadOnly()) {
            return;
        }
        Point2D local = display.sceneToLocal(event.getSceneX(), event.getSceneY());
        ripple.press(local.getX(), local.getY(), false);
    }

    private void onListClicked(MouseEvent event) {
        if (event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        if (getSkinnable().isReadOnly() || getSkinnable().isDisabled()) {
            return;
        }
        RXListCell<T> cell = enclosingCell(event.getTarget());
        if (cell == null || cell.isEmpty()) {
            return;
        }
        // Do not pull focus back to the control here: a searchable popup keeps key
        // focus in the search field (so multi-select stays type-to-filter after a
        // click), and a non-searchable popup already holds focus on the control. The
        // single-select close path returns focus to the control on hide.
        int viewIndex = cell.getIndex();
        MultipleSelectionModel<T> cursor = popupList.getSelectionModel();
        if (cursor != null && viewIndex >= 0) {
            cursor.select(viewIndex);
        }
        activate(viewIndex);
    }

    @SuppressWarnings("unchecked")
    private RXListCell<T> enclosingCell(EventTarget target) {
        if (!(target instanceof Node)) {
            return null;
        }
        Node node = (Node) target;
        while (node != null) {
            if (node instanceof RXListCell) {
                return (RXListCell<T>) node;
            }
            node = node.getParent();
        }
        return null;
    }

    // ==================== Keyboard ====================

    /**
     * Key handling on the control itself. When searchable, the popup's editable
     * search field owns key focus while open, so this only opens the popup on
     * Down/Up (closed) and drives navigation when the popup is not searchable (no
     * focusable content, so focus stays on the control).
     */
    private void onKeyPressed(KeyEvent event) {
        RXSelectBox<T> control = getSkinnable();
        if (control.isDisabled() || control.isReadOnly()) {
            return;
        }
        KeyCode code = event.getCode();
        if (!control.isShowing()) {
            // Down / Up / F4 open the popup (ComboBox convention). Enter and other keys
            // are left to bubble so an enclosing form's default button still sees them.
            if (code == KeyCode.DOWN || code == KeyCode.UP || code == KeyCode.F4) {
                control.show();
                pressRippleCentered();
                event.consume();
            }
            return;
        }
        if (handleNavigationKey(code)) {
            event.consume();
        }
    }

    /**
     * Navigation shared by the control (non-searchable popup) and the search field
     * (searchable popup). Returns whether the key was a navigation key.
     */
    private boolean handleNavigationKey(KeyCode code) {
        switch (code) {
            case ESCAPE:
            case F4:
                getSkinnable().hide();
                return true;
            case UP:
                moveCursor(-1);
                return true;
            case DOWN:
                moveCursor(1);
                return true;
            case ENTER:
                activateCursor();
                return true;
            default:
                return false;
        }
    }

    /**
     * Key focus lives in the editable search field while a searchable popup is open;
     * intercept navigation keys before the text field's own behavior and let all
     * other keys (letters, backspace, caret movement) edit the query natively.
     */
    private void onSearchFieldKeyPressed(KeyEvent event) {
        if (handleNavigationKey(event.getCode())) {
            event.consume();
        }
    }

    private void moveCursor(int delta) {
        MultipleSelectionModel<T> cursor = popupList.getSelectionModel();
        int count = filtered.size();
        if (cursor == null || count == 0) {
            return;
        }
        int current = cursor.getSelectedIndex();
        int next;
        if (current < 0) {
            next = delta > 0 ? 0 : count - 1;
        } else {
            next = clampIndex(current + delta, count);
        }
        cursor.select(next);
        popupList.scrollTo(next);
    }

    private void activateCursor() {
        MultipleSelectionModel<T> cursor = popupList.getSelectionModel();
        if (cursor == null) {
            return;
        }
        int viewIndex = cursor.getSelectedIndex();
        if (viewIndex < 0 && !filtered.isEmpty()) {
            viewIndex = 0;
        }
        activate(viewIndex);
    }

    private void activate(int viewIndex) {
        if (viewIndex < 0 || viewIndex >= filtered.size()) {
            return;
        }
        RXSelectBox<T> control = getSkinnable();
        MultipleSelectionModel<T> model = control.getSelectionModel();
        if (model == null) {
            return;
        }
        int sourceIndex = filtered.getSourceIndex(viewIndex);
        if (sourceIndex < 0) {
            return;
        }
        if (control.getSelectionMode() == SelectionMode.MULTIPLE) {
            if (model.isSelected(sourceIndex)) {
                model.clearSelection(sourceIndex);
            } else {
                model.select(sourceIndex);
            }
        } else {
            model.clearAndSelect(sourceIndex);
            if (control.isHideOnSelect()) {
                control.hide();
            }
        }
    }

    private void pressRippleCentered() {
        RXSelectBox<T> control = getSkinnable();
        if (!control.isRippleEnabled() || control.isDisabled() || control.isReadOnly()) {
            return;
        }
        ripple.press(0.0, 0.0, true);
        ripple.release();
    }

    // ==================== Layout ====================

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren(double x, double y, double w, double h) {
        display.resizeRelocate(x, y, w, h);
        ripple.layout(display.getWidth(), display.getHeight());
    }

    // A fixed width rather than the summary's, so the box keeps its width while the selection
    // changes and a long summary is cut short. Only fixed parts that need more room than the
    // default (a wide graphic, the arrow) widen it.
    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        double content = Math.max(DEFAULT_PREF_WIDTH, display.minWidth(-1));
        return leftInset + content + rightInset;
    }

    // The box's own preferred width, as in ComboBoxBaseSkin: a parent does not stretch it
    // unless its maximum width is raised.
    /** {@inheritDoc} */
    @Override
    protected double computeMaxWidth(double height, double topInset, double rightInset,
                                     double bottomInset, double leftInset) {
        return getSkinnable().prefWidth(height);
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset,
                                       double bottomInset, double leftInset) {
        return topInset + display.prefHeight(-1) + bottomInset;
    }

    // The box's own preferred height rather than the content's, as in ComboBoxBaseSkin:
    // a height set on the box in code or CSS must size it.
    /** {@inheritDoc} */
    @Override
    protected double computeMaxHeight(double width, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return getSkinnable().prefHeight(width);
    }

    // The summary's baseline: the display row centers it and, not being baseline aligned,
    // reports no baseline of its own.
    /** {@inheritDoc} */
    @Override
    protected double computeBaselineOffset(double topInset, double rightInset, double bottomInset,
                                           double leftInset) {
        double rowHeight = getSkinnable().prefHeight(-1) - topInset - bottomInset;
        return topInset + Baselines.inRow(display, summaryLabel, rowHeight);
    }

    /** {@inheritDoc} */
    @Override
    protected void disposeSkin() {
        clearButton.setOnAction(null);
        selectAllButton.setOnAction(null);
    }

    // ==================== Accessibility ====================

    /**
     * {@inheritDoc}
     */
    @Override
    protected Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
        if (attribute == AccessibleAttribute.TEXT) {
            return summaryLabel.getText();
        }
        return super.queryAccessibleAttribute(attribute, parameters);
    }

    // ==================== Helpers ====================

    private String textOf(T item) {
        StringConverter<T> converter = getSkinnable().getConverter();
        if (converter != null) {
            return nullToEmpty(converter.toString(item));
        }
        return item == null ? "" : item.toString();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static int clampIndex(int index, int count) {
        if (index < 0) {
            return 0;
        }
        if (index >= count) {
            return count - 1;
        }
        return index;
    }

    // ==================== Custom multi/single cell ====================

    /**
     * List cell that renders a leading membership indicator (checkbox in
     * multiple mode, checkmark in single mode) driven by the authoritative
     * selection model, mapped through the filtered view to source indices.
     */
    private static final class SelectionCell<T> extends RXListCell<T> {

        private static final PseudoClass CELL_CHECKED = PseudoClass.getPseudoClass("checked");
        private static final PseudoClass CELL_MULTIPLE = PseudoClass.getPseudoClass("multiple");

        private final RXSelectBox<T> selectBox;
        private final FilteredList<T> filtered;
        private final StackPane box = new StackPane();
        private final Region mark = new Region();
        private final InvalidationListener refresher = obs -> refreshIndicator();

        SelectionCell(RXSelectBox<T> selectBox, FilteredList<T> filtered) {
            this.selectBox = selectBox;
            this.filtered = filtered;

            mark.getStyleClass().add("mark");
            RXSizing.lockToPrefSize(mark);
            mark.setMouseTransparent(true);
            box.getStyleClass().add("box");
            box.setMouseTransparent(true);
            box.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
            box.getChildren().add(mark);

            MultipleSelectionModel<T> model = selectBox.getSelectionModel();
            if (model != null) {
                model.getSelectedIndices().addListener(new WeakInvalidationListener(refresher));
            }
            selectBox.selectionModeProperty().addListener(new WeakInvalidationListener(refresher));
        }

        @Override
        protected void updateItem(T item, boolean empty) {
            super.updateItem(item, empty);
            if (empty) {
                setText(null);
                setGraphic(null);
                return;
            }
            setText(primaryText(item));
            setGraphic(box);
            refreshIndicator();
        }

        private void refreshIndicator() {
            boolean multiple = selectBox.getSelectionMode() == SelectionMode.MULTIPLE;
            box.pseudoClassStateChanged(CELL_MULTIPLE, multiple);
            boolean checked = false;
            MultipleSelectionModel<T> model = selectBox.getSelectionModel();
            int viewIndex = getIndex();
            if (model != null && viewIndex >= 0 && viewIndex < filtered.size()) {
                int sourceIndex = filtered.getSourceIndex(viewIndex);
                checked = sourceIndex >= 0 && model.isSelected(sourceIndex);
            }
            box.pseudoClassStateChanged(CELL_CHECKED, checked);
        }
    }
}
