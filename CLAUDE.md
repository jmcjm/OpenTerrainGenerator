# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build Commands

The build needs **Java 25** and uses the Gradle 9.6 wrapper. If the default JDK is older, point Gradle at a JDK 25:

```bash
# Build all modules and create the distribution JAR
./gradlew build -Dorg.gradle.java.home=/path/to/jdk-25

# Output: build/distributions/betterterrainengine-neoforge-fabric-<minecraft version>-<version>.jar  (one jar for Fabric and NeoForge, merged with Forgix)
#         build/distributions/betterterrainengine-paper-<minecraft version>-<version>.jar  (the Paper plugin, not merged)
# <version> is bte_version plus "-<bte_build>" from gradle.properties (e.g. alpha-1.0, or alpha-1.0-dev1 with bte_build=dev1);
# the loaders get 1.0-alpha, which they can compare
# Per-loader jars for debugging: ./gradlew :platforms:fabric:copyPlatformJar (or :platforms:neoforge:...)

# Clean rebuild (use sparingly - gradle caching is enabled)
./gradlew clean build

# Refresh dependencies if repository issues
./gradlew --refresh-dependencies build

# Publish to local Maven
./gradlew publishToMavenLocal
```

`./gradlew build` runs the JUnit tests in `common/common-core`, `platforms/shared` and `platforms/paper`; `common/common-test` holds their
fixtures, which load presets without Minecraft. Gameplay testing is done manually in-game.

### Toolchain (MC 26.4)

- Minecraft 26.x ships unobfuscated, so the platform modules use Architectury Loom in **no-remap** mode
  (`dev.architectury.loom-no-remap`). There is no intermediary/Yarn/MojMap remapping step.
- The production JAR for each platform is its **shadowJar**; the plain `jar` output is not a usable mod.
  Forgix (`mergeJars`) merges both shadowJars into `build/distributions/betterterrainengine-neoforge-fabric-<minecraft version>-<version>.jar`, and
  `verifyMergedJar` fails the build if a mixin config or loader metadata references a missing class or a
  shared mixin package contains a nested class (enum switch, anonymous class).
- Access wideners use the `official` namespace (`accessWidener v2 official`).
- Dev runs (`runServer`/`runClient`) do not unpack the bundled presets from the classes directory. Copy the repository's
  `resources/` folder into `platforms/<platform>/run/config/BetterTerrainEngine/` before the first dev run.

## Architecture

BetterTerrainEngine is a multi-platform Minecraft terrain generation mod using Architectury. Fabric, NeoForge and Paper are active platforms.

### Module Structure

```
common/
├── common-annotation/    # Minimal annotation processing
├── common-util/          # Config, settings, serialization (depends on annotation)
├── common-customobject/  # BO2/BO3/BO4 objects, TreeObject (depends on util)
├── common-generator/     # Carvers: caves, ravines (depends on util)
├── common-core/          # Chunk generation, integrates all above
└── common-test/          # Test fixtures (not shipped in the mod)

platforms/
├── fabric/               # Fabric-specific code
├── neoforge/             # NeoForge-specific code
├── paper/                # Paper plugin (paperweight-userdev)
└── shared/               # Common platform code (shared mixins, helpers)
```

Dependency flow: `common-core` → `common-generator` + `common-customobject` + `common-util` → `common-annotation`

### Platform Deduplication Pattern

Most runtime logic lives in `platforms/shared/` (~30k LOC of Java). Fabric (~820 LOC, 19 files) and NeoForge (~720 LOC, 16 files) are thin wrappers (median ~40 LOC/file, max ~100). Two patterns:

1. **Abstract shared base** — `SharedBTEChunkGenerator`, `SharedBTEBiomeProvider`, `SharedDimensionHelper`, `SharedNBTHelper`, `SharedWorldGenRegion` contain all logic; platform subclasses add only CODEC definitions
2. **Composition** — `SharedDimensionPresetBiomeLoader` + `BiomePlatformAdapter` injected via constructor

**Only genuinely platform-specific:** CODEC definitions, mod loader API (`FabricLoader` vs `ModList`), data attachments (Cardinals vs NeoForge Attachments), event bus wiring.

#### Paper (`platforms/paper/`)

A Paper plugin has no mixins and no access wideners, and Paper changes the signatures of some vanilla methods. The module
therefore compiles the sources of `platforms/shared` again, against the Paper server, without `shared/mixin` and a few
classes that it replaces with its own version under the same name (list in `platforms/paper/build.gradle.kts`).

