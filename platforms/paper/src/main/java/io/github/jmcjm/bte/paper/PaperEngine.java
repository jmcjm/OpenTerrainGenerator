package io.github.jmcjm.bte.paper;

import io.github.jmcjm.bte.BTEEngine;
import io.github.jmcjm.bte.paper.biome.PaperBiome;
import io.github.jmcjm.bte.paper.util.PaperModLoadedChecker;
import io.github.jmcjm.bte.shared.biome.SharedDimensionPresetBiomeLoader;
import io.github.jmcjm.bte.shared.materials.SharedMaterials;
import io.github.jmcjm.bte.util.BTELog;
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

public class PaperEngine extends BTEEngine {
    private static final String PLUGIN_NAME = "OpenTerrainGenerator";

    private final Path pluginJar;

    protected PaperEngine(Path bteRootFolder, Path pluginJar) {
        super(
                BTELog.getLogger(),
                bteRootFolder,
                new PaperModLoadedChecker(),
                new SharedDimensionPresetBiomeLoader(bteRootFolder, new PaperBiome.Adapter())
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
            if (dependsOnBTE(plugin.getMeta())) {
                jars.add(plugin.getSource().toFile());
            }
        }
        return List.copyOf(jars);
    }

    private static boolean dependsOnBTE(PluginMeta plugin) {
        // PluginMeta leaves out the dependencies of a Paper plugin that do not join its classpath.
        if (plugin instanceof PaperPluginMeta paperPlugin) {
            return paperPlugin.getServerDependencies().containsKey(PLUGIN_NAME) || paperPlugin.getBootstrapDependencies().containsKey(PLUGIN_NAME);
        }
        return plugin.getPluginDependencies().contains(PLUGIN_NAME) || plugin.getPluginSoftDependencies().contains(PLUGIN_NAME);
    }
}
