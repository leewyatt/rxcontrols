package io.github.leewyatt.rxcontrols;

import javafx.animation.AnimationTimer;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.transform.Rotate;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.onFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.startToolkit;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.waitPulses;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the commands of {@link RXReveal}: what the nodes look like on the way and at rest,
 * what happens when a command arrives on the way, and what is left on the nodes.
 */
public class RXRevealTest {

    private static final double EPSILON = 1e-9;

    private Stage stage;
    private HBox row;
    private RXReveal reveal;
    private final List<String> events = new ArrayList<>();
    private final List<double[]> frames = new ArrayList<>();
    private AnimationTimer recorder;

    @BeforeAll
    static void start() throws InterruptedException {
        startToolkit();
    }

    @AfterEach
    void closeWindow() throws Exception {
        runFx(() -> {
            if (recorder != null) {
                recorder.stop();
            }
            if (stage != null) {
                stage.close();
            }
        });
    }

    // ==================== Entrance and exit ====================

    @Test
    void entersWithoutAnyCommand() throws Exception {
        open(0);
        Label card = onFx(() -> {
            Label label = new Label("Card");
            listen(new RXReveal(label));
            row.getChildren().add(label);
            return label;
        });
        awaitCondition(() -> card.getTransforms().size() == 1);
        awaitCondition(() -> card.getTransforms().isEmpty());
        runFx(() -> {
            assertAtRest(card);
            assertEquals(List.of(), events, "only commands are reported");
        });
    }

    @Test
    void entersInOrderAndLeavesNothingBehind() throws Exception {
        open(4);
        record(() -> reveal.playEntrance());
        awaitEvent("shown");
        runFx(() -> {
            int[] starts = new int[4];
            for (int i = 0; i < 4; i++) {
                int card = i;
                assertEquals(0.0, frames.get(1)[card], EPSILON, "nothing shows before the entrance");
                starts[i] = firstFrame(frame -> frame[card] > 0.0);
                assertTrue(starts[i] > 0);
                assertTrue(i == 0 || starts[i] > starts[i - 1], "card " + i + " starts after its neighbor");
            }
            assertNoSteps();
            row.getChildren().forEach(RXRevealTest::assertAtRest);
            assertEquals(List.of("shown"), events);
        });
    }

    @Test
    void entersInOrderOnAPageThatSlidesIn() throws Exception {
        open(3);
        runFx(() -> reveal.setShowTrigger(RXReveal.ShowTrigger.MANUAL));
        record(() -> {
            row.setTranslateX(2000.0);
            reveal.playEntrance();
        });
        awaitEvent("shown");
        runFx(() -> {
            int first = firstFrame(frame -> frame[0] > 0.0);
            int last = firstFrame(frame -> frame[2] > 0.0);
            assertTrue(first > 0 && first < last);
        });
    }

    @Test
    void hidesInReverseAndKeepsThePlace() throws Exception {
        open(3);
        double[] places = onFx(this::places);
        record(() -> reveal.hide());
        runFx(() -> {
            assertFalse(reveal.isShowing());
            assertTrue(row.getChildren().get(0).isVisible());
        });
        awaitEvent("hidden");
        runFx(() -> {
            int last = firstFrame(frame -> frame[2] < 1.0);
            int first = firstFrame(frame -> frame[0] < 1.0);
            assertTrue(last < first, "the last card leaves first");
            row.applyCss();
            row.layout();
            for (int i = 0; i < 3; i++) {
                Node card = row.getChildren().get(i);
                assertFalse(card.isVisible());
                assertTrue(card.isManaged());
                assertEquals(1.0, card.getOpacity(), EPSILON);
                assertTrue(card.getTransforms().isEmpty());
                assertEquals(places[i], card.getLayoutX(), EPSILON);
            }
        });
    }

