package io.github.jmcjm.bte.client.editor.data;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntPredicate;
import java.util.stream.IntStream;

public class BiomeGroupParser {

    private static final Logger LOG = LoggerFactory.getLogger(BiomeGroupParser.class);

    private BiomeGroupParser() {}

    public static List<BiomeGroupData> parse(List<String> rawLines) {
        List<BiomeGroupData> groups = new ArrayList<>();

        for (String line : rawLines) {
            String trimmed = line.trim();
            if (!trimmed.startsWith("BiomeGroup(") || !trimmed.endsWith(")")) {
                continue;
            }

            String inner = trimmed.substring("BiomeGroup(".length(), trimmed.length() - 1);
            String[] args = inner.split(",");
            if (args.length < 3) {
                LOG.warn("Malformed BiomeGroup line (too few args): {}", trimmed);
                continue;
            }

            for (int i = 0; i < args.length; i++) {
                args[i] = args[i].trim();
            }

            String name = args[0];
            int generationDepth;
            int rarity;
            try {
                generationDepth = Integer.parseInt(args[1]);
                rarity = Integer.parseInt(args[2]);
            } catch (NumberFormatException e) {
                LOG.warn("Malformed BiomeGroup line (bad depth/rarity): {}", trimmed);
                continue;
            }

            double minTemp = 0.0;
            double maxTemp = 0.0;
            int biomeEndIndex = args.length;

            // Check if last 2 args are doubles (temperature range)
            if (args.length >= 5) {
                try {
                    double lastTwo = Double.parseDouble(args[args.length - 1]);
                    double lastOne = Double.parseDouble(args[args.length - 2]);
                    minTemp = lastOne;
                    maxTemp = lastTwo;
                    biomeEndIndex = args.length - 2;
                } catch (NumberFormatException ignored) {
                    // Not temps, all remaining args are biome names
                }
            }

            List<String> biomes = new ArrayList<>();
            for (int i = 3; i < biomeEndIndex; i++) {
                if (!args[i].isEmpty()) {
                    biomes.add(args[i]);
                }
            }

            BiomeGroupData group = new BiomeGroupData(name, generationDepth, rarity, biomes, minTemp, maxTemp);
            group.markSaved(trimmed);
            groups.add(group);
        }

        return groups;
    }

    static List<BiomeGroupData> parse(ConfigText file) {
        return parse(IntStream.range(0, file.size()).mapToObj(file::trimmed).toList());
    }

    /** Changes the lines of changed groups only. */
    static void write(ConfigText file, List<BiomeGroupData> groups) {
        List<Integer> free = new ArrayList<>();
        for (int i = 0; i < file.size(); i++) {
            String line = file.trimmed(i);
            if (line.startsWith("BiomeGroup(") && line.endsWith(")")) free.add(i);
        }
        int lastLine = free.isEmpty() ? file.size() - 1 : free.getLast();

        Map<BiomeGroupData, Integer> lineOf = new IdentityHashMap<>();
        for (BiomeGroupData group : groups) claimLine(lineOf, free, group, line -> file.trimmed(line).equals(group.getFileLine()));
        // The line may have been written anew since it was read; the name still tells which one it is.
        for (BiomeGroupData group : groups) {
            if (group.getFileLine() != null && !lineOf.containsKey(group)) {
                claimLine(lineOf, free, group, line -> nameOf(file.trimmed(line)).equals(group.getName()));
            }
        }

        List<Integer> removed = new ArrayList<>();
        for (BiomeGroupData group : groups) {
            if (!group.isDirty()) continue;
            Integer line = lineOf.get(group);
            if (group.isDeleted()) {
                if (line != null) removed.add(line);
            } else if (line != null) {
                file.replace(line, group.toConfigLine());
            } else {
                file.insert(++lastLine, group.toConfigLine());
            }
        }
        removed.sort(Comparator.reverseOrder());
        removed.forEach(line -> file.remove(line));
    }

    private static void claimLine(Map<BiomeGroupData, Integer> lineOf, List<Integer> free, BiomeGroupData group, IntPredicate isLine) {
        for (Integer line : free) {
            if (isLine.test(line)) {
                lineOf.put(group, line);
                free.remove(line);
                return;
            }
        }
    }

    private static String nameOf(String line) {
        return line.substring("BiomeGroup(".length(), line.length() - 1).split(",", 2)[0].trim();
    }
}
