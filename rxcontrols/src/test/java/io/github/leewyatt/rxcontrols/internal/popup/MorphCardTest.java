package io.github.leewyatt.rxcontrols.internal.popup;

import io.github.leewyatt.rxcontrols.internal.Resources;
import javafx.animation.Animation;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.geometry.Dimension2D;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link MorphCard} in a shown window: the geometry it is given and
 * the arrow on the edge facing the tip, measuring in the scene, a content
 * taller than the card cut off at the bottom only, the entrance
 * of a first show, morphs that are interrupted (they go on from the current
 * frame and keep at most two contents), the ownership of a run against a
 * stopped timeline's late writes, changes without animation, content that
 * leaves the card or changes size, the direction of the slide, also under
 * a right-to-left content, and the linked rectangle that moves with the card,
 * also when its end is steered during a change.
 */
public class MorphCardTest {

    private static final double EPS = 1e-6;
    // .rx-tour > .morph-card: 1px padding, 4px outer radius; > .arrow: 16 x 8.
    private static final double PADDING = 1.0;
    private static final double ARROW_BASE = 16.0;
    private static final double ARROW_DEPTH = 8.0;

    private Stage stage;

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
        // Real applications get Modena as soon as any Control class initializes;
        // this class uses only Regions, so load it the same way up front.
        Platform.runLater(() -> Application.setUserAgentStylesheet(null));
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

    // ==================== Geometry ====================

    @Test
    public void theCardTakesTheGivenBoundsAndPutsTheArrowOnTheEdgeFacingTheTip() throws Exception {
        onFx(() -> {
            MorphCard card = cardInLayer();
            Region content = sized(200.0, 100.0);
            Dimension2D size = card.measure(content);
            assertEquals(200.0 + 2 * PADDING, size.getWidth(), EPS);
            assertEquals(100.0 + 2 * PADDING, size.getHeight(), EPS);

            card.show(content, new Rectangle2D(100.0, 50.0, size.getWidth(), size.getHeight()),
                    new Point2D(150.0, 42.0), false);
            layout(card);
            assertEquals(100.0, card.getLayoutX(), EPS);
            assertEquals(50.0, card.getLayoutY(), EPS);
            assertEquals(size.getWidth(), card.getWidth(), EPS);
            assertEquals(size.getHeight(), card.getHeight(), EPS);
            Region arrow = arrowOf(card);
            assertNotNull(arrow);
            assertTrue(has(card, "arrow-top"));
            assertEquals(50.0 - ARROW_BASE / 2.0, arrow.getLayoutX(), EPS, "centered on the tip");
            assertEquals(PADDING - ARROW_DEPTH, arrow.getLayoutY(), EPS, "stands out of the top edge");
            assertEquals(ARROW_DEPTH - PADDING, card.arrowDepth(Side.TOP), EPS);

            card.show(content, new Rectangle2D(100.0, 50.0, size.getWidth(), size.getHeight()),
                    new Point2D(101.0, 42.0), false);
            layout(card);
            double inset = 4.0 + ARROW_BASE / 2.0;
            assertEquals(inset - ARROW_BASE / 2.0, arrowOf(card).getLayoutX(), EPS, "kept clear of the corner");

            card.show(content, new Rectangle2D(100.0, 50.0, size.getWidth(), size.getHeight()),
                    new Point2D(150.0, 160.0), false);
            layout(card);
            assertTrue(has(card, "arrow-bottom"));
            assertFalse(has(card, "arrow-top"));

            card.show(content, new Rectangle2D(100.0, 50.0, size.getWidth(), size.getHeight()), null, false);
            layout(card);
            assertNull(arrowOf(card), "no arrow node without a tip");
            assertFalse(has(card, "arrow-bottom"));
        });
    }

    // ==================== Measuring ====================

