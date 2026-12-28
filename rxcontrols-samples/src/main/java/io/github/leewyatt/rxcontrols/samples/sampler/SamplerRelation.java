package io.github.leewyatt.rxcontrols.samples.sampler;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.msg;

/**
 * How another component relates to the one a page is about. The card of related
 * components shows one group per relation, in this order.
 */
enum SamplerRelation {

    /** The component does not work without the other one. */
    REQUIRES("relation.requires"),
    /** The other component does not work without this one. */
    REQUIRED_BY("relation.requiredBy"),
    /** Both fit the same kind of task; what sets them apart decides. */
    SIMILAR("relation.similar"),
    /** The component is built with the other one, which can also be used alone. */
    CONTAINS("relation.contains"),
    /** The other component is built with this one. */
    PART_OF("relation.partOf"),
    /** The two are often used side by side. */
    WORKS_WITH("relation.worksWith");

    private final String key;

    SamplerRelation(String key) {
        this.key = key;
    }

    String title() {
        return msg(key);
    }
}
