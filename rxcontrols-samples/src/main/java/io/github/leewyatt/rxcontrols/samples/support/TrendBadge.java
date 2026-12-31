package io.github.leewyatt.rxcontrols.samples.support;

import io.github.leewyatt.rxcontrols.RXNumberFlow;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.RotateTransition;
import javafx.animation.Timeline;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.Pos;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.util.Duration;

import java.text.NumberFormat;

/**
 * A pill that shows how much a number has changed. It takes three animations: the
 * {@link RXNumberFlow} rolls the digits, the sign and the percent sign and grows with
 * them; the badge itself turns the arrow and fades the background. Each can
 * be switched off to see what the others do.
 */
public class TrendBadge extends HBox {

    private static final Color UP = Color.web("#15803d");
    private static final Color DOWN = Color.web("#be123c");
    private static final Color UNCHANGED = Color.web("#475569");

    private final RXNumberFlow number = new RXNumberFlow();
    private final Region arrow = new Region();
    private final RotateTransition turn = new RotateTransition(Duration.millis(500.0), arrow);
    private final Timeline fade = new Timeline();
    private final ObjectProperty<Color> fill = new SimpleObjectProperty<>(this, "fill", UNCHANGED);
    private boolean arrowAnimated = true;
    private boolean fillAnimated = true;

    /**
     * Creates a badge.
     *
     * @param change the change, where 0.05 is 5 %
     */
    public TrendBadge(double change) {
        super(6.0);
        getStyleClass().add("trend-badge");
        setAlignment(Pos.CENTER);
        setMaxSize(USE_PREF_SIZE, USE_PREF_SIZE);
        arrow.getStyleClass().add("arrow");
        RXSizing.lockToPrefSize(arrow);
        NumberFormat percent = NumberFormat.getPercentInstance();
        percent.setMaximumFractionDigits(1);
        number.setNumberFormat(percent);
        number.setTextFill(Color.WHITE);
        getChildren().addAll(arrow, number);
        fill.addListener(observable -> paint());
        number.setValue(change);
        fill.set(color(change));
        arrow.setRotate(angle(change));
        paint();
    }

    /**
     * Returns the number in the badge.
     *
     * @return the number
     */
    public final RXNumberFlow getNumber() {
        return number;
    }

    /**
     * Shows another change.
     *
     * @param change the change, where 0.05 is 5 %
     */
    public final void setChange(double change) {
        number.setValue(change);
        // Both go on from where they are when they are interrupted.
        turn.stop();
        fade.stop();
        if (arrowAnimated) {
            turn.setToAngle(angle(change));
            turn.play();
        } else {
            arrow.setRotate(angle(change));
        }
        if (fillAnimated) {
            fade.getKeyFrames().setAll(new KeyFrame(Duration.millis(300.0), new KeyValue(fill, color(change))));
            fade.play();
        } else {
            fill.set(color(change));
        }
    }

    /**
     * Sets whether the arrow turns or jumps.
     *
     * @param value {@code true} to turn it
     */
    public final void setArrowAnimated(boolean value) {
        arrowAnimated = value;
    }

    /**
     * Sets whether the background fades or jumps.
     *
     * @param value {@code true} to fade it
     */
    public final void setFillAnimated(boolean value) {
        fillAnimated = value;
    }

    private void paint() {
        setBackground(new Background(new BackgroundFill(fill.get(), new CornerRadii(999.0), null)));
    }

    // An unchanged number points neither up nor down.
    private static double angle(double change) {
        return change > 0.0 ? 0.0 : change < 0.0 ? 180.0 : 90.0;
    }

    private static Color color(double change) {
        return change > 0.0 ? UP : change < 0.0 ? DOWN : UNCHANGED;
    }
}
