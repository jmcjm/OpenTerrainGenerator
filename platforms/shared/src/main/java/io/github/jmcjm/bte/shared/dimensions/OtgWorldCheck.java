package io.github.jmcjm.bte.shared.dimensions;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtException;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.ReportedNbtException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Finds the dimensions of a saved world that OpenTerrainGenerator generates. The game skips a dimension it cannot read
 * and saves the world without it, so such a world must not get as far as being loaded.
 */
public final class OtgWorldCheck {

    public static final String GUIDE = "https://jmcjm.github.io/BetterTerrainEngine/getting-started/upgrading-from-otg/";

    private static final String OTG = "otg:";

    private OtgWorldCheck() {}

    /** The ids of the dimensions, sorted; empty if there are none or the files cannot be read, which the game reports itself. */
    public static List<String> otgDimensions(Path worldFolder) {
        CompoundTag levelData = read(worldFolder.resolve("level.dat")).getCompoundOrEmpty("Data");
        // Minecraft before 1.16 has only the name of the world type, which is that of the overworld.
        if (levelData.getStringOr("generatorName", "").equalsIgnoreCase("OTG")) {
            return List.of("minecraft:overworld");
        }
        // Minecraft before 26.1 keeps the dimensions in level.dat, and the game moves them only after this check.
        CompoundTag current = read(worldFolder.resolve("data/minecraft/world_gen_settings.dat")).getCompoundOrEmpty("data");
        CompoundTag old = levelData.getCompoundOrEmpty("WorldGenSettings");
        CompoundTag dimensions = current.getCompoundOrEmpty("dimensions").copy().merge(old.getCompoundOrEmpty("dimensions"));
        return dimensions.keySet().stream().filter(id -> isOtg(dimensions.getCompoundOrEmpty(id))).sorted().toList();
    }

    private static boolean isOtg(CompoundTag dimension) {
        CompoundTag generator = dimension.getCompoundOrEmpty("generator");
        return generator.getStringOr("type", "").startsWith(OTG)
                || generator.getCompoundOrEmpty("biome_source").getStringOr("type", "").startsWith(OTG);
    }

    private static CompoundTag read(Path file) {
        if (Files.isRegularFile(file)) {
            try {
                return NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
            } catch (IOException | NbtException | ReportedNbtException e) {
                return new CompoundTag();
            }
        }
        return new CompoundTag();
    }
}