- `shared.platform.GameInternals`, `PlatformChunkGenerator`: every access to Minecraft that differs. Shared code outside
  `shared.mixin` must not use a mixin accessor, a widened member or a method Paper changes directly; add it here, in both versions.
- `BTEBootstrap` registers the generator codecs; `PresetDatapack` runs the shared registration on private copies of the
  world registries and writes the result to a datapack, which the server loads; `BiomeTagHandler` adds the biome tags.
- `paper.portals`: BTE portals with the vanilla portal block as fill. `PaperPortals` has the event listeners and the travel, `PortalStore`
  the record per portal (`bte_paper_portals.json` in the world folder), which replaces the colour of the mod's portal blocks.

#### Shared module key packages (`platforms/shared/`)

| Package | Contents |
|---------|----------|
| `shared.biome` | `SharedBTEBiomeProvider`, `SharedDimensionPresetBiomeLoader`, `BiomeRegistrar`, `BiomeFactory`, `BiomeTagMapper` (`BiomePlanResolver` lives in common-core) |
| `shared.gen` | `SharedBTEChunkGenerator`, `SharedWorldGenRegion`, `SharedShadowChunkGenerator`, `SharedChunkBuffer` |
| `shared.materials` | `SharedMaterials`, `SharedMaterialData`, `SharedMaterialReader`, `SharedMaterialTag` |
| `shared.dimensions` | `SharedDimensionHelper`, `DimensionManager`, `DimensionKeys` |
| `shared.commands` | `BTECommandRegistrar`, `DimensionCommands`, `ExportCommand`, `SpawnCommand`, `StructureCommand` |
| `shared.portals` | `SharedBTEPortalBlock`, `SharedBTETeleporter`, portal config/ignition |
| `shared.mixin` | Shared mixins and accessors registered in `bte-shared.mixins.json` (e.g. `BiomeDataMixin`, `WorldPresetTagsMixin`, `LevelGameRulesMixin`, `CocoaDecoratorMixin`); client-only mixins live in `platforms/shared/src/client` (`bte-shared-client.mixins.json`) |
| `shared.platform` | `GameInternals`, `PlatformChunkGenerator` — what differs between the mod loaders and Paper; replaced in `platforms/paper` |
| `shared.gamerules` | `GameRuleManager`, `GameRuleApplier` — per-dimension GameRules via mixin |
| `shared.rules` | `DimensionRules` and what enforces them: `DimensionTravel` (DimensionBelow/Above), `DimensionGravity`, `PlayerVisits` (messages, items) — read at every start, nothing stored in the world |
| `shared.time` | `DimensionClocks` (mod loaders: a clock manager per dimension, saved where Paper saves it), `TimeGroups` (`TimeGroup` of a WorldPreset: one `SharedClock` in the managers of all members, on Paper too) |
| `platform.noise` | `BTENoiseRouterData` — custom noise router with tunable cave scales |

#### Access wideners
All access wideners use the `official` namespace (MC 26.x is unobfuscated).
- `bte-shared.accesswidener` — shared module
- `bte.accesswidener` — Fabric
- NeoForge uses `META-INF/accesstransformer.cfg` at runtime; keep it in sync with the access wideners

### Shadow JAR Relocation

Dependencies are relocated to avoid classpath conflicts:
- `com.fasterxml.jackson` → `io.github.jmcjm.bte.dependency.jackson`
- `org.yaml.snakeyaml` → `io.github.jmcjm.bte.dependency.snakeyaml`
- `com.github.benmanes.caffeine` → `io.github.jmcjm.bte.dependency.caffeine` (per platform)

`META-INF/services` files are merged and relocated together with the classes (shared config in
`buildSrc/src/main/kotlin/platform-conventions.gradle.kts`). NeoForge (FML) refuses to load a jar whose service files
name classes that are not inside it.

### Key Files

