package io.github.leewyatt.rxcontrols;

import com.sun.javafx.scene.SceneHelper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.EventType;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Items, cells and layout shared by the tests of the spatial view. */
final class SpatialViewTestSupport {

    static final double WIDTH = 1200;
    static final double HEIGHT = 800;

    private static final List<Throwable> ERRORS = new ArrayList<>();
    private static Thread.UncaughtExceptionHandler previousHandler;

    private SpatialViewTestSupport() {
    }

    /** JavaFX only prints an exception thrown by a listener; collects them instead. */
    static void collectErrors() throws InterruptedException {
        PulseTestSupport.startToolkit();
        PulseTestSupport.runFx(() -> {
            ERRORS.clear();
            previousHandler = Thread.currentThread().getUncaughtExceptionHandler();
            Thread.currentThread().setUncaughtExceptionHandler((thread, error) -> {
                error.printStackTrace();
                ERRORS.add(error);
            });
        });
    }

    static void assertNoErrors() throws InterruptedException {
        PulseTestSupport.runFx(() -> {
            List<Throwable> errors = List.copyOf(ERRORS);
            ERRORS.clear();
            assertEquals(List.of(), errors);
        });
    }

    static void stopCollecting() throws InterruptedException {
        PulseTestSupport.runFx(() -> Thread.currentThread().setUncaughtExceptionHandler(previousHandler));
    }

    /** A place on the floor. Two objects are never equal, also with the same id. */
    static final class Bay {
        final int id;
        Rectangle2D bounds;
        String state;

        Bay(int id, Rectangle2D bounds, String state) {
            this.id = id;
            this.bounds = bounds;
            this.state = state;
        }

        Bay with(String newState) {
            return new Bay(id, bounds, newState);
        }

        @Override
        public String toString() {
            return "#" + id;
        }
    }

    /** What the cells of one view were asked to do. */
    static final class Log {
        int created;
        int bound;
        int cleared;
        final List<Integer> fired = new ArrayList<>();
        final List<String> saved = new ArrayList<>();

        void reset() {
            created = 0;
            bound = 0;
            cleared = 0;
        }
    }

    /** A card with a button and an editor that saves when it loses the focus. */
    static final class BayCell extends RXSpatialCell<Bay> {
        final Label title = new Label();
        final Button button = new Button("Open");
        final TextField field = new TextField();
        private final VBox card = new VBox(4, title, button, field);
        private final Log log;
        private Integer shown;

        BayCell(Log log) {
            this.log = log;
            log.created++;
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            button.setOnAction(event -> log.fired.add(getItem().id));
            field.focusedProperty().addListener((observable, was, focused) -> {
                if (!focused) {
                    log.saved.add((getItem() == null ? "nothing" : getItem().toString()) + "=" + field.getText());
                }
            });
        }

        @Override
        protected void updateItem(Bay bay, boolean empty) {
            super.updateItem(bay, empty);
            if (empty || bay == null) {
                log.cleared++;
                shown = null;
                setGraphic(null);
                return;
            }
            log.bound++;
            title.setText(bay + " " + bay.state);
            if (shown == null || shown != bay.id) {
                shown = bay.id;
                field.setText("");
            }
            setGraphic(card);
        }
    }

    /** Cards of 200 x 144, 40 apart, row by row; the id is the index. */
    static ObservableList<Bay> floor(int columns, int rows) {
        ObservableList<Bay> bays = FXCollections.observableArrayList();
        List<Bay> list = new ArrayList<>();
        for (int i = 0; i < columns * rows; i++) {
            list.add(new Bay(i, new Rectangle2D(i % columns * 240, i / columns * 184, 200, 144), "ready"));
        }
        bays.setAll(list);
        return bays;
    }

    static List<Bay> copies(List<Bay> bays, String state) {
        List<Bay> list = new ArrayList<>();
        for (Bay bay : bays) {
            list.add(bay.with(state));
        }
        return list;
    }

    static RXSpatialView<Bay> view(ObservableList<Bay> bays, Log log) {
        RXSpatialView<Bay> view = new RXSpatialView<>(bays);
        view.setItemBoundsFactory(bay -> bay.bounds);
        view.setCellFactory(v -> new BayCell(log));
        return view;
    }

    /** Puts a view of 1200 x 800 into a scene without a window and lays it out. */
    static <T> RXSpatialView<T> laidOut(RXSpatialView<T> view) {
        view.setManaged(false);
        view.setStyle("-fx-padding: 0;");
        new Scene(new Group(view), WIDTH, HEIGHT);
        view.resize(WIDTH, HEIGHT);
        layout(view);
        return view;
    }

    static void layout(RXSpatialView<?> view) {
        view.getScene().getRoot().applyCss();
        view.getScene().getRoot().layout();
    }

    static Pane content(RXSpatialView<?> view) {
        return (Pane) view.lookup(".content");
    }

    /** Returns the cells that show an item, in the order they are drawn. */
    @SuppressWarnings("unchecked")
    static <T> List<RXSpatialCell<T>> cells(RXSpatialView<T> view) {
        List<RXSpatialCell<T>> cells = new ArrayList<>();
        for (Node node : content(view).getChildren()) {
            RXSpatialCell<T> cell = (RXSpatialCell<T>) node;
            if (!cell.isEmpty()) {
                cells.add(cell);
            }
        }
        return cells;
    }

    static BayCell cell(RXSpatialView<Bay> view, int id) {
        for (RXSpatialCell<Bay> cell : cells(view)) {
            if (cell.getItem().id == id) {
                return (BayCell) cell;
            }
        }
        return null;
    }

    static int[] ids(RXSpatialView<Bay> view) {
        return cells(view).stream().mapToInt(cell -> cell.getItem().id).toArray();
    }

    /** The items that overlap the visible area widened by a margin, in the order of the list. */
    static int[] expectedIds(RXSpatialView<Bay> view, double margin) {
        Rectangle2D v = view.getVisibleBounds();
        List<Bay> items = view.getItems();
        return IntStream.range(0, items.size())
                .filter(i -> {
                    Rectangle2D b = items.get(i).bounds;
                    return b != null && b.getWidth() > 0 && b.getHeight() > 0
                            && b.getMinX() < v.getMaxX() + margin && b.getMaxX() > v.getMinX() - margin
                            && b.getMinY() < v.getMaxY() + margin && b.getMaxY() > v.getMinY() - margin;
                })
                .map(i -> items.get(i).id)
                .toArray();
    }

    /** Sends a mouse event of the primary button to whatever lies at a point of a node. */
    static void mouse(Node node, EventType<MouseEvent> type, double x, double y) {
        Point2D at = node.localToScene(x, y);
        SceneHelper.processMouseEvent(node.getScene(), new MouseEvent(type, at.getX(), at.getY(), at.getX(), at.getY(),
                MouseButton.PRIMARY, 1, false, false, false, false, type != MouseEvent.MOUSE_RELEASED,
                false, false, false, false, true, null));
    }
}
