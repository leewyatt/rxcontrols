package io.github.leewyatt.rxcontrols.samples.demo.spatial;

import javafx.geometry.Rectangle2D;

/**
 * A treasure chest in the world of {@link RpgWorldDemo}. Whether it is open is kept here, in the
 * item: the cell that shows the chest is used for something else as soon as the hero walks away.
 */
final class Chest extends WorldItem {

    private final int coins;
    private boolean opened;

    Chest(Rectangle2D bounds, int coins) {
        super(Kind.CHEST, "chest", bounds);
        this.coins = coins;
    }

    @Override
    String getPicture() {
        return opened ? "chest-open" : super.getPicture();
    }

    boolean isOpened() {
        return opened;
    }

    /** Opens the chest and returns the coins in it. */
    int open() {
        opened = true;
        return coins;
    }
}
