package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXPageLoader.Result;
import io.github.leewyatt.rxcontrols.RXPagedPane.PaginationSide;
import io.github.leewyatt.rxcontrols.RXStatePane.State;
import io.github.leewyatt.rxcontrols.skins.RXPagedPaneSkin;
import javafx.application.Platform;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.Bounds;
import javafx.geometry.HPos;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests pagination row placement, alignment, slot sizing and skin replacement in an
 * offscreen scene, including a change of skin while a page loads.
 */
public class RXPagedPaneSkinTest {

    private static final double WIDTH = 640.0;
    private static final double HEIGHT = 420.0;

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
        Platform.setImplicitExit(false);
    }

    // ==================== Layout ====================

    @Test
    public void theRowStartsBelowTheContentAndTheGapFollowsItsSide() throws Exception {
        runOnFx(() -> {
            RXPagedPane<String> pane = mounted();
            RXStatePane statePane = pane.getStatePane();
            RXPagination bar = pane.getPagination();
            HBox row = row(pane);
            assertEquals(PaginationSide.BOTTOM, pane.getPaginationSide());
            assertNull(pane.getPaginationLeading());
            assertNull(pane.getPaginationTrailing());
            assertEquals(List.of(statePane, row), pane.getChildrenUnmodifiable());

            assertEquals(0.0, statePane.getLayoutY(), 0.01);
            assertEquals(WIDTH, statePane.getWidth(), 0.01);
            assertEquals(HEIGHT, statePane.getHeight() + row.getHeight(), 0.01);
            assertEquals(statePane.getHeight(), row.getLayoutY(), 0.01);

            // The bar keeps its preferred width and sits at the right by default.
            assertEquals(bar.prefWidth(-1), bar.getWidth(), 1.0);
            assertTrue(bar.getWidth() < WIDTH, "bar width " + bar.getWidth());
            assertEquals(WIDTH, bounds(bar).getMaxX(), 1.0);
            final double gap = 0.666667 * Font.getDefault().getSize();
            assertEquals(gap, bounds(bar).getMinY() - bounds(statePane).getMaxY(), 1.0);
            assertEquals(HEIGHT, bounds(bar).getMaxY(), 1.0);

            pane.setPaginationSide(PaginationSide.TOP);
            relayout(pane);
            assertEquals(List.of(row, statePane), pane.getChildrenUnmodifiable());
            assertEquals(0, bounds(bar).getMinY(), 1.0);
            assertEquals(gap, bounds(statePane).getMinY() - bounds(bar).getMaxY(), 1.0);
            assertEquals(HEIGHT, bounds(statePane).getMaxY(), 1.0);

            pane.setPaginationSide(null);
            relayout(pane);
            assertNull(pane.getPaginationSide());
            assertEquals(gap, bounds(bar).getMinY() - bounds(statePane).getMaxY(), 1.0);
            assertEquals(HEIGHT, bounds(bar).getMaxY(), 1.0);
        });
    }

    @Test
    public void cssRespectsABoundSide() throws Exception {
        runOnFx(() -> {
            RXPagedPane<String> pane = mounted();
            pane.setStyle("-rx-pagination-side: top;");
            relayout(pane);
            assertEquals(PaginationSide.TOP, pane.getPaginationSide());
            assertEquals(0, bounds(pane.getPagination()).getMinY(), 1.0);

            SimpleObjectProperty<PaginationSide> side = new SimpleObjectProperty<>(PaginationSide.BOTTOM);
            pane.paginationSideProperty().bind(side);
            pane.setStyle("-rx-pagination-side: top; -rx-pagination-halignment: left;");
            relayout(pane);
            assertEquals(PaginationSide.BOTTOM, pane.getPaginationSide());
            assertEquals(HPos.LEFT, pane.getPaginationHalignment());
            assertEquals(HEIGHT, bounds(pane.getPagination()).getMaxY(), 1.0);
            side.set(PaginationSide.TOP);
            relayout(pane);
            assertEquals(0, bounds(pane.getPagination()).getMinY(), 1.0);
        });
    }

    @Test
    public void theBarFollowsItsHalignment() throws Exception {
        runOnFx(() -> {
            RXPagedPane<String> pane = mounted();
            RXPagination bar = pane.getPagination();

            pane.setPaginationHalignment(HPos.LEFT);
            relayout(pane);
            assertEquals(0.0, bounds(bar).getMinX(), 1.0);

            pane.setPaginationHalignment(HPos.CENTER);
            relayout(pane);
            assertEquals((WIDTH - bar.getWidth()) / 2.0, bounds(bar).getMinX(), 1.0);

            pane.setPaginationHalignment(null);
            relayout(pane);
            assertEquals(WIDTH, bounds(bar).getMaxX(), 1.0, "null counts as the default");

            pane.setStyle("-rx-pagination-halignment: left;");
            relayout(pane);
            assertEquals(HPos.LEFT, pane.getPaginationHalignment());
            assertEquals(0.0, bounds(bar).getMinX(), 1.0);
            assertTrue(RXPagedPane.getClassCssMetaData().stream()
                    .anyMatch(data -> "-rx-pagination-halignment".equals(data.getProperty())));
        });
    }

    @Test
    public void theBarAlignsInTheRemainingSpaceAndMirrorsWithTheSlots() throws Exception {
        runOnFx(() -> {
            RXPagedPane<String> pane = mounted();
            Region leading = new Region();
            leading.setPrefSize(120, 60);
            Region trailing = new Region();
            trailing.setPrefSize(40, 20);
            pane.setPaginationLeading(leading);
            pane.setPaginationTrailing(trailing);
            relayout(pane);

            RXPagination bar = pane.getPagination();
            double gap = row(pane).getSpacing();
            assertTrue(gap > 0);
            assertEquals(0, bounds(leading).getMinX(), 1.0);
            assertEquals(WIDTH, bounds(trailing).getMaxX(), 1.0);
            assertEquals(bounds(trailing).getMinX() - gap, bounds(bar).getMaxX(), 1.0);
            assertEquals(leading.prefWidth(-1), leading.getWidth(), 1.0);
            assertEquals(trailing.prefWidth(-1), trailing.getWidth(), 1.0);
            assertEquals(bar.prefWidth(-1), bar.getWidth(), 1.0);
            assertEquals(bar.prefHeight(-1), bar.getHeight(), 1.0);
            assertEquals(bounds(leading).getCenterY(), bounds(bar).getCenterY(), 1.0);
            assertEquals(bounds(leading).getCenterY(), bounds(trailing).getCenterY(), 1.0);
            assertEquals(leading.getHeight() + row(pane).getPadding().getTop(), row(pane).getHeight(), 1.0);

            pane.setPaginationHalignment(HPos.LEFT);
            relayout(pane);
            assertEquals(bounds(leading).getMaxX() + gap, bounds(bar).getMinX(), 1.0);

            pane.setPaginationHalignment(HPos.CENTER);
            relayout(pane);
            assertEquals((bounds(leading).getMaxX() + bounds(trailing).getMinX()) / 2,
                    bounds(bar).getCenterX(), 1.0);
            pane.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            relayout(pane);
            assertEquals(WIDTH, bounds(leading).getMaxX(), 1.0);
            assertEquals(0, bounds(trailing).getMinX(), 1.0);
            assertEquals((bounds(trailing).getMaxX() + bounds(leading).getMinX()) / 2,
                    bounds(bar).getCenterX(), 1.0);
        });
    }

    @Test
    public void onlyManagedPartsContributeSizeAndSpacing() throws Exception {
        runOnFx(() -> {
            RXPagedPane<String> pane = mounted();
            RXPagination bar = pane.getPagination();
            double originalWidth = pane.prefWidth(-1);
            Button refresh = new Button("Refresh");
            Button export = new Button("Export");
            SimpleObjectProperty<Node> leading = new SimpleObjectProperty<>(refresh);
            pane.paginationLeadingProperty().bind(leading);
            pane.setPaginationTrailing(export);
            relayout(pane);
            HBox row = row(pane);
            double gap = row.snapSpaceX(row.getSpacing());
            double refreshWidth = row.snapSizeX(refresh.prefWidth(-1));
            double exportWidth = row.snapSizeX(export.prefWidth(-1));
            assertEquals(refreshWidth + originalWidth + exportWidth + 2 * gap, pane.prefWidth(-1), 0.01);
            assertEquals(row.snapSizeX(refresh.minWidth(-1)) + row.snapSizeX(bar.minWidth(-1))
                    + row.snapSizeX(export.minWidth(-1)) + 2 * gap, pane.minWidth(-1), 0.01);

            bar.setManaged(false);
            relayout(pane);
            assertEquals(refreshWidth + exportWidth + gap, pane.prefWidth(-1), 0.01);
            assertEquals(0, bounds(refresh).getMinX(), 1.0);
            assertEquals(WIDTH, bounds(export).getMaxX(), 1.0);

            leading.set(null);
            relayout(pane);
            assertNull(refresh.getParent());
            assertEquals(exportWidth, pane.prefWidth(-1), 0.01);
            assertEquals(WIDTH, bounds(export).getMaxX(), 1.0);

            export.setManaged(false);
            relayout(pane);
            assertFalse(row.isManaged());
            assertEquals(HEIGHT, pane.getStatePane().getHeight(), 1.0);
            bar.setManaged(true);
            relayout(pane);
            assertEquals(originalWidth, pane.prefWidth(-1), 1.0);
            assertEquals(WIDTH, bounds(bar).getMaxX(), 1.0);
            export.setManaged(true);
            relayout(pane);
            assertEquals(bounds(export).getMinX() - gap, bounds(bar).getMaxX(), 1.0);
        });
    }

    @Test
    public void aWrappingSlotIsMeasuredAtTheWidthLeftByTheBar() throws Exception {
        runOnFx(() -> {
            RXPagedPane<String> pane = mounted();
            RXPagination bar = pane.getPagination();
            FlowPane actions = new FlowPane(4, 4);
            actions.setPrefWrapLength(WIDTH);
            for (int index = 0; index < 6; index++) {
                Region action = new Region();
                action.setPrefSize(90, 36);
                actions.getChildren().add(action);
            }
            pane.setPaginationLeading(actions);
            relayout(pane);

            assertEquals(Orientation.HORIZONTAL, pane.getContentBias());
            assertTrue(actions.getWidth() < actions.prefWidth(-1));
            assertTrue(actions.getHeight() > actions.prefHeight(-1));
            assertEquals(actions.prefHeight(actions.getWidth()), actions.getHeight(), 1.0);
            assertTrue(bounds(actions).getMaxX() < bounds(bar).getMinX());
            assertEquals(WIDTH, bounds(bar).getMaxX(), 1.0);
            assertEquals(pane.getStatePane().prefHeight(WIDTH) + row(pane).getHeight(),
                    pane.prefHeight(WIDTH), 1.0);
            actions.setManaged(false);
            relayout(pane);
            assertNull(pane.getContentBias());
            assertEquals(bar.prefWidth(-1), pane.prefWidth(-1), 1.0);
        });
    }

    @ParameterizedTest(name = "Vertical actions at the minimum size, leading={0}")
    @ValueSource(booleans = {true, false})
    public void verticalActionsFitBesideTheBarAtTheMinimumSize(boolean leading) throws Exception {
        runOnFx(() -> {
            RXPagedPane<String> pane = mounted();
            pane.getStatePane().setMinHeight(160);
            final double actionHeight = 36;
            FlowPane actions = new FlowPane(Orientation.VERTICAL, 4, 4);
            actions.setPrefWrapLength(2 * actionHeight + actions.getVgap());
            for (int index = 0; index < 4; index++) {
                Region action = new Region();
                action.setPrefSize(80, actionHeight);
                actions.getChildren().add(action);
            }
            Region other = new Region();
            other.setMinWidth(50);
            other.setPrefSize(140, 120);
            pane.setPaginationLeading(leading ? actions : other);
            pane.setPaginationTrailing(leading ? other : actions);

            for (PaginationSide side : PaginationSide.values()) {
                pane.setPaginationSide(side);
                relayout(pane);
                double height = pane.minHeight(-1);
                pane.getScene().getRoot().resize(pane.minWidth(height), height);
                relayout(pane);

                assertFalse(bounds(actions).intersects(bounds(pane.getPagination())));
                assertTrue(bounds(row(pane)).contains(bounds(actions)));
                assertEquals(actions.prefHeight(-1), actions.getHeight(), 1.0);
                assertTrue(other.getHeight() < other.prefHeight(-1));
            }
        });
    }

    @Test
    public void aBarThatIsNotManagedLeavesItsSpaceToTheContent() throws Exception {
        runOnFx(() -> {
            RXPagedPane<String> pane = mounted();
            pane.getPagination().setManaged(false);
            relayout(pane);
            assertEquals(HEIGHT, pane.getStatePane().getHeight(), 0.01);
        });
    }

    @Test
    public void thePaneAsksForTheSizeOfItsParts() throws Exception {
        runOnFx(() -> {
            RXPagedPane<String> pane = mounted();
            RXStatePane statePane = pane.getStatePane();
            RXPagination bar = pane.getPagination();
            double gap = row(pane).getPadding().getTop();
            assertEquals(statePane.prefHeight(-1) + bar.getHeight() + gap, pane.prefHeight(-1), 1.0);
            assertEquals(Math.max(statePane.prefWidth(-1), bar.prefWidth(-1)), pane.prefWidth(-1), 1.0);
            assertEquals(statePane.minHeight(-1) + bar.minHeight(-1) + gap, pane.minHeight(-1), 1.0);
            assertEquals(Math.max(statePane.minWidth(-1), bar.minWidth(-1)), pane.minWidth(-1), 1.0);
        });
    }

    @Test
    public void contentWhoseHeightFollowsItsWidthStaysAboveTheBar() throws Exception {
        runOnFx(() -> {
            // Cards in a flow: at the width the pane is given they wrap into more rows than at
            // their preferred width.
            FlowPane cards = new FlowPane(5.0, 5.0);
            for (int i = 0; i < 10; i++) {
                Region card = new Region();
                card.setPrefSize(80.0, 40.0);
                cards.getChildren().add(card);
            }
            RXPagedPane<String> pane = new RXPagedPane<>();
            pane.setContent(cards);
            VBox root = new VBox(pane);
            new Scene(root, 275.0, 550.0);
            root.applyCss();
            root.layout();

            assertEquals(Orientation.HORIZONTAL, pane.getContentBias());
            Region last = (Region) cards.getChildren().get(cards.getChildren().size() - 1);
            double cardsBottom = last.localToScene(last.getLayoutBounds()).getMaxY();
            RXPagination bar = pane.getPagination();
            double barTop = bar.localToScene(bar.getLayoutBounds()).getMinY();
            assertTrue(cardsBottom <= barTop + 0.5, "last card ends at " + cardsBottom + ", bar starts at " + barTop);
        });
    }

    // ==================== Another skin ====================

    @Test
    public void anotherSkinShowsTheSameViewWithoutLoadingAgain() throws Exception {
        List<CompletableFuture<Result<String>>> futures = new ArrayList<>();
        AtomicReference<RXPagedPane<String>> mounted = new AtomicReference<>();
        runOnFx(() -> {
            RXPagedPane<String> pane = mounted();
            pane.setPageFactory(request -> {
                CompletableFuture<Result<String>> future = new CompletableFuture<>();
                futures.add(future);
                return future;
            });
            mounted.set(pane);
        });
        RXPagedPane<String> pane = mounted.get();
        runOnFx(() -> futures.get(0).completeExceptionally(new IllegalStateException("offline")));
        flush();
        // A retry is running: the error view is under the overlay.
        runOnFx(pane::reload);
        runOnFx(() -> {
            assertEquals(State.ERROR, pane.getStatePane().getState());
            assertTrue(pane.getStatePane().isLoading());

            Button refresh = new Button("Refresh");
            refresh.setOnAction(event -> pane.reload());
            pane.setPaginationLeading(refresh);
            pane.setPaginationSide(PaginationSide.TOP);
            HBox oldRow = row(pane);
            pane.setSkin(new RXPagedPaneSkin(pane) { });
            relayout(pane);
            assertNull(oldRow.getParent());
            assertEquals(List.of(row(pane), pane.getStatePane()), pane.getChildrenUnmodifiable(),
                    "the old skin gave the nodes back and the new one took them");
            assertSame(row(pane), refresh.getParent().getParent());
            assertSame(row(pane), pane.getPagination().getParent().getParent());
            assertFalse(refresh.isDisabled());
            assertEquals(State.ERROR, pane.getStatePane().getState(), "the view is the pane's, not the skin's");
            assertTrue(pane.getStatePane().isLoading());
            assertEquals(2, futures.size(), "another skin does not load again");
            assertEquals(HEIGHT, pane.getStatePane().getHeight() + row(pane).getHeight(), 0.01);
        });
        runOnFx(() -> futures.get(1).complete(new Result<>(List.of("a"), 30)));
        flush();
        runOnFx(() -> {
            assertEquals(State.CONTENT, pane.getStatePane().getState());
            ((Button) pane.getPaginationLeading()).fire();
            assertEquals(3, futures.size(), "refresh fires once after changing skins");
            futures.get(2).complete(new Result<>(List.of("b"), 30));
        });
    }

    // setSkin ignores a second skin of the installed class.
    @Test
    public void aSkinThatIsNeverInstalledLeavesTheNodesWhereTheyAre() throws Exception {
        runOnFx(() -> {
            RXPagedPane<String> pane = mounted();
            Button action = new Button("Action");
            pane.setPaginationTrailing(action);
            HBox installed = row(pane);
            RXPagedPaneSkin spare = new RXPagedPaneSkin(pane);
            pane.setSkin(spare);
            relayout(pane);
            assertTrue(pane.getSkin() != spare);
            assertEquals(List.of(pane.getStatePane(), installed), pane.getChildrenUnmodifiable());
            assertSame(installed, action.getParent().getParent());
            assertSame(installed, pane.getPagination().getParent().getParent());
            assertSame(pane, pane.getStatePane().getParent());
            pane.setSkin(null);
            assertNull(action.getParent());
            assertNull(pane.getPagination().getParent());
            Button replacement = new Button("Replacement");
            pane.setPaginationTrailing(replacement);
            assertNull(replacement.getParent());
        });
    }

    // ==================== Helpers ====================

    private static HBox row(RXPagedPane<?> pane) {
        return (HBox) pane.lookup(".pagination-row");
    }

    private static Bounds bounds(Node node) {
        return node.localToScene(node.getLayoutBounds());
    }

    private static RXPagedPane<String> mounted() {
        RXPagedPane<String> pane = new RXPagedPane<>();
        pane.setContent(new Region());
        pane.getModel().setTotalItems(200);
        new Scene(new StackPane(pane), WIDTH, HEIGHT);
        relayout(pane);
        return pane;
    }

    private static void relayout(RXPagedPane<?> pane) {
        pane.getScene().getRoot().applyCss();
        pane.getScene().getRoot().layout();
    }

    private static void flush() throws Exception {
        for (int hop = 0; hop < 4; hop++) {
            runOnFx(() -> { });
        }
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
            throw new AssertionError("FX task timed out");
        }
        if (error.get() instanceof AssertionError assertion) {
            throw assertion;
        }
        if (error.get() != null) {
            throw new AssertionError(error.get());
        }
    }
}
