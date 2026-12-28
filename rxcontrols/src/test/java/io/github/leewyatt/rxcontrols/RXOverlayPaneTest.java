package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXDialogEvent;
import io.github.leewyatt.rxcontrols.internal.NavigationPanelLayer;
import io.github.leewyatt.rxcontrols.internal.DialogLayer;
import io.github.leewyatt.rxcontrols.internal.TourLayer;
import io.github.leewyatt.rxcontrols.internal.ValidationFeedbackAccess;
import io.github.leewyatt.rxcontrols.internal.ValidationHintLayer;
import javafx.application.Platform;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.ListChangeListener;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.SubScene;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.stage.Popup;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link RXOverlayPane}: the order and size of its overlays (the
 * navigation, tour and validation hint layers in every creation order, and
 * which hint layer a field gets), the content slot, how the pane
 * measures and lays out its content, the lookup from a node (nested panes,
 * sub-scenes, popup windows), what dialogs, snackbars and bursts do without
 * a pane, a pane that leaves its scene and returns while dialogs are open or
 * closing, several panes in one scene, where focus goes when a dialog
 * closes, and FXML. The four popup tests are tagged {@code "ui"}: they show
 * windows.
 */
public class RXOverlayPaneTest {

    private static final RXBurstOptions LONG = RXBurstOptions.builder()
            .duration(Duration.seconds(5.0))
            .build();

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

    // ==================== Overlays ====================

    @Test
    public void overlaysAreCreatedOnFirstUseAndStackInAFixedOrder() throws Exception {
        onFx(() -> {
            Button owner = new Button("owner");
            RXOverlayPane pane = new RXOverlayPane(new StackPane(owner));
            new Scene(pane, 400.0, 300.0);
            assertEquals(List.of("StackPane"), kinds(pane), "no overlay exists before first use");

            // Created in the reverse of their order in the pane.
            RXBursts.play(owner, LONG);
            dialog().show(owner);
            RXSnackbars.show(owner, "saved");
            assertEquals(List.of("StackPane", "RXSnackbarHost", "DialogLayer", "BurstLayer"), kinds(pane));

            RXSnackbarHost host = pane.getOrCreateSnackbarHost();
            assertSame(host, pane.getOrCreateSnackbarHost(), "one host per pane");
            assertSame(host, pane.getChildrenUnmodifiable().get(1));
        });
    }

    @Test
    public void theNavigationLayerStaysBetweenTheContentAndTheOtherOverlaysInEveryCreationOrder() throws Exception {
        onFx(() -> {
            List<String> expected = List.of("StackPane", "NavigationPanelLayer", "RXSnackbarHost", "DialogLayer",
                    "BurstLayer");
            List<List<Integer>> orders = new ArrayList<>();
            permute(new ArrayList<>(List.of(0, 1, 2, 3)), 0, orders);
            for (List<Integer> order : orders) {
                RXOverlayPane pane = new RXOverlayPane(new StackPane(new Button("owner")));
                new Scene(pane, 400.0, 300.0);
                for (int step : order) {
                    switch (step) {
                        case 0 -> pane.ensureNavigationLayer();
                        case 1 -> pane.getOrCreateSnackbarHost();
                        case 2 -> pane.ensureDialogLayer();
                        default -> pane.ensureBurstLayer();
                    }
                }
                assertEquals(expected, kinds(pane), "created in the order " + order);
                assertSame(pane.ensureNavigationLayer(), pane.getChildrenUnmodifiable().get(1), "one layer per pane");
            }
        });
    }

    @Test
    public void theNavigationLayerCoversThePaneAndLetsTheMouseThroughWhereItIsEmpty() throws Exception {
        onFx(() -> {
            RXOverlayPane pane = new RXOverlayPane(new StackPane(new Button("owner")));
            pane.setPadding(new Insets(10.0));
            new Scene(pane, 400.0, 300.0);
            NavigationPanelLayer layer = pane.ensureNavigationLayer();
            assertFalse(layer.isManaged(), "stays out of the pane's layout");
            assertEquals(Double.NEGATIVE_INFINITY, layer.getViewOrder());
            assertBounds(layer, 400.0, 300.0, "covers the pane, padding included, as soon as it is created");
            pane.resize(500.0, 350.0);
            pane.layout();
            assertBounds(layer, 500.0, 350.0, "follows the pane's size");
            assertFalse(layer.isPickOnBounds(), "empty parts let the mouse through");
        });
    }

    @Test
    public void everyOverlayKeepsItsRankInEveryCreationOrder() throws Exception {
        onFx(() -> {
            List<String> expected = List.of("StackPane", "NavigationPanelLayer", "RXSnackbarHost", "DialogLayer",
                    "TourLayer", "BurstLayer");
            List<List<Integer>> orders = new ArrayList<>();
            permute(new ArrayList<>(List.of(0, 1, 2, 3, 4)), 0, orders);
            assertEquals(120, orders.size());
            for (List<Integer> order : orders) {
                RXOverlayPane pane = new RXOverlayPane(new StackPane(new Button("owner")));
                new Scene(pane, 400.0, 300.0);
                for (int step : order) {
                    switch (step) {
                        case 0 -> pane.ensureNavigationLayer();
                        case 1 -> pane.getOrCreateSnackbarHost();
                        case 2 -> pane.ensureDialogLayer();
                        case 3 -> pane.ensureTourLayer();
                        default -> pane.ensureBurstLayer();
                    }
                }
                assertEquals(expected, kinds(pane), "created in the order " + order);
                assertSame(pane.ensureTourLayer(), pane.getChildrenUnmodifiable().get(4), "one layer per pane");
            }
        });
    }

    @Test
    public void theTourLayerCoversThePaneAndLetsTheMouseThroughWhereItIsEmpty() throws Exception {
        onFx(() -> {
            StackPane page = new StackPane(new Button("owner"));
            RXOverlayPane pane = new RXOverlayPane(page);
            pane.setPadding(new Insets(10.0));
            new Scene(pane, 400.0, 300.0);
            TourLayer layer = pane.ensureTourLayer();
            assertFalse(layer.isManaged(), "stays out of the pane's layout");
            assertEquals(Double.NEGATIVE_INFINITY, layer.getViewOrder());
            assertBounds(layer, 400.0, 300.0, "covers the pane, padding included, as soon as it is created");
            pane.resize(500.0, 350.0);
            pane.layout();
            assertBounds(layer, 500.0, 350.0, "follows the pane's size");
            assertFalse(layer.isPickOnBounds(), "empty parts let the mouse through");
            Rectangle clip = assertInstanceOf(Rectangle.class, layer.getClip());
            assertEquals(500.0, clip.getWidth(), "cut off at its edges");
            assertEquals(350.0, clip.getHeight());

            pane.applyCss();
            // The first pass over a new control asks for a second one.
            pane.layout();
            pane.layout();
            assertFalse(pane.isNeedsLayout());
            assertFalse(page.isNeedsLayout());
            layer.requestLayout();
            assertFalse(pane.isNeedsLayout(), "what happens in the layer does not ask the pane for layout");
            assertFalse(page.isNeedsLayout(), "nor the content");
        });
    }

