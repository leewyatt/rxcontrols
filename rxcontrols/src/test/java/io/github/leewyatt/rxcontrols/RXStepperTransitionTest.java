package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.animation.page.AnimFlash;
import io.github.leewyatt.rxcontrols.skins.RXStepperSkin;
import javafx.event.Event;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static io.github.leewyatt.rxcontrols.RXStepTest.fx;
import static io.github.leewyatt.rxcontrols.RXStepperVerticalTest.rows;
import static io.github.leewyatt.rxcontrols.RXStepperVerticalTest.wrapper;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the content animations of {@link RXStepperSkin} in a real window,
 * horizontal and vertical: which moves animate, what the leaving content may
 * still receive while it moves, the height while an overlay covers preserved
 * contents, a key pressed meanwhile, wrapping content after a vertical move,
 * an interrupted vertical move, and replacement or disposal in the middle of
 * an animation.
 *
 * <p>Tagged {@code "ui"} so a headless run can exclude it
 * ({@code -DexcludedGroups=ui}).</p>
 */
@Tag("ui")
public class RXStepperTransitionTest {

    private static final Duration LONG = Duration.seconds(10.0);

    private Stage stage;

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    @AfterEach
    public void hideWindow() throws InterruptedException {
        fx(() -> {
            if (stage != null) {
                stage.hide();
                stage = null;
            }
        });
    }

    // ==================== Playing ====================

    @Test
    public void movingAnimatesAndTheLeavingContentTakesNoClicks() throws Exception {
        Region[] pages = pages(3);
        fx(() -> {
            RXStepper stepper = stepper(pages);
            stepper.setAnimationDuration(LONG);
            show(stepper);
            Parent content = content(stepper);
            assertEquals(1, content.getChildrenUnmodifiable().size(), "the first fill does not animate");

            stepper.next();
            assertTrue(isInside(pages[0], content), "the leaving content stays while it moves out");
            assertTrue(isInside(pages[1], content));
            assertTrue(pages[0].getParent().isMouseTransparent());
            assertFalse(pages[1].getParent().isMouseTransparent());
            assertFalse(pages[0].isMouseTransparent(), "the application's node is left alone");

            stepper.next();
            assertNull(pages[0].getParent(), "a new move settles the one before");
            assertTrue(pages[1].getParent().isMouseTransparent());
            assertFalse(pages[2].getParent().isMouseTransparent());
            assertEquals(2, content.getChildrenUnmodifiable().size());
        });
    }

    @Test
    public void theAnimationEndsWithTheNewContentAlone() throws Exception {
        Region[] pages = pages(2);
        RXStepper[] stepper = new RXStepper[1];
        fx(() -> {
            stepper[0] = stepper(pages);
            stepper[0].setAnimationDuration(Duration.millis(80.0));
            show(stepper[0]);
            stepper[0].next();
            assertNotNull(pages[0].getParent());
        });
        PulseTestSupport.waitPulses(600);
        fx(() -> {
            assertNull(pages[0].getParent());
            Parent wrapper = pages[1].getParent();
            assertTrue(wrapper.isVisible());
            assertFalse(wrapper.isMouseTransparent());
            assertEquals(0.0, wrapper.getTranslateX(), 1e-9);
            assertEquals(1, content(stepper[0]).getChildrenUnmodifiable().size());
        });
    }

    @Test
    public void preservedContentIsHiddenAndClickableAgainAfterTheAnimation() throws Exception {
        Region[] pages = pages(2);
        fx(() -> {
            RXStepper stepper = stepper(pages);
            stepper.setPreserveContent(true);
            stepper.setAnimationDuration(Duration.millis(80.0));
            show(stepper);
            stepper.next();
            assertTrue(pages[0].getParent().isMouseTransparent());
        });
        PulseTestSupport.waitPulses(600);
        fx(() -> {
            Parent wrapper = pages[0].getParent();
            assertNotNull(wrapper);
            assertFalse(wrapper.isVisible());
            assertFalse(wrapper.isManaged());
            assertFalse(wrapper.isMouseTransparent());
            assertTrue(pages[1].getParent().isVisible());
        });
    }

