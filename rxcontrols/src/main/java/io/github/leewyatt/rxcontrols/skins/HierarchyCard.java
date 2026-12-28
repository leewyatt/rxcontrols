package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXHierarchyCell;
import io.github.leewyatt.rxcontrols.internal.HierarchyViewAccess;
import io.github.leewyatt.rxcontrols.internal.hierarchy.Growth;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.control.TreeItem;

import java.util.ArrayList;
import java.util.List;

/**
 * One card of a hierarchy view: the cell, the line to its children, and where it is while it moves
 * to its place. A card that is not needed anymore is used again for another item.
 *
 * @param <T> the value type of the tree items
 */
final class HierarchyCard<T> {

    // The part of the way on which a card appears or disappears.
    private static final double FADE = 0.6;

    /**
     * Where a card is and how much of it can be seen.
     *
     * @param x       the horizontal center
     * @param y       the vertical center
     * @param opacity the opacity
     * @param inset   how far the edge that faces the parent is from the edge of the level
     */
    record Pose(double x, double y, double opacity, double inset) {

        // Close to the card they come out of, the cards lie on top of each other, so the ones that
        // go fade early and the ones that come do so late.
        Pose towards(Pose end, double progress, boolean late) {
            double faded = late ? Math.max(0.0, (progress - 1.0 + FADE) / FADE) : Math.min(1.0, progress / FADE);
            return new Pose(x + (end.x - x) * progress, y + (end.y - y) * progress,
                    opacity + (end.opacity - opacity) * faded, inset + (end.inset - inset) * progress);
        }
    }

    private final RXHierarchyCell<T> cell;
    private final HierarchyConnector connector = new HierarchyConnector();
    private final List<HierarchyCard<T>> children = new ArrayList<>();
    private TreeItem<T> item;
    private T shownValue;
    private Node shownGraphic;
    private boolean outdated;
    private HierarchyCard<T> parent;
    private int index;
    private boolean shown;
    private double width;
    private double height;

    // Without one the card has not been anywhere yet.
    private Pose pose;
    private Pose start;
    private Pose end;
    private boolean entering;
    // What a card that is new comes out of, or null if it appears where it belongs.
    private Pose entrance;

    HierarchyCard(RXHierarchyCell<T> cell) {
        this.cell = cell;
    }

    RXHierarchyCell<T> cell() {
        return cell;
    }

    HierarchyConnector connector() {
        return connector;
    }

    // ==================== Item ====================

    TreeItem<T> item() {
        return item;
    }

    void setItem(TreeItem<T> newItem) {
        item = newItem;
        showItem();
    }

    /** Lets the cell show what the item is now. */
    void showItem() {
        shownValue = item == null ? null : item.getValue();
        shownGraphic = item == null ? null : item.getGraphic();
        outdated = false;
        HierarchyViewAccess.show(cell, item);
    }

    /** Whether the item has changed since the cell showed it, which nobody tells while it is out of the tree. */
    boolean isOutdated() {
        return outdated || shownValue != item.getValue() || shownGraphic != item.getGraphic();
    }

    /** Remembers that the item has changed, perhaps only inside of its value. */
    void setOutdated() {
        outdated = true;
    }

    /** Whether the item is one of the shown ones. If not, the card is on its way out. */
    boolean isShown() {
        return shown;
    }

    void setShown(boolean value) {
        shown = value;
    }

    /** The place among the shown items. */
    int index() {
        return index;
    }

    void setIndex(int value) {
        index = value;
    }

    /** The card of the parent item, or {@code null}. A card on its way out keeps the one it had. */
    HierarchyCard<T> parent() {
        return parent;
    }

    void setParent(HierarchyCard<T> value) {
        parent = value;
    }

    /** The cards the line of this one goes to, also those on their way out. */
    List<HierarchyCard<T>> children() {
        return children;
    }

    /** Leaves nothing behind for the next item. */
    void clear() {
        setItem(null);
        HierarchyViewAccess.place(cell, -1, false, false);
        cell.updateSelected(false);
        cell.setMouseTransparent(false);
        parent = null;
        children.clear();
        shown = false;
        pose = null;
        start = null;
        end = null;
        entrance = null;
    }

    // ==================== Size ====================

    double width() {
        return width;
    }

    double height() {
        return height;
    }

    void setSize(double newWidth, double newHeight) {
        width = newWidth;
        height = newHeight;
    }

    // ==================== Movement ====================

    Pose pose() {
        return pose;
    }

    Pose end() {
        return end;
    }

    void setEnd(Pose value) {
        end = value;
    }

    /**
     * Starts to move to the end. A card that is new comes out of the closest one above it that was
     * there before. The parent has to be told first.
     *
     * @param growth the direction of the hierarchy
     * @param shift  how far the origin moves on the way, which a card that only appears must not
     *               be seen to follow
     */
    void enter(Growth growth, Point2D shift) {
        entering = pose == null;
        if (entering) {
            entrance = parent == null ? null : parent.entering ? parent.entrance : parent.doorAt(parent.pose, growth);
            pose = entrance != null ? entrance : new Pose(end.x + shift.getX(), end.y + shift.getY(), 0.0, end.inset);
        }
        start = pose;
    }

    /**
     * Starts to go back into the closest card above it that stays, or to fade out without one.
     *
     * @param growth the direction of the hierarchy
     * @param shift  how far the origin moves on the way
     */
    void leave(Growth growth, Point2D shift) {
        HierarchyCard<T> ancestor = parent;
        while (ancestor != null && !ancestor.shown) {
            ancestor = ancestor.parent;
        }
        start = pose;
        end = ancestor != null ? ancestor.doorAt(ancestor.end, growth)
                : new Pose(pose.x - shift.getX(), pose.y - shift.getY(), 0.0, pose.inset);
    }

    void moveTo(double progress) {
        // A card that was interrupted on its way in is out already. It would never be seen if it
        // waited again each time something changes.
        pose = progress >= 1.0 ? end : start.towards(end, progress, shown && entering);
    }

    /** The middle of the edge the line to the children starts at, for a card that is at a place. */
    private Pose doorAt(Pose place, Growth growth) {
        double half = growth.length(width, height) / 2.0;
        return new Pose(place.x + growth.x(0.0, half), place.y + growth.y(0.0, half), 0.0, 0.0);
    }

    /** The corner of the card at a place. */
    Point2D corner(Pose place) {
        return new Point2D(place.x - width / 2.0, place.y - height / 2.0);
    }
}
