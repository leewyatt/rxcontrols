package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.chart.RXCartesianChart;
import io.github.leewyatt.rxcontrols.chart.RXChordChart;
import io.github.leewyatt.rxcontrols.chart.RXDonutChart;
import io.github.leewyatt.rxcontrols.chart.RXFunnelChart;
import io.github.leewyatt.rxcontrols.chart.RXGauge;
import io.github.leewyatt.rxcontrols.chart.RXRadialBarChart;
import io.github.leewyatt.rxcontrols.chart.RXSparkline;
import io.github.leewyatt.rxcontrols.layout.RXBox;
import io.github.leewyatt.rxcontrols.layout.RXDashboardPane;
import io.github.leewyatt.rxcontrols.layout.RXFlowPane;
import io.github.leewyatt.rxcontrols.layout.RXFormPane;
import io.github.leewyatt.rxcontrols.layout.RXMasonryPane;
import io.github.leewyatt.rxcontrols.layout.RXRow;
import io.github.leewyatt.rxcontrols.layout.RXTilePane;
import javafx.application.Platform;
import javafx.css.CssMetaData;
import javafx.css.Styleable;
import javafx.geometry.HPos;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests that every styleable property copied from a native JavaFX property (same name,
 * type and meaning) is styled under the JavaFX {@code -fx-} name, that the old
 * {@code -rx-} name is gone, and that no control lists the same CSS name twice. Properties
 * named like a JavaFX one but with a different meaning keep the {@code -rx-} name.
 */
public class NativeCssPropertyNamesTest {