    @Test
    public void anOverlayOverPreservedContentLeavesTheHeightAlone() throws Exception {
        fx(() -> {
            RXStepper stepper = stepper(pages(2));
            stepper.setPreserveContent(true);
            stepper.setContentAnimation(new AnimFlash());
            stepper.setAnimationDuration(LONG);
            show(stepper);
            Parent root = stepper.getParent();
            content(stepper).setStyle("-fx-padding: 12 0 0 0;");
            root.applyCss();
            root.layout();
            double height = stepper.getHeight();
            stepper.next();
            assertTrue(content(stepper).getChildrenUnmodifiable().stream().anyMatch(Rectangle.class::isInstance),
                    "the flash lays its overlay over the pages");
            root.layout();
            assertEquals(height, stepper.getHeight(), 1e-9);
        });
    }

    @Test
    public void movesThatDoNotAnimateSwitchAtOnce() throws Exception {
        List<Consumer<RXStepper>> settings = new ArrayList<>();
        settings.add(stepper -> stepper.setAnimated(false));
        settings.add(stepper -> stepper.setContentAnimation(null));
        settings.add(stepper -> stepper.setAnimationDuration(null));
        settings.add(stepper -> stepper.setAnimationDuration(Duration.ZERO));
        settings.add(stepper -> stepper.setAnimationDuration(Duration.millis(-5.0)));
        settings.add(stepper -> stepper.setAnimationDuration(Duration.UNKNOWN));
        settings.add(stepper -> stepper.setAnimationDuration(Duration.INDEFINITE));
        for (int i = 0; i < settings.size(); i++) {
            Consumer<RXStepper> setting = settings.get(i);
            int index = i;
            fx(() -> {
                Region[] pages = pages(2);
                RXStepper stepper = stepper(pages);
                stepper.setAnimationDuration(LONG);
                setting.accept(stepper);
                show(stepper);
                stepper.next();
                assertNull(pages[0].getParent(), "setting " + index);
                assertTrue(isInside(pages[1], content(stepper)), "setting " + index);
                stage.hide();
            });
        }
    }

    @Test
    public void listChangesDoNotAnimate() throws Exception {
        Region[] pages = pages(3);
        fx(() -> {
            RXStepper stepper = stepper(pages);
            stepper.setAnimationDuration(LONG);
            show(stepper);
            stepper.goTo(1);
            stepper.goTo(2);
            stepper.goTo(1);
            stepper.goTo(2);
            stepper.getSteps().remove(2);
            assertNull(pages[2].getParent());
            assertNull(pages[0].getParent());
            assertTrue(isInside(pages[1], content(stepper)));
            assertEquals(1, content(stepper).getChildrenUnmodifiable().size());
            assertFalse(pages[1].getParent().isMouseTransparent());
        });
    }

    // ==================== Keys during the animation ====================