    @Test
    public void aTourLayerCreatedAfterTheContentMovedToFrontStaysBetweenTheDialogsAndTheBursts() throws Exception {
        onFx(() -> {
            Button owner = new Button("owner");
            StackPane content = new StackPane(owner);
            RXOverlayPane pane = new RXOverlayPane(content);
            new Scene(pane, 400.0, 300.0);
            pane.ensureDialogLayer();
            pane.ensureBurstLayer();
            content.toFront();
            pane.ensureTourLayer();
            assertEquals(List.of("DialogLayer", "TourLayer", "BurstLayer", "StackPane"), kinds(pane));
        });
    }

    @Test
    public void aSnackbarHostCreatedAfterTheContentMovedToFrontStaysBelowTheOtherOverlays() throws Exception {
        onFx(() -> {
            Button owner = new Button("owner");
            StackPane content = new StackPane(owner);
            RXOverlayPane pane = new RXOverlayPane(content);
            new Scene(pane, 400.0, 300.0);
            dialog().show(owner);
            content.toFront();
            RXSnackbars.show(owner, "saved");
            assertEquals(List.of("RXSnackbarHost", "DialogLayer", "StackPane"), kinds(pane));

            Button burstOwner = new Button("owner");
            StackPane burstContent = new StackPane(burstOwner);
            RXOverlayPane burstPane = new RXOverlayPane(burstContent);
            new Scene(burstPane, 400.0, 300.0);
            RXBursts.play(burstOwner, LONG);
            burstContent.toFront();
            RXSnackbars.show(burstOwner, "saved");
            assertEquals(List.of("RXSnackbarHost", "BurstLayer", "StackPane"), kinds(burstPane),
                    "and below the bursts when no dialog was shown");
        });
    }

    @Test
    public void theHintLayersKeepTheirRanksInEveryCreationOrder() throws Exception {
        onFx(() -> {
            List<String> expected = List.of("StackPane", "ValidationHintLayer", "NavigationPanelLayer",
                    "RXSnackbarHost", "DialogLayer", "ValidationHintLayer", "TourLayer", "BurstLayer");
            List<List<Integer>> orders = new ArrayList<>();
            permute(new ArrayList<>(List.of(0, 1, 2, 3, 4, 5, 6)), 0, orders);
            assertEquals(5040, orders.size());
            for (List<Integer> order : orders) {
                RXOverlayPane pane = new RXOverlayPane(new StackPane(new Button("owner")));
                for (int step : order) {
                    switch (step) {
                        case 0 -> pane.ensureValidationHintLayer(false);
                        case 1 -> pane.ensureNavigationLayer();
                        case 2 -> pane.getOrCreateSnackbarHost();
                        case 3 -> pane.ensureDialogLayer();
                        case 4 -> pane.ensureValidationHintLayer(true);
                        case 5 -> pane.ensureTourLayer();
                        default -> pane.ensureBurstLayer();
                    }
                }
                assertEquals(expected, kinds(pane), "created in the order " + order);
                assertSame(pane.ensureValidationHintLayer(false), pane.getChildrenUnmodifiable().get(1),
                        "one layer over the content per pane");
                assertSame(pane.ensureValidationHintLayer(true), pane.getChildrenUnmodifiable().get(5),
                        "one layer over the dialogs per pane");
            }
        });
    }

    @Test
    public void aHintLayerCreatedAfterTheContentMovedToFrontKeepsItsRank() throws Exception {
        onFx(() -> {
            StackPane content = new StackPane(new Button("owner"));
            RXOverlayPane pane = new RXOverlayPane(content);
            new Scene(pane, 400.0, 300.0);
            pane.ensureNavigationLayer();
            pane.ensureDialogLayer();
            pane.ensureTourLayer();
            content.toFront();
            ValidationHintLayer below = pane.ensureValidationHintLayer(false);
            ValidationHintLayer above = pane.ensureValidationHintLayer(true);
            assertEquals(List.of("ValidationHintLayer", "NavigationPanelLayer", "DialogLayer", "ValidationHintLayer",
                    "TourLayer", "StackPane"), kinds(pane));
            assertSame(below, pane.getChildrenUnmodifiable().get(0));
            assertSame(above, pane.getChildrenUnmodifiable().get(3));
        });
    }

    @Test
    public void theHintLayersCoverThePaneAndLetPressesThroughBetweenTheirChildren() throws Exception {
        onFx(() -> {
            RXOverlayPane pane = new RXOverlayPane(new StackPane(new Button("owner")));
            pane.setPadding(new Insets(10.0));
            new Scene(pane, 400.0, 300.0);
            for (ValidationHintLayer layer : List.of(pane.ensureValidationHintLayer(false),
                    pane.ensureValidationHintLayer(true))) {
                assertFalse(layer.isManaged(), "stays out of the pane's layout");
                assertEquals(Double.NEGATIVE_INFINITY, layer.getViewOrder());
                assertBounds(layer, 400.0, 300.0, "covers the pane, padding included, as soon as it is created");
                assertFalse(layer.isPickOnBounds(), "only the icons in it take the mouse, not the layer");
                assertTrue(layer.getStyleClass().contains("validation-hint-layer"));
            }
            pane.resize(500.0, 350.0);
            pane.layout();
            for (ValidationHintLayer layer : List.of(pane.ensureValidationHintLayer(false),
                    pane.ensureValidationHintLayer(true))) {
                assertBounds(layer, 500.0, 350.0, "follows the pane's size");
                Rectangle clip = assertInstanceOf(Rectangle.class, layer.getClip());
                assertEquals(500.0, clip.getWidth(), "cut off at its edges");
                assertEquals(350.0, clip.getHeight());
            }
        });
    }

