package io.github.jmcjm.bte.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.server.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import org.jspecify.annotations.Nullable;

@Mixin(Minecraft.class)
public interface MinecraftClientAccessor {

    @Accessor("singleplayerServer")
    void bte$setSingleplayerServer(@Nullable IntegratedServer server);

    @Accessor("isLocalServer")
    void bte$setIsLocalServer(boolean local);

    @Invoker("updateLevelInEngines")
    void bte$updateLevelInEngines(@Nullable ClientLevel level);
}
