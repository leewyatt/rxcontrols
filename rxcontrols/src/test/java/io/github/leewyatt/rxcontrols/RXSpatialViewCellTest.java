package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.SpatialViewTestSupport.Bay;
import io.github.leewyatt.rxcontrols.SpatialViewTestSupport.BayCell;
import io.github.leewyatt.rxcontrols.SpatialViewTestSupport.Log;
import io.github.leewyatt.rxcontrols.skins.RXSpatialViewSkin;
import javafx.beans.property.ListProperty;
import javafx.beans.property.SimpleListProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.onFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.waitPulses;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.cell;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.cells;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.copies;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.expectedIds;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.floor;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.ids;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.laidOut;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.layout;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.mouse;
import static io.github.leewyatt.rxcontrols.SpatialViewTestSupport.view;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Tests which cell stands for which item after the list changed, and what happens to the focus. */
class RXSpatialViewCellTest {

    private static final int ID = 101;
    private static final Function<Bay, Object> BY_ID = bay -> bay.id;
    private static final Function<Bay, Object> NO_KEY = null;
    private static final Function<Bay, Object> NULL_KEY = bay -> null;

    @BeforeAll
    static void start() throws InterruptedException {
        SpatialViewTestSupport.collectErrors();
    }

    @AfterEach
    void noListenerFailed() throws InterruptedException {
        SpatialViewTestSupport.assertNoErrors();
    }

    @AfterAll
    static void stop() throws InterruptedException {
        SpatialViewTestSupport.stopCollecting();
    }

    /** A change made between pressing and releasing the button of a card. */
    private static final class Trial {
        final ObservableList<Bay> bays;
        final Log log = new Log();
        final RXSpatialView<Bay> view;
        /** The bays the button fired for. */
        final List<Integer> fired;
        final boolean sameCell;

        Trial(ObservableList<Bay> bays, Function<Bay, Object> key, Consumer<RXSpatialView<Bay>> change) {
            this(bays, bays, key, change);
        }

        Trial(ObservableList<Bay> bays, ObservableList<Bay> shown, Function<Bay, Object> key,
              Consumer<RXSpatialView<Bay>> change) {
            this.bays = bays;
            view = laidOut(view(shown, log));
            view.setItemKeyFactory(key);
            BayCell cell = cell(view, shown.size() > 1 ? ID : shown.get(0).id);
            mouse(cell.button, MouseEvent.MOUSE_PRESSED, 5, 5);
            assertTrue(cell.button.isArmed());
            log.reset();
            change.accept(view);
            assertEquals(0, log.bound + log.cleared, "nothing is shown before the layout pass");
            layout(view);
            sameCell = cell == cell(view, shown.size() > 1 ? ID : shown.get(0).id);
            mouse(cell.button, MouseEvent.MOUSE_RELEASED, 5, 5);
            fired = List.copyOf(log.fired);
        }
    }

    private static Trial press(Function<Bay, Object> key, Consumer<RXSpatialView<Bay>> change) {
        return new Trial(floor(100, 100), key, change);
    }

    /** Types into the card before the change; returns "text@bay" while typing goes on, or what was saved. */
    private static String type(ObservableList<Bay> shown, Function<Bay, Object> key, Consumer<RXSpatialView<Bay>> change) {
        Log log = new Log();
        RXSpatialView<Bay> view = laidOut(view(shown, log));
        view.setItemKeyFactory(key);
        Scene scene = view.getScene();
        BayCell cell = cell(view, shown.size() > 1 ? ID : shown.get(0).id);
        cell.field.requestFocus();
        assertSame(cell.field, scene.getFocusOwner());
        cell.field.setText("half");
        scene.focusOwnerProperty().addListener((observable, old, owner) ->
                log.saved.add((cell.getItem() == null ? "nothing" : cell.getItem().toString()) + "=" + cell.field.getText()));
        change.accept(view);
        layout(view);
        if (scene.getFocusOwner() == cell.field) {
            assertTrue(log.saved.isEmpty());
            return "typing " + cell.field.getText() + " in " + cell.getItem();
        }
        assertSame(view, scene.getFocusOwner());
        return "saved " + log.saved;
    }

