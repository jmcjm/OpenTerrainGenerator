## BetterTerrainEngine

### Release: alpha-1.4

---

**2026-12-28 — A time of day for every dimension**

- **Changed: every dimension has its own time of day** in worlds with BTE dimensions, now on Fabric and NeoForge as well. `/time`, sleeping and `/gamerule advance_time` act only on the dimension where they are used. Sky, monsters, villagers, difficulty and clocks follow it, and players need no mod for it. Until now every dimension had the time of the overworld.
- **To keep one time for all dimensions,** give them all the same `TimeGroup` in the WorldPreset.
- **A world without BTE dimensions** stays as Minecraft makes it on Fabric and NeoForge.
- **New: `TimeGroup` in a WorldPreset** gives some dimensions one time together, for example three of six. It works for `Overworld`, `Nether`, `End` and `Dimensions`, on Paper too, and in BetterTerrainStudio under Dimensions, Options. See [Time of day](config/world-presets.md#time-of-day).
- **Existing worlds:** each dimension starts with the present time, and the day count stays. On Fabric and NeoForge it also takes the present `advance_time` of the overworld, because no other one had an effect until now: a stopped time stays stopped everywhere. BTE reads the groups at every start.
- **Paper** had separate times already. New there: the groups, and a BTE dimension that a datapack adds to an older world starts with the time of the overworld instead of 0. `time.affects-all-worlds: true` still gives all dimensions one time.
- **BetterTerrainStudio:** dimensions without a DimensionPreset have the button Options too.

### Release: alpha-1.3

---

**2026-12-28 — Fallbacks.ini is back**

- **New: BTE reads the [`Fallbacks.ini`](config/fallbacks.md) of a preset,** as OTG 1.12.2 did: `BlockFallback(rubymod:ruby_ore,minecraft:diamond_ore)` names the block to use when the mod is not installed. Old files work, except that a replacement `minecraft:grass` has to become `minecraft:grass_block`. It counts for the preset config, biomes, resources, BO2, BO3, BO4 and `.BO4Data`, and for objects from `GlobalObjects/` by the preset that uses them.
- The text in the preset stays as written, and the log says once per block what is used instead. With the mod installed, or without the file, nothing changes.
- A line for `minecraft:grass`, which BTE refuses because it has two meanings, is allowed.

**2026-12-28 — WorldPresets with dimensions of Minecraft**

- **Fixed: two dimensions of a WorldPreset with the same `NonOTGWorldType` stopped the first start** with "Adding duplicate value". They can now be the overworld and a dimension of its own, for example both `normal`.
- **Fixed: a WorldPreset without a DimensionPreset as the overworld, Nether or End did nothing** but create the world, such as a vanilla overworld with a dimension `Skylands`. BTE now recognises it by its `Dimensions`, so its GameRules, portal settings and dimension rules work in new worlds. If several WorldPresets have the same dimensions, BTE uses none and says so in the log. In worlds that exist already only the dimension rules start to work; game rules and portals stay as they are. See [How BTE recognises the WorldPreset](config/world-presets.md#recognised).

**2026-12-28 — Dimension rules of OTG 1.12.2 are back**

- **New: fall or climb into another dimension.** `DimensionBelow` and `DimensionAbove` name a preset or a dimension, `DimensionBelowHeight` and `DimensionAboveHeight` say where; without them it is the bottom and top of the dimension. The fall is deadly without slow falling, an elytra or water, as in 1.12.2. See [Falling and climbing](config/dimension-preset-config.md#falling-and-climbing-into-another-dimension).
- **New: rules for players per dimension.** `GravityFactor`, `PlayersCanBreakBlocks`, `PlayersCanPlaceBlocks`, `ExplosionsCanBreakBlocks`, `WelcomeMessage`, `DepartMessage`, and items that are given or taken when a player enters, leaves or respawns. Items can be written as in 1.12.2 or as in `/give`, and nobody gets them twice by logging in again. Players need no mod for any of it on Paper. See [Rules for players](config/dimension-preset-config.md#rules-for-players).
- **They stand in the preset or in a WorldPreset,** in the new block [`DimensionRules`](config/world-presets.md#dimension-rules) for a world or one dimension, and in BetterTerrainStudio next to the game rules. BTE reads them at every start, so they also work in existing worlds. Nothing changes for presets that do not set them.

### Release: alpha-1.2

---

**2026-12-28 — Worlds and presets of the official OTG**

- **Fixed: a world of OTG 1.12.2 (Forge) became a normal Minecraft world** without a warning. BTE now refuses it like other worlds of OTG, before Minecraft changes a file.
- **Fixed: Paper had no check for worlds of OTG.** It converted a world of 1.12.2 or 1.16.5, and stopped with an unclear error at one of OTG for 26.x. The plugin now stops the server before Minecraft opens the world, also with `level-name` and `--world-dir`. The log says why and names the page [Upgrading from OTG](getting-started/upgrading-from-otg.md).
- **Fixed: a preset with ravines shorter than 4 blocks,** such as the original Flatlands (`RavineMinLength: 1`), never got a world. Longer ravines stay as they were, block for block.
- Fixed: the same kind of error with `Kelp` and `Well` whose maximum height is not above the minimum, `Iceberg` with a `TotalChance` below 1, and tree objects whose minimum height is above the maximum.
- **The log now names the cause when a chunk cannot be generated:** the preset, the chunk and the error, once per error. Before, it often said only `Parent chunk missing`.

### Release: alpha-1.1

---

**2026-12-27 — Logo**

- **New: a logo** in the mod lists of Fabric and NeoForge, in place of the placeholder.

**2026-12-27 — Trees from saplings grow through grass**

- **Fixed: grass, flowers and snow stopped a tree object of a `Sapling()` line,** above all one with roots on the ground. BO2 and BO3 objects now take away what the game's own trees do (block tag `minecraft:replaceable_by_trees`, so plants of mods and data packs count), and also pink petals, wildflowers, moss carpet, red shrubs, and snow layers below full height. Both halves of a tall plant go, and nothing drops.
- Water, plants in water, crops and buildings stop the tree as before. Generated land does not change.

### Release: alpha-1.0

---

**2026-12-27 — OpenTerrainGenerator becomes BetterTerrainEngine**

- **New name.** The unofficial build of OpenTerrainGenerator (OTG) is now a fork of its own: BetterTerrainEngine (BTE). It is based on OTG 0.12, whose changes stand [below](#minecraft-264-fabric-neoforge). The original by Team OTG is at [PG85/OpenTerrainGenerator](https://github.com/PG85/OpenTerrainGenerator).
- **Nothing of OTG is converted or looked for.** [Upgrading from OTG](getting-started/upgrading-from-otg.md) says what to change by hand. A world with dimensions made by OTG cannot be opened with BTE: Fabric and NeoForge say so and leave it unchanged, and Paper stops with an error.
- **What has a new name:** the mod id and namespace (`otg` → `bte`), the folders `config/BetterTerrainEngine` and `plugins/BetterTerrainEngine`, `BTE.ini`, the command `/bte`, the world data `bte_world_data.json` and `bte_paper_portals.json`, the jars `betterterrainengine-…`, and for developers the packages `io.github.jmcjm.bte` and the Gradle properties `bte_…`.
- **The in-game editor is BetterTerrainStudio,** with the button BTStudio on the title screen. Its values are in `.btstudio.json`.
- **Jars of presets have to be packed again,** in BetterTerrainStudio or with WorldPacker: they now ask for `bte` alpha-1.0 or newer.
- **The first version is alpha-1.0.** The log and the tooltip of the button BTStudio show it. The mod lists of Fabric and NeoForge say `1.0-alpha`, because the loaders compare versions in that form.
- **The format of presets is the same,** with `DimensionType: OTG`, `IsOTGPlus`, `NonOTGWorldType` and `NonOTGGeneratorSettings` as before.
- **Changed: water and lava in noise caves and ore veins lie elsewhere** than in OTG with the same seed, in presets that use them. Minecraft draws them from the id of the preset, which begins with `bte:` now. Biomes, terrain and the shapes of caves are the same. The sea floor can differ where a cave opens under water, and single structures can have another layout.
- **DefaultPreset 0.32** has the RegistryName `bte_default`, and its world type is called BTE Default (`bte:bte_default`).
- **Install only one of BTE and OTG.** Fabric and NeoForge refuse to start with both and say so. Paper starts both, so remove the old jar there yourself.
- Fixed: comments in biome configs, BO3 and BO4 files named commands that do not exist, such as `/otg entities`. The ids of mobs and entities are those that `/summon` offers.
- Removed: `otg_dimensions.json`, the file of the first versions of `/otg dimension create`, is no longer read.

## Minecraft 26.4 — Fabric + NeoForge

### Release: 0.12

---

**2026-12-27 — The editor has a new layout**

- **One start screen** with the tabs Dimension Presets and World Presets: search, list, and what there is to know about the selected preset. The hub with its arrows and the two Manage screens are gone.
- **A dimension preset is one screen** with the tabs Settings, Biomes, Groups and Objects, and one Save for all of them. Your edits stay when you go to another tab or biome, a `*` marks the tabs that have some, and leaving asks Save, Discard or Keep Editing and says what has changed. If a file cannot be written, the editor names it, and its edits stay in the editor.
- **One button says where a setting of a biome comes from:** Own, Group, or Both for a list to which the group adds. It takes the place of Override and Merge in the Biome Editor, which did nothing there. In the tab Groups, the value itself says Replace, Add or Always (was OPV). `.otg-editor.json` files work as before.
- **Changed: Save writes a new group value into all biomes of the group,** apart from those where the setting says Own. Before, a biome got it only when you saved that biome too. The tab Groups and the tooltip of Save say how many files that are. Biomes that did not get the value before are counted too, and show the value of their file in yellow until you save.
- **New: a preset can have a banner,** a picture on the start screen. Drop a `.png` onto the window, or click "Use as Banner" in Preview World. It is the file `banner.png` in the preset, or `MyWorld.banner.png` beside `MyWorld.yaml`, and travels with the preset when it is cloned or packed. WorldPacker packs it too.
- **The biome preview stands beside the settings** and follows your edits. "Large View" fills the window.
- **The tab Objects says which biomes use an object,** and shows the objects in `GlobalObjects/` too.
- **Create New Preset** is one screen for both kinds, in place of the two wizards. Presets whose config still has the name `WorldConfig.ini` can be copied too. **Pack into Jar** is one page; name, version, author and id come from the presets as long as you enter nothing.
- **Preview World** starts at once with the selected preset, and shows the whole piece of the world. The field that showed an object by its name is gone; the tab Objects shows them all.
- A world preset has the tabs Dimensions, Game Rules and General. Overworld, Nether and End can have game rules of their own now, like the other dimensions.
- A save changes only the lines you changed, in the config of the preset too: comments, line ends and bytes that are not UTF-8 stay.
- **Fixed: saving a world preset removed all comments and unknown keys from its file,** and wrote every empty field as `null`. Now only the lines of the values you changed are written, also when you add or remove a dimension. A cloned world preset keeps the comments too.
- **Fixed: a damaged `.otg-editor.json` was treated as empty** and overwritten by the next save. It is left alone now, and the editor says that it is damaged.
- **Fixed: a setting with a bracket in its value,** such as a Description, could not be edited in the config of the preset.
- The editor uses the lists, tabs and buttons of the game, and fits into the smallest window. In a large one the pictures take more than a third of the width, and what they show always fits into them.

**2026-12-27 — The biome preview shows the biome**

- **Fixed: Terrain 3D in the Biome Editor showed a landscape of sand, dirt and grass, whatever the biome was.** It had a small generator of its own that read none of the blocks, no `CustomHeightControl` and no resources. Now the generator of real worlds makes the picture: surface and ground, `SurfaceAndGroundControl`, `ReplacedBlocks`, water and ice, caves, trees, plants, BO2, BO3 and BO4 objects, and features from `Registry()`. It uses the values in the editor, saved or not, and starts no world.
- The biome is shown where it lies in a world with the chosen seed, between its real neighbours, so isle and border biomes have the right height. The preview gives the coordinates. If it finds no such place, it shows the biome alone and says so.
- The button **Show** leaves out the objects, which is faster. The picture is built bit by bit, so large sizes no longer freeze the screen. A block of another mod that cannot be drawn ends the picture with a message, not the game. [Preview Biome](editor/index.md#preview-biome) lists what is not shown, such as villages and mobs.
- Custom objects are shown as they are on disk: after a change to a BO file, generating the preview again is enough. Saving in the editor also lets the next world read changed objects, without a restart. The preview names objects and `Registry()` features that do not exist.
- **Fixed: the 3D view of an object ended the game** when a block of another mod could not be drawn.
- Worlds do not change.

**2026-12-27 — Walls, fences and panes connect across chunk borders**

- **Fixed: some walls, fences, glass panes, iron bars and stairs of objects stood unconnected, or connected to a block that is not there.** At a chunk border the block beside them can come with a later chunk, and OTG did not shape them again. Blocks in the last row that a chunk can write to were never shaped at all. OTG now marks these blocks at chunk borders, and the game connects them once all chunks around are finished.
- The same happened inside a chunk where an object of a later chunk, such as a tree, placed or removed a block beside a fence or pane. It now connects at once.
- The result hardly depends on the order in which the chunks are generated any more: of 23,068 walls one still differed. Waterlogged blocks at a chunk border are left out, because the game would let their water flow.
- This concerns all presets on Fabric, NeoForge and Paper. Only new chunks change.

**2026-12-27 — Vines no longer lie flat in the air**

- **Fixed: vines hung as horizontal sheets in the air beside walls.** Presets converted from 1.12 write `up=true` for nearly every vine, because 1.12 did not store the top of a vine. OTG took it away only from vines that a full block held from the side, and not at the edge of the area a chunk decorates. Vines on cobblestone walls, stairs, other vines or nothing at all kept it.
- Vines that OTG places now look as in 1.12: they keep every side the preset gives them, whether or not a block holds it, and have a top only below a block with a solid underside. Before, a vine could also lose a side whose block came with a later chunk.
- A vine without any side (`VINE`, `VINE:0`, `minecraft:vine`) hangs on the south side when there is no block above, as 1.12 drew it. It was a box with vines on five sides, or a flat sheet.
- This concerns all presets on Fabric, NeoForge and Paper, and they need no change. Only new chunks change.

**2026-12-26 — Editor: the objects of a biome**

- **New: "Objects" in the Biome Editor,** in place of "Browse BO3". It lists the BO2, BO3 and BO4 objects of the selected biome with their line and chance, shows them in 3D, and can add and remove them. Names without a file, lines OTG cannot read and lines it does not use are marked.
- **The preview buttons say what they show:** "Preview Biome" (was "Terrain 3D") and "Preview World" (was "Preview") have the same names on every screen, with a tooltip.
- **Fixed: saving a biome moved its resource lines.** All of them, `Sapling` lines too, went to the place of the first one, away from their comments. Now every line that did not change stays where and as it is, with its spaces and line ends.
- **Fixed: a setting with brackets in its value, such as `ReplacedBlocks: (GRASS_BLOCK,DIRT,0,255)`, was lost** at the next save of the biome, or went back to the old value. Such settings were listed under "Resources"; now they are properties like the others. In a preset file they were written a second time instead.
- Saving a biome only takes out the resource lines you deleted. A line that came into the file meanwhile stays.
- **Fixed: "Assign to Biome" wrote `CustomObject(100, Name)`,** and OTG looked for an object called "100". It writes `CustomObject(Name)` now. Lines from before still work, but log a missing object; "Objects" shows the "100" and can remove it.
- **Fixed: editing a line of more than 500 characters in "Resources" cut off its end.**
- The object preview shows BO2 objects too.

### Release: 0.11

---

**2026-12-26 — Property search in the editor**

- **Fixed: a value typed after a property search was saved to another property.** The search changed the rows, but the value boxes of the earlier rows stayed until the next scroll. This concerns World Settings, the Biome Editor and Group Settings. If you used the property search there before, check the presets you saved.
- Fixed: a new search in the GameRules list could start in the middle of the results. It starts at the top.
- Fixed: when unsaved changes kept you from opening another biome, the list marked that biome instead of the open one.

**2026-12-26 — Editor lists stay where they are**

- **Fixed: lists in the editor jumped back to the top** when you selected, cloned or deleted an entry, resized the window or came back from another screen. This concerns the biome, group, DimensionPreset and WorldPreset lists, the biomes of a group, the object browser, the property grid, the GameRules and the list of presets to pack. They now keep their scroll position. The property grid also keeps its tab and search text when you select another biome or group, and the object browser its open folders and search text. A new search still starts at the top.
- A new or cloned entry is scrolled into view, in the resource queue too. The preset lists now select the clone. If the search text would hide a new biome, the search is cleared.
- **Fixed: the game crashed when you turned the mouse wheel over the empty right side of the Biome Editor or Group Settings,** before anything was selected.

**2026-12-26 — Dungeons that stay dry**

- **Fixed: sand, gravel and other falling blocks of an object fell down soon after the chunk was generated,** where the object had put them over air. OTG 1.12 left them hanging until something touched them, and objects count on that: a plug of sand under the sea kept a dungeon dry, and a floor of gravel is a trap. This holds for everything OTG places, so sand and gravel of other resources stay as well.
- **Fixed: water and lava of a BO4 structure ran out into the rooms below.** They stay where the BO4 put them until a block beside them changes, as in OTG 1.12, for example water in a hole between two floors. The sea and lakes still flow into a hole that a BO4 opens beside them, and so do springs.
- Only new chunks change. What has already fallen or run out stays so.

**2026-12-26 — Ruins that stay up**

- **Fixed: ruined cities fell apart as soon as a player came near,** and flooded the server with falling blocks and items. In OTG 1.12 nothing in an object moves until something touches it, and that now holds for every block:
  - Observers no longer fire after the chunk is generated. In Dregora they set off the TNT of traps, which blew up the buildings.
  - A tree from `Tree()` no longer brings down sand, gravel and concrete powder beside its crown.
  - Cactus, sugar cane, bamboo and similar plants without support stay where the object put them.
  - Sand and gravel of an object no longer fall where a cave had left a mark in the terrain.
- **Fixed: leaves of objects decayed,** and dropped saplings and sticks, although they were meant to stay. OTG gave all leaves the distance 1 to a log, and the first change beside them made the game compute it again. They now get their real distance. Leaves too far from any log become persistent, so they no longer decay when somebody cuts the tree either.
- Only new chunks change.

**2026-12-26 — Cave biomes stay underground**

- **Fixed: moss, azaleas, dripstone and other blocks of cave biomes lay on open land and on the sea floor,** with `UndergroundBiomePlacement: Noise3D`, the default. `UndergroundBiomeStartOffset` counted from an estimate that was up to 8 blocks too high and took the sea for ground, and Minecraft blurs biome borders by up to 5 blocks more, so with the default `8` a cave biome could begin at the surface. It now counts from the lowest real ground within a few blocks, on slopes and below water too. A cave that opens to the surface still shows its biome, and azalea trees still grow above lush caves, as in vanilla.
- **New chunks of existing worlds change near the ground:** cave biomes begin a few blocks deeper, below the sea by the depth of the water. The terrain and deeper caves stay as they are. Presets with `UndergroundBiomePlacement: Climate`, such as DefaultPreset, do not change.

**2026-12-26 — Cave biomes stay where they are**

- **Fixed: the same preset and seed could have other cave biomes on another computer,** or after the preset folder was copied again, with `UndergroundBiomePlacement: Noise3D`. The place of a cave biome follows the number OTG gives it, and for biomes whose names fall together in OTG's table that number followed the order in which the disk lists the files. It now depends only on the preset and, for `TemplateBiome` entries with tags, on the biomes the installed mods bring. A cave biome with such a name can move once in new chunks. Surface biomes stay, except for a rare beach in DefaultPreset. All other cave biomes stay, and so do those of Biome Bundle and DefaultPreset.

### Release: 0.10

---

**2026-12-26 — Water in the air**

- **Fixed: winding tubes of water hung in the open air of deep valleys,** on Fabric, NeoForge and Paper. Minecraft's cave carvers (`NoiseCaveVanillaCarvers: true`), ravines (`RavinesEnabled`) and carvers of other mods also run where there is no rock, and OTG filled their path with water up to the water level of the preset, also in biomes with a lower `WaterLevelMax`. Carvers now leave air as it is, in valleys and in caves. Rock, lakes, rivers and seas are carved and flooded as before. Presets with `UseModernCaves: false` had them only in template biomes and with carvers of other mods. Chunks that already exist keep them.
- **`NoiseCaveAquifers: None` keeps the caves of the carvers and ravines dry too,** as it always did for noise caves and as OTG 1.12 did for all caves. They went through Minecraft's aquifer whatever the setting said, so many of them were flooded, up to the water level of the preset beside a deep valley, and water stood in the holes of its walls. Now they hold air, and lava below Y -54 as before. A sea, river or lake still fills a ravine that opens into its bed, and flows on into the caves behind it.
- **This changes new chunks of presets with `UseModernCaves: true` that say `None` or do not name the setting,** as `None` is the default. Say `NoiseCaveAquifers: Vanilla` for water in caves. DefaultPreset says `Vanilla` and does not change.

**2026-12-26 — `/otg spawn` and `/otg structure`**

- **Fixed: `/otg spawn` with a whole BO4 structure never placed it and could stop the server.** OTG generated every chunk before it tried it, and a generated chunk has no room for a new structure. Now it only asks about land that is not generated yet, so it usually finds a place at once. It searches for up to 30 seconds while the server keeps running, then says how far it looked. While many chunks generate it gets less far, and the message says so. A search that fails leaves the land as it was: its own structures still generate there. A command block counts a longer search as a success before it has ended.
- **Fixed: `/otg structure` failed in worlds with BO4 structures** where the structure of the chunk is a BO3, such as a tree, after a restart ("An unexpected error occurred"). It shows the name, author and description of the BO3 again.

**2026-12-26 — BO4 structures after a restart**

- **Fixed: a Paper server could crash after a restart when a BO4 structure generated at the edge of explored land,** with "serverLevel is null". Chunks there can be saved with their terrain but without their structures. If the first thing to generate in the dimension was a BO4 with a smoothing area in such a chunk, OTG did not know yet which world it was in. Fabric and NeoForge use the same code and get the same fix; the crash was only seen on Paper. Worlds do not change, and the chunks that crashed generate normally.

**2026-12-26 — Portals and missing presets**

- **Fixed: a mob or an item that entered an OTG portal crashed the server** if the dimension behind it had not been created yet, on Fabric and NeoForge. OTG creates the dimension on the first trip, and did so while the server went through its dimensions to tick them (`ConcurrentModificationException`). It now waits until all of them have ticked, and the mob still arrives in the same tick. `/otg dimension create` and `/otg dimension delete` crashed the same way from a command block, and wait too: the command block then reports success before the command has run.
- **Fixed: a world did not start after the preset of a dimension created in it was uninstalled** (`Failed to parse otg:<name>`), on Fabric and NeoForge. The world now starts without that dimension, and the log names the missing preset. Its chunks, its seed and its entry in `otg_world_data.json` stay as they are; only its file in the `otg` datapack of the world is renamed to `<name>.json.missing-preset`. Install the preset again and restart, and the dimension is back.
- **Fixed: a broken portal could catch travellers of another dimension** on Fabric and NeoForge, if both dimensions share a portal color and the other portal was built over the old place, a block higher or lower.
- **A dimension that gets its own portal color back keeps its portals** on Fabric and NeoForge. The first trip back through one that was built while the color was shared made a second portal next to it.

**2026-12-26 — More than 20 dimensions with portals**

- **Fixed: with more than 20 portal destinations, the server hung** at the first click on a block or the first use of an OTG portal, on Fabric, NeoForge and Paper. There are 20 portal colors, and OTG searched for a free one forever. Every DimensionPreset of the WorldPreset counts, also those of the overworld, Nether and End, and without a WorldPreset every installed one.
- **From the 21st destination on, dimensions share a color,** the one they ask for, and the log names them once. Their portals still lead to their own dimension and back: on Fabric and NeoForge, OTG saves the destination of such a portal with its position in `otg_world_data.json`. The first 20 destinations keep the colors they had, and portals that stand today lead where they did as long as no preset is added or removed.

**2026-12-26 — Snow on objects at chunk borders**

- **Snow and ice cover objects that reach into the next chunk.** A chunk gets its snow when it is decorated. If the next chunk was generated later and put a piece of an island or a building into it, that piece stayed bare. On islands made of BO3 pieces this left straight stripes along the chunk borders. The blocks that arrive late now get snow and ice by the rule of the chunk they lie in, with `Registry(minecraft:freeze_top_layer,TOP_LAYER_MODIFICATION)` as well as with OTG's own snow. Crowns of `Tree()` and of Minecraft's own trees that reach across the border still stay bare. Chunks that already exist do not change.

### Release: 0.9

---

**2026-12-26 — Village size**

- **`VillageSize` in a biome config works again,** on Fabric, NeoForge and Paper: from `1` to `20`, for the villages whose centre lies in the biome. The line was read and ignored. The default `6` is the village of Minecraft, so worlds change only where a biome says another number; DefaultPreset has `6` everywhere. Above `6` villages also grow past Minecraft's 80 blocks from the centre, up to 116: a plains village has 18 houses on average with `6`, 43 with `10` and 103 with `20`. On hilly ground take about `10` as the maximum, as larger villages can stop the server for many seconds. `VillageSize: 0`, which OTG 1.16 allowed, now counts as `1`: a village centre with a few streets and no houses. `VillageSize` in the `WorldConfig.ini` of OTG 1.12 is still ignored; its `0` is `6` today, its `3` to `10` are about `10`.

### Release: 0.8

---

**2026-12-26 — Biome borders**

- **Existing worlds get other biome borders in new chunks, unless the preset says `ImprovedBiomeBorders: true`.** That line keeps the layout of 0.7 exactly. Add it to the `DimensionPresetConfig.ini` (or `WorldConfig.ini`) of the preset before new chunks generate; without it, borders can break off where old and new chunks meet. DefaultPreset is the exception: this update replaces its files at the first start and writes `false`, so change the line after that start and restart the game or server.
- **`ImprovedBiomeBorders` is back,** with the meaning and the default (`false`) of OTG 1.12. A border biome then only generates where another biome touches one of the four sides of a cell of the biome map. Since Minecraft 1.16 OTG had always counted the corners too, as with `true`, which made beaches, shores and edges wider than their 1.12 presets intended. In DefaultPreset, which now has `false`, the biomes in `BorderBiomes` cover 7.8 % of the world instead of 9.3 %, and about 1.5 % of the map has another biome.

**2026-12-26 — Snow, deepslate and still water**

- **`BetterSnowFall: true` works again,** as in OTG 1.12: 1 to 8 layers of snow, deeper where it is colder, and snow that falls through leaves onto the ground below. It always laid a single layer, and none under trees. The temperature now drops with height for this setting, so mountains of milder biomes (`BiomeTemperature` from 0.15 to about 0.4) get snow and ice, at the same height at which Minecraft lets it snow. Distant Horizons shows the same. Biomes with `Registry(minecraft:freeze_top_layer,TOP_LAYER_MODIFICATION)` keep Minecraft's single layer. Nothing changes with `BetterSnowFall: false`.
- **A world with `MinY: 0` or higher has no deepslate.** Specks of it reached up to Y 8, also in presets made before deepslate existed. Ores that only name `minecraft:stone` now fill these layers too. In new chunks of existing worlds, the specks end at the chunk border.
- **`ReplacedBlocks: (minecraft:deepslate,...)` changes the terrain on its own.** It only did so if the same list also replaced the `StoneBlock` of the biome.
- **Water around objects stays still.** Walls, fences, stairs and panes that connect after they are placed woke the water next to them, which then washed torches, pressure plates and plants off objects under water. Generation now only wakes water and lava that has air beside or below it, or meets another fluid. Springs and waterfalls flow as before, and so do lakes, also when an object of the next chunk cuts them open.

**2026-12-26 — Presets from 1.12**

- **Old block names give the block that OTG 1.12 placed.** Many names were unknown and left holes (`HUGE_MUSHROOM_1`, `STONE_SLAB2`, `CAKE_BLOCK`, `TRAP_DOOR`, `STAINED_GLASS`, `SAPLING`, `CONCRETE`, ...). Others gave another state: `PUMPKIN` was not carved, bone blocks, trapdoors, levers and anvils faced the wrong way, flowing water and lava were all sources, `SNOW:3` was one layer too low, beds and banners had the wrong colour, wall skulls stood on the floor. OTG now uses Minecraft's own conversion table, with the defaults and data rules read out of 1.12.2, for numbers, for names with data and for 1.12 names in upper case. Ids like `minecraft:pumpkin` stay today's block, so newer presets and DefaultPreset load as before.
  - Stairs: a name without data still faces north, a number (`53`) now faces east.
  - Data that 1.12 refused (`59:9`) is reported and skipped; OTG placed the default state.
  - Skulls and heads keep their place on the wall and their rotation when an NBT file gives the kind. Banners and beds with a 1.12 name take their colour from it; one with a name of today keeps its own. This also holds for `RandomBlock` in BO4 objects, which ignored the file.
  - A dot separates id and data too, as in 1.12: `86.0` is `86:0`, `35.14` red wool.
  - BO4Data files keep the blocks they were exported with. Export them again to get the right ones.
- **`InheritMobsBiomeName` only adds mobs the biome does not name itself,** as in OTG 1.12 and 1.16. A biome with its own entry for a mob got the inherited one as well, so the mob was too common and its own weight and group size could not lower it. DefaultPreset does not change: its biomes have no mobs of their own.

### Release: 0.7

---

**2026-12-26 — Objects, snow and water level**

- **Trees, plants, ores and objects see what was placed before them,** as in OTG 1.12 and 1.16. They only saw the bare terrain. Islands made of objects over the void had no trees, and no `Ore()` above Y 63. In ordinary worlds trees no longer grow under the crowns of others, so dense forests are a little thinner. BO4 structures are still placed by the bare terrain.
- **`WaterBlock: minecraft:air`** no longer stops the world. Every structure that asked for the height of a place below the water level failed, and its chunk never finished.
- **Snow lies in cold biomes again** if they have no `Registry(minecraft:freeze_top_layer,TOP_LAYER_MODIFICATION)`: on the ground, on trees and on objects. OTG's own snow only accepted honey, soul sand and mud. Each chunk is covered after its own trees, so snow no longer keeps the next chunk from getting trees.
- **Villages in a preset with low land stand on the ground.** Structures took Y 63 for the surface of the water, whatever the `WaterLevelMax` of the preset said, and stood in the air. Caves of the legacy and vanilla carvers filled with water up to there. In a preset with `WaterLevelMax` below -54 and no aquifers, the lava at the bottom of those caves goes down with it. Presets with `WaterLevelMax: 63` stay the same, and so does the snow line of all presets.
- **`DisableOreGen: true` keeps all ores out:** deepslate and copper ores, nether gold ore, ancient debris and the ores of other mods as well. OTG only knew the eight old ore blocks. What counts is the block tag `#minecraft:ores`, and `#c:ores` for other mods.
- **Red sandstone lies under red sand again,** as in OTG 1.12: the block is `RedSandstoneBlock`, which did nothing until now. This also holds for the layers of `SurfaceAndGroundControl` and for `Iceberg`.
- **`UseWorldWaterLevel: true` takes `WaterBlock`, `IceBlock` and `CooledLavaBlock` from the DimensionPreset too,** as up to 1.16, not only the levels. A biome that needs its own blocks sets `UseWorldWaterLevel: false` and its own levels. Loading a preset no longer writes the levels of the DimensionPreset into the biome files.
- **Small biomes get their own trees, ores and objects again.** A chunk is decorated by the biome in its middle, at block 8, 8, as in OTG 1.12. Since 1.16 OTG had asked a coarser map, which often missed isle and border biomes about one chunk wide. In new worlds 2 to 5 % of the chunks change, all of them at the edge of a biome.

### Release: 0.6

---

**2026-12-25 — The in-game editor packs presets**

- **Pack Presets into a Jar** in the editor hub, or **Pack** in the two Manage screens, makes the same jars as WorldPacker, from any mix of your DimensionPresets and WorldPresets. It fills in the details, can write missing versions without touching the rest of the file, notices presets that changed without a higher version, and puts the jar into `PresetJars/` in the OTG folder.
- **WorldPacker and the editor** follow the same rules; one shared list of cases tests both. WorldPacker now also reads configs with old Mac line ends, and refuses jar versions with a number above 2147483647, configs and language files above 1 MB, other files above 512 MB, and language files with a `null`.
- **Saving in the editor** keeps the permissions of the config file. A read-only config is no longer replaced on Linux: saving it fails, and the file stays as it is.

### Release: 0.5

---

**2026-12-25 — Presets as jars**

- **Drop a preset jar into `mods/`, or `plugins/` on Paper**, and OTG unpacks its DimensionPresets and WorldPresets at the next start. OTG looks into every jar that depends on it, and unpacks its own presets with the same code. Jars inside other jars are not searched.
- **WorldPacker** makes such a jar from any mix of DimensionPreset folders and WorldPreset files: one jar for Fabric, NeoForge and Paper. It is a single program for Windows, Linux and macOS, needs no installation, and is part of each release. Source in `tools/worldpacker`, instructions in `docs/getting-started/sharing-a-preset.md`.
- **Versions:** each preset is updated on its own. A newer `MajorVersion` or `MinorVersion` replaces the installed files, as OTG already did for DefaultPreset. The same or an older version writes nothing. After a new `MajorVersion`, the log warns that new chunks in existing worlds can look different from the old ones.
- **WorldPresets can have a version too:** `MajorVersion` and `MinorVersion` in the YAML. A WorldPreset without one belongs to the player, and no jar replaces it. `Default.yaml` and `Example 4.yaml` have a version now. Copies from 0.4 have none and are replaced when DefaultPreset is updated, as before.
- **A WorldPreset whose overworld preset is not installed** is not offered any more, and the log says what is missing. Creating a world with it stopped the server.
- **A damaged jar changes nothing.** All files are extracted before the first installed one is replaced, and an interrupted update is repeated at the next start. Two jars with the same preset give a warning, and the newer version is used.

**2026-12-25 — Quick stops on Paper**

- **Paper:** a server that was stopped soon after its start no longer floods the log with "zip file closed". Minecraft still searched the positions of the strongholds after Paper had closed the plugin jar, and OTG then needed a class it had not loaded yet; it now loads its remaining classes when it is disabled.

### Release: 0.4

---

**2026-12-25 — Chunks generate faster**

- **The same worlds, bit for bit.** Terrain, ores, objects and structures of new chunks stay as they were.
- **Noise columns** are cheaper to compute: each octave runs over the whole column at once, and the noise that chooses between the two volatilities is skipped where `VolatilityWeight1` is above 1, as in nearly all biomes.
- **Terrain noise:** all threads of a dimension share one cache of finished noise columns, at most 8 MB. Each thread had a small one of its own, so every column was computed six to eight times. Those caches also kept a deleted dimension in memory until the server stopped; the shared one goes with its dimension.
- **`Ore()`** tests each block of a blob once, not once for each of the overlapping spheres.
- **Block shapes:** plain blocks, ores and logs are no longer asked how they connect to their neighbours. They never do.
- **BO2/BO3/BO4 objects** that are already loaded are found without a lock, so threads that decorate in parallel (C2ME) do not wait for each other.

### Release: 0.3

---

**2026-12-25 — Deleting a dimension unloads it for other mods too**

- **`/otg dimension delete`** on Fabric and NeoForge now fires the unload event of the level, as a server stop does. Mods that keep data per level, such as Distant Horizons, went on working on the deleted dimension until the server stopped.

**2026-12-25 — OTG draws its own distant terrain for Distant Horizons**

- **Fabric and NeoForge, with Distant Horizons 3.5.0:** far terrain of OTG dimensions now comes from OTG. Distant Horizons cannot read OTG's noise, so its fast path drew water without any land until the slow chunk pass arrived. Shape, ground blocks, `SurfaceAndGroundControl`, the water level and water block of each biome, ice and snow come from the code that makes real chunks. The finest level of detail is still made by Distant Horizons from chunks, with all structures and caves.
- **Forests are not bald:** each biome decorates a small flat world once, with its trees, BO2/BO3 objects, boulders and vanilla features, and that sample is repeated over the distance. Single trees therefore stand elsewhere than in the real chunks. Structures and cave entrances only appear in the finest level.
- **Nothing in the world changes:** real chunks, structure positions and saved data stay the same. If Distant Horizons changes its API or drawing fails, OTG logs one warning, and Distant Horizons draws that dimension by itself as before.
- **`DistantHorizonsTerrain`** in `OTG.ini`, `true` by default, switches it off.
- **Distant terrain that is already stored is not drawn again.** Distant Horizons only asks for what is missing, so areas that were seen before this update stay sea until its data is deleted, on the server and on every client. `docs/getting-started/installation.md` lists the files.
- **Other mods and the samples:** they are taken on threads of their own, for which the real level has no chunks and no structures. A mod that looks for a village around a tree finds none there and never waits for the server.

**2026-12-25 — Surface generators and `Tree()` are safe for several threads**

- **Mesa, iceberg and layered surfaces and `Tree()`** set themselves up on first use, and a second thread could use them half ready: a chunk could then get blocks without `ReplacedBlocks`, wrong clay bands or no trees. Chunks that were generated correctly do not change.
- **Clay bands of a mesa** belong to the seed now. In one session with several worlds, the later ones had the bands of the first.

### Release: 0.2

---

**2026-12-25 — Stairs in old BO2/BO3/BO4 files face the right way**

- **Stairs written without data** (`BRICK_STAIRS`) face north again, as in 1.12. OTG read them as `BRICK_STAIRS:0`, which faces east, so single flights of stairs in old structures were turned by 90 degrees. Only new chunks change.

**2026-12-25 — BO4 structures survive Distant Horizons**

- **Chunks that are generated and thrown away**, such as the distant terrain of Distant Horizons, used up the BO4 structures of the area, so the real chunks had none later. They now have a structure cache of their own, which reads the structures of the world, changes nothing in it and is never saved. Distant terrain still shows BO4 structures. In places the world has not reached yet they are a preview, and the real structures can stand elsewhere. Structures that are already lost in an existing world do not come back.

**2026-12-24 — `/otg export` finds the WorldEdit selection again**

- **Fabric and NeoForge:** WorldEdit renamed the method that OTG used, so the command found no selection. OTG now finds it by its types, not by its name.
- **Messages:** the command says when WorldEdit is not installed, and when OTG cannot read the selection. Before, both were reported as "no selection".

**2026-12-24 — Options without effect removed**

- **`DecorationBoundsCheck`** (`PopulationBoundsCheck` in old presets) is gone from the preset config. It had no effect. Presets that still have the line load as before, and OTG drops it when it rewrites the file (`SettingsMode` other than `WriteDisable`).
- **The flag `-t` of `/otg export`** is gone. It had no effect: the contents of chests, signs and spawners are always exported. A command that still has it exports nothing and says so.

**2026-12-24 — Settings that had no effect work again**

OTG read these settings and ignored them. They now do what they did in the last version in which they worked, on Fabric, NeoForge and Paper.

- **`FrozenOcean` and `OceanFreezingTemperature`:** the ocean freezes where the coast cuts into a biome that is at most as warm as the limit, as in 1.12. `FrozenOcean: false` puts `DefaultColdOceanBiome` where `DefaultFrozenOceanBiome` would be. New chunks of presets with `FrozenOcean: true`, such as DefaultPreset, get more frozen ocean at cold coasts. In DefaultPreset that is about 0.3 % of the map, always in place of another ocean.
- **`StrongholdDistance`, `StrongholdSpread`, `StrongholdCount`** and the `...Spacing` and `...Separation` settings of all other vanilla structures, so far applied to villages only. Defaults are the values of vanilla. `StrongholdSpacing` and `StrongholdSeparation` stay without effect. If a preset has values of its own, new chunks of an existing world place structures by them. Strongholds then get new positions, so `/locate` and eyes of ender can point into generated chunks where there is none.
- **`DesertPyramidSpacing`** was written with the value of `DesertPyramidSeparation` when OTG rewrote a preset. That is fixed, but a rewritten preset can still hold `8` for both. OTG logs a warning then and keeps vanilla's placement; set the spacing back to `32`.
- **`OreVeinsEnabled`:** switches vanilla's large copper and iron veins on and off. Together with `NoiseCaveVeinsEnabled` they now also generate with `UseModernCaves: false`, so presets with legacy caves and both settings `true` get them in new chunks. DefaultPreset and reBundled had the veins before, so their ore counts stay the same.
- **`FogDensity`, `ParticleType` and `ParticleProbability`** of a biome. In DefaultPreset that shows in Dripstone Caves (dripping water), Lush Caves (spores) and Deep Dark (sculk particles, thicker fog), also in chunks that exist already.
- **`PortalMob`:** the mob that spawns at a portal. The default is still the zombified piglin.
- **`FixedSpawnPoint`, `SpawnPointX/Y/Z`, `SpawnPointAngle`:** the spawn point of a new world. Existing worlds keep theirs.
- **`Sapling()`** of a biome: trees and BO2/BO3 objects grow from saplings, mushrooms and bamboo shoots.
- **`CreateDragonFight`:** the whole dragon fight of vanilla, in the End slot and in every other OTG dimension with `DimensionType: OTG`. The exit portal of the fight leads to the respawn point, every other End portal in an OTG dimension to The End. An existing world whose preset has `CreateDragonFight: true` gets the dragon and the exit portal at 0, 0 at the next visit, but no pillars in chunks that exist already.
- **`Seed` of a dimension in a WorldPreset:** OTG's biomes, terrain, caves and resources of that dimension come from this seed, vanilla structures, features, ore veins and aquifers from the world seed. It is stored when the world is created. Existing worlds keep generating from the world seed, and OTG logs a warning if their YAML has a `Seed`. An older version of OTG drops the stored seed when it saves the world, so do not go back to one.
- **`/otg dimension create`:** the dimension generates from the random seed that the command prints, in the same way. Dimensions created earlier keep generating from the world seed, and `/otg dimension info` now shows that seed for them. Also fixed: a world with a created dimension did not start again after a restart ("Failed to load datapacks"); such worlds are repaired at the start.
- **`RespawnInDimension` and the exit portal:** only a player who died respawns in the dimension; the exit portal of a dragon fight leads out.
- **Example WorldPreset:** `Example 4.yaml` no longer sets the game rule `SpawnChunkRadius`, which Minecraft does not have any more and which logged two warnings per start.
- **Still without effect:** `LegacyCarversEnabled`, `AquifersEnabled`. The docs say what to use instead.

**2026-12-24 — DefaultPreset looks like the vanilla overworld**

- **DefaultPreset was rebalanced against vanilla 26.4.1** (four seeds, 8192 × 8192 blocks each, and decorated worlds side by side). Only values of the preset changed, no code. `MinorVersion` is 30, so extracted copies are updated.
- **Lowlands no longer drown.** Each biome now has its own `PeakFactor` and a low `ValleyFactor`; before, the continental noise moved every biome by up to 33 blocks both ways, and plains and savanna stood in lakes without a beach.
- **No more fields of dirt and stone cones.** `Jaggedness` is 0 in lowland biomes, hills and forests, their `BiomeVolatility` is lower, and `RoughnessMaskFloor` is 1.0. Peaks, windswept hills and Shattered Savanna keep their ridges.
- **More sea and smaller continents:** `OldLandRarity: false`, `LandRarity: 67`, `LandSize: 2`, `LandFuzzy: 5`. The sea floor is at vanilla's depth instead of near bedrock.
- **Rivers are as wide as vanilla's and hold water** (`RiverSize: 2`, lower river beds). They no longer cut gorges through hills and mountains: a lowland biome takes the river's course there (`RiverBiome`), so a river ends in a valley, and banks are less steep.
- **Mountains form ranges:** meadows, groves, slopes, peaks and forested hills are in a group of their own, `MountainBiomes`. The peaks are members of that group.
- **Biome patches vary in size**, sizes and rarities follow vanilla's shares, and the small dots of forest and hills in plains are larger and rarer.
- **Existing DefaultPreset worlds:** new chunks do not match the old ones, because the biome map and the heights change for every seed.

**2026-12-24 — Cleanup of the repository and the docs**

- **Removed code that nothing uses:** nine classes, among them `BiomeConfigWriter`, `FifoMap` and `SettingsSchemaGenerator`, and about 40 methods. Worlds, configs and commands do not change.
- **Removed the terrain snapshot and benchmark CLI** in `common/common-test`. The module now only holds the fixtures of the JUnit tests.
- **Removed working notes and leftovers:** old plans and benchmark results in `docs/`, the dead code audit, disabled Gradle files, the 1.21 biome tag generator in `tags/` and the issue templates of the Forge and Spigot versions.
- **Example WorldPresets:** `Example 1` to `3` are gone and `Example 4` only uses `DefaultPreset`. They named presets that are not shipped, which logged errors at every start. An existing install keeps its old copies in `WorldPresets/`; delete them there.
- **Removed 13 block tags of the Fabric mod** in `tags/blocks`, a folder that Minecraft has not read since 1.21.
- **Docs checked against the code of 26.4:** versions, jar names, Paper, commands, editor and settings. Settings that OTG reads but does not use now say so. The site is deployed from the branch `26.4`.

**2026-12-24 — Exit portals can be lit again**

- **Fixed: the portal that OTG builds at the destination was one block too low.** Its fill was 2x2 instead of 2x3 with the default settings, so once it went out its frame was below `PortalMinHeight` and could not be lit again. The fill now has the height `PortalMinHeight`, on Fabric, NeoForge and Paper. `PortalMinHeight: 2` gives a fill of 2x2, as before.
- **At the top of the world** the exit is placed lower if its frame would not fit below the height limit.
- **Existing exit portals** are not rebuilt and keep working in both directions. One that goes out has to be built one block higher before it can be lit.

**2026-12-24 — Names of the release jars**

- **The jars are now called `unofficial-otg-neoforge-fabric-<minecraft version>-<version>.jar`** (Fabric and NeoForge) and `unofficial-otg-paper-<minecraft version>-<version>.jar`, for example `unofficial-otg-neoforge-fabric-26.4.1-0.1.jar`. Before, they were `otg-<version>.jar` and `otg-paper-<version>.jar`. When you update, delete the old jar from `mods/` or `plugins/`.

**2026-12-24 — Zombified piglins at OTG portals on Paper**

- **OTG portals in the Paper plugin spawn zombified piglins, as in the mod.** The plugin used to cancel them. The mod's portal block inherits the spawning from vanilla's, and on Paper the fill is vanilla's block, so chance, difficulty, game rules, the `Natural` setting of the dimension and the portal cooldown of a new piglin are the same without code of OTG's own. Other plugins see a `CreatureSpawnEvent` with reason `NETHER_PORTAL`.

**2026-12-24 — OTG portals on Paper**

- **New: portals between OTG dimensions work in the Paper plugin, with a vanilla client.** Frame, ignition, destination, linking and the exit portal follow the mod and use its code. The fill is `minecraft:nether_portal`; `PortalColor` is not visible.
- **Destination:** in the mod the colour of the portal block says where a portal leads. The plugin keeps a record per portal in `otg_paper_portals.json` in the world folder (level, position, size, frame blocks, dimension). A record is only used while the blocks still match it: it is checked before every use and every 20 ticks in loaded chunks, and a portal that is no longer whole is removed.
- **Nether portals are left alone.** OTG cancels `EntityPortalEnterEvent` for its own portals only and keeps them out of vanilla's search for a return portal. Obsidian frame: a click with the ignition item makes an OTG portal if a dimension uses obsidian, any other fire makes a Nether portal.
- **Frame blocks that change their state** (grass under snow, a redstone lamp) do not break a portal. Vanilla's portal block looks for obsidian when a block of its frame changes, so while the frame is whole OTG tells only the other neighbours about the new state. Redstone and other updates that reach a frame block, and all blocks beside a portal, work as usual. The listener for `BlockPhysicsEvent` is registered only while a portal has such a frame.
- **Other plugins** can cancel or redirect ignition and travel through the usual Bukkit events; the list is in `docs/getting-started/paper.md`.
- **Worlds from the mod:** the ids `otg:otg_portal_<color>` are read as `minecraft:nether_portal` when a chunk loads, without being entries of the block registry, and the portals keep their destination through the mod's list in `otg_world_data.json`. On the way back to the mod they are Nether portals and have to be lit again.
- **Not as in the mod:** a dimension that does not exist is not created, the portal does not light.
- **For the mods nothing changes.** The shared code now separates finding a frame from lighting it, and choosing a place for the exit from registering it.

**2026-12-24 — OTG as a Paper plugin**

- **New: `otg-paper-<version>.jar`, a plugin for Paper 26.4.1 (build 88 or newer).** It generates OTG worlds and dimensions with the same code and presets as the mod; players join with a vanilla client. `./gradlew build` and the release workflow put it next to the Fabric and NeoForge jar. Setup and limits: `docs/getting-started/paper.md`.
- **How it works:** a plugin has no mixins and no hook in the registry load. The bootstrapper registers the `otg:otg` generator and biome source before the built-in registries freeze. At the first scan of the datapacks OTG loads private copies of the world registries, runs the mods' registration on them and writes the entries it added (biomes, dimension types, timelines, noise settings, world presets) to a datapack, which Paper then loads. Biome tags are added in Paper's tag events, at startup and on `/reload`.
- **Not in the plugin:** creating or deleting dimensions while the server runs (the commands say so), the editor and preview, biome colours that need OTG on the client.
- **GameRules:** Paper keeps them per world and saves them itself, so OTG writes a preset's rules into the world once and later changes with `/gamerule` stay. A world that comes from the mod, for the first time or again, brings the rules the mod stored in `otg_world_data.json`; the level remembers which version of them it has seen.
- **`VillageSpacing` on Paper:** the structure state cannot be subclassed there, so the exclusion zones of other structure sets are rebuilt to point at the preset's village grid. A mod-style placement type with its own exclusion logic would still see vanilla's grid.
- **Decoration on Paper** goes through `addVanillaDecorations`: block populators of other plugins still run after it, and Paper's configurable feature seeds apply. Paper's `fix-missing-tree-snow` option has no effect on OTG biomes, as OTG places its own snow.
- **Structure data at shutdown:** Paper disables plugins before it stops generating chunks. OTG saves the structure data once more after all levels are closed, so a BO4 structure that was started in between is completed after the restart.
- **For the mods nothing changes.** The shared code reaches private or changed Minecraft members through `shared.platform.GameInternals` and `PlatformChunkGenerator`, which `platforms/paper` replaces with its own versions.
- **Measured** (seed 12345, 1024 chunks, DefaultPreset): Fabric and Paper have identical biomes and structure starts, and 0.034 % of the blocks differ, all in decoration that depends on the order in which neighbouring chunks are decorated. The Fabric jars from before and after this change differ by 0.030 % for the same reason. With a preset full of custom objects, the same Fabric jar run twice differs by 0.073 %, and Fabric and Paper by 0.066 %. Pregenerating 65,536 chunks on 8 worker threads finished without a failed chunk or an exception.

### Release: 0.1

---

**2026-12-24 — Version numbering and release builds**

- **The version is now 0.1** (was 0.8.0-dev1): releases for Minecraft 26.4 are numbered on their own, starting at 0.1. The mod reports the same number in game.
- **GitHub Actions builds this branch.** A push to `26.4` replaces the `dev-26.4` pre-release; a tag `26.4-<version>` publishes a release with the notes from `.github/release-notes/<tag>.md` and fails if the tag does not match `gradle.properties`.

**2026-12-24 — Lakes flow into ravines that cut them**

- **Fixed: lake, river and sea water stood as a vertical wall where a ravine cut it.** Terrain water is placed by OTG's terrain fill and only moves if it is marked for post-processing. Noise caves marked the terrain fluid beside the blocks they left dry; the vanilla carvers (the ravine, `NoiseCaveVanillaCarvers`, modded carvers) did not. Both now record what they carved and share one marking pass, which runs after the last carver.
- **Fixed: the same at chunk borders, for carvers and noise caves.** The marking only saw blocks of its own chunk. When a chunk is decorated, the first stage at which its neighbours' terrain is guaranteed to exist, it now also marks its own fluid beside a dry carved block of a direct neighbour. It reads only the four direct neighbours and writes only its own chunk. Air counts as carved when it lies between the neighbour column's `WaterLevelMin` and `WaterLevelMax`, where the terrain fill leaves none, so water that meets a biome with another water level stays as it was.
- The carved shape and the aquifer's fluids do not change. A ravine the aquifer leaves dry is still dry when it is carved; the water beside it now runs down its walls.
- **Existing worlds:** only chunks generated from now on. Water in finished chunks still stands until a block update reaches it, also beside a new chunk.
- **Measured** on a headless NeoForge 26.4.1 server, reBundled, seed 6987069000685363364, water sources beside or above air with neither a fluid tick nor a mark, after ticking: ravine at -6281 63 3469 79 before, 0 after (3 of them open only across a chunk border); ravine at -6190 62 3800 67 before, 0 after. With decoration off, 588 chunks that had not ticked yet were block for block identical to the previous build.

**2026-12-21 — `MinDistance` for BO3 objects**

- **New BO3 setting `MinDistance`** (blocks, default `0` = off): the minimum distance between two placements of the same BO3, measured between their origins. `CustomObject()` rolls `Rarity` in every chunk independently, so a preset had no way to keep copies of one object apart; six identical huts within 260 x 200 blocks were reported.
- **How it works:** no saved state. The world is divided per object into square cells of `2 * gap - 1` chunks, where `gap = (MinDistance + 14) / 16 + 1` chunks; in each cell one candidate chunk is picked from the world seed, the object's name (case-insensitive) and the cell, inside the first `gap` chunks of the cell on each axis. The object can only spawn in its candidate chunks. Two candidate chunks are at least `gap` chunks apart on one axis, so any two columns in them are at least `MinDistance` blocks apart, whatever order the chunks generate in.
- **In a candidate chunk** the object is placed once at most during the chunk's decoration, whichever resources name it: `CustomObject(Hut,Hut)`, a second resource line with the same object and a mix of `CustomObject()` and `Tree()` all share the one placement. The decoration area of the chunk remembers the objects placed this way; that is local to one decoration of one chunk, not saved and not shared between threads. The attempts themselves are unchanged: `CustomObject()` uses the BO3's `Frequency`, `Rarity`, height range and checks, and `Tree()` uses the frequency and chance of its own line and ignores the BO3's `Frequency` and `Rarity`, as it always did. In a chunk that is not a candidate, `CustomObject()` draws nothing from the chunk's random for this object.
- **Where it applies:** the `CustomObject()` and `Tree()` resources only. Every other way a BO3 gets into the world ignores it: `Sapling()`, `CustomStructure()` starts and the branches of a structure, `BO3AtSpawn`, and the `/otg spawn` commands. BO2 and BO4 have no such setting; BO4 keeps `BO3Group` for spacing.
- **It lowers density:** `MinDistance: 200` leaves one candidate chunk per 27 x 27 chunks (432 x 432 blocks), and the attempt there can still fail. With `CustomObject()`, raise the BO3's `Rarity` towards 100 and let `MinDistance` set the density; an object with `Rarity: 3` and `MinDistance: 200` practically never appears. Two different objects are not kept apart from each other.
- **Measured** on a headless Fabric 26.4.1 server, a copy of the reBundled preset with every Wayhouse hut at `Rarity: 100`, seed -7368194302500908788, 96 x 96 forceloaded chunks around 0,0, huts counted by their villager at the object's origin: without `MinDistance` 1638 huts of 7 kinds, smallest distance between two of one kind 1.0 to 8.1 blocks; with `MinDistance: 48` on every hut 39 huts of the same 7 kinds, smallest distance 74.6 to 91.0 blocks for the five kinds with more than one hut.
- With `MinDistance: 0` or without the setting, placements and the chunk random after them are unchanged (test fingerprints of 128 x 128 chunks taken on the previous commit, for `CustomObject()` with `randomY` and `surface` and for `Tree()`).

**2026-12-21 — `ForceLandAtSpawn` keeps 0,0 on land**

- **Fixed: `ForceLandAtSpawn: true` did not keep the biome at 0,0 on land.** The land layer set the land bit of the origin cell, but the layer that fuzzes the coast (`AddIslandsLayer`, run at every depth below `LandSize + LandFuzzy`) clears a land cell with an ocean cell on a diagonal one time in five, the origin included. With the flag on, that layer now leaves the origin cell alone once it is land. Both `OldLandRarity` formulas go through the same code.
- **The origin cell also always gets a biome group.** Land without a group generates as the default ocean. With `OldGroupRarity: true` the group roll can miss at every depth (the rarities of a depth are compared against 100 per group), so the origin could stay without a group; with the flag on, the last depth that has groups now picks one of its groups by rarity for the origin cell when the roll missed. With `OldGroupRarity: false` the roll at the last group depth cannot miss, and this part never acts.
- Only the origin cell is forced; the land around it is what the unchanged layers grow from that cell, the same as on a seed where the origin cell survived before. An isle, border or river biome can still be placed on it.
- With `ForceLandAtSpawn: false` nothing changes. The flag is on by default, and DefaultPreset ships with it on, so this reaches DefaultPreset worlds and every preset that does not set the flag.
- **The area around 0,0 can change on some seeds, also where 0,0 was already land.** The coast layer could clear the origin at one depth and a later pass could turn it back into land; the biome at 0,0 was then land before, but the land around it grew from a different history than it does now.
- **Measured** with the layer sampler on a Biome Bundle port with open sea (`GenerationDepth: 13`, `LandSize: 2`, `LandFuzzy: 4`, `LandRarity: 99`, `OldLandRarity: true`), 32 x 32 km around 0,0, seeds -7368194302500908788, 1, 4242, 9001, 123456789:
  - Flag off: identical to the previous build on all five seeds.
  - Flag on: seeds 1, 4242 and 9001 are identical. On -7368194302500908788 the biome at 0,0 goes from Deep Ocean to a land biome and 33.5 km² change, all within 5.6 km of 0,0; on 123456789 from Ocean to a land biome and 81.2 km² change, all within 7.7 km. A land cell of this preset is 8 km wide.
  - DefaultPreset (flag on), 8 x 8 km, the same five seeds plus 77, 2024, -5: six seeds are identical. On 123456789 the biome at 0,0 goes from Frozen Ocean to Snowy Taiga and 0.14 km² change, within 620 blocks of 0,0. On 2024 the biome at 0,0 is Grove before and after, and 7.66 km² change, within 3.2 km.
- **Existing worlds** with the flag on, on a seed where the area around 0,0 changes (whether 0,0 was sea or land), get the new layout in chunks generated from now on, so chunk borders show there.

**2026-12-20 — Ancient cities in DefaultPreset**

- **New biome setting `SurfaceDepthReference`** (`SolidSurface`, default, or `Vanilla`; `UndergroundBiomePlacement: Climate` only). With `Vanilla`, `MinSurfaceDepth`/`MaxSurfaceDepth` are measured on vanilla's depth parameter, as vanilla's biome source computes it: the Y gradient (1.5 at Y -64 to -1.5 at Y 320) plus vanilla's `overworld/offset` for the column, built from the same seeded climate noises as the climate limits (`IClimateSampler.offset`). Such a biome is still never placed at or above OTG's solid surface. Each biome competes with "no underground biome" at its own depth; where a `Vanilla` and a `SolidSurface` biome both beat it, they are compared at vanilla's depth, as vanilla compares its cave biomes. With `NoiseCaveAquifers: Vanilla`, the aquifer's deep dark exclusion reads vanilla's depth too when the preset's deep dark (`VanillaBiome: minecraft:deep_dark`) uses it, so that deep dark stays dry: in a 160×160 window around an ancient city (seed 12345, Y -54..-10) the exclusion on the solid surface left 109442 water and 32641 lava blocks, on vanilla's depth 5 and 0 (vanilla in the same window with OTG's climate seed: 82 and 23). Presets that do not set it place exactly as before.
- **Fixed: DefaultPreset had about a third of vanilla's ancient cities.** Ancient cities start at Y -27 and need Deep Dark there. DefaultPreset's Deep Dark box is vanilla's (erosion -1..-0.375, depth 1.1), but it was measured from OTG's solid surface; vanilla's low erosion comes with high terrain, OTG's does not, so Deep Dark rarely reached city height. Other numbers in the same box cannot fix it: with the erosion inside the box, a depth box starting at `Dmin` wins from `Dmin/2` when `Dmin < 1` (96 blocks gave Deep Dark from 48 blocks down, up to Y 22, with erosion leaking to -0.25) and from `(1 + Dmin)/2` otherwise, so thresholds between 64 and 128 blocks do not exist; a box starting at 128 blocks still gave 0.58 % at Y -27 and 2.19 % at Y -40. `DeepDark.bc` now keeps vanilla's box and sets `SurfaceDepthReference: Vanilla`. Seed -7368194302500908788, 37×37 grid over 4.6 km, share of Deep Dark at Y 20 / 0 / -20 / -27 / -40 / -50 / -60: 0.00 / 0.22 / 1.02 / 1.83 / 4.09 / 7.30 / 8.91 %; vanilla with OTG's climate seed (`obfuscateSeed` of the world seed) 0.00 / 0.22 / 1.02 / 1.83 / 4.09 / 7.30 / 8.77 %, point for point the same positions (213 of 213 at Y -28, 352 of 353 at Y -40 on a 73×73 grid over 13.8 km). Ancient cities in a 13.8 km square, seeds -7368194302500908788 / 12345 / 42: 55 / 65 / 35 (vanilla on the same world seeds 60 / 47 / 36, vanilla with OTG's climate seed 60 / 55 / 35). Lush and Dripstone Caves change only where vanilla puts Deep Dark instead of them. `MinorVersion` 27 → 28.

**2026-12-21 — World spawn on land**

- **Fixed: a new world could spawn the player in the sea.** Vanilla starts its spawn search at `ChunkGenerator.getOrigin`, which OTG left at chunk 0,0, and gives up after 11×11 chunks of water. OTG 1.12 spawned outside the preset's oceans. The OTG generator now returns the closest chunk to 0,0 whose biomes all lie outside the preset's oceans, searched in the spiral of vanilla's biome search up to 2048 blocks (1.12's range). Vanilla's own search then picks the block, as before.
  - **Ocean biomes:** the ten `Default…OceanBiome` settings, plus every isle biome whose hosts are all ocean biomes, at any depth (Biome Bundle: 24 biomes, among them Ocean Island, the Ocean Rocks family and Mushroom Island). Biomes in a biome group and underground biomes never count. 1.12 also excluded an isle with an ocean host among its land hosts, which in Biome Bundle took inland biomes such as TemperatePlainsMeadow and MountainSteps.
  - **The whole chunk is checked,** together with the ring of one biome cell around it that its block biomes are zoomed from. Vanilla takes the first dry column of the chunk from its corner, and next to the closest land cell that column was often a sandbank still in the ocean biome.
  - **Cells are classified by the surface biome layer,** not by the 3D biome at sea level: under a raised ocean isle that would be an underground biome, which never counts as ocean. The layer alone also skips the terrain-height estimate per cell.
  - **When it runs:** vanilla asks for the origin when a new world sets its spawn, and hands it to the structure state, where `minecraft:dimension_origin` placement generates its structure in the origin chunk (vanilla recomputes its own origin from the seed on every start; no vanilla structure set uses this placement). OTG gives the structure state the origin lazily, so the search runs when a new world sets its spawn, or when a datapack's `dimension_origin` structure set first asks, never just because an existing world starts. The result is cached per generator. A `dimension_origin` structure in a world created before this fix now generates at the new origin, as it would in vanilla, if its chunk is not generated yet.
  - The search first collects the biome source's possible biomes, because that is where OTG's biome source maps its ids to biomes. The ocean biomes are compared by key, because a preset reload builds new holders for the same biomes.
- **Measured** on fresh Fabric worlds against the build without the fix, spawn biome read from `level.dat` and the region file:
  - Biome Bundle with `LandRarity: 60` and `ForceLandAtSpawn: false`, seeds 1–20: 4 spawns in Ocean or Deep Ocean before and 1 on Ocean Forest Island. After: none. The five spawns move to land 45 to 434 blocks from 0,0 (Stone Beach, Desert Beach, a rocky river bank), and the other 15 are unchanged.
  - DefaultPreset, seeds 1–10: all spawns unchanged. In one seed the search starts at chunk 1,2 instead of 0,0 and vanilla still picks the same block.
  - Biome Bundle as shipped (`ForceLandAtSpawn: true`, `LandRarity: 99`), seeds 1–40, with the first build of this fix: chunk 0,0 is land in all of them, and all 40 spawns are unchanged.
  - Cost: the search takes 24 ms median (246 ms max) on the Biome Bundle variant, 21 ms median on DefaultPreset, four servers booting in parallel. Restarting an existing world does not search.

**2026-12-20 — `VillageSpacing` / `VillageSeparation` are honoured**

- **Fixed: the preset's village spacing was ignored.** Every OTG dimension used vanilla's `minecraft:villages` grid (34/8) whatever `VillageSpacing`/`VillageSeparation` said. The chunk generator now builds its structure state from a lookup in which that set's `random_spread` placement carries the preset's values, rebuilt through its codec so salt, frequency and exclusion zone are kept. Other sets keep clear of villages through holders resolved against the shared registry: vanilla's exclusion zones (pillager outposts), mod placement types with a tag or list of sets to avoid (Repurposed Structures, Moogs Voyager), and chains of them (Towns and Towers: towers keep clear of towns, towns of villages). All of these checks go through the dimension's `ChunkGeneratorStructureState.hasStructureChunkInRange`, so OTG dimensions use a subclass of the state that answers it with the dimension's own village set; every reader that asks the state sees the preset's grid without being rebuilt. A mod that reads the shared registry's village placement and tests chunks itself, without the state, still sees vanilla's grid; none in the 26.4 production modpack does. The shared registry is left alone, so vanilla and other dimensions are unaffected. Invalid values (separation < 0, spacing <= separation, spacing > 4096) and a villages set that is not `random_spread` are logged and leave vanilla's placement.
- **Default `VillageSpacing` is now 34** (vanilla 26.4). A preset without the key generates as before (DefaultPreset uses `WriteDisable`). A preset in `WriteAll`/`WriteWithoutComments` that an earlier 26.4 build loaded already has `VillageSpacing: 32` written by the old default, and now gets 32: a different village grid in new chunks of existing worlds.
- The other `*Spacing`/`*Separation` settings are still not applied.
- Biome Bundle 1.12 had `VillageDistance: 64` (a 64-chunk grid, 8 chunks apart, the same formula as `random_spread`), its 26.4 port says `VillageSpacing: 32`, and the generator used 34: about 3.5 times as many villages as 1.12. Seed -7368194302500908788, 8x8 km, `/locate` at every grid candidate: 3.03 villages/km² before, 0.86 with `VillageSpacing: 64` and this build (1.12 model on the same biome map: 0.85; vanilla 26.4.1: 0.46).

**2026-12-20 — OTG biomes in tags that include OTG's tags**

- **Fixed: structures of other mods did not generate in OTG worlds.** A tag that includes another tag (`#mvs:is_overworld` listing `#minecraft:is_overworld`, a mod's structure tag listing `#minecraft:is_forest`) is flattened into a plain list when the datapacks load, before OTG adds its biomes to the vanilla and `c:` tags, so OTG biomes reached it only through a `VanillaBiome:` counterpart and `/locate structure` found those structures far away or not at all. OTG now keeps the biome tag files as they were read and, after adding its biomes, rebuilds them with the vanilla tag loader; every tag of another namespace that includes one of OTG's tags, at any depth, gets the OTG biomes, as if its datapack listed them. Includes, optional references and NeoForge's `remove` entries resolve as at load, and the tags are still applied once. `minecraft:` and `c:` tags are left as OTG sets them: vanilla's `has_structure/*` tags include `#is_overworld`, `#is_forest` and others, and following those would put OTG biomes into strongholds, mineshafts or fortresses that their biome or world structure settings switch off. Biome Bundle Extended with Moog's Voyager Structures, Dungeons and Taverns and Structory (NeoForge, same seed): the nearest `mvs:windmill` went from 5283 to 543 blocks, `nova_structures:creeping_crypt` from 9283 to 800, `structory:abandoned_chapel` from none to 1268, and four fresh 7x7 chunk areas got starts of all four located structures instead of none. `minecraft:stronghold`, `mineshaft`, `mineshaft_mesa`, `pillager_outpost` and `shipwreck` are found at the same places as before. Tag binding takes about 80–150 ms instead of 35–160 ms.

**2026-12-20 — Vanilla's cave entrances (`NoiseCaveVanillaEvaluation`)**

- **New preset setting `NoiseCaveVanillaEvaluation`** (default `false`; presets without it generate as before). With `true`, noise caves are evaluated as vanilla 26.4.1 does:
  - **Entrances per corner.** The entrance zone and the entrance term `min(density, 5 × entrances)` are chosen at each lattice corner and interpolated with the underground term, instead of per block. The corners above the surface pull the term below zero under it where an entrance tunnel comes close, which is where vanilla's cave entrances come from. With `NoiseCaveAquifers: None`, columns under terrain water keep the per-block evaluation, so the setting opens no dry hole under the water.
  - **Noodle caves per block,** combined from their separately interpolated sub-noises (toggle, thickness, two ridges), as vanilla's are, and joined after the rest is scaled to vanilla's final density (`squeeze(0.64 × caves)`), so the aquifer and a beardifier see them at vanilla's strength (scaled along with the rest they had about a third of it; what is carved does not change). Interpolating the finished noodle value from the corners made the tunnels thinner and rarer, since `max(|a|, |b|)` of interpolated ridges is never above the interpolated `max(|a|, |b|)`.
  - **Height query.** The base column that structures are placed on (`getBaseColumn`, behind `getFirstFreeHeight`: jigsaw structures, `/locate`, structure starts) holds the noise caves, filled by the aquifer with `NoiseCaveAquifers: Vanilla`, as vanilla's column holds its final density; carvers and structures stay out of it, as in vanilla. It uses the preset's cave scales, not an underground biome's `Cave…Scale`, and without the aquifer it takes the sea level for a column's water level; DefaultPreset is affected by neither.
  - **Villages fill the caves under them.** `beard_thin` structures (villages, pillager outposts) join the final density the caves are carved from, by vanilla's beardifier formula, but only its positive part, which keeps cave blocks below a piece's floor. The negative part would cut the ground above the floors a second time, after OTG's fill kernel: around 28 villages and 8 outposts it lowered 3.8 % of the columns within 12 blocks of a piece and left less ground above the floors than vanilla has. The positive part alone fills as many cave mouths and lowers 9 of those 168636 columns. These structures stay in the terrain fill and out of the height query, as in vanilla.
  - Off by default: per-corner evaluation lowers the surface of presets whose terrain density rises steeply within a cell, as measured earlier on Biome Bundle and Dregora.
- **DefaultPreset turns it on.** `MinorVersion` 26 → 27. Seed 12345, the same 20 windows of 100 chunks against a cave-free twin, 95 % bootstrap over windows. Openings go from 258 to 406/km² (vanilla 476, p 0.46) and small ones from 154 to 272 (vanilla 335). Opened land goes from 1.84 % to 3.74 % (vanilla 4.60 %, p 0.46). Unchanged surface goes from 97.0 % to 92.5 % (vanilla 87.6 %, still different, p 0.01). The open share below the surface, Y -64..0 / 0..48 / 48+, goes from 7.98 / 9.44 / 4.19 % to 8.38 / 9.96 / 4.98 % (vanilla 8.28 / 9.29 / 6.34 %, no band significantly different). Per-corner entrances alone reached 270/km², with the noodle caves 412/km²; the beard of villages fills two openings next to houses.
- **Villages and pillager outposts.** 28 villages and 8 outposts at the same positions in every OTG variant (21 and 5 in vanilla). Rigid pieces standing over three or more blocks of air under three or more of their floor columns: vanilla 10 of 918 (1.1 %), before 27 of 1483 (1.8 %), per-corner entrances without the cave-aware height query 35 of 1483 (2.4 %), with it 20 of 1478 (1.35 %), with the noodle caves as well 26 of 1472 (1.8 %), with the beard of `beard_thin` structures 9 of 1472 (0.6 %); villages with a hanging piece go from 14 of 28 to 7 (vanilla 6 of 21). The cave-free twin has none, so every one of them stands over a cave. The ground around the pieces and their floors is otherwise unchanged.
- **Cost:** one height query costs about six times as much (`getBaseColumn` 169 → 1040 JFR samples over 2304 chunks and 72 `locate` calls, 3.4 % of all), and `/locate structure` takes 0.267 s on average instead of 0.135 s (vanilla 0.467 s). Terrain generation shows no measurable change (`buildTerrainNow` 13929 and 13449 samples, `carveWithNoise` 5720 and 5561), so the per-block noodle sampling does not show. Near villages the `beard_thin` term takes 1.9 % of the samples instead of 1.35 % for the existing beardifier alone (2304 chunks and 72 `locate` calls).
- **Setting off:** Biome Bundle, Traveler's Dream, Dregora, and DefaultPreset with the setting `false`, generated with this build and with the previous one, differ no more than two runs of the previous build do. The differences are decoration order (ores, sculk, leaves, Dregora's snow).

**2026-12-20 — Editor screens on small windows**

- **Fixed: editor screens were cut off or covered their own widgets below about 550 GUI units of width.** Every screen now fits 427x240 GUI units (the default 854x480 window at GUI scale 2) and larger:
  - Hub: the two Manage buttons sat to the right of the preset arrows, off screen, and Preview World covered Back. The buttons now share the 290-unit card column, and Preview World and Back share the bottom row.
  - Property grids (World Settings, Biome Editor, Group Settings): the category tabs ran off the right edge, so tabs such as Caves & Ravines, Dimensions and Game Rules could not be reached. Tabs first tighten their padding and then wrap onto more rows. The name column shrinks before the value box does; in the Biome Editor the value boxes were zero wide. Long names and enum values are cut with an ellipsis, and the empty strip under the rows is gone.
  - Biome Editor: Browse BO3 and Resources sat under Back, which then took no clicks. The bottom buttons wrap onto a second row when they do not fit.
  - Group Settings: the override grid got 65 units next to the list and the group panel. When there is no room for all three, the group panel and the grid share the space, with an Overrides / Group button to switch; wide screens are unchanged.
  - "Unsaved" markers in World Settings, Biome Editor and Group Settings overlapped Back at every size; messages in the Biome Editor drew on top of each other.
  - WorldPreset editor: the Overworld, Nether and End slots and an expanded custom dimension ran under Save/Revert. On short screens they use tighter rows and put the four portal fields in two columns; + Add Dimension sits in the bottom row.
  - Manage screens and both wizards: details and summary lines ran off the right edge; they are cut to fit, and the preset list narrows on small screens.
  - Preview World: the side panel ran past the bottom and its size buttons cut their labels ("6x16"). Terrain/Full and Load BO/Clear share rows, and the title shows before a preview exists.
  - Game rule names no longer run into the default/true/false column.
- **Fixed: at 320x240 GUI units, the smallest the game lays out (a 640x480 window at GUI scale 2), some editor controls could not be reached.** The Biome Editor's bottom bar took five rows and left its property grid no rows at all; Group Settings ran its group panel past the right edge and left the override values no width; the WorldPreset editor's content sat under its wrapped tabs, + Add Dimension covered Revert and Back, and the generator settings field and the "false" game rule column ran off screen. When the property grid has no room beside the biome list, the Biome Editor shows one at a time, with a Properties / Biomes button, and picking a biome opens its properties. The Group Settings list narrows to keep the group panel beside it, and the override grid takes the whole width when it would not fit beside the list. WorldPreset tab content starts below the tab rows, the bottom buttons narrow to share their row with + Add, and fields and game rule names give way to stay on screen.
- **Fixed: grass tops were invisible in Terrain 3D and the Preview World for biomes with a fixed `GrassColor` or `FoliageColor`** (Badlands in DefaultPreset showed only the sides of its terrain). The preview passed the biome colour on without alpha, and its view is drawn with premultiplied alpha, so those faces came out transparent. The colour is now opaque, as the game's own blended biome colours are.
- **Fixed: the Biome Editor threw away unsaved changes whenever its screen was rebuilt.** It read the biome file again on every rebuild, so a resize or a return from Terrain 3D reset edited values, and changes made in the Resource Queue Editor were lost as soon as Done brought you back (the count went back to its old value). The biome is now read only when one is selected, as World Settings already did. Resource changes now count as unsaved: they show the "Unsaved" marker and stop a switch to another biome, New and Clone until they are saved, as edited values already did. Cancel in the Resource Queue Editor discards deleted and edited lines too; it used to change the editor's own entries in place, so Save wrote a deletion the user had cancelled. Deleting a biome also drops its resource changes; when no biome took its place, the editor stayed "Unsaved" and refused every switch until Back → Discard.
- **Fixed: Save in the Biome Editor could write another group's overrides into the biome after a search.** The editor kept the selected biome as a row number of the filtered list, so typing in the search box made the same row point at another biome: Save resolved group overrides for that biome's groups and wrote them into the file of the biome on screen, and Terrain 3D showed its name. The editor now keeps the selected biome by its file, and the search text survives a rebuild of the screen (it came back empty over a still filtered list).
- **Fixed: Back and Escape left the Biome Editor, World Settings and Group Settings without a word about unsaved changes.** They now ask "Discard unsaved changes?" first, as the WorldPreset editor already did; Keep editing returns to the screen with the changes in place. Escape in the Resources list and in Browse BO3's biome selection dialog opened the title screen (or closed the GUI in a world) and dropped the Biome Editor with its unsaved changes; it now returns to the screen below, as Cancel does.
- **Fixed: custom dimensions past the bottom of the WorldPreset editor's Dimensions tab could not be reached.** The cards were laid out one under another with no scrolling, so a second card at 427x240, or enough cards at any size, ran under the bottom buttons. The tab now scrolls with the mouse wheel and shows a scroll bar; a control shows only while it is wholly on screen, and + Add Dimension scrolls to the new card.
- **Fixed: Save in the Biome Editor wrote none of the user's edits in a preset with group overrides.** With any override set in Group Settings, Save passed the biome's values through the override resolver, which copied them without the mark that a value was changed, and only marked values are written; the file kept its old values and only those set by an override changed. The copies now keep that mark.
- **Fixed: Group Settings dropped a group's override edits when another group was selected.** Save stored the overrides of the group shown at that moment only, and selecting a group reloaded the grid from the stored overrides, so edits to the previous group were lost without a warning, and its "Unsaved" marker went with them. The grid's edits are now kept when another group is selected or created, and they count as unsaved until Save.
- **Fixed: a list override with Merge added its items to the biome again on every Biome Editor Save** (`…, X, X`). The merge started from the value read from the `.bc`, which already held what the last Save merged in. It now adds only the items the list lacks.
- **Fixed: after Save, the Biome Editor showed the user's value where a group override had written its own.** The grid now shows the values in the file, and the status line names the edited properties an override replaced and the group that did it, e.g. `Saved! Group override replaced BiomeColor (Hot)`. The override still wins.

**2026-12-20 — Noise caves meet the terrain by vanilla's rule**

- **Removed: OTG's own near-surface cave suppression.** Since 2026-02 noise caves got `+0.5 × t²` added within `NoiseCaveSurfaceSuppressionRange` blocks under the column top, except in random "breakthrough" regions, and from 2026-10 entrance tunnels came through on a constant ramp (`NoiseCaveSurfaceEntranceGradient`). Neither OTG 1.12 nor upstream has noise caves; none of this is vanilla. The settings `NoiseCaveSurfaceSuppressionRange`, `NoiseCaveSurfaceBreakthroughChance`, `NoiseCaveSurfaceBreakthroughScale` and `NoiseCaveSurfaceEntranceGradient` are gone; a preset that still has them loads, and the lines are ignored.
- **Changed: noise caves follow vanilla 26.4.1's overworld formula against OTG's real terrain density.** OTG's terrain density divided by 128 is in the units of vanilla's terrain density (`sloped_cheese`): OTG's 3D terrain noise is the legacy octave sum over 512, vanilla's `base_3d_noise` the same sum over 65536. With that density at each block, only entrance tunnels and noodle caves carve where it is below 1.5625; deeper, cheese caves are damped by `clamp(1.5 - 0.64 × density, 0, 0.5)` and every cave type carves. Noodle caves are now joined after the pillars, as in vanilla, so they also pass through pillar areas. The underground term (damped cheese, spaghetti, pillars) is combined at each corner of vanilla's 4×8×4 lattice, with the damping of that corner's own terrain density, and interpolated, and the noodle caves join it per block, as vanilla does, so below the entrance-only zone the caves and their pillars are vanilla's. The bottom slide now blends the damped cheese as a whole, as vanilla's does. Which zone a block is in, and the entrance term `min(density, 5 × entrances)`, are decided per block from the terrain density the fill interpolated: vanilla interpolates them too, and where a preset's terrain density rises faster than vanilla's, the entrance-only zone is thinner than one lattice cell and that would have sunk the surface (most of a Biome Bundle window by 4 to 8 blocks). Blocks above OTG's noise surface (structure foundations raised by the fill) are not carved. With noise caves off no cave is carved and the corner sampling is skipped. One difference with noise caves off: with `NoiseCaveBeardifier`, a `beard_box` or `encapsulate` structure within 30 blocks of the surface now clears the rock around it as it does deeper, since the old suppression no longer raises the density there.
- **Effect, measured headless (100-chunk windows against a cave-free twin of the same seed and window; 95 % intervals by bootstrap over windows):** DefaultPreset (seed 12345, 20 windows) 319 → 258 openings/km², opened land 4.2 % → 1.8 %, unchanged surface 84.4 % → 97.0 %; the open share below the surface stays within 1 point. Vanilla 26.4.1 (seed 12345, 16 windows of 196 chunks) has 476/km² (337–654), 4.6 % and 87.6 %, and the same open share as DefaultPreset from Y -64 to 48. The gap in openings comes from the entrance term being evaluated per block: the same windows with vanilla's per-corner evaluation give 435/km², 4.3 % and 87.7 %, but that sinks the surface of presets with steep terrain density (Biome Bundle 97.5 % → 65.6 % unchanged surface). Biome Bundle (9 windows) gets 12 → 173 openings/km² and 0.02 % → 1.7 % opened land; `NoiseCaveFinalDensityOffset: 0.05` with `NoiseCaveCheeseOffset: 0.15` brings both back to before (25/km², 0.12 %) with the cave space of before. Dregora (8 windows) and Traveler's Dream (7 windows) show no significant change. The cave step takes about 40 % fewer CPU samples than before.
- **Fixed:** a cave scale of 0 (`NoiseCaveSpaghetti2DScale`, `NoiseCaveSpaghetti3DScale`, `NoiseCaveNoodleScale`, `NoiseCavePillarScale`, and an underground biome's `Cave…Scale`) turns that cave type off. Before, the scaled density was 0 everywhere, so any negative `NoiseCaveFinalDensityOffset` carved every block, and without the old suppression that now included the top of the terrain. For `NoiseCaveSpaghetti3DScale` that means 3D spaghetti tunnels and entrances; the 2D spaghetti caves stay, without the 3D roughness added to them.
- **Changed: `NoiseCaveSpaghetti3DScale` no longer scales the cheese caves.** It also multiplied the vertical frequency of the cheese noise; that is now vanilla's fixed 0.667, so a scale other than 1 changes only the spaghetti caves. DefaultPreset, Biome Bundle, Dregora and Traveler's Dream, and their underground biomes, all use 1, so their worlds do not change.
- **Fixed:** with `NoiseCaveAquifers: None`, a column whose top is below Y 0 under water now counts as under water; the chunk buffer's column height never reports below 0.
- **DefaultPreset** drops the four settings. `MinorVersion` 25 → 26.

**2026-12-20 — Dry biomes**

- **Fixed: it rained in every OTG biome without a `VanillaBiome`.** 26.4 took precipitation only from the vanilla counterpart, and the game's default for a new biome is to precipitate, so deserts, badlands and savannas of presets without `VanillaBiome` (Biome Bundle, Traveler's Dream, Dregora, DefaultPreset's Hell) had rain, snow layers from the weather, lightning and rain putting out fire. A biome without a counterpart and with `BiomeWetness` 0 (at most 0.0001) now has no precipitation, as in OTG 1.12 (`setRainDisabled`) and 1.16.4 (`RainType.NONE`). Like 1.16.4, and unlike 1.12, this holds for cold biomes too: 1.12 still let a biome with `BiomeTemperature` at most 0.15 snow, so a 1.12 preset whose cold biomes have `BiomeWetness` 0 needs a non-zero value to keep its snowfall. OTG's own snow and ice pass at generation still goes by `BiomeTemperature` alone, as in 1.12; only a biome that adds vanilla's `minecraft:freeze_top_layer` gets no snow layers from it, since vanilla's `shouldSnow` asks for precipitation. A biome with a `VanillaBiome` keeps the counterpart's precipitation, as documented. The `BiomeWetness` description says so. New test `BiomePrecipitationTest` (platforms/shared) builds DefaultPreset's Hell and Sky through `BiomeFactory`.

**2026-12-20 — Title screen editor button**

- **Fixed: the "OTG Editor" title-screen button hung below the bottom edge and covered the copyright line.** It sat at a fixed offset under the Options/Quit row, which 26.4 lays out lower. It now joins the row of small icon buttons (friends, language, accessibility and whatever the loader or other mods add there), and that row is centred again; if the row is missing or there is no free room beside it, the button goes to the top-right corner.

**2026-12-20 — Rotated objects**

- **Fixed: blocks in rotated custom objects faced the wrong way in rotations 1 and 3.** A BO3, BO2 or BO4 turns its coordinates counterclockwise (north to west) for each rotation step, as in OTG 1.12, but 26.4 turned the blocks clockwise (north to east), a mistake inherited from the upstream 1.20.1 Fabric port (1.12 and upstream 1.16.4/1.20.1 Forge turn both the same way). Rotation 2 cancelled out; in rotations 1 and 3 every block with a direction stood 180° off: stairs climbed the wrong way, doors and beds were reversed, wall torches, ladders, vines and signs hung away from their wall, fences, walls and panes connected to the wrong side, rails pointed backwards. Blocks now turn with their coordinates through vanilla's block rotation, which covers stairs, doors, fences, walls, vines, logs, rails, torches, signs and banners, beds, chests, buttons, panes, mushroom blocks, multi-face blocks and redstone wire; side names in a rotated `BlockCheck` (`north=true`) turn the same way. The unused `BO4BlockFunction.rotate` no longer swaps rotations 1 and 3 to make up for the old block turn. Presets need no change: Biome Bundle, Traveler's Dream and Dregora were made for 1.12's rotation, so their rotated objects and branches now look as they did there.
- **Fixed: vines and other blocks that depend on the block above or below them came out depending on the order an object wrote its blocks.** OTG gives every block it writes the shape its neighbours call for (panes, fences, walls connect), but it did so as each block was written, so a vine written before the block above it lost its top (`up=true`), a vine hanging from the vine above lost that face, and a dripstone written before the one below it became a tip; a block written later only re-shaped its horizontal neighbours, and only when its own shape changed. OTG 1.12 drew a vine's top from the finished block above. The shapes of everything OTG writes while decorating a chunk (objects, structures, resources, snow and ice) are now computed once all of it is written, from the top down, and a block whose shape changes re-shapes its neighbours above, below and beside it, and theirs in turn, until nothing changes (a dripstone column written as tips comes out base, frustum, tip). A vine kept by nothing but its top stays, as before; a vine top with nothing above it is removed in every write order. `/otg spawn` still shapes each block as it is written.
- **Fixed: BO4 branch collision used mirrored bounding boxes in rotations 1 and 3.** The collision check turned a branch's box clockwise while its blocks are placed counterclockwise, so an asymmetric branch was tested on the opposite side of its chunk; the same in OTG 1.12. The box now turns with the blocks, which can change which branches of a rotated BO4 structure spawn. Structures plotted before the update keep their branches. Entities a BO4 inherits through `InheritBO3Rotation` now turn the same way as its inherited branches (the inherited blocks are still not turned, as in 1.12).

**2026-12-20 — Grass and foliage colour patches**

- **Fixed: `GrassColorControl`/`FoliageColorControl` and OTG 1.12's `GrassColor2`/`FoliageColor2` were read and never applied.** In 26.4 a biome reaches the client through registry sync, which holds one fixed grass and foliage colour. The server now sends each OTG biome's colour rule to clients that have OTG when they join, and the client applies it to grass and leaves through the biome info noise (seed 2345, scale 0.0225), the noise 1.12 and vanilla's swamp grass use. Each setting keeps the meaning of the version it comes from:
  - `GrassColor2`/`FoliageColor2` (1.12): noise below -0.1 gives `GrassColor`/`FoliageColor`, any other noise the second colour. An unset first colour is the second one, as in 1.12. 26.4 does not read `GrassColorIsMultiplier`; it already treats `GrassColor` as a fixed colour, which is 1.12's behaviour with the multiplier off.
  - `GrassColorControl`/`FoliageColorControl` (1.16): the first layer in the written order whose maximum noise is not below the noise; above every layer the biome's normal colour. This is upstream 1.16.4's rule, including its float comparison at a layer's exact limit.
  - A biome that writes both uses the 1.12 setting, as 26.4 did when it read `GrassColor2` into the control setting.
- **Fixed: saving a biome turned `GrassColor2`/`FoliageColor2` into `GrassColorControl`/`FoliageColorControl`.** On every start the biome file came back with `GrassColorControl: <colour>, -0.1`, so from then on it was read with 1.16.4's meaning, which puts the second colour on the other side of the noise. The 1.12 settings are now written back as written, under their own names.
- A client without OTG, a server without OTG, or a biome without such a setting keeps vanilla's colour. The channel is optional, so a missing packet neither kicks nor crashes. The payload starts with a format version; a client that gets another version or a payload it cannot read keeps vanilla's colours and stays connected. If a later loader moves the foliage resolver, leaves keep vanilla's colour and the client still starts.
- Build: the Fabric production jar packs the Fabric client source set, and `verifyMergedJar` fails when an entrypoint in `fabric.mod.json` or a mixin or mixin plugin in any mixin config is not in the jar. `./gradlew verifyJar -Pjar=<file>` runs the same check on any jar.

**2026-12-20 — Entity() and mob names**

- **Fixed: `Entity()` in BO3/BO4 objects placed only monsters.** Every other entity was created and dropped, so villages had no villagers, iron golems, animals, armour stands or item frames. Every entity type is placed now, with its NBT file and its passengers, following OTG 1.12's rules:
  - Mobs are made persistent and take the name tag, as in 1.12 and upstream 1.16.4, so they do not despawn.
  - Entities without NBT get the game's spawn setup and a random facing, as before.
  - Entities from an NBT file keep the file's rotation and do not get the spawn setup, as in 1.12. The setup would roll age and equipment again; 1.16.4 ran it on these too.
  - Other entities (armour stands, item frames, minecarts) are added as their NBT describes them, as in 1.12; 1.16.4 dropped them.
  - Entities and their passengers stand in the middle of their block, as in 1.12. 1.16.4 and 26.4 put them on its corner, inside the walls around them.
  - An entity is refused inside a solid block, and water animals (fish, squid, dolphins) and guardians are refused outside water, as in 1.12. Monsters used to be refused outside any liquid whenever they could breathe under water, which in 26.4 covers every undead mob, so zombies and skeletons placed in air never appeared.
  - An entity outside the chunks being decorated is left out, as in 1.12, instead of failing the chunk.
  - An NBT file without a position (every 1.12 file) gets the `Entity()` position, so item frames and paintings no longer fail with "Block-attached entity at invalid position". An item frame without `Facing` hangs on its south side, as in 1.12. A `UUID` in the file is dropped, so every copy of the object keeps its entity.
  - OTG reads entity NBT in 26.4's format. Files from 1.12 or 1.16 (`HandItems`, `ArmorItems`, `Count`, numeric professions) lose what 26.4 no longer reads and have to be converted with the preset.
  - An entity from an NBT file turns with a rotated object, one quarter turn counterclockwise per rotation step like the object's blocks: item frames and paintings hang on the turned side of their block, and armour stands and mobs face the turned direction of their file's `Rotation` (1.16.4 did not turn them). Entities without NBT keep their random facing. **Presets written for OTG 1.12 have to be updated:** 1.12 added a half turn (180°) to every entity's NBT facing, also in an unrotated object, and 26.4 does not, so a 1.12 file has to carry that half turn itself (`Rotation` plus 180°, a hanging entity's `Facing` on the opposite side), or its armour stands and frames face the other way than in 1.12.
- **Fixed: `Entity()` follow-ups.** `/otg spawn` places the entities of a large object again: only world generation leaves out entities outside the chunks being decorated, while the command works on the live level and dropped entities more than one chunk away without a word. A passenger id in an entity's NBT is resolved like the `Entity()` name, so 1.12-style ids (`Skeleton`) ride again; an unknown one is logged once and left out, where the game dropped it silently. When the block refuses an entity, the rest of its group is not built and logged one by one.
- **Fixed: a broken `Entity()` stopped world generation.** An entity name without a namespace that OTG's name table does not know (`Entity(0,1,0,NotAMob,1)`) threw out of the object's loading. An entity `.txt` file that does not parse as NBT threw out of chunk generation; upstream 1.16.4 skipped that entity. Each is now logged once, with the `Entity()` line or the file, the entity is skipped, and generation goes on. The name stays as written.
- **Fixed: current mob ids were turned into 1.12 ids.** OTG's table of old mob names maps names to their 1.12 ids, and it ran on every name, so `minecraft:vindicator` and `minecraft:evoker` became `vindication_illager` and `evocation_illager`, ids the game no longer has. The mob was missing from the biome's spawns, or from the object, and the id was saved back in its 1.12 form. Wherever OTG reads a mob name (`SpawnMonsters` and the other spawn lists, `Entity()`), the game's id as written now comes first and the table only after it. Old names that led to a real entity before still lead to it; no old name was added. The table also listed `zombie_pigman` as `minecraft:zombie_piglin`, an id that never existed; that row is back to its upstream 1.16.4 form. A name that resolves to nothing is logged as written, and the files keep it as written.

**2026-12-20 — Vanilla trees after `/otg exportbo4data`**

- **Fixed: `Tree()` entries naming vanilla trees placed nothing after `/otg exportbo4data` until the server restarted.** The export unloads all loaded custom objects after each structure, and that also dropped the built-in tree objects (`Tree`, `BigTree`, `Birch`, `Acacia` …). They are only added when the GlobalObjects folder is indexed, and the folder index survives the unload, so they never came back and every such line logged "Could not find BO2/BO3". The unload now adds them back. Inherited from 1.12 and 1.16.4. `/otg flushcache` and the developer-mode reload were not affected: they drop the folder index too, so the next lookup re-indexes and re-adds the trees.

**2026-12-20 — `/locate biome` under Climate placement**

- **Fixed: `/locate biome` froze the server when the biome was rare or missing.** With `UndergroundBiomePlacement: Climate`, every position the search sampled asked for the solid surface height for the underground depth check, and each answer built a full OTG terrain noise column, even when the searched biome was a surface biome. The search runs on the server thread; a search for a biome that is not within the 6400-block radius took 60–109 s in Traveler's Dream and 79 s in DefaultPreset, past the 60 s watchdog of a default server. The search now skips the depth check at positions whose surface biome is not searched for and that cannot resolve to a searched underground biome whatever the surface height, and keeps vanilla's search order, so it returns the same position and biome as before. The same searches now take 1.5–1.8 s and 0.4 s. Biomes of generated chunks and the answer of `getNoiseBiome` do not change.
- **Changed: stronghold rings skip the same depth check where the answer cannot depend on it.** The 128 rings search a 57×57 quart square each at Y 0 through `findBiomeHorizontal`, and the server thread waits for them (`/locate structure`, eyes of ender, structure starts); 97.5% of that time went into the solid surface estimate. A position whose match does not depend on the surface height, whichever way, is no longer estimated, and only the positions the random draw keeps are resolved in full, so the chosen ring positions stay the same (checked on three seeds each in Traveler's Dream and DefaultPreset). The ring calculation in Traveler's Dream takes about 40% less time. DefaultPreset gains about 10%: `#stronghold_biased_to` leaves out Deep Dark, oceans, rivers, beaches and swamps, and under most columns at Y 0 Deep Dark or an accepted cave biome can still win at some possible surface height, so the answer does depend on it there.

**2026-12-20 — DefaultPreset biomes against vanilla 26.4.1**

- **New test `DefaultPresetVanillaBiomesTest`** (platforms/shared): every biome of the game's overworld multi-noise list must have a DefaultPreset biome (by `VanillaBiome`) that the game can place. Surface biomes have to come from the real biome layers and cave biomes from the underground resolver, checked as two separate sets. It samples a fixed list of world seeds, each passed through `BiomeManager.obfuscateSeed` as in game, over 16384 blocks square per seed, and stops as soon as every biome has been found; one seed alone misses rare biomes too often to be a stable check. The list comes from the Minecraft version on the classpath, so a Minecraft update that adds an overworld biome fails the build until DefaultPreset places it. The preset folder is a declared input of the test task, so editing a .bc reruns the test; its path stays out of the build cache key, so another checkout reuses the result. `-PotgResourcesDir=<dir>` (relative to the repository root, or absolute) runs it against another copy of the presets.
- **Removed: DefaultPreset biomes that never generated.** Swamp Hills, Modified Jungle and Modified Jungle Edge (pre-1.18 variants in no biome group, isle or border list; Modified Jungle Edge only bordered Modified Jungle) and Deep Warm Ocean (unused since `DefaultDeepWarmOceanBiome` is `Warm Ocean`, as vanilla has no deep warm ocean) are deleted, together with their mentions in `BorderBiomes` and `NotBorderNear` lists. The biome layout is identical cell for cell (world seeds 3, 7 and 404, 16384 blocks square each). `MinorVersion` 24 → 25.
- **Changed: DefaultPreset biome rarities and sizes follow vanilla 26.4.1.** After the fix below, 17 of the 52 surface biomes still covered less than half or more than twice their vanilla area (same measurement: 20 world seeds, tuned on 30 others). Too common: Cherry Grove 9.6×, Mangrove Swamp 4.4×, Windswept Hills 4×, Windswept Gravelly Hills 3.4×, Old Growth Pine Taiga 2.9×, Desert 2.6×, Swamp 2.3×. Too rare: Old Growth Birch Forest 0.1×, Windswept Forest 0.13×, Bamboo Jungle 0.22×, Sparse Jungle 0.24×, Snowy Taiga 0.25×, Old Growth Spruce Taiga 0.29×, Frozen Peaks 0.29×, Snowy Beach 0.38×, Ice Spikes 0.41×, Frozen River 0.45×. Changed with existing settings:
  - `BiomeRarity` of 29 group biomes.
  - Wooded Mountains joins ColdBiomes, Frozen Peaks joins IceBiomes, Wooded Badlands Plateau joins MesaBiomes and Jungle Edge joins JungleBiomes; Wooded Badlands Plateau keeps its isle placement too. Mangrove Swamp moves from NormalBiomes to HotBiomes, where vanilla's savanna and desert neighbours are drawn; OTG rivers still cut through its patches, so its neighbours are river 60 %, Beach 14 %, savanna 5 % and desert 3 % (vanilla: savanna 18 %, desert 15 %).
  - Desert no longer borders Badlands and Jungle Edge no longer borders Jungle (`BiomeIsBorder` emptied). As borders they laid a thin ring around every Badlands region and every eroded or wooded isle in it (79 % of Badlands' border was Desert, vanilla 26 %), and around every Jungle (66 % of its border was Jungle Edge, vanilla 2 %). Badlands patches grow from 0.10 to 0.42 times vanilla's area-weighted size; Badlands now borders mostly river, Wooded Badlands and Eroded Badlands, and Jungle borders Jungle Edge in 13 % of its border.
  - Group rarities: MesaBiomes 8 → 10, JungleBiomes 10 → 22, Mega TaigaBiomes 12 → 6, IceBiomes 25 → 35.
  - `BiomeRarity` Desert 46, Jungle Edge 50, Wooded Badlands Plateau 18 within their groups.
  - Isle rarities of Snowy Mountains, Gravelly Mountains, Frozen Peaks, Pale Garden and Wooded Badlands Plateau retuned.
  - `BiomeSize` Mangrove Swamp and Swamp 4 → 2, Desert 4 → 3. Their patches were a fifth of vanilla's area-weighted size (Mangrove 0.10 km², vanilla 0.51) and are now 0.8–0.9 times vanilla's; Desert 0.46 → 0.73 times.
  - Stone Shore and Snowy Beach no longer border Mangrove Swamp, which Beach borders instead, as in vanilla.
  - Stone Shore follows: with mountains and hills at their vanilla share it takes 20 % of the land side of the coast (31 % after the fix below, vanilla 17.3 %), 0.86 times its vanilla share.

  Now every surface biome is within 0.5–2 times its vanilla share (lowest Savanna Plateau 0.61, highest Flower Forest 1.95), and the mean |log2(share / vanilla share)| drops from 0.89 to 0.30 (1.11 before the fix below). Single worlds vary more: on 10 other seeds Badlands reached 2.4 times its vanilla share. Biome placement is still OTG's random layer stack, not vanilla's climate map, so neighbours differ from vanilla: deep oceans are 7 times vanilla's patch size (Deep Ocean fills the whole interior of every ocean), Savanna Plateau and Pale Garden patches are a fifth and a third of vanilla's, and warm ocean meets snowy or frozen biomes in 4.5 % of its borders (never in vanilla), because ocean temperature and land climate are separate noises. Terrain settings are unchanged, but a different rarity changes the random draw of every biome group and biome cell: **about 90 % of the land cells of a seed get a different biome** (60–71 % of all cells), so an existing DefaultPreset world gets seams wherever new chunks meet old ones. `MinorVersion` 23 → 24.
- **Fixed: DefaultPreset ocean temperatures, Mushroom Fields, Stone Shore and four rare biomes against vanilla 26.4.1.** Measured headless with the real biome layers on 20 world seeds, 16384 blocks square each, with the seed passed through `BiomeManager.obfuscateSeed` as in game, against vanilla's own multi-noise layout of the same area. The settings were tuned on 30 other seeds. Changed, with existing preset settings only:
  - `OceanBiomeSize` 1 → 4. The ocean temperature regions were 6–11 times vanilla's area-weighted size (warm seas of about 18 km² against 1.6 km²), so across the 20 worlds warm ocean covered 0–18 % of the map and cold ocean up to 21 %. They are now 1.1–1.4 times vanilla's size, and warm ocean covers 0.4–5.4 % of a world (vanilla 0.2–4.2 %).
  - `WarmOceanThreshold` 0.36 → 0.40, `LukewarmOceanThreshold` 0.18 → 0.145, `ColdOceanThreshold` -0.06 → -0.13, `FrozenOceanThreshold` -0.32 → -0.355. Every ocean variant is now at 0.66–1.27 times its vanilla share (warm ocean 1.59 → 1.27, frozen ocean 1.47 → 1.10, plain ocean 0.79 → 1.02).
  - Mushroom Fields is an isle in Deep Ocean only, at `BiomeSizeWhenIsle` 4 and `BiomeRarityWhenIsle` 80 (was Ocean and Deep Ocean, size 5, rarity 1), and Deep Ocean starts one depth earlier (`BiomeSizeWhenIsle` 4 → 3) so the isle finds it. The islands now border deep oceans (92 %, vanilla 97 %), not shallow and warm water. Share 0.49 → 1.41 times vanilla. Islands are 0.08 km² area-weighted, against vanilla's 0.14 km²: OTG cannot place a larger isle inside the deep ocean.
  - Stone Shore also borders coasts next to hills, plateaus, birch and dark forests and taiga, which Beach leaves to it, at `BiomeSizeWhenBorder` 8 → 7. Beach no longer borders Stone Shore, so the stone shore meets the sea instead of sitting behind a strip of beach. It takes 31 % of the land side of the coast (11.9 % before, vanilla 17.3 %).
  - `BiomeRarityWhenIsle` raised for Frozen Peaks 80 → 100 (0.01 → 0.29 times vanilla), Eroded Badlands 90 → 99 (0.15 → 0.89), Pale Garden 95 → 99 (0.34 → 1.08) and Wooded Badlands Plateau 99 → 100.

  The ocean temperature map of every seed is redrawn, so existing DefaultPreset worlds get seams in their oceans where old and new chunks meet. `MinorVersion` 22 → 23.
- **Deep Dark inherits its mobs from vanilla `deep_dark`**, like every other DefaultPreset biome. Vanilla spawns nothing there, so nothing changes in game.

**2026-12-20 — Resource fixes**

- **Fixed: `Fossil()` never spawned.** `FossilResource` declared its own `rarity` field, which hid the one `FrequencyResourceBase` checks, so every attempt saw rarity 0 and was skipped (the same mistake is in upstream 1.20.1; 1.16.4 left fossils unimplemented). The inherited field is set now, and rarity is read as a percentage as in OTG 1.12 (`Fossil(1.156)` from a 1.12 preset no longer fails as a non-integer). No other resource hides an inherited field. The one-argument 1.12 form `Fossil(Rarity)` places its fossil 15–24 blocks below the surface, as 1.12 did, instead of below a fixed Y of 30–60, which put fossils 40 blocks deeper under desert mountains; it is written back in its one-argument form.
- **Fixed: block lists matched the wrong states.** In a source list (`SourceBlocks`, `BlockCheck`, a resource's source blocks) a block id without properties matched only the block's default state, and an id with any non-default property matched every state of the block: `minecraft:grass_block` did not match snowy grass, `minecraft:oak_log` did not match logs lying on their side, `minecraft:water` did not match flowing water, while `minecraft:oak_log[axis=x]` matched upright logs too. The same inversion is in upstream 1.16.4 and 1.20.1. Matching now follows OTG 1.12, where a name without data matched every data value and a name with data only that one: an id without properties matches every state of the block, an id with properties (`minecraft:oak_leaves[persistent=true]`) matches the states that have those property values whatever their other properties, and a 1.12 id with data (`LOG:4`, `17:1`) matches the one state it is read as. Every entry is written back exactly as written and in its place in the list, since the block's name leaves out default values or names a non-default state in full (`DOUBLE_STEP`, `WOOD_STAIRS`), either of which would change the entry on the next read. Several states of one block are all kept and all match (`LOG:4,LOG:8`, or the double and single slab `43:1,44:1` of Biome Bundle's dungeon objects). Property values are taken from the text, so `minecraft:oak_leaves[distance=5]` matches distance 5 although leaves are read with distance 1; property names match in any case; in a rotated BO3 check, side names such as a fence's `north=true` turn with the block. `blank` in a list matches nothing instead of failing the load, and `#namespace:tag` entries are read instead of failing. Resources that test blocks in their default states, as those of DefaultPreset and Biome Bundle mostly do because snow and ice are laid after them, are not affected; presets whose resources test blocks a structure, an earlier resource or `ReplacedBlocks` left in other states see the difference.
- **Changed: OTG's resources are placed after the structures of their chunk, as in OTG 1.12.** 1.12 placed a chunk's default structures first and then its resources (ores, lakes, trees, BO2/BO3 objects); upstream 1.16.4 and 1.20.1, and 26.4 until now, ran OTG's decoration first and then vanilla's, so village streets and houses were laid under trees and objects OTG had already placed. Vanilla's decoration now runs up to the last generation step in which a piece of a structure lies in the chunk (structures and vanilla features interleaved and seeded exactly as vanilla does it, so geodes, lakes and `Registry()` features keep their place relative to trial chambers, mineshafts and villages), then OTG's resources, then vanilla's remaining steps (ores, springs, vegetation, top layer), then OTG's snow and ice. A chunk that no structure piece reaches decorates exactly as before, also inside the 12-block margin that villages and trial chambers reserve around their pieces. Fewer trees stand on village paths or grow through village pieces. Trunks that still stand on a path belong to large trees from neighbouring chunks decorated before the village chunk placed its streets, a limit of chunk-by-chunk decoration that the path cleaner (plants only) does not cover. OTG objects placed after a village can now meet its pieces: objects with `OutsideSourceBlock: placeAnyway` (most of Biome Bundle's) overwrite what they overlap, as they did in 1.12, so a Biome Bundle rock can now lie on a village path. DefaultPreset, whose decoration is almost all `Registry()` features, is unchanged inside its village at -208 400 (seed 12345), a trial chamber and the mineshafts nearby.
- **Fixed: the frequency of the four-argument `Dungeon(Frequency,Rarity,MinAltitude,MaxAltitude)` is used.** It is OTG 1.12's form, and 1.12 made `Frequency` attempts per chunk; 26.4 read the form but placed one attempt, so 1.12 presets with `Dungeon(8,100,...)` got an eighth of their dungeons. The three-argument form `Dungeon(Rarity,MinAltitude,MaxAltitude)` of upstream 1.16.4/1.20.1 keeps one attempt per chunk, as there. Neither version accepted fewer than three arguments, and neither does 26.4.

**2026-12-20 — Blocks of installed mods**

- **Fixed: block ids of installed mods were unknown in presets.** OTG read its presets when it started: in its NeoForge mod constructor, before any mod registers its blocks, and in its Fabric initializer, before the blocks of every mod that initializes after OTG. A `SurfaceBlock`, resource or other setting naming such a block was reported as an unknown id and skipped for the whole session, although the mod was installed (objects, read later during generation, were not affected). Presets are now read on first use, which is when the game loads its data pack registries (biomes, dimensions, world presets): on both loaders after every mod has registered its blocks. A first read that fails is retried on the next use, and the loader never keeps the presets read before the failure. The documented promise holds: a preset that uses a mod's blocks works whenever the mod is installed.

**2026-12-20 — Ambiguous block ids with properties**

- **Fixed: `minecraft:grass` with block properties (`minecraft:grass[snowy=false]`) was reported as an unknown id with the advice to install a mod.** It is reported as ambiguous, like `minecraft:grass` alone, with the advice to write `minecraft:short_grass` or `minecraft:grass_block`.

**2026-12-20 — Editor saves**

- **Fixed: a second save in the editor brought back the text from before the first one.** The World Settings, Biome Editor and Biome Groups screens wrote every save over the lines they had read when they opened, so after "edit A, save, edit B, save" A had its old value again; Biome Groups and World Settings, which write the same preset ini, also undid each other's saves. Each save now edits the file as it is on disk at that moment. A save to a file that was moved or deleted while the screen was open is refused instead of writing a stub with only the changed keys, and every save writes a temporary file and moves it over the old one, so a save that fails partway leaves the old file whole.

**2026-12-20 — 1.12 block names**

- **Fixed: `MOB_SPAWNER` (and `minecraft:mob_spawner`) placed infested stone** with a silverfish instead of a spawner; it is `minecraft:spawner`, as in 1.12.
- **Fixed: OTG 1.12's `WOOD` without data was an oak log.** It is planks (Bukkit's name for id 5), as `WOOD:0` already was. `THIN_GLASS` with data gave stained glass panes by colour; 1.12's thin glass has no variants and is `minecraft:glass_pane`. `minecraft:redstone_torch` with data was the unlit torch; in 1.12 that name is the lit one.
- A test now reads every OTG 1.12 name (Bukkit's, which OTG 1.12 read first) and every 1.12 registry name, bare, with `minecraft:` and with data 0–15, and checks that each gives the block vanilla's flattening gives for the same legacy id or is refused as an unknown id, never another block. The 1.12 names OTG refuses are listed in the test (among them `lit_furnace`, `log2`, `noteblock`, `deadbush`, `standing_sign`, names with a digit such as `minecraft:stone_slab2:0`, and names OTG reads only with data, such as bare `SAPLING` or `CROPS:8`); presets that use them have to be updated, OTG does not read them. Deliberately different: without data, `PUMPKIN`, `STONE_SLAB`, `STONE_STAIRS` and `minecraft:snow` are the modern blocks of those ids (pumpkin without a face, stone slab, stone stairs, snow layer), not 1.12's carved pumpkin, smooth stone slab, cobblestone stairs and snow block; `minecraft:grass` stays refused as ambiguous. With data they are 1.12's blocks, except `minecraft:snow:N`, which is read as OTG 1.12's `SNOW:N`, the snow layer. OTG's own aliases (`ender_bricks`, and the author names such as `pg85`) are not 1.12 names and stay as they are.

**2026-12-20 — Block ids that do not resolve, BiomeTags**

- **Changed: a block id OTG cannot resolve is skipped and kept as written, never placed or saved as air.** Until now an unknown id (a block of a mod that is not installed, a typo, a removed block) became air: `Ore` dug air pockets, a BO3 `Block` placed air, and the next save wrote `minecraft:air` into the file, so the preset stayed broken after the mod came back. `minecraft:grass` is refused the same way rather than translated: it was short grass in 1.13–1.20.2 and no longer exists, while OTG's 1.12 name `GRASS` is the grass block. A registered block written with properties it does not have (`minecraft:oak_log[axis=q]`) is refused the same way and logged as an invalid block state. Each such id logs one error per file and id in the main log category (always on), with the file, the line and what to do. What is skipped:
  - a resource or object line that places the id (`Grass`, `Ore`, `SurfacePatch`, `Block`, a whole `RandomBlock`) places nothing and is written back under an `## INVALID ... ##` comment;
  - in a block list (`SourceBlocks`, `BlockCheck`, a resource's source blocks) only that entry is left out, and it stays in the list;
  - one `ReplacedBlocks` instruction is left out and written back in its place, so chained instructions keep their order (before, one bad instruction turned the whole setting into `None`);
  - one `SurfaceAndGroundControl` layer or `PortalBlocks` entry is left out (before, the whole setting fell back to its default); a WorldPreset's `PortalBlocks` are read once when the WorldPreset loads;
  - a setting holding one block (`SurfaceBlock`, `GroundBlock`, `WaterBlock`, ...) uses its default; every such setting is written back as it was written instead of as the fallback, in biome configs and in `DimensionPresetConfig.ini`/`WorldConfig.ini`. The kept text belongs to the read it came from: a line the author deletes or changes is read as left and never restored;
  - BO4 `ReplaceAbove`, `ReplaceBelow`, `ReplaceWith*Block` and `Smoothing*Block` count as not set, so a child BO4 inherits its parent's `ReplaceAbove`/`ReplaceBelow` (`ReplaceAbove` used to clear the column with air, `ReplaceBelow` to fill with dirt); they are checked once when the BO4 is read, under its file and line;
  - blocks of a BO4Data file whose id does not resolve are left out, a `RandomBlock` whole if any of its candidates does not resolve, so smoothing never meets a block without a material;
  - a 1.12 flower pot or skull whose content OTG has no block for keeps the block written in the line.
  An id that really is air (`AIR`, `minecraft:air`, `0`) stays air. Legacy ids 253 and 254, which 1.12 did not have, are now refused too. Bare 1.12 names (`GRASS`, `GRASS:0`, `LONG_GRASS:1`) and numeric ids keep working as before. See "Updating an Older Preset" in the docs.
- **Fixed: re-saving a BO3 or BO4 deleted lines that failed to parse.** They are now written back under an `## INVALID ... ##` comment, as biome configs already did.
- **Fixed: every biome counted as plains, and `BiomeTags` grew on every load.** Reading a biome appended the default of the old `BiomeCategory` setting, `plains`, to `BiomeTags`, and the list was written back, so Biome Bundle carried up to 880 `plains` entries per biome and every OTG biome was bound to `c:is_plains`. `BiomeTags` are now read as written, without duplicates and without an implicit tag. A `BiomeCategory` the file writes still counts as a tag (DefaultPreset writes one in 81 of its biomes) and is written back as its own setting instead of joining `BiomeTags`. Only `c:is_plains` depended on the false tag: no vanilla tag, structure or mob spawn of OTG biomes uses it, but mods that add features or mobs to `c:is_plains` biomes reached every OTG biome. In Biome Bundle 13 biomes keep `PLAINS` (their 1.12 tags have it); in DefaultPreset the five cave biomes and the `tag*` templates, which write no `BiomeCategory`, are no longer plains. Presets saved by earlier builds keep the duplicated entries until they are cleaned.

**2026-12-20 — BiomeMode FromImage**

- **Fixed: `ImageFillBiome` was ignored.** The fill was always the default ocean (biome id 0), whatever the setting named; upstream 1.16.4 has the same gap, OTG 1.12 resolved the name. With `ImageMode: FillEmpty` the named biome now surrounds the picture, and in `FillEmpty`, `Repeat` and `Mirror` it also takes every pixel whose colour no biome has, as in 1.12. A name that is not a biome of the preset fills with `DefaultOceanBiome` and is reported as an error in the log; the setting keeps the text the file gives (it used to be checked against the `.bc` file names before the biomes were loaded and replaced by `Ocean`, which lost biomes in files with another extension, and named a biome `Ocean` even where that is not the default ocean). `ContinueNormal` is unchanged: there such pixels and everything outside the picture are generated as in `BiomeMode: Normal`.
- **Fixed: a reloaded preset kept the biome map of its first load.** The decoded picture sat in a cache keyed by the file path alone for the life of the game, together with the biome ids of that load. After a change to a biome's `BiomeMapColor`, to the set of biomes, to `ImageOrientation` or to the picture itself (in the editor, or between two worlds in one session) the world was still generated from the old map, with ids that could now mean other biomes. The map now belongs to the preset's generation data, which is rebuilt on every world load: it is decoded once per world load of the preset and shared by all threads. It stays in memory until the next world load replaces it.
- **Fixed: a preset reloaded while a world generates could mix two biome layouts.** Every worldgen thread builds its own biome layer stack on first use and looked the preset's generation data up at that moment, so a thread that started after a reload (the editor, a registry reload) sampled the new groups, colours and picture while the others kept the old ones. A world's biome source now takes the generation data once, when its seed is set. This concerns every `BiomeMode`.
- **Docs: Image Settings say what the picture means.** One pixel is one biome cell of 4×4 blocks (a 1000×1000 picture covers 4000×4000 blocks), `ImageXOffset`/`ImageZOffset` are counted in those cells and work the same in every `ImageMode` (the written comment said to negate them for `FillEmpty`, which was never true in this code), alpha is ignored, and rivers, isles and borders are not generated on painted pixels (they are in `ContinueNormal` gaps and around the picture). The comment of the image section named `BiomeColor` and an `/otg map` command; the setting is `BiomeMapColor` and 26.4 has no such command.

**2026-12-20 — Terrain computed as in OTG**

- **Fixed: the terrain column counts from block 0, as in OTG 1.12 and upstream.** The column centre (`BaseHeightFraction`, `BiomeHeight` and continental height, in `2^WorldHeightScaleBits / 8 + 1` cells) was counted from the world's `MinY`, 64 blocks below OTG's Y 0. At 8 bits Biome Bundle hid this behind `BiomeHeight` + 2 in every biome, but every preset with fewer bits, or without the key, sank about 64 blocks: a 7-bit OTG 1.12 preset such as Wildlands had its land around Y 13 and its oceans over air pockets. The centre now gets `-MinY / 8` cells added, so `BiomeHeight` 0 sits at Y 123.75 (8 bits), Y 63.75 (7), Y 33.75 (6) or Y 18.75 (5) for any `MinY`, as in OTG. Every consumer of the centre follows: the terrain fill, the surface height estimators, the smooth aquifer reference and the editor's terrain preview, which also places its blocks from Y -64 now (it showed terrain 64 blocks too high). Block Y of a noise cell and the `CustomHeightControl` index still count from `MinY`: entry 0 of a `CustomHeightControl` list is Y -64 in the overworld, not Y 0 as in 1.12. DefaultPreset compensates with `BaseHeightFraction` 0.45225 → 0.20982575757575755 (0.45225 − 8/33) and is unchanged to the block (`MinorVersion` 22). Biome Bundle drops the + 2 from `BiomeHeight` and goes back to its 1.12 values, which also restores 1.12's blend weights `1 / (BiomeHeight + 2)` at its borders. **Presets tuned on 26.4 against the old offset rise by `-MinY` blocks (64 with `MinY` -64)**: copies of an older DefaultPreset made with the editor, user presets, and Biome Bundle copies that still carry `BiomeHeight` + 2 (Biome Bundle `MinorVersion` below 4). To keep such a preset where it was, subtract `8 / (2^WorldHeightScaleBits / 8 + 1)` from its `BaseHeightFraction` (0.2424 at 8 bits), or take the updated Biome Bundle. OTG 1.12 and upstream presets need nothing: they now sit where OTG put them.
- **Upstream's `WorldHeightScale` is read when `WorldHeightScaleBits` is missing.** Upstream OTG 1.20.1 writes the scale itself under that key (default 128; 1.16.4 still wrote `WorldHeightScaleBits`); 26.4 ignored it and gave such presets the default 7. It is rounded down to a power of two and clamped to 32–256 (bits 5–8); `WorldHeightScaleBits` wins when both are present. The editor's terrain preview reads the preset with the same reader as worldgen, so it follows the fallback too.
- **`BaseHeightFraction` describes what it does**: the centre of a `BiomeHeight` 0 column as a fraction of the height scale counted from Y 0, not a fraction of the world height.
- **Changed: the terrain column height follows `WorldHeightScaleBits` again, as in OTG 1.12 and upstream.** The formula spans `2^bits / 8 + 1` noise cells; since 2026-01 it used a fixed 33.5 regardless of the setting. The setting now has OTG's range 5–8 and default 7. Values written as powers of two by the old writer read as their exponent: `32`, `64` and `128` as 5, 6 and 7, `256` as 8 and `512` (which a file written twice reached from 8) as 8 too. `9`, which this fork accepted but neither OTG 1.12 nor upstream did, reads as 8, so no preset grows taller: at 8 a preset gets 33 cells instead of 33.5, terrain about 1.5 % lower. A preset without the key gets 7, as in OTG. (Until the block-0 fix above, the column still counted from `MinY`, which put every preset below 8 bits about 64 blocks lower than OTG did.) DefaultPreset now writes `WorldHeightScaleBits: 8` and compensates with `BaseHeightFraction` 0.45225, `BiomeHeightWeight` 0.12689… and `ContinentalHeightWeight` 0.25378… (each × 33.5 / 33); its terrain is unchanged to the block (`MinorVersion` 21). Biome Bundle already carries 8, its 1.12 value. `WorldHeightCapBits` keeps no function in generation and takes the same 5–8 range.

- **Removed: the quadratic anti-floating penalty** that subtracted `(d - 4)² / 2` from the terrain noise more than 4 noise cells above the column centre (added 2026-01-24). Neither OTG 1.12 nor upstream OTG had it. It flattened every peak that rose far above its biome height and hid preset errors such as too high `Volatility1`. Terrain is now shaped only by the preset's own settings (`BiomeHeight`, `BiomeVolatility`, `Volatility1`/`Volatility2`, `CustomHeightControl`, smoothing), as in OTG. The top-of-world fade over the last 4 noise cells stays: upstream has it in the same form and 1.12 over 3 cells. Existing worlds get seams where old and new chunks meet in high terrain.
- **Removed: halving the blend weight of neighbours with a higher `BiomeHeight`** (added 2026-02-15 as "vanilla weight halving"). Vanilla Minecraft before 1.18 does halve them, but OTG never did: 1.12 and upstream blend all neighbours with `1 / (BiomeHeight + 2)` (upstream even notes that OTG does not halve). Measured on Biome Bundle, the halving made the ramp at a mountain border 20–45 % steeper than in 1.12 rather than softer. Biome borders blend as in OTG again.
- **DefaultPreset after both removals: River and Frozen River `BiomeHeight` -0.5 → -0.6 and `SmoothRadius` 8 → 4.** Measured headless on seeds 12345, 1 and 42 (8192² each) against the vanilla 26.4.1 numbers of the 2026-10-22 tuning: the penalty removal alone changes DefaultPreset little (peaks up to 13 blocks higher, a few more steep steps). Without the halving, rivers took most of their height from the higher land around them: river beds rose from Y 56 to Y 62, so many rivers were nearly dry, and lowland steep steps fell to a third of vanilla. The two river settings bring river beds back to Y 55 and lowland steepness back to its earlier level. They touch only the river biomes, but land within 8 noise cells of a river blends in the new river height, and the halving removal changes DefaultPreset terrain everywhere: DefaultPreset as a whole is not back to its earlier vanilla match (relief, steep 8-block slopes and land above Y 160 are higher, steep steps in mountains rarer than before); further tuning is pending. `MinorVersion` 19 → 20.

**2026-12-20 — Legacy terrain migration and height bits**

- **Fixed: a biome created in the in-game editor was migrated as an OTG 1.12 file on first load.** The new file had no `ConfigVersion`, so it read as version 1: its defaults went through the 1.12 conversion (`Volatility1`/`Volatility2` 1 → 2, `VolatilityWeight1` 0.45 → -1.2, `PeakFactor`/`ValleyFactor` + 1). The editor now writes the current `ConfigVersion`.
- **Fixed: version-1 biome configs (OTG 1.12 format) got the wrong `Volatility1`/`Volatility2` and `VolatilityWeight2`.** The migration converted a negative volatility `v` to `1 / |v|` instead of OTG 1.12's `1 / (|v| + 1)`, three times the 1.12 amplitude for the common `-0.5`, and wrote `VolatilityWeight2` with the sign flipped (`(w - 0.5) * 24` instead of `(0.5 - w) * 24`). Both now follow 1.12's `BiomeConfig`. Biome Bundle for 1.20.1 went through the bad conversion: 432 of its 445 biomes carry the threefold or twofold volatility, which made its mountains steeper and up to 80 blocks taller than in 1.12. Files already converted (`ConfigVersion` 2 or 3) are not touched; they have to be corrected in the preset.
- **Fixed: `WorldHeightScaleBits`/`WorldHeightCapBits` were written as `1 << bits`** (`512` under a key whose range is 5–9). The writer now writes the exponent. `256` in an existing file was clamped to 9 and is now read as 8; `512` was and is clamped to the maximum. Neither setting affected generation at this point (see the next entry).

**2026-12-19 — minecraft:grass in older presets**

- **Fixed: `minecraft:grass` was read as the grass block.** OTG fell through to its 1.12 name table, where `GRASS` is the grass block, so `Grass(minecraft:grass,...)` in presets written for 1.13–1.20.2 (Biome Bundle for 1.20.1, among others) scattered full `grass_block` cubes over flat ground, `SurfacePatch` decorations became cubes and tree stump objects got cubes in place of grass tufts. Re-saving the config then wrote `minecraft:grass_block` into the files, so presets already loaded by an earlier build keep the cubes until those lines are corrected. The id is now refused rather than read either way; see 2026-12-20, "Block ids that do not resolve, BiomeTags".

- **Fixed: plants left standing on village paths.** A chunk places its structures only when it is decorated itself, while the decoration of its neighbours (OTG resources and vanilla features alike) already reaches into it, so a village street turned the grass under such a plant into `dirt_path` and left the plant on top. After the decoration of a chunk, plants on `dirt_path` inside the horizontal footprint of a structure piece are removed if they cannot survive there (double plants with both halves). Plants a structure places itself stand on blocks that support them and are kept. (Until the 2026-12-20 decoration order fix, OTG's resources also ran before the structures of their own chunk, which caused most of these plants.)

- **Fixed: 1.12 `LONG_GRASS` without data (and `LONG_GRASS:0`, `TALLGRASS`) is the dead shrub, read as `minecraft:dead_bush`.** Block 31's default state in 1.12 is type `DEAD_BUSH`, which 1.12 OTG placed for a bare `LONG_GRASS` and vanilla's 1.13 flattening also maps to `dead_bush`; OTG read it as tall grass. `LONG_GRASS:1` stays short grass and `LONG_GRASS:2` fern.
- **A two-block plant given to `Grass()` or `Plant()` as a block id is read as both halves**, as the named types (`DoubleTallgrass`, `Lilac`, ...) are; before, `Grass(minecraft:tall_grass,...)` was read as the lower half alone. Biome Bundle's 1.20.1 conversion turned 1.12's bare `LONG_GRASS` into `minecraft:tall_grass` in 41 biomes. (This alone did not get double plants into the world; see the next entry.)
- **Fixed: double plants placed by OTG vanished, named types included.** After each block write OTG runs the game's shape update so that panes, fences and walls connect. It included the updates from above and below, and a double plant's half without its other half turns into air there: the lower half was written first and removed, then the upper half for lack of a lower one, leaving air at y + 1 over whatever was there. No `DoubleTallgrass`, `LargeFern`, `Lilac`, `Peony`, `RoseBush` or `Sunflower` from `Grass()`/`Plant()` ever stayed in the world, and neither did short grass, ferns or double plants in objects that write a plant before its ground. The shape update may now change a block's properties (connections, wall posts, snowy grass) but never remove the block, and a two-block plant is placed only where y + 1 is free (air, or water for sea grass), whole or not at all. DefaultPreset is unchanged: its double plants come from vanilla `Registry()` features, which never went through this path. Plants an object writes before the block that supports them are no longer removed either, and more generally a block an object places without its support (a torch, vine or flower over a cave edge, a ladder whose wall is replaced) stays where the object put it, as in OTG 1.12, which ran no shape update at all.
- **Fixed: numeric legacy block ids in objects now give the block vanilla's flattening gives.** Ids are first translated to modern names, which the 1.12 data tables then misread: `31:1`/`31:2` became half a lilac or half a tall grass instead of short grass and fern, `38:n` (red_flower: orchid, allium, tulips, daisy) became halves of lilac, tall grass, large fern, peony or rose bush, and the double slabs `43`, `125` and `181` became single slabs, planks or chiseled red sandstone. Those ids are read under their 1.12 names now, with data and as bare ids (a bare id is data 0, which also fixes bare `44`, `86`, `93`, `94` and `204`). Also fixed on the way: an id with data for a block without variants (`4:0`, `89:0`) gave air; `grass_path` and `daylight_detector_inverted` gave air; fence gates had oak, spruce and birch rotated; anvils lost their damage; sapling growth stage turned every sapling into oak; `sandstone:2` gave smooth instead of cut sandstone (1.12's smooth sandstone is today's cut sandstone); `GRASS` with data gave a banner; petrified oak and seamless double stone slabs. `double_plant`/`175` with data 8–11 (upper halves) is an upper half, and since 1.12 stores no species there, a double plant half takes its species from the lower half below it. A test now runs every id 1–255, bare and with data 0–15, through the numeric path against vanilla's flattening and compares the block; the remaining differences are listed in it (banner, flower pot and skull contents that live in block entities, invalid torch data, the technical moving piston, 1.12's purple shulker box, and beds, whose data OTG still reads as a colour although in 1.12 it is facing and head/foot, an older bug not fixed here).
- **Double plants:** tall sea grass is placed only with water above (it put a water block over shallow water), a plant one of whose halves `setBlock` rejects (underground-biome mask) is taken back, and a mature pitcher crop (age 3 and up) is placed with both halves.

**2026-12-19 — World-level structure switches**

- **Fixed: world-level structure switches (`VillagesEnabled`, `NetherFortressesEnabled`, ... in `WorldConfig.ini`/`DimensionPresetConfig.ini`) had no effect.** They were read but never consulted, so a biome's own setting alone decided its `has_structure/*` tags. Biome Bundle switches Nether Fortresses off at world level and on in eight biomes (Extreme Hills family, Mega Spruce Taiga Hills, MesaPaintedCanyon, Hell), and Nether Fortresses generated in the overworld. As in OTG 1.12, a world switch set to `false` is now a master switch: no biome of that dimension, except template (vanilla) biomes, gets the structure tag, neither from its `.bc` nor inherited from its `VanillaBiome`. Every switch maps to its tags: `Villages` (village_*), `Mineshafts`, `Strongholds`, `RareBuildings` (desert pyramid, jungle temple, swamp hut, igloo), `WoodlandsMansions`, `OceanMonuments`, `NetherFortresses`, `BuriedTreasure`, `OceanRuins`, `PillagerOutposts`, `BastionRemnants`, `NetherFossils`, `EndCities`, `RuinedPortals`, `Shipwrecks`. Ancient cities, trail ruins and trial chambers have no world switch and are unchanged. DefaultPreset generates the same structures: its only switch set to `false` is `NetherFortressesEnabled`, which now keeps its `Hell` biome out of the fortress tag, and `Hell` is in none of its biome groups.

**2026-12-19 — Unknown Registry() ids**

- **Fixed: a `Registry()` id that names no placed feature aborted world loading** (`Unbound values in registry ... placed_feature`, then `Failed to load datapacks`). Since the 26.3 registry port, biomes looked placed features up through a plain registration lookup, which creates a forward reference for any key; the warning-and-skip path in `BiomeFactory` ran, but the dangling reference failed the registry freeze. The lookup now only finds registered entries (on NeoForge also registry aliases of renamed entries), so an unknown id is skipped again, as on 1.21.1; the warning that names it is in the Decoration log category, so it is printed only with `LogDecoration: true` in OTG.ini. The carver lookup goes through the same guard. Biome Bundle's `LushCaves.bc` hit this with `cave_vine`, `dripleaf` and `moss_patch` (configured features, not placed features).
- **An unknown `InfiniBurn` block tag is a warning** and falls back to `minecraft:infiniburn_overworld`; it threw while the dimension type was built. Material rules (`UndergroundMaterialRule`) and other dimension lookups from preset text were already checked.

**2026-12-19 — Legacy continental curve**

- **New preset setting `ContinentalCurve: Linear | Legacy`** (default `Linear`, unchanged). `Legacy` restores the OTG 1.12 continental height curve that the terrain pipeline port (d943a86e2) replaced, with `PeakFactor`/`ValleyFactor` mapped back to 1.12's `MaxAverageHeight + 1`/`MaxAverageDepth + 1`. The linear curve moves the surface by up to ±13 blocks and has a slope almost everywhere, which in flat 1.12 biomes (`BiomeVolatility` -0.1) shows as 1-block contour terraces across the whole biome; the 1.12 curve saturates over about a fifth of the world and moves the surface between -4.8 and +1.7 blocks. Every consumer of the column centre (terrain fill, surface height estimators, the smooth aquifer reference, the editor's terrain preview) goes through the same curve. `ContinentalBias` has no effect with `Legacy`.

**2026-12-19 — Settings without effect**

- **Biome settings `FogDensity`, `ParticleType` and `ParticleProbability` are documented as having no effect** (docs, setting descriptions and the comments written into generated `.bc` files). OTG reads them but never hands them to the game. They stay readable so existing configs load. The carver section's `AquifersEnabled` was already documented as deprecated without effect.

**2026-12-19 — DefaultPreset Ice Caves balance**

- **DefaultPreset Ice Caves: climate temperature box -1..-0.45** instead of -1..-0.2. Measured on seed 12345 (step "Underground review fixes"), -0.45 gives Ice Caves 0.375 % of the volume below Y 64 (vanilla 0.71 %) and costs Lush Caves 4 % of its volume instead of 11 %; with -0.2 Ice Caves reached vanilla's share but took that much more space from Lush Caves. `MinorVersion` 17 → 18.

**2026-12-19 — Ore() in tall columns**

- **Fixed: `Ore()` skipped columns whose surface is above Y 127.** The per-decoration cache of surface heights stored them as a byte, so a surface at Y 128..255 read back negative on the next lookup and capped the blob below itself; ore with an altitude window above Y 63 was suppressed in mountains. The cap also stayed lowered for the following columns of the blob. Heights are now stored in full and each column caps only itself.

**2026-12-19 — Vanilla cave shape**

- **New preset setting `NoiseCaveBottomSlide`** (default `false`, unchanged). `true` applies vanilla's bottom slide to the noise cave density: over the lowest 24 blocks of the world (relative to `MinY`, Y -64..-40 in the overworld) the density without noodle caves is blended towards vanilla's `0.1171875` (solid), so caves thin out towards bedrock. Vanilla's caves do this; OTG's reached down to the 5-block bedrock ramp, which gave about a third more air and nearly twice the lava floor of vanilla at Y -64..-40.
- **`NoiseCaveAquifers: Vanilla` floods to the water level of the biome above**, as OTG's terrain fills its water: the aquifer's global fluid is the `WaterLevelMax` and `WaterBlock` (after `ReplacedBlocks`) of the OTG biome at the 4×4 column, with vanilla's lava below Y -54, instead of the preset's `WaterLevelMax` everywhere (idea from upstream's `OTGFluidPicker`). A biome's `WaterLevelMin` is not applied, because vanilla's aquifer also takes the fluid of its deep pockets from there. Without an aquifer (`NoiseCaveAquifersEnabled: false`, or legacy caves), `Vanilla` no longer changes the level carvers and ravines fill to, as documented. Presets whose biomes all use the preset water level, such as DefaultPreset, generate unchanged.
- **New preset setting `NoiseCaveBeardifier`** (default `false`, unchanged). `true` adds vanilla's beardifier per block where noise caves are carved, for structures with terrain adaptation `beard_box` or `encapsulate` (ancient cities, trial chambers), on the scale of vanilla's final density and into the aquifer, as vanilla's final density does. Ancient cities get their open space instead of sitting in solid rock apart from their template air; trial chambers are kept in rock. Those structures leave OTG's terrain fill kernel (the 1.16 beard kernel the fill applied to every jigsaw structure), so they are not adapted twice; `beard_thin` structures such as villages stay with the fill.
- **New preset setting `NoiseCaveVanillaCarvers`** (default `false`, unchanged). `true` runs vanilla's `minecraft:cave` and `minecraft:cave_extra_underground` carvers on top of noise caves, as vanilla does: OTG-built biomes get both at their vanilla carver indices (0 and 1, as `RavinesEnabled` runs the canyon at index 2), template biomes keep their own `minecraft:cave` instead of having it stripped. They add vanilla's narrow winding tunnels, which noise caves alone lack. Chunks the carvers reach build an aquifer for the carving mask, which costs generation time.
- **DefaultPreset turns on `NoiseCaveBottomSlide`, `NoiseCaveBeardifier` and `NoiseCaveVanillaCarvers`, and raises `NoiseCaveCheeseOffset` from 0.27 to 0.31** so the total cave air stays near vanilla's with the carvers on top. Seed 12345, 64×64 chunks around spawn, cells below the ocean floor − 16, air % per Y band −64..−40 / −40..−16 / −16..0 / 0..24 / 24..48 / 48..80: vanilla 2.95 / 8.97 / 10.66 / 8.10 / 7.36 / 8.28, before 3.91 / 8.73 / 11.14 / 6.51 / 6.58 / 4.61, now 3.43 / 9.98 / 12.38 / 7.54 / 7.16 / 4.77. Lava at −64..−40 drops from 0.88 % to 0.41 % (vanilla 0.47 %). Deep Dark sculk per 100k blocks rises from 664 to 1466 (vanilla 1530); ancient city bounding boxes hold 19–28 % air instead of 2–10 % (vanilla 18–34 %), and their sculk per 100k blocks has a median of 1610 instead of 855 (vanilla 1590). Generating 400 chunks to the terrain stage takes about 20–24 % longer with the carvers (single runs). `MinorVersion` 18 → 19. New chunks next to existing ones have different caves.
- Docs after review: with `NoiseCaveVanillaCarvers: false`, template biomes still run `minecraft:cave_extra_underground` (and with legacy caves it turns OTG's legacy caves off in that biome); with `NoiseCaveAquifers: None`, carver tunnels crossing a dry noise cavern can fill with water or lava there; `NoiseCaveBeardifier` sees noodle caves on the scaled density, unlike vanilla; Climate cave scales show a faint seam on chunk borders; pillars come out slightly thinner than vanilla's in the bottom-slide range.
- Noise cave docs: `NoiseCaveCheeseOffset` describes the cheese term before pillars, bedrock and surface suppression and the final density scale and offset; `NoiseCavePillarCutoff` says that a pillars value of 0 or below never keeps rock on its own (a cutoff of 0 or below can still change the carve result) and that OTG's pillars, unlike vanilla's, also block noodle caves.

**2026-12-19 — Smooth aquifer surface reference**

- **New preset setting `NoiseCaveAquiferSurfaceDepth`** (`NoiseCaveAquifers: Vanilla` only, default 0 = the top of OTG's terrain on the noise grid, unchanged). Above 0 the aquifer compares its cells against a smooth reference like vanilla's preliminary surface: OTG's smooth column centre (biome height, continental extra height and jaggedness, no 3D noise) lowered until its smooth density reaches the value, on the 8-block grid and never above the terrain top. Vanilla's reference lies 16–18 blocks under its coasts, which floods coastal caves to sea level; OTG's terrain top lies about 6 blocks under. The smooth column is computed from the blended biome parameters only, so it costs no 3D noise; it is cached per quart column with the aquifer surface.
- **DefaultPreset uses `NoiseCaveAquiferSurfaceDepth: 40`**, which puts the reference 16 blocks under its coast (vanilla 16–18). On seed 12345 (64×64 chunks around spawn) cave water below the surface rises from 1.57 % to 2.16 % at Y 0..24 and from 0.38 % to 0.97 % at Y 24..48 (vanilla 3.3 % and 3.25 %), and columns with exposed water above Y 63 drop from 241 to 5. `MinorVersion` 15 → 16. New chunks next to existing ones can have more flooded caves near coasts.

**2026-12-19 — Underground review fixes**

- **DefaultPreset Ice Caves: climate temperature box widened from -1..-0.8 to -1..-0.2**, still with `RequireColdSurface`. The climate temperature and OTG's cold surface biomes are independent, so vanilla's box met a cold surface in only 0.03 % of the volume below Y 64 (vanilla 0.71 % at the same climate seed); with -0.2 it is 0.74 % on seed 12345. Where Ice Caves' box is nearest but the surface is not cold there is no underground biome, so the wider box also takes volume from Lush Caves (3.67 % → 3.25 % below Y 64; vanilla 3.77 %). `MinorVersion` 16 → 17.
- Fluid is marked for post-processing at most once per position. With `NoiseCaveAquifers: Vanilla`, a fluid block next to several dry carved blocks was marked once per neighbour, and fluid the aquifer placed is now left to the aquifer's own marking, as in vanilla. Fluid an `UndergroundMaterialRule` placed and marked before carving is not marked again either. Carving masks (the vanilla canyon, modded carvers) marked fluid again where they cross a noise cave whose aquifer had already marked it. The chunk's list keeps duplicates, so each one ticked the fluid again when the chunk was finished and was saved with the chunk.
- **`NoiseCaveAquifers: Vanilla` floods to the preset's `WaterLevelMax`** instead of the fixed sea level 63 of the noise settings, so a preset with water at Y 32 no longer gets caves flooded to Y 62 under dry land. Ravines in such presets use the same level. Presets with `None` keep 63 for ravines; DefaultPreset's water level is 63, so it is unchanged.
- With `NoiseCaveAquifers: Vanilla`, the per-chunk aquifer no longer looks up the chunk's structures (beardifier) or builds blending buffers; neither feeds the aquifer. The missing-`NoiseCaveAquifersEnabled` warning is logged exactly once.
- **Fixed: a profiling run with Tracy attached crashed with `NoiseCaveAquifers: Vanilla` or OTG ravines.** The density compiler's profiling rewrite asks every function for its debug name, which by default comes from its codec; OTG's runtime-only aquifer inputs have none. They now name themselves, and so does the per-biome cave scale function (`CaveCheeseScale` and the other cave scales of underground biomes), which crashed the same way.
- **Fixed: `NoiseCaveAquifers: Vanilla` crashed on chunks upgraded from worlds before 1.18.** Such a chunk generates only Y -64..-1 and its aquifer has no cells above, but noise carving asked it for every carved block of the column (`ArrayIndexOutOfBoundsException`). The aquifer now fills only blocks inside the chunk's generation height; above it, carved blocks are plain air as with `None`.
- The per-thread column cache of `UndergroundBiomePlacement: Climate` now tells solid-surface estimators apart by a numeric epoch, taken whenever an estimator is installed, as well as by ceiling (it holds no reference to the estimator, which would keep the generator and its level alive through the worker threads after a world is closed), and the precomputed win bound subtracts in 64-bit, so an estimator with an extreme ceiling cannot overflow it. Neither case is reachable with the estimators OTG installs; generation is unchanged.
- **`UndergroundBiomePlacement: Climate`: "no underground biome" now pays its climate distance too**, the distance to the range vanilla's surface biomes tile (temperature, humidity, erosion and weirdness -1..1, continentalness -1.2..1), as vanilla's surface biomes do. It was taken as 0, so where the climate lies outside that range (e.g. humidity below -1) "none" won too often: a cave box that covers the point now wins there, as in vanilla (on seed 12345, 9 of 34816 probe positions turned from surface to dripstone). At and above the solid surface (from the first air block over the top solid block) no underground biome is placed, whatever the climate; without that, a box with an open climate side won the whole air column of such a column. Presets in `Noise3D` placement are unchanged.
- **DefaultPreset cave biomes write vanilla's full-range sides as -1..1** instead of leaving them open (-2..2), so they match vanilla's boxes beyond ±1, where an open side let a cave box win against "none" (deep ocean and mushroom fields have continentalness below -1). `MinorVersion` 14 → 15.

**2026-12-19 — Noise cave density constants**

- **New preset settings `NoiseCaveCheeseOffset` (default 0.35) and `NoiseCavePillarCutoff` (default 0.15).** They were fixed constants in the noise cave density: the offset added to the `cave_cheese` noise (a lower value opens larger cheese caverns) and the `pillars` noise level from which pillars stand in them (a lower value gives more pillars). Vanilla 26.4 uses 0.27 and 0.03 in `overworld/final_density`. The defaults are the old constants, so presets without the settings generate unchanged.
- **DefaultPreset uses vanilla's values, `NoiseCaveCheeseOffset: 0.27` and `NoiseCavePillarCutoff: 0.03`.** `MinorVersion` 13 → 14. Existing DefaultPreset worlds keep their generated chunks; new chunks next to them have larger caverns.

**2026-12-19 — Aquifers in noise caves**

- **New preset setting `NoiseCaveAquifers: None | Vanilla`** (default `None`: noise caves stay plain air, unchanged). `Vanilla` hands every block that noise caves carve to vanilla's aquifer, as vanilla's column fill does with its final density: the block becomes air, water at the level of its aquifer cell, lava below Y -54 (and in deep pockets whose level is below Y -10), or stays rock where the aquifer puts a barrier between two fluid levels. The cave density goes in on the scale of vanilla's final density (`squeeze(0.64 · density)`), which the aquifer's barriers are compared against; what is carved does not change. The aquifer follows OTG's terrain height as for ravines, so caves under the sea flood to sea level. Fluid that the aquifer wants to flow is marked for post-processing like vanilla's.
- With `Vanilla`, the aquifer's deep dark exclusion (vanilla's `deepDarkRegion`: erosion below -0.225 and depth above 0.9) reads the erosion of the OTG-seeded climate sampler and the depth below the solid surface, the same inputs as `UndergroundBiomePlacement: Climate`, so pockets are suppressed wherever vanilla's exclusion predicate holds; with `Climate` placement that covers most of the placed deep dark (not with `Noise3D`, whose deep dark follows its own region noise). The world's own erosion router is seeded differently and would not line up with the placed deep dark. Ravines in such presets use the same exclusion.
- With `Vanilla`, cave entrances (`NoiseCaveSurfaceEntranceGradient`) also open under oceans, rivers and lakes, as in vanilla. Terrain water or lava next to a dry carved block in the same chunk is marked to flow into it when the chunk is finished, so it does not float over the hole.
- **`NoiseCaveAquifersEnabled` is documented for what it does:** it decides whether an aquifer is built (without it vanilla carvers and ravines fill with plain water below sea level; legacy carvers never use it); it never filled noise caves. `NoiseCaveAquifers: Vanilla` needs it and logs a warning without it. **`AquifersEnabled` is deprecated:** it has no effect.
- **DefaultPreset fills its noise caves with `NoiseCaveAquifers: Vanilla`.** `MinorVersion` 12 → 13. Existing DefaultPreset worlds keep their generated chunks; new chunks next to them have wet caves where the old ones are dry.

**2026-12-18 — Climate placement for underground biomes**

- **The climate sampler for underground placement also reads continentalness, erosion and weirdness**, from vanilla's `minecraft:continentalness`, `minecraft:erosion` and `minecraft:ridge` noise parameters, shifted and scaled like vanilla's `overworld/continents`, `overworld/erosion` and `overworld/ridges` and seeded from the OTG seed like temperature and humidity (they match vanilla's own climate sampler at the same seed to within its 0.0001 quantization). They are region-shape fields only: they do not describe OTG's terrain. The debug screen's `Climate` line shows all five.
- **New preset setting `UndergroundBiomePlacement: Noise3D | Climate`** (default `Noise3D`, today's placement, unchanged). `Climate` places underground biomes the way vanilla places its cave biomes: every underground biome is a target box over the five climate parameters and the depth below the solid surface (`d = (solid surface - y) / 128`, from the solid-surface estimator), and the box with the smallest sum of squared distances wins, computed like vanilla's `Climate.ParameterList` (quantized to 0.0001, vanilla's distance rule). "No underground biome" competes with fitness `min(d², (1 - d)²)`, vanilla's surface biomes at depth 0 and 1, and wins ties; between biomes, `UndergroundPriority` breaks ties. Regions become hundreds to thousands of blocks wide instead of about 100. A biome whose box is nearest but that fails its surface conditions or `UndergroundMinY/MaxY` gives "no underground biome" there, so its neighbours do not grow into that space. `UndergroundBiomeRarity`, `UndergroundRegionSize`, `UndergroundVerticalScale`, `ClimateBlend` and `UndergroundBiomeStartOffset` are not used in this mode; generated `.bc` and preset files say so. Without a climate sampler (the headless snapshot tool) the mode falls back to `Noise3D` with an error in the log.
- **New underground biome settings `MinClimateContinentalness`/`MaxClimateContinentalness`, `MinClimateErosion`/`MaxClimateErosion`, `MinClimateWeirdness`/`MaxClimateWeirdness`** (default open, -2..2). In `Climate` placement they and the temperature/humidity limits are the target box and `MinSurfaceDepth`/`MaxSurfaceDepth` its depth side, in blocks (128 = vanilla depth 1); in `Noise3D` the new limits gate coverage like the temperature and humidity limits do.
- The biome source and chunk generation take the same decision path, so the stored biomes and `/locate` agree with the rock. Lookups that do not need the solid surface skip its estimate exactly: for each biome the largest climate distance with which it can still beat "no underground biome" at any depth the column can have is precomputed, and only biomes below it ask for the estimate. Climate distances and the solid surface of recent columns are cached per thread, because the biome fill asks for every quart of a chunk separately; with the cache, generating 400 fresh chunks to the terrain stage on seed 12345 took about 1 % (icy area) to 12 % (far area) longer than with `Noise3D`.
- **DefaultPreset places its cave biomes with `UndergroundBiomePlacement: Climate`**, each with vanilla 26.4.1's box from `OverworldBiomeBuilder`: Lush Caves humidity 0.7..1; Dripstone Caves humidity -1..0.7, continentalness 0.8..1; Sulfur Caves humidity -1..0.7, continentalness -0.19..0.55, erosion 0.45..1, weirdness -1.1..-0.85; Ice Caves temperature -1..-0.8, humidity -1..0.7, continentalness -1.05..-0.19, weirdness 0.5..1.1; all four at depth 26..115 blocks (vanilla 0.2..0.9); Deep Dark erosion -1..-0.375 at 141 blocks (vanilla depth 1.1). Parameters vanilla leaves at its full range are left open. The Y bands are widened to -64..320, and Sulfur Caves no longer requires a surface `BiomeTemperature` of at least 0.0. Ice Caves keeps `RequireColdSurface`, so it only appears where vanilla's ice box is nearest and the surface is cold, which makes it much rarer than in vanilla. On seed 12345 the regions are now 0.5–2.3 km across (median), close to vanilla's at the same climate seed. `MinorVersion` 11 → 12. Existing DefaultPreset worlds keep their generated chunks; new chunks next to them use the new placement, so underground biomes can change abruptly at that border.

**2026-12-18 — Underground climate and depth gates**

- **New underground biome settings `MinClimateTemperature`/`MaxClimateTemperature`, `MinClimateHumidity`/`MaxClimateHumidity` and `ClimateBlend`.** They gate an underground biome on vanilla's own temperature and humidity (`vegetation`) climate noises, on vanilla's biome-parameter scale, so vanilla's cave-biome boxes can be copied. The noise parameters come from the noise registry and are shifted like vanilla's `overworld/temperature` and `overworld/vegetation` density functions, but seeded from the OTG seed, so the values do not depend on the world RandomState's seed or noise router, and they exist with legacy caves too. Both underground resolvers (biome source and chunk generation) get the same sampler before they are built. A gate is a coverage weight, like the depth fade: 1 inside the range, 0 outside, with a soft edge `ClimateBlend` wide (default 0.05) centred on each limit that is set. The climate values do not follow OTG's surface biomes. The debug screen (F3) shows them as `Climate T … H …`.
- **Fixed: `NaN` was accepted as a decimal setting value.** It passed the range check, and as a climate limit or `ClimateBlend` it let an underground biome fill nearly everything. It is now rejected like any other invalid number, so the setting keeps its default.
- **Fixed: a false warning that the climate limits are ignored.** The biome source built its underground resolver when vanilla first collected the possible biomes, which can happen before the climate sampler exists; it is now built only once the seed and the sampler are set.
- **Fixed: the earliest biome lookups saw a surface at Y 64.** The surface and solid-surface estimators were installed only when the level was attached, but vanilla checks structure-start biomes before that, so the first structure checks near spawn placed underground biomes against a flat surface at Y 64 while the stored chunks used the real terrain. Both estimators are now installed together with the seed; they need only the terrain noise.
- **New settings `MinSurfaceDepth`/`MaxSurfaceDepth`:** limits in blocks below the solid surface (the terrain without water), estimated from the terrain noise per quart column. Coverage fades in over 16 blocks inside each limit that is set.
- **New setting `RequireColdSurface`:** the underground biome appears only below surface biomes with `BiomeTemperature` below 0.15 or `UseFrozenOceanTemperature: true`, so frozen oceans count as cold whatever their temperature.
- Defaults leave every limit open; a biome without limits never samples the climate noise or the solid surface, so presets without the new settings place underground biomes exactly as before. The lookup paths that skip the surface estimate (`/locate`, structure biome checks) stay exact: the gates only lower coverage and are evaluated after the region noise passes.
- **DefaultPreset Ice Caves now also appear below Deep Frozen Ocean.** `RequireColdSurface: true` replaces `MaxSurfaceTemperature: 0.0`, so the frozen oceans count as cold whatever their `BiomeTemperature` (Deep Frozen Ocean uses 0.5, as in vanilla), and Snowy Beach (0.05) is admitted too. Ice Caves has the lowest priority, so the other cave biomes are unchanged. DefaultPreset does not use the climate limits yet: vanilla 26.4's climate noises put humidity above 0.7 in about 0.1 % of columns, so vanilla's box values gate Lush Caves out almost entirely; vanilla reaches its cave-biome volume by nearest-parameter selection, not by the boxes. `MinorVersion` 10 → 11.

**2026-12-18 — Underground material rules**

- **New biome setting `UndergroundMaterialRule`** (registry key of a material rule, default empty = none). The rule decides the rock of every block whose stored biome is this biome: it runs on stone and deepslate after the terrain fill and before noise caves are carved, as vanilla's material rule shares the column fill with carving. Where the rule returns nothing, the stone or deepslate stays; blocks that a large ore vein takes keep the vein, as in vanilla. The biome is the chunk's per-block biome, the one F3 and feature biome filters read. The rule is referenced directly, so vanilla's `biome_is minecraft:…` condition, which never matches an OTG biome key, is not involved. Blocks count as deep inside dry rock: stone-depth floor/ceiling and steep conditions never hold, `water` conditions always hold. `above_preliminary_surface` is not supported (OTG gives material rules no preliminary surface, so it holds above about Y -5). Presets without the setting generate unchanged.
- The material pass and noise carving share one sampling of the large ore veins per chunk, and the pass reuses the chunk's biome set that vanilla hands to the terrain fill, so chunks with a rule biome no longer sample the veins twice.
- **DefaultPreset Ice and Sulfur Caves use vanilla's band rules.** Ice Caves sets `minecraft:overworld/ice_cave_bands` (packed ice and calcite bands on `ice_cave_gradient`) instead of the packed-ice `StoneBlock` and `Ore()` calcite veins; Sulfur Caves sets `minecraft:overworld/sulfur_cave_bands` (sulfur and cinnabar bands on `sulfur_cave_gradient`) instead of `Ore()` sulfur and cinnabar. The `ice_cave_ore_*` features still put their stone or deepslate blobs into the bands. `MinorVersion` 9 → 10 updates installed copies.

**2026-12-18 — Underground biome diagnostics**

- **Fixed: the OTG biome line on the debug screen (F3) showed the wrong biome.** It passed block coordinates to a lookup that expects noise (quart) coordinates, so it sampled 4× too far from the origin, and it ignored Y, so it never showed an underground biome. `Biome` is now the surface biome at the player's column, and the new `Biome 3D` line is the biome the biome source resolves at the player's noise cell, underground biomes included.
- **New debug line `Solid surface`:** the column's solid-surface height (one above the top solid block of the terrain noise; water is not surface, so over the sea it is the sea floor), the player's depth below it in blocks and the same depth on vanilla's scale, `d = (surface - y) / 128`. The estimate interpolates the terrain noise exactly like the terrain fill, so it does not see caves or carvers that open the surface. Underground biome placement does not use it yet, so underground biomes in existing worlds generate unchanged.
- **Fixed: structure placement read a distorted terrain surface.** The base column behind `getFirstFreeHeight`/`getFirstOccupiedHeight` passed the terrain noise corners to `lerp3` with Y and Z swapped, so within each 8-block noise cell the surface did not follow the terrain and leaned towards the neighbouring noise column. It now interpolates like the terrain fill. In newly generated chunks this changes where vanilla structures are placed vertically: jigsaw structures such as villages and outposts (start and terrain-matching pieces); mansions (corner heights); oversized shipwrecks (lowest or mean corner height); ruined portals; badlands mineshafts. For desert pyramids and jungle temples it changes eligibility (their lowest corner against sea level) and the Y at which they check their biome; for igloos, swamp huts, ocean ruins, buried treasure, ocean monuments and all other shipwrecks, beached ones included, it only changes the generation point, i.e. the Y at which the structure checks its biome. All of these take their Y from the real heightmap when their pieces are placed (the monument sits at a fixed Y 39). Already generated chunks and existing structure starts keep their positions; underground biome placement is unchanged.

**2026-12-18 — DefaultPreset Ice Caves**

- **Added Ice Caves to DefaultPreset** (`Biomes/Underground/IceCaves.bc`, vanilla `minecraft:ice_caves`). The underground biome appears between Y -64 and 20 below surface biomes with `BiomeTemperature` ≤ 0.0, the counterpart of vanilla's frozen-band placement. It takes about 15 % of that volume (vanilla's share there, measured with vanilla's own climate parameter list) and comes after Deep Dark, Lush, Sulfur and Dripstone Caves in priority, so they keep their volume. The rock is packed ice (`StoneBlock`) with `Ore()` calcite veins for vanilla's calcite bands (vanilla rock is about 83 % packed ice and 15 % calcite). Vanilla's band material rule only matches the `minecraft:ice_caves` key, so it does not apply to an OTG biome. Features are vanilla's own, one `Registry()` per placed feature and step (ice cave ores, icicles, ice crystals, snow layers, crevasses); mobs come from `minecraft:ice_caves`. Placement OTG cannot express: vanilla restricts Ice Caves to ocean continentalness and a weirdness band, while here it follows its own region noise under any frozen-band surface. Deep Frozen Ocean (temperature 0.5 like vanilla) is not admitted. `MinorVersion` 8 → 9 updates installed copies.
- **Dripstone and Sulfur Caves keep their placement.** Vanilla 26.4 limits them to humidity -1.0..0.7 only because multi-noise entries may no longer overlap, which hands the overlap to Lush Caves (humidity 0.7..1.0). OTG has no humidity parameter (`MaxSurfaceWetness` compares the surface biome's downfall, which does not track vanilla humidity) and already resolves overlaps with `UndergroundPriority`: Lush Caves (10) wins over Sulfur (15) and Dripstone (20), the same precedence vanilla now encodes.

**2026-12-18 — Ported to Minecraft 26.4.1**

Targets Minecraft 26.4.1, Fabric API 0.170.0+26.4.1, NeoForge 26.4.1.3-beta and Cardinal Components API 8.2.0. Terrain generation is OTG code and unchanged. Verified so far: the build and a headless dev server on Fabric and NeoForge that creates an `otg:otg_default` world; not yet checked in game.

- **Carvers on 26.4.** Vanilla now carves inside its own column fill, which OTG does not use, so OTG applies the carving mask to the finished chunk as before, with vanilla's new mask bounds. Dirt under carved-away grass still gets the material rule's top material.
- **No default block in noise settings.** OTG's material rule ends with the preset's `DefaultStoneBlock`, as vanilla's overworld rule now ends with stone.
- **Base column instead of base height.** Structure placement reads the surface from the generator's noise column (top block or top solid block), as vanilla 26.4 does.
- **Commands use Minecraft's argument and suggestion wrappers.** Brigadier's plain types now make command registration throw, which stopped the server from starting.
- **Editor 3D preview uses the 26.4 terrain renderer** (vertices in a texel buffer). Editor screens follow the new GUI render signature.

## Minecraft 26.3 — Fabric + NeoForge

**2026-10-22 — Vanilla-style surface cave entrances**

- **New preset setting `NoiseCaveSurfaceEntranceGradient`** (default `0.0` = off, range `0.0`–`1.0`, modern caves only). Above `0.0`, entrance tunnels and noodle caves ignore `NoiseCaveSurfaceSuppressionRange` and open onto the surface the way vanilla blends them with its terrain density: entrance tunnels are interpolated per cell from corners holding `min(gradient * depth, 5 * entrances)`. Cheese and 2D spaghetti caves stay suppressed. Entrances open only in dry-land columns, so ocean, river and lake floors are not holed under the water. The default skips the new code path, so presets that do not set it generate as before.
- **DefaultPreset caves open to the surface like vanilla.** `NoiseCaveSurfaceEntranceGradient: 0.2`, about the vanilla 26.3 entrance rate. `MinorVersion` 7 → 8 updates installed copies.

**2026-10-22 — DefaultPreset terrain shape follows vanilla 26.3**

- **Per-biome terrain fracture.** New biome settings `BiomeFractureHorizontal` and `BiomeFractureVertical` (default `1.0`) multiply the preset's effective `FractureHorizontal`/`FractureVertical`, so one biome can have finer or broader terrain noise than its neighbours. Where biomes with different values meet, the noise is sampled once per value and blended by weight, instead of blending the frequency itself, which would stretch terrain away from the origin.
- **Biome jaggedness for sharp peaks.** New biome settings `Jaggedness` (default `0`, off with no noise cost) and `JaggednessScale` (default `1.0`, at most `1.5` because finer ridges alias on the 4-block noise grid) add a seeded ridged term `(1 - |n|)²` to the column height. `1.0` gives crests up to about 8 blocks and lifts the whole biome by about 4 blocks on average.
- **Roughness mask.** New preset settings `RoughnessMaskFloor` (default `1.0` = off), `RoughnessMaskScale` (`1024` blocks), `RoughnessMaskCoverage` (`0.35`) and `RoughnessMaskTransition` (`0.3`) add a seeded low-frequency 2D mask that splits the world into smooth and rough zones with soft borders, like vanilla's erosion noise. Smooth zones scale the terrain noise amplitude and `Jaggedness` down to the floor; noise frequency and `BiomeHeight` are untouched, and smooth zones sit somewhat lower on average. The biome setting `BiomeRoughnessMask` (default `1.0`, `0` = always rough) lets a biome opt out. All new terrain settings default to the old behaviour: default terrain is bit-identical and the mask costs nothing when off.
- **DefaultPreset terrain looks like vanilla 26.3.** Mountain biomes cover about 7 % of land instead of 22 % and reach vanilla heights. Land is mostly gently rolling, with separate zones of broader, taller hills, instead of uniformly low terrain. Measured against vanilla without caves: 47.5 % of the land has noticeable bumps (44.5 % in vanilla, 35.7 % before), local relief 24 (22), land below sea level 23.2 % (20.8 %). Lowland steep steps stay about 30 % below vanilla, and inland water forms wide basins rather than vanilla's river network. Chunk generation is about 7 % slower. `MinorVersion` 7 updates installed copies.
- **Fixed: the editor terrain preview used horizontal noise scale 0 for legacy presets** such as DefaultPreset, because it skipped the generator's legacy `+1` conversion of `FractureHorizontal`/`FractureVertical`. It now uses the generator's effective values and clamps the new terrain settings to the same ranges, and it applies the roughness mask.

**2026-10-21 — DefaultPreset follows vanilla 26.3**

- **DefaultPreset decoration is vanilla.** All 79 surface and underground biome configs replace the hand-tuned resource lines with one `Registry()` entry per vanilla placed feature of their 26.3 counterpart, in vanilla's generation step. Preset `MinorVersion` 4 → 5.
- **DefaultPreset colours, sounds, climate and mobs are vanilla.** Sky, fog, water, water-fog, grass and foliage colours, grass colour modifiers, music and ambient sounds, temperature and downfall, and mob spawning (corrected `InheritMobsBiomeName`, inheritance for Dripstone and Lush Caves). `RespawnAnchorWorks: false` as in the vanilla overworld.
- **DefaultPreset surface blocks follow the 26.3 material rules.** Gravel patches on stone shores, calcite bands on stony peaks, packed ice, ice patches and a packed-ice/snow under-surface on frozen peaks, powder snow on snowy slopes and in groves, podzol/coarse-dirt bands in old-growth taiga, gravel/stone bands on windswept gravelly hills, stone patches on mountain edges, mud in the mangrove swamp. Thresholds are area-matched to the vanilla rules because OTG's surface noise has a different scale.
- **DefaultPreset water biome floors are vanilla.** River and Frozen River beds are dirt. Ocean, Deep Ocean and the Cold, Frozen and Lukewarm families have grass on dry floors, gravel (sand for Lukewarm) on submerged floors and stone below; the Cold Ocean gravel-to-sand beach replacement is gone.
- **Added Pale Garden, Dappled Forest and Sulfur Caves to DefaultPreset.** Pale Garden is an isle inside Dark Forest, Dappled Forest joins the cold biome group, Sulfur Caves is an underground biome with an ore-based stand-in for the sulfur bands. Shattered Savanna is reachable through the hot biome group.
- **DefaultPreset structures are the vanilla 26.3 sets of each counterpart biome** (trial chambers, trail ruins, the ancient city in the Deep Dark, mountain ruined portals, village, igloo, outpost, temple and shipwreck sets); structures vanilla does not place in a biome are switched off. Underground biomes carry their own structure settings.
- **DefaultPreset cleanup.** Desert's border biome is `Badlands` (was the non-existent `Mesa`), the `IsleBiomes` entry `Cold Taiga Hills` is `Snowy Taiga Hills`, and stale resource-queue comments are gone from the cave biome configs.
- **DefaultPreset land, ocean and coast shares follow vanilla 26.3.** `OldLandRarity: true` restores legacy `LandRarity` semantics (~30 % ocean instead of almost none) and `RiverRarity: 4` makes rivers about four times denser. Deep ocean fills open ocean away from coasts (~10 % of the world), beaches are half as wide, and coasts next to mountain biomes get Stone Shore.
- **Deep oceans take the deep variant of the local ocean temperature.** New preset settings `DefaultDeepOceanBiome` and `DefaultDeep{Warm,Lukewarm,Cold,Frozen}OceanBiome`; before, Deep Ocean overwrote all four variants, so they never generated.
- **Ocean temperature thresholds per preset.** New settings `WarmOceanThreshold`, `LukewarmOceanThreshold`, `ColdOceanThreshold`, `FrozenOceanThreshold` and `OceanTemperatureOnUngroupedLand` (inland seas take temperature variants). DefaultPreset uses them, so the warm/lukewarm/cold/frozen shares match vanilla and deep warm water generates as Warm Ocean.
- **Negative biome temperatures (-2..2) like vanilla.** DefaultPreset carries vanilla's values (frozen peaks -0.7, snowy taiga -0.5, snowy slopes -0.3, grove -0.2). Underground biome `MinSurfaceTemperature`/`MaxSurfaceTemperature` accept -2..2 too; an inverted temperature or wetness pair is swapped with a WARN.
- **Axolotl and underground water creature spawn categories.** `InheritMobsBiomeName` now brings axolotls and glow squids in from lush and dripstone caves.
- **`Registry()` features keep the order written in the `.bc` file.** The order check builds the same graph as Minecraft's `FeatureSorter`, template biomes included, so presets mixing OTG and template biomes no longer crash with "Feature order cycle found". Only the conflicting step of the conflicting OTG biome is re-sorted (one WARN per changed step); a cycle only template biomes could resolve is an ERROR, and Minecraft's own check runs over the final biome set.
- **New `VanillaBiome` biome setting.** The biome joins every tag of its vanilla counterpart and inherits its environment attributes and climate (precipitation, temperature modifier read through a mixin, so it works on NeoForge); explicitly configured sky and water-fog colours win. An empty `AmbientSound`, `MoodSound`, `AdditionsSound` or `Music` inherits the counterpart's value and `none` disables it, stable across OTG's config rewrite. Counterparts from another dimension are rejected with a warning. Ocean monuments, trial chambers, trail ruins, ancient cities, abandoned camps, mob variants and vanilla ambience work again, deserts and badlands no longer rain, frozen oceans freeze. DefaultPreset biomes declare their counterpart.
- **OTG's snow/ice pass is skipped where vanilla's `freeze_top_layer` runs.** The decision is made once per chunk from the biome at the chunk origin, exactly like the vanilla feature's biome filter.
- **Fixed: `/locate structure minecraft:monument` and other radius biome searches could trip the watchdog.** The biome lookup computes the surface height for underground biomes only when it can change the answer, and structure placement skips positions that cannot change the result; nearest-monument search on DefaultPreset dropped from about 6 minutes to about 35 seconds, with identical biomes.
- **Ravines in modern-caves presets.** With `RavinesEnabled: true` the vanilla `minecraft:canyon` carver runs in every biome with vanilla seeding, on top of noise caves.
- **The aquifer of vanilla carvers reads OTG's terrain height** (surface estimate and deep dark depth) instead of vanilla's, so carvers on land are dry and those under rivers or seas fill with water as in vanilla.
- **Chunk generation is about 3× faster.** Terrain (noise, surface, caves, carvers) runs on the background worker pool like vanilla, and block lookups no longer build a block-state string per block. Generated worlds are unchanged.

**2026-10-20 — Ported to Minecraft 26.3 (Java 25), straight from 1.21.1**

Biome layout and terrain shape stay OTG code in `common/*`, unchanged: the `SnapshotCli` terrain snapshot (seed 12345, DefaultPreset) is identical to the 1.21.1 build. The platform layer was rewritten for the 26.3 APIs. Verified on Fabric and NeoForge dedicated servers (dev and production jars), on both clients (editor, 3D previews, world creation), and by opening a 1.21.1 world on 26.3.

- **Toolchain moved to Java 25, Gradle 9.6 and Minecraft 26.3.** Gradle 9.6.0 wrapper, Architectury Loom 1.17.493, architectury-plugin 3.5.170, Shadow 9.6.1, foojay resolver 1.0.0, Lombok 1.18.48 (1.18.32 cannot run on JDK 25 javac); `java_version` and the `common-test` toolchain are 25. Dependencies: Fabric Loader 0.20.1, Fabric API 0.164.0+26.3, NeoForge 26.3.0.94, Cardinal Components 8.1.0; version 0.8.0-dev1. MC 26.3 ships unobfuscated, so the platform modules apply `dev.architectury.loom-no-remap`: no mappings, plain `implementation`/`api` instead of `mod*` configurations, no `remapJar` (the shadow jar is the production jar), and the access widener headers use the `official` namespace. The Fabric shared-refmap injection in `shadowJar.doLast` is gone with intermediary. Fabric now declares its access widener in `fabric.mod.json`, which `remapJar.injectAccessWidener` used to do. Unused `architectury_version` removed. `common/*` sources are unchanged and the `SnapshotCli` terrain snapshot (seed 12345, DefaultPreset) is identical to the 1.21.1/Java 21 baseline. `platforms/*` do not compile yet; later port commits fix them.
- **Mechanical 26.3 renames and non-worldgen server code.** Pure renames across `platforms/*`: `ResourceLocation`→`Identifier` (`ResourceLocationException`→`IdentifierException`), `ResourceKey.location()`→`identifier()`, `javax.annotation.Nullable`→`org.jspecify.annotations.Nullable` (type-use, so qualified types read `Outer.@Nullable Inner`), `registryOrThrow`/`getHolderOrThrow`/`getHolder`/`registry`→`lookupOrThrow`/`getOrThrow`/`get`/`lookup`, `DirectionProperty`→`EnumProperty<Direction>`, `FarmBlock`→`FarmlandBlock`, `RedStoneWireBlock`→`RedstoneWireBlock`, colored blocks `Blocks.WHITE_WOOL`→`Blocks.WOOL.white()` (`ColorCollection`; `*_TERRACOTTA`/`*_SHULKER_BOX` live in `DYED_TERRACOTTA`/`DYED_SHULKER_BOX`), `BlockTags.SNOW_LAYER_CAN_SURVIVE_ON`→`SUPPORT_OVERRIDE_SNOW_LAYER` (same contents), `VanillaRegistries.createLookup`→`createWorldLookup`, `GameRules` and `DensityFunction(s)` package moves, `DimensionTransition`→`TeleportTransition`, `MobSpawnType`→`EntitySpawnReason`, record `ChunkPos.x/z`→`x()/z()`. Commands, portals, dimensions, materials and NBT conversion now compile against 26.3: commands require `Commands.LEVEL_GAMEMASTERS` (the old permission level 2), teleports use the 8-argument `teleportTo` with an empty relative set, world spawn comes from `getRespawnData().pos()`, `getMin/MaxBuildHeight` became `getMinY`/`getMaxY` (the latter inclusive, so loops were adjusted to keep the same range), the portal block overrides the new `entityInside` signature, and the NBT bridge reads values from the record-based tags. Runtime dimension creation drops the removed chunk-progress listener and delegates `DimensionType` construction to `OTGRegistryHelper`, so the 26.3 dimension type mapping is written once, in the registry port.
- **Biomes on 26.3.** `BiomeFactory` builds biomes with `HolderGetter<WorldCarver>`. Fog, water fog and sky colors, ambient/mood/additions sounds, music and the creature world-gen spawn probability (0.1) are now biome environment attributes instead of `BiomeSpecialEffects`/`MobSpawnSettings` fields. Ambient sounds are always set and every mob category is always defined, so the biome's `.bc` values keep replacing the dimension's as they did in 1.21.1. Biome music keeps the creative track. Mob inheritance reads vanilla parents' `natural_mob_spawns`. `SharedOTGBiomeProvider` implements `BiomeResolver` via `createResolver`.
- **OTG chunk generator and noise router on the 26.3 terrain pipeline.** `buildTerrain` runs OTG noise fill, surface, noise caves and carvers in their pre-26.1 order. Vanilla carvers fill a carving mask, and the `NoiseChunk` is only built when that mask is non-empty, which keeps the lazy carver optimisation. The router uses the 8-field layout with an explicit `minecraft:beardifier`. Aquifers became `Optional<Aquifer.Config>`, ore veins became `ore_vein` material rules, and `weird_scaled_sampler` became `interval_select`. OTG noise parameters are registered as legacy-normalized `NormalNoise`. Noise caves are sampled through compiled density samplers on a stepped corner volume; float precision shifts cave shapes slightly.
- **Per-dimension GameRules on the registry-backed 26.x rule API.** `LevelGameRulesMixin` hooks `ServerLevel.getGameRules()` (`Level#getGameRules` no longer exists). OTG's pre-26.1 rule names map onto the new rules exactly like vanilla `GameRuleRegistryFix`: `DoFireTick` → `fire_spread_radius_around_player` 0/128, `DisableRaids`/`DisableElytraMovementCheck` inverted, the removed `SpawnChunkRadius` ignored with a warning, integer values clamped to the rule range. Per-dimension rules persisted by 1.21.1 worlds migrate on load instead of resetting to defaults.
- **Vanilla features through the 26.3 `worldgen/feature` registry.** Tree(), fossils and dungeons are placed with `Feature.place`, which replaces configured features. Registry() ids renamed since 1.21.1 resolve through `LegacyFeatureIds`: `oak_bees_0002`, `fancy_oak_bees_0002` and `trees_birch_and_oak` map to their `*_leaf_litter` successors, so those trees now also place leaf litter (and rare fallen trees) as vanilla does, and `single_piece_of_grass` maps to `grass`. An unknown or malformed Registry() id (e.g. the removed `seagrass_simple`) logs one WARN per id per preset load and is skipped, instead of an ERROR for every biome.
- **Registries, dimension types and tags on 26.3.** OTG presets are registered at the head of `RegistryDataLoader`'s load-completion lambda, before the world registries freeze. OTG DimensionTypes map UltraWarm/Natural/BedWorks/RespawnAnchorWorks/PiglinSafe/HasRaids to environment attributes and take skybox, lighting, timelines, music and clock from the vanilla type named by EffectsLocation. `FixedTime` becomes `has_fixed_time` plus a frozen `otg:fixed_time/<t>` copy of the vanilla day timeline. Noise settings use a material rule (the vanilla overworld rule with OTG ore veins) and `Optional<Aquifer.Config>`. OTG world preset and biome tags (`minecraft:normal`, `has_structure/*`, `BiomeTagResolver`) are re-applied from `updateComponentsAndStaticRegistryTags()`, so they also survive `/reload`. `ServerLevelSleepMixin` is dropped because sleeping in 26.3 advances the shared clock natively. Stale access-widener entries are removed.
- **Fabric and NeoForge platform modules on 26.3.** The Fabric portal player component implements the Cardinal Components 8 `CardinalComponent` (`readData(ValueInput)`/`writeData(ValueOutput)`) with the same keys and defaults. Portal blocks on both loaders set their block id on `BlockBehaviour.Properties` before construction (Fabric `setId`, NeoForge `DeferredRegister.Blocks.registerBlock`), because 26.3 otherwise fails at startup with "Block id not set".
- **Fixed: DefaultPreset referenced seven `Registry()` ids that had not been placed features since 1.18** and were silently skipped. They now point at their 26.3 successors: `birch_other` → `trees_birch_and_oak_leaf_litter` (Forest, Wooded Hills) / `trees_birch` (Birch Forest), `plain_vegetation` → `trees_plains`, `forest_flower_trees` → `trees_flower_forest`, `patch_berry_sparse` → `patch_berry_rare`, `cave_vine` → `cave_vines`. `moss_patch` and `dripleaf` were dropped from LushCaves because `lush_caves_vegetation` and `lush_caves_clay` already place them. Preset `MinorVersion` 3 → 4 so existing installs re-extract it.
- **Fixed: legacy cave carver filter.** It compared `ResourceKey.toString()` with plain ids, so any template biome turned OTG caves and ravines off and ran vanilla cave/canyon instead. Even with matching ids, a default canyon would also have disabled OTG caves. Now only a non-default carver disables OTG carvers (canyon-type → ravines, any other → caves), and default vanilla carvers are always replaced by OTG's. This changes world output for legacy-cave presets that use template biomes.
- **Fixed: `/gamerule` inside an OTG dimension with custom rules was lost on restart.** 26.x applies the command to that dimension's rules. Those rules are now persisted to `otg_world_data.json` on world save and on shutdown, so they survive restarts and keep overriding the preset and WorldPreset layers. Dimensions without OTG rules behave like vanilla. Rules stored by 1.21.1 are rewritten in the 26.x id format on the first save.
- **Client editor and 3D previews on the 26.3 renderer.** Section meshes are built with vanilla `ModelBlockRenderer`/`FluidRenderer` into `ChunkSectionLayer` GPU buffers. The viewport renders into an offscreen texture during GUI extraction and is blitted into the deferred GUI, like vanilla picture-in-picture, with a reversed-Z orbit projection. Screens use `GuiGraphicsExtractor`/`extractRenderState` and `MouseButtonEvent`. Text colours without an alpha byte gained an explicit 0xFF alpha, because 26.3 drops alpha-0 text. The world preview's Surface/Caves stages merged into one Terrain stage, as 26.3 merged those chunk statuses.
- **Fixed (smoke test): unsafe worldgen reads.** `SharedWorldGenRegion.setBlock` only recomputes connection shapes (panes, fences, walls) when all horizontal neighbours lie inside the WorldGenRegion write zone. 26.1+ logs an ERROR ("Detected unsafe terrain read during worldgen") for every read outside it, for example when an underground lake reached the zone edge.
- **Fixed (smoke test): production jars unpacked no preset.** Unpacking now creates the parent directory of each file. Shadow 9 writes jar directory entries after the files, so 0.8.0 production jars unpacked no preset and fell back to a vanilla world.
- **Fixed (smoke test): the NeoForge production jar did not start.** It now relocates its `META-INF/services` files together with Jackson (`mergeServiceFiles()`). FML 12 validates service providers as module `provides` and refused to start with the unrelocated Jackson service files.
- NeoForge: `neoforge.mods.toml` uses `bannerFile` instead of the `logoFile` key, which FML 12 deprecates.
- **DefaultPreset trees and berries match vanilla 26.3.** Forest, Wooded Hills, Birch Forest and Flower Forest place exactly the vanilla tree feature of their biome (`trees_birch_and_oak_leaf_litter`, `trees_birch`, `trees_flower_forest`) instead of an OTG `Tree()` stacked on top of it, and Forest no longer places `trees_plains`, which vanilla forests do not have. Plains and Sunflower Plains keep vanilla `trees_plains`. The old-growth (giant) taigas use vanilla `patch_berry_common` instead of `patch_berry_rare`.
- **Build: service files are merged and relocated in both platform jars.** `META-INF/services` merging moved from the NeoForge shadowJar into the shared platform convention, so the Fabric jar no longer ships unrelocated `com.fasterxml.jackson.*` service files. Duplicates under `META-INF/services/**` are now included: with Shadow 9's default `EXCLUDE` strategy, the merge only ever saw the first copy of each file and silently dropped `YAMLFactory` and `ObjectMapper` from the Jackson service files.
- **Fixed (client test): editor panels covered their own widgets.** The property grid, the BO browser left panel, the WorldPreset dimension cards and the GameRules list now render before their widgets. The 26.3 GUI draws strictly in submission order, so the panels had hidden every text property value. The property-grid dropdown is drawn as an overlay after the widgets.
- **Fixed (client test): the GameRules list keeps its scroll position and search text** (WorldPreset GameRules tab and the per-dimension override editor). Scroll and filter changes swap only the numeric EditBoxes instead of rebuilding the screen.
- **Fixed (client test): the DimensionPreset wizard keeps keyboard focus in Display Name** while it refreshes the suggested folder and registry names.
- **Fixed (client test): world preview navigation and cleanup.** Back returns to the editor screen that opened the preview instead of the title screen. Regenerating deletes the previous temporary `otg-preview-*` save instead of leaving it in the singleplayer list.
- **Fixed (client test): property-grid text fields were limited to 32 characters**, which truncated long descriptions, BiomeTags and CustomHeightControl lists on load and on save.
- Build: NeoForge dev runs put `platforms/shared` into Loom's `main` mod group, so `runClient` loads the shared mixin configs instead of crashing at bootstrap.
- **Vanilla ore veins.** OTG terrain now places vanilla's large ore veins (iron with raw iron blocks and tuff in the deepslate band, copper with raw copper blocks and granite above it). The preset's ore-vein material rules were built but only reached the carver top-material path, so OTG worlds had no veins at all. Veins are placed after noise caves and before carvers using vanilla's `OreVeinRule` logic; presets with veins disabled are unchanged.
- **One jar for Fabric and NeoForge.** `./gradlew build` also produces `build/distributions/otg-<version>.jar`, merged with Forgix 2.0.0, which runs unchanged on both loaders. It is the only artifact `build` puts in `build/distributions`; per-loader jars remain available through `:platforms:<platform>:copyPlatformJar`. `verifyMergedJar` fails the build when a mixin config or loader metadata references a missing class, or when a shared mixin package contains a nested class (enum switch, anonymous class), which Forgix would break.

## Minecraft 1.21.1 — Fabric + NeoForge

**2026-07-21 — Fixed: `CustomStructure.hashCode()` ignored position, making structure loading 55× slower than it needed to be**

Loading a large world's structure data took ~30 s on the production server. Profiling the real region files (248,306 structures, 78 files, 10 MB decompressed) showed where it went: decompression 41 ms, parsing 108 ms, filling `worldInfoChunks` 71 ms — and **merging 17,302 ms**. The merge is nothing but `HashMap` lookups, so the map was the problem, not the algorithm.

`CustomStructure.hashCode()` mixed in the start position with `(int) (v ^ (v >>> 32))`, the idiom for hashing a `long`. `getX()`/`getY()`/`getZ()` return `int`/`short`, and on an `int` the shift distance is masked to `32 & 31 == 0`, so the expression evaluated to `v ^ v == 0`. All three coordinates contributed exactly nothing and the hash was a function of the bo3 name alone — every structure sharing a name collided into one bucket, turning each lookup into a scan. `equals()` compares name *and* position, so the map still behaved correctly, just at a fraction of the speed.

Hashing the coordinates directly takes the same load from **17,581 ms to 321 ms**. Verified by replaying both versions over the production region files and fingerprinting the results: 247,034 merged structures with identical chunk lists (`71dbe707…`) and an identical 532,828-entry `worldInfoChunks` grid (`b03ad820…`) either way — same behaviour, 55× faster. The save path groups structures in `HashMap`s the same way every few minutes on the server thread, so it benefits too.

Also fixed while in there: `hashCode()` dereferenced `start` unconditionally, while `equals()` explicitly handles a null start (bo3's that only add spawners/particles/moddata, saved under the name "NULL"). Hashing one of those threw an NPE — reachable from the save path. They only ever equal themselves, so they now hash by identity.

This supersedes the on-demand region loading that was noted as outstanding: at 0.3 s per world there is nothing left to defer.

**2026-07-21 — Fixed: teleporting could freeze the server for 30 s and drop players through the world**

Structure data was still loaded lazily, by whichever chunk decoration touched a dimension first. On a production server that decoration was the one the server thread was blocked on while a player walked back through a portal: the level change at 21:35:30 triggered `Loading structure data` one second later, the load ran 30.2 s, and the tick loop reported `Running 31688ms or 633 ticks behind` 0.6 s after it finished. For those 30 s the client received no chunks and no position corrections, so the player fell through terrain that had not arrived yet. The server had been up 22 minutes at that point — nothing had needed the cache until the teleport did, which is exactly why it hit mid-session instead of at boot.

`StructureCacheWarmer` now loads every OTG dimension's structure data on a low-priority daemon thread as soon as the server has started, from `DimensionManager.initialize`, so the lazy path in `getStructureCache()` is only a fallback. Warming is sequential on one thread by design: the six-way parallel load seen before the previous fix took ~100 s in total against ~56 s for a single load, i.e. concurrent loads only thrashed the disk. The freeze window is not gone in theory — a decoration during the warm still blocks on the same lock — but it moves from an arbitrary moment mid-session to the seconds right after boot, before players have moved anywhere.

The load itself was still ~30 s at this point; the entry below cuts it to a fraction of a second, which leaves the warmup as belt-and-braces rather than the load-bearing fix.

**2026-07-21 — Fixed: minute-long server freeze when structure data is first loaded**

Entering a dimension with a large accumulated structure library froze the server thread for the better part of a minute — measured at 57.9 s ("Running 57868ms or 1157 ticks behind") on a production server with a 240k-structure Biome Bundle world. Only `max-tick-time` having been raised from its 60 s default kept the watchdog from killing the server outright. Two independent defects, both on the lazy load path from `applyBiomeDecoration` → `getStructureCache()`:

- **`mergeRegionData` was quadratic.** For every structure whose key already existed in the merged output it allocated `new HashSet<>(output.entrySet())` — a full copy of the accumulated map — and scanned it linearly, purely to retrieve the stored key instance that `HashMap` will not hand back. On the sample world that is 1,291 duplicate keys × a ~240k-entry map = **183 million entry copies and roughly 12 GB of garbage per load**, which is where the stall (and the GC thrashing around it) came from. The stored key is now tracked in a parallel canonical-key map, making the lookup O(1). Replaying both algorithms over the real region files produces byte-identical results — same keys, same stored instances, same coordinate lists, same merge calls — in BO3 and BO4 modes alike.
- **`getStructureCache()` had no synchronization.** Chunk decoration runs on many generator threads at once, so they all saw a null cache and each built their own, loading and parsing every region file in parallel; **six concurrent loads were observed in production**, multiplying both the CPU cost and the resident structure data. Two crashes on the same server show `Loading structure data` with no matching `Loading done`, i.e. the server died mid-load. Now a double-checked lock, so exactly one load happens without serializing the decoration hot path.

Still outstanding: `loadStructureData` reads every region file up front rather than on demand (long-standing TODO in the code), so the one remaining load is still larger than it needs to be.

**2026-07-19 — Fixed: OTG biomes carried no biome tags, so modded ores and mob spawns never applied**

Verified empirically on a production server: the same modset placed `create:zinc_ore` in ~35% of chunks of a vanilla-biome dimension while the OTG overworld had zero — tag-targeted biome modifiers (`#minecraft:is_overworld`, `#c:is_overworld`, …) simply never matched OTG-created biomes, which carried no tags at all beyond `minecraft:has_structure/*`. The `.bc` `BiomeTags` setting only ever fed OTG-internal booleans and the `OTGBiomeTagPath` convention-tag enum sat completely unused, despite the docs claiming mods could identify biomes by these tags.

- New `BiomeTagResolver` maps each biome config's `BiomeTagSettings` to real registry tags: the dimension tag from `BiomeType` (`minecraft:is_overworld`/`is_nether`/`is_end` + the `c:` counterpart — bound for every OTG biome, even with no `BiomeTags` set), vanilla `minecraft:is_*` category tags where one exists (forest, taiga, jungle, mountain, hill, ocean, deep_ocean, river, beach, badlands, savanna), and the `c:` convention tags other mods target (categories, climate families with per-dimension sub-tags, tree types, `primary_wood_type/*`).
- Binding reuses the existing structure-tag injection point (`WorldPresetTagsMixin`, after `updateRegistryTags`) — both tag sources now feed a single `bindTags` call, with duplicate-holder guarding. Biome modifiers (NeoForge) and Fabric's tag-based biome selectors run after tag binding, so modded ores and mob spawns now land in OTG biomes on both platforms.
- Template biomes (`TemplateForBiome: true`) are untouched — they already reuse fully-tagged registered biomes.
- Note for existing worlds: features added by biome modifiers only affect newly generated chunks; mob spawning picks up immediately everywhere.

Verified on a dev Fabric server: `/locate biome #minecraft:is_overworld` and `#c:is_overworld` now resolve to OTG biomes (`otg_default:stony_peaks`), category tags too (`#minecraft:is_taiga` → `otg_default:grove`).

**2026-07-19 — Fixed: sleeping in a non-overworld dimension never advanced time (vanilla MC-188578)**

Sleeping in any dimension except the overworld completed the sleep, woke the players — and left it night, indefinitely. Vanilla routes the sleep time-skip through `ServerLevel.setDayTime`, which delegates to the level's `ServerLevelData`; every non-overworld level (OTG dimensions and vanilla/datapack custom dimensions alike) is backed by `DerivedLevelData`, whose `setDayTime` is an empty no-op. `wakeUpAllPlayers()` then runs unconditionally, hence the wake-up-to-the-same-night loop.

A shared mixin (`ServerLevelSleepMixin`) redirects the sleep-block call site to apply the skip to the overworld's level data — day time is global in Minecraft, so this matches what sleeping in the overworld does. The redirect is deliberately scoped to that one call site: delegating `DerivedLevelData.setDayTime` wholesale would also un-no-op the per-tick `tickTime()` increment and make time advance once per dimension per tick. Levels with their own primary `ServerLevelData` (per-dimension-time mods) are left untouched, and `/time set` is unaffected (it already iterates all levels). Applies to both platforms.

**2026-07-17 — Fixed: `IllegalStateException: Adding duplicate key otg:otg_default` crashed world create/load**

Creating or loading any world hard-crashed on `RegistryDataLoader.load` (regression from the 0.7.x WorldPreset-YAML feature). `loadOTGPresets` registered world presets through two paths into the same `WORLD_PRESET` registry with no shared collision policy: the per-DimensionPreset auto-registration (`otg:<registryName>`) and the WorldPreset-YAML loop (`otg:<normalizeId(DisplayName)>`). The shipped `Default.yaml` (`DisplayName: "OTG Default"`) normalizes to `otg_default`, the same key the built-in `DefaultPreset` already claimed → the second `register()` threw.

- **WorldPreset YAMLs now take precedence.** YAML configs are loaded up-front and the ids they claim are collected; the per-DimensionPreset auto-registration defers (logs and skips) any id an explicit YAML will register. So editing `Default.yaml` (its Nether/End/GameRules/Settings) actually takes effect instead of being silently shadowed by the auto-registered preset.
- **Both registration paths are now collision-guarded** — a `containsKey` check turns any future duplicate (from any id source) into a warning instead of a hard crash. Works identically on Fabric and NeoForge.

### Release: 0.7.1-dev1

---

**2026-07-17 — Modern caves performance (~5× faster chunk generation)**

DefaultPreset generated chunks several times slower than presets without `UseModernCaves` (e.g. Biome Bundle). Measured per-chunk on a 16-worker dev server, marginal steady state, before → after:

| Phase | before | after |
|---|---|---|
| fillFromNoise | 80–96 ms | **12.8 ms** |
| — carveWithNoise | 70–86 ms | **3.9 ms** |
| applyCarvers | 13–16 ms | **0.5 ms** |

- **Cell-based cave density evaluation**: `carveWithNoise` evaluated the full cave density tree (cheese + spaghetti + noodle + pillars) per solid block via `SinglePointContext` — ~90k full-tree evaluations per chunk; the router's `cacheOnce`/`interpolated` markers are inert outside a NoiseChunk visitor, so nothing was cached. It now samples the tree on a 4×8×4 cell-corner lattice with trilinear interpolation — vanilla's own strategy. Cave shapes change marginally (interpolation smoothing); existing worlds may show minor seams inside caves at old/new chunk borders.
- **Vanilla default carvers filtered under modern caves**: template biomes (real vanilla biome holders) carried `minecraft:cave`/`canyon` carvers that ran **on top of** noise caves, double-carving those chunks. Modern caves replace the vanilla defaults (same filter the legacy path applies); modded/datapack carvers keep running with vanilla-identical seeds, and the carver NoiseChunk/aquifer is now created lazily only when one actually starts.
- **Surface estimates without shadow generation**: the underground-biome surface estimator ran a full shadow chunk generation (plus cache lock contention) per uncached biome lookup in ungenerated terrain — every chunk was effectively generated twice, and JFR showed applyCarvers spending its time waiting on the shadow cache lock. Underground placement only feeds a 16-block depth fade, so the estimator now uses pure noise-column math (4 columns + lerp) cached at quart resolution. Shadow generation still serves BO4s and spawn logic.
- Diagnosis notes: vanilla structure toggles were measured at 0.6 ms/chunk (not a factor, contrary to earlier suspicion); the structure-tag `bindTags()` stall did not reproduce on either platform in a clean dev environment.

### Release: 0.7.0-dev1

---

**2026-07-15**

- **Fixed: dying in a dimension with `KeepInventory: true` deleted the inventory when respawning in a dimension without it.** Vanilla's `restoreFrom` reads keepInventory from the respawn dimension while `die()` reads it from the death dimension — with per-dimension GameRules the two can disagree: the death dimension kept the items (no drop), the respawn dimension refused to copy them (no restore), so they vanished. A mixin redirect makes `restoreFrom` use the death dimension's rules, which govern the whole death/respawn cycle.
- **Destination portals carry the return color** (port of the 1.20.1 fix). The portal auto-created on the destination side exists for the return trip, so it now carries the color of the level the entity is leaving instead of the travel color — travelling back finds the portal the player originally came from. A portal of the dimension's own color (or the overworld's color) leads back to the overworld; any other color travels to the dimension that color belongs to (cross-dimension portals, OTG and non-OTG alike). A portal of the overworld preset's own color standing in the overworld deliberately leads nowhere — entering one used to spawn a second dimension of the overworld's preset. Auto-created frames use the PortalBlocks of the preset/dimension the color belongs to, regardless of where the portal stands. Return-trip color matching now also goes through the deduplicated PortalTarget colors, fixing a mismatch when two presets collided on the same raw color.
- **Fixed: returning through a portal often spawned a fresh portal next to the original** (port of the 1.20.1 fix). The teleporter searched for existing portals with a sparse block scan (every 4th column) that routinely misses 1-block-thick portal planes. Portals are now tracked in `SharedPortalRegistry` — ignition and the teleporter both register positions per (dimension, color), persisted in `otg_world_data.json` — and the teleporter checks the registry first (validating the portal still stands), falling back to the scan only for unregistered portals. Registered portals only link within 128 horizontal blocks of the scaled coordinates, like vanilla — a fresh portal far away creates a new arrival portal instead of linking across the world. Registry entries are dropped when a dimension is deleted. Also documented: per-dimension `DoDaylightCycle`/`DoWeatherCycle` cannot freeze time/weather outside the overworld — MC stores both once per save, driven by the overworld.
- **Fixed: an invalid `PortalColor` produced a portal that teleported nowhere.** Colors outside the portal block palette (`PortalColors.COLORS`, e.g. a typo like "purple") passed through unvalidated; the block lookup silently fell back to the `default` block, whose color no longer matched the portal target's — the portal ignited but never matched a destination. Unknown colors are now coerced to `default` with a warning listing the valid palette.
- **Fixed: WorldPreset detection picked the wrong YAML when several shared the same overworld/nether/end presets.** The first-start heuristic now also compares the custom dimensions actually present in the world (`otg:*` level keys) against each candidate's `Dimensions:` entries — every present dimension must be expected by the config, and the candidate with the fewest unexplained expectations wins. Previously the first slot-match won, which could activate a different YAML's portal/GameRules config than the one the world was created with. YAMLs identical in both slots and custom dimension keys remain ambiguous (first match wins).
- **Non-OTG dimensions in WorldPreset YAML** — `NonOTGWorldType` now works on `Nether:`, `End:` and `Dimensions:` entries (previously overworld-only). Any registered MC WorldPreset can be referenced (`minecraft:flat`, `minecraft:amplified`, or a modded world type by `modid:name`) — its main (overworld) generator is mounted in the slot, so `flat` as the Nether means a flat nether, consistent with how OTG presets behave in slots. This lets overworld-replacing worldgen mods run as separate dimensions too — a mod that only injects biomes into the vanilla overworld (Biomes O' Plenty, via TerraBlender) is mounted as `minecraft:normal` and its biomes come along; a mod that registers its own world type is referenced by that key. Non-OTG `Dimensions:` entries require a `DimensionName` (registered as `otg:<name>`) and support OTG portals (`PortalBlocks`/`PortalColor`/`PortalIgnitionSource`, YAML-only config) and per-dimension GameRules (applied over vanilla defaults). Invalid entries (both `PresetFolderName` and `NonOTGWorldType`, or missing `DimensionName`) are pruned with a log. `Seed` on non-OTG entries is ignored (world seed applies). Editor shows non-OTG entries read-only.
- **Documented: several GameRules are overworld-scoped and ignore a per-dimension override.** Beyond `DoDaylightCycle`/`DoWeatherCycle` (time/weather stored once per save), Minecraft reads `DoPatrolSpawning`/`DoTraderSpawning`/`DoInsomnia` (their spawners only tick on the overworld), `SpawnRadius`/`SpawnChunkRadius` (world spawn lives in the overworld), `MaxCommandChainLength`/`MaxCommandForkCount`/`LogAdminCommands` (read from the server's overworld rules) and `PlayersSleepingPercentage` (only the overworld allows sleeping) from the overworld regardless of which dimension the rule is set on. The WorldPreset docs now list these; every other rule honours a per-entry override.

**2026-07-14**

- **Fixed: production Fabric jar crashed on startup with `InvalidAccessorException`.**
  The shared-module mixin configs (`otg-shared.mixins.json`,
  `otg-shared-client.mixins.json`) shipped without a `refmap` entry — Loom only
  injects one into the platform module's own config — so in the production jar
  (intermediary runtime) mixins resolved members by their mojmap names and died
  on the first accessor (`MappedRegistryAccessor#isFrozen`). The Fabric build now
  injects the refmap references while assembling the jar. NeoForge is untouched:
  its mojmap runtime needs no refmap, and referencing the intermediary refmaps
  there would cause the same crash in reverse. Dev runs were never affected.
  Verified on a production Fabric 1.21.1 server generating an OTG world.

**2026-07-13**

- **Continental terrain noise, on by default.** A new large-scale continental
  noise layer shapes the world's peaks and valleys. Seven doubles on the
  DimensionPreset (`DimensionPresetConfig.ini`, *Terrain Height & Volatility*)
  tune it: `ContinentalScale` (0.2, overall amplitude — `0` disables continental
  undulation), `ContinentalBias` (-0.05, valley/peak balance — measured `-0.05`
  ≈ 55% valleys, `-0.15` ≈ 65%, `-0.30` ≈ 77%), `BaseHeightFraction` (0.46875,
  surface position when biome height is 0), `BiomeHeightWeight` (0.125),
  `ContinentalHeightWeight` (0.25), `FalloffSteepness` (6.0, solid↔air transition
  sharpness) and `NoiseAmplitude` (1.0, global multiplier for Volatility1/2 — `0`
  = falloff-only terrain).
- **`PeakFactor`/`ValleyFactor` replace `MaxAverageHeight`/`MaxAverageDepth`.**
  Per-biome multipliers (double, default `1.0`, range `-1000`..`1000`) for how
  strongly a biome responds to continental peaks/valleys: `1.0` = full response,
  `0` = ignore, negatives invert. The old keys are renamed on read and their
  0-centered additive value is shifted to the multiplier scale (`value + 1`).
- **One terrain pipeline for game and editor.** Terrain columns now come from a
  single shared `TerrainNoisePipeline` (`common-util`) driving both world
  generation (`OTGChunkGenerator`) and the editor's terrain preview
  (`BiomeHeightmapGenerator`), so the preview matches what actually generates.
- **`ConfigVersion` bumped 2 → 3 with automatic migration.** Configs are upgraded
  in place on load; files without a `ConfigVersion` line are treated as v1 and
  fully migrated. Volatility defaults were retuned to match the new pipeline:
  `Volatility1`/`Volatility2` `0` → `1.0`, `VolatilityWeight1` `0.5` → `0.45`,
  `VolatilityWeight2` `0.45` → `0.5`.
- **Compatibility break: pre-port worlds show chunk seams.** Continental noise is
  on by default and the noise normalization changed, so terrain generated before
  this port will not line up with newly generated chunks at the old/new boundary.
  Existing worlds keep their old terrain but get a visible seam where new chunks
  are generated. To avoid seams, set `ContinentalScale: 0` on affected presets or
  generate the world fresh.
- **DefaultPreset retuned for the new keys.** Mountain/peak biomes (Mountains,
  Gravelly/Wooded Mountains, Jagged/Frozen/Stony Peaks) get `PeakFactor: 2.0`;
  deep oceans (Deep, Deep Cold/Lukewarm/Warm/Frozen Ocean) get `ValleyFactor: 2.0`.

**2026-07-12**

Ports from upstream PG85/OpenTerrainGenerator (branch 1.20.1):

- **Restored legacy `MaxAverageDepth`/`MaxAverageHeight` semantics.** An inherited
  upstream "improvement" turned `-=`/`+=` into `/=`/`*=` in depth noise
  (`TerrainNoiseComputer.getExtraHeightAt`). With the default `MaxAverageHeight: 0`
  the multiply zeroed out the entire positive branch of depth noise, silently
  flattening terrain variation in every biome without an explicit value. Back to
  subtract/add as in legacy OTG (port of upstream `4186dc650`).
- **Reversed MinAltitude/MaxAltitude in resources no longer breaks spawning.**
  New `ConfigFunction.readElevations()` swaps the values when min > max; used by
  all 18 resources that parse an altitude pair (port of upstream `fc61a08e4`).
- **New BO3 SpawnHeight values: `surface` and `solidSurface`.** They behave like
  `highestBlock`/`highestSolidBlock`, but instead of `Frequency` random attempts
  per chunk they roll `Rarity` for every column of the chunk (16×16) — for dense
  surface coverage. BO4: startY logic reworked so every variant except `randomY`
  takes the highest-block path (port of upstream `eb0c051d7`).
- **Tag-based log/leaf detection.** `isLog()`/`isLeaves()` now use the vanilla
  `minecraft:logs`/`minecraft:leaves` block tags (`SharedMaterialData`) instead of
  hardcoded block lists — picks up cherry, mangrove, crimson/warped and modded
  wood. Removed the duplicated block lists in `SharedWorldGenRegion.getHighestBlockYAt`;
  leaves no longer count as solid for BO4 smoothing when `ignoreLeaves` is set
  (port of upstream `a86bd2d60`).

### Release: 0.6.0-dev3

---

**2026-07-12**

- **Editor: biome-tinted blocks no longer render white in previews.**
  `PreviewWorld.getBlockTint` returned -1 (white) when a chunk had no biome assigned —
  and the terrain preview in the BiomeEditor and the 3D preview in the BO Store place
  blocks without biome data, so grass, leaves, water and vines rendered white. New
  `PreviewBiomes` class builds transient, unregistered biomes (`Holder.direct`), and
  `PreviewWorld.fillBiome` fills every quart of the loaded chunks with them. The terrain
  preview assembles the biome from the edited properties (`BiomeTemperature`,
  `BiomeWetness`, `FoliageColor`, `GrassColor`, `WaterColor`, `WaterFogColor`, `FogColor`,
  `SkyColor`, `GrassColorModifier`) with the same semantics as `BiomeFactory`: colour
  `0xFFFFFF` = use the vanilla climate-derived colour. The BO preview gets a neutral
  temperate forest, since BO objects carry no biome. The full world preview is unchanged —
  it takes biomes from `addChunkFromAccess`.

### Release: 0.6.0-dev2

---

**2026-06-30**

- **Editor: new DimensionPresets created from the DefaultPreset template are no longer
  silently dropped.** The DefaultPreset template carries the legacy key
  `ShortPresetName: otg_default`, and the wizard only patched `RegistryName` (appended at
  the end of the file). The loader renames `ShortPresetName` → `RegistryName` on read
  (`DimensionPresetConfig.renameOldSettings`), overriding the appended value → every new
  preset resolved to `otg_default`, collided with DefaultPreset and was ignored in
  `loadDimensionPresetsFromDisk` (visible only as a template in the wizard, whose list
  scans the disk). `patchIniSettings` now recognises legacy aliases (`LEGACY_KEY_ALIASES`)
  and rewrites the line in place instead of appending a duplicate — fixes both the wizard
  and Clone paths. The earlier RegistryName validation fix (dev1) was incomplete: it
  checked the value from the GUI field, not the one the config would resolve to after
  copying a template with a legacy alias.

### Release: 0.6.0-dev1

---

**2026-06-29**

- **Editor: new DimensionPreset visible immediately, no game restart needed.** After
  creating a preset with the wizard (`DimensionPresetWizardScreen`),
  `PresetReloader.reload()` already updated the in-memory list, but the navigation flow
  never returned to the list screen: the wizard opened `WorldSettingsScreen`, whose
  "Back" led to `EditorHubScreen`, so the user never saw the new preset and wrongly
  assumed a game restart was required. `WorldSettingsScreen` got an optional `returnTo` —
  when creating from the wizard, "Back" now returns to a refreshed
  `ManageDimensionPresetsScreen` with the new preset selected (`selectByFolder`). Other
  entry points (EditorHub, editing from the list) are unchanged — fallback to EditorHub.
- **Editor: no more silently dropping presets over a duplicate RegistryName.**
  `loadDimensionPresetsFromDisk()` silently rejects a preset whose RegistryName already
  exists (the alias map is keyed on it). The wizard only validated FolderName and
  DisplayName, so it was possible to create a "silent corpse". Added RegistryName
  validation in `DimensionPresetWizardScreen` (error message + "Next/Finish" blocked).
  The Clone path (which generated an identical RegistryName when cloning the same preset
  twice) now uses `resolveUniqueRegistryName` — appends `_1`, `_2`… on collision,
  analogous to folder name uniqueness.
- **Editor: RegistryName always normalised to a valid MC id.** A manually entered
  RegistryName (spaces, uppercase, special characters) was saved verbatim, producing an
  invalid resource id. `effectiveRegistryName()` now passes the input through
  `normalizeId` (falling back to the folder name when it normalises to empty), the
  confirmation screen shows the final value, and the metadata step previews
  "RegistryName saved as: …" when the entered value gets cleaned up.

**2026-06-20**

- **3D underground biomes — Phase 2 (per-region cave shaping):** underground biomes can
  now scale the density of each cave type inside their region via `CaveCheeseScale`,
  `CaveSpaghetti3dScale`, `CaveSpaghetti2dScale`, `CaveNoodleScale`, `CavePillarScale`
  (`.bc`, default 1.0 = unchanged). Multipliers cross-fade between adjacent regions and
  into normal stone (`resolveCaveScales` + cross-faded membership weights). Carving applies
  them through `RegionScaleFunction` inside the cave-density graph, bound per-chunk via a
  thread-local. With all scales at 1.0 the carve graph falls back to constant scaling
  (`hasUndergroundCaveScaling` guard) — output is identical to before.

**2026-06-17 — 3D underground biomes redesign (true 3D regions + full OTG control)**

- **3D noise placement**: underground biomes form organic, coherent 3D regions instead of a 64×64 grid. New `UndergroundRegionNoise` class (3D Perlin, per-biome seed) + settings `UndergroundRegionSize` (blob size) and `UndergroundVerticalScale` (vertical stretch).
- **`UndergroundBiomeRarity` → coverage %**: reinterpreted as a volume fraction. The mapping is linearised with an empirical quantile of the noise distribution (`coverage 20` ≈ actually 20% of volume), since raw Perlin clusters around 0.5.
- **Surface independence**: placement is driven by 3D noise + depth; `MinSurfaceTemperature/Wetness` remain as an optional soft filter (full range by default = no coupling). Smooth fade-out near the surface instead of a hard cutoff.
- **Cheese-air gate removed**: a biome occupies the entire 3D region cell (not just air), so vanilla `applyBiomeDecoration` fills regions with features (moss/dripstone/sculk) — fixes the "small random patches" problem.
- **Full OTG control (Level 2)**:
  - `OTGChunkGenerator.populateNoise` converts `StoneBlock` per underground biome across the whole region (terrain shape unchanged) — an `UndergroundBiomeMap` (quart resolution) computed once per chunk.
  - OTG resource queues (`Ore`/`Liquid`/`Dungeon`/…) of underground biomes execute **masked to the region** (`IWorldGenRegion.begin/endUndergroundBiomeMask` + a guard on `setBlock`). Resources at region borders may be clipped (strategy C1).
- **Seed consistency**: the biome source resolver is rebuilt in `setSeed` so F3/vanilla features agree with block conversion and OTG resources.
- **DefaultPreset**: lush/dripstone/deep_dark decoupled and tuned; `MinorVersion` 0.1→0.2 forces re-extraction of the preset for existing users.

**2026-05-15 — Tree fix in the new biomes**

- `Registry(minecraft:trees_*)` replaced with native `Tree()` syntax — more reliable mapping via the `TreeType` enum
- Cherry Grove: `Tree(10,Cherry,100)` (TreeFeatures.CHERRY)
- Mangrove Swamp: `Tree(8,TallMangrove,30,Mangrove,100)` (TreeFeatures.TALL_MANGROVE / MANGROVE)
- Grove: `Tree(10,Taiga2,80,Taiga1,100)` (spruce + pine)
- Meadow: `Tree(1,Tree,30,Birch,100)` (rare oak + birch)
- Flower features (`flower_meadow`, `flower_cherry`) left as `Registry()` — no native OTG mapping

**2026-05-15 — BiomeHeight fix for the new biomes**

- BiomeHeight values 7.0/7.5 for Frozen/Jagged Peaks generated biomes above the build limit — they were copied from Biome Bundle conventions, not DefaultPreset's
- DefaultPreset scale: Plains 0.25 / Hills 0.45 / Mountain Edge 0.8 / Mountains 1.0 (cap)
- New values: Meadow 0.5, Grove 0.5, Cherry Grove 0.6, Snowy Slopes 1.3, Stony Peaks 1.5, Frozen Peaks 1.8, Jagged Peaks 2.0
- BiomeVolatility trimmed too: Jagged Peaks from 0.7 to 0.6, the rest matched to the hills/mountains biomes of the existing preset

**2026-05-15 — DefaultPreset: 8 new vanilla biomes (1.18-1.20)**

- **1.18 mountain biomes**: Meadow, Grove, Snowy Slopes, Frozen Peaks, Jagged Peaks, Stony Peaks
- **1.19 biome**: Mangrove Swamp (mud ground, swamp grass modifier, foliage 0x8DB127, water 0x3A7A6A)
- **1.20 biome**: Cherry Grove (grass+foliage 0xB6DB61, water 0x5DB7EF, pink_petals)
- **BiomeGroups**: added to NormalBiomes (Meadow, Cherry Grove, Mangrove Swamp), ColdBiomes (Grove), HotBiomes (Stony Peaks), IceBiomes (Snowy Slopes)
- **IsleBiomes**: Frozen Peaks and Jagged Peaks as isles inside Snowy Slopes (rarity 80)
- **Special surface blocks**: Stony Peaks → stone, Frozen Peaks → packed_ice, Snowy Slopes/Jagged Peaks → snow_block over stone, Grove → snow_block, Mangrove Swamp → grass_block over mud
- **Vegetation via vanilla feature Registry**: trees_meadow/flower_meadow, trees_grove, trees_mangrove/mangrove_vegetation/seagrass_swamp, trees_cherry_grove/flower_cherry
- Music tracks and mob spawning inherited via InheritMobsBiomeName from the matching vanilla IDs

**2026-05-15 — In-game editor: DimensionPreset creation**

- **ManageDimensionPresetsScreen**: lists all DimensionPresets with summary (folder, display name, registry name, author, description, biome count); CRUD buttons (New/Clone/Edit/Delete). Edit opens existing `WorldSettingsScreen`. DefaultPreset is delete-disabled. Delete warns when WorldPreset YAMLs reference the preset by `PresetFolderName`.
- **DimensionPresetWizardScreen**: 4-step creation wizard — template picker ("Blank Minimal" = DefaultPreset baseline + every preset on disk), metadata (DisplayName/FolderName/RegistryName/Author/Description with auto-suggest), biome strategy info, confirm. Finish copies the template folder, patches identity fields, reloads presets, and opens `WorldSettingsScreen` on the new preset.
- **Data layer**: `DimensionPresetOperations` (newFromTemplate / cloneFrom / delete / findWorldPresetsReferencing / suggestFolderName / patchIniSettings — preserves comments and structure when rewriting identity fields), `DimensionPresetTemplates` (lists DefaultPreset as Blank Minimal + every other preset on disk).
- **EditorHubScreen**: "Manage DimensionPresets" button stacked above "Manage WorldPresets" near preset selector; main cards shifted down by 22px to make room.

**2026-04-13 — In-game editor Phase 5: WorldPreset YAML editor**

- **ManageWorldPresetsScreen**: lists all `WorldPresets/*.yaml` with summary panel; CRUD buttons (New/Clone/Edit/Delete)
- **WorldPresetEditorScreen**: tabs-based editor for single WorldPreset YAML — Metadata, Overworld, Nether, End, Dimensions, Settings, GameRules (50 rules with tri-state editing)
- **WorldPresetWizardScreen**: 4-step creation wizard — template picker (Blank + shipped resource YAMLs), metadata, dimensions placeholder, confirm
- **GameRulesEditorScreen**: standalone screen for per-dimension GameRules overrides
- **New widgets**: `DimensionSlotWidget` (OTG/Non-OTG toggle + preset cycle + portal config), `DimensionAccordionCard` (expandable card per custom dimension), `GameRuleTriStateWidget` (null/true/false radios, null/int), `GameRulesListWidget` (scrollable list with search, reflection-based)
- **Data layer**: `WorldPresetYamlIO`, `WorldPresetFileScanner`, `WorldPresetOperations`, `WorldPresetTemplates`
- **DimensionManager**: now tracks `activeWorldPresetConfigPath` for file-path-based matching
- **WorldPresetRegistrar.normalizeId()**: widened to public for editor reuse
- **EditorHubScreen**: new "Manage WorldPresets" button near preset selector

**2026-04-02 — Resource queue editing**

- **ResourceQueueScreen**: Full-screen editor for resource queue entries (Ore, Tree, CustomObject, etc.) — inline text editing per entry, add/delete/reorder with ▲/▼ buttons, colored function type indicators
- **ResourceEntry**: Mutable wrapper for ConfigFunction lines with dirty/deleted tracking
- **ConfigWriter.saveWithResources()**: Saves properties + resource queue entries to .bc files, replacing original resource lines in-place
- **BiomeEditorScreen**: "Resources (N)" button opens ResourceQueueScreen, save writes modified resources back to .bc

### Release: 0.5.0-dev2

---

**2026-04-02**

- feat: NonOTGWorldType now supports all vanilla world types (`flat`, `amplified`, `large_biomes`) and modded types (`modid:name`). Looks up WorldPreset in MC's registry instead of always creating standard vanilla overworld. Falls back to normal if preset not found.

---

### Release: 0.5.0-dev1

**2026-03-30 — Editor codebase refactoring**

- **Viewport3DRenderer**: Extract shared 3D viewport GL code (scissor, viewport calc, depth clear, 4 RenderType draws, state restore) from PreviewScreen, BOBrowserScreen, and BiomeTerrainPreviewScreen into single static utility
- **ScrollablePanel**: Abstract base class for ScrollableListWidget and TreeListWidget — shared scrollbar rendering, scroll clamping, drag handling, mouse wheel
- **PresetReloader**: Static `reload()` utility replaces 3 identical `reloadPresets()` methods across editor screens
- **PropertyGridMode**: Enum (PRESET_EDITOR, BIOME_EDITOR, GROUP_EDITOR) replaces 3-boolean constructor args on PropertyGridWidget
- **BiomeHeightmapGenerator**: Split 155-line `generate()` into `readTerrainParams()` + `computeNoiseColumns()` + `interpolateAndPlaceBlocks()` + `findSurfaceY()` + `placeColumnBlocks()`, added TerrainParams record; generic `getProperty()` replaces 3 near-identical typed helpers
- **BiomeEditorScreen/GroupSettingsScreen**: Split long `init()` methods into focused helpers (initBiomeList, initPropertyGrid, initBottomBar, etc.)
- **SharedWorldGenRegion**: Move identical `fromBlockState`/`toBlockState`/`convertNBT` from Fabric/NeoForge into concrete shared implementations
- **SharedNBTHelper**: Move identical `getNBTFromLocation` into shared base — both platform NBTHelper subclasses now empty
- **Error logging**: Add LOG.warn/error for previously silent failures in BiomeEditorScreen (ini read), WorldSettingsScreen (config fallback), BiomeTerrainPreviewScreen (buffer release), PreviewScreen (preset loading)
- **DRY EditBox registration**: Unify init-time PropertyGrid EditBox registration via `refreshPropertyEditBoxes()` across all 3 editor screens

**2026-03-21 — In-game editor Phase 3: Group Settings**

- **GroupSettingsScreen**: Three-column BiomeGroup editor — group list (left), group params + biome assignment (center), PropertyGridWidget with Override/Merge/OPV flags (right)
- **Group CRUD**: New/Delete groups, edit depth/rarity/temperature range, assign/remove biomes via dual-list with arrow buttons
- **Property overrides**: Per-group biome property overrides stored in `.otg-editor.json` via GroupOverrideStore, loaded into PropertyGrid with Override/Merge/OPV toggles
- **Save**: Writes group lines to .ini via `ConfigWriter.saveBiomeGroups()` + overrides to JSON via `GroupOverrideStore.save()`
- **EditorHubScreen**: Group Settings button now active
- **BiomeEditorScreen override integration**: Save resolves group overrides via `OverrideResolver` before writing .bc — Override/Merge/OPV flags from GroupSettings flow through to biome files

**2026-03-20 — In-game editor Phase 4: BO Store with 3D Preview**

- **BOBrowserScreen 3D viewport**: Embedded 3D BO2/BO3/BO4 preview — select object in tree, renders in right panel via PreviewRenderer/PreviewWorld/OrbitCamera. Drag to orbit, scroll to zoom.
- **Direction buttons**: N/S/E/W snap buttons for camera orientation in BO preview
- **Metadata panel**: Object name, type, size (XxYxZ), block count displayed below viewport
- **Assign to Biome**: BiomeSelectDialog picker + appends `CustomObject(100, name)` to selected biome's .bc file
- **BOBounds expanded**: Now includes blockCount, sizeX/Y/Z for metadata display
- **OrbitCamera setters**: `setTheta()`/`setPhi()` for direction snapping
- **BO Store button**: Enabled in EditorHubScreen, opens BOBrowserScreen from hub
- **BOBrowserScreen parent navigation**: Constructor takes `Screen parent` for correct back-nav from both Hub and BiomeEditor

**2026-03-20 — Editor polish & review fixes**

- **TreeListWidget**: Collapsible folder tree for BO browser — folders expand/collapse on click (▶/▼), sorted folders-first, search auto-expands matching branches
- **Scrollbar**: Visual scrollbar with click-to-jump and drag support on ScrollableListWidget (biome list) and TreeListWidget (BO browser)
- **PropertyGridWidget.syncEditBoxes()**: DRY helper eliminates duplicate `refreshPropertyEditBoxes()` in WorldSettingsScreen and BiomeEditorScreen
- **Resource queue display**: BiomeEditorScreen shows collected ConfigFunction lines (Ore, Tree, etc.) read-only below property grid with scroll
- **PropertyCategory**: Unique display names — `BIOME_TERRAIN` → "Biome Terrain", `BIOME_STRUCTURES` → "Biome Structures"
- **BiomeEditorScreen**: Index-based biome lookup via `filteredBiomeEntries` — fixes wrong file loaded/deleted when subdirectory biomes share names
- **BiomeEditorScreen**: Delete confirmation — double-click required, resets on biome select/new/clone/save
- **PropertyExtractor**: DRY — `extractPresetDefinitions()`/`extractBiomeDefinitions()` delegate to shared `extractDefinitions()` helper
- **BOBrowserScreen**: Rescan guard + legacy `WorldObjects/` folder fallback
- **PropertyGridWidget**: Null guard for uninitialized tabs (no biome selected crash fix)

**2026-03-19 — In-game editor Phase 2: Biome Editor**

- **BiomeEditorScreen**: Split-pane biome editor — left panel with searchable biome list, right panel with PropertyGridWidget for .bc file editing (category tabs, search, Override/Merge toggles)
- **Biome CRUD**: New (generates .bc from defaults), Clone (file copy), Delete — all update biome list immediately
- **BiomeFileScanner**: Discovers .bc/.biome files in preset's Biomes/ folder with legacy WorldBiomes/ fallback
- **Biome property extraction**: `PropertyExtractor.extractBiomeDefinitions()` scans 10 biome ConfigSection subclasses including annotation-generated BiomePlacementSettings/BiomeStructureTagSettings
- **ConfigLoader resource queue**: Collects ConfigFunction lines (Ore, Tree, CustomObject) for read-only display
- **ConfigWriter.createFromDefaults()**: Generates fresh .bc files grouped by category for new biome creation
- **BOBrowserScreen**: Simple BO3/BO4 file browser with search and scrollable list
- **Enum dropdowns**: Click on enum property opens overlay dropdown with value list instead of cycling
- **EditorHubScreen**: Biome Editor button now active

**2026-03-19 — In-game editor Phase 1: UI framework + World Settings**

- **EditorHubScreen**: Hub screen with DimensionPreset selector (◀/▶ cycling), 4 navigation cards (World Settings active, Biome/Group/BO Store disabled for future phases), Preview World button
- **WorldSettingsScreen**: Full property grid editor for `DimensionPresetConfig.ini` — category tabs, search filter, type-dependent editors (boolean toggle, enum cycler, text input), save to disk with comment/structure preservation
- **Data layer**: `PropertyType`/`PropertyCategory` enums, `PropertyDefinition` record, `PropertyValue` with dirty tracking, `PropertyExtractor` (reflects OTG Setting classes), `ConfigLoader`/`ConfigWriter` (round-trip .ini parsing)
- **Widget layer**: `ScrollableListWidget`, `CategoryTabsWidget`, `SearchBoxWidget`, `PropertyRowWidget`, `PropertyGridWidget` — reusable components for future editor phases
- **TitleScreenMixin**: "OTG Editor" button now opens EditorHubScreen instead of PreviewScreen

---

### Release: 0.4.0-dev2

**2026-03-05 — In-game editor & preview system (WIP)**

- **Client source sets**: Added `splitEnvironmentSourceSets()` to shared and fabric modules; client-only code compiles separately from server code
- **OTG Editor button**: TitleScreenMixin injects "OTG Editor" button on the title screen, opens empty PreviewScreen
- **OrbitCamera**: Spherical coordinate camera with rotate/zoom/fitTo for 3D terrain preview
- **PreviewWorld**: `BlockAndTintGetter` implementation backed by `PreviewChunk` array — stores blocks + biomes copied from generated chunks, full brightness fake lighting, biome tint support
- **TempServerManager**: Uses MC's native `createFreshLevel` to spin up IntegratedServer with selected OTG preset; auto-cleans temp saves on stop
- **ChunkGenerationManager**: Spiral-order chunk generation from ServerLevel, feeds chunks into PreviewWorld with progress callbacks
- **PreviewRenderer**: Compiles block meshes via MC's `BlockRenderDispatcher.renderBatched()` into per-section VBOs, renders using `CHUNK_OFFSET` uniform pattern matching MC's `LevelRenderer.renderSectionLayer`
- **PreviewState**: Static state machine (IDLE → WAITING → GENERATING → COMPILING → DONE) that survives screen transitions during `createFreshLevel` flow
- **PreviewScreen**: Full UI with seed input, size/generation level selectors, 3D viewport with orbit camera, generate/clear/back controls
- **ClientTickMixin**: Polls `PreviewState.tick()` to detect when server is ready for chunk generation
- **BO3/BO4 preview**: `BOPreviewHelper` loads custom objects via `OTG.getEngine()` managers, iterates block functions, resolves `IBlockStateMaterial` → `BlockState`, places into PreviewWorld with direct `setBlockState`. Camera auto-fits to object bounds.
- **Preset selector**: Cycles through available DimensionPreset folder names in PreviewScreen
- **Server lifecycle**: TempServerManager stays alive after terrain generation — reused between preview modes, only stops on reset()/screen close
- **Viewport fixes**: `glViewport` set to panel area (was projecting on full window), depth buffer cleared before 3D render, depth test restored after pass, `onClose()` calls `PreviewState.reset()`, `compileSection()` wrapped in try-finally for ByteBufferBuilder leak prevention, `phase`/`statusText` marked volatile
- **Progress bar**: Visual progress bar in viewport during chunk generation
- **Error handling**: OOM catch with cleanup, 60s server start timeout, JVM shutdown hook cleans temp world saves on crash

**2026-03-03–04 — Portal overrides & GameRule fixes**

- **SharedMaterialData interface**: Now implements IBlockStateMaterial for cross-module material comparison
- **WorldPreset portal overrides**: Portal configuration (frame block, ignition item, color) can be overridden per-dimension in WorldPreset YAMLs
- **Portal gating**: Dimensions can disable portal creation/travel entirely via YAML config
- **Respawn-in-dimension mixin**: Players respawn in the OTG dimension they died in (if configured) instead of always respawning in the overworld
- **GameRules YAML override fix**: Fixed bug where world-level GameRule overrides in YAML weren't being applied
- **Default.yaml**: Added default WorldPreset YAML that ships with the mod

**2026-03-03 — Compatibility & display names**

- **Legacy custom objects**: UseWorld/UseBiome custom objects now handled gracefully instead of crashing
- **FeatureSorter cycle crash**: Deduplicated Registry() features to prevent cycle in MC's FeatureSorter (caused infinite loop during biome feature ordering)
- **Portal ClassCastException**: Fixed crash when portal frame block resolution encounters non-block materials
- **WorldPreset display names**: Dynamic display names via Language mixin — WorldPreset names show localized in the MC world creation GUI instead of raw YAML filenames

**2026-03-02 — Code review fixes**

- Nullable DimensionConfig overrides, error handling improvements
- Various correctness fixes from two rounds of code review

**2026-03-01 — WorldPreset system**

Renamed Preset → DimensionPreset, DimensionConfig → WorldPresetConfig across 188 files, 13 classes.

- **WorldPreset YAML**: New config format that composes a full world from multiple DimensionPresets. Defines which presets go in which dimensions, with per-dimension overrides.
- **WorldPresetRegistrar**: YAML configs registered as Minecraft WorldPresets — appear in the world creation GUI alongside vanilla presets.
- **WorldPresetConfigLoader**: Loads all YAMLs from `WorldPresets/` folder.
- **3-layer GameRules**: DimensionPresetConfig.ini → YAML world-level → YAML per-dimension. Each layer can override individual rules.
- **Folder renames**: `Presets/` → `DimensionPresets/`, `DimensionConfigs/` → `WorldPresets/`, `PresetConfig.ini` → `DimensionPresetConfig.ini`

---

### Release: 0.4.0-dev1

**2026-03-01 — GameRules per-dimension**

Full per-dimension GameRules system:

- **LevelGameRulesMixin**: Intercepts `Level.getGameRules()` to return dimension-specific rules. Works on both Fabric and NeoForge via shared mixin.
- **GameRuleManager**: Static map of dimension → GameRules, populated during dimension creation, cleared on server stop.
- **GameRuleApplier**: Merges GameRules from 3 layers — DimensionPresetConfig.ini (base) → WorldPreset YAML world-level → WorldPreset YAML per-dimension.
- **52 GameRule settings**: 32 original + 20 new 1.21.1 rules (ENDER_PEARLS_VANISH_ON_DEATH, DO_VINES_SPREAD, PLAYERS_SLEEPING_PERCENTAGE, etc.)
- **OTGWorldStorage**: Renamed from DimensionStorage, v2 format persists dimensions + GameRules to `otg_world_data.json`.
- Fixed copy-paste bug where DO_MOB_SPAWNING getter returned DO_MOB_LOOT value.

**2026-02-19 — BO4Config split**

Split monolithic BO4Config.java (1769 LOC) into focused components:

- **BO4BlockStorage** (326 LOC): Block data management and material resolution
- **BO4DataSerializer** (485 LOC): Binary serialization/deserialization
- **BO4ConfigWriter** (292 LOC): INI file writing
- BO4Config reduced to 733 LOC — just config loading and field access

**2026-02-18 — Logger refactor & BO4Config cleanup**

- **Unified logger**: Merged 3 separate logger implementations (Logger, OTGLogger, BasicLogger) into single OTGLogger. Added LogFormatter with `{}` placeholder support and lazy evaluation. ILogger.init() changed from 8-boolean to EnumSet<LogCategory>. ~416 call sites migrated.
- **BO4Config cleanup**: Extracted helpers, added try-with-resources, removed dead code. Preparation for BO4Config split.
- **BLANK material null-guard**: Fixed NPE when SharedWorldGenRegion.setBlock encounters BLANK material data.

**2026-02-17 — Mixin deduplication & more shared extraction**

- Moved 6 shared mixins to `platforms/shared/` (BiomeDataMixin, WorldPresetTagsMixin, LevelGameRulesMixin, ChunkAccessAccessor, MappedRegistryAccessor, MinecraftServerAccessor)
- Extracted SharedNBTHelper (~270 lines deduplicated), SharedOTGBiomeProvider (~160 lines)
- Collapsed BiomePlatformAdapter into shared — both platform implementations were identical
- Deleted dead code: OTGTemplateHandler, ShowWorldPresetsCommand, BiomeSyncWrapper
- Swamp biome flattened to 50/50 water/land ratio

**2026-02-16 — Biome loading redesign**

Decomposed the monolithic SharedLegacyBiomeLoader into clean, testable components:

- **BiomePlanResolver**: Pure logic for resolving biome assignments from preset config. 7 unit tests.
- **BiomePlan**: Immutable data class for biome resolution output.
- **BiomeFactory**: Creates MC Biome objects from OTG biome configs.
- **BiomeRegistrar**: Isolates MC registry mutation.
- **SharedDimensionPresetBiomeLoader**: Orchestrates the pipeline via composition.
- Deleted 430-line BiomeRegistryNames class frozen at 1.16.5 biome names.
- Fixed bit packing validation, ocean temperature index inversion, dynamic biome array sizing.

**2026-02-16 — Platform deduplication & cleanup**

Massive refactoring day — extracted most runtime logic from Fabric/NeoForge into `platforms/shared/`:

- SharedOTGChunkGenerator, SharedWorldGenRegion, SharedLegacyBiomeLoader
- Portal system, material classes (MaterialData, MaterialReader, Materials, MaterialTag, LegacyMaterials)
- ShadowChunkGenerator, ChunkBuffer, Biome, DimensionHelper
- **Deleted legacy Forge platform**: 74 files, ~17k lines of dead code targeting old Forge (not NeoForge). Fabric + NeoForge only going forward.
- Cleaned up dead interfaces, abandoned event hooks, dead EntityCategory enum, unused biomeColorMap, debug code

**Bug fixes**

- **Dynamic world bounds**: Replaced remaining deprecated WORLD_DEPTH/WORLD_HEIGHT with runtime world bounds
- **printStackTrace cleanup**: Replaced all bare `printStackTrace()` calls with structured OTGLog logging
- **NeoForge backports**: 3 bugfixes that were Fabric-only ported to NeoForge, removed duplicate NoiseParamRegistry
- **RuntimeException bombs**: Replaced 4 RuntimeException throws in BO4CustomStructure with OTGLog.error (mod no longer crashes server on recoverable BO4 errors)
- **River generation**: Fixed rivers not generating when RandomRivers=false
- **Structure tag injection disabled**: Temporarily disabled biome→structure tag injection due to bindTags() performance bug on NeoForge (~60s stall)

---

### Release: 0.2.0-dev5

**2026-02-15 (cont.) — FromImage fix, BO connection states**

- **FromImage OOM**: Fixed OutOfMemoryError when using FromImage biome mode — biome feature ordering cycle caused exponential memory growth.
- **BO connection states**: Updated block connection states for glass panes, iron bars, fences, and walls in BO objects. Objects placed in-world now correctly connect to adjacent blocks instead of floating as standalone pillars.

---

### Release: 0.2.0-dev4

**2026-02-15 — Commands, structures, terrain fixes**

- **UndergroundBiomeRarity**: New config setting to control underground biome spawn frequency.

**BO2/3/4 Commands**

- `/otg flushcache` — clear all cached custom objects
- `/otg spawn <object>` — spawn a BO2/BO3/BO4 at player position
- `/otg structure <object>` — start BO4 structure from branch
- `/otg export [template] [-e excludes] [-t tileentities]` — export selection to BO3 (WorldEdit integration)
- `/otg exportbo4data` — export BO4 data files for all custom objects
- Command infrastructure with CommandWorldAccessor for cross-platform world access

**Vanilla structures in OTG biomes**

- Inject OTG biomes into vanilla structure biome tags on both Fabric and NeoForge
- Villages, strongholds, witch huts, etc. now generate in OTG biomes that match the right temperature/category
- BiomeStructureTagConfig stored during biome registration, StructureTagMapper maps biomes to structure tags

**Bug fixes**

- **Village buildings missing**: JigsawStructureData delta parameter was using bounding box maxY instead of ground level delta, causing massively wrong terrain density around structures — villages only generated paths/farmland, no buildings
- **Steep biome borders**: Implemented vanilla weight halving for biome height blending. Neighbors with higher BiomeHeight get blending weight halved, creating softer transitions instead of cliffs
- **BO3 spawn cache**: spawnForced now properly registers objects in structure cache
- **BO4 structure plotting**: Fixed spiral chunk search and plotBo4Structure() cache integration
- **Beard fill (structure terrain)**: Fixed terrain adaptation around structures — ground under buildings was being carved instead of filled
- **Swamp flattening**: Swamp biome terrain now properly flattened

---

### Release: 0.2.0-dev3

**2026-02-13–14 — 3D underground biomes & cave improvements**

- **3D underground biomes**: Full system for assigning different biomes underground based on Y level and cheese cave noise. Biomes like Lush Caves, Dripstone Caves, Deep Dark appear only inside actual cave voids, not in solid rock.
  - UndergroundBiomeResolver with pre-computed lookup tables
  - Surface height estimation to determine underground threshold
  - Underground biomes excluded from 2D surface layer system
  - Example configs included (LushCaves, DripstoneCaves, DeepDark)
- **Surface-relative cave suppression**: Caves now thin out gradually near the surface using quadratic falloff instead of a hard cutoff. Prevents cheese holes in mountain tops while still allowing cave breakthroughs in valleys.
- **NeoForge carver unification**: Both platforms now use identical noise evaluation for cave carving.

**2026-02-12 — Noise cave carving**

- **1.18+ noise caves**: Added configurable noise cave density carving. Caves now use 3D noise sampling instead of just legacy carvers.
- **Thread-safe CustomObjectResource**: Fixed lazy init race condition that caused crashes with C2ME parallel chunk loading.

---

### Release: 0.2.0-dev2

**2026-02-08 — NeoForge platform & compatibility fixes**

- **NeoForge 1.21.1 support**: Multi-loader build from single codebase via Architectury. NeoForge platform with DeferredRegister, Data Attachments (replacing CCA), NeoForge event bus wiring.
- **C2ME compatibility**: Replaced FifoMap with ThreadSafeLRUCache to fix ConcurrentModificationException when C2ME workers access CustomStructureCache concurrently.
- **RegistryLoaderMixin fix**: Added @Local(ordinal=1) to disambiguate List type erasure, guard against client-side registry sync.

---

### Release: 0.2.0-dev1

**2026-02-07 — MC 1.21.1 port**

Full port from 1.20.1 to 1.21.1 (Java 21, Fabric API 0.116.7, Architectury 13.0.8):

- Migrated ResourceLocation constructors to static factory methods (MC 1.21 change)
- Migrated ChunkGenerator/BiomeSource codecs to MapCodec (MC 1.20.5+ change)
- Removed Executor parameter from fillFromNoise (MC 1.21 change)
- Rewrote RegistryLoaderMixin for 1.21.1 RegistryDataLoader changes — now uses @Local from MixinExtras instead of LocalCapture
- Updated WorldPresetTagsMixin for updateRegistryTags() signature change
- Fixed BootstapContext → BootstrapContext typo (MC fixed their own typo in 1.20.5)

---

## Minecraft 1.20.1

### Release: 0.2.0-dev10

**2026-02-06 — Thread-safe chunk generation**

- **Caffeine caching**: Replaced all FifoMap/LinkedHashMap caches with Caffeine-backed ThreadSafeLRUCache. Fixes ConcurrentModificationException with C2ME.
- **Synchronous fillFromNoise**: Removed ShadowChunkGenerator worker threads. Vanilla's ForkJoinPool already parallelizes chunk generation — same approach C2ME uses. Shadow gen kept only for BO4 objects.
- **C2ME compatibility**: OTG now works alongside C2ME for multiplayer chunk generation scaling.

**2026-02-04 — Performance optimization (benchmark-driven)**

Built a headless terrain snapshot testing system with benchmark command for measuring generation throughput without running Minecraft.

Optimizations applied (with before/after measurements):

- **Flatten GRAD array**: Converted 2D int[][] to flat int[] in SimplexNoiseSampler for better CPU cache locality.
- **BiomeSettings cache**: Cache per-chunk instead of per-block — reduces getBiomeSettings() calls from 98,304 to 256 per chunk (384x reduction).
- **Noise buffer reuse**: Pre-allocate double[][][] via ThreadLocal instead of 4KB allocation per chunk.
- **Bit shifts in ChunkCoordinate**: Replace `* 16` with `<< 4`, use Math.floorDiv for region coords. (Credit: Meldexun/OTG)
- **LRU cache**: Replaced FifoMap with LRUCache that evicts least-recently-used instead of oldest entries. Better hit rates for temporal locality patterns. (Credit: Meldexun/OTG)
- **O(log n) biome selection**: TreeMap.higherEntry() instead of linear iteration. (Credit: Meldexun/OTG)
- **SurfaceSettings cache**: Avoid 3 redundant method calls per block in populateNoise inner loop.
- **Hoist MutableBoolean**: Move allocation outside carver loops — eliminates 400-900 allocations per carve call.
- **Eliminate ThreadLocal boxing**: Replace ThreadLocal<Integer>/ThreadLocal<Double> with single ThreadLocal holding primitive fields.

**2026-02-03 — Portals, CI/CD, mob spawning**

- **Nether-style portals**: Implemented portal system for OTG dimensions — build a portal frame, light it, teleport between dimensions. Portal frame blocks and linking logic are configurable per preset.
- **Portal refactors**: Extracted PortalConfigResolver, PortalConfigLookup, DimensionKeys, DimensionNameUtils to shared modules for future NeoForge reuse.
- **CI/CD**: GitHub Actions workflow with auto-release on push. Builds both platforms, uploads artifacts.
- **Mob spawning**: Implemented mob spawning during chunk generation on Fabric (was previously missing).

**2026-02-02 — Dynamic dimensions system**

- **Runtime dimension creation**: Full system for creating OTG dimensions at runtime via datapack generation. Core types, platform interfaces, Fabric dimension manager, safe spawn logic, teleport command.
- **Dimension JSON handling**: Streamlined dimension type and noise settings JSON generation.

**2026-02-01 — Terrain tuning & deepslate**

- **Terrain constant tuning**: Adjusted BiomeHeight, BiomeVolatility, and noise parameters for 1.18+ terrain that no longer looks like a jagged mess.
- **VolatilityWeight fix**: Increased VolatilityWeight values from 0-1 range to ~48 range — the low values caused horrible jagged terrain.
- **DEEPSLATE material**: Added deepslate to the material registry for proper resource generation below Y=0.

**2026-01-24 — Terrain smoothing**

- **SmoothRadius increase**: Bumped smoothing radius for better terrain transitions between biomes.
- **Biome tag mapping**: Added FabricBiomeTagMapper to map OTG biomes to vanilla structure tags, enabling villages/strongholds/etc. in OTG biomes.

**2026-01-23 — World height & crash fixes**

- **Dynamic world height**: Replaced hardcoded WORLD_DEPTH/WORLD_HEIGHT constants with runtime MinY/MaxY from the world. Fixes terrain generation on custom-height worlds (1.18+ changed overworld to Y -64..319).
- **Crash safeguards**: Added null-checks and bounds validation throughout chunk generation to prevent empty chunks and NPEs during terrain population.
- **Tree spawning materials**: Added MaterialSet support so tree objects can validate block placement against a set of allowed materials.
- **OTG dimension type**: Expanded PresetSettings with dimension type fields (fixed time, respawn anchor, etc.) for custom OTG dimensions.
