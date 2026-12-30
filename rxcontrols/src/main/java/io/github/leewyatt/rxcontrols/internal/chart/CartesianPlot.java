package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.RXBarSeries;
import io.github.leewyatt.rxcontrols.RXCartesianChart;
import io.github.leewyatt.rxcontrols.RXCartesianSeries;
import io.github.leewyatt.rxcontrols.RXLineSeries;
import io.github.leewyatt.rxcontrols.RXRangeSeries;
import io.github.leewyatt.rxcontrols.RXWaterfallSeries;
import javafx.geometry.Bounds;
import javafx.geometry.Orientation;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToDoubleBiFunction;
import java.util.function.ToDoubleFunction;
import java.util.stream.IntStream;

/**
 * Draws an {@link RXCartesianChart}: the axes, the series and the marks at the category
 * under the pointer.
 */
public final class CartesianPlot extends ChartPlot {

    private static final double DIMMED = 0.25;
    private static final double LABEL_GAP = 8.0;
    private static final double LABEL_DISTANCE = 12.0;
    private static final int MEASURED_TEXTS = 20;

    /** The part of a category that its bars take at most. */
    private static final double BAR_SHARE = 0.78;

    /** The part of a bar that the gap to the next one takes at most. */
    private static final double MAX_GAP_SHARE = 0.3;

    /** The largest part of the width that the names of lying bars take. */
    private static final double MAX_NAME_SHARE = 0.4;

    /** The largest part of the length of the value axis that value labels take beyond each end. */
    private static final double MAX_LABEL_SHARE = 0.25;

    private static final int OVERHANG_ROUNDS = 4;

    /** The least distance of two categories that the choice of the names is worked out for. */
    private static final double MIN_STEP = 1e-3;

    /** Room for strokes and dots at the edges of the area; what is farther out is cut off. */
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
    private final Tween highRoom = new Tween(0.0);
    private final Tween lowRoom = new Tween(0.0);

    private final Region band = new Region();
    private final Group columns = new Group();
    private final Group lines = new Group();
    private final Group content = new Group(columns, lines);
    private final Rectangle contentClip = new Rectangle();
    private final Rectangle lineClip = new Rectangle();
    private final Line axisLine = new Line();
    private final Line crosshair = new Line();
    private final Group markers = new Group();
    private final Group valueLabels = new Group();
    private final Group categoryLabels = new Group();
    private final Label sizer = new Label();
    private final Text labelSizer = new Text();
    private List<String> measuredNames = List.of();
    private int hovered = -1;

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
        axisLine.getStyleClass().add("axis-line");
        crosshair.getStyleClass().add("crosshair");
        crosshair.setVisible(false);
        sizer.getStyleClass().add("category-label");
        sizer.setVisible(false);
        categoryLabels.getChildren().add(sizer);
        labelSizer.getStyleClass().addAll("value-label", "outside");
        labelSizer.setVisible(false);
        content.setClip(contentClip);
        for (Group group : List.of(primary.gridLines, secondary.gridLines, columns, lines, content, markers,
                valueLabels, primary.labels, secondary.labels, categoryLabels)) {
            group.setAutoSizeChildren(false);
        }
        getChildren().addAll(band, primary.gridLines, secondary.gridLines, content, axisLine, crosshair, markers,
                labelSizer, valueLabels, primary.labels, secondary.labels, categoryLabels);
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
        boolean roomy = nextCount == 1;
        for (CartesianMark mark : marks) {
            changed |= mark.aim(nextCount);
            roomy |= isVisible(mark) && (mark.isColumn() || mark.series.isValueLabelsVisible());
        }
        changed |= readAxes();
        changed |= readLabelRoom();
        changed |= span.aim(nextCount);
        // Lines alone reach from edge to edge; bars and labels need room around the first and the last category.
        changed |= pad.aim(roomy ? 0.5 : 0.0);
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

    private static boolean isVisible(CartesianMark mark) {
        return !mark.gone && mark.series.isVisible();
    }