    @Test
    public void aKeyEndsTheAnimationBeforeAnythingActsOnIt() throws Exception {
        List<String> fired = new ArrayList<>();
        fx(() -> {
            Button leavingDefault = new Button("Save");
            leavingDefault.setDefaultButton(true);
            leavingDefault.setOnAction(event -> fired.add("leaving default button"));
            Region[] pages = {new VBox(leavingDefault), new VBox(new Button("Next page"))};
            RXStepper stepper = stepper(pages);
            stepper.setAnimationDuration(LONG);
            TextField outside = new TextField();
            stage = new Stage();
            stage.setScene(new Scene(new VBox(outside, stepper), 600.0, 400.0));
            stage.show();
            outside.requestFocus();

            stepper.next();
            assertNotNull(pages[0].getParent());
            Node owner = stage.getScene().getFocusOwner();
            Event.fireEvent(owner, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER,
                    false, false, false, false));
            assertEquals(List.of(), fired, "the default button of the leaving content");
            assertNull(pages[0].getParent());
            assertFalse(pages[1].getParent().isMouseTransparent());

            // Back on the first step, its default button answers Enter again.
            stepper.setAnimated(false);
            stepper.previous();
            Event.fireEvent(owner, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER,
                    false, false, false, false));
            assertEquals(List.of("leaving default button"), fired);
        });
    }

    // ==================== Vertical ====================

    @Test
    public void verticalMoveFoldsTheOldContentAndUnfoldsTheNew() throws Exception {
        Region[] pages = pages(2);
        fx(() -> {
            RXStepper stepper = stepper(pages);
            stepper.setOrientation(Orientation.VERTICAL);
            stepper.setAnimationDuration(LONG);
            show(stepper);
            List<Parent> rows = rows(stepper);
            Region leaving = wrapper(rows.get(0));
            Region arriving = wrapper(rows.get(1));

            stepper.next();
            stage.getScene().getRoot().layout();
            assertSame(leaving, pages[0].getParent(), "folding content stays until folded");
            assertTrue(leaving.isMouseTransparent());
            assertEquals(100.0, leaving.getHeight(), 1.0);
            assertSame(arriving, pages[1].getParent());
            assertTrue(arriving.isVisible());
            assertFalse(arriving.isMouseTransparent());
            assertEquals(0.0, arriving.getHeight(), 1.0, "unfolds from nothing");
            assertNotNull(arriving.getClip());
            assertEquals(100.0, pages[1].getHeight(), 1.0, "the content keeps its own height");
        });
    }

    @Test
    public void verticalMoveEndsWithTheNewContentOpen() throws Exception {
        Region[] pages = pages(2);
        RXStepper[] stepper = new RXStepper[1];
        fx(() -> {
            stepper[0] = stepper(pages);
            stepper[0].setOrientation(Orientation.VERTICAL);
            stepper[0].setAnimationDuration(Duration.millis(80.0));
            show(stepper[0]);
            stepper[0].next();
        });
        PulseTestSupport.waitPulses(600);
        fx(() -> {
            List<Parent> rows = rows(stepper[0]);
            assertNull(pages[0].getParent());
            assertFalse(wrapper(rows.get(0)).isVisible());
            Region open = wrapper(rows.get(1));
            assertEquals(100.0, open.getHeight(), 1.0);
            assertNull(open.getClip());
            assertFalse(open.isMouseTransparent());
            assertFalse(wrapper(rows.get(0)).isMouseTransparent());
        });
    }

    @Test
    public void wrappingContentStaysWholeAfterTheVerticalMove() throws Exception {
        Label text = new Label("The content of the first step is a long sentence that has to wrap"
                + " onto a second line in a narrow vertical stepper.");
        text.setWrapText(true);
        RXStepper[] stepper = new RXStepper[1];
        fx(() -> {
            stepper[0] = stepper(pages(2));
            stepper[0].getSteps().get(0).setContent(new VBox(text));
            stepper[0].setOrientation(Orientation.VERTICAL);
            stepper[0].setAnimationDuration(Duration.millis(80.0));
            stepper[0].setPrefWidth(380.0);
            stepper[0].setMaxWidth(380.0);
            show(stepper[0]);
            stepper[0].next();
        });
        PulseTestSupport.waitPulses(300);
        fx(() -> stepper[0].previous());
        PulseTestSupport.waitPulses(600);
        fx(() -> {
            assertTrue(text.prefHeight(text.getWidth()) > text.prefHeight(-1) + 1.0, "the text wraps at its width");
            assertEquals(text.prefHeight(text.getWidth()), text.getHeight(), 1.0,
                    "the open content keeps its wrapped height once the move ends");
        });
    }

    @Test
    public void anInterruptedVerticalMoveGoesOnFromWhereTheRowsStand() throws Exception {
        Region[] pages = pages(2);
        RXStepper[] stepper = new RXStepper[1];
        fx(() -> {
            stepper[0] = stepper(pages);
            stepper[0].setOrientation(Orientation.VERTICAL);
            stepper[0].setAnimationDuration(Duration.seconds(2.0));
            show(stepper[0]);
            stepper[0].next();
        });
        PulseTestSupport.waitPulses(500);
        fx(() -> {
            Parent root = stage.getScene().getRoot();
            Region first = wrapper(rows(stepper[0]).get(0));
            Region second = wrapper(rows(stepper[0]).get(1));
            root.layout();
            double firstBefore = first.getHeight();
            double secondBefore = second.getHeight();
            assertTrue(firstBefore > 5.0 && firstBefore < 95.0, "mid-way: " + firstBefore);

            stepper[0].previous();
            root.layout();
            assertEquals(firstBefore, first.getHeight(), 1.0, "no jump when the move turns back");
            assertEquals(secondBefore, second.getHeight(), 1.0);
            assertFalse(first.isMouseTransparent());
            assertTrue(second.isMouseTransparent());
        });
    }

    @Test
    public void aSqueezedRowMovesAtTheHeightItSettlesAt() throws Exception {
        Region[] pages = pages(2);
        for (Region page : pages) {
            page.setMinHeight(40.0);
        }
        RXStepper[] stepper = new RXStepper[1];
        double[] settled = new double[1];
        fx(() -> {
            stepper[0] = stepper(pages);
            stepper[0].setOrientation(Orientation.VERTICAL);
            stepper[0].setAnimated(false);
            show(stepper[0]);
            Parent root = stage.getScene().getRoot();
            root.layout();
            // 40 px short of the open row: the open content settles at 60 of its 100.
            stepper[0].setMaxHeight(stepper[0].getHeight() - 40.0);
            stepper[0].next();
            root.layout();
            settled[0] = pages[1].getHeight();
            assertEquals(60.0, settled[0], 1.0);
            stepper[0].setAnimated(true);
            stepper[0].setAnimationDuration(Duration.seconds(2.0));
            stepper[0].previous();
        });
        PulseTestSupport.waitPulses(500);
        fx(() -> {
            stage.getScene().getRoot().layout();
            assertTrue(wrapper(rows(stepper[0]).get(0)).getClip() != null, "still moving");
            assertEquals(settled[0], pages[0].getHeight(), 1.0, "the unfolding content");
            assertEquals(settled[0], pages[1].getHeight(), 1.0, "the folding content");
            Parent last = rows(stepper[0]).get(1);
            assertTrue(last.getBoundsInParent().getMaxY() <= stepper[0].getHeight() + 1.0,
                    "the rows stay inside the stepper: " + last.getBoundsInParent().getMaxY()
                            + " of " + stepper[0].getHeight());
        });
    }

    @Test
    public void contentWithRoomMovesAtItsOwnHeight() throws Exception {
        Region[] pages = pages(2);
        pages[0].setMinHeight(40.0);
        pages[1].setPrefHeight(50.0);
        pages[1].setMinHeight(20.0);
        RXStepper[] stepper = new RXStepper[1];
        fx(() -> {
            stepper[0] = stepper(pages);
            stepper[0].setOrientation(Orientation.VERTICAL);
            stepper[0].setAnimated(false);
            show(stepper[0]);
            stepper[0].next();
            stepper[0].setAnimated(true);
            stepper[0].setAnimationDuration(Duration.seconds(2.0));
            stepper[0].previous();
        });
        PulseTestSupport.waitPulses(500);
        fx(() -> {
            stage.getScene().getRoot().layout();
            assertTrue(wrapper(rows(stepper[0]).get(0)).getClip() != null, "still moving");
            assertEquals(100.0, pages[0].getHeight(), 1.0, "the unfolding content");
            assertEquals(50.0, pages[1].getHeight(), 1.0, "the folding content");
        });
    }

    @Test
    public void aKeyEndsTheVerticalMoveFirst() throws Exception {
        List<String> fired = new ArrayList<>();
        fx(() -> {
            Button leavingDefault = new Button("Save");
            leavingDefault.setDefaultButton(true);
            leavingDefault.setOnAction(event -> fired.add("leaving default button"));
            Region[] pages = {new VBox(leavingDefault), new VBox(new Button("Next page"))};
            RXStepper stepper = stepper(pages);
            stepper.setOrientation(Orientation.VERTICAL);
            stepper.setAnimationDuration(LONG);
            TextField outside = new TextField();
            stage = new Stage();
            stage.setScene(new Scene(new VBox(outside, stepper), 600.0, 400.0));
            stage.show();
            outside.requestFocus();

            stepper.next();
            assertNotNull(pages[0].getParent());
            Event.fireEvent(outside, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER,
                    false, false, false, false));
            assertEquals(List.of(), fired);
            assertNull(pages[0].getParent());
            stage.getScene().getRoot().layout();
            Region open = wrapper(rows(stepper).get(1));
            assertEquals(pages[1].getHeight(), open.getHeight(), 1.0);
            assertNull(open.getClip());
        });
    }

    @Test
    public void verticalMovesThatDoNotAnimateSwitchAtOnce() throws Exception {
        List<Consumer<RXStepper>> settings = new ArrayList<>();
        settings.add(stepper -> stepper.setAnimated(false));
        settings.add(stepper -> stepper.setAnimationDuration(Duration.ZERO));
        settings.add(stepper -> stepper.setAnimationDuration(Duration.INDEFINITE));
        for (Consumer<RXStepper> setting : settings) {
            fx(() -> {
                Region[] pages = pages(2);
                RXStepper stepper = stepper(pages);
                stepper.setOrientation(Orientation.VERTICAL);
                stepper.setAnimationDuration(LONG);
                setting.accept(stepper);
                show(stepper);
                stepper.next();
                assertNull(pages[0].getParent());
                stepper.getSteps().remove(1);
                assertNull(pages[1].getParent(), "a list change does not animate either");
                assertSame(wrapper(rows(stepper).get(0)), pages[0].getParent());
                stage.hide();
            });
        }
    }

    // ==================== Replacement and disposal ====================

    @Test
    public void disposalDuringTheAnimationGivesEveryContentBack() throws Exception {
        Region[] pages = pages(2);
        fx(() -> {
            RXStepper stepper = stepper(pages);
            stepper.setAnimationDuration(LONG);
            show(stepper);
            stepper.next();
            stepper.getSkin().dispose();
            assertNull(pages[0].getParent());
            assertNull(pages[1].getParent());
            assertEquals(0.0, pages[1].getTranslateX(), 1e-9);
        });
    }

    @Test
    public void replacementDuringTheAnimationShowsTheCurrentContent() throws Exception {
        Region[] pages = pages(2);
        fx(() -> {
            RXStepper stepper = stepper(pages);
            stepper.setAnimationDuration(LONG);
            show(stepper);
            stepper.next();
            stepper.setSkin(new ReplacementSkin(stepper));
            stepper.applyCss();
            stepper.layout();
            List<Node> contents = new ArrayList<>(stepper.lookupAll(".rx-stepper > .content"));
            assertEquals(1, contents.size());
            assertNull(pages[0].getParent());
            assertTrue(isInside(pages[1], (Parent) contents.get(0)));
            assertSame(contents.get(0), pages[1].getParent().getParent());
            assertFalse(pages[1].getParent().isMouseTransparent());
        });
    }

    // ==================== Helpers ====================

    /** A skin of another class, so setSkin installs it instead of keeping the first. */
    private static final class ReplacementSkin extends RXStepperSkin {
        ReplacementSkin(RXStepper control) {
            super(control);
        }
    }

    private void show(RXStepper stepper) {
        stage = new Stage();
        stage.setScene(new Scene(new VBox(stepper), 600.0, 400.0));
        stage.show();
    }

    private static Region[] pages(int count) {
        Region[] pages = new Region[count];
        for (int i = 0; i < count; i++) {
            Region page = new Region();
            page.setPrefSize(200.0, 100.0);
            pages[i] = page;
        }
        return pages;
    }

    private static RXStepper stepper(Region[] pages) {
        RXStepper stepper = new RXStepper();
        for (int i = 0; i < pages.length; i++) {
            RXStep step = new RXStep("Step " + (i + 1));
            step.setContent(pages[i]);
            stepper.getSteps().add(step);
        }
        return stepper;
    }

    private static Parent content(RXStepper stepper) {
        return (Parent) stepper.lookup(".rx-stepper > .content");
    }

    private static boolean isInside(Node node, Parent ancestor) {
        for (Parent parent = node.getParent(); parent != null; parent = parent.getParent()) {
            if (parent == ancestor) {
                return true;
            }
        }
        return false;
    }
}
