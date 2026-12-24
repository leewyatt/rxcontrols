package io.github.leewyatt.rxcontrols.animation.page;

import javafx.animation.Animation;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.geometry.Orientation;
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
 * as bitmaps only while a transition plays, give the pages their own cache
 * settings back on every way a transition can end, and draw the pages live
 * where JavaFX would draw a cached page with the wrong height.
 */
public class CachingPageAnimationBaseTest {

    private static final Duration DURATION = Duration.millis(300.0);

    private static final List<Preset> PRESETS = List.of(
            new Preset(AnimAround::new, true, true, true),
            new Preset(AnimCards::new, true, true, false),
            new Preset(AnimConveyor::new, true, true, false),
            new Preset(AnimCube4::new, true, true, false),
            new Preset(AnimDoorway::new, true, true, false),
            new Preset(AnimDrain::new, true, false, false),
            new Preset(AnimGallery::new, true, true, false),
            new Preset(AnimNewspaper::new, true, true, false),
            new Preset(AnimRotate::new, true, false, false),
            new Preset(AnimShrink::new, true, false, false),
            new Preset(AnimStack::new, false, true, false),
            new Preset(AnimSwap::new, true, true, false),
            new Preset(AnimZoom::new, true, false, false));

    /** A preset with the pages it caches in a forward transition from the first page to the second. */
    private record Preset(Supplier<CachingPageAnimationBase> factory, boolean current, boolean next,
                          boolean third) {
    }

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
            for (Preset expected : PRESETS) {
                CachingPageAnimationBase preset = expected.factory().get();
                String name = preset.getClass().getSimpleName();
                Fixture fixture = new Fixture();
                fixture.start(preset);
                assertEquals(expected.current(), fixture.cachedForSpeed(fixture.current), name);
                assertEquals(expected.next(), fixture.cachedForSpeed(fixture.next), name);
                assertEquals(expected.third(), fixture.cachedForSpeed(fixture.third), name);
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
            for (Preset expected : PRESETS) {
                CachingPageAnimationBase preset = expected.factory().get();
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

    @Test
    public void pagesUnderUnevenlyScaledParentsAreDrawnLive() throws Exception {
        onFx(() -> {
            AnimCards cards = new AnimCards();
            Fixture fixture = new Fixture();
            fixture.contentPane.setScaleX(1.5);
            fixture.contentPane.setScaleY(1.5);
            fixture.start(cards);
            assertTrue(fixture.cachedForSpeed(fixture.current));
            assertTrue(fixture.cachedForSpeed(fixture.next));
            cards.jumpToEnd();

            // JavaFX draws a cached page with the wrong height under such parents.
            StackPane parent = new StackPane(fixture.contentPane);
            parent.setScaleX(1.3);
            fixture.start(cards);
            for (Node page : fixture.pages) {
                assertFalse(page.isCache());
                assertEquals(CacheHint.DEFAULT, page.getCacheHint());
            }
            cards.jumpToEnd();
            return null;
        });
    }

    @Test
    public void cube4DrawsEnlargedFacesLive() throws Exception {
        onFx(() -> {
            AnimCube4 cube = new AnimCube4();
            Fixture fixture = new Fixture();
            fixture.contentPane.setScaleX(0.8);
            fixture.contentPane.setScaleY(0.8);
            fixture.start(cube);
            assertTrue(fixture.cachedForSpeed(fixture.current));
            assertTrue(fixture.cachedForSpeed(fixture.next));
            cube.jumpToEnd();

            fixture.contentPane.setScaleX(1.5);
            fixture.contentPane.setScaleY(1.5);
            fixture.start(cube);
            for (Node page : fixture.pages) {
                assertFalse(page.isCache());
                assertEquals(CacheHint.DEFAULT, page.getCacheHint());
            }
            cube.jumpToEnd();
            return null;
        });
    }

    @Test
    public void cube4EndsTheCacheWhenEnlargedDuringATurn() throws Exception {
        onFx(() -> {
            AnimCube4 cube = new AnimCube4();
            Fixture fixture = new Fixture();
            fixture.start(cube);
            fixture.animation.play();
            fixture.animation.jumpTo(DURATION.multiply(0.25));
            assertTrue(fixture.cachedForSpeed(fixture.current));
            assertTrue(fixture.cachedForSpeed(fixture.next));

            fixture.contentPane.setScaleX(1.25);
            fixture.contentPane.setScaleY(1.25);
            fixture.animation.jumpTo(DURATION.multiply(0.3));
            for (Node page : fixture.pages) {
                assertFalse(page.isCache());
                assertEquals(CacheHint.DEFAULT, page.getCacheHint());
            }
            cube.jumpToEnd();
            return null;
        });
    }

    @Test
    public void squeezeDrawsItsPagesLive() throws Exception {
        onFx(() -> {
            // The squeeze shrinks a page on one axis while it bulges past the page's
            // own size on the other; JavaFX draws such a page from a cache with the
            // wrong height.
            for (Orientation orientation : Orientation.values()) {
                AnimSqueeze squeeze = new AnimSqueeze(orientation);
                Fixture fixture = new Fixture();
                fixture.start(squeeze);
                for (Node page : fixture.pages) {
                    assertFalse(page.isCache(), orientation.name());
                }
                squeeze.jumpToEnd();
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
