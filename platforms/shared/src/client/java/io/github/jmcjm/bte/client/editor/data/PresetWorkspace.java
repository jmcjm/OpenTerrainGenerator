package io.github.jmcjm.bte.client.editor.data;

import io.github.jmcjm.bte.client.editor.data.BiomeFileScanner.BiomeEntry;
import io.github.jmcjm.bte.client.editor.data.GroupOverrideStore.GroupPropertyOverride;
import io.github.jmcjm.bte.client.editor.data.GroupOverrideStore.Source;
import io.github.jmcjm.bte.constants.Constants;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;

/**
 * A DimensionPreset that is open in the editor, with all edits that are not saved yet. Nothing here writes a file but
 * {@link #save()} and the three operations on whole biomes.
 */
public final class PresetWorkspace {

    private static final Logger LOG = LoggerFactory.getLogger(PresetWorkspace.class);

    public enum Part { SETTINGS, BIOMES, GROUPS }

    /**
     * What Save would write for a part of the preset; {@code name} is that of the biome or group. Without a name it is the
     * number of other biomes that get a new value from their groups.
     */
    public record Change(Part part, String name, int settings, int lines) {}

    public record Failure(String file, String reason) {}

    /**
     * A group value that was written, and what BTE made of it on the reload; null before that. BTE can have a form of its
     * own, or limits that the editor does not know. As long as both are the same, there is nothing to write.
     */
    private record WrittenValue(String value, @Nullable String afterReload) {}

    private final Path folder;
    private final Path configFile;
    private final Map<String, PropertyDefinition> biomeDefinitions = PropertyExtractor.extractBiomeDefinitions();
    private final List<PropertyValue> settings;
    private final List<BiomeGroupData> groups;
    private List<BiomeGroupData> savedGroups;
    private GroupOverrideStore values;
    private GroupOverrideStore savedValues;
    /** Why .btstudio.json could not be read, or null. */
    private final String valuesProblem;

    private List<BiomeEntry> biomes;
    private final Map<Path, BiomeDocument> documents = new LinkedHashMap<>();
    /** The settings of the biome files as they are, for the biomes that were looked at. */
    private final Map<Path, Map<String, String>> valuesInFiles = new HashMap<>();
    /** By file and setting. */
    private final Map<Path, Map<String, WrittenValue>> writtenValues = new HashMap<>();
    /** Biome files that did not get their group values because they could not be written. */
    private final Set<Path> failedFiles = new HashSet<>();
    private final Runnable reloader;
    private boolean needsReload;

    /** @param reloader makes BTE read the presets again */
    public PresetWorkspace(Path folder, Runnable reloader) throws IOException {
        this.folder = folder;
        this.reloader = reloader;
        this.configFile = configFile(folder);
        ConfigText config = ConfigText.read(configFile);
        settings = properties(config.settings(), PropertyExtractor.extractPresetDefinitions());
        groups = new ArrayList<>(BiomeGroupParser.parse(config));
        savedGroups = copy(groups);
        GroupOverrideStore store = GroupOverrideStore.empty();
        String problem = null;
        try {
            store = GroupOverrideStore.load(folder);
        } catch (IOException e) {
            LOG.warn("Could not read the group values of {}", folder, e);
            problem = reason(e);
        }
        values = store;
        savedValues = store.copy();
        valuesProblem = problem;
        biomes = BiomeFileScanner.scan(folder);
    }

    static Path configFile(Path folder) {
        Path legacy = folder.resolve(Constants.LEGACY_WORLD_CONFIG_FILE);
        Path current = folder.resolve(Constants.DIMENSION_PRESET_CONFIG_FILE);
        return !Files.exists(current) && Files.exists(legacy) ? legacy : current;
    }

    private static List<PropertyValue> properties(Map<String, String> written, Map<String, PropertyDefinition> definitions) {
        // The game ignores the case of the names.
        Map<String, PropertyDefinition> byName = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        byName.putAll(definitions);
        Map<String, PropertyValue> properties = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        List<PropertyValue> inOrder = new ArrayList<>();
        written.forEach((name, value) -> {
            PropertyDefinition definition = byName.getOrDefault(name,
                new PropertyDefinition(name, PropertyType.STRING, PropertyCategory.UNCATEGORIZED, value, null, null, null, null));
            PropertyValue property = new PropertyValue(definition, value);
            PropertyValue earlier = properties.put(name, property);
            inOrder.remove(earlier);
            inOrder.add(property);
        });
        definitions.values().stream().filter(definition -> !properties.containsKey(definition.name()))
            .forEach(definition -> inOrder.add(new PropertyValue(definition, definition.defaultValue())));
        return sorted(inOrder, definitions);
    }

