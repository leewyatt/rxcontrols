package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXTableColumn;
import io.github.leewyatt.rxcontrols.RXTableView;
import javafx.collections.ObservableList;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.shape.Rectangle;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * The summary row at the bottom of the table: one {@link SummaryCell} per leaf column,
 * laid out in the same start, center and end segments as the rows and at the same
 * horizontal offset. Only the cells of center columns in view are placed, and a cell
 * computes its text only when it is placed and its items or factory changed.
 *
 * @param <S> the row item type
 */
final class SummaryRow<S> extends Region {

    private final RXTableView<S> control;
    private final Pane startSegment = new Pane();
    private final Pane centerSegment = new Pane();
    private final Pane endSegment = new Pane();
    private final Rectangle centerClip = new Rectangle();
    private ColumnPlan.Structure structure = ColumnPlan.Structure.EMPTY;
    private final Map<RXTableColumn<?, ?>, SummaryCell> cells = new IdentityHashMap<>();
    // The cell of each leaf of the structure.
    private SummaryCell[] leafCells = new SummaryCell[0];

    SummaryRow(RXTableView<S> control) {
        this.control = control;
        getStyleClass().add("summary-row");
        setManaged(false);
        startSegment.getStyleClass().add("start-segment");
        centerSegment.getStyleClass().add("center-segment");
        endSegment.getStyleClass().add("end-segment");
        centerSegment.setClip(centerClip);
        for (Pane segment : List.of(startSegment, centerSegment, endSegment)) {
            segment.setManaged(false);
        }
        getChildren().addAll(centerSegment, startSegment, endSegment);
    }

    // Keeps the cells of leaves that stay and makes cells for new leaves.
    void setStructure(ColumnPlan.Structure value) {
        if (value == structure) {
            return;
        }
        structure = value;
        Map<RXTableColumn<?, ?>, SummaryCell> unused = new IdentityHashMap<>(cells);
        leafCells = new SummaryCell[value.leaves.size()];
        for (int leaf = 0; leaf < leafCells.length; leaf++) {
            RXTableColumn<?, ?> column = value.leaves.get(leaf);
            SummaryCell cell = cells.get(column);
            if (cell == null) {
                cell = new SummaryCell(column, control::requestLayout);
                cells.put(column, cell);
            }
            unused.remove(column);
            leafCells[leaf] = cell;
        }
        for (SummaryCell cell : unused.values()) {
            cells.remove(cell.column());
            removeFromSegment(cell);
            cell.release();
        }
    }

    // Recomputes every text when it is next placed, for a change of the items. The table
    // lays this row out.
    void markDirty() {
        for (SummaryCell cell : cells.values()) {
            cell.markDirty();
        }
        control.requestLayout();
    }

    double heightFor(double rowHeight) {
        return snappedTopInset() + rowHeight + snappedBottomInset();
    }

    // Called by the skin during its layout pass, after the body: the same plan, offset
    // and columns in view as the body rows.
    void layoutCells(ColumnPlan plan, double scrollX, int centerFirst, int centerLast, double width,
                     double rowHeight) {
        double top = snappedTopInset();
        double centerWidth = Math.max(0.0, width - plan.startWidth - plan.endWidth);
        startSegment.resizeRelocate(0.0, top, plan.startWidth, rowHeight);
        centerSegment.resizeRelocate(plan.startWidth, top, centerWidth, rowHeight);
        endSegment.resizeRelocate(width - plan.endWidth, top, plan.endWidth, rowHeight);
        centerClip.setWidth(centerWidth);
        centerClip.setHeight(rowHeight);
        ObservableList<S> items = control.getItems();
        List<S> view = items == null ? Collections.emptyList() : Collections.unmodifiableList(items);
        int endFrom = plan.startCount + plan.centerCount;
        for (int leaf = 0; leaf < leafCells.length; leaf++) {
            SummaryCell cell = leafCells[leaf];
            Pane segment;
            double x = plan.offsets[leaf];
            if (leaf < plan.startCount) {
                segment = startSegment;
            } else if (leaf >= endFrom) {
                segment = endSegment;
            } else if (leaf >= centerFirst && leaf <= centerLast && centerFirst >= 0) {
                segment = centerSegment;
                x -= scrollX;
            } else {
                removeFromSegment(cell);
                continue;
            }
            if (cell.getParent() != segment) {
                removeFromSegment(cell);
                segment.getChildren().add(cell);
                cell.applyCss();
            }
            cell.updateText(view);
            cell.resizeRelocate(x, 0.0, plan.widths[leaf], rowHeight);
        }
    }

    // The preferred width of the column's cell, for an auto fit. A cell out of view takes
    // its text and styles here; the layout that follows takes it out of the segment again.
    double fitWidthOf(RXTableColumn<?, ?> column) {
        SummaryCell cell = cells.get(column);
        if (cell == null) {
            return 0.0;
        }
        if (cell.getParent() == null) {
            centerSegment.getChildren().add(cell);
            cell.applyCss();
        }
        ObservableList<S> items = control.getItems();
        cell.updateText(items == null ? Collections.emptyList() : Collections.unmodifiableList(items));
        return cell.prefWidth(-1);
    }

    private static void removeFromSegment(SummaryCell cell) {
        if (cell.getParent() instanceof Pane segment) {
            segment.getChildren().remove(cell);
        }
    }

    // Lets go of the columns, for a disposed skin.
    void dispose() {
        for (SummaryCell cell : cells.values()) {
            removeFromSegment(cell);
            cell.release();
        }
        cells.clear();
        leafCells = new SummaryCell[0];
        structure = ColumnPlan.Structure.EMPTY;
    }
}
