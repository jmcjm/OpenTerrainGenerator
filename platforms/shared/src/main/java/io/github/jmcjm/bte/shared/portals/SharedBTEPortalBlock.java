package io.github.jmcjm.bte.shared.portals;

import io.github.jmcjm.bte.BTE;
import io.github.jmcjm.bte.shared.commands.BTECommandRegistrar;
import io.github.jmcjm.bte.shared.dimensions.DimensionKeys;
import io.github.jmcjm.bte.shared.dimensions.DimensionManager;
import io.github.jmcjm.bte.shared.gen.SharedBTEChunkGenerator;
import io.github.jmcjm.bte.presets.DimensionPreset;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

public class SharedBTEPortalBlock extends NetherPortalBlock {

    private static volatile Function<String, SharedBTEPortalBlock> portalBlockLookup;
    private static volatile Function<Player, IPortalPlayerData> playerDataAccessor;

    public static void init(
            Function<String, SharedBTEPortalBlock> portalBlockLookup,
            Function<Player, IPortalPlayerData> playerDataAccessor
    ) {
        SharedBTEPortalBlock.portalBlockLookup = portalBlockLookup;
        SharedBTEPortalBlock.playerDataAccessor = playerDataAccessor;
    }

    public static SharedBTEPortalBlock lookupPortalBlock(String portalKey) {
        return portalBlockLookup != null ? portalBlockLookup.apply(PortalTarget.colorOf(portalKey)) : null;
    }

    private final String portalColor;

    public SharedBTEPortalBlock(Properties settings, String portalColor) {
        super(settings);
        this.portalColor = portalColor;
    }

    public String getPortalColor() {
        return portalColor;
    }

    /**
     * The key of the portal that the block at {@code pos} is part of: its color, unless the portal is registered for a
     * dimension that shares the color.
     */
    String portalKeyAt(ServerLevel level, BlockPos pos) {
        Map<String, List<BlockPos>> sharing = SharedPortalRegistry.getAll(level.dimension());
        sharing.keySet().removeIf(key -> PortalTarget.dimensionOf(key) == null || !PortalTarget.colorOf(key).equals(this.portalColor));
        if (sharing.isEmpty()) return this.portalColor;

        BlockPos bottom = pos;
        while (level.getBlockState(bottom.below()).is(this)) {
            bottom = bottom.below();
        }
        Direction.Axis axis = level.getBlockState(bottom).getValue(AXIS);
        for (Direction.AxisDirection side : Direction.AxisDirection.values()) {
            Direction along = Direction.get(side, axis);
            for (BlockPos p = bottom; level.getBlockState(p).is(this); p = p.relative(along)) {
                for (Map.Entry<String, List<BlockPos>> entry : sharing.entrySet()) {
                    if (entry.getValue().contains(p)) return entry.getKey();
                }
            }
        }
        return this.portalColor;
    }

