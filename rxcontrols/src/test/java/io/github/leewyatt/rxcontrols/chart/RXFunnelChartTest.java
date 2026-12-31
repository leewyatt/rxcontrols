package io.github.leewyatt.rxcontrols.chart;

import io.github.leewyatt.rxcontrols.PulseTestSupport;
import io.github.leewyatt.rxcontrols.event.RXChartActionEvent;
import javafx.geometry.Bounds;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Verifies the places and widths of the stages of a funnel, their labels, rates and tooltips. */
public class RXFunnelChartTest {

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    /** A chart without round corners, which would cut off the outermost points. */
    private static RXFunnelChart chart(double... values) {
        RXFunnelChart chart = new RXFunnelChart();
        chart.setStageRadius(0.0);
        for (int i = 0; i < values.length; i++) {
            chart.getData().add(new RXChartItem("s" + i, values[i]));
        }
        return ChartTestSupport.place(chart, 500.0, 400.0);
    }

    private static List<Bounds> shapes(RXFunnelChart chart) {
        return ChartTestSupport.parts(chart, ".stage > .shape").stream().map(Node::getBoundsInParent).toList();
    }

    private static List<String> rates(RXFunnelChart chart) {
        return ChartTestSupport.texts(chart, ".conversion");
    }

    @Test
    public void stagesKeepTheOrderOfTheDataAndAreAsWideAsTheirValues() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXFunnelChart chart = chart(50, 100, 25);
            chart.setStageGap(10.0);
            ChartTestSupport.layout(chart);
            List<Bounds> shapes = shapes(chart);
            double full = shapes.get(1).getWidth();
            assertEquals(full / 2.0, shapes.get(0).getWidth(), 0.5);
            assertEquals(full / 4.0, shapes.get(2).getWidth(), 0.5);
            for (int i = 1; i < 3; i++) {
                assertEquals(shapes.get(0).getHeight(), shapes.get(i).getHeight(), 0.01);
                assertEquals(shapes.get(0).getCenterX(), shapes.get(i).getCenterX(), 0.01);
                assertEquals(10.0, shapes.get(i).getMinY() - shapes.get(i - 1).getMaxY(), 0.01);
            }
        });
    }

    @Test
    public void theRatesCompareEachStageWithTheVisibleOneBefore() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXFunnelChart chart = chart(200, 100, 150, 30);
            assertEquals(List.of("50%", "150%", "20%"), rates(chart));
            chart.getData().get(2).setVisible(false);
            ChartTestSupport.layout(chart);
            assertEquals(List.of("50%", "30%"), rates(chart));
            assertEquals(List.of("s0", "s1", "s3"), ChartTestSupport.texts(chart, ".stage > .name"));
            chart.setConversionsVisible(false);
            ChartTestSupport.layout(chart);
            assertTrue(rates(chart).isEmpty());
        });
    }

    @Test
    public void aStageWithoutAValueKeepsItsPlace() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXFunnelChart chart = chart(100, 0, Double.NaN, 40);
            assertEquals(2, shapes(chart).size());
            assertEquals(4, ChartTestSupport.parts(chart, ".stage > .name").size());
            assertEquals(List.of("0%"), rates(chart), "nothing can be a part of an empty stage");
        });
    }

    @Test
    public void theTooltipComparesWithTheStageBeforeAndTheFirst() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXFunnelChart chart = chart(200, 100, 50);
            chart.setOfPreviousText("before");
            chart.setOfFirstText("start");
            List<Bounds> shapes = shapes(chart);
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_MOVED, 1.0, shapes.get(2).getCenterY());
            assertEquals(List.of("s2", "before", "start"), ChartTestSupport.texts(chart, ".chart-tooltip .name"));
            assertEquals(List.of("50", "50%", "25%"), ChartTestSupport.texts(chart, ".chart-tooltip .value"));
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_MOVED, 1.0, shapes.get(0).getCenterY());
            assertEquals(List.of("200"), ChartTestSupport.texts(chart, ".chart-tooltip .value"));
        });
    }

    @Test
    public void aClickAnywhereInItsRowMeansTheStage() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXFunnelChart chart = chart(200, 0, 50);
            List<RXChartActionEvent> events = new ArrayList<>();
            chart.setOnAction(events::add);
            double height = chart.lookup(".plot").getLayoutBounds().getHeight();
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, 2.0, height / 2.0);
            assertSame(chart.getData().get(1), events.get(0).getElement());
        });
    }

    @Test
    public void horizontalStagesFollowEachOtherToTheRight() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXFunnelChart chart = chart(100, 50);
            chart.setOrientation(Orientation.HORIZONTAL);
            ChartTestSupport.layout(chart);
            List<Bounds> shapes = shapes(chart);
            assertTrue(shapes.get(1).getMinX() > shapes.get(0).getMaxX());
            assertEquals(shapes.get(0).getHeight() / 2.0, shapes.get(1).getHeight(), 0.5);
            Bounds name = ChartTestSupport.parts(chart, ".stage > .name").get(1).getBoundsInParent();
            assertEquals(shapes.get(1).getCenterX(), name.getCenterX(), 1.0);
            assertTrue(name.getMaxY() <= shapes.get(0).getMinY());
        });
    }

    @Test
    public void labelsAndRatesGiveWayInASmallChart() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXFunnelChart chart = chart(100, 80, 60, 40, 20);
            chart.setPrefSize(90.0, 60.0);
            chart.setMaxSize(90.0, 60.0);
            chart.setMinSize(90.0, 60.0);
            ChartTestSupport.layout(chart);
            assertTrue(ChartTestSupport.parts(chart, ".stage > .name").isEmpty());
            assertTrue(rates(chart).isEmpty());
            Bounds plot = chart.lookup(".plot").getLayoutBounds();
            assertEquals(plot.getWidth(), shapes(chart).get(0).getWidth(), 0.5);
        });
    }

    @Test
    public void theOthersCloseTheGapOfAStageThatLeaves() throws Exception {
        RXFunnelChart chart = PulseTestSupport.onFx(() -> new RXFunnelChart(new RXChartItem("a", 100),
                new RXChartItem("b", 60), new RXChartItem("c", 30)));
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(chart)));
        try {
            PulseTestSupport.waitPulses(1000L);
            List<Bounds> before = PulseTestSupport.onFx(() -> {
                List<Bounds> shapes = shapes(chart);
                chart.setAnimationDuration(Duration.millis(800.0));
                chart.getData().remove(1);
                return shapes;
            });
            PulseTestSupport.waitPulses(150L);
            PulseTestSupport.runFx(() -> {
                List<Bounds> moving = shapes(chart);
                assertEquals(3, moving.size());
                assertTrue(moving.get(1).getHeight() < before.get(1).getHeight());
                // The rate that is left has a narrower text, so all stages get a little more room.
                assertEquals(before.get(1).getWidth(), moving.get(1).getWidth(), 2.0);
            });
            PulseTestSupport.waitPulses(1000L);
            PulseTestSupport.runFx(() -> {
                assertEquals(2, shapes(chart).size());
                assertEquals(List.of("30%"), rates(chart));
                assertFalse(chart.lookupAll(".stage").size() > 2);
            });
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }
}
