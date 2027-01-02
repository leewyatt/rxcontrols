package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.RXSwitchButton;
import io.github.leewyatt.rxcontrols.chart.RXBarSeries;
import io.github.leewyatt.rxcontrols.chart.RXBulletChart;
import io.github.leewyatt.rxcontrols.chart.RXBulletItem;
import io.github.leewyatt.rxcontrols.chart.RXCartesianChart;
import io.github.leewyatt.rxcontrols.chart.RXCartesianSeries;
import io.github.leewyatt.rxcontrols.chart.RXChart;
import io.github.leewyatt.rxcontrols.chart.RXChartElement;
import io.github.leewyatt.rxcontrols.chart.RXChartItem;
import io.github.leewyatt.rxcontrols.chart.RXChartLink;
import io.github.leewyatt.rxcontrols.chart.RXChartSeries;
import io.github.leewyatt.rxcontrols.chart.RXChordChart;
import io.github.leewyatt.rxcontrols.chart.RXDonutChart;
import io.github.leewyatt.rxcontrols.chart.RXFunnelChart;
import io.github.leewyatt.rxcontrols.chart.RXGauge;
import io.github.leewyatt.rxcontrols.chart.RXHeatmapChart;
import io.github.leewyatt.rxcontrols.chart.RXLineSeries;
import io.github.leewyatt.rxcontrols.chart.RXRadarChart;
import io.github.leewyatt.rxcontrols.chart.RXRadialBarChart;
import io.github.leewyatt.rxcontrols.chart.RXRangeSeries;
import io.github.leewyatt.rxcontrols.chart.RXRoseChart;
import io.github.leewyatt.rxcontrols.chart.RXSankeyChart;
import io.github.leewyatt.rxcontrols.chart.RXSparkline;
import io.github.leewyatt.rxcontrols.chart.RXStreamChart;
import io.github.leewyatt.rxcontrols.chart.RXTreemapChart;
import io.github.leewyatt.rxcontrols.chart.RXWaterfallSeries;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

/**
 * The chart controls side by side, as on a dashboard. New values move from the shown ones, and
 * the switch turns the dashboard dark: the colors of the charts follow.
 */
public class ChartGalleryDemo extends Application {

    private static final String DARK =
            "-fx-base: #1b2030; -fx-background: #0e1118; -fx-control-inner-background: #161a24;";
    private static final double CARD_WIDTH = 380.0;
    private static final double CARD_HEIGHT = 300.0;

    private final Random random = new Random(5);
    private final List<RXChart<?>> charts = new ArrayList<>();
    private final List<RXSparkline> sparklines = new ArrayList<>();
    private final RXGauge gauge = new RXGauge(76);
    private final TilePane cards = new TilePane(16.0, 16.0);

    @Override
    public void start(Stage stage) {
        cards.setPadding(new Insets(16.0));
        cards.setPrefColumns(3);
        cards.setAlignment(Pos.TOP_CENTER);
        fillCards();

        BorderPane root = new BorderPane();
        Button change = new Button("New values");
        change.setOnAction(event -> changeValues());
        Button replay = new Button("Replay");
        replay.setOnAction(event -> {
            charts.forEach(RXChart::playEntrance);
            sparklines.forEach(RXSparkline::playEntrance);
            gauge.playEntrance();
        });
        RXSwitchButton dark = new RXSwitchButton("Dark");
        dark.selectedProperty().addListener((obs, was, selected) -> root.setStyle(selected ? DARK : ""));
        HBox bar = new HBox(12.0, change, replay, dark);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(12.0, 16.0, 12.0, 16.0));

