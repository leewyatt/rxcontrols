package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXAudioSpectrum;
import javafx.beans.property.ReadOnlyIntegerProperty;

/**
 * Lets the skin of an audio spectrum, which lives in another package, read
 * the frames fed to the spectrum and write its read-only active state. Only
 * the skin animates the frames and knows when they settle.
 */
public final class AudioSpectrumAccess {

    /**
     * What the spectrum class installs.
     */
    public interface Bridge {

        /**
         * Sets whether the spectrum is animating incoming data.
         *
         * @param spectrum the spectrum
         * @param active   whether the spectrum is animating
         */
        void setActive(RXAudioSpectrum spectrum, boolean active);

        /**
         * Returns the counter that grows with each frame fed to the spectrum.
         *
         * @param spectrum the spectrum
         * @return the update sequence
         */
        ReadOnlyIntegerProperty updateSequenceOf(RXAudioSpectrum spectrum);

        /**
         * Returns the length of the latest frame.
         *
         * @param spectrum the spectrum
         * @return the number of magnitudes in the latest frame
         */
        int magnitudeCountOf(RXAudioSpectrum spectrum);

        /**
         * Copies the latest frame into {@code dest}.
         *
         * @param spectrum the spectrum
         * @param dest     the destination buffer
         * @return the number of values copied
         */
        int copyMagnitudes(RXAudioSpectrum spectrum, float[] dest);
    }

    private static Bridge bridge;

    private AudioSpectrumAccess() {
    }

    /**
     * Installs the bridge. Called once, when the spectrum class is loaded.
     *
     * @param value the bridge
     */
    public static void install(Bridge value) {
        bridge = value;
    }

    /**
     * Sets whether the spectrum is animating incoming data.
     *
     * @param spectrum the spectrum
     * @param active   whether the spectrum is animating
     */
    public static void setActive(RXAudioSpectrum spectrum, boolean active) {
        bridge.setActive(spectrum, active);
    }

    /**
     * Returns the counter that grows with each frame fed to the spectrum.
     *
     * @param spectrum the spectrum
     * @return the update sequence
     */
    public static ReadOnlyIntegerProperty updateSequenceOf(RXAudioSpectrum spectrum) {
        return bridge.updateSequenceOf(spectrum);
    }

    /**
     * Returns the length of the latest frame.
     *
     * @param spectrum the spectrum
     * @return the number of magnitudes in the latest frame
     */
    public static int magnitudeCountOf(RXAudioSpectrum spectrum) {
        return bridge.magnitudeCountOf(spectrum);
    }

    /**
     * Copies the latest frame into {@code dest} without allocating.
     *
     * @param spectrum the spectrum
     * @param dest     the destination buffer
     * @return the number of values copied:
     *         {@code min(dest.length, magnitudeCountOf(spectrum))}
     */
    public static int copyMagnitudes(RXAudioSpectrum spectrum, float[] dest) {
        return bridge.copyMagnitudes(spectrum, dest);
    }
}
