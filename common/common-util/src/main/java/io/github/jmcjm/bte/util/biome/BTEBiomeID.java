package io.github.jmcjm.bte.util.biome;

import io.github.jmcjm.bte.interfaces.IBiomeResourceLocation;

public record BTEBiomeID(int id, IBiomeResourceLocation registryName, String biomeName) implements Comparable<Integer> {
    @Override
    public int compareTo(Integer o) {
        return Integer.compare(id, o);
    }
}
