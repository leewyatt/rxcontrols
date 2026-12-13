package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXCircularProgressIndicator;
import io.github.leewyatt.rxcontrols.RXSearchField;
import io.github.leewyatt.rxcontrols.internal.SearchFieldAccess;
import io.github.leewyatt.rxcontrols.internal.popup.SearchSupport;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.value.ChangeListener;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Skin;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;

import java.util.List;
import java.util.concurrent.CompletionStage;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Default skin for {@link RXSearchField}. Builds on {@link RXFieldBaseSkin} and
 * composes built-in nodes with the application's slots: a search icon, replaced by
 * a loading indicator while a request is in flight, before the leading node, and a
 * clear button after the trailing node. Runs the popup of recent searches and
 * suggestions, the keys and the requests while it is installed.
 *
 * @param <T> the suggestion type
 */
public class RXSearchFieldSkin<T> extends RXFieldBaseSkin {

    // ==================== Constants ====================

    private static final String CONTAINER_CLASS = "container";

    // ==================== Fields ====================

    private final RXSearchField<T> control;

    /**
     * Relays handed to the base as its leading and trailing nodes: the built-in
     * containers while they hold the application's node or a managed built-in node,
     * else {@code null}.
     */
    private final ObjectProperty<Node> effectiveLeading;
    private final ObjectProperty<Node> effectiveTrailing;

    // Leading container = [searchIconWrapper] [user leading].
    private final HBox leadingContainer = new HBox();
    private final Region searchIcon = new Region();
    private final RXCircularProgressIndicator loadingIndicator = new RXCircularProgressIndicator();
    private final StackPane searchIconWrapper = new StackPane(searchIcon, loadingIndicator);

    // Trailing container = [user trailing] [clearButton].
    private final HBox trailingContainer = new HBox();
    private final Region clearIcon = new Region();
    private final StackPane clearButton = new StackPane(clearIcon);

    /** Composes the slots once this skin is installed. */
    private ChangeListener<Skin<?>> pendingAttachListener;

    /** Created once this skin is installed. */
    private SearchSupport<T> support;

    // ==================== Constructor ====================

    /**
     * Creates the skin for the given search field.
     *
     * @param control the search field
     */
    public RXSearchFieldSkin(RXSearchField<T> control) {
        // The relays must exist before super(...) and cannot reference this.
        this(control, new SimpleObjectProperty<>(), new SimpleObjectProperty<>());
    }

    private RXSearchFieldSkin(RXSearchField<T> control,
                              ObjectProperty<Node> effectiveLeading,
                              ObjectProperty<Node> effectiveTrailing) {
        super(control, effectiveLeading, effectiveTrailing, control.textPaddingProperty());
        this.control = control;
        this.effectiveLeading = effectiveLeading;
        this.effectiveTrailing = effectiveTrailing;

        searchIcon.getStyleClass().add("search-icon");
        RXSizing.lockToPrefSize(searchIcon);
        loadingIndicator.getStyleClass().add("loading-indicator");
        RXSizing.lockToPrefSize(loadingIndicator);
        searchIconWrapper.getStyleClass().add("search-icon-wrapper");
        // Decoration only: a click on it reaches the field and places the caret.
        searchIconWrapper.setMouseTransparent(true);
        leadingContainer.getStyleClass().add(CONTAINER_CLASS);
        leadingContainer.setAlignment(Pos.CENTER);

        // A transparent wrapper is the click target; the shape inside is not.
        clearIcon.getStyleClass().add("clear-icon");
        RXSizing.lockToPrefSize(clearIcon);
        clearIcon.setMouseTransparent(true);
        clearButton.getStyleClass().add("builtin-clear-button");
        trailingContainer.getStyleClass().add(CONTAINER_CLASS);
        trailingContainer.setAlignment(Pos.CENTER);

        // A skin that is built but never installed (JavaFX 17 ignores a second skin
        // of the installed class) must not take the application's slot nodes.
        pendingAttachListener = (obs, oldSkin, newSkin) -> {
            if (newSkin == this) {
                control.skinProperty().removeListener(pendingAttachListener);
                pendingAttachListener = null;
                attach();
            } else if (newSkin != null) {
                control.skinProperty().removeListener(pendingAttachListener);
                pendingAttachListener = null;
            }
        };
        control.skinProperty().addListener(pendingAttachListener);
        disposer.registerDisposeTask(() -> {
            if (pendingAttachListener != null) {
                control.skinProperty().removeListener(pendingAttachListener);
                pendingAttachListener = null;
            }
        });
    }

    // ==================== Attach ====================

