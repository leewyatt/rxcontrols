package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.chart.RXChartLink;
import io.github.leewyatt.rxcontrols.chart.RXChartNode;
import io.github.leewyatt.rxcontrols.chart.RXSankeyChart.NodeAlignment;
import io.github.leewyatt.rxcontrols.chart.RXSankeyChart;
import javafx.scene.control.Label;
import javafx.scene.shape.ArcTo;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.PathElement;
import javafx.scene.shape.Rectangle;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.logging.Logger;
import java.util.stream.DoubleStream;

/**
 * Draws an {@link RXSankeyChart}: boxes in layers and ribbons between them.
 */
public final class SankeyPlot extends LinkPlot<SankeyPlot.Box, SankeyPlot.Ribbon> {

    private static final Logger LOGGER = Logger.getLogger(RXSankeyChart.class.getName());

    /** The distance of a name from its box, and at its other side. */
    private static final double LABEL_GAP = 6.0;

    /** The largest part of the width that the names at one side take. */
    private static final double MAX_LABEL_SHARE = 0.25;

    /** The width below which too little of a long name can be read. */
    private static final double MIN_LABEL_WIDTH = 48.0;

    /** The largest part of the way from layer to layer that the boxes take. */
    private static final double MAX_NODE_SHARE = 0.4;

    /** The least height of a box and a ribbon for the pointer. */
    private static final double REACH = 4.0;

    /** The way behind the edge of the entrance in which a box fades in. */
    private static final double FADE_WAY = 40.0;

    private static final double TOLERANCE = 0.01;

    private final RXSankeyChart chart;
    private final CartesianFrame frame = new CartesianFrame();
    private final Tween reveal = new Tween(1.0);
    private final Rectangle clip = new Rectangle();
    private NodeAlignment alignment;

    /** The layout of the data, or {@code null} if there is nothing to draw. */
    private SankeyLayout layout;
    private List<Box> placed = List.of();
    private List<Ribbon> drawn = List.of();
    private Set<RXChartLink> leftOut = Set.of();
    private double nodeWidth;

    /**
     * Creates the plot.
     *
     * @param chart   the chart
     * @param graph   the nodes of the chart
     * @param context what the chart offers
     */
    public SankeyPlot(RXSankeyChart chart, LinkGraph graph, ChartContext context) {
        super(chart, graph, context);
        this.chart = chart;
    }

    // ==================== Data ====================

    @Override
    Box createNode(RXChartNode node) {
        return new Box(node);
    }

    @Override
    Ribbon createLink(RXChartLink link) {
        return new Ribbon(link);
    }

    @Override
    boolean isDirected() {
        return true;
    }

    @Override
    double value(double incoming, double outgoing) {
        return Math.max(incoming, outgoing);
    }

    private NodeAlignment alignmentOrDefault() {
        return chart.getNodeAlignment() == null ? NodeAlignment.JUSTIFY : chart.getNodeAlignment();
    }

    /** {@inheritDoc} */
    @Override
    protected boolean read() {
        boolean changed = super.read();
        for (Box box : nodes) {
            box.incoming = 0.0;
            box.outgoing = 0.0;
        }
        for (Ribbon link : links) {
            if (link.next > 0.0) {
                link.source.outgoing += link.next;
                link.target.incoming += link.next;
            }
        }
        for (Box box : nodes) {
            double value = value(box.incoming, box.outgoing);
            if (value > 0.0) {
                box.value.setText(context.valueText(value));
            }
        }
        return changed | alignment != alignmentOrDefault();
    }

    /** Leaves out the links that would close a loop. */
    @Override
    void leaveOut() {
        List<Ribbon> candidates = links.stream().filter(link -> link.next > 0.0).toList();
        boolean[] closing = SankeyLayout.closing(nodes.size(), ends(nodes, candidates, link -> link.source),
                ends(nodes, candidates, link -> link.target));
        Set<RXChartLink> without = Collections.newSetFromMap(new IdentityHashMap<>());
        for (int i = 0; i < closing.length; i++) {
            if (closing[i]) {
                Ribbon link = candidates.get(i);
                link.next = 0.0;
                without.add(link.element);
                if (!leftOut.contains(link.element)) {
                    LOGGER.warning("The link from \"" + link.element.getSource() + "\" to \"" + link.element.getTarget()
                            + "\" is not drawn, because it closes a loop.");
                }
            }
        }
        leftOut = without;
    }

