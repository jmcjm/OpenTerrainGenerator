package io.github.jmcjm.bte.shared.time;

import io.github.jmcjm.bte.config.dimensions.WorldPresetConfig;
import io.github.jmcjm.bte.shared.dimensions.DimensionKeys;
import io.github.jmcjm.bte.shared.platform.GameInternals;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.DimensionNameUtils;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.clock.ClockTimeMarkers;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.gamerules.GameRules;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * {@code TimeGroup} of a WorldPreset. Every dimension has its own time; those of a group have one clock and one
 * {@code advance_time} together. Read at every start, so a changed group also counts in worlds that exist already.
 */
public final class TimeGroups {

    private static List<Group> groups = List.of();

    private TimeGroups() {}

    /** Puts the loaded dimensions into their groups. The first one with a clock in its dimension type brings the time and the rule. */
    public static void load(MinecraftServer server, @Nullable WorldPresetConfig world) {
        // A dimension may have left its group: the group lost its other members, or was read anew after a command.
        groups.forEach(Group::dissolve);
        List<Group> loaded = new ArrayList<>();
        members(world).forEach((name, dimensions) -> {
            List<ServerLevel> levels = dimensions.stream().map(server::getLevel).filter(Objects::nonNull).toList();
            Optional<ServerLevel> first = levels.stream().filter(level -> level.dimensionType().defaultClock().isPresent()).findFirst();
            if (levels.size() < 2 || first.isEmpty()) {
                BTELog.warn("TimeGroup {} does nothing: it needs two dimensions of this world, one of them with a time of day, and has {}. Capital letters count in the name",
                        name, levels.stream().map(level -> level.dimension().identifier()).toList());
                return;
            }
            if (!GameInternals.hasTimePerDimension()) {
                BTELog.info("TimeGroup {} has no effect: time.affects-all-worlds in paper-global.yml gives all dimensions one time", name);
                return;
            }
            loaded.add(Group.of(server, levels, first.get()));
            BTELog.info("Time group {}: {} share the time of {}", name,
                    levels.stream().map(level -> level.dimension().identifier()).toList(), first.get().dimension().identifier());
        });
        groups = List.copyOf(loaded);
    }

    /** The dimensions of each group, in the order Overworld, Nether, End, Dimensions. */
    static Map<String, Set<ResourceKey<Level>>> members(@Nullable WorldPresetConfig world) {
        Map<String, Set<ResourceKey<Level>>> members = new LinkedHashMap<>();
        if (world == null) return members;
        add(members, world.Overworld, Level.OVERWORLD);
        add(members, world.Nether, Level.NETHER);
        add(members, world.End, Level.END);
        if (world.Dimensions != null) {
            for (WorldPresetConfig.BTEDimension entry : world.Dimensions) {
                String name = entry.hasPreset() ? entry.PresetFolderName : entry.DimensionName;
                if (name != null) add(members, entry, DimensionKeys.bte(DimensionNameUtils.normalizeName(name)));
            }
        }
        return members;
    }

    private static void add(Map<String, Set<ResourceKey<Level>>> members, WorldPresetConfig.@Nullable BTEDimension entry, ResourceKey<Level> dimension) {
        if (entry != null && entry.TimeGroup != null && !entry.TimeGroup.isBlank()) {
            members.computeIfAbsent(entry.TimeGroup.trim(), name -> new LinkedHashSet<>()).add(dimension);
        }
    }

    /** Called every tick, also while the game is frozen: a command in one dimension of a group reaches the others here. */
    public static void tick() {
        for (Group group : groups) {
            group.tick();
        }
    }

    /** Whether the morning has just come for the time group of {@code level}, so that another night skip would take a whole day. */
    public static boolean isWakingUp(ServerLevel level) {
        return groups.stream().anyMatch(group -> group.levels.contains(level)) && level.dimensionType().defaultClock()
                .filter(clock -> level.clockManager().isAtTimeMarker(clock, ClockTimeMarkers.WAKE_UP_FROM_SLEEP)).isPresent();
    }

    public static void clear() {
        groups = List.of();
    }

