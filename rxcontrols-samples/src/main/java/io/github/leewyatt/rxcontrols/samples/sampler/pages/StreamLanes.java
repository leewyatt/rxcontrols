package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import javafx.animation.AnimationTimer;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.OverrunStyle;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * Lanes that plot stream events against time, like a marble diagram that keeps moving: the right edge of a lane
 * is now, and marks drift to the left until they leave it. A mark is a dot for a single event, or a span for work
 * that runs from a start to an end, where a marble shows how it ended. The lanes move only while marks are on them
 * and the page is shown.
 */
final class StreamLanes extends VBox {

    private static final PseudoClass DONE = PseudoClass.getPseudoClass("done");
    private static final PseudoClass CANCELLED = PseudoClass.getPseudoClass("cancelled");
    // Marks fade out over this distance before the left edge.
    private static final double FADE_WIDTH = 48.0;
    // A pointer can report a move every frame; moves closer than this share one tick, though each is counted.
    private static final long TICK_SPACING_NANOS = 30_000_000L;

    /**
     * What a lane draws.
     */
    enum Kind {
        /** A thin stroke per event, for a source that fires many times a second. */
        TICK,
        /** A dot per event. */
        DOT,
        /** A numbered marble per event. */
        MARBLE,
        /** A span from the start of a piece of work to its end, and a numbered marble once it has ended. */
        SPAN
    }

    /**
     * How a span ended.
     */
    enum Outcome {
        /** The result was delivered. */
        DONE,
        /** The work was cancelled and its result dropped. */
        CANCELLED
    }

    private final long windowNanos;
    private final List<Lane> lanes = new ArrayList<>();
    private final AnimationTimer timer = new AnimationTimer() {
        @Override
        public void handle(long frame) {
            // Marks are stamped with System.nanoTime() when their event arrives, which can be later than the
            // frame time, so the same clock is read here.
            long now = System.nanoTime();
            boolean moving = false;
            for (Lane lane : lanes) {
                moving |= lane.update(now);
            }
            if (!moving) {
                stopTimer();
            }
        }
    };
    private boolean playing;
    private boolean timerRunning;

    /**
     * Creates lanes that show the given span of time.
     *
     * @param window the time from the left edge of a lane to its right edge
     */
    StreamLanes(Duration window) {
        windowNanos = (long) (window.toMillis() * 1_000_000L);
        getStyleClass().add("stream-lanes");
        Label start = new Label(ui("StreamLanes.secondsAgo").formatted((long) window.toSeconds()));
        Label now = new Label(ui("StreamLanes.now"));
        Region headerSpace = new Region();
        headerSpace.getStyleClass().add("header-space");
        Region countSpace = new Region();
        countSpace.getStyleClass().add("count-space");
        Region middle = new Region();
        HBox.setHgrow(middle, Priority.ALWAYS);
        HBox axis = new HBox(headerSpace, start, middle, now, countSpace);
        axis.getStyleClass().add("axis");
        axis.setAlignment(Pos.CENTER_LEFT);
        getChildren().add(axis);
    }

    /**
     * Adds a lane above the time axis.
     *
     * @param name    the operator or source the lane shows
     * @param caption a few words on what it lets through
     * @param color   the style class that colors the lane
     * @param kind    what the lane draws
     * @return the lane
     */
    Lane addLane(String name, String caption, String color, Kind kind) {
        Lane lane = new Lane(name, caption, color, kind);
        lanes.add(lane);
        getChildren().add(getChildren().size() - 1, lane);
        return lane;
    }

    /**
     * Moves the marks while the page is shown; a hidden page leaves them where they are.
     *
     * @param value whether the page is shown
     */
    void setPlaying(boolean value) {
        playing = value;
        if (value) {
            startTimer();
        } else {
            stopTimer();
        }
    }

    private void startTimer() {
        if (playing && !timerRunning) {
            timerRunning = true;
            timer.start();
        }
    }

    private void stopTimer() {
        timerRunning = false;
        timer.stop();
    }

    /**
     * One row: the name of an operator, the track its marks move along and how many events it has let through.
     */
    final class Lane extends HBox {

        private final Kind kind;
        private final Pane track = new Pane();
        private final Label count = new Label("0");
        private final List<Mark> marks = new ArrayList<>();
        private final ArrayDeque<Mark> spare = new ArrayDeque<>();
        private int total;
        private long nextTick = Long.MIN_VALUE;

        private Lane(String name, String caption, String color, Kind kind) {
            this.kind = kind;
            getStyleClass().addAll("lane", color);
            setAlignment(Pos.CENTER_LEFT);
            // The header is taller than the track; stretched to it, the track would draw a thicker axis.
            setFillHeight(false);

            Label nameLabel = new Label(name);
            nameLabel.getStyleClass().add("name");
            Label captionLabel = new Label(caption);
            captionLabel.getStyleClass().add("caption");
            VBox header = new VBox(1.0, nameLabel, captionLabel);
            header.getStyleClass().add("header");

            track.getStyleClass().add("track");
            track.setMinWidth(0.0);
            HBox.setHgrow(track, Priority.ALWAYS);
            Rectangle clip = new Rectangle();
            clip.widthProperty().bind(track.widthProperty());
            clip.heightProperty().bind(track.heightProperty());
            track.setClip(clip);

            count.getStyleClass().add("count");

            getChildren().addAll(header, track, count);
        }