    @Test
    void turnsRoundOnTheWay() throws Exception {
        open(4);
        runFx(() -> reveal.setStaggerDelay(Duration.millis(200.0)));
        record(() -> reveal.playEntrance());
        awaitCondition(() -> row.getChildren().get(0).getTransforms().size() == 1);
        waitPulses(80);
        runFx(() -> reveal.hide());
        awaitEvent("hidden");
        runFx(() -> {
            assertNoSteps();
            assertEquals(-1, firstFrame(frame -> frame[3] > 0.0), "a card that had not started never shows");
            assertEquals(List.of("hidden"), events, "the entrance was overtaken");
            row.getChildren().forEach(card -> assertFalse(card.isVisible()));
        });
    }

    @Test
    void theLastOfManyCommandsWins() throws Exception {
        open(4);
        for (int i = 0; i < 4; i++) {
            runFx(() -> reveal.toggle());
            waitPulses(50);
        }
        runFx(() -> reveal.show());
        awaitCondition(() -> row.getChildren().stream().allMatch(card -> card.getTransforms().isEmpty()));
        waitPulses(100);
        runFx(() -> {
            assertTrue(reveal.isShowing());
            row.getChildren().forEach(RXRevealTest::assertAtRest);
        });
    }

    @Test
    void repeatedCommandsDoNothing() throws Exception {
        open(2);
        runFx(() -> {
            reveal.show();
            assertEquals(List.of(), events);
            reveal.hide();
        });
        awaitEvent("hidden");
        runFx(() -> {
            reveal.hide();
            assertEquals(List.of("hidden"), events);
        });
    }

    @Test
    void theEntranceStartsOverOnTheWay() throws Exception {
        open(3);
        runFx(() -> reveal.playEntrance());
        awaitCondition(() -> row.getChildren().get(1).getTransforms().size() == 1);
        runFx(() -> reveal.playEntrance());
        waitPulses(30);
        runFx(() -> assertEquals(0.0, row.getChildren().get(2).getOpacity(), EPSILON));
        awaitEvent("shown");
        runFx(() -> {
            row.getChildren().forEach(RXRevealTest::assertAtRest);
            assertEquals(List.of("shown"), events);
        });
    }

    @Test
    void theFirstNodeWaitsForTheEnterDelay() throws Exception {
        open(2);
        runFx(() -> reveal.setEnterDelay(Duration.millis(400.0)));
        long start = System.nanoTime();
        record(() -> reveal.playEntrance());
        awaitCondition(() -> row.getChildren().get(0).getTransforms().size() == 1);
        assertTrue(System.nanoTime() - start > 300_000_000L, "the first card starts too early");
        awaitEvent("shown");
        runFx(() -> {
            assertNoSteps();
            assertTrue(firstFrame(frame -> frame[0] > 0.0) < firstFrame(frame -> frame[1] > 0.0));
            row.getChildren().forEach(RXRevealTest::assertAtRest);
        });
    }

    @Test
    void hidingDuringTheEnterDelayShowsNothing() throws Exception {
        open(2);
        runFx(() -> reveal.setEnterDelay(Duration.millis(300.0)));
        record(() -> reveal.playEntrance());
        waitPulses(100);
        runFx(() -> reveal.hide());
        awaitEvent("hidden");
        waitPulses(400);
        runFx(() -> {
            assertEquals(-1, firstFrame(frame -> frame[0] > 0.0 || frame[1] > 0.0));
            assertEquals(List.of("hidden"), events);
        });
    }

    @Test
    void nodesThatTurnRoundSkipTheEnterDelay() throws Exception {
        open(3);
        runFx(() -> {
            reveal.setEnterDelay(Duration.seconds(20.0));
            reveal.setStaggerDelay(Duration.millis(200.0));
            reveal.hide();
        });
        awaitCondition(() -> !row.getChildren().get(2).isVisible());
        runFx(() -> {
            assertTrue(row.getChildren().get(0).isVisible());
            reveal.show();
        });
        awaitEvent("shown");
        runFx(() -> row.getChildren().forEach(RXRevealTest::assertAtRest));
    }