    /** In the order of BTE, in which related settings stand together; unknown ones come last. */
    private static List<PropertyValue> sorted(List<PropertyValue> properties, Map<String, PropertyDefinition> definitions) {
        List<PropertyDefinition> order = List.copyOf(definitions.values());
        Map<PropertyDefinition, Integer> place = new IdentityHashMap<>();
        for (int i = 0; i < order.size(); i++) place.put(order.get(i), i);
        return properties.stream().sorted(Comparator.comparing(property -> place.getOrDefault(property.getDefinition(), order.size()))).toList();
    }

    private static List<BiomeGroupData> copy(List<BiomeGroupData> groups) {
        return groups.stream().map(BiomeGroupData::copy).toList();
    }

    public Path getFolder() { return folder; }
    public List<PropertyValue> getSettings() { return settings; }
    public Map<String, PropertyDefinition> getBiomeDefinitions() { return biomeDefinitions; }
    public String getValuesProblem() { return valuesProblem; }

    // Groups

    public List<BiomeGroupData> getGroups() {
        return groups.stream().filter(group -> !group.isDeleted()).toList();
    }

    public List<BiomeGroupData> groupsOf(String biome) {
        return groupsOf(groups, biome);
    }

    private static List<BiomeGroupData> groupsOf(List<BiomeGroupData> groups, String biome) {
        return groups.stream().filter(group -> !group.isDeleted() && group.getBiomes().contains(biome)).toList();
    }

    public BiomeGroupData addGroup(String name) {
        BiomeGroupData group = new BiomeGroupData(name, 0, 100, List.of(), 0.0, 0.0);
        groups.add(group);
        return group;
    }

    public void deleteGroup(BiomeGroupData group) {
        group.setDeleted(true);
        values.removeGroup(group.getName());
    }

    /** The values that a group sets for its biomes. Entries without the override flag have no effect and are not in it. */
    public Map<String, GroupPropertyOverride> getGroupValues(BiomeGroupData group) {
        Map<String, GroupPropertyOverride> result = new LinkedHashMap<>(values.ofGroup(group.getName()));
        result.values().removeIf(value -> !value.override());
        return result;
    }

    /** @param value null takes it out */
    public void setGroupValue(BiomeGroupData group, String setting, GroupPropertyOverride value) {
        values.setGroupValue(group.getName(), setting, value);
    }

    // Biomes

    public List<BiomeEntry> getBiomes() { return biomes; }

    /** The biome with its unsaved edits, or as it is on disk when it has none. */
    public BiomeDocument open(BiomeEntry biome) throws IOException {
        BiomeDocument document = documents.get(biome.path());
        if (document == null || !isChanged(document)) {
            document = read(biome);
            documents.put(biome.path(), document);
        }
        return document;
    }

    /** The biome if it has unsaved edits, or null. */
    BiomeDocument changedDocument(BiomeEntry biome) {
        BiomeDocument document = documents.get(biome.path());
        return document != null && isChanged(document) ? document : null;
    }

    private BiomeDocument read(BiomeEntry biome) throws IOException {
        ConfigLoader.LoadResult loaded = ConfigLoader.load(biome.path(), biomeDefinitions);
        return new BiomeDocument(biome, sorted(loaded.properties(), biomeDefinitions), new ArrayList<>(loaded.resourceQueueLines().stream().map(ResourceEntry::new).toList()));
    }

    /** What the setting is and where that comes from, with a remark when the file does not have the value of the group yet. */
    public OverrideResolver.Resolved resolve(BiomeDocument biome, PropertyValue property) {
        PropertyDefinition definition = property.getDefinition();
        OverrideResolver.Resolved resolved = resolve(definition, biome.getName(), property.getValue());
        boolean isWaiting = resolved.source() != Source.OWN && !property.isDirty() && isRuleSaved(definition, biome.getName())
            && differs(definition, biome.getBiome().path(), resolved.value(), property.getValue());
        return isWaiting ? resolved.waiting(property.getValue()) : resolved;
    }

