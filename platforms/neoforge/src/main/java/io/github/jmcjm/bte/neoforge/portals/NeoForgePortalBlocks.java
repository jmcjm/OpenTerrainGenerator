package io.github.jmcjm.bte.neoforge.portals;

import io.github.jmcjm.bte.config.settings.preset.PortalColors;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.shared.portals.SharedBTEPortalBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.HashMap;
import java.util.Map;

public class NeoForgePortalBlocks {

    public static final DeferredRegister.Blocks BLOCKS =
            DeferredRegister.createBlocks(Constants.MOD_ID_SHORT);

    private static final Map<String, DeferredHolder<Block, SharedBTEPortalBlock>> PORTAL_BLOCKS = new HashMap<>();

    static {
        for (String color : PortalColors.COLORS) {
            String id = "bte_portal_" + color;
            final String c = color;
            // registerBlock sets the block id on the properties, which 26.3 requires before construction
            DeferredHolder<Block, SharedBTEPortalBlock> holder = BLOCKS.registerBlock(id,
                    properties -> new SharedBTEPortalBlock(properties, c),
                    () -> BlockBehaviour.Properties.of()
                            .mapColor(MapColor.COLOR_RED)
                            .noCollision()
                            .randomTicks()
                            .strength(-1.0F)
                            .sound(BlockSoundSets.GLASS)
                            .lightLevel(state -> 11));
            PORTAL_BLOCKS.put(color, holder);
        }
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
    }

    public static void initSharedCallbacks() {
        SharedBTEPortalBlock.init(
                NeoForgePortalBlocks::getPortalBlock,
                player -> player.getData(BTEAttachments.BTE_PLAYER.get())
        );
    }

    public static SharedBTEPortalBlock getPortalBlock(String color) {
        String normalizedColor = color.toLowerCase().trim();
        DeferredHolder<Block, SharedBTEPortalBlock> holder = PORTAL_BLOCKS.get(normalizedColor);
        if (holder == null) {
            holder = PORTAL_BLOCKS.get("default");
        }
        return holder != null ? holder.get() : null;
    }

    public static Map<String, SharedBTEPortalBlock> getAllPortalBlocks() {
        Map<String, SharedBTEPortalBlock> result = new HashMap<>();
        for (Map.Entry<String, DeferredHolder<Block, SharedBTEPortalBlock>> entry : PORTAL_BLOCKS.entrySet()) {
            result.put(entry.getKey(), entry.getValue().get());
        }
        return result;
    }
}
