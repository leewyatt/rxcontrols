package io.github.leewyatt.rxcontrols.samples.test;

import io.github.leewyatt.rxcontrols.RXDialog;
import io.github.leewyatt.rxcontrols.RXMaterialTextField;
import io.github.leewyatt.rxcontrols.RXNavigationMenu;
import io.github.leewyatt.rxcontrols.RXNavigationMenuItem;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXPasswordField;
import io.github.leewyatt.rxcontrols.RXPlacement;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.event.RXDialogEvent;
import io.github.leewyatt.rxcontrols.samples.support.ShowcaseThemes;
import io.github.leewyatt.rxcontrols.samples.support.ShowcaseThemes.ThemeChoice;
import io.github.leewyatt.rxcontrols.utils.validation.RXCheck;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.collections.FXCollections;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.time.LocalDate;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * A manual check of the validation hint card and the field icons: a long form
 * in a scroll pane under a navigation menu, with a user name that a server
 * checks, a material field, a combo box and a date picker, and a second form
 * in a dialog. The toolbar switches the theme, places the card above, below
 * or beside the field, turns the page right to left, turns the card and the icons on and off, and
 * moves the icons to another point of their fields.
 */
public class ValidationHintVerification extends Application {

    private static final Set<String> TAKEN = Set.of("admin", "bob", "root");

    private final RXValidator validator = new RXValidator();
    private final RXValidationFeedback feedback = new RXValidationFeedback();

    @Override
    public void start(Stage stage) {
        RXTextField username = new RXTextField();
        RXPasswordField password = new RXPasswordField();
        RXPasswordField confirm = new RXPasswordField();
        RXMaterialTextField city = new RXMaterialTextField();
        city.setLabelText("City");
        ComboBox<String> country = new ComboBox<>(FXCollections.observableArrayList("China", "France", "Japan"));
        country.setPromptText("Country");
        country.setMaxWidth(Double.MAX_VALUE);
        DatePicker start = new DatePicker();
        start.setMaxWidth(Double.MAX_VALUE);
        CheckBox terms = new CheckBox("I accept the terms");

        RXValueCheck<String> usernameCheck = validator.check(username.textProperty())
                .rule(text -> !text.isBlank(), "Enter a user name")
                .rule(text -> text.length() >= 3, "Use at least 3 characters")
                .asyncRule(ValidationHintVerification::isFree,
                        free -> free ? null : RXValidationMessage.error("This name is taken"));
        RXValueCheck<String> passwordCheck = validator.check(password.textProperty())
                .reportAll()
                .rule(text -> text.length() >= 8, "Use at least 8 characters")
                .rule(text -> text.chars().anyMatch(Character::isDigit), "Add a digit")
                .rule(text -> text.chars().anyMatch(Character::isUpperCase), "Add an uppercase letter")
                .rule(text -> text.chars().anyMatch(c -> !Character.isLetterOrDigit(c))
                        ? null : RXValidationMessage.warning("A symbol makes it stronger"));
        RXCheck confirmCheck = validator.check(password.textProperty(), confirm.textProperty())
                .rule(() -> confirm.getText().equals(password.getText())
                        ? null : RXValidationMessage.error("The passwords do not match"));
        RXValueCheck<String> cityCheck = validator.check(city.textProperty())
                .rule(text -> !text.isBlank(), "Enter a city")
                .rule(text -> text.length() >= 2, "Use at least 2 letters");
        RXValueCheck<String> countryCheck = validator.check(country.valueProperty())
                .rule(Objects::nonNull, "Choose a country");
        RXValueCheck<LocalDate> startCheck = validator.check(start.valueProperty())
                .rule(Objects::nonNull, "Pick a start date");
        RXValueCheck<Boolean> termsCheck = validator.check(terms.selectedProperty())
                .rule(Boolean::booleanValue, "Accept the terms");
        feedback.pendingText("Checking the name...")
                .show(usernameCheck, username)
                .show(passwordCheck, password)
                .show(confirmCheck, confirm)
                .show(cityCheck, city)
                .show(countryCheck, country)
                .show(startCheck, start)
                .show(termsCheck, terms);

        VBox form = new VBox(16.0,
                new Label("User name (taken: admin, bob, root)"), username,
                new Label("Password"), password,
                new Label("Confirm password"), confirm,
                city,
                new Label("Country"), country,
                new Label("Start date"), start,
                terms);
        form.setStyle("-fx-padding: 16;");
        ScrollPane scroll = new ScrollPane(form);
        scroll.setFitToWidth(true);

        Button create = new Button("Create account");
        create.setOnAction(event -> validator.validate(outcome -> feedback.focusFirstBlocking(validator)));
        Button dialogButton = new Button("Form in a dialog");
        dialogButton.setOnAction(event -> showDialog(dialogButton));
        HBox footer = new HBox(8.0, create, dialogButton);
        footer.setStyle("-fx-padding: 8 16;");

        ComboBox<ThemeChoice> theme = new ComboBox<>();
        ShowcaseThemes.bindPicker(theme);
        ComboBox<RXPlacement> placement = new ComboBox<>(FXCollections.observableArrayList(RXPlacement.values()));
        placement.setValue(RXPlacement.BOTTOM_START);
        placement.valueProperty().addListener((obs, old, value) -> feedback.hintCardPlacement(value));
        CheckBox rtl = new CheckBox("Right to left");
        HBox toolbar = new HBox(12.0, theme, new Label("Card at"), placement, rtl);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        toolbar.setStyle("-fx-padding: 8 16 4 16;");

        CheckBox card = new CheckBox("Hint card");
        card.setSelected(true);
        card.selectedProperty().addListener((obs, old, on) -> feedback.hintCardVisible(on));
        CheckBox icons = new CheckBox("Icons");
        icons.setSelected(true);
        icons.selectedProperty().addListener((obs, old, on) -> feedback.iconVisible(on));
        ComboBox<Pos> iconPosition = new ComboBox<>(FXCollections.observableArrayList(Pos.values()));
        iconPosition.setValue(Pos.TOP_RIGHT);
        iconPosition.valueProperty().addListener((obs, old, value) -> feedback.iconPosition(value));
        HBox iconBar = new HBox(12.0, card, icons, new Label("Icon at"), iconPosition);
        iconBar.setAlignment(Pos.CENTER_LEFT);
        iconBar.setStyle("-fx-padding: 4 16 8 16;");

        RXNavigationMenu menu = new RXNavigationMenu(
                new RXNavigationMenuItem("Products", panel("Point here while a card is shown: the panel covers it.")),
                new RXNavigationMenuItem("Help", panel("A second panel.")));

        VBox top = new VBox(menu, toolbar, iconBar);
        BorderPane page = new BorderPane(scroll, top, null, footer, null);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        RXOverlayPane root = new RXOverlayPane(page);
        rtl.selectedProperty().addListener((obs, old, on) -> root.setNodeOrientation(
                on ? NodeOrientation.RIGHT_TO_LEFT : NodeOrientation.LEFT_TO_RIGHT));

        Scene scene = new Scene(root, 520.0, 680.0);
        ShowcaseThemes.register(scene);
        stage.setScene(scene);
        stage.setTitle("Validation hint card and icon verification");
        stage.show();
    }

