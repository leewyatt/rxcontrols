package io.github.leewyatt.rxcontrols.chart;

import io.github.leewyatt.rxcontrols.event.RXChartActionEvent;
import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.internal.chart.ChartContext;
import io.github.leewyatt.rxcontrols.internal.chart.ChartLegend;
import io.github.leewyatt.rxcontrols.internal.chart.ChartPlot;
import io.github.leewyatt.rxcontrols.internal.chart.ChartTexts;
import io.github.leewyatt.rxcontrols.internal.chart.ChartTooltip;
import io.github.leewyatt.rxcontrols.internal.chart.PropertyMetaData;
import io.github.leewyatt.rxcontrols.internal.chart.TooltipRow;
import io.github.leewyatt.rxcontrols.utils.RXTreeShowingProperty;
import javafx.beans.InvalidationListener;
import javafx.beans.Observable;
import javafx.beans.WeakInvalidationListener;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ObjectPropertyBase;
import javafx.beans.property.Property;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.CssMetaData;
import javafx.css.SimpleStyleableBooleanProperty;
import javafx.css.SimpleStyleableObjectProperty;
import javafx.css.StyleConverter;
import javafx.css.Styleable;
import javafx.event.EventHandler;
import javafx.geometry.Point2D;
import javafx.geometry.Side;
import javafx.scene.chart.Chart;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.stream.IntStream;

/**
 * Base of the RXControls charts. It is a JavaFX {@link Chart}, so {@code title},
 * {@code titleSide}, {@code legendSide}, {@code legendVisible} and {@code animated} work as
 * in the charts of JavaFX, and adds what these charts have in common: the data, a tooltip, a
 * legend that switches elements on and off, and one transition for everything that changes.
 *
 * <p>Changes of the data are drawn with the next layout. However many values change until
 * then, the chart moves once from what it shows to the new state; a change during a
 * transition goes on from there. The first time the chart shows in a window it plays an
 * entrance. A chart that is hidden goes straight to the new state.</p>
 *
 * <p>The colors come from the looked-up colors {@code -rx-chart-color-1} to
 * {@code -rx-chart-color-8} and {@code -rx-chart-track-color}, which a stylesheet can set on
 * {@code .rx-chart}. More than eight elements use them again from the first. Values that go up
 * or down have {@code -rx-chart-increase-color} and {@code -rx-chart-decrease-color}.</p>
 *
 * @param <T> the type of the data elements
 */
public abstract class RXChart<T extends RXChartElement> extends Chart {

    private static final String DEFAULT_STYLE_CLASS = "rx-chart";
    private static final Duration DEFAULT_ANIMATION_DURATION = Duration.millis(700.0);
    private static final int COLOR_COUNT = 8;
    private static final int TRACK = COLOR_COUNT;
    private static final int INCREASE = TRACK + 1;
    private static final int DECREASE = INCREASE + 1;
    private static final Color FALLBACK_COLOR = Color.web("#346cdf");
    private static final Color FALLBACK_TRACK = Color.web("#e9edf5");
    private static final Color FALLBACK_INCREASE = Color.web("#0bab98");
    private static final Color FALLBACK_DECREASE = Color.web("#f47b40");

    private ChartPlot plot;
    private boolean stale = true;
    private final ChartTooltip tooltip = new ChartTooltip();
    private final ChartLegend legend = new ChartLegend(key -> plot.emphasize(key));
    // Weak on the side of the data, which may outlive the chart. An invalidation listener is
    // enough: what the last layout did not read does not show.
    private final InvalidationListener dataListener = observable -> refresh();
    private final InvalidationListener weakDataListener = new WeakInvalidationListener(dataListener);
    private final List<Observable> watched = new ArrayList<>();

    RXChart() {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        legendSideProperty().addListener(observable -> updateLegendSide());
        RXTreeShowingProperty.of(this).addListener(observable -> showingChanged());
    }

    /**
     * Installs the drawing area, once, at the end of the constructor.
     */
    final void setPlot(ChartPlot plot) {
        this.plot = plot;
        getChartChildren().addAll(plot, tooltip);
        setLegend(legend);
        updateLegendSide();
    }

