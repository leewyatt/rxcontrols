package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.RXBarSeries;
import io.github.leewyatt.rxcontrols.RXCartesianChart;
import io.github.leewyatt.rxcontrols.RXCartesianSeries;
import io.github.leewyatt.rxcontrols.RXLineSeries;
import io.github.leewyatt.rxcontrols.RXRangeSeries;
import javafx.geometry.Orientation;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.ToDoubleBiFunction;

/**
 * Draws an {@link RXCartesianChart}: the axes, the series and the marks at the category
 * under the pointer.
 */
public final class CartesianPlot extends ChartPlot {

    private static final double DIMMED = 0.25;
    private static final double LABEL_GAP = 8.0;
    private static final double LABEL_DISTANCE = 12.0;
    private static final int MEASURED_NAMES = 20;

    /** The part of a category that its bars take at most. */
    private static final double BAR_SHARE = 0.78;

    /** The part of a bar that the gap to the next one takes at most. */
    private static final double MAX_GAP_SHARE = 0.3;

    /** The largest part of the width that the names of lying bars take. */
    private static final double MAX_NAME_SHARE = 0.4;

    /** Room for strokes and dots at the edges of the area that is cut off while it moves. */
    private static final double CLIP_MARGIN = 8.0;

    private final RXCartesianChart chart;
    private final CartesianAxis primary;
    private final CartesianAxis secondary;
    private final CartesianFrame frame = new CartesianFrame();
    private final List<CartesianMark> marks = new ArrayList<>();
    private List<String> names = new ArrayList<>();
    private List<String> nextNames = new ArrayList<>();
    private List<String> leadNames = new ArrayList<>();
    private int count;
    private int nextCount;
    private int lead;
    private int shift;
    private int origin;
    private boolean horizontal;

    private final Tween slide = new Tween(0.0);
    private final Tween span = new Tween(0.0);
    private final Tween pad = new Tween(0.5);
    private final Tween reveal = new Tween(1.0);

    private final Region band = new Region();
    private final Group columns = new Group();
    private final Group lines = new Group();
    private final Group content = new Group(columns, lines);
    private final Rectangle contentClip = new Rectangle();
    private final Rectangle lineClip = new Rectangle();
    private final Line baseline = new Line();
    private final Line crosshair = new Line();
    private final Group markers = new Group();
    private final Group valueLabels = new Group();
    private final Group categoryLabels = new Group();
    private final Label sizer = new Label();
    private List<String> measuredNames = List.of();
    private int hovered = -1;
    private Object emphasized;

    /**
     * Creates the plot.
     *
     * @param chart   the chart
     * @param context what the chart offers
     */
    public CartesianPlot(RXCartesianChart chart, ChartContext context) {
        super(context);
        this.chart = chart;
        primary = new CartesianAxis(chart.getValueAxis(), false);
        secondary = new CartesianAxis(chart.getSecondaryAxis(), true);
        band.getStyleClass().add("band");
        band.setVisible(false);
        baseline.getStyleClass().add("axis-line");
        crosshair.getStyleClass().add("crosshair");
        crosshair.setVisible(false);
        sizer.getStyleClass().add("category-label");
        sizer.setVisible(false);
        categoryLabels.getChildren().add(sizer);
        for (Group group : List.of(primary.gridLines, secondary.gridLines, columns, lines, content, markers,
                valueLabels, primary.labels, secondary.labels, categoryLabels)) {
            group.setAutoSizeChildren(false);
        }
        getChildren().addAll(band, primary.gridLines, secondary.gridLines, content, baseline, crosshair, markers,
                valueLabels, primary.labels, secondary.labels, categoryLabels);
    }

    // ==================== Data ====================

    private List<RXCartesianSeries> data() {
        return chart.getData() == null ? List.of() : chart.getData();
    }

    /** {@inheritDoc} */
    @Override
    protected boolean hasData() {
        return nextCount > 0 && !marks.isEmpty();
    }

