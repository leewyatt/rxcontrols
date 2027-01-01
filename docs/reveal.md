# Entrance and exit animations

[← Back to README](../README.md#guides) · English | [中文](zh/reveal.md)

`RXReveal` animates nodes that are already in your layout. The children of an `HBox` or a `GridPane` can enter one after the other without a new container.

## Show and hide

```java
RXReveal details = new RXReveal(detailsCard);
button.setOnAction(e -> details.toggle());
```

`show()`, `hide()` and `toggle()` may be called at any time. Nodes on their way turn round where they are, and nodes still waiting for their turn stay as they are. A hidden node is invisible and cannot be clicked or reached with Tab, but it keeps its place in the layout. To close the gap as soon as it has left, bind `managed`:

```java
detailsCard.managedProperty().bind(detailsCard.visibleProperty());
```

Where the content below should slide up with it, use `RXTitledPane`. To start with the details closed, call `hide()` before the page is shown.

`onHidden` is called when all nodes have left, for example to put other content in their place.

## When a page is shown

```java
RXReveal cards = new RXReveal(row.getChildren());
cards.playEntrance();
```

`playEntrance()` waits until the nodes are on display. For a page that is kept and shown again, call it each time you switch to the page. A card that is added later enters by itself with `new RXReveal(card).playEntrance()`.

## On scroll

```java
RXReveal features = new RXReveal(featureRow.getChildren());
features.setShowTrigger(RXReveal.ShowTrigger.ONCE_IN_VIEW);
```

Each node enters when 30% of it can be seen in the scroll panes around it and in the window; change the part with `viewThreshold`. There is nothing to install on the `ScrollPane`.

| Trigger | Enters | Leaves |
|---|---|---|
| `MANUAL` | by command only | by command only |
| `ONCE_IN_VIEW` | the first time it comes into view | no |
| `EACH_TIME_IN_VIEW` | each time, after it was out of view completely | no |
| `WHILE_IN_VIEW` | each time | while the last part of it scrolls out, at either edge |

Nodes that come into view together start in turn. To start them together, set `staggerDelay` to zero. After `hide()` the nodes stay hidden however far the page is scrolled, until `show()` or `playEntrance()`.

When the page is dropped while its nodes live on, `dispose()` ends the motion and gives back everything that was borrowed.

## Motion

```java
cards.setEnterFrom(RXReveal.Pose.offset(-32, 0).withScale(0.9));
cards.setExitTo(RXReveal.Pose.FADE);
cards.setStaggerDelay(Duration.millis(100));
cards.setExitReversed(false);
```

Nodes enter in the order of the list, and the last one leaves first unless `exitReversed` is off. `enterDuration` and `exitDuration` set the pace; an `exitDuration` of zero leaves an entrance only. Bind `animated` to the setting with which your application reduces motion; without animation every command takes effect at once.

The nodes keep their own opacity, translation, rotation, style sheets and layout animations. While a node moves, `getOpacity()` may return a value on the way. Do not bind `visible` of a node.
