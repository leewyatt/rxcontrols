package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXIndexedSelectionModel;
import io.github.leewyatt.rxcontrols.RXListView;

import java.util.Collection;
import java.util.List;
import java.util.function.IntPredicate;

/** Leaves out the rows that cannot be marked. The keyboard cursor still reaches them. */
final class TransferSelectionModel<T> extends RXIndexedSelectionModel<T> {

    private final RXListView<T> list;
    private final IntPredicate markable;

    TransferSelectionModel(RXListView<T> list, IntPredicate markable) {
        super(list.itemsProperty());
        this.list = list;
        this.markable = markable;
    }

    /** {@inheritDoc} */
    @Override
    public void select(int index) {
        if (index < 0 || markable.test(index)) {
            super.select(index);
        }
    }

    /** {@inheritDoc} */
    @Override
    public void clearAndSelect(int index) {
        if (index < 0 || markable.test(index)) {
            super.clearAndSelect(index);
        } else {
            // In row mode a plain click or arrow has placed the cursor on this row.
            keepingCursor(this::clearSelection);
        }
    }

    /** {@inheritDoc} */
    @Override
    public void selectAll() {
        clearAndSelectRange(0, list.getItems().size());
    }

    /** {@inheritDoc} */
    @Override
    public void clearAndSelectRange(int start, int end) {
        // The gesture has placed the cursor on the end of the range, which may be unmarkable.
        keepingCursor(() -> super.clearAndSelectRange(start, end));
    }

    /** {@inheritDoc} */
    @Override
    public void clearAndSelectIndices(Collection<Integer> indices, int lead) {
        List<Integer> filtered = indices == null ? List.of() :
                indices.stream().filter(i -> i != null && markable.test(i)).toList();
        super.clearAndSelectIndices(filtered, lead);
    }

    /** Changes the marks without moving the keyboard cursor to one of them. */
    void keepingCursor(Runnable change) {
        if (list.getSkin() instanceof RXListViewSkin<?> skin) {
            skin.keepingFocus(change);
        } else {
            change.run();
        }
    }
}
