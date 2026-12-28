package io.github.jmcjm.bte.customobject;

import io.github.jmcjm.bte.config.fallbacks.BlockFallbacks;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.customobject.config.CustomObjectResourcesManager;
import io.github.jmcjm.bte.interfaces.IMaterialReader;
import io.github.jmcjm.bte.interfaces.IModLoadedChecker;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.logging.LogCategory;
import io.github.jmcjm.bte.util.minecraft.TreeType;
import java.io.File;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Represents a collection of custom objects. Those objects can be loaded from a
 * directory, or can be loaded manually and then added to this collection.
 *
 */
public class CustomObjectCollection {
    private final Object indexingFilesLock = new Object();

    private final ArrayList<CustomObject> objectsGlobalObjects = new ArrayList<>();
    // findLoaded and isKnownMissing read the four name maps without the lock.
    private final Map<String, CustomObject> objectsByNameGlobalObjects = new ConcurrentHashMap<>();
    private final Set<String> objectsNotFoundGlobalObjects = ConcurrentHashMap.newKeySet();

    // A preset with a Fallbacks.ini gets its own copies of the global objects, because their blocks depend on its rules.
    private final Map<String, BlockFallbacks> fallbacksPerPreset = new ConcurrentHashMap<>();
    private final Map<BlockFallbacks, Map<String, CustomObject>> globalObjectsPerFallbacks = new ConcurrentHashMap<>();

    private final HashMap<String, ArrayList<CustomObject>> objectsPerPreset = new HashMap<>();
    private final Map<String, Map<String, CustomObject>> objectsByNamePerPreset = new ConcurrentHashMap<>();
    private final Map<String, Set<String>> objectsNotFoundPerPreset = new ConcurrentHashMap<>();

    private HashMap<String, File> customObjectFilesGlobalObjects = null;
    private HashMap<String, File> globalTemplates = null;
    private final HashMap<String, HashMap<String, File>> customObjectFilesPerPreset = new HashMap<>();
    private final HashMap<String, HashMap<String, File>> boTemplateFilesPerPreset = new HashMap<>();

    /** The state on disk of the loaded object files and of the folders that were searched. */
    private final Map<File, Long> fileStates = new HashMap<>();

    private static final Set<String> CUSTOM_OBJECT_EXTENSIONS = Set.of(".bo2", ".bo3", ".bo4", ".bo4data");
    private static final Set<String> LEGACY_OBJECT_NAMES = Set.of("useworld", "useworldall", "usebiome", "usebiomeall");
    private final HashSet<String> loggedLegacyObjects = new HashSet<>();

    public CustomObject loadObject(File file, String presetFolderName, Path bteRootFolder, CustomObjectManager customObjectManager, IMaterialReader materialReader, CustomObjectResourcesManager manager, IModLoadedChecker modLoadedChecker) {
        synchronized (this.indexingFilesLock) {
            try (BlockFallbacks.Scope ignored = fallbacksOf(presetFolderName, bteRootFolder).enter()) {
                return loadObjectWithFallbacks(file, presetFolderName, bteRootFolder, customObjectManager, materialReader, manager, modLoadedChecker);
            }
        }
    }

    private CustomObject loadObjectWithFallbacks(File file, String presetFolderName, Path bteRootFolder, CustomObjectManager customObjectManager, IMaterialReader materialReader, CustomObjectResourcesManager manager, IModLoadedChecker modLoadedChecker) {
        if (!file.isFile()) {
            throw new RuntimeException("Given path does not exist: " + file.getAbsolutePath());
        }

        String fileName = file.getName();
        int index = fileName.lastIndexOf('.');
        if (index == -1) return null;

        String objectType = fileName.substring(index + 1);
        String objectName = fileName.substring(0, index);

        CustomObjectLoader loader = customObjectManager.getObjectLoaders().get(objectType.toLowerCase());
        if (loader == null) return null;

        CustomObject object = getCustomObject(file, presetFolderName, objectName, loader);
        if (object.onEnable(presetFolderName, bteRootFolder, customObjectManager, materialReader, manager, modLoadedChecker) && object.loadChecks(modLoadedChecker)) {
            // Only now, because loading can write the file anew.
            this.fileStates.put(file, stateOf(file));
            return object;
        }
        removeLoadedObject(presetFolderName, object);

        // Fallback: try as BO4 (handles .bo3 with IsOTGPlus:true)
        loader = customObjectManager.getObjectLoaders().get("bo4");
        if (loader == null) return null;

        object = getCustomObject(file, presetFolderName, objectName, loader);
        if (object.onEnable(presetFolderName, bteRootFolder, customObjectManager, materialReader, manager, modLoadedChecker) && object.loadChecks(modLoadedChecker)) {
            // Only now, because loading can write the file anew.
            this.fileStates.put(file, stateOf(file));
            return object;
        }
        removeLoadedObject(presetFolderName, object);
        BTELog.error(LogCategory.CUSTOM_OBJECTS, "Failed to load custom object '{}' — rejected by both {} and BO4 loaders", objectName, objectType.toUpperCase());
        return null;
    }

