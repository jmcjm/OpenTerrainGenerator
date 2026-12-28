# Sharing a Preset

Pack your presets into one jar. Players drop it into `mods/` on Fabric or NeoForge, or into `plugins/` on Paper, and BTE unpacks it at the next start. The jar works on all three and needs BTE. Jars that were made for OpenTerrainGenerator do not work: [pack them again](upgrading-from-otg.md#jars-of-presets). Presets for the official OTG 1.12.2 or 1.16.5 [need some edits](upgrading-from-otg.md#official) first.

A jar can contain one or more DimensionPresets, one or more [WorldPresets](../config/world-presets.md), or both. With a WorldPreset, players can choose a world with your dimensions, portals and GameRules in world creation.

## Prepare the presets

In the `DimensionPresetConfig.ini` (or `WorldConfig.ini`) of each DimensionPreset, set:

| Setting | Use |
|---------|-----|
| `RegistryName` | the first part of the biome ids. No other preset may have it. Do not change it later, or existing worlds lose their biomes |
| `DisplayName`, `Author`, `Description` | what players see in the mod list |
| `MajorVersion`, `MinorVersion` | the version of the preset, see [Updating](#updating) |

In the YAML of each WorldPreset, set `DisplayName`, `MajorVersion` and `MinorVersion`.

Do not rename the preset folder or the YAML file later: BTE would install it a second time. Choose names nobody else uses, and save the files as UTF-8.

## Pack them in the game

With the mod for Fabric or NeoForge, click **BTStudio** on the title screen, select the preset and click **Pack into Jar**. The [editor page](../editor/index.md#pack-presets-into-a-jar) describes the steps.

## Pack them with WorldPacker

WorldPacker makes the same jars without the game, for example in a script. Download it from the [releases](https://github.com/jmcjm/BetterTerrainEngine/releases). It is one file, `betterterrainengine-worldpacker-<version>-<system>`, and needs no installation. The commands below call it `worldpacker`.

**Windows:** drag your preset folders and files onto the program together. It asks for anything it cannot find out itself, and the jar appears next to them.

**Linux and macOS:** make the file executable with `chmod +x`, and run it in a terminal. If macOS refuses to open it, run `xattr -d com.apple.quarantine` on the file first.

| You want to pack | Command |
|------------------|---------|
| one DimensionPreset | `worldpacker "My Preset"` |
| a DimensionPreset and a WorldPreset for it | `worldpacker "My Preset" MyWorld.yaml` |
| only a WorldPreset | `worldpacker MyWorld.yaml` |
| several DimensionPresets | `worldpacker "My Preset" "My Nether" --name "My Presets" --version 1.0` |
| several of both | `worldpacker "My Preset" "My Nether" MyWorld.yaml Other.yaml --name "My Presets" --version 1.0` |

With one DimensionPreset, or only one WorldPreset, name and version of the jar come from it. Otherwise you have to say them with `--name` and `--version`.

These files can be added in the same way:

- **A picture (`.png`)** becomes the logo in the mod list. Use a square one.
- **A language file (`.json`)** has biome names for mods that show them, one file per language, for example `en_us.json`. The key is `biome.<RegistryName>.<biome>`, with the biome name in lower case and `_` in place of spaces, as `/locate biome` shows it:

    ```json
    {
      "biome.mypreset.desert_lakes": "Desert Lakes",
      "biome.mypreset.sky": "Sky"
    }
    ```

| Option | Use |
|--------|-----|
| `--name`, `--version` | name and version in the mod list |
| `--id` | the id of the jar, made from the `RegistryName` or the name by default. No other mod may have it, and it should stay the same in every version |
| `--author` | the author in the mod list, taken from the DimensionPresets by default |
| `--out` | the folder for the jar, by default the one of the first preset |

A DimensionPreset is also offered as a world type of its own. If players should only see the WorldPreset, set `SelectableInWorldCreation: false` in the DimensionPreset.

A WorldPreset may use a DimensionPreset that is not in the jar. WorldPacker reminds you of that. Tell players to install both **before** they create a world: without the preset of the overworld, a server creates a normal Minecraft world instead, and a dimension that is missing once is gone from the world for good. See [Missing DimensionPresets](../config/world-presets.md#missing-dimensionpresets).

Players can read everything in the jar. Hidden files, such as a `.git` folder, are left out.

## Updating

Raise the version of what you have changed, pack again, and players replace the old jar with the new one. BTE looks at each DimensionPreset and each WorldPreset on its own.

| Change | Raise | What BTE does at the next start |
|--------|-------|---------------------------------|
| new chunks still fit the old ones | `MinorVersion` | Replaces the installed files |
| new chunks look different, for example another biome layout | `MajorVersion`, and set `MinorVersion` to 0 | The same, with a warning in the log that new chunks in existing worlds can look different from the old ones |
| no version raised | – | Nothing. The installed files stay as they are |

BTE compares `MajorVersion` first, then `MinorVersion`: 1.0 is newer than 0.99. An older version never replaces a newer one. The version of the jar itself, `--version`, is only shown to players.

A new major version also reaches players with existing worlds, which then get visible borders between old and new chunks. Tell them before they update; to stay on the old version, they keep the old jar.

**Players who edit your presets** lose their changes with the next update: BTE replaces every file that is in the jar, also the GameRules in a WorldPreset. Files they added to a preset folder stay, and so do files that you have removed from it. To keep changes, make a [copy](creating-a-preset.md) with its own folder name and `RegistryName`, or [a copy of the WorldPreset](../config/world-presets.md#version-of-a-worldpreset).

**A WorldPreset without a version** belongs to the player. If there is one with the file name of yours, BTE keeps it and logs a warning.

Removing the jar does not remove the presets. Existing worlds need them, so BTE leaves them in its folder. As long as the jar is there, BTE installs a deleted preset again.

## Problems

BTE writes one line to the log for each of these, and the game starts anyway:

- **Two jars contain the same preset:** BTE uses the newer one. Presets that BTE itself ships always win.
- **A file in the jar is damaged:** BTE leaves the installed preset as it is and tries again at the next start. A jar that is damaged as a whole, such as a download that stopped halfway, never gets to BTE: Fabric and NeoForge refuse to start with it, Paper starts without it.
- **The jar contains a file name that Windows cannot have:** BTE skips the jar, on every system.
- **The jar depends on BTE but contains no presets:** nothing happens.

## Without WorldPacker

BTE looks into every mod or plugin that depends on `bte` (`BetterTerrainEngine` on Paper), required or optional. Your own mod can therefore bring presets in `resources/DimensionPresets/<preset>/` and `resources/WorldPresets/` inside its jar. A jar inside another jar is not searched. Give every WorldPreset a version, or BTE installs it once and never updates it.
