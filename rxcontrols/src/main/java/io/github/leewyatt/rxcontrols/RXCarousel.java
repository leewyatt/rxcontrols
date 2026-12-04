package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.animation.page.AnimSlide;
import io.github.leewyatt.rxcontrols.animation.page.PageAnimation;
import io.github.leewyatt.rxcontrols.animation.page.TransitionDirection;
import io.github.leewyatt.rxcontrols.carousel.CarouselNavigator;
import io.github.leewyatt.rxcontrols.carousel.DefaultNavigator;
import io.github.leewyatt.rxcontrols.carousel.RXPageLifecycleEvent;
import io.github.leewyatt.rxcontrols.internal.CarouselAccess;
import io.github.leewyatt.rxcontrols.internal.CarouselSignals;
import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.skins.RXCarouselSkin;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ObjectPropertyBase;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyDoubleProperty;
import javafx.beans.property.ReadOnlyDoubleWrapper;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.WeakListChangeListener;
import javafx.css.PseudoClass;
import javafx.event.EventHandler;
import javafx.scene.Node;
import javafx.scene.control.Control;
import javafx.scene.control.Skin;
import javafx.util.Callback;
import javafx.util.Duration;

import java.util.Arrays;
import java.util.List;

/**
 * A carousel control that displays pages one at a time with animated transitions.
 *
 * <p>There are two ways to provide pages:</p>
 * <ul>
 *   <li><b>Simple:</b> {@link #setPages(Node...)} — pass page nodes directly.
 *       This is a convenience method that internally sets up the
 *       {@link #pageFactoryProperty() pageFactory} and {@link #pageCountProperty() pageCount}
 *       automatically.</li>
 *   <li><b>Lazy:</b> Set {@link #pageFactoryProperty() pageFactory} and
 *       {@link #pageCountProperty() pageCount} separately. The factory creates page
 *       nodes on demand, which is useful for large page counts.</li>
 * </ul>
 *
 * <p>The transition effect is controlled by the {@link #animationProperty() animation}
 * property, which accepts any {@link PageAnimation} implementation. The skin
 * shows each page node inside a page node of its own (style class
 * {@code page}, reached from a stylesheet as
 * {@code .rx-carousel > .pages > .page}); animations move, fade and
 * hide that wrapper, so a page keeps its own opacity, transforms, effect and
 * visibility.</p>
 *
 * <p>Pages report their lifecycle with {@link RXPageLifecycleEvent}s, which
 * the carousel fires at the same points of every page change whatever the
 * animation, and which stop at the carousel. A page change requested while
 * one is in progress, including from an event handler, is carried out once
 * the current step has finished; a change made while a transition plays
 * jumps it to its end first.</p>
 *
 * <p>While the carousel itself has keyboard focus, the Left and Right arrow keys
 * show the previous and next page; with a right-to-left orientation they are
 * swapped, like the arrows. Arrow keys pressed while a node inside a page
 * has focus are left to that node and to focus traversal. When the page
 * being left holds the focus, the focus moves to the first focusable node of
 * the page that shows, or to the carousel. As with {@code Pagination}, mouse
 * events on the pages do not reach the carousel's parent.</p>
 *
 * <p>The carousel prefers 600 × 400 pixels plus its insets, whatever its
 * pages; its minimum size is its insets and its maximum size is unbounded.
 * Set a preferred size, or let the parent size it.</p>
 *
 * <pre>{@code
 * // Simple: fixed pages
 * RXCarousel carousel = new RXCarousel();
 * carousel.setPages(page1, page2, page3);
 * carousel.setAnimation(new AnimSlide());
 *
 * // Lazy: factory + count
 * carousel.setPageCount(100);
 * carousel.setPageFactory(index -> createPage(index));
 * }</pre>
 */
public class RXCarousel extends Control {

    private static final PseudoClass FIRST_PAGE = PseudoClass.getPseudoClass("first-page");
    private static final PseudoClass LAST_PAGE = PseudoClass.getPseudoClass("last-page");
    private static final PseudoClass EMPTY = PseudoClass.getPseudoClass("empty");

    private static final String DEFAULT_STYLE_CLASS = "rx-carousel";

    /**
     * Default interval between automatic page advances, also the fallback for
     * a {@code null} or unknown interval.
     */
    public static final Duration DEFAULT_AUTO_PLAY_INTERVAL = Duration.seconds(3);

    /**
     * Default display mode of the navigation arrows, also the {@code null} fallback.
     */
    public static final DisplayMode DEFAULT_ARROW_DISPLAY_MODE = DisplayMode.AUTO;

    /**
     * Default display mode of the navigator, also the {@code null} fallback.
     */
    public static final DisplayMode DEFAULT_NAVIGATOR_DISPLAY_MODE = DisplayMode.ALWAYS;

