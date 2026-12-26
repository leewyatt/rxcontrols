package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXBorderBeam;
import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCheckBox;
import io.github.leewyatt.rxcontrols.RXDialog;
import io.github.leewyatt.rxcontrols.RXDialogContent;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXRadioButton;
import io.github.leewyatt.rxcontrols.layout.RXFlowPane;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.solid;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.FeedbackKit.text;

/**
 * The RXDialog page: a project settings workspace demonstrates decisions, validated
 * input and converted results, while a configurable preview exposes the dialog chrome,
 * transitions and movable-card options in one place.
 */
public final class RXDialogSamples {

    private RXDialogSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        BooleanProperty dialogOpen = new SimpleBooleanProperty();
        return new SampleContent(
                example("RXDialog.description"),
                List.of(example("RXDialog.usage1"),
                        example("RXDialog.usage2")),
                List.of(
                        SampleCard.canvas(example("RXDialog.projectSettings.title"),
                                example("RXDialog.projectSettings.hint"),
                                projectSettings(dialogOpen)),
                        SampleCard.canvas(example("RXDialog.dialogPlayground.title"),
                                example("RXDialog.dialogPlayground.hint"),
                                playground(dialogOpen))),
                FeedbackKit.STYLESHEET);
    }

    // ==================== Project settings ====================

    private static Node projectSettings(BooleanProperty dialogOpen) {
        Label workspaceName = text(ui("RXDialog.weeklyPlanning"), "copy-strong");
        Label currentPlan = text(ui("common.pro"), "copy-strong");
        Label status = text(ui("RXDialog.workspaceSettingsAreUpToDate"), "workspace-status");

        RXButton rename = trigger(plain(ui("common.rename")), dialogOpen);
        RXButton changePlan = trigger(plain(ui("RXDialog.changePlan")), dialogOpen);
        RXButton delete = trigger(solid(ui("RXDialog.deleteWorkspace"), "danger"), dialogOpen);

        Label warning = text(ui("RXDialog.permanentlyRemoveThisWorkspaceAndIts"), "muted");
        warning.setWrapText(true);
        VBox rows = new VBox(
                settingRow("note-icon", ui("common.workspaceName"), workspaceName, highlighted(rename, "rename-beam")),
                settingRow("star-icon", ui("RXDialog.currentPlan"), currentPlan, highlighted(changePlan, "plan-beam")),
                settingRow("delete-icon", ui("RXDialog.dangerZone"), warning,
                        highlighted(delete, "delete-beam")));
        rows.getStyleClass().add("workspace-rows");

        StackPane brand = new StackPane(icon("folder-icon"));
        brand.getStyleClass().add("workspace-brand");
        brand.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        VBox heading = new VBox(2.0, text("Northwind Studio", "headline"),
                text(ui("RXDialog.projectSettings"), "muted"));
        HBox header = new HBox(12.0, brand, heading);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("workspace-header");
        HBox footer = new HBox(status);
        footer.getStyleClass().add("workspace-footer");

        VBox workspace = new VBox(header, rows, footer);
        workspace.getStyleClass().add("dialog-workspace");
        StackPane screen = screen(workspace, 380.0);

        rename.setOnAction(event -> showRenameDialog(workspace, dialogOpen, workspaceName, status));
        changePlan.setOnAction(event -> showPlanDialog(workspace, dialogOpen, currentPlan, status));
        delete.setOnAction(event -> showDeleteDialog(workspace, dialogOpen, status));
        return screen;
    }

    private static HBox settingRow(String iconClass, String title, Node value, Node action) {
        StackPane graphic = new StackPane(icon(iconClass));
        graphic.getStyleClass().add("settings-icon");
        graphic.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        VBox copy = new VBox(3.0, text(title, "copy"), value);
        HBox.setHgrow(copy, Priority.ALWAYS);
        HBox row = new HBox(12.0, graphic, copy, action);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("workspace-row");
        return row;
    }

    private static RXBorderBeam highlighted(Node content, String styleClass) {
        RXBorderBeam beam = new RXBorderBeam(content);
        beam.getStyleClass().addAll("dialog-action-beam", styleClass);
        beam.setMinWidth(Region.USE_PREF_SIZE);
        beam.setMaxWidth(Region.USE_PREF_SIZE);
        return beam;
    }

    private static void showRenameDialog(Node owner, BooleanProperty dialogOpen,
                                         Label workspaceName, Label status) {
        TextField field = new TextField(workspaceName.getText());
        Label error = text(ui("RXDialog.theNameCannotBeEmpty"), "error-text");
        error.setVisible(false);
        error.managedProperty().bind(error.visibleProperty());
        field.textProperty().addListener((obs, old, name) -> {
            if (!name.isBlank()) {
                error.setVisible(false);
            }
        });
        RXDialogContent content = new RXDialogContent();
        content.setHeaderText(ui("RXDialog.renameWorkspace"));
        content.setContent(new VBox(6.0, field, error));

        ButtonType saveType = new ButtonType(ui("common.save"), ButtonData.OK_DONE);
        RXDialog<ButtonType> dialog = new RXDialog<>();
        dialog.setContent(content);
        dialog.getButtonTypes().setAll(ButtonType.CANCEL, saveType);
        dialog.setResultConverter(type -> type);
        dialog.setOnCloseRequest(request -> {
            if (request.getButtonType() == saveType && field.getText().isBlank()) {
                error.setVisible(true);
                request.consume();
            }
        });
        dialog.setResultHandler(type -> {
            if (type == saveType) {
                workspaceName.setText(field.getText().trim());
                status.setText(ui("RXDialog.workspaceRenamedTo").formatted(workspaceName.getText()));
            }
        });
        open(dialog, owner, dialogOpen);
        field.requestFocus();
    }

    private static void showPlanDialog(Node owner, BooleanProperty dialogOpen,
                                       Label currentPlan, Label status) {
        ToggleGroup group = new ToggleGroup();
        VBox options = new VBox(10.0);
        for (String name : List.of(ui("common.basic"), ui("common.pro"), ui("common.team"))) {
            RXRadioButton radio = new RXRadioButton(name);
            radio.setToggleGroup(group);
            radio.setSelected(currentPlan.getText().equals(name));
            options.getChildren().add(radio);
        }

        RXDialogContent content = new RXDialogContent();
        content.setHeaderText(ui("common.chooseAPlan"));
        content.setContent(options);
        RXDialog<String> dialog = new RXDialog<>();
        dialog.setContent(content);
        dialog.getButtonTypes().setAll(ButtonType.CANCEL, ButtonType.APPLY);
        dialog.setResultConverter(type -> type == ButtonType.APPLY && group.getSelectedToggle() != null
                ? ((RXRadioButton) group.getSelectedToggle()).getText() : null);
        dialog.setResultHandler(name -> {
            if (name != null) {
                currentPlan.setText(name);
                status.setText(ui("RXDialog.planChangedTo").formatted(name));
            }
        });
        open(dialog, owner, dialogOpen);
    }

    private static void showDeleteDialog(Node owner, BooleanProperty dialogOpen, Label status) {
        ButtonType deleteType = new ButtonType(ui("common.delete"), ButtonData.OK_DONE);
        RXDialogContent content = new RXDialogContent(ui("RXDialog.deleteThisWorkspace"),
                ui("RXDialog.northwindStudioAndAllOfIts"));
        Region warning = icon("warning-icon");
        warning.getStyleClass().add("danger");
        content.setGraphic(warning);

        RXDialog<ButtonType> dialog = new RXDialog<>();
        dialog.setContent(content);
        dialog.getButtonTypes().setAll(ButtonType.CANCEL, deleteType);
        dialog.setResultConverter(type -> type);
        dialog.setResultHandler(type -> status.setText(type == deleteType
                ? ui("RXDialog.deleteRequestedForNorthwindStudio") : ui("RXDialog.workspaceKept")));
        open(dialog, owner, dialogOpen);
    }

    // ==================== Playground ====================

    private static Node playground(BooleanProperty dialogOpen) {
        RXCheckBox closeButton = option(ui("RXDialog.closeButton"), false);
        RXCheckBox backdropClose = option(ui("RXDialog.backdropCloses"), true);
        RXCheckBox draggable = option(ui("RXDialog.draggable"), false);
        RXCheckBox resizable = option(ui("RXDialog.resizable"), false);

        RXFlowPane controls = new RXFlowPane(8.0, 8.0,
                closeButton, backdropClose, draggable, resizable);
        controls.setAnimated(false);
        controls.getStyleClass().add("dialog-toolbar");

        Label result = text(ui("RXDialog.noDecisionYet"), "muted");
        RXButton top = directionButton(ui("common.top"), false, dialogOpen);
        RXButton right = directionButton(ui("common.right"), false, dialogOpen);
        RXButton bottom = directionButton(ui("common.bottom"), false, dialogOpen);
        RXButton left = directionButton(ui("common.left"), false, dialogOpen);
        RXButton center = directionButton(ui("common.center"), true, dialogOpen);
        GridPane directions = new GridPane();
        directions.setHgap(10.0);
        directions.setVgap(10.0);
        directions.setAlignment(Pos.CENTER);
        directions.getStyleClass().add("dialog-directions");
        directions.add(top, 1, 0);
        directions.add(left, 0, 1);
        directions.add(center, 1, 1);
        directions.add(right, 2, 1);
        directions.add(bottom, 1, 2);

        VBox canvas = new VBox(14.0,
                text(ui("RXDialog.chooseAnEntryDirection"), "playground-title"), directions, result);
        canvas.setAlignment(Pos.CENTER);
        canvas.getStyleClass().add("dialog-playground");
        StackPane screen = screen(canvas, 340.0);

        setPreviewAction(top, RXDialog.TransitionOrigin.TOP, canvas, dialogOpen, result,
                closeButton, backdropClose, draggable, resizable);
        setPreviewAction(right, RXDialog.TransitionOrigin.RIGHT, canvas, dialogOpen, result,
                closeButton, backdropClose, draggable, resizable);
        setPreviewAction(bottom, RXDialog.TransitionOrigin.BOTTOM, canvas, dialogOpen, result,
                closeButton, backdropClose, draggable, resizable);
        setPreviewAction(left, RXDialog.TransitionOrigin.LEFT, canvas, dialogOpen, result,
                closeButton, backdropClose, draggable, resizable);
        setPreviewAction(center, RXDialog.TransitionOrigin.CENTER, canvas, dialogOpen, result,
                closeButton, backdropClose, draggable, resizable);

        return new VBox(12.0, controls, screen);
    }

    private static RXButton directionButton(String text, boolean primary, BooleanProperty dialogOpen) {
        RXButton button = trigger(primary ? solid(text) : plain(text), dialogOpen);
        button.setPrefWidth(88.0);
        button.setMaxWidth(Region.USE_PREF_SIZE);
        return button;
    }

    private static void setPreviewAction(RXButton button, RXDialog.TransitionOrigin origin, Node owner,
                                         BooleanProperty dialogOpen, Label result,
                                         RXCheckBox closeButton, RXCheckBox backdropClose,
                                         RXCheckBox draggable, RXCheckBox resizable) {
        button.setOnAction(event -> showPreviewDialog(origin, owner, dialogOpen, result,
                closeButton, backdropClose, draggable, resizable));
    }

    private static void showPreviewDialog(RXDialog.TransitionOrigin origin, Node owner,
                                          BooleanProperty dialogOpen, Label result,
                                          RXCheckBox closeButton, RXCheckBox backdropClose,
                                          RXCheckBox draggable, RXCheckBox resizable) {
        RXDialogContent content = new RXDialogContent(ui("RXDialog.publishTheseChanges"),
                ui("RXDialog.membersWillSeeTheNewWorkspace"));
        content.setGraphic(icon("spark-icon"));
        RXDialog<ButtonType> dialog = new RXDialog<>();
        dialog.setContent(content);
        dialog.getButtonTypes().setAll(ButtonType.CANCEL, ButtonType.OK);
        dialog.setTransitionOrigin(origin);
        dialog.setCloseButtonVisible(closeButton.isSelected());
        dialog.setCloseOnBackdropClick(backdropClose.isSelected());
        dialog.setDragEnabled(draggable.isSelected());
        dialog.setResizeEnabled(resizable.isSelected());
        dialog.setResultConverter(type -> type);
        dialog.setResultHandler(type -> result.setText(type == ButtonType.OK
                ? ui("RXDialog.changesPublished") : ui("RXDialog.noChangesPublished")));
        open(dialog, owner, dialogOpen);
    }

    private static RXCheckBox option(String text, boolean selected) {
        RXCheckBox option = new RXCheckBox(text);
        option.setSelected(selected);
        return option;
    }

    // ==================== Helpers ====================

    // The overlay pane keeps the dialogs of this content inside its screen.
    private static StackPane screen(Node content, double height) {
        return FeedbackKit.screen(720.0, height, new RXOverlayPane(content));
    }

    private static <R> void open(RXDialog<R> dialog, Node owner, BooleanProperty dialogOpen) {
        dialogOpen.set(true);
        dialog.setOnHidden(event -> dialogOpen.set(false));
        dialog.show(owner);
    }

    private static RXButton trigger(RXButton button, BooleanProperty dialogOpen) {
        button.disableProperty().bind(dialogOpen);
        return button;
    }
}
