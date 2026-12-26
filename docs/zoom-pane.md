# Zoom and navigation

[← Back to README](../README.md#guides) · English | [中文](zh/zoom-pane.md)

Hold Ctrl (Command on macOS) and scroll to zoom around the pointer. Drag the photo to pan or move the frame in the bottom-right overview. The photo opens fitted and can shrink to a quarter of that size. Zooming pauses at fit on the way. `setMaxZoom` limits magnification, 8× by default.

```java
RXZoomPane viewer = new RXZoomPane(new ImageView(image));
RXZoomNavigator map = new RXZoomNavigator(viewer);
StackPane preview = new StackPane(viewer, map);
StackPane.setAlignment(map, Pos.BOTTOM_RIGHT);
```

The navigator captures the whole picture once per content node. Panning and zooming move the frame without recapturing the image, and the frame appears while part of the picture is out of view. Call `map.refreshPreview()` after changing the picture in the same `ImageView`. For content that keeps changing, `PreviewMode.OUTLINE` draws only the outline. The overview takes the proportions of the content. Set its preferred width or height to resize it and the other side follows.

In a diagram, use `viewer.centerOn(card)` after layout to find an offscreen card at the current zoom, `viewer.zoomTo(card)` to fit the card, and `viewer.fitToViewport()` to return to the whole diagram.
