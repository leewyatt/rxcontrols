package io.github.leewyatt.rxcontrols.samples.demo.spatial;

import io.github.leewyatt.rxcontrols.RXSpatialCell;
import io.github.leewyatt.rxcontrols.RXSpatialView;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.ContentDisplay;
import javafx.scene.image.ImageView;
import javafx.scene.paint.Color;
import javafx.util.Callback;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Creates the cells of {@link RpgWorldDemo} and keeps track of those that show an item. Any cell
 * can show any kind of item: it makes the nodes for a kind when it first needs them and uses them
 * again later.
 */
final class WorldCellFactory implements Callback<RXSpatialView<WorldItem>, RXSpatialCell<WorldItem>> {

    private static final double GROUND_SIZE = WorldMap.GROUND_BLOCKS * WorldMap.BLOCK_SIZE;
    private static final double SEE_THROUGH_OPACITY = 0.45;

    private final WorldMap map;
    private final WorldImages images;
    private final Consumer<WorldItem> clickHandler;
    private final Set<WorldCell> usedCells = new HashSet<>();
    /**
     * Canvases need a lot of memory. A cell gives its canvas back when it shows something else, so
     * there are only as many as there were pieces of the ground at the same time.
     */
    private final Deque<Canvas> spareGrounds = new ArrayDeque<>();
    private int createdCells;
    private int waterPhase;
    private boolean outlined;

    /**
     * Creates the factory.
     *
     * @param clickHandler is given the clicked signs, chests and villagers
     */
    WorldCellFactory(WorldMap map, WorldImages images, Consumer<WorldItem> clickHandler) {
        this.map = map;
        this.images = images;
        this.clickHandler = clickHandler;
    }

    @Override
    public RXSpatialCell<WorldItem> call(RXSpatialView<WorldItem> view) {
        createdCells++;
        return new WorldCell();
    }

    int getCreatedCells() {
        return createdCells;
    }

    /** Returns the items that have a cell now, in the order of drawing. */
    Collection<WorldItem> getShownItems() {
        return usedCells.stream().sorted(Comparator.comparingInt(WorldCell::getIndex))
                .map(WorldCell::getItem).toList();
    }

    int getUsedCells() {
        return usedCells.size();
    }

    /** Draws the next picture of the water. Water without a cell costs nothing. */
    void moveWater() {
        waterPhase++;
        for (WorldCell cell : usedCells) {
            if (cell.animated) {
                cell.drawGround(true);
            }
        }
    }

    /** Lets the hero shine through the treetops and roofs above. */
    void reveal(WorldItem hero) {
        for (WorldCell cell : usedCells) {
            cell.reveal(hero);
        }
    }

    /** Sets whether each piece of the ground has a frame. */
    void setOutlined(boolean value) {
        outlined = value;
        for (WorldCell cell : usedCells) {
            if (cell.ground != null) {
                cell.drawGround(false);
            }
        }
    }

    // ==================== Cell ====================

    private final class WorldCell extends RXSpatialCell<WorldItem> {

        private final ImageView picture = new ImageView();
        private SpeechBubble bubble;
        private Canvas ground;
        /** Whether the ground has water in it. */
        private boolean animated;

        private WorldCell() {
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            picture.setSmooth(false);
            setOnMouseClicked(event -> clickHandler.accept(getItem()));
        }

        @Override
        protected void updateItem(WorldItem item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                usedCells.remove(this);
                setGraphic(null);
                returnGround();
                return;
            }
            usedCells.add(this);
            // The rest lets the mouse through to what is below.
            setMouseTransparent(!item.isUsable());
            switch (item.getKind()) {
                case GROUND -> showGround();
                case SPEECH -> showBubble(item.getText());
                default -> showPicture(item);
            }
        }

        private void showPicture(WorldItem item) {
            picture.setImage(images.get(item.getPicture()));
            picture.setFitWidth(item.getBounds().getWidth());
            picture.setFitHeight(item.getBounds().getHeight());
            picture.setOpacity(1);
            setGraphic(picture);
            returnGround();
        }

        private void showBubble(String text) {
            if (bubble == null) {
                bubble = new SpeechBubble();
            }
            bubble.setMessage(text);
            setGraphic(bubble);
            returnGround();
        }

        private void showGround() {
            if (ground == null) {
                ground = spareGrounds.isEmpty() ? new Canvas(GROUND_SIZE, GROUND_SIZE) : spareGrounds.pop();
                ground.getGraphicsContext2D().setImageSmoothing(false);
            }
            drawGround(false);
            setGraphic(ground);
        }

        private void returnGround() {
            if (ground != null) {
                spareGrounds.push(ground);
                ground = null;
                animated = false;
            }
        }

        private void drawGround(boolean onlyWater) {
            GraphicsContext gc = ground.getGraphicsContext2D();
            if (!onlyWater) {
                gc.clearRect(0, 0, GROUND_SIZE, GROUND_SIZE);
            }
            animated = map.draw(gc, getItem(), waterPhase, onlyWater);
            if (outlined) {
                gc.setStroke(Color.web("#ffffffbf"));
                gc.setLineWidth(2);
                gc.strokeRect(1, 1, getItem().getBounds().getWidth() - 2, getItem().getBounds().getHeight() - 2);
            }
        }

        private void reveal(WorldItem hero) {
            WorldItem item = getItem();
            if (item.getKind() == WorldItem.Kind.TREETOP || item.getKind() == WorldItem.Kind.ROOF) {
                boolean above = item.getBounds().contains(hero.getCenterX(), hero.getCenterY());
                picture.setOpacity(above ? SEE_THROUGH_OPACITY : 1);
            }
        }
    }
}
