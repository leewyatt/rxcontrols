package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXTableCell;

/**
 * A cell of the table's row number column: the row's index plus one; empty in a pinned
 * row, whose index is -1.
 *
 * @param <S> the row item type
 */
final class RowNumberCell<S> extends RXTableCell<S, Object> {

    @Override
    protected void updateItem(Object item, boolean empty) {
        super.updateItem(item, empty);
        setText(empty || getIndex() < 0 ? null : Integer.toString(getIndex() + 1));
    }
}
