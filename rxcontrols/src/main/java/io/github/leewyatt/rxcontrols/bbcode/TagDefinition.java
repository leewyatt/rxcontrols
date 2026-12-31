package io.github.leewyatt.rxcontrols.bbcode;

import javafx.scene.Node;
import javafx.util.Callback;

import java.util.HashMap;
import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * What a tag means.
 *
 * @param name       the name that an opening and a closing tag have to share; one for all aliases
 * @param kind       the kind of tag
 * @param argument   what tells the tags of one kind apart, or {@code null}
 * @param content    what is between the opening and the closing tag of an application
 * @param target     turns the value of a link tag into an address, or {@code null}
 * @param styleClass the style class of a link tag, or {@code null}
 * @param factory    creates the node of a tag of the application, or {@code null}
 */
record TagDefinition(String name, Kind kind, String argument, BBCodeParser.Content content,
                     UnaryOperator<String> target, String styleClass,
                     Callback<BBCodeTagContext, Node> factory) {

    enum Kind {
        // Format the text from the opening to the closing tag, regardless of any blocks
        BOLD, ITALIC, UNDERLINE, STRIKETHROUGH, SUB, SUPER, CONCEAL, COLOR, HIGHLIGHT, SIZE, FONT,
        STYLED, URL, EMAIL, LINK, INLINE_TAG,
        // Stand for themselves
        BREAK, IMAGE, INLINE_CODE, PLAIN,
        // Contain blocks and have to be closed inside of the block in which they were opened
        QUOTE, SPOILER, LIST, TABLE, INDENT, DIV, HEADING, PARAGRAPH, ALIGN, BLOCK_TAG,
        // Parts of a list or table; the closing tag can be left out
        ITEM, SECTION, ROW, CELL,
        // Blocks that stand for themselves
        RULE, CODE;

        boolean isSpan() {
            return compareTo(INLINE_TAG) <= 0;
        }

        boolean isContainer() {
            return compareTo(QUOTE) >= 0 && compareTo(BLOCK_TAG) <= 0;
        }

        boolean isBlock() {
            return compareTo(QUOTE) >= 0;
        }

        /** Whether a tag of this name is unlikely enough in a sentence to go on without an end. */
        boolean isOpenEnded() {
            return this == QUOTE || this == SPOILER || this == LIST || this == TABLE;
        }
    }

    private static final Map<String, TagDefinition> BUILT_IN = builtIn();

    /** Whether this is another definition as well: a list is also one with numbers. */
    boolean includes(TagDefinition other) {
        return equals(other) || argument == null && kind == other.kind && name.equals(other.name);
    }

    static Map<String, TagDefinition> defaults() {
        return new HashMap<>(BUILT_IN);
    }

    private static Map<String, TagDefinition> builtIn() {
        Map<String, TagDefinition> tags = new HashMap<>();
        add(tags, Kind.BOLD, null, "b", "bold", "strong");
        add(tags, Kind.ITALIC, null, "i", "italic", "em");
        add(tags, Kind.UNDERLINE, null, "u", "underline", "ins");
        add(tags, Kind.STRIKETHROUGH, null, "s", "strike", "del");
        add(tags, Kind.SUB, null, "sub");
        add(tags, Kind.SUPER, null, "sup");
        add(tags, Kind.CONCEAL, null, "ispoiler");
        add(tags, Kind.COLOR, null, "color", "colour");
        add(tags, Kind.HIGHLIGHT, null, "highlight", "mark", "background", "bgcolor");
        add(tags, Kind.SIZE, null, "size");
        add(tags, Kind.FONT, null, "font");
        add(tags, Kind.STYLED, null, "span");
        add(tags, Kind.URL, null, "url");
        add(tags, Kind.EMAIL, null, "email");
        add(tags, Kind.BREAK, null, "br");
        add(tags, Kind.IMAGE, null, "img");
        add(tags, Kind.INLINE_CODE, null, "icode", "c", "tt");
        add(tags, Kind.PLAIN, null, "noparse", "plain", "nobbc");
        add(tags, Kind.QUOTE, null, "quote");
        add(tags, Kind.SPOILER, null, "spoiler", "box", "spoilerbox");
        add(tags, Kind.LIST, null, "list");
        add(tags, Kind.LIST, "disc", "ul");
        add(tags, Kind.LIST, "1", "ol", "olist");
        add(tags, Kind.ITEM, null, "*", "li");
        add(tags, Kind.TABLE, null, "table");
        add(tags, Kind.SECTION, null, "thead", "tbody");
        add(tags, Kind.ROW, null, "tr");
        add(tags, Kind.CELL, null, "td");
        add(tags, Kind.CELL, "header", "th");
        add(tags, Kind.INDENT, null, "indent");
        add(tags, Kind.DIV, null, "div");
        add(tags, Kind.HEADING, null, "heading");
        for (int level = 1; level <= 6; level++) {
            add(tags, Kind.HEADING, String.valueOf(level), "h" + level);
        }
        add(tags, Kind.PARAGRAPH, null, "p");
        add(tags, Kind.ALIGN, null, "align");
        add(tags, Kind.ALIGN, "left", "left");
        add(tags, Kind.ALIGN, "center", "center", "centre");
        add(tags, Kind.ALIGN, "right", "right");
        add(tags, Kind.ALIGN, "justify", "justify");
        add(tags, Kind.RULE, null, "hr");
        add(tags, Kind.CODE, null, "code", "pre");
        add(tags, Kind.CODE, "php", "php");
        add(tags, Kind.CODE, "html", "html");
        return tags;
    }

    private static void add(Map<String, TagDefinition> tags, Kind kind, String argument, String... names) {
        // [ul] can be closed by [/list], [h2] by [/heading]; [php] is a kind of [code]
        String shared = switch (kind) {
            case LIST -> "list";
            case HEADING -> "heading";
            case CODE -> "code";
            default -> names[0];
        };
        TagDefinition definition = new TagDefinition(shared, kind, argument, BBCodeParser.Content.MARKUP, null,
                null, null);
        for (String name : names) {
            tags.put(name, definition);
        }
    }
}
