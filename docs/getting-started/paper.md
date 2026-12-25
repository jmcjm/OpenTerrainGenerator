# OTG on Paper

OTG has a plugin for **Paper 26.4.1** (build 88 or newer). It generates the same worlds as the mod, from the same presets, and players join with an unmodified client.

## Install

1. Put `unofficial-otg-paper-<minecraft version>-<version>.jar` in the server's `plugins/` folder. The other OTG jar is the mod for Fabric and NeoForge and does not work on Paper.
2. Choose a world in `server.properties` before the first start:

    ```properties
    level-type=otg\:otg_default
    ```

    The id is `otg:` plus the `DisplayName` of a WorldPreset, or else the `RegistryName` (formerly `ShortPresetName`) of a DimensionPreset, in lower case with `_` in place of spaces. The log lists the ids at every start: `Registered world preset: otg:...`.

    With an id that does not exist, Minecraft logs `Failed to parse level-type` and creates a normal Minecraft world. Check the log before you let players in.

    `server.properties` of Minecraft 26.4 has the whitelist on by default (`white-list=true`).
3. Start the server.

OTG keeps its files in `plugins/OpenTerrainGenerator/`, with the same layout as `config/OpenTerrainGenerator/` in the mod. To add a preset, put its jar into `plugins/`, or copy its folder to `plugins/OpenTerrainGenerator/DimensionPresets/`, and restart.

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

[Portals](#portals) reach a dimension from a datapack only under these conditions:

- **Its id is `otg:<preset folder name>`, in lower case with `_` in place of spaces and special characters.** For the preset folder `My Preset` the file is `data/otg/dimension/my_preset.json`. A portal always leads to that id, so a dimension such as `mypack:mydimension` cannot be reached through one.
- **Its preset is listed in the YAML of the world's active WorldPreset, normally under `Dimensions`**, the one the world was created from. OTG reads the YAML at every start of the server. A world without an active WorldPreset does not need this.
- **Its preset is not the one of the overworld.** A portal to the overworld's own preset leads nowhere.

If the preset is not listed, a frame of its `PortalBlocks` cannot be lit, and a portal that is pasted together with its frame is an ordinary Nether portal: it leads to the Nether.

## Portals

The [portals of the mod](../dimensions/index.md#portals) work, for players with an unmodified client: build a frame from the `PortalBlocks` of a dimension, click it with the `PortalIgnitionSource`, walk in. The way back leads through the same two portals.

What differs from the mod:

- **All portals have the purple fill of a Nether portal.** `PortalColor` is not visible. The plugin remembers where each portal leads in `otg_paper_portals.json` in the world folder. Back up that file together with the world.
- **The dimension has to exist.** The mod creates a missing dimension when someone walks into the portal. Here the player gets a message and the portal does not light.

**The `PortalMob`** of a dimension, a zombified piglin by default, spawns at its OTG portals as in the mod, and as at a Nether portal: the chance grows with the difficulty, and `/gamerule spawn_mobs false`, `/gamerule spawn_monsters false`, peaceful difficulty or `Natural: false` in the dimension's preset turn it off. Paper's own settings `portal-zombified-piglins` in `paper-world-defaults.yml` apply too.

**Obsidian frames.** If a dimension uses obsidian as its `PortalBlocks`, a player who clicks the frame with the ignition item gets an OTG portal, as in the mod. Fire from any other source, such as lava or a dispenser, makes a Nether portal. A frame of any other block is never a Nether portal, except one that is pasted with its fill and whose preset is [not listed](#more-dimensions). Nether portals and OTG portals do not link to each other.

**Breaking a portal.** A portal goes out when its frame or its fill is broken. The plugin also checks portals in loaded chunks every second and before every use, so a portal damaged by a world editor goes out too. A portal that is pasted from somewhere else has no record. It leads to the dimension whose `PortalBlocks` match its frame; if they match several dimensions, it leads nowhere and tells the player to light it again. A pasted portal with an obsidian frame is a Nether portal.

**For other plugins.** These events can be cancelled:

| Event | Details |
|---|---|
| `PlayerInteractEvent` | the click that lights a portal |
| `BlockIgniteEvent` | only when the ignition item is flint and steel or a fire charge |
| `PortalCreateEvent` | reason `FIRE` for a portal that is lit, `NETHER_PAIR` for the exit that OTG builds |
| `CreatureSpawnEvent` | reason `NETHER_PORTAL`, the `PortalMob` spawns at the portal. For another mob than the zombified piglin the event comes twice: first for the piglin, which OTG cancels, then for the mob |
| `EntityPortalEnterEvent` | an entity touches the portal |
| `PlayerPortalEvent` | cause `PLUGIN`, not `NETHER_PORTAL`; destination, search radius and `canCreatePortal` can be changed |
| `EntityPortalEvent` | the same for other entities, with portal type `CUSTOM` |
| `PlayerTeleportEvent`, `EntityTeleportEvent` | the teleport itself; if it is cancelled, no exit portal is placed |

## Saplings

The [`Sapling()`](../config/resource-queue.md#sapling) entries of a biome work. Other plugins see the tree that OTG grows, not the one of Minecraft:

- **`StructureGrowEvent`** has the blocks of OTG's tree or object. A plugin can cancel the event or remove blocks from it. OTG puts its blocks in at priority `LOWEST`. If OTG's tree finds no room, the list is empty and nothing grows.
- **`BlockFertilizeEvent`** follows for bone meal, with the same blocks. Bone meal is used up as in Minecraft.
- **Bamboo shoots** first cause the `BlockSpreadEvent` of Minecraft's bamboo. With bone meal, a `BlockFertilizeEvent` with OTG's blocks follows. When the shoot grows by itself, a `StructureGrowEvent` follows; its species is always `TREE`.

Where the tree of Minecraft has no room, Paper does not ask, and OTG's tree does not grow either.

## Differences from the mod

- **Portals look like Nether portals** and differ in a few more points, see [Portals](#portals).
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
- **Portals from the mod** become portals of the plugin. The mod's portal blocks turn into Nether portal blocks when their chunk loads, and OTG takes their destination from the mod's own list in `otg_world_data.json`, or from the frame if they are not listed there.
- **From Paper back to the mod:** Paper keeps the data of the world in the folder of the overworld, where Fabric and NeoForge do not look for it. The server then stops with `Overworld settings missing`. Copy `world_gen_settings.dat`, `game_rules.dat`, `weather.dat`, `world_clocks.dat`, `scheduled_events.dat` and `wandering_trader.dat`, as far as they exist, from `world/dimensions/minecraft/overworld/data/minecraft/` to `world/data/minecraft/`.
- **Portals on the way back to the mod** do not become OTG portals again. The mod sees ordinary Nether portal blocks, and they lead to the Nether. Break them and light them again.

## Large worlds

Paper decides how many threads generate chunks: `chunk-system.worker-threads` in `config/paper-global.yml`. The first start of a world takes longer, because Minecraft looks for the positions of all strongholds in every OTG dimension.