    private CustomObject getCustomObject(File file, String presetFolderName, String objectName, CustomObjectLoader loader) {
        CustomObject object;
        object = loader.loadFromFile(objectName, file);
        if (presetFolderName != null) {
            ArrayList<CustomObject> presetObjects = this.objectsPerPreset.computeIfAbsent(presetFolderName, k -> new ArrayList<>());
            presetObjects.add(object);
        } else {
            this.objectsGlobalObjects.add(object);
        }
        return object;
    }

    private void removeLoadedObject(String presetFolderName, CustomObject object) {

        if (presetFolderName == null)  {
            this.objectsGlobalObjects.remove(object);
            return;
        }

        Map<String, CustomObject> presetObjectsByName = this.objectsByNamePerPreset.get(presetFolderName);
        if (presetObjectsByName != null) {
            presetObjectsByName.remove(object.getName());
            if (presetObjectsByName.isEmpty()) {
                this.objectsByNamePerPreset.remove(presetFolderName, presetObjectsByName);
            }
        }

        ArrayList<CustomObject> worldObjects = this.objectsPerPreset.get(presetFolderName);
        worldObjects.remove(object);
        if (worldObjects.isEmpty()) {
            this.objectsPerPreset.remove(presetFolderName, worldObjects);
        }
    }

    /**
     * Adds an object to the list of loaded objects. If an object with the same name
     * (case insensitive) already exists, nothing happens.
     *
     * @param object The object to add to the list of loaded objects.
     */
    void addLoadedGlobalObject(CustomObject object) {
        synchronized (this.indexingFilesLock) {
            String name = object.getName();
            if (!this.objectsByNameGlobalObjects.containsKey(name.toLowerCase())) {
                this.objectsByNameGlobalObjects.put(name.toLowerCase(), object);
                this.objectsGlobalObjects.add(object);
            }
        }
    }

    void addGlobalObjectFile(String name, File file) {
        synchronized (this.indexingFilesLock) {
            if (this.customObjectFilesGlobalObjects != null && !this.customObjectFilesGlobalObjects.containsKey(name.toLowerCase())) {
                this.customObjectFilesGlobalObjects.put(name.toLowerCase(), file);
            }
        }
    }

    public void unloadCustomObjectFiles() {
        synchronized (this.indexingFilesLock) {
            this.objectsGlobalObjects.clear();
            this.objectsByNameGlobalObjects.clear();
            this.objectsNotFoundGlobalObjects.clear();

            this.objectsPerPreset.clear();
            this.objectsByNamePerPreset.clear();
            this.objectsNotFoundPerPreset.clear();
            this.globalObjectsPerFallbacks.clear();
            this.fallbacksPerPreset.clear();

            // The file index survives, so indexGlobalObjectsFolder will not run again to re-add the vanilla trees.
            if (this.customObjectFilesGlobalObjects != null) {
                addVanillaTreeObjects();
            }
        }
    }

    void reloadCustomObjectFiles() {
        synchronized (indexingFilesLock) {
            this.objectsGlobalObjects.clear();
            this.objectsByNameGlobalObjects.clear();
            this.objectsNotFoundGlobalObjects.clear();

            this.objectsPerPreset.clear();
            this.objectsByNamePerPreset.clear();
            this.objectsNotFoundPerPreset.clear();
            this.globalObjectsPerFallbacks.clear();
            this.fallbacksPerPreset.clear();

            this.customObjectFilesGlobalObjects = null;
            this.globalTemplates = null;
            this.customObjectFilesPerPreset.clear();
            this.boTemplateFilesPerPreset.clear();
            this.fileStates.clear();
        }
    }