    /** {@inheritDoc} */
    @Override
    protected boolean read() {
        List<RXCartesianSeries> data = data();
        boolean lying = chart.getOrientation() == Orientation.HORIZONTAL;
        nextNames = new ArrayList<>(chart.getCategories());
        nextCount = nextNames.size();
        if (nextNames.isEmpty()) {
            for (RXCartesianSeries series : data) {
                nextCount = Math.max(nextCount, series.getValues().size());
            }
        }
        shift = findShift(names, nextNames);
        boolean changed = matchMarks(data, lying) | shift > 0;
        boolean barsShown = false;
        for (CartesianMark mark : marks) {
            changed |= mark.aim(nextCount);
            barsShown |= mark.isColumn() && !mark.gone && mark.series.isVisible();
        }
        changed |= readAxes();
        changed |= span.aim(nextCount);
        // Lines alone reach from edge to edge; bars need room around the first and the last category.
        changed |= pad.aim(barsShown || nextCount == 1 ? 0.5 : 0.0);
        if (!changed) {
            names = nextNames;
        }
        if (!nextNames.equals(measuredNames)) {
            measureNames(nextNames);
            measuredNames = nextNames;
        }
        applyCss();
        return changed;
    }

    private boolean matchMarks(List<RXCartesianSeries> data, boolean lying) {
        Map<RXCartesianSeries, CartesianMark> known = new IdentityHashMap<>();
        if (lying == horizontal) {
            for (CartesianMark mark : marks) {
                if (mark.suits(mark.series)) {
                    known.put(mark.series, mark);
                }
            }
        }
        horizontal = lying;
        List<CartesianMark> next = new ArrayList<>();
        boolean changed = false;
        for (int i = 0; i < data.size(); i++) {
            RXCartesianSeries series = data.get(i);
            CartesianMark mark = known.remove(series);
            if (mark == null) {
                mark = createMark(series);
                changed = true;
            }
            changed |= mark.gone;
            mark.gone = false;
            mark.color = context.color(i, series.getColor());
            mark.readLook();
            next.add(mark);
        }
        for (CartesianMark mark : known.values()) {
            changed |= !mark.gone;
            mark.gone = true;
            next.add(mark);
        }
        if (changed || !next.equals(marks)) {
            marks.clear();
            marks.addAll(next);
            showMarks();
        }
        return changed;
    }

    private CartesianMark createMark(RXCartesianSeries series) {
        boolean second = series.isSecondaryAxis();
        CartesianAxis axis = second ? secondary : primary;
        if (series instanceof RXBarSeries bar) {
            return new BarMark(bar, axis, second, horizontal);
        }
        if (series instanceof RXRangeSeries range) {
            return new RangeMark(range, axis, second, horizontal);
        }
        return new LineMark((RXLineSeries) series, axis, second, horizontal);
    }

    private void showMarks() {
        List<Node> columnNodes = new ArrayList<>();
        List<Node> lineNodes = new ArrayList<>();
        List<Node> markerNodes = new ArrayList<>();
        List<Node> labelNodes = new ArrayList<>();
        for (CartesianMark mark : marks) {
            (mark.isColumn() ? columnNodes : lineNodes).add(mark.root);
            labelNodes.add(mark.labels);
            if (mark instanceof LineMark line) {
                markerNodes.add(line.marker);
            }
        }
        columns.getChildren().setAll(columnNodes);
        lines.getChildren().setAll(lineNodes);
        markers.getChildren().setAll(markerNodes);
        valueLabels.getChildren().setAll(labelNodes);
    }

    private boolean readAxes() {
        for (CartesianMark mark : marks) {
            mark.size(nextCount);
        }
        pile(0, (mark, index) -> mark.gone || !mark.series.isVisible() ? 0.0 : mark.values.aimed(index),
                CartesianMark::lowTarget);
        double[] first = extent(false);
        double[] second = extent(true);
        // With all series off, the chart keeps the axis it had.
        boolean changed = primary.aim(first, null, first != null || second == null);
        return changed | secondary.aim(second, first == null ? null : primary, second != null);
    }

