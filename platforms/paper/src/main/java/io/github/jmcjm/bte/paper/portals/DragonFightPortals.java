package io.github.jmcjm.bte.paper.portals;

import io.github.jmcjm.bte.shared.dimensions.DragonFights;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.TheEndGatewayBlockEntity;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.feature.EndGatewayFeature;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Location;
import org.bukkit.PortalType;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.craftbukkit.event.PortalEventResult;
import org.bukkit.craftbukkit.util.CraftLocation;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPortalEnterEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.Plugin;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * {@code CreateDragonFight} outside The End: vanilla lets an exit portal lead out, and a gateway look for its exit, only
 * in The End itself. The mods change that with mixins.
 */
public final class DragonFightPortals implements Listener {
    private static final MethodHandle FIND_EXIT;
    private static final MethodHandle SPAWN_GATEWAY;

    static {
        try {
            MethodHandles.Lookup lookup = MethodHandles.privateLookupIn(TheEndGatewayBlockEntity.class, MethodHandles.lookup());
            FIND_EXIT = lookup.unreflect(TheEndGatewayBlockEntity.class.getDeclaredMethod(
                    "findOrCreateValidTeleportPos", ServerLevel.class, BlockPos.class));
            SPAWN_GATEWAY = lookup.unreflect(TheEndGatewayBlockEntity.class.getDeclaredMethod(
                    "spawnGatewayPortal", ServerLevel.class, BlockPos.class, EndGatewayFeature.class));
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private final Plugin plugin;
    private final Set<UUID> leaving = new HashSet<>();

    public DragonFightPortals(Plugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPortalEnter(EntityPortalEnterEvent event) {
        ServerLevel level = ((CraftWorld) event.getLocation().getWorld()).getHandle();
        if (!DragonFights.isIn(level) || level.getTypeKey() == LevelStem.END) return;

        BlockPos pos = CraftLocation.toBlockPos(event.getLocation());
        if (event.getPortalType() == PortalType.END_GATEWAY) {
            if (level.getBlockEntity(pos) instanceof TheEndGatewayBlockEntity gateway && gateway.exitPortal == null) {
                createExit(level, pos, gateway);
            }
        } else if (event.getPortalType() == PortalType.ENDER && DragonFights.isExit(level, pos)) {
            event.setCancelled(true);
            Entity entity = ((CraftEntity) event.getEntity()).getHandle();
            // The entity is in the middle of its movement now.
            if (this.leaving.add(entity.getUUID())) {
                this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
                    this.leaving.remove(entity.getUUID());
                    if (entity.isAlive() && !entity.isRemoved() && entity.level() == level
                            && level.getBlockState(pos).is(Blocks.END_PORTAL)) {
                        leave(entity, level);
                    }
                });
            }
        }
    }

    /** As {@code TheEndGatewayBlockEntity.getPortalPosition} does in The End. */
    private static void createExit(ServerLevel level, BlockPos pos, TheEndGatewayBlockEntity gateway) {
        try {
            BlockPos exit = ((BlockPos) FIND_EXIT.invoke(level, pos)).above(10);
            SPAWN_GATEWAY.invoke(level, exit, EndGatewayFeature.knownExit(pos, false));
            gateway.setExitPosition(exit, gateway.exactTeleport);
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }

    /** To the respawn point of a player, or to the spawn point of the world. */
    private static void leave(Entity entity, ServerLevel level) {
        if (entity instanceof ServerPlayer player) {
            TeleportTransition transition = player.findRespawnPositionAndUseSpawnBlock(
                    false, TeleportTransition.DO_NOTHING, PlayerRespawnEvent.RespawnReason.END_PORTAL);
            if (transition != null) {
                player.teleport(transition.withCause(PlayerTeleportEvent.TeleportCause.END_PORTAL));
            }
            return;
        }
        LevelData.RespawnData spawn = level.getRespawnData();
        ServerLevel destination = level.getServer().getLevel(spawn.dimension());
        if (destination == null) {
            return;
        }
        Vec3 position = Vec3.atBottomCenterOf(entity.adjustSpawnLocation(destination, spawn.pos()));
        PortalEventResult result = CraftEventFactory.handlePortalEvents(entity,
                CraftLocation.toBukkit(position, destination, entity.getYRot() + spawn.yaw(), entity.getXRot() + spawn.pitch()),
                PortalType.ENDER, 0, 0);
        if (result != null) {
            Location to = result.to();
            entity.teleport(new TeleportTransition(((CraftWorld) to.getWorld()).getHandle(), CraftLocation.toVec3(to), Vec3.ZERO,
                    to.getYaw(), to.getPitch(), Relative.DELTA,
                    TeleportTransition.PLAY_PORTAL_SOUND.then(TeleportTransition.PLACE_PORTAL_TICKET))
                    .withCause(PlayerTeleportEvent.TeleportCause.END_PORTAL));
        }
    }
}
