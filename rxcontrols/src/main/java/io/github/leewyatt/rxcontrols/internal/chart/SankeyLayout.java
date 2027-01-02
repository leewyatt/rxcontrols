package io.github.leewyatt.rxcontrols.internal.chart;


import io.github.leewyatt.rxcontrols.chart.RXSankeyChart.NodeAlignment;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.IntStream;

/**
 * Places the nodes and links of a flow from left to right. Nodes stand in layers, one above the
 * other. A link to a layer beyond the next one has a lane in every layer between, so that it runs
 * past the nodes there instead of behind them.
 *
 * <p>The constructor chooses the layers and the order in each of them, with little crossing of the
 * links; {@link #place} then finds positions for a height that keep the links as level as possible.
 * The same flow always gets the same picture.</p>
 */
final class SankeyLayout {

    // The search of the order: how often it starts, less for a large flow, and how long it goes on.
    private static final int ATTEMPTS = 12;
    private static final int ATTEMPTS_BY_SIZE = 1200;
    private static final int ORDER_ROUNDS = 6;
    private static final int IDLE_ROUNDS = 2;
    private static final int MOVE_ROUNDS = 8;

    /** How many places a node or lane may move at once. */
    private static final int REACH = 24;

    /** How much more crossing keeps the former order. */
    private static final double KEPT_ORDER = 1.5;

    private static final int PLACE_ROUNDS = 40;
    private static final int SCALE_ROUNDS = 40;
    private static final int LINE_ROUNDS = 12;

    /** The first rounds of placing look to one side only, which carries positions across all layers. */
    private static final int ONE_SIDED_ROUNDS = 6;

    /** The part of the width they would have without texts that the links keep. */
    private static final double TEXT_SHARE = 0.85;

    /** The largest part of the height that the gaps of a layer take. */
    private static final double MAX_GAP_SHARE = 0.4;

    /** The gap between a node and a lane, and between two lanes, as parts of that between two nodes. */
    private static final double LANE_GAP = 0.6;
    private static final double LANES_GAP = 0.25;

    private static final double ROUNDING_NOISE = 1e-9;

    /** How much a node without links on the side in question holds on to its place. */
    private static final double INERTIA = 1e-6;

    private final int nodeCount;
    private final int[] source;
    private final int[] target;

    // The nodes, followed by the lanes.
    private final int[] layer;
    private final double[] size;
    private final int[] position;
    private final double[] center;
    private final List<List<Segment>> before = new ArrayList<>();
    private final List<List<Segment>> after = new ArrayList<>();

    // The same without objects, for the search of the order.
    private final int[][] leftEnds;
    private final double[][] leftValues;
    private final int[][] rightEnds;
    private final double[][] rightValues;

    private final int[][] layers;
    private final Segment[][] courses;
    private double scale;

    /** The part of a link between two neighboring layers. */
    private static final class Segment {

        private final int link;
        private final int left;
        private final int right;
        private final double value;

        // Where it leaves and arrives, from the middle of the node or lane, in units of the values.
        private double leftOffset;
        private double rightOffset;

        private Segment(int link, int left, int right, double value) {
            this.link = link;
            this.left = left;
            this.right = right;
            this.value = value;
        }
    }

