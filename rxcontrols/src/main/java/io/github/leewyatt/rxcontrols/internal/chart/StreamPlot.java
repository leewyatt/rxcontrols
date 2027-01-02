package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.chart.RXChartSeries;
import io.github.leewyatt.rxcontrols.chart.RXStreamChart;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.paint.Color;
import javafx.scene.shape.Line;
import javafx.scene.shape.Path;
import javafx.scene.shape.PathElement;
import javafx.scene.shape.Rectangle;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

/**
 * Draws an {@link RXStreamChart}: bands on top of each other, all together centered on a line
 * through the middle.
 *
 * <p>The curve of a band goes through the values of its own series, and the edges are the sums
 * of these curves. So a band is never thinner than 0, and two neighbors share one edge.</p>
 */
public final class StreamPlot extends ChartPlot {

    private static final double DIMMED = 0.25;

    /** The free room around the name in a band. */
    private static final double NAME_INSET = 6.0;

    /** The distance of the places that are compared to find the one for a name. */
    private static final double NAME_STEP = 6.0;

    private static final double NAME_TOLERANCE = 0.01;

    private final RXStreamChart chart;
    private final CartesianFrame frame = new CartesianFrame();
    private final CategoryTrack categories = new CategoryTrack();
    private final List<Band> bands = new ArrayList<>();
    private final Tween peak = new Tween(0.0);
    private final Tween reveal = new Tween(1.0);
    private final Group stream = new Group();
    private final Rectangle clip = new Rectangle();
    private final Line crosshair = new Line();
    private int hovered = -1;

    /**
     * Creates the plot.
     *
     * @param chart   the chart
     * @param context what the chart offers
     */
    public StreamPlot(RXStreamChart chart, ChartContext context) {
        super(context);
        this.chart = chart;
        stream.setAutoSizeChildren(false);
        crosshair.getStyleClass().add("crosshair");
        crosshair.setVisible(false);
        getChildren().addAll(stream, crosshair, categories.labels);
    }

    // ==================== Data ====================

    private List<RXChartSeries> data() {
        return chart.getData() == null ? List.of() : chart.getData();
    }

    /** {@inheritDoc} */
    @Override
    protected boolean hasData() {
        // Bands that all are 0 until the values arrive show nothing yet either.
        return aimedPeak(categories.nextCount()) > 0.0;
    }

    /** {@inheritDoc} */
    @Override
    protected boolean read() {
        List<RXChartSeries> data = data();
        int longest = data.stream().mapToInt(series -> series.getValues().size()).max().orElse(0);
        boolean changed = categories.aim(chart.getCategories(), longest) | matchBands(data);
        int count = categories.nextCount();
        for (Band band : bands) {
            double[] row = CartesianMark.row(band.element.getValues(), count);
            changed |= band.values.aim(Arrays.stream(row).map(ItemMark::drawnValue).toArray());
            changed |= band.weight.aim(band.isShown() ? 1.0 : 0.0);
        }
        changed |= categories.aimPad(count == 1 ? 0.5 : 0.0);
        // With all series off or without values, the bands that go keep their scale.
        double highest = aimedPeak(count);
        if (highest > 0.0) {
            changed |= peak.aim(highest);
        }
        if (!changed) {
            categories.takeNames();
        }
        return changed;
    }

    private boolean matchBands(List<RXChartSeries> data) {
        List<Band> former = List.copyOf(bands);
        boolean changed = ElementMark.match(bands, data, Band::new);
        if (!bands.equals(former)) {
            showBands();
        }
        for (Band band : bands) {
            int index = data.indexOf(band.element);
            if (index >= 0) {
                band.show(context.color(index, band.element.getColor()));
            }
        }
        return changed;
    }

    private void showBands() {
        stream.getChildren().setAll(bands.stream().map(band -> band.root).toList());
        applyCss();
    }

    /** The largest height of all bands together, which the curves may have between two categories. */
    private double aimedPeak(int count) {
        double[] positions = new double[count];
        Arrays.setAll(positions, index -> index);
        double[] totals = new double[count];
        double[] slopes = new double[count];
        for (Band band : bands) {
            if (band.isShown()) {
                double[] row = new double[count];
                Arrays.setAll(row, band.values::aimed);
                add(totals, row, 1.0);
                add(slopes, SmoothCurve.slopes(positions, row, count), 1.0);
            }
        }
        double highest = count > 0 ? totals[0] : 0.0;
        for (int i = 1; i < count; i++) {
            highest = Math.max(highest, SmoothCurve.highest(totals[i - 1], totals[i], slopes[i - 1], slopes[i]));
        }
        return highest;
    }

    private static void add(double[] sums, double[] row, double factor) {
        for (int i = 0; i < sums.length; i++) {
            sums[i] += row[i] * factor;
        }
    }

    /** {@inheritDoc} */
    @Override
    protected void commit() {
        double progress = progress();
        boolean first = categories.count() == 0;
        for (Band band : bands) {
            band.values.commit(categories.shift(), categories.nextLead(progress), index -> progress, Double.NaN);
            band.weight.commit(progress);
        }
        categories.commit(progress);
        peak.commit(progress);
        reveal.commit(progress);
        if (first) {
            peak.startFrom(peak.target());
        }
        drop(band -> band.gone && band.weight.isFaded());
    }

