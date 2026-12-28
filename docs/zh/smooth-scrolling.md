# 平滑滚动

[← 返回 README](../../README_zh.md#指南) · [English](../smooth-scrolling.md) | 中文

## ScrollPane

给 JavaFX 的 `ScrollPane` 安装一次平滑滚动，保留返回的滚动器。布局完成后，就可以按逻辑像素移动或滚动到指定节点。

```java
RXSmoothScroller scroller = RXSmoothScrollSupport.install(pane);
down.setOnAction(e -> scroller.scrollBy(100));
chapter.setOnAction(e -> scroller.scrollTo(heading, RXScrollAlignment.START));
top.setOnAction(e -> scroller.scrollToTop());
```

`scrollTo(node)` 默认只移动到能看见目标的位置。`scrollTo(y)` 使用从顶部算起的绝对偏移，`scrollBy(deltaY)` 使用相对距离，两者也都支持同时指定水平和垂直两个参数。按下鼠标会停止动画，新滚轮输入会从当前位置接管。调用 `dispose()` 可卸载。

## 虚拟化视图

`RXListView`、`RXTableView`、`RXTreeView`、`RXTileView`、`RXMasonryView`、`RXSpatialView` 和 `RXKanbanView` 自带平滑滚动，无需安装。`smoothScrollMode` 决定滚动方式：默认的 `MOMENTUM` 把每次滚轮输入变成逐渐衰减的速度；`TARGET` 用 200 毫秒滑动到新位置。`wheelMultiplier` 调整每次滚轮或触控板滚动的距离，平滑滚动开关与否都生效。调用 `setSmoothScrolling(false)` 后，滚轮输入立即生效，但触控板快速滑动后仍会按系统的惯性继续滚动。

这三个属性也可以用 CSS 设置，规则也会作用于其他控件内部的列表，例如 `RXTransferView` 的两个列表。比如在整个应用中减少动效：

```css
.rx-list-view, .rx-table-view, .rx-tree-view, .rx-tile-view, .rx-masonry-view, .rx-spatial-view, .rx-kanban-view {
    -rx-smooth-scrolling: false;
}
```

用后代选择器可以缩小范围，例如 `.rx-transfer-view .rx-list-view` 只作用于穿梭框中的列表。`-rx-smooth-scroll-mode` 取值为 `momentum` 或 `target`，`-rx-wheel-multiplier` 写一个普通数字，例如 `1.5`。和其他 JavaFX 可样式化属性一样，应用样式表中的规则优先于 setter 设置的值；要在代码里固定某个值，请绑定该属性。
