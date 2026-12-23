package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXCascader;
import io.github.leewyatt.rxcontrols.RXCascaderItem;
import io.github.leewyatt.rxcontrols.RXCascaderPath;
import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.count;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.CascaderData.branch;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.CascaderData.find;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.CascaderData.last;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.CascaderData.leaves;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.text;

/**
 * The RXCascader page: a shipping address, a product category that shows only its last
 * level, regions checked in multiple selection, people loaded on demand, courses with
 * full and not yet published options, and a saved city written in a custom format.
 */
public final class RXCascaderSamples {

    private static final double FIELD_WIDTH = 250.0;
    private static final double WIDE_FIELD_WIDTH = 330.0;

    private RXCascaderSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXCascader.description"),
                List.of(example("RXCascader.usage1"),
                        example("RXCascader.usage2")),
                List.of(
                        SampleCard.medium(example("RXCascader.shippingAddress.title"),
                                example("RXCascader.shippingAddress.hint"),
                                address()),
                        SampleCard.medium(example("RXCascader.lastLevelOnly.title"),
                                example("RXCascader.lastLevelOnly.hint"),
                                category()),
                        SampleCard.large(example("RXCascader.multipleSelection.title"),
                                example("RXCascader.multipleSelection.hint"),
                                regions()),
                        SampleCard.large(example("RXCascader.lazyLoading.title"),
                                example("RXCascader.lazyLoading.hint"),
                                lazy()),
                        SampleCard.medium(example("RXCascader.disabledAndEmpty.title"),
                                example("RXCascader.disabledAndEmpty.hint"),
                                courses()),
                        SampleCard.medium(example("RXCascader.savedValueCustomText.title"),
                                example("RXCascader.savedValueCustomText.hint"),
                                savedCity())),
                DataViewKit.STYLESHEET);
    }

    // ==================== Shipping address ====================

    private static Node address() {
        RXCascader<String> field = field(ui("RXCascader.countryStateCity"), FIELD_WIDTH);
        field.getRootItems().setAll(CascaderData.places());
        field.setClearable(true);
        field.select(find(field.getRootItems(), "Toronto"));
        return form(ui("common.shipTo"), field, icon("pin-icon"));
    }

    // ==================== Last level only ====================

    private static Node category() {
        RXCascader<String> field = field(ui("RXCascader.chooseACategory"), FIELD_WIDTH);
        field.getRootItems().setAll(CascaderData.categories());
        field.setShowAllLevels(false);
        field.select(find(field.getRootItems(), ui("common.headphones")));
        return form(ui("RXCascader.category"), field, icon("tag-icon"));
    }

    // ==================== Multiple selection ====================

    private static Node regions() {
        RXCascader<String> field = field(ui("RXCascader.whereDoYouShip"), WIDE_FIELD_WIDTH);
        field.setSelectionMode(SelectionMode.MULTIPLE);
        field.getRootItems().setAll(CascaderData.regions());
        field.setClearable(true);
        field.setPathTextFactory(CascaderData::last);
        field.seedChecked(List.of(find(field.getRootItems(), "France"), find(field.getRootItems(), "Germany"),
                find(field.getRootItems(), "Japan")));
        Label count = text("", "hint");
        count.textProperty().bind(Bindings.createStringBinding(() -> {
            int size = field.getCheckedPaths().size();
            return size == 0 ? ui("RXCascader.noCountriesYet") : count("RXCascader.countrySelected", size);
        }, field.getCheckedPaths()));
        return form(ui("common.shipTo"), field, icon("globe-icon"), count);
    }

    // ==================== Lazy loading ====================

    private static Node lazy() {
        RXCascader<String> field = field(ui("RXCascader.departmentTeamPerson"), WIDE_FIELD_WIDTH);
        field.setChildrenLoader(CascaderData::loadChildren);
        field.getRootItems().setAll(CascaderData.departments());
        Label picked = text("", "hint");
        picked.textProperty().bind(Bindings.createStringBinding(() -> {
            RXCascaderPath<String> path = field.getSelectedPath();
            return path == null ? ui("RXCascader.eachLevelLoadsInAbout0") : ui("RXCascader.assignedTo").formatted(last(path));
        }, field.selectedPathProperty()));
        return form(ui("common.assignTo"), field, icon("person-icon"), picked);
    }

    // ==================== Disabled and empty ====================

    private static Node courses() {
        RXCascaderItem<String> design = branch(ui("RXCascader.design101Full"));
        design.setDisable(true);
        RXCascaderItem<String> art = branch(ui("RXCascader.arts"), leaves(ui("RXCascader.drawingBasics"), ui("RXCascader.colorTheory")));
        art.getChildren().add(1, design);
        RXCascaderItem<String> ai = branch(ui("RXCascader.machineLearningFull"));
        ai.setDisable(true);
        RXCascaderItem<String> science = branch(ui("RXCascader.computerScience"), leaves(ui("RXCascader.algorithms"),
                ui("RXCascader.databases")));
        science.getChildren().add(ai);
        RXCascaderItem<String> music = new RXCascaderItem<>(ui("common.music"));
        music.setLeafHint(false);

        RXCascader<String> field = field(ui("RXCascader.pickACourse"), FIELD_WIDTH);
        field.setPrefColumnWidth(264.0);
        field.getRootItems().setAll(art, science, music);
        field.setEmptyText(ui("RXCascader.noCoursesYet"));
        return form(ui("RXCascader.course"), field, icon("book-icon"));
    }

    // ==================== Saved value, custom text ====================

    private static Node savedCity() {
        RXCascader<String> field = field(ui("RXCascader.chooseACity"), FIELD_WIDTH);
        field.getRootItems().setAll(CascaderData.places());
        field.setPathTextFactory(path -> {
            List<String> values = new ArrayList<>(path.getValues());
            Collections.reverse(values);
            return String.join(", ", values);
        });
        field.select(find(field.getRootItems(), "Kyoto"));
        return form(ui("RXCascader.homeCity"), field, icon("home-icon"));
    }

    // ==================== Helpers ====================

    private static RXCascader<String> field(String prompt, double width) {
        RXCascader<String> field = new RXCascader<>();
        field.setPromptText(prompt);
        field.setPrefWidth(width);
        return field;
    }

    private static Node form(String caption, RXCascader<String> field, Region glyph, Node... extra) {
        HBox title = new HBox(6.0, glyph, text(caption, "body"));
        title.setAlignment(Pos.CENTER_LEFT);
        VBox box = new VBox(8.0, title, field);
        box.getChildren().addAll(extra);
        box.setPrefWidth(field.getPrefWidth());
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }
}
