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

    /**
     * Lets an edit through if the text is acceptable after it. An edit that is not is
     * tried again without the space around it: a number copied from a table or a page
     * often comes with a line end or a space. Moving the caret and selecting are always
     * let through: a format may write text that cannot be typed, such as an exponent, and
     * it has to be possible to replace that.
     *
     * @param change the edit
     * @return the edit, or {@code null} to reject it
     */
    @Override
    public final TextFormatter.Change apply(TextFormatter.Change change) {
        if (!change.isContentChange() || isAcceptableEdit(change)) {
            return change;
        }
        String text = withoutOuterSpace(change.getText());
        if (text.isEmpty() || text.length() == change.getText().length()) {
            return null;
        }
        change.setText(text);
        int end = change.getRangeStart() + text.length();
        change.selectRange(end, end);
        return isAcceptableEdit(change) ? change : null;
    }

    private boolean isAcceptableEdit(TextFormatter.Change change) {
        String proposed = change.getControlNewText();
        return proposed == null || proposed.isEmpty() || isAcceptable(proposed);
    }

    private static String withoutOuterSpace(String text) {
        int start = 0;
        int end = text.length();
        while (start < end && isSpace(text.charAt(start))) {
            start++;
        }
        while (end > start && isSpace(text.charAt(end - 1))) {
            end--;
        }
        return text.substring(start, end);
    }

    // The second test adds the spaces that do not break a line.
    private static boolean isSpace(char c) {
        return Character.isWhitespace(c) || Character.isSpaceChar(c);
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
