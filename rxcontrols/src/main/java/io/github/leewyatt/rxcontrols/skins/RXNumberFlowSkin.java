package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXNumberFlow;
import io.github.leewyatt.rxcontrols.internal.number.DigitRoll;
import io.github.leewyatt.rxcontrols.internal.number.FormattedNumber;
import io.github.leewyatt.rxcontrols.internal.number.NumberPart;
import io.github.leewyatt.rxcontrols.internal.number.Spring;
import javafx.animation.AnimationTimer;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.geometry.HPos;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Group;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.util.Duration;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Default skin of {@link RXNumberFlow}. Every digit and symbol keeps its distance from
 * the end of the integer digits, which stays put among the glyphs while places are added
 * on either side of it. All positions follow springs, so a new number takes over from
 * whatever is on screen.
 */
public class RXNumberFlowSkin extends RXSkinBase<RXNumberFlow> {

    // How much of the height of a line fades out at the top and the bottom while digits
    // roll. In most fonts, digits at rest are lower than that.
    private static final double FADE = 0.16;
    private static final double NANOS_PER_MILLI = 1_000_000.0;

    // Laid out from left to right in every orientation, as numbers are.
    private final Pane content = new Pane();
    // Digits are cut off at the edges of the number, so a new place comes out from behind
    // its neighbor and digits fade at the top and the bottom. Symbols are not.
    private final Group digits = new Group();
    private final Group symbols = new Group();
    private final Rectangle window = new Rectangle();

    private final Map<NumberPart.Key, NumberGlyph> glyphs = new HashMap<>();
    // Distances from the end of the integer digits: the edges of the text and of its digits.
    private final Spring textStart = new Spring(0.0);
    private final Spring textEnd = new Spring(0.0);
    private final Spring digitsStart = new Spring(0.0);
    private final Spring digitsEnd = new Spring(0.0);

    private NumberMetrics metrics = new NumberMetrics(Font.getDefault());
    private Font measuredFont;
    private Number shownValue;
    // Null while the glyphs have to be made anew.
    private String shownText;
    // The zero of the script the digits are written in, for places on their way out.
    private char zero = '0';
    private double contentWidth;

    private final AnimationTimer timer = new AnimationTimer() {
        @Override
        public void handle(long now) {
            onFrame(now);
        }
    };
    private boolean running;
    private long lastFrame;
    // The time since the last change, as a part of the animation duration.
    private double elapsed;

    private final InvalidationListener skinListener = observable -> activate();
    private final ReadOnlyBooleanProperty treeShowing;
    private boolean activated;

    /**
     * Creates the skin for a number flow. It adds nothing to the control until it is its
     * skin.
     *
     * @param control the control
     */
    public RXNumberFlowSkin(RXNumberFlow control) {
        super(control);
        treeShowing = controlTreeShowingProperty();
        WeakInvalidationListener weakSkinListener = new WeakInvalidationListener(skinListener);
        control.skinProperty().addListener(weakSkinListener);
        disposer.registerDisposeTask(() -> control.skinProperty().removeListener(weakSkinListener));
    }

    // Not install(): since JavaFX 20, Skin has a method of that name.
    private void activate() {
        RXNumberFlow flow = getSkinnable();
        if (activated || flow == null || flow.getSkin() != this) {
            return;
        }
        activated = true;
        digits.setManaged(false);
        symbols.setManaged(false);
        content.setManaged(false);
        content.setMouseTransparent(true);
        content.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        content.getChildren().addAll(digits, symbols);
        window.setFill(new LinearGradient(0.0, 0.0, 0.0, 1.0, true, CycleMethod.NO_CYCLE,
                new Stop(0.0, Color.TRANSPARENT), new Stop(FADE, Color.BLACK),
                new Stop(1.0 - FADE, Color.BLACK), new Stop(1.0, Color.TRANSPARENT)));
        getChildren().add(content);

        disposer.registerListener(flow.valueProperty(), this::onValueChanged);
        disposer.registerListener(flow.numberFormatProperty(), this::update);
        // Measured in the layout: when any style changes, CSS may reset the font and set the
        // same one again, which must not end an animation.
        disposer.registerListener(flow.fontProperty(), flow::requestLayout);
        disposer.registerListener(flow.effectiveNodeOrientationProperty(), this::rebuild);
        disposer.registerListener(flow.animatedProperty(), this::finishUnlessAnimated);
        disposer.registerListener(treeShowing, this::finishUnlessAnimated);
        rebuild();
    }

    /** {@inheritDoc} */
    @Override
    protected void disposeSkin() {
        stop();
        clear();
        getChildren().remove(content);
    }

    // ==================== Number ====================

