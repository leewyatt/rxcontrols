package io.github.leewyatt.rxcontrols;

import atlantafx.base.theme.PrimerDark;
import atlantafx.base.theme.PrimerLight;
import io.github.leewyatt.rxcontrols.RXTour.EndReason;
import io.github.leewyatt.rxcontrols.event.RXTourEvent;
import io.github.leewyatt.rxcontrols.internal.popup.MorphCard;
import io.github.leewyatt.rxcontrols.skins.RXTourSkin;
import io.github.leewyatt.rxcontrols.theme.RXAtlantaFXThemeBridge;
import javafx.animation.Animation;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.event.Event;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.effect.DropShadow;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Path;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link RXTourSkin} in a shown window with real pulses: the first
 * frame of a step, the nodes and style classes and the themes, what the mouse
 * reaches through the backdrop and the cut-out, where the card goes, the cut-out
 * and the backdrop moving with the card, following a target, a target that
 * disappears, the end, skin replacement and the content given back.
 */
public class RXTourSkinTest {

    private static final double EPS = 0.01;
    // .rx-tour > .morph-card: 1px padding; > .viewport > .content-wrapper: 12px.
    private static final double CARD_CHROME = 2.0 + 24.0;
    private static final double PADDING = 6.0;
    private static final double GAP = 4.0;

    private Stage stage;
    private RXOverlayPane pane;
    private Pane page;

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

    // ==================== First frame ====================

    // The card is measured, shown and laid out in the pulse callback after the
    // layout pass. What a callback after it sees is what that frame draws.
    @Test
    public void theFrameThatShowsAStepHasTheCardItsViewAndItsArrowLaidOut() throws Exception {
        List<String> problems = new ArrayList<>();
        AtomicReference<RXTour> tourRef = new AtomicReference<>();
        AtomicReference<Node> viewSeen = new AtomicReference<>();
        AtomicBoolean checked = new AtomicBoolean();
        onFx(() -> {
            Button target = button("Target", 300.0, 120.0);
            Button other = button("Other", 80.0, 300.0);
            RXTour tour = new RXTour(
                    new RXTourStep(target, "Target", "A description long enough to wrap onto a second line of "
                            + "the card, and a third one too, so the view gets its height from the width."),
                    new RXTourStep(other, "Other", "Short."));
            tour.setAnimated(false);
            tour.start(target);
            tourRef.set(tour);
            // Added after the tour's own callback, so it runs after it.
            stage.getScene().addPostLayoutPulseListener(() -> {
                Node view = shownView(tour);
                if (view == null || view == viewSeen.get()) {
                    return;
                }
                viewSeen.set(view);
                problems.addAll(firstFrameProblems(tour, (Region) view));
                checked.set(true);
            });
        });
        waitUntil(checked::get);
        assertTrue(problems.isEmpty(), "first step: " + problems);
        checked.set(false);
        onFx(() -> tourRef.get().next());
        waitUntil(checked::get);
        assertTrue(problems.isEmpty(), "second step: " + problems);
        checked.set(false);
        onFx(() -> tourRef.get().previous());
        waitUntil(checked::get);
        assertTrue(problems.isEmpty(), "first step again: " + problems);
    }

    // ==================== Nodes ====================

    @Test
    public void theNodesCarryTheirStyleClassesAndTheCardIsAPopupCard() throws Exception {
        RXTour tour = startedTour(false);
        onFx(() -> {
            List<String> kinds = tour.getChildrenUnmodifiable().stream()
                    .map(child -> String.join(" ", child.getStyleClass())).toList();
            assertEquals(List.of("backdrop", "shield", "morph-card"), kinds);
            for (Node child : tour.getChildrenUnmodifiable()) {
                assertFalse(child.isManaged(), "moves without asking the tour for a layout");
            }
            Node view = shownView(tour);
            assertTrue(view.getStyleClass().contains("step"));
            assertNotNull(view.lookup(".step > .header > .title"));
            assertNotNull(view.lookup(".step > .header > .close-button > .icon"));
            assertNotNull(view.lookup(".step > .body"));
            assertNotNull(view.lookup(".step > .footer > .indicators > .indicator"));
            assertNotNull(view.lookup(".step > .footer > .next-button"));
            assertNotNull(view.lookup(".step > .footer > .previous-button"));
            List<Node> dots = new ArrayList<>(view.lookupAll(".indicator"));
            assertEquals(3, dots.size());
            assertTrue(has(dots.get(0), "selected"));
            assertFalse(has(dots.get(1), "selected"));
            assertFalse(view.lookup(".previous-button").isVisible(), "no previous button on the first step");
            assertEquals("Close", view.lookup(".close-button").getAccessibleText());
            Button next = (Button) view.lookup(".next-button");
            assertTrue(has(next, "default"), "drawn as the theme's default button");
            assertFalse(next.isDefaultButton(), "without taking Enter from the page's own");
        });
    }

