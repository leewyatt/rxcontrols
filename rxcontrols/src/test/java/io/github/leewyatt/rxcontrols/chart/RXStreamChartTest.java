package io.github.leewyatt.rxcontrols.chart;

import io.github.leewyatt.rxcontrols.PulseTestSupport;
import io.github.leewyatt.rxcontrols.event.RXChartActionEvent;
import javafx.scene.Node;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Paint;
import javafx.scene.shape.CubicCurveTo;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.PathElement;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the bands, the names and the pointer of {@link RXStreamChart}. */
public class RXStreamChartTest {

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    private static RXStreamChart chart(RXChartSeries... series) {
        RXStreamChart chart = new RXStreamChart(series);
        chart.getCategories().setAll("a", "b", "c");
        return ChartTestSupport.place(chart, 400.0, 300.0);
    }

    private static List<Path> areas(RXStreamChart chart) {
        return ChartTestSupport.parts(chart, ".band > .area").stream().map(Path.class::cast)
                .filter(path -> !path.getElements().isEmpty()).toList();
    }

    /** The points of the upper edge from left to right, or of the lower one; between two values two control points. */
    private static List<double[]> edge(Path area, boolean upper) {
        List<double[]> points = new ArrayList<>();
        boolean above = true;
        for (PathElement element : area.getElements()) {
            if (element instanceof MoveTo move) {
                points.add(new double[] {move.getX(), move.getY()});
            } else if (element instanceof LineTo line) {
                if (upper) {
                    return points;
                }
                above = false;
                points.clear();
                points.add(new double[] {line.getX(), line.getY()});
            } else if (element instanceof CubicCurveTo curve && above == upper) {
                points.add(new double[] {curve.getControlX1(), curve.getControlY1()});
                points.add(new double[] {curve.getControlX2(), curve.getControlY2()});
                points.add(new double[] {curve.getX(), curve.getY()});
            }
        }
        List<double[]> forward = new ArrayList<>(points);
        Collections.reverse(forward);
        return forward;
    }

    private static double height(Path area, int category) {
        return edge(area, false).get(3 * category)[1] - edge(area, true).get(3 * category)[1];
    }

    // ==================== Bands ====================

