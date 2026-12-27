package io.github.jmcjm.bte.presets;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import io.github.jmcjm.bte.config.io.FileSettingsReader;
import io.github.jmcjm.bte.config.io.RawSettingValue;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.loader.DimensionPresetConfigLoader;
import io.github.jmcjm.bte.util.DimensionNameUtils;
import io.github.jmcjm.bte.util.biome.BTEBiomeResourceLocation;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.function.Function;
import java.util.jar.JarOutputStream;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.CRC32;
import java.util.zip.CheckedInputStream;

/**
 * Makes the jars that {@link PresetUnpacker} reads, for the in-game editor. {@code tools/worldpacker} is the same for the
 * command line: both have the same rules, and both are tested with {@code tools/worldpacker/testdata/cases.json}.
 */
public final class PresetPacker {
    /** Belong to the game, a loader or BTE itself, or are words of Java: NeoForge uses the id as the name of a Java module. */
    private static final Set<String> RESERVED_IDS = Set.of(("minecraft java fabricloader fabric neoforge forge bukkit mojang spigot paper otg otg_default"
            + " abstract assert boolean break byte case catch char class const continue default do double else enum extends false final"
            + " finally float for goto if implements import instanceof int interface long native new null package private protected"
            + " public return short static strictfp super switch synchronized this throw throws transient true try void volatile while").split(" "));
    private static final Set<String> RESERVED_NAMESPACES = Set.of("", "minecraft", "otg_default");
    /** The WorldPresets of BTE. Its own files always win over those of a jar. */
    private static final Set<String> BTE_WORLD_PRESETS = Set.of("default.yaml", "example 4.yaml");
    private static final Pattern JAR_VERSION = Pattern.compile("[0-9]+(\\.[0-9]+){1,2}");
    private static final ObjectMapper YAML_MAPPER = new ObjectMapper(new YAMLFactory());
    private static final ObjectMapper JSON_MAPPER = new ObjectMapper().enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    /** Far above any file of a real preset. */
    private static final long MAX_FILE_BYTES = 512L << 20;

    private PresetPacker() {
    }

    /** What is wrong with the presets or the details. The editor has a text for each {@code key}, which gets the {@code args}. */
    public static final class PackException extends Exception {
        public final String key;
        public final Object[] args;

        PackException(String key, Object... args) {
            super(key + " " + Arrays.toString(args));
            this.key = key;
            this.args = args;
        }
    }

    /**
     * A DimensionPreset folder or a WorldPreset file.
     *
     * @param version   MajorVersion and MinorVersion, or null when it has none
     * @param namespace of the biome ids, empty for a WorldPreset
     * @param needs     the folder names of the DimensionPresets that a WorldPreset uses
     * @param files     the files on the disk by their path in the jar
     */
    public record Preset(boolean isWorldPreset, String fileName, Path config, String displayName, String author, String description,
                         int[] version, String namespace, Set<String> needs, Map<String, Path> files) {
        public String versionText() {
            return this.version == null ? null : this.version[0] + "." + this.version[1];
        }
    }

    /** What the author enters. An empty text or null means: take it from the presets. */
    public record Details(String name, String version, String id, String author, Path logo, Collection<Path> languages) {
    }

    public record Metadata(String id, String name, String version, String author, String description) {
        public String fileName() {
            return this.id + "-" + this.version + ".jar";
        }
    }

    public static boolean belongsToBTE(Path preset) {
        String name = preset.getFileName().toString();
        return name.equalsIgnoreCase(Constants.DEFAULT_PRESET_NAME) || BTE_WORLD_PRESETS.contains(name.toLowerCase(Locale.ROOT));
    }

    /** @param path a preset folder or a WorldPreset file */
    public static Preset read(Path path) throws PackException, IOException {
        Path absolute = path.toAbsolutePath().normalize();
        if (absolute.getFileName() == null) {
            throw new PackException("no_preset", path);
        }
        if (belongsToBTE(absolute)) {
            throw new PackException("belongs_to_otg", absolute.getFileName());
        }
        checkFileName(absolute);
        return Files.isDirectory(absolute) ? readDimensionPreset(absolute) : readWorldPreset(absolute);
    }

