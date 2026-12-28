package io.github.jmcjm.bte.paper;

import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.paper.biome.BTEPaperBiomeProvider;
import io.github.jmcjm.bte.paper.commands.PaperCommandWorldAccessor;
import io.github.jmcjm.bte.paper.gen.BTEPaperChunkGenerator;
import io.github.jmcjm.bte.paper.portals.ModPortalBlocks;
import io.github.jmcjm.bte.paper.registry.BiomeTagHandler;
import io.github.jmcjm.bte.paper.registry.PresetDatapack;
import io.github.jmcjm.bte.shared.biome.SharedDimensionPresetBiomeLoader;
import io.github.jmcjm.bte.shared.commands.BTECommandRegistrar;
import io.github.jmcjm.bte.shared.dimensions.OtgWorldCheck;
import io.github.jmcjm.bte.shared.materials.SharedMaterialReader;
import io.github.jmcjm.bte.shared.util.BTELogger;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.BTEMaterialReader;
import io.github.jmcjm.bte.util.BTEVersion;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.plugin.bootstrap.BootstrapContext;
import io.papermc.paper.plugin.bootstrap.PluginBootstrap;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;

import java.util.List;
import java.util.Objects;

/**
 * Registers BTE's generator while the built-in registries are still open, under the same id as in the mod. The engine
 * itself starts with the first scan of the datapacks: by then the built-in registries are complete, as they are when a mod
 * starts, and the presets are needed for the datapack that {@link PresetDatapack} adds.
 */
@SuppressWarnings("UnstableApiUsage")
public final class BTEBootstrap implements PluginBootstrap {

    @Override
    public void bootstrap(BootstrapContext context) {
        BTELog.setLogger(new BTELogger());
        ServerWorldFolder world = ServerWorldFolder.ofThisServer();
        if (OtgWorldCheck.refuses(world.path(), world.levelName())) {
            // An exception here would only disable the plugin, and the server would go on to convert the world.
            System.exit(0);
        }
        // Vanilla loads Blocks before anything else. Its initializer waits for worker threads that load Items, so it
        // deadlocks when Items is what loads it, which the codecs below could cause.
        Objects.requireNonNull(Blocks.AIR);

        Identifier id = Identifier.fromNamespaceAndPath(Constants.MOD_ID_SHORT, Constants.MOD_ID_SHORT);
        Registry.register(BuiltInRegistries.BIOME_SOURCE, id, BTEPaperBiomeProvider.CODEC);
        Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id, BTEPaperChunkGenerator.CODEC);
        ModPortalBlocks.addAliases();

        var events = context.getLifecycleManager();
        PresetDatapack datapack = new PresetDatapack(context.getDataDirectory().resolve("generated-datapack"), () -> startEngine(context));
        // Late, so that the packs other plugins discover are there for template biomes and features.
        events.registerEventHandler(LifecycleEvents.DATAPACK_DISCOVERY.newHandler(datapack::discover).priority(1000));
        BiomeTagHandler.register(events);
        events.registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            event.registrar().register(context.getPluginMeta(), command(), "BetterTerrainEngine commands", List.of());
            BTELog.info("Registered BTE commands");
        });
    }

    private static void startEngine(BootstrapContext context) {
        BTELog.info("BTE Engine starting, version {}", BTEVersion.NAME);
        BTEMaterialReader.set(new SharedMaterialReader());
        // The mods set this once vanilla's biome bootstrap ran; PresetDatapack supplies the lookups here.
        SharedDimensionPresetBiomeLoader.BIOME_DATA_INITIALIZED = true;
        BTE.startEngine(new PaperEngine(context.getDataDirectory(), context.getPluginSource()));
        BTELog.info("BTE Engine started");
    }

    /** The server's command source implements the API's, and Paper unwraps the nodes to the server's again. */
    @SuppressWarnings("unchecked")
    private static LiteralCommandNode<CommandSourceStack> command() {
        return (LiteralCommandNode<CommandSourceStack>) (LiteralCommandNode<?>) BTECommandRegistrar.create(new PaperCommandWorldAccessor()).build();
    }
}
