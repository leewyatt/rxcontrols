package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCheckBox;
import io.github.leewyatt.rxcontrols.RXPageLoader;
import io.github.leewyatt.rxcontrols.RXPageLoader.Request;
import io.github.leewyatt.rxcontrols.RXPageLoader.Result;
import io.github.leewyatt.rxcontrols.RXPagination;
import io.github.leewyatt.rxcontrols.RXPagination.DisplayMode;
import io.github.leewyatt.rxcontrols.RXPaginationModel;
import io.github.leewyatt.rxcontrols.RXStatePane;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.text;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.wideFrame;

/**
 * The RXPagination page: a local list paged by the model alone, a remote table loaded by an
 * RXPageLoader with loading, errors, retry and deleting rows, quick paging that shows how many
 * requests are sent and which page the rows belong to, and two bars in two languages that
 * share one model.
 */
public final class RXPaginationSamples {

    private static final Locale CHINESE = Locale.SIMPLIFIED_CHINESE;

    private RXPaginationSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the page lifecycle; the loaders are disposed with the page
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return new SampleContent(
                "A row of page buttons with previous and next, for a list or a table that is shown one page at a time.",
                List.of("Split a long list or a remote result into pages the user can step through or jump to.",
                        "For content that scrolls, use a list or table without paging; for a few sections, "
                                + "use RXTabPane or RXCarousel."),
                List.of(
                        SampleCard.canvas("Local list",
                                "The bar pages a list in memory: totalItems is bound to the size of the list, "
                                        + "and the page is cut from it whenever the model's snapshot changes.",
                                localList()),
                        SampleCard.canvas("Remote table",
                                "RXPageLoader asks the pretend server for each page; RXStatePane shows loading "
                                        + "and errors, and its retry button reloads. Deleting the last row of the "
                                        + "last page moves the bar back a page with one request.",
                                remoteTable(life)),
                        SampleCard.canvas("Quick paging",
                                "Click next many times: the page moves at once, every replaced request is "
                                        + "cancelled, and only the answer for the last page is shown. With the "
                                        + "delay on, the loader waits until the page stays put.",
                                quickPaging(life)),
                        SampleCard.canvas("Two bars, one model",
                                "A full bar above and an editable compact bar below show one model. Texts "
                                        + "are properties with English defaults; the application sets its own.",
                                twoBars())),
                NavKit.STYLESHEET);
    }

    // ==================== Local list ====================

    private static Node localList() {
        ObservableList<String> all = FXCollections.observableArrayList();
        for (int i = 1; i <= 47; i++) {
            all.add("Task " + i);
        }
        RXPagination bar = new RXPagination();
        RXPaginationModel model = bar.getModel();
        model.setPageSize(5);
        model.totalItemsProperty().bind(Bindings.size(all));
        bar.setTotalVisible(true);
        bar.setPageSizeSelectorVisible(true);
        bar.getPageSizeOptions().setAll(5, 10, 20);

        ObservableList<String> page = FXCollections.observableArrayList();
        Runnable slice = () -> {
            RXPaginationModel.Snapshot state = model.getSnapshot();
            int from = Math.min(all.size(), state.currentPageIndex() * state.pageSize());
            int to = Math.min(all.size(), from + state.pageSize());
            page.setAll(all.subList(from, to));
        };
        model.snapshotProperty().addListener(observable -> slice.run());
        // An edit that keeps the size, such as replacing a task, leaves the snapshot as it is.
        all.addListener((ListChangeListener<String>) change -> slice.run());
        slice.run();

        ListView<String> list = new ListView<>(page);
        RXButton add = plain("Add a task");
        add.setOnAction(event -> all.add("Task " + (all.size() + 1)));
        RXButton remove = plain("Remove the last task");
        remove.setOnAction(event -> {
            if (!all.isEmpty()) {
                all.remove(all.size() - 1);
            }
        });
        remove.disableProperty().bind(Bindings.isEmpty(all));

        HBox tools = new HBox(8.0, add, remove);
        tools.getStyleClass().add("frame-bar");
        HBox footer = new HBox(bar);
        footer.getStyleClass().addAll("frame-bar", "bottom");
        BorderPane window = new BorderPane(list);
        window.setTop(tools);
        window.setBottom(footer);
        return wideFrame(330.0, window);
    }

    // ==================== Remote table ====================

    private static Node remoteTable(SampleLifecycle life) {
        OrderServer server = new OrderServer(203, 600);
        RXPagination bar = new RXPagination();
        RXPaginationModel model = bar.getModel();
        bar.setTotalVisible(true);
        bar.setPageSizeSelectorVisible(true);
        bar.setPageJumperVisible(true);

        RXPageLoader<Order> loader = new RXPageLoader<>(model, server);
        life.whenDisposed(loader::dispose);

        TableView<Order> table = orderTable();
        table.setItems(loader.getItems());
        RXStatePane statePane = new RXStatePane();
        statePane.setContent(table);
        statePane.loadingProperty().bind(loader.loadingProperty());
        statePane.setOnRetry(event -> loader.reload());
        loader.errorProperty().addListener((observable, was, is) -> {
            if (is != null) {
                statePane.showError();
            }
        });
        // The value is read so that the next page notifies too: a property that was invalidated
        // and never read does not notify again. A change listener would miss a retry, whose
        // request equals the one before it.
        loader.loadedRequestProperty().addListener(observable -> {
            loader.getLoadedRequest();
            statePane.showContent();
        });

        RXButton failNext = plain("Fail the next request");
        failNext.setOnAction(event -> server.failNext.set(true));
        RXButton delete = plain("Delete the first row");
        delete.setOnAction(event -> {
            // Rows that belong to a page still loading are not acted on.
            if (table.getItems().isEmpty() || loader.isLoading()) {
                return;
            }
            server.delete(table.getItems().get(0).id());
            // Writing the new total first moves the bar off a page that is gone, and that move
            // loads by itself; only when the page stays is a reload needed.
            int pageIndex = model.getCurrentPageIndex();
            model.setTotalItems(model.getTotalItems() - 1);
            if (model.getCurrentPageIndex() == pageIndex) {
                loader.reload();
            }
        });
        RXButton last = plain("Go to the last page");
        last.setOnAction(event -> model.setCurrentPageIndex(model.getPageCount() - 1));

        HBox tools = new HBox(8.0, failNext, delete, last);
        tools.getStyleClass().add("frame-bar");
        HBox footer = new HBox(bar);
        footer.getStyleClass().addAll("frame-bar", "bottom");
        BorderPane window = new BorderPane(statePane);
        window.setTop(tools);
        window.setBottom(footer);

        loader.reload();
        return wideFrame(400.0, window);
    }

    // ==================== Quick paging ====================

    private static Node quickPaging(SampleLifecycle life) {
        OrderServer server = new OrderServer(500, 800);
        RXPagination bar = new RXPagination();
        RXPaginationModel model = bar.getModel();
        ListView<Order> list = new ListView<>();
        list.setCellFactory(view -> new ListCell<>() {
            @Override
            protected void updateItem(Order item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : "#" + item.id() + "  " + item.customer());
            }
        });

        Label target = text("", "copy");
        Label shown = text("", "copy");
        Label requests = text("", "copy");
        RXPageLoader<?>[] current = new RXPageLoader<?>[1];
        Runnable status = () -> {
            RXPageLoader<?> loader = current[0];
            Request loaded = loader.getLoadedRequest();
            target.setText("Target page: " + (model.getCurrentPageIndex() + 1));
            shown.setText("Rows belong to page: " + (loaded == null ? "-" : loaded.pageIndex() + 1)
                    + (loader.isLoading() ? "  (loading)" : ""));
            requests.setText("Requests sent: " + server.requests.get());
        };
        model.currentPageIndexProperty().addListener(observable -> status.run());

        // The request delay is a constructor argument, so the switch creates a new loader.
        Function<Duration, RXPageLoader<Order>> connect = delay -> {
            if (current[0] != null) {
                current[0].dispose();
            }
            RXPageLoader<Order> loader = new RXPageLoader<>(model, server, delay);
            current[0] = loader;
            list.setItems(loader.getItems());
            loader.loadingProperty().addListener(observable -> status.run());
            loader.loadedRequestProperty().addListener(observable -> status.run());
            loader.reload();
            status.run();
            return loader;
        };
        connect.apply(Duration.ZERO);
        life.whenDisposed(() -> current[0].dispose());

        RXCheckBox delay = new RXCheckBox("Wait 300 ms before requesting");
        delay.selectedProperty().addListener((observable, was, is) ->
                connect.apply(is ? Duration.millis(300) : Duration.ZERO));

        VBox readout = new VBox(6.0, target, shown, requests, delay);
        readout.setMinWidth(230.0);
        HBox body = new HBox(16.0, list, readout);
        HBox.setHgrow(list, Priority.ALWAYS);
        body.getStyleClass().add("page-area");
        HBox footer = new HBox(bar);
        footer.getStyleClass().addAll("frame-bar", "bottom");
        BorderPane window = new BorderPane(body);
        window.setBottom(footer);
        return wideFrame(320.0, window);
    }

    // ==================== Two bars ====================

    private static Node twoBars() {
        RXPaginationModel model = new RXPaginationModel();
        model.setTotalItems(1234);
        RXPagination top = new RXPagination(model);
        top.setTotalVisible(true);
        top.setPageSizeSelectorVisible(true);
        top.setPageJumperVisible(true);
        RXPagination bottom = new RXPagination(model);
        bottom.setDisplayMode(DisplayMode.COMPACT_EDITABLE);

        ComboBox<String> language = new ComboBox<>();
        language.getItems().setAll("English", "中文", "日本語");
        language.setValue("English");
        language.valueProperty().addListener((observable, was, is) -> {
            applyTexts(top, is);
            applyTexts(bottom, is);
        });

        Label page = text("", "copy-strong");
        page.textProperty().bind(Bindings.createStringBinding(() -> {
            RXPaginationModel.Snapshot state = model.getSnapshot();
            long from = (long) state.currentPageIndex() * state.pageSize() + 1;
            long to = Math.min(state.totalItems(), from + state.pageSize() - 1);
            return "Items " + from + " to " + to;
        }, model.snapshotProperty()));
        HBox header = new HBox(8.0, text("Language", "muted"), language);
        header.setAlignment(Pos.CENTER_LEFT);
        HBox bottomRow = new HBox(8.0, spacer(), bottom);
        VBox content = new VBox(14.0, header, top, page, bottomRow);
        content.getStyleClass().add("page-area");
        return wideFrame(230.0, content);
    }

    /** What an application writes to give a bar its texts in another language. */
    private static void applyTexts(RXPagination bar, String language) {
        switch (language) {
            case "中文" -> {
                NumberFormat numbers = NumberFormat.getIntegerInstance(CHINESE);
                bar.setPreviousButtonText("上一页");
                bar.setNextButtonText("下一页");
                bar.setPageJumperText("跳至 {0} 页");
                bar.setPageFieldAccessibleText("页码");
                bar.setTotalTextFactory(range -> "共 " + numbers.format(range.total()) + " 条");
                bar.setPageSizeTextFactory(size -> size + " 条/页");
                bar.setPageTextFactory(number -> "第 " + number + " 页");
            }
            case "日本語" -> {
                NumberFormat numbers = NumberFormat.getIntegerInstance(Locale.JAPANESE);
                bar.setPreviousButtonText("前のページ");
                bar.setNextButtonText("次のページ");
                bar.setPageJumperText("{0} ページへ移動");
                bar.setPageFieldAccessibleText("ページ");
                bar.setTotalTextFactory(range -> "全 " + numbers.format(range.total()) + " 件");
                bar.setPageSizeTextFactory(size -> size + " 件 / ページ");
                bar.setPageTextFactory(number -> number + " ページ");
            }
            default -> {
                // null restores each default.
                bar.setPreviousButtonText(null);
                bar.setNextButtonText(null);
                bar.setPageJumperText(null);
                bar.setPageFieldAccessibleText(null);
                bar.setTotalTextFactory(null);
                bar.setPageSizeTextFactory(null);
                bar.setPageTextFactory(null);
            }
        }
    }

    // ==================== Pretend server ====================

    private record Order(int id, String customer, String city) {
    }

    private static TableView<Order> orderTable() {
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

    /** Answers each request after a delay from a list it keeps in memory. */
    private static final class OrderServer implements Function<Request, CompletableFuture<Result<Order>>> {

        private static final String[] CITIES = {"Berlin", "Lisbon", "Osaka", "Toronto", "Nairobi", "Lima"};

        private final List<Order> orders = new ArrayList<>();
        private final long latencyMillis;
        final AtomicBoolean failNext = new AtomicBoolean();
        final AtomicInteger requests = new AtomicInteger();

        OrderServer(int count, long latencyMillis) {
            this.latencyMillis = latencyMillis;
            for (int i = 1; i <= count; i++) {
                orders.add(new Order(i, "Customer " + i, CITIES[i % CITIES.length]));
            }
        }

        @Override
        public CompletableFuture<Result<Order>> apply(Request request) {
            requests.incrementAndGet();
            return CompletableFuture.supplyAsync(() -> answer(request),
                    CompletableFuture.delayedExecutor(latencyMillis, TimeUnit.MILLISECONDS));
        }

        private synchronized Result<Order> answer(Request request) {
            if (failNext.getAndSet(false)) {
                throw new IllegalStateException("The server could not be reached");
            }
            int from = (int) Math.min(orders.size(), request.offset());
            int to = Math.min(orders.size(), from + request.pageSize());
            return new Result<>(List.copyOf(orders.subList(from, to)), orders.size());
        }

        synchronized void delete(int id) {
            orders.removeIf(order -> order.id() == id);
        }
    }
}
