package io.github.leewyatt.rxcontrols.samples.demo.spatial;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Dimension2D;
import javafx.geometry.Rectangle2D;

import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;

/**
 * What happens in {@link RpgWorldDemo}: where the hero and the villagers are, who says what, and
 * which chests are open. It changes the items and reports each changed one, and does not need to
 * know which of them can be seen.
 */
final class World {

    /** Pixels per second. */
    private static final double WALKING_SPEED = 250.0;
    private static final double RUNNING_SPEED = 560.0;
    private static final double STEP_LENGTH = 26.0;
    /** Farther away from the hero than this, the villagers stand still. */
    private static final double AWAKE_DISTANCE = 1800.0;
    /** How far the hero reaches with the keyboard and with the mouse. */
    private static final double KEY_REACH = 1.7 * WorldMap.BLOCK_SIZE;
    private static final double MOUSE_REACH = 3 * WorldMap.BLOCK_SIZE;
    private static final double HEARING_DISTANCE = 4 * WorldMap.BLOCK_SIZE;
    private static final double SPEECH_SECONDS = 6.0;

    private final WorldMap map;
    private final Consumer<WorldItem> refresher;
    private final Random random = new Random();
    private final ObservableList<WorldItem> items;
    private final List<WorldItem> usable;
    private final List<Villager> villagers;
    private final Walker hero;
    private final WorldItem speech = new WorldItem(WorldItem.Kind.SPEECH, "", null);
    private final long chestCount;
    private WorldItem speaker;
    private double speechSeconds;
    private double walked;
    private int coins;
    private int openedChests;

    /**
     * Fills a world.
     *
     * @param map       the ground and what stands on it
     * @param refresher is given each item that has changed
     */
    World(WorldMap map, Consumer<WorldItem> refresher) {
        this.map = map;
        this.refresher = refresher;
        hero = new Walker(WorldItem.Kind.HERO, "hero",
                WorldMap.blocks(map.getStartColumn(), map.getStartRow(), 1, 1));
        List<WorldItem> all = map.createItems();
        all.add(hero);
        all.add(speech);
        // The order of the list is the order of drawing: the hero is below the treetops and roofs.
        all.sort(Comparator.comparing(WorldItem::getKind));
        items = FXCollections.observableArrayList(all);
        usable = all.stream().filter(WorldItem::isUsable).toList();
        villagers = all.stream().filter(Villager.class::isInstance).map(Villager.class::cast).toList();
        chestCount = all.stream().filter(Chest.class::isInstance).count();
    }

    ObservableList<WorldItem> getItems() {
        return items;
    }

    Walker getHero() {
        return hero;
    }

    int getCoins() {
        return coins;
    }

    int getOpenedChests() {
        return openedChests;
    }

    long getChestCount() {
        return chestCount;
    }

    // ==================== Time ====================

    /** Lets a moment pass for everybody but the hero. */
    void advance(double seconds) {
        for (Villager villager : villagers) {
            if (villager != speaker && villager.distanceTo(hero) < AWAKE_DISTANCE
                    && villager.stroll(seconds, hero, map, random)) {
                refresher.accept(villager);
            }
        }
        if (speaker != null) {
            speechSeconds -= seconds;
            if (speechSeconds <= 0 || speaker.distanceTo(hero) > HEARING_DISTANCE) {
                silence();
            }
        }
    }

    // ==================== Hero ====================

    /**
     * Moves the hero for a moment.
     *
     * @param dx      -1 to the left, 1 to the right, or 0
     * @param dy      -1 up, 1 down, or 0
     * @param running whether the hero is in a hurry
     * @param seconds the length of the moment
     */
    void moveHero(int dx, int dy, boolean running, double seconds) {
        if (dx == 0 && dy == 0) {
            if (!hero.isStanding()) {
                hero.stand();
                refresher.accept(hero);
            }
            return;
        }
        double way = (running ? RUNNING_SPEED : WALKING_SPEED) * seconds;
        // Not faster on a diagonal.
        double part = dx != 0 && dy != 0 ? way * Math.sqrt(0.5) : way;
        double x = hero.getBounds().getMinX();
        double y = hero.getBounds().getMinY();
        // One axis after the other, so the hero slides along a wall.
        if (fits(x + dx * part, y)) {
            x += dx * part;
        }
        if (fits(x, y + dy * part)) {
            y += dy * part;
        }
        walked += way;
        hero.moveTo(x, y);
        hero.setFacing(facing(dx, dy));
        hero.step((int) (walked / STEP_LENGTH));
        refresher.accept(hero);
    }

