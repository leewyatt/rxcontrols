package io.github.leewyatt.rxcontrols.chart;

import javafx.scene.paint.Color;

/**
 * A node of an {@link RXLinkChart}: something the links of the chart start or end at, such as a
 * city. Links refer to a node by its {@link #nameProperty() name}, so the name has to be unique in
 * the chart.
 */
public class RXChartNode extends RXChartElement {

    /**
     * Creates a node without a name.
     */
    public RXChartNode() {
        this(null, null);
    }

    /**
     * Creates a node in the theme color of its position.
     *
     * @param name the name that links refer to
     */
    public RXChartNode(String name) {
        this(name, null);
    }

    /**
     * Creates a node.
     *
     * @param name  the name that links refer to
     * @param color the color, or {@code null} for the theme color of its position
     */
    public RXChartNode(String name, Color color) {
        super(name);
        setColor(color);
    }
}
