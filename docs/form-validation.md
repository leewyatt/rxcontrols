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
- `RXValidationFeedback` — marks fields with the `:rx-invalid`, `:rx-warning`, `:rx-validating`, and `:rx-valid` pseudo-classes. It displays messages in a hint card and field icon tooltips, under the input in an `RXFormItem`, in a label, or through a custom renderer.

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

## Messages under the inputs

In an [`RXFormPane`](layouts.md#forms), name the item as the third argument. The messages appear under its input, below the help text, and there is no hint card for that field. This works without an `RXOverlayPane`:

```java
feedback.show(email, emailField, emailItem);
```

Several inputs can share an item, such as two dates under one label. The item shows the messages of both, and the same message only once.

A message of one line fits into the gap between two rows, so nothing moves. Longer messages push the rows below them down.

Without an `RXValidator`, add messages to the item yourself:

```java
emailItem.getMessages().setAll(RXValidationMessage.error("This address is already registered"));
```

## Fields that do not always count

A hidden field would hold the form back without being seen. Give its check the same condition as the item:

```java
BooleanBinding forCompany = Bindings.equal(kind.valueProperty(), Kind.COMPANY);
taxItem.managedProperty().bind(forCompany);
taxItem.visibleProperty().bind(forCompany);
validator.check(taxNumber.textProperty())
        .when(forCompany)
        .errorIf(String::isBlank, "Enter the tax number");
```

For rows that the user adds and removes, give each row its own `RXValidator`, add it with `validator.include(rowValidator)`, and dispose of it with the row. Late answers for a removed row are then dropped.

## Problems outside the visible area

`focusFirstBlocking` moves the focus but does not scroll. In a `ScrollPane`, scroll to the field afterwards:

```java
RXSmoothScroller scroller = RXSmoothScrollSupport.install(scrollPane);

if (feedback.focusFirstBlocking(validator)) {
    Scene scene = scrollPane.getScene();
    // The messages have just moved the fields below them. New messages have no height
    // before their styles are applied.
    scene.getRoot().applyCss();
    scene.getRoot().layout();
    scroller.scrollTo(scene.getFocusOwner());
}
```

## Saving only what was edited

`RXChangeTracker` compares values with what they were. A value that is changed and changed back is not an edit. It needs no `RXFormPane` and no validator, so you can add it to a page that already exists:

```java
RXChangeTracker changes = new RXChangeTracker();
changes.track(name.textProperty());
changes.track(country);
changes.trackList(tags);

save.disableProperty().bind(changes.dirtyProperty().not());
reset.setOnAction(event -> changes.reset());
```

Before loading another record into the form, call `reset()`, which takes back a text that is still being typed. After loading, call `accept()`: the new values are the ones to compare with from then on.

**While a save runs**, the user may go on editing. Remember what was sent with `snapshot()`, and accept that when the save has succeeded:

```java
RXChangeTracker.Snapshot sent = changes.snapshot();
service.save(customer).whenCompleteAsync((stored, failure) -> {
    if (failure == null && changes.accept(sent)) {
        trackedName.adopt(stored.name());
    }
}, Platform::runLater);
```

Until the answer is there, the form still counts as edited, so the save button stays enabled. Keep a `BooleanProperty saving` that is `true` while the save runs, and bind to `changes.dirtyProperty().not().or(saving)`, or use an `RXTaskButton`, which ignores clicks while it runs.

An edit made in the meantime stays an edit. `accept(sent)` returns `false` and changes nothing when the form shows another record by then. `adopt` takes over a value the server has changed, unless the user has edited it again; `trackedName` is what `track` returned.

**Inputs that commit.** A `Spinner`, a `DatePicker`, an editable `ComboBox` and the number fields take over what is typed only on Enter or when they lose the focus. Track the control instead of its value property, and a number field with its value and the field. Typing then enables the save button at once, and a reset takes the typed text back:

```java
changes.track(amount);                      // Spinner, ComboBox or DatePicker
changes.track(age.valueProperty(), age);    // RXIntegerField and the other number fields
```

When the user presses Enter, the default button runs while the focus is still in the field. Call `save.requestFocus()` first in the save handler, then validate and read the values. Two controls of JavaFX need more than that:

- In JavaFX 17, a `DatePicker` does not take a typed date over when it loses the focus. Convert the text in the save handler: `date.setValue(date.getConverter().fromString(date.getEditor().getText()))`. It throws a `DateTimeParseException` for a text that is not a date. An `RXDatePicker` takes the text over by itself.
- A `Spinner` keeps its old value when the text is not a number, and before JavaFX 23 the text stays in the field. Let its editor accept digits only, with a `TextFormatter`, or use a number field.

In both cases the form still counts as edited after the save, so nothing the user sees is taken for saved. A text typed into an `RXDatePicker`, or another picker of this library, counts as an edit once the picker has taken it over.

See the demos [`RXFormPaneDemo`](../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/RXFormPaneDemo.java) for saving and [`RXFormPaneContactsDemo`](../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/RXFormPaneContactsDemo.java) for rows and conditions.

## Wizards

For a wizard, give each `RXStep` of an `RXStepper` its own group with `RXStep.Validation.of(validator, feedback)`: going forward waits for the group, and a step that does not pass holds the stepper there with the focus on its first problem.
