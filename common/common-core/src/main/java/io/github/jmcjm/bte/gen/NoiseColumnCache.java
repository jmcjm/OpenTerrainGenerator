package io.github.jmcjm.bte.gen;

import io.github.jmcjm.bte.util.helpers.MathHelper;
import it.unimi.dsi.fastutil.HashCommon;

import java.util.concurrent.atomic.AtomicReferenceArray;

/**
 * Finished noise columns of one generator and one seed, shared by all threads that generate its terrain. Neighbouring
 * chunks, aquifers, height estimates and carvers all ask for the same columns, mostly from different threads.
 *
 * <p>No thread ever waits here. Each column has one slot, and a newer column overwrites the one in its slot. Two
 * threads that miss the same column at once both compute it, with the same result.
 */
final class NoiseColumnCache {
    private static final int MAX_BYTES = 8 << 20;
    private static final int MAX_COLUMNS = 1 << 14;
    /** Array and object headers, the key and the slot of a column. */
    private static final int OVERHEAD_BYTES = 48;

    /** @param values never written to again, so threads may read them without a lock */
    private record Column(long key, double[] values) {}

    private final AtomicReferenceArray<Column> slots;

    /** @param columnSize values per column; the taller the world, the fewer columns fit into the memory limit */
    NoiseColumnCache(int columnSize) {
        int columns = Math.min(MAX_COLUMNS, MAX_BYTES / (columnSize * Double.BYTES + OVERHEAD_BYTES));
        this.slots = new AtomicReferenceArray<>(Integer.highestOneBit(columns));
    }

    /** @return the column, which the caller must not change, or null */
    double[] get(int noiseX, int noiseZ) {
        long key = MathHelper.toLong(noiseX, noiseZ);
        Column column = this.slots.get(slot(key));
        return column != null && column.key == key ? column.values : null;
    }

    void put(int noiseX, int noiseZ, double[] values) {
        long key = MathHelper.toLong(noiseX, noiseZ);
        this.slots.set(slot(key), new Column(key, values));
    }

    private int slot(long key) {
        return (int) HashCommon.mix(key) & (this.slots.length() - 1);
    }
}
