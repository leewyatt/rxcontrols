package io.github.leewyatt.rxcontrols.skins;

import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.layout.Region;

import java.util.ArrayList;
import java.util.List;

/**
 * A list in a BBCode document: a column with the markers, as wide as the widest one, and next to it
 * the items. A marker is on the first line of its item.
 */
final class BBCodeItemList extends Region {

    private final double spacing;
    private final List<Region> markers = new ArrayList<>();
    private final List<Region> items = new ArrayList<>();

    // A layout pass asks several times: without this, each list in a list would double the time
    private double[] rowHeights;
    private double rowHeightsWidth;

    BBCodeItemList(double spacing) {
        this.spacing = spacing;
        getStyleClass().add("list");
    }

    /**
     * Adds an item.
     *
     * @param marker what is in front of it: text, or a shape
     * @param item   the content
     */
    void add(Region marker, Region item) {
        markers.add(marker);
        items.add(item);
    }

    void complete() {
        List<Node> nodes = new ArrayList<>(markers);
        nodes.addAll(items);
        getChildren().setAll(nodes);
    }

    @Override
    public Orientation getContentBias() {
        return Orientation.HORIZONTAL;
    }

    @Override
    public void requestLayout() {
        rowHeights = null;
        super.requestLayout();
    }

    // Snapped, so that the items are measured with the width that they get
    private double markerWidth() {
        double width = 0;
        for (Region marker : markers) {
            width = Math.max(width, marker.prefWidth(-1));
        }
        return snapSizeX(width);
    }

    @Override
    protected double computeMinWidth(double height) {
        double width = 0;
        for (Region item : items) {
            width = Math.max(width, item.minWidth(-1));
        }
        return snappedLeftInset() + markerWidth() + width + snappedRightInset();
    }

    @Override
    protected double computePrefWidth(double height) {
        double width = 0;
        for (Region item : items) {
            width = Math.max(width, item.prefWidth(-1));
        }
        return snappedLeftInset() + markerWidth() + width + snappedRightInset();
    }

    @Override
    protected double computePrefHeight(double width) {
        double itemWidth = width < 0 ? -1
                : Math.max(0, width - snappedLeftInset() - snappedRightInset() - markerWidth());
        double height = snapSpaceY(spacing) * Math.max(0, items.size() - 1);
        for (double rowHeight : rowHeightsFor(itemWidth)) {
            height += rowHeight;
        }
        return snappedTopInset() + height + snappedBottomInset();
    }

    @Override
    protected double computeMinHeight(double width) {
        return computePrefHeight(width);
    }

    private double[] rowHeightsFor(double itemWidth) {
        if (rowHeights != null && rowHeightsWidth == itemWidth) {
            return rowHeights;
        }
        double[] heights = new double[items.size()];
        for (int i = 0; i < heights.length; i++) {
            heights[i] = snapSizeY(Math.max(items.get(i).prefHeight(itemWidth), markers.get(i).prefHeight(-1)));
        }
        rowHeights = heights;
        rowHeightsWidth = itemWidth;
        return heights;
    }

    @Override
    protected void layoutChildren() {
        double markerWidth = markerWidth();
        double itemX = snappedLeftInset() + markerWidth;
        double itemWidth = Math.max(0, getWidth() - itemX - snappedRightInset());
        double[] heights = rowHeightsFor(itemWidth);
        double y = snappedTopInset();
        for (int i = 0; i < items.size(); i++) {
            Region item = items.get(i);
            Region marker = markers.get(i);
            item.resizeRelocate(itemX, y, itemWidth, heights[i]);
            double width = marker.prefWidth(-1);
            double markerHeight = marker.prefHeight(-1);
            marker.resizeRelocate(itemX - width, y + markerOffset(item, marker), width, markerHeight);
            y += heights[i] + snapSpaceY(spacing);
        }
    }

    // In the middle of the first line. Not at its baseline: a shape has none.
    private static double markerOffset(Region item, Region marker) {
        BBCodeFlow first = firstFlow(item);
        if (first == null) {
            return 0;
        }
        item.layout();
        double top = first.getInsets().getTop();
        for (Node node = first; node != item; node = node.getParent()) {
            top += node.getLayoutY();
        }
        return Math.max(0, Math.round(top + (first.firstLineHeight() - marker.prefHeight(-1)) / 2));
    }

    private static BBCodeFlow firstFlow(Node node) {
        if (node instanceof BBCodeFlow flow) {
            return flow;
        }
        if (node instanceof BBCodeItemList list) {
            return list.items.isEmpty() ? null : firstFlow(list.items.get(0));
        }
        if (node instanceof BlockBox box && !box.getChildren().isEmpty()) {
            return firstFlow(box.getChildren().get(0));
        }
        return null;
    }
}
