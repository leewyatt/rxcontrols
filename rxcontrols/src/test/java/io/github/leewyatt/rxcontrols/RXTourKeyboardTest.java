package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXTourEvent;
import io.github.leewyatt.rxcontrols.internal.popup.MorphCard;
import javafx.application.Platform;
import javafx.beans.value.ChangeListener;
import javafx.event.ActionEvent;
import javafx.event.Event;
import javafx.event.EventHandler;
import javafx.event.EventType;
import javafx.geometry.NodeOrientation;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.SubScene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.converter.DefaultStringConverter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the keyboard and focus of a running {@link RXTour}: the focus each
 * step puts into the card, Tab around the card and an interactive target, the
 * arrow keys (from the card only, swapped right-to-left), Escape, the Enter
 * that nothing uses, the focus given back at the end, keys left alone once
 * the tour ends, steps that wait for an event of their target, the focus
 * brought back to the card when a dialog of an interactive step closes, and
 * tours that cover one pane of a window, which leave the focus and the keys
 * elsewhere in the window alone.
 */
public class RXTourKeyboardTest {

    private Stage stage;
    private Scene scene;
    private Pane page;
    private Button starter;
    private Button first;
    private TextField field;
    private Button third;
    private Button defaultButton;
    private final AtomicInteger defaultFired = new AtomicInteger();
    private RXTour tour;
    private final List<String> events = new ArrayList<>();
    private final List<RXTour> paneTours = new ArrayList<>();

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
            for (RXTour paneTour : paneTours) {
                paneTour.end();
            }
            paneTours.clear();
            if (stage != null) {
                stage.hide();
                stage = null;
            }
        });
    }

    // ==================== Focus ====================

    @Test
    public void eachStepPutsTheFocusOnItsPrimaryButton() throws Exception {
        start();
        onFx(() -> assertSame(nextButton(), scene.getFocusOwner()));
        showAndWait(() -> tour.next());
        onFx(() -> {
            assertSame(nextButton(), scene.getFocusOwner(), "the new view's button");
            assertTrue(isInside(scene.getFocusOwner(), shownView()));
        });
    }

    @Test
    public void aFocusAlreadyInTheNextInteractiveTargetStays() throws Exception {
        start();
        showAndWait(() -> {
            field.requestFocus();
            tour.next();
        });
        onFx(() -> assertSame(field, scene.getFocusOwner()));
    }

    @Test
    public void theEndGivesTheFocusBackOnlyFromTheCard() throws Exception {
        start();
        onFx(() -> {
            assertTrue(isInside(scene.getFocusOwner(), card()));
            tour.end();
            assertSame(starter, scene.getFocusOwner(), "back where it was");
        });
        start();
        onFx(() -> {
            first.requestFocus();
            tour.end();
            assertSame(first, scene.getFocusOwner(), "a focus moved to the target stays");
        });
    }

    // ==================== Tab ====================

    @Test
    public void tabCyclesThroughTheViewAndAnInteractiveTarget() throws Exception {
        start();
        onFx(() -> {
            Node close = shownView().lookup(".close-button");
            assertTrue(key(KeyCode.TAB));
            assertSame(first, scene.getFocusOwner(), "the target after the card");
            assertTrue(key(KeyCode.TAB));
            assertSame(close, scene.getFocusOwner(), "around to the start");
            assertTrue(key(KeyCode.TAB));
            assertSame(nextButton(), scene.getFocusOwner());
            assertTrue(shiftTab());
            assertSame(close, scene.getFocusOwner());
            assertTrue(shiftTab());
            assertSame(first, scene.getFocusOwner(), "backwards around");

            tour.setTargetInteractive(false);
            nextButton().requestFocus();
            assertTrue(key(KeyCode.TAB));
            assertSame(close, scene.getFocusOwner(), "without the target");
        });
    }

    @Test
    public void tabFromAFocusOutsideGoesToTheEnds() throws Exception {
        start();
        onFx(() -> {
            third.requestFocus();
            assertTrue(key(KeyCode.TAB));
            assertSame(shownView().lookup(".close-button"), scene.getFocusOwner());
            third.requestFocus();
            assertTrue(shiftTab());
            assertSame(first, scene.getFocusOwner());
        });
    }

    // ==================== Arrow keys ====================

    @Test
    public void leftAndRightAskForTheStepsFromTheCard() throws Exception {
        start();
        onFx(() -> {
            events.clear();
            assertTrue(key(KeyCode.LEFT), "used up on the first step");
            assertTrue(key(KeyCode.UP), "used up, nothing else");
            assertEquals(0, tour.getCurrentIndex());
            assertTrue(key(KeyCode.RIGHT));
            assertEquals(1, tour.getCurrentIndex());
            assertEquals(List.of("STEP_CHANGE_REQUEST 0>1", "STEP_SHOWN 0>1"), events);
        });
        waitUntil(() -> isInside(scene.getFocusOwner(), shownView()) && tour.getCurrentIndex() == 1
                && shownView().lookup(".previous-button").isVisible());
        onFx(() -> {
            nextButton().requestFocus();
            assertTrue(key(KeyCode.LEFT));
            assertEquals(0, tour.getCurrentIndex());
            tour.setKeyboardNavigation(false);
            assertTrue(key(KeyCode.RIGHT), "used up even without navigation");
            assertEquals(0, tour.getCurrentIndex());
        });
    }

    @Test
    public void theArrowKeysAreSwappedRightToLeftAndFinishOnTheLastStep() throws Exception {
        start();
        onFx(() -> {
            tour.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            assertTrue(key(KeyCode.LEFT));
            assertEquals(1, tour.getCurrentIndex(), "left is forward right-to-left");
        });
        showAndWait(() -> tour.goTo(2));
        onFx(() -> {
            events.clear();
            nextButton().requestFocus();
            assertTrue(key(KeyCode.LEFT));
            assertEquals(List.of("END_REQUEST 2>-1 FINISHED", "ENDED 2>-1 FINISHED"), events);
        });
    }

    @Test
    public void theArrowKeysOfATargetOrATextFieldAreLeftAlone() throws Exception {
        start();
        onFx(() -> {
            first.requestFocus();
            key(KeyCode.RIGHT);
            assertEquals(0, tour.getCurrentIndex(), "the target's own key");
            first.requestFocus();
            key(KeyCode.UP);
            assertSame(starter, scene.getFocusOwner(), "the target's key moved the focus below the backdrop");
        });
        // ...from where the tour brings it back.
        waitUntil(() -> scene.getFocusOwner() == nextButton());
        showAndWait(() -> tour.next());
        onFx(() -> {
            field.requestFocus();
            field.positionCaret(0);
            key(KeyCode.RIGHT);
            assertEquals(1, tour.getCurrentIndex());
            assertEquals(1, field.getCaretPosition(), "the field moved its caret");
        });
    }

    // ==================== Escape and Enter ====================

    @Test
    public void escapeEndsTheTourAlsoFromATextFieldWithAFormatter() throws Exception {
        start();
        showAndWait(() -> tour.next());
        onFx(() -> {
            field.requestFocus();
            events.clear();
            assertTrue(key(KeyCode.ESCAPE));
            assertEquals(List.of("END_REQUEST 1>-1 ESCAPE", "ENDED 1>-1 ESCAPE"), events);
        });
        start();
        onFx(() -> {
            tour.setCloseOnEscape(false);
            assertFalse(key(KeyCode.ESCAPE), "left to the focused node, and nothing uses it");
            assertTrue(tour.isShowing());
        });
    }

    @Test
    public void escapeRevertsAnEditInTheTargetBeforeEndingTheTour() throws Exception {
        onFx(() -> {
            setUp();
            field.setTextFormatter(new TextFormatter<>(new DefaultStringConverter(), "text"));
        });
        start();
        showAndWait(() -> tour.next());
        onFx(() -> {
            field.requestFocus();
            // setText would commit the value; an edit goes through the content.
            field.replaceText(0, field.getLength(), "edited");
            events.clear();
            assertTrue(key(KeyCode.ESCAPE));
            assertEquals("text", field.getText(), "the first Escape reverts the edit");
            assertTrue(tour.isShowing());
            assertEquals(List.of(), events);
            assertTrue(key(KeyCode.ESCAPE));
            assertEquals(List.of("END_REQUEST 1>-1 ESCAPE", "ENDED 1>-1 ESCAPE"), events);
        });
    }

    @Test
    public void handlersOfANumberFieldInTheTargetComeBeforeTheTourOnEscape() throws Exception {
        onFx(() -> {
            setUp();
            RXDecimalField number = new RXDecimalField();
            number.relocate(300.0, 200.0);
            page.getChildren().add(number);
            page.applyCss();
            page.layout();
            tour = new RXTour(new RXTourStep(number, "Price", "Enter a price."));
            tour.setAnimated(false);
            recordEvents();
        });
        start();
        onFx(() -> {
            Node number = tour.getSteps().get(0).getTarget();
            number.requestFocus();
            number.setOnKeyPressed(KeyEvent::consume);
            assertTrue(key(KeyCode.ESCAPE));
            assertTrue(tour.isShowing(), "the handler used the first Escape");
            number.setOnKeyPressed(null);
            assertTrue(key(KeyCode.ESCAPE));
            assertFalse(tour.isShowing(), "nothing used the next one");
        });
    }

    @Test
    public void escapeClosesAPickerInTheTargetBeforeEndingTheTour() throws Exception {
        AtomicReference<RXDatePicker> pickerRef = new AtomicReference<>();
        onFx(() -> {
            setUp();
            RXDatePicker picker = new RXDatePicker();
            pickerRef.set(picker);
            picker.relocate(300.0, 200.0);
            page.getChildren().add(picker);
            page.applyCss();
            page.layout();
            tour = new RXTour(
                    new RXTourStep(picker, "Date", "Pick a date."),
                    new RXTourStep(third, "Third", "The third button."));
            tour.setAnimated(false);
            recordEvents();
        });
        start();
        onFx(() -> {
            RXDatePicker picker = pickerRef.get();
            TextField editor = (TextField) picker.lookup(".text-field");
            editor.requestFocus();
            picker.show();
            assertTrue(picker.isShowing(), "precondition: the popup is open");
            events.clear();
            assertTrue(key(KeyCode.ESCAPE));
            assertFalse(picker.isShowing(), "the first Escape closes the popup");
            assertTrue(tour.isShowing());
            assertEquals(List.of(), events);
            assertTrue(key(KeyCode.ESCAPE));
            assertEquals(List.of("END_REQUEST 0>-1 ESCAPE", "ENDED 0>-1 ESCAPE"), events);
        });
    }

    @Test
    public void anEnterThatNothingUsesNeverFiresTheDefaultButtonBelowTheBackdrop() throws Exception {
        start();
        onFx(() -> {
            assertTrue(key(KeyCode.ENTER));
            assertEquals(0, defaultFired.get());
            shownView().requestFocus();
            assertTrue(key(KeyCode.ENTER));
            assertEquals(0, defaultFired.get());
            tour.end();
            starter.requestFocus();
            key(KeyCode.ENTER);
            assertEquals(1, defaultFired.get(), "the default button works again after the tour");
        });
    }

    // The price of taking every unused Enter: a dialog's default button that
    // an interactive step points at does not fire on Enter either.
    @Test
    public void anEnterInADialogFieldDoesNotFireTheDialogsDefaultButton() throws Exception {
        AtomicReference<RXDialog<ButtonType>> dialogRef = new AtomicReference<>();
        TextField dialogField = new TextField();
        onFx(() -> {
            setUp();
            RXDialog<ButtonType> dialog = new RXDialog<>();
            dialog.setAnimated(false);
            dialog.setContent(dialogField);
            dialog.getButtonTypes().setAll(ButtonType.OK);
            dialog.show(starter);
            dialogRef.set(dialog);
            tour = new RXTour(new RXTourStep(dialogField, "Name", "Type a name."));
            tour.setAnimated(false);
            tour.start(starter);
        });
        waitUntil(() -> shownView() != null);
        onFx(() -> {
            dialogField.requestFocus();
            assertTrue(key(KeyCode.ENTER));
            assertTrue(dialogRef.get().isShowing(), "OK did not fire");
            tour.end();
            dialogField.requestFocus();
            key(KeyCode.ENTER);
            assertFalse(dialogRef.get().isShowing(), "it does once the tour has ended");
        });
    }

    // ==================== Advance on ====================

    @Test
    public void aStepThatWaitsMovesOnAfterTheApplicationsOwnHandler() throws Exception {
        List<String> order = new ArrayList<>();
        onFx(() -> {
            setUp();
            first.setOnAction(event -> order.add("action at " + tour.getCurrentIndex()));
        });
        startWaiting();
        onFx(() -> {
            tour.addEventFilter(RXTourEvent.STEP_CHANGE_REQUEST, event -> order.add("request"));
            first.fire();
            assertEquals(List.of("action at 0"), order, "not before the event is delivered");
            assertEquals(0, tour.getCurrentIndex());
        });
        waitUntil(() -> tour.getCurrentIndex() == 1);
        assertEquals(List.of("action at 0", "request"), order);
    }

    @Test
    public void anEventTheApplicationAlreadyMovedOnForDoesNotMoveTheTourTwice() throws Exception {
        onFx(() -> {
            setUp();
            first.setOnAction(event -> tour.next());
        });
        startWaiting();
        onFx(() -> {
            first.fire();
            assertEquals(1, tour.getCurrentIndex(), "the application moved on");
        });
        flushFx();
        onFx(() -> assertEquals(1, tour.getCurrentIndex(), "and the event does not move it again"));

        onFx(() -> {
            tour.end();
            first.setOnAction(null);
        });
        startWaiting();
        onFx(() -> {
            first.fire();
            first.fire();
        });
        flushFx();
        onFx(() -> assertEquals(1, tour.getCurrentIndex(), "two clicks, one step"));
    }

    @Test
    public void aWaitingLastStepFinishesTheTour() throws Exception {
        onFx(() -> {
            setUp();
            tour = new RXTour(new RXTourStep(first, "First", "Click it."));
            tour.getSteps().get(0).setAdvanceOn(ActionEvent.ACTION);
            tour.setAnimated(false);
            recordEvents();
            tour.start(starter);
        });
        waitUntil(() -> shownView() != null);
        onFx(() -> {
            events.clear();
            first.fire();
        });
        waitUntil(() -> !tour.isShowing());
        assertEquals(List.of("END_REQUEST 0>-1 FINISHED", "ENDED 0>-1 FINISHED"), events);
    }

    @Test
    public void aStepThatWaitsHasNoNextButtonFocusesItsViewAndTabGoesToTheTarget() throws Exception {
        onFx(this::setUp);
        startWaiting();
        onFx(() -> {
            assertFalse(nextButton().isVisible(), "only the target moves it on");
            assertSame(shownView(), scene.getFocusOwner(), "the view itself, not the close button");
            assertTrue(key(KeyCode.RIGHT), "used up");
            assertEquals(0, tour.getCurrentIndex(), "but it does not move on");
            tour.setTargetInteractive(false);
            assertTrue(key(KeyCode.TAB));
            assertSame(first, scene.getFocusOwner(), "the target first, usable whatever targetInteractive");
        });
    }

    // Open a dialog from an interactive step, point the next step at its
    // field, close it: the dialog gives the focus back to the button below
    // the backdrop, and the tour brings it back to the card.
    @Test
    public void afterAnInteractiveStepsDialogClosesTheFocusComesBackToTheCard() throws Exception {
        TextField dialogField = new TextField();
        AtomicReference<RXDialog<ButtonType>> dialogRef = new AtomicReference<>();
        onFx(() -> {
            setUp();
            RXDialog<ButtonType> dialog = new RXDialog<>();
            dialog.setAnimated(false);
            dialog.setContent(dialogField);
            dialog.getButtonTypes().setAll(ButtonType.OK);
            dialogRef.set(dialog);
            // The dialog focuses its first button; the application puts the
            // focus in the field it wants filled in.
            first.setOnAction(event -> {
                dialog.show(first);
                dialogField.requestFocus();
            });
            tour = new RXTour(
                    new RXTourStep(first, "Settings", "Open the settings."),
                    new RXTourStep(dialogField, "Name", "Type a name."),
                    new RXTourStep(third, "Third", "The third button."));
            tour.getSteps().get(0).setAdvanceOn(ActionEvent.ACTION);
            tour.setAnimated(false);
            tour.start(starter);
        });
        waitUntil(() -> shownView() != null);
        onFx(() -> {
            // A click focuses the button before it fires.
            first.requestFocus();
            first.fire();
            assertSame(dialogField, scene.getFocusOwner(), "in the dialog");
        });
        waitUntil(() -> tour.getCurrentIndex() == 1 && shownView() != null
                && shownView().lookup(".next-button").isVisible());
        flushFx();
        onFx(() -> {
            assertSame(dialogField, scene.getFocusOwner(), "the focus in the new step's target stays");
            dialogRef.get().close();
            assertFalse(dialogRef.get().isShowing());
        });
        waitUntil(() -> isInside(scene.getFocusOwner(), card()));
        onFx(() -> assertSame(nextButton(), scene.getFocusOwner()));
    }

    // ==================== Panes in one window ====================

    // Each tour guards the focus in its own pane only: the focus stays in the
    // card of the tour started last instead of going back and forth.
    @Test
    public void toursInTwoPanesOfOneWindowLeaveEachOthersFocusAlone() throws Exception {
        Panes panes = twoPanes();
        RXTour right = startTwo(panes);
        AtomicInteger moves = new AtomicInteger();
        ChangeListener<Node> counter = (obs, oldOwner, newOwner) -> moves.incrementAndGet();
        onFx(() -> scene.focusOwnerProperty().addListener(counter));
        flushFx();
        Thread.sleep(100);
        flushFx();
        onFx(() -> {
            scene.focusOwnerProperty().removeListener(counter);
            assertEquals(0, moves.get(), "the focus settles");
            assertTrue(isInside(scene.getFocusOwner(), shownView(right)));
        });
    }

    @Test
    public void escapeEndsOnlyTheTourOfThePaneWithTheFocus() throws Exception {
        Panes panes = twoPanes();
        RXTour right = startTwo(panes);
        RXTour left = paneTours.get(0);
        onFx(() -> {
            assertTrue(isInside(scene.getFocusOwner(), shownView(right)));
            assertTrue(key(KeyCode.ESCAPE));
            assertFalse(right.isShowing());
            assertTrue(left.isShowing(), "the tour of the other pane runs on");
        });
    }

    // A tour over one pane leaves the rest of the window to the user: a focus
    // moved there stays, and its keys work as usual.
    @Test
    public void aTourOverOnePaneLeavesTheFocusAndKeysBesideItAlone() throws Exception {
        Panes panes = twoPanes();
        RXTour left = paneTour(panes.leftTarget());
        onFx(() -> left.start(panes.leftStarter()));
        waitUntil(() -> shownView(left) != null && isInside(scene.getFocusOwner(), shownView(left)));
        onFx(() -> panes.outside().requestFocus());
        flushFx();
        onFx(() -> {
            assertSame(panes.outside(), scene.getFocusOwner(), "not taken back to the card");
            key(KeyCode.ESCAPE);
            assertTrue(left.isShowing(), "Escape beside the pane is not the tour's");
            key(KeyCode.ENTER);
            assertEquals(1, defaultFired.get(), "the default button beside the pane works");
            key(KeyCode.TAB);
            assertSame(panes.after(), scene.getFocusOwner(), "Tab moves on beside the pane");
        });
    }

    // A pane inside a dialog: the dialog has its own Escape and Tab, which the
    // tour over the pane has to come before.
    @Test
    public void aTourOverAPaneInADialogTakesEscapeAndTabBeforeTheDialog() throws Exception {
        TextField name = new TextField();
        TextField mail = new TextField();
        AtomicReference<RXDialog<ButtonType>> dialogRef = new AtomicReference<>();
        onFx(() -> {
            setUp();
            RXOverlayPane form = new RXOverlayPane(new VBox(name, mail));
            form.setPrefSize(320.0, 220.0);
            RXDialog<ButtonType> dialog = new RXDialog<>();
            dialog.setAnimated(false);
            dialog.setContent(form);
            dialog.getButtonTypes().setAll(ButtonType.OK, ButtonType.CANCEL);
            dialog.show(starter);
            dialogRef.set(dialog);
            tour = new RXTour(
                    new RXTourStep(name, "Name", "Type a name."),
                    new RXTourStep(mail, "Mail", "Type a mail address."));
            tour.setAnimated(false);
            recordEvents();
            tour.start(name);
        });
        waitUntil(() -> shownView() != null && scene.getFocusOwner() == nextButton());
        onFx(() -> {
            key(KeyCode.TAB);
            assertSame(name, scene.getFocusOwner(), "the target after the card");
            for (int i = 0; i < 4; i++) {
                key(KeyCode.TAB);
                Node owner = scene.getFocusOwner();
                assertTrue(owner == name || isInside(owner, shownView()), "Tab stays in the card and the target");
            }
            events.clear();
            assertTrue(key(KeyCode.ESCAPE));
            assertEquals(List.of("END_REQUEST 0>-1 ESCAPE", "ENDED 0>-1 ESCAPE"), events);
            assertTrue(dialogRef.get().isShowing(), "the dialog stays open");
        });
    }

    // A SubScene in the pane is below the backdrop as well, and in the target
    // when the target holds it.
    @Test
    public void aSubSceneInThePaneIsBelowTheBackdropOrInTheTarget() throws Exception {
        Button inSubScene = new Button("In a sub-scene");
        AtomicReference<Pane> editorRef = new AtomicReference<>();
        onFx(() -> {
            setUp();
            Pane editor = new Pane(new SubScene(new StackPane(inSubScene), 160.0, 60.0));
            editor.relocate(500.0, 200.0);
            page.getChildren().add(editor);
            editorRef.set(editor);
            tour = new RXTour(
                    new RXTourStep(first, "First", "The first button."),
                    new RXTourStep(editor, "Editor", "Use the editor."));
            tour.setAnimated(false);
            tour.setTargetInteractive(true);
            recordEvents();
        });
        start();
        onFx(inSubScene::requestFocus);
        waitUntil(() -> scene.getFocusOwner() == nextButton());
        showAndWait(() -> tour.next());
        onFx(inSubScene::requestFocus);
        flushFx();
        onFx(() -> {
            assertSame(inSubScene, scene.getFocusOwner(), "in the target, the focus stays");
            events.clear();
            assertTrue(key(KeyCode.ESCAPE));
            assertEquals(List.of("END_REQUEST 1>-1 ESCAPE", "ENDED 1>-1 ESCAPE"), events);
        });
    }

    // ==================== After the end ====================

    @Test
    public void keysAreLeftAloneWhileTheTourFadesOutAndAfterItEnds() throws Exception {
        start();
        onFx(() -> tour.setAnimated(true));
        onFx(() -> {
            tour.end();
            assertTrue(tour.getParent() != null, "fading out");
            starter.requestFocus();
            assertFalse(key(KeyCode.ESCAPE), "not taken while it fades out");
        });
        waitUntil(() -> tour.getParent() == null);
        onFx(() -> {
            assertFalse(key(KeyCode.ESCAPE), "nor after the end");
            third.requestFocus();
            key(KeyCode.TAB);
            assertFalse(scene.getFocusOwner() == third, "Tab moves the focus as usual");
        });
    }

    // ==================== Helpers ====================

    private void setUp() {
        starter = new Button("Start");
        starter.relocate(20.0, 20.0);
        first = new Button("First");
        first.relocate(300.0, 120.0);
        field = new TextField("text");
        field.setTextFormatter(new TextFormatter<>(change -> change));
        field.relocate(80.0, 300.0);
        third = new Button("Third");
        third.relocate(500.0, 400.0);
        defaultButton = new Button("Default");
        defaultButton.setDefaultButton(true);
        defaultButton.setOnAction(event -> defaultFired.incrementAndGet());
        defaultButton.relocate(20.0, 540.0);
        page = new Pane(starter, first, field, third, defaultButton);
        stage = new Stage();
        scene = new Scene(new RXOverlayPane(page), 800.0, 600.0);
        stage.setScene(scene);
        stage.show();
        page.applyCss();
        page.layout();
    }

    private record Panes(Button leftStarter, Button leftTarget, Button rightStarter, Button rightTarget,
                         TextField outside, TextField after) {
    }

    // Two panes side by side in one window, each with a start button and a
    // target, and beside them two fields and the window's default button.
    private Panes twoPanes() throws Exception {
        AtomicReference<Panes> panes = new AtomicReference<>();
        onFx(() -> {
            Button leftStarter = new Button("Left");
            Button leftTarget = new Button("Left target");
            leftTarget.relocate(40.0, 200.0);
            Button rightStarter = new Button("Right");
            Button rightTarget = new Button("Right target");
            rightTarget.relocate(40.0, 200.0);
            RXOverlayPane left = new RXOverlayPane(new Pane(leftStarter, leftTarget));
            left.setPrefSize(300.0, 600.0);
            RXOverlayPane right = new RXOverlayPane(new Pane(rightStarter, rightTarget));
            right.setPrefSize(300.0, 600.0);
            TextField outside = new TextField();
            TextField after = new TextField();
            defaultButton = new Button("Default");
            defaultButton.setDefaultButton(true);
            defaultButton.setOnAction(event -> defaultFired.incrementAndGet());
            HBox root = new HBox(left, right, new VBox(outside, after, defaultButton));
            stage = new Stage();
            scene = new Scene(root, 800.0, 600.0);
            stage.setScene(scene);
            stage.show();
            root.applyCss();
            root.layout();
            panes.set(new Panes(leftStarter, leftTarget, rightStarter, rightTarget, outside, after));
        });
        return panes.get();
    }

    private RXTour paneTour(Node target) {
        RXTour paneTour = new RXTour(
                new RXTourStep(target, "Target", "A button in the pane."),
                new RXTourStep(null, "Done", "That is all."));
        paneTour.setAnimated(false);
        paneTours.add(paneTour);
        return paneTour;
    }

    // Starts a tour in the left pane, then one in the right pane; returns the
    // right one, which has the focus.
    private RXTour startTwo(Panes panes) throws Exception {
        RXTour left = paneTour(panes.leftTarget());
        RXTour right = paneTour(panes.rightTarget());
        onFx(() -> left.start(panes.leftStarter()));
        waitUntil(() -> shownView(left) != null);
        onFx(() -> right.start(panes.rightStarter()));
        waitUntil(() -> shownView(right) != null && isInside(scene.getFocusOwner(), shownView(right)));
        return right;
    }

    // Starts a tour whose first step waits for an action of its target.
    private void startWaiting() throws Exception {
        onFx(() -> {
            tour = new RXTour(
                    new RXTourStep(first, "First", "Click it."),
                    new RXTourStep(field, "Field", "A field."),
                    new RXTourStep(third, "Third", "The third button."));
            tour.getSteps().get(0).setAdvanceOn(ActionEvent.ACTION);
            tour.setAnimated(false);
            recordEvents();
            starter.requestFocus();
            tour.start(starter);
        });
        waitUntil(() -> shownView() != null && scene.getFocusOwner() == shownView());
    }

    private void recordEvents() {
        tour.addEventFilter(RXTourEvent.ANY, event -> events.add(event.getEventType().getName()
                .substring("RX_TOUR_".length()) + " " + event.getFromIndex() + ">" + event.getToIndex()
                + (event.getReason() == null ? "" : " " + event.getReason())));
    }

    // Lets what the FX thread has queued run.
    private static void flushFx() throws Exception {
        for (int i = 0; i < 3; i++) {
            onFx(() -> {
            });
        }
    }

    // Starts the tour from the focused start button and waits for the pulse
    // that shows the step.
    private void start() throws Exception {
        onFx(() -> {
            if (stage == null) {
                setUp();
            }
            if (tour == null) {
                tour = new RXTour(
                        new RXTourStep(first, "First", "The first button."),
                        new RXTourStep(field, "Field", "A field."),
                        new RXTourStep(third, "Third", "The third button."));
                tour.setAnimated(false);
                recordEvents();
            }
            starter.requestFocus();
            tour.start(starter);
        });
        waitUntil(() -> shownView() != null && isInside(scene.getFocusOwner(), shownView()));
    }

    private void showAndWait(Runnable change) throws Exception {
        AtomicBoolean shown = new AtomicBoolean();
        onFx(() -> {
            change.run();
            scene.addPostLayoutPulseListener(new Runnable() {
                @Override
                public void run() {
                    shown.set(true);
                    scene.removePostLayoutPulseListener(this);
                }
            });
            Platform.requestNextPulse();
        });
        waitUntil(shown::get);
    }

    private MorphCard card() {
        return card(tour);
    }

    private static MorphCard card(RXTour tour) {
        for (Node child : tour.getChildrenUnmodifiable()) {
            if (child instanceof MorphCard card) {
                return card;
            }
        }
        return null;
    }

    private Parent shownView() {
        return shownView(tour);
    }

    private static Parent shownView(RXTour tour) {
        MorphCard card = tour == null ? null : card(tour);
        if (card == null) {
            return null;
        }
        for (Node slot : card.lookupAll(".content-wrapper")) {
            if (!slot.isMouseTransparent() && !((Parent) slot).getChildrenUnmodifiable().isEmpty()) {
                return (Parent) ((Parent) slot).getChildrenUnmodifiable().get(0);
            }
        }
        return null;
    }

    private Node nextButton() {
        return shownView().lookup(".next-button");
    }

    private static boolean isInside(Node node, Node ancestor) {
        for (Node n = node; n != null; n = n.getParent()) {
            if (n == ancestor) {
                return true;
            }
        }
        return false;
    }

    private boolean key(KeyCode code) {
        return fire(KeyEvent.KEY_PRESSED, code, false);
    }

    private boolean shiftTab() {
        return fire(KeyEvent.KEY_PRESSED, KeyCode.TAB, true);
    }

    // Fired at the focus owner, as the scene delivers keys. Returns whether
    // something used it: a used key does not reach the window, the end of the
    // dispatch chain.
    private boolean fire(EventType<KeyEvent> type, KeyCode code, boolean shift) {
        AtomicBoolean reached = new AtomicBoolean();
        EventHandler<KeyEvent> probe = event -> reached.set(true);
        stage.addEventHandler(type, probe);
        Node target = scene.getFocusOwner() != null ? scene.getFocusOwner() : scene.getRoot();
        Event.fireEvent(target, new KeyEvent(type, KeyEvent.CHAR_UNDEFINED, "", code, shift, false, false, false));
        stage.removeEventHandler(type, probe);
        return !reached.get();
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