    private static String type(Function<Bay, Object> key, Consumer<RXSpatialView<Bay>> change) {
        return type(floor(100, 100), key, change);
    }

    // ==================== Moved items ====================

    @Test
    void aMovedItemKeepsItsCellWithoutAnUpdate() throws Exception {
        runFx(() -> {
            for (Function<Bay, Object> key : Arrays.asList(NO_KEY, BY_ID)) {
                for (Consumer<RXSpatialView<Bay>> change : List.<Consumer<RXSpatialView<Bay>>>of(
                        view -> view.getItems().sort(Comparator.comparingInt(bay -> -bay.id)),
                        view -> view.getItems().add(0, new Bay(77777, null, "")),
                        view -> view.getItems().remove(50, 100))) {
                    Trial trial = press(key, change);
                    assertEquals(List.of(ID), trial.fired);
                    assertTrue(trial.sameCell);
                    assertEquals(0, trial.log.bound);
                    BayCell cell = cell(trial.view, ID);
                    assertSame(cell.getItem(), trial.bays.get(cell.getIndex()));
                    assertEquals("typing half in #101", type(key, change));
                }
            }
        });
    }

    @Test
    void theIndexIsRightBeforeTheNextPass() throws Exception {
        runFx(() -> {
            ObservableList<Bay> bays = floor(10, 10);
            RXSpatialView<Bay> view = laidOut(view(bays, new Log()));
            BayCell first = cell(view, 0);
            BayCell second = cell(view, 1);
            bays.remove(first.getIndex());
            assertEquals(-1, first.getIndex());
            assertEquals(0, second.getIndex());
            bays.remove(second.getIndex());
            layout(view);
            assertNull(cell(view, 0));
            assertNull(cell(view, 1));
            assertNotNull(cell(view, 2));
        });
    }

    @Test
    void theSameObjectsInAnotherOrderAreEachUpdatedOnce() throws Exception {
        runFx(() -> {
            for (Function<Bay, Object> key : Arrays.asList(NO_KEY, BY_ID)) {
                Consumer<RXSpatialView<Bay>> change = view -> {
                    List<Bay> reversed = new ArrayList<>(view.getItems());
                    Collections.reverse(reversed);
                    view.getItems().setAll(reversed);
                };
                Trial trial = press(key, change);
                assertEquals(List.of(ID), trial.fired);
                assertEquals(cells(trial.view).size(), trial.log.bound);
                assertEquals(0, trial.log.cleared);
                assertEquals("typing half in #101", type(key, change));
            }
        });
    }

    @Test
    void anItemTakenOutAndPutBackKeepsItsCell() throws Exception {
        runFx(() -> {
            Consumer<RXSpatialView<Bay>> toFront = view -> {
                Bay bay = view.getItems().remove(ID);
                view.getItems().add(bay);
            };
            Trial trial = press(NO_KEY, toFront);
            assertEquals(List.of(ID), trial.fired);
            assertTrue(trial.sameCell);
            List<RXSpatialCell<Bay>> cells = cells(trial.view);
            assertEquals(ID, cells.get(cells.size() - 1).getItem().id, "drawn above all others");
            assertEquals("typing half in #101", type(NO_KEY, toFront));
        });
    }

