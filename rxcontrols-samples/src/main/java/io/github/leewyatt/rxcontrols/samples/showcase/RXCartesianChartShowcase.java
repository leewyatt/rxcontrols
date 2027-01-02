package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.chart.RXBarSeries;
import io.github.leewyatt.rxcontrols.chart.RXCartesianChart;
import io.github.leewyatt.rxcontrols.chart.RXCartesianSeries;
import io.github.leewyatt.rxcontrols.chart.RXLineSeries;
import io.github.leewyatt.rxcontrols.chart.RXRangeSeries;
import io.github.leewyatt.rxcontrols.chart.RXValueAxis;
import io.github.leewyatt.rxcontrols.chart.RXWaterfallSeries;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.paint.Color;
import javafx.util.Duration;

import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.stream.IntStream;

/**
 * Showcase for {@link RXCartesianChart}: bars, lines, areas, ranges and waterfalls, alone, stacked or
 * mixed. The panel covers the orientation, the bars, the lines, the waterfall, both axes, moving data and
 * what all charts share.
 */
public class RXCartesianChartShowcase extends ChartShowcase<RXCartesianSeries, RXCartesianChart> {

    private enum Kind {
        MIXED("Bars and line"), BARS("Bars"), STACKED_BARS("Stacked bars"), LINES("Lines"),
        STACKED_AREAS("Stacked areas"), RANGES("Ranges"), DUMBBELLS("Ranges with two ends"),
        RANGE_AREA("Range area and line"),
        WATERFALL("Waterfall");

        private final String label;

