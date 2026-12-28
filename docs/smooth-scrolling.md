# Smooth scrolling

[← Back to README](../README.md#guides) · English | [中文](zh/smooth-scrolling.md)

## ScrollPane

Install once on a JavaFX `ScrollPane` and keep the returned handle. After layout, use it to move by logical pixels or bring a node into view.

```java
RXSmoothScroller scroller = RXSmoothScrollSupport.install(pane);
down.setOnAction(e -> scroller.scrollBy(100));
chapter.setOnAction(e -> scroller.scrollTo(heading, RXScrollAlignment.START));
top.setOnAction(e -> scroller.scrollToTop());
```

`scrollTo(node)` moves only as far as needed. Pixel offsets are absolute in `scrollTo(y)` and relative in `scrollBy(deltaY)`. Both accept horizontal and vertical arguments together. A mouse press stops the animation, and fresh wheel input takes over from the current position. Call `dispose()` to uninstall.

## Virtualized views

`RXListView`, `RXTableView`, `RXTreeView`, `RXTileView`, `RXMasonryView`, `RXSpatialView` and `RXKanbanView` scroll smoothly on their own, with nothing to install. `smoothScrollMode` chooses the motion: `MOMENTUM`, the default, turns each wheel step into speed that dies away; `TARGET` glides to the new position in 200 ms. `wheelMultiplier` scales how far each wheel or trackpad scroll goes, with smoothing on or off. After `setSmoothScrolling(false)`, wheel input moves at once, though a trackpad flick still coasts with the platform's inertia.

The three properties can also be set from CSS, which also reaches the lists that other controls contain, such as the two lists of an `RXTransferView`. For example, to reduce motion across an application:

```css
.rx-list-view, .rx-table-view, .rx-tree-view, .rx-tile-view, .rx-masonry-view, .rx-spatial-view, .rx-kanban-view {
    -rx-smooth-scrolling: false;
}
```

A descendant selector narrows the rule, such as `.rx-transfer-view .rx-list-view` for transfer views only. `-rx-smooth-scroll-mode` takes `momentum` or `target`, and `-rx-wheel-multiplier` a plain number such as `1.5`. As with any JavaFX styleable property, a rule in an application stylesheet takes precedence over a setter call; to keep a value from code, bind the property.
