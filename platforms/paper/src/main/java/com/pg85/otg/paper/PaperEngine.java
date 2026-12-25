package com.pg85.otg.paper;

import com.pg85.otg.OTGEngine;
import com.pg85.otg.paper.biome.PaperBiome;
import com.pg85.otg.paper.util.PaperModLoadedChecker;
import com.pg85.otg.shared.biome.SharedDimensionPresetBiomeLoader;
import com.pg85.otg.shared.materials.SharedMaterials;
import com.pg85.otg.util.OTGLog;
import io.papermc.paper.plugin.configuration.PluginMeta;
import io.papermc.paper.plugin.entrypoint.Entrypoint;
import io.papermc.paper.plugin.entrypoint.LaunchEntryPointHandler;
import io.papermc.paper.plugin.provider.PluginProvider;
import io.papermc.paper.plugin.provider.configuration.PaperPluginMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class PaperEngine extends OTGEngine {
    private static final String PLUGIN_NAME = "OpenTerrainGenerator";

    private final Path pluginJar;

    protected PaperEngine(Path otgRootFolder, Path pluginJar) {
        super(
                OTGLog.getLogger(),
                otgRootFolder,
                new PaperModLoadedChecker(),
                new SharedDimensionPresetBiomeLoader(otgRootFolder, new PaperBiome.Adapter())
        );
        this.pluginJar = pluginJar;
    }

    @Override
    public void onStart() {
        SharedMaterials.init();
        super.onStart();
    }

    @Override
    public File getJarFileFromModLoader() {
        return this.pluginJar.toFile();
    }

    /**
     * The engine starts before any plugin is enabled, so the plugin manager does not know them yet. Paper has read the
     * metadata of every plugin by then.
     */
    @Override
    public List<File> getPresetJarsFromModLoader() {
        Set<File> jars = new LinkedHashSet<>();
        for (PluginProvider<JavaPlugin> plugin : LaunchEntryPointHandler.INSTANCE.get(Entrypoint.PLUGIN).getRegisteredProviders()) {
            if (dependsOnOTG(plugin.getMeta())) {
                jars.add(plugin.getSource().toFile());
            }
        }
        return List.copyOf(jars);
    }

    private static boolean dependsOnOTG(PluginMeta plugin) {
        // PluginMeta leaves out the dependencies of a Paper plugin that do not join its classpath.
        if (plugin instanceof PaperPluginMeta paperPlugin) {
            return paperPlugin.getServerDependencies().containsKey(PLUGIN_NAME) || paperPlugin.getBootstrapDependencies().containsKey(PLUGIN_NAME);
        }
        return plugin.getPluginDependencies().contains(PLUGIN_NAME) || plugin.getPluginSoftDependencies().contains(PLUGIN_NAME);
    }
}