    private static final class Group {
        private final List<ServerLevel> levels;
        private final SharedClock clock;
        /** The clocks that the shared one replaces, for each dimension. */
        private final Map<ServerLevel, Map<Holder<WorldClock>, ServerClockManager.ServerClockInstance>> ownClocks;
        private boolean advances;

        private Group(List<ServerLevel> levels, SharedClock clock,
                      Map<ServerLevel, Map<Holder<WorldClock>, ServerClockManager.ServerClockInstance>> ownClocks, boolean advances) {
            this.levels = levels;
            this.ownClocks = ownClocks;
            this.clock = clock;
            this.advances = advances;
        }

        static Group of(MinecraftServer server, List<ServerLevel> levels, ServerLevel first) {
            // Local difficulty reads the overworld's clock in every dimension.
            Set<Holder<WorldClock>> definitions = new LinkedHashSet<>();
            server.registryAccess().get(WorldClocks.OVERWORLD).ifPresent(definitions::add);
            levels.forEach(level -> level.dimensionType().defaultClock().ifPresent(definitions::add));

            ServerClockManager source = GameInternals.ownClocks(first);
            SharedClock clock = new SharedClock(server, source.getInstance(first.dimensionType().defaultClock().orElseThrow()).packState());
            GameInternals.followRulesOf(clock, first);
            for (Holder<WorldClock> definition : definitions) {
                GameInternals.timeMarkers(source.getInstance(definition)).forEach(GameInternals.timeMarkers(clock)::putIfAbsent);
            }
            Map<ServerLevel, Map<Holder<WorldClock>, ServerClockManager.ServerClockInstance>> ownClocks = new HashMap<>();
            for (ServerLevel level : levels) {
                Map<Holder<WorldClock>, ServerClockManager.ServerClockInstance> clocks = GameInternals.clocks(GameInternals.ownClocks(level));
                Map<Holder<WorldClock>, ServerClockManager.ServerClockInstance> own = new HashMap<>();
                definitions.forEach(definition -> own.put(definition, clocks.put(definition, clock)));
                ownClocks.put(level, own);
            }
            Group group = new Group(levels, clock, ownClocks, first.getGameRules().get(GameRules.ADVANCE_TIME));
            group.applyRule();
            group.announce();
            return group;
        }

        void tick() {
            for (ServerLevel level : this.levels) {
                if (level.getGameRules().get(GameRules.ADVANCE_TIME) != this.advances) {
                    this.advances = !this.advances;
                    applyRule();
                    break;
                }
            }
            if (this.clock.takeChange()) {
                announce();
                wakePlayers();
            }
        }

        /** Gives every dimension its own clocks back, with the time of the group. */
        void dissolve() {
            this.ownClocks.forEach((level, own) -> {
                own.values().forEach(clock -> clock.loadFrom(this.clock.packState()));
                GameInternals.clocks(GameInternals.ownClocks(level)).putAll(own);
            });
        }

        /**
         * After the night was slept through in one dimension. Minecraft would wake the players in the others only after it
         * has looked who sleeps, and they would skip the new day too.
         */
        private void wakePlayers() {
            for (ServerLevel level : this.levels) {
                if (level.players().stream().noneMatch(ServerPlayer::isSleeping)) continue;
                level.updateSkyBrightness();
                for (ServerPlayer player : List.copyOf(level.players())) {
                    if (player.isSleeping() && player.getInBlockState().getBlock() instanceof AbstractBedBlock bed
                            && !bed.getBedRule(level, player.blockPosition()).canSleep(level)) {
                        player.stopSleepInBed(false, true);
                    }
                }
            }
        }

        private void applyRule() {
            for (ServerLevel level : this.levels) {
                if (level.getGameRules().get(GameRules.ADVANCE_TIME) != this.advances) {
                    GameInternals.setLevelGameRule(level, GameRules.ADVANCE_TIME, this.advances);
                }
            }
        }

        private void announce() {
            for (ServerLevel level : this.levels) {
                level.clockManager().setDirty();
                level.environmentAttributes().invalidateTickCache();
                level.players().forEach(GameInternals::sendTime);
            }
        }
    }
}
