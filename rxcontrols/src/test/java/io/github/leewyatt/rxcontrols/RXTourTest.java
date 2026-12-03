package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXTour.EndReason;
import io.github.leewyatt.rxcontrols.event.RXTourEvent;
import io.github.leewyatt.rxcontrols.internal.TourAccess;
import io.github.leewyatt.rxcontrols.internal.TourLayer;
import javafx.application.Platform;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.collections.SetChangeListener;
import javafx.css.CssMetaData;
import javafx.css.PseudoClass;
import javafx.css.Styleable;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link RXTour} as a control: its defaults and lenient values, the
 * CSS metadata, FXML, the checks of {@code start}, the step methods, the end
 * and its reasons, one tour per pane, a restart while the tour fades out,
 * changes of the step list while it runs, the order of the events, vetoed
 * requests (also from a parent of the tour), and handlers that call the tour
 * back or throw.
 */
public class RXTourTest {

    private static final PseudoClass TOUR_TARGET = PseudoClass.getPseudoClass("tour-target");

    private Stage stage;
    private RXOverlayPane pane;
    private Button first;
    private Button second;
    private Button third;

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

    // ==================== Defaults ====================

    @Test
    public void defaultsAndLenientValues() throws Exception {
        onFx(() -> {
            RXTour tour = new RXTour();
            assertTrue(tour.getStyleClass().contains("rx-tour"));
            assertFalse(tour.isFocusTraversable());
            assertFalse(tour.isPickOnBounds(), "the cut-out lets the mouse through to the target");
            assertFalse(tour.isShowing());
            assertEquals(-1, tour.getCurrentIndex());
            assertNull(tour.getCurrentStep());
            assertTrue(tour.isTargetInteractive());
            assertTrue(tour.isCloseOnEscape());
            assertFalse(tour.isCloseOnBackdropClick());
            assertTrue(tour.isKeyboardNavigation());
            assertTrue(tour.isScrollIntoView());
            assertEquals(RXPlacement.BOTTOM, tour.getPlacement());
            assertSame(RXTour.DEFAULT_PLACEMENT, tour.getPlacement());
            assertTrue(tour.isCloseButtonVisible());
            assertTrue(tour.isIndicatorsVisible());
            assertTrue(tour.isBackdropVisible());
            assertTrue(tour.isAnimated());
            assertTrue(tour.isArrowVisible());
            assertEquals(6.0, tour.getSpotlightPadding());
            assertEquals(2.0, tour.getSpotlightRadius());
            assertEquals("Previous", tour.getPreviousButtonText());
            assertEquals("Next", tour.getNextButtonText());
            assertEquals("Finish", tour.getFinishButtonText());
            assertEquals("Close", tour.getCloseButtonText());

            tour.setPlacement(null);
            tour.setNextButtonText(null);
            tour.setSpotlightPadding(-4.0);
            tour.setSpotlightRadius(-1.0);
            assertNull(tour.getPlacement(), "kept as given; the skin falls back");
            assertNull(tour.getNextButtonText());
            assertEquals(-4.0, tour.getSpotlightPadding(), "clamped where it is drawn, not here");

            RXTourStep step = new RXTourStep();
            assertNull(step.getTarget());
            assertNull(step.getTitle());
            assertNull(step.getDescription());
            assertNull(step.getContent());
            assertNull(step.getPlacement());
            assertNull(step.getAdvanceOn());
            assertNull(step.getUserData());
        });
    }

