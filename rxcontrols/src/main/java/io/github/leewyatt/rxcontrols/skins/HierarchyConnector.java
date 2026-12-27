package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.internal.hierarchy.Growth;
import javafx.scene.shape.CubicCurveTo;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.PathElement;

import java.util.ArrayList;
import java.util.List;

/**
 * The line from a card to its children: a trunk to a bar halfway between the two levels, and from
 * there one line down to each child. It is one shape, so nothing is painted twice where the lines
 * to several children run together.
 */
final class HierarchyConnector extends Path {

    // How far the control points of a cubic curve are from its ends, to come closest to a circle.
    private static final double CIRCLE = 0.5522847498;

    // A child this close to the middle of its parent gets a straight line, in pixels.
    private static final double STRAIGHT = 1.0;

    HierarchyConnector() {
        getStyleClass().add("connector");
        setManaged(false);
    }

    /**
     * Draws the line.
     *
     * @param growth the direction from the parent to the children
     * @param trunk  the middle of the parent across
     * @param start  the edge of the parent along
     * @param bar    the place of the bar along
     * @param across the middle of each child across
     * @param along  the edge of each child along
     * @param radius the largest radius of the two outer corners
     */
    void draw(Growth growth, double trunk, double start, double bar, double[] across, double[] along, double radius) {
        List<PathElement> elements = new ArrayList<>();
        if (across.length == 1 && Math.abs(across[0] - trunk) < STRAIGHT) {
            line(elements, growth, trunk, start, trunk, along[0]);
            getElements().setAll(elements);
            return;
        }
        int first = 0;
        int last = 0;
        for (int i = 1; i < across.length; i++) {
            first = across[i] < across[first] ? i : first;
            last = across[i] > across[last] ? i : last;
        }
        double low = Math.min(trunk, across[first]);
        double high = Math.max(trunk, across[last]);
        double largest = Math.max(0.0, Math.min(radius, (high - low) / 2.0));
        line(elements, growth, trunk, start, trunk, bar);
        if (across[first] < trunk) {
            double corner = Math.min(roomBeside(first, trunk, across, largest), Math.max(0.0, along[first] - bar));
            move(elements, growth, low, along[first]);
            lineTo(elements, growth, low, bar + corner);
            curveTo(elements, growth, low, bar + corner * (1.0 - CIRCLE), low + corner * (1.0 - CIRCLE), bar,
                    low + corner, bar);
        } else {
            move(elements, growth, low, bar);
        }
        if (across[last] > trunk) {
            double corner = Math.min(roomBeside(last, trunk, across, largest), Math.max(0.0, along[last] - bar));
            lineTo(elements, growth, high - corner, bar);
            curveTo(elements, growth, high - corner * (1.0 - CIRCLE), bar, high, bar + corner * (1.0 - CIRCLE),
                    high, bar + corner);
            lineTo(elements, growth, high, along[last]);
        } else {
            lineTo(elements, growth, high, bar);
        }
        for (int i = 0; i < across.length; i++) {
            boolean corner = i == first && across[i] < trunk || i == last && across[i] > trunk;
            if (!corner) {
                line(elements, growth, across[i], bar, across[i], along[i]);
            }
        }
        getElements().setAll(elements);
    }

    // A corner that is larger than that would leave the bar before the next line has met it.
    private static double roomBeside(int child, double trunk, double[] across, double largest) {
        double room = Math.min(largest, Math.abs(trunk - across[child]));
        for (int i = 0; i < across.length; i++) {
            if (i != child) {
                room = Math.min(room, Math.abs(across[i] - across[child]));
            }
        }
        return room;
    }

    private static void line(List<PathElement> elements, Growth growth, double fromAcross, double fromAlong,
                             double toAcross, double toAlong) {
        move(elements, growth, fromAcross, fromAlong);
        lineTo(elements, growth, toAcross, toAlong);
    }

    private static void move(List<PathElement> elements, Growth growth, double across, double along) {
        elements.add(new MoveTo(growth.x(across, along), growth.y(across, along)));
    }

    private static void lineTo(List<PathElement> elements, Growth growth, double across, double along) {
        elements.add(new LineTo(growth.x(across, along), growth.y(across, along)));
    }

    private static void curveTo(List<PathElement> elements, Growth growth, double firstAcross, double firstAlong,
                                double secondAcross, double secondAlong, double across, double along) {
        elements.add(new CubicCurveTo(growth.x(firstAcross, firstAlong), growth.y(firstAcross, firstAlong),
                growth.x(secondAcross, secondAlong), growth.y(secondAcross, secondAlong),
                growth.x(across, along), growth.y(across, along)));
    }
}
