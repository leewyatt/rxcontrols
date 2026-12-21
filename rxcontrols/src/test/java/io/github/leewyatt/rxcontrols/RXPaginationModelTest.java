package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXPaginationModel.Snapshot;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests {@link RXPaginationModel} on its own: the derived page count, clamping, the page that a
 * new page size moves to, what listeners see while one change updates several properties, the
 * snapshot, and bindings. The model is plain JavaFX properties, so no toolkit is needed.
 */
public class RXPaginationModelTest {

    private static RXPaginationModel model(int total, int pageSize, int page) {
        RXPaginationModel model = new RXPaginationModel();
        model.setPageSize(pageSize);
        model.setTotalItems(total);
        model.setCurrentPageIndex(page - 1);
        return model;
    }

    private static String state(RXPaginationModel model) {
        return "page " + (model.getCurrentPageIndex() + 1) + "/" + model.getPageCount()
                + " total " + model.getTotalItems() + " size " + model.getPageSize();
    }

    // ==================== Derived values ====================

    @Test
    public void aNewModelHasOneEmptyPage() {
        RXPaginationModel model = new RXPaginationModel();
        assertEquals("page 1/1 total 0 size 10", state(model));
        assertEquals(new Snapshot(0, 10, 1, 0), model.getSnapshot());
    }

    @Test
    public void thePageIndexIsClampedIntoThePageCount() {
        RXPaginationModel model = model(41, 20, 3);
        assertEquals(3, model.getPageCount());

        model.setCurrentPageIndex(99);
        assertEquals(2, model.getCurrentPageIndex());
        model.setCurrentPageIndex(-5);
        assertEquals(0, model.getCurrentPageIndex());

        model.setCurrentPageIndex(2);
        model.setTotalItems(40);
        assertEquals("page 2/2 total 40 size 20", state(model));
        model.setTotalItems(0);
        assertEquals("page 1/1 total 0 size 20", state(model));
        model.setTotalItems(500);
        assertEquals("page 1/25 total 500 size 20", state(model), "a growing total does not move the page");
    }

    @Test
    public void invalidValuesAreReplacedByTheDefaultAndRejected() {
        RXPaginationModel model = model(200, 20, 4);
        assertThrows(IllegalArgumentException.class, () -> model.setTotalItems(-1));
        assertEquals("page 1/1 total 0 size 20", state(model));
        assertEquals(new Snapshot(0, 20, 1, 0), model.getSnapshot());

        model.setTotalItems(200);
        assertThrows(IllegalArgumentException.class, () -> model.setPageSize(0));
        assertEquals(10, model.getPageSize());
        assertEquals(new Snapshot(200, 10, 20, 0), model.getSnapshot());
    }

    @Test
    public void previousAndNextStopAtTheEnds() {
        RXPaginationModel model = model(30, 10, 1);
        List<Number> changes = new ArrayList<>();
        model.currentPageIndexProperty().addListener(observable -> changes.add(model.getCurrentPageIndex()));

        model.previous();
        assertEquals(List.of(), changes, "previous on the first page changes nothing");
        model.next();
        model.next();
        model.next();
        assertEquals(List.of(1, 2), changes, "next on the last page changes nothing");
        model.previous();
        assertEquals(1, model.getCurrentPageIndex());
    }

    // ==================== Page size ====================

    @Test
    public void aNewPageSizeKeepsTheFirstVisibleItem() {
        int[][] cases = {{200, 20, 4, 5}, {200, 5, 13, 20}, {200, 10, 7, 50}, {200, 50, 2, 10},
                {41, 20, 3, 100}, {200, 20, 1, 5}};
        for (int[] c : cases) {
            RXPaginationModel model = model(c[0], c[1], c[2]);
            String before = state(model);
            int firstItem = model.getCurrentPageIndex() * model.getPageSize() + 1;
            model.setPageSize(c[3]);
            int from = model.getCurrentPageIndex() * model.getPageSize() + 1;
            int to = Math.min(model.getTotalItems(), from + model.getPageSize() - 1);
            assertTrue(from <= firstItem && firstItem <= to,
                    before + " -> size " + c[3] + ": item " + firstItem + " not in " + from + "-" + to);
        }
        RXPaginationModel model = model(200, 20, 4);
        model.setPageSize(5);
        assertEquals("page 13/40 total 200 size 5", state(model));
    }