        ScrollPane scrollPane = new ScrollPane(cards);
        scrollPane.setFitToWidth(true);
        root.setTop(bar);
        root.setCenter(scrollPane);
        stage.setScene(new Scene(root, 1240.0, 780.0));
        stage.setTitle("Charts");
        stage.show();
    }

    private void fillCards() {
        RXDonutChart donut = new RXDonutChart(items("Direct", 5200, "Search", 3300, "Social", 2400, "Other", 1600));
        donut.setTotalText("Visits");
        add("Traffic sources", donut);

        RXRadialBarChart radial = new RXRadialBarChart(
                items("Compute", 86, "Memory", 72, "Storage", 61, "Network", 43));
        radial.setValueTextFactory(value -> value.intValue() + "%");
        add("Resources", radial);

        RXLineSeries current = new RXLineSeries("This month", 32, 45, 39, 56, 71, 53, 62, 86, 72, 95, 88, 109, 98);
        current.setAreaVisible(true);
        RXLineSeries former = new RXLineSeries("Last month", 16, 24, 21, 35, 29, 42, 33, 54, 49, 64, 50, 70, 69);
        former.setDashed(true);
        add("Trend", cartesian("1 2 3 4 5 6 7 8 9 10 11 12 13", current, former));

        RXBarSeries visits = new RXBarSeries("Visits", 43, 59, 48, 76, 68, 89, 82, 64, 79, 93);
        RXLineSeries rate = new RXLineSeries("Conversion", 11, 23, 19, 27, 21, 32, 27, 35, 29, 38);
        rate.setSecondaryAxis(true);
        rate.setSymbolsVisible(true);
        rate.setValueTextFactory(value -> value.intValue() + "%");
        add("Visits and conversion", cartesian("Jan Feb Mar Apr May Jun Jul Aug Sep Oct", visits, rate));

        String days = "Mon Tue Wed Thu Fri Sat Sun";
        add("New and returning", cartesian(days, new RXBarSeries("New", 45, 69, 57, 87, 73, 96, 83),
                new RXBarSeries("Returning", 29, 42, 36, 51, 58, 60, 47)));

        add("Revenue", cartesian("Jan Feb Mar Apr May Jun Jul Aug Sep Oct Nov Dec",
                stacked("Plans", 22, 18, 24, 19, 31, 29, 37, 34, 45, 48, 42, 55),
                stacked("Shop", 9, 16, 15, 28, 19, 28, 22, 20, 29, 24, 36, 31),
                stacked("Service", 10, 16, 11, 16, 17, 11, 10, 23, 17, 10, 14, 22)));

        RXRadarChart radar = new RXRadarChart(new RXChartSeries("Design A", 92, 68, 82, 64, 90, 70),
                new RXChartSeries("Design B", 55, 88, 55, 82, 48, 88));
        radar.getCategories().setAll("Speed", "Usability", "Stability", "Growth", "Compatibility", "Upkeep");
        radar.setMaxValue(100.0);
        add("Designs", radar);

        RXHeatmapChart heatmap = new RXHeatmapChart();
        for (String day : days.split(" ")) {
            heatmap.getData().add(new RXChartSeries(day, IntStream.range(0, 14)
                    .mapToObj(week -> (Number) random.nextInt(100)).toArray(Number[]::new)));
        }
        IntStream.rangeClosed(1, 14).forEach(week -> heatmap.getCategories().add("W" + week));
        add("Activity", heatmap);

        RXTreemapChart treemap = new RXTreemapChart(
                items("East", 40, "South", 24, "North", 16, "West", 10, "Center", 6, "Other", 4));
        add("Sales by region", treemap);

        gauge.setCaption("Goal reached");
        gauge.setValueTextFactory(value -> value.intValue() + "%");
        addCard("Goal", gauge);

        RXBulletChart bullet = new RXBulletChart(new RXBulletItem("Direct sales", 92, 88),
                new RXBulletItem("Online shop", 82, 76), new RXBulletItem("Retail", 68, 83),
                new RXBulletItem("Partners", 56, 62), new RXBulletItem("Other", 35, 57));
        bullet.setMaxValue(100.0);
        add("Targets", bullet);

        add("Temperature", cartesian(days, new RXRangeSeries("Temperature", List.of(8, 15, 23, 18, 9, 21, 14),
                List.of(33, 48, 54, 44, 39, 58, 50))));

        RXRangeSeries band = new RXRangeSeries("P10\u2013P90", List.of(42, 39, 41, 62, 84, 66, 47),
                List.of(118, 104, 121, 214, 316, 221, 137));
        band.setShape(RXRangeSeries.Shape.AREA);
        RXCartesianChart latency = cartesian(days, band, new RXLineSeries("Median", 71, 64, 69, 112, 158, 117, 79));
        latency.setValueTextFactory(value -> value.intValue() + " ms");
        latency.setStyle("-rx-chart-color-2: -rx-chart-color-1;");
        add("Response times", latency);

        RXWaterfallSeries profit = new RXWaterfallSeries("Profit", 820, -240, -190, 110, -95, null);
        profit.getTotalIndices().addAll(List.of(0, 5));
        profit.setValueLabelsVisible(true);
        RXCartesianChart steps = cartesian("Sales Goods Staff Other Taxes Profit", profit);
        steps.setLegendVisible(false);
        add("From sales to profit", steps);

        add("Orders", new RXFunnelChart(
                items("Visits", 12000, "Product pages", 8640, "Carts", 4210, "Checkouts", 2380, "Orders", 1905)));

        add("Busy days", new RXRoseChart(
                items("Mon", 43, "Tue", 59, "Wed", 48, "Thu", 76, "Fri", 68, "Sat", 89, "Sun", 34)));

        RXStreamChart stream = new RXStreamChart(new RXChartSeries("Pop", 28, 52, 92, 60, 30, 62, 90),
                new RXChartSeries("Rock", 40, 46, 26, 48, 56, 32, 28),
                new RXChartSeries("Electronic", 12, 26, 68, 96, 40, 20, 16),
                new RXChartSeries("Jazz", 26, 14, 8, 18, 30, 24, 14));
        stream.getCategories().setAll(days.split(" "));
        add("Music", stream);

        add("Energy", new RXSankeyChart(new RXChartLink("Solar", "Power", 38), new RXChartLink("Wind", "Power", 52),
                new RXChartLink("Gas", "Power", 34), new RXChartLink("Gas", "Heat", 46),
                new RXChartLink("Power", "Industry", 70), new RXChartLink("Power", "Homes", 54),
                new RXChartLink("Heat", "Homes", 46)));

        add("Passengers", new RXChordChart(new RXChartLink("Paris", "London", 118),
                new RXChartLink("London", "Paris", 104), new RXChartLink("Madrid", "Paris", 71),
                new RXChartLink("London", "Berlin", 55), new RXChartLink("Berlin", "Madrid", 27)));

        VBox figures = new VBox(14.0, figure("Visits", RXSparkline.Type.AREA), figure("Orders", RXSparkline.Type.LINE),
                figure("Refunds", RXSparkline.Type.BAR));
        figures.setAlignment(Pos.CENTER);
        addCard("At a glance", figures);
    }

    private Region figure(String name, RXSparkline.Type type) {
        RXSparkline sparkline = new RXSparkline(IntStream.range(0, 12)
                .mapToObj(i -> (Number) (30 + 4 * i + random.nextInt(30))).toArray(Number[]::new));
        sparkline.setType(type);
        sparkline.setPrefSize(200.0, 48.0);
        sparklines.add(sparkline);
        Label label = new Label(name);
        label.setPrefWidth(80.0);
        HBox row = new HBox(16.0, label, sparkline);
        HBox.setHgrow(sparkline, Priority.ALWAYS);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private static RXChartItem[] items(Object... namesAndValues) {
        return IntStream.range(0, namesAndValues.length / 2)
                .mapToObj(i -> new RXChartItem((String) namesAndValues[2 * i], (Integer) namesAndValues[2 * i + 1]))
                .toArray(RXChartItem[]::new);
    }

    private static RXLineSeries stacked(String name, Number... values) {
        RXLineSeries series = new RXLineSeries(name, values);
        series.setAreaVisible(true);
        series.setStackGroup("all");
        return series;
    }

    private static RXCartesianChart cartesian(String categories, RXCartesianSeries... series) {
        RXCartesianChart chart = new RXCartesianChart(series);
        chart.getCategories().setAll(categories.split(" "));
        return chart;
    }

    private void add(String title, RXChart<?> chart) {
        charts.add(chart);
        addCard(title, chart);
    }

    private void addCard(String title, Region chart) {
        Label heading = new Label(title);
        heading.setStyle("-fx-font-weight: bold;");
        VBox card = new VBox(10.0, heading, chart);
        VBox.setVgrow(chart, Priority.ALWAYS);
        card.setPadding(new Insets(14.0));
        card.setPrefSize(CARD_WIDTH, CARD_HEIGHT);
        // The charts choose their colors for the background they are told.
        card.setStyle("-fx-background: -fx-control-inner-background; -fx-background-color: -fx-background;"
                + "-fx-background-radius: 12px;");
        cards.getChildren().add(card);
    }

    // ==================== New values ====================

    private void changeValues() {
        for (RXChart<?> chart : charts) {
            for (RXChartElement element : chart.getData()) {
                if (element instanceof RXChartItem item) {
                    item.setValue(changed(item.getValue()));
                } else if (element instanceof RXChartLink link) {
                    link.setValue(changed(link.getValue()));
                } else if (element instanceof RXChartSeries series) {
                    series.getValues().replaceAll(this::changed);
                }
            }
        }
        sparklines.forEach(sparkline -> sparkline.getData().replaceAll(this::changed));
        gauge.setValue(20.0 + random.nextInt(80));
    }

    // Up to a quarter more or less, in whole numbers.
    private Double changed(Number value) {
        return value == null ? null : Math.rint(value.doubleValue() * (0.75 + random.nextDouble() / 2.0));
    }

    public static void main(String[] args) {
        launch(args);
    }
}
