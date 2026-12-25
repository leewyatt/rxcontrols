package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXRipplePane;
import io.github.leewyatt.rxcontrols.RXSmoothScrollOptions;
import io.github.leewyatt.rxcontrols.RXTab;
import io.github.leewyatt.rxcontrols.RXTabEvent;
import io.github.leewyatt.rxcontrols.RXTabPane;
import io.github.leewyatt.rxcontrols.RXScrollAxis;
import io.github.leewyatt.rxcontrols.RXScrollBoundaryPolicy;
import io.github.leewyatt.rxcontrols.RXSmoothScrollMode;
import io.github.leewyatt.rxcontrols.animation.page.PageAnimation;
import io.github.leewyatt.rxcontrols.animation.page.TransitionContext;
import io.github.leewyatt.rxcontrols.animation.page.TransitionDirection;
import io.github.leewyatt.rxcontrols.internal.PixelGrid;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.internal.smooth.SmoothScrollEngine;
import io.github.leewyatt.rxcontrols.internal.smooth.SmoothScrollable;
import io.github.leewyatt.rxcontrols.internal.transition.PageTransitionEngine;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.value.ChangeListener;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Side;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Default skin for {@link RXTabPane}. Builds a {@code .header} strip that holds one
 * cell per tab and the sliding {@code .indicator}, and a {@code .content} region
 * that hosts the selected tab's page.
 *
 * <p>Only the selected tab's content is attached to the content region, so the
 * pane's preferred size follows the current page.</p>
 *
 * <p>The tab that holds the keyboard focus carries {@code :focused}; it is marked
 * unless the focus came from a click and no key has been pressed since: the skin
 * sets the {@code :focus-shown} pseudo-class on the pane while the mark shows.</p>
 */
public class RXTabPaneSkin extends RXSkinBase<RXTabPane> {

    // ==================== Pseudo-classes ====================

    private static final PseudoClass SELECTED_PSEUDO = PseudoClass.getPseudoClass("selected");
    private static final PseudoClass HAS_TEXT_PSEUDO = PseudoClass.getPseudoClass("has-text");
    private static final PseudoClass FIRST_PSEUDO = PseudoClass.getPseudoClass("first");
    private static final PseudoClass LAST_PSEUDO = PseudoClass.getPseudoClass("last");
    // Set on the cell that holds the roving keyboard focus, following the ListCell
    // convention (cells are never real focus owners, so this pseudo-class has a
    // single writer). The theme draws the ring only while :focus-shown is on.
    private static final PseudoClass FOCUSED_PSEUDO = PseudoClass.getPseudoClass("focused");

    // ==================== Constants ====================

    private static final String TAB_STYLE_CLASS = "tab";
    private static final String RIPPLE_PANE_STYLE_CLASS = "rx-ripple-pane";
    private static final double DEFAULT_HEADER_MIN_HEIGHT = 48.0;
    private static final double GEOMETRY_EPSILON = 0.5;
    /** Floor width for a scroll button when CSS has not yet supplied a preferred size. */
    private static final double MIN_SCROLL_BUTTON_WIDTH = 24.0;
    /** A content transition is a two-page swap (outgoing + incoming). */
    private static final int CONTENT_PAGE_COUNT = 2;

    /** Symmetric ease-in-out matching the Material standard-easing curve. */
    private static final Interpolator SLIDE_EASING = Interpolator.SPLINE(0.4, 0.0, 0.2, 1.0);

    // ==================== Nodes ====================

    private final TabHeaderArea header = new TabHeaderArea();
    private final StackPane content = new StackPane();
    private final Region indicator = new Region();
    private final List<TabHeaderCell> cells = new ArrayList<>();
    private final RXButton previousButton = createScrollButton("previous-button");
    private final RXButton nextButton = createScrollButton("next-button");
    private final Rectangle headerClip = new Rectangle();
    private final Rectangle contentClip = new Rectangle();

    private Node currentContent;
    private final PageTransitionEngine contentEngine = new PageTransitionEngine();
    private StackPane leavingPage;
    private final ChangeListener<Boolean> leavingVisibility = (obs, was, visible) -> {
        if (!visible) {
            // A flip can hide a page halfway through, after Tab has returned to it.
            returnPageFocus(pageFocusOwner());
        }
    };
    /**
     * User content node to its skin-owned page wrapper. Every page shown in
     * {@code content} is a wrapper hosting one user content node, so a page
     * animation only ever transforms the disposable wrapper and never the user's
     * content node — its caller-set transform/opacity/clip survive untouched.
     */
    private final Map<Node, StackPane> pageWrappers = new IdentityHashMap<>();
    /** Selected index at the last content settle, for inferring the transition direction. */
    private int lastContentIndex = -1;

    // ==================== Scroll state (SCROLLABLE variant) ====================

    /** Distance the cell strip is shifted left within the header viewport (&ge; 0). */
    private double scrollOffset;
    /** Set on a selection change so the next layout scrolls the selected cell into view. */
    private boolean ensureVisibleRequested;
    /** Primary-axis viewport extent and max offset from the last layout, so scroll gestures clamp between passes. */
    private double lastViewportPrimary;
    private double lastMaxScrollOffset;
    /**
     * Drives smooth strip scrolling on the primary axis: momentum for the wheel and a
     * target glide for the page buttons. The strip is single-axis, so its offset always
     * maps to the engine's horizontal axis regardless of side (see {@link StripScrollable}).
     */
    private final SmoothScrollEngine scrollEngine = new SmoothScrollEngine(new StripScrollable());

    // ==================== Indicator animation state ====================

    // All four axes animate so the indicator slides on the primary axis for both
    // horizontal (TOP/BOTTOM: X/width) and vertical (LEFT/RIGHT: Y/height) sides.
    private final DoubleProperty indicatorX = new SimpleDoubleProperty(this, "indicatorX", 0.0);
    private final DoubleProperty indicatorY = new SimpleDoubleProperty(this, "indicatorY", 0.0);
    private final DoubleProperty indicatorWidth = new SimpleDoubleProperty(this, "indicatorWidth", 0.0);
    private final DoubleProperty indicatorHeight = new SimpleDoubleProperty(this, "indicatorHeight", 0.0);
    private double animTargetX;
    private double animTargetY;
    private double animTargetWidth;
    private double animTargetHeight;

    private Timeline slideTimeline;
    private boolean indicatorPositioned;
    private boolean pendingSelectionAnimation;

    // ==================== Keyboard state ====================

    /** Roving focus index within the header, or {@code -1} for no focused tab. */
    private int focusedIndex = -1;

    // ==================== Constructor ====================

    /**
     * Creates a skin for the given control.
     *
     * @param control the tab pane
     */
    public RXTabPaneSkin(RXTabPane control) {
        super(control);

        header.getStyleClass().add("header");
        header.setManaged(false);
        // Clip the header so overflowing cells in the SCROLLABLE variant never paint
        // past the header rectangle (or under the neighbouring content region).
        header.setClip(headerClip);
        content.getStyleClass().add("content");
        // Confine a transitioning page to the content band, off the header.
        content.setClip(contentClip);
        indicator.getStyleClass().add("indicator");
        indicator.setManaged(false);
        indicator.setMouseTransparent(true);

        getChildren().setAll(content, header);

        rebuildCells();
        updateContent();
        syncFocusToSelection();

        disposer.registerListener(indicatorX, this::applyIndicatorGeometry);
        disposer.registerListener(indicatorY, this::applyIndicatorGeometry);
        disposer.registerListener(indicatorWidth, this::applyIndicatorGeometry);
        disposer.registerListener(indicatorHeight, this::applyIndicatorGeometry);
        disposer.registerListener(control.getTabs(), this::rebuildCells);
        disposer.registerListener(control.selectedIndexProperty(), this::onSelectionChanged);
        // Content and SELECTED_TAB close-button visibility follow selectedItem (not
        // selectedIndex): the model sets the item after the index, so reading the
        // selected item / RXTab.selected flags from the index listener would see the
        // previous page.
        disposer.registerListener(control.selectedItemProperty(), this::onSelectedItemChanged);
        disposer.registerListener(control.variantProperty(), this::onVariantChanged);
        // The unmanaged header cannot invalidate the pane's cached sizes on its own.
        disposer.registerListener(header.insetsProperty(), control::requestLayout);
        disposer.registerListener(control.tabMinWidthProperty(), control::requestLayout);
        disposer.registerListener(control.tabMaxWidthProperty(), control::requestLayout);
        disposer.registerListener(control.scrollButtonPolicyProperty(), control::requestLayout);
        // Halt any in-flight strip momentum/glide when animation is switched off mid-flight
        // (mirrors the view skins' onAnimationSettingsChanged), so it stops instead of
        // coasting on later pulses. Both properties feed shouldAnimate().
        disposer.registerListener(control.animatedProperty(), this::onScrollAnimationSettingsChanged);
        disposer.registerListener(control.animationDurationProperty(), this::onScrollAnimationSettingsChanged);
        disposer.registerListener(control.tabAlignmentProperty(), control::requestLayout);
        disposer.registerListener(control.dynamicHeightProperty(), control::requestLayout);
        disposer.registerListener(control.preserveContentProperty(), this::updateContent);
        disposer.registerListener(control.tabClosingPolicyProperty(), this::updateAllCloseButtons);
        disposer.registerListener(control.focusedProperty(), this::onFocusChanged);
        disposer.registerEventHandler(control, KeyEvent.KEY_PRESSED, this::onKeyPressed);
        FocusShownTracker.install(control, disposer);
        disposer.registerEventHandler(header, ScrollEvent.SCROLL, this::onScroll);
        disposer.registerEventFilter(header, MouseEvent.MOUSE_PRESSED, event -> scrollEngine.holdStill());
        disposer.registerEventHandler(previousButton, ActionEvent.ACTION, event -> {
            scrollByPage(-1);
            event.consume();
        });
        disposer.registerEventHandler(nextButton, ActionEvent.ACTION, event -> {
            scrollByPage(1);
            event.consume();
        });
    }

