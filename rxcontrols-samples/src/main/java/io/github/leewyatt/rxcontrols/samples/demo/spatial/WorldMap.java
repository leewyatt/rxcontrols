package io.github.leewyatt.rxcontrols.samples.demo.spatial;

import javafx.geometry.Rectangle2D;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;

/**
 * The world of {@link RpgWorldDemo}, read from {@code world/map.txt}. The first part of the file
 * says which pictures each letter stands for and what stands where; the map itself has one letter
 * for each of its 512 x 512 blocks.
 *
 * <p>A block is much too small to be an item of the view, a screen would show hundreds of them.
 * Eight by eight blocks form one item, and its cell draws them on one canvas. This keeps the
 * number of cells low; see "How many cells" in the documentation of {@code RXSpatialView}.
 */
final class WorldMap {

    /** The width and height of a block on the screen. */
    static final double BLOCK_SIZE = 48.0;
    /** Blocks along one side of an item of the ground. */
    static final int GROUND_BLOCKS = 8;

    private static final Walker.Facing[] SIDES = Walker.Facing.values();

    /** What a letter of the map stands for. */
    private static final class BlockType {
        private final List<String> pictures = new ArrayList<>();
        private boolean walkable;
        /** The pictures are shown in turn instead of being mixed. */
        private boolean animated;
        private boolean treetop;
        /** The first part of the name of the pictures for the sides. */
        private String edge;
        /** The letters next to which the edge is drawn. */
        private String edgeNeighbors = "";
    }

    private final WorldImages images;
    private final Map<Character, BlockType> types = new HashMap<>();
    private final List<WorldItem> placed = new ArrayList<>();
    private final char[][] letters;
    private final boolean[][] occupied;
    private final boolean[][] reachable;
    private int columns;
    private int rows;
    private int startColumn;
    private int startRow;

    WorldMap(WorldImages images) {
        this.images = images;
        List<String> lines = readLines();
        int map = lines.indexOf("map");
        List<String[]> things = new ArrayList<>();
        for (String line : lines.subList(0, map)) {
            // Only the last word, which is a text for some entries, contains spaces.
            String[] words = line.split(" ", line.startsWith("npc") ? 5 : line.startsWith("sign") ? 4 : 0);
            switch (words[0]) {
                case "#" -> { }
                case "tile" -> types.put(words[1].charAt(0), readType(words));
                case "size" -> {
                    columns = Integer.parseInt(words[1]);
                    rows = Integer.parseInt(words[2]);
                }
                case "start" -> {
                    startColumn = Integer.parseInt(words[1]);
                    startRow = Integer.parseInt(words[2]);
                }
                default -> things.add(words);
            }
        }
        letters = lines.subList(map + 1, map + 1 + rows).stream().map(String::toCharArray).toArray(char[][]::new);
        occupied = new boolean[rows][columns];
        things.forEach(this::place);
        reachable = findReachable();
    }

    // ==================== File ====================

