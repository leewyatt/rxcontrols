package io.github.leewyatt.rxcontrols.samples.demo.spatial;

import javafx.geometry.Rectangle2D;

/**
 * An item of the spatial view in {@link RpgWorldDemo}: a square piece of the ground, a tree, a
 * house, a person or the speech bubble. It knows its place in the world and the name of its
 * picture, but nothing about the cell that may show it.
 */
class WorldItem {

    /**
     * What an item is. The order of the constants is the order of the items in the list, and
     * so the order of drawing, from the ground up.
     */
    enum Kind { GROUND, WALL, SIGN, CHEST, VILLAGER, HERO, TREETOP, ROOF, SPEECH }

    private final Kind kind;
    private final String picture;
    private Rectangle2D bounds;
    private String text = "";

    WorldItem(Kind kind, String picture, Rectangle2D bounds) {
        this.kind = kind;
        this.picture = picture;
        this.bounds = bounds;
    }

    Kind getKind() {
        return kind;
    }

    /** The name of the picture that shows the item now. */
    String getPicture() {
        return picture;
    }

    /** The place of the item in the world, or {@code null} while it is nowhere. */
    Rectangle2D getBounds() {
        return bounds;
    }

    void setBounds(Rectangle2D value) {
        bounds = value;
    }

    /** What a person says, or what is written on a sign or in the speech bubble. */
    String getText() {
        return text;
    }

    void setText(String value) {
        text = value;
    }

    /** Whether the hero can talk to it, read it or open it. */
    boolean isUsable() {
        return kind == Kind.SIGN || kind == Kind.CHEST || kind == Kind.VILLAGER;
    }

    double getCenterX() {
        return bounds.getMinX() + bounds.getWidth() / 2;
    }

    double getCenterY() {
        return bounds.getMinY() + bounds.getHeight() / 2;
    }

    double distanceTo(WorldItem other) {
        return Math.hypot(getCenterX() - other.getCenterX(), getCenterY() - other.getCenterY());
    }
}
