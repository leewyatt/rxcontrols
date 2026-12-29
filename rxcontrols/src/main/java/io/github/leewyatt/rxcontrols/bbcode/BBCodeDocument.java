package io.github.leewyatt.rxcontrols.bbcode;

import io.github.leewyatt.rxcontrols.internal.bbcode.DocumentText;

import java.util.List;

/**
 * What a {@link BBCodeParser} has read from a text.
 *
 * @param blocks   the blocks from top to bottom
 * @param warnings what could not be read as BBCode, in the order of the text; at most
 *                 {@value #MAX_WARNINGS} of them
 */
public record BBCodeDocument(List<BBCodeBlock> blocks, List<BBCodeWarning> warnings) {

    /**
     * How many warnings are kept.
     */
    public static final int MAX_WARNINGS = 100;

    private static final BBCodeDocument EMPTY = new BBCodeDocument(List.of(), List.of());

    /**
     * Creates a document.
     *
     * @throws NullPointerException if an argument is or contains {@code null}
     */
    public BBCodeDocument {
        blocks = List.copyOf(blocks);
        warnings = List.copyOf(warnings);
    }

    /**
     * Returns a document without content.
     *
     * @return the empty document
     */
    public static BBCodeDocument empty() {
        return EMPTY;
    }

    /**
     * Returns the text of the document without any formatting, for example for a search index or a
     * short preview. There is an empty line between two blocks, list items keep their numbers, the
     * cells of a row are separated by tabs, and an image is replaced by its description. Of a tag of
     * the application there is the text between its opening and its closing tag.
     *
     * <p>The text is put together on each call.
     *
     * @return the text; never {@code null}
     */
    public String toPlainText() {
        return DocumentText.of(this).text();
    }
}
