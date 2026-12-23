package io.github.leewyatt.rxcontrols.samples.sampler;

import java.util.Locale;

/** Restores the independent JVM locale defaults after a sampler language test. */
final class SamplerLocale implements AutoCloseable {

    private final Locale original = Locale.getDefault();
    private final Locale display = Locale.getDefault(Locale.Category.DISPLAY);
    private final Locale format = Locale.getDefault(Locale.Category.FORMAT);

    /** {@inheritDoc} */
    @Override
    public void close() {
        Locale.setDefault(original);
        Locale.setDefault(Locale.Category.DISPLAY, display);
        Locale.setDefault(Locale.Category.FORMAT, format);
    }
}
