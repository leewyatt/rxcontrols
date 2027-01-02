package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXBBCodeView;
import io.github.leewyatt.rxcontrols.internal.bbcode.DocumentText;

import java.util.function.Function;

/**
 * Lets the skin of a BBCode view, which lives in another package, see where in the text of the
 * document each passage is.
 */
public final class BBCodeViewAccess {

    private static Function<RXBBCodeView, DocumentText> textReader;

    private BBCodeViewAccess() {
    }

    /**
     * Installs the reader. Called once, when the view class is loaded.
     *
     * @param reader returns the text of the document of a view
     */
    public static void setTextReader(Function<RXBBCodeView, DocumentText> reader) {
        textReader = reader;
    }

    /**
     * Returns the text of the document that a view shows.
     *
     * @param view the view
     * @return the text; belongs to the current document
     */
    public static DocumentText text(RXBBCodeView view) {
        return textReader.apply(view);
    }
}
