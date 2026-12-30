package io.github.leewyatt.rxcontrols.internal.chart;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The categories along a chart and how they move: a live window slides on, and a list that
 * grows or shrinks is drawn closer together or farther apart.
 */
final class CategoryTrack {

    private static final int OVERHANG_ROUNDS = 4;

    /** The names below or beside the chart. */
    final CategoryLabels labels = new CategoryLabels();

    private final Tween slide = new Tween(0.0);
    private final Tween span = new Tween(0.0);
    private final Tween pad = new Tween(0.5);
    private List<String> names = new ArrayList<>();
    private List<String> nextNames = new ArrayList<>();
    private List<String> leadNames = new ArrayList<>();
    private int count;
    private int nextCount;
    private int lead;
    private int shift;
    private int origin;

    // ==================== Data ====================

    /**
     * Reads the categories.
     *
     * @param categories the names, may be empty
     * @param values     the number of values of the longest series, which counts without names
     * @return whether anything differs from the current target
     */
    boolean aim(List<String> categories, int values) {
        nextNames = new ArrayList<>(categories);
        nextCount = nextNames.isEmpty() ? values : nextNames.size();
        shift = findShift(names, nextNames);
        labels.measure(nextNames);
        return shift > 0 | span.aim(nextCount);
    }

    /** Aims at the room before the first and behind the last category, in categories. */
    boolean aimPad(double value) {
        return pad.aim(value);
    }

    /** Takes over names that differ without anything to move. */
    void takeNames() {
        names = nextNames;
    }

    /** The number of categories as last read. */
    int nextCount() {
        return nextCount;
    }

    /** The number of categories. */
    int count() {
        return count;
    }

    /** How many categories that have left the data are still moving out. */
    int lead() {
        return lead;
    }

    /** How many categories left the data since the last commit. */
    int shift() {
        return shift;
    }

    /** How many categories will be moving out after a commit. */
    int nextLead(double progress) {
        return names.isEmpty() ? 0 : Math.min(lead + shift, (int) Math.ceil(slide.at(progress) + shift));
    }

    /** The name of a category, or {@code null} without one. */
    String name(int index) {
        return index < names.size() ? names.get(index) : null;
    }

    /**
     * Finds by how many categories a moving window went on.
     *
     * @return the number of categories that left at the start, 0 if the lists are not such windows
     */
    static int findShift(List<String> former, List<String> next) {
        if (next.isEmpty() || former.isEmpty() || former.equals(next)) {
            return 0;
        }
        for (int shift = 0; shift < former.size(); shift++) {
            int common = Math.min(former.size() - shift, next.size());
            if (former.subList(shift, shift + common).equals(next.subList(0, common))) {
                // Another order of the same names may begin with the last one, too.
                boolean moved = common * 2 >= next.size()
                        || Collections.disjoint(former, next.subList(common, next.size()));
                return moved ? shift : 0;
            }
        }
        return 0;
    }

    /** Starts towards what was read last. */
    void commit(double progress) {
        double slideNow = slide.at(progress);
        int newLead = nextLead(progress);
        List<String> shown = new ArrayList<>(leadNames);
        shown.addAll(names);
        leadNames = names.isEmpty() ? new ArrayList<>()
                : new ArrayList<>(shown.subList(lead + shift - newLead, lead + shift));
        slide.commit(progress);
        slide.startFrom(slideNow + shift);
        span.commit(progress);
        pad.commit(progress);
        if (count == 0) {
            arrive();
        }
        origin += shift;
        shift = 0;
        lead = newLead;
        names = nextNames;
        count = nextCount;
    }

    /** Puts the categories where they are heading for. */
    void arrive() {
        slide.startFrom(0.0);
        span.startFrom(span.target());
        pad.startFrom(pad.target());
    }

    /**
     * Drops the categories that have moved out.
     *
     * @return whether there were any
     */
    boolean dropLead() {
        boolean any = lead > 0;
        leadNames = new ArrayList<>();
        lead = 0;
        return any;
    }

    // ==================== Drawing ====================

    /** Tells a frame how the categories are spread. */
    void measure(CartesianFrame frame, double progress) {
        frame.slide = slide.at(progress);
        frame.span = span.at(progress);
        frame.pad = pad.at(progress);
    }

    /** Whether the categories are on their way to other places. */
    boolean isMoving(CartesianFrame frame) {
        return frame.slide != 0.0 || frame.span != span.target();
    }

    /**
     * Gives the categories the width of a frame, less what the names need at both sides.
     *
     * @param frame the frame
     * @param width the whole width
     * @param left  the room to keep at the left
     * @param right the room to keep at the right
     * @param named whether the names show
     */
    void spread(CartesianFrame frame, double width, double left, double right, boolean named) {
        frame.left = left;
        frame.width = Math.max(0.0, width - left - right);
        double nameWidth = named ? labels.nameWidth() : 0.0;
        // Half of the first and the last name may be wider than the room around their categories. More
        // room for them moves the categories closer together, a little less with each round.
        for (int i = 0; i < OVERHANG_ROUNDS; i++) {
            double overhang = Math.min(nameWidth / 2.0 - frame.pad * frame.step(), width / 4.0);
            frame.left = Math.max(left, overhang);
            frame.width = Math.max(0.0, width - frame.left - Math.max(right, overhang));
        }
    }

    /** Places the names. */
    void placeLabels(CartesianFrame frame, boolean named) {
        if (named && !names.isEmpty()) {
            labels.place(frame, index -> index < 0 ? leadNames.get(lead + index) : names.get(index), -lead, count,
                    origin);
        } else {
            labels.hideAll();
        }
    }

    /** The category nearest to a position, or {@code -1} without categories. */
    int nearest(CartesianFrame frame, double position) {
        return Math.min(count - 1, Math.max(0, (int) Math.round(frame.index(position))));
    }
}
