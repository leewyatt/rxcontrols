package io.github.leewyatt.rxcontrols.bbcode;

import javafx.scene.paint.Color;

import java.util.List;
import java.util.Objects;

/**
 * How a piece of text inside of a paragraph looks.
 *
 * @param bold          whether the text is bold
 * @param italic        whether the text is italic
 * @param underline     whether the text is underlined
 * @param strikethrough whether the text is struck through
 * @param code          whether the text is code within a sentence
 * @param concealed     whether the text is covered until the reader uncovers it
 * @param script        whether the text is raised or lowered; never {@code null}
 * @param color         the color of the text, or {@code null} for the usual one
 * @param highlighted   whether the text is marked with a color behind it
 * @param highlight     the color behind highlighted text, or {@code null} for the usual one
 * @param fontFamily    the font family, or {@code null} for the usual one
 * @param fontScale     the size of the text as a multiple of the size of its paragraph
 * @param fontSize      the size of the text in pixels, or {@code 0} to go by {@code fontScale}
 * @param link          the address the text leads to, or {@code null} if it is not a link
 * @param styleClasses  the style classes of the characters; never {@code null}
 * @param inlineStyle   CSS for the characters, as for {@link javafx.scene.Node#setStyle}, or {@code null}
 */
public record BBCodeStyle(boolean bold, boolean italic, boolean underline, boolean strikethrough,
                          boolean code, boolean concealed, Script script, Color color, boolean highlighted,
                          Color highlight, String fontFamily, double fontScale, double fontSize, String link,
                          List<String> styleClasses, String inlineStyle) {

    /**
     * Text without any formatting.
     */
    public static final BBCodeStyle PLAIN = new BBCodeStyle(false, false, false, false, false, false,
            Script.NONE, null, false, null, null, 1, 0, null, List.of(), null);

    /**
     * Whether text is raised or lowered.
     */
    public enum Script {

        /** On the line. */
        NONE,

        /** Small and lowered. */
        SUB,

        /** Small and raised. */
        SUPER
    }

    /**
     * Creates a style.
     *
     * @throws NullPointerException if {@code script} is {@code null}, or {@code styleClasses} is or
     *                              contains {@code null}
     */
    public BBCodeStyle {
        Objects.requireNonNull(script, "script");
        styleClasses = List.copyOf(styleClasses);
    }
}
