package com.pg85.otg.shared.materials;

import com.mojang.serialization.Dynamic;
import com.pg85.otg.exceptions.UnknownMaterialException;
import com.pg85.otg.util.materials.LocalMaterialData;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.BlockStateData;
import net.minecraft.util.datafix.fixes.References;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.IntPredicate;

import static org.junit.jupiter.api.Assertions.assertEquals;

// Every legacy id:data, and every bare id, through the numeric path must give the block vanilla's flattening (plus later renames) gives.
class LegacyIdFlatteningTest {

    // 1.13 snapshot the flattening table produces states for.
    private static final int FLATTENING_DATA_VERSION = 1451;

    // Deliberate deviations, by legacy id.
    private static final Map<Integer, IntPredicate> ACCEPTED = Map.of(
        26, data -> true,                   // OTG reads bed data as colour; in 1.12 it is facing and head/foot (older bug)
        36, data -> true,                   // moving_piston is technical; OTG places a piston head
        50, data -> data == 0 || data > 5,  // invalid torch data
        75, data -> data == 0 || data > 5,
        76, data -> data == 0 || data > 5,
        140, data -> true,                  // flower pot content lives in the block entity
        144, data -> true,                  // skull type lives in the block entity
        175, data -> data >= 8,             // 1.12 upper halves carry no species; setBlock takes it from the lower half
        176, data -> true,                  // banner colour lives in the block entity
        229, data -> true                   // 1.12's purple shulker box; vanilla made it the plain one
    );

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void numericLegacyIdsMatchVanillaFlattening() throws Exception {
        int currentVersion = SharedConstants.getCurrentVersion().dataVersion().version();
        SharedMaterialReader reader = new SharedMaterialReader();
        List<String> mismatches = new ArrayList<>();
        List<String> unknown = new ArrayList<>();
        for (int id = 1; id < 256; id++) {
            for (int data = 0; data < 16; data++) {
                IntPredicate accepted = ACCEPTED.get(id);
                if (accepted != null && accepted.test(data)) {
                    continue;
                }
                Dynamic<?> flattened = DataFixers.getDataFixer().update(References.BLOCK_STATE,
                    (Dynamic) BlockStateData.getTag(id << 4 | data), FLATTENING_DATA_VERSION, currentVersion);
                String expected = flattened.get("id").asString(flattened.get("Name").asString("?"));
                if (expected.contains("FILTER_ME")) {
                    continue;
                }
                // A bare id is read as data 0.
                for (String input : data == 0 ? List.of(id + ":0", String.valueOf(id)) : List.of(id + ":" + data)) {
                    String actual;
                    try {
                        LocalMaterialData material = reader.readMaterial(input);
                        actual = BuiltInRegistries.BLOCK.getKey(((SharedMaterialData) material).getState().getBlock()).toString();
                    } catch (UnknownMaterialException e) {
                        // An id 1.12 did not have is refused, not placed as the air vanilla's table gives it.
                        actual = "minecraft:air";
                        unknown.add(input);
                    }
                    if (!expected.equals(actual)) {
                        mismatches.add(input + " expected " + expected + " but was " + actual);
                    }
                }
            }
        }
        assertEquals(List.of(), mismatches);
        System.out.println("Refused as unknown: " + unknown);
    }
}
