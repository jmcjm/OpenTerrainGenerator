# In-Game Editor

The mod for Fabric and NeoForge has an editor for presets, on Minecraft's title screen. You can change the settings of a preset, its biomes and biome groups, its custom objects, and the world presets that put dimensions together, without leaving the game.

Click **BTStudio** on the title screen.

![The start screen: a list of presets on the left, and on the right the selected one with its banner, version and author](../assets/editor/start-screen.webp){ loading=lazy }

The pictures on this page show reBundled, a preset with 466 biomes. Yours looks the same with fewer biomes.

!!! note
    The editor changes the files of the preset. In a world, the changes appear only in newly generated chunks.

## Your First Session

From an idea to a jar for your friends, in six steps. The sections below explain every screen.

**1. Make a preset.** Click **Create New Preset**, enter a name, and keep DefaultPreset as the one to copy. **Create and Edit** opens your preset.

![Create New Preset with the name Autumn Hills, as a copy of DefaultPreset](../assets/editor/new-preset.webp){ loading=lazy }

**2. Change a biome.** Open the tab **Biomes** and select one. Change `BiomeHeight`, for example: a higher number lifts the ground. The preview at the right follows a moment later. Nothing is written yet, which the `*` on the tab and "Unsaved changes" tell you.

![The tab Biomes: the list of biomes, the settings of Autumnal Woods M with a changed BiomeHeight, and its preview](../assets/editor/biomes.webp){ loading=lazy }

**3. Look at it.** **Large View** fills the window with the preview, here with Pale Webbed Forest. Drag to turn it, and try other places with **New Seed**.

![The large preview of Pale Webbed Forest: a dense gray forest on a block of land](../assets/editor/biome-preview.webp){ loading=lazy }

**4. Save.** **Save** writes the edits of all tabs. If you leave with unsaved edits, the editor says what they are and asks.

![The question on leaving lists the changed biomes and groups, with the buttons Save, Discard and Keep Editing](../assets/editor/unsaved.webp){ loading=lazy }

**5. See it in a world.** **Preview World** makes a piece of a real world from the saved files. If you like the view, **Use as Banner** puts it on the start screen. To play, create a world and choose your preset under **World Type**.

![Preview World: mountains around a lake, with the seed, the size and the button Use as Banner below](../assets/editor/preview-world.webp){ loading=lazy }

**6. Share it.** Back on the start screen, **Pack into Jar** makes a file that other players put into their `mods` folder.

![Pack into Jar: the presets to pack on the left; name, version, author and id on the right](../assets/editor/pack.webp){ loading=lazy }

## Start Screen

Two tabs, each with a search box, a list and what there is to know about the selected preset:

- **Dimension Presets** — terrain, biomes and objects of one dimension, a folder in `DimensionPresets/`
- **World Presets** — put dimensions together, a `.yaml` file in `WorldPresets/`. You choose one when you create a world.

![The tab World Presets: which preset each dimension of the selected world has](../assets/editor/world-presets.webp){ loading=lazy }

| Button | What it does |
|--------|--------------|
| Edit Preset | Opens the preset. A double click on it does the same. |
| Create New Preset | Makes a preset of either kind as a copy of another one |
| Preview World | Shows a piece of a world with this preset. For a world preset it shows the overworld. |
| Clone | Copies the preset under the name "... (copy)" |
| Pack into Jar | Makes a jar that other players can install |
| Delete | Deletes the preset, after a question that says which world presets use it |

`DefaultPreset` cannot be deleted, because new presets are made from it.

### Banner

A preset can have a picture on the start screen. Select the preset and drop a `.png` onto the window, or click **Use as Banner** in Preview World; a world of 32 chunks, zoomed in until the land fills the view, makes a good one. **Remove Banner** is there only when there is one. If the file is not a picture that can be shown, the start screen says so.

The picture is the file `banner.png` in the folder of a dimension preset. For the world preset `MyWorld.yaml` it is `MyWorld.banner.png` beside it. It can have up to 8 MB and 4096 x 4096 pixels. Clone and Pack into Jar take it along.

### Create New Preset

Choose the kind of preset, a name, and the preset to copy. **More Options** has the folder, registry name, author and description, or the modpack name of a world preset; what you leave empty comes from the name.

## Editing a Dimension Preset

The preset opens in one screen with the tabs **Settings**, **Biomes**, **Groups** and **Objects**. All of them have one **Save**.

- Your edits stay when you go to another tab or biome. A `*` marks the tabs with unsaved edits.
- **Back** and Escape ask **Save**, **Discard** or **Keep Editing**, and say what has changed.
- **Save** writes only the lines that you changed; its tooltip says what they are. Comments and everything else in the files stay as they are. If a file cannot be written, the editor names it, and its edits stay in the editor.
- **Preview World** uses the saved files, so it asks to save first.

In a small window the lists of biomes, groups and pages become buttons.

### Settings

The settings of the preset itself, in `DimensionPresetConfig.ini`. Hold the mouse over a name to read the whole description. The search goes through all categories.