    @Test
    public void aFieldUsesTheHintLayerOfItsNearestPaneOrDialog() throws Exception {
        onFx(() -> {
            TextField inContent = new TextField();
            Button owner = new Button("owner");
            RXOverlayPane pane = new RXOverlayPane(new VBox(new StackPane(inContent), owner));
            new Scene(pane, 400.0, 300.0);
            TextField inDialog = new TextField();
            RXDialog<ButtonType> dialog = dialog();
            TextField local = new TextField();
            RXOverlayPane inner = new RXOverlayPane(local);
            dialog.setContent(new VBox(inDialog, inner));
            dialog.show(owner);

            assertSame(pane, ValidationFeedbackAccess.hostOf(inContent));
            assertSame(pane, ValidationFeedbackAccess.hostOf(inDialog));
            assertSame(pane.ensureValidationHintLayer(false), ValidationFeedbackAccess.layerFor(pane, inContent));
            assertSame(inner, ValidationFeedbackAccess.hostOf(local));
            assertSame(inner.ensureValidationHintLayer(false), ValidationFeedbackAccess.layerFor(inner, local));
            assertSame(inner.ensureValidationHintLayer(false), ValidationFeedbackAccess.layerFor(inner, inner));
            assertEquals(List.of(dialog), dialog.getParent().getChildrenUnmodifiable(), "no dialog hints yet");
            ValidationHintLayer hints = ValidationFeedbackAccess.layerFor(pane, inDialog);
            assertEquals(List.of(dialog, hints), dialog.getParent().getChildrenUnmodifiable());
            assertEquals(List.of("VBox", "ValidationHintLayer", "DialogLayer"), kinds(pane));
            assertSame(pane.ensureValidationHintLayer(false), ValidationFeedbackAccess.layerFor(pane, pane),
                    "the pane itself counts as content");
        });
    }

    @Test
    public void lateValidationStaysWithItsDialogUntilItLeavesTheStack() throws Exception {
        onFx(() -> {
            RXOverlayPane pane = new RXOverlayPane(new Button("owner"));
            new Scene(pane, 500, 400);
            TextField first = new TextField();
            TextField second = new TextField();
            RXDialog<ButtonType> lower = dialog();
            lower.setContent(first);
            lower.show(pane);
            RXDialog<ButtonType> upper = dialog();
            upper.setContent(second);
            upper.show(lower);

            Parent stack = lower.getParent();
            ValidationHintLayer above = ValidationFeedbackAccess.layerFor(pane, second);
            ValidationHintLayer below = ValidationFeedbackAccess.layerFor(pane, first);
            assertSame(below, ValidationFeedbackAccess.layerFor(pane, first));
            assertEquals(List.of(lower, below, upper, above), stack.getChildrenUnmodifiable());
            pane.resize(640, 480);
            pane.layout();
            assertBounds(below, 640, 480, "the dialog hints follow the size of the pane");
            lower.close();
            assertNull(below.getParent());
            assertEquals(List.of(upper, above), stack.getChildrenUnmodifiable());
            upper.close();
            assertTrue(stack.getChildrenUnmodifiable().isEmpty());
        });
    }

    @Test
    public void aViewOrderOnTheContentDoesNotLiftItOverAnOpenDialog() throws Exception {
        onFx(() -> {
            Button owner = new Button("owner");
            Pane content = new Pane(owner);
            content.setStyle("-fx-background-color: red;");
            RXOverlayPane pane = new RXOverlayPane(content);
            new Scene(pane, 400.0, 300.0);
            dialog().show(owner);
            pane.applyCss();
            pane.layout();

            Color before = centerPixel(pane);
            assertNotEquals(Color.RED, before, "the dialog card covers the center of the content");
            content.setViewOrder(-1.0);
            assertEquals(before, centerPixel(pane));
        });
    }

    @Test
    public void overlaysCoverThePaneAndFollowItsSize() throws Exception {
        onFx(() -> {
            Button owner = new Button("owner");
            RXOverlayPane pane = new RXOverlayPane(new StackPane(owner));
            pane.setPadding(new Insets(10.0));
            new Scene(pane, 400.0, 300.0);
            RXBursts.play(owner, LONG);
            dialog().show(owner);
            RXSnackbars.show(owner, "saved");

            List<Node> overlays = pane.getChildrenUnmodifiable().subList(1, 4);
            for (Node overlay : overlays) {
                assertFalse(overlay.isManaged(), "overlays stay out of the pane's layout");
                assertBounds(overlay, 400.0, 300.0, "covers the pane, padding included, as soon as it is created");
            }
            pane.resize(500.0, 350.0);
            pane.layout();
            for (Node overlay : overlays) {
                assertBounds(overlay, 500.0, 350.0, "follows the pane's size");
            }
        });
    }

    @Test
    public void overlayActivityDoesNotAskThePaneForLayout() throws Exception {
        onFx(() -> {
            Button owner = new Button("owner");
            StackPane page = new StackPane(owner);
            RXOverlayPane pane = new RXOverlayPane(page);
            new Scene(pane, 400.0, 300.0);
            RXDialog<ButtonType> dialog = dialog();
            dialog.setContent(new Label("short"));
            dialog.show(owner);
            RXSnackbars.show(owner, "saved");
            RXBursts.play(owner, LONG);
            pane.applyCss();
            // The first pass over a new control asks for a second one.
            pane.layout();
            pane.layout();
            assertFalse(pane.isNeedsLayout());

            dialog.setContent(new Label("a much longer text that changes the size of the dialog card"));
            dialog.requestLayout();
            RXSnackbars.show(owner, "saved again");
            RXBursts.play(owner, LONG);
            assertTrue(dialog.isNeedsLayout());
            assertFalse(pane.isNeedsLayout(), "the pane is not asked for layout");
            assertFalse(page.isNeedsLayout(), "nor is the content");
        });
    }

    // ==================== Content ====================

    @Test
    public void replacingTheContentLeavesOpenOverlaysAlone() throws Exception {
        onFx(() -> {
            Button owner = new Button("owner");
            StackPane first = new StackPane(owner);
            RXOverlayPane pane = new RXOverlayPane(first);
            Scene scene = new Scene(pane, 400.0, 300.0);
            RXDialog<ButtonType> dialog = dialog();
            dialog.show(owner);
            RXSnackbars.show(owner, "saved");
            RXSnackbarHost host = pane.getOrCreateSnackbarHost();

            VBox second = new VBox(new Label("second"));
            pane.setContent(second);
            assertEquals(List.of("VBox", "RXSnackbarHost", "DialogLayer"), kinds(pane));
            assertTrue(dialog.isShowing());
            assertSame(scene, dialog.getScene());
            assertSame(scene, host.getScene());

            pane.setContent(null);
            assertEquals(List.of("RXSnackbarHost", "DialogLayer"), kinds(pane), "no content leaves the overlays");
            assertTrue(dialog.isShowing());

            ObjectProperty<Node> source = new SimpleObjectProperty<>(first);
            pane.contentProperty().bind(source);
            assertSame(first, pane.getChildrenUnmodifiable().get(0), "a bound content goes below the overlays");
            source.set(null);
            assertEquals(List.of("RXSnackbarHost", "DialogLayer"), kinds(pane), "and follows its source");
        });
    }