    // A boolean case flips whatever value the control has before the inline style.
    private static final String FLIP = "flip";
    private static final double SIZE = 17.5;

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException ex) {
            latch.countDown();
        }
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("JavaFX toolkit did not start");
        }
    }

    static Stream<Arguments> cases() {
        Supplier<Node> box = RXBox::new;
        Supplier<Node> flowPane = RXFlowPane::new;
        Supplier<Node> masonryPane = RXMasonryPane::new;
        Supplier<Node> tilePane = RXTilePane::new;
        Supplier<Node> row = RXRow::new;
        Supplier<Node> dashboardPane = RXDashboardPane::new;
        Supplier<Node> formPane = RXFormPane::new;
        Supplier<Node> masonryView = RXMasonryView::new;
        Supplier<Node> tileView = RXTileView::new;
        Supplier<Node> chipSet = RXChipSet::new;
        Supplier<Node> chipInput = RXChipInput::new;
        Supplier<Node> progress = RXCircularProgressIndicator::new;
        Supplier<Node> sidebar = RXSidebar::new;
        return Stream.of(
                Arguments.of("RXBox", box, "alignment", "bottom-right", Pos.BOTTOM_RIGHT),
                Arguments.of("RXBox", box, "orientation", "vertical", Orientation.VERTICAL),
                Arguments.of("RXBox", box, "spacing", "17.5", SIZE),
                Arguments.of("RXFlowPane", flowPane, "orientation", "vertical", Orientation.VERTICAL),
                Arguments.of("RXFlowPane", flowPane, "hgap", "17.5", SIZE),
                Arguments.of("RXFlowPane", flowPane, "vgap", "17.5", SIZE),
                Arguments.of("RXFlowPane", flowPane, "column-halignment", "right", HPos.RIGHT),
                Arguments.of("RXFlowPane", flowPane, "row-valignment", "bottom", VPos.BOTTOM),
                Arguments.of("RXFlowPane", flowPane, "animated", FLIP, null),
                Arguments.of("RXMasonryPane", masonryPane, "alignment", "bottom-right", Pos.BOTTOM_RIGHT),
                Arguments.of("RXMasonryPane", masonryPane, "hgap", "17.5", SIZE),
                Arguments.of("RXMasonryPane", masonryPane, "vgap", "17.5", SIZE),
                Arguments.of("RXMasonryPane", masonryPane, "pref-columns", "7", 7.0),
                Arguments.of("RXMasonryPane", masonryPane, "animated", FLIP, null),
                Arguments.of("RXTilePane", tilePane, "hgap", "17.5", SIZE),
                Arguments.of("RXTilePane", tilePane, "vgap", "17.5", SIZE),
                Arguments.of("RXTilePane", tilePane, "pref-columns", "7", 7.0),
                Arguments.of("RXTilePane", tilePane, "pref-tile-width", "17.5", SIZE),
                Arguments.of("RXTilePane", tilePane, "pref-tile-height", "17.5", SIZE),
                Arguments.of("RXTilePane", tilePane, "tile-alignment", "bottom-right", Pos.BOTTOM_RIGHT),
                Arguments.of("RXTilePane", tilePane, "animated", FLIP, null),
                Arguments.of("RXRow", row, "hgap", "17.5", SIZE),
                Arguments.of("RXRow", row, "vgap", "17.5", SIZE),
                Arguments.of("RXRow", row, "animated", FLIP, null),
                Arguments.of("RXDashboardPane", dashboardPane, "hgap", "17.5", SIZE),
                Arguments.of("RXDashboardPane", dashboardPane, "vgap", "17.5", SIZE),
                Arguments.of("RXDashboardPane", dashboardPane, "animated", FLIP, null),
                Arguments.of("RXFormPane", formPane, "hgap", "17.5", SIZE),
                Arguments.of("RXFormPane", formPane, "vgap", "17.5", SIZE),
                Arguments.of("RXMasonryView", masonryView, "hgap", "17.5", SIZE),
                Arguments.of("RXMasonryView", masonryView, "vgap", "17.5", SIZE),
                Arguments.of("RXMasonryView", masonryView, "pref-columns", "7", 7.0),
                Arguments.of("RXMasonryView", masonryView, "animated", FLIP, null),
                Arguments.of("RXTileView", tileView, "hgap", "17.5", SIZE),
                Arguments.of("RXTileView", tileView, "vgap", "17.5", SIZE),
                Arguments.of("RXTileView", tileView, "pref-columns", "7", 7.0),
                Arguments.of("RXTileView", tileView, "animated", FLIP, null),
                Arguments.of("RXChipSet", chipSet, "hgap", "17.5", SIZE),
                Arguments.of("RXChipSet", chipSet, "vgap", "17.5", SIZE),
                Arguments.of("RXChipInput", chipInput, "hgap", "17.5", SIZE),
                Arguments.of("RXChipInput", chipInput, "vgap", "17.5", SIZE),
                Arguments.of("RXListView", (Supplier<Node>) RXListView::new, "fixed-cell-size", "17.5", SIZE),
                Arguments.of("RXTreeView", (Supplier<Node>) RXTreeView::new, "fixed-cell-size", "17.5", SIZE),
                Arguments.of("RXTableView", (Supplier<Node>) RXTableView::new, "fixed-cell-size", "17.5", SIZE),
                Arguments.of("RXTreeView", (Supplier<Node>) RXTreeView::new, "animated", FLIP, null),
                Arguments.of("RXHierarchyView", (Supplier<Node>) RXHierarchyView::new, "animated", FLIP, null),
                Arguments.of("RXTreeCell", (Supplier<Node>) RXTreeCell::new, "indent", "17.5", SIZE),
                Arguments.of("RXTextView", (Supplier<Node>) RXTextView::new, "text-fill", "red", Color.RED),
                Arguments.of("RXHighlightTextView", (Supplier<Node>) RXHighlightTextView::new, "text-fill", "red",
                        Color.RED),
                Arguments.of("RXNumberFlow", (Supplier<Node>) RXNumberFlow::new, "text-fill", "red", Color.RED),
                Arguments.of("RXNumberFlow", (Supplier<Node>) RXNumberFlow::new, "alignment", "bottom-right",
                        Pos.BOTTOM_RIGHT),
                Arguments.of("RXNumberFlow", (Supplier<Node>) RXNumberFlow::new, "animated", FLIP, null),
                Arguments.of("RXNumberSpinner", (Supplier<Node>) RXNumberSpinner::new, "initial-delay", "70ms",
                        Duration.millis(70.0)),
                Arguments.of("RXNumberSpinner", (Supplier<Node>) RXNumberSpinner::new, "repeat-delay", "70ms",
                        Duration.millis(70.0)),
                Arguments.of("RXNumberSpinner", (Supplier<Node>) RXNumberSpinner::new, "animated", FLIP, null),
                Arguments.of("RXAvatar", (Supplier<Node>) RXAvatar::new, "arc-width", "17.5", SIZE),
                Arguments.of("RXAvatar", (Supplier<Node>) RXAvatar::new, "arc-height", "17.5", SIZE),
                Arguments.of("RXCircularProgressIndicator", progress, "stroke-line-cap", "square",
                        StrokeLineCap.SQUARE),
                Arguments.of("RXCircularProgressIndicator", progress, "start-angle", "17.5", SIZE),
                Arguments.of("RXCircularProgressIndicator", progress, "clockwise", FLIP, null),
                Arguments.of("RXBarSpinner", (Supplier<Node>) RXBarSpinner::new, "bar-gap", "17.5", SIZE),
                Arguments.of("RXSidebar", sidebar, "indent", "17.5", SIZE),
                Arguments.of("RXSidebar", sidebar, "animated", FLIP, null),
                Arguments.of("RXTitledPane", (Supplier<Node>) RXTitledPane::new, "animated", FLIP, null),
                Arguments.of("RXDialog", (Supplier<Node>) RXDialog::new, "animated", FLIP, null),
                Arguments.of("RXDrawerPane", (Supplier<Node>) RXDrawerPane::new, "animated", FLIP, null),
                Arguments.of("RXTour", (Supplier<Node>) RXTour::new, "animated", FLIP, null),
                Arguments.of("RXSnackbarHost", (Supplier<Node>) RXSnackbarHost::new, "animated", FLIP, null),
                Arguments.of("RXNavigationMenu", (Supplier<Node>) RXNavigationMenu::new, "animated", FLIP, null),
                Arguments.of("RXStatePane", (Supplier<Node>) RXStatePane::new, "animated", FLIP, null),
                Arguments.of("RXBadge", (Supplier<Node>) RXBadge::new, "animated", FLIP, null),
                Arguments.of("RXSlider", (Supplier<Node>) RXSlider::new, "animated", FLIP, null),
                Arguments.of("RXRangeSlider", (Supplier<Node>) RXRangeSlider::new, "animated", FLIP, null),
                Arguments.of("RXMaterialTextField", (Supplier<Node>) RXMaterialTextField::new,
                        "animated", FLIP, null),
                Arguments.of("RXMaterialPasswordField", (Supplier<Node>) RXMaterialPasswordField::new,
                        "animated", FLIP, null),
                Arguments.of("RXMaterialIntegerField", (Supplier<Node>) RXMaterialIntegerField::new,
                        "animated", FLIP, null),
                Arguments.of("RXReactionButton", (Supplier<Node>) RXReactionButton::new, "animated", FLIP, null),
                Arguments.of("RXFileUploadView", (Supplier<Node>) RXFileUploadView::new, "animated", FLIP, null),
                Arguments.of("RXKanbanView", (Supplier<Node>) RXKanbanView::new, "animated", FLIP, null),
                Arguments.of("RXDonutChart", (Supplier<Node>) RXDonutChart::new, "start-angle", "17.5", SIZE),
                Arguments.of("RXDonutChart", (Supplier<Node>) RXDonutChart::new, "clockwise", FLIP, null),
                Arguments.of("RXChordChart", (Supplier<Node>) RXChordChart::new, "start-angle", "17.5", SIZE),
                Arguments.of("RXRadialBarChart", (Supplier<Node>) RXRadialBarChart::new, "bar-gap", "17.5", SIZE),
                Arguments.of("RXCartesianChart", (Supplier<Node>) RXCartesianChart::new, "orientation", "horizontal",
                        Orientation.HORIZONTAL),
                Arguments.of("RXCartesianChart", (Supplier<Node>) RXCartesianChart::new, "bar-gap", "17.5", SIZE),
                Arguments.of("RXFunnelChart", (Supplier<Node>) RXFunnelChart::new, "orientation", "horizontal",
                        Orientation.HORIZONTAL),
                Arguments.of("RXSparkline", (Supplier<Node>) RXSparkline::new, "animated", FLIP, null),
                Arguments.of("RXGauge", (Supplier<Node>) RXGauge::new, "animated", FLIP, null));
    }

    /** Verifies the {@code -fx-} name reaches the property and the {@code -rx-} name is gone. */
    @ParameterizedTest(name = "{0} -fx-{2}")
    @MethodSource("cases")
    public void nativeNameStylesTheProperty(String type, Supplier<Node> factory, String name,
                                            String value, Object expected) throws Exception {
        runOnFx(() -> {
            Node node = factory.get();
            StackPane root = new StackPane(node);
            new Scene(root, 300, 200);
            root.applyCss();

            CssMetaData<? extends Styleable, ?> meta = find(node, "-fx-" + name);
            assertNotNull(meta, type + " has no -fx-" + name);
            assertTrue(find(node, "-rx-" + name) == null, type + " still lists -rx-" + name);

            Object before = valueOf(meta, node);
            String css = FLIP.equals(value) ? String.valueOf(!((Boolean) before)) : value;
            Object target = FLIP.equals(value) ? !((Boolean) before) : expected;
            assertFalse(same(before, target), type + " -fx-" + name + " already holds " + before);

            node.setStyle("-fx-" + name + ": " + css + ";");
            root.applyCss();
            assertTrue(same(valueOf(meta, node), target),
                    type + " -fx-" + name + ": expected " + target + " but was " + valueOf(meta, node));
        });
    }

    /** Verifies no control lists one CSS name twice after the rename. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("types")
    public void cssNamesAreUnique(String type, Supplier<Node> factory) throws Exception {
        runOnFx(() -> {
            Node node = factory.get();
            Set<String> seen = new HashSet<>();
            for (CssMetaData<? extends Styleable, ?> meta : node.getCssMetaData()) {
                assertTrue(seen.add(meta.getProperty()), type + " lists " + meta.getProperty() + " twice");
            }
        });
    }

    /** Verifies the look-alike properties whose meaning differs from JavaFX keep the {@code -rx-} name. */
    @ParameterizedTest(name = "{0} -rx-{1}")
    @MethodSource("keptNames")
    public void differentMeaningKeepsRxName(String type, String name, Supplier<Node> factory) throws Exception {
        runOnFx(() -> {
            Node node = factory.get();
            assertNotNull(find(node, "-rx-" + name), type + " lost -rx-" + name);
            assertTrue(find(node, "-fx-" + name) == null, type + " lists -fx-" + name);
        });
    }

    /**
     * Verifies a property named like a JavaFX one but laid out differently is styled only
     * under its {@code -rx-} name: the {@code -fx-} declaration leaves it unchanged.
     */
    @ParameterizedTest(name = "{0} -rx-{2}")
    @MethodSource("rxCases")
    public void differentLayoutUsesRxNameOnly(String type, Supplier<Node> factory, String name,
                                              String value, Object expected) throws Exception {
        runOnFx(() -> {
            Node node = factory.get();
            StackPane root = new StackPane(node);
            new Scene(root, 300, 200);
            root.applyCss();

            CssMetaData<? extends Styleable, ?> meta = find(node, "-rx-" + name);
            assertNotNull(meta, type + " has no -rx-" + name);
            assertTrue(find(node, "-fx-" + name) == null, type + " lists -fx-" + name);

            Object before = valueOf(meta, node);
            assertFalse(same(before, expected), type + " -rx-" + name + " already holds " + before);

            node.setStyle("-fx-" + name + ": " + value + ";");
            root.applyCss();
            assertTrue(same(valueOf(meta, node), before),
                    type + " -fx-" + name + " changed the property to " + valueOf(meta, node));

            node.setStyle("-rx-" + name + ": " + value + ";");
            root.applyCss();
            assertTrue(same(valueOf(meta, node), expected),
                    type + " -rx-" + name + ": expected " + expected + " but was " + valueOf(meta, node));
        });
    }

    // FlowPane aligns each run on the main axis, RXFlowPane (and the chip set built on it)
    // aligns the whole block once; RXMasonryView ignores the vertical component; TabPane
    // clamps the tab's content width before adding padding, RXTabPane clamps the whole tab.
    static Stream<Arguments> rxCases() {
        return Stream.of(
                Arguments.of("RXFlowPane", (Supplier<Node>) RXFlowPane::new, "alignment", "bottom-right",
                        Pos.BOTTOM_RIGHT),
                Arguments.of("RXChipSet", (Supplier<Node>) RXChipSet::new, "alignment", "bottom-right",
                        Pos.BOTTOM_RIGHT),
                Arguments.of("RXMasonryView", (Supplier<Node>) RXMasonryView::new, "alignment", "bottom-right",
                        Pos.BOTTOM_RIGHT),
                Arguments.of("RXTabPane", (Supplier<Node>) RXTabPane::new, "tab-min-width", "17.5", SIZE),
                Arguments.of("RXTabPane", (Supplier<Node>) RXTabPane::new, "tab-max-width", "17.5", SIZE));
    }

    static Stream<Arguments> types() {
        Map<String, Supplier<?>> byType = new LinkedHashMap<>();
        Stream.concat(cases(), rxCases()).forEach(arguments ->
                byType.putIfAbsent((String) arguments.get()[0], (Supplier<?>) arguments.get()[1]));
        return byType.entrySet().stream().map(entry -> Arguments.of(entry.getKey(), entry.getValue()));
    }

    static Stream<Arguments> keptNames() {
        return Stream.of(
                Arguments.of("RXCascaderView", "fixed-cell-size", (Supplier<Node>) RXCascaderView::new),
                Arguments.of("RXTileView", "pref-tile-width", (Supplier<Node>) RXTileView::new),
                Arguments.of("RXTileView", "pref-tile-height", (Supplier<Node>) RXTileView::new));
    }

    private static CssMetaData<? extends Styleable, ?> find(Node node, String property) {
        List<CssMetaData<? extends Styleable, ?>> all = node.getCssMetaData();
        return all.stream().filter(meta -> meta.getProperty().equals(property)).findFirst().orElse(null);
    }

    @SuppressWarnings("unchecked")
    private static Object valueOf(CssMetaData<? extends Styleable, ?> meta, Node node) {
        return ((CssMetaData<Styleable, ?>) meta).getStyleableProperty(node).getValue();
    }

    private static boolean same(Object actual, Object expected) {
        if (actual instanceof Number && expected instanceof Number) {
            return Math.abs(((Number) actual).doubleValue() - ((Number) expected).doubleValue()) < 1.0e-9;
        }
        return Objects.equals(actual, expected);
    }

    private static void runOnFx(Runnable action) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> error = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable throwable) {
                error.set(throwable);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(30, TimeUnit.SECONDS)) {
            throw new AssertionError("FX action timed out");
        }
        if (error.get() != null) {
            throw new AssertionError(error.get());
        }
    }
}
