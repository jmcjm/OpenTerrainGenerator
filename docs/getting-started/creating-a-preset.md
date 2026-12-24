# Creating a Preset

The simplest way to start is a copy of a preset that works.

## In the Game

1. On the title screen, click **OTG Editor** → **Manage DimensionPresets** → **New**
2. Choose a template: one of the installed presets, or the blank one made from DefaultPreset
3. Enter a display name, folder name and registry name that no other preset uses
4. Finish the wizard, then open the preset in the [editor](../editor/index.md)

## By Hand

1. Copy a preset folder in `config/OpenTerrainGenerator/DimensionPresets/` and rename the copy
2. In its `DimensionPresetConfig.ini`, give it its own `DisplayName` and `RegistryName`. Two presets with the same `RegistryName` cannot be loaded together
3. Change the [world settings](../config/dimension-preset-config.md) and the [biomes](../config/biome-config.md) in `Biomes/`
4. Restart Minecraft and create a new world

## OTGEdit (reEdited)

A separate visual editor for OTG presets is being ported to .NET 10 and [Avalonia UI](https://avaloniaui.net/) — cross-platform (Windows, Linux, macOS) with a modern dark UI.

Features include:

- **World Settings** — edit DimensionPresetConfig.ini with live 3D terrain preview
- **Biome Editor** — configure biome settings visually
- **Schematic Converter** — convert and preview BO3/BO4 objects with 3D rendering
- **BO Store** — browse, import, and manage custom objects with 3D previews

![World Settings with terrain preview](../assets/images/reedited-world-settings.png)

![Schematic Converter with 3D object preview](../assets/images/reedited-schematic-converter.png)

![BO Store — browsing custom objects](../assets/images/reedited-bo-store.png)

![BO Store — tree objects](../assets/images/reedited-bo-store-trees.png)