    private static Preset readDimensionPreset(Path folder) throws PackException, IOException {
        String folderName = folder.getFileName().toString();
        File config = DimensionPresetConfigLoader.getPresetConfigFile(folder);
        if (config == null) {
            throw new PackException("no_config", folder);
        }
        JsonNode settings = readConfig(false, folderName, readSmallFile(config.toPath()));
        // ShortPresetName is the old name of RegistryName and wins when BTE loads the preset too.
        String registryName = text(settings, settings.has("shortpresetname") ? "shortpresetname" : "registryname");
        if (registryName.isEmpty() || registryName.equalsIgnoreCase("default")) {
            registryName = folderName;
        }
        String namespace = BTEBiomeResourceLocation.stringToPath(registryName);
        if (RESERVED_NAMESPACES.contains(namespace)) {
            throw new PackException("registry_name", registryName, folderName);
        }
        return new Preset(false, folderName, config.toPath(), or(text(settings, "displayname"), folderName), text(settings, "author"),
                text(settings, "description"), version(false, folderName, settings), namespace, Set.of(), collectFiles(folder));
    }

    private static Preset readWorldPreset(Path file) throws PackException, IOException {
        // BTE only reads files with the ending in lower case.
        String fileName = file.getFileName().toString();
        int dot = fileName.lastIndexOf('.') + 1;
        fileName = fileName.substring(0, dot) + fileName.substring(dot).toLowerCase(Locale.ROOT);
        JsonNode yaml = readConfig(true, fileName, readSmallFile(file));
        String displayName = text(yaml, "DisplayName");
        if (displayName.isEmpty()) {
            throw new PackException("no_display_name", fileName);
        }
        Set<String> needs = yaml.findValuesAsText("PresetFolderName").stream().map(String::strip)
                .filter(name -> !name.isEmpty() && !name.equals("null")).collect(Collectors.toCollection(LinkedHashSet::new));
        // The YAML comes first, see PackedPresets.
        Map<String, Path> files = new LinkedHashMap<>();
        files.put("resources/" + Constants.WORLD_PRESETS_FOLDER + "/" + fileName, file);
        Path banner = PresetBanner.of(file, true);
        if (Files.isRegularFile(banner)) {
            checkSize(banner, MAX_FILE_BYTES);
            files.put(bannerInJar(fileName), banner);
        }
        return new Preset(true, fileName, file, displayName, "", text(yaml, "Description"), version(true, fileName, yaml), "", needs, files);
    }

    private static String bannerInJar(String worldPreset) {
        return "resources/" + Constants.WORLD_PRESETS_FOLDER + "/" + PresetBanner.JAR_FOLDER + "/" + PresetBanner.nameInJar(worldPreset);
    }

    /** Reads a config the way BTE does. BTE ignores the case of the keys of a DimensionPreset; they are in lower case here. */
    private static JsonNode readConfig(boolean isWorldPreset, String name, byte[] content) throws PackException {
        String text = new String(content, StandardCharsets.UTF_8);
        if (!isWorldPreset) {
            ObjectNode settings = JSON_MAPPER.createObjectNode();
            for (RawSettingValue setting : FileSettingsReader.read(name, null, text.lines().toList()).getRawSettings()) {
                if (setting.getType() == RawSettingValue.ValueType.PLAIN_SETTING) {
                    String[] parts = setting.getRawValue().split(":", 2);
                    settings.put(parts[0].trim().toLowerCase(Locale.ROOT), parts[1].trim());
                }
            }
            return settings;
        }
        try {
            JsonNode yaml = YAML_MAPPER.readTree(text);
            if (yaml.isObject()) {
                return yaml;
            }
        } catch (JsonProcessingException e) {
            throw new PackException("invalid_yaml", name, e.getOriginalMessage());
        }
        throw new PackException("invalid_yaml", name, "");
    }

    private static String text(JsonNode yaml, String key) {
        return yaml.hasNonNull(key) ? yaml.get(key).asText().strip() : "";
    }

    private static String versionKey(boolean isWorldPreset, String key) {
        return isWorldPreset ? key : key.toLowerCase(Locale.ROOT);
    }

