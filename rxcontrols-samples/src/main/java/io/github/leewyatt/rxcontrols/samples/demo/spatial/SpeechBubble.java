package io.github.leewyatt.rxcontrols.samples.demo.spatial;

import javafx.geometry.Dimension2D;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Font;
import javafx.scene.text.Text;

/**
 * Shows what somebody says in {@link RpgWorldDemo}. The spatial view does not measure its cells:
 * the rectangle of an item comes from the application, so the size of the text is computed before
 * there is a cell.
 */
final class SpeechBubble extends StackPane {

    private static final Font FONT = Font.font(14.0);
    private static final double MAX_TEXT_WIDTH = 250.0;
    private static final double PADDING_X = 14.0;
    private static final double PADDING_Y = 10.0;

    private final Text message = new Text();

    SpeechBubble() {
        getStyleClass().add("speech-bubble");
        message.getStyleClass().add("message");
        message.setFont(FONT);
        getChildren().add(message);
    }

    void setMessage(String text) {
        setMessage(message, text);
    }

    /** Returns the size of a bubble with a text, in whole pixels. */
    static Dimension2D measure(String text) {
        Text message = new Text();
        message.setFont(FONT);
        setMessage(message, text);
        return new Dimension2D(Math.ceil(message.getLayoutBounds().getWidth() + 2 * PADDING_X),
                Math.ceil(message.getLayoutBounds().getHeight() + 2 * PADDING_Y));
    }

    private static void setMessage(Text message, String text) {
        message.setText(text);
        message.setWrappingWidth(0);
        if (message.getLayoutBounds().getWidth() > MAX_TEXT_WIDTH) {
            message.setWrappingWidth(MAX_TEXT_WIDTH);
        }
    }
}
