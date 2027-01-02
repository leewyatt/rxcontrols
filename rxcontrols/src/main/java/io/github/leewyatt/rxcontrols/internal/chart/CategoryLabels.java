package io.github.leewyatt.rxcontrols.internal.chart;

import javafx.scene.Group;
import javafx.scene.control.Label;

import java.util.List;
import java.util.function.IntFunction;

/**
 * The names of the categories along a chart. Where they do not all have room, every second one
 * is left out, every third, and so on.
 */
final class CategoryLabels extends Group {

    /** The distance of the names from the chart. */
    static final double GAP = 8.0;

    /** The least distance of two names. */
    private static final double DISTANCE = 12.0;

    /** The least distance of two categories that the choice of the names is worked out for. */
    private static final double MIN_STEP = 1e-3;

    private final Label sizer = new Label();
    private List<String> measured = List.of();

    CategoryLabels() {
        setAutoSizeChildren(false);
        sizer.getStyleClass().add("category-label");
        sizer.setVisible(false);
        getChildren().add(sizer);
    }

    /** Leaves the widest name in the label that all names get their room from. */
    void measure(List<String> names) {
        if (!names.equals(measured)) {
            measured = List.copyOf(names.stream().map(name -> name == null ? "" : name).toList());
            sizer.setText(ChartTexts.widest(names, name -> {
                sizer.setText(name);
                return sizer.prefWidth(-1.0);
            }));
        }
    }

    /** The width of the widest name, 0 without names. */
    double nameWidth() {
        return sizer.getText().isEmpty() ? 0.0 : Math.ceil(sizer.prefWidth(-1.0));
    }

    /** The height of a name, 0 without names. */
    double nameHeight() {
        return sizer.getText().isEmpty() ? 0.0 : Math.ceil(sizer.prefHeight(-1.0));
    }

    /**
     * Places the names.
     *
     * @param frame  the frame
     * @param names  gives the name of a category
     * @param first  the first category, negative for those that are moving out
     * @param count  the number of categories that are in the data
     * @param origin the number of categories that have left the data, so that the same names stay
     */
    void place(CartesianFrame frame, IntFunction<String> names, int first, int count, int origin) {
        double size = frame.horizontal ? sizer.prefHeight(-1.0) : sizer.prefWidth(-1.0) + DISTANCE;
        int every = Math.max(1, (int) Math.ceil(size / Math.max(MIN_STEP, frame.step()) - 0.01));
        int used = 1;
        for (int i = first; i < count; i++) {
            if (Math.floorMod(origin + i, every) != 0) {
                continue;
            }
            double position = frame.category(i);
            double beyond = Math.max(frame.categoryStart() - position,
                    position - frame.categoryStart() - frame.categoryLength());
            if (beyond > frame.step()) {
                continue;
            }
            place(frame, label(used++), names.apply(i), position,
                    Math.max(every * frame.step(), frame.width / Math.max(1, count)),
                    1.0 - Math.max(0.0, beyond / frame.step()) * 2.0);
        }
        hide(used);
    }

    /** Hides all names. */
    void hideAll() {
        hide(1);
    }

    private void hide(int from) {
        for (int i = from; i < getChildren().size(); i++) {
            getChildren().get(i).setVisible(false);
        }
    }

    private Label label(int position) {
        while (getChildren().size() <= position) {
            Label created = new Label();
            created.getStyleClass().add("category-label");
            getChildren().add(created);
            created.applyCss();
        }
        return (Label) getChildren().get(position);
    }

    private static void place(CartesianFrame frame, Label label, String name, double c, double room, double opacity) {
        label.setText(name);
        label.setVisible(true);
        label.setOpacity(Math.max(0.0, Math.min(1.0, opacity)));
        double height = label.prefHeight(-1.0);
        double end = frame.left - frame.lowRoom - GAP;
        double width = Math.min(frame.horizontal ? end : room, Math.ceil(label.prefWidth(-1.0)));
        if (frame.horizontal) {
            label.resizeRelocate(end - width, label.snapPositionY(c - height / 2.0), width, height);
        } else {
            label.resizeRelocate(c - width / 2.0, frame.top + frame.height + frame.lowRoom + GAP, width, height);
        }
    }
}
