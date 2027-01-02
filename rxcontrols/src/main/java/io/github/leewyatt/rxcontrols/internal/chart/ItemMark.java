package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.chart.RXChartItem;
import javafx.scene.paint.Color;

/**
 * What a plot keeps for an item: the shown value, and in a subclass the nodes.
 */
class ItemMark extends ElementMark<RXChartItem> {

    /** The item. */
    final RXChartItem item;

    /** The shown value; 0 while the item is switched off or its value is not positive. */
    final Tween amount = new Tween(0.0);

    /** The color. */
    Color color;

    ItemMark(RXChartItem item) {
        super(item);
        this.item = item;
    }

    /**
     * Returns the value to draw: that of the item, or 0 where there is nothing to draw.
     *
     * @param item the item
     * @return the value, 0 or higher
     */
    static double drawnValue(RXChartItem item) {
        return item.isVisible() ? drawnValue(item.getValue()) : 0.0;
    }

    /**
     * Returns the size to draw for a value that is a length or an area.
     *
     * @param value the value
     * @return the value, or 0 if it is negative or not finite
     */
    static double drawnValue(double value) {
        return value > 0.0 && value < Double.POSITIVE_INFINITY ? value : 0.0;
    }
}
