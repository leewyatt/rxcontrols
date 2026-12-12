package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXSearchEvent;
import io.github.leewyatt.rxcontrols.internal.SearchFieldAccess;
import io.github.leewyatt.rxcontrols.skins.RXSearchFieldSkin;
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
 * Tests the {@link RXSearchField} control contract and the built-in nodes of its
 * skin: defaults, the submitted event, the read-only state written through the
 * access class, the search icon / loading indicator / clear button, and how they
 * coexist with the application's leading and trailing nodes across skin changes.
 */
public class RXSearchFieldTest {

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
            RXSearchField<String> field = new RXSearchField<>();
            assertEquals("", field.getText());
            assertNull(field.getSuggestionFactory());
            assertEquals(RXSearchField.DEFAULT_REQUEST_DELAY, field.getRequestDelay());
            assertEquals(200.0, RXSearchField.DEFAULT_REQUEST_DELAY.toMillis());
            assertNull(field.getConverter());
            assertNull(field.getSuggestionCellFactory());
            assertEquals(30, RXSearchField.DEFAULT_HISTORY_CAPACITY);
            assertEquals(RXSearchField.DEFAULT_HISTORY_CAPACITY, field.getHistoryCapacity());
            assertEquals(3, RXSearchField.DEFAULT_HISTORY_ROW_LIMIT);
            assertEquals(RXSearchField.DEFAULT_HISTORY_ROW_LIMIT, field.getHistoryRowLimit());
            assertSame(RXSearchField.DEFAULT_HISTORY_FILTER_FACTORY, field.getHistoryFilterFactory());
            assertEquals(8, RXSearchField.DEFAULT_VISIBLE_ROW_COUNT);
            assertEquals(RXSearchField.DEFAULT_VISIBLE_ROW_COUNT, field.getVisibleRowCount());
            assertTrue(field.isClearable());
            assertTrue(field.isSearchIconVisible());
            assertNull(field.getOnSubmitted());
            assertFalse(field.isLoading());
            assertNull(field.getError());
            assertNull(field.getHistoryCellFactory(), "built-in history text");
            assertNull(field.getErrorContent(), "built-in failure message");
            assertFalse(field.isPopupShowing());
            assertTrue(field.getStyleClass().contains("rx-text-field"));
            assertTrue(field.getStyleClass().contains("rx-search-field"));
            assertEquals("java", new RXSearchField<String>("java").getText());
        });
    }

    @Test
    public void historyStartsAsAnEmptyModifiableListOfItsOwn() throws InterruptedException {
        runOnFx(() -> {
            RXSearchField<String> first = new RXSearchField<>();
            RXSearchField<String> second = new RXSearchField<>();
            assertTrue(first.getHistory().isEmpty());
            first.getHistory().add("java");
            assertEquals(List.of("java"), first.getHistory());
            assertNotSame(first.getHistory(), second.getHistory(), "each field has its own list");
            assertTrue(second.getHistory().isEmpty());
        });
    }

    @Test
    public void defaultHistoryFilterIgnoresCaseWidthAndSurroundingSpace() {
        assertTrue(RXSearchField.DEFAULT_HISTORY_FILTER_FACTORY.apply("FX").test("javafx works"));
        assertTrue(RXSearchField.DEFAULT_HISTORY_FILTER_FACTORY.apply("ｊａｖａ").test("Java 17"));
        assertTrue(RXSearchField.DEFAULT_HISTORY_FILTER_FACTORY.apply("验证").test("javafx验证框架"));
        assertTrue(RXSearchField.DEFAULT_HISTORY_FILTER_FACTORY.apply(" java ").test("java"));
        assertFalse(RXSearchField.DEFAULT_HISTORY_FILTER_FACTORY.apply("python").test("java"));
        assertFalse(RXSearchField.DEFAULT_HISTORY_FILTER_FACTORY.apply("java").test(null));
    }

    // ==================== Event ====================

    @Test
    public void eventTypesAndValues() throws InterruptedException {
        runOnFx(() -> {
            assertEquals("RX_SEARCH", RXSearchEvent.ANY.getName());
            assertEquals("RX_SEARCH_SUBMITTED", RXSearchEvent.SUBMITTED.getName());
            assertSame(RXSearchEvent.ANY, RXSearchEvent.SUBMITTED.getSuperType());
            assertSame(RXSearchEvent.SUBMITTED, RXSearchEvent.<String>submittedType());
            RXSearchField<String> field = new RXSearchField<>();
            RXSearchEvent<String> event = new RXSearchEvent<>(field, field, "java", "java17");
            assertSame(RXSearchEvent.SUBMITTED, event.getEventType());
            assertEquals("java", event.getQuery());
            assertEquals("java17", event.getItem());
        });
    }

    @Test
    public void onSubmittedReceivesFiredEvents() throws InterruptedException {
        runOnFx(() -> {
            RXSearchField<String> field = new RXSearchField<>();
            AtomicReference<String> query = new AtomicReference<>();
            AtomicReference<String> item = new AtomicReference<>();
            field.setOnSubmitted(event -> {
                query.set(event.getQuery());
                item.set(event.getItem());
            });
            field.fireEvent(new RXSearchEvent<>(field, field, "java", "java17"));
            assertEquals("java", query.get());
            assertEquals("java17", item.get());
            field.setOnSubmitted(null);
            field.fireEvent(new RXSearchEvent<String>(field, field, "kotlin", null));
            assertEquals("java", query.get(), "a cleared handler no longer receives events");
        });
    }

    // ==================== Read-only state ====================

    @Test
    public void readOnlyStateIsWrittenThroughTheAccessClass() throws InterruptedException {
        runOnFx(() -> {
            RXSearchField<String> field = new RXSearchField<>();
            PseudoClass loading = PseudoClass.getPseudoClass("loading");
            PseudoClass popupShowing = PseudoClass.getPseudoClass("popup-showing");
            SearchFieldAccess.setLoading(field, true);
            assertTrue(field.isLoading());
            assertTrue(field.getPseudoClassStates().contains(loading));
            SearchFieldAccess.setLoading(field, false);
            assertFalse(field.getPseudoClassStates().contains(loading));
            SearchFieldAccess.setPopupShowing(field, true);
            assertTrue(field.isPopupShowing());
            assertTrue(field.getPseudoClassStates().contains(popupShowing));
            SearchFieldAccess.setPopupShowing(field, false);
            assertFalse(field.getPseudoClassStates().contains(popupShowing));
            IllegalStateException failure = new IllegalStateException("offline");
            SearchFieldAccess.setError(field, failure);
            assertSame(failure, field.getError());
            SearchFieldAccess.setError(field, null);
            assertNull(field.getError());
        });
    }

    @Test
    public void showAndHideSuggestionsWithoutASkinDoNothing() throws InterruptedException {
        runOnFx(() -> {
            RXSearchField<String> field = new RXSearchField<>();
            field.getHistory().add("java");
            field.showSuggestions();
            field.hideSuggestions();
            assertFalse(field.isPopupShowing());
        });
    }

    // ==================== Built-in nodes ====================

    @Test
    public void searchIconShowsByDefaultAndCanBeHidden() throws InterruptedException {
        runOnFx(() -> {
            RXSearchField<String> field = attach(new RXSearchField<>());
            Node wrapper = field.lookup(".search-icon-wrapper");
            assertTrue(wrapper.isManaged() && wrapper.isVisible(), "the icon wrapper shows by default");
            assertTrue(field.lookup(".search-icon").isVisible());
            assertFalse(field.lookup(".loading-indicator").isVisible(), "no indicator while not loading");
            assertTrue(field.lookup(".leading-slot") != null, "the icon takes the leading slot");

            field.setSearchIconVisible(false);
            layout(field);
            assertFalse(wrapper.isManaged(), "a hidden icon takes no room");
            assertFalse(wrapper.isVisible());
            assertNull(field.lookup(".leading-slot"), "without the icon the leading slot goes away");

            SearchFieldAccess.setLoading(field, true);
            assertFalse(wrapper.isVisible(), "the indicator is hidden along with the icon");
        });
    }

    @Test
    public void loadingSwapsTheIconForTheIndicatorWithoutMovingTheText() throws InterruptedException {
        runOnFx(() -> {
            RXSearchField<String> field = attach(new RXSearchField<>());
            Region slot = (Region) field.lookup(".leading-slot");
            double width = slot.getWidth();
            SearchFieldAccess.setLoading(field, true);
            layout(field);
            assertTrue(field.lookup(".loading-indicator").isVisible());
            assertFalse(field.lookup(".search-icon").isVisible());
            assertEquals(width, ((Region) field.lookup(".leading-slot")).getWidth(), 1e-6,
                    "the text starts at the same place while loading");
            SearchFieldAccess.setLoading(field, false);
            layout(field);
            assertTrue(field.lookup(".search-icon").isVisible());
            assertFalse(field.lookup(".loading-indicator").isVisible());
            assertEquals(width, ((Region) field.lookup(".leading-slot")).getWidth(), 1e-6);
        });
    }

    @Test
    public void clearButtonShowsForTextAndKeepsItsWidth() throws InterruptedException {
        runOnFx(() -> {
            RXSearchField<String> field = attach(new RXSearchField<>());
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
            RXSearchField<String> field = attach(new RXSearchField<>("java"));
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
            RXSearchField<String> field = attach(new RXSearchField<>("java"));
            Label leading = new Label("in");
            Label trailing = new Label("out");
            field.setLeading(leading);
            field.setTrailing(trailing);
            layout(field);
            Parent leadingContainer = leading.getParent();
            assertEquals(List.of(field.lookup(".search-icon-wrapper"), leading),
                    leadingContainer.getChildrenUnmodifiable(), "icon first, then the application's node");
            Parent trailingContainer = trailing.getParent();
            assertEquals(List.of(trailing, field.lookup(".builtin-clear-button")),
                    trailingContainer.getChildrenUnmodifiable(), "the application's node, then the clear button");

            Label otherLeading = new Label("other");
            field.setLeading(otherLeading);
            assertNull(leading.getParent(), "a replaced node is let go");
            assertSame(leadingContainer, otherLeading.getParent());
            field.setLeading(null);
            field.setTrailing(null);
            assertNull(otherLeading.getParent());
            assertNull(trailing.getParent());
            assertEquals(1, leadingContainer.getChildrenUnmodifiable().size(), "only the icon is left");
            assertEquals(1, trailingContainer.getChildrenUnmodifiable().size(), "only the clear button is left");
        });
    }

    @Test
    public void aSkinThatIsNotInstalledLeavesTheSlotsAlone() throws InterruptedException {
        runOnFx(() -> {
            RXSearchField<String> field = new RXSearchField<>("java");
            Label leading = new Label("in");
            Label trailing = new Label("out");
            field.setLeading(leading);
            field.setTrailing(trailing);
            attach(field);
            Parent leadingContainer = leading.getParent();
            Parent trailingContainer = trailing.getParent();

            new RXSearchFieldSkin<>(field);
            assertSame(leadingContainer, leading.getParent(), "the installed skin keeps the leading node");
            assertSame(trailingContainer, trailing.getParent(), "the installed skin keeps the trailing node");
        });
    }

    @Test
    public void aReplacementSkinTakesOverTheSlots() throws InterruptedException {
        runOnFx(() -> {
            RXSearchField<String> field = new RXSearchField<>("java");
            Label leading = new Label("in");
            Label trailing = new Label("out");
            field.setLeading(leading);
            field.setTrailing(trailing);
            attach(field);
            Skin<?> old = field.getSkin();

            field.setSkin(new RXSearchFieldSkin<>(field) {
            });
            layout(field);
            assertNotSame(old, field.getSkin());
            assertEquals(1, field.lookupAll(".leading-slot").size(), "no slot left behind by the old skin");
            assertEquals(1, field.lookupAll(".trailing-slot").size());
            assertEquals(1, field.lookupAll(".search-icon").size());
            assertSame(field.lookup(".leading-slot"), leading.getParent().getParent(),
                    "the new skin shows the application's node");

            Skin<?> current = field.getSkin();
            current.dispose();
            current.dispose();
            assertNull(leading.getParent(), "a disposed skin gives the nodes back");
            assertNull(trailing.getParent());
        });
    }

    @Test
    public void anUnmanagedApplicationNodeKeepsItsSlot() throws InterruptedException {
        runOnFx(() -> {
            RXSearchField<String> field = new RXSearchField<>("java");
            field.setSearchIconVisible(false);
            field.setClearable(false);
            Label leading = new Label("in");
            Label trailing = new Label("out");
            leading.setManaged(false);
            trailing.setManaged(false);
            field.setLeading(leading);
            field.setTrailing(trailing);
            attach(field);
            assertNotNull(leading.getScene(), "the node stays in the slot while unmanaged, as in RXTextField");
            assertNotNull(trailing.getScene());

            leading.setManaged(true);
            trailing.setManaged(true);
            layout(field);
            assertTrue(leading.getWidth() > 0.0, "it shows once it is managed again");
            assertTrue(trailing.getWidth() > 0.0);
        });
    }

    // ==================== Helpers ====================

    private static <T> RXSearchField<T> attach(RXSearchField<T> field) {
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
