package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXFilterField;
import io.github.leewyatt.rxcontrols.internal.FilterFieldAccess;
import io.github.leewyatt.rxcontrols.internal.popup.FilterFieldSupport;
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

/**
 * Default skin for {@link RXFilterField}. Builds on {@link RXFieldBaseSkin} and
 * composes built-in nodes with the application's slots: a history button, the
 * search icon with a small arrow, before the leading node, and a clear button
 * after the trailing node. Runs the history popup, the keys and the recording of
 * the text while it is installed.
 */
public class RXFilterFieldSkin extends RXFieldBaseSkin {

    // ==================== Constants ====================

    private static final String CONTAINER_CLASS = "container";

    // ==================== Fields ====================

    private final RXFilterField control;

    /**
     * Relays handed to the base as its leading and trailing nodes: the built-in
     * containers while they hold the application's node or a managed built-in node,
     * else {@code null}.
     */
    private final ObjectProperty<Node> effectiveLeading;
    private final ObjectProperty<Node> effectiveTrailing;

    // Leading container = [historyButton] [user leading].
    private final HBox leadingContainer = new HBox();
    private final Region searchIcon = new Region();
    private final Region arrow = new Region();
    private final HBox historyButton = new HBox(searchIcon, arrow);

    // Trailing container = [user trailing] [clearButton].
    private final HBox trailingContainer = new HBox();
    private final Region clearIcon = new Region();
    private final StackPane clearButton = new StackPane(clearIcon);

    /** Composes the slots once this skin is installed. */
    private ChangeListener<Skin<?>> pendingAttachListener;

    /** Created once this skin is installed. */
    private FilterFieldSupport support;

    // ==================== Constructor ====================

    /**
     * Creates the skin for the given filter field.
     *
     * @param control the filter field
     */
    public RXFilterFieldSkin(RXFilterField control) {
        // The relays must exist before super(...) and cannot reference this.
        this(control, new SimpleObjectProperty<>(), new SimpleObjectProperty<>());
    }

    private RXFilterFieldSkin(RXFilterField control,
                              ObjectProperty<Node> effectiveLeading,
                              ObjectProperty<Node> effectiveTrailing) {
        super(control, effectiveLeading, effectiveTrailing, control.textPaddingProperty());
        this.control = control;
        this.effectiveLeading = effectiveLeading;
        this.effectiveTrailing = effectiveTrailing;

        // The button is the click target; the shapes inside are not.
        searchIcon.getStyleClass().add("search-icon");
        RXSizing.lockToPrefSize(searchIcon);
        searchIcon.setMouseTransparent(true);
        arrow.getStyleClass().add("arrow");
        RXSizing.lockToPrefSize(arrow);
        arrow.setMouseTransparent(true);
        historyButton.getStyleClass().add("history-button");
        historyButton.setAlignment(Pos.CENTER);
        leadingContainer.getStyleClass().add(CONTAINER_CLASS);
        leadingContainer.setAlignment(Pos.CENTER);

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
        disposer.registerListener(control.trailingProperty(), this::updateTrailing);
        disposer.registerListener(control.clearableProperty(), this::updateTrailing);
        disposer.registerListener(control.editableProperty(), this::onEditableChanged);
        disposer.registerListener(control.textProperty(), this::onTextChanged);
        disposer.registerEventHandler(historyButton, MouseEvent.MOUSE_CLICKED, this::onHistoryClicked);
        disposer.registerEventHandler(historyButton, MouseEvent.MOUSE_PRESSED, this::consumeIfFocusOwner);
        disposer.registerEventHandler(historyButton, MouseEvent.MOUSE_DRAGGED, MouseEvent::consume);
        disposer.registerEventHandler(clearButton, MouseEvent.MOUSE_CLICKED, this::onClearClicked);
        disposer.registerEventHandler(clearButton, MouseEvent.MOUSE_PRESSED, this::consumeIfFocusOwner);
        disposer.registerEventHandler(clearButton, MouseEvent.MOUSE_DRAGGED, MouseEvent::consume);
        // The containers hold the application's slot nodes; give them back.
        disposer.registerDisposeTask(() -> {
            leadingContainer.getChildren().clear();
            trailingContainer.getChildren().clear();
            effectiveLeading.set(null);
            effectiveTrailing.set(null);
        });

        attachSupport();
        updateLeading();
        updateTrailing();
    }

