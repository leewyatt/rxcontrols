package io.github.leewyatt.rxcontrols;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.ObservableSet;
import javafx.css.CssMetaData;
import javafx.css.PseudoClass;
import javafx.css.Styleable;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.scene.Node;

import java.util.Collections;
import java.util.List;

/**
 * An item of an {@link RXNavigationMenu}: the text and graphic shown in the
 * bar, and the content of the panel the item opens. An item without content
 * is a link: it opens no panel, and activating it calls its
 * {@link #onActionProperty() onAction} handler.
 *
 * <p>An item is a model, not a node; the menu's skin builds the node shown in
 * the bar from it. It implements {@link Styleable}, so an {@code id}, a
 * {@code style} and style classes set on the item reach that node, and the
 * item's style parent is its menu.</p>
 *
 * <p>An item belongs to one menu at a time and appears in its list once. The
 * graphic and the content are nodes, and a node can be in one place only:
 * one that the application moves elsewhere no longer shows in the bar or in
 * the panel. Two items may share a content node; moving from one to the
 * other then only moves the panel.</p>
 */
public class RXNavigationMenuItem implements Styleable {

    private static final String DEFAULT_STYLE_CLASS = "item";

    // ==================== Constructors ====================

    /**
     * Creates an item with no text and no content.
     */
    public RXNavigationMenuItem() {
        styleClass.add(DEFAULT_STYLE_CLASS);
    }

    /**
     * Creates a link item with the given text.
     *
     * @param text the text, or {@code null}
     */
    public RXNavigationMenuItem(String text) {
        this();
        setText(text);
    }

    /**
     * Creates an item with the given text and panel content.
     *
     * @param text    the text, or {@code null}
     * @param content the panel content, or {@code null} for a link
     */
    public RXNavigationMenuItem(String text, Node content) {
        this(text);
        setContent(content);
    }

    // ==================== Factories ====================

    /**
     * Creates a link item with the given text.
     *
     * @param text the text, or {@code null}
     * @return the new item
     */
    public static RXNavigationMenuItem of(String text) {
        return new RXNavigationMenuItem(text);
    }

    /**
     * Creates an item with the given text and panel content.
     *
     * @param text    the text, or {@code null}
     * @param content the panel content, or {@code null} for a link
     * @return the new item
     */
    public static RXNavigationMenuItem of(String text, Node content) {
        return new RXNavigationMenuItem(text, content);
    }

    /**
     * Creates an item with the given text, graphic and panel content.
     *
     * @param text    the text, or {@code null}
     * @param graphic the graphic shown with the text, or {@code null}
     * @param content the panel content, or {@code null} for a link
     * @return the new item
     */
    public static RXNavigationMenuItem of(String text, Node graphic, Node content) {
        RXNavigationMenuItem item = new RXNavigationMenuItem(text, content);
        item.setGraphic(graphic);
        return item;
    }

    // ==================== Text ====================

    private final StringProperty text = new SimpleStringProperty(this, "text");

    /**
     * The text shown in the bar. {@code null} shows no text.
     *
     * @return the text property
     */
    public final StringProperty textProperty() {
        return text;
    }

    /**
     * Returns the text.
     *
     * @return the text, or {@code null}
     */
    public final String getText() {
        return text.get();
    }

    /**
     * Sets the text.
     *
     * @param value the text, or {@code null}
     */
    public final void setText(String value) {
        text.set(value);
    }

    // ==================== Graphic ====================

    private final ObjectProperty<Node> graphic = new SimpleObjectProperty<>(this, "graphic");

    /**
     * The graphic shown with the text in the bar, or {@code null} for none.
     *
     * @return the graphic property
     */
    public final ObjectProperty<Node> graphicProperty() {
        return graphic;
    }

    /**
     * Returns the graphic.
     *
     * @return the graphic, or {@code null}
     */
    public final Node getGraphic() {
        return graphic.get();
    }

    /**
     * Sets the graphic.
     *
     * @param value the graphic, or {@code null}
     */
    public final void setGraphic(Node value) {
        graphic.set(value);
    }

    // ==================== Content ====================

    private final ObjectProperty<Node> content = new SimpleObjectProperty<>(this, "content");

    /**
     * The content of the item's panel. {@code null} makes the item a link,
     * which opens no panel. Replacing the content while the panel is open
     * morphs the panel to the new content; setting {@code null} closes it at
     * once. The content cannot be the root of a scene.
     *
     * @return the content property
     */
    public final ObjectProperty<Node> contentProperty() {
        return content;
    }

    /**
     * Returns the panel content.
     *
     * @return the content, or {@code null} for a link
     */
    public final Node getContent() {
        return content.get();
    }

    /**
     * Sets the panel content.
     *
     * @param value the content, or {@code null} for a link
     */
    public final void setContent(Node value) {
        content.set(value);
    }

