package io.github.jmcjm.bte.shared.tags;

import io.github.jmcjm.bte.config.settings.biome.BiomeTagSettings;
import io.github.jmcjm.bte.constants.settings.BiomeType;
import io.github.jmcjm.bte.util.minecraft.WoodType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Resolves a biome config's {@link BiomeTagSettings} (the `BiomeTags` and
 * `BiomeType` settings of a .bc file) into the MC tag keys the biome should be
 * bound to: vanilla `minecraft:is_*` tags where one exists, plus the `c:`
 * convention tags ({@link BTEBiomeTagPath}) that tag-targeted biome modifiers
 * and mob spawn selectors of other mods match against.
 *
 * Climate/vegetation families (cold, hot, wet, dry, temperate, dense/sparse
 * vegetation) are bound both as the parent tag and the per-dimension sub-tag
 * (e.g. c:is_cold + c:is_cold/overworld) — tag resolution has already happened
 * by the time these are injected, so parent tags don't expand automatically.
 */
public final class BiomeTagResolver {

    private static final String CONVENTION_NAMESPACE = "c";

    private BiomeTagResolver() {}

    public static Set<TagKey<Biome>> resolve(BiomeTagSettings s) {
        Set<TagKey<Biome>> tags = new LinkedHashSet<>();

        BiomeType type = s.getBiomeType() == null ? BiomeType.OVERWORLD : s.getBiomeType();
        String dimension = switch (type) {
            case OVERWORLD -> "overworld";
            case NETHER -> "nether";
            case END -> "end";
        };
        switch (type) {
            case OVERWORLD -> { tags.add(BiomeTags.IS_OVERWORLD); conv(tags, BTEBiomeTagPath.IS_OVERWORLD); }
            case NETHER -> { tags.add(BiomeTags.IS_NETHER); conv(tags, BTEBiomeTagPath.IS_NETHER); }
            case END -> { tags.add(BiomeTags.IS_END); conv(tags, BTEBiomeTagPath.IS_END); }
        }

        // Climate/vegetation families: parent + per-dimension sub-tag
        if (s.isCold()) climate(tags, BTEBiomeTagPath.IS_COLD, dimension);
        if (s.isHot()) climate(tags, BTEBiomeTagPath.IS_HOT, dimension);
        if (s.isWet()) climate(tags, BTEBiomeTagPath.IS_WET, dimension);
        if (s.isDry()) climate(tags, BTEBiomeTagPath.IS_DRY, dimension);
        if (s.isTemperate()) climate(tags, BTEBiomeTagPath.IS_TEMPERATE, dimension);
        if (s.isDenseVegetation()) climate(tags, BTEBiomeTagPath.IS_DENSE_VEGETATION, dimension);
        if (s.isSparseVegetation()) climate(tags, BTEBiomeTagPath.IS_SPARSE_VEGETATION, dimension);

        // Categories with a vanilla counterpart
        if (s.isBadlands()) { tags.add(BiomeTags.IS_BADLANDS); conv(tags, BTEBiomeTagPath.IS_BADLANDS); }
        if (s.isBeach()) { tags.add(BiomeTags.IS_BEACH); conv(tags, BTEBiomeTagPath.IS_BEACH); }
        if (s.isForest()) { tags.add(BiomeTags.IS_FOREST); conv(tags, BTEBiomeTagPath.IS_FOREST); }
        if (s.isHill()) { tags.add(BiomeTags.IS_HILL); conv(tags, BTEBiomeTagPath.IS_HILL); }
        if (s.isJungle()) { tags.add(BiomeTags.IS_JUNGLE); conv(tags, BTEBiomeTagPath.IS_JUNGLE); }
        if (s.isMountain()) { tags.add(BiomeTags.IS_MOUNTAIN); conv(tags, BTEBiomeTagPath.IS_MOUNTAIN); }
        if (s.isRiver()) { tags.add(BiomeTags.IS_RIVER); conv(tags, BTEBiomeTagPath.IS_RIVER); }
        if (s.isSavanna()) { tags.add(BiomeTags.IS_SAVANNA); conv(tags, BTEBiomeTagPath.IS_SAVANNA); }
        if (s.isTaiga()) { tags.add(BiomeTags.IS_TAIGA); conv(tags, BTEBiomeTagPath.IS_TAIGA); }
        if (s.isOcean() || s.isShallowOcean() || s.isDeepOcean()) {
            tags.add(BiomeTags.IS_OCEAN);
            conv(tags, BTEBiomeTagPath.IS_OCEAN);
        }
        if (s.isDeepOcean()) { tags.add(BiomeTags.IS_DEEP_OCEAN); conv(tags, BTEBiomeTagPath.IS_DEEP_OCEAN); }
        if (s.isShallowOcean()) conv(tags, BTEBiomeTagPath.IS_SHALLOW_OCEAN);

        // Mountain sub-tags imply the parent
        if (s.isPeak()) { tags.add(BiomeTags.IS_MOUNTAIN); conv(tags, BTEBiomeTagPath.IS_MOUNTAIN); conv(tags, BTEBiomeTagPath.IS_MOUNTAIN_PEAK); }
        if (s.isSlope()) { tags.add(BiomeTags.IS_MOUNTAIN); conv(tags, BTEBiomeTagPath.IS_MOUNTAIN); conv(tags, BTEBiomeTagPath.IS_MOUNTAIN_SLOPE); }

        // Convention-only categories
        if (s.isAquatic()) conv(tags, BTEBiomeTagPath.IS_AQUATIC);
        if (s.isAquaticIcy()) conv(tags, BTEBiomeTagPath.IS_AQUATIC_ICY);
        if (s.isBirchForest()) conv(tags, BTEBiomeTagPath.IS_BIRCH_FOREST);
        if (s.isCave()) conv(tags, BTEBiomeTagPath.IS_CAVE);
        if (s.isDarkForest()) conv(tags, BTEBiomeTagPath.IS_DARK_FOREST);
        if (s.isDead()) conv(tags, BTEBiomeTagPath.IS_DEAD);
        if (s.isDesert()) conv(tags, BTEBiomeTagPath.IS_DESERT);
        if (s.isFloral() || s.isFlowerForest()) conv(tags, BTEBiomeTagPath.IS_FLORAL);
        if (s.isFlowerForest()) conv(tags, BTEBiomeTagPath.IS_FLOWER_FOREST);
        if (s.isIcy()) conv(tags, BTEBiomeTagPath.IS_ICY);
        if (s.isLush()) conv(tags, BTEBiomeTagPath.IS_LUSH);
        if (s.isMagical()) conv(tags, BTEBiomeTagPath.IS_MAGICAL);
        if (s.isMushroom()) conv(tags, BTEBiomeTagPath.IS_MUSHROOM);
        if (s.isNetherForest()) conv(tags, BTEBiomeTagPath.IS_NETHER_FOREST);
        if (s.isOldGrowth()) conv(tags, BTEBiomeTagPath.IS_OLD_GROWTH);
        if (s.isOuterEndIsland()) conv(tags, BTEBiomeTagPath.IS_OUTER_END_ISLAND);
        if (s.isPlains()) conv(tags, BTEBiomeTagPath.IS_PLAINS);
        if (s.isPlateau()) conv(tags, BTEBiomeTagPath.IS_PLATEAU);
        if (s.isRare()) conv(tags, BTEBiomeTagPath.IS_RARE);
        if (s.isSandy()) conv(tags, BTEBiomeTagPath.IS_SANDY);
        if (s.isSnowy() || s.isSnowyPlains()) conv(tags, BTEBiomeTagPath.IS_SNOWY);
        if (s.isSnowyPlains()) conv(tags, BTEBiomeTagPath.IS_SNOWY_PLAINS);
        if (s.isSpooky()) conv(tags, BTEBiomeTagPath.IS_SPOOKY);
        if (s.isStonyShores()) conv(tags, BTEBiomeTagPath.IS_STONY_SHORES);
        if (s.isSwamp()) conv(tags, BTEBiomeTagPath.IS_SWAMP);
        if (s.isTheVoid()) conv(tags, BTEBiomeTagPath.IS_VOID);
        if (s.isUnderground()) conv(tags, BTEBiomeTagPath.IS_UNDERGROUND);
        if (s.isWasteland()) conv(tags, BTEBiomeTagPath.IS_WASTELAND);
        if (s.isWindswept()) conv(tags, BTEBiomeTagPath.IS_WINDSWEPT);
        if (s.isNoDefaultMonsters()) conv(tags, BTEBiomeTagPath.NO_DEFAULT_MONSTERS);
        if (s.isHiddenFromLocatorSelection()) conv(tags, BTEBiomeTagPath.HIDDEN_FROM_LOCATOR_SELECTION);

        if (s.isConiferousTrees()) conv(tags, BTEBiomeTagPath.IS_TREE_CONIFEROUS);
        if (s.isDeciduousTrees()) conv(tags, BTEBiomeTagPath.IS_TREE_DECIDUOUS);
        if (s.isJungleTrees()) conv(tags, BTEBiomeTagPath.IS_TREE_JUNGLE);
        if (s.isSavannaTrees()) conv(tags, BTEBiomeTagPath.IS_TREE_SAVANNA);

        WoodType woodType = s.getPrimaryWoodType();
        if (woodType != null && woodType != WoodType.NONE) {
            convPath(tags, BTEBiomeTagPath.PRIMARY_WOOD_TYPE.getPath() + "/" + woodType.name().toLowerCase());
        }

        return tags;
    }

    private static void climate(Set<TagKey<Biome>> out, BTEBiomeTagPath family, String dimension) {
        conv(out, family);
        convPath(out, family.getPath() + "/" + dimension);
    }

    private static void conv(Set<TagKey<Biome>> out, BTEBiomeTagPath path) {
        convPath(out, path.getPath());
    }

    private static void convPath(Set<TagKey<Biome>> out, String path) {
        out.add(TagKey.create(Registries.BIOME,
                Identifier.fromNamespaceAndPath(CONVENTION_NAMESPACE, path)));
    }
}