    static {
        CarouselAccess.install(new CarouselAccess.Bridge() {
            @Override
            public void setAutoPlayProgress(RXCarousel carousel, double progress) {
                carousel.setAutoPlayProgress(progress);
            }

            @Override
            public void setTransitioning(RXCarousel carousel, boolean transitioning) {
                carousel.setTransitioning(transitioning);
            }

            @Override
            public boolean isAnimateTransition(RXCarousel carousel) {
                return carousel.animateTransition;
            }

            @Override
            public TransitionDirection directionHintOf(RXCarousel carousel) {
                return carousel.directionHint;
            }
        });
    }

    /**
     * Creates a new carousel with default settings.
     */
    public RXCarousel() {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        setFocusTraversable(true);
        updatePseudoClassStates();

        selectedIndex.addListener((obs, oldVal, newVal) -> updatePseudoClassStates());
        pageCount.addListener((obs, oldVal, newVal) -> updatePseudoClassStates());
        pageFactory.addListener((obs, oldVal, newVal) -> updatePseudoClassStates());

        // A carousel's page events end at the carousel: the handlers of a
        // parent, or of an enclosing carousel, never see a nested carousel's
        // pages. Its own handlers still get them, as do filters above it.
        addEventHandler(RXPageLifecycleEvent.ANY, event -> {
            if (event.getTarget() == this) {
                event.consume();
            }
        });
    }

    private void updatePseudoClassStates() {
        int idx = getSelectedIndex();
        int count = getPageCount();
        boolean empty = count <= 0 || getPageFactory() == null;
        pseudoClassStateChanged(EMPTY, empty);
        pseudoClassStateChanged(FIRST_PAGE, !empty && idx == 0);
        pseudoClassStateChanged(LAST_PAGE, !empty && idx == count - 1);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXCarouselSkin(this);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }

    // ==================== Nested Types ====================

    /**
     * Defines how an optional carousel overlay element is displayed.
     */
    public enum DisplayMode {

        /**
         * Always show the element.
         */
        ALWAYS,

        /**
         * Always hide the element.
         */
        NEVER,

        /**
         * Show the element while the carousel is hovered, and hide it otherwise.
         */
        AUTO;
    }

    // ==================== Page Management ====================

    private final IntegerProperty pageCount = new SimpleIntegerProperty(this, "pageCount", 0) {
        @Override
        protected void invalidated() {
            int count = get();
            if (count < 0) {
                if (!isBound()) {
                    set(0);
                }
                throw new IllegalArgumentException("pageCount cannot be negative");
            }
            // The selected page stays within the pages, with or without a skin.
            if (getSelectedIndex() >= count) {
                setSelectedIndex(Math.max(0, count - 1));
            }
        }
    };

    /**
     * The total number of pages in the carousel. When the count drops to or
     * below the selected index, the selected index moves to the last page.
     *
     * @return the page count property
     */
    public final IntegerProperty pageCountProperty() {
        return pageCount;
    }

    /**
     * Returns the total number of pages in the carousel.
     *
     * @return the page count
     */
    public final int getPageCount() {
        return pageCount.get();
    }

    /**
     * Sets the total number of pages in the carousel.
     *
     * @param value the page count
     * @throws IllegalArgumentException if {@code value} is negative
     */
    public final void setPageCount(int value) {
        pageCount.set(value);
    }

    private final ObjectProperty<Callback<Integer, Node>> pageFactory =
            new SimpleObjectProperty<>(this, "pageFactory") {
                @Override
                protected void invalidated() {
                    // A page list drives the pages only through its own
                    // factory: once another is set, let go of the list.
                    if (observablePages != null && get() != observablePagesFactory) {
                        clearPagesListener();
                    }
                }
            };

    /**
     * A factory that creates page nodes on demand. The factory receives a page
     * index and returns the corresponding node.
     *
     * @return the page factory property
     */
    public final ObjectProperty<Callback<Integer, Node>> pageFactoryProperty() {
        return pageFactory;
    }

    /**
     * Returns the page factory.
     *
     * @return the page factory
     */
    public final Callback<Integer, Node> getPageFactory() {
        return pageFactory.get();
    }

    /**
     * Sets the page factory.
     *
     * @param factory the page factory
     */
    public final void setPageFactory(Callback<Integer, Node> factory) {
        pageFactory.set(factory);
    }

    private final ReadOnlyIntegerWrapper selectedIndex =
            new ReadOnlyIntegerWrapper(this, "selectedIndex", 0);

    /**
     * The index of the currently displayed page (read-only).
     *
     * @return the selected index property
     */
    public final ReadOnlyIntegerProperty selectedIndexProperty() {
        return selectedIndex.getReadOnlyProperty();
    }

