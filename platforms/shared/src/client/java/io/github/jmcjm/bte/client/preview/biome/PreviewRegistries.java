package io.github.jmcjm.bte.client.preview.biome;

import io.github.jmcjm.bte.util.BTELog;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.LayeredRegistryAccess;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.server.RegistryLayer;
import net.minecraft.server.WorldLoader;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.CloseableResourceManager;
import net.minecraft.tags.TagLoader;
import net.minecraft.util.Util;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/**
 * The registries a world would have: features, noises and the noise settings of the presets. They come from the open
 * world, or are loaded once as for a new world.
 */
public final class PreviewRegistries {

    private static @Nullable CompletableFuture<RegistryAccess> loaded;

    private PreviewRegistries() {}

    /** Render thread only. */
    public static CompletableFuture<RegistryAccess> get() {
        Minecraft minecraft = Minecraft.getInstance();
        IntegratedServer server = minecraft.getSingleplayerServer();
        if (server != null) {
            return CompletableFuture.completedFuture(server.registryAccess());
        }
        if (loaded == null || loaded.isCompletedExceptionally()) {
            loaded = load(minecraft);
        }
        return loaded;
    }

    /** The presets have changed, and with them the noise settings. */
    public static void forget() {
        loaded = null;
    }

    // The first half of WorldLoader.load, which also reads recipes, loot tables and functions.
    private static CompletableFuture<RegistryAccess> load(Minecraft minecraft) {
        long start = Util.getMillis();
        PackFolder folder = PackFolder.create();
        CloseableResourceManager resources;
        try {
            resources = new WorldLoader.PackConfig(ServerPacksSource.createPackRepository(folder.access()),
                    WorldDataConfiguration.DEFAULT, false, false).createResourceManager().getSecond();
        } catch (RuntimeException e) {
            folder.delete();
            throw e;
        }
        return CompletableFuture.supplyAsync(() -> {
            LayeredRegistryAccess<RegistryLayer> layers = RegistryLayer.createRegistryAccess();
            List<Registry.PendingTags<?>> tags = TagLoader.loadTagsForExistingRegistries(resources, layers.getLayer(RegistryLayer.STATIC));
            List<HolderLookup.RegistryLookup<?>> context = TagLoader.buildUpdatedLookups(layers.getAccessForLoading(RegistryLayer.WORLD), tags);
            return RegistryDataLoader.load(resources, context, RegistryDataLoader.WORLD_REGISTRIES, Util.backgroundExecutor())
                    .thenApplyAsync(world -> {
                        // On a server the tags of its blocks are bound already.
                        if (minecraft.level == null) {
                            tags.forEach(Registry.PendingTags::apply);
                        }
                        BTELog.info("Loaded the registries for biome previews in {} ms", Util.getMillis() - start);
                        return (RegistryAccess) layers.replaceFrom(RegistryLayer.WORLD, world).compositeAccess();
                    }, minecraft);
        }, Util.backgroundExecutor()).thenCompose(registries -> registries).whenComplete((registries, failure) -> {
            resources.close();
            folder.delete();
        });
    }

    /** The game looks for the data packs of a world in its folder, so there has to be one. */
    private record PackFolder(Path path, LevelStorageSource.LevelStorageAccess access) {

        static PackFolder create() {
            try {
                Path path = Files.createTempDirectory("otg-preview");
                return new PackFolder(path, LevelStorageSource.createDefault(path).createAccess("registries"));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        void delete() {
            this.access.safeClose();
            try (Stream<Path> files = Files.walk(this.path)) {
                for (Path file : files.sorted(Comparator.reverseOrder()).toList()) {
                    Files.delete(file);
                }
            } catch (IOException e) {
                BTELog.warn("Could not delete the temporary folder {}: {}", this.path, e.toString());
            }
        }
    }
}
