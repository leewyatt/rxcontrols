package io.github.leewyatt.rxcontrols.chart;

import io.github.leewyatt.rxcontrols.internal.chart.PropertyMetaData;
import io.github.leewyatt.rxcontrols.internal.chart.SankeyPlot;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.value.WritableValue;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.CssMetaData;
import javafx.css.SimpleStyleableObjectProperty;
import javafx.css.StyleConverter;
import javafx.css.Styleable;
import javafx.css.StyleableProperty;

import java.util.ArrayList;
import java.util.List;

/**
 * Shows how amounts flow from stage to stage, such as energy from its sources to its uses: the
 * nodes are boxes in layers from left to right, and ribbons between them are the links. Ribbons
 * can split, join, and pass a layer.
 *
 * <pre>{@code
 * RXSankeyChart chart = new RXSankeyChart(
 *         new RXChartLink("Solar", "Electricity", 38),
 *         new RXChartLink("Wind", "Electricity", 52),
 *         new RXChartLink("Electricity", "Homes", 41),
 *         new RXChartLink("Electricity", "Industry", 49));
 * }</pre>
 *
 * <p>A ribbon has the same width all the way, and a box is as high as what comes in or what goes
 * out, whichever is more. The chart finds the layers and the order of the nodes by itself, so that
 * few ribbons cross; a ribbon that passes a layer runs between its nodes.</p>
 *
 * <p>The links must not form a loop. One that would close a loop with the links before it in the
 * data is left out, and a warning is logged.</p>
 *
 * <p>The names stand outside the first and the last layer, and at the right of the other nodes.
 * The value is below the name if there is room in the whole layer. The nodes have names, so the
 * legend is off at first: {@link #setLegendVisible(boolean)} shows it.</p>
 */
public class RXSankeyChart extends RXLinkChart {

    private static final String DEFAULT_STYLE_CLASS = "rx-sankey-chart";
    private static final double DEFAULT_NODE_WIDTH = 10.0;
    private static final double DEFAULT_NODE_GAP = 14.0;
    private static final double DEFAULT_NODE_RADIUS = 2.0;

    /**
     * In which layer a node stands if its links leave a choice.
     */
    public enum NodeAlignment {

        /** As far left as possible, but nodes at which the flow ends in the last layer. */
        JUSTIFY,

        /** As far left as possible: the layer tells how many steps the node is from the start. */
        START,

        /** As far right as possible: the layer tells how many steps the node is from the end. */
        END
    }

    /**
     * Creates an empty chart.
     */
    public RXSankeyChart() {
        this(FXCollections.observableArrayList());
    }

    /**
     * Creates a chart.
     *
     * @param links the links
     */
    public RXSankeyChart(RXChartLink... links) {
        this(FXCollections.observableArrayList(links));
    }

    /**
     * Creates a chart that shows the given list.
     *
     * @param data the links
     */
    public RXSankeyChart(ObservableList<RXChartLink> data) {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        setLegendVisible(false);
        applyDefault(nodeWidthProperty(), DEFAULT_NODE_WIDTH);
        applyDefault(nodeGapProperty(), DEFAULT_NODE_GAP);
        applyDefault(nodeRadiusProperty(), DEFAULT_NODE_RADIUS);
        setData(data);
        setPlot(new SankeyPlot(this, graph(), context()));
    }

    /** Sets another initial value, which a style sheet can still replace. */
    @SuppressWarnings("unchecked")
    private static void applyDefault(DoubleProperty property, double value) {
        ((StyleableProperty<Number>) (WritableValue<Number>) property).applyStyle(null, value);
    }

    // ==================== Node alignment ====================

    private final ObjectProperty<NodeAlignment> nodeAlignment = new SimpleStyleableObjectProperty<>(
            StyleableProperties.NODE_ALIGNMENT, this, "nodeAlignment", NodeAlignment.JUSTIFY) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * In which layer a node stands if its links leave a choice. The initial value is
     * {@link NodeAlignment#JUSTIFY}, which {@code null} stands for, too.
     *
     * @return the node-alignment property
     */
    public final ObjectProperty<NodeAlignment> nodeAlignmentProperty() {
        return nodeAlignment;
    }

    /**
     * Returns in which layer a node stands if its links leave a choice.
     *
     * @return the alignment, or {@code null}
     */
    public final NodeAlignment getNodeAlignment() {
        return nodeAlignment.get();
    }

    /**
     * Sets in which layer a node stands if its links leave a choice.
     *
     * @param value the alignment, or {@code null} for {@link NodeAlignment#JUSTIFY}
     */
    public final void setNodeAlignment(NodeAlignment value) {
        nodeAlignment.set(value);
    }

    // ==================== CSS ====================

    private static final class StyleableProperties {

        private static final CssMetaData<RXSankeyChart, NodeAlignment> NODE_ALIGNMENT = new PropertyMetaData<>(
                "-rx-node-alignment", StyleConverter.getEnumConverter(NodeAlignment.class), NodeAlignment.JUSTIFY,
                RXSankeyChart::nodeAlignmentProperty);

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES = createStyleables();

        private static List<CssMetaData<? extends Styleable, ?>> createStyleables() {
            List<CssMetaData<? extends Styleable, ?>> styleables =
                    new ArrayList<>(RXLinkChart.getClassCssMetaData());
            styleables.add(NODE_ALIGNMENT);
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
