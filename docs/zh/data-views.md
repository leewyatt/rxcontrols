# 数据视图与分页

[← 返回 README](../../README_zh.md#指南) · [English](../data-views.md) | 中文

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

`RXListCell<T>`、`RXListSectionHeaderCell`、`RXTileCell<T>`、`RXTileSectionHeaderCell`、`RXMasonryCell<T>`、`RXKanbanCardCell<T>`、`RXCascaderCell<T>` 和 `RXSearchFieldCell<T>`。

## 分页与分页加载

`RXPaginationModel` 保存总数、每页条数、总页数和当前页。多个分页栏可以共用同一模型。`RXPageLoader<T>` 提供当前页数据、加载状态和最近一次错误，并丢弃过期请求的结果。`RXPagedPane<T>` 将模型、分页栏、加载器和 `RXStatePane` 组合起来。

分页器默认靠右显示在内容下方。下面把分页栏移到顶部，让分页器在刷新和导出按钮之间的剩余空间内居中。

```java
paged.setPaginationSide(RXPagedPane.PaginationSide.TOP);
paged.setPaginationLeading(refreshButton);
paged.setPaginationTrailing(exportButton);
paged.setPaginationHalignment(HPos.CENTER);
```
