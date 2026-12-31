package io.github.leewyatt.rxcontrols.samples.sampler;

import java.util.List;
import java.util.Locale;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.msg;

/**
 * The groups of the sampler navigation, in display order, each with a glyph drawn as a
 * filled 24 x 24 SVG path (a hole is a sub-path wound the other way).
 */
enum SamplerCategory {

    START("category.start",
            "M12 3L21 10V21H14V15H10V21H3V10Z"),
    BUTTONS("category.buttons",
            "M5 3L19 12L13 13.5L16.5 20L14 21.3L10.6 14.8L6 19Z"),
    SELECTION("category.selection",
            "M4 4H20V20H4Z M5.6 13.9L10 18.3L18.4 9.9L17 8.5L10 15.5L7 12.5Z"),
    SLIDERS("category.sliders",
            "M2 6H6V4H10V6H22V8H10V10H6V8H2Z M2 16H14V14H18V16H22V18H18V20H14V18H2Z"),
    INPUT("category.input",
            "M2 6H22V18H2Z M4 8V16H20V8Z M7 10H8.5V14H7Z"),
    SEARCH("category.search",
            "M15.8 14.2L22 20.4L20.4 22L14.2 15.8A7.5 7.5 0 1 1 15.8 14.2Z M15 9.5A5.5 5.5 0 1 0 4 9.5A5.5 5.5 0 1 0 15 9.5Z"),
    DATE_TIME("category.dateTime",
            "M3 5H21V21H3Z M5 10V19H19V10Z M7 2H9V6H7Z M15 2H17V6H15Z M7 12H11V16H7Z"),
    DATA_VIEWS("category.data",
            "M3 5H6V8H3Z M8 5H21V8H8Z M3 10.5H6V13.5H3Z M8 10.5H21V13.5H8Z M3 16H6V19H3Z M8 16H21V19H8Z"),
    CHARTS("category.charts",
            "M4 12H8V20H4Z M10 4H14V20H10Z M16 8H20V20H16Z"),
    TEXT_DISPLAY("category.textDisplay",
            "M4 4H20V9H18V6H13.5V18H16V20H8V18H10.5V6H6V9H4Z"),
    MEDIA("category.media",
            "M3 4H21V20H3Z M5 6V18H19V6Z M6 17L10 11L13 15L15 13L18 17Z M15.5 7A1.5 1.5 0 1 1 15.49 7Z"),
    FEEDBACK("category.feedback",
            "M2 11H7L9.5 5L14 19L16.5 11H22V13H17.8L14 22L9.5 9L8.3 13H2Z"),
    OVERLAYS("category.overlays",
            "M7 3H22V16H7Z M9 8V14H20V8Z M2 8H4V19H17V21H2Z"),
    NAVIGATION("category.navigation",
            "M3 4H21V20H3Z M10 6V18H19V6Z"),
    SWITCHING("category.switching",
            "M4 8L12 2L20 8L18.5 10L12 5L5.5 10Z M4 16L5.5 14L12 19L18.5 14L20 16L12 22Z"),
    LAYOUT("category.layout",
            "M3 3H10V10H3Z M14 3H21V10H14Z M3 14H10V21H3Z M14 14H21V21H14Z"),
    MOTION("category.motion",
            "M12 2L14 10L22 12L14 14L12 22L10 14L2 12L10 10Z"),
    UTILITIES("category.utilities",
            "M3 8H21V20H3Z M3 12.5V14H21V12.5Z M8 8V4.5H16V8H14V6.5H10V8Z");

    private final String titleKey;
    private final String englishTitle;
    private final String glyph;
    private final List<String> titles;

    SamplerCategory(String titleKey, String glyph) {
        this.titleKey = titleKey;
        englishTitle = Messages.in(Locale.US, titleKey);
        this.glyph = glyph;
        titles = Messages.translations(titleKey);
    }

    String title() {
        return msg(titleKey);
    }

    String englishTitle() {
        return englishTitle;
    }

    List<String> titles() {
        return titles;
    }

    String glyph() {
        return glyph;
    }
}