    @Test
    public void measuringInTheSceneMatchesTheLayoutOfTheNextPulse() throws Exception {
        AtomicReference<MorphCard> cardRef = new AtomicReference<>();
        AtomicReference<VBox> contentRef = new AtomicReference<>();
        AtomicReference<Dimension2D> sizeRef = new AtomicReference<>();
        onFx(() -> {
            MorphCard card = cardInLayer();
            VBox content = new VBox(4.0, new Label("A first line of links"), new Label("Second"),
                    new Label("Third line, longer than the others"));
            content.setStyle("-fx-font-size: 15px;");
            Dimension2D size = card.measure(content);
            card.show(content, new Rectangle2D(20.0, 20.0, size.getWidth(), size.getHeight()), null, false);
            cardRef.set(card);
            contentRef.set(content);
            sizeRef.set(size);
        });
        waitUntil(() -> contentRef.get().getWidth() > 0.0 && !cardRef.get().isNeedsLayout());
        onFx(() -> {
            Region slot = (Region) contentRef.get().getParent();
            assertEquals(sizeRef.get().getWidth() - 2 * PADDING, slot.getWidth(), EPS);
            assertEquals(sizeRef.get().getHeight() - 2 * PADDING, slot.getHeight(), EPS);
        });
    }

    @Test
    public void measuringBoundsThePreferredSizeAndATallerContentGetsTheRoomOfTheCard() throws Exception {
        onFx(() -> {
            MorphCard card = cardInLayer();
            Region capped = sized(300.0, 100.0);
            capped.setMaxWidth(250.0);
            assertEquals(250.0 + 2 * PADDING, card.measure(capped).getWidth(), EPS, "max below pref");
            Region raised = sized(300.0, 100.0);
            raised.setMinWidth(400.0);
            assertEquals(400.0 + 2 * PADDING, card.measure(raised).getWidth(), EPS, "min above pref");

            card.hide(false, null);
            Region tall = sized(200.0, 100.0);
            Dimension2D size = card.measure(tall);
            card.show(tall, new Rectangle2D(0.0, 0.0, size.getWidth(), 52.0), null, false);
            layout(card);
            assertEquals(52.0, card.getHeight(), EPS);
            assertEquals(50.0, ((Region) tall.getParent()).getHeight(), EPS, "the content gets the smaller height");
        });
    }

    @Test
    public void aContentThatCannotShrinkIsCutOffAtTheBottom() throws Exception {
        onFx(() -> {
            MorphCard card = cardInLayer();
            Region tall = sized(200.0, 100.0);
            tall.setMinHeight(Region.USE_PREF_SIZE);
            Dimension2D size = card.measure(tall);
            card.show(tall, new Rectangle2D(0.0, 0.0, size.getWidth(), 52.0), null, false);
            layout(card);
            Region slot = (Region) tall.getParent();
            assertEquals(50.0, slot.getHeight(), EPS);
            assertEquals(100.0, tall.getHeight(), EPS);
            assertEquals(slot.snappedTopInset(), tall.getLayoutY(), EPS, "its top shows");
        });
    }

    @Test
    public void aFirstShowFadesInFromTheSideOfTheArrow() throws Exception {
        onFx(() -> {
            MorphCard card = cardInLayer();
            Region content = sized(200.0, 100.0);
            showAt(card, content, 100.0, true);
            assertEquals(0.0, card.getOpacity(), EPS);
            assertEquals(-6.0, card.getTranslateY(), EPS, "starts nearer the item above");
            assertEquals(100.0, card.getLayoutX(), EPS, "already at its place");
            assertEquals(1.0, content.getParent().getOpacity(), EPS);
            seek(timeline(card), 150.0);
            assertEquals(1.0, card.getOpacity(), EPS);
            assertEquals(0.0, card.getTranslateY(), EPS);
        });
    }

    // ==================== Interruptions ====================

