package io.github.jmcjm.bte.client.editor.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

/**
 * .btstudio.json, which only the editor reads: the values that biome groups set for their biomes, and for each biome
 * where a setting takes its value from when it is not the usual place.
 */
public final class GroupOverrideStore {

    private static final String FILE_NAME = ".otg-editor.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /**
     * @param override without it the entry has no effect
     * @param merge    the value of a list goes behind that of the biome
     * @param opv      OverrideParentValues: the values of other groups do not count
     */
    public record GroupPropertyOverride(String value, boolean override, boolean merge, boolean opv) {}

    /** Where a setting of a biome takes its value from. */
    public enum Source { OWN, GROUP, BOTH }

    private final Map<String, Map<String, GroupPropertyOverride>> groups;
    private final Map<String, Map<String, Source>> biomes;

    private GroupOverrideStore(Map<String, Map<String, GroupPropertyOverride>> groups, Map<String, Map<String, Source>> biomes) {
        this.groups = groups;
        this.biomes = biomes;
    }

    static GroupOverrideStore empty() {
        return new GroupOverrideStore(new LinkedHashMap<>(), new LinkedHashMap<>());
    }

    /** @throws IOException also when the file is damaged; it must not be written anew then */
    static GroupOverrideStore load(Path presetFolder) throws IOException {
        JsonObject root = read(presetFolder);
        try {
            return new GroupOverrideStore(
                entries(root, "groups", json -> GSON.fromJson(json, GroupPropertyOverride.class)),
                entries(root, "biomes", json -> source(json.getAsString())));
        } catch (RuntimeException e) {
            throw damaged(e);
        }
    }

    GroupOverrideStore copy() {
        return new GroupOverrideStore(copy(groups), copy(biomes));
    }

    private static <V> Map<String, Map<String, V>> copy(Map<String, Map<String, V>> entries) {
        Map<String, Map<String, V>> copy = new LinkedHashMap<>();
        entries.forEach((name, values) -> copy.put(name, new LinkedHashMap<>(values)));
        return copy;
    }

    Map<String, GroupPropertyOverride> ofGroup(String group) {
        return groups.getOrDefault(group, Map.of());
    }

    Source ofBiome(String biome, String setting) {
        return biomes.getOrDefault(biome, Map.of()).get(setting);
    }

    Set<String> chosenSettings(String biome) {
        return biomes.getOrDefault(biome, Map.of()).keySet();
    }

    /** @param value null takes the entry out */
    void setGroupValue(String group, String setting, GroupPropertyOverride value) {
        set(groups, group, setting, value);
    }

    /** @param source null for the usual place */
    void setSource(String biome, String setting, Source source) {
        set(biomes, biome, setting, source);
    }

    void removeGroup(String group) {
        groups.remove(group);
    }

    void removeBiome(String biome) {
        biomes.remove(biome);
    }

    private static <V> void set(Map<String, Map<String, V>> entries, String name, String setting, V value) {
        if (value != null) {
            entries.computeIfAbsent(name, key -> new LinkedHashMap<>()).put(setting, value);
        } else if (entries.containsKey(name)) {
            entries.get(name).remove(setting);
            if (entries.get(name).isEmpty()) entries.remove(name);
        }
    }

    Set<String> differentGroups(GroupOverrideStore other) { return different(groups, other.groups); }
    Set<String> differentBiomes(GroupOverrideStore other) { return different(biomes, other.biomes); }

    private static <V> Set<String> different(Map<String, V> first, Map<String, V> second) {
        Set<String> names = new LinkedHashSet<>(first.keySet());
        names.addAll(second.keySet());
        names.removeIf(name -> Objects.equals(first.get(name), second.get(name)));
        return names;
    }

    boolean isSameAs(GroupOverrideStore other) {
        return groups.equals(other.groups) && biomes.equals(other.biomes);
    }

    /** Writes what is different from {@code saved}; everything else in the file stays. */
    void save(Path presetFolder, GroupOverrideStore saved) throws IOException {
        JsonObject root = read(presetFolder);
        try {
            update(root, "groups", groups, saved.groups, GSON::toJsonTree);
            update(root, "biomes", biomes, saved.biomes, source -> GSON.toJsonTree(source.name().toLowerCase(Locale.ROOT)));
        } catch (RuntimeException e) {
            throw damaged(e);
        }
        ConfigWriter.writeReplacing(presetFolder.resolve(FILE_NAME), GSON.toJson(root).getBytes(StandardCharsets.UTF_8));
    }

    private static <V> void update(JsonObject root, String member, Map<String, Map<String, V>> now, Map<String, Map<String, V>> saved,
                                   Function<V, JsonElement> toJson) {
        if (now.equals(saved)) return;
        JsonObject all = child(root, member);
        Set<String> names = new LinkedHashSet<>(saved.keySet());
        names.addAll(now.keySet());
        for (String name : names) {
            Map<String, V> before = saved.getOrDefault(name, Map.of());
            Map<String, V> after = now.getOrDefault(name, Map.of());
            if (before.equals(after)) continue;
            JsonObject entries = child(all, name);
            before.keySet().stream().filter(setting -> !after.containsKey(setting)).forEach(entries::remove);
            after.forEach((setting, value) -> {
                if (!Objects.equals(value, before.get(setting))) entries.add(setting, toJson.apply(value));
            });
            if (entries.isEmpty()) all.remove(name);
        }
        if (all.isEmpty() && !member.equals("groups")) root.remove(member);
    }

    private static JsonObject child(JsonObject parent, String name) {
        if (!parent.has(name) || parent.get(name).isJsonNull()) parent.add(name, new JsonObject());
        return parent.getAsJsonObject(name);
    }

    private static <V> Map<String, Map<String, V>> entries(JsonObject root, String member, Function<JsonElement, V> fromJson) {
        Map<String, Map<String, V>> result = new LinkedHashMap<>();
        if (!root.has(member) || root.get(member).isJsonNull()) return result;
        for (var name : root.getAsJsonObject(member).entrySet()) {
            for (var setting : name.getValue().getAsJsonObject().entrySet()) {
                V value = fromJson.apply(setting.getValue());
                if (value != null) result.computeIfAbsent(name.getKey(), key -> new LinkedHashMap<>()).put(setting.getKey(), value);
            }
        }
        return result;
    }

    private static Source source(String name) {
        for (Source source : Source.values()) {
            if (source.name().equalsIgnoreCase(name)) return source;
        }
        return null;
    }

    private static JsonObject read(Path presetFolder) throws IOException {
        Path file = presetFolder.resolve(FILE_NAME);
        if (!Files.exists(file)) return new JsonObject();
        try {
            JsonObject root = GSON.fromJson(Files.readString(file), JsonObject.class);
            return root != null ? root : new JsonObject();
        } catch (JsonParseException e) {
            throw damaged(e);
        }
    }

    private static IOException damaged(RuntimeException cause) {
        return new IOException(FILE_NAME + " is damaged: " + cause.getMessage(), cause);
    }
}
