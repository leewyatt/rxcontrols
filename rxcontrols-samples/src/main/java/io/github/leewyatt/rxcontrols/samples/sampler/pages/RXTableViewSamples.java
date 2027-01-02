package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCheckBoxTableCell;
import io.github.leewyatt.rxcontrols.RXComboBoxTableCell;
import io.github.leewyatt.rxcontrols.RXPopover;
import io.github.leewyatt.rxcontrols.RXTableCell;
import io.github.leewyatt.rxcontrols.RXTableColumn;
import io.github.leewyatt.rxcontrols.RXTableView;
import io.github.leewyatt.rxcontrols.RXTextFieldTableCell;
import io.github.leewyatt.rxcontrols.chart.RXSparkline;
import javafx.beans.binding.Bindings;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.SelectionMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.time.LocalDate;
import java.time.Month;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.time.format.TextStyle;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.ToIntFunction;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.count;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.avatar;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.colorOf;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.converter;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.initials;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.paint;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.sized;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.text;

/**
 * The RXTableView page: projects whose cells hold badges, status tags, progress bars and
 * sparklines, between a frozen name and a frozen button, with check boxes, sorting, a status
 * filter and a summary row; monthly sales under quarter headers, with the target pinned above the
 * teams; and a reading list edited in place through a text field, a combo box and a check
 * box.
 */
public final class RXTableViewSamples {

    private static final double TABLE_WIDTH = 640.0;
    // Fills the stage of the card in a window of the default size; the columns are wider.
    private static final double PROJECTS_WIDTH = 980.0;

    private static final Month[] MONTHS = Month.values();

    private enum Status {
        ON_TRACK("on-track", "RXTableView.onTrack"),
        AT_RISK("at-risk", "RXTableView.atRisk"),
        BLOCKED("blocked", "RXTableView.blocked"),
        IN_REVIEW("in-review", "RXTableView.inReview"),
        PLANNED("planned", "RXTableView.planned");

        private final PseudoClass pseudoClass;
        private final String textKey;

        Status(String pseudoClass, String textKey) {
            this.pseudoClass = PseudoClass.getPseudoClass(pseudoClass);
            this.textKey = textKey;
        }

        String text() {
            return ui(textKey);
        }
    }

    // The activity counts the changes of each of the last seven days.
    private record Project(String name, String code, String color, String owner, Status status, double progress,
                           ObservableList<Number> activity, int budget, LocalDate due) {
    }

    private record Sales(String team, int[] months) {

        int total() {
            int total = 0;
            for (int value : months) {
                total += value;
            }
            return total;
        }
    }

    // A row of properties: the table stores a committed value in the property its column
    // shows.
    private static final class Reading {

        private final StringProperty title;
        private final StringProperty genre;
        private final ObjectProperty<Integer> pages;
        private final BooleanProperty read;

        private Reading(String title, String genre, int pages, boolean read) {
            this.title = new SimpleStringProperty(title);
            this.genre = new SimpleStringProperty(genre);
            this.pages = new SimpleObjectProperty<>(pages);
            this.read = new SimpleBooleanProperty(read);
        }
    }

    // Text that is not a whole number from 1 is rejected and stays in the editor.
    private static final StringConverter<Integer> PAGES_CONVERTER = new StringConverter<>() {
        @Override
        public String toString(Integer value) {
            return value == null ? "" : value.toString();
        }

        @Override
        public Integer fromString(String text) {
            int value = Integer.parseInt(text.trim());
            if (value < 1) {
                throw new IllegalArgumentException(text);
            }
            return value;
        }
    };

