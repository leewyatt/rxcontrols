package io.github.leewyatt.rxcontrols;

import javafx.beans.InvalidationListener;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.onFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.startToolkit;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.waitPulses;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the view triggers of {@link RXReveal} in a scroll pane that is 200 pixels high: a
 * card at the top, one 400 pixels further down and one below that.
 */
public class RXRevealViewTest {

    private static final double VIEW_HEIGHT = 200.0;
    private static final double EPSILON = 1e-9;

    private Stage stage;
    private ScrollPane pane;
    private VBox content;
    private Region top;
    private Region middle;
    private Region bottom;
    private RXReveal reveal;
    private final List<Node> entered = new ArrayList<>();
    private int reports;

    @BeforeAll
    static void start() throws InterruptedException {
        startToolkit();
    }

    @AfterEach
    void closeWindow() throws Exception {
        runFx(() -> stage.close());
    }

    @Test
    void entersWhenScrolledIntoViewAndOnlyOnce() throws Exception {
        open(RXReveal.ShowTrigger.ONCE_IN_VIEW);
        awaitRest(top);
        assertEntered(top);
        runFx(() -> {
            assertUntouched(middle);
            assertUntouched(bottom);
        });
        scrollTo(300.0);
        awaitRest(middle);
        assertEntered(top, middle);
        scrollTo(0.0);
        scrollTo(300.0);
        waitPulses(100);
        assertEntered(top, middle);
    }

    @Test
    void aNodeAtTheEdgeIsTransparentUntilEnoughOfItIsInView() throws Exception {
        open(RXReveal.ShowTrigger.ONCE_IN_VIEW);
        scrollTo(220.0);
        runFx(() -> {
            assertOutOfSight(middle);
            assertTrue(middle.isVisible());
        });
        scrollTo(150.0);
        runFx(() -> assertUntouched(middle));
        scrollTo(220.0);
        runFx(() -> {
            reveal.dispose();
            assertUntouched(middle);
        });
    }

    @Test
    void styleSheetsKeepWorkingAtTheEdge() throws Exception {
        open(RXReveal.ShowTrigger.ONCE_IN_VIEW);
        Rectangle clip = new Rectangle(500.0, 500.0);
        runFx(() -> {
            stage.getScene().getStylesheets().add("data:text/css,.card:marked{-fx-opacity:0.5;}");
            middle.getStyleClass().add("card");
            middle.setClip(clip);
        });
        scrollTo(220.0);
        PseudoClass marked = PseudoClass.getPseudoClass("marked");
        runFx(() -> {
            assertOutOfSight(middle);
            middle.pseudoClassStateChanged(marked, true);
        });
        waitPulses(60);
        scrollTo(300.0);
        awaitCondition(() -> middle.getOpacity() == 0.5 && middle.getTransforms().isEmpty());
        runFx(() -> {
            assertSame(clip, middle.getClip());
            middle.pseudoClassStateChanged(marked, false);
        });
        waitPulses(60);
        runFx(() -> assertEquals(1.0, middle.getOpacity(), EPSILON));
    }

    @Test
    void aNodeKeepsItsOwnClipAtTheEdge() throws Exception {
        open(RXReveal.ShowTrigger.ONCE_IN_VIEW);
        Circle clip = new Circle(400.0);
        runFx(() -> {
            middle.setClip(clip);
            middle.layoutBoundsProperty().addListener((observable, before, bounds) ->
                    ((Circle) middle.getClip()).setRadius(bounds.getWidth()));
        });
        scrollTo(220.0);
        runFx(() -> {
            assertSame(clip, middle.getClip());
            assertOutOfSight(middle);
            middle.setMinWidth(170.0);
        });
        scrollTo(300.0);
        awaitRest(middle);
        runFx(() -> {
            assertEquals(170.0, clip.getRadius(), EPSILON);
            assertNull(clip.getClip());
        });
    }

