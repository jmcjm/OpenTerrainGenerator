# In-Game Editor

The mod for Fabric and NeoForge includes a built-in configuration editor accessible from Minecraft's title screen. Edit world settings, biome configs, biome groups, and browse custom objects — all without leaving the game.

## Opening the Editor

Click **OTG Editor** on the title screen. This opens the **Editor Hub** where you select a DimensionPreset and navigate to the editors.

!!! note
    The editor works on files on disk. Changes are saved to the preset's config files. To see changes in-game, you need to create a new world (or regenerate chunks).

## Editor Hub

The hub is your starting point. It shows:

- **Preset selector** — cycle through available DimensionPresets with ◀/▶ arrows
- **Manage DimensionPresets** / **Manage WorldPresets** — create, clone, edit and delete presets
- **World Settings** — edit DimensionPresetConfig.ini
- **Biome Editor** — edit individual biome .bc files
- **Group Settings** — manage BiomeGroups and group property overrides
- **BO Store** — browse and preview custom objects (BO2/BO3/BO4)
- **Pack Presets into a Jar** — make a jar that other players can install
- **Preview World** — generate a 3D terrain preview of the selected preset

## World Settings

Edit the DimensionPresetConfig.ini file for the selected preset. Properties are organized into 8 category tabs:

| Tab | What it controls |
|-----|-----------------|
| World | Height scale, water level, preset identity |
| Biome Distribution | BiomeMode, GenerationDepth, land/sea ratios |
| Terrain | Fracture settings, volatility |
| Caves & Ravines | Cave frequency, depth, noise parameters |
| Structures | Vanilla structure toggles (strongholds, villages, etc.) |
| Dimensions | Dimension-specific settings |
| Game Rules | Per-dimension GameRule overrides |
| Advanced | Settings for `BiomeMode: FromImage` |

**Search** — type in the search box to filter properties by name.

**Save** — click Save to write changes to disk. The "● Unsaved changes" text shows when you have pending changes.

**Preview World** — makes a temporary world from the whole preset. You must Save first — preview uses the on-disk config.

## Biome Editor

Edit individual biome .bc files. The screen has two panels:

### Left Panel — Biome List

- Scrollable list of all biomes in the preset
- **Search** — filter biomes by name
- **New** — create a new biome with default settings
- **Clone** — copy the selected biome
- **Delete** — remove the selected biome (click twice to confirm)

### Center Panel — Property Grid

Properties for the selected biome, organized by category:

| Tab | What it controls |
|-----|-----------------|
| Biome Terrain | Height, volatility, surface/ground/stone blocks |
| Placement | Biome size, rarity, isle/border biomes, map color |
| Biome Structures | Vanilla structure toggles per biome |
| Mobs | Mob spawning lists |
| Advanced | Visual settings (sky/water/grass colors), underground biomes |

Each property row shows:

- **Name** and **value** (type-dependent editor: text input, checkbox, dropdown)
- **Override** toggle — marks this value as overriding the group default
- **Merge** toggle — for list properties, append instead of replace

### Resource Queue

The **Resources (N)** button opens the biome's resource queue (Ore, Tree, CustomObject, etc.). There you can edit, reorder, add and delete entries. **Done** keeps the changes for the next Save, **Cancel** drops them.

### Objects

The **Objects** button lists the BO2, BO3 and BO4 objects of the selected biome, line by line as they stand in its file: `CustomObject`, `Tree`, `Sapling` and `CustomStructure`. OTG takes these lines only from the file of the biome itself; biome groups do not add any.

- **Select an object** to see it in 3D, with its line, its chance and how often it is tried. `CustomObject` has no chance of its own, so the one from the object's file is shown.
- **Marks** show what OTG will not place: a name without a file, an old name such as `UseWorld`, a line OTG cannot read, or a line it does not use. In presets with BO3 structures OTG uses only the last `CustomStructure` line of a biome. Trees of Minecraft and objects from `GlobalObjects/` are marked too.
- **Remove** takes the object and its chance out of the line. The last object takes the line with it.
- **Add...** opens all objects of the preset. **Add to (biome)** then asks for the kind of line, a new or an existing line, and the chance, and shows the line before you add it. In presets with BO4 structures the chance of `CustomStructure` only says whether the structure can start in the biome or only its branches may enter it; how often it comes is the `Frequency` of the BO4. In an existing line the object goes before the first one with 100%, because OTG tries nothing after that one.
- **Undo** takes back the changes made on this screen.

Changes show at once in **Resources (N)**. **Save** in the Biome Editor writes them; all other lines and comments of the file stay as they are.

### Bottom Bar

- **Save** — writes resolved values to the .bc file (applies group overrides automatically)
- **Preview Biome** — shows this biome alone, with your unsaved changes
- **Objects** — the custom objects of this biome, see above
- **Resources (N)** — the resource queue, see above
- **Preview World** — makes a temporary world from the whole preset, as it is on disk

## Group Settings

Manage BiomeGroups — groups control where biomes spawn geographically and can override biome properties.

### Layout

**Left — Group List**

- All BiomeGroups from DimensionPresetConfig.ini
- **New** / **Delete** buttons

**Center — Biome Assignment**

- **Available** list — biomes not in the selected group
- **In Group** list — biomes assigned to the group
- ▶ / ◀ buttons to move biomes between lists
- Group parameters: **Depth**, **Rarity**, **MinTemp**, **MaxTemp**

**Property Overrides**

The third column. In a narrow window it is hidden: **Overrides ▶** opens it, **◀ Group** goes back.

Set per-group property overrides that apply to all biomes in the group:

- **Override** — when enabled, this group's value replaces the biome's default
- **Merge** — for list properties, append the group's value instead of replacing
- **OPV** (OverrideParentValues) — cuts the inheritance chain; previous groups' overrides are discarded

