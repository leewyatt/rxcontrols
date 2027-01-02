package io.github.leewyatt.rxcontrols.chart;

import io.github.leewyatt.rxcontrols.PulseTestSupport;
import io.github.leewyatt.rxcontrols.skins.RXGaugeSkin;
import javafx.geometry.Bounds;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.Path;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the arc, the texts and the transitions of {@link RXGauge}. */
public class RXGaugeTest {

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    private static long segments(RXGauge gauge, String part) {
        return ((Path) gauge.lookup(".arc > ." + part)).getElements().stream().filter(ClosePath.class::isInstance).count();
    }

    private static String text(RXGauge gauge) {
        return ((Label) gauge.lookup(".value")).getText();
    }

    @Test
    public void segmentsLightUpInProportion() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXGauge gauge = ChartTestSupport.place(new RXGauge(25.0), 300.0, 300.0);
            assertEquals(15, segments(gauge, "bar"));
            assertEquals(45, segments(gauge, "track"));
            gauge.setMin(20.0);
            gauge.setMax(30.0);
            gauge.setSegmentCount(10);
            ChartTestSupport.layout(gauge);
            assertEquals(5, segments(gauge, "bar"));
            gauge.setSegmentCount(0);
            ChartTestSupport.layout(gauge);
            assertEquals(1, segments(gauge, "bar"));
            assertEquals(1, segments(gauge, "track"));
        });
    }

    @Test
    public void aFullCircleStartsAtItsTop() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXGauge gauge = new RXGauge(25.0);
            gauge.setSweepAngle(360.0);
            gauge.setSegmentCount(0);
            ChartTestSupport.place(gauge, 300.0, 300.0);
            Bounds bar = gauge.lookup(".arc > .bar").getBoundsInParent();
            Bounds track = gauge.lookup(".arc > .track").getBoundsInParent();
            assertEquals(track.getMinY(), bar.getMinY(), 0.5);
            assertEquals(track.getMaxX(), bar.getMaxX(), 0.5);
            assertTrue(bar.getMinX() > track.getCenterX() - gauge.getBarThickness());
            assertTrue(bar.getMaxY() < track.getCenterY() + gauge.getBarThickness());
        });
    }

    @Test
    public void aFullCircleHasNoRoomForBounds() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXGauge gauge = new RXGauge(25.0);
            gauge.setSweepAngle(360.0);
            ChartTestSupport.place(gauge, 260.0, 260.0);
            Bounds track = gauge.lookup(".arc > .track").getBoundsInParent();
            assertEquals(130.0, track.getCenterY(), 1.5);
        });
    }

    @Test
    public void theFirstValueAfterNoneFillsTheArcFromItsStart() throws Exception {
        RXGauge gauge = PulseTestSupport.onFx(() -> new RXGauge(Double.NaN));
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(gauge)));
        try {
            PulseTestSupport.waitPulses(100L);
            PulseTestSupport.runFx(() -> gauge.setValue(100.0));
            PulseTestSupport.waitPulses(100L);
            double shown = PulseTestSupport.onFx(() -> Double.parseDouble(text(gauge)));
            assertTrue(shown < 100.0, "on the way: " + shown);
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    @Test
    public void unusableValuesLeaveTheArcEmptyOrFull() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXGauge gauge = ChartTestSupport.place(new RXGauge(250.0), 300.0, 300.0);
            assertEquals(60, segments(gauge, "bar"));
            assertEquals("250", text(gauge));
            gauge.setValue(-5.0);
            ChartTestSupport.layout(gauge);
            assertEquals(0, segments(gauge, "bar"));
            gauge.setValue(Double.NaN);
            ChartTestSupport.layout(gauge);
            assertEquals(0, segments(gauge, "bar"));
            assertEquals("", text(gauge));
            gauge.setValue(5.0);
            gauge.setMax(0.0);
            ChartTestSupport.layout(gauge);
            assertEquals(0, segments(gauge, "bar"));
        });
    }

    @Test
    public void everythingStaysInsideAtAnyAngleAndSize() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXGauge gauge = new RXGauge(60.0);
            gauge.setCaption("Load");
            for (double sweep : new double[] {10.0, 100.0, 180.0, 230.0, 300.0, 400.0}) {
                for (double[] size : new double[][] {{300.0, 300.0}, {400.0, 120.0}, {90.0, 300.0}}) {
                    gauge.setSweepAngle(sweep);
                    ChartTestSupport.place(gauge, size[0], size[1]);
                    Bounds arc = gauge.lookup(".arc > .track").getBoundsInParent();
                    assertTrue(arc.getMinX() >= -1.5 && arc.getMaxX() <= size[0] + 1.5 && arc.getMinY() >= -1.5
                            && arc.getMaxY() <= size[1] + 1.5, sweep + " in " + size[0] + "x" + size[1] + ": " + arc);
                }
            }
        });
    }

    @Test
    public void textsStayInsideAtThePreferredSize() throws Exception {
        PulseTestSupport.runFx(() -> {
            for (double sweep : new double[] {60.0, 90.0, 120.0, 180.0, 230.0, 300.0, 360.0}) {
                RXGauge gauge = new RXGauge(76.0);
                gauge.setCaption("Load");
                gauge.setSweepAngle(sweep);
                gauge.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
                new Scene(new StackPane(gauge), 500.0, 500.0);
                ChartTestSupport.layout(gauge);
                List<Node> labels = Stream.of(".value", ".caption", ".bound-label")
                        .flatMap(selector -> ChartTestSupport.parts(gauge, selector).stream()).toList();
                assertEquals(sweep < 360.0 ? 4 : 2, labels.size(), "labels at " + sweep);
                for (Node label : labels) {
                    Bounds bounds = label.getBoundsInParent();
                    assertTrue(bounds.getMinX() >= -1.0 && bounds.getMaxX() <= gauge.getWidth() + 1.0
                            && bounds.getMinY() >= -1.0 && bounds.getMaxY() <= gauge.getHeight() + 1.0,
                            sweep + " in " + gauge.getWidth() + "x" + gauge.getHeight() + ": " + bounds);
                }
                assertFalse(labels.get(0).getBoundsInParent().intersects(labels.get(labels.size() - 1)
                        .getBoundsInParent()) && sweep < 360.0, "the value covers a bound at " + sweep);
            }
        });
    }

    @Test
    public void textsStayInsideAtTheLeastHeight() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXGauge gauge = new RXGauge(76.0);
            gauge.setCaption("Goal");
            StackPane root = new StackPane(gauge);
            new Scene(root);
            for (double sweep : new double[] {90.0, 180.0, 230.0, 300.0}) {
                for (double thickness : new double[] {18.0, 36.0, 40.0, 55.0}) {
                    gauge.setSweepAngle(sweep);
                    gauge.setBarThickness(thickness);
                    ChartTestSupport.layout(gauge);
                    root.resize(200.0, gauge.minHeight(-1.0));
                    ChartTestSupport.layout(gauge);
                    double end = gauge.lookup(".caption").getBoundsInParent().getMaxY();
                    assertTrue(end <= gauge.getHeight() + 1.0, sweep + ", " + thickness + ": " + end + " of "
                            + gauge.getHeight());
                }
            }
        });
    }

    @Test
    public void boundLabelsKeepAwayFromTheValue() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXGauge gauge = new RXGauge(7600.0);
            gauge.setMax(10000.0);
            gauge.setSweepAngle(90.0);
            gauge.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
            new Scene(new StackPane(gauge), 500.0, 500.0);
            ChartTestSupport.layout(gauge);
            assertTrue(ChartTestSupport.parts(gauge, ".bound-label").isEmpty(), "there is no room for a gap");
            gauge.setSweepAngle(120.0);
            ChartTestSupport.layout(gauge);
            List<Node> bounds = ChartTestSupport.parts(gauge, ".bound-label");
            Bounds value = gauge.lookup(".value").getBoundsInParent();
            assertEquals(2, bounds.size());
            assertTrue(value.getMinX() - bounds.get(0).getBoundsInParent().getMaxX() >= 7.0);
            assertTrue(bounds.get(1).getBoundsInParent().getMinX() - value.getMaxX() >= 7.0);
        });
    }

    @Test
    public void textsFollowTheFactoryAndTheCaption() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXGauge gauge = ChartTestSupport.place(new RXGauge(76.0), 300.0, 300.0);
            gauge.setValueTextFactory(value -> value.intValue() + "%");
            gauge.setCaption("Goal");
            ChartTestSupport.layout(gauge);
            assertEquals("76%", text(gauge));
            assertEquals(List.of("0%", "100%"), ChartTestSupport.texts(gauge, ".bound-label"));
            assertEquals(List.of("Goal"), ChartTestSupport.texts(gauge, ".caption"));
            gauge.setBoundLabelsVisible(false);
            gauge.setCaption(null);
            ChartTestSupport.layout(gauge);
            assertTrue(ChartTestSupport.parts(gauge, ".bound-label").isEmpty());
            assertTrue(ChartTestSupport.parts(gauge, ".caption").isEmpty());
        });
    }

    @Test
    public void displayOnlyControl() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXGauge gauge = new RXGauge(40.0);
            assertFalse(gauge.isFocusTraversable());
            assertEquals(40.0, gauge.queryAccessibleAttribute(AccessibleAttribute.VALUE));
            assertEquals(100.0, gauge.queryAccessibleAttribute(AccessibleAttribute.MAX_VALUE));
        });
    }

    @Test
    public void movesToANewValueFromTheShownOne() throws Exception {
        RXGauge gauge = PulseTestSupport.onFx(() -> new RXGauge(100.0));
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(gauge)));
        try {
            PulseTestSupport.waitPulses(150L);
            double first = PulseTestSupport.onFx(() -> Double.parseDouble(text(gauge)));
            assertTrue(first < 100.0, "fills up from the start: " + first);
            PulseTestSupport.waitPulses(900L);
            PulseTestSupport.runFx(() -> {
                assertEquals("100", text(gauge));
                gauge.setValue(0.0);
            });
            PulseTestSupport.waitPulses(120L);
            double middle = PulseTestSupport.onFx(() -> Double.parseDouble(text(gauge)));
            assertTrue(middle > 0.0 && middle < 100.0, "on the way: " + middle);
            PulseTestSupport.runFx(() -> gauge.setAnimated(false));
            PulseTestSupport.waitPulses(60L);
            assertEquals("0", PulseTestSupport.onFx(() -> text(gauge)));
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    @Test
    public void theEntrancePlaysAgain() throws Exception {
        RXGauge gauge = PulseTestSupport.onFx(() -> new RXGauge(100.0));
        StackPane root = PulseTestSupport.onFx(() -> new StackPane(gauge));
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(root));
        try {
            PulseTestSupport.waitPulses(1100L);
            PulseTestSupport.runFx(() -> {
                assertEquals("100", text(gauge));
                gauge.playEntrance();
            });
            checkFillsUp(gauge, "at once");
            PulseTestSupport.runFx(() -> {
                root.setVisible(false);
                gauge.playEntrance();
            });
            PulseTestSupport.waitPulses(900L);
            PulseTestSupport.runFx(() -> root.setVisible(true));
            checkFillsUp(gauge, "as soon as it shows");
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    private static void checkFillsUp(RXGauge gauge, String when) throws Exception {
        PulseTestSupport.waitPulses(120L);
        double middle = PulseTestSupport.onFx(() -> Double.parseDouble(text(gauge)));
        assertTrue(middle < 100.0, when + ": " + middle);
        PulseTestSupport.waitPulses(1000L);
        assertEquals("100", PulseTestSupport.onFx(() -> text(gauge)));
    }

    @Test
    public void aReplacedSkinLeavesNothingBehind() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXGauge gauge = ChartTestSupport.place(new RXGauge(50.0), 300.0, 300.0);
            Node former = gauge.lookup(".dial");
            new RXGaugeSkin(gauge);
            assertEquals(1, gauge.getChildrenUnmodifiable().size(), "a skin that is not installed adds nothing");
            gauge.setSkin(new RXGaugeSkin(gauge) { });
            ChartTestSupport.layout(gauge);
            assertEquals(1, gauge.getChildrenUnmodifiable().size());
            assertFalse(gauge.getChildrenUnmodifiable().contains(former));
            gauge.setValue(75.0);
            ChartTestSupport.layout(gauge);
            assertEquals("75", text(gauge));
            gauge.setSkin(null);
            gauge.setValue(10.0);
        });
    }
}
