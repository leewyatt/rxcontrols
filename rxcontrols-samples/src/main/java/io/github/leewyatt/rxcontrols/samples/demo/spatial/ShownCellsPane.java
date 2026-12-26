package io.github.leewyatt.rxcontrols.samples.demo.spatial;

import javafx.geometry.Rectangle2D;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.util.Collection;

/**
 * Shows in {@link RpgWorldDemo} which parts of the world have a cell right now: the items
 * themselves on a small scale, around a frame for the window. While the hero walks, items appear
 * ahead, before they come into view, and disappear behind.
 */
final class ShownCellsPane extends VBox {

    private static final double WIDTH = 320.0;
    /** How much of the world around the visible part is shown. Ground reaches out of it the most. */
    private static final double SURROUNDINGS = 200.0 + WorldMap.GROUND_BLOCKS * WorldMap.BLOCK_SIZE;
    private static final Color EMPTY = Color.web("#0c0d11");
    private static final Color HOUSE = Color.web("#b5593c");
    private static final Color TREETOP = Color.web("#2c5e28");
    private static final Color VILLAGER = Color.web("#ffd54a");
    private static final Color HERO = Color.web("#ff4d3d");
    private static final Color OTHER = Color.web("#fffdf5");

    private final Image overview;
    private final Label caption = new Label("The part of the world that has cells");
    private final Canvas canvas = new Canvas(WIDTH, 0);

    /**
     * Creates the pane.
     *
     * @param overview a picture of the world with one pixel for each block
     */
    ShownCellsPane(Image overview) {
        this.overview = overview;
        getStyleClass().add("world-panel");
        setSpacing(6);
        setMaxSize(USE_PREF_SIZE, USE_PREF_SIZE);
        setMouseTransparent(true);
        canvas.getGraphicsContext2D().setImageSmoothing(false);
        getChildren().addAll(caption, canvas);
    }

    /**
     * Draws the items that have a cell.
     *
     * @param items   the items in the order of drawing
     * @param visible the visible part of the world
     */
    void show(Collection<WorldItem> items, Rectangle2D visible) {
        double left = visible.getMinX() - SURROUNDINGS;
        double top = visible.getMinY() - SURROUNDINGS;
        double scale = WIDTH / (visible.getWidth() + 2 * SURROUNDINGS);
        canvas.setHeight(Math.rint((visible.getHeight() + 2 * SURROUNDINGS) * scale));
        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.setFill(EMPTY);
        gc.fillRect(0, 0, canvas.getWidth(), canvas.getHeight());
        for (WorldItem item : items) {
            Rectangle2D bounds = item.getBounds();
            draw(gc, item, (bounds.getMinX() - left) * scale, (bounds.getMinY() - top) * scale,
                    bounds.getWidth() * scale, bounds.getHeight() * scale);
        }
        gc.setStroke(Color.WHITE);
        gc.setLineWidth(1.5);
        gc.strokeRect(SURROUNDINGS * scale, SURROUNDINGS * scale, visible.getWidth() * scale,
                visible.getHeight() * scale);
    }

    private void draw(GraphicsContext gc, WorldItem item, double x, double y, double width, double height) {
        switch (item.getKind()) {
            case GROUND -> {
                Rectangle2D ground = item.getBounds();
                gc.drawImage(overview, ground.getMinX() / WorldMap.BLOCK_SIZE, ground.getMinY() / WorldMap.BLOCK_SIZE,
                        ground.getWidth() / WorldMap.BLOCK_SIZE, ground.getHeight() / WorldMap.BLOCK_SIZE,
                        x, y, width, height);
            }
            case TREETOP -> fillDot(gc, TREETOP, x, y, width, height);
            case VILLAGER -> fillDot(gc, VILLAGER, x, y, width, height);
            case HERO -> fillDot(gc, HERO, x, y, width, height);
            case WALL, ROOF -> fillBox(gc, HOUSE, x, y, width, height);
            default -> fillBox(gc, OTHER, x, y, width, height);
        }
    }

    private static void fillDot(GraphicsContext gc, Color color, double x, double y, double width, double height) {
        gc.setFill(color);
        gc.fillOval(x, y, width, height);
    }

    private static void fillBox(GraphicsContext gc, Color color, double x, double y, double width, double height) {
        gc.setFill(color);
        gc.fillRect(x, y, width, height);
    }
}
