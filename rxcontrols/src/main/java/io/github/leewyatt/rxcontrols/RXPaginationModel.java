package io.github.leewyatt.rxcontrols;

import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.value.ObservableValue;

/**
 * The paging state that a {@link RXPagination} shows: how many items there are, how many go
 * on a page, and which page is current. The model holds no nodes, so several bars can show the
 * same model, and a {@link RXPageLoader} or application code can use it without any bar.
 *
 * <p>{@code totalItems} and {@code pageSize} are written by the application, {@code pageCount}
 * is derived from them, and {@code currentPageIndex} is the zero-based current page. The model
 * keeps them consistent:</p>
 * <ul>
 *   <li>there is always at least one page, so an empty result has one empty page;</li>
 *   <li>{@code currentPageIndex} always lies in {@code [0, pageCount - 1]}: a value outside is
 *       clamped, and a total that shrinks moves it back onto the last page;</li>
 *   <li>a new page size keeps the first item of the current page in view: on page 4 with 20
 *       items a page (items 61 to 80), a page size of 5 moves to page 13 (items 61 to 65).</li>
 * </ul>
 *
 * <p>One change can update several properties. Every listener sees a page index inside the
 * page count, but the listener of one property may run before another property has its final
 * value. Code that reads several values together listens to {@link #snapshotProperty()
 * snapshot} instead, which changes once, after all values are final.</p>
 *
 * <p>Bars that show the same page share one model, set as each bar's
 * {@link RXPagination#modelProperty() model}. Binding the properties of two separate models to
 * each other does not keep them on the same page: each model clamps on its own.</p>
 */
public class RXPaginationModel {

    // ==================== Constants ====================

    private static final int DEFAULT_PAGE_SIZE = 10;

    // ==================== Snapshot type ====================

    /**
     * The four values of a model at one moment, consistent with each other.
     *
     * @param totalItems       the number of items, never negative
     * @param pageSize         the number of items per page, at least 1
     * @param pageCount        the number of pages, at least 1
     * @param currentPageIndex the zero-based current page, in {@code [0, pageCount - 1]}
     */
    public record Snapshot(int totalItems, int pageSize, int pageCount, int currentPageIndex) {
    }

    // ==================== Update state ====================

    /** The page size the current page index was computed for; keeps the first visible item. */
    private int pageSizeInEffect = DEFAULT_PAGE_SIZE;

    /** How many property updates are running; the snapshot is taken when the outermost one ends. */
    private int updateDepth;

    // ==================== Constructors ====================

    /**
     * Creates a model with no items, 10 items per page, on the first page.
     */
    public RXPaginationModel() {
    }

    // ==================== Total items ====================

    private final IntegerProperty totalItems = new SimpleIntegerProperty(this, "totalItems", 0) {
        @Override
        protected void invalidated() {
            beginUpdate();
            try {
                int value = get();
                if (!isBound() && value < 0) {
                    set(0);
                    throw new IllegalArgumentException("totalItems cannot be negative: " + value);
                }
                updatePages(pageSizeInEffect);
            } finally {
                endUpdate();
            }
        }
    };

    /**
     * The number of items in the whole result. The initial value is {@code 0}. Setting a
     * negative value sets {@code 0} and throws {@link IllegalArgumentException}; while the
     * property is bound to a negative value, the model counts it as {@code 0}.
     *
     * <p>A total that leaves the current page beyond the last page moves it onto the last
     * page.</p>
     *
     * @return the total items property
     */
    public final IntegerProperty totalItemsProperty() {
        return totalItems;
    }

    /**
     * Returns the number of items in the whole result.
     *
     * @return the total number of items
     */
    public final int getTotalItems() {
        return totalItems.get();
    }

    /**
     * Sets the number of items in the whole result.
     *
     * @param value the total number of items, not negative
     */
    public final void setTotalItems(int value) {
        totalItems.set(value);
    }

    // ==================== Page size ====================

    private final IntegerProperty pageSize = new SimpleIntegerProperty(this, "pageSize", DEFAULT_PAGE_SIZE) {
        @Override
        protected void invalidated() {
            beginUpdate();
            try {
                int value = get();
                if (!isBound() && value < 1) {
                    set(DEFAULT_PAGE_SIZE);
                    throw new IllegalArgumentException("pageSize must be at least 1: " + value);
                }
                int previous = pageSizeInEffect;
                pageSizeInEffect = value < 1 ? DEFAULT_PAGE_SIZE : value;
                updatePages(previous);
            } finally {
                endUpdate();
            }
        }
    };

    /**
     * The number of items on a page. The initial value is {@code 10}. Setting a value below
     * {@code 1} sets {@code 10} and throws {@link IllegalArgumentException}; while the property
     * is bound to a value below {@code 1}, the model counts it as {@code 10}.
     *
     * <p>A new page size moves to the page that holds the first item of the current page, so
     * that item stays in view.</p>
     *
     * @return the page size property
     */
    public final IntegerProperty pageSizeProperty() {
        return pageSize;
    }

    /**
     * Returns the number of items on a page.
     *
     * @return the page size
     */
    public final int getPageSize() {
        return pageSize.get();
    }

    /**
     * Sets the number of items on a page.
     *
     * @param value the page size, at least 1
     */
    public final void setPageSize(int value) {
        pageSize.set(value);
    }

    // ==================== Page count ====================

    private final ReadOnlyIntegerWrapper pageCount = new ReadOnlyIntegerWrapper(this, "pageCount", 1);

