# Selection and text input

[← Back to README](../README.md#guides) · English | [中文](zh/selection-and-input.md)

## Restoring choices in RXSelectBox

To restore saved choices in [`RXSelectBox`](../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/pages/RXSelectBoxSamples.java), load the options first. `clearAndSelectItems` replaces the selection and ignores missing values.

```java
RXSelectBox<String> workModes = new RXSelectBox<>();
workModes.setSelectionMode(SelectionMode.MULTIPLE);
workModes.getItems().setAll("Remote", "Hybrid", "On site");
workModes.clearAndSelectItems(List.of("Remote", "Hybrid"));
```

With the default model, removing the last selected option clears the selection. Replacing the entire list retains at most the lead item. To keep multiple selections, copy `getSelectedItems()` before replacing the list and pass the copy to `clearAndSelectItems` afterwards.

## RXFilterField or RXSearchField

Use `RXFilterField` when the results are on the page (a list, table or tree the application narrows as the text changes) and must stay visible while the user types, or when Enter should behave as in a plain text field. Nothing pops up while typing; the search icon or Down lists the earlier filters. Use `RXSearchField<T>` when the field should show suggestions in a popup under it, or when the user picks an application object from them; it reports each search once through `RXSearchEvent.SUBMITTED`.

## Numbers that are stepped or that roll

`RXNumberSpinner` is a number field with two buttons. It keeps the last committed number; its value is any `Number`, and the control writes a `BigDecimal`, so decimal steps add up exactly.

```java
RXNumberSpinner weight = new RXNumberSpinner(0, 20, 1.5);
weight.setStep(0.25);
weight.setNumberFormat(new DecimalFormat("0.00 kg"));
weight.setButtonLayout(RXNumberSpinner.ButtonLayout.END_VERTICAL);
weight.valueProperty().addListener((observable, before, now) -> updatePrice(now.doubleValue()));
```

A typed number is committed once, on Enter, when the focus leaves the field or by `commitValue()`, for example when a shortcut saves the form. It is rounded to what the format shows; for whole numbers, set `NumberFormat.getIntegerInstance()`, which accepts no decimals. Every step while a button is held is a change of its own, so start expensive work with a delay. Use a [typed number field](../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/pages/NumberFieldSamples.java) such as `RXIntegerField` instead when numbers are mostly typed, when the field may be empty, or when the model needs one number type.

`RXNumberFlow` only shows a number. For parts of a time, set `wrapAt`, so that a step from 00 to 59 takes the short way:

```java
RXNumberFlow minutes = new RXNumberFlow(0);
minutes.setNumberFormat(new DecimalFormat("00"));
minutes.setWrapAt(60);
```

For text that is not a number, use `RXTransitionLabel`.
