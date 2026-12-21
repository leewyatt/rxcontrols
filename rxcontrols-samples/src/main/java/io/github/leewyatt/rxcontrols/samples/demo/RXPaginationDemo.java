package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.RXPageLoader;
import io.github.leewyatt.rxcontrols.RXPageLoader.Request;
import io.github.leewyatt.rxcontrols.RXPageLoader.Result;
import io.github.leewyatt.rxcontrols.RXPagination;
import io.github.leewyatt.rxcontrols.RXPagination.DisplayMode;
import io.github.leewyatt.rxcontrols.RXPaginationModel;
import io.github.leewyatt.rxcontrols.RXStatePane;
import javafx.application.Application;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Minimal {@link RXPagination} demo: a table of orders loaded one page at a time from a
 * pretend server, with a full bar above and an editable compact bar below. Both bars show
 * one {@link RXPaginationModel}; one {@link RXPageLoader} loads the page the model asks for,
 * and {@link RXStatePane} shows the loading state. The full property panel lives in
 * {@link io.github.leewyatt.rxcontrols.samples.showcase.RXPaginationShowcase}.
 */
public class RXPaginationDemo extends Application {

    private record Order(int id, String customer) {
    }

    @Override
    public void start(Stage primaryStage) {
        RXPaginationModel model = new RXPaginationModel();
        RXPagination top = new RXPagination(model);
        top.setTotalVisible(true);
        top.setPageSizeSelectorVisible(true);
        RXPagination bottom = new RXPagination(model);
        bottom.setDisplayMode(DisplayMode.COMPACT_EDITABLE);

        RXPageLoader<Order> loader = new RXPageLoader<>(model, RXPaginationDemo::loadPage);

        TableView<Order> table = new TableView<>(loader.getItems());
        TableColumn<Order, String> id = new TableColumn<>("Order");
        id.setCellValueFactory(cell -> new ReadOnlyStringWrapper("#" + cell.getValue().id()));
        TableColumn<Order, String> customer = new TableColumn<>("Customer");
        customer.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().customer()));
        table.getColumns().add(id);
        table.getColumns().add(customer);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        RXStatePane statePane = new RXStatePane();
        statePane.setContent(table);
        statePane.loadingProperty().bind(loader.loadingProperty());
        VBox.setVgrow(statePane, Priority.ALWAYS);

        HBox footer = new HBox(bottom);
        footer.setAlignment(Pos.CENTER_RIGHT);
        VBox root = new VBox(12.0, top, statePane, footer);
        root.setPadding(new Insets(16.0));

        loader.reload();
        // The loader stays registered with the model until it is disposed.
        primaryStage.setOnHidden(event -> loader.dispose());
        primaryStage.setScene(new Scene(root, 760.0, 460.0));
        primaryStage.setTitle("RXPagination Demo");
        primaryStage.show();
    }

    // A server with 237 orders that answers after 400 ms.
    private static CompletableFuture<Result<Order>> loadPage(Request request) {
        int total = 237;
        return CompletableFuture.supplyAsync(() -> {
            int from = (int) Math.min(total, request.offset());
            int to = Math.min(total, from + request.pageSize());
            List<Order> rows = IntStream.range(from, to)
                    .mapToObj(i -> new Order(i + 1, "Customer " + (i + 1)))
                    .collect(Collectors.toList());
            return new Result<>(rows, total);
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
