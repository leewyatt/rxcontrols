package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXNavigationMenu;
import io.github.leewyatt.rxcontrols.RXNavigationMenu.ShowTrigger;
import io.github.leewyatt.rxcontrols.RXNavigationMenuItem;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXPlacement;
import io.github.leewyatt.rxcontrols.internal.NavigationMenuAccess;
import io.github.leewyatt.rxcontrols.internal.NavigationPanelLayer;
import io.github.leewyatt.rxcontrols.internal.popup.MorphCard;
import io.github.leewyatt.rxcontrols.internal.popup.PopupGeometry;
import io.github.leewyatt.rxcontrols.internal.popup.PopupWidthMode;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.animation.Animation;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.beans.value.ChangeListener;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.event.Event;
import javafx.event.EventHandler;
import javafx.geometry.Bounds;
import javafx.geometry.Dimension2D;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.geometry.Side;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.transform.Transform;
import javafx.stage.Window;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Default skin of {@link RXNavigationMenu}: a row of item nodes in a
 * {@code .container} box, and one {@code .morph-card} card that shows in the
 * navigation layer of the overlay pane above the menu while an item is open.
 *
 * <p>The skin keeps the opening state: closed, waiting to open on hover, open
 * on hover, open on a click (or the keyboard, or {@code show}), and fading
 * out. It writes the menu's {@code activeItem} as the panel opens, moves and
 * closes, and follows {@code show} and {@code hide} through it.</p>
 *
 * <p>JavaFX 17 has no public way to move the focus along the traversal order,
 * so only the moves into and out of the panel are made here; the rest is the
 * scene's own traversal.</p>
 */
public class RXNavigationMenuSkin extends RXSkinBase<RXNavigationMenu> {

    // ==================== Constants ====================

    private static final String ITEM_STYLE_CLASS = "item";
    private static final PseudoClass SHOWING_PSEUDO_CLASS = PseudoClass.getPseudoClass("showing");
    // Between the item and the arrow tip, and between the panel and the
    // edges of the overlay pane.
    private static final double GAP = 4.0;
    private static final double EDGE_MARGIN = 8.0;
    // Entering an item this soon after a panel has closed opens it at once.
    private static final long REOPEN_WINDOW_NANOS = 300_000_000L;

    // ==================== Internal State ====================

    private final HBox container = new HBox();
    private final MorphCard card = new MorphCard();
    private final Map<RXNavigationMenuItem, ItemNode> itemNodes = new IdentityHashMap<>();
    private final PauseTransition openTimer = new PauseTransition();
    private final PauseTransition closeTimer = new PauseTransition();
    private final InvalidationListener skinListener = observable -> activate();
    private boolean activated;
    private boolean disposed;

    // The item waiting for the open delay, the open item (activeItem as this
    // skin set it), and the item whose content the card shows, also while it
    // fades out.
    private RXNavigationMenuItem pendingItem;
    private RXNavigationMenuItem openItem;
    private RXNavigationMenuItem shownItem;
    private boolean hoverOpened;
    private boolean closing;
    private long closedAt;
    private boolean everClosed;

    // The item under the real pointer.
    private RXNavigationMenuItem hoveredItem;
    private double pointerSceneX = Double.NaN;
    private double pointerSceneY = Double.NaN;

    // The panel's size and arrow depth at the last measure; following the item
    // reuses them.
    private Dimension2D shownSize;
    private double shownArrowDepth;

    private NavigationPanelLayer layer;
    private ItemNode followedNode;
    private Scene sessionScene;
    private Window sessionWindow;
    private boolean firstHostCheckDone;
    private Scene watchedScene;
    private Window watchedWindow;

    // Handlers that change their target while the menu is used, added and
    // removed in pairs.
    private final EventHandler<MouseEvent> scenePressFilter = this::onScenePressed;
    private final EventHandler<ScrollEvent> sceneScrollFilter = this::onSceneScrolled;
    private final EventHandler<KeyEvent> sceneEscapeHandler = this::onSceneKeyPressed;
    private final ChangeListener<Node> focusListener = (obs, oldOwner, newOwner) -> onFocusMoved(oldOwner, newOwner);
    private final ChangeListener<Boolean> windowFocusListener = (obs, was, focused) -> {
        if (!focused) {
            endNow();
        }
    };
    private final ChangeListener<Bounds> followedBoundsListener = (obs, oldValue, newValue) -> reposition();
    private final ChangeListener<Transform> menuTransformListener = (obs, oldValue, newValue) -> reposition();
    private final ChangeListener<Bounds> layerBoundsListener = (obs, oldValue, newValue) -> reposition();
    private final InvalidationListener sceneWatch = observable -> watchFirstHostCheck();
    private final InvalidationListener windowWatch = observable -> watchFirstHostCheck();
    private final InvalidationListener showingWatch = observable -> watchFirstHostCheck();

    // ==================== Constructors ====================

