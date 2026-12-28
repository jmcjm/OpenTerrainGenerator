package io.github.jmcjm.bte.shared.commands;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.config.fallbacks.BlockFallbacks;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.customobject.CustomObjectManager;
import io.github.jmcjm.bte.customobject.bo3.BO3;
import io.github.jmcjm.bte.customobject.bo3.BO3Config;
import io.github.jmcjm.bte.customobject.config.CustomObjectResourcesManager;
import io.github.jmcjm.bte.customobject.config.io.FileSettingsReaderBO4;
import io.github.jmcjm.bte.customobject.creator.ObjectCreator;
import io.github.jmcjm.bte.customobject.creator.ObjectType;
import io.github.jmcjm.bte.customobject.structures.StructuredCustomObject;
import io.github.jmcjm.bte.customobject.util.Corner;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.interfaces.IMaterialReader;
import io.github.jmcjm.bte.interfaces.IModLoadedChecker;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.gen.LocalWorldGenRegion;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.nbt.LocalNBTHelper;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

public class ExportCommand {

    private static final SuggestionProvider<CommandSourceStack> PRESET_SUGGESTIONS = SuggestionProviders.serverOnly((server, ctx, builder) -> {
        List<String> names = new ArrayList<>(BTE.getEngine().getDimensionPresetLoader().getAllDimensionPresetFolderNames());
        names.add("global");
        return SuggestionContext.suggest(names, builder);
    });

    private static final SuggestionProvider<CommandSourceStack> TEMPLATE_SUGGESTIONS = SuggestionProviders.serverOnly((server, ctx, builder) -> {
        String preset = StringArgument.getString(ctx, "preset");
        Path bteRootPath = BTE.getEngine().getBTERootFolder();
        List<String> list;
        if (preset.equalsIgnoreCase("global")) {
            list = BTE.getEngine().getCustomObjectManager().getGlobalObjects()
                .getGlobalTemplates(bteRootPath);
        } else {
            list = BTE.getEngine().getCustomObjectManager().getGlobalObjects()
                .getTemplatesForPreset(preset, bteRootPath);
        }
        if (list == null) list = new ArrayList<>();
        list = list.stream()
            .map(name -> name.contains(" ") ? "\"" + name + "\"" : name)
            .collect(Collectors.toList());
        list.add("default");
        return SuggestionContext.suggest(list, builder);
    });

    private static final SuggestionProvider<CommandSourceStack> FLAG_SUGGESTIONS = SuggestionProviders.serverOnly((server, ctx, builder) ->
        SuggestionContext.suggest(new String[]{
            "-a", "-o", "-b", "-bo4",
            "-a -o", "-a -b", "-o -b", "-a -o -b",
            "-a -bo4", "-o -bo4", "-b -bo4",
            "-e stone,dirt,gravel"
        }, builder));

    public static void register(LiteralArgumentBuilder<CommandSourceStack> bteCommand) {
        bteCommand.then(
            Commands.literal("export")
                .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .then(
                    Commands.argument("name", StringArgument.string())
                        .then(
                            Commands.argument("preset", StringArgument.string())
                                .suggests(PRESET_SUGGESTIONS)
                                .executes(ctx -> execute(ctx, "", ""))
                                .then(
                                    Commands.argument("template", StringArgument.string())
                                        .suggests(TEMPLATE_SUGGESTIONS)
                                        .executes(ctx -> execute(ctx, StringArgument.getString(ctx, "template"), ""))
                                        .then(
                                            Commands.argument("flags", StringArgument.greedyString())
                                                .suggests(FLAG_SUGGESTIONS)
                                                .executes(ctx -> execute(ctx, StringArgument.getString(ctx, "template"),
                                                    StringArgument.getString(ctx, "flags")))
                                        )
                                )
                        )
                )
        );
    }