        /**
         * Records an event now: counts it and draws a dot or a tick.
         */
        void event() {
            countOne();
            long now = System.nanoTime();
            if (kind == Kind.TICK && now < nextTick) {
                return;
            }
            nextTick = now + TICK_SPACING_NANOS;
            add(null, now);
        }

        /**
         * Records an event now and draws it as a marble with the given label.
         *
         * @param text the label of the marble
         */
        void event(String text) {
            countOne();
            add(text, System.nanoTime());
        }

        /**
         * Starts a span now; it grows until {@link #finish(Mark, Outcome)} ends it.
         *
         * @param text the label of the marble that ends the span
         * @return the span
         */
        Mark begin(String text) {
            return add(text, System.nanoTime());
        }

        /**
         * Ends a span now and puts a marble at its end. A delivered result counts toward the lane's total.
         *
         * @param span    the span, as {@link #begin(String)} returned it
         * @param outcome how the work ended
         */
        void finish(Mark span, Outcome outcome) {
            span.end = System.nanoTime();
            span.setOutcome(outcome);
            span.tip.setVisible(true);
            if (outcome == Outcome.DONE) {
                countOne();
            }
        }

        private void countOne() {
            total++;
            count.setText(String.valueOf(total));
        }

        private Mark add(String text, long now) {
            Mark mark = spare.isEmpty() ? createMark() : spare.pop();
            mark.start = now;
            mark.end = kind == Kind.SPAN ? Mark.OPEN : now;
            mark.setOutcome(null);
            Label label = kind == Kind.SPAN ? mark.tip : kind == Kind.MARBLE ? (Label) mark.node : null;
            if (label != null) {
                label.setText(text);
            }
            // Off the right edge until the next frame puts it in place.
            mark.node.relocate(track.getWidth(), 0.0);
            mark.node.setVisible(true);
            if (mark.tip != null) {
                mark.tip.setVisible(false);
            }
            marks.add(mark);
            startTimer();
            return mark;
        }

        private Mark createMark() {
            Region node = switch (kind) {
                case TICK -> region("tick");
                case DOT -> region("dot");
                case MARBLE -> marble();
                case SPAN -> region("span");
            };
            Label tip = kind == Kind.SPAN ? marble() : null;
            if (tip != null) {
                // Above every span, so a later span never crosses an earlier marble.
                tip.setViewOrder(-1.0);
            }
            return new Mark(node, tip);
        }

        private Region region(String styleClass) {
            Region region = new Region();
            region.getStyleClass().add(styleClass);
            return place(region);
        }

        private Label marble() {
            Label marble = new Label();
            marble.getStyleClass().add("marble");
            marble.setTextOverrun(OverrunStyle.CLIP);
            return place(marble);
        }

        private <T extends Region> T place(T node) {
            node.setManaged(false);
            track.getChildren().add(node);
            node.applyCss();
            return node;
        }

        // Returns whether marks are still on the lane.
        private boolean update(long now) {
            double width = track.getWidth();
            double height = track.getHeight();
            double scale = width / windowNanos;
            for (Iterator<Mark> it = marks.iterator(); it.hasNext(); ) {
                Mark mark = it.next();
                double right = mark.end == Mark.OPEN ? width : width - (now - mark.end) * scale;
                double reach = right + (mark.tip == null ? mark.node.prefWidth(-1) : mark.tip.prefWidth(-1)) / 2.0;
                if (reach < 0.0) {
                    mark.node.setVisible(false);
                    if (mark.tip != null) {
                        mark.tip.setVisible(false);
                    }
                    it.remove();
                    spare.push(mark);
                    continue;
                }
                double opacity = Math.min(1.0, Math.max(0.0, reach / FADE_WIDTH));
                if (kind == Kind.SPAN) {
                    double left = width - (now - mark.start) * scale;
                    double spanHeight = mark.node.prefHeight(-1);
                    mark.node.resizeRelocate(Math.round(left), Math.round((height - spanHeight) / 2.0),
                            Math.max(Math.round(right - left), 1.0), spanHeight);
                    center(mark.tip, right, height);
                    mark.tip.setOpacity(opacity);
                } else {
                    center(mark.node, right, height);
                }
                mark.node.setOpacity(opacity);
            }
            return !marks.isEmpty();
        }

        private void center(Region node, double x, double height) {
            double w = node.prefWidth(-1);
            double h = node.prefHeight(-1);
            node.resizeRelocate(Math.round(x - w / 2.0), Math.round((height - h) / 2.0), w, h);
        }
    }

    /**
     * A mark on a lane. A span's end is {@link #OPEN} while its work runs, and its tip is the marble that shows
     * how it ended.
     */
    static final class Mark {

        private static final long OPEN = Long.MIN_VALUE;

        private final Region node;
        private final Label tip;
        private long start;
        private long end;

        private Mark(Region node, Label tip) {
            this.node = node;
            this.tip = tip;
        }

        private void setOutcome(Outcome outcome) {
            for (Region part : tip == null ? List.of(node) : List.of(node, tip)) {
                part.pseudoClassStateChanged(DONE, outcome == Outcome.DONE);
                part.pseudoClassStateChanged(CANCELLED, outcome == Outcome.CANCELLED);
            }
        }
    }
}