    /**
     * Returns the index of the currently displayed page.
     *
     * @return the selected index
     */
    public final int getSelectedIndex() {
        return selectedIndex.get();
    }

    private void setSelectedIndex(int index) {
        selectedIndex.set(index);
    }

    // ==================== Animation Configuration ====================

    private final ObjectProperty<PageAnimation> animation =
            new SimpleObjectProperty<>(this, "animation", new AnimSlide());

    /**
     * The animation used for page transitions.
     * A {@code PageAnimation} instance may be reused sequentially, but must
     * not drive concurrent transitions or be shared by multiple live hosts.
     *
     * @return the animation property
     */
    public final ObjectProperty<PageAnimation> animationProperty() {
        return animation;
    }

    /**
     * Returns the animation used for page transitions.
     *
     * @return the animation
     */
    public final PageAnimation getAnimation() {
        return animation.get();
    }

    /**
     * Sets the animation used for page transitions.
     *
     * @param animation the animation
     */
    public final void setAnimation(PageAnimation animation) {
        this.animation.set(animation);
    }

    private final ObjectProperty<Duration> animationDuration =
            new SimpleObjectProperty<>(this, "animationDuration", Duration.millis(500));

    /**
     * The duration of page transition animations.
     *
     * @return the animation duration property
     */
    public final ObjectProperty<Duration> animationDurationProperty() {
        return animationDuration;
    }

    /**
     * Returns the duration of page transition animations.
     *
     * @return the animation duration
     */
    public final Duration getAnimationDuration() {
        return animationDuration.get();
    }

    /**
     * Sets the duration of page transition animations.
     *
     * @param duration the animation duration
     */
    public final void setAnimationDuration(Duration duration) {
        animationDuration.set(duration);
    }

    // ==================== Auto Play ====================

    private final BooleanProperty autoPlay =
            new SimpleBooleanProperty(this, "autoPlay", false);

    /**
     * Whether the carousel automatically advances to the next page.
     *
     * @return the auto play property
     */
    public final BooleanProperty autoPlayProperty() {
        return autoPlay;
    }

    /**
     * Returns whether the carousel automatically advances to the next page.
     *
     * @return true if auto play is enabled
     */
    public final boolean isAutoPlay() {
        return autoPlay.get();
    }

    /**
     * Sets whether the carousel automatically advances to the next page.
     *
     * @param value true to enable auto play
     */
    public final void setAutoPlay(boolean value) {
        autoPlay.set(value);
    }

    private final ObjectProperty<Duration> autoPlayInterval =
            new SimpleObjectProperty<>(this, "autoPlayInterval", DEFAULT_AUTO_PLAY_INTERVAL);

    /**
     * The interval between automatic page advances. Initial value is
     * {@link #DEFAULT_AUTO_PLAY_INTERVAL}; {@code null} and
     * {@link Duration#UNKNOWN} are treated as that default. Shorter intervals,
     * including zero and negative ones, count down 100ms to prevent UI thread
     * starvation. {@link Duration#INDEFINITE} never advances the page.
     *
     * @return the auto play interval property
     */
    public final ObjectProperty<Duration> autoPlayIntervalProperty() {
        return autoPlayInterval;
    }

    /**
     * Returns the interval between automatic page advances.
     *
     * @return the auto play interval
     */
    public final Duration getAutoPlayInterval() {
        return autoPlayInterval.get();
    }

    /**
     * Sets the interval between automatic page advances.
     *
     * @param interval the auto play interval
     */
    public final void setAutoPlayInterval(Duration interval) {
        autoPlayInterval.set(interval);
    }

    private final BooleanProperty pauseOnHover =
            new SimpleBooleanProperty(this, "pauseOnHover", true);

    /**
     * Whether auto play pauses when the mouse hovers over the carousel.
     *
     * @return the hover pause property
     */
    public final BooleanProperty pauseOnHoverProperty() {
        return pauseOnHover;
    }

    /**
     * Returns whether auto play pauses when the mouse hovers over the carousel.
     *
     * @return true if hover pause is enabled
     */
    public final boolean isPauseOnHover() {
        return pauseOnHover.get();
    }

    /**
     * Sets whether auto play pauses when the mouse hovers over the carousel.
     *
     * @param value true to enable hover pause
     */
    public final void setPauseOnHover(boolean value) {
        pauseOnHover.set(value);
    }

    // ==================== Behavior ====================

    private final BooleanProperty wrapAround =
            new SimpleBooleanProperty(this, "wrapAround", true);

    /**
     * Whether the carousel wraps around from the last page to the first and vice versa.
     *
     * @return the wrap-around property
     */
    public final BooleanProperty wrapAroundProperty() {
        return wrapAround;
    }

