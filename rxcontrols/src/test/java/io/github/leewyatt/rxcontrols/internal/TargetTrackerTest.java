package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import javafx.application.Platform;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Tests for {@link TargetTracker}: what counts as no visible part (no target,
 * off the scene, hidden, empty, clipped away, scrolled out of a
 * {@code ScrollPane}, outside the frame's overlay pane), the cut by the clips
 * above the target and by the frame, and the frame's coordinates.
 */
public class TargetTrackerTest {

    private static final double EPS = 1e-9;

    private Stage stage;
    private Pane content;
    private Pane frame;
    private TargetTracker tracker;

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException alreadyRunning) {
            latch.countDown();
        }
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("JavaFX toolkit did not start");
        }
        Platform.setImplicitExit(false);
    }

    @AfterEach
    public void hideStage() throws Exception {
        onFx(() -> {
            if (stage != null) {
                stage.hide();
                stage = null;
            }
        });
    }

    @Test
    public void nothingCanBeSeenOfAMissingHiddenOrEmptyTarget() throws Exception {
        onFx(() -> {
            setUp();
            assertNull(tracker.visibleBounds(null));
            assertNull(tracker.visibleBounds(sized(20.0, 20.0)), "not in a scene");
            Region elsewhere = sized(20.0, 20.0);
            new Scene(new Pane(elsewhere));
            assertNull(tracker.visibleBounds(elsewhere), "in another scene");

            Pane parent = new Pane();
            Region target = at(parent, sized(30.0, 20.0), 10.0, 10.0);
            at(content, parent, 100.0, 100.0);
            layout();
            assertEquals(new Rectangle2D(10.0 + 100.0 - 50.0, 10.0 + 100.0 - 30.0, 30.0, 20.0),
                    tracker.visibleBounds(target), "in the frame's coordinates");
            parent.setVisible(false);
            assertNull(tracker.visibleBounds(target), "a hidden parent");
            parent.setVisible(true);
            target.resize(0.0, 20.0);
            assertNull(tracker.visibleBounds(target), "no area");
        });
    }

    @Test
    public void theClipsAboveTheTargetAndTheFrameCutItsBounds() throws Exception {
        onFx(() -> {
            setUp();
            Pane clipped = new Pane();
            clipped.setClip(new Rectangle(0.0, 0.0, 40.0, 100.0));
            Region target = at(clipped, sized(100.0, 20.0), 10.0, 10.0);
            at(content, clipped, 100.0, 100.0);
            layout();
            assertEquals(new Rectangle2D(10.0 + 100.0 - 50.0, 10.0 + 100.0 - 30.0, 30.0, 20.0),
                    tracker.visibleBounds(target), "cut by the clip of a parent");

            clipped.setClip(new Rectangle(120.0, 0.0, 40.0, 100.0));
            assertNull(tracker.visibleBounds(target), "clipped away");

            Region beyond = at(content, sized(100.0, 20.0), 400.0, 300.0);
            layout();
            assertEquals(new Rectangle2D(350.0, 270.0, 50.0, 20.0), tracker.visibleBounds(beyond),
                    "cut by the frame, 400 x 300 from (50, 30)");
        });
    }

    @Test
    public void aTargetScrolledOutOfAScrollPaneCannotBeSeen() throws Exception {
        onFx(() -> {
            setUp();
            Region top = sized(100.0, 50.0);
            Region bottom = sized(100.0, 50.0);
            VBox list = new VBox(200.0, top, bottom);
            ScrollPane scroll = new ScrollPane(list);
            scroll.setPrefSize(150.0, 100.0);
            at(content, scroll, 100.0, 100.0);
            layout();
            Rectangle2D shown = tracker.visibleBounds(top);
            assertEquals(50.0, shown.getHeight(), EPS);
            assertNull(tracker.visibleBounds(bottom), "below the viewport");
            scroll.setVvalue(1.0);
            layout();
            assertNull(tracker.visibleBounds(top), "scrolled out");
            assertEquals(50.0, tracker.visibleBounds(bottom).getHeight(), EPS);
        });
    }

    @Test
    public void aTargetOutsideTheFramesPaneDoesNotCount() throws Exception {
        onFx(() -> {
            Region outside = sized(20.0, 20.0);
            Pane root = new Pane();
            RXOverlayPane host = new RXOverlayPane(new Pane());
            frame = new Pane();
            ((Pane) host.getContent()).getChildren().add(frame);
            frame.resize(400.0, 300.0);
            root.getChildren().addAll(host, outside);
            stage = new Stage();
            stage.setScene(new Scene(root, 800.0, 600.0));
            stage.show();
            tracker = new TargetTracker(frame);
            layout();
            assertNull(tracker.visibleBounds(outside), "in the same scene, outside the pane");
            assertNull(new TargetTracker(sized(10.0, 10.0)).visibleBounds(outside), "a frame without a pane");
        });
    }

    // ==================== Helpers ====================

    // A frame of 400 x 300 at (50, 30) inside an overlay pane, and the
    // pane's content to put targets in.
    private void setUp() {
        content = new Pane();
        frame = new Pane();
        frame.resizeRelocate(50.0, 30.0, 400.0, 300.0);
        frame.setManaged(false);
        content.getChildren().add(frame);
        stage = new Stage();
        stage.setScene(new Scene(new RXOverlayPane(content), 800.0, 600.0));
        stage.show();
        tracker = new TargetTracker(frame);
    }

    private void layout() {
        stage.getScene().getRoot().applyCss();
        stage.getScene().getRoot().layout();
    }

    private static Region sized(double width, double height) {
        Region region = new Region();
        region.setPrefSize(width, height);
        region.resize(width, height);
        return region;
    }

    private static <T extends Region> T at(Pane parent, T node, double x, double y) {
        node.relocate(x, y);
        parent.getChildren().add(node);
        return node;
    }

    private static void onFx(Runnable body) throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                body.run();
            } catch (Throwable t) {
                failure.set(t);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(20, TimeUnit.SECONDS)) {
            throw new AssertionError("FX thread did not run the test body");
        }
        if (failure.get() != null) {
            throw new AssertionError(failure.get());
        }
    }
}