    @Test
    void aLowThresholdHoldsStillAtTheEdge() throws Exception {
        open(RXReveal.ShowTrigger.WHILE_IN_VIEW);
        runFx(() -> {
            reveal.setViewThreshold(0.01);
            middle.setMinHeight(200.0);
        });
        scrollTo(201.0);
        waitPulses(60);
        runFx(() -> assertOutOfSight(middle));
        assertEntered(top);
    }

    @Test
    void entersEachTimeAfterItHasBeenOutOfView() throws Exception {
        open(RXReveal.ShowTrigger.EACH_TIME_IN_VIEW);
        scrollTo(300.0);
        awaitRest(middle);
        scrollTo(215.0);
        runFx(() -> assertUntouched(middle));
        scrollTo(300.0);
        waitPulses(100);
        assertEntered(top, middle);
        scrollTo(0.0);
        awaitRest(top);
        scrollTo(300.0);
        awaitRest(middle);
        assertEntered(top, middle, top, middle);
    }

    @Test
    void startsOverWhenItLeftTheViewOnTheWay() throws Exception {
        open(RXReveal.ShowTrigger.EACH_TIME_IN_VIEW);
        runFx(() -> reveal.setEnterDuration(Duration.seconds(20.0)));
        scrollTo(300.0);
        runFx(() -> assertEquals(1, middle.getTransforms().size()));
        scrollTo(0.0);
        runFx(() -> assertUntouched(middle));
        scrollTo(220.0);
        runFx(() -> assertOutOfSight(middle));
    }

    @Test
    void theEnterDelayAppliesEachTime() throws Exception {
        open(RXReveal.ShowTrigger.EACH_TIME_IN_VIEW);
        runFx(() -> reveal.setEnterDelay(Duration.millis(400.0)));
        for (int i = 0; i < 2; i++) {
            scrollTo(300.0);
            waitPulses(100);
            runFx(() -> {
                assertEquals(0.0, middle.getOpacity(), EPSILON);
                assertTrue(middle.getTransforms().isEmpty(), "the card waits");
            });
            awaitCondition(() -> middle.getTransforms().size() == 1);
            awaitCondition(() -> middle.getOpacity() == 1.0 && middle.getTransforms().isEmpty());
            scrollTo(0.0);
        }
    }

    @Test
    void entersAgainOnAPageThatComesBack() throws Exception {
        open(RXReveal.ShowTrigger.EACH_TIME_IN_VIEW);
        awaitRest(top);
        awaitReturnOfThePage();
        awaitRest(top);
        assertEntered(top, top);
        runFx(() -> reveal.setShowTrigger(RXReveal.ShowTrigger.ONCE_IN_VIEW));
        waitPulses(60);
        awaitRest(top);
        assertEntered(top, top, top);
        awaitReturnOfThePage();
        assertEntered(top, top, top);
    }

    @Test
    void aNewThresholdAppliesAtOnce() throws Exception {
        open(RXReveal.ShowTrigger.ONCE_IN_VIEW);
        scrollTo(220.0);
        runFx(() -> reveal.setViewThreshold(0.1));
        awaitRest(middle);
    }

    @Test
    void leavesWhilePartOfItIsInView() throws Exception {
        open(RXReveal.ShowTrigger.WHILE_IN_VIEW);
        scrollTo(300.0);
        awaitRest(middle);
        scrollTo(215.0);
        awaitCondition(() -> middle.getClip() != null);
        runFx(() -> assertTrue(middle.isVisible()));
        scrollTo(0.0);
        runFx(() -> assertUntouched(middle));
        scrollTo(300.0);
        awaitRest(middle);
    }

    @Test
    void scrollingDoesNotOverruleACommand() throws Exception {
        open(RXReveal.ShowTrigger.EACH_TIME_IN_VIEW);
        awaitRest(top);
        runFx(() -> reveal.hide());
        awaitCondition(() -> !top.isVisible() && !middle.isVisible());
        scrollTo(300.0);
        waitPulses(100);
        runFx(() -> {
            assertFalse(middle.isVisible());
            reveal.show();
        });
        waitPulses(60);
        awaitRest(middle);
        int count = onFx(entered::size);
        waitPulses(100);
        runFx(() -> {
            assertUntouched(middle);
            assertEquals(count, entered.size(), "the command has shown it, it does not enter once more");
        });
    }

