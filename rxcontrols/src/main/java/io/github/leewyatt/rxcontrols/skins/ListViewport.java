package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXListCell;
import io.github.leewyatt.rxcontrols.RXListSection;
import io.github.leewyatt.rxcontrols.RXListSectionHeaderCell;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.RXScrollAlignment;
import io.github.leewyatt.rxcontrols.RXSmoothScrollMode;
import io.github.leewyatt.rxcontrols.utils.RXMath;
import javafx.css.PseudoClass;
import javafx.event.EventTarget;
import javafx.scene.Node;
import javafx.scene.control.MultipleSelectionModel;
import javafx.util.Callback;

import java.util.ArrayList;
import java.util.List;

/**
 * Self-built virtualizing viewport for {@link RXListViewSkin}, the list-shaped
 * member of the {@link VirtualViewportBase} family: a single column, one item
 * per row. On top of the shell it adds an independent
 * section-header pool so the interleaved sequence of header rows and data rows
 * (described by the {@link ListRowPlan}) virtualizes by row.
 *
 * <p>The visual-row geometry is supplied by a {@link ListRowPlan} that the skin
 * builds (sections + resolved row / header heights); because the content height is
 * width-independent there is no two-pass column / scroll-bar interplay — this
 * viewport derives the bar straight from the plan. The visible item range and the
 * top section are reported back so the skin can publish the read-only metrics.
 *
 * @param <T> the item type
 */
final class ListViewport<T> extends VirtualViewportBase<T, RXListCell<T>> {

    // Sub-pixel threshold for the sticky header's :pinned state: it only elevates
    // once content has actually scrolled under it, not when a section rests at the top.
    private static final double STICKY_PINNED_EPSILON = 0.5;

    private static final PseudoClass PINNED_PSEUDO_CLASS = PseudoClass.getPseudoClass("pinned");

    // Up to this px difference a measured height matches the placed (cached / estimated)
    // one, so no correction is reported: unsnapped, smaller differences are not worth a
    // re-pack. Snapped, both heights are on the device grid and differ by whole device
    // pixels, a half pixel or less from a scale of 2 up, so any difference counts.
    private static final double MEASURE_EPSILON = 0.5;
    private static final double ON_GRID_EPSILON = 1.0e-6;

    /**
     * Receives a measured cell height for the variable-height path. Primitive
     * {@code int} / {@code double} to keep the hot measure loop free of boxing.
     */
    @FunctionalInterface
    interface HeightSink {
        void onMeasured(int index, double measuredHeight);
    }

    private final RXListView<T> control;

    private final List<RXListSectionHeaderCell> headerPool = new ArrayList<>();
    // The single pinned section header (sticky subheader). Created lazily only when
    // enabled, removed when disabled, recreated on a header-factory change. It lives
    // in the overlay layer (above content, below the scroll bar), so it never joins
    // the recycling pool.
    private RXListSectionHeaderCell stickyHeader;

    // Supplied by the skin (sections + resolved row height) as the geometry source
    // of truth; this viewport then decides the scroll bar from it.
    private ListRowPlan rowPlan;

    // Published to the skin after each pass (null when flat or empty).
    private RXListSection topSection;
    // The visual rows realized by the last pass (-1 when nothing is), for row-wise paging.
    private int visibleFirstRow = -1;
    private int visibleLastRow = -1;

    // The section whose header holds the skin's keyboard cursor, or -1. Drives the
    // header focus ring (in-flow headers and the sticky header alike).
    private int focusedHeaderSection = -1;

    // ==================== Variable-height measure / anchor ====================

    // Variable-height path only: when the gate is open, realized data cells are measured
    // and any changed height reported to the sink for the skin to re-pack. Both stay off
    // on the fixed-height fast path.
    private boolean measureGate;
    private HeightSink heightSink;

    // Anchor pin (variable-height only): the previously top-most visible item and its
    // on-screen offset, re-captured each fill and re-applied before the next reflow so the
    // view does not jump when an off-screen estimate is corrected to a real height.
    private int anchorIndex = -1;
    private double anchorOffset;

