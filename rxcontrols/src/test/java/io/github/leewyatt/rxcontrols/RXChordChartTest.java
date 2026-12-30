package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXChartActionEvent;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.input.MouseEvent;
import javafx.scene.paint.Color;
import javafx.scene.paint.LinearGradient;
import javafx.scene.shape.ArcTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.QuadCurveTo;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the ring, the ribbons and the pointer of {@link RXChordChart}, and the nodes of {@link RXLinkChart}. */
public class RXChordChartTest {

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    private static RXChordChart chart(RXChartLink... links) {
        RXChordChart chart = new RXChordChart(links);
        chart.setAnimated(false);
        chart.setNodeGap(0.0);
        chart.setNodeRadius(0.0);
        return ChartTestSupport.place(chart, 500.0, 400.0);
    }

    private static List<Path> paths(RXChordChart chart, String selector) {
        return ChartTestSupport.parts(chart, selector).stream().map(Path.class::cast)
                .filter(path -> !path.getElements().isEmpty()).toList();
    }

    private static Point2D center(RXChordChart chart) {
        Bounds plot = chart.lookup(".plot").getLayoutBounds();
        return new Point2D(plot.getWidth() / 2.0, plot.getHeight() / 2.0);
    }

    private static double angle(RXChordChart chart, double fromX, double fromY, double toX, double toY) {
        return center(chart).angle(new Point2D(fromX, fromY), new Point2D(toX, toY));
    }

    /** The angle that an arc of the ring takes; at most 180 degrees. */
    private static double arcAngle(RXChordChart chart, Path arc) {
        MoveTo start = (MoveTo) arc.getElements().get(0);
        ArcTo end = (ArcTo) arc.getElements().get(1);
        return angle(chart, start.getX(), start.getY(), end.getX(), end.getY());
    }

    /** The angles that a ribbon takes at its source and at its target. */
    private static double[] ends(RXChordChart chart, Path ribbon) {
        MoveTo start = (MoveTo) ribbon.getElements().get(0);
        ArcTo source = (ArcTo) ribbon.getElements().get(1);
        QuadCurveTo across = (QuadCurveTo) ribbon.getElements().get(2);
        ArcTo target = (ArcTo) ribbon.getElements().get(3);
        return new double[] {angle(chart, start.getX(), start.getY(), source.getX(), source.getY()),
                angle(chart, across.getX(), across.getY(), target.getX(), target.getY())};
    }

    private static List<String> names(RXChordChart chart) {
        return ChartTestSupport.texts(chart, ".legend > .item");
    }

    // ==================== Shape ====================

