package com.pg85.otg.paper.portals;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.portal.PortalForcer;

import java.lang.reflect.Field;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Vanilla's search for the other end of a Nether portal, without the OTG portals: they have the same block, and a player
 * coming from the Nether would arrive in one that is nearer than their own portal.
 */
final class NetherPortalSearch extends PortalForcer {
    private final Predicate<BlockPos> isOTGPortal;

    private NetherPortalSearch(ServerLevel level, Predicate<BlockPos> isOTGPortal) {
        super(level);
        this.isOTGPortal = isOTGPortal;
    }

    static void install(ServerLevel level, Predicate<BlockPos> isOTGPortal) {
        try {
            Field field = ServerLevel.class.getDeclaredField("portalForcer");
            field.setAccessible(true);
            field.set(level, new NetherPortalSearch(level, isOTGPortal));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    // The search asks the border about every portal block it considers.
    @Override
    public Optional<BlockPos> findClosestPortalPosition(BlockPos approximateExitPos, WorldBorder worldBorder, int radius) {
        return super.findClosestPortalPosition(approximateExitPos, new WorldBorder() {
            @Override
            public boolean isWithinBounds(BlockPos pos) {
                return worldBorder.isWithinBounds(pos) && !NetherPortalSearch.this.isOTGPortal.test(pos);
            }
        }, radius);
    }
}
