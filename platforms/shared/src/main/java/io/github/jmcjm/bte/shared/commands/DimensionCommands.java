package io.github.jmcjm.bte.shared.commands;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.dimensions.DimensionInfo;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.shared.dimensions.DimensionKeys;
import io.github.jmcjm.bte.shared.dimensions.DimensionManager;
import io.github.jmcjm.bte.shared.dimensions.FixedSpawnPoint;
import io.github.jmcjm.bte.shared.dimensions.PlatformDimensionHelper;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.function.ToIntFunction;

public class DimensionCommands {

    private static final SuggestionProvider<CommandSourceStack> PRESET_SUGGESTIONS = SuggestionProviders.serverOnly((server, context, builder) -> {
        List<String> presets = BTE.getEngine().getDimensionPresetLoader().getAllDimensionPresets().stream()
                .map(DimensionPreset::getFolderName)
                .toList();
        return SuggestionContext.suggest(presets, builder);
    });

    private static final SuggestionProvider<CommandSourceStack> DIMENSION_SUGGESTIONS = SuggestionProviders.serverOnly((server, context, builder) -> {
        List<String> dimensions = new ArrayList<>();
        dimensions.add("overworld");
        dimensions.add("the_nether");
        dimensions.add("the_end");
        DimensionManager mgr = BTECommandRegistrar.getDimensionManager();
        if (mgr != null) {
            mgr.listDimensions().stream()
                    .map(DimensionInfo::getName)
                    .forEach(dimensions::add);
        }
        return SuggestionContext.suggest(dimensions, builder);
    });

    public static void register(LiteralArgumentBuilder<CommandSourceStack> bteCommand) {
        bteCommand
            .then(Commands.literal("dimension")
                .then(Commands.literal("create")
                    .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                    .then(Commands.argument("preset", StringArgument.string())
                        .suggests(PRESET_SUGGESTIONS)
                        .executes(ctx -> outsideLevelTick(ctx, DimensionCommands::createDimension))))
                .then(Commands.literal("delete")
                    .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                    .then(Commands.argument("dimension", StringArgument.string())
                        .suggests(DIMENSION_SUGGESTIONS)
                        .executes(ctx -> outsideLevelTick(ctx, c -> deleteDimension(c, false, false)))
                        .then(Commands.literal("--purge")
                            .executes(ctx -> outsideLevelTick(ctx, c -> deleteDimension(c, true, false)))
                            .then(Commands.literal("--confirm")
                                .executes(ctx -> outsideLevelTick(ctx, c -> deleteDimension(c, true, true)))))))
                .then(Commands.literal("list")
                    .executes(DimensionCommands::listDimensions))
                .then(Commands.literal("info")
                    .then(Commands.argument("dimension", StringArgument.string())
                        .suggests(DIMENSION_SUGGESTIONS)
                        .executes(DimensionCommands::dimensionInfo))))
            .then(Commands.literal("tp")
                .then(Commands.argument("dimension", StringArgument.string())
                    .suggests(DIMENSION_SUGGESTIONS)
                    .executes(DimensionCommands::teleport)));
    }

    private static DimensionManager getManager(CommandContext<CommandSourceStack> ctx) {
        DimensionManager mgr = BTECommandRegistrar.getDimensionManager();
        if (mgr == null) {
            ctx.getSource().sendFailure(Component.literal("Dimension manager not initialized"));
        }
        return mgr;
    }

    /** The result of {@code command}, or 1 when a command block runs it and it has to wait for the end of the level tick. */
    private static int outsideLevelTick(CommandContext<CommandSourceStack> ctx, ToIntFunction<CommandContext<CommandSourceStack>> command) {
        DimensionManager manager = getManager(ctx);
        if (manager == null) return 0;

        if (manager.areLevelsTicking()) {
            manager.runOutsideLevelTick(() -> command.applyAsInt(ctx));
            return 1;
        }
        return command.applyAsInt(ctx);
    }

    private static int createDimension(CommandContext<CommandSourceStack> ctx) {
        DimensionManager manager = getManager(ctx);
        if (manager == null) return 0;

        String presetName = StringArgument.getString(ctx, "preset");
        var result = manager.createDimension(presetName);

        if (result.success()) {
            ctx.getSource().sendSuccess(() -> Component.literal(
                    "Created dimension otg:" + result.info().getName() + " (seed: " + result.info().getSeed() + ")\n" +
                    "Use /otg tp " + result.info().getName() + " to teleport there."
            ), true);
            return 1;
        } else {
            ctx.getSource().sendFailure(Component.literal(result.error()));
            return 0;
        }
    }

