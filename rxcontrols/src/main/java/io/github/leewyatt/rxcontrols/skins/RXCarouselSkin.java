package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXCarousel;
import io.github.leewyatt.rxcontrols.animation.page.AnimNone;
import io.github.leewyatt.rxcontrols.animation.page.PageAnimation;
import io.github.leewyatt.rxcontrols.animation.page.TransitionContext;
import io.github.leewyatt.rxcontrols.animation.page.TransitionDirection;
import io.github.leewyatt.rxcontrols.carousel.CarouselNavigator;
import io.github.leewyatt.rxcontrols.carousel.RXPageLifecycleEvent;
import io.github.leewyatt.rxcontrols.internal.CarouselAccess;
import io.github.leewyatt.rxcontrols.internal.CarouselSignals;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.internal.transition.PageTransitionEngine;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.animation.FadeTransition;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.event.EventHandler;
import javafx.event.EventType;
import javafx.geometry.NodeOrientation;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;
import javafx.util.Callback;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Default skin for the {@link RXCarousel} control.
 *
 * <p>Each cached page node sits in a page wrapper of the skin (style class
 * {@code page}). Animations, visibility and the multi-page layout act on the
 * wrappers only, so a page node keeps its own properties.</p>
 *
 * <p>The skin fires the page lifecycle events itself, at the same points of
 * every page change whatever the animation. Every change is processed to
 * completion before the next one starts: a change made by an event handler or
 * a listener is picked up once the current step has finished.</p>
 *
 * <p>The skin takes the carousel over when it is installed, not when it is
 * constructed. Disposing the skin, whether it is replaced or removed, closes
 * the open page and evicts the cache; a replacement builds its view from the
 * carousel's state and opens the selected page again.</p>
 */
public class RXCarouselSkin extends RXSkinBase<RXCarousel> {

    private static final Duration MIN_AUTOPLAY_INTERVAL = Duration.millis(100);
    private static final Duration FADE_DURATION = Duration.millis(200);

    // Used while the carousel has no animation. One per skin: an animation
    // keeps the state of its last transition, which holds the pages.
    private final AnimNone fallbackNone = new AnimNone();

    private final StackPane pages;
    private final Rectangle contentClip;

    // Navigation arrows
    private final StackPane previousButton;
    private final StackPane nextButton;
    private final Region previousArrow;
    private final Region nextArrow;

    // Navigator node (managed by CarouselNavigator)
    private Node navigatorNode;
    // The navigator whose createNode this skin has called; the skin disposes it.
    private CarouselNavigator installedNavigator;
    // The carousel's navigator is to be created once the page update ends.
    private boolean navigatorCreationPending;
    // createNode is running or its node is joining the carousel: the
    // navigator hears of the pages once its node is up.
    private boolean creatingNavigator;
    // A change of the pages the navigator is still to hear of: it is told
    // once the count, the factory and the selected index are consistent.
    private boolean navigatorRefreshPending;
    // The page count the navigator was last told. A selected index moving
    // while the count differs is part of a change of the pages.
    private int navigatorPageCount;

    private StackPane placeholderRegion;

    // ==================== Page state ====================

    private final Map<Integer, Page> pageCache = new HashMap<>();
    // The page shown, or animating in while a transition plays.
    private Page shown;
    // The index the pages have settled on: the shown page's, or one the
    // factory gave no node for; -1 while no page is due.
    private int shownIndex = -1;
    // Pages to evict once no transition plays them.
    private final Set<Page> doomed = new LinkedHashSet<>();

    // ==================== Transition state ====================

    private final PageTransitionEngine engine = new PageTransitionEngine();
    // The page animating out while a transition plays.
    private Page leaving;
    // The animation of the transition in progress.
    private PageAnimation playing;
    // A transition is in progress: playing, or ended and not completed yet.
    private boolean transitioning;
    // The transition has ended and is still to be completed.
    private boolean settlePending;
    // Tags the transition in progress, so callbacks of an ended one are ignored.
    private int transitionId;
    // A step of the loop in sync() is in progress.
    private boolean busy;
    // The housekeeping of the settled pages is due once the loop converges.
    private boolean idlePending;
    // How the latest change of the selected index was requested.
    private boolean requestAnimated = true;
    private TransitionDirection requestDirection;
    // The multi-page animation whose layout the idle pages show.
    private PageAnimation layoutAnimation;
    // Pages created while an animation runs its own code; their CACHED waits
    // until that code has returned, so no handler runs inside it.
    private boolean deferCached;
    private final List<Page> pendingCached = new ArrayList<>();
    // The carousel holds the focus taken from a page it left before the
    // shown page became visible.
    private boolean focusHandOff;
    private final InvalidationListener leavingVisibility = obs -> {
        if (leaving != null && !leaving.root.isVisible()) {
            Scene scene = leaving.root.getScene();
            if (scene != null && isInside(scene.getFocusOwner(), leaving.root)) {
                moveFocusOutOf(leaving);
            }
        }
    };

    // ==================== Auto play state ====================

    // Auto play (Timeline drives autoPlayProgress from 0→1)
    private Timeline autoPlayTimeline;
    private final DoubleProperty autoPlayProgressInternal = new SimpleDoubleProperty(0);

    // Fade animations for arrows and navigator
    private FadeTransition prevButtonFade;
    private FadeTransition nextButtonFade;
    private FadeTransition navigatorFade;

    // Mouse hover state (for pauseOnHover interaction with keyboard navigation)
    private boolean mouseHovering;

    // Tree-showing state, created once the skin is installed
    private ReadOnlyBooleanProperty treeShowing;

    // Handlers for dynamic nodes
    private final EventHandler<MouseEvent> navigatorFocusHandler = e -> getSkinnable().requestFocus();

    // ==================== Skin lifecycle state ====================

    private boolean activated;
    // Set when the activation ends; the loop runs only from then on.
    private boolean takenOver;
    private boolean disposed;
    private final InvalidationListener skinListener = observable -> activate();

    /**
     * Creates the default skin for the given carousel. The skin starts showing
     * the pages once it is installed as the carousel's skin.
     *
     * @param carousel the carousel control
     */
    public RXCarouselSkin(RXCarousel carousel) {
        super(carousel);

        pages = new StackPane();
        pages.getStyleClass().add("pages");

        contentClip = new Rectangle();
        pages.setClip(contentClip);

        // Navigation arrows
        previousArrow = new Region();
        previousArrow.getStyleClass().add("arrow");
        RXSizing.lockToPrefSize(previousArrow);
        previousButton = new StackPane(previousArrow);
        previousButton.getStyleClass().add("previous-button");

        nextArrow = new Region();
        nextArrow.getStyleClass().add("arrow");
        RXSizing.lockToPrefSize(nextArrow);
        nextButton = new StackPane(nextArrow);
        nextButton.getStyleClass().add("next-button");

        // Weak: setSkin drops a skin of the installed class without disposing
        // it, and nothing else may keep such a skin reachable from the carousel.
        WeakInvalidationListener weakSkinListener = new WeakInvalidationListener(skinListener);
        carousel.skinProperty().addListener(weakSkinListener);
        disposer.registerDisposeTask(() -> carousel.skinProperty().removeListener(weakSkinListener));
    }

    // ==================== Activation ====================

