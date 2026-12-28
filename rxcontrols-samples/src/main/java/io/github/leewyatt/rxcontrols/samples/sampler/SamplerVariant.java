package io.github.leewyatt.rxcontrols.samples.sampler;

import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import javafx.application.Application;

import java.util.List;
import java.util.function.Supplier;

/**
 * One control shown on a sampler page. A page with several variants (a picker, its view
 * and their range forms) switches between them in place.
 *
 * @param label    the label of the variant switch
 * @param type     the showcased type
 * @param showcase creates the showcase hosted in the playground, or {@code null} to show a
 *                 default instance of {@code type}
 * @param demos    the demo applications in menu order, or an empty list when there is none
 */
record SamplerVariant(String label, Class<?> type, Supplier<RXShowcaseApplication> showcase,
                      List<Demo> demos) {

    String typeName() {
        return type.getSimpleName();
    }

    /**
     * A demo application of a variant.
     *
     * @param label the name the demo menu lists it under; a variant with one demo opens it
     *              from a plain button and does not show the name
     * @param type  the demo application
     */
    record Demo(String label, Class<? extends Application> type) {
    }
}