    @Test
    public void aContentNodeTakenByAnotherParentDoesNotBreakTheNextContent() throws Exception {
        onFx(() -> {
            Button owner = new Button("owner");
            StackPane first = new StackPane(owner);
            RXOverlayPane pane = new RXOverlayPane(first);
            new Scene(pane, 400.0, 300.0);
            RXDialog<ButtonType> dialog = dialog();
            dialog.show(owner);
            RXSnackbars.show(owner, "saved");

            // The application moves the content elsewhere without telling the pane.
            new StackPane().getChildren().add(first);
            pane.setContent(new Label("next"));
            assertEquals(List.of("Label", "RXSnackbarHost", "DialogLayer"), kinds(pane));
            assertTrue(dialog.isShowing());
        });
    }

    @Test
    public void aContentSetWhileAnotherIsOnItsWayIsTheOneThatStays() throws Exception {
        onFx(() -> {
            Button owner = new Button("owner");
            RXOverlayPane pane = new RXOverlayPane(new StackPane(owner));
            new Scene(pane, 400.0, 300.0);
            RXDialog<ButtonType> dialog = dialog();
            dialog.show(owner);

            // A page that sends to another one as soon as it enters the scene.
            VBox login = new VBox(new Label("log in"));
            Pane guarded = new Pane();
            guarded.sceneProperty().addListener((obs, old, scene) -> {
                if (scene != null) {
                    pane.setContent(login);
                }
            });
            pane.setContent(guarded);
            assertSame(login, pane.getContent());
            assertEquals(List.of("VBox", "DialogLayer"), kinds(pane));
            assertNull(guarded.getParent());
            assertTrue(dialog.isShowing());

            // A page that sends somewhere else than was asked for, as it leaves.
            Label last = new Label("last");
            login.parentProperty().addListener((obs, old, parent) -> {
                if (parent == null) {
                    pane.setContent(last);
                }
            });
            pane.setContent(new Label("asked for"));
            assertSame(last, pane.getContent());
            assertEquals(List.of("Label", "DialogLayer"), kinds(pane));
            assertSame(pane, last.getParent());

            // A page that clears the content again when the pane takes it.
            Region page = new Region();
            page.parentProperty().addListener((obs, old, parent) -> {
                if (parent == pane) {
                    pane.setContent(null);
                }
            });
            pane.setContent(page);
            assertNull(pane.getContent());
            assertEquals(List.of("DialogLayer"), kinds(pane));
        });
    }

    @Test
    public void aSizeAskedForWhileTheContentChangesIsThatOfTheNewContent() throws Exception {
        onFx(() -> {
            Region first = new Region();
            first.setPrefSize(70.0, 30.0);
            Region second = new Region();
            second.setPrefSize(140.0, 60.0);
            RXOverlayPane pane = new RXOverlayPane(first);
            double[] seen = new double[1];
            pane.getChildrenUnmodifiable().addListener(
                    (ListChangeListener<Node>) change -> seen[0] = pane.prefWidth(-1.0));

            pane.setContent(second);
            assertEquals(140.0, seen[0], "asked for from a listener of the child list");
            assertEquals(140.0, pane.prefWidth(-1.0), "and afterwards");
        });
    }

    @Test
    public void aSizeAskedForBetweenNestedContentChangesIsNotKept() throws Exception {
        onFx(() -> {
            Region first = new Region();
            first.setPrefSize(70.0, 30.0);
            Region second = new Region();
            second.setPrefSize(140.0, 60.0);
            RXOverlayPane pane = new RXOverlayPane(first);
            HBox row = new HBox(pane);
            new Scene(row, 400.0, 300.0);
            row.layout();
            // Away from the page that has just arrived, a look at the size, and back to it.
            pane.getChildrenUnmodifiable().addListener((ListChangeListener<Node>) change -> {
                pane.setContent(null);
                pane.prefWidth(-1.0);
                pane.setContent(second);
            });

            pane.setContent(second);
            assertEquals(140.0, pane.prefWidth(-1.0));
            row.layout();
            assertEquals(140.0, second.getWidth(), "the row gives the page its width");
        });
    }

    // ==================== Size and layout ====================

    @Test
    public void thePaneMeasuresLikeItsContent() throws Exception {
        onFx(() -> {
            Button button = new Button("Hello");
            button.setMaxSize(80.0, 30.0);
            RXOverlayPane pane = new RXOverlayPane(button);
            // In a Group the pane keeps the size it asks for.
            new Scene(new StackPane(new Group(pane)), 400.0, 300.0).getRoot().applyCss();
            assertEquals(button.minWidth(-1.0), pane.minWidth(-1.0));
            assertEquals(button.prefWidth(-1.0), pane.prefWidth(-1.0));
            assertEquals(button.prefHeight(-1.0), pane.prefHeight(-1.0));
            assertEquals(80.0, pane.maxWidth(-1.0));
            assertEquals(30.0, pane.maxHeight(-1.0));

            pane.setPadding(new Insets(10.0));
            assertEquals(button.prefWidth(-1.0) + 20.0, pane.prefWidth(-1.0), "padding is added around the content");
            assertEquals(100.0, pane.maxWidth(-1.0));

            Label wrapped = new Label("a long text that wraps over several lines when the label is narrow enough");
            wrapped.setWrapText(true);
            RXOverlayPane biased = new RXOverlayPane(wrapped);
            new Scene(new StackPane(new Group(biased)), 400.0, 300.0).getRoot().applyCss();
            assertEquals(Orientation.HORIZONTAL, biased.getContentBias(), "the content bias passes through");
            assertEquals(wrapped.prefHeight(100.0), biased.prefHeight(100.0));
            assertTrue(biased.prefHeight(100.0) > biased.prefHeight(-1.0));

            RXOverlayPane empty = new RXOverlayPane();
            assertEquals(0.0, empty.prefWidth(-1.0), "an empty pane asks for nothing");
            assertEquals(Double.MAX_VALUE, empty.maxWidth(-1.0), "and may grow");
        });
    }

    @Test
    public void thePaneReachesTheFarEdgeOfAContentThatIsNotResizable() throws Exception {
        onFx(() -> {
            Group moved = new Group(new Rectangle(120.0, 40.0));
            moved.setLayoutX(37.0);
            moved.setLayoutY(11.0);
            RXOverlayPane pane = new RXOverlayPane(moved);
            assertEquals(157.0, pane.prefWidth(-1.0));
            assertEquals(51.0, pane.prefHeight(-1.0));

            RXOverlayPane offset = new RXOverlayPane(new Group(new Rectangle(80.0, 40.0, 200.0, 120.0)));
            assertEquals(280.0, offset.prefWidth(-1.0));
            assertEquals(160.0, offset.prefHeight(-1.0));
        });
    }

