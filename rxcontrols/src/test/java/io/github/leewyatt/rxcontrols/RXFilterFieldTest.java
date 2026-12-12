package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.FilterFieldAccess;
import io.github.leewyatt.rxcontrols.skins.RXFilterFieldSkin;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.Skin;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the {@link RXFilterField} control contract and the built-in nodes of its
 * skin: defaults, the read-only popup state written through the access class, the
 * history button with its arrow, the clear button, and how they coexist with the
 * application's leading and trailing nodes across skin changes.
 */
public class RXFilterFieldTest {

    /**
     * Starts the JavaFX toolkit before constructing controls.
     *
     * @throws InterruptedException if the startup wait is interrupted
     */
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

    // ==================== Control ====================

    @Test
    public void defaultsConstantsAndStyleClasses() throws InterruptedException {
        runOnFx(() -> {
            RXFilterField field = new RXFilterField();
            assertEquals("", field.getText());
            assertEquals(30, RXFilterField.DEFAULT_HISTORY_CAPACITY);
            assertEquals(RXFilterField.DEFAULT_HISTORY_CAPACITY, field.getHistoryCapacity());
            assertEquals(8, RXFilterField.DEFAULT_VISIBLE_ROW_COUNT);
            assertEquals(RXFilterField.DEFAULT_VISIBLE_ROW_COUNT, field.getVisibleRowCount());
            assertTrue(field.isClearable());
            assertTrue(field.isSearchIconVisible());
            assertTrue(field.isRecordOnFocusLost());
            assertNull(field.getHistoryCellFactory(), "built-in history text");
            assertFalse(field.isPopupShowing());
            assertTrue(field.getStyleClass().contains("rx-text-field"));
            assertTrue(field.getStyleClass().contains("rx-filter-field"));
            assertFalse(field.getStyleClass().contains("rx-search-field"));
            assertEquals("java", new RXFilterField("java").getText());
        });
    }

    @Test
    public void historyStartsAsAnEmptyModifiableListOfItsOwn() throws InterruptedException {
        runOnFx(() -> {
            RXFilterField first = new RXFilterField();
            RXFilterField second = new RXFilterField();
            assertTrue(first.getHistory().isEmpty());
            first.getHistory().add("java");
            assertEquals(List.of("java"), first.getHistory());
            assertNotSame(first.getHistory(), second.getHistory(), "each field has its own list");
            assertTrue(second.getHistory().isEmpty());
        });
    }

    // ==================== Read-only state ====================

    @Test
    public void popupShowingIsWrittenThroughTheAccessClassAndDrivesThePseudoClass() throws InterruptedException {
        runOnFx(() -> {
            RXFilterField field = new RXFilterField();
            PseudoClass popupShowing = PseudoClass.getPseudoClass("popup-showing");
            FilterFieldAccess.setPopupShowing(field, true);
            assertTrue(field.isPopupShowing());
            assertTrue(field.getPseudoClassStates().contains(popupShowing));
            FilterFieldAccess.setPopupShowing(field, false);
            assertFalse(field.isPopupShowing());
            assertFalse(field.getPseudoClassStates().contains(popupShowing));
        });
    }

    @Test
    public void showAndHideHistoryWithoutASkinDoNothing() throws InterruptedException {
        runOnFx(() -> {
            RXFilterField field = new RXFilterField();
            field.getHistory().add("java");
            field.showHistory();
            field.hideHistory();
            assertFalse(field.isPopupShowing());
        });
    }

    // ==================== Built-in nodes ====================

    @Test
    public void historyButtonShowsByDefaultAndCanBeHidden() throws InterruptedException {
        runOnFx(() -> {
            RXFilterField field = attach(new RXFilterField());
            Node button = field.lookup(".history-button");
            assertTrue(button.isManaged() && button.isVisible(), "the button shows by default");
            assertNotNull(button.lookup(".search-icon"));
            assertNotNull(button.lookup(".arrow"));
            assertNotNull(field.lookup(".leading-slot"), "the button takes the leading slot");

            field.setSearchIconVisible(false);
            layout(field);
            assertFalse(button.isManaged(), "a hidden icon takes no room");
            assertFalse(button.isVisible());
            assertNull(field.lookup(".leading-slot"), "without the icon the leading slot goes away");
        });
    }

    @Test
    public void theArrowShowsOnlyWhileTheHistoryCanOpenAndKeepsItsRoom() throws InterruptedException {
        runOnFx(() -> {
            RXFilterField field = attach(new RXFilterField());
            Node button = field.lookup(".history-button");
            Node arrow = button.lookup(".arrow");
            assertFalse(arrow.isVisible(), "no history: no arrow");
            assertTrue(arrow.isManaged(), "the hidden arrow keeps its room");
            assertTrue(button.isMouseTransparent(), "and a click on the icon goes to the field");
            double width = ((Region) field.lookup(".leading-slot")).getWidth();

            field.getHistory().add("  ");
            assertFalse(arrow.isVisible(), "a blank entry is nothing to show");
            field.getHistory().add("java");
            layout(field);
            assertTrue(arrow.isVisible());
            assertFalse(button.isMouseTransparent());
            assertTrue(((Region) arrow).getWidth() > 0.0, "the theme gives the arrow a size");
            assertEquals(width, ((Region) field.lookup(".leading-slot")).getWidth(), 1e-6,
                    "the text does not move when the arrow appears");

            field.setEditable(false);
            assertFalse(arrow.isVisible(), "a read-only field does not open its history");
            assertTrue(button.isMouseTransparent());
            field.setEditable(true);
            assertTrue(arrow.isVisible());

            field.textProperty().bind(new SimpleStringProperty("bound"));
            assertFalse(arrow.isVisible(), "nor does a field with bound text");
            field.textProperty().unbind();
            field.setText("free");
            assertTrue(arrow.isVisible());

            field.setHistory(null);
            assertFalse(arrow.isVisible(), "no list: no arrow");
        });
    }