    /** An object can hold others, such as its branches, so one change empties the whole cache. */
    void reloadChangedFiles() {
        synchronized (this.indexingFilesLock) {
            if (this.fileStates.entrySet().stream().anyMatch(known -> known.getValue() != stateOf(known.getKey()))) {
                reloadCustomObjectFiles();
            }
        }
    }

    private static long stateOf(File file) {
        return 31 * file.lastModified() + file.length();
    }

    public ArrayList<String> getAllBONamesForPreset(String presetFolderName, Path bteRootPath) {
        HashMap<String, File> files = this.customObjectFilesPerPreset.get(presetFolderName);
        if (files == null) {
            indexPresetObjectsFolder(presetFolderName, bteRootPath);
            files = this.customObjectFilesPerPreset.get(presetFolderName);
        }
        return files == null ? null : fileNamesWithoutExtension(files);
    }

    public ArrayList<String> getTemplatesForPreset(String presetFolderName, Path bteRootPath) {
        HashMap<String, File> files = this.boTemplateFilesPerPreset.get(presetFolderName);
        if (files == null) {
            indexPresetObjectsFolder(presetFolderName, bteRootPath);
            files = this.boTemplateFilesPerPreset.get(presetFolderName);
        }
        return files == null ? null : fileNamesWithoutExtension(files);
    }

    public File getTemplateFileForPreset(String presetFolderName, String templateName, Path bteRootPath) {
        HashMap<String, File> files = this.boTemplateFilesPerPreset.get(presetFolderName);
        if (files == null) {
            indexPresetObjectsFolder(presetFolderName, bteRootPath);
            files = this.boTemplateFilesPerPreset.get(presetFolderName);
        }
        return files == null ? null : files.get(templateName.toLowerCase());
    }

    private static ArrayList<String> fileNamesWithoutExtension(HashMap<String, File> files) {
        ArrayList<String> names = new ArrayList<>(files.size());
        for (File file : files.values()) {
            String fileName = file.getName();
            int dot = fileName.lastIndexOf('.');
            names.add(dot == -1 ? fileName : fileName.substring(0, dot));
        }
        return names;
    }

    public ArrayList<String> getGlobalObjectNames(Path bteRootPath) {
        if (this.customObjectFilesGlobalObjects == null) {
            indexGlobalObjectsFolder(bteRootPath);
        }
        return this.customObjectFilesGlobalObjects == null
                ? null
                : new ArrayList<>(this.customObjectFilesGlobalObjects.keySet());
    }

    public ArrayList<String> getGlobalTemplates(Path bteRootPath) {
        if (this.globalTemplates == null) {
            indexGlobalObjectsFolder(bteRootPath);
        }
        return this.globalTemplates == null
                ? null
                : new ArrayList<>(this.globalTemplates.keySet());
    }

    // Adds an object to a preset, if it has been loaded
    // Does not add the object if the preset's BO's have not yet been indexed
    public void addObjectToPreset(String presetFolderName, String objectName, File boFile, CustomObject object) {
        Map<String, CustomObject> objectsByName = this.objectsByNamePerPreset.get(presetFolderName);
        if (objectsByName != null) objectsByName.put(objectName.toLowerCase(), object);
        HashMap<String, File> customObjectFiles = this.customObjectFilesPerPreset.get(presetFolderName);
        if (customObjectFiles != null) customObjectFiles.put(objectName.toLowerCase(), boFile);
    }

    public CustomObject getObjectByName(String name, String presetFolderName, Path bteRootFolder, CustomObjectManager customObjectManager, IMaterialReader materialReader, CustomObjectResourcesManager manager, IModLoadedChecker modLoadedChecker) {
        // Worldgen asks for every object it places, from all of its threads. Only the first lookup of a name, which
        // may have to load the file, takes the lock.
        CustomObject loaded = findLoaded(name, presetFolderName, bteRootFolder);
        if (loaded != null || isKnownMissing(name, presetFolderName)) {
            return loaded;
        }
        synchronized (this.indexingFilesLock) {
            return loadObjectByName(name, presetFolderName, bteRootFolder, customObjectManager, materialReader, manager, modLoadedChecker);
        }
    }