    @Test
    public void fiveStyleablePropertiesThatCssLeavesAloneWhileBound() throws Exception {
        onFx(() -> {
            List<String> names = new ArrayList<>();
            for (CssMetaData<? extends Styleable, ?> meta : RXTour.getClassCssMetaData()) {
                names.add(meta.getProperty());
            }
            for (String name : List.of("-rx-backdrop-visible", "-rx-animated", "-rx-arrow-visible",
                    "-rx-spotlight-padding", "-rx-spotlight-radius")) {
                assertTrue(names.contains(name), name + " in " + names);
            }
            RXTour tour = new RXTour();
            assertTrue(tour.getCssMetaData().containsAll(RXTour.getClassCssMetaData()));
            tour.backdropVisibleProperty().bind(new SimpleBooleanProperty(true));
            tour.spotlightRadiusProperty().bind(new SimpleDoubleProperty(4.0));
            for (CssMetaData<? extends Styleable, ?> meta : RXTour.getClassCssMetaData()) {
                @SuppressWarnings("unchecked")
                CssMetaData<RXTour, ?> own = (CssMetaData<RXTour, ?>) meta;
                if (meta.getProperty().equals("-rx-backdrop-visible") || meta.getProperty().equals("-rx-spotlight-radius")) {
                    assertFalse(own.isSettable(tour), meta.getProperty() + " is bound");
                } else if (meta.getProperty().startsWith("-rx-")) {
                    assertTrue(own.isSettable(tour), meta.getProperty());
                }
            }
        });
    }

    @Test
    public void stepsCanBeListedInFxml() throws Exception {
        onFx(() -> {
            String fxml = "<?import io.github.leewyatt.rxcontrols.*?>\n"
                    + "<?import javafx.scene.control.*?>\n"
                    + "<RXTour xmlns:fx=\"http://javafx.com/fxml\">\n"
                    + "  <RXTourStep title=\"One\" description=\"First\"/>\n"
                    + "  <RXTourStep title=\"Two\" description=\"Second\"/>\n"
                    + "</RXTour>\n";
            RXTour tour;
            try {
                tour = new FXMLLoader().load(new ByteArrayInputStream(fxml.getBytes(StandardCharsets.UTF_8)));
            } catch (Exception e) {
                throw new AssertionError(e);
            }
            assertEquals(2, tour.getSteps().size());
            assertEquals("Two", tour.getSteps().get(1).getTitle());
        });
    }

    // ==================== Start ====================

    @Test
    public void startChecksItsArgumentsBeforeChangingAnything() throws Exception {
        onFx(() -> {
            RXTour tour = threeSteps();
            assertThrows(NullPointerException.class, () -> tour.start(null));
            assertThrows(IllegalStateException.class, () -> new RXTour().start(first), "no steps");
            assertThrows(IndexOutOfBoundsException.class, () -> tour.start(first, 3));
            assertThrows(IndexOutOfBoundsException.class, () -> tour.start(first, -1));
            assertThrows(IllegalStateException.class, () -> tour.start(new Button("off scene")));
            Button outside = new Button("no pane");
            new Scene(new StackPane(outside));
            IllegalStateException noPane = assertThrows(IllegalStateException.class, () -> tour.start(outside));
            assertTrue(noPane.getMessage().contains("RXOverlayPane"), noPane.getMessage());
            assertFalse(tour.isShowing());
            assertEquals(-1, tour.getCurrentIndex());
            assertNull(tour.getParent(), "not put anywhere");
            assertEquals(List.of("VBox"), kinds(pane), "no tour layer for a failed start");
        });
    }

    @Test
    public void startPutsTheTourIntoTheTourLayerAndShowsTheGivenStep() throws Exception {
        onFx(() -> {
            RXTour tour = threeSteps();
            List<String> events = record(tour);
            tour.start(first, 1);
            assertTrue(tour.isShowing());
            assertEquals(1, tour.getCurrentIndex());
            assertSame(tour.getSteps().get(1), tour.getCurrentStep());
            assertTrue(tour.getParent() instanceof TourLayer);
            assertSame(pane, tour.getParent().getParent());
            assertFalse(tour.isManaged());
            assertTrue(tour.getSkin() != null, "the skin exists once start returns");
            assertEquals(List.of("STARTED -1>1", "STEP_SHOWN -1>1"), events);

            tour.start(first, 2);
            assertEquals(1, tour.getCurrentIndex(), "a running tour does not start again");
            assertEquals(2, events.size());
        });
    }