    private void attachSupport() {
        support = new FilterFieldSupport(control, new ControlConfig());
        support.setHistoryCellFactory(control.getHistoryCellFactory());
        support.setVisibleRowCount(control.getVisibleRowCount());
        // Focus stays in the field, so a screen reader learns of the highlighted row from it.
        support.popupContent().setOnHighlightChanged(
                () -> control.notifyAccessibleAttributeChanged(AccessibleAttribute.FOCUS_ITEM));

        // An invalidation listener: a change listener compares the lists by content and
        // misses a new list that holds the same entries. historyReplaced() reads the new
        // list, so the property is valid again for the next replacement.
        disposer.registerListener(control.historyProperty(), support::historyReplaced);
        disposer.registerListener(control.historyCellFactoryProperty(),
                (obs, oldValue, newValue) -> support.setHistoryCellFactory(newValue));
        disposer.registerListener(control.visibleRowCountProperty(),
                (obs, oldValue, newValue) -> support.setVisibleRowCount(newValue.intValue()));
        disposer.registerListener(support.historyAvailableProperty(), this::updateHistoryButton);
        disposer.registerListener(support.popupShowingProperty(), (obs, oldValue, newValue) -> {
            FilterFieldAccess.setPopupShowing(control, newValue);
            // A screen reader leaves the closed popup's row and goes back to the field.
            if (!newValue) {
                control.notifyAccessibleAttributeChanged(AccessibleAttribute.FOCUS_NODE);
            }
        });
        // Registered last, so it runs first on dispose, while the mirror still listens.
        disposer.registerDisposeTask(() -> {
            support.dispose();
            // Disposing the popup keeps its showing state; the control's must not stay on.
            FilterFieldAccess.setPopupShowing(control, false);
        });
    }

    // ==================== Leading: history button ====================

    private void updateLeading() {
        boolean iconVisible = control.isSearchIconVisible();
        historyButton.setManaged(iconVisible);
        historyButton.setVisible(iconVisible);
        updateHistoryButton();
        Node user = control.getLeading();
        leadingContainer.getChildren().clear();
        leadingContainer.getChildren().add(historyButton);
        if (user != null) {
            leadingContainer.getChildren().add(user);
        }
        updateRelay(effectiveLeading, leadingContainer, user != null || iconVisible);
    }

    // The arrow keeps its place while hidden, so the text does not move when the
    // first entry is recorded. Without history to open, a click on the icon goes
    // to the field as a click beside it does.
    private void updateHistoryButton() {
        boolean active = isHistoryActive();
        arrow.setVisible(active);
        historyButton.setMouseTransparent(!active);
    }

    private boolean isHistoryActive() {
        // A bind or unbind that keeps the text shows on the next text change.
        return support.historyAvailableProperty().get() && control.isEditable()
                && !control.textProperty().isBound();
    }

    private void onHistoryClicked(MouseEvent event) {
        if (event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        // The popup is owned by the field, so a press on this button does not
        // auto-hide it: the click alone decides.
        if (support.popupShowingProperty().get()) {
            support.hideHistory();
        } else {
            support.showHistory();
        }
        event.consume();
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

    private void onEditableChanged() {
        updateTrailing();
        updateHistoryButton();
    }

    private void onTextChanged() {
        if (isClearActive() != clearButton.isManaged()) {
            // Binding the text switched the clear button on or off.
            updateTrailing();
        } else {
            updateClearVisual();
        }
        updateHistoryButton();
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

    private void onClearClicked(MouseEvent event) {
        if (event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        control.clear();
        event.consume();
    }

    // Keeps the press away from the editor, which would move the caret or drop the
    // selection. A press on a field that does not own focus yet still reaches it, so
    // the field gains focus as a click inside it does.
    private void consumeIfFocusOwner(MouseEvent event) {
        Scene scene = control.getScene();
        if (scene != null && scene.getFocusOwner() == control) {
            event.consume();
        }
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
     * Opens the history popup (used by {@link RXFilterField#showHistory()}).
     */
    public void showHistory() {
        if (support != null) {
            support.showHistory();
        }
    }

    /**
     * Closes the history popup (used by {@link RXFilterField#hideHistory()}).
     */
    public void hideHistory() {
        if (support != null) {
            support.hideHistory();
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
    private final class ControlConfig implements FilterFieldSupport.Config {

        @Override
        public ObservableList<String> history() {
            return control.getHistory();
        }

        @Override
        public int historyCapacity() {
            return control.getHistoryCapacity();
        }

        @Override
        public boolean recordOnFocusLost() {
            return control.isRecordOnFocusLost();
        }

        @Override
        public boolean clearable() {
            return control.isClearable();
        }
    }
}