    private RXTableViewSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXTableView.description"),
                List.of(
                        SampleCard.wide(example("RXTableView.projects.title"),
                                example("RXTableView.projects.hint"),
                                projects()),
                        SampleCard.wide(example("RXTableView.monthlySales.title"),
                                example("RXTableView.monthlySales.hint"),
                                sales()),
                        SampleCard.wide(example("RXTableView.readingList.title"),
                                example("RXTableView.readingList.hint"),
                                readingList())),
                DataViewKit.STYLESHEET);
    }

    // ==================== Projects ====================

    private static Node projects() {
        ObservableList<Project> projects = FXCollections.observableArrayList(
                new Project(ui("common.websiteRedesign"), "WEB-104", "sky", "Clara Dunn", Status.ON_TRACK, 0.72,
                        days(3, 5, 4, 7, 6, 9, 8), 48_000, LocalDate.of(2027, 3, 14)),
                new Project(ui("RXTableView.mobileCheckout"), "MOB-221", "violet", "Ravi Patel", Status.AT_RISK, 0.41,
                        days(8, 7, 5, 6, 3, 4, 2), 76_500, LocalDate.of(2027, 4, 2)),
                new Project(ui("RXTableView.dataWarehouse"), "DAT-018", "teal", "Hana Sato", Status.ON_TRACK, 0.58,
                        days(2, 4, 5, 5, 7, 6, 8), 132_000, LocalDate.of(2027, 6, 30)),
                new Project(ui("RXTableView.helpCenter"), "HLP-077", "amber", "Jonas Reed", Status.IN_REVIEW, 0.94,
                        days(6, 8, 9, 7, 5, 4, 3), 21_400, LocalDate.of(2027, 2, 20)),
                new Project(ui("RXTableView.designSystem"), "DSN-009", "pink", "Paula Diaz", Status.ON_TRACK, 0.66,
                        days(4, 4, 6, 7, 7, 8, 9), 39_800, LocalDate.of(2027, 5, 11)),
                new Project(ui("RXTableView.paymentGateway"), "PAY-310", "rose", "Omar Haddad", Status.BLOCKED, 0.23,
                        days(7, 6, 3, 2, 1, 1, 1), 98_200, LocalDate.of(2027, 4, 25)),
                new Project(ui("RXTableView.siteSearch"), "SRC-142", "indigo", "Mia Chen", Status.IN_REVIEW, 0.88,
                        days(3, 4, 6, 9, 8, 7, 6), 54_300, LocalDate.of(2027, 3, 3)),
                new Project(ui("RXTableView.partnerPortal"), "PRT-056", "orange", "Elena Frost", Status.PLANNED, 0.15,
                        days(1, 1, 1, 2, 1, 2, 3), 67_000, LocalDate.of(2027, 8, 18)),
                new Project(ui("RXTableView.cloudMigration"), "CLD-033", "lime", "Marco Rossi", Status.AT_RISK, 0.37,
                        days(5, 7, 8, 6, 4, 5, 3), 88_600, LocalDate.of(2027, 7, 9)),
                new Project(ui("RXTableView.loyaltyProgram"), "LOY-015", "rose", "Grace Holt", Status.ON_TRACK, 0.49,
                        days(2, 3, 3, 5, 6, 6, 7), 35_200, LocalDate.of(2027, 5, 28)),
                new Project(ui("RXTableView.staffOnboarding"), "HRO-062", "teal", "Hugo Lane", Status.PLANNED, 0.12,
                        days(1, 2, 1, 1, 3, 2, 4), 18_900, LocalDate.of(2027, 9, 6)),
                new Project(ui("RXTableView.annualReport"), "FIN-027", "sky", "Nora Quinn", Status.IN_REVIEW, 0.81,
                        days(4, 6, 5, 8, 9, 7, 5), 26_700, LocalDate.of(2027, 2, 26)));
        FilteredList<Project> filtered = new FilteredList<>(projects);
        SortedList<Project> sorted = new SortedList<>(filtered);
        RXTableView<Project> table = sized(new RXTableView<>(sorted), PROJECTS_WIDTH, 452.0);
        // The table builds the comparator from its sort order; the sorted list applies it.
        sorted.comparatorProperty().bind(table.comparatorProperty());
        table.setFixedCellSize(46.0);
        table.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        table.setSelectionColumnVisible(true);
        table.setSummaryRowVisible(true);

        Label opened = text("", "hint");
        Consumer<Project> open = project -> opened.setText(ui("RXTableView.opened").formatted(project.name()));
        table.setOnAction(event -> open.accept(event.getItem()));
        addProjectColumns(table, filtered, open);
        MultipleSelectionModel<Project> selection = table.getSelectionModel();
        selection.selectIndices(1, 3);

        Label selected = text("", "hint");
        selected.textProperty().bind(Bindings.createStringBinding(
                () -> ui("RXTableView.selectedOf").formatted(selection.getSelectedItems().size(), projects.size()),
                selection.getSelectedItems()));
        RXButton copy = plain(ui("RXTableView.copySelected"));
        copy.setMinWidth(Region.USE_PREF_SIZE);
        copy.setOnAction(event -> table.copy());
        copy.disableProperty().bind(Bindings.isEmpty(selection.getSelectedItems()));
        HBox toolbar = new HBox(12.0, opened, spacer(), selected, copy);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        VBox box = new VBox(12.0, toolbar, table);
        box.setPrefWidth(PROJECTS_WIDTH);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    private static ObservableList<Number> days(Number... changes) {
        return FXCollections.observableArrayList(changes);
    }

    private static void addProjectColumns(RXTableView<Project> table, FilteredList<Project> filtered,
                                          Consumer<Project> open) {
        RXTableColumn<Project, Project> name = column(ui("RXTableView.projectLabel"), 210.0, Function.identity());
        name.setCellFactory(column -> new NameCell());
        name.setConverter(converter(Project::name));
        name.setComparator(Comparator.comparing(Project::name));
        name.setFrozenSide(RXTableColumn.FrozenSide.START);
        name.setSummaryFactory(rows -> count("RXTableView.project", rows.size()));

        RXTableColumn<Project, String> owner = column(ui("RXTableView.owner"), 160.0, Project::owner);
        owner.setCellFactory(column -> new OwnerCell());

        RXTableColumn<Project, Status> status = column(ui("RXTableView.status"), 135.0, Project::status);
        status.setCellFactory(column -> new StatusCell());
        status.setConverter(converter(Status::text));
        status.setFilterButtonVisible(true);
        RXPopover filter = statusFilter(table, filtered, status);
        table.setOnFilterAction(event -> filter.toggle(event.getAnchor()));

        RXTableColumn<Project, Double> progress = column(ui("RXTableView.progress"), 175.0, Project::progress);
        progress.setCellFactory(column -> new ProgressCell());
        progress.setConverter(converter(RXTableViewSamples::percent));
        progress.setSummaryFactory(rows -> ui("RXTableView.average").formatted(
                Math.round(rows.stream().mapToDouble(Project::progress).average().orElse(0.0) * 100.0)));

        RXTableColumn<Project, Integer> budget = column(ui("RXTableView.budget"), 115.0, Project::budget);
        budget.setConverter(converter(value -> ui("RXTableView.amount").formatted(value)));
        budget.getStyleClass().add("numeric");
        budget.setSummaryFactory(rows -> ui("RXTableView.amount").formatted(
                rows.stream().mapToInt(Project::budget).sum()));
        budget.setSortType(RXTableColumn.SortType.DESCENDING);

        RXTableColumn<Project, ObservableList<Number>> activity = column(ui("RXTableView.activity"), 100.0,
                Project::activity);
        activity.setCellFactory(column -> new ActivityCell());
        activity.setSortable(false);

        RXTableColumn<Project, LocalDate> due = column(ui("RXTableView.due"), 140.0, Project::due);
        due.setConverter(converter(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)::format));

        RXTableColumn<Project, Project> actions = column("", 92.0, Function.identity());
        actions.setCellFactory(column -> new OpenCell(open));
        // The value is the project, for the button; a copy of the row gets an empty field.
        actions.setConverter(converter(project -> ""));
        actions.setSortable(false);
        actions.setResizable(false);
        actions.setFrozenSide(RXTableColumn.FrozenSide.END);

        table.getColumns().addAll(List.of(name, owner, status, progress, budget, activity, due, actions));
        table.getSortOrder().add(budget);
    }

    // A check box for each status; clearing one hides its projects.
    private static RXPopover statusFilter(RXTableView<Project> table, FilteredList<Project> filtered,
                                          RXTableColumn<Project, Status> column) {
        Set<Status> shown = EnumSet.allOf(Status.class);
        VBox choices = new VBox(8.0);
        for (Status status : Status.values()) {
            CheckBox choice = new CheckBox(status.text());
            choice.setSelected(true);
            choice.selectedProperty().addListener((obs, was, selected) -> {
                if (selected) {
                    shown.add(status);
                } else {
                    shown.remove(status);
                }
                column.setFiltered(shown.size() < Status.values().length);
                MultipleSelectionModel<Project> selection = table.getSelectionModel();
                List<Project> checked = List.copyOf(selection.getSelectedItems());
                filtered.setPredicate(project -> shown.contains(project.status()));
                // The projects that still show stay checked.
                selection.clearSelection();
                checked.stream().filter(filtered::contains).forEach(selection::select);
            });
            choices.getChildren().add(choice);
        }
        return new RXPopover(choices);
    }

    private static String percent(double value) {
        return Math.round(value * 100.0) + "%";
    }

    // Shows its value through nodes that live as long as the cell; a cell is bound to one
    // project after another while the table scrolls.
    private abstract static class NodeCell<T> extends RXTableCell<Project, T> {

        final HBox content = new HBox(8.0);

        private NodeCell() {
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            content.setAlignment(Pos.CENTER_LEFT);
        }

        abstract void show(T value);

        @Override
        protected void updateItem(T value, boolean empty) {
            super.updateItem(value, empty);
            if (empty || value == null) {
                setGraphic(null);
            } else {
                show(value);
                setGraphic(content);
            }
        }
    }

    private static final class NameCell extends NodeCell<Project> {

        private final Label badge = avatar(28.0);
        private final Label name = text("", "name");
        private final Label code = text("", "note");

        private NameCell() {
            badge.getStyleClass().add("square");
            VBox lines = new VBox(name, code);
            lines.setAlignment(Pos.CENTER_LEFT);
            content.getChildren().addAll(badge, lines);
        }

        @Override
        void show(Project project) {
            badge.setText(project.code().substring(0, 1));
            paint(badge, project.color());
            name.setText(project.name());
            code.setText(project.code());
        }
    }

    private static final class OwnerCell extends NodeCell<String> {

        private final Label avatar = avatar(24.0);
        private final Label name = text("", "body");

        private OwnerCell() {
            avatar.getStyleClass().add("small");
            content.getChildren().addAll(avatar, name);
        }

        @Override
        void show(String owner) {
            avatar.setText(initials(owner));
            paint(avatar, colorOf(owner));
            name.setText(owner);
        }
    }

    private static final class StatusCell extends NodeCell<Status> {

        private final Label tag = text("", "status-tag");

        private StatusCell() {
            content.getChildren().add(tag);
        }

        @Override
        void show(Status status) {
            tag.setText(status.text());
            for (Status value : Status.values()) {
                tag.pseudoClassStateChanged(value.pseudoClass, value == status);
            }
        }
    }

    private static final class ProgressCell extends NodeCell<Double> {

        private final ProgressBar bar = new ProgressBar();
        private final Label value = text("", "note");

        private ProgressCell() {
            bar.setPrefWidth(92.0);
            content.getChildren().addAll(bar, value);
        }

        @Override
        void show(Double progress) {
            bar.setProgress(progress);
            value.setText(percent(progress));
        }
    }

    private static final class ActivityCell extends NodeCell<ObservableList<Number>> {

        private final RXSparkline sparkline = new RXSparkline();

        private ActivityCell() {
            sparkline.setType(RXSparkline.Type.BAR);
            // One range for all rows, so that a quiet project looks quiet next to a busy one.
            sparkline.setAutoRanging(false);
            sparkline.setUpperBound(10.0);
            // Ten pixels for each of the seven days, so that all gaps are equally wide.
            sparkline.setPrefWidth(70.0);
            sparkline.setMaxHeight(Region.USE_PREF_SIZE);
            content.getChildren().add(sparkline);
        }

        @Override
        void show(ObservableList<Number> activity) {
            sparkline.setData(activity);
        }
    }

    private static final class OpenCell extends NodeCell<Project> {

        private OpenCell(Consumer<Project> action) {
            RXButton open = plain(ui("common.open"));
            open.setFocusTraversable(false);
            open.setOnAction(event -> action.accept(getItem()));
            content.getChildren().add(open);
        }

        @Override
        void show(Project project) {
            // The button reads the project when it is pressed.
        }
    }

    // ==================== Monthly sales ====================

    private static Node sales() {
        String[] teams = {ui("RXTableView.north"), ui("RXTableView.south"), ui("RXTableView.east"),
                ui("RXTableView.west"), ui("RXTableView.central"), ui("RXTableView.online"),
                ui("RXTableView.partners"), ui("RXTableView.export")};
        ObservableList<Sales> rows = FXCollections.observableArrayList();
        for (int t = 0; t < teams.length; t++) {
            int[] months = new int[MONTHS.length];
            for (int m = 0; m < months.length; m++) {
                // Steady figures that differ by team and drift through the year.
                months[m] = 80 + (t * 37 + m * 23) % 90 + m * 4;
            }
            rows.add(new Sales(teams[t], months));
        }
        int[] targets = new int[MONTHS.length];
        for (int m = 0; m < targets.length; m++) {
            targets[m] = 120 + m * 5;
        }

        RXTableView<Sales> table = sized(new RXTableView<>(rows), TABLE_WIDTH, 340.0);
        table.getPinnedTopItems().add(new Sales(ui("RXTableView.target"), targets));
        table.setSummaryRowVisible(true);

        RXTableColumn<Sales, String> team = column(ui("RXTableView.team"), 100.0, Sales::team);
        team.setFrozenSide(RXTableColumn.FrozenSide.START);
        team.setSummaryFactory(list -> ui("RXTableView.total"));
        table.getColumns().add(team);
        for (int quarter = 0; quarter < 4; quarter++) {
            RXTableColumn<Sales, Integer> group = new RXTableColumn<>(
                    ui("RXTableView.quarter").formatted(quarter + 1));
            for (int m = quarter * 3; m < quarter * 3 + 3; m++) {
                int month = m;
                String name = MONTHS[m].getDisplayName(TextStyle.SHORT_STANDALONE, Locale.getDefault());
                group.getColumns().add(numeric(name, 64.0, sales -> sales.months()[month]));
            }
            table.getColumns().add(group);
        }
        RXTableColumn<Sales, Integer> total = numeric(ui("RXTableView.fullYear"), 80.0, Sales::total);
        total.setFrozenSide(RXTableColumn.FrozenSide.END);
        table.getColumns().add(total);
        return table;
    }

    // ==================== Reading list ====================

    private static Node readingList() {
        String scienceFiction = ui("RXTableView.scienceFiction");
        String novel = ui("RXTableView.novel");
        String mystery = ui("RXTableView.mystery");
        String fantasy = ui("RXTableView.fantasy");
        ObservableList<Reading> rows = FXCollections.observableArrayList(
                new Reading("Dune", scienceFiction, 412, true),
                new Reading("Middlemarch", novel, 880, false),
                new Reading("The Name of the Rose", mystery, 536, true),
                new Reading("The Hobbit", fantasy, 310, true),
                new Reading("Rebecca", mystery, 449, false),
                new Reading("Never Let Me Go", novel, 288, false),
                new Reading("A Wizard of Earthsea", fantasy, 183, true),
                new Reading("Foundation", scienceFiction, 255, false));
        RXTableView<Reading> table = sized(new RXTableView<>(rows), TABLE_WIDTH, 300.0);
        table.setEditable(true);
        table.setSummaryRowVisible(true);

        RXTableColumn<Reading, String> title = new RXTableColumn<>(ui("RXTableView.title"));
        title.setCellValueFactory(features -> features.getValue().title);
        title.setCellFactory(RXTextFieldTableCell.forTableColumn());
        title.setPrefWidth(240.0);
        title.setFlexGrow(1.0);
        title.setSummaryFactory(list -> count("RXTableView.book", list.size()));

        RXTableColumn<Reading, String> genre = new RXTableColumn<>(ui("RXTableView.genre"));
        genre.setCellValueFactory(features -> features.getValue().genre);
        genre.setCellFactory(RXComboBoxTableCell.forTableColumn(scienceFiction, novel, mystery, fantasy));
        genre.setPrefWidth(150.0);

        RXTableColumn<Reading, Integer> pages = new RXTableColumn<>(ui("RXTableView.pages"));
        pages.setCellValueFactory(features -> features.getValue().pages);
        pages.setConverter(PAGES_CONVERTER);
        pages.setCellFactory(RXTextFieldTableCell.forTableColumn());
        pages.setPrefWidth(90.0);
        pages.getStyleClass().add("numeric");
        pages.setSummaryFactory(list -> String.format("%,d",
                list.stream().mapToInt(reading -> reading.pages.get()).sum()));

        RXTableColumn<Reading, Boolean> read = new RXTableColumn<>(ui("RXTableView.read"));
        read.setCellValueFactory(features -> features.getValue().read);
        read.setCellFactory(RXCheckBoxTableCell.forTableColumn());
        read.setPrefWidth(90.0);
        read.setSummaryFactory(list -> list.stream().filter(reading -> reading.read.get()).count()
                + " / " + list.size());

        table.getColumns().addAll(List.of(title, genre, pages, read));
        table.getSelectionModel().select(0);
        return table;
    }

    private static RXTableColumn<Sales, Integer> numeric(String text, double width, ToIntFunction<Sales> value) {
        RXTableColumn<Sales, Integer> column = column(text, width, value::applyAsInt);
        column.getStyleClass().add("numeric");
        column.setSummaryFactory(list -> String.format("%,d", list.stream().mapToInt(value).sum()));
        return column;
    }

    private static <S, T> RXTableColumn<S, T> column(String text, double width, Function<S, T> value) {
        RXTableColumn<S, T> column = new RXTableColumn<>(text);
        column.setCellValueFactory(features -> new ReadOnlyObjectWrapper<>(value.apply(features.getValue())));
        column.setPrefWidth(width);
        return column;
    }
}
