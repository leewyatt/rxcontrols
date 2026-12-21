# 值流与组件通信

[← 返回 README](../../README_zh.md#指南) · [English](../value-streams.md) | 中文

`io.github.leewyatt.rxcontrols.utils.stream` 包提供运行在 JavaFX 应用线程上的值流。可以用它组合多个属性的值、对输入做防抖或节流、跟踪忙碌状态，以及丢弃后台任务的过期结果。

- `RXStreams` —— 从属性、可观察列表、JavaFX 原生事件（`events`）、定时器、Future 和自定义来源创建流。
- `RXObservableStream` —— 流及其操作符。
- `RXTaskStream` —— 异步操作符返回的流，增加 `cancelOn`。
- `RXSubject` —— 把应用事件广播给当前所有订阅者。
- `RXSubscription` —— `subscribe` 返回的句柄，调用 `unsubscribe()` 退订。
- `RXEmitter` —— 接收流的值和错误。

**一次发布，多个组件独立响应。** 用 `RXStreams.subject()` 就能在窗口内建立一条类型安全的事件总线。下面的按钮只负责发布文件名，标题和历史记录各自订阅。连续两次打开同一文件，两个订阅者都会收到两次事件。

```java
RXSubject<String> opened = RXStreams.subject();
RXSubscription views = RXSubscription.combine(
        opened.subscribe(title::setText),
        opened.subscribe(name -> history.getItems().add(0, name)));

openButton.setOnAction(event -> opened.emit("Route.txt"));
stage.setOnHidden(event -> views.unsubscribe());
```

在 FX 线程上调用 `emit` 会同步分发每个事件，新订阅者只收到订阅之后的事件。后台线程上报进度可以用 `post`，它只保留最新的待投递值，可能跳过中间更新。

在 Sampler 的 **RXStreams** 页面，试试 **Component communication** 卡片。暂停历史记录后，文件预览仍会更新。在 **Open demo** 菜单里，[Component communication](../../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/stream/ComponentCommunicationDemo.java) 展示一个小型文本编辑器。选中文件时，编辑器和面包屑各自收到同一条选择事件。点击面包屑中的目录，文件树会收到导航请求并选中对应目录。[Message bus](../../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/stream/MessageBusDemo.java) 演示一个订阅者记录全部消息，另一个只筛选紧急消息并做防抖。
