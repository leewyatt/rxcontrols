package io.github.leewyatt.rxcontrols.event;

import io.github.leewyatt.rxcontrols.chart.RXChart;
import io.github.leewyatt.rxcontrols.chart.RXChartElement;
import javafx.event.Event;
import javafx.event.EventType;

/**
 * Event fired when a data element of an {@link RXChart} is clicked. Install a handler via
 * {@link RXChart#setOnAction(javafx.event.EventHandler)}.
 */
public class RXChartActionEvent extends Event {

    /**
     * The single event type of a click on a data element.
     */
    public static final EventType<RXChartActionEvent> ACTION = new EventType<>(Event.ANY, "RX_CHART_ACTION");

    private final transient RXChartElement element;
    private final int index;

    /**
     * Creates an event whose source and target are the chart.
     *
     * @param chart   the chart firing the event
     * @param element the clicked item, series, link or node, or {@code null} for a click on a
     *                category beside its values
     * @param index   the position of the clicked value in its series, or {@code -1} for any other
     *                element
     */
    public RXChartActionEvent(RXChart<?> chart, RXChartElement element, int index) {
        super(chart, chart, ACTION);
        this.element = element;
        this.index = index;
    }

    /**
     * Returns the clicked item, series, link or node.
     *
     * @return the data element, or {@code null} for a click on a category beside its values
     */
    public RXChartElement getElement() {
        return element;
    }

    /**
     * Returns the position of the clicked value in its series, which is also the position of
     * its category. A missing value cannot be clicked, even where a chart draws it as 0. Only a
     * total of an {@link io.github.leewyatt.rxcontrols.chart.RXWaterfallSeries} may have no value of
     * its own.
     *
     * @return the position, or {@code -1} for a chart whose elements have a single value
     */
    public int getIndex() {
        return index;
    }
}
