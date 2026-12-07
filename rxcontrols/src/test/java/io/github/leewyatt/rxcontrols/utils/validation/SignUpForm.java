package io.github.leewyatt.rxcontrols.utils.validation;

import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

/**
 * The data and the rules of a sign-up form, shared by the validation tests.
 * Text fields hold exactly what was typed; nothing is trimmed. Lengths count
 * code points, so an emoji outside the BMP is one character.
 */
final class SignUpForm {

    static final String USERNAME_REQUIRED = "Enter a user name";
    static final String USERNAME_LENGTH = "Use exactly 3 characters";
    static final String USERNAME_FORMAT = "Use letters, digits and underscores only";
    static final String USERNAME_TAKEN = "This user name is taken";
    static final String USERNAME_UNCHECKED = "The user name could not be checked. Try again.";
    static final String PASSWORD_REQUIRED = "Enter a password";
    static final String PASSWORD_LENGTH = "Use at least 8 characters";
    static final String PASSWORD_LETTER = "Add a letter";
    static final String PASSWORD_DIGIT = "Add a digit";
    static final String PASSWORD_SYMBOL = "Add a symbol";
    static final String CONFIRM_MISMATCH = "The passwords do not match";
    static final String AGE_REQUIRED = "Enter your age";
    static final String AGE_NOT_A_NUMBER = "Enter a whole number";
    static final String GUARDIAN_REQUIRED = "Enter a guardian";

    final StringProperty username = new SimpleStringProperty(this, "username", "");
    final StringProperty password = new SimpleStringProperty(this, "password", "");
    final StringProperty confirm = new SimpleStringProperty(this, "confirm", "");
    final StringProperty ageText = new SimpleStringProperty(this, "ageText", "");
    final StringProperty guardian = new SimpleStringProperty(this, "guardian", "");

    /** Whether the age is a number below 18; an age that is not a number needs no guardian. */
    final BooleanBinding guardianRequired = Bindings.createBooleanBinding(() -> {
        Integer age = parseInteger(ageText.get());
        return age != null && age < 18;
    }, ageText);

    RXValueCheck<String> usernameCheck;
    RXValueCheck<String> passwordCheck;
    RXCheck confirmCheck;
    RXValueCheck<String> ageCheck;

    /**
     * Adds the account checks to a group.
     *
     * @param validator the group
     * @return this form
     */
    SignUpForm install(RXValidator validator) {
        usernameCheck = validator.check(username)
                .rule(name -> !name.isBlank(), USERNAME_REQUIRED)
                .rule(name -> length(name) == 3, USERNAME_LENGTH)
                .rule(SignUpForm::isWord, USERNAME_FORMAT);
        // After "required", every missing requirement is reported at once.
        passwordCheck = validator.check(password)
                .reportAll()
                .rule(text -> !text.isEmpty(), PASSWORD_REQUIRED)
                .rule(text -> text.isEmpty() || length(text) >= 8, PASSWORD_LENGTH)
                .rule(text -> text.isEmpty() || text.codePoints().anyMatch(Character::isLetter), PASSWORD_LETTER)
                .rule(text -> text.isEmpty() || text.codePoints().anyMatch(Character::isDigit), PASSWORD_DIGIT)
                .rule(text -> text.isEmpty() || text.codePoints()
                        .anyMatch(c -> !Character.isLetterOrDigit(c) && !Character.isWhitespace(c)), PASSWORD_SYMBOL);
        confirmCheck = validator.check(password, confirm)
                .rule(() -> confirm.get().equals(password.get())
                        ? null : RXValidationMessage.error(CONFIRM_MISMATCH));
        ageCheck = validator.check(ageText)
                .rule(text -> !text.isBlank(), AGE_REQUIRED)
                .rule(text -> parseInteger(text) != null, AGE_NOT_A_NUMBER);
        return this;
    }

    /**
     * Adds the account checks to a group, with a lookup that the user name
     * is free.
     *
     * @param validator the group
     * @param service   the lookup
     * @return this form
     */
    SignUpForm install(RXValidator validator, FakeUsernameService service) {
        install(validator);
        usernameCheck
                .asyncRule(service::isAvailable, free -> free ? null : RXValidationMessage.error(USERNAME_TAKEN))
                .describeFailure(error -> RXValidationMessage.error(USERNAME_UNCHECKED));
        return this;
    }

    /** Fills every field but the user name with valid values. */
    void fillAllButUsername() {
        password.set("Passw0rd!");
        confirm.set("Passw0rd!");
        ageText.set("30");
    }

    static int length(String text) {
        return text.codePointCount(0, text.length());
    }

    static boolean isWord(String text) {
        return text.codePoints().allMatch(c -> Character.isLetterOrDigit(c) || c == '_');
    }

    static Integer parseInteger(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(text.strip());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
