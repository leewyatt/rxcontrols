package io.github.leewyatt.rxcontrols.internal.chart;

import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.scene.Node;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.util.Duration;

import java.util.List;
import java.util.function.ToDoubleFunction;

/**
 * Base of the drawing area of a chart: adds the legend entries, clicks, and bringing out one
 * data element against the others.
 */
public abstract class ChartPlot extends AnimatedPlot {

    private static final Duration EMPHASIS_DURATION = Duration.millis(150.0);

    /** What the chart offers. */
    protected final ChartContext context;

    private Object emphasized;
    private Timeline emphasis;

    /**
     * Creates the plot.
     *
     * @param context what the chart offers
     */
    protected ChartPlot(ChartContext context) {
        super(context);
        this.context = context;
        addEventHandler(MouseEvent.MOUSE_CLICKED, event -> {
            if (event.getButton() == MouseButton.PRIMARY && event.isStillSincePress()) {
                click(event.getX(), event.getY());
            }
        });
    }

    /** {@inheritDoc} */
    @Override
    public final void sync() {
        super.sync();
        refreshEmphasis();
    }

    /**
     * Returns the legend entries of the data.
     *
     * @return the entries
     */
    public abstract List<LegendEntry> legendEntries();

    /**
     * Shows nodes, and styles the new ones among them now: the layout that is going on
     * measures them.
     *
     * @param nodes the nodes, back to front
     */
    protected final void showNodes(List<? extends Node> nodes) {
        getChildren().setAll(nodes);
        applyCss();
    }

    // ==================== Pointer ====================

    /**
     * Reacts to a click at a position of the plot.
     *
     * @param x the x position
     * @param y the y position
     */
    protected abstract void click(double x, double y);

    /**
     * Brings a data element out against the others, while the pointer is on it or on its legend
     * entry.
     *
     * @param key the data element, or {@code null} to end
     */
    public final void emphasize(Object key) {
        if (key != emphasized) {
            emphasized = key;
            showEmphasis(key);
        }
    }

    private void refreshEmphasis() {
        if (emphasized == null) {
            return;
        }
        if (!canStandOut(emphasized)) {
            emphasized = null;
        }
        showEmphasis(emphasized);
    }

    /**
     * Returns whether there still is something of a data element to bring out.
     *
     * @param key the data element
     * @return whether there is
     */
    protected boolean canStandOut(Object key) {
        return legendEntries().stream().anyMatch(entry -> entry.key() == key && entry.visible().get());
    }

    /**
     * Fades the others for a data element that shows, and brings all back for any other key.
     *
     * @param key the data element, or {@code null}
     */
    protected abstract void showEmphasis(Object key);

    /**
     * Fades nodes to the opacity the emphasis gives them.
     *
     * @param nodes   the nodes
     * @param opacity the opacity of each
     */
    protected final void fade(List<? extends Node> nodes, ToDoubleFunction<Node> opacity) {
        if (emphasis != null) {
            emphasis.stop();
            emphasis = null;
        }
        if (!context.canAnimate()) {
            nodes.forEach(node -> node.setOpacity(opacity.applyAsDouble(node)));
            return;
        }
        emphasis = new Timeline(new KeyFrame(EMPHASIS_DURATION, nodes.stream()
                .map(node -> new KeyValue(node.opacityProperty(), opacity.applyAsDouble(node)))
                .toArray(KeyValue[]::new)));
        emphasis.play();
    }
}
