package io.github.leewyatt.rxcontrols.bbcode;

import java.util.Objects;

/**
 * A place of a text that a {@link BBCodeParser} could not read as BBCode and shows as it was
 * written, or where it has left something out.
 *
 * @param type     what is wrong
 * @param position where the tag begins in the text that was parsed
 * @param source   the tag as it was written
 */
public record BBCodeWarning(Type type, int position, String source) {

    /**
     * Creates a warning.
     *
     * @throws NullPointerException if {@code type} or {@code source} is {@code null}
     */
    public BBCodeWarning {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(source, "source");
    }

    /**
     * What is wrong with a tag.
     */
    public enum Type {

        /** The parser does not know the tag. */
        UNKNOWN_TAG,

        /** The closing tag is missing. */
        UNCLOSED_TAG,

        /** There is no opening tag that this one closes. */
        UNOPENED_TAG,

        /** The value of the tag cannot be used, or is an address that is not allowed. */
        INVALID_VALUE,

        /** The tag has no meaning in this place, like a list item outside of a list. */
        MISPLACED_TAG,

        /**
         * The tag asks for a style class or an inline style, which the parser does not
         * {@linkplain BBCodeParser.Builder#styleClasses(boolean) allow}. The tag works without it.
         */
        STYLE_NOT_ALLOWED
    }
}