    // ==================== Cell building ====================

    private void rebuildCells() {
        for (TabHeaderCell cell : cells) {
            cell.detach();
        }
        cells.clear();
        List<Node> children = new ArrayList<>();
        List<RXTab> tabs = getSkinnable().getTabs();
        for (int i = 0; i < tabs.size(); i++) {
            TabHeaderCell cell = new TabHeaderCell(tabs.get(i));
            cells.add(cell);
            children.add(cell);
        }
        children.add(indicator);
        // Scroll buttons render above the cells so a cell scrolled under them is masked.
        children.add(previousButton);
        children.add(nextButton);
        header.updateChildren(children);
        // A structural change reflows the strip: re-anchor by snapping to the new
        // selected cell rather than sliding across the reflow.
        indicatorPositioned = false;
        updateCellPositionPseudoClasses();
        updateSelectedPseudoClass();
        updateAllCloseButtons();
        syncFocusToSelection();
        updateContent();
        getSkinnable().requestLayout();
    }

    private void updateCellPositionPseudoClasses() {
        int count = cells.size();
        for (int i = 0; i < count; i++) {
            TabHeaderCell cell = cells.get(i);
            cell.pseudoClassStateChanged(FIRST_PSEUDO, i == 0);
            cell.pseudoClassStateChanged(LAST_PSEUDO, i == count - 1);
        }
    }

    private void updateSelectedPseudoClass() {
        int selected = getSkinnable().getSelectedIndex();
        for (int i = 0; i < cells.size(); i++) {
            cells.get(i).pseudoClassStateChanged(SELECTED_PSEUDO, i == selected);
        }
    }

    private void onSelectionChanged() {
        updateSelectedPseudoClass();
        syncFocusToSelection();
        pendingSelectionAnimation = true;
        ensureVisibleRequested = true;
        // Cancel any in-flight strip momentum/glide so the ensure-visible reveal wins.
        scrollEngine.stop();
        getSkinnable().requestLayout();
    }

    private void onSelectedItemChanged() {
        updateContent();
        // SELECTED_TAB shows the close button only on the selected tab; keyed off the
        // RXTab.selected flags the control flips on the selectedItem change.
        updateAllCloseButtons();
    }

    // A primary press on a cell, or a screen reader's select action on it.
    private void activateCell(TabHeaderCell cell) {
        RXTabPane control = getSkinnable();
        if (cell.tab.isDisable()) {
            return;
        }
        control.requestFocus();
        int index = cells.indexOf(cell);
        focusedIndex = index;
        if (index != control.getSelectedIndex()) {
            selectTab(index);
        }
        updateFocusRing();
    }

    private void selectTab(int index) {
        if (getSkinnable().getSelectionModel() != null) {
            getSkinnable().getSelectionModel().select(index);
        }
    }

    // ==================== Content ====================

    private void updateContent() {
        RXTabPane control = getSkinnable();
        RXTab selected = control.getSelectedItem();
        Node newContent = selected == null ? null : selected.getContent();
        Node owner = pageFocusOwner();
        stopWatchingLeavingPage();
        // A real page change animates when a contentAnimation is configured and both
        // pages exist; everything else (initial fill, to/from null, preserveContent or
        // alignment toggles that keep the same page) settles instantly.
        if (newContent != currentContent && control.getContentAnimation() != null
                && currentContent != null && newContent != null && canAnimateContent()) {
            animateContentChange(newContent);
        } else {
            setContentImmediate(newContent);
        }
        // A focus listener may select another tab. Complete the page change first.
        returnPageFocus(owner);
    }

    private Node pageFocusOwner() {
        Scene scene = content.getScene();
        Node owner = scene == null ? null : scene.getFocusOwner();
        return pageOf(owner) == null ? null : owner;
    }

    private Node pageOf(Node node) {
        for (Node current = node; current != null; current = current.getParent()) {
            if (current.getParent() == content) {
                return current;
            }
        }
        return null;
    }

    private void returnPageFocus(Node owner) {
        RXTabPane control = getSkinnable();
        Scene scene = content.getScene();
        if (owner == null || control == null || scene == null || scene.getFocusOwner() != owner) {
            return;
        }
        Node page = pageOf(owner);
        // Reversing a flip can temporarily hide the very page we are returning to.
        boolean removed = owner.getScene() == null;
        boolean leaving = page != null && (page != pageWrappers.get(currentContent) || !page.isVisible());
        if (removed || leaving) {
            // Focusing the tab list with no selection would select the first available tab.
            (control.getSelectedItem() == null ? content : control).requestFocus();
        }
    }

    private void stopWatchingLeavingPage() {
        if (leavingPage != null) {
            leavingPage.visibleProperty().removeListener(leavingVisibility);
            leavingPage = null;
        }
    }

    private boolean canAnimateContent() {
        RXTabPane control = getSkinnable();
        return PageTransitionEngine.canAnimate(control.getContentAnimation(), control.isAnimated(),
                CONTENT_PAGE_COUNT, control.getAnimationDuration(), false);
    }

    private void setContentImmediate(Node newContent) {
        RXTabPane control = getSkinnable();
        // Cancel any in-flight page transition so its deferred onSettled cannot later
        // re-show a stale page over this immediate result (e.g. clearing the selection
        // or a structural rebuild mid-transition). When this runs AS a settle callback
        // the engine has already cleared the flag, so the guard is a no-op there.
        if (contentEngine.isTransitioning()) {
            contentEngine.interrupt();
        }
        currentContent = newContent;
        if (control.isPreserveContent()) {
            reconcilePreservedContent(newContent);
        } else {
            reconcileDetachedContent(newContent);
        }
        lastContentIndex = control.getSelectedIndex();
        control.requestLayout();
    }

    /**
     * The skin-owned page wrapper hosting {@code content}, created on first use. The
     * wrapper is a plain {@code StackPane} with no style class or insets, so it is a
     * transparent pass-through for sizing ({@code wrapper.pref* == content.pref*}) while
     * absorbing every transform a page animation applies, keeping user content pristine.
     */
    private StackPane wrapperFor(Node tabContent) {
        return pageWrappers.computeIfAbsent(tabContent, StackPane::new);
    }

    /** Hands the user content back pristine and drops the wrapper from the registry. */
    private void unwrap(StackPane wrapper) {
        if (!wrapper.getChildren().isEmpty()) {
            pageWrappers.remove(wrapper.getChildren().get(0));
            wrapper.getChildren().clear();
        }
    }

    /** Detach mode: only the selected content's wrapper stays attached. */
    private void reconcileDetachedContent(Node selected) {
        StackPane keep = selected == null ? null : wrapperFor(selected);
        detachExcept(child -> child == keep);
        if (keep != null) {
            if (!content.getChildren().contains(keep)) {
                content.getChildren().add(keep);
            }
            showPage(keep);
        }
    }

    /** Keep-all mode: every tab's wrapper stays attached; only the selected shows. */
    private void reconcilePreservedContent(Node selected) {
        StackPane selectedWrapper = selected == null ? null : wrapperFor(selected);
        List<Node> desired = new ArrayList<>();
        for (RXTab tab : getSkinnable().getTabs()) {
            Node tabContent = tab.getContent();
            if (tabContent != null) {
                StackPane wrapper = wrapperFor(tabContent);
                if (!desired.contains(wrapper)) {
                    desired.add(wrapper);
                }
            }
        }
        detachExcept(desired::contains);
        for (Node wrapper : desired) {
            if (!content.getChildren().contains(wrapper)) {
                content.getChildren().add(wrapper);
            }
            if (wrapper == selectedWrapper) {
                showPage(wrapper);
            } else {
                hidePage(wrapper);
            }
        }
    }

