package io.github.leewyatt.rxcontrols;

import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.css.PseudoClass;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.Region;
import javafx.scene.shape.Rectangle;
import javafx.util.StringConverter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.Function;
import java.util.stream.IntStream;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.TransferTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;

/** Checks live layout changes, header content and cell customization. */
class RXTransferViewStyleTest {

    @BeforeAll
    static void start() throws InterruptedException {
        PulseTestSupport.startToolkit();
    }

    @Test
    void orientationFollowsCssUnlessBoundAndKeepsTheSameEditingContext() throws Exception {
        runFx(() -> {
            var page = members();
            page.left.setText("Design");
            page.allSource.fire();
            page.view.setStyle("-fx-orientation: vertical;");
            page.layout();
            assertEquals(Orientation.VERTICAL, page.view.getOrientation());
            assertTrue(page.source.localToScene(0, page.source.getHeight()).getY()
                    < page.target.localToScene(0, 0).getY());
            var orientation = new SimpleObjectProperty<>(Orientation.HORIZONTAL);
            page.view.orientationProperty().bind(orientation);
            page.layout();
            assertTrue(page.source.localToScene(page.source.getWidth(), 0).getX()
                    < page.target.localToScene(0, 0).getX());
            orientation.set(null);
            page.layout();
            assertNull(page.view.getOrientation());
            assertTrue(page.view.getPseudoClassStates().contains(PseudoClass.getPseudoClass("horizontal")));
            assertEquals("Design", page.left.getText());
            assertEquals(List.of(0, 2), page.source.getSelectionModel().getSelectedIndices());
            assertEquals(ASSIGNED, page.view.getTargetKeys());
        });
    }

    @Test
    void symmetricToolbarsAndHeaderTogglesKeepListEdgesAligned() throws Exception {
        runFx(() -> {
            var page = members();
            var buttons = page.view.lookupAll(".actions > .rx-button");
            assertEquals(12, buttons.size());
            for (var node : buttons) {
                var button = (RXButton) node;
                assertTrue(button.getText().isEmpty());
                assertFalse(button.getAccessibleText().isBlank());
                assertNull(button.getTooltip());
                assertEquals(button.getWidth(), button.getHeight(), 1);
                assertNotNull(button.getGraphic().lookup(".icon"));
            }
            double initial = page.source.getWidth();
            assertEquals(initial, page.target.getWidth(), 1);
            page.view.setSourceReorderable(false);
            page.layout();
            assertTrue(page.source.getWidth() > initial);
            page.view.setSourceHeaderText("");
            page.view.setSelectAllEnabled(false);
            page.view.setSearchable(false);
            page.layout();
            assertEquals(page.source.getWidth(), page.target.getWidth(), 1);
            assertEquals(page.source.getHeight(), page.target.getHeight(), 1);
            assertEquals(page.source.localToScene(0, 0).getY(), page.target.localToScene(0, 0).getY(), 1);
            assertEquals(0, page.add.getGraphic().getRotate());
            page.view.setOrientation(Orientation.VERTICAL);
            page.layout();
            assertEquals(90, page.add.getGraphic().getRotate());
            assertEquals(-90, page.removeAll.getGraphic().getRotate());
        });
    }

    @Test
    void actionGroupsKeepTheirFullSizeAtMinimumSize() throws Exception {
        runFx(() -> {
            var page = members();
            var view = page.view;
            for (Orientation orientation : Orientation.values()) {
                view.setOrientation(orientation);
                page.layout();
                view.getScene().getRoot().resize(view.minWidth(-1), view.minHeight(-1));
                page.layout();
                var groups = view.lookupAll(".actions");
                assertEquals(3, groups.size());
                for (var group : groups) {
                    assertTrue(group.getLayoutBounds().getWidth() >= group.prefWidth(-1) - 1);
                    assertTrue(group.getLayoutBounds().getHeight() >= group.prefHeight(-1) - 1);
                }
            }
        });
    }