        Kind(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static final int CATEGORIES = 12;

    private final ChoiceBox<Kind> kind = new ChoiceBox<>();
    private final CheckBox valueLabels = seriesSwitch("Value labels", false);
    private final CheckBox smooth = seriesSwitch("Smooth", true);
    private final CheckBox symbols = seriesSwitch("Symbols", true);
    private final CheckBox areas = seriesSwitch("Areas", false);
    private final CheckBox dashed = seriesSwitch("Dashed", false);
    private final CheckBox connectors = seriesSwitch("Connectors", true);
    private final Timeline stream = new Timeline(new KeyFrame(Duration.seconds(1.0), event -> moveOn()));
    private int last = CATEGORIES;

    /**
     * Creates the showcase.
     */
    public RXCartesianChartShowcase() {
        super(new RXCartesianChart(), "Lines, areas, bars, ranges and waterfalls over common categories");
        IntStream.rangeClosed(1, CATEGORIES).forEach(i -> chart.getCategories().add("#" + i));
        stream.setCycleCount(Animation.INDEFINITE);
        kind.getItems().setAll(Kind.values());
        kind.valueProperty().addListener((obs, old, value) -> showKind(value));
        kind.setValue(Kind.MIXED);
    }

    @Override
    List<Section> chartSections() {
        ToggleButton move = new ToggleButton("A new value every second");
        move.selectedProperty().addListener((obs, was, selected) -> {
            if (selected) {
                stream.play();
            } else {
                stream.stop();
            }
        });
        // The data stands still while the page is not shown.
        chart.sceneProperty().addListener((obs, old, scene) -> move.setSelected(move.isSelected() && scene != null));
        return List.of(
                section("Series", createGrid(
                        row("Kind", kind),
                        row("Orientation", choice(chart.orientationProperty(), Orientation.values())),
                        row(valueLabels),
                        row(move))),
                section("Lines", createGrid(
                        row(smooth),
                        row(symbols),
                        row(areas),
                        row(dashed))),
                section("Bars", createGrid(
                        number("Widest", chart.maxBarWidthProperty(), 2.0, 80.0, "%.0f px"),
                        number("Gap", chart.barGapProperty(), 0.0, 20.0, "%.0f px"),
                        number("Corners", chart.barRadiusProperty(), 0.0, 20.0, "%.0f px"))),
                section("Waterfall", createGrid(
                        row(connectors),
                        row("Color of an increase",
                                waterfallColor("#0bab98", RXWaterfallSeries::setIncreaseColor)),
                        row("Color of a decrease",
                                waterfallColor("#f57c41", RXWaterfallSeries::setDecreaseColor)))),
                section("Value axis", axisGrid(chart.getValueAxis())),
                section("Secondary axis", axisGrid(chart.getSecondaryAxis())),
                section("Grid and categories", createGrid(
                        row(checkBox("Grid lines", chart.gridLinesVisibleProperty())),
                        row(checkBox("Category names", chart.categoryLabelsVisibleProperty())))));
    }

    private Node axisGrid(RXValueAxis axis) {
        TextField label = new TextField();
        axis.labelProperty().bind(label.textProperty());
        return createGrid(
                row("Label", label),
                row(checkBox("Range of the values (autoRanging)", axis.autoRangingProperty())),
                row(checkBox("Starts at zero", axis.forceZeroInRangeProperty())),
                number("Lower bound", axis.lowerBoundProperty(), -100.0, 100.0, "%.0f"),
                number("Upper bound", axis.upperBoundProperty(), 0.0, 400.0, "%.0f"),
                number("Tick unit (0 = auto)", axis.tickUnitProperty(), 0.0, 100.0, "%.0f"),
                row(checkBox("Tick labels", axis.tickLabelsVisibleProperty())));
    }

    private CheckBox seriesSwitch(String text, boolean initial) {
        CheckBox checkBox = new CheckBox(text);
        checkBox.setSelected(initial);
        checkBox.selectedProperty().addListener(observable -> chart.getData().forEach(this::applySwitches));
        return checkBox;
    }

    // Until a color is chosen the series has those of the theme.
    private ColorPicker waterfallColor(String color, BiConsumer<RXWaterfallSeries, Color> setter) {
        ColorPicker colorPicker = new ColorPicker(Color.web(color));
        colorPicker.setOnAction(event -> chart.getData().forEach(series -> {
            if (series instanceof RXWaterfallSeries waterfall) {
                setter.accept(waterfall, colorPicker.getValue());
            }
        }));
        return colorPicker;
    }

    private void applySwitches(RXCartesianSeries series) {
        series.setValueLabelsVisible(valueLabels.isSelected());
        if (series instanceof RXLineSeries line) {
            line.setSmooth(smooth.isSelected());
            line.setSymbolsVisible(symbols.isSelected());
            line.setAreaVisible(areas.isSelected());
            line.setDashed(dashed.isSelected());
        } else if (series instanceof RXRangeSeries range) {
            range.setSmooth(smooth.isSelected());
        } else if (series instanceof RXWaterfallSeries waterfall) {
            waterfall.setConnectorsVisible(connectors.isSelected());
        }
    }

    // ==================== Data ====================

    private void showKind(Kind value) {
        chart.getData().clear();
        areas.setSelected(value == Kind.STACKED_AREAS);
        // The bars of one waterfall are read from left to right; three of them side by side are not.
        List<String> names = switch (value) {
            case WATERFALL -> List.of("One");
            case RANGE_AREA -> List.of("Range", "Middle");
            default -> List.of("One", "Two", "Three");
        };
        for (String name : names) {
            RXCartesianSeries series = create(value, name, chart.getData().size());
            applySwitches(series);
            chart.getData().add(series);
        }
    }

    private RXCartesianSeries create(Kind value, String name, int position) {
        int count = chart.getCategories().size();
        switch (value) {
            case LINES:
                return new RXLineSeries(name, values(count));
            case STACKED_AREAS:
                RXLineSeries area = new RXLineSeries(name, values(count));
                area.setStackGroup("all");
                return area;
            case STACKED_BARS:
                RXBarSeries stacked = new RXBarSeries(name, values(count));
                stacked.setStackGroup("all");
                return stacked;
            case RANGES:
            case DUMBBELLS:
                RXRangeSeries range = new RXRangeSeries(name);
                range.setShape(value == Kind.RANGES ? RXRangeSeries.Shape.BAR : RXRangeSeries.Shape.DUMBBELL);
                change(range, count);
                return range;
            case RANGE_AREA:
                if (position > 0) {
                    return new RXLineSeries(name, middle().toArray(Number[]::new));
                }
                RXRangeSeries band = new RXRangeSeries(name);
                band.setShape(RXRangeSeries.Shape.AREA);
                change(band, count);
                return band;
            case WATERFALL:
                RXWaterfallSeries waterfall = new RXWaterfallSeries(name, changes(count));
                waterfall.getTotalIndices().add(count - 1);
                return waterfall;
            case MIXED:
                if (position == 2) {
                    RXLineSeries line = new RXLineSeries(name, values(count));
                    line.setSecondaryAxis(true);
                    return line;
                }
                return new RXBarSeries(name, values(count));
            default:
                return new RXBarSeries(name, values(count));
        }
    }

    @Override
    RXCartesianSeries newElement(String name) {
        RXCartesianSeries series = create(kind.getValue(), name, chart.getData().size());
        applySwitches(series);
        return series;
    }

    @Override
    void change(RXCartesianSeries element) {
        if (element instanceof RXRangeSeries range) {
            change(range, chart.getCategories().size());
        } else if (element instanceof RXWaterfallSeries) {
            element.getValues().setAll(changes(element.getValues().size()));
        } else if (kind.getValue() == Kind.RANGE_AREA) {
            element.getValues().setAll(middle());
        } else {
            element.getValues().setAll(values(element.getValues().size()));
        }
    }

    /** Returns steps up and down that end at a total. */
    private Number[] changes(int count) {
        Number[] changes = Arrays.stream(values(count)).map(value -> value.intValue() - 45).toArray(Number[]::new);
        changes[0] = 150;
        changes[count - 1] = null;
        return changes;
    }

    private void change(RXRangeSeries range, int count) {
        List<Number> low = Arrays.asList(values(count));
        range.getLowValues().setAll(low);
        range.getValues().setAll(low.stream()
                .map(value -> (Number) (value.doubleValue() + 10 + random.nextInt(60))).toList());
    }

    /** Returns the middle of the band, which is the first series. */
    private List<Number> middle() {
        if (chart.getData().isEmpty() || !(chart.getData().get(0) instanceof RXRangeSeries band)) {
            return List.of(values(chart.getCategories().size()));
        }
        return IntStream.range(0, band.getValues().size())
                .mapToObj(i -> (Number) ((band.getLowValues().get(i).doubleValue()
                        + band.getValues().get(i).doubleValue()) / 2.0))
                .toList();
    }

    /** Drops the first category and appends one, as live data does. */
    private void moveOn() {
        chart.getCategories().remove(0);
        chart.getCategories().add("#" + ++last);
        for (RXCartesianSeries series : chart.getData()) {
            Number next = values(1)[0];
            if (series instanceof RXRangeSeries range) {
                range.getLowValues().remove(0);
                range.getLowValues().add(next.doubleValue() - 30.0);
            }
            series.getValues().remove(0);
            if (series instanceof RXWaterfallSeries) {
                // The change before the total is the new one.
                series.getValues().add(series.getValues().size() - 1, next.intValue() - 45);
            } else if (kind.getValue() == Kind.RANGE_AREA && series instanceof RXLineSeries) {
                series.getValues().setAll(middle());
            } else {
                series.getValues().add(next);
            }
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
