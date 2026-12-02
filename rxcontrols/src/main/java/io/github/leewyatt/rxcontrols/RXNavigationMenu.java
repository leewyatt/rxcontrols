package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.NavigationMenuAccess;
import io.github.leewyatt.rxcontrols.internal.NavigationPanelLayer;
import io.github.leewyatt.rxcontrols.internal.RXResources;
import io.github.leewyatt.rxcontrols.skins.RXNavigationMenuSkin;
import javafx.beans.DefaultProperty;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.value.WritableValue;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.css.CssMetaData;
import javafx.css.PseudoClass;
import javafx.css.Styleable;
import javafx.css.StyleableBooleanProperty;
import javafx.css.StyleableProperty;
import javafx.css.converter.BooleanConverter;
import javafx.scene.control.Control;
import javafx.scene.control.Skin;
import javafx.stage.Window;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.logging.Logger;

/**
 * A horizontal navigation bar whose items share one panel, as on many web
 * sites: while the panel is open, moving to another item does not close it
 * and open another, but slides and resizes the panel to that item's content,
 * with the arrow following. An item with {@link RXNavigationMenuItem#contentProperty()
 * content} opens the panel; an item without is a link.
 *
 * <pre>{@code
 * RXNavigationMenu menu = new RXNavigationMenu(
 *         RXNavigationMenuItem.of("Products", productsGrid),
 *         RXNavigationMenuItem.of("Developers", developerLinks),
 *         RXNavigationMenuItem.of("Pricing"));
 * stage.setScene(new Scene(new RXOverlayPane(page)));
 * }</pre>
 *
 * <p>By default the panel opens when the pointer rests on an item, and a click
 * or the keyboard opens it too ({@link OpenTrigger}). The open item is
 * {@link #activeItemProperty() activeItem}; {@link #show(RXNavigationMenuItem)}
 * and {@link #hide()} open and close the panel from code.</p>
 *
 * <h2>Where the panel shows</h2>
 * The panel shows in the nearest {@link RXOverlayPane} above the menu, usually
 * the one wrapping the scene root; for a menu inside a popup window, wrap the
 * popup's content too. Without one, the panel does not open and a warning is
 * logged once for the menu, and {@code show} throws.
 *
 * <ul>
 *   <li>The panel stays inside that pane, usually the window: it is kept within
 *       its edges, and what still does not fit is cut off, on the right for a
 *       wide panel and at the bottom for a tall one; a tall content gets the
 *       smaller height, so a content in a {@code ScrollPane} scrolls. Use
 *       {@link RXPopover} for something that has to reach out of the
 *       window.</li>
 *   <li>The pane must not be translated, scaled or otherwise transformed. In a
 *       {@code SubScene}, the panel's position is not guaranteed.</li>
 *   <li>A content node can be in one place only: one that the application
 *       moves elsewhere leaves an empty panel. It cannot be the root of a
 *       scene.</li>
 * </ul>
 *
 * <h2>Closing</h2>
 * The panel closes when the pointer leaves the items and the panel (for an
 * opening on hover), on a press outside the bar and the panel, on a scroll
 * outside the panel, on Escape, when the focus moves to a node outside them,
 * and when the window loses the focus. With
 * {@link #hideOnActionProperty() hideOnAction}, an action of a button or
 * hyperlink in the panel closes it too.
 *
 * <h2>Keyboard</h2>
 * Tab moves from an item with an open panel into the panel, and from the last
 * node of the panel on to the next item. While the panel is open, Tab from the
 * last node of the page, or Shift+Tab from the first, also goes into the panel,
 * as the panel comes last in the focus order. Enter and Space open and close
 * an item's panel, Down opens it and moves the focus into it, Left and Right,
 * Home and End move between the items. While the panel is open, an Escape that
 * nothing in the scene has used closes it, wherever the focus is; a shortcut
 * on Escape does not run then. A text field with a text formatter in the panel
 * keeps every Escape to itself, so there a click outside or Tab closes the
 * panel.
 *
 * <h2>Styling</h2>
 * The panel is {@code .rx-navigation-menu > .morph-card}, its content wrapper
 * {@code .morph-card > .viewport > .content-wrapper} and its arrow
 * {@code .morph-card > .arrow}; one menu's panel can be styled through the menu's
 * own style class, as in {@code .my-nav > .morph-card}. The panel takes fonts and
 * looked-up colors from the menu, but style sheets only from the scene and the
 * overlay pane and its parents: a style sheet added to the menu or to a
 * container around it inside the pane does not reach the panel. A panel rule
 * on a pseudo-class of the menu, such as {@code .rx-navigation-menu:hover >
 * .morph-card}, is not guaranteed to apply, and a change to the menu's style
 * classes or style while the panel is open reaches the panel the next time it
 * opens.
 *
 * <h2>Two menus</h2>
 * Each menu closes its own panel by the rules above, so a press in one menu,
 * or the focus moving into it, closes the open panel of another. Hovering
 * does not: a panel opened on hover closes after its close delay and can
 * overlap briefly with the other menu's, and one opened on a click, the
 * keyboard or {@code show} stays open beside it until such a press or focus
 * move.
 */
