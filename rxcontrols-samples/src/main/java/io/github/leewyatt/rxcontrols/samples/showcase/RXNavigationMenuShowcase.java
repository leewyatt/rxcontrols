package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.RXNavigationMenu;
import io.github.leewyatt.rxcontrols.RXNavigationMenuItem;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import javafx.animation.PauseTransition;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.List;

/**
 * Showcase application for {@link RXNavigationMenu}.
 *
 * <p>The preview is a page with a site header whose menus share one panel:
 * three menus of links in different sizes, a link item, and an Account menu
 * whose panel holds a check box, a combo box, a date picker and a button. The
 * right pane sets the open trigger and the two hover delays, whether the panel
 * animates, shows its arrow and closes on an action, the reading direction, a
 * header at the bottom of the page (the panel opens upward), and content that
 * grows a second after Products opens, so the panel measures it again. Two
 * buttons call {@code show} on Solutions and {@code hide}, and a label shows
 * the open item. In the Account panel the button closes it, the check box,
 * the combo box and the date picker do not.</p>
 */
public class RXNavigationMenuShowcase extends RXShowcaseApplication {

    private final RXNavigationMenu menu = new RXNavigationMenu();
    private final VBox productsBox = new VBox();
    private final Label loading = new Label("Loading products…");
    private Node productsGrid;
    private RXNavigationMenuItem products;
    private RXNavigationMenuItem solutions;
    private BorderPane page;
    private HBox header;

    // ==================== Showcase wiring ====================

    @Override
    protected String title() {
        return "RXNavigationMenu";
    }

    @Override
    protected String subtitle() {
        return "Site navigation with one shared, morphing panel";
    }

    @Override
    protected String windowTitle() {
        return "RXNavigationMenu Showcase";
    }

    @Override
    protected Node createPreview() {
        productsGrid = links(2,
                "Payments", "Accept payments online",
                "Billing", "Subscriptions and invoices",
                "Connect", "Payments for platforms",
                "Terminal", "In-person payments",
                "Radar", "Fraud prevention",
                "Issuing", "Physical and virtual cards");
        productsBox.getChildren().setAll(productsGrid);
        loading.setStyle("-fx-text-fill: -rx-on-surface-secondary;");
        products = RXNavigationMenuItem.of("Products", productsBox);
        solutions = RXNavigationMenuItem.of("Solutions", links(1,
                "Startups", "Launch in days",
                "Enterprises", "Scale across the world",
                "Marketplaces", "Pay out many sellers"));
        RXNavigationMenuItem developers = RXNavigationMenuItem.of("Developers", links(3,
                "Documentation", "Guides and tutorials",
                "API reference", "Every endpoint",
                "Libraries", "SDKs for each language",
                "Status", "Uptime and incidents",
                "Changelog", "What is new",
                "Samples", "Code to start from"));
        RXNavigationMenuItem pricing = RXNavigationMenuItem.of("Pricing");
        RXNavigationMenuItem account = RXNavigationMenuItem.of("Account", accountForm());
        menu.getItems().setAll(products, solutions, developers, pricing, account);

        Label logo = new Label("Northwind");
        logo.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
        header = new HBox(24.0, logo, menu);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(10.0, 20.0, 10.0, 20.0));
        header.setStyle("-fx-background-color: -fx-control-inner-background;");

