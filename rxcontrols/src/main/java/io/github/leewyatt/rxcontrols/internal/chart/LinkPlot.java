package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.chart.RXChartLink;
import io.github.leewyatt.rxcontrols.chart.RXChartNode;
import io.github.leewyatt.rxcontrols.chart.RXLinkChart;
import javafx.geometry.NodeOrientation;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Path;

import java.text.Bidi;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Base of the plots that draw nodes with links between them: keeps the marks of both, and lets
 * the ones under the pointer stand out with what they are connected to.
 *
 * @param <N> the type of the marks of the nodes
 * @param <L> the type of the marks of the links
 */
abstract class LinkPlot<N extends LinkPlot.NodeMark, L extends LinkPlot.LinkMark<N>> extends ChartPlot {

    private static final double LINK_OPACITY = 0.5;
    private static final double LINK_OPACITY_IN_FRONT = 0.8;
    private static final double LINK_OPACITY_BEHIND = 0.08;
    private static final double NODE_OPACITY_BEHIND = 0.2;
    private static final double ROUNDING_NOISE = 1e-9;

    /** The marks of the nodes, in the order of the nodes. */
    final List<N> nodes = new ArrayList<>();

    /** The marks of the links, in the order of the data. */
    final List<L> links = new ArrayList<>();

    private final RXLinkChart chart;
    private final LinkGraph graph;
    final Group linkLayer = new Group();
    private final Group nodeLayer = new Group();

    LinkPlot(RXLinkChart chart, LinkGraph graph, ChartContext context) {
        super(context);
        this.chart = chart;
        this.graph = graph;
        linkLayer.setAutoSizeChildren(false);
        nodeLayer.setAutoSizeChildren(false);
        getChildren().addAll(linkLayer, nodeLayer);
    }

    // ==================== Data ====================

    /** Creates the mark of a node. */
    abstract N createNode(RXChartNode node);

    /** Creates the mark of a link. */
    abstract L createLink(RXChartLink link);

    /** Decides which links are not drawn although both nodes are: sets their next amount to 0. */
    void leaveOut() {
    }

    /** Whether the links have a direction that the texts tell. */
    abstract boolean isDirected();

    /** {@inheritDoc} */
    @Override
    protected boolean hasData() {
        return links.stream().anyMatch(link -> link.amount.target() > 0.0);
    }

    /** {@inheritDoc} */
    @Override
    protected boolean read() {
        List<RXChartNode> elements = graph.nodes();
        List<N> formerNodes = List.copyOf(nodes);
        nodes.forEach(this::follow);
        List<RXChartLink> data = chart.getData() == null ? List.of() : chart.getData();
        followNewLinks(data);
        links.forEach(this::follow);
        List<L> formerLinks = List.copyOf(links);
        boolean changed = ElementMark.match(nodes, elements, this::createNode)
                | ElementMark.match(links, data, this::createLink);
        Map<RXChartNode, N> marks = new IdentityHashMap<>();
        for (N node : nodes) {
            int index = elements.indexOf(node.element);
            if (index >= 0) {
                node.color = context.color(index, node.element.getColor());
            }
            node.show();
            marks.put(node.element, node);
        }
        for (L link : links) {
            if (!link.gone) {
                link.source = marks.get(graph.node(link.element.getSource()));
                link.target = marks.get(graph.node(link.element.getTarget()));
            }
            boolean drawn = link.isShown() && link.isConnected() && link.source.isShown() && link.target.isShown();
            link.next = drawn ? ItemMark.drawnValue(link.element.getValue()) : 0.0;
        }
        leaveOut();
        for (L link : links) {
            changed |= link.amount.aim(link.next);
        }
        for (N node : nodes) {
            boolean used = links.stream().anyMatch(link -> link.next > 0.0 && link.touches(node));
            changed |= node.presence.aim(used ? 1.0 : 0.0);
        }
        if (!nodes.equals(formerNodes) || !links.equals(formerLinks)) {
            showMarks();
        } else {
            orderLinks();
        }
        return changed;
    }

    /** Lets a mark go on with the node that now has its name, such as one given for the sake of its color. */
    private void follow(N mark) {
        RXChartNode node = graph.node(mark.name.getText());
        if (node != null && node != mark.element && nodes.stream().noneMatch(other -> other.element == node)) {
            mark.element = node;
        }
    }

    /**
     * Lets a mark go on with a new link between the same nodes, as after the data were loaded again. Of several
     * links between two nodes, nothing tells which is which.
     */
    private void followNewLinks(List<RXChartLink> data) {
        Map<List<String>, List<L>> former = links.stream().filter(mark -> !mark.gone)
                .collect(Collectors.groupingBy(mark -> ends(mark.element)));
        data.stream().collect(Collectors.groupingBy(LinkPlot::ends)).forEach((ends, now) -> {
            List<L> marks = former.getOrDefault(ends, List.of());
            if (marks.size() == 1 && now.size() == 1) {
                marks.get(0).element = now.get(0);
            }
        });
    }

