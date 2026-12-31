package io.github.leewyatt.rxcontrols.chart;

import io.github.leewyatt.rxcontrols.PulseTestSupport;
import io.github.leewyatt.rxcontrols.event.RXChartActionEvent;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Label;
import javafx.scene.image.WritableImage;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.PathElement;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the outlines of {@link RXRadarChart} and the cells of {@link RXHeatmapChart}. */
public class RXCategoryChartsTest {

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    private static long count(Node path, Class<? extends PathElement> type) {
        return ((Path) path).getElements().stream().filter(type::isInstance).count();
    }

    // ==================== Radar ====================

    private static RXRadarChart radar(RXChartSeries... series) {
        RXRadarChart chart = new RXRadarChart(series);
        chart.getCategories().setAll("top", "right", "bottom", "left");
        return ChartTestSupport.place(chart, 400.0, 320.0);
    }

    @Test
    public void pointsAreAsFarOutAsTheirValue() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXRadarChart chart = radar(new RXChartSeries("s", 100, 50, null, -3));
            chart.setMaxValue(100.0);
            ChartTestSupport.layout(chart);
            Bounds grid = chart.lookup(".grid-line").getBoundsInParent();
            double radius = grid.getHeight() / 2.0;
            Bounds area = chart.lookup(".outline > .area").getBoundsInParent();
            assertEquals(radius, area.getHeight(), 2.0, "from the rim at the top to the center");
            assertEquals(radius / 2.0, area.getWidth(), 2.0, "half way to the right");
        });
    }

    @Test
    public void theGridHasTheRingsAndTheNamesStayInside() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXRadarChart chart = radar(new RXChartSeries("s", 1, 2, 3, 4));
            chart.getCategories().setAll("a", "a name that needs quite some room", "c", "d");
            for (RXRadarChart.GridShape shape : new RXRadarChart.GridShape[] {RXRadarChart.GridShape.POLYGON,
                    RXRadarChart.GridShape.CIRCLE, null}) {
                chart.setGridShape(shape);
                chart.setRingCount(3);
                ChartTestSupport.layout(chart);
                assertEquals(3, count(chart.lookup(".grid-line"), ClosePath.class));
            }
            Bounds plot = chart.lookup(".plot").getLayoutBounds();
            for (Node label : ChartTestSupport.parts(chart, ".category-label")) {
                assertTrue(label.getBoundsInParent().getMinX() >= -0.5
                        && label.getBoundsInParent().getMaxX() <= plot.getWidth() + 0.5, ""
                                + label.getBoundsInParent());
            }
        });
    }

    @Test
    public void aHiddenSeriesNoLongerCountsForTheScale() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXRadarChart chart = radar(new RXChartSeries("small", 1, 1, 1, 1),
                    new RXChartSeries("large", 90, 90, 90, 90));
            double before = chart.lookup(".outline > .area").getBoundsInParent().getHeight();
            chart.getData().get(1).setVisible(false);
            ChartTestSupport.layout(chart);
            double after = chart.lookup(".outline > .area").getBoundsInParent().getHeight();
            assertTrue(after > 20.0 * before, before + " to " + after);
            assertEquals(1, ChartTestSupport.parts(chart, ".outline").size());
        });
    }

    @Test
    public void radarTooltipAndClickUseTheNearestCategory() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXRadarChart chart = radar(new RXChartSeries("a", 100, 50, 20, 10),
                    new RXChartSeries("b", 30, 100, 40, null));
            List<RXChartActionEvent> events = new ArrayList<>();
            chart.setOnAction(events::add);
            Bounds plot = chart.lookup(".plot").getLayoutBounds();
            Bounds grid = chart.lookup(".grid-line").getBoundsInParent();
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_MOVED, grid.getMaxX() - 4.0, plot.getHeight() / 2.0 + 6.0);
            assertEquals(List.of("right"), ChartTestSupport.texts(chart, ".chart-tooltip > .title"));
            assertEquals(List.of("50", "100"), ChartTestSupport.texts(chart, ".chart-tooltip .value"));
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, grid.getMaxX() - 4.0, plot.getHeight() / 2.0);
            assertSame(chart.getData().get(1), events.get(0).getElement());
            assertEquals(1, events.get(0).getIndex());
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, plot.getWidth() / 2.0 + 20.0, plot.getHeight()
                    / 2.0);
            assertNull(events.get(1).getElement(), "not close to a point");
        });
    }

    /** It is drawn in the center, but the series has no such value. */
    @Test
    public void aMissingValueOfARadarCannotBeClicked() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXRadarChart chart = radar(new RXChartSeries("s", 100, 50));
            List<RXChartActionEvent> events = new ArrayList<>();
            chart.setOnAction(events::add);
            Bounds plot = chart.lookup(".plot").getLayoutBounds();
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, plot.getWidth() / 2.0 - 2.0,
                    plot.getHeight() / 2.0);
            assertNull(events.get(0).getElement());
            assertEquals(3, events.get(0).getIndex());
        });
    }

    @Test
    public void thePointerMayMoveBeforeOtherSeriesAreDrawn() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXRadarChart chart = radar(new RXChartSeries("a", 100, 50, 20, 10));
            Bounds plot = chart.lookup(".plot").getLayoutBounds();
            chart.getData().setAll(List.of(new RXChartSeries("b", 60, 70, 80, 90)));
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_MOVED, plot.getWidth() / 2.0 + 20.0,
                    plot.getHeight() / 2.0);
            ChartTestSupport.layout(chart);
            assertEquals(List.of("70"), ChartTestSupport.texts(chart, ".chart-tooltip .value"));
        });
    }

    // ==================== Heatmap ====================

    private static RXHeatmapChart heatmap(RXChartSeries... rows) {
        RXHeatmapChart chart = new RXHeatmapChart(rows);
        chart.getCategories().setAll("a", "b", "c");
        chart.setStyle("-rx-high-color: #ff0000; -rx-chart-track-color: #0000ff;");
        return ChartTestSupport.place(chart, 400.0, 300.0);
    }

    private static Color cell(RXHeatmapChart chart, int row, int column) {
        Node canvas = chart.lookup(".plot").lookupAll("*").stream()
                .filter(Canvas.class::isInstance).findFirst().orElseThrow();
        WritableImage image = canvas.snapshot(null, null);
        int rows = chart.getData().size();
        int columns = chart.getCategories().size();
        return image.getPixelReader().getColor((int) (image.getWidth() * (column + 0.5) / columns),
                (int) (image.getHeight() * (row + 0.5) / rows));
    }

    @Test
    public void cellsHaveTheColorOfTheirLevel() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXHeatmapChart chart = heatmap(new RXChartSeries("x", 0, 50, 100), new RXChartSeries("y", 1, null, 120));
            assertEquals(Color.BLUE, cell(chart, 0, 0));
            assertEquals(Color.RED, cell(chart, 1, 2));
            assertNotEquals(Color.BLUE, cell(chart, 1, 0), "a low value is not in the lowest level");
            assertEquals(Color.WHITE, cell(chart, 1, 1), "a missing value has no cell");
            assertNotEquals(cell(chart, 0, 1), cell(chart, 0, 2));

            chart.setAutoRanging(false);
            chart.setLowerBound(50.0);
            chart.setUpperBound(60.0);
            ChartTestSupport.layout(chart);
            assertEquals(Color.BLUE, cell(chart, 0, 1));
            assertEquals(Color.RED, cell(chart, 0, 2));
        });
    }

    @Test
    public void columnsAddedInTheEntranceLeaveTheOthersAsTheyAre() throws Exception {
        RXHeatmapChart chart = PulseTestSupport.onFx(() -> heatmap(new RXChartSeries("s", 4, 4, 4)));
        PulseTestSupport.runFx(() -> chart.setAnimationDuration(Duration.seconds(5.0)));
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(chart)));
        try {
            PulseTestSupport.waitPulses(1000L);
            PulseTestSupport.runFx(() -> {
                Color second = cell(chart, 0, 1);
                chart.getCategories().addAll("d", "e", "f");
                chart.getData().get(0).getValues().addAll(4, 4, 4);
                ChartTestSupport.layout(chart);
                assertEquals(second, cell(chart, 0, 1));
            });
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    @Test
    public void theEntranceWaitsForTheFirstValue() throws Exception {
        RXChartSeries series = PulseTestSupport.onFx(() -> new RXChartSeries("s"));
        RXHeatmapChart chart = PulseTestSupport.onFx(() -> heatmap(series));
        PulseTestSupport.runFx(() -> chart.setAnimationDuration(Duration.seconds(5.0)));
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(chart)));
        try {
            PulseTestSupport.waitPulses(300L);
            PulseTestSupport.runFx(() -> series.getValues().setAll(4, 4, 4));
            PulseTestSupport.waitPulses(150L);
            PulseTestSupport.runFx(() -> assertNotEquals(Color.RED, cell(chart, 0, 2)));
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    @Test
    public void theHighestOfNegativeValuesHasTheHighestLevel() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXHeatmapChart chart = heatmap(new RXChartSeries("x", -12, -11, -10));
            assertEquals(Color.BLUE, cell(chart, 0, 0));
            assertNotEquals(Color.RED, cell(chart, 0, 1));
            assertEquals(Color.RED, cell(chart, 0, 2));
        });
    }

    @Test
    public void theLegendShowsTheLevels() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXHeatmapChart chart = heatmap(new RXChartSeries("x", 0, 50, 100));
            chart.setLevelCount(4);
            chart.setLessText("few");
            chart.setMoreText(null);
            ChartTestSupport.layout(chart);
            List<Node> levels = ChartTestSupport.parts(chart, ".legend > .level");
            assertEquals(4, levels.size());
            assertEquals(Color.BLUE, ((Region) levels.get(0)).getBackground().getFills().get(0).getFill());
            assertEquals(Color.RED, ((Region) levels.get(3)).getBackground().getFills().get(0).getFill());
            assertEquals(List.of("few"), ChartTestSupport.texts(chart, ".legend > .label"));
            assertTrue(levels.stream().allMatch(level -> level.getLayoutBounds().getWidth() > 5.0));
        });
    }

    @Test
    public void heatmapTooltipAndClickNameTheCell() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXHeatmapChart chart = heatmap(new RXChartSeries("x", 1, 2, 3), new RXChartSeries("y", 4, null, 6));
            List<RXChartActionEvent> events = new ArrayList<>();
            chart.setOnAction(events::add);
            Bounds plot = chart.lookup(".plot").getLayoutBounds();
            double x = plot.getWidth() - 20.0;
            double y = plot.getHeight() - 20.0;
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_MOVED, x, y);
            assertEquals(List.of("c"), ChartTestSupport.texts(chart, ".chart-tooltip > .title"));
            assertEquals(List.of("6"), ChartTestSupport.texts(chart, ".chart-tooltip .value"));
            assertEquals(1, ChartTestSupport.parts(chart, ".highlight").size());
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_MOVED, plot.getWidth() / 2.0, y);
            assertTrue(ChartTestSupport.parts(chart, ".highlight").isEmpty(), "a missing value");
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, x, y);
            assertSame(chart.getData().get(1), events.get(0).getElement());
            assertEquals(2, events.get(0).getIndex());
        });
    }

    /** The last name is moved inwards; where that brings it to the one before, it is left out. */
    @Test
    public void anEmptyPlaceOfTheHeatmapIsNoElement() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXHeatmapChart chart = heatmap(new RXChartSeries("x", null, null));
            chart.getCategories().setAll("a", "b");
            ChartTestSupport.layout(chart);
            List<RXChartActionEvent> events = new ArrayList<>();
            chart.setOnAction(events::add);
            Bounds plot = chart.lookup(".plot").getLayoutBounds();
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, plot.getWidth() * 0.75, plot.getHeight() / 2.0);
            assertTrue(events.isEmpty());
            chart.getData().get(0).getValues().set(1, 5);
            ChartTestSupport.layout(chart);
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, plot.getWidth() * 0.75, plot.getHeight() / 2.0);
            assertEquals(1, events.size());
        });
    }

    @Test
    public void heatmapColumnNamesNeverOverlap() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXChartSeries row = new RXChartSeries("x");
            List<String> names = new ArrayList<>();
            for (int i = 0; i < 53; i++) {
                row.getValues().add(i);
                names.add("2026-01-" + (10 + i));
            }
            RXHeatmapChart chart = heatmap(row);
            chart.getCategories().setAll(names);
            for (double width = 200.0; width < 1200.0; width += 23.0) {
                ChartTestSupport.place(chart, width, 200.0);
                double end = Double.NEGATIVE_INFINITY;
                for (Node label : ChartTestSupport.parts(chart, ".category-label")) {
                    if (((Label) label).getText().startsWith("2026")) {
                        assertTrue(label.getBoundsInParent().getMinX() > end, "overlap at a width of " + width);
                        end = label.getBoundsInParent().getMaxX();
                    }
                }
            }
        });
    }

    @Test
    public void unusableSettingsAndEmptyDataDoNotFail() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXHeatmapChart heatmap = heatmap(new RXChartSeries("x"));
            heatmap.setLevelCount(-1);
            heatmap.setCellGap(-5.0);
            heatmap.setCellRadius(-5.0);
            heatmap.setHighColor(null);
            ChartTestSupport.layout(heatmap);
            heatmap.getCategories().clear();
            heatmap.setData(null);
            ChartTestSupport.layout(heatmap);

            RXRadarChart radar = radar(new RXChartSeries("s", 1, 2));
            radar.setRingCount(-2);
            radar.setMaxValue(Double.NaN);
            ChartTestSupport.layout(radar);
            radar.getCategories().clear();
            radar.setData(null);
            ChartTestSupport.layout(radar);
            assertEquals(0, count(radar.lookup(".grid-line"), MoveTo.class));
        });
    }
}
