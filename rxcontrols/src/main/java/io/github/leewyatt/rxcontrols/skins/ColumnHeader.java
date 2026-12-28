package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXTableColumn;
import io.github.leewyatt.rxcontrols.RXTableView;
import io.github.leewyatt.rxcontrols.event.RXTableFilterActionEvent;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.beans.InvalidationListener;
import javafx.collections.ListChangeListener;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.geometry.HPos;
import javafx.geometry.VPos;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.shape.Rectangle;
import java.util.ArrayList;
import java.util.List;

/**
 * The header cell of one column, a leaf or a group. It shows the column's text and
 * graphic, and carries the column's style classes, id and inline style. A group's header
 * has the {@code :nested} pseudo-class. A leaf's header also shows the sort arrow while
 * the table is sorted by the column, the column's place in the sort order while the table
 * is sorted by several columns, and the filter button when the column asks for one.
 */
final class ColumnHeader extends Region {

    private static final PseudoClass NESTED_PSEUDO_CLASS = PseudoClass.getPseudoClass("nested");
    private static final PseudoClass ASCENDING_PSEUDO_CLASS = PseudoClass.getPseudoClass("ascending");
    private static final PseudoClass DESCENDING_PSEUDO_CLASS = PseudoClass.getPseudoClass("descending");
    private static final PseudoClass FILTERED_PSEUDO_CLASS = PseudoClass.getPseudoClass("filtered");

    private final RXTableColumn<?, ?> column;
    private final Runnable contentChanged;
    private final Label title = new Label();
    // Created when first needed: most headers never sort or filter.
    private Label sortOrder;
    private Region arrow;
    private Button filterButton;
    // A narrow column's sort arrow and filter button would otherwise reach into the
    // header cell to the left, and the button could be clicked there.
    private final Rectangle clip = new Rectangle();
    private final List<String> mirroredStyleClasses = new ArrayList<>();
    private boolean nested;
    // The column's place among the shown sort columns, -1 when it does not sort, and how
    // many columns sort.
    private int sortPosition = -1;
    private int sortCount;
    // The part of this cell in view, in its own coordinates; the title is laid out
    // within it.
    private double windowStart = Double.NEGATIVE_INFINITY;
    private double windowEnd = Double.POSITIVE_INFINITY;
    private final ListChangeListener<String> styleClassListener = change -> mirrorStyleClasses();
    private final InvalidationListener filterListener = observable -> updateFilterButton();

    ColumnHeader(RXTableColumn<?, ?> column, Runnable contentChanged) {
        this.column = column;
        this.contentChanged = contentChanged;
        getStyleClass().add("column-header");
        setAccessibleRole(AccessibleRole.TABLE_COLUMN);
        title.getStyleClass().add("title");
        title.textProperty().bind(column.textProperty());
        title.graphicProperty().bind(column.graphicProperty());
        getChildren().add(title);
        setClip(clip);
        idProperty().bind(column.idProperty());
        styleProperty().bind(column.styleProperty());
        column.getStyleClass().addListener(styleClassListener);
        column.filterButtonVisibleProperty().addListener(filterListener);
        column.filteredProperty().addListener(filterListener);
        mirrorStyleClasses();
    }

    RXTableColumn<?, ?> column() {
        return column;
    }

