package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.chart.RXSankeyChart.NodeAlignment;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the layers, the order and the positions that {@link SankeyLayout} finds. */
public class SankeyLayoutTest {

    private static final double EPSILON = 1e-6;

    private static SankeyLayout layout(int nodes, NodeAlignment alignment, double[]... links) {
        return layout(null, nodes, alignment, links);
    }

    private static SankeyLayout layout(SankeyLayout former, int nodes, NodeAlignment alignment, double[]... links) {
        return new SankeyLayout(nodes, ends(links, 0), ends(links, 1),
                Arrays.stream(links).mapToDouble(link -> link[2]).toArray(), alignment, former,
                IntStream.range(0, nodes).toArray());
    }

    private static SankeyLayout layout(int nodes, double[]... links) {
        return layout(nodes, NodeAlignment.JUSTIFY, links);
    }

    private static int[] ends(double[][] links, int end) {
        return Arrays.stream(links).mapToInt(link -> (int) link[end]).toArray();
    }

    private static double[] link(int source, int target, double value) {
        return new double[] {source, target, value};
    }

    private static int[] layers(SankeyLayout layout, int nodes) {
        return IntStream.range(0, nodes).map(layout::layer).toArray();
    }

    // ==================== Layers ====================

    @Test
    public void theLongestWayDecidesTheLayer() {
        // 0 to 1 to 2 to 3, with a short cut, a second start 4 before the end, and an early end 5.
        double[][] links = {link(0, 1, 1), link(1, 2, 1), link(2, 3, 1), link(0, 3, 1), link(4, 3, 1), link(1, 5, 1)};
        assertArrayEquals(new int[] {0, 1, 2, 3, 0, 3}, layers(layout(6, links), 6));
        assertArrayEquals(new int[] {0, 1, 2, 3, 0, 2}, layers(layout(6, NodeAlignment.START, links), 6));
        assertArrayEquals(new int[] {0, 1, 2, 3, 2, 3}, layers(layout(6, NodeAlignment.END, links), 6));
    }

    @Test
    public void theFirstLinksCountWhenOneClosesALoop() {
        assertArrayEquals(new boolean[] {false, false, true, true, false},
                SankeyLayout.closing(4, new int[] {0, 1, 2, 3, 2}, new int[] {1, 2, 0, 3, 3}));
        assertArrayEquals(new boolean[] {false, false, false},
                SankeyLayout.closing(3, new int[] {2, 1, 2}, new int[] {1, 0, 0}));
    }

    // ==================== Order ====================

    @Test
    public void linksDoNotCrossWhereTheyDoNotHaveTo() {
        // In the order of the data, every link would cross another one.
        SankeyLayout layout = layout(8, link(0, 7, 1), link(1, 6, 2), link(2, 5, 3), link(3, 4, 4));
        assertEquals(0.0, layout.crossings());
        // A tree and a link that passes two layers.
        layout = layout(8, link(0, 1, 5), link(0, 2, 5), link(0, 7, 3), link(1, 3, 2), link(2, 4, 5), link(1, 5, 3),
                link(3, 6, 2), link(5, 7, 3));
        assertEquals(0.0, layout.crossings());
    }

    @Test
    public void theNarrowLinksCross() {
        // Between two pairs of nodes, one pair of links has to cross the other.
        SankeyLayout layout = layout(4, link(0, 2, 1), link(0, 3, 9), link(1, 2, 9), link(1, 3, 1));
        assertEquals(1.0, layout.crossings());
    }

    /** Live values must not make the nodes change places back and forth. */
    @Test
    public void theOrderStaysWhileItIsAboutAsGood() {
        SankeyLayout first = crossed(null, 10, 9);
        SankeyLayout next = crossed(first, 9, 10);
        assertArrayEquals(first.nodes(1), next.nodes(1));
        assertEquals(100.0, next.crossings());
        assertEquals(81.0, crossed(null, 9, 10).crossings());
        assertEquals(1.0, crossed(first, 1, 9).crossings(), "much better the other way round");
    }

