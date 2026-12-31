package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.chart.RXChartLink;
import io.github.leewyatt.rxcontrols.chart.RXChartNode;
import io.github.leewyatt.rxcontrols.chart.RXChordChart;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.NodeOrientation;
import javafx.scene.control.Label;
import javafx.scene.shape.ArcTo;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.PathElement;
import javafx.scene.shape.QuadCurveTo;
import javafx.scene.shape.StrokeLineJoin;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Draws an {@link RXChordChart}: the ring of nodes and the ribbons across it.
 */
public final class ChordPlot extends LinkPlot<ChordPlot.Arc, ChordPlot.Chord> {

    private static final double NAME_GAP = 8.0;

    /** The least distance of two names. */
    private static final double NAME_DISTANCE = 2.0;

    /** The part of the room the ring keeps if the names are long. */
    private static final double MIN_RADIUS_SHARE = 0.55;

    /** The largest part of the radius that the ring takes. */
    private static final double MAX_RING_SHARE = 0.4;

    /** The largest part of the circle that all gaps take. */
    private static final double MAX_GAP_SHARE = 0.3;

    /** The distance of the ribbons from the ring; larger where a link with a direction ends. */
    private static final double RIBBON_GAP = 2.0;
    private static final double TARGET_GAP = 9.0;

    /** The part of the entrance after which the ribbons and the names appear. */
    private static final double RING_FIRST = 0.4;

    private final RXChordChart chart;

    /** How far the ring is open: 1, or 0 without any link. */
    private final Tween opening = new Tween(0.0);

    // The drawn ring, for finding the node under the pointer.
    private double centerX;
    private double centerY;
    private double outer;
    private double inner;

    /**
     * Creates the plot.
     *
     * @param chart   the chart
     * @param graph   the nodes of the chart
     * @param context what the chart offers
     */
    public ChordPlot(RXChordChart chart, LinkGraph graph, ChartContext context) {
        super(chart, graph, context);
        this.chart = chart;
        // Like a clock face, a ring is not mirrored.
        setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
    }

    // ==================== Data ====================

    @Override
    Arc createNode(RXChartNode node) {
        return new Arc(node);
    }

    @Override
    Chord createLink(RXChartLink link) {
        return new Chord(link);
    }

    @Override
    boolean isDirected() {
        return chart.isDirected();
    }

    @Override
    double value(double incoming, double outgoing) {
        return incoming + outgoing;
    }

    /** {@inheritDoc} */
    @Override
    protected boolean read() {
        List<Arc> former = List.copyOf(nodes);
        // The arcs move to another order, too.
        boolean changed = super.read() | !nodes.equals(former);
        return changed | opening.aim(links.stream().anyMatch(link -> link.next > 0.0) ? 1.0 : 0.0);
    }

    /** {@inheritDoc} */
    @Override
    protected void commit() {
        opening.commit(progress());
        super.commit();
        turnFromFormerPlaces();
    }

    /** Lets arcs and ends of ribbons that have another place in the order now come from where they are drawn. */
    private void turnFromFormerPlaces() {
        for (Arc arc : nodes) {
            arc.former = arc.sweep == 0.0 ? Double.NaN : arc.start;
            arc.turn.startFrom(0.0);
        }
        for (Chord chord : links) {
            chord.formerSource = chord.sourceSweep == 0.0 ? Double.NaN : chord.sourceStart;
            chord.formerTarget = chord.targetSweep == 0.0 ? Double.NaN : chord.targetStart;
            chord.sourceTurn.startFrom(0.0);
            chord.targetTurn.startFrom(0.0);
        }
        measureNodes(0.0);
        placeArcs(0.0);
        nodes.forEach(arc -> arc.turn.startFrom(turn(arc.former, arc.start)));
        placeArcs(0.0);
        placeEnds(0.0);
        for (Chord chord : links) {
            chord.sourceTurn.startFrom(turn(chord.formerSource, chord.sourceStart));
            chord.targetTurn.startFrom(turn(chord.formerTarget, chord.targetStart));
        }
    }