    @Test
    public void aResizableContentFillsThePaneWhateverItsMaxSize() throws Exception {
        onFx(() -> {
            Button button = new Button("Hello");
            button.setMaxSize(80.0, 30.0);
            RXOverlayPane pane = new RXOverlayPane(button);
            pane.setPadding(new Insets(10.0));
            new Scene(pane, 400.0, 300.0);
            pane.applyCss();
            pane.layout();
            assertEquals(10.0, button.getLayoutX());
            assertEquals(10.0, button.getLayoutY());
            assertEquals(380.0, button.getWidth());
            assertEquals(280.0, button.getHeight());
        });
    }

    @Test
    public void aContentThatIsNotResizableKeepsItsSizeAndPosition() throws Exception {
        onFx(() -> {
            Group group = new Group(new Rectangle(120.0, 40.0));
            group.setLayoutX(37.0);
            group.setLayoutY(11.0);
            RXOverlayPane pane = new RXOverlayPane(group);
            new Scene(pane, 400.0, 300.0);
            pane.applyCss();
            pane.layout();
            assertEquals(37.0, group.getLayoutX());
            assertEquals(11.0, group.getLayoutY());
            assertEquals(120.0, group.getLayoutBounds().getWidth());
            assertEquals(400.0, pane.getWidth(), "the pane itself still fills the scene");
        });
    }

    // ==================== Lookup ====================

    @Test
    public void findReturnsTheNearestPaneAndFindOutermostTheOutermost() throws Exception {
        onFx(() -> {
            Button deep = new Button("deep");
            Button between = new Button("between");
            RXOverlayPane inner = new RXOverlayPane(new VBox(deep));
            RXOverlayPane outer = new RXOverlayPane(new HBox(between, new StackPane(inner)));
            new Scene(outer, 400.0, 300.0);
            assertSame(inner, RXOverlayPane.find(deep).orElseThrow());
            assertSame(inner, RXOverlayPane.find(inner).orElseThrow(), "the search starts at the node itself");
            assertSame(outer, RXOverlayPane.find(between).orElseThrow());
            assertSame(outer, RXOverlayPane.findOutermost(deep).orElseThrow());
            assertSame(outer, RXOverlayPane.findOutermost(outer).orElseThrow());

            assertTrue(RXOverlayPane.find(new Button()).isEmpty(), "a node that is nowhere finds nothing");
            assertTrue(RXOverlayPane.findOutermost(new Button()).isEmpty());
            Button plain = new Button("plain");
            new Scene(new StackPane(plain), 100.0, 100.0);
            assertTrue(RXOverlayPane.find(plain).isEmpty(), "nor does a node in a scene without a pane");
        });
    }

    @Test
    public void aNodeInASubSceneFindsThePaneAroundIt() throws Exception {
        onFx(() -> {
            Region box = new Region();
            SubScene innerSubScene = new SubScene(new Pane(box), 100.0, 80.0);
            SubScene outerSubScene = new SubScene(new Pane(new StackPane(innerSubScene)), 200.0, 150.0);
            RXOverlayPane pane = new RXOverlayPane(new Pane(new Label("x"), new StackPane(outerSubScene)));
            assertTrue(RXOverlayPane.find(box).isEmpty(), "not before the sub-scene is in a scene");
            new Scene(pane, 400.0, 300.0);
            assertSame(pane, RXOverlayPane.find(box).orElseThrow(), "through two sub-scenes");

            Label inside = new Label("inside");
            RXOverlayPane inSubScene = new RXOverlayPane(inside);
            RXOverlayPane around = new RXOverlayPane(new Pane(new SubScene(inSubScene, 100.0, 80.0)));
            new Scene(around, 400.0, 300.0);
            assertSame(inSubScene, RXOverlayPane.find(inside).orElseThrow(), "a pane in the sub-scene is nearer");
            assertSame(around, RXOverlayPane.findOutermost(inside).orElseThrow());
        });
    }

    @Test
    @Tag("ui")
    public void aNodeInAPopupFindsThePaneOfThePopupsOwner() throws Exception {
        AtomicReference<Windows> windows = new AtomicReference<>();
        try {
            onFx(() -> windows.set(showWindows()));
            onFx(() -> {
                Windows shown = windows.get();
                assertSame(shown.rootPane(), RXOverlayPane.find(shown.inPopup()).orElseThrow(),
                        "from the node the popup was shown for");
                assertSame(shown.popupPane(), RXOverlayPane.find(shown.inWrappedPopup()).orElseThrow(),
                        "a pane in the popup is nearer");
                assertSame(shown.rootPane(), RXOverlayPane.findOutermost(shown.inWrappedPopup()).orElseThrow(),
                        "from the window a popup without an owner node was shown for");
            });
        } finally {
            onFx(() -> hide(windows.get()));
        }
    }

    @Test
    @Tag("ui")
    public void aHintCardIsSoughtInTheFieldsOwnWindowOnly() throws Exception {
        AtomicReference<Windows> windows = new AtomicReference<>();
        try {
            onFx(() -> windows.set(showWindows()));
            onFx(() -> {
                Windows shown = windows.get();
                assertNull(ValidationFeedbackAccess.hostOf(shown.inPopup()),
                        "not in the window the popup was shown for");
                assertSame(shown.popupPane(), ValidationFeedbackAccess.hostOf(shown.inWrappedPopup()),
                        "a pane in the popup itself");
            });
        } finally {
            onFx(() -> hide(windows.get()));
        }
    }

    @Test
    @Tag("ui")
    public void aLoopingPopupOwnerChainEndsTheSearch() throws Exception {
        AtomicReference<Windows> windows = new AtomicReference<>();
        AtomicReference<Popup> loop = new AtomicReference<>();
        try {
            onFx(() -> windows.set(showWindows()));
            onFx(() -> {
                Button loopOwner = new Button("loop");
                windows.get().page().getChildren().add(loopOwner);
                StackPane loopRoot = new StackPane(new Label("loop"));
                loop.set(new Popup());
                loop.get().getContent().add(loopRoot);
                loop.get().show(loopOwner, 120.0, 260.0);
                // The node the popup was shown for moves into the popup itself.
                loopRoot.getChildren().add(loopOwner);
                assertSame(loopOwner, loop.get().getOwnerNode());

                assertTrue(RXOverlayPane.find(loopOwner).isEmpty());
                assertTrue(RXOverlayPane.findOutermost(loopOwner).isEmpty());
            });
        } finally {
            onFx(() -> {
                if (loop.get() != null) {
                    loop.get().hide();
                }
                hide(windows.get());
            });
        }
    }

    @Test
    @Tag("ui")
    public void aDialogRequestedFromAPopupShowsInTheOwnerWindow() throws Exception {
        AtomicReference<Windows> windows = new AtomicReference<>();
        try {
            onFx(() -> windows.set(showWindows()));
            onFx(() -> {
                Windows shown = windows.get();
                RXDialog<ButtonType> dialog = dialog();
                dialog.show(shown.inPopup());
                assertTrue(dialog.isShowing());
                assertSame(shown.stage().getScene(), dialog.getScene());
                dialog.close();
            });
        } finally {
            onFx(() -> hide(windows.get()));
        }
    }

