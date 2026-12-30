package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXChartActionEvent;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.input.MouseEvent;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the tiles of {@link RXTreemapChart} and the rows of {@link RXBulletChart}. */
public class RXItemChartsTest {

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    private static List<Bounds> bounds(Node chart, String selector) {
        return ChartTestSupport.parts(chart, selector).stream().map(Node::getBoundsInParent).toList();
    }

    // ==================== Treemap ====================

    private static RXTreemapChart treemap(double... values) {
        RXTreemapChart chart = new RXTreemapChart();
        for (int i = 0; i < values.length; i++) {
            chart.getData().add(new RXChartItem("item " + i, values[i]));
        }
        return ChartTestSupport.place(chart, 420.0, 320.0);
    }

    @Test
    public void tilesAreInProportionAndFillThePlot() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXTreemapChart chart = treemap(10.0, 40.0, 0.0, -3.0, Double.NaN, 20.0);
            chart.setTileGap(0.0);
            ChartTestSupport.layout(chart);
            List<Bounds> tiles = bounds(chart, ".tile");
            assertEquals(3, tiles.size());
            double unit = tiles.get(0).getWidth() * tiles.get(0).getHeight() / 10.0;
            assertEquals(40.0, tiles.get(1).getWidth() * tiles.get(1).getHeight() / unit, 1.5);
            Bounds plot = chart.lookup(".plot").getLayoutBounds();
            assertEquals(plot.getWidth() * plot.getHeight(), 70.0 * unit, 0.03 * 70.0 * unit);
            assertEquals(0.0, tiles.get(1).getMinX(), "the largest one starts at the top left");
        });
    }

    @Test
    public void tilesKeepTheGapBetweenThem() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXTreemapChart chart = treemap(1.0, 1.0);
            chart.setTileGap(7.0);
            ChartTestSupport.layout(chart);
            List<Bounds> tiles = bounds(chart, ".tile");
            assertEquals(7.0, tiles.get(1).getMinX() - tiles.get(0).getMaxX(), 0.01);
            assertEquals(chart.lookup(".plot").getLayoutBounds().getWidth(), tiles.get(1).getMaxX(), 0.01);
        });
    }

    @Test
    public void aTileThatBecameTooSmallToSeeIsNotHit() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXTreemapChart chart = treemap(50.0, 50.0);
            List<RXChartActionEvent> events = new ArrayList<>();
            chart.setOnAction(events::add);
            Bounds former = bounds(chart, ".tile").get(0);
            chart.getData().get(0).setValue(0.01);
            ChartTestSupport.layout(chart);
            assertEquals(1, bounds(chart, ".tile").size());
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_MOVED, former.getCenterX(), former.getCenterY());
            assertEquals(List.of("item 1"), ChartTestSupport.texts(chart, ".chart-tooltip .name"));
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, former.getCenterX(), former.getCenterY());
            assertSame(chart.getData().get(1), events.get(0).getElement());
        });
    }

    @Test
    public void labelsShowOnlyWhereTheyFit() throws Exception {
        PulseTestSupport.runFx(() -> {
            double[] values = new double[60];
            for (int i = 0; i < values.length; i++) {
                values[i] = 1000.0 / (i + 1);
            }
            RXTreemapChart chart = treemap(values);
            List<Node> names = ChartTestSupport.parts(chart, ".tile > .name");
            assertTrue(!names.isEmpty() && names.size() < 60, "names: " + names.size());
            for (Node name : names) {
                assertTrue(name.getParent().getLayoutBounds().contains(name.getBoundsInParent()));
            }
            chart.setLabelsVisible(false);
            ChartTestSupport.layout(chart);
            assertTrue(ChartTestSupport.parts(chart, ".tile > .name").isEmpty());
        });
    }

    /** A base color set by the application makes the theme's label rule win over code. */
    @Test
    public void tileTextsKeepTheirContrastUnderABaseColorOfTheApplication() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXTreemapChart chart = treemap(1.0, 1.0);
            chart.getData().get(0).setColor(Color.web("#101010"));
            chart.getData().get(1).setColor(Color.web("#f0f0f0"));
            for (String base : List.of("#ffffff", "#202020")) {
                chart.getScene().getRoot().setStyle("-fx-base: " + base + "; -fx-background: " + base + ";");
                ChartTestSupport.layout(chart);
                List<Node> names = ChartTestSupport.parts(chart, ".tile > .name");
                assertTrue(((Color) ((Label) names.get(0)).getTextFill()).getBrightness() > 0.8, base);
                assertTrue(((Color) ((Label) names.get(1)).getTextFill()).getBrightness() < 0.4, base);
            }
        });
    }

    // ==================== Bullet ====================

    private static RXBulletChart bullet(RXBulletItem... items) {
        return ChartTestSupport.place(new RXBulletChart(items), 420.0, 320.0);
    }

    @Test
    public void barsAndTargetsShareTheScale() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXBulletChart chart = bullet(new RXBulletItem("a", 25.0, 50.0), new RXBulletItem("b", 140.0, Double.NaN),
                    new RXBulletItem("c", -5.0, 100.0));
            chart.setMaxValue(100.0);
            ChartTestSupport.layout(chart);
            Bounds track = bounds(chart, ".row > .track").get(0);
            List<Bounds> bars = bounds(chart, ".row > .bar");
            List<Bounds> targets = bounds(chart, ".row > .target");
            assertEquals(2, bars.size(), "a negative value has no bar");
            assertEquals(track.getWidth() * 0.25, bars.get(0).getWidth(), 0.01);
            assertEquals(track.getWidth(), bars.get(1).getWidth(), 0.01, "a value beyond the maximum fills the bar");
            assertEquals(2, targets.size());
            assertEquals(track.getMinX() + track.getWidth() * 0.5, targets.get(0).getCenterX(), 1.0);
            assertTrue(targets.get(0).getMinY() < track.getMinY() && targets.get(0).getMaxY() > track.getMaxY());
        });
    }

    @Test
    public void withoutAMaximumTheScaleCoversValuesAndTargets() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXBulletChart chart = bullet(new RXBulletItem("a", 1240.0, 1500.0));
            Bounds track = bounds(chart, ".row > .track").get(0);
            assertEquals(track.getWidth() * 1240.0 / 1500.0, bounds(chart, ".row > .bar").get(0).getWidth(), 0.01);
            chart.getData().get(0).setTarget(150.0);
            ChartTestSupport.layout(chart);
            assertEquals(track.getWidth() * 1240.0 / 1250.0, bounds(chart, ".row > .bar").get(0).getWidth(), 0.01);
        });
    }

    @Test
    public void theLegendNamesBarsAndTargets() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXBulletChart chart = bullet(new RXBulletItem("a", 1.0, 2.0));
            chart.setActualText("Sold");
            chart.setTargetText("Plan");
            ChartTestSupport.layout(chart);
            assertEquals(List.of("Sold", "Plan"), ChartTestSupport.texts(chart, ".legend > .item"));
            ChartTestSupport.click(ChartTestSupport.parts(chart, ".legend > .item").get(0));
            assertTrue(chart.getData().get(0).isVisible(), "its entries are no switches");
            chart.getData().get(0).setTarget(Double.NaN);
            ChartTestSupport.layout(chart);
            assertEquals(List.of("Sold"), ChartTestSupport.texts(chart, ".legend > .item"));
        });
    }

    @Test
    public void aClickAnywhereInARowFiresItsItem() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXBulletChart chart = bullet(new RXBulletItem("a", 1.0, 2.0), new RXBulletItem("b", 1.0, 2.0));
            List<RXChartActionEvent> events = new ArrayList<>();
            chart.setOnAction(events::add);
            Bounds second = bounds(chart, ".row > .track").get(1);
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, second.getMaxX() - 2.0, second.getMinY() - 8.0);
            assertSame(chart.getData().get(1), events.get(0).getElement());
        });
    }
}
