package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.RXTableCell;
import io.github.leewyatt.rxcontrols.RXTableColumn;
import io.github.leewyatt.rxcontrols.RXTableView;
import javafx.application.Application;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Random;
import java.util.function.Function;

/**
 * Compact demo for {@link RXTableView}: a list of orders wider than the window. The
 * order number stays frozen on the left and the row actions on the right while the
 * columns between them scroll; a summary row counts the orders and adds up their
 * amounts. Click a header to sort. No control panel by design.
 */
public class RXTableViewDemo extends Application {

    private static final String[] CUSTOMERS = {"Northwind", "Contoso", "Fabrikam", "Tailspin", "Litware",
            "Adventure Works", "Wide World", "Proseware", "Coho Winery", "Lucerne"};
    private static final String[] PRODUCTS = {"Desk lamp", "Office chair", "Standing desk", "Monitor arm",
            "Keyboard", "Headset", "Webcam", "Bookshelf"};
    private static final String[] CITIES = {"Berlin", "Lisbon", "Oslo", "Austin", "Osaka", "Toronto"};
    private static final String[] STATUSES = {"Pending", "Paid", "Shipped", "Delivered"};

    private record Order(int number, LocalDate date, String customer, String product, int quantity, double price,
                         String city, String status) {

        double amount() {
            return quantity * price;
        }
    }

    private final Label status = new Label("Select an order, or press Open on its row");

    @Override
    public void start(Stage primaryStage) {
        RXTableView<Order> table = new RXTableView<>(createOrders());

        RXTableColumn<Order, Integer> number = column("Order", 90.0, Order::number);
        number.setConverter(converter(value -> String.format("#%05d", value)));
        number.setFrozenSide(RXTableColumn.FrozenSide.START);
        number.setSummaryFactory(orders -> orders.size() + " orders");

        RXTableColumn<Order, LocalDate> date = column("Date", 100.0, Order::date);
        date.setConverter(converter(DateTimeFormatter.ISO_LOCAL_DATE::format));
        date.setSortType(RXTableColumn.SortType.DESCENDING);

        RXTableColumn<Order, Integer> quantity = column("Qty", 60.0, Order::quantity);
        quantity.getStyleClass().add("numeric");

        RXTableColumn<Order, Double> price = column("Unit price", 100.0, Order::price);
        price.setConverter(converter(value -> String.format("%,.2f", value)));
        price.getStyleClass().add("numeric");

        RXTableColumn<Order, Double> amount = column("Amount", 110.0, Order::amount);
        amount.setConverter(converter(value -> String.format("%,.2f", value)));
        amount.getStyleClass().add("numeric");
        amount.setSummaryFactory(orders -> String.format("%,.2f",
                orders.stream().mapToDouble(Order::amount).sum()));

        RXTableColumn<Order, Order> actions = new RXTableColumn<>("");
        actions.setCellValueFactory(features -> new ReadOnlyObjectWrapper<>(features.getValue()));
        actions.setCellFactory(column -> new OpenCell());
        // The value is the order, for the button; a copy of the row gets an empty field.
        actions.setConverter(converter(order -> ""));
        actions.setPrefWidth(80.0);
        actions.setSortable(false);
        actions.setResizable(false);
        actions.setFrozenSide(RXTableColumn.FrozenSide.END);

        table.getColumns().addAll(List.of(number, date, column("Customer", 140.0, Order::customer),
                column("Product", 140.0, Order::product), quantity, price, amount,
                column("City", 100.0, Order::city), column("Status", 100.0, Order::status), actions));
        table.getSortOrder().add(date);
        table.setSummaryRowVisible(true);
        // Room for the button in each row.
        table.setFixedCellSize(34.0);
        table.getSelectionModel().selectedItemProperty().addListener((obs, old, order) -> {
            if (order != null) {
                status.setText(String.format("Selected #%05d, %s, %s", order.number(), order.customer(),
                        order.product()));
            }
        });

        status.setPadding(new Insets(10, 16, 12, 16));
        BorderPane root = new BorderPane(table);
        root.setTop(createHeader());
        root.setBottom(status);
        BorderPane.setMargin(table, new Insets(0, 16, 0, 16));

        Scene scene = new Scene(root, 760.0, 520.0);
        scene.getStylesheets().add(getClass().getResource("rx-table-view-demo.css").toExternalForm());
        primaryStage.setScene(scene);
        primaryStage.setTitle("RXTableView Demo");
        primaryStage.show();
    }

    private Region createHeader() {
        Label title = new Label("Orders");
        title.setStyle("-fx-font-size: 20px; -fx-font-weight: bold;");
        Label subtitle = new Label("Scroll sideways: the order number and the Open button stay in place");
        subtitle.setStyle("-fx-text-fill: #6b7280;");
        VBox header = new VBox(2.0, title, subtitle);
        header.setPadding(new Insets(16, 16, 10, 16));
        return header;
    }

    private static ObservableList<Order> createOrders() {
        Random random = new Random(11);
        ObservableList<Order> orders = FXCollections.observableArrayList();
        LocalDate start = LocalDate.of(2026, 1, 5);
        for (int i = 1; i <= 240; i++) {
            orders.add(new Order(i, start.plusDays(random.nextInt(330)),
                    CUSTOMERS[random.nextInt(CUSTOMERS.length)], PRODUCTS[random.nextInt(PRODUCTS.length)],
                    1 + random.nextInt(12), 20 + random.nextInt(480) + random.nextInt(100) / 100.0,
                    CITIES[random.nextInt(CITIES.length)], STATUSES[random.nextInt(STATUSES.length)]));
        }
        return orders;
    }

    private static <T> RXTableColumn<Order, T> column(String text, double width, Function<Order, T> value) {
        RXTableColumn<Order, T> column = new RXTableColumn<>(text);
        column.setCellValueFactory(features -> new ReadOnlyObjectWrapper<>(value.apply(features.getValue())));
        column.setPrefWidth(width);
        return column;
    }

    private static <T> StringConverter<T> converter(Function<T, String> toText) {
        return new StringConverter<>() {
            @Override
            public String toString(T value) {
                return value == null ? "" : toText.apply(value);
            }

            @Override
            public T fromString(String text) {
                throw new UnsupportedOperationException();
            }
        };
    }

    // The button is made once per cell: cells are reused as the table scrolls.
    private final class OpenCell extends RXTableCell<Order, Order> {

        private final Button open = new Button("Open");

        private OpenCell() {
            open.setFocusTraversable(false);
            open.setOnAction(event -> {
                Order order = getTableRow() == null ? null : getTableRow().getItem();
                if (order != null) {
                    status.setText(String.format("Opened #%05d for %s", order.number(), order.customer()));
                }
            });
        }

        @Override
        protected void updateItem(Order item, boolean empty) {
            super.updateItem(item, empty);
            setText(null);
            setGraphic(empty || item == null ? null : open);
        }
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
