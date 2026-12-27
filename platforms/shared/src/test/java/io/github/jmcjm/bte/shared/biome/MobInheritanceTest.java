package io.github.jmcjm.bte.shared.biome;

import io.github.jmcjm.bte.config.biome.BiomeConfig;
import io.github.jmcjm.bte.config.preset.DimensionPresetConfig;
import io.github.jmcjm.bte.loader.BiomeConfigLoader;
import io.github.jmcjm.bte.loader.DimensionPresetConfigLoader;
import io.github.jmcjm.bte.shared.materials.SharedMaterialReader;
import io.github.jmcjm.bte.shared.materials.SharedMaterials;
import io.github.jmcjm.bte.util.BTEMaterialReader;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

// OTG 1.12 and 1.16 inherit only the mobs a biome does not name itself (BiomeConfigStub.mergeMobs).
class MobInheritanceTest {

    @TempDir
    Path dir;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        BTEMaterialReader.set(new SharedMaterialReader());
        SharedMaterials.init();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        // child              | parent                    | merged
        "minecraft:cow 5      | minecraft:cow 8           | minecraft:cow 5",
        "minecraft:cow 5      | minecraft:cow 8, sheep 12 | minecraft:cow 5, sheep 12",
        "Cow 5                | minecraft:cow 8, sheep 12 | Cow 5, sheep 12",
        "MushroomCow 5        | minecraft:mooshroom 8     | MushroomCow 5",
        "cow 5, cow 1         | cow 8                     | cow 5, cow 1",
        "othermod:elk 5       | OtherMod:Elk 8, cow 8     | othermod:elk 5, cow 8",
        "''                   | cow 8, cow 2              | cow 8, cow 2",
        "cow 5                | ''                        | cow 5",
    })
    void ownEntryReplacesTheInheritedOne(String child, String parent, String merged) throws Exception {
        Path biomes = Files.createDirectories(dir.resolve("Biomes"));
        Files.writeString(dir.resolve("DimensionPresetConfig.ini"), "ConfigVersion: 3\n");
        Files.writeString(biomes.resolve("Child.bc"), "SpawnCreatures: " + json(child) + "\nInheritMobsBiomeName: Parent\n");
        Files.writeString(biomes.resolve("Parent.bc"), "SpawnCreatures: " + json(parent) + "\nInheritMobsBiomeName:\n");
        DimensionPresetConfig config = DimensionPresetConfigLoader.loadPresetConfig(dir);
        List<BiomeConfig> configs = new ArrayList<>();
        BiomeConfigLoader.loadBiomeConfigs(dir, config).forEach(biome -> configs.add((BiomeConfig) biome));

        MobInheritanceHandler.handleMobInheritance(null, configs);

        BiomeConfig result = configs.stream().filter(b -> b.getIdentitySettings().getBiomeName().equals("Child")).findFirst().orElseThrow();
        assertEquals(merged, result.getMergedMobSettings().getCreatures().stream()
            .map(group -> group.getMob() + " " + group.getWeight()).collect(Collectors.joining(", ")));
    }

    private static String json(String mobs) {
        return Arrays.stream(mobs.split(", ")).filter(mob -> !mob.isEmpty()).map(mob -> {
            String[] parts = mob.split(" ");
            return "{\"mob\": \"" + parts[0] + "\", \"weight\": " + parts[1] + ", \"min\": 1, \"max\": 4}";
        }).collect(Collectors.joining(", ", "[", "]"));
    }
}
