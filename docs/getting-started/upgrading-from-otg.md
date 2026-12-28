# Upgrading from OTG

BetterTerrainEngine (BTE) is a fork of [OpenTerrainGenerator (OTG)](https://github.com/PG85/OpenTerrainGenerator) with its own name, mod id and folders. **Nothing is converted for you:** BTE does not look for the folders, ids and commands of OTG. This page says what to change by hand, in the order in which you do it.

Which OTG do you have?

| Your OTG | Go to |
|----------|-------|
| [jmcjm's unofficial builds](https://github.com/jmcjm/BetterTerrainEngine/releases) for Minecraft 26.4, up to 0.12. The jar is called `unofficial-otg-…` | [From the unofficial builds for 26.4](#unofficial) |
| The official OTG by Team OTG for Minecraft 1.12.2 or 1.16.5 | [From the official OTG](#official) |

In both cases, first stop the game or server and make a copy of the whole installation.

## From the unofficial builds for 26.4 { #unofficial }

!!! danger "An existing world cannot be opened as it is"
    A world made with OTG names OTG as its generator, and BTE does not answer to that name. This is also true if only the Nether or one more dimension comes from an OTG preset. Keep playing that world with OTG 0.12, or start a new one with BTE. There is no converter.

    BTE stops before Minecraft loads or changes the world. The log of the server names the dimensions of OTG, and in singleplayer a message leads back to the list of worlds.

### 1. The jar

Delete the OTG jar from `mods/` (`plugins/` on Paper) and put the BTE jar there:

| Old | New |
|-----|-----|
| `unofficial-otg-neoforge-fabric-….jar` | `betterterrainengine-neoforge-fabric-….jar` |
| `unofficial-otg-paper-….jar` | `betterterrainengine-paper-….jar` |

With both mod jars in `mods/`, Fabric and NeoForge refuse to start and say so. Paper has no such check and starts both plugins, so make sure that the old jar is gone from `plugins/`. On a server with the mod, players who have OTG installed need BTE instead.

Take the jars of presets out as well. They ask for OTG, and Fabric and NeoForge do not start without it. [Step 7](#jars-of-presets) makes new ones.

### 2. The config folder

Rename the folder before the first start with BTE. Otherwise BTE makes a new one with only its own presets.

| | Old | New |
|---|-----|-----|
| Fabric, NeoForge | `config/OpenTerrainGenerator/` | `config/BetterTerrainEngine/` |
| Paper | `plugins/OpenTerrainGenerator/` | `plugins/BetterTerrainEngine/` |

Your presets, WorldPresets and global objects move with it. BTE replaces `DefaultPreset`, `Default.yaml` and `Example 4.yaml` with its own newer ones, as every update does.

### 3. OTG.ini

Rename `OTG.ini` in that folder to `BTE.ini`. The settings in it are the same.

### 4. `otg:` in presets

The format of the preset files has not changed. Most presets, Biome Bundle for example, need no edit at all. Search the `.bc`, `.ini`, BO2, BO3 and BO4 files for `otg:` and write `bte:` instead. It can stand here:

| Setting | Old | New |
|---------|-----|-----|
| `DefaultDimensions` | `otg:my_preset` | `bte:my_preset` |
| A block tag, wherever a block can stand | `otg:my_tag` | `bte:my_tag` |

A block tag also has to exist: neither OTG 0.12 nor BTE has the tags `otg:stone`, `otg:dirt` and `otg:stained_clay`, which presets for Minecraft 1.16 use in ores and other resources. With `bte:` the errors about them in the log end, but such a tag stays empty until a datapack defines it. [Tags of Minecraft](updating-older-presets.md#block-tags-of-otg) can take their place.

!!! warning "Do not replace every OTG"
    These names stay as they are, and BTE does not read them in any other form: `DimensionType: OTG`, `IsOTGPlus`, `NonOTGWorldType` and `NonOTGGeneratorSettings`.

The `RegistryName` of DefaultPreset is now `bte_default`. Its biomes are called `bte_default:plains` instead of `otg_default:plains`, which matters if another preset or a datapack names them.

### 5. WorldPresets

The YAML files in `WorldPresets/` need an edit only where `NonOTGWorldType` names a world type of OTG: `otg:my_world` becomes `bte:my_world`. The name of the setting stays.

### 6. server.properties, datapacks and commands

- **`server.properties`:** `level-type=otg\:my_world` becomes `level-type=bte\:my_world`, and `otg\:otg_default` becomes `bte\:bte_default`. A wrong `level-type` is easy to miss: the server then makes a normal Minecraft world and only writes `Failed to parse level-type` into the log.
- **The world:** move the old world folder away, or set another `level-name`, so that the server makes a new world.
- **Datapacks with dimensions:** `data/otg/dimension/` becomes `data/bte/dimension/`. In the files, the generator and biome source `otg:otg` become `bte:bte`, and every other `otg:` becomes `bte:`. See [More dimensions](paper.md#more-dimensions) for an example.
- **Commands:** `/otg` is now `/bte`, also in functions and command blocks. Dimensions are called `bte:<name>`, for example in `/execute in bte:my_preset`.
- **Other plugins and mods** that name a dimension or a folder of OTG need the new one. In BlueMap, change `dimension: "otg:…"` in `maps/`, and the link in `packs/` if you made one to `generated-datapack`. In Distant Horizons Support, a world is now called `world_bte_…` instead of `world_otg_…`.

### 7. Jars of presets { #jars-of-presets }

A preset jar says which mod it is for, so a jar made for OTG does not work with BTE. Pack your presets again, with [BetterTerrainStudio](../editor/index.md#pack-presets-into-a-jar) or [WorldPacker](sharing-a-preset.md). The presets that an old jar has installed are still in the folder from step 2, and BTE uses them there. For a preset by somebody else, ask its author for a new jar.

### 8. Values of the editor

OTG Editor is now BetterTerrainStudio, the button **BTStudio** on the title screen. If a preset has a file `.otg-editor.json`, rename it to `.btstudio.json`. It holds the values of biome groups for the editor. Without it worlds stay the same, but the tab Groups no longer shows those values. File managers often hide names that begin with a dot.

### Start and check

Start the game or server. The log lists your presets as `Registering the following BTE presets: […]`, and the world types as `Registered world preset: bte:…` and `Registered WorldPreset '…' as bte:…`.

### The same seed is not quite the same world

With the same seed and preset, a new world has the same biomes, terrain and shapes of caves as in OTG 0.12. What differs is the water and lava in noise caves and the ore veins, because Minecraft draws them from the id of the preset, which now begins with `bte:`. The sea floor can therefore differ where a cave opens under water, and single structures, such as a village, can have another layout. New chunks do not continue an old world without seams, so do not copy region files.

---

## From the official OTG for 1.12.2 or 1.16.5 { #official }

You start a new world and take your presets with you. BTE reads the preset files of both versions, but most presets need a few edits.

### 1. Old worlds stay with the old OTG

!!! danger "Do not open an old world with BTE"
    No world of OTG 1.12.2 or 1.16.5 can go on in BTE, and there is no converter. Keep the old installation for the old world.

| World from | What happens on Fabric, NeoForge and Paper |
|------------|--------------------------------------------|
| 1.12.2 or 1.16.5 on Forge | BTE refuses it before Minecraft changes a file. A server stops and says why in the log, and in singleplayer a message leads back to the list of worlds |
| 1.12.2 or 1.16.5 on Spigot | **BTE may not notice it.** The world does not always say that OTG made it. Minecraft then converts it into a normal Minecraft world: explored chunks keep their blocks, but new chunks are ordinary Minecraft terrain |

Once converted, a world does not go back to the old version.

### 2. Install BTE next to the old game

Make a new instance or server folder for Minecraft 26.4.1 and [install BTE](installation.md) there. BTE runs on Fabric, NeoForge and [Paper](paper.md), not on Forge or Spigot. Start it once, so that it makes its folders, and stop it again.

Leave the old jars behind, those of presets too. A preset jar for 1.12.2 or 1.16.5 installs nothing in BTE. Your old OTG has already unpacked its presets into the folder of the next step. If you only have the jar, open it as a zip file: the presets are in `assets/worldpacker/` (1.12.2) or `Presets/` (1.16.5).

### 3. Copy the presets

**Copy, do not move:** BTE saves preset files again when it loads them, and settings it does not know are gone afterwards. Only a preset with `SettingsMode: WriteDisable` stays as it is.

| | 1.12.2 | 1.16.5 | BTE |
|---|--------|--------|-----|
| A preset, in the game or on a Forge server | `mods/OpenTerrainGenerator/worlds/<preset>/` | `config/OpenTerrainGenerator/Presets/<preset>/` | `config/BetterTerrainEngine/DimensionPresets/<preset>/` |
| A preset, on a Spigot server | `plugins/OpenTerrainGenerator/worlds/<world>/` | `plugins/OpenTerrainGenerator/Presets/<preset>/` | `plugins/BetterTerrainEngine/DimensionPresets/<preset>/` |
| Objects for all presets | `GlobalObjects/` | `GlobalObjects/` | `GlobalObjects/` |
| Biomes for all presets | `GlobalBiomes/` | – | Not read. Copy the files into `WorldBiomes/` of each preset that uses them |
| Settings of the mod | `OTG.ini` | `OTG.ini` | `BTE.ini`. BTE makes a new one, do not copy the old |
| Dimensions, modpacks | `config/OpenTerrainGenerator/*.yaml` | `DimensionConfigs/*.yaml` | `WorldPresets/*.yaml`, see [step 5](#official-dimensions) |

Inside a preset, all names can stay: BTE reads `WorldConfig.ini`, `WorldBiomes/`, `WorldObjects/` and `Fallbacks.ini`. For a block of a mod that is not installed, BTE uses the replacement in [`Fallbacks.ini`](../config/fallbacks.md). Without one the block is left out, and the log names it.

### 4. Edit the presets { #official-presets }

Do this before you create a world.

1. **Height of the world.** Add these lines to the `WorldConfig.ini`:

    ```properties
    MinY: 0
    Height: 256
    LogicalHeight: 256
    ```

    Without them the world goes from Y -64 to 319, and the terrain of many old presets changes. The ground of Flatlands, for example, is then at Y -49 instead of 15. [More about it](updating-older-presets.md#height-of-the-world)

2. **Blocks and mobs.** Presets for 1.16.5 nearly always need this: `otg:dirt`, `otg:stone` and `minecraft:grass` no longer exist, and without them trees and plants are missing. In presets for both versions, `InheritMobsBiomeName` can name a biome that Minecraft has renamed. [Updating an Older Preset](updating-older-presets.md) has the replacements.
3. **Settings with a new name:**

    | 1.12.2 | BTE |
    |--------|-----|
    | `VillageDistance` | `VillageSpacing` |
    | `VillageSize` in `WorldConfig.ini` | [`VillageSize`](../config/biome-config.md#villagesize) in each biome, with other numbers |
    | `MaximumDistanceBetweenRareBuildings` | `DesertPyramidSpacing`, `JungleTempleSpacing`, `IglooSpacing`, `SwampHutSpacing` |
    | `OceanMonumentGridSize` | `OceanMonumentSpacing` |
    | `WoodLandMansionsEnabled` in `WorldConfig.ini` | `WoodlandsMansionsEnabled` |
    | `ReplaceToBiomeName: Forest` | [`VanillaBiome: minecraft:forest`](../config/biome-config.md#vanillabiome) |
    | `MovementFactor` | [`CoordinateScale`](../config/dimension-preset-config.md#coordinatescale) |

    BTE reads the other names that have changed, such as `ShortPresetName`, `DimensionPortalMaterials` and `BiomeDictId`, and writes the new ones when it saves the file.

4. **Biome borders, only 1.16.5.** Add `ImprovedBiomeBorders: true` to get beaches and other border biomes as wide as in 1.16.5.

### 5. Dimensions and modpacks { #official-dimensions }

A world with several presets is described by a [WorldPreset](../config/world-presets.md), a YAML file in `WorldPresets/`.

**From 1.16.5:** copy the file from `DimensionConfigs/` and add a line `DisplayName: "My World"`. Without it BTE skips the file. The other lines can stay, with two exceptions: `NonOTGWorldType: "largebiomes"` is now `"large_biomes"`, and `NonOTGGeneratorSettings` has no effect. A file called `Modpack.yaml` no longer locks the screen for new worlds; it is one world type among the others.

**From 1.12.2:** write a new file. The old one, or `OpenTerrainGenerator/Config.yaml` in the folder of the old world, tells you what to put in:

| 1.12.2 | BTE |
|--------|-----|
| `PresetName` | `PresetFolderName` |
| `DimensionPortalMaterials` | `PortalBlocks` |
| `PortalColor` | `PortalColor` |
| `PortalMobType` | `PortalMob` |
| `Seed` | `Seed`, not for the overworld |
| `Dimensions:` in `WorldConfig.ini` | `Dimensions` in the YAML file |

```yaml
Version: 1
DisplayName: "My World"
Overworld:
  PresetFolderName: "Biome Bundle"
Dimensions:
- PresetFolderName: "Wildlands"
  PortalBlocks: "minecraft:redstone_block"
  PortalColor: "beige"
```

Portals work as before: build the frame, click it with flint and steel. A dimension is now called `bte:wildlands`, after the folder of its preset, and no longer has a number.

### 6. Create the world

| | 1.12.2 | 1.16.5 | BTE |
|---|--------|--------|-----|
| In the game | World type `OTG`, then a preset | World type `OTG`, then **Customize** | **World Type** lists every preset and WorldPreset by name |
| Forge server | `level-type=OTG`, and `level-name` is the preset | `level-type=otg`, and `generator-settings` is the preset or DimensionConfig | `level-type=bte\:<id>` |
| Spigot server | `generator: OpenTerrainGenerator` in `bukkit.yml` | `generator: OpenTerrainGenerator:<preset>` in `bukkit.yml` | On Paper also `level-type=bte\:<id>`, nothing in `bukkit.yml` |

The id is the `DisplayName` of a WorldPreset, or the `ShortPresetName` of a preset, in lower case with `_` for spaces. A preset without `ShortPresetName`, as in 1.12.2, uses the name of its folder. The log lists all ids at the start: `Registered world preset: bte:…` and `Registered WorldPreset '…' as bte:…`. With a wrong id the server makes a normal Minecraft world and only writes `Failed to parse level-type` into the log.

Then look through the log for errors with `[Main]`. They name the file and the line of everything BTE has left out.

### Commands

| OTG | BTE |
|-----|-----|
| `/otg tp <biome>` | `/locate biome <id>`, then click the coordinates. F3 shows the ids, such as `wildlands:forest_coniferous_giant` |
| `/otg tp <dimension>` (1.12.2) | `/bte tp <dimension>` |
| `/otg biome` | F3 |
| `/otg spawn <object>` (1.12.2), `/otg spawn <preset> <object>` (1.16.5) | `/bte spawn <preset> <object>` |
| `/otg export`, `/otg structure`, `/otg exportbo4data` | The same with `/bte`. [Options of `export`](../commands/index.md#bte-export) |
| `/otg flushcache` (1.12.2), `/otg flush` (1.16.5) | `/bte flushcache` |
| `/otg time`, `/otg weather` (1.12.2) | `/time`, `/weather` |
| `/otg map`, `lookup`, `data`, `edit`, `region`, `update` and the other lists | None |

### What works a little differently { #official-differences }

BTE reads these settings of 1.12.2 from your presets. Next to the preset, a [WorldPreset](../config/world-presets.md#dimension-rules) can set them too.

| Setting | 1.12.2 | BTE |
|---------|--------|-----|
| `DimensionBelowHeight`, `DimensionAboveHeight` | `0` and `256` when nothing is set | The bottom and top of the dimension |
| `DimensionAbove` | You arrived at the bottom of the world, on a block of grass | You arrive on the ground, and on a block of grass only where there is none |
| `GravityFactor` above `0.08` | Even jumping hurt | A fall of one block is always safe |
| `ExplosionsCanBreakBlocks: false` | No explosion at all | Blocks stay, but the explosion still hurts players and mobs |
| `WelcomeMessage`, `DepartMessage` | At every login and logout too | `WelcomeMessage` at every login, `DepartMessage` only when you go to another dimension |
| Items for entering and leaving | Again at every login and logout | Not when you log out and in |
| Death, and respawn in another dimension | Only `ItemsToAddOnRespawn` | Also counts as leaving the one and entering the other |

### What no longer exists

BTE ignores these settings of 1.12.2, and there is nothing in their place:

- **Border and pregenerator:** `WorldBorderRadius` and `PreGenerationRadius`. Minecraft has `/worldborder`.
- **`BiomeMode: BeforeGroups`:** BTE has only `Normal` and `FromImage`. Such a preset needs [biome groups](../config/dimension-preset-config.md).
- **`CustomObject(UseWorld)` and `UseBiome`:** BTE skips them. Name the objects instead.
