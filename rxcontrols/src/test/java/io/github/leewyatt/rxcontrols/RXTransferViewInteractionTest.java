package io.github.leewyatt.rxcontrols;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.scene.Node;
import javafx.scene.control.ButtonType;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.IntStream;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.TransferTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;

/** Exercises list activation, block moves, dialog routing and a large filtered assignment. */
class RXTransferViewInteractionTest {

    @BeforeAll
    static void start() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    @Test
    void doubleClickLeavesTheAssignmentAloneByDefault() throws Exception {
        runFx(() -> {
            TransferTestSupport<Member> page = members();
            doubleClick(cell(page.source, 1));
            assertEquals(ASSIGNED, page.view.getTargetKeys());
            doubleClick(cell(page.target, 1));
            assertEquals(ASSIGNED, page.view.getTargetKeys());
            key(page.source, KeyCode.HOME);
            key(page.source, KeyCode.ENTER);
            assertEquals(List.of("05", "06", "01"), page.view.getTargetKeys());
        });
    }

    @Test
    void activationOnlyMovesTheCurrentRowAndRangeSkipsIneligibleItems() throws Exception {
        runFx(() -> {
            TransferTestSupport<Member> page = fixedOrderMembers();
            BooleanProperty doubleClickEnabled = new SimpleBooleanProperty(true);
            page.view.transferOnDoubleClickProperty().bind(doubleClickEnabled);
            key(page.source, KeyCode.HOME);
            key(page.source, KeyCode.SPACE);
            key(page.source, KeyCode.DOWN);
            key(page.source, KeyCode.ENTER);
            assertEquals(List.of("05", "06", "02"), page.view.getTargetKeys());
            assertEquals(List.of(MEMBERS.get(0)), page.source.getSelectionModel().getSelectedItems());
            key(page.source, KeyCode.HOME);
            key(page.source, KeyCode.DOWN);
            key(page.source, KeyCode.SPACE);
            key(page.source, KeyCode.ENTER);
            assertEquals(List.of("05", "06", "02"), page.view.getTargetKeys());
            page.layout();
            doubleClick(cell(page.source, 1));
            doubleClick(cell(page.target, 0));
            assertEquals(List.of("05", "06", "02"), page.view.getTargetKeys());
            key(page.source, KeyCode.HOME);
            page.source.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.END, true, false, false, false));
            assertEquals(List.of(0, 2), page.source.getSelectionModel().getSelectedIndices());
            doubleClick(cell(page.source, 2));
            assertEquals(List.of("05", "06", "02", "04"), page.view.getTargetKeys());
            assertEquals(List.of(0), page.source.getSelectionModel().getSelectedIndices());
            page.layout();
            doubleClickEnabled.set(false);
            doubleClick(cell(page.target, 3));
            assertEquals(List.of("05", "06", "02", "04"), page.view.getTargetKeys());
            key(page.target, KeyCode.HOME);
            key(page.target, KeyCode.ENTER);
            assertEquals("05", page.view.getTargetKeys().get(0));
        });
    }

    @Test
    void shiftArrowsMoveTheCursorAcrossRestrictedRowsInBothDirections() throws Exception {
        runFx(() -> {
            RXTransferView<String, String> view = new RXTransferView<>(Function.identity());
            view.setAddValidator(item -> !item.equals("2"));
            view.setSourceReorderable(false);
            view.load(List.of("1", "2", "3", "4"), List.of());
            TransferTestSupport<String> page = new TransferTestSupport<>(view);
            for (boolean reverse : List.of(true, false)) {
                key(page.source, reverse ? KeyCode.END : KeyCode.HOME);
                KeyCode arrow = reverse ? KeyCode.UP : KeyCode.DOWN;
                for (int step = 1; step <= 3; step++) {
                    page.source.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", arrow, true, false, false, false));
                    assertEquals(reverse ? 3 - step : step, page.source.getFocusedIndex());
                    assertFalse(page.source.getSelectionModel().isSelected(1));
                }
                assertEquals(List.of(0, 2, 3), page.source.getSelectionModel().getSelectedIndices());
            }
        });
    }

    @Test
    void shiftClickOnAnUnmarkableRowKeepsTheCursorThere() throws Exception {
        runFx(() -> {
            RXTransferView<String, String> view = new RXTransferView<>(Function.identity());
            view.setAddValidator(item -> !item.equals("4"));
            view.setSourceReorderable(false);
            view.load(List.of("1", "2", "3", "4"), List.of());
            TransferTestSupport<String> page = new TransferTestSupport<>(view);
            press(cell(page.source, 0), false);
            press(cell(page.source, 3), true);
            assertEquals(List.of(0, 1, 2), page.source.getSelectionModel().getSelectedIndices());
            assertEquals(3, page.source.getFocusedIndex());
        });
    }

    @Test
    void rowFillMarksAccumulateAndSkipUnmarkableRows() throws Exception {
        runFx(() -> {
            RXTransferView<String, String> view = new RXTransferView<>(Function.identity());
            view.setAddValidator(item -> !item.equals("2"));
            view.setSourceReorderable(false);
            view.load(List.of("1", "2", "3"), List.of());
            TransferTestSupport<String> page = new TransferTestSupport<>(view);
            view.getScene().getStylesheets().add("data:text/css,"
                    + ".rx-transfer-view .rx-list-view { -rx-selection-visual-mode: row; }");
            page.layout();
            assertEquals(RXListView.SelectionVisualMode.ROW, page.source.getSelectionVisualMode());
            press(cell(page.source, 0), false);
            press(cell(page.source, 2), false);
            assertEquals(List.of(0, 2), page.source.getSelectionModel().getSelectedIndices());
            press(cell(page.source, 1), false);
            assertEquals(List.of(0, 2), page.source.getSelectionModel().getSelectedIndices());
            assertEquals(1, page.source.getFocusedIndex());
            key(page.source, KeyCode.DOWN);
            assertEquals(List.of(0, 2), page.source.getSelectionModel().getSelectedIndices());
            key(page.source, KeyCode.SPACE);
            assertEquals(List.of(0), page.source.getSelectionModel().getSelectedIndices());
        });
    }

    @Test
    void theCursorStaysWhenMarksElsewhereAreRestored() throws Exception {
        runFx(() -> {
            TransferTestSupport<String> page = fields();
            page.view.setRemoveValidator(item -> !item.equals("name"));
            page.target.getSelectionModel().selectIndices(3, 4);
            key(page.target, KeyCode.HOME);
            key(page.target, KeyCode.DOWN);
            key(page.target, KeyCode.ENTER);
            assertEquals(ORDER, page.view.getTargetKeys());
            assertEquals(1, page.target.getFocusedIndex());
            key(page.target, KeyCode.DOWN);
            key(page.target, KeyCode.ENTER);
            assertEquals(List.of("email", "name", "city", "dept"), page.view.getTargetKeys());
            assertEquals(1, page.target.getFocusedIndex());
            alt(page.target, KeyCode.UP);
            assertEquals(List.of("email", "city", "dept", "name"), page.view.getTargetKeys());
            assertEquals(2, page.target.getFocusedIndex());
            key(page.target, KeyCode.DOWN);
            key(page.target, KeyCode.SPACE);
            page.view.setTargetReorderable(false);
            assertEquals(3, page.target.getFocusedIndex());
            assertEquals(List.of("city", "dept"), page.target.getSelectionModel().getSelectedItems());
        });
    }

    @Test
    void reorderingTakesTheCursorAndTheViewportToTheMovedRow() throws Exception {
        runFx(() -> {
            List<String> items = IntStream.range(0, 100).mapToObj(i -> "K" + i).toList();
            RXTransferView<String, String> view = new RXTransferView<>(Function.identity());
            view.load(items, items);
            TransferTestSupport<String> page = new TransferTestSupport<>(view);
            key(page.target, KeyCode.HOME);
            key(page.target, KeyCode.SPACE);
            key(page.target, KeyCode.DOWN);
            ((RXButton) view.lookup(".target > .actions > .bottom-button")).fire();
            page.layout();
            assertEquals("K0", page.target.getItems().get(99));
            assertEquals(99, page.target.getFocusedIndex());
            assertEquals(99, page.target.getVisibleRange().lastIndex());
        });
    }

    @Test
    void emptyingASideWithoutSearchTakesTheOtherCursorToTheMovedRows() throws Exception {
        runFx(() -> {
            List<String> items = IntStream.range(0, 100).mapToObj(i -> "K" + i).toList();
            RXTransferView<String, String> view = new RXTransferView<>(Function.identity());
            view.setSearchable(false);
            view.load(items, items.subList(0, 95));
            TransferTestSupport<String> page = new TransferTestSupport<>(view);
            page.addAll.fire();
            page.layout();
            // A list whose cursor was never placed stays without one, so a repeated Enter stops here.
            assertEquals(-1, page.target.getFocusedIndex());
            assertTrue(page.target.getVisibleRange().lastIndex() >= 95);

            view.replaceTargetKeys(items.subList(0, 95));
            key(page.target, KeyCode.HOME);
            key(page.target, KeyCode.SPACE);
            page.layout();
            page.addAll.fire();
            page.layout();
            assertEquals(95, page.target.getFocusedIndex());
            assertEquals(List.of(0), page.target.getSelectionModel().getSelectedIndices());
            assertTrue(page.target.getVisibleRange().firstIndex() <= 95);
            assertTrue(page.target.getVisibleRange().lastIndex() >= 95);
            key(page.target, KeyCode.ENTER);
            assertEquals(List.of("K95"), page.source.getItems());
        });
    }

    @Test
    void changingPermissionsKeepsTheShiftAnchor() throws Exception {
        runFx(() -> {
            TransferTestSupport<String> page = fields();
            key(page.target, KeyCode.HOME);
            shift(page.target, KeyCode.DOWN);
            shift(page.target, KeyCode.DOWN);
            page.view.setTargetReorderable(false);
            shift(page.target, KeyCode.DOWN);
            assertEquals(List.of(0, 1, 2, 3), page.target.getSelectionModel().getSelectedIndices());
            page.view.setRemoveValidator(item -> !item.equals("name"));
            shift(page.target, KeyCode.DOWN);
            assertEquals(List.of(0, 2, 3, 4), page.target.getSelectionModel().getSelectedIndices());
        });
    }

    @Test
    void refusedItemsCanBeReorderedButNeverLeaveTheirSide() throws Exception {
        runFx(() -> {
            TransferTestSupport<String> page = fields();
            page.view.setTransferOnDoubleClick(true);
            page.view.setRemoveValidator(item -> !item.equals("name") && !item.equals("dept"));
            MultipleSelectionModel<String> marks = page.target.getSelectionModel();
            key(page.target, KeyCode.HOME);
            key(page.target, KeyCode.DOWN);
            key(page.target, KeyCode.SPACE);
            assertEquals(List.of("name"), marks.getSelectedItems());
            assertTrue(page.remove.isDisabled());
            assertEquals("Return (0)", page.remove.getAccessibleText());
            assertEquals("Return all matches (3)", page.removeAll.getAccessibleText());
            page.up.fire();
            alt(page.target, KeyCode.DOWN);
            page.down.fire();
            assertEquals(List.of("email", "phone", "name", "city", "dept"), page.view.getTargetKeys());
            key(page.target, KeyCode.ENTER);
            doubleClick(cell(page.target, 2));
            assertEquals(5, page.view.getTargetKeys().size());

            int cursor = page.target.getFocusedIndex();
            page.allTarget.fire();
            assertTrue(page.allTarget.isSelected());
            assertEquals(cursor, page.target.getFocusedIndex());
            assertEquals(5, marks.getSelectedItems().size());
            assertEquals("Return (3)", page.remove.getAccessibleText());
            page.remove.fire();
            assertEquals(List.of("name", "dept"), page.view.getTargetKeys());
            assertEquals(List.of("name", "dept"), marks.getSelectedItems());
            assertTrue(page.remove.isDisabled());
            assertTrue(page.removeAll.isDisabled());
            assertTrue(page.allTarget.isSelected());
        });
    }

    @Test
    void refusedSourceItemsCanBeReorderedButNotAdded() throws Exception {
        runFx(() -> {
            TransferTestSupport<String> page = fields();
            page.view.setAddValidator(item -> !item.equals("created"));
            RXButton top = (RXButton) page.view.lookup(".source > .actions > .top-button");
            page.source.getSelectionModel().select(2);
            assertTrue(page.add.isDisabled());
            top.fire();
            assertEquals(List.of("created", "id", "country"), page.source.getItems());
            page.source.getSelectionModel().select(1);
            page.add.fire();
            assertEquals(List.of("created", "country"), page.source.getItems());
            page.addAll.fire();
            assertEquals(List.of("created"), page.source.getItems());
        });
    }

    @Test
    void turningOrderingOffUnmarksOnlyRefusedRows() throws Exception {
        runFx(() -> {
            TransferTestSupport<String> page = fields();
            page.view.setRemoveValidator(item -> !item.equals("name"));
            MultipleSelectionModel<String> marks = page.target.getSelectionModel();
            marks.selectIndices(1, 2);
            page.source.getSelectionModel().select(0);
            page.view.setSourceReorderable(false);
            assertEquals(List.of("name", "phone"), marks.getSelectedItems());
            page.view.setTargetReorderable(false);
            assertEquals(List.of("phone"), marks.getSelectedItems());
            assertEquals(List.of("id"), page.source.getSelectionModel().getSelectedItems());
            assertTrue(page.allTarget.isIndeterminate());
            page.allTarget.fire();
            assertEquals(List.of("email", "phone", "city", "dept"), marks.getSelectedItems());
            assertTrue(page.allTarget.isSelected());
            page.view.setTargetReorderable(true);
            assertEquals(4, marks.getSelectedItems().size());
            assertTrue(page.allTarget.isIndeterminate());
        });
    }

    @Test
    void actualButtonsRetainMarkedKeysForEverySubsetAndDirection() throws Exception {
        runFx(() -> {
            TransferTestSupport<String> page = fields();
            MultipleSelectionModel<String> selection = page.target.getSelectionModel();
            AtomicInteger updates = new AtomicInteger();
            page.view.targetKeysProperty().addListener((o, old, value) -> updates.incrementAndGet());
            for (int mask = 0; mask < (1 << ORDER.size()); mask++) {
                for (boolean up : List.of(true, false)) {
                    page.view.replaceTargetKeys(ORDER);
                    List<String> marked = new ArrayList<>();
                    for (int i = 0; i < ORDER.size(); i++) {
                        if ((mask & (1 << i)) != 0) {
                            selection.select(i);
                            marked.add(ORDER.get(i));
                        }
                    }
                    updates.set(0);
                    RXButton button = up ? page.up : page.down;
                    boolean enabled = !button.isDisabled();
                    button.fire();
                    assertEquals(marked, selection.getSelectedItems());
                    assertEquals(page.view.getTargetKeys(), page.target.getItems());
                    assertEquals(enabled ? 1 : 0, updates.get());
                    assertEquals(!enabled, ORDER.equals(page.view.getTargetKeys()));
                }
            }
        });
    }

    @Test
    void aMoveThatCanContinueNeverDisablesItsButton() throws Exception {
        runFx(() -> {
            TransferTestSupport<String> page = fields();
            page.target.getSelectionModel().select(3);
            List<Boolean> changes = new ArrayList<>();
            page.up.disabledProperty().addListener((o, old, disabled) -> changes.add(disabled));
            page.up.fire();
            page.up.fire();
            assertEquals(List.of(), changes);
            page.up.fire();
            assertEquals(List.of(true), changes);
        });
    }

    @Test
    void sortingIsLocalPreservesTheLeadAndStopsWhileFiltering() throws Exception {
        runFx(() -> {
            TransferTestSupport<String> page = fields();
            page.left.setText("id");
            page.target.getSelectionModel().selectIndices(1, 2);
            alt(page.target, KeyCode.UP);
            assertEquals(List.of("name", "phone", "email", "city", "dept"), page.view.getTargetKeys());
            assertEquals(1, page.target.getFocusedIndex());
            assertTrue(page.up.isDisabled());
            alt(page.target, KeyCode.DOWN);
            assertEquals(ORDER, page.view.getTargetKeys());
            page.view.setFilterFactory(query -> query::contains);
            page.right.setText("email|phone|dept");
            assertEquals(List.of("id"), page.source.getItems());
            assertEquals(3, page.target.getItems().size());
            assertEquals(FIELDS.stream().filter(field -> !ORDER.contains(field)).toList(), page.view.getSourceItems());
            assertEquals(ORDER, page.view.getTargetItems());
            assertTrue(page.down.isDisabled());
            assertTrue(page.up.isDisabled());
            alt(page.target, KeyCode.UP);
            assertEquals(ORDER, page.view.getTargetKeys());
            page.right.setText("   ");
            assertFalse(page.up.isDisabled());
            page.up.fire();
            assertEquals(List.of("email", "phone", "name", "city", "dept"), page.view.getTargetKeys());
        });
    }

    @Test
    void titleClicksToggleOnlyEligibleMatchesOnThatSide() throws Exception {
        runFx(() -> {
            TransferTestSupport<Member> page = fixedOrderMembers();
            Node sourceTitle = page.view.lookup(".source .title");
            Node targetTitle = page.view.lookup(".target .title");
            page.left.setText("Design");
            page.source.getSelectionModel().select(0);
            assertTrue(page.allSource.isIndeterminate());
            click(sourceTitle, MouseButton.PRIMARY, 1);
            assertEquals(List.of(0, 2), page.source.getSelectionModel().getSelectedIndices());
            click(targetTitle, MouseButton.PRIMARY, 1);
            assertEquals(List.of(1), page.target.getSelectionModel().getSelectedIndices());
            click(sourceTitle, MouseButton.PRIMARY, 1);
            assertTrue(page.source.getSelectionModel().isEmpty());
            click(targetTitle, MouseButton.SECONDARY, 1);
            page.view.setSelectAllEnabled(false);
            click(targetTitle, MouseButton.PRIMARY, 1);
            assertEquals(List.of(1), page.target.getSelectionModel().getSelectedIndices());
            assertEquals(ASSIGNED, page.view.getTargetKeys());
        });
    }

    @Test
    void selectAllCanBeDisabledWithoutLosingMarksOrOtherActions() throws Exception {
        runFx(() -> {
            TransferTestSupport<Member> page = fixedOrderMembers();
            BooleanProperty enabled = new SimpleBooleanProperty(true);
            page.view.selectAllEnabledProperty().bind(enabled);
            page.source.getSelectionModel().select(1);
            enabled.set(false);
            assertFalse(page.allSource.isVisible());
            assertFalse(page.allTarget.isManaged());
            page.allSource.fire();
            selectAllShortcut(page.source);
            selectAllShortcut(page.target);
            assertEquals(List.of(1), page.source.getSelectionModel().getSelectedIndices());
            assertTrue(page.target.getSelectionModel().isEmpty());
            key(page.source, KeyCode.HOME);
            key(page.source, KeyCode.SPACE);
            assertEquals(List.of(0, 1), page.source.getSelectionModel().getSelectedIndices());
            assertFalse(page.addAll.isDisabled());
            enabled.set(true);
            assertTrue(page.allSource.isManaged());
            assertTrue(page.allSource.isIndeterminate());
            assertTrue(page.allTarget.isVisible());
            selectAllShortcut(page.source);
            assertEquals(List.of(0, 1, 3), page.source.getSelectionModel().getSelectedIndices());
            assertTrue(page.allSource.isSelected());
            assertEquals(ASSIGNED, page.view.getTargetKeys());
        });
    }

    @Test
    void clearButtonsResetOnlyTheirOwnSearch() throws Exception {
        runFx(() -> {
            TransferTestSupport<Member> page = members();
            Node left = page.left.lookup(".trailing-slot > .clear-button");
            Node right = page.right.lookup(".trailing-slot > .clear-button");
            assertNotNull(left);
            assertNotNull(right);
            assertFalse(left.isVisible());
            assertFalse(right.isVisible());

            page.left.setText("Alex");
            page.right.setText("Sam");
            page.layout();
            assertTrue(left.isVisible());
            assertTrue(right.isVisible());
            assertEquals(2, page.source.getItems().size());
            assertEquals(1, page.target.getItems().size());
            click(left, MouseButton.SECONDARY, 1);
            assertEquals("Alex", page.left.getText());

            press(left, false);
            click(left, MouseButton.PRIMARY, 1);
            assertEquals("", page.left.getText());
            assertFalse(left.isVisible());
            assertSame(page.left, page.view.getScene().getFocusOwner());
            assertEquals(page.view.getSourceItems(), page.source.getItems());
            assertEquals("Sam", page.right.getText());
            assertEquals(1, page.target.getItems().size());

            press(right, false);
            click(right, MouseButton.PRIMARY, 1);
            assertFalse(right.isVisible());
            assertSame(page.right, page.view.getScene().getFocusOwner());
            assertEquals(page.view.getTargetItems(), page.target.getItems());
            assertEquals(ASSIGNED, page.view.getTargetKeys());
        });
    }

    @Test
    void doubleArrowsMoveOnlyEligibleMatchesRegardlessOfMarks() throws Exception {
        runFx(() -> {
            TransferTestSupport<Member> page = members();
            List<List<String>> snapshots = new ArrayList<>();
            page.view.targetKeysProperty().addListener((o, old, keys) -> snapshots.add(keys));
            page.view.setSelectAllEnabled(false);
            page.left.setText("Design");
            page.right.setText("Sales");
            page.source.getSelectionModel().select(0);
            page.addAll.fire();
            assertEquals(List.of("05", "06", "02", "04"), page.view.getTargetKeys());
            assertTrue(page.addAll.isDisabled());
            assertTrue(page.removeAll.isDisabled());
            page.right.setText("Lin");
            page.removeAll.fire();
            assertEquals(List.of("05", "06", "02"), page.view.getTargetKeys());
            page.right.clear();
            page.removeAll.fire();
            assertEquals(List.of("05"), page.view.getTargetKeys());
            assertTrue(page.removeAll.isDisabled());
            assertEquals(3, snapshots.size());
        });
    }

    @Test
    void eachToolbarOrdersItsOwnListAndOnlyTargetChangesNotify() throws Exception {
        runFx(() -> {
            TransferTestSupport<String> page = fields();
            BooleanProperty sourceOrder = new SimpleBooleanProperty(true);
            BooleanProperty targetOrder = new SimpleBooleanProperty(true);
            page.view.sourceReorderableProperty().bind(sourceOrder);
            page.view.targetReorderableProperty().bind(targetOrder);
            List<List<String>> snapshots = new ArrayList<>();
            page.view.targetKeysProperty().addListener((o, old, keys) -> snapshots.add(keys));
            RXButton sourceTop = (RXButton) page.view.lookup(".source > .actions > .top-button");
            RXButton targetBottom = (RXButton) page.view.lookup(".target > .actions > .bottom-button");
            page.source.getSelectionModel().select(2);
            page.target.getSelectionModel().selectIndices(0, 2);
            sourceOrder.set(false);
            assertFalse(sourceTop.getParent().isManaged());
            alt(page.source, KeyCode.UP);
            assertEquals(List.of("id", "country", "created"), page.source.getItems());
            sourceOrder.set(true);
            page.left.setText("c");
            assertTrue(sourceTop.isDisabled());
            assertFalse(targetBottom.isDisabled());
            page.left.clear();
            targetOrder.set(false);
            assertFalse(targetBottom.getParent().isVisible());
            sourceTop.fire();
            assertEquals(List.of("created", "id", "country"), page.source.getItems());
            assertEquals(List.of("created"), page.source.getSelectionModel().getSelectedItems());
            assertTrue(snapshots.isEmpty());
            targetOrder.set(true);
            targetBottom.fire();
            assertEquals(List.of("name", "city", "dept", "email", "phone"), page.view.getTargetKeys());
            assertEquals(List.of("email", "phone"), page.target.getSelectionModel().getSelectedItems());
            assertTrue(targetBottom.isDisabled());
            page.addAll.fire();
            assertEquals(List.of("name", "city", "dept", "email", "phone", "created", "id", "country"),
                    page.view.getTargetKeys());
            assertEquals(2, snapshots.size());
        });
    }

    @Test
    void emptyEnterNeverConfirmsTheHostDialog() throws Exception {
        runFx(() -> {
            StackPane anchor = new StackPane();
            RXOverlayPane host = new RXOverlayPane(anchor);
            Stage stage = PulseTestSupport.show(host);
            try {
                RXTransferView<String, String> view = new RXTransferView<>(Function.identity());
                view.load(FIELDS, ORDER);
                RXDialogContent content = new RXDialogContent();
                content.setContent(view);
                RXDialog<ButtonType> dialog = new RXDialog<>();
                dialog.setAnimated(false);
                dialog.setContent(content);
                dialog.getButtonTypes().setAll(ButtonType.CANCEL, ButtonType.OK);
                dialog.setResultConverter(type -> type);
                dialog.show(anchor);
                TransferTestSupport<String> page = new TransferTestSupport<>(view);
                page.left.requestFocus();
                page.left.setText("missing");
                key(page.left, KeyCode.ENTER);
                assertSame(page.source, view.getScene().getFocusOwner());
                key(page.source, KeyCode.ENTER);
                assertTrue(dialog.isShowing());
                assertEquals(ORDER, view.getTargetKeys());
                key(page.source, KeyCode.ESCAPE);
                assertFalse(dialog.isShowing());
            } finally {
                stage.hide();
            }
        });
    }

    @Test
    void tenThousandRowsMoveInThreeCompleteCommits() throws Exception {
        runFx(() -> {
            List<String> items = IntStream.range(10000, 20000).mapToObj(i -> "P" + i).toList();
            List<String> hits = items.stream().filter(s -> s.endsWith("7")).toList();
            RXTransferView<String, String> view = new RXTransferView<>(Function.identity());
            view.setFilterFactory(term -> item -> item.endsWith(term));
            view.setTargetReorderable(true);
            view.load(items, List.of());
            TransferTestSupport<String> page = new TransferTestSupport<>(view);
            List<List<String>> snapshots = new ArrayList<>();
            view.targetKeysProperty().addListener((o, old, next) -> snapshots.add(next));
            page.left.setText("7");
            selectAllShortcut(page.source);
            page.add.fire();
            page.left.clear();
            assertEquals(9000, page.source.getItems().size());
            page.target.getSelectionModel().selectIndices(1, 2);
            page.up.fire();
            page.allTarget.fire();
            page.remove.fire();
            List<String> reordered = new ArrayList<>(hits);
            reordered.add(2, reordered.remove(0));
            assertEquals(List.of(hits, reordered, List.of()), snapshots);
            assertEquals(items, page.source.getItems());
        });
    }

    private static Node cell(RXListView<?> list, int index) {
        return list.lookupAll(".rx-list-cell").stream()
                .filter(node -> node instanceof RXListCell<?> cell && cell.getIndex() == index)
                .findFirst().orElseThrow();
    }

    private static void press(Node target, boolean shift) {
        target.fireEvent(new MouseEvent(MouseEvent.MOUSE_PRESSED, 5, 5, 5, 5, MouseButton.PRIMARY, 1,
                shift, false, false, false, true, false, false, false, false, true,
                new PickResult(target, 5, 5)));
    }

    private static void doubleClick(Node target) {
        click(target, MouseButton.PRIMARY, 2);
    }

    private static void click(Node target, MouseButton button, int count) {
        target.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, 5, 5, 5, 5, button, count,
                false, false, false, false, false, false, false, false, false, true,
                new PickResult(target, 5, 5)));
    }

    private static void key(Node target, KeyCode key) {
        target.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", key, false, false, false, false));
    }

    private static void selectAllShortcut(Node target) {
        target.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.A, false, true, false, true));
    }

    private static void shift(Node target, KeyCode key) {
        target.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", key, true, false, false, false));
    }

    private static void alt(Node target, KeyCode key) {
        target.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", key, false, false, true, false));
    }
}