    boolean isNested() {
        return nested;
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

    // Called while scrolling: lays the title out again without telling the header, whose
    // height does not change.
    void setLabelWindow(double start, double end) {
        if (start != windowStart || end != windowEnd) {
            windowStart = start;
            windowEnd = end;
            setNeedsLayout(true);
        }
    }

    // Called right after the header cell is made, and again for every new structure.
    void setNested(boolean value) {
        nested = value;
        pseudoClassStateChanged(NESTED_PSEUDO_CLASS, value);
        updateFilterButton();
    }

    // ==================== Sort indicator ====================

    // The arrow shows the direction through :ascending / :descending; the number shows
    // only while several columns sort.
    void setSortPosition(int position, int count) {
        RXTableColumn.SortType type = column.getSortType();
        boolean sorted = position >= 0 && !nested;
        boolean descending = type == RXTableColumn.SortType.DESCENDING;
        pseudoClassStateChanged(ASCENDING_PSEUDO_CLASS, sorted && !descending);
        pseudoClassStateChanged(DESCENDING_PSEUDO_CLASS, sorted && descending);
        boolean numbered = sorted && count > 1;
        if (position == sortPosition && count == sortCount) {
            return;
        }
        sortPosition = position;
        sortCount = count;
        if (sorted) {
            ensureArrow();
        }
        if (arrow != null) {
            arrow.setVisible(sorted);
        }
        if (numbered && sortOrder == null) {
            sortOrder = new Label();
            sortOrder.getStyleClass().add("sort-order");
            getChildren().add(sortOrder);
        }
        if (sortOrder != null) {
            sortOrder.setVisible(numbered);
            sortOrder.setText(numbered ? Integer.toString(position + 1) : null);
        }
        requestLayout();
    }

    private void ensureArrow() {
        if (arrow == null) {
            arrow = RXSizing.lockToPrefSize(new Region());
            arrow.getStyleClass().add("arrow");
            arrow.setVisible(false);
            getChildren().add(arrow);
        }
    }

    // ==================== Filter button ====================

    private void updateFilterButton() {
        boolean shown = column.isFilterButtonVisible() && !nested;
        boolean filtered = column.isFiltered();
        if (shown && filterButton == null) {
            Region icon = RXSizing.lockToPrefSize(new Region());
            icon.getStyleClass().add("icon");
            icon.setMouseTransparent(true);
            filterButton = RXSizing.lockToPrefSize(new Button());
            filterButton.getStyleClass().add("filter-button");
            filterButton.setGraphic(icon);
            // Pressing it must not move the keyboard focus out of the table; a screen
            // reader can still press it.
            filterButton.setFocusTraversable(false);
            filterButton.setAccessibleText(Translations.text("RXTableView.filterButton"));
            filterButton.addEventHandler(ActionEvent.ACTION, event -> fireFilterAction(column, filterButton));
            getChildren().add(filterButton);
        }
        if (filterButton != null) {
            filterButton.setVisible(shown);
            filterButton.pseudoClassStateChanged(FILTERED_PSEUDO_CLASS, filtered);
        }
        requestLayout();
    }

    private static <S> void fireFilterAction(RXTableColumn<S, ?> column, Node button) {
        RXTableView<S> table = column.getTableView();
        if (table != null) {
            table.fireEvent(new RXTableFilterActionEvent<>(table, column, button));
        }
    }

    // ==================== Style classes ====================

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

    // Lets go of the column, whose text, graphic and styles outlive this header.
    void release() {
        idProperty().unbind();
        styleProperty().unbind();
        title.textProperty().unbind();
        title.graphicProperty().unbind();
        title.setGraphic(null);
        column.getStyleClass().removeListener(styleClassListener);
        column.filterButtonVisibleProperty().removeListener(filterListener);
        column.filteredProperty().removeListener(filterListener);
    }

    // ==================== Accessibility ====================

    // A leaf's index is its place among the table's visible leaf columns, as the table
    // counts columns for assistive technologies.
    @Override
    public Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
        switch (attribute) {
            case TEXT:
                return column.getText();
            case INDEX: {
                RXTableView<?> table = column.getTableView();
                int index = table == null || nested ? -1 : table.getVisibleLeafColumns().indexOf(column);
                return index >= 0 ? index : null;
            }
            default:
                return super.queryAccessibleAttribute(attribute, parameters);
        }
    }

    // ==================== Layout ====================

    // The shown trailing nodes, from the title outwards: sort number, arrow, filter
    // button.
    private List<Node> trailing() {
        List<Node> nodes = new ArrayList<>(3);
        if (sortOrder != null && sortOrder.isVisible()) {
            nodes.add(sortOrder);
        }
        if (arrow != null && arrow.isVisible()) {
            nodes.add(arrow);
        }
        if (filterButton != null && filterButton.isVisible()) {
            nodes.add(filterButton);
        }
        return nodes;
    }

    // A third of the text size between the trailing nodes: 4px at 12px.
    private double gap() {
        return snapSpaceX(title.getFont().getSize() / 3.0);
    }

    private double trailingWidth(List<Node> nodes) {
        double width = 0.0;
        for (Node node : nodes) {
            width += gap() + snapSizeX(node.prefWidth(-1));
        }
        return width;
    }

    // The title fills the part of the cell in view that the trailing nodes leave, but
    // never less than its preferred width, so its alignment applies within what the user
    // sees.
    @Override
    protected void layoutChildren() {
        clip.setWidth(getWidth());
        clip.setHeight(getHeight());
        double left = snappedLeftInset();
        double y = snappedTopInset();
        double height = Math.max(0.0, getHeight() - y - snappedBottomInset());
        List<Node> nodes = trailing();
        double x = getWidth() - snappedRightInset();
        for (int i = nodes.size() - 1; i >= 0; i--) {
            Node node = nodes.get(i);
            double width = snapSizeX(node.prefWidth(-1));
            x -= width;
            layoutInArea(node, x, y, width, height, 0.0, HPos.CENTER, VPos.CENTER);
            x -= gap();
        }
        double right = x;
        double start = Math.max(left, windowStart + left);
        double end = Math.min(right, windowEnd - snappedRightInset());
        double need = Math.min(Math.max(0.0, right - left), snapSizeX(title.prefWidth(height)));
        if (end - start < need) {
            start = Math.max(left, Math.min(start, right - need));
            end = Math.max(end, start + need);
        }
        title.resizeRelocate(snapPositionX(start), y, snapSizeX(Math.max(0.0, end - start)), height);
    }

    @Override
    protected double computePrefWidth(double height) {
        return snappedLeftInset() + title.prefWidth(-1) + trailingWidth(trailing()) + snappedRightInset();
    }

    // The preferred width with room for the sort arrow when it is not shown, so a fitted
    // column does not cut its title once it sorts. The number of a multi-column sort gets
    // no room, as in JavaFX.
    double fitWidth() {
        double width = prefWidth(-1);
        if (!nested && column.isSortable() && (arrow == null || !arrow.isVisible())) {
            ensureArrow();
            arrow.applyCss();
            width += gap() + snapSizeX(arrow.prefWidth(-1));
        }
        return width;
    }

    @Override
    protected double computePrefHeight(double width) {
        double height = title.prefHeight(-1);
        for (Node node : trailing()) {
            height = Math.max(height, node.prefHeight(-1));
        }
        return snappedTopInset() + height + snappedBottomInset();
    }
}
