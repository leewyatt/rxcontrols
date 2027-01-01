# Entrance and exit animations

[← Back to README](../README.md#guides) · English | [中文](zh/reveal.md)

`RXReveal` animates nodes that are already in your layout. The children of an `HBox` or a `GridPane` can enter one after the other without a new container.

## Enter when they come into view

```java
new RXReveal(row.getChildren());
```

Each node enters the first time 30% of it can be seen in the scroll panes around it and in the window: when the page opens, or when it is scrolled to. Change the part with `viewThreshold`. There is nothing to install on the `ScrollPane`.

`showTrigger` decides what happens after that:

| Trigger | Enters | Leaves |
|---|---|---|
| `ONCE_IN_VIEW` (default) | the first time it comes into view | no |
| `EACH_TIME_IN_VIEW` | each time, after it was out of view completely | no |
| `WHILE_IN_VIEW` | each time | while the last part of it scrolls out, at either edge |
| `MANUAL` | by command only | by command only |

Nodes that come into view together start in turn. To start them together, set `staggerDelay` to zero.

When the page itself fades or slides in, that transition may cover the entrance. `enterDelay` holds the first node back:

```java
RXReveal cards = new RXReveal(row.getChildren());
cards.setEnterDelay(Duration.millis(200));
```

It applies to every entrance, also to nodes that are scrolled to, so give the nodes at the top of the page an `RXReveal` of their own if only they should wait.

To play the entrance again on a page that is kept, call `playEntrance()` each time you switch to the page, or use `EACH_TIME_IN_VIEW`. `playEntrance()` may be called before the page is on display, and `onShown` is called when the nodes that come into view first have arrived.

When the page is dropped while its nodes live on, `dispose()` ends the motion and gives back everything that was borrowed.

## Show and hide with a button

```java
RXReveal details = new RXReveal(detailsCard);
details.setShowTrigger(RXReveal.ShowTrigger.MANUAL);
button.setOnAction(e -> details.toggle());
```

`MANUAL` keeps the card from playing an entrance when the page opens. The commands work with every trigger: after `hide()` the nodes stay hidden however far the page is scrolled, until `show()` or `playEntrance()`.

`show()`, `hide()` and `toggle()` may be called at any time. Nodes on their way turn round where they are, and nodes still waiting for their turn stay as they are. A hidden node is invisible and cannot be clicked or reached with Tab, but it keeps its place in the layout. To close the gap as soon as it has left, bind `managed`:

```java
detailsCard.managedProperty().bind(detailsCard.visibleProperty());
```

Where the content below should slide up with it, use `RXTitledPane`. To start with the details closed, call `hide()` before the page is shown.

`onHidden` is called when all nodes have left, for example to put other content in their place.

## Motion

```java
RXReveal cards = new RXReveal(row.getChildren());
cards.setEnterFrom(RXReveal.Pose.offset(-32, 0).withScale(0.9));
cards.setExitTo(RXReveal.Pose.FADE);
cards.setStaggerDelay(Duration.millis(100));
cards.setExitReversed(false);
```

Nodes enter in the order of the list, and the last one leaves first unless `exitReversed` is off. `enterDuration` and `exitDuration` set the pace; an `exitDuration` of zero leaves an entrance only. Bind `animated` to the setting with which your application reduces motion; without animation every command takes effect at once.

The nodes keep their own opacity, translation, rotation, style sheets and layout animations. While a node moves, `getOpacity()` may return a value on the way. Do not bind `visible` of a node.
