# Dialogs and overlays

[← Back to README](../README.md#guides) · English | [中文](zh/overlays.md)

Use `RXDialogs` for common dialogs and `RXSnackbars` for brief notifications. `RXPopupMenu` and `RXPopover` open separate popup windows anchored to a node. Opening a popover normally moves focus into its content. Opening it on hover leaves focus where it was.

`RXDialogs.busy(owner, indicator, message)` accepts a custom display-only node and an optional message. For interactive content such as a Cancel button, use `RXDialog` directly.

## Command palette

Keep one `RXCommandPalette` per window and open it with a button and a key. After the user picks a command, the palette closes, gives the focus back and then calls the handler.

```java
RXCommandPalette palette = new RXCommandPalette();
RXCommand theme = new RXCommand("Change theme");
theme.getChildren().addAll(
        new RXCommand("Light", event -> useLightTheme()),
        new RXCommand("Dark", event -> useDarkTheme()));
RXCommand settings = new RXCommand("Open settings", event -> openSettings());
settings.getKeywords().addAll("preferences", "options");
palette.getCommands().addAll(settings, theme);

Scene scene = new Scene(new RXOverlayPane(root));
scene.getAccelerators().put(KeyCombination.valueOf("Shortcut+Shift+P"), () -> palette.show(root));
```

The [editor example](../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/RXCommandPaletteDemo.java) shares one action between a menu and the palette. Commands can be added, disabled or removed at any time. `getRecentCommands()` lists the last ones run, which come first while the search field is empty.

## Choosing a host

Wrap the scene root in an `RXOverlayPane` for window-wide overlays. Wrap a smaller region to keep overlays local. The search starts at the owner and uses the nearest pane. To target the outermost pane, use `RXOverlayPane.findOutermost(owner)` and pass the resulting pane, if present, as the owner. Validation hints inside a dialog stay above that dialog and below any later modal dialog.

Dialogs, command palettes, snackbars and tours can follow a popup's owner to an outer pane. Bursts, navigation menu panels and validation feedback need a host in their own window.

If no host is available, showing a dialog, command palette or snackbar, starting a tour or calling `RXNavigationMenu.show(item)` throws `IllegalStateException`. Bursts, user-triggered navigation panels and validation hints log a warning and stay hidden.
