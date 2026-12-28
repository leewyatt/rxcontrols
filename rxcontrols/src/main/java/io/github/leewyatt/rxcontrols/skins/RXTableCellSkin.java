package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXTableCell;
import javafx.scene.control.skin.CellSkinBase;

/**
 * Default skin of {@link RXTableCell}: the cell's text and graphic, laid out as a
 * {@code Labeled}. The row skin sizes and places the cell.
 *
 * @param <S> the row item type
 * @param <T> the cell value type
 */
public class RXTableCellSkin<S, T> extends CellSkinBase<RXTableCell<S, T>> {

    /**
     * Creates the skin.
     *
     * @param cell the cell
     */
    public RXTableCellSkin(RXTableCell<S, T> cell) {
        super(cell);
    }
}
