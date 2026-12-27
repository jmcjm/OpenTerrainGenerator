package io.github.jmcjm.bte.shared.commands;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.github.jmcjm.bte.BTE;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

public class FlushCacheCommand {
    public static void register(LiteralArgumentBuilder<CommandSourceStack> bteCommand) {
        bteCommand.then(
            Commands.literal("flushcache")
                .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .executes(ctx -> {
                    BTE.getEngine().getCustomObjectManager().reloadCustomObjectFiles();
                    ctx.getSource().sendSuccess(
                        () -> Component.literal("OTG custom object cache flushed. Objects will reload on next use."),
                        true
                    );
                    return 1;
                })
        );
    }
}
