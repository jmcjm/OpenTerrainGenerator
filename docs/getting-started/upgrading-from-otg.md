# Upgrading from OTG

BetterTerrainEngine (BTE) is a fork of [OpenTerrainGenerator (OTG)](https://github.com/PG85/OpenTerrainGenerator) with its own name, mod id and folders. **Nothing is converted for you:** BTE does not look for the folders, ids and commands of OTG. This page is for players of [jmcjm's unofficial OTG builds](https://github.com/jmcjm/BetterTerrainEngine/releases) for Minecraft 26.4, up to 0.12, and says what to change by hand, in the order in which you do it.

!!! danger "An existing world cannot be opened as it is"
    A world made with OTG names OTG as its generator, and BTE does not answer to that name. This is also true if only the Nether or one more dimension comes from an OTG preset. Keep playing that world with OTG 0.12, or start a new one with BTE. There is no converter.

    - **Fabric and NeoForge** stop before they load or change the world. The log of the server names the dimensions of OTG, and in singleplayer a message leads back to the list of worlds.
    - **Paper** stops while it loads the world, with `Unable to read or access the world gen settings file` and `otg:otg` in the error. `--safeMode`, which that error suggests, does not help.

Stop the game or server and make a copy of the whole installation first.

## 1. The jar

Delete the OTG jar from `mods/` (`plugins/` on Paper) and put the BTE jar there:

| Old | New |
|-----|-----|
| `unofficial-otg-neoforge-fabric-….jar` | `betterterrainengine-neoforge-fabric-….jar` |
| `unofficial-otg-paper-….jar` | `betterterrainengine-paper-….jar` |

With both mod jars in `mods/`, Fabric and NeoForge refuse to start and say so. Paper has no such check and starts both plugins, so make sure that the old jar is gone from `plugins/`. On a server with the mod, players who have OTG installed need BTE instead.

Take the jars of presets out as well. They ask for OTG, and Fabric and NeoForge do not start without it. [Step 7](#jars-of-presets) makes new ones.

## 2. The config folder

Rename the folder before the first start with BTE. Otherwise BTE makes a new one with only its own presets.

| | Old | New |
|---|-----|-----|
| Fabric, NeoForge | `config/OpenTerrainGenerator/` | `config/BetterTerrainEngine/` |
| Paper | `plugins/OpenTerrainGenerator/` | `plugins/BetterTerrainEngine/` |

Your presets, WorldPresets and global objects move with it. BTE replaces `DefaultPreset`, `Default.yaml` and `Example 4.yaml` with its own newer ones, as every update does.

## 3. OTG.ini

Rename `OTG.ini` in that folder to `BTE.ini`. The settings in it are the same.

## 4. `otg:` in presets

The format of the preset files has not changed. Most presets, Biome Bundle for example, need no edit at all. Search the `.bc`, `.ini`, BO2, BO3 and BO4 files for `otg:` and write `bte:` instead. It can stand here:

| Setting | Old | New |
|---------|-----|-----|
| `DefaultDimensions` | `otg:my_preset` | `bte:my_preset` |
| A block tag, wherever a block can stand | `otg:my_tag` | `bte:my_tag` |

A block tag also has to exist: neither OTG 0.12 nor BTE has the tags `otg:stone`, `otg:dirt` and `otg:stained_clay`, which presets for Minecraft 1.16 use in ores and other resources. With `bte:` the errors about them in the log end, but such a tag stays empty until a datapack defines it.

!!! warning "Do not replace every OTG"
    These names stay as they are, and BTE does not read them in any other form: `DimensionType: OTG`, `IsOTGPlus`, `NonOTGWorldType` and `NonOTGGeneratorSettings`.

The `RegistryName` of DefaultPreset is now `bte_default`. Its biomes are called `bte_default:plains` instead of `otg_default:plains`, which matters if another preset or a datapack names them.

## 5. WorldPresets

The YAML files in `WorldPresets/` need an edit only where `NonOTGWorldType` names a world type of OTG: `otg:my_world` becomes `bte:my_world`. The name of the setting stays.

## 6. server.properties, datapacks and commands

- **`server.properties`:** `level-type=otg\:my_world` becomes `level-type=bte\:my_world`, and `otg\:otg_default` becomes `bte\:bte_default`. A wrong `level-type` is easy to miss: the server then makes a normal Minecraft world and only writes `Failed to parse level-type` into the log.
- **The world:** move the old world folder away, or set another `level-name`, so that the server makes a new world.
- **Datapacks with dimensions:** `data/otg/dimension/` becomes `data/bte/dimension/`. In the files, the generator and biome source `otg:otg` become `bte:bte`, and every other `otg:` becomes `bte:`. See [More dimensions](paper.md#more-dimensions) for an example.
- **Commands:** `/otg` is now `/bte`, also in functions and command blocks. Dimensions are called `bte:<name>`, for example in `/execute in bte:my_preset`.
- **Other plugins and mods** that name a dimension or a folder of OTG need the new one. In BlueMap, change `dimension: "otg:…"` in `maps/`, and the link in `packs/` if you made one to `generated-datapack`. In Distant Horizons Support, a world is now called `world_bte_…` instead of `world_otg_…`.

## 7. Jars of presets { #jars-of-presets }

A preset jar says which mod it is for, so a jar made for OTG does not work with BTE. Pack your presets again, with [BetterTerrainStudio](../editor/index.md#pack-presets-into-a-jar) or [WorldPacker](sharing-a-preset.md). The presets that an old jar has installed are still in the folder from step 2, and BTE uses them there. For a preset by somebody else, ask its author for a new jar.

## 8. Values of the editor

OTG Editor is now BetterTerrainStudio, the button **BTStudio** on the title screen. If a preset has a file `.otg-editor.json`, rename it to `.btstudio.json`. It holds the values of biome groups for the editor. Without it worlds stay the same, but the tab Groups no longer shows those values. File managers often hide names that begin with a dot.

## Start and check

Start the game or server. The log lists your presets as `Registering the following BTE presets: […]`, and the world types as `Registered world preset: bte:…` and `Registered WorldPreset '…' as bte:…`.

## The same seed is not quite the same world

With the same seed and preset, a new world has the same biomes, terrain and shapes of caves as in OTG 0.12. What differs is the water and lava in noise caves and the ore veins, because Minecraft draws them from the id of the preset, which now begins with `bte:`. The sea floor can therefore differ where a cave opens under water, and single structures, such as a village, can have another layout. New chunks do not continue an old world without seams, so do not copy region files.
