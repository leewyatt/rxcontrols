package io.github.leewyatt.rxcontrols.internal.spatial;

import javafx.geometry.Rectangle2D;
import org.junit.jupiter.api.Test;

import java.util.Random;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Tests which rectangles overlap an area and which count toward the common bounds. */
class SpatialGeometryTest {

    private static SpatialGeometry of(Rectangle2D... bounds) {
        SpatialGeometry geometry = new SpatialGeometry();
        geometry.reset(bounds.length);
        for (int i = 0; i < bounds.length; i++) {
            geometry.set(i, bounds[i]);
        }
        return geometry;
    }

    @Test
    void touchingEdgesDoNotOverlap() {
        SpatialGeometry geometry = of(
                new Rectangle2D(-10, 0, 10, 10), new Rectangle2D(100, 0, 10, 10),
                new Rectangle2D(0, -10, 10, 10), new Rectangle2D(0, 100, 10, 10),
                new Rectangle2D(-9.5, -9.5, 10, 10), new Rectangle2D(99.5, 99.5, 10, 10));
        assertArrayEquals(new int[] {4, 5}, geometry.find(0, 0, 100, 100));
    }

    @Test
    void anItemAroundTheAreaIsFound() {
        SpatialGeometry geometry = of(new Rectangle2D(-1000, -1000, 5000, 5000), new Rectangle2D(-1000, 40, 5000, 1));
        assertArrayEquals(new int[] {0, 1}, geometry.find(0, 0, 100, 100));
    }

    @Test
    void emptyRectanglesHaveNoPosition() {
        SpatialGeometry geometry = of(new Rectangle2D(10, 10, 0, 20), new Rectangle2D(10, 10, 20, 0),
                Rectangle2D.EMPTY);
        assertArrayEquals(new int[0], geometry.find(-100, -100, 100, 100));
        assertFalse(geometry.isPlaced(0));
        assertFalse(geometry.isPlaced(1));
        assertNull(geometry.union());
        geometry.set(0, new Rectangle2D(500, 500, 10, 10));
        assertEquals(new Rectangle2D(500, 500, 10, 10), geometry.union());
    }

    @Test
    void unusableRectanglesHaveNoPosition() {
        SpatialGeometry geometry = of(null, new Rectangle2D(Double.NaN, 0, 10, 10),
                new Rectangle2D(0, Double.NEGATIVE_INFINITY, 10, 10), new Rectangle2D(0, 0, Double.POSITIVE_INFINITY, 10),
                new Rectangle2D(Double.MAX_VALUE, 0, Double.MAX_VALUE, 10), new Rectangle2D(20, 30, 10, 10));
        for (int i = 0; i < 5; i++) {
            assertFalse(geometry.isPlaced(i), "item " + i);
        }
        assertArrayEquals(new int[] {5}, geometry.find(-1e300, -1e300, 1e300, 1e300));
        assertEquals(new Rectangle2D(20, 30, 10, 10), geometry.union());
        assertFalse(geometry.isPlaced(-1));
        assertFalse(geometry.isPlaced(6));
    }

    @Test
    void unionFollowsTheRectangles() {
        SpatialGeometry geometry = of(new Rectangle2D(-50, 10, 20, 20), new Rectangle2D(100, -40, 10, 10));
        assertEquals(new Rectangle2D(-50, -40, 160, 70), geometry.union());
        geometry.set(1, new Rectangle2D(0, 0, 5, 5));
        assertEquals(new Rectangle2D(-50, 0, 55, 30), geometry.union());
        geometry.reset(1);
        assertNull(geometry.union());
        assertNull(new SpatialGeometry().union());
    }

    @Test
    void findMatchesACheckOfEveryRectangle() {
        Random random = new Random(7);
        Rectangle2D[] bounds = new Rectangle2D[3000];
        for (int i = 0; i < bounds.length; i++) {
            bounds[i] = new Rectangle2D(random.nextInt(4000) - 2000, random.nextInt(4000) - 2000,
                    random.nextInt(300), random.nextInt(300));
        }
        SpatialGeometry geometry = of(bounds);
        for (int i = 0; i < 50; i++) {
            Rectangle2D area = new Rectangle2D(random.nextInt(4000) - 2000, random.nextInt(4000) - 2000,
                    1 + random.nextInt(900), 1 + random.nextInt(900));
            int[] expected = IntStream.range(0, bounds.length)
                    .filter(k -> bounds[k].getWidth() > 0 && bounds[k].getHeight() > 0)
                    .filter(k -> Math.min(bounds[k].getMaxX(), area.getMaxX()) > Math.max(bounds[k].getMinX(), area.getMinX())
                            && Math.min(bounds[k].getMaxY(), area.getMaxY()) > Math.max(bounds[k].getMinY(), area.getMinY()))
                    .toArray();
            assertArrayEquals(expected, geometry.find(area.getMinX(), area.getMinY(), area.getMaxX(), area.getMaxY()));
        }
    }
}
