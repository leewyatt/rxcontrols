package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.RXAvatar;
import io.github.leewyatt.rxcontrols.RXHierarchyCell;
import io.github.leewyatt.rxcontrols.RXHierarchyView;
import io.github.leewyatt.rxcontrols.RXHierarchyView.Direction;
import javafx.application.Application;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TreeItem;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.List;

/**
 * Compact demo for {@link RXHierarchyView}: the organization chart of a company. Click the button
 * on the edge of a card to collapse or expand a department, and drag next to the cards to move a
 * chart that is larger than the window.
 */
public class RXHierarchyViewDemo extends Application {

    private record Employee(String name, String position) {
    }

    @Override
    public void start(Stage stage) {
        RXHierarchyView<Employee> chart = new RXHierarchyView<>(createCompany());
        chart.setCellFactory(view -> new EmployeeCell());
        chart.setCollapsible(true);
        chart.expandToLevel(2);

        // The chart fills the window, and can be scrolled as soon as it is larger.
        ScrollPane scrollPane = new ScrollPane(chart);
        scrollPane.setFitToWidth(true);
        scrollPane.setFitToHeight(true);
        scrollPane.setPannable(true);

        ChoiceBox<Direction> direction = new ChoiceBox<>();
        direction.getItems().setAll(Direction.values());
        direction.valueProperty().bindBidirectional(chart.directionProperty());
        Button expand = new Button("Expand all");
        expand.setOnAction(event -> chart.expandAll());
        Button collapse = new Button("Collapse all");
        collapse.setOnAction(event -> chart.collapseAll());

        Label selected = new Label();
        selected.textProperty().bind(Bindings.createStringBinding(() -> {
            TreeItem<Employee> item = chart.getSelectionModel().getSelectedItem();
            return item == null ? "Nobody selected" : item.getValue().name() + ", " + item.getValue().position();
        }, chart.getSelectionModel().selectedItemProperty()));

        HBox bar = new HBox(8.0, direction, expand, collapse, selected);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(12.0));
        HBox.setMargin(selected, new Insets(0.0, 0.0, 0.0, 12.0));
        BorderPane root = new BorderPane();
        root.setTop(bar);
        root.setCenter(scrollPane);
        stage.setScene(new Scene(root, 1040.0, 640.0));
        stage.setTitle("RXHierarchyView Demo");
        stage.show();
    }

    private static TreeItem<Employee> createCompany() {
        return employee("Nora Lindqvist", "Managing Director",
                employee("Marcus Hale", "Head of Engineering",
                        employee("Priya Raman", "Platform Lead",
                                employee("Tom Okafor", "Backend Developer"),
                                employee("Lena Fischer", "Site Reliability Engineer")),
                        employee("Diego Santos", "Mobile Lead",
                                employee("Aiko Mori", "iOS Developer"),
                                employee("Jonas Weber", "Android Developer"))),
                employee("Sofia Marin", "Head of Design",
                        employee("Emil Novak", "Interaction Designer"),
                        employee("Grace Kim", "Researcher")),
                employee("Helen Brandt", "Head of Finance",
                        employee("Omar Farouk", "Controller")));
    }

    @SafeVarargs
    private static TreeItem<Employee> employee(String name, String position, TreeItem<Employee>... reports) {
        TreeItem<Employee> item = new TreeItem<>(new Employee(name, position));
        item.getChildren().addAll(List.of(reports));
        return item;
    }

    private static final class EmployeeCell extends RXHierarchyCell<Employee> {

        private final RXAvatar avatar = new RXAvatar();
        private final Label name = new Label();
        private final Label position = new Label();
        private final HBox card = new HBox(10.0, avatar, new VBox(2.0, name, position));

        private EmployeeCell() {
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            card.setAlignment(Pos.CENTER_LEFT);
            avatar.setPrefSize(36.0, 36.0);
            // Otherwise a click on it would not select the card.
            avatar.setMouseTransparent(true);
            name.setStyle("-fx-font-weight: bold;");
            position.setStyle("-fx-font-size: 0.916667em;");
        }

        @Override
        protected void updateItem(Employee employee, boolean empty) {
            super.updateItem(employee, empty);
            if (empty || employee == null) {
                setGraphic(null);
                return;
            }
            String[] names = employee.name().split(" ");
            avatar.setText(names[0].substring(0, 1) + names[1].substring(0, 1));
            name.setText(employee.name());
            position.setText(employee.position());
            setGraphic(card);
        }
    }

    /**
     * Launches the demo.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        launch(args);
    }
}
