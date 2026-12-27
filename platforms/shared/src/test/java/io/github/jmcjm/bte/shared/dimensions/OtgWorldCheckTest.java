package io.github.jmcjm.bte.shared.dimensions;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.TagParser;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OtgWorldCheckTest {

    // The game drops a dimension it cannot read and saves the world without it. A world with a vanilla overworld and a
    // Nether of OTG lost its Nether that way, while a world that lacks another mod has to open as in vanilla.
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "data/minecraft/world_gen_settings.dat | {data:{dimensions:%s}}                  | {type:'otg:otg'}                                             | true",
            "data/minecraft/world_gen_settings.dat | {data:{dimensions:%s}}                  | {type:'minecraft:noise',biome_source:{type:'otg:otg'}}       | true",
            "level.dat                             | {Data:{WorldGenSettings:{dimensions:%s}}} | {type:'otg:otg'}                                             | true",
            "data/minecraft/world_gen_settings.dat | {data:{dimensions:%s}}                  | {type:'bte:bte'}                                             | false",
            "data/minecraft/world_gen_settings.dat | {data:{dimensions:%s}}                  | {type:'gone:void',biome_source:{type:'gone:void'}}           | false",
    }, quoteCharacter = '"')
    void findsDimensionsOfOtgOnly(String file, String layout, String nether, boolean otg, @TempDir Path world) throws Exception {
        CompoundTag tag = TagParser.parseCompoundFully(layout.formatted(
                "{'minecraft:overworld':{generator:{type:'minecraft:noise',biome_source:{type:'minecraft:multi_noise'}}},'minecraft:the_nether':{generator:%s}}".formatted(nether)));
        Path target = world.resolve(file);
        Files.createDirectories(target.getParent());
        NbtIo.writeCompressed(tag, target);

        assertEquals(otg ? List.of("minecraft:the_nether") : List.of(), OtgWorldCheck.otgDimensions(world));
    }
}
