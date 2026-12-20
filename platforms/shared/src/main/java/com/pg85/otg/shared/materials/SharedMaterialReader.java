package com.pg85.otg.shared.materials;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.pg85.otg.config.io.ConfigReadLocation;
import com.pg85.otg.exceptions.AmbiguousMaterialException;
import com.pg85.otg.exceptions.InvalidConfigException;
import com.pg85.otg.exceptions.UnknownMaterialException;
import com.pg85.otg.exceptions.UnresolvedMaterialException;
import com.pg85.otg.interfaces.IMaterialReader;
import com.pg85.otg.util.LRUCache;
import com.pg85.otg.util.OTGLog;
import com.pg85.otg.util.logging.LogCategory;
import com.pg85.otg.util.materials.LocalMaterialData;
import com.pg85.otg.util.materials.LocalMaterialTag;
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

public class SharedMaterialReader implements IMaterialReader {
    private final LRUCache<String, LocalMaterialData> cachedMaterials = new LRUCache<>(4096);
    private final LRUCache<String, LocalMaterialTag> cachedTags = new LRUCache<>(4096);
    // One exception per id, thrown again for every line that uses it.
    private final Map<String, UnresolvedMaterialException> unresolvedIds = new ConcurrentHashMap<>();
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
            OTGLog.error(LogCategory.CONFIGS,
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

        if (input.matches("minecraft:[A-Za-z_]+:[0-9]+"))
            input = input.split(":")[1] + ":" + input.split(":")[2];

        // Try parsing as an internal Minecraft name
        // This is so that things like "minecraft:stone" aren't parsed
        // as the block "minecraft" with data "stone", but instead as the
        // block "minecraft:stone" with no block data.

        // Used in BO4's as placeholder/detector block.
        if(input.equalsIgnoreCase("blank"))
        {
            return SharedMaterialData.getBlank();
        }

        BlockState blockState;
        String blockNameCorrected = input.trim().toLowerCase();
        // Try parsing as legacy block name / id
        if(!blockNameCorrected.contains(":"))
        {
            blockState = SharedLegacyMaterials.fromLegacyBlockName(blockNameCorrected);
            if(blockState != null)
            {
                return SharedMaterialData.ofBlockState(blockState, input);
            }
            try
            {
                // Deal with pesky accidental floats that parseInt won't recognize
                if (blockNameCorrected.endsWith(".0"))
                {
                    blockNameCorrected = blockNameCorrected.substring(0, blockNameCorrected.length()-2);
                }
                int blockId = Integer.parseInt(blockNameCorrected);
                String fromLegacyIdName = SharedLegacyMaterials.legacyBlockName(blockId);
                if(fromLegacyIdName != null)
                {
                    blockNameCorrected = fromLegacyIdName;
                    blockState = SharedLegacyMaterials.fromLegacyBlockName(blockNameCorrected);
                    if(blockState == null)
                    {
                        // Some 1.12 names (double slabs, repeaters) exist only in the data table; a bare id is data 0.
                        blockState = SharedLegacyMaterials.fromLegacyBlockNameOrIdWithData(blockNameCorrected, 0);
                    }
                    if(blockState != null)
                    {
                        return SharedMaterialData.ofBlockState(blockState, input);
                    }
                }
            } catch(NumberFormatException ignored) { /* Not a numeric ID, trying next parse method */ }
        }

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

        // Try legacy block with data (fe SAND:1 or 12:1)
        if(blockNameCorrected.contains(":"))
        {
            // Try parsing data argument as int.
            String blockNameOrId = blockNameCorrected.substring(0, blockNameCorrected.indexOf(":"));
            try
            {
                int blockId = Integer.parseInt(blockNameOrId);
                blockNameOrId = SharedLegacyMaterials.legacyBlockName(blockId);
            } catch(NumberFormatException ignored) { /* Not a numeric ID, trying next parse method */ }

            try
            {
                int data = Integer.parseInt(blockNameCorrected.substring(blockNameCorrected.indexOf(":") + 1));
                blockState = SharedLegacyMaterials.fromLegacyBlockNameOrIdWithData(blockNameOrId, data);
                if(blockState != null)
                {
                    return SharedMaterialData.ofBlockState(blockState, input);
                }
                // Failed to parse data, remove. fe STONE:0 or STONE:1 -> STONE; 4:0 -> the name id 4 resolved to.
                blockNameCorrected = blockNameOrId != null ? blockNameOrId : blockNameCorrected.substring(0, blockNameCorrected.indexOf(":"));
            } catch(NumberFormatException ignored) { /* Not a numeric ID, trying next parse method */ }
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

        // Try legacy name again, without data.
        blockState = SharedLegacyMaterials.fromLegacyBlockName(blockNameCorrected.replace("minecraft:", ""));
        if(blockState != null)
        {
            return SharedMaterialData.ofBlockState(blockState, input);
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
