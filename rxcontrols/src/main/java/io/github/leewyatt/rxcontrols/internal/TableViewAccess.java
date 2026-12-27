package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXScrollAlignment;
import io.github.leewyatt.rxcontrols.RXTableColumn;
import io.github.leewyatt.rxcontrols.RXTableRow;
import io.github.leewyatt.rxcontrols.RXTableView;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyIntegerProperty;
import java.util.List;

/**
 * Lets the skin of a table, which lives in another package, write the read-only state
 * of the table, its columns and its rows, and take the scroll requests the table records
 * for the next layout pass.
 */
public final class TableViewAccess {

    /**
     * What the table class installs.
     */
    public interface Bridge {

        /**
         * Sets the index of the row holding the keyboard cursor.
         *
         * @param view  the table
         * @param index the focused index, or {@code -1} for none
         */
        void setFocusedIndex(RXTableView<?> view, int index);

        /**
         * Sets the column of the cell holding the keyboard cursor.
         *
         * @param view   the table
         * @param column the focused column, or {@code null} while the cursor is on the
         *               whole row
         */
        void setFocusedColumn(RXTableView<?> view, RXTableColumn<?, ?> column);

        /**
         * Sets the width a column was laid out at.
         *
         * @param column the column
         * @param width  the laid-out width
         */
        void setColumnWidth(RXTableColumn<?, ?> column, double width);

        /**
         * Binds a row to an item of the table's pinned top or pinned bottom items.
         *
         * @param row  the row
         * @param side the pinned side, not {@code NONE}
         * @param item the item
         * @param <S>  the row item type
         */
        <S> void updatePinnedRow(RXTableRow<S> row, RXTableRow.PinnedSide side, S item);

        /**
         * Returns whether a vertical scroll request waits for the next layout pass.
         *
         * @param view the table
         * @return {@code true} if a request is pending
         */
        boolean hasPendingScroll(RXTableView<?> view);

        /**
         * Returns the row index of the pending vertical scroll request.
         *
         * @param view the table
         * @return the row index, or {@code -1} for a pixel delta
         */
        int pendingScrollIndexOf(RXTableView<?> view);

        /**
         * Returns the pixel delta of the pending vertical scroll request.
         *
         * @param view the table
         * @return the pixel delta
         */
        double pendingScrollDeltaOf(RXTableView<?> view);

        /**
         * Returns the alignment of the pending vertical scroll request.
         *
         * @param view the table
         * @return the alignment, never {@code null}
         */
        RXScrollAlignment pendingScrollAlignmentOf(RXTableView<?> view);

        /**
         * Clears the pending vertical scroll request.
         *
         * @param view the table
         */
        void clearPendingScroll(RXTableView<?> view);

        /**
         * Returns the column of the pending horizontal scroll request.
         *
         * @param view the table
         * @return the column, or {@code null} for none
         */
        RXTableColumn<?, ?> pendingScrollColumnOf(RXTableView<?> view);

        /**
         * Clears the pending horizontal scroll request.
         *
         * @param view the table
         */
        void clearPendingColumnScroll(RXTableView<?> view);

        /**
         * Returns the columns waiting for an auto fit, in request order.
         *
         * @param view the table
         * @return a copy of the pending columns
         */
        List<RXTableColumn<?, ?>> pendingAutoFitColumnsOf(RXTableView<?> view);

        /**
         * Clears the pending auto-fit requests.
         *
         * @param view the table
         */
        void clearPendingAutoFit(RXTableView<?> view);

        /**
         * Returns the property holding the cell the table asks its skin to start editing.
         *
         * @param view the table
         * @param <S>  the row item type
         * @return the edit request property; its value is {@code null} for no request
         */
        <S> ObjectProperty<RXTableView.EditingCell<S>> editRequestProperty(RXTableView<S> view);

        /**
         * Sets the cell being edited.
         *
         * @param view the table
         * @param cell the position, or {@code null} for none
         * @param <S>  the row item type
         */
        <S> void setEditingCell(RXTableView<S> view, RXTableView.EditingCell<S> cell);

        /**
         * Returns the count of the commits whose handlers have run.
         *
         * @param view the table
         * @param <S>  the row item type
         * @return the property
         */
        <S> ReadOnlyIntegerProperty handledCommitsProperty(RXTableView<S> view);

