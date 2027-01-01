# 入场与退场动画

[← 返回 README](../../README_zh.md#指南) · [English](../reveal.md) | 中文

`RXReveal` 给布局里已有的节点加动画。`HBox`、`GridPane` 的子节点可以直接依次入场，不用换容器。

## 显示与隐藏

```java
RXReveal details = new RXReveal(detailsCard);
button.setOnAction(e -> details.toggle());
```

`show()`、`hide()` 和 `toggle()` 随时可以调用。移动中的节点从当前位置掉头，还没轮到的保持原样。隐藏的节点不可见，不能点击，Tab 也会跳过，但仍占着布局里的位置。想在退场结束后立即收掉空位，绑定 `managed`：

```java
detailsCard.managedProperty().bind(detailsCard.visibleProperty());
```

如果希望下方内容跟着滑上来，请用 `RXTitledPane`。想让面板一开始就是收起的，在页面显示之前调用 `hide()`。

全部节点退场后会调用 `onHidden`，可以在这里换上别的内容。

## 页面显示时

```java
RXReveal cards = new RXReveal(row.getChildren());
cards.playEntrance();
```

`playEntrance()` 会等到节点真正显示出来才开始。页面保留下来反复显示时，每次切换到该页都调用一次。后来添加的卡片可以单独入场：`new RXReveal(card).playEntrance()`。

## 滚动到时

```java
RXReveal features = new RXReveal(featureRow.getChildren());
features.setShowTrigger(RXReveal.ShowTrigger.ONCE_IN_VIEW);
```

节点在外层各级滚动面板和窗口里露出 30% 时入场，比例用 `viewThreshold` 调整。不需要在 `ScrollPane` 上安装任何东西。

| 触发方式 | 入场 | 退场 |
|---|---|---|
| `MANUAL` | 只由命令触发 | 只由命令触发 |
| `ONCE_IN_VIEW` | 第一次进入视口时 | 不退场 |
| `EACH_TIME_IN_VIEW` | 完全离开视口后，每次再进入时 | 不退场 |
| `WHILE_IN_VIEW` | 每次进入时 | 从上下任一边滚出、还剩一点可见时 |

同时进入视口的节点依次开始。想让它们同时开始，把 `staggerDelay` 设为零。调用 `hide()` 之后，无论怎么滚动，节点都保持隐藏，直到调用 `show()` 或 `playEntrance()`。

页面不再使用而节点还要留用时，调用 `dispose()` 结束动画，并归还借用的全部属性。

## 动作

```java
cards.setEnterFrom(RXReveal.Pose.offset(-32, 0).withScale(0.9));
cards.setExitTo(RXReveal.Pose.FADE);
cards.setStaggerDelay(Duration.millis(100));
cards.setExitReversed(false);
```

节点按列表顺序入场；退场时最后一个先走，关掉 `exitReversed` 则按原顺序。时长用 `enterDuration` 和 `exitDuration` 调整；`exitDuration` 设为零就只有入场动画。把 `animated` 绑定到应用里“减少动效”的设置，关掉动画后每个命令立即生效。

节点自己的透明度、平移、旋转、样式表和布局动画照常有效。节点移动途中，`getOpacity()` 可能返回中间值。不要绑定节点的 `visible`。