    /** The positions of the boxes at one end of the links. */
    private static int[] ends(List<Box> boxes, List<Ribbon> links, Function<Ribbon, Box> end) {
        Map<Box, Integer> positions = new IdentityHashMap<>();
        for (Box box : boxes) {
            positions.put(box, positions.size());
        }
        return links.stream().mapToInt(link -> positions.get(end.apply(link))).toArray();
    }

    /** {@inheritDoc} */
    @Override
    protected void commit() {
        double moved = moved();
        // The way of a new link depends on where its boxes come from, so these go on last.
        for (Ribbon link : links) {
            Course course = link.goal == null ? null : link.at(moved);
            link.from = course == null || course.thickness == 0.0 ? null : course;
            link.goal = null;
        }
        for (Box box : nodes) {
            box.from = box.goal != null && box.presence.at(progress()) > 0.0 ? box.at(moved) : null;
        }
        reveal.commit(progress());
        super.commit();
        alignment = alignmentOrDefault();
        drawn = links.stream().filter(link -> link.amount.target() > 0.0).toList();
        List<Box> former = placed;
        placed = nodes.stream().filter(box -> box.presence.target() > 0.0).toList();
        int[] formerly = placed.stream().mapToInt(former::indexOf).toArray();
        for (int i = 0; i < placed.size(); i++) {
            placed.get(i).index = i;
        }
        layout = drawn.isEmpty() ? null : new SankeyLayout(placed.size(), ends(placed, drawn, link -> link.source),
                ends(placed, drawn, link -> link.target),
                drawn.stream().mapToDouble(link -> link.amount.target()).toArray(), alignment, layout, formerly);
    }

    /** {@inheritDoc} */
    @Override
    protected void enter() {
        super.enter();
        reveal.startFrom(0.0);
    }

    /** How far everything is on the way to its place. In the entrance it is there from the start. */
    private double moved() {
        return isEntering() ? 1.0 : progress();
    }

    // ==================== Drawing ====================

    /** {@inheritDoc} */
    @Override
    protected void draw(double width, double height) {
        frame.width = width;
        frame.height = height;
        boolean room = width > 0.0 && height > 0.0;
        if (layout != null && room) {
            placeBoxes(width, height);
            placeRibbons(width, height);
        }
        double moved = moved();
        double edge = reveal.at(progress()) * (width + FADE_WAY);
        for (Box box : nodes) {
            if (box.presence.target() == 0.0 && box.from != null) {
                box.goal = box.from;
            }
            box.now = box.goal == null || !room ? null : box.at(moved);
            box.draw(edge);
        }
        for (Ribbon link : links) {
            if (link.amount.target() == 0.0) {
                link.goal = link.from == null ? null : link.from.narrow(link.source.from, link.source.goal,
                        link.target.from, link.target.goal);
            }
            link.now = link.goal == null || !room ? null : link.at(moved);
            link.draw();
        }
        clip.setWidth(edge);
        clip.setHeight(height);
        linkLayer.setClip(edge < width ? clip : null);
    }

    private void placeBoxes(double width, double height) {
        int count = layout.layerCount();
        double nameHeight = 0.0;
        double valueHeight = 0.0;
        double left = 0.0;
        double right = 0.0;
        if (chart.isLabelsVisible()) {
            for (Box box : placed) {
                nameHeight = Math.max(nameHeight, box.name.prefHeight(-1.0));
                valueHeight = Math.max(valueHeight, box.value.prefHeight(-1.0));
                int layer = layout.layer(box.index);
                left = layer == 0 ? Math.max(left, box.labelWidth()) : left;
                right = layer == count - 1 ? Math.max(right, box.labelWidth()) : right;
            }
            left = Math.min(left, width * MAX_LABEL_SHARE - LABEL_GAP);
            right = Math.min(right, width * MAX_LABEL_SHARE - LABEL_GAP);
            left = left < MIN_LABEL_WIDTH && left < widest(0) ? 0.0 : left + LABEL_GAP;
            right = right < MIN_LABEL_WIDTH && right < widest(count - 1) ? 0.0 : right + LABEL_GAP;
        }
        layout.place(height, Math.max(0.0, chart.getNodeGap()), nameHeight + valueHeight);
        double steps = count - 1.0;
        double full = width - left - right;
        nodeWidth = Math.max(0.0, Math.min(chart.getNodeWidth(), full / steps * MAX_NODE_SHARE));
        for (Box box : placed) {
            int layer = layout.layer(box.index);
            double x = snapPositionX(left + (full - nodeWidth) * layer / steps);
            double boxHeight = layout.height(box.index);
            box.goal = new Place(x / width, (layout.center(box.index) - boxHeight / 2.0) / height,
                    boxHeight / height);
        }
        // From right to left: how far a name can go on depends on what is at its right.
        for (int layer = count - 1; layer >= 0; layer--) {
            double free = layer == 0 ? left - LABEL_GAP : layer == count - 1 ? right - LABEL_GAP
                    : (full - nodeWidth) / steps - nodeWidth - 2.0 * LABEL_GAP;
            chooseLabels(layer, free, nameHeight, valueHeight);
        }
    }

