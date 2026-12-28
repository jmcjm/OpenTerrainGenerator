package io.github.jmcjm.bte.shared.rules;

import io.github.jmcjm.bte.shared.dimensions.DimensionKeys;
import io.github.jmcjm.bte.shared.gen.SharedBTEChunkGenerator;
import io.github.jmcjm.bte.util.DimensionNameUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.IntStream;

/** {@code DimensionBelow} and {@code DimensionAbove}: players who leave a dimension through its bottom or its top. */
public final class DimensionTravel {

    /** How far from the player's own column BTE looks for ground, so that at most 3 x 3 chunks are generated. */
    private static final int SEARCH_RADIUS = 16;
    private static final double BORDER_MARGIN = 16;
    private static final double MAX_SPEED = 4;

    private DimensionTravel() {}

    static void tick(MinecraftServer server, ResourceKey<Level> dimension, DimensionRules rules) {
        ServerLevel level = rules.leadsElsewhere() ? server.getLevel(dimension) : null;
        if (level == null) return;
        for (ServerPlayer player : List.copyOf(level.players())) {
            // A player who rides with another one may have left with them.
            if (player.level() != level || !player.isAlive() || player.isSpectator()) continue;
            if (rules.below() != null && player.getY() < rules.floor()) {
                travel(player, level, rules.below(), true);
            } else if (rules.above() != null && player.getY() > rules.ceiling()) {
                travel(player, level, rules.above(), false);
            }
        }
    }

    /** The dimension that a preset calls {@code name}: an id, the folder of a preset, or a dimension of Minecraft without its namespace. */
    static @Nullable ServerLevel find(MinecraftServer server, String name) {
        String lowerCase = name.toLowerCase(Locale.ROOT);
        if (name.contains(":")) {
            return level(server, Identifier.tryParse(lowerCase));
        }
        for (ServerLevel level : server.getAllLevels()) {
            if (level.getChunkSource().getGenerator() instanceof SharedBTEChunkGenerator generator
                    && name.equalsIgnoreCase(generator.getPreset().getFolderName())) {
                return level;
            }
        }
        ServerLevel level = server.getLevel(DimensionKeys.bte(DimensionNameUtils.normalizeName(name)));
        return level != null ? level : level(server, Identifier.tryParse(lowerCase));
    }

    private static @Nullable ServerLevel level(MinecraftServer server, @Nullable Identifier id) {
        return id == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }

    private static void travel(ServerPlayer player, ServerLevel from, String name, boolean isFalling) {
        ServerLevel to = find(from.getServer(), name);
        if (to == null) return;

        Entity traveller = player.getRootVehicle();
        double scale = DimensionType.getTeleportationScale(from.dimensionType(), to.dimensionType());
        var border = to.getWorldBorder();
        double x = insideBorder(traveller.getX() * scale, border.getMinX(), border.getMaxX());
        double z = insideBorder(traveller.getZ() * scale, border.getMinZ(), border.getMaxZ());

        Vec3 top = isFalling ? top(to, x, z) : null;
        Vec3 arrival = top != null ? top : ground(to, x, z);
        // The fall, or the glide with an elytra, goes on; the fall distance stays too.
        Vec3 speed = top != null ? traveller.getKnownMovement() : Vec3.ZERO;
        if (top == null) traveller.getSelfAndPassengers().forEach(Entity::resetFallDistance);
        if (speed.length() > MAX_SPEED) speed = speed.normalize().scale(MAX_SPEED);
        traveller.teleport(new TeleportTransition(to, arrival, speed, traveller.getYRot(), traveller.getXRot(),
                false, false, Set.of(), TeleportTransition.DO_NOTHING));
    }

    private static double insideBorder(double position, double min, double max) {
        double margin = Math.min(BORDER_MARGIN, (max - min) / 2);
        return Math.clamp(position, min + margin, max - margin);
    }

    private static int lowest(ServerLevel level) {
        DimensionRules rules = DimensionRulesManager.get(level.dimension());
        return rules == null ? level.getMinY() : Math.max(rules.floor(), level.getMinY());
    }

    /** The highest place for the feet of a player, two blocks under the roof of the world or under {@code DimensionAboveHeight}. */
    private static int highest(ServerLevel level) {
        DimensionRules rules = DimensionRulesManager.get(level.dimension());
        int top = level.getMaxY() - 1;
        // A dimension with a ceiling has its land below it, and nothing leads down from its roof.
        if (level.dimensionType().hasCeiling()) top = level.getMinY() + level.dimensionType().logicalHeight() - 3;
        return Math.max(rules == null ? top : Math.min(rules.ceiling() - 2, top), lowest(level) + 2);
    }

    /** High up in the sky, or null when the dimension has a ceiling or land up to there. */
    private static @Nullable Vec3 top(ServerLevel level, double x, double z) {
        if (level.dimensionType().hasCeiling()) return null;
        BlockPos feet = BlockPos.containing(x, highest(level), z);
        level.getChunk(feet);
        return isFree(level, feet) && isFree(level, feet.above()) ? new Vec3(x, feet.getY(), z) : null;
    }

    /** On the ground nearest to the player's own column, or on a block that BTE places when there is none. */
    private static Vec3 ground(ServerLevel level, double x, double z) {
        BlockPos center = BlockPos.containing(x, 0, z);
        List<BlockPos> columns = IntStream.rangeClosed(-SEARCH_RADIUS, SEARCH_RADIUS).boxed()
                .flatMap(dx -> IntStream.rangeClosed(-SEARCH_RADIUS, SEARCH_RADIUS).mapToObj(dz -> center.offset(dx, 0, dz)))
                .sorted(Comparator.comparingDouble(center::distSqr)).toList();
        for (BlockPos column : columns) {
            if (!level.getWorldBorder().isWithinBounds(column)) continue;
            Integer y = groundIn(level, column.atY(Math.min(surface(level, column), highest(level))), lowest(level));
            if (y != null) return Vec3.atBottomCenterOf(column.atY(y));
        }

        // As in 1.12.2: a block of grass. It lies on the sea where there is one, and else at the bottom.
        int surface = level.dimensionType().hasCeiling() ? (lowest(level) + highest(level)) / 2 : surface(level, center);
        BlockPos platform = center.atY(Math.clamp(surface, lowest(level), highest(level) - 1));
        level.setBlockAndUpdate(platform, Blocks.GRASS_BLOCK.defaultBlockState());
        for (BlockPos pos : List.of(platform.above(), platform.above(2))) {
            if (!isFree(level, pos)) level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
        return Vec3.atBottomCenterOf(platform.above());
    }

    private static int surface(ServerLevel level, BlockPos column) {
        level.getChunk(column);
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ());
    }

    /** The highest place to stand from {@code start} down, or null. Below water or lava there are only caves. */
    static @Nullable Integer groundIn(BlockGetter level, BlockPos start, int lowest) {
        for (int y = start.getY(); y > lowest; y--) {
            BlockPos feet = start.atY(y);
            BlockPos ground = feet.below();
            BlockState state = level.getBlockState(ground);
            if (state.isFaceSturdy(level, ground, Direction.UP) && !EntityTypes.PLAYER.isBlockDangerous(state)
                    && isFree(level, feet) && isFree(level, feet.above())) {
                return y;
            }
            if (!state.getFluidState().isEmpty()) return null;
        }
        return null;
    }

    private static boolean isFree(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty() && !EntityTypes.PLAYER.isBlockDangerous(state);
    }
}
