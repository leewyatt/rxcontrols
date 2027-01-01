package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXDialogEvent;
import io.github.leewyatt.rxcontrols.layout.RXBox;
import io.github.leewyatt.rxcontrols.RXDialog.CloseReason;
import javafx.animation.Interpolator;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.event.Event;
import javafx.event.EventHandler;
import javafx.event.EventTarget;
import javafx.event.EventType;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Point2D;
import javafx.scene.AccessibleAction;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.SubScene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Control;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.Spinner;
import javafx.scene.control.SplitMenuButton;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeTableColumn;
import javafx.scene.control.TreeTableView;
import javafx.scene.control.TreeView;
import javafx.scene.control.cell.TextFieldListCell;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;
import javafx.util.converter.DefaultStringConverter;
import javafx.util.converter.IntegerStringConverter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Headless tests for {@link RXDialog}: property defaults, the show / attach +
 * detach lifecycle, and the close gate's pure logic — result conversion, the
 * {@code CLOSE_REQUEST} veto (also from a parent), candidate derivation per
 * {@link CloseReason}, and ordered lifecycle events. Escape runs in a shown window:
 * the focused control uses it first (an open picker, an edit, a text selection),
 * and only an unused Escape closes the dialog; a list or a table that is not
 * editing does not keep it. Animation is turned off so the gate
 * runs synchronously. Stacked dialogs (backdrop, focus, Tab) are checked in a shown
 * window; the animated transitions are real-device checks.
 */