    // ==================== Steps ====================

    @Test
    public void theStepMethodsFireNoRequests() throws Exception {
        onFx(() -> {
            RXTour tour = threeSteps();
            tour.setAnimated(false);
            List<String> events = record(tour);
            tour.next();
            tour.previous();
            tour.goTo(1);
            tour.end();
            assertTrue(events.isEmpty(), "nothing while the tour does not run: " + events);
            tour.goTo(7);

            tour.start(first);
            events.clear();
            tour.previous();
            assertEquals(0, tour.getCurrentIndex(), "nothing before the first step");
            tour.next();
            tour.goTo(2);
            tour.goTo(2);
            tour.previous();
            assertThrows(IndexOutOfBoundsException.class, () -> tour.goTo(3));
            assertEquals(List.of("STEP_SHOWN 0>1", "STEP_SHOWN 1>2", "STEP_SHOWN 2>1"), events);
            tour.next();
            tour.next();
            assertEquals(List.of("STEP_SHOWN 0>1", "STEP_SHOWN 1>2", "STEP_SHOWN 2>1", "STEP_SHOWN 1>2",
                    "ENDED 2>-1 FINISHED"), events, "next on the last step finishes without a request");
            assertFalse(tour.isShowing());
            assertNull(tour.getParent(), "taken out of the pane");

            tour.start(first);
            events.clear();
            tour.end();
            assertEquals(List.of("ENDED 0>-1 PROGRAMMATIC"), events);
        });
    }

    @Test
    public void userRequestsCanBeVetoedAlsoFromAParent() throws Exception {
        onFx(() -> {
            RXTour tour = threeSteps();
            tour.setAnimated(false);
            List<String> events = record(tour);
            tour.start(first);
            events.clear();

            tour.setOnStepChangeRequest(event -> event.consume());
            TourAccess.requestStep(tour, 1);
            assertEquals(0, tour.getCurrentIndex(), "vetoed on the tour");
            tour.setOnStepChangeRequest(null);

            pane.addEventHandler(RXTourEvent.END_REQUEST, event -> event.consume());
            TourAccess.requestEnd(tour, EndReason.CLOSE_BUTTON);
            assertTrue(tour.isShowing(), "vetoed on the pane, which gets a copy");

            TourAccess.requestStep(tour, 2);
            assertEquals(2, tour.getCurrentIndex());
            assertEquals(List.of("STEP_CHANGE_REQUEST 0>1", "END_REQUEST 0>-1 CLOSE_BUTTON",
                    "STEP_CHANGE_REQUEST 0>2", "STEP_SHOWN 0>2"), events);
        });
    }

    @Test
    public void eachUserEndRequestCarriesItsReason() throws Exception {
        onFx(() -> {
            for (EndReason reason : List.of(EndReason.FINISHED, EndReason.CLOSE_BUTTON, EndReason.ESCAPE,
                    EndReason.BACKDROP)) {
                RXTour tour = threeSteps();
                tour.setAnimated(false);
                List<String> events = record(tour);
                tour.start(first, 2);
                events.clear();
                TourAccess.requestEnd(tour, reason);
                assertEquals(List.of("END_REQUEST 2>-1 " + reason, "ENDED 2>-1 " + reason), events);
            }
        });
    }

    // ==================== End ====================

    @Test
    public void theEndWaitsForTheExitAnimationAndCountsOnce() throws Exception {
        onFx(() -> {
            RXTour tour = threeSteps();
            List<String> events = record(tour);
            AtomicReference<Runnable> exit = new AtomicReference<>();
            tour.start(first);
            // Stands in for the skin, which plays the fade-out.
            TourAccess.setExitAnimator(tour, (animated, done) -> exit.set(done));
            events.clear();
            tour.end();
            assertFalse(tour.isShowing(), "not showing while it fades out");
            assertEquals(-1, tour.getCurrentIndex());
            assertTrue(tour.getParent() instanceof TourLayer, "still in the pane");
            assertTrue(events.isEmpty());
            tour.end();
            tour.next();
            assertTrue(events.isEmpty(), "nothing to end while it fades out");

            exit.get().run();
            assertNull(tour.getParent());
            assertEquals(List.of("ENDED 0>-1 PROGRAMMATIC"), events);
            exit.get().run();
            assertEquals(1, events.size(), "a second report does nothing");
        });
    }

