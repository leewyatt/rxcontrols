package io.github.leewyatt.rxcontrols;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Behavior tests for {@link RXDotPulse} with real pulses: invalid cycle durations
 * build no animation and hold the resting pose, also when the animation is stopped
 * from an earlier animation's callback; a hidden indicator pauses and resumes when
 * shown; a larger amplitude makes the control taller; and the indicator reports
 * itself to assistive technology. Everything runs on the FX thread.
 */
public class RXDotPulseTest {

    private static final double EPSILON = 0.01;

    private static final Duration[] INVALID_DURATIONS = {
            null, Duration.ZERO, Duration.millis(-100.0), Duration.UNKNOWN, Duration.INDEFINITE
    };

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    /**
     * The class metadata starts from Control's list, so {@code -fx-skin} is styleable
     * before any skin is installed.
     */
    @Test
    public void classCssMetaDataIncludesTheSkinProperty() {
        assertTrue(RXDotPulse.getClassCssMetaData().stream()
                .anyMatch(meta -> "-fx-skin".equals(meta.getProperty())));
    }

    // ==================== Resting pose ====================

    @Test
    public void stoppingFromAnEarlierAnimationLeavesTheDotsAtRest() throws Exception {
        // An application Timeline that started before the indicator's own one ends the
        // loading phase by switching the animation off. The indicator's stopped Timeline
        // still gets this frame's pulse; its write must not leave a dot in the air.
        RXDotPulse pulse = PulseTestSupport.onFx(RXDotPulse::new);
        Stage stage = PulseTestSupport.onFx(() -> {
            Timeline loading = new Timeline(new KeyFrame(Duration.millis(300.0),
                    event -> pulse.setCycleDuration(null)));
            loading.play();
            return PulseTestSupport.show(new StackPane(pulse));
        });
        try {
            PulseTestSupport.waitPulses(700L);
            PulseTestSupport.runFx(() -> assertAtRest(pulse, "after stopping"));
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    @Test
    public void invalidCycleDurationsHoldTheRestingPose() throws Exception {
        RXDotPulse pulse = PulseTestSupport.onFx(RXDotPulse::new);
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(pulse)));
        try {
            for (Duration invalid : INVALID_DURATIONS) {
                PulseTestSupport.runFx(() -> pulse.setCycleDuration(Duration.millis(1200.0)));
                PulseTestSupport.waitPulses(150L);
                PulseTestSupport.runFx(() -> {
                    assertTrue(lowestOffset(pulse) < -EPSILON, "a valid cycle bounces a dot");
                    pulse.setCycleDuration(invalid);
                });
                PulseTestSupport.waitPulses(150L);
                List<Double> rest = PulseTestSupport.onFx(() -> {
                    assertAtRest(pulse, "cycle " + invalid);
                    return offsets(pulse);
                });
                PulseTestSupport.waitPulses(100L);
                assertEquals(rest, PulseTestSupport.onFx(() -> offsets(pulse)), "cycle " + invalid);
            }
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    @Test
    public void hiddenIndicatorPausesAndResumesWhenShown() throws Exception {
        RXDotPulse pulse = PulseTestSupport.onFx(RXDotPulse::new);
        StackPane holder = PulseTestSupport.onFx(() -> new StackPane(pulse));
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(holder)));
        try {
            PulseTestSupport.waitPulses(150L);
            List<Double> paused = PulseTestSupport.onFx(() -> {
                holder.setVisible(false);
                return offsets(pulse);
            });
            PulseTestSupport.waitPulses(200L);
            assertEquals(paused, PulseTestSupport.onFx(() -> offsets(pulse)), "hidden dots do not move");

            PulseTestSupport.runFx(() -> holder.setVisible(true));
            PulseTestSupport.waitPulses(200L);
            assertNotEquals(paused, PulseTestSupport.onFx(() -> offsets(pulse)), "shown dots move again");
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    // ==================== Size ====================

    @Test
    public void largerAmplitudeMakesTheControlTaller() throws Exception {
        // With an 8px dot the bounce headroom outgrows the minimum height once the
        // amplitude passes about 1.33: amplitude 2 needs 8 + 2 * 8 * 0.75 = 20px, 4px
        // more than amplitude 1.
        RXDotPulse pulse = PulseTestSupport.onFx(() -> {
            RXDotPulse created = new RXDotPulse();
            created.setDotSize(8.0);
            created.setAmplitude(1.0);
            return created;
        });
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(pulse)));
        try {
            PulseTestSupport.waitPulses(100L);
            double before = PulseTestSupport.onFx(pulse::getHeight);
            PulseTestSupport.runFx(() -> pulse.setAmplitude(2.0));
            PulseTestSupport.waitPulses(100L);
            double after = PulseTestSupport.onFx(pulse::getHeight);
            assertEquals(before + 4.0, after, EPSILON);
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    // ==================== Accessibility ====================

    @Test
    public void announcesItselfAsABusyIndicator() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXDotPulse pulse = new RXDotPulse();
            assertEquals(AccessibleRole.PROGRESS_INDICATOR, pulse.getAccessibleRole());
            assertEquals(Boolean.TRUE, pulse.queryAccessibleAttribute(AccessibleAttribute.INDETERMINATE));
        });
    }

    // ==================== Helpers ====================

    private static List<Double> offsets(RXDotPulse pulse) {
        List<Double> values = new ArrayList<>();
        for (Node dot : pulse.lookupAll(".dot")) {
            values.add(dot.getTranslateY());
        }
        return values;
    }

    private static double lowestOffset(RXDotPulse pulse) {
        double lowest = 0.0;
        for (double offset : offsets(pulse)) {
            lowest = Math.min(lowest, offset);
        }
        return lowest;
    }

    // Rest pose: every dot on the baseline at full size and opacity.
    private static void assertAtRest(RXDotPulse pulse, String label) {
        List<Node> dots = new ArrayList<>(pulse.lookupAll(".dot"));
        assertFalse(dots.isEmpty(), label);
        for (Node dot : dots) {
            assertEquals(0.0, dot.getTranslateY(), 1e-6, label);
            assertEquals(1.0, dot.getScaleX(), 1e-6, label);
            assertEquals(1.0, dot.getScaleY(), 1e-6, label);
            assertEquals(1.0, dot.getOpacity(), 1e-6, label);
        }
    }
}