    @Test
    public void aMorphStartsFromTheCurrentFrameAndSlidesTheNewContentInFromTheMove() throws Exception {
        onFx(() -> {
            MorphCard card = cardInLayer();
            Region a = sized(200.0, 100.0);
            Region b = sized(300.0, 150.0);
            showAt(card, a, 100.0, false);
            showAt(card, b, 400.0, true);
            assertEquals(100.0, card.getLayoutX(), EPS, "not at the target yet");
            assertEquals(202.0, card.getWidth(), EPS);
            Node slotB = b.getParent();
            assertEquals(0.0, slotB.getOpacity(), EPS);
            assertEquals(150.0, slotB.getTranslateX(), EPS, "comes in from the side the card moves to, half its width");
            assertEquals(1.0, a.getParent().getOpacity(), EPS);

            seek(timeline(card), 80.0);
            double fadingOut = a.getParent().getOpacity();
            assertTrue(fadingOut > 0.0 && fadingOut < 1.0, "a is fading out: " + fadingOut);
            assertEquals(1.0, fadingOut + slotB.getOpacity(), EPS, "the two cross-fade");

            seek(timeline(card), 350.0);
            assertEquals(400.0, card.getLayoutX(), EPS);
            assertEquals(302.0, card.getWidth(), EPS);
            assertEquals(-100.0, a.getParent().getTranslateX(), EPS,
                    "the old content leaves the other way, half its width");
            assertEquals(0.0, slotB.getTranslateX(), EPS);
            assertEquals(1.0, slotB.getOpacity(), EPS);
        });
    }

    @Test
    public void aThirdContentDuringAMorphKeepsOnlyTheMoreVisibleOfTheTwo() throws Exception {
        onFx(() -> {
            MorphCard card = cardInLayer();
            Region a = sized(200.0, 100.0);
            Region b = sized(300.0, 150.0);
            Region c = sized(250.0, 120.0);
            showAt(card, a, 100.0, false);
            showAt(card, b, 400.0, true);
            // Half way: a has faded out, b is still sliding in.
            seek(timeline(card), 175.0);
            assertEquals(0.0, a.getParent().getOpacity(), EPS);
            double xBefore = card.getLayoutX();
            showAt(card, c, 50.0, true);
            assertNull(a.getParent(), "the less visible content goes at once");
            assertNotNull(b.getParent());
            assertNotNull(c.getParent());
            assertEquals(2, contentsOf(card).size());
            assertEquals(xBefore, card.getLayoutX(), EPS, "from the current frame");
        });
    }

    @Test
    public void goingBackToTheOldContentGoesOnFromItsCurrentFade() throws Exception {
        onFx(() -> {
            MorphCard card = cardInLayer();
            Region a = sized(200.0, 100.0);
            Region b = sized(300.0, 150.0);
            showAt(card, a, 100.0, false);
            showAt(card, b, 400.0, true);
            seek(timeline(card), 40.0);
            Node slotA = a.getParent();
            double fade = slotA.getOpacity();
            assertTrue(fade > 0.0 && fade < 1.0, "a is fading out: " + fade);
            double shift = slotA.getTranslateX();

            showAt(card, a, 100.0, true);
            assertSame(slotA, a.getParent(), "a stays in its wrapper");
            assertEquals(fade, slotA.getOpacity(), EPS, "and goes on from where it was");
            assertEquals(shift, slotA.getTranslateX(), EPS);
            seek(timeline(card), 350.0);
            assertEquals(1.0, slotA.getOpacity(), EPS);
            assertEquals(0.0, slotA.getTranslateX(), EPS);
        });
    }

    // ==================== Ownership ====================

