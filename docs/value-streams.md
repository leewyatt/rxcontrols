# Value streams and component communication

[← Back to README](../README.md#guides) · English | [中文](zh/value-streams.md)

Streams in `io.github.leewyatt.rxcontrols.utils.stream` run on the JavaFX Application Thread. Use them to combine property values, debounce or throttle input, track busy state, and discard stale results from background work.

- `RXStreams` — creates streams from properties, observable lists, JavaFX events (`events`), timers, futures, and custom sources.
- `RXObservableStream` — a stream and its operators.
- `RXTaskStream` — the stream returned by asynchronous operators, with `cancelOn` for cancellation.
- `RXSubject` — broadcasts application events to all current subscribers.
- `RXSubscription` — the handle returned by `subscribe`. Call `unsubscribe()` to stop listening.
- `RXEmitter` — receives the values and errors of a stream.

**One event, multiple views.** Use `RXStreams.subject()` to create a typed event bus for a window. The button publishes a file name without knowing which views are listening. Open the same file twice and both subscribers receive two events.

```java
RXSubject<String> opened = RXStreams.subject();
RXSubscription views = RXSubscription.combine(
        opened.subscribe(title::setText),
        opened.subscribe(name -> history.getItems().add(0, name)));

openButton.setOnAction(event -> opened.emit("Route.txt"));
stage.setOnHidden(event -> views.unsubscribe());
```

On the FX thread, `emit` delivers each event synchronously. New subscribers receive only future events. For progress updates from a worker thread, use `post`. It keeps only the latest pending value, so intermediate updates can be skipped.

In the Sampler, use the **Component communication** card on the **RXStreams** page to pause history while the preview keeps updating. Under **Open demo**, [Component communication](../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/stream/ComponentCommunicationDemo.java) opens a small text editor. A selection in the file tree updates both the editor and the breadcrumb trail. Clicking a folder in the trail sends a navigation request back to the tree. [Message bus](../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/stream/MessageBusDemo.java) shows how one subscriber can filter and debounce urgent messages while another logs every message.
