package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCheckBox;
import javafx.geometry.HorizontalDirection;
import javafx.geometry.HPos;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.SelectionIcons.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.SelectionIcons.text;

/**
 * The RXCheckBox page: a tri-state "select all", a sign-up form gated by a terms box, a
 * colored to-do list, boxes placed after their labels and a role permissions grid.
 */
public final class RXCheckBoxSamples {

    private RXCheckBoxSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXCheckBox.description"),
                List.of(example("RXCheckBox.usage1"),
                        example("RXCheckBox.usage2")),
                List.of(
                        SampleCard.large(example("RXCheckBox.selectAll.title"),
                                example("RXCheckBox.selectAll.hint"),
                                selectAll()),
                        SampleCard.large(example("RXCheckBox.signUpForm.title"),
                                example("RXCheckBox.signUpForm.hint"),
                                signUp()),
                        SampleCard.large(example("RXCheckBox.toDoList.title"),
                                example("RXCheckBox.toDoList.hint"),
                                todo()),
                        SampleCard.large(example("RXCheckBox.boxOnTheRight.title"),
                                example("RXCheckBox.boxOnTheRight.hint"),
                                rightSide()),
                        SampleCard.wide(example("RXCheckBox.rolePermissions.title"),
                                example("RXCheckBox.rolePermissions.hint"),
                                permissions())),
                SelectionIcons.STYLESHEET);
    }

    private static Node permissions() {
        List<String> permissionsData = List.of(ui("RXCheckBox.view"), ui("RXCheckBox.comment"), ui("common.edit"),
                ui("common.delete"), ui("common.invite"));
        GridPane grid = new GridPane();
        grid.getStyleClass().add("permission-grid");
        grid.setHgap(18.0);
        grid.setVgap(2.0);
        grid.add(text(ui("common.role"), "hint"), 0, 0);
        for (int c = 0; c < permissionsData.size(); c++) {
            Label header = text(permissionsData.get(c), "hint");
            GridPane.setHalignment(header, HPos.CENTER);
            grid.add(header, c + 1, 0);
        }
        String[] roles = {ui("common.viewer"), ui("RXCheckBox.commenter"), ui("common.editor"), ui("common.owner")};
        for (int r = 0; r < roles.length; r++) {
            Label role = text(roles[r], "body");
            role.setMinWidth(Region.USE_PREF_SIZE);
            grid.add(role, 0, r + 1);
            for (int c = 0; c < permissionsData.size(); c++) {
                RXCheckBox box = new RXCheckBox();
                box.setSelected(c <= r || r == roles.length - 1);
                if (r == roles.length - 1) {
                    box.setDisable(true);
                }
                GridPane.setHalignment(box, HPos.CENTER);
                grid.add(box, c + 1, r + 1);
            }
        }
        grid.setMaxWidth(Region.USE_PREF_SIZE);
        return grid;
    }

    private static Node selectAll() {
        RXCheckBox all = new RXCheckBox(ui("RXCheckBox.allFiles"));
        all.getStyleClass().add("parent");
        List<RXCheckBox> files = new ArrayList<>();
        VBox children = new VBox(0.0);
        children.getStyleClass().add("children");
        String[][] items = {
                {ui("RXCheckBox.invoice"), ui("RXCheckBox.invoiceSize")},
                {ui("RXCheckBox.teamPhoto"), ui("RXCheckBox.teamPhotoSize")},
                {ui("RXCheckBox.budget"), ui("RXCheckBox.budgetSize")}
        };
        for (int i = 0; i < items.length; i++) {
            RXCheckBox file = new RXCheckBox(items[i][0]);
            file.setSelected(i != 1);
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            HBox row = new HBox(file, spacer, text(items[i][1], "hint"));
            row.setAlignment(Pos.CENTER_LEFT);
            files.add(file);
            children.getChildren().add(row);
        }
        boolean[] adjusting = {false};
        Runnable syncParent = () -> {
            long count = files.stream().filter(RXCheckBox::isSelected).count();
            adjusting[0] = true;
            all.setIndeterminate(count > 0 && count < files.size());
            all.setSelected(count == files.size());
            adjusting[0] = false;
        };
        files.forEach(file -> file.selectedProperty().addListener((obs, was, now) -> {
            if (!adjusting[0]) {
                syncParent.run();
            }
        }));
        all.selectedProperty().addListener((obs, was, now) -> {
            if (!adjusting[0]) {
                adjusting[0] = true;
                files.forEach(file -> file.setSelected(now));
                adjusting[0] = false;
            }
        });
        syncParent.run();
        VBox box = new VBox(2.0, all, children);
        box.setPrefWidth(280.0);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    private static Node signUp() {
        RXCheckBox terms = new RXCheckBox(ui("RXCheckBox.iAgreeToTheTermsOf"));
        RXCheckBox news = new RXCheckBox(ui("RXCheckBox.sendMeTheMonthlyNewsletter"));
        news.setSelected(true);
        RXButton create = new RXButton(ui("common.createAccount"));
        create.getStyleClass().add("solid");
        create.disableProperty().bind(terms.selectedProperty().not());
        VBox form = new VBox(2.0, terms, news);
        VBox box = new VBox(12.0, form, create);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    private static Node todo() {
        VBox list = new VBox(0.0,
                task(ui("RXCheckBox.sketchTheOnboardingScreens"), ui("common.design"), "rose", true),
                task(ui("RXCheckBox.fixTheLoginTimeout"), ui("RXCheckBox.backend"), "teal", false),
                task(ui("RXCheckBox.writeTheReleaseNotes"), ui("common.docs"), "amber", false),
                task(ui("RXCheckBox.reviewThePricingPage"), ui("common.marketing"), "violet", true));
        list.setPrefWidth(320.0);
        list.setMaxWidth(Region.USE_PREF_SIZE);
        return list;
    }

    private static Node task(String title, String project, String color, boolean done) {
        RXCheckBox box = new RXCheckBox(title);
        box.getStyleClass().addAll("task", color);
        box.setSelected(done);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label tag = text(project, "project-tag");
        tag.getStyleClass().add(color);
        HBox row = new HBox(8.0, box, spacer, tag);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private static Node rightSide() {
        VBox list = new VBox(0.0,
                trailing(ui("RXCheckBox.emailMeWhenSomeoneReplies"), "mail-icon", true),
                trailing(ui("common.weeklySummary"), "calendar-icon", false),
                trailing(ui("RXCheckBox.productUpdates"), "bell-icon", true));
        list.getStyleClass().add("option-list");
        list.setPrefWidth(300.0);
        list.setMaxWidth(Region.USE_PREF_SIZE);
        return list;
    }

    private static Node trailing(String title, String iconClass, boolean selected) {
        RXCheckBox box = new RXCheckBox(title, icon(iconClass));
        box.setBoxPosition(HorizontalDirection.RIGHT);
        box.setSelected(selected);
        box.setMaxWidth(Double.MAX_VALUE);
        box.getStyleClass().add("trailing");
        return box;
    }
}
