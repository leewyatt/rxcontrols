package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXTableFilterActionEvent;
import javafx.application.Platform;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.SortedList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Sorting of {@link RXTableView} without a skin: the sort order, the comparator built
 * from it, the default comparator of a column, the default sort policy (in place, or
 * left to a bound {@link SortedList}), going back after a failed sort, and the filter
 * action event type.
 */
public class RXTableViewSortTest {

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

    // ==================== Defaults ====================

    @Test
    public void defaults() throws Exception {
        onFx(() -> {
            RXTableView<String[]> table = new RXTableView<>();
            assertTrue(table.getSortOrder().isEmpty());
            assertNull(table.getComparator());
            assertNotNull(table.getSortPolicy());
            assertNull(table.getOnFilterAction());
            RXTableColumn<String[], String> column = new RXTableColumn<>();
            assertTrue(column.isSortable());
            assertTrue(column.isResizable());
            assertEquals(RXTableColumn.SortType.ASCENDING, column.getSortType());
            assertNotNull(column.getComparator());
            assertFalse(column.isFilterButtonVisible());
            assertFalse(column.isFiltered());
            assertEquals("RX_TABLE_FILTER_ACTION", RXTableFilterActionEvent.FILTER_ACTION.getName());
        });
    }

    @Test
    public void theDefaultComparatorFollowsTheDefaultLocale() {
        Locale previous = Locale.getDefault();
        try {
            Comparator<String> comparator = new RXTableColumn<String[], String>().getComparator();
            Locale.setDefault(Locale.forLanguageTag("sv-SE"));
            assertTrue(comparator.compare("z", "ä") < 0, "Swedish sorts ä after z");
            Locale.setDefault(Locale.GERMAN);
            assertTrue(comparator.compare("z", "ä") > 0, "German sorts ä with a");
        } finally {
            Locale.setDefault(previous);
        }
    }

    @Test
    public void theDefaultComparatorPutsNullFirstAndKeepsNaturalOrder() throws Exception {
        onFx(() -> {
            Comparator<Object> order = new RXTableColumn<String[], Object>().getComparator();
            List<Object> numbers = new ArrayList<>(Arrays.asList(10, null, 9, 100));
            numbers.sort(order);
            assertEquals(Arrays.asList(null, 9, 10, 100), numbers);
            List<Object> words = new ArrayList<>(List.of("beta", "Alpha", "alpha", "Beta"));
            words.sort(order);
            assertEquals("alpha", ((String) words.get(0)).toLowerCase(), "letters before case");
            assertEquals("beta", ((String) words.get(3)).toLowerCase());
            assertTrue(order.compare(10, "9") < 0, "values of different classes compare by their text");
        });
    }

    // ==================== Sort order ====================

    @Test
    public void theSortOrderSortsTheItemsInPlace() throws Exception {
        onFx(() -> {
            RXTableView<String[]> table = table("b2", "a3", "b1", "a1");
            RXTableColumn<String[], ?> letter = table.getColumns().get(0);
            RXTableColumn<String[], ?> digit = table.getColumns().get(1);
            ObservableList<String[]> items = table.getItems();
            table.getSortOrder().add(letter);
            assertEquals(List.of("a3", "a1", "b2", "b1"), names(items), "a stable sort by the letter");
            table.getSortOrder().add(digit);
            assertEquals(List.of("a1", "a3", "b1", "b2"), names(items));
            assertNotNull(table.getComparator());
            digit.setSortType(RXTableColumn.SortType.DESCENDING);
            assertEquals(List.of("a3", "a1", "b2", "b1"), names(items), "a sort type change sorts again");
            letter.setSortable(false);
            assertEquals(List.of("a3", "b2", "a1", "b1"), names(items), "an unsortable column is skipped");
            letter.setSortable(true);
            ((RXTableColumn<String[], String>) cast(letter)).setComparator(Comparator.reverseOrder());
            assertEquals(List.of("b2", "b1", "a3", "a1"), names(items), "a comparator change sorts again");
            table.getSortOrder().clear();
            assertNull(table.getComparator());
            assertEquals(List.of("b2", "b1", "a3", "a1"), names(items), "clearing keeps the current order");
        });
    }

