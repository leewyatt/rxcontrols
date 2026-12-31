package io.github.leewyatt.rxcontrols.chart;

import io.github.leewyatt.rxcontrols.PulseTestSupport;
import javafx.css.PseudoClass;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Path;
import javafx.scene.text.Text;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the petals of {@link RXRoseChart}: their angles, their sizes and what the pointer finds. */
public class RXRoseChartTest {

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    /** A rose with sharp petals that touch each other; four of them fill the quarters of the circle. */
    private static RXRoseChart plain(double... values) {
        RXRoseChart chart = new RXRoseChart();
        for (double value : values) {
            chart.getData().add(new RXChartItem("", value));
        }
        chart.setSliceGap(0.0);
        chart.setSliceRadius(0.0);
        chart.setLegendVisible(false);
        return chart;
    }

    private static List<Path> petals(RXDonutChart chart) {
        return ChartTestSupport.parts(chart, ".slice").stream().map(Path.class::cast)
                .filter(path -> !path.getElements().isEmpty()).toList();
    }

    private static List<Double> widths(RXDonutChart chart) {
        return petals(chart).stream().map(Node::getBoundsInParent).map(Bounds::getWidth).toList();
    }

    private static double centerX(RXDonutChart chart) {
        return chart.lookup(".plot").getLayoutBounds().getWidth() / 2.0;
    }

    private static double centerY(RXDonutChart chart) {
        return chart.lookup(".plot").getLayoutBounds().getHeight() / 2.0;
    }

    @ParameterizedTest
    @ValueSource(doubles = {0.0, 0.15, 0.6})
    public void theAreaOfAPetalShowsItsValue(double hole) throws Exception {
        PulseTestSupport.runFx(() -> {
            RXRoseChart chart = plain(100.0, 25.0, 64.0, 9.0);
            chart.setHoleRatio(hole);
            ChartTestSupport.place(chart, 400.0, 300.0);
            double outer = Math.min(centerX(chart), centerY(chart));
            double inner = outer * hole;
            List<Path> petals = petals(chart);
            for (int i = 0; i < 4; i++) {
                double area = chart.getData().get(i).getValue() / 100.0 * (outer * outer - inner * inner);
                assertEquals(Math.sqrt(inner * inner + area), petals.get(i).getBoundsInParent().getWidth(), 1.1);
            }
        });
    }

    @Test
    public void onlyAnItemThatIsNotVisibleGivesItsPlaceAway() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXRoseChart chart = ChartTestSupport.place(plain(5.0, 0.0, 5.0, 5.0), 400.0, 300.0);
            assertEquals(3, petals(chart).size());
            Bounds third = petals(chart).get(1).getBoundsInParent();
            assertEquals(centerX(chart), third.getMaxX(), 0.5);
            assertEquals(centerY(chart), third.getMinY(), 0.5);