    @Test
    void orderButtonsStayBesideTheirOwnList() throws Exception {
        runFx(() -> {
            var page = fields();
            page.target.getSelectionModel().select(1);
            page.up.requestFocus();
            for (Orientation orientation : List.of(Orientation.HORIZONTAL, Orientation.VERTICAL, Orientation.HORIZONTAL)) {
                page.view.setOrientation(orientation);
                page.layout();
                assertSame(page.up, page.view.getScene().getFocusOwner());
                var sourceList = bounds(page.source.getParent());
                var targetList = bounds(page.target.getParent());
                var sourceButtons = buttonBounds(page.view.lookup(".source > .actions"));
                var targetButtons = buttonBounds(page.view.lookup(".target > .actions"));
                assertTrue(sourceButtons.getMaxX() < sourceList.getMinX());
                if (orientation == Orientation.VERTICAL) {
                    assertTrue(targetButtons.getMaxX() < targetList.getMinX());
                    assertEquals(sourceList.getMinX(), targetList.getMinX(), 1);
                } else {
                    assertTrue(targetButtons.getMinX() > targetList.getMaxX());
                }
                assertEquals(sourceList.getWidth(), targetList.getWidth(), 1);
                assertEquals(sourceList.getHeight(), targetList.getHeight(), 1);
            }
        });
    }

    @Test
    void actionButtonsAreCenteredUntilCssAlignsThem() throws Exception {
        runFx(() -> {
            var page = members();
            var order = page.view.lookup(".source > .actions");
            var transfer = page.view.lookup(".container > .actions");
            for (Orientation orientation : Orientation.values()) {
                page.view.setOrientation(orientation);
                order.setStyle("");
                transfer.setStyle("");
                page.layout();
                var list = bounds(page.source.getParent());
                var whole = bounds(page.view);
                assertEquals(list.getCenterY(), buttonBounds(order).getCenterY(), 1);
                if (orientation == Orientation.VERTICAL) {
                    assertEquals(whole.getCenterX(), buttonBounds(transfer).getCenterX(), 1);
                } else {
                    assertEquals(list.getCenterY(), buttonBounds(transfer).getCenterY(), 1);
                }
                order.setStyle("-fx-alignment: top-right;");
                transfer.setStyle("-fx-alignment: top-right;");
                page.layout();
                assertEquals(list.getMinY(), buttonBounds(order).getMinY(), 1);
                if (orientation == Orientation.VERTICAL) {
                    assertEquals(whole.getMaxX(), buttonBounds(transfer).getMaxX(), 1);
                } else {
                    assertEquals(list.getMinY(), buttonBounds(transfer).getMinY(), 1);
                }
            }
        });
    }

    private static Bounds bounds(Node node) {
        return node.localToScene(node.getLayoutBounds());
    }

    private static Bounds buttonBounds(Node group) {
        var buttons = ((Parent) group).getChildrenUnmodifiable();
        var first = bounds(buttons.get(0));
        var last = bounds(buttons.get(buttons.size() - 1));
        return new BoundingBox(first.getMinX(), first.getMinY(),
                last.getMaxX() - first.getMinX(), last.getMaxY() - first.getMinY());
    }

    @Test
    void listsFillTheirPanelsBelowTheHeaderWithOrWithoutSearch() throws Exception {
        runFx(() -> {
            var page = fields();
            for (boolean searchable : List.of(true, false)) {
                page.view.setSearchable(searchable);
                page.layout();
                for (var list : List.of(page.source, page.target)) {
                    var panel = (Region) list.getParent();
                    var header = (Region) panel.lookup(".header");
                    assertEquals(Insets.EMPTY, panel.getPadding());
                    assertEquals(Insets.EMPTY, list.getPadding());
                    assertEquals(header.getBoundsInParent().getMaxY(), list.getLayoutY(), 1);
                    assertEquals(panel.getInsets().getLeft(), list.getLayoutX(), 1);
                    assertEquals(panel.getWidth() - panel.getInsets().getRight(), list.getBoundsInParent().getMaxX(), 1);
                    assertEquals(panel.getHeight() - panel.getInsets().getBottom(), list.getBoundsInParent().getMaxY(), 1);
                    assertTrue(header.getInsets().getBottom() > header.getPadding().getBottom());
                    assertEquals(Insets.EMPTY, list.getInsets());
                }
            }
        });
    }

