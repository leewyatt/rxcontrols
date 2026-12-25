package io.github.leewyatt.rxcontrols.skins;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.scene.control.TreeItem;
import javafx.util.Duration;

/**
 * Shows how a branch of a tree view opens or closes. The rows have changed already; until the
 * animation ends, the rows behind the branch are shown at an edge that moves to where they
 * belong, and a row of an opening branch shows once the edge has passed it. The viewport reads
 * the places from here in every pass, so no cell carries anything that its next row could
 * inherit.
 *
 * <p>All places are counted in rows from the top of the first one: 2.75 is in the lower part of
 * the third row. The rows must not change while the animation runs.
 *
 * @param <T> the value type of the tree items
 */
final class BranchReveal<T> {

    // Keeps a row that ends exactly at the edge from being hidden by a rounding error.
    private static final double TOLERANCE = 1.0e-6;

    private final DoubleProperty progress = new SimpleDoubleProperty(1.0);
    private Timeline timeline;

    // Null while nothing moves; a late pulse of a stopped timeline changes a number nobody reads.
    private TreeItem<T> branch;
    // The first row behind the one of the branch, and how many of them have just been opened.
    private int first;
    private int opened;
    // Where the edge starts and ends, from the first row behind the one of the branch.
    private double from;
    private double to;
    private double arrowFrom;

    /**
     * Creates an animation that does not run yet.
     *
     * @param onFrame called when the places have changed
     */
    BranchReveal(Runnable onFrame) {
        progress.addListener(observable -> onFrame.run());
    }

    /**
     * Starts to show the new rows. An animation of the same branch turns back from where it is,
     * one of another branch is over.
     *
     * @param toggled    the branch that was opened or closed
     * @param row        the index of its row
     * @param change     the number of rows that came, negative for rows that went
     * @param room       the number of rows between the one of the branch and the end of the viewport
     * @param arrowAngle the angle the arrow is shown at
     * @param duration   the duration, positive
     */
    void start(TreeItem<T> toggled, int row, int change, double room, double arrowAngle, Duration duration) {
        double extent = Math.min(Math.abs(change), Math.max(0.0, room));
        double start = toggled == branch ? edge() : change > 0 ? 0.0 : extent;
        stop();
        branch = toggled;
        first = row + 1;
        opened = Math.max(0, change);
        from = start;
        to = change > 0 ? extent : 0.0;
        arrowFrom = arrowAngle;
        progress.set(0.0);
        timeline = new Timeline(new KeyFrame(duration, new KeyValue(progress, 1.0, Interpolator.EASE_BOTH)));
        timeline.setOnFinished(event -> stop());
        timeline.play();
    }

    /**
     * Ends the animation: every row is where it belongs.
     *
     * @return {@code true} if it was still running
     */
    boolean stop() {
        if (branch == null) {
            return false;
        }
        branch = null;
        timeline.stop();
        timeline = null;
        return true;
    }

    /**
     * Returns the branch that opens or closes.
     *
     * @return the branch, or {@code null} while nothing moves
     */
    TreeItem<T> branch() {
        return branch;
    }

    private double edge() {
        return from + (to - from) * progress.get();
    }

    /**
     * Returns where a row is shown.
     *
     * @param row the row index
     * @return the place of its top; for a hidden row that of the edge at most
     */
    double topOf(int row) {
        if (branch == null || row < first) {
            return row;
        }
        return row < firstBehind() ? Math.min(row, first + edge()) : row - opened + edge();
    }

    /**
     * Returns whether the edge has still to pass a row of the opening branch.
     *
     * @param row the row index
     * @return {@code true} if the row does not show yet
     */
    boolean isHidden(int row) {
        return branch != null && row >= first && row < firstBehind() && row + 1 > first + edge() + TOLERANCE;
    }

    /**
     * Returns the first row that hangs on the edge.
     *
     * @return the row index
     */
    int firstBehind() {
        return first + opened;
    }

    /**
     * Returns the place among the rows that is shown at a height. All of the gap between the
     * branch and the edge is the place directly before the edge.
     *
     * @param height the distance from the top of the first row, in rows
     * @return the place
     */
    double placeAt(double height) {
        if (branch == null || height < first) {
            return height;
        }
        double behindEdge = height - first - edge();
        return behindEdge >= 0.0 ? firstBehind() + behindEdge : Math.min(height, firstBehind());
    }

    /**
     * Returns by how many rows the content is longer than its rows, as those of a closing branch
     * are gone already.
     *
     * @return the number of rows
     */
    double extraRows() {
        return branch != null && opened == 0 ? edge() : 0.0;
    }

    /**
     * Returns the angle the arrow of the branch started at.
     *
     * @return the angle in degrees
     */
    double arrowFrom() {
        return arrowFrom;
    }

    /**
     * Returns how much of the way is done.
     *
     * @return a number from {@code 0} to {@code 1}
     */
    double progress() {
        return progress.get();
    }
}
