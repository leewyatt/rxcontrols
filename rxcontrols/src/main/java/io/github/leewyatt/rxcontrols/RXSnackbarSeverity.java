package io.github.leewyatt.rxcontrols;

/**
 * Visual severity of a snackbar — a pure style hook. A non-{@code NONE} severity
 * sets its pseudo-class on the bar ({@code .rx-snackbar-host > .snackbar:error})
 * so the stylesheet can tint it; structure and behavior never change.
 * {@link #NONE} (the default) sets none.
 */
public enum RXSnackbarSeverity {

    /** Neutral bar; no severity pseudo-class is set. */
    NONE,

    /** Informational tint; pseudo-class {@code :info}. */
    INFO,

    /** Success tint; pseudo-class {@code :success}. */
    SUCCESS,

    /** Warning tint; pseudo-class {@code :warning}. */
    WARNING,

    /** Error tint; pseudo-class {@code :error}. */
    ERROR
}