    private static int[] version(boolean isWorldPreset, String preset, JsonNode config) throws PackException {
        String major = text(config, versionKey(isWorldPreset, "MajorVersion"));
        String minor = text(config, versionKey(isWorldPreset, "MinorVersion"));
        return major.isEmpty() && minor.isEmpty() ? null
                : new int[] { number(preset, "MajorVersion", major), number(preset, "MinorVersion", minor) };
    }

    private static int number(String preset, String name, String value) throws PackException {
        if (value.isEmpty()) {
            return 0;
        }
        try {
            if (value.matches("[0-9]+")) {
                return Integer.parseInt(value);
            }
        } catch (NumberFormatException e) {
            // too large
        }
        throw new PackException("version_number", name, value, preset);
    }

    /**
     * The config of the preset with another version. Everything but the version stays as it is, byte by byte.
     *
     * @throws PackException also when BTE would not read the new version, or anything else differently: then the author
     *                       has to change the file
     */
    public static byte[] withVersion(Preset preset, int major, int minor) throws PackException, IOException {
        byte[] content = readSmallFile(preset.config());
        // Keeps every byte, also those that are not UTF-8.
        String text = new String(content, StandardCharsets.ISO_8859_1);
        text = withSetting(preset.isWorldPreset(), text, "MajorVersion", major, "(?:DisplayName|RegistryName|ShortPresetName)");
        text = withSetting(preset.isWorldPreset(), text, "MinorVersion", minor, "MajorVersion");
        byte[] changed = text.getBytes(StandardCharsets.ISO_8859_1);
        try {
            JsonNode before = readConfig(preset.isWorldPreset(), preset.fileName(), content);
            JsonNode after = readConfig(preset.isWorldPreset(), preset.fileName(), changed);
            if (Arrays.equals(version(preset.isWorldPreset(), preset.fileName(), after), new int[] { major, minor })
                    && withoutVersion(preset, before).equals(withoutVersion(preset, after))) {
                return changed;
            }
        } catch (PackException e) {
            // The same as a wrong version
        }
        throw new PackException("write_version", preset.config().getFileName(), major, minor);
    }

    private static JsonNode withoutVersion(Preset preset, JsonNode config) {
        return ((ObjectNode) config.deepCopy()).remove(List.of(versionKey(preset.isWorldPreset(), "MajorVersion"), versionKey(preset.isWorldPreset(), "MinorVersion")));
    }

    /** @param previous the setting to put a new line after; without one it goes to the end */
    private static String withSetting(boolean isWorldPreset, String text, String key, int value, String previous) {
        // BTE uses the last one when there are several.
        MatchResult line = settingLine(isWorldPreset, key).matcher(text).results().reduce((first, second) -> second).orElse(null);
        if (line != null) {
            String start = text.substring(0, line.end(1));
            return start + (start.endsWith(":") ? " " : "") + value + text.substring(line.end());
        }
        Matcher anyLineEnd = Pattern.compile("\\r\\n|\\r|\\n").matcher(text);
        String lineEnd = anyLineEnd.find() ? anyLineEnd.group() : "\n";
        Matcher previousLine = Pattern.compile(settingLine(isWorldPreset, previous).pattern() + "[^\\r\\n]*(?:\\r\\n|\\r|\\n)?").matcher(text);
        int position = previousLine.find() ? previousLine.end() : text.length();
        String before = text.substring(0, position);
        return before + (before.isEmpty() || before.endsWith("\n") || before.endsWith("\r") ? "" : lineEnd) + key + ": " + value + lineEnd + text.substring(position);
    }

    /** Group 1 goes up to the number. A line in YAML starts at the margin, or it belongs to something else. */
    private static Pattern settingLine(boolean isWorldPreset, String key) {
        String start = "(?<![^\\r\\n])";
        return Pattern.compile(isWorldPreset
                ? "((?:" + start + "|(?<=^\u00EF\u00BB\u00BF))[\"']?" + key + "[\"']?[ \\t]*:[ \\t]*[\"']?)[0-9]*"
                : "(?i)(" + start + "[ \\t]*" + key + "[ \\t]*:[ \\t]*)[0-9]*");
    }

    /** A config or a language file. BTE skips a jar with a larger config. */
    private static byte[] readSmallFile(Path file) throws PackException, IOException {
        checkSize(file, PresetUnpacker.MAX_CONFIG_BYTES);
        return Files.readAllBytes(file);
    }

