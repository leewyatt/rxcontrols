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
import java.util.function.BooleanSupplier;

/**
 * Identifies the children requested to enter during one synchronous list change.
 * A binding to the children list can switch animation on or off during insertion.
 * Only request entrances while animation is active, then let the pane's listener
 * recheck it when recording the actual additions.
 */
final class ChildEntrances {

    private final Pane pane;
    private final BooleanSupplier animationsActive;
    private Set<Node> requested = Collections.emptySet();

    ChildEntrances(Pane pane, BooleanSupplier animationsActive) {
        this.pane = pane;
        this.animationsActive = animationsActive;
    }

    boolean requested(Node child) {
        return requested.contains(child);
    }

    void add(int index, Node child) {
        // Parent updates its child set before the backing list checks the index.
        Objects.checkIndex(index, pane.getChildren().size() + 1);
        Set<Node> previous = requested;
        requested = animationsActive.getAsBoolean() ? Collections.singleton(child) : Collections.emptySet();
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
        Set<Node> targets = Collections.emptySet();
        if (animationsActive.getAsBoolean()) {
            targets = Collections.newSetFromMap(new IdentityHashMap<>());
            targets.addAll(additions);
        }
        Set<Node> previous = requested;
        requested = targets;
        try {
            return pane.getChildren().addAll(additions);
        } finally {
            requested = previous;
        }
    }
}
