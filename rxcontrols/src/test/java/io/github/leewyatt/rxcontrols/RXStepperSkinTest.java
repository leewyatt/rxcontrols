package io.github.leewyatt.rxcontrols;

import com.sun.javafx.scene.SceneHelper;
import io.github.leewyatt.rxcontrols.skins.RXStepperSkin;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationOutcome;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationStatus;
import javafx.css.PseudoClass;
import javafx.event.EventType;
import javafx.geometry.Bounds;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Orientation;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Paint;
import javafx.scene.shape.Circle;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static io.github.leewyatt.rxcontrols.RXStepTest.fx;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link RXStepperSkin} with the horizontal header: the node tree
 * and the state pseudo-classes of the step headers, the icon of each state,
 * the geometry of both label placements, what screen readers read, the
 * keyboard, the headers a linear stepper locks, and how the skin follows list
 * changes, replacement and disposal.
 */
public class RXStepperSkinTest {

    private static final double FONT_SIZE = 12.0;
    private static final double PIXEL = 1.0;

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    // ==================== Structure ====================

    @Test
    public void oneHeaderPerStepWithConnectorsBetween() throws Exception {
        fx(() -> {
            RXStepper stepper = new RXStepper(new RXStep("A"), new RXStep("B"), new RXStep("C"));
            layOut(stepper, 600.0);
            Parent header = (Parent) stepper.lookup(".rx-stepper > .header");
            assertNotNull(header);
            List<Node> children = header.getChildrenUnmodifiable();
            assertEquals(5, children.size());
            for (int i = 0; i < children.size(); i++) {
                String expected = i % 2 == 0 ? "step" : "connector";
                assertTrue(children.get(i).getStyleClass().contains(expected), i + " " + children.get(i));
            }
            Node step = steps(stepper).get(0);
            assertNotNull(step.lookup(".step > .container > .indicator > .number"));
            assertNotNull(step.lookup(".step > .container > .label-container > .title"));
            assertTrue(step.getStyleClass().contains("rx-ripple-pane"));
        });
    }

    @Test
    public void theStepperSaysHowAnOptionalStepIsMarked() throws Exception {
        fx(() -> {
            RXStep step = new RXStep("Address");
            step.setOptional(true);
            RXStepper stepper = new RXStepper(step, new RXStep("Payment"));
            assertEquals("Optional", stepper.getOptionalText());
            layOut(stepper, 400.0);
            Node view = steps(stepper).get(0);
            Label word = (Label) view.lookup(".optional-label");
            assertEquals("Address, Optional", view.queryAccessibleAttribute(AccessibleAttribute.TEXT));

            stepper.setOptionalText("Can be skipped");
            assertEquals("Can be skipped", word.getText());
            assertEquals("Address, Can be skipped", view.queryAccessibleAttribute(AccessibleAttribute.TEXT));
            assertFalse(steps(stepper).get(1).lookup(".optional-label").isManaged(), "only optional steps have it");

            for (String none : new String[]{null, ""}) {
                stepper.setOptionalText(none);
                assertFalse(word.isManaged());
                assertTrue(view.getPseudoClassStates().contains(pseudo("optional")));
                assertEquals("Address, Optional", view.queryAccessibleAttribute(AccessibleAttribute.TEXT));
            }
            step.setTitle(null);
            assertFalse(view.lookup(".label-container").isManaged(), "without the word nothing is left");
            stepper.setOptionalText("Can be skipped");
            assertTrue(word.isManaged());
            assertTrue(view.lookup(".label-container").isManaged());
        });
    }

    @Test
    public void labelsFollowTheStep() throws Exception {
        fx(() -> {
            RXStep step = new RXStep("Account");
            RXStepper stepper = new RXStepper(step);
            layOut(stepper, 400.0);
            Node view = steps(stepper).get(0);
            Label title = (Label) view.lookup(".title");
            Label description = (Label) view.lookup(".description");
            Label optional = (Label) view.lookup(".optional-label");
            Node labels = view.lookup(".label-container");
            assertEquals("Account", title.getText());
            assertFalse(description.isManaged(), "an empty description takes no room");
            assertFalse(optional.isVisible());
            assertFalse(view.getPseudoClassStates().contains(pseudo("optional")));

            step.setDescription("Email and password");
            step.setOptional(true);
            assertEquals("Email and password", description.getText());
            assertTrue(description.isVisible());
            assertTrue(optional.isVisible());
            assertEquals("Optional", optional.getText());
            assertTrue(view.getPseudoClassStates().contains(pseudo("optional")));

            step.setTitle(null);
            step.setDescription("");
            step.setOptional(false);
            assertFalse(labels.isManaged(), "an icon without any text stands alone");
        });
    }