    private double widest(int layer) {
        return placed.stream().filter(box -> layout.layer(box.index) == layer).mapToDouble(Box::labelWidth).max()
                .orElse(0.0);
    }

    /** Chooses the texts of a layer: with the values if there is room for all, else the names that fit. */
    private void chooseLabels(int layer, double free, double nameHeight, double valueHeight) {
        List<Box> boxes = Arrays.stream(layout.nodes(layer)).mapToObj(placed::get).toList();
        double both = nameHeight + valueHeight;
        boolean outside = layer == 0 || layer == layout.layerCount() - 1;
        boolean valued = true;
        for (int i = 0; i < boxes.size() && valued; i++) {
            Box box = boxes.get(i);
            double room = outside || free >= box.labelWidth() ? free : roomAfter(box, layer, both);
            // A number that is cut off could be taken for a smaller one.
            valued = Math.ceil(box.value.prefWidth(-1.0)) <= room + TOLERANCE && (i == 0
                    || labelTop(box.goal, both) - labelTop(boxes.get(i - 1).goal, both) >= both - TOLERANCE);
        }
        List<Double> taken = new ArrayList<>();
        List<Box> largestFirst = new ArrayList<>(boxes);
        largestFirst.sort(Comparator.comparingDouble((Box box) -> -box.goal.height));
        for (Box box : largestFirst) {
            double top = labelTop(box.goal, nameHeight);
            box.free = outside || free >= box.labelWidth() ? free : roomAfter(box, layer, valued ? both : nameHeight);
            boolean fits = valued || taken.stream().allMatch(other -> Math.abs(other - top) >= nameHeight - TOLERANCE);
            boolean readable = box.free >= Math.min(MIN_LABEL_WIDTH, box.labelWidth());
            box.labeled = chart.isLabelsVisible() && fits && readable;
            box.valued = valued;
            box.before = layer == 0;
            if (box.labeled) {
                taken.add(top);
            }
        }
    }

    /** Returns the width up to the first box or text at the right of a box, or up to the edge of the chart. */
    private double roomAfter(Box box, int layer, double labelHeight) {
        double top = labelTop(box.goal, labelHeight);
        double start = box.goal.x * frame.width + nodeWidth + LABEL_GAP;
        for (int next = layer + 1; next < layout.layerCount(); next++) {
            for (int index : layout.nodes(next)) {
                Box other = placed.get(index);
                if (other.top() < top + labelHeight && other.bottom() > top) {
                    return other.goal.x * frame.width - LABEL_GAP - start;
                }
            }
        }
        return frame.width - start;
    }

    /** A text is beside the middle of its box, as far as the edges of the chart allow. */
    private double labelTop(Place place, double labelHeight) {
        double middle = (place.y + place.height / 2.0) * frame.height;
        return Math.max(0.0, Math.min(frame.height - labelHeight, middle - labelHeight / 2.0));
    }

    private void placeRibbons(double width, double height) {
        for (int i = 0; i < drawn.size(); i++) {
            Ribbon link = drawn.get(i);
            double start = link.source.goal.x * width + nodeWidth;
            double end = link.target.goal.x * width;
            double[] y = Arrays.stream(layout.course(i)).map(at -> at / height).toArray();
            double[] u = new double[y.length];
            int last = y.length - 1;
            double step = (end - start + nodeWidth) / last;
            // A lane is passed in the middle of its layer.
            Arrays.setAll(u, at -> at == 0 ? 0.0 : at == last ? 1.0 : (step * at - nodeWidth / 2.0) / (end - start));
            double[] slopes = SmoothCurve.slopes(u, y, y.length);
            slopes[0] = 0.0;
            slopes[last] = 0.0;
            link.goal = new Course(u, y, slopes, link.amount.target() * layout.scale() / height);
        }
    }