    // Its hover fill and focus ring are round, so it is as tall as it is wide,
    // although a button with no text is otherwise as tall as a line of text.
    @Test
    public void theCloseButtonIsAsTallAsItIsWide() throws Exception {
        RXTour tour = startedTour(false);
        onFx(() -> {
            Region close = (Region) shownView(tour).lookup(".close-button");
            assertTrue(close.getWidth() > 0.0);
            assertEquals(close.getWidth(), close.getHeight(), EPS);
        });
    }

    // A light AtlantaFX theme's shadow color is an opaque light gray, a white haze
    // on the backdrop, so the card casts a translucent black shadow instead.
    @Test
    public void onALightAtlantaFXThemeTheTourCardCastsABlackShadow() throws Exception {
        AtomicReference<RXTour> tourRef = new AtomicReference<>();
        try {
            onFx(() -> {
                Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
                RXTour tour = tourWithThreeSteps(true);
                tour.setAnimated(false);
                tour.start(page);
                tourRef.set(tour);
            });
            waitUntil(() -> shownView(tourRef.get()) != null);
            onFx(() -> {
                Color shadow = ((DropShadow) card(tourRef.get()).getEffect()).getColor();
                assertEquals(0.0, shadow.getRed() + shadow.getGreen() + shadow.getBlue(), EPS, "a black shadow");
                assertEquals(0.3, shadow.getOpacity(), EPS, "at 30%");
            });
        } finally {
            closeWindowAndRestoreModena();
        }
    }

    @Test
    public void theTourResolvesItsTokensInBothThemes() throws Exception {
        List<String> modena = captureCssMessages(() -> {
            RXTour tour = tourWithThreeSteps(false);
            tour.setAnimated(false);
            tour.start(page);
            pane.applyCss();
            pane.layout();
        });
        waitUntil(() -> shownView((RXTour) pane.lookup(".rx-tour")) != null);
        assertTrue(unresolved(modena).isEmpty(), "unresolved: " + unresolved(modena));
        onFx(() -> {
            stage.hide();
            stage = null;
        });
        List<String> atlantafx;
        try {
            atlantafx = captureCssMessages(() -> {
                Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
                RXTour tour = tourWithThreeSteps(true);
                tour.setAnimated(false);
                tour.start(page);
                pane.applyCss();
                pane.layout();
            });
            waitUntil(() -> shownView((RXTour) pane.lookup(".rx-tour")) != null);
        } finally {
            closeWindowAndRestoreModena();
        }
        assertTrue(unresolved(atlantafx).isEmpty(), "unresolved: " + unresolved(atlantafx));
    }

    // A dialog's backdrop lightens a dark AtlantaFX theme, as AtlantaFX's own modal
    // overlay does. The tour's stays black, so its target is the brightest part of
    // the window, and its card is lifted above the theme's raised surface.
    @Test
    public void onADarkAtlantaFXThemeTheTourKeepsABlackBackdropAndALiftedCard() throws Exception {
        AtomicReference<RXTour> tourRef = new AtomicReference<>();
        try {
            onFx(() -> {
                Application.setUserAgentStylesheet(new PrimerDark().getUserAgentStylesheet());
                RXTour tour = tourWithThreeSteps(true);
                tour.setAnimated(false);
                tour.start(page);
                tourRef.set(tour);
            });
            waitUntil(() -> shownView(tourRef.get()) != null);
            onFx(() -> {
                Color backdrop = (Color) ((Path) tourRef.get().lookup(".backdrop")).getFill();
                assertEquals(0.0, backdrop.getRed() + backdrop.getGreen() + backdrop.getBlue(), EPS, "a black backdrop");
                assertEquals(0.6, backdrop.getOpacity(), EPS, "at 60%");
                List<BackgroundFill> fills = card(tourRef.get()).getBackground().getFills();
                Color fill = (Color) fills.get(fills.size() - 1).getFill();
                assertTrue(fill.getBrightness() > Color.web("#161b22").getBrightness(),
                        "the card is lighter than Primer Dark's raised surface: " + fill);
            });
        } finally {
            closeWindowAndRestoreModena();
        }
    }

    // ==================== Picking ====================

    @Test
    public void theMouseReachesTheTargetThroughTheCutOutAndTheBackdropEverywhereElse() throws Exception {
        RXTour tour = startedTour(false);
        onFx(() -> {
            Button target = (Button) tour.getSteps().get(0).getTarget();
            Point2D inHole = target.localToScene(5.0, 5.0);
            assertTrue(isInside(pick(inHole), target), "the target, through the cut-out: " + pick(inHole));
            Node backdrop = tour.lookup(".backdrop");
            assertSame(backdrop, pick(new Point2D(20.0, 580.0)), "the backdrop around it");

            tour.setBackdropVisible(false);
            assertEquals(0.0, backdrop.getOpacity(), EPS);
            assertSame(backdrop, pick(new Point2D(20.0, 580.0)), "an invisible backdrop still takes the mouse");

            tour.setTargetInteractive(false);
            Node shield = tour.lookup(".shield");
            assertSame(shield, pick(inHole), "the shield over a target that cannot be used");
        });
    }