    private OverrideResolver.Resolved resolve(PropertyDefinition definition, String biome, String own) {
        return OverrideResolver.resolve(definition, own, groupsOf(biome), values, values.ofBiome(biome, definition.name()));
    }

    /** Whether the groups and choices that decide about the setting are on disk as they are in the editor. */
    private boolean isRuleSaved(PropertyDefinition definition, String biome) {
        return OverrideResolver.rule(definition, groupsOf(groups, biome), values, values.ofBiome(biome, definition.name()))
            .equals(OverrideResolver.rule(definition, groupsOf(savedGroups, biome), savedValues, savedValues.ofBiome(biome, definition.name())));
    }

    /** Whether Save has to write the value of the group into the file. */
    private boolean differs(PropertyDefinition definition, Path file, String groupValue, String fileValue) {
        return !definition.isSame(groupValue, fileValue)
            && !new WrittenValue(groupValue, fileValue).equals(writtenValues.getOrDefault(file, Map.of()).get(definition.name()));
    }

    public void setSource(BiomeDocument biome, PropertyDefinition definition, Source source) {
        // Only what differs from the usual place is written down, so the file stays small and older editors agree with it.
        Source usual = OverrideResolver.usualSource(definition, groupsOf(biome.getName()), values);
        values.setSource(biome.getName(), definition.name(), source == usual ? null : source);
    }

    /** With the values of the groups, where they are not the same already. */
    private List<PropertyValue> withGroupValues(BiomeDocument biome) {
        return biome.getProperties().stream().map(property -> {
            PropertyValue result = property.copy();
            String value = resolve(property.getDefinition(), biome.getName(), property.getValue()).value();
            if (!property.getDefinition().isSame(value, property.getValue())) result.setValue(value);
            return result;
        }).toList();
    }

    /** The values that the screen shows. */
    private List<PropertyValue> shownProperties(BiomeDocument biome) {
        return biome.getProperties().stream().map(property -> {
            PropertyValue result = property.copy();
            OverrideResolver.Resolved resolved = resolve(biome, property);
            if (resolved.inFile() == null) result.setValue(resolved.value());
            return result;
        }).toList();
    }

    /** The lines of the biome file with the values that the screen shows. */
    public List<String> editedLines(BiomeDocument biome) throws IOException {
        return ConfigWriter.linesWithResources(Files.readAllLines(biome.getBiome().path()), shownProperties(biome), biome.getResources());
    }

    public BiomeEntry createBiome(String name) throws IOException {
        Path file = newBiomeFile(name);
        ConfigWriter.createFromDefaults(file, biomeDefinitions);
        return rescan(file);
    }

    /** The copy is what the screen shows: with the edits of the source that are not saved yet. */
    public BiomeEntry cloneBiome(BiomeDocument source, String name) throws IOException {
        Path file = newBiomeFile(name);
        Files.copy(source.getBiome().path(), file);
        if (isChanged(source)) ConfigWriter.saveWithResources(file, shownProperties(source), source.getResources());
        return rescan(file);
    }

    private Path newBiomeFile(String name) throws IOException {
        Path file = BiomeFileScanner.getBiomesDirectory(folder).resolve(name + ".bc");
        if (Files.exists(file)) throw new FileAlreadyExistsException(file.toString());
        Files.createDirectories(file.getParent());
        return file;
    }

    private BiomeEntry rescan(Path file) {
        biomes = BiomeFileScanner.scan(folder);
        return biomes.stream().filter(biome -> biome.path().equals(file)).findFirst().orElseThrow();
    }

    public void deleteBiome(BiomeEntry biome) throws IOException {
        Files.deleteIfExists(biome.path());
        documents.remove(biome.path());
        valuesInFiles.remove(biome.path());
        writtenValues.remove(biome.path());
        failedFiles.remove(biome.path());
        values.removeBiome(biome.name());
        // Like the file it goes at once, or a later biome with this name would get its choices.
        GroupOverrideStore withoutBiome = savedValues.copy();
        withoutBiome.removeBiome(biome.name());
        if (!withoutBiome.isSameAs(savedValues)) {
            try {
                withoutBiome.save(folder, savedValues);
                savedValues = withoutBiome;
            } catch (IOException e) {
                LOG.error("Could not take {} out of the group values", biome.name(), e);
            }
        }
        biomes = BiomeFileScanner.scan(folder);
    }