    /**
     * The number of pages: {@code totalItems} divided by {@code pageSize}, rounded up, and at
     * least {@code 1}.
     *
     * @return the read-only page count property
     */
    public final ReadOnlyIntegerProperty pageCountProperty() {
        return pageCount.getReadOnlyProperty();
    }

    /**
     * Returns the number of pages.
     *
     * @return the page count, at least 1
     */
    public final int getPageCount() {
        return pageCount.get();
    }

    // ==================== Current page index ====================

    private final IntegerProperty currentPageIndex = new SimpleIntegerProperty(this, "currentPageIndex", 0) {
        @Override
        protected void invalidated() {
            beginUpdate();
            try {
                int value = get();
                int valid = clampIndex(value, pageCountFor(getTotalItems(), pageSizeInEffect));
                if (valid != value) {
                    set(valid);
                }
            } finally {
                endUpdate();
            }
        }

        @Override
        public void bind(ObservableValue<? extends Number> source) {
            throw new UnsupportedOperationException("currentPageIndex supports only bidirectional binding");
        }
    };

    /**
     * The zero-based current page. The initial value is {@code 0}. A value outside
     * {@code [0, pageCount - 1]} is clamped into that range.
     *
     * <p>A bar writes this property when the user pages, so it supports only bidirectional
     * binding: {@link IntegerProperty#bind(ObservableValue) bind} throws
     * {@link UnsupportedOperationException}. The other side of a bidirectional binding keeps a
     * value that was clamped here; to show one page in several places, share the model.</p>
     *
     * @return the current page index property
     */
    public final IntegerProperty currentPageIndexProperty() {
        return currentPageIndex;
    }

    /**
     * Returns the zero-based current page.
     *
     * @return the current page index
     */
    public final int getCurrentPageIndex() {
        return currentPageIndex.get();
    }

    /**
     * Sets the zero-based current page.
     *
     * @param value the page index; clamped into {@code [0, pageCount - 1]}
     */
    public final void setCurrentPageIndex(int value) {
        currentPageIndex.set(value);
    }

    // ==================== Snapshot ====================

    private final ReadOnlyObjectWrapper<Snapshot> snapshot =
            new ReadOnlyObjectWrapper<>(this, "snapshot", new Snapshot(0, DEFAULT_PAGE_SIZE, 1, 0));

    /**
     * The four values of the model, replaced once after a change has given all of them their
     * final values. A listener of this property never sees one value updated and another not
     * yet, and a change that leaves all four values as they were does not replace it.
     *
     * <p>The snapshot holds the values the model computes with: while {@code totalItems} or
     * {@code pageSize} is bound to an invalid value, it holds {@code 0} or {@code 10}
     * instead.</p>
     *
     * @return the read-only snapshot property
     */
    public final ReadOnlyObjectProperty<Snapshot> snapshotProperty() {
        return snapshot.getReadOnlyProperty();
    }

    /**
     * Returns the four values of the model.
     *
     * @return the current snapshot, never {@code null}
     */
    public final Snapshot getSnapshot() {
        return snapshot.get();
    }

    // ==================== Navigation ====================

    /**
     * Goes to the previous page, if there is one.
     */
    public void previous() {
        int index = getCurrentPageIndex();
        if (index > 0) {
            setCurrentPageIndex(index - 1);
        }
    }

    /**
     * Goes to the next page, if there is one.
     */
    public void next() {
        int index = getCurrentPageIndex();
        if (index < getPageCount() - 1) {
            setCurrentPageIndex(index + 1);
        }
    }

    // ==================== Consistency ====================

    private static int pageCountFor(int totalItems, int pageSize) {
        if (totalItems <= 0) {
            return 1;
        }
        // long: totalItems + pageSize - 1 overflows an int near Integer.MAX_VALUE.
        return (int) (((long) totalItems + pageSize - 1) / pageSize);
    }

    private static int clampIndex(int index, int pageCount) {
        return Math.max(0, Math.min(index, pageCount - 1));
    }

    /**
     * Brings the page count and the page index in line with the total and the page size. The
     * page index keeps the first item that was on the page at the previous page size.
     *
     * <p>The two writes are ordered so that no listener sees an index outside the page count:
     * the count goes first when it grows, the index goes first when the count shrinks. A
     * listener of the growing count that moves the page, to follow the last page for example,
     * keeps the page it moved to.</p>
     */
    private void updatePages(int previousPageSize) {
        int index = getCurrentPageIndex();
        int newCount = pageCountFor(getTotalItems(), pageSizeInEffect);
        long firstItem = (long) index * previousPageSize;
        int newIndex = clampIndex((int) Math.min(Integer.MAX_VALUE, firstItem / pageSizeInEffect), newCount);
        if (newCount >= pageCount.get()) {
            pageCount.set(newCount);
            if (getCurrentPageIndex() == index) {
                setCurrentPageIndex(newIndex);
            }
        } else {
            setCurrentPageIndex(newIndex);
            pageCount.set(newCount);
        }
    }

    private void beginUpdate() {
        updateDepth++;
    }

    // Runs in a finally block: a rejected value has already been replaced by the default,
    // and the snapshot must follow it.
    private void endUpdate() {
        updateDepth--;
        if (updateDepth > 0) {
            return;
        }
        Snapshot next = new Snapshot(Math.max(0, getTotalItems()), pageSizeInEffect,
                pageCount.get(), currentPageIndex.get());
        if (!next.equals(snapshot.get())) {
            snapshot.set(next);
        }
    }
}
