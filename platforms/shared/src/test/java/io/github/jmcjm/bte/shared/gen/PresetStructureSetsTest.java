package io.github.jmcjm.bte.shared.gen;

import com.mojang.serialization.Lifecycle;
import io.github.jmcjm.bte.shared.platform.DimensionStructureState;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.BuiltinStructureSets;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.AbstractSpreadingStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PresetStructureSetsTest {

    private static final long SEED = -7368194302500908788L;
    private static final int VILLAGE_SALT = 10387312;
    private static final ResourceKey<StructureSet> TOWNS = ResourceKey.create(Registries.STRUCTURE_SET, Identifier.fromNamespaceAndPath("towns_and_towers", "towns"));
    private static final ResourceKey<StructureSet> TOWERS = ResourceKey.create(Registries.STRUCTURE_SET, Identifier.fromNamespaceAndPath("towns_and_towers", "towers"));
    private static final ResourceKey<StructureSet> RINGS = ResourceKey.create(Registries.STRUCTURE_SET, Identifier.fromNamespaceAndPath("datapack", "rings"));

    private static HolderLookup.Provider vanilla;
    private static MappedRegistry<StructureSet> sets;
    private static HolderLookup<StructureSet> lookup;
    private static ChunkGeneratorStructureState vanillaState;
    private static ChunkGeneratorStructureState presetState;

    // Biome Bundle uses VillageSpacing 64, the VillageDistance of its 1.12 original.
    @BeforeAll
    static void setUp() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        vanilla = VanillaRegistries.createWorldLookup();
        sets = new MappedRegistry<>(Registries.STRUCTURE_SET, Lifecycle.stable());
        Holder.Reference<StructureSet> villages = sets.register(BuiltinStructureSets.VILLAGES,
                new StructureSet(List.of(), new RandomSpreadStructurePlacement(34, 8, RandomSpreadType.LINEAR, VILLAGE_SALT)), RegistrationInfo.BUILT_IN);
        // Vanilla 26.4.1's pillager_outposts placement.
        sets.register(BuiltinStructureSets.PILLAGER_OUTPOSTS, spread(165745296, villages, 10, 32, 8,
                AbstractSpreadingStructurePlacement.FrequencyReductionMethod.LEGACY_TYPE_1, 0.2F), RegistrationInfo.BUILT_IN);
        // Spacing and zones of Towns and Towers 1.13.13: towers keep clear of towns, which keep clear of villages.
        Holder.Reference<StructureSet> towns = sets.register(TOWNS, spread(1863740392, villages, 5, 51, 12,
                AbstractSpreadingStructurePlacement.FrequencyReductionMethod.DEFAULT, 1.0F), RegistrationInfo.BUILT_IN);
        sets.register(TOWERS, spread(1209174536, towns, 10, 48, 12,
                AbstractSpreadingStructurePlacement.FrequencyReductionMethod.LEGACY_TYPE_1, 0.2F), RegistrationInfo.BUILT_IN);
        sets.register(BuiltinStructureSets.SHIPWRECKS, new StructureSet(List.of(), new RandomSpreadStructurePlacement(24, 4, RandomSpreadType.LINEAR, 165745295)), RegistrationInfo.BUILT_IN);
        sets.register(RINGS, new StructureSet(List.of(), new ConcentricRingsStructurePlacement(Vec3i.ZERO,
                AbstractSpreadingStructurePlacement.FrequencyReductionMethod.DEFAULT, 1.0F, 1,
                Optional.of(new AbstractSpreadingStructurePlacement.ExclusionZone(villages, 10)), 32, 3, 128,
                HolderSet.direct(vanilla.lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.PLAINS)))), RegistrationInfo.BUILT_IN);
        sets.freeze();

        lookup = PresetStructureSets.withSpacing(sets, BuiltinStructureSets.VILLAGES, "Village", 64, 8);
        vanillaState = ChunkGeneratorStructureState.createForFlat(null, SEED, new ChunkPos(0, 0), null, Stream.empty());
        presetState = new DimensionStructureState(vanillaState, lookup, null, SEED, vanillaState::getDimensionOrigin);
    }

    private static StructureSet spread(int salt, Holder<StructureSet> avoid, int chunks, int spacing, int separation,
            AbstractSpreadingStructurePlacement.FrequencyReductionMethod reduction, float frequency) {
        return new StructureSet(List.of(), new RandomSpreadStructurePlacement(Vec3i.ZERO, reduction, frequency, salt,
                Optional.of(new AbstractSpreadingStructurePlacement.ExclusionZone(avoid, chunks)), spacing, separation, RandomSpreadType.LINEAR));
    }

    @Test
    void presetSpacingReplacesTheVillageGridOnlyInTheDimensionsLookup() {
        RandomSpreadStructurePlacement listed = (RandomSpreadStructurePlacement) lookup.listElements()
                .filter(h -> h.is(BuiltinStructureSets.VILLAGES)).findFirst().orElseThrow().value().placement();
        assertEquals(64, listed.spacing());
        assertEquals(8, listed.separation());
        RandomSpreadStructurePlacement expected = new RandomSpreadStructurePlacement(64, 8, RandomSpreadType.LINEAR, VILLAGE_SALT);
        for (int region = -3; region <= 3; region++) {
            assertEquals(expected.getPotentialStructureChunk(SEED, region * 64, -region * 64),
                    listed.getPotentialStructureChunk(SEED, region * 64, -region * 64));
        }
        assertSame(listed, lookup.getOrThrow(BuiltinStructureSets.VILLAGES).value().placement());
        assertSame(sets.getOrThrow(BuiltinStructureSets.SHIPWRECKS), lookup.getOrThrow(BuiltinStructureSets.SHIPWRECKS));
        assertEquals(34, ((RandomSpreadStructurePlacement) sets.getOrThrow(BuiltinStructureSets.VILLAGES).value().placement()).spacing(),
                "the shared registry is left alone");
    }

    /** Sets that keep clear of villages hold the shared registry's holders, whatever placement type reads them. */
    enum Reader {
        VANILLA_EXCLUSION_ZONE {
            @Override
            boolean allows(ChunkGeneratorStructureState state, ChunkPos pos) {
                return zoned(BuiltinStructureSets.PILLAGER_OUTPOSTS).applyInteractionsWithOtherStructures(state, pos.x(), pos.z());
            }
        },
        ZONE_ON_A_SET_THAT_KEEPS_CLEAR_OF_VILLAGES {
            @Override
            ChunkPos position() {
                Holder.Reference<StructureSet> towns = sets.getOrThrow(TOWNS);
                RandomSpreadStructurePlacement placement = (RandomSpreadStructurePlacement) towns.value().placement();
                for (int region = -64; region < 64; region++) {
                    ChunkPos town = placement.getPotentialStructureChunk(SEED, region * 51, region * 102);
                    if (placement.isStructureChunk(presetState, town.x(), town.z())
                            && !vanillaState.hasStructureChunkInRange(towns, town.x(), town.z(), 10)) {
                        return town;
                    }
                }
                return null;
            }

            @Override
            boolean allows(ChunkGeneratorStructureState state, ChunkPos pos) {
                return zoned(TOWERS).applyInteractionsWithOtherStructures(state, pos.x(), pos.z());
            }
        },
        ZONE_ON_A_SET_THAT_NAMES_BIOMES {
            @Override
            boolean allows(ChunkGeneratorStructureState state, ChunkPos pos) {
                return zoned(RINGS).applyInteractionsWithOtherStructures(state, pos.x(), pos.z());
            }
        },
        // Repurposed Structures and Moogs Voyager: their own placement type, a tag or list of sets to avoid.
        MOD_PLACEMENT_WITH_A_TAG_OF_SETS {
            @Override
            boolean allows(ChunkGeneratorStructureState state, ChunkPos pos) {
                HolderSet<StructureSet> avoid = HolderSet.direct(sets.getOrThrow(BuiltinStructureSets.VILLAGES), sets.getOrThrow(BuiltinStructureSets.SHIPWRECKS));
                return avoid.stream().noneMatch(set -> !set.is(BuiltinStructureSets.SHIPWRECKS) && state.hasStructureChunkInRange(set, pos.x(), pos.z(), 6));
            }
        };

        /** A village of the preset's grid with no candidate of vanilla's grid within 10 chunks. */
        ChunkPos position() {
            RandomSpreadStructurePlacement villages = (RandomSpreadStructurePlacement) lookup.getOrThrow(BuiltinStructureSets.VILLAGES).value().placement();
            for (int region = 0; region < 64; region++) {
                ChunkPos village = villages.getPotentialStructureChunk(SEED, region * 64, region * 32);
                if (!vanillaState.hasStructureChunkInRange(sets.getOrThrow(BuiltinStructureSets.VILLAGES), village.x(), village.z(), 10)) {
                    return village;
                }
            }
            return null;
        }

        abstract boolean allows(ChunkGeneratorStructureState state, ChunkPos pos);

        static AbstractSpreadingStructurePlacement zoned(ResourceKey<StructureSet> set) {
            return (AbstractSpreadingStructurePlacement) sets.getOrThrow(set).value().placement();
        }
    }

    @ParameterizedTest
    @EnumSource(Reader.class)
    void everyReaderOfTheVillageSetSeesThePresetGrid(Reader reader) {
        ChunkPos pos = reader.position();
        assertNotNull(pos, "a structure of the preset's grid away from every one of vanilla's");
        assertTrue(reader.allows(vanillaState, pos), "vanilla's grid has nothing here");
        assertFalse(reader.allows(presetState, pos), "the dimension's grid places a structure next to it");
    }

    /** Paper has no state that answers for the dimension, so the zones themselves have to point at the preset's grid. */
    @ParameterizedTest
    @EnumSource(value = Reader.class, names = "MOD_PLACEMENT_WITH_A_TAG_OF_SETS", mode = EnumSource.Mode.EXCLUDE)
    void rebuiltExclusionZonesSeeThePresetGrid(Reader reader) {
        ChunkPos pos = reader.position();
        ResourceKey<StructureSet> set = switch (reader) {
            case VANILLA_EXCLUSION_ZONE -> BuiltinStructureSets.PILLAGER_OUTPOSTS;
            case ZONE_ON_A_SET_THAT_NAMES_BIOMES -> RINGS;
            default -> TOWERS;
        };
        AbstractSpreadingStructurePlacement rebuilt = (AbstractSpreadingStructurePlacement)
                PresetStructureSets.withExclusionZones(lookup, vanilla).getOrThrow(set).value().placement();
        assertFalse(rebuilt.applyInteractionsWithOtherStructures(vanillaState, pos.x(), pos.z()));
    }
}
