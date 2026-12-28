package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.SpatialViewTestSupport.Bay;
import io.github.leewyatt.rxcontrols.SpatialViewTestSupport.BayCell;
import io.github.leewyatt.rxcontrols.SpatialViewTestSupport.Log;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.css.PseudoClass;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.SelectionMode;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.onFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.cell;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.cells;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.click;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.copies;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.drag;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.floor;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.laidOut;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.layout;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.menuPress;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.mouse;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.pan;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.view;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests of selecting items of an {@link RXSpatialView} and of what happens to the selection. */
public class RXSpatialViewSelectionTest {

    private static final PseudoClass SELECTED = PseudoClass.getPseudoClass("selected");

    // Points between the cards and on the surface of a card, away from its controls.
    private static final double GAP_X = 220;
    private static final double GAP_Y = 160;
    private static final double SURFACE_X = 190;
    private static final double SURFACE_Y = 135;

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

    private static RXSpatialView<Bay> multiple(ObservableList<Bay> bays, Log log) {
        RXSpatialView<Bay> view = view(bays, log);
        view.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        return laidOut(view);
    }

    private static List<Integer> selectedIds(RXSpatialView<Bay> view) {
        return view.getSelectionModel().getSelectedItems().stream().map(bay -> bay.id).toList();
    }

    /** Checks the model, and that exactly the cells of these items are marked. */
    private static void assertSelected(RXSpatialView<Bay> view, Integer... ids) {
        assertEquals(List.of(ids), selectedIds(view));
        layout(view);
        List<Integer> marked = new ArrayList<>();
        for (RXSpatialCell<Bay> cell : cells(view)) {
            assertEquals(cell.isSelected(), cell.getPseudoClassStates().contains(SELECTED));
            if (cell.isSelected()) {
                marked.add(cell.getItem().id);
            }
        }
        assertEquals(List.of(ids), marked);
    }

    private static void clickCard(RXSpatialView<Bay> view, int id, boolean shift, boolean shortcut) {
        click(cell(view, id), SURFACE_X, SURFACE_Y, shift, shortcut);
    }

    // ==================== Clicks ====================

