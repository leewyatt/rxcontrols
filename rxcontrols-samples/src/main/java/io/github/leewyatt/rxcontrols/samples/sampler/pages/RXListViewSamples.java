package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXListCell;
import io.github.leewyatt.rxcontrols.RXListSection;
import io.github.leewyatt.rxcontrols.RXListSectionHeaderCell;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.RXMenuButton;
import io.github.leewyatt.rxcontrols.RXMenuItem;
import io.github.leewyatt.rxcontrols.RXSegmentedControl;
import io.github.leewyatt.rxcontrols.RXSegmentedItem;
import io.github.leewyatt.rxcontrols.samples.support.SampleAuthor;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.SortedList;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.count;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.avatar;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.colorOf;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.initials;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.paint;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.sized;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.text;

/**
 * The RXListView page: one tall contacts list under a toolbar that picks single
 * selection with filled rows or multiple selection with check boxes, with an Options
 * menu for the letter groups, collapsible and sticky headers, and folding every group
 * at once.
 */
public final class RXListViewSamples {

    private static final double LIST_WIDTH = 600.0;
    private static final double LIST_HEIGHT = 520.0;

    private record Person(String name, String role) {
        String letter() {
            return name.substring(0, 1).toUpperCase(Locale.ROOT);
        }
    }