    /**
     * Returns whether the carousel wraps around from the last page to the first
     * and vice versa.
     *
     * @return true if the carousel wraps around
     */
    public final boolean isWrapAround() {
        return wrapAround.get();
    }

    /**
     * Sets whether the carousel wraps around from the last page to the first
     * and vice versa.
     *
     * @param value true to wrap around
     */
    public final void setWrapAround(boolean value) {
        wrapAround.set(value);
    }

    // ==================== Navigation Arrows ====================

    private final ObjectProperty<DisplayMode> arrowDisplayMode =
            new SimpleObjectProperty<>(this, "arrowDisplayMode", DEFAULT_ARROW_DISPLAY_MODE);

    /**
     * Controls the visibility of the left/right navigation arrows. Initial value
     * is {@link #DEFAULT_ARROW_DISPLAY_MODE}; {@code null} is treated as that default.
     *
     * @return the arrow display mode property
     */
    public final ObjectProperty<DisplayMode> arrowDisplayModeProperty() {
        return arrowDisplayMode;
    }

    /**
     * Returns the display mode of the left/right navigation arrows.
     *
     * @return the arrow display mode
     */
    public final DisplayMode getArrowDisplayMode() {
        return arrowDisplayMode.get();
    }

    /**
     * Sets the display mode of the left/right navigation arrows.
     *
     * @param mode the arrow display mode
     */
    public final void setArrowDisplayMode(DisplayMode mode) {
        arrowDisplayMode.set(mode);
    }

    // ==================== Navigator (Pagination) ====================

    private final ObjectProperty<CarouselNavigator> navigator =
            new SimpleObjectProperty<>(this, "navigator", new DefaultNavigator());

    /**
     * The bottom navigator (pagination) component. Set to {@code null} to
     * remove the bottom navigation entirely.
     *
     * @return the navigator property
     */
    public final ObjectProperty<CarouselNavigator> navigatorProperty() {
        return navigator;
    }

    /**
     * Returns the bottom navigator (pagination) component.
     *
     * @return the navigator
     */
    public final CarouselNavigator getNavigator() {
        return navigator.get();
    }

    /**
     * Sets the bottom navigator (pagination) component. Set to {@code null}
     * to remove the bottom navigation entirely.
     *
     * @param navigator the navigator
     */
    public final void setNavigator(CarouselNavigator navigator) {
        this.navigator.set(navigator);
    }

    private final ObjectProperty<DisplayMode> navigatorDisplayMode =
            new SimpleObjectProperty<>(this, "navigatorDisplayMode", DEFAULT_NAVIGATOR_DISPLAY_MODE);

    /**
     * Controls the visibility of the bottom navigator. Initial value is
     * {@link #DEFAULT_NAVIGATOR_DISPLAY_MODE}; {@code null} is treated as that default.
     *
     * @return the navigator display mode property
     */
    public final ObjectProperty<DisplayMode> navigatorDisplayModeProperty() {
        return navigatorDisplayMode;
    }

    /**
     * Returns the display mode of the bottom navigator.
     *
     * @return the navigator display mode
     */
    public final DisplayMode getNavigatorDisplayMode() {
        return navigatorDisplayMode.get();
    }

    /**
     * Sets the display mode of the bottom navigator.
     *
     * @param mode the navigator display mode
     */
    public final void setNavigatorDisplayMode(DisplayMode mode) {
        navigatorDisplayMode.set(mode);
    }

    // ==================== Cache ====================

    private final IntegerProperty cacheDistance =
            new SimpleIntegerProperty(this, "cacheDistance", -1);

    /**
     * The number of pages to keep cached on each side of the current page,
     * applied once a page change has settled.
     * <ul>
     *   <li>{@code -1} (default): no eviction by distance</li>
     *   <li>{@code 0}: only keep the current page</li>
     *   <li>{@code N}: keep the pages at most N away from the current page,
     *       up to 2N+1 in total; with wrap-around the distance is counted the
     *       shorter way round, so every page stays once 2N+1 reaches the page
     *       count</li>
     * </ul>
     * Whatever the distance, {@link #clearPageCache()}, a new page factory and
     * changes to the page list still evict pages, and the side pages a
     * multi-page animation shows stay cached.
     *
     * @return the cache distance property
     */
    public final IntegerProperty cacheDistanceProperty() {
        return cacheDistance;
    }

    /**
     * Returns the number of pages to keep cached on each side of the current page.
     *
     * @return the cache distance
     */
    public final int getCacheDistance() {
        return cacheDistance.get();
    }

    /**
     * Sets the number of pages to keep cached on each side of the current page.
     *
     * @param distance the cache distance
     */
    public final void setCacheDistance(int distance) {
        cacheDistance.set(distance);
    }

    // ==================== Placeholder ====================