![The tab Settings with the category Terrain: each setting has its name, the start of its description and its value](../assets/editor/settings.webp){ loading=lazy }

| Category | What it controls |
|----------|------------------|
| General | Name, author, version |
| Biome Distribution | BiomeMode, GenerationDepth, land and sea |
| Terrain | Height, water level, fracture |
| Caves & Ravines | How many, how deep, and the caves of the game |
| Structures | Villages, strongholds and other structures of the game |
| Dimension | Settings of the dimension and its portal |
| Game Rules | [Rules for players](../config/dimension-preset-config.md#rules-for-players) and game rules of this dimension |
| Image Map | Settings for `BiomeMode: FromImage` |

### Biomes

Select a biome in the list. The search and **Group** shorten the list. **New**, **Clone** and **Delete** change the files at once, without Save; a clone has the unsaved edits of its source too.

The pages of a biome:

| Page | What it has |
|------|-------------|
| Terrain | Height, volatility, surface, ground and stone blocks; below them the name and tags of the biome |
| Placement | Size, rarity, isle and border biomes, color on the map |
| Look | Colors of sky, water, grass and leaves, and underground biomes |
| Structures | Structures of the game in this biome |
| Mobs | Mobs that spawn |
| Objects | The custom objects of this biome |
| Resources | All resource lines: ores, trees, plants, objects |

**Search settings** goes through the settings of all pages. A number in red is not one that BTE can use; the tooltip of the name has the range.

#### Own or Group

Biome groups can set values for their biomes. Where a group does that, the setting has a button that says where the value comes from:

- **Own** — the biome has its own value
- **Group** — the value of the group, which you change in the tab Groups
- **Both** — only for lists: the biome has its own list, and the group adds to it

![Two settings of Autumnal Woods have the button: SmoothRadius says Group and is gray, Volatility1 says Own](../assets/editor/own-or-group.webp){ loading=lazy }

#### Objects

The BO2, BO3 and BO4 objects that the biome names in its lines `CustomObject`, `Tree`, `Sapling` and `CustomStructure`. BTE takes these lines only from the file of the biome itself; biome groups do not add any.

![The page Objects of Pale Webbed Forest: a line with five giant pale oaks is open, and the first of them is shown in 3D](../assets/editor/biome-objects.webp){ loading=lazy }

- **A line with several objects** opens with a click.
- **Select an object** to see it in 3D, with its line and its chance. `CustomObject` has no chance of its own, so the one from the object's file is shown. **Show in Objects** finds it in the tab Objects.
- **Colors** mark what BTE will not place: a name without a file, an old name such as `UseWorld`, a line BTE cannot read, or a line it does not use. The tooltip says why. In presets with BO3 structures BTE uses only the last `CustomStructure` line of a biome.
- **X** takes an object and its chance out of its line, or the whole line. **Undo** takes back the changes made on this page.
- **Add Object** asks for the object, the kind of line, a new or an existing line, and the chance, and shows the line before you add it. In presets with BO4 structures the chance of `CustomStructure` only says whether the structure can start in the biome or only its branches may enter it; how often it comes is the `Frequency` of the BO4. In an existing line the object goes before the first one with 100%, because BTE tries nothing after that one.

![Add Object: the objects in their folders, the selected tree in 3D, and the line that it will get](../assets/editor/add-object.webp){ loading=lazy }

#### Resources

The lines in the order in which the game places them. **Show** and the search shorten the list, the arrows move a line past the next one you see, and **Add Line** puts a new one at the end.

![The page Resources: one line for each ore, with arrows to move it and an X to take it out](../assets/editor/resources.webp){ loading=lazy }

#### Preview Biome

Beside the settings, or in a small window behind the button **Preview Biome**, you see a piece of the world around the biome. It uses the values as they are in the editor, saved or not, and the generator of real worlds, so ground, water, ice, caves, trees, plants and objects are those the biome gets in a world. No world is started. The first preview takes a few seconds longer, because the features of the game are loaded.

- Drag to turn it, scroll to zoom. **Large View** fills the window and can show up to 256 x 256 blocks.
- **Seed** — the line below the picture says where in a world with this seed the piece lies. Go there with `/tp` to compare.
- **Show** — only the terrain is much faster

Every new picture reads the BO2, BO3 and BO4 files again, so it shows what you changed in them meanwhile.

The biome is shown between its real neighbours, so isle, border and river biomes have the height they have in a world. If BTE finds no place of the biome within a few seconds, it shows the biome alone and says so. Cave biomes are shown as if they lay on the surface.

Not shown: villages and other structures of the game, mobs, dungeons, fossils, the contents of chests, water that starts to flow after the chunk is generated, and the object of `BO3AtSpawn`. Chests, signs and similar blocks are invisible. A few features of the game need a running world; the preview names those it had to leave out. It also names objects and `Registry()` features that the biome asks for but that do not exist; a world lacks them too.

A world does not always generate its chunks in the same order. Where trees and objects of two chunks meet, it may therefore differ from the preview by a few blocks. In presets with BO4 structures, whole structures can stand elsewhere or be missing, because the first one to start takes the place.

### Groups

Biome groups decide where biomes come. Select a group to change its **Depth**, **Rarity** and temperatures, and the biomes in it. **Add Biomes** can add several at once.

![The tab Groups: 115 biomes in the group NormalBiomes and three values for them, which Save writes into 115 biome files](../assets/editor/groups.webp){ loading=lazy }

**Values for its biomes** are settings that the group sets for all of its biomes. The button beside a value says what it does:

- **Replace** — replaces the value of the biome
- **Add** — only for lists: adds to the list of the biome
- **Always** — replaces the value of the biome, and those of its other groups too

If a biome is in several groups, the later group in the file wins.

Save writes the value into the files of all biomes of the group, apart from those that say **Own**. The tab and the tooltip of **Save** say how many files that are.

Earlier versions of the editor wrote a new group value only into the biomes that were saved after it. Such a biome shows the value of its file in yellow, because that is what BTE uses. **Save** writes the value of the group into all of them; as long as you do not, nothing changes. BTE itself reads only the biome files; which value comes from where is in `.btstudio.json`.

### Objects

All custom objects of the preset, and those in `GlobalObjects/`, in their folders. Select one to see it in 3D, with its size and the biomes that use it. A click on a biome goes there. **Add to Biome** adds the object to a biome; Save writes it.

![The tab Objects: a pale oak in 3D, its size, and the three biomes that use it](../assets/editor/objects.webp){ loading=lazy }

## Preview World

Makes a temporary world from the saved files and shows a piece of it. Drag to turn it, scroll to zoom.

- **Seed**, **Size** (4 to 32 chunks) and **Show** (with objects, or only the terrain) count for the next **Generate Again**. **New Seed** starts at once.
- **Use as Banner** makes the view the picture of the preset.

## Editing a World Preset

![The tab Dimensions of a world preset: reBundled as the overworld, vanilla Nether and End, and DefaultPreset as one more dimension](../assets/editor/world-preset.webp){ loading=lazy }

- **Dimensions** — the preset of each dimension. The overworld can also have a world type of the game, such as Superflat, and Nether and End can stay vanilla. **Add Dimension** adds more. **Options** has the seed, the [time group](../config/world-presets.md#time-of-day), the portal and whether players respawn there. **Game Rules** sets rules for this dimension only. Below are the structures and the bonus chest for new worlds.
- **Game Rules** — for all dimensions of the world: first the [dimension rules](../config/world-presets.md#dimension-rules), then the game rules. A rule on **Default** stays as the world has it, and a dimension rule as its preset has it.
- **General** — name, description and modpack name. **Undo All Changes** goes back to the saved file.

**Save** writes only the lines of the values that you changed. Comments and settings that BTE does not know stay.

## Pack Presets into a Jar

Makes one jar for Fabric, NeoForge and Paper from any of your presets. Select a preset on the start screen and click **Pack into Jar**. [Sharing a Preset](../getting-started/sharing-a-preset.md) explains versions and updates.

1. **Contents:** tick the presets. A world preset also ticks the dimension presets it uses; take out those you do not want in the jar.
2. **Name, Version, Author and Id** come from the presets, in gray, as long as you enter nothing. With several dimension presets, enter a name. Later versions need the same id.
3. **Logo and biome names** are optional: drop a `.png` and language files such as `en_us.json` onto the window.
4. **Pack.** The jar goes to `PresetJars/` in the BTE folder, and **Open Folder** shows it. It is not installed in your own game.

The editor asks before it changes or replaces a file:

- **A preset has no version:** it can write version 1.0 into the file.
- **A preset has changed since the last jar, but its version is not higher:** it can raise the version of the preset and of the jar. It compares with the newest jar with the same id in `PresetJars/`.
- **That jar is damaged:** it names the jar, and you can pack without the comparison.
- **The jar exists already:** it can replace it.

Only the version lines of a file change. If BTE would not read the file correctly afterwards, it stays as it is, and the editor says which lines to add yourself. Configs and language files can have up to 1 MB, other files up to 512 MB.

The presets of BTE itself are not in the list, because BTE always uses its own; clone one to change it. Presets that came from another jar are marked. Ask their author before you share them.

## File Reference

| File | Location | Where in the editor |
|------|----------|---------------------|
| DimensionPresetConfig.ini | `DimensionPresets/{preset}/` | Settings, and the groups in Groups |
| *.bc | `DimensionPresets/{preset}/Biomes/` | Biomes |
| .btstudio.json | `DimensionPresets/{preset}/` | Values of the groups, and Own or Group in Biomes |
| BO2, BO3, BO4 | `DimensionPresets/{preset}/Objects/` | Objects |
| banner.png, *.banner.png | `DimensionPresets/{preset}/`, `WorldPresets/` | Start screen |
| *.yaml | `WorldPresets/` | World Presets |
| Preset jars | `PresetJars/` | Pack into Jar |
