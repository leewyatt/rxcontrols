package io.github.leewyatt.rxcontrols.samples.demo.spatial;

import javafx.scene.image.Image;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

import java.net.URL;
import java.util.HashMap;
import java.util.Map;

/**
 * The pictures of {@link RpgWorldDemo}, by the name of their files. Each is loaded once, when it
 * is first asked for.
 */
final class WorldImages {

    /**
     * The files have 16 pixels for a block, which is three times as large on the screen. They are
     * enlarged once more for screens with two pixels per unit, because JavaFX would blur them.
     */
    private static final int ENLARGEMENT = 6;

    private final Map<String, Image> images = new HashMap<>();

    Image get(String name) {
        return images.computeIfAbsent(name, WorldImages::load);
    }

    private static Image load(String name) {
        URL file = WorldImages.class.getResource("world/tiles/" + name + ".png");
        if (file == null) {
            throw new IllegalArgumentException("There is no picture " + name);
        }
        Image image = new Image(file.toExternalForm());
        if (image.isError()) {
            throw new IllegalStateException("Cannot read the picture " + name, image.getException());
        }
        return enlarge(image);
    }

    private static Image enlarge(Image image) {
        int width = (int) image.getWidth() * ENLARGEMENT;
        int height = (int) image.getHeight() * ENLARGEMENT;
        PixelReader pixels = image.getPixelReader();
        WritableImage large = new WritableImage(width, height);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                large.getPixelWriter().setArgb(x, y, pixels.getArgb(x / ENLARGEMENT, y / ENLARGEMENT));
            }
        }
        return large;
    }

    /** The average color of a picture, without its transparent parts. */
    Color getAverageColor(String name) {
        Image image = get(name);
        double red = 0;
        double green = 0;
        double blue = 0;
        double weight = 0;
        // One pixel of each enlarged one is enough.
        for (int y = 0; y < image.getHeight(); y += ENLARGEMENT) {
            for (int x = 0; x < image.getWidth(); x += ENLARGEMENT) {
                Color color = image.getPixelReader().getColor(x, y);
                red += color.getRed() * color.getOpacity();
                green += color.getGreen() * color.getOpacity();
                blue += color.getBlue() * color.getOpacity();
                weight += color.getOpacity();
            }
        }
        return Color.color(red / weight, green / weight, blue / weight);
    }
}
