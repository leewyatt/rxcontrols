package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.animation.page.PageAnimation;
import io.github.leewyatt.rxcontrols.animation.page.TransitionContext;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.event.Event;
import javafx.event.EventType;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests when the carousel's auto-play counts down, in a showing window: never
 * while a page change is in progress, including one a listener started as a
 * transition ended, or while the pointer pauses it, and on the last page only
 * when the carousel wraps around. A test ends by hiding the window's root
 * rather than the window, which stops the auto-play the same way.
 */
public class RXCarouselAutoPlayTest {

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
    public void autoPlayWaitsForATransitionStartedAsTheLastOneEnded() throws Exception {
        RXCarousel[] carousel = new RXCarousel[1];
        ManualAnimation animation = new ManualAnimation();
        onFx(() -> {
            carousel[0] = showingCarousel(4);
            carousel[0].setAnimation(animation);
            carousel[0].setAutoPlayInterval(Duration.millis(400.0));
            carousel[0].setAutoPlay(true);
            boolean[] armed = {true};
            carousel[0].transitioningProperty().addListener((observable, was, is) -> {
                if (!is && armed[0]) {
                    armed[0] = false;
                    carousel[0].goToPage(2);
                }
            });
            carousel[0].goToPage(1);
            animation.finishNaturally();

            assertTrue(carousel[0].isTransitioning());
            assertEquals(2, animation.contexts.size());
        });
        Thread.sleep(250L);
        try {
            onFx(() -> {
                assertTrue(carousel[0].isTransitioning());
                assertEquals(0.0, carousel[0].getAutoPlayProgress());
            });
        } finally {
            onFx(() -> carousel[0].getScene().getRoot().setVisible(false));
        }
    }

    @Test
    public void autoPlayTurnedOnWhileHoveredWaitsForThePointerToLeave() throws Exception {
        RXCarousel[] carousel = new RXCarousel[1];
        onFx(() -> {
            carousel[0] = showingCarousel(4);
            carousel[0].setPauseOnHover(true);
            Event.fireEvent(carousel[0], mouse(MouseEvent.MOUSE_ENTERED));
            carousel[0].setAutoPlay(true);
        });
        Thread.sleep(200L);
        try {
            onFx(() -> {
                assertEquals(0.0, carousel[0].getAutoPlayProgress());
                Event.fireEvent(carousel[0], mouse(MouseEvent.MOUSE_EXITED));
            });
            Thread.sleep(200L);
            onFx(() -> assertTrue(carousel[0].getAutoPlayProgress() > 0.0));
        } finally {
            onFx(() -> carousel[0].getScene().getRoot().setVisible(false));
        }
    }

    @Test
    public void intervalChangedWhileHoveredRestartsTheCountdownOnlyOnceThePointerLeaves() throws Exception {
        RXCarousel[] carousel = new RXCarousel[1];
        onFx(() -> {
            carousel[0] = showingCarousel(4);
            carousel[0].setPauseOnHover(true);
            carousel[0].setAutoPlayInterval(Duration.seconds(2.0));
            carousel[0].setAutoPlay(true);
        });
        Thread.sleep(150L);
        try {
            onFx(() -> {
                assertTrue(carousel[0].getAutoPlayProgress() > 0.0);
                Event.fireEvent(carousel[0], mouse(MouseEvent.MOUSE_ENTERED));
                carousel[0].setAutoPlayInterval(Duration.seconds(3.0));
                assertEquals(0.0, carousel[0].getAutoPlayProgress());
            });
            Thread.sleep(200L);
            onFx(() -> assertEquals(0.0, carousel[0].getAutoPlayProgress()));
        } finally {
            onFx(() -> carousel[0].getScene().getRoot().setVisible(false));
        }
    }

    @Test
    public void intervalChangedOrShownAgainDuringATransitionWaitsForTheTransition() throws Exception {
        RXCarousel[] carousel = new RXCarousel[1];
        ManualAnimation animation = new ManualAnimation();
        onFx(() -> {
            carousel[0] = showingCarousel(4);
            carousel[0].setAnimation(animation);
            carousel[0].setAutoPlayInterval(Duration.millis(400.0));
            carousel[0].setAutoPlay(true);
            carousel[0].goToPage(1);
            assertTrue(carousel[0].isTransitioning());

            carousel[0].setAutoPlayInterval(Duration.millis(500.0));
            Node root = carousel[0].getScene().getRoot();
            root.setVisible(false);
            root.setVisible(true);
        });
        Thread.sleep(200L);
        try {
            onFx(() -> {
                assertEquals(0.0, carousel[0].getAutoPlayProgress());
                animation.finishNaturally();
            });
            Thread.sleep(200L);
            onFx(() -> assertTrue(carousel[0].getAutoPlayProgress() > 0.0));
        } finally {
            onFx(() -> carousel[0].getScene().getRoot().setVisible(false));
        }
    }

