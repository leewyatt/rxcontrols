package io.github.leewyatt.rxcontrols;

import javafx.application.Platform;
import javafx.beans.property.ListProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleListProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.scene.control.ListView;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.SelectionMode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Contract tests for {@link RXIndexedSelectionModel}: single/multiple selection,
 * the sorted-distinct {@code selectedIndices} / derived {@code selectedItems}
 * observable lists, coalesced changes, and selection maintenance as the items
 * list mutates (add/remove shift, removal drop, permutation re-map, swap). No
 * skin or layout is involved — the model is exercised directly.
 */
public class RXIndexedSelectionModelTest {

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
    }

    private static ObservableList<String> items(int count) {
        ObservableList<String> items = FXCollections.observableArrayList();
        for (int i = 0; i < count; i++) {
            items.add("Item " + i);
        }
        return items;
    }

    private static RXTileView<String> view(int count) {
        return new RXTileView<>(items(count));
    }

    @Test
    public void defaultModelIsSingleAndNonNull() {
        MultipleSelectionModel<String> sm = view(5).getSelectionModel();
        assertNotNull(sm);
        assertInstanceOf(RXIndexedSelectionModel.class, sm);
        assertSame(SelectionMode.SINGLE, sm.getSelectionMode());
        assertTrue(sm.isEmpty());
        assertEquals(-1, sm.getSelectedIndex());
    }

    @Test
    public void singleSelectReplaces() {
        MultipleSelectionModel<String> sm = view(10).getSelectionModel();
        sm.select(2);
        assertEquals(List.of(2), sm.getSelectedIndices());
        sm.select(5);
        assertEquals(List.of(5), sm.getSelectedIndices(), "SINGLE replaces the prior selection");
        assertEquals(5, sm.getSelectedIndex());
        assertEquals("Item 5", sm.getSelectedItem());
    }

    @ParameterizedTest
    @ValueSource(strings = {"Ben", "Retired"})
    public void anIndexListenerCanRestoreThePreviousSelectionDuringSelectByValue(String requested) {
        RXTileView<String> view = new RXTileView<>(FXCollections.observableArrayList("Alice", "Ben"));
        MultipleSelectionModel<String> sm = view.getSelectionModel();
        sm.select("Alice");
        sm.selectedIndexProperty().addListener((obs, old, index) -> {
            if (index.intValue() != 0) {
                sm.select(old.intValue());
            }
        });

        sm.select(requested);

        assertEquals("Alice", sm.getSelectedItem());
        assertEquals(List.of("Alice"), sm.getSelectedItems());
        assertEquals(0, sm.getSelectedIndex());
        assertEquals(List.of(0), sm.getSelectedIndices());
    }

    @Test
    public void singleSelectOfAbsentItemDropsPriorAndResolvesOnLaterAdd() {
        RXTileView<String> view = view(3);
        ObservableList<String> items = view.getItems();
        MultipleSelectionModel<String> sm = view.getSelectionModel(); // SINGLE by default

        sm.select("Item 0");
        assertEquals(List.of(0), sm.getSelectedIndices());

        // Absent item: SINGLE select replaces, so the prior index must be dropped.
        sm.select("New");
        assertEquals(-1, sm.getSelectedIndex());
        assertEquals("New", sm.getSelectedItem());
        assertTrue(sm.getSelectedIndices().isEmpty(), "SINGLE select of an absent item drops the prior selection");

        // When it appears, the remembered item resolves — not the old survivor promoted.
        items.add("New");
        assertEquals("New", sm.getSelectedItem(), "the remembered absent item resolves, not the prior survivor");
        assertEquals(3, sm.getSelectedIndex());
        assertEquals(List.of(3), sm.getSelectedIndices());
    }

    @Test
    public void multipleSelectAccumulatesSortedAndDistinct() {
        MultipleSelectionModel<String> sm = view(10).getSelectionModel();
        sm.setSelectionMode(SelectionMode.MULTIPLE);
        sm.select(5);
        sm.select(1);
        sm.select(3);
        sm.select(1); // duplicate ignored
        assertEquals(List.of(1, 3, 5), sm.getSelectedIndices());
        assertEquals(1, sm.getSelectedIndex(), "the lead is the last index touched");
    }

    @Test
    public void selectIndicesIsSortedDistinctWithLastValidLead() {
        MultipleSelectionModel<String> sm = view(10).getSelectionModel();
        sm.setSelectionMode(SelectionMode.MULTIPLE);
        sm.selectIndices(5, 1, 3, 1, 99); // 99 out of range, 1 duplicate
        assertEquals(List.of(1, 3, 5), sm.getSelectedIndices());
        assertEquals(1, sm.getSelectedIndex(), "lead is the last valid argument, a repeat included");
    }

    @Test
    public void selectIndicesWithRepeatedArgumentsMatchesListView() {
        int[][] calls = {{5, 3, 5}, {5, 1, 3, 1, 99}, {2, 2}};
        for (SelectionMode mode : SelectionMode.values()) {
            for (int[] call : calls) {
                int[] rest = Arrays.copyOfRange(call, 1, call.length);
                MultipleSelectionModel<String> sm = view(10).getSelectionModel();
                sm.setSelectionMode(mode);
                sm.selectIndices(call[0], rest);
                MultipleSelectionModel<String> expected = new ListView<>(items(10)).getSelectionModel();
                expected.setSelectionMode(mode);
                expected.selectIndices(call[0], rest);
                String label = mode + " " + Arrays.toString(call);
                assertEquals(expected.getSelectedIndices(), sm.getSelectedIndices(), label);
                assertEquals(expected.getSelectedIndex(), sm.getSelectedIndex(), label);
                assertEquals(expected.getSelectedItem(), sm.getSelectedItem(), label);
            }
        }
    }

    @Test
    public void selectIndicesOfSelectedRowsMovesOnlyTheLead() {
        MultipleSelectionModel<String> sm = view(10).getSelectionModel();
        sm.setSelectionMode(SelectionMode.MULTIPLE);
        sm.selectIndices(1, 3, 5);
        AtomicInteger indexChanges = new AtomicInteger();
        AtomicInteger itemChanges = new AtomicInteger();
        sm.getSelectedIndices().addListener((ListChangeListener<Integer>) c -> indexChanges.incrementAndGet());
        sm.getSelectedItems().addListener((ListChangeListener<String>) c -> itemChanges.incrementAndGet());

        sm.selectIndices(1, 3, 5);
        sm.selectIndices(5, 1);

        assertEquals(0, indexChanges.get(), "selecting rows that are already selected fires no change");
        assertEquals(0, itemChanges.get(), "selecting rows that are already selected fires no change");
        assertEquals(List.of(1, 3, 5), sm.getSelectedIndices());
        assertEquals(1, sm.getSelectedIndex(), "the lead still moves to the last argument");
        assertEquals("Item 1", sm.getSelectedItem());

        sm.selectIndices(3, 4);

        assertEquals(1, indexChanges.get(), "a new row is still one coalesced change");
        assertEquals(1, itemChanges.get(), "a new row is still one coalesced change");
        assertEquals(List.of(1, 3, 4, 5), sm.getSelectedIndices());
    }

    @Test
    public void singleSelectIndicesOfTheSelectedRowFiresNoChange() {
        MultipleSelectionModel<String> sm = view(10).getSelectionModel();
        sm.select(2);
        AtomicInteger indexChanges = new AtomicInteger();
        sm.getSelectedIndices().addListener((ListChangeListener<Integer>) c -> indexChanges.incrementAndGet());

        sm.selectIndices(2);
        sm.selectIndices(5, 2);

        assertEquals(0, indexChanges.get(), "re-selecting the selected row fires no change");
        assertEquals(List.of(2), sm.getSelectedIndices());
        assertEquals(2, sm.getSelectedIndex());

        sm.selectIndices(2, 5);

        assertEquals(1, indexChanges.get(), "another row is one replace");
        assertEquals(List.of(5), sm.getSelectedIndices());
        assertEquals(5, sm.getSelectedIndex());
    }

    @Test
    public void selectedItemsTracksIndicesAndIsObservable() {
        MultipleSelectionModel<String> sm = view(10).getSelectionModel();
        sm.setSelectionMode(SelectionMode.MULTIPLE);
        AtomicInteger changes = new AtomicInteger();
        sm.getSelectedItems().addListener((ListChangeListener<String>) c -> changes.incrementAndGet());
        sm.select(0);
        sm.select(2);
        assertEquals(List.of("Item 0", "Item 2"), sm.getSelectedItems());
        assertTrue(changes.get() >= 2, "selectedItems fires changes as the selection grows");
    }

    @Test
    public void selectRangeSelectsInclusiveExclusive() {
        MultipleSelectionModel<String> sm = view(10).getSelectionModel();
        sm.setSelectionMode(SelectionMode.MULTIPLE);
        sm.selectRange(2, 5); // 2,3,4
        assertEquals(List.of(2, 3, 4), sm.getSelectedIndices());
    }

    @Test
    public void clearAndSelectEmitsOneChangePerCall() {
        MultipleSelectionModel<String> sm = view(10).getSelectionModel();
        AtomicInteger changes = new AtomicInteger();
        sm.getSelectedIndices().addListener((ListChangeListener<Integer>) c -> changes.incrementAndGet());
        sm.clearAndSelect(3);
        assertEquals(1, changes.get(), "clearAndSelect from empty is a single change");
        sm.clearAndSelect(5);
        assertEquals(2, changes.get(), "replace is a single coalesced change, not clear-then-add");
        assertEquals(List.of(5), sm.getSelectedIndices());
    }

    @Test
    public void clearAndSelectRangeEmitsOneChangeWithoutIntermediateClear() {
        RXIndexedSelectionModel<String> sm = (RXIndexedSelectionModel<String>) view(10).getSelectionModel();
        sm.setSelectionMode(SelectionMode.MULTIPLE);
        sm.select(0);
        List<List<Integer>> snapshots = new ArrayList<>();
        sm.getSelectedIndices().addListener((ListChangeListener<Integer>) change -> {
            while (change.next()) {
                snapshots.add(List.copyOf(sm.getSelectedIndices()));
            }
        });

        sm.clearAndSelectRange(0, 4);

        assertEquals(List.of(List.of(0, 1, 2, 3)), snapshots);
        assertEquals(3, sm.getSelectedIndex(), "the final range index becomes the lead");
    }

    @Test
    public void clearAndSelectRangeDescendingKeepsTargetAsLead() {
        RXIndexedSelectionModel<String> sm = (RXIndexedSelectionModel<String>) view(10).getSelectionModel();
        sm.setSelectionMode(SelectionMode.MULTIPLE);

        sm.clearAndSelectRange(3, -1);

        assertEquals(List.of(0, 1, 2, 3), sm.getSelectedIndices());
        assertEquals(0, sm.getSelectedIndex(), "descending ranges use the last traversed valid index as lead");
    }

    @Test
    public void clearAndSelectIndicesEmitsOneChangeWithoutIntermediateClear() {
        RXIndexedSelectionModel<String> sm = (RXIndexedSelectionModel<String>) view(10).getSelectionModel();
        sm.setSelectionMode(SelectionMode.MULTIPLE);
        sm.select(0);
        List<List<Integer>> snapshots = new ArrayList<>();
        sm.getSelectedIndices().addListener((ListChangeListener<Integer>) change -> {
            while (change.next()) {
                snapshots.add(List.copyOf(sm.getSelectedIndices()));
            }
        });

        sm.clearAndSelectIndices(List.of(7, 1, 4), 4);

        assertEquals(List.of(List.of(1, 4, 7)), snapshots);
        assertEquals(List.of(1, 4, 7), sm.getSelectedIndices());
        assertEquals(4, sm.getSelectedIndex(), "the explicit selected lead is preserved");
    }

    @Test
    public void clearSelectionByIndexAndAll() {
        MultipleSelectionModel<String> sm = view(10).getSelectionModel();
        sm.setSelectionMode(SelectionMode.MULTIPLE);
        sm.selectIndices(1, 2, 3);
        sm.clearSelection(2);
        assertEquals(List.of(1, 3), sm.getSelectedIndices());
        sm.clearSelection();
        assertTrue(sm.isEmpty());
        assertEquals(-1, sm.getSelectedIndex());
    }

    @Test
    public void selectByItemResolvesIndex() {
        MultipleSelectionModel<String> sm = view(10).getSelectionModel();
        sm.select("Item 4");
        assertEquals(4, sm.getSelectedIndex());
        assertTrue(sm.isSelected(4));
    }

    @Test
    public void selectAllIsNoOpInSingleAndFullInMultiple() {
        MultipleSelectionModel<String> single = view(6).getSelectionModel();
        single.selectAll();
        assertTrue(single.isEmpty(), "selectAll is a no-op in SINGLE mode");

        MultipleSelectionModel<String> multi = view(6).getSelectionModel();
        multi.setSelectionMode(SelectionMode.MULTIPLE);
        multi.selectAll();
        assertEquals(6, multi.getSelectedIndices().size());
    }

    @Test
    public void switchingToSingleCollapsesToLead() {
        MultipleSelectionModel<String> sm = view(10).getSelectionModel();
        sm.setSelectionMode(SelectionMode.MULTIPLE);
        sm.selectIndices(1, 3, 5);
        sm.setSelectionMode(SelectionMode.SINGLE);
        assertEquals(List.of(5), sm.getSelectedIndices(), "collapses to the lead (last selected)");
    }

    // ==================== Items maintenance ====================

    @Test
    public void disjointRemovalsPublishOnlyTheFinalSelection() {
        RXTileView<String> view = new RXTileView<>(FXCollections.observableArrayList(
                "Alice", "Ben", "Cam", "Dee", "Eve"));
        MultipleSelectionModel<String> sm = view.getSelectionModel();
        sm.setSelectionMode(SelectionMode.MULTIPLE);
        sm.selectIndices(2, 4);
        List<List<String>> values = new ArrayList<>();
        List<List<Integer>> indices = new ArrayList<>();
        List<Integer> leads = new ArrayList<>();
        sm.getSelectedItems().addListener((ListChangeListener<String>) c -> values.add(new ArrayList<>(c.getList())));
        sm.getSelectedIndices().addListener((ListChangeListener<Integer>) c -> indices.add(List.copyOf(c.getList())));
        sm.selectedIndexProperty().addListener((obs, old, index) -> leads.add(index.intValue()));

        view.getItems().removeAll("Alice", "Cam");

        assertEquals(List.of(List.of("Eve")), values);
        assertEquals(List.of(List.of(2)), indices);
        assertEquals(List.of(2), leads);
        assertEquals("Eve", sm.getSelectedItem());
    }

    @Test
    public void disjointRemovalsKeepThePriorRowFallbackForListViews() {
        RXListView<String> view = new RXListView<>(FXCollections.observableArrayList(
                "Alice", "Ben", "Cam", "Dee", "Eve"));
        MultipleSelectionModel<String> sm = view.getSelectionModel();
        sm.select("Cam");
        List<List<String>> values = new ArrayList<>();
        sm.getSelectedItems().addListener((ListChangeListener<String>) c -> values.add(new ArrayList<>(c.getList())));

        view.getItems().removeAll("Alice", "Cam");

        assertEquals(List.of(List.of("Ben")), values);
        assertEquals(0, sm.getSelectedIndex());
        assertEquals("Ben", sm.getSelectedItem());
    }

    @Test
    public void aSelectionListenerCanClearTheFallbackAfterRemoval() {
        RXListView<String> view = new RXListView<>(FXCollections.observableArrayList("Alice", "Ben", "Cam"));
        MultipleSelectionModel<String> sm = view.getSelectionModel();
        sm.select("Ben");
        sm.selectedItemProperty().addListener((obs, old, item) -> {
            if ("Alice".equals(item)) {
                sm.clearSelection();
            }
        });

        view.getItems().remove("Ben");

        assertTrue(sm.getSelectedItems().isEmpty());
        assertTrue(sm.getSelectedIndices().isEmpty());
        assertEquals(-1, sm.getSelectedIndex());
        assertNull(sm.getSelectedItem());
    }

    @Test
    public void aSelectedItemsListenerCanChooseADefaultAfterRemoval() {
        RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("Alice", "Ben", "Cam"));
        MultipleSelectionModel<String> sm = box.getSelectionModel();
        sm.select("Cam");
        sm.getSelectedItems().addListener((ListChangeListener<String>) change -> {
            if (change.getList().isEmpty()) {
                sm.selectFirst();
            }
        });

        box.getItems().remove("Cam");

        assertEquals("Alice", sm.getSelectedItem());
        assertEquals(0, sm.getSelectedIndex());
        assertEquals(List.of("Alice"), sm.getSelectedItems());
        assertEquals(List.of(0), sm.getSelectedIndices());
    }

    @Test
    public void removingTheFirstRowRefreshesTheItemAtTheSameSelectedIndex() {
        RXMasonryView<String> view = new RXMasonryView<>(FXCollections.observableArrayList("Alice", "Ben"));
        MultipleSelectionModel<String> sm = view.getSelectionModel();
        sm.selectFirst();

        view.getItems().remove(0);

        assertEquals(0, sm.getSelectedIndex());
        assertEquals("Ben", sm.getSelectedItem());
        assertEquals(List.of("Ben"), sm.getSelectedItems());
    }

    @Test
    public void selectionShiftsWhenItemsInsertedBefore() {
        RXTileView<String> view = view(10);
        ObservableList<String> items = view.getItems();
        MultipleSelectionModel<String> sm = view.getSelectionModel();
        sm.setSelectionMode(SelectionMode.MULTIPLE);
        sm.selectIndices(2, 4);
        items.add(0, "x");
        assertEquals(List.of(3, 5), sm.getSelectedIndices(), "indices shift by the inserted count");
    }

    @Test
    public void selectionShiftsWhenItemsRemovedBefore() {
        RXTileView<String> view = view(10);
        ObservableList<String> items = view.getItems();
        MultipleSelectionModel<String> sm = view.getSelectionModel();
        sm.setSelectionMode(SelectionMode.MULTIPLE);
        sm.selectIndices(2, 4);
        items.remove(0);
        assertEquals(List.of(1, 3), sm.getSelectedIndices());
    }

    @Test
    public void removingASelectedItemDropsItFromSelection() {
        RXTileView<String> view = view(10);
        ObservableList<String> items = view.getItems();
        MultipleSelectionModel<String> sm = view.getSelectionModel();
        sm.setSelectionMode(SelectionMode.MULTIPLE);
        sm.selectIndices(2, 4);
        items.remove(2); // removes the selected index 2; 4 shifts to 3
        assertEquals(List.of(3), sm.getSelectedIndices());
    }

    @Test
    public void replacingAllItemsClearsSelection() {
        RXTileView<String> view = view(5);
        ObservableList<String> items = view.getItems();
        MultipleSelectionModel<String> sm = view.getSelectionModel();
        sm.setSelectionMode(SelectionMode.MULTIPLE);
        sm.selectIndices(1, 2);
        items.setAll("a", "b", "c");
        assertTrue(sm.isEmpty(), "a full replace whose items are absent clears the selection");
        assertEquals(-1, sm.getSelectedIndex());
    }

    @Test
    public void permutationRemapsSelection() {
        ObservableList<String> items = FXCollections.observableArrayList("c", "a", "b");
        RXTileView<String> view = new RXTileView<>(items);
        MultipleSelectionModel<String> sm = view.getSelectionModel();
        sm.select(0); // "c"
        FXCollections.sort(items); // [a, b, c]; "c" moves to index 2
        assertTrue(sm.isSelected(2), "selection follows the item through a permutation");
        assertFalse(sm.isSelected(0));
        assertEquals(2, sm.getSelectedIndex());
        assertEquals("c", sm.getSelectedItem());
    }

    @Test
    public void itemsSwapReResolvesAndDetachesOldList() {
        ObservableList<String> listA = FXCollections.observableArrayList("a", "b", "c");
        RXTileView<String> view = new RXTileView<>(listA);
        MultipleSelectionModel<String> sm = view.getSelectionModel();
        sm.select(1); // "b"

        ObservableList<String> listB = FXCollections.observableArrayList("b", "x");
        view.setItems(listB);
        assertEquals(0, sm.getSelectedIndex(), "the selected item 'b' re-resolves to its index in the new list");

        listA.add(0, "z"); // mutate the OLD list
        assertEquals(0, sm.getSelectedIndex(), "the old list's listener was detached on swap");
    }

    @ParameterizedTest
    @EnumSource(SelectionMode.class)
    public void anIndexListenerChoosesFromTheNewListWithoutRetainingOldRows(SelectionMode mode) {
        RXTileView<String> view = new RXTileView<>(FXCollections.observableArrayList("Alice", "Ben"));
        MultipleSelectionModel<String> sm = view.getSelectionModel();
        sm.setSelectionMode(mode);
        sm.selectIndices(1, 0);
        sm.selectedIndexProperty().addListener((obs, old, index) -> {
            if (index.intValue() == -1) {
                sm.selectFirst();
            }
        });

        view.setItems(FXCollections.observableArrayList("Dan", "Eli"));

        assertEquals("Dan", sm.getSelectedItem());
        assertEquals(List.of("Dan"), sm.getSelectedItems());
        assertEquals(0, sm.getSelectedIndex());
        assertEquals(List.of(0), sm.getSelectedIndices());
    }

    @Test
    public void selectedNullItemReResolvesOnItemsSwap() {
        ObservableList<String> listA = FXCollections.observableArrayList("a", null, "c");
        RXTileView<String> view = new RXTileView<>(listA);
        MultipleSelectionModel<String> sm = view.getSelectionModel();
        sm.select(1);
        assertEquals(1, sm.getSelectedIndex());
        assertNull(sm.getSelectedItem());

        ObservableList<String> listB = FXCollections.observableArrayList("x", "y", null);
        view.setItems(listB);

        assertEquals(2, sm.getSelectedIndex(), "the selected null item re-resolves in the new list");
        assertEquals(List.of(2), sm.getSelectedIndices());
        assertNull(sm.getSelectedItem());
    }

    @Test
    public void noSelectionDoesNotResolveNullOnItemsSwap() {
        RXTileView<String> view = new RXTileView<>(FXCollections.observableArrayList("a"));
        MultipleSelectionModel<String> sm = view.getSelectionModel();

        view.setItems(FXCollections.observableArrayList((String) null));

        assertEquals(-1, sm.getSelectedIndex(), "an unselected null value is not treated as a remembered selection");
        assertTrue(sm.getSelectedIndices().isEmpty());
        assertNull(sm.getSelectedItem());
    }

    @Test
    public void removingTheLeadItemRevertsToPriorRow() {
        RXTileView<String> view = view(10);
        ObservableList<String> items = view.getItems();
        MultipleSelectionModel<String> sm = view.getSelectionModel();
        sm.select(3);
        items.remove(3); // removes the sole selected (lead) item
        assertEquals(2, sm.getSelectedIndex(), "the lead reverts to the prior existing row (RT-28637)");
        assertEquals("Item 2", sm.getSelectedItem(), "selectedIndex and selectedItem stay in sync");
        assertEquals(List.of(2), sm.getSelectedIndices());
        assertTrue(sm.isSelected(2));
    }

    @Test
    public void removingTheLeadInMultipleModePromotesASurvivor() {
        RXTileView<String> view = view(10);
        ObservableList<String> items = view.getItems();
        MultipleSelectionModel<String> sm = view.getSelectionModel();
        sm.setSelectionMode(SelectionMode.MULTIPLE);
        sm.selectIndices(1, 5); // lead = 5
        items.remove(5); // removes the lead; index 1 survives
        assertEquals(List.of(1), sm.getSelectedIndices());
        assertEquals(1, sm.getSelectedIndex(), "a surviving selection becomes the new lead");
        assertEquals("Item 1", sm.getSelectedItem(), "no dangling item is left on the lead");
    }

    @Test
    public void selectingAnAbsentItemThenAddingItResolvesTheIndex() {
        ObservableList<String> items = FXCollections.observableArrayList("a", "b", "c");
        RXTileView<String> view = new RXTileView<>(items);
        MultipleSelectionModel<String> sm = view.getSelectionModel();
        sm.select("z"); // not present: remembered, no index yet
        assertEquals(-1, sm.getSelectedIndex());
        assertEquals("z", sm.getSelectedItem());
        items.add("z"); // the remembered item appears
        assertEquals(3, sm.getSelectedIndex(), "the remembered item re-resolves to its new index");
        assertTrue(sm.isSelected(3));
    }

    @Test
    public void clearAndSelectOutOfRangeClearsSelection() {
        MultipleSelectionModel<String> sm = view(5).getSelectionModel();
        sm.select(2);
        sm.clearAndSelect(-1); // native parity: out-of-range clears instead of throwing
        assertTrue(sm.isEmpty());
        assertEquals(-1, sm.getSelectedIndex());
        sm.select(2);
        sm.clearAndSelect(5); // == getItemCount(), still out of range
        assertTrue(sm.isEmpty());
        assertNull(sm.getSelectedItem());
    }

    @Test
    public void clearingTheLeadIndexPromotesTheHighestSurvivor() {
        MultipleSelectionModel<String> sm = view(10).getSelectionModel();
        sm.setSelectionMode(SelectionMode.MULTIPLE);
        sm.selectIndices(1, 3, 5); // lead = 5
        sm.clearSelection(5);
        assertEquals(List.of(1, 3), sm.getSelectedIndices());
        assertEquals(3, sm.getSelectedIndex(),
                "clearing the lead with survivors promotes the highest, like the items-mutation path");
        assertEquals("Item 3", sm.getSelectedItem());
    }

    @Test
    public void clearingANonLeadIndexKeepsTheLead() {
        MultipleSelectionModel<String> sm = view(10).getSelectionModel();
        sm.setSelectionMode(SelectionMode.MULTIPLE);
        sm.selectIndices(1, 3, 5); // lead = 5
        sm.clearSelection(1);
        assertEquals(List.of(3, 5), sm.getSelectedIndices());
        assertEquals(5, sm.getSelectedIndex());
        assertEquals("Item 5", sm.getSelectedItem());
    }

    @Test
    public void clearingTheSoleSelectionEmptiesTheLead() {
        MultipleSelectionModel<String> sm = view(10).getSelectionModel();
        sm.setSelectionMode(SelectionMode.MULTIPLE);
        sm.select(4);
        sm.clearSelection(4);
        assertTrue(sm.isEmpty());
        assertEquals(-1, sm.getSelectedIndex());
        assertNull(sm.getSelectedItem());
    }

    // ==================== Recognized items ====================

    /** Two devices are equal only if their states are, too. */
    private record Device(Integer id, int state) {
    }

    private static List<Device> devices(int count, int state) {
        List<Device> devices = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            devices.add(new Device(i, state));
        }
        return devices;
    }

    private static <E> List<E> reversed(List<E> items) {
        List<E> reversed = new ArrayList<>(items);
        Collections.reverse(reversed);
        return reversed;
    }

    /** Items of ten devices with a model that recognizes them. */
    private static final class Fixture {
        private final ObjectProperty<ObservableList<Device>> property =
                new SimpleObjectProperty<>(FXCollections.observableArrayList(devices(10, 0)));
        private final RXIndexedSelectionModel<Device> model;

        private Fixture(Function<Device, Object> itemKey, int... selected) {
            model = new RXIndexedSelectionModel<>(property, false, itemKey);
            model.setSelectionMode(SelectionMode.MULTIPLE);
            for (int index : selected) {
                model.select(index);
            }
        }

        private List<Device> itemsAt(List<Integer> indices) {
            return indices.stream().map(property.get()::get).toList();
        }

        private void assertSelected(int lead, Integer... indices) {
            assertEquals(List.of(indices), model.getSelectedIndices());
            assertEquals(itemsAt(List.of(indices)), model.getSelectedItems());
            assertEquals(lead, model.getSelectedIndex());
            assertEquals(lead < 0 ? null : property.get().get(lead), model.getSelectedItem());
        }
    }

    @Test
    public void replacedItemsStaySelectedUnderTheirKey() {
        // The lead is 5, not the last of the selected rows.
        Fixture f = new Fixture(Device::id, 7, 5);
        f.property.get().set(5, new Device(5, 1));
        f.assertSelected(5, 5, 7);
        f.property.get().setAll(devices(10, 2));
        f.assertSelected(5, 5, 7);
        f.property.get().setAll(reversed(devices(10, 3)));
        f.assertSelected(4, 2, 4);
        f.property.set(FXCollections.observableArrayList(devices(12, 4)));
        f.assertSelected(5, 5, 7);

        List<Device> withoutFive = devices(10, 5);
        withoutFive.remove(5);
        f.property.set(FXCollections.observableArrayList(withoutFive));
        f.assertSelected(6, 6);
        f = new Fixture(Device::id, 7, 5);
        f.property.get().setAll(withoutFive);
        f.assertSelected(6, 6);
        f.property.get().set(6, new Device(99, 0));
        f.assertSelected(-1);
    }

    @Test
    public void itemsAreRecognizedAsThemselves() {
        Fixture f = new Fixture(device -> device, 7, 5);
        f.property.get().set(5, f.property.get().get(5));
        f.assertSelected(5, 5, 7);
        f.property.get().setAll(reversed(f.property.get()));
        f.assertSelected(4, 2, 4);
        f.property.set(FXCollections.observableArrayList(devices(10, 0)));
        f.assertSelected(5, 5, 7);
        f.property.get().set(5, new Device(5, 1));
        f.assertSelected(7, 7);
        f.property.get().setAll(devices(10, 2));
        f.assertSelected(-1);
    }

    @ParameterizedTest
    @EnumSource(SelectionMode.class)
    public void anItemSelectedInAdvanceIsRecognizedWhenItArrives(SelectionMode mode) {
        boolean multiple = mode == SelectionMode.MULTIPLE;
        List<Consumer<Fixture>> arrivals = List.of(
                f -> f.property.set(FXCollections.observableArrayList(devices(12, 1))),
                f -> f.property.get().setAll(devices(12, 1)),
                f -> f.property.get().addAll(devices(12, 1).subList(10, 12)));
        for (Consumer<Fixture> arrival : arrivals) {
            Fixture f = new Fixture(Device::id);
            f.model.setSelectionMode(mode);
            f.model.select(3);
            f.model.select(new Device(10, 0));
            arrival.accept(f);
            f.assertSelected(10, multiple ? new Integer[] {3, 10} : new Integer[] {10});
        }

        Fixture f = new Fixture(Device::id, 3);
        f.model.select(new Device(99, 0));
        f.property.get().setAll(devices(12, 1));
        f.assertSelected(3, 3);
        f.property.get().add(new Device(99, 0));
        f.assertSelected(3, 3);
    }

    @Test
    public void aFilterKeepsWhatIsLeftSelected() {
        FilteredList<Device> filtered = new FilteredList<>(FXCollections.observableArrayList(devices(10, 0)));
        Fixture f = new Fixture(device -> device);
        f.property.set(filtered);
        f.model.selectIndices(5, 7);
        filtered.setPredicate(device -> device.id() != 1);
        f.assertSelected(6, 4, 6);
        filtered.setPredicate(device -> device.id() > 5);
        f.assertSelected(1, 1);
        filtered.setPredicate(null);
        f.assertSelected(7, 7);
    }

    @Test
    public void aReplacedItemIsFoundWhereItWasSortedTo() {
        ObservableList<Device> source = FXCollections.observableArrayList(devices(10, 0));
        SortedList<Device> sorted = new SortedList<>(source,
                Comparator.comparingInt(Device::state).thenComparing(Device::id));
        Fixture f = new Fixture(Device::id);
        f.property.set(sorted);
        f.model.selectIndices(7, 2);
        source.set(2, new Device(2, 1));
        f.assertSelected(9, 6, 9);
        source.set(7, new Device(7, -1));
        f.assertSelected(9, 0, 9);
    }

    @Test
    public void onlyTheKeyCounts() {
        Fixture f = new Fixture(device -> null, 5);
        f.property.get().set(5, f.property.get().get(5));
        f.assertSelected(-1);
        f.model.select(5);
        f.property.set(FXCollections.observableArrayList(devices(10, 0)));
        f.assertSelected(-1);
    }

    @Test
    public void nothingIsSelectedInPlaceOfARemovedItem() {
        Fixture f = new Fixture(Device::id, 5);
        f.property.get().remove(5);
        f.assertSelected(-1);
        f.model.select(3);
        f.property.get().clear();
        f.assertSelected(-1);
        f.property.get().setAll(devices(10, 0));
        f.assertSelected(-1);
        f.model.select(3);
        f.property.set(null);
        assertEquals(List.of(), f.model.getSelectedIndices());
        assertEquals(-1, f.model.getSelectedIndex());
        assertNull(f.model.getSelectedItem());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    public void aListenerCanChooseAnotherSelectionInANewList(boolean swap) {
        Fixture f = new Fixture(Device::id, 5);
        f.model.getSelectedIndices().addListener((ListChangeListener<Integer>) change -> {
            if (f.model.getSelectedIndices().isEmpty()) {
                f.model.select(0);
            }
        });
        List<Device> others = List.of(new Device(20, 0), new Device(21, 0));
        if (swap) {
            f.property.set(FXCollections.observableArrayList(others));
        } else {
            f.property.get().setAll(others);
        }
        f.assertSelected(0, 0);
    }

    // ==================== Listeners of the selected lists ====================

    @ParameterizedTest
    @EnumSource(SelectionMode.class)
    public void aListenerOfTheIndicesReadsTheNewItems(SelectionMode mode) {
        Fixture f = new Fixture(null, 7);
        f.model.setSelectionMode(mode);
        List<String> expected = new ArrayList<>();
        List<String> read = new ArrayList<>();
        f.model.getSelectedIndices().addListener((ListChangeListener<Integer>) change -> {
            expected.add("indices " + f.itemsAt(f.model.getSelectedIndices()));
            read.add("indices " + f.model.getSelectedItems());
        });
        f.model.getSelectedItems().addListener((ListChangeListener<Device>) change -> {
            expected.add("items " + f.itemsAt(f.model.getSelectedIndices()));
            read.add("items " + f.model.getSelectedItems());
        });
        List<Runnable> steps = List.of(
                () -> f.model.select(2),
                () -> f.model.clearAndSelect(0),
                () -> f.model.select(4),
                () -> f.model.clearSelection(4),
                () -> f.model.clearAndSelect(6),
                () -> f.property.get().remove(6),
                () -> f.model.clearAndSelect(1),
                () -> f.property.get().add(0, new Device(20, 0)),
                f.model::clearSelection);
        for (Runnable step : steps) {
            step.run();
            assertEquals(expected, read);
            // One notification each, the indices first.
            assertEquals(List.of("indices", "items"), read.stream().map(line -> line.split(" ")[0]).toList());
            expected.clear();
            read.clear();
        }
    }

    @Test
    public void aListenerOfTheIndicesCanClearTheSelection() {
        Fixture f = new Fixture(null);
        AtomicInteger changes = new AtomicInteger();
        f.model.getSelectedItems().addListener((ListChangeListener<Device>) change -> changes.incrementAndGet());
        f.model.getSelectedIndices().addListener((ListChangeListener<Integer>) change -> {
            if (f.model.isSelected(2)) {
                f.model.clearSelection();
            }
        });
        f.model.clearAndSelect(2);
        f.assertSelected(-1);
        assertEquals(0, changes.get());
        f.model.clearAndSelect(3);
        f.assertSelected(3, 3);
        assertEquals(1, changes.get());
    }

    // ==================== Items bound to a list property ====================

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    public void aChangeInsideOfABoundListPropertyMovesTheSelectionOnce(boolean keyed) {
        ListProperty<Device> rows = new SimpleListProperty<>(FXCollections.observableArrayList(devices(6, 0)));
        Fixture f = new Fixture(keyed ? Device::id : null);
        f.property.bind(rows);
        f.model.selectIndices(3, 1);
        rows.add(0, new Device(20, 0));
        f.assertSelected(2, 2, 4);
        rows.remove(0);
        f.assertSelected(1, 1, 3);
        rows.add(new Device(21, 0));
        f.assertSelected(1, 1, 3);
        rows.get().sort(Comparator.comparing(Device::id).reversed());
        f.assertSelected(5, 3, 5);
        rows.set(FXCollections.observableArrayList(devices(6, 0)));
        if (keyed) {
            f.assertSelected(1, 1, 3);
        } else {
            f.assertSelected(1, 1);
        }
        rows.add(0, new Device(22, 0));
        assertEquals(2, f.model.getSelectedIndex());
    }

    // ==================== Items changed by a listener ====================

    /** A model that follows rows only, and one that recognizes items. */
    private static final List<Function<Device, Object>> KEYS = Arrays.asList(null, Device::id);

    private enum Reorder {
        SET_ALL, NEW_LIST, SORT;

        /** Puts an item last, unless it is there already. */
        private void toEnd(ObjectProperty<ObservableList<Device>> property, Device item) {
            ObservableList<Device> items = property.get();
            if (item == null || items.indexOf(item) == items.size() - 1) {
                return;
            }
            List<Device> order = new ArrayList<>(items);
            order.remove(item);
            order.add(item);
            apply(property, order);
        }

        private void apply(ObjectProperty<ObservableList<Device>> property, List<Device> order) {
            switch (this) {
                case SET_ALL -> property.get().setAll(order);
                case NEW_LIST -> property.set(FXCollections.observableArrayList(order));
                case SORT -> property.get().sort(Comparator.comparingInt(order::indexOf));
                default -> throw new AssertionError(this);
            }
        }
    }

    @ParameterizedTest
    @EnumSource(Reorder.class)
    public void aListenerOfTheLeadCanMoveTheSelectedItem(Reorder reorder) {
        for (Function<Device, Object> key : KEYS) {
            for (int[] before : List.of(new int[0], new int[] {5}, new int[] {5, 7})) {
                Fixture f = new Fixture(key, before);
                f.model.selectedItemProperty().addListener((observable, old, item) -> reorder.toEnd(f.property, item));
                f.model.clearAndSelect(2);
                f.assertSelected(9, 9);
                assertEquals(new Device(2, 0), f.model.getSelectedItem());
            }
        }
    }

    @ParameterizedTest
    @EnumSource(Reorder.class)
    public void aListenerOfTheLeadIndexCanMoveTheSelectedItem(Reorder reorder) {
        for (Function<Device, Object> key : KEYS) {
            Fixture f = new Fixture(key, 5);
            f.model.selectedIndexProperty().addListener((observable, old, index) -> {
                // Changing the selection mode clears the selection first.
                if (index.intValue() >= 0) {
                    reorder.toEnd(f.property, f.property.get().get(index.intValue()));
                }
            });
            f.model.clearAndSelect(2);
            f.assertSelected(9, 9);
            assertEquals(new Device(2, 0), f.model.getSelectedItem());
            f.model.setSelectionMode(SelectionMode.SINGLE);
            f.model.select(3);
            f.assertSelected(9, 9);
            assertEquals(new Device(4, 0), f.model.getSelectedItem());
        }
    }

    @ParameterizedTest
    @EnumSource(Reorder.class)
    public void aListenerOfTheLeadIndexCanMoveOneOfSeveralAddedItems(Reorder reorder) {
        for (Function<Device, Object> key : KEYS) {
            // Without a key a replaced row drops out, except for the lead.
            boolean keepsAll = key != null || reorder == Reorder.SORT;
            Fixture some = new Fixture(key);
            some.model.selectedIndexProperty().addListener((observable, old, index) ->
                    reorder.toEnd(some.property, some.property.get().get(index.intValue())));
            some.model.selectIndices(2, 4);
            if (keepsAll) {
                some.assertSelected(9, 2, 9);
            } else {
                some.assertSelected(9, 9);
            }
            assertEquals(new Device(4, 0), some.model.getSelectedItem());

            Fixture all = new Fixture(key);
            all.model.selectedIndexProperty().addListener((observable, old, index) -> {
                if (index.intValue() == 9) {
                    reorder.apply(all.property, reversed(all.property.get()));
                }
            });
            all.model.selectAll();
            assertEquals(keepsAll ? 10 : 1, all.model.getSelectedIndices().size());
            assertEquals(0, all.model.getSelectedIndex());
            assertEquals(new Device(9, 0), all.model.getSelectedItem());
        }
    }

    @ParameterizedTest
    @EnumSource(Reorder.class)
    public void aListenerCanMoveTheItemFoundInANewList(Reorder reorder) {
        for (Function<Device, Object> key : KEYS) {
            Fixture f = new Fixture(key, 5);
            f.model.selectedIndexProperty().addListener((observable, old, index) ->
                    reorder.toEnd(f.property, f.property.get().get(index.intValue())));
            f.property.set(FXCollections.observableArrayList(reversed(devices(10, 0))));
            f.assertSelected(9, 9);
            assertEquals(new Device(5, 0), f.model.getSelectedItem());
        }
        Fixture f = new Fixture(Device::id, 5);
        f.model.selectedItemProperty().addListener((observable, old, item) -> reorder.toEnd(f.property, item));
        f.property.set(FXCollections.observableArrayList(devices(10, 1)));
        f.assertSelected(9, 9);
        assertEquals(new Device(5, 1), f.model.getSelectedItem());
    }

    @Test
    public void aListenerOfTheLeadIndexCanAddTheItemThatIsSelected() {
        for (Function<Device, Object> key : KEYS) {
            for (SelectionMode mode : SelectionMode.values()) {
                Fixture f = new Fixture(key);
                f.model.setSelectionMode(mode);
                f.model.select(5);
                Device absent = new Device(20, 0);
                f.model.selectedIndexProperty().addListener((observable, old, index) -> {
                    if (index.intValue() < 0) {
                        f.property.set(FXCollections.observableArrayList(devices(21, 0)));
                    }
                });
                f.model.select(absent);
                assertEquals(20, f.model.getSelectedIndex());
                assertEquals(absent, f.model.getSelectedItem());
                assertTrue(f.model.isSelected(20));
            }
        }
    }

    @Test
    public void anItemSelectedBeforeItIsAddedJoinsTheSelectedRows() {
        for (Function<Device, Object> key : KEYS) {
            for (boolean byListener : new boolean[] {false, true}) {
                for (int at : new int[] {0, 4, 10}) {
                    Fixture f = new Fixture(key, 3, 5);
                    Device absent = new Device(20, 0);
                    if (byListener) {
                        f.model.selectedIndexProperty().addListener((observable, old, index) -> {
                            if (index.intValue() < 0) {
                                f.property.get().add(at, absent);
                            }
                        });
                    }
                    f.model.select(absent);
                    if (!byListener) {
                        assertEquals(List.of(3, 5), f.model.getSelectedIndices());
                        f.property.get().add(at, absent);
                    }
                    switch (at) {
                        case 0 -> f.assertSelected(0, 0, 4, 6);
                        case 4 -> f.assertSelected(4, 3, 4, 6);
                        default -> f.assertSelected(10, 3, 5, 10);
                    }
                }
            }
        }
    }

    @Test
    public void aChangeInAListenerDropsAnItemThatItDoesNotAdd() {
        for (Function<Device, Object> key : KEYS) {
            for (SelectionMode mode : SelectionMode.values()) {
                Fixture f = new Fixture(key);
                f.model.setSelectionMode(mode);
                f.model.select(5);
                Device absent = new Device(20, 0);
                f.model.selectedIndexProperty().addListener((observable, old, index) -> {
                    if (index.intValue() < 0) {
                        f.property.get().add(new Device(19, 0));
                    }
                });
                f.model.select(absent);
                int lead = mode == SelectionMode.SINGLE ? -1 : 5;
                Integer[] rows = mode == SelectionMode.SINGLE ? new Integer[0] : new Integer[] {5};
                f.assertSelected(lead, rows);
                f.property.get().add(absent);
                f.assertSelected(lead, rows);
            }
        }
    }

    @Test
    public void aNewListReplacesAnEqualSelectedItem() {
        for (Function<Device, Object> key : KEYS) {
            Fixture f = new Fixture(key, 5);
            f.property.set(FXCollections.observableArrayList(devices(10, 0)));
            f.assertSelected(5, 5);
            assertSame(f.property.get().get(5), f.model.getSelectedItems().get(0));
        }
    }

    @ParameterizedTest
    @EnumSource(Reorder.class)
    public void aRangeStaysSelectedWhenAListenerMovesItsLead(Reorder reorder) {
        Fixture f = new Fixture(Device::id, 7);
        f.model.selectedItemProperty().addListener((observable, old, item) -> reorder.toEnd(f.property, item));
        f.model.clearAndSelectRange(2, 5);
        f.assertSelected(9, 2, 3, 9);
        assertEquals(new Device(4, 0), f.model.getSelectedItem());
    }

    @ParameterizedTest
    @EnumSource(Reorder.class)
    public void aRangeStaysSelectedWhenAListenerMovesAnotherOfItsItems(Reorder reorder) {
        Fixture f = new Fixture(Device::id, 7);
        f.model.selectedItemProperty().addListener((observable, old, item) -> {
            if (item.id() == 2) {
                reorder.toEnd(f.property, new Device(4, 0));
            }
        });
        f.model.clearAndSelectRange(4, 1);
        f.assertSelected(2, 2, 3, 9);
        assertEquals(new Device(4, 0), f.model.getSelectedItems().get(2));
    }

    @ParameterizedTest
    @EnumSource(Reorder.class)
    public void aListenerThatMovesItemsDoesNotBringAClearedSelectionBack(Reorder reorder) {
        for (Function<Device, Object> key : KEYS) {
            for (boolean byIndex : new boolean[] {false, true}) {
                Fixture f = new Fixture(key, 5);
                Runnable reverse = () -> {
                    if (f.model.getSelectedIndex() < 0) {
                        reorder.apply(f.property, reversed(f.property.get()));
                    }
                };
                if (byIndex) {
                    f.model.selectedIndexProperty().addListener(observable -> reverse.run());
                } else {
                    f.model.selectedItemProperty().addListener(observable -> reverse.run());
                }
                f.model.clearSelection();
                f.assertSelected(-1);
            }
        }
    }

    @ParameterizedTest
    @EnumSource(Reorder.class)
    public void aSelectionRefusedByOneListenerIsNotFollowedForAnother(Reorder reorder) {
        Fixture f = new Fixture(Device::id, 5);
        f.model.selectedItemProperty().addListener((observable, old, item) -> {
            if (item.id() == 2) {
                f.model.select(5);
            }
        });
        f.model.selectedItemProperty().addListener((observable, old, item) ->
                reorder.toEnd(f.property, f.model.getSelectedItem()));
        f.model.clearAndSelect(2);
        f.assertSelected(9, 9);
        assertEquals(new Device(5, 0), f.model.getSelectedItem());
    }

    @ParameterizedTest
    @EnumSource(Reorder.class)
    public void aRangeRefusedByOneListenerIsNotFollowedForAnother(Reorder reorder) {
        Fixture f = new Fixture(Device::id, 5);
        f.model.selectedItemProperty().addListener((observable, old, item) -> {
            if (item.id() == 2) {
                f.model.select(5);
            }
        });
        f.model.selectedItemProperty().addListener((observable, old, item) ->
                reorder.toEnd(f.property, f.model.getSelectedItem()));
        // The row that stays selected belongs to the refused range as well.
        f.model.clearAndSelectRange(5, 1);
        f.assertSelected(9, 9);
        assertEquals(new Device(5, 0), f.model.getSelectedItem());
    }

    @ParameterizedTest
    @EnumSource(Reorder.class)
    public void aListenerCanMoveItemsWhileTheLeadIsDeselected(Reorder reorder) {
        for (Function<Device, Object> key : KEYS) {
            for (boolean byIndex : new boolean[] {false, true}) {
                Fixture f = new Fixture(key, 3, 5);
                Runnable move = () -> {
                    int lead = f.model.getSelectedIndex();
                    if (lead < 0) {
                        reorder.apply(f.property, reversed(f.property.get()));
                    } else {
                        reorder.toEnd(f.property, f.property.get().get(lead));
                    }
                };
                if (byIndex) {
                    f.model.selectedIndexProperty().addListener((observable, old, value) -> move.run());
                } else {
                    f.model.selectedItemProperty().addListener((observable, old, value) -> move.run());
                }
                f.model.clearSelection(5);
                f.assertSelected(9, 9);
                assertEquals(new Device(3, 0), f.model.getSelectedItem());
                f.model.clearSelection(9);
                f.assertSelected(-1);
            }
        }
    }
}