    @Test
    void aBoundListPropertyMovesTheCellsOnce() throws Exception {
        runFx(() -> {
            for (Function<Bay, Object> key : Arrays.asList(NO_KEY, BY_ID)) {
                Log log = new Log();
                ListProperty<Bay> rows = new SimpleListProperty<>(floor(20, 20));
                RXSpatialView<Bay> view = view(FXCollections.observableArrayList(), log);
                view.setItemKeyFactory(key);
                view.itemsProperty().bind(rows);
                laidOut(view);
                BayCell cell = cell(view, ID);
                log.reset();

                rows.add(0, new Bay(77777, null, ""));
                assertEquals(ID + 1, cell.getIndex());
                layout(view);
                assertArrayEquals(expectedIds(view, 200), ids(view));
                rows.remove(0, 3);
                assertEquals(ID - 2, cell.getIndex());
                layout(view);
                assertArrayEquals(expectedIds(view, 200), ids(view));
                assertSame(cell, cell(view, ID));
                assertEquals(0, log.bound);

                rows.set(floor(3, 3));
                layout(view);
                assertArrayEquals(expectedIds(view, 200), ids(view));
                rows.remove(0);
                layout(view);
                assertArrayEquals(new int[] {1, 2, 3, 4, 5, 6, 7, 8}, ids(view));
                rows.clear();
                layout(view);
                assertArrayEquals(new int[0], ids(view));
            }
        });
    }

    // ==================== Replaced items ====================

    @Test
    void anItemReplacedByItsNewStateKeepsItsCell() throws Exception {
        runFx(() -> {
            for (Function<Bay, Object> key : Arrays.asList(NO_KEY, BY_ID)) {
                Consumer<RXSpatialView<Bay>> change = view -> {
                    Bay bay = view.getItems().get(ID).with("alarm");
                    bay.bounds = new Rectangle2D(300, 200, 180, 130);
                    view.getItems().set(ID, bay);
                };
                Trial trial = press(key, change);
                assertEquals(List.of(ID), trial.fired);
                assertEquals(1, trial.log.bound);
                BayCell cell = cell(trial.view, ID);
                assertEquals("#101 alarm", cell.title.getText());
                assertEquals(new Point2D(300, 200), cell.localToScene(0, 0));
                assertEquals("typing half in #101", type(key, change));
            }
        });
    }

    @Test
    void anotherItemInTheSamePlaceTakesTheCellOnlyWithoutKeys() throws Exception {
        runFx(() -> {
            Consumer<RXSpatialView<Bay>> change = view -> view.getItems().set(ID,
                    new Bay(9, new Rectangle2D(240, 184, 200, 144), "other"));
            assertEquals(List.of(9), press(NO_KEY, change).fired);
            assertEquals(List.of(), press(BY_ID, change).fired);
            assertEquals(List.of(), press(NULL_KEY, change).fired);
            assertEquals("typing  in #9", type(NO_KEY, change));
            assertEquals("saved [#101=half]", type(BY_ID, change));
            assertEquals("saved [#101=half]", type(NULL_KEY, change));
        });
    }

    @Test
    void aSnapshotKeepsTheCellsOnlyWithKeys() throws Exception {
        runFx(() -> {
            List<Consumer<RXSpatialView<Bay>>> changes = List.of(
                    view -> view.getItems().setAll(copies(view.getItems(), "new")),
                    view -> view.setItems(FXCollections.observableArrayList(copies(view.getItems(), "new"))),
                    view -> {
                        List<Bay> fresh = copies(view.getItems(), "new");
                        Collections.reverse(fresh);
                        view.getItems().setAll(fresh);
                    });
            for (Consumer<RXSpatialView<Bay>> change : changes) {
                Trial keyed = press(BY_ID, change);
                assertEquals(List.of(ID), keyed.fired);
                assertEquals("#101 new", cell(keyed.view, ID).title.getText(), "change " + changes.indexOf(change));
                assertEquals(0, keyed.log.created);
                assertEquals("typing half in #101", type(BY_ID, change));
                for (Function<Bay, Object> key : Arrays.asList(NO_KEY, NULL_KEY)) {
                    Trial trial = press(key, change);
                    assertEquals(List.of(), trial.fired);
                    assertArrayEquals(expectedIds(trial.view, 200), ids(trial.view));
                    assertEquals("saved [#101=half]", type(key, change));
                }
            }
        });
    }

