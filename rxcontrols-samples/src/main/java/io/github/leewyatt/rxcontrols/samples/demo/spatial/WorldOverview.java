package io.github.leewyatt.rxcontrols.samples.demo.spatial;

import javafx.geometry.Rectangle2D;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;

import java.util.function.BiConsumer;

/**
 * The small map in the corner of {@link RpgWorldDemo}: the whole world, a frame around the visible
 * part and a dot for the hero. A press on it says which block it was on.
 */
final class WorldOverview extends StackPane {

    private static final double SIZE = 210.0;

    private final Rectangle frame = new Rectangle();
    private final Circle hero = new Circle(3.5);
    private final double scale;

    /**
     * Creates the map.
     *
     * @param overview     a picture of the world with one pixel for each block
     * @param pressHandler is given the column and the row of a pressed block
     */
    WorldOverview(Image overview, BiConsumer<Integer, Integer> pressHandler) {
        getStyleClass().add("world-panel");
        setMaxSize(USE_PREF_SIZE, USE_PREF_SIZE);
        double pixel = SIZE / Math.max(overview.getWidth(), overview.getHeight());
        scale = pixel / WorldMap.BLOCK_SIZE;
        ImageView picture = new ImageView(overview);
        picture.setFitWidth(overview.getWidth() * pixel);
        picture.setFitHeight(overview.getHeight() * pixel);
        frame.getStyleClass().add("visible-area");
        hero.getStyleClass().add("hero");
        // They move all the time and never change the size of the map.
        frame.setManaged(false);
        hero.setManaged(false);
        Pane content = new Pane(picture, frame, hero);
        content.setOnMousePressed((MouseEvent event) ->
                pressHandler.accept((int) (event.getX() / pixel), (int) (event.getY() / pixel)));
        getChildren().add(content);
    }

    void showVisibleArea(Rectangle2D area) {
        frame.setX(area.getMinX() * scale);
        frame.setY(area.getMinY() * scale);
        frame.setWidth(area.getWidth() * scale);
        frame.setHeight(area.getHeight() * scale);
    }

    void showHero(WorldItem item) {
        hero.setCenterX(item.getCenterX() * scale);
        hero.setCenterY(item.getCenterY() * scale);
    }
}
