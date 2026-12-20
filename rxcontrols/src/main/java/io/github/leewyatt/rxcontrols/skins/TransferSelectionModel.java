package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXIndexedSelectionModel;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.internal.IndexedSelectionMutationGuard;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.SimpleObjectProperty;

import java.util.BitSet;
import java.util.Collection;
import java.util.List;

/** Restricts marking without preventing keyboard navigation to a restricted row. */
final class TransferSelectionModel<T> extends RXIndexedSelectionModel<T> {

    private final ObjectProperty<BitSet> eligible = new SimpleObjectProperty<>(new BitSet());

    TransferSelectionModel(RXListView<T> list) {
        super(list.itemsProperty());
    }

    ReadOnlyObjectProperty<BitSet> eligibleProperty() {
        return eligible;
    }

    void replaceEligibility(BitSet indices) {
        eligible.set(indices);
    }

    boolean allows(int index) {
        return index >= 0 && eligible.get().get(index);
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
    public void selectAll() {
        BitSet indices = eligible.get();
        super.clearAndSelectIndices(indices.stream().boxed().toList(), indices.length() - 1);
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