    @Test
    public void aStoppedRunWritingLateChangesNothing() throws Exception {
        onFx(() -> {
            MorphCard card = cardInLayer();
            Region a = sized(200.0, 100.0);
            Region b = sized(300.0, 150.0);
            Region c = sized(250.0, 120.0);
            showAt(card, a, 100.0, false);
            showAt(card, b, 400.0, true);
            Timeline stale = timeline(card);
            showAt(card, c, 50.0, false);
            assertNull(timeline(card));
            assertNotSame(Animation.Status.RUNNING, stale.getStatus());

            // The frame it was stopped in can still give it a pulse, up to its end.
            seek(stale, 350.0);
            stale.getOnFinished().handle(null);
            stale.stop();
            assertNotNull(c.getParent(), "the new content stays");
            assertEquals(1.0, c.getParent().getOpacity(), EPS);
            assertEquals(50.0, card.getLayoutX(), EPS, "the geometry stays");

            // The same for a close that a show cancelled.
            AtomicInteger hidden = new AtomicInteger();
            card.hide(true, hidden::incrementAndGet);
            Timeline closing = timeline(card);
            seek(closing, 60.0);
            double opacity = card.getOpacity();
            assertTrue(opacity > 0.0 && opacity < 1.0);
            showAt(card, c, 50.0, true);
            assertEquals(opacity, card.getOpacity(), EPS, "reopening goes on from the current opacity");
            seek(closing, 120.0);
            closing.getOnFinished().handle(null);
            assertEquals(0, hidden.get(), "a cancelled hide does not report");
            assertNotNull(c.getParent());
        });
    }

    // ==================== Without animation ====================

    @Test
    public void withoutAnimationEveryChangeIsImmediateAndBuildsNoTimeline() throws Exception {
        onFx(() -> {
            MorphCard card = cardInLayer();
            Region a = sized(200.0, 100.0);
            Region b = sized(300.0, 150.0);
            showAt(card, a, 100.0, false);
            assertNull(timeline(card));
            assertEquals(1.0, card.getOpacity(), EPS);
            showAt(card, b, 400.0, false);
            assertNull(timeline(card));
            assertEquals(400.0, card.getLayoutX(), EPS);
            assertNull(a.getParent(), "the old content leaves at once");
            AtomicInteger hidden = new AtomicInteger();
            card.hide(false, hidden::incrementAndGet);
            assertNull(timeline(card));
            assertEquals(1, hidden.get());
            assertNull(b.getParent());
        });
    }

    // ==================== Contents ====================

    @Test
    public void hidingTakesTheContentOutUnlessTheApplicationMovedItAway() throws Exception {
        AtomicReference<Region> contentRef = new AtomicReference<>();
        AtomicInteger hidden = new AtomicInteger();
        onFx(() -> {
            MorphCard card = cardInLayer();
            Region content = sized(200.0, 100.0);
            showAt(card, content, 100.0, true);
            card.hide(true, hidden::incrementAndGet);
            contentRef.set(content);
        });
        waitUntil(() -> hidden.get() == 1);
        onFx(() -> {
            assertNull(contentRef.get().getParent(), "taken out at the end of the fade");

            MorphCard card = cardInLayer();
            Region content = sized(200.0, 100.0);
            showAt(card, content, 100.0, false);
            Pane elsewhere = new Pane(content);
            card.hide(false, null);
            assertSame(elsewhere, content.getParent(), "not taken back");
            Region next = sized(200.0, 100.0);
            showAt(card, next, 100.0, false);
            assertSame(elsewhere, content.getParent());
        });
    }

    @Test
    public void aContentThatChangesSizeIsReportedOnceAfterTheLayoutPass() throws Exception {
        AtomicReference<MorphCard> cardRef = new AtomicReference<>();
        AtomicReference<Region> contentRef = new AtomicReference<>();
        AtomicInteger reports = new AtomicInteger();
        AtomicBoolean laidOutFirst = new AtomicBoolean();
        onFx(() -> {
            MorphCard card = cardInLayer();
            Region content = sized(200.0, 100.0);
            card.setOnContentResized(() -> {
                reports.incrementAndGet();
                laidOutFirst.set(!card.isNeedsLayout());
            });
            showAt(card, content, 100.0, false);
            cardRef.set(card);
            contentRef.set(content);
        });
        waitUntil(() -> !cardRef.get().isNeedsLayout());
        onFx(() -> {
            contentRef.get().setPrefHeight(160.0);
            assertEquals(0, reports.get(), "not from inside the change");
        });
        waitUntil(() -> reports.get() == 1);
        assertTrue(laidOutFirst.get());
        onFx(() -> cardRef.get().requestLayout());
        waitUntil(() -> !cardRef.get().isNeedsLayout());
        onFx(() -> {
            assertEquals(1, reports.get(), "once per new size");
            MorphCard card = cardRef.get();
            Dimension2D size = card.measure(contentRef.get());
            assertEquals(160.0 + 2 * PADDING, size.getHeight(), EPS);
        });
    }