    // Unsaved changes

    public boolean isChanged(BiomeDocument biome) {
        return changedSettings(biome) > 0 || biome.hasChangedResources();
    }

    private int changedSettings(BiomeDocument biome) {
        String name = biome.getName();
        return (int) biome.getProperties().stream().filter(property -> {
            String setting = property.getDefinition().name();
            return values.ofBiome(name, setting) != savedValues.ofBiome(name, setting)
                || property.isDirty() && resolve(property.getDefinition(), name, property.getValue()).source() != Source.GROUP;
        }).count();
    }

    /** What is not saved yet, in the order of the tabs, and how many biome files Save changes because of their groups. */
    public record Unsaved(List<Change> changes, int biomesToFollow) {}

    /** Looks at every biome of every group, which takes a while in a large preset. */
    public Unsaved unsaved() {
        Map<Path, Set<String>> needed = neededValues();
        return new Unsaved(changes(needed), countBiomesToFollow(needed));
    }

    public List<Change> changes() {
        return changes(neededValues());
    }

    private List<Change> changes(Map<Path, Set<String>> needed) {
        List<Change> changes = new ArrayList<>();
        int changedSettings = (int) settings.stream().filter(PropertyValue::isDirty).count();
        if (changedSettings > 0) changes.add(new Change(Part.SETTINGS, "", changedSettings, 0));
        for (BiomeDocument biome : documents.values()) {
            if (isChanged(biome)) changes.add(new Change(Part.BIOMES, biome.getName(), changedSettings(biome), biome.changedLines()));
        }
        // Choices without an open biome, and values without a group: something could not be written.
        for (String biome : savedValues.differentBiomes(values)) {
            if (changes.stream().noneMatch(change -> change.part() == Part.BIOMES && change.name().equals(biome))) changes.add(new Change(Part.BIOMES, biome, 1, 0));
        }
        Set<String> named = new HashSet<>();
        for (BiomeGroupData group : groups) {
            if (group.isDeleted() && group.getFileLine() == null) continue;
            named.add(group.getName());
            int changedValues = changedValues(group.getName());
            if (group.isDirty() || changedValues > 0) changes.add(new Change(Part.GROUPS, group.getName(), changedValues, group.isDirty() ? 1 : 0));
        }
        for (String group : savedValues.differentGroups(values)) {
            if (named.add(group)) changes.add(new Change(Part.GROUPS, group, changedValues(group), 0));
        }
        boolean isEdited = !failedFiles.isEmpty() || needed.entrySet().stream().anyMatch(entry -> {
            String biome = nameOf(entry.getKey());
            return entry.getValue().stream().anyMatch(name -> !isRuleSaved(biomeDefinitions.get(name), biome));
        });
        Set<Path> followers = new HashSet<>(needed.keySet());
        followers.addAll(failedFiles);
        followers.removeIf(file -> documents.containsKey(file) && isChanged(documents.get(file)));
        if (!followers.isEmpty() && (isEdited || !changes.isEmpty())) changes.add(new Change(Part.GROUPS, "", followers.size(), 0));
        return changes;
    }

    private int changedValues(String group) {
        Map<String, GroupPropertyOverride> now = values.ofGroup(group);
        Map<String, GroupPropertyOverride> before = savedValues.ofGroup(group);
        return (int) Stream.concat(now.keySet().stream(), before.keySet().stream()).distinct()
            .filter(setting -> !Objects.equals(now.get(setting), before.get(setting))).count();
    }

    /**
     * How many biome files Save changes because of their groups. There can be some without any edit: earlier versions of the
     * editor wrote a new group value only into the biomes that were saved after it.
     */
    public int countBiomesToFollow() {
        return countBiomesToFollow(neededValues());
    }

    private int countBiomesToFollow(Map<Path, Set<String>> needed) {
        Set<Path> files = new HashSet<>(needed.keySet());
        files.addAll(failedFiles);
        return files.size();
    }