    /**
     * Detaches every page wrapper not matching {@code keep} and hands its user content
     * back pristine. The user content was never hidden — only its wrapper is toggled — so
     * extracting it is enough; any transition transform lived on the disposable wrapper.
     */
    private void detachExcept(Predicate<Node> keep) {
        List<Node> stale = new ArrayList<>();
        for (Node child : content.getChildren()) {
            if (!keep.test(child)) {
                stale.add(child);
            }
        }
        content.getChildren().removeAll(stale);
        for (Node wrapper : stale) {
            unwrap((StackPane) wrapper);
        }
    }

    /**
     * Makes a page wrapper the live, laid-out page. Touches only the wrapper's visibility
     * and managed state — never the user content inside it — so a caller-set
     * transform/opacity/clip on the content node is preserved. Transition transforms are
     * applied by the {@link PageAnimation} to the wrapper and cleared by its own finish
     * action / {@code clearEffects}, never leaking onto user content.
     */
    private static void showPage(Node wrapper) {
        wrapper.setVisible(true);
        wrapper.setManaged(true);
    }

    /** Detaches a wrapper from layout while keeping it attached (preserveContent mode). */
    private static void hidePage(Node wrapper) {
        wrapper.setVisible(false);
        wrapper.setManaged(false);
    }

    private void animateContentChange(Node newContent) {
        RXTabPane control = getSkinnable();
        // Latest-wins: settle any in-flight tween first. The engine fires the
        // external-stop callback during this call, before the stopped animation's
        // finish action restores end state, so that callback must not remove pages.
        if (contentEngine.isTransitioning()) {
            contentEngine.interrupt();
        }
        Node oldContent = currentContent;
        // The animation runs on the disposable wrappers, never the user content nodes.
        StackPane oldWrapper = wrapperFor(oldContent);
        StackPane newWrapper = wrapperFor(newContent);
        // Keep exactly the outgoing + incoming wrappers attached for the tween; a prior
        // interrupt may have left a stale wrapper behind. detachExcept hands its content
        // back (the wrapper carried any residual transform, already cleared by that
        // tween's finish action on interrupt). Preserve mode keeps every wrapper attached.
        if (!control.isPreserveContent()) {
            detachExcept(child -> child == oldWrapper || child == newWrapper);
        }
        if (!content.getChildren().contains(newWrapper)) {
            content.getChildren().add(newWrapper);
        }
        // Both wrappers visible for the tween; the animation sets their initial transforms.
        showPage(oldWrapper);
        showPage(newWrapper);

        TransitionDirection direction = control.getSelectedIndex() >= lastContentIndex
                ? TransitionDirection.FORWARD : TransitionDirection.BACKWARD;
        // currentIndex 0, nextIndex 1, pageCount CONTENT_PAGE_COUNT: the engine's
        // two-page view of this swap; the page provider maps those indices to the wrappers.
        TransitionContext context = new TransitionContext(oldWrapper, newWrapper, 0, 1, CONTENT_PAGE_COUNT,
                direction, control.getAnimationDuration(), content,
                index -> index == 0 ? oldWrapper : newWrapper);

        contentEngine.play(control.getContentAnimation(), context,
                () -> {
                    // Mirror state advances as the tween starts: the engine runs
                    // this after wiring handlers, safe for zero-duration and for a
                    // re-entrant call reading currentContent as the next old page.
                    currentContent = newContent;
                    lastContentIndex = control.getSelectedIndex();
                    leavingPage = oldWrapper;
                    oldWrapper.visibleProperty().addListener(leavingVisibility);
                },
                () -> {
                    if (leavingPage == oldWrapper) {
                        updateContent();
                    }
                },
                () -> showPage(newWrapper));
        control.requestLayout();
    }

    private double contentPrefWidth() {
        if (getSkinnable().isPreserveContent()) {
            return preservedPref(maxContentPrefWidth(),
                    content.snappedLeftInset() + content.snappedRightInset());
        }
        return currentContent == null ? 0.0 : content.prefWidth(-1);
    }

    /**
     * The height of the content area for an inner width of the pane, or for -1
     * when the width is not known. Each page is measured through its wrapper,
     * which gives the page a width within the page's own minimum and maximum, as
     * the layout does. The insets of {@code content} are taken off the width
     * here: {@code StackPane.computeMinHeight} passes the width to its children
     * as it is.
     */
    private double contentHeight(double width, boolean minimum) {
        RXTabPane control = getSkinnable();
        double contentWidth = contentWidth(width);
        double pageWidth = contentWidth < 0.0
                ? -1.0
                : Math.max(0.0, contentWidth - content.snappedLeftInset() - content.snappedRightInset());
        if (!minimum && control.isPreserveContent()) {
            double insets = content.snappedTopInset() + content.snappedBottomInset();
            if (control.isDynamicHeight()) {
                StackPane wrapper = currentContent == null ? null : pageWrappers.get(currentContent);
                return preservedPref(wrapper == null ? 0.0 : wrapper.prefHeight(pageWidth), insets);
            }
            // Locked to the tallest page so switching does not jump the pane height.
            // The wrappers hold every page, hidden ones too, and none of the nodes
            // an animation lays over them.
            double tallest = 0.0;
            for (StackPane wrapper : pageWrappers.values()) {
                tallest = Math.max(tallest, wrapper.prefHeight(pageWidth));
            }
            return preservedPref(tallest, insets);
        }
        if (currentContent == null) {
            return 0.0;
        }
        // The application may give the content area a height of its own in CSS.
        if ((minimum ? content.getMinHeight() : content.getPrefHeight()) != Region.USE_COMPUTED_SIZE) {
            return minimum ? content.minHeight(contentWidth) : content.prefHeight(contentWidth);
        }
        // Hidden preserved pages are unmanaged. While the animation plays both
        // pages are managed: the larger one counts.
        double largest = 0.0;
        for (Node wrapper : content.getChildren()) {
            if (wrapper.isManaged()) {
                largest = Math.max(largest, minimum ? wrapper.minHeight(pageWidth) : wrapper.prefHeight(pageWidth));
            }
        }
        return content.snappedTopInset() + largest + content.snappedBottomInset();
    }

    /**
     * The width the content area gets for an inner width of the pane, or -1 when
     * the width is not known. Tabs at a side take the strip off first, as the
     * layout does.
     */
    private double contentWidth(double width) {
        if (width < 0.0 || !isVertical()) {
            return width;
        }
        return Math.max(0.0, width - computeHeaderThickness());
    }

    private static double innerWidth(double width, double leftInset, double rightInset) {
        return width < 0.0 ? -1.0 : Math.max(0.0, width - leftInset - rightInset);
    }

    /**
     * Preserve-mode content pref: the measured page size plus the {@code .content}
     * region insets (which the {@code StackPane} folds into {@code content.pref*}
     * on the detach path), or {@code 0} when there is no content to show.
     */
    private static double preservedPref(double contentSize, double insets) {
        return contentSize <= 0.0 ? 0.0 : contentSize + insets;
    }

    private double maxContentPrefWidth() {
        double max = 0.0;
        for (RXTab tab : getSkinnable().getTabs()) {
            Node tabContent = tab.getContent();
            if (tabContent != null) {
                max = Math.max(max, tabContent.prefWidth(-1));
            }
        }
        return max;
    }

    private void onTabContentChanged(RXTab tab) {
        // Preserve mode tracks every tab's content; detach mode only the selected one.
        if (getSkinnable().isPreserveContent() || tab == getSkinnable().getSelectedItem()) {
            updateContent();
        }
    }

    // ==================== Closing ====================

    private boolean isCloseAllowed(RXTab tab) {
        if (!tab.isClosable()) {
            return false;
        }
        RXTabPane.TabClosingPolicy policy = getSkinnable().getTabClosingPolicy();
        if (policy == null) {
            policy = RXTabPane.TabClosingPolicy.UNAVAILABLE;
        }
        switch (policy) {
            case ALL_TABS:
                return true;
            case SELECTED_TAB:
                return tab.isSelected();
            default:
                return false;
        }
    }

    private void updateAllCloseButtons() {
        for (TabHeaderCell cell : cells) {
            cell.updateCloseButton();
        }
    }

