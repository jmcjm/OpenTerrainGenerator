# OpenTerrainGenerator

A world generator for Minecraft that you control with config files: biomes, terrain shape, caves, ores, plants, custom structures and whole dimensions. A world is described by a *preset*, a folder you can edit, share and drop into any instance.

This is an **unofficial** build for **Minecraft 26.4.1**. One jar works on both Fabric and NeoForge; a second one is a plugin for Paper servers.

**[Download](https://github.com/jmcjm/OpenTerrainGenerator/releases)** · [Changelog](docs/CHANGELOG.md) · [Discord](https://discord.com/invite/UXzdVTH)

## Installation

You need Java 25 and one of these:

- **NeoForge** 26.4.1. Nothing else is required.
- **Paper** 26.4.1 build 88 or newer, for servers. Players need no mod. See [OTG on Paper](docs/getting-started/paper.md) for the setup and what differs from the mod.
- **Fabric** Loader 0.20.1 or newer, with [Fabric API](https://modrinth.com/mod/fabric-api) and [Cardinal Components API](https://modrinth.com/mod/cardinal-components-api) 8.2.0 or newer.

Put `unofficial-otg-neoforge-fabric-<minecraft version>-<version>.jar` in `mods/` (on Paper, `unofficial-otg-paper-<minecraft version>-<version>.jar` in `plugins/`) and start the game. When you create a world, OTG presets are listed under **World Type**. On a server, set `level-type` in `server.properties`, for example `otg:otg_default`.

OTG comes with DefaultPreset, which stays close to vanilla. To add another preset, copy its folder to `config/OpenTerrainGenerator/DimensionPresets/` (`plugins/OpenTerrainGenerator/DimensionPresets/` on Paper). Presets made for older versions usually need some changes first: see [Updating an older preset](docs/getting-started/updating-older-presets.md).

OTG runs alongside C2ME, Lithium, Distant Horizons, Sodium and Iris. C2ME is worth having on a server where players explore in different directions.

## Making your own world

The **OTG Editor** button on the title screen opens the in-game editor for presets and biomes. Everything it changes is also plain text, so a text editor works just as well.

![The biome editor: a list of biomes, the settings of one, and its preview in 3D](docs/assets/editor/biomes.webp)

- [In-game editor](docs/editor/index.md)
- [World settings](docs/config/dimension-preset-config.md) and [biome settings](docs/config/biome-config.md)
- [Ores, plants and structures](docs/config/resource-queue.md)
- [Custom objects: BO2, BO3 and BO4](docs/custom-objects/overview.md)
- [Worlds with several dimensions](docs/config/world-presets.md) and [portals](docs/dimensions/index.md)

## Commands

| Command | What it does | Who |
|---|---|---|
| `/otg dimension create <preset>` | Adds a dimension made from a preset | operators |
| `/otg dimension delete <name>` | Removes a dimension and keeps its files; add `--purge --confirm` to delete them too | operators |
| `/otg dimension list` | Lists OTG dimensions | everyone |
| `/otg dimension info <name>` | Shows a dimension's preset and seed | everyone |
| `/otg tp <dimension>` | Takes you to a dimension | everyone |

The commands for spawning and exporting custom objects are in the [command reference](docs/commands/index.md).

## Building

```bash
./gradlew build
```

The jars end up in `build/distributions/`: `unofficial-otg-neoforge-fabric-<minecraft version>-<version>.jar` for Fabric and NeoForge, `unofficial-otg-paper-<minecraft version>-<version>.jar` for Paper. You need JDK 25.

Every push to `26.4` publishes a [development build](https://github.com/jmcjm/OpenTerrainGenerator/releases/tag/dev-26.4). For a release, set the version in `gradle.properties`, add notes in `.github/release-notes/` and push a `26.4-<version>` tag.

## Team OTG
* <a href="https://github.com/PG85">PG85</a>
* MCPitman
* <a href="https://github.com/authvin">Authvin</a>
* <a href="https://github.com/Coll1234567">Josh</a>
* <a href="https://github.com/SuperCoder7979">SuperCoder79</a>
* <a href="https://github.com/SXRWahrheit">Wahrheit</a>

Want to help? Come and say hello on [Discord](https://discord.com/invite/UXzdVTH).

## Original developers

OpenTerrainGenerator is a fork of Terrain Control, which is the successor to <a href="http://www.minecraftforum.net/topic/313991-phoenixterrainmod/">PhoenixTerrainMod</a>, which was based on <a href="http://www.minecraftforum.net/topic/71565-biomemod/">BiomeTerrainMod</a>. 

* Buycruss       - BiomeTerrainMod
* R-T-B          - PhoenixTerrainMod
* <a href="http://dev.bukkit.org/profiles/Khoorn/">Khoorn - TerrainControl</a> (known as <a href="https://github.com/Wickth">Wickth</a> on GitHub)
* <a href="https://github.com/oloflarsson">Oloflarsson/Cayorion - TerrainControl</a>
* <a href="https://github.com/Timethor">Timethor - TerrainControl</a>
* <a href="https://github.com/rutgerkok">Rutgerkok - TerrainControl</a>
* <a href="https://github.com/bloodmc">BloodMC - TerrainControl</a>
