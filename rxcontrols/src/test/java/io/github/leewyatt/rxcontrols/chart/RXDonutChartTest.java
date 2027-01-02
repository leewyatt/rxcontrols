package io.github.leewyatt.rxcontrols.chart;

import io.github.leewyatt.rxcontrols.PulseTestSupport;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Path;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the slices of {@link RXDonutChart} and what stands in its hole. */
public class RXDonutChartTest {

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    private static List<Path> slices(RXDonutChart chart) {
        return ChartTestSupport.parts(chart, ".slice").stream().map(Path.class::cast)
                .filter(path -> !path.getElements().isEmpty()).toList();
    }

    @Test
    public void onlyPositiveValuesHaveASlice() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXDonutChart chart = ChartTestSupport.place(new RXDonutChart(new RXChartItem("a", 3.0),
                    new RXChartItem("zero", 0.0), new RXChartItem("negative", -5.0),
                    new RXChartItem("NaN", Double.NaN), new RXChartItem("b", 1.0)), 400.0, 300.0);
            assertEquals(2, slices(chart).size());
            assertEquals(List.of("4"), ChartTestSupport.texts(chart, ".total > .value"));
            assertTrue(ChartTestSupport.parts(chart, ".track").isEmpty());
        });
    }

    @Test
    public void withoutASliceTheRingIsEmpty() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXDonutChart chart = ChartTestSupport.place(new RXDonutChart(new RXChartItem("a", 3.0)), 400.0, 300.0);
            chart.getData().get(0).setVisible(false);
            ChartTestSupport.layout(chart);
            assertTrue(slices(chart).isEmpty());
            assertEquals(1, ChartTestSupport.parts(chart, ".track").size());
        });
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    public void theEntranceWaitsForTheFirstValue(boolean rose) throws Exception {
        RXDonutChart chart = PulseTestSupport.onFx(() -> rose ? new RXRoseChart() : new RXDonutChart());
        PulseTestSupport.runFx(() -> chart.getData().addAll(new RXChartItem("a", 0.0), new RXChartItem("b", 0.0)));
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(chart)));
        try {
            PulseTestSupport.waitPulses(1000L);
            PulseTestSupport.runFx(() -> {
                chart.setAnimationDuration(Duration.seconds(5.0));
                chart.getData().forEach(item -> item.setValue(10.0));
            });
            PulseTestSupport.waitPulses(700L);
            PulseTestSupport.runFx(() -> {
                // Petals open one after another, the slices of a ring together along its track.
                assertEquals(rose ? 1 : 2, slices(chart).size());
                double track = chart.lookup(".track").getOpacity();
                assertTrue(rose ? track > 0.0 && track < 1.0 : track == 1.0, "the petals need no track: " + track);
            });
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    @Test
    public void aSingleSliceIsAClosedRing() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXDonutChart chart = ChartTestSupport.place(new RXDonutChart(new RXChartItem("a", 3.0)), 400.0, 300.0);
            Bounds bounds = slices(chart).get(0).getBoundsInParent();
            assertEquals(bounds.getWidth(), bounds.getHeight(), 0.5);
        });
    }

    @Test
    public void slicesStartAtTheAngleAndFollowTheDirection() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXDonutChart chart = ChartTestSupport.place(new RXDonutChart(new RXChartItem("a", 1.0),
                    new RXChartItem("b", 3.0)), 400.0, 300.0);
            double center = chart.lookup(".plot").getLayoutBounds().getWidth() / 2.0;
            assertTrue(slices(chart).get(0).getBoundsInParent().getMinX() >= center, "clockwise from the top");
            chart.setClockwise(false);
            ChartTestSupport.layout(chart);
            assertTrue(slices(chart).get(0).getBoundsInParent().getMaxX() <= center);
            chart.setStartAngle(0.0);
            ChartTestSupport.layout(chart);
            assertTrue(slices(chart).get(0).getBoundsInParent().getMinX() >= center);
        });
    }

    @Test
    public void gapsAndCornersStayInsideTheRing() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXDonutChart chart = new RXDonutChart();
            for (double value : new double[] {0.001, 50.0, 0.5, 300.0, 2.0}) {
                chart.getData().add(new RXChartItem("", value));
            }
            chart.setSliceRadius(30.0);
            chart.setSliceGap(40.0);
            for (double ratio : new double[] {0.0, 0.3, 0.9, 7.0}) {
                chart.setHoleRatio(ratio);
                ChartTestSupport.place(chart, 400.0, 300.0);
                Bounds ring = chart.lookup(".track").getBoundsInParent();
                for (Path slice : slices(chart)) {
                    Bounds bounds = slice.getBoundsInParent();
                    assertTrue(Double.isFinite(bounds.getWidth()) && bounds.getWidth() > 0.0);
                    assertTrue(ring.getMinX() - 1.0 <= bounds.getMinX() && bounds.getMaxX() <= ring.getMaxX() + 1.0
                            && ring.getMinY() - 1.0 <= bounds.getMinY() && bounds.getMaxY() <= ring.getMaxY() + 1.0,
                            "hole ratio " + ratio + ": " + bounds + " in " + ring);
                }
            }
        });
    }

    @Test
    public void aPieWithATinySliceStaysInsideItsCircle() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXDonutChart chart = new RXDonutChart(new RXChartItem("most", 995.0), new RXChartItem("rest", 5.0));
            chart.setHoleRatio(0.0);
            ChartTestSupport.place(chart, 400.0, 300.0);
            Bounds circle = chart.lookup(".track").getBoundsInParent();
            assertEquals(circle.getWidth(), slices(chart).get(0).getBoundsInParent().getWidth(), 2.0);
        });
    }

    @Test
    public void theHoleShowsTheSumOrTheCenterContent() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXDonutChart chart = ChartTestSupport.place(new RXDonutChart(new RXChartItem("a", 1234.5)), 400.0, 300.0);
            chart.setTotalText("Visits");
            ChartTestSupport.layout(chart);
            assertEquals(List.of("1,234.5"), ChartTestSupport.texts(chart, ".total > .value"));
            assertEquals(List.of("Visits"), ChartTestSupport.texts(chart, ".total > .caption"));

            Region content = new Region();
            content.setPrefSize(40.0, 20.0);
            chart.setCenterContent(content);
            ChartTestSupport.layout(chart);
            Node plot = chart.lookup(".plot");
            assertTrue(ChartTestSupport.parts(chart, ".total").isEmpty());
            assertEquals(plot.getLayoutBounds().getWidth() / 2.0, content.getBoundsInParent().getCenterX(), 0.01);
            assertEquals(plot.getLayoutBounds().getHeight() / 2.0, content.getBoundsInParent().getCenterY(), 0.01);

            chart.setCenterContent(null);
            chart.setTotalVisible(false);
            ChartTestSupport.layout(chart);
            assertFalse(content.getParent() != null, "the chart lets go of the node");
            assertTrue(ChartTestSupport.parts(chart, ".total").isEmpty());
        });
    }

    @Test
    public void theTrackLeavesTheHoleOpen() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXDonutChart chart = ChartTestSupport.place(new RXDonutChart(new RXChartItem("a", 1.0)), 400.0, 300.0);
            Node track = chart.lookup(".plot .track");
            Bounds bounds = track.getBoundsInLocal();
            assertFalse(track.contains(bounds.getCenterX(), bounds.getCenterY()));
            assertTrue(track.contains(bounds.getMinX() + 4.0, bounds.getCenterY()));
        });
    }
}
