package io.github.leewyatt.rxcontrols.internal.chart;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests that {@link Squarify} fills the rectangle with tiles of the right areas. */
public class SquarifyTest {

    /** The example of the paper that describes the algorithm. */
    @Test
    public void matchesThePublishedExample() {
        double[][] tiles = Squarify.tiles(new double[] {6, 6, 4, 3, 2, 2, 1}, 6.0, 4.0);
        assertArrayEquals(new double[] {0.0, 0.0, 3.0, 2.0}, tiles[0], 1e-9);
        assertArrayEquals(new double[] {0.0, 2.0, 3.0, 2.0}, tiles[1], 1e-9);
        assertArrayEquals(new double[] {3.0, 0.0, 12.0 / 7.0, 7.0 / 3.0}, tiles[2], 1e-9);
    }

    @Test
    public void tilesCoverTheRectangleWithoutOverlap() {
        Random random = new Random(3);
        double[] values = random.doubles(40, 0.1, 100.0).toArray();
        double sum = 0.0;
        for (double value : values) {
            sum += value;
        }
        double[][] tiles = Squarify.tiles(values, 300.0, 200.0);
        for (int i = 0; i < tiles.length; i++) {
            assertEquals(values[i] / sum * 60_000.0, tiles[i][2] * tiles[i][3], 1e-6);
            assertTrue(tiles[i][0] >= -1e-9 && tiles[i][0] + tiles[i][2] <= 300.0 + 1e-6);
            assertTrue(tiles[i][1] >= -1e-9 && tiles[i][1] + tiles[i][3] <= 200.0 + 1e-6);
            for (int j = 0; j < i; j++) {
                assertTrue(tiles[i][0] + tiles[i][2] <= tiles[j][0] + 1e-6 || tiles[j][0] + tiles[j][2] <= tiles[i][0]
                        + 1e-6
                        || tiles[i][1] + tiles[i][3] <= tiles[j][1] + 1e-6
                        || tiles[j][1] + tiles[j][3] <= tiles[i][1] + 1e-6, i + " and " + j + " overlap");
            }
        }
    }

    @Test
    public void nothingToShowGivesEmptyTiles() {
        assertArrayEquals(new double[4], Squarify.tiles(new double[] {0.0, 5.0}, 10.0, 10.0)[0]);
        assertArrayEquals(new double[4], Squarify.tiles(new double[] {0.0}, 10.0, 10.0)[0]);
        assertArrayEquals(new double[4], Squarify.tiles(new double[] {5.0}, 0.0, 10.0)[0]);
    }
}
