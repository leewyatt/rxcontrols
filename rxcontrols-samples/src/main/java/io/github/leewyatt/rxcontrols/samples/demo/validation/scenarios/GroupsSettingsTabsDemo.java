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
 * Groups inside a group: project settings on two tabs, each tab with its own
 * validator, both included in one validator for the whole dialog. Save
 * validates everything; when a field on the other tab holds it up, that tab
 * is selected before the field takes the focus. The default feedback (hint
 * card and icons) serves both tabs; the icons of the hidden tab are hidden
 * with it.
 */
public class GroupsSettingsTabsDemo extends Application {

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

        RXValidator general = new RXValidator();
        RXValueCheck<String> nameCheck = general.check(name.textProperty())
                .rule(text -> !text.isBlank(), "Enter a project name");
        RXValueCheck<String> descriptionCheck = general.check(description.textProperty())
                .rule(text -> text.length() <= 120, "Keep the description under 120 characters");

        RXValidator repository = new RXValidator();
        RXValueCheck<String> urlCheck = repository.check(url.textProperty())
                .rule(text -> !text.isBlank(), "Enter the address of the repository")
                .rule(text -> text.strip().startsWith("https://"), "Use an address that starts with https://");
        RXValueCheck<String> branchCheck = repository.check(branch.textProperty())
                .rule(text -> !text.isBlank(), "Enter the branch to build");

        settings = new RXValidator().include(general).include(repository);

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
            if (settings.validate()) {
                result.setText("Settings saved (nothing was sent)");
                return;
            }
            result.setText("");
            RXCheck first = settings.firstBlockingCheck();
            tabs.getSelectionModel().select(general.getChecks().contains(first) ? generalTab : repositoryTab);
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
        feedback.dispose();
        settings.dispose();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