    @Test
    public void changesToColumnsOutsideTheSortOrderDoNotSort() throws Exception {
        onFx(() -> {
            RXTableView<String[]> table = table("b2", "a3");
            AtomicInteger sorts = new AtomicInteger();
            table.setSortPolicy(t -> {
                sorts.incrementAndGet();
                return true;
            });
            sorts.set(0);
            RXTableColumn<String[], ?> letter = table.getColumns().get(0);
            letter.setSortType(RXTableColumn.SortType.DESCENDING);
            letter.setSortType(RXTableColumn.SortType.ASCENDING);
            letter.setSortable(false);
            assertEquals(0, sorts.get());
            table.getSortOrder().add(letter);
            assertEquals(1, sorts.get());
            letter.setSortable(true);
            letter.setSortType(RXTableColumn.SortType.DESCENDING);
            letter.setSortType(RXTableColumn.SortType.ASCENDING);
            assertEquals(4, sorts.get(), "every change of a sort column is heard");
        });
    }

    @Test
    public void sortAgainAfterTheItemsChange() throws Exception {
        onFx(() -> {
            RXTableView<String[]> table = table("b2", "a3");
            table.getSortOrder().add(table.getColumns().get(0));
            table.getItems().add(0, new String[] {"c", "0"});
            assertEquals(List.of("c0", "a3", "b2"), names(table.getItems()), "adding items does not sort");
            table.sort();
            assertEquals(List.of("a3", "b2", "c0"), names(table.getItems()));
        });
    }

    @Test
    public void aRemovedColumnLeavesTheSortOrder() throws Exception {
        onFx(() -> {
            RXTableView<String[]> table = table("b2", "a3");
            RXTableColumn<String[], String> group = new RXTableColumn<>("Group");
            RXTableColumn<String[], ?> letter = table.getColumns().remove(0);
            group.getColumns().add(letter);
            table.getColumns().add(group);
            RXTableColumn<String[], ?> digit = table.getColumns().get(0);
            table.getSortOrder().setAll(List.of(letter, digit));
            group.getColumns().clear();
            assertEquals(List.of(digit), table.getSortOrder(), "a nested column");
            table.getColumns().remove(digit);
            assertTrue(table.getSortOrder().isEmpty(), "a root column");
            table.getColumns().add(digit);
            table.getSortOrder().add(digit);
            table.getColumns().setAll(List.of(digit, group));
            assertEquals(List.of(digit), table.getSortOrder(), "a column moved in the list stays");
        });
    }

    @Test
    public void aNewListClearsTheSortOrderUnlessItIsSorted() throws Exception {
        onFx(() -> {
            RXTableView<String[]> table = table("b2", "a3");
            table.getSortOrder().add(table.getColumns().get(0));
            table.setItems(rows("b1", "a1"));
            assertTrue(table.getSortOrder().isEmpty());
            assertEquals(List.of("b1", "a1"), names(table.getItems()));
            table.getSortOrder().add(table.getColumns().get(0));
            SortedList<String[]> sorted = new SortedList<>(rows("b1", "a1"));
            sorted.comparatorProperty().bind(table.comparatorProperty());
            table.setItems(sorted);
            assertEquals(1, table.getSortOrder().size());
            assertEquals(List.of("a1", "b1"), names(table.getItems()));
        });
    }

    // ==================== Sort policy ====================

    @Test
    public void aBoundSortedListSortsItself() throws Exception {
        onFx(() -> {
            ObservableList<String[]> source = rows("b2", "a3", "b1");
            SortedList<String[]> sorted = new SortedList<>(source);
            RXTableView<String[]> table = table(sorted);
            sorted.comparatorProperty().bind(table.comparatorProperty());
            RXTableColumn<String[], ?> digit = table.getColumns().get(1);
            table.getSortOrder().add(digit);
            assertEquals(List.of(digit), table.getSortOrder());
            assertEquals(List.of("b1", "b2", "a3"), names(table.getItems()));
            assertEquals(List.of("b2", "a3", "b1"), names(source), "the source keeps its order");
            digit.setSortType(RXTableColumn.SortType.DESCENDING);
            assertEquals(List.of("a3", "b2", "b1"), names(table.getItems()));
        });
    }