    @Test
    void adjacentSelectedRowsHaveSquareCorners() throws Exception {
        runFx(() -> {
            var page = fields();
            page.source.getSelectionModel().selectIndices(0, 1);
            page.layout();
            var cell = first(page.source);
            assertTrue(cell.isSelected());
            assertEquals(CornerRadii.EMPTY, cell.getBackground().getFills().get(0).getRadii());
        });
    }

    @Test
    void headerGraphicsCanStandAloneAndOnlySizeTheirOwnSide() throws Exception {
        runFx(() -> {
            var page = fields();
            var source = (Label) page.view.lookup(".source > .content > .header > .heading > .title");
            var target = (Label) page.view.lookup(".target > .content > .header > .heading > .title");
            page.layout();
            double plain = page.target.getLayoutY();
            var icon = new Rectangle(48, 48);
            var graphic = new SimpleObjectProperty<Node>(icon);
            page.view.sourceHeaderGraphicProperty().bind(graphic);
            for (Orientation orientation : Orientation.values()) {
                page.view.setOrientation(orientation);
                page.layout();
                assertTrue(page.source.getLayoutY() > plain);
                assertEquals(plain, page.target.getLayoutY(), 1);
            }
            page.view.setSourceHeaderText("");
            page.layout();
            assertSame(icon, source.getGraphic());
            assertTrue(source.getText().isEmpty());
            assertTrue(source.isManaged());
            assertFalse(page.source.getAccessibleText().isBlank());
            assertNull(target.getGraphic());

            graphic.set(null);
            page.view.setTargetHeaderGraphic(icon);
            page.layout();
            assertFalse(source.isManaged());
            assertSame(icon, target.getGraphic());
            page.view.setSkin(null);
            assertNull(icon.getParent());
            assertNull(target.getGraphic());
        });
    }

    @Test
    void listsFillBothPanelsWhenAllHeaderContentIsHidden() throws Exception {
        runFx(() -> {
            var page = fields();
            page.view.setSelectAllEnabled(false);
            page.view.setSummaryVisible(false);
            page.view.setSourceHeaderText("");
            page.view.setTargetHeaderText("");
            page.view.setSearchable(false);
            page.layout();
            for (var list : List.of(page.source, page.target)) {
                var panel = (Region) list.getParent();
                assertFalse(panel.lookup(".header").isManaged());
                assertEquals(panel.getInsets().getTop(), list.getLayoutY() + list.getInsets().getTop());
            }
        });
    }

    @Test
    void hiddenSummariesReleaseTitleSpaceAndKeepCountingMatches() throws Exception {
        runFx(() -> {
            var page = members();
            var visible = new SimpleBooleanProperty(true);
            page.view.summaryVisibleProperty().bind(visible);
            page.view.setSourceHeaderText("Available members of the engineering department");
            page.left.setText("Design");
            page.layout();
            var title = (Label) page.view.lookup(".source > .content > .header > .heading > .title");
            var source = (Label) page.view.lookup(".source > .content > .header > .heading > .summary");
            var target = (Label) page.view.lookup(".target > .content > .header > .heading > .summary");
            double width = title.getWidth();
            visible.set(false);
            page.layout();
            assertFalse(source.isVisible());
            assertFalse(target.isVisible());
            assertFalse(source.isManaged());
            assertFalse(target.isManaged());
            assertTrue(title.getWidth() > width);
            page.allSource.fire();
            visible.set(true);
            page.layout();
            assertTrue(source.isManaged());
            assertTrue(target.isVisible());
            assertEquals("2 / 2", source.getText());
            assertEquals("0 / 1", target.getText());
            assertEquals("Design", page.left.getText());
            assertEquals(ASSIGNED, page.view.getTargetKeys());
        });
    }

    @Test
    void longHeaderTruncatesBeforeTheCount() throws Exception {
        runFx(() -> {
            var page = members();
            page.view.setSourceHeaderText("Available members of the engineering department");
            page.layout();
            Label title = (Label) page.view.lookup(".source > .content > .header > .heading > .title");
            Label summary = (Label) page.view.lookup(".source > .content > .header > .heading > .summary");
            assertTrue(title.getWidth() < title.prefWidth(-1));
            assertNull(title.getTooltip());
            assertNull(summary.getTooltip());
            assertNull(page.allSource.getTooltip());
            assertEquals(summary.prefWidth(-1), summary.getWidth(), 1);
            assertEquals(page.source.getWidth(), page.target.getWidth(), 1);
        });
    }

