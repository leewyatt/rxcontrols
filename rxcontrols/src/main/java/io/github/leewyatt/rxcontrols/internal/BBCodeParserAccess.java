package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.bbcode.BBCodeParser;
import io.github.leewyatt.rxcontrols.bbcode.BBCodeTagContext;
import javafx.scene.Node;
import javafx.util.Callback;

import java.util.Map;
import java.util.function.Function;

/**
 * Lets the skin of a BBCode view, which lives in another package, see what creates the nodes of the
 * tags that the application has added to a parser.
 */
public final class BBCodeParserAccess {

    private static Function<BBCodeParser, Map<String, Callback<BBCodeTagContext, Node>>> factoryReader;

    private BBCodeParserAccess() {
    }

    /**
     * Installs the reader. Called once, when the parser class is loaded.
     *
     * @param reader returns the factories of a parser
     */
    public static void setFactoryReader(
            Function<BBCodeParser, Map<String, Callback<BBCodeTagContext, Node>>> reader) {
        factoryReader = reader;
    }

    /**
     * Returns the factories of the tags that have one of their own.
     *
     * @param parser the parser, or {@code null} for the default, which has none
     * @return the factories by the name of the tag; cannot be changed
     */
    public static Map<String, Callback<BBCodeTagContext, Node>> factories(BBCodeParser parser) {
        return parser == null ? Map.of() : factoryReader.apply(parser);
    }
}
