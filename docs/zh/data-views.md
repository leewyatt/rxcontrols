# 数据视图与分页

[← 返回 README](../../README_zh.md#指南) · [English](../data-views.md) | 中文

## 树

`RXTreeView<T>` 直接显示由 `TreeItem` 组成的树，展开状态保存在条目里。上方的行增加或减少时，选中项和键盘光标跟着原来的条目走，正在看的行也不会移位。

设置筛选条件后，只显示匹配的条目和通向它们的分支。筛选不改动条目，清除后，原来展开的分支仍然展开。

```java
RXTreeView<String> files = new RXTreeView<>(project);
RXFilterField field = new RXFilterField();
field.textProperty().addListener((obs, old, text) ->
        files.setFilter(text.isBlank() ? null : item -> item.getValue().contains(text)));
```

子项也可以由服务端分页返回。分支在展开时请求第一页，末尾接近可见区域时再请求下一页。返回的游标为 `null` 表示该分支已加载完。`branchFilter` 用来判断哪些条目在加载之前就可以展开。

```java
RXTreeView<Employee> directory = new RXTreeView<>(company);
directory.setBranchFilter(item -> item.getValue().isDepartment());
directory.setItemKeyFactory(Employee::id);
directory.setChildrenLoader(request -> api
        .employees(request.getParent().getValue().id(), (String) request.getCursor())
        .thenApply(reply -> new RXTreeView.Page<>(
                reply.items().stream().map(TreeItem::new).toList(), reply.nextCursor())));
```

各分支独立加载。请求失败时，该分支末尾会出现一行重试提示。代码里可以调用 `loadMore` 和 `reload`，用 `getLoadState` 查询分支的加载状态。`itemKeyFactory` 用来在新的结果里认出原来的条目，重新加载后选中项和展开的分支都能保留。

打开 `itemDragEnabled` 后，用户可以拖动条目，也可以用 Alt+Shift 加方向键移动。控件会立即移动条目。在 `onItemMoved` 里保存，保存失败就用 `undo()` 撤回：

```java
directory.setItemDragEnabled(true);
// 员工可以调换部门，部门本身不能移动。
directory.setDropValidator(move -> !move.getItem().getValue().isDepartment());
directory.setOnItemMoved(event -> {
    RXTreeView.ItemMove<Employee> move = event.getMove();
    api.save(move.getItem().getValue(), move.getNewParent().getValue())
            .whenComplete((done, error) -> Platform.runLater(() -> {
                if (error != null && !move.undo()) {
                    directory.reload(move.getOldParent());
                    directory.reload(move.getNewParent());
                }
            }));
});
```

如果之后的改动使撤回无法进行，`undo()` 返回 `false`，这时重新加载即可。如果这两个父节点还有别的保存没有返回，等它完成后再重新加载，否则可能又显示旧的顺序。需要先确认时，消费 `onItemMoveRequest` 的事件，等用户确认后再对其中的移动调用 `apply()`。[交互示例](../../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/showcase/RXTreeViewShowcase.java)为这些情况都提供了开关，[演示](../../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/RXTreeViewDemo.java)是一个分页加载的公司通讯录。

所有行高度相同，过长的文字以省略号结尾。不支持在行内编辑。

## 穿梭框

[CSV 导出示例](../../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/RXTransferViewDemo.java)直接用字段名作为键。调用 `load` 时传入完整字段列表和已保存的导出列顺序。下面的配置固定了来源栏顺序，用户仍可调整导出列的顺序。

```java
RXTransferView<String, String> columns = new RXTransferView<>(field -> field);
columns.setTargetHeaderText("Export order");
columns.setSourceReorderable(false);
columns.load(List.of("name", "email", "city"), List.of("email", "name"));
```

单箭头移动已勾选的行，双箭头移动所有匹配且允许移动的行，包括需要滚动才能看到的行。搜索和勾选都不会改变导出顺序。保存时读取 `getTargetKeys()` 返回的不可变列表，也可以监听 `targetKeysProperty()` 获取变更。`getSourceItems()` 和 `getTargetItems()` 按当前顺序返回两栏的全部条目。[项目成员示例](../../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/pages/RXTransferViewSamples.java)用稳定的 ID 区分同名成员，通过 `setFilterFactory` 自定义搜索规则，并用 `setSearchPromptText` 提示可搜索的字段。

## 自定义渲染用的 Cell

视图和搜索框还提供以下 Cell 类型，便于自定义渲染。

`RXListCell<T>`、`RXListSectionHeaderCell`、`RXTreeCell<T>`、`RXTileCell<T>`、`RXTileSectionHeaderCell`、`RXMasonryCell<T>`、`RXKanbanCardCell<T>`、`RXCascaderCell<T>` 和 `RXSearchFieldCell<T>`。

## 分页与分页加载

`RXPaginationModel` 保存总数、每页条数、总页数和当前页。多个分页栏可以共用同一模型。`RXPageLoader<T>` 提供当前页数据、加载状态和最近一次错误，并丢弃过期请求的结果。`RXPagedPane<T>` 将模型、分页栏、加载器和 `RXStatePane` 组合起来。

分页器默认靠右显示在内容下方。下面把分页栏移到顶部，让分页器在刷新和导出按钮之间的剩余空间内居中。

```java
paged.setPaginationSide(RXPagedPane.PaginationSide.TOP);
paged.setPaginationLeading(refreshButton);
paged.setPaginationTrailing(exportButton);
paged.setPaginationHalignment(HPos.CENTER);
```