    /**
     * Creates the skin for the given menu. The skin builds its nodes once it
     * is installed as the menu's skin.
     *
     * @param control the menu
     */
    public RXNavigationMenuSkin(RXNavigationMenu control) {
        super(control);
        container.getStyleClass().add("container");
        card.setStyleOwner(control);
        // Weak: setSkin drops a skin of the installed class without disposing
        // it, and nothing else may keep such a skin reachable from the menu.
        WeakInvalidationListener weakSkinListener = new WeakInvalidationListener(skinListener);
        control.skinProperty().addListener(weakSkinListener);
        disposer.registerDisposeTask(() -> control.skinProperty().removeListener(weakSkinListener));
    }

    // ==================== Activation ====================

    // A skin is constructed before setSkin installs it, and setSkin ignores a
    // second skin of the installed class. Building the item nodes only once
    // installed keeps a skin that is never installed from taking the items'
    // graphics into its own labels, and runs after the replaced skin has been
    // disposed.
    private void activate() {
        RXNavigationMenu menu = getSkinnable();
        if (activated || disposed || menu == null || menu.getSkin() != this) {
            return;
        }
        activated = true;
        getChildren().add(container);
        syncItems();
        disposer.registerListener(menu.getItems(), this::syncItems);
        disposer.registerListener(menu.activeItemProperty(), (obs, oldItem, newItem) -> onActiveItemChanged(oldItem));
        disposer.registerListener(NavigationMenuAccess.showRequestsOf(menu), this::onShowRequested);
        disposer.registerListener(menu.showTriggerProperty(), this::onShowTriggerChanged);
        // Off the CSS pass that may have changed it: placing the panel applies CSS.
        disposer.registerListener(menu.arrowVisibleProperty(), () -> Platform.runLater(this::refreshArrow));
        disposer.registerListener(menu.disabledProperty(), () -> {
            if (menu.isDisabled()) {
                endNow();
            }
        });
        disposer.registerListener(controlTreeShowingProperty(), () -> {
            if (!controlTreeShowingProperty().get()) {
                endNow();
            }
        });
        disposer.registerListener(menu.hoverProperty(), this::checkHoverZone);
        disposer.registerEventFilter(menu, MouseEvent.MOUSE_MOVED, this::trackPointer);
        disposer.registerListener(card.hoverProperty(), this::checkHoverZone);
        disposer.registerEventFilter(card, MouseEvent.MOUSE_PRESSED, event -> engage());
        disposer.registerEventHandler(card, ActionEvent.ACTION, this::onPanelAction);
        disposer.registerEventHandler(menu, KeyEvent.KEY_PRESSED, this::onItemKeyPressed);
        disposer.registerEventHandler(menu, KeyEvent.KEY_RELEASED, this::onItemKeyReleased);
        // A filter: a control handles Tab itself and moves the focus on,
        // so a handler on the panel would never see it.
        disposer.registerEventFilter(card, KeyEvent.KEY_PRESSED, this::onPanelKeyPressed);
        card.setOnContentResized(this::onContentResized);
        disposer.registerDisposeTask(() -> card.setOnContentResized(null));
        menu.sceneProperty().addListener(sceneWatch);
        disposer.registerDisposeTask(() -> menu.sceneProperty().removeListener(sceneWatch));
        watchFirstHostCheck();
        // An open item set before this skin, by show() or while the previous
        // skin was replaced: open it as show() would, once the CSS pass that
        // may have installed this skin is over.
        if (menu.getActiveItem() != null) {
            Platform.runLater(this::reopenActiveItem);
        }
    }

    private void reopenActiveItem() {
        RXNavigationMenu menu = getSkinnable();
        if (disposed || menu == null || openItem != null) {
            return;
        }
        RXNavigationMenuItem item = menu.getActiveItem();
        if (item != null && !open(item, false, false)) {
            writeActiveItem(null);
        }
    }

