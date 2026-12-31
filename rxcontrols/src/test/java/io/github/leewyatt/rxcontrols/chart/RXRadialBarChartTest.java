package io.github.leewyatt.rxcontrols.chart;

import io.github.leewyatt.rxcontrols.PulseTestSupport;
import javafx.scene.Node;
import javafx.scene.shape.Arc;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the bars and labels of {@link RXRadialBarChart}. */
public class RXRadialBarChartTest {

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    private static List<Arc> arcs(RXRadialBarChart chart, String part) {
        return ChartTestSupport.parts(chart, ".bar > ." + part).stream().map(Arc.class::cast).toList();
    }

    private static RXRadialBarChart chart(double... values) {
        RXRadialBarChart chart = new RXRadialBarChart();
        for (double value : values) {
            chart.getData().add(new RXChartItem("bar " + value, value));
        }
        return ChartTestSupport.place(chart, 400.0, 300.0);
    }

    @Test
    public void barsAreAsLongAsTheirShareOfTheMaximum() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXRadialBarChart chart = chart(50.0, 130.0, -4.0);
            assertEquals(List.of(-135.0, -270.0), arcs(chart, "arc").stream().map(Arc::getLength).toList());
            assertEquals(3, arcs(chart, "track").size());
            chart.setMaxValue(200.0);
            chart.setSweepAngle(360.0);
            ChartTestSupport.layout(chart);
            assertEquals(-90.0, arcs(chart, "arc").get(0).getLength(), 1e-9);
        });
    }

    @Test
    public void withoutAMaximumTheLongestBarIsNearlyFull() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXRadialBarChart chart = chart(65.0, 130.0);
            chart.setMaxValue(0.0);
            ChartTestSupport.layout(chart);
            List<Double> lengths = arcs(chart, "arc").stream().map(Arc::getLength).toList();
            assertTrue(lengths.get(1) <= -0.8 * 270.0 && lengths.get(1) >= -270.0, "" + lengths);
            assertEquals(lengths.get(1) / 2.0, lengths.get(0), 1e-9);
        });
    }

    @Test
    public void manyBarsGetThinnerInsteadOfLeavingTheRing() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXRadialBarChart chart = chart(new double[15]);
            List<Arc> tracks = arcs(chart, "track");
            double innermost = tracks.get(14).getRadiusX() - tracks.get(14).getStrokeWidth() / 2.0;
            assertTrue(innermost > 0.0);
            for (int i = 1; i < tracks.size(); i++) {
                assertTrue(tracks.get(i - 1).getRadiusX() - tracks.get(i).getRadiusX()
                        > tracks.get(i).getStrokeWidth());
            }
        });
    }

    @Test
    public void aHiddenItemGivesItsPlaceAway() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXRadialBarChart chart = chart(10.0, 20.0);
            double outer = arcs(chart, "track").get(0).getRadiusX();
            chart.getData().get(0).setVisible(false);
            ChartTestSupport.layout(chart);
            assertEquals(1, arcs(chart, "track").size());
            assertEquals(outer, arcs(chart, "track").get(0).getRadiusX(), 1e-9);
        });
    }

    @Test
    public void labelsStandInFrontOfTheBarsWhileThereIsRoom() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXRadialBarChart chart = chart(50.0, 60.0);
            chart.setValueTextFactory(value -> value.intValue() + "%");
            ChartTestSupport.layout(chart);
            assertEquals(List.of("50%", "60%"), ChartTestSupport.texts(chart, ".bar > .value"));
            double center = chart.lookup(".plot").getLayoutBounds().getWidth() / 2.0;
            for (Node label : ChartTestSupport.parts(chart, ".bar > .label")) {
                assertTrue(label.getBoundsInParent().getMaxX() < center);
            }
            chart.setSweepAngle(300.0);
            ChartTestSupport.layout(chart);
            assertTrue(ChartTestSupport.parts(chart, ".bar > .label").isEmpty());
            assertFalse(chart.isLegendVisible());
        });
    }

    @Test
    public void labelsOfNarrowBarsAreLeftOut() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXRadialBarChart chart = chart(50, 51, 52, 53, 54, 55, 56, 57, 58, 59);
            ChartTestSupport.place(chart, 320.0, 240.0);
            assertTrue(ChartTestSupport.parts(chart, ".bar > .label").isEmpty());
            ChartTestSupport.place(chart, 900.0, 900.0);
            assertEquals(20, ChartTestSupport.parts(chart, ".bar > .label").size());
        });
    }
}
