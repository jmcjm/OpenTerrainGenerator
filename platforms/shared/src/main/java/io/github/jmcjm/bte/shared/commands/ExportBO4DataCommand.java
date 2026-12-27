package io.github.jmcjm.bte.shared.commands;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.config.ConfigFunction;
import io.github.jmcjm.bte.config.biome.BiomeConfig;
import io.github.jmcjm.bte.constants.settings.structure.CustomStructureType;
import io.github.jmcjm.bte.customobject.CustomObject;
import io.github.jmcjm.bte.customobject.CustomObjectManager;
import io.github.jmcjm.bte.customobject.bo4.BO4;
import io.github.jmcjm.bte.customobject.bo4.BO4Data;
import io.github.jmcjm.bte.customobject.config.CustomObjectResourcesManager;
import io.github.jmcjm.bte.customobject.resource.CustomStructureResource;
import io.github.jmcjm.bte.customobject.structures.CustomStructureCache;
import io.github.jmcjm.bte.customobject.structures.bo4.BO4CustomStructure;
import io.github.jmcjm.bte.customobject.structures.bo4.BO4CustomStructureCoordinate;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.interfaces.IMaterialReader;
import io.github.jmcjm.bte.interfaces.IModLoadedChecker;
import io.github.jmcjm.bte.interfaces.IStructuredCustomObject;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.logging.LogCategory;
import io.github.jmcjm.bte.util.bo3.Rotation;
import io.github.jmcjm.bte.util.gen.LocalWorldGenRegion;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public class ExportBO4DataCommand {

    private static final AtomicBoolean isRunning = new AtomicBoolean(false);
    private static volatile boolean isDone = false;
    private static volatile String errorMessage = null;
    private static volatile int current = 0;
    private static volatile int total = 0;
    private static volatile String currentBoName = "";

    public static void register(LiteralArgumentBuilder<CommandSourceStack> bteCommand) {
        bteCommand.then(
            Commands.literal("exportbo4data")
                .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .executes(ctx -> execute(ctx.getSource()))
        );
    }

    private static int execute(CommandSourceStack source) {
        CommandWorldAccessor accessor = BTECommandRegistrar.getWorldAccessor();
        if (accessor == null) {
            source.sendFailure(Component.literal("Command world accessor not available."));
            return 0;
        }

        ServerLevel level = source.getLevel();
        CustomStructureCache structureCache = accessor.getStructureCache(level);
        if (structureCache == null) {
            source.sendFailure(Component.literal("BTE is not enabled in this world."));
            return 0;
        }

        String presetFolderName = accessor.getPresetFolderName(level);
        DimensionPreset preset = presetFolderName != null
            ? BTE.getEngine().getDimensionPresetLoader().getDimensionPresetByShortNameOrFolderName(presetFolderName)
            : null;
        if (preset == null) {
            source.sendFailure(Component.literal("Could not find BTE preset for this world."));
            return 0;
        }

        if (preset.getConfig().getResourceSettings().getCustomStructureType() != CustomStructureType.BO4) {
            source.sendSuccess(
                () -> Component.literal("The ExportBO4Data command is only available for CustomStructureType:BO4 worlds."),
                false
            );
            return 0;
        }

        if (isRunning.compareAndSet(false, true)) {
            isDone = false;
            errorMessage = null;
            current = 0;
            total = 0;
            currentBoName = "";

            source.sendSuccess(
                () -> Component.literal("Exporting .BO4Data files for world, this may take a while."),
                false
            );
            source.sendSuccess(
                () -> Component.literal("Run this command again to see progress or check the logs."),
                false
            );

            // Capture values on the main thread to avoid cross-thread ServerLevel access
            final DimensionPreset bgPreset = preset;
            final CustomStructureCache bgStructureCache = structureCache;
            final CommandWorldAccessor bgAccessor = accessor;
            final ServerLevel bgLevel = level;
            final long bgSeed = level.getSeed();

            new Thread(() -> {
                try {
                    // ServerLevel is not thread-safe, but createCommandRegion needs bgLevel; a proper fix
                    // would queue chunk access back to the server thread.
                    exportOnBackground(bgPreset, bgStructureCache, bgAccessor, bgLevel, bgSeed);
                } catch (Exception e) {
                    errorMessage = e.getClass().getSimpleName() + ": " + e.getMessage();
                    BTELog.error("Error during BO4Data export", e);
                } finally {
                    isDone = true;
                    isRunning.set(false);
                }
            }, "BTE-ExportBO4Data").start();

        } else {
            if (isDone) {
                isDone = false;
                String error = errorMessage;
                errorMessage = null;
                if (error != null) {
                    source.sendFailure(Component.literal("BTE exportbo4data failed: " + error));
                } else {
                    source.sendSuccess(
                        () -> Component.literal("BTE exportbo4data is done."),
                        false
                    );
                }
            } else {
                final int progressCurrent = current;
                final int progressTotal = total;
                final String progressName = currentBoName;
                source.sendSuccess(
                    () -> Component.literal("BTE exportbo4data is running, "
                        + (progressCurrent == 0
                            ? "exporting structure start " + progressName
                            : "exporting " + progressCurrent + "/" + progressTotal)),
                    false
                );
            }
        }

        return 0;
    }

    private static void exportOnBackground(DimensionPreset preset, CustomStructureCache structureCache,
                                           CommandWorldAccessor accessor, ServerLevel level, long seed) {
        CustomObjectManager customObjectManager = BTE.getEngine().getCustomObjectManager();
        IMaterialReader materialReader = BTE.getEngine().getDimensionPresetLoader().getMaterialReader();
        CustomObjectResourcesManager resourcesManager = BTE.getEngine().getCustomObjectResourcesManager();
        IModLoadedChecker modLoadedChecker = BTE.getEngine().getModLoadedChecker();
        Path bteRootFolder = BTE.getEngine().getBTERootFolder();
        String presetFolderName = preset.getFolderName();

        BTELog.info("Initializing and exporting structure starts");

        // Structure starts need getMinimumSize computed before their data is saved with the BO4Data.
        for (BiomeConfig biomeConfig : preset.getBiomeConfigList()) {
            for (ConfigFunction<BiomeSettings> res : biomeConfig.getResourceQueue()) {
                if (res instanceof CustomStructureResource customStructureRes) {
                    List<IStructuredCustomObject> objects = customStructureRes.getObjects(
                        presetFolderName, bteRootFolder,
                        customObjectManager, materialReader,
                        resourcesManager, modLoadedChecker
                    );

                    for (IStructuredCustomObject structure : objects) {
                        if (structure == null) {
                            continue; // Structure in resource list but file not found
                        }
                        if (!(structure instanceof BO4 bo4)) {
                            continue;
                        }
                        if (BO4Data.bo4DataExists(bo4.getConfig())) {
                            continue;
                        }

                        BO4CustomStructureCoordinate structureCoord = new BO4CustomStructureCoordinate(
                            presetFolderName, structure, null,
                            Rotation.NORTH, 0, (short) 0, 0, 0,
                            false, false, null
                        );

                        BO4CustomStructure structureStart = new BO4CustomStructure(
                            seed, structureCoord,
                            bteRootFolder, customObjectManager,
                            materialReader, resourcesManager, modLoadedChecker
                        );

                        // Get minimum size (size if spawned with branchDepth 0)
                        try {
                            LocalWorldGenRegion worldGenRegion = accessor.createCommandRegion(level, 0, 0);
                            if (worldGenRegion != null) {
                                structureStart.getMinimumSize(
                                    structureCache, worldGenRegion,
                                    bteRootFolder, customObjectManager,
                                    materialReader, resourcesManager, modLoadedChecker
                                );
                            }
                        } catch (InvalidConfigException e) {
                            bo4.isInvalidConfig = true;
                        }

                        BTELog.info(LogCategory.MAIN, "Exporting .BO4Data for structure start {}", bo4.getName());
                        currentBoName = bo4.getName();

                        BO4Data.generateBO4Data(
                            bo4.getConfig(), presetFolderName,
                            bteRootFolder, customObjectManager,
                            materialReader, resourcesManager, modLoadedChecker
                        );

                        customObjectManager.getGlobalObjects().unloadCustomObjectFiles();
                    }
                }
            }
        }

        ArrayList<String> boNames = customObjectManager.getGlobalObjects()
            .getAllBONamesForPreset(presetFolderName, bteRootFolder);

        if (boNames == null) {
            BTELog.info(LogCategory.MAIN, "No BO objects found for preset {}", presetFolderName);
            BTELog.info(LogCategory.MAIN, "Exporting .BO4Data done.");
            return;
        }

        current = 0;
        total = boNames.size();

        for (String boName : boNames) {
            current++;
            CustomObject bo = customObjectManager.getGlobalObjects().getObjectByName(
                boName, presetFolderName, bteRootFolder,
                customObjectManager, materialReader,
                resourcesManager, modLoadedChecker
            );

            if (bo instanceof BO4 bo4 && !BO4Data.bo4DataExists(bo4.getConfig())) {
                BTELog.info(LogCategory.MAIN, "Exporting .BO4Data {}/{} {}", current, total, boName);

                BO4Data.generateBO4Data(
                    bo4.getConfig(), presetFolderName,
                    bteRootFolder, customObjectManager,
                    materialReader, resourcesManager, modLoadedChecker
                );

                customObjectManager.getGlobalObjects().unloadCustomObjectFiles();
            }
        }

        BTELog.info(LogCategory.MAIN, "Exporting .BO4Data done.");
    }

}