    @Test
    public void startingWhileFadingOutEndsTheFadeFirst() throws Exception {
        onFx(() -> {
            RXTour tour = threeSteps();
            List<String> events = record(tour);
            List<Boolean> exits = new ArrayList<>();
            tour.start(first);
            TourAccess.setExitAnimator(tour, (animated, done) -> {
                exits.add(animated);
                if (!animated) {
                    done.run();
                }
            });
            tour.end();
            events.clear();
            tour.start(second, 1);
            assertEquals(List.of(true, false), exits, "the fade is cut short");
            assertEquals(List.of("ENDED 0>-1 PROGRAMMATIC", "STARTED -1>1", "STEP_SHOWN -1>1"), events);
            assertTrue(tour.isShowing());
            assertTrue(tour.getParent() instanceof TourLayer);

            // Without an animator, an exit is over at once.
            TourAccess.setExitAnimator(tour, null);
            events.clear();
            tour.end();
            assertEquals(List.of("ENDED 1>-1 PROGRAMMATIC"), events);
        });
    }

    @Test
    public void aPaneRunsOneTourAndAnotherStartEndsTheFirstAtOnce() throws Exception {
        onFx(() -> {
            RXTour one = threeSteps();
            RXTour two = threeSteps();
            List<String> events = new ArrayList<>();
            record(one, "one ", events);
            record(two, "two ", events);
            List<Boolean> exits = new ArrayList<>();
            one.start(first);
            TourAccess.setExitAnimator(one, (animated, done) -> {
                exits.add(animated);
                done.run();
            });
            events.clear();
            two.start(second);
            assertEquals(List.of(false), exits, "no fade-out for the replaced tour");
            assertEquals(List.of("one ENDED 0>-1 PROGRAMMATIC", "two STARTED -1>0", "two STEP_SHOWN -1>0"), events);
            assertFalse(one.isShowing());
            assertNull(one.getParent());
            TourLayer layer = (TourLayer) two.getParent();
            assertEquals(1, layer.getChildrenUnmodifiable().size());

            // A tour still fading out in the pane is cut short as well.
            two.setAnimated(true);
            AtomicReference<Runnable> fading = new AtomicReference<>();
            TourAccess.setExitAnimator(two, (animated, done) -> {
                if (animated) {
                    fading.set(done);
                } else {
                    done.run();
                }
            });
            two.end();
            assertSame(layer, two.getParent(), "fading out");
            events.clear();
            one.start(first);
            assertNull(two.getParent());
            assertEquals(List.of("two ENDED 0>-1 PROGRAMMATIC", "one STARTED -1>0", "one STEP_SHOWN -1>0"), events);
        });
    }

    @Test
    public void detachingEndsAtOnceWithoutARequest() throws Exception {
        onFx(() -> {
            RXTour tour = threeSteps();
            List<String> events = record(tour);
            tour.start(first, 1);
            events.clear();
            TourAccess.endDetached(tour);
            assertEquals(List.of("ENDED 1>-1 OWNER_DETACHED"), events);
            assertNull(tour.getParent());
        });
    }

    // ==================== Step list ====================