    @Test
    public void stepHeadersMirrorIdStyleAndStyleClasses() throws Exception {
        fx(() -> {
            RXStep step = new RXStep("A");
            step.setId("account");
            step.setStyle("-fx-opacity: 0.5;");
            step.getStyleClass().add("first");
            RXStepper stepper = new RXStepper(step);
            layOut(stepper, 400.0);
            Node view = steps(stepper).get(0);
            assertEquals("account", view.getId());
            assertEquals("-fx-opacity: 0.5;", view.getStyle());
            assertTrue(view.getStyleClass().containsAll(List.of("step", "rx-ripple-pane", "first")));
            step.getStyleClass().remove("first");
            step.getStyleClass().add("step");
            assertFalse(view.getStyleClass().contains("first"));
            assertTrue(view.getStyleClass().contains("step"), "the header keeps its own class");
        });
    }

    // ==================== States ====================

    @Test
    public void pseudoClassesFollowTheNavigation() throws Exception {
        fx(() -> {
            RXStepper stepper = new RXStepper(new RXStep("A"), new RXStep("B"));
            layOut(stepper, 400.0);
            List<Node> views = steps(stepper);
            assertStates(views.get(0), "current");
            assertStates(views.get(1));

            stepper.next();
            assertStates(views.get(0), "completed");
            assertStates(views.get(1), "current");

            stepper.finish();
            assertStates(views.get(1), "current", "completed");

            stepper.previous();
            assertStates(views.get(0), "current");
            assertStates(views.get(1), "completed");
        });
    }

    @Test
    public void anErrorFollowsTheLiveStatusOfAStepThatWasTried() throws Exception {
        fx(() -> {
            ManualStepValidation validation = new ManualStepValidation().answerAtOnce(RXValidationOutcome.REJECTED);
            RXStep step = new RXStep("A");
            step.setValidation(validation);
            RXStepper stepper = new RXStepper(step, new RXStep("B"));
            layOut(stepper, 400.0);
            Node view = steps(stepper).get(0);
            validation.setStatus(RXValidationStatus.INVALID);
            assertStates(view, "current");

            stepper.next();
            assertStates(view, "current", "error");
            assertEquals("A", ((Label) view.lookup(".title")).getText());

            validation.setStatus(RXValidationStatus.VALID);
            assertStates(view, "current");
            validation.setStatus(RXValidationStatus.PENDING);
            assertStates(view, "current");
            validation.setStatus(RXValidationStatus.FAILED);
            assertStates(view, "current", "error");
        });
    }

    @Test
    public void validatingMarksTheStepBeingWaitedFor() throws Exception {
        fx(() -> {
            ManualStepValidation validation = new ManualStepValidation().waitForAnswer();
            RXStep step = new RXStep("A");
            step.setValidation(validation);
            RXStepper stepper = new RXStepper(step, new RXStep("B"));
            layOut(stepper, 400.0);
            Node view = steps(stepper).get(0);
            stepper.next();
            assertStates(view, "current", "validating");
            validation.answer(RXValidationOutcome.PASSED);
            assertStates(view, "completed");
        });
    }

    @Test
    public void theIconShowsTheNumberTheGraphicTheCheckOrTheErrorMark() throws Exception {
        fx(() -> {
            ManualStepValidation validation = new ManualStepValidation();
            RXStep first = new RXStep("A");
            first.setValidation(validation);
            Circle graphic = new Circle(4.0);
            RXStep second = new RXStep("B");
            second.setGraphic(graphic);
            RXStepper stepper = new RXStepper(first, second);
            layOut(stepper, 400.0);
            Parent firstIcon = (Parent) steps(stepper).get(0).lookup(".indicator");
            Parent secondIcon = (Parent) steps(stepper).get(1).lookup(".indicator");
            assertTrue(firstIcon.getChildrenUnmodifiable().get(0).getStyleClass().contains("number"));
            assertEquals("1", ((Label) firstIcon.getChildrenUnmodifiable().get(0)).getText());
            assertSame(graphic, secondIcon.getChildrenUnmodifiable().get(0));

            stepper.next();
            assertTrue(firstIcon.getChildrenUnmodifiable().get(0).getStyleClass().contains("check"));
            stepper.previous();
            validation.answerAtOnce(RXValidationOutcome.REJECTED);
            stepper.next();
            assertTrue(firstIcon.getChildrenUnmodifiable().get(0).getStyleClass().contains("error-icon"));
            assertEquals(1, firstIcon.getChildrenUnmodifiable().size());

            second.setGraphic(null);
            assertEquals("2", ((Label) secondIcon.getChildrenUnmodifiable().get(0)).getText());
            assertNull(graphic.getParent(), "the replaced graphic is released");
        });
    }

