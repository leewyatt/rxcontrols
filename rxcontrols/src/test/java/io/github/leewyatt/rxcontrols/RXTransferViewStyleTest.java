package io.github.leewyatt.rxcontrols;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.ObservableList;
import javafx.css.PseudoClass;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;
import javafx.util.StringConverter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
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
            TransferTestSupport<Member> page = fixedOrderMembers();
            page.left.setText("Design");
            page.allSource.fire();
            page.view.setStyle("-fx-orientation: vertical;");
            page.layout();
            assertEquals(Orientation.VERTICAL, page.view.getOrientation());
            assertTrue(page.source.localToScene(0, page.source.getHeight()).getY()
                    < page.target.localToScene(0, 0).getY());
            ObjectProperty<Orientation> orientation = new SimpleObjectProperty<>(Orientation.HORIZONTAL);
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
            TransferTestSupport<Member> page = members();
            Set<Node> buttons = page.view.lookupAll(".actions > .rx-button");
            assertEquals(12, buttons.size());
            for (Node node : buttons) {
                RXButton button = (RXButton) node;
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
            TransferTestSupport<Member> page = members();
            RXTransferView<Member, String> view = page.view;
            for (Orientation orientation : Orientation.values()) {
                view.setOrientation(orientation);
                page.layout();
                view.getScene().getRoot().resize(view.minWidth(-1), view.minHeight(-1));
                page.layout();
                Set<Node> groups = view.lookupAll(".actions");
                assertEquals(3, groups.size());
                for (Node group : groups) {
                    assertTrue(group.getLayoutBounds().getWidth() >= group.prefWidth(-1) - 1);
                    assertTrue(group.getLayoutBounds().getHeight() >= group.prefHeight(-1) - 1);
                }
            }
        });
    }

    @Test
    void orderButtonsStayBesideTheirOwnList() throws Exception {
        runFx(() -> {
            TransferTestSupport<String> page = fields();
            page.target.getSelectionModel().select(1);
            page.up.requestFocus();
            for (Orientation orientation : List.of(Orientation.HORIZONTAL, Orientation.VERTICAL, Orientation.HORIZONTAL)) {
                page.view.setOrientation(orientation);
                page.layout();
                assertSame(page.up, page.view.getScene().getFocusOwner());
                Bounds sourceList = bounds(page.source.getParent());
                Bounds targetList = bounds(page.target.getParent());
                Bounds sourceButtons = buttonBounds(page.view.lookup(".source > .actions"));
                Bounds targetButtons = buttonBounds(page.view.lookup(".target > .actions"));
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
            TransferTestSupport<Member> page = members();
            Node order = page.view.lookup(".source > .actions");
            Node transfer = page.view.lookup(".container > .actions");
            for (Orientation orientation : Orientation.values()) {
                page.view.setOrientation(orientation);
                order.setStyle("");
                transfer.setStyle("");
                page.layout();
                Bounds list = bounds(page.source.getParent());
                Bounds whole = bounds(page.view.lookup(".container"));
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
        ObservableList<Node> buttons = ((Parent) group).getChildrenUnmodifiable();
        Bounds first = bounds(buttons.get(0));
        Bounds last = bounds(buttons.get(buttons.size() - 1));
        return new BoundingBox(first.getMinX(), first.getMinY(),
                last.getMaxX() - first.getMinX(), last.getMaxY() - first.getMinY());
    }

    @Test
    void bothSearchFieldsShowALeadingIcon() throws Exception {
        runFx(() -> {
            TransferTestSupport<String> page = fields();
            for (RXTextField field : List.of(page.left, page.right)) {
                Region icon = assertInstanceOf(Region.class, field.lookup(".leading-slot > .search-icon"));
                assertNotNull(icon.getShape());
                assertTrue(icon.getWidth() > 0);
            }
        });
    }

    @Test
    void listsFillTheirPanelsBelowTheHeaderWithOrWithoutSearch() throws Exception {
        runFx(() -> {
            TransferTestSupport<String> page = fields();
            for (boolean searchable : List.of(true, false)) {
                page.view.setSearchable(searchable);
                page.layout();
                for (RXListView<String> list : List.of(page.source, page.target)) {
                    Region panel = (Region) list.getParent();
                    Region header = (Region) panel.lookup(".header");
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
    void transferAndOrderButtonsFollowModenaInEachState() throws Exception {
        runFx(() -> {
            TransferTestSupport<String> page = fields();
            page.target.getSelectionModel().select(1);
            Button reference = new Button();
            ((StackPane) page.view.getScene().getRoot()).getChildren().add(reference);
            for (String state : List.of("hover", "armed", "focused")) {
                PseudoClass pseudo = PseudoClass.getPseudoClass(state);
                for (boolean active : List.of(true, false)) {
                    for (Button button : List.of(reference, page.addAll, page.up)) {
                        button.pseudoClassStateChanged(pseudo, active);
                    }
                    page.layout();
                    assertEquals(reference.getBackground(), page.addAll.getBackground(), state);
                    assertEquals(reference.getBackground(), page.up.getBackground(), state);
                }
            }
        });
    }

    @Test
    void modenaOddRowsFollowListCellsAndYieldToSelection() throws Exception {
        runFx(() -> {
            TransferTestSupport<String> page = fields();
            ListCell<String> reference = new ListCell<>();
            reference.updateIndex(1);
            ((StackPane) page.view.getScene().getRoot()).getChildren().add(reference);
            page.layout();
            RXListCell<?> odd = cellAt(page.source, 1);
            assertEquals(reference.getBackground(), odd.getBackground());
            assertNotEquals(first(page.source).getBackground(), odd.getBackground());
            page.source.getSelectionModel().selectIndices(0, 1);
            page.layout();
            assertEquals(first(page.source).getBackground(), odd.getBackground());
            page.source.getSelectionModel().clearSelection();
            page.layout();
            assertEquals(reference.getBackground(), odd.getBackground());
        });
    }

    @Test
    void adjacentSelectedRowsHaveSquareCorners() throws Exception {
        runFx(() -> {
            TransferTestSupport<String> page = fields();
            page.source.getSelectionModel().selectIndices(0, 1);
            page.layout();
            RXListCell<?> cell = first(page.source);
            assertTrue(cell.isSelected());
            assertEquals(CornerRadii.EMPTY, cell.getBackground().getFills().get(0).getRadii());
        });
    }

    @Test
    void headerGraphicsCanStandAloneAndOnlySizeTheirOwnSide() throws Exception {
        runFx(() -> {
            TransferTestSupport<String> page = fields();
            Label source = (Label) page.view.lookup(".source > .content > .header > .heading > .title");
            Label target = (Label) page.view.lookup(".target > .content > .header > .heading > .title");
            page.layout();
            double plain = page.target.getLayoutY();
            Rectangle icon = new Rectangle(48, 48);
            ObjectProperty<Node> graphic = new SimpleObjectProperty<>(icon);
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
            TransferTestSupport<String> page = fields();
            page.view.setSelectAllEnabled(false);
            page.view.setSummaryVisible(false);
            page.view.setSourceHeaderText("");
            page.view.setTargetHeaderText("");
            page.view.setSearchable(false);
            page.layout();
            for (RXListView<String> list : List.of(page.source, page.target)) {
                Region panel = (Region) list.getParent();
                assertFalse(panel.lookup(".header").isManaged());
                assertEquals(panel.getInsets().getTop(), list.getLayoutY() + list.getInsets().getTop());
            }
        });
    }

    @Test
    void hiddenSummariesReleaseTitleSpaceAndKeepCountingMatches() throws Exception {
        runFx(() -> {
            TransferTestSupport<Member> page = members();
            BooleanProperty visible = new SimpleBooleanProperty(true);
            page.view.summaryVisibleProperty().bind(visible);
            page.view.setSourceHeaderText("Available members of the engineering department");
            page.left.setText("Design");
            page.layout();
            Label title = (Label) page.view.lookup(".source > .content > .header > .heading > .title");
            Label source = (Label) page.view.lookup(".source > .content > .header > .heading > .summary");
            Label target = (Label) page.view.lookup(".target > .content > .header > .heading > .summary");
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
            assertEquals("3 / 3", source.getText());
            assertEquals("0 / 2", target.getText());
            assertEquals("Design", page.left.getText());
            assertEquals(ASSIGNED, page.view.getTargetKeys());
        });
    }

    @Test
    void longHeaderTruncatesBeforeTheCount() throws Exception {
        runFx(() -> {
            TransferTestSupport<Member> page = members();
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
            RXTransferView<String, String> view = new RXTransferView<>(Function.identity());
            view.load(IntStream.range(0, 10_000).mapToObj(Integer::toString).toList(), List.of());
            TransferTestSupport<String> page = new TransferTestSupport<>(view);
            double preferred = view.prefWidth(-1);
            double width = page.source.getWidth();
            for (ButtonBase button : List.of(page.allSource, page.add, page.allTarget)) {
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
            TransferTestSupport<String> page = fields();
            Label source = (Label) page.view.lookup(".source > .content > .header > .heading > .title");
            Label target = (Label) page.view.lookup(".target > .content > .header > .heading > .title");
            assertFalse(source.getText().isEmpty());
            assertFalse(target.getText().isEmpty());
            StringProperty text = new SimpleStringProperty();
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
    void customCellsMayReadTheValidatorWhenTheyUpdate() throws Exception {
        runFx(() -> {
            RXTransferView<String, String> view = new RXTransferView<>(Function.identity());
            view.load(List.of("one", "two"), List.of("two"));
            view.setCellFactory(side -> new RXListCell<>() {
                @Override
                protected void updateItem(String item, boolean empty) {
                    super.updateItem(item, empty);
                    Predicate<String> allowed = view.getRemoveValidator();
                    boolean required = !empty && allowed != null && !allowed.test(item);
                    setText(empty ? null : item + (required ? " (required)" : ""));
                }
            });
            TransferTestSupport<String> page = new TransferTestSupport<>(view);
            assertEquals("two", first(page.target).getText());
            view.setRemoveValidator(item -> false);
            page.layout();
            assertEquals("two (required)", first(page.target).getText());
            view.setRemoveValidator(null);
            page.layout();
            assertEquals("two", first(page.target).getText());
        });
    }

    @Test
    void changingFactoryConverterAndRestrictionsUpdatesReusedCells() throws Exception {
        runFx(() -> {
            RXTransferView<String, String> view = new RXTransferView<>(Function.identity());
            view.load(List.of("one", "two"), List.of("two"));
            TransferTestSupport<String> page = new TransferTestSupport<>(view);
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
            assertEquals("one", first(page.source).getText());
            assertTrue(isRestricted(first(page.source)));
            assertEquals("Assigned two", first(page.target).getText());
            assertFalse(isRestricted(first(page.target)));
            view.setRemoveValidator(s -> false);
            assertTrue(isRestricted(first(page.target)));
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
            assertFalse(isRestricted(first(page.source)));
            assertEquals("", first(page.target).getText());
        });
    }

    @Test
    void recycledCellsFollowTheRestrictionOfTheirRow() throws Exception {
        runFx(() -> {
            RXTransferView<Integer, String> view = new RXTransferView<>(Object::toString);
            view.setAddValidator(number -> number % 3 != 0);
            view.load(IntStream.range(0, 300).boxed().toList(), List.of());
            TransferTestSupport<Integer> page = new TransferTestSupport<>(view);
            for (int row : List.of(0, 100, 299, 50)) {
                page.source.scrollTo(row);
                page.layout();
                int shown = 0;
                for (Node node : page.source.lookupAll(".rx-list-cell")) {
                    RXListCell<?> cell = (RXListCell<?>) node;
                    boolean refused = !cell.isEmpty() && cell.getIndex() % 3 == 0;
                    assertEquals(refused, isRestricted(cell));
                    assertEquals(refused, cell.lookup(".lock-icon") != null);
                    assertFalse(isUnmarkable(cell));
                    shown += cell.isEmpty() ? 0 : 1;
                }
                assertTrue(shown > 3);
            }
        });
    }

    @Test
    void restrictedRowsFadeOnceEvenInADisabledView() throws Exception {
        runFx(() -> {
            TransferTestSupport<Member> page = fixedOrderMembers();
            RXListCell<?> allowed = first(page.source);
            RXListCell<?> restricted = first(page.target);
            assertEquals(1, fade(allowed, ".check-box"), 0.001);
            assertEquals(1, restricted.getOpacity());
            assertEquals(0.4, fade(restricted, ".text"), 0.001);
            assertEquals(0.4, fade(restricted, ".check-box"), 0.001);
            page.view.setDisable(true);
            page.layout();
            for (RXListCell<?> cell : List.of(allowed, restricted)) {
                assertEquals(0.4, fade(cell, ".text"), 0.001);
                assertEquals(0.4, fade(cell, ".check-box"), 0.001);
            }
        });
    }

    @Test
    void cellStatesFollowTheirItemsThroughMovesAndReorders() throws Exception {
        runFx(() -> {
            TransferTestSupport<String> page = fields();
            page.view.setRemoveValidator(item -> !item.equals("phone"));
            MultipleSelectionModel<String> marks = page.target.getSelectionModel();
            marks.select(2);
            for (RXButton button : List.of(page.up, page.up, page.down, page.add, page.remove)) {
                if (button == page.add) {
                    page.source.getSelectionModel().select(0);
                } else if (button == page.remove) {
                    marks.select(0);
                }
                button.fire();
                for (Node node : page.target.lookupAll(".rx-list-cell")) {
                    RXListCell<?> cell = (RXListCell<?>) node;
                    int index = cell.getIndex();
                    boolean refused = index >= 0 && index < page.target.getItems().size()
                            && page.target.getItems().get(index).equals("phone");
                    assertEquals(refused, isRestricted(cell));
                }
            }
            assertEquals(List.of("phone", "name", "city", "dept", "id"), page.view.getTargetKeys());
        });
    }

    @Test
    void refusedRowsKeepTheirStrengthWhileTheyCanBeReordered() throws Exception {
        runFx(() -> {
            TransferTestSupport<Member> page = fixedOrderMembers();
            RXListCell<?> refused = first(page.target);
            assertTrue(isUnmarkable(refused));
            page.view.setTargetReorderable(true);
            page.layout();
            refused = first(page.target);
            assertTrue(isRestricted(refused));
            assertFalse(isUnmarkable(refused));
            for (String part : List.of(".text", ".check-box", ".lock-icon")) {
                assertEquals(1, fade(refused, part), 0.001);
            }
            page.view.setTargetReorderable(false);
            page.layout();
            assertEquals(0.4, fade(first(page.target), ".lock-icon"), 0.001);
            page.view.setRemoveValidator(null);
            page.layout();
            assertNull(first(page.target).lookup(".lock-icon"));
            assertFalse(isUnmarkable(first(page.target)));
        });
    }

    private static double fade(RXListCell<?> cell, String selector) {
        double opacity = 1;
        for (Node node = cell.lookup(selector); node != null; node = node.getParent()) {
            opacity *= node.getOpacity();
        }
        return opacity;
    }

    @Test
    void aSideWithoutHeaderContentHasNoEmptyHeader() throws Exception {
        runFx(() -> {
            TransferTestSupport<String> page = fields();
            page.view.setSelectAllEnabled(false);
            page.view.setSummaryVisible(false);
            page.view.setSearchable(false);
            page.view.setTargetHeaderText(null);
            page.layout();
            assertTrue(page.source.getParent().lookup(".header").isManaged());
            assertFalse(page.target.getParent().lookup(".header").isManaged());
            page.view.setTargetHeaderText("Export order");
            page.layout();
            assertTrue(page.target.getParent().lookup(".header").isManaged());
        });
    }

    @Test
    void paddingAddsToThePreferredSize() throws Exception {
        runFx(() -> {
            TransferTestSupport<String> page = fields();
            page.view.setPadding(Insets.EMPTY);
            double width = page.view.prefWidth(-1);
            double height = page.view.prefHeight(-1);
            page.view.setPadding(new Insets(20));
            assertEquals(width + 40, page.view.prefWidth(-1), 1);
            assertEquals(height + 40, page.view.prefHeight(-1), 1);
        });
    }

    private static boolean isRestricted(RXListCell<?> cell) {
        return cell.getPseudoClassStates().contains(PseudoClass.getPseudoClass("restricted"));
    }

    private static boolean isUnmarkable(RXListCell<?> cell) {
        return cell.getPseudoClassStates().contains(PseudoClass.getPseudoClass("unmarkable"));
    }

    private RXListCell<?> first(RXListView<?> list) {
        return cellAt(list, 0);
    }

    private RXListCell<?> cellAt(RXListView<?> list, int index) {
        return (RXListCell<?>) list.lookupAll(".rx-list-cell").stream()
                .filter(node -> node instanceof RXListCell<?> cell && cell.getIndex() == index)
                .findFirst().orElseThrow();
    }
}