    // ==================== Pointer ====================

    @Override
    Box nodeAt(double x, double y) {
        for (Box box : nodes) {
            if (box.now == null || box.presence.target() == 0.0) {
                continue;
            }
            double left = box.now.x * frame.width;
            double middle = (box.now.y + box.now.height / 2.0) * frame.height;
            boolean inside = x >= left && x <= left + nodeWidth
                    && Math.abs(y - middle) <= Math.max(REACH, box.now.height * frame.height) / 2.0;
            if (inside || box.name.isVisible() && box.name.getBoundsInParent().contains(x, y)
                    || box.value.isVisible() && box.value.getBoundsInParent().contains(x, y)) {
                return box;
            }
        }
        return null;
    }

    @Override
    Ribbon linkAt(double x, double y) {
        for (Ribbon link : frontToBack()) {
            if (link.amount.target() > 0.0 && link.isDrawn() && link.covers(x, y)) {
                return link;
            }
        }
        return null;
    }

    /** The place of a box: its left and upper edge and its height, as parts of the plot. */
    private record Place(double x, double y, double height) {

        private Place towards(Place goal, double progress) {
            return new Place(mix(x, goal.x, progress), mix(y, goal.y, progress), mix(height, goal.height, progress));
        }

        /** Where a height in this box is in another one. */
        private double map(double at, Place other) {
            return other.y + (height > 0.0 ? (at - y) / height : 0.5) * other.height;
        }
    }

    private static double mix(double from, double to, double progress) {
        return from + (to - from) * progress;
    }

    /**
     * The way of a ribbon: a curve through points from 0 at its source to 1 at its target, and its
     * width; heights are parts of the plot.
     */
    private record Course(double[] u, double[] y, double[] slopes, double thickness) {

        /** Returns a curve that is a mixture of both all the way. */
        private Course towards(Course goal, double progress) {
            if (progress >= 1.0) {
                return goal;
            }
            double[] points = DoubleStream.concat(Arrays.stream(u), Arrays.stream(goal.u)).sorted().distinct()
                    .toArray();
            double[] heights = new double[points.length];
            double[] rises = new double[points.length];
            for (int i = 0; i < points.length; i++) {
                heights[i] = mix(at(points[i]), goal.at(points[i]), progress);
                rises[i] = mix(slopeAt(points[i]), goal.slopeAt(points[i]), progress);
            }
            return new Course(points, heights, rises, mix(thickness, goal.thickness, progress));
        }

        private double at(double point) {
            return SmoothCurve.at(u, y, slopes, u.length, point);
        }

        private double slopeAt(double point) {
            return SmoothCurve.slopeAt(u, y, slopes, u.length, point);
        }

        /** Returns a course without width between the same points of the boxes at other places. */
        private Course narrow(Place source, Place newSource, Place target, Place newTarget) {
            return new Course(new double[] {0.0, 1.0}, new double[] {source.map(y[0], newSource),
                    target.map(y[y.length - 1], newTarget)}, new double[2], 0.0);
        }
    }

    /** The box of a node. */
    final class Box extends LinkPlot.NodeMark {

        private final Label value = new Label();

        /** The position among the boxes of the layout. */
        private int index;

        // Where the transition starts and ends, and where the box is now.
        private Place from;
        private Place goal;
        private Place now;

        private boolean labeled;
        private boolean valued;

        /** Whether the texts are before the box; the room they have. */
        private boolean before;
        private double free;

        private Box(RXChartNode node) {
            super(node);
            value.getStyleClass().add("value");
            value.setVisible(false);
            root.getChildren().add(value);
        }

        private double labelWidth() {
            return Math.ceil(Math.max(name.prefWidth(-1.0), value.prefWidth(-1.0)));
        }

        private double labelHeight() {
            return name.prefHeight(-1.0) + (valued ? value.prefHeight(-1.0) : 0.0);
        }

        /** Where the box or its text begins, whichever is higher. */
        private double top() {
            double top = goal.y * frame.height;
            return labeled ? Math.min(top, labelTop(goal, labelHeight())) : top;
        }