    // ==================== Layout ====================

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return leftInset + container.prefWidth(-1) + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset,
                                       double bottomInset, double leftInset) {
        return topInset + container.prefHeight(-1) + bottomInset;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void layoutChildren(double x, double y, double w, double h) {
        container.resizeRelocate(x, y, w, h);
    }

    // ==================== Items ====================

    // Keeps one node per distinct item, in list order: nodes of items that
    // stay are reused, so a reorder does not rebuild them.
    private void syncItems() {
        Set<RXNavigationMenuItem> wanted = new LinkedHashSet<>();
        for (RXNavigationMenuItem item : getSkinnable().getItems()) {
            if (item != null) {
                wanted.add(item);
            }
        }
        List<RXNavigationMenuItem> gone = new ArrayList<>();
        for (RXNavigationMenuItem item : itemNodes.keySet()) {
            if (!wanted.contains(item)) {
                gone.add(item);
            }
        }
        for (RXNavigationMenuItem item : gone) {
            closeItemNow(item);
            if (item == hoveredItem) {
                hoveredItem = null;
            }
            itemNodes.remove(item).release();
        }
        List<Node> ordered = new ArrayList<>(wanted.size());
        for (RXNavigationMenuItem item : wanted) {
            ordered.add(itemNodes.computeIfAbsent(item, ItemNode::new));
        }
        if (!ordered.equals(container.getChildren())) {
            container.getChildren().setAll(ordered);
        }
    }

    private void onItemDisableChanged(RXNavigationMenuItem item) {
        if (item.isDisable()) {
            closeItemNow(item);
        }
    }

    // A content set to null closes the panel at once; another content morphs
    // the open panel to it.
    private void onItemContentChanged(RXNavigationMenuItem item) {
        if (item.getContent() == null) {
            closeItemNow(item);
        } else if (item == openItem && !closing) {
            showPanel(item, menuAnimated());
        }
    }

    private void closeItemNow(RXNavigationMenuItem item) {
        if (item == openItem || item == shownItem) {
            endNow();
        }
        if (item == pendingItem) {
            cancelPending();
        }
    }

    // ==================== Opening ====================

    // Opens the panel for the item, or moves the open panel to it. Returns
    // false when it cannot open.
    private boolean open(RXNavigationMenuItem item, boolean byHover, boolean animate) {
        RXNavigationMenu menu = getSkinnable();
        ItemNode node = itemNodes.get(item);
        if (disposed || node == null || item.getContent() == null || item.isDisable() || menu.isDisabled()
                || !canShowPanel()) {
            return false;
        }
        RXOverlayPane host = NavigationMenuAccess.hostOf(menu);
        if (host == null) {
            NavigationMenuAccess.warnNoHost(menu);
            return false;
        }
        cancelPending();
        closeTimer.stop();
        startSession();
        NavigationPanelLayer target = NavigationMenuAccess.layerOf(host);
        if (card.getParent() != target) {
            detachCard();
            layer = target;
            layer.getChildren().add(card);
            layer.layoutBoundsProperty().addListener(layerBoundsListener);
        }
        openItem = item;
        shownItem = item;
        hoverOpened = byHover;
        closing = false;
        follow(node);
        card.setContentOrientation(menu.getEffectiveNodeOrientation());
        if (!showPanel(item, animate)) {
            return false;
        }
        // Runs the application's listeners: a listener that opens another item
        // or closes the panel has done so by the time this returns.
        writeActiveItem(item);
        return true;
    }

    // Measures the item's content and shows it at its place. Returns false
    // when the panel is no longer this item's.
    private boolean showPanel(RXNavigationMenuItem item, boolean animate) {
        ItemNode node = itemNodes.get(item);
        if (node == null || layer == null) {
            return false;
        }
        returnFocus(node, item.getContent());
        // Moving the focus runs the application's code, such as a field
        // committing its value; it may have closed the panel or opened another.
        if (layer == null || openItem != item) {
            return false;
        }
        shownSize = card.measure(item.getContent());
        shownArrowDepth = getSkinnable().isArrowVisible() ? card.arrowDepth(Side.TOP) : 0.0;
        Placement placement = placementFor(node);
        card.show(item.getContent(), placement.bounds(), placement.tip(), animate);
        return true;
    }

    private void onActiveItemChanged(RXNavigationMenuItem oldItem) {
        refreshShowing(oldItem);
        RXNavigationMenu menu = getSkinnable();
        if (disposed || menu == null) {
            return;
        }
        RXNavigationMenuItem now = menu.getActiveItem();
        refreshShowing(now);
        if (now == openItem) {
            return;
        }
        // Set from outside: show() or hide().
        if (now == null) {
            close(true);
        } else if (!open(now, false, menuAnimated())) {
            writeActiveItem(openItem);
        }
    }

    // show() on the open item: it now stays open when the pointer leaves.
    private void onShowRequested() {
        if (openItem != null && openItem == getSkinnable().getActiveItem()) {
            engage();
        }
    }

    private void onShowTriggerChanged() {
        if (trigger() == ShowTrigger.CLICK) {
            cancelPending();
            engage();
        }
    }

    // An opening on hover becomes one on a click: leaving no longer closes it.
    private void engage() {
        if (openItem != null && hoverOpened) {
            hoverOpened = false;
            closeTimer.stop();
        }
    }

    // Enter, Space and assistive technology on an item with a panel: open it
    // as a click, or close it when it is open on a click already.
    private void toggle(RXNavigationMenuItem item) {
        if (item == openItem && !hoverOpened) {
            close(true);
        } else {
            open(item, false, menuAnimated());
        }
    }

    // ==================== Closing ====================

    // Closes the open panel. Hover does not reopen it under a still pointer: JavaFX
    // only fires MOUSE_ENTERED again after the pointer has left the item.
    private void close(boolean animate) {
        if (openItem == null) {
            return;
        }
        cancelPending();
        closeTimer.stop();
        closedAt = System.nanoTime();
        everClosed = true;
        ItemNode node = itemNodes.get(openItem);
        unfollow();
        openItem = null;
        hoverOpened = false;
        boolean fade = animate && menuAnimated();
        closing = fade;
        returnFocus(node, null);
        card.hide(fade, this::onPanelHidden);
        writeActiveItem(null);
    }

    // Closes at once, also a panel that is fading out, and stops waiting.
    private void endNow() {
        cancelPending();
        if (openItem != null) {
            close(false);
        } else if (closing) {
            card.hide(false, this::onPanelHidden);
        }
    }

    private void onPanelHidden() {
        closing = false;
        shownItem = null;
        shownSize = null;
        detachCard();
        endSessionIfIdle();
    }

    // A content leaving the panel, as it closes or as another content shows,
    // stays in the scene until it has faded out, and its focused node takes
    // keys until then; once it is gone, JavaFX would move the focus somewhere
    // else. A focus inside it goes to the item first. A focus in the content
    // that stays keeps its place.
    private void returnFocus(ItemNode node, Node staying) {
        Scene scene = getSkinnable().getScene();
        Node owner = scene == null ? null : scene.getFocusOwner();
        if (node != null && isInside(owner, card) && !isInside(owner, staying)) {
            node.requestFocus();
        }
    }

    private void detachCard() {
        if (layer != null) {
            layer.layoutBoundsProperty().removeListener(layerBoundsListener);
            layer.getChildren().remove(card);
            layer = null;
        }
    }

    private void cancelPending() {
        openTimer.stop();
        if (pendingItem != null) {
            pendingItem = null;
            endSessionIfIdle();
        }
    }

    // ==================== Hover ====================

    private void onItemEntered(ItemNode node, MouseEvent event) {
        // A touch also sends mouse events; a tap is not a hover.
        if (event.isSynthesized()) {
            return;
        }
        RXNavigationMenuItem item = node.item;
        hoveredItem = item;
        if (!node.hasPanel()) {
            checkHoverZone();
            return;
        }
        if (openItem != null) {
            if (item != openItem) {
                open(item, hoverOpened, menuAnimated());
            } else {
                closeTimer.stop();
            }
            return;
        }
        Duration delay = getSkinnable().getShowDelay();
        if (trigger() != ShowTrigger.HOVER || (delay != null && delay.isIndefinite())) {
            return;
        }
        if (everClosed && System.nanoTime() - closedAt < REOPEN_WINDOW_NANOS) {
            open(item, true, menuAnimated());
            return;
        }
        pendingItem = item;
        startSession();
        schedule(openTimer, delay, RXNavigationMenu.DEFAULT_SHOW_DELAY, this::onOpenDelayElapsed);
    }

    private void onItemExited(ItemNode node) {
        RXNavigationMenuItem item = node.item;
        if (hoveredItem == item) {
            hoveredItem = null;
        }
        if (pendingItem == item) {
            cancelPending();
        }
        checkHoverZone();
    }

    private void trackPointer(MouseEvent event) {
        pointerSceneX = event.getSceneX();
        pointerSceneY = event.getSceneY();
        checkHoverZone();
    }

    private void onOpenDelayElapsed() {
        RXNavigationMenuItem item = pendingItem;
        pendingItem = null;
        if (item != null && item == hoveredItem && openItem == null) {
            open(item, true, menuAnimated());
        }
        endSessionIfIdle();
    }

    // Starts the close delay when the pointer has left the hover zone, from
    // the first time it left; stops it when the pointer is back.
    private void checkHoverZone() {
        if (openItem == null || !hoverOpened) {
            return;
        }
        if (inHoverZone()) {
            closeTimer.stop();
        } else if (closeTimer.getStatus() != Animation.Status.RUNNING) {
            schedule(closeTimer, getSkinnable().getHideDelay(), RXNavigationMenu.DEFAULT_HIDE_DELAY,
                    this::onCloseDelayElapsed);
        }
    }

    private void onCloseDelayElapsed() {
        if (openItem != null && hoverOpened && !inHoverZone()) {
            close(true);
        }
    }

    // The panel, and the bar except its links and disabled items. A disabled
    // node is never picked, so the pointer over one shows only as the bar's
    // hover, and its position tells the two apart.
    private boolean inHoverZone() {
        if (card.isHover()) {
            return true;
        }
        if (!getSkinnable().isHover()) {
            return false;
        }
        for (ItemNode node : itemNodes.values()) {
            if (!node.hasPanel() && node.isHover()) {
                return false;
            }
            if (node.isDisable() && node.containsScenePoint(pointerSceneX, pointerSceneY)) {
                return false;
            }
        }
        return true;
    }

    // ==================== Pointer presses ====================

    private void onItemPressed(ItemNode node, MouseEvent event) {
        if (event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        node.requestFocus();
        if (!node.hasPanel()) {
            cancelPending();
            close(true);
            return;
        }
        toggle(node.item);
    }

    private void onItemClicked(ItemNode node, MouseEvent event) {
        if (event.getButton() == MouseButton.PRIMARY && !node.hasPanel()) {
            fireAction(node.item);
        }
    }

    private void fireAction(RXNavigationMenuItem item) {
        EventHandler<ActionEvent> handler = item.getOnAction();
        if (handler != null) {
            handler.handle(new ActionEvent(item, getSkinnable()));
        }
    }

    private void onScenePressed(MouseEvent event) {
        if (openItem == null && pendingItem == null) {
            return;
        }
        Node target = event.getTarget() instanceof Node node ? node : null;
        if (isInside(target, getSkinnable()) || isInside(target, card)) {
            return;
        }
        cancelPending();
        close(true);
    }

    private void onSceneScrolled(ScrollEvent event) {
        if (openItem == null && pendingItem == null) {
            return;
        }
        Node target = event.getTarget() instanceof Node node ? node : null;
        if (isInside(target, card)) {
            return;
        }
        cancelPending();
        close(true);
    }

    private void onPanelAction(ActionEvent event) {
        if (openItem != null && getSkinnable().isHideOnAction()
                && (event.getTarget() instanceof Button || event.getTarget() instanceof Hyperlink)) {
            close(true);
        }
    }

    // ==================== Keyboard ====================

    // Keys on an item, which has the focus; they bubble up to the menu.
    private void onItemKeyPressed(KeyEvent event) {
        if (!(event.getTarget() instanceof ItemNode node) || event.isControlDown() || event.isAltDown()
                || event.isMetaDown()) {
            return;
        }
        RXNavigationMenuItem item = node.item;
        KeyCode code = event.getCode();
        boolean rtl = getSkinnable().getEffectiveNodeOrientation() == NodeOrientation.RIGHT_TO_LEFT;
        if (code == KeyCode.TAB) {
            // Into the panel: forward from its item, backward from the item after it.
            boolean intoPanel = openItem != null && !closing
                    && (event.isShiftDown() ? nextItem(openItem) == item : openItem == item);
            if (intoPanel && focusPanel(!event.isShiftDown())) {
                event.consume();
            }
            return;
        }
        if (event.isShiftDown()) {
            return;
        }
        switch (code) {
            case ENTER:
                activateItem(node);
                event.consume();
                break;
            case SPACE:
                // Fires on release, as a button does.
                event.consume();
                break;
            case DOWN:
                if (node.hasPanel()) {
                    if (item != openItem || closing) {
                        open(item, false, menuAnimated());
                    } else {
                        engage();
                    }
                    if (item == openItem) {
                        focusPanel(true);
                    }
                    event.consume();
                }
                break;
            case LEFT:
            case RIGHT:
                focusItem(code == KeyCode.RIGHT != rtl ? nextItem(item) : previousItem(item));
                event.consume();
                break;
            case HOME:
                focusItem(firstItem());
                event.consume();
                break;
            case END:
                focusItem(lastItem());
                event.consume();
                break;
            default:
                break;
        }
    }

    private void onItemKeyReleased(KeyEvent event) {
        if (event.getTarget() instanceof ItemNode node && event.getCode() == KeyCode.SPACE && !event.isShiftDown()
                && !event.isControlDown() && !event.isAltDown() && !event.isMetaDown()) {
            activateItem(node);
            event.consume();
        }
    }

    private void activateItem(ItemNode node) {
        if (node.hasPanel()) {
            toggle(node.item);
        } else {
            fireAction(node.item);
        }
    }

    // Tab out of the panel's ends: from its last node to the next item, from
    // its first node back to its own item. Anywhere else the scene traverses.
    private void onPanelKeyPressed(KeyEvent event) {
        if (event.getCode() != KeyCode.TAB || openItem == null || closing || event.isControlDown()
                || event.isAltDown() || event.isMetaDown()) {
            return;
        }
        List<Node> focusables = focusablesOf(openItem.getContent());
        Scene scene = getSkinnable().getScene();
        int index = scene == null ? -1 : focusables.indexOf(scene.getFocusOwner());
        ItemNode node = itemNodes.get(openItem);
        if (index < 0 || node == null) {
            return;
        }
        if (event.isShiftDown()) {
            if (index == 0) {
                node.requestFocus();
                event.consume();
            }
            return;
        }
        if (index < focusables.size() - 1) {
            return;
        }
        event.consume();
        RXNavigationMenuItem next = nextItem(openItem);
        if (next != null) {
            focusItem(next);
            return;
        }
        // The last item: the scene's traversal goes on from it, past the bar.
        // The panel closes first, as it comes last in the traversal order and
        // would take the focus back.
        node.requestFocus();
        endNow();
        Event.fireEvent(node, new KeyEvent(KeyEvent.KEY_PRESSED, KeyEvent.CHAR_UNDEFINED, "", KeyCode.TAB,
                false, false, false, false));
    }

    // An Escape that nothing in the scene used closes the open panel, wherever
    // the focus is.
    private void onSceneKeyPressed(KeyEvent event) {
        if (event.getCode() == KeyCode.ESCAPE && openItem != null && !closing) {
            close(true);
            event.consume();
        }
    }

    // The focus moving from one node to another outside the bar and the panel
    // means the user has left. A change from or to no focus owner is JavaFX
    // settling the focus itself.
    private void onFocusMoved(Node oldOwner, Node newOwner) {
        if (oldOwner == null || newOwner == null || isInside(newOwner, getSkinnable())) {
            return;
        }
        if (isInside(newOwner, card)) {
            engage();
            return;
        }
        endNow();
    }

    private boolean focusPanel(boolean first) {
        List<Node> focusables = openItem == null ? List.of() : focusablesOf(openItem.getContent());
        if (focusables.isEmpty()) {
            return false;
        }
        focusables.get(first ? 0 : focusables.size() - 1).requestFocus();
        return true;
    }

    private void focusItem(RXNavigationMenuItem item) {
        ItemNode node = item == null ? null : itemNodes.get(item);
        if (node != null) {
            node.requestFocus();
        }
    }

    // The items that can take the focus, in bar order.
    private List<RXNavigationMenuItem> focusableItems() {
        List<RXNavigationMenuItem> items = new ArrayList<>();
        for (Node child : container.getChildren()) {
            if (child instanceof ItemNode node && !node.isDisabled() && node.isVisible()) {
                items.add(node.item);
            }
        }
        return items;
    }

    private RXNavigationMenuItem nextItem(RXNavigationMenuItem item) {
        List<RXNavigationMenuItem> items = focusableItems();
        int index = items.indexOf(item);
        return index >= 0 && index < items.size() - 1 ? items.get(index + 1) : null;
    }

    private RXNavigationMenuItem previousItem(RXNavigationMenuItem item) {
        List<RXNavigationMenuItem> items = focusableItems();
        int index = items.indexOf(item);
        return index > 0 ? items.get(index - 1) : null;
    }

    private RXNavigationMenuItem firstItem() {
        List<RXNavigationMenuItem> items = focusableItems();
        return items.isEmpty() ? null : items.get(0);
    }

    private RXNavigationMenuItem lastItem() {
        List<RXNavigationMenuItem> items = focusableItems();
        return items.isEmpty() ? null : items.get(items.size() - 1);
    }

    // Visible, enabled and focus traversable, in tree order.
    private static List<Node> focusablesOf(Node content) {
        List<Node> out = new ArrayList<>();
        collectFocusable(content, out);
        return out;
    }

    private static void collectFocusable(Node node, List<Node> out) {
        if (node == null || !node.isVisible() || node.isDisabled()) {
            return;
        }
        if (node.isFocusTraversable()) {
            out.add(node);
        }
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                collectFocusable(child, out);
            }
        }
    }

    // ==================== Geometry ====================

    private record Placement(Rectangle2D bounds, Point2D tip) {
    }

    // Centered below the item, kept inside the overlay pane, above the item
    // when there is room only there. The gap ends at the arrow's tip.
    private Placement placementFor(ItemNode node) {
        RXNavigationMenu menu = getSkinnable();
        Bounds anchor = layer.sceneToLocal(node.localToScene(node.getLayoutBounds()));
        Bounds area = layer.getLayoutBounds();
        boolean arrow = menu.isArrowVisible();
        Window window = menu.getScene() == null ? null : menu.getScene().getWindow();
        double scaleX = window == null ? 1.0 : window.getRenderScaleX();
        double scaleY = window == null ? 1.0 : window.getRenderScaleY();
        PopupGeometry.Result result = PopupGeometry.resolve(
                anchor.getMinX(), anchor.getMinY(), anchor.getWidth(), anchor.getHeight(),
                shownSize.getWidth(), shownSize.getHeight(),
                area.getMinX() + EDGE_MARGIN, area.getMinY() + EDGE_MARGIN,
                area.getMaxX() - EDGE_MARGIN, area.getMaxY() - EDGE_MARGIN,
                RXPlacement.BOTTOM, PopupWidthMode.PREF_CONTENT,
                0.0, GAP + (arrow ? shownArrowDepth : 0.0),
                menu.getEffectiveNodeOrientation() == NodeOrientation.RIGHT_TO_LEFT, scaleX, scaleY);
        Rectangle2D bounds = new Rectangle2D(result.anchorX, result.anchorY, result.width, result.height);
        Point2D tip = null;
        if (arrow) {
            double centerX = anchor.getMinX() + anchor.getWidth() / 2.0;
            tip = new Point2D(centerX, result.after ? anchor.getMaxY() + GAP : anchor.getMinY() - GAP);
        }
        return new Placement(bounds, tip);
    }

    // The item moved or resized, the menu moved, or the pane resized: the
    // panel goes straight to its new place.
    private void reposition() {
        if (openItem == null || closing || shownSize == null || layer == null) {
            return;
        }
        ItemNode node = itemNodes.get(openItem);
        if (node != null) {
            Placement placement = placementFor(node);
            card.place(placement.bounds(), placement.tip());
        }
    }

    private void refreshArrow() {
        if (disposed || openItem == null || closing || layer == null) {
            return;
        }
        shownArrowDepth = getSkinnable().isArrowVisible() ? card.arrowDepth(Side.TOP) : 0.0;
        reposition();
    }

    private void onContentResized() {
        if (!disposed && openItem != null && !closing) {
            showPanel(openItem, menuAnimated());
        }
    }

    // Lazy properties notify only while valid; a change listener reads the
    // new value every time, so it keeps notifying.
    private void follow(ItemNode node) {
        if (followedNode == node) {
            return;
        }
        unfollow();
        followedNode = node;
        node.boundsInParentProperty().addListener(followedBoundsListener);
        getSkinnable().localToSceneTransformProperty().addListener(menuTransformListener);
    }

    private void unfollow() {
        if (followedNode != null) {
            followedNode.boundsInParentProperty().removeListener(followedBoundsListener);
            followedNode = null;
            getSkinnable().localToSceneTransformProperty().removeListener(menuTransformListener);
        }
    }

    // ==================== Session ====================

    // The scene and window handlers live from leaving the closed state until
    // the panel is fully closed again.
    private void startSession() {
        if (sessionScene != null) {
            return;
        }
        Scene scene = getSkinnable().getScene();
        if (scene == null) {
            return;
        }
        sessionScene = scene;
        scene.addEventFilter(MouseEvent.MOUSE_PRESSED, scenePressFilter);
        scene.addEventFilter(ScrollEvent.SCROLL, sceneScrollFilter);
        // A handler, not a filter: what the focus is on uses an Escape first.
        scene.addEventHandler(KeyEvent.KEY_PRESSED, sceneEscapeHandler);
        scene.focusOwnerProperty().addListener(focusListener);
        sessionWindow = scene.getWindow();
        if (sessionWindow != null) {
            sessionWindow.focusedProperty().addListener(windowFocusListener);
        }
    }

    private void endSessionIfIdle() {
        if (openItem == null && pendingItem == null && !closing) {
            endSession();
        }
    }

    private void endSession() {
        if (sessionScene != null) {
            sessionScene.removeEventFilter(MouseEvent.MOUSE_PRESSED, scenePressFilter);
            sessionScene.removeEventFilter(ScrollEvent.SCROLL, sceneScrollFilter);
            sessionScene.removeEventHandler(KeyEvent.KEY_PRESSED, sceneEscapeHandler);
            sessionScene.focusOwnerProperty().removeListener(focusListener);
            sessionScene = null;
        }
        if (sessionWindow != null) {
            sessionWindow.focusedProperty().removeListener(windowFocusListener);
            sessionWindow = null;
        }
    }

    // ==================== Host check ====================

    // Once the menu is in a scene whose window shows, it checks for an
    // overlay pane once, to warn early.
    private void watchFirstHostCheck() {
        RXNavigationMenu menu = getSkinnable();
        if (firstHostCheckDone || disposed || menu == null) {
            unwatchFirstHostCheck();
            return;
        }
        Scene scene = menu.getScene();
        if (watchedScene != scene) {
            if (watchedScene != null) {
                watchedScene.windowProperty().removeListener(windowWatch);
            }
            watchedScene = scene;
            if (scene != null) {
                scene.windowProperty().addListener(windowWatch);
            }
        }
        Window window = scene == null ? null : scene.getWindow();
        if (watchedWindow != window) {
            if (watchedWindow != null) {
                watchedWindow.showingProperty().removeListener(showingWatch);
            }
            watchedWindow = window;
            if (window != null) {
                window.showingProperty().addListener(showingWatch);
            }
        }
        if (window != null && window.isShowing()) {
            firstHostCheckDone = true;
            unwatchFirstHostCheck();
            if (NavigationMenuAccess.hostOf(menu) == null) {
                NavigationMenuAccess.warnNoHost(menu);
            }
        }
    }

    private void unwatchFirstHostCheck() {
        if (watchedScene != null) {
            watchedScene.windowProperty().removeListener(windowWatch);
            watchedScene = null;
        }
        if (watchedWindow != null) {
            watchedWindow.showingProperty().removeListener(showingWatch);
            watchedWindow = null;
        }
    }

    // ==================== Helpers ====================

    private ShowTrigger trigger() {
        ShowTrigger value = getSkinnable().getShowTrigger();
        return value == null ? RXNavigationMenu.DEFAULT_SHOW_TRIGGER : value;
    }

    private boolean menuAnimated() {
        return getSkinnable().isAnimated();
    }

    private boolean canShowPanel() {
        Scene scene = getSkinnable().getScene();
        Window window = scene == null ? null : scene.getWindow();
        return window != null && window.isShowing() && controlTreeShowingProperty().get();
    }

    private void writeActiveItem(RXNavigationMenuItem item) {
        RXNavigationMenu menu = getSkinnable();
        if (menu != null && menu.getActiveItem() != item) {
            NavigationMenuAccess.setActiveItem(menu, item);
        }
    }

    private void refreshShowing(RXNavigationMenuItem item) {
        ItemNode node = item == null ? null : itemNodes.get(item);
        if (node != null) {
            node.refreshShowing();
        }
    }

    private static boolean isInside(Node node, Node root) {
        for (Node n = node; n != null; n = n.getParent()) {
            if (n == root) {
                return true;
            }
        }
        return false;
    }

    // Runs the action after the delay: null or unknown means the default, zero
    // or less runs it at once, and an indefinite delay never runs it.
    private static void schedule(PauseTransition timer, Duration delay, Duration fallback, Runnable action) {
        timer.stop();
        Duration value = delay == null || delay.isUnknown() ? fallback : delay;
        if (value.isIndefinite()) {
            return;
        }
        if (value.lessThanOrEqualTo(Duration.ZERO)) {
            action.run();
            return;
        }
        timer.setDuration(value);
        timer.setOnFinished(event -> action.run());
        timer.playFromStart();
    }

    // ==================== Disposal ====================

    /**
     * {@inheritDoc}
     */
    @Override
    protected void disposeSkin() {
        disposed = true;
        openTimer.stop();
        closeTimer.stop();
        pendingItem = null;
        card.hide(false, null);
        detachCard();
        unfollow();
        endSession();
        unwatchFirstHostCheck();
        openItem = null;
        closing = false;
        shownItem = null;
        for (ItemNode node : itemNodes.values()) {
            node.release();
        }
        itemNodes.clear();
        container.getChildren().clear();
        getChildren().remove(container);
        // Runs the application's listeners; this skin no longer answers them.
        writeActiveItem(null);
    }

    // ==================== Item node ====================

    // The node of one item in the bar: the item's text and graphic, and for an
    // item with content a small arrow after them.
    private final class ItemNode extends HBox {

        private final RXNavigationMenuItem item;
        private final Label label = new Label();
        private final RXSkinDisposer nodeDisposer = new RXSkinDisposer();
        // Created when the item first has content.
        private Region arrow;
        private List<String> mirroredStyleClasses = new ArrayList<>();

        private ItemNode(RXNavigationMenuItem item) {
            this.item = item;
            getStyleClass().add(ITEM_STYLE_CLASS);
            setFocusTraversable(true);
            getChildren().add(label);
            nodeDisposer.registerBinding(label.textProperty(), item.textProperty());
            // Unbinding leaves the graphic in the label; give it back. The
            // tasks run in reverse, so this one runs after the unbind.
            nodeDisposer.registerDisposeTask(() -> label.setGraphic(null));
            nodeDisposer.registerBinding(label.graphicProperty(), item.graphicProperty());
            nodeDisposer.registerBinding(disableProperty(), item.disableProperty());
            nodeDisposer.registerListener(item.contentProperty(), () -> {
                refreshContent();
                onItemContentChanged(item);
            });
            nodeDisposer.registerListener(item.disableProperty(), () -> onItemDisableChanged(item));
            nodeDisposer.registerListener(item.idProperty(), () -> setId(item.getId()));
            nodeDisposer.registerListener(item.styleProperty(),
                    () -> setStyle(item.getStyle() == null ? "" : item.getStyle()));
            nodeDisposer.registerListener(item.getStyleClass(), this::refreshStyleClass);
            nodeDisposer.registerListener(item.accessibleTextProperty(),
                    () -> notifyAccessibleAttributeChanged(AccessibleAttribute.TEXT));
            nodeDisposer.registerListener(item.textProperty(),
                    () -> notifyAccessibleAttributeChanged(AccessibleAttribute.TEXT));
            nodeDisposer.registerEventHandler(this, MouseEvent.MOUSE_ENTERED, event -> onItemEntered(this, event));
            nodeDisposer.registerEventHandler(this, MouseEvent.MOUSE_EXITED, event -> onItemExited(this));
            nodeDisposer.registerEventHandler(this, MouseEvent.MOUSE_PRESSED, event -> onItemPressed(this, event));
            nodeDisposer.registerEventHandler(this, MouseEvent.MOUSE_CLICKED, event -> onItemClicked(this, event));
            setId(item.getId());
            setStyle(item.getStyle() == null ? "" : item.getStyle());
            refreshStyleClass();
            refreshContent();
            refreshShowing();
        }

        private boolean hasPanel() {
            return item.getContent() != null;
        }

        private boolean containsScenePoint(double sceneX, double sceneY) {
            if (Double.isNaN(sceneX) || Double.isNaN(sceneY)) {
                return false;
            }
            Point2D local = sceneToLocal(sceneX, sceneY);
            return local != null && getLayoutBounds().contains(local);
        }

        private void refreshContent() {
            if (hasPanel()) {
                if (arrow == null) {
                    arrow = RXSizing.lockToPrefSize(new Region());
                    arrow.getStyleClass().add("arrow");
                    arrow.setMouseTransparent(true);
                }
                if (arrow.getParent() != this) {
                    getChildren().add(arrow);
                }
            } else if (arrow != null) {
                getChildren().remove(arrow);
            }
            setAccessibleRole(hasPanel() ? AccessibleRole.BUTTON : AccessibleRole.HYPERLINK);
        }

        private void refreshShowing() {
            RXNavigationMenu menu = getSkinnable();
            pseudoClassStateChanged(SHOWING_PSEUDO_CLASS, menu != null && menu.getActiveItem() == item);
            notifyAccessibleAttributeChanged(AccessibleAttribute.EXPANDED);
        }

        // The structural class stays; only the item's own classes are mirrored,
        // so an item class that collides with it cannot strip it.
        private void refreshStyleClass() {
            getStyleClass().removeAll(mirroredStyleClasses);
            mirroredStyleClasses = new ArrayList<>();
            for (String styleClass : item.getStyleClass()) {
                if (!ITEM_STYLE_CLASS.equals(styleClass)) {
                    mirroredStyleClasses.add(styleClass);
                }
            }
            getStyleClass().addAll(mirroredStyleClasses);
        }

        private void release() {
            nodeDisposer.dispose();
        }

        @Override
        public Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
            switch (attribute) {
                case TEXT:
                    return item.getAccessibleText() != null ? item.getAccessibleText() : item.getText();
                case EXPANDED:
                    RXNavigationMenu menu = getSkinnable();
                    return hasPanel() && menu != null && menu.getActiveItem() == item;
                default:
                    return super.queryAccessibleAttribute(attribute, parameters);
            }
        }

        @Override
        public void executeAccessibleAction(AccessibleAction action, Object... parameters) {
            if (action != AccessibleAction.FIRE) {
                super.executeAccessibleAction(action, parameters);
                return;
            }
            // Assistive technology can fire a disabled item; like a disabled
            // button or link, it does nothing then.
            if (isDisabled()) {
                return;
            }
            if (hasPanel()) {
                toggle(item);
            } else {
                fireAction(item);
            }
        }
    }
}