    private static int deleteDimension(CommandContext<CommandSourceStack> ctx, boolean purge, boolean confirmed) {
        DimensionManager manager = getManager(ctx);
        if (manager == null) return 0;

        String dimensionName = StringArgument.getString(ctx, "dimension");
        var result = manager.deleteDimension(dimensionName, purge, confirmed);

        if (result.needsConfirmation()) {
            ctx.getSource().sendFailure(Component.literal(
                    "WARNING: This will permanently delete all world data for otg:" + result.dimensionName() + "\n" +
                    "Type '/otg dimension delete " + result.dimensionName() + " --purge --confirm' to proceed"
            ));
            return 0;
        }

        if (result.success()) {
            String message = "Deleted dimension otg:" + result.dimensionName();
            if (result.playersRelocated() > 0) {
                message = "Teleported " + result.playersRelocated() + " players to overworld\n" + message;
            }
            if (result.purged()) {
                message += "\nPurged world data";
            }
            final String finalMessage = message;
            ctx.getSource().sendSuccess(() -> Component.literal(finalMessage), true);
            return 1;
        } else {
            ctx.getSource().sendFailure(Component.literal(result.error()));
            return 0;
        }
    }

    private static int listDimensions(CommandContext<CommandSourceStack> ctx) {
        DimensionManager manager = getManager(ctx);
        if (manager == null) return 0;

        List<DimensionInfo> dimensions = manager.listDimensions();

        if (dimensions.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.literal("No OTG dimensions created"), false);
            return 1;
        }

        StringBuilder sb = new StringBuilder("OTG Dimensions (" + dimensions.size() + "):\n");
        for (DimensionInfo dim : dimensions) {
            sb.append("  - otg:").append(dim.getName())
              .append(" (").append(dim.getPreset()).append(")\n");
        }

        final String message = sb.toString().trim();
        ctx.getSource().sendSuccess(() -> Component.literal(message), false);
        return 1;
    }

    private static int dimensionInfo(CommandContext<CommandSourceStack> ctx) {
        DimensionManager manager = getManager(ctx);
        if (manager == null) return 0;

        String dimensionName = StringArgument.getString(ctx, "dimension");
        var infoOpt = manager.getDimensionInfo(dimensionName);

        if (infoOpt.isEmpty()) {
            ctx.getSource().sendFailure(Component.literal(
                    "Unknown dimension '" + dimensionName + "'. Use /otg dimension list"
            ));
            return 0;
        }

        DimensionInfo info = infoOpt.get();
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm");

        String message = String.format("""
                Dimension: otg:%s
                  Preset: %s
                  Seed: %d
                  Created: %s""",
                info.getName(),
                info.getPreset(),
                info.getSeed(),
                sdf.format(new Date(info.getCreated()))
        );

        ctx.getSource().sendSuccess(() -> Component.literal(message), false);
        return 1;
    }

    private static int teleport(CommandContext<CommandSourceStack> ctx) {
        String dimensionName = StringArgument.getString(ctx, "dimension");

        if (!(ctx.getSource().getEntity() instanceof ServerPlayer player)) {
            ctx.getSource().sendFailure(Component.literal("This command can only be used by players"));
            return 0;
        }

        ResourceKey<Level> vanillaKey = getVanillaDimensionKey(dimensionName);
        if (vanillaKey != null) {
            ServerLevel targetLevel = player.level().getServer().getLevel(vanillaKey);
            if (targetLevel != null) {
                var spawn = FixedSpawnPoint.arrivalPoint(targetLevel).pos();
                player.teleportTo(targetLevel, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, Set.of(), player.getYRot(), player.getXRot(), true);
                ctx.getSource().sendSuccess(() -> Component.literal(
                        "Teleported to " + dimensionName
                ), false);
                return 1;
            } else {
                ctx.getSource().sendFailure(Component.literal("Dimension " + dimensionName + " is not loaded"));
                return 0;
            }
        }

        DimensionManager manager = getManager(ctx);
        if (manager == null) return 0;

        var infoOpt = manager.getDimensionInfo(dimensionName);
        if (infoOpt.isEmpty()) {
            // Try to find it as a generic dimension key (for dimensions not in storage)
            ResourceKey<Level> dimKey = DimensionKeys.bte(dimensionName);
            ServerLevel targetLevel = player.level().getServer().getLevel(dimKey);
            if (targetLevel != null) {
                var spawn = PlatformDimensionHelper.findSafeSpawn(targetLevel);
                player.teleportTo(targetLevel, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, Set.of(), player.getYRot(), player.getXRot(), true);
                ctx.getSource().sendSuccess(() -> Component.literal(
                        "Teleported to otg:" + dimensionName
                ), false);
                return 1;
            }

            ctx.getSource().sendFailure(Component.literal(
                    "Unknown dimension '" + dimensionName + "'. Use /otg dimension list"
            ));
            return 0;
        }

        manager.teleportPlayer(player, dimensionName);
        ctx.getSource().sendSuccess(() -> Component.literal(
                "Teleported to otg:" + infoOpt.get().getName()
        ), false);
        return 1;
    }

    private static ResourceKey<Level> getVanillaDimensionKey(String name) {
        return switch (name.toLowerCase()) {
            case "overworld", "minecraft:overworld" -> Level.OVERWORLD;
            case "the_nether", "nether", "minecraft:the_nether" -> Level.NETHER;
            case "the_end", "end", "minecraft:the_end" -> Level.END;
            default -> null;
        };
    }
}
