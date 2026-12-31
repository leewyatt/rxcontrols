/**
 * JavaFX controls, charts, layout containers, skins and animations. Requiring this module
 * also reads {@code javafx.controls}, which its public API extends, and
 * {@code java.prefs}, whose {@code Preferences} it takes.
 */
module rxcontrols {
    requires transitive javafx.controls;
    requires transitive java.prefs;
    requires java.logging;

    exports io.github.leewyatt.rxcontrols;
    exports io.github.leewyatt.rxcontrols.animation.burst;
    exports io.github.leewyatt.rxcontrols.animation.fill;
    exports io.github.leewyatt.rxcontrols.animation.line;
    exports io.github.leewyatt.rxcontrols.animation.page;
    exports io.github.leewyatt.rxcontrols.bbcode;
    exports io.github.leewyatt.rxcontrols.carousel;
    exports io.github.leewyatt.rxcontrols.chart;
    exports io.github.leewyatt.rxcontrols.event;
    exports io.github.leewyatt.rxcontrols.layout;
    exports io.github.leewyatt.rxcontrols.lrc;
    exports io.github.leewyatt.rxcontrols.skins;
    exports io.github.leewyatt.rxcontrols.spectrum;
    exports io.github.leewyatt.rxcontrols.theme;
    exports io.github.leewyatt.rxcontrols.utils;
    exports io.github.leewyatt.rxcontrols.utils.stream;
    exports io.github.leewyatt.rxcontrols.utils.validation;
}
