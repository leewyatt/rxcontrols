package io.github.leewyatt.rxcontrols.animation.page;

import io.github.leewyatt.rxcontrols.RXTransitionPane;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.TextField;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.TilePane;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * Tests that page presets keep their end state when interrupted by another
 * animation in the same pulse or by focus loss during a page swap.
 */
public class PagePresetInterruptTest {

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

    @Test
    public void shutterCanBeInterruptedByFocusLossAtTheSwap() throws Exception {
        onFx(() -> {
            clearOnFocusLoss(new AnimShutter());
            return null;
        });
    }

    @Test
    public void squeezeCanBeInterruptedByFocusLossAtTheSwap() throws Exception {
        onFx(() -> {
            clearOnFocusLoss(new AnimSqueeze());
            return null;
        });
    }

    private static void clearOnFocusLoss(PageAnimationBase preset) {
        TextField editor = new TextField();
        RXTransitionPane pane = new RXTransitionPane(editor);
        pane.setAnimation(preset);
        Scene scene = new Scene(pane, 320, 200);
        pane.applyCss();
        pane.layout();
        pane.setContent(page());
        editor.requestFocus();
        assertSame(editor, scene.getFocusOwner());
        scene.focusOwnerProperty().addListener((obs, old, owner) -> {
            if (old == editor) {
                pane.setContent(null);
            }
        });

        List<Throwable> errors = new ArrayList<>();
        Thread thread = Thread.currentThread();
        Thread.UncaughtExceptionHandler previous = thread.getUncaughtExceptionHandler();
        thread.setUncaughtExceptionHandler((t, error) -> errors.add(error));
        try {
            Animation animation = preset.getCurrentAnimation();
            final double pastSwap = 0.6;
            animation.jumpTo(animation.getTotalDuration().multiply(pastSwap));
        } finally {
            thread.setUncaughtExceptionHandler(previous);
        }
        assertEquals(List.of(), errors);
        assertNull(pane.getContent());
        assertFalse(pane.isTransitioning());

        Region replacement = page();
        pane.setContent(replacement);
        Node wrapper = replacement.getParent();
        assertEquals(1.0, wrapper.getScaleX());
        assertEquals(1.0, wrapper.getScaleY());
        assertEquals(1.0, wrapper.getOpacity());
    }