        private double bottom() {
            double bottom = (goal.y + goal.height) * frame.height;
            return labeled ? Math.max(bottom, labelTop(goal, labelHeight()) + labelHeight()) : bottom;
        }

        private Place at(double progress) {
            return from == null || progress >= 1.0 ? goal : from.towards(goal, progress);
        }

        private void draw(double edge) {
            double opacity = now == null ? 0.0 : presence.at(progress())
                    * Math.max(0.0, Math.min(1.0, (edge - now.x * frame.width) / FADE_WAY));
            root.setVisible(opacity > 0.0);
            if (!root.isVisible()) {
                return;
            }
            shape.setOpacity(opacity);
            shape.setFill(color);
            shape.setStroke(null);
            double x = now.x * frame.width;
            // A box that is thinner than a pixel can still be seen.
            double height = Math.max(1.0, now.height * frame.height);
            double y = (now.y + now.height / 2.0) * frame.height - height / 2.0;
            shape.getElements().setAll(outline(x, y, x + nodeWidth, y + height));
            double top = labelTop(now, labelHeight());
            place(name, labeled, x, top, opacity);
            place(value, labeled && valued, x, top + name.prefHeight(-1.0), opacity);
        }

        private List<PathElement> outline(double left, double top, double right, double bottom) {
            double radius = Math.max(0.0, Math.min(chart.getNodeRadius(), Math.min(right - left, bottom - top) / 2.0));
            return List.of(new MoveTo(left + radius, top), new LineTo(right - radius, top),
                    corner(radius, right, top + radius), new LineTo(right, bottom - radius),
                    corner(radius, right - radius, bottom), new LineTo(left + radius, bottom),
                    corner(radius, left, bottom - radius), new LineTo(left, top + radius),
                    corner(radius, left + radius, top), new ClosePath());
        }

        private static ArcTo corner(double radius, double x, double y) {
            return new ArcTo(radius, radius, 0.0, x, y, false, true);
        }

        private void place(Label label, boolean shown, double x, double y, double opacity) {
            label.setVisible(shown);
            label.setOpacity(opacity);
            double width = Math.max(0.0, Math.min(Math.ceil(label.prefWidth(-1.0)), free));
            label.resizeRelocate(before ? x - LABEL_GAP - width : x + nodeWidth + LABEL_GAP, snapPositionY(y), width,
                    label.prefHeight(-1.0));
        }
    }

    /** The ribbon of a link. */
    final class Ribbon extends LinkPlot.LinkMark<Box> {

        private Course from;
        private Course goal;
        private Course now;

        // The drawn curve in pixels.
        private double[] c;
        private double[] v;
        private double[] slopes;

        private Ribbon(RXChartLink link) {
            super(link);
        }

        private Course at(double progress) {
            if (progress >= 1.0) {
                return goal;
            }
            Course start = from;
            if (start == null) {
                start = goal.narrow(source.goal, source.from == null ? source.goal : source.from, target.goal,
                        target.from == null ? target.goal : target.from);
            }
            return start.towards(goal, progress);
        }

        private boolean isDrawn() {
            return now != null && now.thickness > 0.0;
        }

        private void draw() {
            List<PathElement> elements = new ArrayList<>();
            if (isDrawn()) {
                double start = source.now.x * frame.width + nodeWidth;
                double end = Math.max(start + 1.0, target.now.x * frame.width);
                int count = now.u.length;
                double half = now.thickness * frame.height / 2.0;
                c = Arrays.stream(now.u).map(at -> mix(start, end, at)).toArray();
                v = Arrays.stream(now.y).map(at -> at * frame.height).toArray();
                slopes = Arrays.stream(now.slopes).map(slope -> slope * frame.height / (end - start)).toArray();
                LineShapes.area(frame, c, Arrays.stream(v).map(at -> at - half).toArray(), slopes,
                        Arrays.stream(v).map(at -> at + half).toArray(), slopes, count, true, elements);
                paint(start, 0.0, end, 0.0);
            }
            ribbon.getElements().setAll(elements);
        }

        private boolean covers(double x, double y) {
            return x >= c[0] && x <= c[c.length - 1] && Math.abs(y - SmoothCurve.at(c, v, slopes, c.length, x))
                    <= Math.max(REACH, now.thickness * frame.height) / 2.0;
        }
    }
}