    /** {@inheritDoc} */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }

    /**
     * Plays the entrance again, for example when the page with the chart comes back. While the
     * chart is not showing, it waits until the chart does. It does nothing while the chart is
     * not {@link #animatedProperty() animated}.
     *
     * <p>Tooltips and clicks do not wait for the end of the entrance. In a chart that is
     * uncovered bit by bit, they already work where it is still covered.</p>
     */
    public final void playEntrance() {
        plot.playEntrance();
    }

    // ==================== Data flow ====================

    /**
     * Reads the data and the settings again with the next layout.
     */
    final void refresh() {
        stale = true;
        requestLayout();
        requestChartLayout();
    }

    private void showingChanged() {
        if (RXTreeShowingProperty.of(this).get()) {
            refresh();
        }
    }

    /**
     * Returns the elements the chart draws besides those of the data. It is called once before
     * each reading of the data.
     */
    List<? extends RXChartElement> furtherElements() {
        return List.of();
    }

    private void watchElements() {
        watched.forEach(observable -> observable.removeListener(weakDataListener));
        watched.clear();
        if (getData() != null) {
            watched.add(getData());
            getData().forEach(element -> watched.addAll(element.observables()));
        }
        furtherElements().forEach(element -> watched.addAll(element.observables()));
        watched.forEach(observable -> observable.addListener(weakDataListener));
    }

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren() {
        if (stale) {
            stale = false;
            watchElements();
            plot.sync();
            legend.setEntries(plot.legendEntries());
        }
        super.layoutChildren();
    }

    /** {@inheritDoc} */
    @Override
    protected void layoutChartChildren(double top, double left, double width, double height) {
        plot.resizeRelocate(left, top, width, height);
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height) {
        return 400.0;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width) {
        return 300.0;
    }

    private void updateLegendSide() {
        legend.setVertical(getLegendSide() == Side.LEFT || getLegendSide() == Side.RIGHT);
    }

    // ==================== Data ====================

    private final ObjectProperty<ObservableList<T>> data =
            new SimpleObjectProperty<>(this, "data", FXCollections.observableArrayList()) {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * The data. Changes of the list and of its elements show with the next layout.
     * {@code null} is shown like an empty list.
     *
     * @return the data property
     */
    public final ObjectProperty<ObservableList<T>> dataProperty() {
        return data;
    }

    /**
     * Returns the data.
     *
     * @return the data, or {@code null}
     */
    public final ObservableList<T> getData() {
        return data.get();
    }

    /**
     * Sets the data.
     *
     * @param value the data, or {@code null}
     */
    public final void setData(ObservableList<T> value) {
        data.set(value);
    }

    // ==================== Animation duration ====================

    private final ObjectProperty<Duration> animationDuration = new SimpleStyleableObjectProperty<>(
            StyleableProperties.ANIMATION_DURATION, this, "animationDuration", DEFAULT_ANIMATION_DURATION);

    /**
     * The length of the entrance and of every other transition, while the chart is
     * {@link #animatedProperty() animated}. The initial value is 700 ms; {@code null}, zero and
     * a negative value turn the transitions off.
     *
     * @return the animation-duration property
     */
    public final ObjectProperty<Duration> animationDurationProperty() {
        return animationDuration;
    }

    /**
     * Returns the length of the transitions.
     *
     * @return the length of the transitions, or {@code null}
     */
    public final Duration getAnimationDuration() {
        return animationDuration.get();
    }

    /**
     * Sets the length of the transitions.
     *
     * @param value the length of the transitions, or {@code null}
     */
    public final void setAnimationDuration(Duration value) {
        animationDuration.set(value);
    }

    // ==================== Tooltip visible ====================

    private final BooleanProperty tooltipVisible = new SimpleStyleableBooleanProperty(
            StyleableProperties.TOOLTIP_VISIBLE, this, "tooltipVisible", true) {
        @Override
        protected void invalidated() {
            if (!get()) {
                tooltip.hide(false);
            }
        }
    };

    /**
     * Whether a tooltip with the values shows at the pointer. The initial value is
     * {@code true}.
     *
     * @return the tooltip-visible property
     */
    public final BooleanProperty tooltipVisibleProperty() {
        return tooltipVisible;
    }

    /**
     * Returns whether a tooltip shows at the pointer.
     *
     * @return {@code true} if a tooltip shows at the pointer
     */
    public final boolean isTooltipVisible() {
        return tooltipVisible.get();
    }

    /**
     * Sets whether a tooltip shows at the pointer.
     *
     * @param value whether a tooltip shows at the pointer
     */
    public final void setTooltipVisible(boolean value) {
        tooltipVisible.set(value);
    }

    // ==================== Legend toggle enabled ====================

    private final BooleanProperty legendToggleEnabled = new SimpleBooleanProperty(this, "legendToggleEnabled", true) {
        @Override
        protected void invalidated() {
            legend.setToggleEnabled(get());
        }
    };

    /**
     * Whether a click on a legend entry switches its element on and off, see
     * {@link RXChartElement#visibleProperty()}. The initial value is {@code true}. It has no
     * effect in {@link RXHeatmapChart} and {@link RXBulletChart}, whose legends do not list the
     * elements.
     *
     * @return the legend-toggle-enabled property
     */
    public final BooleanProperty legendToggleEnabledProperty() {
        return legendToggleEnabled;
    }

    /**
     * Returns whether a click on a legend entry switches its element on and off.
     *
     * @return {@code true} if a click on a legend entry switches its element on and off
     */
    public final boolean isLegendToggleEnabled() {
        return legendToggleEnabled.get();
    }

    /**
     * Sets whether a click on a legend entry switches its element on and off.
     *
     * @param value whether a click on a legend entry switches its element on and off
     */
    public final void setLegendToggleEnabled(boolean value) {
        legendToggleEnabled.set(value);
    }

    // ==================== Value text factory ====================

    private final ObjectProperty<Function<Number, String>> valueTextFactory =
            new SimpleObjectProperty<>(this, "valueTextFactory") {
        @Override
        protected void invalidated() {
            refresh();
        }
    };

    /**
     * Gives the text of a value in the tooltip, in labels and in the middle of a ring; it must
     * not return {@code null}. The ticks of an {@link RXCartesianChart} have their own
     * {@link RXValueAxis#tickLabelFormatterProperty() format}. With {@code null}, the default,
     * it is the number in the format of the default locale with up to two decimals, or more for
     * a number close to zero.
     *
     * @return the value-text-factory property
     */
    public final ObjectProperty<Function<Number, String>> valueTextFactoryProperty() {
        return valueTextFactory;
    }

    /**
     * Returns what gives the text of a value.
     *
     * @return what gives the text of a value, or {@code null}
     */
    public final Function<Number, String> getValueTextFactory() {
        return valueTextFactory.get();
    }

    /**
     * Sets what gives the text of a value.
     *
     * @param value what gives the text of a value, or {@code null}
     */
    public final void setValueTextFactory(Function<Number, String> value) {
        valueTextFactory.set(value);
    }

    // ==================== On action ====================

    private final ObjectProperty<EventHandler<RXChartActionEvent>> onAction = new ObjectPropertyBase<>() {
        @Override
        protected void invalidated() {
            setEventHandler(RXChartActionEvent.ACTION, get());
        }

        @Override
        public Object getBean() {
            return RXChart.this;
        }

        @Override
        public String getName() {
            return "onAction";
        }
    };

    /**
     * Called when a data element is clicked.
     *
     * @return the on-action property
     */
    public final ObjectProperty<EventHandler<RXChartActionEvent>> onActionProperty() {
        return onAction;
    }

    /**
     * Returns what is called when a data element is clicked.
     *
     * @return what is called when a data element is clicked, or {@code null}
     */
    public final EventHandler<RXChartActionEvent> getOnAction() {
        return onAction.get();
    }

    /**
     * Sets what is called when a data element is clicked.
     *
     * @param value what is called when a data element is clicked, or {@code null}
     */
    public final void setOnAction(EventHandler<RXChartActionEvent> value) {
        onAction.set(value);
    }

    // ==================== Colors ====================

    // The theme colors and, behind them, the colors with a role. A plot needs them as values:
    // CSS cannot make a looked-up color translucent, and gradients and washes are.
    private final List<ObjectProperty<Paint>> colors = StyleableProperties.COLORS.stream()
            .map(this::createColor)
            .toList();

    private ObjectProperty<Paint> createColor(CssMetaData<RXChart<?>, Paint> metaData) {
        return new SimpleStyleableObjectProperty<>(metaData) {
            @Override
            protected void invalidated() {
                refresh();
            }
        };
    }

    private Color themeColor(int position) {
        return colors.get(position).get() instanceof Color color ? color : StyleableProperties.fallback(position);
    }

    // ==================== Context ====================

    /**
     * Returns what the chart offers its plot.
     */
    final ChartContext context() {
        return new Context();
    }

    private final class Context implements ChartContext {

        @Override
        public Color color(int slot, Color own) {
            return own != null ? own : themeColor(slot % COLOR_COUNT);
        }

        @Override
        public Color trackColor() {
            return themeColor(TRACK);
        }

        @Override
        public Color increaseColor() {
            return themeColor(INCREASE);
        }

        @Override
        public Color decreaseColor() {
            return themeColor(DECREASE);
        }

        @Override
        public String valueText(double value) {
            Function<Number, String> factory = getValueTextFactory();
            return factory == null ? ChartTexts.number(value) : factory.apply(value);
        }

        @Override
        public boolean isShowing() {
            return RXTreeShowingProperty.of(RXChart.this).get();
        }

        @Override
        public boolean canAnimate() {
            Duration duration = getAnimationDuration();
            return shouldAnimate() && duration != null && duration.greaterThan(Duration.ZERO)
                    && !duration.isIndefinite();
        }

        @Override
        public Duration animationDuration() {
            return getAnimationDuration();
        }

        @Override
        public void showTooltip(String title, List<TooltipRow> rows, double x, double y) {
            if (isTooltipVisible() && tooltip.getParent() instanceof Region area) {
                Point2D point = plot.localToParent(x, y);
                tooltip.show(title, rows, point.getX(), point.getY(), area.getWidth(), area.getHeight(), canAnimate());
            }
        }

        @Override
        public void hideTooltip() {
            tooltip.hide(canAnimate());
        }

        @Override
        public void fireAction(RXChartElement element, int index) {
            fireEvent(new RXChartActionEvent(RXChart.this, element, index));
        }
    }

    // ==================== CSS ====================

    private static final class StyleableProperties {

        private static final CssMetaData<RXChart<?>, Duration> ANIMATION_DURATION = new PropertyMetaData<>(
                "-rx-animation-duration", StyleConverter.getDurationConverter(), DEFAULT_ANIMATION_DURATION,
                RXChart::animationDurationProperty);

        private static final CssMetaData<RXChart<?>, Boolean> TOOLTIP_VISIBLE = new PropertyMetaData<>(
                "-rx-tooltip-visible", StyleConverter.getBooleanConverter(), true,
                RXChart::tooltipVisibleProperty);

        private static final List<CssMetaData<RXChart<?>, Paint>> COLORS = IntStream.rangeClosed(0, DECREASE)
                .mapToObj(StyleableProperties::color)
                .toList();

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES = createStyleables();

        private static CssMetaData<RXChart<?>, Paint> color(int position) {
            Function<RXChart<?>, Property<Paint>> property = chart -> chart.colors.get(position);
            String name = switch (position) {
                case TRACK -> "-rx-chart-track-color";
                case INCREASE -> "-rx-chart-increase-color";
                case DECREASE -> "-rx-chart-decrease-color";
                default -> "-rx-chart-color-" + (position + 1);
            };
            return new PropertyMetaData<>(name, StyleConverter.getPaintConverter(), fallback(position), property);
        }

        private static Color fallback(int position) {
            return switch (position) {
                case TRACK -> FALLBACK_TRACK;
                case INCREASE -> FALLBACK_INCREASE;
                case DECREASE -> FALLBACK_DECREASE;
                default -> FALLBACK_COLOR;
            };
        }

        private static List<CssMetaData<? extends Styleable, ?>> createStyleables() {
            List<CssMetaData<? extends Styleable, ?>> styleables = new ArrayList<>(Chart.getClassCssMetaData());
            styleables.add(ANIMATION_DURATION);
            styleables.add(TOOLTIP_VISIBLE);
            styleables.addAll(COLORS);
            return List.copyOf(styleables);
        }
    }

    /**
     * Returns the CSS metadata of this class, including that of its superclass.
     *
     * @return the metadata
     */
    public static List<CssMetaData<? extends Styleable, ?>> getClassCssMetaData() {
        return StyleableProperties.STYLEABLES;
    }

    /** {@inheritDoc} */
    @Override
    public List<CssMetaData<? extends Styleable, ?>> getCssMetaData() {
        return getClassCssMetaData();
    }
}
