# 缩放与导航

[← 返回 README](../../README_zh.md#指南) · [English](../zoom-pane.md) | 中文

把照片放进 `RXZoomPane`，按住 Ctrl（macOS 上为 Command）滚动即可围绕指针缩放。拖动照片平移，或拖动右下角导航图的可见框定位。照片打开时完整显示，最小可缩到完整显示时的四分之一，缩放经过完整显示时会停一下。最大倍率用 `setMaxZoom` 设置，默认 8 倍。

```java
RXZoomPane viewer = new RXZoomPane(new ImageView(image));
RXZoomNavigator map = new RXZoomNavigator(viewer);
StackPane preview = new StackPane(viewer, map);
StackPane.setAlignment(map, Pos.BOTTOM_RIGHT);
```

导航图为当前内容拍一次全图作为底图，缩放和平移只更新可见框，照片有一部分在视口外时才显示可见框。复用同一个 `ImageView` 换图后，可调用 `map.refreshPreview()` 更新底图。内容持续变化的画布可改用 `PreviewMode.OUTLINE`，只画轮廓。导航图的比例跟随内容，设置首选宽度或高度即可调整大小，另一边自动跟随。

图表布局完成后，用 `viewer.centerOn(card)` 按当前倍率定位屏外卡片，用 `viewer.zoomTo(card)` 让卡片尽量填满视口。`viewer.fitToViewport()` 回到全图。
