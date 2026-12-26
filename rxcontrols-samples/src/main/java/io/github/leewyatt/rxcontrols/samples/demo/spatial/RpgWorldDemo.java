package io.github.leewyatt.rxcontrols.samples.demo.spatial;

import io.github.leewyatt.rxcontrols.RXSpatialView;
import javafx.animation.Animation;
import javafx.animation.AnimationTimer;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.util.EnumSet;
import java.util.Set;

/**
 * A small role-playing world to walk through, on an {@link RXSpatialView}. The world has 262,144
 * blocks and more than 20,000 items; only those near the hero have a cell, and the status line and
 * the V key show which.
 *
 * <p>The items have quite different sizes and overlap: pieces of the ground, houses, treetops,
 * villagers who walk around, a speech bubble. {@link World} changes them and calls
 * {@link RXSpatialView#refresh(Object) refresh} for each changed one, also for a villager out of
 * sight, who can so walk into view. {@link Camera} follows the hero with
 * {@link RXSpatialView#centerOn centerOn}, and the map in the corner listens to
 * {@link RXSpatialView#visibleBoundsProperty() visibleBounds}.
 *
 * <p>This shows what the control can do with a large plane that changes in every frame. It is not
 * meant as a game engine: the view does not zoom, and a world that only consists of equal tiles is
 * easier to draw on one canvas.
 */
public class RpgWorldDemo extends Application {

    private static final Duration WATER_PERIOD = Duration.millis(550);
    private static final long STATUS_PERIOD_NANOS = 500_000_000L;
    /** After a longer break, for example while the window was moved, nobody jumps ahead. */
    private static final double LONGEST_FRAME_SECONDS = 0.05;
    private static final double PANEL_MARGIN = 12.0;

    private static final Set<KeyCode> WALKING_KEYS = EnumSet.of(KeyCode.UP, KeyCode.DOWN, KeyCode.LEFT,
            KeyCode.RIGHT, KeyCode.W, KeyCode.A, KeyCode.S, KeyCode.D, KeyCode.SHIFT);

    private final RXSpatialView<WorldItem> view = new RXSpatialView<>();
    private final Label status = new Label();
    private final Set<KeyCode> pressedKeys = EnumSet.noneOf(KeyCode.class);

    private WorldMap map;
    private World world;
    private WorldCellFactory cells;
    private Camera camera;
    private WorldOverview overview;
    private ShownCellsPane shownCells;

    private long lastFrame;
    private long lastStatus;
    private int frames;
    private double slowestFrame;

    @Override
    public void start(Stage stage) {
        WorldImages images = new WorldImages();
        map = new WorldMap(images);
        world = new World(map, view::refresh);
        cells = new WorldCellFactory(map, images, world::useClicked);
        Image worldPicture = map.createOverview();
        overview = new WorldOverview(worldPicture, this::travel);
        shownCells = new ShownCellsPane(worldPicture);
        createView();
        camera = new Camera(view, world.getHero());

        Label help = new Label("""
                Arrow keys or W A S D to walk, Shift to run
                Space to talk, read and open chests, or click
                Drag to look around, click the map to travel
                V to see which parts of the world have cells""");
        status.getStyleClass().add("world-panel");
        status.setMouseTransparent(true);
        status.visibleProperty().bind(status.textProperty().isNotEmpty());
        help.getStyleClass().add("world-panel");
        help.setMouseTransparent(true);
        shownCells.setVisible(false);

        StackPane root = new StackPane(view);
        root.getStyleClass().add("rpg-world");
        addPanel(root, status, Pos.TOP_LEFT);
        addPanel(root, shownCells, Pos.TOP_RIGHT);
        addPanel(root, help, Pos.BOTTOM_LEFT);
        addPanel(root, overview, Pos.BOTTOM_RIGHT);

        Scene scene = new Scene(root, 1200.0, 800.0);
        scene.getStylesheets().add(getClass().getResource("rpg-world-demo.css").toExternalForm());
        // Before the view, which moves itself with the arrow keys.
        scene.addEventFilter(KeyEvent.KEY_PRESSED, this::keyPressed);
        scene.addEventFilter(KeyEvent.KEY_RELEASED, event -> pressedKeys.remove(event.getCode()));
        // Another window gets the releases while it has the focus.
        stage.focusedProperty().addListener(observable -> pressedKeys.clear());

        AnimationTimer clock = new AnimationTimer() {
            @Override
            public void handle(long now) {
                nextFrame(now);
            }
        };
        Timeline water = new Timeline(new KeyFrame(WATER_PERIOD, event -> cells.moveWater()));
        water.setCycleCount(Animation.INDEFINITE);

        stage.setScene(scene);
        stage.setTitle("RXSpatialView Demo - A Small World");
        stage.setOnHidden(event -> {
            clock.stop();
            water.stop();
        });
        stage.show();
        view.requestFocus();
        overview.showHero(world.getHero());
        camera.jump();
        clock.start();
        water.play();
    }

