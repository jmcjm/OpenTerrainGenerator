package io.github.jmcjm.bte.shared.materials;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.jmcjm.bte.config.io.ConfigReadLocation;
import io.github.jmcjm.bte.exceptions.AmbiguousMaterialException;
import io.github.jmcjm.bte.exceptions.InvalidConfigException;
import io.github.jmcjm.bte.exceptions.UnknownMaterialException;
import io.github.jmcjm.bte.exceptions.UnresolvedMaterialException;
import io.github.jmcjm.bte.interfaces.IMaterialReader;
import io.github.jmcjm.bte.util.LRUCache;
import io.github.jmcjm.bte.util.BTELog;
import io.github.jmcjm.bte.util.logging.LogCategory;
import io.github.jmcjm.bte.util.materials.LocalMaterialData;
import io.github.jmcjm.bte.util.materials.LocalMaterialTag;
import net.minecraft.IdentifierException;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SharedMaterialReader implements IMaterialReader {
    private final LRUCache<String, LocalMaterialData> cachedMaterials = new LRUCache<>(4096);
    private final LRUCache<String, LocalMaterialTag> cachedTags = new LRUCache<>(4096);
    // One exception per id, thrown again for every line that uses it.
    private final Map<String, UnresolvedMaterialException> unresolvedIds = new ConcurrentHashMap<>();
    private static final Pattern MODERN_NAME_AND_DATA = Pattern.compile("(?:minecraft:)?([a-z_]+):([0-9]{1,9})");
    private static final HolderLookup.Provider vanillaRegistries = VanillaRegistries.createWorldLookup();

    // Ids that no longer exist and whose old meaning differs from what the 1.12 name fallback would read.
    // minecraft:grass was short grass in 1.13-1.20.2, while the 1.12 name GRASS is the grass block.
    private static final Map<String, String> AMBIGUOUS_IDS = Map.of(
        "minecraft:grass", "minecraft:short_grass for the plant or minecraft:grass_block for the block."
    );

    @Override
    public LocalMaterialData readMaterial(String material) throws InvalidConfigException
    {
        return readMaterial(material, true);
    }

    @Override
    public LocalMaterialData readDerivedMaterial(String material)
    {
        try
        {
            return readMaterial(material, false);
        }
        catch(InvalidConfigException e)
        {
            return null;
        }
    }

    private LocalMaterialData readMaterial(String material, boolean report) throws InvalidConfigException
    {
        if(material == null)
        {
            return null;
        }

        UnresolvedMaterialException unresolved = this.unresolvedIds.get(material);
        if(unresolved != null)
        {
            throw reported(unresolved, report);
        }
        String ambiguousId = material.trim().toLowerCase(Locale.ROOT);
        int bracket = ambiguousId.indexOf('[');
        String ambiguousHint = AMBIGUOUS_IDS.get(bracket > 0 ? ambiguousId.substring(0, bracket) : ambiguousId);
        if(ambiguousHint != null)
        {
            unresolved = new AmbiguousMaterialException(material.trim(), ambiguousHint);
            this.unresolvedIds.put(material, unresolved);
            throw reported(unresolved, report);
        }

        LocalMaterialData localMaterial = this.cachedMaterials.get(material);
        if(localMaterial != null)
        {
            return localMaterial;
        }
        else if(this.cachedMaterials.containsKey(material))
        {
            throw new InvalidConfigException("Cannot read block: " + material);
        }

        try
        {
            localMaterial = materialFromString(material);
        }
        catch(UnknownMaterialException ex)
        {
            this.unresolvedIds.put(material, ex);
            throw reported(ex, report);
        }
        catch(InvalidConfigException ex)
        {
            // Happens when a non existing block name is used.
            BTELog.error(LogCategory.CONFIGS,
                "Invalid material {}. Exception: {}. Replacing with blank.", material, ex.getMessage());
        }

        this.cachedMaterials.put(material, localMaterial);

        return localMaterial;
    }

    private static UnresolvedMaterialException reported(UnresolvedMaterialException ex, boolean report)
    {
        if(report)
        {
            ConfigReadLocation.reportUnresolvedMaterial(ex);
        }
        return ex;
    }

    @Override
    public LocalMaterialTag readTag(String tag) throws InvalidConfigException {
        if(tag == null)
        {
            return null;
        }

        LocalMaterialTag localTag = this.cachedTags.get(tag);
        if(localTag != null)
        {
            return localTag;
        }

        localTag = SharedMaterialTag.ofString(tag);
        this.cachedTags.put(tag, localTag);
        return localTag;
    }

    private LocalMaterialData materialFromString(String input) throws InvalidConfigException
    {
        if(input == null || input.trim().isEmpty())
        {
            return null;
        }

        input = input.trim();

        // Used in BO4's as placeholder/detector block.
        if(input.equalsIgnoreCase("blank"))
        {
            return SharedMaterialData.getBlank();
        }

        if(Minecraft112Blocks.isLegacyForm(input))
        {
            return SharedMaterialData.ofBlockState(Minecraft112Blocks.read(input), input);
        }

        String blockNameCorrected = input.toLowerCase(Locale.ROOT);

        // Try blockname[blockdata] / minecraft:blockname[blockdata] syntax
        HolderLookup<Block> blockLookup;
        try {
            blockLookup = vanillaRegistries.lookupOrThrow(Registries.BLOCK);
        } catch (IllegalArgumentException ex) {
            throw new InvalidConfigException("Could not find block registry?");
        }

        // Use mc /setblock command logic to parse block string for us <3
        BlockState state = null;
        try {
            String newInput = blockNameCorrected.contains(":") ? blockNameCorrected : "minecraft:" + blockNameCorrected;
            state = BlockStateParser.parseForBlock(blockLookup, new StringReader(newInput), true).blockState();
        } catch (CommandSyntaxException ignored) { /* Block state parse failed, trying legacy format */ }

        if(state != null)
        {
            // For leaves, add DISTANCE 1 to make them not decay.
            // TODO: Maybe only do this for leaves that don't already have distance set to a different value? -auth
            if(state.getBlock() instanceof LeavesBlock)
            {
                return SharedMaterialData.ofBlockState(state.setValue(LeavesBlock.DISTANCE, 1), input);
            }
            return SharedMaterialData.ofBlockState(state, input);
        }

        // Today's name with 1.12 data (fe oak_log:4)
        Matcher withData = MODERN_NAME_AND_DATA.matcher(blockNameCorrected);
        if(withData.matches())
        {
            BlockState blockState = SharedLegacyMaterials.fromModernNameWithData(withData.group(1), Integer.parseInt(withData.group(2)));
            if(blockState != null)
            {
                return SharedMaterialData.ofBlockState(blockState, input);
            }
            // No data known for it, remove. fe oak_fence:0 -> oak_fence
            blockNameCorrected = withData.group(1);
        }

        // Try without data
        Block block;
        try
        {
            // This returns AIR if block is not found ><.
            // TODO: Is this still the case? -auth
            Optional<Holder.Reference<Block>> result = blockLookup.get(ResourceKey.create(Registries.BLOCK, Identifier.parse(blockNameCorrected)));
            block = result.map(Holder.Reference::value).orElse(null);

            if(block != null && (block != Blocks.AIR || blockNameCorrected.toLowerCase().endsWith("air")))
            {
                // For leaves, add DISTANCE 1 to make them not decay.
                if(block instanceof LeavesBlock)
                {
                    return SharedMaterialData.ofBlockState(block.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1), input);
                }
                return SharedMaterialData.ofBlock(block, input);
            }
        } catch(IdentifierException ignored) { /* Invalid resource location, trying legacy fallback */ }

        // A lower case name that no longer exists: a 1.12 name or an alias.
        BlockState legacyState = Minecraft112Blocks.read(blockNameCorrected);
        if(legacyState == null)
        {
            legacyState = SharedLegacyMaterials.fromAlias(blockNameCorrected.replace("minecraft:", ""));
        }
        if(legacyState != null)
        {
            return SharedMaterialData.ofBlockState(legacyState, input);
        }

        int bracket = blockNameCorrected.indexOf('[');
        if(bracket > 0)
        {
            try
            {
                if(blockLookup.get(ResourceKey.create(Registries.BLOCK, Identifier.parse(blockNameCorrected.substring(0, bracket)))).isPresent())
                {
                    throw UnknownMaterialException.invalidProperties(input.trim());
                }
            } catch(IdentifierException ignored) { /* Not a block name before the bracket */ }
        }
        throw new UnknownMaterialException(input.trim());
    }
}
