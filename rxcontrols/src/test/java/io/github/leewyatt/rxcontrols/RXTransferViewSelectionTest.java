package io.github.leewyatt.rxcontrols;

import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.control.Label;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.TransferTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;

/** Verifies the membership, permission and filtering rules through the real list models. */
class RXTransferViewSelectionTest {

    @BeforeAll
    static void start() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    @Test
    void marksSurviveOnlyWhileVisibleAndEligible() throws Exception {
        runFx(() -> {
            TransferTestSupport<Member> page = fixedOrderMembers();
            MultipleSelectionModel<Member> selection = page.source.getSelectionModel();
            selection.select(0);
            page.left.setText("  DESIGN ");
            assertTrue(selection.isEmpty());
            selection.select(0);
            assertTrue(page.allSource.isIndeterminate());
            page.left.setText("Sales");
            page.left.setText("Design");
            assertTrue(selection.isEmpty());
            page.left.clear();
            for (int index = 0; index < 4; index++) {
                selection.select(index);
            }
            page.left.setText("design");
            assertEquals(List.of(MEMBERS.get(1), MEMBERS.get(3)), selection.getSelectedItems());
            assertTrue(page.allSource.isSelected());
            assertFalse(page.allSource.isIndeterminate());
            page.allSource.fire();
            assertTrue(selection.isEmpty());
            selection.select(1);
            assertTrue(selection.isEmpty());
            selection.select(0);
            page.add.fire();
            assertEquals(List.of("05", "06", "02"), page.view.getTargetKeys());
        });
    }

    @Test
    void headerAndBatchOnlyIncludeAllowedMatches() throws Exception {
        runFx(() -> {
            TransferTestSupport<Member> page = fixedOrderMembers();
            List<List<String>> changes = new ArrayList<>();
            page.view.targetKeysProperty().addListener((o, old, keys) -> changes.add(keys));
            page.source.getSelectionModel().select(0);
            page.left.setText("Design");
            page.right.setText("Sales");
            page.source.getSelectionModel().select(0);
            assertTrue(page.allSource.isIndeterminate());
            page.allSource.fire();
            assertTrue(changes.isEmpty());
            assertEquals("Add (2)", page.add.getAccessibleText());
            assertTrue(page.allSource.isSelected());
            page.add.fire();
            assertEquals(List.of(MEMBERS.get(2)), page.source.getItems());
            assertTrue(page.allSource.isDisabled());
            assertFalse(page.allSource.isIndeterminate());
            assertEquals(List.of(MEMBERS.get(4)), page.target.getItems());
            assertEquals("0 marked · 1 of 4 shown", ((Label) page.view.lookup(".target > .content > .header > .heading > .summary")).getAccessibleText());
            page.right.clear();
            page.allTarget.fire();
            assertEquals("Return (3)", page.remove.getAccessibleText());
            page.remove.fire();
            assertEquals(List.of(List.of("05", "06", "02", "04"), List.of("05")), changes);
            assertEquals(List.of(MEMBERS.get(1), MEMBERS.get(2), MEMBERS.get(3), MEMBERS.get(5)),
                    page.source.getItems());
            assertTrue(page.remove.isDisabled());
        });
    }

    @Test
    void changingPoliciesRepairsMarksAndClosingSearchNeverRevivesThem() throws Exception {
        runFx(() -> {
            TransferTestSupport<Member> page = fixedOrderMembers();
            page.allSource.fire();
            page.allTarget.fire();
            ObjectProperty<Predicate<Member>> policy =
                    new SimpleObjectProperty<>(item -> item.name().equals("Alex"));
            page.view.addValidatorProperty().bind(policy);
            assertEquals(List.of(0, 1), page.source.getSelectionModel().getSelectedIndices());
            page.left.setText("Sales");
            page.right.setText("Design");
            page.view.setSearchable(false);
            assertFalse(page.left.isManaged());
            assertEquals("", page.right.getText());
            assertEquals(List.of(0), page.source.getSelectionModel().getSelectedIndices());
            assertEquals(List.of(1), page.target.getSelectionModel().getSelectedIndices());
            policy.set(item -> false);
            assertTrue(page.add.isDisabled());
            assertFalse(page.remove.isDisabled());
            page.view.addValidatorProperty().unbind();
            page.view.setAddValidator(null);
            page.allSource.fire();
            assertEquals(4, page.source.getSelectionModel().getSelectedItems().size());
        });
    }

