package io.github.leewyatt.rxcontrols.internal.number;

import javafx.scene.control.TextFormatter;

import java.util.function.UnaryOperator;

/**
 * Validates both ordinary edits and input method compositions. The default
 * accepts plain decimal text.
 */
public class NumberFieldChangeFilter implements UnaryOperator<TextFormatter.Change> {

    /**
     * Creates a plain decimal edit filter.
     */
    public NumberFieldChangeFilter() {
    }

    /** {@inheritDoc} */
    @Override
    public final TextFormatter.Change apply(TextFormatter.Change change) {
        String proposed = change.getControlNewText();
        if (proposed == null || proposed.isEmpty()) {
            return change;
        }
        return isAcceptable(proposed) ? change : null;
    }

    /**
     * Checks the entire proposed text, including incomplete numbers.
     *
     * @param text the proposed text
     * @return whether the edit is allowed
     */
    public boolean isAcceptable(String text) {
        if ("-".equals(text) || "+".equals(text)) {
            return true;
        }
        int decCount = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '-' || c == '+') {
                if (i != 0) {
                    return false;
                }
                continue;
            }
            if (c >= '0' && c <= '9') {
                continue;
            }
            if (c == '.') {
                decCount++;
                if (decCount > 1) {
                    return false;
                }
                continue;
            }
            return false;
        }
        return true;
    }
}
