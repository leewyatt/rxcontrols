# 入场与退场动画

[← 返回 README](../../README_zh.md#指南) · [English](../reveal.md) | 中文

`RXReveal` 给布局里已有的节点加动画。`HBox`、`GridPane` 的子节点可以直接依次入场，不用换容器。

## 进入视口时入场

```java
new RXReveal(row.getChildren());
```

节点第一次在外层各级滚动面板和窗口里露出 30% 时入场：可能是页面打开时，也可能是滚动到它时。比例用 `viewThreshold` 调整。不需要在 `ScrollPane` 上安装任何东西。

之后怎样，由 `showTrigger` 决定：

| 触发方式 | 入场 | 退场 |
|---|---|---|
| `ONCE_IN_VIEW`（默认） | 第一次进入视口时 | 不退场 |
| `EACH_TIME_IN_VIEW` | 完全离开视口后，每次再进入时 | 不退场 |
| `WHILE_IN_VIEW` | 每次进入时 | 从上下任一边滚出、还剩一点可见时 |
| `MANUAL` | 只由命令触发 | 只由命令触发 |

同时进入视口的节点依次开始。想让它们同时开始，把 `staggerDelay` 设为零。

页面本身带淡入或滑入转场时，转场可能盖住节点的入场。用 `enterDelay` 让第一个节点晚一点开始：

```java
RXReveal cards = new RXReveal(row.getChildren());
cards.setEnterDelay(Duration.millis(200));
```

它对每次入场都生效，滚动到才入场的节点也会等。只想让页面顶部的节点等待时，给它们单独用一个 `RXReveal`。

页面保留下来反复显示时，想每次都重播入场，可以在切换到该页时调用 `playEntrance()`，或者改用 `EACH_TIME_IN_VIEW`。`playEntrance()` 可以在页面显示之前调用；最先进入视口的那批节点到位后，会调用 `onShown`。

页面不再使用而节点还要留用时，调用 `dispose()` 结束动画，并归还借用的全部属性。

## 用按钮显示与隐藏

```java
RXReveal details = new RXReveal(detailsCard);
details.setShowTrigger(RXReveal.ShowTrigger.MANUAL);
button.setOnAction(e -> details.toggle());
```

设为 `MANUAL` 后，打开页面时卡片不会自己播放入场。命令在每种触发方式下都能用：调用 `hide()` 之后，无论怎么滚动，节点都保持隐藏，直到调用 `show()` 或 `playEntrance()`。

`show()`、`hide()` 和 `toggle()` 随时可以调用。移动中的节点从当前位置掉头，还没轮到的保持原样。隐藏的节点不可见，不能点击，Tab 也会跳过，但仍占着布局里的位置。想在退场结束后立即收掉空位，绑定 `managed`：

```java
detailsCard.managedProperty().bind(detailsCard.visibleProperty());
```

如果希望下方内容跟着滑上来，请用 `RXTitledPane`。想让面板一开始就是收起的，在页面显示之前调用 `hide()`。

全部节点退场后会调用 `onHidden`，可以在这里换上别的内容。

## 动作

```java
RXReveal cards = new RXReveal(row.getChildren());
cards.setEnterFrom(RXReveal.Pose.offset(-32, 0).withScale(0.9));
cards.setExitTo(RXReveal.Pose.FADE);
cards.setStaggerDelay(Duration.millis(100));
cards.setExitReversed(false);
```

节点按列表顺序入场；退场时最后一个先走，关掉 `exitReversed` 则按原顺序。时长用 `enterDuration` 和 `exitDuration` 调整；`exitDuration` 设为零就只有入场动画。把 `animated` 绑定到应用里“减少动效”的设置，关掉动画后每个命令立即生效。

节点自己的透明度、平移、旋转、样式表和布局动画照常有效。节点移动途中，`getOpacity()` 可能返回中间值。不要绑定节点的 `visible`。
