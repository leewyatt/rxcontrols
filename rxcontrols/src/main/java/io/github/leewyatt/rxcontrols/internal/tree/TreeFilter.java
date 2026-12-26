package io.github.leewyatt.rxcontrols.internal.tree;

import javafx.scene.control.TreeItem;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Predicate;

/**
 * What a filter lets through: the items that match and the ancestors that lead to them. It
 * also keeps which items are open meanwhile, as filtering leaves the items themselves alone.
 *
 * <p>A match without matches below it is closed at first and shows all of its children once
 * it is opened. An item with matches below it is open and shows only what leads to them.</p>
 *
 * @param <T> the value type of the tree items
 */
final class TreeFilter<T> {

    // Weak, so that an item that left the tree is not kept. Tree items are equal by identity.
    private final Set<TreeItem<T>> matches = Collections.newSetFromMap(new WeakHashMap<>());
    private final Set<TreeItem<T>> onPath = Collections.newSetFromMap(new WeakHashMap<>());
    private final Map<TreeItem<T>, Boolean> toggled = new WeakHashMap<>();

    private TreeItem<T> root;
    private boolean rootShown;
    private Predicate<? super TreeItem<T>> condition;
    // Counts what is judged otherwise than before.
    private long changes;

    /** Whether there is a condition. */
    boolean isSet() {
        return condition != null;
    }

    /**
     * Sets the condition. What was opened and closed meanwhile is kept until there is none.
     *
     * @param condition the condition, or {@code null} for none
     */
    void setCondition(Predicate<? super TreeItem<T>> condition) {
        this.condition = condition;
        if (condition == null) {
            toggled.clear();
        }
        judgeAll();
    }

    /**
     * Filters another tree.
     *
     * @param root      the root, or {@code null}
     * @param rootShown whether the root has a row; without one it is not judged
     */
    void setRoot(TreeItem<T> root, boolean rootShown) {
        if (this.root != root) {
            toggled.clear();
        }
        this.root = root;
        this.rootShown = rootShown;
        judgeAll();
    }

    // ==================== Judging ====================

    /** Judges every item of the tree. */
    void judgeAll() {
        matches.clear();
        onPath.clear();
        if (condition == null || root == null) {
            return;
        }
        if (rootShown) {
            judge(root);
        } else if (!root.isLeaf()) {
            root.getChildren().forEach(this::judge);
        }
    }

    /**
     * Judges an item and everything below it. An item without its children yet is not asked for
     * them.
     *
     * @param item the item
     * @return {@code true} if the item is let through
     */
    boolean judge(TreeItem<T> item) {
        boolean below = false;
        if (!item.isLeaf()) {
            for (TreeItem<T> child : item.getChildren()) {
                below |= judge(child);
            }
        }
        return record(item, below);
    }

    /**
     * Judges an item and everything below it again.
     *
     * @param item the item
     * @return {@code true} if anything is judged otherwise than before
     */
    boolean judgeAgain(TreeItem<T> item) {
        long before = changes;
        judge(item);
        return changes != before;
    }

    /**
     * Judges an item and its ancestors again, after its children changed or were judged again.
     *
     * @param item the item
     * @return the item whose branch shows every row this may have changed, or {@code null} if
     *         that is the whole tree
     */
    TreeItem<T> judgeUpwards(TreeItem<T> item) {
        TreeItem<T> outermost = item;
        TreeItem<T> up = item;
        while (up != null && (up != root || rootShown)) {
            boolean matched = matches.contains(up);
            boolean led = onPath.contains(up);
            record(up, !up.isLeaf() && up.getChildren().stream().anyMatch(this::letsThrough));
            if (matched != matches.contains(up) || led != onPath.contains(up)) {
                outermost = up == root ? null : up.getParent();
            }
            up = up == root ? null : up.getParent();
        }
        return outermost;
    }

    /**
     * Returns whether an ancestor of an item matches otherwise than before. A condition may look
     * at what is below an item, and the value of one of these changed.
     *
     * @param item the item with another value
     * @return {@code true} if one does
     */
    boolean ancestorsMatchOtherwise(TreeItem<T> item) {
        TreeItem<T> up = item;
        while (up != root) {
            up = up.getParent();
            if ((up != root || rootShown) && condition.test(up) != matches.contains(up)) {
                return true;
            }
        }
        return false;
    }

    private boolean record(TreeItem<T> item, boolean below) {
        boolean match = condition.test(item);
        put(matches, item, match);
        put(onPath, item, below);
        return match || below;
    }

    private void put(Set<TreeItem<T>> items, TreeItem<T> item, boolean in) {
        if (in ? items.add(item) : items.remove(item)) {
            changes++;
        }
    }

    // ==================== Answers ====================

    /** Whether an item matches or leads to a match. */
    boolean letsThrough(TreeItem<T> item) {
        return matches.contains(item) || onPath.contains(item);
    }

    /** Whether an item shows one of its children while it is open. */
    boolean showsChild(TreeItem<T> parent, TreeItem<T> child) {
        boolean showsAll = !onPath.contains(parent) && (rootShown || parent != root);
        return showsAll || letsThrough(child);
    }

    /** Whether an item has a row once everything above it is open. */
    boolean canShow(TreeItem<T> item) {
        TreeItem<T> child = item;
        while (child != root) {
            if (!showsChild(child.getParent(), child)) {
                return false;
            }
            child = child.getParent();
        }
        return !rootShown || letsThrough(root);
    }

    /** Whether an item is open while the filter is set. */
    boolean isOpen(TreeItem<T> item) {
        Boolean open = toggled.get(item);
        return open != null ? open : onPath.contains(item);
    }

    /** Opens or closes an item for as long as the filter is set. */
    void setOpen(TreeItem<T> item, boolean open) {
        toggled.put(item, open);
    }
}
