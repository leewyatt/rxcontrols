package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXItemsJustify;
import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXKanbanCardCell;
import io.github.leewyatt.rxcontrols.RXKanbanColumn;
import io.github.leewyatt.rxcontrols.RXKanbanView;
import io.github.leewyatt.rxcontrols.RXMenuButton;
import io.github.leewyatt.rxcontrols.RXMenuItem;
import javafx.beans.binding.Bindings;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Callback;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.avatar;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.colorOf;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.initials;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.paint;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.text;

/**
 * The RXKanbanView page: one sprint board whose cards move within and between columns
 * and whose columns move by their headers, each with a button that adds a task; a
 * toolbar reports every move, and its Options menu switches the dragging, the columns
 * shown, the add buttons and the animation.
 */
public final class RXKanbanViewSamples {

    private static final double BOARD_HEIGHT = 560.0;

    private static final String[] NEW_OWNERS = {"Lee Wyatt", "Mia Chen", "Sam Ortega", "Ada Brooks"};

    private record Task(String title, String tag, String owner, int points) {
    }

    private RXKanbanViewSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXKanbanView.description"),
                List.of(example("RXKanbanView.usage1"),
                        example("RXKanbanView.usage2")),
                List.of(
                        SampleCard.canvas(example("RXKanbanView.sprintBoard.title"),
                                example("RXKanbanView.sprintBoard.hint"),
                                sprint())),
                DataViewKit.STYLESHEET);
    }

    // ==================== Sprint board ====================

    private static Node sprint() {
        String[] newTags = {ui("common.feature"), ui("common.bug"), ui("common.design"), ui("common.docs")};
        RXKanbanView<Task> board = new RXKanbanView<>();
        board.setColumns(FXCollections.observableArrayList(
                column(ui("common.toDo"),
                        new Task(ui("RXKanbanView.writeReleaseNotes"), ui("common.docs"), "Lee Wyatt", 2),
                        new Task(ui("RXKanbanView.emptyStateForSearch"), ui("common.design"), "Hana Sato", 3),
                        new Task(ui("RXKanbanView.retryFailedUploads"), ui("common.bug"), "Ravi Patel", 5),
                        new Task(ui("RXKanbanView.exportToCsv"), ui("common.feature"), "Mia Chen", 3),
                        new Task(ui("RXKanbanView.keyboardShortcutsPage"), ui("common.docs"), "Sam Ortega", 2),
                        new Task(ui("RXKanbanView.bulkEditTags"), ui("common.feature"), "Ada Brooks", 5),
                        new Task(ui("RXKanbanView.slowSearchOnLargeBoards"), ui("common.bug"), "Omar Haddad", 3)),
                column(ui("common.inProgress"),
                        new Task(ui("RXKanbanView.darkThemeColors"), ui("common.design"), "Ada Brooks", 5),
                        new Task(ui("RXKanbanView.loginRateLimit"), ui("common.security"), "Omar Haddad", 3),
                        new Task(ui("RXKanbanView.dragCardsBetweenBoards"), ui("common.feature"), "Lee Wyatt", 8),
                        new Task(ui("RXKanbanView.avatarUploadCrops"), ui("common.bug"), "Hana Sato", 2)),
                column(ui("common.review"),
                        new Task(ui("RXKanbanView.cacheUserAvatars"), ui("common.feature"), "Sam Ortega", 2),
                        new Task(ui("RXKanbanView.onboardingCopy"), ui("common.docs"), "Mia Chen", 1),
                        new Task(ui("RXKanbanView.sessionTimeoutDialog"), ui("common.design"), "Ravi Patel", 3)),
                column(ui("common.done"),
                        new Task(ui("RXKanbanView.fixDateParsing"), ui("common.bug"), "Lee Wyatt", 1),
                        new Task(ui("RXKanbanView.onboardingTour"), ui("common.feature"), "Mia Chen", 8),
                        new Task(ui("RXKanbanView.twoFactorSignIn"), ui("common.security"), "Omar Haddad", 5),
                        new Task(ui("RXKanbanView.fasterBoardLoading"), ui("common.feature"), "Ada Brooks", 3),
                        new Task(ui("RXKanbanView.typoInSettings"), ui("common.bug"), "Sam Ortega", 1))));
        board.setPrefColumnWidth(190.0);
        board.setColumnsJustify(RXItemsJustify.STRETCH);
        board.setPrefCardHeight(116.0);
        board.setCardCellFactory(view -> new TaskCell());
        board.setColumnReorderEnabled(true);
        // Review starts hidden, so the other three columns show whole in the card.
        board.getColumns().get(2).setVisible(false);
        int[] added = {0};
        Callback<RXKanbanColumn<Task>, Node> addButtons = column -> {
            RXButton add = new RXButton(ui("RXKanbanView.addTask"));
            add.getStyleClass().add("add-button");
            add.setGraphic(icon("plus-icon"));
            add.setMaxWidth(Double.MAX_VALUE);
            add.setOnAction(event -> {
                int n = added[0]++;
                column.getCards().add(new Task(ui("RXKanbanView.newTask").formatted(n + 1), newTags[n % newTags.length],
                        NEW_OWNERS[n % NEW_OWNERS.length], 1 + n % 5));
            });
            return add;
        };
        board.setPrefHeight(BOARD_HEIGHT);
        board.setMinHeight(BOARD_HEIGHT);

        Label log = text(ui("RXKanbanView.dragACardToAnotherColumn"), "hint");
        board.setOnCardMoved(event -> log.setText(event.isReorder()
                ? ui("RXKanbanView.reordered").formatted(event.getCard().title(), event.getToColumn().getTitle())
                : ui("RXKanbanView.moved").formatted(event.getCard().title(),
                        event.getFromColumn().getTitle(), event.getToColumn().getTitle())));
        board.setOnColumnMoved(event ->
                log.setText(ui("RXKanbanView.movedColumn").formatted(event.getColumn().getTitle())));
        RXMenuButton options = options(board, addButtons);
        options.setMinWidth(Region.USE_PREF_SIZE);
        HBox toolbar = new HBox(8.0, log, spacer(), options);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        VBox.setVgrow(board, Priority.ALWAYS);
        return new VBox(12.0, toolbar, board);
    }

    private static RXMenuButton options(RXKanbanView<Task> board, Callback<RXKanbanColumn<Task>, Node> addButtons) {
        RXMenuButton options = new RXMenuButton(ui("common.options"));
        options.getItems().addAll(RXMenuItem.header(ui("RXKanbanView.dragging")),
                RXMenuItem.checkbox(ui("RXKanbanView.dragCards"), board.cardDragEnabledProperty()),
                RXMenuItem.checkbox(ui("RXKanbanView.dragColumnsByTheHeader"), board.columnReorderEnabledProperty()),
                RXMenuItem.separator(), RXMenuItem.header(ui("common.columnHeading")));
        for (RXKanbanColumn<Task> column : board.getColumns()) {
            options.getItems().add(RXMenuItem.checkbox(column.getTitle(), column.visibleProperty()));
        }
        BooleanProperty adding = new SimpleBooleanProperty(true);
        board.columnFooterFactoryProperty().bind(Bindings.createObjectBinding(
                () -> adding.get() ? addButtons : null, adding));
        options.getItems().addAll(RXMenuItem.separator(),
                RXMenuItem.checkbox(ui("RXKanbanView.addTaskButtons"), adding),
                RXMenuItem.checkbox(ui("RXKanbanView.animateMoves"), board.animatedProperty()));
        return options;
    }

    private static final class TaskCell extends RXKanbanCardCell<Task> {

        private final Label tag = text("", "tag");
        private final Label title = text("", "name");
        private final Label owner = avatar(24.0);
        private final Label points = text("", "note");
        private final VBox card;

        private TaskCell() {
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            title.setWrapText(true);
            owner.getStyleClass().add("small");
            HBox footer = new HBox(6.0, owner, spacer(), icon("points-icon"), points);
            footer.setAlignment(Pos.CENTER_LEFT);
            Region gap = new Region();
            VBox.setVgrow(gap, Priority.ALWAYS);
            card = new VBox(6.0, tag, title, gap, footer);
        }

        @Override
        protected void updateItem(Task task, boolean empty) {
            super.updateItem(task, empty);
            if (empty || task == null) {
                setText(null);
                setGraphic(null);
            } else {
                tag.setText(task.tag());
                paint(tag, colorOf(task.tag()));
                title.setText(task.title());
                owner.setText(initials(task.owner()));
                paint(owner, colorOf(task.owner()));
                points.setText(ui("RXKanbanView.pt").formatted(task.points()));
                setGraphic(card);
            }
        }
    }

    // ==================== Helpers ====================

    @SafeVarargs
    private static <T> RXKanbanColumn<T> column(String title, T... cards) {
        RXKanbanColumn<T> column = new RXKanbanColumn<>(title);
        column.getCards().addAll(cards);
        return column;
    }
}