    @Test
    public void anUnboundSortedListPutsTheSortOrderBack() throws Exception {
        onFx(() -> {
            SortedList<String[]> sorted = new SortedList<>(rows("b2", "a3"));
            RXTableView<String[]> table = table(sorted);
            table.getSortOrder().add(table.getColumns().get(0));
            assertTrue(table.getSortOrder().isEmpty());
            assertNull(table.getComparator());
        });
    }

    @Test
    public void aFailedSortGoesBackToTheLastSortThatWorked() throws Exception {
        onFx(() -> {
            RXTableView<String[]> table = table("b2", "a3");
            RXTableColumn<String[], ?> letter = table.getColumns().get(0);
            RXTableColumn<String[], ?> digit = table.getColumns().get(1);
            table.getSortOrder().add(letter);
            Comparator<String[]> working = table.getComparator();
            AtomicReference<Boolean> answer = new AtomicReference<>(false);
            table.setSortPolicy(t -> answer.get());
            assertEquals(List.of(letter), table.getSortOrder());
            assertSame(working, table.getComparator(), "changing the policy sorts, and that failed");
            table.getSortOrder().setAll(List.of(digit));
            assertEquals(List.of(letter), table.getSortOrder());
            letter.setSortType(RXTableColumn.SortType.DESCENDING);
            assertEquals(RXTableColumn.SortType.ASCENDING, letter.getSortType());
            answer.set(null);
            letter.setSortType(RXTableColumn.SortType.DESCENDING);
            assertEquals(RXTableColumn.SortType.ASCENDING, letter.getSortType(), "null counts as failed");
            answer.set(true);
            table.getSortOrder().add(digit);
            assertEquals(List.of(letter, digit), table.getSortOrder());
        });
    }

    @Test
    public void aNullPolicyOnlyBuildsTheComparator() throws Exception {
        onFx(() -> {
            RXTableView<String[]> table = table("b2", "a3");
            table.setSortPolicy(null);
            table.getSortOrder().add(table.getColumns().get(0));
            assertNotNull(table.getComparator());
            assertEquals(List.of("b2", "a3"), names(table.getItems()));
        });
    }

    @Test
    public void anUnmodifiableListFailsTheDefaultPolicy() throws Exception {
        onFx(() -> {
            RXTableView<String[]> table = table(FXCollections.unmodifiableObservableList(rows("b2", "a3")));
            table.getSortOrder().add(table.getColumns().get(0));
            assertTrue(table.getSortOrder().isEmpty());
            assertEquals(List.of("b2", "a3"), names(table.getItems()));
        });
    }

    // ==================== Helpers ====================

    private static RXTableView<String[]> table(String... names) {
        return table(rows(names));
    }

    private static RXTableView<String[]> table(ObservableList<String[]> items) {
        RXTableView<String[]> table = new RXTableView<>(items);
        for (int c = 0; c < 2; c++) {
            int part = c;
            RXTableColumn<String[], String> column = new RXTableColumn<>(c == 0 ? "Letter" : "Digit");
            column.setCellValueFactory(features -> new SimpleObjectProperty<>(features.getValue()[part]));
            table.getColumns().add(column);
        }
        return table;
    }

    private static ObservableList<String[]> rows(String... names) {
        ObservableList<String[]> rows = FXCollections.observableArrayList();
        for (String name : names) {
            rows.add(new String[] {name.substring(0, 1), name.substring(1)});
        }
        return rows;
    }

    private static List<String> names(List<String[]> rows) {
        List<String> names = new ArrayList<>();
        for (String[] row : rows) {
            names.add(row[0] + row[1]);
        }
        return names;
    }

    @SuppressWarnings("unchecked")
    private static <T> T cast(Object value) {
        return (T) value;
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
}