    ListViewport(RXListView<T> control) {
        this.control = control;
    }

    // ==================== Skin-facing API ====================

    /**
     * Installs the geometry plan for this pass. The skin builds it (sections +
     * resolved row height) as the single geometry source; this viewport derives
     * its scroll bar and visible window from it.
     *
     * @param plan the row plan, never {@code null}
     */
    void setRowPlan(ListRowPlan plan) {
        this.rowPlan = plan;
    }

    /**
     * Installs the sink that receives measured data-row heights on the variable-height
     * path. The skin records them into its height cache.
     *
     * @param heightSink the measure sink
     */
    void setHeightSink(HeightSink heightSink) {
        this.heightSink = heightSink;
    }

    /**
     * Opens or closes the measure gate. The skin opens it for the variable-height path
     * (so realized cells are measured) and closes it for the fixed-height fast path.
     *
     * @param measureGate whether to measure realized cells
     */
    void setMeasureGate(boolean measureGate) {
        this.measureGate = measureGate;
    }

    /**
     * Drops the anchor pin so the next fill re-pins fresh. The skin calls this on an
     * items-list change, whose index shifts would otherwise make the pin re-target a
     * different item and jump the scroll.
     */
    void resetAnchor() {
        anchorIndex = -1;
        anchorOffset = 0.0;
    }

    /**
     * The section at the top of the viewport after the most recent pass, or
     * {@code null} when the view is flat or empty.
     *
     * @return the top section, or {@code null}
     */
    RXListSection getTopSection() {
        return topSection;
    }

    /**
     * The first visual row realized by the most recent pass (header rows included).
     *
     * @return the first realized visual row, or {@code -1} when nothing is realized
     */
    int getVisibleFirstRow() {
        return visibleFirstRow;
    }

    /**
     * The last visual row realized by the most recent pass (header rows included).
     *
     * @return the last realized visual row, or {@code -1} when nothing is realized
     */
    int getVisibleLastRow() {
        return visibleLastRow;
    }

    /**
     * Moves the header focus ring to the given section's header (in-flow or sticky),
     * without a relayout.
     *
     * @param sectionIndex the section whose header holds the keyboard cursor, or
     *                     {@code -1} for none
     */
    void setFocusedHeaderSection(int sectionIndex) {
        if (focusedHeaderSection == sectionIndex) {
            return;
        }
        focusedHeaderSection = sectionIndex;
        for (RXListSectionHeaderCell header : headerPool) {
            syncHeaderFocus(header);
        }
        if (stickyHeader != null) {
            syncHeaderFocus(stickyHeader);
        }
    }

    /**
     * The realized header of the given section: the sticky header while it shows the
     * section, else the section's in-flow header row.
     *
     * @param sectionIndex the section index
     * @return the realized header, or {@code null} when the section's header has no cell
     */
    RXListSectionHeaderCell realizedHeader(int sectionIndex) {
        if (stickyHeader != null && stickyHeader.isVisible() && isHeaderOf(stickyHeader, sectionIndex)) {
            return stickyHeader;
        }
        for (RXListSectionHeaderCell header : headerPool) {
            if (header.isVisible() && isHeaderOf(header, sectionIndex)) {
                return header;
            }
        }
        return null;
    }

    private static boolean isHeaderOf(RXListSectionHeaderCell header, int sectionIndex) {
        RXListSection section = header.getItem();
        return section != null && section.sectionIndex() == sectionIndex;
    }