    private void attach() {
        disposer.registerListener(control.leadingProperty(), this::updateLeading);
        disposer.registerListener(control.searchIconVisibleProperty(), this::updateLeading);
        disposer.registerListener(control.loadingProperty(), this::updateLoadingVisual);
        disposer.registerListener(control.trailingProperty(), this::updateTrailing);
        disposer.registerListener(control.clearableProperty(), this::updateTrailing);
        disposer.registerListener(control.editableProperty(), this::updateTrailing);
        disposer.registerListener(control.textProperty(), this::onTextChanged);
        disposer.registerEventHandler(clearButton, MouseEvent.MOUSE_CLICKED, this::onClearClicked);
        disposer.registerEventHandler(clearButton, MouseEvent.MOUSE_PRESSED, this::onClearPressed);
        disposer.registerEventHandler(clearButton, MouseEvent.MOUSE_DRAGGED, MouseEvent::consume);
        // The containers hold the application's slot nodes; give them back.
        disposer.registerDisposeTask(() -> {
            leadingContainer.getChildren().clear();
            trailingContainer.getChildren().clear();
            effectiveLeading.set(null);
            effectiveTrailing.set(null);
        });

        updateLoadingVisual();
        updateLeading();
        updateTrailing();
        attachSupport();
    }

    private void attachSupport() {
        support = new SearchSupport<>(control, new ControlConfig(), RXSearchField.DEFAULT_REQUEST_DELAY);
        support.setConverter(control.getConverter());
        support.setSuggestionCellFactory(control.getSuggestionCellFactory());
        support.setHistoryCellFactory(control.getHistoryCellFactory());
        support.setErrorContent(control.getErrorContent());
        support.setVisibleRowCount(control.getVisibleRowCount());
        // Focus stays in the field, so a screen reader learns of the highlighted row from it.
        support.popupContent().setOnHighlightChanged(
                () -> control.notifyAccessibleAttributeChanged(AccessibleAttribute.FOCUS_ITEM));

        disposer.registerListener(control.suggestionFactoryProperty(),
                (obs, oldValue, newValue) -> support.suggestionFactoryReplaced());
        // An invalidation listener: a change listener compares the lists by content and
        // misses a new list that holds the same entries. historyReplaced() reads the new
        // list, so the property is valid again for the next replacement.
        disposer.registerListener(control.historyProperty(), support::historyReplaced);
        disposer.registerListener(control.historyFilterFactoryProperty(),
                (obs, oldValue, newValue) -> support.rowsChanged());
        disposer.registerListener(control.historyRowLimitProperty(), (obs, oldValue, newValue) -> support.rowsChanged());
        disposer.registerListener(control.converterProperty(),
                (obs, oldValue, newValue) -> support.setConverter(newValue));
        disposer.registerListener(control.suggestionCellFactoryProperty(),
                (obs, oldValue, newValue) -> support.setSuggestionCellFactory(newValue));
        disposer.registerListener(control.historyCellFactoryProperty(),
                (obs, oldValue, newValue) -> support.setHistoryCellFactory(newValue));
        disposer.registerListener(control.errorContentProperty(),
                (obs, oldValue, newValue) -> support.setErrorContent(newValue));
        disposer.registerListener(control.visibleRowCountProperty(),
                (obs, oldValue, newValue) -> support.setVisibleRowCount(newValue.intValue()));

        disposer.registerListener(support.popupShowingProperty(), (obs, oldValue, newValue) -> {
            SearchFieldAccess.setPopupShowing(control, newValue);
            // A screen reader leaves the closed popup's row and goes back to the field.
            if (!newValue) {
                control.notifyAccessibleAttributeChanged(AccessibleAttribute.FOCUS_NODE);
            }
        });
        disposer.registerListener(support.loadingProperty(),
                (obs, oldValue, newValue) -> SearchFieldAccess.setLoading(control, newValue));
        disposer.registerListener(support.errorProperty(),
                (obs, oldValue, newValue) -> SearchFieldAccess.setError(control, newValue));
        // Registered last, so it runs first on dispose, while the mirrors still listen.
        disposer.registerDisposeTask(() -> {
            support.dispose();
            // Disposing the popup keeps its showing state; the control's must not stay on.
            SearchFieldAccess.setPopupShowing(control, false);
            SearchFieldAccess.setLoading(control, false);
            SearchFieldAccess.setError(control, null);
        });
    }

    // ==================== Leading: search icon and loading indicator ====================