@DefaultProperty("items")
public class RXNavigationMenu extends Control {

    /**
     * What opens an item's panel.
     */
    public enum OpenTrigger {
        /**
         * Resting the pointer on an item for the {@link #openDelayProperty()
         * openDelay} opens its panel, and leaving the items and the panel closes
         * it after the {@link #closeDelayProperty() closeDelay}. A click or the
         * keyboard opens it too, and then leaving does not close it.
         */
        HOVER,
        /**
         * Only a click or the keyboard opens a panel. While it is open, the
         * pointer moving onto another item switches to that item at once, and
         * leaving does not close it.
         */
        CLICK
    }

    // ==================== Constants ====================

    private static final String DEFAULT_STYLE_CLASS = "rx-navigation-menu";
    private static final PseudoClass SHOWING_PSEUDO_CLASS = PseudoClass.getPseudoClass("showing");
    private static final Logger LOGGER = Logger.getLogger(RXNavigationMenu.class.getName());

    /**
     * Default open trigger, also the {@code null} fallback.
     */
    public static final OpenTrigger DEFAULT_OPEN_TRIGGER = OpenTrigger.HOVER;
    /**
     * Default open delay, also the {@code null} fallback.
     */
    public static final Duration DEFAULT_OPEN_DELAY = Duration.millis(150.0);
    /**
     * Default close delay, also the {@code null} fallback.
     */
    public static final Duration DEFAULT_CLOSE_DELAY = Duration.millis(200.0);

    private static final boolean DEFAULT_HIDE_ON_ACTION = true;
    private static final boolean DEFAULT_ANIMATED = true;
    private static final boolean DEFAULT_ARROW_VISIBLE = true;

    static {
        NavigationMenuAccess.install(new NavigationMenuAccess.Bridge() {
            @Override
            public RXOverlayPane hostOf(RXNavigationMenu menu) {
                // Not through popups: the panel shows in the menu's own window.
                return RXOverlayPane.nearest(menu, false);
            }

            @Override
            public NavigationPanelLayer layerOf(RXOverlayPane pane) {
                return pane.ensureNavigationLayer();
            }

            @Override
            public void setActiveItem(RXNavigationMenu menu, RXNavigationMenuItem item) {
                menu.activeItem.set(item);
            }

            @Override
            public ReadOnlyIntegerProperty showRequestsOf(RXNavigationMenu menu) {
                return menu.showRequests.getReadOnlyProperty();
            }

            @Override
            public void warnNoHost(RXNavigationMenu menu) {
                menu.warnNoHost();
            }
        });
    }

    // ==================== Internal State ====================

    // A missing overlay pane is a setup mistake: one warning per menu says it.
    private boolean noHostWarned;

    // Grows with every accepted show(): a show of the open item changes no
    // property, and the skin still has to treat it as a click.
    private final ReadOnlyIntegerWrapper showRequests = new ReadOnlyIntegerWrapper(this, "showRequests");

    // ==================== Constructors ====================

    /**
     * Creates an empty navigation menu.
     */
    public RXNavigationMenu() {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        // The items take the focus, not the bar: Tab goes from the page
        // straight to the first item.
        ((StyleableProperty<Boolean>) (WritableValue<Boolean>) focusTraversableProperty())
                .applyStyle(null, Boolean.FALSE);
        items.addListener(this::onItemsChanged);
    }

