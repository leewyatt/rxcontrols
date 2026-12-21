package io.github.leewyatt.rxcontrols;

/**
 * Trigger source for the decoration animations of buttons and labels
 * ({@link RXAnimatedButton} and {@link RXAnimatedLabel} subclasses): the animation plays
 * forward while the trigger state is active and reverses from the current
 * progress when it turns inactive.
 */
public enum RXAnimationTrigger {

    /**
     * Animate while the pointer hovers the control.
     */
    HOVER,

    /**
     * Animate while the primary mouse button is held down on the control.
     */
    PRESSED,

    /**
     * The decoration moves only via programmatic
     * playback such as {@code playAnimation()}.
     * In JavaFX 17 CSS, use {@code -rx-animation-trigger: "RXAnimationTrigger.NONE";}
     * because the parser treats bare {@code none} as a null value.
     */
    NONE
}