    @Test
    void manyNodesDoNotWaitForever() throws Exception {
        open(30);
        runFx(() -> {
            reveal.setStaggerDelay(Duration.millis(50.0));
            reveal.setEnterDuration(Duration.millis(50.0));
            reveal.playEntrance();
        });
        long start = System.nanoTime();
        awaitEvent("shown");
        assertTrue(System.nanoTime() - start < 1_200_000_000L, "29 full delays would take 1450 ms");
    }

    // ==================== At once ====================

    @Test
    void actsAtOnceWithoutAWindow() throws Exception {
        runFx(() -> {
            Label card = new Label("Card");
            listen(new RXReveal(card));
            reveal.hide();
            assertFalse(card.isVisible());
            reveal.show();
            assertAtRest(card);
            assertEquals(List.of("hidden", "shown"), events);
        });
    }

    @Test
    void actsAtOnceWithoutAnimation() throws Exception {
        open(2);
        runFx(() -> {
            reveal.setAnimated(false);
            reveal.hide();
            row.getChildren().forEach(card -> assertFalse(card.isVisible()));
            reveal.playEntrance();
            row.getChildren().forEach(RXRevealTest::assertAtRest);
            reveal.setAnimated(true);
            reveal.setExitDuration(Duration.ZERO);
            reveal.hide();
            row.getChildren().forEach(card -> assertFalse(card.isVisible()));
            assertEquals(List.of("hidden", "shown", "hidden"), events);
        });
    }

    @Test
    void turningAnimationOffEndsTheMotion() throws Exception {
        open(3);
        runFx(() -> reveal.hide());
        waitPulses(60);
        runFx(() -> {
            reveal.setAnimated(false);
            row.getChildren().forEach(card -> assertFalse(card.isVisible()));
            assertEquals(List.of("hidden"), events);
        });
    }

    @Test
    void theEntranceWaitsForTheWindow() throws Exception {
        open(0);
        Label card = onFx(() -> {
            Label label = new Label("Card");
            listen(new RXReveal(label));
            reveal.playEntrance();
            return label;
        });
        waitPulses(100);
        runFx(() -> {
            assertEquals(List.of(), events);
            row.getChildren().add(card);
        });
        awaitEvent("shown");
        runFx(() -> assertAtRest(card));
    }

    @Test
    void theEntranceKeepsWaitingWhenTheTriggerChanges() throws Exception {
        open(0);
        for (boolean toManual : new boolean[] {true, false}) {
            Label card = new Label("Card");
            runFx(() -> {
                events.clear();
                listen(new RXReveal(card));
                reveal.setShowTrigger(toManual ? RXReveal.DEFAULT_SHOW_TRIGGER : RXReveal.ShowTrigger.MANUAL);
                reveal.playEntrance();
                reveal.setShowTrigger(toManual ? RXReveal.ShowTrigger.MANUAL : RXReveal.DEFAULT_SHOW_TRIGGER);
                assertEquals(List.of(), events);
                row.getChildren().setAll(card);
            });
            awaitCondition(() -> card.getTransforms().size() == 1);
            awaitEvent("shown");
            runFx(() -> {
                assertAtRest(card);
                assertEquals(List.of("shown"), events);
            });
        }
    }

    // ==================== The nodes' own values ====================

