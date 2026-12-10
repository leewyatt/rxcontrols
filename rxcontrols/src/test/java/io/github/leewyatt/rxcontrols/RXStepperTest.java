package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.animation.page.AnimSlide;
import io.github.leewyatt.rxcontrols.event.RXStepperEvent;
import io.github.leewyatt.rxcontrols.internal.StepperAccess;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationOutcome;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.css.CssMetaData;
import javafx.css.PseudoClass;
import javafx.css.Styleable;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Orientation;
import javafx.scene.AccessibleRole;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static io.github.leewyatt.rxcontrols.RXStepTest.fx;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link RXStepper} without validation: defaults, CSS metadata and
 * pseudo-classes, FXML, the navigation methods on steps that always pass,
 * {@code linear = false}, the empty list, how the current step follows
 * changes of the step list, and the finished state and its event.
 */
public class RXStepperTest {

    private static final PseudoClass HORIZONTAL = PseudoClass.getPseudoClass("horizontal");
    private static final PseudoClass VERTICAL = PseudoClass.getPseudoClass("vertical");
    private static final PseudoClass LABEL_END = PseudoClass.getPseudoClass("label-end");
    private static final PseudoClass LABEL_BOTTOM = PseudoClass.getPseudoClass("label-bottom");

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    // ==================== Defaults ====================

    @Test
    public void defaults() throws Exception {
        fx(() -> {
            RXStepper stepper = new RXStepper();
            assertTrue(stepper.getStyleClass().contains("rx-stepper"));
            assertEquals(AccessibleRole.TAB_PANE, stepper.getAccessibleRole());
            assertTrue(stepper.isFocusTraversable());
            assertTrue(stepper.getSteps().isEmpty());
            assertEquals(-1, stepper.getCurrentIndex());
            assertNull(stepper.getCurrentStep());
            assertFalse(stepper.isFinished());
            assertFalse(stepper.isValidating());
            assertTrue(stepper.isLinear());
            assertEquals(Orientation.HORIZONTAL, stepper.getOrientation());
            assertEquals(RXStepper.LabelPlacement.END, stepper.getLabelPlacement());
            assertInstanceOf(AnimSlide.class, stepper.getContentAnimation());
            assertNotSame(stepper.getContentAnimation(), new RXStepper().getContentAnimation(),
                    "each stepper has its own animation");
            assertTrue(stepper.isAnimated());
            assertEquals(Duration.millis(250.0), stepper.getAnimationDuration());
            assertFalse(stepper.isPreserveContent());
            assertNull(stepper.getOnFinished());
            assertTrue(stepper.getPseudoClassStates().contains(HORIZONTAL));
            assertTrue(stepper.getPseudoClassStates().contains(LABEL_END));
            assertFalse(stepper.getPseudoClassStates().contains(VERTICAL));
            assertFalse(stepper.getPseudoClassStates().contains(LABEL_BOTTOM));
        });
    }

    @Test
    public void constructorWithStepsMakesTheFirstOneCurrent() throws Exception {
        fx(() -> {
            RXStep one = new RXStep("One");
            RXStep two = new RXStep("Two");
            RXStepper stepper = new RXStepper(one, two);
            assertEquals(List.of(one, two), stepper.getSteps());
            assertEquals(0, stepper.getCurrentIndex());
            assertSame(one, stepper.getCurrentStep());
            assertTrue(one.visited.get());
            assertFalse(two.visited.get());
            assertThrows(NullPointerException.class, () -> new RXStepper(one, null));
        });
    }

    @Test
    public void pseudoClassesFollowOrientationAndLabelPlacement() throws Exception {
        fx(() -> {
            RXStepper stepper = new RXStepper();
            stepper.setOrientation(Orientation.VERTICAL);
            stepper.setLabelPlacement(RXStepper.LabelPlacement.BOTTOM);
            assertTrue(stepper.getPseudoClassStates().contains(VERTICAL));
            assertFalse(stepper.getPseudoClassStates().contains(HORIZONTAL));
            assertTrue(stepper.getPseudoClassStates().contains(LABEL_BOTTOM));
            assertFalse(stepper.getPseudoClassStates().contains(LABEL_END));

            stepper.setOrientation(null);
            stepper.setLabelPlacement(null);
            assertNull(stepper.getOrientation(), "null is kept; it renders as the default");
            assertTrue(stepper.getPseudoClassStates().contains(HORIZONTAL));
            assertFalse(stepper.getPseudoClassStates().contains(VERTICAL));
            assertTrue(stepper.getPseudoClassStates().contains(LABEL_END));
            assertFalse(stepper.getPseudoClassStates().contains(LABEL_BOTTOM));
        });
    }

