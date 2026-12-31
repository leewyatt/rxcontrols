package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.bbcode.BBCodeDocument;
import io.github.leewyatt.rxcontrols.bbcode.BBCodeParser;
import io.github.leewyatt.rxcontrols.bbcode.BBCodeTag;
import io.github.leewyatt.rxcontrols.bbcode.BBCodeTagContext;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.css.CssMetaData;
import javafx.css.PseudoClass;
import javafx.css.Styleable;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.IndexRange;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the properties of {@link RXBBCodeView}, its document and its selection without a skin.
 */
public class RXBBCodeViewTest {

    private static final PseudoClass EMPTY = PseudoClass.getPseudoClass("empty");

    /**
     * Starts the JavaFX toolkit.
     *
     * @throws InterruptedException if the wait is interrupted
     */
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
    }

    // ==================== Content and document ====================

    @Test
    public void defaults() {
        RXBBCodeView view = new RXBBCodeView();
        assertEquals("", view.getContent());
        assertNull(view.getParser());
        assertEquals(BBCodeDocument.empty(), view.getDocument());
        assertNull(view.getPlaceholder());
        assertNull(view.getTagFactory());
        assertNull(view.getImageFactory());
        assertNull(view.getOnLinkActivated());
        assertNull(view.getCodeFontFamily());
        assertEquals(8, view.getParagraphSpacing());
        assertEquals(Region.USE_COMPUTED_SIZE, view.getMaxImageWidth());
        assertEquals(Region.USE_COMPUTED_SIZE, view.getMaxImageHeight());
        assertTrue(view.isSelectable());
        assertFalse(view.isFocusTraversable());
        assertTrue(view.getStyleClass().contains("rx-bbcode-view"));
        assertTrue(view.getPseudoClassStates().contains(EMPTY));
    }

    @Test
    public void contentIsReadAtOnce() {
        RXBBCodeView view = new RXBBCodeView("[b]Hello[/b] world");
        assertEquals("Hello world", view.getDocument().toPlainText());
        assertEquals(11, view.getLength());
        assertFalse(view.getPseudoClassStates().contains(EMPTY));

        view.setContent(null);
        assertNull(view.getContent());
        assertEquals("", view.getDocument().toPlainText());
        assertTrue(view.getPseudoClassStates().contains(EMPTY));
    }

    @Test
    public void contentCanBeBound() {
        StringProperty source = new SimpleStringProperty("one");
        RXBBCodeView view = new RXBBCodeView();
        view.contentProperty().bind(source);
        source.set("[i]two[/i]");
        assertEquals("two", view.getDocument().toPlainText());
    }

    @Test
    public void anotherParserReadsTheContentAgain() {
        RXBBCodeView view = new RXBBCodeView("[b]Hello[/b]");
        view.setParser(BBCodeParser.builder().disable("b").build());
        assertEquals("[b]Hello[/b]", view.getDocument().toPlainText());
        view.setParser(null);
        assertEquals("Hello", view.getDocument().toPlainText());
    }

    @Test
    public void documentStaysTheSameIfNothingOfItChanges() {
        RXBBCodeView view = new RXBBCodeView("[b]Hello[/b]");
        BBCodeDocument document = view.getDocument();
        view.setContent("[B]Hello[/B]");
        assertSame(document, view.getDocument());
    }

    // ==================== Selection ====================

    @Test
    public void selectionIsARangeOfThePlainText() {
        RXBBCodeView view = new RXBBCodeView("[b]Hello[/b]\n\n[list][*]one[*]two[/list]");
        assertEquals("Hello\n\n\u2022 one\n\u2022 two", view.getDocument().toPlainText());
        view.selectAll();
        assertEquals(view.getDocument().toPlainText(), view.getSelectedText());

        view.selectRange(100, 3);
        assertEquals(view.getLength(), view.getAnchor());
        assertEquals(3, view.getCaretPosition());
        assertEquals(new IndexRange(3, view.getLength()), view.getSelection());

        view.selectRange(1, 3);
        view.extendSelection(5);
        assertEquals("ello", view.getSelectedText());
        view.extendSelection(0);
        assertEquals(5, view.getAnchor());
        assertEquals("Hello", view.getSelectedText());

        view.deselect();
        assertEquals("", view.getSelectedText());
        assertEquals(0, view.getCaretPosition());
        view.positionCaret(-4);
        assertEquals(0, view.getCaretPosition());
    }

    @Test
    public void appendedTextKeepsTheSelection() {
        RXBBCodeView view = new RXBBCodeView("Hello");
        view.selectRange(4, 1);
        view.setContent("Hello [b]world[/b]");
        assertEquals("ell", view.getSelectedText());
        assertEquals(4, view.getAnchor());
    }

    @Test
    public void aChangeBehindTheSelectionKeepsIt() {
        RXBBCodeView view = new RXBBCodeView("Hello world");
        view.selectRange(1, 5);
        view.setContent("Hello Ada");
        assertEquals("ello", view.getSelectedText());
        view.setContent("Hell");
        assertEquals("", view.getSelectedText());
    }

    @Test
    public void otherTextClearsTheSelection() {
        RXBBCodeView view = new RXBBCodeView("Hello");
        view.selectAll();
        view.setContent("Good bye");
        assertEquals(new IndexRange(0, 0), view.getSelection());
        assertEquals("", view.getSelectedText());
    }

    @Test
    public void selectionIsNeverLongerThanTheTextOfTheListener() {
        RXBBCodeView view = new RXBBCodeView("Hello world");
        view.selectAll();
        AtomicInteger calls = new AtomicInteger();
        view.selectionProperty().addListener((observable, oldValue, newValue) -> {
            calls.incrementAndGet();
            assertTrue(newValue.getEnd() <= view.getLength());
        });
        view.setContent("Hi");
        assertEquals(1, calls.get());
    }

    // ==================== Tag context ====================

    @Test
    public void tagContextCreatesTheContentOnce() {
        AtomicInteger calls = new AtomicInteger();
        BBCodeTag tag = new BBCodeTag("note", null, Map.of(), "");
        BBCodeTagContext context = new BBCodeTagContext(tag, () -> {
            calls.incrementAndGet();
            return new Region();
        });
        assertSame(tag, context.getTag());
        assertEquals(0, calls.get());
        Node content = context.getContent();
        assertSame(content, context.getContent());
        assertEquals(1, calls.get());
    }

    // ==================== CSS ====================

    @Test
    public void styleablePropertiesTakeTheirValuesFromCss() {
        RXBBCodeView view = new RXBBCodeView("Hello");
        view.setStyle("-rx-paragraph-spacing: 20; -rx-max-image-width: 300; -rx-max-image-height: 200;"
                + "-rx-code-font-family: \"Courier New\"; -fx-focus-traversable: true;");
        StackPane root = new StackPane(view);
        new Scene(root);
        root.applyCss();
        assertEquals(20, view.getParagraphSpacing());
        assertEquals(300, view.getMaxImageWidth());
        assertEquals(200, view.getMaxImageHeight());
        assertEquals("Courier New", view.getCodeFontFamily());
        assertTrue(view.isFocusTraversable());
    }

    @Test
    public void metadataContainsTheOwnProperties() {
        List<String> names = RXBBCodeView.getClassCssMetaData().stream().map(CssMetaData::getProperty).toList();
        assertTrue(names.containsAll(List.of("-rx-paragraph-spacing", "-rx-max-image-width",
                "-rx-max-image-height", "-rx-code-font-family", "-fx-padding")));
        List<CssMetaData<? extends Styleable, ?>> metadata = new RXBBCodeView().getControlCssMetaData();
        assertSame(RXBBCodeView.getClassCssMetaData(), metadata);
    }

    @Test
    public void boundPropertiesAreNotSettableFromCss() {
        RXBBCodeView view = new RXBBCodeView();
        view.codeFontFamilyProperty().bind(new SimpleStringProperty("Arial"));
        view.setStyle("-rx-code-font-family: \"Courier New\";");
        StackPane root = new StackPane(view);
        new Scene(root);
        root.applyCss();
        assertEquals("Arial", view.getCodeFontFamily());
    }
}
