package io.github.leewyatt.rxcontrols.animation.page;

import io.github.leewyatt.rxcontrols.RXTransitionLabel;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests the snapshot-based page transition presets in a host that sizes to
 * its content: an RXTransitionLabel in an HBox, in a showing window with real
 * pulses. Taking the snapshot lays the scene out, which resizes the label to
 * the incoming text, so the snapshot pieces must be cut at the size after that
 * layout; the text changes that follow must keep transitioning to the new text.
 * Also tests that the resize guard of an application preset, installed before
 * its snapshot, does not run the previous transition's finish action again.
 */
public class PagePresetSnapshotSizeTest {

    private static final String SHORT_TEXT = "ab";
    private static final String LONG_TEXT =
            "A much longer line of text that widens the label by several hundred pixels";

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
        // Each test hides its window before the next one shows a new one. With
        // implicit exit on, the toolkit shuts down if it goes idle in that gap,
        // and every later runLater is silently dropped.
        Platform.setImplicitExit(false);
    }

    static Stream<Arguments> snapshotPresets() {
        return Stream.of(
                preset("AnimAccordion", AnimAccordion::new),
                preset("AnimBarn", AnimBarn::new),
                preset("AnimCascade", AnimCascade::new),
                preset("AnimDissolve", AnimDissolve::new),
                preset("AnimDomino", AnimDomino::new),
                preset("AnimGlitch", AnimGlitch::new),
                preset("AnimHoneycomb", AnimHoneycomb::new),
                preset("AnimLouver", AnimLouver::new),
                preset("AnimMelt", AnimMelt::new),
                preset("AnimMosaic", AnimMosaic::new),
                preset("AnimPixelate", AnimPixelate::new),
                preset("AnimRandomTiles", AnimRandomTiles::new),
                preset("AnimShatter", AnimShatter::new),
                preset("AnimShatterRadial", AnimShatterRadial::new),
                preset("AnimShred", AnimShred::new),
                preset("AnimSpinStrips", AnimSpinStrips::new),
                preset("AnimSplit", AnimSplit::new),
                preset("AnimWind", AnimWind::new));
    }

    private static Arguments preset(String name, Supplier<PageAnimation> factory) {
        return Arguments.of(Named.of(name, factory));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("snapshotPresets")
    public void piecesFollowTheSnapshotLayoutAndLaterChangesKeepTransitioning(
            Supplier<PageAnimation> factory) throws Exception {
        assertEquals(List.of(), changeTextThreeTimes(factory.get()));
    }

    @Test
    public void guardInstalledBeforeTheSnapshotDoesNotRunTheLastFinishAgain() throws Exception {
        GuardFirstPreset preset = new GuardFirstPreset();

        List<String> problems = changeTextThreeTimes(preset);

        problems.addAll(preset.staleFinishes);
        assertEquals(List.of(), problems);
    }

    // Changes the text long, short, long in a showing window, waiting for each
    // transition to end, and returns what went wrong.
    private static List<String> changeTextThreeTimes(PageAnimation animation) throws Exception {
        List<Throwable> errors = new ArrayList<>();
        List<String> problems = new ArrayList<>();
        Thread.UncaughtExceptionHandler[] previousHandler = new Thread.UncaughtExceptionHandler[1];
        Stage[] stage = new Stage[1];
        RXTransitionLabel label = onFx(() -> {
            previousHandler[0] = Thread.currentThread().getUncaughtExceptionHandler();
            Thread.currentThread().setUncaughtExceptionHandler((t, e) -> errors.add(e));
            RXTransitionLabel created = new RXTransitionLabel(SHORT_TEXT);
            created.setAnimation(animation);
            created.setAnimationDuration(Duration.millis(100.0));
            stage[0] = new Stage();
            stage[0].setScene(new Scene(new HBox(created), 900.0, 100.0));
            stage[0].show();
            return created;
        });
        try {
            // Pulses lay the window out at the short text first.
            Thread.sleep(100L);
            int round = 0;
            for (String text : List.of(LONG_TEXT, SHORT_TEXT, LONG_TEXT)) {
                round++;
                // Measured in the same task as setText: the pieces as built, before any pulse.
                String cut = onFx(() -> {
                    label.setText(text);
                    return checkPieces(label);
                });
                if (cut != null) {
                    problems.add("change " + round + ": " + cut);
                }
                awaitSettled(label);
                String shown = onFx(() -> visibleText(label));
                if (!text.equals(shown)) {
                    problems.add("change " + round + ": shows " + shown);
                }
            }
        } finally {
            onFx(() -> {
                stage[0].hide();
                Thread.currentThread().setUncaughtExceptionHandler(previousHandler[0]);
                return null;
            });
        }
        for (Throwable error : errors) {
            problems.add("uncaught " + error);
        }
        return problems;
    }

    // The snapshot pieces the preset added to the content pane must cover the
    // pane as laid out by the snapshot, not the size it had before.
    private static String checkPieces(RXTransitionLabel label) {
        StackPane pages = (StackPane) label.lookup(".pages");
        double maxX = 0.0;
        double maxY = 0.0;
        int pieces = 0;
        for (Node child : pages.getChildren()) {
            if (child instanceof ImageView) {
                Bounds bounds = child.getBoundsInParent();
                maxX = Math.max(maxX, bounds.getMaxX());
                maxY = Math.max(maxY, bounds.getMaxY());
                pieces++;
            }
        }
        if (pieces == 0) {
            return "no snapshot pieces";
        }
        if (Math.abs(maxX - pages.getWidth()) > 1.0 || Math.abs(maxY - pages.getHeight()) > 1.0) {
            return String.format("pieces span %.1f x %.1f of a %.1f x %.1f pane",
                    maxX, maxY, pages.getWidth(), pages.getHeight());
        }
        return null;
    }

    private static String visibleText(RXTransitionLabel label) {
        StackPane pages = (StackPane) label.lookup(".pages");
        StringBuilder shown = new StringBuilder();
        for (Node child : pages.getChildren()) {
            if (child.isVisible() && child.getStyleClass().contains("page")) {
                if (shown.length() > 0) {
                    shown.append(" | ");
                }
                shown.append(((Label) ((StackPane) child).getChildren().get(0)).getText());
            }
        }
        return shown.length() == 0 ? null : shown.toString();
    }

    private static void awaitSettled(RXTransitionLabel label) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        do {
            Thread.sleep(20L);
        } while (onFx(label::isTransitioning) && System.nanoTime() < deadline);
        // One more pulse, so the settled pages are laid out before the next change.
        Thread.sleep(50L);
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

    // An application preset written the way the built-in snapshot presets used
    // to be: the resize guard goes on before the snapshot, whose layout resizes
    // the label. Records every finish action that runs after the next
    // transition has started.
    private static final class GuardFirstPreset extends PageAnimationBase {

        private final List<String> staleFinishes = new ArrayList<>();
        private int round;
        private StackPane pane;
        private ImageView piece;

        @Override
        public Animation getAnimation(TransitionContext context) {
            int thisRound = ++round;
            Node currentPage = context.getCurrentPage();
            Node nextPage = context.getNextPage();
            pane = context.getContentPane();
            installResizeGuard(pane);

            nextPage.setVisible(true);
            nextPage.toBack();
            piece = new ImageView(currentPage.snapshot(null, null));
            piece.setManaged(false);
            currentPage.setVisible(false);
            pane.getChildren().add(piece);

            Runnable finish = () -> {
                if (thisRound != round) {
                    staleFinishes.add("finish of change " + thisRound + " ran during change " + round);
                }
                removeResizeGuard();
                if (pane != null) {
                    pane.getChildren().remove(piece);
                }
                piece = null;
                pane = null;
                currentPage.setVisible(false);
                nextPage.setVisible(true);
            };
            setFinishAction(finish);
            Timeline timeline = new Timeline(new KeyFrame(context.getDuration()));
            timeline.setOnFinished(e -> finish.run());
            setCurrentAnimation(timeline);
            return timeline;
        }
    }
}