    private final ObjectProperty<Node> placeholder =
            new SimpleObjectProperty<>(this, "placeholder");

    /**
     * A node to display when the carousel has no pages: the page count is 0 or no
     * page factory is set.
     *
     * @return the placeholder property
     */
    public final ObjectProperty<Node> placeholderProperty() {
        return placeholder;
    }

    /**
     * Returns the placeholder node displayed when the carousel has no pages.
     *
     * @return the placeholder node
     */
    public final Node getPlaceholder() {
        return placeholder.get();
    }

    /**
     * Sets the placeholder node displayed when the carousel has no pages.
     *
     * @param placeholder the placeholder node
     */
    public final void setPlaceholder(Node placeholder) {
        this.placeholder.set(placeholder);
    }

    // ==================== Auto Play Progress ====================

    private final ReadOnlyDoubleWrapper autoPlayProgress =
            new ReadOnlyDoubleWrapper(this, "autoPlayProgress", 0.0);

    /**
     * The progress of the auto-play countdown for the current page, from 0.0 to 1.0
     * (read-only). When auto-play is enabled, this value advances from 0.0 to 1.0
     * over the duration of {@link #autoPlayIntervalProperty()}. When it reaches 1.0,
     * the carousel automatically advances to the next page.
     *
     * <p>This property can be used to drive a progress bar or countdown indicator.
     * The value is 0.0 when auto-play is disabled, during a page transition,
     * and while no next page exists: with fewer than two pages, or on the
     * last page of a carousel that does not wrap around.</p>
     *
     * @return the auto-play progress property
     */
    public final ReadOnlyDoubleProperty autoPlayProgressProperty() {
        return autoPlayProgress.getReadOnlyProperty();
    }

    /**
     * Returns the current auto-play progress value.
     *
     * @return the progress value between 0.0 and 1.0
     */
    public final double getAutoPlayProgress() {
        return autoPlayProgress.get();
    }

    private void setAutoPlayProgress(double value) {
        autoPlayProgress.set(value);
    }

    // ==================== Transitioning ====================

    private final ReadOnlyBooleanWrapper transitioning =
            new ReadOnlyBooleanWrapper(this, "transitioning", false);

    /**
     * Whether a page transition animation is currently playing (read-only).
     * This property is {@code true} from the moment a transition animation starts
     * until it ends, naturally or by interruption, and turns {@code false}
     * before the {@link RXPageLifecycleEvent#CLOSED CLOSED} and
     * {@link RXPageLifecycleEvent#OPENED OPENED} events of that transition. An
     * animation stopped from outside, for example by a resize guard, is
     * completed on the next turn of the event loop, or before the next change if that
     * comes first. It remains {@code false} during direct cuts
     * ({@link #goToPage(int, boolean) goToPage(index, false)}).
     *
     * <p>Typical usage — disable controls while animating:</p>
     * <pre>{@code
     * button.disableProperty().bind(carousel.transitioningProperty());
     * }</pre>
     *
     * @return the page transitioning property
     */
    public final ReadOnlyBooleanProperty transitioningProperty() {
        return transitioning.getReadOnlyProperty();
    }

    /**
     * Returns whether a page transition animation is currently playing.
     *
     * @return true if a page transition is in progress
     */
    public final boolean isTransitioning() {
        return transitioning.get();
    }

    private void setTransitioning(boolean value) {
        transitioning.set(value);
    }

    // ==================== Internal transition flags ====================

    // Set for the call that changes the selected index only; the skin reads them
    // when it handles that change. A null direction hint lets the skin derive the
    // direction from the indices.
    private boolean animateTransition = true;
    private TransitionDirection directionHint;

    // ==================== Public API ====================

    /**
     * Advances to the next page. Without wrap-around, does nothing if already
     * on the last page.
     */
    public void next() {
        int count = getPageCount();
        if (count <= 1) {
            return;
        }
        int current = getSelectedIndex();
        int target;
        if (isWrapAround()) {
            target = (current + 1) % count;
        } else if (current < count - 1) {
            target = current + 1;
        } else {
            return;
        }
        directionHint = TransitionDirection.FORWARD;
        try {
            goToPage(target);
        } finally {
            directionHint = null;
        }
    }

    /**
     * Goes back to the previous page. Without wrap-around, does nothing if
     * already on the first page.
     */
    public void previous() {
        int count = getPageCount();
        if (count <= 1) {
            return;
        }
        int current = getSelectedIndex();
        int target;
        if (isWrapAround()) {
            target = (current - 1 + count) % count;
        } else if (current > 0) {
            target = current - 1;
        } else {
            return;
        }
        directionHint = TransitionDirection.BACKWARD;
        try {
            goToPage(target);
        } finally {
            directionHint = null;
        }
    }