    @Test
    public void lastPageCountsDownOnlyWhenTheCarouselWrapsAround() throws Exception {
        RXCarousel[] carousel = new RXCarousel[1];
        onFx(() -> {
            carousel[0] = showingCarousel(3);
            carousel[0].setAnimationDuration(Duration.ZERO);
            carousel[0].goToPage(2);
            carousel[0].setAutoPlayInterval(Duration.seconds(2.0));
            carousel[0].setAutoPlay(true);
        });
        Thread.sleep(150L);
        try {
            onFx(() -> {
                assertTrue(carousel[0].getAutoPlayProgress() > 0.0);
                carousel[0].setAutoPlay(false);
                carousel[0].setWrapAround(false);
                carousel[0].setAutoPlay(true);
            });
            Thread.sleep(150L);
            onFx(() -> assertEquals(0.0, carousel[0].getAutoPlayProgress()));
        } finally {
            onFx(() -> carousel[0].getScene().getRoot().setVisible(false));
        }
    }

    @Test
    public void lastPageStopsCountingDownWhenTheCarouselStopsWrapping() throws Exception {
        RXCarousel[] carousel = new RXCarousel[1];
        onFx(() -> {
            carousel[0] = showingCarousel(3);
            carousel[0].setAnimationDuration(Duration.ZERO);
            carousel[0].goToPage(2);
            carousel[0].setAutoPlayInterval(Duration.seconds(2.0));
            carousel[0].setAutoPlay(true);
        });
        Thread.sleep(150L);
        try {
            onFx(() -> {
                assertTrue(carousel[0].getAutoPlayProgress() > 0.0);
                carousel[0].setWrapAround(false);
                assertEquals(0.0, carousel[0].getAutoPlayProgress());
            });
            Thread.sleep(200L);
            onFx(() -> assertEquals(0.0, carousel[0].getAutoPlayProgress()));
        } finally {
            onFx(() -> carousel[0].getScene().getRoot().setVisible(false));
        }
    }

    @Test
    public void countdownRunsOnlyWithAnotherPageToShow() throws Exception {
        RXCarousel[] carousel = new RXCarousel[1];
        onFx(() -> {
            carousel[0] = showingCarousel(1);
            carousel[0].setAutoPlayInterval(Duration.seconds(2.0));
            carousel[0].setAutoPlay(true);
        });
        Thread.sleep(150L);
        try {
            onFx(() -> {
                assertEquals(0.0, carousel[0].getAutoPlayProgress(), "one page");
                carousel[0].setPages(new Label("A"), new Label("B"));
            });
            Thread.sleep(150L);
            onFx(() -> {
                assertTrue(carousel[0].getAutoPlayProgress() > 0.0, "two pages");
                carousel[0].setPageCount(1);
                assertEquals(0.0, carousel[0].getAutoPlayProgress(), "down to one page");
            });
            Thread.sleep(150L);
            onFx(() -> {
                assertEquals(0.0, carousel[0].getAutoPlayProgress(), "still one page");
                carousel[0].setPageCount(0);
            });
            Thread.sleep(150L);
            onFx(() -> {
                assertEquals(0.0, carousel[0].getAutoPlayProgress(), "no page");
                carousel[0].setPages(new Label("C"), new Label("D"));
            });
            Thread.sleep(150L);
            onFx(() -> assertTrue(carousel[0].getAutoPlayProgress() > 0.0, "two pages again"));
        } finally {
            onFx(() -> carousel[0].getScene().getRoot().setVisible(false));
        }
    }

    @Test
    public void pauseOnHoverTurnedOffWhileHoveredResumesTheCountdown() throws Exception {
        RXCarousel[] carousel = new RXCarousel[1];
        double[] paused = new double[1];
        onFx(() -> {
            carousel[0] = showingCarousel(4);
            carousel[0].setPauseOnHover(true);
            carousel[0].setAutoPlayInterval(Duration.seconds(2.0));
            carousel[0].setAutoPlay(true);
            Event.fireEvent(carousel[0], mouse(MouseEvent.MOUSE_ENTERED));
            carousel[0].setPauseOnHover(false);
        });
        Thread.sleep(200L);
        try {
            onFx(() -> {
                assertTrue(carousel[0].getAutoPlayProgress() > 0.0);
                carousel[0].setPauseOnHover(true);
                paused[0] = carousel[0].getAutoPlayProgress();
            });
            Thread.sleep(200L);
            onFx(() -> assertEquals(paused[0], carousel[0].getAutoPlayProgress()));
        } finally {
            onFx(() -> carousel[0].getScene().getRoot().setVisible(false));
        }
    }

    @Test
    public void nullOrUnknownIntervalCountsDownTheDefaultInterval() throws Exception {
        for (Duration interval : new Duration[] {null, Duration.UNKNOWN}) {
            RXCarousel[] carousel = new RXCarousel[1];
            onFx(() -> {
                carousel[0] = showingCarousel(4);
                carousel[0].setAutoPlayInterval(interval);
                carousel[0].setAutoPlay(true);
            });
            Thread.sleep(400L);
            try {
                onFx(() -> {
                    assertEquals(0, carousel[0].getSelectedIndex());
                    double progress = carousel[0].getAutoPlayProgress();
                    // About 400ms of the 3s default.
                    assertTrue(progress > 0.0 && progress < 0.4, "progress " + progress);
                });
            } finally {
                onFx(() -> carousel[0].getScene().getRoot().setVisible(false));
            }
        }
    }

