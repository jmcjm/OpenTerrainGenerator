package com.pg85.otg.shared.gen;

import com.mojang.serialization.Lifecycle;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.CarvingMask;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** What the tunnels of vanilla's carvers fill with, where the preset's water level is 63. */
class CarverFluidTest {

    private static final Aquifer.FluidPicker WATER_TO_63 = (x, y, z) -> new Aquifer.FluidStatus(63, Blocks.WATER.defaultBlockState());
    private static HolderLookup.Provider lookup;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        lookup = VanillaRegistries.createWorldLookup();
    }

    // A tunnel that left the rock of a valley went on through the air as a tube of water.
    @Test
    void noWaterHangsInTheOpenAirOfAValley() {
        ProtoChunk valley = chunk();
        fill(valley, Blocks.STONE.defaultBlockState(), 0, 7, 0, 60);

        carveTunnel(valley);

        assertEquals(Blocks.WATER.defaultBlockState(), valley.getBlockState(new BlockPos(4, 40, 8)), "in the rock");
        assertEquals(Blocks.AIR.defaultBlockState(), valley.getBlockState(new BlockPos(12, 40, 8)), "in the valley");
    }

    /** A tunnel along X at Y 40, z 8. */
    private static void carveTunnel(ProtoChunk chunk) {
        CarvingMask mask = new CarvingMask(1, 248);
        for (int x = 0; x < 16; x++) {
            mask.carve(x, 40, 8);
        }
        NoiseGeneratorSettings overworld = lookup.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD).value();
        RandomState random = RandomState.createForTesting(lookup.lookupOrThrow(Registries.NOISE), 1L, overworld);
        try (NoiseChunk noise = new NoiseChunk(random, new DensityVolume(16, 256, 16, 0, 0, 0), ContextMap.EMPTY,
                DensityFunctions.constant(1.0F), null, WATER_TO_63)) {
            SharedOTGChunkGenerator.applyCarvingMask(chunk, mask, random, overworld.materialRule().value(), noise, null,
                    new TerrainFluidFlow(chunk));
        }
    }

    private static void fill(ProtoChunk chunk, BlockState block, int minX, int maxX, int minY, int maxY) {
        for (BlockPos pos : BlockPos.betweenClosed(minX, minY, 0, maxX, maxY, 15)) {
            chunk.setBlockState(pos, block, 0);
        }
    }

    private static ProtoChunk chunk() {
        MappedRegistry<Biome> biomes = new MappedRegistry<>(Registries.BIOME, Lifecycle.stable());
        biomes.register(Biomes.PLAINS, lookup.lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.PLAINS).value(), RegistrationInfo.BUILT_IN);
        return new ProtoChunk(new ChunkPos(0, 0), UpgradeData.EMPTY, LevelHeightAccessor.create(0, 256),
                PalettedContainerFactory.create(biomes.freeze()), null);
    }
}
