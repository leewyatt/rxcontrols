package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.RXPageLoader.Result;
import io.github.leewyatt.rxcontrols.RXPagedPane;
import javafx.application.Application;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableColumn.SortType;
import javafx.scene.control.TableView;
import javafx.stage.Stage;

import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.IntStream;

/**
 * Minimal {@link RXPagedPane} demo: a table of orders loaded one page at a time from a pretend
 * server. The pane is given the table and the call that loads a page; it loads the first page,
 * follows its pagination bar and covers the table while a page loads. A refresh button
 * shares the row with the bar.
 *
 * <p>Clicking a column header sorts on the server. The table would sort only the rows of the
 * page it shows, so its sort policy stores the sort order for the page factory and reloads the
 * first page instead. The customer column is not sortable.</p>
 */
public class RXPagedPaneDemo extends Application {

    private record Order(int id, String customer, int amount) {
    }

    /** What the server sorts by; a {@code null} field keeps the order of the server. */
    private record Sort(String field, boolean descending) {
    }

    private static final String SORT_BY_ID = "id";
    private static final String SORT_BY_AMOUNT = "amount";

    private static final List<Order> ORDERS = IntStream.rangeClosed(1, 237)
            .mapToObj(id -> new Order(id, "Customer " + id, 20 + id * 37 % 480))
            .toList();

    private Sort sort = new Sort(null, false);

    @Override
    public void start(Stage primaryStage) {
        RXPagedPane<Order> paged = new RXPagedPane<>();
        paged.getPagination().setTotalVisible(true);
        paged.getPagination().setPageSizeSelectorVisible(true);
        paged.getStatePane().setLoadingText("Loading orders");

        Button refresh = new Button("Refresh");
        refresh.setOnAction(event -> paged.reload());
        refresh.disableProperty().bind(paged.loadingProperty());
        paged.setPaginationLeading(refresh);

        TableView<Order> table = new TableView<>(paged.getItems());
        TableColumn<Order, String> id = column("Order", order -> "#" + order.id());
        id.setId(SORT_BY_ID);
        TableColumn<Order, String> customer = column("Customer", Order::customer);
        customer.setSortable(false);
        TableColumn<Order, String> amount = column("Amount", order -> "$" + order.amount());
        amount.setId(SORT_BY_AMOUNT);
        table.getColumns().add(id);
        table.getColumns().add(customer);
        table.getColumns().add(amount);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        // The table runs its sort policy more than once for some clicks, and once when the
        // policy is set; only a sort the server has not been asked for loads.
        table.setSortPolicy(view -> {
            Sort requested = sortOf(view.getSortOrder());
            if (!requested.equals(sort)) {
                sort = requested;
                paged.reloadFirstPage();
            }
            return true;
        });

        paged.setContent(table);
        paged.setPadding(new Insets(16.0));
        // Set last: it loads the first page. The page factory stays the same and reads the
        // sort order each time it is called.
        paged.setPageFactory(request -> find(sort, request.offset(), request.pageSize()));

        primaryStage.setScene(new Scene(paged, 760.0, 460.0));
        primaryStage.setTitle("RXPagedPane Demo");
        primaryStage.show();
    }

    private static TableColumn<Order, String> column(String title, Function<Order, String> text) {
        TableColumn<Order, String> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(text.apply(cell.getValue())));
        return column;
    }

    // The pretend server sorts by one column, so the first column of the sort order decides.
    private static Sort sortOf(ObservableList<TableColumn<Order, ?>> sortOrder) {
        if (sortOrder.isEmpty()) {
            return new Sort(null, false);
        }
        TableColumn<Order, ?> first = sortOrder.get(0);
        return new Sort(first.getId(), first.getSortType() == SortType.DESCENDING);
    }

    // A server that sorts all 237 orders, cuts the page and answers after 400 ms.
    private static CompletableFuture<Result<Order>> find(Sort sort, long offset, int limit) {
        return CompletableFuture.supplyAsync(() -> {
            Comparator<Order> order = SORT_BY_AMOUNT.equals(sort.field())
                    ? Comparator.comparingInt(Order::amount)
                    : Comparator.comparingInt(Order::id);
            if (sort.descending()) {
                order = order.reversed();
            }
            List<Order> rows = ORDERS.stream().sorted(order).skip(offset).limit(limit).toList();
            return new Result<>(rows, ORDERS.size());
        }, CompletableFuture.delayedExecutor(400, TimeUnit.MILLISECONDS));
    }

    /**
     * Launches the demo.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        launch(args);
    }
}
