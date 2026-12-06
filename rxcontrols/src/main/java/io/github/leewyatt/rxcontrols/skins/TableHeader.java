package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXTableColumn;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.shape.Rectangle;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * The header of a table: one header cell per shown column, leaves and groups, on as many
 * header rows as the column tree is deep. It uses the same column plan and horizontal
 * offset as the rows, so every header cell lines up with its column. Over the vertical
 * scroll bar it shows a filler.
 */
final class TableHeader extends Region {

    private final Pane startSegment = new Pane();
    private final Pane centerSegment = new Pane();
    private final Pane endSegment = new Pane();
    private final Rectangle centerClip = new Rectangle();
    private final Region filler = new Region();
    private final Map<RXTableColumn<?, ?>, ColumnHeader> headers = new IdentityHashMap<>();
    private ColumnPlan.Structure structure = ColumnPlan.Structure.EMPTY;
    private ColumnHeader[] spanHeaders = new ColumnHeader[0];

    TableHeader() {
        getStyleClass().add("header");
        filler.getStyleClass().add("filler");
        startSegment.getStyleClass().add("start-segment");
        centerSegment.getStyleClass().add("center-segment");
        endSegment.getStyleClass().add("end-segment");
        startSegment.setManaged(false);
        centerSegment.setManaged(false);
        endSegment.setManaged(false);
        filler.setManaged(false);
        centerSegment.setClip(centerClip);
        getChildren().addAll(centerSegment, startSegment, endSegment, filler);
    }

    // Rebuilds the header cells for a new column structure; a column keeps its header
    // cell across rebuilds.
    void setStructure(ColumnPlan.Structure value) {
        if (value == structure) {
            return;
        }
        structure = value;
        Map<RXTableColumn<?, ?>, ColumnHeader> unused = new IdentityHashMap<>(headers);
        startSegment.getChildren().clear();
        centerSegment.getChildren().clear();
        endSegment.getChildren().clear();
        spanHeaders = new ColumnHeader[value.spans.size()];
        for (int i = 0; i < spanHeaders.length; i++) {
            ColumnPlan.HeaderSpan span = value.spans.get(i);
            ColumnHeader header = headers.get(span.column());
            if (header == null) {
                header = new ColumnHeader(span.column());
                header.setManaged(false);
                headers.put(span.column(), header);
            }
            unused.remove(span.column());
            header.setNested(span.group());
            spanHeaders[i] = header;
            segmentOf(span.firstLeaf()).getChildren().add(header);
        }
        for (ColumnHeader header : unused.values()) {
            headers.remove(header.column());
            header.release();
        }
        // The skin measures the header right after this, in the same layout pass: style
        // the new header cells now, and drop the cached height.
        applyCss();
        requestLayout();
    }

    private Pane segmentOf(int leaf) {
        if (leaf < structure.startCount) {
            return startSegment;
        }
        return leaf < structure.startCount + structure.centerCount ? centerSegment : endSegment;
    }

    // The height of one header row: the tallest header cell, shared out over the rows it
    // spans.
    private double rowHeight() {
        double height = 0.0;
        for (int i = 0; i < spanHeaders.length; i++) {
            ColumnPlan.HeaderSpan span = structure.spans.get(i);
            height = Math.max(height, spanHeaders[i].prefHeight(-1) / span.rowSpan());
        }
        return snapSizeY(height);
    }

    // Places the header cells with the plan and offset of the rows laid out in the same
    // pass, and the filler over the vertical scroll bar.
    void layoutColumns(ColumnPlan plan, double scrollX, int centerFirst, int centerLast, double contentWidth,
                       double fillerWidth) {
        double top = snappedTopInset();
        double left = snappedLeftInset();
        double height = Math.max(0.0, getHeight() - top - snappedBottomInset());
        double centerWidth = Math.max(0.0, contentWidth - plan.startWidth - plan.endWidth);
        startSegment.resizeRelocate(left, top, plan.startWidth, height);
        centerSegment.resizeRelocate(left + plan.startWidth, top, centerWidth, height);
        endSegment.resizeRelocate(left + contentWidth - plan.endWidth, top, plan.endWidth, height);
        centerClip.setWidth(centerWidth);
        centerClip.setHeight(height);
        filler.setVisible(fillerWidth > 0.0);
        filler.resizeRelocate(left + contentWidth, top, fillerWidth, height);
        if (plan.structure != structure || structure.depth == 0) {
            return;
        }
        double rowHeight = height / structure.depth;
        double snappedScroll = centerSegment.snapPositionX(scrollX);
        for (int i = 0; i < spanHeaders.length; i++) {
            ColumnPlan.HeaderSpan span = structure.spans.get(i);
            ColumnHeader header = spanHeaders[i];
            boolean center = plan.isCenterLeaf(span.firstLeaf());
            if (center && (span.lastLeaf() < centerFirst || span.firstLeaf() > centerLast)) {
                header.setVisible(false);
                continue;
            }
            header.setVisible(true);
            double x = plan.offsets[span.firstLeaf()] - (center ? snappedScroll : 0.0);
            double y = snapPositionY(span.level() * rowHeight);
            double bottom = snapPositionY((span.level() + span.rowSpan()) * rowHeight);
            header.resizeRelocate(x, y, plan.spanWidth(span), bottom - y);
        }
    }

    // Lets go of every column.
    void dispose() {
        for (ColumnHeader header : headers.values()) {
            header.release();
        }
        headers.clear();
        startSegment.getChildren().clear();
        centerSegment.getChildren().clear();
        endSegment.getChildren().clear();
        spanHeaders = new ColumnHeader[0];
        structure = ColumnPlan.Structure.EMPTY;
    }

    @Override
    protected void layoutChildren() {
        // The skin places the header cells together with the rows.
    }

    @Override
    protected double computePrefHeight(double width) {
        return snappedTopInset() + rowHeight() * structure.depth + snappedBottomInset();
    }

    @Override
    protected double computePrefWidth(double height) {
        return snappedLeftInset() + snappedRightInset();
    }
}
