package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXSidebar;
import io.github.leewyatt.rxcontrols.RXSidebar.Mode;
import io.github.leewyatt.rxcontrols.RXSidebarCaption;
import io.github.leewyatt.rxcontrols.RXSidebarItem;
import io.github.leewyatt.rxcontrols.RXSidebarSeparator;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.samples.support.SampleAuthor;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.frame;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.iconButton;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.pill;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.text;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.wideFrame;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.wrapped;

/**
 * The RXSidebar page: an app sidebar with groups, counts, a profile footer and a
 * collapse-to-rail button, a sidebar that rests as an icon rail, a searchable docs
 * menu, actions next to pages, and a three-level tree with a smaller indent.
 */
public final class RXSidebarSamples {

    private static final double FRAME_WIDTH = 440.0;
    private static final double FRAME_HEIGHT = 330.0;
    private static final double NARROW_SIDEBAR = 210.0;

    private RXSidebarSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXSidebar.description"),
                List.of(example("RXSidebar.usage1"),
                        example("RXSidebar.usage2")),
                List.of(
                        SampleCard.canvas(example("RXSidebar.appSidebar.title"),
                                example("RXSidebar.appSidebar.hint"),
                                appSidebar()),
                        SampleCard.large(example("RXSidebar.iconRail.title"),
                                example("RXSidebar.iconRail.hint"),
                                rail()),
                        SampleCard.large(example("RXSidebar.searchTheMenu.title"),
                                example("RXSidebar.searchTheMenu.hint"),
                                search()),
                        SampleCard.large(example("RXSidebar.pagesAndActions.title"),
                                example("RXSidebar.pagesAndActions.hint"),
                                actions()),
                        SampleCard.large(example("RXSidebar.nestedFolders.title"),
                                example("RXSidebar.nestedFolders.hint"),
                                nested())),
                NavKit.STYLESHEET);
    }

    // ==================== App sidebar ====================

    private static Node appSidebar() {
        RXSidebar sidebar = new RXSidebar();
        sidebar.setExpandedWidth(232.0);
        sidebar.getStyleClass().add("app");

        StackPane logo = new StackPane(icon("bolt-icon"));
        logo.getStyleClass().add("logo");
        logo.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        Label name = text("Northwind", "app-name");
        BooleanBinding expanded = sidebar.modeProperty().isNotEqualTo(Mode.MINI);
        name.visibleProperty().bind(expanded);
        name.managedProperty().bind(expanded);
        logo.visibleProperty().bind(expanded);
        logo.managedProperty().bind(expanded);
        StackPane collapse = iconButton("menu-icon");
        collapse.addEventHandler(MouseEvent.MOUSE_CLICKED, event -> sidebar.setMode(
                sidebar.getMode() == Mode.MINI ? Mode.EXPANDED : Mode.MINI));
        HBox header = new HBox(10.0, logo, name, spacer(), collapse);
        header.setAlignment(Pos.CENTER);
        header.getStyleClass().add("sidebar-header");
        sidebar.setHeader(header);

        RXSidebarItem dashboard = page(ui("RXSidebar.dashboard"), "home-icon");
        RXSidebarItem inbox = page(ui("common.inbox"), "inbox-icon");
        inbox.setTrailing(pill("12", "rose"));
        RXSidebarItem mobile = RXSidebarItem.of(ui("common.mobileApp"));
        mobile.setTrailing(pill("3", "amber"));
        RXSidebarItem projects = RXSidebarItem.group(ui("common.projects"), icon("folder-icon"),
                RXSidebarItem.of(ui("common.websiteRedesign")), mobile);
        projects.setExpanded(true);
        RXSidebarItem reports = RXSidebarItem.group(ui("common.reports"), icon("chart-icon"),
                RXSidebarItem.of(ui("RXSidebar.sales")), RXSidebarItem.of(ui("RXSidebar.traffic")),
                        RXSidebarItem.of(ui("common.customers")));
        RXSidebarItem calendar = page(ui("common.calendar"), "calendar-icon");
        calendar.setTrailing(pill(ui("common.new"), "teal"));
        sidebar.getItems().addAll(dashboard, inbox, new RXSidebarCaption(ui("common.workspace")), projects, reports, calendar);
        sidebar.getBottomItems().addAll(page(ui("common.settings"), "settings-icon"), page(ui("common.help"), "help-icon"));
        sidebar.setFooter(profile(expanded));
        sidebar.selectItem(mobile);

        BorderPane app = new BorderPane(content(sidebar));
        app.setLeft(sidebar);
        return wideFrame(560.0, app);
    }

    private static Node profile(BooleanBinding expanded) {
        Label avatar = text("LW", "avatar");
        avatar.setAlignment(Pos.CENTER);
        avatar.setMinSize(32.0, 32.0);
        avatar.setMaxSize(32.0, 32.0);
        VBox who = new VBox(1.0, text(SampleAuthor.NAME, "copy-strong"), text(SampleAuthor.X_HANDLE, "muted"));
        who.visibleProperty().bind(expanded);
        who.managedProperty().bind(expanded);
        HBox profile = new HBox(10.0, avatar, who);
        profile.setAlignment(Pos.CENTER_LEFT);
        profile.getStyleClass().add("sidebar-footer");
        return profile;
    }

    // ==================== Icon rail ====================

    private static Node rail() {
        RXSidebar sidebar = new RXSidebar();
        sidebar.setMode(Mode.MINI);
        RXSidebarItem music = page(ui("RXSidebar.listenNow"), "music-icon");
        sidebar.getItems().addAll(music, page(ui("RXSidebar.browse"), "search-icon"),
                RXSidebarItem.group(ui("RXSidebar.library"), icon("folder-icon"),
                        RXSidebarItem.of(ui("common.albums")), RXSidebarItem.of(ui("RXSidebar.artists")),
                                RXSidebarItem.of(ui("RXSidebar.songs"))),
                RXSidebarItem.group(ui("RXSidebar.playlists"), icon("note-icon"),
                        RXSidebarItem.of(ui("RXSidebar.morningRun")), RXSidebarItem.of(ui("common.focus")),
                                RXSidebarItem.of(ui("RXSidebar.roadTrip"))));
        sidebar.getBottomItems().add(page(ui("common.settings"), "settings-icon"));
        sidebar.selectItem(music);
        BorderPane app = new BorderPane(content(sidebar));
        app.setLeft(sidebar);
        return frame(FRAME_WIDTH, FRAME_HEIGHT, app);
    }

    // ==================== Search ====================

    private static Node search() {
        RXSidebar sidebar = new RXSidebar();
        sidebar.setExpandedWidth(NARROW_SIDEBAR);
        RXSidebarItem invoices = RXSidebarItem.of(ui("common.billing"));
        invoices.getKeywords().addAll("Invoice", "Payment", ui("RXSidebar.invoice"), ui("common.payment"));
        RXSidebarItem account = RXSidebarItem.group(ui("common.account"), icon("person-icon"),
                RXSidebarItem.of(ui("common.profile")), invoices, RXSidebarItem.of(ui("common.security")));
        RXSidebarItem start = RXSidebarItem.of(ui("RXSidebar.install"));
        RXSidebarItem guides = RXSidebarItem.group(ui("RXSidebar.guides"), icon("note-icon"),
                start, RXSidebarItem.of(ui("RXSidebar.firstProject")), RXSidebarItem.of(ui("common.deploy")));
        guides.setExpanded(true);
        RXSidebarItem api = RXSidebarItem.group("API", icon("code-icon"),
                RXSidebarItem.of(ui("RXSidebar.requests")), RXSidebarItem.of("Webhooks"), RXSidebarItem.of(ui("RXSidebar.rateLimits")));
        sidebar.getItems().addAll(guides, api, account);
        sidebar.selectItem(start);

        RXTextField field = new RXTextField();
        field.setPromptText(ui("RXSidebar.searchDocs"));
        field.setLeading(icon("search-icon", "field-icon"));
        field.textProperty().addListener((obs, old, query) -> sidebar.setFilter(RXSidebar.textFilter(query)));
        StackPane header = new StackPane(field);
        header.setPadding(new Insets(10.0));
        sidebar.setHeader(header);
        sidebar.setPlaceholder(text(ui("RXSidebar.noPagesMatch"), "muted"));

        BorderPane app = new BorderPane(content(sidebar));
        app.setLeft(sidebar);
        return frame(FRAME_WIDTH, FRAME_HEIGHT, app);
    }

    // ==================== Actions ====================

    private static Node actions() {
        RXSidebar sidebar = new RXSidebar();
        sidebar.setExpandedWidth(NARROW_SIDEBAR);
        Label status = wrapped(ui("RXSidebar.clickNewNoteOrImport"), "muted");
        RXSidebarItem notes = page(ui("RXSidebar.allNotes"), "note-icon");
        RXSidebarItem billing = page(ui("common.billing"), "card-icon");
        billing.setDisable(true);
        sidebar.getTopItems().addAll(
                RXSidebarItem.action(ui("common.newNote"), icon("add-icon", "teal"),
                        event -> status.setText(ui("RXSidebar.createdUntitledNote"))),
                RXSidebarItem.action(ui("RXSidebar.import"), icon("upload-icon", "sky"),
                        event -> status.setText(ui("RXSidebar.importStarted"))),
                new RXSidebarSeparator());
        sidebar.getItems().addAll(notes, page(ui("common.starred"), "star-icon"), page(ui("RXSidebar.shared"), "people-icon"),
                new RXSidebarSeparator(), page(ui("RXSidebar.trash"), "delete-icon"), billing);
        sidebar.selectItem(notes);

        VBox content = content(sidebar);
        content.getChildren().add(status);
        BorderPane app = new BorderPane(content);
        app.setLeft(sidebar);
        return frame(FRAME_WIDTH, FRAME_HEIGHT, app);
    }

    // ==================== Nested ====================

    private static Node nested() {
        RXSidebar sidebar = new RXSidebar();
        sidebar.setExpandedWidth(NARROW_SIDEBAR);
        sidebar.setIndent(14.0);
        RXSidebarItem logo = RXSidebarItem.of("logo.svg");
        RXSidebarItem assets = RXSidebarItem.group("assets", null, logo, RXSidebarItem.of("hero.png"));
        assets.setExpanded(true);
        RXSidebarItem site = RXSidebarItem.group("website", icon("folder-icon", "amber"),
                assets, RXSidebarItem.of("index.html"), RXSidebarItem.of("styles.css"));
        site.setExpanded(true);
        RXSidebarItem docs = RXSidebarItem.group("documents", icon("folder-icon", "sky"),
                RXSidebarItem.of("budget.xlsx"), RXSidebarItem.of("notes.md"));
        RXSidebarItem photos = RXSidebarItem.group("photos", icon("folder-icon", "pink"),
                RXSidebarItem.group("2026", null, RXSidebarItem.of("summer"), RXSidebarItem.of("winter")));
        sidebar.getItems().addAll(site, docs, photos);
        sidebar.selectItem(logo);

        BorderPane app = new BorderPane(content(sidebar));
        app.setLeft(sidebar);
        return frame(FRAME_WIDTH, FRAME_HEIGHT, app);
    }

    // ==================== Shared ====================

    private static RXSidebarItem page(String name, String iconClass) {
        return RXSidebarItem.of(name, icon(iconClass, "nav-icon"));
    }

    /** The page area next to a sidebar, showing the selected page. */
    private static VBox content(RXSidebar sidebar) {
        Label title = wrapped("", "page-title");
        title.textProperty().bind(Bindings.createStringBinding(() -> {
            RXSidebarItem selected = sidebar.getSelectedItem();
            return selected == null ? ui("RXSidebar.noPageSelected") : selected.getText();
        }, sidebar.selectedItemProperty()));
        Label path = wrapped("", "muted");
        path.textProperty().bind(Bindings.createStringBinding(() -> {
            RXSidebarItem selected = sidebar.getSelectedItem();
            if (selected == null || selected.getParent() == null) {
                return ui("common.home");
            }
            return ui("RXSidebar.home").formatted(selected.getParent().getText());
        }, sidebar.selectedItemProperty()));
        Region line1 = placeholderLine(0.9);
        Region line2 = placeholderLine(0.7);
        Region line3 = placeholderLine(0.8);
        VBox content = new VBox(8.0, path, title, line1, line2, line3);
        content.getStyleClass().add("page-area");
        return content;
    }

    private static Region placeholderLine(double share) {
        Region line = new Region();
        line.getStyleClass().add("placeholder-line");
        line.setMaxWidth(Region.USE_PREF_SIZE);
        line.setPrefWidth(180.0 * share);
        return line;
    }
}