    /**
     * Scrolls the minimum distance that fully shows the given section's header —
     * the keyboard cursor's scroll when it rests on a header. While the sticky header
     * pins that section, the sticky is its header: only the push-up by the next
     * section's header can hide part of it, so the scroll just backs off that push
     * instead of jumping to the section's in-flow header row at the section start.
     *
     * @param sectionIndex the section index
     * @return {@code true} if the request was applied; {@code false} when the
     *         viewport has no height yet, so the caller should keep it pending
     */
    boolean scrollToSectionHeader(int sectionIndex) {
        double viewportHeight = getHeight();
        if (viewportHeight <= 0.0) {
            return false;
        }
        ListRowPlan plan = rowPlan;
        if (plan == null || plan.totalVisualRows() == 0 || sectionIndex < 0 || sectionIndex >= plan.sectionCount()) {
            return true;
        }
        double stickyH = stickyOverlayHeight(plan);
        boolean pinned = stickyH > 0.0 && plan.sectionIndexAt(scrollY) == sectionIndex;
        if (!pinned) {
            return scrollToSectionIndex(sectionIndex, RXScrollAlignment.NEAREST);
        }
        if (sectionIndex + 1 < plan.sectionCount()) {
            double nextTop = plan.sectionTop(sectionIndex + 1);
            if (nextTop - scrollY < stickyH) {
                double maxScroll = maxScrollFor(plan.contentHeight(), viewportHeight);
                stopSmoothScrolling();
                setVerticalScrollOffset(RXMath.clamp(nextTop - stickyH, 0.0, maxScroll));
                requestLayout();
            }
        }
        return true;
    }

    /**
     * The realized section header (in-flow or sticky) under the given event target,
     * or {@code null} when the target is not inside a bound header of this viewport.
     *
     * @param target the event target (typically {@code MouseEvent.getTarget()})
     * @return the hit header, or {@code null}
     */
    RXListSectionHeaderCell headerAt(EventTarget target) {
        Node node = target instanceof Node ? (Node) target : null;
        while (node != null && node != this) {
            if (node instanceof RXListSectionHeaderCell header) {
                boolean own = node == stickyHeader || headerPool.contains(header);
                return own && header.getItem() != null ? header : null;
            }
            node = node.getParent();
        }
        return null;
    }

    /**
     * Scrolls so the row holding {@code index} lands per {@code alignment}, using
     * the current row plan so it is correct even before this pass's
     * {@link #layoutChildren()} runs (the pending-scroll path). An item hidden in a
     * collapsed section has no row; its section's header row is the target instead.
     *
     * @param index     a valid item index
     * @param alignment where the target row should land
     * @return {@code true} if the request was applied; {@code false} when the
     *         viewport has no height yet, so the caller should keep it pending
     */
    boolean scrollToIndex(int index, RXScrollAlignment alignment) {
        double viewportHeight = getHeight();
        if (viewportHeight <= 0.0) {
            // Geometry is not known yet; leave the request armed for a sized pass.
            return false;
        }
        ListRowPlan plan = rowPlan;
        if (plan == null || plan.totalVisualRows() == 0) {
            return true;
        }
        // Clamp defensively (the variable-height plan indexes per-item arrays directly);
        // the sole caller already clamps, but this keeps the method safe on its own.
        int clamped = RXMath.clamp(index, 0, plan.itemCount() - 1);
        int visualRow = plan.visualRowOfItem(clamped);
        if (visualRow < 0) {
            // The item is hidden in a collapsed section; its header row stands in for it.
            return scrollToSectionIndex(plan.sectionIndexOfItem(clamped), alignment);
        }
        ListRowPlan.RowInfo info = plan.rowInfo(visualRow);
        double maxScroll = maxScrollFor(plan.contentHeight(), viewportHeight);
        // Land the item within the area below an active sticky header instead of under it.
        double target = targetScrollFor(info.top(), info.height(), viewportHeight,
                stickyOverlayHeight(plan), alignment);
        stopSmoothScrolling();
        setVerticalScrollOffset(RXMath.clamp(target, 0.0, maxScroll));
        requestLayout();
        return true;
    }