    private static List<String> ends(RXChartLink link) {
        return Arrays.asList(link.getSource(), link.getTarget());
    }

    /** Lets a mark whose link is between other nodes now fade where it is; the link gets another one. */
    private void follow(L mark) {
        RXChartLink link = mark.element;
        if (!mark.gone && mark.isConnected() && (graph.node(link.getSource()) != mark.source.element
                || graph.node(link.getTarget()) != mark.target.element)) {
            mark.element = new RXChartLink(link.getSource(), link.getTarget(), link.getValue());
            mark.element.setColor(link.getColor());
        }
    }

    private void showMarks() {
        nodeLayer.getChildren().setAll(nodes.stream().map(node -> node.root).toList());
        orderLinks();
        applyCss();
    }

    /** Puts narrow links in front of wide ones, where they can still be seen and reached. */
    private void orderLinks() {
        List<Node> ordered = new ArrayList<>(links.stream()
                .sorted(Comparator.comparingDouble((L link) -> -link.next))
                .map(link -> link.root)
                .toList());
        if (!ordered.equals(linkLayer.getChildren())) {
            linkLayer.getChildren().setAll(ordered);
        }
    }

    /** {@inheritDoc} */
    @Override
    protected void commit() {
        double progress = progress();
        for (L link : links) {
            link.amount.commit(progress);
        }
        nodes.forEach(node -> node.presence.commit(progress));
        double shown = links.stream().mapToDouble(link -> link.amount.at(0.0)).sum();
        drop(shown * Tween.FADED);
    }

    /** {@inheritDoc} */
    @Override
    protected void enter() {
        links.forEach(link -> link.amount.startFrom(link.amount.target()));
        nodes.forEach(node -> node.presence.startFrom(node.presence.target()));
    }

    /** {@inheritDoc} */
    @Override
    protected void settle() {
        drop(Double.POSITIVE_INFINITY);
    }

    /** Drops the links that have left the data and are not wider than a value, then the nodes without a link. */
    private void drop(double width) {
        boolean dropped = links.removeIf(link -> link.gone && link.amount.at(0.0) <= width);
        dropped |= nodes.removeIf(node -> node.gone && links.stream().noneMatch(link -> link.touches(node)));
        if (dropped) {
            showMarks();
        }
    }

    /** {@inheritDoc} */
    @Override
    public List<LegendEntry> legendEntries() {
        List<LegendEntry> entries = new ArrayList<>();
        List<RXChartNode> elements = graph.nodes();
        for (int i = 0; i < elements.size(); i++) {
            RXChartNode node = elements.get(i);
            entries.add(new LegendEntry(node, node.getName(), context.color(i, node.getColor()),
                    node.visibleProperty()));
        }
        return entries;
    }

    /** Works out what comes in and goes out at each node now. */
    final void measureNodes(double progress) {
        for (N node : nodes) {
            node.incoming = 0.0;
            node.outgoing = 0.0;
        }
        for (L link : links) {
            if (link.isConnected()) {
                link.shown = link.amount.at(progress);
                link.source.outgoing += link.shown;
                link.target.incoming += link.shown;
            }
        }
    }

    // ==================== Pointer ====================

    /** Finds the node at a position, or {@code null}. */
    abstract N nodeAt(double x, double y);

    /** Finds the link at a position, or {@code null}. */
    abstract L linkAt(double x, double y);

    /** The links from the front one to the back one. */
    final List<L> frontToBack() {
        List<L> ordered = new ArrayList<>(links);
        ordered.sort(Comparator.comparingInt((L link) -> -linkLayer.getChildren().indexOf(link.root)));
        return ordered;
    }

    /** {@inheritDoc} */
    @Override
    protected void hover(double x, double y) {
        N node = nodeAt(x, y);
        if (node != null) {
            emphasize(node.element);
            context.showTooltip(null, rows(node), x, y);
            return;
        }
        L link = linkAt(x, y);
        if (link == null) {
            endHover();
            return;
        }
        emphasize(link.element);
        context.showTooltip(null, List.of(new TooltipRow(link.keyColor(), name(link),
                context.valueText(link.amount.target()))), x, y);
    }

    private String name(L link) {
        String name = link.element.getName();
        if (name != null && !name.isEmpty()) {
            return name;
        }
        String from = link.source.element.getName();
        String to = link.target.element.getName();
        return from + (!isDirected() ? " \u2013 " : isLeftward(from, to) ? " \u2190 " : " \u2192 ") + to;
    }

    /** Whether the first of two names is at the right of the second one. */
    private boolean isLeftward(String from, String to) {
        boolean first = isRightToLeft(from);
        return first == isRightToLeft(to) ? first
                : chart.getEffectiveNodeOrientation() == NodeOrientation.RIGHT_TO_LEFT;
    }

