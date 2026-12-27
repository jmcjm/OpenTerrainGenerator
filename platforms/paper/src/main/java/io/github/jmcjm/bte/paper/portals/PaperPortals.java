package io.github.jmcjm.bte.paper.portals;

import com.destroystokyo.paper.event.server.ServerTickEndEvent;
import io.github.jmcjm.bte.constants.Constants;
import io.github.jmcjm.bte.shared.gen.SharedBTEChunkGenerator;
import io.github.jmcjm.bte.shared.portals.PortalTarget;
import io.github.jmcjm.bte.shared.portals.PortalTargetResolver;
import io.github.jmcjm.bte.shared.portals.SharedBTEPortalBlock;
import io.github.jmcjm.bte.shared.portals.SharedBTETeleporter;
import io.github.jmcjm.bte.shared.portals.SharedPortalConfigResolver;
import io.github.jmcjm.bte.shared.portals.SharedPortalIgnitionHandler;
import io.github.jmcjm.bte.shared.portals.SharedPortalRegistry;
import io.github.jmcjm.bte.util.BTELog;
import net.kyori.adventure.text.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.PortalShape;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.PortalType;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.event.CraftEventFactory;
import org.bukkit.craftbukkit.event.PortalEventResult;
import org.bukkit.craftbukkit.util.BlockStateListPopulator;
import org.bukkit.craftbukkit.util.CraftLocation;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPhysicsEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityPortalEnterEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.world.PortalCreateEvent;
import org.bukkit.event.world.WorldInitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * BTE's portals on Paper. The mod has a portal block per color, and the color says where a portal leads. Here the fill is
 * the vanilla portal block, and {@link PortalStore} remembers what the color would say. Ignition, the frame, the search
 * for the exit and the portal built there are the mod's code.
 */
public final class PaperPortals implements Listener {
    private static final int CHECK_INTERVAL = 20;
    private static final NamespacedKey PORTAL_TIME = new NamespacedKey(Constants.MOD_ID_SHORT, "portal_time");

    /** How many ticks a player has been standing in a BTE portal. */
    private static final class PortalTime {
        private int ticks;
        private boolean inPortal = true;

        private PortalTime(int ticks) {
            this.ticks = ticks;
        }
    }

    private final Plugin plugin;
    private final MinecraftServer server;
    private final PortalStore store;
    private final Map<UUID, PortalTime> portalTimes = new HashMap<>();
    private final FrameUpdates frameUpdates = new FrameUpdates();
    private boolean frameUpdatesRegistered;
    private boolean spawningMob;

    public PaperPortals(Plugin plugin, MinecraftServer server) {
        this.plugin = plugin;
        this.server = server;
        this.store = new PortalStore(server.getWorldPath(LevelResource.ROOT));
        server.getAllLevels().forEach(this::separateFromNetherPortals);
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        updateFrameListener();
    }

    @EventHandler
    public void onWorldInit(WorldInitEvent event) {
        separateFromNetherPortals(((CraftWorld) event.getWorld()).getHandle());
    }

    private void separateFromNetherPortals(ServerLevel level) {
        NetherPortalSearch.install(level, pos -> this.store.at(level.dimension(), pos) != null);
    }

    // ---- What a portal block belongs to ----

    /**
     * The BTE portal that the portal block at {@code pos} is part of, or null when it is vanilla's. The record alone does
     * not decide: the blocks may have been changed in a way no event tells about.
     */
    private @Nullable Portal find(ServerLevel level, BlockPos pos) {
        Portal recorded = this.store.at(level.dimension(), pos);
        if (recorded != null) {
            if (recorded.isIntact(level)) return recorded;
            discard(level, recorded);
        }
        return adopt(level, pos);
    }

