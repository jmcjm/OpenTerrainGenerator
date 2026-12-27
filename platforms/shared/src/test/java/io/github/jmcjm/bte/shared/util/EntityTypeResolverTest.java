package io.github.jmcjm.bte.shared.util;

import io.github.jmcjm.bte.util.biome.WeightedMobSpawnGroup;
import io.github.jmcjm.bte.util.minecraft.EntityNames;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.EntityType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EntityTypeResolverTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static String resolved(String written) {
        return EntityTypeResolver.resolve(written).map(t -> BuiltInRegistries.ENTITY_TYPE.getKey(t).toString()).orElse("none");
    }

    // A current id resolves as written; an old name resolves only if the table already led to a real id.
    @ParameterizedTest
    @CsvSource({
        "minecraft:vindicator, minecraft:vindicator",
        "vindicator, minecraft:vindicator",
        "minecraft:evoker, minecraft:evoker",
        "evoker, minecraft:evoker",
        "minecraft:zombified_piglin, minecraft:zombified_piglin",
        "IRON_GOLEM, minecraft:iron_golem",
        "VILLAGER, minecraft:villager",
        "ozelot, minecraft:ocelot",
        "MagmaCube, minecraft:magma_cube",
        "minecraft:villager_golem, none",
        "minecraft:vindication_illager, none",
        "zombie_pigman, none",
        "minecraft:zombie_piglin, none",
        "NotAMob, none",
    })
    void resolvesCurrentIdsAsWritten(String written, String expected) {
        assertEquals(expected, resolved(written));
    }

    // Every old name whose table entry named a real entity keeps naming that entity.
    @Test
    void oldNamesThatWorkedStillWork() throws Exception {
        Field aliasesField = EntityNames.class.getDeclaredField("aliases");
        aliasesField.setAccessible(true);
        for (EntityNames entry : EntityNames.values()) {
            for (String alias : (String[]) aliasesField.get(entry)) {
                Optional<EntityType<?>> before = BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.parse(entry.getInternalName()));
                if (before.isPresent()) {
                    assertEquals(before, EntityTypeResolver.resolve(alias), alias);
                }
            }
        }
    }

    @Test
    void mobListKeepsTheWrittenName() throws Exception {
        String json = "[{\"mob\": \"minecraft:vindicator\", \"weight\": 5, \"min\": 1, \"max\": 2}]";
        List<WeightedMobSpawnGroup> groups = WeightedMobSpawnGroup.fromJson(json);
        assertEquals(json, WeightedMobSpawnGroup.toJson(groups));
        assertEquals("minecraft:vindicator", resolved(groups.get(0).getMob()));
    }
}
