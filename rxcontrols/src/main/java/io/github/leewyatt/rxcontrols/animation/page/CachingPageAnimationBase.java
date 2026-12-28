package io.github.leewyatt.rxcontrols.animation.page;

import javafx.geometry.Point2D;
import javafx.scene.CacheHint;
import javafx.scene.Node;
import javafx.scene.Parent;

import java.util.ArrayList;
import java.util.List;

/**
 * Base class for page animations that scale or rotate the page nodes themselves.
 *
 * <p>A page whose scale or rotation changes on every frame is redrawn in full
 * on every frame, and its text is rasterized again each time. While
 * {@link #isPageCache() pageCache} is on, the animation asks JavaFX to draw
 * such a page into a bitmap and to move that bitmap for the rest of the
 * transition, which keeps pages with a lot of content smooth. The animation
 * sets {@code cache} and {@code cacheHint} of these pages, so neither may be
 * bound, and gives the pages their own values back when the transition
 * ends.</p>
 *
 * <p>JavaFX draws the bitmap again whenever the content of the page changes.
 * A page that keeps changing therefore gains less. Because the bitmap grows
 * with the page, an animation that enlarges such a page many times can even
 * play less smoothly than without the cache.</p>
 *
 * <p>Text can look slightly soft while a cached page moves, more so when the
 * animation enlarges the page. Call {@code setPageCache(false)} to have the
 * animation leave the cache settings of the pages alone. A page whose parents
 * scale it by different factors on the two axes when the transition starts is
 * not cached.</p>
 *
 * <p>Subclasses call {@link #beginPageCache(Node...)} in
 * {@code getAnimation} and {@link #endPageCache()} in their finish action.</p>
 */
public abstract class CachingPageAnimationBase extends PageAnimationBase {

    private static final double UNEVEN_SCALE_TOLERANCE = 0.001;

    private final List<CachedPage> cachedPages = new ArrayList<>();

    /**
     * Constructor for subclasses to call.
     */
    protected CachingPageAnimationBase() {
    }

    // ==================== Page cache ====================

    private boolean pageCache = true;

    /**
     * Returns whether the pages are drawn from a bitmap cache while the
     * transition plays.
     *
     * @return {@code true} if the pages are cached during a transition
     */
    public boolean isPageCache() {
        return pageCache;
    }

    /**
     * Sets whether the pages are drawn from a bitmap cache while the transition
     * plays. Default is {@code true}. A change applies from the next transition.
     *
     * @param pageCache {@code true} to cache the pages during a transition
     */
    public void setPageCache(boolean pageCache) {
        this.pageCache = pageCache;
    }

    /**
     * Turns the bitmap cache on for the given pages, with
     * {@link CacheHint#SPEED} so that the bitmap stays valid while the page is
     * scaled or rotated. Ends the cache of the previous transition first. Does
     * nothing more when {@code pageCache} is off, and skips a page whose
     * parents scale it by different factors on the two axes at this moment.
     *
     * <p>JavaFX draws a cached page with the wrong height when the page is
     * scaled by different factors on its two axes and one of them enlarges it.
     * Pass a page that the animation scales unevenly only while nothing, the
     * animation and the parents of the page included, scales it above its own
     * size.</p>
     *
     * @param pages the pages this transition scales or rotates; {@code null}
     *              entries are skipped
     */
    protected void beginPageCache(Node... pages) {
        endPageCache();
        if (!pageCache) {
            return;
        }
        for (Node page : pages) {
            if (page == null || isCached(page) || !isScaledEvenly(page)) {
                continue;
            }
            cachedPages.add(new CachedPage(page, page.isCache(), page.getCacheHint()));
            page.setCache(true);
            page.setCacheHint(CacheHint.SPEED);
        }
    }

    /**
     * Gives the pages of the last {@link #beginPageCache(Node...)} call their
     * own {@code cache} and {@code cacheHint} values back. Does nothing when
     * no page is cached.
     */
    protected void endPageCache() {
        for (CachedPage cached : cachedPages) {
            cached.page().setCache(cached.cache());
            cached.page().setCacheHint(cached.cacheHint());
        }
        cachedPages.clear();
    }

    private boolean isCached(Node page) {
        for (CachedPage cached : cachedPages) {
            if (cached.page() == page) {
                return true;
            }
        }
        return false;
    }

    // JavaFX renders the bitmap of a node cached with a scale hint with one
    // scale factor for both axes, but stretches it back with a factor per
    // axis, so the node comes out with the wrong height whenever the two
    // factors differ. Parents that scale the two axes differently make them
    // differ.
    private static boolean isScaledEvenly(Node page) {
        Parent parent = page.getParent();
        if (parent == null) {
            return true;
        }
        Point2D origin = parent.localToScene(0, 0);
        double scaleX = origin.distance(parent.localToScene(1, 0));
        double scaleY = origin.distance(parent.localToScene(0, 1));
        return Math.abs(scaleX - scaleY) <= UNEVEN_SCALE_TOLERANCE * Math.max(scaleX, scaleY);
    }

    // ==================== Lifecycle ====================

    /**
     * Ends the page cache. Subclasses that override this method call
     * {@code super.clearEffects(context)}.
     */
    @Override
    public void clearEffects(TransitionContext context) {
        super.clearEffects(context);
        endPageCache();
    }

    /** {@inheritDoc} */
    @Override
    public void dispose() {
        endPageCache();
        super.dispose();
    }

    /** A page with the cache settings it had before the transition. */
    private record CachedPage(Node page, boolean cache, CacheHint cacheHint) {
    }
}
