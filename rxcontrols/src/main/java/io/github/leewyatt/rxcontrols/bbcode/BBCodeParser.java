package io.github.leewyatt.rxcontrols.bbcode;

import io.github.leewyatt.rxcontrols.internal.BBCodeParserAccess;
import javafx.scene.Node;
import javafx.util.Callback;

import java.net.URI;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

/**
 * Turns text with BBCode into a {@link BBCodeDocument}.
 *
 * <p>There is no input that cannot be parsed. What does not make sense, like an unknown tag, a
 * formatting tag that is never closed or an address that is not allowed, is shown as it was written
 * and listed in the {@link BBCodeDocument#warnings() warnings}. So {@code a[i] = b[0];} remains
 * what it is.
 *
 * <p>These tags are known; names in parentheses are other spellings:
 * <ul>
 *     <li>formatting: {@code b} ({@code bold}, {@code strong}), {@code i} ({@code italic}, {@code em}),
 *     {@code u} ({@code underline}, {@code ins}), {@code s} ({@code strike}, {@code del}), {@code sub},
 *     {@code sup}, {@code color=} ({@code colour}), {@code size=}, {@code font=}, {@code highlight}
 *     ({@code mark}, {@code background}, {@code bgcolor}), {@code icode} ({@code c}, {@code tt}),
 *     {@code ispoiler}. A {@code size} from 1 to 7 is one of the sizes of forums, 3 being the normal
 *     one; larger numbers are pixels up to 49 and percent from 50, unless there is a unit</li>
 *     <li>links and images: {@code url}, {@code email}, {@code img}; addresses in the text become
 *     links on their own</li>
 *     <li>blocks: {@code quote}, {@code code} ({@code pre}, {@code php}, {@code html}),
 *     {@code spoiler} ({@code box}, {@code spoilerbox}), {@code list}, {@code ul}, {@code ol}
 *     ({@code olist}) with {@code [*]} or {@code li}, {@code table} with {@code tr}, {@code th},
 *     {@code td} ({@code colspan=}, {@code align=}), {@code h1} to {@code h6}, {@code heading=}, {@code p},
 *     {@code left}, {@code center} ({@code centre}), {@code right}, {@code justify}, {@code align=},
 *     {@code indent} ({@code indent=2} for two levels), {@code hr}</li>
 *     <li>{@code span} for text and {@code div} for a block with a look of its own, as in
 *     {@code [span=warning]}, {@code [div class="note wide"]} and {@code [span style="-fx-fill: green"]};
 *     {@code url} takes {@code class=} and {@code style=} as well. The look is left out unless
 *     {@link Builder#styleClasses(boolean) styleClasses} or
 *     {@link Builder#inlineStyles(boolean) inlineStyles} allows it, which is only for text that can be
 *     trusted</li>
 *     <li>{@code noparse} ({@code plain}, {@code nobbc}) for text that only looks like a tag, and
 *     {@code br}</li>
 * </ul>
 *
 * <p>A line feed starts a new line, an empty line a new paragraph. A single line in {@code code} or
 * {@code spoiler} that has other text next to it stays within that line.
 *
 * <p>A parser never changes and can be shared between threads and views. {@link #builder()} makes
 * one that also knows the tags of the application:
 *
 * <pre>{@code
 * BBCodeParser parser = BBCodeParser.builder()
 *         .linkTag("user", id -> "https://forum.example.com/members/" + id)
 *         .inlineTag("emoji", BBCodeParser.Content.TEXT, context -> emojiView(context.getTag().text()))
 *         .blockTag("note", BBCodeParser.Content.MARKUP, context -> new NoteCard(context.getContent()))
 *         .disable("size", "font")
 *         .build();
 * }</pre>
 */
public final class BBCodeParser {

    private static final BBCodeParser DEFAULT = builder().build();

