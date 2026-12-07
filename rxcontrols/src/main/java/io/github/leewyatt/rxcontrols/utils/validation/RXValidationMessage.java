package io.github.leewyatt.rxcontrols.utils.validation;

import java.util.Objects;

/**
 * One message of a validation rule: how serious it is, the text shown to the
 * user, and an optional code that application code and tests can rely on.
 *
 * <p>The library has no texts of its own: the text is shown as it is, so the
 * application localizes it. The code stays the same whatever the language,
 * for example an error code a server sent back.</p>
 *
 * @param severity whether the message keeps its check from passing
 * @param text     the text shown to the user
 * @param code     a stable identifier of the message, or {@code null}
 */
public record RXValidationMessage(Severity severity, String text, String code) {

    /**
     * How serious a message is.
     */
    public enum Severity {

        /** Shown to the user; the check still passes. */
        WARNING,

        /** The check does not pass. */
        ERROR
    }

    /**
     * Creates a message.
     *
     * @param severity whether the message keeps its check from passing
     * @param text     the text shown to the user
     * @param code     a stable identifier of the message, or {@code null}
     * @throws NullPointerException if {@code severity} or {@code text} is {@code null}
     */
    public RXValidationMessage {
        Objects.requireNonNull(severity, "severity");
        Objects.requireNonNull(text, "text");
    }

    /**
     * Creates an error without a code.
     *
     * @param text the text shown to the user
     * @return the message
     * @throws NullPointerException if {@code text} is {@code null}
     */
    public static RXValidationMessage error(String text) {
        return new RXValidationMessage(Severity.ERROR, text, null);
    }

    /**
     * Creates a warning without a code.
     *
     * @param text the text shown to the user
     * @return the message
     * @throws NullPointerException if {@code text} is {@code null}
     */
    public static RXValidationMessage warning(String text) {
        return new RXValidationMessage(Severity.WARNING, text, null);
    }

    /**
     * Returns a copy of this message with the given code.
     *
     * @param value the code, or {@code null} for none
     * @return the message with the code
     */
    public RXValidationMessage withCode(String value) {
        return new RXValidationMessage(severity, text, value);
    }

    /**
     * Returns whether this message keeps its check from passing.
     *
     * @return {@code true} for an error
     */
    public boolean isError() {
        return severity == Severity.ERROR;
    }
}