    // ==================== Direction ====================

    @Test
    public void theSlideFollowsTheMainAxisOfTheMoveAndAShortMoveOnlyCrossFades() throws Exception {
        onFx(() -> {
            MorphCard card = cardInLayer();
            Region a = sized(200.0, 100.0);
            Region b = sized(200.0, 100.0);
            Region c = sized(200.0, 100.0);
            Region d = sized(200.0, 100.0);
            showAt(card, a, 400.0, false);
            showAt(card, b, 100.0, true);
            assertEquals(-100.0, b.getParent().getTranslateX(), EPS, "moving left comes in from the left");

            // Without an arrow the card's center moves.
            card.hide(false, null);
            card.measure(c);
            card.show(c, new Rectangle2D(100.0, 50.0, 202.0, 102.0), null, false);
            card.measure(d);
            card.show(d, new Rectangle2D(100.4, 50.0, 202.0, 102.0), null, true);
            assertEquals(0.0, d.getParent().getTranslateX(), EPS, "under a pixel: no slide");
            assertEquals(0.0, d.getParent().getTranslateY(), EPS);
            assertEquals(100.0, card.getLayoutX(), EPS, "still at the current frame");
        });
    }

    @Test
    public void aRightToLeftContentStillSlidesInScreenDirection() throws Exception {
        onFx(() -> {
            MorphCard card = cardInLayer();
            card.setContentOrientation(NodeOrientation.RIGHT_TO_LEFT);
            Region a = sized(200.0, 100.0);
            Region b = sized(200.0, 100.0);
            showAt(card, a, 100.0, false);
            showAt(card, b, 400.0, true);
            Node slot = b.getParent();
            layout(card);
            assertEquals(NodeOrientation.RIGHT_TO_LEFT, b.getEffectiveNodeOrientation());
            assertEquals(100.0, slot.getBoundsInParent().getMinX() - slot.getLayoutX(), EPS,
                    "the wrapper is shifted to the right on the screen");
        });
    }

    @Test
    public void inARightToLeftParentTheArrowStillPointsAtTheTip() throws Exception {
        onFx(() -> {
            MorphCard card = cardInLayer();
            Pane layer = (Pane) card.getParent();
            layer.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            Region content = sized(400.0, 100.0);
            Dimension2D size = card.measure(content);
            // Bounds and tip in the parent's own coordinates, as a caller computes them.
            card.show(content, new Rectangle2D(100.0, 50.0, size.getWidth(), size.getHeight()),
                    new Point2D(150.0, 42.0), false);
            layout(card);
            Region arrow = arrowOf(card);
            double arrowCenter = card.localToParent(arrow.getBoundsInParent()).getCenterX();
            assertEquals(150.0, arrowCenter, 0.5, "the arrow is where the tip is, in the parent");
        });
    }

    // ==================== Linked rectangle ====================

