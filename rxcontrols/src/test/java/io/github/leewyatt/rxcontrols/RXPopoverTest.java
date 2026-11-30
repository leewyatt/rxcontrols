package io.github.leewyatt.rxcontrols;

import atlantafx.base.theme.PrimerLight;
import io.github.leewyatt.rxcontrols.theme.RXAtlantaFXThemeBridge;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.event.Event;
import javafx.event.EventTarget;
import javafx.event.EventType;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.Duration;
import javafx.util.StringConverter;
import javafx.util.converter.DefaultStringConverter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link RXPopover}: show preconditions, paired lifecycle events, anchor
 * switching, close reasons, focus and keys, and the card styles. Keys are fired
 * at the anchor scene's focus owner, where JavaFX hands system input to the
 * popup first; assertions read each scene's focus owner, never
 * {@code isFocused}, since a test window may not hold the system focus.
 */
public class RXPopoverTest {

    private Stage stage;
    private Scene ownerScene;
    private Button anchor;
    private Button other;
    private TextField ownerField;
    private final List<String> log = new ArrayList<>();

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
        Platform.setImplicitExit(false);
    }

    @AfterEach
    public void cleanup() throws InterruptedException {
        runOnFx(() -> {
            if (stage != null) {
                stage.hide();
                stage = null;
            }
        });
    }

    // ==================== Preconditions ====================

    @Test
    public void initiallyClosed() throws InterruptedException {
        runOnFx(() -> {
            RXPopover popover = new RXPopover();
            assertFalse(popover.isShowing());
            assertNull(popover.getAnchor());
            assertTrue(popover.getStyleClass().contains("rx-popover"));
        });
    }

    @Test
    public void nullUnshownOrDisabledAnchorOpensNothing() throws InterruptedException {
        runOnFx(() -> {
            RXPopover popover = recorded(new RXPopover(new Label("text")));
            popover.show(null);
            popover.show(new Button("detached"));
            showOwner();
            anchor.setDisable(true);
            popover.show(anchor);
            popover.toggle(anchor);
            assertFalse(popover.isShowing());
            assertNull(popover.getAnchor());
            assertTrue(log.isEmpty(), "no event: " + log);
        });
    }

    @Test
    public void anchorInAHiddenWindowOpensNothing() throws InterruptedException {
        runOnFx(() -> {
            RXPopover popover = recorded(new RXPopover(new Label("text")));
            Button button = new Button("hidden window");
            new Scene(new StackPane(button), 100, 60);
            popover.show(button);
            assertFalse(popover.isShowing());
            assertTrue(log.isEmpty(), "no event: " + log);
        });
    }

    // ==================== Showing state and events ====================

    @Test
    public void showAndHideFireOnePair() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = new RXPopover(new Label("text"));
            List<String> seen = new ArrayList<>();
            popover.setOnShown(e -> seen.add("shown " + popover.isShowing() + " " + (popover.getAnchor() == anchor)
                    + " " + (e.getAnchor() == anchor) + " " + e.getReason()));
            popover.setOnHidden(e -> seen.add("hidden " + popover.isShowing() + " " + popover.getAnchor()
                    + " " + (e.getAnchor() == anchor) + " " + e.getReason()));

            popover.show(anchor);
            assertTrue(popover.isShowing());
            assertSame(anchor, popover.getAnchor());
            popover.hide();
            assertFalse(popover.isShowing());
            assertNull(popover.getAnchor());
            popover.hide();
            assertEquals(List.of("shown true true true null", "hidden false null true PROGRAMMATIC"), seen);
        });
    }

    @Test
    public void toggleOpensThenCloses() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = recorded(new RXPopover(new Label("text")));
            popover.toggle(anchor);
            assertTrue(popover.isShowing());
            popover.toggle(other);
            assertFalse(popover.isShowing(), "toggle closes whatever the anchor");
            assertEquals(List.of("SHOWN open", "HIDDEN open PROGRAMMATIC"), log);
        });
    }

    @Test
    public void showOnTheSameAnchorFiresNothing() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = recorded(new RXPopover(new Label("text")));
            popover.show(anchor);
            popover.show(anchor);
            assertTrue(popover.isShowing());
            assertEquals(List.of("SHOWN open"), log);
        });
    }

    @Test
    public void showOnAnotherAnchorClosesThenOpens() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = recorded(new RXPopover(new Label("text")));
            popover.show(anchor);
            popover.show(other);
            assertTrue(popover.isShowing());
            assertSame(other, popover.getAnchor());
            assertEquals(List.of("SHOWN open", "HIDDEN open PROGRAMMATIC", "SHOWN other"), log);
            popover.hide();
            assertEquals("HIDDEN other PROGRAMMATIC", log.get(log.size() - 1));
        });
    }

    // ==================== Re-entrant callbacks ====================

    @Test
    public void showFromOnHiddenOpensAgain() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = recorded(new RXPopover(new Label("text")));
            popover.show(anchor);
            popover.setOnHidden(e -> {
                log.add("HIDDEN " + idOf(e.getAnchor()) + " " + e.getReason());
                popover.show(other);
            });
            popover.hide();
            assertTrue(popover.isShowing());
            assertSame(other, popover.getAnchor());
            assertEquals(List.of("SHOWN open", "HIDDEN open PROGRAMMATIC", "SHOWN other"), log);
        });
    }

    @Test
    public void hideFromOnShownCloses() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = recorded(new RXPopover(new Label("text")));
            popover.setOnShown(e -> {
                log.add("SHOWN " + idOf(e.getAnchor()));
                popover.hide();
            });
            popover.show(anchor);
            assertFalse(popover.isShowing());
            assertNull(popover.getAnchor());
            assertEquals(List.of("SHOWN open", "HIDDEN open PROGRAMMATIC"), log);
        });
    }

    @Test
    public void showFromAShowingListenerOpensAgain() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            other.requestFocus();
            RXPopover popover = recorded(new RXPopover(new VBox(new Slider())));
            popover.show(anchor);
            AtomicInteger reopened = new AtomicInteger();
            popover.showingProperty().addListener((obs, was, now) -> {
                if (!now && reopened.getAndIncrement() == 0) {
                    popover.show(other);
                }
            });
            key(KeyCode.ESCAPE);
            assertTrue(popover.isShowing());
            assertSame(other, popover.getAnchor());
            assertEquals(List.of("SHOWN open", "SHOWN other", "HIDDEN open ESCAPE"), log,
                    "a showing listener runs before onHidden");
            assertSame(other, ownerScene.getFocusOwner(), "the focus is not handed back to the closed anchor");
        });
    }

    @Test
    public void reopenedFromOnHiddenStillClosesWhenTheAnchorLeaves() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = recorded(new RXPopover(new Label("text")));
            popover.show(anchor);
            AtomicInteger reopened = new AtomicInteger();
            popover.setOnHidden(e -> {
                log.add("HIDDEN " + idOf(e.getAnchor()) + " " + e.getReason());
                if (reopened.getAndIncrement() == 0) {
                    popover.show(other);
                }
            });
            press(ownerField);
            assertSame(other, popover.getAnchor());
            ((VBox) ownerScene.getRoot()).getChildren().remove(other);
            assertFalse(popover.isShowing());
            assertEquals(List.of("SHOWN open", "HIDDEN open OUTSIDE", "SHOWN other", "HIDDEN other OWNER_DETACHED"),
                    log);
            popover.show(anchor);
            key(KeyCode.ESCAPE);
            assertEquals("HIDDEN open ESCAPE", log.get(log.size() - 1), "the popover still works afterwards");
        });
    }

    @Test
    public void reopenedOnAnotherAnchorFromOnHiddenIgnoresTheOldAnchor() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = recorded(new RXPopover(new Label("text")));
            popover.show(anchor);
            AtomicInteger reopened = new AtomicInteger();
            popover.setOnHidden(e -> {
                log.add("HIDDEN " + idOf(e.getAnchor()) + " " + e.getReason());
                if (reopened.getAndIncrement() == 0) {
                    popover.show(other);
                }
            });
            popover.hide();
            anchor.setVisible(false);
            assertTrue(popover.isShowing());
            assertSame(other, popover.getAnchor());
            assertEquals(List.of("SHOWN open", "HIDDEN open PROGRAMMATIC", "SHOWN other"), log);
        });
    }

    @Test
    public void closedAgainRightAfterReopeningFromOnHiddenIsClosed() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = recorded(new RXPopover(new Label("text")));
            popover.show(anchor);
            AtomicInteger reopened = new AtomicInteger();
            popover.setOnHidden(e -> {
                log.add("HIDDEN " + idOf(e.getAnchor()) + " " + e.getReason());
                if (reopened.getAndIncrement() == 0) {
                    popover.show(other);
                    popover.hide();
                }
            });
            popover.hide();
            assertFalse(popover.isShowing());
            assertEquals(List.of("SHOWN open", "HIDDEN open PROGRAMMATIC", "SHOWN other", "HIDDEN other PROGRAMMATIC"),
                    log);
            popover.show(anchor);
            assertTrue(popover.isShowing());
            key(KeyCode.ESCAPE);
            assertFalse(popover.isShowing(), "the popover still works afterwards");
        });
    }

    @Test
    public void onHiddenThatOpensElsewhereDuringASwitchWins() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = recorded(new RXPopover(new Label("text")));
            popover.show(anchor);
            AtomicInteger reopened = new AtomicInteger();
            popover.setOnHidden(e -> {
                log.add("HIDDEN " + idOf(e.getAnchor()) + " " + e.getReason());
                if (reopened.getAndIncrement() == 0) {
                    popover.show(ownerField);
                }
            });
            popover.show(other);
            assertSame(ownerField, popover.getAnchor());
            assertEquals(List.of("SHOWN open", "HIDDEN open PROGRAMMATIC", "SHOWN ownerField"), log);
        });
    }

    // ==================== Content ====================

    @Test
    public void contentCanBeReplacedWhileOpen() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            Region small = sized(100, 40);
            Region wide = sized(300, 40);
            RXPopover popover = new RXPopover(small);
            popover.show(anchor);
            Region card = cardOf(small);
            settle(card);
            double before = card.getWidth();
            popover.setContent(wide);
            settle(card);
            assertSame(wide, ((Region) card.getChildrenUnmodifiable().get(0)).getChildrenUnmodifiable().get(0));
            assertNull(small.getParent());
            assertEquals(before + 200, card.getWidth(), 0.5, "the card follows the new content");
        });
    }

    @Test
    public void nullContentShowsAnEmptyCard() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            Label text = new Label("text");
            RXPopover popover = new RXPopover();
            popover.show(anchor);
            assertTrue(popover.isShowing());
            popover.hide();
            popover.setContent(text);
            Region container = (Region) text.getParent();
            popover.show(anchor);
            popover.setContent(null);
            assertTrue(container.getChildrenUnmodifiable().isEmpty());
            assertNull(text.getParent());
            assertTrue(popover.isShowing());
        });
    }

    @Test
    public void contentMovedAwayLeavesAnEmptyCard() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            Label text = new Label("text");
            RXPopover popover = new RXPopover(text);
            popover.show(anchor);
            Region container = (Region) text.getParent();
            ((VBox) ownerScene.getRoot()).getChildren().add(text);
            assertTrue(container.getChildrenUnmodifiable().isEmpty());
            popover.hide();
            popover.show(anchor);
            assertTrue(popover.isShowing());
            assertSame(ownerScene.getRoot(), text.getParent(), "the popover does not take the node back");
            Label replacement = new Label("replacement");
            popover.setContent(replacement);
            assertSame(container, replacement.getParent());
        });
    }

    @Test
    public void focusableContentMovedAwayIsNotFocused() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            TextField field = new TextField();
            RXPopover popover = recorded(new RXPopover(field));
            ((VBox) ownerScene.getRoot()).getChildren().add(field);
            anchor.requestFocus();
            popover.show(anchor);
            assertTrue(popover.isShowing());
            assertSame(anchor, ownerScene.getFocusOwner(), "the focus stays where it was");
            assertEquals(List.of("SHOWN open"), log);
        });
    }

    // ==================== Placement and gap ====================

    @Test
    public void nullPlacementOpensBelowTheAnchor() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            Region target = plainAnchor();
            Label text = new Label("text");
            RXPopover popover = new RXPopover(text);
            popover.setPlacement(null);
            popover.show(target);
            settle(cardOf(text));
            assertNull(popover.getPlacement());
            Bounds card = screenBounds(cardOf(text));
            Bounds owner = screenBounds(target);
            assertEquals(owner.getMaxY() + 4, screenBounds(arrowOf(text)).getMinY(), 0.5);
            assertEquals(owner.getMinX(), card.getMinX(), 0.5);
        });
    }

    @Test
    public void gapIsTheDistanceOnTheSideThePopoverOpens() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            Label text = new Label("text");
            RXPopover popover = new RXPopover(text);
            popover.setGap(10);
            Region target = plainAnchor();
            popover.show(target);
            Region card = cardOf(text);
            settle(card);
            Bounds owner = screenBounds(target);
            assertEquals(owner.getMaxY() + 10, screenBounds(arrowOf(text)).getMinY(), 0.5,
                    "below: a vertical gap to the arrow's tip");

            popover.setPlacement(RXPlacement.RIGHT_START);
            settle(card);
            assertEquals(owner.getMaxX() + 10, screenBounds(arrowOf(text)).getMinX(), 0.5,
                    "right: a horizontal gap to the arrow's tip");
            assertEquals(owner.getMinY(), screenBounds(card).getMinY(), 0.5);

            popover.setGap(-5);
            settle(card);
            assertEquals(owner.getMaxX() - 5, screenBounds(arrowOf(text)).getMinX(), 0.5, "a negative gap overlaps");
        });
    }

    @Test
    public void withoutTheArrowTheGapEndsAtTheCard() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            Label text = new Label("text");
            RXPopover popover = new RXPopover(text);
            popover.setGap(10);
            popover.setArrowVisible(false);
            Region target = plainAnchor();
            popover.show(target);
            Region card = cardOf(text);
            settle(card);
            Bounds owner = screenBounds(target);
            assertNull(arrowOf(text), "no arrow node");
            assertEquals(owner.getMaxY() + 10, screenBounds(card).getMinY(), 0.5, "below: a vertical gap");

            popover.setPlacement(RXPlacement.RIGHT_START);
            settle(card);
            assertEquals(owner.getMaxX() + 10, screenBounds(card).getMinX(), 0.5, "right: a horizontal gap");
        });
    }

    // ==================== Arrow ====================

    @Test
    public void theArrowIsShownByDefaultAndPointsAtTheAnchor() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            Region box = sized(200, 60);
            RXPopover popover = new RXPopover(box);
            assertTrue(popover.isArrowVisible());
            Region target = plainAnchor();
            // Narrower than the card, so the arrow has a point on the card to aim at.
            target.setMaxWidth(Region.USE_PREF_SIZE);
            settle(target);
            popover.show(target);
            Region card = cardOf(box);
            settle(card);
            Bounds owner = screenBounds(target);
            Bounds arrow = screenBounds(arrowOf(box));
            assertEquals((owner.getMinX() + owner.getMaxX()) / 2, (arrow.getMinX() + arrow.getMaxX()) / 2, 0.5,
                    "the arrow points at the middle of the anchor");
            assertEquals(owner.getMaxY() + 4, arrow.getMinY(), 0.5, "the gap ends at the arrow's tip");
            assertEquals(arrow.getMaxY(), screenBounds(card).getMinY() + 1, 0.5,
                    "the arrow's base covers the card's outline");
        });
    }

    @Test
    public void anArrowResizedByCssWhileOpenIsLaidOutAgain() throws Exception {
        String sheet = stylesheet(".big-arrow > .rx-popup > .arrow { -fx-pref-width: 24px; -fx-pref-height: 12px; }");
        runOnFx(() -> {
            showOwner();
            ownerScene.getStylesheets().add(sheet);
            Region box = sized(200, 60);
            RXPopover popover = new RXPopover(box);
            Region target = plainAnchor();
            popover.show(target);
            Region card = cardOf(box);
            settle(card);

            popover.getStyleClass().add("big-arrow");
            settle(card);
            Bounds owner = screenBounds(target);
            Bounds arrow = screenBounds(arrowOf(box));
            assertEquals(24, arrow.getWidth(), 0.5, "the arrow takes its new width");
            assertEquals(12, arrow.getHeight(), 0.5, "the arrow takes its new depth");
            assertEquals(owner.getMaxY() + 4, arrow.getMinY(), 0.5, "the gap still ends at the arrow's tip");
            assertEquals(arrow.getMaxY(), screenBounds(card).getMinY() + 1, 0.5, "the card moved away by the new depth");
        });
    }

    @Test
    public void turningTheArrowOffWhileOpenMovesTheCardToTheGap() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            Label text = new Label("text");
            RXPopover popover = new RXPopover(text);
            Region target = plainAnchor();
            popover.show(target);
            Region card = cardOf(text);
            settle(card);
            Bounds owner = screenBounds(target);
            assertTrue(screenBounds(card).getMinY() > owner.getMaxY() + 4.5, "precondition: the arrow is between");

            popover.setArrowVisible(false);
            settle(card);
            assertNull(arrowOf(text));
            assertEquals(owner.getMaxY() + 4, screenBounds(card).getMinY(), 0.5);
            assertTrue(popover.isShowing());

            popover.setArrowVisible(true);
            settle(card);
            assertEquals(owner.getMaxY() + 4, screenBounds(arrowOf(text)).getMinY(), 0.5);
        });
    }

    // ==================== Screen point ====================

    @Test
    public void showAtPointsTheArrowAtThePoint() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            Region box = sized(200, 60);
            RXPopover popover = recorded(new RXPopover(box));
            popover.setPlacement(RXPlacement.BOTTOM);
            Point2D point = screenPoint(300, 300);
            popover.showAt(anchor, point.getX(), point.getY());
            settle(cardOf(box));
            assertTrue(popover.isShowing());
            assertSame(anchor, popover.getAnchor(), "the owner stands in for the anchor");
            assertArrowAt(box, point);
            assertEquals(List.of("SHOWN open"), log);
        });
    }

    @Test
    public void showAtOnTheSameOwnerMovesTheOpenPopover() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            Region box = sized(200, 60);
            RXPopover popover = recorded(new RXPopover(box));
            popover.setPlacement(RXPlacement.BOTTOM);
            Region target = plainAnchor();
            popover.installHover(target);
            Point2D first = screenPoint(300, 300);
            popover.showAt(target, first.getX(), first.getY());
            Point2D moved = screenPoint(360, 320);
            popover.showAt(target, moved.getX(), moved.getY());
            settle(cardOf(box));
            assertArrowAt(box, moved);

            enter(target);
            settle(cardOf(box));
            assertArrowAt(box, moved);

            popover.show(target);
            settle(cardOf(box));
            Bounds owner = screenBounds(target);
            Bounds arrow = screenBounds(arrowOf(box));
            assertEquals(owner.getMaxY() + 4, arrow.getMinY(), 0.5, "show(Node) points at the anchor again");
            assertEquals(List.of("SHOWN target"), log);
        });
    }

    @Test
    public void showAtFollowsTheOwnerWhenItMoves() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            Region box = sized(200, 60);
            RXPopover popover = new RXPopover(box);
            popover.setPlacement(RXPlacement.BOTTOM);
            Region target = plainAnchor();
            Point2D point = screenPoint(300, 300);
            popover.showAt(target, point.getX(), point.getY());
            target.setTranslateX(30);
            target.setTranslateY(10);
            settle(cardOf(box));
            assertArrowAt(box, point.add(30, 10));
        });
    }

    @Test
    public void showAtOnAnotherOwnerClosesThenOpensAndEscapeReturnsTheFocus() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = recorded(new RXPopover(new VBox(new Button("inside"))));
            popover.showAt(null, 0, 0);
            other.setDisable(true);
            popover.showAt(other, 0, 0);
            assertTrue(log.isEmpty(), "no event: " + log);
            other.setDisable(false);

            popover.show(anchor);
            Point2D point = screenPoint(300, 300);
            popover.showAt(other, point.getX(), point.getY());
            assertSame(other, popover.getAnchor());
            key(KeyCode.ESCAPE);
            assertEquals(List.of("SHOWN open", "HIDDEN open PROGRAMMATIC", "SHOWN other", "HIDDEN other ESCAPE"), log);
            assertSame(other, ownerScene.getFocusOwner(), "the focus returns to the owner");
        });
    }

    @Test
    public void showAtAPointTheOwnerCannotMapLeavesThePopoverOpen() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            Region box = sized(200, 60);
            RXPopover popover = recorded(new RXPopover(box));
            popover.setAutoHide(false);
            Region target = plainAnchor();
            Point2D point = screenPoint(300, 300);
            popover.showAt(target, point.getX(), point.getY());
            target.setScaleX(0.0);
            popover.showAt(target, point.getX() + 20, point.getY());
            assertTrue(popover.isShowing());
            assertTrue(cardOf(box).getScene().getWindow().isShowing());
            assertEquals(List.of("SHOWN target"), log);
        });
    }

    // ==================== Memory ====================

    @Test
    public void aClosedPopoverLeavesNothingOnTheAnchorOrItsWindow() throws InterruptedException {
        AtomicReference<WeakReference<RXPopover>> ref = new AtomicReference<>();
        runOnFx(() -> {
            showOwner();
            RXPopover popover = new RXPopover(new VBox(new Slider(), new TextField()));
            popover.show(anchor);
            popover.hide();
            ownerField.requestFocus();
            key(KeyCode.A);
            assertEquals("a", ownerField.getText(), "the key filter left the anchor's scene");
            ref.set(new WeakReference<>(popover));
        });
        assertTrue(collected(ref.get()), "nothing on the anchor side keeps a closed popover alive");
    }

    // ==================== Close reasons ====================

    @Test
    public void escapeClosesAndIsConsumed() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            AtomicInteger leaked = countEscapes(ownerScene);
            RXPopover popover = recorded(new RXPopover(new Label("text")));
            popover.show(anchor);
            key(KeyCode.ESCAPE);
            assertFalse(popover.isShowing());
            assertEquals("HIDDEN open ESCAPE", log.get(log.size() - 1));
            assertEquals(0, leaked.get(), "the Escape that closed the popover reaches nothing behind it");
        });
    }

    @Test
    public void escapeUsedByTheContentDoesNotClose() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            Button keeper = new Button("keeps Escape");
            keeper.addEventHandler(KeyEvent.KEY_PRESSED, e -> {
                if (e.getCode() == KeyCode.ESCAPE) {
                    e.consume();
                }
            });
            RXPopover popover = recorded(new RXPopover(new VBox(keeper)));
            popover.show(anchor);
            keeper.requestFocus();
            key(KeyCode.ESCAPE);
            assertTrue(popover.isShowing());
            assertEquals(List.of("SHOWN open"), log);
        });
    }

    @Test
    public void pressOutsideClosesAndStillReachesTheTarget() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            AtomicInteger presses = new AtomicInteger();
            other.addEventHandler(MouseEvent.MOUSE_PRESSED, e -> presses.incrementAndGet());
            RXPopover popover = recorded(new RXPopover(new Label("text")));
            popover.show(anchor);
            press(other);
            assertFalse(popover.isShowing());
            assertEquals("HIDDEN open OUTSIDE", log.get(log.size() - 1));
            assertEquals(1, presses.get(), "the closing press is not swallowed");
        });
    }

    @Test
    public void pressOnTheAnchorDoesNotClose() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = recorded(new RXPopover(new Label("text")));
            popover.show(anchor);
            press(anchor);
            assertTrue(popover.isShowing());
        });
    }

    @Test
    public void anchorLeavingTheSceneClosesAsOwnerDetached() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = recorded(new RXPopover(new Label("text")));
            popover.show(anchor);
            ((VBox) anchor.getParent()).getChildren().remove(anchor);
            assertFalse(popover.isShowing());
            assertEquals("HIDDEN open OWNER_DETACHED", log.get(log.size() - 1));
        });
    }

    @Test
    public void hiddenAnchorOrAncestorClosesAsOwnerDetached() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = recorded(new RXPopover(new Label("text")));
            popover.show(anchor);
            anchor.setVisible(false);
            assertFalse(popover.isShowing());
            assertEquals("HIDDEN open OWNER_DETACHED", log.get(log.size() - 1));

            anchor.setVisible(true);
            popover.show(anchor);
            anchor.getParent().setVisible(false);
            assertFalse(popover.isShowing());
            assertEquals("HIDDEN open OWNER_DETACHED", log.get(log.size() - 1));
        });
    }

    @Test
    public void closingTheAnchorWindowClosesAsOwnerDetached() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = recorded(new RXPopover(new Label("text")));
            popover.show(anchor);
            stage.hide();
            assertFalse(popover.isShowing());
            assertEquals("HIDDEN open OWNER_DETACHED", log.get(log.size() - 1));
        });
    }

    @Test
    public void disablingTheAnchorClosesAsProgrammatic() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = recorded(new RXPopover(new Label("text")));
            popover.show(anchor);
            anchor.getParent().setDisable(true);
            assertFalse(popover.isShowing());
            assertEquals("HIDDEN open PROGRAMMATIC", log.get(log.size() - 1));
        });
    }

    // ==================== Focus and keys ====================

    @Test
    public void focusGoesToTheFirstFocusableNodeOnEveryOpen() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            Button disabled = new Button("disabled");
            disabled.setDisable(true);
            TextField invisible = new TextField();
            invisible.setVisible(false);
            Slider slider = new Slider();
            TextField field = new TextField();
            RXPopover popover = new RXPopover(new VBox(new Label("title"), disabled, invisible, slider, field));
            popover.show(anchor);
            assertSame(slider, popupFocusOwner(slider));
            field.requestFocus();
            popover.hide();
            popover.show(anchor);
            assertSame(slider, popupFocusOwner(slider), "every open starts at the first node");
        });
    }

    @Test
    public void focusRequestedInOnShownWins() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            Slider slider = new Slider();
            TextField field = new TextField();
            RXPopover popover = new RXPopover(new VBox(slider, field));
            popover.setOnShown(e -> field.requestFocus());
            popover.show(anchor);
            assertSame(field, popupFocusOwner(field));
        });
    }

    @Test
    public void keysTheContentDoesNotUseStayOutOfTheAnchorWindow() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            anchor.requestFocus();
            Slider slider = new Slider();
            RXPopover popover = new RXPopover(new VBox(slider, new TextField()));
            popover.show(anchor);
            key(KeyCode.ENTER);
            key(KeyCode.SPACE);
            key(KeyCode.UP);
            key(KeyCode.A);
            assertTrue(popover.isShowing());
            assertTrue(log.isEmpty(), "nothing fired in the anchor window: " + log);
            assertSame(anchor, ownerScene.getFocusOwner());
        });
    }

    @Test
    public void lettersDoNotLandInTheAnchorWindowTextField() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            ownerField.requestFocus();
            RXPopover popover = new RXPopover(new VBox(new Slider()));
            popover.show(anchor);
            key(KeyCode.A);
            key(KeyCode.SPACE);
            assertEquals("", ownerField.getText());
        });
    }

    @Test
    public void tabCyclesInsideTheContent() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            anchor.requestFocus();
            Slider slider = new Slider();
            TextField field = new TextField();
            Button button = new Button("apply");
            RXPopover popover = new RXPopover(new VBox(slider, field, button));
            popover.show(anchor);
            key(KeyCode.TAB);
            assertSame(field, popupFocusOwner(slider));
            key(KeyCode.TAB);
            key(KeyCode.TAB);
            assertSame(slider, popupFocusOwner(slider), "Tab wraps around inside the popover");
            assertSame(anchor, ownerScene.getFocusOwner());
        });
    }

    @Test
    public void registeredShortcutsStillRunAndOthersAreStopped() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            ownerField.setText("hello");
            ownerField.requestFocus();
            ownerField.deselect();
            RXPopover popover = new RXPopover(new VBox(new Slider()));
            popover.show(anchor);
            ownerScene.getAccelerators().put(new KeyCodeCombination(KeyCode.F5), () -> log.add("refresh"));
            ownerScene.getAccelerators().put(new KeyCodeCombination(KeyCode.Q), () -> log.add("plain key"));
            shortcut(KeyCode.S);
            shortcut(KeyCode.A);
            key(KeyCode.F5);
            key(KeyCode.Q);
            assertEquals(List.of("save", "refresh"), log);
            assertEquals("", ownerField.getSelectedText(), "select-all did not reach the anchor window's field");
        });
    }

    @Test
    public void aShortcutThatMovesTheFocusClosesAsOutside() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            ownerScene.getAccelerators().put(new KeyCodeCombination(KeyCode.F, KeyCombination.SHORTCUT_DOWN),
                    () -> ownerField.requestFocus());
            anchor.requestFocus();
            RXPopover popover = recorded(new RXPopover(new VBox(new Button("in popover"))));
            popover.show(anchor);
            shortcut(KeyCode.F);
            assertFalse(popover.isShowing());
            assertEquals("HIDDEN open OUTSIDE", log.get(log.size() - 1));
            assertSame(ownerField, ownerScene.getFocusOwner(), "the focus stays where the shortcut put it");
            key(KeyCode.A);
            assertEquals("a", ownerField.getText());
        });
    }

    @Test
    public void focusMovingIntoTheAnchorKeepsItOpen() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            Button inside = new Button("inside");
            HBox group = new HBox(inside);
            ((VBox) ownerScene.getRoot()).getChildren().add(group);
            settle(group);
            other.requestFocus();
            RXPopover popover = new RXPopover(new VBox(new Slider()));
            popover.show(anchor);
            anchor.requestFocus();
            assertTrue(popover.isShowing(), "the anchor taking the focus after a press-time open");
            popover.hide();

            other.requestFocus();
            popover.show(group);
            inside.requestFocus();
            assertTrue(popover.isShowing(), "a node inside the anchor taking the focus");
        });
    }

    @Test
    public void javaFXSettingTheInitialFocusKeepsItOpen() throws InterruptedException {
        AtomicReference<RXPopover> popover = new AtomicReference<>();
        Button first = new Button("first");
        runOnFx(() -> {
            createOwner();
            ((VBox) ownerScene.getRoot()).getChildren().add(0, first);
            stage.show();
            settle(anchor);
            assertNull(ownerScene.getFocusOwner(), "precondition: no focus owner before the first pulse");
            popover.set(new RXPopover(new VBox(new Slider())));
            popover.get().show(anchor);
        });
        Thread.sleep(150);
        runOnFx(() -> {
            assertSame(first, ownerScene.getFocusOwner(), "precondition: JavaFX gave the window its initial focus");
            assertTrue(popover.get().isShowing());
            popover.get().hide();
        });
    }

    @Test
    public void escapeAndHideReturnTheFocusButAnOutsidePressDoesNot() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = new RXPopover(new VBox(new Slider()));
            other.requestFocus();
            popover.show(anchor);
            key(KeyCode.ESCAPE);
            assertSame(anchor, ownerScene.getFocusOwner(), "Escape returns the focus to the anchor");

            other.requestFocus();
            popover.show(anchor);
            popover.hide();
            assertSame(anchor, ownerScene.getFocusOwner(), "hide() returns the focus to the anchor");

            other.requestFocus();
            popover.show(anchor);
            press(ownerField);
            assertFalse(popover.isShowing());
            assertSame(ownerField, ownerScene.getFocusOwner(), "the focus stays where the press put it");
        });
    }

    @Test
    public void showingOnAnotherAnchorDoesNotReturnTheFocusToThePreviousOne() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = new RXPopover(new VBox(new Slider()));
            other.requestFocus();
            popover.show(anchor);
            popover.show(other);
            assertSame(other, ownerScene.getFocusOwner());
        });
    }

    @Test
    public void textOnlyContentLeavesTheKeysToTheAnchorWindow() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            ownerField.requestFocus();
            Label text = new Label("text");
            RXPopover popover = recorded(new RXPopover(text));
            popover.show(anchor);
            assertNull(text.getScene().getFocusOwner());
            key(KeyCode.A);
            assertEquals("a", ownerField.getText());
            key(KeyCode.ESCAPE);
            assertEquals("HIDDEN open ESCAPE", log.get(log.size() - 1));
            assertSame(ownerField, ownerScene.getFocusOwner(), "a popover that never held the focus returns none");
        });
    }

    @Test
    public void escapeInAFormattedFieldRevertsFirstThenCloses() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            TextField field = new TextField();
            field.setTextFormatter(new TextFormatter<>(new DefaultStringConverter(), "abc"));
            RXPopover popover = recorded(new RXPopover(new VBox(field)));
            popover.show(anchor);
            assertSame(field, popupFocusOwner(field));
            key(KeyCode.X);
            assertFalse("abc".equals(field.getText()), "precondition: an edit to revert");
            key(KeyCode.ESCAPE);
            assertEquals("abc", field.getText());
            assertTrue(popover.isShowing(), "the first Escape only reverts the edit");
            key(KeyCode.ESCAPE);
            assertFalse(popover.isShowing());
            assertEquals("HIDDEN open ESCAPE", log.get(log.size() - 1));
        });
    }

    @Test
    public void escapeClosesAnEmptyFormattedFieldWhoseConverterShowsNullAsNull() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            TextField field = new TextField();
            field.setTextFormatter(new TextFormatter<>(new StringConverter<String>() {
                @Override
                public String toString(String value) {
                    return value;
                }

                @Override
                public String fromString(String text) {
                    return text == null || text.isEmpty() ? null : text;
                }
            }, null));
            RXPopover popover = recorded(new RXPopover(new VBox(field)));
            popover.show(anchor);
            assertSame(field, popupFocusOwner(field));
            key(KeyCode.ESCAPE);
            assertFalse(popover.isShowing(), "an empty field has nothing to revert");
            assertEquals("HIDDEN open ESCAPE", log.get(log.size() - 1));
        });
    }

    @Test
    public void theFocusSurvivesTheNextPulses() throws InterruptedException {
        AtomicReference<RXPopover> first = new AtomicReference<>();
        AtomicReference<RXPopover> chosen = new AtomicReference<>();
        Slider slider = new Slider();
        Slider second = new Slider();
        TextField field = new TextField();
        runOnFx(() -> {
            showOwner();
            first.set(new RXPopover(new VBox(slider)));
            first.get().show(anchor);
        });
        Thread.sleep(150);
        runOnFx(() -> {
            assertSame(slider, popupFocusOwner(slider), "JavaFX's own initial focus does not move it");
            first.get().hide();
            chosen.set(new RXPopover(new VBox(second, field)));
            chosen.get().setOnShown(e -> field.requestFocus());
            chosen.get().show(anchor);
        });
        Thread.sleep(150);
        runOnFx(() -> {
            assertSame(field, popupFocusOwner(field), "the node chosen in onShown keeps the focus");
            chosen.get().hide();
        });
    }

    // ==================== Hover ====================

    @Test
    public void hoverOpensAfterTheOpenDelayAndClosesAfterTheCloseDelay() throws InterruptedException {
        AtomicReference<RXPopover> popover = new AtomicReference<>();
        runOnFx(() -> {
            showOwner();
            popover.set(hovering(new RXPopover(new Label("text")), 100, 100));
            enter(anchor);
            assertFalse(popover.get().isShowing(), "not before the open delay");
        });
        Thread.sleep(300);
        runOnFx(() -> {
            assertTrue(popover.get().isShowing());
            exit(anchor);
            assertTrue(popover.get().isShowing(), "not before the close delay");
        });
        Thread.sleep(300);
        runOnFx(() -> {
            assertFalse(popover.get().isShowing());
            assertEquals(List.of("SHOWN open", "HIDDEN open PROGRAMMATIC"), log);
        });
    }

    @Test
    public void leavingBeforeTheOpenDelayOpensNothing() throws InterruptedException {
        AtomicReference<RXPopover> popover = new AtomicReference<>();
        runOnFx(() -> {
            showOwner();
            popover.set(hovering(new RXPopover(new Label("text")), 100, 0));
            enter(anchor);
            exit(anchor);
        });
        Thread.sleep(300);
        runOnFx(() -> {
            assertFalse(popover.get().isShowing());
            assertTrue(log.isEmpty(), "no event: " + log);
        });
    }

    @Test
    public void anAnchorDisabledDuringTheOpenDelayOpensNothing() throws InterruptedException {
        AtomicReference<RXPopover> popover = new AtomicReference<>();
        runOnFx(() -> {
            showOwner();
            popover.set(hovering(new RXPopover(new Label("text")), 100, 0));
            enter(anchor);
            anchor.setDisable(true);
        });
        Thread.sleep(300);
        runOnFx(() -> assertFalse(popover.get().isShowing()));
    }

    @Test
    public void thePointerOnThePopupWindowKeepsItOpen() throws InterruptedException {
        AtomicReference<RXPopover> popover = new AtomicReference<>();
        Label text = new Label("text");
        runOnFx(() -> {
            showOwner();
            popover.set(hovering(new RXPopover(text), 0, 100));
            enter(anchor);
            // Onto the shadow over the anchor: the anchor's window reports the exit first.
            exit(anchor);
            enterPopup(text);
        });
        Thread.sleep(300);
        runOnFx(() -> {
            assertTrue(popover.get().isShowing(), "on the popup window");
            exitPopup(text);
            enter(anchor);
        });
        Thread.sleep(300);
        runOnFx(() -> {
            assertTrue(popover.get().isShowing(), "back on the anchor");
            exit(anchor);
        });
        Thread.sleep(300);
        runOnFx(() -> assertFalse(popover.get().isShowing(), "off both"));
    }

    @Test
    public void escapeClosesAHoverOpening() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            ownerField.requestFocus();
            AtomicInteger leaked = countEscapes(ownerScene);
            RXPopover popover = hovering(new RXPopover(new VBox(new Button("in popover"))), 0, 0);
            enter(anchor);
            assertTrue(popover.isShowing());
            key(KeyCode.ESCAPE);
            assertFalse(popover.isShowing());
            assertEquals("HIDDEN open ESCAPE", log.get(log.size() - 1));
            assertEquals(0, leaked.get(), "the Escape that closed the popover reaches nothing behind it");
            assertSame(ownerField, ownerScene.getFocusOwner(), "the focus stays in the anchor's window");
        });
    }

    @Test
    public void aHoverOpeningLeavesEnterAndTabToTheAnchorWindow() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            ownerField.requestFocus();
            RXPopover popover = hovering(new RXPopover(formWithDefaultButton()), 0, 0);
            TextField field = (TextField) ((VBox) popover.getContent()).getChildren().get(0);
            enter(anchor);
            assertTrue(popover.isShowing());
            key(KeyCode.ENTER);
            key(KeyCode.TAB);
            key(KeyCode.X);
            assertEquals(List.of("SHOWN open", "default"), log, "Enter fired the anchor window's default button only");
            assertTrue(ownerScene.getFocusOwner() != ownerField, "Tab moved the focus in the anchor's window");
            assertTrue(popupFocusOwner(field) != field);
            assertEquals("", field.getText());
            key(KeyCode.ESCAPE);
            assertFalse(popover.isShowing(), "Escape still closes an opening on hover");
        });
    }

    @Test
    public void aHoverOpeningLeavesTheKeysAndTheFocusToTheAnchorWindow() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            ownerField.requestFocus();
            Button button = new Button("in popover");
            button.setOnAction(e -> log.add("popover button"));
            TextField field = new TextField();
            RXPopover popover = hovering(new RXPopover(new VBox(button, field)), 0, 0);
            enter(anchor);
            assertTrue(popover.isShowing());
            key(KeyCode.A);
            key(KeyCode.SPACE);
            key(KeyCode.ENTER);
            assertEquals("a ", ownerField.getText());
            assertEquals("", field.getText());
            assertEquals(List.of("SHOWN open", "default"), log, "Enter reached the anchor's window, not the popover");
            exit(anchor);
            assertFalse(popover.isShowing());
            assertSame(ownerField, ownerScene.getFocusOwner(), "closing does not move the focus");
        });
    }

    @Test
    public void javaFXDoesNotHandTheFocusToAHoverOpeningLater() throws InterruptedException {
        AtomicReference<RXPopover> popover = new AtomicReference<>();
        Button button = new Button("in popover");
        runOnFx(() -> {
            showOwner();
            ownerField.requestFocus();
            popover.set(hovering(new RXPopover(new VBox(button)), 0, 0));
            enter(anchor);
        });
        Thread.sleep(150);
        runOnFx(() -> {
            assertFalse(popupFocusOwner(button) == button, "the scene's initial focus did not land on the content");
            exit(anchor);
            // A regular opening leaves the focus on the button for the next one.
            popover.get().show(anchor);
            assertSame(button, popupFocusOwner(button));
            popover.get().hide();
            ownerField.requestFocus();
            enter(anchor);
        });
        Thread.sleep(150);
        runOnFx(() -> {
            assertFalse(popupFocusOwner(button) == button, "a hover opening does not reuse the last focus");
            key(KeyCode.A);
            assertEquals("a", ownerField.getText());
        });
    }

    @Test
    public void aPressInsideTurnsAHoverOpeningIntoARegularOne() throws InterruptedException {
        AtomicReference<RXPopover> popover = new AtomicReference<>();
        TextField field = new TextField();
        runOnFx(() -> {
            showOwner();
            ownerField.requestFocus();
            popover.set(hovering(new RXPopover(new VBox(field)), 0, 50));
            enter(anchor);
            enterPopup(field);
            exit(anchor);
            press(field);
            exitPopup(field);
        });
        Thread.sleep(200);
        runOnFx(() -> {
            assertTrue(popover.get().isShowing(), "the pointer leaving no longer closes it");
            key(KeyCode.A);
            assertEquals("a", field.getText(), "the pressed field took the focus");
            assertEquals("", ownerField.getText());
            press(other);
            assertEquals("HIDDEN open OUTSIDE", log.get(log.size() - 1));
        });
    }

    @Test
    public void aComboBoxInsideAHoverOpeningCanBeUsed() throws InterruptedException {
        AtomicReference<RXPopover> popover = new AtomicReference<>();
        ComboBox<String> combo = new ComboBox<>(FXCollections.observableArrayList("one", "two"));
        runOnFx(() -> {
            showOwner();
            popover.set(hovering(new RXPopover(new VBox(combo)), 0, 50));
            enter(anchor);
            enterPopup(combo);
            exit(anchor);
            press(combo);
            combo.show();
            // Into the drop-down list, a window of its own.
            exitPopup(combo);
        });
        Thread.sleep(200);
        runOnFx(() -> {
            assertTrue(popover.get().isShowing());
            assertTrue(combo.isShowing());
            combo.hide();
        });
    }

    @Test
    public void showOnTheAnchorTurnsAHoverOpeningIntoARegularOne() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            ownerField.requestFocus();
            Slider slider = new Slider();
            RXPopover popover = hovering(new RXPopover(new VBox(slider)), 0, 0);
            enter(anchor);
            popover.show(anchor);
            assertSame(slider, popupFocusOwner(slider), "the focus moves into the content as on any opening");
            exit(anchor);
            assertTrue(popover.isShowing(), "the pointer leaving no longer closes it");
            key(KeyCode.A);
            assertEquals("", ownerField.getText(), "the popover takes the keys");
            assertEquals(List.of("SHOWN open"), log);
        });
    }

    @Test
    public void toggleClosesAHoverOpening() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = hovering(new RXPopover(new Label("text")), 0, 0);
            enter(anchor);
            popover.toggle(anchor);
            assertFalse(popover.isShowing());
            assertEquals(List.of("SHOWN open", "HIDDEN open PROGRAMMATIC"), log);
        });
    }

    @Test
    public void aRegularOpeningIgnoresThePointer() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = hovering(new RXPopover(new Label("text")), 0, 0);
            popover.show(anchor);
            enter(anchor);
            exit(anchor);
            assertTrue(popover.isShowing());
            assertEquals(List.of("SHOWN open"), log);
        });
    }

    @Test
    public void movingToAnotherAnchorMovesThePopoverAtOnce() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            // The close delay bridges the move; an open delay that never ends shows
            // that the second anchor does not wait for one.
            RXPopover popover = hovering(new RXPopover(new Label("text")), 0, 10_000);
            popover.installHover(other);
            enter(anchor);
            popover.setHoverOpenDelay(Duration.INDEFINITE);
            exit(anchor);
            enter(other);
            assertTrue(popover.isShowing());
            assertSame(other, popover.getAnchor());
            assertEquals(List.of("SHOWN open", "HIDDEN open PROGRAMMATIC", "SHOWN other"), log);
        });
    }

    @Test
    public void movingToAnotherAnchorShowsTheCardThereWithoutFadingIn() throws Exception {
        String sheet = stylesheet(".rx-popup { -rx-animated: true; }");
        runOnFx(() -> {
            showOwner();
            ownerScene.getStylesheets().add(sheet);
            Label text = new Label("text");
            RXPopover popover = new RXPopover(text);
            popover.show(anchor);
            Window window = text.getScene().getWindow();
            assertEquals(0.0, window.getOpacity(), 1e-9, "a regular opening fades in");
            popover.show(other);
            assertSame(window, text.getScene().getWindow());
            assertEquals(1.0, window.getOpacity(), 1e-9);
        });
    }

    @Test
    public void movingToAnotherAnchorFromAnAnimationLeavesTheCardOpaque() throws Exception {
        String sheet = stylesheet(".rx-popup { -rx-animated: true; -rx-animation-duration: 800ms; }");
        AtomicReference<Window> windowRef = new AtomicReference<>();
        CountDownLatch moved = new CountDownLatch(1);
        runOnFx(() -> {
            showOwner();
            ownerScene.getStylesheets().add(sheet);
            Label text = new Label("text");
            RXPopover popover = new RXPopover(text);
            // Started before the fade, so in the frame it moves the popover, the
            // stopped fade still gets its pulse afterwards.
            Timeline move = new Timeline(new KeyFrame(Duration.millis(140), event -> {
                popover.show(other);
                moved.countDown();
            }));
            move.play();
            popover.show(anchor);
            windowRef.set(text.getScene().getWindow());
        });
        assertTrue(moved.await(5, TimeUnit.SECONDS));
        Thread.sleep(300);
        runOnFx(() -> assertEquals(1.0, windowRef.get().getOpacity(), 1e-9));
    }

    @Test
    public void touchDoesNotOpen() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = hovering(new RXPopover(new Label("text")), 0, 0);
            Event.fireEvent(anchor, pointer(MouseEvent.MOUSE_ENTERED_TARGET, true));
            assertFalse(popover.isShowing());
        });
    }

    @Test
    public void installingAnotherPopoverOnAnAnchorReplacesTheFirst() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover first = hovering(new RXPopover(new Label("first")), 0, 0);
            RXPopover second = new RXPopover(new Label("second"));
            second.setHoverOpenDelay(Duration.ZERO);
            second.installHover(anchor);
            enter(anchor);
            assertFalse(first.isShowing());
            assertTrue(second.isShowing());
        });
    }

    @Test
    public void uninstallHoverClosesAHoverOpeningThere() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = hovering(new RXPopover(new Label("text")), 0, 0);
            enter(anchor);
            popover.uninstallHover(anchor);
            assertFalse(popover.isShowing());
            assertEquals("HIDDEN open PROGRAMMATIC", log.get(log.size() - 1));
        });
    }

    @Test
    public void uninstallHoverLeavesNothingOnTheAnchor() throws InterruptedException {
        AtomicReference<WeakReference<RXPopover>> ref = new AtomicReference<>();
        runOnFx(() -> {
            showOwner();
            List<Object> before = new ArrayList<>(anchor.getProperties().keySet());
            RXPopover popover = hovering(new RXPopover(new VBox(new Button("in popover"))), 0, 0);
            assertEquals(before.size() + 1, anchor.getProperties().size(), "precondition: the install record");
            enter(anchor);
            exit(anchor);
            popover.uninstallHover(anchor);
            assertEquals(before, new ArrayList<>(anchor.getProperties().keySet()));
            enter(anchor);
            assertFalse(popover.isShowing(), "no handler left on the anchor");
            ref.set(new WeakReference<>(popover));
        });
        assertTrue(collected(ref.get()), "nothing on the anchor keeps the popover alive");
    }

    // ==================== Auto hide ====================

    @Test
    public void withoutAutoHideAPressOutsideKeepsItOpenAndStillReachesTheTarget() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            AtomicInteger presses = new AtomicInteger();
            other.addEventHandler(MouseEvent.MOUSE_PRESSED, e -> presses.incrementAndGet());
            RXPopover popover = recorded(new RXPopover(new VBox(new TextField())));
            popover.setAutoHide(false);
            popover.show(anchor);
            press(other);
            assertTrue(popover.isShowing());
            assertEquals(1, presses.get());
            assertEquals(List.of("SHOWN open"), log);
        });
    }

    @Test
    public void afterSteppingBackEveryKeyGoesToTheAnchorWindow() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            cancelButton();
            TextField field = new TextField();
            RXPopover popover = recorded(new RXPopover(new VBox(field)));
            popover.setAutoHide(false);
            popover.show(anchor);
            assertSame(field, popupFocusOwner(field), "precondition: the popover holds the focus");
            press(ownerField);
            key(KeyCode.A);
            assertEquals("a", ownerField.getText());
            assertEquals("", field.getText());
            key(KeyCode.ESCAPE);
            assertTrue(popover.isShowing(), "Escape belongs to the anchor's window now");
            assertEquals(List.of("SHOWN open", "cancel"), log);
            popover.hide();
            assertSame(ownerField, ownerScene.getFocusOwner(), "closing does not pull the focus back");
        });
    }

    @Test
    public void afterSteppingBackEnterAndTabStayInTheAnchorWindow() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = recorded(new RXPopover(formWithDefaultButton()));
            TextField field = (TextField) ((VBox) popover.getContent()).getChildren().get(0);
            popover.setAutoHide(false);
            popover.show(anchor);
            press(ownerField);
            key(KeyCode.ENTER);
            key(KeyCode.TAB);
            key(KeyCode.X);
            assertTrue(popover.isShowing());
            assertEquals(List.of("SHOWN open", "default"), log, "Enter fired the anchor window's default button only");
            assertTrue(ownerScene.getFocusOwner() != ownerField, "Tab moved the focus in the anchor's window");
            assertTrue(popupFocusOwner(field) != field);
            assertEquals("", field.getText());
        });
    }

    @Test
    public void aShowingListenerThatFocusesTheAnchorWindowLeavesItTheKeys() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            TextField field = new TextField();
            RXPopover popover = new RXPopover(new VBox(field));
            popover.setAutoHide(false);
            popover.showingProperty().addListener((obs, was, now) -> {
                if (now) {
                    ownerField.requestFocus();
                }
            });
            anchor.requestFocus();
            popover.show(anchor);
            key(KeyCode.X);
            assertEquals("x", ownerField.getText());
            assertEquals("", field.getText());
            assertTrue(popupFocusOwner(field) != field);
            popover.hide();
            assertSame(ownerField, ownerScene.getFocusOwner(), "closing does not pull the focus back");
        });
    }

    @Test
    public void afterSteppingBackFocusingTheContentInCodeLeavesTheKeysToTheAnchorWindow() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            TextField field = new TextField();
            RXPopover popover = new RXPopover(new VBox(field));
            popover.setAutoHide(false);
            popover.show(anchor);
            press(ownerField);
            field.requestFocus();
            key(KeyCode.X);
            assertEquals("x", ownerField.getText());
            assertEquals("", field.getText());
            popover.hide();
            assertSame(ownerField, ownerScene.getFocusOwner(), "closing does not pull the focus back");
        });
    }

    @Test
    public void aPressInsideTakesTheKeysBack() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            TextField field = new TextField();
            RXPopover popover = recorded(new RXPopover(new VBox(field)));
            popover.setAutoHide(false);
            popover.show(anchor);
            press(ownerField);
            press(field);
            key(KeyCode.B);
            assertEquals("b", field.getText());
            assertEquals("", ownerField.getText());
            key(KeyCode.ESCAPE);
            assertFalse(popover.isShowing());
            assertEquals("HIDDEN open ESCAPE", log.get(log.size() - 1));
        });
    }

    @Test
    public void showOnTheAnchorBringsASteppedBackPopoverBack() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            TextField field = new TextField();
            RXPopover popover = recorded(new RXPopover(new VBox(field)));
            popover.setAutoHide(false);
            popover.show(anchor);
            press(ownerField);
            popover.show(anchor);
            assertSame(field, popupFocusOwner(field));
            key(KeyCode.C);
            assertEquals("c", field.getText());
            assertEquals("", ownerField.getText());
            assertEquals(List.of("SHOWN open"), log);
        });
    }

    @Test
    public void withoutAutoHideAShortcutThatMovesTheFocusStepsBack() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            ownerScene.getAccelerators().put(new KeyCodeCombination(KeyCode.F, KeyCombination.SHORTCUT_DOWN),
                    () -> ownerField.requestFocus());
            anchor.requestFocus();
            RXPopover popover = recorded(new RXPopover(new VBox(new Button("in popover"))));
            popover.setAutoHide(false);
            popover.show(anchor);
            shortcut(KeyCode.F);
            assertTrue(popover.isShowing());
            key(KeyCode.A);
            assertEquals("a", ownerField.getText());
        });
    }

    @Test
    public void withoutHideOnEscapeEscapeNeitherClosesNorLeaks() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            cancelButton();
            RXPopover popover = recorded(new RXPopover(new VBox(new Slider())));
            popover.setHideOnEscape(false);
            popover.show(anchor);
            key(KeyCode.ESCAPE);
            assertTrue(popover.isShowing());
            assertEquals(List.of("SHOWN open"), log, "no cancel button fired behind the popover");
            press(other);
            assertEquals("HIDDEN open OUTSIDE", log.get(log.size() - 1), "a press outside still closes it");
        });
    }

    @Test
    public void withoutAutoHideTheHoverStillClosesWhenThePointerLeaves() throws InterruptedException {
        runOnFx(() -> {
            showOwner();
            RXPopover popover = hovering(new RXPopover(new Label("text")), 0, 0);
            popover.setAutoHide(false);
            enter(anchor);
            exit(anchor);
            assertFalse(popover.isShowing());
            assertEquals(List.of("SHOWN open", "HIDDEN open PROGRAMMATIC"), log);
        });
    }

    // ==================== CSS ====================

    @Test
    public void cardIsDrawnByThePopoverWithoutUnresolvedTokens() throws Exception {
        AtomicReference<String> card = new AtomicReference<>();
        List<String> messages = captureCssMessages(() -> {
            showOwner();
            Label text = new Label("text");
            RXPopover popover = new RXPopover(text);
            popover.show(anchor);
            card.set(describeCard(text));
            popover.hide();
        });
        assertEquals("card 2 fills, shadow / container no background, padding 12", card.get());
        assertTrue(unresolved(messages).isEmpty(), "unresolved: " + unresolved(messages));
    }

    @Test
    public void atlantaFXCardResolvesItsTokens() throws Exception {
        AtomicReference<String> card = new AtomicReference<>();
        AtomicReference<Color> fill = new AtomicReference<>();
        List<String> messages;
        try {
            messages = captureCssMessages(() -> {
                Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
                createOwner();
                RXAtlantaFXThemeBridge.install(ownerScene);
                stage.show();
                ownerScene.getRoot().applyCss();
                ownerScene.getRoot().layout();
                Label text = new Label("text");
                RXPopover popover = new RXPopover(text);
                popover.show(anchor);
                card.set(describeCard(text));
                fill.set((Color) cardOf(text).getBackground().getFills().get(1).getFill());
                popover.hide();
            });
        } finally {
            runOnFx(() -> Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA));
        }
        assertEquals("card 2 fills, shadow / container no background, padding 12", card.get());
        assertEquals(Color.web("#ffffff"), fill.get(), "the card surface resolves on a light AtlantaFX host");
        assertTrue(unresolved(messages).isEmpty(), "unresolved: " + unresolved(messages));
    }

    @Test
    public void theClipFollowsTheCardCorners() throws Exception {
        String sheet = stylesheet(".round > .rx-popup { -fx-background-radius: 10, 9; }");
        runOnFx(() -> {
            showOwner();
            ownerScene.getStylesheets().add(sheet);
            Region box = sized(120, 60);
            RXPopover popover = new RXPopover(box);
            popover.show(anchor);
            Region container = (Region) box.getParent();
            settle(container);
            Rectangle clip = (Rectangle) container.getClip();
            assertEquals(container.getWidth(), clip.getWidth());
            assertEquals(container.getHeight(), clip.getHeight());
            assertEquals(6.0, clip.getArcWidth(), "twice the card's inner radius of 3");
            popover.hide();

            popover.getStyleClass().add("round");
            popover.show(anchor);
            settle(container);
            assertEquals(18.0, clip.getArcWidth(), "the clip follows a radius set in CSS");
        });
    }

    @Test
    public void oneCardCanBeClearedForCustomDrawing() throws Exception {
        String sheet = stylesheet(".my-popover > .rx-popup { -fx-background-color: null; -fx-padding: 0;"
                + " -fx-effect: null; }\n.my-popover > .rx-popup > .container { -fx-padding: 0; }");
        runOnFx(() -> {
            showOwner();
            ownerScene.getStylesheets().add(sheet);
            Label custom = new Label("custom");
            Label plain = new Label("plain");
            RXPopover customPopover = new RXPopover(custom);
            customPopover.getStyleClass().add("my-popover");
            customPopover.setArrowVisible(false);
            RXPopover plainPopover = new RXPopover(plain);
            customPopover.show(anchor);
            plainPopover.show(other);
            Region customContainer = (Region) custom.getParent();
            settle(customContainer);
            assertNull(cardOf(custom).getBackground());
            assertNull(cardOf(custom).getEffect());
            assertEquals(Insets.EMPTY, cardOf(custom).getPadding());
            assertEquals(Insets.EMPTY, customContainer.getPadding());
            assertEquals(0.0, ((Rectangle) customContainer.getClip()).getArcWidth(), "a cleared card clips square");
            assertNull(arrowOf(custom), "the arrow is off");
            assertEquals("card 2 fills, shadow / container no background, padding 12", describeCard(plain),
                    "other popovers keep the card");
            customPopover.hide();
            plainPopover.hide();
        });
    }

    // ==================== Helpers ====================

    private void showOwner() {
        createOwner();
        stage.show();
        ownerScene.getRoot().applyCss();
        ownerScene.getRoot().layout();
    }

    private void createOwner() {
        anchor = new Button("open");
        anchor.setId("open");
        other = new Button("other");
        other.setId("other");
        ownerField = new TextField();
        ownerField.setId("ownerField");
        Button ok = new Button("ok");
        ok.setDefaultButton(true);
        ok.setOnAction(e -> log.add("default"));
        anchor.setOnAction(e -> log.add("trigger"));
        VBox root = new VBox(8, anchor, other, ownerField, ok);
        root.setPadding(new Insets(20));
        stage = new Stage();
        ownerScene = new Scene(root, 320, 240);
        ownerScene.getAccelerators().put(new KeyCodeCombination(KeyCode.S, KeyCombination.SHORTCUT_DOWN),
                () -> log.add("save"));
        stage.setScene(ownerScene);
        Rectangle2D screen = Screen.getPrimary().getVisualBounds();
        stage.setX(screen.getMinX() + 80);
        stage.setY(screen.getMinY() + 80);
    }

    private RXPopover recorded(RXPopover popover) {
        popover.setOnShown(e -> log.add("SHOWN " + idOf(e.getAnchor())));
        popover.setOnHidden(e -> log.add("HIDDEN " + idOf(e.getAnchor()) + " " + e.getReason()));
        return popover;
    }

    private static String idOf(Node node) {
        return node == null ? "null" : node.getId();
    }

    // A text field and a default button, which the popup scene would answer
    // Tab and Enter with if it got the keys.
    private VBox formWithDefaultButton() {
        TextField field = new TextField();
        Button save = new Button("save");
        save.setDefaultButton(true);
        save.setOnAction(e -> log.add("popover default"));
        return new VBox(field, save);
    }

    private Button cancelButton() {
        Button cancel = new Button("cancel");
        cancel.setCancelButton(true);
        cancel.setOnAction(e -> log.add("cancel"));
        ((VBox) ownerScene.getRoot()).getChildren().add(cancel);
        settle(cancel);
        return cancel;
    }

    private RXPopover hovering(RXPopover popover, long openMillis, long closeMillis) {
        recorded(popover);
        popover.setHoverOpenDelay(Duration.millis(openMillis));
        popover.setHoverCloseDelay(Duration.millis(closeMillis));
        popover.installHover(anchor);
        return popover;
    }

    // The pointer cannot be moved in these tests, so the enter and exit events are
    // fired the way the scene posts them: one per target, aimed at the target
    // itself, which JavaFX turns into MOUSE_ENTERED / MOUSE_EXITED there.
    private static void enter(Node node) {
        Event.fireEvent(node, pointer(MouseEvent.MOUSE_ENTERED_TARGET, false));
    }

    private static void exit(Node node) {
        Event.fireEvent(node, pointer(MouseEvent.MOUSE_EXITED_TARGET, false));
    }

    // The popup scene itself is entered and exited where the pointer crosses the
    // popup window's edge, on the shadow or onto the card.
    private static void enterPopup(Node content) {
        Event.fireEvent(content.getScene(), pointer(MouseEvent.MOUSE_ENTERED_TARGET, false));
    }

    private static void exitPopup(Node content) {
        Event.fireEvent(content.getScene(), pointer(MouseEvent.MOUSE_EXITED_TARGET, false));
    }

    private static MouseEvent pointer(EventType<MouseEvent> type, boolean synthesized) {
        return new MouseEvent(type, 0, 0, 0, 0, MouseButton.NONE, 0, false, false, false, false,
                false, false, false, synthesized, false, false, null);
    }

    // Content -> container -> the support's shell, which draws the shared card.
    private static Region cardOf(Node content) {
        return (Region) content.getParent().getParent();
    }

    private static Region arrowOf(Node content) {
        for (Node child : cardOf(content).getChildrenUnmodifiable()) {
            if (child.getStyleClass().contains("arrow")) {
                return (Region) child;
            }
        }
        return null;
    }

    private static String describeCard(Node content) {
        Region container = (Region) content.getParent();
        Region card = cardOf(content);
        return "card " + (card.getBackground() == null ? 0 : card.getBackground().getFills().size()) + " fills, "
                + (card.getEffect() != null ? "shadow" : "no shadow")
                + " / container " + (container.getBackground() == null ? "no background" : "a background")
                + ", padding " + Math.round(container.getPadding().getTop());
    }

    private static AtomicInteger countEscapes(Scene scene) {
        AtomicInteger count = new AtomicInteger();
        scene.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                count.incrementAndGet();
            }
        });
        return count;
    }

    // The support positions against the anchor's visual bounds; a button's focus
    // ring would widen them, so placement is measured on a plain region.
    private Region plainAnchor() {
        Region target = sized(80, 30);
        target.setId("target");
        ((VBox) ownerScene.getRoot()).getChildren().add(target);
        ownerScene.getRoot().applyCss();
        ownerScene.getRoot().layout();
        return target;
    }

    private static String stylesheet(String css) throws IOException {
        Path file = Files.createTempFile("rx-popover-test", ".css");
        file.toFile().deleteOnExit();
        Files.writeString(file, css, StandardCharsets.UTF_8);
        return file.toUri().toString();
    }

    private static Point2D screenPoint(double dx, double dy) {
        Rectangle2D screen = Screen.getPrimary().getVisualBounds();
        return new Point2D(screen.getMinX() + dx, screen.getMinY() + dy);
    }

    // Below the point, centered on it, with the gap ending at the arrow's tip.
    private static void assertArrowAt(Node content, Point2D point) {
        Bounds arrow = screenBounds(arrowOf(content));
        assertEquals(point.getX(), (arrow.getMinX() + arrow.getMaxX()) / 2, 0.5, "the arrow points at x");
        assertEquals(point.getY() + 4, arrow.getMinY(), 0.5, "the gap ends at the arrow's tip");
    }

    private static Region sized(double width, double height) {
        Region region = new Region();
        region.setPrefSize(width, height);
        return region;
    }

    private static void settle(Node node) {
        node.getScene().getRoot().applyCss();
        node.getScene().getRoot().layout();
    }

    private static Bounds screenBounds(Node node) {
        return node.localToScreen(node.getLayoutBounds());
    }

    private static boolean collected(WeakReference<?> ref) throws InterruptedException {
        for (int i = 0; i < 20 && ref.get() != null; i++) {
            System.gc();
            byte[] pressure = new byte[1 << 20];
            pressure[0] = 1;
            Thread.sleep(50);
            runOnFx(() -> {
            });
        }
        return ref.get() == null;
    }

    private static Node popupFocusOwner(Node content) {
        return content.getScene().getFocusOwner();
    }

    // Fires a key the way a focused window's scene dispatches system input: at
    // its focus owner, or at the scene when there is none. Press, typed, release.
    private void key(KeyCode code) {
        String text = textOf(code);
        deliver(KeyEvent.KEY_PRESSED, KeyEvent.CHAR_UNDEFINED, text, code, false);
        if (!text.isEmpty()) {
            deliver(KeyEvent.KEY_TYPED, text, "", KeyCode.UNDEFINED, false);
        }
        deliver(KeyEvent.KEY_RELEASED, KeyEvent.CHAR_UNDEFINED, text, code, false);
    }

    private void shortcut(KeyCode code) {
        String text = textOf(code);
        deliver(KeyEvent.KEY_PRESSED, KeyEvent.CHAR_UNDEFINED, text, code, true);
        deliver(KeyEvent.KEY_RELEASED, KeyEvent.CHAR_UNDEFINED, text, code, true);
    }

    private static String textOf(KeyCode code) {
        switch (code) {
            case SPACE:
                return " ";
            case ENTER:
                return "\r";
            case TAB:
                return "\t";
            default:
                return code.isLetterKey() ? code.getChar().toLowerCase(Locale.ROOT) : "";
        }
    }

    private void deliver(EventType<KeyEvent> type, String character, String text, KeyCode code, boolean shortcut) {
        boolean mac = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac");
        Node focusOwner = ownerScene.getFocusOwner();
        EventTarget target = focusOwner != null && focusOwner.getScene() == ownerScene ? focusOwner : ownerScene;
        Event.fireEvent(target, new KeyEvent(type, character, text, code, false, shortcut && !mac, false,
                shortcut && mac));
    }

    private static void press(Node node) {
        Bounds local = node.getBoundsInLocal();
        Point2D scene = node.localToScene(local.getCenterX(), local.getCenterY());
        Point2D screen = node.localToScreen(local.getCenterX(), local.getCenterY());
        mouse(node, MouseEvent.MOUSE_PRESSED, scene, screen, true);
        mouse(node, MouseEvent.MOUSE_RELEASED, scene, screen, false);
        mouse(node, MouseEvent.MOUSE_CLICKED, scene, screen, false);
    }

    private static void mouse(Node node, EventType<MouseEvent> type, Point2D scene, Point2D screen, boolean down) {
        Event.fireEvent(node, new MouseEvent(type, scene.getX(), scene.getY(), screen.getX(), screen.getY(),
                MouseButton.PRIMARY, 1, false, false, false, false, down, false, false,
                false, false, true, null));
    }

    private static List<String> unresolved(List<String> messages) {
        return messages.stream()
                .filter(m -> m.contains("Could not resolve") || m.contains("while converting value for")
                        || m.contains("while resolving lookups for"))
                .filter(m -> m.contains("rx-") || m.contains("rx-controls.css"))
                .collect(Collectors.toList());
    }

    private static List<String> captureCssMessages(Runnable fxBody) throws InterruptedException {
        List<String> messages = new CopyOnWriteArrayList<>();
        Handler handler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                if (record != null && record.getMessage() != null) {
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
        handler.setLevel(Level.ALL);
        Logger root = Logger.getLogger("");
        root.addHandler(handler);
        try {
            runOnFx(fxBody);
        } finally {
            root.removeHandler(handler);
        }
        return messages;
    }

    private static void runOnFx(Runnable action) throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> error = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable t) {
                error.set(t);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(10, TimeUnit.SECONDS)) {
            throw new AssertionError("FX task did not complete");
        }
        Throwable t = error.get();
        if (t instanceof AssertionError) {
            throw (AssertionError) t;
        }
        if (t != null) {
            throw new AssertionError("FX task failed", t);
        }
    }
}
