package io.github.leewyatt.rxcontrols.internal.number;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests that the spring settles, does not depend on the frame rate, and keeps its speed
 * when its target moves.
 */
class SpringTest {

    private static final double STIFFNESS = Spring.SETTLE_STIFFNESS;

    @Test
    void settlesWithinOneUnitOfTimeWithoutOvershoot() {
        Spring spring = new Spring(0.0);
        spring.moveTo(1.0);
        double before = 0.0;
        for (int i = 0; i < 100; i++) {
            spring.advance(0.01, STIFFNESS);
            assertTrue(spring.position() >= before && spring.position() <= 1.0, "at " + spring.position());
            before = spring.position();
        }
        assertEquals(1.0, spring.position(), 0.0011);
    }

    @Test
    void theFrameRateDoesNotChangeTheMotion() {
        Spring smooth = new Spring(0.0);
        Spring rough = new Spring(0.0);
        smooth.moveTo(5.0);
        rough.moveTo(5.0);
        for (int i = 0; i < 40; i++) {
            smooth.advance(0.01, STIFFNESS);
        }
        rough.advance(0.25, STIFFNESS);
        rough.advance(0.15, STIFFNESS);
        assertEquals(smooth.position(), rough.position(), 1e-9);
    }

    @Test
    void aNewTargetKeepsPositionAndSpeed() {
        Spring spring = new Spring(0.0);
        spring.moveTo(10.0);
        spring.advance(0.1, STIFFNESS);
        double at = spring.position();
        spring.advance(0.0001, STIFFNESS);
        double speed = (spring.position() - at) / 0.0001;

        spring.moveTo(-10.0);
        at = spring.position();
        spring.advance(0.0001, STIFFNESS);
        assertEquals(speed, (spring.position() - at) / 0.0001, speed * 0.05, "still moving on");
    }
}
