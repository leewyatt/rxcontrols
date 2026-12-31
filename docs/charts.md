# Charts

[← Back to README](../README.md#guides) · English | [中文](zh/charts.md)

The `io.github.leewyatt.rxcontrols.chart` package contains twelve charts, a gauge, a sparkline and their data models. The charts extend the JavaFX `Chart`, so the title, `titleSide`, `legendSide`, `legendVisible` and `animated` are the ones you know, and they add a tooltip, a legend that hides and shows data, and one transition for every change. `RXGauge` and `RXSparkline` are controls of their own.

| To show | Use |
|---|---|
| Shares of a whole, a few of them | `RXDonutChart` |
| Shares of a whole, many of them | `RXTreemapChart` |
| Amounts that come round again, such as by month or by wind direction | `RXRoseChart` |
| Change over time, or amounts by category | `RXCartesianChart` with `RXLineSeries`, `RXBarSeries` and `RXRangeSeries` |
| The spread around a line, such as percentiles or a forecast | `RXCartesianChart` with an `RXRangeSeries` of the shape `AREA` |
| How the parts of a whole come and go over time | `RXStreamChart` |
| The steps from one total to the next | `RXCartesianChart` with `RXWaterfallSeries` |
| Peaks and quiet times in a table of values | `RXHeatmapChart` |
| A few things in several respects | `RXRadarChart` |
| Values against their targets | `RXBulletChart` |
| What is lost from stage to stage of a process | `RXFunnelChart` |
| How amounts flow from stage to stage, split and join | `RXSankeyChart` |
| How strongly a few things are connected with each other | `RXChordChart` |
| A few percentages, compactly | `RXRadialBarChart` |
| A single value between two bounds | `RXGauge` |
| A course next to a figure or in a table cell | `RXSparkline` |

The x axis of `RXCartesianChart` has categories: values stand at equal distances, and dates are names like any other. For scatter and bubble plots and for an x axis of numbers, use the charts of JavaFX.

## Data

Charts of single values take items, charts of rows take series and categories, and charts of connections take [links](#sankey-and-chord):

```java
RXDonutChart sources = new RXDonutChart(
        new RXChartItem("Direct", 5200),
        new RXChartItem("Search", 3300),
        new RXChartItem("Social", 2400));
sources.setTotalText("Visits");

RXLineSeries orders = new RXLineSeries("Orders", 32, 45, 39, 56, 71, 53);
orders.setAreaVisible(true);
RXCartesianChart trend = new RXCartesianChart(orders);
trend.getCategories().setAll("Jan", "Feb", "Mar", "Apr", "May", "Jun");
```

Change the items, the values or the lists whenever new data arrives. All changes made before the next layout become one movement, and a change during a movement goes on from where the chart is:

```java
sources.getData().get(0).setValue(6100);
sources.getData().add(new RXChartItem("Mail", 900));
orders.getValues().setAll(40, 42, 51, 60, 66, 70);
```

A `null` in a series is a missing value: a line has a gap there, a heatmap no cell. `setAnimated(false)` turns the movement off and `animationDuration` sets its length.

## Lines, bars and ranges in one chart

`RXCartesianChart` mixes its series freely. A series with `secondaryAxis` is measured on a second axis at the opposite side, and series with the same `stackGroup` are piled up:

```java
RXBarSeries visits = new RXBarSeries("Visits", 43, 59, 48, 76);
RXLineSeries rate = new RXLineSeries("Conversion", 11, 23, 19, 27);
rate.setSecondaryAxis(true);
rate.setValueTextFactory(value -> value.intValue() + "%");

RXCartesianChart chart = new RXCartesianChart(visits, rate);
chart.getCategories().setAll("Q1", "Q2", "Q3", "Q4");
```

`setOrientation(Orientation.HORIZONTAL)` turns the chart on its side, which leaves more room for long category names. The range of an axis follows the values. To fix it, turn `autoRanging` off:

```java
chart.getValueAxis().setAutoRanging(false);
chart.getValueAxis().setUpperBound(100);
```

`RXRangeSeries` draws from a low to a high value, such as the temperatures of a day.

### Range areas

With the shape `AREA` the ranges become one band, for example around a median. Bands are always drawn below the lines:

```java
RXRangeSeries band = new RXRangeSeries("P10–P90",
        List.of(42, 39, 48, 78, 73, 58),     // low
        List.of(118, 104, 156, 287, 262, 178)); // high
band.setShape(RXRangeSeries.Shape.AREA);
RXLineSeries median = new RXLineSeries("Median", 71, 64, 84, 146, 134, 98);

RXCartesianChart times = new RXCartesianChart(band, median);
times.getCategories().setAll("00:00", "04:00", "08:00", "12:00", "16:00", "20:00");
times.setStyle("-rx-chart-color-2: -rx-chart-color-1;"); // the line in the color of its band
```

The chart draws the bounds it is given, so percentiles and intervals are computed by the application. The edges are curves; `setSmooth(false)` makes them straight. A missing bound leaves a gap: write `null` for it, in `Arrays.asList(...)`, because `List.of(...)` does not accept `null`.

### Waterfalls

The values of an `RXWaterfallSeries` are changes: each bar starts where the one before it ended. The categories in `totalIndices` show the total instead and need no value. With a value they start from it, such as an opening balance:

```java
RXWaterfallSeries profit = new RXWaterfallSeries("Profit", 820, -240, -190, 110, -95, null);
profit.getTotalIndices().add(0);
profit.getTotalIndices().add(5);

RXCartesianChart chart = new RXCartesianChart(profit);
chart.getCategories().setAll("Sales", "Material", "Staff", "Services", "Taxes", "Profit");
```

The totals have the color of the series, increases and decreases have two of the theme. Color-blind readers can tell the three apart, which red and green would not allow.

### Live data

Remove the first categories and values and add new ones at the end. The chart notices this and moves on sideways:

```java
chart.getCategories().remove(0);
chart.getCategories().add("12:31");
load.getValues().remove(0);
load.getValues().add(57);
```

In a Sankey or chord chart, set the new `value` of the links you have, or replace them all with the result of a new query. A link between the same two nodes moves from the old value to the new one. If there are several links from one node to another, keep the objects; new ones close and open again.

Update on the JavaFX application thread, and stop your timer when the chart is no longer shown.

## Texts and clicks

`valueTextFactory` formats the values in the tooltip, in labels and in the middle of a ring. The ticks of an axis have a format of their own, `tickLabelFormatter`; the values of its series follow it as long as they have no `valueTextFactory`. `onAction` tells which item or value was clicked, for example to open its details:

```java
sources.setValueTextFactory(value -> "%.1fk".formatted(value.doubleValue() / 1000));
sources.setOnAction(event -> {
    if (event.getElement() instanceof RXChartItem item) {
        openDetails(item.getName());
    }
});
```

A click on an entry of the legend hides or shows its data. `setLegendToggleEnabled(false)` turns that off, and `visible` does the same from code. The legends of `RXHeatmapChart` and `RXBulletChart` only explain the picture.

## Colors

The colors come from the theme, are chosen for light and dark backgrounds, and keep neighbors apart for color-blind readers. Set a color on an item or a series, or replace the palette in a stylesheet:

```css
.rx-chart, .rx-gauge, .rx-sparkline {
    -rx-chart-color-1: #6d28d9;
    -rx-chart-color-2: #0891b2;
}
```

Whether a background is light or dark, the charts and the texts of JavaFX read from `-fx-background`. Where a card has another color than the window, set it there too:

```css
.card {
    -fx-background: #161a24;
    -fx-background-color: -fx-background;
}
```

There are eight colors; further elements use them again from the first. Before a ring has that many slices, join the small ones as "Other". The [CSS reference](../rxcontrols-samples/src/main/resources/html/css-reference.html) lists the parts of each chart.

Two more variables color what grows and what shrinks in a waterfall. Where less is better, swap them:

```css
.costs {
    -rx-chart-increase-color: -rx-chart-color-2;
    -rx-chart-decrease-color: -rx-chart-color-3;
}
```

## Rose

```java
RXRoseChart wind = new RXRoseChart(
        new RXChartItem("N", 62), new RXChartItem("E", 55),
        new RXChartItem("S", 96), new RXChartItem("W", 141));
wind.setStartAngle(135); // the middle of the first petal is at the top
```

All petals have the same angle, and the area shows the value. An item with the value 0 has no petal but keeps its place; one that is not visible gives it away. `RXRoseChart` is an `RXDonutChart` with a small hole: with a `holeRatio` of about 0.4 the total fits in the middle.

A rose suits 5 to 12 items of similar size. Areas are hard to compare exactly, so use bars where small differences matter.

## Funnel

```java
RXFunnelChart shop = new RXFunnelChart(
        new RXChartItem("Visits", 12000),
        new RXChartItem("Carts", 4210),
        new RXChartItem("Orders", 1905));
```

The number between two stages is the part that goes on. The tooltip also tells the part of the first stage; `ofPreviousText` and `ofFirstText` are its words. The stages keep the order of the items and each is as wide as its value, so put them in the order of the process. `setOrientation(Orientation.HORIZONTAL)` lays the funnel on its side, and `smooth` draws curves.

## Stream

```java
RXStreamChart plays = new RXStreamChart(
        new RXChartSeries("Pop", 32, 38, 45, 41, 36, 30),
        new RXChartSeries("Rock", 24, 22, 19, 23, 28, 31),
        new RXChartSeries("Jazz", 8, 9, 12, 16, 14, 11));
plays.getCategories().setAll("Jan", "Feb", "Mar", "Apr", "May", "Jun");
plays.setLabelsVisible(true);
```

The height of a band is its value, and all bands together are centered on a line through the middle. There is no value axis, so a stream shows which parts grow and shrink; for exact values use stacked areas in an `RXCartesianChart`. Missing and negative values count as 0. `labelsVisible` writes the names into the bands that have room for them. The bands keep the order of the data and move on sideways with [live data](#live-data).

## Sankey and chord

The data of both charts are links from one name to another. The nodes follow from the names:

```java
RXSankeyChart energy = new RXSankeyChart(
        new RXChartLink("Solar", "Electricity", 38),
        new RXChartLink("Wind", "Electricity", 52),
        new RXChartLink("Electricity", "Homes", 41),
        new RXChartLink("Electricity", "Industry", 49));

RXChordChart trips = new RXChordChart(
        new RXChartLink("Tokyo", "Osaka", 120),
        new RXChartLink("Osaka", "Tokyo", 95),
        new RXChartLink("Tokyo", "Nagoya", 60));
```

The same name is the same node everywhere in the chart. Where two stages have a name in common, tell them apart in the names: `Other channels` and `Other categories`, or `Jan · Free` and `Feb · Free`.

Use `RXSankeyChart` where amounts pass through stages, and `RXChordChart` where the same few things are connected in all directions. While the pointer is on a node, its links and their other ends stand out.

`getNodes()` is only needed to give nodes another order or a color of their own, or to switch one off. It can name some of them; the others stay where they are:

```java
energy.getNodes().setAll(new RXChartNode("Electricity", Color.SLATEGRAY));
```

The nodes named here change places only among themselves, so name all of them to set the order. The theme colors go by this order. When the links are loaded again and again, perhaps in another sequence each time, name all nodes once: then each of them keeps its color. The chart does not add to the list; the nodes that it finds in the links are not in it.

- **Sankey.** The chart finds the layers and an order with few crossings by itself. `nodeAlignment` decides where nodes stand that fit into several layers. The links must not form a loop: a link that closes one is left out, and a warning is logged. A name without room between two layers is cut or left out, and so are values that do not fit; the tooltip still tells them. The legend is off at first because the nodes have names.
- **Chord.** `setDirected(false)` is for links without a direction, such as calls between two cities. It only changes how they look: a link from A to B and one from B to A stay two, so add them up first if you want one. The chart is easy to read with up to about ten nodes.

## Gauge

```java
RXGauge gauge = new RXGauge(76);
gauge.setCaption("Goal reached");
gauge.setValueTextFactory(value -> value.intValue() + "%");
```

The range is 0 to 100 unless you set `min` and `max`. `segmentCount` 0 draws a continuous arc, and `sweepAngle` makes it a half or a full circle. When `value` is bound to something that moves by itself, such as a slider, turn `animated` off so that the arc follows at once.

## Sparkline

`RXSparkline` shows a row of numbers in the size of a line of text, without axes, names or legend:

```java
RXSparkline sparkline = new RXSparkline(12, 18, 15, 22, 19, 27);
sparkline.setType(RXSparkline.Type.AREA);
```

Changes in its list are animated, another list shows at once. A table cell can therefore keep one sparkline and give it the list of the row it shows:

```java
trend.setCellFactory(column -> new RXTableCell<>() {
    private final RXSparkline sparkline = new RXSparkline();

    @Override
    protected void updateItem(ObservableList<Number> values, boolean empty) {
        super.updateItem(values, empty);
        sparkline.setData(values);
        setGraphic(empty ? null : sparkline);
    }
});
```

Each sparkline uses its full height for its own values. To compare rows, turn `autoRanging` off and give all of them the same bounds. To tell good news from bad, set the color with a style class:

```css
.rx-sparkline.falling {
    -rx-chart-color-1: -rx-chart-decrease-color;
}
```

For a tooltip or a label of your own, `hoveredIndex` tells the value below the pointer.

## Limits

The charts have no zoom and no scrolling. Single values and the legend cannot be reached from the keyboard, and screen readers do not read the values, so offer them as text or as a table where that matters. A line with more points than pixels shows the lowest and the highest value of each pixel, so peaks stay visible.

Every chart has a page in RXSampler. The [gallery demo](../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/ChartGalleryDemo.java) shows twenty charts side by side with new values, a replay of the entrance and a dark theme.
