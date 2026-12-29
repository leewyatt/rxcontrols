package io.github.leewyatt.rxcontrols.bbcode;

import java.util.List;
import java.util.Map;

/**
 * A tag in a text, from its first to behind its last bracket. For a tag whose content is not
 * parsed, that is the one of the closing tag.
 */
final class TagToken {

    final TagDefinition definition;
    final boolean closing;
    final String value;
    final Map<String, String> attributes;
    final int start;
    int end;

    /** The content of a tag whose content is not parsed, or {@code null}. */
    String body;

    /** What the value stands for: a color, a font size, an address. */
    Object meaning;

    /** The style classes that the tag gives its content. */
    List<String> styleClasses = List.of();

    /** The CSS that the tag gives its content, or {@code null}. */
    String inlineStyle;

    /** The opening tag of a closing one, once it is known. */
    TagToken opening;

    /** Whether this is shown as it was written. */
    boolean literal;

    /** The position in the list of all tags. */
    int index;

    /** How many tags that begin or end a block are in front of this one. */
    int blocksBefore;

    TagToken(TagDefinition definition, boolean closing, String value, Map<String, String> attributes,
             int start, int end) {
        this.definition = definition;
        this.closing = closing;
        this.value = value;
        this.attributes = attributes;
        this.start = start;
        this.end = end;
    }

    TagDefinition.Kind kind() {
        return definition.kind();
    }

    /** Returns the value, or the attribute if there is none. */
    String valueOr(String attribute) {
        return value != null ? value : attributes.get(attribute);
    }
}
