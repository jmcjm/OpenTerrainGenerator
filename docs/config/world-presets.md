# WorldPreset YAML

WorldPreset YAML files define complete worlds by composing multiple DimensionPresets. They control which preset generates each dimension (overworld, nether, end, custom), plus world-level settings like GameRules and portal configuration.

Located in `WorldPresets/` inside your BTE config folder. Every `.yaml` or `.yml` file in this folder is automatically loaded at startup and appears in the world creation GUI.

---

## Minimal Example

```yaml
Version: 1
DisplayName: "My World"
Description: "BTE overworld with vanilla nether and end"
Overworld:
  PresetFolderName: "DefaultPreset"
Settings:
  GenerateStructures: true
  BonusChest: false
```

This creates a world type called **My World** that uses the `DefaultPreset` DimensionPreset for the overworld and vanilla generation for the nether and end.

---

## Full Structure

```yaml
Version: 1
DisplayName: "Example World"          # REQUIRED — shown in world creation GUI
Description: "A complete example"
ModpackName: "My Modpack"             # Optional modpack identifier

# World-level GameRules — applied to ALL dimensions
GameRules:
  DoFireTick: true
  MobGriefing: false
  KeepInventory: true
  RandomTickSpeed: 3

# Overworld dimension
Overworld:
  PresetFolderName: "DefaultPreset"   # BTE DimensionPreset folder name

# Nether — omit or leave empty for vanilla
Nether:
  PresetFolderName: "MyNetherPreset"

# End — omit or leave empty for vanilla
End:
  PresetFolderName: "MySkylands"

# Custom dimensions (optional, array)
Dimensions:
  - PresetFolderName: "AlienWorld"
    Seed: 42
    PortalBlocks: "minecraft:emerald_block"
    PortalColor: "green"
    PortalIgnitionSource: "minecraft:flint_and_steel"
    RespawnInDimension: true
    GameRules:                        # Per-dimension overrides
      KeepInventory: true
      MobGriefing: false

# World settings
Settings:
  GenerateStructures: true
  BonusChest: false
```

---

## Fields Reference

### Root Fields