    @Test
    public void aListChangeKeepsTheCurrentStepOrShowsTheOneNowAtItsIndex() throws Exception {
        onFx(() -> {
            RXTour tour = threeSteps();
            tour.setAnimated(false);
            List<String> events = record(tour);
            tour.start(first, 1);
            RXTourStep current = tour.getCurrentStep();
            events.clear();

            tour.getSteps().add(0, new RXTourStep(null, "Zero", null));
            assertEquals(2, tour.getCurrentIndex(), "follows its step");
            assertSame(current, tour.getCurrentStep());
            assertTrue(events.isEmpty(), "no STEP_SHOWN for a step that stays: " + events);

            RXTourStep after = tour.getSteps().get(3);
            tour.getSteps().remove(current);
            assertEquals(2, tour.getCurrentIndex(), "the step now at its index");
            assertSame(after, tour.getCurrentStep());
            assertEquals(List.of("STEP_SHOWN 2>2"), events);

            events.clear();
            tour.getSteps().remove(after);
            assertEquals(1, tour.getCurrentIndex(), "the last step when the index is past the end");
            assertEquals(List.of("STEP_SHOWN 2>1"), events);

            events.clear();
            tour.getSteps().clear();
            assertFalse(tour.isShowing());
            assertEquals(List.of("ENDED 1>-1 PROGRAMMATIC"), events);
        });
    }

    @Test
    public void aNullStepIsAnEmptyStep() throws Exception {
        onFx(() -> {
            RXTour tour = threeSteps();
            tour.getSteps().set(1, null);
            List<String> events = record(tour);
            tour.start(first);
            tour.next();
            assertEquals(1, tour.getCurrentIndex());
            assertNull(tour.getCurrentStep());
            tour.getSteps().add(0, new RXTourStep());
            assertEquals(2, tour.getCurrentIndex(), "a null step stays current too");
            assertEquals(List.of("STARTED -1>0", "STEP_SHOWN -1>0", "STEP_SHOWN 0>1"), events);
        });
    }

    // ==================== Re-entrance ====================

    @Test
    public void aHandlerThatMovesTheTourWinsOverTheFlowThatCalledIt() throws Exception {
        onFx(() -> {
            RXTour tour = threeSteps();
            tour.setAnimated(false);
            List<String> events = record(tour);

            // STEP_SHOWN of the first step goes to step 2.
            tour.setOnStepShown(event -> {
                if (event.getToIndex() == 0) {
                    tour.goTo(2);
                }
            });
            tour.start(first);
            assertEquals(2, tour.getCurrentIndex());
            assertEquals(List.of("STARTED -1>0", "STEP_SHOWN -1>0", "STEP_SHOWN 0>2"), events);
            tour.setOnStepShown(null);
            tour.end();

            // STARTED that ends the tour: no STEP_SHOWN after it.
            events.clear();
            tour.setOnStarted(event -> tour.end());
            tour.start(first);
            assertEquals(List.of("STARTED -1>0", "ENDED 0>-1 PROGRAMMATIC"), events);
            tour.setOnStarted(null);

            // A request whose handler moves the tour itself is void.
            tour.start(first);
            events.clear();
            tour.setOnStepChangeRequest(event -> tour.next());
            TourAccess.requestStep(tour, 1);
            assertEquals(1, tour.getCurrentIndex(), "not moved twice");
            assertEquals(List.of("STEP_CHANGE_REQUEST 0>1", "STEP_SHOWN 0>1"), events);
            tour.setOnStepChangeRequest(null);

            // An end request whose handler goes to another step is void.
            events.clear();
            tour.setOnEndRequest(event -> tour.goTo(2));
            TourAccess.requestEnd(tour, EndReason.ESCAPE);
            assertTrue(tour.isShowing());
            assertEquals(2, tour.getCurrentIndex());
            tour.setOnEndRequest(null);

            // A request whose handler changes the steps is void.
            events.clear();
            tour.setOnStepChangeRequest(event -> tour.getSteps().add(new RXTourStep()));
            TourAccess.requestStep(tour, 1);
            assertEquals(2, tour.getCurrentIndex());
            tour.setOnStepChangeRequest(null);
        });
    }

