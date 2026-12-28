package io.github.leewyatt.rxcontrols.internal;

import javafx.collections.ModifiableObservableListBase;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * A list that tells nobody about its changes while it is held. They are reported as one change
 * when it is released.
 *
 * @param <E> the element type
 */
public final class HeldList<E> extends ModifiableObservableListBase<E> {

    private final List<E> elements = new ArrayList<>();

    /** Keeps the changes back until the matching {@link #release()}. */
    public void hold() {
        beginChange();
    }

    /** Ends one {@link #hold()} and reports the changes with the last one. */
    public void release() {
        endChange();
    }

    /** {@inheritDoc} */
    @Override
    public E get(int index) {
        return elements.get(index);
    }

    /** {@inheritDoc} */
    @Override
    public int size() {
        return elements.size();
    }

    // The inherited one takes the elements out one by one from the front.
    /** {@inheritDoc} */
    @Override
    public boolean setAll(Collection<? extends E> all) {
        beginChange();
        List<E> old = new ArrayList<>(elements);
        elements.clear();
        elements.addAll(all);
        nextRemove(0, old);
        if (!elements.isEmpty()) {
            nextAdd(0, elements.size());
        }
        modCount++;
        endChange();
        return true;
    }

    /** {@inheritDoc} */
    @Override
    protected void doAdd(int index, E element) {
        elements.add(index, element);
    }

    /** {@inheritDoc} */
    @Override
    protected E doSet(int index, E element) {
        return elements.set(index, element);
    }

    /** {@inheritDoc} */
    @Override
    protected E doRemove(int index) {
        return elements.remove(index);
    }
}