    /**
     * Scrolls so the section's first visual row lands per {@code alignment}. When
     * headers are shown that first row is the header; otherwise it is the first
     * data row of the section.
     *
     * @param sectionIndex the section index
     * @param alignment    where the target row should land
     * @return {@code true} if the request was applied; {@code false} when the
     *         viewport has no height yet, so the caller should keep it pending
     */
    boolean scrollToSectionIndex(int sectionIndex, RXScrollAlignment alignment) {
        double viewportHeight = getHeight();
        if (viewportHeight <= 0.0) {
            return false;
        }
        ListRowPlan plan = rowPlan;
        if (plan == null || plan.totalVisualRows() == 0) {
            return true;
        }
        int visualRow = plan.visualRowOfSection(sectionIndex);
        if (visualRow < 0) {
            return true;
        }
        ListRowPlan.RowInfo info = plan.rowInfo(visualRow);
        double maxScroll = maxScrollFor(plan.contentHeight(), viewportHeight);
        double target = targetScrollFor(info.top(), info.height(), viewportHeight, alignment);
        stopSmoothScrolling();
        setVerticalScrollOffset(RXMath.clamp(target, 0.0, maxScroll));
        requestLayout();
        return true;
    }

    /**
     * Moves the scroll offset to a target the skin computed for a reflow it anchors
     * itself (a section collapsed or expanded), against the current plan. The
     * variable-height anchor pin is suppressed for the next pass even when the
     * offset does not change: its anchor item may sit below the toggled section and
     * would drag the view along with it. An in-flight smooth scroll is shifted by the
     * same correction rather than stopped, like the anchor pin does.
     *
     * @param target the desired scroll offset, clamped to the scrollable range
     */
    void applyReflowScroll(double target) {
        ListRowPlan plan = rowPlan;
        double viewportHeight = getHeight();
        if (plan == null || viewportHeight <= 0.0) {
            return;
        }
        double maxScroll = maxScrollFor(plan.contentHeight(), viewportHeight);
        double corrected = RXMath.clamp(target, 0.0, maxScroll);
        double correction = corrected - scrollY;
        explicitScrollPending = true;
        if (correction != 0.0) {
            scrollY = corrected;
            shiftSmoothScrollBy(correction);
        }
        requestLayout();
    }

    /**
     * Applies a relative pixel scroll against the current plan's fresh content
     * height so it is correct on the pending-scroll path (before this pass's
     * {@link #layoutChildren()} runs).
     *
     * @param deltaY the signed pixel delta (positive scrolls down)
     * @return {@code true} if the request was applied (so the caller can clear it);
     *         {@code false} when the viewport has no height yet, so the caller
     *         should keep it pending
     */
    @Override
    protected boolean scrollByPixels(double deltaY) {
        if (getHeight() <= 0.0) {
            return false;
        }
        if (rowPlan != null && rowPlan.totalVisualRows() > 0) {
            double target = RXMath.clamp(scrollY + deltaY, 0.0, computeMaxVerticalScrollOffset());
            if (target != scrollY) {
                stopSmoothScrolling();
                setVerticalScrollOffset(target);
            }
        }
        return true;
    }

    /**
     * Adds or removes the pinned sticky header in response to the control's
     * {@code stickySectionHeader} property; the skin wires its listener and an
     * initial sync to this.
     *
     * @param enabled whether sticky headers are enabled
     */
    void setStickyEnabled(boolean enabled) {
        // The node is built lazily on the first pass where the sticky is actually
        // active (layoutStickyHeader -> ensureStickyHeader), so a flat list — the
        // default, with stickySectionHeader == true — never allocates one. Only the
        // disable path acts here, dropping any node a prior grouped pass created.
        // (Unlike TileViewport, the list has no marquee overlay, so there is no
        // z-order reason to create it eagerly.)
        if (!enabled && stickyHeader != null) {
            getChildren().remove(stickyHeader);
            stickyHeader = null;
        }
        requestLayout();
    }

    /**
     * Discards the section-header pool; used when the section-header factory
     * changes. Each discarded header is parked first, so it receives the empty
     * update. A normal layout repopulates the pool.
     */
    void recreateHeaders() {
        parkHeadersFrom(0);
        parkStickyHeader();
        content.getChildren().removeAll(headerPool);
        headerPool.clear();
        // Drop the sticky too; the next layout rebuilds it with the new factory.
        if (stickyHeader != null) {
            getChildren().remove(stickyHeader);
            stickyHeader = null;
        }
        requestLayout();
    }

