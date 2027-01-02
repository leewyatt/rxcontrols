package io.github.leewyatt.rxcontrols.chart;

import io.github.leewyatt.rxcontrols.PulseTestSupport;
import io.github.leewyatt.rxcontrols.chart.RXSankeyChart.NodeAlignment;
import io.github.leewyatt.rxcontrols.event.RXChartActionEvent;
import javafx.geometry.Bounds;
import javafx.geometry.NodeOrientation;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.input.MouseEvent;
import javafx.scene.paint.Color;
import javafx.scene.paint.LinearGradient;
import javafx.scene.shape.Path;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the boxes, the ribbons, the texts and the pointer of {@link RXSankeyChart}. */
public class RXSankeyChartTest {

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    private static RXSankeyChart chart(RXChartLink... links) {
        RXSankeyChart chart = new RXSankeyChart(links);
        chart.setAnimated(false);
        return ChartTestSupport.place(chart, 600.0, 400.0);
    }

    /** From two starts over a middle to two ends, and past the middle to a third one. */
    private static RXSankeyChart flow() {
        return chart(new RXChartLink("A", "M", 30), new RXChartLink("B", "M", 10), new RXChartLink("M", "C", 25),
                new RXChartLink("M", "D", 15), new RXChartLink("B", "E", 20));
    }

    private static List<Path> paths(RXSankeyChart chart, String selector) {
        return ChartTestSupport.parts(chart, selector).stream().map(Path.class::cast)
                .filter(path -> !path.getElements().isEmpty()).toList();
    }

    private static Bounds box(RXSankeyChart chart, int index) {
        return paths(chart, ".node > .shape").get(index).getBoundsInParent();
    }

    /** The ribbon of a link; the widest one is at the back. */
    private static Bounds ribbon(RXSankeyChart chart, int index) {
        return paths(chart, ".link > .ribbon").get(index).getBoundsInParent();
    }

    private static List<String> texts(RXSankeyChart chart, String selector) {
        return ChartTestSupport.texts(chart, selector);
    }

    private static void hover(RXSankeyChart chart, double x, double y) {
        ChartTestSupport.mouse(chart, MouseEvent.MOUSE_MOVED, x, y);
    }

    // ==================== Shape ====================

