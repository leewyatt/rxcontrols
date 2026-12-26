# 对话框与覆盖层

[← 返回 README](../../README_zh.md#指南) · [English](../overlays.md) | 中文

常用对话框可通过 `RXDialogs` 创建，短消息可通过 `RXSnackbars` 显示。`RXPopupMenu` 和 `RXPopover` 使用锚定到节点的独立弹窗。打开 `RXPopover` 时焦点通常移入弹窗，悬停打开时焦点留在原处。

`RXDialogs.busy(owner, indicator, message)` 支持自定义的忙碌指示节点，消息可以留空。指示节点仅用于展示，需要取消按钮等交互内容时请直接使用 `RXDialog`。

## 命令面板

每个窗口保留一个 `RXCommandPalette`，用按钮和快捷键打开。用户选定命令后，面板先关闭并归还焦点，再调用命令的处理器。

```java
RXCommandPalette palette = new RXCommandPalette();
RXCommand theme = new RXCommand("切换主题");
theme.getChildren().addAll(
        new RXCommand("浅色", event -> useLightTheme()),
        new RXCommand("深色", event -> useDarkTheme()));
RXCommand settings = new RXCommand("打开设置", event -> openSettings());
settings.getKeywords().addAll("偏好", "选项");
palette.getCommands().addAll(settings, theme);

Scene scene = new Scene(new RXOverlayPane(root));
scene.getAccelerators().put(KeyCombination.valueOf("Shortcut+Shift+P"), () -> palette.show(root));
```

[编辑器示例](../../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/RXCommandPaletteDemo.java)演示菜单和面板共用一个动作。命令可以随时添加、禁用或移除。`getRecentCommands()` 返回最近执行的命令，搜索框为空时它们排在最前面。

## 选择宿主

将场景根节点包进 `RXOverlayPane`，覆盖层即可铺满窗口。也可以只包住页面的某个区域。查找从发起请求的节点自身开始，优先使用最近的宿主。如需在最外层显示，可用 `RXOverlayPane.findOutermost(owner)` 查找最外层宿主，找到后将该宿主作为 owner 传入。对话框内的验证提示位于所属对话框上方，后续弹出的模态框会遮住这些提示。

对话框、命令面板、消息条和引导可以沿弹窗的 owner 继续查找外部宿主。粒子效果、导航菜单面板和验证反馈需要在自身窗口内找到宿主。

找不到宿主时，显示对话框、命令面板或消息条、启动引导、调用 `RXNavigationMenu.show(item)` 会抛出 `IllegalStateException`。粒子效果、用户操作触发的导航菜单面板和验证提示会记录警告并保持隐藏。