    @Test
    void keepsWhatTheApplicationHasSet() throws Exception {
        open(1);
        Node card = onFx(() -> {
            Node node = row.getChildren().get(0);
            node.setOpacity(0.65);
            node.setTranslateX(12.0);
            node.setRotate(10.0);
            node.getTransforms().add(new Rotate(5.0));
            reveal.setEnterFrom(RXReveal.Pose.offset(20.0, 10.0).withScale(0.5).withRotate(30.0));
            return node;
        });
        runFx(() -> reveal.hide());
        awaitEvent("hidden");
        runFx(() -> reveal.show());
        waitPulses(80);
        runFx(() -> card.setTranslateY(-6.0));
        awaitEvent("shown");
        runFx(() -> {
            assertEquals(0.65, card.getOpacity(), EPSILON);
            assertEquals(12.0, card.getTranslateX(), EPSILON);
            assertEquals(-6.0, card.getTranslateY(), EPSILON);
            assertEquals(10.0, card.getRotate(), EPSILON);
            assertEquals(1, card.getTransforms().size());
        });
    }

    @Test
    void styleSheetsKeepWorkingOnTheWay() throws Exception {
        open(0);
        Button button = onFx(() -> {
            Button node = new Button("Save");
            row.getChildren().add(node);
            listen(new RXReveal(node));
            reveal.playEntrance();
            return node;
        });
        awaitCondition(() -> button.getTransforms().size() == 1);
        runFx(() -> button.setDisable(true));
        awaitEvent("shown");
        runFx(() -> assertEquals(0.4, button.getOpacity(), EPSILON, "the opacity of a disabled button"));
        runFx(() -> button.setDisable(false));
        waitPulses(100);
        runFx(() -> assertEquals(1.0, button.getOpacity(), EPSILON));
    }

    @Test
    void aStyleClassCanBeTakenAwayOnTheWay() throws Exception {
        open(1);
        Node card = row.getChildren().get(0);
        runFx(() -> {
            stage.getScene().getStylesheets().add("data:text/css,.loading{-fx-opacity:0.8;}");
            card.getStyleClass().add("loading");
            reveal.playEntrance();
        });
        awaitCondition(() -> card.getTransforms().size() == 1);
        runFx(() -> card.getStyleClass().remove("loading"));
        awaitEvent("shown");
        waitPulses(60);
        runFx(() -> assertAtRest(card));
    }

    @Test
    void anArrivalLeavesTheNodesOfOthersAlone() throws Exception {
        open(2);
        Node moving = row.getChildren().get(0);
        runFx(() -> {
            stage.getScene().getStylesheets().add("data:text/css,.row:hover{-fx-spacing:9;}.card:hover{-fx-opacity:0.9;}");
            row.getStyleClass().add("row");
            moving.getStyleClass().add("card");
            listen(new RXReveal(moving));
            RXReveal other = new RXReveal(row.getChildren().get(1));
            reveal.playEntrance();
            other.playEntrance();
            reveal = other;
        });
        awaitCondition(() -> moving.getTransforms().size() == 1 && moving.getOpacity() < 1.0);
        PseudoClass hover = PseudoClass.getPseudoClass("hover");
        runFx(() -> {
            row.pseudoClassStateChanged(hover, true);
            moving.pseudoClassStateChanged(hover, true);
            reveal.dispose();
        });
        awaitEvent("shown");
        runFx(() -> moving.pseudoClassStateChanged(hover, false));
        waitPulses(60);
        runFx(() -> assertAtRest(moving));
    }

    @Test
    void nodesThatArriveTogetherDoNotTouchEachOther() throws Exception {
        open(10);
        Node last = row.getChildren().get(9);
        int[] changes = new int[1];
        int[] mostInOneFrame = new int[1];
        runFx(() -> {
            reveal.setStaggerDelay(Duration.ZERO);
            last.opacityProperty().addListener((observable, before, opacity) -> changes[0]++);
            recorder = new AnimationTimer() {
                @Override
                public void handle(long now) {
                    mostInOneFrame[0] = Math.max(mostInOneFrame[0], changes[0]);
                    changes[0] = 0;
                }
            };
            recorder.start();
            reveal.playEntrance();
        });
        awaitEvent("shown");
        waitPulses(30);
        runFx(() -> {
            assertEquals(2, mostInOneFrame[0], "given back once and painted once");
            row.getChildren().forEach(RXRevealTest::assertAtRest);
        });
    }

