package io.github.jmcjm.bte.shared.rules;

import io.github.jmcjm.bte.config.dimensions.WorldPresetConfig;
import io.github.jmcjm.bte.config.settings.preset.DimensionPresetSettings;
import io.github.jmcjm.bte.config.settings.preset.DimensionTravelSettings;
import io.github.jmcjm.bte.util.BTELog;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.function.Function;

/**
 * The settings of one dimension that BTE enforces itself while the server runs.
 *
 * @param below the dimension under this one, or null
 * @param above the dimension over this one, or null
 * @param floor players below this height go to {@code below}
 * @param ceiling players above this height go to {@code above}
 */
public record DimensionRules(@Nullable String below, @Nullable String above, int floor, int ceiling) {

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
                                    WorldPresetConfig.@Nullable DimensionRules... layers) {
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
            return new DimensionRules(null, null, minY, topY);
        }
        return new DimensionRules(below, above, lowest, highest);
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
}
