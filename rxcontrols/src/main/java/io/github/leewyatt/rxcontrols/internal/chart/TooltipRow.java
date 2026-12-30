package io.github.leewyatt.rxcontrols.internal.chart;

import javafx.scene.paint.Color;

/**
 * One line of the tooltip.
 *
 * @param color the color of the key in front of the name, or {@code null} for no key
 * @param name  what the value belongs to
 * @param value the text of the value
 */
public record TooltipRow(Color color, String name, String value) {
}
