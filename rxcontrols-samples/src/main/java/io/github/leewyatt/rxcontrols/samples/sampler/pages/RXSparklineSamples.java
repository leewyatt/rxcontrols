package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXSegmentedControl;
import io.github.leewyatt.rxcontrols.RXSegmentedItem;
import io.github.leewyatt.rxcontrols.RXTableCell;
import io.github.leewyatt.rxcontrols.RXTableColumn;
import io.github.leewyatt.rxcontrols.RXTableView;
import io.github.leewyatt.rxcontrols.chart.RXSparkline;
import io.github.leewyatt.rxcontrols.utils.RXFormat;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.text.NumberFormat;
import java.util.List;
import java.util.Random;
import java.util.function.Function;
import java.util.stream.IntStream;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.ChartKit.sized;

/**
 * The RXSparkline page: figures of a business with their course, a table with a sparkline in each of its
 * rows, the three types, and a load that moves on every second.
 */
public final class RXSparklineSamples {

    private static final String STYLESHEET =
            RXSparklineSamples.class.getResource("rx-sparkline-samples.css").toExternalForm();

    private record Product(String name, ObservableList<Number> sales) {

        Number last() {
            return sales.get(sales.size() - 1);
        }
    }

    private RXSparklineSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the life of the page, which the live data follows
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return ChartKit.withEntrances(life, new SampleContent(
                example("RXSparkline.description"),
                List.of(
                        SampleCard.canvas(example("RXSparkline.figures.title"),
                                example("RXSparkline.figures.hint"),
                                figures()),
                        SampleCard.medium(example("RXSparkline.table.title"),
                                example("RXSparkline.table.hint"),
                                table()),
                        SampleCard.medium(example("RXSparkline.types.title"),
                                example("RXSparkline.types.hint"),
                                types()),
                        SampleCard.canvas(example("RXSparkline.liveData.title"),
                                example("RXSparkline.liveData.hint"),
                                liveData(life))),
                STYLESHEET));
    }

    // ==================== Figures ====================

    private static Node figures() {
        HBox row = new HBox(16.0,
                figure("common.revenue", true, 64, 71, 66, 78, 82, 80, 91, 88, 97, 104, 101, 112),
                figure("ChartKit.orders", true, 310, 298, 342, 351, 330, 376, 368, 402, 395, 421, 440, 452),
                figure("ChartKit.refunds", false, 19, 22, 18, 21, 24, 20, 26, 25, 29, 27, 32, 31));
        row.getChildren().forEach(card -> HBox.setHgrow(card, Priority.ALWAYS));
        return row;
    }

    private static Node figure(String key, boolean good, Number... values) {
        Label name = new Label(ui(key));
        name.getStyleClass().add("name");
        Label value = new Label(NumberFormat.getIntegerInstance().format(values[values.length - 1]));
        value.getStyleClass().add("value");
        double change = values[values.length - 1].doubleValue() / values[0].doubleValue() - 1.0;
        Label trend = new Label((change > 0.0 ? "+" : "") + RXFormat.percent(change));
        trend.getStyleClass().add("trend");
        HBox numbers = new HBox(8.0, value, trend);
        numbers.setAlignment(Pos.BASELINE_LEFT);

        RXSparkline sparkline = new RXSparkline(values);
        sparkline.setType(RXSparkline.Type.AREA);
        VBox card = new VBox(6.0, name, numbers, sized(sparkline, 160.0, 44.0));
        card.getStyleClass().addAll("figure", good ? "good" : "bad");
        return card;
    }

    // ==================== Table ====================

    private static Node table() {
        Random random = new Random(7);
        RXTableView<Product> table = new RXTableView<>();
        IntStream.rangeClosed(1, 500).forEach(i -> table.getItems().add(
                new Product(ui("common.product") + " " + i, course(random, 12))));
        RXTableColumn<Product, ObservableList<Number>> trend = column("ChartKit.lastTwelveMonths", 170.0,
                Product::sales);
        trend.setCellFactory(column -> new TrendCell());
        trend.setSortable(false);
        table.getColumns().addAll(List.of(column("common.product", 130.0, Product::name), trend,
                column("ChartKit.thisMonth", 120.0, Product::last)));
        return sized(table, 440.0, 320.0);
    }

    private static <T> RXTableColumn<Product, T> column(String key, double width, Function<Product, T> value) {
        RXTableColumn<Product, T> column = new RXTableColumn<>(ui(key));
        column.setCellValueFactory(features -> new ReadOnlyObjectWrapper<>(value.apply(features.getValue())));
        column.setPrefWidth(width);
        return column;
    }

    // A number that rises and falls by up to 15.
    private static ObservableList<Number> course(Random random, int count) {
        ObservableList<Number> list = FXCollections.observableArrayList();
        int value = 30 + random.nextInt(50);
        for (int i = 0; i < count; i++) {
            value = Math.max(5, Math.min(100, value + random.nextInt(31) - 15));
            list.add(value);
        }
        return list;
    }

    // Lives as long as the table and shows the list of one row after the other.
    private static final class TrendCell extends RXTableCell<Product, ObservableList<Number>> {

        private final RXSparkline sparkline = sized(new RXSparkline(), 150.0, 24.0);

        private TrendCell() {
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        }

        @Override
        protected void updateItem(ObservableList<Number> sales, boolean empty) {
            super.updateItem(sales, empty);
            sparkline.setData(sales);
            setGraphic(empty ? null : sparkline);
        }
    }

    // ==================== Types ====================

    private static Node types() {
        RXSparkline sparkline = new RXSparkline(24, 31, 28, 42, 38, 55, 47, 61, 52, 68, 59, 73);
        sparkline.setExtremePointsVisible(true);
        RXSegmentedControl<RXSparkline.Type> type = new RXSegmentedControl<>();
        type.getItems().addAll(List.of(
                RXSegmentedItem.of(RXSparkline.Type.LINE, ui("ChartKit.line")),
                RXSegmentedItem.of(RXSparkline.Type.AREA, ui("ChartKit.area")),
                RXSegmentedItem.of(RXSparkline.Type.BAR, ui("ChartKit.bars"))));
        type.valueProperty().bindBidirectional(sparkline.typeProperty());
        VBox box = new VBox(28.0, sized(sparkline, 260.0, 72.0), type);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    // ==================== Live data ====================

    private static Node liveData(SampleLifecycle life) {
        Random random = new Random(9);
        RXSparkline load = new RXSparkline(course(random, 60));
        load.setType(RXSparkline.Type.AREA);
        load.setAutoRanging(false);
        load.setUpperBound(100.0);
        Label value = new Label();
        value.getStyleClass().add("load");
        value.textProperty().bind(Bindings.createStringBinding(
                () -> ChartKit.percent(load.getData().get(load.getData().size() - 1)), load.getData()));
        Timeline clock = new Timeline(new KeyFrame(Duration.seconds(1.0), event -> {
            double last = load.getData().get(load.getData().size() - 1).doubleValue();
            // One change, so that the list is never without its last value.
            load.getData().add(Math.max(5.0, Math.min(100.0, last + random.nextInt(31) - 15)));
            load.getData().remove(0);
        }));
        clock.setCycleCount(Animation.INDEFINITE);
        life.playWhileShown(clock);
        HBox row = new HBox(16.0, value, sized(load, 480.0, 56.0));
        HBox.setHgrow(load, Priority.ALWAYS);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }
}