    @Test
    public void theStatusListenerMovesToANewValidation() throws Exception {
        fx(() -> {
            ManualStepValidation old = new ManualStepValidation().answerAtOnce(RXValidationOutcome.REJECTED);
            RXStep step = new RXStep("A");
            step.setValidation(old);
            RXStepper stepper = new RXStepper(step, new RXStep("B"));
            layOut(stepper, 400.0);
            Node view = steps(stepper).get(0);
            stepper.next();
            assertStates(view, "current", "error");

            ManualStepValidation replacement = new ManualStepValidation();
            replacement.setStatus(RXValidationStatus.VALID);
            step.setValidation(replacement);
            assertStates(view, "current");
            old.setStatus(RXValidationStatus.INVALID);
            assertStates(view, "current");
            replacement.setStatus(RXValidationStatus.INVALID);
            assertStates(view, "current", "error");
        });
    }

    @Test
    public void listChangesKeepTheHeadersOfKeptSteps() throws Exception {
        fx(() -> {
            RXStep a = new RXStep("A");
            RXStep b = new RXStep("B");
            Circle graphic = new Circle(4.0);
            b.setGraphic(graphic);
            RXStepper stepper = new RXStepper(a, b);
            layOut(stepper, 400.0);
            Node viewOfA = steps(stepper).get(0);

            stepper.getSteps().add(0, new RXStep("New"));
            stepper.layout();
            assertSame(viewOfA, steps(stepper).get(1));
            assertEquals("2", ((Label) viewOfA.lookup(".number")).getText(), "renumbered");
            assertEquals(2, connectors(stepper).size());

            stepper.getSteps().remove(b);
            stepper.layout();
            assertEquals(2, steps(stepper).size());
            assertEquals(1, connectors(stepper).size());
            assertNull(graphic.getParent(), "a removed step's graphic is released");
        });
    }

    // ==================== Geometry ====================

    @Test
    public void labelsAfterTheIconsShareTheExtraWidthAmongTheConnectors() throws Exception {
        fx(() -> {
            RXStepper stepper = new RXStepper(new RXStep("Account"), new RXStep("Profile"), new RXStep("Done"));
            layOut(stepper, 800.0);
            List<Node> views = steps(stepper);
            List<Region> connectors = connectors(stepper);
            double minLength = connectors.get(0).prefWidth(-1);
            assertEquals(1.333333 * FONT_SIZE, minLength, PIXEL);
            for (Node view : views) {
                assertEquals(view.prefWidth(-1), view.getLayoutBounds().getWidth(), PIXEL, "steps keep their width");
            }
            assertEquals(connectors.get(0).getWidth(), connectors.get(1).getWidth(), PIXEL);
            assertTrue(connectors.get(0).getWidth() > minLength);
            for (int i = 0; i < connectors.size(); i++) {
                Bounds connector = scene(connectors.get(i));
                Bounds icon = scene(views.get(i).lookup(".indicator"));
                assertEquals(icon.getCenterY(), connector.getCenterY(), PIXEL, "connector on the icons' center line");
                assertEquals(scene(views.get(i)).getMaxX(), connector.getMinX(), PIXEL);
                assertEquals(scene(views.get(i + 1)).getMinX(), connector.getMaxX(), PIXEL);
            }
            Bounds icon = scene(views.get(0).lookup(".indicator"));
            assertEquals(2.0 * FONT_SIZE, icon.getWidth(), PIXEL);
            assertEquals(2.0 * FONT_SIZE, icon.getHeight(), PIXEL);
        });
    }

