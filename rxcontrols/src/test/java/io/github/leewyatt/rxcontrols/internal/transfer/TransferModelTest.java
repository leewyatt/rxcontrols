package io.github.leewyatt.rxcontrols.internal.transfer;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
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
        var catalog = members.catalog();
        var assignment = members.targetKeys();
        var update = members.updateProperty().get();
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
        var input = new ArrayList<>(directory);
        var keys = new ArrayList<>(List.of(2, 1));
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
        var model = new TransferModel<String, String>(this, Function.identity());
        model.load(List.of("id", "name", "email", "phone", "dept", "country"), List.of("email", "name", "dept"));
        List<List<String>> changes = new ArrayList<>();
        model.targetKeysProperty().addListener((o, old, keys) -> changes.add(keys));
        model.move(true, Set.of("country", "name", "phone"));
        model.move(true, Set.of("country"));
        model.move(false, Set.of("country", "id"));
        model.move(false, Set.of("country"));
        model.reorder(Set.of("phone"), true);
        assertEquals(List.of(List.of("email", "name", "dept", "phone", "country"),
                List.of("email", "name", "dept", "phone"), List.of("email", "name", "phone", "dept")), changes);
    }

    @Test
    void everySubsetMovesAsStableRunsInBothDirections() {
        List<String> start = List.of("email", "name", "phone", "city", "dept");
        var model = new TransferModel<String, String>(this, Function.identity());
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
                model.reorder(marked, up);
                var expected = moveRuns(start, marked, up);
                assertEquals(expected, model.targetKeys(), marked + " up=" + up);
                assertEquals(expected.equals(start) ? List.of() : List.of(expected), changes);
            }
        }
    }

    private List<String> moveRuns(List<String> start, Set<String> marked, boolean up) {
        var result = new ArrayList<>(start);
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