        /**
         * Remembers the row of the press in progress.
         *
         * @param view the table
         * @param row  the pressed row, or {@code null} for a press on no row
         * @param <S>  the row item type
         */
        <S> void setPressedRow(RXTableView<S> view, RXTableRow<S> row);

        /**
         * Tells the table that the rows in view are bound to its items.
         *
         * @param view the table
         */
        void rowsBound(RXTableView<?> view);

        /**
         * Tells whether the rows in view are bound to the items as they are now.
         *
         * @param view the table
         * @return {@code false} from a change of the items until the next layout pass
         */
        boolean areRowsBound(RXTableView<?> view);

        /**
         * Returns where the row of the press in progress is now.
         *
         * @param view the table
         * @return the row index, or {@code -1} for no row
         */
        int pressedIndexOf(RXTableView<?> view);

        /**
         * Returns where the item is that the last commit put in the place of the given one.
         *
         * @param view the table
         * @param item the row item of the committed edit
         * @param <S>  the row item type
         * @return the row index, or {@code -1} when the commit did not replace the item
         */
        <S> int replacementIndexOf(RXTableView<S> view, S item);
    }

    private static Bridge bridge;

    private TableViewAccess() {
    }

    /**
     * Installs the bridge. Called once, when the table class is loaded.
     *
     * @param value the bridge
     */
    public static void install(Bridge value) {
        bridge = value;
    }

    /**
     * Sets the index of the row holding the keyboard cursor.
     *
     * @param view  the table
     * @param index the focused index, or {@code -1} for none
     */
    public static void setFocusedIndex(RXTableView<?> view, int index) {
        bridge.setFocusedIndex(view, index);
    }

    /**
     * Sets the column of the cell holding the keyboard cursor.
     *
     * @param view   the table
     * @param column the focused column, or {@code null} while the cursor is on the whole
     *               row
     */
    public static void setFocusedColumn(RXTableView<?> view, RXTableColumn<?, ?> column) {
        bridge.setFocusedColumn(view, column);
    }

    /**
     * Sets the width a column was laid out at.
     *
     * @param column the column
     * @param width  the laid-out width
     */
    public static void setColumnWidth(RXTableColumn<?, ?> column, double width) {
        bridge.setColumnWidth(column, width);
    }

    /**
     * Binds a row to an item of the table's pinned top or pinned bottom items.
     *
     * @param row  the row
     * @param side the pinned side, not {@code NONE}
     * @param item the item
     * @param <S>  the row item type
     */
    public static <S> void updatePinnedRow(RXTableRow<S> row, RXTableRow.PinnedSide side, S item) {
        bridge.updatePinnedRow(row, side, item);
    }

    /**
     * Returns whether a vertical scroll request waits for the next layout pass.
     *
     * @param view the table
     * @return {@code true} if a request is pending
     */
    public static boolean hasPendingScroll(RXTableView<?> view) {
        return bridge.hasPendingScroll(view);
    }

    /**
     * Returns the row index of the pending vertical scroll request, or {@code -1} when
     * the request scrolls by a pixel delta.
     *
     * @param view the table
     * @return the row index, or {@code -1}
     */
    public static int pendingScrollIndexOf(RXTableView<?> view) {
        return bridge.pendingScrollIndexOf(view);
    }

    /**
     * Returns the pixel delta the pending vertical scroll request has accumulated; only
     * meaningful when the row index is {@code -1}.
     *
     * @param view the table
     * @return the pixel delta
     */
    public static double pendingScrollDeltaOf(RXTableView<?> view) {
        return bridge.pendingScrollDeltaOf(view);
    }

    /**
     * Returns where the pending vertical scroll request places its row.
     *
     * @param view the table
     * @return the alignment, never {@code null}
     */
    public static RXScrollAlignment pendingScrollAlignmentOf(RXTableView<?> view) {
        return bridge.pendingScrollAlignmentOf(view);
    }

    /**
     * Clears the pending vertical scroll request once it has been applied.
     *
     * @param view the table
     */
    public static void clearPendingScroll(RXTableView<?> view) {
        bridge.clearPendingScroll(view);
    }

