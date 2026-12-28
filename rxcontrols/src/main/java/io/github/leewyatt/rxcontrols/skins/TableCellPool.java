package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXTableCell;
import io.github.leewyatt.rxcontrols.RXTableColumn;
import javafx.scene.Node;
import javafx.util.Callback;
import javafx.util.StringConverter;
import java.util.ArrayDeque;

/**
 * The spare cells of one table, shared by all of its rows. When a column scrolls out of
 * view its cells are released here. Default cells (columns without a cell factory) show
 * whatever column they are bound to, so a released one serves the next default column
 * that needs a cell. Factory cells may be built for their column, so a released one is
 * dropped instead.
 */
final class TableCellPool {

    private final ArrayDeque<RXTableCell<?, ?>> spare = new ArrayDeque<>();
    private int capacity;

    /**
     * Returns a cell for the given column, not yet bound to a row.
     *
     * @param column the column
     * @return an unmanaged cell
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    RXTableCell<?, ?> acquire(RXTableColumn<?, ?> column) {
        Callback factory = column.getCellFactory();
        RXTableCell<?, ?> cell;
        if (factory != null) {
            cell = (RXTableCell<?, ?>) factory.call(column);
        } else {
            cell = spare.poll();
            if (cell == null) {
                cell = new DefaultCell<>();
            }
        }
        cell.setManaged(false);
        return cell;
    }

    /**
     * Unbinds a cell its row no longer shows and keeps it for reuse when it is a default
     * cell and the pool has room. The caller removes it from its parent first.
     *
     * @param cell the cell
     */
    void release(RXTableCell<?, ?> cell) {
        cell.updateTableRow(null);
        cell.updateIndex(-1);
        if (cell instanceof DefaultCell<?, ?> && spare.size() < capacity) {
            spare.push(cell);
        }
    }

    /**
     * Sets how many spare cells the pool keeps; about one viewport of cells covers a
     * full page of horizontal scrolling.
     *
     * @param value the capacity
     */
    void setCapacity(int value) {
        capacity = Math.max(0, value);
        while (spare.size() > capacity) {
            spare.pop();
        }
    }

    /**
     * Drops every spare cell.
     */
    void clear() {
        spare.clear();
    }

    // The table's default cell: the value as text through the column's converter, or a
    // value that is a node as the graphic.
    private static final class DefaultCell<S, T> extends RXTableCell<S, T> {

        @Override
        protected void updateItem(T item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                setGraphic(null);
            } else if (item instanceof Node node) {
                setText(null);
                setGraphic(node);
            } else {
                RXTableColumn<S, T> column = getTableColumn();
                StringConverter<T> converter = column == null ? null : column.getConverter();
                setText(converter != null ? converter.toString(item) : item.toString());
                setGraphic(null);
            }
        }
    }
}
