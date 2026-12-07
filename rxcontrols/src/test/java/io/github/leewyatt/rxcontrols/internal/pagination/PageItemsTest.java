package io.github.leewyatt.rxcontrols.internal.pagination;

import io.github.leewyatt.rxcontrols.internal.pagination.PageItems.Item;
import io.github.leewyatt.rxcontrols.internal.pagination.PageItems.Kind;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the page item function on its own: which pages and gaps a bar shows for a page count,
 * a current page, and the sibling and boundary counts.
 */
public class PageItemsTest {

    /** Renders items like {@code "1 … 4 [5] 6 … 10"}, with the current page in brackets. */
    private static String describe(List<Item> items, int currentIndex) {
        StringBuilder text = new StringBuilder();
        for (Item item : items) {
            if (text.length() > 0) {
                text.append(' ');
            }
            if (item.kind() != Kind.PAGE) {
                text.append('…');
            } else if (item.fromIndex() == currentIndex) {
                text.append('[').append(item.fromIndex() + 1).append(']');
            } else {
                text.append(item.fromIndex() + 1);
            }
        }
        return text.toString();
    }

    private static String show(int pageCount, int page, int siblings, int boundary) {
        return describe(PageItems.compute(pageCount, page - 1, siblings, boundary), page - 1);
    }

    @Test
    public void tenPagesWithTheDefaultCounts() {
        for (int page = 1; page <= 10; page++) {
            assertEquals(7, PageItems.compute(10, page - 1, 1, 1).size(),
                    "the bar keeps its item count on page " + page);
        }
        assertEquals("[1] 2 3 4 5 … 10", show(10, 1, 1, 1));
        assertEquals("1 2 3 [4] 5 … 10", show(10, 4, 1, 1));
        assertEquals("1 … 4 [5] 6 … 10", show(10, 5, 1, 1));
        assertEquals("1 … 5 [6] 7 … 10", show(10, 6, 1, 1));
        assertEquals("1 … 6 [7] 8 9 10", show(10, 7, 1, 1));
        assertEquals("1 … 6 7 8 9 [10]", show(10, 10, 1, 1));
    }

    @Test
    public void aGapHidesAtLeastTwoPagesAndCarriesItsRange() {
        List<Item> items = PageItems.compute(10, 4, 1, 1);
        assertEquals(new Item(Kind.GAP_BEFORE, 1, 2), items.get(1));
        assertEquals(new Item(Kind.GAP_AFTER, 6, 8), items.get(5));
        for (int count = 1; count <= 40; count++) {
            for (int page = 0; page < count; page++) {
                for (Item item : PageItems.compute(count, page, 1, 1)) {
                    if (item.kind() != Kind.PAGE) {
                        assertTrue(item.toIndex() > item.fromIndex(),
                                "a gap hides at least two pages: " + count + " pages, page " + (page + 1));
                    }
                }
            }
        }
    }

    @Test
    public void fewPagesAreAllShownAndOddInputsAreCoerced() {
        assertEquals("[1]", show(1, 1, 1, 1));
        assertEquals("1 2 3 [4] 5 6 7", show(7, 4, 1, 1));
        assertEquals("1 2 3 [4] 5 … 8", show(8, 4, 1, 1));
        assertEquals("[1]", show(0, 1, 1, 1));
        assertEquals("1 … 6 7 8 9 [10]", describe(PageItems.compute(10, 98, 1, 1), 9));
        assertEquals("[1] 2 3 4 5 … 10", describe(PageItems.compute(10, -4, 1, 1), 0));
        assertEquals("1 2 … 8 9 [10] 11 12 … 19 20", show(20, 10, 2, 2));
        assertEquals("1 … [10] … 20", show(20, 10, 0, 1));
        assertEquals(show(20, 10, 0, 1), show(20, 10, -1, 0));
    }

    @Test
    public void hugePageCountsDoNotOverflow() {
        int count = Integer.MAX_VALUE;
        assertEquals("[1] 2 3 4 5 … 2147483647", show(count, 1, 1, 1));
        assertEquals("1 … 1000000000 [1000000001] 1000000002 … 2147483647",
                describe(PageItems.compute(count, 1_000_000_000, 1, 1), 1_000_000_000));
        assertEquals("1 … 2147483643 2147483644 2147483645 2147483646 [2147483647]",
                describe(PageItems.compute(count, count - 1, 1, 1), count - 1));
    }
}