    @Test
    void nodesOutOfViewTakeNoTurn() throws Exception {
        open(RXReveal.ShowTrigger.MANUAL);
        runFx(() -> {
            reveal.setStaggerDelay(Duration.millis(400.0));
            reveal.hide();
        });
        waitPulses(100);
        runFx(() -> assertEquals(1, top.getTransforms().size(), "the card in view does not wait for the others"));
    }

    @Test
    void theEntranceCanBePlayedAgain() throws Exception {
        open(RXReveal.ShowTrigger.ONCE_IN_VIEW);
        awaitRest(top);
        runFx(() -> reveal.playEntrance());
        awaitCondition(() -> entered.size() == 2);
        awaitRest(top);
        scrollTo(300.0);
        awaitRest(middle);
        assertEntered(top, top, middle);
    }

    @Test
    void theEntranceIsReportedWhenTheFirstNodesHaveArrived() throws Exception {
        open(RXReveal.ShowTrigger.ONCE_IN_VIEW);
        awaitRest(top);
        runFx(() -> {
            assertEquals(0, reports, "nobody has asked for the first entrance");
            reveal.playEntrance();
            assertEquals(0, reports);
        });
        awaitCondition(() -> reports == 1);
        runFx(() -> assertUntouched(top));
        scrollTo(300.0);
        awaitRest(middle);
        waitPulses(30);
        runFx(() -> assertEquals(1, reports));
    }

    @Test
    void nodesThatFollowDoNotHoldUpTheReport() throws Exception {
        open(RXReveal.ShowTrigger.ONCE_IN_VIEW);
        awaitRest(top);
        List<Boolean> middleMoving = new ArrayList<>();
        runFx(() -> {
            reveal.setEnterDuration(Duration.millis(800.0));
            reveal.setOnShown(event -> middleMoving.add(!middle.getTransforms().isEmpty()));
            reveal.playEntrance();
        });
        awaitCondition(() -> !top.getTransforms().isEmpty());
        scrollTo(300.0);
        awaitRest(middle);
        waitPulses(30);
        runFx(() -> assertEquals(List.of(true), middleMoving));
    }

    @Test
    void aNodeThatLeavesAgainDoesNotHoldUpTheReport() throws Exception {
        open(RXReveal.ShowTrigger.WHILE_IN_VIEW);
        List<Boolean> topMoving = new ArrayList<>();
        runFx(() -> {
            // A node with the focus would stay in view.
            pane.requestFocus();
            ((Region) content.getChildren().get(1)).setMinHeight(0.0);
            reveal.setEnterDuration(Duration.millis(300.0));
            reveal.setExitDuration(Duration.millis(900.0));
            reveal.setStaggerDelay(Duration.millis(400.0));
            reveal.setOnShown(event -> topMoving.add(!top.getTransforms().isEmpty()));
        });
        waitPulses(1000);
        runFx(() -> reveal.playEntrance());
        awaitCondition(() -> !top.getTransforms().isEmpty());
        awaitCondition(() -> top.getTransforms().isEmpty());
        scrollTo(85.0);
        awaitCondition(() -> !topMoving.isEmpty());
        waitPulses(1000);
        runFx(() -> assertEquals(List.of(true), topMoving));
    }

    @Test
    void theEntranceIsNotReportedWhileNothingIsInView() throws Exception {
        open(RXReveal.ShowTrigger.ONCE_IN_VIEW);
        awaitRest(top);
        scrollTo(150.0);
        runFx(() -> reveal.playEntrance());
        waitPulses(100);
        runFx(() -> assertEquals(0, reports));
        scrollTo(300.0);
        awaitCondition(() -> reports == 1);
        runFx(() -> assertUntouched(middle));
    }