    @Test
    public void indefiniteIntervalNeverAdvances() throws Exception {
        RXCarousel[] carousel = new RXCarousel[1];
        onFx(() -> {
            carousel[0] = showingCarousel(4);
            carousel[0].setAutoPlayInterval(Duration.INDEFINITE);
            carousel[0].setAutoPlay(true);
        });
        Thread.sleep(300L);
        try {
            onFx(() -> {
                assertEquals(0, carousel[0].getSelectedIndex());
                assertEquals(0.0, carousel[0].getAutoPlayProgress());
            });
        } finally {
            onFx(() -> carousel[0].getScene().getRoot().setVisible(false));
        }
    }

    @Test
    public void pageChangedFromAnotherAnimationRestartsTheCountdownFromZero() throws Exception {
        RXCarousel[] carousel = new RXCarousel[1];
        ManualAnimation animation = new ManualAnimation();
        onFx(() -> {
            carousel[0] = showingCarousel(4);
            carousel[0].setAnimation(animation);
            carousel[0].setPauseOnHover(true);
            carousel[0].setAutoPlayInterval(Duration.seconds(2.0));
            carousel[0].setAutoPlay(true);
        });
        Thread.sleep(600L);
        try {
            onFx(() -> {
                Event.fireEvent(carousel[0], mouse(MouseEvent.MOUSE_ENTERED));
                assertTrue(carousel[0].getAutoPlayProgress() > 0.15);
                // Played before the resumed countdown: the countdown stopped by
                // this handler still receives the same pulse.
                Timeline app = new Timeline(new KeyFrame(Duration.millis(300.0), e -> carousel[0].next()));
                app.play();
                Event.fireEvent(carousel[0], mouse(MouseEvent.MOUSE_EXITED));
            });
            Thread.sleep(600L);
            onFx(() -> {
                assertTrue(carousel[0].isTransitioning());
                assertEquals(0.0, carousel[0].getAutoPlayProgress());
                animation.finishNaturally();
            });
            Thread.sleep(100L);
            onFx(() -> {
                double progress = carousel[0].getAutoPlayProgress();
                assertTrue(progress < 0.15, "progress " + progress);
            });
        } finally {
            onFx(() -> carousel[0].getScene().getRoot().setVisible(false));
        }
    }

    // ==================== Helpers ====================

    private static MouseEvent mouse(EventType<MouseEvent> type) {
        return new MouseEvent(type, 1.0, 1.0, 1.0, 1.0, MouseButton.NONE, 0,
                false, false, false, false, false, false, false, false, false, false, null);
    }

    private static RXCarousel showingCarousel(int count) {
        List<Node> pages = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            pages.add(new Label("P" + i));
        }
        RXCarousel carousel = new RXCarousel();
        carousel.setPages(pages.toArray(new Node[0]));
        carousel.setPauseOnHover(false);
        Stage stage = new Stage();
        stage.setScene(new Scene(new StackPane(carousel), 320.0, 200.0));
        stage.show();
        return carousel;
    }

    private static void onFx(Runnable body) throws Exception {
        FutureTask<Void> task = new FutureTask<>(body, null);
        Platform.runLater(task);
        try {
            task.get(5, TimeUnit.SECONDS);
        } catch (ExecutionException e) {
            if (e.getCause() instanceof Error error) {
                throw error;
            }
            throw e;
        }
    }

    /**
     * Plays until the test ends it, either naturally or with jumpToEnd; fires
     * none of the context's lifecycle callbacks.
     */
    private static final class ManualAnimation implements PageAnimation {

        final List<TransitionContext> contexts = new ArrayList<>();
        private PauseTransition running;
        private Runnable finishAction;

        @Override
        public Animation getAnimation(TransitionContext context) {
            contexts.add(context);
            Node outgoing = context.getCurrentPage();
            Node incoming = context.getNextPage();
            incoming.setVisible(true);
            Runnable finish = () -> {
                if (outgoing != null) {
                    outgoing.setVisible(false);
                }
                incoming.setVisible(true);
            };
            finishAction = finish;
            PauseTransition pause = new PauseTransition(Duration.hours(1.0));
            pause.setOnFinished(e -> finish.run());
            running = pause;
            return pause;
        }

        // What a pulse does when the animation reaches its end.
        void finishNaturally() {
            PauseTransition pause = running;
            running = null;
            finishAction = null;
            pause.getOnFinished().handle(new ActionEvent());
            pause.stop();
        }

        @Override
        public void jumpToEnd() {
            if (running != null) {
                running.stop();
                running = null;
            }
            if (finishAction != null) {
                finishAction.run();
                finishAction = null;
            }
        }

        @Override
        public void clearEffects(TransitionContext context) {
        }

        @Override
        public void dispose() {
            if (running != null) {
                running.stop();
                running = null;
            }
        }
    }
}
