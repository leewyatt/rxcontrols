package io.github.leewyatt.rxcontrols.utils;

import java.util.HashMap;
import java.util.Map;
import java.util.prefs.AbstractPreferences;

/**
 * A preferences tree held in memory, so tests never read or write the user's real
 * preferences. All nodes of one tree share the counters: {@link #puts()} and
 * {@link #removes()} count the values stored and removed anywhere in the tree, and
 * {@link #stopAfter(int)} makes a later put or remove throw {@link Stopped}, as if
 * the process ended in the middle of a save.
 */
public final class MemoryPreferences extends AbstractPreferences {

    /** Thrown by a put or remove after the number of writes given to {@link #stopAfter(int)}. */
    public static final class Stopped extends RuntimeException {

        Stopped() {
            super("the store stopped");
        }
    }

    private static final class Counters {

        int puts;
        int removes;
        int writesLeft = -1;

        void beforeWrite() {
            if (writesLeft == 0) {
                throw new Stopped();
            }
            if (writesLeft > 0) {
                writesLeft--;
            }
        }
    }

    private final Map<String, String> values = new HashMap<>();
    private final Map<String, MemoryPreferences> children = new HashMap<>();
    private final Counters counters;

    /** Creates the root of a new, empty tree. */
    public MemoryPreferences() {
        super(null, "");
        counters = new Counters();
    }

    private MemoryPreferences(MemoryPreferences parent, String name) {
        super(parent, name);
        counters = parent.counters;
    }

    /** @return the values stored in the tree since it was created or the counts were reset */
    public int puts() {
        return counters.puts;
    }

    /** @return the values removed from the tree since it was created or the counts were reset */
    public int removes() {
        return counters.removes;
    }

    /** Sets both counts back to zero. */
    public void resetCounts() {
        counters.puts = 0;
        counters.removes = 0;
    }

    /**
     * Lets {@code writes} more puts or removes through and makes every later one
     * throw {@link Stopped}; a negative value lets all of them through again.
     *
     * @param writes the number of writes still allowed
     */
    public void stopAfter(int writes) {
        counters.writesLeft = writes;
    }

    @Override
    protected void putSpi(String key, String value) {
        counters.beforeWrite();
        counters.puts++;
        values.put(key, value);
    }

    @Override
    protected String getSpi(String key) {
        return values.get(key);
    }

    @Override
    protected void removeSpi(String key) {
        counters.beforeWrite();
        counters.removes++;
        values.remove(key);
    }

    @Override
    protected void removeNodeSpi() {
        values.clear();
        ((MemoryPreferences) parent()).children.remove(name());
    }

    @Override
    protected String[] keysSpi() {
        return values.keySet().toArray(new String[0]);
    }

    @Override
    protected String[] childrenNamesSpi() {
        return children.keySet().toArray(new String[0]);
    }

    @Override
    protected AbstractPreferences childSpi(String name) {
        return children.computeIfAbsent(name, child -> new MemoryPreferences(this, child));
    }

    @Override
    protected void syncSpi() {
    }

    @Override
    protected void flushSpi() {
    }
}