    private void onValueChanged() {
        RXNumberFlow flow = getSkinnable();
        if (flow.getText().equals(shownText)) {
            // As when a value is polled: an animation goes on to its end, and none starts.
            shownValue = flow.getValue();
        } else {
            update();
        }
    }

    private void update() {
        show(isAnimated());
    }

    private void updateFont() {
        if (!Objects.equals(getSkinnable().getFont(), measuredFont)) {
            rebuild();
        }
    }

    // The sizes of all glyphs change with the font, and their order with the orientation.
    private void rebuild() {
        clear();
        measuredFont = getSkinnable().getFont();
        metrics = new NumberMetrics(measuredFont);
        window.setHeight(metrics.lineHeight());
        show(false);
        getSkinnable().requestLayout();
    }

    private void clear() {
        for (NumberGlyph glyph : glyphs.values()) {
            release(glyph);
        }
        glyphs.clear();
        shownText = null;
    }

    private void show(boolean animate) {
        RXNumberFlow flow = getSkinnable();
        Number value = flow.getValue();
        int direction = DigitRoll.direction(shownValue, value, flow.getWrapAt());
        shownValue = value;
        shownText = flow.getText();
        List<NumberPart> parts = FormattedNumber.of(value, flow.getNumberFormat())
                .partsOnScreen(flow.getEffectiveNodeOrientation() == NodeOrientation.RIGHT_TO_LEFT);

        double[] starts = new double[parts.size()];
        double[] widths = new double[parts.size()];
        double width = 0.0;
        double origin = 0.0;
        double firstDigit = Double.NaN;
        double lastDigit = Double.NaN;
        for (int i = 0; i < starts.length; i++) {
            NumberPart part = parts.get(i);
            starts[i] = width;
            widths[i] = metrics.widthOf(part);
            if (part.isDigit()) {
                zero = part.zero();
                firstDigit = Double.isNaN(firstDigit) ? width : firstDigit;
                lastDigit = width + widths[i];
                if (part.key().place() == 0) {
                    origin = lastDigit;
                }
            }
            width += widths[i];
        }

        double left = -origin;
        double right = width - origin;
        Set<NumberPart.Key> gone = new HashSet<>(glyphs.keySet());
        for (int i = 0; i < starts.length; i++) {
            NumberPart part = parts.get(i);
            double offset = starts[i] - origin;
            gone.remove(part.key());
            NumberGlyph glyph = glyphs.get(part.key());
            if (glyph == null) {
                glyph = createGlyph(part);
                glyphs.put(part.key(), glyph);
                glyph.enterAt(part.isDigit() ? offset
                        : within(offset, widths[i], textStart.position(), textEnd.position()));
            }
            glyph.measure(widths[i], metrics.lineHeight());
            glyph.moveTo(offset);
            if (part.isDigit()) {
                glyph.rollTo(part.digit(), part.zero(), direction,
                        DigitRoll.length(part.key().place(), flow.getWrapAt()));
            }
        }
        for (NumberPart.Key key : gone) {
            NumberGlyph glyph = glyphs.get(key);
            if (glyph.isDigit()) {
                glyph.leaveTo(glyph.target());
                glyph.rollTo(0, zero, direction, DigitRoll.length(key.place(), flow.getWrapAt()));
            } else {
                glyph.leaveTo(within(glyph.target(), glyph.width(), left, right));
            }
        }

        textStart.moveTo(left);
        textEnd.moveTo(right);
        digitsStart.moveTo(Double.isNaN(firstDigit) ? 0.0 : firstDigit - origin);
        digitsEnd.moveTo(Double.isNaN(lastDigit) ? 0.0 : lastDigit - origin);
        if (animate) {
            start();
            place();
        } else {
            finish();
        }
    }

    // Symbols come and go at the edges of the number, not beyond them, where the neighbors
    // of the control are.
    private static double within(double offset, double width, double start, double end) {
        return Math.max(start, Math.min(offset, end - width));
    }

    private NumberGlyph createGlyph(NumberPart part) {
        Text front = createText();
        NumberGlyph glyph = new NumberGlyph(part, front, part.isDigit() ? createText() : null);
        (part.isDigit() ? digits : symbols).getChildren().add(glyph);
        return glyph;
    }

    private Text createText() {
        RXNumberFlow flow = getSkinnable();
        Text text = NumberGlyph.createText();
        text.setFont(flow.getFont() == null ? Font.getDefault() : flow.getFont());
        text.fillProperty().bind(flow.textFillProperty());
        return text;
    }

    private void release(NumberGlyph glyph) {
        glyph.getChildren().forEach(text -> ((Text) text).fillProperty().unbind());
        (glyph.isDigit() ? digits : symbols).getChildren().remove(glyph);
    }

    // ==================== Animation ====================

    private boolean isAnimated() {
        RXNumberFlow flow = getSkinnable();
        return flow.isAnimated() && treeShowing.get() && durationMillis() > 0.0;
    }

