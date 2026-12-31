package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.internal.number.DigitRoll;
import io.github.leewyatt.rxcontrols.internal.number.NumberPart;
import io.github.leewyatt.rxcontrols.internal.number.Spring;
import io.github.leewyatt.rxcontrols.utils.RXMath;
import javafx.geometry.VPos;
import javafx.scene.AccessibleRole;
import javafx.scene.Group;
import javafx.scene.text.Text;
import javafx.scene.text.TextBoundsType;

/**
 * A digit or a symbol of a number on screen, together with its motion. A digit is a reel
 * of which at most two digits are visible, so two texts are enough for any distance.
 */
final class NumberGlyph extends Group {

    // Below this part of a digit, the neighbor on the reel is not visible yet.
    private static final double AT_REST = 0.001;
    private static final double INVISIBLE = 0.001;

    // Fading ends in half the time of the movement, before the slow last part of it.
    private static final double FADE_SPEED = 2.0;

    private final Text front;
    // The next digit of the reel, below the front one; null for a symbol.
    private final Text back;

    // The distance of the left edge from the end of the integer digits.
    private final Spring offset = new Spring(0.0);
    private final Spring opacity = new Spring(1.0);
    // Counts the digits the reel has turned by; its digit is the remainder by the length.
    private final Spring reel = new Spring(0.0);

    private int length = 10;
    private char zero;
    private int digit;
    private double width;
    private double pitch;
    private boolean leaving;

    NumberGlyph(NumberPart part, Text front, Text back) {
        this.front = front;
        this.back = back;
        setManaged(false);
        getChildren().add(front);
        if (back != null) {
            getChildren().add(back);
        }
        zero = part.zero();
        front.setText(part.text());
    }

    /**
     * Creates a text in the way labels draw theirs.
     */
    static Text createText() {
        Text text = new Text();
        text.getStyleClass().add("text");
        text.setBoundsType(TextBoundsType.LOGICAL_VERTICAL_CENTER);
        text.setTextOrigin(VPos.TOP);
        text.setManaged(false);
        // Assistive technology reads the control, not its digits one by one.
        text.setAccessibleRole(AccessibleRole.NODE);
        return text;
    }

    boolean isDigit() {
        return back != null;
    }

    boolean isLeaving() {
        return leaving;
    }

    /**
     * Returns whether the glyph is on its way out and cannot be seen any more.
     */
    boolean isGone() {
        return leaving && opacity.position() < INVISIBLE;
    }

    double target() {
        return offset.target();
    }

    // ==================== Targets ====================

    /**
     * Sets the size of the glyph: the width of its place and the height of a line.
     */
    void measure(double width, double pitch) {
        this.width = width;
        this.pitch = pitch;
    }

    double width() {
        return width;
    }

    /**
     * Puts a new glyph at its starting place, still invisible.
     */
    void enterAt(double startOffset) {
        offset.snapTo(startOffset);
        opacity.snapTo(0.0);
    }

    void moveTo(double targetOffset) {
        offset.moveTo(targetOffset);
        opacity.moveTo(1.0);
        leaving = false;
    }

    void leaveTo(double targetOffset) {
        offset.moveTo(targetOffset);
        opacity.moveTo(0.0);
        leaving = true;
    }

    /**
     * Rolls to a digit.
     *
     * @param next      the digit
     * @param zero      the zero of the script to write it in
     * @param direction the direction of the number, see {@link DigitRoll#direction}
     * @param length    how many digits the place has
     */
    void rollTo(int next, char zero, int direction, int length) {
        // A digit the place should never show still has to be shown.
        int digits = Math.max(digit, next) < length ? length : 10;
        if (digits != this.length || zero != this.zero) {
            // Continue on the first turn, where the visible digit is the same for any length.
            reel.shift(-Math.floor(reel.position() / this.length) * this.length);
            reel.moveTo(digit);
            this.length = digits;
            this.zero = zero;
        }
        reel.moveTo(reel.target() + DigitRoll.steps(digit, next, direction, digits));
        digit = next;
    }

    // ==================== Motion ====================

    void advance(double time) {
        offset.advance(time, Spring.SETTLE_STIFFNESS);
        reel.advance(time, Spring.SETTLE_STIFFNESS);
        opacity.advance(time * FADE_SPEED, Spring.SETTLE_STIFFNESS);
    }

    void finish() {
        offset.snapTo(offset.target());
        opacity.snapTo(opacity.target());
        reel.snapTo(digit);
    }

    /**
     * Shows the current state of the motion.
     *
     * @param origin where the integer digits end
     */
    void show(double origin) {
        setTranslateX(origin + offset.position());
        double visibility = RXMath.clamp0To1(opacity.position());
        front.setOpacity(visibility);
        if (back == null) {
            return;
        }
        double turned = Math.floor(reel.position());
        double part = reel.position() - turned;
        place(front, (int) turned, -part);
        back.setVisible(part > AT_REST);
        if (back.isVisible()) {
            place(back, (int) turned + 1, 1.0 - part);
            back.setOpacity(visibility);
        }
    }

    private void place(Text text, int turned, double lines) {
        String shown = String.valueOf((char) (zero + Math.floorMod(turned, length)));
        if (!shown.equals(text.getText())) {
            text.setText(shown);
        }
        text.setTranslateX((width - text.getLayoutBounds().getWidth()) / 2.0);
        text.setTranslateY(lines * pitch);
    }
}