    /**
     * Runs the close pipeline for a tab: fire {@code CLOSE_REQUEST} (a
     * single event, so either the tab or pane handler can veto by consuming),
     * and if not vetoed remove the tab and fire two fresh {@code CLOSED}
     * events (so a consumed tab handler cannot gag the pane handler).
     */
    private void requestClose(RXTab tab) {
        RXTabPane pane = getSkinnable();
        // The event fires on the pane because RXTab is not an EventTarget. A veto
        // survives dispatch via RXTabEvent's shared consumedFlag (in-scene dispatch
        // still copyFor()-clones per hop and resets the inherited consumed field), so
        // isConsumed() below reflects a consume on any copy — see RXTabEvent.
        RXTabEvent closeRequest = new RXTabEvent(tab, pane, RXTabEvent.CLOSE_REQUEST);
        EventHandler<RXTabEvent> onCloseRequest = tab.getOnCloseRequest();
        if (onCloseRequest != null) {
            onCloseRequest.handle(closeRequest);
        }
        if (closeRequest.isConsumed()) {
            return;
        }
        pane.fireEvent(closeRequest);
        if (closeRequest.isConsumed()) {
            return;
        }
        // Only fire CLOSED when this pipeline actually removed the tab; a
        // request handler may have already removed it without consuming, and a
        // CLOSED for a tab this pipeline did not remove would be spurious.
        if (!pane.getTabs().remove(tab)) {
            return;
        }
        // Fixed order: tab handler first, then pane. Fresh events so a consumed
        // tab handler does not short-circuit the pane's dispatch.
        EventHandler<RXTabEvent> onClosed = tab.getOnClosed();
        if (onClosed != null) {
            onClosed.handle(new RXTabEvent(tab, pane, RXTabEvent.CLOSED));
        }
        pane.fireEvent(new RXTabEvent(tab, pane, RXTabEvent.CLOSED));
    }

    // ==================== Keyboard navigation ====================

    private void onKeyPressed(KeyEvent event) {
        // Act as the tablist only when the control itself owns focus. A key event
        // bubbling up from a focused node inside the selected tab's content has that
        // node as its target (not the pane); handling it here would let the pane
        // hijack arrow/HOME/END/DELETE meant for the page — e.g. closing the tab the
        // user is editing. Events targeted at the focus-owning pane have target==pane.
        if (event.getTarget() != getSkinnable()) {
            return;
        }
        if (cells.isEmpty()) {
            return;
        }
        boolean vertical = sideOrDefault().isVertical();
        // Mirror the horizontal arrows in a right-to-left layout (Left advances).
        int horizontal = getSkinnable().getEffectiveNodeOrientation() == NodeOrientation.RIGHT_TO_LEFT
                ? -1 : 1;
        int delta = 0;
        switch (event.getCode()) {
            case LEFT:
                delta = vertical ? 0 : -horizontal;
                break;
            case RIGHT:
                delta = vertical ? 0 : horizontal;
                break;
            case UP:
                delta = vertical ? -1 : 0;
                break;
            case DOWN:
                delta = vertical ? 1 : 0;
                break;
            case HOME:
                moveFocusTo(firstAvailable());
                event.consume();
                return;
            case END:
                moveFocusTo(lastAvailable());
                event.consume();
                return;
            case SPACE:
            case ENTER:
                if (!getSkinnable().isSelectionFollowsFocus() && focusedIndex >= 0) {
                    selectTab(focusedIndex);
                    event.consume();
                }
                return;
            case DELETE:
                if (focusedIndex >= 0 && focusedIndex < cells.size()) {
                    RXTab target = cells.get(focusedIndex).tab;
                    // A disabled tab is inert: the mouse close paths are already
                    // blocked by node-disable propagation, so guard the keyboard path
                    // to match (never close a disabled tab).
                    if (!target.isDisable() && isCloseAllowed(target)) {
                        requestClose(target);
                        event.consume();
                    }
                }
                return;
            default:
                return;
        }
        if (delta == 0) {
            return;
        }
        moveFocusBy(delta);
        event.consume();
    }

    private void moveFocusBy(int delta) {
        int target;
        if (focusedIndex < 0) {
            // From no focus: Right/Down start at the first available, Left/Up at the last.
            target = delta > 0 ? firstAvailable() : lastAvailable();
        } else {
            target = wrapToAvailable(focusedIndex, delta);
        }
        moveFocusTo(target);
    }

    private void moveFocusTo(int target) {
        if (target < 0) {
            return;
        }
        focusedIndex = target;
        if (getSkinnable().isSelectionFollowsFocus()) {
            // Automatic: focus and selection stay coincident.
            selectTab(target);
        }
        updateFocusRing();
        getSkinnable().notifyAccessibleAttributeChanged(AccessibleAttribute.FOCUS_ITEM);
    }

    /** Steps one available tab in {@code delta} direction, wrapping around. */
    private int wrapToAvailable(int from, int delta) {
        int count = cells.size();
        for (int step = 1; step <= count; step++) {
            int index = Math.floorMod(from + delta * step, count);
            if (isAvailable(index)) {
                return index;
            }
        }
        return -1;
    }

    private int firstAvailable() {
        for (int i = 0; i < cells.size(); i++) {
            if (isAvailable(i)) {
                return i;
            }
        }
        return -1;
    }

    private int lastAvailable() {
        for (int i = cells.size() - 1; i >= 0; i--) {
            if (isAvailable(i)) {
                return i;
            }
        }
        return -1;
    }

    private boolean isAvailable(int index) {
        return index >= 0 && index < cells.size() && !cells.get(index).tab.isDisable();
    }

    /**
     * Re-derives the focus index from the selection: a selection change (or a
     * structural rebuild) moves the roving focus onto the selected tab, in both
     * automatic and manual modes. Plain manual arrow navigation does not change
     * the selection, so it does not call this and keeps its diverged focus.
     */
    private void syncFocusToSelection() {
        focusedIndex = getSkinnable().getSelectedIndex();
        updateFocusRing();
    }

    private void onFocusChanged() {
        // Entering the tablist with no focused tab lands on the first available
        // one (automatic activation then also selects it), matching the WAI-ARIA
        // tabs keyboard pattern.
        if (getSkinnable().isFocused() && focusedIndex < 0) {
            int first = firstAvailable();
            if (first >= 0) {
                moveFocusTo(first);
                return;
            }
        }
        updateFocusRing();
    }

    private void updateFocusRing() {
        boolean showRing = getSkinnable().isFocused();
        for (int i = 0; i < cells.size(); i++) {
            cells.get(i).pseudoClassStateChanged(FOCUSED_PSEUDO, showRing && i == focusedIndex);
        }
    }

    // ==================== Variant change ====================

    private void onVariantChanged() {
        // The side/variant pseudo-classes are owned by the control (set in its
        // constructor and property invalidated()); the skin only reacts to layout.
        if (isScrollable()) {
            // Entering SCROLLABLE: reveal the current selection on the next pass.
            ensureVisibleRequested = true;
        } else {
            // Leaving SCROLLABLE drops any scroll shift so the strip re-anchors at the start.
            scrollEngine.stop();
            scrollOffset = 0.0;
        }
        getSkinnable().requestLayout();
    }

    // ==================== Scrolling (SCROLLABLE variant) ====================

    private boolean isScrollable() {
        return getSkinnable().getVariant() == RXTabPane.Variant.SCROLLABLE;
    }

    private boolean isVertical() {
        return sideOrDefault().isVertical();
    }

    private double alignmentOffset(double slack) {
        RXTabPane.TabAlignment align = getSkinnable().getTabAlignment();
        if (align == null) {
            align = RXTabPane.TabAlignment.START;
        }
        switch (align) {
            case CENTER:
                return slack / 2.0;
            case END:
                return slack;
            default:
                return 0.0;
        }
    }

    private void onScroll(ScrollEvent event) {
        if (!isScrollable() || !getSkinnable().isWheelScrollEnabled()) {
            return;
        }
        double delta;
        if (isVertical()) {
            // Vertical strip: only a vertical wheel/trackpad gesture advances it.
            delta = event.getDeltaY();
        } else {
            // Horizontal strip: a plain wheel reports deltaY, a trackpad deltaX.
            delta = Math.abs(event.getDeltaX()) > Math.abs(event.getDeltaY())
                    ? event.getDeltaX() : event.getDeltaY();
        }
        if (delta == 0.0) {
            return;
        }
        // The strip is single-axis; remap the resolved primary-axis delta onto the engine's
        // horizontal axis so momentum runs through one path for either side and gesture. The
        // engine negates the delta (down/right grows the offset) and honours OS inertia.
        boolean consumed = scrollEngine.handleScroll(asHorizontalScroll(event, delta),
                RXScrollAxis.HORIZONTAL, getSkinnable().getAnimationDuration(), SLIDE_EASING,
                RXSmoothScrollOptions.DEFAULT_WHEEL_MULTIPLIER, RXSmoothScrollMode.MOMENTUM,
                RXScrollBoundaryPolicy.CHAIN, false, false, shouldAnimate(), false);
        if (consumed) {
            event.consume();
        }
    }

