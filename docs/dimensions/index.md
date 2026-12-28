# Dimensions

BTE supports creating custom dimensions at runtime with their own terrain, portals, and GameRules. Dimensions can be added via commands, WorldPreset YAML, or DimensionPresetConfig.ini — with the mod, no server restart required. On Paper they have to exist before the server starts; see [BTE on Paper](../getting-started/paper.md#more-dimensions).

---

## Adding Dimensions

### Via Command (Runtime)

```
/bte dimension create <preset>
```

Creates a dimension immediately from any installed DimensionPreset. The dimension is registered as `bte:<name>` and is playable right away.

### Via WorldPreset YAML

List dimensions in the `Dimensions` array:

```yaml
Dimensions:
  - PresetFolderName: "CrystalCaves"
    PortalBlocks: "minecraft:diamond_block"
    PortalColor: "crystalblue"
  - PresetFolderName: "Skylands"
    PortalColor: "gold"
```

These dimensions are created when the world is first loaded.

### Via DimensionPresetConfig.ini

Each DimensionPreset defines its own portal configuration. When installed, it can be accessed in-game by building and igniting a portal with the matching frame blocks.

---

## Portals

BTE dimensions are connected through colored portals, similar to Nether portals but fully configurable.

### How Portals Work

1. Build a rectangular frame from the dimension's **portal block** (e.g. diamond blocks)
2. Right-click the frame with the **ignition source** (e.g. flint and steel)
3. The portal activates with the dimension's **color**
4. Step through to teleport

Portal routing is color-based — each dimension has a unique color, and entering a portal of that color takes you to that dimension. Returning through the same portal sends you back. With more than 20 dimensions some [share a color](#available-portal-colors), and BTE remembers where their portals lead.

On Paper, every portal has the purple fill of a Nether portal and the plugin remembers its destination. See [BTE on Paper](../getting-started/paper.md#portals).

### Portal Configuration

Each DimensionPreset defines its portal properties in `DimensionPresetConfig.ini`:

| Setting | Default | Description |
|---------|---------|-------------|
| `PortalBlocks` | `minecraft:quartz_block` | Block(s) forming the portal frame |
| `PortalColor` | `default` | Portal particle color |
| `PortalIgnitionSource` | `minecraft:flint_and_steel` | Item used to light the portal |
| `PortalMinWidth` | `2` | Minimum interior width |
| `PortalMaxWidth` | `21` | Maximum interior width |
| `PortalMinHeight` | `3` | Minimum interior height |
| `PortalMaxHeight` | `21` | Maximum interior height |

These can be overridden per-dimension in a [WorldPreset YAML](../config/world-presets.md).

### Available Portal Colors

`default`, `beige`, `black`, `blue`, `crystalblue`, `darkblue`, `darkgreen`, `darkred`, `emerald`, `flame`, `gold`, `green`, `grey`, `lightblue`, `lightgreen`, `orange`, `pink`, `red`, `white`, `yellow`

If two dimensions ask for the same color, the second one gets the next free color of this list. BTE goes through the DimensionPresets in alphabetical order, then through the non-BTE dimensions of the WorldPreset. The DimensionPresets of the overworld, Nether and End take a color too, unless their `PortalBlocks` is empty. So does every installed DimensionPreset in a world without a WorldPreset.

There are 20 colors. From the 21st dimension on, a dimension keeps the color it asks for and shares it; the log names these dimensions once. Each portal still leads to its own dimension: BTE saves the destination of these portals in `bte_world_data.json` in the world folder. A portal that was not lit or built by BTE, such as one pasted with a world editor, has no saved destination and leads to the first dimension of its color. Light it again to correct that. Give each dimension its own `PortalBlocks`: if two have the same frame and ignition item, a click always lights the portal to the first one.

### Teleportation Details

- Coordinates are scaled by the dimension's `CoordinateScale` setting (e.g. 8.0 for Nether-style 1:8 ratio)
- Existing portals are reused within a 128-block radius of the destination
- If no portal exists at the destination, one is automatically created

### Portal Gating

When a WorldPreset YAML is active, only dimensions listed in the YAML's `Dimensions` array get portals. Without a YAML, all installed DimensionPresets with portal configuration are accessible.

---

## Falling and Climbing

A dimension can also lead into another one without a portal: through its bottom and its top. See [Falling and Climbing into Another Dimension](../config/dimension-preset-config.md#falling-and-climbing-into-another-dimension).

```yaml
Dimensions:
  - PresetFolderName: "Skylands"
    DimensionRules:
      DimensionBelow: "minecraft:overworld"
```

The fall into the dimension below is deadly without slow falling, an elytra or water.

---

## Per-Dimension GameRules

Each BTE dimension can have its own GameRules, independent of other dimensions. See [DimensionPresetConfig.ini — GameRules](../config/dimension-preset-config.md#gamerules) for all available rules.

### Override Hierarchy

GameRules follow a 3-layer system:

1. **DimensionPresetConfig.ini** — base values (requires `OverrideGameRules: true`)
2. **WorldPreset YAML — world-level `GameRules`** — overrides for all dimensions
3. **WorldPreset YAML — per-dimension `GameRules`** — overrides for a specific dimension

Each layer only overrides what it explicitly sets. Unspecified values fall through to the previous layer.

### Example

```yaml
# World-level: all dimensions keep inventory
GameRules:
  KeepInventory: true
  DoFireTick: true

Dimensions:
  - PresetFolderName: "Hellscape"
    GameRules:
      DoFireTick: false     # Only Hellscape disables fire
      # KeepInventory not set → inherits true from world-level
```

### How It Works

The mod uses a mixin on `Level.getGameRules()` to return dimension-specific rules instead of the world default. The `GameRuleManager` stores a separate `GameRules` instance per dimension in a static map. Rules are persisted in `bte_world_data.json` and restored on server restart. Paper keeps the rules of each world itself.

---

## Rules for Players

A dimension can have its own gravity, protect its blocks from players and explosions, greet players, and give or take items when they come and go. See [Rules for Players](../config/dimension-preset-config.md#rules-for-players).

```yaml
Dimensions:
  - PresetFolderName: "Moon"
    DimensionRules:
      GravityFactor: 0.02
      PlayersCanBreakBlocks: false
      WelcomeMessage: "Welcome to the moon"
```

---

## Dimension Persistence

BTE stores dimension metadata in `bte_world_data.json` inside the world folder:

```json
{
  "version": 3,
  "dimensions": {
    "customdim": {
      "name": "customdim",
      "preset": "CustomPreset",
      "seed": 12345678,
      "created": 1709251234567
    }
  },
  "gameRules": {
    "bte:customdim": {
      "minecraft:fire_spread_radius_around_player": 128,
      "minecraft:keep_inventory": true
    }
  },
  "worldPreset": "MyWorld"
}
```

On server restart, all BTE dimensions are automatically recreated from this file. World data (chunks, entities) is stored in `dimensions/bte/<name>/` inside the world folder.

---

## Dimension Settings

Each dimension's properties (lighting, physics, height) are configured in `DimensionPresetConfig.ini`. See [Dimension Settings](../config/dimension-preset-config.md#dimension-settings) for all options.

Key settings:

| Setting | Description | Example |
|---------|-------------|---------|
| `MinY` | Minimum Y coordinate | `-64` (overworld), `0` (nether) |
| `Height` | Total world height | `384` (overworld), `256` (nether) |
| `HasSkylight` | Sky and sunlight | `false` for nether-like |
| `HasCeiling` | Bedrock ceiling | `true` for nether-like |
| `UltraWarm` | Water evaporates | `true` for nether-like |
| `CoordinateScale` | Travel ratio vs overworld | `8.0` for nether-style |
| `FixedTime` | Lock time of day | `18000` for perpetual midnight |
| `AmbientLight` | Base light level | `0.1` for nether-like |

---

## Managing Dimensions

| Task | Method |
|------|--------|
| Create at runtime | `/bte dimension create <preset>` |
| List all | `/bte dimension list` |
| Get info | `/bte dimension info <name>` |
| Teleport to | `/bte tp <name>` |
| Delete (keep data) | `/bte dimension delete <name>` |
| Delete (purge data) | `/bte dimension delete <name> --purge --confirm` |
