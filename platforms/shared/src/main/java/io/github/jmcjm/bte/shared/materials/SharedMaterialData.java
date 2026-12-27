package io.github.jmcjm.bte.shared.materials;

import io.github.jmcjm.bte.util.BTEDirection;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.materials.LocalMaterialTag;
import io.github.jmcjm.bte.util.materials.MaterialProperties;
import io.github.jmcjm.bte.util.materials.MaterialProperty;
import lombok.Getter;
import lombok.NonNull;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.Collection;
import java.util.concurrent.ConcurrentHashMap;

public class SharedMaterialData extends LocalMaterialData implements IBlockStateMaterial {
    @Getter
    static final LocalMaterialData blank = new SharedMaterialData(null, null);
    @Getter
    private final BlockState state;
    @Getter
    private final String registryName;
    private final String name;
    /** Ores of other mods, by the convention Fabric and NeoForge share. */
    private static final TagKey<Block> CONVENTION_ORES = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("c", "ores"));
    private static final ConcurrentHashMap<BlockState, SharedMaterialData> stateToMaterialDataMap = new ConcurrentHashMap<>();

    public SharedMaterialData(BlockState state, String raw) {
        super(raw);
        this.state = state;
        if (state == null && raw == null) {
            this.isBlank = true;
        }
        this.registryName = state == null ? null : BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        this.name = getName();
    }

    public static LocalMaterialData ofBlockState(@NonNull BlockState blockState) {
        // Look the state up before building its string form: toString() is expensive and
        // this is called for every block BTE reads during terrain and decoration.
        SharedMaterialData cached = stateToMaterialDataMap.get(blockState);
        if (cached != null) {
            return cached;
        }
        return ofBlockState(blockState, blockState.toString());
    }

    public static LocalMaterialData ofBlockState(BlockState blockState, String input) {
        SharedMaterialData cached = stateToMaterialDataMap.get(blockState);
        if (cached != null) {
            return cached;
        }
        SharedMaterialData materialData = new SharedMaterialData(blockState, input);
        SharedMaterialData previous = stateToMaterialDataMap.putIfAbsent(blockState, materialData);
        return previous == null ? materialData : previous;
    }

    public static LocalMaterialData ofBlock(Block block, String input) {
        return ofBlockState(block.defaultBlockState(), input);
    }

    @Override
    public <T extends Comparable<T>> LocalMaterialData withProperty(MaterialProperty<T> materialProperty, T value) {
        Property<T> property;

        // TODO: This is really bad. We need a way to append properties onto the MaterialProperty
        if (materialProperty == MaterialProperties.AGE_0_25)
        {
            property = (Property<T>) BlockStateProperties.AGE_25;
        }
        else if (materialProperty == MaterialProperties.AGE_0_3)
        {
            property = (Property<T>) BlockStateProperties.AGE_3;
        }
        else if (materialProperty == MaterialProperties.PICKLES_1_4)
        {
            property = (Property<T>) BlockStateProperties.PICKLES;
        }
        else if (materialProperty == MaterialProperties.SNOW_LAYERS)
        {
            property = (Property<T>) BlockStateProperties.LAYERS;
        }
        else if (materialProperty == MaterialProperties.SNOWY)
        {
            property = (Property<T>) BlockStateProperties.SNOWY;
        }
        else if (materialProperty == MaterialProperties.HORIZONTAL_DIRECTION)
        {
            // Extremely ugly hack for directions
            EnumProperty<Direction> directionProperty = BlockStateProperties.HORIZONTAL_FACING;
            Direction direction = Direction.values()[((BTEDirection)value).ordinal()];
            return SharedMaterialData.ofBlockState(this.state.setValue(directionProperty, direction));
        } else {
            throw new IllegalArgumentException("Unknown property: " + materialProperty);
        }

        return SharedMaterialData.ofBlockState(this.state.setValue(property, value));
    }

    public <T extends Comparable<T>> LocalMaterialData withProperty(String property, T value) {
        // Special case for BTEDirection because it's BTE specific, unlike Integer and Boolean
        if (value instanceof BTEDirection) {
            EnumProperty<Direction> directionProperty = BlockStateProperties.HORIZONTAL_FACING;
            Direction direction = Direction.values()[((BTEDirection)value).ordinal()];
            return SharedMaterialData.ofBlockState(this.state.setValue(directionProperty, direction));
        }
        for (Property<?> prop : this.state.getProperties()) {
            if (prop.getName().equals(property)) {
                Property<T> matchedProp = (Property<T>) prop;
                Collection<T> allowedValues = matchedProp.getPossibleValues();
                if (!allowedValues.contains(value)) {
                    throw new IllegalArgumentException("Value " + value + " is not allowed for property " + property + " for block "+this.name);
                }
                return SharedMaterialData.ofBlockState(this.state.setValue(matchedProp, value));
            }
        }
        throw new IllegalArgumentException("Unknown property: " + property + " for block "+this.name);
    }

    @Override
    public String getPropertyValue(String property) {
        if (this.state == null) {
            return null;
        }
        for (Property<?> prop : this.state.getProperties()) {
            if (prop.getName().equals(property)) {
                return valueName(prop);
            }
        }
        return null;
    }

    private <T extends Comparable<T>> String valueName(Property<T> property) {
        return property.getName(this.state.getValue(property));
    }

    @Override
    public String getName() {
        if (this.name != null) {
            return this.name;
        }
        if(this.isBlank) {
            return "BLANK";
        }
        else if(this.state == null) {
            return this.rawEntry != null ? this.rawEntry : "Unknown";
        } else {
            if(this.state != this.state.getBlock().defaultBlockState() && (
                    // We set distance 1 when parsing minecraft:xxx_leaves, so check for default blocksate + distance 1
                    !(this.state.getBlock() instanceof LeavesBlock) || this.state != this.state.getBlock().defaultBlockState().setValue(LeavesBlock.DISTANCE, 1)
                )
            ) {
                return this.state.toString()
                        .replace("Block{", "")
                        .replace("}", "");
            } else {
                return registryName;
            }
        }
    }

    @Override
    public boolean canSnowFallOn() {
        // SnowLayerBlock.canSurvive. The tag only adds blocks without a full top.
        if (this.state == null || this.state.is(BlockTags.CANNOT_SUPPORT_SNOW_LAYER)) {
            return false;
        }
        return this.state.is(BlockTags.SUPPORT_OVERRIDE_SNOW_LAYER)
            || Block.isFaceFull(this.state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO), Direction.UP)
            || this.state.is(Blocks.SNOW) && this.state.getValue(SnowLayerBlock.LAYERS) == SnowLayerBlock.MAX_HEIGHT;
    }

    @Override
    public LocalMaterialData[] getDoublePlantHalves() {
        // A young pitcher crop (age < 3) is a DoublePlantBlock without an upper half.
        if (this.state == null || !(this.state.getBlock() instanceof DoublePlantBlock)
                || this.state.getBlock() instanceof PitcherCropBlock && this.state.getValue(PitcherCropBlock.AGE) < 3) {
            return null;
        }
        return new LocalMaterialData[] {
            ofBlockState(this.state.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER)),
            ofBlockState(this.state.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER))
        };
    }

    @Override
    public boolean canFall() {
        return state.getBlock() instanceof FallingBlock;
    }

    @Override
    public boolean isMaterial(LocalMaterialData material) {
        if (material == null) {
            return false;
        }
        return this.isBlank && material.isBlank() ||
               this.state == ((SharedMaterialData) material).state;
    }

    @Override
    public boolean isBlockTag(LocalMaterialTag tag) {
        return this.state.is(((SharedMaterialTag) tag).getKey());
    }

    @Override
    protected boolean checkIsOre() {
        // Paper has no convention tags, and Minecraft's own tag leaves out ancient debris.
        return this.state != null
            && (this.state.is(BlockTags.ORES) || this.state.is(CONVENTION_ORES) || this.state.is(Blocks.ANCIENT_DEBRIS));
    }

    @Override
    protected boolean checkIsLog() {
        return this.state != null && this.state.is(BlockTags.LOGS);
    }

    @Override
    protected boolean checkIsLeaves() {
        return this.state != null && this.state.is(BlockTags.LEAVES);
    }

    @Override
    public boolean isReplaceableByTree() {
        if (this.state == null || isLeaves() || !this.state.getFluidState().isEmpty()) {
            return false;
        }
        // The game's tag leaves out some of what covers the ground in the same way.
        return this.state.is(BlockTags.REPLACEABLE_BY_TREES)
            || this.state.getBlock() instanceof FlowerBedBlock
            || this.state.is(Blocks.MOSS_CARPET) || this.state.is(Blocks.RED_SHRUB)
            || this.state.is(Blocks.SNOW) && this.state.getValue(SnowLayerBlock.LAYERS) < SnowLayerBlock.MAX_HEIGHT;
    }

    @Override
    public boolean isLiquid() {
        return this.state != null && this.state.liquid();
    }

    @Override
    public boolean isSolid() {
        // isSolid is deprecated, but is used plenty. When it disappears, compare to 1.20 and see how they change it
        return this.state != null && this.state.isSolid();
    }

    @Override
    public boolean isEmptyOrAir() {
        return this.state == null || this.state.isAir();
    }

    @Override
    public boolean isNonCaveAir() {
        return this.state != null && this.state.getBlock() == Blocks.AIR;
    }

    @Override
    public boolean isAir() {
        return this.state != null && this.state.isAir();
    }

    @Override
    public boolean isEmpty() {
        return this.state == null || this.isBlank;
    }

    @Override
    public LocalMaterialData rotate(int rotateTimes) {
        if(this.isBlank) {
            return this;
        }

        // Get the rotation if we haven't stored the rotation yet
        if (rotated == null) {
            this.rotated = SharedMaterialData.ofBlockState(state.rotate(Rotation.COUNTERCLOCKWISE_90));
        }

        if (rotateTimes > 1) {
            return rotated.rotate(rotateTimes-1);
        }

        return this.rotated;
    }

    @Override
    public boolean equals(Object other) {
        if (other instanceof SharedMaterialData otherData) {
            if (this.isBlank) {
                return otherData.isBlank;
            }
            if (otherData.isBlank) {
                return false;
            }
            return this.state.getBlock().equals(otherData.state.getBlock());
        }
        return false;
    }

    @Override
    public int hashCode() {
        return this.state == null ? -1 : this.state.hashCode();
    }

    @Override
    public LocalMaterialData legalOrPersistentLeaves(boolean leaveIllegalLeaves) {
        if (!this.isLeaves())
        {
            return this;
        }
        int i = state.getValue(LeavesBlock.DISTANCE);
        if (i > 6)
        {
            if (leaveIllegalLeaves)
                return SharedMaterialData.ofBlockState(
                        state.setValue(LeavesBlock.DISTANCE, 1)
                                .setValue(LeavesBlock.PERSISTENT, false));
            return SharedMaterialData.ofBlockState(
                    state.setValue(LeavesBlock.PERSISTENT, true));
        } else {
            return SharedMaterialData.ofBlockState(
                    state.setValue(LeavesBlock.PERSISTENT, false));
        }
    }
}