    private void scrollByPage(int direction) {
        double target = clampScrollOffset(scrollOffset + direction * headerViewportPrimary());
        if (Math.abs(target - scrollOffset) < GEOMETRY_EPSILON) {
            return;
        }
        if (!shouldAnimate()) {
            // Stop any engine animation still in flight (e.g. animation was disabled
            // mid-glide) so its later pulses cannot drag the strip off this direct set.
            scrollEngine.stop();
            applyScrollOffset(target);
            return;
        }
        // Glide to the target through the same engine as the wheel; sync first so the tween
        // starts from the live offset (an ensure-visible pass may have moved it silently).
        scrollEngine.snapToCurrentOffsets();
        scrollEngine.animateHorizontalTo(target, getSkinnable().getAnimationDuration(), SLIDE_EASING);
    }

    /**
     * Halts any in-flight strip momentum or button glide when {@code animated} /
     * {@code animationDuration} change so that animation is now off, so it does not keep
     * advancing on later pulses. Mirrors the view skins' {@code onAnimationSettingsChanged}.
     */
    private void onScrollAnimationSettingsChanged() {
        if (!shouldAnimate()) {
            scrollEngine.stop();
            getSkinnable().requestLayout();
        }
    }

    /** Clamps, stores, and re-lays-out the primary-axis scroll offset. Single write path. */
    private void applyScrollOffset(double value) {
        scrollOffset = clampScrollOffset(value);
        getSkinnable().requestLayout();
    }

    /**
     * Re-expresses a strip scroll gesture as a horizontal-axis {@link ScrollEvent} carrying
     * the already-resolved primary-axis delta on {@code deltaX}. Preserves the inertia and
     * modifier flags so the engine still distinguishes OS-inertia frames from fresh input.
     */
    private static ScrollEvent asHorizontalScroll(ScrollEvent event, double deltaX) {
        return new ScrollEvent(ScrollEvent.SCROLL,
                event.getX(), event.getY(), event.getScreenX(), event.getScreenY(),
                event.isShiftDown(), event.isControlDown(), event.isAltDown(), event.isMetaDown(),
                event.isDirect(), event.isInertia(),
                deltaX, 0.0, deltaX, 0.0,
                ScrollEvent.HorizontalTextScrollUnits.NONE, 0.0,
                ScrollEvent.VerticalTextScrollUnits.NONE, 0.0,
                event.getTouchCount(), event.getPickResult());
    }

    private double clampScrollOffset(double value) {
        return Math.max(0.0, Math.min(value, lastMaxScrollOffset));
    }

    /** Primary-axis pixel-offset adapter over {@link #scrollOffset} for {@link #scrollEngine}. */
    private final class StripScrollable implements SmoothScrollable {
        @Override
        public double getOffsetX() {
            return scrollOffset;
        }

        @Override
        public double getOffsetY() {
            return 0.0;
        }

        @Override
        public void setOffsetX(double value, boolean smoothFrame) {
            applyScrollOffset(value);
        }

        @Override
        public void setOffsetY(double value, boolean smoothFrame) {
        }

        @Override
        public double getMaxOffsetX() {
            return lastMaxScrollOffset;
        }

        @Override
        public double getMaxOffsetY() {
            return 0.0;
        }

        @Override
        public double getViewportHeight() {
            return 0.0;
        }

        @Override
        public double getHorizontalUnitIncrement() {
            return 0.0;
        }

        @Override
        public double getVerticalUnitIncrement() {
            return 0.0;
        }

        @Override
        public boolean isHorizontalWritable() {
            return true;
        }

        @Override
        public boolean isVerticalWritable() {
            return false;
        }
    }

    private double headerViewportPrimary() {
        return lastViewportPrimary;
    }

    private Side sideOrDefault() {
        Side side = getSkinnable().getSide();
        return side == null ? RXTabPane.DEFAULT_SIDE : side;
    }

    private RXTabPane.ScrollButtonPolicy scrollButtonPolicy() {
        RXTabPane.ScrollButtonPolicy policy = getSkinnable().getScrollButtonPolicy();
        return policy == null ? RXTabPane.ScrollButtonPolicy.AUTO : policy;
    }

    /** Scroll-button size along the strip: its width (horizontal) or height (vertical). */
    private double scrollButtonPrimarySize(RXButton button, double crossExtent, boolean vertical) {
        double pref = vertical ? button.prefHeight(crossExtent) : button.prefWidth(crossExtent);
        double snapped = vertical ? snapSizeY(pref) : snapSizeX(pref);
        return Math.max(MIN_SCROLL_BUTTON_WIDTH, snapped);
    }

    private void layoutScrollButtons(boolean show, boolean vertical, double primaryStart, double crossStart,
                                     double crossExtent, double backSize, double fwdSize, double primaryExtent) {
        setScrollButtonVisible(previousButton, show);
        setScrollButtonVisible(nextButton, show);
        if (!show) {
            return;
        }
        double fwdStart = primaryStart + primaryExtent - fwdSize;
        if (vertical) {
            previousButton.resizeRelocate(crossStart, primaryStart, crossExtent, backSize);
            nextButton.resizeRelocate(crossStart, fwdStart, crossExtent, fwdSize);
        } else {
            previousButton.resizeRelocate(primaryStart, crossStart, backSize, crossExtent);
            nextButton.resizeRelocate(fwdStart, crossStart, fwdSize, crossExtent);
        }
        // Grey out at the travel limits (drives the :disabled chevron).
        previousButton.setDisable(scrollOffset <= GEOMETRY_EPSILON);
        nextButton.setDisable(scrollOffset >= lastMaxScrollOffset - GEOMETRY_EPSILON);
    }

    private void hideScrollButtons() {
        setScrollButtonVisible(previousButton, false);
        setScrollButtonVisible(nextButton, false);
    }

    private static void setScrollButtonVisible(RXButton button, boolean visible) {
        button.setVisible(visible);
    }

    private static RXButton createScrollButton(String styleClass) {
        RXButton scrollButton = new RXButton();
        scrollButton.getStyleClass().add(styleClass);
        Region arrow = new Region();
        arrow.getStyleClass().add("arrow");
        arrow.setMouseTransparent(true);
        RXSizing.lockToPrefSize(arrow);
        scrollButton.setGraphic(arrow);
        scrollButton.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        // Not a focus stop (the tablist keeps a single focus site); positioned manually.
        scrollButton.setFocusTraversable(false);
        scrollButton.setManaged(false);
        scrollButton.setVisible(false);
        return scrollButton;
    }

    // ==================== Indicator positioning ====================

    private void applyIndicatorGeometry() {
        // Transform-only positioning: an unmanaged node's layoutX change still
        // bubbles via requestParentLayout, whereas translateX + an unmanaged
        // resize do not. layoutX/Y stay at 0; the transform carries the pose.
        indicator.resize(indicatorWidth.get(), indicatorHeight.get());
        indicator.setLayoutX(0.0);
        indicator.setLayoutY(0.0);
        indicator.setTranslateX(indicatorX.get());
        indicator.setTranslateY(indicatorY.get());
    }

    private void positionIndicator(double x, double y, double width, double height) {
        if (!indicatorPositioned) {
            indicatorPositioned = true;
            pendingSelectionAnimation = false;
            snapTo(x, y, width, height);
            return;
        }
        if (pendingSelectionAnimation) {
            pendingSelectionAnimation = false;
            playSlide(x, y, width, height);
            return;
        }
        if (slideTimeline == null) {
            snapTo(x, y, width, height);
        } else if (differs(x, animTargetX) || differs(y, animTargetY)
                || differs(width, animTargetWidth) || differs(height, animTargetHeight)) {
            playSlide(x, y, width, height);
        } else {
            applyIndicatorGeometry();
        }
    }

    private static boolean differs(double a, double b) {
        return Math.abs(a - b) > GEOMETRY_EPSILON;
    }

