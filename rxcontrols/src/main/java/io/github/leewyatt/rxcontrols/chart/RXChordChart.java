package io.github.leewyatt.rxcontrols.chart;

import io.github.leewyatt.rxcontrols.internal.chart.ChordPlot;
import io.github.leewyatt.rxcontrols.internal.chart.PropertyMetaData;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.CssMetaData;
import javafx.css.SimpleStyleableDoubleProperty;
import javafx.css.StyleConverter;
import javafx.css.Styleable;

import java.util.ArrayList;
import java.util.List;

/**
 * Shows how strongly a few nodes are connected with each other, such as the passengers between
 * cities: the nodes are the arcs of a ring, and ribbons across it are the links.
 *
 * <pre>{@code
 * RXChordChart chart = new RXChordChart(
 *         new RXChartLink("Tokyo", "Osaka", 120),
 *         new RXChartLink("Osaka", "Tokyo", 95),
 *         new RXChartLink("Tokyo", "Nagoya", 60),
 *         new RXChartLink("Nagoya", "Osaka", 45));
 * }</pre>
 *
 * <p>A ribbon has the same width at both ends, so the length of an arc is the sum of what starts
 * and what ends at its node. Two links in opposite directions are two ribbons. A link from a node
 * to itself is drawn, too.</p>
 *
 * <p>The ring leaves room for the names around it, also for one that is left out because it would
 * overlap another. With short names the ring is larger.</p>
 *
 * <p>The chart is easy to read with up to about ten nodes. For amounts that flow from stage to
 * stage, use an {@link RXSankeyChart}.</p>
 */
public class RXChordChart extends RXLinkChart {

    private static final String DEFAULT_STYLE_CLASS = "rx-chord-chart";
    private static final double DEFAULT_START_ANGLE = 90.0;

    /**
     * Creates an empty chart.
     */
    public RXChordChart() {
        this(FXCollections.observableArrayList());
    }

    /**
     * Creates a chart.
     *
     * @param links the links
     */
    public RXChordChart(RXChartLink... links) {
        this(FXCollections.observableArrayList(links));
    }

    /**
     * Creates a chart that shows the given list.
     *
     * @param data the links
     */
    public RXChordChart(ObservableList<RXChartLink> data) {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        setData(data);
        setPlot(new ChordPlot(this, graph(), context()));
    }

    // ==================== Start angle ====================

    private final DoubleProperty startAngle = new SimpleStyleableDoubleProperty(
            StyleableProperties.START_ANGLE, this, "startAngle", DEFAULT_START_ANGLE) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The angle in degrees at which the first node starts, as in {@link javafx.scene.chart.PieChart}: 0
     * is at three o'clock, and angles grow counterclockwise. The nodes follow each other clockwise. The
     * initial value is 90, twelve o'clock.
     *
     * @return the start-angle property
     */
    public final DoubleProperty startAngleProperty() {
        return startAngle;
    }

    /**
     * Returns the angle at which the first node starts in degrees.
     *
     * @return the angle at which the first node starts in degrees
     */
    public final double getStartAngle() {
        return startAngle.get();
    }

    /**
     * Sets the angle at which the first node starts in degrees.
     *
     * @param value the angle at which the first node starts in degrees
     */
    public final void setStartAngle(double value) {
        startAngle.set(value);
    }

    // ==================== Directed ====================

    private final BooleanProperty directed = new SimpleBooleanProperty(this, "directed", true) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * Whether the links have a direction, such as journeys from one city to another. Then a link keeps
     * a distance from the node it ends at, and the tooltip shows an arrow and what comes in and goes
     * out. Otherwise, as with the calls between two cities, both ends look the same. Two links that run
     * in opposite directions stay two links. The initial value is {@code true}.
     *
     * @return the directed property
     */
    public final BooleanProperty directedProperty() {
        return directed;
    }

    /**
     * Returns whether the links have a direction.
     *
     * @return {@code true} if the links have a direction
     */
    public final boolean isDirected() {
        return directed.get();
    }

    /**
     * Sets whether the links have a direction.
     *
     * @param value whether the links have a direction
     */
    public final void setDirected(boolean value) {
        directed.set(value);
    }

    // ==================== CSS ====================

    private static final class StyleableProperties {

        private static final CssMetaData<RXChordChart, Number> START_ANGLE = new PropertyMetaData<>(
                "-fx-start-angle", StyleConverter.getSizeConverter(), DEFAULT_START_ANGLE,
                RXChordChart::startAngleProperty);

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES = createStyleables();

        private static List<CssMetaData<? extends Styleable, ?>> createStyleables() {
            List<CssMetaData<? extends Styleable, ?>> styleables =
                    new ArrayList<>(RXLinkChart.getClassCssMetaData());
            styleables.add(START_ANGLE);
            return List.copyOf(styleables);
        }
    }

    /**
     * Returns the CSS metadata of this class, including that of its superclass.
     *
     * @return the metadata
     */
    public static List<CssMetaData<? extends Styleable, ?>> getClassCssMetaData() {
        return StyleableProperties.STYLEABLES;
    }

    /** {@inheritDoc} */
    @Override
    public List<CssMetaData<? extends Styleable, ?>> getCssMetaData() {
        return getClassCssMetaData();
    }
}