    @Test
    public void anEndedHandlerCanStartATourAgain() throws Exception {
        onFx(() -> {
            RXTour tour = threeSteps();
            RXTour next = threeSteps();
            tour.setAnimated(false);
            tour.setOnEnded(event -> next.start(first));
            tour.start(first);
            tour.end();
            assertFalse(tour.isShowing());
            assertTrue(next.isShowing());
            assertNull(tour.getParent());
            assertEquals(1, ((TourLayer) next.getParent()).getChildrenUnmodifiable().size());
        });
    }

    @Test
    public void aThrowingHandlerLeavesAConsistentTour() throws Exception {
        onFx(() -> {
            RXTour tour = threeSteps();
            tour.setAnimated(false);
            tour.setOnStepShown(event -> {
                throw new IllegalStateException("boom");
            });
            assertThrows(IllegalStateException.class, () -> tour.start(first));
            assertTrue(tour.isShowing());
            assertEquals(0, tour.getCurrentIndex());
            assertSame(tour.getSteps().get(0), tour.getCurrentStep());
            assertThrows(IllegalStateException.class, () -> tour.next());
            assertEquals(1, tour.getCurrentIndex());
            tour.setOnStepShown(null);

            tour.setOnStepChangeRequest(event -> {
                throw new IllegalStateException("veto by accident");
            });
            assertThrows(IllegalStateException.class, () -> TourAccess.requestStep(tour, 2));
            assertEquals(1, tour.getCurrentIndex(), "nothing changed");

            tour.setOnEnded(event -> {
                throw new IllegalStateException("late");
            });
            assertThrows(IllegalStateException.class, tour::end);
            assertFalse(tour.isShowing());
            assertEquals(-1, tour.getCurrentIndex());
            assertNull(tour.getParent());
        });
    }

    // ==================== Helpers ====================

    private RXTour threeSteps() {
        if (stage == null) {
            first = new Button("First");
            second = new Button("Second");
            third = new Button("Third");
            pane = new RXOverlayPane(new VBox(8.0, first, second, third));
            stage = new Stage();
            stage.setScene(new Scene(pane, 640.0, 480.0));
            stage.show();
        }
        return new RXTour(
                new RXTourStep(first, "One", "The first button."),
                new RXTourStep(second, "Two", "The second button."),
                new RXTourStep(third, "Three", "The third button."));
    }

    private static List<String> record(RXTour tour) {
        List<String> events = new ArrayList<>();
        record(tour, "", events);
        return events;
    }

    // ==================== Target pseudo-class ====================

    // A handler of STEP_SHOWN finds the new target marked already, and the old
    // one cleared.
    @Test
    public void theTargetOfTheCurrentStepHasTheTourTargetPseudoClass() throws Exception {
        onFx(() -> {
            RXTour tour = threeSteps();
            tour.setAnimated(false);
            List<String> seen = new ArrayList<>();
            tour.addEventHandler(RXTourEvent.STEP_SHOWN, event -> seen.add(marks()));
            tour.start(first);
            assertEquals("first", marks());
            tour.next();
            assertEquals("second", marks());
            tour.goTo(2);
            assertEquals("third", marks());
            tour.previous();
            assertEquals("second", marks());
            assertEquals(List.of("first", "second", "third", "second"), seen);

            tour.end();
            assertEquals("", marks(), "gone with the end");
            tour.start(first, 2);
            assertEquals("third", marks(), "back with a new start");
        });
    }

    @Test
    public void aSharedTargetKeepsTheMarkAndAStepWithoutATargetHasNone() throws Exception {
        onFx(() -> {
            RXTour tour = threeSteps();
            tour.setAnimated(false);
            tour.getSteps().get(1).setTarget(first);
            tour.getSteps().set(2, new RXTourStep(null, "Nowhere", null));
            tour.getSteps().add(null);
            int[] removals = new int[1];
            first.getPseudoClassStates().addListener((SetChangeListener<PseudoClass>) change -> {
                if (change.wasRemoved() && change.getElementRemoved() == TOUR_TARGET) {
                    removals[0]++;
                }
            });
            tour.start(first);
            tour.next();
            assertEquals("first", marks());
            assertEquals(0, removals[0], "not taken off and put back between two steps on one target");
            tour.next();
            assertEquals("", marks(), "a step without a target");
            tour.next();
            assertEquals("", marks(), "an empty step");
        });
    }