    @Test
    void aBoundOpacityStaysBound() throws Exception {
        open(1);
        Node card = onFx(() -> {
            Node node = row.getChildren().get(0);
            node.opacityProperty().bind(new SimpleDoubleProperty(0.8));
            return node;
        });
        runFx(() -> reveal.playEntrance());
        awaitEvent("shown");
        runFx(() -> {
            assertTrue(card.opacityProperty().isBound());
            assertEquals(0.8, card.getOpacity(), EPSILON);
            assertTrue(card.getTransforms().isEmpty());
        });
    }

    @Test
    void aNodeCanKeepTheSizeOfItsOwnClip() throws Exception {
        open(0);
        StackPane card = onFx(() -> {
            StackPane node = new StackPane(new Label("Card")) {
                @Override
                protected void layoutChildren() {
                    super.layoutChildren();
                    Rectangle clip = assertInstanceOf(Rectangle.class, getClip());
                    clip.setWidth(getWidth());
                    clip.setHeight(getHeight());
                }
            };
            node.setClip(new Rectangle());
            listen(new RXReveal(node));
            reveal.playEntrance();
            row.getChildren().add(node);
            return node;
        });
        awaitEvent("shown");
        runFx(() -> {
            assertTrue(card.getWidth() > 0.0);
            assertEquals(card.getLayoutBounds(), card.getClip().getLayoutBounds());
        });
    }

    @Test
    void aNodeThatJoinsAShownPageCanKeepTheSizeOfItsOwnClip() throws Exception {
        open(0);
        Circle clip = new Circle();
        StackPane photo = onFx(() -> {
            StackPane node = new StackPane(new Label("Photo")) {
                @Override
                protected void layoutChildren() {
                    super.layoutChildren();
                    if (getClip() == null) {
                        setClip(clip);
                    }
                    ((Circle) getClip()).setRadius(getWidth());
                }
            };
            row.getChildren().add(node);
            listen(new RXReveal(node));
            reveal.playEntrance();
            return node;
        });
        awaitEvent("shown");
        runFx(() -> {
            assertSame(clip, photo.getClip());
            assertNull(clip.getClip());
            assertTrue(photo.getWidth() > 0.0);
            assertEquals(photo.getWidth(), clip.getRadius(), EPSILON);
        });
    }

    // ==================== Ownership ====================

    @Test
    void anExitThatIsTakenOverIsNotReported() throws Exception {
        open(4);
        runFx(() -> reveal.hide());
        awaitCondition(() -> !row.getChildren().get(3).isVisible() && row.getChildren().get(0).isVisible());
        runFx(() -> new RXReveal(row.getChildren()).show());
        waitPulses(100);
        runFx(() -> assertEquals(List.of(), events));
    }

    @Test
    void nodesAddedBeforeTheWindowIsShownEnterToo() throws Exception {
        open(0);
        Label late = new Label("Late");
        runFx(() -> {
            Label early = new Label("Early");
            listen(new RXReveal(early));
            reveal.playEntrance();
            reveal.getNodes().add(late);
            row.getChildren().addAll(early, late);
        });
        awaitCondition(() -> late.getTransforms().size() == 1);
        awaitEvent("shown");
        runFx(() -> assertAtRest(late));
    }

    @Test
    void nodesTheApplicationHidesBeforeTheyAreReleasedStayHidden() throws Exception {
        open(3);
        Node moving = row.getChildren().get(1);
        runFx(() -> reveal.playEntrance());
        awaitCondition(() -> moving.getTransforms().size() == 1);
        runFx(() -> {
            moving.setVisible(false);
            reveal.getNodes().remove(moving);
            assertFalse(moving.isVisible());
        });
        awaitEvent("shown");
    }

