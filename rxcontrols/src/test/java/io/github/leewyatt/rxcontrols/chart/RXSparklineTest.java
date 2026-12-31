package io.github.leewyatt.rxcontrols.chart;

import io.github.leewyatt.rxcontrols.PulseTestSupport;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.PathElement;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Verifies the course, the range, the points and the updates of a sparkline. */
public class RXSparklineTest {

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    private static RXSparkline sparkline(RXSparkline.Type type, Number... values) {
        RXSparkline sparkline = new RXSparkline(values);
        sparkline.setType(type);
        sparkline.setLastPointVisible(false);
        sparkline.setMaxSize(105.0, 25.0);
        ChartTestSupport.place(sparkline, 105.0, 25.0);
        return sparkline;
    }

    private static List<PathElement> elements(RXSparkline sparkline, String part) {
        return ((Path) sparkline.lookup(part)).getElements();
    }

    /** The bounds of the line itself, without its stroke. */
    private static Bounds course(RXSparkline sparkline) {
        Path path = new Path(elements(sparkline, ".line"));
        path.setStroke(null);
        path.setFill(Color.BLACK);
        return path.getLayoutBounds();
    }

    /** How many separate figures a path has. */
    private static long figures(RXSparkline sparkline, String part) {
        return elements(sparkline, part).stream().filter(MoveTo.class::isInstance).count();
    }

    private static void hover(RXSparkline sparkline, double x) {
        ChartTestSupport.mouse(sparkline, MouseEvent.MOUSE_MOVED, x, 5.0);
    }

    @Test
    public void aLineReachesFromTheLowestToTheHighestValue() throws Exception {
        PulseTestSupport.runFx(() -> {
            Bounds course = course(sparkline(RXSparkline.Type.LINE, 100, 140, 120, 180));
            assertEquals(2.5, course.getMinX(), 0.01);
            assertEquals(102.5, course.getMaxX(), 0.01);
            assertEquals(2.5, course.getMinY(), 0.01);
            assertEquals(22.5, course.getMaxY(), 0.01);
        });
    }

