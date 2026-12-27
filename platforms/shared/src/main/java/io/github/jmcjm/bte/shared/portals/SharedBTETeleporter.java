package io.github.jmcjm.bte.shared.portals;

import io.github.jmcjm.bte.shared.dimensions.PlatformDimensionHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public class SharedBTETeleporter {

    public static void teleport(Entity entity, ServerLevel destination, String portalKey) {
        BlockPos destPos = findOrCreatePortal(entity, destination, portalKey);
        if (destPos != null) {
            Vec3 teleportPos = findTeleportPosition(destination, destPos);

            if (entity instanceof ServerPlayer player) {
                player.teleportTo(destination, teleportPos.x, teleportPos.y, teleportPos.z,
                        Set.of(), player.getYRot(), player.getXRot(), true);
            } else {
                entity.teleportTo(destination, teleportPos.x, teleportPos.y, teleportPos.z,
                        Set.of(), entity.getYRot(), entity.getXRot(), false);
            }
        }
    }

    private static BlockPos findOrCreatePortal(Entity entity, ServerLevel destination, String portalKey) {
        BlockPos searchPos = searchPosition(entity.level(), entity.blockPosition(), destination);

        // Registered portals first: every portal is created via ignition or by this
        // teleporter, so the registry normally knows the portal the player came from.
        Optional<BlockPos> registered = findRegisteredPortal(destination, searchPos, portalKey);
        if (registered.isPresent()) {
            return registered.get();
        }

        Optional<BlockPos> existingPortal = findExistingPortal(destination, searchPos, portalKey);
        if (existingPortal.isPresent()) {
            return existingPortal.get();
        }

        return createPortal(destination, searchPos, portalKey);
    }

    /** Where in {@code destination} the exit of a portal at {@code sourcePos} belongs. */
    public static BlockPos searchPosition(Level source, BlockPos sourcePos, ServerLevel destination) {
        WorldBorder border = destination.getWorldBorder();

        double sourceScale = source.dimensionType().coordinateScale();
        double destScale = destination.dimensionType().coordinateScale();
        double scale = sourceScale / destScale;

        int destX = Math.clamp((int)(sourcePos.getX() * scale),
                (int)border.getMinX() + 16, (int)border.getMaxX() - 16);
        int destZ = Math.clamp((int)(sourcePos.getZ() * scale),
                (int)border.getMinZ() + 16, (int)border.getMaxZ() - 16);
        return new BlockPos(destX, sourcePos.getY(), destZ);
    }

    /** Portals link within this horizontal distance of the scaled coordinates, like vanilla. */
    public static final int LINK_RADIUS = 128;

    private static Optional<BlockPos> findRegisteredPortal(ServerLevel level, BlockPos searchPos, String portalKey) {
        // A dimension that shared a color can have one of its own by now: its older portals are registered by its id.
        String dimension = PortalTargetResolver.findByPortalKey(portalKey).map(t -> t.levelKey().identifier().toString()).orElse(null);

        BlockPos best = null;
        double bestDistSq = (double) LINK_RADIUS * LINK_RADIUS;
        for (Map.Entry<String, List<BlockPos>> entry : SharedPortalRegistry.getAll(level.dimension()).entrySet()) {
            String key = entry.getKey();
            if (!key.equals(portalKey) && (dimension == null || !dimension.equals(PortalTarget.dimensionOf(key)))) continue;
            SharedBTEPortalBlock targetBlock = SharedBTEPortalBlock.lookupPortalBlock(key);
            if (targetBlock == null) continue;

            for (BlockPos pos : entry.getValue()) {
                // A broken portal stays registered, and a portal to another dimension can stand in its place.
                if (level.getBlockState(pos).getBlock() != targetBlock || !targetBlock.portalKeyAt(level, pos).equals(key)) {
                    SharedPortalRegistry.unregister(level.dimension(), key, pos);
                    continue;
                }
                double dx = pos.getX() - searchPos.getX();
                double dz = pos.getZ() - searchPos.getZ();
                double distSq = dx * dx + dz * dz;
                if (distSq < bestDistSq) {
                    bestDistSq = distSq;
                    best = pos;
                }
            }
        }
        return Optional.ofNullable(best);
    }

    private static Optional<BlockPos> findExistingPortal(ServerLevel level, BlockPos searchPos, String portalKey) {
        SharedBTEPortalBlock targetBlock = SharedBTEPortalBlock.lookupPortalBlock(portalKey);
        if (targetBlock == null) return Optional.empty();

        int searchRadius = 128;
        BlockPos.MutableBlockPos mutable = new BlockPos.MutableBlockPos();

        for (int radius = 0; radius <= searchRadius; radius += 8) {
            for (int dx = -radius; dx <= radius; dx += 4) {
                for (int dz = -radius; dz <= radius; dz += 4) {
                    if (radius > 0 && Math.abs(dx) < radius && Math.abs(dz) < radius) {
                        continue;
                    }

                    int x = searchPos.getX() + dx;
                    int z = searchPos.getZ() + dz;

                    for (int y = level.getMinY(); y <= level.getMaxY(); y++) {
                        mutable.set(x, y, z);
                        if (level.getBlockState(mutable).getBlock() == targetBlock) {
                            while (level.getBlockState(mutable.below()).getBlock() == targetBlock) {
                                mutable.move(Direction.DOWN);
                            }
                            if (!targetBlock.portalKeyAt(level, mutable).equals(portalKey)) {
                                continue;
                            }
                            return Optional.of(mutable.immutable());
                        }
                    }
                }
            }
        }

        return Optional.empty();
    }

    private static BlockPos createPortal(ServerLevel level, BlockPos pos, String portalKey) {
        SharedBTEPortalBlock portalBlock = SharedBTEPortalBlock.lookupPortalBlock(portalKey);
        if (portalBlock == null) return null;

        Fill fill = buildPortal(level, pos, portalKey, portalBlock.defaultBlockState(), level);
        SharedPortalRegistry.register(level.dimension(), portalKey, fill.pos(), Direction.EAST, fill.width());
        return fill.pos();
    }

    /** The portal blocks inside a frame: the corner with the lowest coordinates, and the size along the X axis. */
    public record Fill(BlockPos pos, int width, int height) {}

    /**
     * Builds a portal along the X axis at a safe place near {@code pos}, with the frame that {@code portalKey} stands for.
     * The fill has the PortalMinWidth and PortalMinHeight of that portal, so the frame can be lit again.
     * {@code target} receives the blocks: the level itself, or a buffer on top of it.
     */
    public static Fill buildPortal(ServerLevel level, BlockPos pos, String portalKey, BlockState fillBlock, LevelAccessor target) {
        BlockState frameBlock = SharedPortalConfigResolver.getFrameBlock(level, portalKey);
        Direction.Axis axis = Direction.Axis.X;
        Direction facing = Direction.get(Direction.AxisDirection.POSITIVE, axis);

        int width = SharedPortalConfigResolver.getPortalMinWidth(level, portalKey);
        int height = SharedPortalConfigResolver.getPortalMinHeight(level, portalKey);

        // The frame is two rows higher than the fill and has to end below the top of the world.
        BlockPos portalPos = findSuitableLocation(level, pos, target);
        portalPos = portalPos.atY(Math.min(portalPos.getY(), level.getMaxY() - height - 1));

        for (int i = -1; i <= width; i++) {
            target.setBlock(portalPos.relative(facing, i), frameBlock, Block.UPDATE_ALL);
        }

        for (int i = -1; i <= width; i++) {
            target.setBlock(portalPos.relative(facing, i).above(height + 1), frameBlock, Block.UPDATE_ALL);
        }

        for (int h = 0; h <= height + 1; h++) {
            target.setBlock(portalPos.relative(facing, -1).above(h), frameBlock, Block.UPDATE_ALL);
            target.setBlock(portalPos.relative(facing, width).above(h), frameBlock, Block.UPDATE_ALL);
        }

        BlockState portalState = fillBlock.setValue(NetherPortalBlock.AXIS, axis);
        for (int w = 0; w < width; w++) {
            for (int h = 1; h <= height; h++) {
                target.setBlock(portalPos.relative(facing, w).above(h), portalState, Block.UPDATE_ALL);
            }
        }

        return new Fill(portalPos.above(), width, height);
    }

    private static BlockPos findSuitableLocation(ServerLevel level, BlockPos searchPos, LevelAccessor target) {
        BlockPos safe = PlatformDimensionHelper.findSafeSpawnNear(level, searchPos, 128);
        if (safe != null) {
            return safe;
        }

        safe = PlatformDimensionHelper.findSafeSpawn(level);
        if (safe != null && safe.getY() < 256) {
            return safe;
        }

        BlockPos.MutableBlockPos mutable = new BlockPos.MutableBlockPos(searchPos.getX(), 70, searchPos.getZ());
        for (int x = -1; x <= 4; x++) {
            for (int z = -1; z <= 1; z++) {
                target.setBlock(mutable.offset(x, -1, z), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            }
        }

        return mutable.immutable();
    }

    private static Vec3 findTeleportPosition(ServerLevel level, BlockPos portalPos) {
        return new Vec3(portalPos.getX() + 0.5, portalPos.getY(), portalPos.getZ() + 0.5);
    }
}
