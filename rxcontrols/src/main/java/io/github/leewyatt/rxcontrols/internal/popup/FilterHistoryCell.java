package io.github.leewyatt.rxcontrols.internal.popup;

import io.github.leewyatt.rxcontrols.RXListCell;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.geometry.Pos;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;

import java.util.Objects;
import java.util.function.Consumer;

/**
 * The built-in row of a filter field's history popup: a history icon, the earlier
 * filter text, and a button that removes the entry. Every sub-node is a field,
 * created once.
 *
 * <p>CSS: style class {@code filter-history-cell} beside the list cell's own; the
 * row's content is {@code .container}, holding {@code .history-icon}, the
 * {@code .label} and {@code .remove-button > .icon}.
 */
final class FilterHistoryCell extends RXListCell<String> {

    private final Region historyIcon = new Region();
    private final Label label = new Label();
    private final Region removeIcon = new Region();
    private final StackPane removeButton = new StackPane(removeIcon);
    private final HBox container = new HBox(historyIcon, label, removeButton);
    private final Consumer<String> onRemove;

    /**
     * Creates an empty row.
     *
     * @param onRemove receives the entry whose remove button was clicked
     */
    FilterHistoryCell(Consumer<String> onRemove) {
        this.onRemove = Objects.requireNonNull(onRemove, "onRemove");
        getStyleClass().add("filter-history-cell");
        setContentDisplay(ContentDisplay.GRAPHIC_ONLY);

        historyIcon.getStyleClass().add("history-icon");
        RXSizing.lockToPrefSize(historyIcon);
        historyIcon.setMouseTransparent(true);
        label.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(label, Priority.ALWAYS);
        removeIcon.getStyleClass().add("icon");
        RXSizing.lockToPrefSize(removeIcon);
        removeIcon.setMouseTransparent(true);
        removeButton.getStyleClass().add("remove-button");
        removeButton.setAccessibleRole(AccessibleRole.BUTTON);
        container.getStyleClass().add("container");
        container.setAlignment(Pos.CENTER_LEFT);

        // The press and the release stay with the button, so the list does not
        // highlight the row whose button is pressed. The click stays with it too:
        // one that reached the list would pick the entry.
        removeButton.addEventHandler(MouseEvent.MOUSE_PRESSED, MouseEvent::consume);
        removeButton.addEventHandler(MouseEvent.MOUSE_RELEASED, MouseEvent::consume);
        removeButton.addEventHandler(MouseEvent.MOUSE_CLICKED, this::onRemoveClicked);
    }

    /**
     * Reads the row as an earlier text, not as plain text.
     *
     * @param attribute  the requested attribute
     * @param parameters optional parameters
     * @return the attribute value
     */
    @Override
    public Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
        if (attribute == AccessibleAttribute.TEXT && !isEmpty() && getItem() != null) {
            return Translations.format("RXSearchField.recentSearch", getItem());
        }
        return super.queryAccessibleAttribute(attribute, parameters);
    }

    @Override
    protected void updateItem(String entry, boolean empty) {
        super.updateItem(entry, empty);
        setText(null);
        if (empty || entry == null) {
            setGraphic(null);
            return;
        }
        label.setText(entry);
        removeButton.setAccessibleText(Translations.format("RXSearchField.removeHistory", entry));
        setGraphic(container);
    }

    private void onRemoveClicked(MouseEvent event) {
        event.consume();
        if (event.getButton() == MouseButton.PRIMARY && !isEmpty() && getItem() != null) {
            onRemove.accept(getItem());
        }
    }
}
