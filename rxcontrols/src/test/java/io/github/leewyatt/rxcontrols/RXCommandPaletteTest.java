package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXDialogEvent;
import io.github.leewyatt.rxcontrols.internal.CommandPaletteAccess;
import io.github.leewyatt.rxcontrols.internal.CommandPaletteModel.Kind;
import javafx.application.Application;
import javafx.event.ActionEvent;
import javafx.event.Event;
import javafx.event.EventHandler;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The public API of {@link RXCommandPalette} with its real dialog: showing it and failing
 * to, the ways out that run nothing, and running a command exactly once, after the palette
 * has closed, whatever happens to the commands on the way.
 */
class RXCommandPaletteTest {

    @BeforeAll
    static void start() throws InterruptedException {
        PulseTestSupport.startToolkit();
        Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA);
    }

    // ==================== Defaults and properties ====================

    @Test
    void startsHiddenAndEmpty() throws Exception {
        runFx(() -> {
            RXCommandPalette palette = new RXCommandPalette();
            assertFalse(palette.isShowing());
            assertTrue(palette.getCommands().isEmpty());
            assertTrue(palette.getRecentCommands().isEmpty());
            assertEquals(3, palette.getRecentCapacity());
            assertNotNull(palette.getPromptText());
            assertTrue(palette.getStyleClass().contains("rx-command-palette"));
            palette.close();
            assertFalse(palette.isShowing());
        });
    }

    @Test
    void thePromptMayBeLeftOut() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = new CommandPaletteTestSupport();
            page.palette.setPromptText(null);
            page.show();
            assertNull(page.field().getPromptText());
            assertNotNull(page.field().getAccessibleText());
            page.palette.setPromptText("Go to");
            assertEquals("Go to", page.field().getPromptText());
        });
    }

    @Test
    void recentCommandsAreReadOnlyAndKeptByTheirOwnPalette() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = new CommandPaletteTestSupport();
            RXCommand open = page.add("Open");
            RXCommand save = page.add("Save");
            page.show();
            page.key(KeyCode.ENTER);
            page.show();
            page.type("save");
            page.key(KeyCode.ENTER);
            assertEquals(List.of(save, open), page.palette.getRecentCommands());
            assertThrows(UnsupportedOperationException.class, () -> page.palette.getRecentCommands().clear());

            page.palette.setRecentCapacity(1);
            assertEquals(List.of(save), page.palette.getRecentCommands());
            page.palette.setRecentCapacity(-4);
            assertEquals(-4, page.palette.getRecentCapacity());
            assertTrue(page.palette.getRecentCommands().isEmpty());

            page.palette.setRecentCapacity(2);
            page.show();
            page.key(KeyCode.ENTER);
            assertEquals(List.of(open), page.palette.getRecentCommands());
            page.palette.clearRecentCommands();
            assertTrue(page.palette.getRecentCommands().isEmpty());
        });
    }

    // ==================== Showing ====================

    @Test
    void showNeedsAnOwnerBelowAnOverlayPane() throws Exception {
        runFx(() -> {
            RXCommandPalette palette = new RXCommandPalette();
            List<Boolean> changes = new ArrayList<>();
            palette.showingProperty().addListener((observable, before, showing) -> changes.add(showing));
            assertThrows(NullPointerException.class, () -> palette.show(null));
            assertThrows(IllegalStateException.class, () -> palette.show(new Button()), "no scene");
            Button bare = new Button();
            new Scene(new StackPane(bare));
            assertThrows(IllegalStateException.class, () -> palette.show(bare), "no overlay pane");
            assertFalse(palette.isShowing());
            assertNull(palette.getScene());
            assertEquals(Kind.CLOSE, CommandPaletteAccess.model(palette).getSnapshot().kind());

            // A failed show leaves nothing behind that keeps the next one from working.
            Button owner = new Button();
            RXOverlayPane root = new RXOverlayPane(new StackPane(owner));
            new Scene(root, 800.0, 600.0);
            palette.show(owner);
            assertTrue(palette.isShowing());
            assertSame(root.getScene(), palette.getScene());
            assertEquals(List.of(true), changes);
        });
    }

    @Test
    void showingItAgainOnlyMovesTheFocusToTheField() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = new CommandPaletteTestSupport();
            RXCommand theme = new RXCommand("Change theme");
            theme.getChildren().addAll(page.command("Dark"), page.command("Darker"));
            page.palette.getCommands().add(theme);
            page.show();
            page.key(KeyCode.ENTER);
            page.type("dar");
            page.backButton().requestFocus();

            Button elsewhere = new Button();
            new Scene(new RXOverlayPane(new StackPane(elsewhere)));
            page.palette.show(elsewhere);
            assertSame(page.scene, page.palette.getScene());
            assertSame(page.field(), page.scene.getFocusOwner());
            assertEquals("dar", page.field().getText());
            assertEquals(List.of("Dark", "Darker"), page.texts());
        });
    }

    @Test
    void everySessionStartsAtTheRootWithAnEmptyQuery() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = new CommandPaletteTestSupport();
            page.add("Open");
            page.add("Save");
            page.show();
            page.type("save");
            assertEquals(List.of("Save"), page.texts());
            page.palette.close();
            page.show();
            assertEquals("", page.field().getText());
            assertEquals(List.of("Open", "Save"), page.texts());
            assertEquals("Open", page.active());
        });
    }

    @Test
    void withoutCommandsItStillOpensAndEnterDoesNothing() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = new CommandPaletteTestSupport();
            page.owner.setDefaultButton(true);
            page.owner.setOnAction(event -> page.log.add("default button"));
            page.show();
            assertSame(page.field(), page.scene.getFocusOwner());
            page.key(KeyCode.ENTER);
            page.key(KeyCode.DOWN);
            assertTrue(page.log.isEmpty(), "Enter does not reach the window behind");
            assertTrue(page.palette.isShowing());
            page.key(KeyCode.ESCAPE);
            assertFalse(page.palette.isShowing());
        });
    }

    // ==================== Cancelling ====================

    @Test
    void escapeTheBackdropAndCloseRunNothing() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = new CommandPaletteTestSupport();
            page.add("Open");
            page.show();
            page.key(KeyCode.ESCAPE);
            assertFalse(page.palette.isShowing());
            assertNull(page.palette.getScene());
            assertSame(page.owner, page.scene.getFocusOwner());

            page.show();
            page.click(page.dialog().lookup(".rx-backdrop"));
            assertFalse(page.palette.isShowing());

            page.show();
            page.palette.close();
            assertFalse(page.palette.isShowing());

            assertTrue(page.log.isEmpty());
            assertTrue(page.palette.getRecentCommands().isEmpty());
        });
    }

    // ==================== Running ====================

    @Test
    void aCommandRunsOnceAfterThePaletteHasClosed() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = new CommandPaletteTestSupport();
            AtomicReference<ActionEvent> received = new AtomicReference<>();
            RXCommand open = new RXCommand("Open", event -> {
                received.set(event);
                page.log.add("run, showing " + page.palette.isShowing() + ", in a scene "
                        + (page.palette.getScene() != null) + ", recent " + page.palette.getRecentCommands().size());
            });
            page.palette.getCommands().add(open);
            page.scene.focusOwnerProperty().addListener((observable, before, node) -> page.log.add(
                    "focus " + (node == page.owner ? "owner" : node == null ? "none" : "palette")));
            page.palette.showingProperty().addListener(
                    (observable, before, showing) -> page.log.add("showing " + showing));
            page.show();
            assertEquals(List.of("focus owner", "showing true", "focus palette"), page.log);

            page.log.clear();
            page.key(KeyCode.ENTER);
            assertEquals(List.of("focus owner", "showing false", "run, showing false, in a scene false, recent 0"),
                    page.log);
            assertSame(open, received.get().getSource());
            assertSame(page.palette, received.get().getTarget());
            assertEquals(List.of(open), page.palette.getRecentCommands());
        });
    }

    @Test
    void aClosedPaletteKeepsNeitherItsOwnerNorTheCommand() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = new CommandPaletteTestSupport();
            page.add("Open");
            page.show();
            RXDialog<?> dialog = page.dialog();
            assertSame(page.owner, dialog.getOwner());
            page.key(KeyCode.ENTER);
            assertEquals(List.of("Open"), page.log);
            assertNull(dialog.getOwner());
            assertNull(dialog.getResult());
        });
    }

    @Test
    void aStylesheetCannotPutATransitionBeforeTheCommand() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = new CommandPaletteTestSupport();
            page.root.getStylesheets().add("data:text/css,"
                    + ".rx-dialog%20%7B%20-fx-animated:%20true;%20-rx-close-button-visible:%20true;%20%7D");
            RXDialog<?> other = new RXDialog<>();
            other.setAnimated(false);
            other.show(page.owner);
            page.layout();
            assertTrue(other.isAnimated(), "the stylesheet reaches dialogs");
            other.close();

            page.add("Open");
            page.show();
            assertFalse(page.dialog().isCloseButtonVisible());
            page.press(page.field(), KeyCode.ENTER);
            assertEquals(List.of("Open"), page.log);
        });
    }

    @Test
    void theHandlerMayShowTheNextDialogOrThePaletteAgain() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = new CommandPaletteTestSupport();
            Button inside = new Button("OK");
            RXDialog<Object> next = new RXDialog<>();
            next.setAnimated(false);
            next.setContent(inside);
            RXCommand settings = new RXCommand("Settings", event -> next.show(page.owner));
            RXCommand again = new RXCommand("Again", event -> page.palette.show(page.owner));
            page.palette.getCommands().addAll(settings, again);

            page.show();
            page.key(KeyCode.ENTER);
            assertTrue(next.isShowing());
            assertSame(inside, page.scene.getFocusOwner());
            next.close();

            page.show();
            page.type("again");
            page.key(KeyCode.ENTER);
            assertTrue(page.palette.isShowing());
            assertSame(page.field(), page.scene.getFocusOwner());
            assertEquals("", page.field().getText());
            assertEquals(List.of(again, settings), page.palette.getRecentCommands());
            assertEquals(List.of("Again", "Settings"), page.texts());
        });
    }

    @Test
    void aPaletteShownAgainByTheHandlerStartsWithThatCommand() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = new CommandPaletteTestSupport();
            page.add("Settings");
            page.palette.getCommands().add(new RXCommand("Again", event -> page.palette.show(page.owner)));
            page.add("Third");
            page.show();
            page.key(KeyCode.DOWN);
            page.key(KeyCode.ENTER);
            assertEquals(List.of("Again", "Settings", "Third"), page.texts());
            assertEquals("Again", page.active());
            // The heading that came with the first recent command is in view.
            assertTrue(page.cell("Again").getBoundsInParent().getMinY() > 0.0);
            page.key(KeyCode.ENTER);
            assertEquals("Again", page.active());
        });
    }

    @Test
    void aFailingHandlerIsReportedAndNotRemembered() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = new CommandPaletteTestSupport();
            RuntimeException failure = new IllegalStateException("not now");
            RXCommand broken = new RXCommand("Broken", event -> {
                throw failure;
            });
            page.palette.getCommands().add(broken);
            List<Throwable> reported = new ArrayList<>();
            Thread thread = Thread.currentThread();
            Thread.UncaughtExceptionHandler before = thread.getUncaughtExceptionHandler();
            thread.setUncaughtExceptionHandler((ignored, error) -> reported.add(error));
            try {
                page.show();
                page.key(KeyCode.ENTER);
            } finally {
                thread.setUncaughtExceptionHandler(before);
            }
            assertEquals(List.of(failure), reported);
            assertFalse(page.palette.isShowing());
            assertTrue(page.palette.getRecentCommands().isEmpty());

            broken.setOnAction(event -> page.log.add("works"));
            page.show();
            page.key(KeyCode.ENTER);
            assertEquals(List.of("works"), page.log);
        });
    }

    // ==================== A consumed close request ====================

    @Test
    void aConsumedCloseRequestKeepsThePaletteAndForgetsTheCommand() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = new CommandPaletteTestSupport();
            page.add("Open");
            EventHandler<RXDialogEvent> veto = Event::consume;
            page.root.addEventHandler(RXDialogEvent.CLOSE_REQUEST, veto);
            page.show();
            page.key(KeyCode.ENTER);
            assertTrue(page.palette.isShowing());
            assertTrue(page.log.isEmpty());

            page.root.removeEventHandler(RXDialogEvent.CLOSE_REQUEST, veto);
            page.key(KeyCode.ESCAPE);
            assertFalse(page.palette.isShowing());
            assertTrue(page.log.isEmpty(), "cancelling does not run the command asked for before");

            page.root.addEventHandler(RXDialogEvent.CLOSE_REQUEST, veto);
            page.show();
            page.key(KeyCode.ENTER);
            page.root.removeEventHandler(RXDialogEvent.CLOSE_REQUEST, veto);
            page.key(KeyCode.ENTER);
            assertFalse(page.palette.isShowing());
            assertEquals(List.of("Open"), page.log);
        });
    }

    // ==================== Commands that change while the palette closes ====================

    @Test
    void aCommandChangedWhileClosingDoesNotRun() throws Exception {
        runFx(() -> {
            assertNothingRuns((page, open) -> page.palette.getCommands().set(0, page.command("Open")));
            assertNothingRuns((page, open) -> page.palette.getCommands().remove(open));
            assertNothingRuns((page, open) -> open.setDisable(true));
            assertNothingRuns((page, open) -> open.setOnAction(event -> page.log.add("other")));
            assertNothingRuns((page, open) -> open.getChildren().add(page.command("Child")));
            assertNothingRuns((page, open) -> {
                page.palette.getCommands().remove(open);
                RXCommand parent = new RXCommand("Parent");
                parent.getChildren().add(open);
                page.palette.getCommands().add(parent);
            });
        });
    }

    private interface Change {
        void apply(CommandPaletteTestSupport page, RXCommand command);
    }

    private static void assertNothingRuns(Change change) {
        CommandPaletteTestSupport page = new CommandPaletteTestSupport();
        RXCommand open = page.add("Open");
        page.add("Save");
        page.root.addEventHandler(RXDialogEvent.CLOSE_REQUEST, event -> change.apply(page, open));
        page.show();
        page.key(KeyCode.ENTER);
        assertFalse(page.palette.isShowing());
        assertTrue(page.log.isEmpty());
        assertTrue(page.palette.getRecentCommands().isEmpty());
    }

    @Test
    void aCommandOnlyRenamedWhileClosingRuns() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = new CommandPaletteTestSupport();
            RXCommand open = page.add("Open");
            page.root.addEventHandler(RXDialogEvent.CLOSE_REQUEST, event -> open.setText("Open file"));
            page.show();
            page.key(KeyCode.ENTER);
            assertEquals(List.of("Open"), page.log);
            assertEquals(List.of(open), page.palette.getRecentCommands());
        });
    }

    // ==================== Mouse ====================

    @Test
    void aClickRunsTheCommandItBeganOn() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = new CommandPaletteTestSupport();
            page.add("Open");
            page.add("Save");
            page.show();
            page.click(page.cell("Save"));
            assertEquals(List.of("Save"), page.log);

            // The row under the pointer turns into another command between press and release.
            page.palette.clearRecentCommands();
            page.log.clear();
            page.show();
            CommandPaletteTestSupport.mouse(page.cell("Save"), MouseEvent.MOUSE_PRESSED, MouseButton.PRIMARY, 1);
            page.palette.getCommands().set(1, page.command("Save"));
            page.layout();
            CommandPaletteTestSupport.mouse(page.cell("Save"), MouseEvent.MOUSE_CLICKED, MouseButton.PRIMARY, 1);
            assertTrue(page.log.isEmpty());
            assertTrue(page.palette.isShowing());
        });
    }
}
