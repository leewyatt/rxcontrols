package io.github.leewyatt.rxcontrols.bbcode;

import javafx.scene.text.TextAlignment;

import java.util.List;
import java.util.Objects;

/**
 * A part of a document that takes up the whole width: a paragraph, a list, a table.
 */
public sealed interface BBCodeBlock {

    /**
     * A paragraph.
     *
     * @param content   the parts of the text
     * @param alignment how the lines are aligned, or {@code null} for the alignment of the place
     */
    record Paragraph(List<BBCodeInline> content, TextAlignment alignment) implements BBCodeBlock {

        /**
         * Creates a paragraph.
         *
         * @throws NullPointerException if {@code content} is or contains {@code null}
         */
        public Paragraph {
            content = List.copyOf(content);
        }
    }

    /**
     * A heading.
     *
     * @param level     the level, from 1 for the largest to 6
     * @param content   the parts of the text
     * @param alignment how the lines are aligned, or {@code null} for the alignment of the place
     */
    record Heading(int level, List<BBCodeInline> content, TextAlignment alignment) implements BBCodeBlock {

        /**
         * Creates a heading.
         *
         * @throws NullPointerException     if {@code content} is or contains {@code null}
         * @throws IllegalArgumentException if {@code level} is not between 1 and 6
         */
        public Heading {
            if (level < 1 || level > 6) {
                throw new IllegalArgumentException("level: " + level);
            }
            content = List.copyOf(content);
        }
    }

    /**
     * Something said by someone else.
     *
     * @param author who said it, or {@code null}
     * @param blocks the content
     */
    record Quote(String author, List<BBCodeBlock> blocks) implements BBCodeBlock {

        /**
         * Creates a quote.
         *
         * @throws NullPointerException if {@code blocks} is or contains {@code null}
         */
        public Quote {
            blocks = List.copyOf(blocks);
        }
    }

    /**
     * Lines of code.
     *
     * @param text     the code, exactly as it was written
     * @param language the language it is written in, or {@code null}
     */
    record Code(String text, String language) implements BBCodeBlock {

        /**
         * Creates a code block.
         *
         * @throws NullPointerException if {@code text} is {@code null}
         */
        public Code {
            Objects.requireNonNull(text, "text");
        }
    }

    /**
     * Content that is collapsed until the reader wants to see it.
     *
     * @param title  what is visible while the content is not, or {@code null}
     * @param blocks the content
     */
    record Spoiler(String title, List<BBCodeBlock> blocks) implements BBCodeBlock {

        /**
         * Creates a spoiler.
         *
         * @throws NullPointerException if {@code blocks} is or contains {@code null}
         */
        public Spoiler {
            blocks = List.copyOf(blocks);
        }
    }

    /**
     * Content that is moved in from the side by one level. For more levels, one is in the other.
     *
     * @param blocks the content
     */
    record Indent(List<BBCodeBlock> blocks) implements BBCodeBlock {

        /**
         * Creates an indent.
         *
         * @throws NullPointerException if {@code blocks} is or contains {@code null}
         */
        public Indent {
            blocks = List.copyOf(blocks);
        }
    }

    /**
     * Content that the text gives a look of its own.
     *
     * @param styleClasses the style classes; never {@code null}
     * @param inlineStyle  CSS, as for {@link javafx.scene.Node#setStyle}, or {@code null}
     * @param blocks       the content
     */
    record Div(List<String> styleClasses, String inlineStyle, List<BBCodeBlock> blocks) implements BBCodeBlock {

        /**
         * Creates a block with a look of its own.
         *
         * @throws NullPointerException if {@code styleClasses} or {@code blocks} is or contains
         *                              {@code null}
         */
        public Div {
            styleClasses = List.copyOf(styleClasses);
            blocks = List.copyOf(blocks);
        }
    }

    /**
     * A horizontal line.
     */
    record Rule() implements BBCodeBlock {
    }

    /**
     * A list.
     *
     * @param marker what is in front of the items
     * @param start  the number of the first item
     * @param items  the items
     */
    record ItemList(Marker marker, int start, List<Item> items) implements BBCodeBlock {

        /**
         * Creates a list.
         *
         * @throws NullPointerException if {@code marker} is {@code null}, or {@code items} is or
         *                              contains {@code null}
         */
        public ItemList {
            Objects.requireNonNull(marker, "marker");
            items = List.copyOf(items);
        }
    }

    /**
     * An item of a list.
     *
     * @param blocks the content
     */
    record Item(List<BBCodeBlock> blocks) {

        /**
         * Creates an item.
         *
         * @throws NullPointerException if {@code blocks} is or contains {@code null}
         */
        public Item {
            blocks = List.copyOf(blocks);
        }
    }

    /**
     * What is in front of the items of a list.
     */
    enum Marker {

        /** A filled circle. */
        DISC,

        /** The outline of a circle. */
        CIRCLE,

        /** A filled square. */
        SQUARE,

        /** 1, 2, 3. */
        DECIMAL,

        /** a, b, c. */
        LOWER_ALPHA,

        /** A, B, C. */
        UPPER_ALPHA,

        /** i, ii, iii. */
        LOWER_ROMAN,

        /** I, II, III. */
        UPPER_ROMAN;

        /**
         * Returns whether the items are numbered.
         *
         * @return {@code true} for numbers and letters
         */
        public boolean isOrdered() {
            return compareTo(DECIMAL) >= 0;
        }
    }

    /**
     * A table.
     *
     * @param rows the rows from top to bottom
     */
    record Table(List<Row> rows) implements BBCodeBlock {

        /**
         * Creates a table.
         *
         * @throws NullPointerException if {@code rows} is or contains {@code null}
         */
        public Table {
            rows = List.copyOf(rows);
        }
    }

    /**
     * A row of a table.
     *
     * @param cells the cells in reading order
     */
    record Row(List<Cell> cells) {

        /**
         * Creates a row.
         *
         * @throws NullPointerException if {@code cells} is or contains {@code null}
         */
        public Row {
            cells = List.copyOf(cells);
        }
    }

    /**
     * A cell of a table.
     *
     * @param header     whether this is the title of a column or row
     * @param columnSpan how many columns the cell takes up, at least 1
     * @param blocks     the content
     */
    record Cell(boolean header, int columnSpan, List<BBCodeBlock> blocks) {

        /**
         * Creates a cell.
         *
         * @throws NullPointerException     if {@code blocks} is or contains {@code null}
         * @throws IllegalArgumentException if {@code columnSpan} is less than 1
         */
        public Cell {
            if (columnSpan < 1) {
                throw new IllegalArgumentException("columnSpan: " + columnSpan);
            }
            blocks = List.copyOf(blocks);
        }
    }

    /**
     * A tag of the application that takes up the whole width.
     *
     * @param tag    the tag
     * @param blocks what is between the opening and the closing tag; empty unless the content of the
     *               tag is {@link BBCodeParser.Content#MARKUP markup}
     */
    record Custom(BBCodeTag tag, List<BBCodeBlock> blocks) implements BBCodeBlock {

        /**
         * Creates a tag of the application.
         *
         * @throws NullPointerException if {@code tag} is {@code null}, or {@code blocks} is or
         *                              contains {@code null}
         */
        public Custom {
            Objects.requireNonNull(tag, "tag");
            blocks = List.copyOf(blocks);
        }
    }
}
