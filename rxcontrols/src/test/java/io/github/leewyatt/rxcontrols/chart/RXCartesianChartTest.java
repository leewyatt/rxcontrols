package io.github.leewyatt.rxcontrols.chart;

import io.github.leewyatt.rxcontrols.PulseTestSupport;
import io.github.leewyatt.rxcontrols.event.RXChartActionEvent;
import javafx.geometry.Bounds;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.image.WritableImage;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.CubicCurveTo;
import javafx.scene.shape.Line;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.stage.Stage;
import javafx.util.Duration;
import javafx.util.StringConverter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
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

    /** An application may clear the values and load the new ones in the background. */
    @Test
    public void anAxisWithoutValuesKeepsItsRange() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXWaterfallSeries totals = new RXWaterfallSeries("totals", 300, 200, null);
            totals.getTotalIndices().add(2);
            RXLineSeries second = new RXLineSeries("second", 4, 8, 6);
            second.setSecondaryAxis(true);
            RXCartesianChart chart = chart(totals, second);
            List<String> before = ticks(chart);
            chart.getData().forEach(series -> series.getValues().clear());
            ChartTestSupport.layout(chart);
            assertEquals(before, ticks(chart));
            second.getValues().setAll(4, 8, 6);
            ChartTestSupport.layout(chart);
            assertEquals(before, ticks(chart));
            totals.getValues().setAll(-300, 200, null);
            second.getValues().clear();
            ChartTestSupport.layout(chart);
            assertEquals(0, ticks(chart).size() % 2, "both axes have a number at each line of the grid");
        });
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    public void anAxisWithoutValuesKeepsTheRangeOfItsStacks(boolean lines) throws Exception {
        PulseTestSupport.runFx(() -> {
            RXCartesianSeries lower = lines ? stackedLine("lower", 300, 200, 400) : stackedBars("lower", 300, 200, 400);
            RXCartesianSeries upper = lines ? stackedLine("upper", 300, 200, 400) : stackedBars("upper", 300, 200, 400);
            RXCartesianChart chart = chart(lower, upper);
            List<String> before = ticks(chart);
            chart.getData().forEach(series -> series.getValues().clear());
            ChartTestSupport.layout(chart);
            assertEquals(before, ticks(chart));
            upper.getValues().setAll(0, 0, 0);
            ChartTestSupport.layout(chart);
            assertNotEquals(before, ticks(chart), "0 is a value");
        });
    }

    private static RXBarSeries stackedBars(String name, Number... values) {
        RXBarSeries series = new RXBarSeries(name, values);
        series.setStackGroup("stack");
        return series;
    }

    private static RXLineSeries stackedLine(String name, Number... values) {
        RXLineSeries series = new RXLineSeries(name, values);
        series.setStackGroup("stack");
        return series;
    }

    @ParameterizedTest
    @EnumSource(RXRangeSeries.Shape.class)
    public void aRangeWithOneEndDoesNotStretchTheAxis(RXRangeSeries.Shape shape) throws Exception {
        PulseTestSupport.runFx(() -> {
            RXRangeSeries series = area(Arrays.asList(20, null, 25), List.of(30, 600, 35));
            series.setShape(shape);
            assertEquals(List.of("0", "10", "20", "30", "40"), ticks(chart(series)));
        });
    }

    private static Stream<RXCartesianSeries> seriesOfBars() {
        RXWaterfallSeries totals = new RXWaterfallSeries("totals");
        totals.getTotalIndices().add(2);
        return Stream.of(new RXBarSeries("bars"), totals);
    }

    @ParameterizedTest
    @MethodSource("seriesOfBars")
    public void theEntranceWaitsForTheFirstValue(RXCartesianSeries series) throws Exception {
        RXCartesianChart chart = PulseTestSupport.onFx(() -> {
            RXCartesianChart created = new RXCartesianChart(series);
            created.getCategories().setAll("a", "b", "c");
            return created;
        });
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(chart)));
        try {
            PulseTestSupport.waitPulses(1000L);
            PulseTestSupport.runFx(() -> {
                chart.setAnimationDuration(Duration.seconds(8.0));
                series.getValues().setAll(300, 200, null);
            });
            PulseTestSupport.waitPulses(150L);
            PulseTestSupport.runFx(() -> {
                for (Node bar : ChartTestSupport.parts(chart, ".bar")) {
                    assertTrue(bar.getBoundsInParent().getHeight() < 60.0, "the bars grow from the axis");
                }
            });
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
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
    public void whatIsBeyondAFixedRangeStaysInsideTheChart() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXBarSeries bars = new RXBarSeries("s", 160, -30, 50);
            RXCartesianChart chart = chart(bars, new RXLineSeries("t", 40, 250, 20));
            chart.getData().forEach(series -> series.setValueLabelsVisible(true));
            chart.getValueAxis().setAutoRanging(false);
            chart.getValueAxis().setUpperBound(100.0);
            ChartTestSupport.layout(chart);
            Bounds plot = chart.lookup(".plot").getLayoutBounds();
            Node content = chart.lookup(".bar-series").getParent();
            while (content.getClip() == null && !content.getStyleClass().contains("plot")) {
                content = content.getParent();
            }
            assertTrue(plot.contains(content.getBoundsInParent()), "drawn at " + content.getBoundsInParent());
            assertTrue(content.getBoundsInParent().getMaxY() <= nameBounds(chart).get(0).getMinY() + 1.0);
            assertEquals(List.of("50", "40", "20"), ChartTestSupport.texts(chart, ".value-label"));
            assertEquals(2, bars(chart).size(), "a bar below the axis is not drawn");
        });
    }

    @Test
    public void theSecondaryTicksShareTheGridOfAnyFixedRange() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXLineSeries second = new RXLineSeries("t", 3, 17, 8);
            second.setSecondaryAxis(true);
            RXCartesianChart chart = chart(new RXBarSeries("s", 10, 80, 40), second);
            chart.getValueAxis().setAutoRanging(false);
            chart.getValueAxis().setUpperBound(95.0);
            ChartTestSupport.layout(chart);
            double center = chart.lookup(".plot").getLayoutBounds().getWidth() / 2.0;
            List<Long> left = tickHeights(chart, center, true);
            assertTrue(left.size() > 3);
            assertEquals(left, tickHeights(chart, center, false));
        });
    }

    /** A line on a secondary axis beside bars on an axis from 0 with a tick at every 100. */
    private static RXCartesianChart besideOneInterval(double upper, Number... values) {
        RXLineSeries second = new RXLineSeries("t", values);
        second.setSecondaryAxis(true);
        RXCartesianChart chart = chart(new RXBarSeries("s", 42, 75, 60), second);
        chart.getValueAxis().setAutoRanging(false);
        chart.getValueAxis().setUpperBound(upper);
        chart.getValueAxis().setTickUnit(100.0);
        ChartTestSupport.layout(chart);
        return chart;
    }

    @Test
    public void aSecondaryAxisWithOneIntervalShowsBothSidesOfZero() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXCartesianChart chart = besideOneInterval(100.0, -10, 0, 10);
            double height = chart.lookup(".plot").getLayoutBounds().getHeight();
            assertTrue(line(chart).getBoundsInParent().getHeight() > height / 2.0, "" + line(chart).getBoundsInParent());
            assertEquals(List.of("-10", "0", "10", "100"), ticks(chart).stream().sorted().toList());
        });
    }

    @Test
    public void aSecondaryAxisCoversItsValuesBesideLessThanOneInterval() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXCartesianChart chart = besideOneInterval(80.0, 5, 10, 7);
            assertTrue(line(chart).getBoundsInParent().getMinY() > -3.0, "" + line(chart).getBoundsInParent());
        });
    }

    @ParameterizedTest
    @CsvSource({"80, 1", "96, 1", "99.5, 1", "100, 2", "120, 2", "230, 3"})
    public void everyTickOfBothAxesHasItsLine(double upper, int primaryTicks) throws Exception {
        PulseTestSupport.runFx(() -> {
            RXCartesianChart chart = besideOneInterval(upper, 5, 10, 7);
            double center = chart.lookup(".plot").getLayoutBounds().getWidth() / 2.0;
            List<Long> left = tickHeights(chart, center, true);
            List<Long> right = tickHeights(chart, center, false);
            List<Double> lines = ChartTestSupport.parts(chart, ".grid-line").stream()
                    .map(node -> ((Line) node).getStartY()).toList();
            assertEquals(primaryTicks, left.size());
            assertTrue(right.size() > 1);
            assertEquals(right.size(), lines.size());
            for (long tick : Stream.concat(left.stream(), right.stream()).toList()) {
                assertTrue(lines.stream().anyMatch(line -> Math.abs(line - tick) <= 1.0), tick + " in " + lines);
            }
        });
    }

    @ParameterizedTest
    @CsvSource({"75, 100, 0, 6", "1180, 100, 25, 5", "29, 98, 0, 5", "95, 120, 50, 3"})
    public void theFirstAxisSharesTheGridOfASetSecondOne(double highest, double upper, double unit, int count)
            throws Exception {
        PulseTestSupport.runFx(() -> {
            RXLineSeries second = new RXLineSeries("t", 40, 80, 60);
            second.setSecondaryAxis(true);
            RXCartesianChart chart = chart(new RXBarSeries("s", highest / 2.0, highest, highest / 3.0), second);
            chart.getSecondaryAxis().setAutoRanging(false);
            chart.getSecondaryAxis().setUpperBound(upper);
            chart.getSecondaryAxis().setTickUnit(unit);
            ChartTestSupport.layout(chart);
            double center = chart.lookup(".plot").getLayoutBounds().getWidth() / 2.0;
            List<Long> right = tickHeights(chart, center, false);
            assertEquals(count, right.size());
            assertEquals(right, tickHeights(chart, center, true));
            assertEquals(count, ChartTestSupport.parts(chart, ".grid-line").size());
            assertTrue(bars(chart).stream().allMatch(bar -> bar.getMinY() > -1.0));
        });
    }

    @Test
    public void aSetRangeShowsWithoutAVisibleSeries() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXCartesianChart chart = chart(new RXBarSeries("s", 42, 75, 60));
            chart.getData().clear();
            chart.getValueAxis().setAutoRanging(false);
            chart.getValueAxis().setUpperBound(500.0);
            chart.getValueAxis().setTickUnit(250.0);
            ChartTestSupport.layout(chart);
            assertEquals(List.of("0", "250", "500"), ticks(chart).stream().sorted().toList());
        });
    }

    @Test
    public void theGridOfAnAxisFadesWithIt() throws Exception {
        RXBarSeries first = PulseTestSupport.onFx(() -> new RXBarSeries("s", 42, 75, 60));
        RXCartesianChart chart = PulseTestSupport.onFx(() -> {
            RXLineSeries second = new RXLineSeries("t", 5, 10, 7);
            second.setSecondaryAxis(true);
            RXCartesianChart created = new RXCartesianChart(first, second);
            created.getCategories().setAll("a", "b", "c");
            created.setAnimationDuration(Duration.millis(50.0));
            return created;
        });
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(chart)));
        try {
            PulseTestSupport.waitPulses(400L);
            PulseTestSupport.runFx(() -> {
                assertEquals(1, grids(chart));
                chart.setAnimationDuration(Duration.seconds(5.0));
                first.setVisible(false);
            });
            PulseTestSupport.waitPulses(200L);
            PulseTestSupport.runFx(() -> assertEquals(2, grids(chart), "one grid goes while the other one comes"));
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    /** The number of axes with visible grid lines. */
    private static long grids(RXCartesianChart chart) {
        return ChartTestSupport.parts(chart, ".grid-line").stream().map(Node::getParent).distinct().count();
    }

    @Test
    public void fixedTicksShowTheirExactValues() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXCartesianChart chart = chart(new RXLineSeries("s", 1, 2, 3));
            RXValueAxis axis = chart.getValueAxis();
            axis.setAutoRanging(false);
            axis.setUpperBound(50.0);
            axis.setTickUnit(12.5);
            ChartTestSupport.layout(chart);
            assertEquals(List.of("0", "12.5", "25", "37.5", "50"), ticks(chart));
            axis.setLowerBound(0.25);
            axis.setUpperBound(3.25);
            axis.setTickUnit(1.0);
            ChartTestSupport.layout(chart);
            assertEquals(List.of("0.25", "1.25", "2.25", "3.25"), ticks(chart));
        });
    }

    private static List<Long> tickHeights(RXCartesianChart chart, double center, boolean left) {
        return ChartTestSupport.parts(chart, ".tick-label").stream().map(Node::getBoundsInParent)
                .filter(bounds -> bounds.getMinX() < center == left)
                .map(bounds -> Math.round(bounds.getCenterY())).sorted().toList();
    }

    @Test
    public void tickLabelsAreTheSameHoweverTheRangeCameAbout() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXCartesianChart changed = lying(870000, 500000, 120000);
            changed.getData().get(0).getValues().setAll(390000, 200000, 120000);
            ChartTestSupport.layout(changed);
            RXCartesianChart fresh = lying(390000, 200000, 120000);
            assertEquals(ticks(fresh).stream().sorted().toList(), ticks(changed).stream().sorted().toList());
        });
    }

    private static RXCartesianChart lying(Number... values) {
        RXCartesianChart chart = new RXCartesianChart(new RXBarSeries("s", values));
        chart.getCategories().setAll("a", "b", "c");
        chart.setOrientation(Orientation.HORIZONTAL);
        return ChartTestSupport.place(chart, 240.0, 200.0);
    }

    @Test
    public void theAxisFormatIsAlsoThatOfTheValuesUntilTheyHaveTheirOwn() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXBarSeries bars = new RXBarSeries("s", 10, 20, 30);
            bars.setValueLabelsVisible(true);
            RXCartesianChart chart = chart(bars);
            chart.getValueAxis().setTickLabelFormatter(new StringConverter<>() {
                @Override
                public String toString(Number value) {
                    return value.intValue() + " GB";
                }

                @Override
                public Number fromString(String text) {
                    throw new UnsupportedOperationException();
                }
            });
            ChartTestSupport.layout(chart);
            assertEquals("0 GB", ticks(chart).get(0));
            assertEquals(List.of("10 GB", "20 GB", "30 GB"), ChartTestSupport.texts(chart, ".value-label"));
            chart.setValueTextFactory(value -> value.intValue() + " of the chart");
            ChartTestSupport.layout(chart);
            assertEquals("0 GB", ticks(chart).get(0));
            assertEquals("10 of the chart", ChartTestSupport.texts(chart, ".value-label").get(0));
            bars.setValueTextFactory(value -> value.intValue() + "!");
            ChartTestSupport.layout(chart);
            assertEquals("10!", ChartTestSupport.texts(chart, ".value-label").get(0));
        });
    }

    private static List<Bounds> nameBounds(RXCartesianChart chart) {
        return ChartTestSupport.parts(chart, ".category-label").stream().map(Node::getBoundsInParent).toList();
    }

    @Test
    public void namesAreWholeEvenWithMoreCategoriesThanPixels() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXCartesianChart chart = new RXCartesianChart(new RXLineSeries("s"));
            for (int i = 0; i < 1500; i++) {
                chart.getCategories().add("" + i);
                chart.getData().get(0).getValues().add(i % 100);
            }
            ChartTestSupport.place(chart, 400.0, 300.0);
            List<Node> names = ChartTestSupport.parts(chart, ".category-label");
            assertTrue(names.size() > 3, "names: " + names.size());
            for (Node name : names) {
                assertTrue(((Region) name).getWidth() >= ((Region) name).prefWidth(-1.0) - 1.0);
            }
        });
    }

    @Test
    public void longNamesOfTheOuterCategoriesStayInsideThePlot() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXCartesianChart chart = new RXCartesianChart(new RXBarSeries("s", 1, 2, 3, 4, 5, 6, 7, 8));
            for (int i = 0; i < 8; i++) {
                chart.getCategories().add("Research and development");
            }
            ChartTestSupport.place(chart, 360.0, 260.0);
            double width = chart.lookup(".plot").getLayoutBounds().getWidth();
            for (Bounds name : nameBounds(chart)) {
                assertTrue(name.getMinX() >= -1.0 && name.getMaxX() <= width + 1.0, name + " in " + width);
            }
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
    public void valueLabelsNeitherOverlapNorLeaveThePlot() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXBarSeries first = new RXBarSeries("a", 14900, 15100, 20000);
            RXBarSeries second = new RXBarSeries("b", 15100, -20000, 9000);
            first.setValueLabelsVisible(true);
            second.setValueLabelsVisible(true);
            RXCartesianChart chart = chart(first, second);
            for (Orientation orientation : Orientation.values()) {
                chart.setOrientation(orientation);
                for (double width : new double[] {260.0, 400.0, 900.0}) {
                    ChartTestSupport.place(chart, width, 300.0);
                    List<Bounds> boxes = new ArrayList<>(ChartTestSupport.parts(chart, ".value-label").stream()
                            .map(Node::getBoundsInParent).toList());
                    // Of the first two bars, almost as long as each other, only one has room for its label.
                    int expected = orientation == Orientation.VERTICAL ? 5 : 6;
                    assertTrue(width < 900.0 || boxes.size() == expected, orientation + ": " + boxes.size());
                    boxes.addAll(nameBounds(chart));
                    double plotWidth = chart.lookup(".plot").getLayoutBounds().getWidth();
                    for (int i = 0; i < boxes.size(); i++) {
                        Bounds box = boxes.get(i);
                        assertTrue(box.getMinX() >= -1.0 && box.getMaxX() <= plotWidth + 1.0 && box.getMinY() >= -1.0);
                        for (int j = 0; j < i; j++) {
                            assertFalse(overlaps(box, boxes.get(j)), orientation + ", " + width + ": " + box);
                        }
                    }
                }
            }
        });
    }

    @Test
    public void aBarOfZeroHasALabelAndAMissingValueHasNone() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXBarSeries series = new RXBarSeries("s", 0, null, 5);
            series.setValueLabelsVisible(true);
            RXCartesianChart chart = chart(series);
            assertEquals(1, bars(chart).size());
            assertEquals(List.of("0", "5"), ChartTestSupport.texts(chart, ".value-label"));
            series.setStackGroup("one");
            ChartTestSupport.layout(chart);
            assertEquals(List.of("5"), ChartTestSupport.texts(chart, ".value-label"));
        });
    }

    @Test
    public void theRoomForValueLabelsFollowsTheFont() throws Exception {
        PulseTestSupport.runFx(() -> {
            for (int size : new int[] {9, 24}) {
                RXBarSeries series = new RXBarSeries("s", 1000000, 640000, 380000);
                series.setValueLabelsVisible(true);
                RXCartesianChart chart = new RXCartesianChart(series);
                chart.getCategories().setAll("a", "b", "c");
                chart.setOrientation(Orientation.HORIZONTAL);
                chart.setStyle("-fx-font-size: " + size + "px;");
                ChartTestSupport.place(chart, 700.0, 300.0);
                double right = ChartTestSupport.parts(chart, ".value-label").stream()
                        .mapToDouble(node -> node.getBoundsInParent().getMaxX()).max().orElseThrow();
                assertEquals(chart.lookup(".plot").getLayoutBounds().getWidth(), right, 2.0, size + "px");
            }
        });
    }

    /** Whether two boxes share more than the room above and below the letters. */
    private static boolean overlaps(Bounds box, Bounds other) {
        return Math.min(box.getMaxX(), other.getMaxX()) - Math.max(box.getMinX(), other.getMinX()) > 1.0
                && Math.min(box.getMaxY(), other.getMaxY()) - Math.max(box.getMinY(), other.getMinY()) > 4.0;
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

    private static RXRangeSeries area(List<Number> lowValues, List<Number> highValues) {
        RXRangeSeries series = new RXRangeSeries("range", lowValues, highValues);
        series.setShape(RXRangeSeries.Shape.AREA);
        return series;
    }

    private static Path area(RXCartesianChart chart) {
        return (Path) chart.lookup(".range-series > .area");
    }

    @Test
    public void aRangeAreaReachesFromTheLowestToTheHighestValueAndFromEdgeToEdge() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXLineSeries highest = new RXLineSeries("line", 20, 60, 100);
            RXCartesianChart chart = chart(highest, area(List.of(20, 40, 50), List.of(30, 100, 90)));
            Bounds line = line(chart).getBoundsInParent();
            Bounds area = area(chart).getBoundsInParent();
            assertEquals(line.getMinY(), area.getMinY(), 2.0);
            assertEquals(line.getMaxY(), area.getMaxY(), 2.0);
            assertEquals(line.getWidth(), area.getWidth(), 4.0);
        });
    }

    @Test
    public void aMissingEndBreaksTheRangeArea() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXCartesianChart chart = chart(area(Arrays.asList(1, 2, null, 2, 1), Arrays.asList(5, 6, 7, 6, null)));
            chart.getCategories().setAll("a", "b", "c", "d", "e");
            ChartTestSupport.layout(chart);
            assertEquals(2, area(chart).getElements().stream().filter(MoveTo.class::isInstance).count(),
                    "one part before the gap, and one for the category alone behind it");
        });
    }

    @Test
    public void linesAreInFrontOfRangeAreasInAnyOrder() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXCartesianChart chart = chart(new RXLineSeries("first", 2, 3, 4), area(List.of(1, 2, 3), List.of(3, 4, 5)),
                    new RXLineSeries("last", 2, 3, 4));
            List<Node> layers = chart.lookup(".line-series").getParent().getChildrenUnmodifiable();
            assertSame(chart.lookup(".range-series").getParent(), layers.get(0));
            assertEquals(List.of("line-series", "line-series"),
                    layers.stream().skip(1).map(node -> node.getStyleClass().get(0)).toList());
        });
    }

    /** The names of the categories are right behind the lower end of the axis. */
    @ParameterizedTest
    @EnumSource(Orientation.class)
    public void aRangeAreaEndsAtTheAxis(Orientation orientation) throws Exception {
        PulseTestSupport.runFx(() -> {
            RXCartesianChart chart = chart(area(List.of(10, 10, 10), List.of(60, 60, 60)));
            chart.setOrientation(orientation);
            chart.getValueAxis().setAutoRanging(false);
            chart.getValueAxis().setLowerBound(30.0);
            chart.getValueAxis().setUpperBound(70.0);
            ChartTestSupport.layout(chart);
            Bounds axis = chart.lookup(".axis-line").localToScene(chart.lookup(".axis-line").getBoundsInLocal());
            WritableImage picture = chart.getScene().snapshot(null);
            boolean vertical = orientation == Orientation.VERTICAL;
            int x = (int) (vertical ? axis.getCenterX() + 30.0 : axis.getCenterX());
            int y = (int) (vertical ? axis.getCenterY() : axis.getCenterY() + 30.0);
            int away = vertical ? 0 : 4;
            int down = vertical ? 4 : 0;
            assertNotEquals(picture.getPixelReader().getColor(1, 1),
                    picture.getPixelReader().getColor(x + away, y - down));
            assertEquals(picture.getPixelReader().getColor(1, 1),
                    picture.getPixelReader().getColor(x - away, y + down));
        });
    }

    @Test
    public void theShapeOfARangeCanChange() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXRangeSeries series = new RXRangeSeries("s", List.of(1, 2, 3), List.of(3, 4, 5));
            RXCartesianChart chart = chart(series);
            assertEquals(3, ChartTestSupport.parts(chart, ".range > .bar").size());
            series.setShape(RXRangeSeries.Shape.AREA);
            ChartTestSupport.layout(chart);
            assertTrue(ChartTestSupport.parts(chart, ".range > .bar").isEmpty());
            assertFalse(area(chart).getElements().isEmpty());
            series.setShape(null);
            ChartTestSupport.layout(chart);
            assertNull(area(chart));
            assertEquals(3, ChartTestSupport.parts(chart, ".range > .bar").size());
        });
    }

    @Test
    public void aRangeAreaCanBeHoveredAndClicked() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXRangeSeries range = area(List.of(10, 10, 10), List.of(90, 90, 90));
            RXLineSeries line = new RXLineSeries("line", 50, 50, 50);
            RXCartesianChart chart = chart(range, line);
            List<RXChartActionEvent> events = new ArrayList<>();
            chart.setOnAction(events::add);
            Bounds box = area(chart).getBoundsInParent();
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_MOVED, box.getCenterX() + 4.0, box.getMinY() + 5.0);
            assertEquals(List.of("10 \u2013 90", "50"), ChartTestSupport.texts(chart, ".chart-tooltip .value"));
            assertEquals(2, ChartTestSupport.parts(chart, ".marker").size());
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, box.getCenterX() + 30.0, box.getMinY() + 10.0);
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, box.getCenterX() + 30.0, box.getCenterY() + 2.0);
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, box.getCenterX(), box.getMinY() - 6.0);
            assertEquals(Arrays.asList(range, line, null),
                    events.stream().map(RXChartActionEvent::getElement).toList());
            assertEquals(1, events.get(0).getIndex());
        });
    }

    // ==================== Pointer ====================

    /** Between two values a line is not at the height of either of them. */
    @ParameterizedTest
    @EnumSource(Orientation.class)
    public void aSteepLineAndTheAreaBehindItCanBothBeClicked(Orientation orientation) throws Exception {
        PulseTestSupport.runFx(() -> {
            RXRangeSeries range = area(List.of(0, 0, 0), List.of(100, 100, 100));
            RXLineSeries line = new RXLineSeries("line", 10, 90, 10);
            line.setSmooth(false);
            RXCartesianChart chart = chart(range, line);
            chart.setOrientation(orientation);
            ChartTestSupport.layout(chart);
            List<RXChartActionEvent> events = new ArrayList<>();
            chart.setOnAction(events::add);
            MoveTo first = (MoveTo) line(chart).getElements().get(0);
            LineTo second = (LineTo) line(chart).getElements().get(1);
            boolean vertical = orientation == Orientation.VERTICAL;
            for (double part : new double[] {0.0, 0.2, 0.4, 0.6, 0.8, 1.0}) {
                double x = first.getX() + (second.getX() - first.getX()) * part;
                double y = first.getY() + (second.getY() - first.getY()) * part;
                ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, x, y);
            }
            assertEquals(Collections.nCopies(6, line), events.stream().map(RXChartActionEvent::getElement).toList());
            assertEquals(List.of(0, 0, 0, 1, 1, 1), events.stream().map(RXChartActionEvent::getIndex).toList());
            events.clear();
            // As high as the first value, but far away from the line.
            double middle = 0.4;
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED,
                    vertical ? first.getX() + (second.getX() - first.getX()) * middle : first.getX(),
                    vertical ? first.getY() : first.getY() + (second.getY() - first.getY()) * middle);
            assertSame(range, events.get(0).getElement());
        });
    }

    @Test
    public void ofTwoLinesTheOneUnderThePointerIsClicked() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXLineSeries lower = new RXLineSeries("lower", 10, 90, 10);
            RXLineSeries upper = new RXLineSeries("upper", 12, 92, 12);
            lower.setSmooth(false);
            upper.setSmooth(false);
            RXCartesianChart chart = chart(lower, upper);
            List<RXChartActionEvent> events = new ArrayList<>();
            chart.setOnAction(events::add);
            for (Node path : ChartTestSupport.parts(chart, ".line")) {
                MoveTo first = (MoveTo) ((Path) path).getElements().get(0);
                LineTo second = (LineTo) ((Path) path).getElements().get(1);
                ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, (first.getX() + second.getX()) / 2.0,
                        (first.getY() + second.getY()) / 2.0);
            }
            assertEquals(List.of(lower, upper), events.stream().map(RXChartActionEvent::getElement).toList());
        });
    }

    /** The areas of a stack hide the bars behind them. Areas that lie over each other do not stand for a series. */
    @Test
    public void theAreasOfAStackCanBeClicked() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXBarSeries bars = new RXBarSeries("bars", 100, 100, 100);
            RXLineSeries lower = stackedLine("lower", 50, 50, 50);
            RXLineSeries upper = stackedLine("upper", 50, 50, 50);
            RXCartesianChart chart = chart(lower, upper, bars);
            List<RXChartActionEvent> events = new ArrayList<>();
            chart.setOnAction(events::add);
            chart.getData().forEach(series -> {
                if (series instanceof RXLineSeries line) {
                    line.setAreaVisible(true);
                }
            });
            ChartTestSupport.layout(chart);
            for (Node area : ChartTestSupport.parts(chart, ".area")) {
                Bounds bounds = area.getBoundsInParent();
                ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, bounds.getCenterX(), bounds.getCenterY());
            }
            assertEquals(List.of(lower, upper), events.stream().map(RXChartActionEvent::getElement).toList());
            assertEquals(List.of(1, 1), events.stream().map(RXChartActionEvent::getIndex).toList());

            events.clear();
            lower.setStackGroup(null);
            chart.getData().setAll(lower);
            ChartTestSupport.layout(chart);
            Bounds bounds = chart.lookup(".area").getBoundsInParent();
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, bounds.getCenterX(), bounds.getCenterY());
            assertNull(events.get(0).getElement());
        });
    }

    /** The later series is in front, and the area of a stack is opaque. */
    @ParameterizedTest
    @CsvSource({"true, HORIZONTAL", "true, VERTICAL", "false, HORIZONTAL", "false, VERTICAL"})
    public void aLineBehindTheAreaOfAStackCannotBeClicked(boolean behind, Orientation orientation) throws Exception {
        PulseTestSupport.runFx(() -> {
            RXLineSeries goal = new RXLineSeries("goal", 20, 20, 20);
            RXLineSeries lower = stackedLine("lower", 80, 80);
            RXLineSeries upper = stackedLine("upper", 40, 40, 40);
            lower.setAreaVisible(true);
            upper.setAreaVisible(true);
            RXCartesianChart chart = behind ? chart(goal, lower, upper) : chart(lower, upper, goal);
            chart.setOrientation(orientation);
            ChartTestSupport.layout(chart);
            List<RXChartActionEvent> events = new ArrayList<>();
            chart.setOnAction(events::add);
            Path path = (Path) ChartTestSupport.parts(chart, ".line").stream()
                    .filter(node -> !((Path) node).getElements().isEmpty()).findFirst().orElseThrow();
            Bounds line = path.getBoundsInParent();
            boolean vertical = orientation == Orientation.VERTICAL;
            // At the first value, between the first two, and where the lower area runs out to its missing one.
            for (double part : new double[] {0.0, 0.3, 0.8, 1.0}) {
                ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED,
                        vertical ? line.getMinX() + 3.0 + (line.getWidth() - 6.0) * part : line.getCenterX(),
                        vertical ? line.getCenterY() : line.getMinY() + 3.0 + (line.getHeight() - 6.0) * part);
            }
            assertEquals(behind ? Arrays.asList(lower, lower, null, upper) : List.of(goal, goal, goal, goal),
                    events.stream().map(RXChartActionEvent::getElement).toList());
            assertEquals(List.of(0, 1, 2, 2), events.stream().map(RXChartActionEvent::getIndex).toList());
        });
    }

    @Test
    public void aSharpPeakIsNotClickedFarAboveIt() throws Exception {
        PulseTestSupport.runFx(() -> {
            List<Number> values = new ArrayList<>(Collections.nCopies(21, 0));
            values.set(10, 60);
            RXLineSeries line = new RXLineSeries("line", values.toArray(Number[]::new));
            line.setSmooth(false);
            RXBarSeries bars = new RXBarSeries("bars", Collections.nCopies(21, 100).toArray(Number[]::new));
            RXCartesianChart chart = chart(bars, line);
            chart.getCategories().clear();
            ChartTestSupport.layout(chart);
            List<RXChartActionEvent> events = new ArrayList<>();
            chart.setOnAction(events::add);
            LineTo peak = (LineTo) line(chart).getElements().get(10);
            for (double above : new double[] {4.0, 12.0, 20.0}) {
                ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, peak.getX(), peak.getY() - above);
            }
            assertEquals(List.of(line, bars, bars), events.stream().map(RXChartActionEvent::getElement).toList());
        });
    }

    /** A stacked line goes on over a missing value as if it were 0, but the series has none there. */
    @Test
    public void aMissingValueOfAStackedLineCannotBeClicked() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXLineSeries series = stackedLine("s", 40, 40);
            series.setSmooth(false);
            RXCartesianChart chart = chart(series);
            List<RXChartActionEvent> events = new ArrayList<>();
            chart.setOnAction(events::add);
            LineTo last = (LineTo) line(chart).getElements().get(2);
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, last.getX(), last.getY());
            series.getValues().add(0);
            ChartTestSupport.layout(chart);
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, last.getX(), last.getY());
            assertEquals(Arrays.asList(null, series), events.stream().map(RXChartActionEvent::getElement).toList());
            assertEquals(List.of(2, 2), events.stream().map(RXChartActionEvent::getIndex).toList());
        });
    }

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

    @Test
    public void anAreaAwayFromZeroEndsAtTheAxis() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXLineSeries series = new RXLineSeries("s", 70, 95, 85);
            series.setAreaVisible(true);
            RXCartesianChart chart = chart(series);
            chart.getValueAxis().setForceZeroInRange(false);
            ChartTestSupport.layout(chart);
            assertTrue(chart.lookup(".area").getBoundsInParent().getMaxY()
                    <= chart.lookup(".axis-line").getBoundsInParent().getMaxY() + 1.0);
        });
    }

    @Test
    public void aMissingValueOfAStackedBarHasNoLabel() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXBarSeries first = new RXBarSeries("a", 80, null, 60);
            RXBarSeries second = new RXBarSeries("b", 20, 30);
            for (RXBarSeries series : List.of(first, second)) {
                series.setStackGroup("one");
                series.setValueLabelsVisible(true);
                series.setValueTextFactory(value -> BigDecimal.valueOf(value.doubleValue()).toPlainString());
            }
            RXCartesianChart chart = chart(first, second);
            assertEquals(List.of("80.0", "60.0", "20.0", "30.0"), ChartTestSupport.texts(chart, ".value-label"));
        });
    }

    @Test
    public void aMissingValueOfAStackedLineHasNoLabel() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXLineSeries low = new RXLineSeries("a", 1, null, 3);
            RXLineSeries high = new RXLineSeries("b", 4, 5, 6);
            for (RXLineSeries series : List.of(low, high)) {
                series.setStackGroup("one");
                series.setValueLabelsVisible(true);
            }
            assertEquals(List.of("1", "3", "4", "5", "6"), ChartTestSupport.texts(chart(low, high), ".value-label"));
        });
    }

    @Test
    public void theLabelsOfALineKeepClearOfTheAxis() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXLineSeries series = new RXLineSeries("s", 32000, 45000, 39000);
            series.setValueLabelsVisible(true);
            RXCartesianChart chart = chart(series);
            double axis = ChartTestSupport.parts(chart, ".tick-label").stream()
                    .mapToDouble(node -> node.getBoundsInParent().getMaxX()).max().orElseThrow();
            for (Node label : ChartTestSupport.parts(chart, ".value-label")) {
                assertTrue(label.getBoundsInParent().getMinX() > axis);
            }
        });
    }

    @Test
    public void aClickOnALineInFrontOfABarMeansTheLine() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXLineSeries line = new RXLineSeries("line", 50, 50, 50);
            RXBarSeries bars = new RXBarSeries("bars", 100, 100, 100);
            RXCartesianChart chart = chart(line, bars);
            List<RXChartActionEvent> events = new ArrayList<>();
            chart.setOnAction(events::add);
            Bounds bar = bars(chart).get(1);
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, bar.getCenterX() + 2.0, bar.getCenterY() + 2.0);
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, bar.getCenterX(), bar.getMinY() + 20.0);
            assertSame(line, events.get(0).getElement());
            assertSame(bars, events.get(1).getElement());
        });
    }

    @Test
    public void aSeriesThatLeavesStartsFromItsPlace() throws Exception {
        RXCartesianChart chart = PulseTestSupport.onFx(() -> {
            RXBarSeries last = new RXBarSeries("c", 3, 3, 3);
            last.setValueLabelsVisible(true);
            RXCartesianChart created = new RXCartesianChart(new RXBarSeries("a", 1, 1, 1), new RXBarSeries("b", 2, 2, 2),
                    last);
            created.setAnimationDuration(Duration.millis(200.0));
            return created;
        });
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(chart)));
        try {
            PulseTestSupport.waitPulses(600L);
            PulseTestSupport.runFx(() -> {
                List<Double> places = bars(chart).stream().map(Bounds::getMinX).sorted().toList();
                int labels = ChartTestSupport.parts(chart, ".value-label").size();
                assertEquals(3, labels);
                chart.setAnimationDuration(Duration.seconds(5.0));
                Bounds second = bars(chart).get(3);
                chart.getData().remove(0);
                ChartTestSupport.layout(chart);
                assertEquals(places, bars(chart).stream().map(Bounds::getMinX).sorted().toList());
                assertEquals(second.getMinX(), chart.lookupAll(".bar-series").stream()
                        .filter(node -> node.getUserData() == chart.getData().get(0)).findFirst().orElseThrow()
                        .lookup(".bar").getBoundsInParent().getMinX(), 0.01);
                assertEquals(labels, ChartTestSupport.parts(chart, ".value-label").size(), "labels do not blink");
            });
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    @Test
    public void aMovingWindowCanBeEmptiedAndFilledAgain() throws Exception {
        RXBarSeries series = PulseTestSupport.onFx(() -> new RXBarSeries("s", 1, 2, 3, 4));
        RXCartesianChart chart = PulseTestSupport.onFx(() -> {
            RXCartesianChart created = new RXCartesianChart(series);
            created.getCategories().setAll("a", "b", "c", "d");
            created.setAnimationDuration(Duration.millis(50.0));
            return created;
        });
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(chart)));
        try {
            PulseTestSupport.waitPulses(400L);
            PulseTestSupport.runFx(() -> {
                chart.setAnimationDuration(Duration.seconds(5.0));
                chart.getCategories().remove(0);
                chart.getCategories().add("e");
                series.getValues().setAll(2, 3, 4, 5);
                ChartTestSupport.layout(chart);
                chart.getCategories().clear();
                series.getValues().clear();
                ChartTestSupport.layout(chart);
                chart.getCategories().setAll("x", "y");
                series.getValues().setAll(8, 9);
                ChartTestSupport.layout(chart);
                assertEquals(List.of("x", "y"), ChartTestSupport.texts(chart, ".category-label"));
            });
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    /** Verifies the direction mark without which a text from right to left ends with the sign. */
    @Test
    public void signsStayInFrontOfTheirNumbersFromRightToLeft() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXBarSeries balance = new RXBarSeries("Balance", 20, -40);
            balance.setValueLabelsVisible(true);
            RXCartesianChart chart = ChartTestSupport.place(new RXCartesianChart(balance), 400.0, 300.0);
            assertTrue(ChartTestSupport.texts(chart, ".value-label").contains("-40"));
            assertTrue(ChartTestSupport.texts(chart, ".tick-label").contains("-20"));
            chart.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            ChartTestSupport.layout(chart);
            assertEquals(List.of("20", "\u200E-40"), ChartTestSupport.texts(chart, ".value-label"));
            assertTrue(ChartTestSupport.texts(chart, ".tick-label").contains("\u200E-20"));
        });
    }

    /** Verifies that the room for labels lies above a line whose values are all negative. */
    @Test
    public void labelsOfNegativeLinesHaveTheirRoomAboveThePoints() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXLineSeries line = new RXLineSeries("Night", -12, -10, -15, -20, -14, -11, -13);
            RXCartesianChart chart = new RXCartesianChart(line);
            chart.getValueAxis().setForceZeroInRange(false);
            ChartTestSupport.place(chart, 330.0, 260.0);
            double bottom = lowestGridLine(chart);
            line.setValueLabelsVisible(true);
            ChartTestSupport.layout(chart);
            assertEquals(bottom, lowestGridLine(chart), 0.5);
            assertEquals(List.of("-12", "-10", "-15", "-20", "-14", "-11", "-13"),
                    ChartTestSupport.texts(chart, ".value-label"));
        });
    }

    private static double lowestGridLine(RXCartesianChart chart) {
        return ChartTestSupport.parts(chart, ".grid-line").stream()
                .mapToDouble(line -> line.getBoundsInParent().getMaxY()).max().orElseThrow();
    }
}