    // ==================== CSS ====================

    @Test
    public void cssMetaDataListsTheStyleablePropertiesAndHonorsBindings() throws Exception {
        fx(() -> {
            RXStepper stepper = new RXStepper();
            List<String> own = List.of("-fx-orientation", "-rx-label-placement", "-fx-animated",
                    "-rx-animation-duration");
            Set<String> names = new HashSet<>();
            for (CssMetaData<? extends Styleable, ?> meta : RXStepper.getClassCssMetaData()) {
                names.add(meta.getProperty());
            }
            assertTrue(names.containsAll(own), names.toString());
            assertTrue(stepper.getCssMetaData().containsAll(RXStepper.getClassCssMetaData()));

            stepper.orientationProperty().bind(new SimpleObjectProperty<>(Orientation.VERTICAL));
            stepper.labelPlacementProperty().bind(new SimpleObjectProperty<>(RXStepper.LabelPlacement.END));
            stepper.animatedProperty().bind(new SimpleBooleanProperty(true));
            stepper.animationDurationProperty().bind(new SimpleObjectProperty<>(Duration.ONE));
            for (CssMetaData<? extends Styleable, ?> meta : RXStepper.getClassCssMetaData()) {
                if (own.contains(meta.getProperty())) {
                    @SuppressWarnings("unchecked")
                    CssMetaData<RXStepper, ?> typed = (CssMetaData<RXStepper, ?>) meta;
                    assertFalse(typed.isSettable(stepper), meta.getProperty() + " is bound");
                }
            }
        });
    }

    @Test
    public void inlineStyleSetsTheStyleableProperties() throws Exception {
        fx(() -> {
            RXStepper stepper = new RXStepper(new RXStep("One"));
            stepper.setStyle("-fx-orientation: vertical; -rx-label-placement: bottom; "
                    + "-fx-animated: false; -rx-animation-duration: 400ms;");
            new Scene(new StackPane(stepper));
            stepper.applyCss();
            assertEquals(Orientation.VERTICAL, stepper.getOrientation());
            assertEquals(RXStepper.LabelPlacement.BOTTOM, stepper.getLabelPlacement());
            assertFalse(stepper.isAnimated());
            assertEquals(Duration.millis(400.0), stepper.getAnimationDuration());
        });
    }

    @Test
    public void stepsCanBeListedInFxml() throws Exception {
        fx(() -> {
            String fxml = "<?import io.github.leewyatt.rxcontrols.*?>\n"
                    + "<?import javafx.scene.control.*?>\n"
                    + "<RXStepper xmlns:fx=\"http://javafx.com/fxml\" orientation=\"VERTICAL\">\n"
                    + "  <RXStep title=\"Account\" description=\"Email and password\">\n"
                    + "    <content><Label text=\"Form\"/></content>\n"
                    + "  </RXStep>\n"
                    + "  <RXStep title=\"Profile\" optional=\"true\" styleClass=\"profile\"/>\n"
                    + "</RXStepper>\n";
            RXStepper stepper;
            try {
                stepper = new FXMLLoader().load(new ByteArrayInputStream(fxml.getBytes(StandardCharsets.UTF_8)));
            } catch (Exception e) {
                throw new AssertionError(e);
            }
            assertEquals(Orientation.VERTICAL, stepper.getOrientation());
            assertEquals(2, stepper.getSteps().size());
            RXStep account = stepper.getSteps().get(0);
            assertEquals("Email and password", account.getDescription());
            assertInstanceOf(Label.class, account.getContent());
            RXStep profile = stepper.getSteps().get(1);
            assertTrue(profile.isOptional());
            assertTrue(profile.getStyleClass().containsAll(List.of("step", "profile")));
            assertSame(account, stepper.getCurrentStep());
        });
    }

