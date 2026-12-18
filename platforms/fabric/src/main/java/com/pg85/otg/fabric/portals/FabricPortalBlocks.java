package com.pg85.otg.fabric.portals;

import com.pg85.otg.config.settings.preset.PortalColors;
import com.pg85.otg.constants.Constants;
import com.pg85.otg.fabric.portals.components.OTGComponents;
import com.pg85.otg.shared.portals.SharedOTGPortalBlock;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

import java.util.HashMap;
import java.util.Map;

public class FabricPortalBlocks {

    private static final Map<String, SharedOTGPortalBlock> PORTAL_BLOCKS = new HashMap<>();

    public static void register() {
        for (String color : PortalColors.COLORS) {
            Identifier id = Identifier.fromNamespaceAndPath(Constants.MOD_ID_SHORT, "otg_portal_" + color);
            SharedOTGPortalBlock block = new SharedOTGPortalBlock(
                    BlockBehaviour.Properties.of()
                            // 26.3 requires the block id on the properties before construction
                            .setId(ResourceKey.create(Registries.BLOCK, id))
                            .mapColor(MapColor.COLOR_RED)
                            .noCollision()
                            .randomTicks()
                            .strength(-1.0F)
                            .sound(BlockSoundSets.GLASS)
                            .lightLevel(state -> 11),
                    color
            );

            Registry.register(BuiltInRegistries.BLOCK, id, block);
            PORTAL_BLOCKS.put(color, block);
        }

        SharedOTGPortalBlock.init(
                FabricPortalBlocks::getPortalBlock,
                player -> OTGComponents.get(player)
        );
    }

    public static SharedOTGPortalBlock getPortalBlock(String color) {
        String normalizedColor = color.toLowerCase().trim();
        return PORTAL_BLOCKS.getOrDefault(normalizedColor, PORTAL_BLOCKS.get("default"));
    }

    public static Map<String, SharedOTGPortalBlock> getAllPortalBlocks() {
        return PORTAL_BLOCKS;
    }
}