    @Test
    public void aNarrowRowShortensTheLabelsButNotTheConnectorsOrIcons() throws Exception {
        fx(() -> {
            RXStepper stepper = new RXStepper(new RXStep("A rather long title"), new RXStep("Another long title"));
            layOut(stepper, 2000.0);
            double pref = stepper.prefWidth(-1);
            double min = stepper.minWidth(-1);
            assertTrue(min < pref, min + " < " + pref);

            double sum = 0.0;
            for (Node view : steps(stepper)) {
                sum += view.minWidth(-1);
            }
            for (Region connector : connectors(stepper)) {
                sum += connector.prefWidth(-1);
            }
            assertEquals(sum, min, PIXEL, "the minimum is the steps' minimum plus the shortest connectors");

            relayOut(stepper, (min + pref) / 2.0);
            Region connector = connectors(stepper).get(0);
            assertEquals(connector.prefWidth(-1), connector.getWidth(), PIXEL);
            Label title = (Label) steps(stepper).get(0).lookup(".title");
            assertTrue(title.getWidth() < title.prefWidth(-1), "the title is shortened");
            Region icon = (Region) steps(stepper).get(0).lookup(".indicator");
            assertEquals(2.0 * FONT_SIZE, icon.getWidth(), PIXEL);
        });
    }

    @Test
    public void labelsBelowReachTheEndsOfTheRowAndJoinTheIcons() throws Exception {
        fx(() -> {
            RXStepper stepper = new RXStepper(new RXStep("A"), new RXStep("A much longer title"), new RXStep("C"));
            stepper.setLabelPlacement(RXStepper.LabelPlacement.BOTTOM);
            layOut(stepper, 900.0);
            List<Node> views = steps(stepper);
            assertSpansTheRow(views, 900.0);
            for (Node view : views) {
                assertEquals(view.prefWidth(-1), view.getLayoutBounds().getWidth(), PIXEL,
                        "a step keeps its preferred width");
            }
            List<Region> connectors = connectors(stepper);
            for (int i = 0; i < connectors.size(); i++) {
                Bounds connector = scene(connectors.get(i));
                Bounds from = scene(views.get(i).lookup(".indicator"));
                Bounds to = scene(views.get(i + 1).lookup(".indicator"));
                assertEquals(from.getMaxX(), connector.getMinX(), PIXEL);
                assertEquals(to.getMinX(), connector.getMaxX(), PIXEL);
                assertEquals(from.getCenterY(), connector.getCenterY(), PIXEL);
            }
            Bounds icon = scene(views.get(1).lookup(".indicator"));
            Bounds title = scene(views.get(1).lookup(".title"));
            assertTrue(title.getMinY() >= icon.getMaxY(), "the title sits below the icon");
            assertEquals(icon.getCenterX(), title.getCenterX(), PIXEL, "centered under the icon");

            double widest = 0.0;
            for (Node view : views) {
                widest = Math.max(widest, view.prefWidth(-1));
            }
            double ends = (views.get(0).prefWidth(-1) + views.get(2).prefWidth(-1)) / 2.0;
            assertEquals(ends + 2.0 * widest, stepper.prefWidth(-1), PIXEL,
                    "the icons are as far apart as the widest step is wide");
        });
    }

    @Test
    public void aNarrowRowWithLabelsBelowBringsTheIconsCloserFirst() throws Exception {
        fx(() -> {
            RXStepper stepper = new RXStepper(new RXStep("A much longer title"), new RXStep("B"), new RXStep("C"));
            stepper.setLabelPlacement(RXStepper.LabelPlacement.BOTTOM);
            stepper.setMinWidth(0.0);
            layOut(stepper, 900.0);
            List<Node> views = steps(stepper);
            double pref = stepper.prefWidth(-1);
            // At its preferred width, then with the long end step held to the
            // spacing, then split into equal columns.
            for (double width : new double[]{pref, 240.0, 90.0}) {
                relayOut(stepper, width);
                double spacing = assertSpansTheRow(views, width);
                for (Node view : views) {
                    assertEquals(Math.min(view.prefWidth(-1), spacing), view.getLayoutBounds().getWidth(), PIXEL,
                            "a step is at most the spacing wide at " + width);
                }
            }
            assertEquals(30.0, views.get(0).getLayoutBounds().getWidth(), PIXEL, "equal columns at the end");
            relayOut(stepper, 240.0);
            assertTrue(views.get(0).getLayoutBounds().getWidth() < views.get(0).prefWidth(-1) - PIXEL,
                    "the long end step is held to the spacing");
            assertEquals(views.get(2).prefWidth(-1), views.get(2).getLayoutBounds().getWidth(), PIXEL,
                    "while the short one keeps its width");
        });
    }

    // ==================== Accessibility ====================

