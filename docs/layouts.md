# Layouts

[← Back to README](../README.md#guides) · English | [中文](zh/layouts.md)

## Dashboard

In the [dashboard example](../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/pages/RXDashboardPaneSamples.java), drag a card to move it or drag its right or bottom edge to resize it. Capture the arrangement with `getLayout()` and restore it with `applyLayout()`.

## Layout animations

On `RXFlowPane`, `RXTilePane`, `RXMasonryPane` and `RXDashboardPane`, use `addAnimated` or `addAllAnimated` for a fade-in. Items added directly to the list appear immediately. With `animated` enabled, existing items can still glide to their new positions.

Flow, tile and masonry panes also offer `removeAnimated`, `removeAllAnimated` and `clearAnimated`. Fading children leave the layout immediately and leave `getChildren()` when the fade ends. Direct list removals are immediate, including removals from a dashboard's `getCards()`.
