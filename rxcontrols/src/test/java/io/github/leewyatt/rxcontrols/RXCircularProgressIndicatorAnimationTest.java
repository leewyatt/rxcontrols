package io.github.leewyatt.rxcontrols;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Arc;
import javafx.scene.transform.Rotate;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Tests RXCircularProgressIndicator's animations with real pulses: invalid cycle
 * and transition durations build no animation and hold a fixed pose, and an
 * indeterminate animation stopped from an earlier animation's callback cannot
 * leave its last frame on the arc. Everything runs on the FX thread.
 */
public class RXCircularProgressIndicatorAnimationTest {

    private static final double EPSILON = 0.01;

    private static final Duration[] INVALID_DURATIONS = {
            null, Duration.ZERO, Duration.millis(-100.0), Duration.UNKNOWN, Duration.INDEFINITE
    };

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    @Test
    public void leavingIndeterminateFromAnEarlierAnimationRestoresTheArc() throws Exception {
        // An application Timeline that started before the indicator's own one polls a
        // task and reports the same 50% it reported before the indeterminate phase. The
        // indicator's stopped Timeline still gets this frame's pulse; its write must not
        // stick, because a 0.5 -> 0.5 tween never redraws the arc.
        RXCircularProgressIndicator indicator = PulseTestSupport.onFx(() -> new RXCircularProgressIndicator(0.5));
        Stage stage = PulseTestSupport.onFx(() -> {
            Stage shown = PulseTestSupport.show(new StackPane(indicator));
            Timeline poll = new Timeline(new KeyFrame(Duration.millis(300.0),
                    event -> indicator.setProgress(0.5)));
            poll.play();
            indicator.setProgress(ProgressIndicator.INDETERMINATE_PROGRESS);
            return shown;
        });
        try {
            PulseTestSupport.waitPulses(900L);
            PulseTestSupport.runFx(() -> {
                Arc progress = (Arc) indicator.lookup(".progress-arc");
                assertEquals(-180.0, progress.getLength(), EPSILON);
                assertEquals(indicator.getStartAngle(), progress.getStartAngle(), EPSILON);
                assertEquals(0.0, spin(progress).getAngle(), EPSILON);
            });
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    @Test
    public void invalidCycleDurationsHoldTheRestingPose() throws Exception {
        RXCircularProgressIndicator indicator = PulseTestSupport.onFx(
                () -> new RXCircularProgressIndicator(ProgressIndicator.INDETERMINATE_PROGRESS));
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(indicator)));
        try {
            for (Duration invalid : INVALID_DURATIONS) {
                PulseTestSupport.runFx(() -> indicator.setIndeterminateCycleDuration(Duration.millis(1500.0)));
                PulseTestSupport.waitPulses(150L);
                PulseTestSupport.runFx(() -> {
                    Arc progress = (Arc) indicator.lookup(".progress-arc");
                    assertNotEquals(0.0, spin(progress).getAngle(), "a valid cycle spins the arc");
                    indicator.setIndeterminateCycleDuration(invalid);
                });
                PulseTestSupport.waitPulses(150L);
                PulseTestSupport.runFx(() -> {
                    Arc progress = (Arc) indicator.lookup(".progress-arc");
                    String label = "cycle " + invalid;
                    assertEquals(-12.0, progress.getLength(), EPSILON, label);
                    assertEquals(indicator.getStartAngle(), progress.getStartAngle(), EPSILON, label);
                    assertEquals(0.0, spin(progress).getAngle(), EPSILON, label);
                });
            }
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    @Test
    public void invalidTransitionDurationsJumpToTheTarget() throws Exception {
        RXCircularProgressIndicator indicator = PulseTestSupport.onFx(() -> new RXCircularProgressIndicator(0.2));
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(indicator)));
        try {
            PulseTestSupport.runFx(() -> {
                Arc progress = (Arc) indicator.lookup(".progress-arc");
                for (Duration invalid : INVALID_DURATIONS) {
                    indicator.setProgressTransitionDuration(invalid);
                    indicator.setProgress(0.25);
                    assertEquals(-90.0, progress.getLength(), EPSILON, "transition " + invalid);
                    indicator.setProgress(0.75);
                    assertEquals(-270.0, progress.getLength(), EPSILON, "transition " + invalid);
                }
            });
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    private static Rotate spin(Arc progress) {
        return (Rotate) progress.getTransforms().get(0);
    }
}