    private void updateLeading() {
        boolean iconVisible = control.isSearchIconVisible();
        searchIconWrapper.setManaged(iconVisible);
        searchIconWrapper.setVisible(iconVisible);
        Node user = control.getLeading();
        leadingContainer.getChildren().clear();
        leadingContainer.getChildren().add(searchIconWrapper);
        if (user != null) {
            leadingContainer.getChildren().add(user);
        }
        updateRelay(effectiveLeading, leadingContainer, user != null || iconVisible);
    }

    // Both stay managed, so the wrapper keeps its width when they swap.
    private void updateLoadingVisual() {
        boolean loading = control.isLoading();
        loadingIndicator.setVisible(loading);
        searchIcon.setVisible(!loading);
    }

    // ==================== Trailing: clear button ====================

    private void updateTrailing() {
        Node user = control.getTrailing();
        trailingContainer.getChildren().clear();
        if (user != null) {
            trailingContainer.getChildren().add(user);
        }
        trailingContainer.getChildren().add(clearButton);
        updateClearVisual();
        updateRelay(effectiveTrailing, trailingContainer, user != null || clearButton.isManaged());
    }

    private void onTextChanged() {
        if (isClearActive() != clearButton.isManaged()) {
            // Binding the text switched the clear button on or off.
            updateTrailing();
        } else {
            updateClearVisual();
        }
    }

    // An empty field keeps the button's width, so the text does not move when the
    // first character is typed.
    private void updateClearVisual() {
        boolean active = isClearActive();
        clearButton.setManaged(active);
        String text = control.getText();
        clearButton.setVisible(active && text != null && !text.isEmpty());
    }

    private boolean isClearActive() {
        // clear() cannot change bound text. Binding usually changes the text, which
        // re-runs this check; a bind or unbind that keeps the text shows on the next
        // text change.
        return control.isClearable() && control.isEditable() && !control.textProperty().isBound();
    }

    // Keeps the press away from the editor, which would move the caret or drop the
    // selection. A press on a field that does not own focus yet still reaches it, so
    // the field gains focus as a click inside it does.
    private void onClearPressed(MouseEvent event) {
        Scene scene = control.getScene();
        if (scene != null && scene.getFocusOwner() == control) {
            event.consume();
        }
    }

    private void onClearClicked(MouseEvent event) {
        if (event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        control.clear();
        event.consume();
    }

    // ==================== Relays ====================

    // The application's node keeps the slot even while it is unmanaged, as in
    // RXTextField, so it shows once it becomes managed again.
    private void updateRelay(ObjectProperty<Node> relay, HBox container, boolean hasContent) {
        Node next = hasContent ? container : null;
        if (relay.get() == next) {
            // The base keeps the same container in its slot; a managed-state change
            // inside it still has to reach the field's size.
            control.requestLayout();
        } else {
            relay.set(next);
        }
    }

    // ==================== Programmatic show / hide ====================

    /**
     * Opens the suggestion popup (used by {@link RXSearchField#showSuggestions()}).
     */
    public void showSuggestions() {
        if (support != null) {
            support.showSuggestions();
        }
    }

    /**
     * Closes the suggestion popup (used by {@link RXSearchField#hideSuggestions()}).
     */
    public void hideSuggestions() {
        if (support != null) {
            support.hideSuggestions();
        }
    }

    // ==================== Accessibility ====================

    /**
     * Answers {@link AccessibleAttribute#FOCUS_ITEM} with the cell of the highlighted
     * row while the popup shows, so a screen reader follows the highlight while focus
     * stays in the field; other attributes as the superclass answers them.
     *
     * @param attribute  the requested attribute
     * @param parameters optional parameters
     * @return the attribute value
     */
    @Override
    protected Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
        if (attribute == AccessibleAttribute.FOCUS_ITEM && support != null && support.popupShowingProperty().get()) {
            Node cell = support.popupContent().highlightedCell();
            if (cell != null) {
                return cell;
            }
        }
        return super.queryAccessibleAttribute(attribute, parameters);
    }

    // ==================== Configuration ====================

    // Read when the behavior needs a value, so these need no listener.
    private final class ControlConfig implements SearchSupport.Config<T> {

        @Override
        public Function<String, CompletionStage<List<T>>> suggestionFactory() {
            return control.getSuggestionFactory();
        }

        @Override
        public Duration requestDelay() {
            return control.getRequestDelay();
        }

        @Override
        public ObservableList<String> history() {
            return control.getHistory();
        }

        @Override
        public int historyCapacity() {
            return control.getHistoryCapacity();
        }

        @Override
        public int historyRowLimit() {
            return control.getHistoryRowLimit();
        }

        @Override
        public Function<String, Predicate<String>> historyFilterFactory() {
            return control.getHistoryFilterFactory();
        }

        @Override
        public boolean clearable() {
            return control.isClearable();
        }
    }
}
