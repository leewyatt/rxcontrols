package io.github.leewyatt.rxcontrols.internal.transfer;

import io.github.leewyatt.rxcontrols.internal.transfer.TransferModel.Order;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Exercises catalog replacement, immutable assignments and stable block moves without a scene. */
class TransferModelTest {

    private record Member(int id, String name) {
    }

    private final TransferModel<Member, Integer> members = new TransferModel<>(this, Member::id);
    private final List<Member> directory = List.of(new Member(1, "Alex"), new Member(2, "Alex"));

    @Test
    void invalidInputsLeaveBothSnapshotsIntact() {
        members.load(directory, List.of(2));
        Map<Integer, Member> catalog = members.catalog();
        List<Integer> assignment = members.targetKeys();
        TransferModel.Update update = members.updateProperty().get();
        assertThrows(NullPointerException.class, () -> members.load(null, List.of()));
        assertThrows(NullPointerException.class, () -> members.load(Arrays.asList(directory.get(0), null), List.of()));
        assertThrows(NullPointerException.class, () -> members.replaceTargetKeys(null));
        assertThrows(NullPointerException.class, () -> members.replaceTargetKeys(Arrays.asList(1, null)));
        assertThrows(IllegalArgumentException.class, () -> members.load(List.of(directory.get(0)), List.of(2)));
        assertThrows(IllegalArgumentException.class, () -> members.load(List.of(directory.get(0),
                new Member(1, "Other")), List.of()));
        assertThrows(IllegalArgumentException.class, () -> members.replaceTargetKeys(List.of(1, 1)));
        assertThrows(IllegalArgumentException.class, () -> members.replaceTargetKeys(List.of(3)));
        assertSame(catalog, members.catalog());
        assertSame(assignment, members.targetKeys());
        assertSame(update, members.updateProperty().get());
    }

    @Test
    void reloadPublishesOnlyNewOrdersAndNotifiesTheViewOfEveryReset() {
        List<List<Integer>> results = new ArrayList<>();
        List<TransferModel.Kind> commands = new ArrayList<>();
        members.targetKeysProperty().addListener((o, old, keys) -> results.add(keys));
        members.updateProperty().addListener((o, old, update) -> commands.add(update.kind()));
        List<Member> input = new ArrayList<>(directory);
        List<Integer> keys = new ArrayList<>(List.of(2, 1));
        members.load(input, keys);
        input.clear();
        keys.clear();
        assertEquals(directory, List.copyOf(members.catalog().values()));
        assertThrows(UnsupportedOperationException.class, () -> members.targetKeys().clear());
        members.load(List.of(directory.get(0), new Member(2, "Alexa")), members.targetKeys());
        assertEquals("Alexa", members.catalog().get(2).name());
        members.replaceTargetKeys(List.of(2, 1));
        members.load(List.of(new Member(3, "Lin")), List.of(3));
        assertEquals(List.of(List.of(2, 1), List.of(3)), results);
        assertEquals(List.of(TransferModel.Kind.LOAD, TransferModel.Kind.LOAD,
                TransferModel.Kind.REPLACE, TransferModel.Kind.LOAD), commands);
    }

    @Test
    void movesOnceInCatalogOrderAndIgnoresAlreadyAssignedKeys() {
        TransferModel<String, String> model = new TransferModel<>(this, Function.identity());
        model.load(List.of("id", "name", "email", "phone", "dept", "country"), List.of("email", "name", "dept"));
        List<List<String>> changes = new ArrayList<>();
        model.targetKeysProperty().addListener((o, old, keys) -> changes.add(keys));
        model.move(true, Set.of("country", "name", "phone"));
        model.move(true, Set.of("country"));
        model.move(false, Set.of("country", "id"));
        model.move(false, Set.of("country"));
        model.reorder(false, Set.of("phone"), Order.UP);
        assertEquals(List.of(List.of("email", "name", "dept", "phone", "country"),
                List.of("email", "name", "dept", "phone"), List.of("email", "name", "phone", "dept")), changes);
    }

    @Test
    void everySubsetMovesAsStableRunsInBothDirections() {
        List<String> start = List.of("email", "name", "phone", "city", "dept");
        TransferModel<String, String> model = new TransferModel<>(this, Function.identity());
        List<List<String>> changes = new ArrayList<>();
        model.targetKeysProperty().addListener((o, old, keys) -> changes.add(keys));
        for (int mask = 0; mask < (1 << start.size()); mask++) {
            Set<String> marked = new HashSet<>();
            for (int i = 0; i < start.size(); i++) {
                if ((mask & (1 << i)) != 0) {
                    marked.add(start.get(i));
                }
            }
            for (boolean up : List.of(true, false)) {
                model.load(start, start);
                changes.clear();
                model.reorder(false, marked, up ? Order.UP : Order.DOWN);
                List<String> expected = moveRuns(start, marked, up);
                assertEquals(expected, model.targetKeys(), marked + " up=" + up);
                assertEquals(expected.equals(start) ? List.of() : List.of(expected), changes);
            }
        }
    }

    @Test
    void sourceReorderPreservesAssignedSlotsAndReloadRestoresOriginalOrder() {
        List<String> items = List.of("a", "b", "c", "d", "e", "f");
        TransferModel<String, String> model = new TransferModel<>(this, Function.identity());
        model.load(items, List.of("d", "b"));
        List<String> original = model.targetKeys();
        model.reorder(true, Set.of("e", "a"), Order.BOTTOM);
        assertEquals(List.of("c", "b", "f", "d", "a", "e"), List.copyOf(model.catalog().keySet()));
        assertSame(original, model.targetKeys());
        model.reorder(true, Set.of("e", "a"), Order.UP);
        assertEquals(List.of("c", "b", "a", "d", "e", "f"), List.copyOf(model.catalog().keySet()));
        model.move(true, Set.of("e", "c"));
        assertEquals(List.of("d", "b", "c", "e"), model.targetKeys());
        model.move(false, Set.of("d", "b", "c", "e"));
        assertEquals(List.of("c", "b", "a", "d", "e", "f"), List.copyOf(model.catalog().keySet()));
        model.load(items, List.of());
        assertEquals(items, List.copyOf(model.catalog().keySet()));
    }

    @Test
    void topAndBottomAreStableForDisjointMarksAndDoNotRepublishAtBoundary() {
        TransferModel<String, String> model = new TransferModel<>(this, Function.identity());
        List<String> items = List.of("a", "b", "c", "d", "e");
        model.load(items, items);
        Set<String> marks = Set.of("d", "b");
        model.reorder(false, marks, Order.TOP);
        assertEquals(List.of("b", "d", "a", "c", "e"), model.targetKeys());
        TransferModel.Update update = model.updateProperty().get();
        model.reorder(false, marks, Order.TOP);
        assertSame(update, model.updateProperty().get());
        model.reorder(false, marks, Order.BOTTOM);
        assertEquals(List.of("a", "c", "e", "b", "d"), model.targetKeys());
    }

    private List<String> moveRuns(List<String> start, Set<String> marked, boolean up) {
        List<String> result = new ArrayList<>(start);
        if (!up) {
            Collections.reverse(result);
        }
        int i = 0;
        while (i < result.size()) {
            int first = i;
            i++;
            if (marked.contains(result.get(first))) {
                continue;
            }
            while (i < result.size() && marked.contains(result.get(i))) {
                i++;
            }
            Collections.rotate(result.subList(first, i), -1);
        }
        if (!up) {
            Collections.reverse(result);
        }
        return result;
    }
}
