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
import javafx.scene.Parent;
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
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.List;

/**
 * Showcase application for {@link RXNavigationMenu}.
 *
 * <p>The preview is a page with a site header whose menus share one panel:
 * two menus of links in slightly different sizes, a link item without a
 * panel (Pricing), and an Account menu whose panel holds a combo box, a date
 * picker, a check box and a button. A link marks the pointer with a light
 * background. The right pane sets the open trigger and the two hover delays,
 * whether the panel animates, shows its arrow and closes on an action, the
 * reading direction, a header at the bottom of the page (the panel opens
 * upward), and content that grows a second after Products opens, so the panel
 * measures it again. Two buttons call {@code show} on Resources and
 * {@code hide}, and a label shows the open item. In the Account panel the
 * button closes it, the other controls do not.</p>
 */
public class RXNavigationMenuShowcase extends RXShowcaseApplication {

    // The panel shows above the page, out of reach of the showcase's style
    // sheets, so each panel content carries this one itself.
    private static final String PANEL_STYLESHEET =
            RXNavigationMenuShowcase.class.getResource("rx-navigation-menu-showcase.css").toExternalForm();

    private final RXNavigationMenu menu = new RXNavigationMenu();
    private final VBox productsBox = new VBox();
    private final Label loading = new Label("Loading products…");
    private Node productsGrid;
    private RXNavigationMenuItem products;
    private RXNavigationMenuItem resources;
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
        productsGrid = links(190.0, 2,
                "Analytics", "Live reports and charts",
                "Automation", "Run tasks on a schedule",
                "Storage", "Files and backups",
                "Messaging", "Email, chat and push",
                "Identity", "Sign-in and accounts",
                "Monitoring", "Alerts when things break");
        productsBox.getChildren().setAll(productsGrid);
        productsBox.getStylesheets().add(PANEL_STYLESHEET);
        loading.getStyleClass().add("loading");
        products = RXNavigationMenuItem.of("Products", productsBox);
        resources = RXNavigationMenuItem.of("Resources", withPanelStyles(links(170.0, 2,
                "Documentation", "Guides and API reference",
                "Tutorials", "Learn step by step",
                "Blog", "News and stories",
                "Community", "Ask and share ideas")));
        RXNavigationMenuItem account = RXNavigationMenuItem.of("Account", withPanelStyles(accountForm()));
        RXNavigationMenuItem pricing = RXNavigationMenuItem.of("Pricing");
        menu.getItems().setAll(products, resources, account, pricing);

        header = new HBox(menu);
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
        Button show = new Button("show(Resources)");
        show.setOnAction(event -> menu.show(resources));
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

    private static <T extends Parent> T withPanelStyles(T content) {
        content.getStylesheets().add(PANEL_STYLESHEET);
        return content;
    }

    // A grid of links, each a title over a one-line description; every column
    // is at least the given width.
    private static GridPane links(double width, int columns, String... titlesAndDescriptions) {
        GridPane grid = new GridPane();
        grid.getStyleClass().add("menu-links");
        grid.setHgap(4.0);
        grid.setVgap(4.0);
        for (int i = 0; i < titlesAndDescriptions.length / 2; i++) {
            Label title = new Label(titlesAndDescriptions[2 * i]);
            title.getStyleClass().add("title");
            Label description = new Label(titlesAndDescriptions[2 * i + 1]);
            description.getStyleClass().add("description");
            Hyperlink link = new Hyperlink();
            link.getStyleClass().add("link");
            link.setGraphic(new VBox(2.0, title, description));
            link.setMinWidth(width);
            link.setMaxWidth(Double.MAX_VALUE);
            grid.add(link, i % columns, i / columns);
        }
        return grid;
    }

    private static VBox accountForm() {
        Label title = new Label("Account settings");
        title.getStyleClass().add("title");
        ComboBox<String> region = new ComboBox<>(FXCollections.observableArrayList("Europe", "Americas", "Asia"));
        region.setValue("Europe");
        region.setMaxWidth(Double.MAX_VALUE);
        DatePicker since = new DatePicker();
        since.setPromptText("Member since");
        since.setMaxWidth(Double.MAX_VALUE);
        CheckBox remember = new CheckBox("Remember this device");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox footer = new HBox(remember, spacer, new Button("Save"));
        footer.setAlignment(Pos.CENTER_LEFT);
        VBox form = new VBox(10.0, title, region, since, footer);
        form.getStyleClass().add("account-form");
        form.setPrefWidth(340.0);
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
