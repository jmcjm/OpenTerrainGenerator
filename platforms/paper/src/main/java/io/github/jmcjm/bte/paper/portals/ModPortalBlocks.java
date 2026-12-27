package io.github.jmcjm.bte.paper.portals;

import io.github.jmcjm.bte.config.settings.preset.PortalColors;
import io.github.jmcjm.bte.constants.Constants;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

/** Lets a world from the mod load: Minecraft reads the mod's portal blocks, which do not exist here, as vanilla ones. */
public final class ModPortalBlocks {

    private ModPortalBlocks() {}

    /**
     * The registry's map from id to block. It answers a request for an id of the mod with the vanilla block, and otherwise
     * does not know these ids: they are no keys of the registry, and nobody meets them who lists the blocks.
     */
    private static final class BlocksById extends HashMap<Identifier, Holder.Reference<Block>> {
        private final transient Map<Identifier, Holder.Reference<Block>> aliases = new HashMap<>();

        private BlocksById(Map<Identifier, Holder.Reference<Block>> blocks) {
            super(blocks);
            for (String color : PortalColors.COLORS) {
                this.aliases.put(Identifier.fromNamespaceAndPath(Constants.MOD_ID_SHORT, "otg_portal_" + color),
                        Blocks.NETHER_PORTAL.builtInRegistryHolder());
            }
        }

        @Override
        public Holder.Reference<Block> get(Object id) {
            Holder.Reference<Block> block = super.get(id);
            return block != null ? block : this.aliases.get(id);
        }
    }

    /** Has to run before the registries freeze, while no other thread reads them. */
    @SuppressWarnings({"unchecked", "deprecation"})
    public static void addAliases() {
        try {
            Field field = MappedRegistry.class.getDeclaredField("byLocation");
            field.setAccessible(true);
            field.set(BuiltInRegistries.BLOCK, new BlocksById((Map<Identifier, Holder.Reference<Block>>) field.get(BuiltInRegistries.BLOCK)));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