    // A skin is constructed before setSkin installs it, and setSkin ignores a
    // second skin of the installed class. Taking the carousel over only once
    // installed keeps a skin that never gets installed from adding nodes,
    // moving the pages, firing events or running the auto-play, and runs after
    // the replaced skin has been disposed: the shared navigator is disposed by
    // the old skin before this one creates its node.
    private void activate() {
        RXCarousel carousel = getSkinnable();
        if (activated || disposed || carousel == null || carousel.getSkin() != this) {
            return;
        }
        activated = true;
        treeShowing = controlTreeShowingProperty();

        // Like a button, the arrows answer the primary button only.
        disposer.registerEventHandler(previousButton, MouseEvent.MOUSE_CLICKED, e -> {
            if (e.getButton() == MouseButton.PRIMARY) {
                carousel.previous();
                carousel.requestFocus();
            }
        });
        disposer.registerEventHandler(nextButton, MouseEvent.MOUSE_CLICKED, e -> {
            if (e.getButton() == MouseButton.PRIMARY) {
                carousel.next();
                carousel.requestFocus();
            }
        });
        getChildren().addAll(pages, previousButton, nextButton);

        // Sync internal progress property to the public read-only property on
        // RXCarousel. A countdown stopped during a pulse still writes once in
        // that pulse; with no countdown the published progress stays 0.
        disposer.registerListener(autoPlayProgressInternal, () -> {
            double progress = autoPlayProgressInternal.get();
            CarouselAccess.setAutoPlayProgress(carousel, autoPlayTimeline == null ? 0.0 : progress);
        });

        navigatorPageCount = carousel.getPageCount();
        setupListeners(carousel);
        updateNavigator(carousel);
        if (disposed) {
            // The navigator's code replaced or removed this skin.
            return;
        }
        updateNavigatorVisibility(carousel);
        updateArrowVisibility(carousel);
        updateArrowDisabledState(carousel);
        takeOver(carousel);
    }

    // Ends the activation and opens the selected page from scratch. The loop
    // runs only from here on, so code the activation ran cannot start it on
    // a skin that is still being built.
    private void takeOver(RXCarousel carousel) {
        // The pages are made from the current list: a change signalled before
        // this skin listened is already in them.
        carousel.getProperties().remove(CarouselSignals.PAGES_CHANGED);
        takenOver = true;
        idlePending = true;
        sync();
    }

    // ==================== Layout ====================

