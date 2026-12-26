package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.SpatialViewTestSupport.Bay;
import io.github.leewyatt.rxcontrols.SpatialViewTestSupport.BayCell;
import io.github.leewyatt.rxcontrols.SpatialViewTestSupport.Log;
import io.github.leewyatt.rxcontrols.skins.RXSpatialViewSkin;
import javafx.collections.FXCollections;
import javafx.event.EventType;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.Group;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.onFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.waitPulses;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.cell;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.cells;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.drag;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.floor;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.key;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.laidOut;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.layout;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.mouse;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.pan;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.view;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.wheel;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests of moving an {@link RXSpatialView} with the mouse, the wheel and the keyboard. */
public class RXSpatialViewInputTest {

    // The world of the floor used here is 23960 x 18360, the view 1200 x 800.
    private static final double MAX_X = 23960 - 1200;
    private static final double MAX_Y = 18360 - 800;

    @BeforeAll
    static void start() throws InterruptedException {
        SpatialViewTestSupport.collectErrors();
    }

    @AfterEach
    void noErrors() throws InterruptedException {
        SpatialViewTestSupport.assertNoErrors();
    }

    @AfterAll
    static void stop() throws InterruptedException {
        SpatialViewTestSupport.stopCollecting();
    }

    private static RXSpatialView<Bay> floorView(Log log) {
        RXSpatialView<Bay> view = view(floor(100, 100), log);
        view.setSmoothScrolling(false);
        return laidOut(view);
    }

    private static RXSpatialView<Bay> floorView() {
        return floorView(new Log());
    }

    private static void assertAt(double x, double y, RXSpatialView<?> view) {
        Rectangle2D visible = view.getVisibleBounds();
        assertEquals(x, visible.getMinX(), 0.01, "x");
        assertEquals(y, visible.getMinY(), 0.01, "y");
    }

    // ==================== Dragging ====================