    /**
     * Navigates to the page at the given index with animation.
     *
     * @param index the target page index
     * @throws IndexOutOfBoundsException if index is out of range
     */
    public void goToPage(int index) {
        goToPage(index, true);
    }

    /**
     * Navigates to the page at the given index, optionally with animation.
     *
     * @param index   the target page index
     * @param animate whether to animate the transition
     * @throws IndexOutOfBoundsException if index is out of range
     */
    public void goToPage(int index, boolean animate) {
        int count = getPageCount();
        if (index < 0 || index >= count) {
            throw new IndexOutOfBoundsException("Index: " + index + ", PageCount: " + count);
        }
        if (index != getSelectedIndex()) {
            animateTransition = animate;
            try {
                setSelectedIndex(index);
            } finally {
                animateTransition = true;
            }
        }
    }

    private ObservableList<Node> observablePages;
    private Callback<Integer, Node> observablePagesFactory;
    // Page updates in progress, a listener of one may start another; the skin
    // holds off until the outermost one ends.
    private int pagesUpdates;
    // Counts setPages calls: one that a listener started inside another wins,
    // and the outer call sets nothing more once it returns.
    private int pagesCalls;

    // Weak: a page list that outlives the carousel must not keep it reachable.
    private final ListChangeListener<Node> pagesListener = this::onPagesChanged;
    private final WeakListChangeListener<Node> weakPagesListener = new WeakListChangeListener<>(pagesListener);

    private void clearPagesListener() {
        if (observablePages != null) {
            observablePages.removeListener(weakPagesListener);
            observablePages = null;
            observablePagesFactory = null;
        }
    }

    private void listenTo(ObservableList<Node> pages, Callback<Integer, Node> factory) {
        if (observablePages == pages && observablePagesFactory == factory) {
            return;
        }
        clearPagesListener();
        observablePages = pages;
        observablePagesFactory = factory;
        pages.addListener(weakPagesListener);
    }

    // The list keeps driving the pages only while its factory is the
    // carousel's. Before setPages has set the factory, setPages reads the
    // list again itself. A list let go of while it notifies its listeners
    // still delivers the rest of that notification, here included.
    private void onPagesChanged(ListChangeListener.Change<? extends Node> change) {
        if (change.getList() != observablePages || getPageFactory() != observablePagesFactory) {
            return;
        }
        beginPagesUpdate();
        try {
            setPageCount(observablePages.size());
            getProperties().put(CarouselSignals.PAGES_CHANGED, Boolean.TRUE);
        } finally {
            endPagesUpdate();
        }
    }

    // The count, the factory and the selected index the count may move
    // change together: the skin updates the pages once all are set.
    private void beginPagesUpdate() {
        if (pagesUpdates++ == 0) {
            getProperties().put(CarouselSignals.PAGES_UPDATING, Boolean.TRUE);
        }
    }

    private void endPagesUpdate() {
        if (--pagesUpdates == 0) {
            getProperties().remove(CarouselSignals.PAGES_UPDATING);
        }
    }

    /**
     * Sets the carousel pages from a fixed list of nodes. This is a convenience
     * method that configures the page factory and page count automatically.
     *
     * @param pages the page nodes
     */
    public void setPages(Node... pages) {
        int call = ++pagesCalls;
        clearPagesListener();
        List<Node> list = Arrays.asList(pages);
        beginPagesUpdate();
        try {
            setPageCount(list.size());
            if (call == pagesCalls) {
                setPageFactory(list::get);
            }
        } finally {
            endPagesUpdate();
        }
    }

    /**
     * Sets the carousel pages from an observable list. The pages follow the
     * list: the page count changes with its size, and a page whose node the
     * list no longer has at that index is replaced, the current one with a
     * direct cut. The carousel keeps no strong reference from the list, so
     * the list may outlive it. Setting another page factory, or other pages,
     * ends this: the carousel lets go of the list.
     *
     * @param pages the observable list of page nodes
     */
    public void setPages(ObservableList<Node> pages) {
        int call = ++pagesCalls;
        clearPagesListener();
        Callback<Integer, Node> factory = pages::get;
        // Listening before the pages apply: the skin applies them when the
        // update ends, and a handler of the events it fires then may already
        // change the list.
        listenTo(pages, factory);
        beginPagesUpdate();
        try {
            setPageCount(pages.size());
            if (call == pagesCalls) {
                setPageFactory(factory);
            }
            if (call == pagesCalls) {
                // A count listener may have set another factory, which let go
                // of the list, or changed the list before the factory was set.
                if (getPageFactory() == factory) {
                    listenTo(pages, factory);
                }
                setPageCount(pages.size());
            }
        } finally {
            endPagesUpdate();
        }
    }

