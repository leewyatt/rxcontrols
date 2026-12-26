package io.github.leewyatt.rxcontrols.samples.demo.spatial;

import java.util.Random;

/**
 * A villager in the world of {@link RpgWorldDemo}, who strolls from block to block, never far from
 * home, and stops now and then.
 */
final class Villager extends Walker {

    /** Pixels per second. */
    private static final double SPEED = 70.0;
    private static final double STEP_LENGTH = 12.0;
    /** The farthest way from home, in blocks. */
    private static final int RANGE = 3;

    private final int homeColumn;
    private final int homeRow;
    /** The block the villager stands on or comes from. */
    private int column;
    private int row;
    /** The block the villager walks to. */
    private int nextColumn;
    private int nextRow;
    private double pause;

    Villager(String look, int column, int row, String text) {
        super(Kind.VILLAGER, look, WorldMap.blocks(column, row, 1, 1));
        setText(text);
        homeColumn = column;
        homeRow = row;
        this.column = column;
        this.row = row;
        nextColumn = column;
        nextRow = row;
    }

    /**
     * Goes on for a moment.
     *
     * @param seconds the length of the moment
     * @param hero    whom the villager does not run into
     * @return whether the villager looks different now
     */
    boolean stroll(double seconds, WorldItem hero, WorldMap map, Random random) {
        if (pause > 0) {
            pause -= seconds;
            return false;
        }
        if (column == nextColumn && row == nextRow && !setOut(hero, map, random)) {
            pause = 0.4 + random.nextDouble();
            return true;
        }
        double targetX = nextColumn * WorldMap.BLOCK_SIZE;
        double targetY = nextRow * WorldMap.BLOCK_SIZE;
        double x = getBounds().getMinX();
        double y = getBounds().getMinY();
        double left = Math.abs(targetX - x) + Math.abs(targetY - y);
        double way = SPEED * seconds;
        if (way < left) {
            moveTo(x + Math.signum(targetX - x) * way, y + Math.signum(targetY - y) * way);
            step((int) (left / STEP_LENGTH));
            return true;
        }
        moveTo(targetX, targetY);
        stand();
        map.setOccupied(column, row, false);
        column = nextColumn;
        row = nextRow;
        pause = random.nextInt(3) == 0 ? 1 + 2 * random.nextDouble() : 0;
        return true;
    }

    /** Turns to one side and takes the block there, unless it is too far from home or not free. */
    private boolean setOut(WorldItem hero, WorldMap map, Random random) {
        Facing side = Facing.values()[random.nextInt(Facing.values().length)];
        setFacing(side);
        int toColumn = column + side.columns;
        int toRow = row + side.rows;
        if (Math.abs(toColumn - homeColumn) > RANGE || Math.abs(toRow - homeRow) > RANGE
                || !map.isFree(toColumn, toRow)
                || WorldMap.blocks(toColumn, toRow, 1, 1).intersects(hero.getBounds())) {
            return false;
        }
        map.setOccupied(toColumn, toRow, true);
        nextColumn = toColumn;
        nextRow = toRow;
        return true;
    }
}