    /** The lowest and highest value on an axis, or {@code null} if no visible series is on it. */
    private double[] extent(boolean second) {
        double[] extent = null;
        for (CartesianMark mark : marks) {
            if (mark.secondary != second || mark.gone || !mark.series.isVisible()) {
                continue;
            }
            if (extent == null) {
                extent = new double[] {Double.NaN, Double.NaN};
            }
            for (int i = 0; i < nextCount; i++) {
                boolean start = mark instanceof RangeMark || mark.stack != null;
                for (double value : start ? new double[] {mark.top[i], mark.base[i]} : new double[] {mark.top[i]}) {
                    if (!Double.isNaN(value)) {
                        extent[0] = Double.isNaN(extent[0]) ? value : Math.min(extent[0], value);
                        extent[1] = Double.isNaN(extent[1]) ? value : Math.max(extent[1], value);
                    }
                }
            }
        }
        return extent;
    }

    /**
     * Works out where each value starts and ends.
     *
     * @param before how many categories before the first are drawn
     * @param value  gives the value of a series in a category
     * @param low    gives the low end of a range
     */
    private void pile(int before, ToDoubleBiFunction<CartesianMark, Integer> value,
                      ToDoubleBiFunction<CartesianMark, Integer> low) {
        Map<String, double[]> positive = new HashMap<>();
        Map<String, double[]> negative = new HashMap<>();
        Map<String, CartesianMark[]> lastPositive = new HashMap<>();
        Map<String, CartesianMark[]> lastNegative = new HashMap<>();
        for (CartesianMark mark : marks) {
            int size = mark.top.length;
            for (int i = 0; i < size; i++) {
                double own = value.applyAsDouble(mark, i - before);
                mark.outermost[i] = true;
                if (mark.stack == null) {
                    mark.base[i] = mark instanceof RangeMark ? low.applyAsDouble(mark, i - before) : 0.0;
                    mark.top[i] = own;
                    continue;
                }
                double part = Double.isNaN(own) ? 0.0 : own;
                // Lines add up as they are; bars grow away from zero on both sides.
                boolean down = part < 0.0 && mark.isColumn();
                double[] sums = (down ? negative : positive).computeIfAbsent(mark.stack, key -> new double[size]);
                mark.base[i] = sums[i];
                sums[i] += part;
                mark.top[i] = sums[i];
                if (part != 0.0 && mark.isColumn()) {
                    CartesianMark[] last = (down ? lastNegative : lastPositive)
                            .computeIfAbsent(mark.stack, key -> new CartesianMark[size]);
                    if (last[i] != null) {
                        last[i].outermost[i] = false;
                    }
                    last[i] = mark;
                }
            }
        }
    }

    /**
     * Finds by how many categories a moving window went on.
     *
     * @return the number of categories that left at the start, 0 if the lists are not such windows
     */
    static int findShift(List<String> former, List<String> next) {
        if (next.isEmpty() || former.isEmpty() || former.equals(next)) {
            return 0;
        }
        for (int shift = 0; shift < former.size(); shift++) {
            int common = Math.min(former.size() - shift, next.size());
            if (former.subList(shift, shift + common).equals(next.subList(0, common))) {
                return shift;
            }
        }
        return 0;
    }

    /** Leaves the widest name in the label that all names get their room from. */
    private void measureNames(List<String> names) {
        // Measuring a text is slow, and the widest name is among the longest ones.
        List<String> longest = names.stream()
                .filter(Objects::nonNull)
                .distinct()
                .sorted(Comparator.comparingInt(String::length).reversed())
                .limit(MEASURED_NAMES)
                .toList();
        String widest = "";
        double width = 0.0;
        for (String name : longest) {
            sizer.setText(name);
            double nameWidth = sizer.prefWidth(-1.0);
            if (nameWidth > width) {
                widest = name;
                width = nameWidth;
            }
        }
        sizer.setText(widest);
    }

