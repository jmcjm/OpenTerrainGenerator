# Creating a Preset

The simplest way to start is a copy of a preset that works. The [in-game editor](../editor/index.md) makes one for you, and you can also do it by hand.

## In the Game

1. On the title screen, click **OTG Editor** → **Create New Preset**
2. Enter a name, and choose the installed preset to copy; at first it is DefaultPreset
3. **More Options** has the folder name, registry name, author and description. Without them the names come from the first one.
4. Click **Create and Edit**. The [editor](../editor/index.md) opens with the new preset.

## By Hand

1. Copy a preset folder in `config/OpenTerrainGenerator/DimensionPresets/` and rename the copy
2. In its `DimensionPresetConfig.ini`, give it its own `DisplayName` and `RegistryName`. In a copy of DefaultPreset, replace the line `ShortPresetName` with `RegistryName`: it is the old name of the same setting and wins when both are there. Of two presets with the same `RegistryName` only one is loaded
3. Change the [world settings](../config/dimension-preset-config.md) and the [biomes](../config/biome-config.md) in `Biomes/`
4. Restart Minecraft and create a new world

To give the preset to others, [pack it into a jar](sharing-a-preset.md).
