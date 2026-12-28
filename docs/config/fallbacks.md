# Fallbacks.ini

Names a replacement for blocks that do not exist, such as blocks of a mod that is not installed. The file is optional. BTE only reads it: it never creates or changes it.

Located at `DimensionPresets/<PresetName>/Fallbacks.ini`, next to the `DimensionPresetConfig.ini` or `WorldConfig.ini`. Files from OTG 1.12.2 work too; only a replacement `minecraft:grass` [has to be changed](#how-to-write-a-replacement).

```
BlockFallback(SourceBlock,Replacement[,Replacement...])
```

```
# Diamond ore in place of rubies
BlockFallback(rubymod:ruby_ore,minecraft:diamond_ore)
# Moss of another mod if it is there, otherwise the one of Minecraft
BlockFallback(biomesoplenty:grass:1,othermod:moss,minecraft:moss_block)
```

## What it does

- BTE tries the replacements from left to right and uses the first block that exists.
- If the source block exists, nothing is replaced. Install the mod, and its own block comes back in new chunks.
- It counts everywhere in the preset: in the preset config, the biomes with their resources, and the BO2, BO3 and BO4 objects. That includes `.BO4Data` files and objects from `GlobalObjects/`, which follow the file of the preset that uses them.
- `.BO4Data` files made without the mod and before the rule was there lack the block. Delete them and run `/bte exportbo4data` again.
- The preset keeps its text. BTE saves `rubymod:ruby_ore`, not the replacement.
- The log says once per block what is used instead.
- If no replacement exists, the block [is left out](../getting-started/updating-older-presets.md#block-ids-bte-cannot-resolve), as without the file.

It does not count for the portal blocks in a WorldPreset, which belong to no single preset.

## How to write the source block

Upper and lower case and spaces do not matter.

| Rule for | Counts for |
|---|---|
| `rubymod:lamp` | the block in every state, but not with data such as `rubymod:lamp:3` |
| `rubymod:lamp:3` | exactly this, as in 1.12.2 |
| `rubymod:lamp[facing=east]` | every `rubymod:lamp` written with `facing=east`, whatever other states it has |

If several rules fit, BTE starts with the one that names the most states, then takes them in the order of the file. The replacement is exactly what the rule says: it does not take over the states of the source block.

When BTE saves a preset while the mod is installed, it may write a block with all its states, or with none if they are the default. So `rubymod:lamp[facing=north]` can become just `rubymod:lamp`, and then needs a rule without states. The error in the log shows the id as the preset has it now: use that one.

A block that exists, but not with the states written in the preset, can be replaced too.

`minecraft:grass` [has two meanings](../getting-started/updating-older-presets.md#presets-written-for-minecraft-113120), so BTE refuses it. As a source block it is allowed, because the rule says what you mean:

```
BlockFallback(minecraft:grass,minecraft:short_grass)
```

## How to write a replacement

Any block that a preset can name: names of today (`minecraft:oak_log[axis=x]`), and names of 1.12 with or without data (`STONE:1`). A replacement has to be a block that exists: tags (`#minecraft:dirt`) do not work, and other lines of the file are not applied to it.

`minecraft:grass` is refused as a replacement. Write `minecraft:grass_block`, which it meant in 1.12, or `minecraft:short_grass`.
