package com.pg85.otg.test.snapshot;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/** Terrain snapshot of a chunk region (metadata, heightmap, Y slices), serialized to JSON with Jackson. */
public class SnapshotModel {

    @JsonProperty("metadata")
    public Metadata metadata;

    @JsonProperty("heightmap")
    public Heightmap heightmap;

    /** Keyed "y64" / "y-32" per Y level; each value maps "x,z" to a block registry name. */
    @JsonProperty("slices")
    public Map<String, Map<String, String>> slices;

    public SnapshotModel() {
        this.slices = new LinkedHashMap<>();
    }

    public static class Metadata {

        @JsonProperty("seed")
        public long seed;

        @JsonProperty("version")
        public String version;

        @JsonProperty("region")
        public Region region;

        @JsonProperty("generatedAt")
        public Instant generatedAt;

        @JsonProperty("presetName")
        public String presetName;

        public Metadata() {
        }

        public Metadata(long seed, String version, Region region, Instant generatedAt, String presetName) {
            this.seed = seed;
            this.version = version;
            this.region = region;
            this.generatedAt = generatedAt;
            this.presetName = presetName;
        }
    }

    /** Bounds in chunk coordinates, both ends inclusive. */
    public static class Region {

        @JsonProperty("fromChunk")
        public int[] fromChunk;

        @JsonProperty("toChunk")
        public int[] toChunk;

        public Region() {
        }

        public Region(int fromX, int fromZ, int toX, int toZ) {
            this.fromChunk = new int[]{fromX, fromZ};
            this.toChunk = new int[]{toX, toZ};
        }

        public int fromX() {
            return fromChunk[0];
        }

        public int fromZ() {
            return fromChunk[1];
        }

        public int toX() {
            return toChunk[0];
        }

        public int toZ() {
            return toChunk[1];
        }
    }

    public static class Heightmap {

        /** Sample spacing in blocks. */
        @JsonProperty("resolution")
        public int resolution;

        @JsonProperty("data")
        public Map<String, Integer> data;

        public Heightmap() {
            this.data = new LinkedHashMap<>();
        }

        public Heightmap(int resolution) {
            this.resolution = resolution;
            this.data = new LinkedHashMap<>();
        }

        public void setHeight(int x, int z, int height) {
            data.put(coordKey(x, z), height);
        }

        public Integer getHeight(int x, int z) {
            return data.get(coordKey(x, z));
        }
    }

    public static String coordKey(int x, int z) {
        return x + "," + z;
    }

    public Map<String, String> getOrCreateSlice(int y) {
        String key = "y" + y;
        return slices.computeIfAbsent(key, k -> new LinkedHashMap<>());
    }

    public void setBlock(int y, int x, int z, String blockName) {
        getOrCreateSlice(y).put(coordKey(x, z), blockName);
    }

    public String getBlock(int y, int x, int z) {
        Map<String, String> slice = slices.get("y" + y);
        if (slice == null) {
            return null;
        }
        return slice.get(coordKey(x, z));
    }
}