    @Test
    public void theTargetOfAStepThatWaitsForItCanAlwaysBeUsed() throws Exception {
        RXTour tour = startedTour(false);
        onFx(() -> {
            Button target = (Button) tour.getSteps().get(0).getTarget();
            Point2D inHole = target.localToScene(5.0, 5.0);
            tour.setTargetInteractive(false);
            assertSame(tour.lookup(".shield"), pick(inHole));
            tour.getSteps().get(0).setAdvanceOn(ActionEvent.ACTION);
            assertTrue(isInside(pick(inHole), target), "usable for its event: " + pick(inHole));
        });
    }

    @Test
    public void aClickOnTheBackdropEndsOnlyWhenAskedAndTheShieldNever() throws Exception {
        RXTour tour = startedTour(false);
        List<String> events = new ArrayList<>();
        onFx(() -> {
            tour.addEventFilter(RXTourEvent.ANY, event -> events.add(event.getEventType().getName()));
            Node backdrop = tour.lookup(".backdrop");
            Node shield = tour.lookup(".shield");
            click(backdrop);
            assertTrue(tour.isShowing(), "closeOnBackdropClick is off");
            tour.setCloseOnBackdropClick(true);
            tour.setTargetInteractive(false);
            click(shield);
            assertTrue(tour.isShowing(), "the shield is not the backdrop");
            click(backdrop);
            assertFalse(tour.isShowing());
            assertEquals(List.of("RX_TOUR_END_REQUEST", "RX_TOUR_ENDED"), events);
        });
    }

    @Test
    public void whileTheTourFadesOutTheMouseReachesThePage() throws Exception {
        RXTour tour = startedTour(true);
        waitForOpened(tour);
        onFx(() -> {
            tour.end();
            assertNotNull(tour.getParent(), "fading out");
            Node hit = pick(new Point2D(20.0, 580.0));
            assertFalse(isInside(hit, tour), "the backdrop lets the mouse through: " + hit);
        });
    }

    // ==================== Geometry ====================

    @Test
    public void theCardGoesBelowOrBesideTheCutOutWithTheArrowOnTheFacingEdge() throws Exception {
        RXTour tour = startedTour(false);
        onFx(() -> {
            MorphCard card = card(tour);
            Bounds hole = holeOf(tour);
            Button target = (Button) tour.getSteps().get(0).getTarget();
            Bounds targetBounds = tour.sceneToLocal(target.localToScene(target.getLayoutBounds()));
            assertEquals(targetBounds.getMinX() - PADDING, hole.getMinX(), EPS, "the padding around the target");
            assertEquals(targetBounds.getWidth() + 2.0 * PADDING, hole.getWidth(), EPS);
            assertTrue(has(card, "arrow-top"));
            double depth = card.arrowDepth(Side.TOP);
            assertEquals(hole.getMaxY() + GAP + depth, card.getLayoutY(), 0.5, "the gap ends at the arrow tip");
            Region arrow = arrow(card);
            assertEquals(hole.getCenterX(), card.getLayoutX() + arrow.getLayoutX() + arrow.getWidth() / 2.0, 0.5);
        });
        showAndWait(() -> tour.setPlacement(RXPlacement.RIGHT));
        onFx(() -> {
            MorphCard card = card(tour);
            Bounds hole = holeOf(tour);
            assertTrue(has(card, "arrow-left"));
            double depth = card.arrowDepth(Side.LEFT);
            assertEquals(hole.getMaxX() + GAP + depth, card.getLayoutX(), 0.5);
            Region arrow = arrow(card);
            assertEquals(hole.getCenterY(), card.getLayoutY() + arrow.getLayoutY() + arrow.getHeight() / 2.0, 0.5);
        });
    }

    @Test
    public void aCardWithNoRoomAboveOrBelowATallTargetGoesBesideIt() throws Exception {
        RXTour tour = startedTour(false);
        AtomicReference<Region> columnRef = new AtomicReference<>();
        onFx(() -> {
            Region column = new Region();
            column.setStyle("-fx-background-color: lightgray;");
            column.setPrefSize(160.0, 500.0);
            column.relocate(40.0, 60.0);
            page.getChildren().add(column);
            columnRef.set(column);
        });
        showAndWait(() -> tour.getSteps().get(0).setTarget(columnRef.get()));
        onFx(() -> {
            MorphCard card = card(tour);
            Bounds hole = holeOf(tour);
            assertTrue(has(card, "arrow-left"), "beside the column, the arrow on its left edge");
            assertEquals(hole.getMaxX() + GAP + card.arrowDepth(Side.LEFT), card.getLayoutX(), 0.5);
            Region view = (Region) shownView(tour);
            assertEquals(view.prefHeight(view.getWidth()) + CARD_CHROME, card.getHeight(), 0.5, "not cut short");
        });
    }