    /** A value may fall to 0 for a while, which leaves the link out of the layout. */
    @Test
    public void nodesKeepTheirPlacesWhenALinkLeaves() {
        int pairs = 0;
        int swapped = 0;
        for (int seed = 0; seed < 200; seed++) {
            Random random = new Random(seed);
            // Five columns of three nodes.
            double[][] links = IntStream.range(0, 20).mapToObj(i -> {
                int column = i % 4;
                return link(column * 3 + random.nextInt(3), column * 3 + 3 + random.nextInt(3),
                        2 + random.nextInt(40));
            }).toArray(double[][]::new);
            int[] names = names(links);
            SankeyLayout former = layout(names.length, renamed(links, names));
            double[][] fewer = Arrays.copyOf(links, links.length - 1);
            int[] left = names(fewer);
            int[] formerly = Arrays.stream(left).map(name -> Arrays.binarySearch(names, name)).toArray();
            double[][] next = renamed(fewer, left);
            SankeyLayout layout = new SankeyLayout(left.length, ends(next, 0), ends(next, 1),
                    Arrays.stream(next).mapToDouble(link -> link[2]).toArray(), NodeAlignment.JUSTIFY, former, formerly);
            for (int i = 0; i < left.length; i++) {
                for (int j = 0; j < i; j++) {
                    if (layout.layer(i) == layout.layer(j) && former.layer(formerly[i]) == former.layer(formerly[j])) {
                        pairs++;
                        swapped += isAbove(layout, i, j) == isAbove(former, formerly[i], formerly[j]) ? 0 : 1;
                    }
                }
            }
        }
        assertTrue(swapped < pairs * 0.05, swapped + " of " + pairs);
    }

    private static int[] names(double[][] links) {
        return Arrays.stream(links).flatMapToInt(link -> IntStream.of((int) link[0], (int) link[1])).distinct().sorted()
                .toArray();
    }

    /** The links with the positions of the names instead of the names. */
    private static double[][] renamed(double[][] links, int[] names) {
        return Arrays.stream(links).map(link -> link(Arrays.binarySearch(names, (int) link[0]),
                Arrays.binarySearch(names, (int) link[1]), link[2])).toArray(double[][]::new);
    }

    private static boolean isAbove(SankeyLayout layout, int node, int other) {
        List<Integer> row = Arrays.stream(layout.nodes(layout.layer(node))).boxed().toList();
        return row.indexOf(node) < row.indexOf(other);
    }

    private static SankeyLayout crossed(SankeyLayout former, double straight, double across) {
        return layout(former, 4, NodeAlignment.JUSTIFY, link(0, 2, straight), link(1, 3, straight), link(0, 3, across),
                link(1, 2, across));
    }

    // ==================== Positions ====================

    @Test
    public void linksThatCanBeLevelAreLevel() {
        SankeyLayout layout = layout(4, link(0, 1, 6), link(1, 2, 4), link(1, 3, 2));
        layout.place(200.0, 10.0, 0.0);
        double[] first = layout.course(0);
        assertEquals(first[0], first[1], 0.5);
        // The two ends spread by the gap between them, the wide one less.
        double wide = Math.abs(layout.course(1)[1] - layout.course(1)[0]);
        double narrow = Math.abs(layout.course(2)[1] - layout.course(2)[0]);
        assertEquals(10.0, wide + narrow, 0.1);
        assertTrue(wide < narrow, wide + " " + narrow);
    }

    @Test
    public void nodesAndLanesKeepTheirDistance() {
        for (int seed = 0; seed < 200; seed++) {
            Random random = new Random(seed);
            int nodes = 4 + random.nextInt(24);
            double[][] links = randomLinks(random, nodes);
            int[] names = Arrays.stream(links).flatMapToInt(link -> IntStream.of((int) link[0], (int) link[1]))
                    .distinct().sorted().toArray();
            for (double[] link : links) {
                link[0] = Arrays.binarySearch(names, (int) link[0]);
                link[1] = Arrays.binarySearch(names, (int) link[1]);
            }
            NodeAlignment alignment = NodeAlignment.values()[seed % 3];
            SankeyLayout layout = layout(names.length, alignment, links);
            double height = 100.0 + random.nextInt(500);
            layout.place(height, 12.0, seed % 2 == 0 ? 0.0 : 24.0);
            check(layout, links, height, "seed " + seed);
        }
    }