    /** Forgets a portal that is no longer whole. What is left of its fill would be a Nether portal, so it goes too. */
    private void discard(ServerLevel level, Portal portal) {
        this.store.remove(portal);
        updateFrameListener();
        BTELog.info("Removed the OTG portal at {}", portal);
        for (BlockPos pos : portal.fillPositions()) {
            BlockState state = level.getBlockState(pos);
            if (state.is(Blocks.NETHER_PORTAL)
                    && !PortalShape.findAnyShape(level, pos, state.getValue(NetherPortalBlock.AXIS)).isComplete()) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    /**
     * Finds out where a portal without a record leads: one that the mod built and registered, or one that a world edit
     * put there. A frame that fits several dimensions gives a portal that leads nowhere, rather than to the wrong one.
     */
    private @Nullable Portal adopt(ServerLevel level, BlockPos pos) {
        BlockPos below = pos;
        while (level.getBlockState(below).is(Blocks.NETHER_PORTAL)) {
            below = below.below();
        }
        boolean obsidian = level.getBlockState(below).is(Blocks.OBSIDIAN);
        Map<String, List<BlockPos>> fromMod = SharedPortalRegistry.getAll(level.dimension());
        // Nearly every portal that gets here is a Nether portal in use.
        if (obsidian && fromMod.isEmpty()) return null;

        Portal portal = Portal.scan(level, pos);
        if (portal == null) return null;

        for (Map.Entry<String, List<BlockPos>> entry : fromMod.entrySet()) {
            List<BlockPos> registered = entry.getValue().stream().filter(portal::contains).toList();
            // The mod does not remove a broken portal from its list, and a Nether portal may stand there now.
            if (!registered.isEmpty() && (!obsidian || hasObsidianFrame(entry.getKey(), level))) {
                portal = portal.leadingTo(dimensionOfKey(entry.getKey(), level));
                record(portal);
                registered.forEach(p -> SharedPortalRegistry.unregister(level.dimension(), entry.getKey(), p));
                return portal;
            }
        }
        if (obsidian) return null;

        Set<ResourceKey<Level>> dimensions = new HashSet<>();
        for (PortalTarget target : PortalTargetResolver.resolveTargets()) {
            if (portal.frame().stream().allMatch(block -> SharedPortalConfigResolver.isFrameBlock(block, target.frameBlocks()))) {
                dimensions.add(dimensionOf(target, level));
            }
        }
        if (dimensions.isEmpty()) return null;
        if (dimensions.size() == 1) {
            portal = portal.leadingTo(dimensions.iterator().next());
        }
        record(portal);
        return portal;
    }

    private static boolean hasObsidianFrame(String portalKey, ServerLevel level) {
        return SharedPortalConfigResolver.getFrameBlock(level, portalKey).is(Blocks.OBSIDIAN)
                || PortalTargetResolver.findByPortalKey(portalKey)
                .filter(target -> SharedPortalConfigResolver.isFrameBlock(Blocks.OBSIDIAN, target.frameBlocks())).isPresent();
    }

    private void record(Portal portal) {
        this.store.add(portal);
        updateFrameListener();
        BTELog.info("Recorded the OTG portal at {}", portal);
    }

    // ---- Where a portal leads ----

    /** The dimension a portal lit for {@code target} in {@code level} belongs to. The mod compares colors for this. */
    private ResourceKey<Level> dimensionOf(PortalTarget target, ServerLevel level) {
        for (ServerLevel candidate : List.of(level, this.server.overworld())) {
            if (candidate.dimension().equals(target.levelKey())
                    || candidate.getChunkSource().getGenerator() instanceof SharedBTEChunkGenerator generator
                    && generator.getPreset() != null && generator.getPreset().getFolderName().equals(target.presetFolderName())) {
                return candidate.dimension();
            }
        }
        return target.levelKey();
    }

    /** The dimension that a portal of the mod in {@code level} belongs to. */
    private @Nullable ResourceKey<Level> dimensionOfKey(String portalKey, ServerLevel level) {
        ServerLevel overworld = this.server.overworld();
        if (level != overworld && !portalKey.equals(SharedBTEPortalBlock.getPortalKeyOfLevel(level))
                && portalKey.equals(SharedBTEPortalBlock.getPortalKeyOfLevel(overworld))) {
            return overworld.dimension();
        }
        Optional<PortalTarget> target = PortalTargetResolver.findByPortalKey(portalKey);
        return target.map(t -> dimensionOf(t, level)).orElse(null);
    }

    private @Nullable ServerLevel destination(Portal portal, ServerLevel level) {
        if (portal.dimension() == null) return null;
        if (portal.dimension().equals(level.dimension())) {
            return level == this.server.overworld() ? null : this.server.overworld();
        }
        return this.server.getLevel(portal.dimension());
    }

    // ---- Ignition ----

    // Late, so that a plugin that protects the place has had its say, and before vanilla lights a fire.
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.useInteractedBlock() == Event.Result.DENY) return;

        ServerPlayer player = ((CraftPlayer) event.getPlayer()).getHandle();
        ServerLevel level = player.level();
        BlockPos clicked = ((CraftBlock) event.getClickedBlock()).getPosition();

        // A click on a portal takes a spectator through it, without the event for entering it.
        if (event.getPlayer().getGameMode() == GameMode.SPECTATOR) {
            if (level.getBlockState(clicked).is(Blocks.NETHER_PORTAL)) {
                Portal portal = find(level, clicked);
                if (portal != null) {
                    event.setCancelled(true);
                    travel(player, level, portal);
                }
            }
            return;
        }
        if (event.useItemInHand() == Event.Result.DENY || event.getHand() == null) return;

        InteractionHand hand = event.getHand() == EquipmentSlot.OFF_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        Direction face = CraftBlock.blockFaceToNotch(event.getBlockFace());
        var ignition = SharedPortalIgnitionHandler.findIgnition(player, level, hand,
                new BlockHitResult(Vec3.atCenterOf(clicked), face, clicked, false));
        if (ignition == null) return;

        ResourceKey<Level> dimension = dimensionOf(ignition.target(), level);
        if (this.server.getLevel(dimension) == null) {
            // The mod creates the dimension when the first player goes through. The click stays an ordinary one.
            tell(player, "This world has no dimension " + dimension.identifier() + " for an OTG portal to lead to");
            return;
        }

        event.setCancelled(true);
        if (light(player, level, clicked.relative(face), hand, ignition.frame(), dimension)) {
            SharedPortalIgnitionHandler.useIgnitionSource(player, hand);
        }
    }

