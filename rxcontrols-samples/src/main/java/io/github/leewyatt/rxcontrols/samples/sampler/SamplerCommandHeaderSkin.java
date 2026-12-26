package io.github.leewyatt.rxcontrols.samples.sampler;

import io.github.leewyatt.rxcontrols.RXListSection;
import io.github.leewyatt.rxcontrols.RXListSectionHeaderCell;
import io.github.leewyatt.rxcontrols.skins.RXSkinBase;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.css.PseudoClass;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.msg;

/** Shows the sampler's command groups with an icon, the palette's own heading and a divider. */
public final class SamplerCommandHeaderSkin extends RXSkinBase<RXListSectionHeaderCell> {

    private static final PseudoClass APPEARANCE = PseudoClass.getPseudoClass("appearance");
    private static final PseudoClass NAVIGATION = PseudoClass.getPseudoClass("navigation");
    private static final PseudoClass RECENT = PseudoClass.getPseudoClass("recent");

    private final InvalidationListener skinListener = ignored -> activate();
    private final Region icon = new Region();

    /**
     * Creates the header skin selected by the sampler stylesheet.
     * @param cell the section header reused by the command list
     */
    public SamplerCommandHeaderSkin(RXListSectionHeaderCell cell) {
        super(cell);
        WeakInvalidationListener weak = new WeakInvalidationListener(skinListener);
        cell.skinProperty().addListener(weak);
        disposer.registerDisposeTask(() -> cell.skinProperty().removeListener(weak));
    }

    private void activate() {
        RXListSectionHeaderCell cell = getSkinnable();
        if (cell == null || cell.getSkin() != this) {
            return;
        }
        icon.getStyleClass().add("icon");
        RXSizing.lockToPrefSize(icon);
        Label title = new Label();
        title.getStyleClass().add("title");
        disposer.registerBinding(title.textProperty(), cell.textProperty());
        Region divider = new Region();
        divider.getStyleClass().add("divider");
        HBox.setHgrow(divider, Priority.ALWAYS);
        HBox commandHeading = new HBox(icon, title, divider);
        commandHeading.getStyleClass().add("command-heading");
        commandHeading.setMouseTransparent(true);
        getChildren().add(commandHeading);
        disposer.registerDisposeTask(() -> getChildren().remove(commandHeading));
        disposer.registerListener(cell.itemProperty(), this::updateIcon);
        updateIcon();
    }

    private void updateIcon() {
        RXListSection section = getSkinnable().getItem();
        Object key = section == null ? null : section.key();
        icon.pseudoClassStateChanged(APPEARANCE, msg("commands.appearance").equals(key));
        icon.pseudoClassStateChanged(NAVIGATION, msg("commands.navigation").equals(key));
        // Only the built-in recent section has a non-string key. Its title is localized.
        icon.pseudoClassStateChanged(RECENT, key != null && !(key instanceof String));
    }
}
