package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.internal.number.FormattedNumber;
import io.github.leewyatt.rxcontrols.internal.number.NumberPart;
import javafx.scene.text.Font;
import javafx.scene.text.Text;

/**
 * The sizes of numbers in a font. All digits of a script take the width of the widest one.
 */
final class NumberMetrics {

    private final Text ruler = NumberGlyph.createText();
    private final double lineHeight;
    private final double baseline;
    private double digitWidth;
    private char measuredZero;

    NumberMetrics(Font font) {
        ruler.setFont(font == null ? Font.getDefault() : font);
        ruler.setText("0");
        lineHeight = ruler.getLayoutBounds().getHeight();
        baseline = ruler.getBaselineOffset();
    }

    double lineHeight() {
        return lineHeight;
    }

    double baseline() {
        return baseline;
    }

    double widthOf(NumberPart part) {
        return part.isDigit() ? digitWidth(part.zero()) : textWidth(part.text());
    }

    double widthOf(FormattedNumber number) {
        return number.parts().stream().mapToDouble(this::widthOf).sum();
    }

    /**
     * Returns the width of a digit.
     *
     * @param zero the zero of the script the digit is written in
     */
    double digitWidth(char zero) {
        if (zero != measuredZero) {
            measuredZero = zero;
            digitWidth = 0.0;
            for (int i = 0; i < 10; i++) {
                digitWidth = Math.max(digitWidth, textWidth(String.valueOf((char) (zero + i))));
            }
        }
        return digitWidth;
    }

    private double textWidth(String text) {
        ruler.setText(text);
        return ruler.getLayoutBounds().getWidth();
    }
}
