package com.pg85.otg.paper;

import com.pg85.otg.OTG;
import com.pg85.otg.constants.Constants;
import com.pg85.otg.paper.biome.OTGPaperBiomeProvider;
import com.pg85.otg.paper.commands.PaperCommandWorldAccessor;
import com.pg85.otg.paper.gen.OTGPaperChunkGenerator;
import com.pg85.otg.paper.portals.ModPortalBlocks;
import com.pg85.otg.paper.registry.BiomeTagHandler;
import com.pg85.otg.paper.registry.PresetDatapack;
import com.pg85.otg.shared.biome.SharedDimensionPresetBiomeLoader;
import com.pg85.otg.shared.commands.OTGCommandRegistrar;
import com.pg85.otg.shared.materials.SharedMaterialReader;
import com.pg85.otg.shared.util.OTGLogger;
import com.pg85.otg.util.OTGLog;
import com.pg85.otg.util.OTGMaterialReader;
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
 * Registers OTG's generator while the built-in registries are still open, under the same id as in the mod. The engine
 * itself starts with the first scan of the datapacks: by then the built-in registries are complete, as they are when a mod
 * starts, and the presets are needed for the datapack that {@link PresetDatapack} adds.
 */
@SuppressWarnings("UnstableApiUsage")
public final class OTGBootstrap implements PluginBootstrap {

    @Override
    public void bootstrap(BootstrapContext context) {
        OTGLog.setLogger(new OTGLogger());
        // Vanilla loads Blocks before anything else. Its initializer waits for worker threads that load Items, so it
        // deadlocks when Items is what loads it, which the codecs below could cause.
        Objects.requireNonNull(Blocks.AIR);

        Identifier id = Identifier.fromNamespaceAndPath(Constants.MOD_ID_SHORT, Constants.MOD_ID_SHORT);
        Registry.register(BuiltInRegistries.BIOME_SOURCE, id, OTGPaperBiomeProvider.CODEC);
        Registry.register(BuiltInRegistries.CHUNK_GENERATOR, id, OTGPaperChunkGenerator.CODEC);
        ModPortalBlocks.addAliases();

        var events = context.getLifecycleManager();
        PresetDatapack datapack = new PresetDatapack(context.getDataDirectory().resolve("generated-datapack"), () -> startEngine(context));
        // Late, so that the packs other plugins discover are there for template biomes and features.
        events.registerEventHandler(LifecycleEvents.DATAPACK_DISCOVERY.newHandler(datapack::discover).priority(1000));
        BiomeTagHandler.register(events);
        events.registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            event.registrar().register(context.getPluginMeta(), command(), "OpenTerrainGenerator commands", List.of());
            OTGLog.info("Registered OTG commands");
        });
    }

    private static void startEngine(BootstrapContext context) {
        OTGLog.info("OTG Engine starting");
        OTGMaterialReader.set(new SharedMaterialReader());
        // The mods set this once vanilla's biome bootstrap ran; PresetDatapack supplies the lookups here.
        SharedDimensionPresetBiomeLoader.BIOME_DATA_INITIALIZED = true;
        OTG.startEngine(new PaperEngine(context.getDataDirectory(), context.getPluginSource()));
        OTGLog.info("OTG Engine started");
    }

    /** The server's command source implements the API's, and Paper unwraps the nodes to the server's again. */
    @SuppressWarnings("unchecked")
    private static LiteralCommandNode<CommandSourceStack> command() {
        return (LiteralCommandNode<CommandSourceStack>) (LiteralCommandNode<?>) OTGCommandRegistrar.create(new PaperCommandWorldAccessor()).build();
    }
}
