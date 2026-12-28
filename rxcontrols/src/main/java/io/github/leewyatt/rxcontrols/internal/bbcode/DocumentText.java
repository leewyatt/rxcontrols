package io.github.leewyatt.rxcontrols.internal.bbcode;

import io.github.leewyatt.rxcontrols.bbcode.BBCodeBlock;
import io.github.leewyatt.rxcontrols.bbcode.BBCodeBlock.Marker;
import io.github.leewyatt.rxcontrols.bbcode.BBCodeDocument;
import io.github.leewyatt.rxcontrols.bbcode.BBCodeInline;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The text of a document without formatting, and where in it the passages are that the reader sees
 * as one piece of text: a paragraph, the code of a code block, the author of a quote.
 *
 * <p>The passages are numbered in the order of the document. What is between them, like line breaks
 * and the numbers of list items, belongs to none.
 */
public final class DocumentText {

    private static final String BETWEEN_BLOCKS = "\n\n";
    private static final int LETTERS = 26;
    private static final int[] ROMAN_VALUES = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
    private static final String[] ROMAN_DIGITS =
            {"m", "cm", "d", "cd", "c", "xc", "l", "xl", "x", "ix", "v", "iv", "i"};
    // Roman numerals get unreadable from here on, like in a browser
    private static final int MAX_ROMAN = 3999;

    private final StringBuilder builder = new StringBuilder();
    private final List<int[]> passages = new ArrayList<>();
    private final int[] firstPassages;
    private final String text;

    private DocumentText(List<BBCodeBlock> blocks) {
        firstPassages = new int[blocks.size() + 1];
        for (int i = 0; i < blocks.size(); i++) {
            firstPassages[i] = passages.size();
            separate(BETWEEN_BLOCKS);
            append(blocks.get(i), "");
        }
        firstPassages[blocks.size()] = passages.size();
        text = builder.toString();
    }

    /**
     * Collects the text of a document.
     *
     * @param document the document
     * @return the text
     */
    public static DocumentText of(BBCodeDocument document) {
        return of(document.blocks());
    }

    /**
     * Collects the text of some blocks.
     *
     * @param blocks the blocks
     * @return the text
     */
    public static DocumentText of(List<BBCodeBlock> blocks) {
        return new DocumentText(blocks);
    }

    /**
     * Returns the whole text.
     *
     * @return the text
     */
    public String text() {
        return text;
    }

    /**
     * Returns how many passages there are.
     *
     * @return the number of passages
     */
    public int passageCount() {
        return passages.size();
    }

    /**
     * Returns where a passage begins in the text.
     *
     * @param passage the number of the passage
     * @return the index of its first character
     */
    public int start(int passage) {
        return passages.get(passage)[0];
    }

    /**
     * Returns where a passage ends in the text.
     *
     * @param passage the number of the passage
     * @return the index behind its last character
     */
    public int end(int passage) {
        return passages.get(passage)[1];
    }

    /**
     * Returns the first passage of a block of the document.
     *
     * @param block the index of the block, or the number of blocks for the end
     * @return the number of the passage
     */
    public int firstPassage(int block) {
        return firstPassages[block];
    }

    /**
     * Returns how many passages there are in some blocks.
     *
     * @param blocks the blocks
     * @return the number of passages
     */
    public static int countPassages(List<BBCodeBlock> blocks) {
        return of(blocks).passageCount();
    }

    /**
     * Returns the text of the parts of a line.
     *
     * @param content the parts
     * @return the text
     */
    public static String textOf(List<BBCodeInline> content) {
        StringBuilder result = new StringBuilder();
        for (BBCodeInline part : content) {
            result.append(textOf(part));
        }
        return result.toString();
    }

    /**
     * Returns the text of a part of a line.
     *
     * @param part the part
     * @return the text; the description of an image, or nothing
     */
    public static String textOf(BBCodeInline part) {
        if (part instanceof BBCodeInline.Text run) {
            return run.text();
        }
        if (part instanceof BBCodeInline.Image image) {
            return image.description() == null ? "" : image.description();
        }
        return ((BBCodeInline.Custom) part).tag().text();
    }

