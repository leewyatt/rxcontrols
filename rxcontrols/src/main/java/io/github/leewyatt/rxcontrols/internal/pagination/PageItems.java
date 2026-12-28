package io.github.leewyatt.rxcontrols.internal.pagination;

import java.util.ArrayList;
import java.util.List;

/**
 * Decides which page buttons and gaps a pagination bar shows. A pure function of its arguments,
 * so the result does not depend on any node.
 *
 * <p>The first and last {@code boundaryCount} pages and {@code siblingCount} pages on each side
 * of the current page are always shown. While the page count exceeds the number of positions,
 * the number of items stays constant: a gap that would hide a single page shows that page
 * instead, so the bar keeps its width while the user pages through.</p>
 */
public final class PageItems {

    /**
     * What an item stands for.
     */
    public enum Kind {
        /** One page. */
        PAGE,
        /** The pages hidden between the leading pages and the pages around the current one. */
        GAP_BEFORE,
        /** The pages hidden between the pages around the current one and the trailing pages. */
        GAP_AFTER
    }

    /**
     * One item of the bar.
     *
     * @param kind      what the item stands for
     * @param fromIndex for a page, its zero-based index; for a gap, the first hidden page
     * @param toIndex   for a page, the same index; for a gap, the last hidden page
     */
    public record Item(Kind kind, int fromIndex, int toIndex) {

        static Item page(int index) {
            return new Item(Kind.PAGE, index, index);
        }
    }

    private PageItems() {
    }

    /**
     * Computes the items for a page count and a current page.
     *
     * @param pageCount     the number of pages; values below 1 count as 1
     * @param currentIndex  the zero-based current page; clamped into the valid range
     * @param siblingCount  pages always shown on each side of the current page; negative counts as 0
     * @param boundaryCount pages always shown at each end; values below 1 count as 1
     * @return the items in display order
     */
    public static List<Item> compute(int pageCount, int currentIndex, int siblingCount, int boundaryCount) {
        // long throughout: with page counts near Integer.MAX_VALUE the sums below overflow an int.
        long count = Math.max(1, pageCount);
        long siblings = Math.max(0, siblingCount);
        long boundary = Math.max(1, boundaryCount);
        long page = Math.min(Math.max(currentIndex, 0), count - 1) + 1;

        List<Item> items = new ArrayList<>();
        long positions = boundary * 2 + siblings * 2 + 3;
        if (count <= positions) {
            for (long p = 1; p <= count; p++) {
                items.add(Item.page((int) (p - 1)));
            }
            return items;
        }

        long siblingsStart = Math.max(
                Math.min(page - siblings, count - boundary - siblings * 2 - 1),
                boundary + 2);
        long siblingsEnd = Math.min(
                Math.max(page + siblings, boundary + siblings * 2 + 2),
                count - boundary - 1);

        for (long p = 1; p <= boundary; p++) {
            items.add(Item.page((int) (p - 1)));
        }
        if (siblingsStart > boundary + 2) {
            items.add(new Item(Kind.GAP_BEFORE, (int) boundary, (int) (siblingsStart - 2)));
        } else {
            items.add(Item.page((int) boundary));
        }
        for (long p = siblingsStart; p <= siblingsEnd; p++) {
            items.add(Item.page((int) (p - 1)));
        }
        if (siblingsEnd < count - boundary - 1) {
            items.add(new Item(Kind.GAP_AFTER, (int) siblingsEnd, (int) (count - boundary - 1)));
        } else {
            items.add(Item.page((int) (count - boundary - 1)));
        }
        for (long p = count - boundary + 1; p <= count; p++) {
            items.add(Item.page((int) (p - 1)));
        }
        return items;
    }
}