    @Test
    public void arcsAndRibbonsAreAsWideAsTheirValues() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXChordChart chart = chart(new RXChartLink("A", "B", 30), new RXChartLink("B", "A", 10),
                    new RXChartLink("B", "C", 20));
            // Every link counts at both of its nodes: 360 degrees for 120.
            List<Path> arcs = paths(chart, ".node > .shape");
            assertEquals(120.0, arcAngle(chart, arcs.get(0)), 0.1);
            assertEquals(180.0, arcAngle(chart, arcs.get(1)), 0.1);
            assertEquals(60.0, arcAngle(chart, arcs.get(2)), 0.1);
            List<Path> ribbons = paths(chart, ".link > .ribbon");
            double[] widths = {90.0, 60.0, 30.0};
            for (int i = 0; i < 3; i++) {
                assertEquals(widths[i], ends(chart, ribbons.get(i))[0], 0.1, "the widest one is at the back");
                assertEquals(widths[i], ends(chart, ribbons.get(i))[1], 0.1);
            }
        });
    }

    @Test
    public void gapsTakeTheirPartOfTheCircle() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXChordChart chart = chart(new RXChartLink("A", "B", 1), new RXChartLink("B", "C", 1),
                    new RXChartLink("C", "A", 1));
            chart.setNodeGap(20.0);
            ChartTestSupport.layout(chart);
            double angle = arcAngle(chart, paths(chart, ".node > .shape").get(0));
            assertTrue(angle < 115.0 && angle > 100.0, "" + angle);
            chart.setNodeGap(5000.0);
            ChartTestSupport.layout(chart);
            assertEquals(120.0 * 0.7, arcAngle(chart, paths(chart, ".node > .shape").get(0)), 0.1);
        });
    }

    @Test
    public void aLinkWithADirectionKeepsADistanceFromItsTarget() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXChordChart chart = chart(new RXChartLink("A", "B", 1), new RXChartLink("B", "C", 1));
            Path ribbon = paths(chart, ".link > .ribbon").get(0);
            assertTrue(targetRadius(chart, ribbon) < sourceRadius(chart, ribbon) - 4.0);
            chart.setDirected(false);
            ChartTestSupport.layout(chart);
            assertEquals(sourceRadius(chart, ribbon), targetRadius(chart, ribbon), 0.01);
        });
    }

    private static double sourceRadius(RXChordChart chart, Path ribbon) {
        MoveTo start = (MoveTo) ribbon.getElements().get(0);
        return center(chart).distance(start.getX(), start.getY());
    }

    private static double targetRadius(RXChordChart chart, Path ribbon) {
        ArcTo target = (ArcTo) ribbon.getElements().get(3);
        return center(chart).distance(target.getX(), target.getY());
    }

    /** Two ribbons between the same nodes would cross if their ends had the same order on both sides. */
    @Test
    public void linksBetweenTheSameNodesLieSideBySide() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXChordChart chart = chart(new RXChartLink("A", "B", 4), new RXChartLink("B", "A", 3),
                    new RXChartLink("A", "B", 2));
            List<Path> ribbons = paths(chart, ".link > .ribbon");
            for (Path ribbon : ribbons) {
                for (Path other : ribbons) {
                    if (ribbon != other) {
                        Point2D inside = middleOfSource(chart, ribbon);
                        assertTrue(ribbon.contains(inside));
                        assertFalse(other.contains(inside));
                    }
                }
            }
            // The order of the ends around the ring: 4, 3, 2 at one node and 2, 3, 4 at the other.
            Bounds front = ribbons.get(2).getBoundsInParent();
            Bounds back = ribbons.get(0).getBoundsInParent();
            assertFalse(front.intersects(back.getMinX(), back.getMinY(), back.getWidth(), back.getHeight() * 0.5)
                    && back.contains(front), "the narrow one is beside the wide one");
        });
    }

    private static Point2D middleOfSource(RXChordChart chart, Path ribbon) {
        MoveTo start = (MoveTo) ribbon.getElements().get(0);
        ArcTo end = (ArcTo) ribbon.getElements().get(1);
        Point2D middle = new Point2D(start.getX() + end.getX(), start.getY() + end.getY()).multiply(0.5);
        return middle.interpolate(center(chart), 0.02);
    }

    @Test
    public void aLinkRunsFromTheColorOfOneNodeToThatOfTheOther() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXChordChart chart = chart(new RXChartLink("A", "B", 2), new RXChartLink("B", "C", 1, Color.RED));
            chart.getNodes().setAll(new RXChartNode("B", Color.GOLD), new RXChartNode("A", Color.TEAL));
            ChartTestSupport.layout(chart);
            List<Path> ribbons = paths(chart, ".link > .ribbon");
            LinearGradient gradient = assertInstanceOf(LinearGradient.class, ribbons.get(0).getFill());
            assertEquals(Color.TEAL, gradient.getStops().get(0).getColor());
            assertEquals(Color.GOLD, gradient.getStops().get(1).getColor());
            assertEquals(Color.RED, ribbons.get(1).getFill());
        });
    }

    @Test
    public void linksThatCannotBeDrawnAreLeftOut() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXChordChart chart = chart(new RXChartLink("A", "B", 1), new RXChartLink(null, "B", 5),
                    new RXChartLink("A", null, 5), new RXChartLink("A", "B", -5), new RXChartLink("B", "A", Double.NaN),
                    new RXChartLink("A", "C", Double.POSITIVE_INFINITY), new RXChartLink());
            assertEquals(1, paths(chart, ".link > .ribbon").size());
            assertEquals(180.0, arcAngle(chart, paths(chart, ".node > .shape").get(0)), 0.1);
            assertEquals(List.of("A", "B", "C"), names(chart), "a node without a drawn link keeps its place");
            chart.setData(null);
            ChartTestSupport.layout(chart);
            assertEquals(List.of(), names(chart));
        });
    }

    // ==================== Nodes ====================

    @Test
    public void nodesFollowTheLinksUnlessTheApplicationListsThem() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXChordChart chart = chart(new RXChartLink("C", "A", 1), new RXChartLink("A", "B", 1));
            assertEquals(List.of("C", "A", "B"), names(chart));
            chart.getNodes().setAll(new RXChartNode("B"), new RXChartNode(), new RXChartNode("B", Color.RED),
                    new RXChartNode("Alone"));
            ChartTestSupport.layout(chart);
            assertEquals(List.of("B", "Alone", "C", "A"), names(chart));
            chart.getNodes().get(0).setName("X");
            ChartTestSupport.layout(chart);
            assertEquals(List.of("X", "B", "Alone", "C", "A"), names(chart), "the second B counts now");
            chart.getData().get(0).setTarget("X");
            ChartTestSupport.layout(chart);
            assertEquals(3, paths(chart, ".node > .shape").size() - 1, "A, B, C and X have links");
        });
    }

    @Test
    public void aNodeThatIsSwitchedOffTakesItsLinksWithIt() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXChordChart chart = chart(new RXChartLink("A", "B", 1), new RXChartLink("B", "C", 1),
                    new RXChartLink("C", "A", 1));
            ChartTestSupport.click(ChartTestSupport.parts(chart, ".legend > .item").get(1));
            ChartTestSupport.layout(chart);
            assertEquals(1, paths(chart, ".link > .ribbon").size());
            assertEquals(2, paths(chart, ".node > .shape").size());
            // The node that only links name keeps its state while the data changes.
            chart.getData().add(new RXChartLink("A", "D", 1));
            ChartTestSupport.layout(chart);
            assertEquals(2, paths(chart, ".link > .ribbon").size());
            ChartTestSupport.click(ChartTestSupport.parts(chart, ".legend > .item").get(1));
            ChartTestSupport.layout(chart);
            assertEquals(4, paths(chart, ".link > .ribbon").size());
        });
    }

    // ==================== Names ====================

    @Test
    public void namesStandAroundTheRingAndDoNotOverlap() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXChordChart chart = chart();
            for (int i = 0; i < 40; i++) {
                chart.getData().add(new RXChartLink("Node " + i, "Node " + (i + 1) % 40, 1 + i % 5));
            }
            ChartTestSupport.layout(chart);
            List<Bounds> names = ChartTestSupport.parts(chart, ".node > .name").stream().map(Node::getBoundsInParent)
                    .toList();
            assertTrue(names.size() > 10 && names.size() < 40, names.size() + " names");
            Bounds plot = chart.lookup(".plot").getLayoutBounds();
            for (Bounds name : names) {
                assertTrue(plot.contains(name.getMinX(), name.getMinY()) && plot.contains(name.getMaxX(),
                        name.getMaxY()));
                assertEquals(1, names.stream().filter(name::intersects).count());
            }
            chart.setLabelsVisible(false);
            ChartTestSupport.layout(chart);
            assertTrue(ChartTestSupport.parts(chart, ".node > .name").isEmpty());
        });
    }

    // ==================== Pointer ====================

    @Test
    public void theTooltipOfALinkTellsBothNodesAndTheValue() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXChordChart chart = chart(new RXChartLink("A", "B", 30), new RXChartLink("C", "A", 10));
            hover(chart, middleOfSource(chart, paths(chart, ".link > .ribbon").get(0)));
            assertEquals(List.of("A \u2192 B"), ChartTestSupport.texts(chart, ".chart-tooltip .name"));
            assertEquals(List.of("30"), ChartTestSupport.texts(chart, ".chart-tooltip .value"));
            assertEquals(List.of(true, true, false), standOut(chart, ".node"));
            assertEquals(List.of(true, false), standOut(chart, ".link"));
            chart.setDirected(false);
            chart.getData().get(1).setName("Ferry");
            ChartTestSupport.layout(chart);
            assertEquals(List.of("A \u2013 B"), ChartTestSupport.texts(chart, ".chart-tooltip .name"),
                    "the pointer rests on the link");
            hover(chart, middleOfSource(chart, paths(chart, ".link > .ribbon").get(1)));
            assertEquals(List.of("Ferry"), ChartTestSupport.texts(chart, ".chart-tooltip .name"));
        });
    }

    @Test
    public void theTooltipOfANodeTellsWhatComesInAndGoesOut() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXChordChart chart = chart(new RXChartLink("A", "B", 30), new RXChartLink("C", "A", 10),
                    new RXChartLink("C", "D", 5));
            chart.setIncomingText("in");
            chart.setOutgoingText("out");
            ChartTestSupport.layout(chart);
            Node name = ChartTestSupport.parts(chart, ".node > .name").get(0);
            hover(chart, new Point2D(name.getBoundsInParent().getCenterX(), name.getBoundsInParent().getCenterY()));
            assertEquals(List.of("A", "in", "out"), ChartTestSupport.texts(chart, ".chart-tooltip .name"));
            assertEquals(List.of("40", "10", "30"), ChartTestSupport.texts(chart, ".chart-tooltip .value"));
            assertEquals(List.of(true, true, true, false), standOut(chart, ".node"));
            assertEquals(List.of(true, true, false), standOut(chart, ".link"));
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_EXITED, 0.0, 0.0);
            assertEquals(List.of(true, true, true, true), standOut(chart, ".node"));
        });
    }

    private static void hover(RXChordChart chart, Point2D point) {
        ChartTestSupport.mouse(chart, MouseEvent.MOUSE_MOVED, point.getX(), point.getY());
    }

    private static List<Boolean> standOut(RXChordChart chart, String selector) {
        return ChartTestSupport.parts(chart, selector).stream().map(node -> node.getOpacity() > 0.4).toList();
    }

    @Test
    public void aClickTellsTheLinkOrTheNode() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXChordChart chart = chart(new RXChartLink("A", "B", 30), new RXChartLink("C", "A", 10));
            List<RXChartActionEvent> events = new ArrayList<>();
            chart.setOnAction(events::add);
            Path ribbon = paths(chart, ".link > .ribbon").get(1);
            Point2D link = middleOfSource(chart, ribbon);
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, link.getX(), link.getY());
            Point2D ring = center(chart).add(link.subtract(center(chart)).normalize()
                    .multiply(sourceRadius(chart, ribbon) + 6.0));
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, ring.getX(), ring.getY());
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, 2.0, 2.0);
            assertEquals(2, events.size());
            assertSame(chart.getData().get(1), events.get(0).getElement());
            assertEquals("C", events.get(1).getElement().getName());
            assertInstanceOf(RXChartNode.class, events.get(1).getElement());
            assertTrue(Stream.of(0, 1).allMatch(i -> events.get(i).getIndex() == -1));
        });
    }

    // ==================== Defaults ====================

    @Test
    public void aStyleSheetSetsTheRing() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXChordChart chart = ChartTestSupport.place(new RXChordChart(new RXChartLink("A", "B", 1)), 300.0, 300.0);
            chart.setStyle("-rx-node-width: 20; -rx-node-gap: 3; -rx-node-radius: 1; -rx-labels-visible: false;"
                    + "-rx-start-angle: 0;");
            ChartTestSupport.layout(chart);
            assertEquals(20.0, chart.getNodeWidth());
            assertEquals(3.0, chart.getNodeGap());
            assertEquals(1.0, chart.getNodeRadius());
            assertFalse(chart.isLabelsVisible());
            assertEquals(0.0, chart.getStartAngle());
        });
    }
}
