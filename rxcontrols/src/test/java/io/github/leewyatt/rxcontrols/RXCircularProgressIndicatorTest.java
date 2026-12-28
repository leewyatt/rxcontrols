package io.github.leewyatt.rxcontrols;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Arc;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Tests that RXCircularProgressIndicator passes its track and progress paints
 * straight to the arcs, so {@code null} draws no ring.
 */
public class RXCircularProgressIndicatorTest {

    /**
     * Starts the JavaFX toolkit before loading Control subclasses.
     *
     * @throws InterruptedException if the startup wait is interrupted
     */
    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException ex) {
            latch.countDown();
        }
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("JavaFX toolkit did not start");
        }
    }

    @Test
    public void nullStrokesDrawNoRing() {
        RXCircularProgressIndicator indicator = laidOutIndicator();
        try {
            Arc track = (Arc) indicator.lookup(".track-arc");
            Arc progress = (Arc) indicator.lookup(".progress-arc");

            indicator.setTrackStroke(null);
            indicator.setProgressStroke(null);

            assertNull(indicator.getTrackStroke());
            assertNull(indicator.getProgressStroke());
            assertNull(track.getStroke());
            assertNull(progress.getStroke());

            indicator.setTrackStroke(Color.RED);
            indicator.setProgressStroke(Color.BLUE);

            assertEquals(Color.RED, track.getStroke());
            assertEquals(Color.BLUE, progress.getStroke());
        } finally {
            indicator.getSkin().dispose();
        }
    }

    @Test
    public void nullInCssHidesTheTrack() {
        RXCircularProgressIndicator indicator = laidOutIndicator();
        try {
            indicator.setStyle("-rx-track-stroke: null;");
            indicator.applyCss();

            Arc track = (Arc) indicator.lookup(".track-arc");
            assertNull(indicator.getTrackStroke());
            assertNull(track.getStroke());
        } finally {
            indicator.getSkin().dispose();
        }
    }

    private static RXCircularProgressIndicator laidOutIndicator() {
        RXCircularProgressIndicator indicator = new RXCircularProgressIndicator(0.4);
        StackPane root = new StackPane(indicator);
        new Scene(root, 200.0, 200.0);
        root.applyCss();
        root.layout();
        return indicator;
    }
}
