package io.github.leewyatt.rxcontrols.bbcode;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * A tag that the application has added to its {@link BBCodeParser}, as it was written in the text.
 *
 * @param name       the name in lower case, as it was given to the parser
 * @param value      what follows the name after {@code =}, or {@code null}: {@code 42} for
 *                   {@code [user=42]}
 * @param attributes the other values by their lower-case names, in the order in which they were
 *                   written
 * @param text       the text between the opening and the closing tag without any formatting; empty
 *                   for a tag without content
 */
public record BBCodeTag(String name, String value, Map<String, String> attributes, String text) {

    /**
     * Creates a tag.
     *
     * @throws NullPointerException if an argument other than {@code value} is {@code null}
     */
    public BBCodeTag {
        Objects.requireNonNull(name, "name");
        attributes = Collections.unmodifiableMap(new LinkedHashMap<>(attributes));
        Objects.requireNonNull(text, "text");
    }
}
