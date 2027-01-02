package io.github.leewyatt.rxcontrols.chart;

import io.github.leewyatt.rxcontrols.internal.chart.LinkGraph;
import io.github.leewyatt.rxcontrols.internal.chart.PropertyMetaData;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import javafx.beans.InvalidationListener;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.CssMetaData;
import javafx.css.SimpleStyleableBooleanProperty;
import javafx.css.SimpleStyleableDoubleProperty;
import javafx.css.StyleConverter;
import javafx.css.Styleable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Base of the charts that show amounts between nodes. The data are the {@linkplain RXChartLink
 * links}; the nodes follow from the names they use. The legend lists the nodes, and a node that is
 * switched off takes its links with it.
 *
 * <p>The nodes have the order in which the links name them first. To give them another order, a
 * color of their own, or to switch one off, add them to {@link #getNodes()}. The nodes added there
 * change places only among themselves: one alone stays where it is, and all of them together get the
 * order of the list.</p>
 *
 * <pre>{@code
 * chart.getNodes().setAll(new RXChartNode("Tokyo"), new RXChartNode("Osaka", Color.TEAL));
 * }</pre>
 *
 * <p>The theme colors go by the order of the nodes, too. If the links are loaded again in another
 * sequence, the nodes keep their colors only if {@link #getNodes()} lists them all.</p>
 *
 * <p>A new link that replaces the only one from one node to another goes on from its value. Where
 * several links have the same source and target, keep the link objects and change their values.</p>
 *
 * <p>While the pointer is on a node, its links and the nodes at their other ends stand out. A
 * click on a link or a node fires the {@linkplain #onActionProperty() action} with the
 * {@link RXChartLink} or the {@link RXChartNode}.</p>
 */
public abstract class RXLinkChart extends RXChart<RXChartLink> {

    private static final String DEFAULT_STYLE_CLASS = "rx-link-chart";
    private static final double DEFAULT_NODE_WIDTH = 14.0;
    private static final double DEFAULT_NODE_GAP = 8.0;
    private static final double DEFAULT_NODE_RADIUS = 3.0;

    private final ObservableList<RXChartNode> nodes = FXCollections.observableArrayList();
    private final LinkGraph graph = new LinkGraph();

    RXLinkChart() {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        nodes.addListener((InvalidationListener) observable -> refresh());
    }

    /**
     * Returns the nodes and which links are between them, as of the last layout.
     */
    final LinkGraph graph() {
        return graph;
    }

    @Override
    List<? extends RXChartElement> furtherElements() {
        graph.read(getData() == null ? List.of() : getData(), nodes);
        // A node that does not count yet may still get the name of one.
        Set<RXChartNode> elements = new LinkedHashSet<>(graph.nodes());
        elements.addAll(nodes);
        return List.copyOf(elements);
    }

    // ==================== Nodes ====================

    /**
     * Returns the nodes that the application gives an order, a color or a visibility of their own.
     * The list is empty at first and does not have to be complete. The chart does not add to it, so
     * the nodes that only links name are not in it. The nodes in it change places only among
     * themselves; without a link they have one after all others. Of several nodes with the same name
     * the first one counts, and one without a name does not.
     *
     * @return the live list
     */
    public final ObservableList<RXChartNode> getNodes() {
        return nodes;
    }

    // ==================== Node width ====================

    private final DoubleProperty nodeWidth = new SimpleStyleableDoubleProperty(
            StyleableProperties.NODE_WIDTH, this, "nodeWidth", DEFAULT_NODE_WIDTH) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The thickness of the nodes in pixels: of the ring of an {@link RXChordChart}, or the width of
     * the boxes of an {@link RXSankeyChart}. A small chart draws them thinner. The initial value is
     * 14, in an {@code RXSankeyChart} 10.
     *
     * @return the node-width property
     */
    public final DoubleProperty nodeWidthProperty() {
        return nodeWidth;
    }

    /**
     * Returns the thickness of the nodes in pixels.
     *
     * @return the thickness of the nodes in pixels
     */
    public final double getNodeWidth() {
        return nodeWidth.get();
    }

    /**
     * Sets the thickness of the nodes in pixels.
     *
     * @param value the thickness of the nodes in pixels
     */
    public final void setNodeWidth(double value) {
        nodeWidth.set(value);
    }

    // ==================== Node gap ====================

    private final DoubleProperty nodeGap = new SimpleStyleableDoubleProperty(
            StyleableProperties.NODE_GAP, this, "nodeGap", DEFAULT_NODE_GAP) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The distance between two nodes in pixels. Where many nodes would leave too little room for
     * themselves it gets smaller. The initial value is 8, in an {@link RXSankeyChart} 14.
     *
     * @return the node-gap property
     */
    public final DoubleProperty nodeGapProperty() {
        return nodeGap;
    }

    /**
     * Returns the distance between two nodes in pixels.
     *
     * @return the distance between two nodes in pixels
     */
    public final double getNodeGap() {
        return nodeGap.get();
    }

    /**
     * Sets the distance between two nodes in pixels.
     *
     * @param value the distance between two nodes in pixels
     */
    public final void setNodeGap(double value) {
        nodeGap.set(value);
    }

    // ==================== Node radius ====================

    private final DoubleProperty nodeRadius = new SimpleStyleableDoubleProperty(
            StyleableProperties.NODE_RADIUS, this, "nodeRadius", DEFAULT_NODE_RADIUS) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The radius of the corners of the nodes in pixels. The initial value is 3, in an
     * {@link RXSankeyChart} 2.
     *
     * @return the node-radius property
     */
    public final DoubleProperty nodeRadiusProperty() {
        return nodeRadius;
    }

    /**
     * Returns the radius of the corners of the nodes in pixels.
     *
     * @return the radius of the corners of the nodes in pixels
     */
    public final double getNodeRadius() {
        return nodeRadius.get();
    }

    /**
     * Sets the radius of the corners of the nodes in pixels.
     *
     * @param value the radius of the corners of the nodes in pixels
     */
    public final void setNodeRadius(double value) {
        nodeRadius.set(value);
    }

    // ==================== Labels visible ====================

    private final BooleanProperty labelsVisible = new SimpleStyleableBooleanProperty(
            StyleableProperties.LABELS_VISIBLE, this, "labelsVisible", true) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * Whether the nodes have their names beside them. Where two names would overlap, that of the
     * smaller node is left out. The initial value is {@code true}.
     *
     * @return the labels-visible property
     */
    public final BooleanProperty labelsVisibleProperty() {
        return labelsVisible;
    }

    /**
     * Returns whether the nodes have their names beside them.
     *
     * @return {@code true} if the nodes have their names beside them
     */
    public final boolean isLabelsVisible() {
        return labelsVisible.get();
    }

    /**
     * Sets whether the nodes have their names beside them.
     *
     * @param value whether the nodes have their names beside them
     */
    public final void setLabelsVisible(boolean value) {
        labelsVisible.set(value);
    }

    // ==================== Incoming text ====================

    private final StringProperty incomingText =
            new SimpleStringProperty(this, "incomingText", Translations.text("RXLinkChart.incoming")) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * What the tooltip of a node calls the sum of the links that end at it. The tooltip has this sum
     * and that of the links that start there only if they differ. The initial value comes from the
     * translations; {@code null} and an empty text leave the place of the name empty.
     *
     * @return the incoming-text property
     */
    public final StringProperty incomingTextProperty() {
        return incomingText;
    }

    /**
     * Returns the name of the sum of the links that end at a node.
     *
     * @return the name of the sum of the links that end at a node, or {@code null}
     */
    public final String getIncomingText() {
        return incomingText.get();
    }

    /**
     * Sets the name of the sum of the links that end at a node.
     *
     * @param value the name of the sum of the links that end at a node, or {@code null}
     */
    public final void setIncomingText(String value) {
        incomingText.set(value);
    }

    // ==================== Outgoing text ====================

    private final StringProperty outgoingText =
            new SimpleStringProperty(this, "outgoingText", Translations.text("RXLinkChart.outgoing")) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * What the tooltip of a node calls the sum of the links that start at it. The tooltip has this sum
     * and that of the links that end there only if they differ. The initial value comes from the
     * translations; {@code null} and an empty text leave the place of the name empty.
     *
     * @return the outgoing-text property
     */
    public final StringProperty outgoingTextProperty() {
        return outgoingText;
    }

    /**
     * Returns the name of the sum of the links that start at a node.
     *
     * @return the name of the sum of the links that start at a node, or {@code null}
     */
    public final String getOutgoingText() {
        return outgoingText.get();
    }

    /**
     * Sets the name of the sum of the links that start at a node.
     *
     * @param value the name of the sum of the links that start at a node, or {@code null}
     */
    public final void setOutgoingText(String value) {
        outgoingText.set(value);
    }

    // ==================== CSS ====================

    private static final class StyleableProperties {

        private static final CssMetaData<RXLinkChart, Number> NODE_WIDTH = new PropertyMetaData<>(
                "-rx-node-width", StyleConverter.getSizeConverter(), DEFAULT_NODE_WIDTH,
                RXLinkChart::nodeWidthProperty);

        private static final CssMetaData<RXLinkChart, Number> NODE_GAP = new PropertyMetaData<>(
                "-rx-node-gap", StyleConverter.getSizeConverter(), DEFAULT_NODE_GAP, RXLinkChart::nodeGapProperty);

        private static final CssMetaData<RXLinkChart, Number> NODE_RADIUS = new PropertyMetaData<>(
                "-rx-node-radius", StyleConverter.getSizeConverter(), DEFAULT_NODE_RADIUS,
                RXLinkChart::nodeRadiusProperty);

        private static final CssMetaData<RXLinkChart, Boolean> LABELS_VISIBLE = new PropertyMetaData<>(
                "-rx-labels-visible", StyleConverter.getBooleanConverter(), true,
                RXLinkChart::labelsVisibleProperty);

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES = createStyleables();

        private static List<CssMetaData<? extends Styleable, ?>> createStyleables() {
            List<CssMetaData<? extends Styleable, ?>> styleables = new ArrayList<>(RXChart.getClassCssMetaData());
            Collections.addAll(styleables, NODE_WIDTH, NODE_GAP, NODE_RADIUS, LABELS_VISIBLE);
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
