package io.github.leewyatt.rxcontrols;

import javafx.beans.property.SimpleObjectProperty;
import javafx.css.PseudoClass;
import javafx.geometry.Orientation;
import javafx.scene.control.Label;
import javafx.util.StringConverter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.Function;
import java.util.stream.IntStream;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.TransferTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;

/** Checks live layout changes, cell customization and the two distinct empty states. */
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
                assertEquals(button.getAccessibleText(), button.getTooltip().getText());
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
    void longHeaderTruncatesBeforeTheCount() throws Exception {
        runFx(() -> {
            var page = members();
            page.view.setSourceHeaderText("Available members of the engineering department");
            page.layout();
            Label title = (Label) page.view.lookup(".source > .header > .title");
            Label summary = (Label) page.view.lookup(".source > .header > .summary");
            assertTrue(title.getWidth() < title.prefWidth(-1));
            assertEquals(page.view.getSourceHeaderText(), title.getTooltip().getText());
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
    void emptyAndUnmatchedAreDistinctAndHiddenTitlesKeepNames() throws Exception {
        runFx(() -> {
            var page = fields();
            page.view.setSourceHeaderText("");
            assertFalse(page.view.lookup(".source > .header > .title").isManaged());
            assertFalse(page.source.getAccessibleText().isBlank());
            page.view.setSourceHeaderText(null);
            assertTrue(page.view.lookup(".source > .header > .title").isManaged());
            page.view.replaceTargetKeys(List.of());
            page.left.setText("not a field");
            assertEquals("No matches", ((Label) page.source.getPlaceholder()).getText());
            assertEquals("No items", ((Label) page.target.getPlaceholder()).getText());
        });
    }

    @Test
    void changingFactoryConverterAndRestrictionsUpdatesReusedCells() throws Exception {
        runFx(() -> {
            var view = new RXTransferView<String, String>(Function.identity());
            view.load(List.of("one", "two"), List.of("two"));
            var page = new TransferTestSupport<>(view);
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