    private CustomObject findLoaded(String name, String presetFolderName, Path bteRootFolder) {
        String nameLower = name.toLowerCase();
        if (presetFolderName != null) {
            Map<String, CustomObject> presetObjects = this.objectsByNamePerPreset.get(presetFolderName);
            CustomObject object = presetObjects != null ? presetObjects.get(nameLower) : null;
            // An object of the preset hides a global one, so the preset must have been searched first.
            if (object != null || !isMissingInPreset(name, presetFolderName)) {
                return object;
            }
        }
        return findLoadedGlobal(nameLower, fallbacksOf(presetFolderName, bteRootFolder));
    }

    private CustomObject findLoadedGlobal(String nameLower, BlockFallbacks fallbacks) {
        CustomObject shared = this.objectsByNameGlobalObjects.get(nameLower);
        if (fallbacks == BlockFallbacks.NONE || shared instanceof TreeObject) {
            return shared;
        }
        Map<String, CustomObject> own = this.globalObjectsPerFallbacks.get(fallbacks);
        return own != null ? own.get(nameLower) : null;
    }

    /** The rules for the objects of a preset. A new global object belongs to no preset and is shared, so it follows none. */
    public BlockFallbacks getBlockFallbacks(String presetFolderName, boolean isGlobal, Path bteRootFolder) {
        return isGlobal ? BlockFallbacks.NONE : fallbacksOf(presetFolderName, bteRootFolder);
    }

    /** A global object looks for the one it inherits from without a preset, and then follows the rules it is loaded with. */
    private BlockFallbacks fallbacksOf(String presetFolderName, Path bteRootFolder) {
        if (presetFolderName == null || bteRootFolder == null) {
            return BlockFallbacks.current();
        }
        BlockFallbacks known = this.fallbacksPerPreset.get(presetFolderName);
        return known != null ? known : this.fallbacksPerPreset.computeIfAbsent(presetFolderName,
                name -> BlockFallbacks.load(bteRootFolder.resolve(Constants.DIMENSION_PRESETS_FOLDER).resolve(name)));
    }

    private boolean isMissingInPreset(String name, String presetFolderName) {
        Set<String> notFound = this.objectsNotFoundPerPreset.get(presetFolderName);
        return notFound != null && notFound.contains(name);
    }

    private boolean isKnownMissing(String name, String presetFolderName) {
        return this.objectsNotFoundGlobalObjects.contains(name)
                && (presetFolderName == null || isMissingInPreset(name, presetFolderName));
    }

    public enum ObjectOrigin { PRESET, GLOBAL, MINECRAFT_TREE, IGNORED_NAME, MISSING }

    /** Where {@link #getObjectByName} would take an object from; the file is null unless the origin is PRESET or GLOBAL. */
    public record ObjectLocation(ObjectOrigin origin, File file) {}

    /** Finds an object by the same rules as {@link #getObjectByName}, without loading it. */
    public ObjectLocation locate(String name, String presetFolderName, Path bteRootFolder) {
        synchronized (this.indexingFilesLock) {
            String nameLower = name.toLowerCase();
            if (LEGACY_OBJECT_NAMES.contains(nameLower)) {
                return new ObjectLocation(ObjectOrigin.IGNORED_NAME, null);
            }
            indexGlobalObjectsFolder(bteRootFolder);
            indexPresetObjectsFolder(presetFolderName, bteRootFolder);

            HashMap<String, File> presetFiles = this.customObjectFilesPerPreset.get(presetFolderName);
            File file = presetFiles != null ? presetFiles.get(nameLower) : null;
            if (file != null) {
                return new ObjectLocation(ObjectOrigin.PRESET, file);
            }
            if (this.objectsByNameGlobalObjects.get(nameLower) instanceof TreeObject) {
                return new ObjectLocation(ObjectOrigin.MINECRAFT_TREE, null);
            }
            file = this.customObjectFilesGlobalObjects.get(nameLower);
            return new ObjectLocation(file != null ? ObjectOrigin.GLOBAL : ObjectOrigin.MISSING, file);
        }
    }