    private static int execute(CommandContext<CommandSourceStack> ctx, String templateName, String flagsStr) {
        CommandSourceStack source = ctx.getSource();

        Set<String> flags = new HashSet<>();
        String excludeBlocksStr = null;
        if (flagsStr != null && !flagsStr.isEmpty()) {
            String[] tokens = flagsStr.split("\\s+");
            for (int i = 0; i < tokens.length; i++) {
                String token = tokens[i];
                if (token.startsWith("-")) {
                    if (token.equalsIgnoreCase("-e") && i + 1 < tokens.length) {
                        // Next token is the comma-separated exclude list
                        excludeBlocksStr = tokens[++i];
                    } else {
                        flags.add(token.toLowerCase());
                    }
                }
            }
        }

        // -t was removed. Without a template before it, it arrives as the template name.
        if (flags.contains("-t") || templateName.equalsIgnoreCase("-t")) {
            source.sendFailure(Component.literal("The flag -t no longer exists: the contents of chests, signs and spawners"
                + " are always exported. Run the command again without -t."));
            return 0;
        }

        // Must be a player (we need WorldEdit selection)
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("This command must be run by a player."));
            return 0;
        }

        String objectName = StringArgument.getString(ctx, "name");
        String presetName = StringArgument.getString(ctx, "preset");

        boolean includeAir = flags.contains("-a");
        boolean overwrite = flags.contains("-o");
        boolean isStructure = flags.contains("-b");
        boolean isBo4 = flags.contains("-bo4");
        ObjectType type = isBo4 ? ObjectType.BO4 : ObjectType.BO3;

        boolean isGlobal = presetName.equalsIgnoreCase("global");
        if (isGlobal) {
            presetName = BTE.getEngine().getDimensionPresetLoader().getDefaultDimensionPresetFolderName();
        }

        DimensionPreset preset = BTE.getEngine().getDimensionPresetLoader().getDimensionPresetByShortNameOrFolderName(presetName);
        if (preset == null) {
            source.sendFailure(Component.literal("Could not find preset '" + presetName + "'."));
            return 0;
        }

        CommandWorldAccessor accessor = BTECommandRegistrar.getWorldAccessor();
        if (accessor == null) {
            source.sendFailure(Component.literal("Command world accessor not available."));
            return 0;
        }

        if (!WorldEditHelper.isWorldEditAvailable()) {
            source.sendFailure(Component.literal("WorldEdit is not installed. /bte export exports a WorldEdit selection and needs it on the server."));
            return 0;
        }

        int[] selection;
        try {
            selection = accessor.getWorldEditSelection(player);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            source.sendFailure(Component.literal("Could not read the WorldEdit selection. This version of WorldEdit may not work"
                + " with this version of BTE; the server log has the error."));
            // The overload with an Exception logs the stack trace, the one with Object... does not
            BTELog.error("Failed to read the WorldEdit selection", e instanceof Exception exception ? exception : new RuntimeException(e));
            return 0;
        }
        if (selection == null) {
            source.sendFailure(Component.literal("No WorldEdit selection found in this dimension. Select a region with WorldEdit first (//wand, //pos1, //pos2)."));
            return 0;
        }

        Corner lowCorner = new Corner(
            Math.min(selection[0], selection[3]),
            Math.min(selection[1], selection[4]),
            Math.min(selection[2], selection[5])
        );
        Corner highCorner = new Corner(
            Math.max(selection[0], selection[3]),
            Math.max(selection[1], selection[4]),
            Math.max(selection[2], selection[5])
        );

        // Auto-detect if structure is needed based on region size
        int xLen = highCorner.x() - lowCorner.x();
        int zLen = highCorner.z() - lowCorner.z();
        if (type == ObjectType.BO3 && (xLen > 31 || zLen > 31)) {
            isStructure = true;
        } else if (type == ObjectType.BO4 && (xLen > 15 || zLen > 15)) {
            isStructure = true;
        }

        Path objectPath;
        if (isGlobal) {
            objectPath = BTE.getEngine().getGlobalObjectsFolder();
        } else {
            objectPath = preset.getFolder().resolve(Constants.OBJECTS_FOLDER);
        }
        // Fallback to WorldObjects if Objects doesn't exist
        if (!objectPath.toFile().exists()) {
            Path worldObjects = objectPath.resolveSibling("WorldObjects");
            if (worldObjects.toFile().exists()) {
                objectPath = worldObjects;
            } else {
                objectPath.toFile().mkdirs();
            }
        }

        if (!overwrite) {
            File existingFile = type.getObjectFilePathFromName(objectName, objectPath).toFile();
            if (existingFile.exists()) {
                source.sendFailure(Component.literal("File '" + objectName + "." + type.getType() + "' already exists. Use -o flag to overwrite."));
                return 0;
            }
        }

        ServerLevel level = source.getLevel();
        int centerChunkX = (lowCorner.x() + highCorner.x()) / 2 >> 4;
        int centerChunkZ = (lowCorner.z() + highCorner.z()) / 2 >> 4;

        LocalWorldGenRegion worldGenRegion = accessor.createCommandRegion(level, centerChunkX, centerChunkZ);
        if (worldGenRegion == null) {
            source.sendFailure(Component.literal("Could not create world region. Is this a BTE world?"));
            return 0;
        }

        LocalNBTHelper nbtHelper = accessor.createNBTHelper();

        // Center is the midpoint at the lowest Y
        Corner center = new Corner(
            (highCorner.x() - lowCorner.x()) / 2 + lowCorner.x(),
            lowCorner.y(),
            (highCorner.z() - lowCorner.z()) / 2 + lowCorner.z()
        );

        CustomObjectManager customObjectManager = BTE.getEngine().getCustomObjectManager();
        IMaterialReader materialReader = BTE.getEngine().getDimensionPresetLoader().getMaterialReader();
        CustomObjectResourcesManager resourcesManager = BTE.getEngine().getCustomObjectResourcesManager();
        IModLoadedChecker modLoadedChecker = BTE.getEngine().getModLoadedChecker();
        Path bteRootFolder = BTE.getEngine().getBTERootFolder();

        StructuredCustomObject templateObject;
        try {
            if (templateName != null && !templateName.isEmpty() && !templateName.equalsIgnoreCase("default")) {
                templateObject = loadNamedTemplate(type, templateName, presetName, isGlobal,
                    bteRootFolder, customObjectManager, materialReader, resourcesManager, modLoadedChecker);
            } else {
                templateObject = createDefaultTemplate(type, objectName, objectPath, preset.getFolderName(),
                    bteRootFolder, customObjectManager, materialReader, resourcesManager, modLoadedChecker);
            }
        } catch (Exception e) {
            source.sendFailure(Component.literal("Failed to load template: " + e.getMessage()));
            BTELog.error("Failed to load template for export", e);
            return 0;
        }

        if (templateObject == null || templateObject.getConfig() == null) {
            source.sendFailure(Component.literal("Failed to initialize template config"
                + (templateName != null && !templateName.isEmpty() ? " '" + templateName + "'" : "")
                + "."));
            return 0;
        }

        List<LocalMaterialData> excludes = new ArrayList<>();
        if (excludeBlocksStr != null && !excludeBlocksStr.isEmpty()) {
            String[] blockNames = excludeBlocksStr.split(",");
            for (String blockName : blockNames) {
                String trimmed = blockName.trim();
                if (trimmed.isEmpty()) continue;
                try {
                    LocalMaterialData material = materialReader.readMaterial(trimmed);
                    if (material != null) {
                        excludes.add(material);
                    } else {
                        source.sendFailure(Component.literal("Unknown block in excludes: '" + trimmed + "'"));
                        return 0;
                    }
                } catch (InvalidConfigException e) {
                    source.sendFailure(Component.literal("Invalid block in excludes: '" + trimmed + "' — " + e.getMessage()));
                    return 0;
                }
            }
        }

        try (BlockFallbacks.Scope ignored = customObjectManager.getGlobalObjects()
                .getBlockFallbacks(preset.getFolderName(), isGlobal, bteRootFolder).enter()) {
            StructuredCustomObject exportedObject = ObjectCreator.create(
                type,
                lowCorner,
                highCorner,
                center,
                null, // no center block
                objectName,
                includeAir,
                isStructure,
                false, // leaveIllegalLeaves
                objectPath,
                worldGenRegion,
                nbtHelper,
                null, // no extra blocks
                templateObject.getConfig(),
                preset.getFolderName(),
                bteRootFolder,
                customObjectManager,
                materialReader,
                resourcesManager,
                modLoadedChecker,
                excludes
            );

            if (exportedObject != null) {
                if (isGlobal) {
                    customObjectManager.registerGlobalObject(exportedObject, exportedObject.getConfig().getFile());
                } else {
                    customObjectManager.getGlobalObjects().addObjectToPreset(
                        preset.getFolderName(),
                        exportedObject.getName().toLowerCase(Locale.ROOT),
                        exportedObject.getConfig().getFile(),
                        exportedObject
                    );
                }

                String finalObjectName = objectName;
                boolean finalIsStructure = isStructure;
                String usedTemplateName = (templateName != null && !templateName.isEmpty() && !templateName.equalsIgnoreCase("default"))
                    ? templateName : null;
                source.sendSuccess(
                    () -> Component.literal("Exported " + type.getType() + " '" + finalObjectName + "'"
                        + (usedTemplateName != null ? " (template: " + usedTemplateName + ")" : "")
                        + (finalIsStructure ? " (as structure with branches)" : "")
                        + (!excludes.isEmpty() ? " (excluded " + excludes.size() + " block type(s))" : "")
                        + " [" + (xLen + 1) + "x" + (highCorner.y() - lowCorner.y() + 1) + "x" + (zLen + 1) + " blocks]"),
                    true
                );
                return 1;
            } else {
                source.sendFailure(Component.literal("Failed to create " + type.getType() + " '" + objectName + "'. Check the logs."));
                return 0;
            }
        } catch (Exception e) {
            source.sendFailure(Component.literal("Error during export: " + e.getMessage()));
            BTELog.error("Error during export command", e);
            return 0;
        }
    }

    /** Loads a named template (.BO3Template / .BO4Template) from the preset or global templates. */
    static StructuredCustomObject loadNamedTemplate(
        ObjectType type, String templateName, String presetFolderName, boolean isGlobal,
        Path bteRootFolder, CustomObjectManager customObjectManager, IMaterialReader materialReader,
        CustomObjectResourcesManager resourcesManager, IModLoadedChecker modLoadedChecker
    ) throws InvalidConfigException {
        File templateFile = customObjectManager.getGlobalObjects().getTemplateFileForPreset(
            presetFolderName, templateName, bteRootFolder);

        // Load the template from the found file, or fall back to a dummy file with the template filename pattern
        File fileToLoad = templateFile != null ? templateFile : new File(type.getFileNameForTemplate(templateName));

        StructuredCustomObject template = (StructuredCustomObject) customObjectManager.getObjectLoaders()
            .get(type.getType().toLowerCase())
            .loadFromFile(templateName, fileToLoad);

        if (template == null) {
            return null;
        }

        try (BlockFallbacks.Scope ignored = customObjectManager.getGlobalObjects()
                .getBlockFallbacks(presetFolderName, isGlobal, bteRootFolder).enter()) {
            return template.onEnable(presetFolderName, bteRootFolder, customObjectManager, materialReader, resourcesManager, modLoadedChecker)
                ? template : null;
        }
    }

    /**
     * Creates a default template BO3/BO4 for use when no template file is specified.
     * The template provides default config values that ObjectCreator.makeNewConfig will clone.
     */
    private static StructuredCustomObject createDefaultTemplate(
        ObjectType type, String objectName, Path objectPath,
        String presetFolderName, Path bteRootFolder,
        CustomObjectManager customObjectManager, IMaterialReader materialReader,
        CustomObjectResourcesManager resourcesManager, IModLoadedChecker modLoadedChecker
    ) throws InvalidConfigException {
        // Create a BO3/BO4 from a non-existent file path — this gives us default settings
        String dummyName = objectName + "_template_tmp";
        Path dummyPath = objectPath.resolve(dummyName + "." + type.getType());
        File dummyFile = dummyPath.toFile();

        StructuredCustomObject template = (StructuredCustomObject) customObjectManager.getObjectLoaders()
            .get(type.getType().toLowerCase())
            .loadFromFile(dummyName, dummyFile);

        if (template == null) {
            return null;
        }

        template.onEnable(presetFolderName, bteRootFolder, customObjectManager, materialReader, resourcesManager, modLoadedChecker);
        return template;
    }
}
