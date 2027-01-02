package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.internal.number.NumberTextFormatter;
import javafx.event.EventHandler;
import javafx.event.EventTarget;
import javafx.scene.Parent;
import javafx.scene.control.Cell;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuButton;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.TreeTableView;
import javafx.scene.control.TreeView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.stage.PopupWindow;
import javafx.stage.Window;

import java.util.function.Predicate;

/**
 * Closes an overlay (a popover, a dialog, a drawer, a tour) on Escape, after the
 * focused control has had its turn. A drop-down open in that control closes first,
 * and an edit it has not committed is reverted first; both use up the key. Only an
 * Escape nothing has used closes the overlay, so the overlay takes it in a handler,
 * on the way back up.
 *
 * <p>Some JavaFX controls use up every Escape, also when they have nothing to do with
 * it, so the handler would never see an Escape from them. The filter closes the
 * overlay before such a control while it has nothing to do: a {@link TextField} with a
 * {@link TextFormatter} that has nothing to revert, is not in a cell being edited and
 * has no drop-down of its own open, such as autocomplete suggestions (a text area does
 * not use Escape, formatter or not);
 * a {@link ListView} or {@link TreeView}, or an editable {@link TableView} or
 * {@link TreeTableView}, that is not editing a cell; a {@link MenuButton} with its
 * menu closed. A number field of this library is none of them: it lets such an Escape
 * go on.</p>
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
     * Returns the event filter, which closes before a focused control that would use
     * up an Escape it has nothing to do with.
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
        if (isUnusedEscape(event) && idle(target) && closes.test(event)) {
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

    // A control that uses up every Escape, while it has nothing to do with it. While a
    // cell is edited, the view or the cell's editor cancels the edit first. A read-only
    // table leaves Escape alone, and an open menu closes on it.
    private static boolean idle(EventTarget target) {
        if (target instanceof TextField field) {
            return nothingToRevert(field) && !inEditedCell(field) && !ownsShowingPopup(field)
                    && (!(field.getTextFormatter() instanceof NumberTextFormatter<?>) || inIdleView(field));
        }
        if (target instanceof ListView<?> list) {
            return list.getEditingIndex() == -1;
        }
        if (target instanceof TreeView<?> tree) {
            return tree.getEditingItem() == null;
        }
        if (target instanceof TableView<?> table) {
            return table.isEditable() && table.getEditingCell() == null;
        }
        if (target instanceof TreeTableView<?> treeTable) {
            return treeTable.isEditable() && treeTable.getEditingCell() == null;
        }
        if (target instanceof MenuButton button) {
            return !button.isShowing();
        }
        return false;
    }

    // On Escape a text field with a TextFormatter shows the committed value again.
    // Without a value converter there is no committed text to show.
    private static boolean nothingToRevert(TextField field) {
        TextFormatter<?> formatter = field.getTextFormatter();
        if (formatter == null) {
            return false;
        }
        return formatter.getValueConverter() == null
                || committedText(formatter).equals(field.textProperty().getValueSafe());
    }

    // A drop-down of the field itself, such as autocomplete suggestions, that is still
    // showing here handles Escape in the field. JavaFX popups that hide on Escape have
    // already closed before the overlay sees the key.
    private static boolean ownsShowingPopup(TextField field) {
        for (Window window : Window.getWindows()) {
            if (window instanceof PopupWindow popup && popup.isShowing() && popup.getOwnerNode() == field) {
                return true;
            }
        }
        return false;
    }

    // The view around a field uses up the Escape that the field lets go on.
    private static boolean inIdleView(TextField field) {
        for (Parent parent = field.getParent(); parent != null; parent = parent.getParent()) {
            if (idle(parent)) {
                return true;
            }
        }
        return false;
    }

    private static boolean inEditedCell(TextField field) {
        for (Parent parent = field.getParent(); parent != null; parent = parent.getParent()) {
            if (parent instanceof Cell<?> cell && cell.isEditing()) {
                return true;
            }
        }
        return false;
    }

    // JavaFX shows a converter's null as an empty field; compare the same way.
    private static <V> String committedText(TextFormatter<V> formatter) {
        String text = formatter.getValueConverter().toString(formatter.getValue());
        return text == null ? "" : text;
    }
}
