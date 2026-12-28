package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.SearchFieldHarness.Book;
import io.github.leewyatt.rxcontrols.event.RXSearchEvent;
import io.github.leewyatt.rxcontrols.utils.MemoryPreferences;
import io.github.leewyatt.rxcontrols.utils.RXPreferences;
import javafx.beans.InvalidationListener;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static io.github.leewyatt.rxcontrols.SearchFieldHarness.click;
import static io.github.leewyatt.rxcontrols.SearchFieldHarness.runOnFx;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests how {@link RXSearchField} opens and closes its popup, the keys, the preview of
 * the highlighted row, submission and recording, the shared and replaced history list,
 * the Escape order inside a dialog-like scene, input method composition, and what a
 * screen reader is told about the highlighted row.
 */
public class RXSearchFieldInteractionTest {

    /**
     * Starts the JavaFX toolkit before constructing controls.
     *
     * @throws InterruptedException if the startup wait is interrupted
     */
    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        SearchFieldHarness.startToolkit();
    }

    // ==================== Opening ====================

    @Test
    public void focusAloneDoesNotOpenAPressOrDownDoes() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.field.getHistory().setAll("java", "kotlin");
                h.field.blurInPlace();
                h.field.focusInPlace();
                assertFalse(h.popupOpen(), "gaining focus does not open the popup");

                h.pressInField();
                assertTrue(h.popupOpen(), "a press in the field opens it");
                assertTrue(h.field.isPopupShowing());
                assertEquals(4.0, h.popupGap(), 1.0, "a little under the field");
                assertEquals(List.of("h:java", "h:kotlin"), h.rows(), "a blank field shows every recent search");
                assertEquals(-1, h.highlight());

                h.field.hideSuggestions();
                assertFalse(h.popupOpen());
                assertFalse(h.field.isPopupShowing());
                assertTrue(h.key(KeyCode.DOWN));
                assertTrue(h.popupOpen(), "Down opens it");
                assertEquals(-1, h.highlight(), "opening highlights nothing");

                h.field.hideSuggestions();
                h.field.showSuggestions();
                assertTrue(h.popupOpen(), "showSuggestions() opens it");
                assertEquals(-1, h.highlight());
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void nothingToShowKeepsThePopupClosed() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.pressInField();
                assertTrue(h.key(KeyCode.DOWN));
                assertFalse(h.popupOpen(), "no recent searches and no text: no rows");

                h.field.getHistory().setAll("kotlin");
                h.field.setText("java");
                assertFalse(h.popupOpen(), "no matching recent search and no source: no rows");
                assertTrue(h.queries.isEmpty());
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void typingOpensOnlyWhileFocused() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.useFutures();
                h.field.getHistory().setAll("javafx");
                h.field.blurInPlace();
                h.field.setText("java");
                assertFalse(h.popupOpen(), "setText on an unfocused field does not open");
                assertTrue(h.queries.isEmpty(), "nor does it ask for suggestions");

                h.field.focusInPlace();
                h.field.setText("jav");
                assertTrue(h.popupOpen());
                assertEquals(List.of("h:javafx"), h.rows(), "matching recent searches show before the answer");
                assertEquals(List.of("jav"), h.queries);
                assertTrue(h.field.isLoading());

                h.field.setText("");
                assertTrue(h.popupOpen(), "clearing an open popup's text shows every recent search");
                assertEquals(List.of("h:javafx"), h.rows());
                assertFalse(h.field.isLoading());
                assertTrue(h.lastFuture().isCancelled(), "the request for the old text is cancelled");
            } finally {
                h.close();
            }
        });
    }

    // ==================== Keys ====================

    @Test
    public void downAndUpWalkAcrossBothKindsOfRowsAndBackToNone() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.field.getHistory().setAll("java 17", "javafx");
                h.useAnswers(query -> List.of("javac", "javadoc"));
                h.field.setText("java");
                assertEquals(List.of("h:java 17", "h:javafx", "s:javac", "s:javadoc"), h.rows());

                String[] walk = {"java 17", "javafx", "javac", "javadoc"};
                for (int i = 0; i < walk.length; i++) {
                    assertTrue(h.key(KeyCode.DOWN));
                    assertEquals(i, h.highlight());
                    assertEquals(walk[i], h.field.getText(), "the highlighted row is previewed");
                    assertEquals(walk[i].length(), h.field.getCaretPosition());
                }
                assertTrue(h.key(KeyCode.DOWN));
                assertEquals(-1, h.highlight(), "Down on the last row goes back to no highlight");
                assertEquals("java", h.field.getText(), "and puts the typed text back");

                assertTrue(h.key(KeyCode.UP));
                assertEquals(3, h.highlight(), "Up with no highlight goes to the last row");
                for (int i = 2; i >= 0; i--) {
                    assertTrue(h.key(KeyCode.UP));
                    assertEquals(i, h.highlight());
                }
                assertTrue(h.key(KeyCode.UP));
                assertEquals(-1, h.highlight());
                assertEquals("java", h.field.getText());

                assertEquals(List.of("java"), h.queries, "moving the highlight asks for nothing");
                assertTrue(h.submitted.isEmpty());
                assertEquals(List.of("java 17", "javafx"), h.field.getHistory());
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void keysOnAClosedPopupAreLeftToTheField() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.field.getHistory().setAll("java");
                h.field.setText("kotlin");
                h.field.positionCaret(3);
                assertFalse(h.popupOpen());
                for (KeyCode code : List.of(KeyCode.UP, KeyCode.PAGE_DOWN, KeyCode.PAGE_UP, KeyCode.TAB,
                        KeyCode.HOME, KeyCode.END)) {
                    assertFalse(h.key(code), code + " on a closed popup");
                }
                assertFalse(h.key(KeyCode.DELETE, true), "Shift+Delete on a closed popup");
                assertEquals(List.of("java"), h.field.getHistory());
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void keysWithControlAltOrMetaAreLeftToTheWindow() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.field.getHistory().setAll("java 17");
                h.useAnswers(query -> List.of("javafx"));
                h.field.setText("java");
                assertTrue(h.popupOpen());
                for (KeyCode code : List.of(KeyCode.ENTER, KeyCode.DOWN, KeyCode.UP, KeyCode.ESCAPE)) {
                    assertFalse(h.modifiedKey(code, true, false, false), "Control+" + code);
                    assertFalse(h.modifiedKey(code, false, true, false), "Alt+" + code);
                    assertFalse(h.modifiedKey(code, false, false, true), "Meta+" + code);
                }
                assertTrue(h.popupOpen());
                assertEquals(-1, h.highlight());
                assertEquals("java", h.field.getText());
                assertTrue(h.submitted.isEmpty());
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void pageKeysMoveByAPageAndHomeEndStayWithTheText() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                List<String> answers = IntStream.range(0, 30).mapToObj(i -> "java " + i).collect(Collectors.toList());
                h.useAnswers(query -> answers);
                h.field.setText("java");
                h.list();
                assertTrue(h.key(KeyCode.PAGE_DOWN));
                assertEquals(0, h.highlight(), "Page Down from no highlight starts at the first row");
                assertTrue(h.key(KeyCode.PAGE_DOWN));
                int pageEnd = h.highlight();
                assertTrue(pageEnd > 1 && pageEnd < answers.size() - 1, "then goes to the end of the page");
                assertEquals(answers.get(pageEnd), h.field.getText());
                assertTrue(h.key(KeyCode.PAGE_UP));
                assertEquals(0, h.highlight());

                assertFalse(h.key(KeyCode.HOME), "Home moves the caret");
                assertFalse(h.key(KeyCode.END), "End moves the caret");
                assertEquals(0, h.highlight());
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void shiftDeleteRemovesOnlyARecentSearchAndTheHighlightStaysInPlace() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.field.getHistory().setAll("java 8", "java 11", "java 17");
                h.field.setHistoryRowLimit(5);
                h.useAnswers(query -> List.of("javac"));
                h.field.setText("java");
                assertEquals(List.of("h:java 8", "h:java 11", "h:java 17", "s:javac"), h.rows());

                h.key(KeyCode.DOWN);
                h.key(KeyCode.DOWN);
                assertTrue(h.key(KeyCode.DELETE, true));
                assertEquals(List.of("java 8", "java 17"), h.field.getHistory());
                assertEquals(1, h.highlight(), "the highlight stays where the removed row was");
                assertEquals("java 17", h.field.getText(), "and the row that took its place is previewed");

                h.key(KeyCode.DOWN);
                assertEquals("javac", h.field.getText());
                assertFalse(h.key(KeyCode.DELETE, true), "Shift+Delete on a suggestion is not handled");
                assertEquals(List.of("h:java 8", "h:java 17", "s:javac"), h.rows());

                h.key(KeyCode.UP);
                assertTrue(h.key(KeyCode.DELETE, true));
                assertEquals(1, h.highlight(), "removing the last recent search lands on the row after it");
                assertEquals("javac", h.field.getText());
                assertTrue(h.submitted.isEmpty());
                assertEquals(List.of("java"), h.queries, "removing asks for nothing");
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void removingTheLastRowClosesThePopupAndPutsTheTextBack() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.field.getHistory().setAll("java");
                h.field.setText("ja");
                h.key(KeyCode.DOWN);
                assertEquals("java", h.field.getText());
                assertTrue(h.key(KeyCode.DELETE, true));
                assertTrue(h.field.getHistory().isEmpty());
                assertFalse(h.popupOpen());
                assertEquals("ja", h.field.getText());
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void theRemoveButtonRemovesWithoutSubmitting() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.field.getHistory().setAll("java 8", "java 11", "java 17");
                h.field.setText("java");
                h.key(KeyCode.DOWN);
                click(h.cell(0).lookup(".remove-button"));
                assertEquals(List.of("java 11", "java 17"), h.field.getHistory());
                assertTrue(h.submitted.isEmpty(), "neither the row nor the next one is submitted");
                assertTrue(h.popupOpen());
                assertEquals(0, h.highlight(), "a removed highlighted row hands the highlight to the next one");
                assertEquals("java 11", h.field.getText());

                click(h.cell(1).lookup(".remove-button"));
                assertEquals(List.of("java 11"), h.field.getHistory());
                assertEquals(0, h.highlight(), "removing another row keeps the highlight on its row");
                assertEquals("java 11", h.field.getText());
                assertTrue(h.submitted.isEmpty());
            } finally {
                h.close();
            }
        });
    }

    /** A history row drawn by the application, with a remove button and a pin button of its own. */
    private static final class PinCell extends RXSearchFieldCell<String> {
        private final Label text = new Label();
        private final Button pin = new Button("pin");
        private final Button remove = new Button("x");
        private final HBox line = new HBox(text, pin, remove);
        private final int[] pins;

        PinCell(int[] pins, boolean focusTraversable) {
            this.pins = pins;
            pin.getStyleClass().add("pin");
            pin.setFocusTraversable(focusTraversable);
            pin.setOnAction(event -> pins[0]++);
            remove.getStyleClass().add("own-remove");
            remove.setFocusTraversable(focusTraversable);
            remove.setOnAction(event -> removeHistory());
        }

        @Override
        protected void updateHistory(String entry) {
            text.setText(entry);
            setText(null);
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            setGraphic(line);
        }
    }

    @Test
    public void aRemoveButtonOfTheApplicationsOwnRemovesAsTheBuiltInOneDoes() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.field.setCellFactory(view -> new PinCell(new int[1], false));
                h.field.getHistory().setAll("java 8", "java 11", "java 17");
                h.field.setText("java");
                h.key(KeyCode.DOWN);
                ((Button) h.cell(0).lookup(".own-remove")).fire();
                assertEquals(List.of("java 11", "java 17"), h.field.getHistory());
                assertTrue(h.submitted.isEmpty(), "neither the row nor the next one is submitted");
                assertTrue(h.popupOpen());
                assertEquals(0, h.highlight(), "a removed highlighted row hands the highlight to the next one");
                assertEquals("java 11", h.field.getText());

                ((Button) h.cell(1).lookup(".own-remove")).fire();
                assertEquals(List.of("java 11"), h.field.getHistory());
                assertEquals(0, h.highlight(), "removing another row keeps the highlight on its row");
                assertEquals("java 11", h.field.getText());
                assertTrue(h.submitted.isEmpty());
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void rowButtonsThatAreNotFocusTraversableLeaveTheKeysToTheField() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                int[] pins = new int[1];
                h.field.setCellFactory(view -> new PinCell(pins, false));
                h.field.getHistory().setAll("java 8", "java 11", "java 17");
                h.pressInField();
                assertTrue(h.popupOpen());
                assertNull(h.popupWindow().getScene().getFocusOwner(), "no node of the popup takes the keys");
                assertTrue(h.key(KeyCode.DOWN), "Down right after the popup opened");
                assertEquals(0, h.highlight());
                assertEquals("java 8", h.field.getText());

                click(h.cell(1).lookup(".pin"));
                assertEquals(1, pins[0], "precondition: the button took the click");
                assertTrue(h.popupOpen(), "a click on a button in the row does not submit the row");
                assertTrue(h.submitted.isEmpty());
                assertNull(h.popupWindow().getScene().getFocusOwner());
                assertTrue(h.key(KeyCode.DOWN), "Down after a click on a row's button");
                assertEquals(1, h.highlight());
                assertEquals("java 11", h.field.getText());
                h.key(KeyCode.SPACE);
                assertEquals(1, pins[0], "Space goes to the field, not to the button");
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void equalSuggestionsSubmitTheInstanceTheUserChose() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<Book> h = new SearchFieldHarness<>();
            try {
                Book first = new Book("Java", "978-0-01");
                Book second = new Book("Java, second printing", "978-0-01");
                assertEquals(first, second, "precondition: equal by ISBN");
                // No recent searches, so the submitted query adds no row above the suggestions.
                h.field.setHistory(null);
                h.useAnswers(query -> List.of(first, second));
                h.field.setText("java");
                h.key(KeyCode.DOWN);
                h.key(KeyCode.DOWN);
                assertEquals(1, h.highlight());
                assertEquals(second.toString(), h.field.getText(), "the preview of the second row");
                assertSame(h.cell(1), h.field.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM),
                        "a screen reader is sent to the second row");
                h.key(KeyCode.ENTER);
                assertSame(second, h.submitted.get(0).getItem(), "Enter hands over the highlighted instance");

                h.field.setText("jav");
                click(h.cell(1));
                assertSame(second, h.submitted.get(1).getItem(), "a click hands over the clicked instance");
            } finally {
                h.close();
            }
        });
    }

    // ==================== Preview ====================

    @Test
    public void closingInAnyWayPutsTheTypedTextBack() throws InterruptedException {
        List<String> ways = List.of("escape", "tab", "blur", "hideSuggestions", "click elsewhere", "owner hidden");
        for (String way : ways) {
            runOnFx(() -> {
                SearchFieldHarness<String> h = new SearchFieldHarness<>();
                try {
                    h.field.getHistory().setAll("javafx works");
                    h.field.setText("java");
                    h.key(KeyCode.DOWN);
                    assertEquals("javafx works", h.field.getText());
                    switch (way) {
                        case "escape" -> assertTrue(h.key(KeyCode.ESCAPE));
                        case "tab" -> assertFalse(h.key(KeyCode.TAB), "Tab goes on to move the focus");
                        case "blur" -> h.field.blurInPlace();
                        case "hideSuggestions" -> h.field.hideSuggestions();
                        case "click elsewhere" -> h.popupWindow().hide();
                        default -> h.stage.hide();
                    }
                    assertFalse(h.popupOpen(), way);
                    assertFalse(h.field.isPopupShowing(), way);
                    assertEquals("java", h.field.getText(), way + " puts the typed text back");
                    assertTrue(h.submitted.isEmpty(), way);
                    assertEquals(List.of("javafx works"), h.field.getHistory(), way);
                } finally {
                    h.close();
                }
            });
        }
    }

    @Test
    public void editingTheTextDropsTheHighlightAndMakesANewOriginal() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.field.getHistory().setAll("javafx", "java");
                h.field.setText("jav");
                h.key(KeyCode.DOWN);
                assertEquals("javafx", h.field.getText());
                h.field.deletePreviousChar();
                assertEquals("javaf", h.field.getText());
                assertEquals(-1, h.highlight(), "the user's edit clears the highlight");
                assertEquals(List.of("h:javafx"), h.rows());
                assertTrue(h.key(KeyCode.ESCAPE));
                assertEquals("javaf", h.field.getText(), "the edited text is the new original");
            } finally {
                h.close();
            }
        });
    }

    // ==================== Submitting ====================

    @Test
    public void enterSubmitsTheTypedTextOnceAndFiresNoAction() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.useFutures();
                h.field.getHistory().setAll("javafx works");
                h.field.setText("  java ");
                assertTrue(h.popupOpen());
                assertTrue(h.key(KeyCode.ENTER));
                assertEquals(1, h.submitted.size());
                assertEquals("java", h.submitted.get(0).getQuery());
                assertNull(h.submitted.get(0).getItem());
                assertSame(RXSearchEvent.SUBMITTED, h.submitted.get(0).getEventType());
                assertEquals(0, h.actions, "a consumed Enter fires no ActionEvent");
                assertEquals("  java ", h.field.getText(), "the typed text is not rewritten");
                assertEquals(List.of("java", "javafx works"), h.field.getHistory());
                assertFalse(h.popupOpen());
                assertTrue(h.lastFuture().isCancelled(), "the answer in flight is dropped");

                assertTrue(h.key(KeyCode.ENTER), "Enter on a closed popup submits the text too");
                assertEquals(2, h.submitted.size());
                assertEquals(List.of("java", "javafx works"), h.field.getHistory(), "the same query stays first");
                assertEquals(0, h.actions);
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void aBlankEnterIsLeftToOnAction() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.field.getHistory().setAll("java");
                h.field.setText("   ");
                assertFalse(h.key(KeyCode.ENTER), "a blank Enter on a closed popup");
                assertEquals(1, h.actions);

                h.pressInField();
                assertTrue(h.popupOpen());
                assertFalse(h.key(KeyCode.ENTER), "a blank Enter on an open popup without highlight");
                assertFalse(h.popupOpen(), "closes the popup");
                assertEquals(2, h.actions);
                assertTrue(h.submitted.isEmpty());
                assertEquals(List.of("java"), h.field.getHistory());
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void choosingARecentSearchOrAWordWritesTheFieldAndRecordsIt() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.field.getHistory().setAll("javafx works");
                h.useAnswers(query -> List.of("java17"));
                h.field.setText("java");
                h.key(KeyCode.DOWN);
                assertTrue(h.key(KeyCode.ENTER));
                assertEquals("javafx works", h.field.getText());
                assertEquals("javafx works", h.submitted.get(0).getQuery());
                assertNull(h.submitted.get(0).getItem(), "a recent search is submitted as text");
                assertEquals(List.of("javafx works"), h.field.getHistory());
                assertFalse(h.popupOpen());

                h.field.setText("java");
                click(h.cell(1));
                assertEquals(2, h.submitted.size(), "a click submits once");
                assertEquals("java17", h.field.getText());
                assertEquals("java17", h.submitted.get(1).getQuery());
                assertEquals("java17", h.submitted.get(1).getItem(), "a String suggestion is the item too");
                assertEquals(List.of("java17", "javafx works"), h.field.getHistory());
                assertEquals(0, h.actions);
                assertFalse(h.popupOpen());
                assertTrue(h.field.isFocused(), "the focus stays in the field");
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void choosingABookHandsOverThatEdition() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<Book> h = new SearchFieldHarness<>();
            try {
                Book first = new Book("Java", "978-0-01");
                Book second = new Book("Java", "978-0-02");
                h.field.setConverter(new StringConverter<>() {
                    @Override
                    public String toString(Book book) {
                        return book.title();
                    }

                    @Override
                    public Book fromString(String text) {
                        return null;
                    }
                });
                h.field.getHistory().setAll("Java");
                h.useAnswers(query -> List.of(first, second));
                h.field.setText("ja");
                assertEquals(List.of("h:Java", "s:" + first, "s:" + second), h.rows(),
                        "books never count as repeats of a recent search");
                click(h.cell(2));
                assertEquals(1, h.submitted.size());
                assertEquals(0, h.actions);
                assertSame(second, h.submitted.get(0).getItem());
                assertEquals("Java", h.submitted.get(0).getQuery());
                assertEquals("Java", h.field.getText());
                assertEquals(List.of("Java"), h.field.getHistory(), "the title is recorded once");
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void aSubmitHandlerMayReplaceTheHistoryOrTakeTheFieldAway() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.useFutures();
                h.field.setOnSubmitted(event -> h.field.setHistory(FXCollections.observableArrayList("other")));
                h.field.setText("java");
                assertDoesNotThrow(() -> h.key(KeyCode.ENTER));
                assertEquals(List.of("other"), h.field.getHistory());
                assertEquals(List.of("java"), h.queries, "a new list after the search asks for nothing");

                h.field.setOnSubmitted(event -> h.field.setSuggestionFactory(query -> {
                    h.queries.add("other:" + query);
                    return CompletableFuture.completedFuture(List.of(query + " 17"));
                }));
                h.field.setText("javafx");
                h.key(KeyCode.ENTER);
                assertEquals(List.of("java", "javafx"), h.queries, "nor does a new factory");
                assertFalse(h.popupOpen(), "the popup stays closed after the search");
                assertFalse(h.field.isLoading());

                h.field.setOnSubmitted(event -> ((Pane) h.field.getParent()).getChildren().remove(h.field));
                h.field.setText("kotlin");
                assertDoesNotThrow(() -> h.key(KeyCode.ENTER));
                assertNull(h.field.getScene());
            } finally {
                h.close();
            }
        });
    }

    // ==================== History list ====================

    @Test
    public void twoFieldsSharingOneListSeeEachOthersSearches() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> a = new SearchFieldHarness<>();
            SearchFieldHarness<String> b = new SearchFieldHarness<>();
            try {
                ObservableList<String> shared = FXCollections.observableArrayList("kotlin");
                a.field.setHistory(shared);
                b.field.setHistory(shared);
                b.pressInField();
                assertEquals(List.of("h:kotlin"), b.rows());

                a.field.setText("java");
                a.key(KeyCode.ENTER);
                assertEquals(List.of("h:java", "h:kotlin"), b.rows(), "the open popup shows the new search at once");
            } finally {
                a.close();
                b.close();
            }
        });
    }

    @Test
    public void theApplicationsChangesToTheListShowInTheOpenPopup() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.field.getHistory().setAll("java", "kotlin");
                h.pressInField();
                h.field.getHistory().add(0, "scala");
                assertEquals(List.of("h:scala", "h:java", "h:kotlin"), h.rows());
                h.field.getHistory().remove("java");
                assertEquals(List.of("h:scala", "h:kotlin"), h.rows());

                ObservableList<String> other = FXCollections.observableArrayList("rust");
                ObservableList<String> old = h.field.getHistory();
                h.field.setHistory(other);
                assertEquals(List.of("h:rust"), h.rows(), "a replaced list shows at once");
                old.add("go");
                assertEquals(List.of("h:rust"), h.rows(), "the old list is no longer watched");

                other.clear();
                assertFalse(h.popupOpen(), "no rows left: the popup closes");
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void noHistoryListOrNoCapacityRecordsNothing() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                ObservableList<String> kept = h.field.getHistory();
                kept.setAll("java");
                h.field.setHistory(null);
                h.pressInField();
                assertFalse(h.popupOpen(), "without a list there are no recent searches");
                h.field.setText("kotlin");
                assertTrue(h.key(KeyCode.ENTER));
                assertEquals(1, h.submitted.size());
                assertEquals(List.of("java"), kept, "the old list is left alone");

                h.field.setHistory(kept);
                h.field.setHistoryCapacity(0);
                h.field.setText("");
                h.pressInField();
                assertEquals(List.of("h:java"), h.rows(), "a capacity of 0 still shows what is kept");
                h.field.setText("scala");
                h.key(KeyCode.ENTER);
                assertEquals(List.of("java"), kept, "and records nothing");
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void aListFromPreferencesSavesEachChangedSubmissionOnce() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                MemoryPreferences store = new MemoryPreferences();
                RXPreferences.putList(store, "history", List.of("kotlin"));
                ObservableList<String> history = RXPreferences.observableList(store, "history");
                List<List<String>> seen = new ArrayList<>();
                history.addListener((InvalidationListener) observable -> seen.add(List.copyOf(history)));
                h.field.setHistory(history);

                h.field.setText("java");
                assertTrue(h.key(KeyCode.ENTER));
                assertEquals(List.of(List.of("java", "kotlin")), seen, "observers see one change, the final order");
                assertEquals(List.of("java", "kotlin"), RXPreferences.getList(store, "history"));

                store.resetCounts();
                assertTrue(h.key(KeyCode.ENTER));
                assertEquals(2, h.submitted.size());
                assertEquals(1, seen.size(), "the same query again leaves the list alone");
                assertEquals(0, store.puts());
                assertEquals(0, store.removes());
            } finally {
                h.close();
            }
        });
    }

    // ==================== Escape ====================

    @Test
    public void escapeClosesThenClearsThenReachesTheCancelButton() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.field.getHistory().setAll("javafx");
                h.field.setText("java");
                h.key(KeyCode.DOWN);
                assertTrue(h.key(KeyCode.ESCAPE));
                assertFalse(h.popupOpen());
                assertEquals("java", h.field.getText(), "first Escape closes and puts the text back");
                assertEquals(0, h.cancels);

                assertTrue(h.key(KeyCode.ESCAPE));
                assertEquals("", h.field.getText(), "second Escape clears the text");
                assertEquals(0, h.cancels);

                assertFalse(h.key(KeyCode.ESCAPE));
                assertEquals(1, h.cancels, "third Escape reaches the dialog");
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void escapeWithARoundPendingDropsItBeforeClearing() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.useFutures();
                h.field.setText("java");
                assertFalse(h.popupOpen(), "nothing to show before the answer");
                assertTrue(h.field.isLoading());

                assertTrue(h.key(KeyCode.ESCAPE));
                assertEquals("java", h.field.getText(), "the pending round goes, the text stays");
                assertFalse(h.field.isLoading());
                h.futures.get(0).complete(List.of("javafx"));
                assertFalse(h.popupOpen(), "the dropped answer does not open the popup");

                assertTrue(h.key(KeyCode.ESCAPE));
                assertEquals("", h.field.getText());
                assertEquals(0, h.cancels);
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void escapeOnANonClearableFieldGoesOn() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.field.setClearable(false);
                h.field.setText("java");
                assertFalse(h.key(KeyCode.ESCAPE));
                assertEquals("java", h.field.getText());
                assertEquals(1, h.cancels);
            } finally {
                h.close();
            }
        });
    }

    // ==================== Input method ====================

    @Test
    public void compositionIsLeftToTheInputMethodUntilItCommits() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.useFutures();
                h.field.getHistory().setAll("じゃば");
                h.compose("じゃ");
                assertEquals("じゃ", h.field.getText());
                assertTrue(h.queries.isEmpty(), "composed text asks for nothing");
                assertFalse(h.popupOpen());
                for (KeyCode code : List.of(KeyCode.DOWN, KeyCode.UP, KeyCode.ENTER, KeyCode.ESCAPE)) {
                    assertFalse(h.key(code), code + " belongs to the input method while composing");
                }
                assertTrue(h.submitted.isEmpty());

                h.commit("じゃ");
                assertEquals("じゃ", h.field.getText());
                assertEquals(List.of("じゃ"), h.queries, "the committed text is handled once");
                assertTrue(h.popupOpen());
                assertEquals(List.of("h:じゃば"), h.rows());
                assertTrue(h.key(KeyCode.DOWN), "keys work again after the commit");

                h.key(KeyCode.ESCAPE);
                h.compose("ば");
                assertEquals("じゃば", h.field.getText());
                assertEquals(1, h.queries.size());
                h.commit("場");
                assertEquals("じゃ場", h.field.getText());
                assertEquals(List.of("じゃ", "じゃ場"), h.queries, "a commit that changes the text is handled once");
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void replacingTheSourceDuringCompositionPreservesTheEditorsText() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.useAnswers(query -> List.of("java"));
                h.field.setText("ja");
                h.key(KeyCode.DOWN);
                RXListView<?> oldRows = h.list();
                h.compose("bing");
                h.useAnswers(query -> List.of("new"));
                assertEquals("javabing", h.field.getText());
                assertTrue(oldRows.getItems().isEmpty());
                assertFalse(h.popupOpen());
                h.field.showSuggestions();
                h.pressInField();
                assertEquals(List.of("ja"), h.queries);
                h.commit("并");
                assertEquals("java并", h.field.getText());
                assertEquals(List.of("ja", "java并"), h.queries);
                assertEquals(List.of("s:new"), h.rows());
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void aFocusedSlotReceivesItsOwnSearchKeys() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                ComboBox<String> box = new ComboBox<>();
                h.field.setLeading(box);
                h.field.setText("java");
                box.requestFocus();
                h.field.blurInPlace();
                assertSame(box, h.stage.getScene().getFocusOwner());
                List<KeyCode> delivered = new ArrayList<>();
                box.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
                    delivered.add(event.getCode());
                    event.consume();
                });
                for (KeyCode code : List.of(KeyCode.DOWN, KeyCode.ENTER)) {
                    box.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
                }
                assertEquals(List.of(KeyCode.DOWN, KeyCode.ENTER), delivered);
                assertTrue(h.submitted.isEmpty());
                assertTrue(h.field.getHistory().isEmpty());
                h.field.focusInPlace();
                h.key(KeyCode.ENTER);
                assertEquals(1, h.submitted.size());
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void readOnlyEndsThePreviewAndOnlySubmitsTheCurrentQuery() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.useFutures();
                h.field.getHistory().add("java");
                h.field.setText("ja");
                h.key(KeyCode.DOWN);
                h.field.setEditable(false);
                assertEquals("ja", h.field.getText());
                assertFalse(h.field.isLoading());
                h.lastFuture().complete(List.of("late"));
                h.field.setText("  rust  ");
                h.pressInField();
                h.key(KeyCode.DOWN);
                h.field.showSuggestions();
                assertFalse(h.popupOpen());
                assertEquals(List.of("ja"), h.queries);
                assertTrue(h.key(KeyCode.ENTER));
                assertEquals(1, h.submitted.size());
                assertEquals("rust", h.submitted.get(0).getQuery());
                assertNull(h.submitted.get(0).getItem());
                assertEquals(List.of("rust", "java"), h.field.getHistory());
                assertEquals("  rust  ", h.field.getText());
                h.field.setText(" ");
                assertFalse(h.key(KeyCode.ENTER));
                assertEquals(1, h.submitted.size());
                h.field.setEditable(true);
                h.field.setText("ja");
                assertTrue(h.popupOpen());
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void browsingTwoHistoryRowsRestoresANullOriginal() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.field.getHistory().setAll("one", "two");
                h.field.setText(null);
                h.field.showSuggestions();
                h.key(KeyCode.DOWN);
                h.key(KeyCode.DOWN);
                assertEquals("two", h.field.getText());
                h.key(KeyCode.ESCAPE);
                assertNull(h.field.getText());
                h.key(KeyCode.ENTER);
                assertTrue(h.submitted.isEmpty());
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void endingASearchEmptiesThePopupList() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.useAnswers(query -> List.of(query + " result"));
                for (String action : List.of("hide", "submit", "external")) {
                    h.field.setText(action);
                    RXListView<?> rows = h.list();
                    assertEquals(List.of("s:" + action + " result"), h.rows());
                    if (action.equals("submit")) {
                        h.field.setOnSubmitted(event -> assertTrue(rows.getItems().isEmpty()));
                        h.key(KeyCode.ENTER);
                    } else if (action.equals("external")) {
                        h.popupWindow().hide();
                    } else {
                        h.field.hideSuggestions();
                    }
                    assertTrue(rows.getItems().isEmpty(), action);
                }
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void previewFollowsTheCurrentEditionAndConverter() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<Book> h = new SearchFieldHarness<>();
            try {
                Book old = new Book("Java", "978-0-01");
                Book revised = new Book("Java revised", old.isbn());
                h.useFutures();
                h.field.setText("j");
                h.lastFuture().complete(List.of(old));
                h.field.setText("ja");
                h.key(KeyCode.DOWN);
                h.field.setConverter(new StringConverter<>() {
                    @Override
                    public String toString(Book book) {
                        return book.title();
                    }

                    @Override
                    public Book fromString(String text) {
                        throw new UnsupportedOperationException();
                    }
                });
                assertEquals("Java", h.field.getText());
                h.lastFuture().complete(List.of(revised));
                assertEquals("Java revised", h.field.getText());
                assertEquals("Java revised", h.cell(0).getText());
                h.key(KeyCode.ENTER);
                assertSame(revised, h.submitted.get(0).getItem());
                assertEquals("Java revised", h.submitted.get(0).getQuery());

                h.field.setHistory(null);
                h.field.setText("jav");
                h.lastFuture().complete(List.of(revised));
                h.key(KeyCode.DOWN);
                h.field.setConverter(null);
                assertEquals(revised.toString(), h.field.getText());
                h.key(KeyCode.ESCAPE);
                assertEquals("jav", h.field.getText());
            } finally {
                h.close();
            }
        });
    }

    // ==================== Screen reader ====================

    /** A two-line book row; it draws the title and the ISBN, and sets no text. */
    private static final class BookCell extends RXSearchFieldCell<Book> {
        private final Label title = new Label();
        private final Label isbn = new Label();
        private final VBox lines = new VBox(title, isbn);

        @Override
        protected void updateSuggestion(Book item) {
            title.setText(item.title());
            isbn.setText(item.isbn());
            setText(null);
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            setGraphic(lines);
        }
    }

    @Test
    public void aScreenReaderFollowsTheHighlightAndReadsEachRow() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<Book> h = new SearchFieldHarness<>();
            try {
                h.field.setConverter(new StringConverter<>() {
                    @Override
                    public String toString(Book book) {
                        return book == null ? "" : book.title();
                    }

                    @Override
                    public Book fromString(String text) {
                        throw new UnsupportedOperationException();
                    }
                });
                h.field.setCellFactory(view -> new BookCell());
                h.field.getHistory().setAll("java 17");
                h.useAnswers(query -> List.of(new Book("Effective Java", "978-0-13")));
                h.field.setText("java");
                assertEquals(List.of("h:java 17", "s:" + new Book("Effective Java", "978-0-13")), h.rows());
                assertNull(h.field.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM),
                        "no highlighted row to report");

                assertEquals("Recent search: java 17", h.cell(0).queryAccessibleAttribute(AccessibleAttribute.TEXT));
                RXListCell<?> suggestion = h.cell(1);
                assertEquals("Effective Java", suggestion.queryAccessibleAttribute(AccessibleAttribute.TEXT),
                        "the converter text, whatever the application's cell draws");
                assertTrue(suggestion instanceof BookCell);
                assertEquals(AccessibleRole.LIST_ITEM, suggestion.getAccessibleRole(),
                        "the application's cell is the list item");

                h.key(KeyCode.DOWN);
                assertSame(h.cell(0), h.field.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));
                h.key(KeyCode.DOWN);
                assertSame(h.cell(1), h.field.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM));

                h.key(KeyCode.ESCAPE);
                assertNull(h.field.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM),
                        "nothing to report once the popup closes");
            } finally {
                h.close();
            }
        });
    }
}
