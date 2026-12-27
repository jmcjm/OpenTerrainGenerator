package io.github.jmcjm.bte.shared.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.jmcjm.bte.shared.dimensions.DimensionManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

public class BTECommandRegistrar {
    private static volatile CommandWorldAccessor worldAccessor;
    private static volatile DimensionManager dimensionManager;

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandWorldAccessor accessor) {
        dispatcher.register(create(accessor));
    }

    /** Builds the {@code /bte} command. */
    public static LiteralArgumentBuilder<CommandSourceStack> create(CommandWorldAccessor accessor) {
        worldAccessor = accessor;
        var bteCommand = Commands.literal("bte");
        FlushCacheCommand.register(bteCommand);
        SpawnCommand.register(bteCommand);
        StructureCommand.register(bteCommand);
        ExportCommand.register(bteCommand);
        ExportBO4DataCommand.register(bteCommand);
        DimensionCommands.register(bteCommand);
        return bteCommand;
    }

    public static void setDimensionManager(DimensionManager manager) {
        dimensionManager = manager;
    }

    public static DimensionManager getDimensionManager() {
        return dimensionManager;
    }

    public static CommandWorldAccessor getWorldAccessor() {
        return worldAccessor;
    }
}
