package io.github.leewyatt.rxcontrols.theme;

import atlantafx.base.theme.CupertinoDark;
import atlantafx.base.theme.CupertinoLight;
import atlantafx.base.theme.Dracula;
import atlantafx.base.theme.NordDark;
import atlantafx.base.theme.NordLight;
import atlantafx.base.theme.PrimerDark;
import atlantafx.base.theme.PrimerLight;
import atlantafx.base.theme.Theme;
import io.github.leewyatt.rxcontrols.RXCheckBoxTableCell;
import io.github.leewyatt.rxcontrols.RXComboBoxTableCell;
import io.github.leewyatt.rxcontrols.RXTableCell;
import io.github.leewyatt.rxcontrols.RXTableColumn;
import io.github.leewyatt.rxcontrols.RXTableView;
import io.github.leewyatt.rxcontrols.RXTextFieldTableCell;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.PseudoClass;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.util.StringConverter;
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
 * Checks that a populated {@code RXTableView} (nested header, frozen columns, the row
 * number and selection columns, sort arrows and order numbers, filter buttons, banded
 * and selected rows, the cursor on a row and then on a cell, pinned rows, the summary
 * row, both scroll bars, the hidden feedback of a column drag) resolves its theme rules
 * without CSS warnings under Modena and under every AtlantaFX theme with the bridge
 * installed, that the cursor cell draws a ring in every theme (the accent ring under
 * AtlantaFX, a light one on a selected Modena row) only while the table is focused, and
 * that under AtlantaFX the rows and the fixed areas are ruled in the header's line color.
 */
public class RXTableViewThemeTest {