    private static final Pattern TAG_NAME = Pattern.compile("[a-z][a-z0-9_-]*");
    // Without a port behind it: the host of example.com:8080 is not a scheme.
    private static final Pattern SCHEME = Pattern.compile("[a-zA-Z][a-zA-Z0-9+.-]*:(?!\\d+(?:[/?#]|$)).*",
            Pattern.DOTALL);
    // The possessive quantifier keeps the matcher from a recursion for each part of the host.
    private static final Pattern HOST =
            Pattern.compile("(?:[\\p{L}\\p{N}](?:[\\p{L}\\p{N}-]{0,62})\\.)++\\p{L}{2,24}(?::\\d{1,5})?(?:[/?#].*)?");
    private static final Pattern WITH_PATH = Pattern.compile("[^/?#]+/.*");
    // Relative addresses like viewtopic.php?t=5: none of these is the end of a host
    private static final Pattern PAGE = Pattern.compile("[^/?#]+\\.(?:php|html?|aspx?|jsp)(?:[/?#].*)?",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern MAIL_ADDRESS = Pattern.compile("[^\\s@:/?]+@[^\\s@:/?]+");
    private static final Pattern NOT_IN_ADDRESS = Pattern.compile("[\\s\\p{Cntrl}]");
    private static final String MAILTO = "mailto";

    static {
        BBCodeParserAccess.setFactoryReader(parser -> parser.factories);
    }

    private final Map<String, TagDefinition> tags;
    private final Map<String, Callback<BBCodeTagContext, Node>> factories;
    private final Set<String> linkSchemes;
    private final Set<String> imageSchemes;
    private final URI baseUrl;
    private final boolean autoLinks;
    private final boolean styleClasses;
    private final boolean inlineStyles;

    /**
     * What is between the opening and the closing tag of a tag of the application.
     */
    public enum Content {

        /** Nothing: there is no closing tag. The tag leaves nothing in copied text. */
        NONE,

        /** Text in which other tags have no meaning. */
        TEXT,

        /** Text with other tags. */
        MARKUP
    }

    private BBCodeParser(Builder builder) {
        tags = Map.copyOf(builder.tags);
        factories = factories(tags);
        linkSchemes = Set.copyOf(builder.linkSchemes);
        imageSchemes = Set.copyOf(builder.imageSchemes);
        baseUrl = builder.baseUrl;
        autoLinks = builder.autoLinks;
        styleClasses = builder.styleClasses;
        inlineStyles = builder.inlineStyles;
    }

    /**
     * Returns the parser with the usual settings.
     *
     * @return the parser
     */
    public static BBCodeParser getDefault() {
        return DEFAULT;
    }

    /**
     * Returns a builder that begins with the usual settings.
     *
     * @return the builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Parses a text.
     *
     * @param text the text with BBCode
     * @return the document; never {@code null}
     * @throws NullPointerException if {@code text} is {@code null}
     */
    public BBCodeDocument parse(String text) {
        Objects.requireNonNull(text, "text");
        if (text.isBlank()) {
            return BBCodeDocument.empty();
        }
        TagScanner scanner = new TagScanner(this, text);
        return new DocumentBuilder(this, text, scanner.scan(), scanner.warnings()).build();
    }

    // By the name that the tags in the document have, which is the same for all aliases
    private static Map<String, Callback<BBCodeTagContext, Node>> factories(Map<String, TagDefinition> tags) {
        Map<String, Callback<BBCodeTagContext, Node>> result = new HashMap<>();
        tags.forEach((name, definition) -> {
            // An alias can still stand for a tag that has been replaced under its own name
            if (definition.factory() != null && definition.name().equals(name)) {
                result.put(name, definition.factory());
            }
        });
        return Map.copyOf(result);
    }

    TagDefinition definition(String name) {
        return tags.get(name);
    }

    boolean isAutoLinks() {
        return autoLinks;
    }

    boolean allowsStyleClasses() {
        return styleClasses;
    }

    boolean allowsInlineStyles() {
        return inlineStyles;
    }

    // ==================== Addresses ====================

    /** Returns the complete address of a link, or {@code null} if it is not allowed. */
    String resolveLink(String value) {
        return resolve(value, linkSchemes, false);
    }

    /** Returns the complete address of an image, or {@code null} if it is not allowed. */
    String resolveImage(String value) {
        return resolve(value, imageSchemes, true);
    }

    /** Returns the {@code mailto:} address, or {@code null} if it is not allowed. */
    String resolveMail(String value) {
        if (value == null || !linkSchemes.contains(MAILTO)) {
            return null;
        }
        String address = value.trim();
        if (address.regionMatches(true, 0, MAILTO + ":", 0, MAILTO.length() + 1)) {
            address = address.substring(MAILTO.length() + 1);
        }
        return MAIL_ADDRESS.matcher(address).matches() ? MAILTO + ":" + address : null;
    }

    private String resolve(String value, Set<String> schemes, boolean isFile) {
        if (value == null) {
            return null;
        }
        String address = value.trim();
        if (address.isEmpty() || NOT_IN_ADDRESS.matcher(address).find()) {
            return null;
        }
        int colon = address.indexOf(':');
        if (colon > 0 && schemes.contains(address.substring(0, colon).toLowerCase(Locale.ROOT))) {
            return address;
        }
        if (SCHEME.matcher(address).matches()) {
            return null;
        }
        String complete = null;
        if (address.startsWith("//")) {
            complete = "https:" + address;
        } else if (isWithHost(address, isFile)) {
            complete = "https://" + address;
        } else if (baseUrl != null) {
            try {
                complete = baseUrl.resolve(address).toString();
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
        // The scheme that was added has to be allowed as well
        return complete == null || !schemes.contains(complete.substring(0, complete.indexOf(':'))) ? null : complete;
    }

    // The name of a file, like logo.png, only looks like a host
    private static boolean isWithHost(String address, boolean isFile) {
        return HOST.matcher(address).matches() && !PAGE.matcher(address).matches()
                && (!isFile || WITH_PATH.matcher(address).matches());
    }

    // ==================== Builder ====================

    /**
     * Collects the settings of a {@link BBCodeParser}.
     */
    public static final class Builder {

        private final Map<String, TagDefinition> tags = TagDefinition.defaults();
        // Also those that have been disabled: after "list", "ul" is gone but no mistake
        private final Set<String> knownNames = new HashSet<>(tags.keySet());
        private Set<String> linkSchemes = Set.of("http", "https", MAILTO);
        private Set<String> imageSchemes = Set.of("http", "https");
        private URI baseUrl;
        private boolean autoLinks = true;
        private boolean styleClasses;
        private boolean inlineStyles;

        private Builder() {
        }

        /**
         * Sets which addresses links can lead to. The others are shown as text. The default is
         * {@code http}, {@code https} and {@code mailto}.
         *
         * @param schemes the schemes, without a colon
         * @return this builder
         * @throws NullPointerException if a scheme is {@code null}
         */
        public Builder linkSchemes(String... schemes) {
            linkSchemes = lowerCase(schemes);
            return this;
        }

        /**
         * Sets where images can come from. Tags with other addresses are shown as text. The default
         * is {@code http} and {@code https}. Every image that is allowed is loaded as soon as it is
         * shown; without any scheme there are no images.
         *
         * @param schemes the schemes, without a colon
         * @return this builder
         * @throws NullPointerException if a scheme is {@code null}
         */
        public Builder imageSchemes(String... schemes) {
            imageSchemes = lowerCase(schemes);
            return this;
        }

        private static Set<String> lowerCase(String... schemes) {
            Set<String> result = new HashSet<>();
            for (String scheme : schemes) {
                result.add(scheme.toLowerCase(Locale.ROOT));
            }
            return result;
        }

        /**
         * Sets the address against which relative addresses like {@code /topic/42} or
         * {@code viewtopic.php?t=42} are resolved. By default there is none, and tags with such an
         * address are shown as text.
         *
         * @param url an absolute address, or {@code null} for none
         * @return this builder
         * @throws IllegalArgumentException if this is not an absolute address
         */
        public Builder baseUrl(String url) {
            URI uri = url == null ? null : URI.create(url);
            if (uri != null && (!uri.isAbsolute() || uri.isOpaque())) {
                throw new IllegalArgumentException("Not an absolute address: " + url);
            }
            baseUrl = uri;
            return this;
        }

        /**
         * Sets whether addresses in the text that begin with {@code http://}, {@code https://} or
         * {@code www.} become links without a tag. The default is {@code true}.
         *
         * @param value whether to make links of them
         * @return this builder
         */
        public Builder autoLinks(boolean value) {
            autoLinks = value;
            return this;
        }

        /**
         * Sets whether the text can choose style classes, as in {@code [span=warning]text[/span]},
         * {@code [div class="note wide"]...[/div]} and {@code [url=https://example.com class=more]}.
         * The default is {@code false}: a style class is left out and
         * {@linkplain BBCodeWarning.Type#STYLE_NOT_ALLOWED reported}, and the rest of the tag works.
         *
         * <p><b>Only allow this for text that you trust</b>, like the announcements of the application
         * itself, and not for what its users write. The text can choose every style class of every
         * style sheet of the scene, also those that are meant for something else, and so hide what it
         * says or look like a part of the application. Give text from others to a parser that does not
         * allow it, like the {@link BBCodeParser#getDefault() default} one.
         *
         * <p>The characters of {@code span} and {@code url} are {@link javafx.scene.text.Text Text}
         * nodes, so their color is {@code -fx-fill}. A {@code div} is a
         * {@link javafx.scene.layout.VBox VBox}. Tags like {@code [color=red]} go before a style.
         *
         * @param value whether to allow style classes
         * @return this builder
         * @see #inlineStyles(boolean)
         */
        public Builder styleClasses(boolean value) {
            styleClasses = value;
            return this;
        }

        /**
         * Sets whether the text can contain CSS, as in
         * {@code [span style="-fx-fill: green"]text[/span]}, for the tags {@code span}, {@code div} and
         * {@code url}. The default is {@code false}: the CSS is left out and
         * {@linkplain BBCodeWarning.Type#STYLE_NOT_ALLOWED reported}, and the rest of the tag works.
         *
         * <p><b>Only allow this for text that you have written or checked yourself, never for text of
         * users or from a server that others can write to.</b> The CSS is used as it is, without any
         * check or limit. It can
         * <ul>
         *     <li>move text out of the view and over other parts of the window, for example to imitate a
         *     message or a button of the application</li>
         *     <li>make text invisible or so large that nothing else has room</li>
         *     <li>load images from any address, whatever {@link #imageSchemes(String...) imageSchemes}
         *     allows, which tells their server the address of the reader</li>
         * </ul>
         *
         * <p>{@link #styleClasses(boolean) Style classes} are the better choice where they are enough: the
         * text only gets a look that is in a style sheet, and it changes together with the theme.
         *
         * @param value whether to allow CSS in the text
         * @return this builder
         */
        public Builder inlineStyles(boolean value) {
            inlineStyles = value;
            return this;
        }

        /**
         * Adds another name for a tag.
         *
         * @param name     the new name
         * @param existing the name of a tag that the parser knows already
         * @return this builder
         * @throws NullPointerException     if an argument is {@code null}
         * @throws IllegalArgumentException if {@code name} cannot be the name of a tag, or
         *                                  {@code existing} is not known
         */
        public Builder alias(String name, String existing) {
            TagDefinition definition = tags.get(existing.toLowerCase(Locale.ROOT));
            if (definition == null) {
                throw new IllegalArgumentException("Unknown tag: " + existing);
            }
            put(checkName(name), definition);
            return this;
        }

        /**
         * Removes tags, each together with its other spellings: without {@code b} there is no
         * {@code strong} either, without {@code list} no {@code ul} and {@code ol}, and without
         * {@code heading} no {@code h1}. They are shown as they were written, like any unknown tag.
         *
         * @param names the names of the tags; those that are disabled already are ignored
         * @return this builder
         * @throws NullPointerException     if a name is {@code null}
         * @throws IllegalArgumentException if a name is not known
         */
        public Builder disable(String... names) {
            for (String name : names) {
                String key = name.toLowerCase(Locale.ROOT);
                if (!knownNames.contains(key)) {
                    throw new IllegalArgumentException("Unknown tag: " + name);
                }
                TagDefinition definition = tags.get(key);
                if (definition != null) {
                    tags.values().removeIf(definition::includes);
                }
            }
            return this;
        }

        /**
         * Adds a tag that is a link. Its value, or its text if there is no value, is turned into the
         * address: both {@code [user=42]Ada[/user]} and {@code [issue]17[/issue]} are possible.
         *
         * <p>The addresses do not have to be of an {@link #linkSchemes(String...) allowed scheme}, and can be
         * anything that the application understands when the link is activated.
         *
         * @param name   the name of the tag
         * @param target returns the address for a value, or {@code null} to show the tag as text
         * @return this builder
         * @throws NullPointerException     if an argument is {@code null}
         * @throws IllegalArgumentException if this cannot be the name of a tag
         */
        public Builder linkTag(String name, UnaryOperator<String> target) {
            Objects.requireNonNull(target, "target");
            return add(name, TagDefinition.Kind.LINK, Content.MARKUP, target, null, null);
        }

        /**
         * Adds a tag that is a link with a style class, to tell it apart from other links. Apart from
         * that it is the same as {@link #linkTag(String, UnaryOperator)}. As the class does not come
         * from the text, it does not depend on {@link #styleClasses(boolean) styleClasses}.
         *
         * @param name       the name of the tag
         * @param styleClass the style class of its characters, in addition to {@code link}
         * @param target     returns the address for a value, or {@code null} to show the tag as text
         * @return this builder
         * @throws NullPointerException     if an argument is {@code null}
         * @throws IllegalArgumentException if this cannot be the name of a tag
         */
        public Builder linkTag(String name, String styleClass, UnaryOperator<String> target) {
            Objects.requireNonNull(styleClass, "styleClass");
            Objects.requireNonNull(target, "target");
            return add(name, TagDefinition.Kind.LINK, Content.MARKUP, target, styleClass, null);
        }

        /**
         * Adds a tag that the application shows within a line, like {@code [emoji]smile[/emoji]}. This
         * can replace a tag that the parser knows; its other spellings stay what they are.
         *
         * <p>The {@link io.github.leewyatt.rxcontrols.RXBBCodeView#tagFactoryProperty() tagFactory} of the
         * view creates its node. The node is laid out as a whole: it does not wrap, and sticks out of the
         * view if it is too wide. So it is for short content; use {@link #blockTag(String, Content) blockTag}
         * for more than a line. Only a {@link javafx.scene.text.Text Text} wraps together with the words
         * around it.
         *
         * @param name    the name of the tag
         * @param content what is between the opening and the closing tag; {@link Content#MARKUP
         *                markup} cannot contain blocks
         * @return this builder
         * @throws NullPointerException     if an argument is {@code null}
         * @throws IllegalArgumentException if this cannot be the name of a tag
         */
        public Builder inlineTag(String name, Content content) {
            return add(name, TagDefinition.Kind.INLINE_TAG, content, null, null, null);
        }

        /**
         * Adds a tag that the application shows within a line, together with what creates its node. The
         * node can be any node. It is laid out as a whole: it does not wrap, and sticks out of the view if
         * it is too wide. So it is for short content; use {@link #blockTag(String, Content, Callback)
         * blockTag} for more than a line. Only a {@link javafx.scene.text.Text Text} wraps together with
         * the words around it.
         *
         * <pre>{@code
         * builder.inlineTag("emoji", BBCodeParser.Content.TEXT, context -> {
         *     Image image = emojis.get(context.getTag().text());
         *     return image == null ? null : new ImageView(image);
         * });
         * }</pre>
         *
         * <p>The view calls the factory whenever it creates the node of such a tag. That can be several
         * times for the same tag, for example when the paragraph around it or a setting of the view
         * changes, so keep state, and what takes long to load, outside of the node. If the factory returns
         * {@code null}, what is between the tags is shown as if they were not there; the
         * {@link io.github.leewyatt.rxcontrols.RXBBCodeView#tagFactoryProperty() tagFactory} of the view
         * is not asked.
         *
         * <p>The values of a tag are what the author of the text has written: they can be missing or
         * anything else. Return {@code null} for a value that makes no sense, and do not throw an
         * exception.
         *
         * <p>The parser keeps the factory. If the whole application shares the parser, the factory should
         * not refer to a page; the {@code tagFactory} of a view is for that. A view that gets a parser with
         * other factories creates all of its nodes anew, so use a parser again instead of building the
         * same one twice.
         *
         * @param name    the name of the tag
         * @param content what is between the opening and the closing tag; {@link Content#MARKUP
         *                markup} cannot contain blocks
         * @param factory creates the node of the tag
         * @return this builder
         * @throws NullPointerException     if an argument is {@code null}
         * @throws IllegalArgumentException if this cannot be the name of a tag
         */
        public Builder inlineTag(String name, Content content, Callback<BBCodeTagContext, Node> factory) {
            Objects.requireNonNull(factory, "factory");
            return add(name, TagDefinition.Kind.INLINE_TAG, content, null, null, factory);
        }

        /**
         * Adds a tag that the application shows as a block of its own, like
         * {@code [note]...[/note]}. This can replace a tag that the parser knows, for example
         * {@code code}, to show it in another way; its other spellings stay what they are, unless
         * {@link #alias} makes them names of the new tag.
         *
         * <p>The {@link io.github.leewyatt.rxcontrols.RXBBCodeView#tagFactoryProperty() tagFactory} of the
         * view creates its node.
         *
         * @param name    the name of the tag
         * @param content what is between the opening and the closing tag
         * @return this builder
         * @throws NullPointerException     if an argument is {@code null}
         * @throws IllegalArgumentException if this cannot be the name of a tag
         */
        public Builder blockTag(String name, Content content) {
            return add(name, TagDefinition.Kind.BLOCK_TAG, content, null, null, null);
        }

        /**
         * Adds a tag that the application shows as a block of its own, together with what creates its
         * node. Like {@link #blockTag(String, Content)}, this can replace a tag that the parser knows.
         *
         * <pre>{@code
         * builder.blockTag("note", BBCodeParser.Content.MARKUP, context -> new NoteCard(context.getContent()));
         * }</pre>
         *
         * <p>The factory is used as described for {@link #inlineTag(String, Content, Callback) inlineTag}.
         * The values of the tag can be anything here as well: return {@code null} for one that makes no
         * sense, and do not throw an exception.
         *
         * @param name    the name of the tag
         * @param content what is between the opening and the closing tag
         * @param factory creates the node of the tag
         * @return this builder
         * @throws NullPointerException     if an argument is {@code null}
         * @throws IllegalArgumentException if this cannot be the name of a tag
         */
        public Builder blockTag(String name, Content content, Callback<BBCodeTagContext, Node> factory) {
            Objects.requireNonNull(factory, "factory");
            return add(name, TagDefinition.Kind.BLOCK_TAG, content, null, null, factory);
        }

        private Builder add(String name, TagDefinition.Kind kind, Content content, UnaryOperator<String> target,
                            String styleClass, Callback<BBCodeTagContext, Node> factory) {
            String key = checkName(name);
            put(key, new TagDefinition(key, kind, null, Objects.requireNonNull(content, "content"), target,
                    styleClass, factory));
            return this;
        }

        private void put(String key, TagDefinition definition) {
            tags.put(key, definition);
            knownNames.add(key);
        }

        private static String checkName(String name) {
            String key = name.toLowerCase(Locale.ROOT);
            if (!TAG_NAME.matcher(key).matches()) {
                throw new IllegalArgumentException("Not the name of a tag: " + name);
            }
            return key;
        }

        /**
         * Creates the parser.
         *
         * @return the parser
         */
        public BBCodeParser build() {
            return new BBCodeParser(this);
        }
    }
}
