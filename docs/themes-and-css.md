# Themes and CSS

[← Back to README](../README.md#guides) · English | [中文](zh/themes-and-css.md)

Open the [CSS reference](../rxcontrols-samples/src/main/resources/html/css-reference.html) in a local browser to search by control, property or selector and copy rules into your stylesheet.

Every component exposes its root and substructure through JavaFX style classes. Custom styleable properties use the `-rx-*` prefix; standard JavaFX properties retain `-fx-*` names, and so does a property that matches a JavaFX one in name, type and meaning (for example `-fx-hgap` on `RXFlowPane`, as on `FlowPane`).

```css
.rx-button.primary {
    -fx-background-color: -fx-accent;
    -fx-text-fill: white;
}

.rx-badge.danger > .label {
    -fx-font-size: 11px;
}
```

The default theme derives its colors from the Modena palette. An AtlantaFX application can install the optional bridge after setting its application user-agent stylesheet:

```java
Application.setUserAgentStylesheet(new PrimerDark().getUserAgentStylesheet());
RXAtlantaFXThemeBridge.install(scene);
```

The bridge does not add a compile-time AtlantaFX dependency to the core module. Install it on every Scene that displays RXControls, and uninstall it when returning to Modena.
