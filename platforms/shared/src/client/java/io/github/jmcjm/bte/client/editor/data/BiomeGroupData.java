package io.github.jmcjm.bte.client.editor.data;

import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

/** One BiomeGroup(...) line. */
public class BiomeGroupData {
    private final String name;
    private int generationDepth;
    private int rarity;
    private final List<String> biomes;
    private double minTemp;
    private double maxTemp;
    private boolean deleted;
    /** The line in the file, or null when it is not there yet. */
    private String fileLine;
    private String savedLine;

    public BiomeGroupData(String name, int generationDepth, int rarity, List<String> biomes,
                          double minTemp, double maxTemp) {
        this.name = name;
        this.generationDepth = generationDepth;
        this.rarity = rarity;
        this.biomes = new ArrayList<>(biomes);
        this.minTemp = minTemp;
        this.maxTemp = maxTemp;
    }

    BiomeGroupData copy() {
        BiomeGroupData copy = new BiomeGroupData(name, generationDepth, rarity, biomes, minTemp, maxTemp);
        copy.deleted = deleted;
        copy.fileLine = fileLine;
        copy.savedLine = savedLine;
        return copy;
    }

    public String getName() { return name; }
    public int getGenerationDepth() { return generationDepth; }
    public int getRarity() { return rarity; }
    public List<String> getBiomes() { return biomes; }
    public double getMinTemp() { return minTemp; }
    public double getMaxTemp() { return maxTemp; }
    public boolean isDeleted() { return deleted; }
    public void setGenerationDepth(int generationDepth) { this.generationDepth = generationDepth; }
    public void setRarity(int rarity) { this.rarity = rarity; }
    public void setMinTemp(double minTemp) { this.minTemp = minTemp; }
    public void setMaxTemp(double maxTemp) { this.maxTemp = maxTemp; }
    public void setDeleted(boolean deleted) { this.deleted = deleted; }

    public boolean isDirty() {
        return deleted ? fileLine != null : !toConfigLine().equals(savedLine);
    }

    String getFileLine() { return fileLine; }

    void markSaved(String line) {
        fileLine = deleted ? null : line;
        savedLine = deleted ? null : toConfigLine();
    }

    public String toConfigLine() {
        StringJoiner joiner = new StringJoiner(", ");
        joiner.add(name);
        joiner.add(String.valueOf(generationDepth));
        joiner.add(String.valueOf(rarity));
        for (String biome : biomes) {
            joiner.add(biome);
        }
        if (minTemp != 0.0 || maxTemp != 0.0) {
            joiner.add(String.valueOf(minTemp));
            joiner.add(String.valueOf(maxTemp));
        }
        return "BiomeGroup(" + joiner + ")";
    }
}
