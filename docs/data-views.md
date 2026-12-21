# Data views and paging

[← Back to README](../README.md#guides) · English | [中文](zh/data-views.md)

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

`RXListCell<T>`, `RXListSectionHeaderCell`, `RXTileCell<T>`, `RXTileSectionHeaderCell`, `RXMasonryCell<T>`, `RXKanbanCardCell<T>`, `RXCascaderCell<T>`, and `RXSearchFieldCell<T>`.

## Pagination and paged loading

`RXPaginationModel` holds the total, page size, page count and current page. Multiple bars can share one model. `RXPageLoader<T>` exposes the requested rows, loading state and last error, discarding results from superseded requests. `RXPagedPane<T>` combines the model, bar, loader and an `RXStatePane`.

By default the pagination bar sits at the bottom right. To put it above the content and center it in the space between two actions, configure the row on the pane.

```java
paged.setPaginationSide(RXPagedPane.PaginationSide.TOP);
paged.setPaginationLeading(refreshButton);
paged.setPaginationTrailing(exportButton);
paged.setPaginationHalignment(HPos.CENTER);
```
