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

## 层级图

`RXHierarchyView<T>` 把一棵 `TreeItem` 树画成用连线连接的卡片，适合组织架构、工作计划、比赛对阵等需要一眼看清全貌的层级。同一个根条目也可以交给 `RXTreeView` 显示。

```java
RXHierarchyView<Employee> chart = new RXHierarchyView<>(director);
chart.setCellFactory(view -> new EmployeeCell());
```

卡片的大小由内容决定，同一张图里的卡片可以大小不一。`direction` 决定层级朝哪一侧展开，可以随时切换，卡片会平滑移动到新位置：

```java
chart.setDirection(RXHierarchyView.Direction.LEFT_TO_RIGHT);
```

同一层的卡片默认在靠根的一侧对齐，从上到下展开时就是顶部对齐。同一层的卡片高矮不一时，可以用 `levelAlignment` 改为居中，或者对齐到远离根的一侧。向左右展开时，它决定宽窄不一的卡片怎么对齐：

```java
chart.setLevelAlignment(RXHierarchyView.LevelAlignment.CENTER);
```

默认全部显示。开启 `collapsible` 后，用户可以点卡片边缘的按钮折叠分支。这时哪些分支展开由 `TreeItem.expanded` 决定，所以要自己先展开前几层：

```java
chart.setCollapsible(true);
chart.expandToLevel(2);
```

控件和整张图一样大，自己不滚动。把它放进 `ScrollPane`；需要缩放时放进 `RXZoomPane`。在这两种容器里，用户折叠或展开的那张卡片在屏幕上的位置不变。`scrollTo` 把某张卡片移到可见范围，并展开它上面的分支：

```java
ScrollPane pane = new ScrollPane(chart);
pane.setFitToWidth(true);
pane.setFitToHeight(true);
pane.setPannable(true);
chart.scrollTo(chart.getRoot(), RXScrollAlignment.CENTER);
```

`RXZoomPane` 打开时显示整张图。图很大、卡片小到看不清时，可以从原始大小和根卡片开始：

```java
RXZoomPane pane = new RXZoomPane(chart);
pane.setInitialZoom(1);
chart.scrollTo(chart.getRoot(), RXScrollAlignment.CENTER);
```

树的增删、移动，以及给 `TreeItem` 换一个值，画面都会自动更新。只改了值对象内部的数据时，调用 `chart.refresh()`。

每个显示出来的条目都有一张真实的卡片，所以适合同时显示几百张卡片。一个条目只有一个父条目，不能表示一张卡片同时属于多个上级的网状关系。[示例页](../../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/pages/RXHierarchyViewSamples.java)演示了在卡片上添加和删除任务，[交互示例](../../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/showcase/RXHierarchyViewShowcase.java)可以逐项调整各个属性。

## 表格

`RXTableView<S>` 把一个列表按列显示。行和列都是虚拟化的：只有看得见的行和列才有节点，十万行、几百列的表格滚动起来和小表格一样流畅。列从行对象里取值；把列加到另一列里，它们就成为同一个表头下的一组。

```java
RXTableView<Order> table = new RXTableView<>(orders);
RXTableColumn<Order, String> number = new RXTableColumn<>("Order");
number.setCellValueFactory(features -> features.getValue().numberProperty());
number.setFrozenSide(RXTableColumn.FrozenSide.START);
RXTableColumn<Order, String> customer = new RXTableColumn<>("Customer");
customer.setCellValueFactory(features -> features.getValue().customerProperty());
customer.setFlexGrow(1);
RXTableColumn<Order, Object> shipping = new RXTableColumn<>("Shipping");
shipping.getColumns().addAll(carrier, shippedOn);
table.getColumns().addAll(number, customer, shipping);
```

冻结的列停在表格一侧，其他列从它下面滚过；`flexGrow` 分配剩余的宽度。用户拖动表头的边缘调整列宽，双击边缘让列宽适应可见的行，拖动表头调整列的顺序。