    @Override
    protected void dispose() {
        content.getChildren().removeAll(headerPool);
        headerPool.clear();
        if (stickyHeader != null) {
            getChildren().remove(stickyHeader);
            stickyHeader = null;
        }
        super.dispose();
    }

    // ==================== Layout ====================

    @Override
    protected void layoutChildren() {
        double w = getWidth();
        double h = getHeight();
        syncViewportClip(w, h);

        ListRowPlan plan = rowPlan;
        if (w <= 0.0 || h <= 0.0 || plan == null) {
            resetToEmptyState(0.0, 0.0, false);
            return;
        }
        if (plan.totalVisualRows() == 0) {
            resetToEmptyState(w, h, true);
            return;
        }

        double contentHeight = plan.contentHeight();
        double maxScroll = maxScrollFor(contentHeight, h);
        cachedMaxScroll = maxScroll;

        // Anchor pin (variable-height only): keep the previously top-most visible item at
        // its old screen offset across a reflow (an off-screen estimate corrected to a real
        // height shifts the prefix sum). Skipped right after an explicit scroll (wheel, bar
        // drag, scrollTo / scrollBy). Self-correcting: a no-op when the geometry is unchanged.
        if (plan.variable() && !explicitScrollPending && anchorIndex >= 0 && anchorIndex < plan.itemCount()) {
            double anchorTop = plan.itemTop(anchorIndex);
            if (anchorTop >= 0.0) {
                double corrected = RXMath.clamp(anchorTop - anchorOffset, 0.0, maxScroll);
                double correction = corrected - scrollY;
                scrollY = corrected;
                shiftSmoothScrollBy(correction);
            }
        }
        explicitScrollPending = false;
        scrollY = RXMath.clamp(scrollY, 0.0, maxScroll);

        double barBreadth = configureAndPositionScrollBar(maxScroll, w, h);
        double contentWidth = Math.max(0.0, w - barBreadth);
        layoutContentLayer(contentWidth, h);

        int first = plan.firstVisualRowAt(scrollY);
        int last = plan.firstVisualRowAt(scrollY + h - 1.0);
        int maxRow = plan.totalVisualRows() - 1;
        if (last > maxRow) {
            last = maxRow;
        }
        if (last < first) {
            last = first;
        }

        topSection = plan.sectionOf(first);
        visibleFirstRow = first;
        visibleLastRow = last;
        fillVisibleRows(plan, first, last, contentWidth);
        layoutStickyHeader(plan, contentWidth);
    }

    private void fillVisibleRows(ListRowPlan plan, int first, int last, double contentWidth) {
        boolean variable = plan.variable();
        // Fixed mode: every data row is the uniform height; variable mode reads each row's
        // height from the plan's prefix sum. The plan's heights are snapped already, and
        // the rows below are placed by them: snapped again, JavaFX can ceil a height on the
        // grid a device pixel taller, over the next row.
        double uniformRowHeight = variable ? 0.0 : plan.rowHeight();
        // When the sticky overlay is active it is the sole renderer of the top
        // section's header, so the in-flow copy of that header row is skipped here.
        boolean stickyActive = isStickyHeaderActive(plan);
        int cellCursor = 0;
        int headerCursor = 0;
        int firstItem = -1;
        int lastItem = -1;
        int anchorCandidate = -1;
        double anchorCandidateTop = 0.0;
        for (int visualRow = first; visualRow <= last; visualRow++) {
            ListRowPlan.RowInfo info = plan.rowInfo(visualRow);
            double rowTop = snapPositionY(info.top() - scrollY);
            if (info.header()) {
                if (stickyActive && info.section().sectionIndex() == topSection.sectionIndex()) {
                    continue;
                }
                RXListSectionHeaderCell header = acquireHeader(headerCursor++);
                String oldStyle = header.getStyle();
                // State first, so a custom updateItem can read it while rendering.
                syncHeaderExpansion(header, plan, info.section());
                header.updateSection(info.section());
                syncHeaderFocus(header);
                header.setVisible(true);
                applyCssAfterCellUpdate(header, oldStyle);
                header.resizeRelocate(snapPositionX(0.0), rowTop, contentWidth, info.height());
            } else {
                int itemIndex = info.itemIndex();
                if (firstItem < 0) {
                    firstItem = itemIndex;
                    // The first (top-most) visible data row is the anchor: pin its
                    // content-space top so a reflow keeps it on screen.
                    anchorCandidate = itemIndex;
                    anchorCandidateTop = info.top();
                }
                lastItem = itemIndex;
                double cellHeight = variable ? info.height() : uniformRowHeight;
                RXListCell<T> cell = acquireCell(cellCursor++);
                String oldStyle = cell.getStyle();
                cell.updateIndex(itemIndex);
                cell.setVisible(true);
                applyCellState(cell, itemIndex);
                applyCssAfterCellUpdate(cell, oldStyle);
                cell.resizeRelocate(snapPositionX(0.0), rowTop, contentWidth, cellHeight);
                if (variable) {
                    measureCell(cell, itemIndex, contentWidth, info.height());
                }
            }
        }
        parkCellsFrom(cellCursor);
        parkHeadersFrom(headerCursor);
        visibleFirstIndex = firstItem;
        visibleLastIndex = lastItem;
        anchorIndex = anchorCandidate;
        anchorOffset = anchorCandidate >= 0 ? anchorCandidateTop - scrollY : 0.0;
    }

