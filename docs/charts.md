# Charts

[← Back to README](../README.md#guides) · English | [中文](zh/charts.md)

Seven charts and a gauge for dashboards and reports. The charts extend the JavaFX `Chart`, so the title, `titleSide`, `legendSide`, `legendVisible` and `animated` are the ones you know, and they add a tooltip, a legend that hides and shows data, and one transition for every change. `RXGauge` is a control of its own.

| To show | Use |
|---|---|
| Shares of a whole, a few of them | `RXDonutChart` |
| Shares of a whole, many of them | `RXTreemapChart` |
| Change over time, or amounts by category | `RXCartesianChart` with `RXLineSeries`, `RXBarSeries` and `RXRangeSeries` |
| Peaks and quiet times in a table of values | `RXHeatmapChart` |
| A few things in several respects | `RXRadarChart` |
| Values against their targets | `RXBulletChart` |
| A few percentages, compactly | `RXRadialBarChart` |
| A single value between two bounds | `RXGauge` |

For scatter and bubble plots and for numbers or dates along the x axis, use the charts of JavaFX: the x axis of `RXCartesianChart` has categories.

## Data

Charts of single values take items, charts of rows take series and categories:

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
rate.setValueTextFactory(value -> value + "%");

RXCartesianChart chart = new RXCartesianChart(visits, rate);
chart.getCategories().setAll("Q1", "Q2", "Q3", "Q4");
```

`setOrientation(Orientation.HORIZONTAL)` turns the chart on its side, which leaves more room for long category names. The range of an axis follows the values. To fix it, turn `autoRanging` off:

```java
chart.getValueAxis().setAutoRanging(false);
chart.getValueAxis().setUpperBound(100);
```

`RXRangeSeries` draws from a low to a high value, such as the temperatures of a day.

### Live data

Remove the first categories and values and add new ones at the end. The chart notices this and moves on sideways:

```java
chart.getCategories().remove(0);
chart.getCategories().add("12:31");
load.getValues().remove(0);
load.getValues().add(57);
```

Update on the JavaFX application thread, and stop your timer when the chart is no longer shown.

## Texts and clicks

`valueTextFactory` formats the values in the tooltip, in labels and in the middle of a ring. `onAction` tells which item or value was clicked, for example to open its details:

```java
sources.setValueTextFactory(value -> "%,d visits".formatted(value.longValue()));
sources.setOnAction(event -> {
    if (event.getElement() instanceof RXChartItem item) {
        openDetails(item.getName());
    }
});
```

A click on an entry of the legend hides or shows its data. `setLegendToggleEnabled(false)` turns that off, and `visible` does the same from code.

## Colors

The colors come from the theme, are chosen for light and dark backgrounds, and keep neighbors apart for color-blind readers. Set a color on an item or a series, or replace the palette in a stylesheet:

```css
.rx-chart {
    -rx-chart-color-1: #6d28d9;
    -rx-chart-color-2: #0891b2;
}
```

There are eight colors; further elements use them again from the first. Before a ring has that many slices, join the small ones as "Other". The [CSS reference](../rxcontrols-samples/src/main/resources/html/css-reference.html) lists the parts of each chart.

## Gauge

```java
RXGauge gauge = new RXGauge(76);
gauge.setCaption("Goal reached");
gauge.setValueTextFactory(value -> value.intValue() + "%");
```

The range is 0 to 100 unless you set `min` and `max`. `segmentCount` 0 draws a continuous arc, and `sweepAngle` makes it a half or a full circle. When `value` is bound to something that moves by itself, such as a slider, turn `animated` off so that the arc follows at once.

## Limits

The charts have no zoom and no scrolling, and single values cannot be reached from the keyboard. A line with thousands of points is drawn, but its points are more than there are pixels, so join them first.

Every chart has a page in RXSampler. The [gallery demo](../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/ChartGalleryDemo.java) shows twelve charts side by side with new values, a replay of the entrance and a dark theme.
