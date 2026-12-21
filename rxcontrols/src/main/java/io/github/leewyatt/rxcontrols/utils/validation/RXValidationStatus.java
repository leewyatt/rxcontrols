package io.github.leewyatt.rxcontrols.utils.validation;

/**
 * The state of one check, or the summary of a group of checks, for the inputs
 * as they are now.
 *
 * <p>A group summarizes its checks in this order of precedence:
 * {@link #INVALID}, {@link #FAILED}, {@link #PENDING}, {@link #UNVALIDATED},
 * {@link #VALID}. A group whose checks all pass, or do not apply, is
 * {@code VALID}.</p>
 */
public enum RXValidationStatus {

    /** The check does not apply to the current inputs. It reports nothing and passes. */
    NOT_APPLICABLE,

    /**
     * The synchronous rules pass, and an asynchronous rule that runs only on
     * request has not been asked about the current inputs. Validating asks it.
     */
    UNVALIDATED,

    /** An asynchronous rule is waiting to start, or waiting for its answer, for the current inputs. */
    PENDING,

    /** Every rule accepts the current inputs. */
    VALID,

    /** A rule rejects the current inputs. */
    INVALID,

    /**
     * The inputs could not be checked: a rule threw, or an asynchronous rule
     * failed or timed out. It is no verdict on the inputs; validating again
     * runs the rules again.
     */
    FAILED;

    /**
     * Returns whether this state lets a form go on.
     *
     * @return {@code true} for {@link #VALID} and {@link #NOT_APPLICABLE}
     */
    public boolean passes() {
        return this == VALID || this == NOT_APPLICABLE;
    }
}