    @Test
    public void bandsAreAsHighAsTheirValuesAndCenteredTogether() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXStreamChart chart = chart(new RXChartSeries("s", 10, 20, 30), new RXChartSeries("t", 30, 20, 10),
                    new RXChartSeries("u", 5, 10, 20));
            List<Path> areas = areas(chart);
            double unit = height(areas.get(0), 0) / 10.0;
            double[][] values = {{10, 20, 30}, {30, 20, 10}, {5, 10, 20}};
            for (int series = 0; series < 3; series++) {
                for (int category = 0; category < 3; category++) {
                    assertEquals(values[series][category] * unit, height(areas.get(series), category), 0.01);
                }
            }
            for (int category = 0; category < 3; category++) {
                double middle = (edge(areas.get(0), true).get(3 * category)[1]
                        + edge(areas.get(2), false).get(3 * category)[1]) / 2.0;
                assertEquals((edge(areas.get(0), true).get(0)[1] + edge(areas.get(2), false).get(0)[1]) / 2.0, middle,
                        0.01);
            }
        });
    }

    @Test
    public void neighborsShareTheirEdgeAndNoBandIsThinnerThanZero() throws Exception {
        PulseTestSupport.runFx(() -> {
            Random random = new Random(5);
            RXChartSeries[] series = new RXChartSeries[6];
            for (int i = 0; i < series.length; i++) {
                series[i] = new RXChartSeries("s" + i);
                for (int j = 0; j < 40; j++) {
                    series[i].getValues().add(random.nextInt(3) == 0 ? 0.0 : Math.pow(random.nextDouble(), 3.0) * 90.0);
                }
            }
            RXStreamChart chart = ChartTestSupport.place(new RXStreamChart(series), 500.0, 300.0);
            List<Path> areas = areas(chart);
            double plotHeight = chart.lookup(".plot").getLayoutBounds().getHeight();
            for (int i = 0; i < areas.size(); i++) {
                List<double[]> upper = edge(areas.get(i), true);
                List<double[]> lower = edge(areas.get(i), false);
                assertEquals(118, upper.size());
                for (int j = 0; j < upper.size(); j++) {
                    assertEquals(upper.get(j)[0], lower.get(j)[0], 1e-6);
                    assertTrue(lower.get(j)[1] >= upper.get(j)[1] - 1e-6, "band " + i + " at " + j);
                    if (i > 0) {
                        assertEquals(edge(areas.get(i - 1), false).get(j)[1], upper.get(j)[1], 1e-6);
                    }
                }
                // The outline is as wide as its stroke beyond the shape.
                assertTrue(areas.get(i).getLayoutBounds().getMinY() >= -1.5);
                assertTrue(areas.get(i).getLayoutBounds().getMaxY() <= plotHeight + 1.5);
            }
        });
    }

    @Test
    public void whatIsNoAmountCountsAsZero() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXChartSeries series = new RXChartSeries("s");
            series.getValues().setAll(Arrays.asList(null, -5, 10));
            RXStreamChart chart = chart(series, new RXChartSeries("t", 10, Double.NaN));
            assertEquals(0.0, height(areas(chart).get(0), 0), 1e-9);
            assertEquals(0.0, height(areas(chart).get(0), 1), 1e-9);
            assertEquals(0.0, height(areas(chart).get(1), 1), 1e-9);
            assertEquals(height(areas(chart).get(1), 0), height(areas(chart).get(0), 2), 0.01);
        });
    }

    @Test
    public void theOthersCloseTheGapOfASeriesAndKeepTheirColors() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXStreamChart chart = chart(new RXChartSeries("s", 10, 20, 30), new RXChartSeries("t", 30, 20, 10),
                    new RXChartSeries("u", 5, 10, 20));
            List<Paint> fills = areas(chart).stream().map(Path::getFill).toList();
            chart.getData().get(1).setVisible(false);
            ChartTestSupport.layout(chart);
            List<Path> areas = areas(chart);
            assertEquals(List.of(fills.get(0), fills.get(2)), areas.stream().map(Path::getFill).toList());
            assertEquals(edge(areas.get(0), false).get(3)[1], edge(areas.get(1), true).get(3)[1], 1e-6);
            chart.getData().get(1).setVisible(true);
            ChartTestSupport.layout(chart);
            assertEquals(fills, areas(chart).stream().map(Path::getFill).toList());
        });
    }

    @Test
    public void aSingleCategoryHasTheWholeWidth() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXStreamChart chart = ChartTestSupport.place(new RXStreamChart(new RXChartSeries("s", 4),
                    new RXChartSeries("t", 6)), 400.0, 300.0);
            double width = chart.lookup(".plot").getLayoutBounds().getWidth();
            assertEquals(width, areas(chart).get(1).getLayoutBounds().getWidth(), 2.0);
        });
    }

    @Test
    public void aChartWithoutDataIsEmpty() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXStreamChart chart = ChartTestSupport.place(new RXStreamChart(), 400.0, 300.0);
            chart.getData().add(new RXChartSeries("empty"));
            ChartTestSupport.layout(chart);
            chart.getData().add(new RXChartSeries("zero", 0, 0));
            ChartTestSupport.layout(chart);
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_MOVED, 100.0, 100.0);
            chart.setData(null);
            ChartTestSupport.layout(chart);
            assertTrue(areas(chart).isEmpty());
        });
    }

    // ==================== Names ====================

    @Test
    public void aNameStandsInsideItsBandOrIsLeftOut() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXStreamChart chart = chart(new RXChartSeries("wide", 10, 80, 10), new RXChartSeries("thin", 1, 1, 1));
            assertTrue(ChartTestSupport.parts(chart, ".band > .name").isEmpty(), "off by default");
            chart.setLabelsVisible(true);
            ChartTestSupport.layout(chart);
            assertEquals(List.of("wide"), ChartTestSupport.texts(chart, ".band > .name"));
            Node name = ChartTestSupport.parts(chart, ".band > .name").get(0);
            double plotWidth = chart.lookup(".plot").getLayoutBounds().getWidth();
            assertEquals(plotWidth / 2.0, name.getBoundsInParent().getCenterX(), 12.0);
            Path area = areas(chart).get(0);
            assertTrue(area.contains(name.getBoundsInParent().getMinX(), name.getBoundsInParent().getMinY()));
            assertTrue(area.contains(name.getBoundsInParent().getMaxX(), name.getBoundsInParent().getMaxY()));
        });
    }

    // ==================== Pointer ====================

    @Test
    public void theBandUnderThePointerStandsOutWithItsValue() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXChartSeries upper = new RXChartSeries("upper", 10, 20, 30);
            RXChartSeries lower = new RXChartSeries("lower", 30, 20, 10);
            RXStreamChart chart = chart(upper, lower);
            chart.setAnimated(false);
            List<RXChartActionEvent> events = new ArrayList<>();
            chart.setOnAction(events::add);
            double[] point = edge(areas(chart).get(1), true).get(3);
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_MOVED, point[0] + 5.0, point[1] + 8.0);
            assertEquals(List.of("b"), ChartTestSupport.texts(chart, ".chart-tooltip > .title"));
            assertEquals(List.of("lower"), ChartTestSupport.texts(chart, ".chart-tooltip .name"));
            assertEquals(List.of("20"), ChartTestSupport.texts(chart, ".chart-tooltip .value"));
            List<Node> bands = ChartTestSupport.parts(chart, ".band");
            assertTrue(bands.get(0).getOpacity() < 0.5);
            assertEquals(1.0, bands.get(1).getOpacity());
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, point[0] + 5.0, point[1] - 8.0);
            assertSame(upper, events.get(0).getElement());
            assertEquals(1, events.get(0).getIndex());
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_EXITED, 0.0, 0.0);
            assertEquals(1.0, bands.get(0).getOpacity());
        });
    }

    /** An application that reads the value of the event would look behind the end of the series. */
    @Test
    public void theEndOfAShorterSeriesCannotBeClicked() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXChartSeries shorter = new RXChartSeries("shorter", 10, 10);
            RXStreamChart chart = chart(shorter, new RXChartSeries("other", 10, 10, 10));
            List<RXChartActionEvent> events = new ArrayList<>();
            chart.setOnAction(events::add);
            Path area = areas(chart).get(0);
            double last = edge(area, true).get(6)[0];
            double x = last - (last - edge(area, true).get(3)[0]) * 0.4;
            double y = area.getLayoutBounds().getMinY();
            while (!area.contains(x, y)) {
                y++;
            }
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_MOVED, x, y + 5.0);
            assertEquals(List.of("shorter"), ChartTestSupport.texts(chart, ".chart-tooltip .name"));
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, x, y + 5.0);
            assertEquals(List.of(), events);
            shorter.getValues().add(0);
            ChartTestSupport.layout(chart);
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, x, y + 5.0);
            assertSame(shorter, events.get(0).getElement());
            assertEquals(2, events.get(0).getIndex());
        });
    }

    // ==================== Moving window ====================

    @Test
    public void liveDataMovesSideways() throws Exception {
        RXChartSeries series = PulseTestSupport.onFx(() -> new RXChartSeries("s", 10, 20, 30));
        RXStreamChart chart = PulseTestSupport.onFx(() -> {
            RXStreamChart created = new RXStreamChart(series, new RXChartSeries("t", 5, 5, 5));
            created.getCategories().setAll("a", "b", "c");
            return created;
        });
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(chart)));
        try {
            PulseTestSupport.waitPulses(1000L);
            List<double[]> before = PulseTestSupport.onFx(() -> {
                List<double[]> edge = edge(areas(chart).get(0), true);
                chart.setAnimationDuration(Duration.millis(800.0));
                chart.getCategories().remove(0);
                chart.getCategories().add("d");
                series.getValues().remove(0);
                series.getValues().add(30);
                return edge;
            });
            PulseTestSupport.waitPulses(150L);
            PulseTestSupport.runFx(() -> {
                List<double[]> moving = edge(areas(chart).get(0), true);
                assertEquals(10, moving.size(), "the first category moves out while the new one moves in");
                assertTrue(moving.get(3)[0] < before.get(3)[0]);
            });
            PulseTestSupport.waitPulses(1000L);
            PulseTestSupport.runFx(() -> {
                List<double[]> settled = edge(areas(chart).get(0), true);
                assertEquals(7, settled.size());
                assertEquals(before.get(0)[0], settled.get(0)[0], 0.01);
            });
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    /** The new series has no value for the category that moves out. */
    @Test
    public void aSeriesMayComeWhileTheWindowMoves() throws Exception {
        RXStreamChart chart = PulseTestSupport.onFx(() -> {
            RXStreamChart created = new RXStreamChart(new RXChartSeries("s", 10, 20, 30));
            created.getCategories().setAll("a", "b", "c");
            return created;
        });
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(chart)));
        try {
            PulseTestSupport.waitPulses(1000L);
            PulseTestSupport.runFx(() -> {
                chart.setAnimationDuration(Duration.seconds(8.0));
                chart.getCategories().setAll("b", "c", "d");
                chart.getData().get(0).getValues().setAll(20, 30, 20);
                chart.getData().add(new RXChartSeries("t", 10, 10, 10));
            });
            PulseTestSupport.waitPulses(200L);
            PulseTestSupport.runFx(() -> {
                List<Path> areas = areas(chart);
                assertEquals(2, areas.size());
                for (Path area : areas) {
                    List<double[]> edge = edge(area, true);
                    assertEquals(10, edge.size());
                    assertTrue(edge.stream().allMatch(point -> Double.isFinite(point[0]) && Double.isFinite(point[1])));
                }
            });
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    @Test
    public void aNameAtTheEndStaysWhileTheWindowMoves() throws Exception {
        RXStreamChart chart = PulseTestSupport.onFx(() -> {
            RXStreamChart created = new RXStreamChart(new RXChartSeries("up", 10, 20, 40, 80));
            created.getCategories().setAll("a", "b", "c", "d");
            created.setLabelsVisible(true);
            return created;
        });
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(chart)));
        try {
            PulseTestSupport.waitPulses(1000L);
            PulseTestSupport.runFx(() -> {
                assertEquals(List.of("up"), ChartTestSupport.texts(chart, ".name"));
                chart.setAnimationDuration(Duration.seconds(8.0));
                chart.getCategories().setAll("b", "c", "d", "e");
                chart.getData().get(0).getValues().setAll(20, 40, 80, 160);
            });
            PulseTestSupport.waitPulses(200L);
            PulseTestSupport.runFx(() -> assertEquals(List.of("up"), ChartTestSupport.texts(chart, ".name")));
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    @Test
    public void theEntranceWaitsForTheFirstValue() throws Exception {
        RXStreamChart chart = PulseTestSupport.onFx(() -> {
            RXStreamChart created = new RXStreamChart(new RXChartSeries("s"));
            created.getCategories().setAll("a", "b", "c");
            return created;
        });
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(chart)));
        try {
            PulseTestSupport.waitPulses(1000L);
            PulseTestSupport.runFx(() -> {
                chart.setAnimationDuration(Duration.seconds(8.0));
                chart.getData().get(0).getValues().setAll(10, 20, 30);
            });
            PulseTestSupport.waitPulses(150L);
            PulseTestSupport.runFx(() -> assertNotNull(chart.lookup(".band").getParent().getClip(),
                    "the bands are uncovered bit by bit"));
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    /** While the window moves, the bands still show what has left the data. */
    @Test
    public void clearedDataUnderAPointerIsNoTarget() throws Exception {
        RXStreamChart chart = PulseTestSupport.onFx(() -> {
            RXStreamChart created = new RXStreamChart(new RXChartSeries("s", 10, 20, 30));
            created.getCategories().setAll("a", "b", "c");
            return created;
        });
        List<RXChartActionEvent> events = new ArrayList<>();
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(chart)));
        try {
            PulseTestSupport.waitPulses(1000L);
            PulseTestSupport.runFx(() -> {
                chart.setOnAction(events::add);
                chart.setAnimationDuration(Duration.seconds(8.0));
                chart.getCategories().setAll("c", "d", "e");
                chart.getData().get(0).getValues().setAll(30, 20, 40);
            });
            PulseTestSupport.waitPulses(150L);
            PulseTestSupport.runFx(() -> {
                chart.getCategories().clear();
                chart.getData().get(0).getValues().clear();
                ChartTestSupport.layout(chart);
                assertEquals(1, areas(chart).size());
                Node plot = chart.lookup(".plot");
                for (double x = 0.0; x < plot.getLayoutBounds().getWidth(); x += 10.0) {
                    double y = plot.getLayoutBounds().getHeight() / 2.0;
                    ChartTestSupport.mouse(chart, MouseEvent.MOUSE_MOVED, x, y);
                    ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, x, y);
                }
                assertEquals(List.of(), events);
            });
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }
}