    /** {@inheritDoc} */
    @Override
    protected void commit() {
        double progress = progress();
        double slideNow = slide.at(progress);
        int newLead = Math.min(lead + shift, (int) Math.ceil(slideNow + shift));
        List<String> shown = new ArrayList<>(leadNames);
        shown.addAll(names);
        leadNames = names.isEmpty() ? new ArrayList<>()
                : new ArrayList<>(shown.subList(lead + shift - newLead, lead + shift));
        int before = count;
        for (CartesianMark mark : marks) {
            mark.commit(shift, newLead, mark.isColumn() ? index -> progress(index, before) : index -> progress,
                    progress);
        }
        slide.commit(progress);
        slide.startFrom(slideNow + shift);
        span.commit(progress);
        pad.commit(progress);
        reveal.commit(progress);
        primary.commit(progress);
        secondary.commit(progress);
        if (count == 0) {
            arrive();
        }
        origin += shift;
        shift = 0;
        lead = newLead;
        names = nextNames;
        count = nextCount;
    }

    /** Puts everything but the values at its target. */
    private void arrive() {
        slide.startFrom(0.0);
        span.startFrom(span.target());
        pad.startFrom(pad.target());
        primary.arrive();
        secondary.arrive();
    }

    /** {@inheritDoc} */
    @Override
    protected void enter() {
        arrive();
        dropLead();
        for (CartesianMark mark : marks) {
            mark.weight.startFrom(mark.weight.target());
            mark.enter();
        }
        reveal.startFrom(0.0);
    }

    private void dropLead() {
        if (lead > 0) {
            marks.forEach(CartesianMark::trim);
            leadNames = new ArrayList<>();
            lead = 0;
        }
    }

    /** {@inheritDoc} */
    @Override
    protected void settle() {
        dropLead();
        primary.settle();
        secondary.settle();
        if (marks.removeIf(mark -> mark.gone)) {
            showMarks();
        }
    }