    @Test
    void nodesTheApplicationHidesBeforeTheWindowIsShownStayHidden() throws Exception {
        open(0);
        Label wanted = new Label("Wanted");
        Label unwanted = new Label("Unwanted");
        runFx(() -> {
            listen(new RXReveal(wanted, unwanted));
            reveal.playEntrance();
            unwanted.setVisible(false);
            row.getChildren().addAll(wanted, unwanted);
        });
        awaitEvent("shown");
        runFx(() -> {
            assertAtRest(wanted);
            assertFalse(unwanted.isVisible());
            assertNull(unwanted.getClip());
        });
    }

    @Test
    void aSecondInstanceTakesTheNodesOver() throws Exception {
        open(3);
        RXReveal first = reveal;
        runFx(() -> first.playEntrance());
        waitPulses(120);
        runFx(() -> {
            listen(new RXReveal(row.getChildren()));
            assertTrue(first.getNodes().isEmpty());
            reveal.playEntrance();
        });
        awaitEvent("shown");
        runFx(() -> row.getChildren().forEach(RXRevealTest::assertAtRest));
    }

    @Test
    void disposeLeavesTheNodesAsCommanded() throws Exception {
        open(3);
        runFx(() -> reveal.playEntrance());
        waitPulses(100);
        runFx(() -> {
            reveal.dispose();
            row.getChildren().forEach(RXRevealTest::assertAtRest);
            listen(new RXReveal(row.getChildren()));
            reveal.hide();
        });
        waitPulses(60);
        runFx(() -> {
            reveal.dispose();
            row.getChildren().forEach(card -> {
                assertFalse(card.isVisible());
                assertTrue(card.getTransforms().isEmpty());
                assertEquals(1.0, card.getOpacity(), EPSILON);
            });
            assertEquals(List.of(), events);
        });
    }

    @Test
    void nodesReleasedOnTheWayAreNotKept() throws Exception {
        open(3);
        WeakReference<Node> card = onFx(() -> new WeakReference<>(row.getChildren().get(0)));
        runFx(() -> {
            reveal.setShowTrigger(RXReveal.ShowTrigger.ONCE_IN_VIEW);
            reveal.playEntrance();
        });
        awaitCondition(() -> !card.get().getTransforms().isEmpty());
        runFx(() -> {
            reveal.dispose();
            row.getChildren().clear();
        });
        awaitCondition(() -> {
            System.gc();
            return card.get() == null;
        });
        runFx(() -> assertTrue(reveal.getNodes().isEmpty()));
    }

    @Test
    void nodesCanComeAndGo() throws Exception {
        runFx(() -> {
            Label first = new Label("1");
            Label second = new Label("2");
            reveal = new RXReveal(first, first);
            reveal.hide();
            reveal.getNodes().add(second);
            assertFalse(second.isVisible(), "a new node joins the hidden ones");
            reveal.getNodes().remove(0);
            reveal.show();
            assertTrue(first.isVisible(), "the node is still listed once");
            reveal.getNodes().remove(first);
            reveal.hide();
            assertTrue(first.isVisible(), "a removed node is left alone");
            assertFalse(second.isVisible());
            assertThrows(NullPointerException.class, () -> reveal.getNodes().add(null));
        });
    }

    @Test
    void startsFromNodesThatAreHidden() throws Exception {
        runFx(() -> {
            Label card = new Label("Details");
            card.setVisible(false);
            reveal = new RXReveal(card);
            assertFalse(reveal.isShowing());
            reveal.toggle();
            assertTrue(card.isVisible());
            assertTrue(reveal.isShowing());
        });
    }

    @Test
    void reportsACommandWithoutNodes() throws Exception {
        runFx(() -> {
            listen(new RXReveal());
            reveal.hide();
            reveal.hide();
            assertEquals(List.of("hidden"), events);
            reveal.playEntrance();
            assertEquals(List.of("hidden", "shown"), events);
        });
    }