    /**
     * Positions the indicator on the header's inner edge (adjacent to the content
     * region) at the selected cell's strip position. TOP/LEFT put the indicator on
     * the far cross-edge; BOTTOM/RIGHT on the near cross-edge.
     */
    private void positionSelectedIndicator(TabHeaderCell cell, boolean vertical,
                                           double crossStart, double crossExtent) {
        Side side = sideOrDefault();
        boolean innerAtFar = side == Side.TOP || side == Side.LEFT;
        double thickness = vertical ? indicator.prefWidth(-1) : indicator.prefHeight(-1);
        double crossPos = crossStart + (innerAtFar ? crossExtent - thickness : 0.0);
        if (vertical) {
            positionIndicator(crossPos, cell.getLayoutY(), thickness, cell.getHeight());
        } else {
            positionIndicator(cell.getLayoutX(), crossPos, cell.getWidth(), thickness);
        }
    }

    private void snapTo(double x, double y, double width, double height) {
        stopSlide();
        animTargetX = x;
        animTargetY = y;
        animTargetWidth = width;
        animTargetHeight = height;
        indicatorX.set(x);
        indicatorY.set(y);
        indicatorWidth.set(width);
        indicatorHeight.set(height);
        applyIndicatorGeometry();
    }

    private void playSlide(double x, double y, double width, double height) {
        if (!shouldAnimate()) {
            snapTo(x, y, width, height);
            return;
        }
        Duration duration = getSkinnable().getAnimationDuration();
        stopSlide();
        animTargetX = x;
        animTargetY = y;
        animTargetWidth = width;
        animTargetHeight = height;
        // The non-primary axis has an identical start/end value (no visual motion),
        // so animating all four keeps one code path for both orientations.
        slideTimeline = new Timeline(new KeyFrame(duration,
                new KeyValue(indicatorX, x, SLIDE_EASING),
                new KeyValue(indicatorY, y, SLIDE_EASING),
                new KeyValue(indicatorWidth, width, SLIDE_EASING),
                new KeyValue(indicatorHeight, height, SLIDE_EASING)));
        slideTimeline.setOnFinished(event -> slideTimeline = null);
        slideTimeline.play();
    }

    private void stopSlide() {
        if (slideTimeline != null) {
            slideTimeline.stop();
            slideTimeline = null;
        }
    }

    private boolean shouldAnimate() {
        return getSkinnable().isAnimated() && isPositiveFinite(getSkinnable().getAnimationDuration());
    }

    private static boolean isPositiveFinite(Duration duration) {
        return duration != null
                && !duration.isUnknown()
                && !duration.isIndefinite()
                && duration.greaterThan(Duration.ZERO);
    }

    private void hideIndicator() {
        stopSlide();
        indicatorPositioned = false;
        pendingSelectionAnimation = false;
        indicator.setVisible(false);
        indicator.resize(0.0, 0.0);
        indicator.setLayoutX(0.0);
        indicator.setLayoutY(0.0);
        indicator.setTranslateX(0.0);
        indicator.setTranslateY(0.0);
        indicatorX.set(0.0);
        indicatorY.set(0.0);
        indicatorWidth.set(0.0);
        indicatorHeight.set(0.0);
    }

    // ==================== Layout ====================

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren(double x, double y, double w, double h) {
        Side side = sideOrDefault();
        boolean vertical = side.isVertical();
        double thickness = Math.min(vertical ? w : h, computeHeaderThickness());

        double headerX;
        double headerY;
        double headerW;
        double headerH;
        double contentX;
        double contentY;
        double contentW;
        double contentH;
        switch (side) {
            case LEFT:
                headerX = x;
                headerY = y;
                headerW = thickness;
                headerH = h;
                contentX = x + thickness;
                contentY = y;
                contentW = w - thickness;
                contentH = h;
                break;
            case RIGHT:
                headerX = x + w - thickness;
                headerY = y;
                headerW = thickness;
                headerH = h;
                contentX = x;
                contentY = y;
                contentW = w - thickness;
                contentH = h;
                break;
            case BOTTOM:
                headerX = x;
                headerY = y + h - thickness;
                headerW = w;
                headerH = thickness;
                contentX = x;
                contentY = y;
                contentW = w;
                contentH = h - thickness;
                break;
            case TOP:
            default:
                headerX = x;
                headerY = y;
                headerW = w;
                headerH = thickness;
                contentX = x;
                contentY = y + thickness;
                contentW = w;
                contentH = h - thickness;
                break;
        }
        header.resizeRelocate(headerX, headerY, headerW, headerH);
        // Force the header to re-lay-out (and thus reposition the indicator) on
        // every pass: a selection change requests control layout without changing
        // the header's size, so the header would otherwise stay clean and the
        // indicator would not follow the new selection.
        header.requestLayout();
        header.layout();
        content.resizeRelocate(contentX, contentY, Math.max(0.0, contentW), Math.max(0.0, contentH));
        contentClip.setWidth(Math.max(0.0, contentW));
        contentClip.setHeight(Math.max(0.0, contentH));
    }

    /**
     * Sizes each tab along the strip (widths for horizontal sides, heights for
     * vertical) for the current variant: FULL_WIDTH divides the strip equally, the
     * others use each cell's content-preferred size (clamped by tabMin/MaxWidth on
     * horizontal, where the strip axis is the width); an overflowing STANDARD strip
     * then shrinks them to fit.
     */
    private double[] cellPrimarySizes(double available, double crossExtent, boolean vertical) {
        int count = cells.size();
        double[] sizes = new double[count];
        if (getSkinnable().getVariant() == RXTabPane.Variant.FULL_WIDTH) {
            // Each tab runs between rounded shares of the strip floored to the pixel grid
            // of the strip axis (Y for vertical sides), so the last tab ends inside the
            // strip. Rounding rather than ceiling keeps an edge that is already on the
            // grid in place, which the JFX 17 ceiling does not always do.
            double strip = vertical ? PixelGrid.floorY(getSkinnable(), available) : PixelGrid.floorX(getSkinnable(), available);
            double consumed = 0.0;
            for (int i = 0; i < count; i++) {
                double raw = strip * (i + 1) / count;
                double edge = vertical ? snapPositionY(raw) : snapPositionX(raw);
                sizes[i] = edge - consumed;
                consumed = edge;
            }
            return sizes;
        }
        double min = getSkinnable().getTabMinWidth();
        double max = getSkinnable().getTabMaxWidth();
        for (int i = 0; i < count; i++) {
            TabHeaderCell cell = cells.get(i);
            double pref = vertical
                    ? snapSizeY(cell.prefHeight(crossExtent))
                    : snapSizeX(clampTabWidth(cell.prefWidth(crossExtent), min, max));
            sizes[i] = pref;
        }
        if (getSkinnable().getVariant() == RXTabPane.Variant.STANDARD) {
            shrinkToFit(sizes, available, crossExtent, vertical);
        }
        return sizes;
    }

    // Shrinks each tab from its preferred toward its minimum size, in proportion to the
    // room it can give, until the strip fits; the labels then end in an ellipsis. Below
    // the sum of the minimum sizes the tabs stay at their minimum and the strip is clipped.
    private void shrinkToFit(double[] sizes, double available, double crossExtent, boolean vertical) {
        double strip = vertical
                ? PixelGrid.floorY(getSkinnable(), available)
                : PixelGrid.floorX(getSkinnable(), available);
        double total = 0.0;
        for (double size : sizes) {
            total += size;
        }
        if (total <= strip) {
            return;
        }
        double tabMin = getSkinnable().getTabMinWidth();
        double tabMax = getSkinnable().getTabMaxWidth();
        double[] room = new double[sizes.length];
        double totalRoom = 0.0;
        for (int i = 0; i < sizes.length; i++) {
            TabHeaderCell cell = cells.get(i);
            double min = vertical
                    ? snapSizeY(cell.minHeight(crossExtent))
                    : snapSizeX(clampTabWidth(cell.minWidth(crossExtent), tabMin, tabMax));
            room[i] = Math.max(0.0, sizes[i] - min);
            totalRoom += room[i];
        }
        if (totalRoom <= 0.0) {
            return;
        }
        double ratio = Math.min(1.0, (total - strip) / totalRoom);
        // Edges are rounded from the running total, as in FULL_WIDTH, so the tabs meet on
        // the pixel grid and a strip that fits ends exactly at its floored edge.
        double end = 0.0;
        double consumed = 0.0;
        for (int i = 0; i < sizes.length; i++) {
            end += sizes[i] - room[i] * ratio;
            double edge = vertical ? snapPositionY(end) : snapPositionX(end);
            sizes[i] = edge - consumed;
            consumed = edge;
        }
    }

    private static double clampTabWidth(double value, double min, double max) {
        double clamped = value;
        if (min > 0.0 && clamped < min) {
            clamped = min;
        }
        if (max > 0.0 && clamped > max) {
            clamped = max;
        }
        return Math.max(0.0, clamped);
    }

    private double headerInsets(boolean verticalAxis) {
        return verticalAxis
                ? header.snappedTopInset() + header.snappedBottomInset()
                : header.snappedLeftInset() + header.snappedRightInset();
    }

