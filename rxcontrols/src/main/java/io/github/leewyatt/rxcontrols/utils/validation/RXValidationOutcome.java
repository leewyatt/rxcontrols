package io.github.leewyatt.rxcontrols.utils.validation;

/**
 * How one attempt to pass a group of checks ended, as reported by
 * {@link RXValidator#validate(java.util.function.Consumer)}.
 */
public enum RXValidationOutcome {

    /** Every check that applies accepts the inputs the attempt started with. */
    PASSED,

    /** A rule rejects the inputs. */
    REJECTED,

    /**
     * A rule could not be evaluated, so nothing is known about the inputs.
     * Trying again runs it again.
     */
    FAILED,

    /**
     * The attempt no longer counts: an input of the group changed while it
     * waited, a newer attempt replaced it, or the group was reset, cancelled
     * or disposed.
     */
    SUPERSEDED
}