    void indexGlobalObjectsFolder(Path bteRootFolder) {
        synchronized (this.indexingFilesLock) {
            if (this.customObjectFilesGlobalObjects != null) {
                return;
            }

            BTELog.info(LogCategory.CUSTOM_OBJECTS, "Indexing GlobalObjects folder.");

            this.customObjectFilesGlobalObjects = new HashMap<>();
            this.globalTemplates = new HashMap<>();
            File globalObjectsDir = bteRootFolder.resolve(Constants.GLOBAL_OBJECTS_FOLDER).toFile();
            if (globalObjectsDir.exists()) {
                indexAllCustomObjectFilesInDir(globalObjectsDir, this.customObjectFilesGlobalObjects, this.globalTemplates);
            }

            addVanillaTreeObjects();

            BTELog.info(LogCategory.CUSTOM_OBJECTS, "GlobalObjects folder indexed.");
        }
    }

    private void addVanillaTreeObjects() {
        for (TreeType type : TreeType.values()) {
            addLoadedGlobalObject(new TreeObject(type));
        }
    }

    void indexPresetObjectsFolder(String presetFolderName, Path bteRootFolder) {
        synchronized (this.indexingFilesLock) {
            if (presetFolderName == null || this.customObjectFilesPerPreset.containsKey(presetFolderName)) {
                return;
            }

            BTELog.info(LogCategory.CUSTOM_OBJECTS, "Indexing Objects folder for preset {}", presetFolderName);

            HashMap<String, File> presetCustomObjectFiles = new HashMap<>();
            this.customObjectFilesPerPreset.put(presetFolderName, presetCustomObjectFiles);
            HashMap<String, File> templateFiles = new HashMap<>();
            this.boTemplateFilesPerPreset.put(presetFolderName, templateFiles);

            // TODO: Rename folders
            Path presetPath = bteRootFolder.resolve(Constants.DIMENSION_PRESETS_FOLDER).resolve(presetFolderName);
            File fallbacksFile = presetPath.resolve(Constants.FALLBACKS_FILE).toFile();
            this.fileStates.put(fallbacksFile, stateOf(fallbacksFile));
            File objectsDir = presetPath.resolve(Constants.OBJECTS_FOLDER).toFile();
            if (!objectsDir.exists()) {
                this.fileStates.put(objectsDir, stateOf(objectsDir));
                objectsDir = presetPath.resolve(Constants.LEGACY_WORLD_OBJECTS_FOLDER).toFile();
            }
            if (objectsDir.exists()) {
                indexAllCustomObjectFilesInDir(objectsDir, presetCustomObjectFiles, templateFiles);
            }

            BTELog.info(LogCategory.CUSTOM_OBJECTS, "Objects folder for preset {} indexed.", presetFolderName);
        }
    }