    @Test
    public void boxesAndRibbonsAreAsHighAsTheirValues() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXSankeyChart chart = flow();
            // The nodes are in the order of the links: A, M, B, C, D, E.
            double unit = box(chart, 0).getHeight() / 30.0;
            double[] values = {30, 40, 30, 25, 15, 20};
            for (int i = 0; i < values.length; i++) {
                assertEquals(values[i] * unit, box(chart, i).getHeight(), 0.1);
            }
            // The link from A to M is as wide at its start as the box of A.
            Path widest = paths(chart, ".link > .ribbon").get(0);
            double x = box(chart, 0).getMaxX() + 1.0;
            assertTrue(widest.contains(x, box(chart, 0).getMinY() + 1.0));
            assertTrue(widest.contains(x, box(chart, 0).getMaxY() - 1.0));
            assertFalse(widest.contains(x, box(chart, 0).getMaxY() + 1.0));
        });
    }

    @Test
    public void aRibbonRunsPastTheLayersBetweenItsNodes() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXSankeyChart chart = flow();
            Bounds middle = box(chart, 1);
            Path passing = paths(chart, ".link > .ribbon").stream()
                    .filter(path -> path.getBoundsInParent().getWidth() > 350.0).findFirst().orElseThrow();
            for (double y = middle.getMinY(); y <= middle.getMaxY(); y += 2.0) {
                assertFalse(passing.contains(middle.getCenterX(), y));
            }
        });
    }

    @Test
    public void aRibbonRunsFromTheColorOfOneNodeToThatOfTheOther() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXSankeyChart chart = chart(new RXChartLink("A", "B", 2), new RXChartLink("A", "C", 1, Color.RED));
            chart.getNodes().setAll(new RXChartNode("A", Color.TEAL), new RXChartNode("B", Color.GOLD));
            ChartTestSupport.layout(chart);
            List<Path> ribbons = paths(chart, ".link > .ribbon");
            LinearGradient gradient = assertInstanceOf(LinearGradient.class, ribbons.get(0).getFill());
            assertEquals(Color.TEAL, gradient.getStops().get(0).getColor());
            assertEquals(Color.GOLD, gradient.getStops().get(1).getColor());
            assertTrue(gradient.getStartX() < gradient.getEndX());
            assertEquals(Color.RED, ribbons.get(1).getFill());
        });
    }

    @Test
    public void theAlignmentMovesNodesWithAChoice() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXSankeyChart chart = chart(new RXChartLink("A", "B", 2), new RXChartLink("B", "C", 1),
                    new RXChartLink("B", "D", 1), new RXChartLink("D", "E", 1));
            // C can be in the layer of D or in that of E.
            assertEquals(box(chart, 4).getMinX(), box(chart, 2).getMinX());
            chart.setNodeAlignment(NodeAlignment.START);
            ChartTestSupport.layout(chart);
            assertEquals(box(chart, 3).getMinX(), box(chart, 2).getMinX());
            chart.setNodeAlignment(null);
            ChartTestSupport.layout(chart);
            assertEquals(box(chart, 4).getMinX(), box(chart, 2).getMinX());
        });
    }

    @Test
    public void nothingIsDrawnWithoutRoomOrData() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXSankeyChart chart = chart();
            assertTrue(paths(chart, ".node > .shape").isEmpty());
            chart.getData().addAll(new RXChartLink("A", "B", 0), new RXChartLink(null, "B", 5),
                    new RXChartLink("A", "B", Double.NaN));
            ChartTestSupport.layout(chart);
            assertTrue(paths(chart, ".link > .ribbon").isEmpty());
            chart.getData().add(new RXChartLink("A", "B", 3));
            ChartTestSupport.layout(chart);
            assertEquals(1, paths(chart, ".link > .ribbon").size());
            for (double size : new double[] {0.0, 1.0, 12.0, 40.0}) {
                chart.resize(size, size);
                chart.layout();
                hover(chart, 0.0, 0.0);
            }
            chart.setData(null);
            ChartTestSupport.layout(chart);
            assertTrue(ChartTestSupport.parts(chart, ".node").isEmpty());
        });
    }

    /** A node that is not drawn comes first, so the drawn ones are not at their places in the data. */
    @Test
    public void aRefreshWithoutAChangeKeepsThePicture() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXSankeyChart chart = chart();
            chart.getNodes().setAll(new RXChartNode("Alone"));
            chart.getData().setAll(new RXChartLink("A", "B", 3), new RXChartLink("B", "C", 2));
            ChartTestSupport.layout(chart);
            List<Bounds> before = paths(chart, ".node > .shape").stream().map(Node::getBoundsInParent).toList();
            assertEquals(3, before.size());
            chart.setValueTextFactory(value -> "v");
            ChartTestSupport.layout(chart);
            assertEquals(List.of("v", "v", "v"), texts(chart, ".node > .value"));
            chart.setValueTextFactory(null);
            ChartTestSupport.layout(chart);
            assertEquals(before, paths(chart, ".node > .shape").stream().map(Node::getBoundsInParent).toList());
        });
    }

    // ==================== Loops ====================

    @Test
    public void aLinkThatClosesALoopIsLeftOutWithOneWarning() throws Exception {
        List<String> warnings = new ArrayList<>();
        Handler handler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                warnings.add(record.getMessage());
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        Logger logger = Logger.getLogger(RXSankeyChart.class.getName());
        logger.addHandler(handler);
        try {
            PulseTestSupport.runFx(() -> {
                RXSankeyChart chart = chart(new RXChartLink("A", "B", 3), new RXChartLink("B", "C", 2),
                        new RXChartLink("C", "A", 1));
                assertEquals(2, paths(chart, ".link > .ribbon").size());
                assertEquals(1, warnings.size());
                assertTrue(warnings.get(0).contains("\"C\"") && warnings.get(0).contains("\"A\""), warnings.get(0));
                chart.getData().get(1).setValue(3);
                ChartTestSupport.layout(chart);
                assertEquals(1, warnings.size(), "the same link again");
                chart.getData().remove(0);
                ChartTestSupport.layout(chart);
                assertEquals(2, paths(chart, ".link > .ribbon").size(), "there is no loop any more");
                chart.getData().add(new RXChartLink("C", "C", 1));
                ChartTestSupport.layout(chart);
                assertEquals(2, warnings.size(), "a link from a node to itself");
            });
        } finally {
            logger.removeHandler(handler);
        }
    }

    // ==================== Texts ====================

    @Test
    public void namesStandOutsideTheFirstAndTheLastLayer() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXSankeyChart chart = flow();
            List<Node> names = ChartTestSupport.parts(chart, ".node > .name");
            assertEquals(List.of("A", "M", "B", "C", "D", "E"), texts(chart, ".node > .name"));
            assertEquals(List.of("30", "40", "30", "25", "15", "20"), texts(chart, ".node > .value"));
            assertTrue(names.get(0).getBoundsInParent().getMaxX() < box(chart, 0).getMinX());
            for (int i = 1; i < names.size(); i++) {
                if (i != 2) {
                    assertTrue(names.get(i).getBoundsInParent().getMinX() > box(chart, i).getMaxX());
                }
            }
            double width = chart.lookup(".plot").getLayoutBounds().getWidth();
            assertTrue(names.stream().allMatch(name -> name.getBoundsInParent().getMinX() >= 0.0
                    && name.getBoundsInParent().getMaxX() <= width));
            chart.setLabelsVisible(false);
            ChartTestSupport.layout(chart);
            assertTrue(texts(chart, ".node > .name").isEmpty());
            assertTrue(texts(chart, ".node > .value").isEmpty());
            assertEquals(0.0, box(chart, 0).getMinX(), 0.01, "the boxes take the room of the names");
        });
    }

    @Test
    public void aNameGoesOnUntilSomethingIsInItsWay() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXSankeyChart chart = chart(new RXChartLink("All", "Talks with the whole team", 168),
                    new RXChartLink("All", "Out", 252), new RXChartLink("Talks with the whole team", "Offers", 74),
                    new RXChartLink("Talks with the whole team", "Withdrawn by the applicant", 94),
                    new RXChartLink("Offers", "Hires", 51), new RXChartLink("Offers", "Declined", 23));
            chart.setNodeAlignment(NodeAlignment.START);
            chart.resize(420.0, 300.0);
            chart.layout();
            List<Node> names = ChartTestSupport.parts(chart, ".node > .name");
            assertEquals("Withdrawn by the applicant", ((Label) names.get(4)).getText());
            assertTrue(names.get(4).getBoundsInParent().getWidth() > box(chart, 3).getMinX() - box(chart, 1).getMaxX(),
                    "nothing is at its right");
            assertTrue(names.get(4).getBoundsInParent().getMaxX()
                    <= chart.lookup(".plot").getLayoutBounds().getWidth() + 0.01);
            assertTrue(names.get(1).getBoundsInParent().getMaxX() < box(chart, 3).getMinX(), "the offers are");
        });
    }

    @Test
    public void textsDoNotOverlap() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXSankeyChart chart = chart();
            for (int i = 0; i < 40; i++) {
                chart.getData().add(new RXChartLink("Start", "Way " + i % 8, 1 + i % 3));
                chart.getData().add(new RXChartLink("Way " + i % 8, "End " + i, 1 + i % 5));
            }
            for (double height : new double[] {150.0, 400.0, 900.0, 2400.0}) {
                chart.resize(600.0, height);
                chart.layout();
                List<Bounds> all = new ArrayList<>();
                ChartTestSupport.parts(chart, ".node > .name").forEach(name -> all.add(name.getBoundsInParent()));
                ChartTestSupport.parts(chart, ".node > .value").forEach(value -> all.add(value.getBoundsInParent()));
                assertTrue(all.size() > 5, height + ": " + all.size());
                for (Bounds text : all) {
                    assertEquals(1, all.stream().filter(other -> other.intersects(text.getMinX(), text.getMinY() + 0.5,
                            text.getWidth(), text.getHeight() - 1.0)).count(), "height " + height);
                }
            }
            assertEquals(49, texts(chart, ".node > .value").size(), "with room for all");
        });
    }

    @Test
    public void aNameThatWouldBeCutShortIsLeftOut() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXSankeyChart chart = chart(new RXChartLink("A", "The long name of the second", 1),
                    new RXChartLink("The long name of the second", "C", 1), new RXChartLink("C", "D", 1),
                    new RXChartLink("D", "E", 1));
            assertTrue(texts(chart, ".node > .name").contains("The long name of the second"));
            chart.resize(200.0, 300.0);
            chart.layout();
            assertEquals(List.of("A", "C", "D", "E"), texts(chart, ".node > .name"));
        });
    }

    /** A number that is cut off could be taken for a smaller one. */
    @Test
    public void aValueWithoutRoomIsLeftOut() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXSankeyChart chart = chart(new RXChartLink("Rent", "Costs", 387500),
                    new RXChartLink("Food", "Costs", 90100));
            chart.setValueTextFactory(value -> "USD " + value.intValue() + " per month");
            ChartTestSupport.layout(chart);
            assertEquals(3, texts(chart, ".node > .value").size());
            chart.setPrefSize(240.0, 180.0);
            chart.getScene().getRoot().resize(240.0, 180.0);
            ChartTestSupport.layout(chart);
            assertEquals(3, texts(chart, ".node > .name").size());
            assertEquals(List.of(), texts(chart, ".node > .value"));
        });
    }

    // ==================== Pointer ====================

    @Test
    public void theTooltipOfABoxHasBothSumsOnlyIfTheyDiffer() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXSankeyChart chart = flow();
            hover(chart, box(chart, 1).getCenterX(), box(chart, 1).getCenterY());
            assertEquals(List.of("M"), texts(chart, ".chart-tooltip .name"), "what comes in goes out");
            assertEquals(List.of("40"), texts(chart, ".chart-tooltip .value"));
            chart.setIncomingText("in");
            chart.setOutgoingText("out");
            chart.getData().get(3).setValue(5);
            ChartTestSupport.layout(chart);
            hover(chart, box(chart, 1).getCenterX(), box(chart, 1).getCenterY());
            assertEquals(List.of("M", "in", "out"), texts(chart, ".chart-tooltip .name"));
            assertEquals(List.of("40", "40", "30"), texts(chart, ".chart-tooltip .value"));
        });
    }

    @Test
    public void whatIsConnectedStandsOut() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXSankeyChart chart = flow();
            hover(chart, box(chart, 0).getCenterX(), box(chart, 0).getCenterY());
            assertEquals(List.of(true, true, false, false, false, false), standOut(chart, ".node"));
            assertEquals(1, standOut(chart, ".link").stream().filter(out -> out).count());
            hover(chart, box(chart, 0).getMaxX() + 3.0, box(chart, 0).getCenterY());
            assertEquals(List.of("A \u2192 M"), texts(chart, ".chart-tooltip .name"));
            assertEquals(List.of("30"), texts(chart, ".chart-tooltip .value"));
            assertEquals(List.of(true, true, false, false, false, false), standOut(chart, ".node"));
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_EXITED, 0.0, 0.0);
            assertEquals(6, standOut(chart, ".node").stream().filter(out -> out).count());
        });
    }

    private static List<Boolean> standOut(RXSankeyChart chart, String selector) {
        return ChartTestSupport.parts(chart, selector).stream().map(node -> node.getOpacity() > 0.4).toList();
    }

    /** The arrow has to point from the first name to the second one, whichever side that is. */
    @Test
    public void theArrowPointsTheWayTheNamesAreRead() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXSankeyChart chart = chart(new RXChartLink("\u05d0", "\u05d1", 1));
            hover(chart, 300.0, chart.lookup(".plot").getLayoutBounds().getCenterY());
            assertEquals(List.of("\u05d0 \u2190 \u05d1"), texts(chart, ".chart-tooltip .name"));
            chart.getData().setAll(new RXChartLink("A", "B", 1));
            chart.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            ChartTestSupport.layout(chart);
            assertEquals(List.of("A \u2192 B"), texts(chart, ".chart-tooltip .name"));
        });
    }

    @Test
    public void aClickTellsTheLinkOrTheNode() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXSankeyChart chart = flow();
            List<RXChartActionEvent> events = new ArrayList<>();
            chart.setOnAction(events::add);
            Bounds first = box(chart, 0);
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, first.getCenterX(), first.getCenterY());
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, first.getMaxX() + 3.0, first.getCenterY());
            assertEquals(2, events.size());
            assertEquals("A", assertInstanceOf(RXChartNode.class, events.get(0).getElement()).getName());
            assertSame(chart.getData().get(0), events.get(1).getElement());
        });
    }

    @Test
    public void aVeryThinRibbonCanBeReached() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXSankeyChart chart = chart(new RXChartLink("A", "B", 10000), new RXChartLink("C", "D", 1));
            Bounds thin = ribbon(chart, 1);
            assertTrue(thin.getHeight() < 1.0, "" + thin);
            hover(chart, thin.getCenterX(), thin.getCenterY() + 1.5);
            assertEquals(List.of("C \u2192 D"), texts(chart, ".chart-tooltip .name"));
        });
    }

    // ==================== Transition ====================

    @Test
    public void nodesAndLinksFadeInAndOut() throws Exception {
        RXSankeyChart chart = PulseTestSupport.onFx(() -> {
            RXSankeyChart created = new RXSankeyChart(new RXChartLink("A", "B", 3), new RXChartLink("B", "C", 2));
            created.setPrefSize(600.0, 400.0);
            PulseTestSupport.show(created);
            return created;
        });
        PulseTestSupport.waitPulses(1500);
        PulseTestSupport.runFx(() -> {
            assertEquals(3, paths(chart, ".node > .shape").size());
            assertNull(chart.lookup(".link").getParent().getClip(), "the entrance is over");
            chart.getData().remove(1);
            chart.getData().add(new RXChartLink("A", "D", 2));
        });
        PulseTestSupport.waitPulses(60);
        PulseTestSupport.runFx(() -> assertEquals(4, ChartTestSupport.parts(chart, ".node").size(),
                "C is on its way out"));
        PulseTestSupport.waitPulses(1500);
        PulseTestSupport.runFx(() -> {
            assertEquals(3, ChartTestSupport.parts(chart, ".node").size());
            assertEquals(2, paths(chart, ".link > .ribbon").size());
            chart.getScene().getWindow().hide();
        });
    }

    @Test
    public void aChangeInTheMiddleOfATransitionGoesOnFromThere() throws Exception {
        RXSankeyChart chart = PulseTestSupport.onFx(() -> {
            RXSankeyChart created = new RXSankeyChart(new RXChartLink("A", "B", 3), new RXChartLink("A", "C", 3));
            created.setPrefSize(600.0, 400.0);
            created.setAnimated(false);
            PulseTestSupport.show(created);
            return created;
        });
        PulseTestSupport.waitPulses(200);
        PulseTestSupport.runFx(() -> {
            chart.setAnimated(true);
            chart.setAnimationDuration(Duration.millis(1500.0));
            chart.getData().add(0, new RXChartLink("D", "C", 6));
        });
        PulseTestSupport.waitPulses(500);
        PulseTestSupport.runFx(() -> {
            List<Bounds> before = paths(chart, ".link > .ribbon").stream().map(Path::getBoundsInParent).toList();
            chart.getData().get(1).setValue(5);
            ChartTestSupport.layout(chart);
            List<Bounds> after = paths(chart, ".link > .ribbon").stream().map(Path::getBoundsInParent).toList();
            assertEquals(3, before.size());
            for (int i = 0; i < 3; i++) {
                assertEquals(before.get(i).getMinY(), after.get(i).getMinY(), 0.5);
                assertEquals(before.get(i).getMaxY(), after.get(i).getMaxY(), 0.5);
            }
            chart.getScene().getWindow().hide();
        });
    }

    /** A new ribbon starts without a width, and the pointer is looked up again with every step. */
    @Test
    public void aLinkMayComeUnderARestingPointer() throws Exception {
        RXSankeyChart chart = PulseTestSupport.onFx(() -> {
            RXSankeyChart created = new RXSankeyChart(new RXChartLink("A", "B", 3));
            created.setPrefSize(600.0, 400.0);
            PulseTestSupport.show(created);
            return created;
        });
        PulseTestSupport.waitPulses(1500);
        PulseTestSupport.runFx(() -> {
            Bounds first = ribbon(chart, 0);
            hover(chart, first.getCenterX(), first.getCenterY());
        });
        PulseTestSupport.waitPulses(300);
        PulseTestSupport.runFx(() -> {
            chart.getData().add(new RXChartLink("A", "C", 2));
            ChartTestSupport.layout(chart);
            assertEquals(List.of("A \u2192 B"), texts(chart, ".chart-tooltip .name"));
            chart.getScene().getWindow().hide();
        });
    }

    /** An application may load all links again. None of these is wide enough to be seen while it closes. */
    @Test
    public void aNewLinkBetweenTheSameNodesGoesOnWithTheRibbon() throws Exception {
        List<Bounds> before = new ArrayList<>();
        reload(narrowLinks(), narrowLinks(), chart -> before.addAll(ribbons(chart)), chart -> {
            List<Bounds> now = ribbons(chart);
            assertEquals(150, before.size());
            assertEquals(150, now.size());
            for (int i = 0; i < 150; i++) {
                assertEquals(before.get(i).getMinY(), now.get(i).getMinY(), 0.01);
                assertEquals(before.get(i).getHeight(), now.get(i).getHeight(), 0.01);
            }
            List<RXChartActionEvent> events = new ArrayList<>();
            chart.setOnAction(events::add);
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, now.get(0).getMinX() + 1.0,
                    now.get(0).getMinY() + 1.0);
            assertTrue(chart.getData().contains((RXChartLink) events.get(0).getElement()));
        });
    }

    /** Nothing tells which of the new links is the former wide one, so neither goes on with a ribbon. */
    @Test
    public void severalNewLinksBetweenTwoNodesOpenAsNewOnes() throws Exception {
        reload(List.of(new RXChartLink("A", "B", 80), new RXChartLink("A", "B", 20)),
                List.of(new RXChartLink("A", "B", 20), new RXChartLink("A", "B", 80)),
                chart -> assertEquals(2, ribbons(chart).size()),
                chart -> assertEquals(4, ribbons(chart).size(), "two that close and two that open"));
    }

    private static List<RXChartLink> narrowLinks() {
        return IntStream.range(0, 150).mapToObj(i -> new RXChartLink("from " + i % 10, "to " + i / 10, 1)).toList();
    }

    private static List<Bounds> ribbons(RXSankeyChart chart) {
        return paths(chart, ".link > .ribbon").stream().map(Node::getBoundsInParent).toList();
    }

    /** Replaces the data of a chart at rest and looks at it before that and after the first steps. */
    private static void reload(List<RXChartLink> former, List<RXChartLink> data, Consumer<RXSankeyChart> before,
            Consumer<RXSankeyChart> after) throws Exception {
        RXSankeyChart chart = PulseTestSupport.onFx(() -> {
            RXSankeyChart created = new RXSankeyChart();
            created.setPrefSize(600.0, 400.0);
            created.setAnimated(false);
            created.getData().setAll(former);
            PulseTestSupport.show(created);
            return created;
        });
        PulseTestSupport.waitPulses(200);
        PulseTestSupport.runFx(() -> {
            before.accept(chart);
            chart.setAnimated(true);
            chart.setAnimationDuration(Duration.seconds(100.0));
            chart.getData().setAll(data);
        });
        PulseTestSupport.waitPulses(150);
        PulseTestSupport.runFx(() -> {
            after.accept(chart);
            chart.getScene().getWindow().hide();
        });
    }

    // ==================== Defaults ====================

    @Test
    public void aStyleSheetReplacesTheInitialSizes() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXSankeyChart chart = flow();
            assertEquals(10.0, chart.getNodeWidth());
            assertEquals(14.0, chart.getNodeGap());
            assertEquals(2.0, chart.getNodeRadius());
            assertFalse(chart.isLegendVisible());
            chart.setStyle("-rx-node-width: 20; -rx-node-alignment: end;");
            ChartTestSupport.layout(chart);
            assertEquals(20.0, chart.getNodeWidth());
            assertEquals(20.0, box(chart, 0).getWidth(), 0.01);
            assertEquals(NodeAlignment.END, chart.getNodeAlignment());
            chart.setStyle(null);
            ChartTestSupport.layout(chart);
            assertEquals(10.0, chart.getNodeWidth());
        });
    }
}