    private static double[][] randomLinks(Random random, int nodes) {
        // Links to a node with a higher number form no loop.
        return IntStream.range(0, nodes * 2).mapToObj(i -> {
            int source = random.nextInt(nodes - 1);
            int target = source + 1 + random.nextInt(nodes - source - 1);
            return link(source, target, Math.pow(random.nextDouble(), 3.0) * 100.0 + 0.01);
        }).toArray(double[][]::new);
    }

    private static void check(SankeyLayout layout, double[][] links, double height, String message) {
        assertTrue(layout.scale() > 0.0, message);
        // The ends of the links fill the boxes from the top, without a gap.
        int nodes = IntStream.range(0, layout.layerCount()).map(layer -> layout.nodes(layer).length).sum();
        double[] in = new double[nodes];
        double[] out = new double[nodes];
        double[] arrive = new double[nodes];
        double[] leave = new double[nodes];
        for (int i = 0; i < links.length; i++) {
            double[] link = links[i];
            double[] course = layout.course(i);
            assertEquals(layout.layer((int) link[1]) - layout.layer((int) link[0]) + 1, course.length, message);
            double half = link[2] * layout.scale() / 2.0;
            for (double at : course) {
                assertTrue(at - half >= -EPSILON && at + half <= height + EPSILON, message);
            }
            out[(int) link[0]] += link[2];
            in[(int) link[1]] += link[2];
            leave[(int) link[0]] += link[2] * course[0];
            arrive[(int) link[1]] += link[2] * course[course.length - 1];
        }
        for (int layer = 0; layer < layout.layerCount(); layer++) {
            double bottom = 0.0;
            for (int node : layout.nodes(layer)) {
                double top = layout.center(node) - layout.height(node) / 2.0;
                assertTrue(top >= bottom - EPSILON, message);
                bottom = top + layout.height(node);
                assertEquals(Math.max(in[node], out[node]) * layout.scale(), layout.height(node), EPSILON, message);
                for (double[] side : new double[][] {{in[node], arrive[node]}, {out[node], leave[node]}}) {
                    if (side[0] > 0.0) {
                        assertEquals(top + side[0] * layout.scale() / 2.0, side[1] / side[0], EPSILON, message);
                    }
                }
            }
            assertTrue(bottom <= height + EPSILON, message);
        }
        // Nothing runs through a box: the links that pass a layer are lanes between its nodes.
        for (int i = 0; i < links.length; i++) {
            double[] course = layout.course(i);
            int first = layout.layer((int) links[i][0]);
            double half = links[i][2] * layout.scale() / 2.0;
            for (int step = 1; step < course.length - 1; step++) {
                for (int node : layout.nodes(first + step)) {
                    double distance = Math.abs(course[step] - layout.center(node));
                    assertTrue(distance >= half + layout.height(node) / 2.0 - EPSILON, message);
                }
            }
        }
    }

    @Test
    public void theSameFlowGetsTheSamePicture() {
        double[][] links = randomLinks(new Random(5), 20);
        SankeyLayout one = layout(20, links);
        SankeyLayout other = layout(20, links);
        // The order does not depend on the height.
        one.place(900.0, 12.0, 20.0);
        one.place(300.0, 12.0, 20.0);
        other.place(300.0, 12.0, 20.0);
        for (int i = 0; i < links.length; i++) {
            assertArrayEquals(one.course(i), other.course(i), 0.0);
        }
    }

    @Test
    public void textsTakeRoomOnlyWhereItCostsLittle() {
        // Two wide boxes and six flat ones at the end.
        double[][] links = {link(0, 2, 100), link(1, 2, 100), link(2, 3, 190), link(2, 4, 2), link(2, 5, 2),
                link(2, 6, 2), link(2, 7, 2), link(2, 8, 2)};
        SankeyLayout layout = layout(9, links);
        layout.place(400.0, 4.0, 0.0);
        double full = layout.scale();
        layout.place(400.0, 4.0, 16.0);
        int[] last = layout.nodes(2);
        for (int i = 1; i < last.length; i++) {
            assertTrue(layout.center(last[i]) - layout.center(last[i - 1]) >= 16.0 - EPSILON);
        }
        layout.place(400.0, 4.0, 60.0);
        assertTrue(layout.scale() >= full * 0.85 - EPSILON, layout.scale() + " of " + full);
    }
}
