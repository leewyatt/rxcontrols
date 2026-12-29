package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.bbcode.BBCodeDocument;
import io.github.leewyatt.rxcontrols.bbcode.BBCodeParser;
import io.github.leewyatt.rxcontrols.bbcode.BBCodeTag;
import io.github.leewyatt.rxcontrols.event.RXBBCodeLinkEvent;
import io.github.leewyatt.rxcontrols.internal.BBCodeViewAccess;
import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.internal.bbcode.DocumentText;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.skins.RXBBCodeViewSkin;
import io.github.leewyatt.rxcontrols.utils.RXMath;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.beans.value.WritableValue;
import javafx.css.CssMetaData;
import javafx.css.PseudoClass;
import javafx.css.SimpleStyleableDoubleProperty;
import javafx.css.SimpleStyleableStringProperty;
import javafx.css.StyleOrigin;
import javafx.css.Styleable;
import javafx.css.StyleableProperty;
import javafx.css.converter.SizeConverter;
import javafx.css.converter.StringConverter;
import javafx.event.EventHandler;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.control.Control;
import javafx.scene.control.IndexRange;
import javafx.scene.control.Skin;
import javafx.scene.image.Image;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.Region;
import javafx.util.Callback;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Shows text with BBCode, the markup of forums and game communities, as rich text that the reader
 * can select and copy.
 *
 * <pre>{@code
 * RXBBCodeView view = new RXBBCodeView("[b]Hello[/b], see [url=https://example.com]this page[/url].");
 * view.setOnLinkActivated(event -> getHostServices().showDocument(event.getHref()));
 * }</pre>
 *
 * <p>It shows formatted text, links, images, headings, lists, tables, quotes, code, and spoilers that
 * stay hidden until the reader opens them. Which tags and addresses are allowed is up to the
 * {@link #parserProperty() parser}. A mistake in the text never fails: what is not valid BBCode is
 * shown as it was written, and listed in the {@linkplain BBCodeDocument#warnings() warnings} of the
 * {@link #documentProperty() document}.
 *
 * <p>The view is as high as its content and does not scroll. Put it into a
 * {@link javafx.scene.control.ScrollPane ScrollPane} that fits its content to the width for long texts;
 * it scrolls along when the reader selects text past the edge. When the content changes, only the
 * paragraphs and blocks that differ are created anew, so text can be appended while it arrives.
 *
 * <h2>Tags of the application</h2>
 *
 * <p>A tag that stands for an address, like {@code [user=42]Ada[/user]}, needs nothing but
 * {@link BBCodeParser.Builder#linkTag BBCodeParser.Builder.linkTag}. For everything else, add the tag
 * to the parser and create its node in the {@link #tagFactoryProperty() tagFactory}:
 *
 * <pre>{@code
 * view.setParser(BBCodeParser.builder().inlineTag("emoji", BBCodeParser.Content.TEXT).build());
 * view.setTagFactory(context -> {
 *     Image image = emojis.get(context.getTag().text());
 *     return image == null ? null : new ImageView(image);
 * });
 * view.setContent("Nice! [emoji]tada[/emoji]");
 * }</pre>
 *
 * <p>Without a node, the content of the tag is shown, here the name. It is also what is copied.
 *
 * <h2>Safety</h2>
 *
 * <p>The text can come from anywhere. Links and images only accept the schemes that the parser allows,
 * a value is never used as CSS, sizes are limited, and reading takes time in proportion to the length
 * of the text. The view never opens a link by itself. It does load the images of the text, which
 * tells their server the address of the reader; set an {@link #imageFactoryProperty() imageFactory}
 * to load them in another way or not at all.
 *
 * <p>A parser that allows {@link BBCodeParser.Builder#styleClasses(boolean) style classes} or
 * {@link BBCodeParser.Builder#inlineStyles(boolean) inline styles} gives up a part of this. Only use
 * one for text that you trust, like your own announcements, and never for the text of users.
 */
public class RXBBCodeView extends Control {

    // ==================== Constants ====================

    private static final String DEFAULT_STYLE_CLASS = "rx-bbcode-view";

    private static final double DEFAULT_PARAGRAPH_SPACING = 8;

    private static final PseudoClass EMPTY_PSEUDO_CLASS = PseudoClass.getPseudoClass("empty");

    static {
        BBCodeViewAccess.setTextReader(view -> view.text);
    }

    // The plain text of the document. The skin gets it before the document changes.
    private DocumentText text = DocumentText.of(BBCodeDocument.empty());

    // ==================== Constructors ====================

    /**
     * Creates an empty view.
     */
    public RXBBCodeView() {
        this("");
    }

    /**
     * Creates a view of a text.
     *
     * @param content the text with BBCode; {@code null} is treated as empty
     */
    public RXBBCodeView(String content) {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        // Like the initial value of a style sheet, so that one can still change it. The cast to
        // WritableValue makes the other one a checked cast.
        ((StyleableProperty<Boolean>) (WritableValue<Boolean>) focusTraversableProperty())
                .applyStyle(null, Boolean.FALSE);
        updateEmptyPseudoClass();
        setContent(content);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXBBCodeViewSkin(this);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Returns {@link Orientation#HORIZONTAL}: the text wraps, so the height depends on the width.
     */
    @Override
    public Orientation getContentBias() {
        return Orientation.HORIZONTAL;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Returns {@code false}: the links in the text are the Tab stops. A click still focuses the view,
     * for the shortcuts.
     */
    @Override
    protected Boolean getInitialFocusTraversable() {
        return Boolean.FALSE;
    }

    // ==================== Content ====================

    private final StringProperty content = new SimpleStringProperty(this, "content", "") {
        @Override
        protected void invalidated() {
            parse();
        }
    };

    /**
     * The text with BBCode. {@code null} is treated as empty. The selection is kept if the text up to
     * its end stays the same, as while more text arrives; otherwise it is cleared.
     *
     * @return the content property
     */
    public final StringProperty contentProperty() {
        return content;
    }

    /**
     * Returns the text with BBCode.
     *
     * @return the text, or {@code null}
     */
    public final String getContent() {
        return content.get();
    }

    /**
     * Sets the text with BBCode.
     *
     * @param value the text; {@code null} is treated as empty
     */
    public final void setContent(String value) {
        content.set(value);
    }

    // ==================== Parser ====================

    private final ObjectProperty<BBCodeParser> parser = new SimpleObjectProperty<>(this, "parser") {
        @Override
        protected void invalidated() {
            parse();
        }
    };

    /**
     * Reads the {@link #contentProperty() content}: which tags there are, and which addresses links
     * and images can have. {@code null}, the default, stands for {@link BBCodeParser#getDefault()}. A
     * parser can be shared by any number of views.
     *
     * @return the parser property
     */
    public final ObjectProperty<BBCodeParser> parserProperty() {
        return parser;
    }

    /**
     * Returns what reads the content.
     *
     * @return the parser, or {@code null} for the default
     */
    public final BBCodeParser getParser() {
        return parser.get();
    }

    /**
     * Sets what reads the content.
     *
     * @param value the parser, or {@code null} for the default
     */
    public final void setParser(BBCodeParser value) {
        parser.set(value);
    }

    // ==================== Document (read-only) ====================

    private final ReadOnlyObjectWrapper<BBCodeDocument> document =
            new ReadOnlyObjectWrapper<>(this, "document", BBCodeDocument.empty());

    /**
     * What the parser has read from the {@link #contentProperty() content}, with the mistakes it has
     * found. Never {@code null}.
     *
     * @return the read-only document property
     */
    public final ReadOnlyObjectProperty<BBCodeDocument> documentProperty() {
        return document.getReadOnlyProperty();
    }

    /**
     * Returns what the parser has read from the content.
     *
     * @return the document, never {@code null}
     */
    public final BBCodeDocument getDocument() {
        return document.get();
    }

    private void parse() {
        BBCodeParser current = getParser() == null ? BBCodeParser.getDefault() : getParser();
        BBCodeDocument parsed = current.parse(content.getValueSafe());
        if (parsed.equals(getDocument())) {
            return;
        }
        String previous = text.text();
        text = DocumentText.of(parsed);
        document.set(parsed);
        updateEmptyPseudoClass();
        int kept = Math.max(getAnchor(), getCaretPosition());
        if (text.text().regionMatches(0, previous, 0, kept)) {
            doSelectRange(getAnchor(), getCaretPosition());
        } else {
            doSelectRange(0, 0);
        }
    }

    private void updateEmptyPseudoClass() {
        pseudoClassStateChanged(EMPTY_PSEUDO_CLASS, getDocument().blocks().isEmpty());
    }

    // ==================== Placeholder ====================

    private final ObjectProperty<Node> placeholder = new SimpleObjectProperty<>(this, "placeholder");

    /**
     * What is shown while there is no content. {@code null}, the default, for nothing.
     *
     * @return the placeholder property
     */
    public final ObjectProperty<Node> placeholderProperty() {
        return placeholder;
    }

    /**
     * Returns what is shown while there is no content.
     *
     * @return the placeholder, or {@code null}
     */
    public final Node getPlaceholder() {
        return placeholder.get();
    }

    /**
     * Sets what is shown while there is no content.
     *
     * @param value the placeholder, or {@code null}
     */
    public final void setPlaceholder(Node value) {
        placeholder.set(value);
    }

    // ==================== Tag Factory ====================

    private final ObjectProperty<Callback<TagContext, Node>> tagFactory =
            new SimpleObjectProperty<>(this, "tagFactory");

    /**
     * Creates the nodes of the tags that the application has added to the
     * {@link #parserProperty() parser} with {@link BBCodeParser.Builder#inlineTag inlineTag} or
     * {@link BBCodeParser.Builder#blockTag blockTag}. It is called once for each such tag in the text,
     * and again when the paragraph or block around the tag changes, so a node should not hold a state
     * of its own.
     *
     * <p>Without a factory, or for tags for which it returns {@code null}, what is between the tags is
     * shown as if they were not there. Default {@code null}.
     *
     * <p>A link or concealed text that contains nothing but such nodes can be clicked, but is no Tab
     * stop. A click on a control among them that has an action of its own, like a button, is for that.
     *
     * @return the tag-factory property
     */
    public final ObjectProperty<Callback<TagContext, Node>> tagFactoryProperty() {
        return tagFactory;
    }

    /**
     * Returns what creates the nodes of the tags of the application.
     *
     * @return the factory, or {@code null}
     */
    public final Callback<TagContext, Node> getTagFactory() {
        return tagFactory.get();
    }

    /**
     * Sets what creates the nodes of the tags of the application.
     *
     * @param value the factory, or {@code null}
     */
    public final void setTagFactory(Callback<TagContext, Node> value) {
        tagFactory.set(value);
    }

    /**
     * A tag that the {@link #tagFactoryProperty() tagFactory} creates a node for.
     */
    public static final class TagContext {

        private final BBCodeTag tag;
        private Supplier<Node> contentFactory;
        private Node content;

        /**
         * Creates the context of a tag.
         *
         * @param tag            the tag
         * @param contentFactory creates the node of what is between the tags; called at most once
         */
        public TagContext(BBCodeTag tag, Supplier<Node> contentFactory) {
            this.tag = Objects.requireNonNull(tag, "tag");
            this.contentFactory = Objects.requireNonNull(contentFactory, "contentFactory");
        }

        /**
         * Returns the tag with its values.
         *
         * @return the tag
         */
        public BBCodeTag getTag() {
            return tag;
        }

        /**
         * Returns a node with what is between the opening and the closing tag, for the node of the tag
         * to put somewhere. It is always the same node.
         *
         * @return the content
         */
        public Node getContent() {
            if (content == null) {
                content = contentFactory.get();
                contentFactory = null;
            }
            return content;
        }
    }

    // ==================== Image Factory ====================

    private final ObjectProperty<Function<String, Image>> imageFactory =
            new SimpleObjectProperty<>(this, "imageFactory");

    /**
     * Loads the images of the text by their address, for example from a cache. An image is asked for
     * once, as long as the text contains it. If the factory returns {@code null}, the description of
     * the image is shown in its place, and the factory is asked again when the paragraph changes.
     *
     * <p>{@code null}, the default, loads the images in the background.
     *
     * @return the image-factory property
     */
    public final ObjectProperty<Function<String, Image>> imageFactoryProperty() {
        return imageFactory;
    }

    /**
     * Returns what loads the images.
     *
     * @return the factory, or {@code null} for the default
     */
    public final Function<String, Image> getImageFactory() {
        return imageFactory.get();
    }

    /**
     * Sets what loads the images.
     *
     * @param value the factory, or {@code null} for the default
     */
    public final void setImageFactory(Function<String, Image> value) {
        imageFactory.set(value);
    }

    // ==================== On Link Activated ====================

    private final ObjectProperty<EventHandler<RXBBCodeLinkEvent>> onLinkActivated =
            new SimpleObjectProperty<>(this, "onLinkActivated") {
                @Override
                protected void invalidated() {
                    setEventHandler(RXBBCodeLinkEvent.LINK_ACTIVATED, get());
                }
            };

    /**
     * Called when a link is clicked, or activated with the keyboard. The view does nothing with a
     * link by itself.
     *
     * @return the link-activated handler property
     */
    public final ObjectProperty<EventHandler<RXBBCodeLinkEvent>> onLinkActivatedProperty() {
        return onLinkActivated;
    }

    /**
     * Returns what is called for an activated link.
     *
     * @return the handler, or {@code null}
     */
    public final EventHandler<RXBBCodeLinkEvent> getOnLinkActivated() {
        return onLinkActivated.get();
    }

    /**
     * Sets what is called for an activated link.
     *
     * @param value the handler, or {@code null}
     */
    public final void setOnLinkActivated(EventHandler<RXBBCodeLinkEvent> value) {
        onLinkActivated.set(value);
    }

    // ==================== Spoiler Title ====================

    private final StringProperty spoilerTitle =
            new SimpleStringProperty(this, "spoilerTitle", Translations.text("RXBBCodeView.spoilerTitle"));

    /**
     * The title of spoilers for which the text does not give one. The default is the word "Spoiler" in
     * the default locale at the time the view is created. {@code null} and an empty text show no title.
     *
     * <p>Assistive technologies also get it for text in a line that is still concealed.
     *
     * @return the spoiler-title property
     */
    public final StringProperty spoilerTitleProperty() {
        return spoilerTitle;
    }

    /**
     * Returns the title of spoilers without a title of their own.
     *
     * @return the title, or {@code null}
     */
    public final String getSpoilerTitle() {
        return spoilerTitle.get();
    }

    /**
     * Sets the title of spoilers without a title of their own.
     *
     * @param value the title, or {@code null}
     */
    public final void setSpoilerTitle(String value) {
        spoilerTitle.set(value);
    }

    // ==================== Code Font Family ====================

    private final StringProperty codeFontFamily =
            new SimpleStyleableStringProperty(StyleableProperties.CODE_FONT_FAMILY, this, "codeFontFamily") {
                @Override
                public void applyStyle(StyleOrigin origin, String value) {
                    // The CSS parser leaves the quotes on a property whose name ends with font-family
                    boolean isQuoted = value != null && value.length() > 1
                            && (value.startsWith("\"") || value.startsWith("'"));
                    super.applyStyle(origin, isQuoted ? value.substring(1, value.length() - 1) : value);
                }
            };

    /**
     * The font family of code. {@code null}, the default, stands for a monospaced font of the
     * platform. Styleable via {@code -rx-code-font-family}.
     *
     * @return the code-font-family property
     */
    public final StringProperty codeFontFamilyProperty() {
        return codeFontFamily;
    }

    /**
     * Returns the font family of code.
     *
     * @return the family, or {@code null} for one of the platform
     */
    public final String getCodeFontFamily() {
        return codeFontFamily.get();
    }

    /**
     * Sets the font family of code.
     *
     * @param value the family, or {@code null} for one of the platform
     */
    public final void setCodeFontFamily(String value) {
        codeFontFamily.set(value);
    }

    // ==================== Paragraph Spacing ====================

    private final DoubleProperty paragraphSpacing =
            new SimpleStyleableDoubleProperty(StyleableProperties.PARAGRAPH_SPACING,
                    this, "paragraphSpacing", DEFAULT_PARAGRAPH_SPACING);

    /**
     * The space between paragraphs and other blocks, in pixels. List items are half as far apart.
     * Styleable via {@code -rx-paragraph-spacing}. Default {@code 8}.
     *
     * @return the paragraph-spacing property
     */
    public final DoubleProperty paragraphSpacingProperty() {
        return paragraphSpacing;
    }

    /**
     * Returns the space between paragraphs and other blocks.
     *
     * @return the space, in pixels
     */
    public final double getParagraphSpacing() {
        return paragraphSpacing.get();
    }

    /**
     * Sets the space between paragraphs and other blocks.
     *
     * @param value the space, in pixels
     */
    public final void setParagraphSpacing(double value) {
        paragraphSpacing.set(value);
    }

    // ==================== Max Image Width ====================

    private final DoubleProperty maxImageWidth =
            new SimpleStyleableDoubleProperty(StyleableProperties.MAX_IMAGE_WIDTH,
                    this, "maxImageWidth", Region.USE_COMPUTED_SIZE);

    /**
     * The largest width of an image, in pixels. Larger ones are scaled down, and none is ever wider than
     * the text. {@code 0} or less, like the default {@link Region#USE_COMPUTED_SIZE}, for no other
     * limit. Styleable via {@code -rx-max-image-width}.
     *
     * @return the max-image-width property
     */
    public final DoubleProperty maxImageWidthProperty() {
        return maxImageWidth;
    }

    /**
     * Returns the largest width of an image.
     *
     * @return the width, in pixels; {@code 0} or less for no limit
     */
    public final double getMaxImageWidth() {
        return maxImageWidth.get();
    }

    /**
     * Sets the largest width of an image.
     *
     * @param value the width, in pixels; {@code 0} or less for no limit
     */
    public final void setMaxImageWidth(double value) {
        maxImageWidth.set(value);
    }

    // ==================== Max Image Height ====================

    private final DoubleProperty maxImageHeight =
            new SimpleStyleableDoubleProperty(StyleableProperties.MAX_IMAGE_HEIGHT,
                    this, "maxImageHeight", Region.USE_COMPUTED_SIZE);

    /**
     * The largest height of an image, in pixels. Larger ones are scaled down. {@code 0} or less, like the
     * default {@link Region#USE_COMPUTED_SIZE}, for no limit. Styleable via
     * {@code -rx-max-image-height}.
     *
     * @return the max-image-height property
     */
    public final DoubleProperty maxImageHeightProperty() {
        return maxImageHeight;
    }

    /**
     * Returns the largest height of an image.
     *
     * @return the height, in pixels; {@code 0} or less for no limit
     */
    public final double getMaxImageHeight() {
        return maxImageHeight.get();
    }

    /**
     * Sets the largest height of an image.
     *
     * @param value the height, in pixels; {@code 0} or less for no limit
     */
    public final void setMaxImageHeight(double value) {
        maxImageHeight.set(value);
    }

    // ==================== Selectable ====================

    private final BooleanProperty selectable = new SimpleBooleanProperty(this, "selectable", true);

    /**
     * Whether the reader can select text, with the mouse or the shortcuts, and gets a context menu to
     * copy it. A {@link #contextMenuProperty() contextMenu} of the application takes the place of that
     * menu. Links work in any case, and so does the selection API. Default {@code true}.
     *
     * @return the selectable property
     */
    public final BooleanProperty selectableProperty() {
        return selectable;
    }

    /**
     * Returns whether the reader can select text.
     *
     * @return {@code true} if the reader can select text
     */
    public final boolean isSelectable() {
        return selectable.get();
    }

    /**
     * Sets whether the reader can select text.
     *
     * @param value {@code true} to allow it
     */
    public final void setSelectable(boolean value) {
        selectable.set(value);
    }

    // ==================== Anchor (read-only) ====================

    private final ReadOnlyIntegerWrapper anchor = new ReadOnlyIntegerWrapper(this, "anchor", 0);

    /**
     * The anchor of the current selection in the {@linkplain BBCodeDocument#toPlainText() plain text} of
     * the document: the end that stays put while the caret end moves. May be greater than
     * {@link #caretPositionProperty() caretPosition} for a backward selection.
     *
     * @return the read-only anchor property
     */
    public final ReadOnlyIntegerProperty anchorProperty() {
        return anchor.getReadOnlyProperty();
    }

    /**
     * Returns the selection anchor.
     *
     * @return the anchor index
     */
    public final int getAnchor() {
        return anchor.get();
    }

    // ==================== Caret Position (read-only) ====================

    private final ReadOnlyIntegerWrapper caretPosition = new ReadOnlyIntegerWrapper(this, "caretPosition", 0);

    /**
     * The current caret position: the moving end of the selection.
     *
     * @return the read-only caret-position property
     */
    public final ReadOnlyIntegerProperty caretPositionProperty() {
        return caretPosition.getReadOnlyProperty();
    }

    /**
     * Returns the caret position.
     *
     * @return the caret index
     */
    public final int getCaretPosition() {
        return caretPosition.get();
    }

    // ==================== Selection (read-only) ====================

    private final ReadOnlyObjectWrapper<IndexRange> selection =
            new ReadOnlyObjectWrapper<>(this, "selection", new IndexRange(0, 0));

    /**
     * The current selection as a normalized range ({@code start <= end}). Empty
     * (zero-length) when there is no selection.
     *
     * @return the read-only selection property
     */
    public final ReadOnlyObjectProperty<IndexRange> selectionProperty() {
        return selection.getReadOnlyProperty();
    }

    /**
     * Returns the current selection range.
     *
     * @return the normalized selection range
     */
    public final IndexRange getSelection() {
        return selection.get();
    }

    // ==================== Selected Text (read-only) ====================

    private final ReadOnlyStringWrapper selectedText = new ReadOnlyStringWrapper(this, "selectedText", "");

    /**
     * The currently selected text; {@code ""} when the selection is empty. Never
     * {@code null}.
     *
     * @return the read-only selected-text property
     */
    public final ReadOnlyStringProperty selectedTextProperty() {
        return selectedText.getReadOnlyProperty();
    }

    /**
     * Returns the selected text.
     *
     * @return the selected text, or {@code ""} if nothing is selected
     */
    public final String getSelectedText() {
        return selectedText.get();
    }

    /**
     * Returns the length of the text that can be selected: the {@linkplain BBCodeDocument#toPlainText()
     * plain text} of the document.
     *
     * @return the number of characters in the text
     */
    public final int getLength() {
        return text.text().length();
    }

    // ==================== Selection API ====================

    /**
     * Selects the range between {@code anchor} and {@code caret}. Both indices are
     * clamped into {@code [0, length]}; the order is preserved (a backward selection,
     * {@code anchor > caret}, is allowed) and the normalized {@link #getSelection()}
     * is derived from them.
     *
     * @param anchor the fixed end of the selection
     * @param caret  the moving end of the selection (where the caret sits)
     */
    public void selectRange(int anchor, int caret) {
        doSelectRange(anchor, caret);
    }

    /**
     * Selects the whole text.
     */
    public void selectAll() {
        selectRange(0, getLength());
    }

    /**
     * Clears the selection, collapsing it to the current caret position.
     */
    public void deselect() {
        int caret = getCaretPosition();
        selectRange(caret, caret);
    }

    /**
     * Moves the caret to {@code index} (clamped into {@code [0, length]}) and clears
     * the selection.
     *
     * @param index the new caret position
     */
    public void positionCaret(int index) {
        selectRange(index, index);
    }

    /**
     * Extends the selection so the caret moves to {@code index} (clamped into
     * {@code [0, length]}) while the opposite end stays put.
     *
     * @param index the new caret position
     */
    public void extendSelection(int index) {
        int len = text.text().length();
        int target = RXMath.clamp(index, 0, len);
        int dot = getCaretPosition();
        int mark = getAnchor();
        int start = Math.min(dot, mark);
        int end = Math.max(dot, mark);
        if (target < start) {
            selectRange(end, target);
        } else {
            selectRange(start, target);
        }
    }

    /**
     * Copies the selected text to the system clipboard. Does nothing when the
     * selection is empty.
     */
    public void copy() {
        String selected = getSelectedText();
        if (!selected.isEmpty()) {
            ClipboardContent content = new ClipboardContent();
            content.putString(selected);
            Clipboard.getSystemClipboard().setContent(content);
        }
    }

    // ==================== Selection internals ====================

    private void doSelectRange(int anchorPos, int caretPos) {
        int len = text.text().length();
        int newAnchor = RXMath.clamp(anchorPos, 0, len);
        int newCaret = RXMath.clamp(caretPos, 0, len);
        anchor.set(newAnchor);
        caretPosition.set(newCaret);
        IndexRange range = IndexRange.normalize(newAnchor, newCaret);
        selection.set(range);
        selectedText.set(text.text().substring(range.getStart(), range.getEnd()));
    }

    // ==================== CSS Metadata ====================

    private static final class StyleableProperties {

        private static final CssMetaData<RXBBCodeView, Number> PARAGRAPH_SPACING =
                new CssMetaData<>("-rx-paragraph-spacing", SizeConverter.getInstance(), DEFAULT_PARAGRAPH_SPACING) {

                    @Override
                    public boolean isSettable(RXBBCodeView node) {
                        return !node.paragraphSpacing.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXBBCodeView node) {
                        return (StyleableProperty<Number>) node.paragraphSpacingProperty();
                    }
                };

        private static final CssMetaData<RXBBCodeView, Number> MAX_IMAGE_WIDTH =
                new CssMetaData<>("-rx-max-image-width", SizeConverter.getInstance(), Region.USE_COMPUTED_SIZE) {

                    @Override
                    public boolean isSettable(RXBBCodeView node) {
                        return !node.maxImageWidth.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXBBCodeView node) {
                        return (StyleableProperty<Number>) node.maxImageWidthProperty();
                    }
                };

        private static final CssMetaData<RXBBCodeView, Number> MAX_IMAGE_HEIGHT =
                new CssMetaData<>("-rx-max-image-height", SizeConverter.getInstance(), Region.USE_COMPUTED_SIZE) {

                    @Override
                    public boolean isSettable(RXBBCodeView node) {
                        return !node.maxImageHeight.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXBBCodeView node) {
                        return (StyleableProperty<Number>) node.maxImageHeightProperty();
                    }
                };

        private static final CssMetaData<RXBBCodeView, String> CODE_FONT_FAMILY =
                new CssMetaData<>("-rx-code-font-family", StringConverter.getInstance()) {

                    @Override
                    public boolean isSettable(RXBBCodeView node) {
                        return !node.codeFontFamily.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<String> getStyleableProperty(RXBBCodeView node) {
                        return (StyleableProperty<String>) node.codeFontFamilyProperty();
                    }
                };

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static {
            List<CssMetaData<? extends Styleable, ?>> styleables =
                    new ArrayList<>(Control.getClassCssMetaData());
            Collections.addAll(styleables, PARAGRAPH_SPACING, MAX_IMAGE_WIDTH, MAX_IMAGE_HEIGHT,
                    CODE_FONT_FAMILY);
            STYLEABLES = Collections.unmodifiableList(styleables);
        }
    }

    /**
     * Returns the CssMetaData associated with this class, including that of its
     * superclasses.
     *
     * @return the CSS metadata
     */
    public static List<CssMetaData<? extends Styleable, ?>> getClassCssMetaData() {
        return StyleableProperties.STYLEABLES;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<CssMetaData<? extends Styleable, ?>> getControlCssMetaData() {
        return getClassCssMetaData();
    }
}