    @Test
    public void aStepWithoutATargetIsCenteredWithoutAnArrowAndTheCutOutClosesInTheMiddle() throws Exception {
        RXTour tour = startedTour(false);
        showAndWait(() -> tour.getSteps().get(0).setTarget(null));
        onFx(() -> {
            MorphCard card = card(tour);
            assertNull(arrow(card));
            assertEquals(tour.getWidth() / 2.0, card.getLayoutX() + card.getWidth() / 2.0, 1.0);
            assertEquals(tour.getHeight() / 2.0, card.getLayoutY() + card.getHeight() / 2.0, 1.0);
            Bounds hole = holeOf(tour);
            assertEquals(0.0, hole.getWidth(), EPS);
            assertEquals(tour.getWidth() / 2.0, hole.getMinX(), EPS);
        });
    }

    @Test
    public void theCardIsAtLeast240AndAtMost360Wide() throws Exception {
        RXTour tour = startedTour(false);
        onFx(() -> assertEquals(240.0 + CARD_CHROME, card(tour).getWidth(), EPS, "a short text"));
        onFx(() -> tour.getSteps().get(0).setDescription("A description that is much longer than the widest card, "
                + "so that it has to wrap onto several lines to fit."));
        waitUntil(() -> Math.abs(card(tour).getWidth() - 360.0 - CARD_CHROME) < EPS);
    }

    @Test
    public void aShortPaneShrinksTheBodyAndKeepsTheButtonsInTheCard() throws Exception {
        RXTour tour = startedTour(false);
        onFx(() -> tour.getSteps().get(0).setDescription("A long description that wraps onto many lines. "
                .repeat(8)));
        waitUntil(() -> card(tour).getWidth() > 300.0);
        // Too short for the card above, below and beside the target.
        onFx(() -> stage.setHeight(200.0));
        waitUntil(() -> {
            Region view = (Region) shownView(tour);
            return view != null && card(tour).getHeight() < view.prefHeight(view.getWidth());
        });
        onFx(() -> {
            MorphCard card = card(tour);
            Region view = (Region) shownView(tour);
            assertTrue(card.getLayoutY() >= 0.0 && card.getLayoutY() + card.getHeight() <= tour.getHeight(),
                    "the card fits the pane");
            Node next = view.lookup(".next-button");
            Bounds inCard = card.sceneToLocal(next.localToScene(next.getLayoutBounds()));
            assertTrue(inCard.getMinY() >= 0.0 && inCard.getMaxY() <= card.getHeight(),
                    "the buttons stay in the card: " + inCard + " in " + card.getHeight());
            ScrollPane body = (ScrollPane) view.lookup(".body");
            Region description = (Region) body.getContent();
            assertTrue(body.getHeight() < description.prefHeight(body.getWidth()), "the body scrolls");
        });
    }

    // ==================== In step with the card ====================

    @Test
    public void theCutOutIsTheCardsLinkedRectangleAndTheBackdropFadesWithTheCard() throws Exception {
        RXTour tour = startedTour(true);
        onFx(() -> {
            MorphCard card = card(tour);
            Timeline opening = timeline(card);
            assertNotNull(opening, "the card fades in");
            seek(opening, 75.0);
            double opacity = card.getOpacity();
            assertTrue(opacity > 0.0 && opacity < 1.0, "half way: " + opacity);
            assertEquals(opacity, tour.lookup(".backdrop").getOpacity(), EPS, "the backdrop fades in with it");
            seek(opening, 150.0);
            opening.getOnFinished().handle(null);
            opening.stop();
        });
        showAndWait(tour::next);
        onFx(() -> {
            MorphCard card = card(tour);
            Timeline morph = timeline(card);
            assertNotNull(morph);
            for (double millis : new double[]{60.0, 175.0, 290.0}) {
                seek(morph, millis);
                Rectangle2D linked = linked(card);
                Bounds hole = holeOf(tour);
                assertEquals(linked.getMinX(), hole.getMinX(), EPS, "at " + millis);
                assertEquals(linked.getMinY(), hole.getMinY(), EPS);
                assertEquals(linked.getWidth(), hole.getWidth(), EPS);
                assertEquals(1.0, tour.lookup(".backdrop").getOpacity(), EPS, "the backdrop stays while the card moves");
            }
        });
    }

    // ==================== Following ====================

    @Test
    public void theCardFollowsAMovingTargetAndAResizedPane() throws Exception {
        RXTour tour = startedTour(false);
        AtomicReference<Double> before = new AtomicReference<>();
        onFx(() -> before.set(card(tour).getLayoutX()));
        Button target = (Button) tour.getSteps().get(0).getTarget();
        onFx(() -> target.relocate(target.getLayoutX() + 100.0, target.getLayoutY() + 40.0));
        waitUntil(() -> Math.abs(card(tour).getLayoutX() - before.get() - 100.0) < 0.5);
        onFx(() -> {
            Bounds hole = holeOf(tour);
            Bounds targetBounds = tour.sceneToLocal(target.localToScene(target.getLayoutBounds()));
            assertEquals(targetBounds.getMinX() - PADDING, hole.getMinX(), EPS);
            assertEquals(targetBounds.getMinY() - PADDING, hole.getMinY(), EPS);
        });
        showAndWait(() -> tour.getSteps().get(0).setTarget(null));
        onFx(() -> stage.setWidth(600.0));
        waitUntil(() -> tour.getWidth() < 700.0
                && Math.abs(card(tour).getLayoutX() + card(tour).getWidth() / 2.0 - tour.getWidth() / 2.0) < 1.0);
        onFx(() -> assertEquals(tour.getWidth(), ((Path) tour.lookup(".backdrop")).getLayoutBounds().getWidth(), 1.0,
                "the backdrop covers the resized pane"));
    }