    /**
     * Gets the object with the given name.
     *
     * @param name Name of the object.
     * @return The object, or null if not found.
     */
    private CustomObject loadObjectByName(String name, String presetFolderName, Path bteRootFolder, CustomObjectManager customObjectManager, IMaterialReader materialReader, CustomObjectResourcesManager manager, IModLoadedChecker modLoadedChecker) {
        synchronized (this.indexingFilesLock) {
            // UseWorld/UseBiome are legacy special objects not used by BTE, skip them.
            if (LEGACY_OBJECT_NAMES.contains(name.toLowerCase())) {
                if (this.loggedLegacyObjects.add(name.toLowerCase())) {
                    BTELog.info(LogCategory.CUSTOM_OBJECTS, "{} is not used by BTE, skipping.", name);
                }
                return null;
            }

            String nameLower = name.toLowerCase();

            // Another thread may have loaded the object while this one waited for the lock.
            CustomObject loaded = findLoaded(name, presetFolderName, bteRootFolder);
            // TODO: If a user adds a new object while the game is running, it won't be picked up, even when developermode:true.
            if (loaded != null || isKnownMissing(name, presetFolderName)) {
                return loaded;
            }
            boolean presetSearched = presetFolderName != null && isMissingInPreset(name, presetFolderName);
            boolean globalSearched = this.objectsNotFoundGlobalObjects.contains(name);

            indexGlobalObjectsFolder(bteRootFolder);
            indexPresetObjectsFolder(presetFolderName, bteRootFolder);

            // Search preset Objects
            if (presetFolderName != null && !presetSearched) {
                HashMap<String, File> presetFiles = this.customObjectFilesPerPreset.get(presetFolderName);
                File file = presetFiles != null ? presetFiles.get(nameLower) : null;

                if (file != null) {
                    CustomObject object = loadObject(file, presetFolderName, bteRootFolder, customObjectManager, materialReader, manager, modLoadedChecker);
                    if (object != null) {
                        this.objectsByNamePerPreset.computeIfAbsent(presetFolderName, k -> new ConcurrentHashMap<>()).put(nameLower, object);
                        return object;
                    }
                    BTELog.error(LogCategory.CUSTOM_OBJECTS, "Could not load custom object, it likely contains errors: {}", file);
                    return null;
                }

                this.objectsNotFoundPerPreset.computeIfAbsent(presetFolderName, k -> ConcurrentHashMap.newKeySet()).add(name);
            }

            // Search GlobalObjects
            if (!globalSearched) {
                BlockFallbacks fallbacks = fallbacksOf(presetFolderName, bteRootFolder);
                CustomObject object = findLoadedGlobal(nameLower, fallbacks);
                if (object != null) return object;

                File file = this.customObjectFilesGlobalObjects.get(nameLower);
                if (file != null) {
                    object = loadObject(file, presetFolderName, bteRootFolder, customObjectManager, materialReader, manager, modLoadedChecker);
                    if (object != null) {
                        (fallbacks == BlockFallbacks.NONE ? this.objectsByNameGlobalObjects
                                : this.globalObjectsPerFallbacks.computeIfAbsent(fallbacks, k -> new ConcurrentHashMap<>())).put(nameLower, object);
                        return object;
                    }
                    BTELog.error(LogCategory.CUSTOM_OBJECTS, "Could not load custom object, it likely contains errors: {}", file);
                    return null;
                }

                this.objectsNotFoundGlobalObjects.add(name);
            }

            BTELog.error(LogCategory.CUSTOM_OBJECTS,
                    "Could not find BO2/BO3 {} in {} directory{}.",
                    name,
                    presetFolderName != null ? "Objects and GlobalObjects" : "GlobalObjects",
                    presetFolderName != null ? " for preset " + presetFolderName : "");
            return null;
        }
    }

    private void indexAllCustomObjectFilesInDir(File searchDir, HashMap<String, File> customObjectFiles, HashMap<String, File> templateFiles) {
        if (!searchDir.exists()) return;

        if (!searchDir.isDirectory()) {
            indexCustomObjectFile(searchDir, customObjectFiles, templateFiles);
            return;
        }

        // A file that comes or goes changes its folder.
        this.fileStates.put(searchDir, stateOf(searchDir));
        for (File file : Objects.requireNonNull(searchDir.listFiles())) {
            if (file.isDirectory()) {
                indexAllCustomObjectFilesInDir(file, customObjectFiles, templateFiles);
            } else {
                indexCustomObjectFile(file, customObjectFiles, templateFiles);
            }
        }
    }

    private void indexCustomObjectFile(File file, HashMap<String, File> customObjectFiles, HashMap<String, File> templateFiles) {
        int dotIndex = file.getName().lastIndexOf('.');
        if (dotIndex == -1) return;

        String name = file.getName().substring(0, dotIndex).toLowerCase();
        String ext = file.getName().substring(dotIndex).toLowerCase();

        if (CUSTOM_OBJECT_EXTENSIONS.contains(ext)) {
            // .bo4data gets priority — it's the pre-compiled format
            if (ext.equals(".bo4data") || !customObjectFiles.containsKey(name)) {
                customObjectFiles.put(name, file);
            } else {
                BTELog.warn(LogCategory.CUSTOM_OBJECTS, "Duplicate file found: {}", file.getName());
            }
        } else if (ext.equals(".bo3template") || ext.equals(".bo4template")) {
            templateFiles.put(name, file);
        }
    }
}