    // ==================== Page Lifecycle Event Handlers ====================

    private ObjectProperty<EventHandler<RXPageLifecycleEvent>> onPageCached;

    /**
     * Called when a page enters the cache. This is a convenience property
     * equivalent to calling
     * {@code addEventHandler(RXPageLifecycleEvent.CACHED, handler)}, except
     * that it allows only a single handler (setting a new handler replaces
     * the previous one).
     *
     * @return the onPageCached handler property
     * @see RXPageLifecycleEvent#CACHED
     */
    public final ObjectProperty<EventHandler<RXPageLifecycleEvent>> onPageCachedProperty() {
        if (onPageCached == null) {
            onPageCached = new ObjectPropertyBase<>() {
                @Override
                protected void invalidated() {
                    setEventHandler(RXPageLifecycleEvent.CACHED, get());
                }

                @Override
                public Object getBean() {
                    return RXCarousel.this;
                }

                @Override
                public String getName() {
                    return "onPageCached";
                }
            };
        }
        return onPageCached;
    }

    /**
     * Sets the handler for page cached events.
     *
     * @param handler the event handler
     */
    public final void setOnPageCached(EventHandler<RXPageLifecycleEvent> handler) {
        onPageCachedProperty().set(handler);
    }

    /**
     * Returns the handler for page cached events.
     *
     * @return the event handler
     */
    public final EventHandler<RXPageLifecycleEvent> getOnPageCached() {
        return onPageCached == null ? null : onPageCached.get();
    }

    private ObjectProperty<EventHandler<RXPageLifecycleEvent>> onPageOpening;

    /**
     * Called when a page begins to appear. This is a convenience property
     * equivalent to calling
     * {@code addEventHandler(RXPageLifecycleEvent.OPENING, handler)}, except
     * that it allows only a single handler.
     *
     * @return the onPageOpening handler property
     * @see RXPageLifecycleEvent#OPENING
     */
    public final ObjectProperty<EventHandler<RXPageLifecycleEvent>> onPageOpeningProperty() {
        if (onPageOpening == null) {
            onPageOpening = new ObjectPropertyBase<>() {
                @Override
                protected void invalidated() {
                    setEventHandler(RXPageLifecycleEvent.OPENING, get());
                }

                @Override
                public Object getBean() {
                    return RXCarousel.this;
                }

                @Override
                public String getName() {
                    return "onPageOpening";
                }
            };
        }
        return onPageOpening;
    }

    /**
     * Sets the handler for page opening events.
     *
     * @param handler the event handler
     */
    public final void setOnPageOpening(EventHandler<RXPageLifecycleEvent> handler) {
        onPageOpeningProperty().set(handler);
    }

    /**
     * Returns the handler for page opening events.
     *
     * @return the event handler
     */
    public final EventHandler<RXPageLifecycleEvent> getOnPageOpening() {
        return onPageOpening == null ? null : onPageOpening.get();
    }

    private ObjectProperty<EventHandler<RXPageLifecycleEvent>> onPageOpened;

    /**
     * Called when a page has fully appeared and the transition is complete.
     * This is a convenience property equivalent to calling
     * {@code addEventHandler(RXPageLifecycleEvent.OPENED, handler)}, except
     * that it allows only a single handler.
     *
     * @return the onPageOpened handler property
     * @see RXPageLifecycleEvent#OPENED
     */
    public final ObjectProperty<EventHandler<RXPageLifecycleEvent>> onPageOpenedProperty() {
        if (onPageOpened == null) {
            onPageOpened = new ObjectPropertyBase<>() {
                @Override
                protected void invalidated() {
                    setEventHandler(RXPageLifecycleEvent.OPENED, get());
                }

                @Override
                public Object getBean() {
                    return RXCarousel.this;
                }

                @Override
                public String getName() {
                    return "onPageOpened";
                }
            };
        }
        return onPageOpened;
    }

    /**
     * Sets the handler for page opened events.
     *
     * @param handler the event handler
     */
    public final void setOnPageOpened(EventHandler<RXPageLifecycleEvent> handler) {
        onPageOpenedProperty().set(handler);
    }

    /**
     * Returns the handler for page opened events.
     *
     * @return the event handler
     */
    public final EventHandler<RXPageLifecycleEvent> getOnPageOpened() {
        return onPageOpened == null ? null : onPageOpened.get();
    }

    private ObjectProperty<EventHandler<RXPageLifecycleEvent>> onPageClosing;

