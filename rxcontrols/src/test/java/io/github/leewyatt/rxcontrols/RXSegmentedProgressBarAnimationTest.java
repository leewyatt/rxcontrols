package io.github.leewyatt.rxcontrols;

import javafx.scene.Node;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests RXSegmentedProgressBar's animations with real pulses: invalid cycle and
 * transition durations build no animation, so the indeterminate bar stays empty and
 * a progress change shows its target at once. Everything runs on the FX thread.
 */
public class RXSegmentedProgressBarAnimationTest {

    private static final double EPSILON = 0.01;

    private static final Duration[] INVALID_DURATIONS = {
            null, Duration.ZERO, Duration.millis(-100.0), Duration.UNKNOWN, Duration.INDEFINITE
    };

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    @Test
    public void invalidCycleDurationsLeaveTheBarEmpty() throws Exception {
        RXSegmentedProgressBar bar = PulseTestSupport.onFx(
                () -> new RXSegmentedProgressBar(ProgressIndicator.INDETERMINATE_PROGRESS));
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(bar)));
        try {
            for (Duration invalid : INVALID_DURATIONS) {
                PulseTestSupport.runFx(() -> bar.setIndeterminateCycleDuration(Duration.millis(1500.0)));
                PulseTestSupport.waitPulses(200L);
                PulseTestSupport.runFx(() -> {
                    assertTrue(filledWidth(bar) > 0.0, "a valid cycle moves a band across the bar");
                    bar.setIndeterminateCycleDuration(invalid);
                });
                PulseTestSupport.waitPulses(150L);
                PulseTestSupport.runFx(() -> assertEquals(0.0, filledWidth(bar), EPSILON, "cycle " + invalid));
            }
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    @Test
    public void invalidTransitionDurationsJumpToTheTarget() throws Exception {
        RXSegmentedProgressBar bar = PulseTestSupport.onFx(() -> new RXSegmentedProgressBar(0.0));
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(bar)));
        try {
            PulseTestSupport.waitPulses(100L);
            PulseTestSupport.runFx(() -> {
                for (Duration invalid : INVALID_DURATIONS) {
                    bar.setProgressTransitionDuration(invalid);
                    bar.setProgress(1.0);
                    assertTrue(filledWidth(bar) > 0.0, "transition " + invalid);
                    bar.setProgress(0.0);
                    assertEquals(0.0, filledWidth(bar), EPSILON, "transition " + invalid);
                }
            });
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    private static double filledWidth(RXSegmentedProgressBar bar) {
        double total = 0.0;
        for (Node fill : bar.lookupAll(".fill")) {
            if (fill.isVisible()) {
                total += ((Rectangle) fill.getClip()).getWidth();
            }
        }
        return total;
    }
}
