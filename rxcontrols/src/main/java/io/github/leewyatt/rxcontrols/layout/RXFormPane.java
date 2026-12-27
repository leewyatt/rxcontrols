package io.github.leewyatt.rxcontrols.layout;

import io.github.leewyatt.rxcontrols.internal.PixelGrid;
import io.github.leewyatt.rxcontrols.internal.RenderScaleWatch;
import io.github.leewyatt.rxcontrols.internal.Resources;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.css.CssMetaData;
import javafx.css.Styleable;
import javafx.css.StyleableDoubleProperty;
import javafx.css.StyleableIntegerProperty;
import javafx.css.StyleableObjectProperty;
import javafx.css.StyleableProperty;
import javafx.css.converter.EnumConverter;
import javafx.css.converter.SizeConverter;
import javafx.geometry.HPos;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.layout.Pane;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Lays out a form: the {@linkplain RXFormItem items} one below the other or in
 * columns, their labels lined up, and the text of a label on one line with the
 * text of its input.
 *
 * <pre>{@code
 * RXFormPane form = new RXFormPane(
 *         new RXFormItem("Name", name),
 *         new RXFormItem("Country", country),
 *         new RXFormItem(null, save));
 * }</pre>
 *
 * <p>All labels of a form share one column, as wide as the longest of them up
 * to {@link #maxLabelWidthProperty() maxLabelWidth}; a longer label wraps. The
 * column follows the labels: a change of language or an item that leaves
 * changes it at once.</p>
 *
 * <p>The form adapts to its own width, not the window's.
 * {@link #minContentWidthProperty() minContentWidth} is what the inputs are to
 * keep. Where they would get less, the form first gives up columns, of which
 * {@link #maxColumnsProperty() maxColumns} allows one by default, and in the
 * last column the labels then go above the inputs. That is
 * {@link LabelPlacement#AUTO}; the labels can also be kept beside or above the
 * inputs.</p>
 *
 * <p>A message under an input uses the space between two rows first, so with
 * the default {@link #vgapProperty() vgap} the form below stays where it is
 * when a message of one line comes or goes. More lines push it down. Under the
 * last row a message makes the form taller.</p>
 *
 * <p>Any other node added to a form takes a whole row: a heading, a separator,
 * a note. Buttons that are to line up with the inputs go into an item without
 * a label. {@link #setColumnSpan(Node, Integer) setColumnSpan} changes how many
 * columns a child takes. As in every JavaFX layout, a child leaves no gap when
 * it is not managed; to hide a row, make it both invisible and unmanaged:</p>
 *
 * <pre>{@code
 * company.visibleProperty().bind(business.selectedProperty());
 * company.managedProperty().bind(company.visibleProperty());
 * }</pre>
 *
 * <p>The form knows nothing of the values: they stay in the inputs, which can
 * be bound, validated and saved as anywhere else. The focus moves through the
 * inputs in the order of the children, row by row.</p>
 */
public class RXFormPane extends Pane {

    /**
     * Where the labels of a form go.
     */
    public enum LabelPlacement {

        /**
         * Beside the inputs, and above them when the form is too narrow for
         * that.
         */
        AUTO,

        /**
         * Beside the inputs, on the leading side, however narrow the form is.
         */
        START,

        /**
         * Above the inputs.
         */
        TOP
    }

    /**
     * How the children are divided among columns at one width.
     *
     * @param count       the number of columns
     * @param onTop       whether the labels are above the inputs
     * @param labelColumn the width of the label column, or 0 when there is none
     * @param labelGap    the gap after the label column, or 0 when there is none
     */
    private record Columns(int count, boolean onTop, double labelColumn, double labelGap) {
    }

    /**
     * A child and its place across the row.
     *
     * @param node    the child
     * @param x       its left edge, from the left edge of the form's content
     * @param width   the width of the columns it takes
     * @param height  the height of a child that is not an item
     * @param metrics what an item takes, or {@code null} for another node
     */
    private record Cell(Node node, double x, double width, double height, RXFormItem.Metrics metrics) {
    }

    /**
     * A row.
     *
     * @param cells the children in it
     * @param y     its top edge, from the top edge of the form's content
     * @param head  the height above the contents
     * @param line  the first line of the contents, below the head
     */
    private record Row(List<Cell> cells, double y, double head, double line) {
    }

    /**
     * The whole form at one width.
     *
     * @param columns the columns
     * @param rows    the rows
     * @param height  the height of all rows
     */
    private record Arrangement(Columns columns, List<Row> rows, double height) {
    }

    // ==================== Constants ====================

    private static final String DEFAULT_STYLE_CLASS = "rx-form-pane";
    private static final String COLUMN_SPAN_CONSTRAINT = "rx-form-column-span";

    private static final LabelPlacement DEFAULT_LABEL_PLACEMENT = LabelPlacement.AUTO;
    private static final HPos DEFAULT_LABEL_HALIGNMENT = HPos.RIGHT;
    private static final double DEFAULT_MAX_LABEL_WIDTH = 160.0;
    private static final double DEFAULT_MIN_CONTENT_WIDTH = 160.0;
    private static final double DEFAULT_LABEL_GAP = 12.0;
    private static final double DEFAULT_HGAP = 24.0;
    private static final double DEFAULT_VGAP = 20.0;
    private static final int DEFAULT_MAX_COLUMNS = 1;

    // What stays free below a message that fits between two rows, and below one that does not.
    private static final double MESSAGE_CLEARANCE = 2.0;
    private static final double MESSAGE_GAP = 8.0;

    // ==================== Constraints ====================

    /**
     * Sets how many columns a child takes. An item takes one by default and
     * any other node the whole row. A span wider than the form counts as the
     * whole row, so it needs no change when the form gives up columns.
     *
     * @param child the child
     * @param value the number of columns, or {@code null} for the default
     * @throws NullPointerException     if {@code child} is {@code null}
     * @throws IllegalArgumentException if {@code value} is less than one
     */
    public static void setColumnSpan(Node child, Integer value) {
        Objects.requireNonNull(child, "child");
        if (value != null && value < 1) {
            throw new IllegalArgumentException("columnSpan must be at least 1");
        }
        if (value == null) {
            child.getProperties().remove(COLUMN_SPAN_CONSTRAINT);
        } else {
            child.getProperties().put(COLUMN_SPAN_CONSTRAINT, value);
        }
        Parent parent = child.getParent();
        if (parent != null) {
            parent.requestLayout();
        }
    }

    /**
     * Returns how many columns a child takes.
     *
     * @param child the child
     * @return the number of columns, or {@code null} for the default
     * @throws NullPointerException if {@code child} is {@code null}
     */
    public static Integer getColumnSpan(Node child) {
        Objects.requireNonNull(child, "child");
        return child.hasProperties() ? (Integer) child.getProperties().get(COLUMN_SPAN_CONSTRAINT) : null;
    }

    /**
     * Removes all RXFormPane constraints from a child.
     *
     * @param child the child
     * @throws NullPointerException if {@code child} is {@code null}
     */
    public static void clearConstraints(Node child) {
        setColumnSpan(child, null);
    }

    // ==================== Internal State ====================

    private double arrangedWidth;
    private Arrangement arrangement;

    // ==================== Constructors ====================

    /**
     * Creates an empty form.
     */
    public RXFormPane() {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        new RenderScaleWatch(this, this::requestLayout);
    }

    /**
     * Creates a form with the given children.
     *
     * @param children the items, and other nodes that take a row each
     */
    public RXFormPane(Node... children) {
        this();
        getChildren().addAll(children);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }

    // ==================== Label Placement ====================

    private final ObjectProperty<LabelPlacement> labelPlacement =
            new StyleableObjectProperty<>(DEFAULT_LABEL_PLACEMENT) {
                @Override
                protected void invalidated() {
                    requestLayout();
                }

                @Override
                public CssMetaData<? extends Styleable, LabelPlacement> getCssMetaData() {
                    return StyleableProperties.LABEL_PLACEMENT;
                }

                @Override
                public Object getBean() {
                    return RXFormPane.this;
                }

                @Override
                public String getName() {
                    return "labelPlacement";
                }
            };

    /**
     * Where the labels go. {@link LabelPlacement#AUTO} by default, which
     * {@code null} stands for as well.
     *
     * @return the label placement property
     */
    public final ObjectProperty<LabelPlacement> labelPlacementProperty() {
        return labelPlacement;
    }

    /**
     * Returns where the labels go.
     *
     * @return the placement
     */
    public final LabelPlacement getLabelPlacement() {
        return labelPlacement.get();
    }

    /**
     * Sets where the labels go.
     *
     * @param value the placement
     */
    public final void setLabelPlacement(LabelPlacement value) {
        labelPlacement.set(value);
    }

    // ==================== Label Halignment ====================

    private final ObjectProperty<HPos> labelHalignment = new StyleableObjectProperty<>(DEFAULT_LABEL_HALIGNMENT) {
        @Override
        protected void invalidated() {
            requestLayout();
        }

        @Override
        public CssMetaData<? extends Styleable, HPos> getCssMetaData() {
            return StyleableProperties.LABEL_HALIGNMENT;
        }

        @Override
        public Object getBean() {
            return RXFormPane.this;
        }

        @Override
        public String getName() {
            return "labelHalignment";
        }
    };

    /**
     * Where a label sits in the label column. {@link HPos#RIGHT} by default,
     * next to the inputs, which {@code null} stands for as well. In a form laid
     * out from right to left, left and right swap. Labels above their inputs
     * always start where the inputs start.
     *
     * @return the label halignment property
     */
    public final ObjectProperty<HPos> labelHalignmentProperty() {
        return labelHalignment;
    }

    /**
     * Returns where a label sits in the label column.
     *
     * @return the alignment
     */
    public final HPos getLabelHalignment() {
        return labelHalignment.get();
    }

    /**
     * Sets where a label sits in the label column.
     *
     * @param value the alignment
     */
    public final void setLabelHalignment(HPos value) {
        labelHalignment.set(value);
    }

    // ==================== Pref Label Width ====================

    private final DoubleProperty prefLabelWidth = new StyleableDoubleProperty(USE_COMPUTED_SIZE) {
        @Override
        protected void invalidated() {
            requestLayout();
        }

        @Override
        public CssMetaData<? extends Styleable, Number> getCssMetaData() {
            return StyleableProperties.PREF_LABEL_WIDTH;
        }

        @Override
        public Object getBean() {
            return RXFormPane.this;
        }

        @Override
        public String getName() {
            return "prefLabelWidth";
        }
    };

    /**
     * The width of the label column. {@link #USE_COMPUTED_SIZE} by default: as
     * wide as the longest label, up to
     * {@link #maxLabelWidthProperty() maxLabelWidth}. A width given here is
     * used as it is, also by a form whose items have no labels, which lines up
     * the inputs of several forms.
     *
     * @return the preferred label width property
     */
    public final DoubleProperty prefLabelWidthProperty() {
        return prefLabelWidth;
    }

    /**
     * Returns the width of the label column.
     *
     * @return the width, or {@link #USE_COMPUTED_SIZE}
     */
    public final double getPrefLabelWidth() {
        return prefLabelWidth.get();
    }

    /**
     * Sets the width of the label column.
     *
     * @param value the width, or {@link #USE_COMPUTED_SIZE}
     */
    public final void setPrefLabelWidth(double value) {
        prefLabelWidth.set(value);
    }

    // ==================== Max Label Width ====================

    private final DoubleProperty maxLabelWidth = new StyleableDoubleProperty(DEFAULT_MAX_LABEL_WIDTH) {
        @Override
        protected void invalidated() {
            requestLayout();
        }

        @Override
        public CssMetaData<? extends Styleable, Number> getCssMetaData() {
            return StyleableProperties.MAX_LABEL_WIDTH;
        }

        @Override
        public Object getBean() {
            return RXFormPane.this;
        }

        @Override
        public String getName() {
            return "maxLabelWidth";
        }
    };

    /**
     * How wide the longest label can make the label column; longer labels
     * wrap. The theme sets 13.333em, which is 160 at a font size of 12. It
     * does not limit a {@link #prefLabelWidthProperty() prefLabelWidth} given
     * by the application.
     *
     * @return the maximum label width property
     */
    public final DoubleProperty maxLabelWidthProperty() {
        return maxLabelWidth;
    }

    /**
     * Returns how wide the longest label can make the label column.
     *
     * @return the width
     */
    public final double getMaxLabelWidth() {
        return maxLabelWidth.get();
    }

    /**
     * Sets how wide the longest label can make the label column.
     *
     * @param value the width
     */
    public final void setMaxLabelWidth(double value) {
        maxLabelWidth.set(value);
    }

    // ==================== Min Content Width ====================

    private final DoubleProperty minContentWidth = new StyleableDoubleProperty(DEFAULT_MIN_CONTENT_WIDTH) {
        @Override
        protected void invalidated() {
            requestLayout();
        }

        @Override
        public CssMetaData<? extends Styleable, Number> getCssMetaData() {
            return StyleableProperties.MIN_CONTENT_WIDTH;
        }

        @Override
        public Object getBean() {
            return RXFormPane.this;
        }

        @Override
        public String getName() {
            return "minContentWidth";
        }
    };

    /**
     * The width the form keeps for the inputs of a column, or the minimum
     * width of the widest of them where that is more. Where they would get
     * less, it gives up a column, and with one column left it moves the labels
     * above the inputs if {@link #labelPlacementProperty() labelPlacement} lets
     * it. Below that the inputs get narrower with the form, down to their own
     * minimum width. The theme sets 13.333em, which is 160 at a font size of 12.
     *
     * @return the minimum content width property
     */
    public final DoubleProperty minContentWidthProperty() {
        return minContentWidth;
    }

    /**
     * Returns the width the form keeps for the inputs of a column.
     *
     * @return the width
     */
    public final double getMinContentWidth() {
        return minContentWidth.get();
    }

    /**
     * Sets the width the form keeps for the inputs of a column.
     *
     * @param value the width
     */
    public final void setMinContentWidth(double value) {
        minContentWidth.set(value);
    }

    // ==================== Label Gap ====================

    private final DoubleProperty labelGap = new StyleableDoubleProperty(DEFAULT_LABEL_GAP) {
        @Override
        protected void invalidated() {
            requestLayout();
        }

        @Override
        public CssMetaData<? extends Styleable, Number> getCssMetaData() {
            return StyleableProperties.LABEL_GAP;
        }

        @Override
        public Object getBean() {
            return RXFormPane.this;
        }

        @Override
        public String getName() {
            return "labelGap";
        }
    };

    /**
     * The gap between the label column and the inputs. The theme sets 1em. The
     * gap below a label that is above its input is the bottom padding of
     * {@code .form-label}.
     *
     * @return the label gap property
     */
    public final DoubleProperty labelGapProperty() {
        return labelGap;
    }

    /**
     * Returns the gap between the label column and the inputs.
     *
     * @return the gap
     */
    public final double getLabelGap() {
        return labelGap.get();
    }

    /**
     * Sets the gap between the label column and the inputs.
     *
     * @param value the gap
     */
    public final void setLabelGap(double value) {
        labelGap.set(value);
    }

    // ==================== Hgap ====================

    private final DoubleProperty hgap = new StyleableDoubleProperty(DEFAULT_HGAP) {
        @Override
        protected void invalidated() {
            requestLayout();
        }

        @Override
        public CssMetaData<? extends Styleable, Number> getCssMetaData() {
            return StyleableProperties.HGAP;
        }

        @Override
        public Object getBean() {
            return RXFormPane.this;
        }

        @Override
        public String getName() {
            return "hgap";
        }
    };

    /**
     * The gap between two columns. The theme sets 2em.
     *
     * @return the hgap property
     */
    public final DoubleProperty hgapProperty() {
        return hgap;
    }

    /**
     * Returns the gap between two columns.
     *
     * @return the gap
     */
    public final double getHgap() {
        return hgap.get();
    }

    /**
     * Sets the gap between two columns.
     *
     * @param value the gap
     */
    public final void setHgap(double value) {
        hgap.set(value);
    }

    // ==================== Vgap ====================

    private final DoubleProperty vgap = new StyleableDoubleProperty(DEFAULT_VGAP) {
        @Override
        protected void invalidated() {
            requestLayout();
        }

        @Override
        public CssMetaData<? extends Styleable, Number> getCssMetaData() {
            return StyleableProperties.VGAP;
        }

        @Override
        public Object getBean() {
            return RXFormPane.this;
        }

        @Override
        public String getName() {
            return "vgap";
        }
    };

    /**
     * The gap between two rows. The theme sets 1.667em, which holds a message
     * of one line; with a smaller gap, a message moves the rows below it.
     *
     * @return the vgap property
     */
    public final DoubleProperty vgapProperty() {
        return vgap;
    }

    /**
     * Returns the gap between two rows.
     *
     * @return the gap
     */
    public final double getVgap() {
        return vgap.get();
    }

    /**
     * Sets the gap between two rows.
     *
     * @param value the gap
     */
    public final void setVgap(double value) {
        vgap.set(value);
    }

    // ==================== Max Columns ====================

    private final IntegerProperty maxColumns = new StyleableIntegerProperty(DEFAULT_MAX_COLUMNS) {
        @Override
        protected void invalidated() {
            requestLayout();
        }

        @Override
        public CssMetaData<? extends Styleable, Number> getCssMetaData() {
            return StyleableProperties.MAX_COLUMNS;
        }

        @Override
        public Object getBean() {
            return RXFormPane.this;
        }

        @Override
        public String getName() {
            return "maxColumns";
        }
    };

    /**
     * How many columns the form has where it is wide enough. {@code 1} by
     * default; less counts as {@code 1}. The columns are equally wide.
     *
     * @return the maximum columns property
     */
    public final IntegerProperty maxColumnsProperty() {
        return maxColumns;
    }

    /**
     * Returns how many columns the form has where it is wide enough.
     *
     * @return the number of columns
     */
    public final int getMaxColumns() {
        return maxColumns.get();
    }

    /**
     * Sets how many columns the form has where it is wide enough.
     *
     * @param value the number of columns
     */
    public final void setMaxColumns(int value) {
        maxColumns.set(value);
    }

    // ==================== Sizes In Use ====================

    private LabelPlacement labelPlacementOrDefault() {
        LabelPlacement value = getLabelPlacement();
        return value == null ? DEFAULT_LABEL_PLACEMENT : value;
    }

    private int maxColumnsOrDefault() {
        return Math.max(1, getMaxColumns());
    }

    private double snappedHgap() {
        return snapSpaceX(sizeOrDefault(getHgap(), DEFAULT_HGAP));
    }

    private double snappedVgap() {
        return snapSpaceY(sizeOrDefault(getVgap(), DEFAULT_VGAP));
    }

    private double snappedMinContentWidth() {
        return snapSizeX(sizeOrDefault(getMinContentWidth(), DEFAULT_MIN_CONTENT_WIDTH));
    }

    private static double sizeOrDefault(double value, double fallback) {
        return Double.isFinite(value) && value >= 0.0 ? value : fallback;
    }

    // ==================== Arranging ====================

    // The width of the label column: the one that was given, also when no item has a label,
    // or the one the labels take that there are now.
    private double labelColumn(List<Node> children) {
        double widest = 0.0;
        boolean items = false;
        for (Node child : children) {
            if (child instanceof RXFormItem item) {
                items = true;
                if (item.hasLabel()) {
                    widest = Math.max(widest, item.labelPrefWidth());
                }
            }
        }
        double pref = getPrefLabelWidth();
        if (Double.isFinite(pref) && pref >= 0.0) {
            return items ? snapSizeX(pref) : 0.0;
        }
        return Math.min(widest, snapSizeX(sizeOrDefault(getMaxLabelWidth(), DEFAULT_MAX_LABEL_WIDTH)));
    }

    // Depends on the width and the items alone, never on the columns or the placement
    // there are now: the form cannot swing between two states at one width.
    private Columns columnsAt(double width, List<Node> children) {
        LabelPlacement placement = labelPlacementOrDefault();
        double labelColumn = placement == LabelPlacement.TOP ? 0.0 : labelColumn(children);
        double gap = labelColumn > 0.0 ? snapSpaceX(sizeOrDefault(getLabelGap(), DEFAULT_LABEL_GAP)) : 0.0;
        double least = labelColumn + gap + leastContentWidth(children, 1);
        double hgap = snappedHgap();
        int most = maxColumnsOrDefault();
        int count = (int) Math.max(1.0, Math.min(most, Math.floor((width + hgap) / (least + hgap))));
        // The division can land a hair below a whole number of columns.
        if (count < most && !PixelGrid.exceedsX(this, (count + 1) * least + count * hgap, width)) {
            count++;
        }
        boolean onTop = placement == LabelPlacement.TOP
                || placement == LabelPlacement.AUTO && count == 1 && PixelGrid.exceedsX(this,
                        labelColumn + gap + leastContentWidth(children, Integer.MAX_VALUE), width);
        return onTop ? new Columns(count, true, 0.0, 0.0) : new Columns(count, false, labelColumn, gap);
    }

    // The width to keep for the contents of the items that take up to a number of columns.
    private double leastContentWidth(List<Node> children, int columns) {
        double least = snappedMinContentWidth();
        for (Node child : children) {
            if (child instanceof RXFormItem item && span(child, Integer.MAX_VALUE) <= columns) {
                least = Math.max(least, item.contentMinWidth());
            }
        }
        return least;
    }

    private Arrangement arrange(double width) {
        if (arrangement != null && arrangedWidth == width) {
            return arrangement;
        }
        List<Node> children = getManagedChildren();
        Columns columns = columnsAt(width, children);
        List<Row> rows = new ArrayList<>();
        List<Cell> cells = new ArrayList<>();
        int column = 0;
        double bottom = 0.0;
        double next = 0.0;
        for (int i = 0; i < children.size(); i++) {
            Node child = children.get(i);
            int span = span(child, columns.count());
            cells.add(measure(child, columns, column, span, width));
            column += span;
            boolean last = i == children.size() - 1;
            if (last || column + span(children.get(i + 1), columns.count()) > columns.count()) {
                Row row = row(cells, next);
                rows.add(row);
                bottom = bottom(row);
                next = nextRow(row);
                cells = new ArrayList<>();
                column = 0;
            }
        }
        arrangedWidth = width;
        arrangement = new Arrangement(columns, rows, bottom);
        return arrangement;
    }

    private static int span(Node child, int columns) {
        Integer span = getColumnSpan(child);
        if (span == null) {
            return child instanceof RXFormItem ? 1 : columns;
        }
        return Math.min(span, columns);
    }

    private Cell measure(Node child, Columns columns, int column, int span, double width) {
        double x = columnX(column, columns.count(), width);
        double right = column + span == columns.count()
                ? PixelGrid.floorX(this, width) : columnX(column + span, columns.count(), width) - snappedHgap();
        double available = Math.max(0.0, right - x);
        if (child instanceof RXFormItem item) {
            return new Cell(child, x, available, 0.0,
                    item.measure(available, columns.labelColumn(), columns.labelGap(), columns.onTop()));
        }
        if (!child.isResizable()) {
            return new Cell(child, x, child.getLayoutBounds().getWidth(),
                    snapSizeY(child.getLayoutBounds().getHeight()), null);
        }
        double childWidth = boundedSize(PixelGrid.ceilSizeX(this, child.minWidth(-1.0)), available,
                PixelGrid.ceilSizeX(this, child.maxWidth(-1.0)));
        double hint = child.getContentBias() == Orientation.HORIZONTAL ? childWidth : -1.0;
        double childHeight = PixelGrid.ceilSizeY(this,
                boundedSize(child.minHeight(hint), child.prefHeight(hint), child.maxHeight(hint)));
        return new Cell(child, x, childWidth, childHeight, null);
    }

    private static double boundedSize(double min, double pref, double max) {
        return Math.max(min, Math.min(pref, max));
    }

    private double columnX(int column, int columns, double width) {
        return snapPositionX(column * (width + snappedHgap()) / columns);
    }

    // The items of a row share the line their first lines of text stand on.
    private static Row row(List<Cell> cells, double y) {
        double head = 0.0;
        double line = 0.0;
        for (Cell cell : cells) {
            if (cell.metrics() != null) {
                head = Math.max(head, cell.metrics().head());
                line = Math.max(line, cell.metrics().ascent());
            }
        }
        return new Row(cells, y, head, line);
    }

    // The bottom edge of a cell: without its messages, or with them.
    private double bottom(Row row, Cell cell, boolean messages) {
        RXFormItem.Metrics metrics = cell.metrics();
        if (metrics == null) {
            return row.y() + cell.height();
        }
        double body = PixelGrid.ceilY(this, row.y() + row.head() + row.line() + metrics.descent());
        return messages ? body + metrics.messagesHeight() : body;
    }

    private double bottom(Row row) {
        double bottom = row.y();
        for (Cell cell : row.cells()) {
            bottom = Math.max(bottom, bottom(row, cell, true));
        }
        return bottom;
    }

    // Messages take the gap to the next row first and move that row only when they do
    // not fit into it.
    private double nextRow(Row row) {
        double body = row.y();
        for (Cell cell : row.cells()) {
            body = Math.max(body, bottom(row, cell, false));
        }
        double vgap = snappedVgap();
        double next = body + vgap;
        for (Cell cell : row.cells()) {
            double bottom = bottom(row, cell, true);
            if (cell.metrics() != null && cell.metrics().messagesHeight() > 0.0
                    && bottom + MESSAGE_CLEARANCE > body + vgap) {
                next = Math.max(next, bottom + Math.min(vgap, snapSpaceY(MESSAGE_GAP)));
            }
        }
        return next;
    }

    // ==================== Layout ====================

    /**
     * {@inheritDoc}
     */
    @Override
    public Orientation getContentBias() {
        return Orientation.HORIZONTAL;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void requestLayout() {
        arrangement = null;
        super.requestLayout();
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinWidth(double height) {
        // The narrowest the form goes: one column, and the labels above the inputs
        // unless they have to stay beside them.
        List<Node> children = getManagedChildren();
        double beside = labelPlacementOrDefault() == LabelPlacement.START ? besideWidth(children) : 0.0;
        double width = 0.0;
        for (Node child : children) {
            width = Math.max(width, child instanceof RXFormItem item
                    ? beside + item.contentMinWidth() : PixelGrid.ceilSizeX(this, child.minWidth(-1.0)));
        }
        return PixelGrid.ceilX(this, snappedLeftInset() + width + snappedRightInset());
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height) {
        // As many columns as the items can fill, with the labels beside the inputs unless
        // they are to be above them, whatever the form has made of its current width.
        List<Node> children = getManagedChildren();
        int columns = Math.min(maxColumnsOrDefault(), itemColumns(children));
        double hgap = snappedHgap();
        boolean onTop = labelPlacementOrDefault() == LabelPlacement.TOP;
        double beside = onTop ? 0.0 : besideWidth(children);
        double column = beside + snappedMinContentWidth();
        double row = 0.0;
        for (Node child : children) {
            int span = span(child, columns);
            double wanted = child instanceof RXFormItem item
                    ? beside + item.contentPrefWidth() : PixelGrid.ceilSizeX(this, child.prefWidth(-1.0));
            if (span == columns) {
                row = Math.max(row, wanted);
            } else {
                column = Math.max(column, snapSizeX((wanted - (span - 1) * hgap) / span));
            }
        }
        return PixelGrid.ceilX(this, snappedLeftInset()
                + Math.max(row, columns * column + (columns - 1) * hgap) + snappedRightInset());
    }

    private static int itemColumns(List<Node> children) {
        long columns = 0;
        for (Node child : children) {
            if (child instanceof RXFormItem) {
                columns += span(child, Integer.MAX_VALUE);
            }
        }
        return (int) Math.max(1, Math.min(columns, Integer.MAX_VALUE));
    }

    private double besideWidth(List<Node> children) {
        double labelColumn = labelColumn(children);
        return labelColumn > 0.0 ? labelColumn + snapSpaceX(sizeOrDefault(getLabelGap(), DEFAULT_LABEL_GAP)) : 0.0;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinHeight(double width) {
        return computePrefHeight(width);
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width) {
        return PixelGrid.ceilY(this, snappedTopInset()
                + arrange(contentWidth(width == -1.0 ? prefWidth(-1.0) : width)).height() + snappedBottomInset());
    }

    private double contentWidth(double width) {
        return Math.max(0.0, width - snappedLeftInset() - snappedRightInset());
    }

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren() {
        double width = contentWidth(getWidth());
        Arrangement form = arrange(width);
        if (!settleContents(form)) {
            arrangement = null;
            form = arrange(width);
        }
        Columns columns = form.columns();
        HPos halignment = getLabelHalignment() == null ? DEFAULT_LABEL_HALIGNMENT : getLabelHalignment();
        double left = snappedLeftInset();
        double top = snappedTopInset();
        for (Row row : form.rows()) {
            for (Cell cell : row.cells()) {
                double height = cell.height();
                if (cell.node() instanceof RXFormItem item) {
                    item.place(new RXFormItem.Placement(columns.labelColumn(), columns.labelGap(), columns.onTop(),
                            halignment, row.head(), row.line()));
                    height = bottom(row, cell, true) - row.y();
                }
                if (cell.node().isResizable()) {
                    cell.node().resize(cell.width(), height);
                }
                cell.node().relocate(left + cell.x(), top + row.y());
            }
        }
    }

    // The baseline of some inputs is right only after they were laid out at their size,
    // and their size does not depend on it.
    private static boolean settleContents(Arrangement form) {
        boolean settled = true;
        for (Row row : form.rows()) {
            for (Cell cell : row.cells()) {
                if (cell.node() instanceof RXFormItem item) {
                    settled &= item.settleContent(cell.metrics());
                }
            }
        }
        return settled;
    }

    // ==================== CSS ====================

    private static final class StyleableProperties {

        private static final CssMetaData<RXFormPane, LabelPlacement> LABEL_PLACEMENT =
                new CssMetaData<>("-rx-label-placement",
                        new EnumConverter<>(LabelPlacement.class), DEFAULT_LABEL_PLACEMENT) {
                    @Override
                    public boolean isSettable(RXFormPane node) {
                        return !node.labelPlacement.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<LabelPlacement> getStyleableProperty(RXFormPane node) {
                        return (StyleableProperty<LabelPlacement>) node.labelPlacementProperty();
                    }
                };

        private static final CssMetaData<RXFormPane, HPos> LABEL_HALIGNMENT =
                new CssMetaData<>("-rx-label-halignment",
                        new EnumConverter<>(HPos.class), DEFAULT_LABEL_HALIGNMENT) {
                    @Override
                    public boolean isSettable(RXFormPane node) {
                        return !node.labelHalignment.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<HPos> getStyleableProperty(RXFormPane node) {
                        return (StyleableProperty<HPos>) node.labelHalignmentProperty();
                    }
                };

        private static final CssMetaData<RXFormPane, Number> PREF_LABEL_WIDTH =
                new CssMetaData<>("-rx-pref-label-width",
                        SizeConverter.getInstance(), USE_COMPUTED_SIZE) {
                    @Override
                    public boolean isSettable(RXFormPane node) {
                        return !node.prefLabelWidth.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXFormPane node) {
                        return (StyleableProperty<Number>) node.prefLabelWidthProperty();
                    }
                };

        private static final CssMetaData<RXFormPane, Number> MAX_LABEL_WIDTH =
                new CssMetaData<>("-rx-max-label-width",
                        SizeConverter.getInstance(), DEFAULT_MAX_LABEL_WIDTH) {
                    @Override
                    public boolean isSettable(RXFormPane node) {
                        return !node.maxLabelWidth.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXFormPane node) {
                        return (StyleableProperty<Number>) node.maxLabelWidthProperty();
                    }
                };

        private static final CssMetaData<RXFormPane, Number> MIN_CONTENT_WIDTH =
                new CssMetaData<>("-rx-min-content-width",
                        SizeConverter.getInstance(), DEFAULT_MIN_CONTENT_WIDTH) {
                    @Override
                    public boolean isSettable(RXFormPane node) {
                        return !node.minContentWidth.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXFormPane node) {
                        return (StyleableProperty<Number>) node.minContentWidthProperty();
                    }
                };

        private static final CssMetaData<RXFormPane, Number> LABEL_GAP =
                new CssMetaData<>("-rx-label-gap",
                        SizeConverter.getInstance(), DEFAULT_LABEL_GAP) {
                    @Override
                    public boolean isSettable(RXFormPane node) {
                        return !node.labelGap.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXFormPane node) {
                        return (StyleableProperty<Number>) node.labelGapProperty();
                    }
                };

        private static final CssMetaData<RXFormPane, Number> HGAP =
                new CssMetaData<>("-fx-hgap",
                        SizeConverter.getInstance(), DEFAULT_HGAP) {
                    @Override
                    public boolean isSettable(RXFormPane node) {
                        return !node.hgap.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXFormPane node) {
                        return (StyleableProperty<Number>) node.hgapProperty();
                    }
                };

        private static final CssMetaData<RXFormPane, Number> VGAP =
                new CssMetaData<>("-fx-vgap",
                        SizeConverter.getInstance(), DEFAULT_VGAP) {
                    @Override
                    public boolean isSettable(RXFormPane node) {
                        return !node.vgap.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXFormPane node) {
                        return (StyleableProperty<Number>) node.vgapProperty();
                    }
                };

        private static final CssMetaData<RXFormPane, Number> MAX_COLUMNS =
                new CssMetaData<>("-rx-max-columns",
                        SizeConverter.getInstance(), DEFAULT_MAX_COLUMNS) {
                    @Override
                    public boolean isSettable(RXFormPane node) {
                        return !node.maxColumns.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXFormPane node) {
                        return (StyleableProperty<Number>) node.maxColumnsProperty();
                    }
                };

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static {
            List<CssMetaData<? extends Styleable, ?>> styleables = new ArrayList<>(Pane.getClassCssMetaData());
            Collections.addAll(styleables, LABEL_PLACEMENT, LABEL_HALIGNMENT, PREF_LABEL_WIDTH, MAX_LABEL_WIDTH,
                    MIN_CONTENT_WIDTH, LABEL_GAP, HGAP, VGAP, MAX_COLUMNS);
            STYLEABLES = Collections.unmodifiableList(styleables);
        }

        private StyleableProperties() {
        }
    }

    /**
     * Returns the CSS metadata of this class and its superclasses.
     *
     * @return the CSS metadata
     */
    public static List<CssMetaData<? extends Styleable, ?>> getClassCssMetaData() {
        return StyleableProperties.STYLEABLES;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<CssMetaData<? extends Styleable, ?>> getCssMetaData() {
        return getClassCssMetaData();
    }
}
