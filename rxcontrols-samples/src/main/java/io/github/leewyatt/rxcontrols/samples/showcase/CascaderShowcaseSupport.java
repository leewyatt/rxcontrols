package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.RXCascader;
import io.github.leewyatt.rxcontrols.RXCascaderCell;
import io.github.leewyatt.rxcontrols.RXCascaderItem;
import io.github.leewyatt.rxcontrols.RXCascaderPath;
import io.github.leewyatt.rxcontrols.RXCascaderView;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.util.StringConverter;

import java.util.List;
import java.util.StringJoiner;
import java.util.function.Function;

/**
 * Shared sample data and presentation helpers for the cascader showcases.
 */
final class CascaderShowcaseSupport {

    static final String SEPARATOR = " / ";

    private CascaderShowcaseSupport() {
    }

    // ==================== Readout ====================

    static String describeSelection(RXCascader<CascaderOption> cascader) {
        return describeSelection(
                cascader.getSelectionMode(),
                cascader.getCheckedPaths(),
                cascader.getSelectedPath(),
                cascader.getConverter());
    }

    static String describeSelection(RXCascaderView<CascaderOption> view) {
        return describeSelection(
                view.getSelectionMode(),
                view.getCheckedPaths(),
                view.getSelectedPath(),
                view.getConverter());
    }

    private static String describeSelection(
            SelectionMode mode,
            List<RXCascaderPath<CascaderOption>> checked,
            RXCascaderPath<CascaderOption> selected,
            StringConverter<CascaderOption> converter) {
        if (mode == SelectionMode.MULTIPLE) {
            if (checked.isEmpty()) {
                return "checked: (none)";
            }
            StringJoiner joiner = new StringJoiner("\n");
            for (RXCascaderPath<CascaderOption> path : checked) {
                joiner.add("- " + String.join(SEPARATOR, pathTexts(converter, path)));
            }
            return "checked (" + checked.size() + "):\n" + joiner;
        }
        if (selected == null) {
            return "selected: (none)";
        }
        return "selected: " + String.join(SEPARATOR, pathTexts(converter, selected));
    }

    static List<String> pathTexts(
            StringConverter<CascaderOption> converter,
            RXCascaderPath<CascaderOption> path) {
        return path.getValues().stream()
                .map(value -> displayText(converter, value))
                .toList();
    }

    private static String displayText(StringConverter<CascaderOption> converter, CascaderOption value) {
        if (value == null) {
            return "";
        }
        String text = converter == null ? String.valueOf(value) : converter.toString(value);
        return text == null ? "" : text;
    }

    /**
     * Wraps a one-way display function as a converter; the cascader never calls
     * {@code fromString}.
     */
    static StringConverter<CascaderOption> displayConverter(Function<CascaderOption, String> toText) {
        return new StringConverter<>() {
            @Override
            public String toString(CascaderOption value) {
                return toText.apply(value);
            }

            @Override
            public CascaderOption fromString(String text) {
                return null;
            }
        };
    }

    // ==================== Sample data ====================

    static List<RXCascaderItem<CascaderOption>> sampleOptions() {
        RXCascaderItem<CascaderOption> china = item("china", "China");
        china.getChildren().setAll(List.of(
                item("shanghai", "Shanghai"),
                item("hangzhou", "Hangzhou")));

        RXCascaderItem<CascaderOption> india = item("india", "India");
        india.getChildren().setAll(List.of(
                item("new-delhi", "New Delhi"),
                item("mumbai", "Mumbai")));

        RXCascaderItem<CascaderOption> japan = item("japan", "Japan");
        japan.getChildren().setAll(List.of(
                item("tokyo", "Tokyo"),
                item("osaka", "Osaka")));

        RXCascaderItem<CascaderOption> asia = item("asia", "Asia");
        asia.getChildren().setAll(List.of(china, india, japan));

        RXCascaderItem<CascaderOption> germany = item("germany", "Germany");
        germany.getChildren().setAll(List.of(
                item("berlin", "Berlin"),
                item("munich", "Munich")));

        RXCascaderItem<CascaderOption> europe = item("europe", "Europe");
        europe.getChildren().setAll(List.of(germany));

        RXCascaderItem<CascaderOption> seattle = item("seattle", "Seattle (full)");
        seattle.setDisable(true);

        RXCascaderItem<CascaderOption> unitedStates = item("united-states", "United States");
        unitedStates.getChildren().setAll(List.of(
                item("new-york", "New York"),
                item("san-francisco", "San Francisco"),
                seattle));

        RXCascaderItem<CascaderOption> northAmerica = item("north-america", "North America");
        northAmerica.getChildren().setAll(List.of(unitedStates));

        return List.of(asia, europe, northAmerica);
    }

    static List<RXCascaderItem<CascaderOption>> lazyRoots() {
        return List.of(item("source", "Remote Source"));
    }

    static RXCascaderItem<CascaderOption> item(String id, String label) {
        return new RXCascaderItem<>(new CascaderOption(id, label));
    }

    static RXCascaderItem<CascaderOption> leaf(String id, String label) {
        RXCascaderItem<CascaderOption> leaf = item(id, label);
        leaf.setLeafHint(true);
        return leaf;
    }

    // ==================== Custom cell ====================

    /**
     * Cell that overrides only the content area with a colored dot plus item text.
     *
     * @param <T> application value type
     */
    static final class DotCell<T> extends RXCascaderCell<T> {

        private final HBox box;
        private final Label label;

        DotCell(RXCascaderView<T> view) {
            super(view);
            Region dot = new Region();
            dot.getStyleClass().add("demo-cell-dot");
            dot.setMinSize(8.0, 8.0);
            dot.setPrefSize(8.0, 8.0);
            dot.setMaxSize(8.0, 8.0);
            label = new Label();
            box = new HBox(8.0, dot, label);
            box.setAlignment(Pos.CENTER_LEFT);
        }

        @Override
        protected Node createContent(RXCascaderItem<T> item) {
            if (item == null) {
                return null;
            }
            label.setText(getDisplayText(item.getValue()));
            return box;
        }
    }
}