    /** On a diagonal the hero looks to the side. */
    private static Walker.Facing facing(int dx, int dy) {
        if (dx != 0) {
            return dx > 0 ? Walker.Facing.RIGHT : Walker.Facing.LEFT;
        }
        return dy > 0 ? Walker.Facing.DOWN : Walker.Facing.UP;
    }

    /** Whether the hero can stand at a place. Only the feet collide, so the head can cover a wall. */
    private boolean fits(double x, double y) {
        return isFree(x + 11, y + 28) && isFree(x + 37, y + 28) && isFree(x + 11, y + 46) && isFree(x + 37, y + 46);
    }

    private boolean isFree(double x, double y) {
        return map.isFree((int) Math.floor(x / WorldMap.BLOCK_SIZE), (int) Math.floor(y / WorldMap.BLOCK_SIZE));
    }

    /** Puts the hero on the nearest block to a given one from which there is a way to the villages. */
    void travel(int column, int row) {
        int limit = Math.max(map.getColumns(), map.getRows());
        for (int distance = 0; distance < limit; distance++) {
            for (int y = row - distance; y <= row + distance; y++) {
                for (int x = column - distance; x <= column + distance; x++) {
                    boolean onEdge = Math.max(Math.abs(x - column), Math.abs(y - row)) == distance;
                    if (onEdge && map.isReachable(x, y)) {
                        silence();
                        hero.moveTo(x * WorldMap.BLOCK_SIZE, y * WorldMap.BLOCK_SIZE);
                        refresher.accept(hero);
                        return;
                    }
                }
            }
        }
    }

    // ==================== Talking and Opening ====================

    /** Uses the nearest thing the hero can reach, if there is one. */
    void useNearest() {
        usable.stream().filter(item -> item.distanceTo(hero) < KEY_REACH)
                .min(Comparator.comparingDouble(item -> item.distanceTo(hero))).ifPresent(this::use);
    }

    /** Uses a clicked thing, unless it is too far away. */
    void useClicked(WorldItem item) {
        if (item.isUsable() && item.distanceTo(hero) < MOUSE_REACH) {
            use(item);
        }
    }

    private void use(WorldItem item) {
        if (item instanceof Chest chest) {
            if (chest.isOpened()) {
                say(chest, "Nothing left in here.");
            } else {
                int found = chest.open();
                coins += found;
                openedChests++;
                refresher.accept(chest);
                say(chest, "You found " + found + " coins!");
            }
            return;
        }
        if (item instanceof Villager villager) {
            villager.stand();
            refresher.accept(villager);
        }
        say(item, item.getText());
    }

    private void say(WorldItem item, String text) {
        speaker = item;
        speechSeconds = SPEECH_SECONDS;
        Dimension2D size = SpeechBubble.measure(text);
        // On the side away from the hero, who would be hidden otherwise.
        double y = hero.getCenterY() < item.getBounds().getMinY() ? item.getBounds().getMaxY() + 4
                : item.getBounds().getMinY() - size.getHeight() - 4;
        speech.setText(text);
        speech.setBounds(new Rectangle2D(item.getCenterX() - size.getWidth() / 2, y,
                size.getWidth(), size.getHeight()));
        refresher.accept(speech);
    }

    private void silence() {
        if (speaker != null) {
            speaker = null;
            // Without a rectangle it has no place in the world and gets no cell.
            speech.setBounds(null);
            refresher.accept(speech);
        }
    }
}
