package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.RXChartSeries;
import io.github.leewyatt.rxcontrols.RXRadarChart;
import javafx.geometry.NodeOrientation;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.Line;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.PathElement;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Draws the grid, the names and the outlines of an {@link RXRadarChart}.
 */
public final class RadarPlot extends ChartPlot {

    private static final double START = 90.0;
    private static final double DIMMED = 0.2;
    private static final double AREA_OPACITY = 0.22;
    private static final double SYMBOL_RADIUS = 4.0;
    private static final double MARKER_RADIUS = 6.0;
    private static final double LABEL_GAP = 8.0;
    private static final double CLICK_DISTANCE = 12.0;

    /** The part of the room the grid keeps if the names are long. */
    private static final double MIN_RADIUS_SHARE = 0.5;

    private final RXRadarChart chart;
    private final Path ringLines = new Path();
    private final Path spokeLines = new Path();
    private final Line crosshair = new Line();
    private final Group outlinesGroup = new Group();
    private final Group markers = new Group();
    private final Group labels = new Group();
    private final List<Outline> outlines = new ArrayList<>();
    private final Tween max = new Tween(1.0);
    private int count;
    private int hovered = -1;

    // The drawn grid, for finding the category under the pointer.
    private double centerX;
    private double centerY;
    private double radius;

    /**
     * Creates the plot.
     *
     * @param chart   the chart
     * @param context what the chart offers
     */
    public RadarPlot(RXRadarChart chart, ChartContext context) {
        super(context);
        this.chart = chart;
        // Like a clock face, the web is not mirrored.
        setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        ringLines.getStyleClass().add("grid-line");
        spokeLines.getStyleClass().add("grid-line");
        crosshair.getStyleClass().add("crosshair");
        crosshair.setVisible(false);
        for (Group group : List.of(outlinesGroup, markers, labels)) {
            group.setAutoSizeChildren(false);
        }
        getChildren().addAll(ringLines, spokeLines, crosshair, outlinesGroup, markers, labels);
    }

    // ==================== Data ====================

    private List<RXChartSeries> data() {
        return chart.getData() == null ? List.of() : chart.getData();
    }

    /** {@inheritDoc} */
    @Override
    protected boolean hasData() {
        return count > 0 && !outlines.isEmpty();
    }

    /** {@inheritDoc} */
    @Override
    protected boolean read() {
        List<RXChartSeries> data = data();
        int next = chart.getCategories().size();
        if (next == 0) {
            for (RXChartSeries series : data) {
                next = Math.max(next, series.getValues().size());
            }
        }
        count = next;
        boolean changed = matchOutlines(data);
        double highest = 0.0;
        for (Outline outline : outlines) {
            double[] row = new double[count];
            for (int i = 0; i < count; i++) {
                double value = outline.valueAt(i);
                row[i] = value > 0.0 ? value : 0.0;
                if (outline.isShown()) {
                    highest = Math.max(highest, row[i]);
                }
            }
            changed |= outline.values.aim(row) | outline.weight.aim(outline.isShown() ? 1.0 : 0.0);
        }
        // With all series off, the chart keeps the scale it had.
        if (chart.getMaxValue() > 0.0 || outlines.stream().anyMatch(Outline::isShown)) {
            double target = chart.getMaxValue() > 0.0 ? chart.getMaxValue()
                    : NiceScale.aligned(0.0, highest, true, ringCount(), 0).upper();
            changed |= max.aim(target);
        }
        showLabels();
        return changed;
    }

    private int ringCount() {
        return Math.max(1, chart.getRingCount());
    }

