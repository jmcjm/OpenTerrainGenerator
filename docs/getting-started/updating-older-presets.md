# Updating an Older Preset

OTG does not rewrite old presets to guess what they meant. When a preset uses something OTG cannot
resolve, OTG logs an error that names the file and the line, skips what depends on it, and leaves the
text as it was when it saves the file again. Edit the preset, then reload.

## Block ids OTG cannot resolve

Three kinds of block id are refused:

- **Unknown ids**: the id is not registered. Usually a block of a mod that is not installed right now,
  sometimes a typo or a block Mojang removed.
- **Invalid block states**: the block exists, but not with the properties written in brackets, for example
  `minecraft:oak_log[axis=q]`.
- **Ambiguous ids**: ids that mean different blocks in different Minecraft versions (see below).

The log shows one error per file and id, in the main log category, which is always on:

```
[Main] Unknown block id othermod:moss_block in ./config/OpenTerrainGenerator/DimensionPresets/My Preset/Biomes/Plains.bc
on line 212, the line or list entry is skipped and kept as written. Install the mod that adds it or correct the id.
```

What is skipped:

| Where the id stands | In game | When OTG saves the file |
|---|---|---|
| A resource or object line that places it (`Grass`, `Ore`, `Block`, `B`, ...) | the line places nothing | kept, under an `## INVALID ... ##` comment |
| One candidate of a `RandomBlock` | the whole `RandomBlock` places nothing, so the chances of the others do not shift | kept, under the comment |
| An entry of a block list (`SourceBlocks`, `BlockCheck`, a resource's source blocks) | only that entry is left out | kept in the list (at its end) |
| One instruction of `ReplacedBlocks` | only that instruction is left out | kept, in its place |
| A layer of `SurfaceAndGroundControl`, an entry of `PortalBlocks` (also in a WorldPreset) | only that layer or entry is left out | the setting is kept as written |
| A setting that holds one block (`SurfaceBlock`, `GroundBlock`, `WaterBlock`, ...) | the setting's default is used | the setting is kept as written |
| A BO4 setting (`ReplaceAbove`, `ReplaceWithSurfaceBlock`, `SmoothingSurfaceBlock`, ...) | treated as not set; a child BO4 takes its parent's `ReplaceAbove`/`ReplaceBelow` | kept (it is stored as text) |

Nothing is ever placed or saved as air because an id was unknown, and an id that really is air
(`AIR`, `minecraft:air`, `0`) stays air. When the missing mod is installed again, the preset works
again as it is, without edits. A line you delete or change is read as you left it: OTG does not bring
back the old text.

## Presets written for Minecraft 1.13–1.20

These presets use namespaced block ids (`minecraft:...`). Most still work unchanged. One does not:

| Id in the preset | Meant in 1.13–1.20.2 | Now |
|---|---|---|
| `minecraft:grass` | short grass (the plant) | no longer exists |

Mojang renamed the plant to `minecraft:short_grass` in 1.20.3. OTG's legacy 1.12 names read `GRASS`
as the grass block, so `minecraft:grass` could mean either, and OTG refuses it instead of picking one:

```
[Main] Ambiguous block id minecraft:grass in ./config/OpenTerrainGenerator/DimensionPresets/Biome Bundle/WorldBiomes/Webbed Forest.bc
on line 223, the line or list entry is skipped and kept as written. Use minecraft:short_grass for the plant or minecraft:grass_block for the block.
```

Replace each `minecraft:grass` with the id you mean:

- `minecraft:short_grass` for the plant. This is almost always the right one in a 1.13–1.20 preset:
  `Grass(minecraft:grass,...)`, `SurfacePatch(...,minecraft:grass,...)`, `Block(...,minecraft:grass)` in
  an object, and `minecraft:grass` in an object's `SourceBlocks` all meant the plant.
- `minecraft:grass_block` for the soil block, for example in a hand-written `BlockCheck` under an object.

Legacy 1.12 names without a namespace (`GRASS`, `LONG_GRASS:1`, numeric ids such as `2` or `31:1`) are
unambiguous and keep working: `GRASS` is the grass block and `LONG_GRASS:1` short grass, as in 1.12.

## Presets written for Minecraft 1.12 and older

OTG reads the block names of 1.12 and gives the block state OTG 1.12 placed, with the names of this version. It goes by
the form of the name, because presets do not say which Minecraft version they were written for:

| Written as | Example | Read as |
|---|---|---|
| number | `86`, `44:3`, `44.3` | 1.12 |
| name with data | `STONE_SLAB:3`, `minecraft:stone_slab:3` | 1.12 |
| 1.12 name in upper case | `PUMPKIN`, `STONE_SLAB2` | 1.12 (`PUMPKIN` is the carved pumpkin) |
| lower case, without data | `minecraft:pumpkin` | today's block, or the 1.12 block if the name no longer exists |

- **Stairs without data:** `BRICK_STAIRS` faces north, the number `108` faces east. Some files from before Minecraft 1.8
  use names and meant east; write `BRICK_STAIRS:0` there.
- **Data that 1.12 did not accept,** such as `59:9`, is reported and skipped.
- **Skulls, banners and beds** get their kind or colour from the NBT file of the object. Without one they are a skeleton
  skull, a black banner and a red bed. A banner or bed with a name of
  today, such as `minecraft:black_banner`, keeps the colour of the name.

## BiomeTags and BiomeCategory

Earlier OTG builds added the default of the old `BiomeCategory` setting, `plains`, to `BiomeTags` each
time they loaded a biome, and wrote it back. A preset that went through many loads has lists such as
`BiomeTags: FOREST, plains, plains, plains, ...`, and every biome counted as plains (the convention tag
`c:is_plains`).

OTG now reads `BiomeTags` as written, drops duplicates, and adds nothing. A `BiomeCategory` the file
writes still counts as a tag and is written back as its own setting. To clean such a preset, remove the
`plains` entries OTG added and keep the ones the biome's original tags had.
