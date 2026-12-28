package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXTableRow;
import io.github.leewyatt.rxcontrols.RXTableView;
import io.github.leewyatt.rxcontrols.internal.TableViewAccess;
import javafx.collections.ObservableList;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.shape.Rectangle;
import javafx.util.Callback;
import java.util.ArrayList;
import java.util.List;

/**
 * The rows of the table's pinned top or pinned bottom items: one row per item, laid out
 * across the same columns and at the same horizontal offset as the body. The rows sit in
 * a clipped {@code .content} pane as wide as the columns, so a cell never draws over the
 * part beside the vertical scroll bar. The variant class {@code .top} or {@code .bottom}
 * tells the two apart.
 *
 * @param <S> the row item type
 */
final class PinnedRows<S> extends Region {

    private final RXTableView<S> control;
    private final RXTableRow.PinnedSide side;
    private final Pane content = new Pane();
    private final Rectangle contentClip = new Rectangle();
    private final TableCellPool cellPool = new TableCellPool();
    private final List<RXTableRow<S>> rows = new ArrayList<>();
    private boolean rebind = true;

    PinnedRows(RXTableView<S> control, RXTableRow.PinnedSide side) {
        this.control = control;
        this.side = side;
        getStyleClass().addAll("pinned-rows", side == RXTableRow.PinnedSide.TOP ? "top" : "bottom");
        setManaged(false);
        content.getStyleClass().add("content");
        content.setManaged(false);
        content.setClip(contentClip);
        getChildren().add(content);
    }

    private ObservableList<S> items() {
        return side == RXTableRow.PinnedSide.TOP ? control.getPinnedTopItems() : control.getPinnedBottomItems();
    }

    // Binds every row to its item again on the next pass, for a change of the items. The
    // table lays this area out, and its height takes room from the body.
    void rebind() {
        rebind = true;
        control.requestLayout();
    }

    // Drops the rows, for a new row factory; the next pass makes new ones.
    void recreateRows() {
        releaseRows();
        rebind();
    }

    private void releaseRows() {
        for (RXTableRow<S> row : rows) {
            releaseRow(row);
        }
        rows.clear();
    }

    boolean hasRows() {
        return !items().isEmpty();
    }

    double heightFor(double rowHeight) {
        return snappedTopInset() + items().size() * rowHeight + snappedBottomInset();
    }

    // Called by the skin during its layout pass, after the body: the same plan, offset
    // and columns in view as the body rows.
    @SuppressWarnings("unchecked")
    void layoutRows(ColumnPlan plan, double scrollX, int centerFirst, int centerLast, double columnsWidth,
                    double rowHeight) {
        ObservableList<S> list = items();
        while (rows.size() > list.size()) {
            releaseRow(rows.remove(rows.size() - 1));
        }
        boolean rebindEvery = rebind;
        rebind = false;
        double left = snappedLeftInset();
        double top = snappedTopInset();
        double height = Math.max(0.0, getHeight() - top - snappedBottomInset());
        content.resizeRelocate(left, top, columnsWidth, height);
        contentClip.setWidth(columnsWidth);
        contentClip.setHeight(height);
        for (int i = 0; i < list.size(); i++) {
            boolean rebound = rebindEvery || i >= rows.size();
            RXTableRow<S> row;
            if (i < rows.size()) {
                row = rows.get(i);
            } else {
                row = createRow();
                rows.add(row);
                content.getChildren().add(row);
            }
            if (rebound) {
                TableViewAccess.updatePinnedRow(row, side, list.get(i));
                if (row.getSkin() == null) {
                    row.applyCss();
                }
            }
            row.resizeRelocate(0.0, snapPositionY(i * rowHeight), columnsWidth, rowHeight);
            if (row.getSkin() instanceof RXTableRowSkin<?> skin) {
                ((RXTableRowSkin<S>) skin).layoutCells(plan, cellPool, scrollX, centerFirst, centerLast,
                        columnsWidth, rowHeight, rebound);
            }
            if (rebound) {
                row.applyCss();
            }
        }
        cellPool.setCapacity(list.size() * Math.max(1, centerLast - centerFirst + 1));
    }

    private RXTableRow<S> createRow() {
        Callback<RXTableView<S>, RXTableRow<S>> factory = control.getRowFactory();
        RXTableRow<S> row = factory != null ? factory.call(control) : new RXTableRow<>();
        row.updateTableView(control);
        row.setManaged(false);
        return row;
    }

    private void releaseRow(RXTableRow<S> row) {
        if (row.getSkin() instanceof RXTableRowSkin<?> skin) {
            skin.releaseCells();
        }
        // The empty update lets a row that follows its item stop following it.
        row.updateIndex(-1);
        content.getChildren().remove(row);
    }

    // Lets go of the rows and their cells, for a disposed skin.
    void dispose() {
        releaseRows();
        cellPool.clear();
    }
}
