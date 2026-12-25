# Creating a Preset

The simplest way to start is a copy of a preset that works. The [in-game editor](../editor/index.md) makes one for you, and you can also do it by hand.

## In the Game

1. On the title screen, click **OTG Editor** → **Manage DimensionPresets** → **New**
2. Choose a template: one of the installed presets, or the blank one made from DefaultPreset
3. Enter a display name, folder name and registry name that no other preset uses
4. Finish the wizard, then open the preset with **World Settings** or **Biome Editor**

## By Hand

1. Copy a preset folder in `config/OpenTerrainGenerator/DimensionPresets/` and rename the copy
2. In its `DimensionPresetConfig.ini`, give it its own `DisplayName` and `RegistryName`. In a copy of DefaultPreset, replace the line `ShortPresetName` with `RegistryName`: it is the old name of the same setting and wins when both are there. Of two presets with the same `RegistryName` only one is loaded
3. Change the [world settings](../config/dimension-preset-config.md) and the [biomes](../config/biome-config.md) in `Biomes/`
4. Restart Minecraft and create a new world

To give the preset to others, [pack it into a jar](sharing-a-preset.md).
