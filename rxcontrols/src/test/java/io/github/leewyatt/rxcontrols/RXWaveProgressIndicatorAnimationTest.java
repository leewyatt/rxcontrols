package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.skins.RXWaveProgressIndicatorSkin;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.property.DoubleProperty;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests RXWaveProgressIndicator's animations with real pulses: invalid cycle and
 * transition durations build no animation and hold a fixed water level, the frame
 * timer stops when nothing moves, and a breathing animation stopped from an
 * earlier animation's callback cannot overwrite the new level. The water level and
 * the timer state are private to the skin and read by reflection. Everything runs
 * on the FX thread.
 */
public class RXWaveProgressIndicatorAnimationTest {

    private static final double EPSILON = 0.01;

    private static final Duration[] INVALID_DURATIONS = {
            null, Duration.ZERO, Duration.millis(-100.0), Duration.UNKNOWN, Duration.INDEFINITE
    };

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    @Test
    public void leavingIndeterminateFromAnEarlierAnimationKeepsTheNewLevel() throws Exception {
        // An application Timeline that started before the indicator's own one reports
        // progress again. The indicator's stopped breathing Timeline still gets this
        // frame's pulse; with no transition its write would stay as the water level.
        RXWaveProgressIndicator indicator = PulseTestSupport.onFx(() -> {
            RXWaveProgressIndicator created = new RXWaveProgressIndicator(0.5);
            created.setProgressTransitionDuration(null);
            return created;
        });
        Stage stage = PulseTestSupport.onFx(() -> {
            Stage shown = PulseTestSupport.show(new StackPane(indicator));
            Timeline poll = new Timeline(new KeyFrame(Duration.millis(300.0),
                    event -> indicator.setProgress(0.5)));
            poll.play();
            indicator.setProgress(ProgressIndicator.INDETERMINATE_PROGRESS);
            return shown;
        });
        try {
            PulseTestSupport.waitPulses(700L);
            double level = PulseTestSupport.onFx(() -> displayedProgress(indicator));
            assertEquals(0.5, level, EPSILON);
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    @Test
    public void invalidCycleDurationsHoldTheRestingLevel() throws Exception {
        RXWaveProgressIndicator indicator = PulseTestSupport.onFx(
                () -> new RXWaveProgressIndicator(ProgressIndicator.INDETERMINATE_PROGRESS));
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(indicator)));
        try {
            for (Duration invalid : INVALID_DURATIONS) {
                PulseTestSupport.runFx(() -> indicator.setIndeterminateCycleDuration(Duration.millis(1500.0)));
                PulseTestSupport.waitPulses(150L);
                PulseTestSupport.runFx(() -> indicator.setIndeterminateCycleDuration(invalid));
                PulseTestSupport.waitPulses(150L);
                double level = PulseTestSupport.onFx(() -> displayedProgress(indicator));
                assertEquals(0.5, level, EPSILON, "cycle " + invalid);
            }
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    @Test
    public void frameTimerStopsWhenNothingIsLeftToAnimate() throws Exception {
        RXWaveProgressIndicator indicator = PulseTestSupport.onFx(() -> {
            RXWaveProgressIndicator created = new RXWaveProgressIndicator(ProgressIndicator.INDETERMINATE_PROGRESS);
            created.setIndeterminateCycleDuration(Duration.ZERO);
            created.setWaveCycleDuration(Duration.ZERO);
            return created;
        });
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(indicator)));
        try {
            PulseTestSupport.waitPulses(300L);
            boolean running = PulseTestSupport.onFx(() -> waveTimerRunning(indicator));
            assertFalse(running, "a static surface needs no frame timer");

            PulseTestSupport.runFx(() -> indicator.setIndeterminateCycleDuration(Duration.millis(1500.0)));
            PulseTestSupport.waitPulses(150L);
            running = PulseTestSupport.onFx(() -> waveTimerRunning(indicator));
            assertTrue(running, "the breathing level keeps the timer running");
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    @Test
    public void invalidTransitionDurationsJumpToTheTarget() throws Exception {
        RXWaveProgressIndicator indicator = PulseTestSupport.onFx(() -> new RXWaveProgressIndicator(0.2));
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(indicator)));
        try {
            PulseTestSupport.runFx(() -> {
                try {
                    for (Duration invalid : INVALID_DURATIONS) {
                        indicator.setProgressTransitionDuration(invalid);
                        indicator.setProgress(0.25);
                        assertEquals(0.25, displayedProgress(indicator), EPSILON, "transition " + invalid);
                        indicator.setProgress(0.75);
                        assertEquals(0.75, displayedProgress(indicator), EPSILON, "transition " + invalid);
                    }
                } catch (ReflectiveOperationException ex) {
                    throw new AssertionError(ex);
                }
            });
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    private static double displayedProgress(RXWaveProgressIndicator indicator) throws ReflectiveOperationException {
        Field field = RXWaveProgressIndicatorSkin.class.getDeclaredField("displayedProgress");
        field.setAccessible(true);
        return ((DoubleProperty) field.get(indicator.getSkin())).get();
    }

    private static boolean waveTimerRunning(RXWaveProgressIndicator indicator) throws ReflectiveOperationException {
        Field field = RXWaveProgressIndicatorSkin.class.getDeclaredField("waveTimerRunning");
        field.setAccessible(true);
        return field.getBoolean(indicator.getSkin());
    }
}