    /**
     * Returns the number in front of an item of a numbered list.
     *
     * @param marker the kind of number
     * @param number the number
     * @return the number as it is shown, without a dot
     */
    public static String format(Marker marker, int number) {
        return switch (marker) {
            case LOWER_ALPHA -> letters(number);
            case UPPER_ALPHA -> letters(number).toUpperCase(Locale.ROOT);
            case LOWER_ROMAN -> roman(number);
            case UPPER_ROMAN -> roman(number).toUpperCase(Locale.ROOT);
            default -> String.valueOf(number);
        };
    }

    private static String letters(int number) {
        if (number < 1) {
            return String.valueOf(number);
        }
        StringBuilder result = new StringBuilder();
        for (int rest = number; rest > 0; rest = (rest - 1) / LETTERS) {
            result.insert(0, (char) ('a' + (rest - 1) % LETTERS));
        }
        return result.toString();
    }

    private static String roman(int number) {
        if (number < 1 || number > MAX_ROMAN) {
            return String.valueOf(number);
        }
        StringBuilder result = new StringBuilder();
        int rest = number;
        for (int i = 0; i < ROMAN_VALUES.length; i++) {
            while (rest >= ROMAN_VALUES[i]) {
                result.append(ROMAN_DIGITS[i]);
                rest -= ROMAN_VALUES[i];
            }
        }
        return result.toString();
    }

    // ==================== Blocks ====================

    private void separate(String separator) {
        if (builder.length() > 0) {
            builder.append(separator);
        }
    }

    private void addPassage(String passage) {
        int start = builder.length();
        builder.append(passage);
        passages.add(new int[]{start, builder.length()});
    }

    private void append(List<BBCodeBlock> blocks, String separator, String indent) {
        boolean isFirst = true;
        for (BBCodeBlock block : blocks) {
            if (!isFirst) {
                builder.append(separator).append(indent);
            }
            append(block, indent);
            isFirst = false;
        }
    }

    private void append(BBCodeBlock block, String indent) {
        if (block instanceof BBCodeBlock.Paragraph paragraph) {
            addPassage(textOf(paragraph.content()));
        } else if (block instanceof BBCodeBlock.Heading heading) {
            addPassage(textOf(heading.content()));
        } else if (block instanceof BBCodeBlock.Code code) {
            addPassage(code.text());
        } else if (block instanceof BBCodeBlock.Quote quote) {
            if (quote.author() != null) {
                addPassage(quote.author());
                if (!quote.blocks().isEmpty()) {
                    builder.append('\n').append(indent);
                }
            }
            append(quote.blocks(), BETWEEN_BLOCKS, indent);
        } else if (block instanceof BBCodeBlock.Spoiler spoiler) {
            if (spoiler.title() != null) {
                builder.append(spoiler.title()).append('\n').append(indent);
            }
            append(spoiler.blocks(), BETWEEN_BLOCKS, indent);
        } else if (block instanceof BBCodeBlock.Indent moved) {
            append(moved.blocks(), BETWEEN_BLOCKS, indent);
        } else if (block instanceof BBCodeBlock.ItemList list) {
            appendList(list, indent);
        } else if (block instanceof BBCodeBlock.Table table) {
            appendTable(table, indent);
        } else if (block instanceof BBCodeBlock.Custom custom) {
            if (custom.blocks().isEmpty()) {
                builder.append(custom.tag().text());
            } else {
                append(custom.blocks(), BETWEEN_BLOCKS, indent);
            }
        }
    }

    private void appendList(BBCodeBlock.ItemList list, String indent) {
        int number = list.start();
        boolean isFirst = true;
        for (BBCodeBlock.Item item : list.items()) {
            if (!isFirst) {
                builder.append('\n').append(indent);
            }
            String marker = list.marker().isOrdered() ? format(list.marker(), number) + ". " : "\u2022 ";
            builder.append(marker);
            append(item.blocks(), "\n", indent + " ".repeat(marker.length()));
            number++;
            isFirst = false;
        }
    }

    private void appendTable(BBCodeBlock.Table table, String indent) {
        boolean isFirstRow = true;
        for (BBCodeBlock.Row row : table.rows()) {
            if (!isFirstRow) {
                builder.append('\n').append(indent);
            }
            boolean isFirstCell = true;
            for (BBCodeBlock.Cell cell : row.cells()) {
                if (!isFirstCell) {
                    builder.append('\t');
                }
                append(cell.blocks(), "\n", indent);
                isFirstCell = false;
            }
            isFirstRow = false;
        }
    }
}
