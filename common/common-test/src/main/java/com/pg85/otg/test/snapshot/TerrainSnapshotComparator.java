package com.pg85.otg.test.snapshot;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public class TerrainSnapshotComparator {

    public static final String SECTION_HEIGHTMAP = "heightmap";

    public static class ComparisonResult {
        public boolean identical;

        public int totalValues;

        public int totalDifferences;

        public Map<String, SectionDiff> sections;

        public ComparisonResult() {
            this.sections = new LinkedHashMap<>();
        }

        public double getDifferencePercentage() {
            if (totalValues == 0) {
                return 0.0;
            }
            return (totalDifferences * 100.0) / totalValues;
        }

        public String getSummary() {
            if (identical) {
                return String.format("Identical (%d values compared)", totalValues);
            }
            return String.format("%d differences out of %d values (%.2f%%)",
                    totalDifferences, totalValues, getDifferencePercentage());
        }
    }

    public static class SectionDiff {
        public String sectionName;

        public int totalValues;

        public int differences;

        public List<ValueDiff> diffs;

        public SectionDiff(String sectionName) {
            this.sectionName = sectionName;
            this.diffs = new ArrayList<>();
        }

        public double getDifferencePercentage() {
            if (totalValues == 0) {
                return 0.0;
            }
            return (differences * 100.0) / totalValues;
        }

        public void addDiff(String coord, String oldValue, String newValue) {
            diffs.add(new ValueDiff(coord, oldValue, newValue));
            differences++;
        }
    }

    public static class ValueDiff {
        public String coord;

        public String oldValue;

        public String newValue;

        public ValueDiff() {
        }

        public ValueDiff(String coord, String oldValue, String newValue) {
            this.coord = coord;
            this.oldValue = oldValue;
            this.newValue = newValue;
        }

        @Override
        public String toString() {
            return String.format("%s: %s -> %s", coord, oldValue, newValue);
        }
    }

    public ComparisonResult compare(SnapshotModel baseline, SnapshotModel current) {
        ComparisonResult result = new ComparisonResult();

        SectionDiff heightmapDiff = compareHeightmaps(baseline, current);
        if (heightmapDiff.totalValues > 0) {
            result.sections.put(SECTION_HEIGHTMAP, heightmapDiff);
            result.totalValues += heightmapDiff.totalValues;
            result.totalDifferences += heightmapDiff.differences;
        }

        Set<String> allSliceKeys = new HashSet<>();
        if (baseline.slices != null) {
            allSliceKeys.addAll(baseline.slices.keySet());
        }
        if (current.slices != null) {
            allSliceKeys.addAll(current.slices.keySet());
        }

        for (String sliceKey : allSliceKeys) {
            Map<String, String> baselineSlice = baseline.slices != null ? baseline.slices.get(sliceKey) : null;
            Map<String, String> currentSlice = current.slices != null ? current.slices.get(sliceKey) : null;

            SectionDiff sliceDiff = compareSlices(sliceKey, baselineSlice, currentSlice);
            if (sliceDiff.totalValues > 0) {
                result.sections.put(sliceKey, sliceDiff);
                result.totalValues += sliceDiff.totalValues;
                result.totalDifferences += sliceDiff.differences;
            }
        }

        result.identical = result.totalDifferences == 0;
        return result;
    }

    private SectionDiff compareHeightmaps(SnapshotModel baseline, SnapshotModel current) {
        SectionDiff diff = new SectionDiff(SECTION_HEIGHTMAP);

        Map<String, Integer> baselineData = getHeightmapData(baseline);
        Map<String, Integer> currentData = getHeightmapData(current);

        Set<String> allCoords = new HashSet<>();
        allCoords.addAll(baselineData.keySet());
        allCoords.addAll(currentData.keySet());

        diff.totalValues = allCoords.size();

        for (String coord : allCoords) {
            Integer baselineHeight = baselineData.get(coord);
            Integer currentHeight = currentData.get(coord);

            if (!Objects.equals(baselineHeight, currentHeight)) {
                String oldVal = baselineHeight != null ? baselineHeight.toString() : "null";
                String newVal = currentHeight != null ? currentHeight.toString() : "null";
                diff.addDiff(coord, oldVal, newVal);
            }
        }

        return diff;
    }

    private SectionDiff compareSlices(String sliceKey, Map<String, String> baseline, Map<String, String> current) {
        SectionDiff diff = new SectionDiff(sliceKey);

        Map<String, String> baselineData = baseline != null ? baseline : Map.of();
        Map<String, String> currentData = current != null ? current : Map.of();

        Set<String> allCoords = new HashSet<>();
        allCoords.addAll(baselineData.keySet());
        allCoords.addAll(currentData.keySet());

        diff.totalValues = allCoords.size();

        for (String coord : allCoords) {
            String baselineBlock = baselineData.get(coord);
            String currentBlock = currentData.get(coord);

            if (!Objects.equals(baselineBlock, currentBlock)) {
                String oldVal = baselineBlock != null ? baselineBlock : "null";
                String newVal = currentBlock != null ? currentBlock : "null";
                diff.addDiff(coord, oldVal, newVal);
            }
        }

        return diff;
    }

    private Map<String, Integer> getHeightmapData(SnapshotModel snapshot) {
        if (snapshot == null || snapshot.heightmap == null || snapshot.heightmap.data == null) {
            return Map.of();
        }
        return snapshot.heightmap.data;
    }
}