    @Test
    @Tag("ui")
    public void aBurstStaysInItsPopup() throws Exception {
        AtomicReference<Windows> windows = new AtomicReference<>();
        try {
            onFx(() -> windows.set(showWindows()));
            onFx(() -> {
                Windows shown = windows.get();
                RXBursts.play(shown.inPopup(), LONG);
                assertTrue(canvases(shown.rootPane()).isEmpty(), "a popup without a pane plays nothing");

                RXBursts.play(shown.inWrappedPopup(), LONG);
                assertEquals(1, canvases(shown.popupPane()).size(), "a pane in the popup plays its own bursts");
                assertTrue(canvases(shown.rootPane()).isEmpty());
            });
        } finally {
            onFx(() -> hide(windows.get()));
        }
    }

    // ==================== Without a pane ====================

    @Test
    public void showingADialogWithoutAPaneThrowsAndChangesNothing() throws Exception {
        onFx(() -> {
            Button owner = new Button("owner");
            new Scene(new StackPane(owner), 400.0, 300.0);
            RXDialog<ButtonType> dialog = dialog();
            IllegalStateException noPane = assertThrows(IllegalStateException.class, () -> dialog.show(owner));
            assertTrue(noPane.getMessage().contains("RXOverlayPane"), noPane.getMessage());
            assertFalse(dialog.isShowing());
            assertNull(dialog.getParent());

            IllegalStateException noScene =
                    assertThrows(IllegalStateException.class, () -> dialog().show(new Button("nowhere")));
            assertTrue(noScene.getMessage().contains("Scene"), noScene.getMessage());
            assertThrows(IllegalStateException.class, () -> dialog().show(), "no owner");

            Button inPane = new Button("in a pane");
            RXOverlayPane offScene = new RXOverlayPane(new StackPane(inPane));
            RXDialog<ButtonType> early = dialog();
            assertThrows(IllegalStateException.class, () -> early.show(inPane), "the pane is not in a scene");
            assertFalse(early.isShowing());
            assertEquals(List.of("StackPane"), kinds(offScene), "a failed show creates no layer");
        });
    }

    @Test
    public void showingASnackbarWithoutAPaneThrowsOnlyInAScene() throws Exception {
        onFx(() -> {
            Button owner = new Button("owner");
            new Scene(new StackPane(owner), 400.0, 300.0);
            IllegalStateException noPane =
                    assertThrows(IllegalStateException.class, () -> RXSnackbars.show(owner, "x"));
            assertTrue(noPane.getMessage().contains("RXOverlayPane"), noPane.getMessage());

            List<RXSnackbarHost.DismissReason> reasons = new ArrayList<>();
            RXSnackbars.show(new Button("nowhere"), RXSnackbarRequest.builder("x")
                    .dismissHandler((request, reason) -> reasons.add(reason)).build());
            assertEquals(List.of(RXSnackbarHost.DismissReason.DISCARDED), reasons,
                    "a request from a node that is nowhere is discarded");

            Button inPane = new Button("in a pane");
            RXOverlayPane offScene = new RXOverlayPane(new StackPane(inPane));
            RXSnackbars.show(inPane, "x");
            assertSame(offScene.getOrCreateSnackbarHost(), RXSnackbars.hostFor(inPane).orElseThrow(),
                    "a pane that is not in a scene yet still takes the request");
        });
    }

    @Test
    public void hostForAndDismissNeverThrowAndNeverCreate() throws Exception {
        onFx(() -> {
            Button owner = new Button("owner");
            new Scene(new StackPane(owner), 400.0, 300.0);
            assertTrue(RXSnackbars.hostFor(owner).isEmpty());
            assertFalse(RXSnackbars.dismiss(owner, "key"));

            Button inPane = new Button("in a pane");
            RXOverlayPane pane = new RXOverlayPane(new StackPane(inPane));
            assertTrue(RXSnackbars.hostFor(inPane).isEmpty());
            assertFalse(RXSnackbars.dismiss(inPane, "key"));
            new Scene(pane, 400.0, 300.0);
            assertTrue(RXSnackbars.hostFor(inPane).isEmpty());
            assertFalse(RXSnackbars.dismiss(inPane, "key"));
            assertEquals(List.of("StackPane"), kinds(pane), "no host is created by asking for it");
        });
    }

    @Test
    public void aBurstWithoutAPaneIsSilentlyDropped() throws Exception {
        List<LogRecord> records = new ArrayList<>();
        Handler handler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                records.add(record);
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        Logger logger = Logger.getLogger(RXBursts.class.getName());
        boolean useParentHandlers = logger.getUseParentHandlers();
        logger.setUseParentHandlers(false);
        logger.addHandler(handler);
        try {
            onFx(() -> {
                Button owner = new Button("owner");
                StackPane root = new StackPane(owner);
                new Scene(root, 400.0, 300.0);
                RXBursts.play(owner, LONG);
                RXBursts.playAt(owner, 1.0, 1.0, LONG);
                // The warning is given once per JVM, so an earlier test may have used it up.
                assertTrue(records.size() <= 1, "two bursts without a pane warn once at most");
                assertEquals(List.of("Button"), kinds(root), "nothing is added to the scene");

                records.clear();
                RXBursts.play(new Button("nowhere"), LONG);
                Button inPane = new Button("in a pane");
                RXOverlayPane pane = new RXOverlayPane(new StackPane(inPane));
                new Scene(pane, 400.0, 300.0);
                RXBursts.play(inPane, RXBurstOptions.builder().animation(null).build());
                assertTrue(records.isEmpty(), "a burst with nothing to play is not reported");
                assertEquals(List.of("StackPane"), kinds(pane), "and creates no layer");
            });
        } finally {
            logger.removeHandler(handler);
            logger.setUseParentHandlers(useParentHandlers);
        }
    }

    // ==================== Leaving the scene ====================

    @Test
    public void anOpenDialogStaysWithAPaneThatLeavesAndReturns() throws Exception {
        onFx(() -> {
            Button owner = new Button("owner");
            RXOverlayPane pane = new RXOverlayPane(new StackPane(owner));
            Scene scene = new Scene(pane, 400.0, 300.0);
            RXDialog<ButtonType> dialog = dialog();
            dialog.show(owner);
            Parent layer = dialog.getParent();

            scene.setRoot(new StackPane());
            assertTrue(dialog.isShowing(), "the dialog stays open");
            assertSame(layer, dialog.getParent());
            assertNull(dialog.getScene());
            assertNull(dialog.getResult());

            scene.setRoot(pane);
            assertTrue(dialog.isShowing());
            assertSame(scene, dialog.getScene(), "and is back with the pane");

            dialog.close(ButtonType.OK);
            assertFalse(dialog.isShowing());
            assertNull(dialog.getParent());
            assertSame(ButtonType.OK, dialog.getResult());
        });
    }