    private static List<String> readLines() {
        try (InputStream file = WorldMap.class.getResourceAsStream("world/map.txt")) {
            return new String(file.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read the map of the world", e);
        }
    }

    private static BlockType readType(String[] words) {
        BlockType type = new BlockType();
        type.walkable = words[2].equals("walk");
        for (String file : words[3].split(",")) {
            type.pictures.add(file.substring(0, file.indexOf('.')));
        }
        for (int i = 4; i < words.length; i++) {
            String word = words[i];
            if (word.startsWith("edge=")) {
                int colon = word.indexOf(':');
                type.edge = word.substring("edge=".length(), colon);
                type.edgeNeighbors = word.substring(colon + 1);
            } else if (word.equals("animated")) {
                type.animated = true;
            } else if (word.equals("treetop")) {
                type.treetop = true;
            } else {
                throw new IllegalArgumentException("Unknown word in the map: " + word);
            }
        }
        return type;
    }

    private void place(String[] words) {
        int column = Integer.parseInt(words[1]);
        int row = Integer.parseInt(words[2]);
        switch (words[0]) {
            case "house" -> placeHouse(column, row, "roof" + words[3]);
            case "npc" -> {
                placed.add(new Villager(words[3], column, row, words[4]));
                setOccupied(column, row, true);
            }
            case "sign" -> {
                WorldItem sign = new WorldItem(WorldItem.Kind.SIGN, "sign", blocks(column, row, 1, 1));
                sign.setText(words[3]);
                placed.add(sign);
                setOccupied(column, row, true);
            }
            case "chest" -> {
                placed.add(new Chest(blocks(column, row, 1, 1), Integer.parseInt(words[3])));
                setOccupied(column, row, true);
            }
            default -> throw new IllegalArgumentException("Unknown entry in the map: " + words[0]);
        }
    }

    /** The roof is an item of its own, so that somebody can walk behind the house. */
    private void placeHouse(int column, int row, String roof) {
        Rectangle2D wall = blocks(column, row + 2, 5, 2);
        placed.add(new WorldItem(WorldItem.Kind.WALL, "wall", wall));
        placed.add(new WorldItem(WorldItem.Kind.ROOF, roof, new Rectangle2D(wall.getMinX() - 6.0,
                wall.getMinY() - 108.0, wall.getWidth() + 12.0, 132.0)));
        for (int y = row + 1; y < row + 4; y++) {
            for (int x = column; x < column + 5; x++) {
                setOccupied(x, y, true);
            }
        }
    }

    // ==================== Items ====================

    /** Creates everything that is always in the world, in the order of drawing. */
    List<WorldItem> createItems() {
        List<WorldItem> items = new ArrayList<>(placed);
        for (int row = 0; row < rows; row += GROUND_BLOCKS) {
            for (int column = 0; column < columns; column += GROUND_BLOCKS) {
                items.add(new WorldItem(WorldItem.Kind.GROUND, "", blocks(column, row,
                        Math.min(GROUND_BLOCKS, columns - column), Math.min(GROUND_BLOCKS, rows - row))));
            }
        }
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                if (types.get(letters[row][column]).treetop) {
                    items.add(createTreetop(column, row));
                }
            }
        }
        // Items of one kind stay in their order, which puts the trees in front above those behind.
        items.sort(Comparator.comparing(WorldItem::getKind));
        return items;
    }

    /** A treetop covers more than its block, and not all of them hang in the same place. */
    private static WorldItem createTreetop(int column, int row) {
        int variety = variety(column, row);
        double x = (column - 0.5) * BLOCK_SIZE + variety % 5 * 3 - 6;
        double y = (row - 1.75) * BLOCK_SIZE + variety % 3 * 3;
        String picture = variety % 23 == 0 ? "treetop3" : variety % 7 < 4 ? "treetop1" : "treetop2";
        return new WorldItem(WorldItem.Kind.TREETOP, picture,
                new Rectangle2D(x, y, 2 * BLOCK_SIZE, 2 * BLOCK_SIZE));
    }

    /** The rectangle of some blocks in the world. */
    static Rectangle2D blocks(int column, int row, int width, int height) {
        return new Rectangle2D(column * BLOCK_SIZE, row * BLOCK_SIZE, width * BLOCK_SIZE, height * BLOCK_SIZE);
    }

    Rectangle2D getBounds() {
        return blocks(0, 0, columns, rows);
    }

    int getColumns() {
        return columns;
    }

    int getRows() {
        return rows;
    }

    int getStartColumn() {
        return startColumn;
    }

    int getStartRow() {
        return startRow;
    }

    // ==================== Ways ====================

    /** Whether somebody can step on a block now. */
    boolean isFree(int column, int row) {
        return column >= 0 && row >= 0 && column < columns && row < rows && !occupied[row][column]
                && types.get(letters[row][column]).walkable;
    }

    /** Whether the hero can get there and back to the villages, and not be locked in by water or rocks. */
    boolean isReachable(int column, int row) {
        return isFree(column, row) && reachable[row][column];
    }

    void setOccupied(int column, int row, boolean value) {
        occupied[row][column] = value;
    }

    private boolean[][] findReachable() {
        boolean[][] found = new boolean[rows][columns];
        Queue<int[]> open = new ArrayDeque<>();
        open.add(new int[] {startColumn, startRow});
        found[startRow][startColumn] = true;
        while (!open.isEmpty()) {
            int[] block = open.poll();
            for (Walker.Facing side : SIDES) {
                int column = block[0] + side.columns;
                int row = block[1] + side.rows;
                if (isFree(column, row) && !found[row][column]) {
                    found[row][column] = true;
                    open.add(new int[] {column, row});
                }
            }
        }
        return found;
    }

    // ==================== Drawing ====================

    /**
     * Draws the blocks of an item of the ground.
     *
     * @param gc           draws on the canvas for the item
     * @param ground       the item
     * @param phase        counts the pictures of animated blocks
     * @param onlyAnimated whether to leave out the blocks that never change
     * @return whether the item has animated blocks
     */
    boolean draw(GraphicsContext gc, WorldItem ground, int phase, boolean onlyAnimated) {
        int left = (int) Math.round(ground.getBounds().getMinX() / BLOCK_SIZE);
        int top = (int) Math.round(ground.getBounds().getMinY() / BLOCK_SIZE);
        boolean animated = false;
        for (int row = top; row < Math.min(top + GROUND_BLOCKS, rows); row++) {
            for (int column = left; column < Math.min(left + GROUND_BLOCKS, columns); column++) {
                BlockType type = types.get(letters[row][column]);
                animated |= type.animated;
                if (type.animated || !onlyAnimated) {
                    int picture = type.animated ? phase : variety(column, row);
                    double x = (column - left) * BLOCK_SIZE;
                    double y = (row - top) * BLOCK_SIZE;
                    gc.drawImage(images.get(type.pictures.get(picture % type.pictures.size())), x, y,
                            BLOCK_SIZE, BLOCK_SIZE);
                    drawEdges(gc, type, column, row, x, y);
                }
            }
        }
        return animated;
    }

    /** Draws the grass that grows over a path, the foam at a shore and the like. */
    private void drawEdges(GraphicsContext gc, BlockType type, int column, int row, double x, double y) {
        if (type.edge == null) {
            return;
        }
        for (Walker.Facing side : SIDES) {
            int nextColumn = column + side.columns;
            int nextRow = row + side.rows;
            if (nextColumn >= 0 && nextRow >= 0 && nextColumn < columns && nextRow < rows
                    && type.edgeNeighbors.indexOf(letters[nextRow][nextColumn]) >= 0) {
                gc.drawImage(images.get(type.edge + "-" + side.picture), x, y, BLOCK_SIZE, BLOCK_SIZE);
            }
        }
    }

    /** Draws the whole world with one pixel for each block. */
    Image createOverview() {
        Map<Character, Color> colors = new HashMap<>();
        types.forEach((letter, type) ->
                colors.put(letter, images.getAverageColor(type.treetop ? "treetop1" : type.pictures.get(0))));
        WritableImage overview = new WritableImage(columns, rows);
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                overview.getPixelWriter().setColor(column, row, colors.get(letters[row][column]));
            }
        }
        return overview;
    }

    /** A number that belongs to a place, so that a block looks the same whenever it is drawn. */
    private static int variety(int column, int row) {
        int number = column * 374_761_393 + row * 668_265_263;
        number = (number ^ number >>> 13) * 1_274_126_177;
        return (number ^ number >>> 16) & Integer.MAX_VALUE;
    }
}
