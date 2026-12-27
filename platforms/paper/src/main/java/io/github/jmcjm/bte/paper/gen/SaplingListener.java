package io.github.jmcjm.bte.paper.gen;

import io.github.jmcjm.bte.shared.gen.SaplingGrowth;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.TreeType;
import org.bukkit.block.BlockState;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.block.CraftBlockState;
import org.bukkit.craftbukkit.block.CraftBlockStates;
import org.bukkit.craftbukkit.util.CraftLocation;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.world.StructureGrowEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The {@code Sapling()} resource. Paper has built vanilla's tree when it asks, but not placed it. The blocks of the biome's
 * own tree take the place of vanilla's in the event, before other plugins look at it, and Paper places what is left of
 * them in the end. Where vanilla's tree has no room, Paper does not ask.
 */
public final class SaplingListener implements Listener {
    /** The event is BTE's own and has the blocks of the biome's tree already. */
    private boolean asking;

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onGrow(StructureGrowEvent event) {
        if (this.asking) {
            return;
        }
        ServerLevel level = ((CraftWorld) event.getWorld()).getHandle();
        List<BlockState> tree = new ArrayList<>();
        Boolean grown = record(level, CraftLocation.toBlockPos(event.getLocation()), tree);
        if (grown != null) {
            event.getBlocks().clear();
            if (grown) {
                event.getBlocks().addAll(tree);
            }
        }
    }

    /** Vanilla's bamboo shoot spreads to the block above it. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBambooGrow(BlockSpreadEvent event) {
        if (event.getSource().getType() != Material.BAMBOO_SAPLING) {
            return;
        }
        Location location = event.getSource().getLocation();
        ServerLevel level = ((CraftWorld) location.getWorld()).getHandle();
        BlockPos pos = CraftLocation.toBlockPos(location);
        if (level.captureTreeGeneration) {
            // Bone meal: Paper records already, and asks with a BlockFertilizeEvent.
            event.setCancelled(grow(level, pos) != null);
            return;
        }
        List<BlockState> tree = new ArrayList<>();
        Boolean grown = record(level, pos, tree);
        event.setCancelled(grown != null);
        if (grown != null && grown && ask(location, tree)) {
            for (BlockState block : tree) {
                CraftBlockState state = (CraftBlockState) block;
                state.place(state.getFlags());
                level.checkCapturedTreeStateForObserverNotify(pos, state);
            }
        }
    }

    /** Whether other plugins allow the tree; they can remove blocks from it. */
    private boolean ask(Location location, List<BlockState> tree) {
        this.asking = true;
        try {
            return new StructureGrowEvent(location, TreeType.TREE, false, null, tree).callEvent();
        } finally {
            this.asking = false;
        }
    }

    /**
     * Grows the biome's tree into {@code tree} and leaves the world as it is.
     *
     * @return as {@link SaplingGrowth#grow}
     */
    private static @Nullable Boolean record(ServerLevel level, BlockPos pos, List<BlockState> tree) {
        level.captureTreeGeneration = true;
        try {
            Boolean grown = grow(level, pos);
            tree.addAll(level.capturedBlockStates.values());
            return grown;
        } finally {
            level.captureTreeGeneration = false;
            level.capturedBlockStates.clear();
            level.capturedBlockEntities.clear();
        }
    }

    private static @Nullable Boolean grow(ServerLevel level, BlockPos pos) {
        Boolean grown = SaplingGrowth.grow(level, pos, level.getBlockState(pos));
        // The blocks with NBT data need a state that carries it.
        level.capturedBlockStates.replaceAll((position, state) -> {
            BlockEntity blockEntity = level.capturedBlockEntities.get(position);
            if (blockEntity == null || !blockEntity.getType().isValid(state.getHandle())) {
                return state;
            }
            CraftBlockState withData = CraftBlockStates.getBlockState(level.getWorld(), position, state.getHandle(), blockEntity);
            withData.setFlags(state.getFlags());
            return withData;
        });
        return grown;
    }
}