    /** Writes everything that changed. What could not be written stays unsaved and is in the result. */
    public List<Failure> save() {
        List<Failure> failures = new ArrayList<>();
        // Somebody may have edited the files since they were read.
        valuesInFiles.clear();
        Map<Path, Set<String>> needed = neededValues();
        saveConfig(failures);
        saveValues(failures);
        // A biome waits for the groups and values that are not on disk yet.
        needed.forEach((file, names) -> names.removeIf(name -> !isRuleSaved(biomeDefinitions.get(name), nameOf(file))));
        needed.values().removeIf(Set::isEmpty);

        failedFiles.clear();
        Set<Path> done = new HashSet<>();
        for (BiomeDocument document : List.copyOf(documents.values())) {
            if (!isUnsaved(document)) continue;
            List<PropertyValue> writable = withGroupValues(document).stream()
                .filter(property -> isRuleSaved(property.getDefinition(), document.getName())).toList();
            Path file = document.getBiome().path();
            done.add(file);
            if (!saveBiome(document, writable, failures) && needed.containsKey(file)) failedFiles.add(file);
        }
        needed.forEach((file, names) -> {
            if (done.contains(file)) return;
            try {
                if (saveGroupValues(file, names, failures)) return;
            } catch (IOException e) {
                failures.add(failure(file, e));
            }
            failedFiles.add(file);
        });
        needsReload = true;
        // A reload can write the biome files anew, and lines that could not be saved would no longer find their place.
        if (documents.values().stream().noneMatch(BiomeDocument::hasChangedResources)) reload();
        return failures;
    }

    /** Lets BTE read the preset again. */
    private void reload() {
        // Whatever else changed the file since then is not the work of the reload.
        writtenValues.forEach((file, written) -> {
            Map<String, String> before = readValues(file);
            written.entrySet().removeIf(entry -> entry.getValue().afterReload() == null && !entry.getValue().value().equals(before.get(entry.getKey())));
        });
        reloader.run();
        needsReload = false;
        valuesInFiles.clear();
        writtenValues.forEach(this::rememberReloaded);
        documents.replaceAll((file, document) -> {
            try {
                return document.withLinesOfFile();
            } catch (IOException e) {
                LOG.error("Could not read {}", file, e);
                return document;
            }
        });
    }

    private void rememberReloaded(Path file, Map<String, WrittenValue> written) {
        String biome = nameOf(file);
        written.values().removeIf(value -> value.afterReload() == null && biome.isEmpty());
        if (written.values().stream().allMatch(value -> value.afterReload() != null)) return;
        Map<String, String> after = readValues(file);
        for (String name : List.copyOf(written.keySet())) {
            if (written.get(name).afterReload() != null) continue;
            PropertyDefinition definition = biomeDefinitions.get(name);
            String text = after.get(name);
            if (text == null || !isRuleSaved(definition, biome)) written.remove(name);
            else written.put(name, new WrittenValue(resolve(definition, biome, text).value(), text));
        }
    }

    /** Call it when the unsaved edits are given up: BTE gets what an earlier Save wrote. */
    public void close() {
        if (needsReload) reload();
    }

    private boolean saveGroupValues(Path file, Set<String> names, List<Failure> failures) throws IOException {
        BiomeDocument document = read(new BiomeEntry(nameOf(file), file));
        return saveBiome(document, withGroupValues(document).stream().filter(property -> names.contains(property.getDefinition().name())).toList(), failures);
    }

    /** A choice between own and group value counts as saved with .btstudio.json, but the biome file has to follow. */
    private boolean isUnsaved(BiomeDocument document) {
        return document.hasChangedResources() || document.getProperties().stream().anyMatch(PropertyValue::isDirty);
    }

    private boolean saveConfig(List<Failure> failures) {
        List<PropertyValue> changed = settings.stream().filter(PropertyValue::isDirty).toList();
        if (changed.isEmpty() && groups.stream().noneMatch(BiomeGroupData::isDirty)) return true;
        try {
            ConfigText config = ConfigText.read(configFile);
            Map<String, String> changes = new LinkedHashMap<>();
            changed.forEach(property -> changes.put(property.getDefinition().name(), property.getValue()));
            config.set(changes);
            BiomeGroupParser.write(config, groups);
            config.write(configFile);
        } catch (IOException e) {
            failures.add(failure(configFile, e));
            return false;
        }
        changed.forEach(PropertyValue::clearDirty);
        groups.stream().filter(BiomeGroupData::isDirty).forEach(group -> group.markSaved(group.toConfigLine()));
        groups.removeIf(BiomeGroupData::isDeleted);
        savedGroups = copy(groups);
        return true;
    }