    @Test
    public void aTargetMovingDuringAChangeIsSteeredToWithoutStartingOver() throws Exception {
        RXTour tour = startedTour(true);
        waitForOpened(tour);
        showAndWait(tour::next);
        AtomicReference<Timeline> morph = new AtomicReference<>();
        AtomicReference<Double> x = new AtomicReference<>();
        Button target = (Button) tour.getSteps().get(1).getTarget();
        onFx(() -> {
            morph.set(timeline(card(tour)));
            seek(morph.get(), 100.0);
            x.set(card(tour).getLayoutX());
            target.relocate(target.getLayoutX() + 200.0, target.getLayoutY());
        });
        waitUntil(() -> card(tour).getLayoutX() != x.get());
        onFx(() -> {
            assertSame(morph.get(), timeline(card(tour)), "the same change goes on");
            assertEquals(100.0, morph.get().getCurrentTime().toMillis(), EPS, "at the same progress");
            double moved = card(tour).getLayoutX() - x.get();
            assertTrue(moved > 0.0 && moved < 200.0, "part of the way at once: " + moved);
            seek(morph.get(), 350.0);
            Bounds hole = holeOf(tour);
            Bounds targetBounds = tour.sceneToLocal(target.localToScene(target.getLayoutBounds()));
            assertEquals(targetBounds.getMinX() - PADDING, hole.getMinX(), EPS, "ends at the target");
        });
    }

    @Test
    public void aTargetThatDisappearsCentersTheStepUntilItIsBack() throws Exception {
        RXTour tour = startedTour(false);
        Button target = (Button) tour.getSteps().get(0).getTarget();
        onFx(() -> target.setVisible(false));
        waitUntil(() -> arrow(card(tour)) == null);
        onFx(() -> {
            assertEquals(0.0, holeOf(tour).getWidth(), EPS, "the cut-out closed");
            assertTrue(tour.isShowing(), "the tour goes on");
            assertEquals(0, tour.getCurrentIndex());
            target.setVisible(true);
        });
        waitUntil(() -> arrow(card(tour)) != null);
        onFx(() -> assertTrue(holeOf(tour).getWidth() > 0.0));
    }

    // ==================== Scroll into view ====================

    @Test
    public void enteringAStepScrollsNestedScrollPanesToTheMiddleOfTheTarget() throws Exception {
        AtomicReference<RXTour> tourRef = new AtomicReference<>();
        AtomicReference<ScrollPane> outerRef = new AtomicReference<>();
        AtomicReference<ScrollPane> innerRef = new AtomicReference<>();
        AtomicReference<Button> deepRef = new AtomicReference<>();
        onFx(() -> {
            Button first = button("First", 600.0, 40.0);
            Button deep = new Button("Deep");
            ScrollPane inner = new ScrollPane(new VBox(new Region() {
                {
                    setPrefHeight(400.0);
                }
            }, deep, new Region() {
                {
                    setPrefHeight(400.0);
                }
            }));
            inner.setPrefSize(200.0, 100.0);
            VBox outerContent = new VBox(new Region() {
                {
                    setPrefHeight(600.0);
                }
            }, inner, new Region() {
                {
                    setPrefHeight(600.0);
                }
            });
            ScrollPane outer = new ScrollPane(outerContent);
            outer.setPrefSize(300.0, 250.0);
            outer.relocate(20.0, 20.0);
            page.getChildren().add(outer);
            page.applyCss();
            page.layout();
            RXTour tour = new RXTour(new RXTourStep(first, "First", "Short."),
                    new RXTourStep(deep, "Deep", "Deep in two scroll panes."));
            tour.setAnimated(false);
            tour.start(page);
            tourRef.set(tour);
            outerRef.set(outer);
            innerRef.set(inner);
            deepRef.set(deep);
        });
        RXTour tour = tourRef.get();
        waitUntil(() -> shownView(tour) != null);
        onFx(() -> {
            assertEquals(0.0, outerRef.get().getVvalue(), EPS);
            tour.setScrollIntoView(false);
            tour.next();
            assertEquals(0.0, outerRef.get().getVvalue(), EPS, "not scrolled when turned off");
            assertEquals(0.0, innerRef.get().getVvalue(), EPS);
            tour.previous();
            tour.setScrollIntoView(true);
            tour.next();
        });
        waitUntil(() -> shownView(tour) != null
                && "Deep".equals(((Label) shownView(tour).lookup(".title")).getText()));
        onFx(() -> {
            Button deep = deepRef.get();
            assertMiddle(innerRef.get(), deep);
            assertMiddle(outerRef.get(), deep);
            Bounds hole = holeOf(tour);
            Bounds target = tour.sceneToLocal(deep.localToScene(deep.getLayoutBounds()));
            assertEquals(target.getMinY() - PADDING, hole.getMinY(), EPS, "the cut-out is where the target is now");
        });
    }