    @Test
    public void screenReadersReadTheNameAndOneStatusWord() throws Exception {
        fx(() -> {
            ManualStepValidation validation = new ManualStepValidation();
            RXStep account = new RXStep("Account");
            account.setOptional(true);
            account.setValidation(validation);
            RXStepper stepper = new RXStepper(account, new RXStep(), new RXStep("Done"));
            layOut(stepper, 600.0);
            List<Node> views = steps(stepper);
            assertEquals("stepper", stepper.getAccessibleRoleDescription());
            assertEquals("Account, Optional", text(views.get(0)));
            assertEquals("Step 2", text(views.get(1)));
            assertEquals(Boolean.TRUE, views.get(0).queryAccessibleAttribute(AccessibleAttribute.SELECTED));
            assertEquals(Boolean.FALSE, views.get(1).queryAccessibleAttribute(AccessibleAttribute.SELECTED));

            stepper.next();
            assertEquals("Account, Completed", text(views.get(0)), "completed outranks optional");
            stepper.previous();
            validation.answerAtOnce(RXValidationOutcome.REJECTED);
            stepper.next();
            assertEquals("Account, Error", text(views.get(0)), "error outranks the others");

            assertEquals(3, stepper.queryAccessibleAttribute(AccessibleAttribute.ITEM_COUNT));
            assertSame(views.get(2), stepper.queryAccessibleAttribute(AccessibleAttribute.ITEM_AT_INDEX, 2));
            assertSame(views.get(0), stepper.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));
        });
    }

    @Test
    public void aScreenReaderPressGoesToTheStep() throws Exception {
        fx(() -> {
            RXStepper stepper = new RXStepper(new RXStep("A"), new RXStep("B"));
            layOut(stepper, 400.0);
            steps(stepper).get(1).executeAccessibleAction(AccessibleAction.FIRE);
            assertEquals(1, stepper.getCurrentIndex());
            steps(stepper).get(0).executeAccessibleAction(AccessibleAction.REQUEST_FOCUS);
            assertEquals(0, stepper.getCurrentIndex());
        });
    }

    // ==================== Keyboard and mouse ====================

    @Test
    public void arrowsMoveTheFocusedHeaderAndEnterGoesThere() throws Exception {
        fx(() -> {
            RXStepper stepper = new RXStepper(new RXStep("A"), new RXStep("B"), new RXStep("C"));
            layOut(stepper, 600.0);
            List<Node> views = steps(stepper);
            press(stepper, KeyCode.RIGHT);
            assertEquals(0, stepper.getCurrentIndex(), "arrows only move the focus");
            assertSame(views.get(1), stepper.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));
            press(stepper, KeyCode.ENTER);
            assertEquals(1, stepper.getCurrentIndex());

            press(stepper, KeyCode.END);
            assertSame(views.get(2), stepper.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));
            press(stepper, KeyCode.RIGHT);
            assertSame(views.get(0), stepper.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM), "wraps");
            press(stepper, KeyCode.SPACE);
            assertEquals(0, stepper.getCurrentIndex());
            press(stepper, KeyCode.HOME);
            press(stepper, KeyCode.DOWN);
            assertSame(views.get(0), stepper.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM),
                    "a horizontal stepper ignores up and down");
        });
    }

    @Test
    public void arrowsFollowTheReadingDirectionAndTheOrientation() throws Exception {
        fx(() -> {
            RXStepper stepper = new RXStepper(new RXStep("A"), new RXStep("B"), new RXStep("C"));
            stepper.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            layOut(stepper, 600.0);
            List<Node> views = steps(stepper);
            press(stepper, KeyCode.LEFT);
            assertSame(views.get(1), stepper.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));

            stepper.setOrientation(Orientation.VERTICAL);
            press(stepper, KeyCode.DOWN);
            assertSame(views.get(2), stepper.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));
            press(stepper, KeyCode.LEFT);
            assertSame(views.get(2), stepper.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));
        });
    }

    @Test
    public void aKeyFromAnotherTargetIsLeftAlone() throws Exception {
        fx(() -> {
            RXStepper stepper = new RXStepper(new RXStep("A"), new RXStep("B"));
            layOut(stepper, 400.0);
            Node view = steps(stepper).get(1);
            KeyEvent key = new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.RIGHT, false, false, false, false);
            view.fireEvent(key);
            assertSame(steps(stepper).get(0), stepper.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));
        });
    }

    @Test
    public void aPressNavigatesOnceAlsoAfterTheSkinIsReplaced() throws Exception {
        fx(() -> {
            ManualStepValidation validation = new ManualStepValidation().answerAtOnce(RXValidationOutcome.REJECTED);
            RXStep first = new RXStep("A");
            first.setValidation(validation);
            RXStepper stepper = new RXStepper(first, new RXStep("B"));
            layOut(stepper, 400.0);
            pressMouse(steps(stepper).get(1));
            assertEquals(1, validation.validateCalls);
            // The rejection locked the header; an edit that fixes the step opens it again.
            validation.setStatus(RXValidationStatus.VALID);

            stepper.setSkin(null);
            stepper.setSkin(new RXStepperSkin(stepper));
            stepper.applyCss();
            stepper.layout();
            assertEquals(1, stepper.lookupAll(".header").size());
            pressMouse(steps(stepper).get(1));
            assertEquals(2, validation.validateCalls);

            stepper.getSteps().add(new RXStep("C"));
            stepper.layout();
            assertEquals(3, steps(stepper).size(), "only the installed skin follows the list");
        });
    }

    @Test
    public void aPressOnTheCheckOfACompletedStepIsReleasedOnItsHeader() throws Exception {
        fx(() -> {
            RXStepper stepper = new RXStepper(new RXStep("A"), new RXStep("B"), new RXStep("C"));
            StackPane root = new StackPane(stepper);
            root.setStyle("-fx-font-size: " + FONT_SIZE + "px;");
            Scene scene = new Scene(root, 600.0, 400.0);
            stepper.next();
            stepper.next();
            relayOut(stepper, 600.0);
            Node first = steps(stepper).get(0);
            Node check = first.lookup(".check");
            assertNotNull(check, "a completed step shows its check");
            int[] releases = {0};
            first.addEventHandler(MouseEvent.MOUSE_RELEASED, event -> releases[0]++);

            // Through the scene's own dispatch: going back swaps the check out of
            // the header while the press on it is being handled.
            Bounds bounds = scene(check);
            double x = bounds.getCenterX();
            double y = bounds.getCenterY();
            sendMouse(scene, MouseEvent.MOUSE_MOVED, x, y, false);
            sendMouse(scene, MouseEvent.MOUSE_PRESSED, x, y, true);
            sendMouse(scene, MouseEvent.MOUSE_RELEASED, x, y, false);

            assertEquals(0, stepper.getCurrentIndex());
            assertEquals(1, releases[0], "the header that took the press also gets its release");
        });
    }

    // ==================== Locked headers ====================

    @Test
    public void headersAheadThatCannotBeReachedAreLocked() throws Exception {
        fx(() -> {
            ManualStepValidation first = new ManualStepValidation();
            RXStep a = new RXStep("A");
            a.setValidation(first);
            RXStepper stepper = new RXStepper(a, new RXStep("B"), new RXStep("C"), new RXStep("D"));
            layOut(stepper, 600.0);
            List<Node> steps = steps(stepper);
            assertLocked(steps, false, false, true, true);

            first.setStatus(RXValidationStatus.INVALID);
            assertLocked(steps, false, true, true, true);
            first.setStatus(RXValidationStatus.VALID);
            assertLocked(steps, false, false, true, true);

            stepper.next();
            stepper.next();
            stepper.next();
            stepper.goTo(0);
            assertLocked(steps, false, false, false, false);
            first.setStatus(RXValidationStatus.INVALID);
            assertLocked(steps, false, true, true, true);

            stepper.setLinear(false);
            assertLocked(steps, false, false, false, false);
            stepper.setLinear(true);
            first.setStatus(RXValidationStatus.VALID);
            stepper.reset();
            assertLocked(steps, false, false, true, true);
        });
    }

    @Test
    public void aLockedHeaderTakesNoPressAndIsReportedDisabled() throws Exception {
        fx(() -> {
            RXStepper stepper = new RXStepper(new RXStep("A"), new RXStep("B"), new RXStep("C"));
            StackPane root = new StackPane(stepper);
            root.setStyle("-fx-font-size: " + FONT_SIZE + "px;");
            Scene scene = new Scene(root, 600.0, 400.0);
            relayOut(stepper, 600.0);
            Node second = steps(stepper).get(1);
            Node third = steps(stepper).get(2);
            int[] presses = {0};
            third.addEventHandler(MouseEvent.MOUSE_PRESSED, event -> presses[0]++);

            clickThroughScene(scene, third);
            assertEquals(0, presses[0]);
            assertFalse(third.isHover(), "no hover tint either");
            assertEquals(0, stepper.getCurrentIndex());
            assertEquals(true, third.queryAccessibleAttribute(AccessibleAttribute.DISABLED));
            assertEquals(false, second.queryAccessibleAttribute(AccessibleAttribute.DISABLED));

            clickThroughScene(scene, second);
            assertEquals(1, stepper.getCurrentIndex());
            assertEquals(false, third.queryAccessibleAttribute(AccessibleAttribute.DISABLED));
        });
    }

    @Test
    public void enterOnALockedHeaderDoesNothingAndKeepsTheKey() throws Exception {
        fx(() -> {
            RXStepper stepper = new RXStepper(new RXStep("A"), new RXStep("B"), new RXStep("C"));
            layOut(stepper, 600.0);
            int[] reached = {0};
            stepper.getParent().addEventHandler(KeyEvent.KEY_PRESSED, event -> reached[0]++);
            press(stepper, KeyCode.RIGHT);
            press(stepper, KeyCode.RIGHT);
            assertSame(steps(stepper).get(2), stepper.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM),
                    "the arrow keys stop on a locked header");

            reached[0] = 0;
            press(stepper, KeyCode.ENTER);
            press(stepper, KeyCode.SPACE);
            assertEquals(0, stepper.getCurrentIndex());
            assertEquals(0, reached[0], "a default button does not get the key");
            assertSame(steps(stepper).get(2), stepper.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));
        });
    }

    @Test
    public void aLockedCompletedStepKeepsItsCheckOnANeutralCircle() throws Exception {
        fx(() -> {
            ManualStepValidation first = new ManualStepValidation();
            RXStep a = new RXStep("A");
            a.setValidation(first);
            RXStepper stepper = new RXStepper(a, new RXStep("B"), new RXStep("C"), new RXStep("D"));
            layOut(stepper, 600.0);
            stepper.next();
            stepper.next();
            stepper.goTo(0);
            relayOut(stepper, 600.0);
            List<Node> steps = steps(stepper);
            Paint completed = indicatorFill(steps.get(1));
            Paint upcoming = indicatorFill(steps.get(3));
            assertNotEquals(upcoming, completed);

            first.setStatus(RXValidationStatus.INVALID);
            relayOut(stepper, 600.0);
            assertNotNull(steps.get(1).lookup(".check"), "the check keeps the record");
            assertEquals(upcoming, indicatorFill(steps.get(1)));
            assertEquals(numberFill(steps.get(3)), checkFill(steps.get(1)),
                    "on the neutral circle the check takes the color of the numbers");

            first.setStatus(RXValidationStatus.VALID);
            relayOut(stepper, 600.0);
            assertEquals(completed, indicatorFill(steps.get(1)));
            assertNotEquals(numberFill(steps.get(3)), checkFill(steps.get(1)));
        });
    }

    private static Paint indicatorFill(Node step) {
        Region indicator = (Region) step.lookup(".indicator");
        return indicator.getBackground().getFills().get(0).getFill();
    }

    private static Paint checkFill(Node step) {
        Region check = (Region) step.lookup(".check");
        return check.getBackground().getFills().get(0).getFill();
    }

    private static Paint numberFill(Node step) {
        return ((Label) step.lookup(".number")).getTextFill();
    }

    private static void assertLocked(List<Node> steps, boolean... locked) {
        PseudoClass pseudo = PseudoClass.getPseudoClass("locked");
        for (int i = 0; i < locked.length; i++) {
            Node step = steps.get(i);
            assertEquals(locked[i], step.getPseudoClassStates().contains(pseudo), "step " + i);
            assertEquals(locked[i], step.isMouseTransparent(), "step " + i);
        }
    }

    // ==================== Lifecycle ====================

    @Test
    public void aSkinThatIsNotInstalledAddsNothing() throws Exception {
        fx(() -> {
            RXStepper stepper = new RXStepper(new RXStep("A"));
            layOut(stepper, 400.0);
            int children = stepper.getChildrenUnmodifiable().size();
            new RXStepperSkin(stepper);
            assertEquals(children, stepper.getChildrenUnmodifiable().size());
        });
    }

    @Test
    public void disposingReleasesTheNodesAndTheGraphics() throws Exception {
        fx(() -> {
            Circle graphic = new Circle(4.0);
            RXStep step = new RXStep("A");
            step.setGraphic(graphic);
            RXStepper stepper = new RXStepper(step);
            layOut(stepper, 400.0);
            assertNotNull(graphic.getParent());
            stepper.setSkin(null);
            assertTrue(stepper.getChildrenUnmodifiable().isEmpty());
            assertNull(graphic.getParent());
            step.setTitle("B");
            stepper.getSteps().add(new RXStep("C"));
            assertTrue(stepper.getChildrenUnmodifiable().isEmpty());
        });
    }

    // ==================== Helpers ====================

    static void layOut(RXStepper stepper, double width) {
        StackPane root = new StackPane(stepper);
        root.setStyle("-fx-font-size: " + FONT_SIZE + "px;");
        new Scene(root);
        relayOut(stepper, width);
    }

    static void relayOut(RXStepper stepper, double width) {
        Parent root = stepper.getParent();
        root.applyCss();
        ((Region) root).resize(width, 400.0);
        root.layout();
    }

    static List<Node> steps(RXStepper stepper) {
        Parent header = (Parent) stepper.lookup(".rx-stepper > .header");
        List<Node> steps = new ArrayList<>();
        for (Node node : header.getChildrenUnmodifiable()) {
            if (node.getStyleClass().contains("step")) {
                steps.add(node);
            }
        }
        return steps;
    }

    static List<Region> connectors(RXStepper stepper) {
        Parent header = (Parent) stepper.lookup(".rx-stepper > .header");
        List<Region> connectors = new ArrayList<>();
        for (Node node : header.getChildrenUnmodifiable()) {
            if (node.getStyleClass().contains("connector")) {
                connectors.add((Region) node);
            }
        }
        return connectors;
    }

    static PseudoClass pseudo(String name) {
        return PseudoClass.getPseudoClass(name);
    }

    static void assertStates(Node view, String... expected) {
        List<String> all = List.of("current", "completed", "error", "validating");
        List<String> wanted = List.of(expected);
        for (String state : all) {
            assertEquals(wanted.contains(state), view.getPseudoClassStates().contains(pseudo(state)),
                    ":" + state + " on " + ((Label) view.lookup(".title")).getText());
        }
    }

    private static String text(Node view) {
        return (String) view.queryAccessibleAttribute(AccessibleAttribute.TEXT);
    }

    /**
     * Asserts that the first step starts the row, the last one ends it, and
     * each step is centered on one of evenly spaced icons; returns the spacing.
     */
    private static double assertSpansTheRow(List<Node> views, double width) {
        assertEquals(0.0, scene(views.get(0)).getMinX(), PIXEL, "the first step starts the row at " + width);
        assertEquals(width, scene(views.get(views.size() - 1)).getMaxX(), PIXEL, "the last step ends it at " + width);
        double spacing = 0.0;
        for (int i = 0; i < views.size(); i++) {
            Bounds icon = scene(views.get(i).lookup(".indicator"));
            assertEquals(icon.getCenterX(), scene(views.get(i)).getCenterX(), PIXEL, "centered on its icon");
            if (i > 0) {
                double step = icon.getCenterX() - scene(views.get(i - 1).lookup(".indicator")).getCenterX();
                if (i > 1) {
                    assertEquals(spacing, step, PIXEL, "evenly spaced at " + width);
                }
                spacing = step;
            }
        }
        return spacing;
    }

    /** Moves the mouse to the centre of the node and clicks there, through the scene. */
    static void clickThroughScene(Scene scene, Node node) {
        Bounds bounds = scene(node);
        double x = bounds.getCenterX();
        double y = bounds.getCenterY();
        sendMouse(scene, MouseEvent.MOUSE_MOVED, x, y, false);
        sendMouse(scene, MouseEvent.MOUSE_PRESSED, x, y, true);
        sendMouse(scene, MouseEvent.MOUSE_RELEASED, x, y, false);
    }

    private static Bounds scene(Node node) {
        return node.localToScene(node.getLayoutBounds());
    }

    static void press(RXStepper stepper, KeyCode code) {
        stepper.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
    }

    static void pressMouse(Node node) {
        node.fireEvent(new MouseEvent(MouseEvent.MOUSE_PRESSED, 1.0, 1.0, 1.0, 1.0, MouseButton.PRIMARY, 1,
                false, false, false, false, true, false, false, false, false, false, null));
    }

    /** Sends a mouse event as the window would: picked and dispatched by the scene. */
    private static void sendMouse(Scene scene, EventType<MouseEvent> type, double x, double y,
            boolean primaryDown) {
        MouseButton button = type == MouseEvent.MOUSE_MOVED ? MouseButton.NONE : MouseButton.PRIMARY;
        int clickCount = button == MouseButton.NONE ? 0 : 1;
        SceneHelper.processMouseEvent(scene, new MouseEvent(type, x, y, x, y, button, clickCount,
                false, false, false, false, primaryDown, false, false, false, false, false, null));
    }
}
