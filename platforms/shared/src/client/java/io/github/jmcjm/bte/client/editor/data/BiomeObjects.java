package io.github.jmcjm.bte.client.editor.data;

import io.github.jmcjm.bte.config.ConfigFunction;
import io.github.jmcjm.bte.config.ErroredFunction;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.constants.settings.structure.CustomStructureType;
import io.github.jmcjm.bte.customobject.CustomObject;
import io.github.jmcjm.bte.customobject.bo4.BO4;
import io.github.jmcjm.bte.customobject.resource.CustomObjectResource;
import io.github.jmcjm.bte.customobject.resource.CustomStructureResource;
import io.github.jmcjm.bte.customobject.resource.IObjectNamingResource;
import io.github.jmcjm.bte.customobject.resource.IObjectNamingResource.NamedObject;
import io.github.jmcjm.bte.customobject.resource.SaplingResource;
import io.github.jmcjm.bte.customobject.resource.TreeResource;
import io.github.jmcjm.bte.customobject.structures.StructuredCustomObject;
import io.github.jmcjm.bte.util.helpers.StringHelper;
import io.github.jmcjm.bte.util.minecraft.SaplingType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

/** The custom objects that the resource lines of one biome name, and the edits that add and remove them. */
public final class BiomeObjects {

    /** The kinds of line that can name objects. */
    public enum Kind {
        CUSTOM_OBJECT("CustomObject", CustomObjectResource.class),
        TREE("Tree", TreeResource.class),
        SAPLING("Sapling", SaplingResource.class),
        CUSTOM_STRUCTURE("CustomStructure", CustomStructureResource.class);

        public final String function;
        private final Class<?> resource;

        Kind(String function, Class<?> resource) {
            this.function = function;
            this.resource = resource;
        }

        public boolean hasChance() { return this != CUSTOM_OBJECT; }

        static Kind of(ConfigFunction<?> function, String name) {
            for (Kind kind : values()) {
                if (kind.resource.isInstance(function) || name.trim().equalsIgnoreCase(kind.function)) return kind;
            }
            return null;
        }
    }

    /**
     * A line that names objects.
     *
     * @param error  why BTE cannot read the line, or null
     * @param unused why BTE reads the line but does not use it, or null
     */
    public record Line(ResourceEntry entry, Kind kind, String title, List<NamedObject> objects, String error, String unused) {}

    /** A line an object can be added to; entry is null for a new line, which starts as template. */
    public record Target(ResourceEntry entry, String template, String title) {}

    /** The entries after an edit and the line it changed or added. */
    public record Addition(List<ResourceEntry> entries, ResourceEntry changed, String error) {}

    private BiomeObjects() {}

