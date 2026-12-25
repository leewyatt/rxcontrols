package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXAvatar;
import io.github.leewyatt.rxcontrols.RXChip;
import io.github.leewyatt.rxcontrols.RXChipSet;
import io.github.leewyatt.rxcontrols.RXChipSet.SelectionMode;
import io.github.leewyatt.rxcontrols.samples.support.SampleAuthor;
import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.count;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.SelectionIcons.text;

/**
 * The RXChipSet page: a required single choice, an optional single choice, an editable
 * tag list, a display-only set on a profile and a job filter bar that narrows a list.
 */
public final class RXChipSetSamples {

    private record Job(String title, String company, Set<String> tags) {
    }

    private RXChipSetSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXChipSet.description"),
                List.of(example("RXChipSet.usage1"),
                        example("RXChipSet.usage2")),
                List.of(
                        SampleCard.large(example("RXChipSet.requiredChoice.title"),
                                example("RXChipSet.requiredChoice.hint"),
                                sizes()),
                        SampleCard.large(example("RXChipSet.optionalChoice.title"),
                                example("RXChipSet.optionalChoice.hint"),
                                delivery()),
                        SampleCard.large(example("RXChipSet.editableTags.title"),
                                example("RXChipSet.editableTags.hint"),
                                editable()),
                        SampleCard.large(example("RXChipSet.displayOnly.title"),
                                example("RXChipSet.displayOnly.hint"),
                                profile()),
                        SampleCard.wide(example("RXChipSet.filterBar.title"),
                                example("RXChipSet.filterBar.hint"),
                                jobFilter())),
                SelectionIcons.STYLESHEET);
    }

    private static Node jobFilter() {
        List<Job> jobs = List.of(
                new Job(ui("RXChipSet.frontendEngineer"), "Northwind", Set.of(ui("RXChipSet.remote"),
                        ui("RXChipSet.fullTime"), ui("RXChipSet.senior"))),
                new Job(ui("common.productDesigner"), "Bluebird Labs", Set.of(ui("RXChipSet.hybrid"), ui("RXChipSet.fullTime"))),
                new Job(ui("RXChipSet.supportSpecialist"), "Kettle & Co", Set.of(ui("RXChipSet.remote"),
                        ui("RXChipSet.partTime"), ui("RXChipSet.junior"))),
                new Job(ui("RXChipSet.dataAnalyst"), "Orbit", Set.of(ui("RXChipSet.onSite"), ui("RXChipSet.contract"),
                        ui("RXChipSet.senior"))),
                new Job(ui("RXChipSet.qaTester"), "Northwind", Set.of(ui("RXChipSet.remote"), ui("RXChipSet.contract"),
                        ui("RXChipSet.junior"))));
        List<String> filterOptions = List.of(ui("RXChipSet.remote"), ui("RXChipSet.hybrid"), ui("RXChipSet.onSite"),
                ui("RXChipSet.fullTime"), ui("RXChipSet.partTime"), ui("RXChipSet.contract"), ui("RXChipSet.junior"),
                ui("RXChipSet.senior"));
        RXChipSet filters = new RXChipSet();
        for (String filter : filterOptions) {
            filters.getChips().add(selectable(filter));
        }
        filters.setSelectionMode(SelectionMode.MULTIPLE);
        filters.getChips().get(0).setSelected(true);

        VBox list = new VBox(0.0);
        list.getStyleClass().add("job-list");
        Label empty = text(ui("RXChipSet.noJobsMatchAllTheSelected"), "hint");
        Runnable update = () -> {
            Set<String> wanted = filters.getSelectedChips().stream().map(RXChip::getText).collect(Collectors.toSet());
            list.getChildren().clear();
            for (Job job : jobs) {
                if (job.tags().containsAll(wanted)) {
                    list.getChildren().add(jobRow(job));
                }
            }
            if (list.getChildren().isEmpty()) {
                list.getChildren().add(empty);
            }
        };
        filters.setOnSelectionChange(event -> update.run());
        update.run();
        VBox box = new VBox(14.0, filters, list);
        box.setPrefWidth(560.0);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    private static Node jobRow(Job job) {
        VBox texts = new VBox(1.0, text(job.title(), "body"), text(job.company(), "hint"));
        HBox.setHgrow(texts, Priority.ALWAYS);
        Label tags = text(String.join(" · ", job.tags().stream().sorted().collect(Collectors.toList())), "hint");
        HBox row = new HBox(12.0, texts, tags);
        row.getStyleClass().add("job-row");
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private static Node sizes() {
        RXChipSet set = new RXChipSet(selectable("XS"), selectable("S"), selectable("M"), selectable("L"),
                selectable("XL"));
        set.setSelectionMode(SelectionMode.SINGLE);
        set.setAllowEmptySelection(false);
        set.getChips().get(2).setSelected(true);
        set.getStyleClass().add("teal");
        return withStatus(set, ui("RXChipSet.size"));
    }

    private static Node delivery() {
        RXChipSet set = new RXChipSet(selectable(ui("RXChipSet.morning")), selectable(ui("RXChipSet.afternoon")),
                selectable(ui("RXChipSet.evening")));
        set.setSelectionMode(SelectionMode.SINGLE);
        set.getStyleClass().add("orange");
        return withStatus(set, ui("RXChipSet.deliverySlot"));
    }

    private static Node withStatus(RXChipSet set, String format) {
        Label status = text("", "hint");
        status.textProperty().bind(Bindings.createStringBinding(
                () -> format.formatted(set.getSelectedChips().isEmpty()
                        ? ui("RXChipSet.any") : set.getSelectedChips().get(0).getText()),
                set.selectedChipsProperty()));
        VBox box = new VBox(10.0, set, status);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setPrefWidth(300.0);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    private static Node editable() {
        RXChipSet set = new RXChipSet();
        for (String tag : List.of(ui("RXChipSet.travel"), ui("RXChipSet.family"), ui("RXChipSet.summer2026"),
                ui("RXChipSet.beach"))) {
            set.getChips().add(removable(tag));
        }
        TextField field = new TextField();
        field.setPromptText(ui("RXChipSet.addATagAndPressEnter"));
        field.setOnAction(event -> {
            String tag = field.getText().trim();
            if (!tag.isEmpty()) {
                set.getChips().add(removable(tag));
                field.clear();
            }
        });
        Label tagCount = text("", "hint");
        tagCount.textProperty().bind(Bindings.createStringBinding(
                () -> count("RXChipSet.tags", set.getChips().size()), set.getChips()));
        VBox box = new VBox(10.0, set, field, tagCount);
        box.setPrefWidth(300.0);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    private static Node profile() {
        RXAvatar avatar = new RXAvatar();
        avatar.setText("LW");
        avatar.setPrefSize(44.0, 44.0);
        avatar.getStyleClass().add("profile-avatar");
        VBox names = new VBox(1.0, text(SampleAuthor.NAME, "body"), text(SampleAuthor.X_HANDLE, "hint"));
        HBox head = new HBox(12.0, avatar, names);
        head.setAlignment(Pos.CENTER_LEFT);
        RXChipSet skills = new RXChipSet(new RXChip("JavaFX"), new RXChip("CSS"), new RXChip(ui("RXChipSet.uiDesign")),
                new RXChip(ui("common.openSource")), new RXChip("Java 17"));
        skills.setHgap(6.0);
        skills.setVgap(6.0);
        VBox card = new VBox(12.0, head, skills);
        card.getStyleClass().add("form-panel");
        card.setPrefWidth(300.0);
        card.setMaxWidth(Region.USE_PREF_SIZE);
        return card;
    }

    private static RXChip selectable(String text) {
        RXChip chip = new RXChip(text);
        chip.setSelectable(true);
        return chip;
    }

    private static RXChip removable(String text) {
        RXChip chip = new RXChip(text);
        chip.setRemovable(true);
        return chip;
    }
}
