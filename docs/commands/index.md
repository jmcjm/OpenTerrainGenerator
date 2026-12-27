# Commands

All BTE commands start with `/bte`. Most require operator permissions (level 2).

## Command Tree

```
/bte
├── dimension
│   ├── create <preset>
│   ├── delete <dimension> [--purge [--confirm]]
│   ├── list
│   └── info <dimension>
├── tp <dimension>
├── spawn <preset> <object> [rotation]
├── export <name> <preset> [template] [flags...]
├── structure
├── flushcache
└── exportbo4data
```

---

## Dimension Management

### /bte dimension create

Creates a new BTE dimension at runtime — no restart required. Not available on Paper, where [dimensions come from a WorldPreset or a datapack](../getting-started/paper.md#more-dimensions).

```
/bte dimension create <preset>
```

| Argument | Description |
|----------|-------------|
| `preset` | Name of a DimensionPreset folder |

The dimension is registered as `bte:<name>` with a random seed and is immediately playable. Use `/bte tp` to visit it.

The dimension generates from the seed in the message, also after a restart. The world seed still decides [a few things](../config/world-presets.md#seed-of-a-dimension), such as vanilla structures.

**Permission:** Op (level 2)

### /bte dimension delete

Removes a BTE dimension. Players in the dimension are teleported to the overworld. Not available on Paper.

```
/bte dimension delete <dimension>
/bte dimension delete <dimension> --purge --confirm
```

Without `--purge`, the dimension is unregistered but world data remains on disk. A dimension created again from the same preset has a new seed, so its new chunks do not fit the old ones. With `--purge --confirm`, world data is permanently deleted.

**Permission:** Op (level 2)

### /bte dimension list

Lists all BTE-managed dimensions with their preset.

```
/bte dimension list
```

**Permission:** All players

### /bte dimension info

Shows detailed information about a specific BTE dimension.

```
/bte dimension info <dimension>
```

Displays: dimension key, preset used, the seed it generates from, creation date.

**Permission:** All players

---

## Teleportation

### /bte tp

Teleports to any dimension (vanilla or BTE).

```
/bte tp <dimension>
```

Supports shorthand names: `overworld`, `nether`, `the_nether`, `end`, `the_end`, or any BTE dimension name.

**Permission:** All players (player-only, no console)

---

## Custom Objects

### /bte spawn

Spawns a custom object at the player's location.

```
/bte spawn <preset> <object> [rotation]
```

| Argument | Description |
|----------|-------------|
| `preset` | DimensionPreset containing the object |
| `object` | BO3/BO4 object name |
| `rotation` | `NORTH`, `SOUTH`, `EAST`, `WEST` (default: `NORTH`) |

For BO3: spawns at the block the player is looking at (200 block range).

For BO4 structures: searches outward in a spiral for unpopulated chunks to plot the structure. It appears when these chunks generate. The search ends after 30 seconds without a place.

**Permission:** Op (level 2)

### /bte export

Exports a WorldEdit selection as a BO3 or BO4 object.

```
/bte export <name> <preset> [template] [flags...]
```

| Argument | Description |
|----------|-------------|
| `name` | Name for the exported object |
| `preset` | Target DimensionPreset folder (or `global`) |
| `template` | Template BO3/BO4 for config defaults (or `default`) |

**Flags** (after the template; use `default` for none):

| Flag | Description |
|------|-------------|
| `-a` | Include air blocks |
| `-o` | Overwrite existing file |
| `-b` | Force as branching structure |
| `-bo4` | Export as BO4 instead of BO3 |
| `-e <blocks>` | Exclude blocks (comma-separated, e.g. `-e stone,dirt`) |

The contents of chests, signs and spawners are always exported.

Requires a WorldEdit selection (`//wand`, `//pos1`, `//pos2`).

**Permission:** Op (level 2)

### /bte structure

Displays information about the BTE structure at the player's current chunk.

```
/bte structure
```

Shows: object type, name, author, description. For BO4, also lists branches in the current chunk.

**Permission:** All players

### /bte flushcache

Reloads the custom object cache from disk. Use after manually adding or editing BO3/BO4 files.

```
/bte flushcache
```

**Permission:** Op (level 2)

### /bte exportbo4data

Generates `.BO4Data` files for all BO4 structures in the current preset. Runs in the background — run again to check progress.

```
/bte exportbo4data
```

Only works in worlds with `CustomStructureType: BO4`. Can take several minutes for large presets.

**Permission:** Op (level 2)