    // ==================== Disable ====================

    private final BooleanProperty disable = new SimpleBooleanProperty(this, "disable", false);

    /**
     * Whether the item is disabled. A disabled item cannot open its panel or
     * take the focus, and its panel closes at once when it is open.
     *
     * @return the disable property
     */
    public final BooleanProperty disableProperty() {
        return disable;
    }

    /**
     * Returns whether the item is disabled.
     *
     * @return {@code true} if disabled
     */
    public final boolean isDisable() {
        return disable.get();
    }

    /**
     * Sets whether the item is disabled.
     *
     * @param value {@code true} to disable
     */
    public final void setDisable(boolean value) {
        disable.set(value);
    }

    // ==================== Accessible Text ====================

    private final StringProperty accessibleText = new SimpleStringProperty(this, "accessibleText");

    /**
     * The name assistive technology reads for the item. {@code null} reads the
     * {@link #textProperty() text}; set it for an item that shows only a
     * graphic.
     *
     * @return the accessible text property
     */
    public final StringProperty accessibleTextProperty() {
        return accessibleText;
    }

    /**
     * Returns the accessible text.
     *
     * @return the accessible text, or {@code null}
     */
    public final String getAccessibleText() {
        return accessibleText.get();
    }

    /**
     * Sets the accessible text.
     *
     * @param value the accessible text, or {@code null} to read the text
     */
    public final void setAccessibleText(String value) {
        accessibleText.set(value);
    }

    // ==================== On Action ====================

    private final ObjectProperty<EventHandler<ActionEvent>> onAction =
            new SimpleObjectProperty<>(this, "onAction");

    /**
     * The handler called when a link item is activated: clicked, or Enter or
     * Space pressed while it has the focus, or fired by assistive technology.
     * The event's source is this item and its target the menu. An item with
     * content opens and closes its panel instead and does not call it.
     *
     * @return the on-action property
     */
    public final ObjectProperty<EventHandler<ActionEvent>> onActionProperty() {
        return onAction;
    }

    /**
     * Returns the action handler.
     *
     * @return the handler, or {@code null}
     */
    public final EventHandler<ActionEvent> getOnAction() {
        return onAction.get();
    }

    /**
     * Sets the action handler.
     *
     * @param value the handler, or {@code null}
     */
    public final void setOnAction(EventHandler<ActionEvent> value) {
        onAction.set(value);
    }

    // ==================== Menu (read-only) ====================

    private final ReadOnlyObjectWrapper<RXNavigationMenu> menu = new ReadOnlyObjectWrapper<>(this, "menu");

    /**
     * The menu this item belongs to, kept up to date by the menu's item list.
     *
     * @return the read-only menu property
     */
    public final ReadOnlyObjectProperty<RXNavigationMenu> menuProperty() {
        return menu.getReadOnlyProperty();
    }

    /**
     * Returns the menu this item belongs to.
     *
     * @return the menu, or {@code null}
     */
    public final RXNavigationMenu getMenu() {
        return menu.get();
    }

    final void setMenu(RXNavigationMenu value) {
        menu.set(value);
    }

    // ==================== Styleable ====================

    private StringProperty id;
    private StringProperty style;
    private final ObservableList<String> styleClass = FXCollections.observableArrayList();

    /**
     * Sets the id of this item, useful for looking up its node in the bar.
     *
     * @param value the id, or {@code null}
     */
    public final void setId(String value) {
        idProperty().set(value);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final String getId() {
        return id == null ? null : id.get();
    }

    /**
     * The id of this item.
     *
     * @return the id property
     */
    public final StringProperty idProperty() {
        if (id == null) {
            id = new SimpleStringProperty(this, "id");
        }
        return id;
    }

    /**
     * Sets the inline CSS style of this item's node.
     *
     * @param value the style, or {@code null}
     */
    public final void setStyle(String value) {
        styleProperty().set(value);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final String getStyle() {
        return style == null ? null : style.get();
    }

    /**
     * The inline CSS style of this item's node.
     *
     * @return the style property
     */
    public final StringProperty styleProperty() {
        if (style == null) {
            style = new SimpleStringProperty(this, "style");
        }
        return style;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ObservableList<String> getStyleClass() {
        return styleClass;
    }

    /**
     * {@inheritDoc}
     *
     * @return {@code "RXNavigationMenuItem"}
     */
    @Override
    public String getTypeSelector() {
        return "RXNavigationMenuItem";
    }

    /**
     * {@inheritDoc}
     *
     * @return the owning {@link RXNavigationMenu}, or {@code null}
     */
    @Override
    public Styleable getStyleableParent() {
        return getMenu();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ObservableSet<PseudoClass> getPseudoClassStates() {
        return FXCollections.emptyObservableSet();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<CssMetaData<? extends Styleable, ?>> getCssMetaData() {
        return Collections.emptyList();
    }
}
