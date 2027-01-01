package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXNumberSpinner;

import java.util.function.BiConsumer;

/**
 * Lets the skin of a number spinner, which lives in another package, tell the spinner how
 * to commit what is being typed. Only the skin has the text field.
 */
public final class NumberSpinnerAccess {

    private static BiConsumer<RXNumberSpinner, Runnable> commitActionWriter;

    private NumberSpinnerAccess() {
    }

    /**
     * Installs the writer. Called once, when the spinner class is loaded.
     *
     * @param writer sets the commit action of the given spinner
     */
    public static void setCommitActionWriter(BiConsumer<RXNumberSpinner, Runnable> writer) {
        commitActionWriter = writer;
    }

    /**
     * Sets what commits the text being typed.
     *
     * @param spinner the spinner
     * @param action  the action, or {@code null} while there is no text field
     */
    public static void setCommitAction(RXNumberSpinner spinner, Runnable action) {
        commitActionWriter.accept(spinner, action);
    }
}
