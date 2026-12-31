package io.github.leewyatt.rxcontrols.chart;

import io.github.leewyatt.rxcontrols.PulseTestSupport;
import javafx.geometry.Bounds;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Verifies where the bars of a waterfall start and end, its totals, colors, texts and connectors. */
public class RXWaterfallSeriesTest {

    private static final Color UP = Color.GREEN;
    private static final Color DOWN = Color.RED;
    private static final Color TOTAL = Color.BLUE;

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    private static RXWaterfallSeries series(Number... values) {
        RXWaterfallSeries series = new RXWaterfallSeries("Cash", values);
        series.setIncreaseColor(UP);
        series.setDecreaseColor(DOWN);
        series.setColor(TOTAL);
        return series;
    }

    /** A chart whose axis goes from 0 to 100. */
    private static RXCartesianChart chart(RXWaterfallSeries series) {
        RXCartesianChart chart = new RXCartesianChart(series);
        chart.getValueAxis().setAutoRanging(false);
        chart.getValueAxis().setLowerBound(0.0);
        chart.getValueAxis().setUpperBound(100.0);
        return ChartTestSupport.place(chart, 500.0, 300.0);
    }

    private static List<Node> bars(RXCartesianChart chart) {
        return ChartTestSupport.parts(chart, ".waterfall-series .bar");
    }

    private static Color color(Node bar) {
        return (Color) ((Region) bar).getBackground().getFills().get(0).getFill();
    }

    /** The values a bar reaches from and to, read from its place between a bar from 0 to 100. */
    private static List<Long> span(Node bar, Bounds full) {
        Bounds box = bar.getBoundsInParent();
        return List.of(Math.round((full.getMaxY() - box.getMaxY()) / full.getHeight() * 100.0),
                Math.round((full.getMaxY() - box.getMinY()) / full.getHeight() * 100.0));
    }

    @Test
    public void everyBarStartsWhereTheOneBeforeItEnded() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXCartesianChart chart = chart(series(100, -60, 25, -15));
            List<Node> bars = bars(chart);
            Bounds full = bars.get(0).getBoundsInParent();
            assertEquals(List.of(List.of(0L, 100L), List.of(40L, 100L), List.of(40L, 65L), List.of(50L, 65L)),
                    bars.stream().map(bar -> span(bar, full)).toList());
            assertEquals(List.of(UP, DOWN, UP, DOWN), bars.stream().map(RXWaterfallSeriesTest::color).toList());
        });
    }

    @Test
    public void aTotalWithoutAValueShowsTheSumAndOneWithAValueSetsIt() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXWaterfallSeries series = series(100, -60, null, 80, -20);
            series.getTotalIndices().addAll(List.of(0, 2, 3));
            RXCartesianChart chart = chart(series);
            List<Node> bars = bars(chart);
            Bounds full = bars.get(0).getBoundsInParent();
            assertEquals(List.of(List.of(0L, 100L), List.of(40L, 100L), List.of(0L, 40L), List.of(0L, 80L),
                    List.of(60L, 80L)), bars.stream().map(bar -> span(bar, full)).toList());
            assertEquals(List.of(TOTAL, DOWN, TOTAL, TOTAL, DOWN),
                    bars.stream().map(RXWaterfallSeriesTest::color).toList());

            series.getTotalIndices().remove(3);
            ChartTestSupport.layout(chart);
            assertEquals(UP, color(bars(chart).get(3)), "80 is a change again");
        });
    }

    @Test
    public void aMissingValueLeavesAGapAndTheConnectorCrossesIt() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXWaterfallSeries series = series(50, null, 20);
            RXCartesianChart chart = chart(series);
            List<Node> bars = bars(chart);
            assertEquals(2, bars.size());
            assertEquals(bars.get(0).getBoundsInParent().getMinY(), bars.get(1).getBoundsInParent().getMaxY(), 1.0);
            Path connectors = (Path) chart.lookup(".connectors");
            assertEquals(2, connectors.getElements().size());
            MoveTo from = (MoveTo) connectors.getElements().get(0);
            LineTo to = (LineTo) connectors.getElements().get(1);
            assertEquals(bars.get(0).getBoundsInParent().getMaxX(), from.getX(), 1.0);
            assertEquals(bars.get(1).getBoundsInParent().getMinX(), to.getX(), 1.0);
            assertEquals(from.getY(), to.getY());

            series.setConnectorsVisible(false);
            ChartTestSupport.layout(chart);
            assertFalse(connectors.isVisible());
        });
    }

    @Test
    public void labelsShowTheChangeWithItsSignAndTotalsTheTotal() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXWaterfallSeries series = series(60, -25, 30, 0, null);
            series.getTotalIndices().add(4);
            series.setValueLabelsVisible(true);
            RXCartesianChart chart = chart(series);
            assertEquals(List.of("+60", "-25", "+30", "0", "65"), ChartTestSupport.texts(chart, ".value-label"));
            List<Node> bars = bars(chart);
            List<Node> labels = ChartTestSupport.parts(chart, ".value-label");
            assertTrue(labels.get(0).getBoundsInParent().getMaxY() <= bars.get(0).getBoundsInParent().getMinY());
            assertTrue(labels.get(1).getBoundsInParent().getMinY() >= bars.get(1).getBoundsInParent().getMaxY());
        });
    }

    @Test
    public void theTooltipShowsTheChangeAndTheTotalAfterIt() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXWaterfallSeries series = series(60, -25, null);
            series.getTotalIndices().add(2);
            series.setTotalText("Balance");
            RXCartesianChart chart = chart(series);
            List<List<String>> texts = new ArrayList<>();
            for (Node bar : bars(chart)) {
                Bounds box = bar.getBoundsInParent();
                ChartTestSupport.mouse(chart, MouseEvent.MOUSE_MOVED, box.getCenterX(), box.getCenterY());
                ChartTestSupport.layout(chart);
                List<String> row = new ArrayList<>(ChartTestSupport.texts(chart, ".chart-tooltip .name"));
                row.addAll(ChartTestSupport.texts(chart, ".chart-tooltip .value"));
                texts.add(row);
            }
            assertEquals(List.of(List.of("Cash", "Balance", "+60", "60"), List.of("Cash", "Balance", "-25", "35"),
                    List.of("Cash", "35")), texts);
        });
    }

    @Test
    public void horizontalBarsGrowToTheRight() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXCartesianChart chart = new RXCartesianChart(series(80, -30));
            chart.setOrientation(Orientation.HORIZONTAL);
            ChartTestSupport.place(chart, 500.0, 300.0);
            Bounds first = bars(chart).get(0).getBoundsInParent();
            Bounds second = bars(chart).get(1).getBoundsInParent();
            assertTrue(second.getMinY() > first.getMaxY());
            assertEquals(first.getMaxX(), second.getMaxX(), 1.0);
            assertEquals(first.getWidth() * 3.0 / 8.0, second.getWidth(), 1.0);
        });
    }

    @Test
    public void theAxisHoldsTheWholeWayOfTheTotal() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXCartesianChart chart = ChartTestSupport.place(new RXCartesianChart(series(40, 50, -130)), 500.0, 300.0);
            Bounds plot = chart.lookup(".plot").getLayoutBounds();
            for (Node bar : bars(chart)) {
                Bounds box = bar.getBoundsInParent();
                assertTrue(box.getMinY() >= plot.getMinY() && box.getMaxY() <= plot.getMaxY());
            }
            List<String> ticks = ChartTestSupport.texts(chart, ".tick-label");
            assertTrue(ticks.contains("-50") && ticks.contains("100"), ticks::toString);
        });
    }
}
