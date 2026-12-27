package io.github.jmcjm.bte.shared.commands;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.constants.settings.structure.CustomStructureType;
import io.github.jmcjm.bte.customobject.CustomObject;
import io.github.jmcjm.bte.customobject.CustomObjectCollection;
import io.github.jmcjm.bte.customobject.bo4.BO4;
import io.github.jmcjm.bte.customobject.structures.CustomStructureCache;
import io.github.jmcjm.bte.util.ChunkCoordinate;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.logging.LogCategory;
import io.github.jmcjm.bte.util.bo3.Rotation;
import io.github.jmcjm.bte.util.gen.LocalWorldGenRegion;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class SpawnCommand {

    private static final SuggestionProvider<CommandSourceStack> PRESET_SUGGESTIONS = SuggestionProviders.serverOnly((server, ctx, builder) -> {
        List<String> names = new ArrayList<>(BTE.getEngine().getDimensionPresetLoader().getAllDimensionPresetFolderNames());
        return SuggestionContext.suggest(names, builder);
    });

    private static final SuggestionProvider<CommandSourceStack> OBJECT_SUGGESTIONS = SuggestionProviders.serverOnly((server, ctx, builder) -> {
        String presetName;
        try {
            presetName = StringArgument.getString(ctx, "preset");
        } catch (IllegalArgumentException e) {
            presetName = BTE.getEngine().getDimensionPresetLoader().getDefaultDimensionPresetFolderName();
        }

        CustomObjectCollection objects = BTE.getEngine().getCustomObjectManager().getGlobalObjects();
        List<String> objectNames = new ArrayList<>();

        ArrayList<String> presetObjects = objects.getAllBONamesForPreset(presetName, BTE.getEngine().getBTERootFolder());
        if (presetObjects != null) {
            objectNames.addAll(presetObjects);
        }

        ArrayList<String> globalObjects = objects.getGlobalObjectNames(BTE.getEngine().getBTERootFolder());
        if (globalObjects != null) {
            objectNames.addAll(globalObjects);
        }

        return SuggestionContext.suggest(objectNames, builder);
    });

    private static final SuggestionProvider<CommandSourceStack> ROTATION_SUGGESTIONS = SuggestionProviders.serverOnly((server, ctx, builder) ->
        SuggestionContext.suggest(new String[]{"NORTH", "SOUTH", "EAST", "WEST"}, builder));

    public static void register(LiteralArgumentBuilder<CommandSourceStack> bteCommand) {
        bteCommand.then(
            Commands.literal("spawn")
                .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .then(
                    Commands.argument("preset", StringArgument.string())
                        .suggests(PRESET_SUGGESTIONS)
                        .then(
                            Commands.argument("object", StringArgument.string())
                                .suggests(OBJECT_SUGGESTIONS)
                                .executes(ctx -> execute(ctx, "NORTH"))
                                .then(
                                    Commands.argument("rotation", StringArgument.word())
                                        .suggests(ROTATION_SUGGESTIONS)
                                        .executes(ctx -> execute(ctx, StringArgument.getString(ctx, "rotation")))
                                )
                        )
                )
        );
    }

    private static int execute(CommandContext<CommandSourceStack> ctx, String rotationStr) {
        CommandSourceStack source = ctx.getSource();
        String presetName = StringArgument.getString(ctx, "preset");
        String objectName = StringArgument.getString(ctx, "object");

        Rotation rotation;
        try {
            rotation = Rotation.valueOf(rotationStr.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            source.sendFailure(Component.literal("Invalid rotation: " + rotationStr + ". Use NORTH, SOUTH, EAST, or WEST."));
            return 0;
        }

        CustomObject objectToSpawn = BTE.getEngine().getCustomObjectManager().getGlobalObjects().getObjectByName(
            objectName,
            presetName,
            BTE.getEngine().getBTERootFolder(),
            BTE.getEngine().getCustomObjectManager(),
            BTE.getEngine().getDimensionPresetLoader().getMaterialReader(),
            BTE.getEngine().getCustomObjectResourcesManager(),
            BTE.getEngine().getModLoadedChecker()
        );

        if (objectToSpawn == null) {
            source.sendFailure(Component.literal("Could not find object '" + objectName + "' in preset '" + presetName + "' or GlobalObjects."));
            return 0;
        }

        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("This command must be run by a player."));
            return 0;
        }

        ServerLevel level = source.getLevel();

        CommandWorldAccessor accessor = BTECommandRegistrar.getWorldAccessor();
        if (accessor == null) {
            source.sendFailure(Component.literal("Command world accessor not available."));
            return 0;
        }

        if (objectToSpawn instanceof BO4 bo4) {
            return executeBo4(source, player, level, accessor, bo4, presetName);
        } else {
            return executeBo3(source, player, level, accessor, objectToSpawn, rotation);
        }
    }

    /**
     * Handles BO4 structure plotting.
     * Branch BO4s (filename matching C[0-9]R[0-9]) are spawned directly at the player's chunk.
     * Full BO4 structures are plotted by searching outward for unpopulated chunks.
     */
    private static int executeBo4(CommandSourceStack source, ServerPlayer player, ServerLevel level,
                                  CommandWorldAccessor accessor, BO4 bo4, String presetName) {
        int playerX = player.getBlockX();
        int playerZ = player.getBlockZ();
        int chunkX = playerX >> 4;
        int chunkZ = playerZ >> 4;

        LocalWorldGenRegion region = accessor.createCommandRegion(level, chunkX, chunkZ);
        if (region == null) {
            source.sendFailure(Component.literal("Could not create world region. Is this an OTG world?"));
            return 0;
        }

        if (region.getConfig().getResourceSettings().getCustomStructureType() != CustomStructureType.BO4) {
            source.sendFailure(Component.literal(
                "Cannot spawn a BO4 structure in a CustomStructureType:BO3 world. " +
                "Use a BO3 instead, or set CustomStructureType:BO4 in the preset config."
            ));
            return 0;
        }

        CustomStructureCache cache = accessor.getStructureCache(level);
        if (cache == null) {
            source.sendFailure(Component.literal("Could not get structure cache. Is this an OTG world?"));
            return 0;
        }

        ChunkCoordinate playerChunk = ChunkCoordinate.fromBlockCoords(playerX, playerZ);

        try {
            // Branch BO4s are individual pieces, not structure starts: spawn them at the player's chunk like a BO3.
            if (bo4.getName().matches(".*C[0-9]([0-9]*)R[0-9]([0-9]*)$")) {
                int x = playerChunk.getBlockX() + bo4.getConfig().getminX();
                int z = playerChunk.getBlockZ() + bo4.getConfig().getminZ();
                int y = region.getHighestBlockAboveYAt(x, z);

                bo4.trySpawnAt(
                    presetName,
                    BTE.getEngine().getBTERootFolder(),
                    BTE.getEngine().getCustomObjectManager(),
                    BTE.getEngine().getDimensionPresetLoader().getMaterialReader(),
                    BTE.getEngine().getCustomObjectResourcesManager(),
                    BTE.getEngine().getModLoadedChecker(),
                    region,
                    new Random(level.getSeed()),
                    Rotation.NORTH,
                    playerChunk,
                    x, y, z,
                    null, // replaceAbove
                    null, // replaceBelow
                    false, // replaceWithBiomeBlocks
                    null, // replaceWithSurfaceBlock
                    null, // replaceWithGroundBlock
                    null, // replaceWithStoneBlock
                    false, // spawnUnderWater
                    region.getCachedBiomeProvider().getBiomeConfig(x, z).getSurfaceSettings().getWaterLevelMax(),
                    false, // isStructureAtSpawn
                    false, // doReplaceAboveBelowOnly
                    false  // doBiomeConfigReplaceBlocks
                );

                source.sendSuccess(
                    () -> Component.literal("Spawned BO4 branch " + bo4.getName() + " at [" + x + ", " + y + ", " + z + "]"),
                    true
                );
                return 1;
            }

            return new Bo4SpawnSearch(source, level, region, cache, bo4, playerChunk).run();

        } catch (Exception e) {
            source.sendFailure(Component.literal("Error spawning BO4: " + e.getMessage()));
            BTELog.error(LogCategory.CUSTOM_OBJECTS, "Failed to spawn BO4 structure", e);
            return 0;
        }
    }

    /**
     * Handles BO3 (and BO2) spawning via raycast + spawnForced.
     */
    private static int executeBo3(CommandSourceStack source, ServerPlayer player, ServerLevel level,
                                  CommandWorldAccessor accessor, CustomObject objectToSpawn, Rotation rotation) {
        Vec3 eyePos = player.getEyePosition(1.0F);
        Vec3 lookVec = player.getViewVector(1.0F);
        Vec3 endPos = eyePos.add(lookVec.x * 200.0, lookVec.y * 200.0, lookVec.z * 200.0);

        BlockHitResult hitResult = player.level().clip(new ClipContext(
            eyePos, endPos, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player
        ));

        if (hitResult.getType() == HitResult.Type.MISS) {
            source.sendFailure(Component.literal("No block in range (200 blocks). Look at a block and try again."));
            return 0;
        }

        int x = hitResult.getBlockPos().getX();
        int y = hitResult.getBlockPos().getY() + 1;
        int z = hitResult.getBlockPos().getZ();

        int chunkX = x >> 4;
        int chunkZ = z >> 4;

        LocalWorldGenRegion region = accessor.createCommandRegion(level, chunkX, chunkZ);
        if (region == null) {
            source.sendFailure(Component.literal("Could not create world region. Is this an OTG world?"));
            return 0;
        }

        try {
            boolean success = objectToSpawn.spawnForced(
                accessor.getStructureCache(level),
                region,
                new Random(level.getSeed()),
                rotation,
                x, y, z,
                true // allowReplaceBlocks
            );

            if (success) {
                source.sendSuccess(
                    () -> Component.literal("Spawned " + objectToSpawn.getName() + " at [" + x + ", " + y + ", " + z + "] facing " + rotation.name()),
                    true
                );
                return 1;
            } else {
                source.sendFailure(Component.literal("Failed to spawn " + objectToSpawn.getName() + " at [" + x + ", " + y + ", " + z + "]. Check SpawnLog for details."));
                return 0;
            }
        } catch (Exception e) {
            source.sendFailure(Component.literal("Error spawning object: " + e.getMessage()));
            BTELog.error(LogCategory.CUSTOM_OBJECTS, "Failed to spawn custom object", e);
            return 0;
        }
    }
}
