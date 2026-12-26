package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXMenuButton;
import io.github.leewyatt.rxcontrols.RXMenuItem;
import io.github.leewyatt.rxcontrols.RXPlacement;
import javafx.beans.binding.Bindings;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.VBox;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * The RXMenuButton page: an account menu with icons and shortcuts, a single choice, check
 * items that keep the menu open, and menus opening in other directions.
 */
public final class RXMenuButtonSamples {

    private RXMenuButtonSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXMenuButton.description"),
                List.of(example("RXMenuButton.usage1"),
                        example("RXMenuButton.usage2")),
                List.of(
                        SampleCard.medium(example("RXMenuButton.accountMenu.title"),
                                example("RXMenuButton.accountMenu.hint"),
                                withStatus(accountMenu())),
                        SampleCard.medium(example("RXMenuButton.singleChoice.title"),
                                example("RXMenuButton.singleChoice.hint"),
                                sortMenu()),
                        SampleCard.medium(example("RXMenuButton.checkItems.title"),
                                example("RXMenuButton.checkItems.hint"),
                                columnsMenu()),
                        SampleCard.medium(example("RXMenuButton.placement.title"),
                                example("RXMenuButton.placement.hint"),
                                placements())),
                ButtonIcons.STYLESHEET);
    }

    private static Node withStatus(RXMenuButton button) {
        Label status = new Label(ui("RXMenuButton.pickACommand"));
        status.getStyleClass().add("result");
        for (RXMenuItem item : button.getItems()) {
            if (item.getText() != null && item.getOnAction() == null) {
                item.setOnAction(event -> status.setText(item.getText()));
            }
        }
        VBox box = new VBox(10.0, button, status);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private static RXMenuButton accountMenu() {
        RXMenuButton account = new RXMenuButton("Ada Lovelace", ButtonIcons.icon("person-icon"));
        RXMenuItem profile = RXMenuItem.of(ui("common.profile"), ButtonIcons.icon("person-icon"));
        profile.setAccelerator(KeyCombination.keyCombination("Shortcut+P"));
        RXMenuItem settings = RXMenuItem.of(ui("common.settings"), ButtonIcons.icon("settings-icon"));
        settings.setAccelerator(KeyCombination.keyCombination("Shortcut+Comma"));
        RXMenuItem signOut = RXMenuItem.of(ui("RXMenuButton.signOut"), ButtonIcons.icon("logout-icon"));
        signOut.setDanger(true);
        account.getItems().addAll(profile, settings, RXMenuItem.separator(), signOut);
        return account;
    }

    private static Node sortMenu() {
        RXMenuButton sort = new RXMenuButton(ui("RXMenuButton.sort").formatted(ui("RXMenuButton.newest")),
                ButtonIcons.icon("sort-icon"));
        ToggleGroup group = new ToggleGroup();
        sort.getItems().add(RXMenuItem.header(ui("RXMenuButton.sortBy")));
        for (String option : List.of(ui("RXMenuButton.newest"), ui("RXMenuButton.oldest"), ui("RXMenuButton.name"),
                ui("RXMenuButton.sizeHeading"))) {
            RXMenuItem item = RXMenuItem.radio(option, group);
            item.setKeepOpen(false);
            item.setSelected(option.equals(ui("RXMenuButton.newest")));
            item.setOnAction(event -> sort.setText(ui("RXMenuButton.sort").formatted(option)));
            sort.getItems().add(item);
        }
        return sort;
    }

    private static Node columnsMenu() {
        RXMenuButton columns = new RXMenuButton(ui("common.columnHeading"));
        BooleanProperty owner = new SimpleBooleanProperty(true);
        BooleanProperty size = new SimpleBooleanProperty(true);
        BooleanProperty modified = new SimpleBooleanProperty(false);
        columns.getItems().addAll(RXMenuItem.header(ui("RXMenuButton.showColumns")),
                RXMenuItem.checkbox(ui("common.owner"), owner),
                RXMenuItem.checkbox(ui("RXMenuButton.sizeHeading"), size),
                RXMenuItem.checkbox(ui("RXMenuButton.lastModifiedHeading"), modified));
        Label shown = new Label();
        shown.setWrapText(true);
        shown.getStyleClass().add("result");
        shown.textProperty().bind(Bindings.createStringBinding(() -> ui("RXMenuButton.name")
                + (owner.get() ? " · " + ui("common.owner") : "")
                + (size.get() ? " · " + ui("RXMenuButton.sizeHeading") : "")
                + (modified.get() ? " · " + ui("RXMenuButton.lastModifiedHeading") : ""),
                owner, size, modified));
        VBox box = new VBox(10.0, columns, shown);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    // Handed to the card as separate nodes: its flow wraps them on a narrow card and
    // centers every row.
    private static Node[] placements() {
        return new Node[]{placed(ui("RXMenuButton.above"), RXPlacement.TOP_START), placed(ui("RXMenuButton.below"),
                RXPlacement.BOTTOM_END),
                placed(ui("common.left"), RXPlacement.LEFT_START), placed(ui("common.right"), RXPlacement.RIGHT_START)};
    }

    private static RXMenuButton placed(String text, RXPlacement placement) {
        RXMenuButton button = new RXMenuButton(text);
        button.setPlacement(placement);
        button.getItems().addAll(RXMenuItem.of(ui("common.rename")), RXMenuItem.of(ui("RXMenuButton.duplicate")),
                RXMenuItem.of(ui("RXMenuButton.moveTo")));
        return button;
    }
}