    /** Vanilla's spawning, with the PortalMob of the dimension the portal belongs to. */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.isSpawningMonsters()
                && level.getLevelData().getDifficulty() != Difficulty.PEACEFUL
                && level.environmentAttributes().getValue(EnvironmentAttributes.NETHER_PORTAL_SPAWNS_PIGLINS, pos)
                && random.nextInt(2000) < level.getDifficulty().getId()
                && level.anyPlayerCloseEnoughForSpawning(pos)) {
            String portalKey = portalKeyAt(level, pos);
            while (level.getBlockState(pos).is(this)) {
                pos = pos.below();
            }
            EntityType<?> mob = PortalTargetResolver.findByPortalKey(portalKey)
                    .<EntityType<?>>map(PortalTarget::mob).orElse(EntityTypes.ZOMBIFIED_PIGLIN);
            if (level.getBlockState(pos).isValidSpawn(level, pos, mob)) {
                spawnMob(mob, level, pos.above());
            }
        }
    }

    /** Spawns a mob that does not go through the portal at once. */
    public static void spawnMob(EntityType<?> mob, ServerLevel level, BlockPos pos) {
        Entity entity = mob.spawn(level, pos, EntitySpawnReason.STRUCTURE);
        if (entity != null) {
            entity.setPortalCooldown();
            Entity vehicle = entity.getVehicle();
            if (vehicle != null) {
                vehicle.setPortalCooldown();
            }
        }
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effectApplier, boolean isPrecise) {
        if (!entity.isPassenger() && !entity.isVehicle() && entity.canUsePortal(false)) {
            if (level.isClientSide()) {
                entity.setAsInsidePortal(this, pos);
                return;
            }

            if (entity.isOnPortalCooldown()) {
                entity.setPortalCooldown();
            } else {
                if (entity instanceof Player player) {
                    IPortalPlayerData data = playerDataAccessor.apply(player);
                    data.setPortalState(true, this.portalColor);

                    int portalTime = data.getPortalTime();
                    int waitTime = this.getPortalTransitionTime((ServerLevel) level, player);

                    if (portalTime >= waitTime) {
                        doTeleport(player, (ServerLevel) level, pos);
                        data.setPortalTime(0);
                    }
                } else {
                    doTeleport(entity, (ServerLevel) level, pos);
                }
            }
        }
    }

    private void doTeleport(Entity entity, ServerLevel serverLevel, BlockPos pos) {
        if (serverLevel == null) return;

        BlockPos entry = pos.immutable();
        ServerLevel destination = findDestination(serverLevel, entry, () -> {
            if (entity.level() == serverLevel && entity.canUsePortal(false) && !entity.isOnPortalCooldown()
                    && serverLevel.getBlockState(entry).is(this)) {
                doTeleport(entity, serverLevel, entry);
            }
        });

        if (destination != null && !entity.isPassenger()) {
            entity.setPortalCooldown();
            // The destination-side portal is the return trip, so it carries the key
            // of the level the entity is leaving - that way travelling back finds the
            // portal the player originally came from.
            String returnKey = getPortalKeyOfLevel(serverLevel);
            SharedBTETeleporter.teleport(entity, destination, returnKey);
        }
    }

    /** @param retry runs later in this tick when the destination has to be created but cannot be yet; the result is null then */
    private ServerLevel findDestination(ServerLevel currentLevel, BlockPos pos, Runnable retry) {
        MinecraftServer server = currentLevel.getServer();

        // The dimension of a registered portal may have a color of its own by now.
        String registeredKey = portalKeyAt(currentLevel, pos);
        String portalKey = PortalTargetResolver.findByPortalKey(registeredKey).map(PortalTarget::portalKey).orElse(registeredKey);
        String overworldKey = getPortalKeyOfLevel(server.overworld());

        if (currentLevel.dimension() == Level.OVERWORLD) {
            // A portal of the overworld preset's own color, standing in the overworld,
            // leads nowhere - don't spawn a second dimension of the overworld's preset.
            if (portalKey.equals(overworldKey)) {
                return null;
            }
        } else {
            // A portal of the dimension's own color leads back to the overworld,
            // and so does a portal whose color belongs to the overworld's preset.
            if (portalKey.equals(getPortalKeyOfLevel(currentLevel))
                    || portalKey.equals(overworldKey)) {
                return server.overworld();
            }
        }

        // Any other portal travels to the dimension it belongs to (cross-dimension).
        ServerLevel target = findBTEDimension(server, portalKey, retry);
        return target == currentLevel ? server.overworld() : target;
    }

    private ServerLevel findBTEDimension(MinecraftServer server, String portalKey, Runnable retry) {
        Optional<PortalTarget> targetOpt = PortalTargetResolver.findByPortalKey(portalKey);
        if (targetOpt.isEmpty()) {
            return null;
        }
        PortalTarget target = targetOpt.get();

        ServerLevel existing = server.getLevel(target.levelKey());
        if (existing != null) {
            return existing;
        }

        if (target.isNonBTE()) {
            // Non-BTE dimensions only exist if they were part of the world's level stems
            // at creation; there is no runtime-creation path for them.
            return null;
        }

        DimensionPreset preset = BTE.getEngine().getDimensionPresetLoader()
            .getDimensionPresetByFolderName(target.presetFolderName());
        if (preset == null) {
            return null;
        }
        return loadOrCreateDimension(server, preset, retry);
    }

    private ServerLevel loadOrCreateDimension(MinecraftServer server, DimensionPreset preset, Runnable retry) {
        String dimName = DimensionKeys.normalizeName(preset.getFolderName());
        ResourceKey<Level> levelKey = DimensionKeys.bte(dimName);

        ServerLevel existing = server.getLevel(levelKey);
        if (existing != null) {
            return existing;
        }

        DimensionManager manager = BTECommandRegistrar.getDimensionManager();
        if (manager == null) {
            return null;
        }

        if (manager.areLevelsTicking()) {
            manager.runOutsideLevelTick(retry);
            return null;
        }

        if (manager.getDimensionInfo(dimName).isPresent()) {
            if (manager.loadDimensionRuntime(dimName)) {
                return server.getLevel(levelKey);
            }
            return null;
        }

        var result = manager.createDimension(preset.getFolderName());

        if (result.success()) {
            return server.getLevel(levelKey);
        } else {
            return null;
        }
    }

    /**
     * The portal key a level's own portals carry: the one
     * of its PortalTarget — via the preset for BTE levels (works in any slot), via the
     * level key for non-BTE custom dimensions. Vanilla levels have none ("default").
     */
    public static String getPortalKeyOfLevel(ServerLevel level) {
        if (level.getChunkSource().getGenerator() instanceof SharedBTEChunkGenerator gen) {
            DimensionPreset preset = gen.getPreset();
            if (preset != null) {
                Optional<PortalTarget> target = PortalTargetResolver.findByPresetFolder(preset.getFolderName());
                if (target.isPresent()) {
                    return target.get().portalKey();
                }
            }
            return "default";
        }
        return PortalTargetResolver.findByLevelKey(level.dimension())
                .map(PortalTarget::portalKey)
                .orElse("default");
    }

    /** The complete frame around {@code pos} that has no portal in it yet, or null. */
    public static @Nullable PortalSize findEmptyFrame(LevelAccessor level, BlockPos pos, List<LocalMaterialData> frameBlocks,
                                                      int minWidth, int maxWidth, int minHeight, int maxHeight) {
        for (Direction.Axis axis : List.of(Direction.Axis.X, Direction.Axis.Z)) {
            PortalSize size = new PortalSize(level, pos, axis, frameBlocks, minWidth, maxWidth, minHeight, maxHeight);
            if (size.isValid() && size.portalBlockCount == 0) {
                return size;
            }
        }
        return null;
    }

    public static class PortalSize {
        private final LevelAccessor level;
        public final Direction.Axis axis;
        public final Direction rightDir;
        private final Direction leftDir;
        private final List<LocalMaterialData> frameBlocks;
        private final int minWidth;
        private final int maxWidth;
        private final int minHeight;
        private final int maxHeight;
        public int portalBlockCount = 0;
        public BlockPos bottomLeft;
        public int height;
        public int width;

        public PortalSize(LevelAccessor level, BlockPos pos, Direction.Axis axis, List<LocalMaterialData> frameBlocks,
                          int minWidth, int maxWidth, int minHeight, int maxHeight) {
            this.level = level;
            this.axis = axis;
            this.frameBlocks = frameBlocks;
            this.minWidth = minWidth;
            this.maxWidth = maxWidth;
            this.minHeight = minHeight;
            this.maxHeight = maxHeight;

            if (axis == Direction.Axis.X) {
                this.leftDir = Direction.EAST;
                this.rightDir = Direction.WEST;
            } else {
                this.leftDir = Direction.NORTH;
                this.rightDir = Direction.SOUTH;
            }

            BlockPos bottomPos = pos;
            while (bottomPos.getY() > level.getMinY() && isEmpty(level.getBlockState(bottomPos.below()))) {
                bottomPos = bottomPos.below();
            }

            int distLeft = getDistanceToEdge(bottomPos, leftDir);
            if (distLeft > 0) {
                this.bottomLeft = bottomPos.relative(leftDir, distLeft - 1);
                this.width = getDistanceToEdge(bottomLeft, rightDir);
                if (width < minWidth || width > maxWidth) {
                    this.bottomLeft = null;
                    this.width = 0;
                }
            } else {
                this.bottomLeft = bottomPos;
                this.width = getDistanceToEdge(bottomLeft, rightDir);
                if (width < minWidth || width > maxWidth) {
                    this.bottomLeft = null;
                    this.width = 0;
                }
            }

            if (this.bottomLeft != null) {
                this.height = calculateHeight();
            }
        }

        private int getDistanceToEdge(BlockPos pos, Direction dir) {
            for (int i = 0; i <= maxWidth; i++) {
                BlockPos checkPos = pos.relative(dir, i);
                if (!isEmpty(level.getBlockState(checkPos)) || !isFrameBlock(level.getBlockState(checkPos.below()))) {
                    BlockPos framePos = pos.relative(dir, i);
                    return isFrameBlock(level.getBlockState(framePos)) ? i : 0;
                }
            }
            return 0;
        }

        private int calculateHeight() {
            outer:
            for (int h = 0; h <= maxHeight; h++) {
                for (int w = 0; w < this.width; w++) {
                    BlockPos checkPos = bottomLeft.relative(rightDir, w).above(h);
                    BlockState state = level.getBlockState(checkPos);

                    if (!isEmpty(state)) {
                        break outer;
                    }

                    if (state.getBlock() instanceof SharedBTEPortalBlock) {
                        portalBlockCount++;
                    }

                    if (w == 0 && !isFrameBlock(level.getBlockState(checkPos.relative(leftDir)))) {
                        break outer;
                    }
                    if (w == width - 1 && !isFrameBlock(level.getBlockState(checkPos.relative(rightDir)))) {
                        break outer;
                    }
                }
                this.height = h + 1;
            }

            for (int w = 0; w < this.width; w++) {
                if (!isFrameBlock(level.getBlockState(bottomLeft.relative(rightDir, w).above(height)))) {
                    this.height = 0;
                    break;
                }
            }

            return (height >= minHeight && height <= maxHeight) ? height : 0;
        }

        private boolean isEmpty(BlockState state) {
            return state.isAir() || state.getBlock() == Blocks.WATER || state.getBlock() instanceof SharedBTEPortalBlock;
        }

        private boolean isFrameBlock(BlockState state) {
            return SharedPortalConfigResolver.isFrameBlock(state, frameBlocks);
        }

        public boolean isValid() {
            return bottomLeft != null && width >= minWidth && width <= maxWidth && height >= minHeight && height <= maxHeight;
        }

        public void placePortalBlocks(String portalKey) {
            Block portalBlock = SharedBTEPortalBlock.lookupPortalBlock(portalKey);
            if (portalBlock == null) return;

            BlockState portalState = portalBlock.defaultBlockState().setValue(NetherPortalBlock.AXIS, this.axis);

            for (int w = 0; w < this.width; w++) {
                for (int h = 0; h < this.height; h++) {
                    BlockPos portalPos = bottomLeft.relative(rightDir, w).above(h);
                    if (level instanceof Level realLevel) {
                        realLevel.setBlock(portalPos, portalState, Block.UPDATE_ALL);
                    }
                }
            }

            if (level instanceof Level realLevel) {
                SharedPortalRegistry.register(realLevel.dimension(), portalKey, bottomLeft, rightDir, width);
            }
        }
    }
}
