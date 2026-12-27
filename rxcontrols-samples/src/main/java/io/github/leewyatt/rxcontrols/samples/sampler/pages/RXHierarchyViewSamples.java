package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXHierarchyCell;
import io.github.leewyatt.rxcontrols.RXHierarchyView;
import io.github.leewyatt.rxcontrols.RXHierarchyView.Direction;
import io.github.leewyatt.rxcontrols.RXScrollAlignment;
import io.github.leewyatt.rxcontrols.RXSegmentedControl;
import io.github.leewyatt.rxcontrols.RXSegmentedItem;
import io.github.leewyatt.rxcontrols.layout.RXFlowPane;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.css.PseudoClass;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TreeItem;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.stream.Stream;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.avatar;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.colorOf;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.initials;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.paint;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.text;

/**
 * The RXHierarchyView page: an organization chart whose departments collapse and whose top can be
 * on any side, a plan of tasks to tick off, add and delete on the cards themselves, and the
 * bracket of a tournament, which ends in the final on the right, with a trophy for its winner.
 */
public final class RXHierarchyViewSamples {

    private static final double GAP = 12.0;

    private RXHierarchyViewSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXHierarchyView.description"),
                List.of(example("RXHierarchyView.usage1"),
                        example("RXHierarchyView.usage2")),
                List.of(
                        SampleCard.canvas(example("RXHierarchyView.organization.title"),
                                example("RXHierarchyView.organization.hint"),
                                organization()),
                        SampleCard.canvas(example("RXHierarchyView.workPlan.title"),
                                example("RXHierarchyView.workPlan.hint"),
                                workPlan()),
                        SampleCard.canvas(example("RXHierarchyView.tournament.title"),
                                example("RXHierarchyView.tournament.hint"),
                                tournament())),
                DataViewKit.STYLESHEET);
    }

    @SafeVarargs
    private static <T> TreeItem<T> item(T value, TreeItem<T>... children) {
        TreeItem<T> item = new TreeItem<>(value);
        item.setExpanded(true);
        item.getChildren().addAll(List.of(children));
        return item;
    }

    // A chart that is larger than the pane can be scrolled or dragged.
    private static ScrollPane scrollable(Node content, double height) {
        ScrollPane pane = new ScrollPane(content);
        pane.setFitToWidth(true);
        pane.setFitToHeight(true);
        pane.setPannable(true);
        pane.setPrefSize(0.0, height);
        pane.setMinHeight(height);
        return pane;
    }

    // ==================== Organization ====================

    private record Employee(String name, String position) {
    }

    private static Node organization() {
        RXHierarchyView<Employee> chart = new RXHierarchyView<>(item(employee("Nora Lindqvist", "managingDirector"),
                item(employee("Marcus Hale", "headOfEngineering"),
                        item(employee("Priya Raman", "platformLead"),
                                item(employee("Tom Okafor", "developer")),
                                item(employee("Lena Fischer", "developer"))),
                        item(employee("Diego Santos", "mobileLead"),
                                item(employee("Aiko Mori", "developer")),
                                item(employee("Jonas Weber", "tester")))),
                item(employee("Sofia Marin", "headOfDesign"),
                        item(employee("Emil Novak", "designer")),
                        item(employee("Grace Kim", "designer"))),
                item(employee("Helen Brandt", "headOfFinance"),
                        item(employee("Omar Farouk", "controller")))));
        chart.setCellFactory(view -> new EmployeeCell());
        chart.setCollapsible(true);
        chart.expandToLevel(2);
        chart.scrollTo(chart.getRoot(), RXScrollAlignment.CENTER);

        RXSegmentedControl<Direction> top = new RXSegmentedControl<>();
        top.getItems().addAll(List.of(
                RXSegmentedItem.of(Direction.TOP_TO_BOTTOM, ui("common.top")),
                RXSegmentedItem.of(Direction.LEFT_TO_RIGHT, ui("common.left")),
                RXSegmentedItem.of(Direction.BOTTOM_TO_TOP, ui("common.bottom")),
                RXSegmentedItem.of(Direction.RIGHT_TO_LEFT, ui("common.right"))));
        top.valueProperty().bindBidirectional(chart.directionProperty());
        top.setMinWidth(Region.USE_PREF_SIZE);
        RXButton expand = plain(ui("common.expandAll"));
        expand.setMinWidth(Region.USE_PREF_SIZE);
        expand.setOnAction(event -> chart.expandAll());
        RXButton collapse = plain(ui("common.collapseAll"));
        collapse.setMinWidth(Region.USE_PREF_SIZE);
        collapse.setOnAction(event -> chart.collapseAll());
        RXFlowPane bar = new RXFlowPane(Orientation.HORIZONTAL, GAP, GAP, top, expand, collapse);
        bar.setAlignment(Pos.CENTER_LEFT);
        return new VBox(GAP, bar, scrollable(chart, 420.0));
    }

    private static Employee employee(String name, String position) {
        return new Employee(name, ui("RXHierarchyView." + position));
    }

    private static final class EmployeeCell extends RXHierarchyCell<Employee> {

        private final Label avatar = avatar(36.0);
        private final Label name = text("", "name");
        private final Label position = text("", "hint");
        private final HBox card = new HBox(10.0, avatar, new VBox(2.0, name, position));

        private EmployeeCell() {
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            card.setAlignment(Pos.CENTER_LEFT);
        }

        @Override
        protected void updateItem(Employee employee, boolean empty) {
            super.updateItem(employee, empty);
            if (empty || employee == null) {
                setGraphic(null);
                return;
            }
            avatar.setText(initials(employee.name()));
            paint(avatar, colorOf(employee.name()));
            name.setText(employee.name());
            position.setText(employee.position());
            setGraphic(card);
        }
    }

    // ==================== Work plan ====================

    private record Task(String name, boolean done) {
    }

    private static Node workPlan() {
        RXHierarchyView<Task> plan = new RXHierarchyView<>(item(task("moveOffice"),
                item(task("rooms"),
                        item(new Task(ui("RXHierarchyView.floorPlan"), true)),
                        item(task("furniture"))),
                item(task("network"),
                        item(new Task(ui("RXHierarchyView.internetLine"), true)),
                        item(new Task(ui("RXHierarchyView.printers"), true)),
                        item(task("meetingRooms"))),
                item(task("welcomeDay"))));
        plan.setDirection(Direction.LEFT_TO_RIGHT);
        plan.setSiblingGap(12.0);
        plan.setBranchGap(24.0);
        plan.setCellFactory(view -> new TaskCell());
        return scrollable(plan, 380.0);
    }

    private static Task task(String key) {
        return new Task(ui("RXHierarchyView." + key), false);
    }

    // The tasks that can be ticked off are those without others below them.
    private static Stream<Task> steps(TreeItem<Task> item) {
        return item.isLeaf() ? Stream.of(item.getValue())
                : item.getChildren().stream().flatMap(RXHierarchyViewSamples::steps);
    }

    // The cards above count the tasks. A new value makes them do it again.
    private static void recount(TreeItem<Task> item) {
        for (TreeItem<Task> above = item; above != null; above = above.getParent()) {
            above.setValue(new Task(above.getValue().name(), above.getValue().done()));
        }
    }

    private static final class TaskCell extends RXHierarchyCell<Task> {

        // A task without others below it is a check box, any other one is a name and a count.
        private final CheckBox done = new CheckBox();
        private final Label name = text("", "body");
        private final Label count = text("", "hint");
        private final RXButton add = plain("");
        private final RXButton delete = plain("");
        private final HBox actions = new HBox(8.0, count, add, delete);
        private final HBox card = new HBox(8.0, done, name, actions);

        private TaskCell() {
            getStyleClass().add("task-cell");
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            card.setAlignment(Pos.CENTER_LEFT);
            actions.setAlignment(Pos.CENTER_RIGHT);
            HBox.setHgrow(actions, Priority.ALWAYS);
            done.setOnAction(event -> {
                TreeItem<Task> item = getTreeItem();
                item.setValue(new Task(item.getValue().name(), done.isSelected()));
                recount(item.getParent());
            });
            add.getStyleClass().add("small");
            RXSizing.lockToPrefSize(add);
            add.setGraphic(icon("plus-icon"));
            add.setAccessibleText(ui("RXHierarchyView.addTask"));
            add.setOnAction(event -> {
                TreeItem<Task> parent = getTreeItem();
                TreeItem<Task> task = item(task("newTask"));
                parent.getChildren().add(task);
                recount(parent);
                getHierarchyView().scrollTo(task);
            });
            delete.getStyleClass().add("small");
            RXSizing.lockToPrefSize(delete);
            delete.setGraphic(icon("delete-icon"));
            delete.setAccessibleText(ui("common.delete"));
            delete.setOnAction(event -> {
                TreeItem<Task> parent = getTreeItem().getParent();
                parent.getChildren().remove(getTreeItem());
                recount(parent);
            });
        }

        @Override
        protected void updateItem(Task task, boolean empty) {
            super.updateItem(task, empty);
            if (empty || task == null) {
                setGraphic(null);
                return;
            }
            TreeItem<Task> item = getTreeItem();
            boolean step = item.isLeaf();
            show(done, step);
            show(name, !step);
            show(count, !step);
            show(delete, item.getParent() != null);
            // With one width for all cards below the root, their buttons are in line.
            card.setPrefWidth(item.getParent() == null ? Region.USE_COMPUTED_SIZE : 220.0);
            done.setSelected(task.done());
            done.setText(task.name());
            name.setText(task.name());
            count.setText(step ? "" : steps(item).filter(Task::done).count() + " / " + steps(item).count());
            setGraphic(card);
        }

        private static void show(Node node, boolean visible) {
            node.setVisible(visible);
            node.setManaged(visible);
        }
    }

    // ==================== Tournament ====================

    private record Match(String first, String second, int firstScore, int secondScore) {
    }

    private static Node tournament() {
        RXHierarchyView<Match> bracket = new RXHierarchyView<>(item(new Match("Ada Brooks", "Iris Vale", 3, 2),
                item(new Match("Ada Brooks", "Dario Field", 3, 1),
                        item(new Match("Ada Brooks", "Ben Carter", 3, 0)),
                        item(new Match("Clara Dunn", "Dario Field", 2, 3))),
                item(new Match("Felix Hart", "Iris Vale", 1, 3),
                        item(new Match("Elena Frost", "Felix Hart", 0, 3)),
                        item(new Match("Hugo Lane", "Iris Vale", 1, 3)))));
        // From the final, the root, back to the first matches on the left.
        bracket.setDirection(Direction.RIGHT_TO_LEFT);
        bracket.setConnectorRadius(0.0);
        bracket.setSelectionModel(null);
        bracket.setCellFactory(view -> new MatchCell());
        // At its own size in the middle. As wide as the pane, it would put the final at the right edge.
        bracket.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return scrollable(new StackPane(bracket), 380.0);
    }

    private static final class MatchCell extends RXHierarchyCell<Match> {

        private final PlayerRow first = new PlayerRow();
        private final PlayerRow second = new PlayerRow();
        private final VBox card = new VBox(6.0, first, second);

        private MatchCell() {
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            card.setPrefWidth(150.0);
        }

        @Override
        protected void updateItem(Match match, boolean empty) {
            super.updateItem(match, empty);
            if (empty || match == null) {
                setGraphic(null);
                return;
            }
            boolean isFinal = getTreeItem().getParent() == null;
            first.show(match.first(), match.firstScore(), match.firstScore() > match.secondScore(), isFinal);
            second.show(match.second(), match.secondScore(), match.secondScore() > match.firstScore(), isFinal);
            setGraphic(card);
        }
    }

    private static final class PlayerRow extends HBox {

        private static final PseudoClass WINNER = PseudoClass.getPseudoClass("winner");

        private final Label name = text("", "body");
        private final Region trophy = icon("trophy-icon");
        private final Label score = text("", "value");

        private PlayerRow() {
            getStyleClass().add("player-row");
            setAlignment(Pos.CENTER_LEFT);
            getChildren().addAll(name, trophy, spacer(), score);
        }

        private void show(String player, int points, boolean winner, boolean isFinal) {
            name.setText(player);
            trophy.setVisible(winner && isFinal);
            score.setText(String.valueOf(points));
            pseudoClassStateChanged(WINNER, winner);
        }
    }
}