    /** Works out how much room the value labels need beyond the ends of the value axis. */
    private boolean readLabelRoom() {
        double high = 0.0;
        double low = 0.0;
        for (CartesianMark mark : marks) {
            boolean inside = mark.isColumn() && mark.stack != null;
            if (!isVisible(mark) || !mark.series.isValueLabelsVisible() || inside) {
                continue;
            }
            List<String> highTexts = new ArrayList<>();
            List<String> lowTexts = new ArrayList<>();
            for (int i = 0; i < nextCount; i++) {
                double value = mark.values.aimed(i);
                if (Double.isNaN(value)) {
                    continue;
                }
                String text = mark instanceof WaterfallMark waterfall ? waterfallText(waterfall, i, value)
                        : text(mark.series, value);
                // The labels of lines and the upper ones of ranges stand above, also below zero.
                boolean below = value < 0.0 && (mark instanceof BarMark || mark instanceof WaterfallMark);
                (below ? lowTexts : highTexts).add(text);
                if (mark.series instanceof RXRangeSeries && !Double.isNaN(mark.lowTarget(i))) {
                    lowTexts.add(text(mark.series, mark.lowTarget(i)));
                }
            }
            high = Math.max(high, labelRoom(mark, highTexts));
            low = Math.max(low, labelRoom(mark, lowTexts));
        }
        return highRoom.aim(high) | lowRoom.aim(low);
    }

    private double labelRoom(CartesianMark mark, List<String> texts) {
        if (texts.isEmpty()) {
            return 0.0;
        }
        labelSizer.setText(widest(texts, this::labelWidth));
        Bounds bounds = labelSizer.getLayoutBounds();
        return Math.ceil(horizontal ? bounds.getWidth() : bounds.getHeight()) + mark.labelDistance();
    }