    private boolean saveValues(List<Failure> failures) {
        if (values.isSameAs(savedValues)) return true;
        try {
            values.save(folder, savedValues);
        } catch (IOException e) {
            failures.add(failure(folder.resolve(".otg-editor.json"), e));
            return false;
        }
        savedValues = values.copy();
        return true;
    }

    private boolean saveBiome(BiomeDocument document, List<PropertyValue> resolved, List<Failure> failures) {
        Path file = document.getBiome().path();
        try {
            ConfigWriter.saveWithResources(file, resolved, document.getResources());
            documents.replace(file, document.withLinesOfFile());
            valuesInFiles.remove(file);
        } catch (IOException e) {
            failures.add(failure(file, e));
            return false;
        }
        Map<String, String> written = new HashMap<>();
        resolved.forEach(property -> written.put(property.getDefinition().name(), property.getValue()));
        for (PropertyValue property : document.getProperties()) {
            if (!written.containsKey(property.getDefinition().name())) continue;
            property.setValue(written.get(property.getDefinition().name()));
            property.clearDirty();
            if (resolve(property.getDefinition(), document.getName(), property.getValue()).source() != Source.OWN) {
                writtenValues.computeIfAbsent(file, key -> new HashMap<>()).put(property.getDefinition().name(), new WrittenValue(property.getValue(), null));
            }
        }
        return true;
    }

    private String nameOf(Path file) {
        return biomes.stream().filter(biome -> biome.path().equals(file)).map(BiomeEntry::name).findFirst().orElse("");
    }

    /** The settings for which each biome file has another value than its groups give it. */
    private Map<Path, Set<String>> neededValues() {
        Map<Path, Set<String>> needed = new LinkedHashMap<>();
        for (BiomeEntry biome : biomes) {
            Set<String> names = new LinkedHashSet<>();
            groupsOf(biome.name()).forEach(group -> names.addAll(values.ofGroup(group.getName()).keySet()));
            for (String name : names) {
                PropertyDefinition definition = biomeDefinitions.get(name);
                if (definition == null || resolve(definition, biome.name(), "").source() == Source.OWN) continue;
                Map<String, String> file = valuesInFiles.get(biome.path());
                if (file == null) {
                    file = readValues(biome.path());
                    if (!file.isEmpty()) valuesInFiles.put(biome.path(), file);
                }
                // Whoever cannot read it now does not get an edit into it either, and hears of that.
                boolean isNeeded = file.isEmpty() ? !isRuleSaved(definition, biome.name()) || failedFiles.contains(biome.path())
                    : isNeeded(definition, biome, file.getOrDefault(name, definition.defaultValue()));
                if (isNeeded) needed.computeIfAbsent(biome.path(), key -> new LinkedHashSet<>()).add(name);
            }
        }
        return needed;
    }

    private boolean isNeeded(PropertyDefinition definition, BiomeEntry biome, String fileValue) {
        return differs(definition, biome.path(), resolve(definition, biome.name(), fileValue).value(), fileValue);
    }

    private Map<String, String> readValues(Path file) {
        Map<String, String> read = new HashMap<>();
        try {
            // One char per byte is enough to find the names, and faster.
            for (String line : Files.readAllLines(file, StandardCharsets.ISO_8859_1)) {
                String key = ConfigLoader.propertyKey(line.trim());
                if (key != null && biomeDefinitions.containsKey(key)) {
                    String value = line.substring(line.indexOf(':') + 1).trim();
                    read.put(key, new String(value.getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8));
                }
            }
        } catch (IOException e) {
            LOG.warn("Could not read {}", file, e);
        }
        return read;
    }

    private Failure failure(Path file, IOException e) {
        LOG.error("Could not save {}", file, e);
        return new Failure(folder.relativize(file).toString(), reason(e));
    }

    private static String reason(IOException e) {
        if (e instanceof NoSuchFileException missing && missing.getReason() == null) return "the file was moved or deleted";
        if (e instanceof AccessDeniedException) return "no permission to write";
        return e instanceof FileSystemException system && system.getReason() != null ? system.getReason()
            : e.getMessage() != null ? e.getMessage() : e.toString();
    }
}
