package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import java.util.List;

/**
 * What one sampler page shows on its Examples tab.
 *
 * @param description a sentence or two on what the control is for
 * @param cards       the examples, in reading order
 * @param stylesheet  a page stylesheet for the example content, or {@code null}
 */
public record SampleContent(String description, List<SampleCard> cards, String stylesheet) {
}