    @Test
    void aCommandCanOvertakeAnEntranceThatWaits() throws Exception {
        open(RXReveal.ShowTrigger.ONCE_IN_VIEW);
        awaitRest(top);
        scrollTo(220.0);
        runFx(() -> reveal.playEntrance());
        waitPulses(60);
        runFx(() -> {
            assertOutOfSight(middle);
            assertEquals(0, reports);
            reveal.show();
        });
        awaitCondition(() -> reports == 1);
        runFx(() -> assertUntouched(middle));
    }

    @Test
    void aNodeWithTheFocusIsInView() throws Exception {
        open(RXReveal.ShowTrigger.WHILE_IN_VIEW);
        scrollTo(215.0);
        runFx(() -> assertOutOfSight(middle));
        runFx(() -> ((VBox) middle).getChildren().get(0).requestFocus());
        awaitRest(middle);
    }

    @Test
    void aNodeThatShowsNoFocusIsInViewToo() throws Exception {
        open(RXReveal.ShowTrigger.ONCE_IN_VIEW);
        Region before = new Region();
        Region inside = new Region();
        runFx(() -> {
            before.setFocusTraversable(true);
            inside.setFocusTraversable(true);
            ((VBox) top).getChildren().add(before);
            ((VBox) middle).getChildren().add(inside);
            before.requestFocus();
        });
        scrollTo(215.0);
        // Until nothing else asks for a pulse.
        waitPulses(300);
        runFx(() -> {
            assertOutOfSight(middle);
            inside.requestFocus();
        });
        awaitRest(middle);
    }

    @Test
    void aNodeHigherThanTheViewportEnters() throws Exception {
        open(RXReveal.ShowTrigger.ONCE_IN_VIEW);
        runFx(() -> {
            middle.setMinHeight(2000.0);
            reveal.setViewThreshold(1.0);
        });
        scrollTo(500.0);
        awaitRest(middle);
        assertEntered(top, middle);
    }

    @Test
    void nodesTheApplicationHasHiddenStayHidden() throws Exception {
        open(RXReveal.ShowTrigger.EACH_TIME_IN_VIEW);
        runFx(() -> middle.setVisible(false));
        scrollTo(300.0);
        waitPulses(100);
        runFx(() -> assertFalse(middle.isVisible()));
    }

    @Test
    void nodesTheApplicationHidesWhileTheyWaitStayHidden() throws Exception {
        open(RXReveal.ShowTrigger.ONCE_IN_VIEW);
        scrollTo(220.0);
        runFx(() -> {
            assertOutOfSight(middle);
            middle.setVisible(false);
            reveal.getNodes().setAll(top, bottom);
            assertFalse(middle.isVisible());
            assertNull(middle.getClip());
        });
    }

    @Test
    void nodesTheApplicationHidesOnTheirWayOutStayHidden() throws Exception {
        open(RXReveal.ShowTrigger.WHILE_IN_VIEW);
        scrollTo(300.0);
        awaitRest(middle);
        scrollTo(215.0);
        runFx(() -> {
            assertEquals(1, middle.getTransforms().size(), "on its way out");
            middle.setVisible(false);
        });
        awaitCondition(() -> middle.getTransforms().isEmpty());
        runFx(() -> assertFalse(middle.isVisible()));
    }

    @Test
    void withoutAnimationTheNodesAreLeftAlone() throws Exception {
        open(RXReveal.ShowTrigger.EACH_TIME_IN_VIEW);
        runFx(() -> reveal.setAnimated(false));
        scrollTo(220.0);
        runFx(() -> assertUntouched(middle));
        runFx(() -> reveal.setAnimated(true));
        waitPulses(60);
        runFx(() -> assertUntouched(middle));
    }

    @Test
    void aCommandShowsWhatWaitsAtTheEdge() throws Exception {
        open(RXReveal.ShowTrigger.WHILE_IN_VIEW);
        scrollTo(215.0);
        runFx(() -> {
            assertOutOfSight(middle);
            reveal.show();
        });
        waitPulses(60);
        awaitRest(middle);
        waitPulses(100);
        runFx(() -> assertUntouched(middle));
    }