    /** Header cross-axis size: strip height (horizontal) or strip width (vertical). */
    private double computeHeaderThickness() {
        boolean vertical = isVertical();
        double min = getSkinnable().getTabMinWidth();
        double max = getSkinnable().getTabMaxWidth();
        double thick = 0.0;
        for (TabHeaderCell cell : cells) {
            double clampedWidth = clampTabWidth(cell.prefWidth(-1), min, max);
            // Horizontal thickness is the tallest cell measured at its actual (clamped)
            // width, so a wrapped label's second line is included in the header height.
            thick = Math.max(thick, vertical ? clampedWidth : cell.prefHeight(clampedWidth));
        }
        return Math.max(DEFAULT_HEADER_MIN_HEIGHT, thick + headerInsets(!vertical));
    }

    /** Sum of tab sizes along the strip: widths (horizontal) or heights (vertical). */
    private double computeHeaderPrimary(boolean minimum) {
        boolean vertical = isVertical();
        double min = getSkinnable().getTabMinWidth();
        double max = getSkinnable().getTabMaxWidth();
        double sum = 0.0;
        for (TabHeaderCell cell : cells) {
            if (vertical) {
                sum += minimum ? cell.minHeight(-1) : cell.prefHeight(-1);
            } else {
                // Clamp to tabMin/MaxWidth so the reported strip length matches the
                // width the cells are actually laid out at (cellPrimarySizes clamps too).
                double raw = minimum ? cell.minWidth(-1) : cell.prefWidth(-1);
                sum += clampTabWidth(raw, min, max);
            }
        }
        return sum + headerInsets(vertical);
    }

