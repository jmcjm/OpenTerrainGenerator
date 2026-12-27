# Installation

## Requirements

- **Minecraft** 26.4.1
- **Java** 25 or newer
- **Fabric Loader** 0.20.1+ or **NeoForge** for Minecraft 26.4.1

For a Paper server, see [BTE on Paper](paper.md).

## Install the Mod

One jar works on both Fabric and NeoForge: `betterterrainengine-neoforge-fabric-<minecraft version>-<version>.jar`.

=== "Fabric"

    1. Install [Fabric Loader](https://fabricmc.net/use/installer/) for Minecraft 26.4.1
    2. Download and place in your `mods/` folder:
        - [Fabric API](https://modrinth.com/mod/fabric-api) — core Fabric modding library
        - [Cardinal Components API](https://modrinth.com/mod/cardinal-components-api) 8.2.0 or newer — data attachment API, used by BTE for portal player data
        - The BTE jar

=== "NeoForge"

    1. Install [NeoForge](https://neoforged.net/) for Minecraft 26.4.1
    2. Download the BTE jar and place it in your `mods/` folder

## Install a DimensionPreset

BTE ships with a built-in **DefaultPreset** — no extra downloads required.

**A preset that comes as a jar** goes into `mods/`, next to BTE. BTE unpacks it at the next start. The same jar works on Fabric, NeoForge and, in `plugins/`, on Paper. On a server only the server needs it; players who have it too see the names of its biomes in other mods.

**A preset that comes as a folder:**

1. Locate your Minecraft instance folder (where `mods/` lives)
2. Navigate to `.minecraft/config/BetterTerrainEngine/DimensionPresets/`
   (BTE creates this folder structure on first launch)
3. Place the preset folder inside it (e.g. `DimensionPresets/MyPreset/`)


## Verify Installation

1. Launch Minecraft with the mod installed
2. Click **Singleplayer** → **Create New World**
3. Under **World Type**, you should see BTE presets listed (e.g. "BTE Default")
4. If BTE presets appear in the list, the mod is installed correctly

## Distant Horizons

With [Distant Horizons](https://modrinth.com/mod/distanthorizons) 3.5.0 on Fabric or NeoForge, BTE draws the far terrain of its
dimensions itself, because Distant Horizons cannot read BTE's terrain noise. Near terrain is still made from real chunks. On a
server, players only need Distant Horizons to see it.

To leave all distant terrain to Distant Horizons, set this in `config/BetterTerrainEngine/BTE.ini` and restart:

```ini
DistantHorizonsTerrain: false
```

The default is `true`. The setting only affects distant terrain, never the chunks of the world.

### Drawing stored distant terrain again

Distant Horizons keeps the distant terrain it has seen and does not draw it again by itself. Areas that were seen before BTE drew
them therefore stay sea, also those seen after an error switched BTE's far terrain off (BTE logs a warning then), and after a change
to the preset they keep their old look. To have them drawn again, delete the data of Distant Horizons. The world itself is not touched, but distant terrain is empty until it has been drawn again.

1. Stop the server, or leave the singleplayer world.
2. In the world folder, delete `DistantHorizons.sqlite` and, if they exist, `DistantHorizons.sqlite-wal` and
   `DistantHorizons.sqlite-shm` from the `data` folder of the dimension, for the overworld
   `dimensions/minecraft/overworld/data/`.
3. For a server, every player also closes the game and deletes the folder of that server in
   `Distant_Horizons_server_data/` in their game folder. Special characters in its name are codes: `10%2E0%2E0%2E525565` is
   `10.0.0.5:25565`. A client does not ask for terrain it already has, so the server would not
   draw it again for them.

## Recommended Mods

=== "Fabric"

    | Mod | Description |
    |-----|-------------|
    | [C2ME](https://modrinth.com/mod/c2me-fabric) | Chunk generation multithreading. Highly recommended for multiplayer. |
    | [Lithium](https://modrinth.com/mod/lithium) | Server-side optimization. |
    | [ScalableLux](https://modrinth.com/mod/scalablelux) | Multithreaded lighting engine (Starlight successor). |
    | [Sodium](https://modrinth.com/mod/sodium) | Client-side rendering optimization. (client only) |
    | [Iris](https://modrinth.com/mod/iris) | Shader support compatible with Sodium. (client only) |

=== "NeoForge"

    | Mod | Description |
    |-----|-------------|
    | [C2ME](https://modrinth.com/mod/c2me-neoforge) | Chunk generation multithreading. Highly recommended for multiplayer. |
    | [Sodium](https://modrinth.com/mod/sodium) | Client-side rendering optimization. (client only) |
    | [Iris](https://modrinth.com/mod/iris) | Shader support compatible with Sodium. (client only) |
    | [ScalableLux](https://modrinth.com/mod/scalablelux) | Multithreaded lighting engine (Starlight successor). |

## Troubleshooting

| Problem | Solution |
|---------|----------|
| BTE presets don't appear | Check that the jar is the one for Fabric and NeoForge, not the Paper plugin, and that it is in `mods/` |
| Crash on startup | Verify you're running Java 25+ and Minecraft 26.4.1 |
| Fabric: missing dependencies | Make sure Fabric API and Cardinal Components API are installed alongside BTE |
| Custom preset not showing | Check that the folder structure is `.minecraft/config/BetterTerrainEngine/DimensionPresets/<name>/DimensionPresetConfig.ini` |
