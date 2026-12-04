package io.github.leewyatt.rxcontrols.internal;

import javafx.event.EventHandler;
import javafx.event.EventTarget;
import javafx.scene.control.ListView;
import javafx.scene.control.TableView;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.TreeTableView;
import javafx.scene.control.TreeView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;

import java.util.Objects;
import java.util.function.Predicate;

/**
 * Closes an overlay (a popover, a dialog, a drawer, a tour) on Escape, after the
 * focused control has had its turn. A drop-down open in that control closes first,
 * and an edit it has not committed is reverted first; both use up the key. Only an
 * Escape nothing has used closes the overlay, so the overlay takes it in a handler,
 * on the way back up.
 *
 * <p>A text field with a {@link TextFormatter} uses up every Escape, also when it has
 * nothing to revert, so the handler would never see an Escape from it. For that case
 * the filter closes the overlay before the field, when the field has nothing to
 * revert. JavaFX lists, trees and editable tables use up every Escape the same way,
 * so the filter also closes before a {@link ListView}, {@link TreeView},
 * {@link TableView} or {@link TreeTableView} that is not editing a cell.</p>
 *
 * <p>The overlay adds {@link #getFilter()} as a {@code KEY_PRESSED} event filter and
 * {@link #getHandler()} as a {@code KEY_PRESSED} event handler, on a node every key
 * it closes on passes through: the overlay itself, or the scene of a popup.</p>
 */
public final class EscapeCloseSupport {

    private final Predicate<KeyEvent> closes;
    private final Runnable close;
    private final EventHandler<KeyEvent> filter = this::onFiltered;
    private final EventHandler<KeyEvent> handler = this::onHandled;

    /**
     * Creates the filter and the handler of an overlay.
     *
     * @param closes whether an Escape closes the overlay now, for example while it is
     *               showing and closes on Escape
     * @param close  asks the overlay to close
     */
    public EscapeCloseSupport(Predicate<KeyEvent> closes, Runnable close) {
        this.closes = closes;
        this.close = close;
    }

    /**
     * Returns the event filter, which closes before a text field with a
     * {@link TextFormatter} that has nothing to revert, and before a list, tree or
     * table that is not editing.
     *
     * @return the filter, the same instance on every call
     */
    public EventHandler<KeyEvent> getFilter() {
        return filter;
    }

    /**
     * Returns the event handler, which closes on an Escape nothing has used.
     *
     * @return the handler, the same instance on every call
     */
    public EventHandler<KeyEvent> getHandler() {
        return handler;
    }

    private void onFiltered(KeyEvent event) {
        EventTarget target = event.getTarget();
        if (isUnusedEscape(event) && (nothingToRevert(target) || notEditing(target)) && closes.test(event)) {
            event.consume();
            close.run();
        }
    }

    private void onHandled(KeyEvent event) {
        if (isUnusedEscape(event) && closes.test(event)) {
            event.consume();
            close.run();
        }
    }

    // Every filter and handler on a node runs, also after an earlier one has used the key.
    private static boolean isUnusedEscape(KeyEvent event) {
        return event.getEventType() == KeyEvent.KEY_PRESSED && event.getCode() == KeyCode.ESCAPE
                && !event.isConsumed();
    }

    // On Escape a text field with a TextFormatter shows the committed value again.
    // Without a value converter there is no committed text to show.
    private static boolean nothingToRevert(EventTarget target) {
        if (!(target instanceof TextInputControl)) {
            return false;
        }
        TextInputControl field = (TextInputControl) target;
        TextFormatter<?> formatter = field.getTextFormatter();
        if (formatter == null) {
            return false;
        }
        return formatter.getValueConverter() == null || Objects.equals(committedText(formatter), field.getText());
    }

    // While a cell is edited, the view or the cell's editor cancels the edit first.
    private static boolean notEditing(EventTarget target) {
        if (target instanceof ListView<?> list) {
            return list.getEditingIndex() == -1;
        }
        if (target instanceof TreeView<?> tree) {
            return tree.getEditingItem() == null;
        }
        if (target instanceof TableView<?> table) {
            return table.getEditingCell() == null;
        }
        if (target instanceof TreeTableView<?> treeTable) {
            return treeTable.getEditingCell() == null;
        }
        return false;
    }

    // JavaFX shows a converter's null as an empty field; compare the same way.
    private static <V> String committedText(TextFormatter<V> formatter) {
        String text = formatter.getValueConverter().toString(formatter.getValue());
        return text == null ? "" : text;
    }
}
