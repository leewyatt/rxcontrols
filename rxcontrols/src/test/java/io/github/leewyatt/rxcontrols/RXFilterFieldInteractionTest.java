package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.skins.RXFilterFieldSkin;
import io.github.leewyatt.rxcontrols.utils.MemoryPreferences;
import io.github.leewyatt.rxcontrols.utils.RXPreferences;
import javafx.beans.InvalidationListener;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Skin;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static io.github.leewyatt.rxcontrols.FilterFieldHarness.click;
import static io.github.leewyatt.rxcontrols.FilterFieldHarness.runOnFx;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests how {@link RXFilterField} opens and closes its history popup, the keys, picking
 * and removing an entry, when the text is recorded (Enter, a picked row, focus moving
 * within the scene) and when it is not (another window, a field that left its scene,
 * a read-only field), bound text, the shared and replaced history list, skin changes,
 * input method composition, and what a screen reader is told about the highlighted row.
 */
public class RXFilterFieldInteractionTest {

    /**
     * Starts the JavaFX toolkit before constructing controls.
     *
     * @throws InterruptedException if the startup wait is interrupted
     */
    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        FilterFieldHarness.startToolkit();
    }

    // ==================== Opening ====================

    @Test
    public void focusAPressAndTypingKeepThePopupClosed() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.getHistory().setAll("java", "javafx");
                h.field.blurInPlace();
                h.field.focusInPlace();
                assertFalse(h.popupOpen(), "gaining focus does not open the popup");
                h.pressInField();
                assertFalse(h.popupOpen(), "nor does a press in the field");
                h.field.setText("j");
                h.field.appendText("ava");
                assertFalse(h.popupOpen(), "nor does typing, even text the history matches");
                assertFalse(h.field.isPopupShowing());
                assertEquals(List.of("j", "java"), h.texts, "the application sees every change of the text");
                assertEquals(List.of("java", "javafx"), h.field.getHistory(), "typing records nothing");
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void downOpensEveryEntryWithoutAHighlight() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.getHistory().setAll("kotlin", "  ", "java 17", null, "scala");
                h.field.setText("java");
                assertTrue(h.key(KeyCode.DOWN));
                assertTrue(h.popupOpen(), "Down opens it");
                assertTrue(h.field.isPopupShowing());
                assertEquals(List.of("kotlin", "java 17", "scala"), h.rows(),
                        "every entry that is not blank, whatever the text is");
                assertEquals(-1, h.highlight(), "opening highlights nothing");
                assertEquals("java", h.field.getText());

                h.field.hideHistory();
                assertFalse(h.popupOpen());
                assertFalse(h.field.isPopupShowing());
                assertEquals("java", h.field.getText(), "hideHistory() leaves the text alone");
                h.field.showHistory();
                assertTrue(h.popupOpen(), "showHistory() opens it");
                assertEquals(-1, h.highlight());
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void downThatCannotOpenIsLeftToTheField() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                assertFalse(h.key(KeyCode.DOWN), "no history: the key goes on");
                assertFalse(h.popupOpen());
                h.field.getHistory().setAll("", "   ");
                assertFalse(h.key(KeyCode.DOWN), "only blank entries");
                ObservableList<String> kept = h.field.getHistory();
                h.field.setHistory(null);
                assertFalse(h.key(KeyCode.DOWN), "no list");
                h.field.showHistory();
                assertFalse(h.popupOpen());

                kept.setAll("java");
                h.field.setHistory(kept);
                h.field.blurInPlace();
                h.field.showHistory();
                assertFalse(h.popupOpen(), "a field without focus does not open its history");
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void theHistoryButtonOpensAndCloses() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.getHistory().setAll("java", "kotlin");
                h.field.setText("sca");
                h.field.selectRange(1, 3);
                Node button = h.historyButton();
                click(button);
                assertTrue(h.popupOpen(), "a click opens the history");
                assertEquals(List.of("java", "kotlin"), h.rows());
                assertEquals(-1, h.highlight());
                assertEquals(0, h.pressesOnField, "the press is kept from the editor of a focused field");
                assertEquals("ca", h.field.getSelectedText(), "so the selection stays");

                click(button);
                assertFalse(h.popupOpen(), "a second click closes it");
                click(button, MouseButton.SECONDARY);
                assertFalse(h.popupOpen(), "a secondary click does nothing");
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void aPressOnTheButtonGivesAnUnfocusedFieldTheFocus() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.getHistory().setAll("java");
                h.ok.requestFocus();
                assertSame(h.ok, h.stage.getScene().getFocusOwner());
                Node button = h.historyButton();
                button.fireEvent(new MouseEvent(MouseEvent.MOUSE_PRESSED, 1, 1, 0, 0, MouseButton.PRIMARY, 1,
                        false, false, false, false, true, false, false, true, false, true, null));
                assertEquals(1, h.pressesOnField, "the press reaches the field");
                assertSame(h.field, h.stage.getScene().getFocusOwner(), "which takes the focus as for any press");
            } finally {
                h.close();
            }
        });
    }

    // ==================== Keys ====================

    @Test
    public void upAndDownMoveOnlyTheHighlight() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.getHistory().setAll("java", "kotlin", "scala");
                h.field.setText("time");
                h.field.positionCaret(2);
                boolean undoable = h.field.isUndoable();
                h.texts.clear();
                assertTrue(h.key(KeyCode.DOWN));
                for (int i = 0; i < 3; i++) {
                    assertTrue(h.key(KeyCode.DOWN));
                    assertEquals(i, h.highlight());
                }
                assertTrue(h.key(KeyCode.DOWN));
                assertEquals(-1, h.highlight(), "Down on the last row goes back to no highlight");
                assertTrue(h.key(KeyCode.UP));
                assertEquals(2, h.highlight(), "Up with no highlight goes to the last row");
                assertTrue(h.key(KeyCode.UP));
                assertTrue(h.key(KeyCode.UP));
                assertEquals(0, h.highlight());
                assertTrue(h.key(KeyCode.UP));
                assertEquals(-1, h.highlight());

                assertTrue(h.texts.isEmpty(), "the text never changes while the highlight moves");
                assertEquals("time", h.field.getText());
                assertEquals(2, h.field.getCaretPosition(), "nor does the caret");
                assertEquals(undoable, h.field.isUndoable());
                assertEquals(List.of("java", "kotlin", "scala"), h.field.getHistory());
                assertEquals(0, h.actions);
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void pageKeysMoveByAPageAndStopAtTheEnds() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                List<String> entries = IntStream.range(0, 30).mapToObj(i -> "java " + i).collect(Collectors.toList());
                h.field.getHistory().setAll(entries);
                h.key(KeyCode.DOWN);
                h.list();
                assertTrue(h.key(KeyCode.PAGE_DOWN));
                assertEquals(0, h.highlight(), "Page Down from no highlight starts at the first row");
                assertTrue(h.key(KeyCode.PAGE_DOWN));
                int pageEnd = h.highlight();
                assertTrue(pageEnd > 1 && pageEnd < entries.size() - 1, "then goes to the end of the page");
                for (int i = 0; i < 12; i++) {
                    h.key(KeyCode.PAGE_DOWN);
                    h.highlight();
                }
                assertEquals(29, h.highlight(), "stops at the last row");
                for (int i = 0; i < 12; i++) {
                    h.key(KeyCode.PAGE_UP);
                    h.highlight();
                }
                assertEquals(0, h.highlight(), "and at the first");
                assertFalse(h.key(KeyCode.HOME), "Home moves the caret");
                assertFalse(h.key(KeyCode.END), "End moves the caret");
                assertEquals("", h.field.getText());
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void keysOnAClosedPopupAreLeftToTheField() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.getHistory().setAll("java");
                h.field.setText("kotlin");
                for (KeyCode code : List.of(KeyCode.UP, KeyCode.PAGE_DOWN, KeyCode.PAGE_UP, KeyCode.HOME,
                        KeyCode.END)) {
                    assertFalse(h.key(code), code + " on a closed popup");
                }
                assertFalse(h.key(KeyCode.DELETE, true), "Shift+Delete on a closed popup");
                assertFalse(h.popupOpen());
                assertEquals(List.of("java"), h.field.getHistory());
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void keysWithControlAltOrMetaAreLeftToTheWindow() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.getHistory().setAll("java 17");
                h.field.setText("java");
                assertFalse(h.modifiedKey(KeyCode.DOWN, false, true, false), "Alt+Down on a closed popup");
                assertFalse(h.popupOpen());
                h.key(KeyCode.DOWN);
                for (KeyCode code : List.of(KeyCode.ENTER, KeyCode.DOWN, KeyCode.UP, KeyCode.ESCAPE)) {
                    assertFalse(h.modifiedKey(code, true, false, false), "Control+" + code);
                    assertFalse(h.modifiedKey(code, false, true, false), "Alt+" + code);
                    assertFalse(h.modifiedKey(code, false, false, true), "Meta+" + code);
                }
                assertTrue(h.popupOpen());
                assertEquals(-1, h.highlight());
                assertEquals("java", h.field.getText());
                assertEquals(List.of("java 17"), h.field.getHistory());
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void aFocusedSlotNodeKeepsItsOwnKeys() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.getHistory().setAll("java");
                Button slot = new Button("in");
                h.field.setLeading(slot);
                for (KeyCode code : List.of(KeyCode.DOWN, KeyCode.ENTER, KeyCode.ESCAPE)) {
                    slot.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
                }
                assertFalse(h.popupOpen(), "a key of a node in a slot is not the field's");
                assertEquals(List.of("java"), h.field.getHistory());
            } finally {
                h.close();
            }
        });
    }

    // ==================== Picking ====================

    @Test
    public void enterOnAHighlightedRowWritesItOnceAndMovesItToTheFront() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.getHistory().setAll("java", "kotlin", "scala");
                h.field.setText("ti");
                h.texts.clear();
                h.key(KeyCode.DOWN);
                h.key(KeyCode.DOWN);
                h.key(KeyCode.DOWN);
                assertEquals(1, h.highlight());
                assertTrue(h.key(KeyCode.ENTER), "Enter on a row is consumed");
                assertEquals(List.of("kotlin"), h.texts, "the text changes once, to the entry");
                assertEquals(6, h.field.getCaretPosition());
                assertFalse(h.popupOpen());
                assertFalse(h.field.isPopupShowing());
                assertEquals(List.of("kotlin", "java", "scala"), h.field.getHistory(), "the entry moves to the front");
                assertEquals(0, h.actions, "no ActionEvent for this Enter");
                assertEquals(0, h.defaults);
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void aClickOnARowPicksIt() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.getHistory().setAll("java", "  kotlin  ");
                h.key(KeyCode.DOWN);
                h.texts.clear();
                click(h.cell(1));
                assertEquals(List.of("kotlin"), h.texts, "the entry is written without its surrounding space");
                assertFalse(h.popupOpen());
                assertEquals(List.of("kotlin", "java"), h.field.getHistory());

                h.key(KeyCode.DOWN);
                h.texts.clear();
                click(h.cell(0));
                assertTrue(h.texts.isEmpty(), "picking the entry the field already holds changes nothing");
                assertFalse(h.popupOpen());
                assertEquals(List.of("kotlin", "java"), h.field.getHistory());
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void aTextListenerMayTakeTheFieldAwayWhileARowIsPicked() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.getHistory().setAll("java", "kotlin");
                h.field.textProperty().addListener((obs, oldText, text) -> {
                    h.root.getChildren().remove(h.field);
                    h.field.setSkin(null);
                });
                h.key(KeyCode.DOWN);
                h.key(KeyCode.DOWN);
                h.key(KeyCode.DOWN);
                assertDoesNotThrow(() -> h.key(KeyCode.ENTER));
                assertEquals("kotlin", h.field.getText());
                assertNull(h.field.getScene());
                assertFalse(h.field.isPopupShowing());
            } finally {
                h.close();
            }
        });
    }

    // ==================== Enter ====================

    @Test
    public void enterWithoutAHighlightRecordsAndGoesOnToOnAction() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.getHistory().setAll("java", "kotlin");
                h.field.setText("  Scala ");
                h.key(KeyCode.DOWN);
                assertTrue(h.popupOpen());
                assertFalse(h.key(KeyCode.ENTER), "Enter without a highlight is not consumed");
                assertFalse(h.popupOpen(), "it closes the popup");
                assertEquals(List.of("Scala", "java", "kotlin"), h.field.getHistory(), "and records the stripped text");
                assertEquals("  Scala ", h.field.getText(), "the text itself is left as typed");
                assertEquals(1, h.actions, "onAction runs as for a plain text field");
                assertEquals(1, h.defaults, "and so does the default button");

                h.field.setText("JAVA");
                assertFalse(h.key(KeyCode.ENTER), "the same on a closed popup");
                assertEquals(List.of("JAVA", "Scala", "kotlin"), h.field.getHistory(),
                        "the newer spelling replaces the entry that differs only in case");
                assertEquals(2, h.actions);

                h.field.setText("   ");
                assertFalse(h.key(KeyCode.ENTER));
                assertEquals(List.of("JAVA", "Scala", "kotlin"), h.field.getHistory(), "blank text is not recorded");
                assertEquals(3, h.actions);
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void recordingTrimsToTheCapacityAndZeroRecordsNothing() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.getHistory().setAll("java", "kotlin");
                h.field.setHistoryCapacity(2);
                h.field.setText("scala");
                h.key(KeyCode.ENTER);
                assertEquals(List.of("scala", "java"), h.field.getHistory());

                h.field.setHistoryCapacity(0);
                h.field.setText("rust");
                h.key(KeyCode.ENTER);
                assertEquals(List.of("scala", "java"), h.field.getHistory(), "a capacity of 0 records nothing");
                h.field.setText("");
                h.key(KeyCode.DOWN);
                assertEquals(List.of("scala", "java"), h.rows(), "but still shows what is kept");
                h.key(KeyCode.DOWN);
                h.key(KeyCode.DOWN);
                assertTrue(h.key(KeyCode.ENTER));
                assertEquals("java", h.field.getText(), "and an entry can still be picked");
                assertEquals(List.of("scala", "java"), h.field.getHistory());

                ObservableList<String> kept = h.field.getHistory();
                h.field.setHistoryCapacity(30);
                h.field.setHistory(null);
                h.field.setText("go");
                assertFalse(h.key(KeyCode.ENTER));
                assertEquals(List.of("scala", "java"), kept, "without a list nothing is recorded");
            } finally {
                h.close();
            }
        });
    }

    // ==================== Closing ====================

    @Test
    public void typingOrComposingClosesAnOpenPopup() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.getHistory().setAll("java", "kotlin");
                h.key(KeyCode.DOWN);
                h.key(KeyCode.DOWN);
                h.field.appendText("k");
                assertFalse(h.popupOpen(), "typing closes it");
                assertFalse(h.field.isPopupShowing());
                assertEquals("k", h.field.getText());

                h.key(KeyCode.DOWN);
                assertTrue(h.popupOpen());
                assertEquals(-1, h.highlight(), "the highlight does not survive a close");
                h.compose("こ");
                assertFalse(h.popupOpen(), "the start of a composition closes it");
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void everyOtherWayOfClosingLeavesTheTextAndTheHistoryAlone() throws InterruptedException {
        List<String> ways = List.of("escape", "window loses focus", "hideHistory", "click elsewhere",
                "owner hidden", "read-only", "leaves the scene");
        for (String way : ways) {
            runOnFx(() -> {
                FilterFieldHarness h = new FilterFieldHarness();
                try {
                    h.field.getHistory().setAll("java");
                    h.field.setText("kot");
                    h.key(KeyCode.DOWN);
                    h.key(KeyCode.DOWN);
                    assertTrue(h.popupOpen(), way);
                    switch (way) {
                        case "escape" -> assertTrue(h.key(KeyCode.ESCAPE));
                        case "window loses focus" -> h.field.blurInPlace();
                        case "hideHistory" -> h.field.hideHistory();
                        case "click elsewhere" -> h.popupWindow().hide();
                        case "owner hidden" -> h.stage.hide();
                        case "read-only" -> h.field.setEditable(false);
                        default -> {
                            h.root.getChildren().remove(h.field);
                            // What the scene does on its next pulse for a focus owner that left it.
                            h.field.blurInPlace();
                        }
                    }
                    assertFalse(h.popupOpen(), way);
                    assertFalse(h.field.isPopupShowing(), way);
                    assertEquals("kot", h.field.getText(), way);
                    assertEquals(List.of("java"), h.field.getHistory(), way + " records nothing");
                } finally {
                    h.close();
                }
            });
        }
    }

    @Test
    public void tabClosesThePopupAndMovesTheFocusOn() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.getHistory().setAll("java");
                h.field.setText("kot");
                h.key(KeyCode.DOWN);
                h.key(KeyCode.DOWN);
                assertFalse(h.key(KeyCode.TAB), "Tab is not consumed");
                assertFalse(h.popupOpen());
                assertEquals("kot", h.field.getText(), "the highlighted entry is not picked");
                assertSame(h.ok, h.stage.getScene().getFocusOwner(), "focus moves on as usual");
                assertEquals(List.of("kot", "java"), h.field.getHistory(),
                        "and the text is recorded, as whenever focus moves within the scene");
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void aPopupClosedFromOutsideOpensAgain() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.getHistory().setAll("java");
                h.key(KeyCode.DOWN);
                h.popupWindow().hide();
                assertFalse(h.field.isPopupShowing());
                assertTrue(h.key(KeyCode.DOWN), "Down opens it again, it does not move a highlight nobody sees");
                assertTrue(h.popupOpen());
                assertEquals(-1, h.highlight());
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void escapeClosesThenClearsThenReachesTheCancelButton() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.getHistory().setAll("javafx");
                h.field.setText("java");
                h.key(KeyCode.DOWN);
                assertTrue(h.key(KeyCode.ESCAPE));
                assertFalse(h.popupOpen());
                assertEquals("java", h.field.getText(), "first Escape only closes the popup");
                assertEquals(0, h.cancels);

                assertTrue(h.key(KeyCode.ESCAPE));
                assertEquals("", h.field.getText(), "second Escape clears the text");
                assertEquals(0, h.cancels);

                assertFalse(h.key(KeyCode.ESCAPE));
                assertEquals(1, h.cancels, "third Escape reaches the dialog");
                assertEquals(List.of("javafx"), h.field.getHistory(), "Escape records nothing");

                h.field.setClearable(false);
                h.field.setText("java");
                assertFalse(h.key(KeyCode.ESCAPE), "a field that is not clearable lets Escape go on");
                assertEquals("java", h.field.getText());
                assertEquals(2, h.cancels);
            } finally {
                h.close();
            }
        });
    }

    // ==================== Removing ====================

    @Test
    public void shiftDeleteRemovesTheHighlightedEntryAndTheHighlightStaysInPlace() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.getHistory().setAll("java 8", "java 11", "java 17");
                h.field.setText("ja");
                h.key(KeyCode.DOWN);
                assertFalse(h.key(KeyCode.DELETE, true), "nothing highlighted: Shift+Delete is the field's");
                h.key(KeyCode.DOWN);
                h.key(KeyCode.DOWN);
                assertTrue(h.key(KeyCode.DELETE, true));
                assertEquals(List.of("java 8", "java 17"), h.field.getHistory());
                assertEquals(List.of("java 8", "java 17"), h.rows());
                assertEquals(1, h.highlight(), "the highlight stays where the removed row was");

                assertTrue(h.key(KeyCode.DELETE, true));
                assertEquals(0, h.highlight(), "after the last row it lands on the one before");
                assertTrue(h.key(KeyCode.DELETE, true));
                assertTrue(h.field.getHistory().isEmpty());
                assertFalse(h.popupOpen(), "no entry left: the popup closes");
                assertEquals("ja", h.field.getText(), "removing never changes the text");
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void theRemoveButtonRemovesWithoutPicking() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.getHistory().setAll("java 8", "java 11", "java 17");
                h.key(KeyCode.DOWN);
                h.key(KeyCode.DOWN);
                click(h.cell(0).lookup(".remove-button"));
                assertEquals(List.of("java 11", "java 17"), h.field.getHistory());
                assertTrue(h.popupOpen());
                assertEquals(0, h.highlight(), "a removed highlighted row hands the highlight to the next one");
                assertEquals("", h.field.getText(), "neither the row nor the next one is picked");

                click(h.cell(1).lookup(".remove-button"));
                assertEquals(List.of("java 11"), h.field.getHistory());
                assertEquals(0, h.highlight(), "removing another row keeps the highlight on its row");
                assertEquals("", h.field.getText());
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void onlyThePrimaryButtonPicksOrRemovesAndTheRemoveButtonKeepsTheHighlight()
            throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.getHistory().setAll("java 8", "java 11", "java 17", "java 21");
                h.key(KeyCode.DOWN);
                h.key(KeyCode.DOWN);
                click(h.cell(3).lookup(".remove-button"));
                assertEquals(List.of("java 8", "java 11", "java 17"), h.field.getHistory());
                assertEquals(0, h.highlight(), "a press on the remove button does not highlight its row");

                click(h.cell(2).lookup(".remove-button"), MouseButton.SECONDARY);
                assertEquals(List.of("java 8", "java 11", "java 17"), h.field.getHistory(),
                        "the secondary button removes nothing");
                click(h.cell(2), MouseButton.SECONDARY);
                assertTrue(h.popupOpen(), "and picks nothing");
                assertEquals("", h.field.getText());
            } finally {
                h.close();
            }
        });
    }

    // ==================== Recording on focus loss ====================

    @Test
    public void focusMovingToAnotherNodeOfTheSceneRecordsTheText() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.getHistory().setAll("java");
                h.field.setText(" kotlin ");
                h.key(KeyCode.DOWN);
                h.ok.requestFocus();
                assertSame(h.ok, h.stage.getScene().getFocusOwner());
                assertFalse(h.field.isFocused());
                assertFalse(h.popupOpen(), "the popup closes");
                assertEquals(List.of("kotlin", "java"), h.field.getHistory(), "the text is recorded");
                assertEquals(" kotlin ", h.field.getText());

                h.field.focusInPlace();
                h.field.setText("");
                h.ok.requestFocus();
                assertEquals(List.of("kotlin", "java"), h.field.getHistory(), "an empty field records nothing");
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void theBuiltInRowShowsTheEntryBetweenTheIconAndTheRemoveButton() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.getHistory().setAll("java", "kotlin");
                h.key(KeyCode.DOWN);
                RXListCell<?> row = h.cell(1);
                assertSame(h.list(), row.getListView(), "the row is a cell of the popup's list");
                assertTrue(row.getStyleClass().contains("filter-history-cell"));
                List<Node> parts = ((Parent) row.lookup(".container")).getChildrenUnmodifiable();
                assertEquals(3, parts.size());
                assertTrue(parts.get(0).getStyleClass().contains("history-icon"));
                assertTrue(((Region) parts.get(0)).getWidth() > 0.0, "the theme draws the icon");
                assertEquals("kotlin", ((Label) parts.get(1)).getText());
                assertTrue(parts.get(2).getStyleClass().contains("remove-button"));
                assertEquals("Remove kotlin", parts.get(2).getAccessibleText());
                assertEquals("Recent search: kotlin", row.queryAccessibleAttribute(AccessibleAttribute.TEXT));
                Region viewport = (Region) h.list().lookup(".viewport");
                assertTrue(viewport.getBackground() == null || viewport.getBackground().getFills().stream()
                        .allMatch(fill -> Color.TRANSPARENT.equals(fill.getFill())),
                        "the popup card's fill shows through the list");
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void cellFactoryCreatesTheRowsOfThePopupList() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.setCellFactory(view -> new RXListCell<>() {
                    @Override
                    protected void updateItem(String item, boolean empty) {
                        super.updateItem(item, empty);
                        setText(empty || item == null ? null : "earlier " + item);
                    }
                });
                h.field.getHistory().setAll("java", "kotlin", "scala");
                h.key(KeyCode.DOWN);
                assertTrue(h.popupOpen());
                RXListCell<?> row = h.cell(1);
                assertEquals("earlier kotlin", row.getText(), "the application's cell is the row");
                assertSame(h.list(), row.getListView());
                assertNull(row.lookup(".remove-button"), "it replaces the built-in row, the remove button included");

                h.key(KeyCode.DOWN);
                assertTrue(h.cell(0).isSelected(), "the highlight is the cell's selected state");
                assertTrue(h.key(KeyCode.DELETE, true));
                assertEquals(List.of("kotlin", "scala"), h.field.getHistory(), "Shift+Delete still removes");

                click(h.cell(1));
                assertEquals("scala", h.field.getText(), "a click on the row picks its entry");

                h.key(KeyCode.DOWN);
                h.field.setCellFactory(null);
                assertEquals("scala", ((Label) h.cell(0).lookup(".container > .label")).getText(),
                        "without a factory the built-in row is back");
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void aButtonInAnApplicationCellActsWithoutPickingTheRow() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.setCellFactory(view -> new RemovableCell(h.field));
                h.field.getHistory().setAll("java", "kotlin", "scala");
                h.key(KeyCode.DOWN);
                h.key(KeyCode.DOWN);
                click(h.cell(1).lookup(".button"));
                assertEquals(List.of("java", "scala"), h.field.getHistory(), "the cell's button removed its entry");
                assertTrue(h.popupOpen(), "the row under the button is not picked");
                assertEquals("", h.field.getText());
                assertEquals(0, h.highlight(), "nor highlighted");

                click(h.cell(1));
                assertEquals("scala", h.field.getText(), "a click beside the button picks the row");
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void rowsShareTheFixedHeightAndTheListStopsAtTheVisibleRowCount() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.getHistory().setAll(IntStream.range(0, 12).mapToObj(i -> "java " + i)
                        .collect(Collectors.toList()));
                h.field.setVisibleRowCount(5);
                h.key(KeyCode.DOWN);
                RXListView<String> list = h.list();
                double rowHeight = list.getFixedCellSize();
                double insets = list.snappedTopInset() + list.snappedBottomInset();
                assertEquals(rowHeight, h.cell(0).getHeight(), 1.0);
                assertEquals(5 * rowHeight + insets, list.getHeight(), 1.0, "five rows, then the list scrolls");
                assertTrue(list.lookup(".scroll-bar").isVisible());

                h.field.hideHistory();
                h.field.setVisibleRowCount(20);
                h.field.showHistory();
                list = h.list();
                assertEquals(12 * rowHeight + insets, list.getHeight(), 1.0, "every entry fits");
                assertFalse(list.lookup(".scroll-bar").isVisible());
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void withRecordOnFocusLostOffOnlyEnterAndAPickedRowRecord() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.setRecordOnFocusLost(false);
                h.field.getHistory().setAll("java");
                h.field.setText("kot");
                h.key(KeyCode.DOWN);
                h.ok.requestFocus();
                assertSame(h.ok, h.stage.getScene().getFocusOwner());
                assertFalse(h.popupOpen(), "the popup still closes");
                assertEquals(List.of("java"), h.field.getHistory(), "focus moving on records nothing");

                h.field.focusInPlace();
                h.key(KeyCode.TAB);
                assertSame(h.ok, h.stage.getScene().getFocusOwner());
                assertEquals(List.of("java"), h.field.getHistory(), "nor does Tab");

                h.field.focusInPlace();
                h.key(KeyCode.ENTER);
                assertEquals(List.of("kot", "java"), h.field.getHistory(), "Enter records");
                h.key(KeyCode.DOWN);
                h.key(KeyCode.DOWN);
                h.key(KeyCode.DOWN);
                h.key(KeyCode.ENTER);
                assertEquals(List.of("java", "kot"), h.field.getHistory(), "and so does a picked row");

                h.field.setRecordOnFocusLost(true);
                h.field.setText("gradle");
                h.ok.requestFocus();
                assertEquals(List.of("gradle", "java", "kot"), h.field.getHistory(),
                        "switched back on, it applies to the next focus change");
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void aWindowLosingFocusRecordsNothing() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.getHistory().setAll("java");
                h.field.setText("kot");
                // A window that loses focus clears the focused state of its focus owner
                // and leaves the owner in place.
                h.field.blurInPlace();
                assertSame(h.field, h.stage.getScene().getFocusOwner());
                assertEquals(List.of("java"), h.field.getHistory(), "half a word is not recorded");
            } finally {
                h.close();
            }
        });
    }

    // ==================== Bound text and read-only ====================

    @Test
    public void boundTextKeepsThePopupClosedAndIsStillRecorded() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.getHistory().setAll("java");
                SimpleStringProperty model = new SimpleStringProperty("kotlin");
                h.field.textProperty().bind(model);
                assertFalse(h.key(KeyCode.DOWN), "a picked entry could not be written: Down is left alone");
                h.field.showHistory();
                click(h.historyButton());
                assertFalse(h.popupOpen());

                assertFalse(h.key(KeyCode.ENTER));
                assertEquals(List.of("kotlin", "java"), h.field.getHistory(), "Enter records the bound text");
                model.set("scala");
                h.ok.requestFocus();
                assertEquals(List.of("scala", "kotlin", "java"), h.field.getHistory(), "and so does leaving the field");

                h.field.focusInPlace();
                assertFalse(h.key(KeyCode.ESCAPE), "bound text cannot be cleared");
                assertEquals("scala", h.field.getText());
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void aReadOnlyFieldOpensNothingAndRecordsNothing() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.getHistory().setAll("java");
                h.field.setText("kotlin");
                h.field.setEditable(false);
                assertFalse(h.key(KeyCode.DOWN));
                h.field.showHistory();
                assertFalse(h.popupOpen());
                assertFalse(h.key(KeyCode.ENTER));
                assertEquals(1, h.actions, "Enter still reaches onAction");
                assertFalse(h.key(KeyCode.ESCAPE));
                assertEquals("kotlin", h.field.getText(), "Escape does not clear it");
                h.ok.requestFocus();
                assertEquals(List.of("java"), h.field.getHistory(), "nothing is recorded");

                h.field.setEditable(true);
                h.field.focusInPlace();
                assertTrue(h.key(KeyCode.DOWN), "an editable field opens its history again");
            } finally {
                h.close();
            }
        });
    }

    // ==================== History list ====================

    @Test
    public void twoFieldsSharingOneListSeeEachOthersEntries() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness a = new FilterFieldHarness();
            FilterFieldHarness b = new FilterFieldHarness();
            try {
                ObservableList<String> shared = FXCollections.observableArrayList("kotlin");
                a.field.setHistory(shared);
                b.field.setHistory(shared);
                b.key(KeyCode.DOWN);
                assertEquals(List.of("kotlin"), b.rows());

                a.field.setText("java");
                a.key(KeyCode.ENTER);
                assertEquals(List.of("java", "kotlin"), b.rows(), "the open popup shows the new entry at once");
            } finally {
                a.close();
                b.close();
            }
        });
    }

    @Test
    public void theApplicationsChangesToTheListShowInTheOpenPopup() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.getHistory().setAll("java", "kotlin");
                h.key(KeyCode.DOWN);
                h.key(KeyCode.DOWN);
                h.key(KeyCode.DOWN);
                assertEquals(1, h.highlight());
                h.field.getHistory().add(0, "scala");
                assertEquals(List.of("scala", "java", "kotlin"), h.rows());
                assertEquals(2, h.highlight(), "the highlight follows its entry");
                h.field.getHistory().remove("kotlin");
                assertEquals(List.of("scala", "java"), h.rows());
                assertEquals(-1, h.highlight(), "and goes with it");

                ObservableList<String> other = FXCollections.observableArrayList("rust");
                ObservableList<String> old = h.field.getHistory();
                h.field.setHistory(other);
                assertEquals(List.of("rust"), h.rows(), "a replaced list shows at once");
                old.add("go");
                assertEquals(List.of("rust"), h.rows(), "the old list is no longer watched");

                other.clear();
                assertFalse(h.popupOpen(), "no rows left: the popup closes");
                assertFalse(h.field.isPopupShowing());
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void aListFromPreferencesSavesEachChangedRecordOnce() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                MemoryPreferences store = new MemoryPreferences();
                RXPreferences.putList(store, "history", List.of("kotlin"));
                ObservableList<String> history = RXPreferences.observableList(store, "history");
                List<List<String>> seen = new ArrayList<>();
                history.addListener((InvalidationListener) observable -> seen.add(List.copyOf(history)));
                h.field.setHistory(history);

                h.field.setText("java");
                h.key(KeyCode.ENTER);
                assertEquals(List.of(List.of("java", "kotlin")), seen, "observers see one change, the final order");
                assertEquals(List.of("java", "kotlin"), RXPreferences.getList(store, "history"));

                store.resetCounts();
                h.key(KeyCode.ENTER);
                h.ok.requestFocus();
                assertEquals(1, seen.size(), "the same text again leaves the list alone");
                assertEquals(0, store.puts());
                assertEquals(0, store.removes());
            } finally {
                h.close();
            }
        });
    }

    // ==================== Skin ====================

    @Test
    public void aReplacedSkinClosesThePopupAndTheNewOneHandlesEachKeyOnce() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.getHistory().setAll("java", "kotlin", "scala");
                h.key(KeyCode.DOWN);
                assertTrue(h.field.isPopupShowing());
                Skin<?> old = h.field.getSkin();
                h.field.setSkin(new RXFilterFieldSkin(h.field) {
                });
                assertFalse(h.popupOpen(), "the old skin's popup is gone");
                assertFalse(h.field.isPopupShowing());

                assertTrue(h.key(KeyCode.DOWN));
                assertTrue(h.popupOpen());
                assertTrue(h.key(KeyCode.DOWN));
                assertEquals(0, h.highlight(), "one Down moves the highlight one row");
                h.field.setText("go");
                h.key(KeyCode.ENTER);
                assertEquals(List.of("go", "java", "kotlin", "scala"), h.field.getHistory());

                old.dispose();
                assertTrue(h.key(KeyCode.DOWN), "disposing the old skin again changes nothing");
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void aDisposedSkinStopsListening() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                ObservableList<String> history = h.field.getHistory();
                history.setAll("java");
                h.key(KeyCode.DOWN);
                assertEquals(4.0, h.popupGap(), 1.0, "the popup opens a little under the field");
                RXListView<?> list = h.list();
                h.field.setSkin(null);
                assertFalse(h.popupOpen());
                assertTrue(list.getItems().isEmpty(), "a removed skin drops the rows of its popup");
                assertFalse(h.field.isPopupShowing());
                assertFalse(h.key(KeyCode.DOWN));
                assertFalse(h.popupOpen());
                h.field.setText("kotlin");
                h.key(KeyCode.ENTER);
                h.ok.requestFocus();
                assertEquals(List.of("java"), history, "nothing is recorded without the skin");
                history.add("scala");
                assertFalse(h.field.isPopupShowing());
            } finally {
                h.close();
            }
        });
    }

    // ==================== Input method ====================

    @Test
    public void compositionIsLeftToTheInputMethodUntilItCommits() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.getHistory().setAll("じゃば");
                h.compose("じゃ");
                assertEquals("じゃ", h.field.getText());
                for (KeyCode code : List.of(KeyCode.DOWN, KeyCode.UP, KeyCode.ENTER, KeyCode.ESCAPE)) {
                    assertFalse(h.key(code), code + " belongs to the input method while composing");
                }
                h.field.showHistory();
                click(h.historyButton());
                assertFalse(h.popupOpen(), "the history stays closed while composing");
                assertEquals(List.of("じゃば"), h.field.getHistory(), "Enter in a composition records nothing");
                assertEquals("じゃ", h.field.getText(), "and Escape does not clear");

                h.commit("じゃ");
                assertEquals("じゃ", h.field.getText());
                assertFalse(h.popupOpen(), "committing opens nothing");
                assertTrue(h.key(KeyCode.DOWN), "keys work again after the commit");
                assertTrue(h.popupOpen());
            } finally {
                h.close();
            }
        });
    }

    // ==================== Screen reader ====================

    @Test
    public void aScreenReaderFollowsTheHighlight() throws InterruptedException {
        runOnFx(() -> {
            FilterFieldHarness h = new FilterFieldHarness();
            try {
                h.field.getHistory().setAll("java 17", "kotlin");
                h.key(KeyCode.DOWN);
                assertNull(h.field.queryAccessibleAttribute(AccessibleAttribute.FOCUS_ITEM),
                        "no highlighted row to report");
                assertEquals("Recent search: java 17", h.cell(0).queryAccessibleAttribute(AccessibleAttribute.TEXT));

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

    // A whole row with a button of its own that removes the entry.
    private static final class RemovableCell extends RXListCell<String> {

        private final Button remove = new Button("x");

        RemovableCell(RXFilterField field) {
            remove.setFocusTraversable(false);
            remove.setOnAction(event -> field.getHistory().remove(getItem()));
        }

        @Override
        protected void updateItem(String item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                setGraphic(null);
            } else {
                setText(item);
                setGraphic(remove);
            }
        }
    }
}
