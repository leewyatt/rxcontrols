package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXTableColumn;
import io.github.leewyatt.rxcontrols.RXTableView;
import javafx.collections.ObservableList;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * The header of a table: one header cell per shown column, leaves and groups, on as many
 * header rows as the column tree is deep. It uses the same column plan and horizontal
 * offset as the rows, so every header cell lines up with its column. Over the vertical
 * scroll bar it shows a filler.
 *
 * <p>Clicking a leaf's header sorts by it; dragging the edge of a header cell resizes a
 * leaf, and double-clicking the edge fits the leaf to its content. The dragged edge is
 * the trailing one in the start and center segments and the leading one in the end
 * segment, which is aligned to the end: there the leading edge is the one that moves.
 *
 * <p>Dragging a header cell anywhere else moves its column among its siblings, as in
 * JavaFX's {@code TableView}: a copy of the header cell follows the pointer, an overlay
 * marks the column, and a line marks where it will drop; the column moves on release.
 * The overlay and the line reach down over the rows, to the bottom of the last one.
 */
final class TableHeader extends Region {

    // Half the width of the strip around a header edge that drags it.
    private static final double RESIZE_REACH = 3.0;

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
    private final ObservableList<? extends RXTableColumn<?, ?>> sortOrder;
    // The height of one header row in the last layout.
    private double rowHeight;
    // The edge being dragged: the leaf it resizes, whether it is the leaf's leading edge,
    // and where the drag started.
    private RXTableColumn<?, ?> resizeColumn;
    private boolean resizeLeading;
    private double resizeStartX;
    private double resizeStartWidth;
    private boolean resizeMoved;
    // The geometry of the last layout, which a column drag measures against.
    private ColumnPlan lastPlan;
    private double lastScrollX;
    private double lastContentWidth;
    private double lastColumnsHeight;
    // A column drag: the header cell pressed away from an edge and the pointer's offset
    // into it, the shown columns the column may move among in display order, and its
    // index there. The drag starts once the pointer leaves the press position.
    private ColumnHeader draggedHeader;
    private double dragOffset;
    private List<ColumnPlan.HeaderSpan> dragSiblings;
    private int dragIndex;
    private boolean dragging;
    private double dragX;
    // Where the column drops: before the sibling at this index, after the last one at
    // the sibling count, or -1 where dropping would leave it in place.
    private int dropSlot = -1;
    private final StackPane columnDragHeader = new StackPane();
    // Keeps the copy within the header, as JavaFX's header row does, while the overlay
    // and the line reach below it.
    private final Rectangle columnDragClip = new Rectangle();
    private final Label columnDragTitle = new Label();
    private final Region columnOverlay = new Region();
    private final Region columnReorderLine = new Region();

    TableHeader(ObservableList<? extends RXTableColumn<?, ?>> sortOrder) {
        this.sortOrder = sortOrder;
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
        columnDragHeader.getStyleClass().add("column-drag-header");
        columnDragTitle.getStyleClass().add("title");
        columnDragHeader.getChildren().add(columnDragTitle);
        columnDragHeader.setClip(columnDragClip);
        columnOverlay.getStyleClass().add("column-overlay");
        columnReorderLine.getStyleClass().add("column-reorder-line");
        for (Region feedback : List.of(columnOverlay, columnReorderLine, columnDragHeader)) {
            feedback.setManaged(false);
            feedback.setMouseTransparent(true);
            feedback.setVisible(false);
        }
        getChildren().addAll(centerSegment, startSegment, endSegment, filler, columnOverlay, columnReorderLine,
                columnDragHeader);
        addEventHandler(MouseEvent.MOUSE_MOVED, this::onMouseMoved);
        addEventHandler(MouseEvent.MOUSE_EXITED, this::onMouseExited);
        addEventHandler(MouseEvent.MOUSE_PRESSED, this::onMousePressed);
        addEventHandler(MouseEvent.MOUSE_DRAGGED, this::onMouseDragged);
        addEventHandler(MouseEvent.MOUSE_RELEASED, this::onMouseReleased);
        addEventHandler(MouseEvent.MOUSE_CLICKED, this::onMouseClicked);
        // As JavaFX's column headers: a drag in the header belongs to the header, so a
        // drag and drop the application starts from the table does not start here.
        addEventHandler(MouseEvent.DRAG_DETECTED, MouseEvent::consume);
    }

