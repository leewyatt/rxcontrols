package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXTableColumn;
import javafx.collections.ListChangeListener;
import javafx.css.PseudoClass;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import java.util.ArrayList;
import java.util.List;

/**
 * The header cell of one column, a leaf or a group. It shows the column's text and
 * graphic, and carries the column's style classes. A group's header has the
 * {@code :nested} pseudo-class.
 */
final class ColumnHeader extends Region {

    private static final PseudoClass NESTED_PSEUDO_CLASS = PseudoClass.getPseudoClass("nested");

    private final RXTableColumn<?, ?> column;
    private final Runnable contentChanged;
    private final Label label = new Label();
    private final List<String> mirroredStyleClasses = new ArrayList<>();
    // The part of this cell in view, in its own coordinates; the label is laid out
    // within it.
    private double windowStart = Double.NEGATIVE_INFINITY;
    private double windowEnd = Double.POSITIVE_INFINITY;
    private final ListChangeListener<String> styleClassListener = change -> mirrorStyleClasses();

    ColumnHeader(RXTableColumn<?, ?> column, Runnable contentChanged) {
        this.column = column;
        this.contentChanged = contentChanged;
        getStyleClass().add("column-header");
        label.textProperty().bind(column.textProperty());
        label.graphicProperty().bind(column.graphicProperty());
        getChildren().add(label);
        column.getStyleClass().addListener(styleClassListener);
        mirrorStyleClasses();
    }

    RXTableColumn<?, ?> column() {
        return column;
    }

    // Header cells are unmanaged, so a change of their content, such as a new graphic,
    // would not reach the header, whose height follows the tallest cell. Resizing a cell
    // does not come through here.
    @Override
    public void requestLayout() {
        super.requestLayout();
        if (contentChanged != null) {
            contentChanged.run();
        }
    }

    // Called while scrolling: lays the label out again without telling the header, whose
    // height does not change.
    void setLabelWindow(double start, double end) {
        if (start != windowStart || end != windowEnd) {
            windowStart = start;
            windowEnd = end;
            setNeedsLayout(true);
        }
    }

    void setNested(boolean nested) {
        pseudoClassStateChanged(NESTED_PSEUDO_CLASS, nested);
    }

    private void mirrorStyleClasses() {
        for (String name : mirroredStyleClasses) {
            int at = getStyleClass().lastIndexOf(name);
            if (at >= 0) {
                getStyleClass().remove(at);
            }
        }
        mirroredStyleClasses.clear();
        mirroredStyleClasses.addAll(column.getStyleClass());
        getStyleClass().addAll(mirroredStyleClasses);
    }

    // Lets go of the column, whose text, graphic and style classes outlive this header.
    void release() {
        label.textProperty().unbind();
        label.graphicProperty().unbind();
        label.setGraphic(null);
        column.getStyleClass().removeListener(styleClassListener);
    }

    // The label fills the part of the cell in view, but never less than its preferred
    // width, so its alignment applies within what the user sees.
    @Override
    protected void layoutChildren() {
        double left = snappedLeftInset();
        double right = getWidth() - snappedRightInset();
        double y = snappedTopInset();
        double height = Math.max(0.0, getHeight() - y - snappedBottomInset());
        double start = Math.max(left, windowStart + left);
        double end = Math.min(right, windowEnd - snappedRightInset());
        double need = Math.min(Math.max(0.0, right - left), snapSizeX(label.prefWidth(height)));
        if (end - start < need) {
            start = Math.max(left, Math.min(start, right - need));
            end = Math.max(end, start + need);
        }
        label.resizeRelocate(snapPositionX(start), y, snapSizeX(end - start), height);
    }

    @Override
    protected double computePrefWidth(double height) {
        return snappedLeftInset() + label.prefWidth(-1) + snappedRightInset();
    }

    @Override
    protected double computePrefHeight(double width) {
        return snappedTopInset() + label.prefHeight(-1) + snappedBottomInset();
    }
}