    @Test
    void theOnlyItemReplacedByAnotherOne() throws Exception {
        runFx(() -> {
            Bay one = new Bay(1, new Rectangle2D(0, 0, 200, 144), "");
            Bay two = new Bay(2, new Rectangle2D(0, 0, 200, 144), "");
            Consumer<RXSpatialView<Bay>> set = view -> view.getItems().set(0, two);
            Consumer<RXSpatialView<Bay>> setAll = view -> view.getItems().setAll(two);
            Consumer<RXSpatialView<Bay>> newList = view -> view.setItems(FXCollections.observableArrayList(two));
            for (Consumer<RXSpatialView<Bay>> change : List.of(set, setAll)) {
                assertEquals(List.of(2), new Trial(FXCollections.observableArrayList(one), NO_KEY, change).fired);
                assertEquals(List.of(), new Trial(FXCollections.observableArrayList(one), BY_ID, change).fired);
                assertEquals(List.of(), new Trial(FXCollections.observableArrayList(one), NULL_KEY, change).fired);
                assertEquals("saved [#1=half]", type(FXCollections.observableArrayList(one), BY_ID, change));
            }
            for (Function<Bay, Object> key : Arrays.asList(NO_KEY, BY_ID, NULL_KEY)) {
                assertEquals(List.of(), new Trial(FXCollections.observableArrayList(one), key, newList).fired);
            }
            for (Function<Bay, Object> key : Arrays.asList(NO_KEY, BY_ID, NULL_KEY)) {
                ObservableList<Bay> all = FXCollections.observableArrayList(one, two);
                FilteredList<Bay> filtered = new FilteredList<>(all, bay -> bay == one);
                Consumer<RXSpatialView<Bay>> filter = view -> filtered.setPredicate(bay -> bay == two);
                assertEquals(key == null ? List.of(2) : List.of(), new Trial(all, filtered, key, filter).fired);
            }
        });
    }

    @Test
    void aFilterKeepsTheCellsOfWhatIsLeft() throws Exception {
        runFx(() -> {
            ObservableList<Bay> all = floor(100, 100);
            FilteredList<Bay> filtered = new FilteredList<>(all, bay -> true);
            Trial trial = new Trial(all, filtered, NO_KEY, view -> filtered.setPredicate(bay -> bay.id % 2 == 1));
            assertEquals(List.of(ID), trial.fired);
            assertEquals(0, trial.log.created);
            assertArrayEquals(expectedIds(trial.view, 200), ids(trial.view));
        });
    }

    @Test
    void repeatedKeysAreAllShown() throws Exception {
        runFx(() -> {
            ObservableList<Bay> bays = floor(10, 10);
            RXSpatialView<Bay> view = laidOut(view(bays, new Log()));
            view.setItemKeyFactory(bay -> bay.id % 3);
            for (int i = 0; i < 3; i++) {
                bays.setAll(copies(bays, "round " + i));
                layout(view);
                assertArrayEquals(expectedIds(view, 200), ids(view));
            }
        });
    }

    // ==================== Focus ====================

    @Test
    void aCellWithTheFocusStaysUntilTheFocusLeaves() throws Exception {
        runFx(() -> {
            Log log = new Log();
            RXSpatialView<Bay> view = laidOut(view(floor(100, 100), log));
            BayCell cell = cell(view, ID);
            cell.field.requestFocus();
            cell.field.setText("half");
            view.centerOn(new Point2D(9000, 9000));
            layout(view);
            assertSame(cell, cell(view, ID));
            assertTrue(cell.isVisible());
            assertEquals(new Point2D(240 - 8400, 184 - 8600), cell.localToScene(0, 0));
            assertEquals(expectedIds(view, 200).length + 1, cells(view).size());
            view.centerOn(new Point2D(0, 0));
            layout(view);
            assertSame(cell.field, view.getScene().getFocusOwner());
            assertEquals("half", cell.field.getText());
            view.centerOn(new Point2D(9000, 9000));
            layout(view);
            view.requestFocus();
            layout(view);
            assertNull(cell(view, ID));
            assertArrayEquals(expectedIds(view, 200), ids(view));
        });
    }