    // Rebuilds the header cells for a new column structure; a column keeps its header
    // cell across rebuilds.
    void setStructure(ColumnPlan.Structure value) {
        if (value == structure) {
            return;
        }
        endColumnDrag();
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
        updateSortIndicators();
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

    // Shows on every leaf header whether the table sorts by its column, and where in the
    // sort order. Only shown, sortable columns with a comparator count.
    void updateSortIndicators() {
        List<ColumnHeader> sorted = new ArrayList<>();
        for (RXTableColumn<?, ?> column : sortOrder) {
            ColumnHeader header = headers.get(column);
            if (header != null && !header.isNested() && column.isSortable() && column.getComparator() != null
                    && !sorted.contains(header)) {
                sorted.add(header);
            }
        }
        for (ColumnHeader header : headers.values()) {
            header.setSortPosition(sorted.indexOf(header), sorted.size());
        }
    }

    // The header cell of a column, or null when it has none.
    Node cellOf(RXTableColumn<?, ?> column) {
        return headers.get(column);
    }

    // The width that fits a column's header cell, with room for the sort arrow.
    double fitWidthOf(RXTableColumn<?, ?> column) {
        ColumnHeader header = headers.get(column);
        return header == null ? 0.0 : header.fitWidth();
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
                       double fillerWidth, double columnsHeight) {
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
            lastPlan = null;
            return;
        }
        lastPlan = plan;
        lastScrollX = scrollX;
        lastContentWidth = contentWidth;
        lastColumnsHeight = columnsHeight;
        if (plan.startCount != attachedStartCount || plan.endCount != attachedEndCount) {
            attach(plan.startCount, plan.endCount);
        }
        rowHeight = height / structure.depth;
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
        if (dragging) {
            updateColumnDrag();
        }
    }

    // ==================== Mouse ====================

    // The leaf whose header edge is within reach of (x, y), or null: the trailing edge of
    // a header cell in the start and center segments, the leading edge in the end
    // segment. An edge of a group resizes the group's outermost leaf on that side. Where
    // two edges meet, the one on the pointer's side of the line wins.
    private RXTableColumn<?, ?> resizeTargetAt(double x, double y) {
        if (structure.depth == 0 || rowHeight <= 0.0) {
            return null;
        }
        int level = (int) Math.floor((y - snappedTopInset()) / rowHeight);
        level = Math.max(0, Math.min(structure.depth - 1, level));
        double centerStart = centerSegment.getLayoutX();
        double centerEnd = centerStart + centerSegment.getWidth();
        RXTableColumn<?, ?> target = null;
        double best = Double.POSITIVE_INFINITY;
        for (int i = 0; i < spanHeaders.length; i++) {
            ColumnPlan.HeaderSpan span = structure.spans.get(i);
            ColumnHeader header = spanHeaders[i];
            if (level < span.level() || level >= span.level() + span.rowSpan() || !header.isVisible()) {
                continue;
            }
            Node segment = header.getParent();
            double left = segment.getLayoutX() + header.getLayoutX();
            boolean leading = segment == endSegment;
            double edge = leading ? left : left + header.getWidth();
            if (segment == centerSegment && (edge < centerStart - 0.5 || edge > centerEnd + 0.5)) {
                continue;
            }
            // Past the line on the leaf's own side counts as nearer.
            boolean inside = leading ? x >= edge : x <= edge;
            double distance = Math.abs(x - edge) + (inside ? 0.0 : 0.5);
            RXTableColumn<?, ?> leaf = structure.leaves.get(leading ? span.firstLeaf() : span.lastLeaf());
            if (Math.abs(x - edge) <= RESIZE_REACH && distance < best && leaf.isResizable()
                    && ColumnPlan.widthSettable(leaf)) {
                target = leaf;
                best = distance;
            }
        }
        return target;
    }

