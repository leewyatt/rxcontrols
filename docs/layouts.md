# Layouts

[← Back to README](../README.md#guides) · English | [中文](zh/layouts.md)

## Forms

`RXFormPane` lines up the labels and inputs of a form. Put each input into an `RXFormItem`; the input and its bindings stay as they are.

```java
RXFormItem email = new RXFormItem("Email", emailField);
email.setRequired(true);
email.setHelpText("The confirmation goes to this address.");

RXFormPane form = new RXFormPane(
        new RXFormItem("Name", nameField),
        email,
        new RXFormItem("Stay", new HBox(8, arrival, departure)),
        new RXFormItem(null, new HBox(8, save, cancel)));
form.setMaxColumns(2);
```

- The label column is as wide as the longest label, up to `maxLabelWidth`. It follows a change of language and items that come and go.
- The form looks at its own width. Where the inputs would get less than `minContentWidth`, or less than their own minimum width, it uses fewer columns, and then moves the labels above the inputs.
- An item without a label lines up with the inputs. Any other node added to the form, such as a heading or a separator, takes a whole row.
- `RXFormPane.setColumnSpan(item, 2)` lets an item take two columns. In FXML, write `RXFormPane.columnSpan="2"` on the item.
- A combo box, spinner or picker is as wide as a text field. To keep one narrow, set the `maxWidth` of the input, not of the item.

To hide an item and close the gap, bind both properties:

```java
taxItem.managedProperty().bind(company.selectedProperty());
taxItem.visibleProperty().bind(company.selectedProperty());
```

In FXML, the input is the content of the item:

```xml
<RXFormPane maxColumns="2">
    <RXFormItem label="%customer">
        <TextField fx:id="customer"/>
    </RXFormItem>
</RXFormPane>
```

See [Form validation](form-validation.md) for messages under the inputs.

## Dashboard

In the [dashboard example](../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/pages/RXDashboardPaneSamples.java), drag a card to move it or drag its right or bottom edge to resize it. Capture the arrangement with `getLayout()` and restore it with `applyLayout()`.

## Layout animations

On `RXFlowPane`, `RXTilePane`, `RXMasonryPane` and `RXDashboardPane`, use `addAnimated` or `addAllAnimated` for a fade-in. Items added directly to the list appear immediately. With `animated` enabled, existing items can still glide to their new positions.

Flow, tile and masonry panes also offer `removeAnimated`, `removeAllAnimated` and `clearAnimated`. Fading children leave the layout immediately and leave `getChildren()` when the fade ends. Direct list removals are immediate, including removals from a dashboard's `getCards()`.