    @Test
    void aBufferedCellIsHiddenOnceTheFocusLeaves() throws Exception {
        runFx(() -> {
            RXSpatialView<Bay> view = laidOut(view(floor(100, 100), new Log()));
            BayCell cell = cell(view, 0);
            cell.field.requestFocus();
            view.scrollBy(300, 0);
            layout(view);
            assertSame(cell, cell(view, 0));
            assertTrue(cell.isVisible());
            view.requestFocus();
            layout(view);
            assertSame(cell, cell(view, 0));
            assertFalse(cell.isVisible());
        });
    }

    @Test
    void theItemIsStillThereWhenTheFocusLeavesARemovedCard() throws Exception {
        runFx(() -> {
            assertEquals("saved [#101=half]", type(BY_ID, view -> view.getItems().remove(ID)));
            assertEquals("saved [#101=half]", type(BY_ID, view -> view.getItems().clear()));
            assertEquals("saved [#101=half]", type(BY_ID, view -> view.setItems(null)));
            assertEquals("saved [#101=half]", type(BY_ID, view -> view.setCellFactory(v -> new BayCell(new Log()))));
            assertEquals("saved [#101=half]", type(BY_ID, view -> view.setSkin(null)));
            assertEquals("saved [#101=half]", type(BY_ID, view -> view.setSkin(new RXSpatialViewSkin<>(view) {
            })));
            assertEquals("saved [#101=half]", type(BY_ID, view -> {
                view.getItems().get(ID).bounds = null;
                view.refresh(view.getItems().get(ID));
            }));
            assertEquals("saved [#101=half]", type(BY_ID, view -> {
                view.setPlaceholder(new StackPane());
                view.getItems().clear();
            }));
        });
    }

    @Test
    void aListClearedAndFilledAgainAtOnceKeepsTheEditor() throws Exception {
        runFx(() -> {
            Consumer<RXSpatialView<Bay>> change = view -> {
                view.setPlaceholder(new StackPane());
                List<Bay> fresh = copies(view.getItems(), "new");
                view.getItems().clear();
                view.getItems().addAll(fresh);
            };
            assertEquals("typing half in #101", type(BY_ID, change));
            assertEquals("saved [#101=half]", type(NO_KEY, change));
        });
    }

    @Test
    void sortingKeepsTheFocusAndTheSelectedText() throws Exception {
        runFx(() -> {
            ObservableList<Bay> bays = floor(100, 100);
            RXSpatialView<Bay> view = laidOut(view(bays, new Log()));
            BayCell cell = cell(view, ID);
            cell.field.requestFocus();
            cell.field.setText("half");
            cell.field.selectRange(1, 3);
            bays.sort(Comparator.comparingInt(bay -> -bay.id));
            layout(view);
            assertSame(cell.field, view.getScene().getFocusOwner());
            assertEquals("al", cell.field.getSelectedText());
        });
    }

    @Test
    void anEditorInAWindowSavesBeforeItsCardIsReleased() throws Exception {
        ObservableList<Bay> bays = floor(100, 100);
        Log log = new Log();
        RXSpatialView<Bay> view = onFx(() -> view(bays, log));
        Stage stage = onFx(() -> {
            Stage window = new Stage();
            window.setScene(new Scene(view, 1200, 800));
            window.show();
            window.requestFocus();
            return window;
        });
        waitPulses(300);
        assumeTrue(onFx(stage::isFocused), "the window did not get the focus");
        runFx(() -> {
            cell(view, ID).field.requestFocus();
            cell(view, ID).field.setText("half");
        });
        waitPulses(100);
        runFx(() -> {
            assertTrue(cell(view, ID).field.isFocused());
            bays.remove(ID);
        });
        waitPulses(100);
        runFx(() -> {
            assertEquals(List.of("#101=half"), log.saved);
            assertTrue(view.isFocused());
            stage.close();
        });
    }

    // ==================== Application code during a pass ====================

