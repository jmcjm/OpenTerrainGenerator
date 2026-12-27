package io.github.jmcjm.bte.shared.gen;

import io.github.jmcjm.bte.config.settings.biome.BiomeSettings;
import io.github.jmcjm.bte.config.settings.preset.GenerationSettings;
import io.github.jmcjm.bte.config.biome.BiomeGroupFunction;
import io.github.jmcjm.bte.interfaces.IBiome;
import io.github.jmcjm.bte.interfaces.ILayerSampler;
import io.github.jmcjm.bte.shared.biome.SharedBiome;
import io.github.jmcjm.bte.shared.biome.SharedBTEBiomeProvider;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntPredicate;
import java.util.stream.Stream;

/**
 * Where vanilla starts its spawn search. OTG 1.12 spawned outside the preset's oceans; here the start is the
 * closest chunk to 0,0 whose biomes are all outside them, found in the spiral of vanilla's biome search.
 */
public final class LandSpawnOrigin {
    /** OTG 1.12 searched 2048 blocks for a spawn biome. */
    static final int SEARCH_RADIUS_CHUNKS = 128;

    private LandSpawnOrigin() {
    }

    /**
     * A whole chunk, not the closest land cell: vanilla takes the first dry column of the chunk from its corner,
     * which next to the closest land cell is often a sandbank still in the ocean biome. The chunk's block biomes
     * are zoomed from its cells and a ring of one cell around them, so the ring is checked as well. Cells are
     * classified by the surface layer: a 3D biome below a raised isle's surface would hide the ocean isle.
     */
    public static ChunkPos find(SharedBTEBiomeProvider biomeSource, Set<ResourceKey<Biome>> oceanBiomes) {
        // BTE's biome source maps its ids to biomes when the possible biomes are first collected, and vanilla
        // asks for the origin before that.
        biomeSource.possibleBiomes();
        Int2ObjectMap<Holder<Biome>> biomes = biomeSource.getKeyLookup();
        IntPredicate ocean = id -> {
            Holder<Biome> biome = biomes.get(id);
            return biome == null || biome.unwrapKey().filter(oceanBiomes::contains).isPresent();
        };
        ILayerSampler surface = biomeSource.getSampler();
        for (BlockPos.MutableBlockPos chunk : BlockPos.spiralAround(BlockPos.ZERO, SEARCH_RADIUS_CHUNKS,
                Direction.EAST, Direction.SOUTH)) {
            if (isLand(surface, ocean, chunk.getX(), chunk.getZ())) {
                return new ChunkPos(chunk.getX(), chunk.getZ());
            }
        }
        return ChunkPos.ZERO;
    }

    private static boolean isLand(ILayerSampler surface, IntPredicate ocean, int chunkX, int chunkZ) {
        int quartX = QuartPos.fromSection(chunkX);
        int quartZ = QuartPos.fromSection(chunkZ);
        for (int dx = -1; dx <= 4; dx++) {
            for (int dz = -1; dz <= 4; dz++) {
                if (ocean.test(surface.sample(quartX + dx, quartZ + dz))) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * The preset's default ocean biomes and the isles that only generate inside them, at any depth. 1.12 also
     * excluded an isle with one ocean host among land hosts, which in Biome Bundle takes plains found inland.
     * Keys, not holders: a preset reload builds new holders for the same biomes.
     */
    public static Set<ResourceKey<Biome>> oceanBiomes(GenerationSettings settings, IBiome[] biomes) {
        Set<String> names = new HashSet<>();
        Stream.of(settings.getDefaultOceanBiome(), settings.getDefaultWarmOceanBiome(),
                        settings.getDefaultLukewarmOceanBiome(), settings.getDefaultColdOceanBiome(),
                        settings.getDefaultFrozenOceanBiome(), settings.getDefaultDeepOceanBiome(),
                        settings.getDefaultDeepWarmOceanBiome(), settings.getDefaultDeepLukewarmOceanBiome(),
                        settings.getDefaultDeepColdOceanBiome(), settings.getDefaultDeepFrozenOceanBiome())
                .filter(name -> name != null && !name.isEmpty())
                .forEach(names::add);
        Set<String> known = new HashSet<>();
        for (IBiome biome : biomes) {
            if (biome != null) known.add(biome.getBiomeSettings().getIdentitySettings().getBiomeName());
        }
        Set<String> grouped = new HashSet<>();
        for (BiomeGroupFunction group : settings.getBiomeGroupManager().getGroups()) {
            grouped.addAll(group.getBiomes());
        }
        boolean added = true;
        while (added) {
            added = false;
            for (IBiome biome : biomes) {
                if (biome == null) continue;
                BiomeSettings biomeSettings = biome.getBiomeSettings();
                String name = biomeSettings.getIdentitySettings().getBiomeName();
                if (names.contains(name) || grouped.contains(name)
                        || biomeSettings.getUndergroundSettings() != null
                        && biomeSettings.getUndergroundSettings().isUndergroundBiome()) {
                    continue;
                }
                List<String> hosts = biomeSettings.getGenerationSettings().getIsleInBiomes().stream()
                        .filter(known::contains).toList();
                if (!hosts.isEmpty() && names.containsAll(hosts)) {
                    names.add(name);
                    added = true;
                }
            }
        }
        Set<ResourceKey<Biome>> keys = new HashSet<>();
        for (IBiome biome : biomes) {
            if (biome != null && names.contains(biome.getBiomeSettings().getIdentitySettings().getBiomeName())) {
                keys.add(((SharedBiome) biome).getBiomeHolder().key());
            }
        }
        return keys;
    }
}