    /** The shorter way back to a former angle, 0 without one. */
    private static double turn(double former, double angle) {
        return Double.isNaN(former) ? 0.0 : Math.IEEEremainder(former - angle, 360.0);
    }

    /** {@inheritDoc} */
    @Override
    protected void enter() {
        super.enter();
        opening.startFrom(0.0);
        nodes.forEach(arc -> arc.turn.startFrom(0.0));
        links.forEach(chord -> {
            chord.sourceTurn.startFrom(0.0);
            chord.targetTurn.startFrom(0.0);
        });
    }

    // ==================== Drawing ====================

    /** {@inheritDoc} */
    @Override
    protected void draw(double width, double height) {
        double progress = progress();
        double appeared = Math.max(0.0, (opening.at(progress) - RING_FIRST) / (1.0 - RING_FIRST));
        measureNodes(progress);
        measureRing(width, height, progress);
        placeArcs(progress);
        placeEnds(progress);
        for (Arc arc : nodes) {
            RingShapes.slice(arc.shape, centerX, centerY, inner, outer, arc.start, arc.sweep, 0.0,
                    Math.max(0.0, chart.getNodeRadius()));
            arc.shape.setFill(arc.color);
            arc.shape.setStroke(arc.color);
        }
        double end = inner - (chart.isDirected() ? TARGET_GAP : RIBBON_GAP);
        for (Chord chord : links) {
            chord.ribbon.setOpacity(appeared);
            chord.draw(centerX, centerY, Math.max(0.0, inner - RIBBON_GAP), Math.max(0.0, end));
        }
        placeNames(width, height, progress, appeared);
    }

    private void measureRing(double width, double height, double progress) {
        centerX = width / 2.0;
        centerY = height / 2.0;
        double room = Math.max(0.0, Math.min(width, height) / 2.0);
        outer = room;
        if (chart.isLabelsVisible()) {
            for (Arc arc : nodes) {
                double left = Math.min(width / 2.0 - Math.ceil(arc.name.prefWidth(-1.0)),
                        height / 2.0 - arc.name.prefHeight(-1.0)) - NAME_GAP;
                // The ring grows and shrinks as the names come and go.
                outer = Math.min(outer, room - (room - left) * arc.presence.at(progress));
            }
            outer = Math.max(outer, room * MIN_RADIUS_SHARE);
        }
        inner = outer - Math.max(0.0, Math.min(chart.getNodeWidth(), outer * MAX_RING_SHARE));
    }

    private void placeArcs(double progress) {
        double open = opening.at(progress);
        double total = 0.0;
        double present = 0.0;
        for (Arc arc : nodes) {
            total += arc.incoming + arc.outgoing;
            present += arc.presence.at(progress);
        }
        double middle = (inner + outer) / 2.0;
        // A ring of one node has no gap; that of the second one opens with it.
        double gaps = middle > 0.0 ? Math.toDegrees(Math.max(0.0, chart.getNodeGap()) / middle)
                * Math.max(0.0, Math.min(present, 2.0 * present - 2.0)) : 0.0;
        gaps = Math.min(gaps, 360.0 * MAX_GAP_SHARE);
        double unit = total > 0.0 ? (360.0 - gaps) / total : 0.0;
        double angle = chart.getStartAngle();
        for (Arc arc : nodes) {
            double gap = present > 0.0 ? gaps * arc.presence.at(progress) / present : 0.0;
            arc.start = angle - open * gap / 2.0 + arc.turn.at(progress);
            arc.sweep = -open * unit * (arc.incoming + arc.outgoing);
            angle += arc.sweep - open * gap;
        }
    }

