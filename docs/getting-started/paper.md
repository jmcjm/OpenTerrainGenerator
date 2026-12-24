# OTG on Paper

OTG has a plugin for **Paper 26.4.1** (build 88 or newer). It generates the same worlds as the mod, from the same presets, and players join with an unmodified client.

## Install

1. Put `otg-paper-<version>.jar` in the server's `plugins/` folder. The other OTG jar is the mod for Fabric and NeoForge and does not work on Paper.
2. Choose a world in `server.properties` before the first start:

    ```properties
    level-type=otg\:otg_default
    ```

    The id is `otg:` plus the `DisplayName` of a WorldPreset, or else the `RegistryName` (formerly `ShortPresetName`) of a DimensionPreset, in lower case with `_` in place of spaces. The log lists the ids at every start: `Registered world preset: otg:...`.

    With an id that does not exist, Minecraft logs `Failed to parse level-type` and creates a normal Minecraft world. Check the log before you let players in.

    `server.properties` of Minecraft 26.4 has the whitelist on by default (`white-list=true`).
3. Start the server.

OTG keeps its files in `plugins/OpenTerrainGenerator/`, with the same layout as `config/OpenTerrainGenerator/` in the mod. To add a preset, copy its folder to `plugins/OpenTerrainGenerator/DimensionPresets/` and restart.

The folder `generated-datapack` in there is written by OTG at every start, from the presets. Do not edit it.

## More dimensions

List them under `Dimensions` in a [WorldPreset YAML](../config/world-presets.md) before the world is created. Each one gets the id `otg:<preset folder name>`, in lower case, and appears in every new world made from that WorldPreset.

An existing world can get one from a datapack, with a file such as `data/mypack/dimension/mydimension.json`:

```json
{
  "type": "otg:otg_default",
  "generator": {
    "type": "otg:otg",
    "preset_name": "DefaultPreset",
    "seed": 0,
    "settings": "otg:otg_default"
  }
}
```

`preset_name` is the folder of the DimensionPreset; `otg_default` is its `RegistryName`. The files OTG writes to `generated-datapack/data/otg/worldgen/world_preset/` are good examples.

## Differences from the mod

- **No OTG portals.** Use `/otg tp <dimension>`, `/execute in`, or a teleport plugin.
- **No dimensions at runtime.** `/otg dimension create` and `/otg dimension delete` say so and do nothing.
- **No editor and no preview**, which are part of the client.
- **GameRules** from presets are set when the world is created. After that they are ordinary Paper game rules of that world: change them with `/gamerule`. A world from the mod keeps the rules it had there, with one exception for [worlds that return to Paper](#moving-a-world-between-the-mod-and-paper).
- **Biome colours** that change with height or noise need OTG on the client, and the plugin does not send them. Players see the plain colours of the biome.
- **Datapacks:** Paper does not tell plugins which datapacks a world uses until the presets are already registered. Biomes that are based on another biome therefore see every datapack that Minecraft enables by itself, in alphabetical order. A changed order and `/datapack disable` do not reach them, and packs that have to be enabled by hand are not seen. If you do not want a datapack to affect them, remove its file.
- **Paper's own settings:** feature seeds in `paper-world-defaults.yml` apply to the vanilla features of OTG biomes. `generate-flat-bedrock` does not change OTG's bedrock; use the preset's settings.

Block populators of other plugins run after OTG's decoration. `/otg export` needs WorldEdit.

## Moving a world between the mod and Paper

Make a backup first. In both directions, the presets and WorldPresets have to be the same in `config/OpenTerrainGenerator/` and `plugins/OpenTerrainGenerator/`.

- **From Fabric or NeoForge to Paper:** copy the world folder. Paper converts it at the first start. It does so only once: if the world has been on Paper before, Paper keeps its own older copy of the time, the weather, scheduled events and the GameRules that OTG does not manage, and ignores what the mod changed since. The GameRules that OTG manages are carried over every time.
- **From Paper back to the mod:** Paper keeps the data of the world in the folder of the overworld, where Fabric and NeoForge do not look for it. The server then stops with `Overworld settings missing`. Copy `world_gen_settings.dat`, `game_rules.dat`, `weather.dat`, `world_clocks.dat`, `scheduled_events.dat` and `wandering_trader.dat`, as far as they exist, from `world/dimensions/minecraft/overworld/data/minecraft/` to `world/data/minecraft/`.

## Large worlds

Paper decides how many threads generate chunks: `chunk-system.worker-threads` in `config/paper-global.yml`. The first start of a world takes longer, because Minecraft looks for the positions of all strongholds in every OTG dimension.
