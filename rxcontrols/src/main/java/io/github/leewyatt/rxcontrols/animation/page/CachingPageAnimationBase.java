package io.github.leewyatt.rxcontrols.animation.page;

import javafx.scene.CacheHint;
import javafx.scene.Node;

import java.util.ArrayList;
import java.util.List;

/**
 * Base class for page animations that scale or rotate the page nodes themselves.
 *
 * <p>A page whose scale or rotation changes on every frame is redrawn in full
 * on every frame, and its text is rasterized again each time. While
 * {@link #isPageCache() pageCache} is on, the animation draws such a page into
 * a bitmap once and moves that bitmap for the rest of the transition, which
 * keeps pages with a lot of content smooth. The pages get their own
 * {@code cache} and {@code cacheHint} values back when the transition ends.</p>
 *
 * <p>Text can look slightly soft while a cached page moves, more so when the
 * animation enlarges the page. Call {@code setPageCache(false)} to draw the
 * live page on every frame instead.</p>
 *
 * <p>Subclasses call {@link #beginPageCache(Node...)} in
 * {@code getAnimation} and {@link #endPageCache()} in their finish action.</p>
 */
public abstract class CachingPageAnimationBase extends PageAnimationBase {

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
     * nothing more when {@code pageCache} is off.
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
            if (page == null || isCached(page)) {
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