    /**
     * Chooses the layers and the order.
     *
     * @param nodeCount the number of nodes, each with at least one link
     * @param source    the node each link starts at
     * @param target    the node each link ends at; the links form no loop
     * @param value     the values of the links, above 0
     * @param alignment how nodes with a choice of layers are placed
     * @param former    the layout before, or {@code null}; its order stays as long as it is about as good
     * @param formerly  the number of each node in the layout before, or a negative one for a new node
     */
    SankeyLayout(int nodeCount, int[] source, int[] target, double[] value, NodeAlignment alignment,
                 SankeyLayout former, int[] formerly) {
        this.nodeCount = nodeCount;
        this.source = source;
        this.target = target;
        int linkCount = source.length;
        int[] nodeLayer = layers(nodeCount, source, target, alignment);
        int lanes = 0;
        for (int i = 0; i < linkCount; i++) {
            lanes += nodeLayer[target[i]] - nodeLayer[source[i]] - 1;
        }
        int slots = nodeCount + lanes;
        layer = Arrays.copyOf(nodeLayer, slots);
        size = new double[slots];
        position = new int[slots];
        center = new double[slots];
        leftEnds = new int[slots][];
        leftValues = new double[slots][];
        rightEnds = new int[slots][];
        rightValues = new double[slots][];
        for (int i = 0; i < slots; i++) {
            before.add(new ArrayList<>());
            after.add(new ArrayList<>());
        }
        courses = new Segment[linkCount][];
        int lane = nodeCount;
        for (int i = 0; i < linkCount; i++) {
            int steps = layer[target[i]] - layer[source[i]];
            courses[i] = new Segment[steps];
            int left = source[i];
            for (int step = 0; step < steps; step++) {
                int right = target[i];
                if (step < steps - 1) {
                    right = lane++;
                    layer[right] = layer[left] + 1;
                }
                Segment segment = new Segment(i, left, right, value[i]);
                courses[i][step] = segment;
                after.get(left).add(segment);
                before.get(right).add(segment);
                left = right;
            }
        }
        for (int i = 0; i < slots; i++) {
            size[i] = Math.max(sum(before.get(i)), sum(after.get(i)));
        }
        for (int i = 0; i < slots; i++) {
            leftEnds[i] = before.get(i).stream().mapToInt(segment -> segment.left).toArray();
            leftValues[i] = before.get(i).stream().mapToDouble(segment -> segment.value).toArray();
            rightEnds[i] = after.get(i).stream().mapToInt(segment -> segment.right).toArray();
            rightValues[i] = after.get(i).stream().mapToDouble(segment -> segment.value).toArray();
        }
        layers = firstOrder(slots);
        reduceCrossings();
        if (former != null) {
            keepOrder(former, formerSlots(former, formerly));
        }
        placePorts();
    }

    private static double sum(List<Segment> segments) {
        return segments.stream().mapToDouble(segment -> segment.value).sum();
    }

    // ==================== Loops ====================

    /**
     * Finds the links to leave out so that no loop is left: going through the links in their order,
     * each one that would close a loop with the ones before.
     *
     * @param nodeCount the number of nodes
     * @param source    the node each link starts at
     * @param target    the node each link ends at
     * @return whether to leave out each link
     */
    static boolean[] closing(int nodeCount, int[] source, int[] target) {
        boolean[] closing = new boolean[source.length];
        int[] order = new int[nodeCount];
        if (depths(nodeCount, source, target, closing, order)) {
            return closing;
        }
        List<List<Integer>> next = new ArrayList<>();
        for (int i = 0; i < nodeCount; i++) {
            next.add(new ArrayList<>());
        }
        for (int i = 0; i < source.length; i++) {
            closing[i] = leadsTo(next, target[i], source[i]);
            if (!closing[i]) {
                next.get(source[i]).add(target[i]);
            }
        }
        return closing;
    }

    private static boolean leadsTo(List<List<Integer>> next, int from, int to) {
        boolean[] seen = new boolean[next.size()];
        List<Integer> open = new ArrayList<>(List.of(from));
        seen[from] = true;
        while (!open.isEmpty()) {
            int node = open.remove(open.size() - 1);
            if (node == to) {
                return true;
            }
            for (int other : next.get(node)) {
                if (!seen[other]) {
                    seen[other] = true;
                    open.add(other);
                }
            }
        }
        return false;
    }

    // ==================== Layers ====================

    private static int[] layers(int nodeCount, int[] source, int[] target, NodeAlignment alignment) {
        boolean[] none = new boolean[source.length];
        int[] fromStart = new int[nodeCount];
        int[] toEnd = new int[nodeCount];
        depths(nodeCount, source, target, none, fromStart);
        depths(nodeCount, target, source, none, toEnd);
        int last = Arrays.stream(fromStart).max().orElse(0);
        int[] layer = new int[nodeCount];
        for (int i = 0; i < nodeCount; i++) {
            layer[i] = switch (alignment) {
                case START -> fromStart[i];
                case END -> last - toEnd[i];
                case JUSTIFY -> toEnd[i] == 0 ? last : fromStart[i];
            };
        }
        return layer;
    }

