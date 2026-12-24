# Installation

## Requirements

- **Minecraft** 26.4.1
- **Java** 25 or newer
- **Fabric Loader** 0.20.1+ or **NeoForge** for Minecraft 26.4.1

For a Paper server, see [OTG on Paper](paper.md).

## Install the Mod

One jar works on both Fabric and NeoForge: `unofficial-otg-neoforge-fabric-<minecraft version>-<version>.jar`.

=== "Fabric"

    1. Install [Fabric Loader](https://fabricmc.net/use/installer/) for Minecraft 26.4.1
    2. Download and place in your `mods/` folder:
        - [Fabric API](https://modrinth.com/mod/fabric-api) — core Fabric modding library
        - [Cardinal Components API](https://modrinth.com/mod/cardinal-components-api) 8.2.0 or newer — data attachment API, used by OTG for portal player data
        - The OTG jar

=== "NeoForge"

    1. Install [NeoForge](https://neoforged.net/) for Minecraft 26.4.1
    2. Download the OTG jar and place it in your `mods/` folder

## Install a DimensionPreset

OTG ships with a built-in **DefaultPreset** — no extra downloads required. To use a custom preset:

1. Locate your Minecraft instance folder (where `mods/` lives)
2. Navigate to `.minecraft/config/OpenTerrainGenerator/DimensionPresets/`
   (OTG creates this folder structure on first launch)
3. Place the preset folder inside it (e.g. `DimensionPresets/MyPreset/`)


## Verify Installation

1. Launch Minecraft with the mod installed
2. Click **Singleplayer** → **Create New World**
3. Under **World Type**, you should see OTG presets listed (e.g. "OTG Default")
4. If OTG presets appear in the list, the mod is installed correctly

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
| OTG presets don't appear | Check that the jar is the one for Fabric and NeoForge, not the Paper plugin, and that it is in `mods/` |
| Crash on startup | Verify you're running Java 25+ and Minecraft 26.4.1 |
| Fabric: missing dependencies | Make sure Fabric API and Cardinal Components API are installed alongside OTG |
| Custom preset not showing | Check that the folder structure is `.minecraft/config/OpenTerrainGenerator/DimensionPresets/<name>/DimensionPresetConfig.ini` |