    @Test
    void draggingMovesTheViewWithThePointer() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = floorView();
            // Between the cards.
            drag(view, MouseButton.PRIMARY, 220, 160, 100, 90);
            assertAt(120, 70, view);
            // The next drag starts from its own press.
            drag(view, MouseButton.PRIMARY, 100, 90, 30, 30);
            assertAt(190, 130, view);
            // On the title of a card.
            BayCell card = cell(view, 101);
            assertNotNull(card);
            Point2D title = view.sceneToLocal(card.title.localToScene(2, 2));
            drag(view, MouseButton.PRIMARY, title.getX(), title.getY(), title.getX() - 50, title.getY());
            assertAt(240, 130, view);
            drag(view, MouseButton.PRIMARY, 20, 20, 1100, 700);
            assertAt(0, 0, view);
        });
    }

    @Test
    void aDragGoesOnWhenThePressedCardIsReused() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = floorView();
            view.scrollTo(5050, RXScrollAlignment.CENTER);
            layout(view);
            Rectangle2D before = view.getVisibleBounds();
            BayCell card = cell(view, 5050);
            Point2D title = view.sceneToLocal(card.title.localToScene(2, 2));
            drag(view, MouseButton.PRIMARY, title.getX(), title.getY(), title.getX() - 5000, title.getY());
            assertAt(before.getMinX() + 5000, before.getMinY(), view);
            assertTrue(cells(view).stream().noneMatch(cell -> cell.getItem().id == 5050));
        });
    }

    @Test
    void aClickIsNotADragAndADragIsNotAClick() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = floorView();
            List<Point2D> clicks = new ArrayList<>();
            view.addEventHandler(MouseEvent.MOUSE_CLICKED, event -> clicks.add(new Point2D(event.getX(), 0)));
            cell(view, 0).setOnMouseClicked(event -> clicks.add(new Point2D(event.getX(), 1)));

            drag(view, MouseButton.PRIMARY, 10, 130, 11, 130);
            assertAt(0, 0, view);
            assertEquals(2, clicks.size());

            drag(view, MouseButton.PRIMARY, 100, 130, 30, 130);
            assertAt(70, 0, view);
            assertEquals(2, clicks.size());
        });
    }

    @Test
    void aCardSeesTheReleaseAfterADrag() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = floorView();
            List<EventType<?>> seen = new ArrayList<>();
            BayCell card = cell(view, 101);
            card.setOnMousePressed(event -> seen.add(event.getEventType()));
            card.setOnMouseReleased(event -> seen.add(event.getEventType()));
            Point2D title = view.sceneToLocal(card.title.localToScene(2, 2));
            drag(view, MouseButton.PRIMARY, title.getX(), title.getY(), title.getX() - 100, title.getY());
            assertAt(100, 0, view);
            assertEquals(List.of(MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED), seen);
            // The view uses the middle button alone.
            drag(view, MouseButton.MIDDLE, title.getX() - 100, title.getY(), title.getX() - 200, title.getY());
            assertAt(200, 0, view);
            assertEquals(2, seen.size());
        });
    }

    @Test
    void aFingerMovesTheViewWithoutClickingTheCardUnderIt() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = floorView();
            List<Integer> clicks = new ArrayList<>();
            BayCell card = cell(view, 101);
            card.setOnMouseClicked(event -> clicks.add(event.getClickCount()));
            pan(view, card.title, 2, 2, -100, -50);
            assertAt(100, 50, view);
            assertEquals(List.of(), clicks);
            pan(view, card.title, 2, 2, 0, 0);
            assertEquals(1, clicks.size());
        });
    }

    @Test
    void controlsInACardKeepThePrimaryButton() throws Exception {
        runFx(() -> {
            Log log = new Log();
            RXSpatialView<Bay> view = floorView(log);
            BayCell card = cell(view, 101);
            Point2D button = view.sceneToLocal(card.button.localToScene(5, 5));
            drag(view, MouseButton.PRIMARY, button.getX(), button.getY(), button.getX() + 10, button.getY());
            assertAt(0, 0, view);
            assertEquals(List.of(101), log.fired);
            drag(view, MouseButton.PRIMARY, button.getX(), button.getY(), button.getX() - 100, button.getY());
            assertAt(0, 0, view);
            assertEquals(List.of(101), log.fired);

            card.field.setText("a long text to select");
            Point2D field = view.sceneToLocal(card.field.localToScene(card.field.getWidth() - 5, 8));
            drag(view, MouseButton.PRIMARY, field.getX(), field.getY(), field.getX() - 100, field.getY());
            assertAt(0, 0, view);
            assertFalse(card.field.getSelectedText().isEmpty());
        });
    }

    @Test
    void theMiddleButtonDragsFromAnywhere() throws Exception {
        runFx(() -> {
            Log log = new Log();
            RXSpatialView<Bay> view = floorView(log);
            BayCell card = cell(view, 101);
            Point2D button = view.sceneToLocal(card.button.localToScene(5, 5));
            drag(view, MouseButton.MIDDLE, button.getX(), button.getY(), button.getX() - 60, button.getY() - 40);
            assertAt(60, 40, view);
            card.button.requestFocus();
            layout(view);
            Point2D field = view.sceneToLocal(card.field.localToScene(5, 5));
            drag(view, MouseButton.MIDDLE, field.getX(), field.getY(), field.getX() - 60, field.getY());
            assertAt(120, 40, view);
            assertSame(card.button, view.getScene().getFocusOwner());
            drag(view, MouseButton.SECONDARY, 220, 160, 100, 100);
            assertAt(120, 40, view);
            assertEquals(List.of(), log.fired);
        });
    }

    @Test
    void aPressTakesTheFocusOnlyWhereNothingElseDoes() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = floorView();
            BayCell card = cell(view, 101);
            card.field.requestFocus();
            mouse(card.title, MouseEvent.MOUSE_PRESSED, 2, 2);
            mouse(card.title, MouseEvent.MOUSE_RELEASED, 2, 2);
            assertSame(view, view.getScene().getFocusOwner());
            layout(view);

            Region handle = new Region();
            handle.setMinSize(20, 20);
            handle.setStyle("-fx-background-color: red;");
            handle.setOnMousePressed(event -> handle.requestFocus());
            card.setGraphic(handle);
            layout(view);
            mouse(handle, MouseEvent.MOUSE_PRESSED, 2, 2);
            assertSame(handle, view.getScene().getFocusOwner());
            mouse(handle, MouseEvent.MOUSE_RELEASED, 2, 2);
        });
    }

    @Test
    void aPressCanReplaceWhatWasPressed() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = floorView();
            BayCell card = cell(view, 101);
            TextField editor = new TextField();
            card.title.setOnMousePressed(event -> {
                card.setGraphic(editor);
                editor.requestFocus();
            });
            mouse(card.title, MouseEvent.MOUSE_PRESSED, 2, 2);
            mouse(card, MouseEvent.MOUSE_RELEASED, 2, 2);
            assertSame(editor, view.getScene().getFocusOwner());

            BayCell other = cell(view, 102);
            Group root = (Group) view.getScene().getRoot();
            other.title.setOnMousePressed(event -> root.getChildren().clear());
            mouse(other.title, MouseEvent.MOUSE_PRESSED, 2, 2);
            assertNull(view.getScene());
        });
    }

    // ==================== Wheel ====================

    @Test
    void theWheelMovesBothAxes() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = floorView();
            assertTrue(wheel(cell(view, 101).button, -30, -50));
            layout(view);
            assertAt(30, 50, view);
            assertTrue(wheel(view.lookup(".viewport"), 0, -40, true, false, false));
            layout(view);
            assertAt(70, 50, view);
            view.setWheelMultiplier(3);
            assertTrue(wheel(view.lookup(".viewport"), 0, -10));
            assertTrue(wheel(view.lookup(".viewport"), 0, -10, false, false, true));
            layout(view);
            assertAt(70, 90, view);
            assertFalse(wheel(view.lookup(".viewport"), 0, -40, false, true, false));
            layout(view);
            assertAt(70, 90, view);
        });
    }

    @Test
    void theWheelIsLeftToTheParentAtTheEdge() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = floorView();
            assertFalse(wheel(view.lookup(".viewport"), 0, 40));
            assertFalse(wheel(view.lookup(".viewport"), 40, 0));
            assertFalse(wheel(view.lookup(".viewport"), 40, 40));
            assertTrue(wheel(view.lookup(".viewport"), -40, 40), "one axis can still move");
            layout(view);
            assertAt(40, 0, view);

            view.setItems(floor(3, 3));
            layout(view);
            assertFalse(wheel(view.lookup(".viewport"), -40, -40), "everything is visible");
            layout(view);
            assertAt(-260, -144, view);
        });
    }

    @Test
    void aScrollPaneInACardScrollsFirst() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = new RXSpatialView<>(floor(100, 100));
            view.setSmoothScrolling(false);
            view.setItemBoundsFactory(bay -> bay.bounds);
            view.setCellFactory(v -> new RXSpatialCell<>() {
                private final ScrollPane pane = new ScrollPane(new Region() {
                    {
                        setMinSize(100, 400);
                    }
                });

                {
                    setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
                }

                @Override
                protected void updateItem(Bay bay, boolean empty) {
                    super.updateItem(bay, empty);
                    setGraphic(empty ? null : pane);
                }
            });
            laidOut(view);
            ScrollPane pane = (ScrollPane) cells(view).get(0).getGraphic();
            assertTrue(wheel(pane.getContent(), 0, -40));
            layout(view);
            assertTrue(pane.getVvalue() > 0);
            assertAt(0, 0, view);
            pane.setVvalue(1);
            assertTrue(wheel(pane.getContent(), 0, -40));
            layout(view);
            assertAt(0, 40, view);
        });
    }

    @Test
    void smoothScrollingGlidesUntilAPressOrARequest() throws Exception {
        AtomicReference<RXSpatialView<Bay>> ref = new AtomicReference<>();
        runFx(() -> {
            RXSpatialView<Bay> view = floorView();
            view.setSmoothScrolling(true);
            ref.set(view);
            wheel(view.lookup(".viewport"), 0, -400);
            layout(view);
            assertAt(0, 0, view);
        });
        waitPulses(120);
        double held = onFx(() -> {
            layout(ref.get());
            double y = ref.get().getVisibleBounds().getMinY();
            assertTrue(y > 0 && y < 400, "on its way: " + y);
            mouse(ref.get(), MouseEvent.MOUSE_PRESSED, 220, 160);
            return y;
        });
        waitPulses(120);
        runFx(() -> {
            RXSpatialView<Bay> view = ref.get();
            layout(view);
            assertEquals(held, view.getVisibleBounds().getMinY(), 40, "a pulse may have come before the press");
            mouse(view, MouseEvent.MOUSE_RELEASED, 220, 160);
            wheel(view.lookup(".viewport"), 0, -400);
        });
        waitPulses(60);
        runFx(() -> {
            ref.get().centerOn(new Point2D(5000, 5000));
            layout(ref.get());
        });
        waitPulses(120);
        runFx(() -> {
            layout(ref.get());
            assertAt(4400, 4600, ref.get());
        });
    }

    @Test
    void aGlideFollowsTheMovingEdgeOfTheWorld() throws Exception {
        AtomicReference<RXSpatialView<Bay>> ref = new AtomicReference<>();
        runFx(() -> {
            RXSpatialView<Bay> view = floorView();
            view.setSmoothScrolling(true);
            view.setSmoothScrollMode(RXSmoothScrollMode.TARGET);
            view.scrollBy(3000, 3000);
            layout(view);
            ref.set(view);
            wheel(view.lookup(".viewport"), 0, -100);
        });
        waitPulses(50);
        runFx(() -> {
            // An item far to the top left moves both edges.
            ref.get().getItems().add(new Bay(-1, new Rectangle2D(-9000, -7000, 200, 144), "new"));
            layout(ref.get());
        });
        waitPulses(350);
        runFx(() -> {
            layout(ref.get());
            assertAt(3000, 3100, ref.get());
        });
    }

    // ==================== Keyboard ====================

    @Test
    void theKeysMoveTheFocusedView() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = floorView();
            view.requestFocus();
            assertTrue(key(view, KeyCode.RIGHT));
            assertTrue(key(view, KeyCode.DOWN));
            assertTrue(key(view, KeyCode.DOWN));
            assertAt(40, 80, view);
            assertTrue(key(view, KeyCode.LEFT));
            assertTrue(key(view, KeyCode.UP));
            assertAt(0, 40, view);
            assertTrue(key(view, KeyCode.LEFT), "the focus must not leave the view at the edge");
            assertTrue(key(view, KeyCode.PAGE_DOWN));
            assertAt(0, 840, view);
            assertTrue(key(view, KeyCode.PAGE_UP));
            assertAt(0, 40, view);
            assertTrue(key(view, KeyCode.END));
            assertAt(MAX_X, MAX_Y, view);
            assertTrue(key(view, KeyCode.HOME));
            assertAt(0, 0, view);
            assertFalse(key(view, KeyCode.END, false, true));
            assertFalse(key(view, KeyCode.A));
            assertAt(0, 0, view);

            cell(view, 101).field.requestFocus();
            key(view, KeyCode.END);
            key(view, KeyCode.PAGE_DOWN);
            assertAt(0, 0, view);

            view.setItems(floor(100, 3));
            layout(view);
            view.requestFocus();
            assertTrue(key(view, KeyCode.END), "one axis can be moved");
            assertAt(MAX_X, -144, view);
            assertFalse(key(view, KeyCode.DOWN));

            view.setItems(floor(3, 3));
            layout(view);
            assertFalse(key(view, KeyCode.END));
            assertFalse(key(view, KeyCode.PAGE_DOWN));
        });
    }

    @Test
    void repeatedKeysAddUpWhileGliding() throws Exception {
        AtomicReference<RXSpatialView<Bay>> ref = new AtomicReference<>();
        runFx(() -> {
            RXSpatialView<Bay> view = floorView();
            view.setSmoothScrolling(true);
            ref.set(view);
            view.requestFocus();
            key(view, KeyCode.RIGHT);
            key(view, KeyCode.RIGHT);
            key(view, KeyCode.PAGE_DOWN);
            assertAt(0, 0, view);
        });
        waitPulses(400);
        runFx(() -> {
            layout(ref.get());
            assertAt(80, 800, ref.get());
        });
    }

    // ==================== Focus ====================

    @Test
    void tabMovesAPartlyVisibleCardIntoTheView() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = floorView();
            view.scrollBy(40, 0);
            layout(view);
            // Card 5 begins 40 pixels before the right edge.
            cell(view, 4).field.requestFocus();
            layout(view);
            assertAt(40, 0, view);
            key(view, KeyCode.TAB);
            assertSame(cell(view, 5).button, view.getScene().getFocusOwner());
            assertAt(200, 0, view);
            // Card 1 begins at 240 and is completely visible.
            cell(view, 1).button.requestFocus();
            layout(view);
            assertAt(200, 0, view);
        });
    }

    @Test
    void tabBringsTheViewBackToAnEditorThatWasScrolledAway() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = floorView();
            view.scrollTo(5050, RXScrollAlignment.CENTER);
            layout(view);
            BayCell card = cell(view, 5050);
            card.button.requestFocus();
            layout(view);
            view.scrollBy(4000, 3000);
            layout(view);
            assertSame(card, cell(view, 5050));
            assertFalse(view.getVisibleBounds().intersects(card.getItem().bounds));

            key(view, KeyCode.TAB);
            assertSame(card.field, view.getScene().getFocusOwner());
            assertTrue(view.getVisibleBounds().contains(card.getItem().bounds));

            view.scrollBy(-4000, -3000);
            layout(view);
            key(view, KeyCode.TAB, true, false);
            assertSame(card.button, view.getScene().getFocusOwner());
            assertTrue(view.getVisibleBounds().contains(card.getItem().bounds));
        });
    }

    @Test
    void theFocusedControlCountsInACardLargerThanTheView() throws Exception {
        runFx(() -> {
            Bay bay = new Bay(0, new Rectangle2D(0, 0, 3000, 2400), "large");
            Button first = new Button("first");
            Button second = new Button("second");
            first.relocate(20, 20);
            second.relocate(1500, 1824);
            RXSpatialView<Bay> view = new RXSpatialView<>(FXCollections.observableArrayList(bay));
            view.setItemBoundsFactory(item -> item.bounds);
            view.setCellFactory(v -> new RXSpatialCell<>() {
                {
                    setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
                    setStyle("-fx-padding: 0;");
                    Pane pane = new Pane(first, second);
                    pane.setMinSize(3000, 2400);
                    setGraphic(pane);
                }
            });
            laidOut(view);
            first.requestFocus();
            layout(view);
            assertAt(0, 0, view);
            key(view, KeyCode.TAB);
            assertSame(second, view.getScene().getFocusOwner());
            Point2D end = view.sceneToLocal(second.localToScene(second.getWidth(), second.getHeight()));
            assertEquals(1200, end.getX(), 3);
            assertEquals(800, end.getY(), 3);
        });
    }

    @Test
    void aClickOnAPartlyVisibleButtonDoesNotMoveTheView() throws Exception {
        runFx(() -> {
            Log log = new Log();
            RXSpatialView<Bay> view = floorView(log);
            view.scrollBy(40, 0);
            layout(view);
            BayCell card = cell(view, 5);
            mouse(card.button, MouseEvent.MOUSE_PRESSED, 3, 8);
            layout(view);
            assertSame(card.button, view.getScene().getFocusOwner());
            assertAt(40, 0, view);
            mouse(card.button, MouseEvent.MOUSE_RELEASED, 3, 8);
            layout(view);
            assertEquals(List.of(5), log.fired);
            assertAt(40, 0, view);
            key(view, KeyCode.TAB);
            assertAt(200, 0, view);
        });
    }

    // ==================== Disabled and disposed ====================

    @Test
    void aDisabledViewIgnoresInputButNotRequests() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = floorView();
            mouse(view, MouseEvent.MOUSE_PRESSED, 220, 160);
            mouse(view, MouseEvent.MOUSE_DRAGGED, 150, 160);
            layout(view);
            assertAt(70, 0, view);
            view.setDisable(true);
            mouse(view, MouseEvent.MOUSE_DRAGGED, 100, 160);
            mouse(view, MouseEvent.MOUSE_RELEASED, 100, 160);
            drag(view, MouseButton.PRIMARY, 220, 160, 100, 160);
            drag(view, MouseButton.MIDDLE, 220, 160, 100, 160);
            wheel(view.lookup(".viewport"), 0, -40);
            layout(view);
            assertAt(70, 0, view);
            view.scrollBy(100, 0);
            layout(view);
            assertAt(170, 0, view);
            view.setDisable(false);
            drag(view, MouseButton.PRIMARY, 50, 160, 20, 90);
            assertAt(200, 70, view);
        });
    }

    @Test
    void disablingStopsAGlide() throws Exception {
        AtomicReference<RXSpatialView<Bay>> ref = new AtomicReference<>();
        runFx(() -> {
            RXSpatialView<Bay> view = floorView();
            view.setSmoothScrolling(true);
            ref.set(view);
            wheel(view.lookup(".viewport"), 0, -400);
        });
        waitPulses(60);
        double stopped = onFx(() -> {
            ref.get().setDisable(true);
            layout(ref.get());
            return ref.get().getVisibleBounds().getMinY();
        });
        waitPulses(120);
        runFx(() -> {
            layout(ref.get());
            assertAt(0, stopped, ref.get());
        });
    }

    @Test
    void oneInputMovesOnceAfterTheSkinWasReplaced() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = floorView();
            Consumer<RXSpatialView<Bay>> moves = v -> {
                Rectangle2D before = v.getVisibleBounds();
                drag(v, MouseButton.PRIMARY, 220, 160, 140, 160);
                wheel(v.lookup(".viewport"), 0, -30);
                v.requestFocus();
                key(v, KeyCode.DOWN);
                assertAt(before.getMinX() + 80, before.getMinY() + 70, v);
            };
            moves.accept(view);
            view.setSkin(new RXSpatialViewSkin<>(view) {
            });
            view.centerOn(Point2D.ZERO);
            layout(view);
            moves.accept(view);
            view.setSkin(null);
            assertFalse(key(view, KeyCode.DOWN));
        });
    }

    @Test
    void displayControlsUseUpThePressUnlessTheyAreMouseTransparent() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = floorView();
            BayCell card = cell(view, 101);
            ProgressBar bar = new ProgressBar(0.5);
            card.setGraphic(bar);
            layout(view);
            Point2D at = view.sceneToLocal(bar.localToScene(5, 5));
            drag(view, MouseButton.PRIMARY, at.getX(), at.getY(), at.getX() - 50, at.getY());
            assertAt(0, 0, view);
            bar.setMouseTransparent(true);
            drag(view, MouseButton.PRIMARY, at.getX(), at.getY(), at.getX() - 50, at.getY());
            assertAt(50, 0, view);
        });
    }
}