    @Test
    void aNodeCanGiveItsPlaceAway() throws Exception {
        open(2);
        Node first = row.getChildren().get(0);
        Node second = row.getChildren().get(1);
        runFx(() -> {
            listen(new RXReveal(first));
            first.managedProperty().bind(first.visibleProperty());
            reveal.hide();
        });
        awaitEvent("hidden");
        waitPulses(60);
        double closed = onFx(second::getLayoutX);
        runFx(() -> reveal.show());
        awaitEvent("shown");
        runFx(() -> {
            assertAtRest(first);
            assertEquals(28.0, second.getLayoutX() - closed, EPSILON);
        });
    }

    @Test
    void nullSettingsUseTheDefaults() throws Exception {
        open(1);
        runFx(() -> {
            reveal.setEnterFrom(null);
            reveal.setEnterDuration(null);
            reveal.setEnterDelay(null);
            reveal.setExitDuration(Duration.INDEFINITE);
            reveal.setStaggerDelay(Duration.UNKNOWN);
            reveal.setShowTrigger(null);
            assertNull(reveal.getEnterFrom());
            reveal.hide();
        });
        awaitEvent("hidden");
        runFx(() -> reveal.show());
        awaitEvent("shown");
        runFx(() -> assertAtRest(row.getChildren().get(0)));
    }

    // ==================== Helpers ====================

    private void open(int cards) throws Exception {
        runFx(() -> {
            row = new HBox(8.0);
            row.setPadding(new Insets(30.0));
            for (int i = 0; i < cards; i++) {
                Label card = new Label(String.valueOf(i));
                card.setMinSize(20.0, 20.0);
                row.getChildren().add(card);
            }
            stage = new Stage();
            stage.setScene(new Scene(new StackPane(row), 900.0, 200.0));
            stage.show();
            listen(new RXReveal(row.getChildren()));
        });
        waitPulses(60);
    }

    private void listen(RXReveal value) {
        reveal = value;
        reveal.setOnShown(event -> events.add("shown"));
        reveal.setOnHidden(event -> events.add("hidden"));
    }

    // The timer is started before the one of the instance, so it reads what the last frame has drawn.
    private void record(Runnable action) throws Exception {
        runFx(() -> {
            recorder = new AnimationTimer() {
                @Override
                public void handle(long now) {
                    frames.add(row.getChildren().stream()
                            .mapToDouble(card -> card.isVisible() && card.getClip() == null ? card.getOpacity() : 0.0)
                            .toArray());
                }
            };
            recorder.start();
            action.run();
        });
    }

    private interface FrameTest {
        boolean matches(double[] frame);
    }

    private int firstFrame(FrameTest test) {
        for (int i = 1; i < frames.size(); i++) {
            if (test.matches(frames.get(i))) {
                return i;
            }
        }
        return -1;
    }

    // One frame moves on by at most 50 of 250 milliseconds.
    private void assertNoSteps() {
        for (int i = 2; i < frames.size(); i++) {
            for (int card = 0; card < frames.get(i).length; card++) {
                assertEquals(frames.get(i - 1)[card], frames.get(i)[card], 0.45, "card " + card + " jumps");
            }
        }
    }

    private double[] places() {
        return row.getChildren().stream().mapToDouble(Node::getLayoutX).toArray();
    }

    private void awaitEvent(String name) throws Exception {
        awaitCondition(() -> !events.isEmpty() && events.get(events.size() - 1).equals(name));
    }

    private static void awaitCondition(Callable<Boolean> condition) throws Exception {
        long end = System.nanoTime() + 5_000_000_000L;
        while (!onFx(condition)) {
            assertTrue(System.nanoTime() < end, "the condition is not met in time");
            waitPulses(10);
        }
    }

    private static void assertAtRest(Node node) {
        assertTrue(node.isVisible());
        assertEquals(1.0, node.getOpacity(), EPSILON);
        assertTrue(node.getTransforms().isEmpty());
        assertNull(node.getClip());
    }
}