            chart.getData().get(1).setVisible(false);
            ChartTestSupport.layout(chart);
            assertEquals(3, petals(chart).size());
            assertTrue(petals(chart).get(1).getBoundsInParent().getMaxX() > centerX(chart) + 10.0,
                    "three petals of 120 degrees");
        });
    }

    @Test
    public void onlyThePetalAnswersThePointer() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXRoseChart chart = ChartTestSupport.place(plain(100.0, 1.0, 100.0, 100.0), 400.0, 300.0);
            List<RXChartElement> clicked = new ArrayList<>();
            chart.setOnAction(event -> clicked.add(event.getElement()));
            double far = Math.min(centerX(chart), centerY(chart)) * 0.6;
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, centerX(chart) + far, centerY(chart) + far);
            assertEquals(List.of(), clicked);
            ChartTestSupport.mouse(chart, MouseEvent.MOUSE_CLICKED, centerX(chart) + far, centerY(chart) - far);
            assertEquals(List.of(chart.getData().get(0)), clicked);
        });
    }

    @Test
    public void theHoleIsSmallUnlessAStyleSheetOrTheApplicationSetsIt() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXRoseChart chart = ChartTestSupport.place(plain(1.0, 2.0), 400.0, 300.0);
            assertEquals(0.15, chart.getHoleRatio());
            PseudoClass wide = PseudoClass.getPseudoClass("wide");
            chart.getScene().getStylesheets().add("data:text/css," + URLEncoder.encode(
                    ".rx-rose-chart:wide{-rx-hole-ratio:0.5;}", StandardCharsets.UTF_8));
            chart.pseudoClassStateChanged(wide, true);
            ChartTestSupport.layout(chart);
            assertEquals(0.5, chart.getHoleRatio(), 1e-6);
            chart.pseudoClassStateChanged(wide, false);
            ChartTestSupport.layout(chart);
            assertEquals(0.15, chart.getHoleRatio());
        });
    }

    @Test
    public void theTotalShowsOnceTheHoleHasRoom() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXRoseChart chart = ChartTestSupport.place(plain(1.0, 2.0), 400.0, 300.0);
            assertEquals(List.of(), ChartTestSupport.texts(chart, ".total > .value"));
            chart.setHoleRatio(0.5);
            ChartTestSupport.layout(chart);
            assertEquals(List.of("3"), ChartTestSupport.texts(chart, ".total > .value"));
        });
    }

    @Test
    public void theTotalKeepsItsDistanceFromThePetals() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXRoseChart chart = ChartTestSupport.place(plain(200.0, 217.0), 400.0, 300.0);
            int shown = 0;
            for (double ratio = 0.1; ratio < 0.5; ratio += 0.01) {
                chart.setHoleRatio(ratio);
                ChartTestSupport.layout(chart);
                for (Node total : ChartTestSupport.parts(chart, ".total")) {
                    shown++;
                    double hole = 2.0 * ratio * Math.min(centerX(chart), centerY(chart));
                    assertTrue(total.getLayoutBounds().getWidth() <= hole - 8.0, "hole ratio " + ratio);
                }
            }
            assertTrue(shown > 0);
        });
    }

    @Test
    public void aTotalWithoutRoomDoesNotShowItsFirstFigures() throws Exception {
        RXRoseChart chart = PulseTestSupport.onFx(() -> plain(4_000_000.0, 5_000_000.0));
        PulseTestSupport.runFx(() -> {
            chart.setHoleRatio(0.5);
            chart.setAnimationDuration(Duration.seconds(5.0));
            chart.setValueTextFactory(value -> "x".repeat(Math.max(1, (int) (value.doubleValue() / 300_000.0))));
        });
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(chart)));
        try {
            PulseTestSupport.waitPulses(200L);
            PulseTestSupport.runFx(() -> assertEquals(List.of(), ChartTestSupport.texts(chart, ".total > .value")));
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    @Test
    public void aTotalThatJustFitsDoesNotBlinkWhileItCounts() throws Exception {
        RXRoseChart chart = PulseTestSupport.onFx(() -> plain(200.0, 217.0));
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(chart)));
        try {
            PulseTestSupport.waitPulses(1000L);
            PulseTestSupport.runFx(() -> {
                chart.setHoleRatio(0.1);
                ChartTestSupport.layout(chart);
                while (ChartTestSupport.parts(chart, ".total").isEmpty()) {
                    chart.setHoleRatio(chart.getHoleRatio() + 0.002);
                    ChartTestSupport.layout(chart);
                }
                chart.playEntrance();
            });
            for (int i = 0; i < 30; i++) {
                PulseTestSupport.runFx(() -> {
                    ChartTestSupport.layout(chart);
                    assertEquals(1, ChartTestSupport.parts(chart, ".total").size(),
                            ((Text) chart.lookup(".total > .value")).getText());
                });
                PulseTestSupport.waitPulses(25L);
            }
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    @Test
    public void withoutAPetalTheRingIsEmpty() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXRoseChart chart = ChartTestSupport.place(plain(0.0, -3.0, Double.NaN), 400.0, 300.0);
            assertEquals(List.of(), petals(chart));
            assertEquals(1, ChartTestSupport.parts(chart, ".track").size());
        });
    }

    /** Without a value a full circle shows in place of the petals, and its hole has room for a 0. */
    @Test
    public void anEmptyRoseFadesInAndOut() throws Exception {
        RXRoseChart chart = PulseTestSupport.onFx(() -> plain(4_000_000.0, 5_000_000.0));
        PulseTestSupport.runFx(() -> {
            chart.setPrefSize(400.0, 300.0);
            chart.setHoleRatio(0.25);
            chart.setAnimationDuration(Duration.millis(50.0));
        });
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(chart)));
        try {
            PulseTestSupport.waitPulses(500L);
            PulseTestSupport.runFx(() -> assertEquals(0.0, chart.lookup(".total").getOpacity()));
            for (double value : new double[] {0.0, 5_000_000.0}) {
                PulseTestSupport.runFx(() -> {
                    chart.setAnimationDuration(Duration.seconds(4.0));
                    chart.getData().forEach(item -> item.setValue(value));
                });
                PulseTestSupport.waitPulses(700L);
                PulseTestSupport.runFx(() -> {
                    assertEquals(1, ChartTestSupport.parts(chart, ".track").size());
                    assertEquals("0", ((Text) chart.lookup(".total > .value")).getText());
                    for (String part : List.of(".track", ".total")) {
                        double opacity = chart.lookup(part).getOpacity();
                        assertTrue(opacity > 0.0 && opacity < 1.0, part + " on the way to " + value + ": " + opacity);
                    }
                    chart.setAnimated(false);
                    chart.getData().forEach(item -> item.setValue(value + 1.0));
                    ChartTestSupport.layout(chart);
                    chart.getData().forEach(item -> item.setValue(value));
                    ChartTestSupport.layout(chart);
                    assertEquals(value > 0.0 ? 0 : 1, ChartTestSupport.parts(chart, ".track").size());
                    assertEquals(value > 0.0 ? 0.0 : 1.0, chart.lookup(".track").getOpacity());
                    assertEquals(value > 0.0 ? 0.0 : 1.0, chart.lookup(".total").getOpacity());
                    chart.setAnimated(true);
                });
            }
            PulseTestSupport.runFx(() -> {
                chart.playEntrance();
                ChartTestSupport.layout(chart);
                assertEquals(List.of(), ChartTestSupport.parts(chart, ".track"), "another entrance starts without it");
            });
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    /** It is not rounded to the decimals of the next one, neither to show it nor to measure it. */
    @Test
    public void aTotalThatFadesKeepsItsDecimals() throws Exception {
        RXRoseChart chart = PulseTestSupport.onFx(() -> plain(87.75));
        PulseTestSupport.runFx(() -> {
            chart.setPrefSize(400.0, 300.0);
            chart.setHoleRatio(0.2);
            chart.setAnimated(false);
        });
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(chart)));
        try {
            PulseTestSupport.runFx(() -> {
                ChartTestSupport.layout(chart);
                assertEquals(0.0, chart.lookup(".total").getOpacity(), "87.75 has no room");
            });
            assertEquals("0", totalOnTheWay(chart, 87.75, 0.0));
            assertEquals("7.5", totalOnTheWay(chart, 7.5, 123_456.0));
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    private static String totalOnTheWay(RXRoseChart chart, double from, double to) throws Exception {
        PulseTestSupport.runFx(() -> {
            chart.setAnimated(false);
            chart.getData().get(0).setValue(from);
            ChartTestSupport.layout(chart);
            chart.setAnimated(true);
            chart.setAnimationDuration(Duration.seconds(4.0));
            chart.getData().get(0).setValue(to);
        });
        PulseTestSupport.waitPulses(700L);
        return PulseTestSupport.onFx(() -> {
            double opacity = chart.lookup(".total").getOpacity();
            assertTrue(opacity > 0.0 && opacity < 1.0, "from " + from + " to " + to + ": " + opacity);
            return ((Text) chart.lookup(".total > .value")).getText();
        });
    }

    @Test
    public void petalsOpenInTheEntranceAndCloseTheGapOfAHiddenOne() throws Exception {
        RXRoseChart chart = PulseTestSupport.onFx(() -> plain(5.0, 5.0, 5.0, 5.0));
        PulseTestSupport.runFx(() -> chart.setAnimationDuration(Duration.seconds(5.0)));
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(chart)));
        try {
            PulseTestSupport.waitPulses(2000L);
            PulseTestSupport.runFx(() -> {
                List<Double> opened = widths(chart);
                assertTrue(opened.get(0) > opened.get(opened.size() - 1) + 5.0, "one after another: " + opened);
                chart.getData().get(3).setVisible(false);
                ChartTestSupport.layout(chart);
                List<Double> after = widths(chart);
                for (int i = 0; i < opened.size(); i++) {
                    assertEquals(opened.get(i), after.get(i), 0.5, "a change goes on from what is shown");
                }
                chart.setAnimationDuration(Duration.millis(50.0));
                chart.getData().get(3).setVisible(true);
            });
            PulseTestSupport.waitPulses(500L);
            PulseTestSupport.runFx(() -> {
                chart.setAnimationDuration(Duration.millis(1500.0));
                chart.getData().get(3).setVisible(false);
            });
            PulseTestSupport.waitPulses(600L);
            PulseTestSupport.runFx(() -> {
                double right = petals(chart).get(1).getBoundsInParent().getMinX();
                assertEquals(4, petals(chart).size());
                assertTrue(right < centerX(chart) - 1.0, "the second petal grows beyond its quarter");
            });
            PulseTestSupport.waitPulses(1500L);
            PulseTestSupport.runFx(() -> assertEquals(3, petals(chart).size()));
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }
}
