package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.utils.validation.RXCheck;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * Groups project settings by tab. Each tab has a validator, and the dialog validator
 * includes both through {@code include}.
 *
 * <p>Save checks the whole dialog. If a field on another tab blocks saving, the form
 * selects that tab before focusing the field. One feedback instance provides hint cards
 * and icons for both tabs. Icons on the hidden tab disappear with their fields.</p>
 *
 * <p>This grouping also works for wizards. Next can validate the current step using its
 * own validator, while Finish can validate every step through the parent validator.</p>
 */
public class GroupsSettingsTabsDemo extends Application {

    // Keep all three validators so each can be disposed of when the window closes.
    // Disposing the dialog validator leaves the two included validators active.
    private RXValidator general;
    private RXValidator repository;
    private RXValidator settings;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage stage) {
        RXTextField name = new RXTextField("Atlas");
        TextArea description = new TextArea();
        description.setPrefRowCount(3);
        description.setWrapText(true);
        RXTextField url = new RXTextField();
        url.setPromptText("https://");
        RXTextField branch = new RXTextField("main");

        // The General validator covers only the fields on its tab.
        general = new RXValidator();
        RXValueCheck<String> nameCheck = general.check(name.textProperty())
                .errorIf(String::isBlank, "Enter a project name");
        RXValueCheck<String> descriptionCheck = general.check(description.textProperty())
                .errorIf(text -> text.length() > 120, "Keep the description under 120 characters");

        // The Repository validator covers the second tab.
        repository = new RXValidator();
        RXValueCheck<String> urlCheck = repository.check(url.textProperty())
                .errorIf(String::isBlank, "Enter the address of the repository")
                .errorIf(text -> !text.strip().startsWith("https://"), "Use an address that starts with https://");
        RXValueCheck<String> branchCheck = repository.check(branch.textProperty())
                .errorIf(String::isBlank, "Enter the branch to build");

        // include adds each child validator's checks to the state of settings. settings.validate()
        // checks both tabs. getChecks() and firstBlockingCheck() follow registration order,
        // starting with General. The children can still be used independently: general.validate()
        // checks just the General tab.
        settings = new RXValidator().include(general).include(repository);

        // Feedback associates each check with a field, regardless of which validator owns it.
        // One feedback instance can therefore display messages for both tabs.
        feedback = new RXValidationFeedback()
                .show(nameCheck, name)
                .show(descriptionCheck, description)
                .show(urlCheck, url)
                .show(branchCheck, branch);

        VBox generalPage = new VBox(14.0,
                new VBox(4.0, new Label("Name"), name),
                new VBox(4.0, new Label("Description"), description));
        generalPage.setPadding(new Insets(16.0));
        VBox repositoryPage = new VBox(14.0,
                new VBox(4.0, new Label("Repository address"), url),
                new VBox(4.0, new Label("Branch"), branch));
        repositoryPage.setPadding(new Insets(16.0));

        Tab generalTab = new Tab("General", generalPage);
        Tab repositoryTab = new Tab("Repository", repositoryPage);
        TabPane tabs = new TabPane(generalTab, repositoryTab);
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        Label result = new Label();
        Button save = new Button("Save");
        save.setDefaultButton(true);
        save.setOnAction(event -> {
            // Reveal and validate all checks across both tabs.
            if (settings.validate()) {
                result.setText("Settings saved (nothing was sent)");
                return;
            }
            result.setText("");
            // firstBlockingCheck() finds the first check in registration order with an error or a
            // failed evaluation. Its owner identifies the tab. Select that tab before requesting
            // focus because a field on a hidden tab cannot receive focus.
            RXCheck first = settings.firstBlockingCheck();
            tabs.getSelectionModel().select(general.getChecks().contains(first) ? generalTab : repositoryTab);
            // Focus the first field with an error so its hint card appears below it.
            feedback.focusFirstBlocking(settings);
        });

        Label hint = new Label("Stay on General and press Save: the Repository tab opens, because its address "
                + "is missing. Then clear the name and press Save on the Repository tab.");
        hint.setWrapText(true);

        VBox page = new VBox(12.0, hint, tabs, save, result);
        page.setPadding(new Insets(24.0));

        stage.setScene(new Scene(new RXOverlayPane(page), 420.0, 420.0));
        stage.setTitle("Validation - Groups on tabs");
        stage.show();
    }

    @Override
    public void stop() {
        // Dispose of the feedback and all three validators. A validator disposes of its direct
        // checks. Included validators may be in use elsewhere and continue working. Dispose of
        // settings first to detach it from both children, then dispose of general and repository,
        // which own the field checks.
        feedback.dispose();
        settings.dispose();
        general.dispose();
        repository.dispose();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
