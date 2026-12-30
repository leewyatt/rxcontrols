package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.RXCartesianSeries;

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
}
