package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXMaterialTextField;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.utils.validation.RXCheck;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

import static io.github.leewyatt.rxcontrols.samples.sampler.pages.LayoutKit.picker;

/**
 * The RXValidator page: a form whose hint card follows the focus while every
 * field with a problem carries an icon, a form with icons alone at a point
 * the user picks, a message written to a label under its field, and a
 * material field marked like any other, with its messages in a label under it.
 */
public final class RXValidatorSamples {

    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

    private RXValidatorSamples() {
    }

    /**
     * Builds the page content.
     *
     * @param life the lifecycle of the page
     * @return the content
     */
    public static SampleContent create(SampleLifecycle life) {
        return new SampleContent(
                "Checks for a form: rules on one input or several, warnings that do not hold the form up,"
                        + " answers from a server, and feedback on the fields once the user stops typing or leaves them.",
                List.of("Forms that check what the user typed before it is submitted: sign-up, settings,"
                                + " dialogs, wizards.",
                        "RXValidator holds the checks and tells whether the form passes; RXValidationFeedback"
                                + " marks the fields and writes the messages. Put the form in an RXOverlayPane for"
                                + " the hint card, the icons and the frames on JavaFX controls."),
                List.of(
                        SampleCard.large("Hint card and icons",
                                "One card follows the focus and says what the focused field needs; every field"
                                        + " with a problem carries an icon whose tooltip says the same. Leave a"
                                        + " field, or press Create to check them all and jump to the first problem.",
                                hintCard(life)),
                        SampleCard.medium("Icons only",
                                "hintCardVisible(false) leaves the icons. iconPosition picks the point of the field"
                                        + " an icon is centered on and iconOffset moves it from there: Beside is"
                                        + " CENTER_RIGHT moved 16 px out.",
                                iconsOnly(life)),
                        SampleCard.medium("Message under the field",
                                "show(check, field, label) writes the messages to a label of the application"
                                        + " instead of the card; the label takes the color of the mark.",
                                messageLabel(life)),
                        SampleCard.medium("Material field",
                                "A material field is marked like any other field: its label and lines take the"
                                        + " color of the mark. Here its messages go to a label under it.",
                                materialField(life))),
                ReactiveKit.STYLESHEET);
    }

    // ==================== Hint card ====================

    private static Node hintCard(SampleLifecycle life) {
        RXTextField name = new RXTextField();
        name.setPromptText("User name");
        RXTextField email = new RXTextField();
        email.setPromptText("Email");
        ComboBox<String> plan = new ComboBox<>(FXCollections.observableArrayList("Free", "Team", "Enterprise"));
        plan.setPromptText("Plan");
        plan.setMaxWidth(Double.MAX_VALUE);

        RXValidator validator = new RXValidator();
        RXCheck nameCheck = validator.check(name.textProperty())
                .rule(text -> !text.isBlank(), "Enter a user name")
                .rule(text -> text.strip().length() >= 3, "Use at least 3 characters");
        RXCheck emailCheck = validator.check(email.textProperty())
                .rule(text -> !text.isBlank(), "Enter an email address")
                .rule(text -> EMAIL.matcher(text.strip()).matches(), "Enter an address such as ann@example.com")
                .rule(text -> text.strip().endsWith("@example.com")
                        ? RXValidationMessage.warning("Example addresses receive no mail") : null);
        RXCheck planCheck = validator.check(plan.valueProperty())
                .rule(Objects::nonNull, "Choose a plan");
        RXValidationFeedback feedback = new RXValidationFeedback()
                .show(nameCheck, name)
                .show(emailCheck, email)
                .show(planCheck, plan);

        Label result = new Label();
        Button create = new Button("Create");
        create.setOnAction(event -> {
            if (validator.validate()) {
                result.setText("All set. (Nothing was sent.)");
            } else {
                result.setText("");
                feedback.focusFirstBlocking(validator);
            }
        });
        life.whenDisposed(() -> {
            feedback.dispose();
            validator.dispose();
        });
        return new VBox(36.0, name, email, plan, new VBox(6.0, create, result));
    }

    // ==================== Icons only ====================

    private enum Place {
        TOP_RIGHT, BESIDE, BOTTOM_LEFT
    }

    private static Node iconsOnly(SampleLifecycle life) {
        RXTextField name = new RXTextField();
        name.setPromptText("Display name");
        RXTextField site = new RXTextField();
        site.setPromptText("Website");

        RXValidator validator = new RXValidator();
        RXCheck nameCheck = validator.check(name.textProperty())
                .rule(text -> !text.isBlank(), "Enter a display name");
        RXCheck siteCheck = validator.check(site.textProperty())
                .rule(text -> text.isBlank() || text.strip().startsWith("https://"),
                        "Enter an address that starts with https://");
        RXValidationFeedback feedback = new RXValidationFeedback()
                .hintCardVisible(false)
                .show(nameCheck, name)
                .show(siteCheck, site);
        site.setText("example.com");

        Button check = new Button("Check");
        check.setOnAction(event -> validator.validate());
        life.whenDisposed(() -> {
            feedback.dispose();
            validator.dispose();
        });
        Node place = picker(value -> {
            switch (value) {
                case TOP_RIGHT -> feedback.iconPosition(Pos.TOP_RIGHT).iconOffset(0.0, 0.0);
                case BESIDE -> feedback.iconPosition(Pos.CENTER_RIGHT).iconOffset(16.0, 0.0);
                case BOTTOM_LEFT -> feedback.iconPosition(Pos.BOTTOM_LEFT).iconOffset(0.0, 0.0);
            }
        }, Place.values());
        VBox fields = new VBox(20.0, name, site);
        // Room on the right for the icons beside the fields.
        fields.setPadding(new Insets(0.0, 28.0, 0.0, 0.0));
        return new VBox(16.0, place, fields, check);
    }

    // ==================== Message under the field ====================

    private static Node messageLabel(SampleLifecycle life) {
        TextField code = new TextField();
        code.setPromptText("Invitation code");
        Label message = new Label();
        message.setWrapText(true);

        RXValidator validator = new RXValidator();
        RXCheck codeCheck = validator.check(code.textProperty())
                .rule(text -> !text.isBlank(), "Enter the code from your invitation")
                .rule(text -> text.strip().matches("[A-Z]{4}-[0-9]{4}"), "Codes look like ABCD-1234");
        RXValidationFeedback feedback = new RXValidationFeedback().show(codeCheck, code, message);

        Button check = new Button("Check");
        check.setOnAction(event -> validator.validate());
        life.whenDisposed(() -> {
            feedback.dispose();
            validator.dispose();
        });
        return new VBox(6.0, code, message, check);
    }

    // ==================== Material field ====================

    private static Node materialField(SampleLifecycle life) {
        RXMaterialTextField city = new RXMaterialTextField();
        city.setLabelText("City");
        Label message = new Label();

        RXValidator validator = new RXValidator();
        RXCheck cityCheck = validator.check(city.textProperty())
                .rule(text -> !text.isBlank(), "Enter a city")
                .rule(text -> text.strip().length() >= 2, "Use at least 2 letters");
        RXValidationFeedback feedback = new RXValidationFeedback().show(cityCheck, city, message);

        Button check = new Button("Check");
        check.setOnAction(event -> validator.validate());
        life.whenDisposed(() -> {
            feedback.dispose();
            validator.dispose();
        });
        return new VBox(12.0, new VBox(4.0, city, message), check);
    }
}
