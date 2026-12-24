package io.github.leewyatt.rxcontrols.internal.tree;

import javafx.scene.control.TreeItem;

import java.util.ArrayList;
import java.util.List;

/** Builds and describes small trees of texts. */
public final class TreeTestItems {

    private TreeTestItems() {
    }

    public static TreeItem<String> item(String text) {
        return new TreeItem<>(text);
    }

    @SafeVarargs
    public static TreeItem<String> open(String text, TreeItem<String>... children) {
        TreeItem<String> item = closed(text, children);
        item.setExpanded(true);
        return item;
    }

    @SafeVarargs
    public static TreeItem<String> closed(String text, TreeItem<String>... children) {
        TreeItem<String> item = new TreeItem<>(text);
        item.getChildren().addAll(children);
        return item;
    }

    /** The first item with a text, at any depth and shown or not. */
    public static TreeItem<String> find(TreeItem<String> from, String text) {
        if (text.equals(from.getValue())) {
            return from;
        }
        for (TreeItem<String> child : from.getChildren()) {
            TreeItem<String> found = find(child, text);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    /** The rows as texts, each behind one dot for each level; a status row as its kind. */
    public static String describe(TreeRows<String> rows) {
        List<String> texts = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            TreeRow<String> row = rows.get(i);
            texts.add(".".repeat(row.depth()) + (row.isItem() ? row.item().getValue() : "<" + row.kind() + ">"));
        }
        return String.join(" ", texts);
    }
}
