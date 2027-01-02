package io.github.leewyatt.rxcontrols.internal.chart;


import io.github.leewyatt.rxcontrols.chart.RXChartElement;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * What a plot keeps for a data element. A mark outlives its element until nothing more can be
 * seen of it.
 *
 * @param <E> the type of the element
 */
class ElementMark<E extends RXChartElement> {

    /** The data element. A plot may let another one take its place. */
    E element;

    /** Whether the element is no longer in the data. */
    boolean gone;

    /** The position among the marks before they were last matched, which the picture still goes by. */
    int formerIndex;

    /** The number of marks before they were last matched. */
    int formerCount;

    ElementMark(E element) {
        this.element = element;
    }

    /**
     * Returns whether the chart draws the element: it is in the data and visible.
     *
     * @return whether it does
     */
    final boolean isShown() {
        return !gone && element.isVisible();
    }

    /**
     * Returns whether a mark still has its element.
     *
     * @param marks the marks
     * @return whether there is one
     */
    static boolean anyLeft(List<? extends ElementMark<?>> marks) {
        return marks.stream().anyMatch(mark -> !mark.gone);
    }

    /**
     * Matches the marks to the elements: keeps those of the same element, creates the missing
     * ones, and puts marks without an element behind their former neighbor.
     *
     * @param marks    the marks, replaced in place
     * @param elements the elements
     * @param create   creates a mark
     * @param <E>      the type of the elements
     * @param <M>      the type of the marks
     * @return whether marks were added, lost their element or got it back
     */
    static <E extends RXChartElement, M extends ElementMark<E>> boolean match(
            List<M> marks, List<? extends E> elements, Function<E, M> create) {
        Map<E, M> known = new IdentityHashMap<>();
        for (int i = 0; i < marks.size(); i++) {
            M mark = marks.get(i);
            mark.formerIndex = i;
            mark.formerCount = marks.size();
            known.put(mark.element, mark);
        }
        List<M> next = new ArrayList<>();
        boolean changed = false;
        for (E element : elements) {
            M mark = known.remove(element);
            if (mark == null) {
                mark = create.apply(element);
                changed = true;
            }
            changed |= mark.gone;
            mark.gone = false;
            next.add(mark);
        }
        for (int i = 0; i < marks.size(); i++) {
            M mark = marks.get(i);
            if (known.containsKey(mark.element)) {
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