    /** {@inheritDoc} */
    @Override
    protected void enter() {
        settle();
        categories.arrive();
        peak.startFrom(peak.target());
        for (Band band : bands) {
            band.values.startFrom(band.values::target);
            band.weight.startFrom(band.weight.target());
        }
        reveal.startFrom(0.0);
    }

    /** {@inheritDoc} */
    @Override
    protected void settle() {
        if (categories.dropLead()) {
            bands.forEach(band -> band.values.trim());
        }
        drop(band -> band.gone);
    }

    private void drop(Predicate<Band> condition) {
        if (bands.removeIf(condition)) {
            showBands();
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

    /** {@inheritDoc} */
    @Override
    protected void draw(double width, double height) {
        double progress = progress();
        double nameHeight = chart.isCategoryLabelsVisible() ? categories.labels.nameHeight() : 0.0;
        frame.height = Math.max(0.0, height - (nameHeight > 0.0 ? nameHeight + CategoryLabels.GAP : 0.0));
        if (chart.isLabelsVisible()) {
            // The names go to where the bands will be, and slide on with them.
            spread(1.0, width, nameHeight > 0.0);
            stack(1.0).forEach(Band::choosePlace);
        }
        spread(progress, width, nameHeight > 0.0);
        stack(progress).forEach(Band::draw);
        bands.forEach(band -> band.placeName(reveal.at(progress)));
        clip(height, reveal.at(progress));
        categories.placeLabels(frame, chart.isCategoryLabelsVisible());
        drawHover();
    }

    private void spread(double progress, double width, boolean named) {
        categories.measure(frame, progress);
        categories.spread(frame, width, 0.0, 0.0, named);
    }

    /** Works out the edges of all bands. */
    private List<Band> stack(double progress) {
        int lead = categories.lead();
        int count = lead + categories.count();
        double scale = peak.at(progress) > 0.0 ? frame.height / peak.at(progress) : 0.0;
        double[] c = new double[count];
        Arrays.setAll(c, index -> frame.category(index - lead));
        List<double[]> rows = new ArrayList<>();
        for (Band band : bands) {
            double[] row = new double[count];
            double factor = band.weight.at(progress) * scale;
            // A band that comes while the others slide on has no value for the categories that move out.
            Arrays.setAll(row, index -> ItemMark.drawnValue(band.values.at(index - lead, progress)) * factor);
            rows.add(row);
        }
        if (LineShapes.isDense(c)) {
            count = LineShapes.average(c, rows);
        } else if (frame.pad > 0.0 && count > 0) {
            // A single category has the whole width.
            c = widen(c, frame.left, frame.left + frame.width);
            rows.replaceAll(row -> widen(row, row[0], row[row.length - 1]));
            count = c.length;
        }
        double[] edge = new double[count];
        double[] slopes = new double[count];
        for (double[] row : rows) {
            add(edge, row, -0.5);
        }
        Arrays.setAll(edge, index -> edge[index] + frame.height / 2.0);
        List<double[]> rises = new ArrayList<>();
        for (double[] row : rows) {
            double[] own = SmoothCurve.slopes(c, row, count);
            add(slopes, own, -0.5);
            rises.add(own);
        }
        for (int i = 0; i < bands.size(); i++) {
            Band band = bands.get(i);
            band.c = c;
            band.count = count;
            band.upper = edge.clone();
            band.upperSlopes = slopes.clone();
            add(edge, rows.get(i), 1.0);
            add(slopes, rises.get(i), 1.0);
            band.lower = edge.clone();
            band.lowerSlopes = slopes.clone();
        }
        return bands;
    }

    private static double[] widen(double[] row, double first, double last) {
        double[] wide = new double[row.length + 2];
        System.arraycopy(row, 0, wide, 1, row.length);
        wide[0] = first;
        wide[wide.length - 1] = last;
        return wide;
    }

    private void clip(double height, double uncovered) {
        clip.setX(frame.left);
        clip.setWidth(frame.width * uncovered);
        clip.setHeight(height);
        stream.setClip(uncovered < 1.0 || categories.isMoving(frame) ? clip : null);
    }

    // ==================== Pointer ====================

    private Band bandAt(double x, double y) {
        for (Band band : bands) {
            // Cleared data may still be moving out.
            if (categories.count() > 0 && band.isShown() && band.area.contains(x, y)) {
                return band;
            }
        }
        return null;
    }

    /** {@inheritDoc} */
    @Override
    protected void hover(double x, double y) {
        Band band = bandAt(x, y);
        if (band == null) {
            endHover();
            return;
        }
        emphasize(band.element);
        int index = categories.nearest(frame, x);
        if (index != hovered) {
            hovered = index;
            drawHover();
        }
        context.showTooltip(categories.name(index), List.of(new TooltipRow(band.color, band.element.getName(),
                context.valueText(band.values.target(index)))), x, y);
    }

    private void drawHover() {
        if (hovered >= categories.count()) {
            hovered = -1;
        }
        double c = hovered < 0 ? 0.0 : frame.category(hovered);
        crosshair.setVisible(hovered >= 0 && frame.covers(c));
        crosshair.setStartX(c);
        crosshair.setEndX(c);
        crosshair.setStartY(0.0);
        crosshair.setEndY(frame.height);
    }

    /** {@inheritDoc} */
    @Override
    protected void endHover() {
        if (hovered >= 0) {
            hovered = -1;
            drawHover();
        }
        emphasize(null);
        context.hideTooltip();
    }

    /** {@inheritDoc} */
    @Override
    protected void click(double x, double y) {
        Band band = bandAt(x, y);
        int index = categories.nearest(frame, x);
        // On its way to a missing value a band is drawn as if to 0, but there is no value to click.
        if (band != null && !Double.isNaN(CartesianMark.value(band.element.getValues(), index))) {
            context.fireAction(band.element, index);
        }
    }

    /** {@inheritDoc} */
    @Override
    protected void showEmphasis(Object key) {
        boolean all = !(key instanceof RXChartSeries series) || !series.isVisible();
        fade(stream.getChildren(), node -> all || node.getUserData() == key ? 1.0 : DIMMED);
    }

    /** The band of a series. */
    private final class Band extends ElementMark<RXChartSeries> {

        private final TweenRow values = new TweenRow();
        private final Tween weight = new Tween(0.0);
        private final Path area = new Path();
        private final Label name = new Label();
        private final Group root = new Group(area, name);
        private Color color;
        private double[] c;
        private double[] upper;
        private double[] upperSlopes;
        private double[] lower;
        private double[] lowerSlopes;
        private int count;

        /** The category, or a fraction between two, where the name has the most room; {@code NaN} without room. */
        private double place = Double.NaN;

        private Band(RXChartSeries series) {
            super(series);
            root.setAutoSizeChildren(false);
            root.setUserData(series);
            root.getStyleClass().add("band");
            area.getStyleClass().add("area");
            name.getStyleClass().add("name");
            name.setVisible(false);
        }

        private void show(Color own) {
            name.setText(element.getName());
            if (!own.equals(color)) {
                color = own;
                area.setFill(own);
                name.setStyle(ChartColors.textFillStyle(ChartColors.ink(own)));
            }
        }

        private void draw() {
            List<PathElement> elements = new ArrayList<>();
            if (count > 1 && weight.at(progress()) > 0.0) {
                LineShapes.area(frame, c, upper, upperSlopes, lower, lowerSlopes, count, true, elements);
            }
            area.getElements().setAll(elements);
        }

        private void choosePlace() {
            double nameWidth = name.prefWidth(-1.0) + 2.0 * NAME_INSET;
            double best = name.prefHeight(-1.0);
            place = Double.NaN;
            if (!isShown() || count < 2 || element.getName() == null || element.getName().isEmpty()) {
                return;
            }
            // From the middle outwards: of places with the same room, the one closest to the middle is taken.
            double middle = frame.left + frame.width / 2.0;
            double farthest = (frame.width - nameWidth) / 2.0;
            for (double away = 0.0; away <= farthest; away += NAME_STEP) {
                for (double at : new double[] {middle - away, middle + away}) {
                    double[] room = room(at - nameWidth / 2.0, nameWidth);
                    if (room[1] - room[0] > best + NAME_TOLERANCE) {
                        best = room[1] - room[0];
                        place = frame.index(at);
                    }
                }
            }
        }

        private void placeName(double uncovered) {
            double width = Math.ceil(name.prefWidth(-1.0));
            // While the window moves on, a name at its end waits there instead of coming in from outside.
            double middle = Math.min(frame.category(place), frame.left + frame.width - width / 2.0 - NAME_INSET);
            boolean shown = chart.isLabelsVisible() && !Double.isNaN(place)
                    && middle + width / 2.0 <= frame.left + frame.width * uncovered;
            name.setVisible(shown);
            if (!shown) {
                return;
            }
            double height = name.prefHeight(-1.0);
            double[] room = room(middle - width / 2.0, width);
            name.resizeRelocate(isSettled() ? snapPositionX(middle - width / 2.0) : middle - width / 2.0,
                    snapPositionY((room[0] + room[1] - height) / 2.0), width, height);
            // Where the band is on its way to another height, the name waits until it has room.
            name.setOpacity(Math.max(0.0, Math.min(1.0, (room[1] - room[0]) / height * 2.0 - 1.0)));
        }

        /** The highest and the lowest position that are in the band over a whole width. */
        private double[] room(double x, double width) {
            double[] room = {Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY};
            int samples = Math.max(1, (int) Math.ceil(width / NAME_STEP));
            for (int i = 0; i <= samples; i++) {
                double at = x + width * i / samples;
                room[0] = Math.max(room[0], SmoothCurve.at(c, upper, upperSlopes, count, at));
                room[1] = Math.min(room[1], SmoothCurve.at(c, lower, lowerSlopes, count, at));
            }
            return room;
        }
    }
}
