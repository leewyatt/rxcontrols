package io.github.leewyatt.rxcontrols.bbcode;

import java.util.List;
import java.util.Objects;

/**
 * A part of a line of text. The parts of a paragraph follow one another without nesting: each
 * carries everything that applies to it in its {@link #style() style}.
 */
public sealed interface BBCodeInline {

    /**
     * Returns the formatting of this part.
     *
     * @return the style; never {@code null}
     */
    BBCodeStyle style();

    /**
     * A run of characters with one style.
     *
     * @param text  the characters; a line feed starts a new line
     * @param style the style
     */
    record Text(String text, BBCodeStyle style) implements BBCodeInline {

        /**
         * Creates a run of characters.
         *
         * @throws NullPointerException if an argument is {@code null}
         */
        public Text {
            Objects.requireNonNull(text, "text");
            Objects.requireNonNull(style, "style");
        }
    }

    /**
     * An image.
     *
     * @param source      the address of the image
     * @param description what the image shows, or {@code null}
     * @param width       the requested width in pixels, or {@code 0} if there is none
     * @param height      the requested height in pixels, or {@code 0} if there is none
     * @param style       the style; only its link applies to an image
     */
    record Image(String source, String description, double width, double height,
                 BBCodeStyle style) implements BBCodeInline {

        /**
         * Creates an image.
         *
         * @throws NullPointerException if {@code source} or {@code style} is {@code null}
         */
        public Image {
            Objects.requireNonNull(source, "source");
            Objects.requireNonNull(style, "style");
        }
    }

    /**
     * A tag of the application within a line.
     *
     * @param tag     the tag
     * @param content what is between the opening and the closing tag; empty unless the content of the
     *                tag is {@link BBCodeParser.Content#MARKUP markup}
     * @param style   the style
     */
    record Custom(BBCodeTag tag, List<BBCodeInline> content, BBCodeStyle style) implements BBCodeInline {

        /**
         * Creates a tag of the application.
         *
         * @throws NullPointerException if an argument is {@code null}
         */
        public Custom {
            Objects.requireNonNull(tag, "tag");
            content = List.copyOf(content);
            Objects.requireNonNull(style, "style");
        }
    }
}