    // ==================== Navigation ====================

    @Test
    public void nextAndPreviousMoveOneStep() throws Exception {
        fx(() -> {
            RXStepper stepper = stepper(3);
            stepper.next();
            assertEquals(1, stepper.getCurrentIndex());
            assertSame(stepper.getSteps().get(1), stepper.getCurrentStep());
            assertTrue(stepper.getSteps().get(1).visited.get());
            assertTrue(StepperAccess.passedProperty(stepper.getSteps().get(0)).get());
            assertTrue(StepperAccess.attemptedProperty(stepper.getSteps().get(0)).get());

            stepper.previous();
            assertEquals(0, stepper.getCurrentIndex());
            assertFalse(StepperAccess.attemptedProperty(stepper.getSteps().get(1)).get(),
                    "going back validates nothing");

            stepper.previous();
            assertEquals(0, stepper.getCurrentIndex(), "previous on the first step does nothing");
        });
    }

    @Test
    public void theIndexChangesBeforeTheStep() throws Exception {
        fx(() -> {
            RXStepper stepper = stepper(3);
            List<Integer> seen = new ArrayList<>();
            stepper.currentStepProperty().addListener((obs, old, step) -> seen.add(stepper.getCurrentIndex()));
            stepper.next();
            assertEquals(List.of(1), seen);
        });
    }

    @Test
    public void goToGoesBackAtOnceAndForwardOnlyToAStepItCanReach() throws Exception {
        fx(() -> {
            RXStepper stepper = stepper(4);
            stepper.goTo(3);
            assertEquals(0, stepper.getCurrentIndex(), "a step never visited on the way: nothing moves");
            assertFalse(StepperAccess.attemptedProperty(stepper.getSteps().get(0)).get(),
                    "nothing is validated either");
            assertFalse(StepperAccess.canReach(stepper, 2));
            assertTrue(StepperAccess.canReach(stepper, 1), "the next step needs only the current one to pass");

            stepper.goTo(1);
            assertEquals(1, stepper.getCurrentIndex());
            stepper.next();
            stepper.next();
            assertEquals(3, stepper.getCurrentIndex());
            stepper.goTo(0);
            assertEquals(0, stepper.getCurrentIndex(), "back at once");
            stepper.goTo(3);
            assertEquals(3, stepper.getCurrentIndex(), "visited steps that pass now are passed through");
        });
    }

    @Test
    public void goToTheCurrentStepDoesNothingAndOutOfRangeThrows() throws Exception {
        fx(() -> {
            RXStepper stepper = stepper(2);
            List<Object> changes = new ArrayList<>();
            stepper.currentIndexProperty().addListener((obs, old, index) -> changes.add(index));
            stepper.goTo(0);
            assertTrue(changes.isEmpty());
            assertThrows(IndexOutOfBoundsException.class, () -> stepper.goTo(-1));
            assertThrows(IndexOutOfBoundsException.class, () -> stepper.goTo(2));
        });
    }

    @Test
    public void notLinearMovesAtOnceEvenOverStepsThatDoNotPass() throws Exception {
        fx(() -> {
            RXStepper stepper = stepper(4);
            ManualStepValidation first = new ManualStepValidation().answerAtOnce(RXValidationOutcome.REJECTED);
            stepper.getSteps().get(0).setValidation(first);
            stepper.setLinear(false);
            stepper.goTo(3);
            assertEquals(3, stepper.getCurrentIndex());
            stepper.goTo(1);
            stepper.next();
            assertEquals(2, stepper.getCurrentIndex());
            assertEquals(0, first.validateCalls, "only finishing validates");
        });
    }

    @Test
    public void withoutStepsEveryMethodDoesNothingButGoToThrows() throws Exception {
        fx(() -> {
            RXStepper stepper = new RXStepper();
            stepper.next();
            stepper.previous();
            stepper.finish();
            stepper.reset();
            stepper.cancelValidation();
            assertEquals(-1, stepper.getCurrentIndex());
            assertFalse(stepper.isFinished());
            assertThrows(IndexOutOfBoundsException.class, () -> stepper.goTo(0));
        });
    }

