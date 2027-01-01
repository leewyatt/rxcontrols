package io.github.leewyatt.rxcontrols.internal.number;

/**
 * Integer-number edit filter.
 */
public final class IntegerFieldChangeFilter extends NumberFieldChangeFilter {

    /**
     * Creates an integer edit filter.
     */
    public IntegerFieldChangeFilter() {
    }

    /** {@inheritDoc} */
    @Override
    public boolean isAcceptable(String text) {
        return text.indexOf('.') < 0 && super.isAcceptable(text);
    }
}