    @Test
    public void aClosingDialogBelowDoesNotHideTheSceneLossFromTheOneAbove() throws Exception {
        AtomicReference<RXOverlayPane> pane = new AtomicReference<>();
        AtomicReference<RXDialog<ButtonType>> lower = new AtomicReference<>();
        AtomicReference<RXDialog<ButtonType>> upper = new AtomicReference<>();
        CountDownLatch lowerHidden = new CountDownLatch(1);
        onFx(() -> {
            Button owner = new Button("owner");
            pane.set(new RXOverlayPane(new StackPane(owner)));
            Scene scene = new Scene(pane.get(), 400.0, 300.0);
            lower.set(dialog());
            upper.set(dialog());
            lower.get().addEventHandler(RXDialogEvent.HIDDEN, event -> lowerHidden.countDown());
            lower.get().show(owner);
            upper.get().show(owner);
            pane.get().applyCss();
            pane.get().layout();
            lower.get().setAnimated(true);
            lower.get().close();

            Parent layer = upper.get().getParent();
            scene.setRoot(new StackPane());
            assertNull(upper.get().getScene(), "the upper dialog learns that it left the scene");
            assertTrue(upper.get().isShowing());
            assertSame(layer, upper.get().getParent());
            assertEquals(1L, lowerHidden.getCount(), "the lower dialog plays its close on");
        });
        assertTrue(lowerHidden.await(5L, TimeUnit.SECONDS), "and settles it when the transition ends");
        onFx(() -> {
            Parent layer = upper.get().getParent();
            assertNull(lower.get().getParent());
            assertEquals(List.of(upper.get()), layer.getChildrenUnmodifiable(), "only the open dialog is left");

            Scene scene = new Scene(pane.get(), 400.0, 300.0);
            assertTrue(upper.get().isShowing());
            assertSame(scene, upper.get().getScene());
        });
    }

    @Test
    public void aDialogClosedOffSceneLeavesItsLayer() throws Exception {
        onFx(() -> {
            Button owner = new Button("owner");
            Scene scene = new Scene(new RXOverlayPane(new StackPane(owner)), 400.0, 300.0);
            RXDialog<ButtonType> closed = dialog();
            AtomicInteger hidden = new AtomicInteger();
            closed.addEventHandler(RXDialogEvent.HIDDEN, event -> hidden.incrementAndGet());
            closed.show(owner);
            scene.setRoot(new StackPane());
            closed.close(ButtonType.OK);
            assertFalse(closed.isShowing());
            assertEquals(1, hidden.get());
            assertSame(ButtonType.OK, closed.getResult());
            assertNull(closed.getParent(), "a dialog closed off the scene leaves its layer at once");

            Button again = new Button("again");
            RXOverlayPane pane = new RXOverlayPane(new StackPane(again));
            Scene other = new Scene(pane, 400.0, 300.0);
            RXDialog<ButtonType> shownAgain = dialog();
            shownAgain.show(again);
            other.setRoot(new StackPane());
            shownAgain.close();
            other.setRoot(pane);
            shownAgain.show(again);
            assertTrue(shownAgain.isShowing());
            assertInstanceOf(DialogLayer.class, shownAgain.getParent());
            assertEquals(List.of(shownAgain), shownAgain.getParent().getChildrenUnmodifiable());
        });
    }

    // ==================== Several panes ====================

    @Test
    public void twoPanesInOneSceneEachCarryTheirOwnOverlays() throws Exception {
        onFx(() -> {
            Button left = new Button("left");
            Button right = new Button("right");
            RXOverlayPane leftPane = new RXOverlayPane(new StackPane(left));
            RXOverlayPane rightPane = new RXOverlayPane(new StackPane(right));
            new Scene(new HBox(leftPane, rightPane), 400.0, 300.0);
            RXDialog<ButtonType> leftDialog = dialog();
            RXDialog<ButtonType> rightDialog = dialog();
            leftDialog.show(left);
            rightDialog.show(right);
            assertTrue(leftDialog.isShowing());
            assertTrue(rightDialog.isShowing());
            assertSame(leftPane, leftDialog.getParent().getParent());
            assertSame(rightPane, rightDialog.getParent().getParent());

            RXSnackbars.show(left, "left");
            assertTrue(RXSnackbars.hostFor(left).isPresent());
            assertTrue(RXSnackbars.hostFor(right).isEmpty(), "the other pane has no host yet");
        });
    }

    @Test
    public void aDialogStillClosingInOnePaneShowsInAnother() throws Exception {
        onFx(() -> {
            Button left = new Button("left");
            Button right = new Button("right");
            RXOverlayPane leftPane = new RXOverlayPane(new StackPane(left));
            RXOverlayPane rightPane = new RXOverlayPane(new StackPane(right));
            new Scene(new HBox(leftPane, rightPane), 400.0, 300.0);
            RXDialog<ButtonType> dialog = dialog();
            AtomicInteger hidden = new AtomicInteger();
            dialog.addEventHandler(RXDialogEvent.HIDDEN, event -> hidden.incrementAndGet());
            dialog.show(left);
            leftPane.applyCss();
            leftPane.layout();
            dialog.setAnimated(true);
            dialog.close();

            dialog.setAnimated(false);
            dialog.show(right);
            assertEquals(1, hidden.get(), "the close in the first pane is settled");
            assertTrue(dialog.isShowing());
            assertSame(rightPane, dialog.getParent().getParent());
        });
    }

    @Test
    public void aNestedPaneKeepsItsRequestsUnlessTheOwnerIsOutside() throws Exception {
        onFx(() -> {
            Label inside = new Label("inside");
            RXOverlayPane inner = new RXOverlayPane(inside);
            RXOverlayPane outer = new RXOverlayPane(new StackPane(inner));
            new Scene(outer, 400.0, 300.0);

            RXDialog<ButtonType> kept = dialog();
            kept.show(inside);
            assertSame(inner, kept.getParent().getParent());

            RXDialog<ButtonType> lifted = dialog();
            lifted.show(RXOverlayPane.findOutermost(inside).orElseThrow());
            assertSame(outer, lifted.getParent().getParent());
        });
    }

    // ==================== Focus after a dialog closes ====================