    @Test
    public void theLinkedRectangleMovesOnTheSameFramesAndAtTheSameProgressAsTheCard() throws Exception {
        onFx(() -> {
            MorphCard card = cardInLayer();
            AtomicReference<Rectangle2D> moved = new AtomicReference<>();
            AtomicInteger calls = new AtomicInteger();
            card.setOnLinkedMoved(rect -> {
                moved.set(rect);
                calls.incrementAndGet();
            });
            Region a = sized(200.0, 100.0);
            Region b = sized(300.0, 150.0);
            Rectangle2D from = new Rectangle2D(10.0, 20.0, 40.0, 30.0);
            Rectangle2D to = new Rectangle2D(410.0, 220.0, 80.0, 50.0);
            showLinked(card, a, 100.0, from, false);
            assertEquals(from, moved.get(), "placed at once without animation");
            assertEquals(1, calls.get());

            showLinked(card, b, 400.0, to, true);
            assertEquals(from, moved.get(), "starts from where it is");
            for (double millis : new double[]{40.0, 120.0, 260.0}) {
                seek(timeline(card), millis);
                double g = (card.getLayoutX() - 100.0) / (400.0 - 100.0);
                assertTrue(g > 0.0 && g < 1.0, "in the middle of the morph: " + g);
                assertRect(lerp(from, to, g), moved.get(), "at " + millis + "ms");
            }
            seek(timeline(card), 350.0);
            assertEquals(400.0, card.getLayoutX(), EPS);
            assertRect(to, moved.get(), "arrives with the card");
        });
    }

    @Test
    public void anInterruptedChangeMovesTheLinkedRectangleOnFromItsCurrentValue() throws Exception {
        onFx(() -> {
            MorphCard card = cardInLayer();
            AtomicReference<Rectangle2D> moved = new AtomicReference<>();
            card.setOnLinkedMoved(moved::set);
            Region a = sized(200.0, 100.0);
            Region b = sized(300.0, 150.0);
            Region c = sized(250.0, 120.0);
            Rectangle2D first = new Rectangle2D(10.0, 20.0, 40.0, 30.0);
            Rectangle2D second = new Rectangle2D(410.0, 220.0, 80.0, 50.0);
            Rectangle2D third = new Rectangle2D(60.0, 300.0, 20.0, 20.0);
            showLinked(card, a, 100.0, first, false);
            showLinked(card, b, 400.0, second, true);
            seek(timeline(card), 120.0);
            Rectangle2D interrupted = moved.get();
            double cardX = card.getLayoutX();

            showLinked(card, c, 50.0, third, true);
            assertRect(interrupted, moved.get(), "no jump when the new change starts");
            seek(timeline(card), 100.0);
            double g = (card.getLayoutX() - cardX) / (50.0 - cardX);
            assertTrue(g > 0.0 && g < 1.0, "in the middle of the new morph: " + g);
            assertRect(lerp(interrupted, third, g), moved.get(), "from the interrupted value");
        });
    }

    @Test
    public void placingMovesTheLinkedRectangleAtOnceAndEndsItsInterpolation() throws Exception {
        onFx(() -> {
            MorphCard card = cardInLayer();
            AtomicReference<Rectangle2D> moved = new AtomicReference<>();
            AtomicInteger calls = new AtomicInteger();
            card.setOnLinkedMoved(rect -> {
                moved.set(rect);
                calls.incrementAndGet();
            });
            Region a = sized(200.0, 100.0);
            Region b = sized(300.0, 150.0);
            showLinked(card, a, 100.0, new Rectangle2D(10.0, 20.0, 40.0, 30.0), false);
            showLinked(card, b, 400.0, new Rectangle2D(410.0, 220.0, 80.0, 50.0), true);
            seek(timeline(card), 100.0);

            Rectangle2D placed = new Rectangle2D(200.0, 200.0, 60.0, 60.0);
            card.place(new Rectangle2D(250.0, 300.0, 302.0, 152.0), new Point2D(270.0, 292.0), placed);
            assertEquals(placed, moved.get());
            int callsAfterPlace = calls.get();
            seek(timeline(card), 300.0);
            assertEquals(placed, moved.get(), "the run no longer moves it");
            assertEquals(callsAfterPlace, calls.get());
            assertEquals(250.0, card.getLayoutX(), EPS);

            // Hiding clears the rectangle without a call; the next show starts
            // it again from where it is put.
            card.hide(false, null);
            assertEquals(callsAfterPlace, calls.get(), "not called when cleared");
            showLinked(card, a, 100.0, placed, false);
            assertEquals(callsAfterPlace + 1, calls.get(), "set again after a hide");
        });
    }