    @Test
    public void barsStartAtZero() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXSparkline sparkline = sparkline(RXSparkline.Type.BAR, 30, -20);
            List<PathElement> bars = elements(sparkline, ".bars");
            assertEquals(2, figures(sparkline, ".bars"));
            Bounds high = new Path(bars.subList(0, 5)).getLayoutBounds();
            Bounds low = new Path(bars.subList(5, 10)).getLayoutBounds();
            assertEquals(high.getMaxY(), low.getMinY(), 2.0);
            assertTrue(high.getHeight() > low.getHeight());
        });
    }

    @Test
    public void barsAreEquallyFarApart() throws Exception {
        PulseTestSupport.runFx(() -> {
            for (double width : new double[] {63.0, 77.0}) {
                RXSparkline sparkline = new RXSparkline(3, 5, 4, 7, 6, 9, 8);
                sparkline.setType(RXSparkline.Type.BAR);
                sparkline.setMaxSize(width, 24.0);
                ChartTestSupport.place(sparkline, width, 24.0);
                List<Double> lefts = elements(sparkline, ".bars").stream()
                        .filter(MoveTo.class::isInstance).map(element -> ((MoveTo) element).getX()).toList();
                assertEquals(7, lefts.size());
                for (int i = 1; i < lefts.size(); i++) {
                    assertEquals(width / 7.0, lefts.get(i) - lefts.get(i - 1), 0.01, "bar " + i + " of " + lefts);
                }
            }
        });
    }

    @Test
    public void aSmallValueIsAsHighAsZeroOnAScreenWithSmallerPixels() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXSparkline sparkline = sparkline(RXSparkline.Type.BAR, 0, 2, 100);
            sparkline.setAutoRanging(false);
            Stage stage = new Stage();
            stage.setScene(sparkline.getScene());
            stage.setRenderScaleX(2.0);
            stage.setRenderScaleY(2.0);
            sparkline.setData(FXCollections.observableArrayList(0, 2, 100));
            ChartTestSupport.layout(sparkline);
            List<PathElement> bars = elements(sparkline, ".bars");
            Path zero = new Path(bars.subList(0, 5));
            Path small = new Path(bars.subList(5, 10));
            zero.setStroke(null);
            zero.setFill(Color.BLACK);
            small.setStroke(null);
            small.setFill(Color.BLACK);
            assertEquals(1.0, zero.getLayoutBounds().getHeight(), 0.01);
            assertEquals(1.0, small.getLayoutBounds().getHeight(), 0.01);
        });
    }

    @Test
    public void aMissingValueLeavesAGapAndALoneOneHasADot() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXSparkline sparkline = sparkline(RXSparkline.Type.LINE, 1, 2, null, 4, 5, Double.NaN, 3);
            assertEquals(2, figures(sparkline, ".line"));
            assertEquals(1, figures(sparkline, ".points"));
        });
    }

    @Test
    public void aFixedRangeMakesSparklinesComparable() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXSparkline sparkline = sparkline(RXSparkline.Type.LINE, 0, 50);
            sparkline.setAutoRanging(false);
            ChartTestSupport.layout(sparkline);
            assertEquals(12.5, course(sparkline).getMinY(), 0.01, "half of 0 to 100");
            sparkline.getData().set(1, 400);
            ChartTestSupport.layout(sparkline);
            assertEquals(2.5, course(sparkline).getMinY(), 0.01, "at the edge");
            sparkline.getData().set(1, 50);
            sparkline.setUpperBound(-10.0);
            ChartTestSupport.layout(sparkline);
            assertEquals(2.5, course(sparkline).getMinY(), 0.01, "a range of its own, since there is none from 0 to -10");
        });
    }

    @Test
    public void equalValuesRunThroughTheMiddle() throws Exception {
        PulseTestSupport.runFx(() -> assertEquals(12.5,
                course(sparkline(RXSparkline.Type.LINE, 7, 7, 7)).getCenterY(), 0.01));
    }

    @Test
    public void thePointsThatStandOutCanBeChosen() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXSparkline sparkline = sparkline(RXSparkline.Type.LINE, 3, 9, 1, 4);
            assertEquals(0, figures(sparkline, ".points"));
            sparkline.setExtremePointsVisible(true);
            ChartTestSupport.layout(sparkline);
            assertEquals(2, figures(sparkline, ".points"));
            sparkline.setLastPointVisible(true);
            ChartTestSupport.layout(sparkline);
            assertEquals(3, figures(sparkline, ".points"));
        });
    }

    @Test
    public void theHoveredIndexFollowsThePointer() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXSparkline sparkline = sparkline(RXSparkline.Type.LINE, 3, 9, 1);
            assertEquals(-1, sparkline.getHoveredIndex());
            hover(sparkline, 50.0);
            assertEquals(1, sparkline.getHoveredIndex());
            assertEquals(1, figures(sparkline, ".points"));
            hover(sparkline, 104.0);
            assertEquals(2, sparkline.getHoveredIndex());
            sparkline.getData().clear();
            ChartTestSupport.layout(sparkline);
            assertEquals(-1, sparkline.getHoveredIndex());
            sparkline.getData().setAll(1, 2);
            ChartTestSupport.layout(sparkline);
            assertEquals(1, sparkline.getHoveredIndex(), "the pointer is still there");
            ChartTestSupport.mouse(sparkline, MouseEvent.MOUSE_EXITED, 0.0, 0.0);
            assertEquals(-1, sparkline.getHoveredIndex());
            assertEquals(0, figures(sparkline, ".points"));
        });
    }

    @Test
    public void theColorComesFromTheStylesheetUnlessItIsSet() throws Exception {
        PulseTestSupport.runFx(() -> {
            RXSparkline sparkline = sparkline(RXSparkline.Type.LINE, 1, 2);
            Path line = (Path) sparkline.lookup(".line");
            sparkline.setStyle("-rx-chart-color-1: red;");
            ChartTestSupport.layout(sparkline);
            assertEquals(Color.RED, line.getStroke());
            sparkline.setColor(Color.GREEN);
            ChartTestSupport.layout(sparkline);
            assertEquals(Color.GREEN, line.getStroke());
        });
    }

    @Test
    public void aTransitionDoesNotLayOutWhatIsAroundTheSparkline() throws Exception {
        AtomicInteger layouts = new AtomicInteger();
        RXSparkline sparkline = PulseTestSupport.onFx(() -> new RXSparkline(1, 5, 2));
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(sparkline) {
            @Override
            protected void layoutChildren() {
                layouts.incrementAndGet();
                super.layoutChildren();
            }
        }));
        try {
            PulseTestSupport.waitPulses(900L);
            PulseTestSupport.runFx(() -> {
                sparkline.setAnimationDuration(Duration.millis(800.0));
                sparkline.getData().set(2, 9);
            });
            PulseTestSupport.waitPulses(150L);
            int before = layouts.get();
            List<String> early = PulseTestSupport.onFx(() -> drawn(sparkline));
            PulseTestSupport.waitPulses(200L);
            PulseTestSupport.runFx(() -> assertNotEquals(early, drawn(sparkline), "the values are moving"));
            assertEquals(before, layouts.get());
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    /** Verifies that the shown sparklines have reached the end of their last transition. */
    private static void assertArrived(ListView<?> list, int count) {
        List<Node> shown = ChartTestSupport.parts(list, ".rx-sparkline");
        assertEquals(count, shown.size());
        for (Node node : shown) {
            RXSparkline sparkline = (RXSparkline) node;
            Pane plot = (Pane) sparkline.lookup(".plot");
            assertNull(plot.getClip());
            List<String> before = drawn(sparkline);
            plot.requestLayout();
            plot.layout();
            assertEquals(drawn(sparkline), before);
        }
    }

    @ParameterizedTest
    @EnumSource(RXSparkline.Type.class)
    public void theCellsOfAJavaFXListShowTheEntranceAndEveryChange(RXSparkline.Type type) throws Exception {
        ObservableList<ObservableList<Number>> rows = FXCollections.observableArrayList();
        for (int i = 0; i < 4; i++) {
            rows.add(FXCollections.observableArrayList(1, 5 + i, 2, 8, 3));
        }
        ListView<ObservableList<Number>> list = PulseTestSupport.onFx(() -> new ListView<>(rows));
        list.setCellFactory(view -> new ListCell<>() {
            private final RXSparkline sparkline = new RXSparkline();

            {
                sparkline.setType(type);
                sparkline.setAnimationDuration(Duration.millis(200.0));
            }

            @Override
            protected void updateItem(ObservableList<Number> item, boolean empty) {
                super.updateItem(item, empty);
                sparkline.setData(item);
                setGraphic(empty ? null : sparkline);
            }
        });
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(list));
        try {
            PulseTestSupport.waitPulses(600L);
            PulseTestSupport.runFx(() -> {
                assertArrived(list, 4);
                rows.forEach(row -> row.set(2, 20));
            });
            PulseTestSupport.waitPulses(500L);
            PulseTestSupport.runFx(() -> {
                assertArrived(list, 4);
                rows.forEach(row -> row.set(3, 40));
            });
            PulseTestSupport.waitPulses(500L);
            PulseTestSupport.runFx(() -> assertArrived(list, 4));
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    private static double end(RXSparkline sparkline) {
        return course(sparkline).getMaxX();
    }

    private static List<String> drawn(RXSparkline sparkline) {
        String shape = sparkline.getType() == RXSparkline.Type.BAR ? ".bars" : ".line";
        return elements(sparkline, shape).stream().map(Object::toString).toList();
    }

    /** Verifies a table cell that gets the list of another row while that of its former row still moves. */
    @Test
    public void anotherListShowsAtOnceWhileTheFormerOneIsStillMoving() throws Exception {
        ObservableList<Number> values = FXCollections.observableArrayList(1, 5, 2, 8, 3);
        ObservableList<Number> others = FXCollections.observableArrayList(9, 1, 7, 2);
        List<RXSparkline> sparklines = PulseTestSupport.onFx(() -> Stream.of(RXSparkline.Type.values()).map(type -> {
            RXSparkline sparkline = new RXSparkline(values);
            sparkline.setType(type);
            return sparkline;
        }).toList());
        VBox root = PulseTestSupport.onFx(() -> new VBox(sparklines.toArray(new Node[0])));
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(root));
        try {
            PulseTestSupport.waitPulses(1000L);
            PulseTestSupport.runFx(() -> {
                sparklines.forEach(sparkline -> sparkline.setAnimationDuration(Duration.millis(800.0)));
                values.remove(0);
                values.add(6);
            });
            PulseTestSupport.waitPulses(150L);
            List<List<String>> first = PulseTestSupport.onFx(() -> {
                sparklines.forEach(sparkline -> sparkline.setData(others));
                ChartTestSupport.layout(root);
                return sparklines.stream().map(RXSparklineTest::drawn).toList();
            });
            PulseTestSupport.waitPulses(1000L);
            PulseTestSupport.runFx(() ->
                    assertEquals(first, sparklines.stream().map(RXSparklineTest::drawn).toList()));
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    /** Verifies a table that is scrolled or sorted right after it opened. */
    @Test
    public void anotherListShowsAtOnceDuringTheEntrance() throws Exception {
        ObservableList<Number> others = FXCollections.observableArrayList(9, 1, 7, 2);
        List<RXSparkline> sparklines = PulseTestSupport.onFx(() -> Stream.of(RXSparkline.Type.values()).map(type -> {
            RXSparkline sparkline = new RXSparkline(1, 5, 2, 8, 3);
            sparkline.setType(type);
            sparkline.setAnimationDuration(Duration.millis(1200.0));
            return sparkline;
        }).toList());
        VBox root = PulseTestSupport.onFx(() -> new VBox(sparklines.toArray(new Node[0])));
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(root));
        try {
            PulseTestSupport.waitPulses(150L);
            List<List<String>> first = PulseTestSupport.onFx(() -> {
                assertNotNull(sparklines.get(0).lookup(".plot").getClip(), "the entrance is under way");
                sparklines.forEach(sparkline -> sparkline.setData(others));
                ChartTestSupport.layout(root);
                sparklines.forEach(sparkline -> assertNull(sparkline.lookup(".plot").getClip()));
                return sparklines.stream().map(RXSparklineTest::drawn).toList();
            });
            PulseTestSupport.waitPulses(1400L);
            PulseTestSupport.runFx(() ->
                    assertEquals(first, sparklines.stream().map(RXSparklineTest::drawn).toList()));
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }

    @Test
    public void aChangedListMovesAndAnotherListShowsAtOnce() throws Exception {
        ObservableList<Number> values = FXCollections.observableArrayList(1, 5, 2, 8, 3);
        ObservableList<Number> others = FXCollections.observableArrayList(9, 1, 7, 2);
        RXSparkline sparkline = PulseTestSupport.onFx(() -> new RXSparkline(values));
        Stage stage = PulseTestSupport.onFx(() -> PulseTestSupport.show(new StackPane(sparkline)));
        try {
            PulseTestSupport.waitPulses(1000L);
            double settled = PulseTestSupport.onFx(() -> {
                sparkline.setAnimationDuration(Duration.millis(800.0));
                double end = end(sparkline);
                values.remove(0);
                values.add(6);
                return end;
            });
            PulseTestSupport.waitPulses(150L);
            PulseTestSupport.runFx(() -> {
                assertTrue(end(sparkline) > settled + 1.0, "the new value is still on its way in");
                assertNotNull(sparkline.lookup(".plot").getClip());
            });
            PulseTestSupport.waitPulses(1000L);
            PulseTestSupport.runFx(() -> {
                assertEquals(settled, end(sparkline), 0.01);
                assertNull(sparkline.lookup(".plot").getClip());
                sparkline.setData(others);
                ChartTestSupport.layout(sparkline);
            });
            List<String> first = PulseTestSupport.onFx(() -> drawn(sparkline));
            PulseTestSupport.waitPulses(200L);
            PulseTestSupport.runFx(() -> {
                assertEquals(first, drawn(sparkline));
                values.clear();
                ChartTestSupport.layout(sparkline);
                assertEquals(first, drawn(sparkline), "the former list is not watched any more");
                others.set(0, 3);
            });
            PulseTestSupport.waitPulses(200L);
            PulseTestSupport.runFx(() -> assertNotEquals(first, drawn(sparkline)));
        } finally {
            PulseTestSupport.runFx(stage::close);
        }
    }
}
