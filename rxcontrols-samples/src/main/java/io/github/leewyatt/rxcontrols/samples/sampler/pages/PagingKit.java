package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXPageLoader.Request;
import io.github.leewyatt.rxcontrols.RXPageLoader.Result;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * What the paging pages share: a pretend server that answers page requests from a list in
 * memory after a delay, and the orders the tables show.
 */
final class PagingKit {

    private static final String[] CITIES = {"Berlin", "Lisbon", "Osaka", "Toronto", "Nairobi", "Lima"};

    private PagingKit() {
    }

    /** An order of the pretend shop. */
    record Order(int id, String customer, String city, int amount) {
    }

    /** Orders numbered from 1, with customers, cities and amounts that repeat. */
    static List<Order> orders(int count) {
        List<Order> orders = new ArrayList<>();
        for (int id = 1; id <= count; id++) {
            orders.add(new Order(id, "Customer " + id, CITIES[id % CITIES.length], 20 + id * 37 % 480));
        }
        return orders;
    }

    /** A table of orders whose columns cannot be sorted. */
    static TableView<Order> orderTable() {
        TableView<Order> table = new TableView<>();
        table.getColumns().add(column("Order", order -> "#" + order.id()));
        table.getColumns().add(column("Customer", Order::customer));
        table.getColumns().add(column("City", Order::city));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        return table;
    }

    private static TableColumn<Order, String> column(String title, Function<Order, String> text) {
        TableColumn<Order, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(text.apply(cell.getValue())));
        // Sorting by a column would only reorder the rows of the page that is loaded.
        column.setSortable(false);
        return column;
    }

    /**
     * Answers each request on a background thread after a delay, from rows it keeps in memory.
     * As a page factory it answers with all rows; {@link #find} answers with the rows a filter
     * keeps.
     *
     * @param <T> the row type
     */
    static final class PretendServer<T> implements Function<Request, CompletableFuture<Result<T>>> {

        private final List<T> rows;
        private final long minLatencyMillis;
        private final long maxLatencyMillis;
        /** Makes the next request fail, once. */
        final AtomicBoolean failNext = new AtomicBoolean();
        /** How many requests have been sent. */
        final AtomicInteger requests = new AtomicInteger();

        /** A server that always takes the same time to answer. */
        PretendServer(List<T> rows, long latencyMillis) {
            this(rows, latencyMillis, latencyMillis);
        }

        /** A server that takes a random time between the two to answer. */
        PretendServer(List<T> rows, long minLatencyMillis, long maxLatencyMillis) {
            this.rows = new ArrayList<>(rows);
            this.minLatencyMillis = minLatencyMillis;
            this.maxLatencyMillis = maxLatencyMillis;
        }

        @Override
        public CompletableFuture<Result<T>> apply(Request request) {
            return find(request, row -> true);
        }

        /**
         * Answers with one page of the rows the filter keeps. The filter runs on the server's
         * thread, so it must not read anything that the FX thread changes.
         */
        CompletableFuture<Result<T>> find(Request request, Predicate<? super T> filter) {
            requests.incrementAndGet();
            long latency = minLatencyMillis == maxLatencyMillis
                    ? minLatencyMillis
                    : ThreadLocalRandom.current().nextLong(minLatencyMillis, maxLatencyMillis + 1);
            return CompletableFuture.supplyAsync(() -> answer(request, filter),
                    CompletableFuture.delayedExecutor(latency, TimeUnit.MILLISECONDS));
        }

        private synchronized Result<T> answer(Request request, Predicate<? super T> filter) {
            if (failNext.getAndSet(false)) {
                throw new IllegalStateException("The server could not be reached");
            }
            List<T> kept = rows.stream().filter(filter).toList();
            int from = (int) Math.min(kept.size(), request.offset());
            int to = Math.min(kept.size(), from + request.pageSize());
            return new Result<>(List.copyOf(kept.subList(from, to)), kept.size());
        }

        /** Deletes the rows the filter matches. */
        synchronized void delete(Predicate<? super T> which) {
            rows.removeIf(which);
        }
    }
}