    // Variable-height path: measure the realized cell's real pref height at its content
    // width and, when it differs from the placed (cached / estimated) height, report the
    // correction so the skin's height cache can re-pack on the next converge iteration.
    private void measureCell(RXListCell<T> cell, int itemIndex, double width, double placedHeight) {
        if (!measureGate || heightSink == null) {
            return;
        }
        // A custom cell may switch a style class (padding / font / wrap) in updateItem
        // without dirtying layout, which the inline-style check does not catch; force CSS
        // now (cheap when already clean) so the measured height is not stale.
        if (cell.getScene() != null) {
            cell.applyCss();
        }
        // Reports the content's own height; the skin snaps what it stores each time it
        // lays the cells out, so a snapToPixel or render scale change needs no new
        // measurement. A height reported snapped would stay on the grid it was measured
        // on, and once snapping is off this check skips a difference under half a pixel.
        double content = cell.prefHeight(width);
        double tolerance = isSnapToPixel() ? ON_GRID_EPSILON : MEASURE_EPSILON;
        if (Math.abs(snapSizeY(content) - placedHeight) > tolerance) {
            heightSink.onMeasured(itemIndex, content);
        }
    }

    @Override
    protected void clearVisibleMetrics() {
        super.clearVisibleMetrics();
        topSection = null;
        visibleFirstRow = -1;
        visibleLastRow = -1;
        anchorIndex = -1;
        anchorOffset = 0.0;
    }

    @Override
    protected void parkAllRealized() {
        parkCellsFrom(0);
        parkHeadersFrom(0);
        parkStickyHeader();
    }

    // ==================== Sticky section header ====================

    // Single creation entry. The sticky shares the section-header factory and style
    // class but adds a 'sticky' class so tests / CSS can target it; pickOnBounds
    // makes the whole strip block clicks from reaching the cells scrolled under it.
    private void ensureStickyHeader() {
        if (stickyHeader == null) {
            stickyHeader = createHeader();
            stickyHeader.getStyleClass().add("sticky");
            stickyHeader.setPickOnBounds(true);
            addOverlay(stickyHeader);
        }
    }

    // The single gate shared by the fill skip (fillVisibleRows) and the sticky
    // placement so the two never disagree (no "skipped the in-flow header but the
    // sticky did not show" hole).
    private boolean isStickyHeaderActive(ListRowPlan plan) {
        return control.isStickySectionHeader()
                && plan != null && plan.headersShown()
                && plan.totalVisualRows() > 0 && topSection != null;
    }