    private void createView() {
        view.getStyleClass().add("world");
        view.setWorldBounds(map.getBounds());
        view.setItemBoundsFactory(this::snappedBounds);
        view.setCellFactory(cells);
        // A click uses something and does not select it.
        view.setSelectionModel(null);
        view.setItems(world.getItems());
        view.visibleBoundsProperty().addListener((observable, old, area) -> overview.showVisibleArea(area));
    }

    /** Whole pixels of the screen, so that the hero and the ground below move by the same steps. */
    private Rectangle2D snappedBounds(WorldItem item) {
        Rectangle2D bounds = item.getBounds();
        return bounds == null ? null : new Rectangle2D(view.snapPositionX(bounds.getMinX()),
                view.snapPositionY(bounds.getMinY()), bounds.getWidth(), bounds.getHeight());
    }

    private static void addPanel(StackPane root, Node panel, Pos corner) {
        StackPane.setAlignment(panel, corner);
        StackPane.setMargin(panel, new Insets(PANEL_MARGIN));
        root.getChildren().add(panel);
    }

    // ==================== Input ====================

    private void keyPressed(KeyEvent event) {
        KeyCode code = event.getCode();
        if (event.isShortcutDown()) {
            return;
        }
        if (WALKING_KEYS.contains(code)) {
            pressedKeys.add(code);
        } else if (code == KeyCode.SPACE || code == KeyCode.ENTER) {
            world.useNearest();
        } else if (code == KeyCode.V) {
            boolean show = !shownCells.isVisible();
            shownCells.setVisible(show);
            cells.setOutlined(show);
        } else {
            return;
        }
        event.consume();
    }

    private void travel(int column, int row) {
        world.travel(column, row);
        overview.showHero(world.getHero());
        camera.jump();
    }

    private int direction(KeyCode back, KeyCode backLetter, KeyCode forth, KeyCode forthLetter) {
        int direction = 0;
        if (pressedKeys.contains(back) || pressedKeys.contains(backLetter)) {
            direction--;
        }
        if (pressedKeys.contains(forth) || pressedKeys.contains(forthLetter)) {
            direction++;
        }
        return direction;
    }

    // ==================== Time ====================

    /** Runs before the layout pass of the frame, in which the view carries out all requests. */
    private void nextFrame(long now) {
        if (lastFrame == 0) {
            lastFrame = now;
            lastStatus = now;
        }
        double elapsed = (now - lastFrame) / 1e9;
        lastFrame = now;
        double seconds = Math.min(elapsed, LONGEST_FRAME_SECONDS);

        int dx = direction(KeyCode.LEFT, KeyCode.A, KeyCode.RIGHT, KeyCode.D);
        int dy = direction(KeyCode.UP, KeyCode.W, KeyCode.DOWN, KeyCode.S);
        boolean walking = dx != 0 || dy != 0;
        world.moveHero(dx, dy, pressedKeys.contains(KeyCode.SHIFT), seconds);
        world.advance(seconds);
        camera.follow(walking, seconds);
        cells.reveal(world.getHero());
        if (walking) {
            overview.showHero(world.getHero());
        }
        if (shownCells.isVisible()) {
            shownCells.show(cells.getShownItems(), view.getVisibleBounds());
        }

        frames++;
        slowestFrame = Math.max(slowestFrame, elapsed);
        if (now - lastStatus > STATUS_PERIOD_NANOS) {
            showStatus((now - lastStatus) / 1e9);
            lastStatus = now;
        }
    }

    private void showStatus(double seconds) {
        status.setText(String.format("""
                        Coins %d    Chests %d of %d
                        World: %,d blocks, %,d items
                        Cells: %d in use, %d created so far
                        %.0f frames per second, slowest %.0f ms""",
                world.getCoins(), world.getOpenedChests(), world.getChestCount(),
                map.getColumns() * map.getRows(), world.getItems().size(),
                cells.getUsedCells(), cells.getCreatedCells(), frames / seconds, slowestFrame * 1000));
        frames = 0;
        slowestFrame = 0;
    }

    /**
     * Launches the demo.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        launch(args);
    }
}