    /** Held strongly: the log manager keeps loggers weakly, and a fresh one would drop the handler. */
    private static final Logger CSS_LOGGER = Logger.getLogger("javafx.css");

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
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
    public static void restoreModena() throws Exception {
        runOnFx(() -> Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA));
    }

    @Test
    public void populatedTableResolvesUnderModena() throws Exception {
        List<String> warnings = captureCssWarnings(() -> {
            Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA);
            StackPane host = new StackPane(populatedTable());
            new Scene(host, 300, 200);
            pump(host);
        });
        assertTrue(warnings.isEmpty(), "CSS warnings under Modena: " + warnings);
    }

    @Test
    public void populatedTableResolvesUnderEveryAtlantaFxTheme() throws Exception {
        List<Theme> themes = List.of(new PrimerLight(), new PrimerDark(), new NordLight(), new NordDark(),
                new CupertinoLight(), new CupertinoDark(), new Dracula());
        List<String> warnings = new ArrayList<>();
        for (Theme theme : themes) {
            for (String message : captureCssWarnings(() -> {
                Application.setUserAgentStylesheet(theme.getUserAgentStylesheet());
                StackPane host = new StackPane(populatedTable());
                RXAtlantaFXThemeBridge.install(new Scene(host, 300, 200));
                pump(host);
            })) {
                warnings.add(theme.getName() + ": " + message);
            }
        }
        assertTrue(warnings.isEmpty(), "CSS warnings under AtlantaFX: " + warnings);
    }

    @Test
    public void rowsAndFixedAreasTakeTheHeaderLineUnderEveryAtlantaFxTheme() throws Exception {
        List<Theme> themes = List.of(new PrimerLight(), new PrimerDark(), new NordLight(), new NordDark(),
                new CupertinoLight(), new CupertinoDark(), new Dracula());
        List<String> mismatches = new ArrayList<>();
        runOnFx(() -> {
            for (Theme theme : themes) {
                Application.setUserAgentStylesheet(theme.getUserAgentStylesheet());
                RXTableView<Integer> table = populatedTable();
                StackPane host = new StackPane(table);
                RXAtlantaFXThemeBridge.install(new Scene(host, 300, 200));
                pump(host);
                Paint headerLine = firstFill((Region) table.lookup(".rx-table-view > .header"));
                for (String selector : List.of(".viewport > .content > .rx-table-row",
                        ".pinned-rows > .content > .rx-table-row", ".pinned-rows.top", ".pinned-rows.bottom",
                        ".summary-row")) {
                    Paint line = firstFill((Region) table.lookup(selector));
                    if (!headerLine.equals(line)) {
                        mismatches.add(theme.getName() + " " + selector + ": " + line + " vs " + headerLine);
                    }
                }
            }
        });
        assertTrue(mismatches.isEmpty(), "Lines that differ from the header line: " + mismatches);
    }

    @Test
    public void theCursorCellDrawsARingUnderModenaAndEveryAtlantaFxTheme() throws Exception {
        List<Theme> themes = new ArrayList<>(List.of(new PrimerLight(), new PrimerDark(), new NordLight(),
                new NordDark(), new CupertinoLight(), new CupertinoDark(), new Dracula()));
        themes.add(0, null);
        List<String> missing = new ArrayList<>();
        runOnFx(() -> {
            for (Theme theme : themes) {
                String name = theme == null ? "Modena" : theme.getName();
                Application.setUserAgentStylesheet(theme == null
                        ? Application.STYLESHEET_MODENA : theme.getUserAgentStylesheet());
                RXTableView<Integer> table = populatedTable();
                StackPane host = new StackPane(table);
                Scene scene = new Scene(host, 300, 200);
                if (theme != null) {
                    RXAtlantaFXThemeBridge.install(scene);
                }
                pump(host);
                RXTableCell<?, ?> cursor = null;
                for (Node node : table.lookupAll(".rx-table-cell")) {
                    if (node.getPseudoClassStates().stream()
                            .anyMatch(pc -> pc.getPseudoClassName().equals("focused"))) {
                        cursor = (RXTableCell<?, ?>) node;
                    }
                }
                if (cursor == null) {
                    missing.add(name + ": no cursor cell");
                    continue;
                }
                List<BackgroundFill> fills = cursor.getBackground() == null
                        ? List.of() : cursor.getBackground().getFills();
                if (!isRing(fills)) {
                    missing.add(name + ": " + fills);
                    continue;
                }
                Region swatch = new Region();
                swatch.setStyle("-fx-background-color: -color-accent-emphasis;");
                if (theme != null) {
                    host.getChildren().add(swatch);
                    host.applyCss();
                    if (!fills.get(1).getFill().equals(firstFill(swatch))) {
                        missing.add(name + ": not the accent ring " + fills);
                    }
                }
                // On a selected row: Modena's light ring, AtlantaFX's accent ring still.
                table.getSelectionModel().select(table.getFocusedIndex());
                host.applyCss();
                host.layout();
                fills = cursor.getBackground() == null ? List.of() : cursor.getBackground().getFills();
                if (theme == null) {
                    swatch.setStyle("-fx-background-color: -fx-control-inner-background;");
                    host.getChildren().add(swatch);
                    host.applyCss();
                }
                if (!cursor.getPseudoClassStates().contains(PseudoClass.getPseudoClass("focused"))
                        || !isRing(fills) || !fills.get(1).getFill().equals(firstFill(swatch))) {
                    missing.add(name + ": on a selected row " + fills);
                }
                ((FocusedTable) table).showFocused(false);
                host.applyCss();
                if (cursor.getBackground() != null && isRing(cursor.getBackground().getFills())) {
                    missing.add(name + ": a ring without focus");
                }
            }
        });
        assertTrue(missing.isEmpty(), "Cursor cells without a ring, or with one while unfocused: " + missing);
    }

    @Test
    public void theEditingCellDrawsTheRingAndItsEditorNoneUnderModenaAndEveryAtlantaFxTheme() throws Exception {
        List<Theme> themes = new ArrayList<>(List.of(new PrimerLight(), new PrimerDark(), new NordLight(),
                new NordDark(), new CupertinoLight(), new CupertinoDark(), new Dracula()));
        themes.add(0, null);
        List<String> wrong = new ArrayList<>();
        List<String> warnings = captureCssWarnings(() -> {
            for (Theme theme : themes) {
                String name = theme == null ? "Modena" : theme.getName();
                Application.setUserAgentStylesheet(theme == null
                        ? Application.STYLESHEET_MODENA : theme.getUserAgentStylesheet());
                ObservableList<String> items = FXCollections.observableArrayList("a", "b", "c");
                RXTableView<String> table = new RXTableView<>(items);
                RXTableColumn<String, String> text = new RXTableColumn<>("Text");
                text.setCellValueFactory(features -> new SimpleStringProperty(features.getValue()));
                text.setCellFactory(RXTextFieldTableCell.forTableColumn());
                text.setConverter(new StringConverter<>() {
                    @Override
                    public String toString(String value) {
                        return value;
                    }

                    @Override
                    public String fromString(String string) {
                        throw new IllegalArgumentException(string);
                    }
                });
                RXTableColumn<String, Boolean> flag = new RXTableColumn<>("Flag");
                flag.setCellValueFactory(features -> new SimpleBooleanProperty(true));
                flag.setCellFactory(RXCheckBoxTableCell.forTableColumn());
                RXTableColumn<String, String> choice = new RXTableColumn<>("Choice");
                choice.setCellValueFactory(features -> new SimpleStringProperty(features.getValue()));
                choice.setCellFactory(RXComboBoxTableCell.forTableColumn("a", "b", "c"));
                table.getColumns().add(text);
                table.getColumns().add(flag);
                table.getColumns().add(choice);
                table.setEditable(true);
                StackPane host = new StackPane(table);
                Scene scene = new Scene(host, 300, 200);
                if (theme != null) {
                    RXAtlantaFXThemeBridge.install(scene);
                }
                host.applyCss();
                host.layout();
                for (Node node : table.lookupAll(".rx-text-field-table-cell")) {
                    Background before = ((Region) node).getBackground();
                    if (before != null && isRing(before.getFills())) {
                        wrong.add(name + ": a ring without an edit");
                    }
                }
                table.edit(1, text);
                host.applyCss();
                host.layout();
                if (!(scene.getFocusOwner() instanceof TextField editor)) {
                    wrong.add(name + ": no editor");
                    continue;
                }
                Region cell = (Region) editor.getParent();
                List<BackgroundFill> fills = cell.getBackground() == null ? List.of() : cell.getBackground().getFills();
                if (!isRing(fills)) {
                    wrong.add(name + ": no ring " + fills);
                }
                Background chrome = editor.getBackground();
                if (chrome != null && chrome.getFills().stream().anyMatch(fill -> !Color.TRANSPARENT.equals(fill.getFill()))) {
                    wrong.add(name + ": the editor draws " + chrome.getFills());
                }
                if (!Insets.EMPTY.equals(editor.getPadding())) {
                    wrong.add(name + ": editor padding " + editor.getPadding());
                }
                Paint ring = isRing(fills) ? fills.get(1).getFill() : null;
                editor.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER, false, false, false, false));
                host.applyCss();
                List<BackgroundFill> invalid = cell.getBackground() == null
                        ? List.of() : cell.getBackground().getFills();
                if (!isRing(invalid) || invalid.get(1).getFill().equals(ring)) {
                    wrong.add(name + ": a rejected text keeps the ring " + invalid);
                }
                Insets cellPadding = ((Region) table.lookup(".rx-combo-box-table-cell")).getPadding();
                table.edit(1, choice);
                host.applyCss();
                host.layout();
                if (!(scene.getFocusOwner() instanceof ComboBox<?> box)) {
                    wrong.add(name + ": no combo box");
                    continue;
                }
                Region choiceCell = (Region) box.getParent();
                if (choiceCell.getBackground() == null || !isRing(choiceCell.getBackground().getFills())) {
                    wrong.add(name + ": no ring around the combo box");
                }
                Background boxChrome = box.getBackground();
                if (boxChrome != null
                        && boxChrome.getFills().stream().anyMatch(fill -> !Color.TRANSPARENT.equals(fill.getFill()))) {
                    wrong.add(name + ": the combo box draws " + boxChrome.getFills());
                }
                // The list opens along the edges of the combo box, so the combo box fills
                // the cell inside its border; its padding keeps the text where the value was.
                Insets border = choiceCell.getInsets();
                Bounds filled = box.getBoundsInParent();
                if (!Insets.EMPTY.equals(choiceCell.getPadding())
                        || Math.abs(filled.getMinX() - border.getLeft()) > 0.5
                        || Math.abs(filled.getMinY() - border.getTop()) > 0.5
                        || Math.abs(choiceCell.getWidth() - border.getRight() - filled.getMaxX()) > 0.5
                        || Math.abs(choiceCell.getHeight() - border.getBottom() - filled.getMaxY()) > 0.5) {
                    wrong.add(name + ": the combo box does not fill its cell: " + filled + " in "
                            + choiceCell.getLayoutBounds() + ", cell padding " + choiceCell.getPadding());
                }
                if (!cellPadding.equals(box.getPadding())) {
                    wrong.add(name + ": combo box padding " + box.getPadding() + ", its cell's " + cellPadding);
                }
                table.setEditable(false);
                host.applyCss();
                host.layout();
                for (Node node : table.lookupAll(".rx-check-box-table-cell")) {
                    Node check = node.lookup(".check-box");
                    Node mark = check == null ? null : check.lookup(".box");
                    if (check == null || mark == null || !check.isDisabled()) {
                        wrong.add(name + ": no disabled check box in a table that is not editable");
                    } else if (check.getOpacity() != 1.0 || mark.getOpacity() != 1.0) {
                        wrong.add(name + ": a dimmed check box " + check.getOpacity() + " / " + mark.getOpacity());
                    }
                }
            }
        });
        assertTrue(wrong.isEmpty(), "Editing cells drawn wrong: " + wrong);
        assertTrue(warnings.isEmpty(), "CSS warnings while editing: " + warnings);
    }

    @Test
    public void checkBoxesSitInTheMiddleOfTheirCellsUnderModenaAndEveryAtlantaFxTheme() throws Exception {
        List<Theme> themes = new ArrayList<>(List.of(new PrimerLight(), new PrimerDark(), new NordLight(),
                new NordDark(), new CupertinoLight(), new CupertinoDark(), new Dracula()));
        themes.add(0, null);
        List<String> wrong = new ArrayList<>();
        runOnFx(() -> {
            for (Theme theme : themes) {
                String name = theme == null ? "Modena" : theme.getName();
                Application.setUserAgentStylesheet(theme == null
                        ? Application.STYLESHEET_MODENA : theme.getUserAgentStylesheet());
                RXTableView<Boolean> table = new RXTableView<>(FXCollections.observableArrayList(true, false));
                table.setSelectionColumnVisible(true);
                RXTableColumn<Boolean, Boolean> flag = new RXTableColumn<>("Flag");
                flag.setCellValueFactory(features -> new SimpleBooleanProperty(features.getValue()));
                flag.setCellFactory(RXCheckBoxTableCell.forTableColumn());
                table.getColumns().add(flag);
                table.setEditable(true);
                StackPane host = new StackPane(table);
                Scene scene = new Scene(host, 300, 200);
                if (theme != null) {
                    RXAtlantaFXThemeBridge.install(scene);
                }
                for (int i = 0; i < 3; i++) {
                    host.applyCss();
                    host.layout();
                }
                int boxes = 0;
                for (Node node : table.lookupAll(".viewport .rx-table-cell > .check-box")) {
                    Node box = node.lookup(".box");
                    Node cell = node.getParent();
                    double offset = box.localToScene(box.getBoundsInLocal()).getCenterX()
                            - cell.localToScene(cell.getBoundsInLocal()).getCenterX();
                    // Half a pixel is the snapping of an odd width.
                    if (Math.abs(offset) > 1.0) {
                        wrong.add(name + " " + cell.getStyleClass() + ": " + offset);
                    }
                    boxes++;
                }
                if (boxes != 4) {
                    wrong.add(name + ": " + boxes + " check boxes in two rows of two");
                }
            }
        });
        assertTrue(wrong.isEmpty(), "Check boxes off the middle of their cells: " + wrong);
    }

    private static boolean isRing(List<BackgroundFill> fills) {
        return fills.size() == 3 && !fills.get(1).getFill().equals(fills.get(0).getFill());
    }

    private static Paint firstFill(Region region) {
        List<BackgroundFill> fills = region.getBackground().getFills();
        return fills.get(0).getFill();
    }

    private static RXTableView<Integer> populatedTable() {
        ObservableList<Integer> items = FXCollections.observableArrayList();
        for (int i = 0; i < 40; i++) {
            items.add(i);
        }
        RXTableView<Integer> table = new FocusedTable(items);
        RXTableColumn<Integer, String> group = new RXTableColumn<>("Group");
        for (int c = 0; c < 6; c++) {
            RXTableColumn<Integer, String> column = new RXTableColumn<>("C" + c);
            column.setCellValueFactory(features -> new SimpleStringProperty("v" + features.getValue()));
            if (c < 2) {
                group.getColumns().add(column);
            } else {
                table.getColumns().add(column);
            }
        }
        table.getColumns().add(0, group);
        group.setFrozenSide(RXTableColumn.FrozenSide.START);
        table.getColumns().get(table.getColumns().size() - 1).setFrozenSide(RXTableColumn.FrozenSide.END);
        table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        table.getSelectionModel().selectRange(1, 4);
        // Two sort columns show the arrows and the order numbers; a filtered and a plain
        // filter button.
        table.getSortOrder().setAll(List.of(table.getColumns().get(1), table.getColumns().get(2)));
        table.getColumns().get(1).setFilterButtonVisible(true);
        table.getColumns().get(2).setFilterButtonVisible(true);
        table.getColumns().get(2).setFiltered(true);
        table.setRowNumberColumnVisible(true);
        table.setSelectionColumnVisible(true);
        table.getPinnedTopItems().add(-1);
        table.getPinnedBottomItems().add(-2);
        table.getColumns().get(1).setSummaryFactory(list -> "n=" + list.size());
        table.setSummaryRowVisible(true);
        return table;
    }

    private static void pump(StackPane host) {
        for (int i = 0; i < 3; i++) {
            host.applyCss();
            host.layout();
        }
        // The focused-state rules are resolved too, with the cursor on a row and then on
        // a cell. The selection column checks rows, so the keys leave the selection alone.
        FocusedTable table = (FocusedTable) host.getChildren().get(0);
        table.showFocused(true);
        for (KeyCode code : List.of(KeyCode.DOWN, KeyCode.RIGHT)) {
            table.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
            host.applyCss();
            host.layout();
        }
    }

    // Shows the focused state without a focused window, which a test run cannot always get.
    private static final class FocusedTable extends RXTableView<Integer> {

        FocusedTable(ObservableList<Integer> items) {
            super(items);
        }

        void showFocused(boolean focused) {
            pseudoClassStateChanged(PseudoClass.getPseudoClass("focused"), focused);
        }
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
        AtomicReference<Throwable> error = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                body.run();
            } catch (Throwable t) {
                error.set(t);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(20, TimeUnit.SECONDS)) {
            throw new AssertionError("FX action timed out");
        }
        if (error.get() != null) {
            throw new AssertionError(error.get());
        }
    }
}
