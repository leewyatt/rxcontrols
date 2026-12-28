# Data views and paging

[← Back to README](../README.md#guides) · English | [中文](zh/data-views.md)

## Tree view

`RXTreeView<T>` shows an ordinary tree of `TreeItem`s, and which branches are open stays in the items. The selection and the keyboard cursor stay on their items when rows come or go above them, and the visible rows stay where they are.

A filter shows the matching items with the branches that lead to them. It does not touch the items: once it is cleared, the same branches are open as before.

```java
RXTreeView<String> files = new RXTreeView<>(project);
RXFilterField field = new RXFilterField();
field.textProperty().addListener((obs, old, text) ->
        files.setFilter(text.isBlank() ? null : item -> item.getValue().contains(text)));
```

Children can also come from a server, one page at a time. A branch asks for its first page when it is expanded and for the next one when its end comes close to the visible rows. A `null` cursor in the answer says that the branch is complete. `branchFilter` tells which items can have children before they are loaded.

```java
RXTreeView<Employee> directory = new RXTreeView<>(company);
directory.setBranchFilter(item -> item.getValue().isDepartment());
directory.setItemKeyFactory(Employee::id);
directory.setChildrenLoader(request -> api
        .employees(request.getParent().getValue().id(), (String) request.getCursor())
        .thenApply(reply -> new RXTreeView.Page<>(
                reply.items().stream().map(TreeItem::new).toList(), reply.nextCursor())));
```

Each branch loads on its own. When a request fails, a row at the end of that branch offers to try again. `loadMore` and `reload` do the same from code, and `getLoadState` tells how far a branch is. `itemKeyFactory` recognizes an item in a new answer, so a reload keeps the selection and the open branches.

With `itemDragEnabled` the user moves items by dragging or with Alt+Shift and the arrow keys. The view makes the move at once. Save it in `onItemMoved`, and take it back with `undo()` if that fails:

```java
directory.setItemDragEnabled(true);
// People move between departments, the departments themselves stay.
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

`undo()` returns `false` when a later change makes it impossible, which is when reloading helps. If another save for one of the two parents is still on its way, reload after it, or the old order may come back. To ask first, consume the event of `onItemMoveRequest` and call `apply()` on its move after the user has confirmed. The [showcase](../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/showcase/RXTreeViewShowcase.java) has a switch for each of these cases, and the [demo](../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/RXTreeViewDemo.java) loads a company directory page by page.

All rows have the same height, and a text that is too long ends in an ellipsis. Editing in place is not supported.

## Hierarchy view

`RXHierarchyView<T>` draws a tree of `TreeItem`s as cards that are connected by lines. Use it for organization charts, work plans, tournament brackets and other hierarchies to take in at a glance. The same root item can be shown in an `RXTreeView`.

```java
RXHierarchyView<Employee> chart = new RXHierarchyView<>(director);
chart.setCellFactory(view -> new EmployeeCell());
```

A card is as large as its content, and the cards of one chart can have different sizes. `direction` says to which side the hierarchy grows. It can be changed at any time, and the cards glide to their new places:

```java
chart.setDirection(RXHierarchyView.Direction.LEFT_TO_RIGHT);
```

The cards of one level line up at the edge that faces the root, which is the top edge if the chart grows from top to bottom. `levelAlignment` puts cards that are shorter than others on their level in the middle or at the opposite edge. If the chart grows to a side, the same goes for narrower cards:

```java
chart.setLevelAlignment(RXHierarchyView.LevelAlignment.CENTER);
```

Everything is shown at first. With `collapsible` the user can collapse branches with a button on the edge of a card. Which branches are open is then up to `TreeItem.expanded`, so open the first levels yourself:

```java
chart.setCollapsible(true);
chart.expandToLevel(2);
```

The view is as large as the hierarchy and does not scroll by itself. Put it into a `ScrollPane`, or into an `RXZoomPane` to zoom it as well. In both, the card the user collapses or expands stays where it is on the screen. `scrollTo` brings a card into view and expands the branches above it:

```java
ScrollPane pane = new ScrollPane(chart);
pane.setFitToWidth(true);
pane.setFitToHeight(true);
pane.setPannable(true);
chart.scrollTo(chart.getRoot(), RXScrollAlignment.CENTER);
```

An `RXZoomPane` starts with the whole chart in view. If the cards of a large chart are too small to read then, start at their natural size and at the root:

```java
RXZoomPane pane = new RXZoomPane(chart);
pane.setInitialZoom(1);
chart.scrollTo(chart.getRoot(), RXScrollAlignment.CENTER);
```

Changes of the tree are shown by themselves, and so is another value of a `TreeItem`. After a change inside of a value, call `chart.refresh()`.

Every shown item has a live card, so the view is meant for some hundred cards at a time. An item has one parent; a network, in which a card is below several others, cannot be shown. The [sampler page](../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/pages/RXHierarchyViewSamples.java) has cards with controls that add and delete tasks, and the [showcase](../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/showcase/RXHierarchyViewShowcase.java) has a switch for each property.

## Table view

`RXTableView<S>` shows a list of items in columns. Rows and columns are both virtualized: only those in view have nodes, so a table of a hundred thousand rows and hundreds of columns scrolls like a small one. A column reads its value from the row item. Columns added to another column form a group under one header.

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

A frozen column stays at its edge while the others scroll under it, and `flexGrow` shares out the width that is left. The user resizes a column by dragging the edge of its header, fits it to the rows in view with a double-click there, and moves it by dragging the header.

A click on a header sorts by that column, and Shift-click adds more columns. The table sorts the items in place. When the items are a `SortedList`, bind the comparator of the list to the table's and the list does the sorting; a `FilteredList` under it filters:

```java
FilteredList<Order> filtered = new FilteredList<>(orders);
SortedList<Order> sorted = new SortedList<>(filtered);
sorted.comparatorProperty().bind(table.comparatorProperty());
table.setItems(sorted);
```

The table has no filter of its own. A column with `filterButtonVisible` shows a button in its header, and `onFilterAction` asks the application to show its filter, for example in an `RXPopover` at the anchor of the event. Call `setFiltered(true)` on the column while its filter applies, and the button shows it.

After a new predicate, the row of the cursor is the only one that can still be selected. To keep all the selected rows that pass the filter, select them again:

```java
MultipleSelectionModel<Order> selection = table.getSelectionModel();
List<Order> selected = List.copyOf(selection.getSelectedItems());
filtered.setPredicate(order -> shown.contains(order.status()));
selection.clearSelection();
selected.stream().filter(filtered::contains).forEach(selection::select);
```

`rowNumberColumnVisible` and `selectionColumnVisible` add the built-in columns of row numbers and of check boxes. Items in `getPinnedTopItems()` and `getPinnedBottomItems()` stay above and below the scrolling rows; every pinned row has its nodes, so pin a few. `summaryRowVisible` adds a row at the bottom, with the text each column's `summaryFactory` computes from the items. `Enter` or a double-click on a row fires `onAction`, and `Ctrl+C` (`Cmd+C` on macOS) copies the selected rows as tab-separated text.

Cells are edited in a table with `setEditable(true)`, in the columns whose cell factory makes cells that edit: `RXTextFieldTableCell`, `RXComboBoxTableCell` and `RXCheckBoxTableCell`.

```java
table.setEditable(true);
customer.setCellFactory(RXTextFieldTableCell.forTableColumn());
quantity.setConverter(new IntegerStringConverter());
quantity.setCellFactory(RXTextFieldTableCell.forTableColumn());
status.setCellFactory(RXComboBoxTableCell.forTableColumn(Status.values()));
paid.setCellFactory(RXCheckBoxTableCell.forTableColumn());
```

A double-click, `F2` or `Enter` on the cursor cell, or a click on a cell of a selected row starts the edit; on a cell that can be edited, `Enter` and the double-click do that instead of firing `onAction`. Under multiple selection with the check-box column, a click checks or unchecks the row and does not start an edit. `Enter` commits and `Escape` cancels. The edit is also committed when the focus moves to another control or the mouse is pressed elsewhere in the table. It stays open, with what was typed, while its row is scrolled out of view. On `Enter`, a text the converter rejects keeps the editor open and marks the cell as invalid; when the focus leaves instead, the edit is cancelled.

When the cell value factory returns a property of the item, the committed value is written to it. Rows that are records, or have no properties, need a handler that stores the value. It may put a new item in the place of the old one; when that is the only change it makes to the list, the row stays selected. The index of the event counts the rows of the table; under a sorted or filtered list, the item has another index in the list that stores it:

```java
quantity.setOnEditCommit(event -> orders.set(sorted.getSourceIndexFor(orders, event.getIndex()),
        event.getRowValue().withQuantity(event.getNewValue())));
```

A menu item or a shortcut that saves does not take the focus from the editor; call `table.commitEdit()` first, so that it reads what was typed. Do the same before code closes the tab of the table or replaces its page: an edit that is open when the table leaves the scene is cancelled.

The [showcase](../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/showcase/RXTableViewShowcase.java) has ten thousand orders with all of the above, and the [sampler page](../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/pages/RXTableViewSamples.java) a table of projects with badges, progress bars and a filter, and an editable reading list.

All rows have the same height. Cells are not selected on their own, and `Tab` leaves the table instead of moving to the next cell.

## Spatial view

`RXSpatialView<T>` is a virtualized canvas. Each item of a list has a place of its own on a large plane, and only the items in or near the visible area have a cell. Use it for floor plans, walls of devices, node diagrams and other surfaces with thousands of cards that contain real controls.

```java
RXSpatialView<Shelf> plan = new RXSpatialView<>(shelves);
plan.setItemBoundsFactory(Shelf::getBounds);
plan.setCellFactory(view -> new ShelfCell());
```

The user moves the view by dragging, with the wheel or with the keyboard. To go to an item, for example to the result of a search, select it and bring it to the center:

```java
plan.getSelectionModel().select(shelf);
plan.scrollTo(shelf, RXScrollAlignment.CENTER);
```

The view follows the changes of the list. After a change inside an item, call `refresh`. It reads the position again and updates the cell:

```java
shelf.setBounds(newBounds);
plan.refresh(shelf);
```

When a server sends new objects for the same things again and again, set `itemKeyFactory`. An item with the same key keeps its cell, with the text the user is typing, the focus and a button that is held down, and it stays selected. Replace the content of the list with one call:

```java
floor.setItemKeyFactory(Machine::getId);
// For each report, on the JavaFX thread:
floor.getItems().setAll(report);
```

A cell that leaves the visible area is used for another item, so what the user types has to be stored in the item. The cell that has the focus is not reused; save when a field loses the focus. The [sampler page](../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/pages/RXSpatialViewSamples.java) does this for the notes on its machines.

To draw connections or a grid, put a `Canvas` above the view and draw again whenever `visibleBounds` changes, as the [showcase](../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/showcase/RXSpatialViewShowcase.java) does. `worldBounds` limits how far the view can be moved and can leave a margin around the items. The view does not zoom; for that, use `RXZoomPane`.

The [role-playing world](../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/spatial/RpgWorldDemo.java) is a larger example, in which items of different kinds move in every frame: it calls `refresh(item)` for each one that has moved, follows one of them with `centerOn`, and has a small map in the corner.

## Transfer view

In the [CSV export example](../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/RXTransferViewDemo.java), each field name serves as its own key. Pass the full catalog and the saved column order to `load`. Here the source order stays fixed while users can reorder the export columns.

```java
RXTransferView<String, String> columns = new RXTransferView<>(field -> field);
columns.setTargetHeaderText("Export order");
columns.setSourceReorderable(false);
columns.load(List.of("name", "email", "city"), List.of("email", "name"));
```

Single arrows move marked rows. Double arrows move all eligible matches, including rows outside the viewport. Filtering and marking leave the export order unchanged. Save the immutable list from `getTargetKeys()` or observe `targetKeysProperty()` for changes. `getSourceItems()` and `getTargetItems()` return the items of each side in their current order. The [project members example](../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/pages/RXTransferViewSamples.java) uses stable IDs for people with the same name, customizes search with `setFilterFactory` and names the searchable fields with `setSearchPromptText`.

## Cells for custom rendering

The views and the search field also expose these cell types for custom rendering.

`RXListCell<T>`, `RXListSectionHeaderCell`, `RXTreeCell<T>`, `RXHierarchyCell<T>`, `RXTableRow<S>`, `RXTableCell<S, T>`, `RXTileCell<T>`, `RXTileSectionHeaderCell`, `RXMasonryCell<T>`, `RXSpatialCell<T>`, `RXKanbanCardCell<T>`, `RXCascaderCell<T>`, and `RXSearchFieldCell<T>`.

## Pagination and paged loading

`RXPaginationModel` holds the total, page size, page count and current page. Multiple bars can share one model. `RXPageLoader<T>` exposes the requested rows, loading state and last error, discarding results from superseded requests. `RXPagedPane<T>` combines the model, bar, loader and an `RXStatePane`.

By default the pagination bar sits at the bottom right. To put it above the content and center it in the space between two actions, configure the row on the pane.

```java
paged.setPaginationSide(RXPagedPane.PaginationSide.TOP);
paged.setPaginationLeading(refreshButton);
paged.setPaginationTrailing(exportButton);
paged.setPaginationHalignment(HPos.CENTER);
```