    /** Jumps to another area and runs an action while one of the used cells gets its new item there. */
    private static RXSpatialView<Bay> interrupted(ObservableList<Bay> bays, Consumer<RXSpatialView<Bay>> action) {
        boolean[] armed = new boolean[1];
        RXSpatialView<Bay> view = new RXSpatialView<>(bays);
        view.setItemBoundsFactory(bay -> bay.bounds);
        view.setCellFactory(v -> new RXSpatialCell<>() {
            @Override
            protected void updateItem(Bay bay, boolean empty) {
                super.updateItem(bay, empty);
                setText(empty ? null : bay.toString());
                if (!empty && bay.id == 5050 && armed[0]) {
                    armed[0] = false;
                    action.accept(view);
                }
            }
        });
        laidOut(view);
        view.scrollTo(5050, RXScrollAlignment.CENTER);
        armed[0] = true;
        layout(view);
        assertFalse(armed[0]);
        layout(view);
        return view;
    }

    @Test
    void aPassInterruptedByApplicationCodeIsCompletedByTheNextOne() throws Exception {
        runFx(() -> {
            ObservableList<Bay> bays = floor(100, 100);
            RXSpatialView<Bay> view = interrupted(bays, v -> bays.remove(0, 4000));
            assertArrayEquals(expectedIds(view, 200), ids(view));
            assertTrue(cells(view).stream().allMatch(cell -> bays.get(cell.getIndex()) == cell.getItem()));

            view = interrupted(floor(100, 100), v -> v.setItems(floor(3, 3)));
            assertArrayEquals(expectedIds(view, 200), ids(view));
            assertEquals(9, ids(view).length);

            view = interrupted(floor(100, 100), v -> v.setCellFactory(null));
            assertArrayEquals(expectedIds(view, 200), ids(view));
        });
    }

    // ==================== Style and factory ====================

    @Test
    void cellsAreStyledInTheFrameTheyAppearIn() throws Exception {
        RXSpatialView<Bay> view = onFx(() -> view(floor(100, 100), new Log()));
        List<String> unstyled = new ArrayList<>();
        int[] checked = new int[1];
        Stage stage = onFx(() -> {
            Stage window = PulseTestSupport.show(view);
            window.setWidth(900);
            window.setHeight(700);
            return window;
        });
        waitPulses(300);
        runFx(() -> {
            view.getScene().addPostLayoutPulseListener(() -> {
                for (RXSpatialCell<Bay> cell : cells(view)) {
                    checked[0]++;
                    // Modena's padding of a button; a button without styles has none.
                    if (cell.isVisible() && ((BayCell) cell).button.getPadding().getLeft() == 0) {
                        unstyled.add(cell.getItem().toString());
                    }
                }
            });
            view.centerOn(new Point2D(20000, 15000));
        });
        waitPulses(100);
        runFx(() -> view.centerOn(new Point2D(9000, 9000)));
        waitPulses(100);
        runFx(() -> {
            assertTrue(checked[0] > 0);
            assertEquals(List.of(), unstyled);
            stage.close();
        });
    }

    @Test
    void anotherFactoryReplacesAllCells() throws Exception {
        runFx(() -> {
            Log log = new Log();
            RXSpatialView<Bay> view = laidOut(view(floor(100, 100), log));
            List<RXSpatialCell<Bay>> old = cells(view);
            view.setCellFactory(null);
            assertEquals(0, log.cleared);
            layout(view);
            assertTrue(old.stream().allMatch(cell -> cell.isEmpty() && cell.getParent() == null));
            assertEquals("#0", cells(view).get(0).getText());
            assertNotSame(old.get(0), cells(view).get(0));
        });
    }

    @Test
    void aTouchingNeighborSharesTheEdge() throws Exception {
        runFx(() -> {
            ObservableList<Bay> bays = FXCollections.observableArrayList();
            for (int i = 0; i < 12; i++) {
                bays.add(new Bay(i, new Rectangle2D(i * 33.3, 0, 33.3, 20), ""));
            }
            RXSpatialView<Bay> view = laidOut(view(bays, new Log()));
            for (int i = 1; i < 12; i++) {
                assertEquals(cell(view, i - 1).getBoundsInParent().getMaxX(), cell(view, i).getLayoutX());
                assertEquals(Math.rint(cell(view, i).getLayoutX()), cell(view, i).getLayoutX());
            }
        });
    }
}
