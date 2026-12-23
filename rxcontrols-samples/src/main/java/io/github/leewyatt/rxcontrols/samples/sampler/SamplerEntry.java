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
 * @param keywords category titles in both languages, variant types and any alternate page name
 * @param samples  builds the page's example cards for the lifecycle of the page, or
 *                 {@code null} for a page that still hosts the showcase of each variant
 */
record SamplerEntry(String name, SamplerCategory category, List<SamplerVariant> variants,
                    List<String> keywords, Function<SampleLifecycle, SampleContent> samples) {

    static SamplerEntry named(String name, SamplerCategory category, List<SamplerVariant> variants,
                              String... aliases) {
        List<String> keywords = new ArrayList<>(category.titles());
        variants.forEach(variant -> keywords.add(variant.typeName()));
        keywords.addAll(List.of(aliases));
        return new SamplerEntry(name, category, variants, List.copyOf(keywords), null);
    }

    // For examples that need nothing from the life of the page.
    SamplerEntry withSamples(Supplier<SampleContent> value) {
        return withSamples(life -> value.get());
    }

    SamplerEntry withSamples(Function<SampleLifecycle, SampleContent> value) {
        return new SamplerEntry(name, category, variants, keywords, value);
    }

    boolean isHome() {
        return variants.isEmpty();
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