    // The height the sticky overlay occupies at the top after a scroll (0 when it
    // will not be shown). Used by item scroll-to so the target lands below the
    // pinned header. Deliberately independent of the current topSection (which is
    // stale on the pending-scroll path) — only whether the sticky will be shown.
    private double stickyOverlayHeight(ListRowPlan plan) {
        return control.isStickySectionHeader() && plan.headersShown()
                ? plan.headerHeight() : 0.0;
    }

    private void layoutStickyHeader(ListRowPlan plan, double contentWidth) {
        if (!isStickyHeaderActive(plan)) {
            parkStickyHeader();
            return;
        }
        ensureStickyHeader();
        double stickyH = plan.headerHeight();
        int topIndex = topSection.sectionIndex();

        // Handoff: once the next section's header rises into the [0, stickyH] band it
        // pushes the pinned header up; before that the pinned header rests at the top.
        double stickyY = 0.0;
        if (topIndex + 1 < plan.sectionCount()) {
            double nextY = plan.sectionTop(topIndex + 1) - scrollY;
            if (nextY < stickyH) {
                stickyY = nextY - stickyH;
            }
        }

        // Re-bind only when the pinned section actually changes; the sticky usually
        // shows the same section across many scroll frames, so this skips a per-frame
        // updateItem on the (possibly heavy) factory cell. Section records are fresh
        // instances after a recompute, so reference inequality is the right signal.
        // The expansion state and focus ring are synced every pass: a toggle changes
        // them without changing the section. A state change also re-binds, so a
        // custom header that renders from isExpanded() is not left stale.
        boolean wasCollapsible = stickyHeader.isCollapsible();
        boolean wasExpanded = stickyHeader.isExpanded();
        syncHeaderExpansion(stickyHeader, plan, topSection);
        boolean stateChanged = wasCollapsible != stickyHeader.isCollapsible()
                || wasExpanded != stickyHeader.isExpanded();
        if (stickyHeader.getItem() != topSection || stateChanged) {
            String oldStyle = stickyHeader.getStyle();
            stickyHeader.updateSection(topSection);
            applyCssAfterCellUpdate(stickyHeader, oldStyle);
        }
        syncHeaderFocus(stickyHeader);
        stickyHeader.setVisible(true);
        stickyHeader.resizeRelocate(snapPositionX(0.0), snapPositionY(stickyY), contentWidth, stickyH);

        boolean pinned = scrollY > plan.sectionTop(topIndex) + STICKY_PINNED_EPSILON;
        stickyHeader.pseudoClassStateChanged(PINNED_PSEUDO_CLASS, pinned);
    }

    private void parkStickyHeader() {
        if (stickyHeader == null) {
            return;
        }
        if (stickyHeader.isVisible() || stickyHeader.getItem() != null) {
            stickyHeader.setVisible(false);
            resetHeaderState(stickyHeader);
            stickyHeader.updateSection(null);
        }
        stickyHeader.pseudoClassStateChanged(PINNED_PSEUDO_CLASS, false);
    }

    // ==================== Header state ====================

    private void syncHeaderExpansion(RXListSectionHeaderCell header, ListRowPlan plan, RXListSection section) {
        header.updateExpansion(control.isCollapsibleSections(), !plan.sectionCollapsed(section.sectionIndex()));
    }

    private void syncHeaderFocus(RXListSectionHeaderCell header) {
        RXListSection section = header.getItem();
        header.updateListFocus(section != null && section.sectionIndex() == focusedHeaderSection);
    }

    // A parked header carries no state into its next binding (or into a screen reader).
    private static void resetHeaderState(RXListSectionHeaderCell header) {
        header.updateExpansion(false, true);
        header.updateListFocus(false);
    }

    // ==================== Header pool ====================

    private RXListSectionHeaderCell acquireHeader(int slotIndex) {
        while (headerPool.size() <= slotIndex) {
            RXListSectionHeaderCell header = createHeader();
            headerPool.add(header);
            content.getChildren().add(header);
        }
        return headerPool.get(slotIndex);
    }