public class RXDialogTest {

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
        // Pin Modena so the dialog card's -rx-surface -> -fx-background alias resolves
        // deterministically regardless of a prior test class's user-agent stylesheet.
        Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA);
        // Hiding the last test window must not shut the toolkit down for later tests.
        Platform.setImplicitExit(false);
    }

    // ==================== Defaults ====================

    @Test
    public void defaultsAreSensible() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = new RXDialog<>();
            assertFalse(dialog.isShowing(), "a fresh dialog is hidden");
            assertEquals(RXDialog.TransitionOrigin.CENTER, dialog.getTransitionOrigin());
            assertTrue(dialog.isAnimated());
            assertTrue(dialog.isModal());
            assertTrue(dialog.isCloseOnEscape());
            assertTrue(dialog.isCloseOnBackdropClick());
            assertEquals(RXDialog.ActionsLayout.BOX, dialog.getActionsLayout());
            assertNull(dialog.getResult());
            assertNull(dialog.getContent());
            assertTrue(dialog.getButtonTypes().isEmpty());
        });
    }

    @Test
    public void transitionOriginIsStyleableAsRxTransitionOrigin() throws Exception {
        // Locks the string contracts a rename can leave behind while Java still compiles:
        // the property name and the CSS property an application stylesheet writes.
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog(ButtonType.OK);
            assertEquals("transitionOrigin", dialog.transitionOriginProperty().getName());
            dialog.setStyle("-rx-transition-origin: left;");
            Region owner = new Region();
            RXOverlayPane root = new RXOverlayPane(new StackPane(owner));
            new Scene(root, 400, 300);
            dialog.show(owner);
            root.applyCss();

            assertEquals(RXDialog.TransitionOrigin.LEFT, dialog.getTransitionOrigin());
            dialog.close();
        });
    }

    // ==================== Transition origin timing ====================

    @Test
    public void transitionOriginChangedMidOpenDoesNotRedirectTheCard() throws Exception {
        RXDialog<ButtonType> dialog = showSlowDialog(RXDialog.TransitionOrigin.LEFT);
        try {
            awaitNextFrame(dialog);
            runOnFx(() -> {
                assertTrue(card(dialog).getTranslateX() < 0.0, "the card slides in from the left");
                dialog.setTransitionOrigin(RXDialog.TransitionOrigin.RIGHT);
            });
            awaitNextFrame(dialog);
            runOnFx(() -> assertTrue(card(dialog).getTranslateX() < 0.0,
                    "a change mid-open keeps the card on its path"));
        } finally {
            runOnFx(() -> stopAndClose(dialog));
        }
    }

    @Test
    public void reversalKeepsTheOriginAndTheNextShowFromRestUsesTheNewOne() throws Exception {
        RXDialog<ButtonType> dialog = showSlowDialog(RXDialog.TransitionOrigin.LEFT);
        try {
            awaitNextFrame(dialog);
            runOnFx(() -> {
                dialog.setTransitionOrigin(RXDialog.TransitionOrigin.RIGHT);
                // A short close, so the test can wait for the dialog to come to rest.
                dialog.setAnimationDuration(Duration.millis(200.0));
                dialog.close();
            });
            awaitNextFrame(dialog);
            runOnFx(() -> assertTrue(card(dialog).getTranslateX() < 0.0,
                    "closing mid-open retraces the path back to the left"));
            awaitFx(() -> dialog.getScene() == null, "the close did not finish");

            runOnFx(() -> {
                dialog.setAnimationDuration(Duration.minutes(10.0));
                dialog.show();
            });
            awaitNextFrame(dialog);
            runOnFx(() -> assertTrue(card(dialog).getTranslateX() > 0.0,
                    "the next show from rest uses the new origin"));
        } finally {
            runOnFx(() -> stopAndClose(dialog));
        }
    }

    // ==================== Lifecycle ====================

    @Test
    public void showAttachesAndActionButtonClosesWithResult() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog(ButtonType.CANCEL, ButtonType.OK);
            List<RXDialogEvent> events = recordEvents(dialog);
            AtomicReference<ButtonType> delivered = new AtomicReference<>();
            dialog.setResultHandler(delivered::set);

            Region owner = new Region();
            Scene scene = new Scene(new RXOverlayPane(new StackPane(owner)), 400, 300);
            dialog.show(owner);

            assertTrue(dialog.isShowing(), "shown after show()");
            assertNotNull(dialog.getScene(), "attached to the owner's scene");
            assertSame(scene, dialog.getScene());

            // The skin fires this exact call when an action button is clicked.
            dialog.requestClose(ButtonType.OK, CloseReason.ACTION_BUTTON);

            assertFalse(dialog.isShowing(), "hidden after close");
            assertNull(dialog.getScene(), "detached from the scene after hide");
            assertEquals(ButtonType.OK, dialog.getResult());
            assertEquals(ButtonType.OK, delivered.get(), "resultHandler received the result");

            assertEquals(
                    List.of(RXDialogEvent.SHOWING, RXDialogEvent.SHOWN,
                            RXDialogEvent.CLOSE_REQUEST, RXDialogEvent.HIDING, RXDialogEvent.HIDDEN),
                    events.stream().map(e -> e.getEventType()).toList(),
                    "lifecycle events fire in order");
        });
    }

    @Test
    public void closeRequestVetoKeepsDialogOpen() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog(ButtonType.OK);
            AtomicReference<ButtonType> delivered = new AtomicReference<>();
            dialog.setResultHandler(delivered::set);
            EventHandler<RXDialogEvent> veto = Event::consume;
            dialog.addEventHandler(RXDialogEvent.CLOSE_REQUEST, veto);

            Region owner = new Region();
            new Scene(new RXOverlayPane(new StackPane(owner)), 400, 300);
            dialog.show(owner);

            dialog.requestClose(ButtonType.OK, CloseReason.ACTION_BUTTON);

            assertTrue(dialog.isShowing(), "veto keeps the dialog open");
            assertNull(dialog.getResult(), "no result is set on a vetoed close");
            assertNull(delivered.get(), "resultHandler is not called on a vetoed close");

            // Lift the veto and close so no shown dialog leaks into a later test.
            dialog.removeEventHandler(RXDialogEvent.CLOSE_REQUEST, veto);
            dialog.close();
            assertFalse(dialog.isShowing(), "closes once the veto is lifted");
        });
    }

    @Test
    public void dismissReasonsDeriveTheCancelButtonTypeAsCandidate() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog(ButtonType.CANCEL, ButtonType.OK);
            List<RXDialogEvent> events = recordEvents(dialog);

            Region owner = new Region();
            new Scene(new RXOverlayPane(new StackPane(owner)), 400, 300);
            dialog.show(owner);

            // ESC / backdrop / close-button dismissals carry no explicit candidate;
            // the gate derives the cancel-type button.
            dialog.requestClose(null, CloseReason.ESCAPE);

            assertEquals(ButtonType.CANCEL, dialog.getResult(),
                    "ESC derives the cancel-type button as the candidate");
            RXDialogEvent hidden = events.stream()
                    .filter(e -> e.getEventType() == RXDialogEvent.HIDDEN).findFirst().orElseThrow();
            assertEquals(ButtonType.CANCEL, hidden.getButtonType());
            assertEquals(CloseReason.ESCAPE, hidden.getCloseReason());
        });
    }

    @Test
    public void nullResultConverterCastsTheCandidate() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = new RXDialog<>();
            dialog.setAnimated(false);
            dialog.getButtonTypes().setAll(ButtonType.OK);
            // No resultConverter set.

            Region owner = new Region();
            new Scene(new RXOverlayPane(new StackPane(owner)), 400, 300);
            dialog.show(owner);
            dialog.close(ButtonType.OK);

            assertEquals(ButtonType.OK, dialog.getResult(),
                    "with no converter the candidate button type is the result");
        });
    }

    @Test
    public void setResultDoesNotClose() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog(ButtonType.OK);
            Region owner = new Region();
            new Scene(new RXOverlayPane(new StackPane(owner)), 400, 300);
            dialog.show(owner);

            dialog.setResult(ButtonType.OK);

            assertTrue(dialog.isShowing(), "setResult must not close the dialog");
            dialog.close(); // cleanup: do not leak a shown dialog into a later test
        });
    }

    @Test
    public void reshowFromOnResultKeepsDialogAttached() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog(ButtonType.OK);
            Region owner = new Region();
            new Scene(new RXOverlayPane(new StackPane(owner)), 400, 300);

            AtomicInteger reshows = new AtomicInteger();
            dialog.setResultHandler(result -> {
                if (reshows.getAndIncrement() == 0) {
                    dialog.show(owner); // chain a new dialog from the result callback
                }
            });

            dialog.show(owner);
            dialog.close(ButtonType.OK); // -> hide completes -> resultHandler re-shows once

            assertTrue(dialog.isShowing(), "a re-show from resultHandler must leave the dialog shown");
            assertNotNull(dialog.getScene(), "the re-shown dialog must stay attached (not torn out by a trailing detach)");

            dialog.close(ButtonType.OK); // cleanup: second result does not re-show
            assertFalse(dialog.isShowing());
        });
    }

    @Test
    public void showDuringTheCloseTransitionDeliversThatClose() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog(ButtonType.OK);
            Region owner = new Region();
            RXOverlayPane pane = new RXOverlayPane(new StackPane(owner));
            new Scene(pane, 400, 300);
            List<Object> delivered = new ArrayList<>();
            dialog.addEventHandler(RXDialogEvent.HIDDEN, event -> delivered.add(event.getEventType()));
            dialog.setResultHandler(delivered::add);
            dialog.show(owner);
            dialog.setAnimated(true);
            dialog.setAnimationDuration(Duration.minutes(10.0));
            dialog.close(ButtonType.OK);
            assertTrue(delivered.isEmpty(), "the close is in its transition");

            dialog.show(owner);
            assertEquals(List.of(RXDialogEvent.HIDDEN, ButtonType.OK), delivered,
                    "showing again settles the running close first");
            assertTrue(dialog.isShowing());
            assertSame(pane, dialog.getParent().getParent());

            stopAndClose(dialog);
        });
    }

    @Test
    public void reentrantCloseFromHandlerDoesNotDoubleClose() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog(ButtonType.OK);
            List<RXDialogEvent> events = recordEvents(dialog);
            // A handler that itself requests a close must not recurse or emit a second
            // HIDING after HIDDEN: the re-entrant close is swallowed by the close gate.
            dialog.addEventHandler(RXDialogEvent.CLOSE_REQUEST, e -> dialog.close());

            Region owner = new Region();
            new Scene(new RXOverlayPane(new StackPane(owner)), 400, 300);
            dialog.show(owner);
            dialog.requestClose(ButtonType.OK, CloseReason.ACTION_BUTTON);

            assertFalse(dialog.isShowing(), "dialog closes exactly once");
            List<EventType<? extends Event>> types =
                    events.stream().map(RXDialogEvent::getEventType).toList();
            assertEquals(1, types.stream().filter(t -> t == RXDialogEvent.HIDING).count(),
                    "exactly one HIDING despite the re-entrant close");
            assertEquals(1, types.stream().filter(t -> t == RXDialogEvent.HIDDEN).count(),
                    "exactly one HIDDEN");
            assertSame(RXDialogEvent.HIDDEN, types.get(types.size() - 1),
                    "HIDDEN is terminal (no spurious HIDING fires after it)");
        });
    }

    @Test
    public void stackedModalSuppressesTheLowerBackdrop() throws Exception {
        runOnFx(() -> {
            Region owner = new Region();
            new Scene(new RXOverlayPane(new StackPane(owner)), 400, 300);

            RXDialog<ButtonType> lower = newDialog(ButtonType.OK);
            RXDialog<ButtonType> upper = newDialog(ButtonType.OK);
            lower.show(owner);
            upper.show(owner);

            Node lowerBackdrop = lower.lookup(".rx-dialog > .rx-backdrop");
            Node upperBackdrop = upper.lookup(".rx-dialog > .rx-backdrop");
            assertNotNull(lowerBackdrop, "the lower dialog has a backdrop node");
            assertNotNull(upperBackdrop, "the upper dialog has a backdrop node");
            assertTrue(lowerBackdrop instanceof RXBackdrop, "dialog backdrop uses RXBackdrop");
            assertTrue(upperBackdrop instanceof RXBackdrop, "dialog backdrop uses RXBackdrop");
            assertFalse(lowerBackdrop.isVisible(),
                    "a dialog covered by another suppresses its own backdrop (one merged backdrop)");
            assertTrue(upperBackdrop.isVisible(), "the top-most dialog shows its backdrop");

            upper.close();
            assertTrue(lowerBackdrop.isVisible(),
                    "closing the top dialog restores the now-top-most dialog's backdrop");

            lower.close();
        });
    }

    @Test
    public void stackedBackdropStaysFullSoItDoesNotFlashOnOpen() throws Exception {
        // A second modal dialog opening over a first must show its backdrop at full opacity
        // immediately, not fade in from 0 — otherwise the swap between the just-hidden lower
        // backdrop and this fading one flashes the scene through (the stacked-open backdrop flicker).
        runOnFx(() -> {
            Region owner = new Region();
            new Scene(new RXOverlayPane(new StackPane(owner)), 400, 300);

            // Animated (default) so a solo backdrop would fade in over the open transition; the fix
            // makes the stacked backdrop skip the fade.
            RXDialog<ButtonType> lower = new RXDialog<>();
            RXDialog<ButtonType> upper = new RXDialog<>();

            lower.show(owner);
            upper.show(owner);

            // Right after show, before any animation frame, the stacked backdrop is already full.
            Node upperBackdrop = upper.lookup(".rx-dialog > .rx-backdrop");
            assertNotNull(upperBackdrop, "the upper dialog has a backdrop node");
            assertEquals(1.0, upperBackdrop.getOpacity(), 0.001,
                    "the stacked backdrop starts full immediately (no fade-in flash)");

            // Teardown: stop the open animations and detach synchronously.
            upper.setAnimated(false);
            lower.setAnimated(false);
            upper.close();
            lower.close();
        });
    }

    @Test
    public void aNonModalDialogAboveAModalOneLeavesTheBackdropWithTheModalOne() throws Exception {
        AtomicReference<StackWindow> holder = new AtomicReference<>();
        runOnFx(() -> {
            StackWindow window = openStackWindow();
            holder.set(window);
            window.show(stackedDialog(true, "in lower"));
            window.show(stackedDialog(false, "in upper"));
        });
        StackWindow window = holder.get();
        try {
            awaitPulses(window.scene());
            runOnFx(() -> {
                RXDialog<?> lower = window.dialogs().get(0);
                RXDialog<?> upper = window.dialogs().get(1);
                Node lowerBackdrop = backdrop(lower);
                assertTrue(lowerBackdrop.isVisible(), "the modal dialog below keeps its backdrop");
                assertFalse(lowerBackdrop.isMouseTransparent(), "and it still blocks the page");
                assertFalse(backdrop(upper).isVisible(), "the non-modal dialog adds none");

                lowerBackdrop.fireEvent(cornerClick());
                assertFalse(lower.isShowing(), "a backdrop click closes the dialog that owns the backdrop");
                assertTrue(upper.isShowing(), "the non-modal dialog stays");
                upper.close();
            });
        } finally {
            runOnFx(() -> window.stage().hide());
        }
    }

    @Test
    public void changingFocusedSlotsKeepsFocusOnTheModalCard() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog();
            dialog.setCloseButtonVisible(true);
            Stage stage = showInWindow(dialog, new TextField());
            try {
                Scene scene = stage.getScene();
                TextField editor = new TextField();
                dialog.setContent(editor);
                assertSame(editor, scene.getFocusOwner());
                dialog.getButtonTypes().add(ButtonType.OK);
                assertSame(editor, scene.getFocusOwner());
                Parent actions = (Parent) dialog.lookup(".actions");
                actions.getChildrenUnmodifiable().get(0).requestFocus();
                dialog.getButtonTypes().clear();
                assertSame(editor, scene.getFocusOwner());
                dialog.lookup(".close-button").requestFocus();
                dialog.setCloseButtonVisible(false);
                assertSame(editor, scene.getFocusOwner());
            } finally {
                dialog.close();
                stage.hide();
            }
        });
    }

    @Test
    public void closingAfterALowerCardRefreshesNeverReturnsToTheBlockedPage() throws Exception {
        runOnFx(() -> {
            StackWindow window = openStackWindow();
            try {
                RXDialog<ButtonType> lower = newDialog();
                TextField editor = new TextField();
                lower.setContent(editor);
                window.show(lower);
                RXDialog<ButtonType> upper = stackedDialog(true, "confirm");
                window.show(upper);
                TextField fresh = new TextField();
                lower.setContent(fresh);
                ((VBox) window.owner().getParent()).getChildren().add(editor);
                assertTrue(isInside(window.scene().getFocusOwner(), upper));
                upper.close();
                assertSame(fresh, window.scene().getFocusOwner());
                lower.close();
                assertSame(window.owner(), window.scene().getFocusOwner());
            } finally {
                window.stage().hide();
            }
        });
    }

    @Test
    public void enablingModalityTakesFocusButReleasingItRespectsTheNextOwner() throws Exception {
        runOnFx(() -> {
            StackWindow window = openStackWindow();
            try {
                RXDialog<ButtonType> dialog = stackedDialog(false, "edit");
                window.show(dialog);
                assertSame(window.owner(), window.scene().getFocusOwner());
                dialog.setModal(true);
                assertTrue(isInside(window.scene().getFocusOwner(), dialog));
                dialog.setModal(false);
                Node page = window.owner().getParent().getChildrenUnmodifiable().get(0);
                page.requestFocus();
                dialog.close();
                assertSame(page, window.scene().getFocusOwner());
            } finally {
                window.stage().hide();
            }
        });
    }

    @Test
    public void enablingModalityBeforeInitialTraversalFocusesTheDialog() throws Exception {
        runOnFx(() -> {
            Button opener = new Button("Open");
            Scene scene = new Scene(new RXOverlayPane(opener));
            RXDialog<ButtonType> dialog = newDialog();
            TextField editor = new TextField();
            dialog.setContent(editor);
            dialog.setModal(false);
            dialog.show(opener);
            assertNull(scene.getFocusOwner());
            dialog.setModal(true);
            assertSame(editor, scene.getFocusOwner());
            dialog.close();
        });
    }

    @Test
    public void replacingAnEmbeddedPreviewKeepsFocusInTheDialog() throws Exception {
        runOnFx(() -> {
            Button opener = new Button("Open");
            Scene scene = new Scene(new RXOverlayPane(opener));
            RXDialog<ButtonType> dialog = newDialog();
            TextField preview = new TextField();
            dialog.setContent(new SubScene(new StackPane(preview), 200, 100));
            opener.requestFocus();
            dialog.show(opener);
            preview.requestFocus();
            assertSame(preview, scene.getFocusOwner());
            TextField editor = new TextField();
            dialog.setContent(editor);
            assertSame(editor, scene.getFocusOwner());
            dialog.close();
            assertSame(opener, scene.getFocusOwner());
        });
    }

    @Test
    public void replacingALockedFormHandsFocusToTheNextField() throws Exception {
        runOnFx(() -> {
            Button opener = new Button("Open");
            Scene scene = new Scene(new RXOverlayPane(opener));
            RXDialog<ButtonType> dialog = newDialog();
            TextField editor = new TextField();
            VBox form = new VBox(editor);
            dialog.setContent(form);
            opener.requestFocus();
            dialog.show(opener);
            form.setDisable(true);
            assertSame(editor, scene.getFocusOwner());
            TextField next = new TextField();
            dialog.setContent(next);
            assertSame(next, scene.getFocusOwner());
            dialog.close();
            assertSame(opener, scene.getFocusOwner());
        });
    }

    @Test
    public void replacingAHiddenPreviewKeepsFocusOnTheCard() throws Exception {
        runOnFx(() -> {
            Button opener = new Button("Open");
            Scene scene = new Scene(new RXOverlayPane(opener));
            RXDialog<ButtonType> dialog = newDialog();
            TextField editor = new TextField();
            VBox form = new VBox(editor);
            dialog.setContent(new SubScene(new StackPane(form), 200, 100));
            dialog.show(opener);
            editor.requestFocus();
            form.setVisible(false);
            assertSame(editor, scene.getFocusOwner());
            dialog.setContent(new Label("Saving"));
            assertTrue(isInside(scene.getFocusOwner(), dialog));
            dialog.close();
        });
    }

    @Test
    public void clearingTheFormOnHidingKeepsFocusOnTheClosingCard() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog();
            TextField editor = new TextField();
            VBox form = new VBox(editor);
            Stage stage = showInWindow(dialog, form);
            try {
                assertSame(editor, stage.getScene().getFocusOwner());
                dialog.setOnHiding(event -> form.getChildren().clear());
                dialog.setAnimated(true);
                dialog.close();
                assertTrue(backdrop(dialog).isVisible());
                assertTrue(isInside(stage.getScene().getFocusOwner(), dialog));
            } finally {
                stage.hide();
            }
        });
    }

    @Test
    public void tabStaysOnTheCardUntilTheClosingBackdropIsGone() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog(ButtonType.CANCEL);
            TextField field = new TextField();
            Stage stage = showInWindow(dialog, field);
            try {
                dialog.setAnimated(true);
                dialog.setAnimationDuration(Duration.seconds(1));
                dialog.close();
                assertFalse(dialog.isShowing());
                assertTrue(backdrop(dialog).isVisible());
                pressTab(stage.getScene().getFocusOwner(), false);
                assertSame(field, stage.getScene().getFocusOwner());
            } finally {
                stage.hide();
            }
        });
    }

    @Test
    public void nestedModalHandlesTabBeforeItsParent() throws Exception {
        runOnFx(() -> {
            Button behind = new Button("Delete address");
            RXDialog<ButtonType> parent = newDialog(ButtonType.CANCEL);
            parent.setContent(new RXOverlayPane(behind));
            Scene scene = showAndLayout(parent, 640, 480).getScene();
            TextField address = new TextField();
            RXDialog<ButtonType> child = newDialog(ButtonType.OK);
            child.setContent(address);
            child.show(behind);
            Node ok = scene.getFocusOwner();
            assertTrue(isInside(ok, child));

            pressTab(ok, false);
            assertSame(address, scene.getFocusOwner());
            pressChordAtFocusOwner(scene, KeyCode.TAB, false, true);
            assertSame(ok, scene.getFocusOwner());
            pressTab(ok, true);
            assertSame(address, scene.getFocusOwner());
            pressTab(address, true);
            assertSame(ok, scene.getFocusOwner());
            child.close();
            parent.close();
        });
    }

    @Test
    public void tabFromOutsideALocalBackdropEntersTheChildInBothDirections() throws Exception {
        runOnFx(() -> {
            Button before = new Button("Name");
            Button behind = new Button("Delete address");
            Button after = new Button("Notes");
            RXDialog<ButtonType> parent = newDialog(ButtonType.CANCEL);
            parent.setContent(new VBox(before, new RXOverlayPane(behind), after));
            Scene scene = showAndLayout(parent, 640, 480).getScene();
            Node cancel = scene.getFocusOwner();
            RXDialog<ButtonType> child = newDialog(ButtonType.OK);
            TextField address = new TextField();
            child.setContent(address);
            child.show(behind);
            Node ok = scene.getFocusOwner();

            before.requestFocus();
            pressTab(before, false);
            assertSame(address, scene.getFocusOwner(), "forward traversal enters the first control in the card");
            after.requestFocus();
            pressTab(after, true);
            assertSame(ok, scene.getFocusOwner(), "backward traversal enters the last control in the card");
            after.requestFocus();
            pressTab(after, false);
            assertSame(cancel, scene.getFocusOwner(), "controls outside the local pane remain reachable");

            child.setModal(false);
            before.requestFocus();
            pressTab(before, false);
            assertSame(behind, scene.getFocusOwner(), "a non-modal child alone does not block its pane");
            child.setModal(true);
            assertSame(ok, scene.getFocusOwner());
            child.close();
            before.requestFocus();
            pressTab(before, false);
            assertSame(behind, scene.getFocusOwner(), "the local pane is traversable again after close");
            parent.close();
        });
    }

    @Test
    public void nestedNonModalAboveAModalKeepsItsOwnTabCycle() throws Exception {
        runOnFx(() -> {
            Button behind = new Button("Edit");
            RXDialog<ButtonType> parent = newDialog(ButtonType.CANCEL);
            parent.setContent(new RXOverlayPane(behind));
            Scene scene = showAndLayout(parent, 640, 480).getScene();
            RXDialog<ButtonType> modal = newDialog(ButtonType.OK);
            modal.show(behind);
            Node ok = scene.getFocusOwner();
            RXDialog<ButtonType> help = newDialog(ButtonType.CLOSE);
            help.setModal(false);
            help.show(behind);
            Node close = scene.getFocusOwner();

            pressTab(close, false);
            assertSame(close, scene.getFocusOwner());
            ok.requestFocus();
            pressTab(ok, true);
            assertSame(ok, scene.getFocusOwner());
            help.close();
            modal.close();
            parent.close();
        });
    }

    @Test
    public void localBackdropBlocksTabUntilTheCloseTransitionEnds() throws Exception {
        runOnFx(() -> {
            Button behind = new Button("Delete address");
            RXDialog<ButtonType> parent = newDialog(ButtonType.CANCEL);
            Stage stage = showInWindow(parent, new RXOverlayPane(behind));
            try {
                Scene scene = stage.getScene();
                Node cancel = scene.getFocusOwner();
                RXDialog<ButtonType> child = newDialog();
                child.setContent(new Label("Saving"));
                child.show(behind);
                Node card = scene.getFocusOwner();
                child.setAnimated(true);
                child.setAnimationDuration(Duration.seconds(1));
                child.close();
                assertTrue(backdrop(child).isVisible());
                pressTab(card, false);
                assertSame(card, scene.getFocusOwner());
                cancel.requestFocus();
                pressTab(cancel, false);
                assertSame(card, scene.getFocusOwner(), "an empty card still blocks the button behind it");
            } finally {
                stage.hide();
            }
        });
    }

    @Test
    public void aNonModalDialogAboveAModalOneTakesFocusAndTabStaysInTheCards() throws Exception {
        AtomicReference<StackWindow> holder = new AtomicReference<>();
        AtomicReference<Node> focusedBelow = new AtomicReference<>();
        runOnFx(() -> {
            StackWindow window = openStackWindow();
            holder.set(window);
            window.show(stackedDialog(true, "in lower"));
            focusedBelow.set(window.scene().getFocusOwner());
            window.show(stackedDialog(false, "in upper"));
        });
        StackWindow window = holder.get();
        try {
            awaitPulses(window.scene());
            runOnFx(() -> {
                RXDialog<?> lower = window.dialogs().get(0);
                RXDialog<?> upper = window.dialogs().get(1);
                assertTrue(isInside(focusedBelow.get(), lower), "the modal dialog took focus first");
                assertFocusStaysIn(window.scene(), upper, "the dialog shown on top takes focus");

                // As a click into the dialog below would: the page behind its backdrop stays out of reach.
                lower.lookup(".button").requestFocus();
                assertFocusStaysIn(window.scene(), lower, "Tab stays in the modal dialog once focus is there");

                upper.lookup(".button").requestFocus();
                upper.close();
                assertTrue(backdrop(lower).isVisible(), "the backdrop stays up after the dialog above closes");
                assertSame(focusedBelow.get(), window.scene().getFocusOwner(),
                        "focus goes back to where the dialog above took it from");
                lower.close();
            });
            awaitPulses(window.scene());
            runOnFx(() -> assertSame(window.owner(), window.scene().getFocusOwner(),
                    "focus returns to where the stack was opened from"));
        } finally {
            runOnFx(() -> window.stage().hide());
        }
    }

    @Test
    public void closingAModalDialogBelowAnotherModalOneLeavesFocusAbove() throws Exception {
        assertClosingTheLowerDialogFirstLeavesFocusAbove(true);
    }

    @Test
    public void closingAModalDialogBelowANonModalOneLeavesFocusAbove() throws Exception {
        assertClosingTheLowerDialogFirstLeavesFocusAbove(false);
    }

    @Test
    public void theDialogBelowTakesTheBackdropBackWhenTheOneAboveTurnsNonModal() throws Exception {
        AtomicReference<StackWindow> holder = new AtomicReference<>();
        runOnFx(() -> {
            StackWindow window = openStackWindow();
            holder.set(window);
            window.show(stackedDialog(true, "in lower"));
            window.show(stackedDialog(true, "in upper"));
        });
        StackWindow window = holder.get();
        try {
            awaitPulses(window.scene());
            runOnFx(() -> {
                RXDialog<?> lower = window.dialogs().get(0);
                RXDialog<?> upper = window.dialogs().get(1);
                upper.setModal(false);
                assertTrue(backdrop(lower).isVisible(), "the modal dialog below shows the backdrop again");
                assertFalse(backdrop(lower).isMouseTransparent());
                assertFalse(backdrop(upper).isVisible());

                upper.setModal(true);
                assertFalse(backdrop(lower).isVisible(), "one backdrop: the one above owns it again");
                assertTrue(backdrop(upper).isVisible());
                upper.close();
                lower.close();
            });
        } finally {
            runOnFx(() -> window.stage().hide());
        }
    }

    // Opens a modal dialog and a dialog above it, closes the lower one first and checks that
    // focus stays above, then closes the upper one and checks focus goes back to the page.
    private static void assertClosingTheLowerDialogFirstLeavesFocusAbove(boolean upperModal) throws Exception {
        AtomicReference<StackWindow> holder = new AtomicReference<>();
        runOnFx(() -> {
            StackWindow window = openStackWindow();
            holder.set(window);
            window.show(stackedDialog(true, "in lower"));
            window.show(stackedDialog(upperModal, "in upper"));
        });
        StackWindow window = holder.get();
        try {
            awaitPulses(window.scene());
            runOnFx(() -> window.dialogs().get(0).close());
            awaitPulses(window.scene());
            runOnFx(() -> {
                RXDialog<?> upper = window.dialogs().get(1);
                assertFocusStaysIn(window.scene(), upper, "closing the dialog below leaves focus above");
                upper.close();
            });
            awaitPulses(window.scene());
            runOnFx(() -> assertSame(window.owner(), window.scene().getFocusOwner(),
                    "then focus returns to where the stack was opened from"));
        } finally {
            runOnFx(() -> window.stage().hide());
        }
    }

    @Test
    public void awareContentReceivesDialogInjection() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = new RXDialog<>();
            RXDialogContent layout = new RXDialogContent("Title", "Body");
            assertNull(layout.getDialog(), "unhosted content has no dialog");

            dialog.setContent(layout);
            assertSame(dialog, layout.getDialog(), "content is injected with its hosting dialog");

            RXDialogContent other = new RXDialogContent("Other", "Body");
            dialog.setContent(other);
            assertNull(layout.getDialog(), "the replaced content's dialog ref is cleared");
            assertSame(dialog, other.getDialog(), "the new content is injected");

            dialog.setContent(null);
            assertNull(other.getDialog(), "clearing the content clears the injection");
        });
    }

    @Test
    public void plainAndGeneralContentInjectionContract() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = new RXDialog<>();

            // A plain (non-aware) Node is accepted and receives no injection (no exception).
            Region plain = new Region();
            dialog.setContent(plain);
            assertSame(plain, dialog.getContent(), "a plain node is accepted as content");

            // A bare RXDialogContentBase (not an RXDialogContent) gets the general injection.
            RXDialogContentBase aware = new RXDialogContentBase();
            dialog.setContent(aware);
            assertSame(dialog, aware.getDialog(), "the general RXDialogContentBase channel is injected");

            dialog.setContent(null);
            assertNull(aware.getDialog(), "clearing the content clears the general injection");
        });
    }

    @Test
    public void movingAwareContentToAnotherDialogReleasesTheFirst() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> first = new RXDialog<>();
            RXDialog<ButtonType> second = new RXDialog<>();
            RXDialogContentBase content = new RXDialogContentBase();

            first.setContent(content);
            second.setContent(content); // move the same node to a second dialog
            assertSame(second, content.getDialog(), "the new dialog owns the moved content");

            // The first dialog, no longer tracking the node, must not clobber the second's injection.
            first.setContent(null);
            assertSame(second, content.getDialog(), "the prior dialog does not null the new owner's injection");

            second.setContent(null);
            assertNull(content.getDialog());
        });
    }

    @Test
    public void dialogPropertyFiresOnAttachAndDetach() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = new RXDialog<>();
            RXDialogContentBase content = new RXDialogContentBase();
            AtomicInteger fires = new AtomicInteger();
            AtomicReference<RXDialog<?>> last = new AtomicReference<>();
            content.dialogProperty().addListener((obs, old, now) -> {
                fires.incrementAndGet();
                last.set(now);
            });

            dialog.setContent(content);
            assertEquals(1, fires.get(), "attach fires dialogProperty once");
            assertSame(dialog, last.get(), "attach reports the hosting dialog");

            dialog.setContent(null);
            assertEquals(2, fires.get(), "detach fires dialogProperty");
            assertNull(last.get(), "detach reports null");
        });
    }

    @Test
    public void closeButtonClosesTheDialog() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog(ButtonType.OK);
            List<RXDialogEvent> events = recordEvents(dialog);
            dialog.setContent(new RXDialogContent("Title", "Body"));
            dialog.setCloseButtonVisible(true);

            Region owner = new Region();
            new Scene(new RXOverlayPane(new StackPane(owner)), 400, 300);
            dialog.show(owner);

            Node closeButton = dialog.lookup(".close-button");
            assertNotNull(closeButton, "closeButtonVisible overlays a close (X) — dialog chrome, over any content");
            Point2D point = closeButton.localToScene(4, 4);
            fire(closeButton, MouseEvent.MOUSE_PRESSED, point.getX(), point.getY(), MouseButton.PRIMARY, true);
            fire(closeButton, MouseEvent.MOUSE_RELEASED, point.getX(), point.getY(), MouseButton.PRIMARY, false);

            assertFalse(dialog.isShowing(), "clicking the X closes the dialog");
            RXDialogEvent hidden = events.stream()
                    .filter(e -> e.getEventType() == RXDialogEvent.HIDDEN).findFirst().orElseThrow();
            assertEquals(CloseReason.CLOSE_BUTTON, hidden.getCloseReason(),
                    "the X closes with reason CLOSE_BUTTON");
        });
    }

    @Test
    public void closeButtonIsInTheTabCycleButNeverTakesTheInitialFocus() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog(ButtonType.CANCEL, ButtonType.OK);
            dialog.setCloseButtonVisible(true);
            TextField field = new TextField();
            Stage stage = showInWindow(dialog, new VBox(new Label("Name"), field));
            try {
                Scene scene = stage.getScene();
                Node closeButton = dialog.lookup(".close-button");
                List<Node> actions = ((Parent) dialog.lookup(".rx-dialog > .panel > .actions")).getChildrenUnmodifiable();
                Node cancel = actions.get(0);
                Node ok = actions.get(1);
                assertSame(cancel, scene.getFocusOwner(), "the first action button takes the initial focus, not the X");

                List<Node> visited = new ArrayList<>();
                for (int i = 0; i < 4; i++) {
                    pressTab(scene.getFocusOwner(), false);
                    visited.add(scene.getFocusOwner());
                }
                assertEquals(List.of(ok, field, closeButton, cancel), visited,
                        "Tab runs through the content, then the X, then the actions");

                pressTab(scene.getFocusOwner(), true);
                assertSame(closeButton, scene.getFocusOwner(), "Shift+Tab from the first action reaches the X");
            } finally {
                dialog.close();
                stage.hide();
            }
        });
    }

    @Test
    public void closeButtonReservesSpaceInTheFirstRowOfStandardContent() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog(ButtonType.OK);
            RXDialogContent content = new RXDialogContent("Replace all files in the destination folder?", "Continue?");
            dialog.setContent(content);
            dialog.setStyle("-fx-font-size: 20px;");
            Region root = showAndLayout(dialog, 800, 600);
            Region heading = (Region) content.lookup(".heading");
            Region body = (Region) content.lookup(".body");
            double normalInset = heading.getInsets().getRight();

            dialog.setCloseButtonVisible(true);
            layoutTree(root, 800, 600);
            Region title = (Region) heading.lookup(".title");
            Node close = dialog.lookup(".close-button");
            assertTrue(title.localToScene(title.getWidth(), 0).getX() < close.localToScene(0, 0).getX(),
                    "the title must end before the close button");
            assertEquals(normalInset, body.getInsets().getRight(), "the second row keeps its full width");

            double closeInset = heading.getInsets().getRight();
            content.setContentText(null);
            layoutTree(root, 800, 600);
            assertEquals(closeInset, heading.getInsets().getRight());
            assertEquals(heading.getInsets().getTop(), heading.getInsets().getBottom());

            content.setHeaderText(null);
            content.setContentText("Continue?");
            layoutTree(root, 800, 600);
            assertEquals(closeInset, body.getInsets().getRight(), "the body now shares the top row with the close button");

            dialog.setCloseButtonVisible(false);
            layoutTree(root, 800, 600);
            assertEquals(normalInset, body.getInsets().getRight());
            dialog.close();
        });
    }

    @Test
    public void closeButtonIsASquareThatFollowsTheFontSize() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = gestureDialog();
            dialog.setCloseButtonVisible(true);
            dialog.setStyle("-fx-font-size: 24px;");
            showAndLayout(dialog, 800, 600);

            // 2em at a 24px font. A button with no text measures a line of text, so only the
            // stylesheet's size, locked in code, keeps its round hover fill a circle.
            Region closeButton = (Region) dialog.lookup(".close-button");
            assertEquals(48.0, closeButton.getWidth(), 1.0, "the X is 2em wide");
            assertEquals(48.0, closeButton.getHeight(), 1.0, "the X is 2em tall");
            Region icon = (Region) closeButton.lookup(".icon");
            assertEquals(24.0, icon.getWidth(), 1.0, "the X's icon is 1em");
            dialog.close();
        });
    }

    @Test
    public void assistiveFireOnTheCloseButtonRequestsAVetoableClose() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog(ButtonType.OK);
            dialog.setCloseButtonVisible(true);
            List<CloseReason> requests = new ArrayList<>();
            EventHandler<RXDialogEvent> veto = event -> {
                requests.add(event.getCloseReason());
                event.consume();
            };
            dialog.addEventHandler(RXDialogEvent.CLOSE_REQUEST, veto);

            Region owner = new Region();
            new Scene(new RXOverlayPane(new StackPane(owner)), 400, 300);
            dialog.show(owner);

            // A screen reader presses a button through FIRE; only a ButtonBase acts on it.
            Node closeButton = dialog.lookup(".close-button");
            closeButton.executeAccessibleAction(AccessibleAction.FIRE);
            assertEquals(List.of(CloseReason.CLOSE_BUTTON), requests, "FIRE on the X requests a close");
            assertTrue(dialog.isShowing(), "the request can be vetoed");

            dialog.removeEventHandler(RXDialogEvent.CLOSE_REQUEST, veto);
            closeButton.executeAccessibleAction(AccessibleAction.FIRE);
            assertFalse(dialog.isShowing(), "FIRE closes the dialog once the veto is lifted");
            assertEquals("Close", closeButton.getAccessibleText(), "a screen reader announces the X as Close");
        });
    }

    @Test
    public void actionsLayoutSelectsTheContainer() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog(ButtonType.CANCEL, ButtonType.OK);
            Region owner = new Region();
            new Scene(new RXOverlayPane(new StackPane(owner)), 400, 300);
            dialog.show(owner);

            // BOX (default) renders a plain RXBox row in buttonTypes order (styled by CSS).
            Node defaultActions = dialog.lookup(".actions");
            assertTrue(defaultActions instanceof RXBox, "BOX (default) uses an RXBox");
            RXBox row = (RXBox) defaultActions;
            assertEquals(2, row.getChildren().size());
            assertEquals("Cancel", ((RXButton) row.getChildren().get(0)).getText(),
                    "BOX keeps buttonTypes insertion order");

            // PLATFORM switches to the native ButtonBar.
            dialog.setActionsLayout(RXDialog.ActionsLayout.PLATFORM);
            assertTrue(dialog.lookup(".actions") instanceof ButtonBar, "PLATFORM uses a ButtonBar");

            dialog.close();
        });
    }

    @Test
    public void actionsStyleResolvesThroughTheFlattenedCard() throws Exception {
        // Guards selector liveness after merging cardBody into the card: the action bar is now a
        // direct child of .panel, so .panel > .actions (not > .card-body > .actions)
        // must still apply its padding. lookup finds the node by style class regardless, so only
        // the resolved padding proves the rule still matches.
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog(ButtonType.OK);
            Region owner = new Region();
            RXOverlayPane root = new RXOverlayPane(new StackPane(owner));
            new Scene(root, 400, 300);
            dialog.show(owner);
            root.applyCss();
            root.layout();

            Region actions = (Region) dialog.lookup(".actions");
            assertNotNull(actions, "the action bar exists");
            assertEquals(new Insets(8, 16, 16, 16), actions.getPadding(),
                    "actions padding resolves through .panel > .actions");
            dialog.close();
        });
    }

    @Test
    public void showWithoutOwnerThrows() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = new RXDialog<>();
            assertThrows(IllegalStateException.class, dialog::show,
                    "show() with no owner should fail clearly");
        });
    }

    // ==================== Drag / resize geometry ====================

    // These drive the skin's gesture handlers through real, picked mouse events and assert the
    // laid-out card geometry (lookup + fireEvent + applyCss/layout; no production back door).
    // The animated transitions, the eight resize cursors, and touch are real-device checks.

    @Test
    public void resizeEnabledAndDragEnabledDefaultFalse() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = new RXDialog<>();
            assertFalse(dialog.isResizeEnabled(), "resizeEnabled defaults to false");
            assertFalse(dialog.isDragEnabled(), "dragEnabled defaults to false");
        });
    }

    @Test
    public void dragMovesCardByTheDelta() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = gestureDialog();
            dialog.setDragEnabled(true);
            showAndLayout(dialog, 800, 600);
            Region card = card(dialog);
            double x0 = card.getLayoutX();
            double y0 = card.getLayoutY();

            pressDragRelease(card, card.getWidth() / 2, 24, 120, 60);

            assertEquals(x0 + 120, card.getLayoutX(), 2.0, "drag moves the card right by the delta");
            assertEquals(y0 + 60, card.getLayoutY(), 2.0, "drag moves the card down by the delta");
            dialog.close();
        });
    }

    @Test
    public void rtlDragAndResizeFollowThePointer() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = gestureDialog();
            dialog.setDragEnabled(true);
            dialog.setResizeEnabled(true);
            Region root = showAndLayout(dialog, 800, 600);
            root.getScene().setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            layoutTree(root, 800, 600);
            Region card = card(dialog);
            Bounds start = card.localToScene(card.getLayoutBounds());

            pressDragRelease(card, card.getWidth() / 2, 24, 120, 60);
            Bounds moved = card.localToScene(card.getLayoutBounds());
            assertEquals(start.getMinX() + 120, moved.getMinX(), 2.0, "the card follows the pointer right");
            assertEquals(start.getMinY() + 60, moved.getMinY(), 2.0, "and down");

            // Local x 3 is the screen-right edge under RTL: pulling it out grows the card.
            double w0 = card.getWidth();
            pressDragRelease(card, 3, card.getHeight() / 2, 40, 0);
            assertEquals(w0 + 80, card.getWidth(), 2.0, "pulling the right edge out grows the width");

            Point2D topRight = card.localToScene(3, 3);
            fire(card, MouseEvent.MOUSE_MOVED, topRight.getX(), topRight.getY(), MouseButton.NONE, false);
            assertEquals(Cursor.NE_RESIZE, card.getCursor(), "the screen top-right corner shows NE");
            dialog.close();
        });
    }

    @Test
    public void dragClampsCardWithinTheScene() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = gestureDialog();
            dialog.setDragEnabled(true);
            showAndLayout(dialog, 800, 600);
            Region card = card(dialog);

            // Fling far past the edges; the per-frame clamp must keep the card fully visible.
            pressDragRelease(card, card.getWidth() / 2, 24, 100_000, 100_000);

            assertTrue(card.getLayoutX() >= -0.5, "not off the left edge");
            assertTrue(card.getLayoutY() >= -0.5, "not off the top edge");
            assertTrue(card.getLayoutX() + card.getWidth() <= 800.5, "not off the right edge");
            assertTrue(card.getLayoutY() + card.getHeight() <= 600.5, "not off the bottom edge");
            dialog.close();
        });
    }

    @Test
    public void sceneShrinkReclampsADraggedCard() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = gestureDialog();
            dialog.setDragEnabled(true);
            Region root = showAndLayout(dialog, 800, 600);
            Region card = card(dialog);
            pressDragRelease(card, card.getWidth() / 2, 24, 300, 200);

            // Shrink the scene: the card must be pulled back into view (raw offset preserved).
            layoutTree(root, 360, 300);

            assertTrue(card.getLayoutX() >= -0.5 && card.getLayoutX() + card.getWidth() <= 360.5,
                    "card stays horizontally visible after the scene shrinks");
            assertTrue(card.getLayoutY() >= -0.5 && card.getLayoutY() + card.getHeight() <= 300.5,
                    "card stays vertically visible after the scene shrinks");
            dialog.close();
        });
    }

    @Test
    public void resizeEastGrowsWidthAroundTheCenter() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = gestureDialog();
            dialog.setResizeEnabled(true);
            showAndLayout(dialog, 800, 600);
            Region card = card(dialog);
            double centerX0 = card.getLayoutX() + card.getWidth() / 2.0;
            double w0 = card.getWidth();

            // Drag the east edge 100px out: it tracks the pointer and the west edge mirrors it,
            // so the card grows by 200 about a fixed centre.
            pressDragRelease(card, w0 - 3, card.getHeight() / 2, 100, 0);

            assertEquals(w0 + 200, card.getWidth(), 2.0, "east resize grows the width by twice the drag");
            assertEquals(centerX0, card.getLayoutX() + card.getWidth() / 2.0, 2.0,
                    "the card's centre stays fixed");
            dialog.close();
        });
    }

    @Test
    public void resizeWestGrowsWidthAroundTheCenter() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = gestureDialog();
            dialog.setResizeEnabled(true);
            showAndLayout(dialog, 800, 600);
            Region card = card(dialog);
            double centerX0 = card.getLayoutX() + card.getWidth() / 2.0;
            double w0 = card.getWidth();

            pressDragRelease(card, 3, card.getHeight() / 2, -100, 0);

            assertEquals(w0 + 200, card.getWidth(), 2.0, "west resize grows the width by twice the drag");
            assertEquals(centerX0, card.getLayoutX() + card.getWidth() / 2.0, 2.0,
                    "the card's centre stays fixed");
            dialog.close();
        });
    }

    @Test
    public void resizeNorthGrowsHeightAroundTheCenter() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = gestureDialog();
            dialog.setResizeEnabled(true);
            showAndLayout(dialog, 800, 600);
            Region card = card(dialog);
            double centerY0 = card.getLayoutY() + card.getHeight() / 2.0;
            double h0 = card.getHeight();

            // y=3 is in both the north resize band and the drag band, so this also covers the
            // rule that a resize band wins over the drag band where they overlap.
            pressDragRelease(card, card.getWidth() / 2, 3, 0, -100);

            assertEquals(h0 + 200, card.getHeight(), 2.0, "north resize grows the height by twice the drag");
            assertEquals(centerY0, card.getLayoutY() + card.getHeight() / 2.0, 2.0,
                    "the card's centre stays fixed");
            dialog.close();
        });
    }

    @Test
    public void resizeSouthGrowsHeightAroundTheCenter() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = gestureDialog();
            dialog.setResizeEnabled(true);
            showAndLayout(dialog, 800, 600);
            Region card = card(dialog);
            double centerY0 = card.getLayoutY() + card.getHeight() / 2.0;
            double h0 = card.getHeight();

            pressDragRelease(card, card.getWidth() / 2, card.getHeight() - 3, 0, 100);

            assertEquals(h0 + 200, card.getHeight(), 2.0, "south resize grows the height by twice the drag");
            assertEquals(centerY0, card.getLayoutY() + card.getHeight() / 2.0, 2.0,
                    "the card's centre stays fixed");
            dialog.close();
        });
    }

    @Test
    public void resizeSouthEastCornerGrowsBothAroundTheCenter() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = gestureDialog();
            dialog.setResizeEnabled(true);
            showAndLayout(dialog, 800, 600);
            Region card = card(dialog);
            double centerX0 = card.getLayoutX() + card.getWidth() / 2.0;
            double centerY0 = card.getLayoutY() + card.getHeight() / 2.0;
            double w0 = card.getWidth();
            double h0 = card.getHeight();

            // A corner grows both axes; the card's centre (both axes) must stay fixed.
            pressDragRelease(card, card.getWidth() - 3, card.getHeight() - 3, 100, 100);

            assertEquals(w0 + 200, card.getWidth(), 2.0, "SE-corner resize grows the width by twice the drag");
            assertEquals(h0 + 200, card.getHeight(), 2.0, "SE-corner resize grows the height by twice the drag");
            assertEquals(centerX0, card.getLayoutX() + card.getWidth() / 2.0, 2.0, "centre X stays fixed");
            assertEquals(centerY0, card.getLayoutY() + card.getHeight() / 2.0, 2.0, "centre Y stays fixed");
            dialog.close();
        });
    }

    @Test
    public void resizeKeepsTheCardsCurrentCenterEvenWhenDraggedOffCenter() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = gestureDialog();
            dialog.setResizeEnabled(true);
            dialog.setDragEnabled(true);
            // A roomy scene so the off-centre + grown card stays clear of the edges (otherwise the
            // per-frame scene clamp would correctly pull it in and shift the centre).
            showAndLayout(dialog, 1200, 800);
            Region card = card(dialog);

            // Drag the card off the dialog centre via the title band.
            pressDragRelease(card, card.getWidth() / 2, 24, 150, 80);
            double centerX1 = card.getLayoutX() + card.getWidth() / 2.0;
            double centerY1 = card.getLayoutY() + card.getHeight() / 2.0;
            double w1 = card.getWidth();

            // Now resize: the card must scale about its current (off-centre) centre, not snap to
            // the dialog centre.
            pressDragRelease(card, card.getWidth() - 3, card.getHeight() / 2, 60, 0);

            assertEquals(w1 + 120, card.getWidth(), 2.0, "resize grows the width by twice the drag");
            assertEquals(centerX1, card.getLayoutX() + card.getWidth() / 2.0, 2.0,
                    "resize keeps the card's current off-centre centre");
            assertEquals(centerY1, card.getLayoutY() + card.getHeight() / 2.0, 2.0,
                    "resize does not move the card vertically");
            dialog.close();
        });
    }

    @Test
    public void dragAfterResizeMovesAndDoesNotResize() throws Exception {
        // Integration: drag and resize are independent — after an edge resize, a title-band drag
        // moves the card (it does not keep resizing). The release-time gesture reset itself is
        // guarded by bodyDragAfterResizeIsInert (a band press calls beginDrag, which defensively
        // re-clears, so it would not by itself catch a missing release-time reset).
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = gestureDialog();
            dialog.setResizeEnabled(true);
            dialog.setDragEnabled(true);
            showAndLayout(dialog, 800, 600);
            Region card = card(dialog);
            double w0 = card.getWidth();

            pressDragRelease(card, w0 - 3, card.getHeight() / 2, 100, 0);
            double w1 = card.getWidth();
            double x1 = card.getLayoutX();
            assertEquals(w0 + 200, w1, 2.0, "the east resize grew the width by twice the drag");

            pressDragRelease(card, card.getWidth() / 2, 24, 80, 0);

            assertEquals(w1, card.getWidth(), 2.0, "a drag after a resize must not change the width");
            assertEquals(x1 + 80, card.getLayoutX(), 2.0, "a drag after a resize moves the card");
            dialog.close();
        });
    }

    @Test
    public void bodyDragAfterResizeIsInert() throws Exception {
        // Regression for the release-time gesture reset (onCardMouseReleased -> clearGestureFlags):
        // a press on a non-interactive body region starts no gesture (no begin*, so nothing
        // defensively re-clears), so a drag from it must be a no-op. If the resize release failed
        // to clear resizeActive, this body drag would run updateResize from stale anchors.
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = gestureDialog();
            dialog.setResizeEnabled(true);
            dialog.setDragEnabled(true);
            showAndLayout(dialog, 800, 600);
            Region card = card(dialog);

            pressDragRelease(card, card.getWidth() - 3, card.getHeight() / 2, 100, 0); // resize east
            double w1 = card.getWidth();
            double x1 = card.getLayoutX();

            // Press well below the drag band and away from any edge, then drag.
            pressDragRelease(card, card.getWidth() / 2, card.getHeight() - 30, 80, 40);

            assertEquals(w1, card.getWidth(), 2.0, "a body drag after a resize must not resize the card");
            assertEquals(x1, card.getLayoutX(), 2.0, "a body drag after a resize must not move the card");
            dialog.close();
        });
    }

    @Test
    public void tinySceneResizeNeverThrows() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = gestureDialog();
            dialog.setResizeEnabled(true);
            // A scene smaller than the card's CSS min is a degenerate case: layoutInArea keeps
            // the card at its min so it overflows (centered), but layout + a resize gesture must
            // stay well-defined and never throw (the gesture bounds the size with Math.min/max,
            // never RXMath.clamp, which throws when min > max).
            showAndLayout(dialog, 120, 120);
            Region card = card(dialog);
            assertNotNull(card, "card lays out in a tiny scene");
            double w0 = card.getWidth();
            assertTrue(w0 > 0 && Double.isFinite(w0), "card keeps a sane size in a tiny scene");

            pressDragRelease(card, card.getWidth() - 3, card.getHeight() / 2, -50, 0);

            assertTrue(card.getWidth() > 0 && Double.isFinite(card.getWidth()),
                    "a resize gesture in a tiny scene stays well-defined (no clamp throw)");
            dialog.close();
        });
    }

    @Test
    public void pressOnCloseButtonDoesNotDragTheCard() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = gestureDialog();
            dialog.setCloseButtonVisible(true);
            dialog.setDragEnabled(true);
            showAndLayout(dialog, 800, 600);
            Region card = card(dialog);
            Node closeButton = dialog.lookup(".close-button");
            assertNotNull(closeButton, "closeButtonVisible adds the close button");
            double x0 = card.getLayoutX();

            // A press-drag starting on the close (X) button must be excluded from dragging.
            Point2D press = closeButton.localToScene(4, 4);
            fire(closeButton, MouseEvent.MOUSE_PRESSED, press.getX(), press.getY(), MouseButton.PRIMARY, true);
            fire(closeButton, MouseEvent.MOUSE_DRAGGED, press.getX() + 120, press.getY() + 120, MouseButton.NONE, true);
            // The scene tells the button the pointer left it, which disarms it: releasing outside does not click.
            fire(closeButton, MouseEvent.MOUSE_EXITED_TARGET, press.getX() + 120, press.getY() + 120, MouseButton.NONE, true);
            fire(closeButton, MouseEvent.MOUSE_RELEASED, press.getX() + 120, press.getY() + 120, MouseButton.PRIMARY, false);
            layoutTree((Region) card.getScene().getRoot(), 800, 600);

            assertEquals(x0, card.getLayoutX(), 0.5, "a press on the close button does not drag the card");
            assertTrue(dialog.isShowing(), "the excluded press-drag did not close the dialog");
            dialog.close();
        });
    }

    @Test
    public void disablingDraggableMidDragCancelsButKeepsPosition() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = gestureDialog();
            dialog.setDragEnabled(true);
            showAndLayout(dialog, 800, 600);
            Region card = card(dialog);
            double x0 = card.getLayoutX();

            Point2D press = card.localToScene(card.getWidth() / 2, 24);
            fire(card, MouseEvent.MOUSE_PRESSED, press.getX(), press.getY(), MouseButton.PRIMARY, true);
            fire(card, MouseEvent.MOUSE_DRAGGED, press.getX() + 100, press.getY(), MouseButton.NONE, true);
            layoutTree((Region) card.getScene().getRoot(), 800, 600);
            assertEquals(x0 + 100, card.getLayoutX(), 2.0, "card follows the drag");

            // Disabling mid-drag cancels the gesture but keeps the current position.
            dialog.setDragEnabled(false);
            fire(card, MouseEvent.MOUSE_DRAGGED, press.getX() + 200, press.getY(), MouseButton.NONE, true);
            layoutTree((Region) card.getScene().getRoot(), 800, 600);
            assertEquals(x0 + 100, card.getLayoutX(), 2.0,
                    "disabling cancels further dragging and keeps the position (no recenter)");

            fire(card, MouseEvent.MOUSE_RELEASED, press.getX() + 200, press.getY(), MouseButton.PRIMARY, false);
            dialog.close();
        });
    }

    @Test
    public void disablingResizableMidResizeCancelsButKeepsSize() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = gestureDialog();
            dialog.setResizeEnabled(true);
            showAndLayout(dialog, 800, 600);
            Region card = card(dialog);
            double w0 = card.getWidth();

            Point2D press = card.localToScene(card.getWidth() - 3, card.getHeight() / 2);
            fire(card, MouseEvent.MOUSE_PRESSED, press.getX(), press.getY(), MouseButton.PRIMARY, true);
            fire(card, MouseEvent.MOUSE_DRAGGED, press.getX() + 100, press.getY(), MouseButton.NONE, true);
            layoutTree((Region) card.getScene().getRoot(), 800, 600);
            assertEquals(w0 + 200, card.getWidth(), 2.0, "card grows during the resize (twice the drag)");

            // Disabling mid-resize cancels the gesture but keeps the current size.
            dialog.setResizeEnabled(false);
            fire(card, MouseEvent.MOUSE_DRAGGED, press.getX() + 200, press.getY(), MouseButton.NONE, true);
            layoutTree((Region) card.getScene().getRoot(), 800, 600);
            assertEquals(w0 + 200, card.getWidth(), 2.0,
                    "disabling cancels further resizing and keeps the size (no reset to auto)");

            fire(card, MouseEvent.MOUSE_RELEASED, press.getX() + 200, press.getY(), MouseButton.PRIMARY, false);
            dialog.close();
        });
    }

    // ==================== Card size bounds ====================

    @Test
    public void cardSizeBoundsDefaults() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = new RXDialog<>();
            assertEquals(RXDialog.DEFAULT_MIN_CARD_WIDTH, dialog.getMinCardWidth(), 0.0);
            assertEquals(Region.USE_COMPUTED_SIZE, dialog.getMinCardHeight(), 0.0,
                    "min height defaults to content-driven so the card never shrinks below its content");
            assertEquals(Region.USE_COMPUTED_SIZE, dialog.getPrefCardWidth(), 0.0, "pref defaults to computed");
            assertEquals(Region.USE_COMPUTED_SIZE, dialog.getPrefCardHeight(), 0.0);
            assertEquals(Region.USE_COMPUTED_SIZE, dialog.getMaxCardWidth(), 0.0, "max defaults to unbounded");
            assertEquals(Region.USE_COMPUTED_SIZE, dialog.getMaxCardHeight(), 0.0);
        });
    }

    @Test
    public void cardBoundsResolveFromCss() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = new RXDialog<>();
            StackPane root = new StackPane(dialog);
            new Scene(root, 400, 300);
            dialog.setStyle("-rx-max-card-width: 444; -rx-min-card-height: 99;");
            root.applyCss();

            assertEquals(444, dialog.getMaxCardWidth(), 0.0, "-rx-max-card-width resolves from CSS");
            assertEquals(99, dialog.getMinCardHeight(), 0.0, "-rx-min-card-height resolves from CSS");
        });
    }

    @Test
    public void prefCardWidthSetsTheInitialCardWidth() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = gestureDialog();
            dialog.setPrefCardWidth(380);
            showAndLayout(dialog, 800, 600);
            Region card = card(dialog);

            assertEquals(380, card.getWidth(), 1.0, "the card opens at prefCardWidth");
            dialog.close();
        });
    }

    @Test
    public void maxCardWidthCapsResizeWithoutShrinkingTheControl() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = gestureDialog();
            dialog.setResizeEnabled(true);
            dialog.setMaxCardWidth(420);
            showAndLayout(dialog, 800, 600);
            Region card = card(dialog);

            assertEquals(800, dialog.getWidth(), 1.0,
                    "the control still fills the scene (the card bound did not leak to the control)");

            pressDragRelease(card, card.getWidth() - 3, card.getHeight() / 2, 1000, 0); // grow east, far

            assertEquals(420, card.getWidth(), 1.0, "resize is capped at maxCardWidth");
            dialog.close();
        });
    }

    @Test
    public void minCardWidthBoundsTheShrink() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = gestureDialog();
            dialog.setResizeEnabled(true);
            dialog.setPrefCardWidth(500);
            dialog.setMinCardWidth(320);
            showAndLayout(dialog, 800, 600);
            Region card = card(dialog);
            assertEquals(500, card.getWidth(), 1.0, "opens at prefCardWidth");

            pressDragRelease(card, card.getWidth() - 3, card.getHeight() / 2, -400, 0); // shrink east edge

            assertEquals(320, card.getWidth(), 1.0, "shrink is bounded by minCardWidth");
            dialog.close();
        });
    }

    @Test
    public void invertedCardBoundsClampToMinWithoutThrowing() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = gestureDialog();
            dialog.setMinCardWidth(550);
            dialog.setMaxCardWidth(350); // min > max (unreasonable)
            dialog.setPrefCardWidth(400);
            showAndLayout(dialog, 800, 600);
            Region card = card(dialog);

            // boundedSize makes min win (mirrors JFX Region.boundedSize); no exception.
            assertEquals(550, card.getWidth(), 1.0, "min wins when min > max");
            dialog.close();
        });
    }

    @Test
    public void maxCardHeightCapsResizeWithoutShrinkingTheControl() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = gestureDialog();
            dialog.setResizeEnabled(true);
            dialog.setMaxCardHeight(420);
            showAndLayout(dialog, 800, 600);
            Region card = card(dialog);

            assertEquals(600, dialog.getHeight(), 1.0,
                    "the control still fills the scene height (the card bound did not leak)");

            pressDragRelease(card, card.getWidth() / 2, card.getHeight() - 3, 0, 1000); // grow south, far

            assertEquals(420, card.getHeight(), 1.0, "height resize is capped at maxCardHeight");
            dialog.close();
        });
    }

    @Test
    public void maxCardWidthZeroCollapsesToMinConsistently() throws Exception {
        // A degenerate 0 max (not the USE_COMPUTED_SIZE -1 sentinel) must clamp the card to its
        // min in BOTH the skin clamp and layoutInArea, so the card cannot grow and never slides —
        // the skin's boundedSize mirrors Region.boundedSize exactly (no max<=0 "unbounded" quirk).
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = gestureDialog();
            dialog.setResizeEnabled(true);
            dialog.setPrefCardWidth(400);
            dialog.setMaxCardWidth(0);
            showAndLayout(dialog, 800, 600);
            Region card = card(dialog);
            double w0 = card.getWidth();
            double x0 = card.getLayoutX();
            assertEquals(RXDialog.DEFAULT_MIN_CARD_WIDTH, w0, 1.0, "a 0 max collapses the card to its min");

            pressDragRelease(card, card.getWidth() - 3, card.getHeight() / 2, 200, 0); // try to grow east

            assertEquals(w0, card.getWidth(), 1.0, "card stays at min under a 0 max");
            assertEquals(x0, card.getLayoutX(), 1.0, "card does not slide (clamp and layout agree)");
            dialog.close();
        });
    }

    @Test
    public void heightShrinkKeepsActionsInsideTheCard() throws Exception {
        // Guards against the action bar overflowing the card: with minCardHeight content-driven
        // by default, dragging the bottom edge up cannot shrink the card below the height its
        // content needs, so the action bar can't be pushed past the card's bottom edge.
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = gestureDialog();
            dialog.setResizeEnabled(true);
            showAndLayout(dialog, 800, 600);
            Region card = card(dialog);

            // Drag the south (bottom) edge up hard to try to shrink the height.
            pressDragRelease(card, card.getWidth() / 2, card.getHeight() - 3, 0, -400);

            Region actions = (Region) dialog.lookup(".actions");
            assertNotNull(actions, "the action bar exists");
            // The action bar is a direct child of the card; its bottom (card-local) must stay
            // within the card. A fixed min below the content would push it out (the bug).
            double actionsBottom = actions.getLayoutY() + actions.getHeight();
            assertTrue(actionsBottom <= card.getHeight() + 0.5,
                    "the action bar stays inside the card after shrinking the height (no overflow)");
            dialog.close();
        });
    }

    @Test
    public void nonModalEmptySpaceIsClickThrough() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog(ButtonType.OK);
            dialog.setModal(false);
            Region owner = new Region();
            new Scene(new RXOverlayPane(new StackPane(owner)), 400, 300);
            dialog.show(owner);

            assertFalse(dialog.isPickOnBounds(),
                    "a scene-filling dialog must not pick on bounds (Region defaults it to true)");
            // Node.contains honors pickOnBounds=false and falls back to geometry; the
            // control paints no background, so the space outside the card never picks
            // and a non-modal dialog leaves the rest of the scene interactive.
            assertFalse(dialog.contains(2.0, 2.0), "empty overlay space clicks through");
            Node backdrop = dialog.lookup(".rx-dialog > .rx-backdrop");
            assertTrue(backdrop.isMouseTransparent(), "the non-modal backdrop does not block either");

            dialog.setModal(true);
            assertFalse(backdrop.isMouseTransparent(), "the modal backdrop owns the blocking");

            dialog.close();
        });
    }

    @Test
    public void cardShadowRingDoesNotSwallowBackdropClicks() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = gestureDialog();
            Region owner = new Region();
            RXOverlayPane root = new RXOverlayPane(new StackPane(owner));
            new Scene(root, 400, 300);
            dialog.show(owner);
            layoutTree(root, 400, 300);

            Region card = card(dialog);
            assertTrue(card.getWidth() > 0, "the card is laid out");
            assertFalse(card.isPickOnBounds(),
                    "the card picks by geometry, not by its shadow-inflated bounds");
            assertTrue(card.contains(card.getWidth() / 2, card.getHeight() / 2),
                    "the card body still catches clicks");
            // The drop shadow inflates boundsInLocal past the background; a point in
            // that ring must not pick the card, so the click reaches the backdrop.
            assertFalse(card.contains(-4.0, -4.0), "the shadow ring clicks through to the backdrop");
            dialog.close();
        });
    }

    // ==================== Close request on a parent ====================

    @Test
    public void closeRequestConsumedOnAParentKeepsTheDialogOpen() throws Exception {
        // JavaFX hands a parent's handler a copy of the event; consuming the copy vetoes too.
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog(ButtonType.OK);
            Region owner = new Region();
            RXOverlayPane root = new RXOverlayPane(new StackPane(owner));
            new Scene(root, 400, 300);
            dialog.show(owner);
            EventHandler<RXDialogEvent> veto = Event::consume;
            root.addEventHandler(RXDialogEvent.CLOSE_REQUEST, veto);

            dialog.close();
            assertTrue(dialog.isShowing(), "a parent's veto keeps the dialog open");

            root.removeEventHandler(RXDialogEvent.CLOSE_REQUEST, veto);
            dialog.close();
            assertFalse(dialog.isShowing());
        });
    }

    // ==================== Escape ====================

    @Test
    public void modalTabTrapLeavesCtrlTabToATabPane() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog(ButtonType.OK);
            TabPane tabs = new TabPane(new Tab("One", new Label("one")), new Tab("Two", new Label("two")));
            Stage stage = showInWindow(dialog, tabs);
            try {
                tabs.requestFocus();
                Event.fireEvent(tabs, new KeyEvent(KeyEvent.KEY_PRESSED, KeyEvent.CHAR_UNDEFINED, "",
                        KeyCode.TAB, false, true, false, false));
                assertEquals(1, tabs.getSelectionModel().getSelectedIndex(), "Ctrl+Tab switches the tab");
                assertSame(tabs, stage.getScene().getFocusOwner(), "Ctrl+Tab does not move focus");

                Event.fireEvent(tabs, new KeyEvent(KeyEvent.KEY_PRESSED, KeyEvent.CHAR_UNDEFINED, "",
                        KeyCode.TAB, false, false, false, false));
                Node owner = stage.getScene().getFocusOwner();
                assertTrue(owner != tabs && isInside(owner, dialog), "a plain Tab stays trapped in the card");
            } finally {
                dialog.close();
                stage.hide();
            }
        });
    }

    @Test
    public void modalCtrlTabInATextAreaStaysInTheCard() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog();
            TextArea notes = new TextArea();
            dialog.setContent(notes);
            AtomicInteger pageFires = new AtomicInteger();
            Button page = new Button("page");
            page.setOnAction(e -> pageFires.incrementAndGet());
            RXOverlayPane root = new RXOverlayPane(new VBox(page));
            Stage stage = new Stage();
            Scene scene = new Scene(root, 480, 360);
            stage.setScene(scene);
            stage.show();
            dialog.show(page);
            root.applyCss();
            root.layout();
            try {
                notes.requestFocus();
                pressChordAtFocusOwner(scene, KeyCode.TAB, false, true);
                assertTrue(isInside(scene.getFocusOwner(), dialog),
                        "Ctrl+Tab in a text area keeps focus in the card");

                pressAtFocusOwner(scene, KeyCode.SPACE);
                assertEquals(0, pageFires.get(), "the button behind the backdrop is not fired");
            } finally {
                dialog.close();
                stage.hide();
            }
        });
    }

    @Test
    public void modalCtrlTabInAnEditableComboBoxStaysInTheCard() throws Exception {
        // An editable ComboBox forwards the key to its editor, whose text input binds Ctrl+Tab to traversal.
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog();
            ComboBox<String> combo = new ComboBox<>();
            combo.setEditable(true);
            dialog.setContent(combo);
            AtomicInteger pageFires = new AtomicInteger();
            Button page = new Button("page");
            page.setOnAction(e -> pageFires.incrementAndGet());
            RXOverlayPane root = new RXOverlayPane(new VBox(page));
            Stage stage = new Stage();
            Scene scene = new Scene(root, 480, 360);
            stage.setScene(scene);
            stage.show();
            dialog.show(page);
            root.applyCss();
            root.layout();
            try {
                combo.requestFocus();
                pressChordAtFocusOwner(scene, KeyCode.TAB, false, true);
                assertTrue(isInside(scene.getFocusOwner(), dialog),
                        "Ctrl+Tab in an editable combo box keeps focus in the card");

                pressAtFocusOwner(scene, KeyCode.SPACE);
                assertEquals(0, pageFires.get(), "the button behind the backdrop is not fired");
            } finally {
                dialog.close();
                stage.hide();
            }
        });
    }

    @Test
    public void modalTabRequestsFocusOnceWhenAFieldTakesItBack() throws Exception {
        // A required field that takes focus back when left empty sees one Tab as one attempt to leave.
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog();
            TextField name = new TextField();
            TextField city = new TextField();
            Button save = new Button("Save");
            dialog.setContent(new VBox(name, city, save));
            Button page = new Button("page");
            RXOverlayPane root = new RXOverlayPane(new VBox(page));
            Stage stage = new Stage();
            Scene scene = new Scene(root, 480, 360);
            stage.setScene(scene);
            stage.show();
            dialog.show(page);
            root.applyCss();
            root.layout();
            AtomicInteger validations = new AtomicInteger();
            AtomicInteger saveFocused = new AtomicInteger();
            scene.focusOwnerProperty().addListener((obs, oldOwner, newOwner) -> {
                if (newOwner == save) {
                    saveFocused.incrementAndGet();
                }
                if (oldOwner == name && newOwner != name && name.getText().isEmpty()) {
                    validations.incrementAndGet();
                    name.requestFocus();
                }
            });
            try {
                name.requestFocus();
                pressChordAtFocusOwner(scene, KeyCode.TAB, false, false);
                assertEquals(1, validations.get(), "one Tab leaves the empty field once");
                assertEquals(0, saveFocused.get(), "the trap does not try the controls further on");
                assertSame(name, scene.getFocusOwner(), "the field keeps the focus it took back");
            } finally {
                dialog.close();
                stage.hide();
            }
        });
    }

    @Test
    public void modalTabMovesPastAnEditableSpinner() throws Exception {
        // An editable Spinner's editor is a separate focus traversable node that hands focus back to the Spinner.
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog();
            Spinner<Integer> spinner = new Spinner<>(0, 10, 5);
            spinner.setEditable(true);
            Button save = new Button("Save");
            dialog.setContent(new VBox(spinner, save));
            Button page = new Button("page");
            RXOverlayPane root = new RXOverlayPane(new VBox(page));
            Stage stage = new Stage();
            Scene scene = new Scene(root, 480, 360);
            stage.setScene(scene);
            stage.show();
            dialog.show(page);
            root.applyCss();
            root.layout();
            try {
                spinner.requestFocus();
                pressChordAtFocusOwner(scene, KeyCode.TAB, false, false);
                assertSame(save, scene.getFocusOwner(), "Tab moves from the spinner to Save");

                pressChordAtFocusOwner(scene, KeyCode.TAB, true, false);
                assertSame(spinner, scene.getFocusOwner(), "Shift+Tab moves from Save back to the spinner");

                pressChordAtFocusOwner(scene, KeyCode.TAB, false, true);
                assertSame(save, scene.getFocusOwner(), "Ctrl+Tab moves from the spinner to Save");
            } finally {
                dialog.close();
                stage.hide();
            }
        });
    }

    @Test
    public void escapeInAFormattedTextAreaGoesToTheApplicationFirst() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog(ButtonType.CANCEL, ButtonType.OK);
            TextArea area = new TextArea("note");
            // A length limit: JavaFX's TextArea does not use Escape, formatter or not.
            area.setTextFormatter(new TextFormatter<String>(change ->
                    change.getControlNewText().length() <= 200 ? change : null));
            AtomicInteger handled = new AtomicInteger();
            area.addEventHandler(KeyEvent.KEY_PRESSED, event -> {
                if (event.getCode() == KeyCode.ESCAPE) {
                    handled.incrementAndGet();
                    event.consume();
                }
            });
            Stage stage = showInWindow(dialog, new VBox(area));
            try {
                area.requestFocus();
                pressEscape(area);
                assertEquals(1, handled.get(), "the application's handler gets the Escape");
                assertTrue(dialog.isShowing(), "and it keeps the dialog open by using it");
            } finally {
                dialog.close();
                stage.hide();
            }
        });
    }

    @Test
    public void escapeFromAFocusedNodeClosesTheDialog() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog(ButtonType.CANCEL, ButtonType.OK);
            TextField field = new TextField("text");
            Stage stage = showInWindow(dialog, new VBox(field));
            try {
                pressEscape(field);
                assertFalse(dialog.isShowing());
                assertEquals(ButtonType.CANCEL, dialog.getResult());
            } finally {
                stage.hide();
            }
        });
    }

    @Test
    public void escapeIgnoredByANestedDialogDoesNotCloseItsParent() throws Exception {
        runOnFx(() -> {
            Button edit = new Button("Edit address");
            RXDialog<ButtonType> parent = newDialog(ButtonType.CANCEL);
            RXDialog<ButtonType> child = newDialog(ButtonType.OK);
            child.setCloseOnEscape(false);
            Stage stage = showInWindow(parent, new RXOverlayPane(edit));
            try {
                Scene scene = stage.getScene();
                child.show(edit);
                assertTrue(isInside(scene.getFocusOwner(), child));

                pressAtFocusOwner(scene, KeyCode.ESCAPE);
                assertTrue(parent.isShowing(), "Escape in the child must not dismiss the parent");
                assertTrue(child.isShowing());

                child.setCloseOnEscape(true);
                pressAtFocusOwner(scene, KeyCode.ESCAPE);
                assertFalse(child.isShowing());
                assertTrue(parent.isShowing());
            } finally {
                stage.hide();
            }
        });
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    public void escapeInANestedFormattedFieldRevertsTheEditThenClosesOnlyTheChild(boolean modal) throws Exception {
        runOnFx(() -> {
            Button edit = new Button("Edit address");
            RXDialog<ButtonType> parent = newDialog(ButtonType.CANCEL);
            RXDialog<ButtonType> child = newDialog(ButtonType.CANCEL);
            child.setModal(modal);
            TextField field = new TextField();
            field.setTextFormatter(new TextFormatter<>(new DefaultStringConverter(), "saved"));
            child.setContent(field);
            Stage stage = showInWindow(parent, new RXOverlayPane(edit));
            try {
                Scene scene = stage.getScene();
                child.show(edit);
                field.requestFocus();
                assertSame(field, scene.getFocusOwner());
                field.replaceText(0, field.getLength(), "draft");

                pressAtFocusOwner(scene, KeyCode.ESCAPE);
                assertEquals("saved", field.getText());
                assertTrue(child.isShowing());
                assertTrue(parent.isShowing());

                pressAtFocusOwner(scene, KeyCode.ESCAPE);
                assertTrue(parent.isShowing(), "the parent filter must leave Escape to the child");
                assertFalse(child.isShowing());
                assertEquals(ButtonType.CANCEL, child.getResult());
            } finally {
                stage.hide();
            }
        });
    }

    @Test
    public void escapeClosesAnOpenPickerBeforeTheDialog() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog(ButtonType.CANCEL, ButtonType.OK);
            RXDatePicker picker = new RXDatePicker();
            Stage stage = showInWindow(dialog, picker);
            try {
                TextField editor = PickerTestSupport.editor(picker, 0);
                picker.show();
                assertTrue(picker.isShowing(), "precondition: the popup is open");

                pressEscape(editor);
                assertFalse(picker.isShowing(), "the first Escape closes the popup");
                assertTrue(dialog.isShowing(), "and leaves the dialog open");

                pressEscape(editor);
                assertFalse(dialog.isShowing(), "the next Escape closes the dialog");
            } finally {
                PickerTestSupport.hideAllPopups();
                stage.hide();
            }
        });
    }

    @Test
    public void escapeClosesOpenSuggestionsOfAFormattedFieldBeforeTheDialog() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog(ButtonType.CANCEL, ButtonType.OK);
            FocusableAutoCompleteField field = new FocusableAutoCompleteField();
            field.getSuggestions().setAll("1001", "1002", "2001");
            field.setTextFormatter(new TextFormatter<String>(change ->
                    change.getControlNewText().matches("\\d*") ? change : null));
            Stage stage = showInWindow(dialog, new VBox(field));
            try {
                field.focusInPlace();
                Scene scene = stage.getScene();
                pressAtFocusOwner(scene, KeyCode.DOWN);
                assertTrue(field.isPopupShowing(), "precondition: the suggestions are open");

                pressAtFocusOwner(scene, KeyCode.ESCAPE);
                assertFalse(field.isPopupShowing(), "the first Escape closes the suggestions");
                assertTrue(dialog.isShowing(), "and leaves the dialog open");

                pressAtFocusOwner(scene, KeyCode.ESCAPE);
                assertFalse(dialog.isShowing(), "the next Escape closes the dialog");
            } finally {
                if (dialog.isShowing()) {
                    dialog.close();
                }
                stage.hide();
            }
        });
    }

    @Test
    public void escapeRevertsAnEditBeforeClosingTheDialog() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog(ButtonType.CANCEL, ButtonType.OK);
            TextField field = new TextField();
            field.setTextFormatter(new TextFormatter<>(new DefaultStringConverter(), "saved"));
            Stage stage = showInWindow(dialog, new VBox(field));
            try {
                // setText would commit the value; an edit goes through the content.
                field.replaceText(0, field.getLength(), "draft");

                pressEscape(field);
                assertEquals("saved", field.getText(), "the first Escape reverts the edit");
                assertTrue(dialog.isShowing(), "and leaves the dialog open");

                pressEscape(field);
                assertFalse(dialog.isShowing(), "with nothing to revert, Escape closes the dialog");
            } finally {
                stage.hide();
            }
        });
    }

    @Test
    public void handlersOfANumberFieldComeBeforeTheDialogOnEscape() throws Exception {
        runOnFx(() -> {
            for (Control field : List.of(new RXDecimalField(), new RXMaterialIntegerField(), new RXNumberSpinner())) {
                String name = field.getClass().getSimpleName();
                RXDialog<ButtonType> dialog = newDialog(ButtonType.CANCEL, ButtonType.OK);
                Stage stage = showInWindow(dialog, new VBox(field));
                try {
                    Node target = field instanceof TextField ? field : field.lookup(".editor");
                    field.setOnKeyPressed(KeyEvent::consume);
                    pressEscape(target);
                    assertTrue(dialog.isShowing(), name + ": the handler used the first Escape");

                    field.setOnKeyPressed(null);
                    pressEscape(target);
                    assertFalse(dialog.isShowing(), name + ": nothing used the next one");
                } finally {
                    dialog.close();
                    stage.hide();
                }
            }
        });
    }

    @Test
    public void escapeFromANumberFieldInAListClosesTheDialog() throws Exception {
        // The list around the field would use up the Escape the field lets go on.
        runOnFx(() -> {
            for (Control field : List.of(new RXDecimalField(), new RXNumberSpinner())) {
                RXDialog<ButtonType> dialog = newDialog(ButtonType.CANCEL, ButtonType.OK);
                ListView<String> list = listWithACellOf(field);
                Stage stage = showInWindow(dialog, list);
                try {
                    Node target = field instanceof TextField ? field : field.lookup(".editor");
                    assertTrue(isInside(target, list), "precondition: the cell shows the field");
                    pressEscape(target);
                    assertFalse(dialog.isShowing(), field.getClass().getSimpleName());
                } finally {
                    dialog.close();
                    stage.hide();
                }
            }
        });
    }

    @Test
    public void escapeFromAFieldWithNullTextClosesTheDialog() throws Exception {
        // A field bound to a text that is null looks empty, and has nothing to revert.
        runOnFx(() -> {
            TextField formatted = new TextField();
            formatted.setTextFormatter(new TextFormatter<>(new DefaultStringConverter()));
            RXDecimalField numberInAList = new RXDecimalField();
            for (TextField field : List.of(formatted, numberInAList)) {
                field.textProperty().bindBidirectional(new SimpleStringProperty());
                RXDialog<ButtonType> dialog = newDialog(ButtonType.CANCEL, ButtonType.OK);
                Stage stage = showInWindow(dialog,
                        field == numberInAList ? listWithACellOf(field) : new VBox(field));
                try {
                    assertNull(field.getText(), "precondition: the text is null");
                    pressEscape(field);
                    assertFalse(dialog.isShowing(), field.getClass().getSimpleName());
                } finally {
                    dialog.close();
                    stage.hide();
                }
            }
        });
    }

    @Test
    public void escapeClearsATextSelectionBeforeClosingTheDialog() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog(ButtonType.CANCEL, ButtonType.OK);
            RXTextView text = new RXTextView("Details to copy");
            Stage stage = showInWindow(dialog, text);
            try {
                text.selectAll();

                pressEscape(text);
                assertEquals(0, text.getSelection().getLength(), "the first Escape clears the selection");
                assertTrue(dialog.isShowing(), "and leaves the dialog open");

                pressEscape(text);
                assertFalse(dialog.isShowing(), "the next Escape closes the dialog");
            } finally {
                stage.hide();
            }
        });
    }

    @Test
    public void escapeLeavesTheDialogOpenWithoutCloseOnEscape() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog(ButtonType.CANCEL, ButtonType.OK);
            dialog.setCloseOnEscape(false);
            TextField field = new TextField();
            field.setTextFormatter(new TextFormatter<>(new DefaultStringConverter(), "saved"));
            Stage stage = showInWindow(dialog, new VBox(field));
            try {
                pressEscape(field);
                assertTrue(dialog.isShowing());
            } finally {
                dialog.close();
                stage.hide();
            }
        });
    }

    @Test
    public void escapeFromAListOrATableClosesTheDialog() throws Exception {
        // JavaFX lists, trees and editable tables use up every Escape, also when
        // nothing is being edited.
        runOnFx(() -> {
            ListView<String> list = new ListView<>(FXCollections.observableArrayList("a", "b"));
            TreeView<String> tree = new TreeView<>(new TreeItem<>("root"));
            TableView<String> table = new TableView<>(FXCollections.observableArrayList("a", "b"));
            table.getColumns().add(new TableColumn<>("Name"));
            table.setEditable(true);
            TreeTableView<String> treeTable = new TreeTableView<>(new TreeItem<>("root"));
            treeTable.getColumns().add(new TreeTableColumn<>("Name"));
            treeTable.setEditable(true);
            List<String> leftOpen = new ArrayList<>();
            for (Node view : List.of(list, tree, table, treeTable)) {
                RXDialog<ButtonType> dialog = newDialog(ButtonType.CANCEL, ButtonType.OK);
                Stage stage = showInWindow(dialog, view);
                try {
                    view.requestFocus();
                    pressEscape(view);
                    if (dialog.isShowing()) {
                        leftOpen.add(view.getClass().getSimpleName());
                    }
                } finally {
                    dialog.close();
                    stage.hide();
                }
            }
            assertEquals(List.of(), leftOpen, "Escape from a list or a table that is not editing closes the dialog");
        });
    }

    @Test
    public void escapeCancelsAListEditBeforeClosingTheDialog() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog(ButtonType.CANCEL, ButtonType.OK);
            ListView<String> list = new ListView<>(FXCollections.observableArrayList("a", "b"));
            list.setEditable(true);
            list.setCellFactory(TextFieldListCell.forListView());
            Stage stage = showInWindow(dialog, list);
            try {
                list.edit(0);
                list.applyCss();
                list.layout();
                Node editor = list.lookup(".text-field");
                assertNotNull(editor, "precondition: the cell shows its editor");

                pressEscape(editor);
                assertEquals(-1, list.getEditingIndex(), "the first Escape cancels the edit");
                assertTrue(dialog.isShowing(), "and leaves the dialog open");

                pressEscape(list);
                assertFalse(dialog.isShowing(), "the next Escape closes the dialog");
            } finally {
                stage.hide();
            }
        });
    }

    @Test
    public void aReadOnlyTableLeavesTheFirstEscapeToTheApplication() throws Exception {
        // A read-only table does not use Escape, so a filter the application adds on
        // it runs before the dialog closes.
        runOnFx(() -> {
            TableView<String> table = new TableView<>(FXCollections.observableArrayList("a", "b"));
            table.getColumns().add(new TableColumn<>("Name"));
            assertApplicationUsesTheFirstEscape(table, table.getSelectionModel());

            TreeItem<String> root = new TreeItem<>("root");
            root.getChildren().add(new TreeItem<>("a"));
            root.setExpanded(true);
            TreeTableView<String> treeTable = new TreeTableView<>(root);
            treeTable.getColumns().add(new TreeTableColumn<>("Name"));
            assertApplicationUsesTheFirstEscape(treeTable, treeTable.getSelectionModel());
        });
    }

    @Test
    public void escapeFromAMenuButtonClosesTheDialog() throws Exception {
        // A menu button uses up every Escape, also with its menu closed.
        runOnFx(() -> {
            List<String> leftOpen = new ArrayList<>();
            for (MenuButton button : List.of(new MenuButton("More", null, new MenuItem("Export")),
                    new SplitMenuButton(new MenuItem("Save as")))) {
                RXDialog<ButtonType> dialog = newDialog(ButtonType.CANCEL, ButtonType.OK);
                Stage stage = showInWindow(dialog, button);
                try {
                    button.requestFocus();
                    pressEscape(button);
                    if (dialog.isShowing()) {
                        leftOpen.add(button.getClass().getSimpleName());
                    }
                } finally {
                    dialog.close();
                    stage.hide();
                }
            }
            assertEquals(List.of(), leftOpen, "Escape from a menu button with its menu closed closes the dialog");
        });
    }

    @Test
    public void escapeClosesAnOpenMenuBeforeTheDialog() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog(ButtonType.CANCEL, ButtonType.OK);
            MenuButton button = new MenuButton("More", null, new MenuItem("Export"));
            Stage stage = showInWindow(dialog, button);
            try {
                button.requestFocus();
                button.show();
                assertTrue(button.isShowing(), "precondition: the menu is open");

                pressEscape(button);
                assertFalse(button.isShowing(), "the first Escape closes the menu");
                assertTrue(dialog.isShowing(), "and leaves the dialog open");

                pressEscape(button);
                assertFalse(dialog.isShowing(), "the next Escape closes the dialog");
            } finally {
                button.hide();
                stage.hide();
            }
        });
    }

    @Test
    public void escapeCancelsAnEditInAFormattedCellBeforeClosingTheDialog() throws Exception {
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = newDialog(ButtonType.CANCEL, ButtonType.OK);
            ListView<Integer> list = new ListView<>(FXCollections.observableArrayList(123, 456));
            list.setEditable(true);
            list.setCellFactory(view -> new TextFieldListCell<>(new IntegerStringConverter()) {
                @Override
                public void startEdit() {
                    super.startEdit();
                    if (getGraphic() instanceof TextField field && field.getTextFormatter() == null) {
                        field.setTextFormatter(new TextFormatter<>(
                                change -> change.getControlNewText().matches("\\d*") ? change : null));
                    }
                }
            });
            Stage stage = showInWindow(dialog, list);
            try {
                list.edit(0);
                list.applyCss();
                list.layout();
                TextField editor = (TextField) list.lookup(".text-field");
                assertNotNull(editor, "precondition: the cell shows its editor");
                editor.replaceText(0, editor.getLength(), "789");

                pressAndReleaseEscape(editor);
                assertEquals(-1, list.getEditingIndex(), "the first Escape cancels the edit");
                assertEquals(123, list.getItems().get(0), "and keeps the value");
                assertTrue(dialog.isShowing(), "and leaves the dialog open");

                pressAndReleaseEscape(list);
                assertFalse(dialog.isShowing(), "the next Escape closes the dialog");
            } finally {
                stage.hide();
            }
        });
    }

    // ==================== Helpers ====================

    // Shows the view in a dialog with its first row selected; an application filter on
    // the view clears the selection on Escape and keeps the key while there is one.
    private static void assertApplicationUsesTheFirstEscape(Control view, MultipleSelectionModel<?> selection) {
        String name = view.getClass().getSimpleName();
        AtomicInteger calls = new AtomicInteger();
        view.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.ESCAPE) {
                calls.incrementAndGet();
                if (!selection.isEmpty()) {
                    selection.clearSelection();
                    event.consume();
                }
            }
        });
        RXDialog<ButtonType> dialog = newDialog(ButtonType.CANCEL, ButtonType.OK);
        Stage stage = showInWindow(dialog, view);
        try {
            view.requestFocus();
            selection.select(0);

            pressEscape(view);
            assertEquals(1, calls.get(), name + ": the application's filter sees the first Escape");
            assertTrue(selection.isEmpty(), name + ": and clears the selection");
            assertTrue(dialog.isShowing(), name + ": the dialog stays open");

            pressEscape(view);
            assertFalse(dialog.isShowing(), name + ": the next Escape closes the dialog");
        } finally {
            dialog.close();
            stage.hide();
        }
    }

    // Asserts that focus is in the dialog, and that Tab and Shift+Tab keep it there.
    private static void assertFocusStaysIn(Scene scene, RXDialog<?> dialog, String message) {
        assertTrue(isInside(scene.getFocusOwner(), dialog), message);
        for (int i = 0; i < 4; i++) {
            pressTab(scene.getFocusOwner(), i % 2 == 1);
            assertTrue(isInside(scene.getFocusOwner(), dialog), message + " (after Tab " + (i + 1) + ")");
        }
    }

    private static void pressTab(Node node, boolean shift) {
        Event.fireEvent(node, new KeyEvent(KeyEvent.KEY_PRESSED, KeyEvent.CHAR_UNDEFINED, "", KeyCode.TAB,
                shift, false, false, false));
    }

    // A window with a button to open dialogs from and one more page button that Tab could reach.
    private record StackWindow(Stage stage, Scene scene, Button owner, List<RXDialog<?>> dialogs) {

        void show(RXDialog<?> dialog) {
            dialogs.add(dialog);
            dialog.show(owner);
        }
    }

    private static StackWindow openStackWindow() {
        Button owner = new Button("Open");
        RXOverlayPane root = new RXOverlayPane(new VBox(new Button("page"), owner));
        Stage stage = new Stage();
        Scene scene = new Scene(root, 480, 360);
        stage.setScene(scene);
        stage.show();
        owner.requestFocus();
        return new StackWindow(stage, scene, owner, new ArrayList<>());
    }

    // A non-animated dialog whose card has a button and two action buttons to Tab between.
    private static RXDialog<ButtonType> stackedDialog(boolean modal, String buttonText) {
        RXDialog<ButtonType> dialog = newDialog(ButtonType.CANCEL, ButtonType.OK);
        dialog.setModal(modal);
        dialog.setContent(new Button(buttonText));
        return dialog;
    }

    private static Node backdrop(RXDialog<?> dialog) {
        return dialog.lookup(".rx-dialog > .rx-backdrop");
    }

    // A primary click near the window's corner, outside every card.
    private static MouseEvent cornerClick() {
        return new MouseEvent(MouseEvent.MOUSE_CLICKED, 2.0, 2.0, 2.0, 2.0, MouseButton.PRIMARY, 1,
                false, false, false, false, false, false, false, false, false, false, null);
    }

    // Waits for two pulses of the shown window, so CSS, layout and the scene's focus clean-up run.
    private static void awaitPulses(Scene scene) throws Exception {
        CountDownLatch pulses = new CountDownLatch(2);
        Runnable listener = () -> {
            pulses.countDown();
            Platform.requestNextPulse();
        };
        runOnFx(() -> {
            scene.addPostLayoutPulseListener(listener);
            Platform.requestNextPulse();
        });
        try {
            assertTrue(pulses.await(5, TimeUnit.SECONDS), "the window did not pulse");
        } finally {
            runOnFx(() -> scene.removePostLayoutPulseListener(listener));
        }
    }

    // Shows the dialog with the given content in a shown window, as the user meets it.
    private static Stage showInWindow(RXDialog<?> dialog, Node content) {
        dialog.setContent(content);
        Button owner = new Button("Open");
        RXOverlayPane root = new RXOverlayPane(new StackPane(owner));
        Stage stage = new Stage();
        stage.setScene(new Scene(root, 480, 360));
        stage.show();
        dialog.show(owner);
        root.applyCss();
        root.layout();
        return stage;
    }

    private static ListView<String> listWithACellOf(Node node) {
        ListView<String> list = new ListView<>(FXCollections.observableArrayList("a"));
        list.setCellFactory(view -> new ListCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : node);
            }
        });
        return list;
    }

    private static boolean isInside(Node node, Parent ancestor) {
        for (Node current = node; current != null; current = current.getParent()) {
            if (current == ancestor) {
                return true;
            }
        }
        return false;
    }

    // Fired at the node, as the scene delivers a key to its focus owner.
    private static void pressEscape(Node node) {
        Event.fireEvent(node, new KeyEvent(KeyEvent.KEY_PRESSED, KeyEvent.CHAR_UNDEFINED, "", KeyCode.ESCAPE,
                false, false, false, false));
    }

    // Fired at the scene's focus owner, as the window delivers system input: press, then release.
    private static void pressAtFocusOwner(Scene scene, KeyCode code) {
        Node owner = scene.getFocusOwner();
        EventTarget target = owner != null ? owner : scene;
        Event.fireEvent(target, new KeyEvent(KeyEvent.KEY_PRESSED, KeyEvent.CHAR_UNDEFINED, "", code,
                false, false, false, false));
        Event.fireEvent(target, new KeyEvent(KeyEvent.KEY_RELEASED, KeyEvent.CHAR_UNDEFINED, "", code,
                false, false, false, false));
    }

    // Fired as system input: the press at the focus owner, the release at whatever owns focus after it.
    private static void pressChordAtFocusOwner(Scene scene, KeyCode code, boolean shift, boolean control) {
        Event.fireEvent(scene.getFocusOwner(), new KeyEvent(KeyEvent.KEY_PRESSED, KeyEvent.CHAR_UNDEFINED, "",
                code, shift, control, false, false));
        Event.fireEvent(scene.getFocusOwner(), new KeyEvent(KeyEvent.KEY_RELEASED, KeyEvent.CHAR_UNDEFINED, "",
                code, shift, control, false, false));
    }

    // Suggestions open only in a focused field, and a test JVM may not get the
    // window focus that node focus needs; the field is marked focused directly.
    private static final class FocusableAutoCompleteField extends RXAutoCompleteField {

        private void focusInPlace() {
            requestFocus();
            setFocused(true);
        }
    }

    // A text field in a cell cancels the cell's edit when Escape is released.
    private static void pressAndReleaseEscape(Node node) {
        pressEscape(node);
        Event.fireEvent(node, new KeyEvent(KeyEvent.KEY_RELEASED, KeyEvent.CHAR_UNDEFINED, "", KeyCode.ESCAPE,
                false, false, false, false));
    }

    private static RXDialog<ButtonType> newDialog(ButtonType... types) {
        RXDialog<ButtonType> dialog = new RXDialog<>();
        dialog.setAnimated(false);
        dialog.setResultConverter(buttonType -> buttonType);
        dialog.getButtonTypes().setAll(types);
        return dialog;
    }

    // A non-animated dialog with real content, so its card has a genuine pref size to drag/resize.
    private static RXDialog<ButtonType> gestureDialog() {
        RXDialog<ButtonType> dialog = new RXDialog<>();
        dialog.setAnimated(false);
        dialog.setContent(new RXDialogContent("Title",
                "Body text that is long enough to give the card a real preferred size."));
        dialog.getButtonTypes().setAll(ButtonType.OK);
        return dialog;
    }

    // Shows the dialog over a fresh sized scene and runs a deterministic layout pass.
    private static Region showAndLayout(RXDialog<?> dialog, double width, double height) {
        Region owner = new Region();
        RXOverlayPane root = new RXOverlayPane(new StackPane(owner));
        new Scene(root, width, height);
        dialog.show(owner);
        return layoutTree(root, width, height);
    }

    // Forces the whole scene-graph (layer, dialog control, card) to lay out at a known size.
    private static Region layoutTree(Region root, double width, double height) {
        root.resize(width, height);
        root.applyCss();
        root.layout();
        return root;
    }

    private static Region card(RXDialog<?> dialog) {
        return (Region) dialog.lookup(".rx-dialog > .panel");
    }

    // Shows an animated dialog whose linear transition is slow enough that a test sees
    // it in flight, with the card barely moved from its starting pose.
    private static RXDialog<ButtonType> showSlowDialog(RXDialog.TransitionOrigin origin) throws Exception {
        AtomicReference<RXDialog<ButtonType>> holder = new AtomicReference<>();
        runOnFx(() -> {
            RXDialog<ButtonType> dialog = gestureDialog();
            dialog.setAnimated(true);
            dialog.setAnimationDuration(Duration.minutes(10.0));
            dialog.setAnimationInterpolator(Interpolator.LINEAR);
            dialog.setTransitionOrigin(origin);
            showAndLayout(dialog, 800.0, 600.0);
            holder.set(dialog);
        });
        return holder.get();
    }

    // Waits until the running transition has applied a new frame: the card's opacity follows
    // the transition progress, so any change marks one.
    private static void awaitNextFrame(RXDialog<?> dialog) throws Exception {
        AtomicReference<Double> before = new AtomicReference<>();
        runOnFx(() -> before.set(card(dialog).getOpacity()));
        awaitFx(() -> card(dialog).getOpacity() != before.get(), "the transition did not advance");
    }

    // Polls the condition on the FX thread while the test thread sleeps, so pulses keep running.
    private static void awaitFx(BooleanSupplier condition, String message) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        AtomicBoolean met = new AtomicBoolean();
        while (true) {
            runOnFx(() -> met.set(condition.getAsBoolean()));
            if (met.get()) {
                return;
            }
            if (System.nanoTime() > deadline) {
                throw new AssertionError(message);
            }
            Thread.sleep(16L);
        }
    }

    // Ends any transition at once, so a slow timeline never outlives its test.
    private static void stopAndClose(RXDialog<?> dialog) {
        dialog.setAnimated(false);
        dialog.close();
    }

    // Fires a full press -> drag -> release on the card (local press point, scene-space delta),
    // then re-lays-out so the gesture's requestLayout is applied before assertions.
    private static void pressDragRelease(Node card, double localX, double localY, double dx, double dy) {
        Point2D press = card.localToScene(localX, localY);
        fire(card, MouseEvent.MOUSE_PRESSED, press.getX(), press.getY(), MouseButton.PRIMARY, true);
        fire(card, MouseEvent.MOUSE_DRAGGED, press.getX() + dx, press.getY() + dy, MouseButton.NONE, true);
        fire(card, MouseEvent.MOUSE_RELEASED, press.getX() + dx, press.getY() + dy, MouseButton.PRIMARY, false);
        ((Parent) card.getScene().getRoot()).layout();
    }

    private static void fire(Node node, EventType<MouseEvent> type, double sceneX, double sceneY,
                             MouseButton button, boolean primaryDown) {
        node.fireEvent(new MouseEvent(type, sceneX, sceneY, sceneX, sceneY, button,
                button == MouseButton.NONE ? 0 : 1,
                false, false, false, false, primaryDown, false, false, false, false, false, null));
    }

    private static List<RXDialogEvent> recordEvents(RXDialog<ButtonType> dialog) {
        List<RXDialogEvent> events = new ArrayList<>();
        dialog.addEventHandler(RXDialogEvent.ANY, events::add);
        return events;
    }

    private static void runOnFx(Runnable action) throws Exception {
        if (Platform.isFxApplicationThread()) {
            action.run();
            return;
        }
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable error) {
                failure.set(error);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(10, TimeUnit.SECONDS)) {
            throw new AssertionError("FX action timed out");
        }
        Throwable error = failure.get();
        if (error instanceof Exception) {
            throw (Exception) error;
        }
        if (error != null) {
            throw new AssertionError(error);
        }
    }
}
