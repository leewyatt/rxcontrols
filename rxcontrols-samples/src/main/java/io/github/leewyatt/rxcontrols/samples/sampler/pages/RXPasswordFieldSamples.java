package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXPasswordField;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * The RXPasswordField page: a reveal toggle, a custom echo character, a strength hint
 * and a match check between two fields.
 */
public final class RXPasswordFieldSamples {

    private static final double FIELD_WIDTH = 250.0;

    private RXPasswordFieldSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXPasswordField.description"),
                List.of(example("RXPasswordField.usage1"),
                        example("RXPasswordField.usage2")),
                List.of(
                        SampleCard.medium(example("RXPasswordField.revealToggle.title"),
                                example("RXPasswordField.revealToggle.hint"),
                                revealFields()),
                        SampleCard.medium(example("RXPasswordField.echoCharacter.title"),
                                example("RXPasswordField.echoCharacter.hint"),
                                echoFields()),
                        SampleCard.medium(example("RXPasswordField.strengthHint.title"),
                                example("RXPasswordField.strengthHint.hint"),
                                strengthFields()),
                        SampleCard.medium(example("RXPasswordField.matchCheck.title"),
                                example("RXPasswordField.matchCheck.hint"),
                                matchFields())),
                SampleContent.class.getResource("rx-password-field-samples.css").toExternalForm());
    }

    private static Node revealFields() {
        RXPasswordField revealed = revealField("correct-horse");
        revealed.setRevealPassword(true);
        RXPasswordField masked = revealField(null);
        // One password shown both ways: typing in either field updates the other.
        masked.textProperty().bindBidirectional(revealed.textProperty());
        return new VBox(12.0, revealed, masked);
    }

    private static RXPasswordField revealField(String text) {
        RXPasswordField field = field(text);
        field.setLeading(FieldSlots.leadingAddon(field, FieldSlots.glyph("lock-glyph")));
        StackPane eye = FieldSlots.iconButton("eye-glyph");
        eye.setOnMouseClicked(event -> field.setRevealPassword(!field.isRevealPassword()));
        field.setTrailing(eye);
        return field;
    }

    private static Node echoFields() {
        RXPasswordField stars = field("secret");
        stars.setEchoChar('\u2605');
        RXPasswordField diamonds = field("2580000");
        diamonds.getStyleClass().add("pin");
        return new VBox(12.0, stars, diamonds);
    }

    private static Node strengthFields() {
        return new VBox(12.0, strengthField("Spring2026"), strengthField("Spring-Rain-2026"));
    }

    private static Node strengthField(String text) {
        RXPasswordField field = field(text);
        field.setPromptText(ui("common.newPassword"));
        Label strength = new Label();
        strength.getStyleClass().add("strength");
        field.textProperty().addListener((obs, old, value) -> updateStrength(strength, value));
        updateStrength(strength, field.getText());
        strength.visibleProperty().bind(field.textProperty().isNotEmpty());
        field.setTrailing(strength);
        return field;
    }

    private static void updateStrength(Label strength, String value) {
        String rating = rate(value);
        strength.getStyleClass().removeAll("weak", "fair", "strong");
        strength.getStyleClass().add(rating);
        strength.setText(ui("common." + rating));
    }

    private static String rate(String text) {
        if (text == null) {
            return "weak";
        }
        int kinds = 0;
        kinds += text.chars().anyMatch(Character::isLowerCase) ? 1 : 0;
        kinds += text.chars().anyMatch(Character::isUpperCase) ? 1 : 0;
        kinds += text.chars().anyMatch(Character::isDigit) ? 1 : 0;
        kinds += text.chars().anyMatch(ch -> !Character.isLetterOrDigit(ch)) ? 1 : 0;
        if (text.length() >= 12 && kinds >= 3) {
            return "strong";
        }
        return text.length() >= 8 && kinds >= 2 ? "fair" : "weak";
    }

    private static Node matchFields() {
        RXPasswordField password = field("blue-lagoon-7");
        password.setPromptText(ui("common.password"));
        RXPasswordField confirm = field("blue-lagoon-7");
        confirm.setPromptText(ui("common.confirmPassword"));
        Region check = FieldSlots.glyph("check-glyph");
        check.visibleProperty().bind(confirm.textProperty().isNotEmpty()
                .and(confirm.textProperty().isEqualTo(password.textProperty())));
        confirm.setTrailing(check);
        return new VBox(12.0, password, confirm);
    }

    private static RXPasswordField field(String text) {
        RXPasswordField field = new RXPasswordField(text);
        field.setPrefWidth(FIELD_WIDTH);
        field.setMaxWidth(Region.USE_PREF_SIZE);
        return field;
    }
}
