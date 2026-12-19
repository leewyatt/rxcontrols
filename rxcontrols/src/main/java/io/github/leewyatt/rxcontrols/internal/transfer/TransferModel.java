package io.github.leewyatt.rxcontrols.internal.transfer;

import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * A complete, ordered catalog with one immutable assignment in user order.
 * @param <T> item type
 * @param <K> stable key type
 */
public final class TransferModel<T, K> {

    /** Determines which temporary view state survives a command. */
    public enum Kind {
        LOAD, REPLACE, MOVE, REORDER
    }

    /**
     * Signals a completed edit, including a reload with identical target keys.
     * @param kind command that completed
     * @param revision unique command number within this model
     */
    public record Update(Kind kind, long revision) {
    }

    private final Function<? super T, ? extends K> keyFactory;
    private final ReadOnlyObjectWrapper<List<K>> targetKeys;
    private final ReadOnlyObjectWrapper<Update> update = new ReadOnlyObjectWrapper<>();
    private Map<K, T> catalog = Map.of();
    private long revision;

    /**
     * Creates an empty assignment.
     * @param owner bean owning the result property
     * @param keyFactory extracts a stable key
     * @throws NullPointerException if the key factory is null
     */
    public TransferModel(Object owner, Function<? super T, ? extends K> keyFactory) {
        this.keyFactory = Objects.requireNonNull(keyFactory, "keyFactory");
        targetKeys = new ReadOnlyObjectWrapper<>(owner, "targetKeys", List.of());
    }

    /** @return the immutable catalog in input order */
    public Map<K, T> catalog() {
        return catalog;
    }

    /** @return the current assignment in target order */
    public List<K> targetKeys() {
        return targetKeys.get();
    }

    /** @return the observable assignment */
    public ReadOnlyObjectProperty<List<K>> targetKeysProperty() {
        return targetKeys.getReadOnlyProperty();
    }

    /** @return the last completed command for the installed skin */
    public ReadOnlyObjectProperty<Update> updateProperty() {
        return update.getReadOnlyProperty();
    }

    /** @return the current revision, including an edit notifying result observers */
    public long revision() {
        return revision;
    }

    // ==================== Application commands ====================

    /**
     * Validates both inputs before replacing either.
     * @param items complete directory
     * @param keys ordered assignment
     * @throws NullPointerException for a null collection, item or key
     * @throws IllegalArgumentException for duplicate or unknown keys
     */
    public void load(Collection<? extends T> items, Collection<? extends K> keys) {
        Map<K, T> next = new LinkedHashMap<>();
        for (T item : items) {
            K key = Objects.requireNonNull(keyFactory.apply(Objects.requireNonNull(item, "item")), "key");
            if (next.put(key, item) != null) {
                throw new IllegalArgumentException("Duplicate catalog key: " + key);
            }
        }
        List<K> assignment = validate(next, keys);
        catalog = Collections.unmodifiableMap(next);
        publish(Kind.LOAD, assignment);
    }

    /**
     * Replaces the assignment in the current catalog.
     * @param keys ordered assignment
     * @throws NullPointerException for a null collection or key
     * @throws IllegalArgumentException for duplicate or unknown keys
     */
    public void replaceTargetKeys(Collection<? extends K> keys) {
        publish(Kind.REPLACE, validate(catalog, keys));
    }

    private List<K> validate(Map<K, T> directory, Collection<? extends K> keys) {
        List<K> copy = List.copyOf(keys);
        Set<K> seen = new HashSet<>();
        for (K key : copy) {
            if (!directory.containsKey(key)) {
                throw new IllegalArgumentException("Unknown target key: " + key);
            }
            if (!seen.add(key)) {
                throw new IllegalArgumentException("Duplicate target key: " + key);
            }
        }
        return copy;
    }

    // ==================== User commands ====================

    /**
     * Moves eligible keys in their original partition order.
     * @param adding true to append to the target
     * @param requested keys approved by the current view
     */
    public void move(boolean adding, Set<K> requested) {
        List<K> next = new ArrayList<>(targetKeys());
        if (adding) {
            Set<K> assigned = new HashSet<>(next);
            for (K key : catalog.keySet()) {
                if (requested.contains(key) && !assigned.contains(key)) {
                    next.add(key);
                }
            }
        } else {
            next.removeIf(requested::contains);
        }
        if (next.size() != targetKeys().size()) {
            publish(Kind.MOVE, List.copyOf(next));
        }
    }

    /**
     * Moves each marked run past at most one unmarked neighbor.
     * @param marked marked target keys
     * @param up true to move toward the beginning
     */
    public void reorder(Set<K> marked, boolean up) {
        List<K> next = new ArrayList<>(targetKeys());
        int step = up ? 1 : -1;
        boolean moved = false;
        for (int i = up ? 1 : next.size() - 2; i >= 0 && i < next.size(); i += step) {
            int neighbor = i - step;
            if (marked.contains(next.get(i)) && !marked.contains(next.get(neighbor))) {
                Collections.swap(next, i, neighbor);
                moved = true;
            }
        }
        if (moved) {
            publish(Kind.REORDER, List.copyOf(next));
        }
    }

    private void publish(Kind kind, List<K> keys) {
        long current = ++revision;
        if (!targetKeys().equals(keys)) {
            targetKeys.set(keys);
        }
        // A result observer may already have loaded a different assignment.
        if (revision == current) {
            update.set(new Update(kind, current));
        }
    }
}