    @Test
    public void aClosingDialogLeavesFocusThatMovedOutsideItsPane() throws Exception {
        onFx(() -> {
            Button left = new Button("left");
            Button right = new Button("right");
            RXOverlayPane leftPane = new RXOverlayPane(new StackPane(left));
            RXOverlayPane rightPane = new RXOverlayPane(new StackPane(right));
            Scene scene = new Scene(new HBox(leftPane, rightPane), 400.0, 300.0);

            left.requestFocus();
            RXDialog<ButtonType> dialog = dialog();
            dialog.show(left);
            assertSame(dialog, dialogAround(scene.getFocusOwner()), "a modal dialog takes focus");
            right.requestFocus();
            dialog.close();
            assertSame(right, scene.getFocusOwner());

            left.requestFocus();
            dialog.show(left);
            dialog.close();
            assertSame(left, scene.getFocusOwner(), "focus still in the dialog goes back where it came from");
        });
    }

    @Test
    public void closingStackedDialogsTogetherReturnsFocusToWhereItCameFrom() throws Exception {
        onFx(() -> {
            Button owner = new Button("owner");
            RXOverlayPane pane = new RXOverlayPane(new VBox(new Button("other"), owner));
            Scene scene = new Scene(pane, 400.0, 300.0);
            owner.requestFocus();
            RXDialog<ButtonType> below = dialog();
            RXDialog<ButtonType> above = dialog();
            below.show(owner);
            above.show(owner);
            assertSame(above, dialogAround(scene.getFocusOwner()));

            below.close();
            above.close();
            assertSame(owner, scene.getFocusOwner());
        });
    }

    @Test
    public void focusInASubSceneOfTheDialogGoesBackWhereItCameFrom() throws Exception {
        onFx(() -> {
            Button owner = new Button("owner");
            RXOverlayPane pane = new RXOverlayPane(new VBox(new Button("other"), owner));
            Scene scene = new Scene(pane, 400.0, 300.0);
            owner.requestFocus();
            Button inSubScene = new Button("in a sub-scene");
            RXDialog<ButtonType> dialog = dialog();
            dialog.setContent(new SubScene(new StackPane(inSubScene), 200.0, 60.0));
            dialog.show(owner);
            inSubScene.requestFocus();
            assertSame(inSubScene, scene.getFocusOwner());

            dialog.close();
            assertSame(owner, scene.getFocusOwner());
        });
    }

    // ==================== FXML ====================

    @Test
    public void fxmlPutsTheChildInTheContentSlot() throws Exception {
        onFx(() -> {
            RXOverlayPane pane = load("""
                    <?xml version="1.0" encoding="UTF-8"?>
                    <?import io.github.leewyatt.rxcontrols.RXOverlayPane?>
                    <?import javafx.scene.control.Label?>
                    <RXOverlayPane xmlns="http://javafx.com/javafx/17">
                        <Label text="page"/>
                    </RXOverlayPane>
                    """);
            Label page = assertInstanceOf(Label.class, pane.getContent());
            assertEquals("page", page.getText());
            assertEquals(List.of(page), pane.getChildrenUnmodifiable());
        });
    }

    // ==================== Helpers ====================

    // A window whose root is a pane, a popup shown for a node of that window, and
    // a popup shown for the window only, whose content is a pane of its own.
    private record Windows(Stage stage, RXOverlayPane rootPane, VBox page, Popup popup, Button inPopup,
                           Popup wrappedPopup, Button inWrappedPopup, RXOverlayPane popupPane) {
    }

    private static Windows showWindows() {
        Button owner = new Button("owner");
        VBox page = new VBox(owner);
        RXOverlayPane rootPane = new RXOverlayPane(page);
        Stage stage = new Stage();
        stage.setScene(new Scene(rootPane, 320.0, 220.0));
        stage.show();

        Button inPopup = new Button("in a popup");
        Popup popup = new Popup();
        popup.getContent().add(inPopup);
        popup.show(owner, 120.0, 160.0);

        Button inWrappedPopup = new Button("in a wrapped popup");
        RXOverlayPane popupPane = new RXOverlayPane(new StackPane(inWrappedPopup));
        Popup wrappedPopup = new Popup();
        wrappedPopup.getContent().add(popupPane);
        wrappedPopup.show(stage, 120.0, 210.0);
        return new Windows(stage, rootPane, page, popup, inPopup, wrappedPopup, inWrappedPopup, popupPane);
    }

    private static void hide(Windows windows) {
        if (windows != null) {
            windows.popup().hide();
            windows.wrappedPopup().hide();
            windows.stage().hide();
        }
    }

    private static RXDialog<ButtonType> dialog() {
        RXDialog<ButtonType> dialog = new RXDialog<>();
        dialog.setAnimated(false);
        dialog.getButtonTypes().setAll(ButtonType.OK);
        return dialog;
    }

    private static RXDialog<?> dialogAround(Node node) {
        for (Node ancestor = node; ancestor != null; ancestor = ancestor.getParent()) {
            if (ancestor instanceof RXDialog<?> dialog) {
                return dialog;
            }
        }
        return null;
    }

    private static void permute(List<Integer> items, int from, List<List<Integer>> out) {
        if (from == items.size()) {
            out.add(List.copyOf(items));
            return;
        }
        for (int i = from; i < items.size(); i++) {
            Collections.swap(items, from, i);
            permute(items, from + 1, out);
            Collections.swap(items, from, i);
        }
    }

    private static List<String> kinds(Parent parent) {
        return parent.getChildrenUnmodifiable().stream()
                .map(child -> child.getClass().getSimpleName())
                .toList();
    }

    private static List<Canvas> canvases(RXOverlayPane pane) {
        Node layer = pane.lookup(".burst-layer");
        if (layer == null) {
            return List.of();
        }
        return ((Parent) layer).getChildrenUnmodifiable().stream()
                .filter(Canvas.class::isInstance)
                .map(Canvas.class::cast)
                .toList();
    }

    private static void assertBounds(Node overlay, double width, double height, String message) {
        assertEquals(0.0, overlay.getLayoutX(), message);
        assertEquals(0.0, overlay.getLayoutY(), message);
        assertEquals(width, overlay.getLayoutBounds().getWidth(), message);
        assertEquals(height, overlay.getLayoutBounds().getHeight(), message);
    }

    private static Color centerPixel(Node node) {
        WritableImage image = node.snapshot(new SnapshotParameters(), null);
        return image.getPixelReader().getColor((int) image.getWidth() / 2, (int) image.getHeight() / 2);
    }

    private static RXOverlayPane load(String fxml) {
        try {
            return new FXMLLoader().load(new ByteArrayInputStream(fxml.getBytes(StandardCharsets.UTF_8)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void onFx(Runnable body) throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                body.run();
            } catch (Throwable t) {
                failure.set(t);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(20, TimeUnit.SECONDS)) {
            throw new AssertionError("FX thread did not run the test body");
        }
        if (failure.get() != null) {
            throw new AssertionError(failure.get());
        }
    }
}
