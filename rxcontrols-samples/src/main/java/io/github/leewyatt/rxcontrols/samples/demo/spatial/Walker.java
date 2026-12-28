package io.github.leewyatt.rxcontrols.samples.demo.spatial;

import javafx.geometry.Rectangle2D;

/**
 * Somebody who walks through the world of {@link RpgWorldDemo}: the hero and, with a will of
 * their own, the {@linkplain Villager villagers}. There are three pictures for each direction,
 * one of a person standing and two of a person walking.
 */
class Walker extends WorldItem {

    /** The direction a person looks in. */
    enum Facing {
        UP("up", 0, -1), DOWN("down", 0, 1), LEFT("left", -1, 0), RIGHT("right", 1, 0);

        final String picture;
        final int columns;
        final int rows;

        Facing(String picture, int columns, int rows) {
            this.picture = picture;
            this.columns = columns;
            this.rows = rows;
        }
    }

    /** The pictures of two steps: one foot, both feet, the other foot, both feet. */
    private static final int[] STRIDE = {1, 0, 2, 0};
    private static final int STANDING = 0;

    private Facing facing = Facing.DOWN;
    private int step = STANDING;

    Walker(Kind kind, String look, Rectangle2D bounds) {
        super(kind, look, bounds);
    }

    @Override
    String getPicture() {
        return super.getPicture() + "-" + facing.picture + step;
    }

    Facing getFacing() {
        return facing;
    }

    void setFacing(Facing value) {
        facing = value;
    }

    /** Moves a foot. The number of steps so far decides which one. */
    void step(int count) {
        step = STRIDE[count % STRIDE.length];
    }

    void stand() {
        step = STANDING;
    }

    boolean isStanding() {
        return step == STANDING;
    }

    void moveTo(double x, double y) {
        setBounds(new Rectangle2D(x, y, getBounds().getWidth(), getBounds().getHeight()));
    }
}
