package io.github.jmcjm.bte.fabric.portals;

import io.github.jmcjm.bte.config.settings.preset.PortalColors;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.fabric.portals.components.BTEComponents;
import io.github.jmcjm.bte.shared.portals.SharedBTEPortalBlock;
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

    private static final Map<String, SharedBTEPortalBlock> PORTAL_BLOCKS = new HashMap<>();

    public static void register() {
        for (String color : PortalColors.COLORS) {
            Identifier id = Identifier.fromNamespaceAndPath(Constants.MOD_ID_SHORT, "bte_portal_" + color);
            SharedBTEPortalBlock block = new SharedBTEPortalBlock(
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

        SharedBTEPortalBlock.init(
                FabricPortalBlocks::getPortalBlock,
                player -> BTEComponents.get(player)
        );
    }

    public static SharedBTEPortalBlock getPortalBlock(String color) {
        String normalizedColor = color.toLowerCase().trim();
        return PORTAL_BLOCKS.getOrDefault(normalizedColor, PORTAL_BLOCKS.get("default"));
    }

    public static Map<String, SharedBTEPortalBlock> getAllPortalBlocks() {
        return PORTAL_BLOCKS;
    }
}
