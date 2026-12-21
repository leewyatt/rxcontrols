package io.github.leewyatt.rxcontrols;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Behavior tests for {@link RXBarSpinner} with real pulses: the bar animation drives
 * {@code scaleY}/{@code translateY} transforms, not per-frame layout geometry
 * (otherwise it forces its parent and the whole ancestor chain to relayout on every
 * pulse); invalid cycle durations build no animation and hold the resting pose, also
 * when the animation is stopped from an earlier animation's callback; a hidden
 * spinner pauses; and the spinner reports itself to assistive technology.
 */
public class RXBarSpinnerTest {

    /** Parent that counts how many times it runs a layout pass. */
    private static final class CountingPane extends Pane {
        final AtomicInteger layoutPasses = new AtomicInteger();

        @Override
        protected void layoutChildren() {
            layoutPasses.incrementAndGet();
            super.layoutChildren();
        }
    }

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
        assertTrue(RXBarSpinner.getClassCssMetaData().stream()
                .anyMatch(meta -> "-fx-skin".equals(meta.getProperty())));
    }

    /**
     * A running spinner animates its bars via transforms, so its parent must NOT be
     * relaid out on every pulse. Pre-fix the per-frame {@code resizeRelocate}
     * escalated {@code requestParentLayout()} ~60x/sec onto the parent.
     */
    @Test
    public void animationDoesNotForceParentRelayoutEveryPulse() throws Exception {
        CountingPane parent = new CountingPane();
        Stage[] stageRef = new Stage[1];

        CountDownLatch shown = new CountDownLatch(1);
        Platform.runLater(() -> {
            RXBarSpinner spinner = new RXBarSpinner(RXBarSpinner.AnimationMode.WAVE);
            spinner.setBarCount(7);
            spinner.setCycleDuration(Duration.millis(400.0));
            parent.getChildren().add(spinner);
            Stage stage = new Stage();
            stage.setScene(new Scene(parent, 400, 300));
            stage.show();
            stageRef[0] = stage;
            shown.countDown();
        });
        if (!shown.await(10, TimeUnit.SECONDS)) {
            throw new AssertionError("scene not shown (no display?)");
        }

        // Let the initial layout + CSS settle (a few passes are expected here).
        Thread.sleep(700);
        int baseline = parent.layoutPasses.get();

        // Now the spinner is animating. Over the next ~1.2 s the parent must stay
        // essentially idle; the bug produced ~60 passes/sec (≈70+ over this window).
        Thread.sleep(1200);
        int duringAnimation = parent.layoutPasses.get() - baseline;

        CountDownLatch closed = new CountDownLatch(1);
        Platform.runLater(() -> {
            stageRef[0].close();
            closed.countDown();
        });
        closed.await(2, TimeUnit.SECONDS);

        assertTrue(duringAnimation < 6,
                "spinner animation forced parent relayout " + duringAnimation
                        + " times in ~1.2s (expected near 0; the storm produced ~70+)");
    }

    // ==================== Resting pose ====================

    @Test
    public void stoppingFromAnEarlierAnimationLeavesTheBarsAtRest() throws Exception {
        // An application Timeline that started before the spinner's own one ends the
        // loading phase by switching the animation off. The spinner's stopped Timeline
        // still gets this frame's pulse; its write must not leave a wave on the bars.
        RXBarSpinner spinner = PulseTestSupport.onFx(RXBarSpinner::new);
        Stage stage = PulseTestSupport.onFx(() -> {
            Timeline loading = new Timeline(new KeyFrame(Duration.millis(300.0),
                    event -> spinner.setCycleDuration(null)));
            loading.play();
            return PulseTestSupport.show(new StackPane(spinner));
        });
        try {
            PulseTestSupport.waitPulses(700L);
            PulseTestSupport.runFx(() -> assertAtRest(spinner, "after stopping"));
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    @Test
    public void invalidCycleDurationsHoldTheRestingPose() throws Exception {
        RXBarSpinner spinner = PulseTestSupport.onFx(RXBarSpinner::new);
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(spinner)));
        try {
            for (Duration invalid : INVALID_DURATIONS) {
                PulseTestSupport.runFx(() -> spinner.setCycleDuration(Duration.millis(1000.0)));
                PulseTestSupport.waitPulses(150L);
                PulseTestSupport.runFx(() -> {
                    assertNotEquals(restScale(spinner), maxScale(spinner), "a valid cycle moves the bars");
                    spinner.setCycleDuration(invalid);
                });
                PulseTestSupport.waitPulses(150L);
                List<Double> rest = PulseTestSupport.onFx(() -> {
                    assertAtRest(spinner, "cycle " + invalid);
                    return scales(spinner);
                });
                PulseTestSupport.waitPulses(100L);
                assertEquals(rest, PulseTestSupport.onFx(() -> scales(spinner)), "cycle " + invalid);
            }
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    @Test
    public void hiddenSpinnerPausesAndResumesWhenShown() throws Exception {
        RXBarSpinner spinner = PulseTestSupport.onFx(RXBarSpinner::new);
        StackPane holder = PulseTestSupport.onFx(() -> new StackPane(spinner));
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(holder)));
        try {
            PulseTestSupport.waitPulses(150L);
            List<Double> paused = PulseTestSupport.onFx(() -> {
                holder.setVisible(false);
                return scales(spinner);
            });
            PulseTestSupport.waitPulses(200L);
            assertEquals(paused, PulseTestSupport.onFx(() -> scales(spinner)), "hidden bars do not move");

            PulseTestSupport.runFx(() -> holder.setVisible(true));
            PulseTestSupport.waitPulses(200L);
            assertNotEquals(paused, PulseTestSupport.onFx(() -> scales(spinner)), "shown bars move again");
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    // ==================== Accessibility ====================

    @Test
    public void announcesItselfAsABusyIndicator() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXBarSpinner spinner = new RXBarSpinner();
            assertEquals(AccessibleRole.PROGRESS_INDICATOR, spinner.getAccessibleRole());
            assertEquals(Boolean.TRUE, spinner.queryAccessibleAttribute(AccessibleAttribute.INDETERMINATE));
        });
    }

    // ==================== Helpers ====================

    private static List<Double> scales(RXBarSpinner spinner) {
        List<Double> values = new ArrayList<>();
        for (Node bar : spinner.lookupAll(".bar")) {
            values.add(bar.getScaleY());
        }
        return values;
    }

    // Rest pose: every bar at its minimum height, a fixed fraction of the peak.
    private static double restScale(RXBarSpinner spinner) {
        return spinner.getMinBarHeightRatio();
    }

    private static double maxScale(RXBarSpinner spinner) {
        double max = 0.0;
        for (double scale : scales(spinner)) {
            max = Math.max(max, scale);
        }
        return max;
    }

    private static void assertAtRest(RXBarSpinner spinner, String label) {
        List<Double> values = scales(spinner);
        assertFalse(values.isEmpty(), label);
        for (double scale : values) {
            assertEquals(restScale(spinner), scale, 1e-6, label);
        }
    }
}