    @Test
    public void largeNumbersDoNotOverflow() {
        RXPaginationModel model = model(Integer.MAX_VALUE, 1, 1);
        model.setCurrentPageIndex(Integer.MAX_VALUE - 1);
        assertEquals(Integer.MAX_VALUE, model.getPageCount());
        model.setPageSize(2);
        assertEquals(1_073_741_824, model.getPageCount());
        assertEquals(1_073_741_823, model.getCurrentPageIndex());
        model.setPageSize(Integer.MAX_VALUE);
        assertEquals(1, model.getPageCount());
        assertEquals(0, model.getCurrentPageIndex());
    }

    // ==================== Listeners and snapshot ====================

    @Test
    public void everyListenerSeesAPageIndexInsideThePageCount() {
        RXPaginationModel model = model(200, 20, 4);
        List<String> seen = new ArrayList<>();
        boolean[] outOfRange = new boolean[1];
        Runnable check = () -> outOfRange[0] |= model.getCurrentPageIndex() < 0
                || model.getCurrentPageIndex() >= model.getPageCount();
        model.pageCountProperty().addListener(observable -> {
            check.run();
            seen.add("pageCount " + state(model));
        });
        model.currentPageIndexProperty().addListener(observable -> {
            check.run();
            seen.add("currentPageIndex " + state(model));
        });
        model.pageSizeProperty().addListener(observable -> {
            check.run();
            seen.add("pageSize " + state(model));
        });

        // The count grows: it is written first, so its listener sees the old page.
        model.setPageSize(5);
        assertEquals(List.of(
                "pageCount page 4/40 total 200 size 5",
                "currentPageIndex page 13/40 total 200 size 5",
                "pageSize page 13/40 total 200 size 5"), seen);
        seen.clear();

        // The count shrinks: the page is written first, so its listener sees the old count.
        model.setPageSize(50);
        assertEquals(List.of(
                "currentPageIndex page 2/40 total 200 size 50",
                "pageCount page 2/4 total 200 size 50",
                "pageSize page 2/4 total 200 size 50"), seen);

        model.setCurrentPageIndex(3);
        model.setTotalItems(120);
        assertEquals("page 3/3 total 120 size 50", state(model));
        assertFalse(outOfRange[0]);
    }

    @Test
    public void aPageCountListenerThatFollowsTheLastPageKeepsIt() {
        RXPaginationModel model = model(10, 10, 1);
        List<Snapshot> snapshots = new ArrayList<>();
        model.snapshotProperty().addListener(observable -> snapshots.add(model.getSnapshot()));
        // A log view that follows the newest entries.
        model.pageCountProperty().addListener(observable -> model.setCurrentPageIndex(model.getPageCount() - 1));

        model.setTotalItems(11);
        assertEquals("page 2/2 total 11 size 10", state(model));
        assertEquals(List.of(new Snapshot(11, 10, 2, 1)), snapshots);

        // A smaller page size would keep the first item of page 1 in view; the listener's
        // page wins.
        RXPaginationModel paged = model(100, 10, 1);
        paged.pageCountProperty().addListener(observable -> paged.setCurrentPageIndex(paged.getPageCount() - 1));
        paged.setPageSize(5);
        assertEquals("page 20/20 total 100 size 5", state(paged));
    }

