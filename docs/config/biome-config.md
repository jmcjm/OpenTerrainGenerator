# Biome Config (.bc)

A `.bc` file defines a single biome: its identity, where it spawns, terrain shape, surface and stone blocks, colours and sounds, mob spawns, vanilla structures, underground-biome behaviour, and its resource queue.

Biome files live in the preset's biome folders, e.g. `DimensionPresets/<PresetName>/Biomes/<BiomeName>.bc` (subfolders such as `Biomes/Underground/` are allowed and purely organisational).

For preset-wide (dimension-level) settings — biome distribution, world cave settings, dimension properties — see [DimensionPresetConfig.ini](dimension-preset-config.md). Resource spawning (ores, plants, trees, BO objects, dungeons, lakes) uses a separate syntax documented on the [Resource Queue](resource-queue.md) page.

!!! tip "In-game editor"
    Every setting on this page is also editable in the in-game [editor](../editor/index.md#biomes), which reflects over the same config definitions — newly added settings appear automatically under the relevant tab.

## Materials

Block settings accept either modern resource locations (`minecraft:grass_block`, `modid:block`) or legacy OTG names (`GRASS_BLOCK`, `STONE`). Colours are hex, written as `0xRRGGBB`.

---

## Identity

Settings that define a biome's name and how it appears in the game UI.

### DisplayName

Controls what name appears in the F3 overlay and similar info screens. Defaults to the biome file name (with spaces inserted before capital letters) if left blank.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | `""` |

### VanillaBiome

The vanilla (or modded) biome this biome represents, for example `minecraft:forest`. Leave empty to disable. When set, the biome inherits from that biome:

- **Biome tags** — the biome joins every biome tag the vanilla biome belongs to, including tags it is a member of only through nested tags (for example `#minecraft:is_ocean` inside `#minecraft:required_ocean_monument_surrounding`). This is in addition to the tags derived from `BiomeDictTags`; those are never removed.
- **Environment attributes** — environment sounds, music, gameplay flags, ambient particles, sky and fog colours, snow golem melting, fire burnout, the creature spawn probability during world generation, and the other attributes vanilla stores per biome.
- **Climate** — precipitation and the temperature modifier. `BiomeTemperature` and `BiomeWetness` always come from this file.

Mob spawns are **not** inherited; use [InheritMobsBiomeName](#inheritmobsbiomename) for that.

**Precedence:** a value set explicitly in this `.bc` file wins over the inherited one. BTE's own built-in defaults are only used for attributes the vanilla biome does not set. For `AmbientSound`, `MoodSound`, `AdditionsSound` and `Music`, an empty value inherits the vanilla biome's value and `none` disables it (see [Sounds & Music](#sounds-music)).

**Dimension check:** the vanilla biome must belong to the dimension the preset generates (judged by the `#minecraft:is_overworld`, `#minecraft:is_nether` and `#minecraft:is_end` tags; for `DimensionType: OTG` by the preset's position in `DefaultDimensions`). A biome from another dimension — for example `minecraft:crimson_forest` in an overworld preset — is rejected with a warning in the log, and the biome then inherits nothing: no tags, no attributes, no climate. The same applies to an id that is not a valid biome id or does not exist in the biome registry. Biomes that are in none of the three dimension tags (some modded biomes) are accepted.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | *(empty)* |

```properties
VanillaBiome: minecraft:forest
```

---

## Biome Tags

Settings that classify a biome for use by tag generation and other mods.

### BiomeType

Determines the base terrain block used for this biome and which dimension it belongs to. `OVERWORLD` uses grass blocks, `NETHER` uses netherrack, `END` uses end stone.

| Property | Value |
|----------|-------|
| Type | `enum` |
| Default | `OVERWORLD` |
| Options | `OVERWORLD`, `NETHER`, `END` |

### BiomeTags

A list of tag strings used by other mods to identify this biome and place modded blocks, items, and mobs. Tags also drive BTE's internal biome-property flags (e.g. `HOT`, `DRY`, `SANDY`).

At world load, these are bound to the Minecraft biome tag registry as the matching vanilla tags (`minecraft:is_forest`, `minecraft:is_taiga`, …) and `c:` convention tags (`c:is_snowy`, `c:is_cold/overworld`, …). Together with the dimension tag derived from `BiomeType` (`minecraft:is_overworld`/`is_nether`/`is_end` plus the `c:` counterpart), this is what makes tag-targeted biome modifiers from other mods (modded ores, mob spawns) apply to BTE biomes. Biomes with `TemplateForBiome: true` are unaffected — they reuse an existing registered biome that already carries its own tags.

| Property | Value |
|----------|-------|
| Type | `string list` |
| Default | `""` (empty) |

```properties
BiomeTags: HOT, DRY, SANDY, OVERWORLD
```

---

## Placement

Settings that control where and how often a biome spawns, its map colour, and its river/isle/border relationships.

### BiomeSize

Determines which biome layer this biome generates in, relative to `GenerationDepth`. Higher numbers produce smaller biomes; lower numbers produce larger ones. Isle and border biomes use their own size overrides.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `4` |
| Range | `0` – `20` |

### BiomeRarity

Spawn weight for this biome relative to others in the same layer. A value of 100 gives roughly a 1-in-6 chance when six normal biomes exist; 50 gives roughly 1-in-11. Has no effect on Ocean or River biomes unless they are also added as normal biomes.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `100` |
| Range | `0` – `2147483647` |

### BiomeMapColor

Hex colour used as the pixel colour when `BiomeMode` is set to `FromImage`.

| Property | Value |
|----------|-------|
| Type | `color` |
| Default | `0xFFFFFF` |

```properties
BiomeMapColor: 0x3F76E4
```

### RiverBiome

The biome that replaces rivers passing through this biome.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | `River` |

### IsleInBiomes

List of biomes inside which this biome may spawn as an island. The biome must also be listed in `IsleBiomes` in `DimensionPresetConfig.ini`.

| Property | Value |
|----------|-------|
| Type | `string list` |
| Default | `Ocean` |

```properties
IsleInBiomes: Ocean, DeepOcean
```

### BiomeSizeWhenIsle

Biome layer size used when this biome spawns as an isle (in `BiomeMode: Normal`). Must be a larger number than the host biome's `BiomeSize` so the island is physically smaller.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `6` |
| Range | `0` – `20` |

### BiomeRarityWhenIsle

Spawn rarity used when this biome spawns as an isle in `BiomeMode: Normal`.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `97` |
| Range | `0` – `2147483647` |

### BorderInBiomes

List of biomes that this biome can border. The biome must also be listed in `BorderBiomes` in `DimensionPresetConfig.ini`.

| Property | Value |
|----------|-------|
| Type | `string list` |
| Default | *(empty)* |

```properties
BorderInBiomes: Ocean
```

### OnlyBorderNear

Whitelist of neighbouring biomes that must be adjacent for this border biome to spawn. When non-empty, `NotBorderNear` is ignored.

| Property | Value |
|----------|-------|
| Type | `string list` |
| Default | *(empty)* |

```properties
OnlyBorderNear: Plains, Forest
```

### NotBorderNear

Blacklist of neighbouring biomes that prevent this border biome from spawning. Only consulted when `OnlyBorderNear` is empty.

| Property | Value |
|----------|-------|
| Type | `string list` |
| Default | *(empty)* |

```properties
NotBorderNear: ExtremeHills
```

### BiomeSizeWhenBorder

Biome layer size used when this biome spawns as a border (in `BiomeMode: Normal`). Must be a larger number than the host biome's `BiomeSize` so the border is physically narrower.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `8` |
| Range | `0` – `20` |

---

## Terrain Shape

Controls how the heightmap is shaped for this biome — base elevation, noise layers, smoothing at biome borders, and per-height density overrides.

### BiomeHeight

Controls the base elevation added during terrain generation, as in OTG 1.12: each `1.0` moves the column centre by `BiomeHeightWeight × (2^WorldHeightScaleBits / 8 + 1)` noise cells (33 blocks at 8 bits with the default weight 0.125). With all world settings at their defaults, `0.0` puts the centre at Y 123.75 at 8 bits and Y 63.75 at 7 bits, both counted from Y 0. Negative values push terrain below sea level. Neighbouring biomes blend with weight `1 / (BiomeHeight + 2)`, as in OTG.

| Property | Value |
|----------|-------|
| Type | `float` |
| Default | `0.1` |
| Range | `-10.0` – `10.0` |

### BiomeVolatility

Scales the amplitude of the base terrain noise for this biome. Higher values produce more dramatic hills and valleys.

| Property | Value |
|----------|-------|
| Type | `float` |
| Default | `0.3` |
| Range | `-1000.0` – `1000.0` |

### SmoothRadius

Width of the blending zone between this biome and its neighbours. The actual smooth area in blocks is approximately `(thisSmoothRadius + 1 + neighbourSmoothRadius) × 4`.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `2` |
| Range | `0` – `32` |

### CustomHeightControlSmoothRadius

Same blending logic as `SmoothRadius` but applies only to the `CustomHeightControl` noise layer.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `2` |
| Range | `0` – `32` |

### PeakFactor

Multiplier for how strongly this biome responds to continental peaks — the large-scale upward undulation of the continental noise (see `ContinentalScale`/`ContinentalBias` in the DimensionPreset config). `1.0` = full response, values between `0` and `1` = weaker peaks, `0` = this biome ignores continental peaks entirely (flat baseline). Negative values invert the response, so continental peaks *lower* the terrain instead of raising it. Use high values (e.g. `2.0`) for mountain/peak biomes.

With `ContinentalCurve: Legacy` in the DimensionPreset config the value is not a multiplier: `PeakFactor - 1` is added to the 1.12 curve where it rises, exactly as 1.12's `MaxAverageHeight` was. `1.0` is then 1.12's default `0`, and `0` lowers the peak side instead of flattening it.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `1.0` |
| Range | `-1000.0` – `1000.0` |

> **Migration:** This setting replaces the old `MaxAverageHeight`. Older configs (before `ConfigVersion: 3`) are converted automatically — the key is renamed and the 0-centered additive value is shifted to the new multiplier scale (`value + 1`).

### ValleyFactor

Multiplier for how strongly this biome responds to continental valleys — the downward undulation of the continental noise, typically the ocean floor. `1.0` = full response, values between `0` and `1` = shallower valleys, `0` = none. Negative values invert the response, so continental valleys *raise* the terrain instead of lowering it. Use high values (e.g. `2.0`) for deep-ocean biomes.

With `ContinentalCurve: Legacy` in the DimensionPreset config the value is not a multiplier: `ValleyFactor - 1` is subtracted from the 1.12 curve where it falls, exactly as 1.12's `MaxAverageDepth` was. `1.0` is then 1.12's default `0`, and values below `1` lift the valley side, up to above the baseline.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `1.0` |
| Range | `-1000.0` – `1000.0` |

> **Migration:** This setting replaces the old `MaxAverageDepth`. Older configs (before `ConfigVersion: 3`) are converted automatically — the key is renamed and the 0-centered additive value is shifted to the new multiplier scale (`value + 1`).

### Volatility1

An independent noise layer that adds chaos to the landscape on top of the biome height. Larger positive values = more chaotic terrain; negative values calm it down. The DimensionPreset's `NoiseAmplitude` scales this contribution globally across all biomes.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `1.0` |
| Range | `-10000.0` – `1000.0` |

> **Note:** Negative config values are transformed internally as `v = 1 / (|v| + 1)`. The raw negative value is never used directly.

> **Migration:** A config without `ConfigVersion` (version 1, the OTG 1.12 format) is converted as OTG 1.12 read it: negative `v` becomes `1 / (|v| + 1)`, any other `v` becomes `v + 1`. `VolatilityWeight1` becomes `(w - 0.5) * 24` and `VolatilityWeight2` becomes `(0.5 - w) * 24`.

### Volatility2

Second independent noise layer, identical behaviour to `Volatility1` — an additive second chaos octave.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `1.0` |
| Range | `-10000.0` – `1000.0` |

> **Note:** Same negative-value transformation as `Volatility1` applies.

### VolatilityWeight1

Controls how much `Volatility1` contributes relative to `Volatility2`. The engine compares these weights against an internal 0–1 delta to blend the two noise layers.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `0.45` |
| Range | `-1000.0` – `1000.0` |

!!! warning "Do not 'fix' these to 0–1"
    Although the blending delta is in the 0–1 range, values around **46–48** (as used in Biome Bundle) produce smooth terrain, while values of 0–1 (as in DefaultPreset) produce jagged, ugly terrain. The high values are intentional — do not "correct" them to the 0–1 range.

### VolatilityWeight2

Controls how much `Volatility2` contributes. See `VolatilityWeight1` for the higher-values caveat.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `0.5` |
| Range | `-1000.0` – `1000.0` |

### BiomeFractureHorizontal

Multiplier on the DimensionPreset's effective `FractureHorizontal` (the value after the legacy `+1` conversion; `FractureHorizontal: 0.0` in an old-format preset means an effective `1.0`) for this biome only. The biome's terrain noise is sampled at `effective FractureHorizontal × BiomeFractureHorizontal`. Values above `1.0` give finer noise and therefore rougher terrain with steeper slopes; values below `1.0` give smoother, more gradual terrain. Use it to make mountains rough while plains stay smooth, which the preset-wide `FractureHorizontal` cannot do.

Blended across `SmoothRadius` like the other biome terrain settings. Where biomes with different values meet, the noise is sampled once per distinct value and the results are blended by weight (blending the frequency itself would stretch the terrain at biome borders far from the world origin). Such border columns cost one extra noise evaluation per distinct value.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `1.0` (no change) |
| Range | `0.01` – `100.0` |

### BiomeFractureVertical

Multiplier on the DimensionPreset's effective `FractureVertical` for this biome only, with the same semantics and blending as `BiomeFractureHorizontal`. Values above `1.0` give more vertical variation (cliffs, overhangs, floating bits at high values); values below `1.0` less.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `1.0` (no change) |
| Range | `0.01` – `100.0` |

### Jaggedness

Amplitude of a ridged, high-frequency 2D height term — the BTE analogue of vanilla's peak `jaggedness`. The term is `(1 − |n|)²` of a small fractal noise seeded from the world seed: `1` along sharp crests, lower in between. It is added to the column's height centre, so `1.0` raises the terrain by up to about 8 blocks (one noise cell) along the crests and less between them. The term is never negative and averages about `0.5`, so it also lifts the whole biome: by about `0.5 × Jaggedness × 8` blocks on average (about 4 blocks per `1.0`). Lower `BiomeHeight` a little if the biome should keep its old mean height. Use it on peak biomes to get sharp, rugged tops.

Blended across `SmoothRadius` like the other biome terrain settings: neighbouring biomes without `Jaggedness` count as `0`, so the effect fades out at the biome border. `0` turns the term off and costs nothing.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `0.0` (off) |
| Range | `0.0` – `100.0` |

### JaggednessScale

Horizontal frequency multiplier of the `Jaggedness` ridges. `1.0` = ridges roughly 48 blocks apart, `1.5` = denser, `0.5` = twice as wide. The value is limited to `1.5`: the finest of the three ridge octaves has a period of about 12 blocks at `1.0`, so above `1.5` it becomes shorter than two 4-block noise cells and aliases into noise instead of finer ridges. Where biomes with different scales meet, the noise is evaluated once per scale and blended by amplitude. Does nothing when `Jaggedness` is `0`.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `1.0` |
| Range | `0.01` – `1.5` |

### BiomeRoughnessMask

How strongly the DimensionPreset's roughness mask (`RoughnessMaskFloor` below `1.0`) applies to this biome. `1.0` = fully: the biome is smooth in the mask's smooth zones and keeps its full roughness only in the rough zones. `0.0` = ignored: the biome keeps its full roughness everywhere, which suits mountains and peaks that should always be rugged. Values in between give a partial effect.

Blended across `SmoothRadius` like the other biome terrain settings, so the effect fades at borders between biomes with different values. When every biome around a column has `0`, the mask is not sampled there. Does nothing while the preset's roughness mask is off.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `1.0` (fully subject to the mask) |
| Range | `0.0` – `1.0` |

### DisableBiomeHeight

When `true`, disables all noise except `Volatility1` and `Volatility2`, and removes the default block-chance-from-height calculation. Useful for flat or fully custom terrain shapes.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### CustomHeightControl

A list of doubles, one per noise cell of 8 blocks, starting at the bottom of the world: entry 0 is `MinY` (Y -64 in the overworld), not Y 0. Positive values increase the chance of solid blocks in that layer; negative values decrease it. Values can be very large depending on the desired effect. Unlike the column centre, which counts from Y 0 as in OTG 1.12, this index counts from `MinY`; a list written for OTG 1.12, where entry 0 is Y 0, needs 8 zeros in front of it to act at the same heights in a world with `MinY` -64.

| Property | Value |
|----------|-------|
| Type | `double[]` (one entry per noise cell; 49 in a 384-block world) |
| Default | *(all zeros — no effect)* |

```properties
# Empty layer just above bedrock, rest normal
CustomHeightControl: 0.0,-2500.0,0.0,0.0,0.0,0.0,0.0,0.0,0.0,0.0,0.0,0.0,0.0,0.0,0.0,0.0,0.0
```

---

## Blocks & Surface

Defines which blocks form the terrain surface, subsurface, stone base, and fluid fills, plus block-replacement rules and noise-driven surface variation.

### StoneBlock

The block filling the stone layer beneath the surface. When set to anything other than `minecraft:stone` (a "custom" stone block), it fills the entire column — **including below Y=0** — overriding the normal deepslate substitution. When left as `minecraft:stone`, terrain generation uses a **noisy / wavy** stone-to-deepslate transition around Y=0 (not a flat cut); non-terrain callers such as BO4 block replacement still use a flat cut at Y=0. A world with `MinY: 0` or higher has no deepslate.

| Property | Value |
|----------|-------|
| Type | `material` |
| Default | `minecraft:stone` |

### SurfaceBlock

The block placed on the topmost exposed surface of terrain (e.g. grass, sand, mycelium).

| Property | Value |
|----------|-------|
| Type | `material` |
| Default | `minecraft:grass_block` |

### UnderWaterSurfaceBlock

The surface block used when the column top is below the water level. Defaults to `SurfaceBlock` if not set.

| Property | Value |
|----------|-------|
| Type | `material` |
| Default | `minecraft:dirt` |

### GroundBlock

The block placed in the subsurface layer immediately beneath `SurfaceBlock` (typically dirt, sand, etc.).

| Property | Value |
|----------|-------|
| Type | `material` |
| Default | `minecraft:dirt` |

### SandstoneBlock

The block that replaces vanilla sandstone when it generates under sand surfaces.

| Property | Value |
|----------|-------|
| Type | `material` |
| Default | `minecraft:sandstone` |

### RedSandstoneBlock

The block that replaces vanilla red sandstone under red sand surfaces.

| Property | Value |
|----------|-------|
| Type | `material` |
| Default | `minecraft:red_sandstone` |

### WaterBlock

The block used to fill the water level range (between `WaterLevelMin` and `WaterLevelMax`). Only used when `UseWorldWaterLevel` is `false`.

| Property | Value |
|----------|-------|
| Type | `material` |
| Default | `minecraft:water` |

### IceBlock

The block used where water freezes at the surface in cold biomes. Only used when `UseWorldWaterLevel` is `false`.

| Property | Value |
|----------|-------|
| Type | `material` |
| Default | `minecraft:ice` |

### PackedIceBlock

The block used for packed-ice surfaces (e.g. iceberg interiors).

| Property | Value |
|----------|-------|
| Type | `material` |
| Default | `minecraft:packed_ice` |

### SnowBlock

The block placed as a snow layer on surfaces in cold biomes.

| Property | Value |
|----------|-------|
| Type | `material` |
| Default | `minecraft:snow_block` |

### CooledLavaBlock

The block used for cooled or frozen lava. Set to `minecraft:obsidian` to simulate frozen lava lakes in cold biomes. Only used when `UseWorldWaterLevel` is `false`.

| Property | Value |
|----------|-------|
| Type | `material` |
| Default | `minecraft:lava` |

### WaterLevelMax

The upper Y boundary of fluid fill. Every empty block at or below this level (down to `WaterLevelMin`) is filled with `WaterBlock`. Only used when `UseWorldWaterLevel` is `false`.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `63` |
| Range | world min Y – world max Y |

### WaterLevelMin

The lower Y boundary of fluid fill. Only used when `UseWorldWaterLevel` is `false`.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `0` |
| Range | world min Y – world max Y |

### UseWorldWaterLevel

When `true`, `WaterLevelMax`, `WaterLevelMin`, `WaterBlock`, `IceBlock` and `CooledLavaBlock` come from `DimensionPresetConfig.ini`, and the values of the biome are not used.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `true` |

### UseFrozenOceanTemperature

When `true`, applies variable noise-based temperature within the biome to create patches of open water and ice — replicating vanilla Frozen Ocean behaviour.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### ReplacedBlocks

Post-generation block replacement rules. Replaces one block type with another, optionally within a Y-range. Affects the blocks of the terrain itself (stone, deepslate, water, surface and ground blocks) and these resources: `CustomObject`, `CustomStructure`, `Ore`, `UnderWaterOre`, `Vein`, `SurfacePatch`, `Boulder`, `IceSpike`. BO objects with `DoReplaceBlocks: false` are exempt.

| Property | Value |
|----------|-------|
| Type | `string list` |
| Default | *(empty — no replacements)* |

```properties
# Replace grass with dirt from Y 100-127, and gravel with glass everywhere
ReplacedBlocks: (GRASS,DIRT,100,127),(GRAVEL,GLASS)

# Plain stone instead of deepslate, down to the bottom of the world
ReplacedBlocks: (minecraft:deepslate,minecraft:stone)
```

### SurfaceAndGroundControl

Noise-driven surface/ground block variation. Each column has a noise value roughly in the range −7 to 7 (values near 0 most common). You define threshold bands: below each `MaxNoise` a specific surface / underwater-surface / ground triple is used. Supports special modes: `Mesa`, `MesaForest`, `MesaBryce`, and `Iceberg <SAGC>`.

| Property | Value |
|----------|-------|
| Type | `string` (parsed surface generator expression) |
| Default | *(empty — uses `SurfaceBlock`/`GroundBlock` directly)* |

```properties
# SurfaceBlock,UnderWaterSurfaceBlock,GroundBlock,MaxNoise[,...]
SurfaceAndGroundControl: STONE,STONE,STONE,-0.8,GRAVEL,GRAVEL,STONE,0.0,DIRT,DIRT,DIRT,10.0

# Mesa mode
SurfaceAndGroundControl: Mesa

# Iceberg with custom inner surface
SurfaceAndGroundControl: Iceberg STONE,STONE,STONE,-0.8,GRAVEL,GRAVEL,STONE,10.0
```

---

## Visuals & Weather

Sky/water/grass/foliage/fog colours, noise-driven colour control sets, the grass colour modifier, temperature, wetness, and ambient particles.

### SkyColor

The colour of the sky in this biome.

| Property | Value |
|----------|-------|
| Type | `color` |
| Default | `0x7BA5FF` |

### WaterColor

The colour of the water in this biome.

| Property | Value |
|----------|-------|
| Type | `color` |
| Default | `0xFFFFFF` |

### WaterColorControl

Noise-driven water colour override. Maps noise thresholds to colours; falls back to `WaterColor` above the highest threshold. Syntax: `Color,MaxNoise[,Color,MaxNoise,...]`.

| Property | Value |
|----------|-------|
| Type | `color set` |
| Default | *(not set)* |

```properties
WaterColorControl: 0xFFFFFF,-0.8,0x000000,0.0
```

### GrassColor

The colour of the grass in this biome.

| Property | Value |
|----------|-------|
| Type | `color` |
| Default | `0xFFFFFF` |

### GrassColorControl

Noise-driven grass colour override. See `WaterColorControl` for syntax.

| Property | Value |
|----------|-------|
| Type | `color set` |
| Default | *(not set)* |

### GrassColorModifier

Biome-specific modifier applied on top of the grass colour tint.

| Property | Value |
|----------|-------|
| Type | `enum` |
| Default | `None` |
| Options | `None`, `Swamp`, `DarkForest` |

### FoliageColor

The colour of the foliage (leaves) in this biome.

| Property | Value |
|----------|-------|
| Type | `color` |
| Default | `0xFFFFFF` |

### FoliageColorControl

Noise-driven foliage colour override. See `WaterColorControl` for syntax.

| Property | Value |
|----------|-------|
| Type | `color set` |
| Default | *(not set)* |

### FogColor

The colour of the fog in this biome.

| Property | Value |
|----------|-------|
| Type | `color` |
| Default | `0x000000` |

### FogDensity

How thick the fog of this biome is. `0.0` keeps the fog of the dimension. Above that the view ends at `520 * (1 - FogDensity)` blocks: 260 for `0.5`, 52 for `0.9`. A fog that ends behind the render distance is not visible, so low values only matter with a large render distance. It needs no mod on the client.

| Property | Value |
|----------|-------|
| Type | `float` |
| Default | `0.0` |
| Range | `0.0` – `1.0` |

### WaterFogColor

The colour of the fog rendered below the water surface in this biome.

| Property | Value |
|----------|-------|
| Type | `color` |
| Default | `0x000000` |

### ParticleType

A particle that floats in the air of this biome. `ParticleProbability` has to be above `0.0`. Only particles without options can be used, so `minecraft:dust` or `minecraft:block` cannot; BTE logs a warning for those. When the setting is empty, a biome with `VanillaBiome` keeps the particles of that biome.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | *(empty)* |

```properties
ParticleType: minecraft:white_ash
```

### ParticleProbability

How often the particle of `ParticleType` appears. Vanilla uses about `0.118` for the ash of the basalt deltas and `0.014` for the spores of the warped forest.

| Property | Value |
|----------|-------|
| Type | `float` |
| Default | `0.0` |
| Range | `0.0` – `1.0` |

### BiomeTemperature

Controls whether precipitation falls as rain or snow, and snow placement. Values below `0.15` cover the whole biome in snow and ice. Values from `0.15` to about `0.4` cause snow on mountains, from Y 120 with `0.2`, if the DimensionPreset has `BetterSnowFall: true` or the biome has `Registry(minecraft:freeze_top_layer,TOP_LAYER_MODIFICATION)`.

Negative values are colder than `0.0`, like vanilla's snowy biomes (frozen peaks `-0.7`, snowy taiga `-0.5`, snowy slopes `-0.3`, grove `-0.2`). Such a biome is permanently covered in snow and its water freezes.

| Property | Value |
|----------|-------|
| Type | `float` |
| Default | `0.5` |
| Range | `-2.0` – `2.0` |

### BiomeWetness

The biome's downfall. Without a [VanillaBiome](#vanillabiome), `0.0` makes the biome dry, as in OTG 1.12 and 1.16: no rain or snow falls, the weather does not lay snow or fill cauldrons, fire is not put out by rain and lightning does not strike there. Snow and ice laid at world generation still follow `BiomeTemperature`. Any other value lets it rain, or snow where `BiomeTemperature` is cold enough. With a `VanillaBiome`, whether it rains comes from that vanilla biome and this value does not change it.

| Property | Value |
|----------|-------|
| Type | `float` |
| Default | `0.5` |
| Range | `0.0` – `1.0` |

---

## Sounds & Music

Ambient, mood, and additions sounds, plus biome music and its playback timing.

### AmbientSound

Looping ambient sound for the biome. Without `VanillaBiome`, an empty value and `none` both disable it. With `VanillaBiome`, an empty value inherits the vanilla biome's ambient sound and `none` disables it. If the vanilla biome has no ambient sounds of its own (overworld and end biomes) and `AmbientSound`, `MoodSound` and `AdditionsSound` are all empty, the biome sets no ambient sounds at all and the dimension's apply (the overworld's cave mood sound, for example).

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | *(empty)* |

```properties
AmbientSound: minecraft:ambient.cave
```

### MoodSound

Mood sound (plays at low frequency in dark areas). Without `VanillaBiome`, an empty value and `none` both disable it. With `VanillaBiome`, an empty value inherits the vanilla biome's mood sound, including its delay, search range and offset, and `none` disables it.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | `minecraft:ambient.cave` |

### MoodSoundDelay

Delay in ticks between mood sound plays.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `6000` |
| Range | `0` – `2147483647` |

### MoodSearchRange

Maximum distance in blocks from the player at which the mood sound may play.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `8` |
| Range | `0` – `2147483647` |

### MoodOffset

Spatial offset applied to the mood sound event position.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `2.0` |

### AdditionsSound

High-frequency additions sound layer. Without `VanillaBiome`, an empty value and `none` both disable it. With `VanillaBiome`, an empty value inherits the vanilla biome's additions sound, including its tick chance, and `none` disables it.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | *(empty)* |

```properties
AdditionsSound: minecraft:ambient.soul_sand_valley.additions
```

### AdditionsTickChance

Per-tick probability that the additions sound plays.

| Property | Value |
|----------|-------|
| Type | `double` |
| Default | `0.0` |

### Music

Background music for the biome. Accepts a resource location. Without `VanillaBiome`, an empty value and `none` both play the dimension's music. With `VanillaBiome`, an empty value inherits the vanilla biome's music (or the dimension's, if it has none) and `none` plays no music in this biome.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | *(empty)* |

```properties
Music: minecraft:music.overworld.lush_caves
```

### MusicMinDelay

Minimum delay in ticks before music restarts after finishing.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `0` |
| Range | `0` – `2147483647` |

### MusicMaxDelay

Maximum delay in ticks before music restarts after finishing.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `0` |
| Range | `0` – `2147483647` |

### ReplaceCurrentMusic

When `true`, this biome's music immediately replaces whatever is currently playing.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

---

## Mob Spawning

Which mobs spawn in this biome, grouped by category, plus an inheritance shortcut for reusing another biome's spawn lists. All mob-list settings share the same JSON array format:

```properties
SpawnMonsters: [{"mob": "minecraft:spider", "weight": 100, "min": 4, "max": 4}, {"mob": "minecraft:zombie", "weight": 100, "min": 4, "max": 4}]
```

### SpawnMonsters

Hostile mobs (zombies, skeletons, creepers, spiders, etc.).

| Property | Value |
|----------|-------|
| Type | `mob list (JSON)` |
| Default | *(empty list)* |

### SpawnCreatures

Friendly overworld creatures (sheep, cows, pigs, chickens, foxes, etc.).

| Property | Value |
|----------|-------|
| Type | `mob list (JSON)` |
| Default | *(empty list)* |

### SpawnWaterCreatures

Water creatures (squids, dolphins).

| Property | Value |
|----------|-------|
| Type | `mob list (JSON)` |
| Default | *(empty list)* |

### SpawnAmbientCreatures

Ambient creatures (bats).

| Property | Value |
|----------|-------|
| Type | `mob list (JSON)` |
| Default | *(empty list)* |

### SpawnWaterAmbientCreatures

Ambient water creatures (cod, salmon, pufferfish, tropical fish).

| Property | Value |
|----------|-------|
| Type | `mob list (JSON)` |
| Default | *(empty list)* |

### SpawnAxolotls

Axolotls (in vanilla only lush caves spawn them). Uses the vanilla `axolotls` mob category, which has its own mob cap.

| Property | Value |
|----------|-------|
| Type | `mob list (JSON)` |
| Default | *(empty list)* |

```properties
SpawnAxolotls: [{"mob": "minecraft:axolotl", "weight": 10, "min": 4, "max": 6}]
```

### SpawnUndergroundWaterCreatures

Underground water creatures (in vanilla only glow squids). Uses the vanilla `underground_water_creature` mob category, which has its own mob cap.

| Property | Value |
|----------|-------|
| Type | `mob list (JSON)` |
| Default | *(empty list)* |

```properties
SpawnUndergroundWaterCreatures: [{"mob": "minecraft:glow_squid", "weight": 10, "min": 4, "max": 6}]
```

### SpawnMiscCreatures

Miscellaneous creatures (iron golems, snow golems, villagers).

| Property | Value |
|----------|-------|
| Type | `mob list (JSON)` |
| Default | *(empty list)* |

### InheritMobsBiomeName

Inherit the mob spawn lists of another biome (BTE or vanilla). The inherited mobs are added to the lists of this biome. A mob that this biome names itself in the same list (`SpawnMonsters`, `SpawnCreatures`, ...) is not inherited, so its own weight and group size count.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | *(empty)* |

```properties
InheritMobsBiomeName: minecraft:plains
```

---

## Vanilla Structures

These settings control which vanilla Minecraft structures may spawn in a biome. Two systems exist side by side: the **legacy settings** below (enum/bool/float per structure type) and the **[structure tags](#structure-tags)** which are the runtime-authoritative on/off flags. On load, legacy settings are folded into the tag config automatically — you do not need to set both. Prefer the structure tags for new configs.

!!! note "Dead size/probability settings"
    `PillagerOutpostSize`, `BastionRemnantSize`, `MineshaftProbability`, `BuriedTreasureProbability`, `OceanRuinsLargeProbability`, and `OceanRuinsClusterProbability` are parsed and stored but **currently ignored at runtime on Fabric and NeoForge** — the tag system is binary on/off. They are documented for completeness.

### StrongholdsEnabled

Toggles strongholds spawning in this biome.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `true` |

### OceanMonumentsEnabled

Toggles ocean monuments spawning in this biome.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### WoodlandMansionsEnabled

Toggles woodland mansions spawning in this biome.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### NetherFortressesEnabled

Toggles nether fortresses spawning in this biome.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### BuriedTreasureEnabled

Toggles buried treasure spawning in this biome.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### BuriedTreasureProbability

Probability of buried treasure spawning. *(Dead at runtime — see note above.)*

| Property | Value |
|----------|-------|
| Type | `float` |
| Default | `0.01` |
| Range | `0.0` – `1.0` |

### ShipWreckEnabled

Toggles shipwrecks spawning in this biome.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### ShipWreckBeachedEnabled

Toggles beached shipwrecks spawning in this biome.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### PillagerOutpostEnabled

Toggles pillager outposts spawning in this biome.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### PillagerOutpostSize

Size of the pillager outpost. *(Dead at runtime.)*

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `7` |
| Range | `0` – `2147483647` |

### BastionRemnantEnabled

Toggles bastion remnants spawning in this biome.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### BastionRemnantSize

Size of the bastion remnant. *(Dead at runtime.)*

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `6` |
| Range | `0` – `2147483647` |

### NetherFossilEnabled

Toggles nether fossils spawning in this biome.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### EndCityEnabled

Toggles end cities spawning in this biome.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### VillageType

The type of village that can spawn. Use `disabled` to suppress villages entirely.

| Property | Value |
|----------|-------|
| Type | `enum` |
| Default | `disabled` |
| Options | `disabled`, `wood`, `sandstone`, `taiga`, `savanna`, `snowy` |

### VillageSize

How large the villages that start in this biome grow. The value is the depth of Minecraft's village structure: how many streets and houses in a row can lead away from the centre. The biome at the village centre decides, also where the village reaches into other biomes.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `6` |
| Range | `1` – `20`, other values count as the nearest one |

With `6` the village is the one Minecraft, a data pack or a mod defines, unchanged. Smaller values give smaller villages. Larger ones also lift Minecraft's limit of 80 blocks from the centre, up to what a structure can reach at all: 104 to 116 blocks. From about `10` most villages fill that square, and larger values only pack more houses between the streets.

Averages of 25 villages of each type on flat ground. "Slowest" is the longest time one village took there, on one CPU core.

| `VillageSize` | Houses, `wood` | Houses, `sandstone` | Houses, `savanna` | Houses, `snowy` | Houses, `taiga` | Widest extent from the centre | Slowest, flat ground |
|---|---|---|---|---|---|---|---|
| `3` | 6 | 7 | 5 | 6 | 4 | 71 blocks | 0.01 s |
| `6` | 18 | 15 | 14 | 19 | 14 | 80 blocks | 0.1 s |
| `8` | 29 | 22 | 23 | 28 | 22 | 116 blocks | 0.2 s |
| `10` | 43 | 28 | 34 | 39 | 33 | 116 blocks | 0.6 s |
| `15` | 77 | 41 | 61 | 69 | 58 | 116 blocks | 2 s |
| `20` | 103 | 51 | 79 | 93 | 79 | 116 blocks | 4 s |

On hilly ground large villages take much longer. Of six villages in DefaultPreset, the slowest took 0.3 s with `6`, 2.1 s with `10` and 24.6 s with `20`. The server can stand still for that time, for example when a player arrives near a village that has not been generated yet, or with `/locate`. Unless the land is flat, take about `10` as the maximum.

The setting applies to structures of the type `minecraft:jigsaw` in the structure tag `#minecraft:village`, so also to such villages of mods. The value is the depth itself, not a change to it: a mod village with depth `3` grows with `5`. Give large villages room with `VillageSpacing` in the DimensionPreset config: two villages can touch if their centres are less than 15 chunks apart.

!!! note "Presets from OTG 1.12"
    In OTG 1.12 `VillageSize` stood in the `WorldConfig.ini`, went from `0` to `10` and set how many of each house a village could have. BTE ignores that line today: write `VillageSize` into each biome config that has a `VillageType`. The numbers mean something else, too. A 1.12 village with `0` had 17 houses on average (fields included), which is `6` today. With `3` it had 37 and with `10` it had 42, as the streets ended before all houses were used up: both are about `10` today.

### MineshaftType

The type of mineshaft that can spawn.

| Property | Value |
|----------|-------|
| Type | `enum` |
| Default | `normal` |
| Options | `disabled`, `normal`, `mesa` |

### MineshaftProbability

Probability of a mineshaft spawning. *(Dead at runtime.)*

| Property | Value |
|----------|-------|
| Type | `float` |
| Default | `0.004` |
| Range | `0.0` – `1.0` |

### RareBuildingType

The type of rare building that can spawn (desert pyramid, jungle temple, swamp hut, or igloo).

| Property | Value |
|----------|-------|
| Type | `enum` |
| Default | `disabled` |
| Options | `disabled`, `desertPyramid`, `jungleTemple`, `swampHut`, `igloo` |

### RuinedPortalType

The type of ruined portal that can spawn.

| Property | Value |
|----------|-------|
| Type | `enum` |
| Default | `disabled` |
| Options | `disabled`, `normal`, `desert`, `jungle`, `swamp`, `mountain`, `ocean`, `nether` |

### OceanRuinsType

The type of ocean ruins that can spawn.

| Property | Value |
|----------|-------|
| Type | `enum` |
| Default | `disabled` |
| Options | `disabled`, `cold`, `warm` |

### OceanRuinsLargeProbability

Probability of a large ocean ruin. *(Dead at runtime.)*

| Property | Value |
|----------|-------|
| Type | `float` |
| Default | `0.3` |
| Range | `0.0` – `1.0` |

### OceanRuinsClusterProbability

Probability of a cluster of ocean ruins. *(Dead at runtime.)*

| Property | Value |
|----------|-------|
| Type | `float` |
| Default | `0.9` |
| Range | `0.0` – `1.0` |

### Structure Tags

The runtime-authoritative way to enable vanilla structures. Each flag adds this biome to the corresponding vanilla `#minecraft:has_structure/*` biome tag. All flags default to `false`; set to `true` to opt in. Legacy `Vanilla Structures` values above are merged in automatically, so you only need these for tags with no legacy equivalent (e.g. `AncientCity`, `TrailRuins`, `TrialChambers`, `WoodlandHouse`).

`DisplayAllStructureTags` (boolean, default `false`) — when `true`, writes every tag flag to the `.bc` file even at default value (for review); no runtime effect.

| Flag | Vanilla tag (`has_structure/…`) |
|------|------|
| `AncientCity` | `ancient_city` |
| `BastionRemnant` | `bastion_remnant` |
| `BuriedTreasure` | `buried_treasure` |
| `DesertPyramid` | `desert_pyramid` |
| `EndCity` | `end_city` |
| `Igloo` | `igloo` |
| `JungleTemple` | `jungle_temple` |
| `Mineshaft` | `mineshaft` |
| `MineshaftMesa` | `mineshaft_mesa` |
| `NetherFortress` | `nether_fortress` |
| `NetherFossil` | `nether_fossil` |
| `OceanMonument` | `ocean_monument` |
| `OceanRuinCold` | `ocean_ruin_cold` |
| `OceanRuinWarm` | `ocean_ruin_warm` |
| `PillagerOutpost` | `pillager_outpost` |
| `RuinedPortalStandard` | `ruined_portal` |
| `RuinedPortalDesert` | `ruined_portal_desert` |
| `RuinedPortalJungle` | `ruined_portal_jungle` |
| `RuinedPortalMountain` | `ruined_portal_mountain` |
| `RuinedPortalNether` | `ruined_portal_nether` |
| `RuinedPortalOcean` | `ruined_portal_ocean` |
| `RuinedPortalSwamp` | `ruined_portal_swamp` |
| `Shipwreck` | `shipwreck` |
| `ShipwreckBeached` | `shipwreck_beached` |
| `Stronghold` | `stronghold` |
| `SwampHut` | `swamp_hut` |
| `TrailRuins` | `trail_ruins` |
| `TrialChambers` | `trial_chambers` |
| `VillageDesert` | `village_desert` |
| `VillagePlains` | `village_plains` |
| `VillageSavanna` | `village_savanna` |
| `VillageSnowy` | `village_snowy` |
| `VillageTaiga` | `village_taiga` |
| `WoodlandMansion` | `mansion` |
| `WoodlandHouse` | `woodland_house` |

---

## Underground Biomes

Underground biomes are a 3D-noise overlay on the normal 2D surface biome map. Rather than replacing the surface biome, each underground biome carves out organic, blob-shaped 3D regions beneath the terrain surface, driven by a continuous 3D noise field. `UndergroundRegionSize` controls the horizontal blob scale and `UndergroundVerticalScale` the aspect ratio. `UndergroundBiomeRarity` is a coverage percentage (0–100) — how much of the qualifying underground volume the biome fills, not a per-block random roll (100 fills every eligible block; 50 produces roughly half-filled blobs with normal stone between them).

Underground biomes are nearly decoupled from the surface by default: the wetness filter defaults to its full range, but `MinSurfaceTemperature` defaults to `0.0`, so surface biomes with a negative `BiomeTemperature` (snowy taiga, grove, the peaks…) are excluded unless the biome sets `MinSurfaceTemperature: -2.0`. Narrow `MinSurfaceTemperature`/`MaxSurfaceTemperature` or `MinSurfaceWetness`/`MaxSurfaceWetness` to pin a biome under specific surface biomes, or set `RequireColdSurface` for cold ones. The `*Climate*` limits gate a biome on vanilla's temperature and humidity climate noise instead, and `MinSurfaceDepth`/`MaxSurfaceDepth` on the depth below the solid surface; both only lower a biome's coverage where they do not hold.

With `UndergroundBiomePlacement: Climate` in the dimension preset (see [UndergroundBiomePlacement](dimension-preset-config.md#undergroundbiomeplacement)), underground biomes are not noise blobs: each is a target box over the climate parameters and the depth below the solid surface (or vanilla's depth, see [SurfaceDepthReference](#surfacedepthreference)), and the nearest box wins, as in vanilla. Then `UndergroundBiomeRarity`, `UndergroundRegionSize`, `UndergroundVerticalScale`, `ClimateBlend` and `UndergroundBiomeStartOffset` are not used, the `*Climate*` limits and `MinSurfaceDepth`/`MaxSurfaceDepth` are the box, and the surface conditions and `UndergroundMinY`/`UndergroundMaxY` turn the biome into "no underground biome" where they do not hold.

The five `Cave*Scale` multipliers (all default `1.0`) let each underground biome independently amplify or suppress each vanilla cave type inside its region — cheese caverns, 3D spaghetti tunnels, 2D spaghetti tunnels, noodle caves, and pillars — cross-fading smoothly into surrounding normal stone. `1.0` everywhere produces identical caves to the default world.

The settings `UndergroundBiomeStartOffset`, `AllowedUndergroundBiomes`, and `DisallowedUndergroundBiomes` are set on **surface** biomes to control what may appear below them; all other settings here are set on the **underground** biome itself.

```properties
# Minimal underground biome
IsUndergroundBiome: true
UndergroundMinY: -64
UndergroundMaxY: 20
UndergroundBiomeRarity: 60.0
UndergroundRegionSize: 120
CaveCheeseScale: 2.0    # large open caverns — doubled inside this region
```

### IsUndergroundBiome

Marks this biome as an underground biome. When `false` (default) it is treated as a surface biome and the underground placement settings have no effect (except the three surface-side controls noted above).

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### UndergroundMinY

Minimum Y coordinate where this underground biome can appear.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `-64` |
| Range | `-2048` – `2048` |

### UndergroundMaxY

Maximum Y coordinate where this underground biome can appear.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `320` |
| Range | `-2048` – `2048` |

### UndergroundPriority

Priority when multiple underground biomes qualify for the same position. Lower value = higher priority.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `10` |
| Range | `0` – `1000` |

### UndergroundBiomeRarity

Coverage percentage of the qualifying underground volume this biome fills, driven by a 3D noise field. `100` fills the whole qualifying volume; `50` fills roughly half; `0` never appears. Not a per-block random roll.

| Property | Value |
|----------|-------|
| Type | `float` |
| Default | `100.0` |
| Range | `0.0` – `100.0` |

### UndergroundRegionSize

Approximate horizontal size in blocks of the organic blobs this biome forms. Larger = bigger continuous regions; smaller = more scattered patches.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `96` |
| Range | `8` – `1024` |

### UndergroundVerticalScale

Vertical aspect ratio of the region noise. Below `1.0` stretches regions vertically (taller columns); above `1.0` flattens them (lens-shaped). Default `0.7` gives moderately tall regions.

| Property | Value |
|----------|-------|
| Type | `float` |
| Default | `0.7` |
| Range | `0.05` – `4.0` |

### CaveCheeseScale

Density multiplier for cheese caves (large open caverns) inside this biome's region. `1.0` = unchanged; `>1` = bigger / more frequent caverns; `<1` = smaller; `0` = none. With `UndergroundBiomePlacement: Noise3D` it cross-fades smoothly at region edges; with `Climate` it takes the biome of each corner of the cave density's 4×8×4 sampling lattice and blends between corners, so it changes over one lattice cell (4 blocks wide, 8 high) where the biome changes. The corners on a chunk's east and south edges use 1.0 instead of the biome's value, so a biome with a cave scale shows a faint seam along chunk borders.

| Property | Value |
|----------|-------|
| Type | `float` |
| Default | `1.0` |
| Range | `0.0` – `8.0` |

### CaveSpaghetti3dScale

Density multiplier for 3D spaghetti caves (winding tunnels and cave entrances). `1.0` = unchanged; `>1` = more/wider tunnels; `0` = none, while the 2D spaghetti caves stay, without the 3D roughness added to them.

| Property | Value |
|----------|-------|
| Type | `float` |
| Default | `1.0` |
| Range | `0.0` – `8.0` |

### CaveSpaghetti2dScale

Density multiplier for 2D spaghetti caves (horizontal tunnel networks). `1.0` = unchanged; `>1` = more/wider tunnels; `0` = none.

| Property | Value |
|----------|-------|
| Type | `float` |
| Default | `1.0` |
| Range | `0.0` – `8.0` |

### CaveNoodleScale

Density multiplier for noodle caves (thin, twisting passages). `1.0` = unchanged; `>1` = more thin passages; `0` = none.

| Property | Value |
|----------|-------|
| Type | `float` |
| Default | `1.0` |
| Range | `0.0` – `8.0` |

### CavePillarScale

Density multiplier for pillars (solid stone columns that block carving). `1.0` = unchanged; `>1` = more/thicker pillars (denser, more bridged terrain); `0` = none.

| Property | Value |
|----------|-------|
| Type | `float` |
| Default | `1.0` |
| Range | `0.0` – `8.0` |

### UndergroundMaterialRule

Registry key of a material rule that decides this biome's rock, for example `minecraft:overworld/sulfur_cave_bands`. The rule runs on the stone and deepslate of every block in this biome, before noise caves are carved; where it returns no block, the stone or deepslate stays. Ore veins win over the rule. `above_preliminary_surface` is not supported.

| Property | Value |
|----------|-------|
| Type | `string` |
| Default | *(empty)* |

### MinSurfaceTemperature

Minimum `BiomeTemperature` of the surface biome above for this underground biome to be eligible. `BiomeTemperature` can be negative (vanilla snowy biomes), so the default `0.0` excludes surface biomes below zero; `-2.0` with `MaxSurfaceTemperature: 2.0` means no temperature filtering.

| Property | Value |
|----------|-------|
| Type | `float` |
| Default | `0.0` |
| Range | `-2.0` – `2.0` |

### MaxSurfaceTemperature

Maximum `BiomeTemperature` of the surface biome above. Default `2.0` means no upper boundary; a negative value limits the underground biome to the coldest surface biomes. If it is lower than `MinSurfaceTemperature`, the two values are swapped and a warning is logged (the same applies to `MinSurfaceWetness`/`MaxSurfaceWetness`).

| Property | Value |
|----------|-------|
| Type | `float` |
| Default | `2.0` |
| Range | `-2.0` – `2.0` |

### MinSurfaceWetness

Minimum `BiomeWetness` of the surface biome above. Default `0.0` means no lower boundary.

| Property | Value |
|----------|-------|
| Type | `float` |
| Default | `0.0` |
| Range | `0.0` – `1.0` |

### MaxSurfaceWetness

Maximum `BiomeWetness` of the surface biome above. Default `1.0` means no upper boundary.

| Property | Value |
|----------|-------|
| Type | `float` |
| Default | `1.0` |
| Range | `0.0` – `1.0` |

### RequireColdSurface

When `true`, the underground biome is eligible only below cold surface biomes: those with a `BiomeTemperature` below `0.15` (where snow falls) or with `UseFrozenOceanTemperature: true`. The second part lets frozen oceans count as cold even when their `BiomeTemperature` is not (Deep Frozen Ocean uses `0.5`, like vanilla). It applies on top of `MinSurfaceTemperature`/`MaxSurfaceTemperature`, whose default minimum `0.0` still excludes the snowy surface biomes with a negative `BiomeTemperature`: set `MinSurfaceTemperature: -2.0` together with `RequireColdSurface: true` to admit every cold surface.

| Property | Value |
|----------|-------|
| Type | `boolean` |
| Default | `false` |

### MinClimateTemperature / MaxClimateTemperature / MinClimateHumidity / MaxClimateHumidity / MinClimateContinentalness / MaxClimateContinentalness / MinClimateErosion / MaxClimateErosion / MinClimateWeirdness / MaxClimateWeirdness

Limits on the climate noise at the position's column. The noises are vanilla's own `minecraft:temperature`, `minecraft:vegetation` (humidity), `minecraft:continentalness`, `minecraft:erosion` and `minecraft:ridge` (weirdness) climate noises, seeded from the world, on the same scale as vanilla's biome parameters (mostly `-1`..`1`, occasionally beyond), so vanilla's cave-biome values can be copied: lush caves need humidity ≥ `0.7`, dripstone, sulfur and ice caves humidity ≤ `0.7`, and ice caves temperature ≤ `-0.8`. The values vary over thousands of blocks and do not depend on Y. Continentalness, erosion and weirdness do not describe BTE's land, oceans or mountains (those come from BTE's own layers and noise); they only shape the regions the way vanilla's cave biomes are shaped.

With `UndergroundBiomePlacement: Noise3D` each limit thins the biome's regions out (see `ClimateBlend`). With `Climate` the limits are the sides of the biome's target box: outside the box the biome is not cut off, it is only farther from the position, and the nearest biome wins.

They are independent of the surface biome above: BTE's surface biomes do not come from these noises, so lush caves can lie below a desert. Combine them with the surface filters (`MinSurfaceTemperature`, `RequireColdSurface`, …) where the cave should match the surface. A limit at its default (`-2.0` for minimums, `2.0` for maximums) is open; a biome with no limit set never samples the noise and places exactly as without these settings.

| Property | Value |
|----------|-------|
| Type | `float` |
| Default | `-2.0` (minimums), `2.0` (maximums) |
| Range | `-2.0` – `2.0` |

### ClimateBlend

Width, in climate noise units, of the soft edge at each climate limit that is set. Across the edge, centred on the limit, the biome's coverage (`UndergroundBiomeRarity`) fades from full to none, so its regions thin out near the limit instead of being cut along a long straight line. `0` is a hard cut.

| Property | Value |
|----------|-------|
| Type | `float` |
| Default | `0.05` |
| Range | `0.0` – `1.0` |

### MinSurfaceDepth / MaxSurfaceDepth

Limits on the depth in blocks below the **solid** surface of the column: the terrain without water, so below an ocean it is the sea floor. When either is set, positions above the solid surface never qualify, and coverage fades in over the first 16 blocks inside each limit that is set. This works alongside `UndergroundMinY`/`UndergroundMaxY` and the surface biome's `UndergroundBiomeStartOffset`. The solid surface is estimated from the terrain noise, so caves or carvers that open the surface do not change it. With `UndergroundBiomePlacement: Climate` the two values are the depth side of the target box instead, with no fade, at 128 blocks per unit of vanilla depth: vanilla's cave biomes use `26`..`115` (depth 0.2..0.9) and the deep dark `141`..`141` (depth 1.1). Whole blocks cannot hit vanilla's fractions exactly (`26` is depth 0.2031, `115` 0.8984, `141` 1.1016): which integer depths lie inside the box is the same as in vanilla, but the distance outside it differs slightly, which moves region edges by about 0.2 blocks.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `0` (minimum), `4096` (maximum): no limit |
| Range | `0` – `4096` |

### SurfaceDepthReference

What `MinSurfaceDepth`/`MaxSurfaceDepth` are measured from, with `UndergroundBiomePlacement: Climate` only. `SolidSurface` counts blocks below BTE's solid surface. `Vanilla` uses vanilla's depth parameter as vanilla's biome source computes it: a gradient from 1.5 at Y -64 to -1.5 at Y 320, plus vanilla's terrain offset for the column (the `overworld/offset` function, from the same climate noises as the climate limits), still at 128 blocks per unit. The biome then lies where vanilla puts it, whatever BTE's terrain above it. This matters for deep boxes: vanilla's low erosion comes with high terrain, so the deep dark's box (`141`..`141`, erosion up to −0.375) reaches the ancient city height (Y −27..−51) in vanilla, while BTE's terrain does not rise with low erosion and the same box measured from BTE's solid surface rarely gets there. Each biome competes with "no underground biome" at its own depth. Where a biome on `Vanilla` and one on `SolidSurface` both beat it, the two are compared at vanilla's depth, as vanilla compares its cave biomes, so neither takes the other's place where vanilla keeps it; elsewhere biomes on the solid surface keep their depths. A biome on `Vanilla` is still never placed at or above BTE's solid surface.

| Property | Value |
|----------|-------|
| Type | `enum` |
| Default | `SolidSurface` |
| Values | `SolidSurface`, `Vanilla` |

### UndergroundBiomeStartOffset

How many blocks below the ground underground biomes begin. It counts from the lowest ground within a few blocks of the column, without water, so they also stay behind a cliff and below the bed of a sea. Set on **surface** biomes. Minecraft blurs biome borders by up to 5 blocks, so with less than about `6` cave plants can grow on open land.

| Property | Value |
|----------|-------|
| Type | `int` |
| Default | `8` |
| Range | `0` – `256` |

### AllowedUndergroundBiomes

If non-empty, only the listed underground biomes can appear below this surface biome. Set on **surface** biomes; leave empty to allow all that match.

| Property | Value |
|----------|-------|
| Type | `string list` |
| Default | *(empty)* |

```properties
AllowedUndergroundBiomes: LushCaves, DripstoneCaves
```

### DisallowedUndergroundBiomes

Underground biomes listed here never appear below this surface biome. Set on **surface** biomes.

| Property | Value |
|----------|-------|
| Type | `string list` |
| Default | *(empty)* |

```properties
DisallowedUndergroundBiomes: DeepDark
```

---

## Resource Queue

Resource spawning — ores, plants, trees, BO2/BO3/BO4 custom objects, dungeons, lakes, boulders, and more — is configured as a list of resource entries at the bottom of the `.bc` file, plus `Registry(...)` entries that run vanilla placed features. This uses its own syntax and is documented separately on the [Resource Queue](resource-queue.md) page.

```properties
# Examples
Ore(minecraft:coal_ore,17,20,100.0,0,127,minecraft:stone)
Tree(10,BigTree,30,Tree,100)
Registry(minecraft:lush_caves_vegetation,VEGETAL_DECORATION)
Dungeon(8.0,10,100)
```
