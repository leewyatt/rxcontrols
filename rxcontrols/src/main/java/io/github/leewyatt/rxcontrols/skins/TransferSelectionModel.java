package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXIndexedSelectionModel;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.internal.IndexedSelectionMutationGuard;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collection;
import java.util.List;

/** Restricts marking without preventing keyboard navigation to a restricted row. */
final class TransferSelectionModel<T> extends RXIndexedSelectionModel<T> {

    private BitSet eligible = new BitSet();

    TransferSelectionModel(RXListView<T> list) {
        super(list.itemsProperty());
    }

    void replaceEligibility(BitSet indices) {
        eligible = indices;
    }

    boolean allows(int index) {
        return index >= 0 && eligible.get(index);
    }

    /** {@inheritDoc} */
    @Override
    public void select(int index) {
        if (index < 0 || allows(index)) {
            super.select(index);
        }
    }

    /** {@inheritDoc} */
    @Override
    public void clearAndSelect(int index) {
        if (allows(index)) {
            super.clearAndSelect(index);
        }
    }

    /** {@inheritDoc} */
    @Override
    public void selectIndices(int index, int... indices) {
        List<Integer> next = new ArrayList<>(getSelectedIndices());
        int lead = getSelectedIndex();
        if (allows(index)) {
            next.add(index);
            lead = index;
        }
        if (indices != null) {
            for (int candidate : indices) {
                if (allows(candidate)) {
                    next.add(candidate);
                    lead = candidate;
                }
            }
        }
        super.clearAndSelectIndices(next, lead);
    }

    /** {@inheritDoc} */
    @Override
    public void selectAll() {
        super.clearAndSelectIndices(eligible.stream().boxed().toList(), eligible.length() - 1);
    }

    /** {@inheritDoc} */
    @Override
    public void clearAndSelectRange(int start, int end) {
        // Shift gestures have already placed the cursor. As with an items change,
        // a fallback selection lead must not pull it off a restricted endpoint.
        IndexedSelectionMutationGuard.enter(this);
        try {
            super.clearAndSelectRange(start, end);
        } finally {
            IndexedSelectionMutationGuard.exit(this);
        }
    }

    /** {@inheritDoc} */
    @Override
    public void clearAndSelectIndices(Collection<Integer> indices, int lead) {
        List<Integer> filtered = indices == null ? List.of() :
                indices.stream().filter(i -> i != null && allows(i)).toList();
        super.clearAndSelectIndices(filtered, lead);
    }
}