    @Test
    void selectAllDoesNotResizeTheListsWhenTheCountGrowsToFiveDigits() throws Exception {
        runFx(() -> {
            var view = new RXTransferView<String, String>(Function.identity());
            view.load(IntStream.range(0, 10_000).mapToObj(Integer::toString).toList(), List.of());
            var page = new TransferTestSupport<>(view);
            double preferred = view.prefWidth(-1);
            double width = page.source.getWidth();
            for (var button : List.of(page.allSource, page.add, page.allTarget)) {
                button.fire();
                page.layout();
                assertEquals(preferred, view.prefWidth(-1), 1);
                assertEquals(width, page.source.getWidth(), 1);
            }
            assertEquals(10_000, page.target.getSelectionModel().getSelectedIndices().size());
        });
    }

    @Test
    void nullAndEmptyTitlesHideTheTextAndKeepTheListsAccessible() throws Exception {
        runFx(() -> {
            var page = fields();
            var source = (Label) page.view.lookup(".source > .content > .header > .heading > .title");
            var target = (Label) page.view.lookup(".target > .content > .header > .heading > .title");
            assertFalse(source.getText().isEmpty());
            assertFalse(target.getText().isEmpty());
            var text = new SimpleStringProperty();
            page.view.sourceHeaderTextProperty().bind(text);
            page.view.setTargetHeaderText("");
            assertNull(source.getText());
            assertEquals("", target.getText());
            assertFalse(source.isManaged());
            assertFalse(target.isManaged());
            assertFalse(page.source.getAccessibleText().isBlank());
            assertFalse(page.target.getAccessibleText().isBlank());
            text.set("Available fields");
            assertTrue(source.isManaged());
            assertEquals(text.get(), source.getText());
            assertEquals(text.get(), page.source.getAccessibleText());
            page.view.setTargetHeaderText(null);
            page.view.setTargetHeaderGraphic(new Rectangle(16, 16));
            assertTrue(target.isManaged());
            assertNull(target.getText());
        });
    }

    @Test
    void changingFactoryConverterAndRestrictionsUpdatesReusedCells() throws Exception {
        runFx(() -> {
            var view = new RXTransferView<String, String>(Function.identity());
            view.load(List.of("one", "two"), List.of("two"));
            var page = new TransferTestSupport<>(view);
            assertNull(first(page.source).getTooltip());
            assertNull(first(page.target).getTooltip());
            view.setAddValidator(s -> false);
            view.setCellFactory(side -> side == RXTransferView.Side.SOURCE ? null : new RXListCell<>() {
                @Override
                protected void updateItem(String item, boolean empty) {
                    super.updateItem(item, empty);
                    setText(empty ? null : "Assigned " + primaryText(item));
                    setGraphic(null);
                }
            });
            page.layout();
            assertEquals("one (cannot add)", first(page.source).getText());
            assertEquals("Assigned two", first(page.target).getText());
            view.setAddValidator(null);
            view.setCellFactory(null);
            view.setConverter(new StringConverter<>() {
                @Override
                public String toString(String item) {
                    return item.equals("one") ? "First" : null;
                }

                @Override
                public String fromString(String text) {
                    throw new AssertionError();
                }
            });
            view.setFilterFactory(term -> null);
            page.left.setText("first");
            page.layout();
            assertEquals("First", first(page.source).getText());
            assertFalse(first(page.source).getPseudoClassStates().contains(PseudoClass.getPseudoClass("restricted")));
            assertEquals("", first(page.target).getText());
        });
    }

    private RXListCell<?> first(RXListView<?> list) {
        return (RXListCell<?>) list.lookupAll(".rx-list-cell").stream()
                .filter(node -> node instanceof RXListCell<?> cell && cell.getIndex() == 0)
                .findFirst().orElseThrow();
    }
}