点击表头按这一列排序，按住 Shift 点击可以追加排序列。表格默认直接对列表排序。列表是 `SortedList` 时，把它的比较器绑定到表格的比较器，由列表来排序；下面再套一层 `FilteredList` 就能筛选：

```java
FilteredList<Order> filtered = new FilteredList<>(orders);
SortedList<Order> sorted = new SortedList<>(filtered);
sorted.comparatorProperty().bind(table.comparatorProperty());
table.setItems(sorted);
```

表格自己不做筛选。列的 `filterButtonVisible` 为 `true` 时，表头上显示一个筛选按钮；点击它触发 `onFilterAction`，由应用显示自己的筛选界面，例如在事件给出的锚点上弹出一个 `RXPopover`。筛选生效期间对这一列调用 `setFiltered(true)`，按钮会显示为已筛选。

更换筛选条件后，最多只有光标所在的那一行保持选中。要让通过筛选的行都保持选中，就重新选中它们：

```java
MultipleSelectionModel<Order> selection = table.getSelectionModel();
List<Order> selected = List.copyOf(selection.getSelectedItems());
filtered.setPredicate(order -> shown.contains(order.status()));
selection.clearSelection();
selected.stream().filter(filtered::contains).forEach(selection::select);
```

`rowNumberColumnVisible` 和 `selectionColumnVisible` 显示内置的行号列和勾选列。`getPinnedTopItems()` 和 `getPinnedBottomItems()` 里的行停在滚动区的上方和下方；固定的行每一行都有自己的节点，只适合固定少量的行。`summaryRowVisible` 在底部显示合计行，每一列的文字由该列的 `summaryFactory` 根据全部行算出。在行上按 `Enter` 或双击触发 `onAction`，`Ctrl+C`（macOS 上是 `Cmd+C`）把选中的行复制为制表符分隔的文本。

表格 `setEditable(true)` 之后，单元格工厂返回可编辑单元格的列就可以编辑：`RXTextFieldTableCell`、`RXComboBoxTableCell` 和 `RXCheckBoxTableCell`。

```java
table.setEditable(true);
customer.setCellFactory(RXTextFieldTableCell.forTableColumn());
quantity.setConverter(new IntegerStringConverter());
quantity.setCellFactory(RXTextFieldTableCell.forTableColumn());
status.setCellFactory(RXComboBoxTableCell.forTableColumn(Status.values()));
paid.setCellFactory(RXCheckBoxTableCell.forTableColumn());
```

双击单元格、在光标所在的单元格上按 `F2` 或 `Enter`、或者点击已选中行里的单元格，开始编辑；单元格可以编辑时，`Enter` 和双击开始编辑，不触发 `onAction`。多选并且显示勾选列时，单击是勾选或取消勾选这一行，不开始编辑。`Enter` 提交，`Escape` 取消。焦点移到别的控件，或者在表格别处按下鼠标，也会提交。正在编辑的行滚出可见区域时编辑不会结束，滚回来输入的内容还在。按 `Enter` 时转换器不接受输入的文字，编辑框保持打开，单元格标记为无效；焦点离开时不接受，这次编辑取消。

单元格取值工厂返回的是行对象的属性时，提交的值直接写回这个属性。行是记录类型或者没有属性时，需要自己的处理器来保存。处理器可以用新对象替换原来的行；处理器对列表只做这一处改动时，这一行保持选中。事件里的行号是表格里的行号；表格显示的是排序或过滤后的列表时，这一行在存放数据的列表里是另一个位置：

```java
quantity.setOnEditCommit(event -> orders.set(sorted.getSourceIndexFor(orders, event.getIndex()),
        event.getRowValue().withQuantity(event.getNewValue())));
```

菜单项或快捷键执行保存时不会让编辑框失去焦点，先调用 `table.commitEdit()`，才能读到刚输入的内容。用代码关闭表格所在的标签页或者换掉它所在的页面之前，也要先调用一次：表格离开场景时，还没结束的编辑会被取消。