    private boolean light(ServerPlayer player, ServerLevel level, BlockPos clicked, InteractionHand hand,
                          SharedBTEPortalBlock.PortalSize size, ResourceKey<Level> dimension) {
        ItemStack stack = player.getItemInHand(hand);
        if ((stack.is(Items.FLINT_AND_STEEL) || stack.is(Items.FIRE_CHARGE))
                && CraftEventFactory.callBlockIgniteEvent(level, clicked, player).isCancelled()) {
            return false;
        }

        // The mod's bottom left is the eastern end of a portal along the X axis.
        BlockPos corner = size.axis == Direction.Axis.X ? size.bottomLeft.relative(size.rightDir, size.width - 1) : size.bottomLeft;
        Set<Block> frame = new HashSet<>();
        Portal portal = new Portal(level.dimension(), corner.immutable(), size.axis, size.width, size.height, dimension, frame);
        BlockState fill = Blocks.NETHER_PORTAL.defaultBlockState().setValue(NetherPortalBlock.AXIS, size.axis);

        BlockStateListPopulator blocks = new BlockStateListPopulator(level);
        for (BlockPos pos : portal.framePositions()) {
            BlockState state = level.getBlockState(pos);
            frame.add(state.getBlock());
            blocks.setBlock(pos, state, Block.UPDATE_ALL);
        }
        portal.fillPositions().forEach(pos -> blocks.setBlock(pos, fill, Block.UPDATE_ALL));
        if (!callCreateEvent(blocks, level, player, PortalCreateEvent.CreateReason.FIRE)) return false;

        portal.fillPositions().forEach(pos -> level.setBlock(pos, fill, Block.UPDATE_ALL));
        record(portal);
        return true;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static boolean callCreateEvent(BlockStateListPopulator blocks, ServerLevel level, Entity entity, PortalCreateEvent.CreateReason reason) {
        return new PortalCreateEvent((List<org.bukkit.block.BlockState>) (List) blocks.getSnapshotBlocks(),
                level.getWorld(), entity.getBukkitEntity(), reason).callEvent();
    }

    /** A Nether portal that is lit where a BTE portal used to be is a Nether portal. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPortalCreate(PortalCreateEvent event) {
        ResourceKey<Level> level = ((CraftWorld) event.getWorld()).getHandle().dimension();
        for (org.bukkit.block.BlockState block : event.getBlocks()) {
            BlockPos pos = new BlockPos(block.getX(), block.getY(), block.getZ());
            forgetFromMod(level, pos);
            Portal portal = this.store.at(level, pos);
            if (portal != null) {
                this.store.remove(portal);
                updateFrameListener();
                BTELog.info("Removed the OTG portal at {}: another portal is created there", portal);
            }
        }
    }

    // ---- The mob ----

    /** Vanilla lets its portal block spawn a zombified piglin. A BTE portal spawns the PortalMob of its dimension. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPortalSpawn(CreatureSpawnEvent event) {
        if (event.getSpawnReason() != CreatureSpawnEvent.SpawnReason.NETHER_PORTAL || this.spawningMob) return;

        ServerLevel level = ((CraftWorld) event.getLocation().getWorld()).getHandle();
        BlockPos pos = CraftLocation.toBlockPos(event.getLocation());
        Portal portal = this.store.at(level.dimension(), pos);
        if (portal == null) return;

        EntityType<?> mob = PortalTargetResolver.resolveTargets().stream()
                .filter(target -> dimensionOf(target, level).equals(portal.dimension()))
                .findFirst().<EntityType<?>>map(PortalTarget::mob).orElse(EntityTypes.ZOMBIFIED_PIGLIN);
        if (mob == EntityTypes.ZOMBIFIED_PIGLIN) return;

        event.setCancelled(true);
        this.spawningMob = true;
        try {
            SharedBTEPortalBlock.spawnMob(mob, level, pos);
        } finally {
            this.spawningMob = false;
        }
    }

    // ---- Travel ----

    /** Vanilla asks this for every portal block an entity touches. Cancelled, it does nothing more with the block. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPortalEnter(EntityPortalEnterEvent event) {
        if (event.getPortalType() != PortalType.NETHER) return;

        ServerLevel level = ((CraftWorld) event.getLocation().getWorld()).getHandle();
        Portal portal = find(level, CraftLocation.toBlockPos(event.getLocation()));
        if (portal == null) {
            // Vanilla's, unless it was the rest of a broken BTE portal
            event.setCancelled(!level.getBlockState(CraftLocation.toBlockPos(event.getLocation())).is(Blocks.NETHER_PORTAL));
            return;
        }
        event.setCancelled(true);

        Entity entity = ((CraftEntity) event.getEntity()).getHandle();
        if (entity.isPassenger() || entity.isVehicle()) return;
        if (entity.isOnPortalCooldown()) {
            entity.setPortalCooldown();
        } else if (entity instanceof ServerPlayer player) {
            PortalTime time = this.portalTimes.computeIfAbsent(player.getUUID(), id -> new PortalTime(0));
            time.inPortal = true;
            if (time.ticks >= ((NetherPortalBlock) Blocks.NETHER_PORTAL).getPortalTransitionTime(level, player)) {
                time.ticks = 0;
                travel(player, level, portal);
            }
        } else {
            travel(entity, level, portal);
        }
    }

    private void travel(Entity entity, ServerLevel level, Portal portal) {
        ServerLevel destination = destination(portal, level);
        if (destination == null) {
            if (entity instanceof ServerPlayer player && portal.dimension() == null) {
                tell(player, "OTG does not know where this portal leads. Break it and light it again");
            } else if (entity instanceof ServerPlayer player && !portal.dimension().equals(level.dimension())) {
                tell(player, "This portal leads to " + portal.dimension().identifier() + ", which this world does not have");
            }
            return;
        }
        entity.setPortalCooldown();
        BlockPos from = entity.blockPosition();
        // The entity is in the middle of its movement now.
        this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
            if (entity.isAlive() && !entity.isRemoved() && entity.level() == level && this.store.contains(portal)) {
                teleport(entity, level, from, destination);
            }
        });
    }

    private void teleport(Entity entity, ServerLevel source, BlockPos from, ServerLevel destination) {
        BlockPos searchPos = SharedBTETeleporter.searchPosition(source, from, destination);
        // Not a Nether portal, so that plugins that link worlds through those leave it alone
        PortalEventResult result = CraftEventFactory.handlePortalEvents(entity, CraftLocation.toBukkit(searchPos, destination),
                PortalType.CUSTOM, SharedBTETeleporter.LINK_RADIUS, SharedBTETeleporter.LINK_RADIUS);
        if (result == null) return;

        destination = ((CraftWorld) result.to().getWorld()).getHandle();
        searchPos = CraftLocation.toBlockPos(result.to());
        Portal exit = findExit(destination, searchPos, source, result.searchRadius());
        if (exit != null) {
            move(entity, destination, exit.corner());
        } else if (result.canCreatePortal() && !entity.isSpectator()) {
            travelToNewExit(entity, source, destination, searchPos);
        }
    }

    private static boolean move(Entity entity, ServerLevel level, BlockPos pos) {
        Vec3 position = Vec3.atBottomCenterOf(pos);
        return entity.teleportTo(level, position.x, position.y, position.z, Set.of(), entity.getYRot(), entity.getXRot(),
                entity instanceof ServerPlayer, PlayerTeleportEvent.TeleportCause.PLUGIN);
    }

    /** The nearest portal in {@code level} that leads back to {@code source}. */
    private @Nullable Portal findExit(ServerLevel level, BlockPos searchPos, ServerLevel source, int radius) {
        List<BlockPos> candidates = new ArrayList<>();
        for (Portal portal : this.store.all()) {
            if (portal.level().equals(level.dimension()) && source.dimension().equals(portal.dimension())) {
                candidates.add(portal.corner());
            }
        }
        SharedPortalRegistry.getAll(level.dimension()).values().forEach(candidates::addAll);
        candidates.removeIf(pos -> horizontalDistance(pos, searchPos) >= (double) radius * radius);
        candidates.sort(Comparator.comparingDouble(pos -> horizontalDistance(pos, searchPos)));

        for (BlockPos pos : candidates) {
            Portal portal = level.getBlockState(pos).is(Blocks.NETHER_PORTAL) ? find(level, pos) : null;
            if (portal == null) {
                forgetAt(level, pos);
            } else if (source.dimension().equals(portal.dimension())) {
                return portal;
            }
        }
        return null;
    }

    private void forgetAt(ServerLevel level, BlockPos pos) {
        Portal portal = this.store.at(level.dimension(), pos);
        if (portal != null) {
            discard(level, portal);
        }
        forgetFromMod(level.dimension(), pos);
    }

    private static void forgetFromMod(ResourceKey<Level> level, BlockPos pos) {
        SharedPortalRegistry.getAll(level).forEach((portalKey, positions) -> {
            if (positions.contains(pos)) {
                SharedPortalRegistry.unregister(level, portalKey, pos);
            }
        });
    }

    private static double horizontalDistance(BlockPos a, BlockPos b) {
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }

    private void travelToNewExit(Entity entity, ServerLevel source, ServerLevel level, BlockPos searchPos) {
        BlockStateListPopulator blocks = new BlockStateListPopulator(level);
        SharedBTETeleporter.Fill fill = SharedBTETeleporter.buildPortal(level, searchPos,
                SharedBTEPortalBlock.getPortalKeyOfLevel(source), Blocks.NETHER_PORTAL.defaultBlockState(), blocks);
        if (!callCreateEvent(blocks, level, entity, PortalCreateEvent.CreateReason.NETHER_PAIR)) return;

        // The blocks come second, in the same tick: a plugin can still cancel the teleport, and then no portal is left there.
        if (!move(entity, level, fill.pos())) return;
        blocks.placeBlocks();
        Portal built = Portal.scan(level, fill.pos());
        if (built != null) {
            record(built.leadingTo(source.dimension()));
        }
    }

    private static void tell(ServerPlayer player, String message) {
        player.getBukkitEntity().sendActionBar(Component.text(message));
    }

    // ---- The time a player has been in a portal. As on Fabric, it is saved, and it starts again outside a portal ----

    @EventHandler
    public void onTickEnd(ServerTickEndEvent event) {
        this.portalTimes.values().removeIf(time -> {
            boolean left = !time.inPortal;
            time.ticks++;
            time.inPortal = false;
            return left;
        });
        if (event.getTickNumber() % CHECK_INTERVAL == 0) {
            checkLoadedPortals();
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        var data = event.getPlayer().getPersistentDataContainer();
        Integer ticks = data.get(PORTAL_TIME, PersistentDataType.INTEGER);
        if (ticks != null) {
            data.remove(PORTAL_TIME);
            this.portalTimes.put(event.getPlayer().getUniqueId(), new PortalTime(ticks));
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        savePortalTime(event.getPlayer());
        this.portalTimes.remove(event.getPlayer().getUniqueId());
    }

    /** At shutdown: Paper saves the players after it has disabled the plugins. */
    public void savePortalTimes() {
        this.plugin.getServer().getOnlinePlayers().forEach(this::savePortalTime);
    }

    private void savePortalTime(Player player) {
        PortalTime time = this.portalTimes.get(player.getUniqueId());
        if (time != null && time.ticks > 0) {
            player.getPersistentDataContainer().set(PORTAL_TIME, PersistentDataType.INTEGER, time.ticks);
        }
    }

    // ---- Keeping records and blocks together ----

    /**
     * Vanilla removes the fill when the frame or the fill is broken, and this removes the record. It also finds what
     * happened without any event, such as an edit of a large region.
     */
    private void checkLoadedPortals() {
        for (Portal portal : this.store.all()) {
            ServerLevel level = this.server.getLevel(portal.level());
            if (level != null && isLoaded(level, portal) && !portal.isIntact(level)) {
                discard(level, portal);
            }
        }
    }

    private static boolean isLoaded(ServerLevel level, Portal portal) {
        // One block more on every side, for the frame
        BlockPos from = portal.corner().offset(-1, 0, -1);
        BlockPos to = portal.oppositeCorner().offset(1, 0, 1);
        for (int x = from.getX() >> 4; x <= to.getX() >> 4; x++) {
            for (int z = from.getZ() >> 4; z <= to.getZ() >> 4; z++) {
                if (level.getChunkIfLoaded(x, z) == null) return false;
            }
        }
        return true;
    }

    /**
     * Physics events are frequent, so BTE listens to them only while a portal has a frame that needs it: one of blocks
     * that can change their state and stay the same block, such as grass under snow.
     */
    private void updateFrameListener() {
        boolean needed = this.store.all().stream().flatMap(portal -> portal.frame().stream())
                .anyMatch(block -> block.getStateDefinition().getPossibleStates().size() > 1);
        if (needed && !this.frameUpdatesRegistered) {
            this.plugin.getServer().getPluginManager().registerEvents(this.frameUpdates, this.plugin);
        } else if (!needed && this.frameUpdatesRegistered) {
            HandlerList.unregisterAll(this.frameUpdates);
        }
        this.frameUpdatesRegistered = needed;
    }

    /**
     * A portal block that hears of a new state of a block in its frame looks for obsidian and disappears. While the frame
     * is whole, the block's other neighbours hear of it, and the portal does not.
     */
    private final class FrameUpdates implements Listener {
        @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
        public void onPhysics(BlockPhysicsEvent event) {
            // Something else changed, and this block hears of it: redstone, for example.
            if (!event.getSourceBlock().equals(event.getBlock())) return;

            CraftBlock block = (CraftBlock) event.getBlock();
            ServerLevel level = ((CraftWorld) block.getWorld()).getHandle();
            BlockPos pos = block.getPosition();
            Set<Direction> portalSides = new HashSet<>();
            for (Direction direction : Direction.values()) {
                Portal portal = PaperPortals.this.store.at(level.dimension(), pos.relative(direction));
                if (portal != null && portal.framePositions().contains(pos) && portal.isIntact(level)) {
                    portalSides.add(direction);
                }
            }
            if (portalSides.isEmpty() || !isOwnChange()) return;

            event.setCancelled(true);
            BlockState state = level.getBlockState(pos);
            for (Direction direction : Direction.values()) {
                if (!portalSides.contains(direction)) {
                    level.neighborShapeChanged(direction.getOpposite(), pos.relative(direction), pos, state, Block.UPDATE_CLIENTS, 511);
                }
            }
            state.updateIndirectNeighbourShapes(level, pos, Block.UPDATE_CLIENTS, 511);
        }

        /**
         * Whether the event is about the new state of its block. An update that a repeater or a comparator sends to the
         * block looks the same, and cancelling that one would cut the block off from redstone. Only the caller differs.
         */
        private static boolean isOwnChange() {
            return StackWalker.getInstance().walk(frames -> frames.filter(frame -> frame.getClassName().startsWith("net.minecraft."))
                    .findFirst().filter(frame -> frame.getMethodName().equals("notifyAndUpdatePhysics")).isPresent());
        }
    }
}
