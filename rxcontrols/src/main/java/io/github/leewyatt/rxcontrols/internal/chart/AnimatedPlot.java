package io.github.leewyatt.rxcontrols.internal.chart;

import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.Transition;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.util.Duration;

/**
 * Base of a drawing area that moves from one state of its data to the next. The owner calls
 * {@link #sync} when its data or settings changed; the plot then compares the new targets with
 * the ones it is heading for and, if they differ, starts one transition for the whole picture
 * from what it shows now.
 *
 * <p>Subclasses keep the shown numbers in data units and compute the geometry in
 * {@link #draw}, so a resize in the middle of a transition needs no extra care.</p>
 */
public abstract class AnimatedPlot extends Pane {

    private static final Interpolator EASE = Interpolator.SPLINE(0.25, 0.7, 0.25, 1.0);

    /** The part of the entrance spent on starting the elements one after another. */
    private static final double STAGGER = 0.4;

    private final PlotMotion motion;
    private final Clock clock = new Clock();
    private double progress = 1.0;
    private boolean appeared;
    private boolean entering;
    private boolean drawing;
    private boolean pointed;
    private double pointerX;
    private double pointerY;

    /**
     * Creates the plot.
     *
     * @param motion tells whether and how long the plot moves
     */
    protected AnimatedPlot(PlotMotion motion) {
        this.motion = motion;
        getStyleClass().add("plot");
        clock.setOnFinished(event -> finish());
        addEventHandler(MouseEvent.MOUSE_MOVED, this::point);
        addEventHandler(MouseEvent.MOUSE_DRAGGED, this::point);
        addEventHandler(MouseEvent.MOUSE_EXITED, event -> {
            pointed = false;
            endHover();
        });
    }

    // ==================== Transition ====================

    /**
     * Reads the data and heads for the new targets.
     */
    public void sync() {
        boolean changed = read();
        if (changed) {
            commit();
        }
        if (!appeared && motion.isShowing() && hasData()) {
            playEntrance();
        } else if (changed) {
            entering = false;
            run();
        }
        redraw();
    }

    /**
     * Plays the first appearance, or jumps to the end where nothing may move. While there is
     * nothing to see, it waits for the next {@link #sync} that has something to show.
     */
    public final void playEntrance() {
        appeared = motion.isShowing() && hasData();
        if (!appeared) {
            return;
        }
        entering = true;
        enter();
        run();
        redraw();
    }

    private void run() {
        clock.stop();
        if (motion.canAnimate()) {
            progress = 0.0;
            clock.play(motion.animationDuration());
        } else {
            finish();
        }
    }

    private void finish() {
        progress = 1.0;
        entering = false;
        settle();
        redraw();
    }

    /**
     * Returns how far the transition has come, eased.
     *
     * @return the progress, from 0 to 1
     */
    protected final double progress() {
        return progress >= 1.0 ? 1.0 : EASE.interpolate(0.0, 1.0, progress);
    }

    /**
     * Returns how far one of several elements has come: in the entrance they start one after
     * another, in every other transition they move together.
     *
     * @param index the position of the element
     * @param count the number of elements
     * @return the progress, from 0 to 1
     */
    protected final double progress(int index, int count) {
        if (!entering || count < 2 || progress >= 1.0) {
            return progress();
        }
        double delay = STAGGER * index / (count - 1);
        double own = Math.max(0.0, Math.min(1.0, (progress - delay) / (1.0 - STAGGER)));
        return EASE.interpolate(0.0, 1.0, own);
    }

    /**
     * Returns whether the entrance is under way.
     *
     * @return whether it is
     */
    protected final boolean isEntering() {
        return entering && progress < 1.0;
    }

    /**
     * Returns whether nothing is moving.
     *
     * @return whether the plot shows its targets
     */
    protected final boolean isSettled() {
        return progress >= 1.0;
    }

    /**
     * Returns whether there is anything to draw, as of the last {@link #read}. The entrance
     * waits for it, so that data loaded later still gets one.
     *
     * @return whether there is
     */
    protected abstract boolean hasData();

    /**
     * Reads the data and aims every shown number at it.
     *
     * @return whether any target differs from the current one
     */
    protected abstract boolean read();

    /**
     * Makes the aimed numbers the targets, starting from what is shown now. It also drops what
     * has left the data and faded, since {@link #settle} may not come for long while the data
     * keeps changing.
     */
    protected abstract void commit();

    /**
     * Sets the numbers the entrance starts from.
     */
    protected abstract void enter();

    /**
     * Drops what the finished transition has faded out.
     */
    protected void settle() {
    }

    // ==================== Drawing ====================

    /**
     * Draws again after a step of a transition, with the next layout.
     */
    protected void redraw() {
        // What changes while the plot gets ready to draw is drawn at once.
        if (!drawing) {
            requestLayout();
        }
    }

    /**
     * Gets ready to draw. A plot whose owner does not call {@link #sync} does it here.
     */
    protected void prepare() {
    }

    /**
     * Draws the numbers of the moment.
     *
     * @param width  the width
     * @param height the height
     */
    protected abstract void draw(double width, double height);

    /** {@inheritDoc} */
    @Override
    protected final void layoutChildren() {
        drawing = true;
        prepare();
        drawing = false;
        draw(getWidth(), getHeight());
        if (pointed) {
            // The data under a resting pointer has moved or has a new value.
            hover(pointerX, pointerY);
        }
    }

    // ==================== Pointer ====================

    private void point(MouseEvent event) {
        pointed = true;
        pointerX = event.getX();
        pointerY = event.getY();
        hover(pointerX, pointerY);
    }

    /**
     * Reacts to the pointer at a position of the plot.
     *
     * @param x the x position
     * @param y the y position
     */
    protected abstract void hover(double x, double y);

    /**
     * Reacts to the pointer leaving.
     */
    protected abstract void endHover();

    private final class Clock extends Transition {

        private Clock() {
            setInterpolator(Interpolator.LINEAR);
        }

        private void play(Duration duration) {
            setCycleDuration(duration);
            playFromStart();
        }

        @Override
        protected void interpolate(double fraction) {
            // A transition stopped by another animation of the same frame is still called once.
            if (getStatus() == Animation.Status.RUNNING) {
                progress = fraction;
                redraw();
            }
        }
    }
}