    /**
     * Divides each arc among the links of its node. A link to the next node clockwise is at the end
     * of the arc and one to the node before it at the start, so that ribbons do not cross right
     * at the ring.
     */
    private void placeEnds(double progress) {
        for (int i = 0; i < nodes.size(); i++) {
            nodes.get(i).position = i;
            nodes.get(i).ends.clear();
        }
        for (int i = 0; i < links.size(); i++) {
            Chord chord = links.get(i);
            chord.sourceSweep = 0.0;
            chord.targetSweep = 0.0;
            if (chord.isConnected() && chord.shown > 0.0) {
                chord.source.ends.add(new End(chord, true, away(chord.source, chord.target), i));
                chord.target.ends.add(new End(chord, false, away(chord.target, chord.source), i));
            }
        }
        for (Arc arc : nodes) {
            arc.ends.sort(Comparator.comparingInt((End end) -> -end.away).thenComparingInt(end ->
                    // Several links between the same two nodes lie side by side, not across each other.
                    arc.position <= end.partner().position ? end.index : -end.index));
            double sum = arc.incoming + arc.outgoing;
            double angle = arc.start;
            for (End end : arc.ends) {
                double sweep = arc.sweep * end.chord.shown / sum;
                if (end.source) {
                    end.chord.sourceStart = angle + end.chord.sourceTurn.at(progress);
                    end.chord.sourceSweep = sweep;
                } else {
                    end.chord.targetStart = angle + end.chord.targetTurn.at(progress);
                    end.chord.targetSweep = sweep;
                }
                angle += sweep;
            }
        }
    }

    /** How many nodes a node is from another one, clockwise. */
    private int away(Arc from, Arc to) {
        return Math.floorMod(to.position - from.position, nodes.size());
    }

    private void placeNames(double width, double height, double progress, double appeared) {
        List<Bounds> taken = new ArrayList<>();
        List<Arc> largestFirst = new ArrayList<>(nodes);
        largestFirst.sort(Comparator.comparingDouble(arc -> arc.sweep));
        for (Arc arc : largestFirst) {
            Label name = arc.name;
            name.setVisible(false);
            String text = arc.element.getName();
            if (!chart.isLabelsVisible() || arc.sweep == 0.0 || appeared <= 0.0 || text == null
                    || text.isEmpty()) {
                continue;
            }
            double angle = Math.toRadians(arc.start + arc.sweep / 2.0);
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            double x = centerX + (outer + NAME_GAP) * cos;
            double y = centerY - (outer + NAME_GAP) * sin;
            // The box touches the circle around the ring in the direction of the arc.
            double free = (width / 2.0 - Math.abs(x - centerX)) * 2.0 / (1.0 + Math.abs(cos));
            double nameWidth = Math.max(0.0, Math.min(Math.ceil(name.prefWidth(-1.0)), free));
            double nameHeight = name.prefHeight(-1.0);
            double left = x + (cos - 1.0) * nameWidth / 2.0;
            double top = y - (sin + 1.0) * nameHeight / 2.0;
            // A corner of a wide name may still be inside the circle: farther out in the same direction.
            double nearX = Math.max(left, Math.min(left + nameWidth, centerX)) - centerX;
            double nearY = Math.max(top, Math.min(top + nameHeight, centerY)) - centerY;
            double along = nearX * cos - nearY * sin;
            double missing = Math.pow(outer + NAME_GAP, 2.0) - nearX * nearX - nearY * nearY;
            double out = Math.sqrt(Math.max(0.0, along * along + missing)) - along;
            left = Math.max(0.0, Math.min(width - nameWidth, left + out * cos));
            top = snapPositionY(Math.max(0.0, Math.min(height - nameHeight, top - out * sin)));
            name.resizeRelocate(left, top, nameWidth, nameHeight);
            // The label itself does not know its bounds before its own layout.
            Bounds box = new BoundingBox(left, top, nameWidth, nameHeight);
            if (taken.stream().noneMatch(other -> other.intersects(box.getMinX() - NAME_DISTANCE, box.getMinY(),
                    box.getWidth() + 2.0 * NAME_DISTANCE, box.getHeight()))) {
                taken.add(box);
                name.setVisible(true);
                name.setOpacity(appeared * arc.presence.at(progress));
            }
        }
    }

