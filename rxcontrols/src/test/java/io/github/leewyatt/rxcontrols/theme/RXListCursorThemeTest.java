package io.github.leewyatt.rxcontrols.theme;

import atlantafx.base.theme.CupertinoDark;
import atlantafx.base.theme.CupertinoLight;
import atlantafx.base.theme.Dracula;
import atlantafx.base.theme.NordDark;
import atlantafx.base.theme.NordLight;
import atlantafx.base.theme.PrimerDark;
import atlantafx.base.theme.PrimerLight;
import atlantafx.base.theme.Theme;
import io.github.leewyatt.rxcontrols.RXListCell;
import io.github.leewyatt.rxcontrols.RXListView;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.SelectionMode;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Theme test for the keyboard cursor of {@link RXListView}: under multiple selection the
 * arrow keys move only the cursor, so under Modena and every AtlantaFX theme, in every
 * visual mode, the cursor row paints differently from a resting row, selected or not.
 * Single selection under AtlantaFX keeps the ring-less cursor of AtlantaFX's ListView.
 */
public class RXListCursorThemeTest {

    /** Held strongly: the log manager keeps loggers weakly, and a fresh one would drop the handler. */
    private static final Logger CSS_LOGGER = Logger.getLogger("javafx.css");

    private static final List<Theme> THEMES = List.of(new PrimerLight(), new PrimerDark(), new NordLight(),
            new NordDark(), new CupertinoLight(), new CupertinoDark(), new Dracula());

