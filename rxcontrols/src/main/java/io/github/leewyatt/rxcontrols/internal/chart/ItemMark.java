package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.RXChartItem;
import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * What a plot keeps for an item: the shown value, and in a subclass the nodes. A mark
 * outlives its item until its value has shrunk to nothing.
 */
class ItemMark {

    /** The item. */
    final RXChartItem item;

    /** The shown value; 0 while the item is switched off or its value is not positive. */
    final Tween amount = new Tween(0.0);

    /** The color. */
    Color color;

    /** Whether the item is no longer in the data. */
    boolean gone;

    /** The position among the marks before they were last matched, which the picture still goes by. */
    int formerIndex;

    /** The number of marks before they were last matched. */
    int formerCount;

    ItemMark(RXChartItem item) {
        this.item = item;
    }

    /**
     * Returns the value to draw: that of the item, or 0 where there is nothing to draw.
     *
     * @param item the item
     * @return the value, 0 or higher
     */
    static double drawnValue(RXChartItem item) {
        double value = item.getValue();
        return item.isVisible() && value > 0.0 && value < Double.POSITIVE_INFINITY ? value : 0.0;
    }

    /**
     * Returns whether a mark still has its item.
     *
     * @param marks the marks
     * @return whether there is one
     */
    static boolean anyLeft(List<? extends ItemMark> marks) {
        return marks.stream().anyMatch(mark -> !mark.gone);
    }

    /**
     * Matches the marks to the items: keeps those of the same item, creates the missing
     * ones, and puts marks without an item behind their former neighbor.
     *
     * @param marks  the marks, replaced in place
     * @param items  the items
     * @param create creates a mark
     * @param <M>    the type of the marks
     * @return whether marks were added, lost their item or got it back
     */
    static <M extends ItemMark> boolean match(List<M> marks, List<? extends RXChartItem> items,
                                              Function<RXChartItem, M> create) {
        Map<RXChartItem, M> known = new IdentityHashMap<>();
        for (int i = 0; i < marks.size(); i++) {
            M mark = marks.get(i);
            mark.formerIndex = i;
            mark.formerCount = marks.size();
            known.put(mark.item, mark);
        }
        List<M> next = new ArrayList<>();
        boolean changed = false;
        for (RXChartItem item : items) {
            M mark = known.remove(item);
            if (mark == null) {
                mark = create.apply(item);
                changed = true;
            }
            changed |= mark.gone;
            mark.gone = false;
            next.add(mark);
        }
        for (int i = 0; i < marks.size(); i++) {
            M mark = marks.get(i);
            if (known.containsKey(mark.item)) {
                int before = i == 0 ? -1 : next.indexOf(marks.get(i - 1));
                next.add(before + 1, mark);
                changed |= !mark.gone;
                mark.gone = true;
            }
        }
        marks.clear();
        marks.addAll(next);
        return changed;
    }
}