    private static void checkSize(Path file, long maxBytes) throws PackException, IOException {
        if (Files.size(file) > maxBytes) {
            throw new PackException("too_large", file.getFileName(), maxBytes >> 20);
        }
    }

    private static Map<String, Path> collectFiles(Path folder) throws PackException, IOException {
        // The folder itself may be a link.
        Path root = folder.toRealPath();
        Map<String, Path> files = new TreeMap<>();
        try (Stream<Path> paths = Files.walk(root)) {
            for (Path path : paths.filter(path -> !Files.isDirectory(path) || Files.isSymbolicLink(path)).toList()) {
                Path relative = root.relativize(path);
                boolean isHidden = Stream.iterate(relative, part -> part != null, Path::getParent).map(part -> part.getFileName().toString().toLowerCase(Locale.ROOT))
                        .anyMatch(name -> name.startsWith(".") || name.equals("thumbs.db") || name.equals("desktop.ini"));
                if (isHidden) {
                    continue;
                }
                if (Files.isDirectory(path)) {
                    throw new PackException("linked_folder", path);
                }
                checkSize(path, MAX_FILE_BYTES);
                List<String> names = new ArrayList<>();
                for (Path part : relative) {
                    checkFileName(part);
                    names.add(part.toString());
                }
                files.put("resources/" + Constants.DIMENSION_PRESETS_FOLDER + "/" + folder.getFileName() + "/" + String.join("/", names), path);
            }
        }
        return files;
    }

    private static void checkFileName(Path path) throws PackException {
        String name = path.getFileName().toString();
        if (name.contains("\\") || PresetUnpacker.UNSAFE_NAME.matcher(name).matches()) {
            throw new PackException("file_name", name);
        }
    }

    /** Checks presets and details, and completes the details from the presets. */
    public static Metadata describe(List<Preset> presets, Details details) throws PackException {
        if (presets.isEmpty()) {
            throw new PackException("no_preset", "");
        }
        List<Preset> dimensions = presets.stream().filter(preset -> !preset.isWorldPreset()).toList();
        List<Preset> worlds = presets.stream().filter(Preset::isWorldPreset).toList();
        for (Preset preset : presets) {
            if (preset.version() == null) {
                throw new PackException("no_version", preset.fileName());
            }
        }
        checkDifferent("same_folder", dimensions, Preset::fileName);
        checkDifferent("same_registry_name", dimensions, Preset::namespace);
        checkDifferent("same_file", worlds, Preset::fileName);
        checkDifferent("same_display_name", worlds, preset -> DimensionNameUtils.worldTypeId(preset.displayName()));

        String name = or(details.name(), "").strip();
        String version = or(details.version(), "").strip();
        String id = or(details.id(), "").strip();
        String description = "";
        Preset only = dimensions.size() == 1 ? dimensions.getFirst() : dimensions.isEmpty() && worlds.size() == 1 ? worlds.getFirst() : null;
        if (only != null) {
            name = or(name, only.displayName());
            version = or(version, only.versionText());
            id = or(id, or(only.namespace(), only.displayName()));
            description = only.description();
        }
        if (name.isEmpty()) {
            throw new PackException("no_name");
        }
        if (version.isEmpty()) {
            throw new PackException("no_jar_version");
        }
        // Fabric reads each number as an int.
        if (!JAR_VERSION.matcher(version).matches() || Stream.of(version.split("\\.")).anyMatch(part -> new BigInteger(part).bitLength() > 31)) {
            throw new PackException("jar_version", version);
        }

        id = or(id, name);
        // The strictest of the three loaders wants a letter first, then letters, digits and underscores.
        String jarId = BTEBiomeResourceLocation.stringToPath(id).replaceAll("[^a-z0-9_]", "_").replaceFirst("^(?=[^a-z])(?=.)", "p");
        if (jarId.length() < 2 || jarId.length() > 64) {
            throw new PackException("id_length", id);
        }
        if (RESERVED_IDS.contains(jarId)) {
            throw new PackException("id_reserved", jarId);
        }

        String author = or(or(details.author(), "").strip(),
                dimensions.stream().map(Preset::author).filter(text -> !text.isEmpty()).distinct().collect(Collectors.joining(", ")));
        description = or(description, "Presets for OpenTerrainGenerator: "
                + Stream.concat(dimensions.stream(), worlds.stream()).map(Preset::displayName).collect(Collectors.joining(", ")));
        return new Metadata(jarId, printable(name), version, printable(or(author, "Unknown")), printable(description));
    }

