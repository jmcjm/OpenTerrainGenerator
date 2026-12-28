package io.github.jmcjm.bte.paper;

import com.destroystokyo.paper.event.player.PlayerPostRespawnEvent;
import com.destroystokyo.paper.event.server.ServerTickEndEvent;
import com.destroystokyo.paper.event.server.ServerTickStartEvent;
import io.github.jmcjm.bte.shared.rules.DimensionRulesManager;
import io.github.jmcjm.bte.shared.rules.PlayerVisits;
import io.github.jmcjm.bte.shared.time.TimeGroups;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import org.bukkit.ExplosionResult;
import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.world.TimeSkipEvent;
import org.bukkit.plugin.Plugin;

import java.util.List;

/** The {@code DimensionRules} on Paper, where events take the place of the mod's mixins. */
final class PaperDimensionRules implements Listener {

    private final Plugin plugin;

    PaperDimensionRules(Plugin plugin) {
        this.plugin = plugin;
    }

    private static ServerLevel level(World world) {
        return ((CraftWorld) world).getHandle();
    }

    private static ServerPlayer handle(Player player) {
        return ((CraftPlayer) player).getHandle();
    }

    @EventHandler
    public void onTickStart(ServerTickStartEvent event) {
        DimensionRulesManager.beforeLevelsTick(MinecraftServer.getServer());
        TimeGroups.tick();
    }

    @EventHandler
    public void onTickEnd(ServerTickEndEvent event) {
        DimensionRulesManager.afterLevelsTick(MinecraftServer.getServer());
    }

    /** Minecraft does not skip when it is morning already. Paper asks for a whole day then, when two dimensions of a group sleep. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onNightSkip(TimeSkipEvent event) {
        if (event.getSkipReason() == TimeSkipEvent.SkipReason.NIGHT_SKIP && TimeGroups.isWakingUp(level(event.getWorld()))) {
            event.setSkipAmount(0);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        PlayerVisits.loggedIn(handle(event.getPlayer()));
    }

    @EventHandler
    public void onChangedWorld(PlayerChangedWorldEvent event) {
        PlayerVisits.changedDimension(handle(event.getPlayer()));
    }

    /** The event comes before the change. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameMode(PlayerGameModeChangeEvent event) {
        Player player = event.getPlayer();
        if (player.getGameMode() != GameMode.SPECTATOR) return;
        this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
            if (player.isOnline()) PlayerVisits.changedGameMode(handle(player));
        });
    }

    // A plugin can respawn only dead players.
    @EventHandler
    public void onRespawn(PlayerPostRespawnEvent event) {
        PlayerVisits.respawned(handle(event.getPlayer()), event.getRespawnReason() != PlayerRespawnEvent.RespawnReason.END_PORTAL);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onBreak(BlockBreakEvent event) {
        if (!DimensionRulesManager.canPlayersBreak(level(event.getBlock().getWorld()))) {
            event.setCancelled(true);
        }
    }

    // Paper also calls this for flint and steel, hoes and the like, which the mod lets through. Bukkit's isBlock() is
    // false for redstone, string and seeds, whose block has another id.
    @EventHandler(priority = EventPriority.LOW)
    public void onPlace(BlockPlaceEvent event) {
        if (CraftItemStack.asNMSCopy(event.getItemInHand()).getItem() instanceof BlockItem && !DimensionRulesManager.canPlayersPlace(level(event.getBlock().getWorld()))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onEntityExplode(EntityExplodeEvent event) {
        spare(event.getLocation().getWorld(), event.getExplosionResult(), event.blockList());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onBlockExplode(BlockExplodeEvent event) {
        spare(event.getBlock().getWorld(), event.getExplosionResult(), event.blockList());
    }

    /** Without blocks an explosion starts no fire either. A wind charge breaks nothing; it only pushes buttons and opens doors. */
    private static void spare(World world, ExplosionResult result, List<Block> blocks) {
        if (result != ExplosionResult.TRIGGER_BLOCK && !DimensionRulesManager.canExplosionsBreak(level(world))) {
            blocks.clear();
        }
    }
}
