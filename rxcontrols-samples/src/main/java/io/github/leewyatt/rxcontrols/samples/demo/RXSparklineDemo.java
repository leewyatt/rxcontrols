package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.RXTableCell;
import io.github.leewyatt.rxcontrols.RXTableColumn;
import io.github.leewyatt.rxcontrols.RXTableView;
import io.github.leewyatt.rxcontrols.chart.RXSparkline;
import javafx.application.Application;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.ContentDisplay;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

import java.util.Random;
import java.util.function.Function;

/**
 * Compact demo for {@link RXSparkline}: a table that shows the course of the sales in each of its
 * 500 rows.
 */
public class RXSparklineDemo extends Application {

    private record Product(String name, ObservableList<Number> sales) {

        Number last() {
            return sales.get(sales.size() - 1);
        }
    }

    @Override
    public void start(Stage stage) {
        Random random = new Random(7);
        RXTableView<Product> table = new RXTableView<>();
        for (int i = 1; i <= 500; i++) {
            ObservableList<Number> sales = FXCollections.observableArrayList();
            int value = 40 + random.nextInt(60);
            for (int month = 0; month < 12; month++) {
                value = Math.max(5, value + random.nextInt(31) - 14);
                sales.add(value);
            }
            table.getItems().add(new Product("Product " + i, sales));
        }

        RXTableColumn<Product, ObservableList<Number>> trend = column("Last 12 months", 200.0, Product::sales);
        trend.setCellFactory(column -> new TrendCell());
        trend.setSortable(false);
        table.getColumns().addAll(column("Product", 160.0, Product::name), trend,
                column("This month", 110.0, Product::last));

        StackPane root = new StackPane(table);
        root.setPadding(new Insets(20.0));
        stage.setScene(new Scene(root, 540.0, 460.0));
        stage.setTitle("RXSparkline");
        stage.show();
    }

    private static <T> RXTableColumn<Product, T> column(String text, double width, Function<Product, T> value) {
        RXTableColumn<Product, T> column = new RXTableColumn<>(text);
        column.setCellValueFactory(features -> new ReadOnlyObjectWrapper<>(value.apply(features.getValue())));
        column.setPrefWidth(width);
        return column;
    }

    // One sparkline per cell: it shows the list of the row that the cell is used for.
    private static final class TrendCell extends RXTableCell<Product, ObservableList<Number>> {

        private final RXSparkline sparkline = new RXSparkline();

        private TrendCell() {
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            sparkline.setType(RXSparkline.Type.AREA);
            sparkline.setPrefSize(180.0, 24.0);
        }

        @Override
        protected void updateItem(ObservableList<Number> sales, boolean empty) {
            super.updateItem(sales, empty);
            sparkline.setData(sales);
            setGraphic(empty ? null : sparkline);
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
