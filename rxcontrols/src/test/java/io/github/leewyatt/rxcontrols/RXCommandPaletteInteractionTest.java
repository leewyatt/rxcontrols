package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.CommandPaletteAccess;
import io.github.leewyatt.rxcontrols.internal.CommandPaletteModel.Kind;
import io.github.leewyatt.rxcontrols.skins.RXCommandPaletteSkin;
import javafx.application.Application;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.shape.Rectangle;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.onFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.waitPulses;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * What the default skin of {@link RXCommandPalette} makes of the keys, an input method and
 * the pointer, how it returns from a level, what its rows show, and what happens to all of
 * it when the commands or the skin change while the palette is open.
 */
class RXCommandPaletteInteractionTest {

    private static final int MANY = 24;
    private static final String LONG_TEXT = "Export the current project as a PDF document";

    @BeforeAll
    static void start() throws InterruptedException {
        PulseTestSupport.startToolkit();
        Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA);
    }

    // Three commands, the one in the middle disabled, and one with children.
    private static CommandPaletteTestSupport files() {
        CommandPaletteTestSupport page = new CommandPaletteTestSupport();
        page.add("Open");
        page.add("Export").setDisable(true);
        page.add("Save");
        RXCommand theme = new RXCommand("Change theme", null);
        theme.getChildren().addAll(page.command("Light"), page.command("Dark"));
        page.palette.getCommands().add(theme);
        return page;
    }

    // ==================== Keys ====================

    @Test
    void theArrowsSkipWhatCannotBeChosenAndStopAtTheEnds() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = files();
            page.show();
            assertEquals("Open", page.active());
            page.key(KeyCode.UP);
            assertEquals("Open", page.active());
            page.key(KeyCode.DOWN);
            assertEquals("Save", page.active());
            page.key(KeyCode.KP_DOWN);
            page.key(KeyCode.DOWN);
            assertEquals("Change theme", page.active());
            page.key(KeyCode.KP_UP);
            assertEquals("Save", page.active());
            assertSame(page.field(), page.scene.getFocusOwner());
        });
    }

    @Test
    void keysWithModifiersAndTheEditingKeysStayWithTheField() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = files();
            page.show();
            page.type("e");
            page.field().end();
            String active = page.active();
            for (KeyCode code : List.of(KeyCode.DOWN, KeyCode.ENTER)) {
                page.field().fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, true, false, false, false));
            }
            assertEquals(active, page.active());
            assertTrue(page.palette.isShowing());
            page.key(KeyCode.HOME);
            assertEquals(0, page.field().getCaretPosition());
            page.key(KeyCode.RIGHT);
            assertEquals(1, page.field().getCaretPosition());
            page.key(KeyCode.BACK_SPACE);
            assertEquals("", page.field().getText());
            assertEquals(4, page.texts().size());
        });
    }

    @Test
    void enterOnTheBackButtonIsNotEnterOnTheActiveCommand() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = files();
            page.show();
            page.type("theme");
            page.key(KeyCode.ENTER);
            assertEquals("Light", page.active());
            page.backButton().requestFocus();
            page.key(KeyCode.ENTER);
            page.key(KeyCode.DOWN);
            assertTrue(page.log.isEmpty());
            assertTrue(page.palette.isShowing());
        });
    }

    // ==================== Returning from a level ====================

    @Test
    void everyWayBackShowsTheRootAsItWas() throws Exception {
        List<Consumer<CommandPaletteTestSupport>> ways = List.of(
                page -> page.key(KeyCode.ESCAPE),
                page -> {
                    page.type("ch");
                    page.field().end();
                    page.key(KeyCode.BACK_SPACE);
                    page.key(KeyCode.BACK_SPACE);
                    assertNotNull(CommandPaletteAccess.model(page.palette).getSnapshot().level());
                    page.key(KeyCode.BACK_SPACE);
                },
                page -> {
                    page.backButton().fire();
                    page.layout();
                },
                page -> {
                    page.backButton().requestFocus();
                    page.key(KeyCode.ESCAPE);
                });
        // The active row at the bottom, below a row that is cut at the top, and further up.
        for (int up : List.of(0, 8)) {
            for (Consumer<CommandPaletteTestSupport> way : ways) {
                runFx(() -> assertReturns(way, up));
            }
        }
    }

    private static void assertReturns(Consumer<CommandPaletteTestSupport> way, int up) {
        CommandPaletteTestSupport page = new CommandPaletteTestSupport();
        for (int i = 0; i < MANY; i++) {
            RXCommand command = page.add("Item " + i);
            command.getChildren().addAll(page.command("Child A"), page.command("Child B"));
        }
        page.show();
        page.type("item");
        for (int i = 0; i < MANY - 5 + up / 2; i++) {
            page.key(KeyCode.DOWN);
        }
        for (int i = 0; i < up; i++) {
            page.key(KeyCode.UP);
        }
        String active = page.active();
        int first = page.list().getVisibleRange().firstIndex();
        assertTrue(first > 0);

        page.key(KeyCode.ENTER);
        assertEquals(List.of("Child A", "Child B"), page.texts());
        assertEquals("", page.field().getText());
        assertTrue(page.backButton().isVisible());
        assertEquals("Back", escapeHint(page));

        way.accept(page);
        assertEquals("Close", escapeHint(page));
        assertEquals("item", page.field().getText());
        assertEquals(active, page.active());
        assertEquals(first, page.list().getVisibleRange().firstIndex());
        assertShownWhole(page, active);
        assertSame(page.field(), page.scene.getFocusOwner());
        assertFalse(page.backButton().isVisible());
        assertTrue(page.palette.isShowing());

        page.key(KeyCode.ESCAPE);
        assertFalse(page.palette.isShowing());
        assertTrue(page.log.isEmpty());
    }

    private static String escapeHint(CommandPaletteTestSupport page) {
        List<Node> captions = new ArrayList<>(page.palette.lookupAll(".footer > .hint > .caption"));
        return ((Label) captions.get(captions.size() - 1)).getText();
    }

    @Test
    void theActiveRowStaysInViewWhileTheKeysMoveIt() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = new CommandPaletteTestSupport();
            for (int i = 0; i < MANY; i++) {
                page.add("Item " + i).setSection(i < MANY / 2 ? "First" : "Second");
            }
            page.show();
            for (int i = 1; i < MANY; i++) {
                page.key(KeyCode.DOWN);
                assertShownWhole(page, "Item " + i);
            }
            for (int i = MANY - 2; i >= 0; i--) {
                page.key(KeyCode.UP);
                assertShownWhole(page, "Item " + i);
            }
            // With the heading over the first one.
            Node heading = page.list().lookup(".rx-list-section-header-cell");
            assertTrue(heading.isVisible());
            assertTrue(page.cell("Item 0").getBoundsInParent().getMinY() > 0);
        });
    }

    private static void assertShownWhole(CommandPaletteTestSupport page, String text) {
        Node cell = page.cell(text);
        assertNotNull(cell, text);
        Node viewport = page.list().lookup(".viewport");
        double top = cell.localToScene(cell.getLayoutBounds()).getMinY();
        double bottom = cell.localToScene(cell.getLayoutBounds()).getMaxY();
        assertTrue(top >= viewport.localToScene(viewport.getLayoutBounds()).getMinY() - 1.0, text);
        assertTrue(bottom <= viewport.localToScene(viewport.getLayoutBounds()).getMaxY() + 1.0, text);
    }

    // ==================== Input methods ====================

    @Test
    void composedTextIsNoQueryAndItsKeysAreNotForThePalette() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = files();
            List<String> queries = queries(page);
            page.show();
            page.type("sa");
            page.field().end();
            page.compose("v");
            assertEquals("sav", page.field().getText());
            page.key(KeyCode.ENTER);
            page.key(KeyCode.ESCAPE);
            assertTrue(page.palette.isShowing());
            assertTrue(page.log.isEmpty());
            assertEquals(List.of("sa"), queries);

            // Committed as it was composed: the text of the field does not change.
            page.commit("v");
            assertEquals("sav", page.field().getText());
            assertEquals(List.of("sa", "sav"), queries);

            // Committed as something else.
            page.compose("x");
            page.commit("e");
            assertEquals(List.of("sa", "sav", "save"), queries);
            assertEquals("Save", page.active());

            // Cancelled.
            page.compose("zz");
            page.compose("");
            assertEquals("save", page.field().getText());
            assertEquals(List.of("sa", "sav", "save"), queries);
            page.key(KeyCode.ENTER);
            assertEquals(List.of("Save"), page.log);
        });
    }

    @Test
    void cancellingAnInputMethodInALevelDoesNotLeaveIt() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = files();
            page.show();
            page.type("theme");
            page.key(KeyCode.ENTER);
            page.compose("li");
            page.key(KeyCode.DOWN);
            assertEquals("Light", page.active());
            page.key(KeyCode.BACK_SPACE);
            page.key(KeyCode.ESCAPE);
            page.compose("");
            assertEquals(List.of("Light", "Dark"), page.texts());
            page.key(KeyCode.ESCAPE);
            assertEquals("theme", page.field().getText());
        });
    }

    @Test
    void textLeftByAnInputMethodThatLosesTheFieldIsTheQuery() throws Exception {
        CommandPaletteTestSupport page = onFx(RXCommandPaletteInteractionTest::files);
        Stage stage = onFx(() -> {
            Stage window = new Stage();
            window.setScene(page.scene);
            window.show();
            window.requestFocus();
            page.show();
            return window;
        });
        try {
            waitPulses(200);
            // Outside of runFx, which would turn the assumption into a failure.
            assumeTrue(onFx(() -> page.field().isFocused()), "the test window did not receive focus");
            runFx(() -> {
                page.type("theme");
                page.key(KeyCode.ENTER);
                page.compose("da");
                assertEquals(2, page.texts().size());
                page.backButton().requestFocus();
                page.layout();
                assertEquals("da", page.field().getText());
                assertEquals(List.of("Dark"), page.texts());
                page.field().requestFocus();
                page.key(KeyCode.ENTER);
                assertEquals(List.of("Dark"), page.log);
            });
        } finally {
            runFx(stage::hide);
        }
    }

    private static List<String> queries(CommandPaletteTestSupport page) {
        List<String> queries = new ArrayList<>();
        CommandPaletteAccess.model(page.palette).snapshotProperty().addListener((observable, before, snapshot) -> {
            if (snapshot.kind() == Kind.QUERY) {
                queries.add(snapshot.query());
            }
        });
        return queries;
    }

    // ==================== Pointer ====================

    @Test
    void onlyThePrimaryButtonOnACommandThatCanBeChosenDoesSomething() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = files();
            page.show();
            page.pointerClick(page.cell("Export"), MouseButton.PRIMARY);
            page.pointerClick(page.cell("Save"), MouseButton.SECONDARY);
            page.pointerClick(page.cell("Save"), MouseButton.MIDDLE);
            assertEquals("Open", page.active());
            assertEquals(1, page.list().getSelectionModel().getSelectedIndices().size());
            assertTrue(page.palette.isShowing());
            assertSame(page.field(), page.scene.getFocusOwner());

            page.pointerClick(page.cell("Save"), MouseButton.PRIMARY);
            assertEquals(List.of("Save"), page.log);
            assertFalse(page.palette.isShowing());
        });
    }

    @Test
    void theActiveRowFollowsThePointerOnlyWhileItMoves() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = files();
            page.show();
            page.pointer(page.cell("Save"), MouseEvent.MOUSE_MOVED, MouseButton.NONE);
            assertEquals("Save", page.active());
            page.pointer(page.cell("Export"), MouseEvent.MOUSE_MOVED, MouseButton.NONE);
            assertEquals("Save", page.active());
            // The keys, and another list, with the pointer resting on the row.
            page.key(KeyCode.DOWN);
            assertEquals("Change theme", page.active());
            page.type("e");
            assertEquals("Open", page.active());
        });
    }

    @Test
    void movingThePointerToACutRowDoesNotScroll() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = new CommandPaletteTestSupport();
            for (int i = 0; i < MANY; i++) {
                page.add("Item " + i);
            }
            page.show();
            int last = page.list().getVisibleRange().lastIndex();
            double y = page.cell("Item 0").localToScene(0, 0).getY();
            CommandPaletteTestSupport.mouse(page.cell("Item " + last), MouseEvent.MOUSE_MOVED, MouseButton.NONE, 0);
            page.layout();
            assertEquals("Item " + last, page.active());
            assertEquals(y, page.cell("Item 0").localToScene(0, 0).getY());
        });
    }

    @Test
    void aDoubleClickOnACommandWithChildrenOnlyOpensThem() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = files();
            page.show();
            page.pointerClick(page.cell("Change theme"), MouseButton.PRIMARY);
            assertEquals(List.of("Light", "Dark"), page.texts());
            Node first = page.cell("Light");
            CommandPaletteTestSupport.mouse(first, MouseEvent.MOUSE_PRESSED, MouseButton.PRIMARY, 2);
            CommandPaletteTestSupport.mouse(first, MouseEvent.MOUSE_RELEASED, MouseButton.PRIMARY, 2);
            CommandPaletteTestSupport.mouse(first, MouseEvent.MOUSE_CLICKED, MouseButton.PRIMARY, 2);
            assertTrue(page.log.isEmpty());
            assertTrue(page.palette.isShowing());
            page.pointerClick(page.cell("Light"), MouseButton.PRIMARY);
            assertEquals(List.of("Light"), page.log);
        });
    }

    // ==================== Rows ====================

    @Test
    void aRowShowsOnlyWhatItsCommandHas() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = files();
            RXCommand save = page.palette.getCommands().get(2);
            save.setAccelerator(KeyCombination.valueOf("Ctrl+S"));
            save.setGraphic(new Rectangle(8, 8));
            page.show();
            assertEquals(List.of("graphic-slot", "title", "accelerator"), parts(page, "Save"));
            assertEquals(List.of("title", "unavailable"), parts(page, "Export"));
            assertEquals(List.of("title", "arrow"), parts(page, "Change theme"));
            assertTrue(page.cell("Export").isDisabled());

            // The cells are used again for other commands.
            page.type("dark");
            assertEquals(List.of("title", "path"), parts(page, "Dark"));
            assertEquals("Change theme", ((Label) page.cell("Dark").lookup(".path")).getText());
            assertFalse(page.cell("Dark").isDisabled());
            // In the level its name is over the list.
            page.type("theme");
            page.key(KeyCode.ENTER);
            assertEquals(List.of("title"), parts(page, "Dark"));
        });
    }

    private static List<String> parts(CommandPaletteTestSupport page, String text) {
        return page.cell(text).lookup(".container").getParent().lookupAll(".container > *").stream()
                .filter(Node::isManaged)
                .filter(Node::isVisible)
                .map(node -> node.getStyleClass().get(node.getStyleClass().size() - 1))
                .toList();
    }

    @Test
    void theQueryIsHighlightedOnlyWhereTheTextHasIt() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = files();
            page.palette.getCommands().get(0).getKeywords().add("export file");
            page.show();
            page.type(" EXPORT ");
            assertEquals(List.of("Export", "Open"), page.texts());
            assertEquals(List.of("EXPORT"), keywords(page, "Export"));
            assertEquals(List.of(), keywords(page, "Open"));
            page.type("");
            assertEquals(List.of(), keywords(page, "Export"));
            // Letters in order, but not next to each other.
            page.type("xpt");
            assertEquals(List.of("Export"), page.texts());
            assertEquals(List.of(), keywords(page, "Export"));
        });
    }

    private static List<String> keywords(CommandPaletteTestSupport page, String text) {
        return ((RXHighlightTextView) page.cell(text).lookup(".title")).getKeywords();
    }

    @Test
    void theApplicationSaysWhyTheListIsEmpty() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = new CommandPaletteTestSupport();
            page.palette.setEmptyText("Nothing to run");
            StringProperty noMatches = new SimpleStringProperty("Try another word");
            page.palette.noMatchesTextProperty().bind(noMatches);
            page.show();
            Label placeholder = (Label) page.list().getPlaceholder();
            assertEquals("Nothing to run", placeholder.getText());
            page.type("zzz");
            assertEquals("Try another word", placeholder.getText());
            noMatches.set("Not found");
            assertEquals("Not found", placeholder.getText());
            assertEquals("Not found", page.field().getAccessibleHelp());
            noMatches.set(null);
            assertNull(placeholder.getText());
            page.type("");
            assertEquals("Nothing to run", placeholder.getText());
        });
    }

    @Test
    void theHeadingsOfThePaletteFollowTheirTexts() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = files();
            page.show();
            page.key(KeyCode.ENTER);
            page.show();
            assertEquals(List.of("Recent", "Commands"), headings(page));
            page.palette.setRecentHeaderText("Last used");
            page.palette.setCommandsHeaderText("Everything");
            page.layout();
            assertEquals(List.of("Last used", "Everything"), headings(page));
            page.palette.setRecentHeaderText(null);
            page.palette.setCommandsHeaderText("");
            page.layout();
            assertEquals(List.of("Recent", "Commands"), headings(page), "a heading always has a text");
        });
    }

    private static List<String> headings(CommandPaletteTestSupport page) {
        return page.list().lookupAll(".rx-list-section-header-cell").stream()
                .filter(Node::isVisible)
                .sorted(Comparator.comparingDouble(Node::getLayoutY))
                .map(heading -> ((Labeled) heading).getText())
                .toList();
    }

    @Test
    void theWordOnAnUnavailableCommandCanBeChangedOrLeftOut() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = files();
            page.show();
            Label word = (Label) page.cell("Export").lookup(".unavailable");
            assertEquals("Unavailable", word.getText());
            page.palette.setUnavailableText("Not allowed");
            page.layout();
            assertEquals("Not allowed", word.getText());
            assertEquals("Export, Not allowed", page.cell("Export").getAccessibleText());
            page.palette.setUnavailableText(null);
            page.layout();
            assertFalse(word.isManaged());
            assertEquals("Export, Unavailable", page.cell("Export").getAccessibleText());
        });
    }

    @Test
    void aRowGetsTheHeightItsNewWordNeeds() throws Exception {
        runFx(() -> {
            compareWithAFreshPalette(null, "Permission required");
            compareWithAFreshPalette("Permission required", null);
        });
    }

    private static void compareWithAFreshPalette(String before, String after) {
        CommandPaletteTestSupport page = narrow(before);
        CommandPaletteTestSupport fresh = narrow(after);
        double expected = fresh.cell(LONG_TEXT).getHeight();
        assertTrue(Math.abs(expected - page.cell(LONG_TEXT).getHeight()) > 1.0,
                "the word makes a difference of one line");
        page.palette.setUnavailableText(after);
        page.layout();
        assertEquals(expected, page.cell(LONG_TEXT).getHeight(), 1.0);
        assertEquals(fresh.cell("Save").getLayoutY(), page.cell("Save").getLayoutY(), 1.0);
    }

    // As wide as a small window: with the word the text takes two lines, without it one.
    private static CommandPaletteTestSupport narrow(String unavailableText) {
        CommandPaletteTestSupport page = new CommandPaletteTestSupport();
        page.root.setStyle("-fx-font-size: 12px;");
        page.add(LONG_TEXT).setDisable(true);
        page.add("Save");
        page.palette.setUnavailableText(unavailableText);
        page.root.resize(310.0, 420.0);
        page.show();
        return page;
    }

    @Test
    void aHintWithoutTextGoesWithItsKey() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = new CommandPaletteTestSupport();
            page.add("Export").getChildren().add(page.command("PDF"));
            page.show();
            assertEquals(List.of("\u2191 \u2193 Select", "Enter Run", "Esc Close"), hints(page));
            page.palette.setRunHintText("Open");
            page.palette.setCloseHintText("Leave");
            page.palette.setBackHintText("Up");
            page.palette.setSelectHintText(null);
            assertEquals(List.of("Enter Open", "Esc Leave"), hints(page));
            page.key(KeyCode.ENTER);
            assertEquals(List.of("Enter Open", "Esc Up"), hints(page));

            Node footer = page.palette.lookup(".footer");
            page.palette.setRunHintText("");
            page.palette.setBackHintText(null);
            assertFalse(footer.isManaged(), "nothing left to show here");
            page.key(KeyCode.ESCAPE);
            assertTrue(footer.isManaged());
            assertEquals(List.of("Esc Leave"), hints(page));
        });
    }

    private static List<String> hints(CommandPaletteTestSupport page) {
        return page.palette.lookupAll(".hint").stream()
                .filter(Node::isManaged)
                .map(hint -> ((Labeled) hint.lookup(".key")).getText()
                        + " " + ((Labeled) hint.lookup(".caption")).getText())
                .toList();
    }

    @Test
    void anEmptyListSaysWhy() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport empty = new CommandPaletteTestSupport();
            empty.show();
            assertEquals("No commands", ((Label) empty.list().getPlaceholder()).getText());

            CommandPaletteTestSupport page = files();
            page.show();
            page.type("zzz");
            Label placeholder = (Label) page.list().getPlaceholder();
            assertEquals("No matching commands", placeholder.getText());
            assertEquals("No matching commands", page.field().getAccessibleHelp());
            page.palette.getCommands().clear();
            page.type("");
            assertEquals("No commands", placeholder.getText());
            page.add("New");
            page.layout();
            assertNull(page.field().getAccessibleHelp());
        });
    }

    @Test
    void aGraphicIsInTheRowOfItsCommandAndReleasedAfterwards() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = new CommandPaletteTestSupport();
            List<Node> graphics = new ArrayList<>();
            for (int i = 0; i < MANY; i++) {
                Node graphic = new Rectangle(8, 8);
                graphics.add(graphic);
                page.add("Item " + i).setGraphic(graphic);
            }
            page.show();
            assertGraphicsInPlace(page, graphics);
            for (int i = 0; i < MANY; i++) {
                page.key(KeyCode.DOWN);
            }
            assertGraphicsInPlace(page, graphics);
            page.type("item 1");
            assertGraphicsInPlace(page, graphics);

            Node replaced = graphics.get(1);
            page.palette.getCommands().get(1).setGraphic(null);
            page.layout();
            assertNull(replaced.getParent());
            graphics.set(1, new Rectangle(8, 8));
            page.palette.getCommands().get(1).setGraphic(graphics.get(1));
            page.layout();
            assertGraphicsInPlace(page, graphics);

            page.palette.close();
            for (Node graphic : graphics) {
                assertNull(graphic.getParent());
            }
        });
    }

    private static void assertGraphicsInPlace(CommandPaletteTestSupport page, List<Node> graphics) {
        RXListView.VisibleRange range = page.list().getVisibleRange();
        for (int i = range.firstIndex(); i <= range.lastIndex(); i++) {
            RXCommand command = page.list().getItems().get(i).command();
            Node graphic = command.getGraphic();
            assertTrue(graphics.contains(graphic));
            assertNotNull(graphic.getParent(), command.getText());
            Node cell = graphic.getParent().getParent().getParent();
            assertSame(page.cell(command.getText()), cell, command.getText());
        }
    }

    // ==================== Changes while it is open ====================

    @Test
    void withTheActiveCommandGoneEnterRunsNoOtherOne() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = files();
            page.show();
            page.palette.getCommands().remove(0);
            page.layout();
            assertNull(page.active());
            page.key(KeyCode.ENTER);
            assertTrue(page.palette.isShowing());
            page.key(KeyCode.DOWN);
            assertEquals("Save", page.active());
            page.palette.getCommands().get(1).setDisable(true);
            page.layout();
            assertNull(page.active());
            assertTrue(page.cell("Save").isDisabled());
            page.key(KeyCode.ENTER);
            assertTrue(page.log.isEmpty());
        });
    }

    @Test
    void changesOfACommandShowInItsRow() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = files();
            page.show();
            RXCommand open = page.palette.getCommands().get(0);
            open.setText("Open file");
            open.setAccelerator(KeyCombination.valueOf("Ctrl+O"));
            page.layout();
            assertEquals("Open file", page.active());
            assertEquals(List.of("title", "accelerator"), parts(page, "Open file"));
            assertEquals("Open file, " + open.getAccelerator().getDisplayText(),
                    page.cell("Open file").getAccessibleText());
            page.palette.getCommands().get(1).setDisable(false);
            page.layout();
            assertFalse(page.cell("Export").isDisabled());
            assertEquals(List.of("title"), parts(page, "Export"));
            page.palette.setPromptText("Find");
            assertEquals("Find", page.field().getPromptText());
        });
    }

    @Test
    void aLevelWhoseCommandGoesReturnsToTheRoot() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = files();
            page.show();
            page.type("theme");
            page.key(KeyCode.ENTER);
            page.palette.getCommands().remove(3);
            page.layout();
            assertEquals("theme", page.field().getText());
            assertTrue(page.texts().isEmpty());
            assertFalse(page.backButton().isVisible());
            assertTrue(page.palette.isShowing());
        });
    }

    // ==================== Accessibility ====================

    @Test
    void theFieldReportsTheRowThatIsActive() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = new CommandPaletteTestSupport();
            for (int i = 0; i < MANY; i++) {
                page.add("Item " + i);
            }
            page.show();
            TextField field = page.field();
            assertSame(page.cell("Item 0"), field.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));
            for (int i = 0; i < MANY; i++) {
                page.key(KeyCode.DOWN);
            }
            Node last = page.cell("Item " + (MANY - 1));
            assertNotNull(last);
            assertSame(last, field.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));
            assertEquals(true, last.queryAccessibleAttribute(AccessibleAttribute.SELECTED));

            // Not a cell that still shows the rows before the query.
            page.type("item");
            page.field().setText("item 5");
            assertNull(field.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));
            page.layout();
            assertSame(page.cell("Item 5"), field.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));
            page.type("");
            for (int i = 0; i < MANY; i++) {
                page.key(KeyCode.DOWN);
            }

            // Not the first row in its place.
            page.palette.getCommands().remove(MANY - 1);
            page.layout();
            assertNull(field.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));
        });
    }

    @Test
    void rowsAreDescribedAndCanBeRunByAScreenReader() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = files();
            page.show();
            assertEquals("Export, Unavailable", page.cell("Export").getAccessibleText());
            assertEquals("Change theme, opens more commands", page.cell("Change theme").getAccessibleText());
            page.cell("Export").executeAccessibleAction(AccessibleAction.FIRE);
            assertTrue(page.palette.isShowing());
            page.cell("Change theme").executeAccessibleAction(AccessibleAction.FIRE);
            page.layout();
            assertEquals(List.of("Light", "Dark"), page.texts());
            page.cell("Dark").executeAccessibleAction(AccessibleAction.FIRE);
            assertEquals(List.of("Dark"), page.log);
        });
    }

    // ==================== Skins ====================

    @Test
    void aSkinThatIsNotInstalledTakesNothing() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = files();
            Node graphic = new Rectangle(8, 8);
            page.palette.getCommands().get(0).setGraphic(graphic);
            page.show();
            Node parent = graphic.getParent();
            int children = page.palette.getChildrenUnmodifiable().size();
            RXCommandPaletteSkin spare = new OtherSkin(page.palette);
            page.type("o");
            assertEquals(children, page.palette.getChildrenUnmodifiable().size());
            assertSame(parent, graphic.getParent());
            // Also once the palette gets a skin, but another one.
            page.palette.setSkin(new OtherSkin(page.palette));
            page.layout();
            assertEquals(children, page.palette.getChildrenUnmodifiable().size());
            spare.dispose();
            page.key(KeyCode.DOWN);
            page.key(KeyCode.ENTER);
            assertEquals(1, page.log.size());
        });
    }

    @Test
    void anotherSkinGoesOnWhereTheFirstOneStopped() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = files();
            Node graphic = new Rectangle(8, 8);
            page.palette.getCommands().get(3).getChildren().get(1).setGraphic(graphic);
            page.show();
            page.type("theme");
            page.key(KeyCode.ENTER);
            page.type("a");
            TextField oldField = page.field();

            page.palette.setSkin(new OtherSkin(page.palette));
            page.layout();
            assertNotSame(oldField, page.field());
            assertEquals(1, page.palette.getChildrenUnmodifiable().size());
            assertEquals("a", page.field().getText());
            assertEquals("Dark", page.active());
            assertSame(page.field(), page.scene.getFocusOwner());
            assertGraphicsInPlace(page, List.of(graphic));
            oldField.setText("light");
            assertEquals("a", page.field().getText());

            page.key(KeyCode.ESCAPE);
            assertEquals("theme", page.field().getText());
            page.key(KeyCode.ENTER);
            page.type("dark");
            page.key(KeyCode.ENTER);
            assertEquals(List.of("Dark"), page.log);
        });
    }

    @Test
    void withoutASkinNothingOfTheOldOneIsLeft() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = files();
            Node graphic = new Rectangle(8, 8);
            page.palette.getCommands().get(0).setGraphic(graphic);
            page.show();
            page.palette.setSkin(null);
            assertNull(graphic.getParent());
            assertTrue(page.palette.getChildrenUnmodifiable().isEmpty());
            page.palette.close();
            assertFalse(page.palette.isShowing());

            page.palette.setSkin(new OtherSkin(page.palette));
            page.show();
            page.key(KeyCode.ENTER);
            assertEquals(List.of("Open"), page.log);
        });
    }

    private static final class OtherSkin extends RXCommandPaletteSkin {

        private OtherSkin(RXCommandPalette palette) {
            super(palette);
        }
    }
}