    @Test
    public void clearButtonShowsForTextAndKeepsItsWidth() throws InterruptedException {
        runOnFx(() -> {
            RXFilterField field = attach(new RXFilterField());
            Node button = field.lookup(".builtin-clear-button");
            assertTrue(button.isManaged(), "the button keeps its room on an empty field");
            assertFalse(button.isVisible(), "nothing to clear: hidden, so it cannot be clicked");
            double width = ((Region) field.lookup(".trailing-slot")).getWidth();

            field.setText("java");
            layout(field);
            assertTrue(button.isVisible());
            assertEquals(width, ((Region) field.lookup(".trailing-slot")).getWidth(), 1e-6,
                    "the text does not move when the button appears");

            clickOn(button, MouseButton.SECONDARY);
            assertEquals("java", field.getText(), "a secondary click does not clear");
            clickOn(button, MouseButton.PRIMARY);
            assertEquals("", field.getText(), "the button clears the field");
            assertFalse(button.isVisible());
        });
    }

    @Test
    public void clearButtonTakesNoRoomWhenTheFieldCannotBeCleared() throws InterruptedException {
        runOnFx(() -> {
            RXFilterField field = attach(new RXFilterField("java"));
            Node button = field.lookup(".builtin-clear-button");

            field.setClearable(false);
            layout(field);
            assertFalse(button.isManaged());
            assertNull(field.lookup(".trailing-slot"), "no trailing slot without the button");
            field.setClearable(true);
            layout(field);
            assertTrue(button.isManaged());

            field.setEditable(false);
            layout(field);
            assertFalse(button.isManaged(), "a read-only field cannot be cleared");
            field.setEditable(true);
            layout(field);
            assertTrue(button.isManaged());

            field.textProperty().bind(new SimpleStringProperty("bound"));
            layout(field);
            assertFalse(button.isManaged(), "bound text cannot be cleared");
            field.textProperty().unbind();
            field.setText("free");
            layout(field);
            assertTrue(button.isManaged());
        });
    }

    // ==================== Application slots ====================

    @Test
    public void builtInNodesSitBesideTheApplicationSlots() throws InterruptedException {
        runOnFx(() -> {
            RXFilterField field = attach(new RXFilterField("java"));
            Label leading = new Label("in");
            Label trailing = new Label("out");
            field.setLeading(leading);
            field.setTrailing(trailing);
            layout(field);
            Parent leadingContainer = leading.getParent();
            assertEquals(List.of(field.lookup(".history-button"), leading),
                    leadingContainer.getChildrenUnmodifiable(), "button first, then the application's node");
            Parent trailingContainer = trailing.getParent();
            assertEquals(List.of(trailing, field.lookup(".builtin-clear-button")),
                    trailingContainer.getChildrenUnmodifiable(), "the application's node, then the clear button");

            field.setLeading(null);
            field.setTrailing(null);
            assertNull(leading.getParent());
            assertNull(trailing.getParent());
            assertEquals(1, leadingContainer.getChildrenUnmodifiable().size(), "only the button is left");
            assertEquals(1, trailingContainer.getChildrenUnmodifiable().size(), "only the clear button is left");
        });
    }

    @Test
    public void aSkinThatIsNotInstalledLeavesTheSlotsAlone() throws InterruptedException {
        runOnFx(() -> {
            RXFilterField field = new RXFilterField("java");
            Label leading = new Label("in");
            Label trailing = new Label("out");
            field.setLeading(leading);
            field.setTrailing(trailing);
            attach(field);
            Parent leadingContainer = leading.getParent();
            Parent trailingContainer = trailing.getParent();

            new RXFilterFieldSkin(field);
            assertSame(leadingContainer, leading.getParent(), "the installed skin keeps the leading node");
            assertSame(trailingContainer, trailing.getParent(), "the installed skin keeps the trailing node");
        });
    }

    @Test
    public void aReplacementSkinTakesOverTheSlots() throws InterruptedException {
        runOnFx(() -> {
            RXFilterField field = new RXFilterField("java");
            Label leading = new Label("in");
            Label trailing = new Label("out");
            field.setLeading(leading);
            field.setTrailing(trailing);
            attach(field);
            Skin<?> old = field.getSkin();

            field.setSkin(new RXFilterFieldSkin(field) {
            });
            layout(field);
            assertNotSame(old, field.getSkin());
            assertEquals(1, field.lookupAll(".leading-slot").size(), "no slot left behind by the old skin");
            assertEquals(1, field.lookupAll(".trailing-slot").size());
            assertEquals(1, field.lookupAll(".history-button").size());
            assertSame(field.lookup(".leading-slot"), leading.getParent().getParent(),
                    "the new skin shows the application's node");

            Skin<?> current = field.getSkin();
            current.dispose();
            current.dispose();
            assertNull(leading.getParent(), "a disposed skin gives the nodes back");
            assertNull(trailing.getParent());
        });
    }

    // ==================== Helpers ====================

    private static RXFilterField attach(RXFilterField field) {
        StackPane root = new StackPane(field);
        new Scene(root, 400.0, 200.0);
        layout(field);
        return field;
    }

    private static void layout(Node node) {
        Parent root = node.getScene().getRoot();
        root.applyCss();
        root.layout();
    }

    private static void clickOn(Node node, MouseButton button) {
        node.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, 0, 0, 0, 0, button, 1,
                false, false, false, false, button == MouseButton.PRIMARY, false, button == MouseButton.SECONDARY,
                true, false, true, null));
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