!!! info "How overrides work"
    Override flags are stored in `.otg-editor.json` (editor-only file, not read by OTG engine). When you Save a biome in the Biome Editor, the editor resolves all group overrides and writes the **final values** to the .bc file. Groups are processed in their .ini file order.

### Save

Saves both:

1. BiomeGroup() lines to DimensionPresetConfig.ini (name, depth, rarity, biomes, temps)
2. Property overrides to `.otg-editor.json`

## BO Store

Browse and preview custom objects (BO2, BO3, BO4) from the preset's Objects/ folder.

### Left Panel — File Tree

- Collapsible folder tree with ▶/▼ expand/collapse
- Folders sorted before files, both alphabetical
- **Search** — filters by filename, auto-expands matching folders
- Supports `.bo2`, `.bo3`, `.bo4` files

### Right Panel — 3D Preview

Select a file to see a 3D preview:

- **Orbit** — drag to rotate the object
- **Zoom** — scroll wheel

Below the preview:

- **Metadata** — object name, type, size (XxYxZ), block count

### Assign to Biome

Click **Assign to Biome** to add the selected object to a biome's resource queue. Select a biome from the picker — the editor appends `CustomObject(ObjectName)` to the .bc file.

## Terrain Preview

The preview system generates a 3D terrain view using a temporary world:

1. Select a preset and click **Preview World** in the hub, the World Settings or the Biome Editor
2. A temporary IntegratedServer starts and generates chunks
3. Blocks are compiled into 3D meshes and rendered in a viewport
4. **Orbit** (drag), **zoom** (scroll), and view the terrain

Options:

- **Seed** — world seed for generation
- **Size** — 4x4, 8x8, 16x16, or 32x32 chunks
- **Gen Level** — Terrain (no decoration) or Full generation
- **Load BO** — show a BO3/BO4 object by name

### Biome Preview

**Terrain 3D** in the Biome Editor shows a piece of the world around the selected biome. It uses the values as they are in the editor, saved or not, and the generator of real worlds, so ground, water, ice, caves, trees, plants and objects are those the biome gets in a world. No world is started. The first preview takes a few seconds longer, because the features of the game are loaded.

- **Seed** — the line below the title says where in a world with this seed the piece lies. Go there with `/tp` to compare.
- **64 / 128 / 256** — blocks per side
- **Objects** — turn off for the bare terrain, which is much faster
- **Generate** — makes the preview again, for example with another seed or after you changed a BO2, BO3 or BO4 file

The biome is shown between its real neighbours, so isle, border and river biomes have the height they have in a world. If OTG finds no place of the biome within a few seconds, it shows the biome alone and says so. Cave biomes are shown as if they lay on the surface.

Not shown: villages and other structures of the game, mobs, dungeons, fossils, the contents of chests, water that starts to flow after the chunk is generated, and the object of `BO3AtSpawn`. Chests, signs and similar blocks are invisible. A few features of the game need a running world; the preview names those it had to leave out. It also names objects and `Registry()` features that the biome asks for but that do not exist; a world lacks them too.

A world does not always generate its chunks in the same order. Where trees and objects of two chunks meet, it may therefore differ from the preview by a few blocks. In presets with BO4 structures, whole structures can stand elsewhere or be missing, because the first one to start takes the place.

## Pack Presets into a Jar

Makes one jar for Fabric, NeoForge and Paper from any of your presets. Open it from the hub, or with **Pack** in one of the two Manage screens, which chooses the selected preset for you. [Sharing a Preset](../getting-started/sharing-a-preset.md) explains versions and updates.

1. **Choose** the WorldPresets and DimensionPresets. A WorldPreset also chooses the DimensionPresets it uses; take out those you do not want in the jar.
2. **Name, Version, Id and Author** are filled in when they are clear from the presets. With several DimensionPresets, enter a name. Leave **Id** empty to have it made from the name. Later versions need the same id.
3. **Logo and biome names** are optional: drop a `.png` and language files such as `en_us.json` onto the window.
4. **Pack.** The jar goes to `PresetJars/` in the OTG folder, and **Open folder** shows it. It is not installed in your own game.

The editor asks before it changes or replaces a file:

- **A preset has no version:** it can write version 1.0 into the file.
- **A preset has changed since the last jar, but its version is not higher:** it can raise the version of the preset and of the jar. It compares with the newest jar with the same id in `PresetJars/`.
- **That jar is damaged:** it names the jar, and you can pack without the comparison.
- **The jar exists already:** it can replace it.

Only the version lines of a file change. If OTG would not read the file correctly afterwards, it stays as it is, and the editor says which lines to add yourself. Configs and language files can have up to 1 MB, other files up to 512 MB.

**Escape** goes back one step. With the keyboard, **Tab** goes to the list, the arrow keys to a preset, and **Space** ticks it.

The presets of OTG itself are not in the list, because OTG always uses its own; clone one to change it. Presets that came from another jar are marked. Ask their author before you share them.

Packing uses the files on disk. Save your changes in the other editors first.

## File Reference

| File | Location | Editor |
|------|----------|--------|
| DimensionPresetConfig.ini | `DimensionPresets/{preset}/` | World Settings |
| *.bc biome configs | `DimensionPresets/{preset}/Biomes/` | Biome Editor |
| BiomeGroup() lines | Inside DimensionPresetConfig.ini | Group Settings |
| .otg-editor.json | `DimensionPresets/{preset}/` | Group Settings (overrides) |
| Preset jars | `PresetJars/` | Pack Presets into a Jar |
| BO2/BO3/BO4 objects | `DimensionPresets/{preset}/Objects/` | BO Store |