    /**
     * {@inheritDoc}
     */
    @Override
    protected void layoutChildren(double x, double y, double w, double h) {
        if (!activated || disposed) {
            return;
        }
        pages.resizeRelocate(x, y, w, h);
        contentClip.setWidth(w);
        contentClip.setHeight(h);

        if (placeholderRegion != null && placeholderRegion.isVisible()) {
            placeholderRegion.resizeRelocate(x, y, w, h);
        }

        double arrowW = previousButton.prefWidth(-1);
        double arrowH = previousButton.prefHeight(-1);
        double arrowY = y + (h - arrowH) / 2;
        previousButton.resizeRelocate(x + 10, arrowY, arrowW, arrowH);

        double nextArrowW = nextButton.prefWidth(-1);
        double nextArrowH = nextButton.prefHeight(-1);
        double nextArrowY = y + (h - nextArrowH) / 2;
        nextButton.resizeRelocate(x + w - nextArrowW - 10, nextArrowY, nextArrowW, nextArrowH);

        if (navigatorNode != null && navigatorNode.isManaged()) {
            double navW = navigatorNode.prefWidth(-1);
            double navH = navigatorNode.prefHeight(-1);
            double navX = x + (w - navW) / 2;
            double navY = y + h - navH - 10;
            navigatorNode.resizeRelocate(navX, navY, navW, navH);
        }

        // The multi-page layout follows the pane's size while idle. Layout
        // only arranges cached pages: it creates none and fires no events.
        if (!transitioning && layoutAnimation != null && shown != null) {
            layoutAnimation.setupInitialLayout(
                    context(shown, shown.index, shown, shown.index, TransitionDirection.FORWARD, false));
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computeMinWidth(double height, double topInset, double rightInset,
                                     double bottomInset, double leftInset) {
        return leftInset + rightInset;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computeMinHeight(double width, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return topInset + bottomInset;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return 600 + leftInset + rightInset;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset,
                                       double bottomInset, double leftInset) {
        return 400 + topInset + bottomInset;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computeMaxWidth(double height, double topInset, double rightInset,
                                     double bottomInset, double leftInset) {
        return Double.MAX_VALUE;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computeMaxHeight(double width, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return Double.MAX_VALUE;
    }

    // ==================== Listeners ====================

    private void setupListeners(RXCarousel carousel) {
        disposer.registerListener(carousel.selectedIndexProperty(), (obs, oldVal, newVal) -> {
            if (disposed) {
                return;
            }
            // The carousel sets these for the call that changes the index
            // only; the change itself may be processed after the call.
            requestAnimated = CarouselAccess.isAnimateTransition(carousel);
            requestDirection = CarouselAccess.directionHintOf(carousel);
            if (pagesUpdating(carousel) || carousel.getPageCount() != navigatorPageCount) {
                // Moved by a change of the pages, whose listener tells the
                // navigator once the pages are consistent.
                navigatorRefreshPending = true;
            } else {
                notifyNavigator(oldVal.intValue(), carousel);
            }
            updateArrowDisabledState(carousel);
            sync();
        });

        // Pages beyond the new count are evicted by the loop; the carousel has
        // already moved the selected index within the pages.
        disposer.registerListener(carousel.pageCountProperty(), () -> {
            if (disposed) {
                return;
            }
            forgetMissingPage();
            idlePending = true;
            updateArrowDisabledState(carousel);
            navigatorRefreshPending = true;
            refreshNavigator(carousel);
            sync();
        });

        // The end of a page update arrives here too, as the removal of its key.
        disposer.registerListener(carousel.getProperties(), () -> {
            if (disposed) {
                return;
            }
            if (carousel.getProperties().remove(CarouselSignals.PAGES_CHANGED) != null) {
                checkPages(carousel);
                navigatorRefreshPending = true;
            }
            if (navigatorCreationPending) {
                updateNavigator(carousel);
            }
            refreshNavigator(carousel);
            sync();
        });

        // Pages of the previous factory are stale now and evicted by the loop.
        // A listener that ran before this one may already have opened pages
        // of the new factory; those stay.
        disposer.registerListener(carousel.pageFactoryProperty(), () -> {
            if (disposed) {
                return;
            }
            forgetMissingPage();
            idlePending = true;
            navigatorRefreshPending = true;
            refreshNavigator(carousel);
            sync();
        });

        // Wrap-around change
        disposer.registerListener(carousel.wrapAroundProperty(), (obs, oldVal, newVal) -> {
            if (disposed) {
                return;
            }
            updateArrowDisabledState(carousel);
            // Back to wrap-around resumes an auto-play the last page had
            // stopped; away from it on the last page stops one running.
            refreshAutoplay(carousel);
            // The neighbours to prefetch change with the wrap-around.
            idlePending = true;
            sync();
        });

        disposer.registerListener(carousel.pauseOnHoverProperty(), () -> {
            if (disposed) {
                return;
            }
            if (mouseHovering && carousel.isPauseOnHover()) {
                pauseAutoplay();
            } else if (canRunAutoplay(carousel)) {
                startAutoplay(carousel);
            }
        });

        // A display mode stops the hover fade in progress: a fade-out ending
        // later would hide what the new mode shows.
        disposer.registerListener(carousel.arrowDisplayModeProperty(), (obs, oldVal, newVal) -> {
            stopFade(prevButtonFade);
            stopFade(nextButtonFade);
            updateArrowVisibility(carousel);
        });

        // Navigator
        disposer.registerListener(carousel.navigatorProperty(), (obs, oldVal, newVal) ->
                updateNavigator(carousel));

        disposer.registerListener(carousel.navigatorDisplayModeProperty(), (obs, oldVal, newVal) -> {
            stopFade(navigatorFade);
            updateNavigatorVisibility(carousel);
        });

        // Placeholder: shown by the housekeeping while the carousel has no pages
        disposer.registerListener(carousel.placeholderProperty(), () -> {
            idlePending = true;
            sync();
        });

        // Auto play properties
        disposer.registerListener(carousel.autoPlayProperty(), (obs, oldVal, newVal) -> {
            if (!newVal) {
                stopAutoplay(carousel);
            } else if (canRunAutoplay(carousel)) {
                startAutoplay(carousel);
            }
        });

        // A new interval counts from zero, from when the auto-play may run.
        disposer.registerListener(carousel.autoPlayIntervalProperty(), (obs, oldVal, newVal) -> {
            if (carousel.isAutoPlay()) {
                stopAutoplay(carousel);
                if (canRunAutoplay(carousel)) {
                    startAutoplay(carousel);
                }
            }
        });

        // A new animation is used from the next page change on; while idle,
        // the housekeeping replaces the multi-page layout of the old one.
        disposer.registerListener(carousel.animationProperty(), () -> {
            idlePending = true;
            sync();
        });

        // Mouse enter/exit for hover effects
        disposer.registerEventHandler(carousel, MouseEvent.MOUSE_ENTERED,
                e -> onMouseEntered(carousel));
        disposer.registerEventHandler(carousel, MouseEvent.MOUSE_EXITED,
                e -> onMouseExited(carousel));

        // Keyboard navigation. Page only when the carousel itself owns focus: an
        // arrow key bubbling up from a focused node inside a page targets that
        // node, and consuming it here would flip the page and block the scene's
        // arrow-key focus traversal for controls that leave the key unhandled.
        // Right to left, the arrow keys swap like the mirrored arrows.
        disposer.registerEventHandler(carousel, KeyEvent.KEY_PRESSED, e -> {
            if (e.getTarget() != carousel) {
                return;
            }
            boolean rtl = carousel.getEffectiveNodeOrientation() == NodeOrientation.RIGHT_TO_LEFT;
            if (e.getCode() == KeyCode.LEFT || e.getCode() == KeyCode.KP_LEFT) {
                if (rtl) {
                    carousel.next();
                } else {
                    carousel.previous();
                }
                e.consume();
            } else if (e.getCode() == KeyCode.RIGHT || e.getCode() == KeyCode.KP_RIGHT) {
                if (rtl) {
                    carousel.previous();
                } else {
                    carousel.next();
                }
                e.consume();
            }
        });

        installTreeShowingListener(carousel);
    }

    // ==================== Page Changes ====================

    // Converges the pages and their lifecycle onto the carousel's state.
    // Called for page and structure changes, natural transition ends,
    // deferred external stops and the take-over. While a step is in progress
    // a further call returns at once: the loop re-reads the state after the
    // step.
    private void sync() {
        if (!takenOver || disposed || busy || pagesUpdating(getSkinnable())) {
            return;
        }
        busy = true;
        try {
            while (!disposed && step()) {
                // Each step fires events or notifies listeners, which may change the carousel again.
            }
        } finally {
            busy = false;
        }
    }

    // Returns false once nothing is left to do.
    private boolean step() {
        if (settlePending) {
            settle();
            return true;
        }
        int target = targetIndex();
        if (transitioning) {
            if (target == shown.index && !isStale(shown) && !isStale(leaving)) {
                return false;
            }
            // Latest wins: the stop runs the animation's finish action before
            // returning, so the transition can be completed right away. An
            // animation that ignores jumpToEnd is treated as ended as well.
            engine.interrupt();
            settlePending = true;
            return true;
        }
        List<Page> stale = stalePages();
        if (!stale.isEmpty()) {
            evictAll(stale);
            return true;
        }
        if (target != shownIndex) {
            changePage();
            return true;
        }
        if (idlePending) {
            idle();
            return true;
        }
        return false;
    }

    // Closes the shown page and opens the target page: animated when
    // possible, otherwise with a direct cut.
    private void changePage() {
        RXCarousel carousel = getSkinnable();
        stopAutoplay(carousel);
        Page from = shown;
        prepareFor(animationOrNone(carousel), from);
        if (from != null && from.phase == Phase.OPENED
                && !announce(RXPageLifecycleEvent.CLOSING, from)) {
            return;
        }
        proceedFrom(from);
    }

    // `from` has received CLOSING (or is null) and still shows. Opens the
    // latest target: animated from `from` when possible, otherwise by
    // closing `from` first and cutting to the target.
    private void proceedFrom(Page from) {
        RXCarousel carousel = getSkinnable();
        while (true) {
            int target = targetIndex();
            Page to = target < 0 ? null : getOrCreatePage(target, carousel);
            if (disposed) {
                return;
            }
            if (targetIndex() != target) {
                // A CACHED handler moved on; the page stays cached, unannounced.
                continue;
            }
            if (isStale(from) || isStale(to)) {
                // A handler replaced pages: the shown page closes without
                // animation, and the loop evicts the stale pages before it
                // opens the target, so a replaced page never opens.
                if (from != null) {
                    closeShown(from);
                }
                return;
            }
            PageAnimation animation = animationOrNone(carousel);
            Duration duration = carousel.getAnimationDuration();
            boolean animate = requestAnimated && from != null && to != null && to != from
                    && PageTransitionEngine.canAnimate(animation, true, carousel.getPageCount(),
                            duration, true);
            if (!animate) {
                if (from != null && !closeShown(from)) {
                    return;
                }
                openDirect();
                return;
            }
            attachHidden(to);
            if (!announce(RXPageLifecycleEvent.OPENING, to)) {
                return;
            }
            if (targetIndex() != to.index || isStale(to)) {
                // Replaced before the animation started: never show it, and
                // try again from the same outgoing page.
                if (!abandon(to)) {
                    return;
                }
                continue;
            }
            play(from, to, animation);
            return;
        }
    }

    // Nothing is shown. Cuts to the latest target.
    private void openDirect() {
        RXCarousel carousel = getSkinnable();
        while (true) {
            int target = targetIndex();
            if (target < 0) {
                shownIndex = -1;
                idlePending = true;
                return;
            }
            Page page = getOrCreatePage(target, carousel);
            if (disposed) {
                return;
            }
            if (targetIndex() != target) {
                continue;
            }
            if (isStale(page)) {
                // A handler replaced the page: the loop evicts it first.
                shownIndex = -1;
                return;
            }
            if (page == null) {
                // The factory gave no node: nothing shows until the pages change.
                shownIndex = target;
                idlePending = true;
                return;
            }
            attachHidden(page);
            shown = page;
            shownIndex = target;
            if (!announce(RXPageLifecycleEvent.OPENING, page)) {
                return;
            }
            if (targetIndex() != target || isStale(page)) {
                shown = null;
                shownIndex = -1;
                if (!abandon(page)) {
                    return;
                }
                continue;
            }
            showOnly(page);
            if (focusHandOff) {
                moveFocusOutOf(null);
            }
            if (!announce(RXPageLifecycleEvent.OPENED, page)) {
                return;
            }
            idlePending = true;
            return;
        }
    }

    // Ends the shown page without animation: hidden, CLOSED (when it
    // received CLOSING), then detached.
    private boolean closeShown(Page page) {
        page.root.setVisible(false);
        shown = null;
        shownIndex = -1;
        moveFocusOutOf(page);
        if (page.phase == Phase.CLOSING && !announce(RXPageLifecycleEvent.CLOSED, page)) {
            return false;
        }
        detach(page);
        return true;
    }

    // Completes the pairs of a page that received OPENING but was replaced
    // before it showed, then detaches it.
    private boolean abandon(Page page) {
        if (!announce(RXPageLifecycleEvent.OPENED, page)
                || !announce(RXPageLifecycleEvent.CLOSING, page)
                || !announce(RXPageLifecycleEvent.CLOSED, page)) {
            return false;
        }
        detach(page);
        return true;
    }

    // A different animation is about to be used: clear what the previous one
    // left on the pages, and the side pages a multi-page layout kept.
    private void prepareFor(PageAnimation animation, Page from) {
        int index = from == null ? -1 : from.index;
        PageAnimation previous = engine.clearEffectsIfChanged(animation,
                () -> context(from, index, from, index, TransitionDirection.FORWARD, false));
        boolean leavingLayout = layoutAnimation != null && layoutAnimation != animation;
        if (leavingLayout && layoutAnimation != previous) {
            layoutAnimation.clearEffects(context(from, index, from, index, TransitionDirection.FORWARD, false));
        }
        if (leavingLayout || (previous != null && previous.isMultiPageDisplay())) {
            layoutAnimation = null;
            detachAllBut(from);
        }
    }

    // ==================== Transitions ====================

    private void play(Page from, Page to, PageAnimation animation) {
        TransitionDirection direction = requestDirection != null ? requestDirection
                : (to.index > from.index ? TransitionDirection.FORWARD : TransitionDirection.BACKWARD);
        leaving = from;
        shown = to;
        shownIndex = to.index;
        transitioning = true;
        playing = animation;
        if (from != null && !animation.isMultiPageDisplay()) {
            from.root.visibleProperty().addListener(leavingVisibility);
        }
        int id = ++transitionId;
        TransitionContext context = context(from, from.index, to, to.index, direction, true);
        deferCached = true;
        try {
            engine.play(animation, context,
                    () -> onTransitionStarted(id),
                    () -> onTransitionFinished(id),
                    () -> onTransitionStopped(id));
        } catch (RuntimeException e) {
            // An animation that fails to build is treated as ended.
            report(e);
            settlePending = true;
        } finally {
            deferCached = false;
        }
        announcePendingCached();
    }

    // Runs once the animation plays, so the incoming page has usually been
    // made visible by then.
    private void onTransitionStarted(int id) {
        if (id != transitionId || disposed) {
            return;
        }
        CarouselAccess.setTransitioning(getSkinnable(), true);
        if (!disposed) {
            moveFocusOutOf(leaving);
        }
    }

    // Natural end: in a pulse, or inside play() for a zero-length animation,
    // where the loop completes it after the current step.
    private void onTransitionFinished(int id) {
        if (id != transitionId || disposed) {
            return;
        }
        settlePending = true;
        sync();
    }

    // External stop: runs inside Animation.stop(), before the animation's
    // finish action restores the pages, so the completion must wait. A stop
    // made during a step is completed by the loop right after the step.
    private void onTransitionStopped(int id) {
        if (id != transitionId || disposed) {
            return;
        }
        settlePending = true;
        if (!busy) {
            Platform.runLater(this::sync);
        }
    }

    // Completes an ended transition: the outgoing page hides,
    // transitioning turns false, CLOSED goes to the outgoing page and
    // OPENED to the incoming one, then only the incoming page stays attached.
    // A multi-page animation keeps the layout its finish action left.
    private void settle() {
        settlePending = false;
        transitionId++;
        transitioning = false;
        Page from = leaving;
        Page to = shown;
        PageAnimation used = playing;
        leaving = null;
        playing = null;
        boolean multiPage = used != null && used.isMultiPageDisplay();
        if (!multiPage) {
            if (from != null) {
                from.root.visibleProperty().removeListener(leavingVisibility);
                from.root.setVisible(false);
            }
            to.root.setVisible(true);
        }
        layoutAnimation = multiPage ? used : null;
        idlePending = true;
        CarouselAccess.setTransitioning(getSkinnable(), false);
        if (disposed) {
            return;
        }
        if (from != null && from.phase == Phase.CLOSING
                && !announce(RXPageLifecycleEvent.CLOSED, from)) {
            return;
        }
        if (to.phase == Phase.OPENING && !announce(RXPageLifecycleEvent.OPENED, to)) {
            return;
        }
        if (!multiPage) {
            detachAllBut(to);
        }
        if (!multiPage || focusHandOff) {
            moveFocusOutOf(multiPage ? null : from);
        }
    }

    // ==================== Focus ====================

    // Tab can return to the outgoing page before it hides. Focus inside the page
    // being left moves to the first focusable node of the shown page, or to
    // the carousel while that page is not visible yet (some animations reveal
    // it late, a zero-length one only when it settles); the carousel passes
    // it on once the page shows. Focus elsewhere is left alone.
    private void moveFocusOutOf(Page leaving) {
        RXCarousel carousel = getSkinnable();
        Scene scene = carousel.getScene();
        Node owner = scene == null ? null : scene.getFocusOwner();
        boolean inLeavingPage = owner != null && leaving != null && isInside(owner, leaving.root);
        boolean heldForHandOff = focusHandOff && owner == carousel;
        focusHandOff = false;
        if (!inLeavingPage && !heldForHandOff) {
            return;
        }
        if (shown == null || !shown.root.isVisible() || shown.root.getParent() != pages) {
            focusHandOff = true;
            carousel.requestFocus();
            return;
        }
        Node target = firstFocusableIn(shown.node);
        (target == null ? carousel : target).requestFocus();
    }

    private static boolean isInside(Node node, Node ancestor) {
        for (Node current = node; current != null; current = current.getParent()) {
            if (current == ancestor) {
                return true;
            }
        }
        return false;
    }

    private static Node firstFocusableIn(Node root) {
        if (root == null || !root.isVisible() || root.isDisabled()) {
            return null;
        }
        if (root.isFocusTraversable()) {
            return root;
        }
        if (root instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                Node found = firstFocusableIn(child);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    // ==================== Housekeeping ====================

    // Runs once the pages have settled on the target: the placeholder, the
    // multi-page layout, the neighbours to prefetch, the pages to evict by
    // distance, and the auto-play.
    private void idle() {
        idlePending = false;
        RXCarousel carousel = getSkinnable();
        updatePlaceholder(carousel);
        if (shown != null) {
            applyLayout(carousel);
            if (disposed) {
                return;
            }
            ensureAdjacentPages(shown.index, carousel);
            if (disposed) {
                return;
            }
            if (targetIndex() != shownIndex || !doomed.isEmpty()) {
                // A handler changed the carousel: housekeep once it has settled again.
                idlePending = true;
                return;
            }
            evictDistantPages(shown.index, carousel);
            if (disposed) {
                return;
            }
        }
        // The countdown restarts once the page has settled, so the interval
        // is the time a page shows.
        refreshAutoplay(carousel);
    }

    // Lays the idle pages out for the configured animation: a multi-page
    // animation arranges the side pages, any other shows the page alone.
    private void applyLayout(RXCarousel carousel) {
        PageAnimation animation = carousel.getAnimation();
        if (layoutAnimation != null && layoutAnimation != animation) {
            layoutAnimation.clearEffects(
                    context(shown, shown.index, shown, shown.index, TransitionDirection.FORWARD, false));
            layoutAnimation = null;
            showOnly(shown);
        }
        if (animation != null && animation.isMultiPageDisplay()) {
            layoutAnimation = animation;
            deferCached = true;
            try {
                animation.setupInitialLayout(
                        context(shown, shown.index, shown, shown.index, TransitionDirection.FORWARD, true));
            } finally {
                deferCached = false;
            }
            announcePendingCached();
        }
    }

    // ==================== Page Cache ====================

    // Not computeIfAbsent: the factory and the CACHED handlers are the
    // application's code and may change the cache themselves.
    private Page getOrCreatePage(int index, RXCarousel carousel) {
        while (true) {
            Page page = pageCache.get(index);
            if (page != null || disposed) {
                return page;
            }
            Callback<Integer, Node> factory = carousel.getPageFactory();
            if (factory == null || index < 0 || index >= carousel.getPageCount()) {
                return null;
            }
            Node node = callFactory(factory, index);
            if (disposed) {
                return null;
            }
            if (carousel.getPageFactory() != factory) {
                // Replaced while it ran: the node belongs to no page; ask the new factory.
                continue;
            }
            if (node == null || index >= carousel.getPageCount()) {
                return null;
            }
            page = new Page(index, node, factory);
            // Wrapped before it is cached: should a listener of the node
            // dispose this skin, the dispose does not evict a page that never
            // received CACHED, and the node is released here instead.
            page.wrap();
            if (disposed) {
                page.root.getChildren().clear();
                return null;
            }
            pageCache.put(index, page);
            if (deferCached) {
                pendingCached.add(page);
            } else {
                announce(RXPageLifecycleEvent.CACHED, page);
            }
            return page;
        }
    }

    private void announcePendingCached() {
        while (!pendingCached.isEmpty() && !disposed) {
            Page page = pendingCached.remove(0);
            if (pageCache.get(page.index) == page) {
                announce(RXPageLifecycleEvent.CACHED, page);
            }
        }
    }

    private void ensureAdjacentPages(int currentIndex, RXCarousel carousel) {
        int count = carousel.getPageCount();
        if (count <= 1) {
            return;
        }

        if (carousel.isWrapAround()) {
            getOrCreatePage((currentIndex - 1 + count) % count, carousel);
            getOrCreatePage((currentIndex + 1) % count, carousel);
        } else {
            if (currentIndex > 0) {
                getOrCreatePage(currentIndex - 1, carousel);
            }
            if (currentIndex < count - 1) {
                getOrCreatePage(currentIndex + 1, carousel);
            }
        }
    }

    // Pages a multi-page layout shows stay cached whatever the distance. The
    // cached pages are measured, not the indices within the distance, so the
    // cost follows the cache size whatever the distance.
    private void evictDistantPages(int currentIndex, RXCarousel carousel) {
        int distance = carousel.getCacheDistance();
        if (distance < 0) {
            return;
        }

        int count = carousel.getPageCount();
        boolean circular = carousel.isWrapAround();
        for (Page page : sortedPages()) {
            int gap = Math.abs(page.index - currentIndex);
            if (circular) {
                gap = Math.min(gap, count - gap);
            }
            boolean onDisplay = page.root.isVisible() && page.root.getParent() == pages;
            if (gap > distance && page != shown && !onDisplay
                    && pageCache.get(page.index) == page) {
                evict(page);
                if (disposed) {
                    return;
                }
            }
        }
    }

    // The pages to evict: those beyond the page count, made by another
    // factory or asked for. The shown page goes first, so the page on screen
    // closes before the others are evicted; the others follow by index.
    private List<Page> stalePages() {
        doomed.removeIf(page -> pageCache.get(page.index) != page);
        List<Page> stale = new ArrayList<>();
        boolean shownStale = false;
        for (Page page : pageCache.values()) {
            if (page == shown) {
                shownStale = isStale(page);
            } else if (isStale(page)) {
                stale.add(page);
            }
        }
        stale.sort(Comparator.comparingInt(page -> page.index));
        if (shownStale) {
            stale.add(0, shown);
        }
        return stale;
    }

    // Evicts the pages found stale by one scan; a scan per page would make a
    // large eviction quadratic. Handlers run between the evictions: a page
    // they evicted or brought back within the pages is skipped, and once they
    // make the shown page stale the rest wait for the next step, which closes
    // the shown page first. Pages they make stale are found by the next step.
    private void evictAll(List<Page> stale) {
        for (Page page : stale) {
            if (disposed) {
                return;
            }
            if (pageCache.get(page.index) != page || !isStale(page)) {
                continue;
            }
            if (page != shown && isStale(shown)) {
                return;
            }
            evict(page);
        }
    }

    // A page is stale when asked for, past the page count, or made by another
    // factory than the carousel's.
    private boolean isStale(Page page) {
        if (page == null) {
            return false;
        }
        RXCarousel carousel = getSkinnable();
        return doomed.contains(page) || page.index >= carousel.getPageCount()
                || page.factory != carousel.getPageFactory();
    }

    // Evicts a page after completing what it started: the open page closes
    // first (CLOSING, CLOSED), then EVICTED. The node leaves the skin's
    // wrapper before EVICTED, so a handler can put it somewhere else.
    private void evict(Page page) {
        if (page != shown && page.root.isVisible() && page.root.getParent() == pages) {
            // A side page of a multi-page layout: lay the pages out again.
            idlePending = true;
        }
        if (page == shown) {
            if (page.phase == Phase.OPENED && !announce(RXPageLifecycleEvent.CLOSING, page)) {
                return;
            }
            if (!closeShown(page)) {
                return;
            }
        }
        if (pageCache.get(page.index) == page) {
            pageCache.remove(page.index);
        }
        doomed.remove(page);
        detach(page);
        page.root.getChildren().clear();
        announce(RXPageLifecycleEvent.EVICTED, page);
    }

    // The nodes behind the indices may have changed: a cached page whose
    // index is past the pages, or that another factory made, is evicted
    // anyway; one whose node the factory no longer gives for its index is
    // evicted too. The index is checked first, as a shorter list cannot be
    // asked for it.
    private void checkPages(RXCarousel carousel) {
        Callback<Integer, Node> factory = carousel.getPageFactory();
        int count = carousel.getPageCount();
        for (Page page : sortedPages()) {
            if (page.index < count && page.factory == factory && callFactory(factory, page.index) != page.node) {
                doomed.add(page);
            }
        }
        forgetMissingPage();
        idlePending = true;
    }

    // The shown page was given up on: a later change tries the factory again.
    private void forgetMissingPage() {
        if (shown == null) {
            shownIndex = -1;
        }
    }

    /**
     * Evicts every cached page; the current page is closed first and then
     * opened again from the page factory. Called from
     * {@link RXCarousel#clearPageCache()}.
     */
    public void clearPageCache() {
        // Before the take-over nothing is cached yet.
        if (!takenOver || disposed) {
            return;
        }
        doomed.addAll(pageCache.values());
        forgetMissingPage();
        sync();
    }

    /**
     * Evicts the cached page at the given index; the current page is closed
     * first and then opened again from the page factory. Called from
     * {@link RXCarousel#clearPageCache(int)}.
     *
     * @param index the page index to clear
     */
    public void clearPageCache(int index) {
        if (!takenOver || disposed) {
            return;
        }
        Page page = pageCache.get(index);
        if (page != null) {
            doomed.add(page);
            forgetMissingPage();
            sync();
        }
    }

    // ==================== Pages in the Content Pane ====================

    private void attachHidden(Page page) {
        page.root.setVisible(false);
        if (page.root.getParent() != pages) {
            pages.getChildren().add(page.root);
        }
    }

    private void detach(Page page) {
        pages.getChildren().remove(page.root);
    }

    // Shows the page alone: it leaves only one child to the content pane
    // while idle, which keeps hidden pages out of a PerspectiveCamera's depth
    // buffer.
    private void showOnly(Page page) {
        if (page.root.getParent() != pages) {
            pages.getChildren().add(page.root);
        }
        page.root.setVisible(true);
        detachAllBut(page);
    }

    private void detachAllBut(Page page) {
        Node keep = page == null ? null : page.root;
        pages.getChildren().removeIf(child -> child != keep);
    }

    // ==================== Contexts ====================

    // The page the carousel should show, or -1 while it has none.
    private int targetIndex() {
        RXCarousel carousel = getSkinnable();
        int count = carousel.getPageCount();
        if (count <= 0 || carousel.getPageFactory() == null) {
            return -1;
        }
        return Math.max(0, Math.min(carousel.getSelectedIndex(), count - 1));
    }

    private PageAnimation animationOrNone(RXCarousel carousel) {
        PageAnimation animation = carousel.getAnimation();
        return animation != null ? animation : fallbackNone;
    }

    // Animations get the wrappers, never the application's page nodes. Pages
    // they fetch are created only when createPages is set.
    private TransitionContext context(Page from, int fromIndex, Page to, int toIndex,
                                      TransitionDirection direction, boolean createPages) {
        RXCarousel carousel = getSkinnable();
        return new TransitionContext(
                from == null ? null : from.root, to == null ? null : to.root,
                fromIndex, toIndex,
                carousel.getPageCount(),
                direction, carousel.getAnimationDuration(),
                pages,
                index -> {
                    Page page = createPages ? getOrCreatePage(index, carousel) : pageCache.get(index);
                    if (page == null) {
                        return null;
                    }
                    if (page.root.getParent() != pages) {
                        attachHidden(page);
                    }
                    return page.root;
                });
    }

    // ==================== Lifecycle Events ====================

    // Fires one of the page's lifecycle events; returns false once this skin
    // has been disposed (a handler may replace or remove the skin), so the
    // caller stops touching the pages.
    private boolean announce(EventType<RXPageLifecycleEvent> type, Page page) {
        if (disposed) {
            return false;
        }
        fire(type, page, getSkinnable());
        return !disposed;
    }

    // Records the event on the page before handlers can see it, so a handler
    // that removes the skin finds the pairs it has to complete. A throwing
    // handler ends this event's dispatch, as for any JavaFX event; the
    // sequence itself must still complete, so the exception goes where
    // listener and animation exceptions go.
    private static void fire(EventType<RXPageLifecycleEvent> type, Page page, RXCarousel carousel) {
        if (type == RXPageLifecycleEvent.OPENING) {
            page.phase = Phase.OPENING;
        } else if (type == RXPageLifecycleEvent.OPENED) {
            page.phase = Phase.OPENED;
        } else if (type == RXPageLifecycleEvent.CLOSING) {
            page.phase = Phase.CLOSING;
        } else if (type == RXPageLifecycleEvent.CLOSED) {
            page.phase = Phase.CLOSED;
        }
        try {
            carousel.fireEvent(new RXPageLifecycleEvent(type, page.index, page.node));
        } catch (RuntimeException e) {
            report(e);
        }
    }

    // The factory is the application's code too: a factory that throws is
    // reported the same way and leaves the page without a node.
    private static Node callFactory(Callback<Integer, Node> factory, int index) {
        try {
            return factory.call(index);
        } catch (RuntimeException e) {
            report(e);
            return null;
        }
    }

    private static void report(RuntimeException e) {
        Thread thread = Thread.currentThread();
        thread.getUncaughtExceptionHandler().uncaughtException(thread, e);
    }

    // ==================== Navigation Arrows ====================

    private void updateArrowVisibility(RXCarousel carousel) {
        switch (arrowDisplayModeOrDefault(carousel)) {
            case ALWAYS:
                previousButton.setVisible(true);
                previousButton.setManaged(true);
                previousButton.setOpacity(1);
                nextButton.setVisible(true);
                nextButton.setManaged(true);
                nextButton.setOpacity(1);
                break;
            case NEVER:
                previousButton.setVisible(false);
                previousButton.setManaged(false);
                nextButton.setVisible(false);
                nextButton.setManaged(false);
                break;
            case AUTO:
                previousButton.setVisible(false);
                previousButton.setManaged(false);
                previousButton.setOpacity(0);
                nextButton.setVisible(false);
                nextButton.setManaged(false);
                nextButton.setOpacity(0);
                break;
        }
    }

    private void updateArrowDisabledState(RXCarousel carousel) {
        if (carousel.isWrapAround()) {
            previousButton.setDisable(false);
            nextButton.setDisable(false);
        } else {
            previousButton.setDisable(carousel.getSelectedIndex() == 0);
            nextButton.setDisable(carousel.getPageCount() > 0 &&
                    carousel.getSelectedIndex() >= carousel.getPageCount() - 1);
        }
    }

    // ==================== Navigator ====================

    // Lets go of a navigator the carousel no longer has, then creates the
    // node of the carousel's navigator. During a page update the creation
    // waits for the update to end, so createNode reads consistent pages too;
    // a navigator replaced before then is never created.
    private void updateNavigator(RXCarousel carousel) {
        navigatorCreationPending = false;
        CarouselNavigator old = installedNavigator;
        if (old != null && old != carousel.getNavigator()) {
            // The node goes first: code dispose runs may install another.
            installedNavigator = null;
            if (navigatorNode != null) {
                navigatorNode.removeEventHandler(MouseEvent.MOUSE_CLICKED, navigatorFocusHandler);
                getChildren().remove(navigatorNode);
                navigatorNode = null;
            }
            old.dispose();
        }
        CarouselNavigator current = carousel.getNavigator();
        if (current == null || current == installedNavigator || disposed) {
            return;
        }
        if (pagesUpdating(carousel)) {
            navigatorCreationPending = true;
            return;
        }
        // Recorded before createNode: should its code remove this skin, the
        // navigator may hold resources already, and the skin disposes it.
        installedNavigator = current;
        // Held until the node is up: listeners of the node run application
        // code while it joins the carousel too.
        creatingNavigator = true;
        try {
            Node node = current.createNode(carousel);
            // Code the navigator ran may have disposed this skin or replaced
            // the navigator; the node then has no place here.
            if (node == null || disposed || carousel.getNavigator() != current) {
                return;
            }
            navigatorNode = node;
            navigatorNode.addEventHandler(MouseEvent.MOUSE_CLICKED, navigatorFocusHandler);
            getChildren().add(navigatorNode);
            updateNavigatorVisibility(carousel);
        } finally {
            creatingNavigator = false;
        }
        navigatorRefreshPending = true;
        refreshNavigator(carousel);
    }

    private void updateNavigatorVisibility(RXCarousel carousel) {
        if (navigatorNode == null) {
            return;
        }
        switch (navigatorDisplayModeOrDefault(carousel)) {
            case ALWAYS:
                navigatorNode.setVisible(true);
                navigatorNode.setManaged(true);
                navigatorNode.setOpacity(1);
                break;
            case NEVER:
                navigatorNode.setVisible(false);
                navigatorNode.setManaged(false);
                break;
            case AUTO:
                navigatorNode.setVisible(false);
                navigatorNode.setManaged(false);
                navigatorNode.setOpacity(0);
                break;
        }
    }

    // Tells the navigator to read the pages again, with -1 as the old index,
    // once no page update is setting the count, the factory and the selected
    // index one after another.
    private void refreshNavigator(RXCarousel carousel) {
        if (!navigatorRefreshPending || disposed || pagesUpdating(carousel)) {
            return;
        }
        navigatorRefreshPending = false;
        notifyNavigator(-1, carousel);
    }

    private void notifyNavigator(int oldIndex, RXCarousel carousel) {
        if (creatingNavigator) {
            navigatorRefreshPending = true;
            return;
        }
        navigatorPageCount = carousel.getPageCount();
        CarouselNavigator nav = installedNavigator;
        if (nav != null) {
            nav.onPageChanged(oldIndex, carousel.getSelectedIndex(), carousel.getPageCount());
        }
    }

    private static boolean pagesUpdating(RXCarousel carousel) {
        return carousel.getProperties().containsKey(CarouselSignals.PAGES_UPDATING);
    }

    // ==================== Mouse Hover ====================

    private static RXCarousel.DisplayMode arrowDisplayModeOrDefault(RXCarousel carousel) {
        RXCarousel.DisplayMode mode = carousel.getArrowDisplayMode();
        return mode == null ? RXCarousel.DEFAULT_ARROW_DISPLAY_MODE : mode;
    }

    private static RXCarousel.DisplayMode navigatorDisplayModeOrDefault(RXCarousel carousel) {
        RXCarousel.DisplayMode mode = carousel.getNavigatorDisplayMode();
        return mode == null ? RXCarousel.DEFAULT_NAVIGATOR_DISPLAY_MODE : mode;
    }

    private void onMouseEntered(RXCarousel carousel) {
        mouseHovering = true;

        // Hover pause: freeze progress at current value
        if (carousel.isAutoPlay() && carousel.isPauseOnHover()) {
            pauseAutoplay();
        }

        // Fade in arrows (AUTO mode)
        if (arrowDisplayModeOrDefault(carousel) == RXCarousel.DisplayMode.AUTO) {
            prevButtonFade = playFade(previousButton, 1, prevButtonFade);
            nextButtonFade = playFade(nextButton, 1, nextButtonFade);
        }

        // Fade in navigator (AUTO mode)
        if (navigatorDisplayModeOrDefault(carousel) == RXCarousel.DisplayMode.AUTO && navigatorNode != null) {
            navigatorFade = playFade(navigatorNode, 1, navigatorFade);
        }
    }

    private void onMouseExited(RXCarousel carousel) {
        mouseHovering = false;

        // A countdown the pointer paused resumes; during a page change it
        // restarts once the pages settle.
        if (canRunAutoplay(carousel)) {
            startAutoplay(carousel);
        }

        // Fade out arrows (AUTO mode)
        if (arrowDisplayModeOrDefault(carousel) == RXCarousel.DisplayMode.AUTO) {
            prevButtonFade = playFade(previousButton, 0, prevButtonFade);
            nextButtonFade = playFade(nextButton, 0, nextButtonFade);
        }

        // Fade out navigator (AUTO mode)
        if (navigatorDisplayModeOrDefault(carousel) == RXCarousel.DisplayMode.AUTO && navigatorNode != null) {
            navigatorFade = playFade(navigatorNode, 0, navigatorFade);
        }
    }

    private FadeTransition playFade(Node node, double targetOpacity, FadeTransition previous) {
        if (previous != null) {
            previous.stop();
        }
        if (targetOpacity > 0) {
            node.setManaged(true);
            node.setVisible(true);
        }
        FadeTransition ft = new FadeTransition(FADE_DURATION, node);
        ft.setToValue(targetOpacity);
        if (targetOpacity == 0) {
            ft.setOnFinished(e -> {
                node.setVisible(false);
                node.setManaged(false);
            });
        }
        ft.play();
        return ft;
    }

    private static void stopFade(FadeTransition fade) {
        if (fade != null) {
            fade.stop();
        }
    }

    // ==================== Tree Showing Detection ====================

    private void installTreeShowingListener(RXCarousel carousel) {
        disposer.registerListener(treeShowing,
                (obs, oldVal, newVal) -> onTreeShowingChanged(carousel, newVal));
    }

    private void onTreeShowingChanged(RXCarousel carousel, boolean showing) {
        if (!showing) {
            pauseAutoplay();
        } else if (canRunAutoplay(carousel)) {
            startAutoplay(carousel);
        }
    }

    // ==================== Auto Play ====================

    // The one condition every start of the countdown checks: auto-play is on,
    // the carousel is showing, no page change is in progress, the pointer
    // does not pause it, and a next page exists.
    private boolean canRunAutoplay(RXCarousel carousel) {
        return carousel.isAutoPlay()
                && treeShowing.get()
                && !transitioning
                && !(mouseHovering && carousel.isPauseOnHover())
                && hasNextPage(carousel);
    }

    // Wrapping around needs another page too: next() does nothing with one.
    private static boolean hasNextPage(RXCarousel carousel) {
        int count = carousel.getPageCount();
        return count > 1 && (carousel.isWrapAround() || carousel.getSelectedIndex() < count - 1);
    }

    // Starts the countdown when it may run; stops one running once no next
    // page exists, as on the last page of a carousel that stopped wrapping or
    // lost pages. A countdown paused for another reason stays paused.
    private void refreshAutoplay(RXCarousel carousel) {
        if (canRunAutoplay(carousel)) {
            startAutoplay(carousel);
        } else if (!hasNextPage(carousel)) {
            stopAutoplay(carousel);
        }
    }

    /**
     * Starts (or resumes) the auto-play countdown. Creates a new Timeline
     * that animates autoPlayProgress from its current value to 1.0 over
     * the remaining duration. When it reaches 1.0, the next page is shown.
     */
    private void startAutoplay(RXCarousel carousel) {
        Duration interval = carousel.getAutoPlayInterval();
        if (interval == null || interval.isUnknown()) {
            interval = RXCarousel.DEFAULT_AUTO_PLAY_INTERVAL;
        }
        if (interval.isIndefinite()) {
            // Never advances: no countdown runs.
            stopAutoplay(carousel);
            return;
        }
        if (interval.lessThan(MIN_AUTOPLAY_INTERVAL)) {
            interval = MIN_AUTOPLAY_INTERVAL;
        }

        // Only a paused countdown resumes from its progress; a new one starts
        // from 0, whatever a countdown stopped in this pulse wrote since.
        double currentProgress = autoPlayTimeline != null ? autoPlayProgressInternal.get() : 0.0;
        Duration remaining = interval.multiply(1.0 - currentProgress);

        if (remaining.lessThanOrEqualTo(Duration.ZERO)) {
            remaining = Duration.millis(1);
        }

        if (autoPlayTimeline != null) {
            autoPlayTimeline.stop();
        }

        autoPlayTimeline = new Timeline(
                new KeyFrame(Duration.ZERO,
                        new KeyValue(autoPlayProgressInternal, currentProgress)),
                new KeyFrame(remaining,
                        new KeyValue(autoPlayProgressInternal, 1.0))
        );
        autoPlayTimeline.setOnFinished(e -> {
            autoPlayProgressInternal.set(0);
            if (carousel.isAutoPlay() && treeShowing.get()) {
                carousel.next();
            }
        });
        autoPlayTimeline.play();
    }

    /**
     * Stops auto-play and resets progress to 0.
     */
    private void stopAutoplay(RXCarousel carousel) {
        if (autoPlayTimeline != null) {
            autoPlayTimeline.stop();
            autoPlayTimeline = null;
        }
        autoPlayProgressInternal.set(0);
    }

    /**
     * Pauses auto-play, keeping the current progress value.
     */
    private void pauseAutoplay() {
        if (autoPlayTimeline != null) {
            autoPlayTimeline.pause();
        }
    }

    // ==================== Placeholder ====================

    private void updatePlaceholder(RXCarousel carousel) {
        if (targetIndex() < 0) {
            showPlaceholder(carousel);
        } else {
            hidePlaceholder();
        }
    }

    private void showPlaceholder(RXCarousel carousel) {
        Node placeholderNode = carousel.getPlaceholder();
        if (placeholderNode == null) {
            placeholderNode = new Label(Translations.text("RXCarousel.placeholder"));
        }

        if (placeholderRegion == null) {
            placeholderRegion = new StackPane();
            placeholderRegion.getStyleClass().setAll("placeholder");
            getChildren().add(placeholderRegion);
        }
        placeholderRegion.getChildren().setAll(placeholderNode);
        placeholderRegion.setVisible(true);
        placeholderRegion.setManaged(true);

        pages.setVisible(false);
    }

    private void hidePlaceholder() {
        if (placeholderRegion != null) {
            placeholderRegion.setVisible(false);
            placeholderRegion.setManaged(false);
            placeholderRegion.getChildren().clear();
        }
        pages.setVisible(true);
    }

    // ==================== Dispose ====================

    /**
     * {@inheritDoc}
     */
    @Override
    protected void disposeSkin() {
        if (disposed) {
            return;
        }
        disposed = true;
        RXCarousel carousel = getSkinnable();
        if (!activated) {
            // Never installed: the animation and the navigator belong to the
            // installed skin.
            engine.dispose(null);
            return;
        }
        stopAutoplay(carousel);
        stopFade(prevButtonFade);
        stopFade(nextButtonFade);
        stopFade(navigatorFade);

        // Replaced or removed, the skin completes what it started, closes the
        // open page and evicts the cache; a replacement opens the selected
        // page again. The stop runs the animation's finish action; the
        // transition callbacks see this skin disposed and do nothing.
        if (leaving != null) {
            leaving.root.visibleProperty().removeListener(leavingVisibility);
        }
        engine.interrupt();
        transitioning = false;
        settlePending = false;
        leaving = null;
        playing = null;
        CarouselAccess.setTransitioning(carousel, false);
        for (Page page : pendingCached) {
            if (pageCache.get(page.index) == page) {
                fire(RXPageLifecycleEvent.CACHED, page, carousel);
            }
        }
        pendingCached.clear();
        finishPairs(carousel);

        List<Page> sorted = sortedPages();
        pageCache.clear();
        doomed.clear();
        shown = null;
        // The page nodes belong to the application: release them, or they
        // would keep this skin's wrappers reachable.
        for (Page page : sorted) {
            detach(page);
            page.root.getChildren().clear();
        }
        for (Page page : sorted) {
            fire(RXPageLifecycleEvent.EVICTED, page, carousel);
        }
        pages.getChildren().clear();

        if (navigatorNode != null) {
            navigatorNode.removeEventHandler(MouseEvent.MOUSE_CLICKED, navigatorFocusHandler);
            getChildren().remove(navigatorNode);
            navigatorNode = null;
        }
        // A navigator set during a page update and not created yet is not
        // this skin's to dispose.
        CarouselNavigator nav = installedNavigator;
        installedNavigator = null;
        if (nav != null) {
            nav.dispose();
        }
        getChildren().removeAll(pages, previousButton, nextButton);
        if (placeholderRegion != null) {
            placeholderRegion.getChildren().clear();
            getChildren().remove(placeholderRegion);
        }
        engine.dispose(carousel.getAnimation());
    }

    // Completes every started pair, then closes the open page: closing pages
    // get CLOSED, opening pages OPENED, and the open page CLOSING and CLOSED.
    private void finishPairs(RXCarousel carousel) {
        for (Page page : sortedPages()) {
            if (page.phase == Phase.CLOSING) {
                page.root.setVisible(false);
                fire(RXPageLifecycleEvent.CLOSED, page, carousel);
            }
        }
        for (Page page : sortedPages()) {
            if (page.phase == Phase.OPENING) {
                page.root.setVisible(true);
                fire(RXPageLifecycleEvent.OPENED, page, carousel);
            }
        }
        for (Page page : sortedPages()) {
            if (page.phase == Phase.OPENED) {
                fire(RXPageLifecycleEvent.CLOSING, page, carousel);
                page.root.setVisible(false);
                fire(RXPageLifecycleEvent.CLOSED, page, carousel);
            }
        }
    }

    private List<Page> sortedPages() {
        List<Page> sorted = new ArrayList<>(pageCache.values());
        sorted.sort(Comparator.comparingInt(page -> page.index));
        return sorted;
    }


    // ==================== Page ====================

    // Which of the opening and closing events a page has received since it
    // was cached or last closed.
    private enum Phase {
        CLOSED, OPENING, OPENED, CLOSING
    }

    // A cached page: the application's node inside a wrapper the skin owns.
    // Animations and the skin change the wrapper only, so the node keeps its
    // own visibility, opacity, transforms and effect. The page remembers the
    // factory that made it: once the carousel has another factory, it is
    // stale whatever happened in between.
    private static final class Page {

        final int index;
        final Node node;
        final Callback<Integer, Node> factory;
        final StackPane root = new StackPane();
        Phase phase = Phase.CLOSED;

        Page(int index, Node node, Callback<Integer, Node> factory) {
            this.index = index;
            this.node = node;
            this.factory = factory;
            root.getStyleClass().add("page");
        }

        // Moves the node into the wrapper; listeners of the node run here.
        void wrap() {
            root.getChildren().add(node);
        }
    }
}