    /**
     * Called when a page begins to disappear. This is a convenience property
     * equivalent to calling
     * {@code addEventHandler(RXPageLifecycleEvent.CLOSING, handler)}, except
     * that it allows only a single handler.
     *
     * @return the onPageClosing handler property
     * @see RXPageLifecycleEvent#CLOSING
     */
    public final ObjectProperty<EventHandler<RXPageLifecycleEvent>> onPageClosingProperty() {
        if (onPageClosing == null) {
            onPageClosing = new ObjectPropertyBase<>() {
                @Override
                protected void invalidated() {
                    setEventHandler(RXPageLifecycleEvent.CLOSING, get());
                }

                @Override
                public Object getBean() {
                    return RXCarousel.this;
                }

                @Override
                public String getName() {
                    return "onPageClosing";
                }
            };
        }
        return onPageClosing;
    }

    /**
     * Sets the handler for page closing events.
     *
     * @param handler the event handler
     */
    public final void setOnPageClosing(EventHandler<RXPageLifecycleEvent> handler) {
        onPageClosingProperty().set(handler);
    }

    /**
     * Returns the handler for page closing events.
     *
     * @return the event handler
     */
    public final EventHandler<RXPageLifecycleEvent> getOnPageClosing() {
        return onPageClosing == null ? null : onPageClosing.get();
    }

    private ObjectProperty<EventHandler<RXPageLifecycleEvent>> onPageClosed;

    /**
     * Called when a page has fully disappeared. This is a convenience property
     * equivalent to calling
     * {@code addEventHandler(RXPageLifecycleEvent.CLOSED, handler)}, except
     * that it allows only a single handler.
     *
     * @return the onPageClosed handler property
     * @see RXPageLifecycleEvent#CLOSED
     */
    public final ObjectProperty<EventHandler<RXPageLifecycleEvent>> onPageClosedProperty() {
        if (onPageClosed == null) {
            onPageClosed = new ObjectPropertyBase<>() {
                @Override
                protected void invalidated() {
                    setEventHandler(RXPageLifecycleEvent.CLOSED, get());
                }

                @Override
                public Object getBean() {
                    return RXCarousel.this;
                }

                @Override
                public String getName() {
                    return "onPageClosed";
                }
            };
        }
        return onPageClosed;
    }

    /**
     * Sets the handler for page closed events.
     *
     * @param handler the event handler
     */
    public final void setOnPageClosed(EventHandler<RXPageLifecycleEvent> handler) {
        onPageClosedProperty().set(handler);
    }

    /**
     * Returns the handler for page closed events.
     *
     * @return the event handler
     */
    public final EventHandler<RXPageLifecycleEvent> getOnPageClosed() {
        return onPageClosed == null ? null : onPageClosed.get();
    }

    private ObjectProperty<EventHandler<RXPageLifecycleEvent>> onPageEvicted;

    /**
     * Called when a page is evicted from the cache. This is a convenience
     * property equivalent to calling
     * {@code addEventHandler(RXPageLifecycleEvent.EVICTED, handler)}, except
     * that it allows only a single handler.
     *
     * @return the onPageEvicted handler property
     * @see RXPageLifecycleEvent#EVICTED
     */
    public final ObjectProperty<EventHandler<RXPageLifecycleEvent>> onPageEvictedProperty() {
        if (onPageEvicted == null) {
            onPageEvicted = new ObjectPropertyBase<>() {
                @Override
                protected void invalidated() {
                    setEventHandler(RXPageLifecycleEvent.EVICTED, get());
                }

                @Override
                public Object getBean() {
                    return RXCarousel.this;
                }

                @Override
                public String getName() {
                    return "onPageEvicted";
                }
            };
        }
        return onPageEvicted;
    }

    /**
     * Sets the handler for page evicted events.
     *
     * @param handler the event handler
     */
    public final void setOnPageEvicted(EventHandler<RXPageLifecycleEvent> handler) {
        onPageEvictedProperty().set(handler);
    }

    /**
     * Returns the handler for page evicted events.
     *
     * @return the event handler
     */
    public final EventHandler<RXPageLifecycleEvent> getOnPageEvicted() {
        return onPageEvicted == null ? null : onPageEvicted.get();
    }

    // ==================== Page Cache ====================

    /**
     * Clears the entire page cache: every cached page receives
     * {@link RXPageLifecycleEvent#EVICTED}. The current page is closed first
     * and then created again from the page factory and opened.
     */
    public void clearPageCache() {
        if (getSkin() instanceof RXCarouselSkin) {
            ((RXCarouselSkin) getSkin()).clearPageCache();
        }
    }

    /**
     * Clears the cached page at the given index: the page receives
     * {@link RXPageLifecycleEvent#EVICTED} if it was cached. The current page
     * is closed first and then created again from the page factory and opened.
     *
     * @param index the page index to clear
     */
    public void clearPageCache(int index) {
        if (getSkin() instanceof RXCarouselSkin) {
            ((RXCarouselSkin) getSkin()).clearPageCache(index);
        }
    }
}