| Field | Type | Required | Description |
|-------|------|----------|-------------|
| `Version` | `int` | Yes | Always `1`, the version of the file format |
| `MajorVersion`, `MinorVersion` | `int` | No | The version of this WorldPreset, see [below](#version-of-a-worldpreset) |
| `DisplayName` | `string` | Yes | Name shown in world creation GUI |
| `Description` | `string` | No | Tooltip description |
| `ModpackName` | `string` | No | Modpack identifier |
| `Overworld` | `object` | No | Overworld configuration |
| `Nether` | `object` | No | Nether configuration |
| `End` | `object` | No | End configuration |
| `Dimensions` | `array` | No | Custom dimension list |
| `Settings` | `object` | No | World creation settings |
| `GameRules` | `object` | No | World-level GameRule overrides |
| `DimensionRules` | `object` | No | World-level overrides of the [dimension rules](#dimension-rules) |

### Version of a WorldPreset

`MajorVersion` and `MinorVersion` matter for a WorldPreset that comes in a [jar](../getting-started/sharing-a-preset.md), and mean the same as in a DimensionPreset. BTE replaces the installed file when a jar brings a newer version, major compared first. The same or an older version never replaces it.

- **Without both lines the file is yours**, and no jar replaces it. If a jar brings a WorldPreset with the same file name, BTE logs a warning and leaves yours.
- **To keep your changes to a WorldPreset from a jar,** copy it to another file name with another `DisplayName`, and remove both lines. A copy made in the editor has no version either.
- **`Default.yaml` and `Example 4.yaml`** belong to BTE. Without a version, as in OTG 0.4, they are replaced when BTE updates DefaultPreset.

### Missing DimensionPresets

Install all DimensionPresets of a WorldPreset before you create or open a world with it.

- **Overworld:** without its DimensionPreset, BTE does not offer the WorldPreset and says so in the log. A server whose `level-type` names it then creates a normal Minecraft world, with only `Failed to parse level-type` in the log, and that world stays as it is when you install the preset later. An existing world does not start until the preset is back.
- **Any other dimension** is left out of a new world. In an existing world, Minecraft removes the dimension from the world settings at the first start without its DimensionPreset, and it does not come back with the preset.

### Dimension Object

Used for `Overworld`, `Nether`, `End`, and each entry in `Dimensions`.

| Field | Type | Default | Description |
|-------|------|---------|-------------|
| `PresetFolderName` | `string` | — | DimensionPreset folder name (omit for vanilla) |
| `Seed` | `long` | — | Seed of this dimension. Without it, or with `0` or `-1`, the dimension uses the world seed. Not for `Overworld`. See [Seed of a dimension](#seed-of-a-dimension) |
| `PortalBlocks` | `string` | — | Portal frame block (custom dimensions only) |
| `PortalColor` | `string` | — | Portal color name |
| `PortalMob` | `string` | — | Mob that spawns at the portal, a zombified piglin by default |
| `PortalIgnitionSource` | `string` | — | Item to ignite portal |
| `RespawnInDimension` | `boolean` | `false` | Players respawn in this dimension instead of overworld |
| `GameRules` | `object` | — | Per-dimension GameRule overrides |
| `DimensionRules` | `object` | — | Per-dimension overrides of the [dimension rules](#dimension-rules) |

Additional dimension fields:

| Field | Type | Description |
|-------|------|-------------|
| `NonOTGWorldType` | `string` | Use a non-BTE generator for this entry. Looks up the value as a WorldPreset in MC's registry. Vanilla types: `flat`, `amplified`, `large_biomes`, `normal`. Modded types: use `modid:name`, but only if the mod actually registers its own world preset — many worldgen mods (Biomes O' Plenty, for one) don't; they inject biomes into the vanilla overworld via TerraBlender, so you reference the vanilla type they inject into (`normal`) instead. Works on `Overworld`, `Nether`, `End` and `Dimensions` entries — the referenced preset's main (overworld) generator is always what gets mounted, so `flat` in the `Nether` slot means a flat nether, same semantics as a BTE preset in a slot. If the preset is not found: slots fall back to vanilla, custom entries are skipped. Mutually exclusive with `PresetFolderName`. |
| `DimensionName` | `string` | Required for non-BTE `Dimensions` entries: the dimension's registry name (registered as `bte:<name>`). Ignored on `Overworld`/`Nether`/`End` (their keys are fixed) and optional for BTE entries (defaults to the preset folder name). |
| `NonOTGGeneratorSettings` | `string` | Reserved for future use. Currently not implemented. |

### Seed of a dimension

With `Seed`, a dimension from a BTE preset has the same biomes, terrain, caves and BTE resources in every world, whatever the world seed is. It works on `Nether`, `End` and the entries in `Dimensions` with a `PresetFolderName`. The overworld always uses the world seed.

- **Vanilla structures, vanilla features, ore veins and the water and lava of the aquifers in caves** still follow the world seed. Vanilla features include the ores and trees that a preset places with `Registry()`. Minecraft also blurs the edges between biomes with the world seed, so an edge can be a few blocks off.
- **The seed is stored when the world is created.** Adding, changing or removing `Seed` later does not change an existing world. BTE logs a warning at the start if the file says something else than the world.

### Settings Object

| Field | Type | Default | Description |
|-------|------|---------|-------------|
| `GenerateStructures` | `boolean` | `true` | Enable vanilla structure generation |
| `BonusChest` | `boolean` | `false` | Place a bonus chest at spawn |

---

## GameRules Override Hierarchy

GameRules follow a 3-layer override system:

1. **DimensionPresetConfig.ini** — base values (when `OverrideGameRules: true`)
2. **WorldPreset YAML — world-level** — overrides the INI values for all dimensions
3. **WorldPreset YAML — per-dimension** — overrides world-level for a specific dimension

Any field left out (null) means "don't override — use the previous layer's value."

```yaml
# World-level: applies to ALL dimensions
GameRules:
  KeepInventory: true       # All dimensions keep inventory
  DoFireTick: true

Dimensions:
  - PresetFolderName: "Hellscape"
    GameRules:
      DoFireTick: false     # Only Hellscape overrides fire tick
      # KeepInventory not specified → inherits true from world-level
```

### How BTE recognises the WorldPreset of a world { #recognised }

BTE looks for the WorldPreset when a world starts for the first time, and then remembers its name.

- **With a DimensionPreset** as the overworld, Nether or End, these presets tell which WorldPreset it is.
- **Without one,** such as a vanilla overworld with a dimension `Skylands`, the entries in `Dimensions` tell. The world has to have the same dimensions as exactly one WorldPreset. If several have the same ones, BTE uses none of them and names them in the log.
- **Without both,** such as a flat overworld alone, BTE cannot recognise the WorldPreset. Its GameRules and dimension rules do nothing.
- **Dimensions made with `/bte dimension create`** do not count, so a normal world never gets a WorldPreset this way.

A world without a DimensionPreset in these three places keeps the game rules you chose when you created it, where the WorldPreset sets no other value.

!!! note "Worlds that have started before"
    Up to alpha-1.2, BTE did not recognise a WorldPreset by its `Dimensions` alone. In a world from then, or one where several WorldPresets fitted at the first start, the [dimension rules](#dimension-rules) work from the next start on, as long as its dimensions are those of exactly one WorldPreset. Everything else stays as it is: BTE does not touch the game rules, which you may have changed with `/gamerule`, and the portals keep the settings of the DimensionPresets.

### Available GameRules

The names are those from before Minecraft 26.1; BTE sets the matching rule of the current version. `DoFireTick: false` sets `fire_spread_radius_around_player` to 0. `SpawnChunkRadius` no longer exists in Minecraft and is ignored.

Boolean rules:

`DoFireTick`, `MobGriefing`, `KeepInventory`, `DoMobSpawning`, `DoMobLoot`, `DoTileDrops`, `DoEntityDrops`, `NaturalRegeneration`, `DoDaylightCycle`, `DoWeatherCycle`, `CommandBlockOutput`, `LogAdminCommands`, `SendCommandFeedback`, `ShowDeathMessages`, `AnnounceAdvancements`, `DisableElytraMovementCheck`, `SpectatorsGenerateChunks`, `DoLimitedCrafting`, `DrowningDamage`, `FallDamage`, `FireDamage`, `FreezeDamage`, `DoInsomnia`, `DoPatrolSpawning`, `DoTraderSpawning`, `ForgiveDeadPlayers`, `UniversalAnger`, `DisableRaids`, `DoWardenSpawning`, `BlockExplosionDropDecay`, `MobExplosionDropDecay`, `TntExplosionDropDecay`, `WaterSourceConversion`, `LavaSourceConversion`, `DoVinesSpread`, `ReducedDebugInfo`, `DoImmediateRespawn`, `ProjectilesCanBreakBlocks`, `EnderPearlsVanishOnDeath`, `GlobalSoundEvents`

Integer rules:

`SpawnRadius`, `RandomTickSpeed`, `MaxEntityCramming`, `MaxCommandChainLength`, `MaxCommandForkCount`, `CommandModificationBlockLimit`, `PlayersNetherPortalDefaultDelay`, `PlayersNetherPortalCreativeDelay`, `PlayersSleepingPercentage`, `SnowAccumulationHeight`, `SpawnChunkRadius`

!!! note "Overworld-scoped rules"
    A handful of vanilla GameRules are read from the **overworld** no matter which
    dimension you set them on, so a per-dimension override on a nether/end/custom entry has
    no effect. Set these on the **Overworld** entry (or world-level):

    - **`DoDaylightCycle`, `DoWeatherCycle`** — time and weather are stored once per world
      save and advanced only by the overworld; Minecraft has no per-dimension clock. Other
      dimensions show the value via `/gamerule` but keep following the overworld. For a
      dimension with frozen time, use `FixedTime` in its `DimensionPresetConfig.ini`.
    - **`DoPatrolSpawning`, `DoTraderSpawning`, `DoInsomnia`** — the pillager-patrol,
      wandering-trader and phantom spawners only ever run on the overworld, so the rule is
      only read from the overworld's copy.
    - **`SpawnRadius`** — the world spawn lives in the overworld.
    - **`MaxCommandChainLength`, `MaxCommandForkCount`, `LogAdminCommands`** — read from the
      server's (overworld) rules when running `/function` and command chains. Command
      *blocks* read `MaxCommandChainLength`, `CommandBlockOutput` and `SendCommandFeedback`
      from their own level, so those still respond per-dimension.
    - **`PlayersSleepingPercentage`** — in vanilla only the overworld allows sleeping (beds
      explode elsewhere), so a per-dimension value never comes into play.

    Every other rule is read from the dimension it applies to and honours a per-entry
    override.

---

## Dimension Rules

`DimensionRules` holds settings of a DimensionPreset that a world can override, in the same three layers as the GameRules: the preset, then `DimensionRules` of the world, then `DimensionRules` of one dimension. What a layer leaves out comes from the layer before it.

```yaml
Overworld:
  NonOTGWorldType: "normal"
  DimensionRules:
    DimensionAbove: "Skylands"        # Climb out of the world to get there

Dimensions:
  - PresetFolderName: "Skylands"
    DimensionRules:
      DimensionBelow: "minecraft:overworld"
      GravityFactor: 0.04
      WelcomeMessage: "Mind the gap"
      ItemsToAddOnJoinDimension: '{ "bread", "5" }'
```

| Field | Type | Description |
|-------|------|-------------|
| `DimensionBelow`, `DimensionAbove` | `string` | [Falling and climbing into another dimension](dimension-preset-config.md#falling-and-climbing-into-another-dimension) |
| `DimensionBelowHeight`, `DimensionAboveHeight` | `int` | The heights for it |
| `GravityFactor` | `double` | [Gravity](dimension-preset-config.md#gravityfactor), `0.08` as in Minecraft |
| `PlayersCanBreakBlocks`, `PlayersCanPlaceBlocks`, `ExplosionsCanBreakBlocks` | `boolean` | [Protect the blocks](dimension-preset-config.md#playerscanbreakblocks) of a dimension |
| `WelcomeMessage`, `DepartMessage` | `string` | [Chat messages](dimension-preset-config.md#welcomemessage) for players who come and go |
| `ItemsToAddOnJoinDimension`, `ItemsToRemoveOnJoinDimension`, `ItemsToAddOnLeaveDimension`, `ItemsToRemoveOnLeaveDimension`, `ItemsToAddOnRespawn` | `string` | [Items](dimension-preset-config.md#items) given and taken. Put the text into single quotes: `'{ "bread", "5" }'` |

- **To turn off** what the preset or the world sets, write an empty text: `DimensionBelow: ""`. In BetterTerrainStudio, write `""` into the box; an empty box changes nothing.
- **They work for every dimension of the WorldPreset,** also with `NonOTGWorldType`. A Nether or End that the file does not describe stays as it is, as with the GameRules.
- **Existing worlds:** BTE reads these settings at every start, from the preset and from the WorldPreset the world was made with. A change counts from the next start on. [How BTE recognises the WorldPreset](#recognised) says which worlds have one. GameRules are different: they are copied into the world once, and later you change them with `/gamerule`.

---

## Portal Configuration

Custom dimensions (entries in the `Dimensions` array) automatically get BTE portals. Configure the portal appearance and behavior per dimension.

### Portal Colors

`default`, `beige`, `black`, `blue`, `crystalblue`, `darkblue`, `darkgreen`, `darkred`, `emerald`, `flame`, `gold`, `green`, `grey`, `lightblue`, `lightgreen`, `orange`, `pink`, `red`, `white`, `yellow`

A color that is already taken is replaced by the next free one. With more than 20 dimensions some share a color, and their portals still lead to the right dimension. See [Available Portal Colors](../dimensions/index.md#available-portal-colors).

### Example

```yaml
Dimensions:
  - PresetFolderName: "CrystalCaves"
    PortalBlocks: "minecraft:diamond_block"
    PortalColor: "crystalblue"
    PortalIgnitionSource: "minecraft:flint_and_steel"
    RespawnInDimension: true
```

Build a portal frame from diamond blocks, light it with flint and steel, and you'll teleport to the CrystalCaves dimension.

---

## Using Vanilla Generation

To use vanilla generation for a dimension instead of BTE, omit `PresetFolderName`:

```yaml
# BTE overworld, vanilla nether and end
Overworld:
  PresetFolderName: "DefaultPreset"
# Nether and End sections omitted = vanilla
```

## Non-BTE dimensions

Worldgen mods that normally replace the overworld (e.g. Biomes O' Plenty) can instead be
mounted as a separate dimension, reachable through a BTE portal, with their own GameRules:

```yaml
Overworld:
  PresetFolderName: "Biome Bundle"

Dimensions:
- DimensionName: "bop_world"
  NonOTGWorldType: "minecraft:normal"
  PortalColor: "crystalblue"
  PortalBlocks: "minecraft:amethyst_block"
  PortalIgnitionSource: "minecraft:flint_and_steel"
  GameRules:
    KeepInventory: true
```

Biomes O' Plenty doesn't register its own world preset — TerraBlender injects its biomes
into the vanilla overworld generator — so `NonOTGWorldType: "minecraft:normal"` is what
picks BoP's biomes up here. A mod that *does* register its own world preset can be named
directly as `modid:name`.

Notes:

- `Seed` is ignored on non-BTE entries — vanilla and modded generators always use the world seed.
- A non-BTE entry without `PortalBlocks` gets no BTE portal (reachable via commands or other mods only).
- GameRules on non-BTE entries apply on top of vanilla defaults (there is no DimensionPreset ini layer).
- On `Nether`/`End` slots, `NonOTGWorldType` mounts the referenced preset's overworld generator in that slot (`"minecraft:flat"` as the nether = a flat nether). The slot keeps its vanilla key, so nether/end portals lead there. Note the mounted stem carries the referenced preset's dimension type (skylight, height, etc.) — a flat nether has an overworld-like sky, and an End slot without the end dimension type has no dragon fight.

---

## File Loading

- All `.yaml` and `.yml` files in `WorldPresets/` are loaded automatically at startup
- Unknown fields are silently ignored (lenient parsing)
- `DisplayName` is **required** — YAMLs without it won't appear in the GUI
- File names don't matter — the `DisplayName` field determines the GUI label