    /** SCROLLABLE header min along the strip: one tab plus the scroll buttons. */
    private double scrollableMinHeaderPrimary() {
        boolean vertical = isVertical();
        double smallest = 0.0;
        boolean first = true;
        for (TabHeaderCell cell : cells) {
            double m = vertical ? cell.minHeight(-1) : cell.minWidth(-1);
            if (first || m < smallest) {
                smallest = m;
                first = false;
            }
        }
        return headerInsets(vertical) + smallest + scrollButtonPrimarySize(previousButton, -1, vertical)
                + scrollButtonPrimarySize(nextButton, -1, vertical);
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinWidth(double height, double topInset, double rightInset,
                                     double bottomInset, double leftInset) {
        double contentSize = currentContent == null ? 0.0 : content.minWidth(-1);
        double inner;
        if (isVertical()) {
            inner = computeHeaderThickness() + contentSize;
        } else {
            double headerSize = isScrollable() ? scrollableMinHeaderPrimary() : computeHeaderPrimary(true);
            inner = Math.max(headerSize, contentSize);
        }
        return leftInset + inner + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        double contentSize = contentPrefWidth();
        double inner = isVertical()
                ? computeHeaderThickness() + contentSize
                : Math.max(computeHeaderPrimary(false), contentSize);
        return leftInset + inner + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinHeight(double width, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        double contentSize = contentHeight(innerWidth(width, leftInset, rightInset), true);
        double inner;
        if (isVertical()) {
            double headerSize = isScrollable() ? scrollableMinHeaderPrimary() : computeHeaderPrimary(true);
            inner = Math.max(headerSize, contentSize);
        } else {
            inner = computeHeaderThickness() + contentSize;
        }
        return topInset + inner + bottomInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset,
                                       double bottomInset, double leftInset) {
        double contentSize = contentHeight(innerWidth(width, leftInset, rightInset), false);
        double inner = isVertical()
                ? Math.max(computeHeaderPrimary(false), contentSize)
                : computeHeaderThickness() + contentSize;
        return topInset + inner + bottomInset;
    }

    // ==================== Accessibility ====================

    /** {@inheritDoc} */
    @Override
    protected Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
        switch (attribute) {
            case FOCUS_ITEM:
                return focusedIndex >= 0 && focusedIndex < cells.size() ? cells.get(focusedIndex) : null;
            case ITEM_COUNT:
                return cells.size();
            case ITEM_AT_INDEX:
                if (parameters != null && parameters.length > 0 && parameters[0] instanceof Integer) {
                    int index = (Integer) parameters[0];
                    return index >= 0 && index < cells.size() ? cells.get(index) : null;
                }
                return null;
            default:
                return super.queryAccessibleAttribute(attribute, parameters);
        }
    }

    // ==================== Dispose ====================

    /** {@inheritDoc} */
    @Override
    protected void disposeSkin() {
        // The slide Timeline is rebuilt many times; stop the current one by reading
        // the live field (a disposer task would hold a stale reference).
        stopSlide();
        // Stop the strip's momentum/glide timers so no frame fires after disposal.
        scrollEngine.dispose();
        stopWatchingLeavingPage();
        // Interrupt first so a mid-flight transition runs its finish action, clearing
        // the transforms it put on the wrappers (dispose() alone stops the timeline
        // without running it). Then dispose the engine.
        contentEngine.interrupt();
        contentEngine.dispose(getSkinnable().getContentAnimation());
        for (TabHeaderCell cell : cells) {
            cell.detach();
        }
        // Hand every page's user content back pristine, then drop the wrappers.
        List<Node> wrappers = new ArrayList<>(content.getChildren());
        content.getChildren().clear();
        for (Node wrapper : wrappers) {
            unwrap((StackPane) wrapper);
        }
        pageWrappers.clear();
        currentContent = null;
    }

    // ==================== Header area ====================

    private final class TabHeaderArea extends Region {
        void updateChildren(List<Node> nodes) {
            getChildren().setAll(nodes);
        }

        /** Lays out the cells, scroll buttons, and indicator in one pass. */
        @Override
        protected void layoutChildren() {
            int count = cells.size();
            double left = snappedLeftInset();
            double right = snappedRightInset();
            double top = snappedTopInset();
            double bottom = snappedBottomInset();
            double innerW = Math.max(0.0, getWidth() - left - right);
            double innerH = Math.max(0.0, getHeight() - top - bottom);

            // Clip to the header rectangle: the mask that hides cells scrolled out of
            // the viewport (SCROLLABLE) or overflowing the control edges.
            headerClip.setWidth(getWidth());
            headerClip.setHeight(getHeight());

            boolean vertical = isVertical();
            // Primary axis = the strip (X for horizontal sides, Y for vertical);
            // cross axis = the header thickness.
            double primaryExtent = vertical ? innerH : innerW;
            double crossExtent = vertical ? innerW : innerH;
            double primaryStart = vertical ? top : left;
            double crossStart = vertical ? left : top;

            if (count == 0 || innerW <= 0.0 || innerH <= 0.0) {
                hideIndicator();
                hideScrollButtons();
                lastViewportPrimary = primaryExtent;
                lastMaxScrollOffset = 0.0;
                return;
            }

            double[] sizes = cellPrimarySizes(primaryExtent, crossExtent, vertical);
            double total = 0.0;
            for (double size : sizes) {
                total += size;
            }

            boolean scrollable = isScrollable();
            boolean overflow = scrollable && total > primaryExtent + GEOMETRY_EPSILON;
            boolean showButtons = false;
            double backSize = 0.0;
            double fwdSize = 0.0;
            if (scrollable) {
                RXTabPane.ScrollButtonPolicy policy = scrollButtonPolicy();
                showButtons = policy == RXTabPane.ScrollButtonPolicy.ALWAYS
                        || (policy == RXTabPane.ScrollButtonPolicy.AUTO && overflow);
                if (showButtons) {
                    backSize = scrollButtonPrimarySize(previousButton, crossExtent, vertical);
                    fwdSize = scrollButtonPrimarySize(nextButton, crossExtent, vertical);
                }
            }
            double viewport = Math.max(0.0, primaryExtent - backSize - fwdSize);
            double viewportStart = primaryStart + backSize;
            double maxOffset = scrollable ? Math.max(0.0, total - viewport) : 0.0;
            lastViewportPrimary = viewport;
            lastMaxScrollOffset = maxOffset;

            int selected = getSkinnable().getSelectedIndex();
            if (scrollable && ensureVisibleRequested && selected >= 0 && selected < count) {
                ensureCellVisible(sizes, selected, viewport);
            }
            ensureVisibleRequested = false;
            scrollOffset = Math.max(0.0, Math.min(scrollOffset, maxOffset));

            // tabAlignment shifts a non-filling STANDARD strip within the header
            // (ignored when SCROLLABLE, or FULL_WIDTH which already fills).
            double alignOffset = 0.0;
            if (!scrollable && getSkinnable().getVariant() != RXTabPane.Variant.FULL_WIDTH) {
                alignOffset = alignmentOffset(Math.max(0.0, primaryExtent - total));
            }
            double cursor = viewportStart - scrollOffset + alignOffset;
            for (int i = 0; i < count; i++) {
                double pos = vertical ? snapPositionY(cursor) : snapPositionX(cursor);
                if (vertical) {
                    cells.get(i).resizeRelocate(crossStart, pos, crossExtent, sizes[i]);
                } else {
                    cells.get(i).resizeRelocate(pos, crossStart, sizes[i], crossExtent);
                }
                cursor = pos + sizes[i];
            }

            layoutScrollButtons(showButtons, vertical, primaryStart, crossStart, crossExtent,
                    backSize, fwdSize, primaryExtent);

            if (selected < 0 || selected >= count) {
                hideIndicator();
                return;
            }
            indicator.setVisible(true);
            positionSelectedIndicator(cells.get(selected), vertical, crossStart, crossExtent);
        }

        /** Nudges {@link #scrollOffset} so the selected cell sits inside the viewport. */
        private void ensureCellVisible(double[] sizes, int selected, double viewport) {
            double cellStart = 0.0;
            for (int i = 0; i < selected; i++) {
                cellStart += sizes[i];
            }
            double cellEnd = cellStart + sizes[selected];
            if (cellStart < scrollOffset) {
                scrollOffset = cellStart;
            } else if (cellEnd > scrollOffset + viewport) {
                scrollOffset = cellEnd - viewport;
            }
        }

        @Override
        protected double computePrefWidth(double height) {
            return isVertical() ? computeHeaderThickness() : computeHeaderPrimary(false);
        }

        @Override
        protected double computePrefHeight(double width) {
            return isVertical() ? computeHeaderPrimary(false) : computeHeaderThickness();
        }
    }

    // ==================== Header cell ====================

    private final class TabHeaderCell extends RXRipplePane {
        private final RXTab tab;
        private final Label label = new Label();
        private final HBox container = new HBox();
        private final RXButton closeButton = new RXButton();
        private final Region closeIcon = new Region();
        private final RXSkinDisposer cellDisposer = new RXSkinDisposer();
        private final EventHandler<MouseEvent> pressHandler;

        private List<String> appliedItemStyleClasses = new ArrayList<>();
        private Tooltip installedTooltip;

        TabHeaderCell(RXTab tab) {
            this.tab = tab;
            pressHandler = event -> {
                if (event.getButton() == MouseButton.PRIMARY) {
                    activateCell(this);
                    // The press stops here, so the pane's tracker is told the focus
                    // came from the pointer. Not in activateCell: screen readers call it too.
                    FocusShownTracker.pressHandled(getSkinnable());
                    event.consume();
                } else if (event.getButton() == MouseButton.MIDDLE && isCloseAllowed(tab)) {
                    requestClose(tab);
                    event.consume();
                }
            };
            getStyleClass().add(TAB_STYLE_CLASS);
            setAccessibleRole(AccessibleRole.TAB_ITEM);
            // Label carries text + graphic and stays mouse-transparent so a press on
            // it selects the tab; the close button stays pickable.
            label.setMouseTransparent(true);
            // Long labels wrap to a second line when the cell is width-constrained
            // (vertical sides, or a tabMaxWidth cap) rather than being truncated. A
            // shrunk STANDARD tab keeps the header height, so its label ends in an
            // ellipsis instead.
            label.setWrapText(true);
            closeIcon.getStyleClass().add("icon");
            closeIcon.setMouseTransparent(true);
            RXSizing.lockToPrefSize(closeIcon);
            closeButton.getStyleClass().add("close-button");
            RXSizing.lockToPrefSize(closeButton);
            closeButton.setGraphic(closeIcon);
            closeButton.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            closeButton.setAccessibleText(Translations.text("RXTabPane.closeButton"));
            // Not a keyboard focus stop (that would break the single-focus tablist);
            // close via mouse / accessibility action / Delete on the selected tab.
            closeButton.setFocusTraversable(false);
            container.getStyleClass().add("container");
            container.getChildren().setAll(label, closeButton);
            setContent(container);

            label.setContentDisplay(tab.getContentDisplay());
            updateLabel();
            updateTooltip();
            updateDisabledState();
            updateMirroredId();
            updateMirroredStyle();
            updateStyleClass();
            updateCloseButton();

            cellDisposer.registerListener(tab.textProperty(), this::updateLabel);
            cellDisposer.registerListener(tab.graphicProperty(), this::updateLabel);
            cellDisposer.registerListener(tab.contentDisplayProperty(),
                    () -> label.setContentDisplay(tab.getContentDisplay()));
            cellDisposer.registerListener(label.contentDisplayProperty(), this::updateTextState);
            cellDisposer.registerListener(tab.disableProperty(), this::updateDisabledState);
            cellDisposer.registerListener(tab.tooltipProperty(), this::updateTooltip);
            cellDisposer.registerListener(tab.contentProperty(), () -> onTabContentChanged(tab));
            cellDisposer.registerListener(tab.closableProperty(), this::updateCloseButton);
            cellDisposer.registerListener(tab.idProperty(), this::updateMirroredId);
            cellDisposer.registerListener(tab.styleProperty(), this::updateMirroredStyle);
            cellDisposer.registerListener(tab.getStyleClass(), this::updateStyleClass);
            cellDisposer.registerEventHandler(this, MouseEvent.MOUSE_PRESSED, pressHandler);
            cellDisposer.registerEventHandler(closeButton, ActionEvent.ACTION, event -> {
                // Re-check the policy (button visibility is a UI hint, not the sole
                // gate) so it matches the middle-click and Delete paths.
                if (isCloseAllowed(tab)) {
                    requestClose(tab);
                }
                event.consume();
            });
            cellDisposer.registerDisposeTask(this::releaseItemResources);
        }

        void updateCloseButton() {
            boolean show = isCloseAllowed(tab);
            closeButton.setVisible(show);
            closeButton.setManaged(show);
        }

        private void updateLabel() {
            label.setText(tab.getText() == null ? "" : tab.getText());
            label.setGraphic(tab.getGraphic());
            updateTextState();
        }

        private void updateTextState() {
            pseudoClassStateChanged(HAS_TEXT_PSEUDO,
                    !label.getText().isEmpty() && label.getContentDisplay() != ContentDisplay.GRAPHIC_ONLY);
        }

        private void updateDisabledState() {
            setDisable(tab.isDisable());
        }

        private void updateMirroredId() {
            setId(tab.getId());
        }

        private void updateMirroredStyle() {
            setStyle(tab.getStyle() == null ? "" : tab.getStyle());
        }

        private void updateStyleClass() {
            // Preserve the structural classes (rx-ripple-pane + tab); replace only the
            // item-contributed extra classes so a colliding item class cannot strip them.
            getStyleClass().removeAll(appliedItemStyleClasses);
            appliedItemStyleClasses = new ArrayList<>();
            for (String styleClass : tab.getStyleClass()) {
                if (!TAB_STYLE_CLASS.equals(styleClass) && !RIPPLE_PANE_STYLE_CLASS.equals(styleClass)) {
                    appliedItemStyleClasses.add(styleClass);
                }
            }
            getStyleClass().addAll(appliedItemStyleClasses);
        }

        private void updateTooltip() {
            Tooltip next = tab.getTooltip();
            if (next == installedTooltip) {
                return;
            }
            if (installedTooltip != null) {
                Tooltip.uninstall(this, installedTooltip);
            }
            installedTooltip = next;
            if (installedTooltip != null) {
                Tooltip.install(this, installedTooltip);
            }
        }

        @Override
        public Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
            switch (attribute) {
                case TEXT:
                    String accessible = tab.getAccessibleText();
                    return accessible != null ? accessible : tab.getText();
                case SELECTED:
                    return tab.isSelected();
                default:
                    return super.queryAccessibleAttribute(attribute, parameters);
            }
        }

        @Override
        public void executeAccessibleAction(AccessibleAction action, Object... parameters) {
            // Windows selects a tab item with REQUEST_FOCUS; macOS maps its press action to FIRE.
            if (action == AccessibleAction.REQUEST_FOCUS || action == AccessibleAction.FIRE) {
                activateCell(this);
                getSkinnable().notifyAccessibleAttributeChanged(AccessibleAttribute.FOCUS_ITEM);
            } else {
                super.executeAccessibleAction(action, parameters);
            }
        }

        void detach() {
            cellDisposer.dispose();
        }

        private void releaseItemResources() {
            setContent(null);
            label.setGraphic(null);
            if (installedTooltip != null) {
                Tooltip.uninstall(this, installedTooltip);
                installedTooltip = null;
            }
        }
    }
}