[交互示例](../../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/showcase/RXTableViewShowcase.java)用一万条订单演示了上面这些功能，[示例页](../../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/pages/RXTableViewSamples.java)里有一个带状态标签、进度条和筛选的项目表格，还有一个可以编辑的阅读清单。

所有行高度相同。不支持单独选中单元格；按 `Tab` 会离开表格，不会移到下一个单元格。

## 二维画布

`RXSpatialView<T>` 是虚拟化的画布：列表里的每个条目在一个大平面上有自己的位置，只有可见范围内和附近的条目才有 Cell。适合平面图、设备墙、节点图等界面，可以摆放成千上万张带真实控件的卡片。

```java
RXSpatialView<Shelf> plan = new RXSpatialView<>(shelves);
plan.setItemBoundsFactory(Shelf::getBounds);
plan.setCellFactory(view -> new ShelfCell());
```

用户可以拖动画面，也可以用滚轮或键盘移动。要跳到某个条目，例如搜索结果，先选中它，再把它移到中间：

```java
plan.getSelectionModel().select(shelf);
plan.scrollTo(shelf, RXScrollAlignment.CENTER);
```

列表增删条目后，画面自动更新。条目内部的数据变了就调用 `refresh`，它会重新读取位置并更新 Cell：

```java
shelf.setBounds(newBounds);
plan.refresh(shelf);
```

如果服务端定时发来同一批东西的新对象，请设置 `itemKeyFactory`。编号相同的条目沿用原来的 Cell：正在输入的文字、焦点和按住的按钮都不受影响，选中也会保留。列表内容要用一次调用换完：

```java
floor.setItemKeyFactory(Machine::getId);
// 每次收到数据时，在 JavaFX 线程上执行：
floor.getItems().setAll(report);
```

Cell 离开可见范围后会给别的条目使用，所以用户输入的内容要存进条目。有焦点的 Cell 不会被挪用，在输入框失去焦点时保存即可。[示例页](../../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/pages/RXSpatialViewSamples.java)里的设备备注就是这样写的。

要画连线或网格，在控件上面叠一个 `Canvas`，每次 `visibleBounds` 变化时重画，写法见[交互示例](../../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/showcase/RXSpatialViewShowcase.java)。`worldBounds` 限定画面能移动的范围，也可以用来在条目四周留出边距。这个控件不支持缩放，需要缩放时用 `RXZoomPane`。

[RPG 小世界](../../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/spatial/RpgWorldDemo.java)是一个更完整的例子，里面有多种条目，每一帧都在移动：条目移动后调用 `refresh(item)`，用 `centerOn` 让画面跟着主角走，角落里还有一张小地图。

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

`RXListCell<T>`、`RXListSectionHeaderCell`、`RXTreeCell<T>`、`RXHierarchyCell<T>`、`RXTableRow<S>`、`RXTableCell<S, T>`、`RXTileCell<T>`、`RXTileSectionHeaderCell`、`RXMasonryCell<T>`、`RXSpatialCell<T>`、`RXKanbanCardCell<T>`、`RXCascaderCell<T>` 和 `RXSearchFieldCell<T>`。

## 分页与分页加载

`RXPaginationModel` 保存总数、每页条数、总页数和当前页。多个分页栏可以共用同一模型。`RXPageLoader<T>` 提供当前页数据、加载状态和最近一次错误，并丢弃过期请求的结果。`RXPagedPane<T>` 将模型、分页栏、加载器和 `RXStatePane` 组合起来。

分页器默认靠右显示在内容下方。下面把分页栏移到顶部，让分页器在刷新和导出按钮之间的剩余空间内居中。

```java
paged.setPaginationSide(RXPagedPane.PaginationSide.TOP);
paged.setPaginationLeading(refreshButton);
paged.setPaginationTrailing(exportButton);
paged.setPaginationHalignment(HPos.CENTER);
```
