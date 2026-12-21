# 布局

[← 返回 README](../../README_zh.md#指南) · [English](../layouts.md) | 中文

## 仪表盘

在[仪表盘示例](../../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/pages/RXDashboardPaneSamples.java)中，拖动卡片可以改变位置，拖动右侧或底部边缘可以调整大小。用 `getLayout()` 获取布局快照，再用 `applyLayout()` 恢复。

## 布局动画

在 `RXFlowPane`、`RXTilePane`、`RXMasonryPane` 和 `RXDashboardPane` 中，调用 `addAnimated` 或 `addAllAnimated` 可让新项淡入。直接添加到列表的项会立即显示。开启 `animated` 后，已有项仍可滑动到新位置。

Flow、Tile、Masonry 还提供 `removeAnimated`、`removeAllAnimated` 和 `clearAnimated`。淡出节点立即让出布局空间，动画结束后才离开 `getChildren()`。直接操作列表会立即移除节点，Dashboard 仍通过 `getCards()` 直接删除卡片。
