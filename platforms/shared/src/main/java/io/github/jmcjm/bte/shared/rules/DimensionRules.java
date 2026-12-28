package io.github.jmcjm.bte.shared.rules;

import io.github.jmcjm.bte.config.dimensions.WorldPresetConfig;
import io.github.jmcjm.bte.config.settings.preset.DimensionPresetSettings;
import io.github.jmcjm.bte.config.settings.preset.DimensionTravelSettings;
import io.github.jmcjm.bte.config.settings.preset.PlayerRuleSettings;
import io.github.jmcjm.bte.util.BTELog;
import net.minecraft.core.HolderLookup;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.function.Function;

import static io.github.jmcjm.bte.config.settings.preset.PlayerRuleSettings.DEFAULT_GRAVITY;

/**
 * The settings of one dimension that BTE enforces itself while the server runs.
 * The messages are null and the lists empty when nothing is set.
 *
 * @param below the dimension under this one, or null
 * @param above the dimension over this one, or null
 * @param floor players below this height go to {@code below}
 * @param ceiling players above this height go to {@code above}
 * @param gravity 1 for the gravity of Minecraft, 0.5 for half of it
 */
public record DimensionRules(@Nullable String below, @Nullable String above, int floor, int ceiling,
                             double gravity, boolean canPlayersBreak, boolean canPlayersPlace, boolean canExplosionsBreak,
                             @Nullable String welcomeMessage, @Nullable String departMessage,
                             List<RuleItem> itemsOnJoin, List<RuleItem> itemsLostOnJoin,
                             List<RuleItem> itemsOnLeave, List<RuleItem> itemsLostOnLeave, List<RuleItem> itemsOnRespawn) {

    /** Void damage starts 64 blocks under the world, and a player falls up to 4 blocks per tick. */
    private static final int DEEPEST_FLOOR = 60;
    private static final int LEAST_ROOM = 8;

    /**
     * @param preset the settings of the preset, or null for a dimension without one
     * @param layers what the WorldPreset sets, the stronger layer last
     * @param minY the lowest block of the dimension
     * @param topY the height above its highest block
     */
    public static DimensionRules of(String dimension, @Nullable DimensionPresetSettings preset, int minY, int topY,
                                    HolderLookup.Provider registries, WorldPresetConfig.@Nullable DimensionRules... layers) {
        DimensionTravelSettings travel = preset == null ? null : preset.getDimensionTravelSettings();
        String below = name(strongest(travel == null ? null : travel.getDimensionBelow(), layer -> layer.DimensionBelow, layers));
        String above = name(strongest(travel == null ? null : travel.getDimensionAbove(), layer -> layer.DimensionAbove, layers));
        Integer floor = strongest(travel == null ? null : number(travel.getDimensionBelowHeight()), layer -> layer.DimensionBelowHeight, layers);
        Integer ceiling = strongest(travel == null ? null : number(travel.getDimensionAboveHeight()), layer -> layer.DimensionAboveHeight, layers);

        int lowest = below == null ? minY : Math.max(floor == null ? minY : floor, minY - DEEPEST_FLOOR);
        int highest = above == null ? topY : ceiling == null ? topY : ceiling;
        if (Math.min(highest, topY) - Math.max(lowest, minY) < LEAST_ROOM) {
            BTELog.warn("DimensionBelowHeight {} and DimensionAboveHeight {} leave no room to stand in {}, so DimensionBelow and DimensionAbove are off there",
                    lowest, highest, dimension);
            below = above = null;
            lowest = minY;
            highest = topY;
        }

        PlayerRuleSettings player = preset == null ? null : preset.getPlayerRuleSettings();
        double gravity = strongest(player == null ? DEFAULT_GRAVITY : player.getGravityFactor(), layer -> layer.GravityFactor, layers);
        return new DimensionRules(below, above, lowest, highest,
                Math.clamp(gravity, 0, 1) / DEFAULT_GRAVITY,
                strongest(player == null || player.isPlayersCanBreakBlocks(), layer -> layer.PlayersCanBreakBlocks, layers),
                strongest(player == null || player.isPlayersCanPlaceBlocks(), layer -> layer.PlayersCanPlaceBlocks, layers),
                strongest(player == null || player.isExplosionsCanBreakBlocks(), layer -> layer.ExplosionsCanBreakBlocks, layers),
                name(strongest(player == null ? null : player.getWelcomeMessage(), layer -> layer.WelcomeMessage, layers)),
                name(strongest(player == null ? null : player.getDepartMessage(), layer -> layer.DepartMessage, layers)),
                items("ItemsToAddOnJoinDimension", dimension, registries,
                        strongest(player == null ? null : player.getItemsToAddOnJoinDimension(), layer -> layer.ItemsToAddOnJoinDimension, layers)),
                items("ItemsToRemoveOnJoinDimension", dimension, registries,
                        strongest(player == null ? null : player.getItemsToRemoveOnJoinDimension(), layer -> layer.ItemsToRemoveOnJoinDimension, layers)),
                items("ItemsToAddOnLeaveDimension", dimension, registries,
                        strongest(player == null ? null : player.getItemsToAddOnLeaveDimension(), layer -> layer.ItemsToAddOnLeaveDimension, layers)),
                items("ItemsToRemoveOnLeaveDimension", dimension, registries,
                        strongest(player == null ? null : player.getItemsToRemoveOnLeaveDimension(), layer -> layer.ItemsToRemoveOnLeaveDimension, layers)),
                items("ItemsToAddOnRespawn", dimension, registries,
                        strongest(player == null ? null : player.getItemsToAddOnRespawn(), layer -> layer.ItemsToAddOnRespawn, layers)));
    }

    private static List<RuleItem> items(String setting, String dimension, HolderLookup.Provider registries, @Nullable String text) {
        return text == null ? List.of() : RuleItem.parse(text, setting + " of " + dimension, registries);
    }

    @SafeVarargs
    private static <L, T> @Nullable T strongest(@Nullable T preset, Function<L, @Nullable T> value, @Nullable L... layers) {
        return Arrays.stream(layers).filter(Objects::nonNull).map(value).filter(Objects::nonNull).reduce((weaker, stronger) -> stronger).orElse(preset);
    }

    private static @Nullable String name(@Nullable String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }

    @SuppressWarnings("OptionalUsedAsFieldOrParameterType")
    private static @Nullable Integer number(OptionalInt value) {
        return value.isPresent() ? value.getAsInt() : null;
    }

    public boolean leadsElsewhere() {
        return below != null || above != null;
    }

    /** Whether something happens when a player enters, leaves or respawns. */
    boolean hasVisitRules() {
        return welcomeMessage != null || departMessage != null || !itemsOnJoin.isEmpty() || !itemsLostOnJoin.isEmpty()
                || !itemsOnLeave.isEmpty() || !itemsLostOnLeave.isEmpty() || !itemsOnRespawn.isEmpty();
    }

    boolean changesAnything() {
        return leadsElsewhere() || hasVisitRules() || gravity != 1 || !canPlayersBreak || !canPlayersPlace || !canExplosionsBreak;
    }
}
