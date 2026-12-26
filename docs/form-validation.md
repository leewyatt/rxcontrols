# Form validation

[← Back to README](../README.md#guides) · English | [中文](zh/form-validation.md)

Package `io.github.leewyatt.rxcontrols.utils.validation`. Checks for the inputs of a form, and the feedback that shows their results on its fields:

- `RXValidator` — a group of checks passed as a whole (a form, or one step of a wizard); `validate()` for synchronous forms, `validate(onDone)` when an answer has to come from a server.
- `RXCheck` — one check of one or more inputs: its rules, status, messages, and whether the messages are revealed. Rules are added with `errorIf` / `warnIf` (a condition and a fixed text), `rule` (returns one message, for a code or a text that depends on the input), or `reportingRule` (reports any number of messages, such as one for each file of a list).
- `RXValueCheck` — a check of one value, whose rules receive the value.
- `RXRule` — a synchronous rule for one value.
- `RXAsyncRule` — a rule whose answer comes later, such as a lookup on a server.
- `RXValidationMessage` — an error or a warning, with an optional code.
- `RXValidationStatus` — the state of a check, or the summary of a group.
- `RXValidationOutcome` — how one `validate(onDone)` attempt ended.
- `RXValidationFeedback` — marks fields with the `:rx-invalid`, `:rx-warning`, `:rx-validating`, and `:rx-valid` pseudo-classes. It displays messages in a hint card and field icon tooltips, in a label, or through a custom renderer.

```java
RXValidator validator = new RXValidator();
RXValueCheck<String> email = validator.check(emailField.textProperty())
        .errorIf(String::isBlank, "Enter an email address");
RXValidationFeedback feedback = new RXValidationFeedback().show(email, emailField);

submit.setOnAction(event -> {
    if (!validator.validate()) {
        feedback.focusFirstBlocking(validator);
    }
});
```

The card follows keyboard focus by default (`FOCUS`). Use `feedback.hintCardTrigger(RXValidationFeedback.HintCardTrigger.HOVER)` to show it only while hovering over a field. With `FOCUS_OR_HOVER`, you can preview a second field’s messages without moving focus. Move away or press a key in the focused field to return to its messages.

The hover delay defaults to 300 ms. Use `hintCardShowDelay(Duration.ZERO)` to show the card immediately. Hovering only shows messages already revealed. `revealDelay(...)` controls when a pause in typing reveals checks.

Place the form inside an `RXOverlayPane` to display hint cards and field icons. Inside a dialog, the hints stay with the dialog that owns the field. Standard JavaFX fields and message labels pick up the validation styles from an RXControls ancestor such as `RXOverlayPane` or `RXFlowPane`.

For a wizard, give each `RXStep` of an `RXStepper` its own group with `RXStep.Validation.of(validator, feedback)`: going forward waits for the group, and a step that does not pass holds the stepper there with the focus on its first problem.
