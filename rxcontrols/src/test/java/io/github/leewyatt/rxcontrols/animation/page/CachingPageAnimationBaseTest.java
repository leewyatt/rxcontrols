package io.github.leewyatt.rxcontrols.animation.page;

import javafx.animation.Animation;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.scene.CacheHint;
import javafx.scene.Node;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests that the page animations which scale or rotate the pages cache them
 * as bitmaps only while a transition plays, and give the pages their own
 * cache settings back on every way a transition can end.
 */
public class CachingPageAnimationBaseTest {

    private static final Duration DURATION = Duration.millis(300.0);

    private static final List<Supplier<CachingPageAnimationBase>> PRESETS = List.of(
            AnimAround::new,
            AnimCards::new,
            AnimConveyor::new,
            AnimCube4::new,
            AnimDoorway::new,
            AnimDrain::new,
            AnimGallery::new,
            AnimNewspaper::new,
            AnimRotate::new,
            AnimShrink::new,
            AnimSqueeze::new,
            AnimStack::new,
            AnimSwap::new,
            AnimZoom::new);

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
    public void pagesAreCachedUntilTheAnimationFinishes() throws Exception {
        endsTheCache((preset, fixture) -> fixture.animation.getOnFinished().handle(new ActionEvent()));
    }

    @Test
    public void jumpToEndEndsTheCache() throws Exception {
        endsTheCache((preset, fixture) -> preset.jumpToEnd());
    }

    @Test
    public void clearEffectsEndsTheCache() throws Exception {
        endsTheCache((preset, fixture) -> preset.clearEffects(fixture.context));
    }

    @Test
    public void disposeEndsTheCache() throws Exception {
        endsTheCache((preset, fixture) -> preset.dispose());
    }

    private static void endsTheCache(BiConsumer<CachingPageAnimationBase, Fixture> end) throws Exception {
        onFx(() -> {
            for (Supplier<CachingPageAnimationBase> supplier : PRESETS) {
                CachingPageAnimationBase preset = supplier.get();
                String name = preset.getClass().getSimpleName();
                Fixture fixture = new Fixture();
                fixture.start(preset);
                assertTrue(fixture.cachedForSpeed(fixture.current) || fixture.cachedForSpeed(fixture.next), name);
                end.accept(preset, fixture);
                for (Node page : fixture.pages) {
                    assertFalse(page.isCache(), name);
                    assertEquals(CacheHint.DEFAULT, page.getCacheHint(), name);
                }
            }
            return null;
        });
    }

    @Test
    public void pagesGetTheirOwnCacheSettingsBack() throws Exception {
        onFx(() -> {
            AnimCards cards = new AnimCards();
            Fixture fixture = new Fixture();
            fixture.current.setCache(true);
            fixture.current.setCacheHint(CacheHint.QUALITY);
            fixture.start(cards);
            assertTrue(fixture.cachedForSpeed(fixture.current));
            assertTrue(fixture.cachedForSpeed(fixture.next));
            cards.jumpToEnd();
            assertTrue(fixture.current.isCache());
            assertEquals(CacheHint.QUALITY, fixture.current.getCacheHint());
            assertFalse(fixture.next.isCache());
            assertEquals(CacheHint.DEFAULT, fixture.next.getCacheHint());
            return null;
        });
    }

    @Test
    public void aTransitionStartedOverAnotherEndsTheFirstOnesCache() throws Exception {
        onFx(() -> {
            AnimCards cards = new AnimCards();
            Fixture fixture = new Fixture();
            fixture.start(cards);
            // The first transition is neither finished nor jumped to its end.
            cards.getAnimation(new TransitionContext(fixture.next, fixture.third, 1, 2, fixture.pages.size(),
                    TransitionDirection.FORWARD, DURATION, fixture.contentPane, fixture.pages::get));
            assertFalse(fixture.current.isCache());
            assertEquals(CacheHint.DEFAULT, fixture.current.getCacheHint());
            assertTrue(fixture.cachedForSpeed(fixture.next));
            assertTrue(fixture.cachedForSpeed(fixture.third));
            cards.jumpToEnd();
            for (Node page : fixture.pages) {
                assertFalse(page.isCache());
                assertEquals(CacheHint.DEFAULT, page.getCacheHint());
            }
            return null;
        });
    }

    @Test
    public void aPageListedTwiceGetsItsOwnSettingsBack() throws Exception {
        onFx(() -> {
            CachingPageAnimationBase preset = new CachingPageAnimationBase() {
                @Override
                public Animation getAnimation(TransitionContext context) {
                    beginPageCache(context.getCurrentPage(), context.getCurrentPage());
                    setFinishAction(this::endPageCache);
                    return new Timeline();
                }
            };
            Fixture fixture = new Fixture();
            fixture.start(preset);
            assertTrue(fixture.cachedForSpeed(fixture.current));
            preset.jumpToEnd();
            assertFalse(fixture.current.isCache());
            assertEquals(CacheHint.DEFAULT, fixture.current.getCacheHint());
            return null;
        });
    }

    @Test
    public void pageCacheOffLeavesThePagesAlone() throws Exception {
        onFx(() -> {
            for (Supplier<CachingPageAnimationBase> supplier : PRESETS) {
                CachingPageAnimationBase preset = supplier.get();
                String name = preset.getClass().getSimpleName();
                assertTrue(preset.isPageCache(), name);
                preset.setPageCache(false);
                Fixture fixture = new Fixture();
                fixture.start(preset);
                for (Node page : fixture.pages) {
                    assertFalse(page.isCache(), name);
                    assertEquals(CacheHint.DEFAULT, page.getCacheHint(), name);
                }
                preset.jumpToEnd();
            }
            return null;
        });
    }

    /** Three pages in a content pane, enough for the presets that move a third page. */
    private static final class Fixture {

        private final StackPane current = new StackPane();
        private final StackPane next = new StackPane();
        private final StackPane third = new StackPane();
        private final List<StackPane> pages = List.of(current, next, third);
        private final StackPane contentPane = new StackPane(third, next, current);
        private final TransitionContext context = new TransitionContext(current, next, 0, 1, pages.size(),
                TransitionDirection.FORWARD, DURATION, contentPane, pages::get);
        private Animation animation;

        private Fixture() {
            contentPane.resize(400.0, 300.0);
            for (StackPane page : pages) {
                page.resize(400.0, 300.0);
            }
        }

        private void start(PageAnimation preset) {
            animation = preset.getAnimation(context);
        }

        private boolean cachedForSpeed(Node page) {
            return page.isCache() && page.getCacheHint() == CacheHint.SPEED;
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
}