    // ==================== Pointer ====================

    @Override
    Arc nodeAt(double x, double y) {
        double distance = Math.hypot(x - centerX, y - centerY);
        double angle = Math.toDegrees(Math.atan2(centerY - y, x - centerX));
        for (Arc arc : nodes) {
            if (arc.presence.target() == 0.0) {
                continue;
            }
            double offset = (arc.start - angle) % 360.0;
            boolean along = (offset < 0.0 ? offset + 360.0 : offset) <= -arc.sweep;
            if (distance >= inner && distance <= outer && along
                    || arc.name.isVisible() && arc.name.getBoundsInParent().contains(x, y)) {
                return arc;
            }
        }
        return null;
    }

    @Override
    Chord linkAt(double x, double y) {
        for (Chord chord : frontToBack()) {
            if (chord.amount.target() > 0.0 && chord.ribbon.contains(x, y)) {
                return chord;
            }
        }
        return null;
    }

    /** The arc of a node. */
    static final class Arc extends LinkPlot.NodeMark {

        private final List<End> ends = new ArrayList<>();
        private int position;
        private double start;
        private double sweep;

        /** How far the arc still is from its place in the order. */
        private final Tween turn = new Tween(0.0);
        private double former;

        private Arc(RXChartNode node) {
            super(node);
            shape.setStrokeLineJoin(StrokeLineJoin.ROUND);
        }
    }

    /** One end of a link in the arc of a node. */
    private record End(Chord chord, boolean source, int away, int index) {

        private Arc partner() {
            return source ? chord.target : chord.source;
        }
    }

    /** The ribbon of a link. */
    static final class Chord extends LinkPlot.LinkMark<Arc> {

        private double sourceStart;
        private double sourceSweep;
        private double targetStart;
        private double targetSweep;

        /** How far the ends still are from their places in the arcs. */
        private final Tween sourceTurn = new Tween(0.0);
        private final Tween targetTurn = new Tween(0.0);
        private double formerSource;
        private double formerTarget;

        private Chord(RXChartLink link) {
            super(link);
        }

        private void draw(double cx, double cy, double sourceRadius, double targetRadius) {
            List<PathElement> elements = new ArrayList<>(6);
            if (isConnected() && shown > 0.0 && sourceSweep != 0.0) {
                double sourceEnd = sourceStart + sourceSweep;
                double targetEnd = targetStart + targetSweep;
                elements.add(new MoveTo(RingShapes.x(cx, sourceRadius, sourceStart),
                        RingShapes.y(cy, sourceRadius, sourceStart)));
                elements.add(arc(cx, cy, sourceRadius, sourceEnd));
                elements.add(new QuadCurveTo(cx, cy, RingShapes.x(cx, targetRadius, targetStart),
                        RingShapes.y(cy, targetRadius, targetStart)));
                elements.add(arc(cx, cy, targetRadius, targetEnd));
                elements.add(new QuadCurveTo(cx, cy, RingShapes.x(cx, sourceRadius, sourceStart),
                        RingShapes.y(cy, sourceRadius, sourceStart)));
                elements.add(new ClosePath());
                double from = sourceStart + sourceSweep / 2.0;
                double to = targetStart + targetSweep / 2.0;
                paint(RingShapes.x(cx, sourceRadius, from), RingShapes.y(cy, sourceRadius, from),
                        RingShapes.x(cx, targetRadius, to), RingShapes.y(cy, targetRadius, to));
            }
            ribbon.getElements().setAll(elements);
        }

        /** An end of a ribbon takes half of the ring at most. */
        private static ArcTo arc(double cx, double cy, double radius, double angle) {
            return new ArcTo(radius, radius, 0.0, RingShapes.x(cx, radius, angle), RingShapes.y(cy, radius, angle),
                    false, true);
        }
    }
}
