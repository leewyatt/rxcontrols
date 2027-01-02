package io.github.leewyatt.rxcontrols.samples.sampler;

import io.github.leewyatt.rxcontrols.samples.sampler.pages.SampleContent;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.SampleLifecycle;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * One navigation entry, and one page of the sampler. The entry without variants is the
 * home page.
 *
 * @param key      names the page in every language; the keys of its texts start with it
 * @param name     the navigation label
 * @param category the navigation group
 * @param variants the controls shown on the page, in switch order
 * @param badges   the traits shown next to the page title
 * @param keywords category and badge titles, variant types, page names and aliases in all languages
 * @param alternateNames the English page name and aliases in the current language and English
 * @param samples  builds the page's example cards for the lifecycle of the page, or
 *                 {@code null} for a page that still hosts the showcase of each variant
 */
record SamplerEntry(String key, String name, SamplerCategory category, List<SamplerVariant> variants,
                    List<SamplerBadge> badges, List<String> keywords, Set<String> alternateNames,
                    Function<SampleLifecycle, SampleContent> samples) {

    static SamplerEntry named(String key, String name, SamplerCategory category, List<SamplerVariant> variants,
                              String nameKey) {
        List<String> keywords = new ArrayList<>(category.titles());
        List<String> alternateNames = new ArrayList<>();
        variants.forEach(variant -> keywords.add(variant.typeName()));
        if (nameKey != null) {
            keywords.addAll(Messages.translations(nameKey));
            alternateNames.add(Messages.in(Locale.US, nameKey));
        }
        String aliasKey = switch (key) {
            case "RXTextField", "RXMaterialTextField" -> "alias.textInput";
            case "NumberField", "MaterialNumberField", "RXNumberSpinner" -> "alias.numberInput";
            case "RXFilterField" -> "alias.filter";
            case "RXAutoCompleteField", "RXAutoCompletion" -> "alias.completion";
            default -> category == SamplerCategory.MEDIA ? "alias.media" : null;
        };
        if (aliasKey != null) {
            keywords.addAll(Messages.translations(aliasKey));
            alternateNames.add(Messages.msg(aliasKey));
            alternateNames.add(Messages.in(Locale.US, aliasKey));
        }
        return new SamplerEntry(key, name, category, variants, List.of(), List.copyOf(keywords),
                Set.copyOf(alternateNames), null);
    }

    // For examples that need nothing from the life of the page.
    SamplerEntry withSamples(Supplier<SampleContent> value) {
        return withSamples(life -> value.get());
    }

    SamplerEntry withSamples(Function<SampleLifecycle, SampleContent> value) {
        return new SamplerEntry(key, name, category, variants, badges, keywords, alternateNames, value);
    }

    SamplerEntry withBadges(SamplerBadge... values) {
        List<String> words = new ArrayList<>(keywords);
        for (SamplerBadge badge : values) {
            words.addAll(badge.titles());
        }
        return new SamplerEntry(key, name, category, variants, List.of(values), List.copyOf(words), alternateNames,
                samples);
    }

    boolean isHome() {
        return variants.isEmpty();
    }

    boolean matchesLocalOrEnglish(String query) {
        return name.toLowerCase(Locale.ROOT).contains(query)
                || alternateNames.stream().anyMatch(word -> word.toLowerCase(Locale.ROOT).contains(query))
                || category.title().toLowerCase(Locale.ROOT).contains(query)
                || category.englishTitle().toLowerCase(Locale.ROOT).contains(query)
                || badges.stream().anyMatch(badge -> badge.title().toLowerCase(Locale.ROOT).contains(query)
                        || badge.englishTitle().toLowerCase(Locale.ROOT).contains(query))
                || variants.stream().anyMatch(variant -> variant.typeName().toLowerCase(Locale.ROOT).contains(query));
    }

    /**
     * Matches the query against the entry name, its category, its badges and the type names
     * of its variants, so a search for a member of a merged page finds that page.
     */
    boolean matches(String query) {
        if (query.isEmpty() || name.toLowerCase(Locale.ROOT).contains(query)) {
            return true;
        }
        for (String keyword : keywords) {
            if (keyword.toLowerCase(Locale.ROOT).contains(query)) {
                return true;
            }
        }
        return false;
    }
}
