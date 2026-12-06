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
    // The segment sizes the header cells are attached by.
    private int attachedStartCount;
    private int attachedEndCount;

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
        spanHeaders = new ColumnHeader[value.spans.size()];
        for (int i = 0; i < spanHeaders.length; i++) {
            ColumnPlan.HeaderSpan span = value.spans.get(i);
            ColumnHeader header = headers.get(span.column());
            if (header == null) {
                header = new ColumnHeader(span.column(), this::requestLayout);
                header.setManaged(false);
                headers.put(span.column(), header);
            }
            unused.remove(span.column());
            header.setNested(span.group());
            spanHeaders[i] = header;
        }
        for (ColumnHeader header : unused.values()) {
            headers.remove(header.column());
            header.release();
        }
        attach(value.frozenStartCount, value.frozenEndCount);
        // The skin measures the header right after this, in the same layout pass: style
        // the new header cells now, and drop the cached height.
        applyCss();
        requestLayout();
    }

    // Puts every header cell into the segment of its leaves. A frozen group lies wholly
    // in one segment, so its first leaf decides.
    private void attach(int startCount, int endCount) {
        attachedStartCount = startCount;
        attachedEndCount = endCount;
        startSegment.getChildren().clear();
        centerSegment.getChildren().clear();
        endSegment.getChildren().clear();
        int centerEnd = structure.leaves.size() - endCount;
        for (int i = 0; i < spanHeaders.length; i++) {
            int leaf = structure.spans.get(i).firstLeaf();
            Pane segment = leaf < startCount ? startSegment : leaf < centerEnd ? centerSegment : endSegment;
            segment.getChildren().add(spanHeaders[i]);
        }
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

    // Places the header cells with the plan and the placed offset of the rows laid out in
    // the same pass, and the filler over the vertical scroll bar.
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
        if (plan.startCount != attachedStartCount || plan.endCount != attachedEndCount) {
            attach(plan.startCount, plan.endCount);
        }
        double rowHeight = height / structure.depth;
        for (int i = 0; i < spanHeaders.length; i++) {
            ColumnPlan.HeaderSpan span = structure.spans.get(i);
            ColumnHeader header = spanHeaders[i];
            boolean center = plan.isCenterLeaf(span.firstLeaf());
            if (center && (span.lastLeaf() < centerFirst || span.firstLeaf() > centerLast)) {
                header.setVisible(false);
                continue;
            }
            header.setVisible(true);
            double x = plan.offsets[span.firstLeaf()] - (center ? scrollX : 0.0);
            double y = snapPositionY(span.level() * rowHeight);
            double bottom = snapPositionY((span.level() + span.rowSpan()) * rowHeight);
            header.resizeRelocate(x, y, plan.spanWidth(span), bottom - y);
            // A wide group keeps its title within the part of it in view. Every other cell
            // gets the whole width back: a header cell is kept when its group loses its
            // children and becomes a leaf.
            if (span.group() && center) {
                header.setLabelWindow(-x, centerWidth - x);
            } else {
                header.setLabelWindow(Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY);
            }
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
        attachedStartCount = 0;
        attachedEndCount = 0;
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