    @BeforeAll
    public static void setup() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException alreadyRunning) {
            latch.countDown();
        }
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("JavaFX toolkit did not start");
        }
    }

    @AfterAll
    public static void restore() {
        Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA);
    }

    @Test
    public void multipleSelectionCursorStandsOutUnderEveryTheme() throws Exception {
        List<String> problems = new ArrayList<>();
        List<String> warnings = captureCssWarnings(() -> {
            checkMultiple("Modena", Application.STYLESHEET_MODENA, false, problems);
            for (Theme theme : THEMES) {
                checkMultiple(theme.getName(), theme.getUserAgentStylesheet(), true, problems);
            }
        });
        assertTrue(problems.isEmpty(), String.join("\n", problems));
        assertTrue(warnings.isEmpty(), "CSS warnings: " + warnings);
    }

    @Test
    public void atlantaFXSingleSelectionCursorKeepsNoRing() throws Exception {
        List<String> problems = new ArrayList<>();
        runOnFx(() -> {
            for (Theme theme : THEMES) {
                Application.setUserAgentStylesheet(theme.getUserAgentStylesheet());
                FocusableList list = focusedList(SelectionMode.SINGLE, RXListView.SelectionVisualMode.AUTO, true);
                key(list, KeyCode.DOWN);
                pump(list);
                if (look(cell(list, 0)).ring()) {
                    problems.add(theme.getName() + ": the selected cursor row has a ring");
                }
            }
        });
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    // Rows 1 and 3 are selected. The cursor first rests on row 0 (unselected, compared
    // with row 2), then on row 1 (selected, compared with row 3); the pairs share parity.
    private static void checkMultiple(String name, String stylesheet, boolean atlantafx, List<String> problems) {
        Application.setUserAgentStylesheet(stylesheet);
        for (RXListView.SelectionVisualMode mode : List.of(RXListView.SelectionVisualMode.ROW,
                RXListView.SelectionVisualMode.CHECKMARK, RXListView.SelectionVisualMode.CHECKBOX)) {
            FocusableList list = focusedList(SelectionMode.MULTIPLE, mode, atlantafx);
            list.getSelectionModel().select(1);
            list.getSelectionModel().select(3);
            key(list, KeyCode.HOME);
            pump(list);
            if (!look(cell(list, 0)).distinctFrom(look(cell(list, 2)))) {
                problems.add(name + " / " + mode + ": the cursor on an unselected row looks like a resting row");
            }
            key(list, KeyCode.DOWN);
            pump(list);
            if (!look(cell(list, 1)).distinctFrom(look(cell(list, 3)))) {
                problems.add(name + " / " + mode + ": the cursor on a selected row looks like a selected row");
            }
        }
    }

    private static FocusableList focusedList(SelectionMode selectionMode, RXListView.SelectionVisualMode mode,
                                             boolean atlantafx) {
        ObservableList<Integer> data = FXCollections.observableArrayList();
        for (int i = 0; i < 6; i++) {
            data.add(i);
        }
        FocusableList list = new FocusableList(data);
        list.setSelectionMode(selectionMode);
        list.setSelectionVisualMode(mode);
        StackPane host = new StackPane(list);
        Scene scene = new Scene(host, 300, 400);
        if (atlantafx) {
            RXAtlantaFXThemeBridge.install(scene);
        }
        list.showFocus();
        pump(list);
        return list;
    }

    private static RXListCell<?> cell(RXListView<?> list, int index) {
        for (Node node : list.lookupAll(".rx-list-cell")) {
            if (node instanceof RXListCell<?> cell && cell.isVisible() && cell.getIndex() == index) {
                return cell;
            }
        }
        throw new AssertionError("item " + index + " is not realized");
    }

    private static void key(RXListView<?> list, KeyCode code) {
        list.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
    }

    private static void pump(RXListView<?> list) {
        for (int i = 0; i < 3; i++) {
            list.getScene().getRoot().applyCss();
            list.getScene().getRoot().layout();
        }
    }

    // Below this per-channel difference two colors read as the same.
    private static final double MIN_DIFFERENCE = 0.03;

    private record Look(Color center, boolean ring) {

        boolean distinctFrom(Look other) {
            return ring != other.ring || differ(center, other.center);
        }
    }

    private static boolean differ(Color a, Color b) {
        double difference = Math.max(Math.abs(a.getRed() - b.getRed()),
                Math.max(Math.abs(a.getGreen() - b.getGreen()), Math.abs(a.getBlue() - b.getBlue())));
        return difference > MIN_DIFFERENCE;
    }

    // The center is the layers composited over the list's own background, which shows
    // through a transparent row. A layer shows as a ring where the next layer is inset
    // further, and the ring is visible only in a color the innermost layer does not have.
    private static Look look(RXListCell<?> cell) {
        Color base = innermostColor(cell.getListView().getBackground());
        double red = base.getRed();
        double green = base.getGreen();
        double blue = base.getBlue();
        Background background = cell.getBackground();
        List<BackgroundFill> fills = background == null ? List.of() : background.getFills();
        for (BackgroundFill fill : fills) {
            if (fill.getFill() instanceof Color color) {
                double alpha = color.getOpacity();
                red = color.getRed() * alpha + red * (1.0 - alpha);
                green = color.getGreen() * alpha + green * (1.0 - alpha);
                blue = color.getBlue() * alpha + blue * (1.0 - alpha);
            }
        }
        boolean ring = false;
        if (fills.size() > 1 && fills.get(fills.size() - 1).getFill() instanceof Color inner) {
            for (int i = 0; i < fills.size() - 1; i++) {
                BackgroundFill fill = fills.get(i);
                boolean showsAsRing = !fill.getInsets().equals(fills.get(i + 1).getInsets());
                if (showsAsRing && fill.getFill() instanceof Color color && differ(color, inner)) {
                    ring = true;
                }
            }
        }
        return new Look(Color.color(red, green, blue), ring);
    }

    private static Color innermostColor(Background background) {
        Color color = Color.BLACK;
        if (background != null) {
            for (BackgroundFill fill : background.getFills()) {
                if (fill.getFill() instanceof Color layer && layer.getOpacity() > 0.0) {
                    color = layer;
                }
            }
        }
        return color;
    }

    private static List<String> captureCssWarnings(Runnable fxBody) throws Exception {
        List<String> messages = new CopyOnWriteArrayList<>();
        Handler handler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                if (record.getLevel().intValue() >= Level.WARNING.intValue()) {
                    messages.add(record.getMessage());
                }
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        CSS_LOGGER.addHandler(handler);
        try {
            runOnFx(fxBody);
        } finally {
            CSS_LOGGER.removeHandler(handler);
        }
        return messages;
    }

    private static void runOnFx(Runnable body) throws Exception {
        AtomicReference<Throwable> failure = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                body.run();
            } catch (Throwable ex) {
                failure.set(ex);
            } finally {
                done.countDown();
            }
        });
        if (!done.await(30, TimeUnit.SECONDS)) {
            throw new AssertionError("FX task timed out");
        }
        if (failure.get() instanceof Error error) {
            throw error;
        }
        if (failure.get() != null) {
            throw new AssertionError(failure.get());
        }
    }

    private static final class FocusableList extends RXListView<Integer> {
        FocusableList(ObservableList<Integer> items) {
            super(items);
        }

        void showFocus() {
            pseudoClassStateChanged(PseudoClass.getPseudoClass("focused"), true);
        }
    }
}