    // ==================== Lifecycle ====================

    @Test
    public void theEndFadesOutThenLeavesThePaneAndGivesTheContentBack() throws Exception {
        Label content = new Label("Custom content");
        RXTour tour = startedTour(true, content);
        waitForOpened(tour);
        List<String> events = new CopyOnWriteArrayList<>();
        onFx(() -> {
            assertNotNull(content.getParent(), "in the card");
            tour.addEventFilter(RXTourEvent.ANY, event -> events.add(event.getEventType().getName()));
            tour.end();
            assertTrue(events.isEmpty(), "not before the fade-out");
            assertNotNull(tour.getParent());
        });
        waitUntil(() -> !events.isEmpty());
        onFx(() -> {
            assertEquals(List.of("RX_TOUR_ENDED"), events);
            assertNull(tour.getParent());
            assertNull(content.getParent(), "given back");
        });
    }

    // An application keeps its tour and runs it again from a menu: the views
    // of a run that has ended must not stay reachable from the tour.
    @Test
    public void theViewsOfAnEndedRunCanBeCollected() throws Exception {
        RXTour tour = startedTour(false);
        AtomicReference<WeakReference<Node>> viewRef = new AtomicReference<>();
        onFx(() -> {
            viewRef.set(new WeakReference<>(shownView(tour)));
            tour.getSteps().get(1).getTarget().requestFocus();
            tour.end();
            assertNull(tour.getParent());
        });
        // A pulse or two, for the scene to let go of what it last laid out.
        showAndWait(() -> {
        });
        showAndWait(() -> {
        });
        for (int i = 0; i < 20 && viewRef.get().get() != null; i++) {
            System.gc();
            Thread.sleep(50);
        }
        assertNull(viewRef.get().get(), "the view of the ended run is still reachable");
    }

    @Test
    public void aNewSkinShowsTheRunningTourAgainWithoutEvents() throws Exception {
        Label content = new Label("Custom content");
        RXTour tour = startedTour(false, content);
        List<String> events = new CopyOnWriteArrayList<>();
        AtomicReference<Node> oldView = new AtomicReference<>();
        onFx(() -> {
            tour.addEventFilter(RXTourEvent.ANY, event -> events.add(event.getEventType().getName()));
            oldView.set(shownView(tour));
            tour.setSkin(new RXTourSkin(tour) {
            });
            assertTrue(tour.isShowing());
            assertEquals(0, tour.getCurrentIndex());
        });
        waitUntil(() -> shownView(tour) != null && shownView(tour) != oldView.get());
        onFx(() -> {
            assertTrue(events.isEmpty(), "no events: " + events);
            assertEquals(3, tour.getChildrenUnmodifiable().size(), "only the new skin's nodes");
            assertTrue(isInside(content, card(tour)), "the content moved to the new card");
            assertEquals(1.0, card(tour).getOpacity(), EPS, "no opening animation");
        });
    }

    @Test
    public void withoutASkinTheEndIsImmediate() throws Exception {
        RXTour tour = startedTour(true);
        waitForOpened(tour);
        List<String> events = new ArrayList<>();
        onFx(() -> {
            tour.addEventFilter(RXTourEvent.ANY, event -> events.add(event.getEventType().getName()));
            tour.setSkin(null);
            tour.next();
            tour.end();
            assertEquals(List.of("RX_TOUR_STEP_SHOWN", "RX_TOUR_ENDED"), events);
            assertNull(tour.getParent());
        });
    }

    @Test
    public void replacingTheSkinWhileFadingOutEndsTheFade() throws Exception {
        RXTour tour = startedTour(true);
        waitForOpened(tour);
        List<String> events = new ArrayList<>();
        onFx(() -> {
            tour.addEventFilter(RXTourEvent.ANY, event -> events.add(event.getEventType().getName()
                    + (event.getReason() == null ? "" : " " + event.getReason())));
            tour.end();
            assertTrue(events.isEmpty());
            tour.setSkin(new RXTourSkin(tour) {
            });
            assertEquals(List.of("RX_TOUR_ENDED PROGRAMMATIC"), events);
            assertNull(tour.getParent());
        });
    }