    /** {@inheritDoc} */
    @Override
    public List<LegendEntry> legendEntries() {
        List<LegendEntry> entries = new ArrayList<>();
        List<RXCartesianSeries> data = data();
        for (int i = 0; i < data.size(); i++) {
            RXCartesianSeries series = data.get(i);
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
        measure(width, height, progress);
        for (CartesianMark mark : marks) {
            mark.size(lead + count);
        }
        pile(lead, (mark, index) -> value(mark, index) * (mark.stack == null ? 1.0 : mark.weight.at(progress)),
                (mark, index) -> ((RangeMark) mark).low(index, progress(index, count)));

        boolean primaryGrid = primary.isShown();
        primary.draw(frame, progress, chart.isGridLinesVisible(), width, height);
        secondary.draw(frame, progress, chart.isGridLinesVisible() && !primaryGrid, width, height);
        drawBaseline(primaryGrid ? primary : secondary, progress);
        drawColumns(progress);
        for (CartesianMark mark : marks) {
            if (mark instanceof LineMark line) {
                line.draw(frame, lead, progress, index -> text(mark.series, mark.values.target(index)));
            }
        }
        clip(progress);
        drawCategories(progress);
        drawHover(progress);
    }

    private double value(CartesianMark mark, int index) {
        return mark.values.at(index, mark.isColumn() ? progress(index, count) : progress());
    }


    private void measure(double width, double height, double progress) {
        frame.horizontal = horizontal;
        frame.slide = slide.at(progress);
        frame.span = span.at(progress);
        frame.pad = pad.at(progress);
        double first = primary.measure(horizontal, progress);
        double second = secondary.measure(horizontal, progress);
        boolean named = chart.isCategoryLabelsVisible() && !sizer.getText().isEmpty();
        double nameWidth = named ? Math.ceil(sizer.prefWidth(-1.0)) : 0.0;
        double nameHeight = named ? Math.ceil(sizer.prefHeight(-1.0)) : 0.0;
        if (horizontal) {
            frame.left = named ? Math.min(nameWidth, width * MAX_NAME_SHARE) + LABEL_GAP : 0.0;
            // The last tick label sticks out by half its width.
            frame.width = Math.max(0.0, width - frame.left - LABEL_GAP * 2.0);
            frame.top = second + secondary.titleHeight();
            frame.height = Math.max(0.0, height - frame.top - first - primary.titleHeight());
        } else {
            // Without room around the first and the last category, half of their names stick out.
            double overhang = nameWidth / 2.0 * (1.0 - 2.0 * frame.pad);
            frame.left = Math.max(first, Math.min(overhang, width / 4.0));
            double right = Math.max(second, Math.min(overhang, width / 4.0));
            frame.width = Math.max(0.0, width - frame.left - right);
            frame.top = LABEL_GAP + Math.max(primary.titleHeight(), secondary.titleHeight());
            frame.height = Math.max(0.0, height - frame.top - (named ? nameHeight + LABEL_GAP : LABEL_GAP));
        }
    }

    private void drawBaseline(CartesianAxis axis, double progress) {
        double position = Math.floor(axis.position(axis.baseline(progress), frame, progress)) + 0.5;
        baseline.setStartX(horizontal ? position : frame.left);
        baseline.setEndX(horizontal ? position : frame.left + frame.width);
        baseline.setStartY(horizontal ? frame.top : position);
        baseline.setEndY(horizontal ? frame.top + frame.height : position);
    }

    private void drawColumns(double progress) {
        // Each stack and each single series is one column; it narrows while its series fade.
        Map<Object, Double> slots = new LinkedHashMap<>();
        for (CartesianMark mark : marks) {
            if (mark.isColumn()) {
                slots.merge(mark.stack == null ? mark : mark.stack, mark.weight.at(progress), Math::max);
            }
        }
        double total = slots.values().stream().mapToDouble(Double::doubleValue).sum();
        if (slots.isEmpty()) {
            return;
        }
        double room = frame.step() * BAR_SHARE;
        double gap = Math.max(0.0, chart.getBarGap());
        double size = Math.max(1.0, total);
        double width = Math.min(Math.max(0.0, chart.getMaxBarWidth()), (room - gap * (size - 1.0)) / size);
        if (gap > width * MAX_GAP_SHARE) {
            width = Math.min(Math.max(0.0, chart.getMaxBarWidth()), room / (size + MAX_GAP_SHARE * (size - 1.0)));
            gap = Math.min(gap, width * MAX_GAP_SHARE);
        }
        double offset = -(total * (width + gap) - gap) / 2.0;
        Map<Object, Double> offsets = new HashMap<>();
        for (Map.Entry<Object, Double> slot : slots.entrySet()) {
            offsets.put(slot.getKey(), offset);
            offset += slot.getValue() * (width + gap);
        }
        for (CartesianMark mark : marks) {
            if (!mark.isColumn()) {
                continue;
            }
            Object slot = mark.stack == null ? mark : mark.stack;
            double own = width * slots.get(slot);
            if (mark instanceof BarMark bar) {
                bar.draw(frame, lead, offsets.get(slot), own, Math.max(0.0, chart.getBarRadius()), progress,
                        index -> progress(index, count), index -> text(mark.series, mark.values.target(index)));
            } else {
                RangeMark range = (RangeMark) mark;
                range.draw(frame, lead, offsets.get(slot), own, progress, index -> progress(index, count),
                        index -> text(mark.series, mark.values.target(index)),
                        index -> text(mark.series, range.low(index, 1.0)));
            }
        }
    }

    private void clip(double progress) {
        boolean moving = frame.slide != 0.0 || frame.span != span.target();
        content.setClip(moving ? contentClip : null);
        double across = CLIP_MARGIN;
        contentClip.setX(frame.left - (horizontal ? across : 0.0));
        contentClip.setY(frame.top - (horizontal ? 0.0 : across));
        contentClip.setWidth(frame.width + (horizontal ? 2.0 * across : 0.0));
        contentClip.setHeight(frame.height + (horizontal ? 0.0 : 2.0 * across));

        double uncovered = reveal.at(progress);
        lines.setClip(uncovered < 1.0 ? lineClip : null);
        lineClip.setX(frame.left - across);
        lineClip.setY(frame.top - across);
        lineClip.setWidth((frame.width + 2.0 * across) * (horizontal ? 1.0 : uncovered));
        lineClip.setHeight((frame.height + 2.0 * across) * (horizontal ? uncovered : 1.0));
    }

    private void drawCategories(double progress) {
        int used = 1;
        if (chart.isCategoryLabelsVisible() && !names.isEmpty()) {
            double size = horizontal ? sizer.prefHeight(-1.0) : sizer.prefWidth(-1.0) + LABEL_DISTANCE;
            int every = Math.max(1, (int) Math.ceil(size / Math.max(1.0, frame.step()) - 0.01));
            for (int i = -lead; i < count; i++) {
                if (Math.floorMod(origin + i, every) != 0) {
                    continue;
                }
                double position = frame.category(i);
                double beyond = Math.max(frame.categoryStart() - position,
                        position - frame.categoryStart() - frame.categoryLength());
                if (beyond > frame.step()) {
                    continue;
                }
                drawCategory(used++, i < 0 ? leadNames.get(lead + i) : names.get(i), position,
                        every * frame.step(), 1.0 - Math.max(0.0, beyond / frame.step()) * 2.0);
            }
        }
        for (int i = used; i < categoryLabels.getChildren().size(); i++) {
            categoryLabels.getChildren().get(i).setVisible(false);
        }
    }

    private void drawCategory(int position, String name, double c, double room, double opacity) {
        while (categoryLabels.getChildren().size() <= position) {
            Label created = new Label();
            created.getStyleClass().add("category-label");
            categoryLabels.getChildren().add(created);
            created.applyCss();
        }
        Label label = (Label) categoryLabels.getChildren().get(position);
        label.setText(name);
        label.setVisible(true);
        label.setOpacity(Math.max(0.0, Math.min(1.0, opacity)));
        double labelHeight = label.prefHeight(-1.0);
        double limit = horizontal ? frame.left - LABEL_GAP : Math.max(room, frame.width / Math.max(1, count));
        double labelWidth = Math.min(limit, Math.ceil(label.prefWidth(-1.0)));
        if (horizontal) {
            label.resizeRelocate(frame.left - LABEL_GAP - labelWidth, snapPositionY(c - labelHeight / 2.0), labelWidth,
                    labelHeight);
        } else {
            label.resizeRelocate(c - labelWidth / 2.0, frame.top + frame.height + LABEL_GAP, labelWidth, labelHeight);
        }
    }

    // ==================== Pointer ====================

    private int categoryAt(double x, double y) {
        double position = horizontal ? y : x;
        boolean inside = x >= frame.left - CLIP_MARGIN && x <= frame.left + frame.width + CLIP_MARGIN
                && y >= frame.top - CLIP_MARGIN && y <= frame.top + frame.height + CLIP_MARGIN;
        if (!inside || count == 0) {
            return -1;
        }
        return Math.max(0, Math.min(count - 1, (int) Math.round(frame.index(position))));
    }

    /** {@inheritDoc} */
    @Override
    protected void hover(double x, double y) {
        int index = categoryAt(x, y);
        List<TooltipRow> rows = index < 0 ? List.of() : rows(index);
        if (rows.isEmpty()) {
            endHover();
            return;
        }
        if (index != hovered) {
            hovered = index;
            drawHover(progress());
        }
        context.showTooltip(index < names.size() ? names.get(index) : null, rows, x, y);
    }

    private List<TooltipRow> rows(int index) {
        List<TooltipRow> rows = new ArrayList<>();
        for (CartesianMark mark : marks) {
            double value = mark.gone || !mark.series.isVisible() ? Double.NaN : mark.values.target(index);
            if (Double.isNaN(value)) {
                continue;
            }
            String text = text(mark.series, value);
            if (mark instanceof RangeMark range) {
                double low = range.low(index, 1.0);
                if (Double.isNaN(low)) {
                    continue;
                }
                text = text(mark.series, low) + " \u2013 " + text;
            }
            rows.add(new TooltipRow(mark.color, mark.series.getName(), text));
        }
        return rows;
    }

    private String text(RXCartesianSeries series, double value) {
        Function<Number, String> factory = series.getValueTextFactory();
        if (factory != null) {
            return factory.apply(value);
        }
        CartesianAxis axis = series.isSecondaryAxis() ? secondary : primary;
        return chart.getValueTextFactory() == null && axis.hasFormatter() ? axis.text(value) : context.valueText(value);
    }

    private void drawHover(double progress) {
        if (hovered >= count) {
            hovered = -1;
        }
        boolean shown = hovered >= 0;
        boolean barsShown = false;
        boolean linesShown = false;
        for (CartesianMark mark : marks) {
            boolean visible = !mark.gone && mark.series.isVisible();
            barsShown |= visible && mark.isColumn();
            linesShown |= visible && !mark.isColumn();
            if (mark instanceof LineMark line) {
                line.showMarker(frame, hovered, lead, progress);
            }
        }
        band.setVisible(shown && barsShown);
        crosshair.setVisible(shown && linesShown && !barsShown);
        if (!shown) {
            return;
        }
        double c = frame.category(hovered);
        double step = frame.step();
        if (horizontal) {
            band.resizeRelocate(frame.left, c - step / 2.0, frame.width, step);
        } else {
            band.resizeRelocate(c - step / 2.0, frame.top, step, frame.height);
        }
        crosshair.setStartX(horizontal ? frame.left : c);
        crosshair.setEndX(horizontal ? frame.left + frame.width : c);
        crosshair.setStartY(horizontal ? c : frame.top);
        crosshair.setEndY(horizontal ? c : frame.top + frame.height);
    }

    /** {@inheritDoc} */
    @Override
    protected void endHover() {
        if (hovered >= 0) {
            hovered = -1;
            drawHover(progress());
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
        CartesianMark best = null;
        double bestDistance = CLIP_MARGIN;
        double value = horizontal ? x : y;
        double progress = progress();
        for (CartesianMark mark : marks) {
            int at = lead + index;
            if (mark.gone || !mark.series.isVisible() || at >= mark.top.length || Double.isNaN(mark.top[at])) {
                continue;
            }
            double distance;
            if (mark.isColumn()) {
                distance = mark.root.getChildren().get(at).getBoundsInParent().contains(x, y) ? 0.0 : Double.MAX_VALUE;
            } else {
                distance = Math.abs(mark.axis.position(mark.top[at], frame, progress) - value);
            }
            // The later mark is drawn above the earlier one.
            if (distance <= bestDistance) {
                best = mark;
                bestDistance = distance;
            }
        }
        context.fireAction(best == null ? null : best.series, index);
    }

    /** {@inheritDoc} */
    @Override
    public void emphasize(Object key) {
        if (key == emphasized) {
            return;
        }
        emphasized = key;
        boolean all = !(key instanceof RXCartesianSeries series) || !series.isVisible();
        fade(marks.stream().map(mark -> mark.root).toList(),
                node -> all || node.getUserData() == key ? 1.0 : DIMMED);
    }
}