    private boolean isLeading(RXTableColumn<?, ?> leaf) {
        ColumnHeader header = headers.get(leaf);
        return header != null && header.getParent() == endSegment;
    }

    private void onMouseMoved(MouseEvent event) {
        setCursor(resizeTargetAt(event.getX(), event.getY()) != null ? Cursor.H_RESIZE : null);
    }

    private void onMouseExited(MouseEvent event) {
        if (resizeColumn == null) {
            setCursor(null);
        }
    }

    private void onMousePressed(MouseEvent event) {
        if (event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        endColumnDrag();
        RXTableColumn<?, ?> target = resizeTargetAt(event.getX(), event.getY());
        if (target != null) {
            resizeColumn = target;
            resizeLeading = isLeading(target);
            resizeStartX = event.getX();
            resizeStartWidth = target.getWidth();
            resizeMoved = false;
            event.consume();
            return;
        }
        pressColumnDrag(headerOf(event.getTarget()), event.getX());
    }

    // The width follows the pointer within the column's limits. On the first move a
    // flex column takes its current width as its preferred width and stops growing, so
    // the edge does not jump and stays under the pointer.
    private void onMouseDragged(MouseEvent event) {
        RXTableColumn<?, ?> column = resizeColumn;
        if (column == null) {
            if (draggedHeader != null && (dragging || !event.isStillSincePress())) {
                dragColumn(event.getX());
                event.consume();
            }
            return;
        }
        event.consume();
        double delta = event.getX() - resizeStartX;
        if (resizeLeading) {
            delta = -delta;
        }
        if (!resizeMoved) {
            if (delta == 0.0) {
                return;
            }
            resizeMoved = true;
            if (column.getFlexGrow() > 0.0) {
                column.setPrefWidth(resizeStartWidth);
                column.setFlexGrow(0.0);
            }
        }
        column.setPrefWidth(snapSizeX(ColumnPlan.clampWidth(column, resizeStartWidth + delta)));
    }

    private void onMouseReleased(MouseEvent event) {
        if (resizeColumn != null) {
            resizeColumn = null;
            setCursor(resizeTargetAt(event.getX(), event.getY()) != null ? Cursor.H_RESIZE : null);
            event.consume();
            return;
        }
        if (event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        if (dragging) {
            dropColumn(event.getX());
            event.consume();
            return;
        }
        endColumnDrag();
        if (event.isStillSincePress()) {
            ColumnHeader header = headerOf(event.getTarget());
            if (header != null && !header.isNested()) {
                sortByClick(header.column(), event.isShiftDown());
            }
        }
    }

    private void onMouseClicked(MouseEvent event) {
        if (event.getButton() == MouseButton.PRIMARY && event.getClickCount() == 2) {
            RXTableColumn<?, ?> target = resizeTargetAt(event.getX(), event.getY());
            if (target != null) {
                autoFit(target);
                event.consume();
            }
        }
    }

    private ColumnHeader headerOf(Object target) {
        Node node = target instanceof Node n ? n : null;
        while (node != null && node != this) {
            if (node instanceof ColumnHeader header) {
                return header;
            }
            node = node.getParent();
        }
        return null;
    }

    // As in JavaFX's TableView: a click sorts by the column alone, ascending, then
    // descending, then not at all; a click on one of several sort columns makes it the
    // only one and turns its direction. Shift adds the column to the sort order, turns it
    // to descending, then takes it out.
    private static <S> void sortByClick(RXTableColumn<S, ?> column, boolean add) {
        RXTableView<S> table = column.getTableView();
        if (table == null || !column.isSortable() || column.getComparator() == null) {
            return;
        }
        ObservableList<RXTableColumn<S, ?>> order = table.getSortOrder();
        boolean sorted = order.contains(column);
        boolean descending = column.getSortType() == RXTableColumn.SortType.DESCENDING;
        if (!sorted) {
            column.setSortType(RXTableColumn.SortType.ASCENDING);
            if (add) {
                order.add(column);
            } else {
                order.setAll(column);
            }
        } else if (add || order.size() == 1) {
            if (descending) {
                order.remove(column);
            } else {
                column.setSortType(RXTableColumn.SortType.DESCENDING);
            }
        } else {
            column.setSortType(descending ? RXTableColumn.SortType.ASCENDING : RXTableColumn.SortType.DESCENDING);
            order.setAll(column);
        }
    }

    private static <S> void autoFit(RXTableColumn<S, ?> column) {
        RXTableView<S> table = column.getTableView();
        if (table != null) {
            table.autoFitColumn(column);
        }
    }

    // ==================== Column drag ====================

    // Remembers a pressed header cell whose column can move; the drag starts on the
    // first move that leaves the press position.
    private void pressColumnDrag(ColumnHeader header, double x) {
        if (header == null || !header.column().isReorderable() || lastPlan == null
                || lastPlan.structure != structure) {
            return;
        }
        List<ColumnPlan.HeaderSpan> siblings = siblingsOf(header.column());
        int index = -1;
        for (int i = 0; i < siblings.size() && index < 0; i++) {
            if (siblings.get(i).column() == header.column()) {
                index = i;
            }
        }
        if (index < 0 || siblings.size() < 2) {
            return;
        }
        draggedHeader = header;
        dragOffset = x - spanStart(siblings.get(index));
        dragSiblings = siblings;
        dragIndex = index;
    }

    // The shown columns a column may move among, in display order: the children of its
    // group, or the table's own root columns frozen at the same side. The table's
    // built-in columns are not among them, so nothing drops before them.
    private List<ColumnPlan.HeaderSpan> siblingsOf(RXTableColumn<?, ?> column) {
        RXTableView<?> table = column.getTableView();
        if (table == null) {
            return List.of();
        }
        RXTableColumn<?, ?> parent = column.getParentColumn();
        List<? extends RXTableColumn<?, ?>> list = parent == null ? table.getColumns() : parent.getColumns();
        RXTableColumn.FrozenSide side = sideOf(column);
        List<ColumnPlan.HeaderSpan> siblings = new ArrayList<>();
        for (RXTableColumn<?, ?> sibling : list) {
            if (parent != null || sideOf(sibling) == side) {
                ColumnPlan.HeaderSpan span = structure.spanOf(sibling);
                if (span != null) {
                    siblings.add(span);
                }
            }
        }
        return siblings;
    }

    private static RXTableColumn.FrozenSide sideOf(RXTableColumn<?, ?> column) {
        RXTableColumn.FrozenSide side = column.getFrozenSide();
        return side == null ? RXTableColumn.FrozenSide.NONE : side;
    }

    private void dragColumn(double x) {
        if (!dragging) {
            dragging = true;
            columnDragTitle.setText(draggedHeader.column().getText());
            columnDragHeader.resize(draggedHeader.getWidth(), draggedHeader.getHeight());
            columnDragHeader.setVisible(true);
            columnOverlay.setVisible(true);
        }
        dragX = x;
        updateColumnDrag();
    }

    // Places the copy of the header cell, the overlay and the drop line for the pointer.
    // The pointer counts as within the part of the segment in view, so a column drops
    // only where the line shows: next to a sibling the user can see.
    private void updateColumnDrag() {
        ColumnPlan.HeaderSpan dragged = dragSiblings.get(dragIndex);
        double windowStart = segmentStart(dragged.firstLeaf());
        double windowEnd = segmentEnd(dragged.firstLeaf());
        double x = Math.max(windowStart, Math.min(windowEnd, dragX));
        int slot = 0;
        while (slot < dragSiblings.size() && x > spanMiddle(dragSiblings.get(slot))) {
            slot++;
        }
        dropSlot = slot == dragIndex || slot == dragIndex + 1 ? -1 : slot;

        Node segment = draggedHeader.getParent();
        double ghostX = snapPositionX(dragX - dragOffset);
        double ghostY = segment.getLayoutY() + draggedHeader.getLayoutY();
        columnDragHeader.relocate(ghostX, ghostY);
        columnDragClip.setX(-ghostX);
        columnDragClip.setY(-ghostY);
        columnDragClip.setWidth(getWidth());
        columnDragClip.setHeight(getHeight());
        double overlayStart = Math.max(windowStart, spanStart(dragged));
        double overlayEnd = Math.min(windowEnd, spanStart(dragged) + lastPlan.spanWidth(dragged));
        double overlayTop = getHeight();
        columnOverlay.resizeRelocate(overlayStart, overlayTop, Math.max(0.0, overlayEnd - overlayStart),
                Math.max(0.0, lastColumnsHeight - overlayTop));

        columnReorderLine.setVisible(dropSlot >= 0);
        if (dropSlot >= 0) {
            ColumnPlan.HeaderSpan last = dragSiblings.get(dragSiblings.size() - 1);
            double lineX = dropSlot < dragSiblings.size() ? spanStart(dragSiblings.get(dropSlot))
                    : spanStart(last) + lastPlan.spanWidth(last);
            lineX = Math.max(windowStart, Math.min(windowEnd, lineX));
            double lineWidth = snapSizeX(columnReorderLine.prefWidth(-1));
            columnReorderLine.resizeRelocate(snapPositionX(lineX - lineWidth / 2.0), 0.0, lineWidth,
                    lastColumnsHeight);
        }
    }

    private void dropColumn(double x) {
        dragX = x;
        updateColumnDrag();
        RXTableColumn<?, ?> column = dragSiblings.get(dragIndex).column();
        int slot = dropSlot;
        List<ColumnPlan.HeaderSpan> siblings = dragSiblings;
        endColumnDrag();
        if (slot >= 0) {
            boolean after = slot == siblings.size();
            moveColumn(column, siblings.get(after ? slot - 1 : slot).column(), after);
        }
    }

    // Moves the column next to a sibling in the list that holds both, as one change.
    private static <S> void moveColumn(RXTableColumn<S, ?> column, RXTableColumn<?, ?> anchor, boolean after) {
        RXTableView<S> table = column.getTableView();
        if (table == null) {
            return;
        }
        RXTableColumn<S, ?> parent = column.getParentColumn();
        ObservableList<RXTableColumn<S, ?>> list = parent == null ? table.getColumns() : parent.getColumns();
        List<RXTableColumn<S, ?>> order = new ArrayList<>(list);
        order.remove(column);
        int index = order.indexOf(anchor);
        if (index < 0) {
            return;
        }
        order.add(after ? index + 1 : index, column);
        list.setAll(order);
    }

    private void endColumnDrag() {
        draggedHeader = null;
        dragSiblings = null;
        dragging = false;
        dropSlot = -1;
        columnDragHeader.setVisible(false);
        columnOverlay.setVisible(false);
        columnReorderLine.setVisible(false);
        columnDragTitle.setText(null);
    }

    // Where a span starts in this header's coordinates by the last plan; a center span
    // out of view gets the place it would have.
    private double spanStart(ColumnPlan.HeaderSpan span) {
        int leaf = span.firstLeaf();
        return segmentStart(leaf) + lastPlan.offsets[leaf] - (lastPlan.isCenterLeaf(leaf) ? lastScrollX : 0.0);
    }

    private double spanMiddle(ColumnPlan.HeaderSpan span) {
        return spanStart(span) + lastPlan.spanWidth(span) / 2.0;
    }

    // The part of the segment holding the given leaf that is in view, in this header's
    // coordinates.
    private double segmentStart(int leaf) {
        double left = snappedLeftInset();
        if (leaf < lastPlan.startCount) {
            return left;
        }
        return lastPlan.isCenterLeaf(leaf) ? left + lastPlan.startWidth : left + lastContentWidth - lastPlan.endWidth;
    }

    private double segmentEnd(int leaf) {
        double left = snappedLeftInset();
        if (leaf < lastPlan.startCount) {
            return left + lastPlan.startWidth;
        }
        return lastPlan.isCenterLeaf(leaf) ? left + lastContentWidth - lastPlan.endWidth : left + lastContentWidth;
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
        resizeColumn = null;
        endColumnDrag();
        lastPlan = null;
        setCursor(null);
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
