package io.github.jmcjm.bte.presets;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import io.github.jmcjm.bte.config.io.FileSettingsReader;
import io.github.jmcjm.bte.config.io.SettingsMap;
import io.github.jmcjm.bte.config.settings.preset.DimensionPresetInfo;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.interfaces.ILogger;
import io.github.jmcjm.bte.loader.DimensionPresetConfigLoader;
import io.github.jmcjm.bte.util.logging.LogCategory;

import java.io.EOFException;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.CRC32;
import java.util.zip.CheckedInputStream;
import java.util.zip.ZipException;

/**
 * Copies the presets in BTE's own jar and in the preset jars of other authors to the BTE folder, from
 * {@code resources/DimensionPresets/<preset>/} and {@code resources/WorldPresets/<file>}.
 *
 * <p>Each DimensionPreset and each WorldPreset is decided on its own, by its MajorVersion and then its MinorVersion: it
 * is written when it is not installed or newer than the installed one. An installed WorldPreset without a version was
 * made by the player and stays, see {@link #isNewer} for the exception.
 *
 * <p>No problem with a jar is thrown to the caller; each one is logged and leaves the installed presets usable.
 */
public final class PresetUnpacker {
    private static final String RESOURCES = "resources/";
    private static final String STAGING_FOLDER = ".unpacking";
    /** Configs are read into memory at every start. Real ones have a few dozen kilobytes. */
    static final int MAX_CONFIG_BYTES = 1 << 20;
    /** Windows cannot have these names, or drops the end of them and so turns them into another name. */
    static final Pattern UNSAFE_NAME = Pattern.compile(
            "|.*[. ]|.*[<>:\"|?*\\x00-\\x1f].*|(con|prn|aux|nul|com\\d|lpt\\d)(\\..*)?", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final ObjectMapper YAML_MAPPER = new ObjectMapper(new YAMLFactory());

    private final Path bteRootFolder;
    private final ILogger logger;
    private boolean defaultPresetWritten;

    public PresetUnpacker(Path bteRootFolder, ILogger logger) {
        this.bteRootFolder = bteRootFolder;
        this.logger = logger;
    }

    private record Version(int major, int minor) implements Comparable<Version> {
        static Version of(SettingsMap config) {
            return new Version(config.getSetting(DimensionPresetInfo.MAJOR_VERSION), config.getSetting(DimensionPresetInfo.MINOR_VERSION));
        }

        /** The version of a WorldPreset, or null when it has none. */
        static Version of(byte[] worldPreset) throws IOException {
            JsonNode yaml = YAML_MAPPER.readTree(worldPreset);
            return yaml.hasNonNull("MajorVersion") || yaml.hasNonNull("MinorVersion")
                    ? new Version(yaml.path("MajorVersion").asInt(), yaml.path("MinorVersion").asInt()) : null;
        }

        @Override
        public int compareTo(Version other) {
            return Comparator.comparingInt(Version::major).thenComparingInt(Version::minor).compare(this, other);
        }

        @Override
        public String toString() {
            return this.major + "." + this.minor;
        }
    }

    /**
     * A DimensionPreset or a WorldPreset in a jar.
     *
     * @param files the entries by their path in the BTE folder, the one with the version last
     */
    private record Bundled(File jar, boolean isBTE, boolean isWorldPreset, String name, Map<String, JarEntry> files, Version version) {
        // Compared without case because Windows and macOS keep "MyPreset" and "mypreset" in one folder.
        String key() {
            return this.isWorldPreset + this.name.toLowerCase(Locale.ROOT);
        }

        String folder() {
            return this.isWorldPreset ? Constants.WORLD_PRESETS_FOLDER : Constants.DIMENSION_PRESETS_FOLDER;
        }

        String kind() {
            return this.isWorldPreset ? "WorldPreset" : "Preset";
        }

        @Override
        public String toString() {
            return kind() + " " + this.name;
        }
    }

    /**
     * @param bteJar BTE's own jar, whose presets win over those of the same name in other jars, or null
     * @return the names of the jars that bring presets, by the path of the preset in the BTE folder
     */
    public Map<String, String> unpack(File bteJar, List<File> presetJars) {
        Map<String, Bundled> chosen = new LinkedHashMap<>();
        if (bteJar != null) {
            read(bteJar, true).forEach(bundled -> choose(bundled, chosen));
        }
        presetJars.stream().sorted(Comparator.comparing(File::getName))
                .forEach(jar -> read(jar, false).forEach(bundled -> choose(bundled, chosen)));

        for (Bundled bundled : chosen.values()) {
            try {
                install(bundled);
            } catch (IOException | RuntimeException e) {
                boolean damaged = e instanceof ZipException || e instanceof EOFException;
                this.logger.error(LogCategory.MAIN, "Could not unpack {} of {}, OTG tries again at the next start. {} Error: {}", bundled, bundled.jar().getName(),
                        damaged ? "The jar is damaged, download it again." : "Check the free space and the write permissions of the OTG folder.", e);
            }
        }
        return chosen.values().stream().collect(Collectors.toMap(bundled -> bundled.folder() + "/" + bundled.name(), bundled -> bundled.jar().getName()));
    }

    /** The DimensionPresets of the jar, then its WorldPresets, or nothing when a part of it is not usable. */
    private List<Bundled> read(File file, boolean isBTE) {
        Map<String, Map<String, JarEntry>> presetFiles = new TreeMap<>();
        Map<String, JarEntry> worldPresets = new TreeMap<>();
        Map<String, JarEntry> banners = new HashMap<>();
        List<Bundled> result = new ArrayList<>();
        try (JarFile jar = new JarFile(file)) {
            for (JarEntry entry : Collections.list(jar.entries())) {
                String name = entry.getName();
                boolean isDimensionPreset = name.startsWith(RESOURCES + Constants.DIMENSION_PRESETS_FOLDER + "/");
                if (entry.isDirectory() || !isDimensionPreset && !name.startsWith(RESOURCES + Constants.WORLD_PRESETS_FOLDER + "/")) {
                    continue;
                }
                rejectUnsafePath(name);
                String[] path = name.split("/", 4);
                if (isDimensionPreset && path.length == 4) {
                    presetFiles.computeIfAbsent(path[2], key -> new LinkedHashMap<>()).put(path[3], entry);
                } else if (!isDimensionPreset && path.length == 3) {
                    worldPresets.put(path[2], entry);
                } else if (!isDimensionPreset && path[2].equals(PresetBanner.JAR_FOLDER)) {
                    banners.put(path[3], entry);
                }
            }

            for (var preset : presetFiles.entrySet()) {
                Map<String, JarEntry> files = preset.getValue();
                String configName = files.containsKey(Constants.DIMENSION_PRESET_CONFIG_FILE)
                        ? Constants.DIMENSION_PRESET_CONFIG_FILE : Constants.LEGACY_WORLD_CONFIG_FILE;
                JarEntry config = files.remove(configName);
                if (config == null) {
                    throw new IOException("preset " + preset.getKey() + " has no " + Constants.DIMENSION_PRESET_CONFIG_FILE);
                }
                files.put(configName, config);
                Map<String, JarEntry> targets = new LinkedHashMap<>();
                files.forEach((path, entry) -> targets.put(Constants.DIMENSION_PRESETS_FOLDER + "/" + preset.getKey() + "/" + path, entry));
                List<String> lines = new String(readConfig(jar, config), StandardCharsets.UTF_8).lines().toList();
                Version version = Version.of(FileSettingsReader.read(preset.getKey(), Path.of(configName), lines));
                result.add(new Bundled(file, isBTE, false, preset.getKey(), targets, version));
            }
            for (var world : worldPresets.entrySet()) {
                Version version = Version.of(readConfig(jar, world.getValue()));
                Map<String, JarEntry> targets = new LinkedHashMap<>();
                String target = Constants.WORLD_PRESETS_FOLDER + "/" + world.getKey();
                JarEntry banner = banners.get(PresetBanner.nameInJar(world.getKey()));
                if (banner != null) {
                    targets.put(Constants.WORLD_PRESETS_FOLDER + "/" + PresetBanner.of(Path.of(world.getKey()), true), banner);
                }
                targets.put(target, world.getValue());
                result.add(new Bundled(file, isBTE, true, world.getKey(), targets, version == null ? new Version(0, 0) : version));
            }
            if (result.isEmpty()) {
                this.logger.info(LogCategory.MAIN, "{} depends on OTG and contains no presets", file.getName());
            }
            return result;
        } catch (IOException | RuntimeException e) {
            this.logger.error(LogCategory.MAIN, "Could not read the presets in {}, the jar is skipped. Error: {}", file.getName(), e);
            return List.of();
        }
    }

    static byte[] readConfig(JarFile jar, JarEntry entry) throws IOException {
        try (InputStream in = jar.getInputStream(entry)) {
            byte[] config = in.readNBytes(MAX_CONFIG_BYTES + 1);
            if (config.length > MAX_CONFIG_BYTES) {
                throw new IOException(entry.getName() + " is larger than 1 MB");
            }
            return config;
        }
    }

    /** Other authors' jars are untrusted: no entry may lead out of its preset folder, on any operating system. */
    private static void rejectUnsafePath(String entryName) throws IOException {
        for (String part : entryName.split("[/\\\\]", -1)) {
            if (UNSAFE_NAME.matcher(part).matches()) {
                throw new IOException("unsafe file name " + entryName);
            }
        }
    }

    private void choose(Bundled bundled, Map<String, Bundled> chosen) {
        Bundled other = chosen.get(bundled.key());
        boolean wins = other == null || !other.isBTE() && bundled.version().compareTo(other.version()) > 0;
        if (other != null) {
            this.logger.warn(LogCategory.MAIN, "{} is in {} ({}) and in {} ({}). OTG uses the one in {}.", bundled,
                    other.jar().getName(), other.version(), bundled.jar().getName(), bundled.version(), (wins ? bundled : other).jar().getName());
        }
        if (wins) {
            chosen.put(bundled.key(), bundled);
        }
    }

    private void install(Bundled bundled) throws IOException {
        File installedFile = bundled.isWorldPreset()
                ? this.bteRootFolder.resolve(Constants.WORLD_PRESETS_FOLDER).resolve(bundled.name()).toFile()
                : DimensionPresetConfigLoader.getPresetConfigFile(this.bteRootFolder.resolve(Constants.DIMENSION_PRESETS_FOLDER).resolve(bundled.name()));
        boolean isInstalled = installedFile != null && installedFile.exists();
        Version installed = isInstalled ? installedVersion(bundled, installedFile) : null;
        if (!isNewer(bundled, isInstalled, installed)) {
            return;
        }

        write(bundled);
        if (bundled.isBTE() && bundled.name().equals(Constants.DEFAULT_PRESET_NAME)) {
            this.defaultPresetWritten = true;
        }
        if (!isInstalled) {
            this.logger.info(LogCategory.MAIN, "Installed {} {} from {}", bundled, bundled.version(), bundled.jar().getName());
            return;
        }
        this.logger.info(LogCategory.MAIN, "Updated {} from {} to {} from {}. Changes made by hand are replaced.",
                bundled, installed == null ? "a file without a version" : installed, bundled.version(), bundled.jar().getName());
        if (installed != null && bundled.version().major() > installed.major()) {
            this.logger.warn(LogCategory.MAIN,
                    "{} {} is a new major version. In worlds made with an older one, new chunks can look different from the old ones.", bundled, bundled.version());
        }
    }

    private Version installedVersion(Bundled bundled, File file) throws IOException {
        if (!bundled.isWorldPreset()) {
            return Version.of(FileSettingsReader.read(bundled.name(), file));
        }
        try {
            return Version.of(Files.readAllBytes(file.toPath()));
        } catch (JsonProcessingException e) {
            // Broken by hand. BTE reports it when it loads the WorldPresets.
            return null;
        }
    }

    private boolean isNewer(Bundled bundled, boolean isInstalled, Version installed) {
        if (bundled.isWorldPreset() && bundled.isBTE() && installed == null) {
            // Up to 0.4 OTG's WorldPresets had no version and were written together with DefaultPreset. That still holds
            // for those files, and for the ones a player deleted because they should not show up in world creation.
            return this.defaultPresetWritten;
        }
        if (!isInstalled) {
            return true;
        }
        if (installed == null) {
            if (bundled.version().equals(new Version(0, 0))) {
                // The jar gives its file no version either, so it may well be the one it installed.
                return false;
            }
            this.logger.warn(LogCategory.MAIN, "{} has no version, so it is yours and stays. The one in {} is not installed; to get it, rename or delete your file and restart.",
                    bundled, bundled.jar().getName());
            return false;
        }
        if (bundled.version().compareTo(installed) > 0) {
            return true;
        }
        this.logger.info(LogCategory.MAIN, "{} {} is up to date ({} has {})", bundled, installed, bundled.jar().getName(), bundled.version());
        return false;
    }

    /** Extracts everything before the first installed file changes, so a damaged jar cannot leave half an update. */
    private void write(Bundled bundled) throws IOException {
        Path staging = this.bteRootFolder.resolve(STAGING_FOLDER);
        delete(staging);
        try (JarFile jar = new JarFile(bundled.jar())) {
            for (var file : bundled.files().entrySet()) {
                extract(jar, file.getValue(), staging.resolve(file.getKey()));
            }
            requireWritable(staging);
            // The config has the version and comes last: after an interruption the next start unpacks again.
            for (String file : bundled.files().keySet()) {
                Path target = this.bteRootFolder.resolve(file);
                Files.createDirectories(target.getParent());
                Files.move(staging.resolve(file), target, StandardCopyOption.REPLACE_EXISTING);
            }
            String presetFolder = Constants.DIMENSION_PRESETS_FOLDER + "/" + bundled.name() + "/";
            if (!bundled.isWorldPreset() && !bundled.files().containsKey(presetFolder + Constants.DIMENSION_PRESET_CONFIG_FILE)) {
                // Would be read instead of the new WorldConfig.ini.
                Files.deleteIfExists(this.bteRootFolder.resolve(presetFolder + Constants.DIMENSION_PRESET_CONFIG_FILE));
            }
        } finally {
            delete(staging);
        }
    }

    /** Finds a read-only folder before the first file moves, not in the middle of an update. */
    private void requireWritable(Path staging) throws IOException {
        try (Stream<Path> paths = Files.walk(staging)) {
            for (Path staged : paths.filter(Files::isDirectory).toList()) {
                Path installed = this.bteRootFolder.resolve(staging.relativize(staged));
                if (Files.exists(installed) && !Files.isWritable(installed)) {
                    throw new AccessDeniedException(installed.toString());
                }
            }
        }
    }

    private static void extract(JarFile jar, JarEntry entry, Path target) throws IOException {
        Files.createDirectories(target.getParent());
        // JarFile does not compare checksums by itself.
        CRC32 checksum = new CRC32();
        try (InputStream in = new CheckedInputStream(jar.getInputStream(entry), checksum)) {
            Files.copy(in, target);
        }
        if (checksum.getValue() != entry.getCrc()) {
            throw new ZipException(entry.getName() + " has a wrong checksum");
        }
    }

    private static void delete(Path folder) throws IOException {
        if (!Files.exists(folder)) {
            return;
        }
        try (Stream<Path> files = Files.walk(folder)) {
            for (Path file : files.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(file);
            }
        }
    }
}