    private static boolean isRightToLeft(String text) {
        return !new Bidi(text, Bidi.DIRECTION_DEFAULT_LEFT_TO_RIGHT).baseIsLeftToRight();
    }

    /** The value of a node, given what comes in and what goes out. */
    abstract double value(double incoming, double outgoing);

    private List<TooltipRow> rows(N node) {
        double incoming = links.stream().filter(link -> link.target == node).mapToDouble(link -> link.amount.target())
                .sum();
        double outgoing = links.stream().filter(link -> link.source == node).mapToDouble(link -> link.amount.target())
                .sum();
        double value = value(incoming, outgoing);
        List<TooltipRow> rows = new ArrayList<>();
        rows.add(new TooltipRow(node.color, node.element.getName(), context.valueText(value)));
        // Two sums that both are the value of the node say nothing new.
        boolean differ = value - Math.min(incoming, outgoing) > value * ROUNDING_NOISE;
        if (isDirected() && incoming > 0.0 && outgoing > 0.0 && differ) {
            rows.add(new TooltipRow(null, chart.getIncomingText(), context.valueText(incoming)));
            rows.add(new TooltipRow(null, chart.getOutgoingText(), context.valueText(outgoing)));
        }
        return rows;
    }

    /** {@inheritDoc} */
    @Override
    protected void endHover() {
        emphasize(null);
        context.hideTooltip();
    }

    /** {@inheritDoc} */
    @Override
    protected void click(double x, double y) {
        N node = nodeAt(x, y);
        L link = node == null ? linkAt(x, y) : null;
        if (node != null) {
            context.fireAction(node.element, -1);
        } else if (link != null) {
            context.fireAction(link.element, -1);
        }
    }

    /** {@inheritDoc} */
    @Override
    protected boolean canStandOut(Object key) {
        return links.stream().anyMatch(link -> link.isIn(key));
    }

    /** {@inheritDoc} */
    @Override
    protected void showEmphasis(Object key) {
        boolean all = key == null || !canStandOut(key);
        Map<Node, Double> opacities = new IdentityHashMap<>();
        nodes.forEach(node -> opacities.put(node.root, all || node.element == key ? 1.0 : NODE_OPACITY_BEHIND));
        for (L link : links) {
            boolean front = link.isIn(key);
            opacities.put(link.root, all ? LINK_OPACITY : front ? LINK_OPACITY_IN_FRONT : LINK_OPACITY_BEHIND);
            if (front) {
                opacities.put(link.source.root, 1.0);
                opacities.put(link.target.root, 1.0);
            }
        }
        fade(new ArrayList<>(opacities.keySet()), opacities::get);
    }

    /** The mark of a node: its shape and its name. */
    static class NodeMark extends ElementMark<RXChartNode> {

        /** 1 for a node with links, 0 for any other. */
        final Tween presence = new Tween(0.0);
        final Path shape = new Path();
        final Label name = new Label();
        final Group root = new Group(shape, name);
        Color color;

        // What the links bring and take now.
        double incoming;
        double outgoing;

        NodeMark(RXChartNode node) {
            super(node);
            root.setAutoSizeChildren(false);
            root.getStyleClass().add("node");
            shape.getStyleClass().add("shape");
            name.getStyleClass().add("name");
            name.setVisible(false);
        }

        void show() {
            name.setText(element.getName());
        }
    }

    /** The mark of a link: a ribbon between two nodes. */
    static class LinkMark<N extends NodeMark> extends ElementMark<RXChartLink> {

        final Tween amount = new Tween(0.0);
        final Path ribbon = new Path();
        final Group root = new Group(ribbon);
        N source;
        N target;

        /** The amount to aim at. */
        double next;

        /** The amount shown now. */
        double shown;

        LinkMark(RXChartLink link) {
            super(link);
            root.setAutoSizeChildren(false);
            root.getStyleClass().add("link");
            root.setOpacity(LINK_OPACITY);
            ribbon.getStyleClass().add("ribbon");
            ribbon.setStroke(null);
        }

        final boolean isConnected() {
            return source != null && target != null;
        }

        final boolean touches(NodeMark node) {
            return source == node || target == node;
        }

        /** Whether the link is drawn, and is the given data element or starts or ends at it. */
        final boolean isIn(Object key) {
            return amount.target() > 0.0 && (element == key || source.element == key || target.element == key);
        }

        /** Fills the ribbon with its own color, or from the color of one node to that of the other. */
        final void paint(double startX, double startY, double endX, double endY) {
            Color own = element.getColor();
            if (own != null || source.color.equals(target.color)) {
                ribbon.setFill(own != null ? own : source.color);
                return;
            }
            ribbon.setFill(new LinearGradient(startX, startY, endX, endY, false, CycleMethod.NO_CYCLE,
                    new Stop(0.0, source.color), new Stop(1.0, target.color)));
        }

        final Color keyColor() {
            return element.getColor() == null ? source.color : element.getColor();
        }
    }
}
