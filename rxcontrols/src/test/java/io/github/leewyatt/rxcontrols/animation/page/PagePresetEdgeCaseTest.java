package io.github.leewyatt.rxcontrols.animation.page;

import javafx.animation.Animation;
import javafx.application.Platform;
import javafx.geometry.Orientation;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.effect.PerspectiveTransform;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * Tests page transition presets on a content pane laid out by hand: a color
 * layer that follows the pane as it grows, settings changed during a
 * transition, zero-sized panes, a missing next page, reuse after dispose and
 * focal-length limits.
 */
public class PagePresetEdgeCaseTest {

    private static final Duration DURATION = Duration.millis(400.0);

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
    }

    /** Two pages in a content pane laid out by hand. */
    private static final class Fixture {
        final StackPane contentPane = new StackPane();
        final Region current = new Region();
        final Region next = new Region();
        final TransitionContext context;

        Fixture(double width, double height) {
            contentPane.getChildren().addAll(next, current);
            resize(width, height);
            context = new TransitionContext(current, next, 0, 1, 2, TransitionDirection.FORWARD,
                    DURATION, contentPane, index -> null);
        }

        void resize(double width, double height) {
            contentPane.resize(width, height);
            current.resize(width, height);
            next.resize(width, height);
        }
    }

    private static <T> T onFx(Callable<T> task) throws Exception {
        FutureTask<T> future = new FutureTask<>(task);
        Platform.runLater(future);
        try {
            return future.get(5, TimeUnit.SECONDS);
        } catch (ExecutionException e) {
            if (e.getCause() instanceof Error error) {
                throw error;
            }
            throw e;
        }
    }

    // Pauses the animation at a share of its length, as a pulse would leave it.
    private static void seek(Animation animation, double share) {
        animation.play();
        animation.pause();
        animation.jumpTo(DURATION.multiply(share));
    }

    // ==================== AnimDipToColor ====================

    @Test
    public void dipToColorLayerFollowsThePaneAsItGrows() throws Exception {
        double[] size = onFx(() -> {
            Fixture fixture = new Fixture(14.0, 17.0);
            Animation animation = new AnimDipToColor().getAnimation(fixture.context);
            seek(animation, 0.1);
            fixture.resize(211.0, 20.0);
            animation.jumpTo(DURATION.multiply(0.2));
            Rectangle layer = null;
            for (Node child : fixture.contentPane.getChildren()) {
                if (child instanceof Rectangle rectangle) {
                    layer = rectangle;
                }
            }
            double[] result = {layer.getWidth(), layer.getHeight()};
            animation.stop();
            return result;
        });
        assertEquals(211.0, size[0]);
        assertEquals(20.0, size[1]);
    }

    // ==================== Settings changed during a transition ====================

    @Test
    public void gridOrBladesEnlargedDuringATransitionKeepThisTransitionsCount() throws Exception {
        List<Throwable> errors = onFx(() -> withUncaughtHandler(() -> {
            Fixture fixture = new Fixture(400.0, 300.0);
            AnimSerpentine serpentine = new AnimSerpentine(4, 6);
            Animation animation = serpentine.getAnimation(fixture.context);
            seek(animation, 0.2);
            serpentine.setRows(8);
            serpentine.setCols(8);
            animation.jumpTo(DURATION.multiply(0.5));
            assertEquals(12, ((Group) fixture.next.getClip()).getChildren().size());
            animation.stop();

            fixture = new Fixture(400.0, 300.0);
            AnimSpiralTiles spiral = new AnimSpiralTiles(4, 6);
            animation = spiral.getAnimation(fixture.context);
            seek(animation, 0.2);
            spiral.setRows(8);
            spiral.setCols(8);
            animation.jumpTo(DURATION.multiply(0.5));
            assertEquals(12, ((Group) fixture.next.getClip()).getChildren().size());
            animation.stop();

            fixture = new Fixture(400.0, 300.0);
            AnimPinwheel pinwheel = new AnimPinwheel(4);
            animation = pinwheel.getAnimation(fixture.context);
            seek(animation, 0.2);
            pinwheel.setBladeCount(8);
            animation.jumpTo(DURATION.multiply(0.5));
            animation.stop();
        }));
        assertEquals(List.of(), errors);
    }

    // ==================== Clip nodes reused across frames ====================

    @Test
    public void framesReuseTheClipNodeOfTheTransition() throws Exception {
        onFx(() -> {
            PageAnimation[] presets = {new AnimPeel(), new AnimSerpentine(), new AnimSpiralTiles()};
            for (PageAnimation preset : presets) {
                Fixture fixture = new Fixture(400.0, 300.0);
                Animation animation = preset.getAnimation(fixture.context);
                Region clipped = preset instanceof AnimPeel ? fixture.current : fixture.next;
                seek(animation, 0.3);
                Node first = clipped.getClip();
                animation.jumpTo(DURATION.multiply(0.6));
                assertSame(first, clipped.getClip(), preset.getClass().getSimpleName());
                animation.stop();
            }
            return null;
        });
    }

    // ==================== Zero-sized pane ====================

    @Test
    public void shatterDelaysStayFiniteOnAZeroSizedPane() {
        List<double[]> triangles = List.of(new double[]{0.0, 0.0, 0.0, 0.0, 0.0, 0.0});
        double[] dx = new double[1];
        double[] dy = new double[1];
        double[] delays = new double[1];
        for (boolean forward : new boolean[]{true, false}) {
            new AnimShatter().computeFlightData(triangles, 0.0, 300.0, forward, 240.0,
                    dx, dy, delays, new Random(1L));
            assertEquals(0.0, delays[0]);
        }
        new AnimShatterRadial().computeFlightData(triangles, 0.0, 0.0, true, 0.0,
                dx, dy, delays, new Random(1L));
        assertEquals(0.0, delays[0]);
    }

    // ==================== Missing next page ====================

    @Test
    public void slideWithoutANextPageMovesTheCurrentPageOut() throws Exception {
        double[] translate = onFx(() -> {
            Fixture fixture = new Fixture(400.0, 300.0);
            TransitionContext context = new TransitionContext(fixture.current, null, 0, 1, 2,
                    TransitionDirection.FORWARD, DURATION, fixture.contentPane, index -> null);
            AnimSlide slide = new AnimSlide();
            Animation animation = slide.getAnimation(context);
            seek(animation, 0.5);
            double halfway = fixture.current.getTranslateX();
            slide.jumpToEnd();
            return new double[]{halfway, fixture.current.getTranslateX()};
        });
        assertEquals(-200.0, translate[0], 1e-9);
        assertEquals(0.0, translate[1]);
    }

    // ==================== Focal length limits ====================

    @Test
    public void cubeFocalLengthAtOrBelowTheLimitProjectsLikeTheDefault() throws Exception {
        onFx(() -> {
            for (Orientation orientation : Orientation.values()) {
                double[] expected = cubeCornersHalfway(orientation, 2.0);
                for (double factor : new double[]{0.5, 0.3, Double.NaN, Double.POSITIVE_INFINITY}) {
                    assertArrayEquals(expected, cubeCornersHalfway(orientation, factor),
                            orientation + " " + factor);
                }
            }
            return null;
        });
    }

    private static double[] cubeCornersHalfway(Orientation orientation, double focalLengthFactor) {
        Fixture fixture = new Fixture(400.0, 300.0);
        AnimCube cube = new AnimCube(orientation);
        cube.setFocalLengthFactor(focalLengthFactor);
        Animation animation = cube.getAnimation(fixture.context);
        seek(animation, 0.5);
        PerspectiveTransform pt = (PerspectiveTransform) fixture.current.getEffect();
        double[] corners = {pt.getUlx(), pt.getUly(), pt.getUrx(), pt.getUry(),
            pt.getLrx(), pt.getLry(), pt.getLlx(), pt.getLly()};
        animation.stop();
        return corners;
    }

    // ==================== Reuse after dispose ====================

    @Test
    public void disposedPresetStillRevealsWhenUsedAgain() throws Exception {
        onFx(() -> {
            PageAnimation[] presets = {new AnimBlinds(), new AnimCircles(), new AnimCorner(), new AnimCross()};
            for (PageAnimation preset : presets) {
                String name = preset.getClass().getSimpleName();
                String[] fresh = clipCoverages(preset);
                assertNotEquals(fresh[0], fresh[1], name);
                preset.dispose();
                String[] reused = clipCoverages(preset);
                assertNotEquals(reused[0], reused[1], name + " after dispose");
            }
            return null;
        });
    }

    // How much of each page its clip shows at 20% and at 80% of a transition, which then ends.
    private static String[] clipCoverages(PageAnimation preset) {
        Fixture fixture = new Fixture(400.0, 300.0);
        Animation animation = preset.getAnimation(fixture.context);
        seek(animation, 0.2);
        String early = clipCoverage(fixture.current) + " / " + clipCoverage(fixture.next);
        animation.jumpTo(DURATION.multiply(0.8));
        String late = clipCoverage(fixture.current) + " / " + clipCoverage(fixture.next);
        preset.jumpToEnd();
        return new String[]{early, late};
    }

    // The share of a 40 x 30 sample grid inside the page's clip; "none" without a clip.
    private static String clipCoverage(Node page) {
        Node clip = page.getClip();
        if (clip == null) {
            return "none";
        }
        int inside = 0;
        for (int x = 0; x < 40; x++) {
            for (int y = 0; y < 30; y++) {
                if (clip.contains(x * 10.0 + 5.0, y * 10.0 + 5.0)) {
                    inside++;
                }
            }
        }
        return inside + "/1200";
    }

    // Runs the body, collecting what listeners report to the uncaught exception handler.
    private static List<Throwable> withUncaughtHandler(Runnable body) {
        List<Throwable> errors = new ArrayList<>();
        Thread thread = Thread.currentThread();
        Thread.UncaughtExceptionHandler previous = thread.getUncaughtExceptionHandler();
        thread.setUncaughtExceptionHandler((t, e) -> errors.add(e));
        try {
            body.run();
        } finally {
            thread.setUncaughtExceptionHandler(previous);
        }
        return errors;
    }
}