    private boolean matchOutlines(List<RXChartSeries> data) {
        Map<RXChartSeries, Outline> known = new IdentityHashMap<>();
        outlines.forEach(outline -> known.put(outline.series, outline));
        List<Outline> next = new ArrayList<>();
        boolean changed = false;
        for (int i = 0; i < data.size(); i++) {
            RXChartSeries series = data.get(i);
            Outline outline = known.remove(series);
            if (outline == null) {
                outline = new Outline(series);
                changed = true;
            }
            changed |= outline.gone;
            outline.gone = false;
            outline.show(i);
            next.add(outline);
        }
        for (Outline outline : known.values()) {
            changed |= !outline.gone;
            outline.gone = true;
            next.add(outline);
        }
        if (changed || !next.equals(outlines)) {
            outlines.clear();
            outlines.addAll(next);
            showOutlines();
        }
        return changed;
    }

    private void showOutlines() {
        outlinesGroup.getChildren().setAll(outlines.stream().map(outline -> outline.root).toList());
        markers.getChildren().setAll(outlines.stream().map(outline -> outline.marker).toList());
        applyCss();
    }

    private void showLabels() {
        List<String> names = chart.getCategories();
        boolean grown = labels.getChildren().size() < names.size();
        while (labels.getChildren().size() < names.size()) {
            Label label = new Label();
            label.getStyleClass().add("category-label");
            labels.getChildren().add(label);
        }
        labels.getChildren().remove(names.size(), labels.getChildren().size());
        for (int i = 0; i < names.size(); i++) {
            ((Label) labels.getChildren().get(i)).setText(names.get(i));
        }
        if (grown) {
            applyCss();
        }
    }

    /** {@inheritDoc} */
    @Override
    protected void commit() {
        double progress = progress();
        for (Outline outline : outlines) {
            outline.values.commit(0, 0, index -> progress, 0.0);
            outline.weight.commit(progress);
        }
        max.commit(progress);
        drop(outline -> outline.gone && outline.weight.isFaded());
    }

    /** {@inheritDoc} */
    @Override
    protected void enter() {
        for (Outline outline : outlines) {
            outline.values.startFrom(index -> 0.0);
            outline.weight.startFrom(outline.weight.target());
        }
        max.startFrom(max.target());
    }

    /** {@inheritDoc} */
    @Override
    protected void settle() {
        drop(outline -> outline.gone);
    }

    private void drop(Predicate<Outline> condition) {
        if (outlines.removeIf(condition)) {
            showOutlines();
        }
    }

    /** {@inheritDoc} */
    @Override
    public List<LegendEntry> legendEntries() {
        List<LegendEntry> entries = new ArrayList<>();
        List<RXChartSeries> data = data();
        for (int i = 0; i < data.size(); i++) {
            RXChartSeries series = data.get(i);
            entries.add(new LegendEntry(series, series.getName(), context.color(i, series.getColor()),
                    series.visibleProperty()));
        }
        return entries;
    }

    // ==================== Drawing ====================

    private double angle(int index) {
        return START - 360.0 * index / Math.max(1, count);
    }

    /** {@inheritDoc} */
    @Override
    protected void draw(double width, double height) {
        centerX = width / 2.0;
        centerY = height / 2.0;
        placeLabels(width, height);
        drawGrid();
        double progress = progress();
        for (Outline outline : outlines) {
            outline.draw(progress);
        }
        drawHover();
    }

    private void placeLabels(double width, double height) {
        double room = Math.max(0.0, Math.min(width, height) / 2.0);
        radius = room;
        for (int i = 0; i < labels.getChildren().size(); i++) {
            Label label = (Label) labels.getChildren().get(i);
            double cos = Math.abs(Math.cos(Math.toRadians(angle(i))));
            double sin = Math.abs(Math.sin(Math.toRadians(angle(i))));
            radius = Math.min(radius, Math.min(room(width, label.prefWidth(-1.0), cos),
                    room(height, label.prefHeight(-1.0), sin)));
        }
        radius = Math.max(radius, room * MIN_RADIUS_SHARE);
        for (int i = 0; i < labels.getChildren().size(); i++) {
            Label label = (Label) labels.getChildren().get(i);
            double cos = Math.cos(Math.toRadians(angle(i)));
            double sin = Math.sin(Math.toRadians(angle(i)));
            double x = centerX + (radius + LABEL_GAP) * cos;
            double y = centerY - (radius + LABEL_GAP) * sin;
            double free = Math.abs(cos) < 1e-6 ? width : (width / 2.0 - Math.abs(x - centerX)) * 2.0
                    / (1.0 + Math.abs(cos));
            double labelWidth = Math.max(0.0, Math.min(Math.ceil(label.prefWidth(-1.0)), free));
            double labelHeight = label.prefHeight(-1.0);
            label.resizeRelocate(x + cos * labelWidth / 2.0 - labelWidth / 2.0,
                    snapPositionY(y - sin * labelHeight / 2.0 - labelHeight / 2.0), labelWidth, labelHeight);
        }
    }