    private double durationMillis() {
        Duration duration = getSkinnable().getAnimationDuration();
        return duration == null || duration.isIndefinite() || duration.isUnknown() ? 0.0 : duration.toMillis();
    }

    private void start() {
        elapsed = 0.0;
        if (!running) {
            running = true;
            lastFrame = -1L;
            digits.setClip(window);
            timer.start();
        }
    }

    private void stop() {
        running = false;
        timer.stop();
        digits.setClip(null);
    }

    private void finishUnlessAnimated() {
        if (running && !isAnimated()) {
            finish();
        }
    }

    private void onFrame(long now) {
        // A timer stopped by the callback of another animation is still called once more
        // in the same frame.
        if (!running) {
            return;
        }
        double duration = durationMillis();
        if (duration <= 0.0) {
            finish();
            return;
        }
        double time = lastFrame < 0L ? 0.0 : (now - lastFrame) / NANOS_PER_MILLI / duration;
        lastFrame = now;
        elapsed += time;
        if (elapsed >= 1.0) {
            finish();
            return;
        }
        for (Spring edge : edges()) {
            edge.advance(time, Spring.SETTLE_STIFFNESS);
        }
        for (Iterator<NumberGlyph> iterator = glyphs.values().iterator(); iterator.hasNext(); ) {
            NumberGlyph glyph = iterator.next();
            glyph.advance(time);
            // Not only at the end, which a number that changes all the time never reaches.
            if (glyph.isGone()) {
                release(glyph);
                iterator.remove();
            }
        }
        place();
    }

    private void finish() {
        stop();
        for (Spring edge : edges()) {
            edge.snapTo(edge.target());
        }
        for (Iterator<NumberGlyph> iterator = glyphs.values().iterator(); iterator.hasNext(); ) {
            NumberGlyph glyph = iterator.next();
            if (glyph.isLeaving()) {
                release(glyph);
                iterator.remove();
            } else {
                glyph.finish();
            }
        }
        place();
    }

    private Spring[] edges() {
        return new Spring[]{textStart, textEnd, digitsStart, digitsEnd};
    }

    private void place() {
        double origin = -textStart.position();
        for (NumberGlyph glyph : glyphs.values()) {
            glyph.show(origin);
        }
        window.setX(origin + digitsStart.position());
        window.setWidth(Math.max(0.0, digitsEnd.position() - digitsStart.position()));
        double width = Math.max(0.0, textEnd.position() - textStart.position());
        if (width != contentWidth) {
            contentWidth = width;
            getSkinnable().requestLayout();
        }
    }

    // ==================== Layout ====================

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren(double x, double y, double w, double h) {
        updateFont();
        Pos alignment = getSkinnable().getAlignment();
        double left = switch (alignment == null ? HPos.LEFT : alignment.getHpos()) {
            case LEFT -> x;
            case CENTER -> x + (w - contentWidth) / 2.0;
            case RIGHT -> x + w - contentWidth;
        };
        content.resizeRelocate(left, contentY(y, h), contentWidth, metrics.lineHeight());
    }

    private double contentY(double y, double h) {
        Pos alignment = getSkinnable().getAlignment();
        double space = h - metrics.lineHeight();
        double top = switch (alignment == null ? VPos.CENTER : alignment.getVpos()) {
            case TOP -> 0.0;
            case CENTER, BASELINE -> space / 2.0;
            case BOTTOM -> space;
        };
        return snapPositionY(y + top);
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        updateFont();
        return leftInset + contentWidth + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset,
                                       double bottomInset, double leftInset) {
        updateFont();
        return topInset + metrics.lineHeight() + bottomInset;
    }

    // Part of a number reads as another number, so parents may not squeeze the control.

    /** {@inheritDoc} */
    @Override
    protected double computeMinWidth(double height, double topInset, double rightInset,
                                     double bottomInset, double leftInset) {
        return computePrefWidth(height, topInset, rightInset, bottomInset, leftInset);
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinHeight(double width, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return computePrefHeight(width, topInset, rightInset, bottomInset, leftInset);
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMaxWidth(double height, double topInset, double rightInset,
                                     double bottomInset, double leftInset) {
        return getSkinnable().prefWidth(height);
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMaxHeight(double width, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return getSkinnable().prefHeight(width);
    }

    /** {@inheritDoc} */
    @Override
    protected double computeBaselineOffset(double topInset, double rightInset,
                                           double bottomInset, double leftInset) {
        updateFont();
        // Parents ask before they set the height for the first time.
        double height = getSkinnable().getHeight();
        double h = height > 0.0 ? height - topInset - bottomInset : metrics.lineHeight();
        return contentY(topInset, h) + metrics.baseline();
    }
}
