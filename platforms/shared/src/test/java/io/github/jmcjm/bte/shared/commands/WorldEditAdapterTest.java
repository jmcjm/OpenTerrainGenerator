package io.github.jmcjm.bte.shared.commands;

import net.minecraft.server.level.ServerPlayer;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.reflect.Modifier;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/** /bte export finds the player adapter in the WorldEdit release for this Minecraft version. */
class WorldEditAdapterTest {

    @ParameterizedTest
    @ValueSource(strings = {"com.sk89q.worldedit.fabric.FabricAdapter", "com.sk89q.worldedit.neoforge.NeoForgeAdapter"})
    void adapterTakesAServerPlayer(String adapterClassName) throws ReflectiveOperationException {
        Class<?> adapterClass = Class.forName(adapterClassName);
        var adaptPlayer = WorldEditHelper.findPlayerAdapter(adapterClass, ServerPlayer.class);
        if (!Modifier.isStatic(adaptPlayer.getModifiers())) {
            assertNotNull(WorldEditHelper.findInstanceGetter(adapterClass).invoke(null));
        }
    }
}
