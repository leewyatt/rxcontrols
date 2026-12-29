package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.RXChartElement;
import javafx.scene.paint.Color;
import javafx.util.Duration;

import java.util.List;

/**
 * What a chart offers its plot: the colors and texts it resolves, the tooltip, and the
 * action event.
 */
public interface ChartContext {

    /**
     * Returns the color of a data element.
     *
     * @param slot the position of the element in the data, which picks the theme color
     * @param own  the color set on the element, or {@code null}
     * @return the element's own color, or the theme color of the slot
     */
    Color color(int slot, Color own);

    /**
     * Returns the color of the unfilled part of rings, bars and cells.
     *
     * @return the track color
     */
    Color trackColor();

    /**
     * Returns the text of a value.
     *
     * @param value the value
     * @return the text
     */
    String valueText(double value);

    /**
     * Returns whether the chart is visible in a showing window.
     *
     * @return whether it is
     */
    boolean isShowing();

    /**
     * Returns whether a change may be animated: animation is on, and the chart is showing.
     *
     * @return whether to animate
     */
    boolean canAnimate();

    /**
     * Returns the length of a transition.
     *
     * @return the duration, longer than zero while {@link #canAnimate()} is {@code true}
     */
    Duration animationDuration();

    /**
     * Shows the tooltip next to a point.
     *
     * @param title the heading, or {@code null} for none
     * @param rows  the values
     * @param x     the x position in the plot
     * @param y     the y position in the plot
     */
    void showTooltip(String title, List<TooltipRow> rows, double x, double y);

    /**
     * Hides the tooltip.
     */
    void hideTooltip();

    /**
     * Fires the action event of the chart.
     *
     * @param element the clicked data element, or {@code null}
     * @param index   the position of the clicked value in its series, or {@code -1}
     */
    void fireAction(RXChartElement element, int index);
}