    @Test
    public void leavingTheWindowEndsTheTourAtOnce() throws Exception {
        RXTour tour = startedTour(true);
        List<String> events = new ArrayList<>();
        onFx(() -> {
            tour.addEventFilter(RXTourEvent.ANY, event -> events.add(event.getEventType().getName()
                    + (event.getReason() == null ? "" : " " + event.getReason())));
            stage.hide();
            assertEquals(List.of("RX_TOUR_ENDED " + EndReason.OWNER_DETACHED), events);
            assertNull(tour.getParent());
            stage = null;
        });
    }

    // ==================== Helpers ====================

    private List<String> firstFrameProblems(RXTour tour, Region view) {
        List<String> problems = new ArrayList<>();
        MorphCard card = card(tour);
        Region slot = (Region) view.getParent();
        // A control laid out for the first time asks for one more pass, which
        // the next pulse runs without changing anything: only the card has to
        // be clean, and the sizes and places below have to be final.
        if (card.isNeedsLayout()) {
            problems.add("the card still needs layout");
        }
        double chrome = card.snappedLeftInset() + card.snappedRightInset() + 2.0 * slot.snappedLeftInset();
        if (Math.abs(slot.getWidth() - (card.getWidth() - card.snappedLeftInset() - card.snappedRightInset()))
                > EPS) {
            problems.add("slot width " + slot.getWidth() + " for card " + card.getWidth());
        }
        if (Math.abs(view.getWidth() - (card.getWidth() - chrome)) > EPS) {
            problems.add("view width " + view.getWidth() + " for card " + card.getWidth());
        }
        if (Math.abs(view.getHeight() - view.prefHeight(view.getWidth())) > EPS) {
            problems.add("view height " + view.getHeight() + ", pref " + view.prefHeight(view.getWidth()));
        }
        if (Math.abs(slot.getHeight() + card.snappedTopInset() + card.snappedBottomInset() - card.getHeight())
                > EPS) {
            problems.add("slot height " + slot.getHeight() + " for card " + card.getHeight());
        }
        Node next = view.lookup(".next-button");
        if (next == null || next.getLayoutBounds().getWidth() <= 0.0 || next.getLayoutX() <= 0.0) {
            problems.add("next button not laid out: " + (next == null ? null : next.getBoundsInParent()));
        }
        Region arrow = arrow(card);
        if (arrow == null) {
            problems.add("no arrow");
        } else {
            Bounds hole = holeOf(tour);
            double arrowCenter = card.getLayoutX() + arrow.getLayoutX() + arrow.getWidth() / 2.0;
            if (Math.abs(arrowCenter - hole.getCenterX()) > 0.5) {
                problems.add("arrow at " + arrowCenter + ", cut-out center " + hole.getCenterX());
            }
            if (arrow.getLayoutY() >= 0.0) {
                problems.add("arrow not above the card: " + arrow.getLayoutY());
            }
        }
        return problems;
    }

    // Starts a three-step tour at a button in the upper middle of the window
    // and waits for the pulse that shows the first step.
    private RXTour startedTour(boolean animated, Node... content) throws Exception {
        AtomicReference<RXTour> tourRef = new AtomicReference<>();
        onFx(() -> {
            RXTour tour = tourWithThreeSteps(false);
            if (content.length > 0) {
                tour.getSteps().get(0).setContent(content[0]);
            }
            tour.setAnimated(animated);
            tour.start(page);
            tourRef.set(tour);
        });
        RXTour tour = tourRef.get();
        waitUntil(() -> shownView(tour) != null);
        return tour;
    }

    private RXTour tourWithThreeSteps(boolean atlantafx) {
        Button first = button("First", 300.0, 120.0, atlantafx);
        Button second = button("Second", 80.0, 300.0, atlantafx);
        Button third = button("Third", 500.0, 400.0, atlantafx);
        return new RXTour(
                new RXTourStep(first, "First", "Short."),
                new RXTourStep(second, "Second", "The second button."),
                new RXTourStep(third, "Third", "The third button."));
    }

    // Runs the change and waits for the pulse after it, in which the card is
    // shown at its new place.
    private void showAndWait(Runnable change) throws Exception {
        AtomicBoolean shown = new AtomicBoolean();
        onFx(() -> {
            change.run();
            stage.getScene().addPostLayoutPulseListener(new Runnable() {
                @Override
                public void run() {
                    shown.set(true);
                    stage.getScene().removePostLayoutPulseListener(this);
                }
            });
            Platform.requestNextPulse();
        });
        waitUntil(shown::get);
    }