    @Test
    public void aTargetSetOnTheCurrentStepTakesTheMark() throws Exception {
        onFx(() -> {
            RXTour tour = threeSteps();
            tour.setAnimated(false);
            tour.start(first);
            RXTourStep current = tour.getCurrentStep();
            current.setTarget(null);
            assertEquals("", marks());
            current.setTarget(second);
            assertEquals("second", marks());
            tour.getSteps().get(2).setTarget(first);
            assertEquals("second", marks(), "another step's target changes nothing");

            tour.goTo(2);
            assertEquals("first", marks());
            current.setTarget(third);
            assertEquals("first", marks(), "a step that is no longer current changes nothing");
        });
    }

    @Test
    public void aVetoedRequestKeepsTheMarkAndTheEndTakesItBeforeTheFadeOut() throws Exception {
        onFx(() -> {
            RXTour tour = threeSteps();
            tour.start(first);
            AtomicReference<Runnable> exit = new AtomicReference<>();
            // Stands in for the skin, which plays the fade-out.
            TourAccess.setExitAnimator(tour, (animated, done) -> exit.set(done));
            tour.setOnStepChangeRequest(event -> event.consume());
            tour.setOnEndRequest(event -> event.consume());
            TourAccess.requestStep(tour, 1);
            TourAccess.requestEnd(tour, EndReason.CLOSE_BUTTON);
            assertEquals("first", marks(), "vetoed requests change nothing");

            tour.end();
            assertTrue(tour.getParent() instanceof TourLayer, "fading out");
            assertEquals("", marks(), "gone as the end starts");
            exit.get().run();

            tour.setAnimated(false);
            tour.start(first, 1);
            TourAccess.endDetached(tour);
            assertEquals("", marks(), "gone when the pane leaves its window");
        });
    }

    @Test
    public void theMarkFollowsChangesOfTheStepListAndAnotherTourInThePane() throws Exception {
        onFx(() -> {
            RXTour tour = threeSteps();
            tour.setAnimated(false);
            tour.start(first, 1);
            tour.getSteps().remove(1);
            assertEquals("third", marks(), "the step now at its index");
            tour.getSteps().clear();
            assertEquals("", marks(), "no steps left");

            RXTour one = threeSteps();
            RXTour two = threeSteps();
            one.start(first, 1);
            two.start(first, 2);
            assertEquals("third", marks(), "the second tour's target only");
            one.start(first, 2);
            assertEquals("third", marks(), "kept where both tours point at the same node");
        });
    }

    // The buttons that have :tour-target, by name.
    private String marks() {
        List<String> names = new ArrayList<>();
        for (Button button : List.of(first, second, third)) {
            if (button.getPseudoClassStates().contains(TOUR_TARGET)) {
                names.add(button.getText().toLowerCase(Locale.ROOT));
            }
        }
        return String.join(" ", names);
    }

    // A filter: it logs each event before the handlers that may fire others.
    private static void record(RXTour tour, String prefix, List<String> events) {
        tour.addEventFilter(RXTourEvent.ANY, event -> events.add(prefix + event.getEventType().getName()
                .substring("RX_TOUR_".length()) + " " + event.getFromIndex() + ">" + event.getToIndex()
                + (event.getReason() == null ? "" : " " + event.getReason())));
    }

    private static List<String> kinds(RXOverlayPane pane) {
        return pane.getChildrenUnmodifiable().stream().map(child -> child.getClass().getSimpleName()).toList();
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