    private static void checkDifferent(String error, List<Preset> presets, Function<Preset, String> key) throws PackException {
        Map<String, Preset> seen = new HashMap<>();
        for (Preset preset : presets) {
            Preset other = seen.put(key.apply(preset).toLowerCase(Locale.ROOT), preset);
            if (other != null) {
                throw new PackException(error, other.fileName(), preset.fileName());
            }
        }
    }

    /** The DimensionPresets that WorldPresets in the list need and that players have to get elsewhere. */
    public static Set<String> missing(List<Preset> presets) {
        Set<String> missing = presets.stream().flatMap(preset -> preset.needs().stream()).collect(Collectors.toCollection(LinkedHashSet::new));
        missing.remove(Constants.DEFAULT_PRESET_NAME);
        presets.stream().filter(preset -> !preset.isWorldPreset()).map(Preset::fileName).forEach(missing::remove);
        return missing;
    }

    /** A preset that players who have the last jar would not get, and the lowest version that they would get. */
    public record Outdated(Preset preset, int major, int minor) {
    }

    /** @param unreadableJars the names of newer jars that could not be compared */
    public record Comparison(List<Outdated> outdated, List<String> unreadableJars) {
    }

    /** Compares the presets with the last jar with this id in the folder: changed ones need a higher version than there. */
    public static Comparison compareWithLastJar(List<Preset> presets, Metadata metadata, Path jarFolder) throws IOException {
        List<Outdated> outdated = new ArrayList<>();
        List<String> unreadable = new ArrayList<>();
        for (Path file : jarsNewestFirst(metadata.id(), jarFolder)) {
            PackedPresets last;
            try {
                last = PackedPresets.read(file, presets);
            } catch (IOException | RuntimeException | PackException e) {
                unreadable.add(file.getFileName().toString());
                continue;
            }
            for (Preset preset : presets) {
                int[] packed = last.versions().get(preset);
                if (packed != null && Arrays.compare(preset.version(), packed) <= 0 && !last.hasSameFiles(preset)) {
                    outdated.add(new Outdated(preset, packed[0], Math.addExact(packed[1], 1)));
                }
            }
            break;
        }
        return new Comparison(outdated, unreadable);
    }

    private static List<Path> jarsNewestFirst(String id, Path folder) throws IOException {
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        Pattern name = Pattern.compile(Pattern.quote(id) + "-[0-9.]+\\.jar");
        Map<Path, FileTime> times = new HashMap<>();
        try (Stream<Path> files = Files.list(folder)) {
            for (Path file : files.filter(file -> name.matcher(file.getFileName().toString()).matches()).toList()) {
                times.put(file, Files.getLastModifiedTime(file));
            }
        }
        return times.entrySet().stream().sorted(Map.Entry.<Path, FileTime>comparingByValue().reversed()).map(Map.Entry::getKey).toList();
    }

    /** What a jar has of the presets. */
    private record PackedPresets(Map<String, Long> checksums, Map<Preset, int[]> versions) {
        static PackedPresets read(Path file, List<Preset> presets) throws IOException, PackException {
            try (JarFile jar = new JarFile(file.toFile())) {
                Map<Preset, int[]> versions = new HashMap<>();
                for (Preset preset : presets) {
                    JarEntry config = preset.isWorldPreset() ? jar.getJarEntry(preset.files().keySet().iterator().next())
                            : jar.getJarEntry(folder(preset) + Constants.DIMENSION_PRESET_CONFIG_FILE);
                    if (config == null && !preset.isWorldPreset()) {
                        config = jar.getJarEntry(folder(preset) + Constants.LEGACY_WORLD_CONFIG_FILE);
                    }
                    if (config != null) {
                        JsonNode settings = readConfig(preset.isWorldPreset(), config.getName(), PresetUnpacker.readConfig(jar, config));
                        int[] version = version(preset.isWorldPreset(), config.getName(), settings);
                        versions.put(preset, version == null ? new int[2] : version);
                    }
                }
                return new PackedPresets(jar.stream().collect(Collectors.toMap(JarEntry::getName, JarEntry::getCrc)), versions);
            }
        }