        Label hint = new Label("Rest the pointer on Products, then move along the menus.");
        hint.setWrapText(true);
        VBox body = new VBox(hint);
        body.setAlignment(Pos.CENTER);
        body.setPadding(new Insets(24.0));
        page = new BorderPane(body);
        page.setTop(header);
        return page;
    }

    @Override
    protected List<Section> createSections() {
        return List.of(
                section("Opening", buildOpeningGrid()),
                section("Panel", buildPanelGrid()),
                section("Layout", buildLayoutGrid()),
                section("From code", buildCodeGrid()));
    }

    // ==================== Sections ====================

    private Node buildOpeningGrid() {
        ComboBox<RXNavigationMenu.OpenTrigger> trigger = new ComboBox<>();
        trigger.getItems().setAll(RXNavigationMenu.OpenTrigger.values());
        trigger.setValue(menu.getOpenTrigger());
        trigger.setMaxWidth(Double.MAX_VALUE);
        menu.openTriggerProperty().bind(trigger.valueProperty());

        Slider openDelay = createSlider(0.0, 1000.0, menu.getOpenDelay().toMillis());
        menu.openDelayProperty().bind(Bindings.createObjectBinding(
                () -> Duration.millis(openDelay.getValue()), openDelay.valueProperty()));
        Slider closeDelay = createSlider(0.0, 1000.0, menu.getCloseDelay().toMillis());
        menu.closeDelayProperty().bind(Bindings.createObjectBinding(
                () -> Duration.millis(closeDelay.getValue()), closeDelay.valueProperty()));
        return createGrid(
                row("Open on", trigger),
                row("Open delay", openDelay, createValueLabel(openDelay, "%.0f ms")),
                row("Close delay", closeDelay, createValueLabel(closeDelay, "%.0f ms")));
    }

    private Node buildPanelGrid() {
        CheckBox animated = new CheckBox("Animated");
        animated.setSelected(menu.isAnimated());
        menu.animatedProperty().bind(animated.selectedProperty());
        CheckBox arrow = new CheckBox("Show arrow");
        arrow.setSelected(menu.isArrowVisible());
        menu.arrowVisibleProperty().bind(arrow.selectedProperty());
        CheckBox hideOnAction = new CheckBox("Close on a button or link action");
        hideOnAction.setSelected(menu.isHideOnAction());
        menu.hideOnActionProperty().bind(hideOnAction.selectedProperty());
        return createGrid(row(animated), row(arrow), row(hideOnAction));
    }

    private Node buildLayoutGrid() {
        CheckBox rightToLeft = new CheckBox("Right to left");
        page.nodeOrientationProperty().bind(Bindings.when(rightToLeft.selectedProperty())
                .then(NodeOrientation.RIGHT_TO_LEFT)
                .otherwise(NodeOrientation.LEFT_TO_RIGHT));
        CheckBox bottom = new CheckBox("Header at the bottom");
        bottom.selectedProperty().addListener((obs, was, now) -> {
            menu.hide();
            if (now) {
                page.setTop(null);
                page.setBottom(header);
            } else {
                page.setBottom(null);
                page.setTop(header);
            }
        });
        CheckBox lazy = new CheckBox("Products load after a second");
        menu.activeItemProperty().addListener((obs, old, item) -> {
            if (item != products || !lazy.isSelected()) {
                return;
            }
            productsBox.getChildren().setAll(loading);
            PauseTransition delay = new PauseTransition(Duration.seconds(1.0));
            delay.setOnFinished(event -> productsBox.getChildren().setAll(productsGrid));
            delay.play();
        });
        return createGrid(row(rightToLeft), row(bottom), row(lazy));
    }

    private Node buildCodeGrid() {
        Button show = new Button("show(Solutions)");
        show.setOnAction(event -> menu.show(solutions));
        Button hide = new Button("hide()");
        hide.setOnAction(event -> menu.hide());
        Label active = new Label();
        active.textProperty().bind(Bindings.createStringBinding(() -> {
            RXNavigationMenuItem item = menu.getActiveItem();
            return item == null ? "none" : item.getText();
        }, menu.activeItemProperty()));
        return createGrid(row(new HBox(8.0, show, hide)), row("Open item", active));
    }

    // ==================== Content ====================

    // The panel is not below the showcase's style sheets, so the text is
    // styled inline with tokens the panel defines.
    private static Node links(int columns, String... titlesAndDescriptions) {
        GridPane grid = new GridPane();
        grid.setHgap(8.0);
        grid.setVgap(4.0);
        for (int i = 0; i < titlesAndDescriptions.length / 2; i++) {
            Label title = new Label(titlesAndDescriptions[2 * i]);
            title.setStyle("-fx-font-weight: bold; -fx-text-fill: -rx-on-surface;");
            Label description = new Label(titlesAndDescriptions[2 * i + 1]);
            description.setStyle("-fx-text-fill: -rx-on-surface-secondary;");
            Hyperlink link = new Hyperlink();
            link.setGraphic(new VBox(2.0, title, description));
            link.setPrefWidth(190.0);
            link.setStyle("-fx-padding: 6 8;");
            grid.add(link, i % columns, i / columns);
        }
        return grid;
    }

    private static Node accountForm() {
        Label title = new Label("Account settings");
        title.setStyle("-fx-font-weight: bold; -fx-text-fill: -rx-on-surface;");
        CheckBox remember = new CheckBox("Remember this device");
        ComboBox<String> region = new ComboBox<>(FXCollections.observableArrayList("Europe", "Americas", "Asia"));
        region.setValue("Europe");
        region.setMaxWidth(Double.MAX_VALUE);
        DatePicker since = new DatePicker();
        since.setPromptText("Member since");
        Button save = new Button("Save");
        HBox actions = new HBox(save);
        actions.setAlignment(Pos.CENTER_RIGHT);
        VBox form = new VBox(10.0, title, remember, region, since, actions);
        form.setPrefWidth(240.0);
        return form;
    }

    /**
     * Launches the showcase.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        launch(args);
    }
}
