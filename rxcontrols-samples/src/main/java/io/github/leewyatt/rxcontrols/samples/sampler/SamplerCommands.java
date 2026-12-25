package io.github.leewyatt.rxcontrols.samples.sampler;

import io.github.leewyatt.rxcontrols.RXCommand;
import io.github.leewyatt.rxcontrols.samples.support.ShowcaseThemes;
import io.github.leewyatt.rxcontrols.samples.support.ShowcaseThemes.ThemeChoice;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.msg;

/**
 * The commands of the sampler window: one for every page, and the themes and the page
 * transitions behind a command each. Keywords let a page be found by its category, by the
 * types it merges, by the first letters of the words of its name, and by a few other words
 * a user may know it under.
 */
final class SamplerCommands {

    private static final Pattern PLAIN_NAME = Pattern.compile("[A-Za-z0-9]+");
    private static final Pattern WORD = Pattern.compile("[A-Z][a-z0-9]*|[a-z0-9]+");
    private static final String PREFIX = "RX";

    private static final Map<String, List<String>> OTHER_WORDS = Map.of(
            // An exact keyword ranks ahead of the theme commands starting with "Switch to".
            "RXSwitchButton", List.of("switch", "toggle", "开关"),
            "RXDashboardPane", List.of("board", "看板"));

    private SamplerCommands() {
    }

    /**
     * Creates the commands.
     *
     * @param entries     the pages in navigation order
     * @param open        opens a page
     * @param chooseTheme applies a theme chosen in the palette
     * @param transitions what selects a page transition, by its resource key, in order
     * @return the commands in the order they are listed
     */
    static List<RXCommand> create(List<SamplerEntry> entries, Consumer<SamplerEntry> open,
                                  Consumer<ThemeChoice> chooseTheme, Map<String, Runnable> transitions) {
        List<RXCommand> commands = new ArrayList<>();
        RXCommand theme = new RXCommand(msg("commands.theme"));
        theme.setSection(msg("commands.appearance"));
        theme.getKeywords().addAll(Messages.translations("theme.title"));
        for (ThemeChoice choice : ShowcaseThemes.all()) {
            String name = choice.label().replaceFirst("^AtlantaFX — ", "");
            RXCommand option = command(msg("commands.switchTo", name), () -> chooseTheme.accept(choice));
            if (name.endsWith("Dark")) {
                option.getKeywords().add("night");
                option.getKeywords().addAll(Messages.translations("theme.dark"));
            }
            theme.getChildren().add(option);
        }
        commands.add(theme);

        RXCommand transition = new RXCommand(msg("commands.transition"));
        transition.setSection(msg("commands.appearance"));
        transition.getKeywords().addAll("transition", "动画");
        transition.getKeywords().addAll(Messages.translations("transition.title"));
        transitions.forEach((key, select) -> {
            RXCommand option = command(msg(key), select);
            option.getKeywords().addAll(Messages.translations(key));
            transition.getChildren().add(option);
        });
        commands.add(transition);

        for (SamplerEntry entry : entries) {
            RXCommand page = command(entry.name(), () -> open.accept(entry));
            page.setSection(msg("commands.navigation"));
            page.getKeywords().addAll(entry.keywords());
            String initials = initials(entry.name());
            if (initials != null) {
                page.getKeywords().add(initials);
            }
            commands.add(page);
        }
        return commands;
    }

    private static RXCommand command(String text, Runnable action) {
        RXCommand command = new RXCommand(text, event -> action.run());
        command.getKeywords().addAll(OTHER_WORDS.getOrDefault(text, List.of()));
        return command;
    }

    // RXSegmentedStepIndicator -> ssi. A name of one word or with other characters has none.
    private static String initials(String name) {
        if (!PLAIN_NAME.matcher(name).matches()) {
            return null;
        }
        StringBuilder initials = new StringBuilder();
        Matcher words = WORD.matcher(name.startsWith(PREFIX) ? name.substring(PREFIX.length()) : name);
        while (words.find()) {
            initials.append(words.group().charAt(0));
        }
        return initials.length() < 2 ? null : initials.toString().toLowerCase(Locale.ROOT);
    }
}