    @Test
    public void steeringKeepsTheProgressAndRewritesTheCurrentFrameTowardsTheNewEnd() throws Exception {
        onFx(() -> {
            MorphCard card = cardInLayer();
            AtomicReference<Rectangle2D> moved = new AtomicReference<>();
            card.setOnLinkedMoved(moved::set);
            Region a = sized(200.0, 100.0);
            Region b = sized(300.0, 150.0);
            Rectangle2D from = new Rectangle2D(10.0, 20.0, 40.0, 30.0);
            showLinked(card, a, 100.0, from, false);
            showLinked(card, b, 400.0, new Rectangle2D(410.0, 220.0, 80.0, 50.0), true);
            Timeline running = timeline(card);
            seek(running, 100.0);
            double g = (card.getLayoutX() - 100.0) / (400.0 - 100.0);

            Rectangle2D steered = new Rectangle2D(500.0, 100.0, 70.0, 40.0);
            card.steer(new Rectangle2D(600.0, 50.0, 302.0, 152.0), new Point2D(620.0, 42.0), steered);
            assertSame(running, timeline(card), "the same run goes on");
            assertEquals(100.0, running.getCurrentTime().toMillis(), EPS, "at the same progress");
            assertEquals(100.0 + (600.0 - 100.0) * g, card.getLayoutX(), EPS, "rewritten at once");
            assertRect(lerp(from, steered, g), moved.get(), "the linked rectangle too");
            Node slotB = b.getParent();
            double opacity = slotB.getOpacity();
            assertTrue(opacity > 0.0 && opacity < 1.0, "the contents keep fading: " + opacity);

            seek(running, 350.0);
            assertEquals(600.0, card.getLayoutX(), EPS);
            assertRect(steered, moved.get(), "ends at the new end");
            assertTrue(has(card, "arrow-top"));
            running.getOnFinished().handle(null);
            running.stop();

            // Without a change that moves the card, it is a place.
            Rectangle2D placed = new Rectangle2D(30.0, 30.0, 10.0, 10.0);
            card.steer(new Rectangle2D(150.0, 80.0, 302.0, 152.0), new Point2D(170.0, 72.0), placed);
            assertNull(timeline(card));
            assertEquals(150.0, card.getLayoutX(), EPS);
            assertEquals(placed, moved.get());
        });
    }

    @Test
    public void withoutALinkedRectangleTheCallbackNeverRuns() throws Exception {
        onFx(() -> {
            MorphCard card = cardInLayer();
            AtomicInteger calls = new AtomicInteger();
            card.setOnLinkedMoved(rect -> calls.incrementAndGet());
            Region a = sized(200.0, 100.0);
            Region b = sized(300.0, 150.0);
            showAt(card, a, 100.0, true);
            seek(timeline(card), 150.0);
            showAt(card, b, 400.0, true);
            seek(timeline(card), 175.0);
            card.place(new Rectangle2D(250.0, 50.0, 302.0, 152.0), new Point2D(270.0, 42.0));
            seek(timeline(card), 350.0);
            card.hide(true, null);
            seek(timeline(card), 120.0);
            assertEquals(0, calls.get());
        });
    }

    // ==================== Helpers ====================

    private static void showLinked(MorphCard card, Region content, double x, Rectangle2D linked, boolean animated) {
        Dimension2D size = card.measure(content);
        card.show(content, new Rectangle2D(x, 50.0, size.getWidth(), size.getHeight()),
                new Point2D(x + 20.0, 42.0), linked, animated);
    }

