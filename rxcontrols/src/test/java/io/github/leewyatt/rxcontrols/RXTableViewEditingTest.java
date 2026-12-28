package io.github.leewyatt.rxcontrols;

import com.sun.javafx.scene.SceneHelper;
import io.github.leewyatt.rxcontrols.event.RXTableCellEditEvent;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.Observable;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.ObservableListBase;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.event.Event;
import javafx.event.EventType;
import javafx.geometry.Bounds;
import javafx.geometry.Orientation;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Labeled;
import javafx.scene.control.ListCell;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.TextField;
import javafx.scene.control.skin.ComboBoxListViewSkin;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.StringConverter;
import javafx.util.converter.IntegerStringConverter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests of cell editing in {@link RXTableView}: which cells edit, the gestures that
 * start an edit, how an edit ends, the edit events, an editing row scrolled out of view,
 * the items and columns changing during an edit, and the text field, check box and combo
 * box cells.
 */
public class RXTableViewEditingTest {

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
        // One test shows a window; hiding the last one must not stop the toolkit.
        Platform.setImplicitExit(false);
        Platform.runLater(() -> Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA));
    }

    // ==================== Which cells edit ====================

    @Test
    public void onlyEditableCellsWithAnEditorEdit() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.table.setEditable(false);
            f.table.edit(1, f.name);
            pump(f.root);
            assertNull(f.table.getEditingCell(), "the table is not editable");

            f.table.setEditable(true);
            f.table.edit(1, f.note);
            pump(f.root);
            assertNull(f.table.getEditingCell(), "a cell without an editor does not edit");

            f.name.setEditable(false);
            f.table.edit(1, f.name);
            assertNull(f.table.getEditingCell(), "the column is not editable");
            f.name.setEditable(true);

            f.table.setRowFactory(table -> {
                RXTableRow<Person> row = new RXTableRow<>();
                row.setEditable(false);
                return row;
            });
            pump(f.root);
            f.table.edit(1, f.name);
            assertNull(f.table.getEditingCell(), "the row is not editable");
            f.table.setRowFactory(null);
            pump(f.root);

            f.table.edit(99, f.name);
            pump(f.root);
            assertNull(f.table.getEditingCell(), "no such row");

            f.table.edit(1, f.name);
            assertEquals(new RXTableView.EditingCell<>(1, f.name), f.table.getEditingCell());
        });
    }

    @Test
    public void pinnedRowsDoNotEdit() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.table.getPinnedTopItems().add(new Person("Pinned", 1, true));
            pump(f.root);
            RXTableCell<?, ?> pinned = null;
            for (Node node : f.table.lookupAll(".rx-text-field-table-cell")) {
                RXTableCell<?, ?> cell = (RXTableCell<?, ?>) node;
                if (cell.getTableRow() != null && cell.getTableRow().getPinnedSide() == RXTableRow.PinnedSide.TOP
                        && cell.getTableColumn() == f.name) {
                    pinned = cell;
                }
            }
            assertNotNull(pinned, "the pinned row has a name cell");
            pinned.startEdit();
            assertFalse(pinned.isEditing());
            assertNull(f.table.getEditingCell());
        });
    }

    // ==================== Start, commit, cancel ====================

    @Test
    public void enterCommitsToThePropertyAndReturnsTheFocus() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.table.edit(1, f.name);
            TextField editor = f.editor();
            assertEquals("Person 1", editor.getText(), "the editor starts with the value");
            assertTrue(hasPseudo(f.cell(1, f.name), "editing"));

            editor.setText("Ada");
            key(editor, KeyCode.ENTER);
            assertEquals("Ada", f.items.get(1).name.get(), "the default handler writes the property");
            assertNull(f.table.getEditingCell());
            assertEquals("Ada", f.cell(1, f.name).getText());
            assertNull(f.cell(1, f.name).getGraphic(), "the editor is gone");
            assertFalse(hasPseudo(f.cell(1, f.name), "editing"));
            assertSame(f.table, f.root.getScene().getFocusOwner(), "the focus is back on the table");
            assertEquals(List.of("START 1 null", "COMMIT 1 Ada"), f.log);
        });
    }

    @Test
    public void escapeCancelsAndIsConsumedOnlyWhileEditing() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.table.requestFocus();
            KeyEvent idle = keyEvent(KeyCode.ESCAPE);
            f.table.fireEvent(idle);
            List<Boolean> reached = new ArrayList<>();
            f.root.addEventHandler(KeyEvent.KEY_PRESSED, event -> reached.add(event.getCode() == KeyCode.ESCAPE));
            key(f.table, KeyCode.ESCAPE);
            assertEquals(List.of(true), reached, "without an edit the table leaves Escape alone");

            f.table.edit(1, f.name);
            TextField editor = f.editor();
            editor.setText("Ada");
            key(editor, KeyCode.ESCAPE);
            assertEquals("Person 1", f.items.get(1).name.get());
            assertNull(f.table.getEditingCell());
            assertEquals("Person 1", f.cell(1, f.name).getText());
            assertSame(f.table, f.root.getScene().getFocusOwner());
            assertEquals(List.of("START 1 null", "CANCEL 1 null"), f.log);
            assertEquals(List.of(true), reached, "the Escape that cancels goes no further");
        });
    }

    @Test
    public void aHandlerOfItsOwnStoresTheValueOfRecordRows() throws Exception {
        onFx(() -> {
            ObservableList<Entry> items = FXCollections.observableArrayList();
            for (int i = 0; i < 10; i++) {
                items.add(new Entry("Entry " + i, i));
            }
            RXTableView<Entry> table = new RXTableView<>(items);
            RXTableColumn<Entry, String> title = new RXTableColumn<>("Title");
            title.setCellValueFactory(features -> new ReadOnlyObjectWrapper<>(features.getValue().title()));
            title.setCellFactory(RXTextFieldTableCell.forTableColumn());
            title.setOnEditCommit(event -> items.set(items.indexOf(event.getRowValue()),
                    new Entry(event.getNewValue(), event.getRowValue().amount())));
            RXTableColumn<Entry, String> upper = new RXTableColumn<>("Upper");
            upper.setCellValueFactory(features ->
                    new ReadOnlyObjectWrapper<>(features.getValue().title().toUpperCase()));
            table.getColumns().add(title);
            table.getColumns().add(upper);
            table.setEditable(true);
            List<String> log = logOf(table);
            VBox root = host(table);
            pump(root);

            press(cellIn(table, 2, upper), 1, false);
            table.edit(2, title);
            TextField editor = (TextField) root.getScene().getFocusOwner();
            editor.setText("Changed");
            key(editor, KeyCode.ENTER);
            pump(root);
            assertEquals(new Entry("Changed", 2), items.get(2));
            assertEquals(List.of(2), table.getSelectionModel().getSelectedIndices(), "the row stays selected");
            assertEquals(2, table.getFocusedIndex(), "and under the cursor");
            assertEquals("Changed", cellIn(table, 2, title).getText());
            assertEquals("CHANGED", cellIn(table, 2, upper).getText(), "the row's other cells read the model again");
            assertEquals(List.of("START 2 null", "COMMIT 2 Changed"), log, "replacing the item cancels nothing");
        });
    }

    @Test
    public void aReplacedRowThatSortsElsewhereIsLeftToTheHandler() throws Exception {
        onFx(() -> {
            ObservableList<Entry> source = FXCollections.observableArrayList();
            for (int i = 0; i < 10; i++) {
                source.add(new Entry("Entry " + i, i));
            }
            SortedList<Entry> sorted = new SortedList<>(source, Comparator.comparing(Entry::title));
            RXTableView<Entry> table = new RXTableView<>(sorted);
            AtomicBoolean reselect = new AtomicBoolean();
            RXTableColumn<Entry, String> title = new RXTableColumn<>("Title");
            title.setCellValueFactory(features -> new ReadOnlyObjectWrapper<>(features.getValue().title()));
            title.setCellFactory(RXTextFieldTableCell.forTableColumn());
            title.setOnEditCommit(event -> {
                Entry changed = new Entry(event.getNewValue(), event.getRowValue().amount());
                source.set(source.indexOf(event.getRowValue()), changed);
                if (reselect.get()) {
                    table.getSelectionModel().select(sorted.indexOf(changed));
                }
            });
            table.getColumns().add(title);
            table.setEditable(true);
            table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            VBox root = host(table);
            pump(root);

            table.getSelectionModel().selectIndices(4, 9);
            table.edit(9, title);
            TextField editor = (TextField) root.getScene().getFocusOwner();
            editor.setText("Alpha");
            key(editor, KeyCode.ENTER);
            pump(root);
            assertEquals(new Entry("Alpha", 9), sorted.get(0));
            assertEquals(List.of(5), table.getSelectionModel().getSelectedIndices(),
                    "the row that took the index is not selected in its place");

            reselect.set(true);
            table.edit(9, title);
            editor = (TextField) root.getScene().getFocusOwner();
            editor.setText("Beta");
            key(editor, KeyCode.ENTER);
            pump(root);
            assertEquals(new Entry("Beta", 8), sorted.get(1));
            assertEquals(List.of(1, 6), table.getSelectionModel().getSelectedIndices(),
                    "the handler's selection of the new item stands");
        });
    }

    @Test
    public void aCommitThatStoresNothingShowsTheModelValue() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.name.setOnEditCommit(event -> {
            });
            f.table.edit(1, f.name);
            TextField editor = f.editor();
            editor.setText("Ada");
            key(editor, KeyCode.ENTER);
            assertEquals("Person 1", f.items.get(1).name.get());
            assertEquals("Person 1", f.cell(1, f.name).getText());
        });
    }

    @Test
    public void rowsWithoutObservableValuesShowACommitEverywhere() throws Exception {
        onFx(() -> {
            ObservableList<int[]> items = FXCollections.observableArrayList();
            for (int i = 0; i < 5; i++) {
                items.add(new int[] {i});
            }
            RXTableView<int[]> table = new RXTableView<>(items);
            RXTableColumn<int[], Integer> value = new RXTableColumn<>("Value");
            value.setCellValueFactory(features -> new ReadOnlyObjectWrapper<>(features.getValue()[0]));
            value.setConverter(new IntegerStringConverter());
            value.setCellFactory(RXTextFieldTableCell.forTableColumn());
            value.setOnEditCommit(event -> event.getRowValue()[0] = event.getNewValue());
            value.setSummaryFactory(rows -> String.valueOf(rows.stream().mapToInt(row -> row[0]).sum()));
            RXTableColumn<int[], Integer> twice = new RXTableColumn<>("Twice");
            twice.setCellValueFactory(features -> new ReadOnlyObjectWrapper<>(features.getValue()[0] * 2));
            table.getColumns().add(value);
            table.getColumns().add(twice);
            table.setEditable(true);
            table.setSummaryRowVisible(true);
            VBox root = host(table);
            pump(root);
            assertTrue(summaryTexts(table).contains("10"));

            table.edit(0, value);
            TextField editor = (TextField) root.getScene().getFocusOwner();
            editor.setText("40");
            key(editor, KeyCode.ENTER);
            pump(root);
            assertEquals("40", cellIn(table, 0, value).getText());
            assertEquals("80", cellIn(table, 0, twice).getText());
            assertTrue(summaryTexts(table).contains("50"), "the summary is computed again: " + summaryTexts(table));
        });
    }

    @Test
    public void rejectedTextStaysOnEnterAndCancelsOnFocusLoss() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.table.edit(1, f.age);
            TextField editor = f.editor();
            editor.setText("abc");
            key(editor, KeyCode.ENTER);
            assertEquals(new RXTableView.EditingCell<>(1, f.age), f.table.getEditingCell(), "still editing");
            assertTrue(hasPseudo(f.cell(1, f.age), "invalid"));
            editor.setText("abcd");
            assertFalse(hasPseudo(f.cell(1, f.age), "invalid"), "typing clears the mark");

            f.other.requestFocus();
            assertNull(f.table.getEditingCell());
            assertEquals(31, f.items.get(1).age.get());
            assertEquals(List.of("START 1 null", "CANCEL 1 null"), f.log);

            f.table.edit(1, f.age);
            editor = f.editor();
            editor.setText("52");
            key(editor, KeyCode.ENTER);
            assertEquals(52, f.items.get(1).age.get());
        });
    }

    @Test
    public void theTableCommitsTheEditOnRequest() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.table.commitEdit();
            assertEquals(List.of(), f.log, "nothing to commit");
            f.table.edit(1, f.name);
            f.editor().setText("Ada");
            f.table.commitEdit();
            assertEquals("Ada", f.items.get(1).name.get());
            assertNull(f.table.getEditingCell());
            assertSame(f.table, f.root.getScene().getFocusOwner());
        });
    }

    @Test
    public void aCommitHandlerMayEditTheNextRow() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.name.setOnEditCommit(event -> {
                event.getRowValue().name.set(event.getNewValue());
                f.table.edit(event.getIndex() + 1, f.name);
            });
            f.table.edit(1, f.name);
            TextField editor = f.editor();
            editor.setText("Ada");
            key(editor, KeyCode.ENTER);
            pump(f.root);
            assertEquals("Ada", f.items.get(1).name.get());
            assertEquals(new RXTableView.EditingCell<>(2, f.name), f.table.getEditingCell());
            assertEquals("Person 2", f.editor().getText(), "the next editor has the focus");
        });
    }

    @Test
    public void editMovesTheCursorToTheCell() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.table.edit(3, f.age);
            assertEquals(3, f.table.getFocusedIndex());
            assertSame(f.age, f.table.getFocusedColumn());
            key(f.editor(), KeyCode.ESCAPE);
            f.table.edit(4, f.note);
            assertEquals(3, f.table.getFocusedIndex(), "a cell that declines leaves the cursor");
        });
    }

    @Test
    public void anotherEditCancelsTheOneInProgress() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.table.edit(1, f.name);
            f.editor().setText("typed");
            f.table.edit(2, f.name);
            pump(f.root);
            assertEquals(new RXTableView.EditingCell<>(2, f.name), f.table.getEditingCell());
            assertEquals("Person 1", f.items.get(1).name.get());
            assertEquals(List.of("START 1 null", "CANCEL 1 null", "START 2 null"), f.log);

            f.table.setEditable(false);
            assertNull(f.table.getEditingCell(), "turning editable off cancels");
            assertEquals("CANCEL 2 null", f.log.get(f.log.size() - 1));
        });
    }

    // ==================== Gestures ====================

    @Test
    public void doubleClickEditsWhereItCanAndActivatesElsewhere() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            List<Integer> actions = new ArrayList<>();
            f.table.setOnAction(event -> actions.add(event.getIndex()));

            doubleClick(f.cell(3, f.name));
            assertEquals(new RXTableView.EditingCell<>(3, f.name), f.table.getEditingCell());
            assertEquals(List.of(), actions);
            key(f.editor(), KeyCode.ESCAPE);

            doubleClick(f.cell(4, f.note));
            assertNull(f.table.getEditingCell());
            assertEquals(List.of(4), actions, "a cell that does not edit activates its row");
        });
    }

    @Test
    public void f2AndEnterEditTheCursorCell() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            List<Integer> actions = new ArrayList<>();
            f.table.setOnAction(event -> actions.add(event.getIndex()));
            press(f.cell(2, f.name), 1, false);
            assertNull(f.table.getEditingCell(), "the first press only selects");

            key(f.table, KeyCode.F2);
            assertEquals(new RXTableView.EditingCell<>(2, f.name), f.table.getEditingCell());
            key(f.editor(), KeyCode.ESCAPE);

            key(f.table, KeyCode.ENTER);
            assertEquals(new RXTableView.EditingCell<>(2, f.name), f.table.getEditingCell());
            assertEquals(List.of(), actions);
            key(f.editor(), KeyCode.ESCAPE);

            key(f.table, KeyCode.RIGHT);
            key(f.table, KeyCode.RIGHT);
            key(f.table, KeyCode.RIGHT);
            assertSame(f.note, f.table.getFocusedColumn());
            key(f.table, KeyCode.ENTER);
            assertNull(f.table.getEditingCell());
            assertEquals(List.of(2), actions, "Enter on a cell that does not edit activates the row");
        });
    }

    @Test
    public void aClickOnASelectedRowEditsTheCell() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            press(f.cell(2, f.name), 1, false);
            assertNull(f.table.getEditingCell());
            press(f.cell(2, f.age), 1, true);
            assertNull(f.table.getEditingCell(), "a Shift click extends the selection");
            press(f.cell(2, f.age), 1, false);
            assertEquals(new RXTableView.EditingCell<>(2, f.age), f.table.getEditingCell());
            assertEquals(List.of(2), f.table.getSelectionModel().getSelectedIndices());
        });
    }

    @Test
    public void keysOfTheEditorAreNotTheTables() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            press(f.cell(2, f.name), 1, false);
            key(f.table, KeyCode.F2);
            TextField editor = f.editor();
            key(editor, KeyCode.DOWN);
            key(editor, KeyCode.PAGE_DOWN);
            assertEquals(2, f.table.getFocusedIndex(), "the cursor stays");
            assertEquals(new RXTableView.EditingCell<>(2, f.name), f.table.getEditingCell());
        });
    }

    @Test
    public void aClickOnASelectedRowEditsItsCellWhenAListenerOfTheSelectionRemovesARow() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            Person draft = f.items.get(0);
            Person pressed = f.items.get(3);
            // As a blank draft row that is removed when the selection leaves it.
            f.table.getSelectionModel().selectedItemProperty().addListener((observable, old, now) -> {
                if (old == draft) {
                    f.items.remove(draft);
                }
            });
            f.table.getSelectionModel().selectIndices(3, 0);
            press(f.cell(3, f.active), 1, false);
            pump(f.root);
            assertEquals(List.of("START 2 null", "COMMIT 2 true"), f.log);
            assertTrue(pressed.active.get());
        });
    }

    // ==================== Ending by focus and mouse ====================

    @Test
    public void focusMovingToAnotherNodeCommits() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.table.edit(1, f.name);
            f.editor().setText("Ada");
            f.other.requestFocus();
            assertEquals("Ada", f.items.get(1).name.get());
            assertNull(f.table.getEditingCell());
            assertSame(f.other, f.root.getScene().getFocusOwner(), "the focus stays where it went");
            assertEquals(List.of("START 1 null", "COMMIT 1 Ada"), f.log);
        });
    }

    @Test
    public void aPressElsewhereInTheTableCommitsFirst() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.table.edit(1, f.name);
            f.editor().setText("Ada");
            press(f.cell(4, f.note), 1, false);
            assertEquals("Ada", f.items.get(1).name.get());
            assertNull(f.table.getEditingCell());
            assertEquals(List.of(4), f.table.getSelectionModel().getSelectedIndices(), "then the press selects");

            f.table.edit(1, f.name);
            f.editor().setText("Grace");
            press(f.table.lookup(".column-header"), 1, false);
            assertEquals("Grace", f.items.get(1).name.get(), "a press on the header commits too");
        });
    }

    @Test
    public void aPressOnAScrollBarLeavesTheEditAlone() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(200);
            f.table.edit(1, f.name);
            TextField editor = f.editor();
            editor.setText("typed");
            Node thumb = f.table.lookup(".scroll-bar .thumb");
            assertNotNull(thumb, "the table scrolls");
            press(thumb, 1, false);
            assertEquals(new RXTableView.EditingCell<>(1, f.name), f.table.getEditingCell());
            assertSame(editor, f.root.getScene().getFocusOwner());
        });
    }

    @Test
    public void aPressInTheEditingCellKeepsTheEdit() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.table.edit(1, f.name);
            TextField editor = f.editor();
            editor.setText("Ada");
            press(f.cell(1, f.name), 1, false);
            assertEquals(new RXTableView.EditingCell<>(1, f.name), f.table.getEditingCell());
            assertSame(editor, f.root.getScene().getFocusOwner());
            assertEquals("Ada", editor.getText());
        });
    }

    @Test
    public void thePressedRowIsFoundAgainAfterACommitThatMovesRows() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            // The commit drops the edited row, as a filter on the edited value would.
            f.name.setOnEditCommit(event -> f.items.remove(event.getRowValue()));
            Person pressed = f.items.get(4);
            f.table.edit(1, f.name);
            press(f.cell(4, f.note), 1, false);
            assertEquals(19, f.items.size());
            assertSame(pressed, f.table.getSelectionModel().getSelectedItem(), "not the row now at index 4");
        });
    }

    // ==================== Scrolled out of view ====================

    @Test
    public void anEditScrolledOutOfViewKeepsItsEditor() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(200);
            f.table.edit(1, f.name);
            TextField editor = f.editor();
            editor.setText("typed");

            f.table.scrollTo(150);
            pump(f.root);
            assertEquals(new RXTableView.EditingCell<>(1, f.name), f.table.getEditingCell());
            assertSame(editor, f.root.getScene().getFocusOwner(), "the editor keeps the focus");
            RXTableRow<?> kept = rowAt(f.table, 1);
            assertNotNull(kept, "the row of the edit is kept");
            assertTrue(kept.getBoundsInParent().getMaxY() <= 0.0, "in its place above the rows in view");
            assertEquals("typed", editor.getText());
            assertTrue(f.log.equals(List.of("START 1 null")), "neither committed nor cancelled: " + f.log);

            // Typing brings the editor back.
            key(editor, KeyCode.A);
            pump(f.root);
            RXTableCell<?, ?> cell = f.cell(1, f.name);
            assertSame(editor, cell.getGraphic());
            assertTrue(cell.localToScene(cell.getBoundsInLocal()).getMinY() >= 0.0);

            key(editor, KeyCode.ENTER);
            f.table.scrollTo(150);
            pump(f.root);
            assertNull(rowAt(f.table, 1), "once the edit has ended the row is reused");
            assertEquals("typed", f.items.get(1).name.get());
        });
    }

    @Test
    public void anEditScrolledOutSidewaysKeepsItsEditor() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            List<RXTableColumn<Person, String>> extra = new ArrayList<>();
            for (int i = 0; i < 20; i++) {
                RXTableColumn<Person, String> column = new RXTableColumn<>("X" + i);
                column.setPrefWidth(120);
                column.setCellValueFactory(features -> new SimpleStringProperty("x"));
                extra.add(column);
            }
            f.table.getColumns().addAll(extra);
            pump(f.root);
            f.table.edit(1, f.name);
            TextField editor = f.editor();
            editor.setText("typed");

            f.table.scrollToColumn(extra.get(19));
            pump(f.root);
            assertNull(cellIn(f.table, 2, f.name), "the column is out of view: other rows gave its cells back");
            assertEquals(new RXTableView.EditingCell<>(1, f.name), f.table.getEditingCell());
            assertTrue(f.cell(1, f.name).getBoundsInParent().getMaxX() <= 0.0,
                    "the editing cell scrolls out with its column");
            assertSame(editor, f.root.getScene().getFocusOwner());
            assertEquals("typed", editor.getText());

            f.table.scrollToColumn(f.name);
            pump(f.root);
            assertSame(editor, f.cell(1, f.name).getGraphic());
            key(editor, KeyCode.ENTER);
            assertEquals("typed", f.items.get(1).name.get());

            f.table.scrollToColumn(extra.get(19));
            pump(f.root);
            assertNull(cellIn(f.table, 1, f.name), "once the edit has ended the cell is given back");

            // An edit that ends out of view gives its cell back without another scroll.
            f.table.scrollToColumn(f.name);
            pump(f.root);
            f.table.edit(1, f.name);
            f.table.scrollToColumn(extra.get(19));
            pump(f.root);
            assertNotNull(cellIn(f.table, 1, f.name));
            f.other.requestFocus();
            pump(f.root);
            assertNull(f.table.getEditingCell());
            assertNull(cellIn(f.table, 1, f.name));
        });
    }

    @Test
    public void editingACellOutOfViewScrollsToItFirst() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(200);
            f.table.edit(150, f.name);
            assertNull(f.table.getEditingCell(), "the cell has no node yet");
            pump(f.root);
            assertEquals(new RXTableView.EditingCell<>(150, f.name), f.table.getEditingCell());
            assertEquals("Person 150", f.editor().getText());
            assertNotNull(rowAt(f.table, 150));
        });
    }

    @Test
    public void aRowAddedAndEditedInOneGoEditsTheNewRow() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            Person added = new Person("New", 0, false);
            f.items.add(0, added);
            f.table.edit(0, f.name);
            pump(f.root);
            assertEquals(new RXTableView.EditingCell<>(0, f.name), f.table.getEditingCell());
            assertEquals("New", f.editor().getText());
            f.editor().setText("Named");
            key(f.editor(), KeyCode.ENTER);
            assertEquals("Named", added.name.get());
        });
    }

    @Test
    public void anEditCancelledWithItsCellGivesTheFocusBack() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.name.setFrozenSide(RXTableColumn.FrozenSide.START);
            pump(f.root);
            f.table.edit(1, f.age);
            f.editor();

            // Narrower than its frozen column, the table scrolls every column, in other cells.
            f.table.setPrefWidth(80);
            pump(f.root);
            assertNull(f.table.getEditingCell());
            assertEquals(List.of("START 1 null", "CANCEL 1 null"), f.log);
            assertSame(f.table, f.root.getScene().getFocusOwner(), "the focus is back on the table");
        });
    }

    // ==================== The model changing during an edit ====================

    @Test
    public void theEditFollowsItsRowItem() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            Person edited = f.items.get(5);
            f.table.edit(5, f.name);
            TextField editor = f.editor();
            editor.setText("typed");

            f.items.add(0, new Person("New", 0, false));
            pump(f.root);
            assertEquals(new RXTableView.EditingCell<>(6, f.name), f.table.getEditingCell());
            assertSame(editor, f.cell(6, f.name).getGraphic());
            assertEquals("typed", editor.getText());

            FXCollections.sort(f.items, Comparator.comparing((Person person) -> person.name.get()).reversed());
            pump(f.root);
            int index = f.items.indexOf(edited);
            assertEquals(new RXTableView.EditingCell<>(index, f.name), f.table.getEditingCell());
            assertEquals("typed", editor.getText());
            assertSame(editor, f.root.getScene().getFocusOwner());

            key(editor, KeyCode.ENTER);
            assertEquals("typed", edited.name.get(), "the value goes to the row that was edited");

            f.table.edit(f.items.indexOf(edited), f.name);
            pump(f.root);
            f.items.remove(edited);
            assertNull(f.table.getEditingCell(), "the edit ends with its row");
            assertEquals("CANCEL", f.log.get(f.log.size() - 1).split(" ")[0]);
        });
    }

    @Test
    public void aModelChangeLeavesTheTypedTextAlone() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.table.edit(1, f.name);
            TextField editor = f.editor();
            editor.setText("typed");
            f.items.get(1).name.set("Elsewhere");
            pump(f.root);
            assertEquals("typed", editor.getText());
            key(editor, KeyCode.ESCAPE);
            assertEquals("Elsewhere", f.cell(1, f.name).getText(), "the cell shows the model when the edit ends");
        });
    }

    @Test
    public void hidingAColumnCommitsTheEdit() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.table.edit(1, f.name);
            f.editor().setText("Ada");
            f.age.setVisible(false);
            assertEquals("Ada", f.items.get(1).name.get());
            assertNull(f.table.getEditingCell());
            pump(f.root);
            assertEquals("Ada", f.cell(1, f.name).getText());
        });
    }

    @Test
    public void replacingTheSkinCancelsAndLeavesNothingBehind() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.table.edit(1, f.name);
            f.editor().setText("typed");
            f.table.setSkin(null);
            assertNull(f.table.getEditingCell());
            assertEquals("Person 1", f.items.get(1).name.get());
            assertEquals(List.of("START 1 null", "CANCEL 1 null"), f.log);
            // The focus listener of the edit is gone: later focus changes reach no cell.
            f.other.requestFocus();
            assertEquals(2, f.log.size());
        });
    }

    @Test
    public void leavingTheSceneCancelsTheEdit() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.table.edit(1, f.name);
            f.editor().setText("typed");
            f.root.getChildren().remove(f.table);
            assertNull(f.table.getEditingCell());
            assertEquals("Person 1", f.items.get(1).name.get());
            assertEquals(List.of("START 1 null", "CANCEL 1 null"), f.log);
            f.other.requestFocus();
            assertEquals(2, f.log.size(), "the focus of the scene it left is no longer watched");
        });
    }

    @Test
    public void aCommitHandlerGetsTheIndexOfItsRowWhenAListenerOfTheEditingCellAddsARow() throws Exception {
        onFx(() -> {
            EntryTable t = new EntryTable();
            // As a row that came in during the edit and was held back until its end.
            t.table.editingCellProperty().addListener((observable, old, now) -> {
                if (now == null) {
                    t.items.add(0, new Entry("Incoming", 100));
                }
            });
            press(cellIn(t.table, 2, t.title), 1, false);
            t.table.edit(2, t.title);
            TextField editor = (TextField) t.root.getScene().getFocusOwner();
            editor.setText("Changed");
            key(editor, KeyCode.ENTER);
            pump(t.root);
            assertEquals(new Entry("Entry 1", 1), t.items.get(2), "another row is not written to");
            assertEquals(new Entry("Changed", 2), t.items.get(3));
            assertEquals(List.of(3), t.table.getSelectionModel().getSelectedIndices(), "the row stays selected");
            assertEquals(3, t.table.getFocusedIndex());
        });
    }

    @Test
    public void aCommitHandlerGetsNoIndexWhenAListenerOfTheEditingCellRemovesItsRow() throws Exception {
        onFx(() -> {
            EntryTable t = new EntryTable();
            Entry edited = t.items.get(2);
            t.table.editingCellProperty().addListener((observable, old, now) -> {
                if (now == null) {
                    t.items.remove(edited);
                }
            });
            List<String> commits = new ArrayList<>();
            t.title.setOnEditCommit(event -> commits.add(event.getIndex() + " " + event.getRowValue().title()));
            t.table.edit(2, t.title);
            t.table.commitEdit();
            assertEquals(List.of("-1 Entry 2"), commits);
        });
    }

    @Test
    public void anEditStartsWithTheIndexOfItsRowWhenAListenerOfTheCursorRemovesARow() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.table.getSelectionModel().select(0);
            f.table.focusedIndexProperty().addListener((observable, old, now) -> {
                if (old.intValue() == 0 && f.items.size() == 20) {
                    f.items.remove(0);
                }
            });
            Person edited = f.items.get(3);
            List<Boolean> found = new ArrayList<>();
            f.name.setOnEditStart(event -> found.add(f.items.get(event.getIndex()) == edited));
            f.table.edit(3, f.name);
            pump(f.root);
            assertEquals(List.of(true), found);
            assertEquals(new RXTableView.EditingCell<>(2, f.name), f.table.getEditingCell());
            assertEquals(2, f.table.getFocusedIndex());
        });
    }

    // ==================== Check box cell ====================

    @Test
    public void theCheckBoxTogglesThroughTheCommitHandler() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            CheckBox box = (CheckBox) f.cell(2, f.active).getGraphic();
            assertFalse(box.isDisabled());
            assertTrue(box.isSelected());
            box.fire();
            pump(f.root);
            assertFalse(f.items.get(2).active.get());
            assertFalse(box.isSelected());
            assertNull(f.table.getEditingCell(), "the edit ends at once");
            assertEquals(List.of("START 2 null", "COMMIT 2 false"), f.log);

            f.active.setOnEditCommit(event -> {
            });
            box.fire();
            pump(f.root);
            assertFalse(box.isSelected(), "a handler that stores nothing leaves the box as the model is");
        });
    }

    @Test
    public void theKeyboardTogglesTheCursorCheckBox() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            List<Integer> actions = new ArrayList<>();
            f.table.setOnAction(event -> actions.add(event.getIndex()));
            press(f.cell(3, f.active), 1, false);
            assertFalse(f.items.get(3).active.get());
            key(f.table, KeyCode.F2);
            assertTrue(f.items.get(3).active.get());
            key(f.table, KeyCode.ENTER);
            assertFalse(f.items.get(3).active.get());
            assertEquals(List.of(), actions, "Enter toggles and does not activate the row");
        });
    }

    @Test
    public void aDoubleClickTogglesOnce() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            RXTableCell<?, ?> cell = f.cell(3, f.active);
            doubleClick(cell);
            assertTrue(f.items.get(3).active.get(), "the row was not selected: the double-click toggles");

            // Now the row is selected: the first press already toggles.
            pump(f.root);
            doubleClick(f.cell(3, f.active));
            assertFalse(f.items.get(3).active.get());
        });
    }

    @Test
    public void theCheckBoxIsDisabledWhereTheCellCannotBeEdited() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.table.setEditable(false);
            pump(f.root);
            assertTrue(((CheckBox) f.cell(2, f.active).getGraphic()).isDisabled());
            f.table.setEditable(true);
            pump(f.root);
            assertFalse(((CheckBox) f.cell(2, f.active).getGraphic()).isDisabled());
            f.active.setEditable(false);
            pump(f.root);
            assertTrue(((CheckBox) f.cell(2, f.active).getGraphic()).isDisabled());
        });
    }

    @Test
    public void aClickOnACheckBoxCommitsATextEditInProgress() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.table.edit(1, f.name);
            f.editor().setText("Ada");
            CheckBox box = (CheckBox) f.cell(4, f.active).getGraphic();
            press(box, 1, false);
            assertEquals("Ada", f.items.get(1).name.get(), "the press commits, though the check box consumes it");
            box.fire();
            pump(f.root);
            assertEquals("Ada", f.items.get(1).name.get());
            assertFalse(f.items.get(4).active.get());
            assertNull(f.table.getEditingCell());
        });
    }

    @Test
    public void theTextFieldAlignsItsTextLikeTheCell() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.cell(1, f.age).setAlignment(Pos.CENTER_RIGHT);
            f.table.edit(1, f.age);
            assertEquals(Pos.CENTER_RIGHT, f.editor().getAlignment());
        });
    }

    @Test
    public void aCheckBoxClickThatEndsAnEditTogglesTheRowItWasPressedIn() throws Exception {
        inWindow(f -> {
            ObservableList<Person> source = FXCollections.observableArrayList(person -> new Observable[] {person.name});
            source.addAll(f.items);
            f.table.setItems(new SortedList<>(source, Comparator.comparing(person -> person.name.get())));
            pump(f.root);

            for (boolean laidOut : new boolean[] {false, true}) {
                Person pressed = f.table.getItems().get(3);
                Person below = f.table.getItems().get(4);
                boolean was = pressed.active.get();
                boolean belowWas = below.active.get();
                f.table.edit(0, f.name);
                f.editor().setText("Zulu " + laidOut);
                Node box = f.cell(3, f.active).getGraphic();
                sceneMouse(box, MouseEvent.MOUSE_PRESSED, false);
                if (laidOut) {
                    pump(f.root);
                }
                sceneMouse(box, MouseEvent.MOUSE_RELEASED, false);
                pump(f.root);
                String rows = laidOut ? "rows bound again before the release" : "rows still waiting to be bound";
                assertEquals(2, f.table.getItems().indexOf(pressed), "the commit sorted the first row to the end");
                assertEquals(!was, pressed.active.get(), "the pressed row toggles, " + rows);
                assertEquals(belowWas, below.active.get(), "the row that came to its place does not, " + rows);
            }
        });
    }

    @Test
    public void aCheckBoxClickTogglesTheItemACommitPutInItsRow() throws Exception {
        inWindow(f -> {
            f.name.setOnEditCommit(event -> f.items.set(event.getIndex(), new Person(event.getNewValue(),
                    event.getRowValue().age.get(), event.getRowValue().active.get())));
            f.active.setOnEditCommit(event -> f.items.set(event.getIndex(), new Person(
                    event.getRowValue().name.get(), event.getRowValue().age.get(), event.getNewValue())));

            for (boolean laidOut : new boolean[] {false, true}) {
                Person above = f.items.get(1);
                Person below = f.items.get(3);
                boolean was = f.items.get(2).active.get();
                f.table.edit(2, f.name);
                f.editor().setText("Renamed " + laidOut);
                Node box = f.cell(2, f.active).getGraphic();
                sceneMouse(box, MouseEvent.MOUSE_PRESSED, false);
                if (laidOut) {
                    pump(f.root);
                }
                sceneMouse(box, MouseEvent.MOUSE_RELEASED, false);
                pump(f.root);
                assertEquals("Renamed " + laidOut, f.items.get(2).name.get());
                assertEquals(!was, f.items.get(2).active.get(), "the row that was edited toggles");
                assertSame(above, f.items.get(1));
                assertSame(below, f.items.get(3));
            }
        });
    }

    @Test
    public void aCheckBoxClickTogglesNoRowWhenACommitMovedItsRowAway() throws Exception {
        inWindow(f -> {
            ObservableList<Person> source = FXCollections.observableArrayList(f.items);
            f.table.setItems(new SortedList<>(source, Comparator.comparing(person -> person.name.get())));
            f.name.setOnEditCommit(event -> source.set(source.indexOf(event.getRowValue()), new Person(
                    event.getNewValue(), event.getRowValue().age.get(), event.getRowValue().active.get())));
            f.active.setOnEditCommit(event -> source.set(source.indexOf(event.getRowValue()), new Person(
                    event.getRowValue().name.get(), event.getRowValue().age.get(), event.getNewValue())));
            pump(f.root);

            for (boolean laidOut : new boolean[] {false, true}) {
                for (String name : List.of("Zulu " + laidOut, "A " + laidOut)) {
                    List<Boolean> before = new ArrayList<>();
                    for (Person person : source) {
                        before.add(person.active.get());
                    }
                    f.table.edit(3, f.name);
                    f.editor().setText(name);
                    Node box = f.cell(3, f.active).getGraphic();
                    sceneMouse(box, MouseEvent.MOUSE_PRESSED, false);
                    if (laidOut) {
                        pump(f.root);
                    }
                    sceneMouse(box, MouseEvent.MOUSE_RELEASED, false);
                    pump(f.root);
                    List<Boolean> after = new ArrayList<>();
                    for (Person person : source) {
                        after.add(person.active.get());
                    }
                    assertTrue(source.stream().anyMatch(person -> person.name.get().equals(name)));
                    assertEquals(before, after, "the row sorted away as " + name + ": its neighbour is not toggled");
                }
            }
        });
    }

    @Test
    public void aCheckBoxClickThatEndsAnEditTogglesInAScrolledTable() throws Exception {
        inWindow(f -> {
            f.table.scrollBy(3 * RXTableView.DEFAULT_FIXED_CELL_SIZE);
            pump(f.root);
            Person pressed = f.items.get(6);
            boolean was = pressed.active.get();
            f.table.edit(4, f.name);
            f.editor().setText("Ada");
            // The pointer stays where it was pressed.
            Node box = f.cell(6, f.active).getGraphic();
            Bounds bounds = box.getBoundsInLocal();
            Point2D inScene = box.localToScene(bounds.getCenterX(), bounds.getCenterY());
            Point2D onScreen = box.localToScreen(bounds.getCenterX(), bounds.getCenterY());
            sceneMouseAt(box.getScene(), inScene, onScreen, MouseEvent.MOUSE_PRESSED, false);
            pump(f.root);
            sceneMouseAt(box.getScene(), inScene, onScreen, MouseEvent.MOUSE_RELEASED, false);
            pump(f.root);
            assertEquals("Ada", f.items.get(4).name.get());
            assertEquals(!was, pressed.active.get(), "the row under the pointer toggles");
        });
    }

    @Test
    public void rowsInViewKeepTheirNodesWhenTheValuesAreReadAgain() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.table.scrollBy(3 * RXTableView.DEFAULT_FIXED_CELL_SIZE);
            pump(f.root);
            List<RXTableRow<?>> rows = new ArrayList<>();
            for (int index = 3; index < 9; index++) {
                rows.add(rowAt(f.table, index));
            }
            f.items.get(5).name.set("Renamed");
            f.table.setEditable(false);
            pump(f.root);
            for (int index = 3; index < 9; index++) {
                assertSame(rows.get(index - 3), rowAt(f.table, index), "the node of row " + index);
            }
            assertEquals("Renamed", ((Labeled) f.cell(5, f.name)).getText());
        });
    }

    @Test
    public void theCursorFollowsTheRowThatACheckSortsAway() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(6);
            ObservableList<Person> people =
                    FXCollections.observableArrayList(person -> new Observable[] {person.active});
            people.addAll(f.items);
            SortedList<Person> sorted = new SortedList<>(people, Comparator.comparing(person -> person.active.get()));
            f.table.setItems(sorted);
            pump(f.root);
            f.table.getSelectionModel().select(2);
            Person checked = sorted.get(0);
            f.table.edit(0, f.active);
            pump(f.root);
            assertTrue(checked.active.get());
            int moved = sorted.indexOf(checked);
            assertNotEquals(0, moved, "sorted to the checked rows");
            assertEquals(moved, f.table.getFocusedIndex());
            key(f.table, KeyCode.ENTER);
            pump(f.root);
            assertFalse(checked.active.get(), "Enter is on the same row");
            assertEquals(List.of("COMMIT 0 true", "COMMIT " + moved + " false"),
                    f.log.stream().filter(entry -> entry.startsWith("COMMIT")).toList());
        });
    }

    @Test
    public void aCheckLeavesTheCursorWhereItsHandlerPutsIt() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.active.setOnEditCommit(event -> {
                event.getRowValue().active.set(event.getNewValue());
                f.table.getSelectionModel().clearAndSelect(event.getIndex() + 1);
            });
            f.table.edit(2, f.active);
            assertEquals(3, f.table.getFocusedIndex());
        });
    }

    @Test
    public void aCheckKeepsTheCursorWhenItsHandlerLoadsTheRowsAgain() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.active.setOnEditCommit(event -> {
                event.getRowValue().active.set(event.getNewValue());
                f.items.setAll(f.items.stream().map(person ->
                        new Person(person.name.get(), person.age.get(), person.active.get())).toList());
            });
            f.table.edit(2, f.active);
            pump(f.root);
            assertEquals(2, f.table.getFocusedIndex());
            assertEquals(f.active, f.table.getFocusedColumn());
        });
    }

    // ==================== Rows found by index ====================

    @Test
    public void aPressSelectsTheRowOfAListThatBuildsItsItems() throws Exception {
        onFx(() -> {
            ObservableList<String> items = new ObservableListBase<>() {
                @Override
                public String get(int index) {
                    return new String("Row " + index);
                }

                @Override
                public int size() {
                    return 20;
                }
            };
            RXTableView<String> table = new RXTableView<>(items);
            RXTableColumn<String, String> text = new RXTableColumn<>("Text");
            text.setCellValueFactory(features -> new ReadOnlyObjectWrapper<>(features.getValue()));
            table.getColumns().add(text);
            VBox root = host(table);
            pump(root);

            press(cellIn(table, 3, text), 1, false);
            assertEquals(List.of(3), table.getSelectionModel().getSelectedIndices());
            assertEquals(3, table.getFocusedIndex());
        });
    }

    @Test
    public void aPressOnARowReplacedSinceTheLastLayoutIsOnNoRow() throws Exception {
        onFx(() -> {
            EntryTable t = new EntryTable();
            t.items.set(3, new Entry("Fresh", 3));
            press(cellIn(t.table, 3, t.title), 1, false);
            assertTrue(t.table.getSelectionModel().isEmpty(), "the row still shows the item that left");
            pump(t.root);
            press(cellIn(t.table, 3, t.title), 1, false);
            assertEquals(List.of(3), t.table.getSelectionModel().getSelectedIndices());
        });
    }

    @Test
    public void aPressSelectsTheItemItsRowShowsBeforeTheRowsAreBoundAgain() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            Person shown = f.items.get(3);
            f.items.add(0, new Person("New", 1, false));
            press(f.cell(3, f.note), 1, false);
            assertSame(shown, f.table.getSelectionModel().getSelectedItem());
            assertEquals(4, f.table.getFocusedIndex());
        });
    }

    @Test
    public void aCheckBoxClickTogglesTheItemItsRowShowsBeforeTheRowsAreBoundAgain() throws Exception {
        inWindow(f -> {
            Person shown = f.items.get(3);
            Person above = f.items.get(2);
            boolean was = shown.active.get();
            boolean aboveWas = above.active.get();
            f.items.add(0, new Person("New", 1, false));
            Node box = f.cell(3, f.active).getGraphic();
            sceneMouse(box, MouseEvent.MOUSE_PRESSED, false);
            sceneMouse(box, MouseEvent.MOUSE_RELEASED, false);
            pump(f.root);
            assertEquals(!was, shown.active.get(), "the row that was pressed toggles");
            assertEquals(aboveWas, above.active.get(), "the item now at its index does not");
        });
    }

    @Test
    public void aDoubleClickActsOnTheRowItsFirstPressMovedByACommit() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.name.setOnEditCommit(event -> {
                event.getRowValue().name.set(event.getNewValue());
                f.items.add(0, new Person("New", 1, false));
            });
            f.note.setEditable(false);
            List<Person> activated = new ArrayList<>();
            f.table.setOnAction(event -> activated.add(event.getItem()));
            Person clicked = f.items.get(4);
            f.table.edit(1, f.name);
            f.editor().setText("Ada");
            doubleClick(f.cell(4, f.note));
            assertEquals(List.of(clicked), activated);
        });
    }

    @Test
    public void aDoubleClickActsOnItsRowWhenRowsAreAddedBeforeTheRelease() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.note.setEditable(false);
            List<Person> activated = new ArrayList<>();
            f.table.setOnAction(event -> activated.add(event.getItem()));
            for (RXTableColumn<Person, ?> column : List.of(f.note, f.name)) {
                Person clicked = f.items.get(4);
                Node cell = f.cell(4, column);
                press(cell, 1, false);
                press(cell, 2, false);
                f.items.add(0, new Person("New", 1, false));
                cell.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, 5, 5, 5, 5, MouseButton.PRIMARY, 2,
                        false, false, false, false, false, false, false, false, false, true,
                        new PickResult(cell, 5, 5)));
                pump(f.root);
                if (column == f.note) {
                    assertEquals(List.of(clicked), activated, "a cell that does not edit fires the action");
                } else {
                    assertEquals(new RXTableView.EditingCell<>(5, f.name), f.table.getEditingCell());
                    assertSame(clicked, f.items.get(5));
                }
                f.table.edit(-1, null);
                f.table.getSelectionModel().clearSelection();
            }
        });
    }

    @Test
    public void aPressOnAnotherCellOfARowItsCommitReplacedGoesToThatCell() throws Exception {
        onFx(() -> {
            ObservableList<Entry> items = FXCollections.observableArrayList();
            for (int i = 0; i < 10; i++) {
                items.add(new Entry("Entry " + i, i));
            }
            RXTableView<Entry> table = new RXTableView<>(items);
            RXTableColumn<Entry, String> title = new RXTableColumn<>("Title");
            title.setCellValueFactory(features -> new ReadOnlyObjectWrapper<>(features.getValue().title()));
            title.setCellFactory(RXTextFieldTableCell.forTableColumn());
            title.setOnEditCommit(event -> items.set(event.getIndex(),
                    new Entry(event.getNewValue(), event.getRowValue().amount())));
            RXTableColumn<Entry, Integer> amount = new RXTableColumn<>("Amount");
            amount.setCellValueFactory(features -> new ReadOnlyObjectWrapper<>(features.getValue().amount()));
            amount.setConverter(new IntegerStringConverter());
            amount.setCellFactory(RXTextFieldTableCell.forTableColumn());
            amount.setOnEditCommit(event -> items.set(event.getIndex(),
                    new Entry(event.getRowValue().title(), event.getNewValue())));
            table.getColumns().add(title);
            table.getColumns().add(amount);
            table.setEditable(true);
            VBox root = host(table);
            pump(root);

            press(cellIn(table, 2, title), 1, false);
            table.edit(2, title);
            ((TextField) root.getScene().getFocusOwner()).setText("Changed");
            press(cellIn(table, 2, amount), 1, false);
            assertEquals(new Entry("Changed", 2), items.get(2));
            assertSame(amount, table.getFocusedColumn(), "the cursor goes to the pressed cell");
            assertEquals(2, table.getFocusedIndex());
            pump(root);
            assertEquals(new RXTableView.EditingCell<>(2, amount), table.getEditingCell(),
                    "and, the row being selected, the cell is edited");
        });
    }

    @Test
    public void aPressSelectsItsRowWhenTakingTheFocusMovesTheRows() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.other.requestFocus();
            // As a search field that filters the rows when it loses the focus.
            f.root.getScene().focusOwnerProperty().addListener((observable, oldOwner, newOwner) -> {
                if (oldOwner == f.other) {
                    f.items.remove(1);
                }
            });
            Person pressed = f.items.get(3);
            press(f.cell(3, f.note), 1, false);
            assertSame(pressed, f.table.getSelectionModel().getSelectedItem());
            assertEquals(2, f.table.getFocusedIndex());
        });
    }

    @Test
    public void aPressIsOnNoRowWhenTakingTheFocusRemovesItsRow() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.other.requestFocus();
            f.root.getScene().focusOwnerProperty().addListener((observable, oldOwner, newOwner) -> {
                if (oldOwner == f.other) {
                    f.items.remove(3);
                }
            });
            press(f.cell(3, f.note), 1, false);
            assertTrue(f.table.getSelectionModel().isEmpty(), "the row that came to its place is not selected");
            assertEquals(-1, f.table.getFocusedIndex());
        });
    }

    @Test
    public void aCheckBoxClickTogglesItsRowWhenTakingTheFocusMovesTheRows() throws Exception {
        inWindow(f -> {
            f.other.requestFocus();
            f.root.getScene().focusOwnerProperty().addListener((observable, oldOwner, newOwner) -> {
                if (oldOwner == f.other) {
                    f.items.remove(1);
                }
            });
            Person pressed = f.items.get(4);
            Person below = f.items.get(5);
            boolean was = pressed.active.get();
            boolean belowWas = below.active.get();
            Node box = f.cell(4, f.active).getGraphic();
            sceneMouse(box, MouseEvent.MOUSE_PRESSED, false);
            sceneMouse(box, MouseEvent.MOUSE_RELEASED, false);
            pump(f.root);
            assertEquals(!was, pressed.active.get(), "the pressed row toggles");
            assertEquals(belowWas, below.active.get(), "the row that came to its place does not");
        });
    }

    @Test
    public void aPressFollowsItsRowWhenItsCommitSwapsRows() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.name.setOnEditCommit(event -> {
                event.getRowValue().name.set(event.getNewValue());
                Collections.swap(f.items, 1, 5);
            });
            Person edited = f.items.get(1);
            f.table.edit(1, f.name);
            f.editor().setText("Ada");
            press(f.cell(1, f.note), 1, false);
            assertEquals(5, f.items.indexOf(edited));
            assertSame(edited, f.table.getSelectionModel().getSelectedItem());
            assertEquals(5, f.table.getFocusedIndex());
        });
    }

    @Test
    public void aPressIsOnNoRowWhenItsCommitLoadsTheRowsAgainOneByOne() throws Exception {
        onFx(() -> {
            EntryTable t = new EntryTable();
            t.title.setOnEditCommit(event -> {
                List<Entry> page = new ArrayList<>();
                for (int i = t.items.size() - 1; i >= 0; i--) {
                    page.add(new Entry("Loaded " + i, i));
                }
                Collections.copy(t.items, page);
            });
            press(cellIn(t.table, 2, t.title), 1, false);
            t.table.edit(2, t.title);
            ((TextField) t.root.getScene().getFocusOwner()).setText("Changed");
            press(cellIn(t.table, 2, t.amount), 1, false);
            assertEquals(new Entry("Loaded 7", 7), t.items.get(2));
            assertTrue(t.table.getSelectionModel().isEmpty(), "another record is in the row now");
            pump(t.root);
            assertNull(t.table.getEditingCell());
        });
    }

    @Test
    public void aCheckBoxClickTogglesNoRowWhenItsCommitFiltersItsRowAway() throws Exception {
        inWindow(f -> {
            FilteredList<Person> view = new FilteredList<>(f.items, person -> person != f.items.get(2));
            f.table.setItems(view);
            // The edited row leaves the view and the hidden one takes its place, between
            // the same neighbours.
            f.name.setOnEditCommit(event -> {
                event.getRowValue().name.set(event.getNewValue());
                view.setPredicate(person -> person != event.getRowValue());
            });
            pump(f.root);
            Person hidden = f.items.get(2);
            boolean was = hidden.active.get();
            f.table.getSelectionModel().select(1);
            f.table.edit(1, f.name);
            f.editor().setText("Ada");
            Node box = f.cell(1, f.active).getGraphic();
            sceneMouse(box, MouseEvent.MOUSE_PRESSED, false);
            sceneMouse(box, MouseEvent.MOUSE_RELEASED, false);
            pump(f.root);
            assertSame(hidden, view.get(1));
            assertEquals(was, hidden.active.get(), "the record that came into the row is not toggled");
            assertTrue(f.table.getSelectionModel().isEmpty(), "and does not take over the selection");
        });
    }

    @Test
    public void aPressIsOnNoRowWhenItsCommitChangedMoreThanItsRow() throws Exception {
        onFx(() -> {
            EntryTable t = new EntryTable();
            t.title.setOnEditCommit(event -> {
                t.items.set(event.getIndex(), new Entry(event.getNewValue(), event.getRowValue().amount()));
                t.items.set(9, new Entry("Total", 99));
            });
            press(cellIn(t.table, 2, t.title), 1, false);
            t.table.edit(2, t.title);
            ((TextField) t.root.getScene().getFocusOwner()).setText("Changed");
            press(cellIn(t.table, 2, t.amount), 1, false);
            assertEquals(new Entry("Changed", 2), t.items.get(2));
            assertTrue(t.table.getSelectionModel().isEmpty(), "what the handler did to the rows is not known");
            assertEquals(-1, t.table.getFocusedIndex());
        });
    }

    @Test
    public void aFiredCheckBoxTogglesItsRowWhenEndingAnotherEditMovesTheRows() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.name.setOnEditCommit(event -> {
                event.getRowValue().name.set(event.getNewValue());
                f.items.add(0, new Person("New", 1, false));
            });
            Person fired = f.items.get(4);
            Person above = f.items.get(3);
            boolean was = fired.active.get();
            boolean aboveWas = above.active.get();
            f.table.edit(1, f.name);
            f.editor().setText("Ada");
            ((CheckBox) f.cell(4, f.active).getGraphic()).fire();
            pump(f.root);
            assertEquals("Ada", f.items.get(2).name.get());
            assertEquals(!was, fired.active.get(), "the row of the check box toggles");
            assertEquals(aboveWas, above.active.get(), "the item that came to its index does not");
        });
    }

    @Test
    public void aFiredCheckBoxTogglesTheItemItsRowShowsBeforeTheRowsAreBoundAgain() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            Person shown = f.items.get(3);
            Person above = f.items.get(2);
            boolean was = shown.active.get();
            boolean aboveWas = above.active.get();
            f.items.add(0, new Person("New", 1, false));
            ((CheckBox) f.cell(3, f.active).getGraphic()).fire();
            pump(f.root);
            assertEquals(!was, shown.active.get(), "the row of the check box toggles");
            assertEquals(aboveWas, above.active.get(), "the item now at its index does not");
        });
    }

    @Test
    public void anEditWaitingForItsCellFollowsItsRow() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(200);
            Person requested = f.items.get(150);
            f.table.edit(150, f.name);
            f.items.add(0, new Person("New", 1, false));
            pump(f.root);
            assertEquals(new RXTableView.EditingCell<>(151, f.name), f.table.getEditingCell());
            assertSame(requested, f.items.get(151));
            assertEquals(requested.name.get(), f.editor().getText());
        });
    }

    @Test
    public void anEditWaitingForItsCellIsDroppedWhenItsRowLeaves() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(200);
            f.table.edit(150, f.name);
            f.items.remove(150);
            pump(f.root);
            assertNull(f.table.getEditingCell(), "the row that came to its index is not edited");
            assertEquals(List.of(), f.log);
        });
    }

    @Test
    public void anEditRequestedBeforeTheSkinFollowsItsRow() throws Exception {
        onFx(() -> {
            ObservableList<Person> items = FXCollections.observableArrayList();
            for (int i = 0; i < 20; i++) {
                items.add(new Person("Person " + i, 30 + i, false));
            }
            RXTableView<Person> table = new RXTableView<>(items);
            RXTableColumn<Person, String> name = new RXTableColumn<>("Name");
            name.setCellValueFactory(features -> features.getValue().name);
            name.setCellFactory(RXTextFieldTableCell.forTableColumn());
            table.getColumns().add(name);
            table.setEditable(true);
            Person requested = items.get(3);
            table.edit(3, name);
            items.add(0, new Person("New", 1, false));
            pump(host(table));
            assertEquals(new RXTableView.EditingCell<>(4, name), table.getEditingCell());
            assertSame(requested, items.get(4));
        });
    }

    @Test
    public void anEditFollowsItsRowWhenCancellingTheEditInProgressRemovesARow() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            // As a draft row that is discarded when its edit is cancelled.
            f.name.setOnEditCancel(event -> f.items.remove(event.getRowValue()));
            Person requested = f.items.get(3);
            f.table.edit(0, f.name);
            f.table.edit(3, f.age);
            pump(f.root);
            assertEquals(new RXTableView.EditingCell<>(2, f.age), f.table.getEditingCell());
            assertSame(requested, f.items.get(2));
        });
    }

    @Test
    public void anEditRequestedAfterAChangeOfTheItemsStartsInTheNextLayoutPass() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.items.add(new Person("New", 1, false));
            f.table.edit(1, f.name);
            assertNull(f.table.getEditingCell(), "the rows in view are bound to the items as they were");
            pump(f.root);
            assertEquals(new RXTableView.EditingCell<>(1, f.name), f.table.getEditingCell());
        });
    }

    @Test
    public void anEditWaitingForItsCellStartsAfterTheChangeOfTheItemsThatMovedIt() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            // Rows of records behind a second view of the same list: a handler that puts a
            // record in the list while the list tells its listeners of another change
            // leaves that view with a row the list does not have.
            FilteredList<Person> view = new FilteredList<>(f.items);
            f.active.setOnEditCommit(event -> f.items.set(event.getIndex(), new Person(
                    event.getRowValue().name.get(), event.getRowValue().age.get(), event.getNewValue())));
            Person requested = f.items.get(3);
            f.items.remove(0);
            f.table.edit(2, f.active);
            // The request moves back to the index at which a row of the last layout pass
            // still shows its item.
            f.items.add(0, new Person("New", 1, false));
            assertEquals(List.of(), f.log, "nothing starts while the items tell of the change");
            pump(f.root);
            assertEquals(List.of("START 3 null", "COMMIT 3 true"), f.log);
            assertEquals(requested.name.get(), f.items.get(3).name.get());
            assertEquals(new ArrayList<>(f.items), new ArrayList<>(view));
        });
    }

    @Test
    public void aCheckBoxClickWaitingForItsRowTogglesAfterRowsAreAdded() throws Exception {
        inWindow(f -> {
            Comparator<Person> byName = Comparator.comparing(person -> person.name.get());
            SortedList<Person> sorted = new SortedList<>(f.items, byName);
            f.table.setItems(sorted);
            f.name.setOnEditCommit(event -> f.items.set(sorted.getSourceIndexFor(f.items, event.getIndex()),
                    new Person(event.getNewValue(), event.getRowValue().age.get(), event.getRowValue().active.get())));
            List<String> toggled = new ArrayList<>();
            f.active.setOnEditCommit(event -> {
                toggled.add(event.getRowValue().name.get());
                f.items.set(sorted.getSourceIndexFor(f.items, event.getIndex()), new Person(
                        event.getRowValue().name.get(), event.getRowValue().age.get(), event.getNewValue()));
            });
            pump(f.root);
            String clicked = sorted.get(3).name.get();
            f.table.edit(0, f.name);
            f.editor().setText("Zulu");
            Node box = f.cell(3, f.active).getGraphic();
            // The press ends the edit, which sorts the first row to the end; the click
            // then waits for the layout pass that binds the rows again.
            sceneMouse(box, MouseEvent.MOUSE_PRESSED, false);
            sceneMouse(box, MouseEvent.MOUSE_RELEASED, false);
            // Sorted to the top: the clicked row is back at the index it was pressed at.
            f.items.add(new Person("A", 1, false));
            assertEquals(List.of(), toggled, "nothing is stored while the items tell of the change");
            pump(f.root);
            assertEquals(List.of(clicked), toggled);
            List<Person> expected = new ArrayList<>(f.items);
            expected.sort(byName);
            assertEquals(expected, new ArrayList<>(sorted));
        });
    }

    @Test
    public void anEditRequestedByAListenerOfTheItemsStartsOnItsRow() throws Exception {
        onFx(() -> {
            ObservableList<Person> items = FXCollections.observableArrayList();
            for (int i = 0; i < 20; i++) {
                items.add(new Person("Person " + i, 30 + i, false));
            }
            AtomicReference<RXTableView<Person>> shown = new AtomicReference<>();
            RXTableColumn<Person, String> name = new RXTableColumn<>("Name");
            // Added before the table adds its own listener, so it runs first.
            items.addListener((ListChangeListener<Person>) change -> {
                while (change.next()) {
                    if (change.wasAdded()) {
                        shown.get().edit(change.getFrom(), name);
                    }
                }
            });
            RXTableView<Person> table = new RXTableView<>(items);
            shown.set(table);
            name.setCellValueFactory(features -> features.getValue().name);
            name.setCellFactory(RXTextFieldTableCell.forTableColumn());
            table.getColumns().add(name);
            table.setEditable(true);
            VBox root = host(table);
            pump(root);
            items.add(1, new Person("New", 1, false));
            pump(root);
            assertEquals(new RXTableView.EditingCell<>(1, name), table.getEditingCell());
            assertEquals("New", ((TextField) root.getScene().getFocusOwner()).getText());
        });
    }

    @Test
    public void theEventsCarryTheIndexTheRowMovedTo() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.table.edit(5, f.name);
            f.editor().setText("typed");
            Person edited = f.items.get(5);
            f.items.add(0, new Person("New", 1, false));
            f.table.commitEdit();
            assertEquals(List.of("START 5 null", "COMMIT 6 typed"), f.log, "before the rows are laid out again");
            assertEquals("typed", edited.name.get());

            pump(f.root);
            f.table.edit(6, f.name);
            f.items.remove(0);
            f.table.edit(-1, null);
            assertEquals("CANCEL 5 null", f.log.get(f.log.size() - 1));
        });
    }

    @Test
    public void arrowKeysWithAModifierPassThroughTheEditor() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            List<String> passed = new ArrayList<>();
            f.root.addEventHandler(KeyEvent.KEY_PRESSED, event -> passed.add(
                    (event.isShiftDown() ? "Shift+" : "") + (event.isControlDown() ? "Ctrl+" : "")
                            + (event.isAltDown() ? "Alt+" : "") + event.getCode()));
            f.table.edit(1, f.name);
            TextField editor = f.editor();
            editor.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.UP, false, false, false, false));
            editor.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.UP, true, false, false, false));
            editor.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.UP, false, true, false, false));
            editor.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.UP, false, false, true, false));
            assertEquals(List.of("Ctrl+UP", "Alt+UP"), passed,
                    "the scene moves the focus with the plain and the Shift arrows only");
            assertEquals(new RXTableView.EditingCell<>(1, f.name), f.table.getEditingCell());
        });
    }

    @Test
    public void typingInAColumnWiderThanTheViewLeavesTheScrollPosition() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.name.setPrefWidth(900);
            pump(f.root);
            f.table.edit(1, f.name);
            TextField editor = f.editor();
            ScrollBar bar = horizontalBar(f.table);
            bar.setValue(300);
            pump(f.root);

            key(editor, KeyCode.A);
            pump(f.root);
            assertEquals(300.0, bar.getValue(), "the column fills the view already");

            // Out of the column altogether, a key brings it back.
            bar.setValue(bar.getMax());
            pump(f.root);
            key(editor, KeyCode.A);
            pump(f.root);
            assertEquals(0.0, bar.getValue());
        });
    }

    // ==================== Commit handlers ====================

    @Test
    public void aConsumedCommitStillShowsWhatWasStored() throws Exception {
        onFx(() -> {
            ObservableList<int[]> items = FXCollections.observableArrayList();
            for (int i = 0; i < 5; i++) {
                items.add(new int[] {i});
            }
            RXTableView<int[]> table = new RXTableView<>(items);
            RXTableColumn<int[], Integer> value = new RXTableColumn<>("Value");
            value.setCellValueFactory(features -> new ReadOnlyObjectWrapper<>(features.getValue()[0]));
            value.setConverter(new IntegerStringConverter());
            value.setCellFactory(RXTextFieldTableCell.forTableColumn());
            value.setOnEditStart(Event::consume);
            value.setOnEditCommit(event -> {
                event.getRowValue()[0] = event.getNewValue();
                event.consume();
            });
            RXTableColumn<int[], Integer> twice = new RXTableColumn<>("Twice");
            twice.setCellValueFactory(features -> new ReadOnlyObjectWrapper<>(features.getValue()[0] * 2));
            table.getColumns().add(value);
            table.getColumns().add(twice);
            table.setEditable(true);
            List<String> actions = new ArrayList<>();
            table.setOnAction(event -> actions.add("action"));
            VBox root = host(table);
            pump(root);

            doubleClick(cellIn(table, 0, value));
            assertTrue(actions.isEmpty(), "a double-click that edits does not activate the row");
            assertSame(value, table.getFocusedColumn(), "the cursor is on the edited cell");
            TextField editor = (TextField) root.getScene().getFocusOwner();
            editor.setText("40");
            key(editor, KeyCode.ENTER);
            pump(root);
            assertEquals("80", cellIn(table, 0, twice).getText());
        });
    }

    @Test
    public void aCommitHandlerOnTheTableMayReplaceTheRow() throws Exception {
        onFx(() -> {
            ObservableList<Entry> items = FXCollections.observableArrayList();
            for (int i = 0; i < 10; i++) {
                items.add(new Entry("Entry " + i, i));
            }
            RXTableView<Entry> table = new RXTableView<>(items);
            RXTableColumn<Entry, String> title = new RXTableColumn<>("Title");
            title.setCellValueFactory(features -> new ReadOnlyObjectWrapper<>(features.getValue().title()));
            title.setCellFactory(RXTextFieldTableCell.forTableColumn());
            table.getColumns().add(title);
            table.setEditable(true);
            VBox root = host(table);
            pump(root);
            table.addEventHandler(RXTableCellEditEvent.EDIT_COMMIT, event -> {
                Entry old = (Entry) event.getRowValue();
                items.set(event.getIndex(), new Entry((String) event.getNewValue(), old.amount()));
            });

            press(cellIn(table, 2, title), 1, false);
            table.edit(2, title);
            TextField editor = (TextField) root.getScene().getFocusOwner();
            editor.setText("Changed");
            key(editor, KeyCode.ENTER);
            assertEquals(new Entry("Changed", 2), items.get(2));
            assertEquals(List.of(2), table.getSelectionModel().getSelectedIndices(), "the row stays selected");
            assertEquals(2, table.getFocusedIndex());
        });
    }

    @Test
    public void aHandlerThatReplacesTheRowAndEditsTheNextLeavesTheCursorThere() throws Exception {
        onFx(() -> {
            ObservableList<Entry> items = FXCollections.observableArrayList();
            for (int i = 0; i < 10; i++) {
                items.add(new Entry("Entry " + i, i));
            }
            RXTableView<Entry> table = new RXTableView<>(items);
            RXTableColumn<Entry, String> title = new RXTableColumn<>("Title");
            title.setCellValueFactory(features -> new ReadOnlyObjectWrapper<>(features.getValue().title()));
            title.setCellFactory(RXTextFieldTableCell.forTableColumn());
            title.setOnEditCommit(event -> {
                items.set(event.getIndex(), new Entry(event.getNewValue(), event.getRowValue().amount()));
                table.edit(event.getIndex() + 1, title);
            });
            table.getColumns().add(title);
            table.setEditable(true);
            VBox root = host(table);
            pump(root);

            press(cellIn(table, 2, title), 1, false);
            table.edit(2, title);
            TextField editor = (TextField) root.getScene().getFocusOwner();
            editor.setText("Changed");
            key(editor, KeyCode.ENTER);
            pump(root);
            assertEquals(new RXTableView.EditingCell<>(3, title), table.getEditingCell());
            assertEquals(3, table.getFocusedIndex(), "the cursor is on the cell being edited");
            assertEquals(List.of(2), table.getSelectionModel().getSelectedIndices(), "and the row stays selected");
        });
    }

    @Test
    public void escapeDropsAnEditThatWaitsForItsCell() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(200);
            f.table.edit(150, f.name);
            KeyEvent escape = keyEvent(KeyCode.ESCAPE);
            f.table.fireEvent(escape);
            pump(f.root);
            assertNull(f.table.getEditingCell());
            assertTrue(f.log.isEmpty(), "nothing started: " + f.log);
        });
    }

    @Test
    public void aNewRowFactoryCommitsTheEdit() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.table.edit(1, f.name);
            f.editor().setText("typed");
            f.table.setRowFactory(table -> new RXTableRow<>());
            assertEquals(List.of("START 1 null", "COMMIT 1 typed"), f.log);
            assertEquals("typed", f.items.get(1).name.get());
        });
    }

    @Test
    public void aHandlerThatLoadsTheRowsAgainKeepsItsOwnSelection() throws Exception {
        onFx(() -> {
            ObservableList<Entry> items = FXCollections.observableArrayList();
            for (String title : List.of("B", "C", "D", "E", "F", "G")) {
                items.add(new Entry(title, 0));
            }
            RXTableView<Entry> table = new RXTableView<>(items);
            table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
            RXTableColumn<Entry, String> title = new RXTableColumn<>("Title");
            title.setCellValueFactory(features -> new ReadOnlyObjectWrapper<>(features.getValue().title()));
            title.setCellFactory(RXTextFieldTableCell.forTableColumn());
            table.getColumns().add(title);
            table.setEditable(true);
            VBox root = host(table);
            pump(root);
            AtomicBoolean selects = new AtomicBoolean(true);
            title.setOnEditCommit(event -> {
                List<Entry> loaded = new ArrayList<>();
                for (Entry entry : items) {
                    loaded.add(new Entry(entry == event.getRowValue() ? event.getNewValue() : entry.title(), 0));
                }
                loaded.sort(Comparator.comparing(Entry::title));
                items.setAll(loaded);
                if (selects.get()) {
                    table.getSelectionModel().select(0);
                }
            });

            table.getSelectionModel().select(4);
            table.edit(4, title);
            TextField editor = (TextField) root.getScene().getFocusOwner();
            editor.setText("A");
            key(editor, KeyCode.ENTER);
            pump(root);
            assertEquals("A", items.get(0).title());
            assertEquals(List.of(0), new ArrayList<>(table.getSelectionModel().getSelectedIndices()),
                    "the row that came to the old index is not selected with it");

            selects.set(false);
            table.getSelectionModel().clearAndSelect(4);
            table.edit(4, title);
            editor = (TextField) root.getScene().getFocusOwner();
            editor.setText("0");
            key(editor, KeyCode.ENTER);
            pump(root);
            assertEquals("0", items.get(0).title());
            assertFalse(table.getSelectionModel().isSelected(4), "nor selected in the place of the edited row");
        });
    }

    // ==================== Combo box cell ====================

    @Test
    public void theComboBoxCommitsAnotherItemAndCancelsOnTheSame() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.name.setCellFactory(RXComboBoxTableCell.forTableColumn("Ada", "Grace", "Person 1"));
            pump(f.root);
            f.table.edit(1, f.name);
            ComboBox<String> box = f.comboBox();
            assertEquals("Person 1", box.getValue(), "the combo box starts on the value");
            assertEquals(List.of("Ada", "Grace", "Person 1"), box.getItems());

            key(box, KeyCode.ENTER);
            assertEquals(List.of("START 1 null", "CANCEL 1 null"), f.log, "the same item changes nothing");
            assertSame(f.table, f.root.getScene().getFocusOwner());
            assertNull(f.table.getEditingCell(), "the Enter that ends the edit does not start the next");

            f.table.edit(1, f.name);
            f.comboBox().setValue("Grace");
            key(f.comboBox(), KeyCode.ENTER);
            assertEquals("Grace", f.items.get(1).name.get());
            assertEquals("Grace", f.cell(1, f.name).getText());
            assertNull(f.cell(1, f.name).getGraphic());
            assertNull(f.table.getEditingCell());

            f.table.edit(1, f.name);
            f.comboBox().setValue("Ada");
            key(f.comboBox(), KeyCode.ESCAPE);
            assertEquals("Grace", f.items.get(1).name.get(), "Escape cancels whatever the combo box shows");

            f.table.edit(1, f.name);
            f.comboBox().setValue("Ada");
            f.other.requestFocus();
            assertEquals("Ada", f.items.get(1).name.get(), "the focus leaving commits the item shown");
        });
    }

    @Test
    public void theComboBoxOpensItsListAndAChoiceInItEndsTheEdit() throws Exception {
        AtomicReference<Stage> shown = new AtomicReference<>();
        try {
            onFx(() -> {
                Fixture f = new Fixture(20);
                f.age.setCellFactory(RXComboBoxTableCell.forTableColumn(31, 40, 50));
                Stage stage = new Stage();
                shown.set(stage);
                stage.setScene(f.root.getScene());
                stage.show();
                pump(f.root);

                f.table.edit(1, f.age);
                ComboBox<Integer> box = f.comboBox();
                assertTrue(box.isShowing(), "the list opens with the edit");
                Node list = ((ComboBoxListViewSkin<?>) box.getSkin()).getPopupContent();
                assertTrue(list.getScene().getWindow().isShowing(), "in its popup");

                box.setValue(40);
                key(list, KeyCode.ESCAPE);
                assertFalse(box.isShowing());
                assertEquals(31, f.items.get(1).age.get(), "Escape cancels the item the arrow keys went to");
                assertEquals(List.of("START 1 null", "CANCEL 1 null"), f.log);

                f.table.edit(1, f.age);
                assertTrue(f.comboBox().isShowing(), "and again on the next edit");
                f.comboBox().setValue(50);
                key(list, KeyCode.ENTER);
                assertEquals(50, f.items.get(1).age.get());
                assertNull(f.table.getEditingCell(), "Enter does not go on to the table");

                f.table.edit(1, f.age);
                f.comboBox().setValue(31);
                key(list, KeyCode.SPACE);
                assertEquals(31, f.items.get(1).age.get(), "Space chooses too");

                f.table.edit(1, f.age);
                f.comboBox().setValue(40);
                list.fireEvent(new MouseEvent(MouseEvent.MOUSE_RELEASED, 5, 5, 5, 5, MouseButton.PRIMARY, 1,
                        false, false, false, false, false, false, false, false, false, true,
                        new PickResult(list, 5, 5)));
                assertEquals(40, f.items.get(1).age.get(), "a click in the list chooses");
                assertNull(f.table.getEditingCell());
                assertFalse(box.isShowing());

                f.table.edit(1, f.age);
                f.comboBox().setValue(50);
                f.comboBox().hide();
                assertNotNull(f.table.getEditingCell(), "a list that closes by itself leaves the edit");
                assertEquals(40, f.items.get(1).age.get());
                key(f.comboBox(), KeyCode.ENTER);
                assertEquals(50, f.items.get(1).age.get(), "and Enter commits the item the combo box shows");

                f.table.edit(18, f.age);
                pump(f.root);
                assertEquals(18, f.table.getEditingCell().index());
                assertTrue(f.comboBox().isShowing(), "a cell scrolled into view for the edit opens its list too");
                key(f.comboBox(), KeyCode.ESCAPE);
            });
        } finally {
            Platform.runLater(() -> {
                if (shown.get() != null) {
                    shown.get().hide();
                }
            });
        }
    }

    @Test
    public void aChoiceByTheMouseOrByATapCommits() throws Exception {
        inWindow(f -> {
            f.age.setCellFactory(RXComboBoxTableCell.forTableColumn(31, 40, 50));
            pump(f.root);

            f.table.edit(1, f.age);
            Node choice = choiceIn(f.comboBox(), 40);
            sceneMouse(choice, MouseEvent.MOUSE_PRESSED, false);
            sceneMouse(choice, MouseEvent.MOUSE_RELEASED, false);
            assertEquals(40, f.items.get(1).age.get(), "a click on a choice commits it");
            assertNull(f.table.getEditingCell());

            f.table.edit(1, f.age);
            choice = choiceIn(f.comboBox(), 50);
            sceneMouse(choice, MouseEvent.MOUSE_PRESSED, true);
            sceneMouse(choice, MouseEvent.MOUSE_RELEASED, true);
            assertEquals(50, f.items.get(1).age.get(), "and so does a tap, which the list selects on its release");
            assertNull(f.table.getEditingCell());

            f.table.edit(1, f.age);
            sceneMouse(choiceIn(f.comboBox(), 31), MouseEvent.MOUSE_PRESSED, true);
            sceneMouse(choiceIn(f.comboBox(), 40), MouseEvent.MOUSE_DRAGGED, true);
            sceneMouse(choiceIn(f.comboBox(), 40), MouseEvent.MOUSE_RELEASED, true);
            assertEquals(50, f.items.get(1).age.get(), "a finger that moved over the list has chosen nothing");
        });
    }

    @Test
    public void theComboBoxFillsItsCell() throws Exception {
        onFx(() -> {
            Fixture f = new Fixture(20);
            f.name.setCellFactory(RXComboBoxTableCell.forTableColumn("Ada", "Grace", "Person 1"));
            f.name.setPrefWidth(240);
            pump(f.root);
            f.table.edit(1, f.name);
            pump(f.root);
            ComboBox<String> box = f.comboBox();
            Region cell = (Region) box.getParent();
            assertEquals(cell.getWidth() - cell.snappedLeftInset() - cell.snappedRightInset(), box.getWidth(), 0.5,
                    "the arrow is at the end of the cell, however short the choices");
        });
    }

    @Test
    public void aDoubleClickLeavesTheListOpen() throws Exception {
        inWindow(f -> {
            f.age.setCellFactory(RXComboBoxTableCell.forTableColumn(31, 40, 50));
            pump(f.root);

            doubleClickInScene(f, f.cell(3, f.age));
            assertEquals(3, f.table.getEditingCell().index());
            assertTrue(f.comboBox().isShowing(), "on a row that the first click selects");
            f.table.edit(-1, null);

            f.table.getSelectionModel().clearAndSelect(6);
            pump(f.root);
            doubleClickInScene(f, f.cell(6, f.age));
            assertEquals(6, f.table.getEditingCell().index());
            assertTrue(f.comboBox().isShowing(),
                    "and on a selected row, where the first click starts the edit and the second is on the combo box");
            clickInScene(f, f.cell(6, f.age));
            assertFalse(f.comboBox().isShowing(), "a third click closes the list, as a click on any combo box");
            clickInScene(f, f.cell(6, f.age));
            assertTrue(f.comboBox().isShowing(), "and a fourth opens it");
            f.table.edit(-1, null);
        });
    }

    @Test
    public void theChoicesFollowAChangedConverter() throws Exception {
        inWindow(f -> {
            f.age.setCellFactory(RXComboBoxTableCell.forTableColumn(31, 40, 50));
            pump(f.root);
            f.table.edit(1, f.age);
            assertEquals(List.of("31", "40", "50"), choiceTexts(f.comboBox()));
            f.table.edit(-1, null);

            f.age.setConverter(new StringConverter<>() {
                @Override
                public String toString(Integer value) {
                    return value + " years";
                }

                @Override
                public Integer fromString(String text) {
                    return Integer.valueOf(text.replace(" years", ""));
                }
            });
            pump(f.root);
            assertEquals("31 years", f.cell(1, f.age).getText());
            f.table.edit(1, f.age);
            assertEquals(List.of("31 years", "40 years", "50 years"), choiceTexts(f.comboBox()),
                    "a cell that was edited before shows the new texts too");
            f.table.edit(-1, null);
        });
    }

    @Test
    public void theArrowKeysOfAnEditorLeaveTheFocusInIt() throws Exception {
        inWindow(f -> {
            f.root.getChildren().remove(f.table);
            f.root.getChildren().add(0, new HBox(new Button("Before"), f.table, new Button("After")));
            f.age.setCellFactory(RXComboBoxTableCell.forTableColumn(31, 40, 50));
            pump(f.root);

            f.table.edit(1, f.age);
            ComboBox<Integer> box = f.comboBox();
            for (boolean open : new boolean[] {true, false}) {
                if (!open) {
                    box.hide();
                }
                for (KeyCode code : List.of(KeyCode.RIGHT, KeyCode.LEFT)) {
                    key(box, code);
                    assertSame(box, f.root.getScene().getFocusOwner(), code + " leaves the focus in the editor");
                    assertNotNull(f.table.getEditingCell(), code + " does not end the edit");
                }
            }
        });
    }

    // ==================== Fixture ====================

    private record Entry(String title, int amount) {
    }

    private static final class Person {

        private final StringProperty name = new SimpleStringProperty();
        private final ObjectProperty<Integer> age = new SimpleObjectProperty<>();
        private final BooleanProperty active = new SimpleBooleanProperty();

        private Person(String name, int age, boolean active) {
            this.name.set(name);
            this.age.set(age);
            this.active.set(active);
        }
    }

    // An editable table of records in a scene: each commit puts a new record in the row.
    private static final class EntryTable {

        private final ObservableList<Entry> items = FXCollections.observableArrayList();
        private final RXTableView<Entry> table = new RXTableView<>(items);
        private final RXTableColumn<Entry, String> title = new RXTableColumn<>("Title");
        private final RXTableColumn<Entry, Integer> amount = new RXTableColumn<>("Amount");
        private final VBox root;

        private EntryTable() {
            for (int i = 0; i < 10; i++) {
                items.add(new Entry("Entry " + i, i));
            }
            title.setCellValueFactory(features -> new ReadOnlyObjectWrapper<>(features.getValue().title()));
            title.setCellFactory(RXTextFieldTableCell.forTableColumn());
            title.setOnEditCommit(event -> items.set(event.getIndex(),
                    new Entry(event.getNewValue(), event.getRowValue().amount())));
            amount.setCellValueFactory(features -> new ReadOnlyObjectWrapper<>(features.getValue().amount()));
            amount.setConverter(new IntegerStringConverter());
            amount.setCellFactory(RXTextFieldTableCell.forTableColumn());
            amount.setOnEditCommit(event -> items.set(event.getIndex(),
                    new Entry(event.getRowValue().title(), event.getNewValue())));
            table.getColumns().add(title);
            table.getColumns().add(amount);
            table.setEditable(true);
            root = host(table);
            pump(root);
        }
    }

    // An editable table of people in a scene, with a button to move the focus to: a
    // text field column for a string, one for a number, a check box column, and a column
    // of plain cells.
    private static final class Fixture {

        private final ObservableList<Person> items = FXCollections.observableArrayList();
        private final RXTableView<Person> table = new RXTableView<>(items);
        private final RXTableColumn<Person, String> name = new RXTableColumn<>("Name");
        private final RXTableColumn<Person, Integer> age = new RXTableColumn<>("Age");
        private final RXTableColumn<Person, Boolean> active = new RXTableColumn<>("Active");
        private final RXTableColumn<Person, String> note = new RXTableColumn<>("Note");
        private final Button other = new Button("Other");
        private final VBox root;
        private final List<String> log;

        private Fixture(int count) {
            for (int i = 0; i < count; i++) {
                items.add(new Person("Person " + i, 30 + i, i % 2 == 0));
            }
            name.setCellValueFactory(features -> features.getValue().name);
            name.setCellFactory(RXTextFieldTableCell.forTableColumn());
            age.setCellValueFactory(features -> features.getValue().age);
            age.setConverter(new IntegerStringConverter());
            age.setCellFactory(RXTextFieldTableCell.forTableColumn());
            active.setCellValueFactory(features -> features.getValue().active);
            active.setCellFactory(RXCheckBoxTableCell.forTableColumn());
            note.setCellValueFactory(features -> new SimpleStringProperty("note"));
            for (RXTableColumn<Person, ?> column : List.of(name, age, active, note)) {
                column.setPrefWidth(120);
                table.getColumns().add(column);
            }
            table.setEditable(true);
            log = logOf(table);
            root = host(table);
            root.getChildren().add(other);
            pump(root);
        }

        private RXTableCell<?, ?> cell(int row, RXTableColumn<?, ?> column) {
            RXTableCell<?, ?> cell = cellIn(table, row, column);
            assertNotNull(cell, "a cell at row " + row);
            return cell;
        }

        private TextField editor() {
            Node owner = root.getScene().getFocusOwner();
            assertTrue(owner instanceof TextField, "the editor has the focus, not " + owner);
            return (TextField) owner;
        }

        @SuppressWarnings("unchecked")
        private <T> ComboBox<T> comboBox() {
            Node owner = root.getScene().getFocusOwner();
            assertTrue(owner instanceof ComboBox, "the combo box has the focus, not " + owner);
            return (ComboBox<T>) owner;
        }
    }

    // ==================== Helpers ====================

    // Every edit event that reaches the table, as "TYPE index newValue".
    private static List<String> logOf(RXTableView<?> table) {
        List<String> log = new ArrayList<>();
        table.addEventHandler(RXTableCellEditEvent.ANY, event -> {
            String type = event.getEventType() == RXTableCellEditEvent.EDIT_START ? "START"
                    : event.getEventType() == RXTableCellEditEvent.EDIT_COMMIT ? "COMMIT" : "CANCEL";
            log.add(type + " " + event.getIndex() + " " + event.getNewValue());
        });
        return log;
    }

    private static VBox host(RXTableView<?> table) {
        VBox root = new VBox(table);
        table.setPrefSize(500, 300);
        table.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        table.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        new Scene(root, 500, 360);
        return root;
    }

    private static void pump(Region root) {
        for (int i = 0; i < 4; i++) {
            root.applyCss();
            root.layout();
        }
    }

    private static List<String> summaryTexts(RXTableView<?> table) {
        List<String> texts = new ArrayList<>();
        for (Node node : table.lookupAll(".summary-row .label")) {
            if (node instanceof Labeled labeled && labeled.getText() != null) {
                texts.add(labeled.getText());
            }
        }
        return texts;
    }

    private static RXTableRow<?> rowAt(RXTableView<?> table, int index) {
        for (Node node : table.lookupAll(".rx-table-row")) {
            if (node instanceof RXTableRow<?> row && row.isVisible() && row.getIndex() == index
                    && row.getPinnedSide() == RXTableRow.PinnedSide.NONE) {
                return row;
            }
        }
        return null;
    }

    private static RXTableCell<?, ?> cellIn(RXTableView<?> table, int row, RXTableColumn<?, ?> column) {
        for (Node node : table.lookupAll(".rx-table-cell")) {
            if (node instanceof RXTableCell<?, ?> cell && cell.getTableRow() != null && cell.getTableRow().isVisible()
                    && cell.getIndex() == row && cell.getTableColumn() == column
                    && cell.getTableRow().getPinnedSide() == RXTableRow.PinnedSide.NONE) {
                return cell;
            }
        }
        return null;
    }

    private static boolean hasPseudo(Node node, String name) {
        return node.getPseudoClassStates().stream().anyMatch(pc -> pc.getPseudoClassName().equals(name));
    }

    private static void press(Node target, int clickCount, boolean shift) {
        assertNotNull(target, "a press target");
        target.fireEvent(new MouseEvent(MouseEvent.MOUSE_PRESSED, 5, 5, 5, 5, MouseButton.PRIMARY, clickCount,
                shift, false, false, false, true, false, false, false, false, true,
                new PickResult(target, 5, 5)));
    }

    // Both presses and the click that reports the double-click, as the platform sends them.
    private static void doubleClick(Node target) {
        press(target, 1, false);
        press(target, 2, false);
        target.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, 5, 5, 5, 5, MouseButton.PRIMARY, 2,
                false, false, false, false, false, false, false, false, false, true,
                new PickResult(target, 5, 5)));
    }

    private static ScrollBar horizontalBar(RXTableView<?> table) {
        for (Node node : table.lookupAll(".scroll-bar")) {
            if (node instanceof ScrollBar bar && bar.getOrientation() == Orientation.HORIZONTAL
                    && !(bar.getParent() instanceof RXTableCell<?, ?>)) {
                return bar;
            }
        }
        throw new AssertionError("no horizontal scroll bar");
    }

    // A mouse event at the centre of the node, through the scene's own dispatch:
    // the scene picks the target and counts the clicks, and the popups of the window
    // see the event first.
    private static void sceneMouse(Node node, EventType<MouseEvent> type, boolean synthesized) {
        Bounds bounds = node.getBoundsInLocal();
        Point2D inScene = node.localToScene(bounds.getCenterX(), bounds.getCenterY());
        Point2D onScreen = node.localToScreen(bounds.getCenterX(), bounds.getCenterY());
        sceneMouseAt(node.getScene(), inScene, onScreen, type, synthesized);
    }

    private static void sceneMouseAt(Scene scene, Point2D inScene, Point2D onScreen, EventType<MouseEvent> type,
                                     boolean synthesized) {
        SceneHelper.processMouseEvent(scene, new MouseEvent(type, inScene.getX(), inScene.getY(),
                onScreen.getX(), onScreen.getY(), MouseButton.PRIMARY, 1, false, false, false, false,
                type != MouseEvent.MOUSE_RELEASED, false, false, synthesized, false, true, null));
    }

    private static void clickInScene(Fixture f, Node node) {
        sceneMouse(node, MouseEvent.MOUSE_PRESSED, false);
        pump(f.root);
        sceneMouse(node, MouseEvent.MOUSE_RELEASED, false);
        pump(f.root);
    }

    private static void doubleClickInScene(Fixture f, Node node) {
        clickInScene(f, node);
        clickInScene(f, node);
    }

    private static List<ListCell<?>> choicesOf(ComboBox<?> box) {
        Node list = ((ComboBoxListViewSkin<?>) box.getSkin()).getPopupContent();
        Parent root = list.getScene().getRoot();
        root.applyCss();
        root.layout();
        List<ListCell<?>> cells = new ArrayList<>();
        for (Node node : list.lookupAll(".list-cell")) {
            if (node instanceof ListCell<?> cell && !cell.isEmpty()) {
                cells.add(cell);
            }
        }
        cells.sort(Comparator.comparingInt(ListCell::getIndex));
        return cells;
    }

    private static Node choiceIn(ComboBox<?> box, Object item) {
        for (ListCell<?> cell : choicesOf(box)) {
            if (Objects.equals(cell.getItem(), item)) {
                return cell;
            }
        }
        throw new AssertionError("no choice " + item + " in the open list");
    }

    private static List<String> choiceTexts(ComboBox<?> box) {
        List<String> texts = new ArrayList<>();
        for (ListCell<?> cell : choicesOf(box)) {
            texts.add(cell.getText());
        }
        return texts;
    }

    // Runs the action on a fixture whose scene is in a shown window, where popups open.
    private static void inWindow(FixtureAction action) throws Exception {
        AtomicReference<Stage> shown = new AtomicReference<>();
        try {
            onFx(() -> {
                Fixture f = new Fixture(20);
                Stage stage = new Stage();
                shown.set(stage);
                stage.setScene(f.root.getScene());
                stage.show();
                pump(f.root);
                action.run(f);
            });
        } finally {
            Platform.runLater(() -> {
                if (shown.get() != null) {
                    shown.get().hide();
                }
            });
        }
    }

    private static KeyEvent keyEvent(KeyCode code) {
        return new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false);
    }

    private static void key(Node target, KeyCode code) {
        target.fireEvent(keyEvent(code));
    }

    private static void onFx(FxAction action) throws Exception {
        AtomicReference<Throwable> error = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable t) {
                error.set(t);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(10, TimeUnit.SECONDS)) {
            throw new AssertionError("FX action timed out");
        }
        Throwable t = error.get();
        if (t instanceof AssertionError assertion) {
            throw assertion;
        }
        if (t != null) {
            throw new AssertionError(t);
        }
    }

    @FunctionalInterface
    private interface FxAction {
        void run() throws Exception;
    }

    @FunctionalInterface
    private interface FixtureAction {
        void run(Fixture f) throws Exception;
    }
}