    private void parkHeadersFrom(int from) {
        for (int i = from; i < headerPool.size(); i++) {
            RXListSectionHeaderCell header = headerPool.get(i);
            if (header.isVisible() || header.getItem() != null) {
                header.setVisible(false);
                resetHeaderState(header);
                header.updateSection(null);
            }
        }
    }

    private RXListSectionHeaderCell createHeader() {
        Callback<RXListView<T>, RXListSectionHeaderCell> factory = control.getSectionHeaderFactory();
        RXListSectionHeaderCell header = factory != null ? factory.call(control) : createDefaultHeader();
        header.updateListView(control);
        header.setManaged(false);
        return header;
    }

    private RXListSectionHeaderCell createDefaultHeader() {
        return new RXListSectionHeaderCell() {
            @Override
            protected void updateItem(RXListSection section, boolean empty) {
                super.updateItem(section, empty);
                if (!empty && section != null) {
                    setText(section.key() == null ? "" : String.valueOf(section.key()));
                }
            }
        };
    }

    // ==================== Geometry hooks ====================

    @Override
    protected double unitScrollIncrement() {
        // The base only asks for this past the plan / empty guards, so rowPlan is
        // non-null at every current call site; the fallback keeps the contract (a
        // positive increment) for any future caller on the not-sized path.
        ListRowPlan plan = rowPlan;
        if (plan != null && plan.variable()) {
            // Variable rows have no single height; step by the estimate (always positive)
            // so the wheel / arrow increment is independent of which rows are measured.
            return RXListViewSkin.estimatedCellSizeOrDefault(control);
        }
        return plan != null ? plan.rowHeight() : RXListView.DEFAULT_FIXED_CELL_SIZE;
    }

    private double maxScrollFor(double contentHeight, double viewportHeight) {
        double overflow = Math.max(0.0, contentHeight - viewportHeight);
        // Summing snapped rows can put an exactly fitting last edge several ULPs past the viewport.
        if (overflow > 0.0 && isSnapToPixel()
                && snapPositionY(contentHeight) - viewportHeight <= Math.ulp(viewportHeight)) {
            return 0.0;
        }
        return overflow;
    }

    @Override
    protected double computeMaxVerticalScrollOffset() {
        double viewportHeight = getHeight();
        ListRowPlan plan = rowPlan;
        if (viewportHeight <= 0.0 || plan == null || plan.totalVisualRows() == 0) {
            return cachedMaxScroll;
        }
        return maxScrollFor(plan.contentHeight(), viewportHeight);
    }

    @Override
    protected boolean smoothScrollingEnabled() {
        return control.isSmoothScrolling();
    }

    @Override
    protected RXSmoothScrollMode smoothScrollMode() {
        return control.getSmoothScrollMode();
    }

    @Override
    protected double wheelMultiplier() {
        return control.getWheelMultiplier();
    }

    @Override
    protected boolean isOwnCell(Node node) {
        return node instanceof RXListCell;
    }

    @Override
    protected void applyCellState(RXListCell<T> cell, int index) {
        MultipleSelectionModel<T> selectionModel = control.getSelectionModel();
        cell.updateSelected(selectionModel != null && selectionModel.isSelected(index));
        // The keyboard focus ring tracks the focused index regardless of whether the
        // control currently owns scene focus (the list keeps its cursor position).
        cell.updateListFocus(focusModel != null && focusModel.getFocusedIndex() == index);
    }

    @Override
    protected RXListCell<T> createCell() {
        Callback<RXListView<T>, RXListCell<T>> factory = control.getCellFactory();
        RXListCell<T> cell = factory != null ? factory.call(control) : createDefaultCell();
        cell.updateListView(control);
        cell.setManaged(false);
        return cell;
    }

    private RXListCell<T> createDefaultCell() {
        // The default rendering lives in the default factory (mirroring ListViewSkin's
        // default cell), not in the RXListCell base class: a bare cell renders nothing.
        return new RXListCell<>() {
            @Override
            protected void updateItem(T item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setText(null);
                    setGraphic(null);
                } else {
                    setText(primaryText(item));
                }
            }
        };
    }
}
