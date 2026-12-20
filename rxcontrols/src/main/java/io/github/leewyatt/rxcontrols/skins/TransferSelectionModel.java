package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXIndexedSelectionModel;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.internal.IndexedSelectionMutationGuard;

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
    public void selectAll() {
        clearAndSelectRange(0, list.getItems().size());
    }

    /** {@inheritDoc} */
    @Override
    public void clearAndSelectIndices(Collection<Integer> indices, int lead) {
        List<Integer> filtered = indices == null ? List.of() :
                indices.stream().filter(i -> i != null && markable.test(i)).toList();
        super.clearAndSelectIndices(filtered, lead);
    }

    /**
     * Marks rows again after an items change. The list has already placed the keyboard
     * cursor, which follows only a marked row.
     */
    void restore(List<Integer> indices, int cursor) {
        if (indices.contains(cursor)) {
            clearAndSelectIndices(indices, cursor);
            return;
        }
        IndexedSelectionMutationGuard.enter(this);
        try {
            clearAndSelectIndices(indices, cursor);
        } finally {
            IndexedSelectionMutationGuard.exit(this);
        }
    }
}