    /**
     * Returns the column the pending horizontal scroll request brings into view.
     *
     * @param view the table
     * @return the column, or {@code null} for none
     */
    public static RXTableColumn<?, ?> pendingScrollColumnOf(RXTableView<?> view) {
        return bridge.pendingScrollColumnOf(view);
    }

    /**
     * Clears the pending horizontal scroll request once it has been applied.
     *
     * @param view the table
     */
    public static void clearPendingColumnScroll(RXTableView<?> view) {
        bridge.clearPendingColumnScroll(view);
    }

    /**
     * Returns the columns waiting for an auto fit, in request order.
     *
     * @param view the table
     * @return a copy of the pending columns
     */
    public static List<RXTableColumn<?, ?>> pendingAutoFitColumnsOf(RXTableView<?> view) {
        return bridge.pendingAutoFitColumnsOf(view);
    }

    /**
     * Clears the pending auto-fit requests once they have been applied.
     *
     * @param view the table
     */
    public static void clearPendingAutoFit(RXTableView<?> view) {
        bridge.clearPendingAutoFit(view);
    }

    /**
     * Returns the property holding the cell the table asks its skin to start editing.
     * The skin clears it once it has started the cell or found that it cannot.
     *
     * @param view the table
     * @param <S>  the row item type
     * @return the edit request property; its value is {@code null} for no request
     */
    public static <S> ObjectProperty<RXTableView.EditingCell<S>> editRequestProperty(RXTableView<S> view) {
        return bridge.editRequestProperty(view);
    }

    /**
     * Sets the cell being edited: to move it with its row item, or to {@code null} to
     * cancel the edit.
     *
     * @param view the table
     * @param cell the position, or {@code null} for none
     * @param <S>  the row item type
     */
    public static <S> void setEditingCell(RXTableView<S> view, RXTableView.EditingCell<S> cell) {
        bridge.setEditingCell(view, cell);
    }

    /**
     * Returns the count of the commits whose handlers have run: the column's handler and
     * those of the event on the table. It changes once per commit, after them.
     *
     * @param view the table
     * @param <S>  the row item type
     * @return the property
     */
    public static <S> ReadOnlyIntegerProperty handledCommitsProperty(RXTableView<S> view) {
        return bridge.handledCommitsProperty(view);
    }

    /**
     * Remembers the row of the press in progress, by its row item. Called before the
     * press does anything that runs application code, which may change the items.
     *
     * @param view the table
     * @param row  the pressed row, or {@code null} for a press on no row
     * @param <S>  the row item type
     */
    public static <S> void setPressedRow(RXTableView<S> view, RXTableRow<S> row) {
        bridge.setPressedRow(view, row);
    }

    /**
     * Tells the table that a layout pass has bound the rows in view to its items as they
     * are now. Between a change of the items and that pass, a row still shows the item
     * and the index it had, and a press on it is a press on that item.
     *
     * @param view the table
     */
    public static void rowsBound(RXTableView<?> view) {
        bridge.rowsBound(view);
    }

    /**
     * Tells whether the rows in view are bound to the items as they are now: whether a
     * layout pass has run since the last change of the items. An edit starts in rows
     * that are, so never while the items tell their listeners of a change.
     *
     * @param view the table
     * @return {@code false} from a change of the items until the next layout pass
     */
    public static boolean areRowsBound(RXTableView<?> view) {
        return bridge.areRowsBound(view);
    }

    /**
     * Returns where the row of the press in progress is now: where its row item is, or
     * the item that a commit made by the press has put in its place.
     *
     * @param view the table
     * @return the row index, or {@code -1} when the press is on no row or its item has
     *         left the items
     */
    public static int pressedIndexOf(RXTableView<?> view) {
        return bridge.pressedIndexOf(view);
    }

    /**
     * Returns where the item is that the last commit put in the place of the given one.
     * A commit replaces the row item when its handlers make one change to the items,
     * which sets a new item at the index of the edited row.
     *
     * @param view the table
     * @param item the row item of the committed edit
     * @param <S>  the row item type
     * @return the row index, or {@code -1} when the commit did not replace the item
     */
    public static <S> int replacementIndexOf(RXTableView<S> view, S item) {
        return bridge.replacementIndexOf(view, item);
    }
}
