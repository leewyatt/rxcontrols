package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXBursts;
import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCopyButton;
import io.github.leewyatt.rxcontrols.RXDialog;
import io.github.leewyatt.rxcontrols.RXDialogContent;
import io.github.leewyatt.rxcontrols.RXImageView;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXSegmentedControl;
import io.github.leewyatt.rxcontrols.RXSegmentedItem;
import io.github.leewyatt.rxcontrols.RXSidebar;
import io.github.leewyatt.rxcontrols.RXSidebarItem;
import io.github.leewyatt.rxcontrols.RXSnackbars;
import javafx.beans.value.ObservableBooleanValue;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.solid;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.text;

/**
 * The RXOverlayPane page: a small photo app with one pane around its window and one around
 * its content, a drawing of the layers from the bottom up, and the line of code that wraps
 * the root of a scene.
 */
public final class RXOverlayPaneSamples {

    private static final double SHEET_WIDTH = 220.0;
    private static final double SHEET_HEIGHT = 74.0;
    private static final double SHEET_SHIFT_X = 28.0;
    private static final double SHEET_SHIFT_Y = 32.0;

    /** Which of the two panes of the photo app shows the overlay. */
    private enum Range {
        PANEL, WINDOW
    }

    private RXOverlayPaneSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXOverlayPane.description"),
                List.of(SampleCard.canvas(example("RXOverlayPane.nearestPane.title"),
                                example("RXOverlayPane.nearestPane.hint"),
                                photoApp()),
                        SampleCard.large(example("RXOverlayPane.layerOrder.title"),
                                example("RXOverlayPane.layerOrder.hint"),
                                layers()),
                        SampleCard.large(example("RXOverlayPane.wrapTheRoot.title"),
                                example("RXOverlayPane.wrapTheRoot.hint"),
                                wrapTheRoot())),
                FeedbackKit.STYLESHEET);
    }

    // ==================== Nearest pane ====================

    private static Node photoApp() {
        RXSegmentedControl<Range> range = new RXSegmentedControl<>(
                RXSegmentedItem.of(Range.PANEL, ui("RXOverlayPane.thisPanel")),
                RXSegmentedItem.of(Range.WINDOW, ui("RXOverlayPane.wholeWindow")));
        range.select(Range.PANEL);
        HBox options = new HBox(12.0, text(ui("RXOverlayPane.showIn"), "copy"), range);
        options.setAlignment(Pos.CENTER_LEFT);

        RXSidebar sidebar = new RXSidebar();
        sidebar.setExpandedWidth(190.0);
        sidebar.getItems().setAll(new RXSidebarItem(ui("common.photos"), icon("photo-icon")),
                new RXSidebarItem(ui("common.albums"), icon("folder-icon")),
                new RXSidebarItem(ui("common.calendar"), icon("calendar-icon")),
                new RXSidebarItem(ui("common.settings"), icon("tune-icon")));

        Label heading = text("", "headline");
        HBox photos = new HBox(12.0);
        for (int i = 1; i <= 3; i++) {
            RXImageView photo = new RXImageView(SampleImages.scenery(i));
            photo.setImageRadius(8.0);
            photo.setMinSize(0.0, 0.0);
            photo.setPrefSize(160.0, 150.0);
            HBox.setHgrow(photo, Priority.ALWAYS);
            photos.getChildren().add(photo);
        }
        VBox.setVgrow(photos, Priority.ALWAYS);
        sidebar.selectedItemProperty().addListener((obs, old, item) -> heading.setText(item.getText()));
        sidebar.selectItem((RXSidebarItem) sidebar.getItems().get(0));

        RXButton dialog = solid(ui("RXOverlayPane.dialog"));
        RXButton snackbar = plain(ui("RXOverlayPane.snackbar"));
        RXButton burst = plain(ui("RXOverlayPane.burst"));
        HBox actions = new HBox(10.0, dialog, snackbar, burst);
        actions.setAlignment(Pos.CENTER_LEFT);
        VBox panel = new VBox(14.0, heading, photos, actions);
        panel.getStyleClass().add("overlay-panel");

        RXOverlayPane panelPane = new RXOverlayPane(panel);
        StackPane inner = outlined(panelPane, "new RXOverlayPane(panel)",
                range.valueProperty().isEqualTo(Range.PANEL));
        HBox.setHgrow(inner, Priority.ALWAYS);
        HBox window = new HBox(sidebar, inner);
        RXOverlayPane windowPane = new RXOverlayPane(window);
        StackPane outer = outlined(windowPane, "new RXOverlayPane(window)",
                range.valueProperty().isEqualTo(Range.WINDOW));
        // At the bottom a snackbar would cover the buttons.
        panelPane.getOrCreateSnackbarHost().setPosition(Pos.TOP_CENTER);
        windowPane.getOrCreateSnackbarHost().setPosition(Pos.TOP_CENTER);

        // A request goes to the nearest pane above its node, so the node picks the pane:
        // the panel is in the inner one, the sidebar only in the outer one.
        Supplier<Node> owner = () -> range.getValue() == Range.PANEL ? panel : sidebar;
        dialog.setOnAction(event -> showDialog(owner.get(), range.getValue()));
        snackbar.setOnAction(event -> RXSnackbars.success(owner.get(), ui("common.saved")));
        burst.setOnAction(event -> {
            Point2D center = owner.get().sceneToLocal(
                    burst.localToScene(burst.getWidth() / 2.0, burst.getHeight() / 2.0));
            RXBursts.playAt(owner.get(), center.getX(), center.getY());
        });
        return new VBox(14.0, options, FeedbackKit.screen(720.0, 340.0, outer));
    }

    private static void showDialog(Node owner, Range range) {
        RXDialog<ButtonType> dialog = new RXDialog<>();
        dialog.setContent(new RXDialogContent(ui("RXOverlayPane.saveTheAlbum"),
                ui(range == Range.PANEL ? "RXOverlayPane.onlyThePanelIsDimmed" : "RXOverlayPane.theWindowIsDimmed")));
        dialog.getButtonTypes().setAll(ButtonType.CANCEL, ButtonType.OK);
        dialog.show(owner);
    }

    // Frames the pane that shows the overlays, and names it, above anything it shows.
    private static StackPane outlined(RXOverlayPane pane, String code, ObservableBooleanValue current) {
        Label tag = text(code, "pane-tag");
        tag.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        StackPane outline = new StackPane(tag);
        outline.getStyleClass().add("pane-outline");
        outline.setAlignment(Pos.TOP_RIGHT);
        outline.setMouseTransparent(true);
        outline.visibleProperty().bind(current);
        return new StackPane(pane, outline);
    }

    // ==================== Layers ====================

    private static Node layers() {
        List<Label> sheets = new ArrayList<>();
        sheets.add(sheet(ui("RXOverlayPane.pageContent"), "photo-icon", "content"));
        sheets.add(sheet(ui("RXOverlayPane.navigationPanel"), "link-icon", "navigation"));
        sheets.add(sheet(ui("RXOverlayPane.snackbar"), "chat-icon", "snackbar"));
        sheets.add(sheet(ui("RXOverlayPane.dialog"), "note-icon", "dialog"));
        sheets.add(sheet(ui("RXOverlayPane.tour"), "walk-icon", "tour"));
        sheets.add(sheet(ui("RXOverlayPane.burst"), "spark-icon", "burst"));
        int last = sheets.size() - 1;
        Pane stack = new Pane();
        for (int i = 0; i <= last; i++) {
            sheets.get(i).relocate(i * SHEET_SHIFT_X, (last - i) * SHEET_SHIFT_Y);
            stack.getChildren().add(sheets.get(i));
        }
        stack.setPrefSize(SHEET_WIDTH + last * SHEET_SHIFT_X, SHEET_HEIGHT + last * SHEET_SHIFT_Y);
        stack.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return stack;
    }

    private static Label sheet(String name, String iconClass, String styleClass) {
        Label sheet = text(name, "layer-sheet");
        sheet.getStyleClass().add(styleClass);
        sheet.setGraphic(icon(iconClass));
        sheet.setAlignment(Pos.BOTTOM_LEFT);
        sheet.setPrefSize(SHEET_WIDTH, SHEET_HEIGHT);
        return sheet;
    }

    // ==================== Wrap the root ====================

    private static Node wrapTheRoot() {
        String wrap = "stage.setScene(new Scene(new RXOverlayPane(root)));";
        Label code = text(wrap + "\n\n// " + ui("RXOverlayPane.saveIsAButtonInRoot")
                + "\ndialog.show(save);\nRXSnackbars.success(save, \"" + ui("common.saved") + "\");"
                + "\nRXBursts.play(save);", "code-block");
        code.setMaxWidth(Double.MAX_VALUE);
        RXCopyButton copy = new RXCopyButton();
        copy.setCopiedText(null);
        copy.setContentFactory(() -> RXCopyButton.textContent(wrap));
        copy.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        StackPane box = new StackPane(code, copy);
        box.getStyleClass().add("code-box");
        StackPane.setAlignment(copy, Pos.BOTTOM_RIGHT);
        return box;
    }
}
