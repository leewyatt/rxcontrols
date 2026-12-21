package io.github.leewyatt.rxcontrols.utils.stream;


import java.util.List;
import java.util.function.Function;

/**
 * Combines the latest value of several streams. Nothing is emitted until every source has produced a value;
 * after that each new value of any source produces a new combination.
 *
 * @param <R> the type of the combined value
 */
final class CombineLatestOperator<R> extends AbstractStream<R> {

    private final List<? extends RXObservableStream<?>> sources;
    private final Function<Object[], ? extends R> combiner;

    /**
     * Creates the operator.
     *
     * @param sources  the streams to combine
     * @param combiner receives a copy of the latest values, in source order
     */
    CombineLatestOperator(List<? extends RXObservableStream<?>> sources, Function<Object[], ? extends R> combiner) {
        this.sources = sources;
        this.combiner = combiner;
    }

    @Override
    RXSubscription subscribeActual(RXEmitter<R> downstream) {
        Run run = new Run(downstream);
        return PipelineSupport.subscribeAll(sources.size(), i -> connect(sources.get(i), run.input(i)));
    }

    /**
     * The state of one subscription.
     */
    private final class Run {

        private final RXEmitter<R> downstream;
        private final Object[] latest = new Object[sources.size()];
        private final boolean[] present = new boolean[sources.size()];
        private int missing = sources.size();

        private Run(RXEmitter<R> downstream) {
            this.downstream = downstream;
        }

        private RXEmitter<Object> input(int index) {
            return new RXEmitter<>() {
                @Override
                public void emit(Object value) {
                    latest[index] = value;
                    if (!present[index]) {
                        present[index] = true;
                        missing--;
                    }
                    if (missing == 0) {
                        combine();
                    }
                }

                @Override
                public void emitError(Throwable error) {
                    downstream.emitError(error);
                }
            };
        }

        private void combine() {
            R combined;
            try {
                combined = combiner.apply(latest.clone());
            } catch (RuntimeException e) {
                downstream.emitError(e);
                return;
            }
            downstream.emit(combined);
        }
    }
}
