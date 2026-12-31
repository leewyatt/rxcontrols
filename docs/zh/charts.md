# 图表

[← 返回 README](../../README_zh.md#指南) · [English](../charts.md) | 中文

`io.github.leewyatt.rxcontrols.chart` 包提供十二种图表、仪表、迷你趋势图和配套的数据模型。图表继承 JavaFX 的 `Chart`，所以标题、`titleSide`、`legendSide`、`legendVisible` 和 `animated` 都是熟悉的用法。图表还提供提示框、可以隐藏和显示数据的图例，以及统一的过渡动画。`RXGauge` 和 `RXSparkline` 是独立的控件。

| 想展示什么 | 用哪个 |
|---|---|
| 几个部分占整体的比例 | `RXDonutChart` |
| 很多部分占整体的比例 | `RXTreemapChart` |
| 循环出现的数量，例如各月份、各风向 | `RXRoseChart` |
| 随时间的变化，或各分类的数量 | `RXCartesianChart`，配合 `RXLineSeries`、`RXBarSeries` 和 `RXRangeSeries` |
| 一条线周围的波动范围，例如分位数或预测区间 | `RXCartesianChart`，配合形状为 `AREA` 的 `RXRangeSeries` |
| 各部分随时间此消彼长 | `RXStreamChart` |
| 从一个合计到下一个合计的增减过程 | `RXCartesianChart`，配合 `RXWaterfallSeries` |
| 一张数值表里的高峰和低谷 | `RXHeatmapChart` |
| 从多个方面比较少数几个对象 | `RXRadarChart` |
| 实际值与目标值对比 | `RXBulletChart` |
| 一个流程里每一步流失了多少 | `RXFunnelChart` |
| 数量在各阶段之间怎么流动、拆分和汇合 | `RXSankeyChart` |
| 几个对象之间的联系有多强 | `RXChordChart` |
| 紧凑地展示几个百分比 | `RXRadialBarChart` |
| 上下限之间的单个数值 | `RXGauge` |
| 指标旁边或表格单元格里的走势 | `RXSparkline` |

`RXCartesianChart` 的横轴是分类：各点间距相等，日期也只是普通的名称。散点图、气泡图，以及横轴是数字的图，请用 JavaFX 自带的图表。

## 数据

展示单个数值的图表用条目，展示多行数值的图表用系列加分类，展示联系的图表用[连接](#桑基图与和弦图)：

```java
RXDonutChart sources = new RXDonutChart(
        new RXChartItem("直接访问", 5200),
        new RXChartItem("搜索", 3300),
        new RXChartItem("社交媒体", 2400));
sources.setTotalText("访问量");

RXLineSeries orders = new RXLineSeries("订单", 32, 45, 39, 56, 71, 53);
orders.setAreaVisible(true);
RXCartesianChart trend = new RXCartesianChart(orders);
trend.getCategories().setAll("1月", "2月", "3月", "4月", "5月", "6月");
```

有新数据时，直接改条目、数值或列表。下一次布局之前的所有改动会合成一次动画；动画途中再改，图表会从当前画面接着变：

```java
sources.getData().get(0).setValue(6100);
sources.getData().add(new RXChartItem("邮件", 900));
orders.getValues().setAll(40, 42, 51, 60, 66, 70);
```

系列里的 `null` 表示缺失的值：折线在那里断开，热力图没有格子。`setAnimated(false)` 关闭动画，`animationDuration` 设置时长。

## 线、柱和区间画在一张图里

`RXCartesianChart` 可以任意混用各种系列。设了 `secondaryAxis` 的系列使用对侧的第二条数值轴，`stackGroup` 相同的系列会叠加：

```java
RXBarSeries visits = new RXBarSeries("访问量", 43, 59, 48, 76);
RXLineSeries rate = new RXLineSeries("转化率", 11, 23, 19, 27);
rate.setSecondaryAxis(true);
rate.setValueTextFactory(value -> value.intValue() + "%");

RXCartesianChart chart = new RXCartesianChart(visits, rate);
chart.getCategories().setAll("一季度", "二季度", "三季度", "四季度");
```

`setOrientation(Orientation.HORIZONTAL)` 把整张图横过来，分类名很长时更放得下。数值轴的范围跟随数据；想固定范围，关掉 `autoRanging`：

```java
chart.getValueAxis().setAutoRanging(false);
chart.getValueAxis().setUpperBound(100);
```

`RXRangeSeries` 从低值画到高值，例如一天的气温。

### 区间带

形状设为 `AREA` 时，各个区间连成一条带子，例如画在中位数周围。带子始终画在线的下面：

```java
RXRangeSeries band = new RXRangeSeries("P10–P90",
        List.of(42, 39, 48, 78, 73, 58),     // 低值
        List.of(118, 104, 156, 287, 262, 178)); // 高值
band.setShape(RXRangeSeries.Shape.AREA);
RXLineSeries median = new RXLineSeries("中位数", 71, 64, 84, 146, 134, 98);

RXCartesianChart times = new RXCartesianChart(band, median);
times.getCategories().setAll("00:00", "04:00", "08:00", "12:00", "16:00", "20:00");
times.setStyle("-rx-chart-color-2: -rx-chart-color-1;"); // 线和带子用同一种颜色
```

图表只画给它的上下限，分位数和置信区间由应用自己计算。边缘默认是曲线，`setSmooth(false)` 改成直线。缺少一端的地方会断开：缺的值写 `null`，这时要用 `Arrays.asList(...)`，`List.of(...)` 不接受 `null`。

### 瀑布图

`RXWaterfallSeries` 的数值是变化量：每根柱从上一根结束的位置开始。`totalIndices` 里的分类改为显示合计，不需要数值；如果给了数值，就从这个数值开始往下算，例如期初余额：

```java
RXWaterfallSeries profit = new RXWaterfallSeries("利润", 820, -240, -190, 110, -95, null);
profit.getTotalIndices().add(0);
profit.getTotalIndices().add(5);

RXCartesianChart chart = new RXCartesianChart(profit);
chart.getCategories().setAll("销售", "材料", "人工", "服务", "税费", "利润");
```

合计使用系列的颜色，增加和减少各用主题里的一种颜色。色觉障碍的读者也能分清这三种颜色，红配绿做不到这一点。

### 实时数据

删掉开头的分类和数值，在末尾加上新的。图表会认出这种改动，整体向前平移：

```java
chart.getCategories().remove(0);
chart.getCategories().add("12:31");
load.getValues().remove(0);
load.getValues().add(57);
```

桑基图与和弦图更新数值时，可以给原来的连接设置新的 `value`，也可以用重新查询的结果整批替换。起点和终点都相同的连接，会从旧数值平滑变到新数值。如果同一个起点到同一个终点有多条连接，就要保留原来的对象，换成新对象会先收起再重新展开。

请在 JavaFX 应用线程上更新，图表不再显示时停掉自己的定时器。

## 文字与点击

`valueTextFactory` 决定提示框、标签和圆环中间的数值怎么显示。轴的刻度另有自己的格式 `tickLabelFormatter`；没有设 `valueTextFactory` 时，这条轴上的系列也用它。`onAction` 告诉您点中了哪个条目或数值，例如用来打开详情：

```java
sources.setValueTextFactory(value -> "%.1fk".formatted(value.doubleValue() / 1000));
sources.setOnAction(event -> {
    if (event.getElement() instanceof RXChartItem item) {
        openDetails(item.getName());
    }
});
```

点击图例可以隐藏或显示对应的数据。`setLegendToggleEnabled(false)` 关闭这个功能；在代码里用 `visible` 达到同样效果。`RXHeatmapChart` 和 `RXBulletChart` 的图例只作说明，不能点。

## 颜色

颜色来自主题，浅色和深色背景各有一套，相邻的颜色对色觉障碍的读者也能分清。可以在条目或系列上单独设颜色，也可以在样式表里换掉整套颜色：

```css
.rx-chart, .rx-gauge, .rx-sparkline {
    -rx-chart-color-1: #6d28d9;
    -rx-chart-color-2: #0891b2;
}
```

背景是深是浅，图表和 JavaFX 的文字都看 `-fx-background`。卡片底色和窗口不同时，在卡片上也设一下：

```css
.card {
    -fx-background: #161a24;
    -fx-background-color: -fx-background;
}
```

一共八种颜色，更多的元素从第一种开始重复使用。圆环的份数快到这么多时，把小的几份合并成"其他"。各图表的内部结构见 [CSS 参考页](../../rxcontrols-samples/src/main/resources/html/css-reference.html)。

瀑布图里的增加和减少另有两个颜色变量。越少越好的数据，可以把两者对调：

```css
.costs {
    -rx-chart-increase-color: -rx-chart-color-2;
    -rx-chart-decrease-color: -rx-chart-color-3;
}
```

## 玫瑰图

```java
RXRoseChart wind = new RXRoseChart(
        new RXChartItem("北", 62), new RXChartItem("东", 55),
        new RXChartItem("南", 96), new RXChartItem("西", 141));
wind.setStartAngle(135); // 让第一片花瓣的中线朝正上方
```

每片花瓣的角度都一样，面积代表数值。数值为 0 的条目没有花瓣，但位置保留；隐藏的条目则让出位置。`RXRoseChart` 是孔很小的 `RXDonutChart`：把 `holeRatio` 调到 0.4 左右，中间就放得下总数。

玫瑰图适合 5 到 12 个大小相近的条目。面积很难精确比较，需要看清细小差别时请用柱形图。

## 漏斗图

```java
RXFunnelChart shop = new RXFunnelChart(
        new RXChartItem("访问", 12000),
        new RXChartItem("加入购物车", 4210),
        new RXChartItem("下单", 1905));
```

两步之间的数字是继续往下走的比例。提示框还会给出占第一步的比例，两处文字用 `ofPreviousText` 和 `ofFirstText` 修改。各步按数据的顺序排列，宽度始终对应数值，所以请按流程的先后放数据。`setOrientation(Orientation.HORIZONTAL)` 把漏斗横过来，`smooth` 画成曲线。

## 河流图

```java
RXStreamChart plays = new RXStreamChart(
        new RXChartSeries("流行", 32, 38, 45, 41, 36, 30),
        new RXChartSeries("摇滚", 24, 22, 19, 23, 28, 31),
        new RXChartSeries("爵士", 8, 9, 12, 16, 14, 11));
plays.getCategories().setAll("1月", "2月", "3月", "4月", "5月", "6月");
plays.setLabelsVisible(true);
```

每条带子的高度就是它的数值，所有带子合在一起以中线为中心。河流图没有数值轴，适合看哪些部分在变大、哪些在变小；需要读出准确数值时，请用 `RXCartesianChart` 的堆叠面积。缺失和负的数值按 0 处理。`labelsVisible` 把名称写进放得下的带子里。带子按数据的顺序排列，更新[实时数据](#实时数据)时整体向前平移。

## 桑基图与和弦图

两种图的数据都是从一个名称到另一个名称的连接，节点由这些名称得出：

```java
RXSankeyChart energy = new RXSankeyChart(
        new RXChartLink("太阳能", "电力", 38),
        new RXChartLink("风能", "电力", 52),
        new RXChartLink("电力", "家庭", 41),
        new RXChartLink("电力", "工业", 49));

RXChordChart trips = new RXChordChart(
        new RXChartLink("东京", "大阪", 120),
        new RXChartLink("大阪", "东京", 95),
        new RXChartLink("东京", "名古屋", 60));
```

整张图里，名称相同就是同一个节点。两个阶段里有相同的名称时，要在名称里区分开，例如 `其他渠道` 和 `其他品类`，`1 月 · 免费版` 和 `2 月 · 免费版`。

数量要经过几个阶段时用 `RXSankeyChart`，少数几个对象互相都有联系时用 `RXChordChart`。鼠标停在节点上时，它的连接和另一端的节点会突出显示。

只有要调整节点顺序、单独设颜色或隐藏某个节点时，才需要 `getNodes()`。可以只写其中几个，其余的留在原位：

```java
energy.getNodes().setAll(new RXChartNode("电力", Color.SLATEGRAY));
```

写在这里的节点只在彼此之间调换位置，所以要指定顺序，就把节点全部列出来。主题颜色按这个顺序分配。如果连接会反复重新加载，每次的先后可能不同，也把节点一次全部列出来，这样每个节点的颜色都不会变。图表不会往这个列表里添加节点，从连接里得出的节点不在其中。

- **桑基图。** 图表自己安排分层，并找出交叉较少的顺序。一个节点放在哪几层都可以时，由 `nodeAlignment` 决定。连接不能成环：会形成环的那条连接不画，并在日志里给出警告。两层之间放不下的名称会截断或隐藏，放不下的数值不显示，提示框里仍然看得到。节点旁边已有名称，所以图例默认不显示。
- **和弦图。** 连接没有方向时（例如两个城市之间的通话）用 `setDirected(false)`。它只改变画法：A 到 B 和 B 到 A 仍是两条，要合成一条，请先把数值加起来。节点在十个以内时比较容易看清。

## 仪表

```java
RXGauge gauge = new RXGauge(76);
gauge.setCaption("目标达成率");
gauge.setValueTextFactory(value -> value.intValue() + "%");
```

默认范围是 0 到 100，可以用 `min` 和 `max` 修改。`segmentCount` 设为 0 时画连续的弧线，`sweepAngle` 可以把它变成半圆或整圆。`value` 绑定到滑块这类自己会动的东西时，关掉 `animated`，弧线就会立即跟随。

## 迷你趋势图

`RXSparkline` 在一行文字的大小里画出一组数字，没有坐标轴、名称和图例：

```java
RXSparkline sparkline = new RXSparkline(12, 18, 15, 22, 19, 27);
sparkline.setType(RXSparkline.Type.AREA);
```

修改它的列表会有动画，换成另一个列表则立即显示。所以表格单元格可以一直用同一个控件，每次交给它当前行的列表：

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

每个趋势图都用满自己的高度。要比较不同的行，请关掉 `autoRanging`，给它们设相同的上下限。想用颜色区分好坏，用样式类设置：

```css
.rx-sparkline.falling {
    -rx-chart-color-1: -rx-chart-decrease-color;
}
```

想自己做提示框或标签，`hoveredIndex` 会告诉您鼠标停在哪个值上。

## 限制

图表不支持缩放和滚动。键盘选不到单个数值和图例，读屏软件也不会读出数值；有这类需要时，请另外提供文字或表格。一条线的点数超过像素数时，每个像素画出最低和最高的值，峰值不会丢。

RXSampler 里每个图表都有一页。[画廊 Demo](../../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/ChartGalleryDemo.java) 把二十张图表放在一起，可以换数据、重播入场动画和切换深色主题。
