package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXBorderBeam;
import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXTour;
import io.github.leewyatt.rxcontrols.RXTourStep;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.util.Duration;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.growingFrame;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.pill;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.text;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.wrapped;

/**
 * The RXTour page: a project workspace whose welcome tour starts on its own the
 * first time the page opens. The tour greets the user in the middle of the
 * window, points at the sidebar and at a search field that stays usable, waits
 * for a click on New project, shows the new project and ends at the button
 * that starts it again. The workspace is an overlay pane of its own, so the
 * tour covers only the workspace.
 */
public final class RXTourSamples {

    private static final double MIN_FRAME_HEIGHT = 360.0;
    private static final double TILE_SIZE = 34.0;
    private static final Color VIOLET = Color.web("#8b5cf6");
    private static final Color PINK = Color.web("#ec4899");

    private RXTourSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the page lifecycle, which starts the tour the first time the page is shown
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return new SampleContent(
                example("RXTour.description"),
                List.of(example("RXTour.usage1"),
                        example("RXTour.usage2")),
                List.of(SampleCard.canvas(example("RXTour.welcomeTour.title"),
                        example("RXTour.welcomeTour.hint"),
                        workspace(life)).fillPageHeight()),
                NavKit.STYLESHEET);
    }

    // ==================== Workspace ====================

    private static Node workspace(SampleLifecycle life) {
        TextField search = new TextField();
        search.setPromptText(ui("RXTour.searchProjects"));
        search.setPrefWidth(220.0);
        RXButton create = plain(ui("common.newProject"));
        create.setGraphic(icon("add-icon", "field-icon"));
        RXButton again = plain(ui("RXTour.takeTheTour"));
        again.setGraphic(icon("help-icon", "field-icon"));
        RXBorderBeam beam = new RXBorderBeam(again);
        beam.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        HBox brand = new HBox(8.0, icon("bolt-icon", "violet"), text("RXControls", "headline"));
        brand.setAlignment(Pos.CENTER_LEFT);
        brand.setMinWidth(Region.USE_PREF_SIZE);
        create.setMinWidth(Region.USE_PREF_SIZE);
        beam.setMinWidth(Region.USE_PREF_SIZE);
        HBox bar = new HBox(12.0, brand, search, create, spacer(), beam);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("frame-bar");

        VBox sidebar = sidebar();
        Label count = text("", "muted");
        VBox projects = new VBox(4.0,
                project(ui("common.websiteRedesign"), ui("RXTour.design12Tasks"), "palette-icon", "pink", ui("RXTour.onTrack"), "teal"),
                project(ui("common.mobileApp"), ui("RXTour.engineering30Tasks"), "code-icon", "sky", ui("RXTour.atRisk"), "amber"),
                project(ui("RXTour.springCampaign"), ui("RXTour.marketing8Tasks"), "chart-icon", "orange", ui("common.planning"), "sky"));
        int[] total = {projects.getChildren().size()};
        count.setText(ui("RXTour.active").formatted(total[0]));
        HBox head = new HBox(10.0, text(ui("common.projects"), "page-title"), count);
        head.setAlignment(Pos.BASELINE_LEFT);
        // The list scrolls once it outgrows the window; a step whose target is
        // scrolled away scrolls it back into view.
        ScrollPane list = new ScrollPane(projects);
        list.setFitToWidth(true);
        list.getStyleClass().add("plain");
        VBox.setVgrow(list, Priority.ALWAYS);
        VBox page = new VBox(12.0, head, list);
        page.getStyleClass().add("page-area");

        BorderPane window = new BorderPane(page);
        window.setTop(bar);
        window.setLeft(new HBox(sidebar, new Separator(Orientation.VERTICAL)));
        RXOverlayPane pane = new RXOverlayPane(window);

        RXTourStep welcome = new RXTourStep(null, ui("RXTour.welcomeToRxcontrols"), null);
        welcome.setContent(welcome());
        RXTourStep make = new RXTourStep(create, ui("RXTour.createAProject"), null);
        make.setContent(clickToGoOn());
        make.setAdvanceOn(ActionEvent.ACTION);
        // The new project is the target of the next step once it is there.
        RXTourStep made = new RXTourStep(null, ui("RXTour.hereItIs"), ui("RXTour.newProjectsShowUpAtThe"));
        RXTour tour = new RXTour(
                welcome,
                new RXTourStep(sidebar, ui("RXTour.findYourWay"),
                        ui("RXTour.projectsTheCalendarAndTheInbox")),
                new RXTourStep(search, ui("RXTour.trySearch"),
                        ui("RXTour.theHighlightedFieldWorksWhileThe")),
                make,
                made,
                new RXTourStep(beam, ui("RXTour.comeBackAnyTime"),
                        ui("RXTour.thisTourOpenedOnItsOwn")));

        create.setOnAction(event -> {
            total[0]++;
            HBox row = project(ui("RXTour.untitledProject"), ui("RXTour.justNowNoTasksYet"), "star-icon", "violet", ui("RXTour.new"),
                    "violet");
            projects.getChildren().add(0, row);
            count.setText(ui("RXTour.active").formatted(total[0]));
            made.setTarget(row);
        });
        again.setOnAction(event -> tour.start(pane));

        beam.setBeamFill(new LinearGradient(0.0, 0.0, 1.0, 0.0, true, CycleMethod.NO_CYCLE,
                new Stop(0.0, VIOLET), new Stop(1.0, PINK)));
        beam.setBeamSize(40.0);
        beam.setBeamCount(2);
        beam.setLineWidth(1.5);
        beam.setCycleDuration(Duration.seconds(1.8));
        beam.activeProperty().bind(tour.showingProperty().not());

        // Shown once, the way an application shows its welcome tour: the first
        // time the page opens. The page is in its window by the next pulse.
        boolean[] shown = new boolean[1];
        life.whenShown(() -> {
            if (!shown[0]) {
                shown[0] = true;
                Platform.runLater(() -> {
                    if (pane.getScene() != null && !tour.isShowing()) {
                        tour.start(pane);
                    }
                });
            }
        });
        return growingFrame(MIN_FRAME_HEIGHT, pane);
    }

    private static VBox sidebar() {
        VBox sidebar = new VBox(2.0);
        sidebar.setPadding(new Insets(12.0, 8.0, 12.0, 8.0));
        sidebar.setPrefWidth(170.0);
        String[][] items = {{ui("common.home"), "home-icon"}, {ui("common.projects"), "folder-icon"},
                {ui("common.calendar"), "calendar-icon"},
                {ui("common.inbox"), "inbox-icon"}, {ui("common.settings"), "settings-icon"}};
        for (String[] item : items) {
            HBox row = new HBox(12.0, icon(item[1]), wrapped(item[0], "copy"));
            if (ui("common.inbox").equals(item[0])) {
                row.getChildren().addAll(spacer(), pill("3", "rose"));
            }
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().addAll("menu-row", "clickable");
            sidebar.getChildren().add(row);
        }
        return sidebar;
    }

    private static HBox project(String name, String detail, String iconClass, String color, String status,
                                String statusColor) {
        StackPane tile = new StackPane(icon(iconClass, "on-color", "field-icon"));
        tile.getStyleClass().addAll("tile", color);
        // The stylesheet sizes a tile for a gallery; a list row wants a small one.
        tile.setMinSize(TILE_SIZE, TILE_SIZE);
        tile.setMaxSize(TILE_SIZE, TILE_SIZE);
        VBox text = new VBox(2.0, text(name, "copy-strong"), text(detail, "muted"));
        HBox row = new HBox(12.0, tile, text, spacer(), pill(status, statusColor));
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("list-row");
        return row;
    }

    // The welcome step shows its own content instead of a description.
    private static Node welcome() {
        StackPane badge = new StackPane(icon("bolt-icon", "on-color"));
        badge.getStyleClass().addAll("tile", "violet");
        badge.setMinSize(TILE_SIZE, TILE_SIZE);
        badge.setMaxSize(TILE_SIZE, TILE_SIZE);
        HBox intro = new HBox(12.0, badge, wrapped(ui("RXTour.aOneMinuteLookAroundYour"), "copy"));
        intro.setAlignment(Pos.CENTER_LEFT);
        HBox keys = new HBox(6.0, key("←"), key("→"), text(ui("RXTour.toMove"), "muted"), key("Esc"),
                text(ui("RXTour.toLeave"), "muted"));
        keys.setAlignment(Pos.CENTER_LEFT);
        return new VBox(10.0, intro, keys);
    }

    // A step that waits for a click has no Next button; its text marks the name of the
    // button to click.
    private static Node clickToGoOn() {
        String[] parts = ui("RXTour.thisStepHasNoNextButton").split("%s", -1);
        Text before = new Text(parts[0]);
        Text after = new Text(parts[1]);
        before.getStyleClass().add("tour-text");
        after.getStyleClass().add("tour-text");
        return new TextFlow(before, text(ui("common.newProject"), "tour-mark"), after);
    }

    private static Label key(String value) {
        Label key = text(value, "pill");
        key.setMinWidth(Region.USE_PREF_SIZE);
        return key;
    }
}
