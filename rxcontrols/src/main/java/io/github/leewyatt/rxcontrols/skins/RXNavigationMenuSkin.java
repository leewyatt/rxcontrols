package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXNavigationMenu;
import io.github.leewyatt.rxcontrols.RXNavigationMenuItem;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.css.PseudoClass;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Default skin of {@link RXNavigationMenu}: a row of item nodes in a
 * {@code .container} box.
 */
public class RXNavigationMenuSkin extends RXSkinBase<RXNavigationMenu> {

    // ==================== Constants ====================

    private static final String ITEM_STYLE_CLASS = "item";
    private static final PseudoClass SHOWING_PSEUDO_CLASS = PseudoClass.getPseudoClass("showing");

    // ==================== Internal State ====================

    private final HBox container = new HBox();
    private final Map<RXNavigationMenuItem, ItemNode> itemNodes = new IdentityHashMap<>();
    private final InvalidationListener skinListener = observable -> activate();
    private boolean activated;
    private boolean disposed;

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
        disposer.registerListener(menu.activeItemProperty(), (obs, oldItem, newItem) -> {
            refreshShowing(oldItem);
            refreshShowing(newItem);
        });
    }

    // ==================== Layout ====================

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

    private void refreshShowing(RXNavigationMenuItem item) {
        ItemNode node = item == null ? null : itemNodes.get(item);
        if (node != null) {
            node.refreshShowing();
        }
    }

    // ==================== Disposal ====================

    /**
     * {@inheritDoc}
     */
    @Override
    protected void disposeSkin() {
        disposed = true;
        for (ItemNode node : itemNodes.values()) {
            node.release();
        }
        itemNodes.clear();
        container.getChildren().clear();
        getChildren().remove(container);
    }

    // ==================== Item node ====================

    // The node of one item in the bar: the item's text and graphic, and for an
    // item with content a small arrow after them.
    private final class ItemNode extends HBox {

        private final RXNavigationMenuItem item;
        private final Label label = new Label();
        private final SkinDisposer nodeDisposer = new SkinDisposer();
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
            nodeDisposer.registerListener(item.contentProperty(), this::refreshContent);
            nodeDisposer.registerListener(item.idProperty(), () -> setId(item.getId()));
            nodeDisposer.registerListener(item.styleProperty(),
                    () -> setStyle(item.getStyle() == null ? "" : item.getStyle()));
            nodeDisposer.registerListener(item.getStyleClass(), this::refreshStyleClass);
            nodeDisposer.registerListener(item.accessibleTextProperty(),
                    () -> notifyAccessibleAttributeChanged(AccessibleAttribute.TEXT));
            nodeDisposer.registerListener(item.textProperty(),
                    () -> notifyAccessibleAttributeChanged(AccessibleAttribute.TEXT));
            setId(item.getId());
            setStyle(item.getStyle() == null ? "" : item.getStyle());
            refreshStyleClass();
            refreshContent();
            refreshShowing();
        }

        private boolean hasPanel() {
            return item.getContent() != null;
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
            boolean showing = getSkinnable() != null && getSkinnable().getActiveItem() == item;
            pseudoClassStateChanged(SHOWING_PSEUDO_CLASS, showing);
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
                    return hasPanel() && getSkinnable() != null && getSkinnable().getActiveItem() == item;
                default:
                    return super.queryAccessibleAttribute(attribute, parameters);
            }
        }
    }
}