    @Test
    public void theSnapshotChangesOnceWithFinalValues() {
        RXPaginationModel model = model(200, 20, 4);
        List<Snapshot> snapshots = new ArrayList<>();
        model.snapshotProperty().addListener(observable -> snapshots.add(model.getSnapshot()));

        model.setPageSize(5);
        assertEquals(List.of(new Snapshot(200, 5, 40, 12)), snapshots);
        snapshots.clear();

        model.setPageSize(50);
        assertEquals(List.of(new Snapshot(200, 50, 4, 1)), snapshots);
        snapshots.clear();

        model.setTotalItems(10);
        assertEquals(List.of(new Snapshot(10, 50, 1, 0)), snapshots);
        snapshots.clear();

        model.setCurrentPageIndex(7);
        model.previous();
        assertEquals(List.of(), snapshots, "clamping back onto the same page changes nothing");
    }

    @Test
    public void aSnapshotListenerSeesTheSameValuesAsTheProperties() {
        RXPaginationModel model = model(200, 20, 4);
        List<String> seen = new ArrayList<>();
        model.snapshotProperty().addListener(observable -> {
            Snapshot snapshot = model.getSnapshot();
            seen.add(snapshot.currentPageIndex() + "/" + snapshot.pageCount() + " = "
                    + model.getCurrentPageIndex() + "/" + model.getPageCount());
        });
        model.setPageSize(5);
        model.setPageSize(50);
        model.setTotalItems(60);
        assertEquals(List.of("12/40 = 12/40", "1/4 = 1/4", "1/2 = 1/2"), seen);
    }

    @Test
    public void listenersThatCompareTheRequestLoadOncePerPageSizeChange() {
        RXPaginationModel model = model(200, 20, 4);
        List<String> naive = new ArrayList<>();
        model.currentPageIndexProperty().addListener(observable -> naive.add(request(model)));
        model.pageSizeProperty().addListener(observable -> naive.add(request(model)));
        List<String> viaSnapshot = new ArrayList<>();
        model.snapshotProperty().addListener((observable, was, is) -> {
            if (was.currentPageIndex() != is.currentPageIndex() || was.pageSize() != is.pageSize()) {
                viaSnapshot.add(request(model));
            }
        });

        model.setPageSize(5);
        assertEquals(List.of("p13/size5", "p13/size5"), naive);
        assertEquals(List.of("p13/size5"), viaSnapshot);
    }

    private static String request(RXPaginationModel model) {
        return "p" + (model.getCurrentPageIndex() + 1) + "/size" + model.getPageSize();
    }

    // ==================== Bindings ====================

    @Test
    public void thePageIndexSupportsOnlyBidirectionalBinding() {
        RXPaginationModel model = model(200, 10, 3);
        assertThrows(UnsupportedOperationException.class,
                () -> model.currentPageIndexProperty().bind(new SimpleIntegerProperty(5)));
        assertFalse(model.currentPageIndexProperty().isBound());

        IntegerProperty outside = new SimpleIntegerProperty();
        outside.bindBidirectional(model.currentPageIndexProperty());
        model.next();
        assertEquals(3, outside.get());
        outside.set(99);
        assertEquals(19, model.getCurrentPageIndex(), "clamped into the page count");
        assertEquals(99, outside.get(), "the other side keeps what it wrote");
    }

    @Test
    public void theTotalCanBeBoundToAListSize() {
        RXPaginationModel model = model(200, 10, 3);
        IntegerProperty listSize = new SimpleIntegerProperty(200);
        model.totalItemsProperty().bind(listSize);
        listSize.set(15);
        assertEquals("page 2/2 total 15 size 10", state(model));

        listSize.set(-3);
        assertEquals(new Snapshot(0, 10, 1, 0), model.getSnapshot(), "a bound negative total counts as 0");
    }

    @Test
    public void aPageSizeBoundBelowOneCountsAsTen() {
        RXPaginationModel model = model(200, 20, 4);
        IntegerProperty size = new SimpleIntegerProperty(20);
        model.pageSizeProperty().bind(size);
        size.set(0);
        assertEquals(new Snapshot(200, 10, 20, 6), model.getSnapshot());
    }
}