    // Hide the AtlantaFX window before switching back: while it still shows,
    // the bridge's rules look up AtlantaFX colors that Modena does not define.
    private void closeWindowAndRestoreModena() throws InterruptedException {
        onFx(() -> {
            if (stage != null) {
                stage.hide();
                stage = null;
            }
            Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA);
        });
    }

    private void waitForOpened(RXTour tour) throws Exception {
        waitUntil(() -> timeline(card(tour)) == null && card(tour).getOpacity() == 1.0);
    }

    private Button button(String text, double x, double y) {
        return button(text, x, y, false);
    }

    private Button button(String text, double x, double y, boolean atlantafx) {
        if (stage == null) {
            page = new Pane();
            pane = new RXOverlayPane(page);
            stage = new Stage();
            stage.setScene(new Scene(pane, 800.0, 600.0));
            if (atlantafx) {
                RXAtlantaFXThemeBridge.install(stage.getScene());
            }
            stage.show();
        }
        Button button = new Button(text);
        button.relocate(x, y);
        page.getChildren().add(button);
        page.applyCss();
        page.layout();
        return button;
    }

    // What the mouse would reach at a scene point, by the rules of JavaFX's
    // picking: invisible, disabled and mouse-transparent nodes are skipped,
    // children are tried from the top-most, and a node takes the point when
    // Node.contains says so, which follows pickOnBounds and the shape.
    private Node pick(Point2D scenePoint) {
        return pick(stage.getScene().getRoot(), scenePoint);
    }

    private static Node pick(Node node, Point2D scenePoint) {
        if (!node.isVisible() || node.isDisabled() || node.isMouseTransparent()) {
            return null;
        }
        Point2D local = node.sceneToLocal(scenePoint);
        if (node.getClip() != null && !node.getClip().contains(node.getClip().parentToLocal(local))) {
            return null;
        }
        if (node instanceof Parent parent) {
            List<Node> children = new ArrayList<>(parent.getChildrenUnmodifiable());
            // Drawn last, picked first: a lower view order is drawn later.
            children.sort(Comparator.comparingDouble(Node::getViewOrder).reversed());
            for (int i = children.size() - 1; i >= 0; i--) {
                Node hit = pick(children.get(i), scenePoint);
                if (hit != null) {
                    return hit;
                }
            }
        }
        return node.contains(local) ? node : null;
    }

    private static boolean isInside(Node node, Node ancestor) {
        for (Node n = node; n != null; n = n.getParent()) {
            if (n == ancestor) {
                return true;
            }
        }
        return false;
    }

    private static void click(Node node) {
        Bounds b = node.localToScene(node.getLayoutBounds());
        Event.fireEvent(node, new MouseEvent(MouseEvent.MOUSE_CLICKED, b.getMinX() + 1.0, b.getMinY() + 1.0,
                b.getMinX() + 1.0, b.getMinY() + 1.0, MouseButton.PRIMARY, 1, false, false, false, false,
                true, false, false, false, false, true, null));
    }

    private static MorphCard card(RXTour tour) {
        for (Node child : tour.getChildrenUnmodifiable()) {
            if (child instanceof MorphCard card) {
                return card;
            }
        }
        return null;
    }

    private static Region arrow(MorphCard card) {
        for (Node child : card.getChildrenUnmodifiable()) {
            if (child.getStyleClass().contains("arrow")) {
                return (Region) child;
            }
        }
        return null;
    }

    // The view the card shows: the one in a wrapper that takes the mouse.
    private static Node shownView(RXTour tour) {
        MorphCard card = tour == null ? null : card(tour);
        if (card == null) {
            return null;
        }
        for (Node slot : card.lookupAll(".content-wrapper")) {
            if (!slot.isMouseTransparent() && !((Parent) slot).getChildrenUnmodifiable().isEmpty()) {
                return ((Parent) slot).getChildrenUnmodifiable().get(0);
            }
        }
        return null;
    }

    private static void assertMiddle(ScrollPane pane, Node target) {
        Bounds viewport = pane.localToScene(pane.getLayoutBounds());
        Bounds bounds = target.localToScene(target.getLayoutBounds());
        assertEquals(viewport.getCenterY(), bounds.getCenterY(), 2.0, "in the middle of " + pane);
    }

    // The shield covers exactly the cut-out.
    private static Bounds holeOf(RXTour tour) {
        return tour.lookup(".shield").getBoundsInParent();
    }

    private static boolean has(Node node, String pseudoClass) {
        return node.getPseudoClassStates().contains(PseudoClass.getPseudoClass(pseudoClass));
    }

    private static Timeline timeline(MorphCard card) {
        return (Timeline) field(card, "timeline");
    }

    private static Rectangle2D linked(MorphCard card) {
        return (Rectangle2D) field(card, "linked");
    }

    private static Object field(MorphCard card, String name) {
        try {
            Field field = MorphCard.class.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(card);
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

    private static List<String> unresolved(List<String> messages) {
        return messages.stream()
                .filter(m -> m.contains("Could not resolve") || m.contains("while converting value for")
                        || m.contains("while resolving lookups for"))
                .filter(m -> m.contains("rx-") || m.contains("rx-controls.css"))
                .toList();
    }

    private static List<String> captureCssMessages(Runnable fxBody) throws InterruptedException {
        List<String> messages = new CopyOnWriteArrayList<>();
        Handler handler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                if (record != null && record.getMessage() != null) {
                    messages.add(record.getMessage());
                }
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        handler.setLevel(Level.ALL);
        Logger root = Logger.getLogger("");
        root.addHandler(handler);
        try {
            onFx(fxBody);
        } finally {
            root.removeHandler(handler);
        }
        return messages;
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
