package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXChartActionEvent;
import javafx.geometry.Bounds;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.CubicCurveTo;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the axes, bars, lines, stacks and ranges of {@link RXCartesianChart}. */
public class RXCartesianChartTest {

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    private static RXCartesianChart chart(RXCartesianSeries... series) {
        RXCartesianChart chart = new RXCartesianChart(series);
        chart.getCategories().setAll("a", "b", "c");
        return ChartTestSupport.place(chart, 400.0, 300.0);
    }

    private static List<Bounds> bars(RXCartesianChart chart) {
        return ChartTestSupport.parts(chart, ".bar-series > .bar").stream().map(Node::getBoundsInParent).toList();
    }

    private static List<String> ticks(RXCartesianChart chart) {
        return ChartTestSupport.texts(chart, ".tick-label");
    }

    /** The middle of the name of the first category. */
    private static double firstName(RXCartesianChart chart) {
        return ChartTestSupport.parts(chart, ".category-label").get(0).getBoundsInParent().getCenterX();
    }

    private static Path line(RXCartesianChart chart) {
        return (Path) chart.lookup(".line");
    }

    // ==================== Axes ====================

    @Test
    public void theAxisFollowsTheVisibleSeries() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXCartesianChart chart = chart(new RXBarSeries("low", 1, 2, 3), new RXBarSeries("high", 10, 96, 40));
            assertEquals(List.of("0", "20", "40", "60", "80", "100"), ticks(chart));
            chart.getData().get(1).setVisible(false);
            ChartTestSupport.layout(chart);
            assertEquals(List.of("0", "1", "2", "3"), ticks(chart));
            chart.getData().get(0).setVisible(false);
            ChartTestSupport.layout(chart);
            assertEquals(List.of("0", "1", "2", "3"), ticks(chart), "with all series off, the axis stays");
        });
    }

    @Test
    public void theAxisCanBeFixed() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXCartesianChart chart = chart(new RXLineSeries("s", 1, 2, 3));
            RXValueAxis axis = chart.getValueAxis();
            axis.setAutoRanging(false);
            axis.setLowerBound(-10.0);
            axis.setUpperBound(20.0);
            axis.setTickUnit(15.0);
            ChartTestSupport.layout(chart);
            assertEquals(List.of("-10", "5", "20"), ticks(chart));
            axis.setTickUnit(1e-9);
            ChartTestSupport.layout(chart);
            assertTrue(ticks(chart).size() < 12, "an unusable tick unit falls back to a round one");
            axis.setUpperBound(-10.0);
            ChartTestSupport.layout(chart);
            assertEquals(List.of("0", "1", "2", "3"), ticks(chart), "an empty range follows the data");
            axis.setTickLabelsVisible(false);
            ChartTestSupport.layout(chart);
            assertTrue(ticks(chart).isEmpty());
        });
    }

    @Test
    public void theSecondaryAxisShowsWithItsSeriesAndSharesTheGrid() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXLineSeries rate = new RXLineSeries("rate", 0.1, 0.38, 0.2);
            RXCartesianChart chart = chart(new RXBarSeries("visits", 10, 96, 40), rate);
            int alone = ticks(chart).size();
            rate.setSecondaryAxis(true);
            ChartTestSupport.layout(chart);
            assertEquals(2 * alone, ticks(chart).size());
            assertEquals(alone, ChartTestSupport.parts(chart, ".grid-line").size());
            rate.setVisible(false);
            ChartTestSupport.layout(chart);
            assertEquals(alone, ticks(chart).size());
        });
    }

    @Test
    public void namesThatDoNotFitAreLeftOutEvenly() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXCartesianChart chart = new RXCartesianChart(new RXBarSeries("s"));
            for (int i = 0; i < 40; i++) {
                chart.getCategories().add("category " + i);
                chart.getData().get(0).getValues().add(i);
            }
            ChartTestSupport.place(chart, 500.0, 300.0);
            List<Node> labels = ChartTestSupport.parts(chart, ".category-label");
            assertEquals("category 0", ChartTestSupport.texts(chart, ".category-label").get(0));
            assertTrue(labels.size() > 2 && labels.size() < 10, "labels: " + labels.size());
            for (int i = 1; i < labels.size(); i++) {
                assertTrue(labels.get(i - 1).getBoundsInParent().getMaxX()
                        <= labels.get(i).getBoundsInParent().getMinX());
            }
        });
    }

    // ==================== Bars ====================

    @Test
    public void barsStartAtZeroAndAreAsHighAsTheirValue() throws Exception {
        PulseTestSupport.runFx(() -> {
            List<Bounds> bars = bars(chart(new RXBarSeries("s", 10, -20, null)));
            assertEquals(2, bars.size(), "a missing value has no bar");
            assertEquals(bars.get(0).getHeight() * 2.0, bars.get(1).getHeight(), 0.01);
            assertEquals(bars.get(0).getMaxY(), bars.get(1).getMinY(), 0.01);
        });
    }

    @Test
    public void barsOfACategoryStandSideBySideAndHiddenOnesLeaveNoHole() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXCartesianChart chart = chart(new RXBarSeries("a", 1), new RXBarSeries("b", 2), new RXBarSeries("c", 3));
            List<Bounds> bars = bars(chart);
            assertTrue(bars.get(0).getMaxX() < bars.get(1).getMinX() && bars.get(1).getMaxX() < bars.get(2).getMinX());
            assertEquals(firstName(chart), bars.get(1).getCenterX(), 1.0);
            chart.getData().get(0).setVisible(false);
            chart.getData().get(2).setVisible(false);
            ChartTestSupport.layout(chart);
            assertEquals(1, bars(chart).size());
            assertEquals(firstName(chart), bars(chart).get(0).getCenterX(), 1.0);
        });
    }

    @Test
    public void stacksGrowFromZeroOnBothSides() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXBarSeries[] series = {new RXBarSeries("a", 10), new RXBarSeries("b", -10), new RXBarSeries("c", 20)};
            for (RXBarSeries each : series) {
                each.setStackGroup("one");
            }
            RXCartesianChart chart = chart(series);
            List<Bounds> bars = bars(chart);
            assertEquals(3, bars.size());
            assertEquals(bars.get(0).getMaxY(), bars.get(1).getMinY(), 0.01, "the negative part hangs from zero");
            assertTrue(bars.get(2).getMaxY() < bars.get(0).getMinY(), "the third part stands on the first, with a gap");
            assertEquals(bars.get(0).getMinX(), bars.get(2).getMinX(), 0.01);
            assertEquals(List.of("-10", "0", "10", "20", "30"), ticks(chart));
        });
    }

    @Test
    public void horizontalBarsLie() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXCartesianChart chart = chart(new RXBarSeries("s", 10, 20, 5));
            chart.setOrientation(Orientation.HORIZONTAL);
            ChartTestSupport.layout(chart);
            List<Bounds> bars = bars(chart);
            assertEquals(bars.get(0).getWidth() * 2.0, bars.get(1).getWidth(), 0.01);
            assertEquals(bars.get(0).getMinX(), bars.get(1).getMinX(), 0.01);
            assertTrue(bars.get(0).getMaxY() < bars.get(1).getMinY());
        });
    }

    // ==================== Lines ====================

    @Test
    public void aMissingValueBreaksTheLine() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXCartesianChart chart = new RXCartesianChart(new RXLineSeries("s", 1, 2, null, 4, 5, 6));
            ChartTestSupport.place(chart, 400.0, 300.0);
            assertEquals(2, line(chart).getElements().stream().filter(MoveTo.class::isInstance).count());
            assertEquals(3, line(chart).getElements().stream().filter(CubicCurveTo.class::isInstance).count());
            ((RXLineSeries) chart.getData().get(0)).setSmooth(false);
            ChartTestSupport.layout(chart);
            assertEquals(3, line(chart).getElements().stream().filter(LineTo.class::isInstance).count());
        });
    }

    @Test
    public void aPointWithoutNeighborsHasADot() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXCartesianChart chart = chart(new RXLineSeries("s", null, 2, null));
            Path symbols = (Path) chart.lookup(".symbols");
            assertEquals(1, symbols.getElements().stream().filter(ClosePath.class::isInstance).count());
        });
    }

    @Test
    public void longSeriesAreDrawnWithTheExtremesOfEachPixel() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXLineSeries series = new RXLineSeries("s");
            List<Number> values = new ArrayList<>();
            for (int i = 0; i < 50_000; i++) {
                values.add(i == 31_234 ? 1000 : i % 10);
            }
            series.getValues().setAll(values);
            RXCartesianChart chart = ChartTestSupport.place(new RXCartesianChart(series), 400.0, 300.0);
            assertTrue(line(chart).getElements().size() < 2000, "elements: " + line(chart).getElements().size());
            Bounds area = chart.lookup(".plot").getLayoutBounds();
            assertTrue(line(chart).getBoundsInParent().getHeight() > area.getHeight() * 0.7, "the peak is kept");
        });
    }

    // ==================== Ranges ====================

    @Test
    public void aRangeReachesFromTheLowToTheHighValue() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXRangeSeries series = new RXRangeSeries("s", List.of(10, 20), List.of(30, 100, 50));
            RXCartesianChart chart = chart(series);
            List<Node> ranges = ChartTestSupport.parts(chart, ".range > .bar");
            assertEquals(2, ranges.size(), "a range without a low end is not drawn");
            assertEquals(ranges.get(0).getBoundsInParent().getHeight() * 4.0,
                    ranges.get(1).getBoundsInParent().getHeight(), 0.01);
            assertTrue(ChartTestSupport.parts(chart, ".range > .dot").isEmpty());
            series.setShape(RXRangeSeries.Shape.DUMBBELL);
            ChartTestSupport.layout(chart);
            assertEquals(4, ChartTestSupport.parts(chart, ".range > .dot").size());
        });
    }

    // ==================== Pointer ====================

    @Test
    public void theTooltipListsEveryVisibleSeriesOfTheCategory() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXBarSeries bars = new RXBarSeries("bars", 1, 2, 3);
            RXLineSeries line = new RXLineSeries("line", 4, 5.5, 6);
            line.setValueTextFactory(value -> value + " %");
            RXCartesianChart chart = chart(bars, line, new RXLineSeries("gap", 1, null, 1));
            Node plot = chart.lookup(".plot");
            double y = plot.getLayoutBounds().getHeight() / 2.0;
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_MOVED, bars(chart).get(1).getCenterX(), y);
            assertEquals(List.of("b"), ChartTestSupport.texts(chart, ".chart-tooltip > .title"));
            assertEquals(List.of("bars", "line"), ChartTestSupport.texts(chart, ".chart-tooltip .name"));
            assertEquals(List.of("2", "5.5 %"), ChartTestSupport.texts(chart, ".chart-tooltip .value"));
            assertEquals(1, ChartTestSupport.parts(chart, ".marker").size());
            assertEquals(1, ChartTestSupport.parts(chart, ".band").size());
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_EXITED, 0.0, 0.0);
            assertTrue(ChartTestSupport.parts(chart, ".marker").isEmpty());
        });
    }

    @Test
    public void aClickNamesTheSeriesAndTheCategory() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXCartesianChart chart = chart(new RXBarSeries("low", 10, 10, 10), new RXBarSeries("high", 100, 100, 100));
            List<RXChartActionEvent> events = new ArrayList<>();
            chart.setOnAction(events::add);
            Bounds bar = bars(chart).get(2);
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, bar.getCenterX(), bar.getCenterY());
            assertSame(chart.getData().get(0), events.get(0).getElement());
            assertEquals(2, events.get(0).getIndex());
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, bar.getCenterX(), bar.getMinY() - 60.0);
            assertNull(events.get(1).getElement(), "beside the bars");
            assertEquals(2, events.get(1).getIndex());
        });
    }

    // ==================== Moving window ====================

    @Test
    public void liveDataMovesSideways() throws Exception {
        RXBarSeries series = PulseTestSupport.onFx(() -> new RXBarSeries("s", 10, 20, 30));
        RXCartesianChart chart = PulseTestSupport.onFx(() -> {
            RXCartesianChart created = new RXCartesianChart(series);
            created.getCategories().setAll("a", "b", "c");
            return created;
        });
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(chart)));
        try {
            PulseTestSupport.waitPulses(1000L);
            List<Bounds> before = PulseTestSupport.onFx(() -> {
                List<Bounds> bounds = bars(chart);
                chart.setAnimationDuration(Duration.millis(800.0));
                chart.getCategories().remove(0);
                chart.getCategories().add("d");
                series.getValues().remove(0);
                series.getValues().add(30);
                return bounds;
            });
            PulseTestSupport.waitPulses(150L);
            PulseTestSupport.runFx(() -> {
                List<Bounds> moving = bars(chart);
                assertEquals(4, moving.size(), "the first bar moves out while the new one moves in");
                for (int i = 0; i < 3; i++) {
                    assertEquals(before.get(i).getHeight(), moving.get(i).getHeight(), 0.01);
                    assertTrue(moving.get(i).getMinX() < before.get(i).getMinX());
                }
            });
            PulseTestSupport.waitPulses(1000L);
            PulseTestSupport.runFx(() -> {
                List<Bounds> settled = bars(chart);
                assertEquals(3, settled.size());
                assertEquals(before.get(0).getMinX(), settled.get(0).getMinX(), 0.01);
                assertEquals(before.get(1).getHeight(), settled.get(0).getHeight(), 0.01);
            });
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    /** Names of the same length are not equally wide. */
    @Test
    public void namesBesideHorizontalBarsAreNotCutOff() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXCartesianChart chart = new RXCartesianChart(new RXBarSeries("s", 1, 2, 3));
            chart.getCategories().setAll("iii", "WWW", "lll");
            chart.setOrientation(Orientation.HORIZONTAL);
            ChartTestSupport.place(chart, 400.0, 300.0);
            for (Node label : ChartTestSupport.parts(chart, ".category-label")) {
                assertTrue(label.getLayoutBounds().getWidth() >= label.prefWidth(-1.0) - 0.01, "" + label);
            }
        });
    }
}