    @Test
    void rechecksPermissionsAtTheTimeOfTheCommand() throws Exception {
        runFx(() -> {
            TransferTestSupport<Member> page = fixedOrderMembers();
            List<String> approved = new ArrayList<>(List.of("01", "02"));
            page.view.setAddValidator(member -> approved.contains(member.id()));
            page.allSource.fire();
            approved.remove("01");
            page.add.fire();
            assertEquals(List.of("05", "06", "02"), page.view.getTargetKeys());
            assertTrue(page.source.getSelectionModel().isEmpty());
        });
    }

    private record Slot(String id, String label) {
        @Override
        public boolean equals(Object obj) {
            return obj instanceof Slot slot && label.equals(slot.label);
        }

        @Override
        public int hashCode() {
            return label.hashCode();
        }
    }

    @Test
    void enterOnARefusedItemNeverReachesAnEqualOne() throws Exception {
        runFx(() -> {
            RXTransferView<Slot, String> view = new RXTransferView<>(Slot::id);
            view.setRemoveValidator(slot -> !slot.id().equals("slot2"));
            List<String> keys = List.of("slot1", "name", "slot2", "city");
            view.load(List.of(new Slot("slot1", "Tax"), new Slot("name", "Name"), new Slot("slot2", "Tax"),
                    new Slot("city", "City")), keys);
            TransferTestSupport<Slot> page = new TransferTestSupport<>(view);
            for (KeyCode code : List.of(KeyCode.END, KeyCode.SPACE, KeyCode.UP, KeyCode.ENTER, KeyCode.ENTER)) {
                page.target.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
            }
            assertEquals(2, page.target.getFocusedIndex());
            assertEquals(keys, view.getTargetKeys());
        });
    }

    @Test
    void theCursorStaysOnItsKeyAmongEqualItems() throws Exception {
        runFx(() -> {
            RXTransferView<Slot, String> view = new RXTransferView<>(Slot::id);
            view.load(List.of(new Slot("slot1", "Tax"), new Slot("name", "Name"), new Slot("slot2", "Tax"),
                    new Slot("city", "City")), List.of("slot1", "name", "slot2", "city"));
            TransferTestSupport<Slot> page = new TransferTestSupport<>(view);
            for (KeyCode code : List.of(KeyCode.END, KeyCode.SPACE, KeyCode.HOME, KeyCode.DOWN, KeyCode.SPACE,
                    KeyCode.DOWN)) {
                page.target.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
            }
            page.remove.fire();
            assertEquals(List.of("slot1", "slot2"), view.getTargetKeys());
            assertEquals(1, page.target.getFocusedIndex());
            assertEquals(List.of(), page.target.getSelectionModel().getSelectedIndices());
        });
    }

    @Test
    void equalItemsWithDistinctKeysNeverMergeDuringRemovalOrFiltering() throws Exception {
        runFx(() -> {
            Slot first = new Slot("slot1", "Tax");
            Slot second = new Slot("slot2", "Tax");
            RXTransferView<Slot, String> view = new RXTransferView<>(Slot::id);
            view.load(List.of(first, second), List.of());
            TransferTestSupport<Slot> page = new TransferTestSupport<>(view);
            page.source.getSelectionModel().select(1);
            page.add.fire();
            assertEquals(List.of("slot2"), view.getTargetKeys());
            assertEquals(1, page.source.getItems().size());
            assertSame(first, page.source.getItems().get(0));
            assertSame(second, page.target.getItems().get(0));
            page.allTarget.fire();
            page.remove.fire();
            view.setFilterFactory(query -> slot -> slot.id().equals(query));
            page.left.setText("slot2");
            page.allSource.fire();
            page.left.clear();
            assertEquals(List.of(1), page.source.getSelectionModel().getSelectedIndices());
            page.add.fire();
            assertEquals(List.of("slot2"), view.getTargetKeys());
        });
    }
}