    // ==================== Finished ====================

    @Test
    public void nextOnTheLastStepFinishesOnceAndResetAllowsAnotherRound() throws Exception {
        fx(() -> {
            RXStepper stepper = stepper(2);
            List<RXStepperEvent> events = new ArrayList<>();
            stepper.setOnFinished(events::add);
            stepper.next();
            stepper.next();
            assertTrue(stepper.isFinished());
            assertEquals(1, stepper.getCurrentIndex(), "finishing does not move the current step");
            assertEquals(1, events.size());
            assertSame(stepper, events.get(0).getStepper());
            assertSame(RXStepperEvent.FINISHED, events.get(0).getEventType());

            stepper.finish();
            stepper.next();
            assertEquals(1, events.size(), "a finished stepper does not finish again");

            stepper.reset();
            assertFalse(stepper.isFinished());
            assertEquals(0, stepper.getCurrentIndex());
            stepper.finish();
            assertTrue(stepper.isFinished());
            assertEquals(2, events.size());
        });
    }

    @Test
    public void movingClearsFinished() throws Exception {
        fx(() -> {
            RXStepper stepper = stepper(2);
            stepper.finish();
            assertTrue(stepper.isFinished());
            stepper.previous();
            assertTrue(stepper.isFinished(), "previous on the first step does not move");
            stepper.next();
            assertTrue(stepper.isFinished(), "next does nothing while finished");
            stepper.goTo(1);
            assertFalse(stepper.isFinished(), "moving to another step clears it");
            stepper.finish();
            assertTrue(stepper.isFinished());
            stepper.previous();
            assertFalse(stepper.isFinished());
        });
    }

    @Test
    public void theFinishedEventBubblesAndCanBeRemoved() throws Exception {
        fx(() -> {
            RXStepper stepper = stepper(1);
            StackPane parent = new StackPane(stepper);
            List<RXStepperEvent> seen = new ArrayList<>();
            parent.addEventHandler(RXStepperEvent.ANY, seen::add);
            int[] handler = {0};
            stepper.setOnFinished(e -> handler[0]++);
            stepper.setOnFinished(null);
            stepper.finish();
            assertEquals(0, handler[0]);
            assertEquals(1, seen.size());
            assertEquals("RX_STEPPER", RXStepperEvent.ANY.getName());
            assertEquals("RX_STEPPER_FINISHED", RXStepperEvent.FINISHED.getName());
        });
    }

    @Test
    public void resetForgetsTheRecordsAndCallsEveryValidationReset() throws Exception {
        fx(() -> {
            RXStepper stepper = stepper(3);
            ManualStepValidation second = new ManualStepValidation();
            stepper.getSteps().get(1).setValidation(second);
            stepper.next();
            stepper.next();
            stepper.reset();
            assertEquals(0, stepper.getCurrentIndex());
            for (RXStep step : stepper.getSteps()) {
                assertFalse(StepperAccess.passedProperty(step).get());
                assertFalse(StepperAccess.attemptedProperty(step).get());
            }
            assertTrue(stepper.getSteps().get(0).visited.get());
            assertFalse(stepper.getSteps().get(1).visited.get());
            assertEquals(1, second.resetCalls);
            stepper.goTo(2);
            assertEquals(0, stepper.getCurrentIndex(), "visits were forgotten: the third step is out of reach");
        });
    }

    // ==================== Step list ====================

    @Test
    public void addingToAnEmptyListMakesTheFirstStepCurrent() throws Exception {
        fx(() -> {
            RXStepper stepper = new RXStepper();
            RXStep one = new RXStep("One");
            stepper.getSteps().add(one);
            assertEquals(0, stepper.getCurrentIndex());
            assertSame(one, stepper.getCurrentStep());
            assertTrue(one.visited.get());
            assertSame(stepper, one.getStepper());
        });
    }