    /** The largest radius that leaves room for a label at the end of a spoke, along one axis. */
    private static double room(double size, double label, double part) {
        return part < 1e-6 ? Double.MAX_VALUE : ((size - label) / 2.0 - part * label / 2.0) / part - LABEL_GAP;
    }

    private void drawGrid() {
        List<PathElement> ringElements = new ArrayList<>();
        int ringCount = count > 0 ? ringCount() : 0;
        for (int ring = 1; ring <= ringCount; ring++) {
            double size = radius * ring / ringCount;
            if (chart.getGridShape() == RXRadarChart.GridShape.CIRCLE) {
                RingShapes.circle(ringElements, centerX, centerY, size);
            } else {
                double[] sizes = new double[count];
                Arrays.fill(sizes, size);
                polygon(ringElements, sizes);
            }
        }
        ringLines.getElements().setAll(ringElements);
        List<PathElement> spokeElements = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            spokeElements.add(new MoveTo(centerX, centerY));
            spokeElements.add(new LineTo(x(i, radius), y(i, radius)));
        }
        spokeLines.getElements().setAll(spokeElements);
    }

    private double x(int index, double distance) {
        return RingShapes.x(centerX, distance, angle(index));
    }

    private double y(int index, double distance) {
        return RingShapes.y(centerY, distance, angle(index));
    }

    private void polygon(List<PathElement> elements, double[] distances) {
        for (int i = 0; i < distances.length; i++) {
            double x = x(i, distances[i]);
            double y = y(i, distances[i]);
            elements.add(i == 0 ? new MoveTo(x, y) : new LineTo(x, y));
        }
        if (distances.length > 0) {
            elements.add(new ClosePath());
        }
    }

    // ==================== Pointer ====================

    private int categoryAt(double x, double y) {
        double distance = Math.hypot(x - centerX, y - centerY);
        if (count == 0 || distance > radius + LABEL_GAP) {
            return -1;
        }
        double angle = Math.toDegrees(Math.atan2(centerY - y, x - centerX));
        return Math.floorMod((int) Math.round((START - angle) * count / 360.0), count);
    }

    /** {@inheritDoc} */
    @Override
    protected void hover(double x, double y) {
        int index = categoryAt(x, y);
        List<TooltipRow> rows = new ArrayList<>();
        for (Outline outline : outlines) {
            double value = index < 0 || !outline.isShown() ? Double.NaN : outline.valueAt(index);
            if (!Double.isNaN(value)) {
                rows.add(new TooltipRow(context.color(data().indexOf(outline.series), outline.series.getColor()),
                        outline.series.getName(), context.valueText(value)));
            }
        }
        if (rows.isEmpty()) {
            endHover();
            return;
        }
        if (index != hovered) {
            hovered = index;
            drawHover();
        }
        List<String> names = chart.getCategories();
        context.showTooltip(index < names.size() ? names.get(index) : null, rows, x, y);
    }

    private void drawHover() {
        if (hovered >= count) {
            hovered = -1;
        }
        crosshair.setVisible(hovered >= 0);
        for (Outline outline : outlines) {
            outline.marker.setVisible(hovered >= 0 && outline.isShown());
        }
        if (hovered < 0) {
            return;
        }
        crosshair.setStartX(centerX);
        crosshair.setStartY(centerY);
        crosshair.setEndX(x(hovered, radius));
        crosshair.setEndY(y(hovered, radius));
        for (Outline outline : outlines) {
            outline.marker.setCenterX(x(hovered, outline.distances[hovered]));
            outline.marker.setCenterY(y(hovered, outline.distances[hovered]));
        }
    }

    /** {@inheritDoc} */
    @Override
    protected void endHover() {
        if (hovered >= 0) {
            hovered = -1;
            drawHover();
        }
        context.hideTooltip();
    }

    /** {@inheritDoc} */
    @Override
    protected void click(double x, double y) {
        int index = categoryAt(x, y);
        if (index < 0) {
            return;
        }
        RXChartSeries nearest = null;
        double best = CLICK_DISTANCE;
        for (Outline outline : outlines) {
            double distance = Math.hypot(x(index, outline.distances[index]) - x, y(index, outline.distances[index])
                    - y);
            if (outline.isShown() && distance <= best) {
                nearest = outline.series;
                best = distance;
            }
        }
        context.fireAction(nearest, index);
    }

    /** {@inheritDoc} */
    @Override
    protected void showEmphasis(Object key) {
        boolean all = !(key instanceof RXChartSeries series) || !series.isVisible();
        fade(outlinesGroup.getChildren(), node -> all || node.getUserData() == key ? 1.0 : DIMMED);
    }

    private final class Outline {

        private final RXChartSeries series;
        private final TweenRow values = new TweenRow();
        private final Tween weight = new Tween(0.0);
        private final Path area = new Path();
        private final Path line = new Path();
        private final Path symbols = new Path();
        private final Group root = new Group(area, line, symbols);
        private final Circle marker = new Circle(MARKER_RADIUS);
        private double[] distances = {};
        private boolean gone;

        private Outline(RXChartSeries series) {
            this.series = series;
            root.setAutoSizeChildren(false);
            root.getStyleClass().add("outline");
            root.setUserData(series);
            area.getStyleClass().add("area");
            line.getStyleClass().add("line");
            symbols.getStyleClass().add("symbols");
            marker.getStyleClass().add("marker");
            area.setStroke(null);
            line.setFill(null);
        }

        private boolean isShown() {
            return !gone && series.isVisible();
        }

        private double valueAt(int index) {
            Number number = index < series.getValues().size() ? series.getValues().get(index) : null;
            return number == null || !Double.isFinite(number.doubleValue()) ? Double.NaN : number.doubleValue();
        }

        private void show(int slot) {
            Color color = context.color(slot, series.getColor());
            area.setFill(ChartColors.fade(color, AREA_OPACITY));
            line.setStroke(color);
            symbols.setFill(color);
            marker.setFill(color);
            area.setVisible(chart.isAreaVisible());
            symbols.setVisible(chart.isSymbolsVisible());
        }

        private void draw(double progress) {
            double shown = weight.at(progress);
            double scale = max.at(progress);
            distances = new double[count];
            for (int i = 0; i < count; i++) {
                distances[i] = scale > 0.0 ? radius * Math.min(1.0, values.at(i, progress) / scale) : 0.0;
            }
            for (Node node : root.getChildren()) {
                node.setOpacity(shown);
            }
            root.setVisible(shown > 0.0);
            List<PathElement> elements = new ArrayList<>(count + 1);
            polygon(elements, distances);
            area.getElements().setAll(elements);
            line.getElements().setAll(elements);
            List<PathElement> dots = new ArrayList<>(4 * count);
            for (int i = 0; i < count; i++) {
                RingShapes.circle(dots, x(i, distances[i]), y(i, distances[i]), SYMBOL_RADIUS);
            }
            symbols.getElements().setAll(dots);
        }
    }
}