    /**
     * Creates a navigation menu with the given items.
     *
     * @param items the items, in the order they show in the bar
     */
    public RXNavigationMenu(RXNavigationMenuItem... items) {
        this();
        this.items.setAll(items);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXNavigationMenuSkin(this);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getUserAgentStylesheet() {
        return RXResources.USER_AGENT_STYLESHEET;
    }

    /**
     * {@inheritDoc}
     *
     * <p>The items take the focus, not the bar, so the menu is not focus
     * traversable by default; {@code -fx-focus-traversable} can still change
     * it.</p>
     */
    @Override
    protected Boolean getInitialFocusTraversable() {
        return Boolean.FALSE;
    }

    // ==================== Items ====================

    private final ObservableList<RXNavigationMenuItem> items = FXCollections.observableArrayList();

    /**
     * Returns the items, in the order they show in the bar. A {@code null}
     * element shows nothing, and an item that is in the list more than once
     * shows only where it first appears. Removing the item whose panel is open
     * closes the panel at once.
     *
     * @return the modifiable item list
     */
    public final ObservableList<RXNavigationMenuItem> getItems() {
        return items;
    }

    // The guards keep the back-pointer of an item that is still in the list
    // (a permutation or a duplicate) or already in another menu.
    private void onItemsChanged(ListChangeListener.Change<? extends RXNavigationMenuItem> change) {
        while (change.next()) {
            for (RXNavigationMenuItem item : change.getRemoved()) {
                if (item != null && item.getMenu() == this && !items.contains(item)) {
                    item.setMenu(null);
                }
            }
            for (RXNavigationMenuItem item : change.getAddedSubList()) {
                if (item != null) {
                    item.setMenu(this);
                }
            }
        }
    }

    // ==================== Active Item (read-only) ====================

    private final ReadOnlyObjectWrapper<RXNavigationMenuItem> activeItem =
            new ReadOnlyObjectWrapper<>(this, "activeItem") {
                @Override
                protected void invalidated() {
                    pseudoClassStateChanged(SHOWING_PSEUDO_CLASS, get() != null);
                }
            };

    /**
     * The item whose panel is open, or {@code null} while the panel is closed.
     * Moving from one item to another changes it from the one straight to the
     * other, without passing {@code null}; when the panel closes, it is
     * {@code null} as soon as the panel starts to fade out. The menu has the
     * {@code :showing} pseudo-class while it is not {@code null}.
     *
     * @return the read-only active item property
     */
    public final ReadOnlyObjectProperty<RXNavigationMenuItem> activeItemProperty() {
        return activeItem.getReadOnlyProperty();
    }

    /**
     * Returns the item whose panel is open.
     *
     * @return the open item, or {@code null}
     */
    public final RXNavigationMenuItem getActiveItem() {
        return activeItem.get();
    }

    // ==================== Show / Hide ====================

    /**
     * Opens the panel of the given item, or moves the open panel to it. It
     * counts as a click: the panel stays open when the pointer leaves, also
     * when it was open on hover for this item. Nothing happens while the menu
     * is not in a scene or its window is not showing, while the menu or the
     * item is disabled, or when the item has no content.
     *
     * @param item the item to open
     * @throws NullPointerException     if {@code item} is {@code null}
     * @throws IllegalArgumentException if {@code item} is not one of the items
     * @throws IllegalStateException    if the menu is in a scene but has no
     *                                  {@link RXOverlayPane} above it
     */
    public void show(RXNavigationMenuItem item) {
        Objects.requireNonNull(item, "item");
        if (!items.contains(item)) {
            throw new IllegalArgumentException("not an item of this menu: " + item.getText());
        }
        if (getScene() == null) {
            return;
        }
        if (RXOverlayPane.nearest(this, false) == null) {
            throw new IllegalStateException(RXOverlayPane.missingPaneMessage("RXNavigationMenu.show", "menu"));
        }
        Window window = getScene().getWindow();
        if (window == null || !window.isShowing() || isDisabled() || item.isDisable() || item.getContent() == null) {
            return;
        }
        activeItem.set(item);
        showRequests.set(showRequests.get() + 1);
    }

    /**
     * Closes the open panel, fading it out when {@link #animatedProperty()
     * animated}. Does nothing while no panel is open.
     */
    public void hide() {
        if (activeItem.get() != null) {
            activeItem.set(null);
        }
    }

    // ==================== Open Trigger ====================

    private final ObjectProperty<OpenTrigger> openTrigger =
            new SimpleObjectProperty<>(this, "openTrigger", DEFAULT_OPEN_TRIGGER);

    /**
     * What opens an item's panel. Initial value is {@link OpenTrigger#HOVER};
     * {@code null} means {@code HOVER}. Changing it to {@code CLICK} while a
     * panel is open on hover keeps it open as if it had been clicked.
     *
     * @return the open trigger property
     */
    public final ObjectProperty<OpenTrigger> openTriggerProperty() {
        return openTrigger;
    }

    /**
     * Returns the open trigger.
     *
     * @return the open trigger, or {@code null}
     */
    public final OpenTrigger getOpenTrigger() {
        return openTrigger.get();
    }

    /**
     * Sets the open trigger.
     *
     * @param value the open trigger, or {@code null} for the default
     */
    public final void setOpenTrigger(OpenTrigger value) {
        openTrigger.set(value);
    }

    // ==================== Open Delay ====================

    private final ObjectProperty<Duration> openDelay =
            new SimpleObjectProperty<>(this, "openDelay", DEFAULT_OPEN_DELAY);

    /**
     * How long the pointer rests on an item before its panel opens on hover.
     * Initial value is 150 ms; {@code null} means 150 ms, zero or less opens at
     * once, and {@link Duration#INDEFINITE} never opens on hover (a click still
     * does). It applies only while the panel is closed: while it is open,
     * moving to another item switches at once, and entering an item again
     * shortly after a panel has closed opens at once. A change applies from the
     * next time the pointer enters an item.
     *
     * @return the open delay property
     */
    public final ObjectProperty<Duration> openDelayProperty() {
        return openDelay;
    }

    /**
     * Returns the open delay.
     *
     * @return the delay, or {@code null}
     */
    public final Duration getOpenDelay() {
        return openDelay.get();
    }

    /**
     * Sets the open delay.
     *
     * @param value the delay; {@code null} means 150 ms
     */
    public final void setOpenDelay(Duration value) {
        openDelay.set(value);
    }

    // ==================== Close Delay ====================

    private final ObjectProperty<Duration> closeDelay =
            new SimpleObjectProperty<>(this, "closeDelay", DEFAULT_CLOSE_DELAY);

    /**
     * How long a panel opened on hover stays open after the pointer has left
     * the items and the panel; coming back within it keeps the panel open.
     * Initial value is 200 ms; {@code null} means 200 ms, zero or less closes at
     * once, and {@link Duration#INDEFINITE} keeps it open until it closes
     * another way.
     *
     * @return the close delay property
     */
    public final ObjectProperty<Duration> closeDelayProperty() {
        return closeDelay;
    }

    /**
     * Returns the close delay.
     *
     * @return the delay, or {@code null}
     */
    public final Duration getCloseDelay() {
        return closeDelay.get();
    }

    /**
     * Sets the close delay.
     *
     * @param value the delay; {@code null} means 200 ms
     */
    public final void setCloseDelay(Duration value) {
        closeDelay.set(value);
    }

    // ==================== Hide On Action ====================

    private final BooleanProperty hideOnAction =
            new SimpleBooleanProperty(this, "hideOnAction", DEFAULT_HIDE_ON_ACTION);

    /**
     * Whether an action from the panel closes it. Initial value is
     * {@code true}. The panel closes for an {@code ActionEvent} whose target is
     * a {@code Button} or a {@code Hyperlink}, or a subclass of either. These
     * do not close it, and the application calls {@link #hide()} where they
     * should: a {@code ToggleButton}, {@code RadioButton}, {@code CheckBox} or
     * {@code MenuButton}; a combo box or choice box changing its value; Enter
     * in a text field; a {@code MenuItem}, whose action does not reach the
     * panel.
     *
     * @return the hide-on-action property
     */
    public final BooleanProperty hideOnActionProperty() {
        return hideOnAction;
    }

    /**
     * Returns whether an action from the panel closes it.
     *
     * @return {@code true} if an action closes the panel
     */
    public final boolean isHideOnAction() {
        return hideOnAction.get();
    }

    /**
     * Sets whether an action from the panel closes it.
     *
     * @param value {@code true} to close the panel on an action
     */
    public final void setHideOnAction(boolean value) {
        hideOnAction.set(value);
    }

    // ==================== Animated ====================

    private final BooleanProperty animated = new StyleableBooleanProperty(DEFAULT_ANIMATED) {
        @Override
        public CssMetaData<? extends Styleable, Boolean> getCssMetaData() {
            return StyleableProperties.ANIMATED;
        }

        @Override
        public Object getBean() {
            return RXNavigationMenu.this;
        }

        @Override
        public String getName() {
            return "animated";
        }
    };

    /**
     * Whether the panel animates when it opens, moves to another item and
     * closes; otherwise every change is immediate. Initial value is
     * {@code true}; CSS: {@code -rx-animated}. A change applies from the next
     * change of the panel.
     *
     * @return the animated property
     */
    public final BooleanProperty animatedProperty() {
        return animated;
    }

    /**
     * Returns whether the panel animates.
     *
     * @return {@code true} if the panel animates
     */
    public final boolean isAnimated() {
        return animated.get();
    }

    /**
     * Sets whether the panel animates.
     *
     * @param value {@code true} to animate
     */
    public final void setAnimated(boolean value) {
        animated.set(value);
    }

    // ==================== Arrow Visible ====================

    private final BooleanProperty arrowVisible = new StyleableBooleanProperty(DEFAULT_ARROW_VISIBLE) {
        @Override
        public CssMetaData<? extends Styleable, Boolean> getCssMetaData() {
            return StyleableProperties.ARROW_VISIBLE;
        }

        @Override
        public Object getBean() {
            return RXNavigationMenu.this;
        }

        @Override
        public String getName() {
            return "arrowVisible";
        }
    };

    /**
     * Whether the panel shows an arrow on the edge facing the open item,
     * pointing at the item's horizontal center. Initial value is {@code true};
     * CSS: {@code -rx-arrow-visible}. A change while the panel is open moves
     * the panel at once.
     *
     * @return the arrow visible property
     */
    public final BooleanProperty arrowVisibleProperty() {
        return arrowVisible;
    }

    /**
     * Returns whether the panel shows an arrow.
     *
     * @return {@code true} if the arrow shows
     */
    public final boolean isArrowVisible() {
        return arrowVisible.get();
    }

    /**
     * Sets whether the panel shows an arrow.
     *
     * @param value {@code true} to show the arrow
     */
    public final void setArrowVisible(boolean value) {
        arrowVisible.set(value);
    }

    // ==================== Helpers ====================

    private void warnNoHost() {
        if (!noHostWarned) {
            noHostWarned = true;
            LOGGER.warning(RXOverlayPane.missingPaneMessage("RXNavigationMenu", "menu")
                    + " The panel does not open. This is logged once for this menu.");
        }
    }

    // ==================== CSS ====================

    private static final class StyleableProperties {

        private static final CssMetaData<RXNavigationMenu, Boolean> ANIMATED =
                new CssMetaData<>("-rx-animated", BooleanConverter.getInstance(), DEFAULT_ANIMATED) {
                    @Override
                    public boolean isSettable(RXNavigationMenu node) {
                        return !node.animated.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXNavigationMenu node) {
                        return (StyleableProperty<Boolean>) node.animatedProperty();
                    }
                };

        private static final CssMetaData<RXNavigationMenu, Boolean> ARROW_VISIBLE =
                new CssMetaData<>("-rx-arrow-visible", BooleanConverter.getInstance(), DEFAULT_ARROW_VISIBLE) {
                    @Override
                    public boolean isSettable(RXNavigationMenu node) {
                        return !node.arrowVisible.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXNavigationMenu node) {
                        return (StyleableProperty<Boolean>) node.arrowVisibleProperty();
                    }
                };

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static {
            List<CssMetaData<? extends Styleable, ?>> styleables = new ArrayList<>(Control.getClassCssMetaData());
            styleables.add(ANIMATED);
            styleables.add(ARROW_VISIBLE);
            STYLEABLES = Collections.unmodifiableList(styleables);
        }
    }

    /**
     * Returns the CSS metadata associated with this class.
     *
     * @return the CSS metadata
     */
    public static List<CssMetaData<? extends Styleable, ?>> getClassCssMetaData() {
        return StyleableProperties.STYLEABLES;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected List<CssMetaData<? extends Styleable, ?>> getControlCssMetaData() {
        return getClassCssMetaData();
    }
}
