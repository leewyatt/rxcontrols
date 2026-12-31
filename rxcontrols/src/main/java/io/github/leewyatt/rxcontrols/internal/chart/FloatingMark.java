package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.chart.RXCartesianSeries;
import javafx.scene.text.Text;

import java.util.function.IntToDoubleFunction;

/**
 * A mark whose values do not start at zero: each has a start of its own.
 */
abstract class FloatingMark extends CartesianMark {

    final TweenRow starts = new TweenRow();

    FloatingMark(RXCartesianSeries series, CartesianAxis axis, boolean secondary) {
        super(series, axis, secondary);
    }

    @Override
    boolean isColumn() {
        return true;
    }

    @Override
    void commit(int shift, int lead, IntToDoubleFunction progress, double overall) {
        boolean first = fresh;
        starts.commit(shift, lead, progress, Double.NaN);
        super.commit(shift, lead, progress, overall);
        if (first) {
            enter();
        }
    }

    @Override
    double freshStart() {
        return Double.NaN;
    }

    @Override
    void trim() {
        super.trim();
        starts.trim();
    }

    @Override
    double lowTarget(int index) {
        return starts.aimed(index);
    }

    double start(int index, double progress) {
        return starts.at(index, progress);
    }

    /**
     * Places the labels at both ends of a range.
     *
     * @param first    the position of the first of the two labels in the series
     * @param frame    the frame
     * @param category the position along the categories
     * @param high     the position of the high end
     * @param low      the position of the low end
     * @param distance the free room between an end and its label
     * @param opacity  the opacity of the labels
     * @param highText the text of the high end
     * @param lowText  the text of the low end
     */
    final void labelEnds(int first, CartesianFrame frame, double category, double high, double low, double distance,
                         double opacity, String highText, String lowText) {
        Text above = label(first, highText, false);
        placeAtEnd(above, frame, category, high, true, distance);
        above.setOpacity(opacity);
        Text below = label(first + 1, lowText, false);
        placeAtEnd(below, frame, category, low, false, distance);
        below.setOpacity(opacity);
    }
}