    @Test
    void goingBackToManualEndsAnExit() throws Exception {
        open(RXReveal.ShowTrigger.WHILE_IN_VIEW);
        scrollTo(300.0);
        awaitRest(middle);
        scrollTo(215.0);
        runFx(() -> {
            assertEquals(1, middle.getTransforms().size(), "on its way out");
            reveal.setShowTrigger(RXReveal.ShowTrigger.MANUAL);
            assertUntouched(middle);
        });
    }

    @Test
    void goingBackToManualShowsWhatWasWaiting() throws Exception {
        open(RXReveal.ShowTrigger.ONCE_IN_VIEW);
        scrollTo(220.0);
        runFx(() -> {
            assertOutOfSight(middle);
            reveal.setShowTrigger(RXReveal.ShowTrigger.MANUAL);
            assertUntouched(middle);
        });
    }

    // ==================== Helpers ====================

    private void open(RXReveal.ShowTrigger trigger) throws Exception {
        runFx(() -> {
            top = card();
            middle = card();
            bottom = card();
            content = new VBox(top, space(), middle, space(), bottom, space());
            pane = new ScrollPane(content);
            pane.setPadding(Insets.EMPTY);
            pane.setStyle("-fx-background-insets: 0; -fx-padding: 0;");
            pane.setVbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            pane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
            for (Region card : List.of(top, middle, bottom)) {
                card.getTransforms().addListener((InvalidationListener) list -> {
                    if (!card.getTransforms().isEmpty() && (entered.isEmpty() || !moving.contains(card))) {
                        moving.add(card);
                        entered.add(card);
                    } else if (card.getTransforms().isEmpty()) {
                        moving.remove(card);
                    }
                });
            }
            reveal = new RXReveal(top, middle, bottom);
            reveal.setShowTrigger(trigger);
            reveal.setOnShown(event -> reports++);
            stage = new Stage();
            stage.setScene(new Scene(pane, 200.0, VIEW_HEIGHT));
            stage.show();
        });
        waitPulses(60);
    }

    private final List<Node> moving = new ArrayList<>();

    private static Region card() {
        VBox card = new VBox(new Button("Open"));
        card.setMinHeight(100.0);
        card.setMaxHeight(Region.USE_COMPUTED_SIZE);
        return card;
    }

    private static Region space() {
        Region space = new Region();
        space.setMinHeight(300.0);
        return space;
    }

    private void scrollTo(double offset) throws Exception {
        runFx(() -> {
            stage.getScene().getRoot().layout();
            pane.setVvalue(offset / (content.getHeight() - VIEW_HEIGHT));
        });
        waitPulses(60);
    }

    private void awaitReturnOfThePage() throws Exception {
        runFx(() -> stage.getScene().setRoot(new VBox()));
        waitPulses(30);
        runFx(() -> stage.getScene().setRoot(pane));
        waitPulses(60);
    }

    private void assertEntered(Node... expected) throws Exception {
        runFx(() -> assertEquals(Arrays.asList(expected), entered));
    }

    private void awaitRest(Node node) throws Exception {
        awaitCondition(() -> entered.contains(node) && node.isVisible() && node.getOpacity() == 1.0
                && node.getTransforms().isEmpty());
    }

    private static void awaitCondition(Callable<Boolean> condition) throws Exception {
        long end = System.nanoTime() + 5_000_000_000L;
        while (!onFx(condition)) {
            assertTrue(System.nanoTime() < end, "the condition is not met in time");
            waitPulses(10);
        }
    }

    private static void assertUntouched(Node node) {
        assertTrue(node.isVisible());
        assertEquals(1.0, node.getOpacity(), EPSILON);
        assertTrue(node.getTransforms().isEmpty());
        assertNull(node.getClip());
    }

    private static void assertOutOfSight(Node node) {
        assertEquals(1.0, node.getOpacity(), EPSILON, "style sheets must not find our value");
        assertTrue(node.getTransforms().isEmpty());
        assertNotNull(node.getClip());
        assertFalse(node.contains(1.0, 1.0), "nobody clicks what cannot be seen");
        assertEquals(node.getLayoutBounds(), node.getBoundsInLocal(), "applications scroll to these");
    }
}
