package io.github.leewyatt.rxcontrols.layout;

import javafx.scene.Node;
import javafx.scene.layout.Pane;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Identifies the children requested to enter during one synchronous list change.
 * The pane's listener records actual additions, including ones that arrive during layout.
 */
final class ChildEntrances {

    private final Pane pane;
    private Set<Node> requested = Collections.emptySet();

    ChildEntrances(Pane pane) {
        this.pane = pane;
    }

    boolean requested(Node child) {
        return requested.contains(child);
    }

    void add(int index, Node child) {
        // Parent updates its child set before the backing list checks the index.
        Objects.checkIndex(index, pane.getChildren().size() + 1);
        Set<Node> previous = requested;
        requested = Collections.singleton(child);
        try {
            pane.getChildren().add(index, child);
        } finally {
            requested = previous;
        }
    }

    boolean addAll(Collection<? extends Node> children) {
        // Moving from another pane empties its live list before our listener runs.
        List<Node> additions = new ArrayList<>(children);
        if (additions.isEmpty()) {
            return false;
        }
        Set<Node> targets = Collections.newSetFromMap(new IdentityHashMap<>());
        targets.addAll(additions);
        Set<Node> previous = requested;
        requested = targets;
        try {
            return pane.getChildren().addAll(additions);
        } finally {
            requested = previous;
        }
    }
}
