package io.github.leewyatt.rxcontrols.samples.demo.spatial;

import io.github.leewyatt.rxcontrols.RXSpatialView;
import javafx.beans.InvalidationListener;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;

/**
 * Keeps the hero of {@link RpgWorldDemo} in the middle of the view. The user can still move the
 * view with the mouse, the wheel or a trackpad: it stays there while the hero stands, and glides
 * back as soon as the hero walks.
 */
final class Camera {

    /** In this many seconds the view covers about two thirds of its way back to the hero. */
    private static final double GLIDE_SECONDS = 0.09;
    /** From farther away than this many screens a glide would only rush past. */
    private static final int GLIDE_SCREENS = 2;

    private final RXSpatialView<WorldItem> view;
    private final WorldItem hero;
    /** Where the middle of the view was put last. */
    private Point2D middle;
    private boolean following = true;
    /** What is left of the way back to the hero. */
    private Point2D rest = Point2D.ZERO;

    Camera(RXSpatialView<WorldItem> view, WorldItem hero) {
        this.view = view;
        this.hero = hero;
        // The size changes before the view is laid out, so the hero is in the middle in the same frame.
        InvalidationListener resized = observable -> {
            if (following) {
                look();
            }
        };
        view.widthProperty().addListener(resized);
        view.heightProperty().addListener(resized);
        // Requests are carried out by then, so any other place means that the user moved the view.
        view.visibleBoundsProperty().addListener((observable, old, seen) -> {
            if (middle != null && middleOf(seen).distance(middle) > 1) {
                following = false;
            }
        });
    }

    /**
     * Follows the hero for a moment.
     *
     * @param walking whether the hero walks
     * @param seconds the length of the moment
     */
    void follow(boolean walking, double seconds) {
        if (!following) {
            if (!walking) {
                return;
            }
            following = true;
            rest = middleOf(view.getVisibleBounds()).subtract(goal());
            if (Math.abs(rest.getX()) > GLIDE_SCREENS * view.getWidth()
                    || Math.abs(rest.getY()) > GLIDE_SCREENS * view.getHeight()) {
                rest = Point2D.ZERO;
            }
        }
        if (walking || !rest.equals(Point2D.ZERO)) {
            rest = rest.magnitude() < 0.5 ? Point2D.ZERO : rest.multiply(Math.exp(-seconds / GLIDE_SECONDS));
            look();
        }
    }

    /** Goes to the hero at once. */
    void jump() {
        following = true;
        rest = Point2D.ZERO;
        look();
    }

    private void look() {
        // The hero and the ground move by whole pixels of the screen, and so by the same steps.
        Point2D target = goal().add(rest);
        middle = new Point2D(view.snapPositionX(target.getX()), view.snapPositionY(target.getY()));
        view.centerOn(middle);
    }

    /** The middle of the view with the hero in it, or as near to it as the edges of the world allow. */
    private Point2D goal() {
        Rectangle2D world = view.getWorldBounds();
        double halfWidth = view.getWidth() / 2;
        double halfHeight = view.getHeight() / 2;
        return new Point2D(clamp(view.snapPositionX(hero.getCenterX()), world.getMinX() + halfWidth,
                world.getMaxX() - halfWidth), clamp(view.snapPositionY(hero.getCenterY()),
                world.getMinY() + halfHeight, world.getMaxY() - halfHeight));
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(value, max));
    }

    private static Point2D middleOf(Rectangle2D area) {
        return new Point2D(area.getMinX() + area.getWidth() / 2, area.getMinY() + area.getHeight() / 2);
    }
}
