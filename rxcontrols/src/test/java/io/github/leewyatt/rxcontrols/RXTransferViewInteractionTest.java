package io.github.leewyatt.rxcontrols;

import javafx.scene.Node;
import javafx.scene.control.ButtonType;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.layout.StackPane;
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
    void activationOnlyMovesTheCurrentRowAndRangeSkipsIneligibleItems() throws Exception {
        runFx(() -> {
            var page = members();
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
            key(page.target, KeyCode.HOME);
            key(page.target, KeyCode.ENTER);
            assertEquals("05", page.view.getTargetKeys().get(0));
        });
    }

    @Test
    void shiftArrowsMoveTheCursorAcrossRestrictedRowsInBothDirections() throws Exception {
        runFx(() -> {
            var view = new RXTransferView<String, String>(Function.identity());
            view.setAddValidator(item -> !item.equals("2"));
            view.load(List.of("1", "2", "3", "4"), List.of());
            var page = new TransferTestSupport<>(view);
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
    void actualButtonsRetainMarkedKeysForEverySubsetAndDirection() throws Exception {
        runFx(() -> {
            var page = fields();
            var selection = page.target.getSelectionModel();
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
    void sortingIsLocalPreservesTheLeadAndStopsWhileFiltering() throws Exception {
        runFx(() -> {
            var page = fields();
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
    void emptyEnterNeverConfirmsTheHostDialog() throws Exception {
        runFx(() -> {
            StackPane anchor = new StackPane();
            RXOverlayPane host = new RXOverlayPane(anchor);
            var stage = PulseTestSupport.show(host);
            try {
                var view = new RXTransferView<String, String>(Function.identity());
                view.load(FIELDS, ORDER);
                RXDialogContent content = new RXDialogContent();
                content.setContent(view);
                RXDialog<ButtonType> dialog = new RXDialog<>();
                dialog.setAnimated(false);
                dialog.setContent(content);
                dialog.getButtonTypes().setAll(ButtonType.CANCEL, ButtonType.OK);
                dialog.setResultConverter(type -> type);
                dialog.show(anchor);
                var page = new TransferTestSupport<>(view);
                page.left.requestFocus();
                page.left.setText("missing");
                key(page.left, KeyCode.ENTER);
                assertSame(page.source, view.getScene().getFocusOwner());
                key(page.source, KeyCode.ENTER);
                assertTrue(dialog.isShowing());
                assertEquals("No matches", page.message.getText());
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
            var view = new RXTransferView<String, String>(Function.identity());
            view.setFilterFactory(term -> item -> item.endsWith(term));
            view.setTargetReorderable(true);
            view.load(items, List.of());
            var page = new TransferTestSupport<>(view);
            List<List<String>> snapshots = new ArrayList<>();
            view.targetKeysProperty().addListener((o, old, next) -> snapshots.add(next));
            page.left.setText("7");
            page.source.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.A, false, true, false, true));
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

    private static void doubleClick(Node target) {
        target.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, 5, 5, 5, 5, MouseButton.PRIMARY, 2,
                false, false, false, false, false, false, false, false, false, true,
                new PickResult(target, 5, 5)));
    }

    private static void key(Node target, KeyCode key) {
        target.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", key, false, false, false, false));
    }

    private static void alt(Node target, KeyCode key) {
        target.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", key, false, false, true, false));
    }
}
