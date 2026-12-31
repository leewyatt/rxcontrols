package io.github.leewyatt.rxcontrols.chart;

import io.github.leewyatt.rxcontrols.PulseTestSupport;
import io.github.leewyatt.rxcontrols.event.RXChartActionEvent;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.CssMetaData;
import javafx.geometry.Bounds;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.chart.Chart;
import javafx.scene.image.WritableImage;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Path;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests what all charts have in common, on a donut chart: following the data, the legend, the
 * colors, the tooltip, the action event and the transitions.
 */
public class RXChartTest {

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    private static RXDonutChart chart(double... values) {
        RXDonutChart chart = new RXDonutChart();
        for (int i = 0; i < values.length; i++) {
            chart.getData().add(new RXChartItem("item " + i, values[i]));
        }
        return ChartTestSupport.place(chart, 400.0, 300.0);
    }

    private static String total(RXChart<?> chart) {
        return ChartTestSupport.texts(chart, ".total > .value").get(0);
    }

    // ==================== Data ====================

    @Test
    public void followsItsDataWithTheNextLayout() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXDonutChart chart = chart(10.0, 20.0);
            assertEquals("30", total(chart));
            chart.getData().get(0).setValue(40.0);
            chart.getData().add(new RXChartItem("new", 5.0));
            ChartTestSupport.layout(chart);
            assertEquals("65", total(chart));
            chart.getData().get(2).setValue(6.0);
            chart.getData().remove(1);
            ChartTestSupport.layout(chart);
            assertEquals("46", total(chart));
        });
    }

    @Test
    public void followsOnlyTheCurrentList() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXDonutChart chart = chart(10.0);
            RXChartItem former = chart.getData().get(0);
            chart.setData(FXCollections.observableArrayList(new RXChartItem("other", 7.0)));
            ChartTestSupport.layout(chart);
            assertEquals("7", total(chart));
            former.setValue(99.0);
            assertFalse(chart.isNeedsLayout(), "a former item is not watched any more");
            chart.setData(null);
            ChartTestSupport.layout(chart);
            assertTrue(ChartTestSupport.parts(chart, ".legend > .item").isEmpty());
        });
    }

    @Test
    public void itemsCanBeBound() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXDonutChart chart = chart(10.0, 1.0);
            chart.getData().get(1).valueProperty().bind(chart.getData().get(0).valueProperty().multiply(2.0));
            ChartTestSupport.layout(chart);
            assertEquals("30", total(chart));
            chart.getData().get(0).setValue(20.0);
            ChartTestSupport.layout(chart);
            assertEquals("60", total(chart));
        });
    }

    @Test
    public void theDataDoesNotKeepTheChart() throws Exception {
        RXChartItem item = new RXChartItem("kept", 1.0);
        WeakReference<RXDonutChart> reference = PulseTestSupport.onFx(() ->
                new WeakReference<>(ChartTestSupport.place(new RXDonutChart(item), 300.0, 200.0)));
        for (int i = 0; i < 50 && reference.get() != null; i++) {
            System.gc();
            Thread.sleep(20L);
        }
        assertNull(reference.get());
    }

    // ==================== Legend ====================

    @Test
    public void aClickOnTheLegendSwitchesTheItem() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXDonutChart chart = chart(10.0, 20.0);
            Node entry = ChartTestSupport.parts(chart, ".legend > .item").get(0);
            ChartTestSupport.click(entry);
            assertFalse(chart.getData().get(0).isVisible());
            ChartTestSupport.layout(chart);
            assertEquals("20", total(chart));
            ChartTestSupport.click(entry);
            assertTrue(chart.getData().get(0).isVisible());

            chart.setLegendToggleEnabled(false);
            ChartTestSupport.click(entry);
            assertTrue(chart.getData().get(0).isVisible());

            chart.setLegendToggleEnabled(true);
            chart.getData().get(0).visibleProperty().bind(chart.getData().get(1).visibleProperty());
            ChartTestSupport.click(entry);
            assertTrue(chart.getData().get(0).isVisible(), "a bound item is left alone");
        });
    }

    @Test
    public void theLegendWrapsInsteadOfLeavingTheChart() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXDonutChart chart = new RXDonutChart();
            for (int i = 0; i < 12; i++) {
                chart.getData().add(new RXChartItem("a rather long name " + i, 1.0));
            }
            ChartTestSupport.place(chart, 420.0, 500.0);
            List<Node> entries = ChartTestSupport.parts(chart, ".legend > .item");
            Node legend = chart.lookup(".legend");
            assertEquals(12, entries.size());
            assertTrue(entries.stream()
                    .allMatch(entry -> legend.getLayoutBounds().contains(entry.getBoundsInParent())));
        });
    }

    @Test
    public void aLegendAtTheSideStaysInsideTheChart() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXDonutChart chart = new RXDonutChart();
            chart.setLegendSide(Side.RIGHT);
            for (int i = 0; i < 20; i++) {
                chart.getData().add(new RXChartItem("item " + i, 1.0));
            }
            ChartTestSupport.place(chart, 500.0, 260.0);
            Node legend = chart.lookup(".legend");
            List<Node> entries = ChartTestSupport.parts(chart, ".legend > .item");
            assertEquals(20, entries.size());
            for (Node entry : entries) {
                assertTrue(legend.getBoundsInParent().getMinY() + entry.getBoundsInParent().getMaxY()
                        <= chart.getHeight(), "below the chart: " + entry);
                assertTrue(legend.getLayoutBounds().contains(entry.getBoundsInParent()));
            }
        });
    }

    @Test
    public void switchingOffTheEntryUnderThePointerEndsItsEmphasis() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXDonutChart chart = chart(1.0, 1.0, 1.0);
            Node entry = ChartTestSupport.parts(chart, ".legend > .item").get(0);
            ChartTestSupport.enter(entry);
            List<Node> slices = new ArrayList<>(chart.lookupAll(".slice"));
            assertTrue(slices.get(1).getOpacity() < 1.0);
            ChartTestSupport.click(entry);
            ChartTestSupport.layout(chart);
            assertEquals(1.0, slices.get(1).getOpacity());
        });
    }

    // ==================== Colors ====================

    @Test
    public void colorsBelongToThePositionAndCanBeSet() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXDonutChart chart = chart(1.0, 1.0, 1.0);
            chart.setStyle("-rx-chart-color-2: red; -rx-chart-color-3: lime;");
            chart.getData().get(2).setColor(Color.BLUE);
            chart.getData().get(0).setVisible(false);
            ChartTestSupport.layout(chart);
            List<Node> slices = new ArrayList<>(chart.lookupAll(".slice"));
            assertEquals(Color.RED, ((Path) slices.get(1)).getFill());
            assertEquals(Color.BLUE, ((Path) slices.get(2)).getFill());
        });
    }

    @Test
    public void metaDataExtendsThatOfTheJavaFXChart() {
        List<String> names = RXDonutChart.getClassCssMetaData().stream().map(CssMetaData::getProperty).toList();
        assertEquals(names.size(), names.stream().distinct().count());
        assertTrue(names.containsAll(Chart.getClassCssMetaData().stream().map(CssMetaData::getProperty).toList()));
        assertTrue(names.containsAll(List.of("-rx-animation-duration", "-rx-tooltip-visible", "-rx-chart-color-1",
                "-rx-chart-color-8", "-rx-chart-track-color", "-fx-start-angle", "-rx-hole-ratio")));
    }

    // ==================== Pointer ====================

    @Test
    public void theTooltipShowsAndHides() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXDonutChart chart = chart(10.0, 30.0);
            chart.setValueTextFactory(value -> value.intValue() + " kg");
            ChartTestSupport.layout(chart);
            Node plot = chart.lookup(".plot");
            double centerX = plot.getLayoutBounds().getWidth() / 2.0;
            double centerY = plot.getLayoutBounds().getHeight() / 2.0;
            double radius = Math.min(centerX, centerY) * 0.85;
            double diagonal = radius * Math.sqrt(0.5);

            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_MOVED, centerX + diagonal, centerY - diagonal);
            assertEquals(List.of("item 0"), ChartTestSupport.texts(chart, ".chart-tooltip .name"));
            assertEquals(List.of("10 kg  (25%)"), ChartTestSupport.texts(chart, ".chart-tooltip .value"));
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_MOVED, centerX, centerY);
            assertTrue(ChartTestSupport.parts(chart, ".chart-tooltip").isEmpty(), "nothing at the hole");

            chart.setTooltipVisible(false);
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_MOVED, centerX + diagonal, centerY - diagonal);
            assertTrue(ChartTestSupport.parts(chart, ".chart-tooltip").isEmpty());
        });
    }

    @Test
    public void theTooltipFollowsTheDataUnderARestingPointer() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXDonutChart chart = chart(10.0, 30.0);
            Node plot = chart.lookup(".plot");
            double centerX = plot.getLayoutBounds().getWidth() / 2.0;
            double bottom = plot.getLayoutBounds().getHeight() * 0.92;
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_MOVED, centerX, bottom);
            assertEquals(List.of("30  (75%)"), ChartTestSupport.texts(chart, ".chart-tooltip .value"));
            chart.getData().get(1).setValue(90.0);
            ChartTestSupport.layout(chart);
            assertEquals(List.of("90  (90%)"), ChartTestSupport.texts(chart, ".chart-tooltip .value"));
            chart.setValueTextFactory(value -> value.intValue() + "%");
            ChartTestSupport.layout(chart);
            assertEquals(List.of("90%"), ChartTestSupport.texts(chart, ".chart-tooltip .value"), "the share once");
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_EXITED, -5.0, bottom);
            chart.getData().get(1).setValue(50.0);
            ChartTestSupport.layout(chart);
            assertTrue(ChartTestSupport.parts(chart, ".chart-tooltip").isEmpty());
        });
    }

    @Test
    public void aLongNameKeepsTheValueInsideTheChart() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXDonutChart chart = chart(10.0);
            chart.getData().get(0).setName("a name as long as a sentence ".repeat(6));
            ChartTestSupport.layout(chart);
            Node plot = chart.lookup(".plot");
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_MOVED, plot.getLayoutBounds().getWidth() / 2.0,
                    plot.getLayoutBounds().getHeight() * 0.92);
            ChartTestSupport.layout(chart);
            Node value = ChartTestSupport.parts(chart, ".chart-tooltip .value").get(0);
            assertTrue(value.localToScene(value.getLayoutBounds()).getMaxX() <= chart.getWidth());
            assertTrue(((Region) value).getWidth() >= ((Region) value).prefWidth(-1.0) - 1.0);
        });
    }

    @Test
    public void aClickOnASliceFiresTheAction() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXDonutChart chart = chart(10.0, 30.0);
            List<RXChartActionEvent> events = new ArrayList<>();
            chart.setOnAction(events::add);
            Node plot = chart.lookup(".plot");
            double centerX = plot.getLayoutBounds().getWidth() / 2.0;
            double centerY = plot.getLayoutBounds().getHeight() / 2.0;
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, centerX, centerY);
            assertTrue(events.isEmpty());
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, centerX, centerY * 1.85);
            assertEquals(1, events.size());
            assertSame(chart.getData().get(1), events.get(0).getElement());
            assertEquals(-1, events.get(0).getIndex());
            assertSame(chart, events.get(0).getSource());
        });
    }

    // ==================== Transitions ====================

    @Test
    public void aShownChartMovesToTheNewStateAndAHiddenOneJumps() throws Exception {
        RXDonutChart chart = PulseTestSupport.onFx(() -> new RXDonutChart(new RXChartItem("a", 100.0)));
        Stage stage = PulseTestSupport.onFx(() -> {
            chart.setAnimationDuration(Duration.millis(600.0));
            return PulseTestSupport.show(new StackPane(chart));
        });
        try {
            PulseTestSupport.waitPulses(200L);
            assertTrue(PulseTestSupport.onFx(() -> Double.parseDouble(total(chart))) < 100.0, "the entrance counts up");
            PulseTestSupport.waitPulses(900L);
            assertEquals("100", PulseTestSupport.onFx(() -> total(chart)));

            PulseTestSupport.runFx(() -> chart.getData().get(0).setValue(200.0));
            PulseTestSupport.waitPulses(150L);
            double middle = PulseTestSupport.onFx(() -> Double.parseDouble(total(chart)));
            assertTrue(middle > 100.0 && middle < 200.0, "on the way: " + middle);
            PulseTestSupport.runFx(() -> chart.getData().get(0).setValue(0.0));
            PulseTestSupport.waitPulses(60L);
            double turned = PulseTestSupport.onFx(() -> Double.parseDouble(total(chart)));
            assertTrue(turned > 0.0 && turned < 200.0, "goes on from there: " + turned);
            PulseTestSupport.waitPulses(900L);
            assertEquals("0", PulseTestSupport.onFx(() -> total(chart)));

            PulseTestSupport.runFx(() -> {
                chart.setAnimated(false);
                chart.getData().get(0).setValue(50.0);
                ChartTestSupport.layout(chart);
                assertEquals("50", total(chart));
            });
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    @Test
    public void unusableDurationsJump() throws Exception {
        for (Duration duration : new Duration[] {null, Duration.ZERO, Duration.millis(-5.0), Duration.UNKNOWN,
                Duration.INDEFINITE}) {
            RXDonutChart chart = PulseTestSupport.onFx(() -> new RXDonutChart(new RXChartItem("a", 100.0)));
            Stage stage = PulseTestSupport.onFx(() -> {
                chart.setAnimationDuration(duration);
                return PulseTestSupport.show(new StackPane(chart));
            });
            try {
                PulseTestSupport.waitPulses(60L);
                assertEquals("100", PulseTestSupport.onFx(() -> total(chart)), "duration " + duration);
            } finally {
                PulseTestSupport.runFx(stage::close);
            }
        }
    }

    @Test
    public void anEntranceAskedForInAHiddenChartWaitsUntilItShows() throws Exception {
        RXDonutChart chart = PulseTestSupport.onFx(() -> new RXDonutChart(new RXChartItem("a", 100.0)));
        Stage stage = PulseTestSupport.onFx(() -> {
            chart.setVisible(false);
            return PulseTestSupport.show(new StackPane(chart));
        });
        try {
            PulseTestSupport.waitPulses(60L);
            PulseTestSupport.runFx(() -> {
                chart.playEntrance();
                chart.setVisible(true);
            });
            PulseTestSupport.waitPulses(150L);
            assertTrue(PulseTestSupport.onFx(() -> Double.parseDouble(total(chart))) < 100.0);
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    @Test
    public void whatLeavesDuringSteadyUpdatesDoesNotPileUp() throws Exception {
        RXDonutChart donut = PulseTestSupport.onFx(() -> new RXDonutChart());
        RXTreemapChart treemap = PulseTestSupport.onFx(() -> new RXTreemapChart());
        RXCartesianChart cartesian = PulseTestSupport.onFx(() -> new RXCartesianChart());
        Stage stage = PulseTestSupport.onFx(() -> {
            for (RXChart<?> chart : List.of(donut, treemap, cartesian)) {
                chart.setAnimationDuration(Duration.millis(300.0));
            }
            return PulseTestSupport.show(new VBox(donut, treemap, cartesian));
        });
        try {
            for (int i = 0; i < 12; i++) {
                double top = 100.0 + 37.0 * i;
                PulseTestSupport.runFx(() -> {
                    donut.getData().setAll(new RXChartItem("a", 1.0), new RXChartItem("b", 2.0));
                    treemap.getData().setAll(new RXChartItem("a", 1.0), new RXChartItem("b", 2.0));
                    cartesian.getData().setAll(new RXBarSeries("a", 1.0, top), new RXBarSeries("b", top, 2.0));
                });
                PulseTestSupport.waitPulses(180L);
            }
            PulseTestSupport.runFx(() -> {
                assertTrue(donut.lookupAll(".slice").size() <= 10, "slices: " + donut.lookupAll(".slice").size());
                assertTrue(treemap.lookupAll(".tile").size() <= 10, "tiles: " + treemap.lookupAll(".tile").size());
                int series = cartesian.lookupAll(".bar-series").size();
                assertTrue(series <= 10, "series: " + series);
            });
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    /** Shows the chart, waits for the end of the entrance and makes the next transitions long. */
    private static Stage showSettled(RXChart<?> chart) throws Exception {
        Stage stage = PulseTestSupport.onFx(() -> {
            chart.setAnimationDuration(Duration.millis(50.0));
            return PulseTestSupport.show(new StackPane(chart));
        });
        PulseTestSupport.waitPulses(400L);
        PulseTestSupport.runFx(() -> chart.setAnimationDuration(Duration.seconds(5.0)));
        return stage;
    }

    /** The name in the tooltip after it had the time to fade in or out, or {@code null} without one. */
    private static String pointedName(RXChart<?> chart) throws Exception {
        PulseTestSupport.waitPulses(250L);
        return PulseTestSupport.onFx(() -> ChartTestSupport.texts(chart, ".chart-tooltip .name").stream()
                .findFirst().orElse(null));
    }

    @Test
    public void aRingUnderThePointerCanRunEmptyAndFillAgain() throws Exception {
        RXDonutChart chart = PulseTestSupport.onFx(() -> new RXDonutChart(new RXChartItem("a", 1.0),
                new RXChartItem("b", 2.0)));
        Stage stage = showSettled(chart);
        try {
            PulseTestSupport.runFx(() -> pointAtTheBottom(chart));
            assertEquals("b", pointedName(chart));
            PulseTestSupport.runFx(() -> {
                chart.getData().forEach(item -> item.setValue(0.0));
                // The pointer may move before the next layout, too.
                pointAtTheBottom(chart);
                ChartTestSupport.layout(chart);
            });
            assertNull(pointedName(chart));
            PulseTestSupport.runFx(() -> {
                chart.getData().get(0).setValue(5.0);
                ChartTestSupport.layout(chart);
                chart.getData().clear();
                ChartTestSupport.layout(chart);
                chart.setAnimated(false);
                chart.getData().setAll(new RXChartItem("c", 7.0));
                ChartTestSupport.layout(chart);
                assertEquals("7", total(chart));
            });
            assertEquals("c", pointedName(chart));
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    /** An application may clear the data and load the new ones in the background. */
    @Test
    public void clearedChartsCloseAndOpenAgain() throws Exception {
        RXChartSeries series = PulseTestSupport.onFx(() -> new RXChartSeries("s", 10, 20, 30));
        List<RXChart<?>> charts = PulseTestSupport.onFx(() -> {
            RXStreamChart stream = new RXStreamChart(series);
            stream.getCategories().setAll("a", "b", "c");
            return List.of(new RXDonutChart(new RXChartItem("a", 10.0), new RXChartItem("b", 20.0)),
                    new RXRoseChart(new RXChartItem("a", 10.0), new RXChartItem("b", 20.0)),
                    new RXChordChart(new RXChartLink("a", "b", 10.0), new RXChartLink("b", "c", 20.0)), stream);
        });
        Stage stage = PulseTestSupport.onFx(() -> {
            charts.forEach(chart -> chart.setMinSize(200.0, 200.0));
            charts.forEach(chart -> chart.setLegendVisible(false));
            return PulseTestSupport.show(new VBox(charts.toArray(Node[]::new)));
        });
        try {
            PulseTestSupport.waitPulses(1000L);
            List<Integer> full = PulseTestSupport.onFx(() -> charts.stream().map(RXChartTest::coloredPixels).toList());
            List<List<Object>> data = PulseTestSupport.onFx(() -> charts.stream()
                    .map(chart -> List.<Object>copyOf(chart.getData())).toList());
            PulseTestSupport.runFx(() -> {
                charts.forEach(chart -> chart.setAnimationDuration(Duration.seconds(8.0)));
                clear(charts, series);
            });
            PulseTestSupport.waitPulses(1000L);
            PulseTestSupport.runFx(() -> assertPartlyDrawn(charts, full, "on the way to nothing"));
            PulseTestSupport.runFx(() -> {
                charts.forEach(chart -> chart.setAnimated(false));
                fill(charts, data, series);
                ChartTestSupport.layout(charts.get(0));
                clear(charts, series);
                ChartTestSupport.layout(charts.get(0));
                charts.forEach(chart -> assertEquals(0, coloredPixels(chart)));
                charts.forEach(chart -> chart.setAnimated(true));
                fill(charts, data, series);
            });
            PulseTestSupport.waitPulses(300L);
            PulseTestSupport.runFx(() -> assertPartlyDrawn(charts, full, "on the way back"));
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    private static void clear(List<RXChart<?>> charts, RXChartSeries series) {
        charts.stream().filter(chart -> !(chart instanceof RXStreamChart)).forEach(chart -> chart.getData().clear());
        series.getValues().clear();
    }

    @SuppressWarnings("unchecked")
    private static void fill(List<RXChart<?>> charts, List<List<Object>> data, RXChartSeries series) {
        for (int i = 0; i < charts.size(); i++) {
            ((ObservableList<Object>) charts.get(i).getData()).setAll(data.get(i));
        }
        series.getValues().setAll(10, 20, 30);
    }

    private static void assertPartlyDrawn(List<RXChart<?>> charts, List<Integer> full, String when) {
        for (int i = 0; i < charts.size(); i++) {
            double part = (double) coloredPixels(charts.get(i)) / full.get(i);
            assertTrue(part > 0.0 && part < 0.9, charts.get(i).getClass().getSimpleName() + " " + when + ": " + part);
        }
    }

    private static int coloredPixels(RXChart<?> chart) {
        WritableImage picture = chart.lookup(".plot").snapshot(null, null);
        int count = 0;
        for (int x = 0; x < picture.getWidth(); x++) {
            for (int y = 0; y < picture.getHeight(); y++) {
                count += picture.getPixelReader().getColor(x, y).getSaturation() > 0.1 ? 1 : 0;
            }
        }
        return count;
    }

    private static void pointAtTheBottom(RXDonutChart chart) {
        Bounds plot = chart.lookup(".plot").getLayoutBounds();
        double diameter = Math.min(plot.getWidth(), plot.getHeight());
        ChartTestSupport.mouse(chart, MouseEvent.MOUSE_MOVED, plot.getWidth() / 2.0,
                (plot.getHeight() + diameter * 0.85) / 2.0);
    }

    @Test
    public void thePointerNeverMeansAnItemThatIsLeaving() throws Exception {
        RXRadialBarChart chart = PulseTestSupport.onFx(() -> new RXRadialBarChart(new RXChartItem("old", 60.0)));
        Stage stage = showSettled(chart);
        try {
            PulseTestSupport.runFx(() -> {
                Bounds track = chart.lookup(".track").getBoundsInParent();
                ChartTestSupport.mouse(chart, MouseEvent.MOUSE_MOVED, track.getMaxX() - chart.getBarThickness() / 2.0,
                        track.getCenterY());
            });
            assertEquals("old", pointedName(chart));
            PulseTestSupport.runFx(() -> chart.getData().setAll(new RXChartItem("new", 70.0)));
            assertNotEquals("old", pointedName(chart));
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }
}