    public static List<Line> read(List<ResourceEntry> entries, BiomeLineParser parser) {
        List<Line> lines = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            ResourceEntry entry = entries.get(i);
            if (entry.isDeleted()) continue;
            ConfigFunction<BiomeSettings> function = parser.parseObjectLine(entry);
            if (function == null) continue;
            Kind kind = Kind.of(function, entry.getFunctionName());
            if (function instanceof ErroredFunction<?> errored) {
                lines.add(new Line(entry, kind, kind.function, List.of(), errored.error, null));
            } else {
                String unused = whyUnused(function, entries.subList(i + 1, entries.size()), parser);
                lines.add(new Line(entry, kind, title(kind, function), ((IObjectNamingResource) function).getNamedObjects(), null, unused));
            }
        }
        return lines;
    }

    private static String title(Kind kind, ConfigFunction<?> function) {
        if (function instanceof TreeResource tree) {
            return kind.function + ", " + tree.getFrequency() + (tree.getFrequency() == 1 ? " try" : " tries");
        }
        if (function instanceof SaplingResource sapling) {
            return kind.function + ", " + (sapling.saplingType == SaplingType.Custom && sapling.saplingMaterial != null
                ? sapling.saplingMaterial.getName() : sapling.saplingType);
        }
        return kind.function;
    }

    private static String whyUnused(ConfigFunction<?> function, List<ResourceEntry> later, BiomeLineParser parser) {
        if (function instanceof SaplingResource sapling) {
            return anyParsed(later, parser, f -> f instanceof SaplingResource other && sameSapling(sapling, other))
                ? "Not used: a later Sapling line is for the same sapling" : null;
        }
        if (function instanceof CustomStructureResource && parser.structureType() == CustomStructureType.BO3) {
            return anyParsed(later, parser, f -> f instanceof CustomStructureResource)
                ? "Not used: with BO3 structures OTG takes only the last CustomStructure line" : null;
        }
        return null;
    }

    /**
     * Whether the chance of this kind only says yes or no: with BO4 structures 0 lets the branches of a structure enter
     * the biome, more lets it start there, and Frequency in the BO4 says how often.
     */
    public static boolean isStartSwitch(Kind kind, BiomeLineParser parser) {
        return kind == Kind.CUSTOM_STRUCTURE && parser.structureType() == CustomStructureType.BO4;
    }

    /** For a kind whose chance is a start switch, see CustomStructurePlotter. */
    public static boolean startsHere(NamedObject object) {
        return Math.round(object.chance()) > 0;
    }

    private static boolean anyParsed(List<ResourceEntry> entries, BiomeLineParser parser, Predicate<ConfigFunction<?>> test) {
        return entries.stream().anyMatch(e -> !e.isDeleted() && test.test(parser.parse(e.getLine())));
    }

    private static boolean sameSapling(SaplingResource a, SaplingResource b) {
        if (a.saplingType != b.saplingType) return false;
        return a.saplingType != SaplingType.Custom || a.wideTrunk == b.wideTrunk && a.saplingMaterial.equals(b.saplingMaterial);
    }

    /** Why BTE will never place this object from such a line, or null if it can. */
    public static String misfit(Kind kind, CustomObject object, CustomStructureType structureType) {
        if (kind == Kind.CUSTOM_STRUCTURE) {
            if (!(object instanceof StructuredCustomObject)) return "Only a BO3 or a BO4 can be a structure";
            boolean bo4 = object instanceof BO4;
            return bo4 == (structureType == CustomStructureType.BO4) ? null
                : "The preset has CustomStructureType: " + structureType + ", so OTG skips a " + (bo4 ? "BO4" : "BO3") + " here";
        }
        if (object instanceof BO4) return "OTG places a BO4 only from a CustomStructure line";
        if (kind == Kind.SAPLING && !object.canSpawnAsTree()) return "Only an object with Tree: true grows from a sapling";
        return null;
    }

    /** Takes one object with its chance out of its line, and the line with the last one. */
    public static List<ResourceEntry> remove(List<ResourceEntry> entries, Line line, NamedObject object) {
        if (line.objects().size() == 1) return ResourceEntry.without(entries, line.entry());
        List<ResourceEntry> result = new ArrayList<>(entries);
        String text = line.entry().getLine();
        List<String> arguments = arguments(text);
        arguments.subList(object.argument(), object.argument() + object.argumentCount()).clear();
        if (object.argument() == 0) arguments.set(0, arguments.get(0).stripLeading());
        result.set(entries.indexOf(line.entry()), line.entry().withLine(withArguments(text, arguments)));
        return result;
    }

    /** The lines an object can be added to with this kind, the best one first. */
    public static List<Target> targets(List<ResourceEntry> entries, Kind kind, BiomeLineParser parser) {
        List<Line> lines = read(entries, parser).stream()
            .filter(line -> line.kind() == kind && line.error() == null && line.unused() == null).toList();
        List<Target> existing = lines.stream().map(line -> new Target(line.entry(), null, line.entry().getLine())).toList();

        List<Target> targets = new ArrayList<>();
        switch (kind) {
            case CUSTOM_OBJECT, TREE -> targets.add(new Target(null, kind == Kind.TREE ? "Tree(1)" : "CustomObject()", "New line"));
            case CUSTOM_STRUCTURE -> {
                // A second line would switch the first one off, see whyUnused.
                if (existing.isEmpty() || parser.structureType() != CustomStructureType.BO3) {
                    targets.add(new Target(null, "CustomStructure()", "New line"));
                }
            }
            case SAPLING -> {
                targets.addAll(existing);
                List<SaplingType> taken = lines.stream()
                    .map(line -> ((SaplingResource) parser.parse(line.entry().getLine())).saplingType).toList();
                Arrays.stream(SaplingType.values())
                    .filter(type -> type != SaplingType.Custom && !taken.contains(type))
                    .forEach(type -> targets.add(new Target(null, "Sapling(" + type.name() + ")", "New line for " + type.name())));
                return targets;
            }
        }
        targets.addAll(existing);
        return targets;
    }

    /**
     * Adds an object to a line or as a new line.
     *
     * @param chance in percent; ignored for CustomObject
     * @param tries  frequency of a new Tree line; ignored otherwise
     */
    public static Addition add(List<ResourceEntry> entries, Kind kind, Target target, String name, String chance, String tries,
                               BiomeLineParser parser) {
        String line;
        int position;
        if (target.entry() != null) {
            line = target.entry().getLine();
            List<NamedObject> objects = ((IObjectNamingResource) parser.parse(line)).getNamedObjects();
            // BTE goes through the objects in order and stops at the first that hits, so nothing gets a turn after 100%.
            NamedObject before = isStartSwitch(kind, parser) ? null : objects.stream().filter(o -> o.chance() != null && o.chance() >= 100).findFirst().orElse(null);
            position = before != null ? before.argument()
                : objects.isEmpty() ? 0 : objects.getLast().argument() + objects.getLast().argumentCount();
        } else {
            line = kind == Kind.TREE ? "Tree(" + tries.trim() + ")" : target.template();
            position = arguments(line).size();
        }

        List<String> arguments = arguments(line);
        boolean spaced = arguments.size() > 1 && arguments.get(1).startsWith(" ");
        String space = spaced ? " " : "";
        arguments.add(position, (position > 0 ? space : "") + name);
        if (kind.hasChance()) arguments.add(position + 1, space + chance.trim());
        if (position == 0 && spaced) {
            int next = kind.hasChance() ? 2 : 1;
            arguments.set(next, " " + arguments.get(next).stripLeading());
        }
        String changedLine = withArguments(line, arguments);

        String error = check(changedLine, kind, name, chance, tries, target.entry() == null, position, parser);
        if (error != null) return new Addition(entries, null, error);

        List<ResourceEntry> result = new ArrayList<>(entries);
        ResourceEntry changed;
        if (target.entry() != null) {
            changed = target.entry().withLine(changedLine);
            result.set(entries.indexOf(target.entry()), changed);
        } else {
            changed = ResourceEntry.added(changedLine);
            result.add(newLineIndex(entries, kind, parser), changed);
        }
        return new Addition(result, changed, null);
    }

    /** Reads the new line back: only what BTE understands as it was meant may be added. */
    private static String check(String line, Kind kind, String name, String chance, String tries, boolean newLine, int position,
                                BiomeLineParser parser) {
        if (kind == Kind.TREE && newLine && !isNumber(tries, 1, 100, true)) return "Tries must be a whole number from 1 to 100";
        if (kind.hasChance() && !isNumber(chance, isStartSwitch(kind, parser) ? 0 : kind == Kind.CUSTOM_STRUCTURE ? 0.000001 : 1, 100, kind == Kind.TREE)) {
            return switch (kind) {
                case TREE -> "The chance must be a whole number from 1 to 100";
                case SAPLING -> "The chance must be from 1 to 100";
                default -> "The chance must be above 0 and up to 100";
            };
        }
        boolean understood = parser.parse(line) instanceof IObjectNamingResource resource && resource.getNamedObjects().stream()
            .anyMatch(o -> o.argument() == position && o.name().equals(name));
        return understood ? null : "OTG cannot read this name in a " + kind.function + " line";
    }

    private static boolean isNumber(String text, double min, double max, boolean whole) {
        try {
            double value = whole ? Integer.parseInt(text.trim()) : Double.parseDouble(text.trim());
            return value >= min && value <= max;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** After the last line of the same kind, or else after the last resource, but before the Sapling lines. */
    private static int newLineIndex(List<ResourceEntry> entries, Kind kind, BiomeLineParser parser) {
        int sameKind = -1, resource = -1;
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).isDeleted()) continue;
            ConfigFunction<BiomeSettings> function = parser.parse(entries.get(i).getLine());
            if (function == null) continue;
            Kind other = Kind.of(function, entries.get(i).getFunctionName());
            if (other == kind) sameKind = i;
            if (other != Kind.SAPLING || kind == Kind.SAPLING) resource = i;
        }
        return (sameKind >= 0 ? sameKind : resource) + 1;
    }

    private static List<String> arguments(String line) {
        return new ArrayList<>(StringHelper.splitArguments(line.substring(line.indexOf('(') + 1, line.length() - 1)));
    }

    private static String withArguments(String line, List<String> arguments) {
        return line.substring(0, line.indexOf('(') + 1) + String.join(",", arguments) + line.charAt(line.length() - 1);
    }
}