    private double labelWidth(String text) {
        labelSizer.setText(text);
        return labelSizer.getLayoutBounds().getWidth();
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
            if (series instanceof RXWaterfallSeries waterfall) {
                Color up = waterfall.getIncreaseColor();
                Color down = waterfall.getDecreaseColor();
                ((WaterfallMark) mark).setDirectionColors(up == null ? context.increaseColor() : up,
                        down == null ? context.decreaseColor() : down);
            }
            mark.readLook();
            next.add(mark);
        }
        for (int i = 0; i < marks.size(); i++) {
            CartesianMark mark = marks.get(i);
            if (known.get(mark.series) == mark) {
                // One that goes stays with its former neighbor, so that the others do not change places.
                int before = i == 0 ? -1 : next.indexOf(marks.get(i - 1));
                next.add(before + 1, mark);
                changed |= !mark.gone;
                mark.gone = true;
            }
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
            return isArea(range) ? new RangeAreaMark(range, axis, second, horizontal)
                    : new RangeMark(range, axis, second, horizontal);
        }
        if (series instanceof RXWaterfallSeries waterfall) {
            return new WaterfallMark(waterfall, axis, second, horizontal);
        }
        return new LineMark((RXLineSeries) series, axis, second, horizontal);
    }

    private static boolean isArea(RXCartesianSeries series) {
        return series instanceof RXRangeSeries range && range.getShape() == RXRangeSeries.Shape.AREA;
    }

    private void showMarks() {
        List<Node> columnNodes = new ArrayList<>();
        List<Node> areaNodes = new ArrayList<>();
        List<Node> lineNodes = new ArrayList<>();
        List<Node> markerNodes = new ArrayList<>();
        List<Node> labelNodes = new ArrayList<>();
        for (CartesianMark mark : marks) {
            labelNodes.add(mark.labels);
            if (mark instanceof LineMark line) {
                lineNodes.add(line.root);
                markerNodes.add(line.marker);
            } else if (mark instanceof RangeAreaMark area) {
                areaNodes.add(area.root);
                markerNodes.add(0, area.marker);
            } else {
                columnNodes.add(mark.root);
            }
        }
        // A line in the middle of a range is in front of it, whichever comes first in the data.
        lineNodes.addAll(0, areaNodes);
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
        if (first != null && second != null && secondary.hasSetRange() && !primary.hasSetRange()) {
            // A set range stays as it is, so the primary axis takes over the grid of the secondary one.
            boolean moved = secondary.aim(second, null, true);
            return moved | primary.aim(first, secondary.hasInterval() ? secondary : null, true);
        }
        // With all series off, the chart keeps the axis it had.
        boolean changed = primary.aim(first, null, first != null || second == null);
        // An axis without an interval has no grid to share.
        boolean shared = first != null && primary.hasInterval();
        return changed | secondary.aim(second, shared ? primary : null, second != null);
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
                boolean start = mark instanceof FloatingMark || mark.stack != null;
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
     * @param low    gives the start of a value that does not start at zero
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
                    mark.base[i] = mark instanceof FloatingMark ? low.applyAsDouble(mark, i - before) : 0.0;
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
                // Another order of the same names may begin with the last one, too.
                boolean moved = common * 2 >= next.size()
                        || Collections.disjoint(former, next.subList(common, next.size()));
                return moved ? shift : 0;
            }
        }
        return 0;
    }

    /** Leaves the widest name in the label that all names get their room from. */
    private void measureNames(List<String> names) {
        sizer.setText(widest(names, name -> {
            sizer.setText(name);
            return sizer.prefWidth(-1.0);
        }));
    }

    private static String widest(List<String> texts, ToDoubleFunction<String> measure) {
        // Measuring a text is slow, and the widest one is among the longest.
        List<String> longest = texts.stream()
                .filter(Objects::nonNull)
                .distinct()
                .sorted(Comparator.comparingInt(String::length).reversed())
                .limit(MEASURED_TEXTS)
                .toList();
        String widest = "";
        double width = 0.0;
        for (String text : longest) {
            double textWidth = measure.applyAsDouble(text);
            if (textWidth > width) {
                widest = text;
                width = textWidth;
            }
        }
        return widest;
    }

    /** {@inheritDoc} */
    @Override
    protected void commit() {
        double progress = progress();
        double slideNow = slide.at(progress);
        int newLead = names.isEmpty() ? 0 : Math.min(lead + shift, (int) Math.ceil(slideNow + shift));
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
        highRoom.commit(progress);
        lowRoom.commit(progress);
        primary.commit(progress);
        secondary.commit(progress);
        drop(mark -> mark.gone && mark.weight.isFaded());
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
        highRoom.startFrom(highRoom.target());
        lowRoom.startFrom(lowRoom.target());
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
        drop(mark -> mark.gone);
    }

    private void drop(Predicate<CartesianMark> condition) {
        if (marks.removeIf(condition)) {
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
            Color color = context.color(i, series.getColor());
            entries.add(new LegendEntry(series, series.getName(),
                    isArea(series) ? RangeAreaMark.keyColor(color) : color, series.visibleProperty()));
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
                (mark, index) -> ((FloatingMark) mark).start(index, valueProgress(mark, index)));

        // The secondary axis has lines of its own where the primary one is not there or has no interval.
        boolean grid = primary.hasInterval() || !secondary.isShown();
        primary.draw(frame, progress, chart.isGridLinesVisible() && grid, width, height);
        secondary.draw(frame, progress, chart.isGridLinesVisible() && !(grid && primary.isShown()), width, height);
        drawBaseline(primary.isShown() ? primary : secondary, progress);
        drawColumns(progress);
        for (CartesianMark mark : marks) {
            if (mark instanceof LineMark line) {
                line.draw(frame, lead, progress, index -> text(mark.series, mark.values.target(index)));
            } else if (mark instanceof RangeAreaMark area) {
                area.draw(frame, lead, progress, index -> text(mark.series, highEnd(area, index)),
                        index -> text(mark.series, lowEnd(area, index)));
            }
        }
        clip();
        drawCategories(progress);
        drawHover(progress);
    }

    private double value(CartesianMark mark, int index) {
        return mark.values.at(index, valueProgress(mark, index));
    }

    private double valueProgress(CartesianMark mark, int index) {
        return mark.isColumn() ? progress(index, count) : progress();
    }

    private static double highEnd(RangeAreaMark mark, int index) {
        return Math.max(mark.values.target(index), mark.start(index, 1.0));
    }

    private static double lowEnd(RangeAreaMark mark, int index) {
        return Math.min(mark.values.target(index), mark.start(index, 1.0));
    }

    private void measure(double width, double height, double progress) {
        frame.horizontal = horizontal;
        frame.slide = slide.at(progress);
        frame.span = span.at(progress);
        frame.pad = pad.at(progress);
        frame.uncovered = reveal.at(progress);
        double most = (horizontal ? width : height) * MAX_LABEL_SHARE;
        frame.highRoom = Math.max(horizontal ? LABEL_GAP * 2.0 : LABEL_GAP, Math.min(highRoom.at(progress), most));
        frame.lowRoom = Math.min(lowRoom.at(progress), most);
        double first = primary.measure(horizontal, progress);
        double second = secondary.measure(horizontal, progress);
        boolean named = chart.isCategoryLabelsVisible() && !sizer.getText().isEmpty();
        double nameWidth = named ? Math.ceil(sizer.prefWidth(-1.0)) : 0.0;
        double nameHeight = named ? Math.ceil(sizer.prefHeight(-1.0)) : 0.0;
        if (horizontal) {
            frame.left = (named ? Math.min(nameWidth, width * MAX_NAME_SHARE) + LABEL_GAP : 0.0) + frame.lowRoom;
            frame.width = Math.max(0.0, width - frame.left - frame.highRoom);
            frame.top = second + secondary.titleHeight();
            frame.height = Math.max(0.0, height - frame.top - first - primary.titleHeight());
        } else {
            frame.left = first;
            frame.width = Math.max(0.0, width - first - second);
            // Half of the first and the last name may be wider than the room around their categories. More
            // room for them moves the categories closer together, a little less with each round.
            for (int i = 0; i < OVERHANG_ROUNDS; i++) {
                double overhang = Math.min(nameWidth / 2.0 - frame.pad * frame.step(), width / 4.0);
                frame.left = Math.max(first, overhang);
                frame.width = Math.max(0.0, width - frame.left - Math.max(second, overhang));
            }
            frame.top = frame.highRoom + Math.max(primary.titleHeight(), secondary.titleHeight());
            frame.height = Math.max(0.0, height - frame.top - frame.lowRoom
                    - (named ? nameHeight + LABEL_GAP : LABEL_GAP));
        }
    }

    private void drawBaseline(CartesianAxis axis, double progress) {
        double position = Math.floor(axis.position(axis.baseline(progress), frame, progress)) + 0.5;
        axisLine.setStartX(horizontal ? position : frame.left);
        axisLine.setEndX(horizontal ? position : frame.left + frame.width);
        axisLine.setStartY(horizontal ? frame.top : position);
        axisLine.setEndY(horizontal ? frame.top + frame.height : position);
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
                        this::labelOpacity, index -> text(mark.series, mark.values.target(index)));
            } else if (mark instanceof WaterfallMark waterfall) {
                waterfall.draw(frame, lead, offsets.get(slot), own, Math.max(0.0, chart.getBarRadius()), progress,
                        this::labelOpacity, index -> waterfallText(waterfall, index, mark.values.target(index)));
            } else {
                RangeMark range = (RangeMark) mark;
                range.draw(frame, lead, offsets.get(slot), own, progress, this::labelOpacity,
                        index -> text(mark.series, mark.values.target(index)),
                        index -> text(mark.series, range.start(index, 1.0)));
            }
        }
        separateLabels();
    }

    /** Hides the labels of the columns that would cover another label or a column beside them. */
    private void separateLabels() {
        if (marks.stream().noneMatch(CartesianPlot::isLabeledColumn)) {
            return;
        }
        Map<Integer, List<Bounds>> taken = new HashMap<>();
        for (CartesianMark mark : marks) {
            if (mark.isColumn()) {
                for (Node node : mark.columns()) {
                    if (node.isVisible()) {
                        Bounds box = node.getBoundsInParent();
                        taken.computeIfAbsent(place(box), key -> new ArrayList<>()).add(box);
                    }
                }
            }
        }
        for (CartesianMark mark : marks) {
            if (!isLabeledColumn(mark)) {
                continue;
            }
            for (Node node : mark.labels.getChildren()) {
                if (node.isVisible()) {
                    Bounds box = CartesianMark.digits((Text) node);
                    int place = place(box);
                    // A label is not wider than a category, so it does not reach beyond the next one.
                    boolean free = IntStream.rangeClosed(place - 1, place + 1)
                            .mapToObj(near -> taken.getOrDefault(near, List.of()))
                            .flatMap(List::stream)
                            .noneMatch(other -> overlaps(box, other));
                    node.setVisible(free);
                    if (free) {
                        taken.computeIfAbsent(place, key -> new ArrayList<>()).add(box);
                    }
                }
            }
        }
    }

    private static boolean isLabeledColumn(CartesianMark mark) {
        return mark.isColumn() && mark.stack == null && mark.series.isValueLabelsVisible();
    }

    private int place(Bounds box) {
        double center = horizontal ? box.getCenterY() : box.getCenterX();
        return (int) Math.floor((center - frame.categoryStart()) / Math.max(MIN_STEP, frame.step()));
    }

    private static boolean overlaps(Bounds box, Bounds other) {
        return Math.min(box.getMaxX(), other.getMaxX()) - Math.max(box.getMinX(), other.getMinX()) > 0.5
                && Math.min(box.getMaxY(), other.getMaxY()) - Math.max(box.getMinY(), other.getMinY()) > 0.5;
    }

    /** In the entrance the labels come with their bars; later only their texts change. */
    private double labelOpacity(int index) {
        return isEntering() ? progress(index, count) : 1.0;
    }

    private void clip() {
        // Beyond the first and the last category there are the dots of a line, and parts that move in or out.
        double along = frame.slide != 0.0 || frame.span != span.target() ? 0.0 : CLIP_MARGIN;
        double sideways = horizontal ? CLIP_MARGIN : along;
        double upwards = horizontal ? along : CLIP_MARGIN;
        contentClip.setX(Math.floor(frame.left - sideways));
        contentClip.setY(Math.floor(frame.top - upwards));
        contentClip.setWidth(Math.ceil(frame.width + 2.0 * sideways));
        contentClip.setHeight(Math.ceil(frame.height + 2.0 * upwards));

        lines.setClip(frame.uncovered < 1.0 ? lineClip : null);
        lineClip.setX(frame.left - CLIP_MARGIN);
        lineClip.setY(frame.top - CLIP_MARGIN);
        lineClip.setWidth((frame.width + 2.0 * CLIP_MARGIN) * (horizontal ? 1.0 : frame.uncovered));
        lineClip.setHeight((frame.height + 2.0 * CLIP_MARGIN) * (horizontal ? frame.uncovered : 1.0));
    }

    private void drawCategories(double progress) {
        int used = 1;
        if (chart.isCategoryLabelsVisible() && !names.isEmpty()) {
            double size = horizontal ? sizer.prefHeight(-1.0) : sizer.prefWidth(-1.0) + LABEL_DISTANCE;
            int every = Math.max(1, (int) Math.ceil(size / Math.max(MIN_STEP, frame.step()) - 0.01));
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
        double nameEnd = frame.left - frame.lowRoom - LABEL_GAP;
        double limit = horizontal ? nameEnd : Math.max(room, frame.width / Math.max(1, count));
        double labelWidth = Math.min(limit, Math.ceil(label.prefWidth(-1.0)));
        if (horizontal) {
            label.resizeRelocate(nameEnd - labelWidth, snapPositionY(c - labelHeight / 2.0), labelWidth, labelHeight);
        } else {
            label.resizeRelocate(c - labelWidth / 2.0, frame.top + frame.height + frame.lowRoom + LABEL_GAP, labelWidth,
                    labelHeight);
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
            if (mark.series instanceof RXRangeSeries) {
                double low = ((FloatingMark) mark).start(index, 1.0);
                if (Double.isNaN(low)) {
                    continue;
                }
                text = text(mark.series, low) + " \u2013 " + text;
            }
            if (mark instanceof WaterfallMark waterfall && !waterfall.isTotal(index)) {
                rows.add(new TooltipRow(waterfall.color(index), mark.series.getName(),
                        waterfallText(waterfall, index, value)));
                rows.add(new TooltipRow(null, ((RXWaterfallSeries) mark.series).getTotalText(), text));
            } else {
                rows.add(new TooltipRow(mark instanceof RangeAreaMark ? RangeAreaMark.keyColor(mark.color) : mark.color,
                        mark.series.getName(), text));
            }
        }
        return rows;
    }

    /** The text of a bar: the total, or the change with its sign. */
    private String waterfallText(WaterfallMark mark, int index, double total) {
        if (mark.isTotal(index)) {
            return text(mark.series, total);
        }
        String text = text(mark.series, mark.change(index));
        return mark.change(index) > 0.0 && !text.startsWith("+") ? "+" + text : text;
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
            } else if (mark instanceof RangeAreaMark area) {
                area.showMarker(frame, hovered, lead, progress);
            }
        }
        band.setVisible(shown && barsShown);
        crosshair.setVisible(shown && linesShown && !barsShown && frame.covers(frame.category(hovered)));
        if (!shown) {
            return;
        }
        double c = frame.category(hovered);
        double from = Math.max(frame.categoryStart(), c - frame.step() / 2.0);
        double to = Math.min(frame.categoryStart() + frame.categoryLength(), c + frame.step() / 2.0);
        if (horizontal) {
            band.resizeRelocate(frame.left, from, frame.width, Math.max(0.0, to - from));
        } else {
            band.resizeRelocate(from, frame.top, Math.max(0.0, to - from), frame.height);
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
        // The lines are drawn above the bars. Beside the bars, the height of a line is enough.
        CartesianMark best = lineAt(index, x, y, Math.abs((horizontal ? y : x) - frame.category(index)));
        if (best == null) {
            best = columnAt(index, x, y);
        }
        if (best == null) {
            best = lineAt(index, x, y, 0.0);
        }
        if (best == null) {
            best = areaAt(x, y);
        }
        context.fireAction(best == null ? null : best.series, index);
    }

    private boolean isDrawn(CartesianMark mark, int index) {
        int at = lead + index;
        return isVisible(mark) && at < mark.top.length && !Double.isNaN(mark.top[at]);
    }

    /** Finds the nearest line; of two at the same place the later one, which is drawn above. */
    private CartesianMark lineAt(int index, double x, double y, double beside) {
        CartesianMark best = null;
        double bestDistance = CLIP_MARGIN;
        for (CartesianMark mark : marks) {
            if (!(mark instanceof LineMark) || !isDrawn(mark, index)) {
                continue;
            }
            double position = mark.axis.position(mark.top[lead + index], frame, progress());
            double distance = Math.hypot(beside, position - (horizontal ? x : y));
            if (distance <= bestDistance) {
                best = mark;
                bestDistance = distance;
            }
        }
        return best;
    }

    private CartesianMark areaAt(double x, double y) {
        CartesianMark best = null;
        for (CartesianMark mark : marks) {
            best = mark instanceof RangeAreaMark area && isVisible(mark) && area.contains(x, y) ? mark : best;
        }
        return best;
    }

    private CartesianMark columnAt(int index, double x, double y) {
        CartesianMark best = null;
        for (CartesianMark mark : marks) {
            if (mark.isColumn() && isDrawn(mark, index)) {
                Node node = mark.columns().get(lead + index);
                best = node.isVisible() && node.getBoundsInParent().contains(x, y) ? mark : best;
            }
        }
        return best;
    }

    /** {@inheritDoc} */
    @Override
    protected void showEmphasis(Object key) {
        boolean all = !(key instanceof RXCartesianSeries series) || !series.isVisible();
        fade(marks.stream().map(mark -> mark.root).toList(),
                node -> all || node.getUserData() == key ? 1.0 : DIMMED);
    }
}