        private static String folder(Preset preset) {
            return "resources/" + Constants.DIMENSION_PRESETS_FOLDER + "/" + preset.fileName() + "/";
        }

        boolean hasSameFiles(Preset preset) throws IOException {
            for (var file : preset.files().entrySet()) {
                CRC32 checksum = new CRC32();
                try (var in = new CheckedInputStream(Files.newInputStream(file.getValue()), checksum)) {
                    in.transferTo(OutputStream.nullOutputStream());
                }
                if (!Long.valueOf(checksum.getValue()).equals(this.checksums.get(file.getKey()))) {
                    return false;
                }
            }
            // For files that are gone.
            return preset.isWorldPreset() ? !this.checksums.containsKey(bannerInJar(preset.fileName())) || preset.files().containsKey(bannerInJar(preset.fileName()))
                    : this.checksums.keySet().stream().filter(name -> name.startsWith(folder(preset))).count() == preset.files().size();
        }
    }

    /** Writes the jar, replacing the target. An error leaves the target as it was. */
    public static void pack(List<Preset> presets, Details details, Path target) throws PackException, IOException {
        Metadata metadata = describe(presets, details);
        Map<String, Path> files = new TreeMap<>();
        presets.forEach(preset -> files.putAll(preset.files()));
        for (Path language : details.languages()) {
            checkLanguageFile(language);
            files.put("assets/" + metadata.id() + "/lang/" + language.getFileName().toString().toLowerCase(Locale.ROOT), language);
        }
        if (details.logo() != null) {
            checkSize(details.logo(), MAX_FILE_BYTES);
            files.put("logo.png", details.logo());
        }

        Files.createDirectories(target.toAbsolutePath().getParent());
        Path unfinished = target.resolveSibling(target.getFileName() + ".tmp");
        try {
            try (JarOutputStream jar = new JarOutputStream(Files.newOutputStream(unfinished))) {
                for (var file : loaderFiles(metadata, details.logo() != null).entrySet()) {
                    startEntry(jar, file.getKey());
                    jar.write(file.getValue());
                }
                for (var file : files.entrySet()) {
                    startEntry(jar, file.getKey());
                    if (file.getKey().startsWith("assets/")) {
                        jar.write(readLanguageFile(file.getValue()));
                    } else {
                        Files.copy(file.getValue(), jar);
                    }
                }
            }
            Files.move(unfinished, target, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(unfinished);
        }
    }

    public static void checkLanguageFile(Path file) throws PackException, IOException {
        JsonNode json;
        try {
            json = JSON_MAPPER.readTree(readLanguageFile(file));
        } catch (JsonProcessingException e) {
            throw new PackException("language_file", file.getFileName());
        }
        if (!json.isObject() || json.properties().stream().anyMatch(entry -> !entry.getValue().isTextual())) {
            throw new PackException("language_file", file.getFileName());
        }
    }

    /** Some editors on Windows put a byte order mark in front, which not every reader of a language file skips. */
    private static byte[] readLanguageFile(Path file) throws PackException, IOException {
        byte[] content = readSmallFile(file);
        return content.length >= 3 && content[0] == (byte) 0xEF && content[1] == (byte) 0xBB && content[2] == (byte) 0xBF
                ? Arrays.copyOfRange(content, 3, content.length) : content;
    }

    private static void startEntry(JarOutputStream jar, String name) throws IOException {
        JarEntry entry = new JarEntry(name);
        // The same presets give the same jar at any time.
        entry.setTimeLocal(LocalDateTime.of(2000, 1, 1, 0, 0));
        jar.putNextEntry(entry);
    }

    /**
     * What Fabric, NeoForge and Paper need to accept the jar. BTE unpacks presets since 0.5; the "-" lets Fabric accept
     * test versions such as 0.5-dev1 too. Paper cannot ask for a version.
     */
    private static Map<String, byte[]> loaderFiles(Metadata metadata, boolean hasLogo) throws IOException {
        String id = quote(metadata.id());
        String version = quote(metadata.version());
        String name = quote(metadata.name());
        String author = quote(metadata.author());
        String description = quote(metadata.description());
        String mainClass = "otgpreset." + metadata.id() + ".PresetPlugin";

        Map<String, String> texts = new LinkedHashMap<>();
        texts.put("META-INF/MANIFEST.MF", "Manifest-Version: 1.0\n");
        texts.put("fabric.mod.json", """
                {
                  "schemaVersion": 1,
                  "id": %s,
                  "version": %s,
                  "name": %s,
                  "description": %s,
                  "authors": [
                    %s
                  ],%s
                  "environment": "*",
                  "depends": {
                    "otg": ">=0.5-"
                  }
                }""".formatted(id, version, name, description, author, hasLogo ? "\n  \"icon\": \"logo.png\"," : ""));
        texts.put("META-INF/neoforge.mods.toml", """
                modLoader = "javafml"
                loaderVersion = "[1,)"
                license = "See the description of the preset"

                [[mods]]
                modId = %s
                version = %s
                displayName = %s
                authors = %s
                description = %s
                %s
                [[dependencies.%s]]
                modId = "otg"
                type = "required"
                versionRange = "[0.5,)"
                ordering = "NONE"
                side = "BOTH"
                """.formatted(id, version, name, author, description, hasLogo ? "logoFile = \"logo.png\"\n" : "", metadata.id()));
        texts.put("paper-plugin.yml", """
                name: %s
                version: %s
                main: %s
                api-version: "1.21"
                description: %s
                authors: [%s]
                dependencies:
                  server:
                    OpenTerrainGenerator:
                      load: BEFORE
                      required: true
                      join-classpath: false
                """.formatted(id, version, mainClass, description, author));

        Map<String, byte[]> files = new LinkedHashMap<>();
        texts.forEach((path, text) -> files.put(path, text.getBytes(StandardCharsets.UTF_8)));
        files.put(mainClass.replace('.', '/') + ".class", paperPlugin(mainClass));
        return files;
    }

    /** Leaves out control characters and noncharacters, which not all of the three formats can have. */
    private static String printable(String text) {
        StringBuilder printable = new StringBuilder();
        text.codePoints().filter(c -> !Character.isISOControl(c) && (c & 0xFFFE) != 0xFFFE).forEach(printable::appendCodePoint);
        return printable.toString();
    }

    /** A JSON string, which TOML and YAML read the same way. */
    private static String quote(String text) {
        return '"' + text.replace("\\", "\\\\").replace("\"", "\\\"") + '"';
    }

    /**
     * The class file of {@code public class PresetPlugin extends JavaPlugin {}}, because Paper loads no plugin without a
     * main class. Its package has the id of the jar: two mods cannot share a package on NeoForge.
     */
    private static byte[] paperPlugin(String className) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeInt(0xCAFEBABE);
        out.writeInt(65); // Java 21
        out.writeShort(10); // constants 1 to 9
        for (String text : new String[] { className.replace('.', '/'), "org/bukkit/plugin/java/JavaPlugin", "<init>", "()V", "Code" }) {
            out.writeByte(1);
            out.writeUTF(text);
        }
        out.write(new byte[] { 7, 0, 1, 7, 0, 2 }); // 6 and 7: this class and its parent
        out.write(new byte[] { 12, 0, 3, 0, 4, 10, 0, 7, 0, 8 }); // 8 and 9: the constructor of the parent
        out.write(new byte[] { 0, 0x21, 0, 6, 0, 7, 0, 0, 0, 0 }); // public class, no interfaces and fields
        out.write(new byte[] { 0, 1, 0, 1, 0, 3, 0, 4, 0, 1, 0, 5, 0, 0, 0, 17, 0, 1, 0, 1 }); // public constructor
        out.write(new byte[] { 0, 0, 0, 5, 0x2A, (byte) 0xB7, 0, 9, (byte) 0xB1, 0, 0, 0, 0, 0, 0 }); // super(); return;
        return bytes.toByteArray();
    }

    private static String or(String value, String fallback) {
        return value == null || value.isEmpty() ? fallback : value;
    }
}
