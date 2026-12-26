package io.github.leewyatt.rxcontrols.samples.sampler;

import io.github.leewyatt.rxcontrols.samples.sampler.pages.SampleContent;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.SampleLifecycle;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * One navigation entry, and one page of the sampler. The entry without variants is the
 * home page.
 *
 * @param name     the navigation label
 * @param category the navigation group
 * @param variants the controls shown on the page, in switch order
 * @param keywords localized category titles, variant types and any alternate page name
 * @param englishName the English navigation label, also searchable in translated views
 * @param samples  builds the page's example cards for the lifecycle of the page, or
 *                 {@code null} for a page that still hosts the showcase of each variant
 */
record SamplerEntry(String name, SamplerCategory category, List<SamplerVariant> variants,
                    List<String> keywords, String englishName, Function<SampleLifecycle, SampleContent> samples) {

    static SamplerEntry named(String name, SamplerCategory category, List<SamplerVariant> variants,
                              String nameKey) {
        List<String> keywords = new ArrayList<>(category.titles());
        variants.forEach(variant -> keywords.add(variant.typeName()));
        if (nameKey != null) {
            keywords.addAll(Messages.translations(nameKey));
        }
        String englishName = nameKey == null ? name : Messages.in(Locale.US, nameKey);
        return new SamplerEntry(name, category, variants, List.copyOf(keywords), englishName, null);
    }

    // For examples that need nothing from the life of the page.
    SamplerEntry withSamples(Supplier<SampleContent> value) {
        return withSamples(life -> value.get());
    }

    SamplerEntry withSamples(Function<SampleLifecycle, SampleContent> value) {
        return new SamplerEntry(name, category, variants, keywords, englishName, value);
    }

    boolean isHome() {
        return variants.isEmpty();
    }

    boolean matchesLocalOrEnglish(String query) {
        return name.toLowerCase(Locale.ROOT).contains(query)
                || englishName.toLowerCase(Locale.ROOT).contains(query)
                || category.title().toLowerCase(Locale.ROOT).contains(query)
                || category.englishTitle().toLowerCase(Locale.ROOT).contains(query)
                || variants.stream().anyMatch(variant -> variant.typeName().toLowerCase(Locale.ROOT).contains(query));
    }

    /**
     * Matches the query against the entry name, its category and the type names of its
     * variants, so a search for a member of a merged page finds that page.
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