    private RXListViewSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXListView.description"),
                List.of(example("RXListView.usage1"),
                        example("RXListView.usage2")),
                List.of(
                        SampleCard.wide(example("RXListView.contacts.title"),
                                example("RXListView.contacts.hint"),
                                contacts())),
                DataViewKit.STYLESHEET);
    }

    // ==================== Contacts ====================

    private static Node contacts() {
        ObservableList<Person> people = FXCollections.observableArrayList(
                new Person(SampleAuthor.NAME, ui("common.javafxDeveloper")),
                new Person("Ada Brooks", ui("RXListView.frontendEngineer")),
                new Person("Alma Reyes", ui("RXListView.dataAnalyst")),
                new Person("Ben Carter", ui("RXListView.supportLead")),
                new Person("Bianca Moss", ui("RXListView.qAEngineer")),
                new Person("Caleb Stone", ui("RXListView.platformEngineer")),
                new Person("Clara Dunn", ui("RXListView.recruiter")),
                new Person("Dario Field", ui("RXListView.salesEngineer")),
                new Person("Dana Hill", ui("RXListView.financePartner")),
                new Person("Elena Frost", ui("RXListView.technicalWriter")),
                new Person("Ethan Price", ui("RXListView.mobileEngineer")),
                new Person("Fiona Grant", ui("RXListView.researchLead")),
                new Person("Felix Hart", ui("RXListView.securityEngineer")),
                new Person("Grace Holt", ui("RXListView.programManager")),
                new Person("Gavin Lake", ui("RXListView.backendEngineer")),
                new Person("Hana Sato", ui("RXListView.uXResearcher")),
                new Person("Hugo Lane", ui("RXListView.releaseManager")),
                new Person("Iris Vale", ui("RXListView.brandDesigner")),
                new Person("Ivan Cole", ui("RXListView.siteReliability")),
                new Person("Jade North", ui("RXListView.peoplePartner")),
                new Person("Jonas Reed", ui("RXListView.dataEngineer")),
                new Person("Kara West", ui("RXListView.customerSuccess")),
                new Person("Liam Ford", ui("RXListView.solutionsArchitect")),
                new Person("Lena Park", ui("RXListView.contentDesigner")),
                new Person("Mia Chen", ui("RXListView.engineeringManager")),
                new Person("Marco Rossi", ui("RXListView.growthAnalyst")),
                new Person("Nora Quinn", ui("RXListView.officeManager")),
                new Person("Omar Haddad", ui("RXListView.devOpsEngineer")),
                new Person("Paula Diaz", ui("RXListView.legalCounsel")),
                new Person("Ravi Patel", ui("RXListView.mLEngineer")),
                new Person("Rosa Lind", ui("RXListView.illustrator")),
                new Person("Sam Ortega", ui("RXListView.developerAdvocate")),
                new Person("Sofia Berg", ui("RXListView.productManager")),
                new Person("Theo Grey", ui("RXListView.gameDesigner")),
                new Person("Uma Shah", ui("RXListView.copywriter")),
                new Person("Victor Wolfe", ui("RXListView.hardwareEngineer")),
                new Person("Wendy Nash", ui("RXListView.eventPlanner")),
                new Person("Yara Nolan", ui("RXListView.dataScientist")),
                new Person("Zoe Mills", ui("RXListView.motionDesigner")));
        SortedList<Person> sorted = new SortedList<>(people, Comparator.comparing(Person::name));
        RXListView<Person> list = sized(new RXListView<>(sorted), LIST_WIDTH, LIST_HEIGHT);
        list.getStyleClass().add("contacts");
        list.setFixedCellSize(56.0);
        list.setSectionKeyFactory(Person::letter);
        list.setCellFactory(view -> new PersonCell());
        list.setSectionHeaderFactory(view -> new LetterHeader());
        list.getSelectionModel().select(1);

        Label selected = text("", "hint");
        selected.textProperty().bind(Bindings.createStringBinding(() -> {
            List<Person> picked = list.getSelectionModel().getSelectedItems();
            if (picked.isEmpty()) {
                return ui("RXListView.nobodySelected");
            }
            return picked.size() == 1 ? ui("RXListView.selected").formatted(picked.get(0).name())
                    : ui("RXListView.peopleSelected").formatted(picked.size());
        }, list.getSelectionModel().getSelectedItems()));

        VBox box = new VBox(12.0, toolbar(list), list, selected);
        box.setPrefWidth(LIST_WIDTH);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    // The selection mode stays in sight; the groups wait in the Options menu.
    private static Node toolbar(RXListView<Person> list) {
        list.setSelectionVisualMode(RXListView.SelectionVisualMode.ROW);
        RXSegmentedControl<SelectionMode> mode = new RXSegmentedControl<>(
                RXSegmentedItem.of(SelectionMode.SINGLE, ui("common.single")),
                RXSegmentedItem.of(SelectionMode.MULTIPLE, ui("common.multiple")));
        mode.setValue(SelectionMode.SINGLE);
        mode.valueProperty().addListener((obs, old, picked) -> {
            list.setSelectionMode(picked);
            // A filled row for one choice, a check box on every row for several.
            list.setSelectionVisualMode(picked == SelectionMode.MULTIPLE
                    ? RXListView.SelectionVisualMode.CHECKBOX : RXListView.SelectionVisualMode.ROW);
        });

        RXMenuButton options = options(list);
        for (Region region : List.of(mode, options)) {
            region.setMinWidth(Region.USE_PREF_SIZE);
        }
        HBox bar = new HBox(10.0, mode, spacer(), options);
        bar.setAlignment(Pos.CENTER_LEFT);
        return bar;
    }

    private static RXMenuButton options(RXListView<Person> list) {
        BooleanProperty grouped = new SimpleBooleanProperty(true);
        grouped.addListener((obs, was, on) -> list.setSectionKeyFactory(on ? Person::letter : null));

        RXMenuItem collapsible = RXMenuItem.checkbox(ui("RXListView.collapsibleGroups"), list.collapsibleSectionsProperty());
        RXMenuItem sticky = RXMenuItem.checkbox(ui("RXListView.stickyHeaders"), list.stickySectionHeaderProperty());
        RXMenuItem expand = RXMenuItem.of(ui("common.expandAll"));
        expand.setOnAction(event -> list.expandAllSections());
        RXMenuItem collapse = RXMenuItem.of(ui("common.collapseAll"));
        collapse.setOnAction(event -> list.collapseAllSections());
        // Folding needs groups that fold; the headers need groups at all.
        BooleanBinding foldable = grouped.and(list.collapsibleSectionsProperty());
        expand.disableProperty().bind(foldable.not());
        collapse.disableProperty().bind(foldable.not());
        collapsible.disableProperty().bind(grouped.not());
        sticky.disableProperty().bind(grouped.not());

        RXMenuButton options = new RXMenuButton(ui("common.options"));
        options.getItems().addAll(RXMenuItem.header(ui("RXListView.groups")),
                RXMenuItem.checkbox(ui("RXListView.groupByFirstLetter"), grouped), collapsible, sticky,
                RXMenuItem.separator(), expand, collapse);
        return options;
    }

    private static final class PersonCell extends RXListCell<Person> {

        private final Label avatar = avatar(36.0);
        private final Label name = text("", "name");
        private final Label role = text("", "note");
        private final HBox row;

        private PersonCell() {
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            VBox lines = new VBox(2.0, name, role);
            lines.setAlignment(Pos.CENTER_LEFT);
            row = new HBox(12.0, avatar, lines);
            row.setAlignment(Pos.CENTER_LEFT);
        }

        @Override
        protected void updateItem(Person person, boolean empty) {
            super.updateItem(person, empty);
            if (empty || person == null) {
                setText(null);
                setGraphic(null);
            } else {
                avatar.setText(initials(person.name()));
                paint(avatar, colorOf(person.name()));
                name.setText(person.name());
                role.setText(person.role());
                setGraphic(row);
            }
        }
    }

    private static final class LetterHeader extends RXListSectionHeaderCell {

        private final Label letter = text("", "letter");
        private final Label count = text("", "note");
        private final HBox row = new HBox(8.0, letter, spacer(), count);

        private LetterHeader() {
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            row.setAlignment(Pos.CENTER_LEFT);
        }

        @Override
        protected void updateItem(RXListSection section, boolean empty) {
            super.updateItem(section, empty);
            if (empty || section == null) {
                setGraphic(null);
            } else {
                letter.setText(String.valueOf(section.key()));
                count.setText(count("RXListView.person", section.itemCount()));
                setGraphic(row);
            }
        }
    }
}