    @Test
    public void pagesKeepTheEndStateAfterAnInterruptionFromAnotherAnimation() throws Exception {
        // AnimAround and AnimGaussianBlur animate the pages' properties with
        // their own transitions and key values, which a stopped animation
        // still writes in that pulse; they are not covered here.
        List<Supplier<PageAnimation>> presets = List.of(
                AnimAccordion::new,
                AnimBarn::new,
                AnimBlend::new,
                AnimBlinds::new,
                AnimBounce::new,
                AnimBox::new,
                AnimCards::new,
                AnimCascade::new,
                AnimCheckerboard::new,
                AnimCircle::new,
                AnimCircleWave::new,
                AnimCircles::new,
                AnimComb::new,
                AnimConveyor::new,
                AnimCorner::new,
                AnimCross::new,
                AnimCube::new,
                AnimCube4::new,
                AnimCurtain::new,
                AnimDiamond::new,
                AnimDipToColor::new,
                AnimDissolve::new,
                AnimDomino::new,
                AnimDoorway::new,
                AnimDrain::new,
                AnimFade::new,
                AnimFlash::new,
                AnimFlip::new,
                AnimFold::new,
                AnimGallery::new,
                AnimGlitch::new,
                AnimHoneycomb::new,
                AnimIris::new,
                AnimLouver::new,
                AnimMelt::new,
                AnimMosaic::new,
                AnimMotionBlur::new,
                AnimNewspaper::new,
                AnimNone::new,
                AnimParallax::new,
                AnimPeel::new,
                AnimPinwheel::new,
                AnimPixelate::new,
                AnimRandomTiles::new,
                AnimRectangle::new,
                AnimReveal::new,
                AnimRipple::new,
                AnimRotate::new,
                AnimSector::new,
                AnimSerpentine::new,
                AnimShapeReveal::new,
                AnimShatter::new,
                AnimShatterRadial::new,
                AnimShred::new,
                AnimShrink::new,
                AnimShutter::new,
                AnimSlide::new,
                AnimSlideIn::new,
                AnimSpinStrips::new,
                AnimSpiralTiles::new,
                AnimSplit::new,
                AnimSplitWipe::new,
                AnimSqueeze::new,
                AnimStack::new,
                AnimSwap::new,
                AnimSwing::new,
                AnimTiltSlide::new,
                AnimWave::new,
                AnimWedge::new,
                AnimWhipPan::new,
                AnimWind::new,
                AnimWipe::new,
                AnimZigzagWipe::new,
                AnimZoom::new);
        Map<String, String> atInterruption = new LinkedHashMap<>();
        Map<String, Runnable> readers = new LinkedHashMap<>();
        List<Throwable> errors = new ArrayList<>();
        Stage[] stage = new Stage[1];
        onFx(() -> {
            Thread.currentThread().setUncaughtExceptionHandler((t, e) -> errors.add(e));
            TilePane root = new TilePane();
            List<PageAnimation> started = new ArrayList<>();
            List<Animation> animations = new ArrayList<>();
            for (Supplier<PageAnimation> supplier : presets) {
                StackPane contentPane = new StackPane();
                contentPane.setPrefSize(120.0, 80.0);
                Region current = page();
                Region next = page();
                contentPane.getChildren().addAll(next, current);
                root.getChildren().add(contentPane);
                PageAnimation preset = supplier.get();
                started.add(preset);
                String name = preset.getClass().getSimpleName();
                readers.put(name, () -> atInterruption.put(name, state(contentPane)));
                animations.add(null);
            }
            stage[0] = new Stage();
            stage[0].setScene(new Scene(root, 1300.0, 800.0));
            stage[0].show();
            root.applyCss();
            root.layout();

            // Played first, so the transitions it interrupts come later in each pulse.
            Timeline app = new Timeline(new KeyFrame(Duration.millis(300.0), e -> {
                for (PageAnimation preset : started) {
                    preset.jumpToEnd();
                }
                readers.values().forEach(Runnable::run);
            }));
            app.play();
            for (int i = 0; i < started.size(); i++) {
                StackPane contentPane = (StackPane) root.getChildren().get(i);
                List<Node> pages = contentPane.getChildren();
                TransitionContext context = new TransitionContext(pages.get(1), pages.get(0), 0, 1, 2,
                        TransitionDirection.FORWARD, Duration.millis(1000.0), contentPane, index -> null);
                Animation animation = started.get(i).getAnimation(context);
                animation.play();
            }
            return null;
        });
        Thread.sleep(700L);
        Map<String, String> later = onFx(() -> {
            Map<String, String> result = new LinkedHashMap<>();
            TilePane root = (TilePane) stage[0].getScene().getRoot();
            int i = 0;
            for (String name : readers.keySet()) {
                result.put(name, state((StackPane) root.getChildren().get(i++)));
            }
            stage[0].hide();
            return result;
        });
        assertEquals(List.of(), errors);
        List<String> changed = new ArrayList<>();
        for (Map.Entry<String, String> entry : atInterruption.entrySet()) {
            if (!entry.getValue().equals(later.get(entry.getKey()))) {
                changed.add(entry.getKey() + ": " + entry.getValue() + " -> " + later.get(entry.getKey()));
            }
        }
        assertEquals(List.of(), changed);
    }

    private static Region page() {
        Region page = new Region();
        page.setStyle("-fx-background-color: steelblue;");
        return page;
    }

    // What a pulse after the end could disturb: the panes' children and the pages' properties.
    private static String state(StackPane contentPane) {
        StringBuilder text = new StringBuilder().append(contentPane.getChildren().size());
        for (Node node : contentPane.getChildren()) {
            text.append(String.format(" [%.1f %.1f %.2f %.2f %.1f %.2f %b %b %b]",
                    node.getTranslateX(), node.getTranslateY(), node.getScaleX(), node.getScaleY(),
                    node.getRotate(), node.getOpacity(), node.isVisible(),
                    node.getClip() == null, node.getEffect() == null));
        }
        return text.toString();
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
}
