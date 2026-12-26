package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXCommandPalette;

/**
 * Gives the skin of a command palette, which lives in another package, the palette's
 * model, and lets it ask the palette to run the active command. Only the palette closes
 * its dialog and calls the handler of a command.
 */
public final class CommandPaletteAccess {

    /**
     * What the palette class installs.
     */
    public interface Bridge {

        /**
         * Returns the model of a palette.
         *
         * @param palette the palette
         * @return the model
         */
        CommandPaletteModel model(RXCommandPalette palette);

        /**
         * Closes a palette and runs its active command.
         *
         * @param palette the palette
         */
        void submit(RXCommandPalette palette);
    }

    private static Bridge bridge;

    private CommandPaletteAccess() {
    }

    /**
     * Installs the bridge. Called once, when the palette class is loaded.
     *
     * @param value the bridge
     */
    public static void install(Bridge value) {
        bridge = value;
    }

    /**
     * Returns the model of a palette.
     *
     * @param palette the palette
     * @return the model
     */
    public static CommandPaletteModel model(RXCommandPalette palette) {
        return bridge.model(palette);
    }

    /**
     * Closes a palette and runs its active command. Does nothing without an active
     * command, or if it has children.
     *
     * @param palette the palette
     */
    public static void submit(RXCommandPalette palette) {
        bridge.submit(palette);
    }
}
