package io.github.leewyatt.rxcontrols.internal.chart;

import javafx.beans.property.BooleanProperty;
import javafx.scene.paint.Color;

/**
 * One entry of the legend.
 *
 * @param key     the data element the entry stands for
 * @param name    the text
 * @param color   the color of the symbol, or {@code null} to leave it to the stylesheet
 * @param visible the property a click switches, or {@code null} if the entry has no switch
 */
public record LegendEntry(Object key, String name, Color color, BooleanProperty visible) {
}