    @Override
    public void stop() {
        feedback.dispose();
        validator.dispose();
    }

    private static VBox panel(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        VBox panel = new VBox(label);
        panel.setPrefSize(320.0, 120.0);
        panel.setStyle("-fx-padding: 16;");
        return panel;
    }

    private static void showDialog(Button owner) {
        RXTextField title = new RXTextField();
        RXTextField email = new RXTextField();
        RXValidator dialogValidator = new RXValidator();
        RXValueCheck<String> titleCheck = dialogValidator.check(title.textProperty())
                .rule(text -> !text.isBlank(), "Enter a title");
        RXValueCheck<String> emailCheck = dialogValidator.check(email.textProperty())
                .rule(text -> text.contains("@"), "Enter an email address");
        RXValidationFeedback dialogFeedback = new RXValidationFeedback()
                .show(titleCheck, title)
                .show(emailCheck, email);

        RXDialog<ButtonType> dialog = new RXDialog<>();
        dialog.getButtonTypes().setAll(ButtonType.CANCEL, ButtonType.OK);
        VBox content = new VBox(8.0, new Label("Title"), title, new Label("Email"), email);
        content.setStyle("-fx-padding: 16;");
        dialog.setContent(content);
        dialog.setOnCloseRequest(event -> {
            if (event.getButtonType() == ButtonType.OK && !dialogValidator.validate()) {
                event.consume();
                dialogFeedback.focusFirstBlocking(dialogValidator);
            }
        });
        dialog.addEventHandler(RXDialogEvent.HIDDEN, event -> {
            dialogFeedback.dispose();
            dialogValidator.dispose();
        });
        dialog.show(owner);
    }

    private static CompletableFuture<Boolean> isFree(String name) {
        return CompletableFuture.supplyAsync(() -> !TAKEN.contains(name.toLowerCase(Locale.ROOT)),
                CompletableFuture.delayedExecutor(1200, TimeUnit.MILLISECONDS));
    }

    /**
     * Starts the verification window.
     *
     * @param args ignored
     */
    public static void main(String[] args) {
        launch(args);
    }
}