    /**
     * Works out the length of the longest way to each node.
     *
     * @return whether there is no loop
     */
    private static boolean depths(int nodeCount, int[] source, int[] target, boolean[] without, int[] depth) {
        int[] open = new int[nodeCount];
        List<List<Integer>> next = new ArrayList<>();
        for (int i = 0; i < nodeCount; i++) {
            next.add(new ArrayList<>());
        }
        for (int i = 0; i < source.length; i++) {
            if (!without[i]) {
                next.get(source[i]).add(target[i]);
                open[target[i]]++;
            }
        }
        List<Integer> ready = new ArrayList<>();
        for (int i = 0; i < nodeCount; i++) {
            if (open[i] == 0) {
                ready.add(i);
            }
        }
        for (int i = 0; i < ready.size(); i++) {
            int node = ready.get(i);
            for (int other : next.get(node)) {
                depth[other] = Math.max(depth[other], depth[node] + 1);
                if (--open[other] == 0) {
                    ready.add(other);
                }
            }
        }
        return ready.size() == nodeCount;
    }

    // ==================== Order ====================

    /** Follows the links from each start to the end, which keeps together what belongs together. */
    private int[][] firstOrder(int slots) {
        int count = Arrays.stream(layer).max().orElse(-1) + 1;
        List<List<Integer>> order = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            order.add(new ArrayList<>());
        }
        boolean[] seen = new boolean[slots];
        for (int start = 0; start < nodeCount; start++) {
            if (!before.get(start).isEmpty()) {
                continue;
            }
            List<Integer> open = new ArrayList<>(List.of(start));
            while (!open.isEmpty()) {
                int slot = open.remove(open.size() - 1);
                if (seen[slot]) {
                    continue;
                }
                seen[slot] = true;
                order.get(layer[slot]).add(slot);
                List<Segment> next = after.get(slot);
                for (int i = next.size() - 1; i >= 0; i--) {
                    open.add(next.get(i).right);
                }
            }
        }
        return order.stream().map(row -> row.stream().mapToInt(Integer::intValue).toArray()).toArray(int[][]::new);
    }

    /**
     * Tries several orders to start from, since each one leads to an end of its own: that of the
     * links, and shuffled ones, which are always the same for the same flow.
     */
    private void reduceCrossings() {
        int[][] start = copy(layers);
        int[][] best = start;
        double least = Double.POSITIVE_INFINITY;
        Random random = new Random(0L);
        int attempts = Math.max(1, Math.min(ATTEMPTS, ATTEMPTS_BY_SIZE / position.length));
        for (int attempt = 0; attempt < attempts && least > 0.0; attempt++) {
            int[][] order = copy(start);
            if (attempt > 0) {
                Arrays.stream(order).forEach(row -> shuffle(row, random));
            }
            use(order);
            double crossings = settle(attempt % 2 == 0);
            if (crossings < least) {
                least = crossings;
                best = copy(layers);
            }
        }
        use(best);
    }

    private static void shuffle(int[] row, Random random) {
        for (int i = row.length - 1; i > 0; i--) {
            int other = random.nextInt(i + 1);
            int slot = row[i];
            row[i] = row[other];
            row[other] = slot;
        }
    }

    /** Finds what each node and lane was in a former layout, a negative number for a new one. */
    private int[] formerSlots(SankeyLayout former, int[] formerly) {
        int[] slots = Arrays.copyOf(formerly, layer.length);
        Arrays.fill(slots, nodeCount, slots.length, -1);
        Map<List<Integer>, List<Integer>> links = new HashMap<>();
        for (int i = 0; i < former.source.length; i++) {
            links.computeIfAbsent(List.of(former.source[i], former.target[i]), ends -> new ArrayList<>()).add(i);
        }
        for (int i = 0; i < source.length; i++) {
            List<Integer> same = links.get(List.of(formerly[source[i]], formerly[target[i]]));
            if (same == null || same.isEmpty()) {
                continue;
            }
            for (Segment segment : former.courses[same.remove(0)]) {
                int step = former.layer[segment.right] - layer[source[i]] - 1;
                if (segment.right >= former.nodeCount && step >= 0 && step < courses[i].length - 1) {
                    slots[courses[i][step].right] = segment.right;
                }
            }
        }
        return slots;
    }

    /**
     * Goes back to the order of a former layout, or to one near it, unless the links cross much more
     * then. What is new or comes from another layer goes to the best place between the others.
     */
    private void keepOrder(SankeyLayout former, int[] formerSlots) {
        double least = crossings();
        int[][] found = copy(layers);
        double[] place = new double[layer.length];
        List<Integer> free = new ArrayList<>();
        for (int slot = 0; slot < place.length; slot++) {
            int known = formerSlots[slot];
            place[slot] = known < 0 ? 1.0 : (former.position[known] + 0.5) / former.layers[former.layer[known]].length;
            if (known < 0 || former.layer[known] != layer[slot]) {
                free.add(slot);
            }
        }
        if (free.size() == place.length) {
            return;
        }
        use(Arrays.stream(found).map(row -> Arrays.stream(row).boxed()
                .sorted(Comparator.comparingDouble(slot -> place[slot])).mapToInt(Integer::intValue).toArray())
                .toArray(int[][]::new));
        boolean moved = true;
        for (int round = 0; round < MOVE_ROUNDS && moved; round++) {
            moved = false;
            for (int slot : free) {
                moved |= move(layers[layer[slot]], slot, REACH);
            }
        }
        if (crossings() > least * KEPT_ORDER && settle(true) > least * KEPT_ORDER) {
            use(found);
            turnOver(formerSlots, place);
        }
    }

    /** Turns the picture upside down, with the same crossings, if more nodes are where they were then. */
    private void turnOver(int[] formerSlots, double[] place) {
        int balance = 0;
        for (int[] row : layers) {
            int[] known = Arrays.stream(row).filter(slot -> formerSlots[slot] >= 0).toArray();
            for (int i = 0; i < known.length; i++) {
                for (int j = i + 1; j < known.length; j++) {
                    balance += place[known[i]] <= place[known[j]] ? 1 : -1;
                }
            }
        }
        if (balance < 0) {
            use(Arrays.stream(layers).map(row -> IntStream.range(0, row.length).map(i -> row[row.length - 1 - i])
                    .toArray()).toArray(int[][]::new));
        }
    }

    private void use(int[][] order) {
        for (int i = 0; i < layers.length; i++) {
            layers[i] = order[i];
            number(layers[i]);
        }
    }

    private static int[][] copy(int[][] order) {
        return Arrays.stream(order).map(int[]::clone).toArray(int[][]::new);
    }

    /** Improves the order until that leads no further, and returns the crossings. */
    private double settle(boolean forward) {
        double least = Double.POSITIVE_INFINITY;
        int[][] best = copy(layers);
        int idle = 0;
        for (int round = 0; round < ORDER_ROUNDS && idle < IDLE_ROUNDS && least > 0.0; round++) {
            for (int i = 1; i < layers.length; i++) {
                sort(layers[forward ? i : layers.length - 1 - i], forward);
            }
            move(1);
            double crossings = crossings();
            idle++;
            if (crossings < least) {
                least = crossings;
                best = copy(layers);
                idle = 0;
            }
            forward = !forward;
        }
        use(best);
        if (least > 0.0) {
            move(REACH);
            least = crossings();
        }
        return least;
    }

    private void number(int[] row) {
        for (int i = 0; i < row.length; i++) {
            position[row[i]] = i;
        }
    }

    /** Sorts a layer by the average position of what its links lead to on one side. */
    private void sort(int[] row, boolean left) {
        double[] wanted = new double[position.length];
        for (int slot : row) {
            int[] ends = left ? leftEnds[slot] : rightEnds[slot];
            double[] values = left ? leftValues[slot] : rightValues[slot];
            double weight = 0.0;
            double sum = 0.0;
            for (int i = 0; i < ends.length; i++) {
                sum += values[i] * position[ends[i]];
                weight += values[i];
            }
            wanted[slot] = weight > 0.0 ? sum / weight : position[slot];
        }
        int[] sorted = Arrays.stream(row).boxed().sorted(Comparator.comparingDouble(slot -> wanted[slot]))
                .mapToInt(Integer::intValue).toArray();
        System.arraycopy(sorted, 0, row, 0, row.length);
        number(row);
    }

    /**
     * Moves each node and lane to the place in its layer where its links cross the least.
     *
     * @param reach how many places it may move at once
     */
    private void move(int reach) {
        boolean moved = true;
        for (int round = 0; round < MOVE_ROUNDS && moved; round++) {
            moved = false;
            for (int[] row : layers) {
                for (int slot : row.clone()) {
                    moved |= move(row, slot, reach);
                }
            }
        }
    }

    private boolean move(int[] row, int slot, int reach) {
        int at = position[slot];
        int best = at;
        double least = 0.0;
        for (int step = -1; step <= 1; step += 2) {
            double change = 0.0;
            int end = Math.max(-1, Math.min(row.length, at + step * (reach + 1)));
            for (int i = at + step; i != end; i += step) {
                change += step < 0 ? -gain(row[i], slot) : -gain(slot, row[i]);
                if (change < least - ROUNDING_NOISE) {
                    least = change;
                    best = i;
                }
            }
        }
        int step = Integer.signum(best - at);
        for (int i = at; i != best; i += step) {
            row[i] = row[i + step];
            position[row[i]] = i;
        }
        row[best] = slot;
        position[slot] = best;
        return best != at;
    }

    /** How much less the links of two nodes or lanes cross if these change places. */
    private double gain(int upper, int lower) {
        return gain(leftEnds[upper], leftValues[upper], leftEnds[lower], leftValues[lower])
                + gain(rightEnds[upper], rightValues[upper], rightEnds[lower], rightValues[lower]);
    }

    private double gain(int[] ends, double[] values, int[] otherEnds, double[] otherValues) {
        double gain = 0.0;
        for (int i = 0; i < ends.length; i++) {
            int place = position[ends[i]];
            double sum = 0.0;
            for (int j = 0; j < otherEnds.length; j++) {
                int other = position[otherEnds[j]];
                sum += place > other ? otherValues[j] : place < other ? -otherValues[j] : 0.0;
            }
            gain += values[i] * sum;
        }
        return gain;
    }

    /**
     * Returns how much the links cross: for each two of them the product of their values, which
     * goes with the area where one covers the other.
     */
    double crossings() {
        double crossings = 0.0;
        for (int i = 0; i + 1 < layers.length; i++) {
            // The sums of the values that arrive up to each position of the next layer, as a Fenwick tree.
            double[] arrived = new double[layers[i + 1].length + 1];
            double all = 0.0;
            for (int slot : layers[i]) {
                for (Segment segment : after.get(slot)) {
                    double above = 0.0;
                    for (int at = position[segment.right] + 1; at > 0; at -= at & -at) {
                        above += arrived[at];
                    }
                    crossings += segment.value * (all - above);
                }
                for (Segment segment : after.get(slot)) {
                    all += segment.value;
                    for (int at = position[segment.right] + 1; at < arrived.length; at += at & -at) {
                        arrived[at] += segment.value;
                    }
                }
            }
        }
        // What is left of sums and differences of the same values is no crossing.
        return crossings > ROUNDING_NOISE * Arrays.stream(size).map(value -> value * value).sum() ? crossings : 0.0;
    }

    /** Lines up the links along the edges of each node, in the order of where they lead to. */
    private void placePorts() {
        for (int slot = 0; slot < layer.length; slot++) {
            before.get(slot).sort(Comparator.comparingInt((Segment segment) -> position[segment.left])
                    .thenComparingInt(segment -> segment.link));
            after.get(slot).sort(Comparator.comparingInt((Segment segment) -> position[segment.right])
                    .thenComparingInt(segment -> segment.link));
            double top = -size[slot] / 2.0;
            for (Segment segment : before.get(slot)) {
                segment.rightOffset = top + segment.value / 2.0;
                top += segment.value;
            }
            top = -size[slot] / 2.0;
            for (Segment segment : after.get(slot)) {
                segment.leftOffset = top + segment.value / 2.0;
                top += segment.value;
            }
        }
    }

    // ==================== Positions ====================

    /** Finds how many pixels a unit of the values can have, with a height of the texts for each layer. */
    private double findScale(double height, double gap, double[] lines) {
        double low = 0.0;
        double high = Double.POSITIVE_INFINITY;
        for (int[] row : layers) {
            high = Math.min(high, height / Arrays.stream(row).mapToDouble(slot -> size[slot]).sum());
        }
        for (int round = 0; round < SCALE_ROUNDS; round++) {
            double middle = (low + high) / 2.0;
            boolean fits = true;
            for (int i = 0; i < layers.length && fits; i++) {
                fits = extent(layers[i], middle, gap, lines[i]) <= height;
            }
            low = fits ? middle : low;
            high = fits ? high : middle;
        }
        return low;
    }

    /** The height that a layer takes. */
    private double extent(int[] row, double unit, double gap, double line) {
        double extent = half(row[0], unit, line) + half(row[row.length - 1], unit, line);
        for (int i = 1; i < row.length; i++) {
            extent += distance(row[i - 1], row[i], unit, gap, line);
        }
        return extent;
    }

    /** The heights of the texts, up to the full one, that hardly make the links narrower. */
    private double[] findLines(double height, double gap, double line) {
        double[] lines = new double[layers.length];
        double unit = findScale(height, gap, lines) * TEXT_SHARE;
        for (int i = 0; i < layers.length; i++) {
            double low = 0.0;
            double high = line;
            if (extent(layers[i], unit, gap, line) <= height) {
                low = line;
            }
            for (int round = 0; round < LINE_ROUNDS && low < line; round++) {
                double middle = (low + high) / 2.0;
                boolean fits = extent(layers[i], unit, gap, middle) <= height;
                low = fits ? middle : low;
                high = fits ? high : middle;
            }
            lines[i] = low;
        }
        return lines;
    }

    /** What is left of the gaps where there are so many that they would take too much of the height. */
    private double gapFactor(double height, double gap) {
        double most = 0.0;
        for (int[] row : layers) {
            double sum = 0.0;
            for (int i = 1; i < row.length; i++) {
                sum += gap * gapPart(row[i - 1], row[i]);
            }
            most = Math.max(most, sum);
        }
        return most > height * MAX_GAP_SHARE ? height * MAX_GAP_SHARE / most : 1.0;
    }

    private double gapPart(int upper, int lower) {
        boolean one = upper >= nodeCount;
        boolean other = lower >= nodeCount;
        return one && other ? LANES_GAP : one || other ? LANE_GAP : 1.0;
    }

    /** The least distance of the middles of two neighbors. */
    private double distance(int upper, int lower, double unit, double gap, double line) {
        return Math.max((size[upper] + size[lower]) * unit / 2.0 + gap * gapPart(upper, lower),
                (upper < nodeCount ? line / 2.0 : 0.0) + (lower < nodeCount ? line / 2.0 : 0.0));
    }

    /** The least distance of the middle of a node or lane from the edge. */
    private double half(int slot, double unit, double line) {
        return Math.max(size[slot] * unit / 2.0, slot < nodeCount ? line / 2.0 : 0.0);
    }

    /**
     * Finds the positions for a height.
     *
     * @param height the height, above 0
     * @param gap    the distance between two nodes; smaller where many nodes leave no room for it
     * @param line   the height that the text beside each node takes, 0 for none; where the links
     *               would get much narrower for it, texts may overlap
     */
    void place(double height, double gap, double line) {
        double ownGap = gap * gapFactor(height, gap);
        double[] lines = findLines(height, ownGap, line);
        scale = findScale(height, ownGap, lines);
        double[][] offsets = new double[layers.length][];
        for (int i = 0; i < layers.length; i++) {
            int[] row = layers[i];
            offsets[i] = new double[row.length];
            for (int j = 1; j < row.length; j++) {
                offsets[i][j] = offsets[i][j - 1] + distance(row[j - 1], row[j], scale, ownGap, lines[i]);
            }
            double start = (height - offsets[i][row.length - 1]) / 2.0;
            for (int j = 0; j < row.length; j++) {
                center[row[j]] = start + offsets[i][j];
            }
        }
        for (int round = 0; round < PLACE_ROUNDS; round++) {
            boolean forward = round % 2 == 0;
            boolean oneSided = round < ONE_SIDED_ROUNDS;
            for (int i = 0; i < layers.length; i++) {
                int at = forward ? i : layers.length - 1 - i;
                level(layers[at], offsets[at], height, lines[at], !oneSided || forward, !oneSided || !forward);
            }
        }
    }

    /**
     * Moves the nodes and lanes of a layer to where their links are most level, as far as their order
     * and distances allow: a least squares fit of an increasing row, by pooling those that are in each
     * other's way.
     */
    private void level(int[] row, double[] offsets, double height, double line, boolean left, boolean right) {
        int count = row.length;
        double[] value = new double[count];
        double[] weight = new double[count];
        int[] end = new int[count];
        int pools = 0;
        for (int i = 0; i < count; i++) {
            int slot = row[i];
            double pull = INERTIA * Math.max(size[slot], Double.MIN_NORMAL);
            double sum = pull * center[slot];
            if (left) {
                for (Segment segment : before.get(slot)) {
                    sum += segment.value * (center[segment.left] + (segment.leftOffset - segment.rightOffset) * scale);
                    pull += segment.value;
                }
            }
            if (right) {
                for (Segment segment : after.get(slot)) {
                    sum += segment.value * (center[segment.right] + (segment.rightOffset - segment.leftOffset) * scale);
                    pull += segment.value;
                }
            }
            value[pools] = sum / pull - offsets[i];
            weight[pools] = pull;
            end[pools] = i + 1;
            pools++;
            while (pools > 1 && value[pools - 2] >= value[pools - 1]) {
                double both = weight[pools - 2] + weight[pools - 1];
                value[pools - 2] = (value[pools - 2] * weight[pools - 2] + value[pools - 1] * weight[pools - 1]) / both;
                weight[pools - 2] = both;
                end[pools - 2] = end[pools - 1];
                pools--;
            }
        }
        double top = half(row[0], scale, line);
        double bottom = height - half(row[count - 1], scale, line) - offsets[count - 1];
        for (int pool = 0, i = 0; pool < pools; pool++) {
            double start = Math.max(top, Math.min(bottom, value[pool]));
            for (; i < end[pool]; i++) {
                center[row[i]] = start + offsets[i];
            }
        }
    }

    // ==================== Result ====================

    /** The number of layers. */
    int layerCount() {
        return layers.length;
    }

    /** The layer of a node. */
    int layer(int node) {
        return layer[node];
    }

    /** The nodes of a layer from top to bottom. */
    int[] nodes(int index) {
        return Arrays.stream(layers[index]).filter(slot -> slot < nodeCount).toArray();
    }

    /** The pixels per unit of the values, as of the last {@link #place}. */
    double scale() {
        return scale;
    }

    /** The middle of a node. */
    double center(int node) {
        return center[node];
    }

    /** The height of a node. */
    double height(int node) {
        return size[node] * scale;
    }

    /**
     * Returns where the middle of a link is in each layer: where it leaves its source, in its lanes,
     * and where it arrives at its target.
     *
     * @param link the link
     * @return the positions from layer to layer
     */
    double[] course(int link) {
        Segment[] segments = courses[link];
        double[] course = new double[segments.length + 1];
        course[0] = center[segments[0].left] + segments[0].leftOffset * scale;
        for (int i = 0; i < segments.length; i++) {
            course[i + 1] = center[segments[i].right] + segments[i].rightOffset * scale;
        }
        return course;
    }
}