    @Test
    void aClickSelectsOneCardAndAClickBesideTheCardsClears() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = multiple(floor(5, 5), new Log());
            assertSelected(view);
            clickCard(view, 1, false, false);
            assertSelected(view, 1);
            clickCard(view, 1, false, false);
            assertSelected(view, 1);
            click(cell(view, 2).title, 5, 5);
            assertSelected(view, 2);
            view.getSelectionModel().selectIndices(6, 7);
            clickCard(view, 6, false, false);
            assertSelected(view, 6);
            click(view, GAP_X, GAP_Y);
            assertSelected(view);
            assertEquals(-1, view.getSelectionModel().getSelectedIndex());
        });
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void aClickWithAModifierTogglesTheCard(boolean shift) throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = multiple(floor(5, 5), new Log());
            clickCard(view, 1, false, false);
            for (int i = 0; i < 5; i++) {
                clickCard(view, 7, shift, !shift);
                if (i % 2 == 0) {
                    assertSelected(view, 1, 7);
                } else {
                    assertSelected(view, 1);
                }
            }
            click(view, GAP_X, GAP_Y, shift, !shift);
            assertSelected(view, 1, 7);

            view.getSelectionModel().setSelectionMode(SelectionMode.SINGLE);
            clickCard(view, 3, shift, !shift);
            assertSelected(view, 3);
            clickCard(view, 3, shift, !shift);
            assertSelected(view, 3);
            click(view, GAP_X, GAP_Y, shift, !shift);
            assertSelected(view);
        });
    }

    @Test
    void controlsInsideACardAndDraggingDoNotSelect() throws Exception {
        runFx(() -> {
            Log log = new Log();
            RXSpatialView<Bay> view = multiple(floor(50, 50), log);
            clickCard(view, 1, false, false);
            BayCell other = cell(view, 2);
            click(other.button, 5, 5);
            assertEquals(List.of(2), log.fired);
            click(other.field, 5, 5);
            assertEquals(other.field, view.getScene().getFocusOwner());
            assertSelected(view, 1);

            // Pressed on the button, released just beside it.
            double x = other.button.getWidth() - 1;
            mouse(other.button, MouseEvent.MOUSE_PRESSED, x, 5);
            mouse(other.button, MouseEvent.MOUSE_RELEASED, x + 3, 5);
            assertSelected(view, 1);

            drag(view, MouseButton.PRIMARY, GAP_X, GAP_Y, GAP_X - 100, GAP_Y);
            assertSelected(view, 1);
            drag(view, MouseButton.PRIMARY, 200, 100, 100, 100);
            assertSelected(view, 1);
            drag(view, MouseButton.MIDDLE, 200, 100, 100, 100);
            assertSelected(view, 1);
        });
    }

    @Test
    void draggingAViewThatCannotMoveDoesNotSelect() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = multiple(floor(2, 2), new Log());
            view.getSelectionModel().select(0);
            // All of it happens on the surface of one card.
            BayCell card = cell(view, 1);
            mouse(card, MouseEvent.MOUSE_PRESSED, 100, SURFACE_Y);
            mouse(card, MouseEvent.MOUSE_DRAGGED, 190, SURFACE_Y);
            mouse(card, MouseEvent.MOUSE_RELEASED, 190, SURFACE_Y);
            assertSelected(view, 0);
        });
    }

    @Test
    void aCardThatMovesAwayDuringAClickChangesNothing() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = multiple(floor(5, 5), new Log());
            view.getSelectionModel().select(3);
            Bay bay = view.getItems().get(1);
            mouse(cell(view, 1), MouseEvent.MOUSE_PRESSED, SURFACE_X, SURFACE_Y);
            bay.bounds = new Rectangle2D(240, 1000, 200, 144);
            view.refresh(bay);
            layout(view);
            mouse(view, MouseEvent.MOUSE_RELEASED, 240 + SURFACE_X, SURFACE_Y);
            assertSelected(view, 3);
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"set", "setAll", "setItems"})
    void aCardReplacedByAnotherOneDuringAClickIsNotSelected(String change) throws Exception {
        runFx(() -> {
            for (int id : new int[] {1, 99}) {
                RXSpatialView<Bay> view = multiple(floor(5, 5), new Log());
                view.setItemKeyFactory(bay -> bay.id);
                view.getSelectionModel().select(3);
                BayCell cell = cell(view, 1);
                mouse(cell, MouseEvent.MOUSE_PRESSED, SURFACE_X, SURFACE_Y);
                List<Bay> next = copies(view.getItems(), "busy");
                next.set(1, new Bay(id, next.get(1).bounds, "busy"));
                switch (change) {
                    case "set" -> view.getItems().set(1, next.get(1));
                    case "setAll" -> view.getItems().setAll(next);
                    default -> view.setItems(FXCollections.observableArrayList(next));
                }
                layout(view);
                assertSame(cell, cell(view, id));
                mouse(cell, MouseEvent.MOUSE_RELEASED, SURFACE_X, SURFACE_Y);
                assertSelected(view, id == 1 ? 1 : 3);
                clickCard(view, id, false, false);
                assertSelected(view, id);
            }
        });
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void aSelectionListenerCanBringTheCardToTheFront(boolean keyed) throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = multiple(floor(3, 3), new Log());
            view.setItemKeyFactory(keyed ? bay -> bay.id : null);
            view.getSelectionModel().selectedItemProperty().addListener((observable, old, bay) -> {
                List<Bay> items = view.getItems();
                if (bay != null && items.indexOf(bay) < items.size() - 1) {
                    List<Bay> order = new ArrayList<>(items);
                    order.remove(bay);
                    order.add(bay);
                    view.getItems().setAll(order);
                }
            });
            for (int id : new int[] {0, 4, 1}) {
                clickCard(view, id, false, false);
                assertSelected(view, id);
                assertEquals(8, view.getSelectionModel().getSelectedIndex());
                assertEquals(id, view.getItems().get(8).id);
            }
            click(view, GAP_X, GAP_Y, false, false);
            assertSelected(view);
        });
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void aSelectionListenerCanChangeTheOrderWhenACardIsTakenOut(boolean byIndex) throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = multiple(floor(3, 3), new Log());
            MultipleSelectionModel<Bay> model = view.getSelectionModel();
            List<Bay> original = List.copyOf(view.getItems());
            Runnable reorder = () -> {
                List<Bay> order = new ArrayList<>(original);
                if (model.getSelectedIndex() >= 0) {
                    Bay front = view.getItems().get(model.getSelectedIndex());
                    order.remove(front);
                    order.add(front);
                }
                if (!order.equals(view.getItems())) {
                    view.getItems().setAll(order);
                }
            };
            if (byIndex) {
                model.selectedIndexProperty().addListener((observable, old, value) -> reorder.run());
            } else {
                model.selectedItemProperty().addListener((observable, old, value) -> reorder.run());
            }
            clickCard(view, 0, false, false);
            clickCard(view, 1, true, false);
            assertSelected(view, 0, 1);
            clickCard(view, 1, true, false);
            assertSelected(view, 0);
            assertEquals(8, model.getSelectedIndex());
            assertEquals(0, model.getSelectedItem().id);
            clickCard(view, 0, true, false);
            assertSelected(view);
            assertNull(model.getSelectedItem());
            assertEquals(original, view.getItems());
        });
    }

    @Test
    void theSecondaryButtonSelectsForAContextMenu() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = multiple(floor(5, 5), new Log());
            view.getSelectionModel().selectIndices(1, 2);
            mouse(cell(view, 2), MouseEvent.MOUSE_PRESSED, MouseButton.SECONDARY, SURFACE_X, SURFACE_Y);
            assertSelected(view, 1, 2);
            mouse(cell(view, 2), MouseEvent.MOUSE_RELEASED, MouseButton.SECONDARY, SURFACE_X, SURFACE_Y);
            assertSelected(view, 1, 2);
            mouse(view, MouseEvent.MOUSE_PRESSED, MouseButton.SECONDARY, GAP_X, GAP_Y);
            mouse(view, MouseEvent.MOUSE_RELEASED, MouseButton.SECONDARY, GAP_X, GAP_Y);
            assertSelected(view, 1, 2);
            mouse(cell(view, 7), MouseEvent.MOUSE_PRESSED, MouseButton.SECONDARY, SURFACE_X, SURFACE_Y);
            // Before the release, because some systems open the menu on the press.
            assertSelected(view, 7);
            mouse(cell(view, 7), MouseEvent.MOUSE_RELEASED, MouseButton.SECONDARY, SURFACE_X, SURFACE_Y);
            assertSelected(view, 7);
        });
    }

    @Test
    void aControlClickOnAMacSelectsForAContextMenu() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = multiple(floor(5, 5), new Log());
            view.getSelectionModel().selectIndices(1, 2);
            menuPress(cell(view, 2), SURFACE_X, SURFACE_Y);
            mouse(cell(view, 2), MouseEvent.MOUSE_RELEASED, SURFACE_X, SURFACE_Y);
            assertSelected(view, 1, 2);
            menuPress(cell(view, 7), SURFACE_X, SURFACE_Y);
            assertSelected(view, 7);
            Rectangle2D before = view.getVisibleBounds();
            mouse(cell(view, 7), MouseEvent.MOUSE_DRAGGED, SURFACE_X - 60, SURFACE_Y - 60);
            mouse(cell(view, 7), MouseEvent.MOUSE_RELEASED, SURFACE_X, SURFACE_Y);
            assertSelected(view, 7);
            assertEquals(before, view.getVisibleBounds());
        });
    }

    @Test
    void theSquareBetweenTheScrollBarsIsNotAPlaceBesideTheCards() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = multiple(floor(50, 50), new Log());
            view.getScene().getStylesheets().clear();
            view.getSelectionModel().selectIndices(0, 1);
            layout(view);
            Node corner = view.lookup(".corner");
            assertTrue(corner.getLayoutBounds().getWidth() > 5);
            Rectangle2D before = view.getVisibleBounds();
            mouse(corner, MouseEvent.MOUSE_PRESSED, 5, 5);
            mouse(corner, MouseEvent.MOUSE_RELEASED, 5, 5);
            assertSelected(view, 0, 1);
            mouse(corner, MouseEvent.MOUSE_PRESSED, 5, 5);
            mouse(corner, MouseEvent.MOUSE_DRAGGED, -100, -100);
            mouse(corner, MouseEvent.MOUSE_RELEASED, -100, -100);
            assertSelected(view, 0, 1);
            assertEquals(before, view.getVisibleBounds());
        });
    }

    @Test
    void theApplicationCanKeepAClickToItself() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = multiple(floor(5, 5), new Log());
            List<Integer> clicked = new ArrayList<>();
            cell(view, 1).setOnMouseClicked(event -> clicked.add(event.getClickCount()));
            cell(view, 2).setOnMouseClicked(MouseEvent::consume);
            clickCard(view, 1, false, false);
            clickCard(view, 1, false, false);
            assertEquals(2, clicked.size());
            clickCard(view, 2, false, false);
            assertSelected(view, 1);
        });
    }

    @Test
    void aCardThatUsesThePressOrTheDragIsNotSelected() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = multiple(floor(5, 5), new Log());
            view.getSelectionModel().select(1);
            cell(view, 2).setOnMousePressed(MouseEvent::consume);
            clickCard(view, 2, false, false);
            assertSelected(view, 1);

            BayCell moved = cell(view, 3);
            moved.setOnMouseDragged(MouseEvent::consume);
            Point2D from = view.sceneToLocal(moved.localToScene(SURFACE_X, SURFACE_Y));
            Rectangle2D before = view.getVisibleBounds();
            drag(view, MouseButton.PRIMARY, from.getX(), from.getY(), from.getX() - 60, from.getY());
            assertEquals(before, view.getVisibleBounds());
            assertSelected(view, 1);

            pan(view, cell(view, 6), SURFACE_X, SURFACE_Y, 60, 60);
            assertSelected(view, 1);
        });
    }

    @Test
    void theStyleOfASelectedCardIsThereInTheSameFrame() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = multiple(floor(5, 5), new Log());
            view.getScene().getStylesheets().add("data:text/css,.rx-spatial-cell:selected{-fx-opacity:0.5;}");
            layout(view);
            view.getSelectionModel().select(1);
            view.getScene().getRoot().layout();
            assertEquals(0.5, cell(view, 1).getOpacity());
            view.getSelectionModel().clearSelection();
            view.getScene().getRoot().layout();
            assertEquals(1, cell(view, 1).getOpacity());
        });
    }

    // ==================== Model ====================

    @Test
    void nothingIsSelectedWithoutAModel() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = multiple(floor(5, 5), new Log());
            clickCard(view, 1, false, false);
            MultipleSelectionModel<Bay> old = view.getSelectionModel();
            view.setSelectionModel(null);
            layout(view);
            assertFalse(cell(view, 1).isSelected());
            clickCard(view, 2, false, false);
            clickCard(view, 2, true, false);
            click(view, GAP_X, GAP_Y);
            mouse(cell(view, 2), MouseEvent.MOUSE_PRESSED, MouseButton.SECONDARY, SURFACE_X, SURFACE_Y);
            mouse(cell(view, 2), MouseEvent.MOUSE_RELEASED, MouseButton.SECONDARY, SURFACE_X, SURFACE_Y);
            view.getItems().remove(0);
            layout(view);
            old.select(3);
            assertFalse(((Parent) view.lookup(".viewport")).isNeedsLayout());
            layout(view);
            assertTrue(cells(view).stream().noneMatch(RXSpatialCell::isSelected));

            view.setSelectionModel(old);
            assertSelected(view, 1, 4);
        });
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void anotherModelFollowsTheItemsByItself(boolean beforeSkin) throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = view(floor(5, 5), new Log());
            if (!beforeSkin) {
                laidOut(view);
            }
            view.setSelectionModel(new RXIndexedSelectionModel<>(view.itemsProperty()));
            if (beforeSkin) {
                laidOut(view);
            }
            clickCard(view, 3, false, false);
            assertSelected(view, 3);
            view.getItems().remove(0);
            layout(view);
            assertSelected(view, 3);
            Collections.reverse(view.getItems());
            layout(view);
            assertEquals(view.getSelectionModel().getSelectedItems(),
                    cells(view).stream().filter(RXSpatialCell::isSelected).map(RXSpatialCell::getItem).toList());
            view.getItems().add(0, new Bay(99, new Rectangle2D(1300, 0, 200, 144), "new"));
            layout(view);
            assertEquals(view.getSelectionModel().getSelectedItems(),
                    cells(view).stream().filter(RXSpatialCell::isSelected).map(RXSpatialCell::getItem).toList());
        });
    }

    @Test
    void aRemovedSkinLeavesTheModelAlone() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = multiple(floor(5, 5), new Log());
            view.getSelectionModel().select(1);
            layout(view);
            BayCell cell = cell(view, 1);
            Parent viewport = (Parent) view.lookup(".viewport");
            assertTrue(cell.isSelected());
            view.setSkin(null);
            assertFalse(cell.isSelected());
            viewport.layout();
            view.getSelectionModel().select(2);
            assertFalse(viewport.isNeedsLayout());
            assertEquals(List.of(1, 2), selectedIds(view));
            view.setSkin(view.createDefaultSkin());
            layout(view);
            assertSelected(view, 1, 2);
        });
    }

    @Test
    void aModelThatLivesOnDoesNotKeepTheView() throws Exception {
        ObjectProperty<ObservableList<Bay>> bays = new SimpleObjectProperty<>(floor(5, 5));
        RXIndexedSelectionModel<Bay> model = onFx(() -> new RXIndexedSelectionModel<>(bays));
        WeakReference<RXSpatialView<Bay>> reference = onFx(() -> {
            RXSpatialView<Bay> view = view(bays.get(), new Log());
            view.setSelectionModel(model);
            laidOut(view);
            // The listener is still there while the view is.
            model.select(2);
            assertSelected(view, 2);
            return new WeakReference<>(view);
        });
        RXTreeViewTest.assertReleased(reference);
        assertEquals(List.of(2), model.getSelectedIndices());
    }

    @Test
    void aClickedItemIsNotKeptAfterItIsRemoved() throws Exception {
        RXSpatialView<Bay> view = onFx(() -> multiple(floor(3, 3), new Log()));
        WeakReference<Bay> reference = onFx(() -> {
            clickCard(view, 1, false, false);
            assertSelected(view, 1);
            WeakReference<Bay> clicked = new WeakReference<>(view.getItems().get(1));
            view.getItems().remove(1);
            layout(view);
            return clicked;
        });
        RXTreeViewTest.assertReleased(reference);
        assertEquals(8, view.getItems().size());
    }

    // ==================== Changes of the items ====================

    @Test
    void theMarkIsOnTheCellOfTheItem() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = multiple(floor(200, 200), new Log());
            view.getSelectionModel().selectAll();
            layout(view);
            assertTrue(cells(view).size() < 100);
            assertTrue(cells(view).stream().allMatch(RXSpatialCell::isSelected));
            view.getSelectionModel().clearAndSelect(201);
            assertSelected(view, 201);
            view.scrollTo(40_000 - 1);
            layout(view);
            assertTrue(cells(view).stream().noneMatch(RXSpatialCell::isSelected));
            view.scrollTo(0);
            layout(view);
            assertSelected(view, 201);
            view.getItems().add(0, new Bay(-1, new Rectangle2D(0, 0, 10, 10), "new"));
            layout(view);
            assertSelected(view, 201);
            view.getItems().remove(202);
            layout(view);
            assertSelected(view);
        });
    }

    @Test
    void theSelectionStaysWithTheKey() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = multiple(floor(5, 5), new Log());
            view.setItemKeyFactory(bay -> bay.id);
            view.getSelectionModel().selectIndices(5, 7);
            view.getItems().set(5, view.getItems().get(5).with("busy"));
            layout(view);
            assertSelected(view, 5, 7);
            assertEquals("busy", view.getSelectionModel().getSelectedItems().get(0).state);

            List<Bay> next = copies(view.getItems(), "idle");
            Collections.reverse(next);
            view.getItems().setAll(next);
            layout(view);
            assertSelected(view, 7, 5);
            view.setItems(FXCollections.observableArrayList(copies(floor(5, 5), "ready")));
            layout(view);
            assertSelected(view, 5, 7);

            view.getItems().set(5, new Bay(77, view.getItems().get(5).bounds, "ready"));
            layout(view);
            assertSelected(view, 7);
            view.getItems().remove(7);
            layout(view);
            assertSelected(view);
        });
    }

    @Test
    void withoutAKeyTheSelectionStaysWithEqualItems() throws Exception {
        runFx(() -> {
            FilteredList<Bay> filtered = new FilteredList<>(floor(5, 5));
            RXSpatialView<Bay> view = multiple(filtered, new Log());
            view.getSelectionModel().selectIndices(5, 7);
            filtered.setPredicate(bay -> bay.id != 1);
            layout(view);
            assertSelected(view, 5, 7);
            view.setItems(FXCollections.observableArrayList(filtered));
            layout(view);
            assertSelected(view, 5, 7);
            view.getItems().setAll(copies(view.getItems(), "busy"));
            layout(view);
            assertSelected(view);
        });
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void aListenerCanSelectSomethingWhenTheSelectionIsLost(boolean swap) throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = multiple(floor(5, 5), new Log());
            view.getSelectionModel().select(5);
            view.getSelectionModel().getSelectedIndices().addListener((ListChangeListener<Integer>) change -> {
                if (view.getSelectionModel().isEmpty() && !view.getItems().isEmpty()) {
                    view.getSelectionModel().select(0);
                }
            });
            List<Bay> next = copies(view.getItems(), "busy");
            if (swap) {
                view.setItems(FXCollections.observableArrayList(next));
            } else {
                view.getItems().setAll(next);
            }
            layout(view);
            assertSelected(view, 0);
            assertEquals(0, view.getSelectionModel().getSelectedIndex());
            assertEquals(next.get(0), view.getSelectionModel().getSelectedItem());

            view.getItems().clear();
            layout(view);
            assertSelected(view);
            assertNull(view.getSelectionModel().getSelectedItem());
        });
    }
}