| Purpose | Location |
|---------|----------|
| Chunk generation (shared) | `platforms/shared/.../gen/SharedBTEChunkGenerator.java` |
| Chunk generation (common) | `common/common-core/.../gen/BTEChunkGenerator.java` |
| Biome provider | `platforms/shared/.../biome/SharedBTEBiomeProvider.java` |
| Biome loading | `platforms/shared/.../biome/SharedDimensionPresetBiomeLoader.java` |
| Tree spawning | `common/common-customobject/.../customobject/TreeObject.java` |
| Cave/Ravine carvers | `common/common-generator/.../gen/carver/` |
| Materials mapping | `platforms/shared/.../materials/SharedMaterials.java` |
| World height constants | `common/common-util/.../constants/Constants.java` |
| Dimension settings | `common/common-util/.../config/settings/preset/DimensionSettings.java` |
| GameRule manager | `platforms/shared/.../gamerules/GameRuleManager.java` |
| GameRule applier | `platforms/shared/.../gamerules/GameRuleApplier.java` |
| World storage | `common/common-core/.../dimensions/BTEWorldStorage.java` |
| Noise router (caves) | `platforms/shared/.../noise/BTENoiseRouterData.java` |

### Configuration Files

- **DimensionPresetConfig.ini**: Per-dimension generation settings (height, caves, biome distribution, GameRules)
- **\*.bc files**: Biome configurations in `resources/DimensionPresets/DefaultPreset/Biomes/`
- **Fallbacks.ini** (optional, per DimensionPreset): replacements for blocks that do not exist. `BlockFallbacks` holds the rules; they are entered per thread while a preset or one of its objects is read
- **WorldPresets/\*.yaml**: World preset configs — compose full worlds from multiple DimensionPresets with per-dimension GameRules

### Preset Jars

`PresetUnpacker` (common-core) copies the presets in BTE's jar and in every jar that depends on BTE to the BTE folder. Each
DimensionPreset and each WorldPreset has its own `MajorVersion` / `MinorVersion`: raise `MinorVersion` after a change to a
bundled one, or installed copies stay as they are. OTG's WorldPresets had no version up to 0.4. Those copies, and deleted
ones, are only written together with a new DefaultPreset.

`PresetPacker` (common-core) makes such jars for the in-game editor. It and the WorldPacker below have the same rules: change both,
and put the case into `tools/worldpacker/testdata/cases.json`, which both tests read.

`tools/worldpacker/` is the program for preset authors that makes such jars, a Go module (1.27 or newer) outside the Gradle
build. Test and build it in that folder with `go test ./...` and `CGO_ENABLED=0 go build -trimpath`; it uses
`encoding/json/v2`, which needs no `GOEXPERIMENT` since Go 1.27. The workflow builds it for all systems on a version tag.

### Naming Conventions

- **DimensionPreset** (formerly "Preset"): defines terrain generation for a single dimension. Class: `DimensionPreset`, config: `DimensionPresetConfig.ini`, folder: `DimensionPresets/`
- **WorldPreset**: YAML file composing a full world from multiple DimensionPresets. Class: `WorldPresetConfig`, folder: `WorldPresets/`
- **GameRules hierarchy**: `DimensionPresetConfig.ini` (base) → WorldPreset YAML world-level (override) → WorldPreset YAML per-dimension (override). The YAML block `DimensionRules` has the same layers

## Terrain and Version Notes

### VolatilityWeight Values (IMPORTANT!)
**DO NOT "fix" VolatilityWeight1/VolatilityWeight2 values to 0-1 range!**

- Biome Bundle uses values ~48 (e.g. 48.0, 46.8) = **CORRECT**, smooth terrain
- DefaultPreset uses values 0-1 (e.g. 0.5, 0.45) = **WRONG**, jagged ugly terrain

Although the code in `sampleNoise()` compares `delta` (0-1) with `volatilityWeight`, higher values produce better visual results. DefaultPreset is an example of HOW NOT TO DO IT - its terrain is terribly jagged precisely because of low volatilityWeight values.

### World Height (1.18+)
- Overworld: MinY=-64, MaxY=319, Height=384

### Block Name Changes
- `Blocks.SHORT_GRASS` = short grass plant (NOT soil); `Blocks.GRASS` no longer exists
- `Blocks.GRASS_BLOCK` = grass soil block (use this for terrain)
- DefaultPreset biome "Extreme Hills" variants are named "Mountains" (folder `Biomes/extreme_hills/`)

### Carver Y-Coordinates
Carvers handle negative Y by using `y - bteWorldInfo.minY()` as BitSet index.

## Changelog

**After every feature, bug fix, or version bump, update `docs/CHANGELOG.md`.**

- Add entry under the current version/date section
- For version bumps, add a new `── Release: x.y.z ──` separator
- Keep entries concise but technical — what changed and why
- Group related changes under a single date heading