    @Test
    public void theCurrentStepKeepsItsObjectWhenStepsAreInsertedOrRemovedBeforeIt() throws Exception {
        fx(() -> {
            RXStepper stepper = stepper(3);
            stepper.next();
            RXStep current = stepper.getCurrentStep();
            stepper.getSteps().add(0, new RXStep("New"));
            assertSame(current, stepper.getCurrentStep());
            assertEquals(2, stepper.getCurrentIndex());
            stepper.getSteps().remove(0, 2);
            assertSame(current, stepper.getCurrentStep());
            assertEquals(0, stepper.getCurrentIndex());
        });
    }

    @Test
    public void removingTheCurrentStepMakesTheOneBeforeItCurrent() throws Exception {
        fx(() -> {
            RXStepper stepper = stepper(4);
            stepper.next();
            stepper.next();
            stepper.getSteps().remove(2);
            assertEquals(1, stepper.getCurrentIndex());
            assertEquals("Step 1", stepper.getCurrentStep().getTitle());

            stepper.previous();
            RXStep removed = stepper.getSteps().remove(0);
            assertEquals(0, stepper.getCurrentIndex(), "the first step is replaced by the new first step");
            assertTrue(stepper.getCurrentStep().visited.get());
            assertNull(removed.getStepper());
            assertFalse(removed.visited.get(), "a removed step forgets its records");
        });
    }

    @Test
    public void replacingEveryStepClampsTheIndex() throws Exception {
        fx(() -> {
            RXStepper stepper = stepper(4);
            stepper.next();
            stepper.next();
            stepper.next();
            stepper.getSteps().setAll(new RXStep("A"), new RXStep("B"));
            assertEquals(1, stepper.getCurrentIndex());
            assertEquals("B", stepper.getCurrentStep().getTitle());
            assertTrue(stepper.getCurrentStep().visited.get());
        });
    }

    @Test
    public void clearingTheListLeavesNoCurrentStep() throws Exception {
        fx(() -> {
            RXStepper stepper = stepper(2);
            stepper.getSteps().clear();
            assertEquals(-1, stepper.getCurrentIndex());
            assertNull(stepper.getCurrentStep());
        });
    }

    @Test
    public void reorderingKeepsTheCurrentStepAndTheRecords() throws Exception {
        fx(() -> {
            RXStepper stepper = stepper(3);
            stepper.next();
            RXStep current = stepper.getCurrentStep();
            RXStep first = stepper.getSteps().get(0);
            FXCollections.reverse(stepper.getSteps());
            assertSame(current, stepper.getCurrentStep());
            assertEquals(1, stepper.getCurrentIndex());
            assertTrue(StepperAccess.passedProperty(first).get());
            assertSame(stepper, first.getStepper());

            stepper.getSteps().setAll(new ArrayList<>(stepper.getSteps()));
            assertSame(current, stepper.getCurrentStep());
            assertTrue(StepperAccess.passedProperty(first).get(), "a setAll that keeps a step is no removal");
        });
    }

    @Test
    public void aListChangeClearsFinishedAndIsNotAnimated() throws Exception {
        fx(() -> {
            RXStepper stepper = stepper(2);
            stepper.finish();
            assertTrue(stepper.isFinished());

            List<Boolean> animate = new ArrayList<>();
            stepper.currentIndexProperty().addListener(
                    (obs, old, index) -> animate.add(StepperAccess.isAnimateChange(stepper)));
            stepper.getSteps().add(0, new RXStep("New"));
            assertFalse(stepper.isFinished());
            stepper.getSteps().remove(1);
            stepper.next();
            assertEquals(List.of(false, false, true), animate);
        });
    }

    @Test
    public void nullStepsAreRejected() throws Exception {
        fx(() -> {
            RXStepper stepper = stepper(1);
            assertThrows(NullPointerException.class, () -> stepper.getSteps().add(null));
            assertEquals(1, stepper.getSteps().size());
        });
    }

    // ==================== Helpers ====================

    static RXStepper stepper(int count) {
        RXStepper stepper = new RXStepper();
        for (int i = 0; i < count; i++) {
            stepper.getSteps().add(new RXStep("Step " + i));
        }
        return stepper;
    }
}