    private static Rectangle2D lerp(Rectangle2D from, Rectangle2D to, double f) {
        return new Rectangle2D(from.getMinX() + (to.getMinX() - from.getMinX()) * f,
                from.getMinY() + (to.getMinY() - from.getMinY()) * f,
                from.getWidth() + (to.getWidth() - from.getWidth()) * f,
                from.getHeight() + (to.getHeight() - from.getHeight()) * f);
    }

    private static void assertRect(Rectangle2D expected, Rectangle2D actual, String message) {
        assertNotNull(actual, message);
        assertEquals(expected.getMinX(), actual.getMinX(), EPS, message + " (x)");
        assertEquals(expected.getMinY(), actual.getMinY(), EPS, message + " (y)");
        assertEquals(expected.getWidth(), actual.getWidth(), EPS, message + " (width)");
        assertEquals(expected.getHeight(), actual.getHeight(), EPS, message + " (height)");
    }

    private MorphCard cardInLayer() {
        if (stage == null) {
            stage = new Stage();
            // The theme styles the card only under its hosts, and the card takes its
            // colors from the host, so the host carries the theme like RXTour does. The
            // tour's 12px content padding is turned off so the tests measure the card's
            // own frame.
            Pane host = new Pane() {
                @Override
                public String getUserAgentStylesheet() {
                    return Resources.USER_AGENT_STYLESHEET;
                }
            };
            host.getStyleClass().add("rx-tour");
            Scene scene = new Scene(host, 800.0, 600.0);
            scene.getStylesheets().add("data:text/css,"
                    + ".rx-tour > .morph-card > .viewport > .content-wrapper { -fx-padding: 0; }");
            stage.setScene(scene);
            stage.show();
        }
        MorphCard card = new MorphCard();
        ((Pane) stage.getScene().getRoot()).getChildren().add(card);
        return card;
    }

    // Shows the content with its card's left edge at x, the arrow pointing up
    // at the middle of a 40px wide item above it.
    private static void showAt(MorphCard card, Region content, double x, boolean animated) {
        Dimension2D size = card.measure(content);
        double arrowY = 42.0;
        card.show(content, new Rectangle2D(x, 50.0, size.getWidth(), size.getHeight()),
                new Point2D(x + 20.0, arrowY), animated);
    }

    private static Region sized(double width, double height) {
        Region region = new Region();
        region.setPrefSize(width, height);
        return region;
    }

    private static void layout(Parent node) {
        node.applyCss();
        node.layout();
    }

    private static Region arrowOf(MorphCard card) {
        for (Node child : card.getChildrenUnmodifiable()) {
            if (child.getStyleClass().contains("arrow")) {
                return (Region) child;
            }
        }
        return null;
    }

    private static List<Node> contentsOf(MorphCard card) {
        return card.lookupAll(".content-wrapper").stream()
                .flatMap(slot -> ((Parent) slot).getChildrenUnmodifiable().stream())
                .toList();
    }

    private static boolean has(Node node, String pseudoClass) {
        return node.getPseudoClassStates().contains(PseudoClass.getPseudoClass(pseudoClass));
    }

    private static Timeline timeline(MorphCard card) {
        try {
            Field field = MorphCard.class.getDeclaredField("timeline");
            field.setAccessible(true);
            return (Timeline) field.get(card);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    // A stopped timeline only syncs its time on jumpTo; a paused one writes.
    private static void seek(Timeline timeline, double millis) {
        if (timeline.getStatus() == Animation.Status.STOPPED) {
            timeline.play();
        }
        timeline.pause();
        timeline.jumpTo(Duration.millis(millis));
    }

    private static void waitUntil(BooleanSupplier condition) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (System.nanoTime() < deadline) {
            AtomicBoolean met = new AtomicBoolean();
            onFx(() -> met.set(condition.getAsBoolean()));
            if (met.get()) {
                return;
            }
            Thread.sleep(16);
        }
        throw new AssertionError("condition not met in time");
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
